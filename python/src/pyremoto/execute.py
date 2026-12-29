"""Running a scenario: locally, with the command-line runner, or on a ReMoto server, through its API.

Both give the same result for the same scenario, seed and engine version, and both end in a
:class:`~pyremoto.run.Run`.
"""

from __future__ import annotations

import os
import re
import shutil
import subprocess
import tempfile
import time
import warnings
from functools import lru_cache
from pathlib import Path
from typing import Any, Callable, Iterable

from .bundled import bundled_jar
from .output_names import check_measures, file_measure, groups_without
from .run import Run
from .scenario import Scenario, scenario_file

__all__ = ["run_local", "Client", "RunFailed"]


class RunFailed(RuntimeError):
    """The simulation ended without results (failed or canceled)."""


#: What the runner says of a scenario with the current of ``Scenario._runs_the_original_calcium`` (``CalciumCheck``, in Java);
#: the server says nothing, so the client does.
_ORIGINAL_CALCIUM = (
    "the persistent calcium current is on (gammaCa above 0) by the rule of the original program, and the result depends on "
    'the integration step. For the current of the article, write "persistentCalcium": "sustained" in the settings of the '
    "scenario.")


def _pass_warnings(stderr: str) -> None:
    """The warnings of the runner, which go with its messages of progress, as warnings of Python to who called."""
    for line in stderr.splitlines():
        if line.startswith("warning: "):
            warnings.warn(line.removeprefix("warning: "), RuntimeWarning, stacklevel=3)


# ---------------------------------------------------------------------------- local


def run_local(scenario: Scenario | str | Path, out: str | Path | None = None, *,
              duration_ms: float | None = None, seed: int | None = None, threads: int | None = None,
              without: str | Iterable[str] | None = None,
              jar: str | Path | None = None, java: str | Path | None = None) -> Run:
    """Runs a scenario with ``remoto run`` and returns the run.

    ``scenario`` is a :class:`Scenario`, the path of a file, or the id of a public scenario.
    ``jar`` is the runner, ``remoto-cli.jar``; without it, the environment variable ``REMOTO_JAR`` is
    used, then ``remoto-cli/target/remoto-cli.jar`` under the current folder, where
    ``mvnw -pl remoto-cli -am package`` builds it, and then the one that came with the package.
    ``java`` must be Java 25 or newer; without it, ``REMOTO_JAVA``, then ``JAVA_HOME``, then ``java`` on
    the PATH, and then the one of the package ``jdk4py``. An older one in the last two places is passed over.
    ``duration_ms``, ``seed`` and ``threads`` override the scenario without changing the file;
    the number of threads never changes the result.

    ``without`` leaves groups of outputs out of the results, one name or several: ``"force"`` (the forces, the muscle,
    the tendon, the receptors and the joint), ``"emg"`` and ``"membrane"`` (the signals of the marked neurons).
    Everything is computed anyway, and what is saved is the same as in the complete run.
    """
    left_out = groups_without(without)
    scenario_path = None if isinstance(scenario, Scenario) else scenario_file(scenario)
    jar_path = _find_jar(jar)
    java_exe = _find_java(java)
    out_dir = Path(out) if out is not None else Path(tempfile.mkdtemp(prefix="remoto-run-"))
    with tempfile.TemporaryDirectory(prefix="remoto-scenario-") as tmp:
        if scenario_path is None:
            scenario_path = scenario.save(Path(tmp) / "scenario.json")
        cmd = [str(java_exe), "-jar", str(jar_path), "run", str(scenario_path), "-o", str(out_dir)]
        if duration_ms is not None:
            cmd.append(f"--duration-ms={duration_ms}")
        if seed is not None:
            cmd.append(f"--seed={seed}")
        if threads is not None:
            cmd.append(f"--threads={threads}")
        if left_out:
            cmd.append(f"--without={','.join(left_out)}")
        done = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
    if done.returncode != 0:
        raise RunFailed(f"remoto run exited with {done.returncode}:\n{done.stderr or done.stdout}")
    _pass_warnings(done.stderr)
    run = Run(out_dir)
    if run.status != "DONE":
        raise RunFailed(f"the run ended as {run.status}: {run.manifest.get('error')}")
    return run


def _find_jar(jar: str | Path | None) -> Path:
    # one that was asked for and is not there is an error: another one could be of another version of the engine
    for candidate, where in ((jar, "jar"), (os.environ.get("REMOTO_JAR"), "REMOTO_JAR")):
        if candidate:
            if Path(candidate).is_file():
                return Path(candidate)
            raise FileNotFoundError(f"remoto-cli.jar not found: {where} is {candidate}, and there is no such file")
    built = Path("remoto-cli/target/remoto-cli.jar")
    found = built if built.is_file() else bundled_jar()
    if found:
        return found
    raise FileNotFoundError(
        "remoto-cli.jar not found: install pyremoto from PyPI, which brings it, pass jar=..., set REMOTO_JAR, or "
        "build it with 'mvnw -pl remoto-cli -am package' from the root of the ReMoto repository")


