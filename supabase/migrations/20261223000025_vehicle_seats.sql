-- B-43 (23 Dec 2026): a driver records how many passengers the vehicle can take (not counting the
-- driver): 4 for most cars, up to 6 for a 7-seater, 1 for a motorcycle. Offer a Ride allows up to
-- that number, and the server refuses an offer with more seats.
-- Run after 20261223000024_driver_told_passenger_confirmed.sql.
begin;

alter table public.users add column if not exists vehicle_seats integer;
alter table public.users drop constraint if exists users_vehicle_seats_range;
alter table public.users add constraint users_vehicle_seats_range check (vehicle_seats is null or vehicle_seats between 1 and 6);
grant update (vehicle_seats) on public.users to authenticated;

-- Existing vehicles: a motorcycle takes one passenger, a car four.
update public.users set vehicle_seats = case when vehicle_type = 'motorcycle' then 1 else 4 end
    where vehicle_seats is null and vehicle_type is not null;

create or replace function public.enforce_offer_seats()
returns trigger language plpgsql security definer set search_path=''
as $function$
declare v_type text; v_seats integer;
begin
    select vehicle_type, vehicle_seats into v_type, v_seats from public.users where "usersId" = new.driver_id;
    v_seats := coalesce(v_seats, case when v_type = 'motorcycle' then 1 else 4 end);
    if new.available_seats > v_seats then
        raise exception 'Your vehicle takes at most % passenger(s)', v_seats;
    end if;
    return new;
end;
$function$;
revoke all on function public.enforce_offer_seats() from public, anon, authenticated;
drop trigger if exists enforce_offer_seats on public.trip_offers;
create trigger enforce_offer_seats before insert on public.trip_offers
    for each row execute function public.enforce_offer_seats();

commit;
