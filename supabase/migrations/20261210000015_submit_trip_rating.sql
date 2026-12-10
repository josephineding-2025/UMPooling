-- FR4.3: ratings and reviews for completed trips.
-- The app calls public.submit_trip_rating() (see RatingsRepository.kt). Clients can no longer
-- write to public.ratings or to users.trust_rating directly: every rule is checked here.
-- Apply once, after 20261207000014.
begin;

-- One rating per person per trip. Add the guarantee only if the table does not already have it
-- (docs/schema.md lists it as unique_trip_rating).
do $$
begin
    if not exists (
        select 1 from pg_index i
        where i.indrelid = 'public.ratings'::regclass and i.indisunique and i.indnatts = 3
          and (select array_agg(a.attname::text order by a.attname)
               from pg_attribute a where a.attrelid = i.indrelid and a.attnum = any(i.indkey))
              = array['reviewee_id', 'reviewer_id', 'trip_id']
    ) then
        create unique index ratings_one_per_trip_pair
            on public.ratings (trip_id, reviewer_id, reviewee_id);
    end if;
end;
$$;

-- Replace whatever policies the table had with one read policy, and close direct writes.
alter table public.ratings enable row level security;
do $$
declare v_policy text;
begin
    for v_policy in
        select policyname from pg_policies where schemaname = 'public' and tablename = 'ratings'
    loop
        execute format('drop policy %I on public.ratings', v_policy);
    end loop;
end;
$$;
revoke all on public.ratings from public, anon, authenticated;
grant select on public.ratings to authenticated;
create policy "Read ratings you gave or received" on public.ratings
    for select to authenticated
    using (reviewer_id = (select auth.uid()) or reviewee_id = (select auth.uid()));

-- Rules:
--  * the trip is completed;
--  * a passenger who completed the trip rates the driver, or the driver rates a passenger who
--    completed it (passengers do not rate each other, and no-shows cannot be rated or rate);
--  * 1 to 5 stars, optional comment of at most 1000 characters;
--  * one rating per reviewer, reviewee and trip;
--  * the reviewee's trust_rating becomes the average of all ratings they received.
create or replace function public.submit_trip_rating(
    p_trip_id uuid,
    p_reviewee_id uuid,
    p_rate integer,
    p_comment text default null
) returns void
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user uuid := auth.uid();
    v_trip public.trips%rowtype;
    v_comment text := nullif(btrim(coalesce(p_comment, '')), '');
begin
    if v_user is null then
        raise exception 'Sign in first';
    end if;
    if p_trip_id is null or p_reviewee_id is null then
        raise exception 'Trip and person are required';
    end if;
    if p_rate is null or p_rate not between 1 and 5 then
        raise exception 'Rating must be from 1 to 5';
    end if;
    if length(coalesce(v_comment, '')) > 1000 then
        raise exception 'Review is too long';
    end if;
    if p_reviewee_id = v_user then
        raise exception 'You cannot rate yourself';
    end if;

    select * into v_trip from public.trips where trip_id = p_trip_id;
    if not found or v_trip.status::text <> 'completed' then
        raise exception 'Only a completed trip can be rated';
    end if;

    if v_trip.driver_id = v_user then
        if not exists (
            select 1 from public.bookings b
            where b.trip_id = p_trip_id and b.passenger_id = p_reviewee_id and b.status = 'completed'
        ) then
            raise exception 'You can only rate a passenger who completed this trip';
        end if;
    elsif p_reviewee_id = v_trip.driver_id then
        if not exists (
            select 1 from public.bookings b
            where b.trip_id = p_trip_id and b.passenger_id = v_user and b.status = 'completed'
        ) then
            raise exception 'Only a passenger who completed this trip can rate the driver';
        end if;
    else
        raise exception 'You cannot rate this person for this trip';
    end if;

    -- Lock the reviewee's row so two ratings arriving together still give an exact average.
    perform 1 from public.users where "usersId" = p_reviewee_id for update;

    begin
        insert into public.ratings (trip_id, rate, comment, reviewer_id, reviewee_id)
        values (p_trip_id, p_rate, v_comment, v_user, p_reviewee_id);
    exception when unique_violation then
        raise exception 'You have already rated this person for this trip';
    end;

    update public.users
    set trust_rating = (
        select round(avg(r.rate)::numeric, 2) from public.ratings r where r.reviewee_id = p_reviewee_id
    )
    where "usersId" = p_reviewee_id;
end;
$function$;

revoke all on function public.submit_trip_rating(uuid, uuid, integer, text) from public, anon;
grant execute on function public.submit_trip_rating(uuid, uuid, integer, text) to authenticated;

commit;
