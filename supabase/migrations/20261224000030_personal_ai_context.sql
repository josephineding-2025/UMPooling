-- FR5.2 / FR5.3 personalisation and an FR2.1 fix. Run after both 20261224000029 files.
--
-- 1. my_commute_context(): what the AI may use to make a suggestion personal, for the signed-in commuter only:
--    their saved routes (place names and usual time) and the next open ride on one of them in the next 7 days
--    (same matching rules as FR2.2: pickup within 500 m, drop-off within 300 m, within 15 minutes of the saved
--    time), unless they switched ride suggestions off. Also their faculty and college, so the leaderboard
--    summary can say where *their* group stands.
-- 2. notify_saved_route_owners (FR2.1, migration 29b) now alerts only for offers that are open and still in
--    the future: inserting completed or past offers (for example the demo data) no longer sends alerts.
begin;

create or replace function public.my_commute_context()
returns jsonb language plpgsql stable security definer set search_path = public, extensions
as $function$
declare
    v_user uuid := auth.uid();
    v_on boolean;
begin
    if v_user is null then raise exception 'Sign in first'; end if;
    select coalesce((select ride_suggestions from public.push_preferences where user_id = v_user), true) into v_on;
    return jsonb_build_object(
        'faculty', (select nullif(btrim(faculty), '') from public.users where "usersId" = v_user),
        'college', (select nullif(btrim(residential_college), '') from public.users where "usersId" = v_user),
        'saved_routes', coalesce((
            select jsonb_agg(jsonb_build_object('from', r.origin_zone, 'to', r.destination_zone,
                       'usual_time', to_char(r.preferred_time, 'HH24:MI')) order by r.preferred_time)
            from public.saved_routes r where r.user_id = v_user), '[]'::jsonb),
        'suggested_ride', case when v_on then (
            select jsonb_build_object('from', o.origin_zone, 'to', o.destination_zone,
                       'departs', to_char(o.departure_time at time zone 'Asia/Kuala_Lumpur', 'Dy DD Mon, HH24:MI'),
                       'seats_left', o.available_seats, 'trip_offer_id', o.trip_offer_id)
            from public.saved_routes r
            join public.trip_offers o
              on o.status::text = 'open' and o.available_seats >= 1 and o.driver_id <> v_user
             and o.departure_time between now() and now() + interval '7 days'
             and st_dwithin(o.origin_geo, r.origin_geo, 500) and st_dwithin(o.destination_geo, r.destination_geo, 300)
             and abs(extract(epoch from ((o.departure_time at time zone 'Asia/Kuala_Lumpur')::time - r.preferred_time))) <= 900
            where r.user_id = v_user and r.preferred_time is not null
            order by o.departure_time limit 1) end
    );
end;
$function$;
revoke all on function public.my_commute_context() from public, anon;
grant execute on function public.my_commute_context() to authenticated;

-- FR2.1: only rides someone can still take trigger a saved-route alert.
drop trigger if exists notify_saved_route_owners on public.trip_offers;
create trigger notify_saved_route_owners after insert on public.trip_offers
    for each row when (new.status::text = 'open' and new.departure_time > now())
    execute function public.notify_saved_route_owners();

commit;
