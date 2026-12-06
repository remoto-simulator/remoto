"""Measures of a run computed in Python: steady force and EMG as in an isometric experiment, the
discharge of each unit, and the power law between two measures across contraction levels.

The steady measures are the processing of the experiments on force variability (Watanabe et al.,
2013): the torque low-pass filtered by a zero-phase Butterworth filter, its mean in a window and
its standard deviation there after the regression line is subtracted; the EMG envelope as the
absolute value of the EMG through the same kind of filter with a lower cutoff. ``remoto sweep``
measures the series as the engine wrote them, without filter or detrending, so a number of this
module and a ``sd(...)`` of the sweep are different measures of the same series.

The discharge statistics are those of the runner (``rate``, ``isicv`` and ``cv2`` of ``remoto
sweep``), unit by unit, so that a figure with one point per unit comes from the same definitions
as the summaries of the sweep.

The filters and the confidence interval need SciPy, an extra of the package:
``pip install "./python[analysis]"``.
"""

from __future__ import annotations

import math
from dataclasses import dataclass
from typing import Any, Sequence

import numpy as np

__all__ = ["lowpass", "detrend", "envelope", "steady", "Steady", "discharge_statistics",
           "UnitStatistics", "power_law", "PowerLaw", "MIN_INTERVALS"]

#: The fewest intervals for a unit to be measured, as in the runner.
MIN_INTERVALS = 3


# ---------------------------------------------------------------------------- series


def lowpass(values: Sequence[float], cutoff_hz: float, *, step_ms: float, order: int = 4) -> np.ndarray:
    """The series through a zero-phase Butterworth low-pass filter.

    ``order`` is the order of the Butterworth filter that is designed; it runs forwards and then
    backwards over the series, which cancels the delay and squares the gain (−6 dB at
    ``cutoff_hz``, and the roll-off of twice the order). That is what "zero-phase 4th-order
    Butterworth" is read as here, the ``butter(4, ...)`` followed by ``filtfilt`` of the usual
    analysis scripts; a text that means a 2nd-order filter run twice wants ``order=2``.

    ``step_ms`` is the time between two samples: the integration step of the run. The filter is
    applied in second-order sections, which stay accurate when the cutoff is thousands of times
    below the sampling rate, as 25 Hz is below the 20 kHz of a 0.05 ms step.
    """
    signal = _scipy_signal()
    x = np.asarray(values, dtype=float)
    if not cutoff_hz > 0 or not step_ms > 0 or order < 1:
        raise ValueError(f"cutoff, step and order must be positive: {cutoff_hz}, {step_ms}, {order}")
    rate_hz = 1000.0 / step_ms
    if cutoff_hz >= rate_hz / 2:
        raise ValueError(f"the cutoff of {cutoff_hz} Hz is not below half the sampling rate of {rate_hz:g} Hz")
    sos = signal.butter(order, cutoff_hz, btype="low", fs=rate_hz, output="sos")
    if x.size <= 3 * (2 * len(sos) + 1):
        raise ValueError(f"the series is too short to filter: {x.size} samples")
    return signal.sosfiltfilt(sos, x)


def detrend(times_ms: Sequence[float], values: Sequence[float]) -> np.ndarray:
    """The series minus its least-squares regression line: the mean and a slow drift are removed."""
    t = np.asarray(times_ms, dtype=float)
    x = np.asarray(values, dtype=float)
    if t.shape != x.shape:
        raise ValueError(f"times and values differ in length: {t.shape} and {x.shape}")
    if x.size < 2 or np.ptp(t) == 0:
        return x - x.mean() if x.size else x.copy()
    centred = t - t.mean()
    slope = float(centred @ (x - x.mean())) / float(centred @ centred)
    return x - x.mean() - slope * centred


def envelope(values: Sequence[float], cutoff_hz: float = 5.0, *, step_ms: float, order: int = 4) -> np.ndarray:
    """The envelope of an EMG: its absolute value through :func:`lowpass`."""
    return lowpass(np.abs(np.asarray(values, dtype=float)), cutoff_hz, step_ms=step_ms, order=order)


@dataclass(frozen=True)
class Steady:
    """A series in a window of steady contraction.

    ``mean`` is the mean of the processed series in the window; ``sd`` its standard deviation
    there (n − 1), after the regression line is subtracted when the measure detrends; ``cv`` is
    ``sd / |mean|``; ``slope`` is the slope of that regression line, per second, which says how much
    of a drift was removed; ``samples`` the number of points of the window.
    """

    mean: float
    sd: float
    cv: float
    slope: float
    samples: int


