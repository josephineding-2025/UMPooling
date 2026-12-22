# BUGS

Rules: one row per bug. Fix it on a `fix/<short-name>` branch and move the row to "Closed" in the same pull request.

Test round 1: full-system run on a phone and emulator, 21 Dec 2026, found by Member 1. Bugs are grouped by test scenario. The same problem reported twice is merged into one row.

Test setup note: the emulator clock was 8 hours fast (auto time off, timezone GMT) until 19:39 on 21 Dec, so the app thought it was 8 hours later than it was. It was corrected to network time and Asia/Kuala_Lumpur. Every check that uses the device clock (offer in the future, already departed, ride now or later) must be retested: B-10, B-13 and B-14 are marked "retest". Before each test day, check that every test device shows the correct Malaysia time.

## Open

### S2 Profile, roles and permissions

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-12 | FR1.3 | Edit profile, choose Both, Car, Petrol, plate and model filled, tap Save profile | Profile saved | "Could not save. Check your connection and try again." Not reproduced on 22 Dec: saving Both, Car, Petrol with plate and model worked on the emulator. The real server error is now written to the device log (tag `ProfileRepository`), so capture it with logcat if it happens again |

### S3 Find, schedule and book a ride

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-13 | FR2.1 | Home, Schedule a Ride, fill in the form, tap Confirm schedule | The scheduled request is saved and shown as confirmed (and visible to drivers) | User is sent to the Available Rides tab; the request does not appear to be scheduled. Retest: the "ride now or later" choice uses the device clock, which was 8 hours fast |
| B-14 | FR2.2 | Find a ride (UMSC to Faculty of Dentistry, 22 Dec 09:30, 3 seats free), choose pickup point, Review booking, Confirm | Booking request is sent; the driver then accepts or rejects it | "Couldn't confirm your booking. Check My Trips before trying again. The ride may have filled up." Confirm stays disabled. Cause TBC (the generic message hides the server error). Retest with the corrected emulator clock |
| B-17 | FR2.3 | Open Find a Carpool | All available rides, sorted by nearest pickup point and closest departure time. The app also recommends a few rides closest to the passenger's pickup point and time (and to the driver's side for requests) | Not checked yet against this rule (TBC after B-09) |
| B-18 | FR2.2 | Passenger picks a pickup point and taps Review booking, then Confirm | Booking goes to the driver as a request; the driver must accept it before the seat is confirmed | TBC: confirm the current flow once B-14 is fixed |
| B-31 | FR2.1, FR2.2 | Any app call that filters or updates ride requests by status (driver's Ride requests list, cancelling a scheduled request) | Works with the live status values | The app sends `PENDING` / `ERROR`, but the live `request_status` enum has different labels: the server answers "invalid input value for enum request_status: \"PENDING\"". The Ride requests list now filters on the phone so it works; cancelling a request (`cancelRideRequest`) still sends `ERROR`. Next step: run `select enum_range(null::public.request_status);` in the SQL Editor and align `RequestStatus` in Models.kt. May be part of B-13 |

### S3 Offer, trips and feed (test round 1, 22 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-22 | FR4.1 | Driver starts a trip, then opens Trip details before the passenger has confirmed the trip ended | A button whose action must wait for another step is shown greyed out, with the reason (e.g. "Finish trip" disabled with "Waiting for the passenger to confirm the trip ended"). Applies to every lifecycle button | "Finish trip" can be tapped and only fails afterwards |
| B-23 | FR4.1 | Driver taps Start trip when the departure is more than 2 hours away | A pop-up (dialog) with the exact reason, e.g. "Too early to start. You can start from 2 hours before departure" | Reason not clear enough to the driver. Related to B-11 (messages now mapped, but shown as small inline text, not a pop-up) |
| B-24 | FR3.2 | Sign in as a Driver or Both user who has offers and also bookings, open the Trips tab | An obvious switch at the top (e.g. "As driver" / "As passenger") so the user's offers and the bookings they made as a passenger are listed separately | Offers and bookings are mixed in one list |
| B-25 | FR3.2 | Open the Trips tab and look at the status filters | Filters and badges for every state: Posted (offer with no booking yet), Pending (passenger booked but driver has not accepted, or driver requested but passenger has not accepted), Confirmed (accepted by the other side), Active (trip started), Completed, Expired (date passed and nobody booked), Cancelled | Only All, Pending, Confirmed and Active; past offers with no booking still show as open |
| B-26 | NFR (usability) | Open the Trips tab and leave it open | The list stays still. The user refreshes by pulling down or tapping a refresh button | The whole page keeps refreshing by itself |
| B-27 | FR3.2 | As a driver, open the Trips tab and look at your own trip cards (e.g. "Your trip", fsktm → dentistry, Mon 4:30 PM) | Card shows you as the driver, with driver actions (e.g. passengers, Start trip). No "Message driver" on your own trip | Card reads as a passenger booking ("2 seats available · RM4 per seat") with a "Message driver" button, so the driver is shown as a passenger |

### S4 Voice request and push (test round 1, 22 Dec 2026)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-28 | FR2.4 (voice) | Book a Ride, AI Smart Request, press and hold "Hold To Talk", say a request (e.g. "Ride from KK12 to faculty at 8am tomorrow for 2") | The spoken words appear as text and are parsed into the booking form | Always "Could not recognize speech. Try again or type your request." straight after pressing, on both the emulator and a real phone. Cause TBC: the app uses the phone's built-in speech recogniser (Android `SpeechRecognizer`), so it depends on the device's Google speech service, microphone permission and language |
| B-29 | FR2.4 (AI parse) | AI Smart Request, type a request (e.g. "From KK1 to KL Sentral this Friday evening, 3 seats"), press enter | Pickup, destination, date, time and seats are filled in | Nothing is filled in (no pickup point, no time). Cause found: the `parse-ride-request` Edge Function is not deployed on the live Supabase project (it returns 404 "Requested function was not found"). It also needs a `GEMINI_API_KEY` (or `OPENROUTER_API_KEY`) secret |
| B-30 | FR2.5 (push) | Trigger an event that should notify another user: a passenger books a driver's offer, a chat message, a driver accepts | The other user's device shows a push notification | No push notification arrives for any of the three events, on both the emulator and a real phone. The push worker (`swift-worker`) is deployed; cause TBC (database webhooks, Firebase secrets or the device's FCM token) |

### Display polish (found while reviewing PR #31)

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-19 | FR3.2 | Open My Trips | Cards show campus names ("Faculty of Computer Science and Information Technology") | Cards show raw zone ids ("fsktm → engineering", "science") |
| B-20 | FR3.2 | Open My Trips or a ticket | A short booking reference (e.g. 8 characters) | Full 32-character reference "UMP-4A7C7EE0DC824C569AD23C72E16691B7" squeezes the card header and wraps |
| B-21 | FR3.2, FR4.1 | Open a ticket or Trip Details for an active trip | Readable, translated status ("In progress") | Raw database value "in_progress" (shown twice on the ticket) |

### Error messages that hide the real reason

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-10 | FR2.2 | Open an offer that is yours, already departed or not open | A specific reason: own ride, already departed, not enough seats, no longer open | Button disabled with the generic text "This offer is unavailable for booking". Retest: a 21:30 offer was blocked because the emulator clock was 8 hours fast, so it looked departed |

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
