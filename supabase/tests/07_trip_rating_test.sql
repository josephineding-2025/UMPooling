begin;
-- FR4.3 submit_trip_rating. Everything rolls back. Run on a staging or disposable database only,
-- after migration 20261210000015.
do $test$
declare
    d uuid := gen_random_uuid();   -- driver
    p uuid := gen_random_uuid();   -- passenger who completes
    p3 uuid := gen_random_uuid();  -- second passenger who completes
    p2 uuid := gen_random_uuid();  -- passenger who never confirms (no-show)
    x uuid := gen_random_uuid();   -- not on the trip
    o uuid; t uuid; o2 uuid; t2 uuid;
    v numeric; n integer; failed boolean;
begin
    insert into auth.users(id, email) values
        (d, 'rating-' || d::text || '@siswa.um.edu.my'),
        (p, 'rating-' || p::text || '@siswa.um.edu.my'),
        (p3, 'rating-' || p3::text || '@siswa.um.edu.my'),
        (p2, 'rating-' || p2::text || '@siswa.um.edu.my'),
        (x, 'rating-' || x::text || '@siswa.um.edu.my');
    update public.users set "usersRole" = 'drivers' where "usersId" = d;

    -- A completed trip with three booked passengers, two of whom confirm the end.
    insert into public.trip_offers(driver_id, origin_geo, destination_geo, cost_per_seat, available_seats,
                                   departure_time, distance_km)
    values (d, st_setsrid(st_makepoint(101.65, 3.12), 4326)::geography,
            st_setsrid(st_makepoint(101.66, 3.13), 4326)::geography, 2, 4, now() + interval '1 hour', 10)
    returning trip_offer_id into o;
    perform set_config('request.jwt.claim.sub', p::text, true);
    perform public.book_seat_transaction(o, p, 1, 101.65, 3.12);
    perform set_config('request.jwt.claim.sub', p3::text, true);
    perform public.book_seat_transaction(o, p3, 1, 101.65, 3.12);
    perform set_config('request.jwt.claim.sub', p2::text, true);
    perform public.book_seat_transaction(o, p2, 1, 101.65, 3.12);
    perform set_config('request.jwt.claim.sub', d::text, true);
    t := public.start_trip(o);
    perform set_config('request.jwt.claim.sub', p::text, true);
    perform public.confirm_trip_end(t);
    perform set_config('request.jwt.claim.sub', p3::text, true);
    perform public.confirm_trip_end(t);
    perform set_config('request.jwt.claim.sub', d::text, true);
    perform public.complete_trip(t);

    -- Signed-out callers cannot run the function at all.
    if has_function_privilege('anon', 'public.submit_trip_rating(uuid,uuid,integer,text)', 'execute') then
        raise exception 'Anonymous users can call submit_trip_rating';
    end if;

    -- A passenger rates the driver; the driver's trust rating becomes that score.
    perform set_config('request.jwt.claim.sub', p::text, true);
    perform public.submit_trip_rating(t, d, 5, '  Great ride  ');
    select trust_rating into v from public.users where "usersId" = d;
    if v is distinct from 5.00 then raise exception 'First rating did not set trust_rating (got %)', v; end if;
    if not exists (select 1 from public.ratings where trip_id = t and reviewer_id = p and comment = 'Great ride') then
        raise exception 'Comment was not trimmed and stored';
    end if;

    -- The same rating cannot be sent twice.
    failed := false;
    begin perform public.submit_trip_rating(t, d, 1, null);
    exception when others then
        if sqlerrm <> 'You have already rated this person for this trip' then raise; end if;
        failed := true;
    end;
    if not failed then raise exception 'Duplicate rating accepted'; end if;

    -- A second passenger lowers the average: (5 + 4) / 2 = 4.50.
    perform set_config('request.jwt.claim.sub', p3::text, true);
    perform public.submit_trip_rating(t, d, 4, null);
    select trust_rating into v from public.users where "usersId" = d;
    if v is distinct from 4.50 then raise exception 'Average not recalculated (got %)', v; end if;

    -- The driver rates a passenger who completed the trip.
    perform set_config('request.jwt.claim.sub', d::text, true);
    perform public.submit_trip_rating(t, p, 3, null);
    select trust_rating into v from public.users where "usersId" = p;
    if v is distinct from 3.00 then raise exception 'Driver rating of passenger failed (got %)', v; end if;

    -- Rejections. Each block must fail with the expected message.
    perform set_config('request.jwt.claim.sub', p::text, true);
    failed := false;
    begin perform public.submit_trip_rating(t, p, 5, null);
    exception when others then
        if sqlerrm <> 'You cannot rate yourself' then raise; end if;
        failed := true;
    end;
    if not failed then raise exception 'Self rating accepted'; end if;

    failed := false;
    begin perform public.submit_trip_rating(t, p3, 5, null);
    exception when others then
        if sqlerrm <> 'You cannot rate this person for this trip' then raise; end if;
        failed := true;
    end;
    if not failed then raise exception 'Passenger rated another passenger'; end if;

    -- A no-show and an outsider cannot rate the driver.
    perform set_config('request.jwt.claim.sub', p2::text, true);
    failed := false;
    begin perform public.submit_trip_rating(t, d, 5, null);
    exception when others then
        if sqlerrm <> 'Only a passenger who completed this trip can rate the driver' then raise; end if;
        failed := true;
    end;
    if not failed then raise exception 'No-show passenger rated the driver'; end if;
    perform set_config('request.jwt.claim.sub', x::text, true);
    failed := false;
    begin perform public.submit_trip_rating(t, d, 5, null);
    exception when others then
        if sqlerrm <> 'Only a passenger who completed this trip can rate the driver' then raise; end if;
        failed := true;
    end;
    if not failed then raise exception 'Outsider rated the driver'; end if;

    -- The driver cannot rate a no-show or an outsider.
    perform set_config('request.jwt.claim.sub', d::text, true);
    failed := false;
    begin perform public.submit_trip_rating(t, p2, 5, null);
    exception when others then
        if sqlerrm <> 'You can only rate a passenger who completed this trip' then raise; end if;
        failed := true;
    end;
    if not failed then raise exception 'Driver rated a no-show passenger'; end if;

    -- Bad scores and an over-long comment.
    perform set_config('request.jwt.claim.sub', p::text, true);
    foreach n in array array[0, 6] loop
        failed := false;
        begin perform public.submit_trip_rating(t, d, n, null);
        exception when others then
            if sqlerrm <> 'Rating must be from 1 to 5' then raise; end if;
            failed := true;
        end;
        if not failed then raise exception 'Score % accepted', n; end if;
    end loop;
    failed := false;
    begin perform public.submit_trip_rating(t, d, 5, repeat('x', 1001));
    exception when others then
        if sqlerrm <> 'Review is too long' then raise; end if;
        failed := true;
    end;
    if not failed then raise exception 'Over-long review accepted'; end if;

    -- A trip that is still in progress cannot be rated.
    insert into public.trip_offers(driver_id, origin_geo, destination_geo, cost_per_seat, available_seats,
                                   departure_time, distance_km)
    values (d, st_setsrid(st_makepoint(101.65, 3.12), 4326)::geography,
            st_setsrid(st_makepoint(101.66, 3.13), 4326)::geography, 2, 2, now() + interval '2 hours', 10)
    returning trip_offer_id into o2;
    perform set_config('request.jwt.claim.sub', p::text, true);
    perform public.book_seat_transaction(o2, p, 1, 101.65, 3.12);
    perform set_config('request.jwt.claim.sub', d::text, true);
    t2 := public.start_trip(o2);
    perform set_config('request.jwt.claim.sub', p::text, true);
    failed := false;
    begin perform public.submit_trip_rating(t2, d, 5, null);
    exception when others then
        if sqlerrm <> 'Only a completed trip can be rated' then raise; end if;
        failed := true;
    end;
    if not failed then raise exception 'Unfinished trip was rated'; end if;

    -- Clients cannot write ratings or trust_rating directly.
    execute 'set local role authenticated';
    failed := false;
    begin insert into public.ratings(trip_id, rate, reviewer_id, reviewee_id) values (t, 5, x, d);
    exception when insufficient_privilege then failed := true; end;
    if not failed then raise exception 'Direct insert into ratings allowed'; end if;
    failed := false;
    begin update public.users set trust_rating = 5 where "usersId" = p;
    exception when insufficient_privilege then failed := true; end;
    if not failed then raise exception 'Direct trust_rating update allowed'; end if;

    -- Passenger p sees only ratings they gave or received (two), not p3's rating of the driver.
    select count(*) into n from public.ratings;
    if n <> 2 then raise exception 'Ratings visible to a participant: expected 2, got %', n; end if;
    execute 'reset role';

    raise notice 'TRIP RATING TESTS PASSED (rolled back)';
end;
$test$;
rollback;
