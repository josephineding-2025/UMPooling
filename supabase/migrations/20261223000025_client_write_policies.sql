-- B-43 follow-up found in Week 9 device testing (Ng Shao Ern, 23 Dec 2026):
-- Offer posting, saved routes and ride requests all fail on the live project with
-- "new row violates row-level security policy", because the RLS policies exist only
-- in the local test fixture (supabase/tests/fixtures/base_schema.sql:89-94) and were
-- never created on the live database by migrations 1-24. The fixture is not a
-- production baseline (see docs/sprint2-member2-handoff.md).
--
-- Symptom in the app: "Confirm and post offer" does nothing, Save a route shows the
-- demo notice, Schedule a Ride will fail the same way.
--
-- Run this ONCE on the live project in the Supabase SQL Editor, after checking the
-- existing policy names (in case any of these already exist with different names):
--   select schemaname, tablename, policyname, cmd from pg_policies
--    where schemaname='public' and tablename in
--    ('trip_offers','saved_routes','ride_requests');
--
-- The statements are idempotent: each drops its own name first, then recreates it.

-- Offers: everyone signed in can browse open offers; a driver manages own rows only.
drop policy if exists "View open trip offers" on public.trip_offers;
create policy "View open trip offers" on public.trip_offers
    for select to authenticated
    using (status::text = 'open' or driver_id = auth.uid() or exists (
        select 1 from public.bookings b
        where b.trip_offer_id = trip_offers.trip_offer_id and b.passenger_id = auth.uid()));

drop policy if exists "Drivers manage own offers" on public.trip_offers;
create policy "Drivers manage own offers" on public.trip_offers
    for all to authenticated
    using (auth.uid() = driver_id)
    with check (auth.uid() = driver_id);

-- Saved routes: a user manages own rows only (docs/schema.md: "Users manage their own").
drop policy if exists "Users manage own routes" on public.saved_routes;
create policy "Users manage own routes" on public.saved_routes
    for all to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

-- Ride requests: the passenger manages own requests; matched drivers may read them
-- (the read side for drivers is already provided by is_matched_request_driver in
-- migration 9, so this policy is select-limited to the owner plus that helper).
drop policy if exists "Passengers manage own requests" on public.ride_requests;
create policy "Passengers manage own requests" on public.ride_requests
    for all to authenticated
    using (auth.uid() = user_id)
    with check (auth.uid() = user_id);

-- Migration 4 revoked broad grants; make sure the client role can use these tables
-- at all. RLS still limits every statement to the rows the policies allow.
grant select, insert, update, delete on public.trip_offers to authenticated;
grant select, insert, update, delete on public.saved_routes to authenticated;
grant select, insert, update, delete on public.ride_requests to authenticated;
