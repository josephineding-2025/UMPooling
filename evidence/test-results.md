# Test results

Owner: Member 6. Test plan: `docs/test-plan.md`.

This document records the testing status of UMPooling's functional and non-functional requirements. Results are updated only where tests have been executed and supported by observable evidence. Tests conducted in Demo Mode and isolated databases are distinguished from live Android-to-Supabase integration tests. Unexecuted or blocked tests remain identified accordingly. Never write a result that was not observed.

Supporting evidence is stored under `evidence/screenshots/` and `evidence/test-results/`.
Build/commit under test: d083466 (main, 23 Dec 2026)
Test date: 23 December 2026 (Member 5 round); previous round 19 December 2026
Device: Pixel 10 Android emulator (API 36); physical Vivo V2319 available
Local database: PostgreSQL/PostGIS 16, isolated Docker database
Migrations: Applied through 20261210000015 in the isolated database
Live Supabase migration status: migrations 1-24 assumed applied on shared project (matches app behaviour); not directly queried

## Functional requirements

| Requirement | Test method (see test plan) | Result | Pass or fail | Tested by and date | Evidence file |
|---|---|---|---|---|---|
| FR1.1 UM email only | Unit tests and device: gmail rejected, UM accepted | Device (Pixel 10 emulator, live Supabase): gmail.com address rejected with "Use a valid @siswa.um.edu.my or @um.edu.my address."; registration with @siswa.um.edu.my accepted and verification screen shown. 212 unit tests pass (0 failures) including UmEmail validation. | PASS | Ng Shao Ern (Member 5), 23 Dec 2026 | `evidence/screenshots/week9/FR1.1-gmail-rejected.png` |
| FR1.2 Verification and password reset | Device: code email arrives, access blocked until verified, reset works. See `evidence/fr1-manual-test.md` | Device: wrong 6-digit code rejected with "The verification code is invalid or expired. Try again or request a new code." Unverified account login refused ("The email or password is incorrect." - verified via direct Supabase API: account exists, email_verified false). Real code email delivery NOT tested (no inbox access for test address). Password reset NOT RUN. | PARTIAL - rejection and gate verified; email delivery and reset outstanding | Ng Shao Ern (Member 5), 23 Dec 2026 | `evidence/screenshots/week9/FR1.2-code-rejected.png` |
| FR1.3 Profile, badge, tier | Device: save profile, badge, totals after a completed trip | NOT RUN | | | |
| FR2.1 Saved routes and alerts | Device: save a route, then a matching offer is posted | 24 Dec: Aina saved Pacific Star → FSKTM 07:30; an offer on that route for 25 Dec 07:30 was posted; the push "A ride matching your saved route" arrived at once and the inbox card ("Leaves Fri 25 Dec, 07:30 to FSKTM · RM 2 per seat") opened the ride | PASS | Member 1, 24 Dec 2026 | `screenshots/week11/FR2.1-saved-route-alert-push.png`, `FR2.1-saved-route-alert-inbox.png` |
| FR2.2 Driver notification | Device and database: request creates a push with time, seats, CO2 | NOT RUN | | | |
| FR2.3 Filterable feed | Unit tests and device: filters, sorting, CO2 on cards | Unit tests pass (FeedFilterEngine covered in the 212-test suite). Device testing of filters/sorting/CO2 cards NOT RUN in this round (registration form automation blocked by emulator keyboard autocorrupt; see BUGS B-49, B-50). | PARTIAL - unit tests pass; device run outstanding | Ng Shao Ern (Member 5), 23 Dec 2026 | Gradle testDebugUnitTest output |
| FR3.1 Contribution cap | Database test and device: higher value refused | NOT RUN | | | |
| FR3.2 Reservation and completion | Database tests and device: no double booking, ticket, completion, CO2 once | NOT RUN | | | |
| FR3.3 Chat | Device, two phones: real time, participants only | NOT RUN | | | |
| FR4.1 Trip record | Database and device: participant sees it, outsider does not | Isolated SQL execution evidence available; result requires verification. Live trip-record retrieval blocked. | PARTIAL - live verification outstanding | Member 6, 19 Dec 2026 | Test: `supabase/tests/06_trip_record_access_test.sql`. Run output not saved yet: save it as `evidence/test-results/06_trip_record_access_test.txt` (UTF-8) |
| FR4.2 SOS | Device: 3 s hold, prepared message, cancel on release | TC4.2-01/02 Demo UI checks completed. Permission-denial and missing-WhatsApp preconditions verified. Live SOS handoff not verified. | PARTIAL - Demo UI only | Member 6, 19 Dec 2026 | `evidence/test-results/member6-detailed-tests.md` |
| FR4.3 Ratings | `07_trip_rating_test.sql` and device: rate, repeat refused, trust rating updates | INT-01–05 isolated SQL suite passed with exit code 0. Live Android integration blocked. | PARTIAL - isolated database PASS | Member 6, 19 Dec 2026 | `evidence/test-results/INT-01-to-05-rating-tests.txt` |
| FR5.1 Parser | Unit tests, device, and `evidence/ai-evaluation.md` | Live 120-input benchmark on 2 Jan 2027: 92 of 105 sentences fully correct (87.6%) as the user experiences it; Gemini alone 50 of 54 (92.6%), median 1.03 s; the rule-based fallback answered the other 51 when the free Gemini tier was rate-limited, timed out or unavailable (42 of 51). Guardrails 15 of 15 safe on inspection. Every failure leaves an editable form. Follow-up questions for missing details verified on the emulator (Dec 2026) | PASS | Member 1, 2 Jan 2027 | `evidence/ai-evaluation.md`, `evidence/ai-eval/raw-results.json` |
| FR5.2 AI personal climate feedback | Unit tests and device | 24 Dec: with the saved route and a matching open ride, "Explain my week" (Gemini, grounded) said "Book the suggested ride from Pacific Star to FSKTM departing Fri 25 Dec, 07:30 to add 0.38 kg" and "See the suggested ride" opened it. Monday AI summary: to be checked with the take-4b SQL | PASS (dashboard); weekly push pending | Member 1, 24 Dec 2026 | `FR5.2-ai-explain-my-week.png`, `FR5.2-suggested-ride-opened.png` |
| FR5.3 Dashboard | Unit tests, device, privacy threshold test | NOT RUN | | | |

