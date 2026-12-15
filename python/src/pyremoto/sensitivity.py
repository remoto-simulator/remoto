"""Global sensitivity of the measures of a run to the parameters of its scenario: the screening of
Morris and the variance-based indices of Sobol, with numpy only (issue #131).

A study has three steps. A design gives the parameters of each run; ``sweep_local`` runs it (its
``design`` argument takes the rows as they come); and the measures of the runs, in the order of the
design, give the indices::

    >>> from pyremoto import sweep_local
    >>> from pyremoto.sensitivity import morris_design, morris
    >>> bounds = {"settings.motoneuronLoss.SOL": (0.0, 0.9), "settings.reinnervation.SOL": (0.0, 1.0)}
    >>> design = morris_design(bounds, trajectories=10, seed=1)
    >>> rows = sweep_local("scenario.json", measures={"amp": "amp(emg-bruto-SOL,5,75,5)"},
    ...                    design=design.rows)
    >>> effects = morris(design, [row["amp"] for row in rows])

**Morris** (Morris, 1991, *Technometrics* 33:161–174) moves one parameter at a time along
``trajectories`` random paths through a grid of ``levels`` values per parameter, each path ``k + 1``
runs for ``k`` parameters. Each step gives an elementary effect: the change of the measure over the
change of the parameter, here per the whole range of the parameter, so that an effect is in the unit
of the measure. ``mu_star``, the mean of their absolute values (Campolongo, Cariboni and Saltelli,
2007, *Environ Model Softw* 22:1509–1518), ranks the parameters; ``sigma``, their standard
deviation, says how much the effect depends on where the step was taken (a curve, or an
interaction with another parameter). The trajectories are built as in Saltelli et al. (2008,
*Global Sensitivity Analysis: The Primer*, section 3.3), so every value stays inside its bounds.

**Sobol** indices split the variance of the measure among the parameters. The design is that of
Saltelli (2002) and Saltelli et al. (2010, *Comput Phys Commun* 181:259–270): two random matrices A
and B of ``n`` rows and, for each parameter i, the matrix A with the column i of B, ``n (k + 2)``
runs in all. The first-order index of i is the share of the variance that i explains alone
(estimator of Saltelli et al. 2010, their Table 2 (b)); the total index, the share that involves i
in any way, alone or with others (estimator of Jansen, 1999, their Table 2 (f)). A parameter whose
total index is near zero is one that the measure does not see. The confidence intervals come from
resampling the ``n`` rows (bootstrap percentiles). The samples are pseudo-random, from the numpy
generator of ``seed``, not a quasi-random sequence, so they need more rows for the same precision.

**The seed of the run.** A run of ReMoto is one sample of its random draws (``MODEL-NOTES.md``,
section 2.2), so the same parameters with another seed give another measure. In the Sobol design the
seed of each run is, by default, one more factor: its column of A and B holds the seed, and its
total index is the share of the variance of the measure that comes from the draws of the run, alone
or with the parameters. In the Morris design every run of a trajectory has the same seed, so that a
step changes the parameter and not the draws, and each trajectory has a seed of its own. Where a
change of a parameter changes the number of draws of a run (a step of the integration, the number
of neurons), the draws differ anyway, and the elementary effect then carries noise.

A measure that does not exist in a run (``nan``: no response in the window) leaves out the
elementary effects and the rows of the Sobol estimators that need it; ``n`` of each index counts
what was used.
"""

from __future__ import annotations

import math
from dataclasses import dataclass
from typing import Mapping, Sequence

import numpy as np

#: The column of a design that holds the seed of each run, as ``sweep_local`` reads it.
SEED = "seed"

#: The seeds that the Sobol design draws from, when the seed is a factor.
SEEDS = (1, 1_000_000)


@dataclass(frozen=True)
class Design:
    """The runs of a sensitivity study: ``rows`` is what ``sweep_local(design=...)`` takes.

    ``unit`` has the same runs in the unit cube, one column per parameter in the order of ``names``
    (and, in a Sobol design with the seed as a factor, a last column for it). ``n`` is the number of
    trajectories (Morris) or of rows of A and B (Sobol)."""

    method: str
    names: tuple[str, ...]
    bounds: tuple[tuple[float, float], ...]
    unit: np.ndarray
    rows: list[dict[str, float]]
    n: int
    levels: int | None = None
    seed_factor: bool = False

    @property
    def factors(self) -> tuple[str, ...]:
        """The factors of the indices: the parameters and, if it is one, the seed."""
        return self.names + ((SEED,) if self.seed_factor else ())


@dataclass(frozen=True)
class MorrisIndex:
    """The elementary effects of one parameter on one measure, per the whole range of the parameter:
    their mean ``mu``, the mean of their absolute values ``mu_star``, their standard deviation
    ``sigma`` (with n − 1) and how many there were, ``n``."""

    mu: float
    mu_star: float
    sigma: float
    n: int


