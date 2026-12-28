-- FR4.1 / FR3.2: a passenger with a confirmed booking can see which car to look for (model, colour, plate)
-- before the trip starts. Until now the passenger saw only "Car plate shown when the trip starts", and
-- the driver's profile row is private (Row Level Security), so the app could not show the car at all.
--
-- ride_vehicle(offer) returns the car only to the offer's driver or to a passenger whose booking on it is
-- confirmed or completed; anyone else gets null. Run after 20261224000030_personal_ai_context.sql.
begin;

create or replace function public.ride_vehicle(p_trip_offer_id uuid)
returns jsonb language plpgsql stable security definer set search_path = ''
as $function$
declare
    v_user uuid := auth.uid();
    v_driver uuid;
begin
    if v_user is null then raise exception 'Sign in first'; end if;
    select driver_id into v_driver from public.trip_offers where trip_offer_id = p_trip_offer_id;
    if v_driver is null then return null; end if;
    if v_driver <> v_user and not exists (
        select 1 from public.bookings b
        where b.trip_offer_id = p_trip_offer_id and b.passenger_id = v_user and b.status in ('confirmed', 'completed')
    ) then
        return null;
    end if;
    return (
        select jsonb_build_object(
            'model', nullif(btrim(u."vehicleModel"), ''),
            'colour', nullif(btrim(u.vehicle_colour), ''),
            'type', nullif(btrim(u.vehicle_type), ''),
            'plate', nullif(btrim(u."vehiclePlate"), ''))
        from public.users u where u."usersId" = v_driver
    );
end;
$function$;
revoke all on function public.ride_vehicle(uuid) from public, anon;
grant execute on function public.ride_vehicle(uuid) to authenticated;

commit;
