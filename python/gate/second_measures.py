"""The calculation of each measure of the second gate (13 to 24), on one run or one person of the model.

As in ``measures.py``, every function takes arrays and gives one number, so that it can be tested on made-up data whose
answer is known, and what cannot be calculated is ``nan``. The calculations are those of the sources, as section 42.6 of
``docs/model-notes/calibration-and-person.md`` gives them. Nothing here has a value of people.
"""

from __future__ import annotations

import math
from dataclasses import replace
from typing import TYPE_CHECKING, Sequence

import numpy as np

from measures import MIN_INTERVALS, MIN_SPIKES, peak_to_peak
from pyremoto import evoked_response
from pyremoto.decomposition import agreement, decompose
from pyremoto.analysis import _smoothed_rate
from pyremoto.hdemg import Conductor, Fibres, Grid, GridEMG, grid_emg

if TYPE_CHECKING:  # pragma: no cover
    from pyremoto.run import Run

Series = tuple[np.ndarray, np.ndarray]
Trains = Sequence[np.ndarray]

# ---------------------------------------------------------------------------- the units that a recording finds

#: The grid of the studies of measures 13 to 17: 13 rows by 5 columns, 8 mm apart, electrodes of 1 mm, and none in one corner.
#: Its centre is where ``grid_emg`` puts it.
GRID = Grid(spacing_mm=8.0)
#: The length of the fibres of each muscle, in mm: Arnold et al. (2010), Table 1. That of the tibialis anterior is the one
#: that ``grid_emg`` has, of the same cadavers.
FIBRES_MM = {"SOL": 44.0, "MG": 51.0, "LG": 59.0, "TA": Fibres.length_mm}
#: The tissue between the skin and the muscle, in mm: Muckelt et al. (2022) over the soleus, less the skin of the conductor,
#: and Sung et al. (2013) over the medial gastrocnemius, which the lateral one takes too. None: that of the scenario.
FAT_MM = {"SOL": 10.3, "MG": 6.3, "LG": 6.3, "TA": None}


def _on_the_skin(run: "Run", muscle: str, seed: int, **more) -> GridEMG:
    return grid_emg(run, muscle, grid=GRID, conductor=replace(Conductor(), fat_mm=FAT_MM[muscle]),
                    fibres=replace(Fibres(), length_mm=FIBRES_MM[muscle]), seed=seed, **more)


def potentials(run: "Run", muscle: str, seed: int) -> dict[int, float]:
    """The size of the action potential of each motor unit on the skin (mV), by its number in the run: the largest from peak
    to peak over the electrodes of the grid, with no noise."""
    # the potentials are those of the units, and not of the discharges: a short piece of the run is enough
    found = _on_the_skin(run, muscle, seed, to_ms=min(100.0, run.duration_ms), snr_db=None)
    return dict(zip(found.units, np.ptp(found.muaps, axis=2).max(axis=1).tolist()))


def decomposed(run: "Run", muscle: str, seed: int, from_ms: float, to_ms: float, *, noise_db: float = 30.0,
               agreed: float = 0.3, **settings) -> list[int]:
    """The units, by their number in the run, that the decomposition of the EMG of the grid finds, with the noise and the
    agreement of section 36. It is published beside measure 17, and does not count."""
    skin = _on_the_skin(run, muscle, seed, from_ms=from_ms, to_ms=to_ms, snr_db=noise_db)
    fire = skin.active(minimum=2)
    if not fire:
        return []
    found = agreement(decompose(skin.emg, skin.rate_hz, **settings).discharges, [skin.discharges[i] for i in fire])
    return sorted(int(skin.units[fire[j]]) for _, j, rate, _ in found.pairs if rate >= agreed)


def that_fire(trains: Trains, spikes: int, from_ms: float = -math.inf, to_ms: float = math.inf) -> list[int]:
    """The units, by their place, with ``spikes`` spikes or more in the window."""
    return [k for k, t in enumerate(trains) if np.count_nonzero((t >= from_ms) & (t < to_ms)) >= spikes]


def largest(units: Sequence[int], potential: Sequence[float], count: int) -> list[int]:
    """The ``count`` of these units with the largest potential on the skin, the largest first; all of them if they are fewer."""
    return sorted(units, key=lambda k: (-float(potential[k]), k))[:count]


def mean(values: Sequence[float]) -> tuple[float, int]:
    """The mean over the units that have a value, and how many they are."""
    kept = np.asarray(values, dtype=float)
    kept = kept[np.isfinite(kept)]
    return (float(kept.mean()) if kept.size else math.nan), int(kept.size)


# ---------------------------------------------------------------------------- the motor pool


def intervals_in(train: np.ndarray, from_ms: float, to_ms: float, longest_ms: float = 250.0) -> np.ndarray:
    """The intervals between two spikes of a unit inside a window (ms), without those above ``longest_ms``."""
    found = np.diff(np.unique(train[(train >= from_ms) & (train < to_ms)]))
    return found[found <= longest_ms]


