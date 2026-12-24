-- SAMPLE DATA FOR THE DEMO VIDEO AND NFR CHECKS - clearly labelled, removable with remove_demo_data.sql.
--
-- What it adds (all relative to the day you run it, so run it on the recording day, after 09:00):
--   * 30 sample commuters (umpooling.seed.01..30@siswa.um.edu.my, no password, cannot sign in) in five
--     faculties and three colleges. Faculty of Law and KK4 have only 3 people each, so the privacy rule
--     (groups under 5 are never shown) has something to hide.
--   * Eight weeks of completed carpools between them, growing week by week, including this week.
--   * Nine completed rides for Aina (the passenger test account) from Pacific Star to FSKTM over the last
--     four weeks, three of them last week, so her profile, tier, weekly summary and history are filled.
--
-- How: real offers, trips and bookings are inserted and each trip is then completed, so the database's
-- own completion trigger computes every CO2 credit, total, tier and leaderboard cell. Only the
-- "trip completed" inbox trigger is paused during the script, so Aina's phone gets no burst of alerts.
--
-- Run in the Supabase SQL editor. Prerequisites: exactly one user with display name 'Aina'; migrations
-- through 27. Afterwards run  select public.send_weekly_impact_summaries();  for last week's summary.
-- The Supabase SQL editor runs each statement on its own, so all the work is ONE do-block below: if anything
-- fails, nothing is changed. The table at the end is a separate, read-only check.
do $$
declare
    v_monday date := date_trunc('week', now() at time zone 'Asia/Kuala_Lumpur')::date;
    v_aina uuid := (select "usersId" from public.users where display_name = 'Aina');
    v_week date; v_day date; v_days int[]; v_start timestamptz; v_members uuid[]; v_chunk uuid[];
    v_size int; d int; w int; i int; f text; v_turn int := 0;
    pl record; v_offer uuid; v_trip uuid; v_dist numeric; o record; t record;
