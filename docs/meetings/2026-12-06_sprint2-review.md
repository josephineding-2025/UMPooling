# Sprint 2 review - Sun 6 Dec 2026

## 1. Sprint goal

Booking, chat, notifications, trip completion, SOS, ratings, AI and the dashboard (Task_Division.md, Sprint 2 row).

## 2. What was merged

| Requirement | What was delivered | Pull request | Merged |
|---|---|---|---|
| FR1.2 | Password reset with an emailed 6-digit code | #15 | 26 Nov |
| FR1.3 | Profile fields, role, vehicle, emergency contact saved to the user profile | merged with the Sprint 2 work | by 26 Nov |
| FR1.3 | Real trips, CO2 and rating on Profile, Green Commuter Tier with progress to the next tier, Student or Staff badge | #22 | 30 Nov |
| FR2.1 | Interactive campus map picker | #16 | 26 Nov |
| FR2.3 | Filterable feed with proximity, time window, pagination and CO2 per offer | #17 | 26 Nov |
| FR2.2 | Driver notifications for overlapping ride requests, hide expired offers | #18 | 26 Nov |
| FR4.2 | SOS flow (SMS or WhatsApp message to review, one-time location, dialer) and Android CI | #19 | 26 Nov |
| FR3.1, FR3.2, FR5.3 | Booking with ticket snapshots and safe retries, trip completion, server-side CO2 and personal totals, staff reports for groups of 5 or more, reliable push with retries | #20 | 26 Nov |
| FR5.1, FR5.2, FR5.3 | Voice and text request parsing with confirmation, commuter grouping, impact analytics, tier page on real data | #21 | 26 Nov |
| UI | Redesigned ride feed, Schedule a Ride screen, consolidated offer and saved-route forms, full Malay strings | #23 | 1 Dec |
| FR3.3, FR5.1, FR5.3, FR2.2 | Real-time chat, hold-to-talk voice search, live dashboard with faculty and college leaderboards, account-synced push settings | #24 | 9 Dec (after the sprint end) |

Reviews that led to changes before merge: #17 (time zone and filters), #18 (offer cancel and push time), #21 (duplicate impact migration with security holes, removed), #23 (made-up driver ratings and names), #24 (4 new lint errors, SOS push opt-out).

## 3. Quality status

- Unit tests: 146 pass on `main` plus #24. A GitHub Actions workflow runs the unit tests and the debug build on every pull request.
- Lint: not part of CI. It reports 46 old errors (Fragment version) and 4 new `ExtraTranslation` errors from #24.
- Push worker has its own tests (preferences and quiet hours).
- Database tests exist in `supabase/tests/` and `supabase/checks/`.
- **Not verified on a real device or the live project:** microphone search, two-account chat, push delivery, booking and trip completion end to end, tier and CO2 totals after a completed trip, password reset email.

## 4. Not done or carried over

- FR4.1 trip record and FR4.3 ratings and reviews: no backend or screen on `main` yet (only text strings). Profile shows "-" for rating until ratings exist. [Member 6 to confirm]
- `cancel_offer` database function: the offer cancel button in #18 changes status directly, which migration 7 blocks. Needs Member 2.
- FR1.2: needs a manual end-to-end test with screenshots in `evidence/`, then tick in `TASKS.md`. Blocked by email delivery (see below).
- FR1.3: code merged. Needs a live check after migrations 10 to 12, then tick in `TASKS.md`.
- UI tests for the booking flow (Member 6).
- Migration 13 (chat Realtime and leaderboards) is unverified on the live project. Migration 14 is applied.
- Sample impact data (`supabase/seed_impact_data.sql`) is synthetic and must never run on the live project.
- Lint errors listed above, and moving lint into CI.
- Pilot user list (20 or more target): 17 names collected. The list is kept privately outside Git, because this repository is public. Only first names may be committed, never contact details.

## 5. Blockers and risks

| Blocker | Impact | Owner |
|---|---|---|
| Resend is in test mode, so sign-up and password reset emails reach only the account owner. Needs a custom SMTP sender (Brevo or Gmail app password) | New users cannot verify their email; FR1.2 cannot be signed off | Member 2 |
| Migrations 9 to 13 need to be applied and verified in the right order | Live features fail without them | Member 2 |
| Feed and push messages must show Malaysia time, not UTC | Wrong times shown to users | Member 5 |
| No end-to-end device test of the whole journey yet | Demo risk | All |

## 6. Demo feedback
SMTP email verification still not yet done, can't receive email otp yet. Need to fix immediately.


## 7. Action items (suggested owners, confirm in the meeting)

| Action | Owner | Due |
|---|---|---|
| Set up custom SMTP, then run sign-up and password reset on a phone and save screenshots to `evidence/` | Member 2, then Member 1 | 12/12/2026|
| Apply and verify migrations 9 to 13, run the database tests, redeploy `swift-worker` | Member 2 | 11/12/2026 |
| Add `cancel_offer` function and use it from the app | Member 2, Member 5 | 14/12/2026 |
| FR4.1 trip record and FR4.3 ratings, then show the trust rating on Profile | Member 6 |15/12/2026 |
| Fix the 4 `ExtraTranslation` lint errors; add lint to CI | Member 3, Member 6 | 15/12/2026 |
| Two-device test of booking, chat, voice search and push, with a short recording in `evidence/` | Members 2, 3, 4 | 17/12/2026 |
| Add one line to the privacy notice that speech recognition may send audio to Google | Member 6 | 15/12/2026 |
| Tick FR1.2 and FR1.3 in `TASKS.md` after their checks pass | Member 1 |13/12/2026 |
| Send the final pilot user list (first names only) and reply to the Sustainability Centre | Member 1 | 9/12/2026 |

