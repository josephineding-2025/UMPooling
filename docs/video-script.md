# Video walkthrough and script

Owner: Member 1 (script), Member 3 (recording and editing). Every member rewrites their own lines in their own words and rehearses them once; the lines below are a starting draft, not something to read out word for word.

Brief: 10 to 15 minutes, 10% of the course, due **12pm Sun 3 Jan 2027**. Target **14:00**, hard limit 15:00. Narration speed about 140 words a minute.

Rubric weights: Project overview 10, System demonstration 30, Design and usability 10, Technical implementation 10, NFR verification 10, Stakeholder validation 10, Team contributions 10, Closing 10.

Items marked **[PENDING]** depend on results not collected yet (see `docs/submission-status.md`). Replace them with real numbers or cut the line. Never say a number that was not measured.

## 1. Timeline

| # | Time | Segment (rubric) | Speaker | FR on screen |
|---|---|---|---|---|
| 1 | 0:00 - 1:20 | Project overview (10) | Member 1 | |
| 2 | 1:20 - 2:05 | Demo: sign-up and profile (30) | Member 1 | FR1.1, FR1.2, FR1.3 |
| 3 | 2:05 - 3:05 | Demo: routes, matching, feed (30) | Member 5 | FR2.1, FR2.2, FR2.3 |
| 4 | 3:05 - 4:20 | Demo: offer, booking, ticket, chat (30) | Member 2, Member 3 | FR3.1, FR3.2, FR3.3 |
| 5 | 4:20 - 5:25 | Demo: trip progress and trip end (30) | Member 2 | FR3.2, FR4.1 |
| 6 | 5:25 - 6:20 | Demo: safety (30) | Member 6 | FR4.1, FR4.2, FR4.3 |
| 7 | 6:20 - 7:55 | AI features and impact (30) | Member 4 | FR5.1, FR5.2, FR5.3 |
| 8 | 7:55 - 9:00 | Design and usability (10) | Member 3 | |
| 9 | 9:00 - 10:15 | Technical implementation (10) | Member 2 | |
| 10 | 10:15 - 11:25 | NFR verification (10) | Member 6 | NFR1, NFR2 |
| 11 | 11:25 - 12:30 | Stakeholder validation (10) | Member 1, Member 3 | |
| 12 | 12:30 - 13:10 | Team contributions (10) | All six, on camera | |
| 13 | 13:10 - 14:00 | Closing summary (10) | Member 1 | |

The demo (segments 2 to 7) is one story on three phones:
- **Aina**, passenger: off-campus student at Tiara Damansara, class at FSKTM.
- **Hafiz**, driver: postgraduate who drives from Pacific Star.
- **Sustainability officer**: the staff analyst account.

Use team test accounts with these display names. Never show real names, emails, matric numbers or phone numbers.

## 2. Script

### Segment 1. Project overview (Member 1, 1:20)

**Screen:** title card "UMPooling - verified carpooling for UM", then an SDG 13 icon with the text of Target 13.3, then a photo of a UM bus stop at 8 am (no faces), then three survey bars.

> Hi, we are FOPGang, and this is UMPooling. Our project supports SDG 13, Climate Action, and specifically Target 13.3: improving awareness and human and institutional capacity on climate change mitigation.
>
> The problem is one we live with every morning. In our survey of 30 UM students, 77% said long waits or unreliable buses are their biggest struggle, and 57% are late at least once a week because of transport; for students living off campus it is 72%. Only 10% own a car, so most of us end up in e-hailing or informal sapu rides arranged in Telegram groups, with no verification, no safety record and no agreed price.
>
> UMPooling is a carpool app only for verified UM accounts. It matches students going the same way, keeps everyone safe, and shows the CO2 each shared ride avoids: when you choose a ride, after the trip, and on your dashboard. And it gives UM staff an anonymised weekly report by faculty and college, so the university can plan with real data. That is how one app covers awareness, action and institutional capacity.

### Segment 2. Sign-up and profile (Member 1, 0:45)

