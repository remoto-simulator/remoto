"""The parameters of a scenario from the measures of an exam: simulation-based inference with a
surrogate of ReMoto, with numpy only (issue #112).

A study has four steps::

    >>> from pyremoto import sweep_local
    >>> from pyremoto.inference import prior_design, fit_surrogate, Bank
    >>> bounds = {"settings.motoneuronLoss.SOL": (0.0, 0.9), "settings.reinnervation.SOL": (0.0, 1.0)}
    >>> design = prior_design(bounds, 2000, seed=1)                  # 1. runs drawn from the prior
    >>> rows = sweep_local("exam.json", measures={"amp": "amp(emg-bruto-SOL,5,70,5)"},
    ...                    design=design.rows)                       # 2. ReMoto runs them
    >>> surrogate = fit_surrogate(design.rows, rows, bounds, ["amp"], seed=1)   # 3. the surrogate
    >>> posterior = Bank(surrogate, seed=1).posterior({"amp": 3.1}, noise={"amp": 0.236})  # 4.
    >>> posterior.interval(0.9)              # the 90% interval of each parameter
    >>> posterior.draw(10, seed=1)           # rows to run again in ReMoto

**The method.** Emulator-based Bayesian inference: the parameters θ have a uniform prior over their
bounds; a surrogate gives the measures of an exam at any θ in microseconds; the measure of the exam
is that of the run times the noise of an exam; and the posterior of θ given the measures of one
person comes from importance sampling over a bank of draws of the prior. The surrogate is a neural
network (two hidden layers of tanh units, trained with Adam on the logarithm of the measures, the
weights kept at the epoch of least error on a held-out part of the runs). Its error on that part
enters the likelihood together with the noise of the exam, so that a measure the surrogate
predicts poorly weighs less.

The noise of an exam is multiplicative and log-normal: a measure ``y`` of a run is observed as
``y · exp(σ ε)``, ε standard normal, with ``σ² = log(1 + cv²)``, so that ``cv`` is the coefficient of
variation of repeated exams of one person (the standard deviation over the mean, as studies of
test-retest report it). The likelihood of the logarithms of the measures is normal with variance
``σ² + e²``, ``e`` the error of the surrogate on the held-out runs, the measures independent.
Every measure must then be positive: an absent response (an amplitude of 0) has no logarithm.

**What it does not do.** The prior is uniform over the bounds and nothing else. A parameter that the
measures do not see keeps the prior as its posterior: the inference does not pretend otherwise, and
``recovery`` measures it. A conclusion drawn from the surrogate is checked in ReMoto: ``draw`` gives
rows of the posterior for ``sweep_local(design=...)``.

**The recovery test.** ``recovery`` takes runs of known parameters that the surrogate did not see,
adds the noise of the exam to their measures, and asks whether the central interval of each level
holds the true value as often as the level says (the coverage, as in the simulation-based
calibration of Talts et al., 2018, arXiv:1804.06788), and how much narrower the posterior is than
the prior (the contraction, Schad, Betancourt and Vasishth, 2021, *Psychol Methods* 26:103–126).
"""

from __future__ import annotations

import json
import math
from dataclasses import dataclass, field
from pathlib import Path
from typing import Mapping, Sequence

import numpy as np

from .sensitivity import SEED, SEEDS, Design

#: The width of the band of a coverage, in standard errors of a binomial proportion (99%).
COVERAGE_Z = 2.576


def prior_design(bounds: Mapping[str, tuple[float, float]], n: int, *, seed: int | None = None) -> Design:
    """``n`` runs with parameters drawn uniformly over ``bounds`` (the address of each parameter, as
    ``sweep_local`` takes it, to its lowest and highest value), each with a seed of its own drawn
    from 1 to 1,000,000: the runs that train a surrogate and test it. ``seed`` draws them."""
    names, limits = _bounds(bounds)
    rng = np.random.default_rng(seed)
    unit = rng.random((n, len(names)))
    seeds = rng.integers(SEEDS[0], SEEDS[1] + 1, n)
    rows = [{name: float(lo + u * (hi - lo)) for name, (lo, hi), u in zip(names, limits, point)}
            | {SEED: int(s)} for point, s in zip(unit, seeds)]
    return Design("prior", names, limits, unit, rows, n)


