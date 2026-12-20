"""A simulated subject followed over visits: the person, the state of the disease at each visit and
the exams made in it, with what it takes to make every run again (issue #130).

A :class:`Subject` is a base scenario, the seed of the subject (issue #123) and the size of the person
(issue #124). Each :class:`Visit` has a date, the settings of the disease at that date and a list of
exams (:class:`ExamProtocol`: the M wave, the H reflex or the F wave; :class:`pyremoto.Exam` is the
file of an exam of a person). Running a visit writes one folder for it, one run per stimulus, and a ``visit.json`` with the seed and the SHA-256 of the scenario of every
run and the measures of every exam::

    >>> from pyremoto import ExamProtocol, Subject
    >>> subject = Subject("scenarios/projectfr-h-reflex-m-wave-calibrated.json", "S01",
    ...                   subject_seed=7, height_m=1.80)
    >>> exams = [ExamProtocol.m_wave("SOL"), ExamProtocol.h_reflex("SOL", amplitudes_ma=[14, 16, 18, 20])]
    >>> subject.add_visit("2026-01-15", exams=exams)
    >>> subject.add_visit("2026-07-15", exams=exams, disease={"motoneuronLoss": {"SOL": 0.4},
    ...                                                       "reinnervation": {"SOL": 0.6}})
    >>> results = subject.run("followup")
    >>> for row in subject.measures("followup"):
    ...     print(row["date"], row["exam"], row["measure"], row["value"])

**What stays and what changes from one visit to the next.** The subject seed fixes the person: the
thresholds and the velocities of the axons, the thresholds of the motoneurons, the positions of the
units and the connections of the synapses are the same in every visit, and the lesions are taken after
those draws and keep them. The seed of each run changes with the visit, the exam and the stimulus, as
the trials of an experiment do. It is drawn from the subject seed, the date, the name of the exam and
the number of the stimulus (:func:`run_seed`), so that adding a visit, an exam or a stimulus leaves
the seeds of the others as they were.

**The disease.** ``disease`` uses the settings of the scenario, by nucleus, as they are in the file
(:data:`DISEASE_SETTINGS`): the state at that date, not the change since the visit before. A nucleus
that is not named keeps what the base scenario says of it. The model has no time of its own for a
disease: how the settings go from one visit to the next is a choice of who writes them.

**Doing it again.** ``subject.json`` holds the base scenario, the subject and its visits, so
:meth:`Subject.load` gives the same object back, and running it again gives the same runs with the
same engine. A run already in the folder with the same scenario and the same seed is read and not
run again, so a visit that stopped halfway goes on from where it was. :func:`verify_visit` compares
the files of a visit with the hashes of its record.
"""

from __future__ import annotations

import datetime
import hashlib
import json
import math
import shutil
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from pathlib import Path
from typing import Any, Callable, Iterable, Mapping, Sequence

import numpy as np

from .analysis import evoked_response
from .execute import run_local
from .run import Run
from .scenario import Scenario

__all__ = ["Subject", "Visit", "ExamProtocol", "VisitRecord", "DISEASE_SETTINGS", "run_seed", "verify_visit"]

#: The settings of the scenario that a visit may set, each a mapping from the nucleus (or
#: ``"nucleus:type"``, for the velocities and the loss of the afferents).
DISEASE_SETTINGS = ("axonConductionBlock", "axonSegment", "axonVelocityDistribution", "motoneuronLoss",
                    "reinnervation", "reinnervationRule", "afferentLoss")

#: The nerve that carries the axons of each muscle, as in the table ``NERVE`` of the scenarios.
NERVE_OF = {"SOL": "PTN", "MG": "PTN", "LG": "PTN", "TA": "CPN"}

_SUBJECT_FORMAT = "remoto-subject/1"
_VISIT_FORMAT = "remoto-visit/1"
_KINDS = ("m-wave", "h-reflex", "f-wave")


def run_seed(subject_seed: int, date: str, exam: str, stimulus: int) -> int:
    """The seed of one run: the first 31 bits of the SHA-256 of ``"seed/date/exam/stimulus"``.

    The same four values always give the same seed, whatever else the subject has.
    """
    digest = hashlib.sha256(f"{subject_seed}/{date}/{exam}/{stimulus}".encode("utf-8")).digest()
    return int.from_bytes(digest[:4], "big") >> 1


