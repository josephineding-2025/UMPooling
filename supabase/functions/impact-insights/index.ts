// FR5.2 / FR5.3 AI insights Edge Function.
// POST {kind: "personal", lang}                    -> the caller's own CO2 insight (FR5.3a)
// POST {kind: "community", lang}                   -> this week's leaderboard trends for commuters (FR5.3b)
// POST {kind: "campus", week_start}                -> weekly briefing with actions, staff analysts only (FR5.3c)
// POST {kind: "weekly", week_start?} + x-webhook-secret -> Monday CO2 summaries for every commuter (FR5.2),
//                                                     called by pg_cron through request_weekly_summaries().
// Deploy with Verify JWT OFF: user calls are checked here with auth.getUser() and read data with the caller's
// own session (Row Level Security applies); the weekly run is checked against WEBHOOK_SECRET.
// Env: GEMINI_API_KEY (optional GEMINI_MODEL), WEBHOOK_SECRET; SUPABASE_URL, SUPABASE_ANON_KEY and
// SUPABASE_SERVICE_ROLE_KEY are provided by Supabase.
import { serve } from "https://deno.land/std@0.168.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.119.2";
import {
    acceptWeekly, campusFacts, checkInsight, campusFallback, campusPrompt, communityFacts, communityFallback,
    communityPrompt, type Insight, type Lang, mondayOf, personalFacts, personalFallback, personalPrompt,
    type WeeklyRow, weeklyFacts, weeklyFallback, weeklyPrompt,
} from "./insight_logic.ts";

function safeEqual(a: string, b: string): boolean {
    if (a.length !== b.length) return false;
    let diff = 0;
    for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
    return diff === 0;
}

/** FR5.2: writes and delivers every commuter's Monday summary; a template where the model fails. */
async function weeklyRun(week: string | null) {
    const admin = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!, {
        auth: { persistSession: false },
    });
    const { data, error } = await admin.rpc("weekly_summary_candidates", { p_week: week });
    if (error) throw new Error(`candidates: ${error.message}`);
    const started = Date.now();
    let ai = 0, rules = 0;
    for (const row of (data ?? []) as WeeklyRow[]) {
        const facts = weeklyFacts(row);
        let text: string | null = null, model: string | null = null;
        // Only commuters who can receive the push get a model call, within the function's time limit.
        if (row.has_push && Date.now() - started < 100_000) {
            const g = await gemini(weeklyPrompt(facts));
            if (!("failure" in g)) {
                text = acceptWeekly(g.json, facts);
                if (text) model = g.model;
            }
        }
        const body = text ?? weeklyFallback(facts);
        text ? ai++ : rules++;
        const payload: Record<string, unknown> = {
            trips: row.trips, co2_kg: Number(row.co2_kg), total_co2_kg: Number(row.total_co2_kg),
            ai_body: body, source: text ? "ai" : "rules", model,
        };
        if (row.suggestion) {
            payload.trip_offer_id = row.suggestion.trip_offer_id;
            payload.suggestion_departs = row.suggestion.departs;
        }
        const { error: deliverError } = await admin.rpc("deliver_weekly_summary", {
            p_user: row.user_id, p_week: row.week_start, p_body: body, p_payload: payload,
        });
        if (deliverError) console.error(`deliver failed: ${deliverError.message}`);
    }
    return { commuters: (data ?? []).length, ai, rules };
}

const CORS = {
    "Access-Control-Allow-Origin": "*",
    "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
    "Access-Control-Allow-Methods": "POST, OPTIONS",
    "Content-Type": "application/json",
};
const reply = (body: unknown, status = 200) => new Response(JSON.stringify(body), { status, headers: CORS });

/** Asks Gemini for JSON. Returns why it failed when no model answers within 18 s. */
async function gemini(prompt: string): Promise<{ json: unknown; model: string } | { failure: string }> {
    const key = Deno.env.get("GEMINI_API_KEY");
    if (!key) return { failure: "no_key" };
    let failure = "timeout";
    const models = [...new Set([Deno.env.get("GEMINI_MODEL"), "gemini-flash-lite-latest", "gemini-flash-latest"]
        .filter((m): m is string => !!m && m.trim().length > 0))];
    // Stays under the app's 25 s request timeout, with time left for the database reads.
    const deadline = Date.now() + 18_000;
    const attempt = (model: string, thinking: boolean) => fetch(
        `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent?key=${key}`, {
            method: "POST",
            headers: { "Content-Type": "application/json" },
            signal: AbortSignal.timeout(Math.max(1_000, Math.min(14_000, deadline - Date.now()))),
            body: JSON.stringify({
                contents: [{ role: "user", parts: [{ text: prompt }] }],
                generationConfig: { responseMimeType: "application/json", temperature: 0.3,
                    ...(thinking ? {} : { thinkingConfig: { thinkingBudget: 0 } }) },
            }),
        });
    for (const model of models) {
        if (Date.now() > deadline - 1_500) break;
        try {
            let response = await attempt(model, false);
            // A model that does not accept the thinking setting: ask again without it.
            if (response.status === 400) response = await attempt(model, true);
            if (!response.ok) {
                failure = `http_${response.status}`;
                console.error(`Gemini model ${model} answered ${response.status}`);
                continue;
            }
            const text = (await response.json()).candidates?.[0]?.content?.parts?.[0]?.text;
            if (!text) { failure = "empty"; continue; }
            return { json: JSON.parse(text), model };
        } catch (error) {
            failure = (error as Error)?.name === "TimeoutError" ? "timeout" : "error";
            console.error(`Gemini model ${model} failed: ${(error as Error)?.name}`);
        }
    }
    return { failure };
}

