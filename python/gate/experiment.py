"""The twelve measures of the gate on one model: from the runs of a :class:`lab.Lab` to one value per seed and step.

The order is that of section 42 of ``docs/model-notes/calibration-and-person.md``. In a contraction: the maximal
torque of the configuration, then the command that holds the level, found by the torque alone, and only then the
runs that are measured. At rest: the threshold and the largest M wave of the seed, and then the current. The
command is the one of the step of the scenario at both steps; a current is a multiple of a threshold, or gives a
size, so it is found again at each step, by the same rule.
"""

from __future__ import annotations

import math
from concurrent.futures import ThreadPoolExecutor
from dataclasses import dataclass
from typing import Any, Callable, Iterator, Sequence

import numpy as np

import conditions as c
import measures as m
from lab import Lab, NoValue, Pending, Record
from pyremoto import Scenario

#: Section 42.3: the number of units of each measure of the pool, and the muscle that has them.
UNITS = {1: ("SOL", 12), 2: ("TA", 17), 3: ("TA", 18), 4: ("SOL", 9), 5: ("MG", 9)}
#: Section 42.4: the level is within 1% of the maximal torque.
LEVEL_TOLERANCE = 0.01
#: The first guess of a command comes from constant commands this far apart, in spikes/s (section 17), in a tract with the
#: axons of the published scenarios. With more axons they are as many times closer, so that the input grows by the same steps.
MAP_STEP_HZ, MAP_WINDOW, MAP_END = 20.0, (1500.0, 2500.0), 2500.0
#: The currents tried are multiples of this (section 42.2, measure 7), in blocks of 10 mA, up to a current that no
#: stimulator of people gives.
CURRENT_STEP, CURRENT_BLOCK, CURRENT_LIMIT = 0.25, 40, 200.0
#: A spike within this time of the pulse came from the axon under the electrode, and a later one from the reflex.
DIRECT_MS = 15.0


@dataclass(frozen=True)
class Value:
    """The result of one measure in one seed at one step, and how it was reached."""

    model: str
    measure: int
    step_factor: float
    seed: int
    #: None when the model gives no value; ``why`` then says the reason
    value: float | None
    #: the same measure with every unit that fires, in the measures of the pool: published, and it does not count
    all_units: float | None = None
    why: str | None = None
    detail: dict[str, Any] | None = None


#: The start of the reason of a value that is missing because its calculation failed, and not because of the model.
DEFECT = "defect of the analysis"
#: Why a calculation ends with no number, in the measures that can.
NO_NUMBER = {1: "no unit has a pair that meets the limits, so there is no ΔF",
             3: "none of the units starts to fire before the peak of the torque",
             11: "the EMG does not leave its baseline between 20 and 50 ms after the pulse, or is away from it at 20 ms",
             12: "the mean trace does not pass its limit from 40 to 60 ms after the start of the turn"}

#: What is left when the runs of a measure are there: it gives the value, that of every unit, and how it was reached.
Calculation = Callable[[], tuple[float, float, dict[str, Any]]]


