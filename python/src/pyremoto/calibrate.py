"""Calibration of a descending command: the search for the command that gives target measures.

Reaching a discharge rate or a force level by hand means a grid of ``remoto sweep`` runs over one
parameter at a time. Here a Bayesian optimiser (the Tree-structured Parzen Estimator of Optuna)
searches the properties of the command together: the number of descending axons, the probability
of connection with the motoneurons, the mean rate of each axon and the order of its gamma process.
The motoneurons themselves are not touched. The command can also be several tracts at once, each
with its own four properties, and have a modulation that all of them share: a slow one (0 to 5 Hz)
and an oscillation in the beta band (15 to 30 Hz), whose depths are searched too.

The cost of a candidate is the sum of the relative errors of the measures against their targets,

    cost = Σ weight · |target − simulated| / |target|

with every weight 1 unless it is given. With the mean and the standard deviation of the discharge
rates as targets, that is the cost of the calibration published with MyoGen (Sîmpetru et al., 2026,
eq. 1). Each measure is a measure of ``remoto sweep``, written as on its command line and computed by
the runner.

>>> from pyremoto import Scenario, calibrate, rate_targets
>>> scenario = Scenario.load("scenarios/remoto-17-default-soleus-contraction.json")
>>> targets = rate_targets("disparos-SOL", mean_hz=12.0, sd_hz=3.0, from_ms=1000, to_ms=3000)
>>> found = calibrate(scenario, targets, duration_ms=3000, n_trials=40)
>>> found.params, found.cost
>>> found.scenario.save("calibrated.json")

The common input of the motoneurons is a target like any other, the coherence between the spike
trains of two groups of units: ``"coherence(disparos-TA,2000,32000,1,5,12)"``.

Optuna is an extra of the package, with the SciPy of the modulation:
``pip install "./python[calibrate]"``.
"""

from __future__ import annotations

import math
from dataclasses import dataclass, field
from pathlib import Path
from typing import Any, Callable, Mapping, Sequence

from .scenario import Scenario
from .sweep import sweep_local

__all__ = ["calibrate", "Calibration", "Trial", "relative_error", "rate_targets",
           "set_descending_command", "common_modulation", "DEFAULT_SPACE"]

#: The ranges searched when ``space`` is not given: axons, probability of connection and mean
#: rate, as in the calibration of MyoGen. The gamma order is searched only when ``space`` has it.
DEFAULT_SPACE: dict[str, tuple[float, float]] = {
    "axons": (100, 1000),
    "connectivity": (0.0, 1.0),
    "rate_hz": (10.0, 250.0),
}

#: The properties of a tract, searched for each one, and those of the modulation all of them share.
_PARAMETERS = ("axons", "connectivity", "rate_hz", "order")
_MODULATION = ("slow_depth", "beta_depth")

#: The bands of the common modulation (Hz): below the first, and from the second to the third.
SLOW_HZ, BETA_HZ = 5.0, (15.0, 30.0)

#: The end of a constant signal that stands for a mean interval, which has no end: any run is shorter.
_ALWAYS_MS = 1_000_000_000


@dataclass(frozen=True)
class Trial:
    """One candidate: the command tried, the measures it gave and its cost."""

    number: int
    params: dict[str, float]
    measures: dict[str, float]
    cost: float


