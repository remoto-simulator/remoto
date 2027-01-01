"""The maximal contraction of a muscle in the model, and the level of a contraction in % of it.

People are studied at a percentage of their maximal voluntary contraction. For the model to be at the
same level, its maximum has to be that of the whole pool, and not the torque at a command chosen
beforehand: in the published pools, a tract at 250 spikes/s leaves most of the fast units silent
(MODEL-NOTES.md, section 23.6).

**The definition.** The maximal contraction of a set of muscles, in a scenario, is the mean torque from
1.5 to 2.5 s with the descending tract in a Poisson process at a constant rate, at the lowest rate of
a grid of 25 spikes/s at which every motoneuron of those muscles is active in most of the seeds (1 to
5). A motoneuron is active with two spikes or more in that second, and those that the scenario takes
from the pool (``motoneuronLoss``) are not waited for. Everything else stays as the scenario has it:
the angle of the joint, the muscle model, the forces, the afferents.

Most of the seeds, and not all of them, because the last units to be recruited come and go with the
seed: asking for all makes the command rise with the number of seeds, without a new unit in the pool.

>>> from pyremoto import maximal_contraction
>>> found = maximal_contraction("maximal-contraction-ta", ["TA"], tract="CM_flex", from_hz=25)
>>> found.command_hz, found.torque, found.rates["TA"]
>>> found.percent(5.3)      # the level of a torque of 5.3 N·m, in % of the maximum

The rates of the units come with it, because the rule says nothing about them: a pool can need rates
that no person reaches to fire whole. They are to be read beside those of people at the maximal
contraction of the same muscle. So is the rate of the tract, which is that of each of its axons: above
100 spikes/s, the most that a descending neuron is known to sustain (section 26.4), a warning says so
and the result stands.

From the command line: ``python -m pyremoto maximal maximal-contraction-ta --muscle TA --tract CM_flex --from-hz 25``.
"""

from __future__ import annotations

import math
import tempfile
import warnings
from concurrent.futures import Future, ThreadPoolExecutor
from dataclasses import dataclass, field
from pathlib import Path
from typing import Callable, Iterable, Iterator, Sequence

import numpy as np

from .execute import run_local
from .run import Neuron, Run
from .scenario import Scenario, scenario_file

FROM_MS = 1500.0
TO_MS = 2500.0
STEP_HZ = 25.0
SEEDS = (1, 2, 3, 4, 5)
#: The most that a descending axon sustains in a contraction that is held, spikes/s (MODEL-NOTES.md, section 26.4).
AXON_LIMIT_HZ = 100.0
ACTIVE_SPIKES = 2
_TYPES = {"S": 0, "FR": 1, "FF": 2}  # the order of recruitment, in which the types are given
_COARSE = 4  # the grid is first walked in strides of this many steps, with one seed...
_NEAR = 0.95  # ...up to a rate with this share of the units active


@dataclass(frozen=True)
class Contraction:
    """What one run at a constant command gives, in the window of the measure."""

    rate_hz: float
    seed: int
    torque: float
    #: mean force of each muscle, N
    forces: dict[str, float]
    #: active and total motoneurons of each muscle and type, without the lost ones: ``{"TA": {"S": (250, 250), ...}}``
    active: dict[str, dict[str, tuple[int, int]]]
    #: median rate of the active motoneurons of each muscle and type, spikes/s; NaN when none is
    rates: dict[str, dict[str, float]]

    @property
    def whole(self) -> bool:
        """Whether every motoneuron of the muscles is active."""
        return all(n == total for types in self.active.values() for n, total in types.values())

    @property
    def share(self) -> float:
        """The share of the motoneurons of the muscles that are active, from 0 to 1."""
        units = [unit for types in self.active.values() for unit in types.values()]
        return sum(n for n, _ in units) / sum(total for _, total in units)


