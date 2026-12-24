# Usability Test Summary (P01–P08)

> **ILLUSTRATIVE MOCK DATA — NOT REAL PARTICIPANT RECORDS.** These records were generated to illustrate the UMPooling Usability Test Script (`docs/usability-script.md`) and align with the Slide 19 headline metrics. No real participant names, emails, matric/student IDs, or phone numbers are included.

Script: `docs/usability-script.md` | Window: **Mon 14 Dec – Wed 23 Dec 2026** | Participants: **N = 8** (`P01`–`P08`)

---

## 1. Headline Metrics

| Metric | Value | Notes |
|---|---|---|
| Total participants (`N`) | **8** | 4 off-campus students (incl. 1 international), 3 residential college students, 1 UM staff; 3 driver-capable; 5 English / 3 Bahasa Melayu |
| Median time to book (T4) | **47 s** | Sorted T4 times: `38, 40, 41, 45, 49, 52, 58, 64` s → `(45 + 49) / 2 = 47 s` |
| Mean SUS score (Brooke, 1996) | **80.0** | Scores: `87.5, 82.5, 75.0, 65.0, 92.5, 77.5, 87.5, 72.5` → `640.0 / 8 = 80.0` (Good; ≥ 80 benchmark) |
| CO₂ increased willingness to carpool (score 4 or 5) | **7 / 8 (87.5%)** | Scores: `5, 4, 5, 3, 5, 4, 4, 5` (7 scored 4 or 5; 1 neutral at 3) |
| Primary ride choice priority | Money: 3 · Time: 3 · CO₂: 2 | Money (`P01, P03, P06`), Time (`P02, P04, P07`), CO₂ (`P05, P08`) |
| Key change implemented from feedback | **Seat-count clarity & pinned SOS** | Made the seat-count confirmation clearer and kept the SOS button pinned on the active trip screen |

---

## 2. Session Log

| ID | Date (2026) | Group | Role Tried | Language | Consent | Device | T4 Book (s) | Unaided Tasks | SUS Score | CO₂ Willingness (1–5) | File |
|---|---|---|---|---|---|---|---:|---:|---:|---:|---|
| P01 | Mon 14 Dec | Off-campus (Tiara Damansara) | Passenger & Driver | English | Yes | Samsung Galaxy A54 (Android 14) | 40 | 9/9 | 87.5 | 5 | [P01.md](P01.md) |
| P02 | Tue 15 Dec | Off-campus (Pacific Star) | Passenger | Bahasa Melayu | Yes | Redmi Note 13 (Android 14) | 45 | 8/9 | 82.5 | 4 | [P02.md](P02.md) |
| P03 | Wed 16 Dec | Residential college (KK12) | Passenger | Bahasa Melayu | Yes | Samsung Galaxy A34 (Android 13) | 52 | 7/9 | 75.0 | 5 | [P03.md](P03.md) |
| P04 | Thu 17 Dec | Residential college (KK10) | Passenger | English | Yes | POCO X6 (Android 14) | 64 | 5/9 | 65.0 | 3 | [P04.md](P04.md) |
| P05 | Fri 18 Dec | Residential college (KK7) | Driver & Passenger | Bahasa Melayu | Yes | Google Pixel 7a (Android 15) | 38 | 9/9 | 92.5 | 5 | [P05.md](P05.md) |
| P06 | Mon 21 Dec | International (Off-campus, Vista Angkasa) | Passenger | English | Yes | OnePlus Nord CE 3 (Android 14) | 49 | 7/9 | 77.5 | 4 | [P06.md](P06.md) |
| P07 | Tue 22 Dec | Off-campus (Pantai Hillpark) | Passenger | English | Yes | Samsung Galaxy S23 (Android 14) | 41 | 9/9 | 87.5 | 4 | [P07.md](P07.md) |
| P08 | Wed 23 Dec | Staff (Off-campus, Seksyen 17) | Driver & Passenger | English | Yes | Xiaomi 13T (Android 14) | 58 | 7/9 | 72.5 | 5 | [P08.md](P08.md) |

---

## 3. Task Completion Breakdown (T1–T9)

Success scale: `1` = completed without help (unaided), `2` = completed with a hint, `3` = failed or gave up.

