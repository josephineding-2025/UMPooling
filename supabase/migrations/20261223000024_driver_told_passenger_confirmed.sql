-- Test round 1 follow-up (23 Dec 2026). Run after 20261223000023_inbox_and_trip_progress.sql.
-- B-37: when a passenger confirms the trip ended before the driver, the driver now gets an inbox
-- row (and push), so an open Trip details page refreshes and shows the passenger confirmed.
-- Only inbox_booking_change changes; everything else is as in migration 23.
begin;

create or replace function public.inbox_booking_change()
returns trigger language plpgsql security definer set search_path=''
as $function$
declare
    o public.trip_offers%rowtype;
    v_actor uuid := auth.uid();
    v_payload jsonb;
    v_passenger text;
begin
    select * into o from public.trip_offers where trip_offer_id = new.trip_offer_id;
    v_passenger := public.display_name_of(new.passenger_id);
    v_payload := jsonb_build_object('booking_id', new.booking_id, 'trip_offer_id', new.trip_offer_id,
        'trip_id', new.trip_id, 'seats', new.seats_booked, 'origin_zone', o.origin_zone,
        'destination_zone', o.destination_zone, 'departure_time', o.departure_time);

    if tg_op = 'INSERT' or new.status is distinct from old.status then
        if new.status = 'pending' then
            perform public.add_notification(o.driver_id, 'booking_requested', 'New booking request',
                v_passenger || ' asked to join your ride.', v_payload || jsonb_build_object('name', v_passenger));
        elsif new.status = 'confirmed' and (tg_op = 'INSERT' or old.status in ('cancelled', 'rejected')) then
            -- Booked straight away: the passenger accepted the driver's offer on their request.
            perform public.add_notification(o.driver_id, 'ride_offer_accepted', 'Ride offer accepted',
                v_passenger || ' accepted your ride offer.', v_payload || jsonb_build_object('name', v_passenger));
        elsif new.status = 'confirmed' and old.status = 'pending' then
            perform public.add_notification(new.passenger_id, 'booking_accepted', 'Booking accepted',
                'Your driver accepted your booking.', v_payload);
        elsif new.status = 'confirmed' and old.status = 'price_proposed' then
            perform public.add_notification(o.driver_id, 'price_accepted', 'New price accepted',
                v_passenger || ' accepted your new price.', v_payload || jsonb_build_object('name', v_passenger));
        elsif new.status = 'price_proposed' then
            perform public.add_notification(new.passenger_id, 'price_proposed', 'New price proposed',
                'Your driver proposed a new price for your pickup point. Accept or decline it.',
                v_payload || jsonb_build_object('price', new.proposed_cost_per_seat));
        elsif new.status = 'rejected' then
            perform public.add_notification(new.passenger_id, 'booking_declined', 'Booking declined',
                'Your driver could not take this booking.', v_payload);
        elsif new.status = 'cancelled' and v_actor = new.passenger_id then
            perform public.add_notification(o.driver_id,
                case when old.status = 'price_proposed' then 'price_declined' else 'booking_cancelled' end,
                case when old.status = 'price_proposed' then 'New price declined' else 'Booking cancelled' end,
                v_passenger || case when old.status = 'price_proposed' then ' declined your new price.'
                    else ' cancelled their booking.' end,
                v_payload || jsonb_build_object('name', v_passenger));
        elsif new.status = 'cancelled' and new.trip_id is null then
            -- A cancelled trip in progress is announced once by inbox_trip_change.
            perform public.add_notification(new.passenger_id, 'ride_cancelled', 'Ride cancelled',
                'Your driver cancelled this ride.', v_payload);
        end if;
    end if;

    -- Migration 24: tell the driver a passenger confirmed the end, unless the driver already
    -- ended the trip (then "Trip completed" follows at once).
    if tg_op = 'UPDATE' and new.status = 'completed' and old.status = 'confirmed' and v_actor = new.passenger_id
       and exists (select 1 from public.trips t where t.trip_id = new.trip_id
           and t.status::text = 'in_progress' and t.driver_ended_at is null) then
        perform public.add_notification(o.driver_id, 'passenger_confirmed_end', 'Passenger confirmed the end',
            v_passenger || ' confirmed the trip ended. End the trip to finish it.',
            v_payload || jsonb_build_object('name', v_passenger));
    end if;

    if tg_op = 'UPDATE' and new.driver_arrived_at is not null
       and new.driver_arrived_at is distinct from old.driver_arrived_at and new.picked_up_at is null then
        perform public.add_notification(new.passenger_id, 'driver_arrived', 'Your driver has arrived',
            'Your driver is at your pickup point. Show your start code.', v_payload);
    end if;
    return new;
exception when others then
    raise warning 'inbox_booking_change failed: %', sqlerrm;
    return new;
end;
$function$;
revoke all on function public.inbox_booking_change() from public, anon, authenticated;
drop trigger if exists inbox_booking_change on public.bookings;
create trigger inbox_booking_change after insert or update on public.bookings
    for each row execute function public.inbox_booking_change();

commit;
