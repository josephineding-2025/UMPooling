# BUGS

Rules: one row per bug. Fix it on a `fix/<short-name>` branch and move the row to "Closed" in the same pull request.

Test round 1: full-system run on a phone and emulator, 21 Dec 2026, found by Member 1. Bugs are grouped by test scenario. The same problem reported twice is merged into one row.

Test setup note: the emulator clock was 8 hours fast (auto time off, timezone GMT) until 19:39 on 21 Dec, so the app thought it was 8 hours later than it was. It was corrected to network time and Asia/Kuala_Lumpur. Every check that uses the device clock (offer in the future, already departed, ride now or later) was retested with the correct clock on 22 Dec (B-10, B-13, B-14). Before each test day, check that every test device shows the correct Malaysia time.

## Device-test round summary - Week 11 (23 Dec 2026, Member 5)

Complete record of every issue raised and every change made in the Week 11 real-device
testing round (phone: Vivo V2319; emulator: Pixel 10). Code on branch
`fix/week9-device-testing`, commits 7aaa796..88eee33. Unit tests: 212 pass throughout.

### 1. FIXED and verified on the phone

| ID / change | What was wrong | Fix |
|---|---|---|
| B-48 | Seat +/- selector in Review booking had no label or TalkBack description | Labelled "Seats you want to book" / "Tempat duduk yang anda mahu tempah", content descriptions, live region |
| B-49 | Register error dialog title said "Design preview" | "Please note" / "Sila perhatikan" |
| B-53 | Posting an offer with missing session/coordinates silently navigated away | Error shown, stays on form; demo mode only takes the preview path |
| B-43 app | Offer a Ride capped at 4 seats regardless of car | My Vehicle Passenger seats picker (4 or 6); Offer a Ride reads it |
| Layout drift | Offer a Ride cards/seat row/date fields/submit used bespoke styles | Replaced with shared Glass / FormChoice / FilledIconButton / RideAction |
| Casing | "Offer a ride" inconsistent | "Offer a Ride" everywhere; lowercase hack removed |
| Saved routes: duplicates | Saving appended a local copy beside the DB row | DB row is the single source of truth for signed-in users |
| Saved routes: delete UX | Plain text link under card, no confirm | Delete icon on card + confirm dialog (EN/MS) |
| Saved routes: seconds in time | "08:30:00" | Trailing ":00" stripped |
| Saved routes: double add buttons | Header + button AND dashed row | Header button removed |
| Saved routes: white rectangle | Double stacked backgrounds bled outside the circle clip | Fill redrawn in the same draw phase as the dash |
| Saved routes: Saved places chips dead + redundant | Section removed entirely (team decision) |
| Passenger seats chips | Showed "%1$d seats" literally | Per-chip formatted labels: "4 seats" / "6 seats" |
| Offer prefill | Offer a Ride started with KK11/Engineering demo defaults | Both fields start empty like Schedule a Ride |
| Home From/To clearing | No way to empty a chosen place | Clear (X) on RouteInput and shared LocationSelectorField |
| B-09 rework | Both-role users: Find a Carpool then "Continue as" dialog | Two buttons on Home: Find a Carpool + full-width Offer a Ride on its own line; dialog removed; pre-fills the offer form with the Home places |
| Home corners | 16-18dp mixed rounding | All "Where are you going?" controls and Quick Actions at 28dp |
| Button icons | Offer icon dark-grey PNG, invisible; same car icon as Find; font mismatch | White vector icons (Search / Add), both labels 16sp SemiBold |
| Feed card | Route truncated, km buried in CO2 line, oversized fonts | 2-line route, separate departure/km line at 12sp, smaller price |

### 2. FIXED - backend/migrations (run by Member 2 on the live project, 23 Dec)

| ID / change | What it does |
|---|---|
| B-54 - Migration 25 | Live database had no client RLS policies (only the local test fixture) - every insert failed. `20261223000025_client_write_policies.sql` adds policies for trip_offers, saved_routes, ride_requests. **Run 23 Dec.** |
| B-43 db - Migration 26 | `users.passenger_seats` column (2..6) + grant. **Run 23 Dec.** |
| Migration 27 | Road-circuity factor in the two SQL functions updated 1.3 to 1.8 (matching trigger + completion fallback). **Run 23 Dec.** |

### 3. DATA/CALIBRATION work

