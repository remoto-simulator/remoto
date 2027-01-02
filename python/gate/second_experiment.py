"""The twelve measures of the second gate (13 to 24) on one model: from the runs of a lab to one value per seed and step.

The order is that of the first gate (``experiment.py``), and so are the maximal contraction, the search of a command by the
torque alone and the curve of currents. What is new is in section 42.6 of ``docs/model-notes/calibration-and-person.md``: the
units with the largest potentials on the skin, the calculations of the sources, and the background of a stretch by its EMG.
"""

from __future__ import annotations

import math
from collections import Counter
from functools import partial
from typing import Any, Callable, Iterator, Sequence

import numpy as np

import conditions as c
import measures as m
import second_conditions as s
import second_measures as sm
from experiment import (CURRENT_BLOCK, DIRECT_MS, MAP_END, MAP_STEP_HZ, MAP_WINDOW, Calculation, Experiment, Value, _maximum_of,
                        _mean, _reached, _reflex, _search, _shared, _together, make)
from lab import Lab, NoValue, Record, record_of
from pyremoto import Scenario

#: The units of each muscle that count, in the measures of the pool: the mean number that the study has for a person.
UNITS = {13: {"SOL": 12, "MG": 22, "LG": 10}, 14: {"SOL": 12, "MG": 22, "LG": 10}, 15: {"SOL": 5}, 16: {"SOL": 5}, 17: {"TA": 15}}
#: The start of the name of an output that :class:`GridLab` makes: the units that the decomposition finds in a window.
DECOMPOSED = "decomposed:"
#: Above the current that fires every axon, in the measures that only need the largest response.
ABOVE = 1.1
#: Why a calculation ends with no number, in the measures that can.
NO_NUMBER = {13: "no unit of the soleus has the threshold of a unit in each of the other two muscles",
             14: "in one of the muscles no unit has the threshold of a unit in each of the other two",
             15: "no unit of the soleus fires in the contraction",
             16: "no unit has a brace height above the cut",
             17: "no unit of the tibialis anterior fires in the contraction",
             19: "the EMG has no M wave, or the torque no twitch",
             20: "the torque does not come back to half of the twitch before the run ends",
             21: "a pulse gives no M wave", 22: "the curve has no M wave", 23: "the curve has no M wave"}


class GridLab(Lab):
    """A lab that also keeps the potential of each unit on the skin, and the units that the decomposition finds."""

    def _record(self, run, series: Sequence[str], muscles: Sequence[str]) -> Record:
        found = record_of(run, [x for x in series if not x.startswith(DECOMPOSED)], muscles)
        # a muscle in which no motoneuron fires has no output of spikes, and so no EMG of the grid
        silent = {muscle for muscle in muscles if not found.arrays[f"counts:{muscle}"].any()}
        for muscle in muscles:
            numbers = found.arrays[f"number:{muscle}"]
            size = dict.fromkeys(numbers.tolist(), math.nan) if muscle in silent else sm.potentials(run, muscle, run.seed)
            found.arrays[f"potential:{muscle}"] = np.array([size[int(n)] for n in numbers])
        for name in series:
            if name.startswith(DECOMPOSED):
                _, muscle, from_ms, to_ms = name.split(":")
                units = [] if muscle in silent else sm.decomposed(run, muscle, run.seed, float(from_ms), float(to_ms))
                found.arrays[name] = np.array(units, dtype=int)
        return found