# ---------------------------------------------------------------------------- the exams


@dataclass(frozen=True)
class ExamProtocol:
    """One exam of a visit: what is stimulated, how many times, and where the response is measured.

    Build it with :meth:`m_wave`, :meth:`h_reflex` or :meth:`f_wave`. Every stimulus is a run of its
    own, a pulse at ``stimulus_ms`` on the nerve of the muscle (the posterior tibial nerve for ``SOL``,
    ``MG`` and ``LG``, the common peroneal for ``TA``), so the stimuli are as far apart as stimuli that
    leave nothing of the one before. The windows are in ms after the stimulus, and the measures are
    taken on ``emg-bruto-<muscle>``, the EMG without noise.

    The default windows are those of the nerves and the velocities of the public scenarios. An axon
    that conducts more slowly, or a taller subject, brings the responses later: a visit with such a
    disease needs windows of its own.
    """

    kind: str
    muscle: str
    amplitudes_ma: tuple[float, ...]
    name: str
    m_window_ms: tuple[float, float] = (0.0, 20.0)
    late_window_ms: tuple[float, float] | None = None
    duration_ms: float = 60.0
    stimulus_ms: float = 5.0
    criterion_uv: float = 20.0

    @staticmethod
    def m_wave(muscle: str = "SOL", amplitude_ma: float = 60.0, *, name: str | None = None,
               window_ms: tuple[float, float] = (0.0, 20.0)) -> "ExamProtocol":
        """The M wave of a supramaximal stimulus, measured by :func:`~pyremoto.evoked_response`.

        Measures: ``m_latency_ms``, ``m_amplitude_mv`` (from the baseline to the peak of the first
        phase), ``m_peak_to_peak_mv``, ``m_duration_ms`` and ``m_area_mv_ms`` (the first phase).
        """
        return ExamProtocol("m-wave", muscle, (float(amplitude_ma),), name or f"m-wave-{muscle}",
                    m_window_ms=_window("window_ms", window_ms), duration_ms=_duration(window_ms))

    @staticmethod
    def h_reflex(muscle: str = "SOL", amplitudes_ma: Iterable[float] = (9.0, 10.0, 11.0, 12.0), *,
                 m_max_ma: float = 60.0, name: str | None = None,
                 m_window_ms: tuple[float, float] = (0.0, 20.0),
                 h_window_ms: tuple[float, float] = (25.0, 50.0)) -> "ExamProtocol":
        """The recruitment curve of the H reflex: one stimulus at each amplitude, and one more at
        ``m_max_ma`` for the maximal M wave.

        Measures: ``h_max_mv`` and ``m_max_mv``, peak to peak, ``h_max_over_m_max``,
        ``h_max_amplitude_ma`` (the stimulus of the largest H reflex) and ``h_latency_ms`` (of that
        reflex, ``nan`` without one). The M wave and the H reflex of every stimulus are in its run.
        """
        amplitudes = tuple(float(a) for a in amplitudes_ma)
        if not amplitudes:
            raise ValueError("an H reflex needs at least one amplitude")
        return ExamProtocol("h-reflex", muscle, amplitudes + (float(m_max_ma),), name or f"h-reflex-{muscle}",
                    m_window_ms=_window("m_window_ms", m_window_ms),
                    late_window_ms=_window("h_window_ms", h_window_ms),
                    duration_ms=_duration(m_window_ms, h_window_ms))

    @staticmethod
    def f_wave(muscle: str = "SOL", stimuli: int = 20, amplitude_ma: float = 60.0, *,
               name: str | None = None, m_window_ms: tuple[float, float] = (0.0, 20.0),
               f_window_ms: tuple[float, float] = (25.0, 60.0), criterion_uv: float = 20.0) -> "ExamProtocol":
        """The F wave of a series of supramaximal stimuli.

        The base scenario gives the recurrent discharge that makes it (settings
        ``recurrentDischarge``, issue #125); without it there is no F wave. An F wave counts when its
        peak to peak reaches ``criterion_uv`` µV. Measures: ``f_persistence`` (the share of the
        stimuli with one), ``f_min_latency_ms`` (the first spike at the terminals of the muscle in the
        window, over the stimuli with an F wave), ``f_mean_mv`` (the mean peak to peak of the F waves)
        and ``f_over_m`` (that mean over the mean M wave).

        The window has to open after the end of the M wave, and of the H reflex where the stimulus
        leaves one; ``python/examples/f_waves.py`` takes the M wave out instead.
        """
        if int(stimuli) != stimuli or stimuli < 1:
            raise ValueError(f"the stimuli are a whole number from 1; got {stimuli!r}")
        return ExamProtocol("f-wave", muscle, (float(amplitude_ma),) * int(stimuli), name or f"f-wave-{muscle}",
                    m_window_ms=_window("m_window_ms", m_window_ms),
                    late_window_ms=_window("f_window_ms", f_window_ms),
                    duration_ms=_duration(m_window_ms, f_window_ms), criterion_uv=float(criterion_uv))

    def __post_init__(self) -> None:
        if self.kind not in _KINDS:
            raise ValueError(f"the exams are {', '.join(_KINDS)}; got {self.kind!r}")
        if self.muscle not in NERVE_OF:
            raise ValueError(f"the muscles with a nerve to stimulate are {', '.join(NERVE_OF)}; got {self.muscle!r}")
        if not self.name or any(c in self.name for c in '\\/:*?"<>|') or self.name.strip(". ") != self.name:
            raise ValueError(f"the name of an exam is also the name of its folder; got {self.name!r}")
        if not all(math.isfinite(a) and a > 0 for a in self.amplitudes_ma):
            raise ValueError(f"the amplitudes are in mA, above 0; got {self.amplitudes_ma}")

    # ------------------------------------------------------------ the runs

    def scenario(self, person: Scenario, stimulus: int, seed: int) -> Scenario:
        """The scenario of one stimulus (counted from 1), from that of the subject at the visit."""
        s = person.copy()
        s.seed = seed
        s.duration_ms = self.duration_ms
        nerve = NERVE_OF[self.muscle]
        nerves = s.table("NERVE")
        if not nerves.rows(CD_NERVE=nerve):
            raise KeyError(f"no nerve {nerve!r} in the table NERVE of the base scenario")
        nerves.set({"ACTIVE": 0})
        # one pulse: the train ends before the second one
        nerves.set({"ACTIVE": 1, "START": self.stimulus_ms, "STOP": self.stimulus_ms + 0.5, "FREQUENCY": 1.0,
                    "PEAK": self.amplitudes_ma[stimulus - 1]}, CD_NERVE=nerve)
        types = s.table("NEURON_TYPE")
        if types.set({"ACTIVE": 1}, CD_NUCLEUS=self.muscle, CD_CATEGORY="MN") == 0:
            raise KeyError(f"no motoneurons of {self.muscle!r} in the base scenario")
        s.name = f"{self.name}, stimulus {stimulus}"
        return s

    def measure_stimulus(self, run: Run, stimulus: int) -> dict[str, float]:
        """What is read from the run of one stimulus."""
        emg = run.series(f"emg-bruto-{self.muscle}")
        t, v = np.asarray(emg.times_ms), np.asarray(emg.values)
        at = self.stimulus_ms
        out = {"stimulus_ma": self.amplitudes_ma[stimulus - 1],
               "m_peak_to_peak_mv": _peak_to_peak(t, v, at, self.m_window_ms)}
        if self.kind == "m-wave":
            m = evoked_response(emg, at + self.m_window_ms[0], at + self.m_window_ms[1], stimulus_ms=at)
            out.update(m_latency_ms=m.latency_ms, m_amplitude_mv=m.amplitude, m_duration_ms=m.duration_ms,
                       m_area_mv_ms=m.area)
        elif self.kind == "h-reflex":
            out["h_peak_to_peak_mv"] = _peak_to_peak(t, v, at, self.late_window_ms)
            out["h_latency_ms"] = self._first_spike(run)
        else:
            out["f_peak_to_peak_mv"] = _peak_to_peak(t, v, at, self.late_window_ms)
            out["f_latency_ms"] = self._first_spike(run)
        return out

    def _first_spike(self, run: Run) -> float:
        """From the stimulus to the first spike at the terminals of the muscle in the late window."""
        name = f"disparos-{self.muscle}"
        if name not in run.catalog:  # the runner writes no file of spikes for a pool that did not fire
            return math.nan
        a, b = (self.stimulus_ms + x for x in self.late_window_ms)
        times = [float(x) for train in run.spikes(name).trains for x in train if a <= x < b]
        return min(times) - self.stimulus_ms if times else math.nan

    def measure(self, stimuli: Sequence[Mapping[str, float]]) -> dict[str, float]:
        """The measures of the exam, from those of its stimuli, in their order."""
        if self.kind == "m-wave":
            return {k: v for k, v in stimuli[0].items() if k != "stimulus_ma"}
        if self.kind == "h-reflex":
            curve, supramaximal = stimuli[:-1], stimuli[-1]
            best = max(curve, key=lambda r: r["h_peak_to_peak_mv"])
            m_max = max(r["m_peak_to_peak_mv"] for r in stimuli)
            h = best["h_peak_to_peak_mv"]
            return {"h_max_mv": h, "m_max_mv": m_max, "h_max_over_m_max": h / m_max if m_max > 0 else math.nan,
                    "h_max_amplitude_ma": best["stimulus_ma"] if h > 0 else math.nan,
                    "h_latency_ms": best["h_latency_ms"]}
        waves = [r for r in stimuli if r["f_peak_to_peak_mv"] >= self.criterion_uv / 1000]
        m = float(np.mean([r["m_peak_to_peak_mv"] for r in stimuli]))
        f = float(np.mean([r["f_peak_to_peak_mv"] for r in waves])) if waves else math.nan
        latencies = [r["f_latency_ms"] for r in waves if not math.isnan(r["f_latency_ms"])]
        return {"f_persistence": len(waves) / len(stimuli), "f_min_latency_ms": min(latencies, default=math.nan),
                "f_mean_mv": f, "f_over_m": f / m if m > 0 else math.nan}

    # ------------------------------------------------------------ the file

    def to_dict(self) -> dict[str, Any]:
        out = {"kind": self.kind, "name": self.name, "muscle": self.muscle, "amplitudes_ma": list(self.amplitudes_ma),
               "stimulus_ms": self.stimulus_ms, "duration_ms": self.duration_ms, "m_window_ms": list(self.m_window_ms)}
        if self.late_window_ms is not None:
            out["late_window_ms"] = list(self.late_window_ms)
        if self.kind == "f-wave":
            out["criterion_uv"] = self.criterion_uv
        return out

    @staticmethod
    def from_dict(data: Mapping[str, Any]) -> "ExamProtocol":
        late = data.get("late_window_ms")
        return ExamProtocol(data["kind"], data["muscle"], tuple(float(a) for a in data["amplitudes_ma"]), data["name"],
                    m_window_ms=tuple(data["m_window_ms"]), late_window_ms=None if late is None else tuple(late),
                    duration_ms=float(data["duration_ms"]), stimulus_ms=float(data["stimulus_ms"]),
                    criterion_uv=float(data.get("criterion_uv", 20.0)))


