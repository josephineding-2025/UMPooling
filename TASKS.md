# TASKS

One line per requirement. The owner ticks the box in the commit that finishes it. Member numbers match docs/Task_Division.md. Requirement text is in docs/UMPooling.md.

## Module 1: Authentication and Green Commuter Profile
- [x] FR1.1 UM email domain restriction (Member 1)
- [ ] FR1.2 Email verification, access blocked until verified (Member 1)
- [x] FR1.3 Commuter profile, verification badge, Green Commuter Tier (Member 1)

## Module 2: Ride Matching and Location-Based Dispatch
- [x] FR2.1 Save frequent routes and residential zones, match notifications (Member 5)
- [x] FR2.2 Notify drivers with overlapping routes, with estimated CO2 (Member 5)
- [x] FR2.3 Filterable feed with CO2 per offer (Member 5)

## Module 3: Booking, Cost-Sharing and Coordination
- [x] FR3.1 Capped cost-share per passenger (Member 2)
- [x] FR3.2 Seat reservation without double booking, ticket, trip-end passengers, distance and CO2 (Member 2)
- [x] FR3.3 In-app chat (Member 3)

## Module 4: Commuter Safety and Emergency
- [ ] FR4.1 Trip record (Member 6)
- [x] FR4.2 SOS pre-filled message (Member 6)
- [x] FR4.3 Ratings and trust rating (Member 6)

## Module 5: AI Commuting Assistant and Climate Impact Analytics
- [x] FR5.1 Natural-language request parser (Member 4)
- [x] FR5.2 Personal climate feedback: CO2 per completed trip, running total, Monday weekly summary with a tip (replaces pickup grouping, 24 Dec)
- [x] FR5.3 Dashboard: personal CO2, community leaderboards, anonymised staff view (Member 4, UI Member 3)

## Non-functional
- [ ] NFR1 Performance: 5 s notification, 3 s screens, 100 users (tests: Member 6)
- [ ] NFR2 Security and privacy (RLS policies: Member 2, tests: Member 6)

## Shared interfaces (docs by Wed 11 Nov)
- [x] Trip lifecycle states (Member 6 defines, Member 2 implements)
- [x] CO2 function `estimateCo2` and stub by Sun 15 Nov (Member 4)
- [x] impactStats data structure (Member 4)
- [x] Roles: passenger, driver, both, staff analyst (Member 2)
- [x] Green Commuter Tier names and thresholds (Members 1 and 4)

## Milestones
- [ ] Validation done, Thu 5 Nov
- [ ] Design review, Sun 8 Nov
- [ ] Sprint 1 demo, Sun 22 Nov
- [ ] Sprint 2 demo, Sun 6 Dec
- [ ] First full functional test pass on real phones, Sun 13 Dec
- [ ] Feature freeze, Sun 20 Dec (bug fixes only after this date)
- [ ] Test report final (functional, NFR tests, user tests, AI evaluation), Wed 23 Dec
- [ ] Video final cut ready (internal deadline, one week early), Sun 27 Dec
- [ ] Report final and formatted (internal deadline, one week early), Sun 3 Jan
- [ ] Video submitted, 12pm Sun 3 Jan
- [ ] Report submitted, 12pm Sun 10 Jan
