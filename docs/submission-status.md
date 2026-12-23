# Submission status: requirements, SDG 13.3 and open items

Checked by Member 1 on 23 Dec 2026 against the brief (WIA2007 Group Project 2026/2027 S1), the rubric, `docs/UMPooling.md`, the code on `main` and the files in `evidence/`.
Deadlines: video 12pm Sun 3 Jan 2027, report 12pm Sun 10 Jan 2027.

Legend: **Done** = built and checked end to end on the emulators. **Partial** = some of the wording is not built, or is built but never formally tested. **Not done** = not built.

## 1. Functional requirements

| FR | Status | What exists | What is missing |
|---|---|---|---|
| FR1.1 UM email only | Done | Client check (`UmEmail`) and a server check in the sign-up trigger (migration 2) | Formal test record in `evidence/test-results.md` (still NOT RUN) |
| FR1.2 Verification | Done | Code sent by email, app locked until verified, password reset | Formal test record |
| FR1.3 Profile, badge, tier | Done | Faculty, area, college, role, vehicle (type, plate, model, colour, fuel, seats), verified badge, Green Commuter Tier from server totals | Formal test record |
| FR2.1 Saved routes and zones, notify on a matching ride | **Partial, stated as a limitation** | Saved routes and saved places (database only), "Find ride" and "Offer ride" from a route | **Passengers are not notified when a matching offer is posted.** Only drivers are notified about requests (FR2.2). Needs a trigger on new `trip_offers` that matches `saved_routes` and adds a notification |
| FR2.2 Notify drivers with overlapping routes | Done | `find_overlapping_drivers_for_request` (500 m pickup, 300 m destination, 15 min), push with time, destination, seats and estimated CO2, inbox row | Timing evidence for NFR1 |
| FR2.3 Filterable feed with CO2 | Done | Filters, sort (including "Most CO2 saved"), CO2 on each card | Formal test record |
| FR3.1 Capped contribution | Done | Cap read from the backend, enforced by a database trigger, no in-app payment | Formal test record |
| FR3.2 Reservation, ticket, trip end CO2 | Done | `book_seat_transaction` locks the offer row, one booking per passenger, ticket by booking ID, start code, pickup, both sides confirm the end, CO2 summary | Concurrency test output not saved (`supabase/tests/concurrency.py`) |
| FR3.3 Chat | Done | Realtime chat, participants only, header with name, route and time | Formal test record (seen under 3 s on two emulators) |
| FR4.1 Trip record | Done | Trip, vehicle plate, zones, participants, times; participants only | Live test output not saved (`06_trip_record_access_test.sql`) |
| FR4.2 SOS | Done | 3 s hold during an active trip, prepared message with trip and location, dialer, SMS or WhatsApp, never sends by itself | Live hand-off test (do not send a real message) |
| FR4.3 Ratings | Done | One rating per person per trip, trust rating, real names on the rating screen | Live device test record (SQL suite passed) |
| FR5.1 Voice and AI parser | Done | Speech to text, Gemini through the `parse-ride-request` Edge Function (lite model first, 12 s limit), offline parser fallback, user confirms | **The 105-sentence benchmark has never been run against the live function.** `evidence/ai-evaluation.md` section 3 is still PENDING |
| FR5.2 Pickup grouping and departure windows | **Partial, stated as a limitation** | `CommuterGroupingService` (DBSCAN, 500 m, 15 min, seats) with unit tests and hand-checked results (9 of 9 groups sensible) | **Not shown to real users.** The recommendation screen (`RequestFutureRideScreen`) is only used in demo mode with sample groups; the live app never calls the service |
| FR5.3 Dashboard | Done | (a) personal CO2, week and month chart, tip, tier; (b) faculty and college leaderboards, groups of 5 or more; (c) staff analyst Campus impact report (weekly totals, 8-week trend, full tables, share), migration 26; weekly CO2 summary notification every Monday 09:00, migration 27 | Privacy threshold test record |

Summary: 13 of 15 done, 2 partial (FR2.1, FR5.2), which the report and video describe as limitations (decided 23 Dec). None of the 15 has a filled row in `evidence/test-results.md` yet.

## 2. Non-functional requirements

