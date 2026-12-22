-- S3 follow-up (22 Dec 2026): a passenger must agree to a price change.
-- When the driver accepts a booking at a price different from the ticket price (e.g. for a
-- different pickup point), the booking becomes 'price_proposed' with proposed_cost_per_seat, and
-- its seats stay held. The passenger answers with respond_price(): accept makes the booking
-- 'confirmed' at the proposed price; decline cancels it and frees the seats.
-- Run after 20261222000020_pickup_price_and_cap.sql.
begin;

alter table public.bookings add column if not exists proposed_cost_per_seat numeric;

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
        if p_cost_per_seat is not null and p_cost_per_seat is distinct from b.cost_per_seat_snapshot then
            if not (p_cost_per_seat between 0 and public.max_cost_per_seat()) then
                raise exception 'Cost per seat must be between 0 and RM %', public.max_cost_per_seat(); end if;
            -- A new price needs the passenger's agreement first.
            update public.bookings set status='price_proposed', proposed_cost_per_seat=p_cost_per_seat
                where booking_id=p_booking_id;
        else
            update public.bookings set status='confirmed' where booking_id=p_booking_id;
        end if;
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

create or replace function public.respond_price(p_booking_id uuid,p_accept boolean)
returns void language plpgsql security definer set search_path=''
as $function$
declare v_user uuid:=auth.uid(); b public.bookings%rowtype; o public.trip_offers%rowtype;
begin
    if v_user is null then raise exception 'Sign in first'; end if;
    select * into b from public.bookings where booking_id=p_booking_id;
    if not found or b.passenger_id is distinct from v_user then raise exception 'Booking not found'; end if;
    select * into o from public.trip_offers where trip_offer_id=b.trip_offer_id for update;
    select * into b from public.bookings where booking_id=p_booking_id for update;
    if b.status is distinct from 'price_proposed' then raise exception 'This booking is no longer waiting for you'; end if;
    if p_accept then
        if o.status::text not in ('open','full') or o.departure_time<=now() then
            raise exception 'This offer is no longer open'; end if;
        update public.bookings set status='confirmed', cost_per_seat_snapshot=proposed_cost_per_seat,
            proposed_cost_per_seat=null where booking_id=p_booking_id;
    else
        update public.bookings set status='cancelled', proposed_cost_per_seat=null where booking_id=p_booking_id;
        update public.trip_offers set available_seats=available_seats+b.seats_booked,
            status=(case when status::text='full' then 'open' else status::text end)::public.offer_status
            where trip_offer_id=o.trip_offer_id and status::text in ('open','full');
    end if;
end;
$function$;
revoke all on function public.respond_price(uuid,boolean) from public,anon;
grant execute on function public.respond_price(uuid,boolean) to authenticated;

-- A proposed price behaves like a pending booking for cancelling, offer cancellation and trip start.
create or replace function public.cancel_booking(p_booking_id uuid)
returns integer language plpgsql security definer set search_path=''
as $function$
declare v_user uuid:=auth.uid(); b public.bookings%rowtype; o public.trip_offers%rowtype;
begin
    if v_user is null then raise exception 'Sign in first'; end if;
    select * into b from public.bookings where booking_id=p_booking_id;
    if not found then raise exception 'Booking not found'; end if;
    select * into o from public.trip_offers where trip_offer_id=b.trip_offer_id for update;
    select * into b from public.bookings where booking_id=p_booking_id for update;
    if b.passenger_id is distinct from v_user then raise exception 'Only the passenger can cancel this booking'; end if;
    if b.status in ('cancelled','rejected') then return 0; end if;
    if b.status not in ('pending','price_proposed','confirmed') or b.trip_id is not null or not coalesce(o.status::text in ('open','full'),false)
        or exists(select 1 from public.trips where trip_offer_id=b.trip_offer_id and status::text<>'cancelled') then
        raise exception 'Only a booking before trip start can be cancelled'; end if;
    update public.bookings set status='cancelled', proposed_cost_per_seat=null where booking_id=p_booking_id;
    update public.trip_offers set available_seats=available_seats+b.seats_booked,status='open'::public.offer_status
        where trip_offer_id=b.trip_offer_id;
    return b.seats_booked;
