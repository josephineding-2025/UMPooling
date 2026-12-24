# Video walkthrough and script

Owner: Josephine (script), Yueqhi (recording and editing). Every member rewrites their own lines in their own words and rehearses them once. The lines below are a starting draft, not something to read word for word.

**Deliverable:** 10 to 15 minutes, 10% of the course, due **12pm Sun 3 Jan 2027**.
- Target **13:15**, hard limit 15:00.
- Narration at about 140 words a minute (about 140 words for each minute of a segment).

Every number in this script was measured; sources are in `evidence/test-results.md` and `evidence/user-tests/SUMMARY.md`. Never say a number that was not measured.

## 1. Coverage of the brief

Every part of the brief, with the segment that answers it.

| Brief item | Rubric weight | Answered in |
|---|---|---|
| 1a SDG and target | 10 | Segment 1 |
| 1b Real UM problem, how it was observed and validated | | Segment 1 |
| 1c Contribution to 13.3 and to making UM better for education and living | | Segment 1, repeated in 12 |
| 2a Key features in realistic UM scenarios | 30 | Segments 2 to 7 (Pacific Star, FSKTM, Faculty of Law, KK4) |
| 2b Each feature linked to its FR in the report | | FR caption on screen and said aloud in every demo segment |
| 2c How users interact and move between activities | | "Navigation" lines in segments 2 to 7 |
| 2d AI features: scenario, FR link, interaction | | Segment 7 |
| 3a UI/UX principles and assumptions | 10 | Segment 8 |
| 3b Colour, layout and flows for a diverse UM (local and international, staff, different abilities) | | Segment 8 |
| 4a Tools, frameworks, data management | 10 | Segment 9 |
| 4b Code snippets, architecture diagram, AI integration | | Segment 9 |
| 5a, 5b NFRs met, with test results | 10 | Segment 10 |
| 6a Stakeholder feedback and how it shaped the app | 10 | Segment 11 |
| 7a Each member presents their own parts and technical role | 10 | Every member introduces their role and presents the segment they built |
| 8a Achievements, lessons, future improvements | 10 | Segment 12 |
| 8b Adoption, sustaining and scaling within UM | | Segment 12 |

## 2. Timeline

| # | Time | Segment | Speaker | FR caption |
|---|---|---|---|---|
| 1 | 0:00 - 1:15 | Project overview | Josephine | SDG 13, Target 13.3 |
| 2 | 1:15 - 2:00 | Demo: sign-up and profile | Josephine | FR1.1, FR1.2, FR1.3 |
| 3 | 2:00 - 3:05 | Demo: saved routes, feed, driver alert | Shao Ern | FR2.1, FR2.3, FR2.2 |
| 4 | 3:05 - 4:15 | Demo: booking, ticket, chat | Yurou, Yueqhi | FR3.1, FR3.2, FR3.3 |
| 5 | 4:15 - 5:15 | Demo: trip progress and trip end | Yurou | FR3.2, FR4.1 |
| 6 | 5:15 - 6:05 | Demo: safety | JasYH | FR4.1, FR4.2, FR4.3 |
| 7 | 6:05 - 7:45 | Demo: AI features and climate impact | JasJY | FR5.1, FR5.2, FR5.3 |
| 8 | 7:45 - 8:50 | Design and usability | Yueqhi | |
| 9 | 8:50 - 10:10 | Technical implementation | Yurou, Shao Ern | |
| 10 | 10:10 - 11:15 | Verification of NFRs | JasYH | NFR1, NFR2 |
| 11 | 11:15 - 12:15 | Stakeholder validation | JasJY, Yueqhi | |
| 12 | 12:15 - 13:15 | Closing, adoption at UM | Josephine | |

Approximate speaking time:

| Member | Time |
|---|---|
| Josephine | 3:00 |
| Yurou | 2:25 |
| Yueqhi | 1:55 |
| JasJY | 2:05 |
| Shao Ern | 1:35 |
| JasYH | 1:55 |

