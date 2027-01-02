-- SAMPLE OPEN RIDES FOR THE DEMO VIDEO - so Available Rides and "Find ride" list more than Hafiz's offer.
--
-- What it adds: about 25 OPEN ride offers from the sample drivers of seed_demo_data.sql, all relative to the
-- moment you run it (run it on the recording day, shortly before filming):
--   * Today, in the next 30 to 180 minutes: Pacific Star -> FSKTM (Aina's saved route, five drivers, so her
--     "Find ride" list has choices around Hafiz's time), plus rides from KK12, KK10, KK4 and Pantai Dalam.
--   * Tomorrow morning: Pacific Star -> FSKTM near 07:30 and 08:30 (the AI "suggested ride", and the voice
--     take "to FSKTM tomorrow, Pacific Star, 8.30 am"), plus a few from other places.
--   * Nothing from FSKTM to Pacific Star at all, so the 17:30 ride request in take 6 reaches only Hafiz.
--   * Nothing for Hafiz: you post his offer by hand in take 4.
--
-- Safe to run again: it first removes the open sample rides it added before (only ones nobody has booked,
-- requested or started). remove_demo_data.sql removes these rides together with the sample accounts.
-- The saved-route alert trigger is paused while the rides are inserted, so nobody gets a burst of alerts.
--
-- Run in the Supabase SQL editor AFTER seed_demo_data.sql. The work is ONE do-block: if anything fails,
-- nothing is changed. The table at the end is a separate, read-only check.
do $$
declare
    v_tomorrow date := (now() at time zone 'Asia/Kuala_Lumpur')::date + 1;
    r record; o record; t record; v_dist numeric; v_depart timestamptz; v_driver uuid; v_count int := 0;
begin
    perform set_config('search_path', 'public, extensions', true);
    if (select count(*) from auth.users where email like 'umpooling.seed.%@siswa.um.edu.my') < 30 then
        raise exception 'Run seed_demo_data.sql first: the 30 sample drivers are missing.';
    end if;

    -- Clean up an earlier run (only open rides of sample drivers that nobody has touched).
    delete from public.trip_offers x
    where x.status::text = 'open'
      and x.driver_id in (select id from auth.users where email like 'umpooling.seed.%@siswa.um.edu.my')
      and not exists (select 1 from public.bookings b where b.trip_offer_id = x.trip_offer_id)
      and not exists (select 1 from public.ride_requests q where q.trip_offer_id = x.trip_offer_id)
      and not exists (select 1 from public.trips tr where tr.trip_offer_id = x.trip_offer_id);

    alter table public.trip_offers disable trigger notify_saved_route_owners;

    -- Places (coordinates from app/src/main/assets/locations.json).
    create temp table seed_places(key text primary key, name text, lng double precision, lat double precision) on commit drop;
    insert into seed_places values
        ('kk12', 'KK12', 101.6608, 3.1249), ('kk10', 'KK10', 101.6503, 3.1308), ('kk4', 'KK4', 101.65, 3.1255),
        ('pacific_star', 'Pacific Star', 101.6385, 3.1115), ('pantai_dalam', 'Pantai Dalam', 101.6700, 3.1150),
        ('fsktm', 'FSKTM', 101.65049, 3.12841), ('engineering', 'Engineering', 101.6533, 3.1175),
        ('science', 'Science', 101.653, 3.1222), ('fbe', 'Business and Economics', 101.6475, 3.123),
        ('law', 'Law', 101.646, 3.1218);

    -- The rides: sample driver number (see seed_demo_data.sql), from, to, when, seats left, RM per seat.
    -- "mins" = minutes from now (rounded up to 5); "tomorrow" = clock time tomorrow, Malaysia time.
    create temp table seed_rides(id serial, n int, origin text, destination text, mins int, tomorrow time,
        seats int, cost numeric) on commit drop;
    insert into seed_rides(n, origin, destination, mins, tomorrow, seats, cost) values
        -- Today: Aina's saved route Pacific Star -> FSKTM, drivers who really live at Pacific Star.
        (5,  'pacific_star', 'fsktm', 40,  null, 3, 2.50),
        (6,  'pacific_star', 'fsktm', 55,  null, 2, 2.00),  -- hybrid
        (7,  'pacific_star', 'fsktm', 75,  null, 1, 3.00),
        (8,  'pacific_star', 'fsktm', 100, null, 3, 2.50),
        (27, 'pacific_star', 'fsktm', 130, null, 2, 3.50),
        -- Today: other routes.
        (1,  'kk12', 'fsktm', 30, null, 3, 1.50),
        (2,  'kk12', 'fsktm', 65, null, 2, 1.50),           -- hybrid
        (3,  'kk10', 'fsktm', 45, null, 3, 1.50),
        (4,  'kk10', 'fsktm', 90, null, 1, 2.00),
        (9,  'kk12', 'engineering', 50, null, 2, 2.00),
        (10, 'kk12', 'engineering', 110, null, 3, 2.00),    -- diesel
        (20, 'pantai_dalam', 'fsktm', 60, null, 3, 3.00),
        (21, 'pantai_dalam', 'fsktm', 120, null, 2, 3.00),
        (14, 'pantai_dalam', 'engineering', 70, null, 2, 2.50),
        (15, 'pantai_dalam', 'engineering', 140, null, 3, 2.50),
        (19, 'kk4', 'science', 85, null, 3, 1.50),
        (24, 'kk10', 'fbe', 95, null, 2, 2.00),
        (18, 'kk10', 'science', 150, null, 3, 1.50),        -- electric
        -- Going home from campus (never FSKTM -> Pacific Star).
        (2,  'fsktm', 'kk12', 150, null, 3, 1.50),
        (3,  'fsktm', 'kk10', 170, null, 2, 1.50),
        (20, 'fsktm', 'pantai_dalam', 160, null, 3, 3.00),
        -- Tomorrow morning.
        (5,  'pacific_star', 'fsktm', null, '07:25', 3, 2.50),
        (6,  'pacific_star', 'fsktm', null, '07:40', 2, 2.00),
        (7,  'pacific_star', 'fsktm', null, '08:20', 3, 3.00),
        (8,  'pacific_star', 'fsktm', null, '08:35', 2, 2.50),
        (27, 'pacific_star', 'fsktm', null, '08:50', 1, 3.50),
        (1,  'kk12', 'fsktm', null, '07:45', 3, 1.50),
        (21, 'pantai_dalam', 'fsktm', null, '08:00', 2, 3.00),
        (4,  'kk10', 'fsktm', null, '08:10', 3, 2.00);

    for r in select * from seed_rides order by id loop
        select * into o from seed_places where key = r.origin;
        select * into t from seed_places where key = r.destination;
        select id into v_driver from auth.users
            where email = format('umpooling.seed.%s@siswa.um.edu.my', lpad(r.n::text, 2, '0'));
        v_depart := case when r.mins is not null
            then to_timestamp(ceil(extract(epoch from now() + r.mins * interval '1 minute') / 300) * 300)
            else (v_tomorrow + r.tomorrow) at time zone 'Asia/Kuala_Lumpur' end;
        -- Road distance as the app estimates it (straight line x 1.8), at least 1.2 km.
        v_dist := greatest(1.2, round((6371 * 2 * asin(sqrt(power(sin(radians(t.lat - o.lat) / 2), 2)
            + cos(radians(o.lat)) * cos(radians(t.lat)) * power(sin(radians(t.lng - o.lng) / 2), 2))) * 1.8)::numeric, 2));
        -- Pickup points differ by up to about 70 m so "nearest pickup" has an order. Still well inside 500 m.
        insert into public.trip_offers(driver_id, origin_geo, destination_geo, cost_per_seat, available_seats, status,
            departure_time, origin_zone, destination_zone, distance_km)
        values (v_driver,
                format('SRID=4326;POINT(%s %s)', o.lng + ((r.id % 5) - 2) * 0.0003, o.lat + ((r.id % 3) - 1) * 0.0003)::geography,
                format('SRID=4326;POINT(%s %s)', t.lng, t.lat)::geography,
                r.cost, r.seats, 'open', v_depart, o.name, t.name, v_dist);
        v_count := v_count + 1;
    end loop;

    alter table public.trip_offers enable trigger notify_saved_route_owners;
    raise notice 'Added % open sample rides.', v_count;
end $$;

-- What the feed will list now (Malaysia time), soonest first.
select to_char(x.departure_time at time zone 'Asia/Kuala_Lumpur', 'Dy DD Mon HH24:MI') as departs,
       x.origin_zone as "from", x.destination_zone as "to", x.available_seats as seats, x.cost_per_seat as rm,
       u.display_name as driver, u.fuel_category as fuel
from public.trip_offers x join public.users u on u."usersId" = x.driver_id
where x.status::text = 'open' and x.departure_time > now()
order by x.departure_time;