@dataclass
class Calibration:
    """The result of :func:`calibrate`: the best command found and every candidate tried.

    ``space`` is the range searched for each parameter and ``weights`` the weight of each target in
    the cost. ``best_so_far``, ``last_drop``, ``near`` and ``spread`` say how the search went: they
    measure the fit, and are no validation of the command it found.
    """

    params: dict[str, float]
    cost: float
    measures: dict[str, float]
    targets: dict[str, float]
    scenario: Scenario
    trials: list[Trial] = field(default_factory=list)
    study: Any = None
    space: dict[str, tuple[float, float]] = field(default_factory=dict)
    weights: dict[str, float] = field(default_factory=dict)
    _write: Callable[..., Scenario] | None = field(default=None, repr=False, compare=False)

    @property
    def best_so_far(self) -> list[float]:
        """The lowest cost up to each trial, in the order they ran: the curve of convergence."""
        lowest, curve = math.inf, []
        for trial in self.trials:
            lowest = min(lowest, trial.cost)
            curve.append(lowest)
        return curve

    @property
    def last_drop(self) -> int:
        """The number of the trial at which the cost stopped falling: the one of the lowest cost.

        A search whose last drop is among its last trials had not settled, and more trials may give
        a lower cost. One that stopped falling long before its end settled, on a minimum that may
        be a local one.
        """
        return min(self.trials, key=lambda t: t.cost).number

    def near(self, margin: float = 0.1) -> list[Trial]:
        """The trials whose cost is at most the lowest one plus ``margin``, from the lowest up.

        The margin is in the unit of the cost: 0.1 is an error of 10% more in one target of weight 1.
        """
        if not margin >= 0:
            raise ValueError(f"the margin is zero or more: {margin}")
        lowest = min(t.cost for t in self.trials)
        return sorted((t for t in self.trials if t.cost <= lowest + margin), key=lambda t: t.cost)

    def spread(self, margin: float = 0.1) -> dict[str, tuple[float, float]]:
        """The lowest and the highest value of each parameter among the trials of ``near(margin)``.

        Against ``space``, it says how well the search determines each parameter: one that goes over
        much of its range with almost the same cost is not determined by these targets. The other
        way does not hold: a narrow range can also come from a search that looked nowhere else.
        """
        close = self.near(margin)
        return {name: (min(t.params[name] for t in close), max(t.params[name] for t in close))
                for name in self.params}

    def candidate(self, trial: Trial | None = None, seed: int | None = None) -> Scenario:
        """The scenario with the command of ``trial`` (the best one, without it) written in.

        ``seed`` is that of the scenario, and that of its common modulation when the search has one.
        Without it, the seed the scenario had.
        """
        if self._write is None:
            raise ValueError("this result was not made by calibrate: it has no scenario to write in")
        return self._write(self.params if trial is None else trial.params, seed)

    def __repr__(self) -> str:
        return (f"Calibration(cost={self.cost:.4g}, params={self.params}, trials={len(self.trials)}, "
                f"last_drop={self.last_drop if self.trials else None})")


def relative_error(measures: Mapping[str, float], targets: Mapping[str, float], *,
                   weights: Mapping[str, float] | None = None, undefined: float = 1000.0) -> float:
    """The cost of a candidate: the sum over the targets of ``weight · |target − simulated| / |target|``.

    ``weights`` gives the weight of each target by its name, 1 for those it leaves out. A target of
    weight 0 is measured and does not count.

    A measure that does not exist in the simulation (``nan``: no unit fired steadily, say) makes
    the cost ``undefined``, a value far above any error, instead of an error of its own: a pool
    that does not fire is not a pool that fires a little wrong.
    """
    if not targets:
        raise ValueError("a calibration needs at least one target")
    declared = _weights(targets, weights)
    total = 0.0
    for name, target in targets.items():
        target = float(target)
        if target == 0 or not math.isfinite(target):
            raise ValueError(f"the target of {name} must be a number other than zero: {target}")
        if declared[name] == 0:
            continue
        value = measures.get(name)
        if value is None or not math.isfinite(value):
            return float(undefined)
        total += declared[name] * (abs(target - value) / abs(target))
    return total