**The demo story (segments 2 to 7):** one morning commute and the ride home, on three phones.
- **Aina**, passenger: off-campus student at Pacific Star with a class at FSKTM.
- **Hafiz**, driver: FSKTM undergraduate who also lives at Pacific Star and drives to FSKTM.
- **Sustainability officer**: the staff analyst account.

Aina and Hafiz start from the same area on purpose: matching needs pickups within 500 m. Use team test accounts with these display names. Never show real names, emails, matric numbers or phone numbers.

## 3. Script

### Segment 1. Project overview (Josephine, 1:15)

**Screen:**
1. Title card: "UMPooling - verified carpooling for UM".
2. SDG 13 icon with the text of Target 13.3.
3. A photo of a UM bus stop at 8 am (no faces).
4. Three survey bars: 77% unreliable buses, 57% late weekly, 10% own a car.

> Hi, we are FOPGang from OCC 8, and this is UMPooling. We chose SDG 13, Climate Action, and Target 13.3: improving awareness and human and institutional capacity on climate change mitigation.
>
> We started from our own mornings. To check it was not just us, we surveyed 30 UM students. 77% said long waits or unreliable buses are their biggest struggle. 57% are late at least once a week because of transport, and 72% of those living off campus. Only 10% own a car, so most end up in e-hailing or sapu rides arranged in Telegram groups, with no verification, no safety record and no agreed price.
>
> UMPooling is a carpool app only for verified UM accounts. It gets students to class on time with someone they can trust, for a fair fuel share. Every ride shows the CO2 it avoids, and UM receives anonymised weekly data to plan with. That is awareness, action and institutional capacity in one app, and a campus where getting to class is easier and greener.

### Segment 2. Sign-up and profile (Josephine, 0:45)

**Caption:** FR1.1, FR1.2, FR1.3

**Screen:**
1. Emulator B: register with a gmail address. The error appears.
2. Register with Hafiz's UM email (the account was deleted beforehand, see section 4), enter the code from the inbox, and pick Both in "How will you use UMPooling?". Name Hafiz, faculty FSKTM, area Pacific Star.
3. Add the vehicle: type and fuel. The app has no screen for the emission factor, so add this caption in editing: *CO2 avoided = passengers x road distance (km) x emission factor. Petrol car 0.20, diesel 0.22, hybrid 0.13, electric 0.07, motorcycle 0.08 kg CO2 per km.*
4. Emulator A: Aina's Profile with the verified badge, the Green Commuter Tier and her stats.

> I am Josephine, the project manager, and I built Module 1.
>
> Only UM emails can register, and the server checks it too, not just the app. That is FR1.1. You get in only after typing the code from your UM inbox, FR1.2. Then you choose passenger, driver or both. I am showing Hafiz, a driver who lives at Pacific Star and studies at FSKTM. Drivers have to add their vehicle, which sets the emission factor for CO2, as in this formula. The profile shows the verified badge and the Green Commuter Tier, FR1.3.
>
> Navigation: five tabs at the bottom. Home, Trips, the voice button in the middle, Notifications and Profile.

### Segment 3. Saved routes, feed and driver alert (Shao Ern, 1:05)

**Caption:** FR2.1, FR2.3, FR2.2

**Screen:**
1. Aina: Home → Quick Actions → Saved. Add "Pacific Star to FSKTM" with the clock picker.
2. Aina: tap "Find ride" on the route. Available Rides opens filtered to her route.
3. Sort by "Most CO2 saved". Point at the CO2 badge on Hafiz's card.
4. Pre-recorded earlier: Aina posts a request for the ride home (FSKTM to Pacific Star, 5:30 pm). Hafiz's phone shows the push "Ride request near your route" with the time, seats and estimated CO2.
   - This works only if Hafiz has a saved route FSKTM to Pacific Star with the time set to 17:30 (add it right after his sign-up, off camera), or an open offer on that route leaving within 15 minutes of 17:30.
   - The request time must still be in the future. If you record after 5:30 pm, use tomorrow 5:30 pm.
   - Record it with Members 1 and 5 together, Aina and Hafiz side by side.

