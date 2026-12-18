"""Calibration of a descending command: the search for the command that gives target measures.

Reaching a discharge rate or a force level by hand means a grid of ``remoto sweep`` runs over one
parameter at a time. Here a Bayesian optimiser (the Tree-structured Parzen Estimator of Optuna)
searches the properties of the command together: the number of descending axons, the probability
of connection with the motoneurons, the mean rate of each axon and the order of its gamma process.
The motoneurons themselves are not touched.

The cost of a candidate is the sum of the relative errors of the measures against their targets,

    cost = Σ w · |target − simulated| / |target|

which, with the mean and the standard deviation of the discharge rates as targets and every weight
w at 1 (the default), is the cost of the calibration published with MyoGen (Sîmpetru et al., 2026,
eq. 1). Each measure is a measure of ``remoto sweep``, written as on its command line and computed
by the runner. With targets of different kinds (a rate in Hz, a CV, a coherence) the plain sum is
already a choice of weights; ``weights`` makes it explicit.

The command can be of several tracts at once (``tract`` a list of them: one value of a property for
all, or one per tract), and with a common modulation of their rates, the slow one and the beta
oscillation of section 26.3 of the model notes (:func:`set_common_modulation`), whose depths are
properties of the command like the others; the measures can then be coherences between groups of
units (``coh`` and ``coh_kept`` of ``remoto sweep``).

The result says how the search went as well as where it ended: :meth:`Calibration.convergence`
gives the trial of the best cost and how many came after it with no better one, and
:meth:`Calibration.near` and :meth:`Calibration.ranges` the candidates whose cost is close to the
best and the range of each property among them, which shows how well the targets pin it down.

>>> from pyremoto import Scenario, calibrate, rate_targets
>>> scenario = Scenario.load("scenarios/remoto-17-default-soleus-contraction.json")
>>> targets = rate_targets("disparos-SOL", mean_hz=12.0, sd_hz=3.0, from_ms=1000, to_ms=3000)
>>> found = calibrate(scenario, targets, duration_ms=3000, n_trials=40)
>>> found.params, found.cost
>>> found.scenario.save("calibrated.json")

Optuna is an extra of the package: ``pip install "./python[calibrate]"``.
"""

from __future__ import annotations

import json
import math
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Callable, Mapping, Sequence

from .scenario import Scenario
from .sweep import sweep_local

__all__ = ["calibrate", "Calibration", "Convergence", "Trial", "relative_error", "rate_targets",
           "set_descending_command", "set_common_modulation", "DEFAULT_SPACE"]

#: The ranges searched when ``space`` is not given: axons, probability of connection and mean
#: rate, as in the calibration of MyoGen. The gamma order is searched only when ``space`` has it.
DEFAULT_SPACE: dict[str, tuple[float, float]] = {
    "axons": (100, 1000),
    "connectivity": (0.0, 1.0),
    "rate_hz": (10.0, 250.0),
}

_PARAMETERS = ("axons", "connectivity", "rate_hz", "order")

#: The properties of the command beyond those of each tract: the depths of the slow common
#: modulation and of the beta oscillation, and the fraction of them that several tracts share.
_COMMAND = ("slow", "beta", "shared")

#: The common modulation of section 26.3 of the model notes: the slow one is Gaussian noise
#: low-pass filtered at ``SLOW_HZ``, the beta oscillation Gaussian noise band-pass filtered in
#: ``BETA_HZ`` (4th-order Butterworth, zero phase), written every ``SERIES_STEP_MS``.
SLOW_HZ = 5.0
BETA_HZ = (15.0, 30.0)
SERIES_STEP_MS = 2.0


@dataclass(frozen=True)
class Trial:
    """One candidate: the command tried, the measures it gave and its cost."""

    number: int
    params: dict[str, float]
    measures: dict[str, float]
    cost: float