def steady(series: Any, from_ms: float, to_ms: float, *, cutoff_hz: float | None = 25.0, order: int = 4,
           rectify: bool = False, remove_trend: bool = True) -> Steady:
    """The mean and the fluctuation of a series in a window, processed as in the experiment.

    ``series`` is a :class:`~pyremoto.Series` (``run.series("torque")``) or a pair
    ``(times_ms, values)``. The whole series is filtered first (:func:`lowpass` at ``cutoff_hz``;
    ``None`` leaves it as it is), so that the start of the window is not an edge of the filter;
    then the window ``from_ms <= t <= to_ms`` is cut and, with ``remove_trend``, its regression
    line is subtracted before the standard deviation. ``rectify`` takes the absolute value before
    the filter: with it and a cutoff of 5 Hz the series is the envelope of an EMG.

    The defaults are the torque of Watanabe et al. (2013): 25 Hz, 4th order, detrended. An end of
    the window at the last sample of the run keeps the edge of the filter inside it, as the
    simulations of that study did (5 s simulated, the last 3 s analysed).
    """
    times, values = _series(series)
    if not to_ms > from_ms:
        raise ValueError(f"the window is empty or backwards: {from_ms} to {to_ms}")
    if times.size < 2:
        raise ValueError("the series has fewer than two samples")
    step_ms = float(np.median(np.diff(times)))
    x = np.abs(values) if rectify else values
    if cutoff_hz is not None:
        x = lowpass(x, cutoff_hz, step_ms=step_ms, order=order)
    inside = (times >= from_ms) & (times <= to_ms)
    t, x = times[inside], x[inside]
    if x.size < 2:
        raise ValueError(f"the window {from_ms} to {to_ms} ms has {x.size} samples of the series "
                         f"(it goes from {times[0]:g} to {times[-1]:g} ms)")
    mean = float(x.mean())
    centred = t - t.mean()
    slope_per_ms = float(centred @ (x - mean)) / float(centred @ centred)
    residual = x - mean - slope_per_ms * centred if remove_trend else x - mean
    sd = float(np.sqrt(residual @ residual / (x.size - 1)))
    return Steady(mean, sd, sd / abs(mean) if mean != 0 else math.nan, 1000.0 * slope_per_ms, int(x.size))


# ---------------------------------------------------------------------------- spikes


@dataclass(frozen=True)
class UnitStatistics:
    """The discharge of each unit of a spike output in a window, one position per unit.

    Every array is in the order of the trains given. ``spikes`` are the spikes in the window and
    ``intervals`` the intervals that count; ``rate_hz`` is 1000 over the mean interval, ``isi_cv``
    the standard deviation of the intervals (n − 1) over their mean and ``cv2`` the mean of
    ``2·|ISIₙ₊₁ − ISIₙ| / (ISIₙ₊₁ + ISIₙ)`` over the consecutive pairs (Holt et al., 1996). The
    three are ``nan`` for a unit with fewer than :data:`MIN_INTERVALS` intervals, and ``cv2`` also
    without a pair: such a unit is not measured, which is not the same as a unit at zero.
    """

    spikes: np.ndarray
    intervals: np.ndarray
    rate_hz: np.ndarray
    isi_cv: np.ndarray
    cv2: np.ndarray

    @property
    def active(self) -> np.ndarray:
        """Which units fired at least once in the window."""
        return self.spikes > 0

    @property
    def measured(self) -> np.ndarray:
        """Which units have a rate: three intervals or more."""
        return self.intervals >= MIN_INTERVALS

    def summary(self) -> dict[str, float]:
        """Across the measured units: how many, and the median, mean and SD of each quantity."""
        out: dict[str, float] = {"units": float(len(self.spikes)), "active": float(self.active.sum()),
                                 "measured": float(self.measured.sum())}
        for name, values in (("rate_hz", self.rate_hz), ("isi_cv", self.isi_cv), ("cv2", self.cv2)):
            v = values[np.isfinite(values)]
            out[name + "_median"] = float(np.median(v)) if v.size else math.nan
            out[name + "_mean"] = float(v.mean()) if v.size else math.nan
            out[name + "_sd"] = float(v.std(ddof=1)) if v.size > 1 else math.nan
        return out


