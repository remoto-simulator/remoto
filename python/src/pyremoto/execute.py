"""Running a scenario: locally, with the command-line runner, or on a ReMoto server, through its API.

Both give the same result for the same scenario, seed and engine version, and both end in a
:class:`~pyremoto.run.Run`.
"""

from __future__ import annotations

import os
import shutil
import subprocess
import tempfile
import time
from pathlib import Path
from typing import Any, Callable

from .run import Run
from .scenario import Scenario

__all__ = ["run_local", "Client", "RunFailed"]


class RunFailed(RuntimeError):
    """The simulation ended without results (failed or canceled)."""


# ---------------------------------------------------------------------------- local


def run_local(scenario: Scenario | str | Path, out: str | Path | None = None, *,
              duration_ms: float | None = None, seed: int | None = None, threads: int | None = None,
              jar: str | Path | None = None, java: str | Path | None = None) -> Run:
    """Runs a scenario with ``remoto run`` and returns the run.

    ``jar`` is ``remoto-cli.jar`` (``mvnw -pl remoto-cli -am package`` builds it in
    ``remoto-cli/target``); without it, the environment variable ``REMOTO_JAR`` is used, then
    ``remoto-cli/target/remoto-cli.jar`` under the current folder. ``java`` must be Java 25 or
    newer; without it, ``REMOTO_JAVA``, then ``JAVA_HOME``, then ``java`` on the PATH.
    ``duration_ms``, ``seed`` and ``threads`` override the scenario without changing the file;
    the number of threads never changes the result.
    """
    jar_path = _find_jar(jar)
    java_exe = _find_java(java)
    out_dir = Path(out) if out is not None else Path(tempfile.mkdtemp(prefix="remoto-run-"))
    with tempfile.TemporaryDirectory(prefix="remoto-scenario-") as tmp:
        if isinstance(scenario, Scenario):
            scenario_file = scenario.save(Path(tmp) / "scenario.json")
        else:
            scenario_file = Path(scenario)
        cmd = [str(java_exe), "-jar", str(jar_path), "run", str(scenario_file), "-o", str(out_dir)]
        if duration_ms is not None:
            cmd.append(f"--duration-ms={duration_ms}")
        if seed is not None:
            cmd.append(f"--seed={seed}")
        if threads is not None:
            cmd.append(f"--threads={threads}")
        done = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if done.returncode != 0:
        raise RunFailed(f"remoto run exited with {done.returncode}:\n{done.stderr or done.stdout}")
    run = Run(out_dir)
    if run.status != "DONE":
        raise RunFailed(f"the run ended as {run.status}: {run.manifest.get('error')}")
    return run


def _find_jar(jar: str | Path | None) -> Path:
    for candidate in (jar, os.environ.get("REMOTO_JAR"), Path("remoto-cli/target/remoto-cli.jar")):
        if candidate and Path(candidate).is_file():
            return Path(candidate)
    raise FileNotFoundError(
        "remoto-cli.jar not found: pass jar=..., set REMOTO_JAR, or build it with "
        "'mvnw -pl remoto-cli -am package' from the root of the ReMoto repository")


def _find_java(java: str | Path | None) -> Path:
    candidates = [java, os.environ.get("REMOTO_JAVA")]
    home = os.environ.get("JAVA_HOME")
    if home:
        candidates += [Path(home) / "bin" / "java.exe", Path(home) / "bin" / "java"]
    for candidate in candidates:
        if candidate and Path(candidate).is_file():
            return Path(candidate)
    found = shutil.which("java")
    if found:
        return Path(found)
    raise FileNotFoundError("Java not found: pass java=..., or set REMOTO_JAVA or JAVA_HOME (Java 25 or newer)")


# ---------------------------------------------------------------------------- server