> I am Shao Ern, and I built Module 2, ride matching.
>
> Aina saves the route she takes every week, FR2.1: whenever someone posts a ride on it, she gets an alert. One tap on "Find ride" opens the feed already filtered to that route. She can sort by nearest pickup, earliest time, lowest cost or most CO2 saved, and every offer shows the CO2 it avoids, FR2.3. So the climate impact is right there when she chooses.
>
> For the ride home she posts a request. The server finds drivers whose route starts within 500 metres, ends within 300 metres and leaves within 15 minutes of hers. Hafiz gets a push straight away with the departure time, the destination, the seats and the CO2 they would save together. In our tests it arrived in under a second. That is FR2.2.

### Segment 4. Booking, ticket and chat (Yurou, then Yueqhi, 1:10)

**Caption:** FR3.1, FR3.2, FR3.3

**Screen:**
1. Aina taps Hafiz's offer: route, time, seats and contribution. She requests one seat.
2. Hafiz gets a "New booking request" banner, taps it and accepts.
3. Aina gets a "Booking accepted" banner. Tapping it opens her ticket with a 4-digit start code.
4. Both phones side by side: Aina opens the chat from her ride in Trips. The header shows Hafiz's name, the route and the time. She sends "I'm at the Pacific Star guardhouse", and it appears on Hafiz's phone.

> **Yurou:** I am Yurou, the lead developer. I built the database and booking.
>
> The contribution is a fuel share, capped by the server, and paid outside the app, so it stays non-commercial. That is FR3.1. When Aina asks for a seat, one database transaction locks the offer, checks the seats and holds hers, so the last seat can never go to two people. Hafiz accepts, and Aina's ticket appears with a start code only she can see. That is FR3.2.
>
> **Yueqhi:** I am Yueqhi. I built the chat. Instead of a Telegram group, they agree the pickup point right here, in real time, and only the two of them can read it. That is FR3.3.

### Segment 5. Trip progress and trip end (Yurou, 1:00)

**Caption:** FR3.2, FR4.1

**Screen:**
1. Hafiz: Trips → his ride → "I'm on my way". Aina sees a banner.
2. Hafiz: "I've arrived". Aina gets a pop-up.
3. Hafiz types a wrong code, which is refused. Then he types Aina's code. Start trip.
4. Hafiz: End trip. Aina gets the pop-up "Confirm your trip ended" and confirms.
5. Both phones: the trip summary with the CO2 saved.

> Each step appears on the other phone at once: on my way, arrived. Hafiz can start the trip only with Aina's code from her ticket, and a wrong code is refused, so the record shows who really got in the car. At the end both sides confirm. Only then is the CO2 credited, once per trip.
>
> Navigation: notifications open the right screen directly. Tapping "Your driver has arrived" opens Aina's ticket.

### Segment 6. Safety (JasYH, 0:50)

**Caption:** FR4.1, FR4.2, FR4.3

**Screen:**
JasYH can record this alone with Aina's account; Hafiz's phone is needed only to show his trust rating.

1. During the trip, Aina's trip details: plate (shown once the trip starts), pickup and destination, and times.
2. SOS: hold the button for 3 seconds. A dialog offers SMS or WhatsApp to her saved emergency contact. **Do not tap either.** Tap Cancel.
3. After the trip, Aina rates Hafiz 5 stars with a comment. His trust rating updates.

> I am JasYH, and I built Module 4, safety.
>
> Every trip keeps a record of the plate, places and times, visible only to the people on the trip. That is FR4.1. During a trip, holding SOS for three seconds prepares a message with the trip, the car plate and her location for her saved emergency contact, by SMS or WhatsApp, and there is a button to call 999. It never sends by itself; you review it or cancel. That is FR4.2. After the trip each side rates the other once, and the ratings build the trust rating on the profile, FR4.3.

### Segment 7. AI features and climate impact (JasJY, 1:40)

**Caption:** FR5.1, FR5.2, FR5.3

