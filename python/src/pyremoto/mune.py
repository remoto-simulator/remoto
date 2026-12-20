"""Estimates of the number of motor units, the MUNE and the MUNIX of the clinic, against a known number.

In a person nobody knows how many motor units a muscle has; in ReMoto the number is a parameter, so
each estimate can be set against it (issue #127; "The estimates of the number of motor units" in
MODEL-NOTES.md). The protocol is the **CMAP scan**: hundreds of stimuli on the nerve, from below the
lowest threshold to above the highest, with the size of the M wave of each (:func:`cmap_scan`). With
``nerveStimulus.<nerve>.thresholdFluctuation`` the threshold of each axon changes from one stimulus to
the next, as in a person, and the units alternate. Three estimates:

- :func:`incremental_mune`, the incremental stimulation of McComas et al. (1971, J Neurol Neurosurg
  Psychiatry 34:121), as Rashidipour and Chan (2008, Can J Neurol Sci 35:153) describe it: the
  largest M wave over the mean of the first steps;
- :func:`staircase_mune`, the number of steps that the whole scan needs, with the criterion of the
  StairFit of Chen, Lu, Zong, Li and Zhou (2023, IEEE J Biomed Health Inform 27:1579), the published
  algorithm open to read; the MScanFit of Bostock (2016, Muscle Nerve 53:889) is a program, whose
  license the articles read do not give, and is not here;
- :func:`munix`, the Motor Unit Number Index of Nandedkar, Barkhaus and Stålberg (2010, Muscle Nerve
  42:798), from the largest M wave and the surface EMG of voluntary contractions, with the equations
  of Li, Rymer and Zhou (2012, IEEE Trans Neural Syst Rehabil Eng 20:297). It is an index, not a count:
  compare its relative change, not its value.
"""

from __future__ import annotations

import math
from dataclasses import dataclass
from pathlib import Path
from typing import Any, Iterable, Sequence

import numpy as np

from .analysis import PowerLaw, _series, power_law
from .scenario import Scenario
from .sweep import sweep_local

__all__ = ["cmap_scan", "CmapScan", "incremental_mune", "IncrementalMune", "staircase_mune", "StaircaseMune",
           "munix", "Munix"]


# ---------------------------------------------------------------------------- the CMAP scan


@dataclass(frozen=True)
class CmapScan:
    """The size of the M wave against the intensity of the stimulus, in the order of the stimuli.

    ``intensities`` in mA, ``responses`` in the unit of the EMG (mV). ``maximum`` is the largest M
    wave, the mean of the responses to the 5% strongest stimuli (one at least), which a scan that goes
    past the highest threshold holds on its plateau.
    """

    intensities: np.ndarray
    responses: np.ndarray

    def __post_init__(self) -> None:
        x, y = np.asarray(self.intensities, dtype=float), np.asarray(self.responses, dtype=float)
        if x.ndim != 1 or x.shape != y.shape or x.size < 2:
            raise ValueError(f"a scan is two lists of the same length, two stimuli or more: {x.shape} and {y.shape}")
        if not (np.isfinite(x).all() and np.isfinite(y).all()):
            raise ValueError("the intensities and the responses of a scan are finite numbers")
        object.__setattr__(self, "intensities", x)
        object.__setattr__(self, "responses", y)

    @property
    def maximum(self) -> float:
        """The largest M wave: the mean response to the 5% strongest stimuli."""
        top = np.argsort(self.intensities, kind="stable")[-max(1, round(0.05 * self.intensities.size)):]
        return float(self.responses[top].mean())

    def with_noise(self, sd: float, rng: np.random.Generator) -> "CmapScan":
        """The same scan with a Gaussian noise of ``sd`` on each response, the noise of the recording."""
        if not sd >= 0:
            raise ValueError(f"the standard deviation of the noise is 0 or more: {sd}")
        return CmapScan(self.intensities, self.responses + rng.normal(0, sd, self.responses.size))