@dataclass(frozen=True)
class Convergence:
    """How a search went: when it found its best candidate, and the best cost after each trial.

    ``best_trial`` is the number of the trial with the lowest cost (the first, if several tie);
    ``trials_since`` how many trials came after it, none of them better; ``running_best`` the lowest
    cost up to each trial, in the order they were tried. A best found in the last few trials says
    that more trials may still lower the cost; it does not say how much.
    """

    best_trial: int
    trials_since: int
    running_best: list[float]


@dataclass
class Calibration:
    """The result of :func:`calibrate`: the best command found and every candidate tried."""

    params: dict[str, float]
    cost: float
    measures: dict[str, float]
    targets: dict[str, float]
    scenario: Scenario
    trials: list[Trial] = field(default_factory=list)
    study: Any = None
    weights: dict[str, float] = field(default_factory=dict)

    def convergence(self) -> Convergence:
        """When the search found its best candidate, and the lowest cost after each trial."""
        if not self.trials:
            raise ValueError("no trial to look at")
        running, lowest, best = [], math.inf, 0
        for i, trial in enumerate(self.trials):
            if trial.cost < lowest:
                lowest, best = trial.cost, i
            running.append(lowest)
        return Convergence(self.trials[best].number, len(self.trials) - 1 - best, running)

    def near(self, within: float) -> list[Trial]:
        """The trials whose cost is at most ``within`` above the best one, from the lowest cost up.

        ``within`` is in the unit of the cost, the sum of the relative errors: 0.05 takes the
        candidates that miss the targets by at most five hundredths more than the best, in all.
        """
        if not (math.isfinite(within) and within >= 0):
            raise ValueError(f"the margin is a number of zero or more: {within}")
        if not self.trials:
            return []
        lowest = min(t.cost for t in self.trials)
        return sorted((t for t in self.trials if t.cost <= lowest + within), key=lambda t: t.cost)

    def ranges(self, within: float) -> dict[str, tuple[float, float]]:
        """The lowest and the highest value of each property among the trials :meth:`near` the best.

        A wide range for a property means that, with these targets and these trials, commands far
        apart in it fit about as well: the targets do not pin it down. It is a measure of the fit,
        not of how right the command is.
        """
        close = self.near(within)
        return {name: (min(t.params[name] for t in close), max(t.params[name] for t in close))
                for name in (close[0].params if close else {})}

    def __repr__(self) -> str:
        return f"Calibration(cost={self.cost:.4g}, params={self.params}, trials={len(self.trials)})"


def relative_error(measures: Mapping[str, float], targets: Mapping[str, float], *,
                   weights: Mapping[str, float] | None = None, undefined: float = 1000.0) -> float:
    """The cost of a candidate: the sum over the targets of ``w · |target − simulated| / |target|``.

    ``weights`` gives the weight w of a target by its name, a positive number; a target that is
    not in it weighs 1, so that without it every target counts the same.

    A measure that does not exist in the simulation (``nan``: no unit fired steadily, say) makes
    the cost ``undefined``, a value far above any error, instead of an error of its own: a pool
    that does not fire is not a pool that fires a little wrong.
    """
    if not targets:
        raise ValueError("a calibration needs at least one target")
    weights = _weights(weights, targets)
    total = 0.0
    for name, target in targets.items():
        target = float(target)
        if target == 0 or not math.isfinite(target):
            raise ValueError(f"the target of {name} must be a number other than zero: {target}")
        value = measures.get(name)
        if value is None or not math.isfinite(value):
            return float(undefined)
        total += weights.get(name, 1.0) * abs(target - value) / abs(target)
    return total


def _weights(weights: Mapping[str, float] | None, targets: Mapping[str, float]) -> dict[str, float]:
    """The weights checked: each one names a target and is a positive number."""
    out: dict[str, float] = {}
    for name, weight in (weights or {}).items():
        if name not in targets:
            raise KeyError(f"a weight for {name!r}, which is not a target; the targets are {list(targets)}")
        weight = float(weight)
        if not (math.isfinite(weight) and weight > 0):
            raise ValueError(f"the weight of {name} must be a positive number: {weight}")
        out[str(name)] = weight
    return out


