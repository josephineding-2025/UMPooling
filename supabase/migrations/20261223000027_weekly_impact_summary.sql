-- SDG 13.3 awareness (23 Dec 2026): every Monday at 09:00 Malaysia time, each commuter who shared a
-- ride the week before gets an inbox row (and a push) with the CO2 they avoided, how many shared trips,
-- and their running total. The app adds a short low-carbon tip and opens Carbon Footprint on tap.
-- Uses the same credited ledger as the personal dashboard, so the numbers always match.
begin;

create or replace function public.send_weekly_impact_summaries(p_week date default null)
returns integer language plpgsql security definer set search_path = ''
as $function$
declare
    -- Default: the Monday-to-Sunday week that just ended, in Malaysia time.
    v_week date := coalesce(p_week,
        date_trunc('week', now() at time zone 'Asia/Kuala_Lumpur')::date - 7);
    v_label text := to_char(v_week, 'FMDD Mon');
    v_sent integer := 0;
    r record;
begin
    for r in
        select c.user_id, count(*) as trips, round(sum(c.co2_kg), 2) as co2,
               round(coalesce(s.total_co2_saved_kg, 0), 2) as total
        from public.trip_impact_credits c
        left join public.user_impact_stats s on s.user_id = c.user_id
        where c.week_start = v_week and c.credited
        group by c.user_id, s.total_co2_saved_kg
    loop
        -- One summary per person per week, however often this runs.
        continue when exists (
            select 1 from public.notifications n
            where n.user_id = r.user_id and n.kind = 'weekly_summary'
              and n.payload ->> 'week_start' = v_week::text);
        perform public.add_notification(r.user_id, 'weekly_summary',
            'Your week in CO2',
            format('Week of %s: you avoided %s kg CO2 in %s shared trip(s). %s kg in total so far.',
                v_label, r.co2, r.trips, r.total),
            jsonb_build_object('week_start', v_week, 'trips', r.trips,
                'co2_kg', r.co2, 'total_co2_kg', r.total));
        v_sent := v_sent + 1;
    end loop;
    return v_sent;
end;
$function$;
revoke all on function public.send_weekly_impact_summaries(date) from public, anon, authenticated;

-- Weekly schedule: Monday 01:00 UTC is 09:00 in Malaysia (outside quiet hours).
create extension if not exists pg_cron;
select cron.unschedule(jobid) from cron.job where jobname = 'weekly-impact-summary';
select cron.schedule('weekly-impact-summary', '0 1 * * 1',
    $cron$select public.send_weekly_impact_summaries()$cron$);

commit;
