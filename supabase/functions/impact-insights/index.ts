// FR5.2 / FR5.3 AI insights Edge Function.
// POST {kind: "personal", lang: "en"|"ms"}            -> the caller's own weekly CO2 insight (FR5.2)
// POST {kind: "campus", week_start: "YYYY-MM-DD"}      -> weekly campus briefing, staff analysts only (FR5.3)
// Deploy with Verify JWT ON. Reads data with the caller's own session, so Row Level Security applies:
// a commuter can only read their own ledger, and only a staff analyst can read the anonymised cells.
// Env: GEMINI_API_KEY (and optional GEMINI_MODEL); SUPABASE_URL and SUPABASE_ANON_KEY are provided by Supabase.
import { serve } from "https://deno.land/std@0.168.0/http/server.ts";
import { createClient } from "https://esm.sh/@supabase/supabase-js@2.119.2";
import {
    acceptInsight, campusFacts, campusFallback, campusPrompt, type Insight, type Lang, mondayOf,
    personalFacts, personalFallback, personalPrompt,
} from "./insight_logic.ts";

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
    const accepted = acceptInsight(ai.json, facts);
    if (!accepted) console.error("AI insight rejected by validation; rules used");
    return accepted
        ? { source: "ai", model: ai.model, ...accepted }
        : { source: "rules", model: null, reason: "not_grounded", ...fallback };
}

serve(async (req) => {
    if (req.method === "OPTIONS") return new Response("ok", { headers: CORS });
    if (req.method !== "POST") return reply({ error: "Use POST" }, 405);
    const authorization = req.headers.get("Authorization");
    if (!authorization) return reply({ error: "Sign in first" }, 401);
    const db = createClient(Deno.env.get("SUPABASE_URL")!, Deno.env.get("SUPABASE_ANON_KEY")!, {
        global: { headers: { Authorization: authorization } },
        auth: { persistSession: false },
    });
    const { data: { user } } = await db.auth.getUser();
    if (!user) return reply({ error: "Sign in first" }, 401);

    let body: Record<string, unknown>;
    try {
        body = await req.json();
    } catch {
        return reply({ error: "Invalid JSON" }, 400);
    }
    const lang: Lang = body.lang === "ms" ? "ms" : "en";
    const today = new Date(Date.now() + 8 * 3_600_000).toISOString().slice(0, 10); // Malaysia date

    if (body.kind === "personal") {
        const from = new Date(Date.parse(mondayOf(today) + "T00:00:00Z") - 21 * 86_400_000).toISOString().slice(0, 10);
        const [stats, credits] = await Promise.all([
            db.from("user_impact_stats").select("total_trips,total_co2_saved_kg,current_tier_level,current_tier_name")
                .eq("user_id", user.id).maybeSingle(),
            db.from("trip_impact_credits").select("trip_day,week_start,co2_kg,distance_km,credited")
                .eq("user_id", user.id).gte("trip_day", from),
        ]);
        if (stats.error || credits.error) return reply({ error: "Could not read your impact" }, 502);
        const facts = personalFacts(credits.data ?? [], stats.data, today, lang);
        return reply(await answer(personalPrompt(facts), facts, personalFallback(facts, lang)));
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
