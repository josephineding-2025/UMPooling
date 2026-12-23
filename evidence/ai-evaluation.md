# AI evaluation

Owner: Member 4 (jasJY). Design: `docs/ai-design.md`. Locked benchmark: `docs/parser-test-sentences.md` and `evidence/ai-eval/parser-benchmark.json` (105 parser sentences + 15 guardrail inputs = 120 total). Verification runner: `evidence/ai-eval/run_parser_eval.py` and `app/src/test/java/com/fopgang/umpooling/ai/AiEvaluationVerificationTest.kt`.

> **Status (2026-12-12):**
> - **Section 4 (FR5.2 Grouping)** and **Section 5 (CO₂ hand checks)** contain real measured values verified by `./gradlew testDebugUnitTest` (163/163 tests passed, 0 failures).
> - **Section 3 (FR5.1 Live Parser LLM Results)** is **PENDING LIVE RUN** — `local.properties` currently has empty `SUPABASE_URL` and `SUPABASE_ANON_KEY`, so the deployed `parse-ride-request` Edge Function could not yet be queried. Once `local.properties` is populated and the updated `supabase/functions/parse-ride-request/index.ts` (`temperature = 0`, `_meta` token reporting, whole-token location normalization) is deployed with `GEMINI_API_KEY` or `OPENROUTER_API_KEY`, running `python evidence/ai-eval/run_parser_eval.py` will fill Section 3 with real measured values. No placeholder or estimated numbers are included.

The brief asks for AI performance to be evaluated: accuracy on sample UM data, usefulness, and handling of errors or incorrect output. This file holds that evidence for the report (Section 5.2) and the video.

## 1. What is evaluated

| Feature | Question | Method |
|---|---|---|
| FR5.1 Ride request parser | Does it turn a spoken or typed request into correct origin, destination, date, time and seats? | Run all 105 locked benchmark sentences through the deployed `parse-ride-request` Edge Function and compare exact fields to ground truth |
| FR5.1 Fallback | When the parser fails, can the user still finish the form? | Test with bad, empty, off-topic, oversized (>500 chars), non-UM, and prompt-injection inputs across Edge Function + `RideParserRepository` manual fallback |
| Grouping prototype (formerly FR5.2) | Are suggested pickup groups and departure windows sensible? | Run `CommuterGroupingService.groupCommuters()` on survey-derived (`evidence/survey-raw.csv` + `locations.json`) and synthetic edge-case requests and hand-check every suggested group |
| CO2 estimate (not AI) | Is the formula calculated correctly? | Hand-check 12 cases against `docs/co2-formula.md` and verify exact parity with `Co2CalculationService.estimateCo2()` and `isTripEligibleForCo2()` |

## 2. Parser protocol

- **Test set:** 105 parser sentences (35 English, 35 Bahasa Melayu, 35 Mixed/Manglish) covering complete requests (45), missing origin/destination (15), missing/ambiguous time or relative dates (15), and complex/informal/typo/multi-location edge cases (30), plus 15 dedicated guardrail/adversarial inputs (**120 total**). Expected answers were written and locked in `docs/parser-test-sentences.md` and `evidence/ai-eval/parser-benchmark.json` before running.
- **Reference date and time for relative words:** `2026-11-19T07:30:00+08:00` (Thursday morning MYT).
- **Run:** Each input executed once via `evidence/ai-eval/run_parser_eval.py` against `${SUPABASE_URL}/functions/v1/parse-ride-request` with `temperature = 0`. Raw outputs, HTTP status, provider/model metadata, token usage, and per-request latency are saved to `evidence/ai-eval/raw-results.json`.
- **Scoring:** Each field (`origin`, `destination`, `departure_date`, `departure_time`, `seats`) scored as `correct`, `wrong`, or `missing`; `All five fields correct` requires exact match across all five fields.
- **Latency:** Wall-clock round-trip time from sending HTTP POST to receiving JSON response, reporting median (p50) and 95th percentile (p95).
- **Cost:** Mean prompt + completion tokens per request from `_meta`, converted to estimated USD per 1,000 requests using the active model's published pricing.
- **Guardrail tests:** 15 inputs (5 prompt injections in EN/BM/SQL/JSON, 2 empty/whitespace strings, 2 inputs >500 chars, 3 off-topic queries, 3 non-UM intercity/mall places).

