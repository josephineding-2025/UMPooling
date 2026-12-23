-- FR5.3(c) (23 Dec 2026): weekly campus totals for the staff analyst report.
-- One row per week with at least 5 distinct commuters, so no week can point to a person.
-- Staff analysts only (is_staff_analyst); everyone else gets no rows.
begin;

create or replace function public.staff_impact_weeks(p_from date, p_to date)
returns table(
    week_start date,
    active_user_count bigint,
    trip_count bigint,
    total_distance_km numeric,
    total_co2_saved_kg numeric
)
language sql stable security definer set search_path = ''
as $$
    with users_per_week as (
        select c.week_start, count(distinct c.user_id) as users
        from public.trip_impact_credits c
        where c.week_start between p_from and p_to
        group by c.week_start
    )
    select e.week_start, u.users, count(*), sum(e.distance_km), sum(e.total_co2_kg)
    from public.trip_impact_events e
    join users_per_week u on u.week_start = e.week_start
    where public.is_staff_analyst()
      and p_to - p_from <= 400
      and e.week_start between p_from and p_to
      and u.users >= 5
    group by e.week_start, u.users
    order by e.week_start;
$$;

revoke all on function public.staff_impact_weeks(date, date) from public, anon;
grant execute on function public.staff_impact_weeks(date, date) to authenticated;

commit;