@dataclass
class MaximalContraction:
    """The maximal contraction of a scenario, as :func:`maximal_contraction` finds it."""

    muscles: list[str]
    #: the tract that drives them, or the list of the tracts when each muscle has its own
    tract: str | list[str]
    #: the lowest rate of the grid with every motoneuron active in most of the seeds; None when none is
    command_hz: float | None
    #: every run made in the search, in the order of the rate and of the seed
    runs: list[Contraction] = field(repr=False)
    engine_version: str = ""

    @property
    def at_command(self) -> list[Contraction]:
        """The runs at the command found, one per seed."""
        return [r for r in self.runs if r.rate_hz == self.command_hz]

    @property
    def torque(self) -> float:
        """The maximal torque, N·m: the mean over the seeds. That of plantar flexion is negative."""
        self._found()
        return float(np.mean([r.torque for r in self.at_command]))

    @property
    def torque_range(self) -> tuple[float, float]:
        """The lowest and the highest torque over the seeds, N·m."""
        self._found()
        values = [r.torque for r in self.at_command]
        return min(values), max(values)

    @property
    def forces(self) -> dict[str, float]:
        """The mean force of each muscle over the seeds, N."""
        self._found()
        return {m: float(np.mean([r.forces[m] for r in self.at_command])) for m in self.muscles}

    @property
    def rates(self) -> dict[str, dict[str, float]]:
        """The median rate of each type, spikes/s: the mean over the seeds."""
        self._found()
        first = self.at_command[0].rates
        return {m: {t: float(np.mean([r.rates[m][t] for r in self.at_command])) for t in first[m]}
                for m in self.muscles}

    def percent(self, torque: float) -> float:
        """The level of a torque, in % of the maximal one, by their sizes: the sign of the engine is that of the
        direction, and plantar flexion is negative."""
        return 100.0 * abs(torque) / abs(self.torque)

    def _found(self) -> None:
        if self.command_hz is None:
            top = max((r.rate_hz for r in self.runs), default=math.nan)
            raise ValueError(f"no rate of the grid up to {top:g} spikes/s has every motoneuron of "
                             f"{self.muscles} active in most of the seeds: this scenario has no maximal contraction")


def set_constant_command(scenario: Scenario, tract: str | Sequence[str], rate_hz: float, duration_ms: float) -> Scenario:
    """Writes a constant command into the scenario, in place: the tract in a Poisson process at that rate.

    What the scenario had for the tract (a ramp, a series of points, a mean interval, a gamma order) gives way to it.
    With several tracts, each gets the same command.
    """
    if not rate_hz > 0:
        raise ValueError(f"the rate of the tract must be positive: {rate_hz}")
    if not isinstance(tract, str):
        if not tract:
            raise ValueError("name at least one tract")
        for name in tract:
            set_constant_command(scenario, name, rate_hz, duration_ms)
        return scenario
    where = {"CD_NUCLEUS": "DT", "CD_NEURON_TYPE": tract}
    types = scenario.table("NEURON_TYPE")
    rows = types.rows(**where)
    if len(rows) != 1 or not rows[0].get("ACTIVE"):
        active = sorted(r["CD_NEURON_TYPE"] for r in types.rows(CD_NUCLEUS="DT", CD_CATEGORY="TR") if r.get("ACTIVE"))
        raise KeyError(f"no active descending tract {tract!r} in this scenario; active: {active}")
    commands = scenario.table("DESCENDING_COMMANDS")
    if not commands.rows(**where):
        raise ValueError(f"the tract {tract} has no row in DESCENDING_COMMANDS to take the command")
    types.set({"DISTRIBUTION": "P", "MEAN": 0}, **where)
    values = {"CD_SIGNAL": "constant", "MOD_TYPE": "rate", "TINI": 0, "TFIN": duration_ms, "AMP": float(rate_hz),
              "FREQ": 0, "WIDTH": 0, "DELAY": 0}
    commands.set({k: v for k, v in values.items() if k in commands.columns}, **where)
    scenario.duration_ms = duration_ms
    return scenario