def rate_targets(output: str, mean_hz: float, sd_hz: float | None = None, *, from_ms: float | None = None,
                 to_ms: float | None = None, max_isi_ms: float | None = None) -> dict[str, float]:
    """The targets of a calibration by discharge rate: mean and standard deviation across units.

    ``output`` is a spike output (``"disparos-SOL"``). The rate of a unit is 1000 over its mean
    interspike interval in the window, for the units with three intervals or more; ``mean_hz`` is
    the target of their mean (``rate_mean``) and ``sd_hz`` of their standard deviation
    (``rate_sd``). ``max_isi_ms`` leaves out the intervals above it, as pauses.
    """
    if (from_ms is None) != (to_ms is None):
        raise ValueError("give both ends of the window, or neither")
    if max_isi_ms is not None and from_ms is None:
        raise ValueError("the longest interval comes after a window: give from_ms and to_ms")
    args = [output]
    if from_ms is not None:
        args += [_text(from_ms), _text(to_ms)]
    if max_isi_ms is not None:
        args.append(_text(max_isi_ms))
    inside = ",".join(args)
    targets = {f"rate_mean({inside})": float(mean_hz)}
    if sd_hz is not None:
        targets[f"rate_sd({inside})"] = float(sd_hz)
    return targets


def set_descending_command(scenario: Scenario, tract: str = "CM_ext", *, axons: int | None = None,
                           connectivity: float | None = None, rate_hz: float | None = None,
                           order: float | None = None, nuclei: Sequence[str] | None = None) -> Scenario:
    """Writes the properties of a descending tract into the scenario, in place, and returns it.

    ``axons`` is the number of axons of the tract; ``rate_hz`` the mean rate of each one;
    ``order`` makes the tract a gamma
    process of that order (1 is Poisson, a higher order is more regular: the intervals have a
    coefficient of variation of 1/√order; any positive number since engine ``gam1``);
    ``connectivity`` is the probability, from 0 to 1, that an axon connects to each motoneuron, set
    in the motoneurons of ``nuclei`` (every pool the tract reaches, without it). What is not given
    stays as it is.

    The rate is written where the engine runs it, because the engine adds two places: the mean
    interval of the tract (``MEAN`` of ``NEURON_TYPE``, in ms) and its signal
    (``DESCENDING_COMMANDS``). In a tract with a constant signal the rate goes into the signal, with
    the mean interval at zero: the tract then fires at ``rate_hz`` inside the window of that signal,
    as it did. In a tract with no signal the rate goes into ``MEAN`` as 1000 / rate when that is a
    whole number of ms; the engine reads ``MEAN`` as a whole number, the fraction cut off (7.06 ms
    runs as 7 ms, 142.9 spikes/s), so any other rate turns the signal of the tract into a constant
    one on the rate, from 0 to the duration of the scenario, with ``MEAN`` at zero. A tract whose
    rate follows a signal of another shape (a ramp, a series of points) has no single rate, and
    ``rate_hz`` is refused for it.
    """
    types = scenario.table("NEURON_TYPE")
    rows = types.rows(CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)
    if len(rows) != 1:
        tracts = sorted(r["CD_NEURON_TYPE"] for r in types.rows(CD_NUCLEUS="DT", CD_CATEGORY="TR"))
        raise KeyError(f"no descending tract {tract!r} in this scenario; tracts: {tracts}")
    if not rows[0].get("ACTIVE"):
        raise ValueError(f"the descending tract {tract} is not active in this scenario")
    values: dict[str, Any] = {}
    if axons is not None:
        if int(axons) < 1:
            raise ValueError(f"a tract needs at least one axon: {axons}")
        values["QUANTITY"] = int(axons)
    if rate_hz is not None:
        if not rate_hz > 0:
            raise ValueError(f"the mean rate must be positive: {rate_hz}")
        values["MEAN"] = _set_rate(scenario, tract, float(rate_hz))
    if order is not None:
        if not order > 0:
            raise ValueError(f"the gamma order must be positive: {order}")
        values["DISTRIBUTION"] = "Gm"
        # the order lives in the settings of the original engine, not in the STD column
        scenario.settings.setdefault("tractStd", {})[f"DT:{tract}"] = float(order)
    if values:
        types.set(values, CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)
    if connectivity is not None:
        if not 0 <= connectivity <= 1:
            raise ValueError(f"the probability of connection goes from 0 to 1: {connectivity}")
        conductances = scenario.table("CONDUCTANCE_TYPE")
        prefix = f"TR {tract}-MN "
        changed = 0
        for row in conductances.rows(CD_NUCLEUS_PRE="DT"):
            name, nucleus = row["CD_CONDUCTANCE_TYPE"], row["CD_NUCLEUS"]
            if name.startswith(prefix) and (nuclei is None or nucleus in nuclei):
                changed += conductances.set({"CONNECTIVITY": 100.0 * float(connectivity)},
                                            CD_CONDUCTANCE_TYPE=name, CD_NUCLEUS=nucleus, CD_NUCLEUS_PRE="DT")
        if changed == 0:
            where = "" if nuclei is None else f" of {list(nuclei)}"
            raise KeyError(f"the tract {tract} has no synapse on the motoneurons{where} in this scenario")
    return scenario


