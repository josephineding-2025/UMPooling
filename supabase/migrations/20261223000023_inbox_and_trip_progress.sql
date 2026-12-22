-- Test round 1 fixes (23 Dec 2026). Run after 20261222000022_drop_old_respond_booking.sql.
--
-- B-47 Notifications inbox kept on the server.
--   public.notifications holds each user's ride updates and messages. Triggers on bookings,
--   messages, ride_requests, trip_offers and trips add the rows, so every device shows the
--   same list, including what happened before install. The app reads its own rows, listens
--   for new ones over Realtime (in-app pop-ups) and marks them read with
--   mark_notifications_read(). New rows also call the push worker, except chat messages and
--   nearby ride requests, which already have their own push triggers.
--
-- B-34, B-35, B-36, B-37 Trip progress.
--   1. driver_on_the_way(offer): the driver leaves for the pickups; confirmed passengers are told.
--   2. driver_arrived(booking): the driver is at that passenger's pickup point.
--   3. confirm_pickup(booking, code): the driver types the passenger's start code (the last
--      4 digits of the matric number in the passenger's UM email; see start_code_for). The
--      passenger sees it with my_start_code(). start_trip needs at least one picked-up passenger.
--   4. Ending: each picked-up passenger confirms with confirm_trip_end; the driver confirms with
--      complete_trip. The trip is finalised (CO2 recorded) once both sides have confirmed.
--      If a passenger does not answer, the driver can finish 10 minutes after confirming;
--      picked-up passengers then count as completed. Passengers never picked up become no_show.
begin;

-- ---------------------------------------------------------------- inbox (B-47)

create table if not exists public.notifications (
    notification_id uuid primary key default gen_random_uuid(),
    user_id uuid not null references public.users("usersId") on delete cascade,
    -- What happened, e.g. 'booking_accepted'. The app turns kind + payload into localised text.
    kind text not null,
    -- English text for push and for kinds the app does not know yet.
    title text not null,
    body text not null,
    payload jsonb not null default '{}'::jsonb,
    created_at timestamptz not null default now(),
    read_at timestamptz
);
create index if not exists notifications_user_recent on public.notifications(user_id, created_at desc);
alter table public.notifications enable row level security;
revoke all on public.notifications from public, anon, authenticated;
grant select on public.notifications to authenticated;
grant select on public.notifications to service_role;
drop policy if exists "Read own notifications" on public.notifications;
create policy "Read own notifications" on public.notifications for select to authenticated
    using (user_id = (select auth.uid()));

do $$
begin
    if exists (select 1 from pg_publication where pubname = 'supabase_realtime')
       and not exists (select 1 from pg_publication_tables
           where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'notifications') then
        alter publication supabase_realtime add table public.notifications;
    end if;
end $$;

create or replace function public.mark_notifications_read(p_ids uuid[] default null)
returns integer language plpgsql security definer set search_path=''
as $function$
declare v_count integer;
begin
    if auth.uid() is null then raise exception 'Sign in first'; end if;
    update public.notifications set read_at = now()
        where user_id = auth.uid() and read_at is null and (p_ids is null or notification_id = any(p_ids));
    get diagnostics v_count = row_count;
    return v_count;
end;
$function$;
revoke all on function public.mark_notifications_read(uuid[]) from public, anon;
grant execute on function public.mark_notifications_read(uuid[]) to authenticated;

create or replace function public.add_notification(p_user uuid, p_kind text, p_title text, p_body text, p_payload jsonb)
returns void language plpgsql security definer set search_path=''
as $function$
begin
    if p_user is null then return; end if;
    insert into public.notifications(user_id, kind, title, body, payload)
        values (p_user, p_kind, p_title, p_body, coalesce(jsonb_strip_nulls(p_payload), '{}'::jsonb));
end;
$function$;
revoke all on function public.add_notification(uuid, text, text, text, jsonb) from public, anon, authenticated;

create or replace function public.display_name_of(p_user uuid)
returns text language sql stable security definer set search_path=''
as $function$
    select coalesce((select nullif(btrim(display_name), '') from public.users where "usersId" = p_user), 'Someone');
$function$;
revoke all on function public.display_name_of(uuid) from public, anon, authenticated;

-- ---------------------------------------------------------------- trip progress columns

alter table public.trip_offers add column if not exists on_the_way_at timestamptz;
alter table public.bookings add column if not exists driver_arrived_at timestamptz;
alter table public.bookings add column if not exists picked_up_at timestamptz;
alter table public.trips add column if not exists driver_ended_at timestamptz;