def _weights(targets: Mapping[str, float], weights: Mapping[str, float] | None) -> dict[str, float]:
    """The weight of each target: the one declared, or 1."""
    given = {str(k): float(v) for k, v in (weights or {}).items()}
    unknown = [name for name in given if name not in targets]
    if unknown:
        raise KeyError(f"a weight for {unknown[0]!r}, which is not a target; targets: {list(targets)}")
    for name, weight in given.items():
        if not (weight >= 0 and math.isfinite(weight)):
            raise ValueError(f"the weight of {name} must be a number, zero or more: {weight}")
    declared = {name: given.get(name, 1.0) for name in targets}
    if not any(declared.values()):
        raise ValueError("every target has weight zero: there is nothing to search for")
    return declared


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
                           order: float | None = None, nuclei: Sequence[str] | None = None,
                           slow_depth: float | None = None, beta_depth: float | None = None,
                           modulation_seed: int | None = None) -> Scenario:
    """Writes the properties of a descending tract into the scenario, in place, and returns it.

    ``axons`` is the number of axons of the tract; ``rate_hz`` the mean rate of each one;
    ``order`` makes the tract a gamma
    process of that order (1 is Poisson, a higher order is more regular: the intervals have a
    coefficient of variation of 1/√order; any positive number since engine ``gam1``);
    ``connectivity`` is the probability, from 0 to 1, that an axon connects to each motoneuron, set
    in the motoneurons of ``nuclei`` (every pool the tract reaches, without it). What is not given
    stays as it is.

    **The rate that is written is the rate that runs.** The engine reads the mean interval of a tract
    (``MEAN`` of ``NEURON_TYPE``, in ms) as a whole number, the fraction cut off: 7.06 ms, the interval
    of 141.6 spikes/s, runs as 7 ms, 142.9 spikes/s. So a rate whose interval is a whole number of ms
    goes into ``MEAN``, and any other into a constant signal on the rate (``DESCENDING_COMMANDS``),
    with ``MEAN`` at zero, which the engine reads as it is. A tract that already has a constant signal
    keeps it, with its window, and takes the rate there: the engine adds the two places. A tract whose
    rate follows a signal of another shape (a ramp, a series of points) has no single rate, and
    ``rate_hz`` is refused for it.

    ``slow_depth`` and ``beta_depth`` modulate the rate of every axon of the tract together, as a
    fraction of it: ``rate · (1 + slow_depth · s(t) + beta_depth · β(t))``, where ``s`` and ``β`` are
    the two signals of :func:`common_modulation`, drawn over the duration of the scenario from
    ``modulation_seed`` (the seed of the scenario, without it). Giving one of them writes the rate
    (``rate_hz``, or the one the tract runs at) as a series of points every 2 ms, which ends with the
    duration of the scenario: a longer run leaves the tract silent from there on. Tracts given the
    same seed share the signals. Another seed of the scenario does not draw them again.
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
    if rate_hz is not None and not rate_hz > 0:
        raise ValueError(f"the mean rate must be positive: {rate_hz}")
    if slow_depth is not None or beta_depth is not None:
        depths = [0.0 if d is None else float(d) for d in (slow_depth, beta_depth)]
        if not all(d >= 0 and math.isfinite(d) for d in depths):
            raise ValueError(f"the depth of a modulation is a fraction of the rate, zero or more: {depths}")
        rate = _running_rate(scenario, tract, rows[0]) if rate_hz is None else float(rate_hz)
        _modulate(scenario, tract, rate, *depths, scenario.seed if modulation_seed is None else int(modulation_seed))
        values["MEAN"] = 0
    elif rate_hz is not None:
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


def common_modulation(seed: int, duration_ms: float, step_ms: float = 2.0) -> tuple[Any, Any, Any]:
    """The two signals that modulate the rate of a command: ``(times_ms, slow, beta)``, NumPy arrays.

    ``slow`` is Gaussian noise low-pass filtered at 5 Hz and ``beta`` Gaussian noise band-pass filtered
    from 15 to 30 Hz (4th-order Butterworth, zero phase), at points every ``step_ms`` from 0 to
    ``duration_ms``, each with mean zero and unit standard deviation over them. They are drawn 1 s
    longer at each end and cut, by NumPy's ``default_rng(1000 + seed)`` and ``default_rng(2000 + seed)``:
    the same seed gives the same signals. They are those of section 26.3 of ``MODEL-NOTES.md``. ``beta``
    is also what an EEG of the model would see of the oscillation, with no noise of measurement.
    """
    import numpy as np
    try:
        from scipy import signal
    except ImportError as e:  # pragma: no cover - depends on the installation
        raise ImportError('a common modulation needs SciPy: pip install "pyremoto[calibrate]" '
                          '(or "./python[calibrate]" from the repository)') from e
    if not (duration_ms > 0 and step_ms > 0 and math.isfinite(duration_ms)):
        raise ValueError(f"the duration and the step must be positive: {duration_ms}, {step_ms}")
    fs = 1000.0 / step_ms
    if not fs > 2 * BETA_HZ[1]:
        raise ValueError(f"points every {step_ms} ms do not hold an oscillation of {BETA_HZ[1]:g} Hz")
    times = np.arange(0.0, duration_ms + step_ms / 2, step_ms)
    margin = int(fs)

    def noise(seed: int, sos: Any) -> Any:
        x = np.random.default_rng(seed).standard_normal(times.size + 2 * margin)
        y = signal.sosfiltfilt(sos, x)[margin:margin + times.size]
        return (y - y.mean()) / y.std()

    nyquist = fs / 2
    slow = noise(1000 + seed, signal.butter(4, SLOW_HZ / nyquist, output="sos"))
    beta = noise(2000 + seed, signal.butter(4, [BETA_HZ[0] / nyquist, BETA_HZ[1] / nyquist], "band", output="sos"))
    return times, slow, beta


def _signal_row(scenario: Scenario, tract: str) -> dict[str, Any] | None:
    """The modulating signal of the tract, or None when the scenario has no row for it."""
    if "DESCENDING_COMMANDS" not in scenario.tables:
        return None
    rows = scenario.table("DESCENDING_COMMANDS").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)
    return rows[0] if rows else None


def _single_rate(tract: str, shape: str | None) -> None:
    if shape not in (None, "none", "constant"):
        raise ValueError(f"the rate of the tract {tract} follows a signal over time ({shape!r}, in "
                         "DESCENDING_COMMANDS): it has no single mean rate to set")


def _set_rate(scenario: Scenario, tract: str, rate_hz: float) -> float:
    """Writes the rate where the engine reads it as it is; returns the ``MEAN`` that goes with it."""
    row = _signal_row(scenario, tract)
    shape = row.get("CD_SIGNAL") if row else None
    _single_rate(tract, shape)
    interval = 1000.0 / rate_hz
    if shape == "constant":
        on_rate = row.get("MOD_TYPE") == "rate"
        scenario.table("DESCENDING_COMMANDS").set({"AMP": rate_hz if on_rate else interval},
                                                  CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)
        return 0
    whole = round(interval)
    if whole >= 1 and abs(interval - whole) <= 1e-9 * interval:
        return float(whole)
    if row is None:
        below, above = math.floor(interval), math.ceil(interval)
        runs = " and ".join(f"{1000.0 / m:g}" for m in (above, below) if m >= 1)
        raise ValueError(f"the tract {tract} has no row in DESCENDING_COMMANDS to take a rate of {rate_hz:g}/s, "
                         "and the engine reads its mean interval as a whole number of ms: the nearest rates that "
                         f"run are {runs}/s")
    _set_signal(scenario, tract, "constant", rate_hz, _ALWAYS_MS)
    return 0


def _set_signal(scenario: Scenario, tract: str, shape: str, amplitude: float, end_ms: float) -> None:
    values = {"CD_SIGNAL": shape, "MOD_TYPE": "rate", "TINI": 0, "TFIN": end_ms, "AMP": amplitude, "FREQ": 0,
              "WIDTH": 0, "DELAY": 0}
    table = scenario.table("DESCENDING_COMMANDS")
    table.set({k: v for k, v in values.items() if k in table.columns}, CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)


def _running_rate(scenario: Scenario, tract: str, row: Mapping[str, Any]) -> float:
    """The rate at which the engine runs the tract as the scenario declares it."""
    signal = _signal_row(scenario, tract)
    shape = signal.get("CD_SIGNAL") if signal else None
    _single_rate(tract, shape)
    interval = int(row.get("MEAN") or 0)
    rate = 1000.0 / interval if interval > 0 else 0.0
    if shape == "constant":
        amplitude = float(signal.get("AMP") or 0)
        if signal.get("MOD_TYPE") == "rate":
            rate += amplitude
        else:
            rate = 1000.0 / (interval + amplitude) if interval + amplitude > 0 else 0.0
    if not rate > 0:
        raise ValueError(f"the tract {tract} has no rate to modulate in this scenario: give rate_hz")
    return rate


def _modulate(scenario: Scenario, tract: str, rate_hz: float, slow_depth: float, beta_depth: float, seed: int) -> None:
    """Writes the rate of the tract as a series: the plateau with the two signals of the seed on it."""
    row = _signal_row(scenario, tract)
    if row is None:
        raise ValueError(f"the tract {tract} has no row in DESCENDING_COMMANDS to take a modulation")
    _single_rate(tract, row.get("CD_SIGNAL"))
    times, slow, beta = common_modulation(seed, scenario.duration_ms)
    rate = rate_hz * (1.0 + slow_depth * slow + beta_depth * beta)
    _set_signal(scenario, tract, "series", 0, float(times[-1]))
    scenario.settings.setdefault("tractSeries", {})[f"DT:{tract}"] = [[float(t), round(float(r), 4)]
                                                                      for t, r in zip(times, rate)]


def calibrate(scenario: Scenario | str | Path, targets: Mapping[str, float], *,
              tract: str | Sequence[str] = "CM_ext",
              nuclei: Sequence[str] | Mapping[str, Sequence[str]] | None = None,
              space: Mapping[str, tuple[float, float]] | None = None, weights: Mapping[str, float] | None = None,
              n_trials: int = 25, seeds: Sequence[int] | None = None, duration_ms: float | None = None,
              sampler: Any = None, sampler_seed: int = 42, undefined: float = 1000.0,
              simulate: Callable[[Scenario], Mapping[str, float]] | None = None,
              progress: Callable[[Trial], None] | None = None, threads: int | None = None,
              jar: str | Path | None = None, java: str | Path | None = None) -> Calibration:
    """Searches the descending command that brings the measures of the scenario to their targets.

    ``targets`` maps each measure, written as ``remoto sweep --measure`` takes it, to the value it
    should have: ``{"rate_mean(disparos-SOL,1000,3000)": 12.0, "rate_sd(disparos-SOL,1000,3000)":
    3.0}`` (:func:`rate_targets` writes these two), a force, ``{"mean(forca-SOL,1000,3000)": 150.0}``,
    or a common input, ``{"coherence(disparos-SOL,1000,11000,1,5,12)": 0.3}``. The cost of a candidate
    is :func:`relative_error`, with the ``weights`` of the targets: 1 for each target without one.

    ``space`` gives the range searched for each property of the tract, ``(lowest, highest)``:
    ``axons``, ``connectivity`` (0 to 1), ``rate_hz`` and ``order`` (the gamma order, a continuous
    number). Without it, :data:`DEFAULT_SPACE`: the first three. A property that is not in the
    space stays as the scenario has it. ``nuclei`` limits the connectivity to those motoneuron
    pools.

    ``tract`` can be several tracts, ``["CM_ext", "RBE_ext"]``: each is searched with its own values,
    and the parameters are named by the tract, ``"CM_ext.rate_hz"``. A range given for ``"rate_hz"``
    is that of each of them, and one given for ``"CM_ext.rate_hz"`` that of this tract alone;
    ``nuclei`` can then map a tract to its pools.

    Two more keys of ``space`` modulate the rate of every axon together, of all the tracts at once:
    ``slow_depth``, the depth of a slow modulation (0 to 5 Hz), and ``beta_depth``, that of an
    oscillation from 15 to 30 Hz, both as a fraction of the rate (:func:`set_descending_command`).
    The signals are drawn from each seed, so each of ``seeds`` runs with a realization of its own.

    Each candidate is one ``remoto sweep`` over ``seeds`` (the seed of the scenario alone, without
    them), and each measure is its mean across the seeds, so that a command is not chosen for one
    lucky draw. ``n_trials`` candidates are tried; a calibration costs ``n_trials × len(seeds)``
    simulations. ``sampler`` is an Optuna sampler; without it, the Tree-structured Parzen Estimator
    with ``sampler_seed``, so the same call tries the same candidates. ``simulate`` replaces the
    runner: a function from the candidate scenario to its measures (to run on a server, or to
    test). ``progress`` is called with each :class:`Trial` as it ends.

    Returns the best command, its measures and cost, the scenario with it written in, and every
    trial (:class:`Calibration`, which also says when the cost stopped falling and which other
    commands came near the best one). The scenario given is not changed.
    """
    try:
        import optuna
    except ImportError as e:  # pragma: no cover - depends on the installation
        raise ImportError('calibrate needs Optuna: pip install "pyremoto[calibrate]" '
                          '(or "./python[calibrate]" from the repository)') from e

    base = scenario.copy() if isinstance(scenario, Scenario) else Scenario.load(scenario)
    targets = {str(k): float(v) for k, v in targets.items()}
    relative_error({}, targets, weights=weights, undefined=undefined)  # refuses bad targets before any simulation
    declared = _weights(targets, weights)
    several = not isinstance(tract, str)
    tracts = list(tract) if several else [tract]
    if not tracts or len(set(tracts)) != len(tracts):
        raise ValueError(f"the tracts to search, each once: {tracts}")
    ranges = _space(DEFAULT_SPACE if space is None else space, tracts if several else None)
    modulated = any(name in ranges for name in _MODULATION)
    if n_trials < 1:
        raise ValueError(f"at least one trial: {n_trials}")
    seed_list = [int(s) for s in (seeds if seeds is not None else [base.seed])]
    if not seed_list:
        raise ValueError("at least one seed")
    pools = _pools(nuclei, tracts)

    def write(params: Mapping[str, float], seed: int | None = None) -> Scenario:
        candidate = base.copy()
        if seed is not None:
            candidate.seed = seed
        if modulated and duration_ms is not None and duration_ms > base.duration_ms:
            candidate.duration_ms = duration_ms  # the signals have to last as long as the run
        common = {name: params[name] for name in _MODULATION if name in params}
        for name in tracts:
            own = {p: params[f"{name}.{p}" if several else p] for p in _PARAMETERS
                   if (f"{name}.{p}" if several else p) in params}
            set_descending_command(candidate, name, nuclei=pools[name], **own, **common)
        candidate.duration_ms = base.duration_ms
        return candidate

    write({})  # the tracts exist and are active
    if modulated:  # and can take the modulation, with the rate of the scenario or that of the space
        write({name: high for name, (low, high) in ranges.items()})

    def measure(params: Mapping[str, float]) -> dict[str, float]:
        candidate = write(params)
        if simulate is not None:
            return {str(k): float(v) for k, v in simulate(candidate).items()}
        options = dict(duration_ms=duration_ms, threads=threads, jar=jar, java=java)
        if modulated:  # the modulation is drawn from the seed, so each seed is a scenario
            rows = [sweep_local(write(params, seed), "seed", [seed], list(targets), **options)[0] for seed in seed_list]
        else:
            rows = sweep_local(candidate, "seed", seed_list, list(targets), **options)
        return {name: _mean([row[name] for row in rows]) for name in targets}

    trials: list[Trial] = []

    def objective(trial: Any) -> float:
        params: dict[str, float] = {}
        for name, (low, high) in ranges.items():
            if name.rpartition(".")[2] == "axons":
                params[name] = trial.suggest_int(name, int(low), int(high))
            else:
                params[name] = trial.suggest_float(name, float(low), float(high))
        measures = measure(params)
        cost = relative_error(measures, targets, weights=declared, undefined=undefined)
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
    return Calibration(dict(best.params), best.cost, dict(best.measures), targets, write(best.params), trials, study,
                       ranges, declared, write)


def _pools(nuclei: Sequence[str] | Mapping[str, Sequence[str]] | None,
           tracts: Sequence[str]) -> dict[str, Sequence[str] | None]:
    """The motoneuron pools whose connectivity each tract searches; None for every pool it reaches."""
    if not isinstance(nuclei, Mapping):
        return {name: nuclei for name in tracts}
    unknown = [name for name in nuclei if name not in tracts]
    if unknown:
        raise KeyError(f"nuclei for the tract {unknown[0]!r}, which is not searched; tracts: {list(tracts)}")
    return {name: nuclei.get(name) for name in tracts}


def _space(space: Mapping[str, tuple[float, float]], tracts: Sequence[str] | None) -> dict[str, tuple[float, float]]:
    """The range of each parameter of the search, in the order of ``space``. With ``tracts``, a property
    is a parameter of each one, named by it, and a range given for one tract is that of this tract."""
    ranges: dict[str, tuple[float, float]] = {}
    for key, bounds in space.items():
        owner, _, name = key.rpartition(".")
        if key in _MODULATION:
            ranges[key] = _range(key, key, bounds)
        elif not owner and name in _PARAMETERS:
            for full in [name] if tracts is None else [f"{t}.{name}" for t in tracts]:
                ranges[full] = _range(full, name, space.get(full, bounds))
        elif tracts is not None and owner in tracts and name in _PARAMETERS:
            ranges[key] = _range(key, name, bounds)
        else:
            known = list(_PARAMETERS + _MODULATION)
            where = "" if tracts is None else f", the first {len(_PARAMETERS)} also as 'TRACT.name', of {list(tracts)}"
            raise KeyError(f"unknown property of the command: {key!r}; there are {known}{where}")
    if not ranges:
        raise ValueError("the space has no property to search")
    return ranges


def _range(full: str, name: str, bounds: tuple[float, float]) -> tuple[float, float]:
    low, high = (float(b) for b in bounds)
    if not low <= high:
        raise ValueError(f"the range of {full} is backwards: {bounds}")
    floor = 0.0 if name == "connectivity" or name in _MODULATION else 1.0 if name == "axons" else None
    if (floor is not None and low < floor) or (floor is None and not low > 0):
        raise ValueError(f"the range of {full} starts too low: {bounds}")
    if name == "connectivity" and high > 1:
        raise ValueError(f"the probability of connection goes from 0 to 1: {bounds}")
    return low, high


def _mean(values: Sequence[float]) -> float:
    """The mean of the values that exist; nan when none does."""
    finite = [v for v in values if v is not None and math.isfinite(v)]
    return sum(finite) / len(finite) if finite else math.nan


def _text(value: float) -> str:
    value = float(value)
    return str(int(value)) if value == int(value) else repr(value)
