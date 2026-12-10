
# Member 6 — Sprint 2 Verification Report

**Project:** UMPooling  
**Branch:** `feature/member6-sprint2`  
**Member:** Member 6  
**Verification Date:** 10 December 2026  

## 1. Overview

This report documents the implementation verification and testing evidence for Member 6's Sprint 2 responsibilities:

- FR4.1 — Trip Records
- FR4.2 — Emergency SOS
- FR4.3 — Ratings & Reviews
- NFR1 — Performance
- NFR2 — Security & Privacy

Verification was performed through Android build checks, JVM unit tests, limited Android emulator testing, SQL migration review, and automated database regression tests.

Tests that could not be completed are explicitly identified. Successful compilation or isolated database testing is not treated as proof of full end-to-end functionality.

## 2. Test Environment

| Component | Environment |
|---|---|
| Development environment | VS Code / Windows PowerShell |
| Android testing | Android Emulator (Demo Mode) |
| Build system | Gradle |
| Unit testing | JVM unit tests |
| Database testing | PostgreSQL 16 / PostGIS Docker container |
| Test container | `umpooling-sprint2-test` |
| Database isolation | Docker `--network none` |
| Database fixture | `supabase/tests/fixtures/base_schema.sql` |
| Authentication | Stubbed for isolated SQL tests; live Android authentication unavailable |
| Source branch | `feature/member6-sprint2` |

The local database test environment used an isolated disposable container rather than the team's live Supabase project.

## 3. Android Build and JVM Unit Tests

### 3.1 Build Verification

**Command:**

`.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`

**Actual result:** BUILD SUCCESSFUL.

The merged Android application compiled successfully, and the existing JVM unit tests completed without reported failures.

**Status:** PASS.

**Evidence:** `01-jvm-tests.png`, `02-build-success.png`.

### 3.2 Ratings Unit Testing

The FR4.3 implementation includes:

- `RatingDraft.kt` — rating input and validation model.
- `RatingEligibility.kt` — review eligibility logic.
- `RatingsRepository.kt` — proposed backend rating submission integration.
- `LiveRatingScreen.kt` — rating submission interface.
- `RatingDraftTest.kt` — rating validation tests.
- `RatingEligibilityTest.kt` — rating eligibility tests.

The existing JVM test suite passed. However, JVM unit tests do not establish that the proposed Supabase rating RPC is deployed or functioning.

**Status:** PASS — Automated JVM tests.

## 4. FR4.1 — Trip Records

### 4.1 Objective

Verify that completed trip information is recorded accurately and that historical trip-related data remains consistent following changes to the original trip offer or user profile.

### 4.2 Verification Performed

The following automated database tests completed successfully:

- Trip lifecycle regression suite.
- `05_snapshot_test.sql`.
- Relevant accounting and booking regression tests.

The snapshot test verified:

1. Completed-trip route and vehicle information remains consistent for impact calculation after subsequent changes.
2. Original booking price snapshots are retained after the trip offer price changes.
3. Multi-seat occupancy does not inflate environmental impact calculations.
4. Multiple seats booked by one passenger are not counted as multiple distinct users.

The trip lifecycle regression suite also completed successfully.

### 4.3 Outstanding Verification

The following matters have not been independently verified:

- Retrieval and display of completed-trip history in the Android application.
- Completeness of all required historical trip record fields.
- End-to-end enforcement of participant-only access to trip records.
- Compliance with the proposed trip record retention period.

**Status:** PARTIALLY VERIFIED.

**Evidence:** `06-database-test-output.txt`.

## 5. FR4.2 — Emergency SOS

### 5.1 Objective

Verify SOS activation behaviour and the handling of emergency alerts within the UMPooling application.

### 5.2 Demo Mode Testing

**Test steps:**

1. Launched UMPooling in Android Emulator.
2. Accessed the SOS interface through Demo Mode.
3. Pressed and held the SOS button for approximately three seconds.
4. Observed the application response.

**Expected result:**

The demo SOS control displays an appropriate warning without falsely claiming that an actual emergency alert has been transmitted.

**Actual result:**

The application displayed:

"Preview only: no alert sent. Emergency contacts and live locations are not configured."

No emergency alert was sent.

**Result:** PASS — Demo SOS warning behaviour.

### 5.3 Limitations

The following could not be verified because the test build did not provide working authenticated live-trip access:

- Live emergency contact retrieval.
- Live location inclusion.
- Emergency message preparation for an actual trip.
- SMS/WhatsApp integration.
- Full authenticated-trip SOS workflow.

**Overall FR4.2 status:** PARTIALLY VERIFIED.

**Evidence:** `03-sos-screen.png`.

## 6. FR4.3 — Ratings & Reviews

### 6.1 Android Implementation

The Sprint 2 branch contains the Android-side ratings and reviews implementation, including:

- Rating input validation.
- Review eligibility logic.
- Trip-specific rating navigation.
- Rating submission repository.
- Rating screen implementation.
- JVM unit tests.

The Android build and existing JVM tests passed.

### 6.2 User Interface Verification

The rating interface was accessed in Demo Mode, and a screenshot was collected.

**Result:** UI screenshot captured.

This establishes visual availability of the demo rating interface, but does not establish successful submission to the backend.

### 6.3 Backend Integration

The Android repository uses a proposed Supabase RPC:

`submit_trip_rating(p_trip_id, p_reviewee_id, p_rate, p_comment)`

A search of the repository's Supabase migration files did not identify an implementation of this RPC.

The local database fixture contains a `ratings` table, but the existence of that table does not demonstrate a complete rating submission backend.