-- Trips already running were started without codes: their passengers count as picked up.
update public.bookings b set picked_up_at = coalesce(t.start_time, now())
    from public.trips t
    where b.trip_id = t.trip_id and t.status::text = 'in_progress' and b.status = 'confirmed' and b.picked_up_at is null;

-- ---------------------------------------------------------------- inbox triggers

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

create or replace function public.inbox_message()
returns trigger language plpgsql security definer set search_path=''
as $function$
declare
    v_sender text := public.display_name_of(new.sender_id);
    v_payload jsonb;
    r record;
begin
    v_payload := jsonb_build_object('message_id', new.message_id, 'booking_id', new.booking_id,
        'trip_id', new.trip_id, 'name', v_sender, 'preview', left(new.content, 140));
    for r in
        select b.passenger_id as user_id from public.bookings b where new.booking_id is not null and b.booking_id = new.booking_id
        union
        select o.driver_id from public.bookings b join public.trip_offers o on o.trip_offer_id = b.trip_offer_id
            where new.booking_id is not null and b.booking_id = new.booking_id
        union
        select t.driver_id from public.trips t where new.trip_id is not null and t.trip_id = new.trip_id
        union
        select b.passenger_id from public.bookings b
            where new.trip_id is not null and b.trip_id = new.trip_id and b.status in ('confirmed', 'completed')
    loop
        if r.user_id is distinct from new.sender_id then
            perform public.add_notification(r.user_id, 'message', 'New message from ' || v_sender,
                left(new.content, 140), v_payload);
        end if;
    end loop;
    return new;
exception when others then
    raise warning 'inbox_message failed: %', sqlerrm;
    return new;
end;
$function$;
revoke all on function public.inbox_message() from public, anon, authenticated;
drop trigger if exists inbox_message on public.messages;
create trigger inbox_message after insert on public.messages
    for each row execute function public.inbox_message();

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
        for r in select m.driver_id from public.find_overlapping_drivers_for_request(new.request_id) m loop
            perform public.add_notification(r.driver_id, 'ride_request_nearby', 'Ride request near your route',
                'A passenger is looking for a ride that matches your route.', v_payload);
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
drop trigger if exists inbox_ride_request_change on public.ride_requests;
create trigger inbox_ride_request_change after insert or update on public.ride_requests
    for each row execute function public.inbox_ride_request_change();

create or replace function public.inbox_offer_change()
returns trigger language plpgsql security definer set search_path=''
as $function$
declare r record;
begin
    if new.on_the_way_at is not null and old.on_the_way_at is null then
        for r in select b.booking_id, b.passenger_id from public.bookings b
            where b.trip_offer_id = new.trip_offer_id and b.status = 'confirmed' and b.picked_up_at is null
        loop
            perform public.add_notification(r.passenger_id, 'driver_on_the_way', 'Your driver is on the way',
                'Your driver has left for the pickup point.',
                jsonb_build_object('booking_id', r.booking_id, 'trip_offer_id', new.trip_offer_id,
                    'origin_zone', new.origin_zone, 'destination_zone', new.destination_zone,
                    'departure_time', new.departure_time));
        end loop;
    end if;
    return new;
exception when others then
    raise warning 'inbox_offer_change failed: %', sqlerrm;
    return new;
end;
$function$;
revoke all on function public.inbox_offer_change() from public, anon, authenticated;
drop trigger if exists inbox_offer_change on public.trip_offers;
create trigger inbox_offer_change after update of on_the_way_at on public.trip_offers
    for each row execute function public.inbox_offer_change();

create or replace function public.inbox_trip_change()
returns trigger language plpgsql security definer set search_path=''
as $function$
declare
    v_payload jsonb := jsonb_build_object('trip_id', new.trip_id, 'trip_offer_id', new.trip_offer_id,
        'origin_zone', new.origin_zone, 'destination_zone', new.destination_zone);
    r record;
