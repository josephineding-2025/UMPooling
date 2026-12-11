# Test results

Owner: Member 6. Plan: `docs/test-plan.md`. Fill one row per requirement as tests are run. **No results have been recorded yet: every row below is NOT RUN until someone runs it and writes the real result.** Never write a result that was not observed. Evidence files (screenshots, logs, recordings) go in `evidence/screenshots/` or `evidence/test-results/` and are named in the last column.

Build tested: [commit hash]    Date range: [fill in]    Devices: [device 1], [device 2], [device 3]    Supabase migrations applied: [up to which number]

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
| FR4.1 Trip record | Database and device: participant sees it, outsider does not | NOT RUN | | | |
| FR4.2 SOS | Device: 3 s hold, prepared message, cancel on release | NOT RUN | | | |
| FR4.3 Ratings | `07_trip_rating_test.sql` and device: rate, repeat refused, trust rating updates | NOT RUN | | | |
| FR5.1 Parser | Unit tests, device, and `evidence/ai-evaluation.md` | NOT RUN | | | |
| FR5.2 Grouping | Unit tests | NOT RUN | | | |
| FR5.3 Dashboard | Unit tests, device, privacy threshold test | NOT RUN | | | |

## Non-functional requirements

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

## Devices and accessibility

| Check | Device and Android version | Result | Notes |
|---|---|---|---|
| Install, sign up, book | | NOT RUN | |
| Dark mode, Malay, 160 percent font | | NOT RUN | |
| TalkBack on booking | | NOT RUN | |
| Accessibility Scanner findings | | NOT RUN | |

## Summary

Requirements passed: [x of 15]. NFR1: [pass or fail with numbers]. NFR2: [pass or fail]. Open bugs: [count and IDs from `BUGS.md`]. Known limits: [fill in].