| Change | Detail |
|---|---|
| Circuity factor 1.3 -> 1.8 | FSKTM-KK13 estimated 1.9 km vs ~3.5 km real. Calibrated against OSRM real driving routes: 234 pairs queried, 187 valid, median factor 1.83. Data: `evidence/route-circuity-calibration.csv/.md` |
| Real route distances | Offer a Ride now queries OSRM (free, no key) for the actual driving distance, picks the lowest-duration route (matches real driving: FSKTM-KL Sentral 9.8 km, not the 6.9 km shortcut), falls back to Haversine x 1.8 offline, caches results |
| Suggested contribution | Was hardcoded RM 4.00; now max(RM 1.00, distance x RM 0.45/km) rounded to 50 sen, capped at RM 8; formula shown on screen. RM 0.45/km derivation in `docs/co2-formula.md` section 3 (fuel + servicing + toll + insurance/depreciation) |

### 4. OPEN - needs team discussion (not code fixes)

| ID | Question for the team |
|---|---|
| B-52 | Should `start_trip()` refuse too-late starts (e.g. departure + 2 hours)? Currently only too-early is refused. Needs a grace-period decision, then a small migration. |
| GPS auto-detect for Home "From" | New feature: no location code exists today (permission is SOS-only). "Location only for SOS" is a defensible privacy stance; discuss after feature freeze. |
| Home From/To input style vs Schedule/Offer | Home uses its own compact pill; Schedule/Offer use the shared OutlinedTextField. Unifying changes Member 3's Home design - her call. |

### 5. Privacy note update needed (Member 1)

Offer a Ride route distances are now fetched from OSRM (public routing service): only the
two selected location coordinates are sent, no user identifier or device data. The privacy
notice should gain one line: "When you pick locations for an offer, their coordinates are
sent to a routing service to calculate the driving distance."

## Open

### S2 Profile, roles and permissions

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-12 | FR1.3 | Edit profile, choose Both, Car, Petrol, plate and model filled, tap Save profile | Profile saved | "Could not save. Check your connection and try again." Not reproduced on 22 Dec: saving Both, Car, Petrol with plate and model worked on the emulator. The real server error is now written to the device log (tag `ProfileRepository`), so capture it with logcat if it happens again |

### S10 Staff view (test round 1, 22 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-41 | FR5 (staff) | Sign in as a staff analyst and open Carbon Footprint | Staff see the weekly faculty and college impact report (groups of 5 or more users only) | Not tested yet |

### S11 Names, seats and Home page (test round 1, 22 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-43 | FR1.3, FR2.2 | Driver with a 7-seater opens Offer a Ride | My vehicle records passenger seats (4 for a standard car, up to 6 for a 7-seater); Offer a Ride allows up to that number | Offer a Ride is fixed at a maximum of 4 passenger seats. **Resolved 23 Dec 2026 (Member 5)**: app side fixed (Passenger seats picker, Offer reads it) and migration 26 run on the live project the same day. Device retest pending to record the saved seats in evidence |

### S12 Saved routes (test round 1, 22 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-46 | FR2.1 | Home, Saved (or See All), add a route (pickup, destination, preferred time), reopen the app or sign in on another device | Saved routes live in the database only (`saved_routes`), appear on every device, can be edited and deleted, and "Find ride" on a route opens the feed already filtered to that pickup, destination and time. Saved places open a search from that place. A failed save says why | Not complete. Code review on 22 Dec: routes save twice (phone card + database), database save/delete failures are silent, "Find ride" opens the unfiltered feed, Saved places chips do nothing, preferred time is free text, "Delete route" has no confirm. **Resolved 23 Dec 2026 (Member 5)**: live insert failure root-caused to missing client RLS policies (B-54) and fixed by migration 25 (run same day). The usability issues found on 22 Dec (duplicate rows, silent failures, dead chips, no confirm, duplicate +) were also fixed in this branch; Save a route now succeeds and shows once |