def _set_rate(scenario: Scenario, tract: str, rate_hz: float) -> float:
    """Writes the rate where the engine runs it (see :func:`set_descending_command`); returns ``MEAN``."""
    signals = scenario.table("DESCENDING_COMMANDS") if "DESCENDING_COMMANDS" in scenario.tables else None
    rows = signals.rows(CD_NUCLEUS="DT", CD_NEURON_TYPE=tract) if signals is not None else []
    shape = rows[0].get("CD_SIGNAL") if rows else None
    if shape in (None, "none"):
        interval = 1000.0 / rate_hz
        whole = round(interval)
        if whole >= 1 and abs(interval - whole) <= 1e-9 * interval:
            return whole
        if not rows:
            runs = 1000.0 / max(1, math.floor(interval))
            raise ValueError(f"the tract {tract} has no row in DESCENDING_COMMANDS to carry the rate, and the "
                             f"engine reads MEAN as a whole number of ms: {rate_hz} spikes/s would run at "
                             f"{runs:.4g}; give a rate of 1000/n spikes/s, or a signal to the tract")
        signals.set({"CD_SIGNAL": "constant", "MOD_TYPE": "rate", "TINI": 0, "TFIN": scenario.duration_ms,
                     "AMP": rate_hz}, CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)
        return 0
    if shape != "constant":
        raise ValueError(f"the rate of the tract {tract} follows a signal over time ({shape!r}, in "
                         "DESCENDING_COMMANDS): it has no single mean rate to set")
    on_rate = rows[0].get("MOD_TYPE") == "rate"
    signals.set({"AMP": rate_hz if on_rate else 1000.0 / rate_hz}, CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)
    return 0