#: The oldest Java that runs the runner.
MIN_JAVA = 25


@lru_cache(maxsize=None)
def _java_version(java: str) -> int | None:
    """The first number of the version of a Java (17, 25), or None when it does not run."""
    try:
        said = subprocess.run([java, "-version"], capture_output=True, text=True, errors="replace", timeout=60)
    except (OSError, subprocess.SubprocessError):
        return None
    found = re.search(r'version "(?:1\.)?(\d+)', said.stderr + said.stdout)
    return int(found[1]) if found and said.returncode == 0 else None


def _find_java(java: str | Path | None) -> Path:
    for candidate, where in ((java, "java"), (os.environ.get("REMOTO_JAVA"), "REMOTO_JAVA")):
        if candidate:
            version = _java_version(str(candidate))
            if version is None:
                raise FileNotFoundError(f"Java not found: {where} is {candidate}, which does not run")
            if version < MIN_JAVA:
                raise FileNotFoundError(f"ReMoto needs Java {MIN_JAVA} or newer: {where} is {candidate}, Java {version}")
            return Path(candidate)
    installed = []
    home = os.environ.get("JAVA_HOME")
    if home:
        installed += [f for f in (Path(home) / "bin" / "java.exe", Path(home) / "bin" / "java") if f.is_file()][:1]
    on_path = shutil.which("java")
    if on_path:
        installed.append(Path(on_path))
    older = []
    for candidate in installed:
        version = _java_version(str(candidate))
        if version is not None and version >= MIN_JAVA:
            return candidate
        if version is not None:
            older.append(f"{candidate} is Java {version}")
    try:
        from jdk4py import JAVA
    except ImportError:
        raise FileNotFoundError(
            f"Java {MIN_JAVA} or newer not found: install it with 'pip install jdk4py', pass java=..., or set "
            "REMOTO_JAVA or JAVA_HOME" + (f" ({'; '.join(older)})" if older else "")) from None
    return Path(JAVA)


# ---------------------------------------------------------------------------- server