end;
$function$;
revoke all on function public.cancel_booking(uuid) from public,anon;
grant execute on function public.cancel_booking(uuid) to authenticated;

create or replace function public.reject_pending_on_trip_start()
returns trigger language plpgsql security definer set search_path=''
as $function$
begin
    update public.bookings set status='rejected', proposed_cost_per_seat=null
        where trip_offer_id=new.trip_offer_id and status in ('pending','price_proposed');
    return new;
end;
$function$;

create or replace function public.cancel_offer(p_trip_offer_id uuid)
returns void language plpgsql security definer set search_path=''
as $function$
declare v_user uuid:=auth.uid(); v_offer public.trip_offers%rowtype;
begin
    if v_user is null then raise exception 'Sign in first'; end if;
    select * into v_offer from public.trip_offers where trip_offer_id=p_trip_offer_id for update;
    if not found then raise exception 'Trip offer not found'; end if;
    if v_offer.driver_id is distinct from v_user then raise exception 'Only the driver can cancel this offer'; end if;
    if v_offer.status::text not in ('open','full') then raise exception 'Only an open or full offer can be cancelled'; end if;
    if exists(select 1 from public.trips t where t.trip_offer_id=p_trip_offer_id and t.status::text<>'cancelled') then
        raise exception 'This offer already has a started trip'; end if;
    if exists(select 1 from public.bookings b where b.trip_offer_id=p_trip_offer_id and b.trip_id is not null) then
        raise exception 'This offer has bookings linked to a trip'; end if;
    update public.bookings set status='cancelled', proposed_cost_per_seat=null
        where trip_offer_id=p_trip_offer_id and status in ('pending','price_proposed','confirmed') and trip_id is null;
    update public.ride_requests set trip_offer_id=null
        where trip_offer_id=p_trip_offer_id and status::text='pending';
    update public.trip_offers set status='cancelled'::public.offer_status where trip_offer_id=p_trip_offer_id;
end;
$function$;
revoke all on function public.cancel_offer(uuid) from public,anon;
grant execute on function public.cancel_offer(uuid) to authenticated;

-- Rebooking treats a proposed price like any active booking.
create or replace function public.book_seat_with_quote(
    p_trip_offer_id uuid,p_seats integer,p_pickup_lng double precision,
    p_pickup_lat double precision,p_quote_version bigint
) returns uuid language plpgsql security definer set search_path=''
as $function$
declare o public.trip_offers%rowtype;v_user uuid:=auth.uid();
begin
    if v_user is null then raise exception 'Sign in before booking';end if;
    select * into o from public.trip_offers where trip_offer_id=p_trip_offer_id for update;
    if not found then raise exception 'Trip offer not found';end if;
    if exists(select 1 from public.bookings where trip_offer_id=p_trip_offer_id and passenger_id=v_user
        and status='price_proposed') then
        raise exception 'A booking already exists for this offer; open its ticket';end if;
    if not exists(select 1 from public.bookings where trip_offer_id=p_trip_offer_id
        and passenger_id=v_user and seats_booked=p_seats and status in('pending','confirmed','completed'))
        and o.quote_version is distinct from p_quote_version then
        raise exception 'Offer details changed; refresh before booking';end if;
    return public.book_seat_transaction(p_trip_offer_id,v_user,p_seats,p_pickup_lng,p_pickup_lat);
end;
$function$;
revoke all on function public.book_seat_with_quote(uuid,integer,double precision,double precision,bigint) from public,anon;
grant execute on function public.book_seat_with_quote(uuid,integer,double precision,double precision,bigint) to authenticated;

commit;