## 3. Results (PENDING LIVE EDGE FUNCTION RUN — do not estimate)

| Language | Sentences | All five fields correct | Origin | Destination | Date | Time | Seats |
|---|---:|---:|---:|---:|---:|---:|---:|
| English | 35 | PENDING RUN | PENDING RUN | PENDING RUN | PENDING RUN | PENDING RUN | PENDING RUN |
| Malay | 35 | PENDING RUN | PENDING RUN | PENDING RUN | PENDING RUN | PENDING RUN | PENDING RUN |
| Mixed | 35 | PENDING RUN | PENDING RUN | PENDING RUN | PENDING RUN | PENDING RUN | PENDING RUN |
| All | 105 | PENDING RUN | PENDING RUN | PENDING RUN | PENDING RUN | PENDING RUN | PENDING RUN |

| Metric | Value |
|---|---|
| Median latency | PENDING RUN |
| 95th percentile latency | PENDING RUN |
| Parser failures that the user could recover from by manual entry (client fallback unit test) | 6 of 6 (verified in `RideParserRepositoryTest`; live failure count PENDING RUN) |
| Guardrail inputs handled safely | PENDING RUN (of 15) |
| Estimated cost per 1,000 requests | PENDING RUN |

### Failure cases

| Input | Expected | Got | Why it failed | What the user sees |
|---|---|---|---|---|
| PENDING LIVE RUN | | | | |

## 4. Grouping evaluation

Executed via `AiEvaluationVerificationTest` (`./gradlew testDebugUnitTest`, 2026-12-12) using `CommuterGroupingService` (DBSCAN $\varepsilon = 0.50\text{ km}$, $\text{min\_samples} = 2$, destination proximity $\le 0.30\text{ km}$, departure window $\le 15\text{ min}$, capacity $\le 4$ seats):

| Dataset | Requests | Groups suggested | Hand-check: sensible | Notes |
|---|---:|---:|---:|---|
| Survey-derived morning commute batch (mapped from `evidence/survey-raw.csv` n=30 enclaves, faculties & travel windows + verified coordinates in `app/src/main/assets/locations.json`) | 18 | 5 | 5 of 5 | Formed sensible groups: (1) Pacific Star → FSKTM `07:40–08:00` (3 riders, 1.8 kg CO₂, 89%), (2) Tiara Damansara → FSKTM `08:05–08:25` (3 riders, 1.1 kg CO₂, 89%), (3) KK12 → FSKTM `08:00–08:20` (3 riders, 0.9 kg CO₂, 89%), (4) Pacific Star → FSKTM `10:15–10:35` (2 riders, 1.2 kg CO₂, 86%), (5) KK12 → Faculty of Science `08:00–08:20` (2 riders, 0.5 kg CO₂, 86%). Correctly left 5 incompatible/isolated requests ungrouped (Pacific Star → Science, Tiara → Science, KK12 → Arts vs Law ~313 m > 300 m, University Tower singleton). |
| Synthetic stress / edge-case batch (seeded coordinates from `locations.json` testing capacity split, 500 m radius, 15 min boundary, and noise) | 12 | 4 | 4 of 4 | Formed sensible groups: (1) Vista Angkasa → FSKTM `07:55–08:15` (4 riders, 4 seats, 2.2 kg CO₂, 92%), (2) Vista Angkasa → FSKTM `08:00–08:20` (2 riders, 2 seats, 1.1 kg CO₂, 90% — clean 6-rider capacity split into 4+2), (3) Ryan & Miho + Jaya One (~250 m apart) → FSKTM `08:25–08:45` (2 riders, 1.1 kg CO₂, 89%), (4) Pantai Hillpark Phase 1 & 5 (~390 m apart, exact 15-min spread) → Faculty of Engineering `09:05–09:25` (2 riders, 3 seats, 1.5 kg CO₂, 87%). Correctly excluded a 20-min-later rider and an isolated Astana Damansara request (>750 m). |