async function answer(prompt: string, facts: unknown, fallback: Insight) {
    const ai = await gemini(prompt);
    if ("failure" in ai) return { source: "rules", model: null, reason: ai.failure, ...fallback };
    const checked = checkInsight(ai.json, facts);
    if ("reason" in checked) {
        console.error(`AI insight refused (${checked.reason}); rules used`);
        return { source: "rules", model: null, reason: checked.reason, ...fallback };
    }
    return { source: "ai", model: ai.model, ...checked.insight };
}

serve(async (req) => {
    if (req.method === "OPTIONS") return new Response("ok", { headers: CORS });
    if (req.method !== "POST") return reply({ error: "Use POST" }, 405);
    let body: Record<string, unknown>;
    try {
        body = await req.json();
    } catch {
        return reply({ error: "Invalid JSON" }, 400);
    }

    // The scheduled weekly run (pg_cron through pg_net) proves itself with the shared webhook secret.
    if (body.kind === "weekly") {
        const expected = Deno.env.get("WEBHOOK_SECRET");
        if (!expected || !safeEqual(req.headers.get("x-webhook-secret") ?? "", expected)) {
            return reply({ error: "Not allowed" }, 401);
        }
        const week = typeof body.week_start === "string" && /^\d{4}-\d{2}-\d{2}$/.test(body.week_start)
            ? mondayOf(body.week_start) : null;
        try {
            return reply(await weeklyRun(week));
        } catch (error) {
            console.error(`weekly run failed: ${(error as Error).message}`);
            return reply({ error: "Weekly run failed" }, 500);
        }
    }

    const authorization = req.headers.get("Authorization");
    if (!authorization) return reply({ error: "Sign in first" }, 401);
    const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_ANON_KEY")!, {
        global: { headers: { Authorization: authorization } },
        auth: { persistSession: false },
    });
    const { data: { user } } = await db.auth.getUser();
    if (!user) return reply({ error: "Sign in first" }, 401);

    const lang: Lang = body.lang === "ms" ? "ms" : "en";
    const today = new Date(Date.now() + 8 * 3_600_000).toISOString().slice(0, 10); // Malaysia date

    if (body.kind === "personal") {
        const from = new Date(Date.parse(mondayOf(today) + "T00:00:00Z") - 21 * 86_400_000).toISOString().slice(0, 10);
        const [stats, credits, context] = await Promise.all([
            db.from("user_impact_stats").select("total_trips,total_co2_saved_kg,current_tier_level,current_tier_name")
                .eq("user_id", user.id).maybeSingle(),
            db.from("trip_impact_credits").select("trip_day,week_start,co2_kg,distance_km,credited")
                .eq("user_id", user.id).gte("trip_day", from),
            db.rpc("my_commute_context"),
        ]);
        if (stats.error || credits.error) return reply({ error: "Could not read your impact" }, 502);
        // Before migration 30 the context function does not exist: the insight still works, just less personal.
        const ctx = context.error ? null : context.data;
        const facts = personalFacts(credits.data ?? [], stats.data, today, lang, ctx);
        const result = await answer(personalPrompt(facts), facts, personalFallback(facts, lang));
        return reply({ ...result, trip_offer_id: ctx?.suggested_ride?.trip_offer_id ?? null });
    }

    if (body.kind === "community") {
        const since = new Date(Date.parse(mondayOf(today) + "T00:00:00Z") - 21 * 86_400_000).toISOString().slice(0, 10);
        const [board, campus, context, credits] = await Promise.all([
            db.rpc("community_impact_leaderboards"),
            db.rpc("campus_impact_summary"),
            db.rpc("my_commute_context"),
            db.from("trip_impact_credits").select("co2_kg").eq("user_id", user.id).eq("credited", true).gte("trip_day", since),
        ]);
        if (board.error || campus.error) return reply({ error: "Could not read the leaderboards" }, 502);
        const mine = (credits.data ?? []) as { co2_kg: number }[];
        const avg = mine.length ? Math.round(mine.reduce((t, c) => t + Number(c.co2_kg), 0) / mine.length * 100) / 100 : null;
        const facts = communityFacts(board.data ?? [], (campus.data ?? [])[0] ?? null, context.error ? null : context.data, avg);
        return reply(await answer(communityPrompt(facts, lang), facts, communityFallback(facts, lang)));
    }

    if (body.kind === "campus") {
        const { data: staff } = await db.rpc("is_staff_analyst");
        if (staff !== true) return reply({ error: "Staff analysts only" }, 403);
        const week = typeof body.week_start === "string" && /^\d{4}-\d{2}-\d{2}$/.test(body.week_start)
            ? mondayOf(body.week_start) : mondayOf(today);
        const from = new Date(Date.parse(week + "T00:00:00Z") - 7 * 7 * 86_400_000).toISOString().slice(0, 10);
        const [weeks, cells] = await Promise.all([
            db.rpc("staff_impact_weeks", { p_from: from, p_to: week }),
            db.from("staff_impact_dashboard")
                .select("group_type,group_name,active_user_count,trip_count,total_co2_saved_kg").eq("week_start", week),
        ]);
        if (weeks.error || cells.error) return reply({ error: "Could not read the campus report" }, 502);
        const facts = campusFacts(weeks.data ?? [], cells.data ?? [], week);
        return reply(await answer(campusPrompt(facts), facts, campusFallback(facts)));
    }

    return reply({ error: "kind must be personal or campus" }, 400);
});
