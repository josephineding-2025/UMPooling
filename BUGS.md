# BUGS

Rules: one row per bug. Fix it on a `fix/<short-name>` branch and move the row to "Closed" in the same pull request.

Test round 1: full-system run on a phone and emulator, 21 Dec 2026, found by Member 1. Bugs are grouped by test scenario. The same problem reported twice is merged into one row.

Test setup note: the emulator clock was 8 hours fast (auto time off, timezone GMT) until 19:39 on 21 Dec, so the app thought it was 8 hours later than it was. It was corrected to network time and Asia/Kuala_Lumpur. Every check that uses the device clock (offer in the future, already departed, ride now or later) was retested with the correct clock on 22 Dec (B-10, B-13, B-14). Before each test day, check that every test device shows the correct Malaysia time.

## Open

### S2 Profile, roles and permissions

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-12 | FR1.3 | Edit profile, choose Both, Car, Petrol, plate and model filled, tap Save profile | Profile saved | "Could not save. Check your connection and try again." Not reproduced on 22 Dec: saving Both, Car, Petrol with plate and model worked on the emulator. The real server error is now written to the device log (tag `ProfileRepository`), so capture it with logcat if it happens again |

### S4 Voice request and push (test round 1, 22 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-30 | FR2.5 (push) | Trigger an event that should notify another user: a passenger books a driver's offer, a chat message, a driver accepts | The other user's device shows a push notification | No push notification arrives for any of the three events, on both the emulator and a real phone. The database reaches the push worker, but it answers "Delivery failed" (503): it fails before sending, most likely at the Firebase sign-in, so the Firebase service-account secrets (FIREBASE_PROJECT_ID, FIREBASE_CLIENT_EMAIL, FIREBASE_PRIVATE_KEY) do not match the app's Firebase project. Waiting for the Firebase project owner. swift-worker now logs the failing step |

### S6 Chat (test round 1, 22 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-33 | FR3.3 (chat) | Driver and passenger on a booking send each other messages, one with the chat closed or the app in the background | Real-time delivery: a new message appears in an open chat at once. A push notification arrives when the app is in the background. A user who is not on the booking or trip cannot see the chat | No notification for either side; a new message only shows after opening the message page again. Related to B-30 (push) |

### S7 Trip completion (test round 1, 22 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-34 | FR4.1 | Driver reaches the pickup point | Driver taps "I have arrived"; the passenger gets a pop-up (app open) or a notification (app in background) | No way to tell the passenger the driver has arrived |
| B-35 | FR4.1 | Driver leaves for the pickup | Driver marks "On the way"; the passenger is notified | No "On the way" step and no notification |
| B-36 | FR4.1 | Driver starts the trip | The driver can start only after entering the passenger's start code: the last 4 digits of the passenger's matric number (e.g. 5876 for 25005876@siswa.um.edu.my) | Start trip needs no code |
| B-37 | FR4.1, FR5 | Trip ends | Both the passenger and the driver confirm the trip ended; then the trip is finalised and both see the CO2 summary | Only the passenger confirms the end and the driver finalises |

### S8 Ratings (test round 1, 22 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-38 | FR4.3 | Open the rating screen after a trip | The real driver or passenger name is shown | Shows a placeholder name such as "Daniel" or "Nisha" |

### S10 Staff view (test round 1, 22 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-41 | FR5 (staff) | Sign in as a staff analyst and open Carbon Footprint | Staff see the weekly faculty and college impact report (groups of 5 or more users only) | Not tested yet |

### S11 Names, seats and Home page (test round 1, 22 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-43 | FR1.3, FR2.2 | Driver with a 7-seater opens Offer a Ride | My vehicle records passenger seats (4 for a standard car, up to 6 for a 7-seater); Offer a Ride allows up to that number | Offer a Ride is fixed at a maximum of 4 passenger seats |

### S12 Saved routes (test round 1, 22 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-46 | FR2.1 | Home, Saved (or See All), add a route (pickup, destination, preferred time), reopen the app or sign in on another device | Saved routes live in the database only (`saved_routes`), appear on every device, can be edited and deleted, and "Find ride" on a route opens the feed already filtered to that pickup, destination and time. Saved places open a search from that place. A failed save says why | Not complete. Code review on 22 Dec: each new route is saved twice, once on the phone (shown again as a second card) and once in the database, so routes duplicate; database save and delete failures are silent; "Find ride" opens the unfiltered feed; the Saved places chips (KK11, FSKTM, Library, KL Sentral) do nothing; preferred time is free text; "Delete route" is a plain text link with no confirm. Whether the live `saved_routes` table accepts the insert is still to be checked on a device |

### S13 Notifications tab (test round 1, 22 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-47 | FR2.5 | After bookings, accepts, offers on requests and chat messages, open the Notifications tab (All, Matches, Bookings, Messages) | A list of the user's ride updates and messages, newest first, the same on every device, with unread ones marked | Always "You're all caught up". Cause found in code: the list is stored only on the phone and filled only when a push notification arrives, so with push not working (B-30) it stays empty, and it never shows anything that happened before install or on another device. Needs an inbox kept on the server |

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
