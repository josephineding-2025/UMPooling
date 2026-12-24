-- Delete one UMPooling account and everything that belongs to it, so the same UM email can
-- register again (for the sign-up take in the video). Run in the Supabase SQL editor.
--
-- 1. Replace REPLACE_WITH_UM_EMAIL below with the account's email. Do not commit the edited copy:
--    the repository is public.
-- 2. Run. The whole script is one statement: if anything fails, nothing is changed.
--
-- Removed: the account (auth and profile), its offers and the trips on them, every booking by it or on
-- its offers, their messages, ratings, SOS alerts and CO2 credits, its requests, saved routes,
-- notifications and push settings. Other people who shared a trip keep their account; their CO2 totals,
-- tier and trust rating are recomputed without the removed trips.
do $$
declare fk record; n int;
begin
    create temp table target_users on commit drop as
        select id as user_id from auth.users where lower(email) = lower('REPLACE_WITH_UM_EMAIL');

    if not exists (select 1 from target_users) then raise exception 'No account matches the selection above.'; end if;

    -- What goes: the accounts' offers, the trips on those offers, and every booking on them or by them.
    create temp table t_offers on commit drop as
        select trip_offer_id from public.trip_offers where driver_id in (select user_id from target_users);
    create temp table t_trips on commit drop as
        select trip_id from public.trips
        where driver_id in (select user_id from target_users) or trip_offer_id in (select trip_offer_id from t_offers);
    create temp table t_bookings on commit drop as
        select booking_id from public.bookings
        where passenger_id in (select user_id from target_users)
           or trip_offer_id in (select trip_offer_id from t_offers) or trip_id in (select trip_id from t_trips);

    -- Who else is touched, so their totals, tiers and trust ratings can be recomputed afterwards.
    create temp table t_weeks on commit drop as
        select distinct week_start from public.trip_impact_credits
        where trip_id in (select trip_id from t_trips) or user_id in (select user_id from target_users);
    create temp table t_others on commit drop as
        select user_id from public.trip_impact_credits where trip_id in (select trip_id from t_trips)
        union select reviewee_id from public.ratings
              where trip_id in (select trip_id from t_trips) or reviewer_id in (select user_id from target_users)
        union select passenger_id from public.bookings where booking_id in (select booking_id from t_bookings);
    delete from t_others where user_id in (select user_id from target_users) or user_id is null;

    -- Other passengers' requests that one of these offers answered go back to open requests.
    update public.ride_requests set trip_offer_id = null
        where trip_offer_id in (select trip_offer_id from t_offers) and user_id not in (select user_id from target_users);

    delete from public.messages where booking_id in (select booking_id from t_bookings) or trip_id in (select trip_id from t_trips)
        or sender_id in (select user_id from target_users);
    delete from public.ratings where trip_id in (select trip_id from t_trips)
        or reviewer_id in (select user_id from target_users) or reviewee_id in (select user_id from target_users);
    delete from public.sos_alerts where trip_id in (select trip_id from t_trips) or user_id in (select user_id from target_users);
    delete from public.trip_impact_credits where trip_id in (select trip_id from t_trips) or user_id in (select user_id from target_users);
    delete from public.trip_impact_events where trip_id in (select trip_id from t_trips);
    delete from public.ride_requests where user_id in (select user_id from target_users);
    delete from public.bookings where booking_id in (select booking_id from t_bookings);
    delete from public.trips where trip_id in (select trip_id from t_trips);
    delete from public.trip_offers where trip_offer_id in (select trip_offer_id from t_offers);

    -- Any other row that points straight at these users (notifications, push settings, saved routes, ...).
    for fk in
        select con.conrelid::regclass as child, a.attname as col
        from pg_catalog.pg_constraint con
        join pg_catalog.pg_attribute a on a.attrelid = con.conrelid and a.attnum = con.conkey[1]
        where con.contype = 'f' and con.confrelid = 'public.users'::regclass and array_length(con.conkey, 1) = 1
    loop
        execute format('delete from %s where %I in (select user_id from target_users)', fk.child, fk.col);
    end loop;
    delete from public.impact_opening_balances where user_id in (select user_id from target_users);
    delete from public.users where "usersId" in (select user_id from target_users);
    delete from auth.users where id in (select user_id from target_users);

    -- Recompute everyone else who shared a trip with these accounts.
    insert into public.user_impact_stats(user_id, total_trips, total_distance_km, total_co2_saved_kg,
        current_tier_level, current_tier_name, updated_at)
    select s.user_id, s.trips, round(s.distance, 2), round(s.co2, 2), s.tier,
           (array['No Badge','Seedling','Sprout','Sapling','Tree','Forest Guardian'])[s.tier + 1], now()
    from (
        select x.*, case when x.trips >= 80 and x.co2 >= 120 then 5 when x.trips >= 40 and x.co2 >= 60 then 4
                         when x.trips >= 15 and x.co2 >= 20 then 3 when x.trips >= 5 and x.co2 >= 5 then 2
                         when x.trips >= 1 and x.co2 >= 0.5 then 1 else 0 end as tier
        from (
            select o.user_id,
                   (select count(*) from public.trip_impact_credits c where c.user_id = o.user_id and c.credited)
                       + coalesce(b.total_trips, 0) as trips,
                   (select coalesce(sum(distance_km), 0) from public.trip_impact_credits c where c.user_id = o.user_id and c.credited)
                       + coalesce(b.total_distance_km, 0) as distance,
                   (select coalesce(sum(co2_kg), 0) from public.trip_impact_credits c where c.user_id = o.user_id and c.credited)
                       + coalesce(b.total_co2_saved_kg, 0) as co2
            from (select distinct user_id from t_others) o
            left join public.impact_opening_balances b on b.user_id = o.user_id
        ) x
    ) s
    on conflict (user_id) do update set total_trips = excluded.total_trips, total_distance_km = excluded.total_distance_km,
        total_co2_saved_kg = excluded.total_co2_saved_kg, current_tier_level = excluded.current_tier_level,
        current_tier_name = excluded.current_tier_name, updated_at = now();

    update public.users u set trust_rating = (select round(avg(r.rate)::numeric, 2) from public.ratings r where r.reviewee_id = u."usersId")
        where u."usersId" in (select user_id from t_others);

    -- Rebuild the weekly faculty and college cells exactly as the completion trigger does.
    delete from public.impact_reporting_cells where week_start in (select week_start from t_weeks);
    insert into public.impact_reporting_cells
    with tagged as (
        select c.*, 'faculty'::text as group_type, faculty as group_name from public.trip_impact_credits c
            where c.week_start in (select week_start from t_weeks) and credited and faculty is not null
        union all
        select c.*, 'college'::text, residential_college from public.trip_impact_credits c
            where c.week_start in (select week_start from t_weeks) and credited and residential_college is not null
    ), counts as (
        select week_start, group_type, group_name, count(distinct user_id) as users, count(distinct trip_id) as trips, sum(co2_kg) as co2
        from tagged group by week_start, group_type, group_name
    ), trip_distances as (
        select week_start, group_type, group_name, trip_id, max(distance_km) as distance
        from tagged group by week_start, group_type, group_name, trip_id
    ), distances as (
        select week_start, group_type, group_name, sum(distance) as distance
        from trip_distances group by week_start, group_type, group_name
    ) select c.week_start, c.group_type, c.group_name, c.users, c.trips, d.distance, c.co2
      from counts c join distances d using (week_start, group_type, group_name);

    select count(*) into n from target_users;
    raise notice 'Removed % account(s) and everything that belonged to them.', n;
end $$;