### S13 Auth, booking, layout and offer posting (found by Member 5, device tests on phone and emulator, 23 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-50 | Global (stability) | 1. Emulator, register form. 2. Type into several fields with the Gboard keyboard (autocorrect on), switch fields quickly | Typing is captured as typed; app stays responsive | Two issues on the emulator: (a) MainActivity ANR twice ("not responding, waited 15039ms") while typing with Gboard and Google Translate popup appearing over the app — app frozen and had to be force-stopped; (b) keyboard autocorrect silently alters `adb input text` strings, which blocked automated field filling. (a) needs investigation on a physical phone to confirm it is not emulator-only; (b) is a test-environment note, not a user bug. Owner: Shao Ern (retest on phone), escalate to Member 2 if ANR reproduces on device |
| B-51 | FR3.2 (found by Member 5, device test, 23 Dec 2026) | Driver opens an offer whose departure time has passed and presses Cancel offer | An expired (past-departure) offer is read-only | **Resolved 23 Dec (team decision: label as expired, allow no actions)**: the offer detail now shows "This ride's departure time has passed..." and the Cancel offer button is hidden for past-departure offers |
| B-52 | FR3.2 (found by Member 5, device test, 23 Dec 2026) | Driver presses Start trip on an offer whose departure has long passed | Starting is bounded: e.g. refused after departure + 2 hours, or offers auto-expire | `start_trip()` (migration 23:446) only refuses too-early starts; there is no too-late check. An expired offer with confirmed bookings and entered start codes can still be started, so the trip record start_time can diverge arbitrarily from the real journey. Owner: Member 2 (needs a team decision on the grace period) |
| B-54 | FR1.3, FR2.2 (found by Member 5, device test, 23 Dec 2026) | Driver signs in on a real device, presses Confirm and Post Offer on a completed form | The offer is stored and appears in the feed | The live database rejects every client insert: "new row violates row-level security policy" on `trip_offers`, `saved_routes` and `ride_requests`. The client RLS policies exist only in the local test fixture (`supabase/tests/fixtures/base_schema.sql:89-94`) and were never applied to the live project by migrations 1-24. **Resolved 23 Dec 2026**: migration 25 (`20261223000025_client_write_policies.sql`) written and run on the live project the same day. Post-offer and save-route retest recorded in evidence/test-results.md |
## Closed

