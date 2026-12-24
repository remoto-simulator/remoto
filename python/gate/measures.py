"""The calculation of each measure of the gate, on one run or one person of the model.

Every function takes arrays and gives one number, so that it can be tested on made-up data whose answer is known.
What cannot be calculated is ``nan``. The calculations are those of the sources, as section 42.2 of
``docs/model-notes/calibration-and-person.md`` gives them.
"""

from __future__ import annotations

import math
from typing import Sequence

import numpy as np

from pyremoto import Trapezoid, delta_f, evoked_response, recruitment
from pyremoto.analysis import lowpass

#: The fewest spikes of a unit that the smoothing takes (Beauchamp et al., 2022): with fewer it does not fire.
MIN_SPIKES = 10
#: The fewest intervals that give a rate and its variation, as everywhere in pyremoto.
MIN_INTERVALS = 3

Trains = Sequence[np.ndarray]


def that_fire(trains: Trains, twitch: np.ndarray, spikes: int, from_ms: float = -math.inf,
              to_ms: float = math.inf) -> list[np.ndarray]:
    """The trains of the units with ``spikes`` spikes or more in the window, the strongest twitch first."""
    fires = [i for i, t in enumerate(trains) if np.count_nonzero((t >= from_ms) & (t < to_ms)) >= spikes]
    fires.sort(key=lambda i: (-float(twitch[i]), i))
    return [trains[i] for i in fires]


def median(values: Sequence[float]) -> tuple[float, int]:
    """The median over the units that have a value, and how many they are."""
    kept = np.asarray(values, dtype=float)
    kept = kept[np.isfinite(kept)]
    return (float(np.median(kept)) if kept.size else math.nan), int(kept.size)


# ---------------------------------------------------------------------------- the motor pool


def paired_units(trains: Trains, *, min_lag_ms: float = 1000.0):
    """The paired-unit method with the smoothing and the limits of Goreau et al. (2024): a test unit fires for 2 s
    or more, starts 1 s or more after its control and stops 1.5 s or more before it, with an r² of 0.7 or more."""
    return delta_f(trains, smoothing="svr", min_spikes=MIN_SPIKES, min_lag_ms=min_lag_ms, min_end_lag_ms=1500.0,
                   min_duration_ms=2000.0, min_r=math.sqrt(0.7), min_modulation_hz=-math.inf)


def delta_f_of_units(trains: Trains) -> np.ndarray:
    """1: the ΔF of each unit, the mean over its controls among all these units (pps)."""
    return paired_units(trains).delta_f if len(trains) else np.empty(0)


def peak_rate_of_units(trains: Trains) -> np.ndarray:
    """2: the largest smoothed rate of each unit (pps)."""
    # it needs no pair, and with this lag none is tried
    return paired_units(trains, min_lag_ms=math.inf).peak_rate_hz if len(trains) else np.empty(0)


def threshold_of_units(trains: Trains, times_ms: np.ndarray, percent: np.ndarray, peak_ms: float) -> np.ndarray:
    """3: the torque at the first spike of each unit on the way up, in % of the maximum."""
    last = float(times_ms[-1])
    phases = Trapezoid((0.0, peak_ms), (peak_ms, (peak_ms + last) / 2), ((peak_ms + last) / 2, last), float("nan"))
    return recruitment(trains, (times_ms, percent), phases).recruitment


def rates_in(train: np.ndarray, from_ms: float, to_ms: float) -> np.ndarray:
    """The instantaneous rates of a unit in a window (pps): 1 over each interval between two spikes inside it."""
    inside = np.unique(train[(train >= from_ms) & (train < to_ms)])
    return 1000.0 / np.diff(inside)


def rate_variation_of_units(trains: Trains, from_ms: float, to_ms: float) -> np.ndarray:
    """4: the SD over the mean of the instantaneous rate of each unit (%)."""
    rates = [rates_in(t, from_ms, to_ms) for t in trains]
    return np.array([100.0 * r.std(ddof=1) / r.mean() if r.size >= MIN_INTERVALS else math.nan for r in rates])


def mean_rate_of_units(trains: Trains, from_ms: float, to_ms: float) -> np.ndarray:
    """5: the mean of the instantaneous rate of each unit (pps)."""
    rates = [rates_in(t, from_ms, to_ms) for t in trains]
    return np.array([r.mean() if r.size >= MIN_INTERVALS else math.nan for r in rates])


def torque_variation(series: tuple[np.ndarray, np.ndarray], windows: Sequence[tuple[float, float]]) -> float:
    """6: the SD over the mean of the torque (%) in each window, low-pass at 20 Hz (Butterworth of the second order,
    forwards and backwards), and the mean of the windows."""
    times, torque = series
    smooth = lowpass(torque, 20.0, step_ms=float(times[1] - times[0]), order=2)
    found = []
    for a, b in windows:
        inside = smooth[(times >= a) & (times < b)]
        mean = abs(float(inside.mean()))
        found.append(100.0 * float(inside.std(ddof=1)) / mean if mean > 0 else math.nan)
    return float(np.mean(found))


