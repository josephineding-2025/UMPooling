-- S3 (B-25): a driver cannot offer a ride on a passenger's request when that passenger already
-- has a booking on the same ride; the passenger could never accept it. Found while testing
-- migration 18. Run after 20261222000018_booking_requests_and_driver_offers.sql.
begin;

create or replace function public.offer_ride_for_request(p_request_id uuid,p_trip_offer_id uuid)
returns void language plpgsql security definer set search_path=''
as $function$
declare v_user uuid:=auth.uid(); r public.ride_requests%rowtype; o public.trip_offers%rowtype;
begin
    if v_user is null then raise exception 'Sign in first'; end if;
    select * into o from public.trip_offers where trip_offer_id=p_trip_offer_id for update;
    if not found or o.driver_id is distinct from v_user then raise exception 'Choose one of your own ride offers'; end if;
    if not public.is_matched_request_driver(p_request_id) then raise exception 'This request is not on your route'; end if;
    select * into r from public.ride_requests where request_id=p_request_id for update;
    if not found or r.status::text<>'pending' then raise exception 'This request is no longer open'; end if;
    if r.user_id=v_user then raise exception 'You cannot offer a ride on your own request'; end if;
    if r.trip_offer_id is not null then raise exception 'A driver has already offered a ride on this request'; end if;
    if exists(select 1 from public.bookings where trip_offer_id=p_trip_offer_id and passenger_id=r.user_id
        and status in ('pending','confirmed','completed')) then
        raise exception 'This passenger already has a booking on that ride'; end if;
    if o.status::text<>'open' or o.departure_time<=now()
        or exists(select 1 from public.trips where trip_offer_id=o.trip_offer_id and status::text<>'cancelled') then
        raise exception 'This offer is no longer open'; end if;
    if o.available_seats<r.requested_seats then raise exception 'Not enough seats available'; end if;
    update public.ride_requests set trip_offer_id=p_trip_offer_id where request_id=p_request_id;
end;
$function$;
revoke all on function public.offer_ride_for_request(uuid,uuid) from public,anon;
grant execute on function public.offer_ride_for_request(uuid,uuid) to authenticated;

commit;