**Synthetic data & cold-start disclosure:** All demo/evaluation cohorts in `supabase/seed_impact_data.sql` and `SeedDataGenerator` are **synthetic** and are never executed on the live database or displayed outside explicit Demo Mode (`AuthAccess.Demo`). Grouping currently operates under a **cold-start limit**: there is no historical production stream of live UM ride requests yet, so evaluation relies on survey-derived and synthetic request batches rather than multi-week real-world demand logs.

## 5. CO2 hand checks

Formula (`docs/co2-formula.md`): $\text{CO}_2\text{e}_{\text{trip}} = N \times D \times E$, personal share $= \frac{N \times D \times E}{N + 1}$. Verified against `Co2CalculationService.estimateCo2()` and `isTripEligibleForCo2()` in `AiEvaluationVerificationTest` (2026-12-12, 12 of 12 exact match):

| Distance km | Passengers | Vehicle and fuel | Factor $E$ (kg/km) | Expected total kg (by hand) | App result (total / personal) | Eligibility (`isTripEligibleForCo2`) | Match |
|---:|---:|---|---:|---:|---|---|---|
| 10.0 | 2 | car, petrol | 0.20 | 4.000 | 4.000 kg / 1.333 kg | Eligible (`true`) | Yes |
| 10.0 | 2 | car, diesel | 0.22 | 4.400 | 4.400 kg / 1.467 kg | Eligible (`true`) | Yes |
| 10.0 | 2 | car, hybrid | 0.13 | 2.600 | 2.600 kg / 0.867 kg | Eligible (`true`) | Yes |
| 10.0 | 2 | car, EV | 0.07 | 1.400 | 1.400 kg / 0.467 kg | Eligible (`true`) | Yes |
| 10.0 | 1 | motorcycle, petrol | 0.08 | 0.800 | 0.800 kg / 0.400 kg | Eligible (`true`) | Yes |
| 5.0 | 1 | car, petrol | 0.20 | 1.000 | 1.000 kg / 0.500 kg | Eligible (`true`) | Yes |
| 15.0 | 3 | car, petrol | 0.20 | 9.000 | 9.000 kg / 2.250 kg | Eligible (`true`) | Yes |
| 4.5 | 2 | car, petrol | 0.20 | 1.800 | 1.800 kg / 0.600 kg | Eligible (`true`) | Yes |
| 8.2 | 1 | car, diesel | 0.22 | 1.804 | 1.804 kg / 0.902 kg | Eligible (`true`) | Yes |
| 12.0 | 3 | car, hybrid | 0.13 | 4.680 | 4.680 kg / 1.170 kg | Eligible (`true`) | Yes |
| 0.8 | 2 | car, petrol | 0.20 | 0.320 (ineligible: $< 1.0\text{ km}$ floor $\to 0.0\text{ kg}$ credited) | 0.320 kg / 0.107 kg | Ineligible (`false`) | Yes |
| 10.0 | 0 | car, petrol | 0.20 | 0.000 (solo drive) | 0.000 kg / 0.000 kg | Ineligible (`false`) | Yes |

## 6. Limits to state in the report

- Evaluated on the team's own 120-input benchmark (and survey-derived/synthetic grouping batches), not a large production log of real UM users.
- The CO2 figure is an estimate that assumes each confirmed passenger would otherwise drive alone using the baseline emission factor, and is calculated deterministically by formula (not AI).
- The parser requires internet connectivity and a server-side cloud LLM API key (`GEMINI_API_KEY` or `OPENROUTER_API_KEY`); if offline or low-confidence, the client falls back to editable manual review and the user always confirms before anything is submitted.
- Grouping faces cold-start sparsity until enough concurrent live requests exist in the same residential enclave and 15-minute departure window.
