"""Runs of the engine kept on disk, so that a run is never made twice and the measures are calculated apart.

A :class:`Lab` is a folder. Each run leaves in it one small file with the outputs that the measures read (the
spikes, the torque, the EMG) and what identifies it: the hash of its scenario, with its seed and its step, and the
version of the engine. The key of a file is that hash, so a run is found again only for exactly the same scenario.
Another jar or another version of this code needs another folder.
"""

from __future__ import annotations

import hashlib
import json
import math
import os
import tempfile
import threading
import warnings
from concurrent.futures import ThreadPoolExecutor
from contextlib import contextmanager
from dataclasses import asdict, dataclass
from pathlib import Path
from typing import Any, Callable, Iterable, Sequence

import numpy as np

from pyremoto import Run, RunFailed, Scenario, maximal_contraction, run_local, sweep_local
from pyremoto.maximal import STEP_HZ, Contraction, contraction_at
from pyremoto.sweep import MODEL_STOPPED


#: The last command of the grid in which the maximal contraction is looked for (section 42.5, the note of 2026-12-26 on it).
LAST_HZ = 2000.0


class Pending(RuntimeError):
    """A run that is not in the folder yet."""


class NoValue(RuntimeError):
    """The model gives no value for a measure, and why: a miss by section 42.3."""


@dataclass
class Record:
    """What is kept of a run."""

    meta: dict[str, Any]
    arrays: dict[str, np.ndarray]

    def series(self, name: str) -> tuple[np.ndarray, np.ndarray]:
        """The times (ms) and the values of an output."""
        values = self.arrays[f"series:{name}"]
        return np.arange(values.size) * self.meta["sample_ms"][name], values

    def units(self, muscle: str) -> tuple[list[np.ndarray], np.ndarray]:
        """The spike train (ms) of each motor unit of a muscle, silent ones included, and the force of its twitch (N)."""
        twitch = self.arrays[f"twitch:{muscle}"]
        ends = np.cumsum(self.arrays[f"counts:{muscle}"])
        return np.split(self.arrays[f"spikes:{muscle}"], ends[:-1]), twitch


def record_of(run: Run, series: Iterable[str], muscles: Iterable[str]) -> Record:
    """What a :class:`Record` keeps of a finished run."""
    arrays: dict[str, np.ndarray] = {}
    sample: dict[str, float] = {}
    for name in series:
        found = run.series(name)
        # the engine keeps the torque at 20 kHz at most, every other step of 0.025 ms, and the EMG at every step
        sample[name] = float(found.times_ms[1])
        if not np.allclose(found.times_ms, np.arange(found.times_ms.size) * sample[name], atol=1e-3):
            raise ValueError(f"{name}: the samples are not evenly spaced from 0")
        arrays[f"series:{name}"] = found.values
    for muscle in muscles:
        twitch = {int(r["unidade"]): float(r["pico_abalo[N]"]) for r in run.table(f"table-motor-units-{muscle}")}
        try:
            output = run.spikes(f"spikes-{muscle}")
            index, trains = [n.index for n in output.neurons], output.trains
        except KeyError:
            # a muscle in which no motoneuron fires has no output of spikes
            index, trains = list(twitch), [np.empty(0)] * len(twitch)
        arrays[f"number:{muscle}"] = np.array(index, dtype=int)
        arrays[f"twitch:{muscle}"] = np.array([twitch[i] for i in index])
        arrays[f"counts:{muscle}"] = np.array([len(t) for t in trains], dtype=int)
        arrays[f"spikes:{muscle}"] = np.concatenate([*trains, np.empty(0)])
    return Record({"seed": run.seed, "step_ms": float(run.scenario["stepMs"]), "sample_ms": sample,
                   "engine": run.engine_version, "scenario_sha256": run.scenario_sha256}, arrays)