| ID | Fixed by | Date | Fix summary (commit or pull request) |
|---|---|---|---|
| B-48 | Member 5 (Ng Shao Ern) | 23 Dec 2026 | Seat stepper in Review booking now labelled "Seats you want to book" / "Tempat duduk yang anda mahu tempah", with TalkBack content descriptions on both buttons and the count ("2 of 3 available seats selected", live region). Fixed in `fix/week9-device-testing` (commit 7aaa796, LiveBookingScreen.kt). Verified on the phone: label shows, +/- changes the total |
| B-49 | Member 5 (Ng Shao Ern) | 23 Dec 2026 | Notice dialog title is now "Please note" / "Sila perhatikan" (`notice_title` string) instead of the demo string "Design preview". Fixed in `fix/week9-device-testing` (commit 7aaa796, UMPoolingApp.kt). Verified on the phone: gmail registration shows "Please note / Use a valid @siswa.um.edu.my or @um.edu.my address." (screenshot in evidence/screenshots/week9/) |
| B-53 | Member 5 (Ng Shao Ern) | 23 Dec 2026 | Offer submit no longer silently navigates away when the session or coordinates are missing: a real session problem shows "Could not publish this offer..." / Malay equivalent and stays on the form; only demo mode takes the preview path. Fixed in `fix/week9-device-testing` (commit 7aaa796 + follow-up, OfferRideScreen.kt) |
| B-01 | Member 1 | 22 Dec 2026 | Required "How will you use UMPooling?" step after sign-in until the role is confirmed (`users.role_confirmed_at`, migration 17). Existing accounts see it once, prefilled. Only way out is Log out |
| B-02 | Member 1 | 22 Dec 2026 | Driver or Both opens a required vehicle card: type, plate, model, colour (new `vehicle_colour`) and fuel. `set_my_role` refuses Driver or Both until all five are saved. Passenger skips it |
| B-03 | Member 1 | 22 Dec 2026 | Cause: the auth library re-initialises when the app goes to the background, and the app treated that as "still signing in", which discarded the screen history. A signed-in user now stays on the same page. Verified after 3 s and 60 s in the background |
| B-11 | Member 1 | 21 Dec 2026 | Server errors mapped to specific messages (too early, no confirmed passengers, waiting for passenger, already started). Showing them as a pop-up is tracked in B-23. Commit b2f0120 |
| B-15 | Member 1 | 21 Dec 2026 | Feed card, time filter and driver Trip Details convert the database time to Malaysia time. `fix/feed-departure-timezone` |
| B-16 | Member 1 | 21 Dec 2026 | Home tab pops back to Home and never restores a saved stack. `fix/home-tab-navigation` |
| B-04 | Member 1 | 22 Dec 2026 | Personal details (name, faculty, area, college, role) and My vehicle (type, plate, model, colour, fuel) are separate screens |
| B-05 | Member 1 | 22 Dec 2026 | My vehicle is hidden for Passenger; switching to Passenger asks first and removes the vehicle |
| B-06 | Member 1 | 22 Dec 2026 | Role badge on the Profile tab and "Change" in Personal details open Change role. Driver or Both without a full vehicle goes to My vehicle ("Save and switch to Driver"), and the role only changes when the vehicle is saved |
| B-07 | Member 1 | 22 Dec 2026 | Rides opens My rides (date, route, passengers, CO2 per trip; also used for Ride history), Rating opens My ratings (average, stars, tags, comment, date; reviewers hidden), CO2 opens Carbon Footprint |
| B-08 | Member 1 | 22 Dec 2026 | Find a Carpool, Schedule a Ride and Offer a Ride ask for an emergency contact first, with "Add contact" to the Emergency contact screen |
| B-09 | Member 1 | 22 Dec 2026 | Passenger: no Offer a Ride, offering is blocked with a reason. Driver: "Ready to drive?" card, Ride requests (requests that overlap the driver's offers), booking is blocked with a reason. Both: Find a Carpool asks "Passenger or Driver" every time |
| B-31 | Member 1 | 22 Dec 2026 | `RequestStatus` now uses the live `request_status` labels (pending, accepted, rejected, cancelled). Cancelling a request sends `cancelled`; Ride requests filters `pending` on the server again. Test schema updated to match. Retest B-13 with this fix |
| B-10 | Member 1 | 22 Dec 2026 | Trip Details says exactly why a ride cannot be booked: your own ride, already left, no longer open, or not enough seats |
| B-13 | Member 1 | 22 Dec 2026 | Schedule a Ride saves the request, shows "Ride request scheduled" and opens My Trips (passenger side), where the request is Posted and can be cancelled. Cause: the screen sent users to Available Rides and My Trips never loaded ride requests |
| B-14 | Member 1 | 22 Dec 2026 | Booking failures show the server reason in a pop-up. A passenger can book again after a cancelled or rejected booking on the same ride (it used to fail with "a booking already exists"). Booking verified end to end on two emulators (migration 18) |
| B-17 | Member 1 | 22 Dec 2026 | Find a Carpool keeps the Home search (pickup, destination, date), sorts by "Best match" (pickup distance plus closeness to the preferred time) and shows up to 3 "Recommended for you" rides near the pickup |
| B-18 | Member 1 | 22 Dec 2026 | A booking starts as "Waiting for driver" and holds its seats; the driver accepts or rejects it in Trip details (respond_booking, migration 18). Pending bookings are rejected when the trip starts |
| B-19 | Member 1 | 22 Dec 2026 | Trip cards show campus names |
| B-20 | Member 1 | 22 Dec 2026 | Trip cards and tickets show "UMP-" plus 8 characters |
| B-21 | Member 1 | 22 Dec 2026 | Statuses are translated labels; the ticket shows the status once |
| B-22 | Member 1 | 22 Dec 2026 | Start trip and Finish trip are greyed out with the reason: no confirmed passenger, too early (with the exact start time), or waiting for a passenger to confirm the end |
| B-23 | Member 1 | 22 Dec 2026 | Failed trip, booking and request actions explain the reason in a pop-up |
| B-24 | Member 1 | 22 Dec 2026 | Trips tab has an "As passenger / As driver" switch for Both, remembered between visits; Passenger and Driver see only their side |
| B-25 | Member 1 | 22 Dec 2026 | Filters and badges: Posted, Pending, Confirmed, Active, Completed, Expired, Cancelled. Drivers offer one of their rides on a passenger request ("Offer my ride"); the passenger accepts or declines on the Trips card (migrations 18 and 19) |
| B-26 | Member 1 | 22 Dec 2026 | Trips and Trip details load on open only; pull down or tap refresh to reload |
| B-27 | Member 1 | 22 Dec 2026 | Driver offers and trips use the driver card: seats left and booked, Review requests or Details, never "Message driver" |
| B-32 | Member 1 | 22 Dec 2026 | Passenger chose FSKTM as pickup on a KK2 ride, but the booking showed KK2. Causes: the pickup was pre-filled from an earlier search and could override the choice, and tickets and cards showed the ride's start instead of the passenger's pickup. Pickup now starts at the ride's start and only the passenger changes it; tickets, trip cards and the driver's request show the passenger's pickup. A different pickup is highlighted for the driver, who may propose a price; the passenger must accept it (migrations 20, 21). Price per seat RM0 to RM8 |
| B-28 | Member 1 | 22 Dec 2026 | Voice works on the emulator with the host microphone (Extended controls, Microphone, "Virtual microphone uses host audio input"). Speech errors now give the reason (permission, network, busy, language, nothing heard), and words heard while holding are kept |
| B-29 | Member 1 | 22 Dec 2026 | parse-ride-request deployed. Enter sends the request; the result opens Schedule a Ride filled in (pickup, destination, date, time, seats). Parser names map to campus places, off-campus hubs (KL Sentral, Mid Valley, ...) added, "8 a.m." and "KK12" handled in both parsers, no time means "Leave now". Add GEMINI_API_KEY for AI parsing; without it the rule-based parser is used |
| B-39 | Member 1 | 22 Dec 2026 | Cause: the SOS page (scrollable) was drawn inside the trip page (also scrollable), which crashes Compose. The SOS page now opens on its own for an in-progress trip. Its button reads "Prepare message" so it fits, and the trip line and message use place names instead of codes. Verified on the emulator; no SOS message was sent |
| B-40 | Member 1 | 22 Dec 2026 | Call button removed from the message page; driver and passenger contact each other only through in-app messages |
| B-42 | Member 1 | 22 Dec 2026 | Home greets with the whole display name (a long name uses a slightly smaller font so it fits). The sample name "Nisha" appears only in demo mode. The rating screen fallback is tracked in B-38 |
| B-44 | Member 1 | 22 Dec 2026 | "See All" opens every quick action in place (Ride Requests for Both, My Trips, Ride History, My Ratings, Emergency Contact) and turns into "Show less". Saved uses a pin icon so the star is only for ratings. Removed 80 unused strings and two lint warnings on the way (lint 144 to 58 warnings) |
| B-45 | Member 1 | 22 Dec 2026 | Home shows "Your rides": the user's active, confirmed, pending and posted rides (passenger, driver or both by role), active first then soonest, up to 3, with "See All" to My Trips. Rides more than 2 hours past departure that never started are left out. Loading, failure with Retry, and an empty state with Find a Carpool or Offer a Ride |
| B-30 | Member 1 | 23 Dec 2026 | Cause: the push worker's Firebase service-account secrets came from a different Firebase project than the app. The secrets now come from the app's project (umpooling) and swift-worker was redeployed with step-by-step failure logs. Verified both ways on two emulators: a chat message from the passenger reached the driver and the reply reached the passenger as a push within about 10 seconds |
| B-34 | Member 1 | 23 Dec 2026 | Driver taps "I've arrived" for each passenger (Pickups card in Trip details). The passenger gets a pop-up in the app, a push in the background and "Your driver has arrived" on the ticket (migration 23) |
| B-35 | Member 1 | 23 Dec 2026 | Driver taps "I'm on my way" before the trip; confirmed passengers get a banner and push, and their ticket shows "Your driver is on the way" (migration 23) |
| B-36 | Member 1 | 23 Dec 2026 | The ticket shows the passenger's start code (last 4 digits of the matric number in the UM email). The driver enters it to confirm the pickup; the server checks it and refuses a wrong code. Start trip needs at least one picked-up passenger (migration 23) |
| B-37 | Member 1 | 23 Dec 2026 | The driver taps End trip and each picked-up passenger taps Confirm trip ended, in either order. The trip finishes when both sides confirmed, then both see the CO2 result. If a passenger never confirms, the driver can finish 10 minutes later. Open screens refresh when the other side acts (migrations 23, 24). Verified both orders on two emulators |
| B-38 | Member 1 | 23 Dec 2026 | The rating screen shows the real name, initials, route and time of the person being rated (e.g. "How was your ride with Josephine Ding Jie Yu?") instead of "Daniel" |
| B-47 | Member 1 | 23 Dec 2026 | Notifications are kept on the server (public.notifications, migration 23), added by the database for bookings, accepts, price changes, ride offers, messages and every trip step. The tab lists them newest first with unread dots, the same on every device; tapping opens the right screen and marks it read. New ones pop up while the app is open and are pushed in the background |
| B-33 | Member 1 | 23 Dec 2026 | Verified on two emulators: a message appears in the other person's open chat within 3 seconds (Realtime, with a 30-second fallback), arrives as a push in the background and is listed in Notifications. The chat header now shows the other person's name, initials and the ride (route and time) instead of "Conversation". Only people on the booking or trip can read it (database rules) |