def cmap_scan(scenario: Scenario, nerve: str, output: str, intensities: Sequence[float] | Iterable[float], *,
              window_ms: tuple[float, float] | None = None, duration_ms: float | None = None, seed: int | None = None,
              out: str | Path | None = None, jar: str | Path | None = None,
              java: str | Path | None = None) -> CmapScan:
    """Stimulates ``nerve`` once at each of the ``intensities`` (mA) and measures the M wave of each.

    The scenario has the nerve on, with one pulse; each stimulus is a run of its own, a row of a
    ``design`` of :func:`~pyremoto.sweep_local`, so nothing is left of the stimulus before. The runs
    have the seeds ``seed``, ``seed + 1``... (by default from the seed of the scenario on), which draw
    the fluctuation of the thresholds, and the same subject: ``settings["subjectSeed"]``, or the seed of
    the scenario when it has none. ``output`` is the EMG to measure (``"emg-bruto-TA"``) and the
    response its peak to peak in ``window_ms`` (by default the whole run).

    >>> s = Scenario.load("scenarios/projectfr-h-reflex-m-wave.json")
    >>> s.settings["nerveStimulus"] = {"PTN": {"thresholdFluctuation": 0.0165}}
    >>> scan = cmap_scan(s, "PTN", "emg-bruto-SOL", np.linspace(10, 22, 500), window_ms=(5, 25))
    >>> staircase_mune(scan).units
    """
    levels = [float(x) for x in intensities]
    if len(levels) < 2:
        raise ValueError("a scan needs two intensities or more")
    if any(not (math.isfinite(x) and x >= 0) for x in levels):
        raise ValueError("the intensities of a scan are in mA, 0 or more")
    s = scenario.copy()
    rows = [r for r in s.table("NERVE") if r["CD_NERVE"] == nerve]
    if not rows:
        raise KeyError(f"no nerve {nerve!r} in the table NERVE; nerves: {[r['CD_NERVE'] for r in s.table('NERVE')]}")
    if not int(rows[0]["ACTIVE"]):
        raise ValueError(f"the nerve {nerve} is off in the scenario (ACTIVE = 0 in the table NERVE)")
    s.settings.setdefault("subjectSeed", s.seed)
    first = s.seed if seed is None else int(seed)
    start, end = window_ms if window_ms is not None else (0.0, s.duration_ms if duration_ms is None else duration_ms)
    address = f"NERVE:CD_NERVE={nerve}:PEAK"
    rows = sweep_local(s, design=[{address: x, "seed": first + i} for i, x in enumerate(levels)],
                       measures={"response": f"p2p({output},{start:g},{end:g})"}, duration_ms=duration_ms,
                       out=out, jar=jar, java=java)
    return CmapScan(np.array(levels), np.array([row["response"] for row in rows]))


# ---------------------------------------------------------------------------- incremental stimulation


@dataclass(frozen=True)
class IncrementalMune:
    """An incremental estimate: ``units`` = ``maximum`` / ``mean_step``.

    ``steps`` is how many steps were counted (fewer than asked when the scan ends first) and
    ``mean_step`` the size of the last of them over their number, the mean unit of the method.
    """

    units: float
    steps: int
    mean_step: float
    maximum: float


def incremental_mune(scan: CmapScan, *, steps: int = 10, smallest_step: float = 0.015,
                     maximum: float | None = None) -> IncrementalMune:
    """The incremental estimate of the number of motor units: the largest M wave over the mean of the first steps.

    Going up in intensity, each response larger than every one before by ``smallest_step`` or more is a
    new step, taken as one more unit; after ``steps`` of them, the mean unit is the size of the last
    response over their number, and the estimate is the largest M wave (``scan.maximum``, or
    ``maximum``) over it. ``steps`` is 10 in the example of McComas et al. (1971) that Rashidipour and
    Chan (2008) reproduce; ``smallest_step`` (mV) is what an operator still tells from the noise, here
    the 15 µV of :func:`staircase_mune`, a choice and not a value of either article.

    When the threshold of the axons fluctuates, another unit may answer in the place of the one before,
    the alternation, and each combination counts as a step: the estimate then goes up.
    """
    if steps < 1:
        raise ValueError(f"the steps to count are 1 or more: {steps}")
    if not smallest_step > 0:
        raise ValueError(f"the smallest step is above 0: {smallest_step}")
    largest = scan.maximum if maximum is None else float(maximum)
    counted, level = 0, 0.0
    for i in np.argsort(scan.intensities, kind="stable"):
        if scan.responses[i] - level >= smallest_step:
            level = float(scan.responses[i])
            counted += 1
            if counted == steps:
                break
    if counted == 0:
        return IncrementalMune(math.nan, 0, math.nan, largest)
    return IncrementalMune(largest / (level / counted), counted, level / counted, largest)


# ---------------------------------------------------------------------------- the staircase of the whole scan