class Client:
    """A ReMoto server, through its REST API.

    ``base_url`` is the address of the simulator, ending in ``/simulator`` (the OpenAPI
    description is at ``<base_url>/v3/api-docs``). The server keeps scenarios and runs in an area
    tied to a cookie, which this client keeps for as long as it lives: there are no accounts.

    >>> client = Client("http://localhost:8081/simulator")
    >>> run = client.run(public_scenario_id="legacy-soleus-contraction")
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
               public_scenario_id: str | None = None, without: str | Iterable[str] | None = None) -> str:
        """Submits a simulation and returns the id of the run, without waiting for it. ``without`` leaves groups
        of outputs out of the results, as in :func:`run_local`."""
        left_out = groups_without(without)
        given = [x is not None for x in (scenario, scenario_id, public_scenario_id)]
        if sum(given) != 1:
            raise ValueError("give exactly one of scenario, scenario_id and public_scenario_id")
        body: dict[str, Any] = {}
        if scenario is not None:
            body["scenario"] = scenario.data
            if scenario._runs_the_original_calcium():
                warnings.warn(_ORIGINAL_CALCIUM, RuntimeWarning, stacklevel=2)
        elif scenario_id is not None:
            body["scenarioId"] = scenario_id
        else:
            body["publicScenarioId"] = public_scenario_id
        if left_out:
            body["without"] = left_out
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
            public_scenario_id: str | None = None, without: str | Iterable[str] | None = None,
            path: str | Path | None = None, poll_s: float = 1.0, timeout_s: float | None = None,
            progress: Callable[[float | None], None] | None = None) -> Run:
        """Submits, waits and downloads: the run, ready to read."""
        run_id = self.submit(scenario, scenario_id=scenario_id, public_scenario_id=public_scenario_id,
                             without=without)
        manifest = self.wait(run_id, poll_s=poll_s, timeout_s=timeout_s, progress=progress)
        if manifest["status"] != "DONE":
            raise RunFailed(f"run {run_id} ended as {manifest['status']}: {manifest.get('error')}")
        return self.download(run_id, path)

    # ---------------------------------------------------------------- batches of repetitions

    def submit_batch(self, scenario: Scenario | None = None, *, repetitions: int,
                     scenario_id: str | None = None, public_scenario_id: str | None = None,
                     without: str | Iterable[str] | None = None) -> str:
        """Submits a batch of repetitions and returns its id, without waiting.

        The scenario runs ``repetitions`` times, with its seed plus 0, 1, ..., ``repetitions - 1``,
        the rule of ``remoto sweep --seeds`` (and of :func:`sweep_local` with ``seeds``). Each run is
        an ordinary run of the server, in its queue; the batch goes in whole or not at all. ``without``
        leaves groups of outputs out of the results of every run, as in :func:`run_local`.
        """
        left_out = groups_without(without)
        given = [x is not None for x in (scenario, scenario_id, public_scenario_id)]
        if sum(given) != 1:
            raise ValueError("give exactly one of scenario, scenario_id and public_scenario_id")
        body: dict[str, Any] = {"repetitions": repetitions}
        if scenario is not None:
            body["scenario"] = scenario.data
            if scenario._runs_the_original_calcium():
                warnings.warn(_ORIGINAL_CALCIUM, RuntimeWarning, stacklevel=2)
        elif scenario_id is not None:
            body["scenarioId"] = scenario_id
        else:
            body["publicScenarioId"] = public_scenario_id
        if left_out:
            body["without"] = left_out
        return self._send("POST", "/api/batches", json=body).json()["batchId"]

    def batch(self, batch_id: str) -> list[dict]:
        """The manifests of the runs of a batch, in the order of their seeds."""
        return self._get(f"/api/batches/{batch_id}").json()["runs"]

    def wait_batch(self, batch_id: str, *, poll_s: float = 2.0, timeout_s: float | None = None,
                   progress: Callable[[int, int], None] | None = None) -> list[dict]:
        """Waits until every run of the batch is done, failed or canceled; returns their manifests.

        ``progress`` receives how many runs ended and how many there are.
        """
        start = time.monotonic()
        while True:
            runs = self.batch(batch_id)
            ended = sum(r["status"] in self.TERMINAL for r in runs)
            if progress is not None:
                progress(ended, len(runs))
            if ended == len(runs):
                return runs
            if timeout_s is not None and time.monotonic() - start > timeout_s:
                raise TimeoutError(f"batch {batch_id}: {ended} of {len(runs)} runs ended after {timeout_s} s")
            time.sleep(poll_s)

    def batch_summary(self, batch_id: str, measures: Iterable[str] | None = None) -> dict:
        """The summary of a batch, computed by the server with the code of ``remoto sweep --seeds``.

        ``measures`` are written as in ``remoto sweep --measure``, with the output by its English name
        or by that of the file (``"mean(force-SOL,1000,5000)"``), and come back as written; without
        them, the server proposes the mean force of each muscle and the median discharge rate of each
        nucleus, with the names of the files. The answer has ``summary``, one dict per measure with ``measure``,
        ``n``, ``mean``, ``sd``, ``se``, ``ci95Low`` and ``ci95High`` (None where the number does not
        exist, as the empty cells of ``sweep-summary.csv``), and ``runs``, the value of each measure
        in each run with its ``seed``. Only finished runs count in ``n``.
        """
        measures = list(measures or [])
        params = [("measure", file_measure(m)) for m in measures]
        summary = self._get(f"/api/batches/{batch_id}/summary", params=params).json()
        # the server names a measure by its text, without the spaces around it
        written = {file_measure(m).strip(): m.strip() for m in measures}
        summary["measures"] = [written.get(m, m) for m in summary.get("measures", [])]
        for line in summary.get("summary", []):
            line["measure"] = written.get(line["measure"], line["measure"])
        return summary

    def run_batch(self, scenario: Scenario | None = None, *, repetitions: int,
                  measures: Iterable[str] | None = None, scenario_id: str | None = None,
                  public_scenario_id: str | None = None, without: str | Iterable[str] | None = None,
                  poll_s: float = 2.0,
                  timeout_s: float | None = None,
                  progress: Callable[[int, int], None] | None = None) -> dict:
        """Submits a batch of repetitions, waits for it and returns its summary (:meth:`batch_summary`).

        The web counterpart of :func:`sweep_local` with ``seeds``: the same seeds and the same
        measure give the same numbers. ``without`` is that of :meth:`submit_batch`; a measure of an output that is
        left out is an error, before anything runs.
        """
        measures = list(measures) if measures is not None else None
        left_out = groups_without(without)  # once: an iterator would be empty the second time
        check_measures(measures or [], left_out)
        batch_id = self.submit_batch(scenario, repetitions=repetitions, scenario_id=scenario_id,
                                     public_scenario_id=public_scenario_id, without=left_out)
        self.wait_batch(batch_id, poll_s=poll_s, timeout_s=timeout_s, progress=progress)
        return self.batch_summary(batch_id, measures)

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