class Client:
    """A ReMoto server, through its REST API.

    ``base_url`` is the address of the simulator, ending in ``/simulator`` (the OpenAPI
    description is at ``<base_url>/v3/api-docs``). The server keeps scenarios and runs in an area
    tied to a cookie, which this client keeps for as long as it lives: there are no accounts.

    >>> client = Client("http://localhost:8081/simulator")
    >>> run = client.run(public_scenario_id="remoto-17-default-soleus-contraction")
    """

    TERMINAL = {"DONE", "FAILED", "CANCELED"}

    def __init__(self, base_url: str, *, session: Any = None, timeout: float = 60):
        import requests  # only the client needs it

        self.base_url = base_url.rstrip("/")
        self.session = session or requests.Session()
        self.timeout = timeout
        self._area: dict | None = None

    # ---------------------------------------------------------------- scenarios

    def public_scenarios(self) -> list[dict]:
        """Every public scenario, in full (a few megabytes)."""
        return self._get("/api/scenarios/public").json()

    def public_scenario(self, scenario_id: str) -> Scenario:
        return Scenario(self._get(f"/api/scenarios/public/{scenario_id}").json())

    def scenarios(self) -> list[dict]:
        """The scenarios of this client's area."""
        return self._get("/api/scenarios").json()

    def save_scenario(self, scenario: Scenario) -> str:
        """Stores a scenario in the area and returns its id."""
        data = dict(scenario.data)
        data.pop("id", None)
        return self._send("POST", "/api/scenarios", json=data).json()["id"]

    # ---------------------------------------------------------------- runs

    def submit(self, scenario: Scenario | None = None, *, scenario_id: str | None = None,
               public_scenario_id: str | None = None) -> str:
        """Submits a simulation and returns the id of the run, without waiting for it."""
        given = [x is not None for x in (scenario, scenario_id, public_scenario_id)]
        if sum(given) != 1:
            raise ValueError("give exactly one of scenario, scenario_id and public_scenario_id")
        body: dict[str, Any] = {}
        if scenario is not None:
            body["scenario"] = scenario.data
        elif scenario_id is not None:
            body["scenarioId"] = scenario_id
        else:
            body["publicScenarioId"] = public_scenario_id
        return self._send("POST", "/api/runs", json=body).json()["runId"]

    def status(self, run_id: str) -> dict:
        """The manifest of the run, its progress (0 to 1, while it runs) and its place in the queue."""
        return self._get(f"/api/runs/{run_id}").json()

    def wait(self, run_id: str, *, poll_s: float = 1.0, timeout_s: float | None = None,
             progress: Callable[[float | None], None] | None = None) -> dict:
        """Waits until the run is done, failed or canceled, and returns its manifest."""
        start = time.monotonic()
        while True:
            view = self.status(run_id)
            manifest = view["run"]
            if progress is not None:
                progress(view.get("progress"))
            if manifest["status"] in self.TERMINAL:
                return manifest
            if timeout_s is not None and time.monotonic() - start > timeout_s:
                raise TimeoutError(f"run {run_id} still {manifest['status']} after {timeout_s} s")
            time.sleep(poll_s)

    def download(self, run_id: str, path: str | Path | None = None) -> Run:
        """Downloads the whole run (manifest, scenario and results) as a .zip and opens it."""
        path = Path(path) if path is not None else Path(tempfile.mkdtemp(prefix="remoto-")) / f"{run_id}.zip"
        response = self._get(f"/api/runs/{run_id}/export.zip", stream=True)
        with open(path, "wb") as f:
            for chunk in response.iter_content(1 << 16):
                f.write(chunk)
        return Run(path)

    def run(self, scenario: Scenario | None = None, *, scenario_id: str | None = None,
            public_scenario_id: str | None = None, path: str | Path | None = None,
            poll_s: float = 1.0, timeout_s: float | None = None,
            progress: Callable[[float | None], None] | None = None) -> Run:
        """Submits, waits and downloads: the run, ready to read."""
        run_id = self.submit(scenario, scenario_id=scenario_id, public_scenario_id=public_scenario_id)
        manifest = self.wait(run_id, poll_s=poll_s, timeout_s=timeout_s, progress=progress)
        if manifest["status"] != "DONE":
            raise RunFailed(f"run {run_id} ended as {manifest['status']}: {manifest.get('error')}")
        return self.download(run_id, path)

    # ---------------------------------------------------------------- HTTP

    def area(self) -> dict:
        """The area of this client (id and space used); the first call creates it."""
        if self._area is None:
            self._area = self._get("/api/me").json()
        return self._area

    def _get(self, path: str, **kw: Any):
        response = self.session.get(self.base_url + path, timeout=self.timeout, **kw)
        _raise_for_problem(response)
        return response

    def _send(self, method: str, path: str, **kw: Any):
        self.area()  # the cookies of the area and of the CSRF token come with the first answer
        token = self.session.cookies.get("XSRF-TOKEN")
        headers = {"X-XSRF-TOKEN": token} if token else {}
        response = self.session.request(method, self.base_url + path, headers=headers,
                                        timeout=self.timeout, **kw)
        _raise_for_problem(response)
        return response


def _raise_for_problem(response) -> None:
    """Raises with the server's own explanation (RFC 9457) when there is one."""
    if response.status_code < 400:
        return
    detail = ""
    if "json" in response.headers.get("Content-Type", ""):
        try:
            problem = response.json()
            detail = problem.get("detail") or problem.get("title") or problem.get("error") or ""
        except ValueError:
            pass
    # an answer with no explanation still says what the status is ("403 Forbidden")
    detail = detail or response.reason or ""
    raise RuntimeError(f"{response.request.method} {response.url}: {response.status_code} {detail}".rstrip())