@dataclass(frozen=True)
class Surrogate:
    """A neural network that gives the logarithm of each measure from the parameters.

    ``error`` is, for each measure, the root mean square of the error of the logarithm on the
    held-out runs: 0.05 is about 5% of the measure. ``epoch`` is the epoch whose weights were kept."""

    names: tuple[str, ...]
    bounds: tuple[tuple[float, float], ...]
    measures: tuple[str, ...]
    weights: tuple[np.ndarray, ...]
    centre: np.ndarray
    scale: np.ndarray
    error: np.ndarray
    epoch: int
    n_train: int
    n_held_out: int
    settings: dict = field(default_factory=dict)

    def log_unit(self, unit: np.ndarray) -> np.ndarray:
        """The logarithms of the measures at points of the unit cube (one row per point, one column
        per parameter in the order of ``names``)."""
        out, _ = _forward(self.weights, 2 * np.asarray(unit, dtype=float) - 1)
        return out * self.scale + self.centre

    def predict(self, rows: Sequence[Mapping[str, float]]) -> list[dict[str, float]]:
        """The measures that the surrogate gives for rows of parameters."""
        values = np.exp(self.log_unit(self.to_unit(rows)))
        return [dict(zip(self.measures, map(float, v))) for v in values]

    def to_unit(self, rows: Sequence[Mapping[str, float]]) -> np.ndarray:
        """Rows of parameters in the unit cube of ``bounds``."""
        return np.array([[(row[name] - lo) / (hi - lo) for name, (lo, hi) in zip(self.names, self.bounds)]
                         for row in rows], dtype=float)

    def save(self, path: str | Path) -> None:
        """Writes the surrogate to a ``.npz`` file that ``Surrogate.load`` reads."""
        meta = {"names": self.names, "bounds": self.bounds, "measures": self.measures, "epoch": self.epoch,
                "n_train": self.n_train, "n_held_out": self.n_held_out, "settings": self.settings}
        arrays = {f"w{i}": w for i, w in enumerate(self.weights)}
        with open(path, "wb") as f:
            np.savez(f, meta=json.dumps(meta), centre=self.centre, scale=self.scale, error=self.error, **arrays)

    @classmethod
    def load(cls, path: str | Path) -> "Surrogate":
        with np.load(path, allow_pickle=False) as data:
            meta = json.loads(str(data["meta"]))
            weights = tuple(data[f"w{i}"] for i in range(sum(1 for k in data.files if k.startswith("w"))))
            return cls(tuple(meta["names"]), tuple(tuple(b) for b in meta["bounds"]), tuple(meta["measures"]),
                       weights, data["centre"], data["scale"], data["error"], meta["epoch"], meta["n_train"],
                       meta["n_held_out"], meta["settings"])


def fit_surrogate(params: Sequence[Mapping[str, float]], measured: Sequence[Mapping[str, float]],
                  bounds: Mapping[str, tuple[float, float]], measures: Sequence[str], *,
                  hidden: Sequence[int] = (64, 64), epochs: int = 4000, rate: float = 3e-3,
                  decay: float = 1e-5, held_out: float = 0.2, every: int = 25,
                  seed: int | None = None) -> Surrogate:
    """Trains a surrogate of ``measures`` on runs: ``params`` are their parameters (the rows of a
    design, or any rows with the names of ``bounds``) and ``measured`` their measures, in the same
    order (the rows of ``sweep_local``). A run in which a measure is missing, not finite or not
    positive is left out.

    The last ``held_out`` part of the runs that are kept is not trained on: it chooses the epoch and
    gives the error. ``seed`` draws the initial weights; the same runs and the same arguments give
    the same surrogate. ``decay`` is the L2 penalty of the weights, ``rate`` the step of Adam."""
    names, limits = _bounds(bounds)
    measures = tuple(measures)
    if len(params) != len(measured):
        raise ValueError(f"{len(params)} rows of parameters for {len(measured)} rows of measures")
    x, y = [], []
    for p, m in zip(params, measured):
        values = [m.get(k) for k in measures]
        if all(isinstance(v, (int, float)) and math.isfinite(v) and v > 0 for v in values):
            x.append([(p[name] - lo) / (hi - lo) for name, (lo, hi) in zip(names, limits)])
            y.append(np.log(values))
    x, y = 2 * np.array(x, dtype=float) - 1, np.array(y, dtype=float)
    cut = len(x) - int(round(held_out * len(x)))
    if cut < 2 or cut == len(x):
        raise ValueError(f"{len(x)} usable runs: too few to train on and to hold out {held_out:g} of them")
    centre, scale = y[:cut].mean(axis=0), y[:cut].std(axis=0)
    scale[scale == 0] = 1.0
    z = (y - centre) / scale
    sizes = (len(names), *hidden, len(measures))
    weights, epoch = _train(x[:cut], z[:cut], x[cut:], z[cut:], sizes, epochs, rate, decay, every, seed)
    out, _ = _forward(weights, x[cut:])
    error = np.sqrt(np.mean(((out - z[cut:]) * scale) ** 2, axis=0))
    settings = {"hidden": list(hidden), "epochs": epochs, "rate": rate, "decay": decay, "held_out": held_out,
                "every": every, "seed": seed, "left_out": len(params) - len(x)}
    return Surrogate(names, limits, measures, weights, centre, scale, error, epoch, cut, len(x) - cut, settings)


