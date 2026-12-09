begin;

-- Existing participant policies apply to Realtime delivery and PostgREST reads.
create index if not exists messages_booking_conversation
    on public.messages (booking_id, sent_at) where booking_id is not null;
create index if not exists messages_trip_conversation
    on public.messages (trip_id, sent_at) where trip_id is not null;
do $$
begin
    if exists (select 1 from pg_publication where pubname = 'supabase_realtime')
        and not exists (
            select 1 from pg_publication_tables
            where pubname = 'supabase_realtime' and schemaname = 'public' and tablename = 'messages'
        )
    then
        alter publication supabase_realtime add table public.messages;
    end if;
end;
$$;

-- Expose only ranked cohorts that meet the reporting privacy threshold.
create function public.community_impact_leaderboards()
returns table(group_type text, group_name text, total_co2_saved_kg numeric)
language sql stable security definer set search_path = ''
as $$
    with ranked as (
        select c.group_type, c.group_name, c.total_co2_saved_kg,
            row_number() over (
                partition by c.group_type order by c.total_co2_saved_kg desc, c.group_name
            ) as rank
        from public.impact_reporting_cells c
        where auth.uid() is not null and c.active_user_count >= 5
          and c.week_start = date_trunc('week', now() at time zone 'Asia/Kuala_Lumpur')::date
    )
    select r.group_type, r.group_name, r.total_co2_saved_kg
    from ranked r where r.rank <= 3
    order by r.group_type, r.rank;
$$;

create function public.campus_impact_summary()
returns table(trip_count bigint, total_co2_saved_kg numeric)
language sql stable security definer set search_path = ''
as $$
    select count(*), coalesce(sum(e.total_co2_kg), 0)
    from public.trip_impact_events e
    where auth.uid() is not null
    having (select count(distinct c.user_id) from public.trip_impact_credits c) >= 5;
$$;

revoke all on function public.community_impact_leaderboards(), public.campus_impact_summary()
    from public, anon;
grant execute on function public.community_impact_leaderboards(), public.campus_impact_summary()
    to authenticated;

commit;