begin
    if tg_op = 'INSERT' then
        -- Bookings are linked right after this insert, so find them through the offer.
        for r in select b.passenger_id from public.bookings b
            where b.trip_offer_id = new.trip_offer_id and b.status = 'confirmed'
        loop
            perform public.add_notification(r.passenger_id, 'trip_started', 'Your trip has started',
                'Have a safe ride. Hold SOS on the trip card if you need help.', v_payload);
        end loop;
        return new;
    end if;
    if new.driver_ended_at is not null and old.driver_ended_at is null and new.status::text = 'in_progress' then
        for r in select b.passenger_id from public.bookings b
            where b.trip_id = new.trip_id and b.status = 'confirmed' and b.picked_up_at is not null
        loop
            perform public.add_notification(r.passenger_id, 'trip_end_requested', 'Confirm your trip ended',
                'Your driver ended the trip. Confirm you have arrived to finish it.', v_payload);
        end loop;
    end if;
    if new.status is distinct from old.status and new.status::text in ('completed', 'cancelled') then
        for r in
            select new.driver_id as user_id
            union
            select b.passenger_id from public.bookings b where b.trip_id = new.trip_id
                and b.status in (case when new.status::text = 'completed' then 'completed' else 'cancelled' end)
        loop
            if new.status::text = 'completed' then
                perform public.add_notification(r.user_id, 'trip_completed', 'Trip completed',
                    'Thanks for carpooling. See how much CO2 you saved.', v_payload);
            elsif r.user_id is distinct from new.driver_id then
                perform public.add_notification(r.user_id, 'trip_cancelled', 'Trip cancelled',
                    'Your driver cancelled the trip.', v_payload);
            end if;
        end loop;
    end if;
    return new;
exception when others then
    raise warning 'inbox_trip_change failed: %', sqlerrm;
    return new;
end;
$function$;
revoke all on function public.inbox_trip_change() from public, anon, authenticated;
drop trigger if exists inbox_trip_change on public.trips;
create trigger inbox_trip_change after insert or update on public.trips
    for each row execute function public.inbox_trip_change();

-- Push for inbox rows. Chat messages and nearby requests keep their own push triggers.
-- Booking pushes now come from the inbox (the old insert trigger missed every status change).
drop trigger if exists notify_booking on public.bookings;
drop trigger if exists notify_notification on public.notifications;
create trigger notify_notification after insert on public.notifications
    for each row when (new.kind not in ('message', 'ride_request_nearby'))
    execute function public.notify_push();

-- ---------------------------------------------------------------- start codes (B-36)

-- The last 4 digits of the matric number in the UM email, e.g. 5876 for 25005876@siswa.um.edu.my.
-- An email with fewer than 4 digits (staff) uses the last 4 letters or digits of its name part.
create or replace function public.start_code_for(p_user uuid)
returns text language plpgsql stable security definer set search_path=''
as $function$
declare v_local text; v_digits text;
begin
    select split_part(lower(email), '@', 1) into v_local from auth.users where id = p_user;
    if v_local is null then return null; end if;
    v_digits := regexp_replace(v_local, '[^0-9]', '', 'g');
    if length(v_digits) >= 4 then return right(v_digits, 4); end if;
    return upper(right(regexp_replace(v_local, '[^a-z0-9]', '', 'g'), 4));
end;
$function$;
revoke all on function public.start_code_for(uuid) from public, anon, authenticated;

create or replace function public.my_start_code()
returns text language plpgsql stable security definer set search_path=''
as $function$
begin
    if auth.uid() is null then raise exception 'Sign in first'; end if;
    return public.start_code_for(auth.uid());
end;
$function$;
revoke all on function public.my_start_code() from public, anon;
grant execute on function public.my_start_code() to authenticated;

-- ---------------------------------------------------------------- trip progress RPCs

create or replace function public.driver_on_the_way(p_trip_offer_id uuid)
returns void language plpgsql security definer set search_path=''
as $function$
declare v_user uuid := auth.uid(); o public.trip_offers%rowtype;
begin
    if v_user is null then raise exception 'Sign in first'; end if;
    select * into o from public.trip_offers where trip_offer_id = p_trip_offer_id for update;
    if not found or o.driver_id is distinct from v_user then raise exception 'Only the driver can do this'; end if;
    if o.status::text not in ('open', 'full')
       or exists (select 1 from public.trips t where t.trip_offer_id = p_trip_offer_id and t.status::text <> 'cancelled') then
        raise exception 'This ride has already started or ended'; end if;
    if not exists (select 1 from public.bookings b where b.trip_offer_id = p_trip_offer_id and b.status = 'confirmed') then
        raise exception 'There are no confirmed passengers yet'; end if;
    if o.on_the_way_at is null then
        update public.trip_offers set on_the_way_at = now() where trip_offer_id = p_trip_offer_id;
    end if;
end;
$function$;
revoke all on function public.driver_on_the_way(uuid) from public, anon;
grant execute on function public.driver_on_the_way(uuid) to authenticated;

