
-- FR4.1: Trip record security and historical snapshot tests.
-- Run only against the isolated PostgreSQL test database.
-- All test data is rolled back.

BEGIN;

DO $test$
DECLARE
    v_driver uuid := gen_random_uuid();
    v_passenger1 uuid := gen_random_uuid();
    v_passenger2 uuid := gen_random_uuid();
    v_outsider uuid := gen_random_uuid();
    v_offer uuid;
    v_trip uuid;
    v_booking1 uuid;
    v_booking2 uuid;
    v_count integer;
    v_denied boolean;
BEGIN
    -- Create four synthetic test users.
    INSERT INTO auth.users (id, email)
    VALUES
        (v_driver, 'fr41-' || v_driver || '@siswa.um.edu.my'),
        (v_passenger1, 'fr41-' || v_passenger1 || '@siswa.um.edu.my'),
        (v_passenger2, 'fr41-' || v_passenger2 || '@siswa.um.edu.my'),
        (v_outsider, 'fr41-' || v_outsider || '@siswa.um.edu.my');

    UPDATE public.users
    SET "usersRole" = 'drivers'::public.user_role,
        "vehiclePlate" = 'FR411234'
    WHERE "usersId" = v_driver;

    -- Create a valid offer with two available seats.
    INSERT INTO public.trip_offers (
        driver_id, origin_geo, destination_geo,
        cost_per_seat, available_seats, departure_time,
        origin_zone, destination_zone, distance_km
    )
    VALUES (
        v_driver,
        st_setsrid(st_makepoint(101.6500, 3.1200), 4326)::geography,
        st_setsrid(st_makepoint(101.6600, 3.1300), 4326)::geography,
        3.00, 2, now() + interval '1 hour',
        'Original Origin', 'Original Destination', 5.0
    )
    RETURNING trip_offer_id INTO v_offer;

    -- Two passengers make confirmed bookings.
    PERFORM set_config(
        'request.jwt.claim.sub', v_passenger1::text, true
    );

    v_booking1 := public.book_seat_transaction(
        v_offer, v_passenger1, 1, 101.6550, 3.1250
    );

    PERFORM set_config(
        'request.jwt.claim.sub', v_passenger2::text, true
    );

    v_booking2 := public.book_seat_transaction(
        v_offer, v_passenger2, 1, 101.6550, 3.1250
    );

    -- Driver starts the trip.
    PERFORM set_config(
        'request.jwt.claim.sub', v_driver::text, true
    );

    v_trip := public.start_trip(v_offer);

    -- Verify that trip snapshots were stored.
    IF NOT EXISTS (
        SELECT 1 FROM public.trips
        WHERE trip_id = v_trip
          AND driver_id = v_driver
          AND vehicle_plate_snapshot = 'FR411234'
          AND origin_zone = 'Original Origin'
          AND destination_zone = 'Original Destination'
          AND start_time IS NOT NULL
    ) THEN
        RAISE EXCEPTION 'FR4.1 FAIL: Trip record fields missing';
    END IF;

    -- Changing the offer must not change the trip snapshot.
    UPDATE public.trip_offers
    SET origin_zone = 'Changed Origin',
        destination_zone = 'Changed Destination'
    WHERE trip_offer_id = v_offer;

    IF NOT EXISTS (
        SELECT 1 FROM public.trips
        WHERE trip_id = v_trip
          AND origin_zone = 'Original Origin'
          AND destination_zone = 'Original Destination'
    ) THEN
        RAISE EXCEPTION 'FR4.1 FAIL: Historical snapshot changed';
    END IF;

    -- Test actual authenticated RLS access.
    EXECUTE 'SET LOCAL ROLE authenticated';

    -- TEST 1: Driver reads their trip.
    PERFORM set_config(
        'request.jwt.claim.sub', v_driver::text, true
    );

    SELECT count(*) INTO v_count
    FROM public.trips WHERE trip_id = v_trip;

    IF v_count <> 1 THEN
        RAISE EXCEPTION 'FR4.1 FAIL: Driver cannot read trip';
    END IF;

    SELECT count(*) INTO v_count
    FROM public.bookings WHERE trip_id = v_trip;

    IF v_count <> 2 THEN
        RAISE EXCEPTION 'FR4.1 FAIL: Driver booking visibility incorrect';
    END IF;

    RAISE NOTICE 'PASS: Driver can read trip and both bookings';

    -- TEST 2: First passenger reads the trip.
    PERFORM set_config(
        'request.jwt.claim.sub', v_passenger1::text, true
    );

    SELECT count(*) INTO v_count
    FROM public.trips WHERE trip_id = v_trip;

    IF v_count <> 1 THEN
        RAISE EXCEPTION 'FR4.1 FAIL: Passenger cannot read trip';
    END IF;

    SELECT count(*) INTO v_count
    FROM public.bookings WHERE trip_id = v_trip;

    IF v_count <> 1 THEN
        RAISE EXCEPTION 'FR4.1 FAIL: Passenger booking isolation';
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM public.bookings
        WHERE booking_id = v_booking1
          AND passenger_id = v_passenger1
    ) THEN
        RAISE EXCEPTION 'FR4.1 FAIL: Passenger own booking missing';
    END IF;

    IF EXISTS (
        SELECT 1 FROM public.bookings
        WHERE booking_id = v_booking2
    ) THEN
        RAISE EXCEPTION 'FR4.1 FAIL: Co-passenger booking disclosed';
    END IF;

    RAISE NOTICE 'PASS: Passenger reads trip and own booking only';

    -- TEST 3: Second passenger has equivalent access.
    PERFORM set_config(
        'request.jwt.claim.sub', v_passenger2::text, true
    );

    SELECT count(*) INTO v_count
    FROM public.trips WHERE trip_id = v_trip;

    IF v_count <> 1 THEN
        RAISE EXCEPTION 'FR4.1 FAIL: Second passenger denied trip';
    END IF;

    SELECT count(*) INTO v_count
    FROM public.bookings WHERE trip_id = v_trip;

    IF v_count <> 1 THEN
        RAISE EXCEPTION 'FR4.1 FAIL: Second passenger booking isolation';
    END IF;

    RAISE NOTICE 'PASS: Second passenger access is isolated';

    -- TEST 4: Unrelated authenticated user sees nothing.
    PERFORM set_config(
        'request.jwt.claim.sub', v_outsider::text, true
    );

    SELECT count(*) INTO v_count
    FROM public.trips WHERE trip_id = v_trip;

    IF v_count <> 0 THEN
        RAISE EXCEPTION 'FR4.1 FAIL: Outsider accessed trip';
    END IF;

    SELECT count(*) INTO v_count
    FROM public.bookings WHERE trip_id = v_trip;

    IF v_count <> 0 THEN
        RAISE EXCEPTION 'FR4.1 FAIL: Outsider accessed bookings';
    END IF;

    RAISE NOTICE 'PASS: Unrelated authenticated user denied';

    -- TEST 5: Anonymous access is denied.
    EXECUTE 'SET LOCAL ROLE anon';
    PERFORM set_config('request.jwt.claim.sub', '', true);

    v_denied := false;

    BEGIN
        SELECT count(*) INTO v_count
        FROM public.trips WHERE trip_id = v_trip;
    EXCEPTION WHEN insufficient_privilege THEN
        v_denied := true;
    END;

    IF NOT v_denied THEN
        RAISE EXCEPTION 'FR4.1 FAIL: Anonymous trip SELECT allowed';
    END IF;

    v_denied := false;

    BEGIN
        SELECT count(*) INTO v_count
        FROM public.bookings WHERE trip_id = v_trip;
    EXCEPTION WHEN insufficient_privilege THEN
        v_denied := true;
    END;

    IF NOT v_denied THEN
        RAISE EXCEPTION 'FR4.1 FAIL: Anonymous booking SELECT allowed';
    END IF;

    EXECUTE 'RESET ROLE';

    RAISE NOTICE 'PASS: Anonymous access denied';
    RAISE NOTICE 'FR4.1 RLS TESTS PASSED';
END;
$test$;

ROLLBACK;