def _window(name: str, window: Sequence[float]) -> tuple[float, float]:
    a, b = (float(x) for x in window)
    if not 0 <= a < b:
        raise ValueError(f"{name} goes from 0 or more to a later instant, in ms after the stimulus; got {window!r}")
    return a, b


def _duration(*windows: Sequence[float]) -> float:
    """The duration of the run: the stimulus at 5 ms, the last window and 5 ms more."""
    return 5.0 + max(float(w[1]) for w in windows) + 5.0


def _peak_to_peak(t: np.ndarray, v: np.ndarray, at: float, window: tuple[float, float]) -> float:
    inside = (t >= at + window[0]) & (t <= at + window[1])
    return float(v[inside].max() - v[inside].min()) if inside.any() else math.nan


# ---------------------------------------------------------------------------- the visits


@dataclass(frozen=True)
class Visit:
    """One visit: the date, the settings of the disease at that date, the exams and, where it was
    measured, the temperature of the skin (``skinTemperature``, in °C, issue #124)."""

    date: str
    exams: tuple[ExamProtocol, ...]
    disease: Mapping[str, Mapping[str, Any]]
    skin_temperature_c: float | None = None

    def to_dict(self) -> dict[str, Any]:
        out: dict[str, Any] = {"date": self.date, "disease": _plain(self.disease)}
        if self.skin_temperature_c is not None:
            out["skin_temperature_c"] = self.skin_temperature_c
        out["exams"] = [e.to_dict() for e in self.exams]
        return out