def interval_variation(train: np.ndarray, from_ms: float, to_ms: float) -> float:
    """13: the SD over the mean of the intervals of a unit (%)."""
    found = intervals_in(train, from_ms, to_ms)
    return 100.0 * float(found.std(ddof=1) / found.mean()) if found.size >= MIN_INTERVALS else math.nan


def mean_rate(train: np.ndarray, from_ms: float, to_ms: float) -> float:
    """14: the mean of the instantaneous rate of a unit (spikes/s), 1 over each interval, as in measure 5."""
    found = intervals_in(train, from_ms, to_ms)
    return float((1000.0 / found).mean()) if found.size >= MIN_INTERVALS else math.nan


def threshold(train: np.ndarray, times_ms: np.ndarray, percent: np.ndarray) -> float:
    """13, 14 and 17: the torque at the first spike of a unit, in % of the maximum."""
    return float(np.interp(train.min(), times_ms, percent)) if train.size else math.nan


def same_threshold(thresholds: Sequence[Sequence[float]], within: float = 1.0, above: float = 10.0) -> list[np.ndarray]:
    """13 and 14: which units of each muscle have the threshold of a unit in every other muscle, to ``within`` % of the
    maximum, and one above ``above`` %.

    The study pairs its units first and parts them by their threshold afterwards, so the unit of the other muscle may be at
    ``above`` or below it. One unit can serve more than one."""
    each = [np.asarray(t, dtype=float) for t in thresholds]

    def near(own: np.ndarray, other: np.ndarray) -> np.ndarray:
        # the thresholds carry the rounding of an interpolation: 1e-9 of the maximum keeps a pair at the very limit
        apart = np.abs(own[:, None] - other[None, :])
        return np.any(np.where(np.isfinite(apart), apart, math.inf) <= within + 1e-9, axis=1)

    return [(own > above) & np.all([near(own, other) for j, other in enumerate(each) if j != i], axis=0)
            for i, own in enumerate(each)]


def bend(x: np.ndarray, y: np.ndarray) -> tuple[float, float]:
    """16: the largest distance, at a right angle, from the straight line between the two ends of a curve to the curve, and
    that distance over the height of the right triangle that has the line as its longest side (%). The distance is negative
    where the curve is below the line, and both are ``nan`` when the line does not rise, which makes no triangle."""
    across, up = float(x[-1] - x[0]), float(y[-1] - y[0])
    if not (across > 0 and up > 0):
        return math.nan, math.nan
    line = math.hypot(across, up)
    above = (across * (y - y[0]) - up * (x - x[0])) / line
    distance = float(above[np.argmax(np.abs(above))])
    return distance, 100.0 * distance * line / (across * up)


#: Why a unit has no brace height.
FEW, LATE, NO_RISE = "fewer than ten spikes", "the peak of its rate comes after that of the torque", "its rate does not rise with the torque"
BELOW, SMALL, LARGE = "its curve is below the line", "its curve is less than 1 from the line", "above 200%"


def brace_height(train: np.ndarray, times_ms: np.ndarray, percent: np.ndarray, peak_ms: float, *, smallest: float = 1.0,
                 largest_percent: float = 200.0, step_ms: float = 1.0) -> tuple[float, str | None]:
    """16: how far the smoothed rate of a unit bends away from a straight line on the way up of a triangle of torque (%),
    and why there is no value (None with one).

    The curve is the smoothed rate (spikes/s) against the torque (% of the maximum), from the recruitment of the unit to the
    peak of its rate, and the value is that of :func:`bend`. ``peak_ms`` is the time of the peak of the torque.

    There is no value with fewer than ten spikes, if the peak of the rate comes after that of the torque, if the curve is
    below the line where it is farthest from it, if the distance, in the units of the two axes, is below ``smallest``, and
    if the value is above ``largest_percent``."""
    spikes = np.unique(train)
    if spikes.size < MIN_SPIKES:
        return math.nan, FEW
    when = np.append(np.arange(spikes[0], spikes[-1], step_ms), spikes[-1])
    rate = np.asarray(_smoothed_rate(spikes, "svr", 0, 0.0)(when), dtype=float)
    top = int(np.argmax(rate))
    if when[top] > peak_ms:
        return math.nan, LATE
    distance, value = bend(np.interp(when[:top + 1], times_ms, percent), rate[:top + 1])
    why = NO_RISE if math.isnan(distance) else BELOW if distance < 0 else SMALL if distance < smallest else \
        LARGE if value > largest_percent else None
    return (value, None) if why is None else (math.nan, why)


def variation(series: Series, from_ms: float, to_ms: float) -> float:
    """18: the SD over the mean of the torque in a window (%), with no filter."""
    times, values = series
    inside = values[(times >= from_ms) & (times < to_ms)]
    middle = abs(float(inside.mean()))
    return 100.0 * float(inside.std(ddof=1)) / middle if middle > 0 else math.nan


# ---------------------------------------------------------------------------- the nerve


