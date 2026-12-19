### FR4.2 — SOS Functional and Security Tests

**Execution date:** 19 December 2026  
**Device:** Pixel 7 Pro Android emulator  
**Application:** UMPooling  
**Environment:** Demo Mode for SOS UI tests; Android emulator settings for permission and availability checks  
**Backend:** Live SOS integration not verified

| Test ID | Expected result | Actual observation | Status | Evidence |
|---|---|---|---|---|
| TC4.2-01 | Holding SOS for three seconds activates the SOS flow | After holding SOS, the app displayed a Design Preview dialog stating that no alert was sent and emergency contacts and live location were not configured. | **PASS — Demo UI only** | `evidence/screenshots/member6/demo/demo-TC4.2-01.png` |
| TC4.2-02 | Releasing SOS before three seconds cancels activation | The Trips screen remained visible without the SOS preview dialog in the captured screenshot. Confirmation of hold duration and cancellation from the recording is pending. | **PARTIAL — Video verification pending** | `evidence/screenshots/member6/demo/demo-TC4.2-02.png` |
| TC4.2-03 | SOS prepares an SMS containing relevant trip information | Not executed because the authenticated active-trip SOS workflow was unavailable. Demo Mode displayed only a design preview. | **BLOCKED — Live integration** | Trip lifecycle failure evidence |
| TC4.2-04 | SOS prepares a WhatsApp message containing relevant trip information | Not executed because the authenticated active-trip SOS workflow was unavailable. | **BLOCKED — Live integration** | Trip lifecycle failure evidence |
| TC4.2-05 | SOS handles denied location permission safely | Android fine and coarse location permissions were revoked successfully. Both were verified as `granted=false`. Actual SOS behaviour under denied permission was not tested. | **PARTIAL — Permission precondition verified** | `evidence/screenshots/member6/settings/TC4.2-05-permission-denied.png`; ADB permission output |
| TC4.2-06 | SOS handles unavailable location safely | Android Location Settings opened and a screenshot was captured. It remains to be confirmed that location services were disabled. Live SOS fallback was not tested. | **PARTIAL — Setup not fully verified** | `evidence/screenshots/member6/settings/TC4.2-06-location-off.png` |
| TC4.2-07 | SOS handles an unavailable WhatsApp application gracefully | ADB package inspection returned no `com.whatsapp` package. WhatsApp handoff behaviour was not tested because live SOS was unavailable. | **PARTIAL — Missing-app precondition verified** | ADB package inspection output |
| TC4.2-08 | SOS handles backend unavailability according to the prescribed fallback behaviour | Not executed because a functioning authenticated active-trip SOS flow was unavailable. | **BLOCKED — Live integration** | Authentication and trip lifecycle failure evidence |
| TC4.2-09 | An unrelated user cannot insert an SOS incident for another user's trip | Searches of existing SQL test files returned no matching SOS/emergency test. Relevant migrations were identified for further inspection; no authorisation test was executed. | **PASS** — isolated database. A nonparticipant authenticated user was denied insertion into public.sos_alerts. Evidence: evidence/test-results/TC4.2-09-sos-rls.txt. Live Supabase access controls remain unverified. | SQL test-file search output |

#### Findings

1. The Demo Mode SOS interaction displayed an explicit warning that no emergency alert was sent. This is appropriate for a simulated interface but does not verify real emergency delivery.
2. The location-permission denial precondition was verified using ADB. Fine and coarse location permissions were both reported as `granted=false`.
3. The emulator did not list the standard WhatsApp package, establishing the missing-app test precondition.
4. Location-service disablement and early-release cancellation require final evidence review.
5. The live SOS workflow remains unavailable due to unresolved authentication, trip retrieval and trip lifecycle issues.
6. No existing SOS-specific SQL test was located in the searched `supabase/tests/*.sql` files. Backend authorisation requires separate verification.

#### Outstanding verification

- Review the TC4.2-02 recording and confirm whether early release prevented activation.
- Confirm that Android location services were switched off for TC4.2-06.
- Execute TC4.2-03 through TC4.2-08 against a valid authenticated active trip in an approved test environment.
- Inspect the SOS database schema and row-level security policies before implementing or executing TC4.2-09.
- Retest any blocked scenarios after the backend integration issues are resolved.

**Overall FR4.2 status: PARTIALLY VERIFIED — Demo UI behaviour and selected test preconditions verified; live integration and backend authorisation outstanding.**

### FR4.3 — Ratings Integration Tests

**Execution date:** 19 December 2026  
**Environment:** Isolated PostgreSQL/PostGIS database (`umpooling_member6_retry`)  
**Test suite:** `supabase/tests/07_trip_rating_test.sql`  
**Result:** PASS — SQL regression suite  
**Evidence:** `evidence/test-results/INT-01-to-05-rating-tests.txt`

| Test ID | Verification | Result |
|---|---|---|
| INT-01 | Eligible completed-trip participant submits a rating | PASS — isolated database |
| INT-02 | Saved rating contains the correct reviewer, reviewee and trip | PASS — isolated database |
| INT-03 | Duplicate rating submission is rejected | PASS — isolated database |
| INT-04 | Unauthorised or nonparticipant rating is rejected | PASS — isolated database |
| INT-05 | Recipient trust rating is recalculated correctly | PASS — isolated database |

**Additional coverage:** The SQL regression suite also checks other prohibited or invalid rating scenarios.

**Limitation:** These results establish the behaviour verified by the local SQL suite. They do not establish successful Android-to-Supabase integration in the deployed environment. Live Ratings testing remains blocked by the unresolved authenticated trip lifecycle and connectivity issues.

**Overall FR4.3 status:** Isolated database verification passed; live integration outstanding.

### FR4.3 — Ratings Integration Verification

**Date:** 19 December 2026  
**Environment:** Isolated PostgreSQL/PostGIS 16 database (`umpooling_member6_retry`)  
**Test suite:** `supabase/tests/07_trip_rating_test.sql`  
**Execution result:** PASS — exit code 0  
**Evidence:** `evidence/test-results/INT-01-to-05-rating-tests.txt`

**INT-01 to INT-05:** The automated suite successfully completed its rating submission, persistence, duplicate-prevention, authorisation and trust-rating assertions.

**Limitation:** These results demonstrate isolated database behaviour. Live Android-to-Supabase integration remains blocked by trip lifecycle and authentication issues.

**Overall FR4.3 status:** Isolated backend tests passed; live integration outstanding.