class VisitRecord:
    """A visit that ran: its ``visit.json``, the measures and the runs.

    ``measures`` is ``{exam: {measure: value}}`` and ``runs(exam)`` the runs of an exam, one per
    stimulus, in their order.
    """

    def __init__(self, path: str | Path):
        self.path = Path(path)
        self.data: dict[str, Any] = json.loads((self.path / "visit.json").read_text(encoding="utf-8"))
        if self.data.get("format") != _VISIT_FORMAT:
            raise ValueError(f"{self.path / 'visit.json'} is not the record of a visit: {self.data.get('format')!r}")

    @property
    def date(self) -> str:
        return self.data["visit"]["date"]

    @property
    def measures(self) -> dict[str, dict[str, float]]:
        return {name: {k: math.nan if v is None else v for k, v in exam["measures"].items()}
                for name, exam in self.data["results"].items()}

    def runs(self, exam: str) -> list[Run]:
        return [Run(self.path / r["folder"]) for r in self.data["results"][exam]["runs"]]

    def __repr__(self) -> str:
        return f"VisitRecord({self.date}, exams={list(self.data['results'])})"


# ---------------------------------------------------------------------------- the subject


class Subject:
    """A simulated person: the base scenario, the seed of the subject and the size.

    ``base`` is a :class:`~pyremoto.Scenario` or the path of one. ``height_m`` scales the distances
    of the nerves from the 1.70 m that ReMoto declares, and ``nerve_distances`` gives the ones
    measured in the exam, as ``measured`` of :meth:`~pyremoto.Scenario.scale_nerves`.
    """

    def __init__(self, base: Scenario | str | Path, name: str, *, subject_seed: int,
                 height_m: float | None = None,
                 nerve_distances: Mapping[str, Mapping[str, float]] | None = None):
        if isinstance(subject_seed, bool) or int(subject_seed) != subject_seed or not 0 <= subject_seed <= 2 ** 53:
            raise ValueError(f"the seed of the subject is a whole number from 0 to 2^53; got {subject_seed!r}")
        self.base = base.copy() if isinstance(base, Scenario) else Scenario.load(base)
        self.name = str(name)
        self.subject_seed = int(subject_seed)
        self.height_m = height_m
        self.nerve_distances = None if nerve_distances is None else {k: dict(v) for k, v in nerve_distances.items()}
        self.visits: list[Visit] = []
        self.scenario()  # what the size refuses is refused here, and not at the first run

    # ------------------------------------------------------------ the visits

    def add_visit(self, date: str | datetime.date, *, exams: Iterable[ExamProtocol],
                  disease: Mapping[str, Mapping[str, Any]] | None = None,
                  skin_temperature_c: float | None = None) -> Visit:
        """Adds a visit; ``date`` is a date or ``"YYYY-MM-DD"``, one visit per date.

        ``disease`` has the settings of :data:`DISEASE_SETTINGS`, each by nucleus, as in the
        scenario: ``{"motoneuronLoss": {"SOL": 0.4}}``. The visits are kept in the order of the dates.
        """
        day = (date if isinstance(date, datetime.date) else datetime.date.fromisoformat(str(date))).isoformat()[:10]
        if any(v.date == day for v in self.visits):
            raise ValueError(f"the subject already has a visit on {day}")
        chosen = tuple(exams)
        if not chosen:
            raise ValueError("a visit needs at least one exam")
        names = [e.name for e in chosen]
        if len(set(names)) != len(names):
            raise ValueError(f"two exams of a visit with the same name: {names}; give one of them a name")
        state = _plain(disease or {})
        for key, values in state.items():
            if key not in DISEASE_SETTINGS:
                raise KeyError(f"{key!r} is not a setting of a disease; they are {', '.join(DISEASE_SETTINGS)}")
            if not isinstance(values, dict):
                raise ValueError(f"{key} is given by nucleus, as {{'SOL': ...}}; got {values!r}")
        visit = Visit(day, chosen, state, None if skin_temperature_c is None else float(skin_temperature_c))
        self.visits = sorted([*self.visits, visit], key=lambda v: v.date)
        return visit

    def scenario(self, visit: Visit | None = None) -> Scenario:
        """The scenario of the person, or that of the person at a visit, before any exam."""
        s = self.base.copy()
        s.settings["subjectSeed"] = self.subject_seed
        if self.height_m is not None or self.nerve_distances is not None:
            s.scale_nerves(size=self.height_m, measured=self.nerve_distances)
        if visit is not None:
            for key, values in visit.disease.items():
                s.settings[key] = {**s.settings.get(key, {}), **_plain(values)}
            if visit.skin_temperature_c is not None:
                s.settings["skinTemperature"] = visit.skin_temperature_c
        return s

    def scenarios(self, visit: Visit) -> list[tuple[ExamProtocol, int, Scenario]]:
        """Every run of a visit: the exam, the number of the stimulus (from 1) and its scenario."""
        person = self.scenario(visit)
        return [(exam, k, exam.scenario(person, k, run_seed(self.subject_seed, visit.date, exam.name, k)))
                for exam in visit.exams for k in range(1, len(exam.amplitudes_ma) + 1)]

    # ------------------------------------------------------------ the runs

    def run(self, out: str | Path, *, jobs: int = 1, jar: str | Path | None = None,
            java: str | Path | None = None, runner: Callable[[Scenario, Path], Run] | None = None) -> list[VisitRecord]:
        """Runs every visit under ``out``/<date> and returns their records, in the order of the dates.

        ``jobs`` runs go at once. ``jar`` and ``java`` are those of :func:`~pyremoto.run_local`;
        ``runner(scenario, folder)`` takes its place, for a server or a cluster.
        """
        folder = Path(out)
        self.save(folder)
        return [self.run_visit(v, folder, jobs=jobs, jar=jar, java=java, runner=runner) for v in self.visits]

    def run_visit(self, visit: Visit, out: str | Path, *, jobs: int = 1, jar: str | Path | None = None,
                  java: str | Path | None = None,
                  runner: Callable[[Scenario, Path], Run] | None = None) -> VisitRecord:
        """Runs one visit under ``out``/<date>: ``<exam>/<stimulus>`` per run, and ``visit.json``.

        A run already there, finished, with the same scenario and the same seed is read, not run again.
        """
        folder = Path(out) / visit.date
        folder.mkdir(parents=True, exist_ok=True)
        execute = runner or (lambda scenario, path: run_local(scenario, path, jar=jar, java=java))
        cases = self.scenarios(visit)

        def one(case: tuple[ExamProtocol, int, Scenario]) -> dict[str, Any]:
            exam, k, scenario = case
            path = folder / exam.name / f"{k:03d}"
            asked = _digest(scenario)
            note = folder / exam.name / f"{k:03d}.asked"
            run = _finished(path) if note.exists() and note.read_text(encoding="utf-8") == asked else None
            if run is None:
                shutil.rmtree(path, ignore_errors=True)
                path.parent.mkdir(parents=True, exist_ok=True)
                run = execute(scenario, path)
                note.write_text(asked, encoding="utf-8")
            return {"folder": path.relative_to(folder).as_posix(), "seed": run.seed, "subject_seed": run.subject_seed,
                    "scenario_sha256": run.scenario_sha256, "engine_version": run.engine_version,
                    "measures": exam.measure_stimulus(run, k)}

        with ThreadPoolExecutor(max(1, int(jobs))) as pool:
            rows = list(pool.map(one, cases))
        results: dict[str, Any] = {}
        for exam in visit.exams:
            mine = [r for (e, _, _), r in zip(cases, rows) if e is exam]
            results[exam.name] = {"measures": exam.measure([r["measures"] for r in mine]), "runs": mine}
        record = {"format": _VISIT_FORMAT, "pyremoto": _version(), "subject": self._identity(),
                  "visit": visit.to_dict(), "results": results}
        _write_json(folder / "visit.json", record)
        return VisitRecord(folder)

    def records(self, out: str | Path) -> list[VisitRecord]:
        """The visits already run under ``out``, in the order of the dates."""
        return [VisitRecord(Path(out) / v.date) for v in self.visits if (Path(out) / v.date / "visit.json").exists()]

    def measures(self, out: str | Path) -> list[dict[str, Any]]:
        """The measures of every visit already run under ``out``, one row per date, exam and measure."""
        return [{"subject": self.name, "date": r.date, "exam": exam, "measure": k, "value": v}
                for r in self.records(out) for exam, values in r.measures.items() for k, v in values.items()]

    # ------------------------------------------------------------ the file

    def _identity(self) -> dict[str, Any]:
        out: dict[str, Any] = {"name": self.name, "subject_seed": self.subject_seed,
                               "base": {"id": self.base.data.get("id"), "name": self.base.name,
                                        "sha256": _digest(self.base)}}
        if self.height_m is not None:
            out["height_m"] = self.height_m
        if self.nerve_distances is not None:
            out["nerve_distances"] = self.nerve_distances
        return out

    def save(self, out: str | Path) -> Path:
        """Writes ``subject.json`` and the base scenario, ``base.json``, in the folder."""
        folder = Path(out)
        folder.mkdir(parents=True, exist_ok=True)
        self.base.save(folder / "base.json")
        return _write_json(folder / "subject.json", {"format": _SUBJECT_FORMAT, "subject": self._identity(),
                                                     "visits": [v.to_dict() for v in self.visits]})

    @classmethod
    def load(cls, out: str | Path) -> "Subject":
        """The subject of a folder written by :meth:`save` or :meth:`run`, with its visits."""
        folder = Path(out)
        data = json.loads((folder / "subject.json").read_text(encoding="utf-8"))
        if data.get("format") != _SUBJECT_FORMAT:
            raise ValueError(f"{folder / 'subject.json'} is not a subject: {data.get('format')!r}")
        who = data["subject"]
        base = Scenario.load(folder / "base.json")
        if _digest(base) != who["base"]["sha256"]:
            raise ValueError(f"{folder / 'base.json'} is not the base scenario that subject.json names")
        subject = cls(base, who["name"], subject_seed=who["subject_seed"], height_m=who.get("height_m"),
                      nerve_distances=who.get("nerve_distances"))
        for v in data["visits"]:
            subject.add_visit(v["date"], exams=[ExamProtocol.from_dict(e) for e in v["exams"]], disease=v["disease"],
                              skin_temperature_c=v.get("skin_temperature_c"))
        return subject

    def __repr__(self) -> str:
        return f"Subject({self.name!r}, subject_seed={self.subject_seed}, visits={[v.date for v in self.visits]})"


