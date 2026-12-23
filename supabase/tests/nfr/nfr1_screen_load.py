"""NFR1: screen data load times, idle and with 100 concurrent users.

Each main screen is modelled as the queries the app makes to fill it (see the repositories named
below), run one after another, so the time is an upper bound of the app's own loading. Read-only.

    NFR_SESSIONS=... python nfr1_screen_load.py idle  out.csv     # 10 loads of each screen
    NFR_SESSIONS=... python nfr1_screen_load.py load  out.csv     # 100 virtual users for 60 s, kept-alive connections
    NFR_SESSIONS=... python nfr1_screen_load.py load-new-connections out.csv   # same, a new connection per query
"""
import csv, datetime as dt, os, random, statistics, sys, threading, time

sys.path.insert(0, os.path.dirname(__file__))
from supa import Connection, call, sessions  # noqa: E402

S = sessions()
USERS = [S["commuter"], S["other"], S["staff"]]
NOW = lambda: dt.datetime.now(dt.timezone.utc).strftime("%Y-%m-%dT%H:%M:%SZ")  # noqa: E731


def sample_ids(user):
    """An open offer for Offer details and one of the user's bookings for Ticket, when they exist."""
    _, offers, _ = call("GET", f"/rest/v1/trip_offers?select=trip_offer_id,driver_id&status=eq.open&limit=1", token=user["token"])
    _, bookings, _ = call("GET", f"/rest/v1/bookings?select=booking_id,trip_offer_id&passenger_id=eq.{user['uid']}&limit=1",
                          token=user["token"])
    return (offers or [None])[0], (bookings or [None])[0]


def screens(user, offer, booking):
    me = user["uid"]
    s = {
        # CoordinationRepository.load: bookings, trips, own offers, own requests.
        "Home": [("GET", f"/rest/v1/users?select=*&usersId=eq.{me}"), ("GET", "/rest/v1/bookings?select=*"),
                 ("GET", "/rest/v1/trips?select=*"), ("GET", f"/rest/v1/trip_offers?select=*&driver_id=eq.{me}"),
                 ("GET", f"/rest/v1/ride_requests?select=*&user_id=eq.{me}")],
        # RideRepository feed: open offers from now, then the drivers' public profiles.
        "Available Rides": [("GET", f"/rest/v1/trip_offers?select=*&status=eq.open&departure_time=gte.{NOW()}&order=departure_time&limit=50"),
                            ("GET", "/rest/v1/public_profiles?select=*&limit=50")],
        # ProfileRepository and RatingsRepository.
        "Profile": [("GET", f"/rest/v1/users?select=*&usersId=eq.{me}"), ("GET", "/rest/v1/user_impact_stats?select=*"),
                    ("GET", f"/rest/v1/ratings?select=*&reviewee_id=eq.{me}")],
        # ImpactRepository: personal stats, ledger, leaderboards, campus summary.
        "Carbon Footprint": [("GET", "/rest/v1/user_impact_stats?select=*"), ("GET", "/rest/v1/trip_impact_credits?select=*"),
                             ("POST", "/rest/v1/rpc/community_impact_leaderboards"), ("POST", "/rest/v1/rpc/campus_impact_summary")],
    }
    if offer:
        s["Offer details"] = [("GET", f"/rest/v1/trip_offers?select=*&trip_offer_id=eq.{offer['trip_offer_id']}"),
                              ("GET", f"/rest/v1/public_profiles?select=*&user_id=eq.{offer['driver_id']}"),
                              ("POST", "/rest/v1/rpc/max_cost_per_seat")]
    if booking:
        s["Ticket"] = [("GET", f"/rest/v1/bookings?select=*&booking_id=eq.{booking['booking_id']}"),
                       ("GET", f"/rest/v1/trip_offers?select=*&trip_offer_id=eq.{booking['trip_offer_id']}"),
                       ("POST", "/rest/v1/rpc/my_start_code")]
    return s


def load_screen(user, calls, conn=None):
    start, ok = time.perf_counter(), True
    for method, path in calls:
        body = {} if method == "POST" else None
        if conn:
            st, _ = conn.call(method, path.replace(" ", "%20"), body, token=user["token"])
        else:
            st, _, _ = call(method, path, body=body, token=user["token"], timeout=20)
        ok = ok and 200 <= st < 300
    return time.perf_counter() - start, ok


def pct(values, p):
    v = sorted(values)
    return v[min(len(v) - 1, max(0, int(round(p * len(v) + 0.5)) - 1))]


mode, out = sys.argv[1], sys.argv[2]
plans = []
for u in USERS:
    offer, booking = sample_ids(u)
    plans.append((u, screens(u, offer, booking)))
rows = []

if mode == "idle":
    user, plan = plans[0]
    for name, calls in plan.items():
        for run in range(1, 11):
            seconds, ok = load_screen(user, calls)
            rows.append([name, run, f"{seconds:.3f}", "OK" if ok else "ERROR"])
else:
    stop_at, lock = time.time() + 60, threading.Lock()

    # "load": each virtual user keeps one HTTPS connection open, as the app does (default).
    # "load-new-connections": a new connection for every query, the harsher first run.
    reuse = mode == "load"

    def virtual_user(n):
        user, plan = plans[n % len(plans)]
        names = list(plan)
        time.sleep(n * 0.05)  # 100 users join over 5 seconds
        conn = Connection() if reuse else None
        while time.time() < stop_at:
            name = random.choice(names)
            seconds, ok = load_screen(user, plan[name], conn)
            with lock:
                rows.append([name, n, f"{seconds:.3f}", "OK" if ok else "ERROR"])
            time.sleep(random.uniform(0.5, 1.5))  # think time between screens

    threads = [threading.Thread(target=virtual_user, args=(i,)) for i in range(100)]
    for t in threads:
        t.start()
    for t in threads:
        t.join()

with open(out, "w", newline="", encoding="utf-8") as f:
    w = csv.writer(f, quoting=csv.QUOTE_ALL)
    w.writerow(["Screen", "Run" if mode == "idle" else "VirtualUser", "Seconds", "Outcome"])
    w.writerows(rows)

print(f"mode {mode}: {len(rows)} screen loads, {sum(r[3] != 'OK' for r in rows)} with an error")
for name in dict.fromkeys(r[0] for r in rows):
    t = [float(r[2]) for r in rows if r[0] == name]
    print(f"  {name:17} n={len(t):4}  median {statistics.median(t):.2f} s  p95 {pct(t, .95):.2f} s  worst {max(t):.2f} s")
alls = [float(r[2]) for r in rows]
print(f"  {'ALL':17} n={len(alls):4}  median {statistics.median(alls):.2f} s  p95 {pct(alls, .95):.2f} s  "
      f"error rate {100 * sum(r[3] != 'OK' for r in rows) / len(rows):.2f}%")