class SecondExperiment(Experiment):
    """One model, ``calibrated``, ``comparator`` or ``fibres-on``, in one folder of runs."""

    no_number = NO_NUMBER
    tried_in = ("first_seed", "every_seed")

    def __init__(self, lab: Lab, model: str):
        super().__init__(lab, model)
        self.later = s.later_ms(model)
        self.map_window = (MAP_WINDOW[0] + self.later, MAP_WINDOW[1] + self.later)
        self.map_end = MAP_END + self.later
        self._of = {13: self._same_threshold, 14: self._same_threshold, 15: self._triangle, 16: self._triangle,
                    17: self._recruitment, 18: self._steadiness, 19: self._dorsiflexion, 20: self._relaxation,
                    21: self._v_wave, 22: self._active_curve, 23: self._rest_curve, 24: self._stretch_size}
        self._of = {k: partial(of, k) for k, of in self._of.items()}

    @property
    def seeds(self) -> Sequence[int]:
        return s.SEEDS

    def _condition(self, measure: int) -> c.Contraction:
        return s.of(self.model, measure)

    def _base(self, measure: int, step_factor: float, seed: int) -> Scenario:
        return s.base(self.model, measure, step_factor, seed)

    # ------------------------------------------------------------------------ the motor pool

    def _outputs(self, measure: int) -> tuple[list[str], list[str]]:
        """What a contraction leaves. The search of its command has the same outputs, so that its last runs are those measured."""
        muscles = list(UNITS.get(measure, {}))
        if measure != 17:
            return ["torque"], muscles
        return ["torque", "{}TA:{:g}:{:g}".format(DECOMPOSED, *self._condition(17).window)], muscles

    def _contraction(self, measure: int, points: Any, size: float, step_factor: float, seed: int) -> Record:
        contraction, scenario = self._posture(measure, step_factor, seed)
        s.write_command(scenario, self.model, measure, points, size)
        series, muscles = self._outputs(measure)
        return self.lab.run(scenario, self._name(measure, f"{contraction.kind}-s{seed}-x{step_factor:g}"), series=series,
                            muscles=muscles)

    def _reached(self, record: Record, measure: int) -> tuple[float, float]:
        """As in the first gate. With the sensory fibres on, what comes before the contraction does not count as its peak."""
        contraction = self._condition(measure)
        if contraction.kind != "triangle" or not self.later:
            return _reached(record, contraction)
        times, torque = record.series("torque")
        found, at = _reached(Record(record.meta, {"series:torque": torque[times >= self.later]}), contraction)
        return found, at + float(times[times >= self.later][0])

    def _fire(self, record: Record, muscle: str, spikes: int, count: int | None, *window: float) -> list[np.ndarray]:
        """The trains of the units of a muscle that fire, those with the largest potentials, or all of them with no ``count``.
        With the sensory fibres on, the spikes of the discharge with which the run starts are left out."""
        trains = [t[t >= self.later] for t in record.units(muscle)[0]]
        found = sm.that_fire(trains, spikes, *window)
        if count is not None:
            found = sm.largest(found, record.arrays[f"potential:{muscle}"], count)
        return [trains[k] for k in found]

    def _over(self, measure: int, step_factor: float, seed: int,
              of: Callable[[Record, dict[str, Any], dict[str, int | None]], tuple[float, dict[str, Any]]]) -> Calculation:
        """The value over the units that count, and that over every unit that fires. ``of`` gives each, and how many units it has."""
        record, detail = self._measured(measure, step_factor, seed)

        def calculate() -> tuple[float, float, dict[str, Any]]:
            counts = UNITS[measure]
            value, units = of(record, detail, counts)
            everyone, all_units = of(record, detail, dict.fromkeys(counts))
            return value, everyone, {**detail, **units, **{f"all_{k}": v for k, v in all_units.items()}}

        return calculate

    @staticmethod
    def _percent(record: Record, detail: dict[str, Any]) -> tuple[np.ndarray, np.ndarray]:
        times, torque = record.series("torque")
        return times, 100.0 * torque / detail["maximum"]

    def _same_threshold(self, measure: int, step_factor: float, seed: int) -> Calculation:
        window = self._condition(measure).window

        def of(record: Record, detail: dict[str, Any], counts: dict[str, int | None]) -> tuple[float, dict[str, Any]]:
            times, percent = self._percent(record, detail)
            fire = {x: self._fire(record, x, m.MIN_INTERVALS + 1, count, *window) for x, count in counts.items()}
            kept = sm.same_threshold([[sm.threshold(t, times, percent) for t in trains] for trains in fire.values()])
            same = {x: [t for t, stays in zip(trains, mark) if stays] for (x, trains), mark in zip(fire.items(), kept)}
            units = {"units": {x: len(t) for x, t in fire.items()}, "units_with_value": {x: len(t) for x, t in same.items()}}
            if measure == 13:
                return sm.mean([sm.interval_variation(t, *window) for t in same["SOL"]])[0], units
            return float(np.mean([sm.mean([sm.mean_rate(t, *window) for t in trains])[0] for trains in same.values()])), units

        return self._over(measure, step_factor, seed, of)

    def _triangle(self, measure: int, step_factor: float, seed: int) -> Calculation:
        def of(record: Record, detail: dict[str, Any], counts: dict[str, int | None]) -> tuple[float, dict[str, Any]]:
            trains = self._fire(record, "SOL", m.MIN_SPIKES, counts["SOL"])
            if measure == 15:
                value, count = sm.mean(m.peak_rate_of_units(trains) if trains else [])
                return value, {"units": len(trains), "units_with_value": count}
            each = [sm.brace_height(t, *self._percent(record, detail), detail["at_ms"]) for t in trains]
            why = Counter(x for _, x in each if x is not None)
            if counts["SOL"] is None:
                # the units with fewer spikes are never among those that count
                why[sm.FEW] += len(self._fire(record, "SOL", 1, None)) - len(trains)
            value, count = sm.mean([x for x, _ in each])
            return value, {"units": len(trains), "units_with_value": count, "no_value": dict(why)}

        return self._over(measure, step_factor, seed, of)

    def _recruitment(self, measure: int, step_factor: float, seed: int) -> Calculation:
        name = self._outputs(measure)[0][1]

        def of(record: Record, detail: dict[str, Any], counts: dict[str, int | None]) -> tuple[float, dict[str, Any]]:
            trains = self._fire(record, "TA", m.MIN_SPIKES, counts["TA"])
            value, count = sm.mean([sm.threshold(t, *self._percent(record, detail)) for t in trains])
            return value, {"units": len(trains), "units_with_value": count}

        calculate = self._over(measure, step_factor, seed, of)
        record, detail = self._measured(measure, step_factor, seed)

        def with_the_decomposed() -> tuple[float, float, dict[str, Any]]:
            value, everyone, found = calculate()
            kept = np.isin(record.arrays["number:TA"], record.arrays[name])
            trains = [t[t >= self.later] for t, one in zip(record.units("TA")[0], kept) if one]
            other, count = sm.mean([sm.threshold(t, *self._percent(record, detail)) for t in trains])
            return value, everyone, {**found, "decomposed": other if count else None, "decomposed_units": count}

        return with_the_decomposed

    def _steadiness(self, measure: int, step_factor: float, seed: int) -> Calculation:
        record, detail = self._measured(measure, step_factor, seed)
        window = self._condition(measure).window
        return lambda: (sm.variation(record.series("torque"), *window), math.nan, detail)

    # ------------------------------------------------------------------------ the nerve

    def _still(self, measure: int, step_factor: float, seed: int) -> Scenario:
        """The scenario of a measure at rest, at its angle."""
        scenario = s.at_angle(self._base(measure, step_factor, seed), measure)
        muscles = s.RESTS.get(measure)
        return s.at_rest(scenario, muscles) if muscles else scenario

    def _plateau(self, measure: int, step_factor: float, seed: int, nerve: str, muscles: Sequence[str],
                 measures: dict[str, str] | None = None, width_ms: float = 1.0) -> list[dict[str, float]]:
        """The curve at rest, one pulse in each run, up to the current that fires every motor axon of the muscles."""
        scenario = s.pulses(self._still(measure, step_factor, seed), nerve, 0.0, width_ms=width_ms, end_ms=c.PULSE_END)
        return self._until_all_fire(scenario, self._name(measure, f"curve-s{seed}-x{step_factor:g}"), muscles, measures or {},
                                    s.current_of(nerve))

    def _twitch_at(self, measure: int, step_factor: float, seed: int, nerve: str, muscles: Sequence[str], series: Sequence[str],
                   width_ms: float = 1.0) -> tuple[Record, dict[str, Any]]:
        """The response to one pulse above every threshold."""
        last = self._plateau(measure, step_factor, seed, nerve, muscles, width_ms=width_ms)[-1]["value"]
        scenario = s.pulses(self._still(measure, step_factor, seed), nerve, ABOVE * last, width_ms=width_ms, end_ms=c.TWITCH_END)
        record = self.lab.run(scenario, self._name(measure, f"twitch-s{seed}-x{step_factor:g}"), series=series)
        return record, {"plateau_ma": last, "current_ma": ABOVE * last}

    def _dorsiflexion(self, measure: int, step_factor: float, seed: int) -> Calculation:
        record, detail = self._twitch_at(measure, step_factor, seed, s.FIBULAR, s.TIBIALIS, ["torque", "emg-raw-TA"])
        return lambda: (sm.time_from_the_m_wave(record.series("torque"), record.series("emg-raw-TA"), c.PULSE_START, c.M_WINDOW),
                        math.nan, detail)

    def _relaxation(self, measure: int, step_factor: float, seed: int) -> Calculation:
        record, detail = self._twitch_at(measure, step_factor, seed, s.TIBIAL, s.TRICEPS, ["torque"], width_ms=0.2)
        return lambda: (sm.half_relaxation(record.series("torque"), c.PULSE_START), math.nan, detail)

    # ------------------------------------------------------------------------ the H reflex

    def _v_wave(self, measure: int, step_factor: float, seed: int) -> Calculation:
        found = self.maximal(measure)
        last = self._plateau(measure, step_factor, seed, s.TIBIAL, ["SOL"])[-1]["value"]
        contraction, scenario = self._posture(measure, step_factor, seed)
        c.constant(scenario, contraction.muscles, found["command_hz"], s.V_END)
        s.pulses(scenario, s.TIBIAL, 1.5 * last, s.V_PULSES)
        record = self.lab.run(scenario, self._name(measure, f"pulses-s{seed}-x{step_factor:g}"), series=["emg-raw-SOL", "torque"])

        def calculate() -> tuple[float, float, dict[str, Any]]:
            before = [_mean(record, pulse - 500.0, pulse) for pulse in s.V_PULSES]
            return sm.v_wave(record.series("emg-raw-SOL"), s.V_PULSES, c.M_WINDOW, s.V_WINDOW), math.nan, {
                "maximum": found["torque"], "maximum_at_hz": found["command_hz"], "whole_pool": found["whole_pool"],
                "plateau_ma": last, "current_ma": 1.5 * last, "level_percent": 100.0 * float(np.mean(before)) / found["torque"]}

        return calculate

    @staticmethod
    def _windows(muscle: str, pulse: float) -> dict[str, str]:
        return {name: f"p2p(emg-raw-{muscle},{pulse + a:g},{pulse + b:g})" for name, (a, b) in (("M", c.M_WINDOW), ("H", c.H_WINDOW))}

    def _active_curve(self, measure: int, step_factor: float, seed: int) -> Calculation:
        """The currents are those of the curve at rest, and each one has a run of the contraction to itself."""
        found = self.command(measure)
        currents = [r["value"] for r in self._plateau(measure, step_factor, seed, s.FIBULAR, s.TIBIALIS)]
        contraction, scenario = self._posture(measure, step_factor, seed)
        pulse = s.CONTRACTION_PULSE
        c.constant(scenario, contraction.muscles, found["size"], pulse + c.PULSE_END - c.PULSE_START)
        s.pulses(scenario, s.FIBULAR, 0.0, (pulse,))
        # what the EMG of the contraction alone has in a window as long as that of the reflex
        asked = {**self._windows("TA", pulse), "before": f"p2p(emg-raw-TA,{pulse - 30.0:g},{pulse:g})"}
        rows: list[dict[str, float]] = []
        for first in range(0, len(currents), CURRENT_BLOCK):
            rows += self.lab.sweep(scenario, self._name(measure, f"active-s{seed}-x{step_factor:g}-{first + 1:03d}"),
                                   s.current_of(s.FIBULAR), currents[first:first + CURRENT_BLOCK], asked)
        reflex, direct = [r["H"] for r in rows], [r["M"] for r in rows]
        return lambda: (sm.largest_reflex(reflex, direct, 3), math.nan,
                        {**_maximum_of(found), "command": found["size"], "level_percent": found["level_percent"],
                         "m_max_mv": max(direct), "before_percent": 100.0 * rows[0]["before"] / max(direct),
                         "current_ma": rows[int(np.argmax(reflex))]["value"]})

    def _rest_curve(self, measure: int, step_factor: float, seed: int) -> Calculation:
        window = f"{c.PULSE_START + DIRECT_MS:g},{c.PULSE_START + c.H_WINDOW[1]:g}"
        rows = self._plateau(measure, step_factor, seed, s.TIBIAL, ["MG"],
                             {**self._windows("MG", c.PULSE_START), "reflex": f"units(spikes-MG,{window})"})
        reflex, direct = [_reflex(r) for r in rows], [r["M"] for r in rows]
        return lambda: (sm.largest_reflex(reflex, direct), math.nan,
                        {"m_max_mv": max(direct), "current_ma": rows[int(np.argmax(reflex))]["value"]})

    # ------------------------------------------------------------------------ the stretch reflex

    def _background(self, size: float, step_factor: float, seed: int) -> dict[str, float]:
        """The EMG that a constant command holds, in % of that of the largest M wave, which comes at the end of the same run."""
        last = self._plateau(24, step_factor, seed, s.TIBIAL, ["SOL"])[-1]["value"]
        scenario = s.at_angle(self._base(24, step_factor, seed), 24)
        c.constant(scenario, s.TRICEPS, size, s.BACKGROUND_END)
        s.pulses(scenario, s.TIBIAL, ABOVE * last, (s.BACKGROUND_PULSE,))
        record = self.lab.run(scenario, self._name(24, f"background-s{seed}-x{step_factor:g}"), series=["emg-raw-SOL"])
        emg = record.series("emg-raw-SOL")
        inside = (emg[0] >= s.BACKGROUND_WINDOW[0]) & (emg[0] < s.BACKGROUND_WINDOW[1])
        rectified = sm.size_of_the_m_wave(emg, s.BACKGROUND_PULSE, c.M_WINDOW)
        if not rectified > 0:
            raise NoValue("the pulse above every threshold gives no M wave")
        return {"percent": 100.0 * float(np.abs(emg[1][inside]).mean()) / rectified, "m_rectified_mv": rectified,
                "m_max_mv": m.peak_to_peak(emg, *(s.BACKGROUND_PULSE + t for t in c.M_WINDOW)), "plateau_ma": last}

    def _found_command(self, measure: int) -> dict[str, Any]:
        """That of the first gate, by the torque, but for the background of the stretch, which is found by the EMG."""
        if measure != 24:
            return super()._found_command(measure)
        goal, tolerance = s.BACKGROUND_PERCENT, s.BACKGROUND_TOLERANCE

        def level(size: float, seeds: Sequence[int]) -> float:
            return float(np.mean(_together(lambda seed: self._background(size, 1.0, seed)["percent"], seeds)))

        def found() -> dict[str, Any]:
            step = MAP_STEP_HZ / c.times_the_axons(scenario, s.TRICEPS)
            rates, levels = [0.0], [0.0]
            while levels[-1] < 1.25 * goal:
                rate = step * len(rates)
                if rate > 1000.0:
                    raise NoValue(f"no constant command up to 1000 spikes/s has an EMG of {goal:g}% of that of the M wave")
                rates.append(rate)
                levels.append(level(rate, self.seeds[:1]))
            start = float(np.interp(goal, np.maximum.accumulate(levels), rates))
            size, tried = _search(lambda x: level(x, self.seeds[:1]), goal, tolerance, start, unit="% of the M wave")
            size, more = _search(lambda x: level(x, self.seeds), goal, tolerance, size, unit="% of the M wave")
            return {"size": size, "level_percent": more[-1][1], "first_seed": tried, "every_seed": more}

        scenario = s.at_angle(self._base(24, 1.0, self.seeds[0]), 24)
        return self.lab.kept("commands", self._name(24, "command"), [scenario.data, list(self.seeds), goal, tolerance], found, slot=False)

    def _stretch_size(self, measure: int, step_factor: float, seed: int) -> Calculation:
        found = self.command(measure)
        largest = self._background(found["size"], step_factor, seed)
        scenario = s.at_angle(self._base(measure, step_factor, seed), measure)
        s.set_turns(c.constant(scenario, s.TRICEPS, found["size"], s.TURNS_END))
        record = self.lab.run(scenario, self._name(measure, f"turns-s{seed}-x{step_factor:g}"), series=["emg-raw-SOL"])

        def calculate() -> tuple[float, float, dict[str, Any]]:
            emg = record.series("emg-raw-SOL")
            latency = m.stretch_latency(emg, s.TURN_STARTS)
            return sm.stretch_size(emg, s.TURN_STARTS, largest["m_max_mv"]), math.nan, {
                "command": found["size"], "m_max_mv": largest["m_max_mv"], "plateau_ma": largest["plateau_ma"],
                "background_percent": 100.0 * sm.background(emg, s.TURN_STARTS) / largest["m_rectified_mv"],
                # the other half of the verdict of this group, by the calculation of measure 12
                "latency_ms": latency if math.isfinite(latency) else None}

        return calculate