class Experiment:
    """One model, ``calibrated`` or ``comparator``, in one folder of runs. The second gate has its own measures, and takes
    from here the maximal contraction, the search of the command and the curve of currents."""

    #: When the torque of a constant command is read, and when its run ends.
    map_window, map_end = MAP_WINDOW, MAP_END
    no_number = NO_NUMBER
    #: The names, in the file of a command, of what its search tried in the first seed and in all of them.
    tried_in = ("seed_1", "seeds_1_to_5")

    @property
    def seeds(self) -> Sequence[int]:
        return c.SEEDS

    def _condition(self, measure: int) -> c.Contraction:
        return c.CONTRACTIONS[measure]

    def _base(self, measure: int, step_factor: float, seed: int) -> Scenario:
        return c.base(self.model, measure, step_factor, seed)

    def __init__(self, lab: Lab, model: str):
        self.lab, self.model = lab, model
        self._commands: dict[int, dict[str, Any]] = {}
        self._of = {1: self._delta_f, 2: self._peak_rate, 3: self._threshold, 4: self._rate_variation, 5: self._mean_rate,
                    6: self._torque_variation, 7: self._m_wave, 8: self._twitch, 9: self._h_reflex, 10: self._pairs,
                    11: self._latency, 12: self._stretch}

    def ready(self, measure: int, step_factor: float, seed: int) -> Calculation:
        """The runs of a measure, made or found, and the calculation that is left to do on them. :class:`Pending` when a
        run is missing and the folder is only read."""
        return self._of[measure](step_factor, seed)

    def value(self, measure: int, step_factor: float, seed: int) -> Value:
        """The value of a measure: its runs, and then its calculation. A calculation that fails gives no value too, with
        a reason that says so: the other values do not wait for it (section 42.3, on a defect of the analysis)."""
        try:
            calculate = self.ready(measure, step_factor, seed)
            try:
                value, everyone, detail = calculate()
            except (NoValue, MemoryError):
                raise       # the second is of the machine: nothing is written, and it can be run again
            except Exception as error:
                return Value(self.model, measure, step_factor, seed, None, why=f"{DEFECT}: {type(error).__name__}: {error}")
        except NoValue as why:
            return Value(self.model, measure, step_factor, seed, None, why=str(why))
        if not math.isfinite(value):
            return Value(self.model, measure, step_factor, seed, None, _finite(everyone),
                         self.no_number.get(measure, "the calculation gives no number"), detail)
        return Value(self.model, measure, step_factor, seed, value, _finite(everyone), None, detail)

    # ------------------------------------------------------------------------ a contraction: maximum and command

    def _posture(self, measure: int, step_factor: float = 1.0, seed: int | None = None) -> tuple[c.Contraction, Scenario]:
        contraction = self._condition(measure)
        return contraction, c.in_posture(self._base(measure, step_factor, self.seeds[0] if seed is None else seed), contraction)

    def _name(self, measure: int, what: str) -> str:
        return f"{self.model}-{_shared(measure):02d}-{what}"

    def maximal(self, measure: int) -> dict[str, Any]:
        """The maximal contraction of the configuration, one for the five seeds. Its torque has its sign (N·m)."""
        contraction, scenario = self._posture(measure)
        found = self.lab.maximal(scenario, self._name(measure, "maximum"), contraction.muscles,
                                 c.tracts(scenario, contraction.muscles), self.seeds,
                                 c.COMPARATOR_MAXIMUM_HZ if self.model == c.COMPARATOR else None)
        if not found["torque"]:
            raise NoValue("the maximal contraction has no torque")
        return found

    def command(self, measure: int) -> dict[str, Any]:
        """The command that holds the level of the contraction, at the step of the scenario."""
        if _shared(measure) not in self._commands:
            self._commands[_shared(measure)] = self._found_command(measure)
        return self._commands[_shared(measure)]

    def _found_command(self, measure: int) -> dict[str, Any]:
        contraction, scenario = self._posture(measure)
        maximal = self.maximal(measure)
        maximum = float(maximal["torque"])

        def make() -> dict[str, Any]:
            goal = contraction.level * abs(maximum)
            points, start = None, 1.0
            if contraction.kind == "triangle" and contraction.muscles == c.TIBIALIS:
                points = c.own_triangle(scenario, contraction.muscles)
                # its rates are those of the axons of the published scenario
                start = 1.0 / c.times_the_axons(scenario, contraction.muscles)
            else:
                rates, torques = self._map(measure, maximum, goal)
                if contraction.kind == "triangle":
                    points = c.triangle_of(rates, torques, goal)
                else:
                    held = np.maximum.accumulate(torques)
                    start = float(np.interp(goal, held, rates))

            def level(size: float, seeds: Sequence[int]) -> float:
                found = _together(lambda s: self._level(measure, maximum, points, size, s), seeds)
                return float(np.mean(found))

            size, tried = _search(lambda x: level(x, self.seeds[:1]), goal, LEVEL_TOLERANCE * abs(maximum), start)
            size, more = _search(lambda x: level(x, self.seeds), goal, LEVEL_TOLERANCE * abs(maximum), size)
            return {"kind": contraction.kind, "points": points, "size": size, "maximum": maximum,
                    "maximum_at_hz": maximal["command_hz"], "whole_pool": maximal["whole_pool"],
                    "level_percent": 100.0 * more[-1][1] / abs(maximum), **dict(zip(self.tried_in, (tried, more)))}

        key = [scenario.data, maximum, contraction.level, contraction.kind]
        return self.lab.kept("commands", self._name(measure, "command"), key, make, slot=False)

    def _map(self, measure: int, maximum: float, goal: float) -> tuple[list[float], list[float]]:
        """The torque that each constant command holds, from the base of the command to beyond the goal, in seed 1."""
        rates: list[float] = []
        torques: list[float] = []
        contraction, scenario = self._posture(measure)
        step = first = MAP_STEP_HZ / c.times_the_axons(scenario, contraction.muscles)
        if contraction.kind == "triangle":
            first = 0.0 if c.triangle_from_zero(scenario) else \
                max(c.rest_rate(scenario, t) for t in c.tracts(scenario, contraction.muscles))
        while not torques or torques[-1] < 1.25 * goal:
            rate = first + step * len(rates)
            if rate > 1000.0:
                raise NoValue(f"no constant command up to 1000 spikes/s holds {goal:.3g} N·m")
            _, ready = self._posture(measure)
            record = self.lab.run(c.constant(ready, contraction.muscles, rate, self.map_end),
                                  self._name(measure, f"map-{rate:g}"), series=["torque"])
            rates.append(rate)
            torques.append(math.copysign(1.0, maximum) * _mean(record, *self.map_window))
        if contraction.kind == "triangle" and torques[0] >= goal:
            raise NoValue(f"the base of the command, {first:g} spikes/s, already holds the {goal:.3g} N·m of the peak")
        return rates, torques

    def _contraction(self, measure: int, points: Any, size: float, step_factor: float, seed: int) -> Record:
        """The run of a contraction. The search of the command and the measures read the same one."""
        contraction, scenario = self._posture(measure, step_factor, seed)
        muscles: Sequence[str] = ()
        if contraction.kind == "triangle":
            c.triangle(scenario, contraction.muscles, points, size)
            muscles = [UNITS[measure][0]]
        elif contraction.kind == "hold":
            c.hold(scenario, contraction, size)
            muscles = ["SOL", "MG"] if contraction.muscles == c.TRICEPS else ["TA"]
        else:
            c.constant(scenario, contraction.muscles, size, contraction.end_ms)
        return self.lab.run(scenario, self._name(measure, f"{contraction.kind}-s{seed}-x{step_factor:g}"),
                            series=["torque"], muscles=muscles)

    def _level(self, measure: int, maximum: float, points: Any, size: float, seed: int) -> float:
        """The torque of a contraction, N·m, positive in the direction of the maximal one. It reads nothing else."""
        record = self._contraction(measure, points, size, 1.0, seed)
        return math.copysign(1.0, maximum) * self._reached(record, measure)[0]

    def _reached(self, record: Record, measure: int) -> tuple[float, float]:
        return _reached(record, self._condition(measure))

    def _measured(self, measure: int, step_factor: float, seed: int) -> tuple[Record, dict[str, Any]]:
        """The run that a measure reads, at the command found, and what was found."""
        found = self.command(measure)
        record = self._contraction(measure, found["points"], found["size"], step_factor, seed)
        reached, at = self._reached(record, measure)
        return record, {**_maximum_of(found), "command": found["size"], "at_ms": at,
                        "level_percent": 100.0 * reached / found["maximum"]}

    # ------------------------------------------------------------------------ the motor pool

    def _over_units(self, measure: int, step_factor: float, seed: int, of: Callable[..., np.ndarray], spikes: int,
                    *window: float) -> Calculation:
        """The median over the K largest units of what ``of(trains, record, detail)`` gives for each unit that fires.

        In measure 1 they are the K largest that have a ΔF, and the controls come from every unit that fires: the K
        largest of a whole pool come in last and almost together, with no control among them that starts 1 s before."""
        record, detail = self._measured(measure, step_factor, seed)

        def calculate() -> tuple[float, float, dict[str, Any]]:
            muscle, count = UNITS[measure]
            trains = m.that_fire(*record.units(muscle), spikes, *window)
            if not trains:
                raise NoValue(f"no unit of {muscle} fires")
            of_each = of(trains, record, detail)
            chosen = (of_each[np.isfinite(of_each)] if measure == 1 else of_each)[:count]
            value, n = m.median(chosen)
            everyone, n_all = m.median(of_each)
            return value, everyone, {**detail, "units": len(chosen), "units_with_value": n,
                                     "all_units": len(trains), "all_units_with_value": n_all}

        return calculate

    def _delta_f(self, step_factor: float, seed: int) -> Calculation:
        return self._over_units(1, step_factor, seed, lambda trains, *_: m.delta_f_of_units(trains), m.MIN_SPIKES)

    def _peak_rate(self, step_factor: float, seed: int) -> Calculation:
        return self._over_units(2, step_factor, seed, lambda trains, *_: m.peak_rate_of_units(trains), m.MIN_SPIKES)

    def _threshold(self, step_factor: float, seed: int) -> Calculation:
        def of(trains: m.Trains, record: Record, detail: dict[str, Any]) -> np.ndarray:
            times, torque = record.series("torque")
            return m.threshold_of_units(trains, times, 100.0 * torque / detail["maximum"], detail["at_ms"])

        return self._over_units(3, step_factor, seed, of, m.MIN_SPIKES)

    def _rate_variation(self, step_factor: float, seed: int) -> Calculation:
        return self._over_units(4, step_factor, seed, lambda trains, *_: m.rate_variation_of_units(trains, *c.STEADY),
                                m.MIN_INTERVALS + 1, *c.STEADY)

    def _mean_rate(self, step_factor: float, seed: int) -> Calculation:
        return self._over_units(5, step_factor, seed, lambda trains, *_: m.mean_rate_of_units(trains, *c.STEADY),
                                m.MIN_INTERVALS + 1, *c.STEADY)

    def _torque_variation(self, step_factor: float, seed: int) -> Calculation:
        record, detail = self._measured(6, step_factor, seed)
        return lambda: (m.torque_variation(record.series("torque"), c.TORQUE_WINDOWS), math.nan, detail)

    # ------------------------------------------------------------------------ the nerve and the H reflex

    def _single(self, measure: int, step_factor: float, seed: int) -> Scenario:
        """One pulse of 1 ms at rest, with no current yet; in measure 10, the pulse of its pairs."""
        scenario = c.pulse(c.base(self.model, measure, step_factor, seed), 0.0)
        return c.equal_pulses(scenario) if measure == 10 else scenario

    def curve(self, measure: int, step_factor: float, seed: int) -> dict[str, list[float]]:
        """The M wave and the H reflex of each current, from 0.25 mA to the one that fires every motor axon of the soleus."""
        scenario = self._single(measure, step_factor, seed)
        rows = self._until_all_fire(scenario, self._name(measure, f"curve-s{seed}-x{step_factor:g}"), ["SOL"],
                                    self._waves())
        return {"current": [r["value"] for r in rows], "M": [r["M"] for r in rows], "H": [_reflex(r) for r in rows]}

    @staticmethod
    def _waves() -> dict[str, str]:
        def window(ends: tuple[float, float]) -> str:
            return f"{c.PULSE_START + ends[0]:g},{c.PULSE_START + ends[1]:g}"

        return {"M": f"p2p(emg-raw-SOL,{window(c.M_WINDOW)})", "H": f"p2p(emg-raw-SOL,{window(c.H_WINDOW)})",
                "reflex": f"units(spikes-SOL,{window((DIRECT_MS, c.H_WINDOW[1]))})"}

    def _until_all_fire(self, scenario: Scenario, label: str, muscles: Sequence[str],
                        measures: dict[str, str], column: str | None = None) -> list[dict[str, float]]:
        """The currents in steps of 0.25 mA, up to the first that fires every motor axon of the muscles. ``column`` is that
        of the nerve, if it is not the tibial one."""
        window = f"{c.PULSE_START:g},{c.PULSE_START + DIRECT_MS:g}"
        asked = {**measures, **{f"direct-{x}": f"units(spikes-{x},{window})" for x in muscles}}
        total = {x: c.motor_axons(scenario, x) for x in muscles}
        rows: list[dict[str, float]] = []
        for first in range(1, round(CURRENT_LIMIT / CURRENT_STEP) + 1, CURRENT_BLOCK):
            currents = [k * CURRENT_STEP for k in range(first, first + CURRENT_BLOCK)]
            rows += self.lab.sweep(scenario, f"{label}-{first:03d}", column or CURRENT, currents, asked)
            whole = next((k for k, r in enumerate(rows) if all(r[f"direct-{x}"] >= total[x] for x in muscles)), None)
            if whole is not None:
                return rows[:whole + 1]
        raise NoValue(f"no current up to {CURRENT_LIMIT:g} mA fires every motor axon of {', '.join(muscles)}")

    def _at_threshold_and_a_half(self, step_factor: float, seed: int) -> tuple[dict[str, float], float, dict[str, Any]]:
        """Measures 7 and 9: the waves at 1.5 times the motor threshold, the largest M wave and how they were reached."""
        curve = self.curve(7, step_factor, seed)
        threshold = m.motor_threshold(curve["current"], curve["M"])
        if not math.isfinite(threshold):
            raise NoValue("no current gives an M wave of 0.2 mV")
        largest = max(curve["M"])
        current = 1.5 * threshold
        row = self.lab.sweep(self._single(7, step_factor, seed), self._name(7, f"threshold-and-a-half-s{seed}-x{step_factor:g}"),
                             CURRENT, [current], self._waves())[0]
        return row, largest, {"threshold_ma": threshold, "current_ma": current, "m_max_mv": largest}

    def _m_wave(self, step_factor: float, seed: int) -> Calculation:
        row, largest, detail = self._at_threshold_and_a_half(step_factor, seed)
        return lambda: (100.0 * row["M"] / largest, math.nan, detail)

    def _h_reflex(self, step_factor: float, seed: int) -> Calculation:
        row, largest, detail = self._at_threshold_and_a_half(step_factor, seed)
        return lambda: (100.0 * _reflex(row) / largest, math.nan, detail)

    def _twitch(self, step_factor: float, seed: int) -> Calculation:
        def ready(current: float, end: float) -> Scenario:
            scenario = c.gastrocnemii_on(c.base(self.model, 8, step_factor, seed))
            return c.pulse(scenario, current, width_ms=0.5, end_ms=end)

        rows = self._until_all_fire(ready(0.0, c.PULSE_END), self._name(8, f"plateau-s{seed}-x{step_factor:g}"),
                                    c.TRICEPS, {})
        current = 1.1 * rows[-1]["value"]
        record = self.lab.run(ready(current, c.TWITCH_END), self._name(8, f"twitch-s{seed}-x{step_factor:g}"),
                              series=["torque"])
        return lambda: (m.time_to_peak(record.series("torque"), c.PULSE_START), math.nan,
                        {"plateau_ma": rows[-1]["value"], "current_ma": current})

    def _pairs(self, step_factor: float, seed: int) -> Calculation:
        curve = self.curve(10, step_factor, seed)
        largest = max(curve["M"])
        current = m.current_of_reflex(curve["current"], curve["H"], 0.25 * largest)
        if not math.isfinite(current):
            raise NoValue("no current gives an H reflex")
        record = self.lab.run(c.pairs(c.base(self.model, 10, step_factor, seed), current),
                              self._name(10, f"pairs-s{seed}-x{step_factor:g}"), series=["emg-raw-SOL"], muscles=["SOL"])
        spikes = np.concatenate(record.units("SOL")[0])
        return lambda: (m.ratio_of_pairs(record.series("emg-raw-SOL"), spikes, c.pair_starts(), c.H_WINDOW, DIRECT_MS), math.nan,
                        {"current_ma": current, "m_max_mv": largest, "largest_h_percent": 100.0 * max(curve["H"]) / largest})

    def _latency(self, step_factor: float, seed: int) -> Calculation:
        curve = self.curve(11, step_factor, seed)
        current = m.current_of_largest(curve["current"], curve["H"])
        if not math.isfinite(current):
            raise NoValue("no current gives an H reflex")
        scenario = c.pulse(c.base(self.model, 11, step_factor, seed), current)
        record = self.lab.run(scenario, self._name(11, f"largest-reflex-s{seed}-x{step_factor:g}"), series=["emg-raw-SOL"])
        return lambda: (m.reflex_latency(record.series("emg-raw-SOL"), c.PULSE_START, c.H_WINDOW), math.nan,
                        {"current_ma": current})

    # ------------------------------------------------------------------------ the stretch reflex

    def _stretch(self, step_factor: float, seed: int) -> Calculation:
        found = self.command(12)
        contraction, scenario = self._posture(12, step_factor, seed)
        c.set_turns(c.constant(scenario, contraction.muscles, found["size"], c.STRETCH_END))
        record = self.lab.run(scenario, self._name(12, f"turns-s{seed}-x{step_factor:g}"), series=["emg-raw-SOL"])
        return lambda: (m.stretch_latency(record.series("emg-raw-SOL"), c.TURN_STARTS), math.nan,
                        {**_maximum_of(found), "command": found["size"], "level_percent": found["level_percent"]})