def set_common_modulation(scenario: Scenario, tracts: str | Sequence[str] = "CM_ext", *, slow: float = 0.0,
                          beta: float = 0.0, shared: float = 1.0, seed: int | None = None) -> Scenario:
    """Puts a common modulation on the rate of descending tracts, in place, and returns the scenario.

    The rate of each tract becomes a series on the rate (``MOD_TYPE`` ``rate``, ``MEAN`` 0) with a
    point every ``SERIES_STEP_MS`` over the duration of the scenario,

        rate(t) = r · (1 + slow · s(t) + beta · β(t))

    where r is the rate the tract runs at (a constant signal, or a whole ``MEAN``), s Gaussian noise
    low-pass filtered at ``SLOW_HZ`` and β Gaussian noise band-pass filtered in ``BETA_HZ``
    (4th-order Butterworth, zero phase), each with unit SD over the run, drawn 1 s longer at each
    end and cut so that the filter leaves no transient. These are the slow common modulation and the
    beta oscillation of section 26.3 of the model notes, ``slow`` and ``beta`` their depths d and b
    in fractions of r; every axon of a tract follows the same rate. They are drawn from ``seed`` (the
    seed of the scenario, without it) as that section draws them: s from NumPy's
    ``default_rng(1000 + seed)`` and β from ``default_rng(2000 + seed)``, so a run of the same
    scenario and seed gets the same modulation, and another seed another one.

    With several tracts, ``shared`` is the fraction of the variance of s and of β that they all
    share: tract i (1, 2... in the order given) follows √shared · s + √(1 − shared) · sᵢ, brought
    back to unit SD, with sᵢ its own, drawn from ``default_rng([1000 + seed, i])``, and the same for
    β from ``default_rng([2000 + seed, i])``; with 1, the default, every tract follows s and β
    themselves. A rate below zero is written as zero. Each tract needs a row in
    ``DESCENDING_COMMANDS`` to carry the series. Needs SciPy (``pip install "pyremoto[analysis]"``).
    """
    tracts = _tract_list(tracts)
    for name, value in (("slow", slow), ("beta", beta)):
        if not (math.isfinite(value) and value >= 0):
            raise ValueError(f"the depth {name} is a fraction of the rate, zero or more: {value}")
    if not 0 <= shared <= 1:
        raise ValueError(f"the shared fraction goes from 0 to 1: {shared}")
    if shared != 1 and len(tracts) < 2:
        raise ValueError("the shared fraction is that of several tracts; with one, there is nothing to share")
    import numpy as np

    seed = scenario.seed if seed is None else int(seed)
    duration = scenario.duration_ms
    t = np.arange(0.0, duration + SERIES_STEP_MS / 2, SERIES_STEP_MS)
    common = (_noise(1000 + seed, (None, SLOW_HZ), t.size), _noise(2000 + seed, BETA_HZ, t.size))
    types = scenario.table("NEURON_TYPE")
    signals = scenario.table("DESCENDING_COMMANDS") if "DESCENDING_COMMANDS" in scenario.tables else None
    series = _setting(scenario, "tractSeries")
    for i, tract in enumerate(tracts, start=1):
        set_descending_command(scenario, tract)  # the tract exists and is active
        rate = _rate_of(scenario, tract)
        if signals is None or len(signals.rows(CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)) != 1:
            raise ValueError(f"the tract {tract} has no row in DESCENDING_COMMANDS to carry the modulation")
        mine = common
        if shared != 1:
            own = (_noise([1000 + seed, i], (None, SLOW_HZ), t.size), _noise([2000 + seed, i], BETA_HZ, t.size))
            mine = tuple(_unit(math.sqrt(shared) * c + math.sqrt(1 - shared) * o) for c, o in zip(common, own))
        values = np.maximum(0.0, rate * (1.0 + slow * mine[0] + beta * mine[1]))
        signals.set({"CD_SIGNAL": "series", "MOD_TYPE": "rate", "TINI": 0, "TFIN": duration, "AMP": 0, "WIDTH": 0},
                    CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)
        types.set({"MEAN": 0}, CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)
        series[f"DT:{tract}"] = [[float(a), round(float(v), 4)] for a, v in zip(t, values)]
    return scenario


def _noise(seed: Any, band: tuple[float | None, float], points: int) -> Any:
    """Gaussian noise filtered in the band, with unit SD over ``points`` points: drawn 1 s longer at
    each end and cut (section 26.3 of the model notes)."""
    try:
        from scipy import signal
    except ImportError as e:  # pragma: no cover - depends on the installation
        raise ImportError('the common modulation needs SciPy: pip install "pyremoto[analysis]"') from e
    import numpy as np

    fs = 1000.0 / SERIES_STEP_MS
    margin = int(1000.0 / SERIES_STEP_MS)
    x = np.random.default_rng(seed).standard_normal(points + 2 * margin)
    low, high = band
    sos = signal.butter(4, high / (fs / 2), output="sos") if low is None else \
        signal.butter(4, [low / (fs / 2), high / (fs / 2)], "band", output="sos")
    return _unit(signal.sosfiltfilt(sos, x)[margin:margin + points])


def _unit(y: Any) -> Any:
    return (y - y.mean()) / y.std()