-- The driver's booking: confirmed, on the driver's offer, not picked up, ride not finished.
create or replace function public.driver_pickup_booking(p_booking_id uuid)
returns public.bookings language plpgsql security definer set search_path=''
as $function$
declare v_user uuid := auth.uid(); b public.bookings%rowtype; o public.trip_offers%rowtype;
begin
    if v_user is null then raise exception 'Sign in first'; end if;
    select * into b from public.bookings where booking_id = p_booking_id;
    if not found then raise exception 'Booking not found'; end if;
    select * into o from public.trip_offers where trip_offer_id = b.trip_offer_id for update;
    if o.driver_id is distinct from v_user then raise exception 'Only the driver can do this'; end if;
    select * into b from public.bookings where booking_id = p_booking_id for update;
    if b.status is distinct from 'confirmed' then raise exception 'This booking is not confirmed'; end if;
    if b.picked_up_at is not null then raise exception 'This passenger is already picked up'; end if;
    -- Open or full covers both before the start and during the trip (start_trip sets 'full').
    if o.status::text not in ('open', 'full') then raise exception 'This ride has ended'; end if;
    return b;
end;
$function$;
revoke all on function public.driver_pickup_booking(uuid) from public, anon, authenticated;

create or replace function public.driver_arrived(p_booking_id uuid)
returns void language plpgsql security definer set search_path=''
as $function$
begin
    perform public.driver_pickup_booking(p_booking_id);
    update public.bookings set driver_arrived_at = now() where booking_id = p_booking_id;
end;
$function$;
revoke all on function public.driver_arrived(uuid) from public, anon;
grant execute on function public.driver_arrived(uuid) to authenticated;

create or replace function public.confirm_pickup(p_booking_id uuid, p_code text)
returns void language plpgsql security definer set search_path=''
as $function$
declare b public.bookings%rowtype; v_code text;
begin
    b := public.driver_pickup_booking(p_booking_id);
    v_code := public.start_code_for(b.passenger_id);
    if v_code is null or upper(btrim(coalesce(p_code, ''))) is distinct from v_code then
        raise exception 'Wrong start code. Ask the passenger to show the code on their ticket'; end if;
    update public.bookings set picked_up_at = now(), driver_arrived_at = coalesce(driver_arrived_at, now())
        where booking_id = p_booking_id;
end;
$function$;
revoke all on function public.confirm_pickup(uuid, text) from public, anon;
grant execute on function public.confirm_pickup(uuid, text) to authenticated;

create or replace function public.start_trip(p_trip_offer_id uuid)
returns uuid language plpgsql security definer set search_path=''
as $function$
declare
    v_user uuid := auth.uid();
    v_offer public.trip_offers%rowtype;
    v_trip_id uuid;
    v_plate text;
begin
    if v_user is null then raise exception 'Sign in first'; end if;
    select * into v_offer from public.trip_offers where trip_offer_id = p_trip_offer_id for update;
    if not found then raise exception 'Trip offer not found'; end if;
    if v_offer.driver_id is distinct from v_user then raise exception 'Only the driver can start this trip'; end if;
    if v_offer.status::text not in ('open', 'full') then raise exception 'This offer cannot be started'; end if;
    if exists (select 1 from public.trips t where t.trip_offer_id = p_trip_offer_id and t.status::text <> 'cancelled') then
        raise exception 'This trip has already been started'; end if;
    if now() < v_offer.departure_time - interval '2 hours' then raise exception 'Too early to start this trip'; end if;
    if not exists (select 1 from public.bookings b where b.trip_offer_id = p_trip_offer_id and b.status = 'confirmed' and b.trip_id is null) then
        raise exception 'There are no confirmed bookings to start'; end if;
    if not exists (select 1 from public.bookings b where b.trip_offer_id = p_trip_offer_id and b.status = 'confirmed'
        and b.trip_id is null and b.picked_up_at is not null) then
        raise exception 'Enter a passenger''s start code before starting the trip'; end if;

    select "vehiclePlate" into v_plate from public.users where "usersId" = v_user;
    insert into public.trips (trip_offer_id, driver_id, status, start_time, origin_zone, destination_zone, distance_km, vehicle_plate_snapshot)
        values (p_trip_offer_id, v_user, 'in_progress'::public.trip_status, now(),
            v_offer.origin_zone, v_offer.destination_zone, v_offer.distance_km, v_plate)
        returning trip_id into v_trip_id;
    update public.bookings set trip_id = v_trip_id
        where trip_offer_id = p_trip_offer_id and status = 'confirmed' and trip_id is null;
    update public.trip_offers set status = 'full'::public.offer_status where trip_offer_id = p_trip_offer_id;
    return v_trip_id;
