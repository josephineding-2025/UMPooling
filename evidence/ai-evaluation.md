# AI evaluation

Owner: Member 4. Design: `docs/ai-design.md`. Test sentences: `docs/parser-test-sentences.md` (30 written so far). **No results are recorded yet: every number below is a placeholder to be replaced by a measured value.** Do not estimate or round up. The AI Usage Log must record any AI help used to build or run the evaluation.

The brief asks for AI performance to be evaluated: accuracy on sample UM data, usefulness, and handling of errors or incorrect output. This file holds that evidence for the report (Section 5.2) and the video.

## 1. What is evaluated

| Feature | Question | Method |
|---|---|---|
| FR5.1 Ride request parser | Does it turn a spoken or typed request into correct origin, destination, date, time and seats? | Run every test sentence through the real parser and compare to the expected fields |
| FR5.1 Fallback | When the parser fails, can the user still finish the form? | Test with bad, empty, off-topic and malicious input |
| FR5.2 Grouping | Are suggested pickup groups and departure windows sensible? | Run on seeded and survey-based requests and check by hand |
| CO2 estimate (not AI) | Is the formula calculated correctly? | Hand-check at least 10 examples against `docs/co2-formula.md` |

## 2. Parser protocol

- Test set: at least 100 sentences, English, Malay and mixed, with ambiguous cases (relative dates, missing seats, informal place names, typos). Written before running, with expected answers fixed in advance. Current count: [30 written, add 70 or more].
- Reference date and time for relative words: [fixed value, for example 19 Nov 2026 07:30 MYT].
- Run: each sentence once with temperature 0. Record the raw output and any error.
- Score each field as correct, wrong or missing: origin, destination, departure date, departure time, seats.
- Latency: time from sending to receiving the parsed result, per sentence. Report median and 95th percentile.
- Cost: tokens per request and an estimated cost for 1,000 requests.
- Guardrail tests: at least 10 inputs with prompt-injection text, very long text, empty text, non-UM places.

## 3. Results (replace placeholders with measured numbers)

| Language | Sentences | All five fields correct | Origin | Destination | Date | Time | Seats |
|---|---|---|---|---|---|---|---|
| English | [ ] | [ ]% | [ ]% | [ ]% | [ ]% | [ ]% | [ ]% |
| Malay | [ ] | [ ]% | | | | | |
| Mixed | [ ] | [ ]% | | | | | |
| All | [ ] | [ ]% | | | | | |

| Metric | Value |
|---|---|
| Median latency | [ ] s |
| 95th percentile latency | [ ] s |
| Parser failures that the user could recover from by manual entry | [ ] of [ ] |
| Guardrail inputs handled safely | [ ] of [ ] |
| Estimated cost per 1,000 requests | [ ] |

### Failure cases

| Input | Expected | Got | Why it failed | What the user sees |
|---|---|---|---|---|
| [ ] | | | | |

## 4. Grouping evaluation

| Dataset | Requests | Groups suggested | Hand-check: sensible | Notes |
|---|---|---|---|---|
| [seeded or survey-based, state which] | [ ] | [ ] | [ ] of [ ] | |

State plainly that seeded data is synthetic (`supabase/seed_impact_data.sql` and `SeedDataGenerator`) and the cold-start limit: there is no real history yet.

## 5. CO2 hand checks

| Distance km | Passengers | Vehicle and fuel | Expected kg (by hand) | App result | Match |
|---|---|---|---|---|---|
| 10 | 2 | car, petrol | 4.0 | [ ] | |
| 10 | 2 | car, diesel | 4.4 | [ ] | |
| [add 8 more cases] | | | | | |

## 6. Limits to state in the report

- Evaluated on the team's own sentences, not a large sample of real UM users.
- The CO2 figure is an estimate that assumes each passenger would otherwise drive alone.
- The parser needs internet and a cloud model. The user always confirms before anything is saved.