@dataclass(frozen=True)
class Posterior:
    """Weighted draws of the prior: ``samples`` has one row per draw and one column per parameter in
    the order of ``names``, ``weights`` sum to 1. ``ess`` is the effective sample size of the weights
    (Kish): below a few hundred the intervals are not to be trusted, and a bank of more draws helps."""

    names: tuple[str, ...]
    samples: np.ndarray
    weights: np.ndarray
    order: np.ndarray | None = field(default=None, repr=False, compare=False)

    @property
    def ess(self) -> float:
        return float(1.0 / np.sum(self.weights ** 2))

    def mean(self) -> dict[str, float]:
        return dict(zip(self.names, map(float, self.weights @ self.samples)))

    def sd(self) -> dict[str, float]:
        mean = self.weights @ self.samples
        return dict(zip(self.names, map(float, np.sqrt(self.weights @ (self.samples - mean) ** 2))))

    def quantile(self, q: float) -> dict[str, float]:
        return {name: float(v[0]) for name, v in self.quantiles([q]).items()}

    def quantiles(self, qs: Sequence[float]) -> dict[str, np.ndarray]:
        """The weighted quantiles ``qs`` of each parameter, at once."""
        order = np.argsort(self.samples, axis=0, kind="stable") if self.order is None else self.order
        out = {}
        for i, name in enumerate(self.names):
            v, w = self.samples[order[:, i], i], self.weights[order[:, i]]
            kept = w > 0
            v, w = v[kept], w[kept]
            out[name] = np.interp(np.asarray(qs, dtype=float), np.cumsum(w) - 0.5 * w, v)
        return out

    def interval(self, level: float) -> dict[str, tuple[float, float]]:
        """The central interval of each parameter that holds ``level`` of the posterior."""
        return self.intervals([level])[level]

    def intervals(self, levels: Sequence[float]) -> dict[float, dict[str, tuple[float, float]]]:
        """The central intervals of several levels, at once."""
        qs = [q for level in levels for q in ((1 - level) / 2, (1 + level) / 2)]
        values = self.quantiles(qs)
        return {level: {name: (float(values[name][2 * k]), float(values[name][2 * k + 1])) for name in self.names}
                for k, level in enumerate(levels)}

    def draw(self, n: int, *, seed: int | None = None, run_seed: int = 1) -> list[dict[str, float]]:
        """``n`` rows of the posterior, drawn with their weights, for ``sweep_local(design=...)``: the
        run of row i has the seed ``run_seed + i``."""
        rng = np.random.default_rng(seed)
        picked = rng.choice(len(self.weights), size=n, p=self.weights)
        return [dict(zip(self.names, map(float, self.samples[i]))) | {SEED: run_seed + k}
                for k, i in enumerate(picked)]


