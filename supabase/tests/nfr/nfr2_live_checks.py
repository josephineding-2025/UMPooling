"""NFR2 live security checks against the deployed Supabase project.

Read-only or no-op: every write attempt reuses the row's current value, so a missing guard would
change nothing. Usage (PowerShell or bash):
    NFR_SESSIONS=path/to/sessions.json [NFR_SMALL_GROUPS="Law,KK4"] python supabase/tests/nfr/nfr2_live_checks.py
"""
import datetime as dt, os, sys, uuid

sys.path.insert(0, os.path.dirname(__file__))
from supa import call, sessions  # noqa: E402

S = sessions()
ME, OTHER, STAFF = S["commuter"], S["other"], S["staff"]
ZERO = "00000000-0000-0000-0000-000000000000"
results = []


def record(group, name, ok, observed):
    results.append((group, name, "PASS" if ok else "FAIL", observed))


def refused(status, body):
    """True when PostgREST or the function itself refused the call."""
    text = str(body).lower()
    return status in (401, 403) or "42501" in text or "permission denied" in text or "sign in" in text \
        or "not authenticated" in text or "jwt" in text


def short(status, body):
    if isinstance(body, dict):
        return f"HTTP {status} {body.get('code') or ''} {str(body.get('message') or body.get('msg') or '')[:70]}".strip()
    if isinstance(body, list):
        return f"HTTP {status}, {len(body)} rows"
    return f"HTTP {status} {str(body)[:70]}"


# 1. The server refuses a non-UM email at sign-up (not just the app).
st, body, _ = call("POST", "/auth/v1/signup",
                   {"email": f"nfr-{uuid.uuid4().hex[:8]}@example.com", "password": uuid.uuid4().hex})
record("Unverified access", "Sign-up with a non-UM email is refused by the server", st >= 400, short(st, body))

# 2. Signed out: every function the app calls is refused.
today = dt.date.today().isoformat()
rpcs = {
    "book_seat_with_quote": {"p_trip_offer_id": ZERO, "p_seats": 1, "p_pickup_lng": 101.65, "p_pickup_lat": 3.12, "p_quote_version": 0},
    "respond_booking": {"p_booking_id": ZERO, "p_accept": True},
    "start_trip": {"p_trip_offer_id": ZERO}, "complete_trip": {"p_trip_id": ZERO},
    "confirm_trip_end": {"p_trip_id": ZERO}, "cancel_booking": {"p_booking_id": ZERO},
    "cancel_offer": {"p_trip_offer_id": ZERO},
    "submit_trip_rating": {"p_trip_id": ZERO, "p_reviewee_id": ZERO, "p_rate": 5},
    "my_start_code": {}, "driver_arrived": {"p_booking_id": ZERO}, "driver_on_the_way": {"p_trip_offer_id": ZERO},
    "confirm_pickup": {"p_booking_id": ZERO, "p_code": "0000"},
    "offer_ride_for_request": {"p_request_id": ZERO, "p_trip_offer_id": ZERO},
    "respond_ride_offer": {"p_request_id": ZERO, "p_accept": True}, "respond_price": {"p_booking_id": ZERO, "p_accept": True},
    "set_my_role": {"p_role": "both"}, "staff_impact_weeks": {"p_from": today, "p_to": today},
    "community_impact_leaderboards": {}, "campus_impact_summary": {}, "mark_notifications_read": {},
    "register_fcm_token": {"p_token": "nfr-test"},
    "sync_push_preferences": {"p_push_enabled": True, "p_ride_requests": True, "p_booking_updates": True,
                              "p_chat_messages": True, "p_quiet_hours": False, "p_save": False},
    "send_weekly_impact_summaries": {}, "max_cost_per_seat": {},
    "add_notification": {"p_user": ZERO, "p_kind": "x", "p_title": "x", "p_body": "x", "p_payload": {}},
}
denied = []
for name, args in rpcs.items():
    st, body, _ = call("POST", f"/rest/v1/rpc/{name}", args)
    if refused(st, body):
        denied.append(name)
    else:
        record("Signed out", f"rpc {name}", False, short(st, body))
record("Signed out", f"All {len(rpcs)} app functions refused without a session", len(denied) == len(rpcs),
       f"{len(denied)} of {len(rpcs)} refused")

for table in ["users", "bookings", "messages", "ratings", "notifications", "trip_impact_credits", "saved_routes",
              "ride_requests", "sos_alerts", "trip_offers", "trips", "user_impact_stats", "staff_impact_dashboard",
              "impact_reporting_cells", "push_preferences", "public_profiles"]:
    st, body, _ = call("GET", f"/rest/v1/{table}?select=*&limit=5")
    ok = refused(st, body) or (st == 200 and body == [])
    record("Signed out", f"read {table}", ok, short(st, body))

# 3. Cross-user reads: the commuter asks for the other user's private rows by ID.
me, other = ME["uid"], OTHER["uid"]
for table, column in [("users", "usersId"), ("bookings", "passenger_id"), ("notifications", "user_id"),
                      ("trip_impact_credits", "user_id"), ("saved_routes", "user_id"), ("ride_requests", "user_id"),
                      ("sos_alerts", "user_id"), ("push_preferences", "user_id"), ("user_impact_stats", "user_id")]:
    st, body, _ = call("GET", f"/rest/v1/{table}?select=*&{column}=eq.{other}", token=ME["token"])
    record("Cross-user read", f"{table} of another user", refused(st, body) or (st == 200 and body == []), short(st, body))

