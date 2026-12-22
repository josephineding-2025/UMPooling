-- S3 (B-14, B-18, B-25): bookings wait for the driver, and drivers can offer a ride on a request.
-- 1) A passenger's booking starts as 'pending' and holds its seats. The driver accepts
--    ('confirmed') or rejects ('rejected', seats returned) with respond_booking().
-- 2) A passenger whose earlier booking on the same offer was cancelled or rejected can book
--    again (the old row is reused; bookings are unique per offer and passenger). This was a
--    cause of "Couldn't confirm your booking" (B-14).
-- 3) A driver offers one of their open offers on a passenger's ride request with
--    offer_ride_for_request(); the passenger accepts (a confirmed booking is made) or declines
--    with respond_ride_offer(). A declined request goes back to waiting for other drivers.
-- 4) Bookings still pending when the trip starts are rejected.
-- bookings.status is text, so no type change is needed. Run after 20261222000017.
begin;

-- ---------------------------------------------------------------- passenger books
create or replace function public.book_seat_transaction(
    p_trip_offer_id uuid,p_passenger_id uuid,p_seats integer,
    p_pickup_lng double precision,p_pickup_lat double precision
) returns uuid language plpgsql security definer set search_path=''
as $function$
declare
    v_user uuid:=auth.uid(); o public.trip_offers%rowtype;
    b public.bookings%rowtype; v_id uuid; v_schema text; v_rebook boolean:=false;
