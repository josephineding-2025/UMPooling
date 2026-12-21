# NFR1 and NFR2 Test Preparation

Prepared by: Member 6
Date: 19 December 2026
Status: Prepared for execution — not all tests executed
Reference: docs/test-plan.md

## 1. NFR1 — Performance

| Test | Procedure | Acceptance criteria | Evidence | Status |
|---|---|---|---|---|
| Notification latency | Measure request-to-notification delivery time over 20 runs using approved test accounts and functioning push delivery. | Median and p95 under 5 seconds. | nfr1-notification-template.csv and delivery timestamps | NOT RUN |
| Screen loading | Measure Home, Available Rides, Offer Details, Ticket, Profile and Dashboard, 10 runs per screen under Wi-Fi and mobile-data conditions. | Screen content usable within 3 seconds. | nfr1-screen-load-template.csv and timing evidence | NOT RUN |
| Concurrent users | Run 100 authenticated virtual users for 60 seconds on approved staging. | Error rate below 1%; p95 response time below 3 seconds. | Load-tool script, execution log and summary | NOT RUN |

### Execution arrangements

Member 6 prepares the test plan, measurement templates and final results register.

The backend owner assists with notification delivery, test accounts, staging infrastructure and load-tool configuration.

Record actual measurements in evidence/test-results.md. Do not count error screens as successful loads or test the production backend without approval.

## 2. NFR2 — Security and Privacy

| Test | Required verification | Evidence | Status |
|---|---|---|---|
| Unverified access | Unverified accounts cannot access protected functions. | UI or auth test log | NOT RUN |
| Anonymous access | Signed-out users cannot execute protected functions. | Database privilege test | NOT RUN |
| Cross-user restrictions | User A cannot access User B's private records. | RLS regression log | NOT RUN |
| Role/trust protection | Unauthorised changes are rejected. | SQL test output | NOT RUN |
| Staff-only access | Ordinary commuters cannot access restricted staff data. | SQL/UI test evidence | NOT RUN |
| Group privacy | Groups below five members are hidden where required. | Accounting regression log | NOT RUN |
| Secret exposure | No credentials or local configuration committed. | Git audit record | NOT RUN |
| Location privacy | SOS location handling matches the intended privacy policy. | Code and data-flow review | NOT RUN |
| Privacy notice | Notice reflects actual implementation and approved retention. | Document review | NOT RUN |

### Execution arrangements

Use an isolated database for destructive or authorisation tests. Coordinate deployed RLS verification with the backend owner.

Results from any already-executed local SQL suites must be recorded in evidence/test-results.md and labelled as isolated-database results.

## 3. Reporting

PASS: Executed and satisfies the specified criterion.
FAIL: Executed and does not satisfy the criterion.
BLOCKED: Required precondition or environment unavailable.
NOT RUN: Prepared but not executed.

Keep the test templates blank until real measurements are obtained.

## 4. Outstanding Dependencies

- Working authenticated test accounts and trip lifecycle.
- Functional push-notification infrastructure.
- Approved staging environment for 100-user testing.
- Verification of deployed Supabase security rules.