#: The column of a design that holds the current of the nerve.
CURRENT = f"NERVE:CD_NERVE={c.NERVE}:PEAK"


def run(lab: Lab, measures: Sequence[int] = c.MEASURES, models: Sequence[str] = c.MODELS) -> list[str]:
    """Makes the runs of the measures, at the same time, and calculates none of them. It gives the runs still missing
    when the folder is only read.

    A run that fails for a reason that is not of the model does not stop the others; its error is raised at the end."""
    return make({model: Experiment(lab, model) for model in models}, _asked(measures, models))


def make(experiments: dict[str, Experiment], every: Sequence[tuple[str, int, float, int]]) -> list[str]:
    """:func:`run`, for these models and these values: model, measure, step and seed."""
    def one(asked: tuple[str, int, float, int]) -> str | Exception | None:
        model, measure, step_factor, seed = asked
        try:
            # what it gives is let go: a run stays in the folder, and not in memory
            experiments[model].ready(measure, step_factor, seed)
        except NoValue:
            return None
        except Pending as missing:
            return str(missing)
        except Exception as error:      # kept and raised below, when the others have ended
            return error
        return None

    found = _together(one, every)
    errors = [f for f in found if isinstance(f, Exception)]
    if errors:
        raise RuntimeError(f"{len(errors)} of {len(found)} values failed; the first: {errors[0]}") from errors[0]
    return sorted({f for f in found if f is not None})


