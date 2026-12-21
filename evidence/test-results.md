# Test results

Owner: Member 6. Test plan: `docs/test-plan.md`.

This document records the testing status of UMPooling's functional and non-functional requirements. Results are updated only where tests have been executed and supported by observable evidence. Tests conducted in Demo Mode and isolated databases are distinguished from live Android-to-Supabase integration tests. Unexecuted or blocked tests remain identified accordingly. Never write a result that was not observed.

Supporting evidence is stored under `evidence/screenshots/` and `evidence/test-results/`.
Build/commit under test: [record the actual tested commit]
Test date: 19 December 2026
Device: Pixel 7 Pro Android emulator
Local database: PostgreSQL/PostGIS 16, isolated Docker database
Migrations: Applied through 20261210000015 in the isolated database
Live Supabase migration status: Not verified

## Functional requirements

| Requirement | Test method (see test plan) | Result | Pass or fail | Tested by and date | Evidence file |
|---|---|---|---|---|---|
| FR1.1 UM email only | Unit tests and device: gmail rejected, UM accepted | NOT RUN | | | |
| FR1.2 Verification and password reset | Device: code email arrives, access blocked until verified, reset works. See `evidence/fr1-manual-test.md` | NOT RUN | | | |
| FR1.3 Profile, badge, tier | Device: save profile, badge, totals after a completed trip | NOT RUN | | | |
| FR2.1 Saved routes | Device: add, edit, delete a route | NOT RUN | | | |
| FR2.2 Driver notification | Device and database: request creates a push with time, seats, CO2 | NOT RUN | | | |
| FR2.3 Filterable feed | Unit tests and device: filters, sorting, CO2 on cards | NOT RUN | | | |
| FR3.1 Contribution cap | Database test and device: higher value refused | NOT RUN | | | |
| FR3.2 Reservation and completion | Database tests and device: no double booking, ticket, completion, CO2 once | NOT RUN | | | |
| FR3.3 Chat | Device, two phones: real time, participants only | NOT RUN | | | |
| FR4.1 Trip record | Database and device: participant sees it, outsider does not | Isolated SQL execution evidence available; result requires verification. Live trip-record retrieval blocked. | PARTIAL — live verification outstanding | Member 6, 19 Dec 2026 | Test: `supabase/tests/06_trip_record_access_test.sql`. Run output not saved yet: save it as `evidence/test-results/06_trip_record_access_test.txt` (UTF-8) |
| FR4.2 SOS | Device: 3 s hold, prepared message, cancel on release | TC4.2-01/02 Demo UI checks completed. Permission-denial and missing-WhatsApp preconditions verified. Live SOS handoff not verified. | PARTIAL — Demo UI only | Member 6, 19 Dec 2026 | `evidence/test-results/member6-detailed-tests.md` |
| FR4.3 Ratings | `07_trip_rating_test.sql` and device: rate, repeat refused, trust rating updates | INT-01–05 isolated SQL suite passed with exit code 0. Live Android integration blocked. | PARTIAL — isolated database PASS | Member 6, 19 Dec 2026 | `evidence/test-results/INT-01-to-05-rating-tests.txt` |
| FR5.1 Parser | Unit tests, device, and `evidence/ai-evaluation.md` | NOT RUN | | | |
| FR5.2 Grouping | Unit tests | NOT RUN | | | |
| FR5.3 Dashboard | Unit tests, device, privacy threshold test | NOT RUN | | | |

## Non-functional requirements

NFR1 and NFR2 test procedures and evidence templates have been prepared in docs/nfr1-nfr2-test-preparation.md. Actual performance and remaining security results are pending execution. Test preparation alone does not constitute a passing result.

### NFR1 Performance

| Measure | Setup | Runs | Median | 95th percentile | Worst | Target | Pass or fail | Evidence |
|---|---|---|---|---|---|---|---|---|
| Notification latency | [devices, network] | 20 | NOT RUN | | | under 5 s | | |
| Home screen load | | 10 | NOT RUN | | | under 3 s | | |
| Available Rides load | | 10 | NOT RUN | | | under 3 s | | |
| Offer details load | | 10 | NOT RUN | | | under 3 s | | |
| Ticket load | | 10 | NOT RUN | | | under 3 s | | |
| Profile load | | 10 | NOT RUN | | | under 3 s | | |
| Dashboard load | | 10 | NOT RUN | | | under 3 s | | |
| 100 concurrent users (60 s) | [tool, project tier] | 1 | NOT RUN | | | error rate under 1 percent, 95th percentile under 3 s | | |

### NFR2 Security and privacy

| Test | Expected | Result | Pass or fail | Evidence |
|---|---|---|---|---|
| Unverified account blocked | Blocked | NOT RUN | | |
| Signed-out call to booking, rating, impact and profile functions | Refused | NOT RUN | | |
| Cross-user read or edit (profile, bookings, messages, ratings) | Refused | NOT RUN | | |
| Self role change and trust rating edit | Refused | NOT RUN | | |
| Commuter opens staff view | Refused | NOT RUN | | |
| Groups under 5 hidden from leaderboards and staff cells | Hidden | NOT RUN | | |
| No secrets or `google-services.json` in repository and history | None found | NOT RUN | | |

## Automated test summary

| Suite | Command | Result | Date |
|---|---|---|---|
| Android unit tests | `./gradlew testDebugUnitTest` | [number passed, failed] | |
| GitHub Actions on `main` | Android CI | [run link and status] | |
| Database tests | `supabase/tests/run_local.py` or staging | NOT RUN | |
| Push worker tests | `deno test` in `supabase/functions/swift-worker` | NOT RUN | |
| Ratings regression — INT-01–05 | `supabase/tests/07_trip_rating_test.sql` (isolated Docker database) | PASS — success notice, ROLLBACK, exit code 0 | 19 Dec 2026 |
| Cancel offer regression (FR3.2) | `08_cancel_offer_test.sql` via `python supabase/tests/run_local.py` (isolated Docker database, migrations through 20261218000016): only the driver can cancel, confirmed bookings are cancelled, repeat cancel refused, started trip refused, signed-out refused | PASS reported in PR #32 by its author; run output not saved yet (save it as `evidence/test-results/08_cancel_offer_test.txt`, UTF-8) | 18 Dec 2026 |
| Android lint | `.\gradlew.bat :app:lintDebug` | PASS — BUILD SUCCESSFUL; 128 warnings, no lint errors reported | 19 Dec 2026 |

## Devices and accessibility

| Check | Device and Android version | Result | Notes |
|---|---|---|---|
| Install, sign up, book | | NOT RUN | |
| Dark mode, Malay, 160 percent font | | NOT RUN | |
| TalkBack on booking | | NOT RUN | |
| Accessibility Scanner findings | | NOT RUN | |

## Summary

Requirements passed: [x of 15]. NFR1: [pass or fail with numbers]. NFR2: [pass or fail]. Open bugs: [count and IDs from `BUGS.md`]. Known limits: [fill in].
