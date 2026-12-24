import { test } from "node:test";
import assert from "node:assert/strict";
import {
    acceptInsight, acceptWeekly, checkInsight, weekLabel, campusFacts, campusFallback, communityFacts, communityFallback, grounded, mondayOf,
    personalFacts, personalFallback, weeklyFacts, weeklyFallback,
} from "./insight_logic.ts";

// Wednesday 23 Dec 2026; week starts Monday 21 Dec.
const today = "2026-12-23";
const credit = (day: string, co2: number) => ({ trip_day: day, week_start: mondayOf(day), co2_kg: co2, distance_km: 4.14, credited: true });
const credits = [credit("2026-12-21", 0.62), credit("2026-12-22", 0.62),
    credit("2026-12-14", 0.62), credit("2026-12-16", 0.62), credit("2026-12-18", 0.62), credit("2026-11-25", 9)];
const stats = { total_trips: 9, total_co2_saved_kg: 5.58, current_tier_level: 2, current_tier_name: "Sprout" };

test("weeks start on Monday", () => {
    assert.equal(mondayOf("2026-12-23"), "2026-12-21");
    assert.equal(mondayOf("2026-12-21"), "2026-12-21");
    assert.equal(mondayOf("2026-12-27"), "2026-12-21");
});

test("personal facts: this week, last week, usual day, next tier, and no identity", () => {
    const f = personalFacts(credits, stats, today, "en");
    assert.deepEqual(f.this_week, { trips: 2, co2_kg: 1.24, days: ["Monday", "Tuesday"] });
    assert.deepEqual(f.last_week, { trips: 3, co2_kg: 1.86 });
    assert.equal(f.last_4_weeks.trips, 5); // 25 Nov is older than four weeks
    assert.equal(f.total.solo_petrol_car_km_equivalent, 28);
    assert.deepEqual(f.next_tier, { name: "Sapling", trips_needed: 6, co2_needed_kg: 14.42 });
    assert.doesNotMatch(JSON.stringify(f), /user|email|@|lat|lng/i);
    assert.equal(personalFacts(credits, stats, today, "ms").this_week.days[0], "Isnin");
});

test("grounding accepts the facts' numbers and refuses invented ones", () => {
    const f = personalFacts(credits, stats, today, "en");
    assert.equal(grounded("You shared 2 trips and avoided 1.24 kg, 28 km of solo driving.", f), true);
    assert.equal(grounded("Share 3 more days next week.", f), true); // small counts are allowed
    assert.equal(grounded("You saved 12.7 kg this week.", f), false);
    assert.equal(grounded("That is like planting 40 trees.", f), false);
});

