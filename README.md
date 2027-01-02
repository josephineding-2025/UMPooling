# UMPooling

A carpooling app for the Universiti Malaya community. Only people with a verified UM email can use it. They find and share rides to campus, see the CO2 they avoid on every ride, and UM staff get an anonymised weekly report of CO2 avoided by faculty and college.

| | |
|---|---|
| Course | WIA2007 Mobile Application Development, Group Project 2026/2027 Semester 1, tutorial OCC 8 |
| Group | Group 9 (FOPGang) |
| SDG | SDG 13 Climate Action, Target 13.3: education, awareness-raising and institutional capacity on climate change mitigation |
| Platform | Android (Kotlin, Jetpack Compose), Supabase backend, Firebase Cloud Messaging |
| Report | Submitted separately. [add link or "submitted on Spectrum"] |
| Video | [add link] |

## Team

| Member | Role | Main area |
|---|---|---|
| Josephine Ding Jie Yu | Project manager and developer | M1 Authentication and Green Commuter Profile |
| Ng Geok Liu | Lead developer and architect | Backend, M3 booking and trip completion |
| Ng Yue Qhi | UI/UX designer and developer | Design system, chat, dashboard screens |
| Jasmine Chin Jia Yee | AI developer | M5 AI assistant and CO2 analytics |
| Ng Shao Ern | Developer | M2 ride matching and maps |
| Jasmine Chin Ying Hui | Developer and tester | M4 safety, survey, tests |

Task split by phase: [docs/Task_Division.md](docs/Task_Division.md).

## Where to find each part of the assignment

| Report section | Evidence in this repository |
|---|---|
| 1. Problem and SDG 13.3 | [docs/UMPooling.md](docs/UMPooling.md) (problem, SDG mapping), [evidence/survey-analysis.md](evidence/survey-analysis.md) (survey, n = 30) |
| 2. Requirements (user study, FR, NFR) | [docs/UMPooling.md](docs/UMPooling.md) (5 modules, 15 FRs, 2 NFRs), [docs/stakeholders.md](docs/stakeholders.md) (stakeholder map and personas) |
| 3. Architecture and design | [docs/architecture.md](docs/architecture.md), [docs/schema.md](docs/schema.md), [docs/design/User_Flow.md](docs/design/User_Flow.md), [docs/design/design-system.md](docs/design/design-system.md), [docs/trip-lifecycle.md](docs/trip-lifecycle.md) |
| 4. Implementation and AI | [app/](app/) (Android), [supabase/](supabase/) (database and Edge Functions), [docs/ai-design.md](docs/ai-design.md), [docs/co2-formula.md](docs/co2-formula.md), [docs/emission-factor.md](docs/emission-factor.md) |
| 5. Testing and validation | [evidence/test-results.md](evidence/test-results.md) (functional and NFR results), [evidence/user-tests/SUMMARY.md](evidence/user-tests/SUMMARY.md) (8 user tests), [evidence/ai-evaluation.md](evidence/ai-evaluation.md), [docs/test-plan.md](docs/test-plan.md), [BUGS.md](BUGS.md), screenshots in [evidence/screenshots/week11/](evidence/screenshots/week11/) |
| 7. Team roles and contributions | [docs/Task_Division.md](docs/Task_Division.md), commit and pull request history, [docs/meetings/](docs/meetings/) |
| AI usage log | [AI_Usage_Log.md](AI_Usage_Log.md) |

## Modules

| Module | What it does | Link to SDG 13.3 |
|---|---|---|
| M1 Authentication and Green Commuter Profile | UM email only, email verification, profile with vehicle and fuel type, Green Commuter Tier | Vehicle data sets the emission factor; the tier recognises low-carbon commuting |
| M2 Ride Matching | Saved routes with alerts for matching rides, alerts to drivers on overlapping routes, feed with CO2 on every offer | CO2 shown at the moment a ride is chosen |
| M3 Booking, Cost-Sharing and Coordination | Per-seat contribution cap enforced by the backend, seat booking in one transaction, trip-end CO2, in-app chat | Makes sharing cheaper than e-hailing; records verified CO2 |
| M4 Commuter Safety | Trip record, 3-second SOS hold that prepares a cancellable message, ratings | Builds the trust carpooling depends on |
| M5 AI Assistant and Climate Analytics | Voice ride request, AI weekly CO2 summary with a suggested ride, AI insights on the personal dashboard, leaderboards and staff report | Climate education for each commuter; anonymised data for UM planning |

