-- FR3.2: a driver cancels an open or full offer before the trip starts.
-- The app calls public.cancel_offer() (RideRepository.cancelTripOffer). Clients cannot update
-- trip_offers.status directly (see 20261115000007). Confirmed bookings on the offer are cancelled too.
-- Run after 20261210000015_submit_trip_rating.sql.
begin;

create or replace function public.cancel_offer(p_trip_offer_id uuid)
returns void
language plpgsql
security definer
set search_path = ''
as $function$
declare
    v_user uuid := auth.uid();
    v_offer public.trip_offers%rowtype;
begin
    if v_user is null then
        raise exception 'Sign in first';
    end if;

    -- Lock the offer first, using the same lock order as booking operations.
    select *
    into v_offer
    from public.trip_offers
    where trip_offer_id = p_trip_offer_id
    for update;

    if not found then
        raise exception 'Trip offer not found';
    end if;

    if v_offer.driver_id is distinct from v_user then
        raise exception 'Only the driver can cancel this offer';
    end if;

    if v_offer.status::text not in ('open', 'full') then
        raise exception 'Only an open or full offer can be cancelled';
    end if;

    -- Never cancel an offer after its trip has started.
    if exists (
        select 1
        from public.trips t
        where t.trip_offer_id = p_trip_offer_id
          and t.status::text <> 'cancelled'
    ) then
        raise exception 'This offer already has a started trip';
    end if;

    -- A pre-start offer must not have bookings linked to a trip.
    if exists (
        select 1
        from public.bookings b
        where b.trip_offer_id = p_trip_offer_id
          and b.trip_id is not null
    ) then
        raise exception 'This offer has bookings linked to a trip';
    end if;

    -- Cancel all outstanding confirmed bookings.
    -- Do not restore seats: the entire offer is being permanently cancelled.
    update public.bookings
    set status = 'cancelled'
    where trip_offer_id = p_trip_offer_id
      and status = 'confirmed'
      and trip_id is null;

    -- Close the offer permanently.
    update public.trip_offers
    set status = 'cancelled'::public.offer_status
    where trip_offer_id = p_trip_offer_id;
end;
$function$;

revoke all on function public.cancel_offer(uuid)
from public, anon;

grant execute on function public.cancel_offer(uuid)
to authenticated;

commit;