def discharge_statistics(trains: Any, from_ms: float = -math.inf, to_ms: float = math.inf,
                         max_isi_ms: float = math.inf) -> UnitStatistics:
    """The discharge statistics of each unit, as ``remoto sweep`` measures them.

    ``trains`` is a :class:`~pyremoto.SpikeOutput` (``run.spikes("disparos-SOL")``) or a sequence
    of arrays of spike times (ms), one per unit; a unit that did not fire is an empty array. The
    spikes of the window are those in ``(from_ms, to_ms]``. An interval longer than ``max_isi_ms``
    is a pause: it is left out, and so is the pair of intervals it would make with a neighbour.
    """
    if not max_isi_ms > 0:
        raise ValueError(f"the longest interval must be positive: {max_isi_ms}")
    trains = getattr(trains, "trains", trains)
    n = len(trains)
    spikes = np.zeros(n, dtype=int)
    intervals = np.zeros(n, dtype=int)
    rate, cv, cv2 = (np.full(n, math.nan) for _ in range(3))
    for i, train in enumerate(trains):
        t = np.sort(np.asarray(train, dtype=float))
        t = t[(t > from_ms) & (t <= to_ms)]
        spikes[i] = t.size
        isi = np.diff(t)
        counts = (isi > 0) & (isi <= max_isi_ms)
        kept = isi[counts]
        intervals[i] = kept.size
        if kept.size < MIN_INTERVALS:
            continue
        mean = float(kept.mean())
        rate[i] = 1000.0 / mean
        cv[i] = float(kept.std(ddof=1)) / mean
        # a pair is two intervals that both count and are consecutive in the train
        pair = counts[1:] & counts[:-1]
        if pair.any():
            a, b = isi[:-1][pair], isi[1:][pair]
            cv2[i] = float(np.mean(2.0 * np.abs(b - a) / (b + a)))
    return UnitStatistics(spikes, intervals, rate, cv, cv2)


# ---------------------------------------------------------------------------- across levels


@dataclass(frozen=True)
class PowerLaw:
    """The fit ``y = 10^intercept · x^slope``, a straight line in log-log.

    ``low`` and ``high`` are the confidence interval of the slope; ``r`` is the correlation between
    the two logarithms and ``points`` how many pairs entered the fit.
    """

    slope: float
    intercept: float
    low: float
    high: float
    r: float
    points: int

    def __call__(self, x: Any) -> np.ndarray:
        return 10.0 ** self.intercept * np.asarray(x, dtype=float) ** self.slope


def power_law(x: Sequence[float], y: Sequence[float], *, confidence: float = 0.95) -> PowerLaw:
    """The least-squares line of ``log10(y)`` against ``log10(x)``, with the interval of its slope.

    It is how the scaling of the standard deviation of a force with its mean is reported: a slope
    of 1 is a constant coefficient of variation, and 0.5 the scaling of a sum of independent
    sources. The interval is the one of the slope of a simple regression (Student's t with n − 2
    degrees of freedom), which takes the points as independent: the levels of one subject, or the
    seeds of one level, are counted as that many points. Pairs that are not positive and finite
    are left out; fewer than three left is refused.
    """
    stats = _scipy_stats()
    a = np.asarray(x, dtype=float)
    b = np.asarray(y, dtype=float)
    if a.shape != b.shape:
        raise ValueError(f"x and y differ in length: {a.shape} and {b.shape}")
    if not 0 < confidence < 1:
        raise ValueError(f"the confidence goes from 0 to 1: {confidence}")
    ok = np.isfinite(a) & np.isfinite(b) & (a > 0) & (b > 0)
    if ok.sum() < 3:
        raise ValueError(f"a power law needs three positive points at least: {int(ok.sum())}")
    fit = stats.linregress(np.log10(a[ok]), np.log10(b[ok]))
    half = float(stats.t.ppf(0.5 + confidence / 2, int(ok.sum()) - 2)) * float(fit.stderr)
    return PowerLaw(float(fit.slope), float(fit.intercept), float(fit.slope) - half, float(fit.slope) + half,
                    float(fit.rvalue), int(ok.sum()))


# ---------------------------------------------------------------------------- support


def _series(series: Any) -> tuple[np.ndarray, np.ndarray]:
    if hasattr(series, "times_ms") and hasattr(series, "values"):
        times, values = series.times_ms, series.values
    else:
        times, values = series
    times = np.asarray(times, dtype=float)
    values = np.asarray(values, dtype=float)
    if times.shape != values.shape or times.ndim != 1:
        raise ValueError(f"times and values must be two arrays of one length: {times.shape} and {values.shape}")
    return times, values


def _scipy_signal():
    try:
        from scipy import signal
    except ImportError as e:  # pragma: no cover - depends on the installation
        raise ImportError('the filters need SciPy: pip install "pyremoto[analysis]" '
                          '(or "./python[analysis]" from the repository)') from e
    return signal


def _scipy_stats():
    try:
        from scipy import stats
    except ImportError as e:  # pragma: no cover - depends on the installation
        raise ImportError('the confidence interval needs SciPy: pip install "pyremoto[analysis]" '
                          '(or "./python[analysis]" from the repository)') from e
    return stats