test("an AI answer is refused when it invents a number, adds a link or breaks the shape", () => {
    const f = personalFacts(credits, stats, today, "en");
    const good = { headline: "2 shared trips so far", body: "You avoided 1.24 kg this week.", points: [], action: "Share on Monday again." };
    assert.ok(acceptInsight(good, f));
    assert.equal(acceptInsight({ ...good, body: "You avoided 99 kg." }, f), null);
    assert.equal(acceptInsight({ ...good, action: "Read https://example.com" }, f), null);
    assert.equal(acceptInsight({ ...good, headline: "" }, f), null);
    assert.equal(acceptInsight({ ...good, points: ["a", "b", "c", "d"] }, f), null);
    assert.equal(acceptInsight("not json", f), null);
    // Savings must never be described as emissions (seen in a live answer on 24 Dec).
    assert.equal(acceptInsight({ ...good, body: "You emitted 1.24 kg of CO2 this week." }, f), null);
    // The refusal reason names what went wrong, for the evaluation log.
    assert.match((checkInsight({ ...good, body: "You avoided 99 kg." }, f) as { reason: string }).reason, /^not_grounded: 99 in ".*You avoided 99 kg/);
    assert.deepEqual(checkInsight({ ...good, body: "You emitted 1.24 kg." }, f), { reason: "misread: emitted" });
});

test("rule-based fallbacks use only the facts, in English and Malay", () => {
    const f = personalFacts(credits, stats, today, "en");
    const en = personalFallback(f, "en");
    assert.match(en.headline, /2 shared trip\(s\), 1\.24 kg/);
    assert.match(en.action, /6 more trip\(s\) to reach Sapling/);
    assert.ok(acceptInsight(en, f), "the fallback itself passes grounding");
    assert.match(personalFallback(personalFacts(credits, stats, today, "ms"), "ms").headline, /^Minggu ini/);
    // Enough trips but not enough CO2: the step names the CO2, never "0 more trips".
    const almost = personalFacts([credit("2026-12-21", 0.23)], { total_trips: 1, total_co2_saved_kg: 0.23, current_tier_level: 0, current_tier_name: "No Badge" }, today, "en");
    assert.match(personalFallback(almost, "en").action, /^Avoid 0\.27 kg more CO2 to reach Seedling/);
});

test("campus facts and briefing use only groups the database returned", () => {
    const weeks = [
        { week_start: "2026-12-14", active_user_count: 20, trip_count: 30, total_distance_km: 100, total_co2_saved_kg: 10 },
        { week_start: "2026-12-21", active_user_count: 25, trip_count: 40, total_distance_km: 130, total_co2_saved_kg: 12.5 },
    ];
    const cells = [
        { group_type: "faculty", group_name: "FSKTM", active_user_count: 8, trip_count: 12, total_co2_saved_kg: 5 },
        { group_type: "faculty", group_name: "Science", active_user_count: 6, trip_count: 7, total_co2_saved_kg: 2 },
        { group_type: "college", group_name: "KK12", active_user_count: 7, trip_count: 9, total_co2_saved_kg: 3 },
    ];
    const f = campusFacts(weeks, cells, "2026-12-21");
    assert.equal(f.change_in_co2_percent, 25);
    assert.equal(f.faculties[0].name, "FSKTM");
    const b = campusFallback(f);
    assert.match(b.headline, /^Week of 21 Dec: 12\.50 kg CO2 avoided by 25 commuters/);
    assert.equal(weekLabel("2026-11-02"), "2 Nov");
    assert.match(b.action, /Science/);
    assert.ok(acceptInsight(b, f));
    assert.equal(grounded("KK12 led the colleges with 3.00 kg.", f), true);
    assert.equal(grounded("Law avoided 7.3 kg.", f), false);
    assert.match(campusFallback(campusFacts([], [], "2026-12-21")).body, /withheld/);
});

test("weekly summary: facts, a grounded AI text that names the ride, and the template", () => {
    const row = {
        user_id: "u", week_start: "2026-12-14", has_push: true, trips: 3, co2_kg: 1.86, total_trips: 9, total_co2_kg: 5.58,
        suggestion: { trip_offer_id: "o", from: "Pacific Star", to: "FSKTM", departs: "Mon 28 Dec, 07:30", seats_left: 2 },
    };
    const f = weeklyFacts(row);
    assert.deepEqual(f.last_week, { trips: 3, co2_kg: 1.86 });
    assert.equal(f.next_tier?.name, "Sapling");
    const good = "You avoided 1.86 kg CO2 in 3 trips last week. A ride from Pacific Star to FSKTM leaves Mon 28 Dec, 07:30: share it!";
    assert.equal(acceptWeekly({ body: good }, f), good);
    assert.equal(acceptWeekly({ body: "You avoided 1.86 kg last week. Keep sharing!" }, f), null, "must name the suggested ride");
    assert.equal(acceptWeekly({ body: "You avoided 19 kg last week." }, { ...f, suggested_ride: null }), null, "invented number");
    assert.match(weeklyFallback(f), /leaves Mon 28 Dec, 07:30 from Pacific Star to FSKTM/);
    assert.match(weeklyFallback({ ...f, suggested_ride: null }), /6 more trip\(s\) to reach Sapling/);
    assert.ok(grounded(weeklyFallback(f), f));
});

test("community trends use only listed groups", () => {
    const f = communityFacts([
        { group_type: "faculty", group_name: "FSKTM", total_co2_saved_kg: 12.5 },
        { group_type: "college", group_name: "KK12", total_co2_saved_kg: 4 },
    ], { trip_count: 40, total_co2_saved_kg: 30.25 });
    const b = communityFallback(f, "en");
    assert.match(b.body, /FSKTM \(12\.50 kg\) and KK12 \(4\.00 kg\)/);
    assert.ok(acceptInsight(b, f));
    assert.equal(grounded("Law avoided 7.3 kg.", f), false);
    assert.match(communityFallback(communityFacts([], null), "ms").headline, /Belum ada/);
    // The privacy rule is not advice, and the campus total is since launch, not this week.
    assert.equal(acceptInsight({ ...b, action: "Join shared trips with groups of 5 or more." }, f), null);
    assert.match(b.body, /Since launch, the campus has avoided 30\.25 kg/);
    assert.equal("privacy_rule" in f, false);
});

test("personal and community insights become specific with the commuter's own context", () => {
    const ctx = {
        faculty: "FSKTM", college: "KK10",
        saved_routes: [{ from: "Pacific Star", to: "FSKTM", usual_time: "07:30" }],
        suggested_ride: { from: "Pacific Star", to: "FSKTM", departs: "Mon 28 Dec, 07:30", seats_left: 2, trip_offer_id: "o" },
    };
    const f = personalFacts(credits, stats, today, "en", ctx);
    assert.equal(f.avg_co2_per_shared_trip_kg, 0.62);
    assert.match(personalFallback(f, "en").action, /^Book the ride from Pacific Star to FSKTM on Mon 28 Dec, 07:30: 2 seat\(s\) left\./);
    const noRide = personalFacts(credits, stats, today, "en", { ...ctx, suggested_ride: null });
    assert.match(personalFallback(noRide, "en").action, /Request or offer a shared ride from Pacific Star to FSKTM at 07:30/);
    assert.equal("trip_offer_id" in (f.suggested_ride ?? {}), false, "the model never sees IDs");

    const board = [
        { group_type: "faculty", group_name: "FSKTM", total_co2_saved_kg: 7.52 },
        { group_type: "college", group_name: "KK12", total_co2_saved_kg: 4.28 },
        { group_type: "college", group_name: "KK10", total_co2_saved_kg: 2.87 },
    ];
    const c = communityFacts(board, null, ctx, 0.62);
    assert.equal(c.your_faculty?.position, 1);
    // FSKTM leads alone in this sample (no second faculty), so it has no margin to express in trips.
    const lead = communityFacts([...board, { group_type: "faculty", group_name: "Engineering", total_co2_saved_kg: 4.24 }], null, ctx, 0.38);
    assert.deepEqual(lead.your_faculty, { name: "FSKTM", position: 1, lead_over_next_kg: 3.28, lead_equals_your_shared_trips: 9 });
    assert.ok(grounded("Share 9 more trips to stay ahead.", lead));
    assert.deepEqual(c.your_college, { name: "KK10", position: 2, behind_group: "KK12", gap_to_next_place_kg: 1.41, your_shared_trips_to_close_gap: 3 });
    assert.match(communityFallback(c, "en").action, /FSKTM leads: keep sharing/);
    const c2 = communityFacts(board, null, { faculty: "Law", college: "KK10" }, 0.62);
    assert.match(communityFallback(c2, "en").action, /KK10 is 1\.41 kg behind KK12: about 3 of your shared trips would move it up/);
});
