-- FR2.2: a driver's ride-request alert shall show the departure time, destination, seats and the
-- estimated CO2 saved. Until now the push showed only seats and CO2, and the inbox row only a
-- generic sentence, because a request stored no destination name.
--
-- 1. ride_requests.destination_zone: the place name the passenger chose (the app sends it).
-- 2. The inbox row for each matched driver carries departure_time, destination and that driver's
--    CO2 estimate, so the app can write the full alert in the user's language.
-- The push text itself comes from the swift-worker Edge Function (redeploy it with this change).
-- Run after 20261223000027_weekly_impact_summary.sql.
begin;

alter table public.ride_requests add column if not exists destination_zone text;
alter table public.ride_requests drop constraint if exists ride_requests_destination_zone_length;
alter table public.ride_requests add constraint ride_requests_destination_zone_length
    check (destination_zone is null or char_length(destination_zone) <= 120);

create or replace function public.inbox_ride_request_change()
returns trigger language plpgsql security definer set search_path=''
as $function$
declare
    o public.trip_offers%rowtype;
    v_payload jsonb := jsonb_build_object('request_id', new.request_id, 'seats', new.requested_seats,
        'preferred_time', new.preferred_time);
    r record;
begin
    if tg_op = 'INSERT' then
        for r in select m.driver_id, m.distance_km, m.vehicle_type, m.fuel_category
                 from public.find_overlapping_drivers_for_request(new.request_id) m loop
            perform public.add_notification(r.driver_id, 'ride_request_nearby', 'Ride request near your route',
                'A passenger is looking for a ride that matches your route.',
                v_payload || jsonb_build_object(
                    'departure_time', new.preferred_time,
                    'destination', nullif(btrim(new.destination_zone), ''),
                    'co2_kg', round(public.estimate_trip_co2(r.distance_km, new.requested_seats,
                        coalesce(r.vehicle_type, 'car'), coalesce(r.fuel_category, 'petrol')), 2)));
        end loop;
    elsif old.trip_offer_id is null and new.trip_offer_id is not null and new.status::text = 'pending' then
        select * into o from public.trip_offers where trip_offer_id = new.trip_offer_id;
        perform public.add_notification(new.user_id, 'ride_offered', 'A driver offered you a ride',
            public.display_name_of(o.driver_id) || ' offered a ride on your request. Accept or decline it.',
            v_payload || jsonb_build_object('trip_offer_id', o.trip_offer_id, 'name', public.display_name_of(o.driver_id),
                'departure_time', o.departure_time));
    elsif old.trip_offer_id is not null and new.trip_offer_id is null and auth.uid() = new.user_id then
        select * into o from public.trip_offers where trip_offer_id = old.trip_offer_id;
        perform public.add_notification(o.driver_id, 'ride_offer_declined', 'Ride offer declined',
            public.display_name_of(new.user_id) || ' declined your ride offer.',
            v_payload || jsonb_build_object('trip_offer_id', o.trip_offer_id, 'name', public.display_name_of(new.user_id)));
    end if;
    return new;
exception when others then
    raise warning 'inbox_ride_request_change failed: %', sqlerrm;
    return new;
end;
$function$;
revoke all on function public.inbox_ride_request_change() from public, anon, authenticated;

commit;