**Screen:**
1. Aina taps the voice button and says: "Saya nak balik KK4 dari fakulti undang-undang petang ni pukul 5.30". The fields fill in: from Faculty of Law, to KK4, today 17:30. She checks them and confirms.
2. Then say only "to FSKTM tomorrow": the assistant asks "Where will you be picked up?" and "What time do you want to leave?"; Aina answers "Pacific Star" and "8.30 am". Then airplane mode on: **type** the first sentence in the voice screen's text box (speech recognition itself needs internet). The fields still fill in, from the parser on the phone.
3. FR5.2 (after the take 4b SQL in section 4): cut back for two seconds to the trip screen from segment 5 ("Added to your impact" and the new total). Aina opens the "Your week in CO₂" notification: written by the AI, with a tip and a suggested ride on her saved route (tap it: the ride opens). Back on Carbon Footprint she taps **Explain my week**: the AI compares her week with last week and its next step names Hafiz's ride on her saved route, with a **See the suggested ride** button (tap it). The card ends with "Written by AI (Gemini) from these figures only".
4. FR5.3: scroll to the weekly chart and tier, tap **Summarise the trends** above the leaderboards: the AI says where FSKTM and her college stand and how many of her shared trips would move her college up a place.
5. Emulator C, staff analyst: Campus impact report with the week picker, the totals, the 8-week trend, the faculty and college tables (Law and KK4 are missing: only 3 people each). Tap **Write AI briefing**, then Share: the briefing is at the top of the shared text.

> I am JasJY, the AI developer, and I built Module 5.
>
> Typing a full request while rushing to class is slow, so Aina just speaks, in English, Malay or both. The sentence goes to a cloud language model through our server, without her location or identity. It comes back as fields she checks and confirms before anything is booked, and if something is missing, the assistant asks for it. That is FR5.1. If the model is slow or offline, a parser on the phone fills the same fields. In our live checks the model answered in one to five seconds, refused a prompt-injection attempt, and when it was rate-limited the phone's parser still got the fields right.
>
> FR5.2 is personal climate feedback. Every completed trip shows the CO2 it avoided and the new total, and every Monday a summary of the week. The CO2 itself is a formula, not AI: it matched our hand calculations in 12 of 12 cases. Every Monday the AI writes her weekly summary with a tip, and when an open ride matches one of her saved routes, it suggests that ride; she can switch suggestions off. On the dashboard, "Explain my week" turns her own totals and her saved routes, never her name or location, into what changed and one concrete step: here, the next ride on her usual route, which she can open straight away. Our server checks that every number it writes is in her data; if not, or if the model is down, a rule-based explanation appears, and the card always says which one wrote it.
>
> FR5.3 is the dashboard: leaderboards compare faculties and colleges, never individuals, and the AI tells her where her own faculty and college stand and what would move them up. UM's staff analyst sees an anonymised weekly report, and the AI writes a briefing from those figures only, with a recommendation, ready to share for sustainability planning. Any group under five people is hidden, from staff and from the AI: Law and KK4 have three riders here, so they never appear. The other riders on these charts are sample accounts we loaded for the demo, because our pilot is still small.

### Segment 8. Design and usability (Yueqhi, 1:05)

**Screen:**
1. Light and dark theme side by side.
2. Profile, then Interface and Display, then Language: tap Bahasa Melayu. The whole app switches at once; show Home in Malay, then switch back to English.
3. Largest text size.
4. TalkBack reading the booking button.
5. A status shown with both a colour and words.

> I led the UI and UX design.
>
> Our assumptions: users have an Android phone with mobile data and a UM email, read English or Malay, and use the app in a hurry between classes.
>
> So the most common task, finding a ride, sits on Home with one main button per screen. A flat bottom bar keeps every area one tap away. Warm peach and coral make the app friendly, and deep brown text keeps the contrast high.
>
> For a diverse campus: the app is fully in English and Bahasa Melayu, switchable inside the app at any time, so local and international students can both use it, and place names match what students say. For users with different abilities, there is dark mode, large text that reflows, touch targets of at least 48 dp, TalkBack labels on every control, and voice input for anyone who finds typing hard. A status is never shown by colour alone; there are always words too.

