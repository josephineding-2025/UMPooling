"""NFR1: time from a passenger posting a ride request to the matching driver's phone showing the push.

The driver is an emulator signed in to the app (its session is "driver" in NFR_SESSIONS); the passenger
posts through the REST API exactly as the app does. The test gives the driver a temporary saved route
(Faculty of Law to KK4 at 05:47 tomorrow, chosen so no real driver matches) and removes it afterwards.
Each request is cancelled once its push has arrived.

    NFR_SESSIONS=... ADB=path/to/adb DEVICE=emulator-5556 [RUNS=20] python nfr1_notification_latency.py out.csv
"""
import csv, datetime as dt, os, statistics, subprocess, sys, time

sys.path.insert(0, os.path.dirname(__file__))
from supa import call, sessions  # noqa: E402

S = sessions()
DRIVER, PASSENGER = S["driver"], S["passenger"]
ADB, DEVICE, RUNS = os.environ["ADB"], os.environ["DEVICE"], int(os.environ.get("RUNS", "20"))
PKG = "com.fopgang.umpooling"
LAW, KK4 = (101.646, 3.1218), (101.65, 3.1255)
MYT = dt.timezone(dt.timedelta(hours=8))


def point(lng_lat):
    return f"SRID=4326;POINT({lng_lat[0]} {lng_lat[1]})"


def app_notifications():
    out = subprocess.run([ADB, "-s", DEVICE, "shell", "cmd", "notification", "list"],
                         capture_output=True, text=True).stdout
    return {line.strip() for line in out.splitlines() if f"|{PKG}|" in line}


when = dt.datetime.combine(dt.date.today() + dt.timedelta(days=1), dt.time(5, 47), MYT)
st, route, _ = call("POST", "/rest/v1/saved_routes", {
    "user_id": DRIVER["uid"], "origin_geo": point(LAW), "destination_geo": point(KK4),
    "origin_zone": "Faculty of Law", "destination_zone": "KK4 (NFR test)", "preferred_time": "05:47:00"},
    token=DRIVER["token"], headers={"Prefer": "return=representation"})
if st not in (200, 201):
    raise SystemExit(f"could not create the driver's test route: {st} {route}")
route_id = route[0]["route_id"]

rows = []
try:
    for run in range(1, RUNS + 1):
        before = app_notifications()
        sent_at = dt.datetime.now(MYT)
        start = time.perf_counter()
        st, req, _ = call("POST", "/rest/v1/ride_requests", {
            "user_id": PASSENGER["uid"], "pickup_geo": point(LAW), "destination_geo": point(KK4),
            "preferred_time": when.isoformat(), "requested_seats": 1},
            token=PASSENGER["token"], headers={"Prefer": "return=representation"})
        if st not in (200, 201):
            raise SystemExit(f"run {run}: request insert failed: {st} {req}")
        latency, outcome = None, "TIMEOUT"
        while time.perf_counter() - start < 15:
            if app_notifications() - before:
                latency, outcome = time.perf_counter() - start, "DELIVERED"
                break
            time.sleep(0.05)
        rows.append([run, sent_at.isoformat(timespec="milliseconds"),
                     (sent_at + dt.timedelta(seconds=latency)).isoformat(timespec="milliseconds") if latency else "",
                     f"{latency:.2f}" if latency else "", "Wi-Fi (host), emulator", outcome,
                     "push shown in the Android notification list"])
        print(f"run {run:2}: {outcome} {latency and round(latency, 2)} s", flush=True)
        call("PATCH", f"/rest/v1/ride_requests?request_id=eq.{req[0]['request_id']}", {"status": "cancelled"},
             token=PASSENGER["token"])
        time.sleep(2)
finally:
    call("DELETE", f"/rest/v1/saved_routes?route_id=eq.{route_id}", token=DRIVER["token"])

with open(sys.argv[1], "w", newline="", encoding="utf-8") as f:
    w = csv.writer(f, quoting=csv.QUOTE_ALL)
    w.writerow(["Run", "RequestTimestamp", "ArrivalTimestamp", "LatencySeconds", "Network", "Outcome", "Notes"])
    w.writerows(rows)

lat = sorted(float(r[3]) for r in rows if r[3])
if lat:
    p95 = lat[min(len(lat) - 1, int(round(0.95 * len(lat) + 0.5)) - 1)]
    print(f"delivered {len(lat)}/{len(rows)}; median {statistics.median(lat):.2f} s, p95 {p95:.2f} s, worst {lat[-1]:.2f} s")
