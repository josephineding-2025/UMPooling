-- Fix (22 Dec 2026): an older 2-argument respond_booking(uuid, boolean) from migration 18 was
-- still present next to the 3-argument version from migrations 20/21, so PostgREST could not
-- choose ("Could not choose the best candidate function") and accepting a booking failed.
-- Keep only respond_booking(uuid, boolean, numeric default null).
-- Run after 20261222000021_passenger_accepts_price.sql.
begin;
drop function if exists public.respond_booking(uuid, boolean);
commit;