@dataclass(frozen=True)
class StaircaseMune:
    """The staircase that fits a scan: ``units`` steps, ``levels`` the height of each stair (``units`` + 1).

    ``error`` is the mean distance of the responses to the nearest stair, in the unit of the EMG.
    """

    units: int
    levels: np.ndarray
    error: float


def staircase_mune(scan: CmapScan, *, tolerance: float = 0.015, search: str = "local",
                   largest: int | None = None) -> StaircaseMune:
    """The smallest number of steps whose staircase passes within ``tolerance`` of the scan, on average.

    The criterion of the StairFit of Chen et al. (2023): ``units + 1`` stairs are placed where the mean
    distance from each response to the nearest stair is smallest, and the estimate is the smallest number
    of steps with that distance below ``tolerance``, three times the noise of the recording, which they
    take as 5 µV: 15 µV (0.015 in the mV of ReMoto). Only the heights of the stairs matter for the count,
    not the order of the stimuli. The model has no alternation: each combination of units that alternate
    is one more height to pass by.

    ``search`` is how the heights are found, and the count depends on it:

    - ``"local"``, the default: from evenly spaced stairs, each goes to the median of the responses
      nearest to it, until none moves. In the simulations of Chen et al., with their 20, 50, 100 and 150
      units, it counts 17, 40, 91 and 128 (means of 20 scans made here), and their numerical search, as
      published, 18, 53, 105 and 149;
    - ``"exact"``: the smallest distance there is, by dynamic programming. It spends the stairs where
      they save most and passes over the small steps: 11, 27, 53 and 77 in the same scans.

    ``largest`` stops the search (by default, one stair per response); beyond it, a ``ValueError``.
    """
    if not tolerance > 0:
        raise ValueError(f"the tolerance is above 0: {tolerance}")
    if search not in ("local", "exact"):
        raise ValueError(f"the search is 'local' or 'exact': {search!r}")
    y = np.sort(scan.responses)
    n = y.size
    limit = n - 1 if largest is None else min(int(largest), n - 1)
    if limit < 0:
        raise ValueError(f"the largest number of units is 0 or more: {largest}")
    total = np.concatenate([[0.0], np.cumsum(y)])
    stairs = _local_stairs if search == "local" else _exact_stairs
    found = stairs(y, total, tolerance, limit)
    if found is None:
        raise ValueError(f"no staircase of {limit} steps or fewer passes within {tolerance:g} of the scan")
    return StaircaseMune(found.size - 1, found, float(np.abs(y[:, None] - found[None, :]).min(1).mean()))


def _distance(y: np.ndarray, total: np.ndarray, i: Any, j: Any) -> np.ndarray:
    """The sum of the distances of ``y[i..j]`` (ordered, both ends in) to its median."""
    middle = (i + j) // 2
    return (y[middle] * (middle - i + 1) - (total[middle + 1] - total[i])
            + (total[j + 1] - total[middle + 1]) - y[middle] * (j - middle))


