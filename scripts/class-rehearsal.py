"""Rehearses a class on a copy of ReMoto: many students behind one address, as in a computer room, where the server sees
all of them as one.

    python scripts/class-rehearsal.py --students 30 --scenario h-reflex-m-wave http://localhost:8081/simulator

Each student is a browser of its own (a cookie, so an area): opens the simulator, opens the ready example, and, when the
teacher says so, presses Run on the scenario within --within seconds. A student who is refused reads the message, waits
and tries again. While the simulation runs the browser does what the page does: follows the progress and refreshes the
list. At the end it opens one result. The report says how many were refused, how long the results took and how long the
pages took meanwhile.

It is for a server of yours: an address that is not this machine is refused, unless --my-server is given. Needs only
Python 3.10 or newer.
"""
import argparse
import http.cookiejar
import json
import random
import re
import statistics
import sys
import threading
import time
import urllib.error
import urllib.parse
import urllib.request

FINAL = {"DONE", "FAILED", "CANCELED"}


class Student:
    def __init__(self, base, number):
        self.base, self.number = base, number
        self.cookies = http.cookiejar.CookieJar()
        self.http = urllib.request.build_opener(urllib.request.HTTPCookieProcessor(self.cookies))
        self.pages = []  # (seconds, address) of each request, the progress stream left out
        self.refusals = []
        self.problems = []
        self.result_after = None

    def ask(self, path, form=None):
        """(status, headers, text) of a request, timed."""
        data = None if form is None else urllib.parse.urlencode(form).encode()
        token = next((c.value for c in self.cookies if c.name == "XSRF-TOKEN"), None)
        headers = {"HX-Request": "true", "X-XSRF-TOKEN": token or ""} if form is not None else {}
        start = time.monotonic()
        try:
            with self.http.open(urllib.request.Request(self.base + path, data, headers), timeout=120) as r:
                return r.status, r.headers, r.read().decode("utf-8", "replace")
        except urllib.error.HTTPError as e:
            return e.code, e.headers, e.read().decode("utf-8", "replace")
        except OSError as e:
            return 0, {}, str(e)
        finally:
            self.pages.append((time.monotonic() - start, path))

    def submit(self, path, form):
        """The id of the run the page would open, or None and the message the student reads."""
        status, headers, text = self.ask(path, form)
        opened = re.search(r'"abrir-execucao":\s*"([^"]+)"', headers.get("HX-Trigger") or "")
        if status == 200 and opened:
            return opened[1], None
        said = re.search(r'(?s)class="[^"]*\b(?:erro|error|aviso-erro)\b[^"]*"[^>]*>(.*?)</', text)
        return None, re.sub(r"<[^>]+>|\s+", " ", said[1]).strip() if said else f"HTTP {status}"

    def follow(self, run):
        """The stream of the progress, held open as the page holds it."""
        try:
            with self.http.open(f"{self.base}/api/runs/{run}/events", timeout=3600) as r:
                for _ in r:
                    pass
        except OSError as e:
            self.problems.append(f"progress: {e}")

    def arrive(self):
        try:
            status, _, _ = self.ask("/")
            if status != 200:
                self.problems.append(f"the first page answered {status}")
            _, said = self.submit("/ui/runs/example", {})
            if said:
                self.problems.append(f"the example: {said}")
        except Exception as e:  # who does not arrive does not hold the bell
            self.problems.append(f"{type(e).__name__}: {e}")

    def lesson(self, o, bell):
        self.arrive()
        bell.wait()
        try:
            time.sleep(random.Random(self.number).uniform(0, o.within))
            pressed = time.monotonic()
            while True:
                run, said = self.submit("/ui/runs", {"publicScenarioId": o.scenario})
                if run:
                    break
                self.refusals.append(said)
                if time.monotonic() - pressed > o.patience:
                    self.problems.append("gave up")
                    return
                time.sleep(o.retry)
            threading.Thread(target=self.follow, args=(run,), daemon=True).start()
            refreshed, answered = 0, time.monotonic()
            while True:
                status, _, text = self.ask(f"/api/runs/{run}")
                state = json.loads(text)["run"]["status"] if status == 200 else f"HTTP {status}"
                if state in FINAL:
                    break
                if status == 200:
                    answered = time.monotonic()
                elif time.monotonic() - answered > 60:
                    self.problems.append(f"no answer about the run for 60 s: {state}")
                    return
                if time.monotonic() - refreshed > 5:
                    self.ask("/ui/runs")
                    refreshed = time.monotonic()
                time.sleep(1)
            if state != "DONE":
                self.problems.append(f"the run ended as {state}")
                return
            results = json.loads(text)["results"]
            status, _, _ = self.ask(f"/api/runs/{run}/results/{results[0]}/preview")
            if status != 200:
                self.problems.append(f"the result answered {status}")
            self.result_after = time.monotonic() - pressed
        except Exception as e:  # a student never stops the class
            self.problems.append(f"{type(e).__name__}: {e}")


def at(values, share):
    return sorted(values)[min(len(values) - 1, int(share * len(values)))] if values else float("nan")


def main():
    for stream in (sys.stdout, sys.stderr):
        stream.reconfigure(encoding="utf-8")
    ap = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    ap.add_argument("base", nargs="?", default="http://localhost:8081/simulator")
    ap.add_argument("--students", type=int, default=30)
    ap.add_argument("--scenario", default="h-reflex-m-wave", help="the id of a public scenario")
    ap.add_argument("--within", type=float, default=10, help="seconds in which all of them press Run (default 10)")
    ap.add_argument("--retry", type=float, default=15, help="seconds before a refused student tries again (default 15)")
    ap.add_argument("--patience", type=float, default=3000, help="seconds until a refused student gives up")
    ap.add_argument("--my-server", action="store_true", help="allow an address that is not this machine")
    o = ap.parse_args()
    if urllib.parse.urlsplit(o.base).hostname not in ("localhost", "127.0.0.1", "::1") and not o.my_server:
        sys.exit("this loads the server: use a copy on this machine, or --my-server if the server is yours")
    o.base = o.base.rstrip("/")
    status, _, said = Student(o.base, 0).ask("/")
    if status != 200:
        sys.exit(f"{o.base} does not answer: {status or said}")

    bell = threading.Barrier(o.students)
    students = [Student(o.base, n) for n in range(o.students)]
    threads = [threading.Thread(target=s.lesson, args=(o, bell)) for s in students]
    for t in threads:
        t.start()
    for t in threads:
        t.join()

    done = [s.result_after for s in students if s.result_after is not None]
    pages = [t for s in students for t, _ in s.pages]
    slowest = max(p for s in students for p in s.pages)
    refused = [s for s in students if s.refusals]
    print(f"{o.scenario}: {len(done)} of {o.students} students got the result")
    if done:
        print(f"  after pressing Run: median {statistics.median(done):.0f} s, last {max(done):.0f} s")
    print(f"  refused at least once: {len(refused)}, {sum(len(s.refusals) for s in students)} times in all")
    for said in sorted({m for s in students for m in s.refusals}):
        print(f"    \"{said}\"")
    print(f"  pages: {len(pages)}, median {statistics.median(pages):.2f} s, 95% under {at(pages, 0.95):.2f} s, "
          f"slowest {slowest[0]:.2f} s ({slowest[1]})")
    problems = [f"student {s.number + 1}: {p}" for s in students for p in s.problems]
    for p in problems:
        print("  PROBLEM " + p)
    sys.exit(1 if problems or len(done) < o.students else 0)


if __name__ == "__main__":
    main()