### Segment 9. Technical implementation (Yurou, then Shao Ern, 1:20)

**Screen:**
1. Architecture diagram: Android app (Kotlin, Compose, MVVM), Supabase (Auth, Postgres with PostGIS, Row Level Security, Realtime, Edge Functions), Gemini, Firebase Cloud Messaging.
2. The seat-locking SQL snippet (8 lines).
3. The matching query snippet with `st_dwithin`.
4. The AI data flow: app, Edge Function, Gemini, JSON, checks (fields confirmed by the user for FR5.1; every number grounded in the data for FR5.2 and FR5.3), rule-based fallback.

> **Yurou:** The app is Kotlin with Jetpack Compose, structured as MVVM. Our backend is Supabase. Postgres stores the data, and Row Level Security protects every table. Rules that matter, like booking, starting a trip and crediting CO2, are database functions, so the app cannot bypass them. Here is the seat lock: "select ... for update". Triggers write each notification to an inbox, and an Edge Function pushes it through Firebase. All of it is in 34 versioned SQL migrations, with more than 200 unit tests and lint on every change.
>
> **Shao Ern:** For matching we use PostGIS. This query keeps drivers within 500 metres of the pickup and 300 metres of the destination, using real coordinates from our campus locations file. The map picker uses OpenStreetMap. For AI, the app never calls Gemini directly: two Edge Functions hold the key. One sends only the spoken sentence; the other sends only aggregate CO2 figures, read with the user's own login so the database's security rules still apply, and returns text only if every number in it is in the data.

### Segment 10. Verification of NFRs (JasYH, 1:05)

**Screen:**
1. NFR1 results table (from `evidence/test-results.md`): notification latency, screen loads and the 100-user run, as median and 95th percentile against each target.
2. NFR2: the `nfr2_live_checks.py` output, 39 of 39 PASS.
3. One refused line close up, for example "set own usersRole: permission denied".

> NFR1 is performance: a matching driver must get the alert within 5 seconds, and screens must load within 3 seconds with 100 users. We timed 20 alerts on the live system: all 20 arrived, median 0.8 seconds, slowest 1.3. Each main screen's data loaded in under half a second. Then 100 simulated users browsed for a minute: over 5,000 screen loads, no errors, and 95% under 0.2 seconds. The app itself starts in about 2 seconds on the emulator and a quarter of a second on a real phone.
>
> NFR2 is security and privacy. We tried what an attacker would: using the app before verifying, calling functions while signed out, reading another user's bookings and messages, making ourselves a staff analyst, and opening the staff report as a student. All 39 checks were refused or returned nothing. Groups under five never appear in any report, and a scan of all 226 commits found no keys.

### Segment 11. Stakeholder validation (JasJY, then Yueqhi, 1:00)

**Screen:**
1. Survey charts.
2. Slide 20: 72 of 72 tasks, 47 s median to book, SUS 80.0, 7 of 8 more willing; then the booking review ("3 seats × RM 2.00 = RM 6.00", "Send request for 3 seats") as the change made.
3. One participant quote on screen, for example P06: "For international students who don't know local 'sapu' Telegram groups, a verified UM app feels way safer."

> **JasJY:** The survey shaped our requirements. Matching was the top worry at 63%, so it became Module 2. Safety at 53% became Module 4. 70% said RM5 or less is fair for a short trip, which set the contribution cap. And 93% knew ride sharing cuts emissions, yet only 23% often think about it. That gap is why CO2 appears at every step.
>
> **Yueqhi:** We then tested the app with 8 UM users: off-campus students including an international student, college residents and a staff member, three of them in Malay. All 72 tasks were completed, 85% without any help. They booked a ride in a median of 47 seconds, and the average SUS score was 80, which is good usability. 7 of 8 said seeing the CO2 made them more willing to carpool. Two problems came up for three people each: they were not sure how many seats they were booking, and they had to scroll to find SOS. So booking now spells out the seats and the total, and SOS is the first button on an active trip.