def verify_visit(path: str | Path) -> list[str]:
    """Compares the runs of a visit with its ``visit.json``; returns what differs, empty when nothing does.

    For each run: the folder is there and finished, the SHA-256 of its ``config.json`` is the one of
    the record, and so are the seed and the engine.
    """
    record = VisitRecord(path)
    problems = []
    for exam in record.data["results"].values():
        for r in exam["runs"]:
            folder = record.path / r["folder"]
            run = _finished(folder)
            if run is None:
                problems.append(f"{r['folder']}: no finished run")
                continue
            sha = hashlib.sha256((folder / "config.json").read_bytes()).hexdigest()
            for what, recorded, found in (("SHA-256 of config.json", r["scenario_sha256"], sha),
                                          ("seed", r["seed"], run.seed),
                                          ("engine", r["engine_version"], run.engine_version)):
                if recorded != found:
                    problems.append(f"{r['folder']}: {what} is {found}, and the record has {recorded}")
    return problems


def _finished(path: Path) -> Run | None:
    if not (path / "manifest.json").exists():
        return None
    run = Run(path)
    return run if run.status == "DONE" else None


def _digest(scenario: Scenario) -> str:
    """The SHA-256 of a scenario as it is asked for, whatever the order of its keys in the file."""
    text = json.dumps(scenario.data, sort_keys=True, ensure_ascii=False, separators=(",", ":"))
    return hashlib.sha256(text.encode("utf-8")).hexdigest()


def _plain(value: Any) -> Any:
    """A copy made of dicts and lists, as JSON gives it back."""
    return json.loads(json.dumps(value))


def _write_json(path: Path, data: Any) -> Path:
    path.write_text(json.dumps(_no_nan(data), ensure_ascii=False, indent=1, allow_nan=False) + "\n", encoding="utf-8")
    return path


def _no_nan(value: Any) -> Any:
    """``nan`` is not JSON: a measure that does not exist is written as ``null``."""
    if isinstance(value, dict):
        return {k: _no_nan(v) for k, v in value.items()}
    if isinstance(value, (list, tuple)):
        return [_no_nan(v) for v in value]
    return None if isinstance(value, float) and math.isnan(value) else value


def _version() -> str:
    from . import __version__
    return __version__
