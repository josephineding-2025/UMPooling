"""Minimal Supabase REST client for the NFR scripts.

The project URL and anon key come from local.properties (git-ignored). User sessions come from a
JSON file given in NFR_SESSIONS, shaped {"commuter": {"token": ..., "uid": ...}, "other": {...},
"staff": {...}}. Nothing here prints keys, tokens, emails or user IDs.
"""
import json, os, time, urllib.error, urllib.request

ROOT = os.path.abspath(os.path.join(os.path.dirname(__file__), "..", "..", ".."))


def _props():
    values = {}
    with open(os.path.join(ROOT, "local.properties"), encoding="utf-8") as f:
        for line in f:
            if "=" in line and not line.lstrip().startswith("#"):
                key, value = line.split("=", 1)
                values[key.strip()] = value.strip()
    return values


_P = _props()
URL = _P["SUPABASE_URL"].rstrip("/")
ANON = _P["SUPABASE_ANON_KEY"]


def sessions():
    with open(os.environ["NFR_SESSIONS"], encoding="utf-8") as f:
        return json.load(f)


class Connection:
    """One kept-alive HTTPS connection, like the app's single HTTP client. Reconnects after a failure."""

    def __init__(self, timeout=20):
        import http.client, urllib.parse
        self._host = urllib.parse.urlparse(URL).hostname
        self._new = lambda: http.client.HTTPSConnection(self._host, timeout=timeout)
        self._conn = self._new()

    def call(self, method, path, body=None, token=None):
        h = {"apikey": ANON, "Content-Type": "application/json", "Authorization": "Bearer " + (token or ANON)}
        data = json.dumps(body).encode() if body is not None else None
        start = time.perf_counter()
        for attempt in (1, 2):  # a server-closed idle connection is retried once on a fresh one
            try:
                self._conn.request(method, path, body=data, headers=h)
                r = self._conn.getresponse()
                r.read()
                return r.status, time.perf_counter() - start
            except Exception:
                self._conn.close()
                self._conn = self._new()
                if attempt == 2:
                    return 0, time.perf_counter() - start


def call(method, path, body=None, token=None, headers=None, timeout=30):
    """Returns (status, parsed body, seconds). Network errors return status 0."""
    h = {"apikey": ANON, "Content-Type": "application/json", "Authorization": "Bearer " + (token or ANON)}
    h.update(headers or {})
    data = json.dumps(body).encode() if body is not None else None
    req = urllib.request.Request(URL + path, data=data, method=method, headers=h)
    start = time.perf_counter()
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            raw, status = r.read(), r.status
    except urllib.error.HTTPError as e:
        raw, status = e.read(), e.code
    except Exception as e:  # timeouts, resets
        return 0, str(e), time.perf_counter() - start
    elapsed = time.perf_counter() - start
    try:
        parsed = json.loads(raw) if raw else None
    except ValueError:
        parsed = raw.decode(errors="replace")
    return status, parsed, elapsed