def _rate_of(scenario: Scenario, tract: str) -> float:
    """The rate a tract runs at, spikes/s: that of its constant signal, or 1000 over its whole ``MEAN``."""
    signals = scenario.table("DESCENDING_COMMANDS") if "DESCENDING_COMMANDS" in scenario.tables else None
    rows = signals.rows(CD_NUCLEUS="DT", CD_NEURON_TYPE=tract) if signals is not None else []
    shape = rows[0].get("CD_SIGNAL") if rows else None
    if shape == "constant":
        amp = float(rows[0]["AMP"])
        return amp if rows[0].get("MOD_TYPE") == "rate" else 1000.0 / amp
    if shape in (None, "none"):
        mean = scenario.table("NEURON_TYPE").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)[0].get("MEAN") or 0
        if math.floor(float(mean)) < 1:
            raise ValueError(f"the tract {tract} has no rate to modulate: no signal and a MEAN of {mean}")
        return 1000.0 / math.floor(float(mean))
    raise ValueError(f"the rate of the tract {tract} follows a signal over time ({shape!r}, in DESCENDING_COMMANDS):"
                     " it has no single rate to modulate; give it a rate first")


def _setting(scenario: Scenario, key: str) -> dict:
    """A setting that maps tracts to values, as a dict in the scenario (a file may hold it as text)."""
    value = scenario.settings.get(key)
    if isinstance(value, str):
        value = json.loads(value.replace("'", '"'))
    scenario.settings[key] = value = dict(value or {})
    return value


def _tract_list(tract: str | Sequence[str]) -> list[str]:
    tracts = [tract] if isinstance(tract, str) else [str(t) for t in tract]
    if not tracts:
        raise ValueError("at least one tract")
    if len(set(tracts)) != len(tracts):
        raise ValueError(f"a tract is named twice: {tracts}")
    return tracts