| NFR | Status | Evidence so far | Missing |
|---|---|---|---|
| NFR1 Performance (push within 5 s, screens within 3 s, 100 concurrent users) | **Not measured** | Observed during bug testing: chat and inbox updates under 3 s, pushes arrive both ways. No numbers recorded | 20 timed notifications, 10 timed loads per main screen, one 100-user run (`supabase/tests/concurrency.py` or a k6 script). Templates are in `evidence/test-results/nfr1-*.csv` |
| NFR2 Security and privacy | **Built, partly tested** | RLS on every table, security-definer RPCs, UM domain checked on the server, role not client-writable, staff view only for `staffAnalyst`, groups under 5 hidden, location read only for SOS. Isolated SQL suites for ratings and cancel-offer passed | The 7 live checks in `evidence/test-results.md` (unverified account, signed-out calls, cross-user reads, self role change, commuter opening staff view, groups under 5, secrets scan) are all NOT RUN |

## 3. Does the app meet SDG 13.3?

Target 13.3: "Improve education, awareness-raising and human and institutional capacity on climate change mitigation, adaptation, impact reduction and early warning."

| Part of 13.3 | How UMPooling addresses it | Verdict |
|---|---|---|
| Awareness-raising | CO2 shown at the moment of choosing (offer cards, "Most CO2 saved" sort, driver push), after every trip (CO2 summary), and on the personal dashboard | Met in the product |
| Education | Low-carbon tip on the dashboard, Green Commuter Tier with the next goal, and a weekly CO2 summary with a tip every Monday (migration 27) | Met |
| Human capacity (mitigation in practice) | Matching and cost-sharing turn awareness into fewer separate trips | Met in the product |
| Institutional capacity | Staff analyst Campus impact report: anonymised weekly totals by faculty and college, 8-week trend, shareable text for UM planning | Met in the product, **not yet validated**: no UM unit has seen it (Sustainability Centre email still a draft in `evidence/um-unit/outreach-drafts.md`) |

Overall: the features cover every part of 13.3 that the proposal claims. The weak point is evidence, not features. The rubric rewards proof, so two things should be done before the video:
1. Ask the CO2 question in user tests ("Did seeing the CO2 saved change your willingness to carpool?") so the awareness claim has a measured result. The survey shows the gap (93% aware, only 23% often consider it), but self-reported intention is not behaviour.
2. Show the staff report to the UM Sustainability Centre (or any UM unit) and quote their answer, or state honestly in the report that no reply was received.

## 4. Other rubric gaps

| Rubric item | Gap | Who |
|---|---|---|
| Stakeholder validation (video 10, report 10) | No user tests run (`evidence/user-tests/` has only the template). Target was 8 to 10 sessions with SUS, time to book and the CO2 question. UM unit emails never sent | Member 1 and Member 3 |
| Verification of NFRs (video 10, report 5 + testing 10) | No NFR numbers at all | Member 6, with Member 2 |
| Testing and validation (report 10) | Every FR row in `evidence/test-results.md` says NOT RUN, although most features were tested end to end while closing BUGS.md (B-01 to B-47). Copy those results into the table with dates | Member 6 |
| AI evaluation (report 5.2, video) | Parser accuracy and latency PENDING. Grouping and CO2 hand checks are done | Member 4 |
| References (report 5) | Some entries in `docs/references.md` and `docs/emission-factor.md` look unverified and may not exist as cited (for example the MITI "Section 4: Scope 3 commuting" section and the MGTC "national GHG inventory reporting guidelines"). Google Maps is cited but the map uses OpenStreetMap and Leaflet. BART is cited but not used. Every reference must be opened and checked before submission | Member 5 and Member 4 |
| Team contributions (report 10) | Git evidence exists (185 commits) but Member 6's commits use a different author name on some machines, and roles need to be confirmed | Member 1 |
| AI Usage Log | Required as an appendix in the template of Appendix 2(b) | All |

## 5. Decisions (23 Dec 2026)

1. Member mapping confirmed (Member 6's full name goes only in the submitted document, not in this public repository).
2. No history cleaning needed: `docs/report-draft.md` is excluded locally (`.git/info/exclude`) and was never pushed, so it stays private. Share the report draft through the team Google Doc.
3. FR2.1 passenger alerts and live FR5.2 grouping are described as limitations, not built.
4. Weekly CO2 summary built (migration 27, run once in the SQL editor; it schedules itself with pg_cron).
5. The parser benchmark is not run. The report and video describe the benchmark and the fallback but give no accuracy figure: remove the [PENDING: accuracy] lines.
6. Recording on three emulators over Google Meet (setup in `docs/video-script.md` section 3).

Still open: user tests, UM unit contact, NFR1 and NFR2 measurements, filling `evidence/test-results.md`, and checking every reference.
