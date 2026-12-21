begin;

create table public.push_preferences (
    user_id uuid primary key references public.users("usersId") on delete cascade,
    push_enabled boolean not null default true,
    ride_requests boolean not null default true,
    booking_updates boolean not null default true,
    chat_messages boolean not null default true,
    quiet_hours boolean not null default false
);

alter table public.push_preferences enable row level security;
revoke all on public.push_preferences from public, anon, authenticated;
grant select, insert, update on public.push_preferences to authenticated;
grant select on public.push_preferences to service_role;

create policy "Read own push preferences" on public.push_preferences
    for select to authenticated using (user_id = (select auth.uid()));
create policy "Insert own push preferences" on public.push_preferences
    for insert to authenticated with check (user_id = (select auth.uid()));
create policy "Update own push preferences" on public.push_preferences
    for update to authenticated using (user_id = (select auth.uid()))
    with check (user_id = (select auth.uid()));

-- Seed from the first signed-in device's existing settings. Refresh never
-- overwrites a row already configured on this or another device.
create function public.sync_push_preferences(
    p_push_enabled boolean,
    p_ride_requests boolean,
    p_booking_updates boolean,
    p_chat_messages boolean,
    p_quiet_hours boolean,
    p_save boolean
) returns setof public.push_preferences
language plpgsql security invoker set search_path = ''
as $$
declare
    v_user uuid := auth.uid();
begin
    if v_user is null then raise exception 'Sign in first'; end if;

    insert into public.push_preferences (
        user_id, push_enabled, ride_requests, booking_updates, chat_messages, quiet_hours
    ) values (
        v_user, p_push_enabled, p_ride_requests, p_booking_updates, p_chat_messages, p_quiet_hours
    )
    on conflict (user_id) do update
    set push_enabled = excluded.push_enabled,
        ride_requests = excluded.ride_requests,
        booking_updates = excluded.booking_updates,
        chat_messages = excluded.chat_messages,
        quiet_hours = excluded.quiet_hours
    where p_save;

    return query select p.* from public.push_preferences p where p.user_id = v_user;
end;
$$;

revoke all on function public.sync_push_preferences(boolean, boolean, boolean, boolean, boolean, boolean)
    from public, anon;
grant execute on function public.sync_push_preferences(boolean, boolean, boolean, boolean, boolean, boolean)
    to authenticated;

commit;
