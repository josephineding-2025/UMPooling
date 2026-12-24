# Recording guide: step by step

For: Josephine (runs the emulators and OBS) and every presenter. The narration for each step is in `docs/video-script.md`; this file says what to do, in what order, and what is on screen.

Two kinds of footage:
- **Slides** (`docs/video/slides.html`): open in Chrome, press **F** for full screen, **Right** or **Space** for the next slide, **R** to replay a slide's animation, **H** to hide the slide counter. Each slide animates in when it appears, so start recording, then press Right.
- **Screen recordings** of the three emulators.

## A. Once, before the recording day (about 30 minutes)

1. **Supabase SQL editor:** run `supabase/migrations/20261223000027_weekly_impact_summary.sql`, then `20261224000028_request_alert_details.sql`. Until 28 runs, the app on the emulators cannot post ride requests.
2. **Edge Functions** (Supabase Dashboard, Edge Functions):
   - `swift-worker`: open it, paste the new `index.ts` and `notification_logic.ts` from `supabase/functions/swift-worker/`, Deploy. Keep Verify JWT **off**, as before.
   - `impact-insights`: paste `index.ts` and `insight_logic.ts` from `supabase/functions/impact-insights/`, set **Verify JWT off** (it checks sessions itself, and the webhook secret for the Monday run), Deploy. It reads the existing `GEMINI_API_KEY` and `WEBHOOK_SECRET` secrets.
   - Run migration `20261224000029_ai_weekly_summary.sql` (Monday AI summaries, ride suggestions switch). The app on the emulators needs it for Notification settings.
   - Then `20261224000029_saved_route_ride_alerts.sql` (FR2.1 passenger alerts, PR #38) and `20261224000030_personal_ai_context.sql` (personal AI suggestions; no alerts for past offers). Redeploy `impact-insights` after 30.
3. **Check the AI:** on emulator A (Aina), Carbon Footprint, tap **Explain my week**. You should see a card ending with "Written by AI (Gemini) ...". If it says "fixed rules", the key or quota is the problem; tell Claude.
4. **Hafiz's account:** in the SQL editor, open `supabase/demo/delete_account.sql`, replace `REPLACE_WITH_UM_EMAIL` with Hafiz's UM email, run. Do not save that edit into the repository.
5. **Clean the feed:** cancel any old test offers and requests on the team accounts, so Available Rides shows only Hafiz on the day.
6. **Slides:** put your bus-stop photo into slide 3 (or keep the placeholder and add the photo in editing). After the user tests, replace the `[N]`, `[s]`, `[SUS]`, `[X/N]` and `[one change]` text in slide 20 (search the file for `[`).

## B. On the recording day

### B1. Data (SQL editor, after 09:00)
1. Run `supabase/demo/seed_demo_data.sql`. The table it prints must show trips in every one of the 8 weeks, including this week.
2. Give Aina a saved route **Pacific Star → FSKTM at 07:30** and make sure an open offer on that route leaves within the next 7 days near 07:30 (Hafiz's offer, or any test driver). Then run the take-4b SQL from section 4 of `docs/video-script.md` (it first removes her old template summaries, then calls `select public.request_weekly_summaries();`). About a minute later Aina gets "Your week in CO₂", written by the AI, with the suggested ride.
3. Tell Claude the seed ran: it re-runs the group-privacy check (Law and KK4 hidden) and records it.

### B2. Emulators and capture
1. Start three emulators: **A** = Aina (passenger, `emulator-5554`), **B** = the one Josephine uses (`emulator-5556`), **C** = staff analyst (`emulator-5558`).
2. On every emulator: Interface and Display, Dark mode **Light** (it reads better on video), Text size **Default**, Language **English**. Wi-Fi on, battery full, time correct.
3. On B: Profile, **Log out** (Josephine's account), so B is ready for Hafiz's sign-up.
4. OBS: one scene with A and B side by side, one with A alone, one with C alone, one with Chrome (slides). 1920 × 1080, 30 fps.
5. Google Meet: everyone joins, mics on only for the current speaker. Each member speaks their segment live while Josephine drives the screens. Record the voices from Meet, or have each member record their own voice locally and send it.

## C. Take by take

Record in this order (it keeps the data right). Each line: what is on screen, who speaks.

| Take | Segment | Screen | What to do | Speaker |
|---|---|---|---|---|
| 1 | 1 | Slides 1 to 4 | Right after each sentence block: title, SDG 13.3, survey bars, the three pillars | Josephine |
| 2 | 2 | Slide 5, then B | Slide 5 for 2 s. On B: register with a gmail address (error shows), then Hafiz's UM email, type the inbox code, pick **Both**. Name Hafiz, faculty FSKTM, area Pacific Star. Add the vehicle (type car, fuel petrol, plate, model, colour) | Josephine |
| 3 | 2 | Slide 6, then A | Slide 6 (CO2 formula) while you say "as in this formula". Then A: Profile (verified badge, tier, stats) | Josephine |
| 4 | - | B, off camera | Hafiz: Emergency contact; Saved, add **FSKTM → Pacific Star at 17:30**; Offer a Ride **Pacific Star → FSKTM, departing in about 1 hour**, 3 seats | nobody |
| 5 | 3 | Slide 7, then A | A: Home, Quick Actions, Saved, add **Pacific Star → FSKTM** with the clock picker. Tap **Find ride** on it. Sort **Most CO₂ Saved**, point at Hafiz's CO2 line | Shao Ern |
| 6 | 3 | A and B | A: Schedule a Ride, **FSKTM → Pacific Star, 17:30** (tomorrow if it is after 17:30), post. B shows the push with time, destination, seats and CO2. Afterwards cancel the request in A's Trips | Shao Ern |
| 7 | 4 | Slide 8, then A and B | A opens Hafiz's offer, requests 1 seat. B: banner "New booking request", tap, Accept. A: banner "Booking accepted", tap: ticket with the 4-digit start code | Yurou |
| 8 | 4 | A and B | A: Trips, the ride, chat. Send "I'm at the Pacific Star guardhouse"; it appears on B | Yueqhi |
| 9 | 5 | Slide 9, then A and B | B: Trips, the ride, **I'm on my way** (A banner), **I've arrived** (A pop-up; tap it: ticket). B types a wrong code (refused), then A's code, **Start trip** | Yurou |
| 10 | 6 | Slide 10, then A | During the trip: A's trip details (plate, places, times). Hold **SOS** 3 s; the dialog offers SMS or WhatsApp: tap **Cancel**, never send | JasYH |
| 11 | 5 | A and B | B: **End trip**. A: pop-up "Confirm your trip ended", confirm. Both: trip screen with "Added to your impact" | Yurou |
| 12 | 6 | A, then B | A rates Hafiz 5 stars with a comment. B: Profile shows the trust rating | JasYH |
| 13 | 7 | Slide 11, then A | A: voice button, say "Saya nak balik KK4 dari fakulti undang-undang petang ni pukul 5.30"; fields fill; confirm. Back to voice, say "to FSKTM tomorrow": answer the questions "Pacific Star" and "8.30 am". Airplane mode on, type the first sentence; fields fill again. Airplane mode off | JasJY |
| 14 | 7 | A | Open the "Your week in CO₂" notification (AI text with the suggested ride; tap it to show the ride). Carbon Footprint: **Explain my week**, then **Summarise the trends** above the leaderboards | JasJY |
| 15 | 7 | C | Campus impact report: week picker, totals, 8-week trend, faculty and college tables (Law and KK4 absent). Tap **Write AI briefing**, then **Share this week's report** and show the text | JasJY |
| 16 | 8 | Slide 12, then A | A: Interface and Display: Dark mode on and off; Language Bahasa Melayu, show Home, back to English; Text size Extra large, show Home, back to Default. TalkBack: Settings, Accessibility, TalkBack on, touch the Find a Carpool button so it is read out, TalkBack off | Yueqhi |
| 17 | 9 | Slides 13 to 16 | Architecture, seat lock, matching (Shao Ern from slide 15), AI flow | Yurou, Shao Ern |
| 18 | 10 | Slides 17 and 18 | NFR1 table, NFR2 checks | JasYH |
| 19 | 11 | Slides 19 and 20 | Survey, user tests | JasJY, Yueqhi |
| 20 | 12 | Slides 21 and 22 | Closing, thank you | Josephine |

After the last take: run `supabase/demo/remove_demo_data.sql` in the SQL editor.

## D. Editing

1. Cut the takes into the segment order of `docs/video-script.md`; the target is 13:15, the limit 15:00.
2. Add a name caption (lower third) the first time each member speaks: "Josephine · Project manager", "Yurou · Lead developer", "Yueqhi · UI/UX", "JasJY · AI developer", "Shao Ern · Matching and maps", "JasYH · Safety and testing".
3. Keep the FR captions visible during each demo (the segment title slides show them; you can also keep a small "FR3.2" label in a corner).
4. Blur anything personal: real names in old notifications, emails, phone numbers in the emergency contact, the start code if it is part of a matric number.
5. Add English subtitles. Export MP4 (H.264, AAC), 1080p.
