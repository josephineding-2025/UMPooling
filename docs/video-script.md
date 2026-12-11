# Video script and storyboard

Owner: Member 1 (script and schedule), Member 3 (recording and editing). Status: DRAFT by Member 1. Every member reviews their own segment and replaces the notes with their own words.

Brief: 10 to 15 minutes, worth 10% of the course. Internal deadline: **Sun 27 Dec** (final cut ready). Submission: **12pm Sun 3 Jan 2027**. Target length 14:00, hard limit 15:00.

## 1. Timeline (14:00)

Time in each row is the segment length. Minutes follow the marking weights: System Demonstration is 30%, the rest 10% each.

| # | Segment (rubric item, weight) | Time | Speaker | What is on screen | Key points to say | Requirement ids to show |
|---|---|---|---|---|---|---|
| 1 | Project overview (10%) | 1:15 | Member 1 | Title card, a campus bus-stop or commute photo (no faces), SDG 13 and target 13.3 | Problem at UM: 77% struggle with unreliable buses, 57% are late weekly, many travel alone. UMPooling is a UM-verified carpool app. How CO2 shown at the moment of choosing supports 13.3 (awareness and capacity). How we validated it (survey n = 30, user tests) | |
| 2 | Demo: sign-up and profile (30% group) | 0:50 | Member 1 | Register with a UM email, code screen, profile with badge, tier and emergency contact | UM emails only, access blocked until verified, profile feeds the CO2 factor | FR1.1, FR1.2, FR1.3 |
| 3 | Demo: matching | 1:00 | Member 5 | Save a route with the map picker, filterable feed with CO2 on each card, driver push for a matching request | Overlap rules (500 m, 300 m, 15 min), push shows time, seats and CO2 | FR2.1, FR2.2, FR2.3 |
| 4 | Demo: booking and trip | 1:30 | Member 2 | Offer form with cap, reserve, ticket, driver starts, passenger confirms, trip-end CO2 screen | Cap enforced by the server, seat reserved in one transaction, a repeat tap does not double book | FR3.1, FR3.2 |
| 5 | Demo: chat | 0:30 | Member 3 | Two phones side by side, real-time messages | Only the two participants can read it | FR3.3 |
| 6 | Demo: safety | 1:00 | Member 6 | Trip record, hold SOS for 3 s and show the prepared message (do not send), rate the driver, trust rating | SOS never sends by itself, ratings only from people on the trip | FR4.1, FR4.2, FR4.3 |
| 7 | AI features (part of 30%) | 1:30 | Member 4 | Hold to talk request, parsed fields shown for confirmation, wrong result and fallback, grouping suggestion, dashboard with personal CO2, leaderboard, insights | Why AI is used (typing is slow on a phone, Malay and English mix), human confirms, accuracy results from `evidence/ai-evaluation.md`, CO2 is a formula, not AI | FR5.1, FR5.2, FR5.3 |
| 8 | Design and usability (10%) | 1:00 | Member 3 | Colour scheme, light and dark, English and Malay, large font, TalkBack on one screen | Design principles, accessibility choices for diverse UM users | |
| 9 | Technical implementation (10%) | 1:30 | Member 2 | Architecture diagram, Supabase tables and Row Level Security, the seat-locking function, push worker, AI data flow | Kotlin and Compose, Supabase, Edge Functions, secrets stay on the server | |
| 10 | Verification of NFRs (10%) | 1:30 | Member 6 | Results table, notification timing, load test chart, security tests | Measured numbers against the 5 s, 3 s and 100 user targets, RLS and unverified-access tests | NFR1, NFR2 |
| 11 | Stakeholder validation (10%) | 1:15 | Member 1 and Member 3 | Survey charts, user test summary (SUS, time to book, CO2 willingness), Sustainability Centre reply if received | What users and UM units said and one change we made because of it | |
| 12 | Team contributions (10%) | 0:30 | Each member, one sentence, on camera or voice-over | Roles slide with your module and a link to your commits | Who built what | |
| 13 | Closing (10%) | 0:50 | Member 1 | Summary slide | Achievements, lessons learned, future work (cancel-offer, wider pilot, UM adoption path, real emission factor), how UM could run it | |