# ---------------------------------------------------------------------------- every measure


def asked(measures: Sequence[int] = s.MEASURES, models: Sequence[str] = tuple(s.ASKED)) -> list[tuple[str, int, float, int]]:
    return [(model, k, f, seed) for model in models for k in measures if k in s.ASKED[model]
            for f in c.STEP_FACTORS for seed in s.SEEDS]


def run(lab: Lab, measures: Sequence[int] = s.MEASURES, models: Sequence[str] = tuple(s.ASKED)) -> list[str]:
    """Makes the runs of the measures and calculates none of them, as in the first gate. It gives the runs still missing when
    the folder is only read."""
    return make({model: SecondExperiment(lab, model) for model in models}, asked(measures, models))


def predictions(lab: Lab, measures: Sequence[int] = s.MEASURES, models: Sequence[str] = tuple(s.ASKED)) -> list[Value]:
    """Every value of the measures, one after the other, from runs that are all in the folder."""
    experiments = {model: SecondExperiment(lab, model) for model in models}
    return [experiments[model].value(measure, f, seed) for model, measure, f, seed in asked(measures, models)]


def every_condition() -> Iterator[tuple[str, Scenario]]:
    """A scenario of each kind that the measures run, at both steps, for the runner to say whether it is valid.

    The commands and the currents are any that work, since the real ones come from the runs. Nothing is simulated."""
    points = c.triangle_of([0.0, 60.0, 80.0, 100.0], [0.0, 1.0, 2.0, 4.0], 3.0)
    for model, measures in s.ASKED.items():
        for factor in c.STEP_FACTORS:
            for measure in measures:
                name, scenario = f"{model}-{measure:02d}-x{factor:g}", partial(s.base, model, measure, factor)
                if measure in s.CONTRACTIONS:
                    if _shared(measure) != measure:
                        continue
                    contraction = s.of(model, measure)
                    ready = lambda: c.in_posture(scenario(), contraction)
                    end = MAP_END + s.later_ms(model)
                    yield f"{name}-map", c.constant(ready(), contraction.muscles, 100.0, end)
                    if contraction.kind != "maximal":
                        yield f"{name}-{contraction.kind}", s.write_command(ready(), model, measure, points, 1.1 if contraction.kind == "triangle" else 100.0)
                if measure in s.NERVES:
                    nerve, width = s.NERVES[measure]
                    still = lambda: s.at_rest(s.at_angle(scenario(), measure), s.RESTS[measure]) if measure in s.RESTS else \
                        s.at_angle(scenario(), measure)
                    yield f"{name}-pulse", s.pulses(still(), nerve, 10.0, width_ms=width, end_ms=c.PULSE_END)
                    if measure in (19, 20):
                        yield f"{name}-twitch", s.pulses(still(), nerve, 30.0, width_ms=width, end_ms=c.TWITCH_END)
                if measure == 21:
                    yield f"{name}-pulses", s.pulses(c.constant(ready(), s.TRICEPS, 100.0, s.V_END), s.TIBIAL, 30.0, s.V_PULSES)
                if measure == 22:
                    yield f"{name}-active", s.pulses(c.constant(ready(), s.TIBIALIS, 100.0, s.CONTRACTION_PULSE + 55.0), s.FIBULAR, 10.0,
                                                     (s.CONTRACTION_PULSE,))
                if measure == 24:
                    still = lambda: s.at_angle(scenario(), 24)
                    yield f"{name}-background", s.pulses(c.constant(still(), s.TRICEPS, 100.0, s.BACKGROUND_END), s.TIBIAL, 30.0,
                                                         (s.BACKGROUND_PULSE,))
                    yield f"{name}-turns", s.set_turns(c.constant(still(), s.TRICEPS, 100.0, s.TURNS_END))