def predictions(lab: Lab, measures: Sequence[int] = c.MEASURES, models: Sequence[str] = c.MODELS) -> list[Value]:
    """Every value of the measures, one after the other, from runs that are all in the folder."""
    experiments = {model: Experiment(lab, model) for model in models}
    return [experiments[model].value(measure, f, s) for model, measure, f, s in _asked(measures, models)]


def _asked(measures: Sequence[int], models: Sequence[str]) -> list[tuple[str, int, float, int]]:
    return [(model, measure, f, s) for model in models for measure in measures for f in c.STEP_FACTORS for s in c.SEEDS]


def every_condition() -> Iterator[tuple[str, Scenario]]:
    """A scenario of each kind that the measures run, at both steps, for the runner to say whether it is valid.

    The commands and the currents are any that work, since the real ones come from the runs. Nothing is simulated."""
    for model in c.MODELS:
        for factor in c.STEP_FACTORS:
            for measure, contraction in c.CONTRACTIONS.items():
                def ready() -> Scenario:
                    return c.in_posture(c.base(model, measure, factor), contraction)

                name = f"{model}-{measure:02d}-x{factor:g}"
                yield f"{name}-map", c.constant(ready(), contraction.muscles, 100.0, MAP_END)
                if contraction.kind == "triangle":
                    scenario = ready()
                    first = 0.0 if c.triangle_from_zero(scenario) else 40.0
                    points = c.own_triangle(scenario, contraction.muscles) if contraction.muscles == c.TIBIALIS else \
                        c.triangle_of([first, 60.0, 80.0, 100.0], [0.0, 1.0, 2.0, 4.0], 3.0)
                    yield f"{name}-triangle", c.triangle(scenario, contraction.muscles, points, 1.1)
                elif contraction.kind == "hold":
                    yield f"{name}-hold", c.hold(ready(), contraction, 100.0)
                else:
                    yield f"{name}-background", c.constant(ready(), contraction.muscles, 100.0, contraction.end_ms)
                    yield f"{name}-turns", c.set_turns(c.constant(ready(), contraction.muscles, 100.0, c.STRETCH_END))
            for measure in (7, 11):
                yield f"{model}-{measure:02d}-x{factor:g}-pulse", c.pulse(c.base(model, measure, factor), 10.0)
            yield f"{model}-08-x{factor:g}-twitch", c.pulse(c.gastrocnemii_on(c.base(model, 8, factor)), 30.0, width_ms=0.5,
                                                           end_ms=c.TWITCH_END)
            yield f"{model}-10-x{factor:g}-pulse", c.equal_pulses(c.pulse(c.base(model, 10, factor), 10.0))
            yield f"{model}-10-x{factor:g}-pairs", c.pairs(c.base(model, 10, factor), 10.0)


