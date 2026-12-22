-- S3 follow-up (22 Dec 2026):
-- 1) Price range per seat is RM0 to RM8 (was up to RM5). The app's Offer a Ride slider reads
--    this value through max_cost_per_seat().
-- 2) When a passenger's pickup point differs from where the driver starts, the driver may set
--    the price for that booking while accepting it: respond_booking() takes an optional
--    p_cost_per_seat, checked against the same cap. It is stored on the booking's ticket
--    (cost_per_seat_snapshot), so the passenger sees the agreed price.
-- Run after 20261222000019_offer_on_request_booking_guard.sql.
begin;

update public.app_config set value = 8.00 where key = 'max_cost_per_seat';
insert into public.app_config (key, value) values ('max_cost_per_seat', 8.00) on conflict (key) do nothing;

drop function if exists public.respond_booking(uuid,boolean);
create or replace function public.respond_booking(p_booking_id uuid,p_accept boolean,p_cost_per_seat numeric default null)
returns void language plpgsql security definer set search_path=''
as $function$
declare v_user uuid:=auth.uid(); b public.bookings%rowtype; o public.trip_offers%rowtype;
begin
    if v_user is null then raise exception 'Sign in first'; end if;
    select * into b from public.bookings where booking_id=p_booking_id;
    if not found then raise exception 'Booking not found'; end if;
    select * into o from public.trip_offers where trip_offer_id=b.trip_offer_id for update;
    if o.driver_id is distinct from v_user then raise exception 'Only the driver can respond to this booking'; end if;
    select * into b from public.bookings where booking_id=p_booking_id for update;
    if b.status is distinct from 'pending' then raise exception 'This booking is no longer waiting for you'; end if;
    if p_accept then
        if o.status::text not in ('open','full') or o.departure_time<=now() then
            raise exception 'This offer is no longer open'; end if;
        if p_cost_per_seat is not null and not (p_cost_per_seat between 0 and public.max_cost_per_seat()) then
            raise exception 'Cost per seat must be between 0 and RM %', public.max_cost_per_seat(); end if;
        update public.bookings set status='confirmed',
            cost_per_seat_snapshot=coalesce(p_cost_per_seat, cost_per_seat_snapshot)
            where booking_id=p_booking_id;
    else
        update public.bookings set status='rejected' where booking_id=p_booking_id;
        update public.trip_offers set available_seats=available_seats+b.seats_booked,
            status=(case when status::text='full' then 'open' else status::text end)::public.offer_status
            where trip_offer_id=o.trip_offer_id and status::text in ('open','full');
    end if;
end;
$function$;
revoke all on function public.respond_booking(uuid,boolean,numeric) from public,anon;
grant execute on function public.respond_booking(uuid,boolean,numeric) to authenticated;

commit;