def calibrate(scenario: Scenario | str | Path, targets: Mapping[str, float], *,
              tract: str | Sequence[str] = "CM_ext",
              nuclei: Sequence[str] | Mapping[str, Sequence[str]] | None = None,
              space: Mapping[str, tuple[float, float]] | None = None,
              weights: Mapping[str, float] | None = None,
              n_trials: int = 25, seeds: Sequence[int] | None = None, duration_ms: float | None = None,
              sampler: Any = None, sampler_seed: int = 42, undefined: float = 1000.0,
              simulate: Callable[[Scenario], Mapping[str, float]] | None = None,
              progress: Callable[[Trial], None] | None = None, threads: int | None = None,
              jar: str | Path | None = None, java: str | Path | None = None) -> Calibration:
    """Searches the descending command that brings the measures of the scenario to their targets.

    ``targets`` maps each measure, written as ``remoto sweep --measure`` takes it, to the value it
    should have: ``{"rate_mean(disparos-SOL,1000,3000)": 12.0, "rate_sd(disparos-SOL,1000,3000)":
    3.0}`` (:func:`rate_targets` writes these two), or a force, ``{"mean(forca-SOL,1000,3000)":
    150.0}``. The cost of a candidate is :func:`relative_error`, with ``weights`` (each target 1
    without them).

    ``space`` gives the range searched for each property of the tract, ``(lowest, highest)``:
    ``axons``, ``connectivity`` (0 to 1), ``rate_hz`` and ``order`` (the gamma order, a continuous
    number). Without it, :data:`DEFAULT_SPACE`: the first three. A property that is not in the
    space stays as the scenario has it. ``nuclei`` limits the connectivity to those motoneuron
    pools.

    ``tract`` can be a list of tracts, searched together. A property written alone (``rate_hz``)
    is then one value for every tract of the list, and ``TRACT.property`` (``"CM_flex.rate_hz"``)
    that of one tract; ``nuclei`` can map each tract to its pools. Three properties of the command
    put a common modulation on the rates of all the tracts of the list (:func:`set_common_modulation`):
    ``slow`` and ``beta``, the depths of the slow common modulation and of the beta oscillation of
    section 26.3 of the model notes, in fractions of the rate, and ``shared``, the fraction of them
    that several tracts share (1 when it is not in the space). The modulation of each run is drawn
    from its seed, so with any of them in the space each seed runs as a scenario of its own, one
    ``remoto sweep`` per seed (and ``simulate``, if given, is called once per seed). A call with one
    tract and none of the three searches as before.

    Each candidate is one ``remoto sweep`` over ``seeds`` (the seed of the scenario alone, without
    them), and each measure is its mean across the seeds, so that a command is not chosen for one
    lucky draw. ``n_trials`` candidates are tried; a calibration costs ``n_trials × len(seeds)``
    simulations. ``sampler`` is an Optuna sampler; without it, the Tree-structured Parzen Estimator
    with ``sampler_seed``, so the same call tries the same candidates. ``simulate`` replaces the
    runner: a function from the candidate scenario to its measures (to run on a server, or to
    test). ``progress`` is called with each :class:`Trial` as it ends.

    With ``duration_ms`` each candidate is run for that long: its scenario gets that duration
    before the command is written, so that a rate moved into a constant signal lasts the whole run.

    Returns the best command, its measures and cost, the scenario with it written in (with the
    duration of the scenario given, and a modulation drawn from its seed), and every trial, from
    which :meth:`Calibration.convergence`,
    :meth:`Calibration.near` and :meth:`Calibration.ranges` tell how the search went. The scenario
    given is not changed.
    """
    try:
        import optuna
    except ImportError as e:  # pragma: no cover - depends on the installation
        raise ImportError('calibrate needs Optuna: pip install "pyremoto[calibrate]" '
                          '(or "./python[calibrate]" from the repository)') from e

    base = scenario.copy() if isinstance(scenario, Scenario) else Scenario.load(scenario)
    targets = {str(k): float(v) for k, v in targets.items()}
    weights = _weights(weights, targets)
    relative_error({}, targets, weights=weights, undefined=undefined)  # refuses bad targets before any run
    tracts = _tract_list(tract)
    ranges = _space(DEFAULT_SPACE if space is None else space, tracts)
    if n_trials < 1:
        raise ValueError(f"at least one trial: {n_trials}")
    seed_list = [int(s) for s in (seeds if seeds is not None else [base.seed])]
    if not seed_list:
        raise ValueError("at least one seed")
    pools = _pools(nuclei, tracts)
    for name in tracts:
        set_descending_command(base, name, nuclei=pools[name])  # the tract exists and is active
    modulated = any(name in _COMMAND for name in ranges)

    def write(candidate: Scenario, params: Mapping[str, float]) -> Scenario:
        """The command of ``params`` written into ``candidate``: the properties of each tract."""
        for name in tracts:
            own = {key: value for key, value in params.items() if key in _PARAMETERS}
            own.update({key.split(".", 1)[1]: value for key, value in params.items() if key.startswith(name + ".")})
            set_descending_command(candidate, name, nuclei=pools[name], **own)
        return candidate

    def modulate(candidate: Scenario, params: Mapping[str, float], seed: int) -> Scenario:
        return set_common_modulation(candidate, tracts, slow=params.get("slow", 0.0), beta=params.get("beta", 0.0),
                                     shared=params.get("shared", 1.0), seed=seed)

    def measure(candidate: Scenario, params: Mapping[str, float]) -> dict[str, float]:
        if not modulated:
            if simulate is not None:
                return {str(k): float(v) for k, v in simulate(candidate).items()}
            rows = sweep_local(candidate, "seed", seed_list, list(targets), duration_ms=duration_ms,
                               threads=threads, jar=jar, java=java)
            return {name: _mean([row[name] for row in rows]) for name in targets}
        # the modulation is drawn from the seed: each seed is a scenario of its own
        each = []
        for seed in seed_list:
            one = modulate(candidate.copy(), params, seed)
            one.seed = seed
            if simulate is not None:
                each.append({str(k): float(v) for k, v in simulate(one).items()})
            else:
                each.append(sweep_local(one, "seed", [seed], list(targets), duration_ms=duration_ms,
                                        threads=threads, jar=jar, java=java)[0])
        return {name: _mean([row.get(name, math.nan) for row in each]) for name in targets}

    trials: list[Trial] = []

    def objective(trial: Any) -> float:
        params: dict[str, float] = {}
        for name, (low, high) in ranges.items():
            if name.rsplit(".", 1)[-1] == "axons":
                params[name] = trial.suggest_int(name, int(low), int(high))
            else:
                params[name] = trial.suggest_float(name, float(low), float(high))
        candidate = base.copy()
        if duration_ms is not None:
            candidate.duration_ms = duration_ms
        write(candidate, params)
        measures = measure(candidate, params)
        cost = relative_error(measures, targets, weights=weights, undefined=undefined)
        done = Trial(trial.number, params, measures, cost)
        trials.append(done)
        if progress is not None:
            progress(done)
        return cost

    optuna.logging.set_verbosity(optuna.logging.WARNING)
    study = optuna.create_study(direction="minimize",
                                sampler=sampler or optuna.samplers.TPESampler(seed=sampler_seed))
    study.optimize(objective, n_trials=n_trials)

    best = min(trials, key=lambda t: t.cost)
    calibrated = write(base.copy(), best.params)
    if modulated:
        modulate(calibrated, best.params, calibrated.seed)
    return Calibration(dict(best.params), best.cost, dict(best.measures), targets, calibrated, trials, study,
                       weights)


