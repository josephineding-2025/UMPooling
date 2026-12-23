# Test plan

Owner: Member 6 (tests), Member 1 (coordination). Status: DRAFT by Member 1 for Member 6 to review and own. Results go in `evidence/test-results.md`, bugs in `BUGS.md`, user test sessions in `evidence/user-tests/`.

Feature freeze: **Sun 20 Dec** (bug fixes only after). Test results complete: **Wed 23 Dec**.

## 1. Strategy

| Level | What it checks | Where | Who |
|---|---|---|---|
| Unit tests (JVM) | ViewModels, validation rules, CO2 and tier maths, parsing, eligibility rules | `app/src/test`, run by `./gradlew testDebugUnitTest` and by GitHub Actions on every pull request | Each member for their own code |
| Database tests | Booking, lifecycle, ratings, privacy thresholds, permissions | `supabase/tests/*.sql`, `supabase/checks/01_trip_lifecycle_test.sql`, run on a disposable or staging database | Member 2 and Member 6 |
| Edge Function tests | Push preferences and quiet hours | `supabase/functions/swift-worker/notification_logic.test.ts` | Member 2 |
| Manual device tests | Every FR end to end on real phones, with two accounts | Checklists below | Whole team, Member 6 collects |
| Usability tests | Tasks, time to book, SUS, CO2 willingness question | `docs/usability-script.md` | Member 1 and Member 3 |
| Non-functional tests | NFR1 performance, NFR2 security and privacy | Section 4 and 5 | Member 6 |
| AI evaluation | Parser accuracy, grouping, CO2 hand checks | `evidence/ai-evaluation.md` | Member 4 |

Test environment: the shared Supabase project for end to end tests, with migrations 1 to 15 applied and `swift-worker` deployed. Destructive database tests run only on a disposable database (see `supabase/tests/run_local.py`) or inside transactions that roll back. Never run the seed script on the shared project.

Test devices (at least 3, fill in): [device 1, Android version], [device 2, Android version], [device 3 or emulator, Android version]. Test accounts: use team test accounts, not real students' emails, and crop emails in screenshots because the repository is public.

Entry criteria: feature freeze reached, `main` builds, CI is green, migrations applied.
Exit criteria: every FR has a pass or a logged bug, no open High bug, NFR1 and NFR2 have measured results, results recorded.

## 2. Bug handling

Log each bug in `BUGS.md` (ID, requirement, steps, expected, actual, owner, priority). Priority: High = crash, data loss, security hole or a feature cannot be demonstrated; Medium = wrong behaviour with a workaround; Low = cosmetic. High bugs are fixed before the video is recorded. Fix on a `fix/<name>` branch and move the row to Closed in the same pull request.

## 3. Acceptance criteria per functional requirement

Format: Given, When, Then. Test type: U = unit, D = database, M = manual on device.

| ID | Given | When | Then | Type |
|---|---|---|---|---|
| FR1.1 | The sign-up form | A user enters a non-UM email (for example gmail.com) | Registration is refused with a clear message. `@siswa.um.edu.my` and `@um.edu.my` are accepted | U, M |
| FR1.2 | A new account with an unverified email | The user tries to open Home | Access is blocked until the correct 6-digit code is entered. A wrong code is rejected | U, M |
| FR1.2 | A verified account | The user taps Forgot password and enters the code and a new password of 8 or more characters | The password changes and the old password no longer works | U, M |
| FR1.3 | A signed-in student | The user opens Profile | The badge says Verified UM student (staff: Verified UM staff), and real trips, CO2, rating and tier show. Saved profile, vehicle and emergency contact are still there after restarting the app | U, M |
| FR2.1 | A signed-in user | The user saves a route using the map picker | The route appears in Saved routes and can be edited or deleted | M |
| FR2.2 | A driver with a saved route near a new request | A passenger submits a ride request | The driver receives a push within 5 seconds showing time, destination, seats and estimated CO2 | M, D |
| FR2.3 | Several open offers | The user filters by destination and time window and sorts by nearest pickup | Only matching, upcoming offers from other drivers show, with an estimated CO2 on each card | U, M |
| FR3.1 | The offer form | The driver enters a contribution above the cap | The form shows the cap and the server refuses a higher value | D, M |
| FR3.2 | An open offer with seats | Two passengers book the last seat at the same time | One succeeds, one is told no seats remain, and a repeated request returns the same ticket | D, M |
| FR3.2 | A started trip | Passengers confirm and the driver completes | Passenger count, distance and CO2 appear on the trip-end screen. Repeating completion credits nothing twice | D, M |
| FR3.3 | A confirmed booking | Passenger and driver exchange messages on two phones | Messages arrive in real time and only the two participants can read them | M, D |
| FR4.1 | A completed trip | A participant opens the trip record, and a non-participant tries | The participant sees trip ID, plate, zones, times. The outsider gets nothing | D, M |
| FR4.2 | An active trip with a saved emergency contact | The user holds SOS for three seconds | A cancellable prepared message with trip details and location opens in SMS or WhatsApp. Releasing early cancels | M |
| FR4.3 | A completed trip | A passenger rates the driver, then tries again | The first rating is saved and the driver's trust rating updates. The repeat is refused. A no-show or outsider cannot rate | D, M |
| FR5.1 | The voice or text request box | The user says "tomorrow 8am from Tiara Damansara to FSKTM, 2 seats" | Fields are pre-filled for review. A wrong or empty result falls back to manual entry. The user must still confirm | U, M |
| FR5.2 | A user who completed trips last week | The trip ends, and the Monday summary job runs | The trip screen shows the CO2 credited and the new total; the user gets one "Your week in CO2" notification with the week's trips, CO2 and a tip, which opens the dashboard | U, D |
| FR5.3 | A user with completed trips and other users in the same faculty | The user opens the dashboard | Personal CO2 and tier are correct. Leaderboards show only groups of 5 or more, never individuals. A commuter cannot open the staff view | U, D, M |