begin
    if v_user is null then raise exception 'Sign in before booking'; end if;
    if p_passenger_id is distinct from v_user then raise exception 'You cannot book for another user'; end if;
    if p_seats is null or p_seats<=0 then raise exception 'Seats must be a positive integer'; end if;
    if p_pickup_lng is null or not(p_pickup_lng between -180 and 180)
        or p_pickup_lat is null or not(p_pickup_lat between -90 and 90) then
        raise exception 'Valid pickup coordinates are required'; end if;
    select * into o from public.trip_offers where trip_offer_id=p_trip_offer_id for update;
    if not found then raise exception 'Trip offer not found'; end if;
    if o.driver_id=v_user then raise exception 'Drivers cannot book their own offer'; end if;
    select * into b from public.bookings where trip_offer_id=p_trip_offer_id and passenger_id=v_user for update;
    if found then
        if b.status in ('pending','confirmed','completed') then
            if b.seats_booked=p_seats then return b.booking_id; end if;
            raise exception 'A booking already exists for this offer; open its ticket';
        end if;
        v_rebook:=true; -- cancelled or rejected before
    end if;
    if o.status::text is distinct from 'open' or exists(
        select 1 from public.trips where trip_offer_id=p_trip_offer_id and status::text<>'cancelled'
    ) then raise exception 'Trip offer is not open'; end if;
    if o.departure_time<=now() then raise exception 'Trip offer has already departed'; end if;
    if o.available_seats<p_seats then raise exception 'Not enough seats available'; end if;
    select n.nspname into strict v_schema from pg_catalog.pg_extension e
        join pg_catalog.pg_namespace n on n.oid=e.extnamespace where e.extname='postgis';
    if v_rebook then
        -- Rebooking after a cancelled or rejected booking: reuse the row with a fresh ticket snapshot.
        execute format('update public.bookings set seats_booked=$2,status=''pending'',trip_id=null,
            pickup_geo=%1$I.st_setsrid(%1$I.st_makepoint($3,$4),4326)::%1$I.geography,
            cost_per_seat_snapshot=$5,origin_zone_snapshot=$6,destination_zone_snapshot=$7,departure_time_snapshot=$8
            where booking_id=$1',v_schema)
            using b.booking_id,p_seats,p_pickup_lng,p_pickup_lat,o.cost_per_seat,o.origin_zone,o.destination_zone,o.departure_time;
        v_id:=b.booking_id;
    else
        execute format('insert into public.bookings(trip_offer_id,passenger_id,seats_booked,pickup_geo,status)
            values($1,$2,$3,%1$I.st_setsrid(%1$I.st_makepoint($4,$5),4326)::%1$I.geography,''pending'') returning booking_id',v_schema)
            into v_id using p_trip_offer_id,v_user,p_seats,p_pickup_lng,p_pickup_lat;
    end if;
    -- Seats are held while the driver decides (B-18).
    update public.trip_offers set available_seats=available_seats-p_seats,
        status=(case when available_seats-p_seats=0 then 'full' else 'open' end)::public.offer_status
        where trip_offer_id=p_trip_offer_id;
    return v_id;
end;
$function$;
revoke all on function public.book_seat_transaction(uuid,uuid,integer,double precision,double precision) from public,anon;
grant execute on function public.book_seat_transaction(uuid,uuid,integer,double precision,double precision) to authenticated;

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
    if not exists(select 1 from public.bookings where trip_offer_id=p_trip_offer_id
        and passenger_id=v_user and seats_booked=p_seats and status in('pending','confirmed','completed'))
        and o.quote_version is distinct from p_quote_version then
        raise exception 'Offer details changed; refresh before booking';end if;
    return public.book_seat_transaction(p_trip_offer_id,v_user,p_seats,p_pickup_lng,p_pickup_lat);
end;
$function$;
revoke all on function public.book_seat_with_quote(uuid,integer,double precision,double precision,bigint) from public,anon;
grant execute on function public.book_seat_with_quote(uuid,integer,double precision,double precision,bigint) to authenticated;

-- ---------------------------------------------------------------- driver accepts or rejects
create or replace function public.respond_booking(p_booking_id uuid,p_accept boolean)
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
        update public.bookings set status='confirmed' where booking_id=p_booking_id;
    else
        update public.bookings set status='rejected' where booking_id=p_booking_id;
        update public.trip_offers set available_seats=available_seats+b.seats_booked,
            status=(case when status::text='full' then 'open' else status::text end)::public.offer_status
            where trip_offer_id=o.trip_offer_id and status::text in ('open','full');
    end if;
end;
$function$;
revoke all on function public.respond_booking(uuid,boolean) from public,anon;
grant execute on function public.respond_booking(uuid,boolean) to authenticated;

-- A passenger may cancel a pending or confirmed booking before the trip starts.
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
    if b.status not in ('pending','confirmed') or b.trip_id is not null or not coalesce(o.status::text in ('open','full'),false)
        or exists(select 1 from public.trips where trip_offer_id=b.trip_offer_id and status::text<>'cancelled') then
        raise exception 'Only a booking before trip start can be cancelled'; end if;
    update public.bookings set status='cancelled' where booking_id=p_booking_id;
    update public.trip_offers set available_seats=available_seats+b.seats_booked,status='open'::public.offer_status
        where trip_offer_id=b.trip_offer_id;
    return b.seats_booked;
end;
$function$;
revoke all on function public.cancel_booking(uuid) from public,anon;
grant execute on function public.cancel_booking(uuid) to authenticated;

-- Cancelling an offer also cancels bookings still waiting for the driver.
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
    update public.bookings set status='cancelled'
        where trip_offer_id=p_trip_offer_id and status in ('pending','confirmed') and trip_id is null;
    -- Requests the driver had offered this ride on go back to waiting for other drivers.
    update public.ride_requests set trip_offer_id=null
        where trip_offer_id=p_trip_offer_id and status::text='pending';
    update public.trip_offers set status='cancelled'::public.offer_status where trip_offer_id=p_trip_offer_id;
end;
$function$;
revoke all on function public.cancel_offer(uuid) from public,anon;
grant execute on function public.cancel_offer(uuid) to authenticated;

-- Bookings still pending when the trip starts can no longer be accepted.
create or replace function public.reject_pending_on_trip_start()
returns trigger language plpgsql security definer set search_path=''
as $function$
begin
    update public.bookings set status='rejected' where trip_offer_id=new.trip_offer_id and status='pending';
    return new;
end;
$function$;
revoke all on function public.reject_pending_on_trip_start() from public,anon,authenticated;
drop trigger if exists reject_pending_on_trip_start on public.trips;
create trigger reject_pending_on_trip_start after insert on public.trips
    for each row execute function public.reject_pending_on_trip_start();

-- ---------------------------------------------------------------- driver offers on a request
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
    if o.status::text<>'open' or o.departure_time<=now()
        or exists(select 1 from public.trips where trip_offer_id=o.trip_offer_id and status::text<>'cancelled') then
        raise exception 'This offer is no longer open'; end if;
    if o.available_seats<r.requested_seats then raise exception 'Not enough seats available'; end if;
    update public.ride_requests set trip_offer_id=p_trip_offer_id where request_id=p_request_id;
end;
$function$;
revoke all on function public.offer_ride_for_request(uuid,uuid) from public,anon;
grant execute on function public.offer_ride_for_request(uuid,uuid) to authenticated;

create or replace function public.respond_ride_offer(p_request_id uuid,p_accept boolean)
returns uuid language plpgsql security definer set search_path=''
as $function$
declare v_user uuid:=auth.uid(); r public.ride_requests%rowtype; o public.trip_offers%rowtype;
    b public.bookings%rowtype; v_id uuid;
begin
    if v_user is null then raise exception 'Sign in first'; end if;
    select * into r from public.ride_requests where request_id=p_request_id;
    if not found or r.user_id is distinct from v_user then raise exception 'Request not found'; end if;
    if r.trip_offer_id is null or r.status::text<>'pending' then raise exception 'There is no ride offer to answer'; end if;
    select * into o from public.trip_offers where trip_offer_id=r.trip_offer_id for update;
    select * into r from public.ride_requests where request_id=p_request_id for update;
    if not p_accept then
        -- Declined: the request waits for other drivers again.
        update public.ride_requests set trip_offer_id=null where request_id=p_request_id;
        return null;
    end if;
    if o.status::text<>'open' or o.departure_time<=now()
        or exists(select 1 from public.trips where trip_offer_id=o.trip_offer_id and status::text<>'cancelled') then
        raise exception 'This offer is no longer open'; end if;
    if o.available_seats<r.requested_seats then raise exception 'Not enough seats available'; end if;
    select * into b from public.bookings where trip_offer_id=o.trip_offer_id and passenger_id=v_user for update;
    if found and b.status in ('pending','confirmed','completed') then
        raise exception 'A booking already exists for this offer; open its ticket'; end if;
    -- The driver already agreed, so the booking is confirmed straight away.
    if found then
        update public.bookings set seats_booked=r.requested_seats,status='confirmed',trip_id=null,pickup_geo=r.pickup_geo,
            cost_per_seat_snapshot=o.cost_per_seat,origin_zone_snapshot=o.origin_zone,
            destination_zone_snapshot=o.destination_zone,departure_time_snapshot=o.departure_time
            where booking_id=b.booking_id;
        v_id:=b.booking_id;
    else
        insert into public.bookings(trip_offer_id,passenger_id,seats_booked,pickup_geo,status)
            values(o.trip_offer_id,v_user,r.requested_seats,r.pickup_geo,'confirmed') returning booking_id into v_id;
    end if;
    update public.trip_offers set available_seats=available_seats-r.requested_seats,
        status=(case when available_seats-r.requested_seats=0 then 'full' else 'open' end)::public.offer_status
        where trip_offer_id=o.trip_offer_id;
    update public.ride_requests set status='accepted' where request_id=p_request_id;
    return v_id;
end;
$function$;
revoke all on function public.respond_ride_offer(uuid,boolean) from public,anon;
grant execute on function public.respond_ride_offer(uuid,boolean) to authenticated;

-- A driver keeps seeing the requests they offered a ride on, even once they stop matching.
drop policy if exists "Offering drivers read requests" on public.ride_requests;
create policy "Offering drivers read requests" on public.ride_requests for select to authenticated
    using (trip_offer_id in (select trip_offer_id from public.trip_offers where driver_id=(select auth.uid())));

commit;