def _local_stairs(y: np.ndarray, total: np.ndarray, tolerance: float, limit: int) -> np.ndarray | None:
    for units in range(limit + 1):
        levels = np.linspace(y[0], y[-1], units + 1) if units else np.array([y[(y.size - 1) // 2]])
        while True:
            edges = np.concatenate([[0], np.searchsorted(y, (levels[1:] + levels[:-1]) / 2), [y.size]])
            some = edges[1:] > edges[:-1]
            moved = levels.copy()
            moved[some] = y[(edges[:-1][some] + edges[1:][some] - 1) // 2]
            if np.array_equal(moved, levels):
                break
            levels = moved
        if _distance(y, total, edges[:-1][some], edges[1:][some] - 1).sum() / y.size < tolerance:
            return levels
    return None


def _exact_stairs(y: np.ndarray, total: np.ndarray, tolerance: float, limit: int) -> np.ndarray | None:
    n = y.size
    i, j = np.arange(n)[:, None], np.arange(n)[None, :]
    cost = np.where(i <= j, _distance(y, total, i, j), np.inf)
    best = cost[0]                     # best[j]: the responses 0..j with the stairs so far
    starts: list[np.ndarray] = []      # starts[k][j]: where the last of k + 2 stairs begins
    while not best[-1] / n < tolerance:
        if len(starts) == limit:
            return None
        together = np.concatenate([[np.inf], best[:-1]])[:, None] + cost
        start = np.argmin(together, axis=0)
        best = together[start, np.arange(n)]
        starts.append(start)
    levels, end = [], n - 1
    for start in reversed(starts):
        begin = int(start[end])
        levels.append(float(y[(begin + end) // 2]))
        end = begin - 1
    levels.append(float(y[end // 2]))
    return np.array(levels[::-1])


# ---------------------------------------------------------------------------- the index


@dataclass(frozen=True)
class Munix:
    """The Motor Unit Number Index: ``munix``, and ``musix``, the largest M wave over it.

    ``areas`` (in the unit of the EMG times ms) and ``icmuc`` are the area and the ideal case motor unit
    count of every epoch of the contractions, ``accepted`` the epochs that went into ``fit``, the power
    law of ``icmuc`` against ``areas`` (see :class:`~pyremoto.PowerLaw`). ``musix`` is in the unit of
    the EMG, the peak to peak of the largest M wave over the index.
    """

    munix: float
    musix: float
    areas: np.ndarray
    icmuc: np.ndarray
    accepted: np.ndarray
    fit: PowerLaw


def munix(m_wave: Any, contractions: Iterable[Any], *, epoch_ms: float = 300.0, area: float = 20.0,
          smallest_area: float = 20.0, largest_icmuc: float | None = 100.0, smallest_ratio: float = 1.0) -> Munix:
    """The Motor Unit Number Index, from the largest M wave and the EMG of contractions at several forces.

    ``m_wave`` and each of the ``contractions`` is a :class:`~pyremoto.Series` or a pair ``(times_ms,
    values)`` of the same EMG, without an offset, with nothing but the response, or the steady
    contraction, inside (see :meth:`~pyremoto.Run.series`). Each contraction is cut in epochs of
    ``epoch_ms``, and each epoch gives

        ICMUC = (power of the M wave × area of the epoch) / (area of the M wave × power of the epoch)

    with the area the integral of the rectified signal and the power that of its square: if every unit
    had the same potential and no two overlapped in the contraction, ICMUC would be the number of units
    (Li et al., 2012). With the overlap it falls as the force grows, and the index is the power law of
    ICMUC against the area of the epoch, fitted on the logarithms, at an area of ``area``, 20 mV·ms. An
    epoch goes into the fit with an area above ``smallest_area``, an ICMUC below ``largest_icmuc``
    (``None``: no limit) and an area above ``smallest_ratio`` times that of the M wave: 20 mV·ms, 100
    and 1, the criteria of Zhou, Li and Rymer (2012, Med Eng Phys 34:1209) and Boulay et al. (2025,
    Muscle Nerve 72:625). The area grows with the length of the epoch, and so does where on the curve
    20 mV·ms falls: 300 ms is the window of Boulay et al.
    """
    mt, mv = _series(m_wave)
    m_area, m_power = _area_and_power(mt, mv)
    if not m_area > 0:
        raise ValueError("the M wave is zero in the whole of its series")
    if not epoch_ms > 0:
        raise ValueError(f"the epoch is longer than 0 ms: {epoch_ms}")
    areas, counts = [], []
    for contraction in contractions:
        t, v = _series(contraction)
        step = float(t[1] - t[0]) if t.size > 1 else math.nan
        length = round(epoch_ms / step) if step > 0 else 0
        if length < 2 or t.size < length:
            raise ValueError(f"a contraction is shorter than the epoch of {epoch_ms:g} ms")
        for k in range(t.size // length):
            part = slice(k * length, (k + 1) * length)
            a, p = _area_and_power(t[part], v[part])
            areas.append(a)
            counts.append(m_power * a / (m_area * p) if p > 0 else math.nan)
    if not areas:
        raise ValueError("the index needs at least one contraction")
    x, y = np.array(areas), np.array(counts)
    accepted = np.isfinite(y) & (x > smallest_area) & (x / m_area > smallest_ratio)
    if largest_icmuc is not None:
        accepted &= y < largest_icmuc
    if np.count_nonzero(accepted) < 3:
        raise ValueError(f"{np.count_nonzero(accepted)} of {x.size} epochs meet the criteria, and the power law"
                         " needs three or more")
    fit = power_law(x[accepted], y[accepted])
    value = float(fit(area))
    return Munix(value, float(np.ptp(mv)) / value, x, y, accepted, fit)


def _area_and_power(times: np.ndarray, values: np.ndarray) -> tuple[float, float]:
    step = float(times[1] - times[0]) if times.size > 1 else 0.0
    return float(np.abs(values).sum() * step), float(np.square(values).sum() * step)
