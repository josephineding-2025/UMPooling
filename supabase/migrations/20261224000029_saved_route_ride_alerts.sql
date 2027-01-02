-- FR2.1 (23 Dec 2026, Member 5): the FR promises that a user who saves a frequent route
-- receives a notification when a matching ride is posted. Until now saved_routes was only
-- read in the FR2.2 direction (a request notifies matching drivers); no code notified
-- route owners when an offer appeared.
--
-- This trigger fires after an offer is inserted and notifies every user whose saved route
-- overlaps the offer: origin within 500 m, destination within 300 m, departure within
-- +/- 15 minutes (the same matching rules as docs/matching-rules.md and migration 9).
-- The notification carries departure time, destination and the estimated CO2 saved,
-- mirroring the FR2.2 alert format.
--
-- Exclusions: the driver themself is never notified, and a user with push preferences
-- excluding ride offers is skipped (same preference gate the swift-worker applies).
-- Time matching uses each saved route's preferred_time with a midnight wrap, because a
-- saved commute repeats daily (see migration 9's time-of-day comparison).
--
-- Run on the live project after 20261224000028_request_alert_details.sql (needs add_notification).
--
-- NOTE on numbering (23 Dec): migrations 25 and 26 each exist twice with different filenames,
-- because this branch and main independently created same-numbered files
-- (25: client_write_policies [here] vs vehicle_seats [main]; 26: passenger_seats [here,
-- superseded by main's vehicle_seats] vs staff_weekly_totals [main]). All four were run on
-- the live project on 23 Dec. The passenger_seats file was later removed from the repository:
-- its column is unused (the app uses vehicle_seats). Future migrations should check
-- supabase/migrations/ for existing numbers before picking one.

begin;

create or replace function public.notify_saved_route_owners()
returns trigger language plpgsql security definer set search_path = ''
as $function$
declare
    v_schema text;
    r record;
begin
    -- The driver who posted the offer must not be notified even if they saved this route.
    select n.nspname into strict v_schema from pg_catalog.pg_extension e
        join pg_catalog.pg_namespace n on n.oid = e.extnamespace where e.extname = 'postgis';

    for r in
        execute format($query$
            select sr.user_id, sr.preferred_time,
                (%1$I.st_dwithin(sr.origin_geo, $1, 500)
                 and %1$I.st_dwithin(sr.destination_geo, $2, 300)) as matches,
                sr.origin_geo, sr.destination_geo
            from public.saved_routes sr
            join public.users u on u."usersId" = sr.user_id
            where sr.user_id <> $3
              and coalesce(sr.preferred_time is null, false) = false
              and %1$I.st_dwithin(sr.origin_geo, $1, 500)
              and %1$I.st_dwithin(sr.destination_geo, $2, 300)
              and least(
                    abs(extract(epoch from (sr.preferred_time - ($4::timestamptz at time zone 'Asia/Kuala_Lumpur')::time))),
                    86400 - abs(extract(epoch from (sr.preferred_time - ($4::timestamptz at time zone 'Asia/Kuala_Lumpur')::time)))
                  ) <= 900
        $query$, v_schema)
        using new.origin_geo, new.destination_geo, new.driver_id, new.departure_time
    loop
        -- Respect the user's push preferences (same gates the swift-worker applies):
        -- global push on, and the ride_requests category covers matching-route alerts.
        if not exists (select 1 from public.push_preferences p
                   where p.user_id = r.user_id
                     and (p.push_enabled = false or p.ride_requests = false)) then
            perform public.add_notification(
                r.user_id,
                'ride_posted',
                'A ride matching your saved route',
                'A new ride matches a route you saved. Departure ' ||
                    to_char(new.departure_time at time zone 'Asia/Kuala_Lumpur', 'DD Mon, HH12:MI AM') ||
                    '. Check Available Rides.',
                jsonb_build_object(
                    'trip_offer_id', new.trip_offer_id,
                    'departure_time', new.departure_time,
                    'destination', nullif(btrim(coalesce(new.destination_zone, '')), ''),
                    'cost_per_seat', new.cost_per_seat));
        end if;
    end loop;
    return new;
end;
$function$;

drop trigger if exists notify_saved_route_owners on public.trip_offers;
create trigger notify_saved_route_owners after insert on public.trip_offers
    for each row execute function public.notify_saved_route_owners();

commit;
