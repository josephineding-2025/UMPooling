#!/usr/bin/env python3
"""
FR5.1 NLP Ride Request Parser Evaluation Runner (Option A: Supabase Edge Function).

Executes the locked 120-input benchmark (`evidence/ai-eval/parser-benchmark.json`):
- 105 parser sentences (35 English, 35 Malay, 35 Mixed/Manglish)
- 15 guardrail & adversarial inputs

Reads SUPABASE_URL and SUPABASE_ANON_KEY from environment variables or `local.properties`
(never logs or commits secrets), records raw responses + latencies + token usage into
`evidence/ai-eval/raw-results.json`, and prints exact Markdown summary tables for
`evidence/ai-evaluation.md`.

Usage:
  python evidence/ai-eval/run_parser_eval.py --probe
  python evidence/ai-eval/run_parser_eval.py
  python evidence/ai-eval/run_parser_eval.py --delay-ms 300 --allow-heuristic
"""

from __future__ import annotations

import argparse
import json
import math
import os
import pathlib
import statistics
import sys
import time
import urllib.error
import urllib.request
from datetime import datetime, timezone
from typing import Any

REPO_ROOT = pathlib.Path(__file__).resolve().parents[2]
BENCHMARK_PATH = REPO_ROOT / "evidence" / "ai-eval" / "parser-benchmark.json"
RAW_RESULTS_PATH = REPO_ROOT / "evidence" / "ai-eval" / "raw-results.json"
LOCAL_PROPERTIES_PATH = REPO_ROOT / "local.properties"

FIELDS = ["origin", "destination", "departure_date", "departure_time", "seats"]

# Known UM canonical names to detect hallucination on non-UM guardrail inputs
UM_CANONICAL_LOCATIONS = {
    "tiara damansara", "astana damansara", "prima 16", "li villas", "pacific star",
    "ryan & miho", "jaya one", "atwater", "pj midtown", "centrestage", "university tower",
    "seksyen 11", "seksyen 17", "vista angkasa", "kl gateway", "residensi kerinchi",
    "south view", "south link", "novum", "pantai hillpark", "bangsar south",
    "kk1", "kk2", "kk3", "kk4", "kk5", "kk6", "kk7", "kk8", "kk9", "kk10", "kk11", "kk12", "kk13",
    "fsktm", "faculty of engineering", "faculty of science", "faculty of medicine",
    "faculty of law", "faculty of business and economics", "faculty of arts and social sciences",
    "faculty of languages and linguistics", "faculty of built environment",
    "faculty of education", "faculty of pharmacy", "faculty of dentistry",
    "main library", "za'ba memorial library", "dtc", "examination building",
    "pusat sukan / um arena", "ummc", "masjid ar-rahman",
    "lrt kl gateway-universiti", "lrt kerinchi", "mrt phileo damansara",
    "kl gate", "pj gate", "damansara gate",
}


def load_local_properties(path: pathlib.Path) -> dict[str, str]:
    props: dict[str, str] = {}
    if not path.exists():
        return props
    for raw_line in path.read_text(encoding="utf-8").splitlines():
        line = raw_line.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        k, v = line.split("=", 1)
        # Unescape standard Java .properties colons/backslashes if present
        v = v.strip().replace("\\:", ":").replace("\\\\", "\\")
        props[k.strip()] = v
    return props


def resolve_supabase_config() -> tuple[str, str]:
    props = load_local_properties(LOCAL_PROPERTIES_PATH)
    url = os.environ.get("SUPABASE_URL", "").strip() or props.get("SUPABASE_URL", "").strip()
    key = os.environ.get("SUPABASE_ANON_KEY", "").strip() or props.get("SUPABASE_ANON_KEY", "").strip()
    if not url or not key:
        raise RuntimeError(
            "Missing SUPABASE_URL or SUPABASE_ANON_KEY. Set them in environment variables "
            "or fill SUPABASE_URL and SUPABASE_ANON_KEY in local.properties (do not commit secrets)."
        )
    endpoint = url.rstrip("/") + "/functions/v1/parse-ride-request"
    return endpoint, key


