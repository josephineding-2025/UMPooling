# Trip lifecycle

Owner: Member 6 (defines), Member 2 (implements). Status: DRAFT written from the implemented database functions (migrations 7, 10, 12 and 15) and `docs/schema.md`. Owners should check it against the live project.

This is the shared contract for FR3.2 (reservation and completion), FR4.1 (trip record), FR4.3 (ratings) and FR5.3 (CO2 and tier). Only the database functions below change trips, offers and bookings. Clients cannot write those tables directly.

## 1. States

| Object | Database states | Meaning |
|---|---|---|
| Offer (`trip_offers.status`) | open, full, cancelled, completed | A driver's offered ride. `open` accepts bookings. `full` means no seats left or the trip has started. |
| Booking (`bookings.status`) | confirmed, completed, no_show, cancelled | A passenger's reserved seats on an offer. |
| Trip (`trips.status`) | scheduled, in_progress, completed, cancelled | The journey itself. A trip row is created when the driver starts it, so `scheduled` is not used yet. |
| Ride request (`ride_requests.status`) | PENDING, SUCCESS, ERROR (uppercase) | A passenger's request for a future ride. A cancelled request is stored as ERROR because there is no CANCELLED label. |

## 2. Flow

```mermaid
stateDiagram-v2
    [*] --> OfferOpen: driver posts offer
    OfferOpen --> BookingConfirmed: passenger books (book_seat_transaction / book_seat_with_quote)
    BookingConfirmed --> BookingCancelled: passenger cancels before start (cancel_booking), seats restored once
    OfferOpen --> TripInProgress: driver starts (start_trip)
    BookingConfirmed --> TripInProgress: linked to the trip
    TripInProgress --> BookingCompleted: passenger confirms end (confirm_trip_end)
    TripInProgress --> TripCancelled: driver cancels (cancel_trip)
    BookingCompleted --> TripCompleted: driver completes (complete_trip)
    TripInProgress --> TripCompleted: driver completes (complete_trip)
    TripCompleted --> [*]: CO2, totals, tier and ratings
```

| Step | Who | Function | Result |
|---|---|---|---|
| 1. Offer | Driver | insert into trip_offers (cap enforced by a trigger) | Offer `open` |
| 2. Book | Passenger | `book_seat_transaction` or `book_seat_with_quote` | Booking `confirmed`, seats reduced in one transaction, ticket snapshot taken (price, route, departure, reference). Repeating the same request returns the same ticket and takes no extra seat. |
| 2b. Cancel booking | Passenger | `cancel_booking` | Only before the trip starts. Booking `cancelled`, seats restored exactly once. |
| 3. Start | Driver | `start_trip(offer)` | Needs at least one confirmed booking, allowed from 2 hours before departure. Trip `in_progress`, bookings linked, offer `full`. Distance, vehicle type and fuel category are copied onto the trip. |
| 4. Confirm end | Each passenger | `confirm_trip_end(trip)` | Their booking becomes `completed`. |
| 5. Complete | Driver | `complete_trip(trip)` | Needs at least one confirmed passenger. Others become `no_show`. Trip `completed`, `end_time` set, `confirmed_passenger_count` stored, offer `completed`. Repeating the call does not credit twice. |
| 5b. Cancel trip | Driver | `cancel_trip(trip)` | Only while in progress. Trip and offer `cancelled`, bookings `cancelled`. |
| 6. Impact | Server | impact functions (migration 10) | On completion the server estimates CO2 from distance, passengers, vehicle type and fuel category, writes an event and per-user credits, updates personal totals and the Green Commuter Tier, and feeds the anonymised group tables. |
| 7. Rate | Driver and passengers | `submit_trip_rating` (migration 15) | Only on a completed trip. A passenger who completed it rates the driver, or the driver rates a passenger who completed it. One rating per pair. The average becomes `users.trust_rating`. |

## 3. Rules that protect the data

- A seat cannot be double booked: the offer row is locked while the booking is created and seats are reduced.
- Distance, CO2 and tiers are computed on the server, never accepted from the phone.
- A trip must have at least one confirmed passenger to count. No-shows are recorded as `no_show` and earn nothing.
- Counting limits for CO2 credit (minimum distance, a daily cap per user) belong to the impact functions in migration 10, not to the app.
- Ratings come only from people who took part, and not from no-shows.
- SOS needs a trip: `sos_alerts.trip_id` is required.

## 4. Trip record (FR4.1)

The trip record is the `trips` row plus its bookings. It holds trip ID, vehicle plate snapshot, origin and destination zones, driver and passenger IDs, and start and end time. It is readable only by the trip's participants and authorised staff roles. Retention is proposed in `docs/trip-record-retention-proposal.md`.

## 5. Tests

| Test | File |
|---|---|
| Full lifecycle in a rolled-back transaction | `supabase/checks/01_trip_lifecycle_test.sql` |
| Booking, quote and cancellation rules | `supabase/tests/03_booking_matching_test.sql` |
| Completion accounting and privacy thresholds | `supabase/tests/02_accounting_test.sql` |
| Ratings rules | `supabase/tests/07_trip_rating_test.sql` |

## 6. Known open points

- An offer cancel button exists in the app, but offers can only change status through functions. A `cancel_offer` function is still needed (Member 2).
- A passenger cannot rebook an offer after cancelling, because bookings are unique per offer and passenger.
- `scheduled` is unused. Decide whether to remove it or use it for confirmed future trips.