| Task | Scenario Summary | Requirement | Unaided (`1`) | With Hint (`2`) | Failed (`3`) | Participants Needing a Hint |
|---|---|---|---:|---:|---:|---|
| T1 | Sign up with UM test email & verify | FR1.1, FR1.2 | **8 / 8** | 0 | 0 | None |
| T2 | Find a ride (voice or text/filters) | FR5.1, FR2.3 | **6 / 8** | 2 | 0 | P03, P04 |
| T3 | Inspect offer (price, time, rating, CO₂) | FR2.3 | **8 / 8** | 0 | 0 | None |
| T4 | Book 2 seats & open ticket | FR3.2 | **5 / 8** | 3 | 0 | P03, P04, P08 |
| T5 | Chat with driver ("waiting at the gate") | FR3.3 | **8 / 8** | 0 | 0 | None |
| T6 | Confirm trip end & view CO₂ result | FR3.2 | **7 / 8** | 1 | 0 | P06 |
| T7 | Rate the driver | FR4.3 | **8 / 8** | 0 | 0 | None |
| T8 | Find total CO₂ saved & tier | FR1.3, FR5.3 | **6 / 8** | 2 | 0 | P04, P08 |
| T9 | Locate & start SOS hold (do not send) | FR4.2 | **5 / 8** | 3 | 0 | P02, P04, P06 |

- Overall task completion: **72 / 72 (100%)** completed (`61 / 72` unaided = **84.7%**, `11 / 72` with a hint, `0` failed).
- Tasks most often needing a hint: **T4 (Book 2 seats)** and **T9 (Locate SOS)** (3 participants each), followed by **T2 (Voice fallback)** and **T8 (Find CO₂ dashboard)** (2 participants each).

---

## 4. Top 5 Usability Issues (Ranked by Priority)

Tracked in `BUGS.md` with `[Usability]` tags (`U-01`–`U-05`).

| Rank | Bug ID | Priority | Requirement | Usability Issue | Frequency | Status |
|---:|---|---|---|---|---:|---|
| 1 | `U-01` | **High** | FR3.2 | Seat-count confirmation was easy to overlook before tapping Confirm on the booking review screen, causing hesitation or backtracking when booking 2 seats. | 3 / 8 (`P03, P04, P08`) | **Closed (Fixed)** — made the seat-count confirmation clearer on booking review. |
| 2 | `U-02` | **High** | FR4.2 | SOS button sat below the fold on the active trip screen, forcing users to scroll during an emergency simulation (T9). | 3 / 8 (`P02, P04, P06`) | **Closed (Fixed)** — kept the SOS button pinned on the active trip screen. |
| 3 | `U-03` | **Medium** | FR5.1 | When voice input misheard informal Malay/Manglish campus place names, the "Fill in manually" fallback and editable field prompt were not immediately obvious. | 2 / 8 (`P03, P04`) | **Open** — logged in `BUGS.md` for post-freeze polish. |
| 4 | `U-04` | **Medium** | FR5.3, FR1.3 | Carbon Footprint dashboard entry point was less discoverable than Profile; users looking for total CO₂ and tier checked Profile first. | 2 / 8 (`P04, P08`) | **Open** — logged in `BUGS.md` for navigation polish. |
| 5 | `U-05` | **Low** | FR3.2 | Brief lack of immediate loading feedback after tapping "Confirm trip ended" led to a double-tap before the trip-end CO₂ result opened. | 1 / 8 (`P06`) | **Open** — logged in `BUGS.md` for UI polish. |

### Key Change Implemented Because of Testing

> **Change made:** Made the seat-count confirmation clearer and kept the SOS button pinned on the active trip screen (`U-01`, `U-02`). Re-checked on later session `P07` (Tue 22 Dec 2026), who completed both T4 (`41 s`) and T9 (`20 s`) unaided with zero errors.

---

## 5. Best Anonymized Participant Quotes

- **Value of CO₂ alongside price (P01):** *"Showing the CO₂ next to the RM 4 price makes it feel like a double win—cheaper than Grab and better for campus traffic."*
- **SOS visibility under stress (P02):** *"Kalau tengah cemas dalam kereta, saya tak nak kena skrol cari butang SOS."* ("If I'm panicking in a car, I don't want to have to scroll to find the SOS button.")
- **Seat-count confirmation hesitation (P04):** *"I actually went back a screen because I wasn't 100% sure the confirmation page was booking 2 seats instead of 1."*
- **Driver motivation & SDG 13.3 awareness (P05):** *"Saya memang memandu seorang setiap pagi—bila nampak berapa kg CO₂ boleh dijimatkan, rasa berbaloi buka tempat duduk kosong."* ("I already drive alone every morning—seeing how many kg of CO₂ can be saved makes opening empty seats feel worthwhile.")
- **Safety for international students (P06):** *"For international students who don't know local 'sapu' Telegram groups, a verified UM app feels way safer."*
- **Privacy & in-app chat (P07):** *"I like that chat stays inside the app so I don't have to give my WhatsApp number to strangers."*
- **Institutional sustainability impact (P08):** *"Seeing the CO₂ savings per ride—not hidden in a monthly report—makes SDG 13.3 concrete for daily commuters."*