class Bank:
    """Draws of the uniform prior over the bounds of a surrogate, with the logarithms of the measures
    that the surrogate gives at each: the posterior of any measures is then a reweighting of the same
    draws. ``seed`` draws them."""

    def __init__(self, surrogate: Surrogate, draws: int = 200_000, *, seed: int | None = None):
        self.surrogate = surrogate
        rng = np.random.default_rng(seed)
        self.unit = rng.random((draws, len(surrogate.names)))
        lo = np.array([b[0] for b in surrogate.bounds])
        hi = np.array([b[1] for b in surrogate.bounds])
        self.samples = lo + self.unit * (hi - lo)
        self.order = np.argsort(self.samples, axis=0, kind="stable")
        self.log = np.concatenate([surrogate.log_unit(self.unit[i:i + 50_000])
                                   for i in range(0, draws, 50_000)])

    def posterior(self, observed: Mapping[str, float], noise: Mapping[str, float]) -> Posterior:
        """The posterior of the parameters given ``observed``, some or all of the measures of the
        surrogate, each with the coefficient of variation of its exam in ``noise``."""
        columns, values, variances = [], [], []
        for name, value in observed.items():
            if name not in self.surrogate.measures:
                raise ValueError(f"{name!r} is not a measure of the surrogate: {', '.join(self.surrogate.measures)}")
            if name not in noise:
                raise ValueError(f"{name!r} has no noise: give its coefficient of variation in noise")
            if not (math.isfinite(value) and value > 0):
                raise ValueError(f"{name!r} is {value}: the inference takes positive measures")
            j = self.surrogate.measures.index(name)
            columns.append(j)
            values.append(math.log(value))
            variances.append(math.log1p(noise[name] ** 2) + float(self.surrogate.error[j]) ** 2)
        if not columns:
            raise ValueError("no measure observed")
        residual = (self.log[:, columns] - np.array(values)) ** 2 / np.array(variances)
        log_weight = -0.5 * residual.sum(axis=1)
        w = np.exp(log_weight - log_weight.max())
        return Posterior(self.surrogate.names, self.samples, w / w.sum(), self.order)


def add_noise(measures: Mapping[str, float], noise: Mapping[str, float], rng: np.random.Generator) -> dict[str, float]:
    """The measures of a run as an exam would give them: each measure of ``noise`` times
    ``exp(σ ε)``, with ``σ² = log(1 + cv²)``; the others as they are."""
    return {name: (value * math.exp(math.sqrt(math.log1p(noise[name] ** 2)) * rng.standard_normal())
                   if name in noise else value) for name, value in measures.items()}


@dataclass(frozen=True)
class RecoveryIndex:
    """How one parameter came back over the cases of a recovery test.

    ``coverage`` gives, for each level, the share of the cases whose central interval of that level
    held the true value, and ``band`` the range in which it falls 99% of the time if the posterior is
    right (a binomial proportion of ``n`` cases, normal approximation). ``contraction`` is 1 minus
    the mean variance of the posterior over that of the prior: 0 when the measures say nothing of
    the parameter, 1 when they fix it. ``error`` is the root mean square of the posterior mean minus
    the true value, in the unit of the parameter, and ``prior_error`` that of the prior mean, for
    comparison."""

    coverage: dict[float, float]
    band: dict[float, tuple[float, float]]
    contraction: float
    error: float
    prior_error: float
    n: int

    @property
    def calibrated(self) -> bool:
        """Whether every coverage is inside its band."""
        return all(self.band[level][0] <= c <= self.band[level][1] for level, c in self.coverage.items())


@dataclass(frozen=True)
class Recovery:
    """The result of ``recovery``: an index per parameter, the smallest and the median effective
    sample size of the posteriors, and one row per case with the true value, the posterior mean, its
    standard deviation and the interval of each level."""

    parameters: dict[str, RecoveryIndex]
    ess_min: float
    ess_median: float
    cases: list[dict[str, float]]


