# BUGS

Rules: one row per bug. Fix it on a `fix/<short-name>` branch and move the row to "Closed" in the same pull request.

Test round 1: full-system run on a phone and emulator, 21 Dec 2026, found by Member 1. Bugs are grouped by test scenario. The same problem reported twice is merged into one row.

Test setup note: the emulator clock was 8 hours fast (auto time off, timezone GMT) until 19:39 on 21 Dec, so the app thought it was 8 hours later than it was. It was corrected to network time and Asia/Kuala_Lumpur. Every check that uses the device clock (offer in the future, already departed, ride now or later) must be retested: B-10, B-13 and B-14 are marked "retest". Before each test day, check that every test device shows the correct Malaysia time.

## Open

### S1 Sign-up, onboarding and app state

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-01 | FR1.1 | Sign up with a new UM email and sign in for the first time | A required step right after the first sign-in asks for the role: Passenger, Driver or Both | No role choice at sign-up |
| B-02 | FR1.1, FR1.3 | In that first-sign-in step choose Driver or Both | A required vehicle step follows (plate, model, car colour, vehicle type, fuel) before the user can continue. Passenger skips it | No vehicle step |
| B-03 | NFR (state) | Open any page (e.g. Profile), switch to another app or press Home, come back | A normal switch back returns to the same page. Only after the system kills the app does it reopen on Home | App jumps to the Home page on a normal switch back |
| B-16 | NFR (navigation) | Go to another tab (Trips, Notifications, Profile), then tap Home | Home opens every time | Reproduced: fresh start, Offer a Ride, post (app opens My Trips), tap Home: the Offer form reopens instead of Home. Cause: tab navigation saved the popped Offer form under Home's saved state and restored it on the Home tab. Fix on `fix/home-tab-navigation` (Home tab pops back to Home, never restores). Not the same cause as B-03 |

### S2 Profile, roles and permissions

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-04 | FR1.3 | Open Profile, tap "Personal Details", then "My Vehicle" | Personal Details: name, faculty, residential area, college, role. My Vehicle: plate, model, colour, type, fuel | Both open the same edit screen |
| B-05 | FR1.3 | Choose Passenger role, open Profile | "My Vehicle" is hidden and no vehicle details can be entered | "My Vehicle" is shown and vehicle type can be entered |
| B-06 | FR1.3 | Change role from Passenger to Driver or Both, in Personal Details or by tapping the role badge on the Profile tab | Role can be changed in both places. When it becomes Driver or Both, a prompt asks for vehicle details, and the change is not complete until plate, model, colour and fuel are saved. Both needs the same details as Driver | Role badge cannot be tapped; no prompt; can proceed without vehicle details |
| B-07 | FR1.3, FR5 | Open Profile summary card (Rides, Rating, kg CO2 saved) and tap each figure | Three separate screens: my rides (date, route, passengers, CO2 per trip), my ratings, CO2 saved summary. The screens are reusable elsewhere (e.g. ride history) | Figures cannot be tapped |
| B-08 | FR4.1 | With no emergency contact saved, tap Find a Carpool or Schedule a Ride | App reminds the user and blocks both until an emergency contact is saved | No reminder and no block |
| B-09 | FR1.3, FR2 | Sign in as Passenger, Driver and Both in turn, look at Home | Passenger: can find and book rides, cannot offer. Driver: sees the passengers' ride requests and can offer rides, cannot book. Both: tapping Find a Carpool first asks "Passenger or Driver?" and continues with that view | Every role sees the same Home with Find, Offer and Schedule |
| B-12 | FR1.3 | Edit profile, choose Both, Car, Petrol, plate and model filled, tap Save profile | Profile saved | "Could not save. Check your connection and try again." The database is fine (`user_role` has passengers, drivers, both, staffAnalyst; `set_my_role` exists), so the cause is still unknown. Next step: capture the real server error |

### S3 Find, schedule and book a ride

| ID | Requirement | Steps to reproduce | Expected | Actual |
|---|---|---|---|---|
| B-13 | FR2.1 | Home, Schedule a Ride, fill in the form, tap Confirm schedule | The scheduled request is saved and shown as confirmed (and visible to drivers) | User is sent to the Available Rides tab; the request does not appear to be scheduled. Retest: the "ride now or later" choice uses the device clock, which was 8 hours fast |
| B-14 | FR2.2 | Find a ride (UMSC to Faculty of Dentistry, 22 Dec 09:30, 3 seats free), choose pickup point, Review booking, Confirm | Booking request is sent; the driver then accepts or rejects it | "Couldn't confirm your booking. Check My Trips before trying again. The ride may have filled up." Confirm stays disabled. Cause TBC (the generic message hides the server error). Retest with the corrected emulator clock |
| B-15 | FR2.2 | Look at a ride card in Available Rides, then open it | Card and detail show the same campus time | Card shows 7:15 PM 21 Dec, detail shows 3:15 AM 22 Dec. Cause: the card read the UTC digits from the database timestamp without converting to Malaysia time; the Morning, Afternoon and Evening filter had the same 8-hour shift. The driver Trip Details screen also printed the raw UTC text (`2026-12-21T12:15:00+00:00` for an 8:15 PM ride) and zone ids (`fsktm`). Fix in progress on `fix/feed-departure-timezone` |
| B-17 | FR2.3 | Open Find a Carpool | All available rides, sorted by nearest pickup point and closest departure time. The app also recommends a few rides closest to the passenger's pickup point and time (and to the driver's side for requests) | Not checked yet against this rule (TBC after B-09) |
| B-18 | FR2.2 | Passenger picks a pickup point and taps Review booking, then Confirm | Booking goes to the driver as a request; the driver must accept it before the seat is confirmed | TBC: confirm the current flow once B-14 is fixed |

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
| B-11 | FR4.1 | Driver taps Start trip when the departure is more than 2 hours away or no passenger is confirmed; or taps Finalize before a passenger confirms the end | A specific message: too early to start, no confirmed passengers, waiting for a passenger to confirm the end | Generic text "Trip update failed. The server may reject this transition or its lifecycle RPC may not be installed" for every failure |

## Closed

| ID | Fixed by | Date | Fix summary (commit or pull request) |
|---|---|---|---|
| | | | |
