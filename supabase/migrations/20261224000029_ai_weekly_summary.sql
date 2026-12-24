-- FR5.2: the Monday CO2 summary is written by a cloud language model, with a personalised low-carbon tip
-- and, where an open ride matches one of the commuter's saved routes (a recurring trip), that ride as a
-- suggestion. Commuters can turn ride suggestions off. If generation fails, a template text is used.
--
-- Flow: pg_cron (Monday 09:00 Malaysia) -> request_weekly_summaries() -> impact-insights Edge Function
-- (kind "weekly", authenticated by the Vault webhook secret, as swift-worker is) -> for each commuter:
-- weekly_summary_candidates() facts -> Gemini or template -> deliver_weekly_summary() -> inbox row -> push.
-- At 09:30 the template job (migration 27) runs as a safety net; it skips anyone already summarised.
-- Run after 20261224000028_request_alert_details.sql. Deploy impact-insights with Verify JWT OFF
-- (it checks user sessions itself, and the webhook secret for the weekly run).
begin;

alter table public.push_preferences add column if not exists ride_suggestions boolean not null default true;

-- The 6-argument version is replaced by one with an optional seventh; older app builds keep working.
drop function if exists public.sync_push_preferences(boolean, boolean, boolean, boolean, boolean, boolean);
create or replace function public.sync_push_preferences(
    p_push_enabled boolean,
    p_ride_requests boolean,
    p_booking_updates boolean,
    p_chat_messages boolean,
    p_quiet_hours boolean,
    p_save boolean,
    p_ride_suggestions boolean default null
) returns setof public.push_preferences
language plpgsql security invoker set search_path = ''
as $$
declare
    v_user uuid := auth.uid();
begin
    if v_user is null then raise exception 'Sign in first'; end if;

    insert into public.push_preferences (
        user_id, push_enabled, ride_requests, booking_updates, chat_messages, quiet_hours, ride_suggestions
    ) values (
        v_user, p_push_enabled, p_ride_requests, p_booking_updates, p_chat_messages, p_quiet_hours,
        coalesce(p_ride_suggestions, true)
    )
    on conflict (user_id) do update
    set push_enabled = excluded.push_enabled,
        ride_requests = excluded.ride_requests,
        booking_updates = excluded.booking_updates,
        chat_messages = excluded.chat_messages,
        quiet_hours = excluded.quiet_hours,
        ride_suggestions = coalesce(p_ride_suggestions, public.push_preferences.ride_suggestions)
    where p_save;

    return query select p.* from public.push_preferences p where p.user_id = v_user;
end;
$$;
revoke all on function public.sync_push_preferences(boolean, boolean, boolean, boolean, boolean, boolean, boolean)
    from public, anon;
grant execute on function public.sync_push_preferences(boolean, boolean, boolean, boolean, boolean, boolean, boolean)
    to authenticated;

-- Everyone due a summary for the week, with the facts the model may use. Service role only.
create or replace function public.weekly_summary_candidates(p_week date default null)
returns table(user_id uuid, week_start date, has_push boolean, trips integer, co2_kg numeric,
    total_trips integer, total_co2_kg numeric, suggestion jsonb)
language plpgsql stable security definer set search_path = public, extensions
as $function$
declare
    v_week date := coalesce(p_week,
        (date_trunc('week', now() at time zone 'Asia/Kuala_Lumpur') - interval '7 days')::date);
begin
    return query
    with week as (
        select c.user_id, count(*)::integer as trips, round(sum(c.co2_kg), 2) as co2
        from public.trip_impact_credits c
        where c.credited and c.week_start = v_week
        group by c.user_id
    )
    select w.user_id, v_week, nullif(btrim(u.fcm_token), '') is not null, w.trips, w.co2,
           coalesce(s.total_trips, w.trips), round(coalesce(s.total_co2_saved_kg, w.co2), 2),
           case when coalesce(pp.ride_suggestions, true) then (
               -- The earliest open ride in the next 7 days on one of the commuter's saved routes:
               -- same rules as matching (pickup within 500 m, drop-off within 300 m, within 15 min of the saved time).
               select jsonb_build_object('trip_offer_id', o.trip_offer_id, 'from', o.origin_zone, 'to', o.destination_zone,
                          'departs', to_char(o.departure_time at time zone 'Asia/Kuala_Lumpur', 'Dy DD Mon, HH24:MI'),
                          'seats_left', o.available_seats)
               from public.saved_routes r
               join public.trip_offers o
                 on o.status::text = 'open' and o.available_seats >= 1 and o.driver_id <> w.user_id
                and o.departure_time between now() and now() + interval '7 days'
                and st_dwithin(o.origin_geo, r.origin_geo, 500) and st_dwithin(o.destination_geo, r.destination_geo, 300)
                and abs(extract(epoch from ((o.departure_time at time zone 'Asia/Kuala_Lumpur')::time - r.preferred_time))) <= 900
               where r.user_id = w.user_id and r.preferred_time is not null
               order by o.departure_time limit 1)
           end
    from week w
    join public.users u on u."usersId" = w.user_id
    left join public.user_impact_stats s on s.user_id = w.user_id
    left join public.push_preferences pp on pp.user_id = w.user_id
    where not exists (select 1 from public.notifications n where n.user_id = w.user_id
                      and n.kind = 'weekly_summary' and n.payload->>'week_start' = v_week::text);
end;
$function$;
revoke all on function public.weekly_summary_candidates(date) from public, anon, authenticated;
grant execute on function public.weekly_summary_candidates(date) to service_role;

-- Writes one commuter's summary into the inbox (which pushes it), once per week. Service role only.
create or replace function public.deliver_weekly_summary(p_user uuid, p_week date, p_body text, p_payload jsonb)
returns boolean language plpgsql security definer set search_path = ''
as $function$
begin
    if exists (select 1 from public.notifications n where n.user_id = p_user and n.kind = 'weekly_summary'
               and n.payload->>'week_start' = p_week::text) then
        return false;
    end if;
    perform public.add_notification(p_user, 'weekly_summary', 'Your week in CO2', left(p_body, 400),
        coalesce(p_payload, '{}'::jsonb) || jsonb_build_object('week_start', p_week));
    return true;
end;
$function$;
revoke all on function public.deliver_weekly_summary(uuid, date, text, jsonb) from public, anon, authenticated;
grant execute on function public.deliver_weekly_summary(uuid, date, text, jsonb) to service_role;

-- Asks the Edge Function to write this week's summaries (asynchronously, through pg_net).
create or replace function public.request_weekly_summaries(p_week date default null)
returns bigint language plpgsql security definer set search_path = ''
as $function$
declare v_secret text;
begin
    select decrypted_secret into v_secret from vault.decrypted_secrets where name = 'webhook_secret';
    return net.http_post(
        url := 'https://trzzdcsfpsdlxxwvuufx.supabase.co/functions/v1/impact-insights',
        headers := jsonb_build_object('Content-Type', 'application/json', 'x-webhook-secret', coalesce(v_secret, '')),
        body := jsonb_build_object('kind', 'weekly', 'week_start', p_week),
        timeout_milliseconds := 150000
    );
end;
$function$;
revoke all on function public.request_weekly_summaries(date) from public, anon, authenticated;

-- Monday 01:00 UTC = 09:00 Malaysia: AI summaries. 01:30 UTC: template safety net for anyone left out.
select cron.schedule('weekly-impact-summary', '0 1 * * 1', $cron$select public.request_weekly_summaries()$cron$);
select cron.schedule('weekly-impact-summary-fallback', '30 1 * * 1', $cron$select public.send_weekly_impact_summaries()$cron$);

commit;