def _space(space: Mapping[str, tuple[float, float]], tracts: Sequence[str] = ("CM_ext",)) -> dict[str, tuple[float, float]]:
    """The ranges checked: each names a property of the tracts, of one tract or of the command."""
    ranges: dict[str, tuple[float, float]] = {}
    for name, bounds in space.items():
        owner, _, prop = name.rpartition(".")
        if prop in _COMMAND and not owner:
            pass
        elif prop not in _PARAMETERS:
            raise KeyError(f"unknown property of the tract: {name!r}; there are {list(_PARAMETERS)}, and of the"
                           f" command {list(_COMMAND)}")
        elif owner and owner not in tracts:
            raise KeyError(f"{name!r} is of the tract {owner}, which is not searched; the tracts are {list(tracts)}")
        low, high = (float(b) for b in bounds)
        if not low <= high:
            raise ValueError(f"the range of {name} is backwards: {bounds}")
        floor = 0.0 if prop in ("connectivity", "slow", "beta", "shared") else 1.0 if prop == "axons" else None
        if (floor is not None and low < floor) or (floor is None and not low > 0):
            raise ValueError(f"the range of {name} starts too low: {bounds}")
        if prop in ("connectivity", "shared") and high > 1:
            raise ValueError(f"the range of {name} goes from 0 to 1: {bounds}")
        ranges[name] = (low, high)
    if not ranges:
        raise ValueError("the space has no property to search")
    for prop in _PARAMETERS:
        both = [name for name in ranges if name.rpartition(".")[2] == prop]
        if prop in ranges and len(both) > 1:
            raise ValueError(f"{prop} is in the space for every tract and for one of them: {both}")
    if "shared" in ranges and len(tracts) < 2:
        raise ValueError("shared is the fraction of the modulation that several tracts share; with one tract there"
                         " is nothing to share")
    return ranges


def _pools(nuclei: Sequence[str] | Mapping[str, Sequence[str]] | None, tracts: Sequence[str]) -> dict:
    """The pools of each tract whose connectivity a search sets (None: every pool the tract reaches)."""
    if isinstance(nuclei, Mapping):
        unknown = [name for name in nuclei if name not in tracts]
        if unknown:
            raise KeyError(f"pools given for {unknown}, which are not searched; the tracts are {list(tracts)}")
        return {name: (list(nuclei[name]) if name in nuclei else None) for name in tracts}
    return {name: (None if nuclei is None else list(nuclei)) for name in tracts}


def _mean(values: Sequence[float]) -> float:
    """The mean of the values that exist; nan when none does."""
    finite = [v for v in values if v is not None and math.isfinite(v)]
    return sum(finite) / len(finite) if finite else math.nan


def _text(value: float) -> str:
    value = float(value)
    return str(int(value)) if value == int(value) else repr(value)
