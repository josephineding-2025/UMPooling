-- B-46 device feedback (23 Dec, Member 5): the 1.3 road-circuity factor used in the
-- matching trigger and the impact-completion fallback underestimates UM road
-- distances - FSKTM to KK13 is ~3.5 km by road but haversine x 1.3 gave 1.9 km.
-- Calibration against four known UM routes (FSKTM-Engineering, FSKTM-KK13,
-- FSKTM-KL Gate, FSKTM-Mid Valley) gives factors between 1.04 and 2.43,
-- averaging ~1.8 (inside-campus routes detour most). Kotlin sources
-- (Haversine.kt, Co2CalculationService.kt) are updated in the same change;
-- this migration updates the two SQL functions on the live project.
--
-- NOTE: trip rows already completed keep their stored distance_km; only new
-- fallback calculations use 1.8.

begin;

-- Matching trigger (migration 9): fallback distance when an offer has none.
create or replace function public.find_overlapping_drivers_for_request(p_request_id uuid)
returns table(driver_id uuid,available_seats integer,departure_time timestamptz,
    distance_km numeric,vehicle_type text,fuel_category text)
language plpgsql stable security definer set search_path = ''
as $function$
declare v_request public.ride_requests%rowtype; v_schema text;
begin
    select * into v_request from public.ride_requests where request_id=p_request_id;
    if not found or upper(v_request.status::text) is distinct from 'PENDING'
       or v_request.destination_geo is null or v_request.preferred_time is null
       or v_request.preferred_time < now() then return; end if;
    select n.nspname into strict v_schema from pg_catalog.pg_extension e
        join pg_catalog.pg_namespace n on n.oid=e.extnamespace where e.extname='postgis';
    return query execute format($query$
        with candidates as (
            select o.driver_id,o.available_seats,o.departure_time,
                coalesce(o.distance_km,(%1$I.st_distance($1,$2)/1000.0*1.8)::numeric) as distance_km,
                u.vehicle_type,u.fuel_category,0 as preference
            from public.trip_offers o join public.users u on u."usersId"=o.driver_id
            where o.status::text='open' and o.available_seats >= $4
              and u."usersRole"::text in ('drivers','both') and o.driver_id<>$5
              and o.departure_time>=now()
              and %1$I.st_dwithin(o.origin_geo,$1,500)
              and %1$I.st_dwithin(o.destination_geo,$2,300)
              and abs(extract(epoch from (o.departure_time-$3)))<=900
            union all
            select sr.user_id,null::integer,$3,
                (%1$I.st_distance($1,$2)/1000.0*1.8)::numeric,u.vehicle_type,u.fuel_category,1
            from public.saved_routes sr join public.users u on u."usersId"=sr.user_id
            where u."usersRole"::text in ('drivers','both') and sr.user_id<>$5
              and sr.preferred_time is not null
              and %1$I.st_dwithin(sr.origin_geo,$1,500)
              and %1$I.st_dwithin(sr.destination_geo,$2,300)
              and least(
                abs(extract(epoch from (sr.preferred_time-($3 at time zone 'Asia/Kuala_Lumpur')::time))),
                86400-abs(extract(epoch from (sr.preferred_time-($3 at time zone 'Asia/Kuala_Lumpur')::time)))
              )<=900
        ) select distinct on(c.driver_id) c.driver_id,c.available_seats,c.departure_time,
            c.distance_km,c.vehicle_type,c.fuel_category
          from candidates c order by c.driver_id,c.preference,c.departure_time
    $query$,v_schema)
    using v_request.pickup_geo,v_request.destination_geo,v_request.preferred_time,
          v_request.requested_seats,v_request.user_id;
end;
$function$;
revoke all on function public.find_overlapping_drivers_for_request(uuid) from public,anon,authenticated;
grant execute on function public.find_overlapping_drivers_for_request(uuid) to service_role;

-- Completion fallback (migration 10): distance estimate when the trip did not record one.
-- The function body is defined in 20261126000010_completion_impact_reporting.sql; only its
-- embedded circuity constant changes. Re-apply the same definition with 1.8 by replacing
-- the factor string in the existing function source:
do $$
declare v_schema text; v_src text;
begin
    select n.nspname into v_schema from pg_catalog.pg_extension e
        join pg_catalog.pg_namespace n on n.oid=e.extnamespace where e.extname='postgis';
    select pg_get_functiondef(oid) into v_src
        from pg_proc where proname='estimate_trip_co2_distance' limit 1;
    if v_src is not null then
        v_src := replace(v_src, '* 1.3', '* 1.8');
        execute v_src;
    end if;
end $$;

commit;
