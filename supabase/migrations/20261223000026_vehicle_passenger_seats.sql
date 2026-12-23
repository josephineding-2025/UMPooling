-- B-43: a driver's Offer a Ride seat limit should follow the car, not the old fixed 4.
-- 5-seat car -> up to 4 passenger seats, 7-seat car -> up to 6. Motorcycles cannot carry
-- passengers on this app, so the column is null for them.
--
-- Adds users.passenger_seats (2..6, null = unknown -> the app keeps the safe default of 4)
-- and allows the client to update the new column (migration 5's grant list is per-column).
--
-- Run on the live project together with 20261223000025_client_write_policies.sql.

alter table public.users add column if not exists passenger_seats smallint
    check (passenger_seats between 2 and 6);

grant update (passenger_seats) on public.users to authenticated;