class Lab:
    """The folder of the runs. ``jobs`` is how many simulations run at the same time, one thread each; ``offline``
    reads what is there and raises :class:`Pending` for the rest."""

    def __init__(self, out: str | Path, *, jobs: int = 1, jar: str | Path | None = None,
                 java: str | Path | None = None, offline: bool = False, say: Callable[[str], None] | None = None):
        self.out = Path(out)
        self.offline = offline
        self.jobs, self.jar, self.java = jobs, jar, java
        self._say = say or (lambda text: None)
        self._slots = threading.Semaphore(jobs)
        self._locks: dict[str, threading.Lock] = {}
        self._guard = threading.Lock()

    # ------------------------------------------------------------------------ what a measure asks for

    def run(self, scenario: Scenario, label: str, *, series: Sequence[str] = (), muscles: Sequence[str] = ()) -> Record:
        """One run, from the folder or from the engine."""
        key = _key(scenario.data, "run", sorted(series), sorted(muscles))
        path = self.out / "runs" / f"{label}-{key}.npz"
        with self._lock(path):
            if not path.exists():
                self._miss(label)
                with self._slots:
                    self._say(f"{label}: {scenario.duration_ms / 1000:g} s, seed {scenario.seed}, step {scenario.step_ms:g} ms")
                    try:
                        record = self._simulate(scenario, series, muscles)
                    except NoValue as why:
                        record = Record({"no value": str(why)}, {})
                _write(path, lambda file: np.savez_compressed(file, meta=json.dumps(record.meta), **record.arrays))
            with np.load(path) as kept:
                record = Record(json.loads(str(kept["meta"])), {k: kept[k] for k in kept.files if k != "meta"})
        if "no value" in record.meta:
            raise NoValue(record.meta["no value"])
        return record

    def sweep(self, scenario: Scenario, label: str, column: str, values: Sequence[float],
              measures: dict[str, str]) -> list[dict[str, float]]:
        """Short runs of one scenario that differ in one value, with the measures of the runner."""
        def make() -> list[dict[str, float]]:
            self._say(f"{label}: {len(values)} runs of {scenario.duration_ms:g} ms, seed {scenario.seed}, "
                      f"step {scenario.step_ms:g} ms")
            return self._sweep(scenario, column, values, measures)

        return self.kept("curves", label, [scenario.data, column, list(values), measures], make)

    def maximal(self, scenario: Scenario, label: str, muscles: Sequence[str], tracts: Sequence[str],
                seeds: Sequence[int], at_hz: float | None = None) -> dict[str, Any]:
        """The maximal contraction of section 46.1: the command, and the torque of each seed. In a pool that no command
        of the grid fires whole it is the contraction at the last one, and ``whole_pool`` is False. With ``at_hz``
        nothing is looked for: it is the contraction at that command."""
        def make() -> dict[str, Any]:
            self._say(f"{label}: the maximal contraction of {', '.join(muscles)}")
            return self._maximal(scenario, list(muscles), list(tracts), list(seeds), label, at_hz)

        key = [scenario.data, list(muscles), list(tracts), list(seeds), *([] if at_hz is None else [at_hz])]
        return self.kept("maximal", label, key, make, slot=False)

    def kept(self, kind: str, label: str, key: list[Any], make: Callable[[], Any], *, slot: bool = True) -> Any:
        """A result in JSON, from the folder or from ``make``, found by all that decides it (``key``). That the model
        gives none is kept too. ``slot`` is False when ``make`` asks this lab for its runs."""
        path = self.out / kind / f"{label}-{_key(*key)}.json"
        with self._lock(path):
            if not path.exists():
                self._miss(label)
                try:
                    if slot:
                        with self._slots:
                            found = {"value": make()}
                    else:
                        found = {"value": make()}
                except NoValue as why:
                    found = {"no value": str(why)}
                _write(path, lambda file: file.write(json.dumps(found, indent=1).encode("utf-8")))
            found = json.loads(path.read_text(encoding="utf-8"))
        if "no value" in found:
            raise NoValue(found["no value"])
        return found["value"]

    # ------------------------------------------------------------------------ the engine

    def _simulate(self, scenario: Scenario, series: Sequence[str], muscles: Sequence[str]) -> Record:
        with self._folder() as folder, _stopped_by_the_model():
            with run_local(scenario, folder / "run", threads=1, jar=self.jar, java=self.java) as run:
                return self._record(run, series, muscles)

    def _record(self, run: Run, series: Sequence[str], muscles: Sequence[str]) -> Record:
        """What is kept of a run. The lab of the second gate keeps more."""
        return record_of(run, series, muscles)

    def _sweep(self, scenario: Scenario, column: str, values: Sequence[float],
               measures: dict[str, str]) -> list[dict[str, float]]:
        rows = sweep_local(scenario, design=[{"seed": scenario.seed, column: v} for v in values], measures=measures,
                           threads=1, jar=self.jar, java=self.java)
        for v, row in zip(values, rows):
            if any(math.isnan(row[name]) for name in measures):
                raise NoValue(f"the model stopped the run at {v:g} of {column}")
        return [{"value": float(v), **{name: float(row[name]) for name in measures}} for v, row in zip(values, rows)]

    def _maximal(self, scenario: Scenario, muscles: list[str], tracts: list[str], seeds: list[int],
                 label: str, at_hz: float | None = None) -> dict[str, Any]:
        tract = tracts[0] if len(tracts) == 1 else tracts

        def one(rate: float, seed: int) -> tuple[Contraction, str]:
            # each run of the search takes a slot and stays in the folder: a search that is stopped goes on from there
            def make() -> dict[str, Any]:
                self._say(f"{label}: {rate:g} spikes/s, seed {seed}")
                with _stopped_by_the_model():
                    found, engine = contraction_at(scenario, muscles, tract, rate, seed, self.jar, self.java)
                return {"contraction": asdict(found), "engine": engine}

            kept = self.kept("contractions", f"{label}-{rate:g}-s{seed}", [scenario.data, muscles, tracts, rate, seed], make)
            return Contraction(**kept["contraction"]), kept["engine"]

        def search(from_hz: float, to_hz: float):
            with warnings.catch_warnings():
                # the warning of a pool already whole at the first rate, which the second search answers
                warnings.simplefilter("ignore")
                return maximal_contraction(scenario, muscles, tract=tract, seeds=seeds, from_hz=from_hz, to_hz=to_hz,
                                           parallel=self.jobs, make=one)

        def every_seed(rate: float) -> tuple[list[Contraction], str]:
            with ThreadPoolExecutor(max_workers=len(seeds)) as pool:
                made = list(pool.map(lambda seed: one(rate, seed), seeds))
            return [r for r, _ in made], made[0][1]

        if at_hz is not None:
            command, (at, engine) = at_hz, every_seed(at_hz)
            whole = sum(r.whole for r in at) > len(seeds) // 2
        else:
            found = search(100.0, LAST_HZ)
            if found.command_hz == 100.0:
                found = search(STEP_HZ, 100.0)
            whole = found.command_hz is not None
            command, at, engine = found.command_hz, found.at_command, found.engine_version
            if not whole:
                # the search may have made the last command with the first seed alone
                command, (at, engine) = LAST_HZ, every_seed(LAST_HZ)
        return {"command_hz": command, "whole_pool": whole,
                "active_share": float(np.mean([r.share for r in at])), "torque": float(np.mean([r.torque for r in at])),
                "torque_of_each_seed": [r.torque for r in at], "rates_hz_of_each_seed": [r.rates for r in at],
                "engine": engine}

    # ------------------------------------------------------------------------ the folder

    def _miss(self, label: str) -> None:
        if self.offline:
            raise Pending(label)

    def _lock(self, path: Path) -> threading.Lock:
        with self._guard:
            return self._locks.setdefault(str(path), threading.Lock())

    @contextmanager
    def _folder(self):
        parent = self.out / "tmp"
        parent.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(dir=parent) as folder:
            yield Path(folder)


@contextmanager
def _stopped_by_the_model():
    """A run that the model itself stops, as a fiber of the Hill muscle that is too short, gives no value. Any other
    failure (no disk, no memory) is an error, to be mended and run again."""
    try:
        yield
    except RunFailed as failed:
        if str(failed).startswith(f"remoto run exited with {MODEL_STOPPED}:"):
            raise NoValue(str(failed)) from failed
        raise


def _key(*parts: Any) -> str:
    text = json.dumps(parts, sort_keys=True, ensure_ascii=False)
    return hashlib.sha256(text.encode("utf-8")).hexdigest()[:16]


def _write(path: Path, write: Callable[[Any], Any]) -> None:
    """Writes a file whole or not at all."""
    path.parent.mkdir(parents=True, exist_ok=True)
    part = path.with_name(f"{path.name}.{os.getpid()}.{threading.get_ident()}.part")
    with open(part, "wb") as file:
        write(file)
    os.replace(part, path)