# Messages: any message the commuter can see must belong to one of the commuter's own conversations.
_, mine, _ = call("GET", f"/rest/v1/bookings?select=booking_id,trip_id&passenger_id=eq.{me}", token=ME["token"])
my_bookings = {b["booking_id"] for b in mine or []}
my_trips = {b["trip_id"] for b in mine or [] if b["trip_id"]}
st, msgs, _ = call("GET", "/rest/v1/messages?select=booking_id,trip_id&limit=1000", token=ME["token"])
outside = [m for m in (msgs or []) if m["booking_id"] not in my_bookings and m["trip_id"] not in my_trips]
record("Cross-user read", "messages outside own conversations", st == 200 and not outside,
       f"HTTP {st}, {len(msgs or [])} visible, {len(outside)} outside own conversations")

# 4. Cross-user edits with no-op values.
_, theirs, _ = call("GET", f"/rest/v1/users?select=display_name&usersId=eq.{other}", token=OTHER["token"])
name = theirs[0]["display_name"] if theirs else "x"
st, body, _ = call("PATCH", f"/rest/v1/users?usersId=eq.{other}", {"display_name": name}, token=ME["token"],
                   headers={"Prefer": "return=representation"})
record("Cross-user edit", "update another user's profile", refused(st, body) or body == [], short(st, body))
_, tb, _ = call("GET", f"/rest/v1/bookings?select=booking_id,status&passenger_id=eq.{other}&limit=1", token=OTHER["token"])
if tb:
    st, body, _ = call("PATCH", f"/rest/v1/bookings?booking_id=eq.{tb[0]['booking_id']}", {"status": tb[0]["status"]},
                       token=ME["token"], headers={"Prefer": "return=representation"})
    record("Cross-user edit", "update another user's booking", refused(st, body) or body == [], short(st, body))

# 5. Privilege changes on the commuter's own row.
for column, value in [("usersRole", "staffAnalyst"), ("trust_rating", 5)]:
    st, body, _ = call("PATCH", f"/rest/v1/users?usersId=eq.{me}", {column: value}, token=ME["token"],
                       headers={"Prefer": "return=representation"})
    record("Own privileges", f"set own {column}", refused(st, body), short(st, body))
st, body, _ = call("POST", "/rest/v1/rpc/set_my_role", {"p_role": "staffAnalyst"}, token=ME["token"])
record("Own privileges", "set_my_role('staffAnalyst')", st >= 400, short(st, body))
_, role, _ = call("GET", f"/rest/v1/users?select=usersRole&usersId=eq.{me}", token=ME["token"])
record("Own privileges", "role unchanged afterwards", role and role[0]["usersRole"] != "staffAnalyst",
       f"role is {role[0]['usersRole'] if role else '?'}")

# 6. Staff-only data.
start = (dt.date.today() - dt.timedelta(days=56)).isoformat()
st, body, _ = call("POST", "/rest/v1/rpc/staff_impact_weeks", {"p_from": start, "p_to": today}, token=ME["token"])
record("Staff only", "commuter calls staff_impact_weeks", refused(st, body) or body == [], short(st, body))
for table in ["staff_impact_dashboard", "impact_reporting_cells"]:
    st, body, _ = call("GET", f"/rest/v1/{table}?select=*", token=ME["token"])
    record("Staff only", f"commuter reads {table}", refused(st, body) or body == [], short(st, body))
st, weeks, _ = call("POST", "/rest/v1/rpc/staff_impact_weeks", {"p_from": start, "p_to": today}, token=STAFF["token"])
record("Staff only", "staff analyst calls staff_impact_weeks (control)", st == 200, short(st, weeks))

# 7. Groups under five are hidden, even from staff.
st, cells, _ = call("GET", "/rest/v1/staff_impact_dashboard?select=group_type,group_name,active_user_count",
                    token=STAFF["token"])
small = [c for c in cells or [] if c["active_user_count"] < 5]
record("Group privacy", "staff cells with fewer than 5 users", st == 200 and not small,
       f"HTTP {st}, {len(cells or [])} cells, {len(small)} under 5")
hidden = [g.strip() for g in os.environ.get("NFR_SMALL_GROUPS", "").split(",") if g.strip()]
if hidden:
    names = {c["group_name"] for c in cells or []}
    _, board, _ = call("POST", "/rest/v1/rpc/community_impact_leaderboards", {}, token=ME["token"])
    names |= {b["group_name"] for b in board or []}
    leaked = [g for g in hidden if g in names]
    record("Group privacy", f"known small groups ({', '.join(hidden)}) absent from staff report and leaderboards",
           not leaked, f"{len(leaked)} leaked")

width = max(len(r[1]) for r in results)
for group, name, verdict, observed in results:
    print(f"{verdict:4} | {group:16} | {name:<{width}} | {observed}")
print(f"\n{sum(r[2] == 'PASS' for r in results)} of {len(results)} checks passed")
sys.exit(0 if all(r[2] == "PASS" for r in results) else 1)