# ---------------------------------------------------------------------------- the nerve and the H reflex


def peak_to_peak(series: tuple[np.ndarray, np.ndarray], from_ms: float, to_ms: float) -> float:
    times, values = series
    # the ends of the window belong to it, and the times carry the rounding of the step
    inside = values[(times >= from_ms - 1e-6) & (times <= to_ms + 1e-6)]
    return float(inside.max() - inside.min())


def motor_threshold(currents: Sequence[float], m_waves: Sequence[float], smallest_mv: float = 0.2) -> float:
    """The smallest current that gives an M wave of 0.2 mV; ``nan`` when none does."""
    return next((float(c) for c, m in zip(currents, m_waves) if m >= smallest_mv), math.nan)


def current_of_largest(currents: Sequence[float], h_reflexes: Sequence[float]) -> float:
    """The smallest current that gives the largest H reflex; ``nan`` when there is no reflex."""
    k = int(np.argmax(h_reflexes))
    return float(currents[k]) if h_reflexes[k] > 0 else math.nan


def current_of_reflex(currents: Sequence[float], h_reflexes: Sequence[float], size: float) -> float:
    """The current of the ascending limb that gives an H reflex of ``size``, on straight lines between the currents
    tried; that of the largest reflex when it is smaller (section 42.5, measure 10)."""
    top = int(np.argmax(h_reflexes))
    if not h_reflexes[top] > 0:
        return math.nan
    if h_reflexes[top] <= size:
        return float(currents[top])
    k = next(i for i in range(top + 1) if h_reflexes[i] >= size)
    if k == 0:
        return float(currents[0])
    low, high = h_reflexes[k - 1], h_reflexes[k]
    return float(currents[k - 1] + (size - low) / (high - low) * (currents[k] - currents[k - 1]))


def time_to_peak(series: tuple[np.ndarray, np.ndarray], pulse_ms: float) -> float:
    """8: from the start of the pulse to the peak of the twitch (ms), low-pass at 25 Hz (Butterworth of the fourth
    order, forwards and backwards)."""
    times, torque = series
    smooth = lowpass(torque, 25.0, step_ms=float(times[1] - times[0]), order=4)
    after = times >= pulse_ms
    size = np.abs(smooth[after] - torque[0])
    return float(times[after][int(np.argmax(size))] - pulse_ms) if size.max() > 0 else math.nan


def ratio_of_pairs(series: tuple[np.ndarray, np.ndarray], spikes: np.ndarray, starts: Sequence[tuple[float, float]],
                   window: tuple[float, float], direct_ms: float) -> float:
    """10: the mean size of the second reflex over that of the first. A pulse after which no motoneuron fires but by its
    axon, in the first ``direct_ms``, has a reflex of zero: its window has only the end of the M wave."""
    def size(pulse: float) -> float:
        fires = np.any((spikes > pulse + direct_ms) & (spikes <= pulse + window[1]))
        return peak_to_peak(series, pulse + window[0], pulse + window[1]) if fires else 0.0

    sizes = np.array([[size(t) for t in pair] for pair in starts])
    first, second = sizes.mean(axis=0)
    return float(second / first) if first > 0 else math.nan


def reflex_latency(series: tuple[np.ndarray, np.ndarray], pulse_ms: float, window: tuple[float, float]) -> float:
    """11: from the start of the pulse to the start of the H wave (ms)."""
    return evoked_response(series, pulse_ms + window[0], pulse_ms + window[1], stimulus_ms=pulse_ms).latency_ms


# ---------------------------------------------------------------------------- the stretch reflex


def stretch_latency(series: tuple[np.ndarray, np.ndarray], starts: Sequence[float], *, before_ms: float = 100.0,
                    window: tuple[float, float] = (40.0, 60.0), deviations: float = 3.0, sample_ms: float = 0.5) -> float:
    """12: the first time from 40 to 60 ms after the start of the turn that the mean of the rectified traces passes
    its mean over the 100 ms before the turn by 3 SD of that mean trace over the same 100 ms.

    The traces are sampled every 0.5 ms, as the recordings of the source."""
    times, values = series
    step = float(times[1] - times[0])
    offsets = np.arange(-round(before_ms / sample_ms), round(window[1] / sample_ms) + 1) * sample_ms
    traces = [np.abs(values[np.rint((start + offsets) / step).astype(int)]) for start in starts]
    mean = np.mean(traces, axis=0)
    rest = mean[offsets < 0]
    limit = float(rest.mean() + deviations * rest.std(ddof=1))
    late = offsets >= window[0]
    passes = np.flatnonzero(mean[late] > limit)
    return float(offsets[late][passes[0]]) if passes.size else math.nan