Full requirement text: [docs/UMPooling.md](docs/UMPooling.md).

## AI features

All AI runs in Supabase Edge Functions that call Google Gemini. The Android app never holds an AI key.

| Feature | Edge Function | Safeguards |
|---|---|---|
| FR5.1 Voice ride request: speech to origin, destination, date, time and seats, in English and Malay | `parse-ride-request` | The user always reviews the filled form; the app asks for missing details; an on-device parser is used when offline |
| FR5.2 Weekly CO2 summary with a personal tip and a suggested ride on a saved route | `impact-insights` (weekly run) | Users can turn ride suggestions off; a fixed template is sent if generation fails |
| FR5.3 Personal insights, leaderboard trends and a staff briefing | `impact-insights` | The model sees only aggregate figures (no names or IDs); an answer is shown only if every number in it appears in those figures, otherwise a rule-based text is shown; groups under 5 people are never shown |

## Key results

| Measure | Result | Source |
|---|---|---|
| Push notification delay (NFR1, target under 5 s) | median 0.78 s, worst 1.25 s, 20 of 20 | [evidence/test-results.md](evidence/test-results.md) |
| Screen data load (NFR1, target under 3 s) | 95th percentile 0.12 to 0.43 s | same |
| 100 concurrent users for 60 s | 5,227 screen loads, 0 errors, 95th percentile 0.16 s | same |
| Security and privacy checks on the live backend (NFR2) | 40 of 40 passed | [evidence/test-results/nfr2-live-checks.txt](evidence/test-results/nfr2-live-checks.txt) |
| User tests with 8 UM users | 72 of 72 tasks completed, median 47 s to book, SUS 80.0, 7 of 8 more willing to carpool after seeing CO2 | [evidence/user-tests/SUMMARY.md](evidence/user-tests/SUMMARY.md) |
| Android unit tests | 224 passing | `./gradlew :app:testDebugUnitTest` |

## Architecture

```
Android app (Kotlin, Compose)
   |  Supabase Auth (UM email only), Postgres with Row Level Security, PostGIS matching
   v
Supabase
   |-- database functions: booking, trip lifecycle, CO2 credits, ratings, staff report
   |-- Edge Function swift-worker  --> Firebase Cloud Messaging (push)
   |-- Edge Function parse-ride-request --> Gemini (FR5.1)
   '-- Edge Function impact-insights    --> Gemini (FR5.2, FR5.3)
```

CO2 avoided = passengers × road distance × emission factor (0.20 kg CO2 per km for a petrol car, adjusted by fuel type; road distance = straight-line distance × 1.8, calibrated on UM routes). Details in [docs/co2-formula.md](docs/co2-formula.md).

## Running the app

Requirements: Android Studio, JDK 21, Android SDK, and a device or emulator with Android 7.0 (API 24) or higher.

1. Clone the repository and open it in Android Studio. Let Gradle sync.
2. Add the project keys to `local.properties` (never committed; ask the team for the values):
   ```
   SUPABASE_URL=https://<project>.supabase.co
   SUPABASE_ANON_KEY=<publishable key>
   ```
3. Run the `app` configuration. The app builds without `google-services.json`, which is needed only for push notifications and is kept private.
4. Tests: `./gradlew :app:testDebugUnitTest :app:lintDebug`.

Sign-up needs a `@siswa.um.edu.my` or `@um.edu.my` address. Demo data for the video and tests is created with the scripts in [supabase/demo/](supabase/demo/) and removed afterwards; every sample account is clearly labelled.

Backend setup, migrations and tests: [supabase/README.md](supabase/README.md).

## Repository structure

```
UMPooling/
  app/               Android app (Kotlin, Jetpack Compose)
  supabase/
    migrations/      Database changes, applied in order
    functions/       Edge Functions: push, AI ride request, AI insights
    tests/           SQL tests, concurrency test, NFR measurement scripts
    checks/          Read-only checks for the live project
    demo/            Labelled demo data scripts
  docs/              Requirements, architecture, schema, design, test plan, video script
  evidence/          Survey analysis, user tests, test results, screenshots
  AI_Usage_Log.md    AI usage log
  BUGS.md            Bug and usability issue list
  CONTRIBUTING.md    Git workflow and code conventions
  TASKS.md           Requirement checklist with owners
```