# ---------------------------------------------------------------------------- helpers


def _shared(measure: int) -> int:
    """The measure whose runs this one reads: 5 reads those of 4, and 9 and 11 the curve of 7. In the second gate 14 reads
    those of 13, and 16 those of 15."""
    return {5: 4, 9: 7, 11: 7, 14: 13, 16: 15}.get(measure, measure)


def _reflex(row: dict[str, float]) -> float:
    """The size of the H reflex: zero when no motoneuron fires after the pulse, where the window has only the end of the
    M wave."""
    return row["H"] if row["reflex"] else 0.0


def _mean(record: Record, from_ms: float, to_ms: float) -> float:
    times, torque = record.series("torque")
    return float(torque[(times >= from_ms) & (times < to_ms)].mean())


def _maximum_of(command: dict[str, Any]) -> dict[str, Any]:
    """What a value says of the maximal contraction behind it."""
    return {k: command[k] for k in ("maximum", "maximum_at_hz", "whole_pool")}


def _reached(record: Record, contraction: c.Contraction) -> tuple[float, float]:
    """The torque of a contraction, with its sign (N·m), and when: the mean of its window, or the largest mean over
    500 ms of a triangle."""
    if contraction.kind != "triangle":
        return _mean(record, *contraction.window), float(np.mean(contraction.window))
    times, torque = record.series("torque")
    width = round(c.PEAK_WINDOW_MS / float(times[1] - times[0]))
    total = np.concatenate([[0.0], np.cumsum(torque)])
    means = (total[width:] - total[:-width]) / width
    k = int(np.argmax(np.abs(means)))
    return float(means[k]), float(times[k] + c.PEAK_WINDOW_MS / 2)