Total about 14:30 before trims. If over 14:30, shorten segments 8 and 9 first and cut repeated sign-up steps.

Each member presents their own part (a rubric item). The speaker in segments 2 to 7 explains what they built, not just what the screen shows.

## 2. Demo scenario (one story across segments 2 to 7)

Aina lives at Tiara Damansara, studies at FSKTM, and has an 8:30 class. Hafiz, a postgraduate who drives from Pacific Star, posts a ride offer. Aina asks for a ride by voice, picks Hafiz's offer, books two seats, chats about the pickup, rides, confirms arrival, sees the CO2 saved, rates Hafiz, and checks her tier. Use team test accounts and names only. Do not show real students' emails or matric numbers. Keep demo data labelled and say it is seeded.

## 3. Before recording

- [ ] Feature freeze reached (Sun 20 Dec). High bugs closed. CI green on `main`.
- [ ] A release or debug build installed on two real phones, same build.
- [ ] Migrations 1 to 15 applied, `swift-worker` deployed, push working on both phones.
- [ ] Test accounts: passenger, driver, staff analyst (for the staff view). Passenger and driver have profiles and an emergency contact saved.
- [ ] Clean, repeatable start: seeded offers in the feed, no stray notifications, clock and battery icons tidy, Do Not Disturb off only for the notification scene.
- [ ] Screen recording tool works (for example scrcpy or Android screen recorder), audio from a quiet room with a headset microphone.
- [ ] Slides for overview, architecture, stakeholder results and closing are ready.
- [ ] NFR results, user test summary and AI evaluation numbers are final (they come from `evidence/`).
- [ ] Each member has rehearsed their part once and timed it.

## 4. Recording plan

| Date | Work |
|---|---|
| Mon 14 to Fri 18 Dec | Script reviewed by all members. Segment owners write and rehearse their narration |
| Mon 21 Dec | Slide deck and architecture diagram done (Member 3 and Member 2) |
| Wed 23 Dec | Test results final (Member 6). Stakeholder results final (Member 1) |
| Thu 24 Dec | Record all demo scenes in one session, two phones, scripted order |
| Fri 25 Dec | Record voice-over and talking segments, retake bad takes |
| Sat 26 Dec | Edit: cut, subtitles, titles, audio level, music low or none |
| Sun 27 Dec | Final review by all members, export, upload a copy to shared storage. Ready |
| Sun 3 Jan, before 12pm | Submit the video (group leader). Check it plays from the submission page |

## 5. File and quality

- MP4 (H.264, AAC), 1080p if the file size allows, English narration with English subtitles. Check the file-size limit and the upload place [confirm with lecturer or Spectrum before 27 Dec].
- Length between 10:00 and 15:00. Mono or stereo audio at a steady level. Subtitles checked for spelling.
- No personal data on screen (emails, matric numbers, phone numbers, API keys). Blur if unavoidable.

## 6. Checklist against the rubric

- [ ] Project overview: SDG 13, target 13.3 named, UM problem, how we validated it, how the app contributes.
- [ ] System demonstration: every module shown on real UM scenarios, each feature tied to its FR id on screen.
- [ ] AI features shown, with why AI, accuracy, limits.
- [ ] Design and usability: principles, colours, accessibility.
- [ ] Technical implementation: tools, data, diagram, one code snippet, AI data flow.
- [ ] NFR verification: concrete measurements.
- [ ] Stakeholder validation: survey, user tests, UM unit feedback, a change we made.
- [ ] Team contributions: each member presents their own part.
- [ ] Closing: achievements, lessons, future, adoption at UM.