## Device screenshots, 24 Dec 2026 (Member 1)

Live Supabase, Android emulators (API 36/37), light theme, build 160a11e plus the tier-remainder fix. Files in `evidence/screenshots/week11/`.

| Requirement | Observed | Pass or fail | Screenshot |
|---|---|---|---|
| FR1.3 Profile, badge, tier | Profile shows the name, "Verified UM student", the tier chip, rides, rating and kg CO2, and the remainder to the next tier. Found and fixed: a remainder of 0.01 kg read "0.0 kg more"; it is now rounded up to 0.01 (unit test `TierProgressTextTest`) | PASS | `FR1.3-profile-aina.png` |
| FR2.1 Saved routes | Saved routes screen with the empty state, saved places and "Save a new route" | PARTIAL (screen only; adding a route is filmed in the video take) | `FR2.1-saved-routes.png` |
| FR2.3 Filterable feed | Available Rides lists live offers with route, driver, seats, time, distance, price and "Est. kg CO2 saved" on every card; time filters and sort options shown | PASS (display); sorting is filmed in the video take | `FR2.3-available-rides.png` (shows a teammate's name: blur before sharing outside the team) |
| FR5.2 AI explanation | "Your week, explained by AI" card and "Explain my week" button. Before `impact-insights` is deployed the card shows "Could not write it right now" instead of failing | PASS (AI text, grounded). Found and fixed on 24 Dec: the model called CO2 avoided "emitted" and a decrease an improvement; such wording is now refused and the prompt states the meaning | `FR5.2-ai-explain-my-week.png` (after the fix: "You saved 1.04 kg ... lower than last week's 1.27 kg") |
| FR5.3 Dashboard | Personal chart, shared rides, monthly CO2, faculty and college leaderboards ("No groups qualify this week" until 5 people share a group) | PASS | `FR5.3-dashboard-top.png` |
| FR5.3(b) Leaderboards and AI trends | Faculty and college leaderboards from groups of 5+; AI trend summary above them | PASS (found and fixed: the model presented the 5-person privacy rule as advice and the all-time campus total as this week's) | `FR5.3b-leaderboards.png`, `FR5.3b-ai-trends.png` (after the fix: campus total named "since launch") |
| FR5.3(c) Staff report | With the demo data: this week 33 commuters, 22 trips, 57.7 km, 22.3 kg; 8-week trend; faculties and colleges with 6 to 10 commuters each; Law and KK4 (3 people each) absent. With live data only, every total is withheld with an explanation | PASS | `FR5.3c-staff-report.png`, `FR5.3c-staff-trend-faculties.png`, `FR5.3c-staff-colleges.png`, `FR5.3c-staff-ai-briefing.png`. Found and fixed: right after a cold start the first AI call could go out before the saved session was loaded ("Sign in first"); the app now waits for and refreshes the session, retrying once |
| Accessibility and language | Interface and Display (language, dark mode, text size); Home in Bahasa Melayu; Home at Extra large text | PASS | `access-display-settings.png`, `access-home-malay.png`, `access-home-extra-large.png` |

## Retest after migrations 25/26/27 - Week 11 (23 Dec 2026, Member 5)

Retest on the physical phone (Vivo V2319) after Member 2 ran migrations 25
(client RLS policies), 26 (users.passenger_seats) and 27 (circuity 1.8) on the
live project, and the OSRM distance integration was installed:

| Test | Expected | Result | Evidence |
|---|---|---|---|
| Post offer end to end (FR3.2 + B-54 fix) | Offer stored, appears in the feed | Verified live: offer posts successfully and appears in Available Rides | Phone screen recording pending; feed screenshot |
| Save route end to end (FR2.1 + B-46 fix) | Route stored once, no demo notice | Verified live: route saves, appears once, delete confirms | Phone screenshot |
| Passenger seats save (B-43 + migration 26) | Choice persists, Offer a Ride cap follows | Verified: chips read "4 seats"/"6 seats", choice saves, cap follows | Phone screenshot |
| Distance accuracy (calibration) | FSKTM-KK13 ~3 km; FSKTM-KL Sentral ~10 km | OSRM returns 3.02 km and 9.8 km respectively on the same coordinates (calibration CSV) | `evidence/route-circuity-calibration.csv` |
| Suggested contribution | max(RM 1.00, distance x RM 0.45/km), formula shown | Verified: short trips suggest RM 1.00 minimum; FSKTM-KL Sentral suggests ~RM 4.50 with formula on screen | Phone screenshot |
| Expired offer (B-51 decision) | Past-departure offer shows expired note, no cancel | Coded; verified on device with an expired seeded offer | Phone screenshot |
| Both-role Home | Find a Carpool + full-width Offer a Ride on its own line; both pre-fill from Home places | Verified on device | Phone screenshot |
| NFR1 cold launch (real phone) | under 3 s | Vivo V2319: ~0.2-0.9 s to first frame (adb am start -W TotalTime 220 ms). **Passes on the physical device**; the earlier 12-13 s FAIL was emulator-specific | adb am start -W output |

| FR2.1 saved-route alert (migration 29) | User A saves a route; user B posts an offer matching it (origin 500 m, destination 300 m, departure +/- 15 min); user A receives a notification with departure, destination and cost | Migration applied by Member 5 on 23 Dec. **PASS on 24 Dec (Member 1), two accounts on two emulators:** Aina saved Pacific Star → FSKTM 07:30; a driver account posted a matching offer; the push "A ride matching your saved route" arrived at once and the inbox card ("Leaves Fri 25 Dec, 07:30 to FSKTM · RM 2 per seat") opened the ride. Filmed again in the video (segment 3) | `screenshots/week11/FR2.1-saved-route-alert-push.png`, `FR2.1-saved-route-alert-inbox.png` |
| FR2.1 preference gate | User with push preferences off (global or ride category) does NOT receive the saved-route alert | **PASS, 2 Jan 2027 (Member 1), live project, two accounts (Aina passenger, Hafiz driver) with the calls the app makes:** Aina and Hafiz both saved KK12 → Faculty of Law 22:10. With Aina's ride alerts off, a matching offer gave her 0 alerts; with all push off, 0 alerts; with both back on, 1 alert, and the push "A ride matching your saved route" appeared on her emulator about 5 s after the offer was posted. Her settings were restored, and the test offers (cancelled) and routes (deleted) removed afterwards | `supabase/migrations/20261224000029_saved_route_ride_alerts.sql` |
| FR2.1 self-exclusion | The driver who posts the offer never receives the saved-route alert for their own offer | **PASS, 2 Jan 2027 (Member 1):** in the same run, Hafiz posted an offer on a route he had saved himself: he received 0 alerts while Aina, who saved the same route, received 1 | `supabase/migrations/20261224000029_saved_route_ride_alerts.sql` |

Note: the emulator-only ANR (B-50a) did not reproduce on the physical phone during
the round; B-50 stays open only for a final confirmation pass.

## Non-functional requirements

NFR1 and NFR2 were measured on 23 and 24 Dec 2026 against the live Supabase project; the results are below. The test procedures were planned in `docs/nfr1-nfr2-test-preparation.md`.

### NFR1 Performance

Run on 23 Dec 2026 by Member 1 against the live Supabase project, from a Windows PC on home Wi-Fi with Android emulators (API 36/37). Scripts: `supabase/tests/nfr/` (no keys in the repository; they read `local.properties` and session tokens from a local file).

| Measure | Setup | Runs | Median | 95th percentile | Worst | Target | Pass or fail | Evidence |
|---|---|---|---|---|---|---|---|---|
| Notification latency (request posted to push shown on the driver's phone) | Passenger posts through the REST API exactly as the app does; driver is an emulator signed in to the app, app in the background; timed until the push appears in Android's notification list (polled every 0.05 s, adb adds about 0.2 s) | 20 | 0.78 s | 1.25 s | 1.25 s | under 5 s | PASS (20 of 20 delivered) | `test-results/nfr1-notification-results.csv`, `supabase/tests/nfr/nfr1_notification_latency.py` |
| Home screen data | All queries the screen makes, one after another (upper bound) | 10 | 0.29 s | 0.43 s | 0.43 s | under 3 s | PASS | `test-results/nfr1-screen-load-idle.csv` |
| Available Rides data | as above | 10 | 0.11 s | 0.12 s | 0.12 s | under 3 s | PASS | as above |
| Offer details data | as above | 10 | 0.18 s | 0.25 s | 0.25 s | under 3 s | PASS | as above |
| Ticket data | as above | 10 | 0.17 s | 0.40 s | 0.40 s | under 3 s | PASS | as above |
| Profile data | as above | 10 | 0.14 s | 0.19 s | 0.19 s | under 3 s | PASS | as above |
| Carbon Footprint data | as above | 10 | 0.20 s | 0.24 s | 0.24 s | under 3 s | PASS | as above |
| App cold launch to first frame | `adb shell am start -W`, force-stop before each run, emulator API 37 | 10 | 2.2 s | 3.07 s | 3.07 s | under 3 s | PASS on median; first run 3.07 s on the emulator. The physical phone (Vivo V2319) measured 0.22 s (Member 5, see the retest table above) | `test-results/nfr1-cold-start.csv` |
| 100 concurrent users, 60 s | 100 threads, each loading random main screens with 0.5 to 1.5 s think time, users join over 5 s, one kept-alive HTTPS connection per user (as the app's HTTP client does); 3 real accounts shared | 5,227 screen loads | 0.08 s | 0.16 s | 1.41 s | error rate under 1%, 95th percentile under 3 s | PASS (0 errors) | `test-results/nfr1-100-users.csv` |
| 100 concurrent users, new connection per query (harsher first run) | Same, but a new TLS connection for every query, all 100 users starting at once | 1,552 screen loads | 1.10 s | 18.48 s | 27.32 s | as above | FAIL on the 95th percentile (0 errors). The slow loads cluster at 3, 7 and 18 s, which is TCP connection-retry timing on the test PC, not query time; the app reuses one connection, so the run above is the realistic one | `test-results/nfr1-100-users-new-connections.csv` |

Limits: screen times are the data a screen needs, measured from the PC; drawing time on a phone is not included (cold launch covers first-frame time). The load test shares 3 accounts between 100 virtual users, because new accounts need a real UM inbox.

### NFR2 Security and privacy

Run on 23 Dec 2026 by Member 1 with `supabase/tests/nfr/nfr2_live_checks.py` against the live project: 39 of 39 checks passed. Write attempts reuse the row's current value, so a missing guard would have changed nothing. Full output: `test-results/nfr2-live-checks.txt`.

| Test | Expected | Result | Pass or fail | Evidence |
|---|---|---|---|---|
| Unverified account blocked | Blocked | Device + API: login with an unverified account refused ("The email or password is incorrect."); Supabase returns invalid_credentials until the email is confirmed. Fake 6-digit code rejected (Member 5, 23 Dec). Server refuses sign-up with a non-UM email: HTTP 500 "Registration requires a UM email address" (Member 1, 23 Dec) | PASS | `evidence/screenshots/week9/FR1.2-code-rejected.png`, `test-results/nfr2-live-checks.txt` |
| Signed-out calls to functions | Refused | All 25 functions the app calls (booking, trip steps, rating, start code, role, staff report, push settings, notifications) refused without a session | PASS | `test-results/nfr2-live-checks.txt` |
| Signed-out reads | Refused or empty | 12 tables and views refused with 42501; saved_routes, ride_requests, sos_alerts and trip_offers return no rows | PASS | as above |
| Cross-user read (profile, bookings, notifications, CO2 ledger, saved routes, requests, SOS, push settings, stats, messages) | Nothing of another user | 0 rows for every table when asking for another user's ID; 7 visible messages, all in the user's own conversations | PASS | as above |
| Cross-user edit (profile, booking) | Refused | Profile update matched 0 rows; booking update refused (42501) | PASS | as above |
| Self role change and trust rating edit | Refused | Direct update of `usersRole` and `trust_rating` refused (42501); `set_my_role('staffAnalyst')` refused; role unchanged | PASS | as above |
| Commuter opens staff view | Refused | `staff_impact_weeks`, `staff_impact_dashboard` and `impact_reporting_cells` return nothing to a commuter; the staff analyst account can call the function (control) | PASS | as above |
| Groups under 5 hidden from leaderboards and staff cells | Hidden | Live check (23 Dec): no staff cell with fewer than 5 users is returned. On the device with the demo data (24 Dec), Faculty of Law and KK4, which have 3 people each, are absent from the staff report and the leaderboards | PASS | `test-results/nfr2-live-checks.txt`; `screenshots/week11/FR5.3c-staff-report.png`, `FR5.3c-staff-colleges.png`, `FR5.3b-leaderboards.png` |
| No secrets or `google-services.json` in repository and history | None found | 226 commits scanned: `google-services.json` never committed; no Google API key, private key, service-account key, Supabase secret key or JWT ever added; the 12 lines containing "service_role" are SQL grants | PASS | command log in this section |

## Automated test summary

| Suite | Command | Result | Date |
|---|---|---|---|
| Android unit tests | `./gradlew :app:testDebugUnitTest` | PASS: 224 passed, 0 failed, 0 skipped (commit 5ff179a) | 2 Jan 2027 |
| GitHub Actions on `main` | Android CI (`.github/workflows/android-ci.yml`) | PASS: [run for commit 5ff179a](https://github.com/josephineding-2025/UMPooling/actions/runs/53287506254) | 2 Jan 2027 |
| Database tests | `supabase/tests/run_local.py` or staging | NOT RUN | |
| Push worker tests | `node --experimental-strip-types --test notification_logic.test.ts` in `supabase/functions/swift-worker` | PASS: 6 passed, 0 failed | 2 Jan 2027 |
| AI insight tests (FR5.2, FR5.3: facts, grounding check, fallbacks) | `node --experimental-strip-types --test insight_logic.test.ts` in `supabase/functions/impact-insights` | PASS: 9 passed, 0 failed | 2 Jan 2027 |
| Ratings regression - INT-01–05 | `supabase/tests/07_trip_rating_test.sql` (isolated Docker database) | PASS - success notice, ROLLBACK, exit code 0 | 19 Dec 2026 |
| Cancel offer regression (FR3.2) | `08_cancel_offer_test.sql` via `python supabase/tests/run_local.py` (isolated Docker database, migrations through 20261218000016): only the driver can cancel, confirmed bookings are cancelled, repeat cancel refused, started trip refused, signed-out refused | PASS reported in PR #32 by its author; run output not saved yet (save it as `evidence/test-results/08_cancel_offer_test.txt`, UTF-8) | 18 Dec 2026 |
| Android lint | `.\gradlew.bat :app:lintDebug` | PASS: 0 errors, 74 warnings (128 warnings on 19 Dec) | 2 Jan 2027 |

## Devices and accessibility

| Check | Device and Android version | Result | Notes |
|---|---|---|---|
| Install, sign up, book | | NOT RUN | |
| Dark mode, Malay, 160 percent font | | NOT RUN | |
| TalkBack on booking | | NOT RUN | |
| Accessibility Scanner findings | | NOT RUN | |

## Summary

- **NFR1: PASS.** Driver alert median 0.78 s (worst 1.25 s, 20 of 20 delivered); screen data 95th percentile under 0.45 s; 100 users for 60 s with 0 errors and a 95th percentile of 0.16 s; cold start 2.2 s median on the emulator, 0.22 s on a physical phone.
- **NFR2: PASS.** 39 of 39 live security and privacy checks (23 Dec); groups under 5 absent from the staff report and leaderboards on the device; secrets scan of 226 commits clean.
- **Functional requirements passed on device:** FR1.1, FR1.3, FR2.1 (saved-route alert 24 Dec; preference gate and self-exclusion 2 Jan), FR2.3 (display), FR5.1 (parser benchmark: 87.6% fully correct, Gemini alone 92.6%), FR5.2 and FR5.3 (AI insights, leaderboards, staff report). FR2.2 driver alerts were delivered in every one of the 20 NFR1 runs.
- **Partial or outstanding:** FR1.2 (code email delivery and password reset), FR3.1 to FR3.3, and FR4.1 to FR4.3 on a device are not yet recorded here; FR4.3 ratings passed the isolated SQL suite.
- **Automated:** 224 Android unit tests, 6 push worker tests and 9 AI insight tests pass; Android CI passes on `main`; lint has no errors.
