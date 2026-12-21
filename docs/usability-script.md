# Usability test script

Owner: Member 3 (with Member 1). Status: DRAFT by Member 1. Target: 8 to 10 UM users, sessions between Mon 14 and Wed 23 Dec. Record each session in `evidence/user-tests/`.

## 1. Aims

1. Can a UM student complete the main journey without help: sign up, find a ride, book, chat, finish a trip, rate?
2. How long does booking take, and where do people hesitate?
3. Does seeing the CO2 saved change willingness to carpool? (This supports the SDG 13.3 claim.)
4. How usable is the app overall (SUS)?

## 2. Participants

- 8 to 10 UM students or staff who are not on the team. Aim for a mix: at least 3 who live off campus, 3 in a residential college, 1 international student, 1 staff member if possible, and at least 2 who would act as drivers.
- Participants are labelled P01, P02 and so on. Do not record names, emails or student IDs in any file.
- Each session is about 25 minutes. Tell participants the app is a prototype and the test measures the app, not them.

## 3. Setup

- Two phones with the latest build, two test accounts (passenger and driver), seeded offers in the feed marked as demo data, mobile data or Wi-Fi turned on, screen recording on if the participant agrees.
- Moderator plays the driver on the second phone, a note taker times each task and records errors.
- Language: let the participant choose English or Malay.

## 4. Consent text (read aloud)

"We are students testing UMPooling for a course project. We will ask you to do some tasks and then some questions. We write down what you do, not who you are. You can stop at any time. We may quote what you say without your name. Is that OK?" Record yes or no on the session sheet.

## 5. Tasks (say each task as a situation, do not name buttons)

| No. | Situation | Requirement | Success | Record |
|---|---|---|---|---|
| T1 | You are new. Create an account with a test UM email and finish verification | FR1.1, FR1.2 | Reaches Home | Time, errors, help needed |
| T2 | It is 7:30 and you need to be at FSKTM by 8:30 from Tiara Damansara. Find a ride, using your voice if you like | FR5.1, FR2.3 | Reaches an offer to review | Time, which input they used |
| T3 | Look at the offer and decide whether you would take it. What does the information tell you? | FR2.3 | Can say price, time, driver rating, CO2 | Quotes |
| T4 | Book two seats and open your ticket | FR3.2 | Ticket shown | Time to book, errors |
| T5 | Tell the driver you will wait at the gate | FR3.3 | Message sent and reply read | Time |
| T6 | (Moderator completes the trip as driver) You have arrived. Confirm, then look at the result | FR3.2 | Sees the trip-end CO2 | Reaction, quotes |
| T7 | Rate the driver | FR4.3 | Rating sent | Time |
| T8 | Find out how much CO2 you have saved and what your tier is | FR1.3, FR5.3 | Finds dashboard or Profile | Time |
| T9 | Show me what you would do if you felt unsafe in the car | FR4.2 | Finds and starts SOS (do not send) | Time |

Success scale per task: 1 = completed without help, 2 = completed with a hint, 3 = failed or gave up. Time to book (T4) is the headline number.

## 6. After the tasks

1. **CO2 question.** "Seeing the CO2 you save on offers and after the trip: did it change how willing you are to carpool?" Score 1 (much less) to 5 (much more), then ask why. Also ask: "Would you rather save money, time or CO2 when choosing a ride?"
2. **Safety.** "What would make you comfortable riding with a stranger from UM?"
3. **Open.** "What was confusing? What would you remove? What is missing?"
4. **SUS questionnaire** (below).

### System Usability Scale

Participants answer each statement from 1 (strongly disagree) to 5 (strongly agree). Statements are from Brooke (1996), applied to UMPooling.

1. I think that I would like to use UMPooling frequently.
2. I found UMPooling unnecessarily complex.
3. I thought UMPooling was easy to use.
4. I think that I would need the support of a technical person to be able to use UMPooling.
5. I found the various functions in UMPooling were well integrated.
6. I thought there was too much inconsistency in UMPooling.
7. I would imagine that most people would learn to use UMPooling very quickly.
8. I found UMPooling very cumbersome to use.
9. I felt very confident using UMPooling.
10. I needed to learn a lot of things before I could get going with UMPooling.

**Scoring.** For odd items, contribution = answer minus 1. For even items, contribution = 5 minus answer. Add the ten contributions and multiply by 2.5 to get a score from 0 to 100. Average across participants. A score of about 68 is average; above 80 is good.

## 7. What to write down

Use one sheet per participant in `evidence/user-tests/` (see the README there) with participant ID, date, device, language, consent, task times and scores, SUS score, CO2 answer and quotes. Collect the quotes that best show what users liked or found hard, without names.

## 8. After the sessions

- Count: how many completed each task unaided, median time to book, mean SUS, share who said CO2 increased willingness.
- List the top 5 problems, give each a priority, and log fixes in `BUGS.md`.
- Pick one change made because of the tests and write it in the report. Re-test that change with one participant if time allows.
- Share the results with the Sustainability Centre together with the prototype and record what they say.
