-- FR1.1, FR1.3 (B-01, B-02, B-06): every commuter confirms a role once after the first sign-in,
-- and Driver or Both needs the full vehicle (type, plate, model, colour, fuel) before the role is set.
-- users.role_confirmed_at is null until set_my_role succeeds; the app shows its role step while it
-- is null (ProfileRepository.needsRoleSetup). Existing accounts also see the step once, prefilled.
-- Run after 20261218000016_cancel_trip_offer.sql, before installing the app build that uses it.
begin;

alter table public.users add column if not exists role_confirmed_at timestamptz;
alter table public.users add column if not exists vehicle_colour text;

-- Clients may edit the colour like the other vehicle fields. role_confirmed_at stays server-only.
grant update (vehicle_colour) on public.users to authenticated;

create or replace function public.set_my_role(p_role text)
returns void
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user uuid := auth.uid();
begin
    if v_user is null then
        raise exception 'Sign in first';
    end if;
    if p_role not in ('passengers', 'drivers', 'both') then
        raise exception 'Role must be passengers, drivers or both';
    end if;
    if p_role in ('drivers', 'both') and not exists (
        select 1 from public.users u
        where u."usersId" = v_user
          and nullif(btrim(u.vehicle_type), '') is not null
          and nullif(btrim(u."vehiclePlate"), '') is not null
          and nullif(btrim(u."vehicleModel"), '') is not null
          and nullif(btrim(u.vehicle_colour), '') is not null
          and nullif(btrim(u.fuel_category), '') is not null
    ) then
        raise exception 'Add your vehicle type, plate, model, colour and fuel before choosing Driver or Both';
    end if;
    -- format %L inserts a quoted literal, which works whether usersRole is text or an enum.
    -- Staff keep their role and are never asked to confirm one.
    execute format(
        'update public.users set "usersRole" = %L, role_confirmed_at = coalesce(role_confirmed_at, now())
         where "usersId" = $1 and "usersRole"::text <> %L',
        p_role, 'staffAnalyst'
    ) using v_user;
end;
$function$;
revoke all on function public.set_my_role(text) from public, anon;
grant execute on function public.set_my_role(text) to authenticated;

commit;