def recovery(bank: Bank, truths: Sequence[Mapping[str, float]], observations: Sequence[Mapping[str, float]],
             noise: Mapping[str, float], *, levels: Sequence[float] = (0.5, 0.8, 0.9, 0.95)) -> Recovery:
    """The recovery test: ``truths`` are the parameters of runs that the surrogate was not trained on,
    ``observations`` their measures with the noise of the exam (``add_noise``), in the same order;
    the posterior of each case is that of the measures of ``noise``."""
    if len(truths) != len(observations):
        raise ValueError(f"{len(truths)} truths for {len(observations)} observations")
    names, bounds = bank.surrogate.names, bank.surrogate.bounds
    inside = {name: {level: 0 for level in levels} for name in names}
    variance = {name: [] for name in names}
    squared = {name: [] for name in names}
    prior_squared = {name: [] for name in names}
    ess, cases = [], []
    for k, (truth, observed) in enumerate(zip(truths, observations)):
        posterior = bank.posterior({m: observed[m] for m in noise}, noise)
        mean, sd = posterior.mean(), posterior.sd()
        intervals = posterior.intervals(levels)
        ess.append(posterior.ess)
        case = {"case": k, "ess": posterior.ess}
        for name, (lo, hi) in zip(names, bounds):
            t = truth[name]
            variance[name].append(sd[name] ** 2)
            squared[name].append((mean[name] - t) ** 2)
            prior_squared[name].append(((lo + hi) / 2 - t) ** 2)
            case |= {f"{name}_true": t, f"{name}_mean": mean[name], f"{name}_sd": sd[name]}
            for level in levels:
                low, high = intervals[level][name]
                inside[name][level] += low <= t <= high
                case |= {f"{name}_{level:g}_low": low, f"{name}_{level:g}_high": high}
        cases.append(case)
    n = len(truths)
    result = {}
    for name, (lo, hi) in zip(names, bounds):
        band = {level: (max(0.0, level - COVERAGE_Z * math.sqrt(level * (1 - level) / n)),
                        min(1.0, level + COVERAGE_Z * math.sqrt(level * (1 - level) / n))) for level in levels}
        result[name] = RecoveryIndex({level: inside[name][level] / n for level in levels}, band,
                                     1 - float(np.mean(variance[name])) / ((hi - lo) ** 2 / 12),
                                     math.sqrt(float(np.mean(squared[name]))),
                                     math.sqrt(float(np.mean(prior_squared[name]))), n)
    return Recovery(result, float(np.min(ess)), float(np.median(ess)), cases)


def _bounds(bounds: Mapping[str, tuple[float, float]]) -> tuple[tuple[str, ...], tuple[tuple[float, float], ...]]:
    if not bounds:
        raise ValueError("no parameter: bounds is empty")
    names = tuple(bounds)
    if SEED in names:
        raise ValueError("the seed is not a parameter to infer: each run gets its own")
    limits = tuple((float(lo), float(hi)) for lo, hi in bounds.values())
    for name, (lo, hi) in zip(names, limits):
        if not hi > lo:
            raise ValueError(f"{name}: the highest value ({hi:g}) is not above the lowest ({lo:g})")
    return names, limits


def _forward(weights: Sequence[np.ndarray], x: np.ndarray) -> tuple[np.ndarray, list[np.ndarray]]:
    hidden = [x]
    h = x
    for i in range(0, len(weights) - 2, 2):
        h = np.tanh(h @ weights[i] + weights[i + 1])
        hidden.append(h)
    return h @ weights[-2] + weights[-1], hidden


def _train(x, z, xv, zv, sizes, epochs, rate, decay, every, seed):
    rng = np.random.default_rng(seed)
    weights = []
    for n_in, n_out in zip(sizes[:-1], sizes[1:]):
        limit = math.sqrt(6 / (n_in + n_out))
        weights += [rng.uniform(-limit, limit, (n_in, n_out)), np.zeros(n_out)]
    first = [np.zeros_like(w) for w in weights]
    second = [np.zeros_like(w) for w in weights]
    beta1, beta2, eps = 0.9, 0.999, 1e-8
    best, best_weights, best_epoch = math.inf, [w.copy() for w in weights], 0
    for epoch in range(1, epochs + 1):
        out, hidden = _forward(weights, x)
        delta = 2 * (out - z) / out.size
        grads = [None] * len(weights)
        for layer in range(len(weights) // 2 - 1, -1, -1):
            w = weights[2 * layer]
            grads[2 * layer] = hidden[layer].T @ delta + decay * w
            grads[2 * layer + 1] = delta.sum(axis=0)
            if layer:
                delta = (delta @ w.T) * (1 - hidden[layer] ** 2)
        for i, g in enumerate(grads):
            first[i] = beta1 * first[i] + (1 - beta1) * g
            second[i] = beta2 * second[i] + (1 - beta2) * g * g
            weights[i] = weights[i] - rate * (first[i] / (1 - beta1 ** epoch)) / (
                np.sqrt(second[i] / (1 - beta2 ** epoch)) + eps)
        if epoch % every == 0 or epoch == epochs:
            loss = float(np.mean((_forward(weights, xv)[0] - zv) ** 2))
            if loss < best:
                best, best_weights, best_epoch = loss, [w.copy() for w in weights], epoch
    return tuple(best_weights), best_epoch