def _twitch(series: Series, pulse_ms: float, mean_ms: float = 0.0) -> Series:
    """The size of the torque from that at the pulse on, in the two directions, after a moving mean of ``mean_ms``."""
    times, torque = series
    after = times >= pulse_ms - 1e-6
    # from the torque itself at the pulse: the moving mean there already has some of the twitch
    rest = torque[after][0]
    if mean_ms > 0:
        # an odd number of samples, so that the mean is centred on its own
        half = round(mean_ms / float(times[1] - times[0])) // 2
        total = np.cumsum(np.concatenate([[0.0], np.pad(torque, half, mode="edge")]))
        torque = (total[2 * half + 1:] - total[:-(2 * half + 1)]) / (2 * half + 1)
    return times[after], np.abs(torque[after] - rest)


def time_from_the_m_wave(torque: Series, emg: Series, pulse_ms: float, window: tuple[float, float]) -> float:
    """19: from the start of the M wave to the peak of the twitch (ms), with no filter."""
    times, size = _twitch(torque, pulse_ms)
    start = evoked_response(emg, pulse_ms + window[0], pulse_ms + window[1], stimulus_ms=pulse_ms).onset_ms
    return float(times[int(np.argmax(size))]) - start if size.max() > 0 else math.nan


def half_relaxation(torque: Series, pulse_ms: float, mean_ms: float = 10.0) -> float:
    """20: from the peak of the twitch to half of it (ms), the torque with a moving mean of 10 ms."""
    times, size = _twitch(torque, pulse_ms, mean_ms)
    top = int(np.argmax(size))
    below = np.flatnonzero(size[top:] <= size[top] / 2)
    if not size[top] > 0 or not below.size:
        return math.nan
    k = top + int(below[0])
    part = (size[k - 1] - size[top] / 2) / (size[k - 1] - size[k])
    return float(times[k - 1] + part * (times[k] - times[k - 1]) - times[top])


# ---------------------------------------------------------------------------- the H reflex


def v_wave(emg: Series, pulses: Sequence[float], m_window: tuple[float, float], window: tuple[float, float] = (30.0, 60.0)) -> float:
    """21: the size of the EMG from 30 to 60 ms after each pulse over that of the M wave of the same pulse, and the mean of
    the pulses."""
    ratios = []
    for pulse in pulses:
        direct = peak_to_peak(emg, pulse + m_window[0], pulse + m_window[1])
        ratios.append(peak_to_peak(emg, pulse + window[0], pulse + window[1]) / direct if direct > 0 else math.nan)
    return float(np.mean(ratios))


def largest_reflex(h_reflexes: Sequence[float], m_waves: Sequence[float], count: int = 1) -> float:
    """22 and 23: the mean of the ``count`` largest H reflexes of a curve over its largest M wave (%)."""
    biggest = max(m_waves)
    return 100.0 * float(np.mean(sorted(h_reflexes)[-count:])) / biggest if biggest > 0 and len(h_reflexes) >= count else math.nan


# ---------------------------------------------------------------------------- the stretch reflex


def _around(series: Series, starts: Sequence[float], from_ms: float, to_ms: float) -> Series:
    """The traces of a series around each start, one in each row, and the times from the start."""
    times, values = series
    step = float(times[1] - times[0])
    first, last = round(from_ms / step), round(to_ms / step)
    offsets = np.arange(first, last + 1)
    return offsets * step, np.stack([values[round(start / step) + offsets] for start in starts])


#: The background before a turn: 50 ms that end 2 ms before it.
BEFORE_THE_TURN = (-52.0, -2.0)


def background(emg: Series, starts: Sequence[float]) -> float:
    """24: the mean of the rectified EMG of the 50 ms that end 2 ms before each turn."""
    return float(np.abs(_around(emg, starts, *BEFORE_THE_TURN)[1]).mean())


def size_of_the_m_wave(emg: Series, pulse_ms: float, window: tuple[float, float], length_ms: float = 13.0) -> float:
    """24: the mean of the rectified EMG of the M wave, over 13 ms from its start."""
    start = evoked_response(emg, pulse_ms + window[0], pulse_ms + window[1], stimulus_ms=pulse_ms).onset_ms
    return float(np.abs(_around(emg, [start], 0.0, length_ms)[1]).mean()) if math.isfinite(start) else math.nan


def stretch_size(emg: Series, starts: Sequence[float], largest_m: float, *, window: tuple[float, float] = (35.0, 65.0),
                 deviations: float = 3.0) -> float:
    """24: the largest difference between two points of the mean raw EMG of the turns, from 35 to 65 ms after their start, in %
    of the largest M wave.

    It is zero when the mean rectified EMG does not pass that of the background by 3 SD inside the window: there is no first
    response. The background and its SD are those of the same mean trace, over the 50 ms that end 2 ms before the turn."""
    _, before = _around(emg, starts, *BEFORE_THE_TURN)
    _, after = _around(emg, starts, *window)
    rest = np.abs(before).mean(axis=0)
    if not np.any(np.abs(after).mean(axis=0) > rest.mean() + deviations * rest.std(ddof=1)):
        return 0.0
    return 100.0 * float(np.ptp(after.mean(axis=0))) / largest_m if largest_m > 0 else math.nan
