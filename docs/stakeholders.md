# Stakeholders and personas

Owner: Member 3 (map and personas), Member 1 (UM unit liaison). Status: DRAFT by Member 1. The survey figures come from `evidence/survey-analysis.md` (n = 30, a convenience sample, 57% from FSKTM). Engagement rows marked [confirm] must be filled with what was actually sent or received.

SDG 13, Target 13.3: improve education, awareness-raising and institutional capacity on climate change mitigation.

## 1. Stakeholder map

| Stakeholder | Interest in UMPooling | Influence | How we engage | Status |
|---|---|---|---|---|
| Student commuters (passengers) | Cheaper, more reliable trips to campus; safe rides with verified people | High (they decide adoption) | Survey (n = 30), user tests (8 to 10), testimonials | Survey done. User tests scheduled 14 to 16 Dec |
| Student and staff drivers | Share fuel cost, fill empty seats, not run a commercial service | High | User tests with drivers, cost-cap feedback | [confirm how many driver testers] |
| Academic and administrative staff | Reliable commute, parking pressure, same app with `@um.edu.my` | Medium | Include at least one staff account in user tests | [confirm] |
| UM Sustainability Centre | Awareness and measurable campus climate action (SDG 13.3) | High for the SDG link and credibility | Email with concept summary, emission-factor question, prototype review | Email drafted in `evidence/um-unit/outreach-drafts.md`. [confirm sent date and reply] |
| UM Security and traffic or parking units | Campus safety, vehicle entry, parking, rules on carrying passengers | High (rules and adoption) | Ask through the lecturer about cost-sharing rules and SOS handling | [confirm] |
| Residential college management | Many residents are non-drivers who need rides off campus; leaderboards by college | Medium | Show college totals, ask for feedback | [confirm] |
| Faculty administrators | Faculty totals on the dashboard, student wellbeing | Low to medium | Mention in the report as future partners | Not engaged |
| Course lecturer | Confirms SDG target and the cost-sharing question | High for marks | Email in the validation phase | [confirm answer] |
| Project team | Delivers the app, owns the data it collects | High | Standups twice a week, sprint reviews | Active |

## 2. Who the problem affects (from the survey)

- 77% struggle with long waits or unreliable buses, 60% with unpredictable schedules, 57% with traffic.
- 57% are late at least weekly because of transport problems. Off-campus residents are late more often (72%) than college residents (33%).
- 90% do not own a vehicle, 53% already use sapu or a friend's car, and 50% use e-hailing.
- 70% (21 of 30) spend RM11 or more a week on transport (RM11 to 20: 13 people, RM21 to 30: 4, over RM30: 4).

## 3. Personas (composite, based on the survey, not real people)

**Aina, 21, third-year FSKTM student, passenger.** Lives at Tiara Damansara and has no car. Classes at 8:30 on three days. Waits 20 minutes for a bus and is late about once a week. Pays about RM15 a week for e-hailing on bad days. Wants a ride that is cheap, from someone verified, and arrives on time. Uses the voice request in the morning and the chat to agree a pickup point.

**Hafiz, 24, postgraduate, driver.** Drives a car from Pacific Star most days and travels with three empty seats. Will share fuel cost but does not want to run a taxi service or handle money. Cares about the contribution cap, knowing who is in the car, and the SOS option.

**Dr. Lim, 40, lecturer, staff.** Drives from Section 17, is sensitive about privacy, and wants no personal data beyond what is needed. Uses a staff email, is interested in the CO2 totals, and would offer a ride only to verified UM members.

**Sustainability officer (stakeholder role).** Wants anonymised weekly totals by faculty and college, with groups of fewer than 5 hidden, and a method for CO2 that UM would accept.

## 4. What each stakeholder need became

| Need | Requirement or design decision |
|---|---|
| Only UM people, so riders know who they meet | FR1.1 and FR1.2 (UM email, verification) |
| Cheaper than e-hailing, not a business | FR3.1 contribution cap, no in-app payment |
| Know the driver is trusted | FR4.3 ratings, verification badge, FR4.1 trip record |
| Safety concerns (17% of respondents) | FR4.2 SOS, emergency contact |
| Hard to find a ride partner | FR2.1 to FR2.3 matching, FR5.2 grouping |
| Climate awareness at the moment of choosing | CO2 shown on offers and after each trip (FR2.3, FR3.2, FR5.3) |
| UM needs measurable data without exposing people | FR5.3 aggregates by faculty and college, groups under 5 hidden, NFR2 |

## 5. Evidence to collect (assigned in `docs/test-plan.md`)

- Screenshot of the sent Sustainability Centre email and any reply in `evidence/um-unit/`, with permission to quote.
- User test notes, SUS scores and the CO2 willingness question in `evidence/user-tests/`.
- One change we made because of stakeholder feedback, written in the report section on validation.