## 4. NFR1 Performance

Requirement: a ride-request notification reaches matching drivers within 5 seconds, each screen loads within 3 seconds, with up to 100 concurrent users.

| Measure | Method | Pass line |
|---|---|---|
| Notification latency | On two phones with push enabled, create a ride request and note the time of the request (database `requested_at`) and the time the notification arrives on the driver's phone. Repeat 20 times. Record median, worst and the 95th percentile | Median and 95th percentile under 5 s |
| Screen load | Log the time from opening to content visible for Home, Available Rides, Offer details, Ticket, Profile and Dashboard, 10 runs each on one phone on mobile data and one on Wi-Fi | Under 3 s for each screen |
| 100 concurrent users | Use a load tool (k6 or a short script) with 100 virtual users for 60 seconds, each signing in with a test account and repeating the feed query and a read of their own bookings. Run against a staging copy if possible and never against real users' data. Record requests per second, error rate, and the 95th percentile response time | Error rate under 1%, 95th percentile under 3 s |

State the measurement setup (devices, network, project tier) in the results. The free tier of Supabase has limits, so say so if the load test hits them.

## 5. NFR2 Security and privacy

| Test | Expected | How |
|---|---|---|
| Unverified account tries to use the app | Blocked | M, unit tests |
| Signed-out user calls database functions directly | Refused for all booking, rating, impact and profile functions | Database tests, `has_function_privilege` checks |
| User A reads or edits user B's profile, bookings, messages or ratings | Refused by Row Level Security | Database tests, two accounts |
| User changes their own role or trust rating | Refused | `supabase/tests`, direct update attempt |
| Staff view as a commuter | Refused | M, D |
| Groups of fewer than 5 users | Hidden from leaderboards and staff cells | `02_accounting_test.sql` |
| Secrets | No service-role key, API key or `google-services.json` in the repository | Search the repository and history before submission |
| Location | Collected only when SOS is used, not stored continuously | Review of code and the privacy notice |
| Privacy notice | Matches what the app really stores (`docs/privacy-notice-draft.md`) | Review |

## 6. Device and accessibility checks

- Three devices or emulators, different Android versions: install, sign up, book, SOS, notification permission.
- Light and dark mode, English and Malay, font scaling at 130% and 160%, TalkBack on the booking screen.
- Run Accessibility Scanner on Home, Feed, Booking, Profile and Dashboard and list findings.

## 7. Schedule

| Date | Work |
|---|---|
| Fri 11 to Sun 13 Dec | Merge open pull requests, apply migrations, first two-phone run of every FR, record the first functional results |
| Mon 14 to Sun 20 Dec | User test sessions start, fix bugs. **Feature freeze Sun 20 Dec** |
| Mon 21 to Wed 23 Dec | NFR1 and NFR2 runs on the frozen build, AI evaluation, finish user tests, fix High bugs |
| Wed 23 Dec | `evidence/test-results.md` complete |
| Thu 24 Dec | Retest fixed bugs, then record the video |

## 8. Reporting

`evidence/test-results.md` holds one row per requirement with test method, result, pass or fail, evidence file and date. The report's Table 4 and the video's verification section are built from it.