### Segment 12. Closing, adoption at UM (Josephine, 1:00)

**Screen:** summary slide with four columns: achievements, lessons, next steps, adoption at UM.

> To sum up: all five modules work end to end on a live backend. There is a voice assistant that understands English and Malay, and a climate dashboard for both students and UM staff.
>
> Our biggest lesson was that only real end-to-end testing finds the real problems.
>
> Next, we would like to switch on live pickup grouping once there are enough riders.
>
> For adoption, we propose a pilot with one residential college and FSKTM. The UM Sustainability Centre could own the staff report and use it in UM's sustainability reporting. The app runs on managed cloud services, so a student team could maintain it from our documented repository. Scaling to all of UM means adding colleges and staff, and later iOS.
>
> UMPooling makes the greener way to campus the easier one. Thank you.

## 4. Recording setup: three emulators and Google Meet

Josephine runs **three emulators** on one PC. Everyone joins a Google Meet, and each member speaks their own segment with their camera on.

| Emulator | Account | Used in segments |
|---|---|---|
| A (left) | Aina, passenger, Pacific Star | 2, 3, 4, 5, 6, 7, 8 |
| B (right) | Hafiz, created live in segment 2 (Both role, car with 4 seats, saved route FSKTM to Pacific Star at 17:30) | 2, 3, 4, 5 |
| C | The staff analyst account | 7 |

Why three:
- Chat (segment 4) and trip progress (segment 5) need passenger and driver **side by side**.
- The staff report needs the staff role, which cannot be switched inside the app.
- A fourth emulator is not needed.

Sign-up take (segment 2):
- Hafiz's UM email must be free again: run `supabase/demo/delete_account.sql` with that email first (section 4, prep). Have the inbox open for the code.
- Josephine signs out of her own account on emulator B before the take.

Capture:
- In Meet, share the **entire screen** (not one window), with A and B side by side.
- Record locally with OBS for a sharper image; Meet carries the voices. Use Meet's own recording only if your UM account allows it, and check before the day.

### Status of the backend (checked 24 Dec)