begin
    -- PostGIS lives in public or extensions depending on the project; find geography in either.
    perform set_config('search_path', 'public, extensions', true);
    if exists (select 1 from auth.users where email like 'umpooling.seed.%@siswa.um.edu.my') then
        raise exception 'Demo data is already loaded. Run remove_demo_data.sql first.';
    end if;
    if (select count(*) from public.users where display_name = 'Aina') <> 1 then
        raise exception 'Expected exactly one user with display name Aina (rename the passenger test account first).';
    end if;

    alter table public.trips disable trigger inbox_trip_change;

    -- Places: homes and faculties (coordinates from app/src/main/assets/locations.json).
    create temp table seed_places(key text primary key, name text, lng double precision, lat double precision) on commit drop;
    insert into seed_places values
        ('kk12', 'KK12', 101.6608, 3.1249), ('kk10', 'KK10', 101.6503, 3.1308), ('kk4', 'KK4', 101.65, 3.1255),
        ('pacific_star', 'Pacific Star', 101.6385, 3.1115), ('pantai_dalam', 'Pantai Dalam', 101.6700, 3.1150),
        ('fsktm', 'FSKTM', 101.65049, 3.12841), ('engineering', 'Engineering', 101.6533, 3.1175),
        ('science', 'Science', 101.653, 3.1222), ('fbe', 'Business and Economics', 101.6475, 3.123),
        ('law', 'Law', 101.646, 3.1218);

    -- The 30 sample commuters: number, name, faculty place, home place, college (null = off campus), fuel.
    create temp table seed_people(n int primary key, name text, faculty text, home text, college text, fuel text,
        user_id uuid) on commit drop;
    insert into seed_people(n, name, faculty, home, college, fuel) values
        (1, 'Daniel L.', 'fsktm', 'kk12', 'KK12', 'petrol'),  (2, 'Mei Ling T.', 'fsktm', 'kk12', 'KK12', 'hybrid'),
        (3, 'Arif H.', 'fsktm', 'kk10', 'KK10', 'petrol'),     (4, 'Nurul A.', 'fsktm', 'kk10', 'KK10', 'petrol'),
        (5, 'Kumar R.', 'fsktm', 'pacific_star', null, 'petrol'), (6, 'Siti Z.', 'fsktm', 'pacific_star', null, 'hybrid'),
        (7, 'Jason C.', 'fsktm', 'pacific_star', null, 'petrol'), (8, 'Farah N.', 'fsktm', 'pacific_star', null, 'petrol'),
        (9, 'Hakim M.', 'engineering', 'kk12', 'KK12', 'petrol'), (10, 'Wei Jie O.', 'engineering', 'kk12', 'KK12', 'diesel'),
        (11, 'Aisyah R.', 'engineering', 'kk10', 'KK10', 'petrol'), (12, 'Ravi S.', 'engineering', 'kk4', 'KK4', 'petrol'),
        (13, 'Chloe W.', 'engineering', 'pantai_dalam', null, 'petrol'), (14, 'Amir F.', 'engineering', 'pantai_dalam', null, 'hybrid'),
        (15, 'Li Na G.', 'engineering', 'pantai_dalam', null, 'petrol'),
        (16, 'Izzat K.', 'science', 'kk12', 'KK12', 'petrol'), (17, 'Priya D.', 'science', 'kk10', 'KK10', 'petrol'),
        (18, 'Hui Min Y.', 'science', 'kk10', 'KK10', 'electric'), (19, 'Syafiq B.', 'science', 'kk4', 'KK4', 'petrol'),
        (20, 'Grace T.', 'science', 'pantai_dalam', null, 'petrol'), (21, 'Haziq A.', 'science', 'pantai_dalam', null, 'petrol'),
        (22, 'Sofia L.', 'fbe', 'kk12', 'KK12', 'petrol'), (23, 'Irfan Z.', 'fbe', 'kk12', 'KK12', 'hybrid'),
        (24, 'Kavitha M.', 'fbe', 'kk10', 'KK10', 'petrol'), (25, 'Ethan K.', 'fbe', 'pantai_dalam', null, 'petrol'),
        (26, 'Nadia H.', 'fbe', 'pantai_dalam', null, 'petrol'), (27, 'Zul I.', 'fbe', 'pacific_star', null, 'petrol'),
        (28, 'Adam S.', 'law', 'kk4', 'KK4', 'petrol'), (29, 'Yasmin R.', 'law', 'pantai_dalam', null, 'petrol'),
        (30, 'Marcus N.', 'law', 'pantai_dalam', null, 'petrol');

    -- Accounts: the auth trigger creates each profile row (and checks the UM domain), then the profile is filled.
    update seed_people set user_id = gen_random_uuid();
    insert into auth.users(instance_id, id, aud, role, email, encrypted_password, created_at, updated_at,
        raw_app_meta_data, raw_user_meta_data)
    select '00000000-0000-0000-0000-000000000000', user_id, 'authenticated', 'authenticated',
           format('umpooling.seed.%s@siswa.um.edu.my', lpad(n::text, 2, '0')), '', now(), now(),
           '{"provider":"email","providers":["email"]}'::jsonb, '{"sample_data":true}'::jsonb
    from seed_people;
    update public.users u set display_name = p.name, faculty = fp.name, residential_college = p.college,
        residential_area = case when p.college is null then h.name end,
        "usersRole" = 'both', role_confirmed_at = now(), vehicle_type = 'car', fuel_category = p.fuel,
        "vehiclePlate" = 'SMP' || lpad(p.n::text, 4, '0'), "vehicleModel" = 'Perodua Myvi', vehicle_colour = 'Silver',
        vehicle_seats = 4
    from seed_people p join seed_places fp on fp.key = p.faculty join seed_places h on h.key = p.home
    where u."usersId" = p.user_id;

    -- Plan every trip first: driver, passengers, departure, route.
    create temp table seed_plan(id serial, driver uuid, passengers uuid[], start_at timestamptz,
        origin text, destination text) on commit drop;
    perform setseed(0.42);
    for w in reverse 7..0 loop
        v_week := v_monday - 7 * w;
        -- More shared days per week over time: 1 a week at first, then 2, then 3.
        v_days := case when w >= 5 then array[2] when w >= 2 then array[0, 3] else array[0, 2, 3] end;
        foreach d in array v_days loop
            v_day := v_week + d;
            foreach f in array array['fsktm', 'engineering', 'science', 'fbe', 'law'] loop
                select array_agg(user_id order by random()) into v_members from seed_people where faculty = f;
                -- Larger faculties miss one person some weeks; Law always stays at 3.
                if array_length(v_members, 1) >= 6 and random() < 0.4 then v_members := v_members[1:array_length(v_members, 1) - 1]; end if;
                i := 1;
                while i <= array_length(v_members, 1) loop
                    v_size := least(4, array_length(v_members, 1) - i + 1);
                    if array_length(v_members, 1) - (i + v_size) + 1 = 1 then v_size := v_size + 1; end if; -- no lone rider
                    v_chunk := v_members[i:i + v_size - 1];
                    v_start := (v_day + time '07:45' + (random() * 50)::int * interval '1 minute') at time zone 'Asia/Kuala_Lumpur';
                    if v_start < now() - interval '40 minutes' then
                        insert into seed_plan(driver, passengers, start_at, origin, destination)
                        select v_chunk[1], v_chunk[2:], v_start, p.home, p.faculty from seed_people p where p.user_id = v_chunk[1];
                    end if;
                    i := i + v_size;
                end loop;
            end loop;
        end loop;
        -- Aina: Pacific Star to FSKTM with a sample driver and one more sample rider who live there too.
        if w <= 3 then
            foreach d in array case w when 3 then array[0, 2] when 2 then array[1, 3] when 1 then array[0, 2, 4] else array[0] end loop
                v_day := v_week + d;
                v_start := (v_day + time '07:30') at time zone 'Asia/Kuala_Lumpur';
                if v_start < now() - interval '40 minutes' then
                    v_turn := v_turn + 1;
                    insert into seed_plan(driver, passengers, start_at, origin, destination)
                    select (select user_id from seed_people where n = case when v_turn % 2 = 0 then 5 else 6 end),
                           array[v_aina, (select user_id from seed_people where n = case when v_turn % 2 = 0 then 7 else 8 end)],
                           v_start, 'pacific_star', 'fsktm';
                end if;
            end loop;
        end if;
    end loop;

    -- Run the plan through the real tables; completing each trip fires the impact trigger.
    for pl in select * from seed_plan order by start_at, id loop
        select * into o from seed_places where key = pl.origin;
        select * into t from seed_places where key = pl.destination;
        -- Road distance as the app estimates it (straight line x 1.8), at least 1.2 km.
        v_dist := greatest(1.2, round((6371 * 2 * asin(sqrt(power(sin(radians(t.lat - o.lat) / 2), 2)
            + cos(radians(o.lat)) * cos(radians(t.lat)) * power(sin(radians(t.lng - o.lng) / 2), 2))) * 1.8)::numeric, 2));
        insert into public.trip_offers(driver_id, origin_geo, destination_geo, cost_per_seat, available_seats, status,
            departure_time, origin_zone, destination_zone, distance_km)
        values (pl.driver, format('SRID=4326;POINT(%s %s)', o.lng, o.lat)::geography,
                format('SRID=4326;POINT(%s %s)', t.lng, t.lat)::geography, 2.00,
                4 - cardinality(pl.passengers), 'completed', pl.start_at, o.name, t.name, v_dist)
        returning trip_offer_id into v_offer;
        insert into public.trips(trip_offer_id, driver_id, status, start_time, end_time, origin_zone, destination_zone,
            distance_km, confirmed_passenger_count, vehicle_plate_snapshot)
        select v_offer, pl.driver, 'in_progress', pl.start_at, pl.start_at + interval '20 minutes', o.name, t.name, v_dist,
               cardinality(pl.passengers), u."vehiclePlate"
        from public.users u where u."usersId" = pl.driver
        returning trip_id into v_trip;
        insert into public.bookings(trip_offer_id, trip_id, passenger_id, seats_booked, pickup_geo, status, picked_up_at)
        select v_offer, v_trip, x, 1, format('SRID=4326;POINT(%s %s)', o.lng, o.lat)::geography, 'completed', pl.start_at
        from unnest(pl.passengers) x;
        update public.trips set status = 'completed', driver_ended_at = pl.start_at + interval '20 minutes' where trip_id = v_trip;
    end loop;

    alter table public.trips enable trigger inbox_trip_change;
end $$;

-- What was loaded, per week (users counted once per week).
select e.week_start, count(distinct e.trip_id) as trips, count(distinct c.user_id) as people,
       round(sum(c.co2_kg) filter (where c.credited), 2) as co2_kg
from public.trip_impact_events e join public.trip_impact_credits c using (trip_id)
where e.trip_id in (select t.trip_id from public.trips t join auth.users a on a.id = t.driver_id
                    where a.email like 'umpooling.seed.%@siswa.um.edu.my')
group by e.week_start order by e.week_start;