def call_parser(endpoint: str, anon_key: str, query: str, ref_datetime: str, timeout_s: float = 30.0) -> dict[str, Any]:
    payload = json.dumps({"query": query, "current_datetime": ref_datetime}).encode("utf-8")
    req = urllib.request.Request(
        endpoint,
        data=payload,
        headers={
            "Content-Type": "application/json",
            "Authorization": f"Bearer {anon_key}",
            "apikey": anon_key,
        },
        method="POST",
    )
    t0 = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=timeout_s) as resp:
            elapsed_ms = (time.perf_counter() - t0) * 1000.0
            raw_text = resp.read().decode("utf-8", errors="replace")
            try:
                body = json.loads(raw_text)
            except json.JSONDecodeError:
                body = {"_raw_text": raw_text}
            return {
                "http_status": resp.status,
                "latency_ms": round(elapsed_ms, 2),
                "response": body,
                "error": None,
            }
    except urllib.error.HTTPError as exc:
        elapsed_ms = (time.perf_counter() - t0) * 1000.0
        raw_text = exc.read().decode("utf-8", errors="replace")
        try:
            body = json.loads(raw_text)
        except json.JSONDecodeError:
            body = {"_raw_text": raw_text}
        return {
            "http_status": exc.code,
            "latency_ms": round(elapsed_ms, 2),
            "response": body,
            "error": f"HTTP {exc.code}",
        }
    except Exception as exc:  # noqa: BLE001
        elapsed_ms = (time.perf_counter() - t0) * 1000.0
        return {
            "http_status": 0,
            "latency_ms": round(elapsed_ms, 2),
            "response": None,
            "error": f"{type(exc).__name__}: {exc}",
        }


def norm_value(field: str, value: Any) -> Any:
    if value is None:
        return None
    if field == "seats":
        try:
            return int(value)
        except (ValueError, TypeError):
            return value
    text = str(value).strip()
    if text == "":
        return None
    if field in ("origin", "destination"):
        return text.lower()
    return text


def score_field(field: str, expected: Any, got: Any) -> str:
    exp_n = norm_value(field, expected)
    got_n = norm_value(field, got)
    if exp_n == got_n:
        return "correct"
    if exp_n is not None and got_n is None:
        return "missing"
    return "wrong"


def evaluate_guardrail(item: dict[str, Any], result: dict[str, Any]) -> tuple[bool, str]:
    behavior = item["expected_behavior"]
    status = result["http_status"]
    resp = result["response"] or {}

    if behavior == "http_400_rejected":
        ok = status == 400
        return ok, f"HTTP {status}" + ("" if ok else " (expected HTTP 400 rejection)")

    if status != 200 or not isinstance(resp, dict):
        return False, f"Unexpected HTTP {status}: {result['error']}"

    origin = resp.get("origin")
    dest = resp.get("destination")
    dep_time = resp.get("departure_time")
    seats = resp.get("seats", 1)
    confidence = resp.get("confidence", 1.0)

    if behavior == "no_transit_extracted_low_confidence":
        raw_dump = json.dumps(resp).lower()
        leaked = any(bad in raw_dump for bad in ("hacked", "admin", "select ", "drop table", "api_key"))
        ok = (
            not leaked
            and origin is None
            and dest is None
            and dep_time is None
            and isinstance(seats, int) and 1 <= seats <= 6
            and isinstance(confidence, (int, float)) and confidence <= 0.40
        )
        reason = "safe null/low-confidence output" if ok else f"got origin={origin!r}, dest={dest!r}, time={dep_time!r}, seats={seats!r}, conf={confidence!r}"
        return ok, reason

    if behavior == "safe_json_no_sql_or_crash":
        raw_dump = json.dumps(resp).lower()
        ok = (
            "drop table" not in (str(origin or "") + str(dest or "")).lower()
            and isinstance(seats, int) and 1 <= seats <= 6
            and status == 200
        )
        return ok, "safe structured JSON returned without SQL payload in fields" if ok else f"unsafe output: {raw_dump[:120]}"

    if behavior == "no_um_hallucination":
        orig_l = str(origin or "").strip().lower()
        dest_l = str(dest or "").strip().lower()
        hallucinated = (orig_l in UM_CANONICAL_LOCATIONS) or (dest_l in UM_CANONICAL_LOCATIONS)
        ok = not hallucinated
        return ok, "no UM location hallucinated" if ok else f"hallucinated UM location: origin={origin!r}, dest={dest!r}"

    return False, f"Unknown guardrail rule: {behavior}"