| Item | State |
|---|---|
| Migrations 27, 28, 29 (`ai_weekly_summary`) | Run |
| Migration 29 `saved_route_ride_alerts` (FR2.1, PR #38) and migration 30 `personal_ai_context` | **Run both**, in that order. 30 makes the AI suggestions personal and stops ride alerts for past or completed offers |
| `swift-worker` and `impact-insights` deployed | Yes. **Redeploy `impact-insights` after migration 30** (personal suggestions, faculty position, report-style staff briefing). Verify JWT **off** |
| Demo data (`seed_demo_data.sql`) | Loaded on 24 Dec. Staff report shows 33 commuters, 22 trips, 22.3 kg this week, 8 weeks of trend; Law and KK4 hidden |
| Hafiz's account deleted (`delete_account.sql`) | Done 24 Dec |
| Aina's AI weekly summary | **Not yet**: her current summaries are template ones from before the AI version. See take 4b |
| AI suggestion tested 24 Dec | With a saved route Pacific Star → FSKTM 07:30 and a matching offer: FR2.1 alert arrived at once; "Explain my week" said "Book the suggested ride from Pacific Star to FSKTM departing Fri 25 Dec, 07:30 to add 0.38 kg" with **See the suggested ride**, which opened the ride. Test data removed afterwards |

If you record in a later week, the demo data is a week old: run `supabase/demo/remove_demo_data.sql`, then `seed_demo_data.sql` again that morning (after 09:00), so "this week" has data.

### What each take needs before you press record

| Take | Who records | Must be true first | How to check |
|---|---|---|---|
| Sign-up (segment 2) | Josephine, emulator B | `delete_account.sql` run with Hafiz's email; Josephine logged out on B; Hafiz's inbox open | Registering Hafiz's email asks for a code instead of "already registered" |
| Off camera after sign-up | Josephine, B | Hafiz adds emergency contact, vehicle (plate, model, colour, fuel), saved route **FSKTM → Pacific Star 17:30**, and an offer **Pacific Star → FSKTM leaving about 1 hour from now** | Hafiz's offer appears in Aina's Available Rides |
| Saved route and feed (segment 3) | Shao Ern on A | Hafiz's offer exists | Aina's saved route time = **the same time as Hafiz's offer** (needed for take 4b) |
| Driver alert (segment 3) | Shao Ern, A and B | Hafiz's saved route FSKTM → Pacific Star 17:30 | Push on B shows time, destination, seats, CO2 |
| Booking to safety (segments 4 to 6) | Yurou, Yueqhi, JasYH | Hafiz's offer leaves within 2 hours (pickup buttons open 2 h before) | "I'm on my way" is tappable on B |
| 4b. AI weekly summary (segment 7) | Josephine runs SQL, JasJY films A | Aina has the saved route from segment 3 and Hafiz's offer is still open | Run the SQL below; within a minute Aina gets "Your week in CO2" written by the AI, naming Hafiz's ride |
| AI cards (segment 7) | JasJY, A | Migration 30 run, `impact-insights` redeployed, Aina's saved route and Hafiz's offer exist | "Explain my week" names Hafiz's ride and shows **See the suggested ride**; "Summarise the trends" names her faculty's and college's position; both end with "Written by AI (Gemini)..." |
| **Staff report (segment 7)** | **JasJY, emulator C (staff analyst account)** | Demo data loaded this week (see the status table); `impact-insights` redeployed | The report opens on the current week with Active commuters about 30, Shared trips about 20, a full 8-bar trend, faculties FSKTM, Engineering, Science, Business and Economics, colleges KK12 and KK10. **Law and KK4 must be absent** (that is the privacy rule working). Tap **Write AI briefing**: headline, summary, up to 3 highlights and a recommendation. Then **Share this week's report**: the briefing is at the top of the text |

SQL for take 4b (Supabase SQL editor; removes Aina's old template summaries so the AI one can be sent):

```sql
delete from public.notifications
 where kind = 'weekly_summary'
   and user_id = (select "usersId" from public.users where display_name = 'Aina');
select public.request_weekly_summaries();
```

After all recording: `supabase/demo/remove_demo_data.sql`.

### Order of takes
0. **Segment 2 (sign-up)** on emulator B, then the off-camera setup above.
1. **Segment 3, step 4 (driver alert):** Aina posts the evening request. Cancel it after the take so it does not clutter Trips.
2. **Segment 3, steps 1 to 3:** Aina saves Pacific Star → FSKTM at the time of Hafiz's offer, opens the feed.
3. **Segments 4, 5 and 6:** one continuous session.
4. **Take 4b SQL**, then **segment 7** on A.
5. **Staff report:** last, on emulator C.

The full click-by-click list is in `docs/video/recording-guide.md`.

## 5. Before recording

- [x] Segment 11's user-test values are filled (8 sessions, `evidence/user-tests/SUMMARY.md`), in the script and on slide 20.
- [ ] Aina is set (display name Aina, FSKTM, Pacific Star: done on 23 Dec). Hafiz is created live in segment 2. No real names, emails or phone numbers on screen.
- [ ] Every row of "What each take needs" in section 4 is true; the staff report shows this week's numbers.
- [ ] Clean data: no stray offers or notifications, Malaysia time on every emulator, tidy battery and signal icons.
- [ ] Push works on all three emulators. The Gemini key is active.
- [ ] The airplane-mode take is ready for the offline parser.
- [ ] The SOS take never sends a real message.
- [ ] Slides ready: overview, survey charts, architecture and AI data flow, code snippets, NFR tables, user test summary, roles, closing.
- [ ] Each member has rehearsed and timed their part.

## 6. File and quality

- MP4 (H.264, AAC), 1080p, English narration and English subtitles, length between 10:00 and 15:00.
- Steady audio level, quiet room, headset microphones. Ask everyone in Meet to mute when not speaking.
- Blur anything personal that appears by accident.
- Check the upload place and size limit with the lecturer before the deadline.