def measure_contraction(run: Run, muscles: Sequence[str], rate_hz: float = math.nan,
                        from_ms: float = FROM_MS, to_ms: float = TO_MS) -> Contraction:
    """The torque, the forces and the units of a run in a window, as the definition counts them."""
    active: dict[str, dict[str, tuple[int, int]]] = {}
    rates: dict[str, dict[str, float]] = {}
    for muscle in muscles:
        neurons, trains = _trains(run, muscle)
        by_type: dict[str, list[int]] = {}
        # in the order of size, which is that of the types and, in each, that of the table
        units = sorted(zip(neurons, trains), key=lambda unit: _TYPES.get(unit[0].type, len(_TYPES)))
        for neuron, train in units[:len(units) - _lost(run, muscle, len(units))]:
            count = int(np.count_nonzero((train >= from_ms) & (train < to_ms)))
            by_type.setdefault(neuron.type, []).append(count)
        seconds = (to_ms - from_ms) / 1000.0
        active[muscle], rates[muscle] = {}, {}
        for kind, counts in by_type.items():
            firing = [c for c in counts if c >= ACTIVE_SPIKES]
            active[muscle][kind] = (len(firing), len(counts))
            rates[muscle][kind] = float(np.median(firing)) / seconds if firing else math.nan
    return Contraction(rate_hz, run.seed, _mean(run, "torque", from_ms, to_ms),
                       {m: _mean(run, f"force-{m}", from_ms, to_ms) for m in muscles}, active, rates)


def contraction_at(scenario: Scenario, muscles: Sequence[str], tract: str | Sequence[str], rate_hz: float, seed: int,
                   jar: str | Path | None = None, java: str | Path | None = None) -> tuple[Contraction, str]:
    """One run of the search, at a constant command, and the version of the engine. The scenario is not changed."""
    with tempfile.TemporaryDirectory(prefix="remoto-maximal-") as folder:
        ready = set_constant_command(scenario.copy(), tract, rate_hz, TO_MS)
        with run_local(ready, Path(folder) / "run", seed=seed, threads=1, jar=jar, java=java) as run:
            return measure_contraction(run, muscles, rate_hz), run.engine_version


