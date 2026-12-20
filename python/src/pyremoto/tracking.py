"""Threshold tracking on the node of Ranvier of ReMoto: the four protocols of the clinical examination of
the excitability of nerves (issue #128), with ``remoto threshold-tracking``."""

from __future__ import annotations

import json
import math
import subprocess
import tempfile
from dataclasses import dataclass, field
from pathlib import Path

import numpy as np

from .execute import RunFailed, _find_jar, _find_java

__all__ = ["threshold_tracking", "ThresholdTracking", "Electrotonus"]


@dataclass(frozen=True)
class Electrotonus:
    """The electrotonus of one conditioning current: the threshold reduction (%) of a test pulse that starts
    at each instant (ms) from the start of the current; NaN where no stimulus excites the axon."""

    current_percent: float
    duration_ms: float
    times_ms: np.ndarray
    reduction_percent: np.ndarray


@dataclass(frozen=True)
class ThresholdTracking:
    """What :func:`threshold_tracking` returns: the curves of the four protocols and their measures.

    - ``strength_duration``: the widths of the pulse (ms) and the thresholds, in control thresholds;
    - ``electrotonus``: one :class:`Electrotonus` per conditioning current, +40, +20, −20 and −40% of the
      control threshold for 100 ms, −70% for 200 ms and −100% for 300 ms;
    - ``current_threshold``: the conditioning currents (%) and the threshold reduction (%) 200 ms into them;
    - ``recovery``: the intervals from start to start (ms) and the threshold change (%);
    - ``measures``, ``units`` and ``how``: by name, the value, its unit and how it is taken from the curves.

    A threshold reduction is ``100 (1 − I/I0)``, positive where the axon is easier to excite; a threshold
    change is ``100 (I/I0 − 1)``, negative where it is.
    """

    axon: str
    temperature_c: float
    step_ms: float
    test_width_ms: float
    conditioning: float
    engine: str
    strength_duration: tuple[np.ndarray, np.ndarray]
    electrotonus: list[Electrotonus]
    current_threshold: tuple[np.ndarray, np.ndarray]
    recovery: tuple[np.ndarray, np.ndarray]
    measures: dict[str, float]
    units: dict[str, str] = field(repr=False)
    how: dict[str, str] = field(repr=False)


def threshold_tracking(axon: str = "motor", *, temperature_c: float = 36.0, test_width_ms: float = 1.0,
                       conditioning: float = 3.0, step_ms: float = 0.05, jar: str | Path | None = None,
                       java: str | Path | None = None) -> ThresholdTracking:
    """Tracks the threshold of the node of Ranvier of ReMoto (``thresholdModel`` ``"node"``) through the four
    protocols of the clinical examination: strength–duration, threshold electrotonus, current–threshold
    and recovery cycle.

    ``axon`` is ``"motor"`` or ``"sensory"``; ``temperature_c`` the temperature of the node, 36 °C being that
    of the parameters of the article; ``test_width_ms`` the test pulse of every protocol but the first;
    ``conditioning`` the pulse of 1 ms that starts the recovery cycle, in control thresholds. ``jar`` and
    ``java`` are those of :func:`run_local`. No scenario is run: every axon of a kind has the same
    channels, so one node gives the change of threshold of the nerve, in percent.

    >>> t = threshold_tracking("motor", temperature_c=34)
    >>> t.measures["strengthDurationTimeConstant"], t.units["strengthDurationTimeConstant"]
    (430.1, 'µs')
    """
    if axon not in ("motor", "sensory"):
        raise ValueError(f"axon must be 'motor' or 'sensory', not {axon!r}")
    with tempfile.TemporaryDirectory(prefix="remoto-tracking-") as tmp:
        out = Path(tmp) / "tracking.json"
        cmd = [str(_find_java(java)), "-jar", str(_find_jar(jar)), "threshold-tracking", "--axon", axon,
               f"--temperature={temperature_c}", f"--test-width={test_width_ms}",
               f"--conditioning={conditioning}", f"--step={step_ms}", "-o", str(out)]
        done = subprocess.run(cmd, capture_output=True, text=True, encoding="utf-8", errors="replace")
        if done.returncode != 0:
            raise RunFailed(f"remoto threshold-tracking exited with {done.returncode}:\n{done.stderr or done.stdout}")
        report = json.loads(out.read_text(encoding="utf-8"))
    return _read(report["axons"][0], report["engine"])


def _read(d: dict, engine: str) -> ThresholdTracking:
    return ThresholdTracking(
        axon=d["kind"].lower(), temperature_c=d["celsius"], step_ms=d["stepMs"], test_width_ms=d["testWidthMs"],
        conditioning=d["supramaximal"], engine=engine, strength_duration=_curve(d["strengthDuration"]),
        electrotonus=[Electrotonus(e["currentPercent"], e["durationMs"], *_curve(e["points"]))
                      for e in d["electrotonus"]],
        current_threshold=_curve(d["currentThreshold"]), recovery=_curve(d["recovery"]),
        measures={m["name"]: _value(m["value"]) for m in d["measures"]},
        units={m["name"]: m["unit"] for m in d["measures"]}, how={m["name"]: m["how"] for m in d["measures"]})


def _curve(points: list[dict]) -> tuple[np.ndarray, np.ndarray]:
    return np.array([p["x"] for p in points], float), np.array([_value(p["value"]) for p in points], float)


def _value(v: float | None) -> float:
    return math.nan if v is None else float(v)