end;
$function$;
revoke all on function public.start_trip(uuid) from public, anon;
grant execute on function public.start_trip(uuid) to authenticated;

-- Internal: finish a trip once both sides have confirmed. Records CO2 through the trips trigger.
create or replace function public.finalise_trip(p_trip_id uuid)
returns integer language plpgsql security definer set search_path=''
as $function$
declare v_trip public.trips%rowtype; v_passengers integer;
begin
    select * into v_trip from public.trips where trip_id = p_trip_id for update;
    if v_trip.status::text = 'completed' then return v_trip.confirmed_passenger_count; end if;
    select coalesce(sum(seats_booked), 0) into v_passengers from public.bookings
        where trip_id = p_trip_id and status = 'completed';
    if v_passengers < 1 then raise exception 'At least one passenger must confirm the trip end first'; end if;
    update public.bookings set status = 'no_show' where trip_id = p_trip_id and status = 'confirmed';
    update public.trips set status = 'completed'::public.trip_status, end_time = now(),
        confirmed_passenger_count = v_passengers where trip_id = p_trip_id;
    update public.trip_offers set status = 'completed'::public.offer_status where trip_offer_id = v_trip.trip_offer_id;
    return v_passengers;
end;
$function$;
revoke all on function public.finalise_trip(uuid) from public, anon, authenticated;

-- Driver confirms the trip ended. Returns the passenger count once finalised, or 0 while
-- picked-up passengers still have to confirm. Calling again 10 minutes later finishes anyway.
create or replace function public.complete_trip(p_trip_id uuid)
returns integer language plpgsql security definer set search_path=''
as $function$
declare v_user uuid := auth.uid(); v_trip public.trips%rowtype; v_waiting integer;
begin
    if v_user is null then raise exception 'Sign in first'; end if;
    select * into v_trip from public.trips where trip_id = p_trip_id for update;
    if not found then raise exception 'Trip not found'; end if;
    if v_trip.driver_id is distinct from v_user then raise exception 'Only the driver can end this trip'; end if;
    if v_trip.status::text = 'completed' then return v_trip.confirmed_passenger_count; end if;
    if v_trip.status::text is distinct from 'in_progress' then raise exception 'This trip is not in progress'; end if;
    if v_trip.driver_ended_at is null then
        update public.trips set driver_ended_at = now() where trip_id = p_trip_id;
        v_trip.driver_ended_at := now();
    end if;
    select count(*) into v_waiting from public.bookings
        where trip_id = p_trip_id and status = 'confirmed' and picked_up_at is not null;
    if v_waiting = 0 then return public.finalise_trip(p_trip_id); end if;
    if v_trip.driver_ended_at <= now() - interval '10 minutes' then
        update public.bookings set status = 'completed'
            where trip_id = p_trip_id and status = 'confirmed' and picked_up_at is not null;
        return public.finalise_trip(p_trip_id);
    end if;
    return 0;
end;
$function$;
revoke all on function public.complete_trip(uuid) from public, anon;
grant execute on function public.complete_trip(uuid) to authenticated;

-- Passenger confirms the trip ended. Finalises the trip when the driver has already confirmed
-- and no other picked-up passenger is still waiting.
create or replace function public.confirm_trip_end(p_trip_id uuid)
returns void language plpgsql security definer set search_path=''
as $function$
declare v_user uuid := auth.uid(); v_trip public.trips%rowtype;
begin
    if v_user is null then raise exception 'Sign in first'; end if;
    select * into v_trip from public.trips where trip_id = p_trip_id for update;
    if not found then raise exception 'Trip not found'; end if;
    if v_trip.status::text <> 'in_progress' then raise exception 'This trip is not in progress'; end if;
    update public.bookings set status = 'completed'
        where trip_id = p_trip_id and passenger_id = v_user and status = 'confirmed' and picked_up_at is not null;
    if not found then
        if exists (select 1 from public.bookings where trip_id = p_trip_id and passenger_id = v_user and status = 'confirmed') then
            raise exception 'Your driver has not confirmed your pickup yet'; end if;
        raise exception 'You have no unconfirmed booking on this trip';
    end if;
    if v_trip.driver_ended_at is not null and not exists (select 1 from public.bookings
        where trip_id = p_trip_id and status = 'confirmed' and picked_up_at is not null) then
        perform public.finalise_trip(p_trip_id);
    end if;
end;
$function$;
revoke all on function public.confirm_trip_end(uuid) from public, anon;
grant execute on function public.confirm_trip_end(uuid) to authenticated;

commit;