**Screen (Aina's phone):**
1. Register with a gmail address. The error appears.
2. Register with a @siswa.um.edu.my address. The code screen appears.
3. Enter the code.
4. The "How will you use UMPooling?" step: pick Passenger.
5. Open Profile: verified badge, Green Commuter Tier, stats.

Show the labels FR1.1, FR1.2 and FR1.3 on screen as each part comes up.

> Only UM emails can register, and the server checks this too, not just the app. Nobody gets in until they type the code from their UM inbox. Then each user picks a role: passenger, driver or both. Drivers add their vehicle: type, plate, colour, fuel and passenger seats. That vehicle data sets the emission factor for CO2. The profile shows the verified badge and the Green Commuter Tier, which grows with every shared trip.

### Segment 3. Routes, matching and feed (Member 5, 1:00)

**Screen:**
1. Aina: Saved routes. Add "Tiara Damansara to FSKTM, 8:00" with the clock picker.
2. Aina: Schedule a Ride for tomorrow 8:00.
3. Hafiz's phone: the push "Ride request near your route" with time, seats and estimated CO2.
4. Hafiz: Offer a Ride, Pacific Star to FSKTM.
5. Aina: Available Rides with filters, sort by "Most CO2 saved", CO2 on each card.

> I built Module 2, ride matching. Aina saves the routes she takes every week. When she asks for a ride, the server looks for drivers whose route starts within 500 metres, ends within 300 metres, and leaves within 15 minutes of hers. Hafiz gets a push straight away with the time, seats and the CO2 they would save together. In the feed, Aina can filter by place and time, and sort by most CO2 saved. The climate impact is right there when she makes the choice.


### Segment 4. Offer, booking, ticket and chat (Member 2, then Member 3, 1:15)

**Screen:**
1. Hafiz: Offer form. The price field stops at the cap. Seats go up to the number set in My vehicle.
2. Aina: open the offer and book one seat. Her ticket shows a 4-digit start code.
3. Two phones side by side for the chat, with the header showing name, route and time. Send "I'm at the Tiara guardhouse" and watch it appear on Hafiz's phone.

> **Member 2:** Drivers can only suggest a fuel-sharing contribution, capped by the server, and money is settled outside the app, so it stays non-commercial. When Aina books, one database transaction locks the offer, checks the seats and creates the booking, so two people can never get the last seat. Her ticket has a start code that only she can see.
>
> **Member 3:** To agree the pickup, they chat right here instead of in a Telegram group. Messages arrive in real time, and only the two people on the trip can read them.

### Segment 5. Trip progress and trip end (Member 2, 1:05)

**Screen:**
1. Hafiz: "I'm on my way". Aina sees a banner.
2. Hafiz: "I've arrived".
3. Hafiz types a wrong code, which is refused, then Aina's correct code.
4. Hafiz: Start trip.
5. Hafiz: End trip. Aina: Confirm arrival.
6. Both phones: the trip summary with CO2 saved.

> Every step updates the other phone: on my way, arrived. The driver can only start the trip after entering the passenger's code, so the trip record shows who actually got in the car, and a wrong code is refused. At the end both sides confirm, and only then is the CO2 credited, once per trip. This verified record is what our dashboard and the staff report are built on.

### Segment 6. Safety (Member 6, 0:55)

**Screen:**
1. Trip record: plate, zones, times.
2. On the SOS screen, hold the button for 3 seconds. The prepared message appears. **Do not send.** Cancel.
3. After the trip, rate Hafiz with 5 stars and a comment. His trust rating updates.

> I built Module 4, safety. Each trip stores a record with the vehicle plate, zones and times, and only the people on the trip can see it. During an active trip, holding SOS for three seconds prepares a message with the trip details and location, for an emergency contact or UM Security. It never sends by itself; you can review it or cancel. After the trip, each side rates the other once, and those ratings form the trust rating on the profile.

### Segment 7. AI features and impact (Member 4, 1:35)

**Screen:**
1. Aina taps the mic and says in Malay: "Saya nak balik KK4 dari fakulti undang-undang petang ni pukul 5.30". The fields fill in: from Law, to KK4, today 17:30.
2. Show the confirm step.
3. Turn on airplane mode, speak again, and show the offline parser still filling the fields.
4. Show the pickup-group suggestion.
5. Aina: the "Your week in CO₂" notification, tapped to open Carbon Footprint with the week and month chart, tip and tier.
6. Scroll to the faculty and college leaderboards.
7. Staff analyst phone: Campus impact report with the week picker, the totals, the 8-week trend, the faculty table and Share.

> I built Module 5. Typing a full request while running to class is slow, so Aina can just speak, in English, Malay or both. The sentence goes to a cloud language model on our server, never with her location or identity, and comes back as structured fields that she checks and confirms. If the model is slow or offline, a parser on the phone fills the same fields, so she is never stuck.
>
> In our live checks the model answered in one to five seconds, refused a prompt-injection attempt, and when the service was rate-limited the phone's own parser still filled in the right fields. The offline parser is covered by unit tests in English and Malay.
>
> Grouping clusters passengers from the same area and departure window. On survey-based test data, all 9 suggested groups were sensible.
>
> The CO2 number itself is not AI. It is a formula: passengers times distance times the emission factor, and it matched our hand calculations in 12 of 12 cases.
>
> The dashboard turns those numbers into awareness: your weekly CO2, a tip and your tier. And every Monday morning, everyone who shared a ride gets a short summary of the CO2 they avoided that week, with a tip for the next one. Leaderboards compare faculties and colleges, never individuals. And for UM, the staff analyst sees an anonymised weekly report, with groups of fewer than five people hidden, which they can share for sustainability planning.

**Note:** the grouping screen runs only with sample data (a stated limitation). Show it from demo mode and say so on camera: "This is shown with sample data; live grouping needs more riders than our pilot has."

### Segment 8. Design and usability (Member 3, 1:05)

**Screen:**
1. Side by side: light and dark theme.
2. English, then Bahasa Melayu.
3. Text size at the largest setting.
4. TalkBack reading the booking button.
5. A status chip that has both colour and text.

> I led the design. We used a warm peach and coral palette with deep brown text for contrast, and one main action per screen. The things you do most, like finding a ride, are on Home, and the bottom bar keeps every main area one tap away, with the voice button in the middle. Because UM is diverse, the whole app is in English and Bahasa Melayu, works in dark mode, scales with large text, and every control has a TalkBack label. We never use colour alone for a status; there is always text or an icon too.

### Segment 9. Technical implementation (Member 2, 1:15)

**Screen:**
1. Architecture diagram: Android app, Supabase (Auth, Postgres and PostGIS, Row Level Security, Realtime, Edge Functions), Gemini and FCM.
2. The 8-line seat-locking SQL snippet.
3. The privacy policy snippet.

> The app is Kotlin with Jetpack Compose, following MVVM. The backend is Supabase. Postgres with PostGIS does the spatial matching, and Row Level Security protects every table. Important rules, like booking, starting a trip or crediting CO2, live in database functions, so the app cannot cheat them. Database triggers write notifications, and an Edge Function sends them as push messages through Firebase Cloud Messaging. A second Edge Function calls Gemini, so the API key never leaves the server. Everything is version-controlled as 26 SQL migrations, and every change runs 215 unit tests and Android lint.

### Segment 10. NFR verification (Member 6, 1:10)

**Screen:**
1. Results table for NFR1: notification latency, screen loads and the 100-user run, as median and 95th percentile against the target.
2. The NFR2 checklist with a pass mark on each check.
3. A failed cross-user read in the SQL output.

> NFR1 is performance. We timed 20 ride-request notifications: the median was **[PENDING]** seconds and the slowest **[PENDING]**, against our 5-second target. Main screens loaded in **[PENDING]** seconds at the 95th percentile, and with 100 simulated users the error rate was **[PENDING]**.
>
> NFR2 is security and privacy. We tried what an attacker would: using the app before verifying, calling functions while signed out, reading another user's bookings and messages, making ourselves a staff analyst, and opening the staff report as a normal student. **[PENDING: all refused]**. Groups under five never appear, and the repository contains no keys.

### Segment 11. Stakeholder validation (Member 1, then Member 3, 1:05)

**Screen:**
1. Survey charts.
2. User test summary: SUS score, time to book, and the CO2 question.
3. Quote from the UM unit, if one replied.

> **Member 1:** The survey shaped our requirements. Matching was the top worry at 63%, so it became Module 2. Safety at 53% became Module 4. And 70% said RM5 or less is fair for a short trip, which set our contribution cap.
>
> **Member 3:** Then we tested the prototype with **[PENDING: N]** UM students. They booked a ride in a median of **[PENDING]** seconds, and the average SUS score was **[PENDING]**. **[PENDING: X of N]** said seeing the CO2 saved made them more willing to carpool. Because of their feedback we **[PENDING: one concrete change]**.
>
> **[PENDING]** If the Sustainability Centre replies, add one sentence: what they said about the staff report.

### Segment 12. Team contributions (all six, 0:40)

**Screen:** a roles slide. Each member appears for about 6 seconds with a name caption added in editing.

- **Member 1:** I managed the project and built sign-up, profiles, the notification inbox and trip progress.
- **Member 2:** I designed the database and security rules and built booking and trip completion.
- **Member 3:** I designed the interface, chat and accessibility.
- **Member 4:** I built the AI parser, grouping, CO2 and the dashboard data.
- **Member 5:** I built saved routes, the map picker, matching and the ride feed.
- **Member 6:** I built the trip record and ratings and ran our tests.

### Segment 13. Closing summary (Member 1, 0:50)

**Screen:** summary slide with three columns: achievements, lessons, next steps.

> To sum up: UMPooling has all five modules working end to end on a live backend, an AI assistant that understands English and Malay, and a climate dashboard for both students and UM staff.
>
> Our biggest lesson was that real testing finds real problems: running the full trip on three phones uncovered more than 40 issues that we fixed.
>
> Next, we want to pilot it with one residential college and FSKTM, review the staff report with the UM Sustainability Centre, and switch on live pickup grouping and saved-route alerts once there are enough riders. We think it can help make UM a place where the greener choice is also the easier one. Thank you.

## 3. Recording setup: three emulators and Google Meet

Member 1 runs **three emulators** on one PC. Everyone joins a Google Meet, and each member speaks their own segment with their camera on.

| Emulator | Account | Used in segments |
|---|---|---|
| A (left) | Aina, passenger | 2, 3, 4, 5, 6, 7, 8 |
| B (right) | Hafiz, driver (Both role, vehicle with 4 seats) | 3, 4, 5 |
| C | Sign-up take first, then the staff analyst account | 2 (sign-up), 7 (staff report) |

Why three:
- Chat (segment 4) and trip progress (segment 5) need passenger and driver **on screen side by side**, so A and B are open together.
- The staff report needs the staff role, which cannot be switched in the app. That is why there is a third account on C.
- A fourth emulator is not needed.

Sign-up take (segment 2):
- It needs a UM email that has never registered in UMPooling, and access to its inbox for the code.
- If none of the team accounts is unused, a teammate who has not signed up yet can do this take on their own PC and share their screen. Otherwise, record it on C before signing in as the staff analyst.

Capture:
- In Meet, share the **entire screen** (not a single window) with A and B arranged side by side. Then both phones are visible at once.
- For better image quality, record locally with OBS while Meet carries the voices. Use Meet's own recording only if your UM account allows it. Check this before recording day.
- Teammates who operate a phone themselves (for example the sign-up take) share their own screen during their segment.

Keep the emulator clock on Malaysia time. Post Hafiz's offer with a departure less than 2 hours ahead: the pickup buttons ("I'm on my way", "I've arrived") open 2 hours before departure.

## 4. Before recording

- [ ] Every [PENDING] is replaced or cut.
- [ ] Test accounts renamed to Aina, Hafiz and the staff analyst. No real names, emails or phone numbers on screen.
- [ ] Clean data: one open offer, no stray notifications, clock set to Malaysia time, battery and signal icons tidy.
- [ ] Push works on all phones. Gemini key active. Airplane-mode take for the offline parser.
- [ ] The SOS take never sends a real message.
- [ ] Slides ready: overview, architecture, results tables, stakeholder charts, roles, closing.
- [ ] Each member has rehearsed and timed their part.

## 5. File and quality

- MP4 (H.264, AAC), 1080p, English narration and English subtitles. Length between 10:00 and 15:00.
- Steady audio level, quiet room, headset microphone.
- Blur anything personal that appears by accident.
- Check the upload place and size limit with the lecturer before the deadline.
