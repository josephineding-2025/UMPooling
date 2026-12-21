
-- FR2.2: Cancel trip offer regression tests.
-- Run only through the isolated local test runner.

begin;

do $$
declare
    v_driver uuid := gen_random_uuid();
    v_passenger uuid := gen_random_uuid();
    v_other_user uuid := gen_random_uuid();

    v_offer_id uuid;
    v_started_offer_id uuid;
    v_started_trip_id uuid;
    v_booking_id uuid;

    v_offer_status text;
    v_booking_status text;
begin
    -- Create test users. The Auth trigger creates their public profiles.
    insert into auth.users(id, email) values
        (v_driver, 'cancel-driver-' || v_driver || '@siswa.um.edu.my'),
        (v_passenger, 'cancel-passenger-' || v_passenger || '@siswa.um.edu.my'),
        (v_other_user, 'cancel-other-' || v_other_user || '@siswa.um.edu.my');

    -- Create an open offer for the driver.
    insert into public.trip_offers (
        driver_id,
        origin_geo,
        destination_geo,
        cost_per_seat,
        available_seats,
        departure_time,
        distance_km
    )
    values (
        v_driver,
        st_setsrid(st_makepoint(101.65, 3.12), 4326)::geography,
        st_setsrid(st_makepoint(101.66, 3.13), 4326)::geography,
        2,
        2,
        now() + interval '1 hour',
        10
    )
    returning trip_offer_id into v_offer_id;

    -- Create a confirmed booking.
    perform set_config('request.jwt.claim.sub', v_passenger::text, true);

    v_booking_id := public.book_seat_transaction(
        v_offer_id,
        v_passenger,
        1,
        101.65,
        3.12
    );

    -- TEST 1: Another user cannot cancel the driver's offer.
    perform set_config('request.jwt.claim.sub', v_other_user::text, true);

    begin
        perform public.cancel_offer(v_offer_id);
        raise exception 'TEST FAILED: another user cancelled the offer';
    exception
        when others then
            if sqlerrm = 'TEST FAILED: another user cancelled the offer' then
                raise;
            end if;
            if sqlerrm <> 'Only the driver can cancel this offer' then
                raise;
            end if;
    end;

    -- TEST 2: The driver can cancel their own offer.
    perform set_config('request.jwt.claim.sub', v_driver::text, true);
    perform public.cancel_offer(v_offer_id);

    select status::text
    into v_offer_status
    from public.trip_offers
    where trip_offer_id = v_offer_id;

    if v_offer_status <> 'cancelled' then
        raise exception 'TEST FAILED: offer was not cancelled';
    end if;

    -- TEST 3: Confirmed bookings are cancelled with the offer.
    select status
    into v_booking_status
    from public.bookings
    where booking_id = v_booking_id;

    if v_booking_status <> 'cancelled' then
        raise exception 'TEST FAILED: confirmed booking was not cancelled';
    end if;

    -- TEST 4: An already-cancelled offer cannot be cancelled again.
    begin
        perform public.cancel_offer(v_offer_id);
        raise exception 'TEST FAILED: repeated cancellation was accepted';
    exception
        when others then
            if sqlerrm = 'TEST FAILED: repeated cancellation was accepted' then
                raise;
            end if;
            if sqlerrm <> 'Only an open or full offer can be cancelled' then
                raise;
            end if;
    end;

    -- Create another offer for the started-trip test.
    insert into public.trip_offers (
        driver_id,
        origin_geo,
        destination_geo,
        cost_per_seat,
        available_seats,
        departure_time,
        distance_km
    )
    values (
        v_driver,
        st_setsrid(st_makepoint(101.65, 3.12), 4326)::geography,
        st_setsrid(st_makepoint(101.66, 3.13), 4326)::geography,
        2,
        1,
        now() + interval '1 hour',
        10
    )
    returning trip_offer_id into v_started_offer_id;

    -- Book the second offer.
    perform set_config('request.jwt.claim.sub', v_passenger::text, true);

    perform public.book_seat_transaction(
        v_started_offer_id,
        v_passenger,
        1,
        101.65,
        3.12
    );

    -- Start the trip as the driver.
    perform set_config('request.jwt.claim.sub', v_driver::text, true);

    v_started_trip_id := public.start_trip(v_started_offer_id);

    -- TEST 5: An offer with a started trip cannot be cancelled.
    begin
        perform public.cancel_offer(v_started_offer_id);
        raise exception 'TEST FAILED: started trip offer was cancelled';
    exception
        when others then
            if sqlerrm = 'TEST FAILED: started trip offer was cancelled' then
                raise;
            end if;
            if sqlerrm <> 'This offer already has a started trip' then
                raise;
            end if;
    end;

    -- TEST 6: Unauthenticated users cannot cancel an offer.
    perform set_config('request.jwt.claim.sub', '', true);

    begin
        perform public.cancel_offer(v_started_offer_id);
        raise exception 'TEST FAILED: unauthenticated cancellation was accepted';
    exception
        when others then
            if sqlerrm = 'TEST FAILED: unauthenticated cancellation was accepted' then
                raise;
            end if;
            if sqlerrm <> 'Sign in first' then
                raise;
            end if;
    end;

    raise notice 'CANCEL OFFER TESTS PASSED';
end;
$$;

rollback;
