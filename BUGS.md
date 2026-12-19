# BUGS

Add one row per bug. Fix it on a `fix/<short-name>` branch and move the row to "Closed" in the same pull request.

## Open

| ID | Found by | Date | Requirement | Steps to reproduce | Expected | Actual | Owner | Priority (High/Med/Low) |
|---|---|---|---|---|---|---|---|---|
| | | | | | | | | |

## Closed

| ID | Fixed by | Date | Fix summary (commit or pull request) |
|---|---|---|---|
| | | | |

### BUG-M4-TRIP-START — Trip cannot transition from Open to Active

**Requirement:** FR3.2 Trip Lifecycle (blocks FR4.1, FR4.2 and FR4.3 integration testing)

**Environment:** Android emulator, Normal Mode, authenticated Supabase session.

**Steps to reproduce:**
1. Log in to UMPooling.
2. Open Trips and select the available trip.
3. On Trip Details, tap **Start trip**.

**Expected:** An eligible trip transitions from Open to Active, allowing the user to proceed with trip completion and the relevant safety features.

**Actual:** The application displays: "Trip update failed. The server may reject this transition or its lifecycle RPC may not be installed. Refresh and retry." The displayed trip status remains Open.

**Status:** Open — investigation required.

**Priority:** High if reproducible on a correctly configured eligible trip and it prevents the feature demonstration.

**Evidence:** `evidence/screenshots/member6/normal/trip-start-error.png`

**Possible causes to investigate:** Trip lifecycle preconditions, account authorisation, missing/outdated database RPC, or backend function failure. Root cause not yet verified.

**Assigned for investigation:** Backend/trip lifecycle owner, with Member 6 providing reproduction evidence.