The following integration scenarios remain unverified:

- Successful rating submission after a completed trip.
- Rating persistence with the correct reviewer and reviewee.
- Prevention of duplicate ratings.
- Prevention of self-rating.
- Rejection of ratings from unrelated users.
- Recalculation of the recipient's `trust_rating`.

Backend implementation and deployment require confirmation with Member 2.

**Status:** Android implementation and automated JVM tests passed; live backend integration NOT VERIFIED.

**Evidence:** `01-jvm-tests.png`, `04-rating-screen.png`, `07-backend-integration-results.txt`.

## 7. NFR1 — Performance

### 7.1 Objective

Assess application responsiveness and runtime performance against the project's specified performance criteria.

### 7.2 Test Scenarios

The following scenarios were identified for measurement:

- Application launch.
- My Trips screen loading.
- Rating screen loading.
- SOS screen response.

### 7.3 Testing Limitations

The Android emulator was slow and intermittently unresponsive. Reliable runtime measurements were not collected.

Consequently:

- No measured application response times are reported.
- No performance averages have been calculated.
- Compliance with NFR1 acceptance thresholds has not been established.

The successful Gradle build is recorded separately and is not treated as runtime performance evidence.

**Status:** NOT VERIFIED — Runtime measurements unavailable.

**Evidence:** `05-performance-results.csv`.

## 8. NFR2 — Security & Privacy

### 8.1 Static Security Review

The following migration was inspected:

`supabase/migrations/20261115000004_access_controls.sql`

The migration defines controls including:

- Participant-only read access for trip and booking records.
- Owner-only read access for private user profiles.
- Participant-based message access restrictions.
- Revocation of direct client modification privileges for `trust_rating`.
- Restrictions on direct client writes to trip and booking records.

These findings establish the intended access-control implementation in source code.

### 8.2 Automated Database Regression Testing

Database tests were executed using an isolated PostgreSQL 16 / PostGIS Docker container with network access disabled.

All 14 migrations applied successfully.

The following tests passed:

1. Trip lifecycle regression suite.
2. `02_accounting_test.sql`.
3. `03_booking_matching_test.sql`.
4. `04_legacy_balance_test.sql`.
5. `05_snapshot_test.sql`.
6. Concurrent passengers competing for the final available seat.
7. Concurrent reservation retries and cancellation restoration.
8. Concurrent trip completions subject to the per-user daily cap.

The accounting regression tests included security and privacy assertions concerning:

- Reporting privacy thresholds.
- Unauthorised access to staff dashboard data.
- Exposure of other users' impact credits.
- Prevention of user self-promotion to staff roles.
- Anonymous access to selected impact reporting RPCs.

**Result:** PASS — Existing database regression suite.

### 8.3 Limitations

The local fixture uses stubbed Supabase authentication and network behaviour.

The completed tests do not independently establish:

- Security policy deployment to production Supabase.
- Full participant-only RLS enforcement for every trip and booking scenario.
- Ratings-specific backend authorisation.
- Emergency contact privacy across every relevant API.
- Comprehensive NFR2 compliance.

**Overall NFR2 status:** PARTIALLY VERIFIED.

**Evidence:** `06-rls-results.txt`, `06-database-test-output.txt`.

## 9. Overall Verification Summary

| Requirement | Result | Outstanding Item |
|---|---|---|
| FR4.1 Trip Records | PARTIALLY VERIFIED | History UI, field completeness, access and retention |
| FR4.2 Emergency SOS | PARTIALLY VERIFIED | Authenticated live-trip SOS workflow |
| FR4.3 Ratings & Reviews | PARTIALLY VERIFIED | Live backend submission and trust-rating integration |
| NFR1 Performance | NOT VERIFIED | Reliable runtime measurements |
| NFR2 Security & Privacy | PARTIALLY VERIFIED | Remaining security scenarios and production enforcement |

### Completed Verification

- Android compilation: PASS.
- Existing JVM unit tests: PASS.
- Demo SOS warning behaviour: PASS.
- All 14 database migrations applied successfully.
- Existing lifecycle, accounting, booking, legacy balance and snapshot SQL tests: PASS.
- Three concurrency test scenarios: PASS.
- Static review of the principal access-control migration: COMPLETED.

### Outstanding Dependencies

- Confirmation of the ratings backend RPC and deployment by Member 2.
- Availability of a working authenticated Android test environment.
- Runtime performance measurements.
- Additional FR4.1 and NFR2 verification where required.

## 10. Evidence Index

All evidence files are stored in:

`docs/testing/evidence/member6-sprint2/`

| File | Description |
|---|---|
| `01-jvm-tests.png` | JVM unit test evidence |
| `02-build-success.png` | Successful Android build |
| `03-sos-screen.png` | SOS interface in Demo Mode |
| `04-rating-screen.png` | Ratings interface screenshot |
| `05-performance-results.csv` | Performance scenarios and testing limitations |
| `06-database-test-output.txt` | Passing database regression test output |
| `06-rls-results.txt` | NFR2 security review and test summary |
| `07-backend-integration-results.txt` | FR4.3 backend integration status |

## 11. Conclusion

Member 6's Sprint 2 Android implementation has passed compilation and the existing JVM unit tests. The local database regression suite, including lifecycle, snapshot, accounting, booking and concurrency tests, also passed.

The evidence supports selected functional and security requirements but does not establish complete end-to-end compliance with FR4.1, FR4.2, FR4.3, NFR1 or NFR2.

Outstanding matters are documented as unverified or dependent on backend availability and further device testing, rather than being reported as successfully tested without supporting evidence.
