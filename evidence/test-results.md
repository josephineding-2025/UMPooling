## Database Regression Test Results

**Environment:** Isolated PostgreSQL 16 / PostGIS Docker container  
**Execution:** `python supabase/tests/run_local.py`

### Existing Test Results

| Test | Result |
|---|---|
| Trip lifecycle regression suite | PASS |
| 02_accounting_test.sql | PASS |
| 03_booking_matching_test.sql | PASS |
| 04_legacy_balance_test.sql | PASS |
| 05_snapshot_test.sql | PASS |
| 06_registration_email_test.sql | PASS |
| Concurrent final-seat reservation | PASS |
| Concurrent reservation retries and cancellation | PASS |
| Concurrent trip completions and daily cap | PASS |

## FR2.2 – Cancel Trip Offer

**Environment:** Isolated PostgreSQL 16 / PostGIS Docker container

**Migration:** `20261218000016_cancel_trip_offer.sql`

**Test file:** `supabase/tests/08_cancel_offer_test.sql`

**Execution:** `python supabase/tests/run_local.py`

**Results:**
- Migration applied successfully.
- Only the driver can cancel their own offer.
- Confirmed bookings are cancelled when the offer is cancelled.
- Repeated cancellation is rejected.
- Offers with started trips cannot be cancelled.
- Unauthenticated cancellation is rejected.

**Result: PASS**

## Overall Database Regression Tests

All migrations applied successfully.

All existing SQL regression tests passed.

All concurrency tests passed:
- Two independent passengers racing for the final seat.
- Concurrent reservation retries and cancellation restore once.
- Concurrent completions cannot exceed the per-user daily cap.

**Overall Result: PASS**
