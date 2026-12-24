# BUGS

Rules: one row per bug. Fix it on a `fix/<short-name>` branch and move the row to "Closed" in the same pull request.

Test round 1: full-system run on a phone and emulator, 21 Dec 2026, found by Member 1. Bugs are grouped by test scenario. The same problem reported twice is merged into one row.

Test setup note: the emulator clock was 8 hours fast (auto time off, timezone GMT) until 19:39 on 21 Dec, so the app thought it was 8 hours later than it was. It was corrected to network time and Asia/Kuala_Lumpur. Every check that uses the device clock (offer in the future, already departed, ride now or later) was retested with the correct clock on 22 Dec (B-10, B-13, B-14). Before each test day, check that every test device shows the correct Malaysia time.

## Open

### S2 Profile, roles and permissions

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-12 | FR1.3 | Edit profile, choose Both, Car, Petrol, plate and model filled, tap Save profile | Profile saved | "Could not save. Check your connection and try again." Not reproduced on 22 Dec: saving Both, Car, Petrol with plate and model worked on the emulator. The real server error is now written to the device log (tag `ProfileRepository`), so capture it with logcat if it happens again |

### S11 Names, seats and Home page (test round 1, 22 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|

### Usability testing findings (14–23 Dec 2026)

> Note: Entries `U-01`–`U-05` below come from the 8 usability sessions recorded in `evidence/user-tests/SUMMARY.md`.

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| U-03 | FR5.1 | `[Usability]` (Medium) Speak an informal Malay/Manglish campus route in Voice Request (T2) when speech recognition mishears a place name | Clear visual prompt highlighting the editable field and "Fill in manually" fallback | 2/8 participants (`P03`, `P04`) hesitated before noticing how to edit parsed fields manually |
| U-04 | FR5.3, FR1.3 | `[Usability]` (Medium) From Home or Profile, try to view cumulative CO₂ saved and Green Commuter Tier (T8) | Direct, obvious navigation from Profile CO₂ stats and Home to the Carbon Footprint dashboard | 2/8 participants (`P04`, `P08`) opened Profile first and needed a hint to locate the full Carbon Footprint dashboard |
| U-05 | FR3.2 | `[Usability]` (Low) Tap "Confirm trip ended" at arrival (T6) | Immediate loading/confirmation indicator while the trip-end CO₂ summary loads | 1/8 participant (`P06`) tapped twice during a brief pause before the CO₂ result appeared |

## Closed

| ID | Fixed by | Date | Fix summary (commit or pull request) |
|---|---|---|---|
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
| B-46 | Member 1 | 23 Dec 2026 | Saved routes live only in the database (no second phone copy, so no duplicates), load and save failures say why, the usual time is picked with a clock, and "Find ride" opens Available Rides filtered to the route (drivers get "Offer ride" filled in). Saved places start a search from that place. Delete asks first. Shadowed cards on this screen and in Available Rides are now opaque, which removes the light box that showed through them |
| B-43 | Member 1 | 23 Dec 2026 | My vehicle has a Passenger seats stepper (1 to 6 for a car; a motorcycle is always 1; existing cars start at 4). Offer a Ride allows up to that number and the server refuses more (migration 25). Verified: set 6, Offer a Ride went up to 6 and stopped |
| B-41 | Member 1 | 23 Dec 2026 | Verified with a staff analyst account (role set by the project owner in the database): Profile shows "Staff analyst" with no role change and no vehicle, and Carbon Footprint shows the weekly faculty and college report, loading without error and stepping back and forward by week. Only groups of 5 or more commuters appear. The card was renamed from "Staff aggregate" to "Weekly faculty and college report", says why small groups are hidden, and uses arrow buttons around a centred week label |
| U-01 | Member 3 / Member 4 | 22 Dec 2026 | `[Usability]` (High, `evidence/user-tests/SUMMARY.md`, T4: 3/8 participants `P03, P04, P08` hesitated checking booked seats): Booking review spells out the seats and total ("3 seats × RM 2.00 = RM 6.00") and the button names the count ("Send request for 3 seats"); fixed 24 Dec, screenshot `evidence/screenshots/week11/U-01-seat-count-review.png` |
| U-02 | Member 3 / Member 6 | 22 Dec 2026 | `[Usability]` (High, `evidence/user-tests/SUMMARY.md`, T9: 3/8 participants `P02, P04, P06` had to scroll for SOS): SOS is now the first action on the trip page during an active trip, visible without scrolling (was the last action); fixed 24 Dec |