@dataclass(frozen=True)
class SobolIndex:
    """The first-order and total indices of one factor on one measure, each with the bootstrap
    interval ``(low, high)``, and ``n``, the rows of A and B that the estimators used."""

    first: float
    first_ci: tuple[float, float]
    total: float
    total_ci: tuple[float, float]
    n: int


def morris_design(bounds: Mapping[str, tuple[float, float]], trajectories: int, *, levels: int = 4,
                  seed: int | None = None, run_seed: int = 1) -> Design:
    """The trajectories of Morris over ``bounds``, the address of each parameter (as ``sweep_local``
    takes it) to its lowest and highest value.

    ``levels`` is the number of values of the grid of each parameter, even; the step is
    ``levels / (2 (levels − 1))`` of the range (2/3 with 4 levels). ``seed`` draws the trajectories;
    the runs of trajectory t (from 0) have the seed ``run_seed + t``."""
    names, limits = _bounds(bounds)
    if trajectories < 2:
        raise ValueError(f"Morris needs 2 trajectories or more, to have a spread: {trajectories}")
    if levels < 2 or levels % 2:
        raise ValueError(f"the levels of the grid of Morris are an even number, 2 or more: {levels}")
    k = len(names)
    delta = levels / (2 * (levels - 1))
    base = np.arange(levels // 2) / (levels - 1)
    rng = np.random.default_rng(seed)
    lower = np.tril(np.ones((k + 1, k)), -1)
    ones = np.ones((k + 1, k))
    points, seeds = [], []
    for t in range(trajectories):
        start = rng.choice(base, size=k)
        signs = np.diag(rng.choice([-1.0, 1.0], size=k))
        order = np.eye(k)[rng.permutation(k)]
        steps = (delta / 2) * ((2 * lower - ones) @ signs + ones)
        points.append((start[np.newaxis, :] + steps) @ order)
        seeds += [run_seed + t] * (k + 1)
    unit = np.vstack(points)
    return Design("morris", names, limits, unit, _rows(names, limits, unit, seeds), trajectories,
                  levels=levels)


def morris(design: Design, measures: Sequence[float] | Mapping[str, Sequence[float]]
           ) -> dict[str, MorrisIndex] | dict[str, dict[str, MorrisIndex]]:
    """The indices of Morris of each parameter, from the measures of the runs of ``design`` in its
    order. A mapping of measures (name to the values of the runs) gives one result per measure."""
    if design.method != "morris":
        raise ValueError(f"these are the runs of a {design.method} design, not of Morris")
    if isinstance(measures, Mapping):
        return {name: morris(design, values) for name, values in measures.items()}
    y = _values(measures, len(design.rows))
    k = len(design.names)
    effects: list[list[float]] = [[] for _ in range(k)]
    for t in range(design.n):
        u = design.unit[t * (k + 1):(t + 1) * (k + 1)]
        v = y[t * (k + 1):(t + 1) * (k + 1)]
        for j in range(k):
            step = u[j + 1] - u[j]
            i = int(np.flatnonzero(step)[0])
            effect = (v[j + 1] - v[j]) / step[i]
            if math.isfinite(effect):
                effects[i].append(float(effect))
    out = {}
    for name, values in zip(design.names, effects):
        e = np.asarray(values)
        out[name] = MorrisIndex(float(e.mean()) if e.size else math.nan,
                                float(np.abs(e).mean()) if e.size else math.nan,
                                float(e.std(ddof=1)) if e.size > 1 else math.nan, int(e.size))
    return out


def sobol_design(bounds: Mapping[str, tuple[float, float]], n: int, *, seed: int | None = None,
                 seed_factor: bool = True, run_seed: int = 1,
                 seeds: tuple[int, int] = SEEDS) -> Design:
    """The runs of A, B and of each A with one column of B (Saltelli et al., 2010), ``n (k + 2)`` for
    ``k`` factors, over ``bounds`` (as in ``morris_design``).

    With ``seed_factor`` the seed of each run is a factor too, drawn evenly from ``seeds`` (both
    ends included); without it every run has ``run_seed``, and the indices are those of one
    realization of the draws. ``seed`` draws the design."""
    names, limits = _bounds(bounds)
    if n < 2:
        raise ValueError(f"the Sobol design needs 2 rows or more in A and B: {n}")
    if seeds[0] > seeds[1] or seeds[0] < 0:
        raise ValueError(f"the seeds go from a lowest to a highest one, 0 or more: {seeds}")
    k = len(names) + (1 if seed_factor else 0)
    rng = np.random.default_rng(seed)
    a = rng.random((n, k))
    b = rng.random((n, k))
    blocks = [a, b]
    for i in range(k):
        ab = a.copy()
        ab[:, i] = b[:, i]
        blocks.append(ab)
    unit = np.vstack(blocks)
    if seed_factor:
        low, high = seeds
        run_seeds = [low + min(int(u * (high - low + 1)), high - low) for u in unit[:, -1]]
    else:
        run_seeds = [run_seed] * len(unit)
    rows = _rows(names, limits, unit[:, :len(names)], run_seeds)
    return Design("sobol", names, limits, unit, rows, n, seed_factor=seed_factor)


def sobol(design: Design, measures: Sequence[float] | Mapping[str, Sequence[float]], *,
          bootstrap: int = 1000, confidence: float = 0.95, seed: int | None = None
          ) -> dict[str, SobolIndex] | dict[str, dict[str, SobolIndex]]:
    """The first-order and total indices of each factor of ``design`` (``design.factors``), from the
    measures of its runs in its order. A mapping of measures gives one result per measure.

    The variance is that of the runs of A and B together. ``bootstrap`` resamples the rows of A and
    B that many times for the interval of ``confidence``; 0 leaves the intervals out (``nan``)."""
    if design.method != "sobol":
        raise ValueError(f"these are the runs of a {design.method} design, not of Sobol")
    if isinstance(measures, Mapping):
        return {name: sobol(design, values, bootstrap=bootstrap, confidence=confidence, seed=seed)
                for name, values in measures.items()}
    if not 0 < confidence < 1:
        raise ValueError(f"the confidence is between 0 and 1: {confidence}")
    y = _values(measures, len(design.rows))
    n = design.n
    f_a, f_b = y[:n], y[n:2 * n]
    rng = np.random.default_rng(seed)
    out = {}
    for i, name in enumerate(design.factors):
        f_ab = y[(2 + i) * n:(3 + i) * n]
        keep = np.isfinite(f_a) & np.isfinite(f_b) & np.isfinite(f_ab)
        a, b, ab = f_a[keep], f_b[keep], f_ab[keep]
        first, total = _indices(a, b, ab)
        first_ci = total_ci = (math.nan, math.nan)
        if bootstrap > 0 and a.size > 1:
            draws = np.array([_indices(a[s], b[s], ab[s])
                              for s in (rng.integers(0, a.size, a.size) for _ in range(bootstrap))])
            tail = (1 - confidence) / 2 * 100
            first_ci = tuple(float(q) for q in np.nanpercentile(draws[:, 0], [tail, 100 - tail]))
            total_ci = tuple(float(q) for q in np.nanpercentile(draws[:, 1], [tail, 100 - tail]))
        out[name] = SobolIndex(first, first_ci, total, total_ci, int(a.size))
    return out


def _indices(a: np.ndarray, b: np.ndarray, ab: np.ndarray) -> tuple[float, float]:
    """The first-order index (Saltelli et al., 2010) and the total one (Jansen, 1999)."""
    if a.size < 2:
        return math.nan, math.nan
    variance = float(np.var(np.concatenate([a, b]), ddof=1))
    if not variance > 0:
        return math.nan, math.nan
    first = float(np.mean(b * (ab - a))) / variance
    total = float(np.mean((a - ab) ** 2)) / 2 / variance
    return first, total


def _bounds(bounds: Mapping[str, tuple[float, float]]) -> tuple[tuple[str, ...], tuple[tuple[float, float], ...]]:
    if not bounds:
        raise ValueError("a sensitivity study needs at least one parameter")
    names, limits = [], []
    for name, pair in bounds.items():
        if name == SEED:
            raise ValueError("the seed is not a parameter with bounds: the Sobol design draws it (seed_factor)")
        low, high = (float(v) for v in pair)
        if not (math.isfinite(low) and math.isfinite(high) and low < high):
            raise ValueError(f"the bounds of {name!r} go from a lower to a higher finite value: {pair}")
        names.append(name)
        limits.append((low, high))
    return tuple(names), tuple(limits)


def _rows(names: Sequence[str], limits: Sequence[tuple[float, float]], unit: np.ndarray,
          seeds: Sequence[int]) -> list[dict[str, float]]:
    rows = []
    for u, run_seed in zip(unit, seeds):
        row = {name: low + float(x) * (high - low) for name, (low, high), x in zip(names, limits, u)}
        row[SEED] = int(run_seed)
        rows.append(row)
    return rows


def _values(measures: Sequence[float], runs: int) -> np.ndarray:
    y = np.asarray([math.nan if v is None else float(v) for v in measures], dtype=float)
    if y.size != runs:
        raise ValueError(f"the design has {runs} runs, and there are {y.size} measures")
    return y