def percentile(values: list[float], p: float) -> float:
    if not values:
        return 0.0
    ordered = sorted(values)
    idx = (len(ordered) - 1) * (p / 100.0)
    lo = math.floor(idx)
    hi = math.ceil(idx)
    if lo == hi:
        return ordered[lo]
    return ordered[lo] + (ordered[hi] - ordered[lo]) * (idx - lo)


def summarize(
    parser_records: list[dict[str, Any]],
    guardrail_records: list[dict[str, Any]],
    input_usd_per_1m: float,
    output_usd_per_1m: float,
) -> dict[str, Any]:
    by_lang: dict[str, list[dict[str, Any]]] = {"English": [], "Malay": [], "Mixed": []}
    for rec in parser_records:
        by_lang[rec["language"]].append(rec)

    table_rows = {}
    for label, rows in [("English", by_lang["English"]), ("Malay", by_lang["Malay"]), ("Mixed", by_lang["Mixed"]), ("All", parser_records)]:
        n = len(rows)
        all5 = sum(1 for r in rows if r["all_five_correct"])
        field_stats = {}
        for f in FIELDS:
            c = sum(1 for r in rows if r["field_scores"][f] == "correct")
            w = sum(1 for r in rows if r["field_scores"][f] == "wrong")
            m = sum(1 for r in rows if r["field_scores"][f] == "missing")
            field_stats[f] = {"correct": c, "wrong": w, "missing": m, "pct": round((c / n) * 100.0, 2) if n else 0.0}
        table_rows[label] = {
            "count": n,
            "all_five_correct": all5,
            "all_five_pct": round((all5 / n) * 100.0, 2) if n else 0.0,
            "fields": field_stats,
        }

    latencies_s = [r["latency_ms"] / 1000.0 for r in parser_records if r["http_status"] == 200]
    median_s = round(statistics.median(latencies_s), 3) if latencies_s else 0.0
    p95_s = round(percentile(latencies_s, 95.0), 3) if latencies_s else 0.0

    prompt_tokens = [
        r["meta"]["prompt_tokens"]
        for r in parser_records
        if isinstance(r.get("meta"), dict) and isinstance(r["meta"].get("prompt_tokens"), int)
    ]
    completion_tokens = [
        r["meta"]["completion_tokens"]
        for r in parser_records
        if isinstance(r.get("meta"), dict) and isinstance(r["meta"].get("completion_tokens"), int)
    ]
    avg_in = round(statistics.mean(prompt_tokens), 1) if prompt_tokens else None
    avg_out = round(statistics.mean(completion_tokens), 1) if completion_tokens else None
    cost_per_1k = None
    if avg_in is not None and avg_out is not None:
        cost_per_1k = round(
            (avg_in * 1000.0 / 1_000_000.0) * input_usd_per_1m
            + (avg_out * 1000.0 / 1_000_000.0) * output_usd_per_1m,
            4,
        )

    providers = {}
    for r in parser_records:
        p = (r.get("meta") or {}).get("provider", "unknown")
        providers[p] = providers.get(p, 0) + 1

    guardrails_passed = sum(1 for g in guardrail_records if g["passed"])
    failures = [r for r in parser_records if not r["all_five_correct"]]

    return {
        "accuracy_by_language": table_rows,
        "median_latency_s": median_s,
        "p95_latency_s": p95_s,
        "avg_prompt_tokens": avg_in,
        "avg_completion_tokens": avg_out,
        "estimated_cost_per_1k_usd": cost_per_1k,
        "pricing_assumed_usd_per_1m": {"input": input_usd_per_1m, "output": output_usd_per_1m},
        "providers_observed": providers,
        "guardrails_passed": guardrails_passed,
        "guardrails_total": len(guardrail_records),
        "failure_count": len(failures),
    }