def maximal_contraction(scenario: Scenario | str | Path, muscles: Iterable[str], *, tract: str | Sequence[str],
                        seeds: Sequence[int] = SEEDS, step_hz: float = STEP_HZ, from_hz: float = 100.0,
                        to_hz: float = 1000.0, parallel: int = 1, jar: str | Path | None = None,
                        java: str | Path | None = None,
                        progress: Callable[[Contraction], None] | None = None,
                        make: Callable[[float, int], tuple[Contraction, str]] | None = None) -> MaximalContraction:
    """Finds the maximal contraction of ``muscles`` in a scenario: see the definition above.

    ``tract`` is the descending tract that drives them (``"CM_ext"`` for the triceps surae, ``"CM_flex"``
    for the tibialis anterior), or the list of the tracts in a scenario with one for each muscle, which
    then all run at the same rate. The grid goes from ``from_hz`` to ``to_hz`` in steps of ``step_hz``. It is
    walked first in strides of four steps with the first seed, up to a rate with 95% of the units active,
    and then four steps at a time, from the step after the stride before it, with as many seeds as make most
    of them, and with the others only at a rate that can still be the one. So a pool
    whole at a rate below that would be missed, if its units fell silent at a higher one. A pool already
    whole at ``from_hz`` may be whole below it too: a warning says so, and the grid has to start lower.
    Another warning says when the command found is above :data:`AXON_LIMIT_HZ`.

    ``parallel`` is the number of simulations at the same time, one thread each: the
    command and the torque are the same in any number. ``progress`` is called with each run as it ends. The scenario is not changed.
    ``make`` gives the run of a rate and a seed in the place of :func:`contraction_at`, for a caller that keeps the runs.
    """
    muscles = [muscles] if isinstance(muscles, str) else list(muscles)
    if not muscles:
        raise ValueError("name at least one muscle")
    if not seeds:
        raise ValueError("give at least one seed")
    if not step_hz > 0 or not 0 < from_hz <= to_hz:
        raise ValueError(f"the grid needs a positive step and 0 < from_hz <= to_hz: {from_hz}, {to_hz}, {step_hz}")
    base = scenario if isinstance(scenario, Scenario) else Scenario.load(scenario_file(scenario))
    grid = [from_hz + i * step_hz for i in range(int((to_hz - from_hz) / step_hz + 1e-9) + 1)]
    make = make or (lambda rate, seed: contraction_at(base, muscles, tract, rate, seed, jar, java))
    asked: dict[tuple[float, int], Future] = {}
    done: dict[tuple[float, int], Contraction] = {}
    version = ""

    with ThreadPoolExecutor(max_workers=max(1, parallel)) as pool:
        def measure(points: list[tuple[float, int]]) -> Iterator[Contraction]:
            # in the order of the points: a run made ahead that fails is an error only if the search gets to it
            nonlocal version
            for point in points:
                if point not in asked:
                    asked[point] = pool.submit(make, *point)
            for point in points:
                if point not in done:
                    done[point], version = asked[point].result()
                    if progress is not None:
                        progress(done[point])
                yield done[point]

        try:
            strides = list(range(_COARSE - 1, len(grid), _COARSE))
            if not strides or strides[-1] != len(grid) - 1:
                strides.append(len(grid) - 1)
            start, width = len(grid), max(1, parallel)
            for at in range(0, len(strides), width):
                ahead = measure([(grid[i], seeds[0]) for i in strides[at:at + width]])
                near = next((k for k, found in enumerate(ahead, at) if found.share >= _NEAR), None)
                if near is not None:
                    start = strides[near - 1] + 1 if near > 0 else 0
                    break
            command = None
            most = len(seeds) // 2 + 1
            for at in range(start, len(grid), _COARSE):
                rates = grid[at:at + _COARSE]
                first = list(measure([(rate, seed) for rate in rates for seed in seeds[:most]]))
                # with too few of the first seeds whole, the others cannot make most of them
                rates = [rate for i, rate in enumerate(rates)
                         if sum(r.whole for r in first[i * most:(i + 1) * most]) + len(seeds) - most >= most]
                list(measure([(rate, seed) for rate in rates for seed in seeds[most:]]))
                command = next((rate for rate in rates if sum(done[rate, seed].whole for seed in seeds) >= most), None)
                if command is not None:
                    break
        finally:
            # what was asked ahead and did not start is not needed
            pool.shutdown(wait=False, cancel_futures=True)
    if command == grid[0]:
        warnings.warn(f"every motoneuron of {muscles} is already active at {command:g} spikes/s, the first rate of "
                      "the grid: start lower (from_hz), since the maximal contraction is at the lowest rate that does it",
                      stacklevel=2)
    if command is not None and command > AXON_LIMIT_HZ:
        warnings.warn(f"the maximal contraction of {muscles} asks each axon of the tract for {command:g} spikes/s, and no descending "
                      f"neuron is known to sustain more than some {AXON_LIMIT_HZ:g} (MODEL-NOTES.md, section 26.4): more axons, "
                      "with the same connectivity, give about the same force at a lower rate", stacklevel=2)
    named = tract if isinstance(tract, str) else list(tract)
    return MaximalContraction(muscles, named, command, [done[k] for k in sorted(done)], version)


def _trains(run: Run, muscle: str) -> tuple[list[Neuron], list[np.ndarray]]:
    """The motoneurons of a muscle and their trains. A run in which none of them fires has no such output."""
    try:
        output = run.spikes(f"spikes-{muscle}")
    except KeyError:
        neurons = [n for n in run.neurons if n.nucleus == muscle and n.category == "MN"]
        if not neurons:
            raise
        return neurons, [np.empty(0)] * len(neurons)
    return output.neurons, output.trains


def _lost(run: Run, muscle: str, pool: int) -> int:
    """How many motoneurons the scenario takes from the pool, from the largest down, as the engine counts them."""
    settings = run.scenario.get("legacy", {}).get("settings", {})
    return int(pool * settings.get("motoneuronLoss", {}).get(muscle, 0))


def _mean(run: Run, name: str, from_ms: float, to_ms: float) -> float:
    series = run.series(name)
    window = (series.times_ms >= from_ms) & (series.times_ms < to_ms)
    if not window.any():
        raise ValueError(f"the run has no value of {name} from {from_ms:g} to {to_ms:g} ms")
    return float(np.mean(series.values[window]))