def _search(level: Callable[[float], float], goal: float, tolerance: float, start: float,
            limit: int = 12, unit: str = "N·m") -> tuple[float, list[list[float]]]:
    """The size of a command whose torque is ``goal``: false position once the goal is between two of them, and
    limited steps before that. The torque grows with the size. It gives the size and what was tried."""
    tried: list[list[float]] = []
    x = start
    for _ in range(limit):
        x = round(x, 4)
        tried.append([x, level(x)])
        if abs(tried[-1][1] - goal) <= tolerance:
            return x, tried
        below = max((p for p in tried if p[1] < goal), key=lambda p: p[0], default=None)
        above = min((p for p in tried if p[1] >= goal), key=lambda p: p[0], default=None)
        if below and above:
            low, high = sorted((below[0], above[0]))
            x = below[0] + (goal - below[1]) * (above[0] - below[0]) / (above[1] - below[1])
            x = min(max(x, low + 0.1 * (high - low)), high - 0.1 * (high - low))
        else:
            size, reached = above or below
            x = size * (min(max(goal / reached, 0.6), 1.6) if reached > 0 else 1.6)
    raise NoValue(f"no command holds {goal:.4g} {unit} to {tolerance:.2g} {unit} in {limit} trials: {tried}")


def _together(function: Callable[[Any], Any], values: Sequence[Any]) -> list[Any]:
    """The function on every value at the same time. The lab says how many simulations run at once."""
    with ThreadPoolExecutor(max_workers=max(1, len(values))) as pool:
        return list(pool.map(function, values))


def _finite(value: float) -> float | None:
    return float(value) if math.isfinite(value) else None