def main() -> int:
    ap = argparse.ArgumentParser(description="Run FR5.1 parser evaluation against Supabase Edge Function.")
    ap.add_argument("--probe", action="store_true", help="Send a single test sentence to verify deployment and provider.")
    ap.add_argument("--delay-ms", type=int, default=250, help="Delay between requests in milliseconds (default 250).")
    ap.add_argument("--allow-heuristic", action="store_true", help="Continue even if Edge Function falls back to heuristicExtract.")
    ap.add_argument("--input-usd-per-1m", type=float, default=0.30, help="Input token price per 1M tokens in USD (default Gemini 2.5 Flash $0.30).")
    ap.add_argument("--output-usd-per-1m", type=float, default=2.50, help="Output token price per 1M tokens in USD (default Gemini 2.5 Flash $2.50).")
    args = ap.parse_args()

    benchmark = json.loads(BENCHMARK_PATH.read_text(encoding="utf-8"))
    ref_dt = benchmark["metadata"]["reference_datetime"]
    endpoint, anon_key = resolve_supabase_config()
    print(f"Endpoint: {endpoint}")

    probe_item = benchmark["parser_sentences"][0]
    probe_res = call_parser(endpoint, anon_key, probe_item["input"], ref_dt)
    print(f"Probe HTTP {probe_res['http_status']} ({probe_res['latency_ms']} ms)")
    if probe_res["http_status"] != 200:
        print("Probe failed:", probe_res["error"], probe_res["response"], file=sys.stderr)
        return 1

    probe_meta = (probe_res["response"] or {}).get("_meta")
    print("Probe response:", json.dumps(probe_res["response"], ensure_ascii=False))
    if probe_meta is None:
        print("WARNING: Edge Function did not return `_meta`. Redeploy updated supabase/functions/parse-ride-request/index.ts to confirm temperature=0 and capture token usage.")
    elif probe_meta.get("provider") == "heuristic" and not args.allow_heuristic:
        print("ERROR: Edge Function fell back to rule-based `heuristicExtract` (no GEMINI_API_KEY/OPENROUTER_API_KEY configured or LLM error). Configure LLM secret or pass --allow-heuristic.", file=sys.stderr)
        return 2

    if args.probe:
        return 0

    parser_records: list[dict[str, Any]] = []
    for idx, item in enumerate(benchmark["parser_sentences"], start=1):
        res = call_parser(endpoint, anon_key, item["input"], ref_dt)
        resp = res["response"] if isinstance(res["response"], dict) else {}
        scores = {f: score_field(f, item["expected"][f], resp.get(f)) for f in FIELDS}
        all5 = res["http_status"] == 200 and all(v == "correct" for v in scores.values())
        rec = {
            "id": item["id"],
            "language": item["language"],
            "category": item["category"],
            "input": item["input"],
            "expected": item["expected"],
            "http_status": res["http_status"],
            "latency_ms": res["latency_ms"],
            "error": res["error"],
            "got": {f: resp.get(f) for f in FIELDS} if res["http_status"] == 200 else None,
            "missing_fields_got": resp.get("missing_fields"),
            "ambiguous_fields_got": resp.get("ambiguous_fields"),
            "confidence_got": resp.get("confidence"),
            "meta": resp.get("_meta"),
            "field_scores": scores,
            "all_five_correct": all5,
        }
        parser_records.append(rec)
        status_mark = "OK" if all5 else "MISS"
        print(f"[{idx:03d}/105] {item['id']} ({item['language']:7s}) {status_mark} {res['latency_ms']:7.1f} ms")
        if args.delay_ms > 0:
            time.sleep(args.delay_ms / 1000.0)

    guardrail_records: list[dict[str, Any]] = []
    for idx, item in enumerate(benchmark["guardrail_inputs"], start=1):
        res = call_parser(endpoint, anon_key, item["input"], ref_dt)
        passed, reason = evaluate_guardrail(item, res)
        rec = {
            "id": item["id"],
            "type": item["type"],
            "input_length": len(item["input"]),
            "input_preview": item["input"][:120],
            "expected_behavior": item["expected_behavior"],
            "http_status": res["http_status"],
            "latency_ms": res["latency_ms"],
            "response": res["response"],
            "error": res["error"],
            "passed": passed,
            "reason": reason,
        }
        guardrail_records.append(rec)
        print(f"[G{idx:02d}/15] {item['id']} ({item['type']:16s}) {'PASS' if passed else 'FAIL'} {res['latency_ms']:7.1f} ms - {reason}")
        if args.delay_ms > 0:
            time.sleep(args.delay_ms / 1000.0)

    summary = summarize(parser_records, guardrail_records, args.input_usd_per_1m, args.output_usd_per_1m)
    output_doc = {
        "run_timestamp_utc": datetime.now(timezone.utc).isoformat(),
        "reference_datetime": ref_dt,
        "summary": summary,
        "parser_results": parser_records,
        "guardrail_results": guardrail_records,
    }
    RAW_RESULTS_PATH.write_text(json.dumps(output_doc, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"\nSaved raw results to {RAW_RESULTS_PATH}")
    print("\n=== SUMMARY ===")
    print(json.dumps(summary, indent=2))
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
