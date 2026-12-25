"""Measures of a run computed in Python: steady force and EMG as in an isometric experiment, the
spectrum of the EMG with its mean and median frequencies, the discharge of each unit, and the power
law between two measures across contraction levels.

The steady measures are the processing of the experiments on force variability (Watanabe et al.,
2013): the torque low-pass filtered by a zero-phase Butterworth filter, its mean in a window and
its standard deviation there after the regression line is subtracted; the EMG envelope as the
absolute value of the EMG through the same kind of filter with a lower cutoff. ``remoto sweep``
measures the series as the engine wrote them, without filter or detrending, so a number of this
module and a ``sd(...)`` of the sweep are different measures of the same series.

The spectrum of the EMG is the processing of Cardoso de Oliveira, Watanabe and Kohn (2022), the
study of the ReMoto_AIDP scenarios: a band-pass filter, Welch's method with a Hamming window and a
resolution of 1 Hz, and the mean (MNF) and median (MDF) frequencies of the estimate.

The latency and the duration of an evoked response (an M wave, an H reflex) are those of
``latency`` and ``duration`` of ``remoto sweep``, the definitions of Cardoso de Oliveira et al.
(2022) for the CMAP, and its amplitude and area those of ``amp`` and ``area``: from the baseline to
the peak of the first phase, and the area of that phase, as the reports measure them.

The population synchrony index (PSI) of Yao, Fuglevand and Enoka (2000) measures how much the
units fire together beyond chance, from the spikes of all of them at once; that study used it in
place of cross-correlation histograms of every pair.

The coherence between the cumulative spike trains of two groups of units measures the input they
share, frequency by frequency: from 0 to 5 Hz the common drive that the force follows (Negro, Yavuz
and Farina, 2016), from 15 to 30 Hz (beta) what is attributed to the cortex.

The discharge statistics are those of the runner (``rate``, ``isicv`` and ``cv2`` of ``remoto
sweep``), unit by unit, so that a figure with one point per unit comes from the same definitions
as the summaries of the sweep.

The recruitment of each unit in a trapezoidal contraction (a ramp up, a plateau and a ramp down)
is what the decompositions of high-density EMG report for the tibialis anterior and the triceps
surae: the force at the first discharge of the ramp up (the recruitment threshold) and at the last
one of the ramp down (the derecruitment threshold), the rate at recruitment, the rate on the
plateau, and the slope of the instantaneous rate against the force on the ramp up. The same
function reads the trains of a run and those of a published decomposition, so that the two are
the same measure.

The persistent inward currents of a unit are estimated in a triangular contraction by the
paired-unit method of Gorassini et al. (2002): ΔF is the rate of a control unit, recruited earlier,
at the recruitment of a test unit minus its rate at the derecruitment of the test unit, the rates
smoothed as in Orssatto et al. (2021) and the pairs chosen by their criteria. The same function
reads a run and a published decomposition.

The intrinsic stiffness and the reflex gain of a joint come from a perturbation of its position
by the parallel cascade of Ludvig and Kearney (2007), as van 't Veld et al. (2021a) run it on their
device: the same identification reads a run and the signals of the device.

The filters and the confidence interval need SciPy, an extra of the package:
``pip install "./python[analysis]"``.
"""

from __future__ import annotations

import math
from dataclasses import dataclass
from typing import Any, Sequence

import numpy as np

__all__ = ["lowpass", "detrend", "envelope", "steady", "Steady", "emg_spectrum", "emg_periodogram", "DE_FREITAS_NOTCHES_HZ", "Spectrum",
           "evoked_response", "EvokedResponse", "ONSET_FRACTION", "discharge_statistics", "UnitStatistics", "population_synchrony", "Synchrony", "cumulative_coherence", "Coherence", "power_law",
           "PowerLaw", "MIN_INTERVALS", "trapezoid_phases", "Trapezoid", "recruitment", "Recruitment",
           "RECRUITMENT_INTERVALS", "delta_f", "DeltaF", "parallel_cascade", "JointImpedance", "CASCADE_RATE_HZ"]

#: The fewest intervals for a unit to be measured, as in the runner.
MIN_INTERVALS = 3

#: How many intervals from the first discharge of the ramp up give the rate at recruitment.
RECRUITMENT_INTERVALS = 3

#: The fraction of the largest distance from the baseline in the window at which an evoked response
#: begins, as in ``latency`` and ``duration`` of the runner.
ONSET_FRACTION = 0.05


# ---------------------------------------------------------------------------- series


def lowpass(values: Sequence[float], cutoff_hz: float, *, step_ms: float, order: int = 4) -> np.ndarray:
    """The series through a zero-phase Butterworth low-pass filter.

    ``order`` is the order of the Butterworth filter that is designed; it runs forwards and then
    backwards over the series, which cancels the delay and squares the gain (−6 dB at
    ``cutoff_hz``, and the roll-off of twice the order). That is what "zero-phase 4th-order
    Butterworth" is read as here, the ``butter(4, ...)`` followed by ``filtfilt`` of the usual
    analysis scripts; a text that means a 2nd-order filter run twice wants ``order=2``.

    ``step_ms`` is the time between two samples of the series, ``times_ms[1] - times_ms[0]``: in a run
    with a step of 0.025 ms, the torque has a sample every 0.05 ms. The filter is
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


# ---------------------------------------------------------------------------- spectrum


@dataclass(frozen=True)
class Spectrum:
    """The power spectral density of a series in a window, estimated by Welch's method or by a periodogram.

    ``frequency_hz`` holds the frequencies of the estimate, from 0 to half the sampling rate, one
    every ``resolution_hz``; ``power`` the density at each one, in the unit of the series squared
    per hertz (mV²/Hz for an EMG); ``segments`` how many segments were averaged (1 for a
    periodogram).
    """

    frequency_hz: np.ndarray
    power: np.ndarray
    resolution_hz: float
    segments: int

    def mean_frequency(self, band_hz: tuple[float, float] | None = None) -> float:
        """The mean frequency (MNF): ``Σ f·P(f) / Σ P(f)`` over the frequencies of the estimate.

        ``band_hz``, a pair ``(low, high)``, keeps only the frequencies from ``low`` to ``high``,
        both included; without it, all of them count.
        """
        f, p = self._band(band_hz)
        total = float(p.sum())
        return float(f @ p) / total if total > 0 else math.nan

    def median_frequency(self, band_hz: tuple[float, float] | None = None, *, centred: bool = False) -> float:
        """The median frequency (MDF): the frequency that divides the power in two halves.

        The power is summed from the lowest frequency up, and the MDF is where the sum reaches half
        of the total, interpolated linearly between the two frequencies of the estimate on either
        side, as if the power of each one were spread evenly down to the one before it. With a
        resolution of 1 Hz, the interpolation moves the result by less than 1 Hz. ``band_hz`` is that
        of :meth:`mean_frequency`.

        ``centred=True`` spreads the power of each frequency evenly over half a resolution on either
        side of it instead, the borders halfway between two frequencies, and a band then cuts the
        frequencies at its ends at the band itself: the rule of ``medfreq`` of MATLAB, which
        de Freitas and Kohn (2024) used (:func:`emg_periodogram`). It moves the result half a
        resolution up from the default.
        """
        if centred:
            return self._median_centred(band_hz)
        f, p = self._band(band_hz)
        cumulative = np.cumsum(p)
        if cumulative.size == 0 or not cumulative[-1] > 0:
            return math.nan
        half = cumulative[-1] / 2
        k = int(np.searchsorted(cumulative, half))
        if k == 0:
            return float(f[0])
        return float(f[k - 1] + (half - cumulative[k - 1]) / p[k] * (f[k] - f[k - 1]))

    def _median_centred(self, band_hz: tuple[float, float] | None) -> float:
        self._band(band_hz)  # the checks of the band
        f, p = self.frequency_hz, self.power
        if f.size < 2:
            return math.nan
        cumulative = np.r_[0.0, np.cumsum(p * np.gradient(f))]
        borders = np.r_[f[0], (f[:-1] + f[1:]) / 2, f[-1]]
        low, high = (0.0, float(cumulative[-1])) if band_hz is None else \
            (float(np.interp(band_hz[0], borders, cumulative)), float(np.interp(band_hz[1], borders, cumulative)))
        if not high > low:
            return math.nan
        half = (low + high) / 2
        k = int(np.searchsorted(cumulative, half))
        if k == 0:
            return float(borders[0])
        return float(borders[k - 1] + (half - cumulative[k - 1]) / (cumulative[k] - cumulative[k - 1])
                     * (borders[k] - borders[k - 1]))

    def _band(self, band_hz: tuple[float, float] | None) -> tuple[np.ndarray, np.ndarray]:
        if band_hz is None:
            return self.frequency_hz, self.power
        low, high = band_hz
        if not high > low:
            raise ValueError(f"the band is empty or backwards: {low} to {high} Hz")
        inside = (self.frequency_hz >= low) & (self.frequency_hz <= high)
        if not inside.any():
            raise ValueError(f"no frequency of the estimate falls from {low} to {high} Hz")
        return self.frequency_hz[inside], self.power[inside]


def emg_spectrum(series: Any, from_ms: float, to_ms: float, *, resolution_hz: float = 1.0,
                 bandpass_hz: tuple[float, float] | None = (10.0, 500.0), order: int = 1,
                 overlap: float = 0.5) -> Spectrum:
    """The power spectrum of an EMG in a window, as Cardoso de Oliveira et al. (2022) estimate it.

    ``series`` is a :class:`~pyremoto.Series` (``run.series("emg-raw-SOL")``) or a pair
    ``(times_ms, values)``. The defaults are the processing of that study (J Neural Eng
    19:056022), which measured the mean and the median frequencies of the soleus EMG from 4 to 10 s
    of the force task:

    - the whole series goes first through a zero-phase Butterworth band-pass filter, from 10 to
      500 Hz and of 1st order (``bandpass_hz`` and ``order``, read as in :func:`lowpass`; ``None``
      leaves the series as it is), so that the start of the window is not an edge of the filter;
    - the window ``from_ms <= t <= to_ms`` is cut and its spectral density estimated by Welch's
      method, with a Hamming window, segments of ``1 / resolution_hz`` seconds (1 Hz, segments of
      1 s) and the mean of each segment removed.

    ``overlap`` is the fraction of a segment shared with the next. The study gives it as one half
    for the torque and does not give it for the EMG; one half is also the default of SciPy.

    ``emg-raw-<M>`` is the EMG without noise or filter, the one to process like this; ``emg-<M>``
    has been through the 50 to 1000 Hz filter of the amplifier already. The MNF and the MDF are
    :meth:`Spectrum.mean_frequency` and :meth:`Spectrum.median_frequency`.
    """
    signal = _scipy_signal()
    times, values = _series(series)
    if not to_ms > from_ms:
        raise ValueError(f"the window is empty or backwards: {from_ms} to {to_ms}")
    if not resolution_hz > 0 or not 0 <= overlap < 1:
        raise ValueError(f"the resolution must be positive and the overlap from 0 to 1: {resolution_hz}, {overlap}")
    if times.size < 2:
        raise ValueError("the series has fewer than two samples")
    step_ms = float(np.median(np.diff(times)))
    rate_hz = 1000.0 / step_ms
    x = _band_pass(signal, values, rate_hz, bandpass_hz, order)
    inside = (times >= from_ms) & (times <= to_ms)
    x = x[inside]
    per_segment = int(round(rate_hz / resolution_hz))
    if x.size < per_segment:
        raise ValueError(f"the window has {x.size} samples, fewer than the {per_segment} of one segment "
                         f"at {resolution_hz:g} Hz of resolution")
    shared = int(round(overlap * per_segment))
    frequency, power = signal.welch(x, fs=rate_hz, window="hamming", nperseg=per_segment, noverlap=shared,
                                    detrend="constant", scaling="density")
    segments = 1 + (x.size - per_segment) // (per_segment - shared)
    return Spectrum(np.asarray(frequency), np.asarray(power), rate_hz / per_segment, int(segments))


#: The notches of de Freitas and Kohn (2024): the mains, 60 Hz, and its odd harmonics up to 900 Hz.
DE_FREITAS_NOTCHES_HZ = (60.0, 180.0, 300.0, 420.0, 540.0, 660.0, 780.0, 900.0)


def emg_periodogram(series: Any, from_ms: float, to_ms: float, *,
                    bandpass_hz: tuple[float, float] | None = (20.0, 1000.0), order: int = 4,
                    notch_hz: Sequence[float] = (), notch_quality: float = 30.0,
                    window: str = "hamming") -> Spectrum:
    """The power spectrum of an EMG in a window by one periodogram, as de Freitas and Kohn (2024) estimate it.

    ``series`` is that of :func:`emg_spectrum`. The study (PLOS ONE 19(4):e0302632; data on the OSF,
    10.17605/OSF.IO/MXTQG) measured the median frequency of the surface EMG of the soleus, of the
    two gastrocnemii and of the tibialis anterior at 5, 10 and 20 % of the maximal force, each over
    one window of 30 s:

    - the whole series goes first through a zero-phase Butterworth band-pass filter, from 20 to
      1000 Hz (``bandpass_hz``; ``None`` leaves the series as it is). The study does not give the
      order; ``order`` is read as in :func:`lowpass`;
    - then through a zero-phase notch filter at each frequency of ``notch_hz``, none by default;
      the study took out the mains and its odd harmonics, :data:`DE_FREITAS_NOTCHES_HZ`.
      ``notch_quality`` is the quality factor of each notch, its frequency over its width at half
      power, which the study does not give;
    - the window ``from_ms <= t <= to_ms`` is cut and its spectral density estimated by one
      periodogram with a symmetric Hamming window as long as the window (``window``: a window of
      SciPy; ``"boxcar"`` is none) and without removing its mean, as the code the study published
      does (``periodogram`` of MATLAB); the band-pass takes the mean out. The resolution is the
      sampling rate over the samples of the window: 1/30 Hz for 30 s.

    The MDF of the study is ``median_frequency((20, 1000), centred=True)``, the rule of ``medfreq``
    of MATLAB. On the EMG and the MUAPs it published, already through those filters, this gives its
    means for each muscle and level to within 0.004 Hz, and the standard deviations of the EMG to
    within 0.002 Hz apart from one it misprints (section 21 of ``MODEL-NOTES.md``).
    ``emg-raw-<M>`` is the EMG of a run to process like this (see :func:`emg_spectrum`).
    """
    signal = _scipy_signal()
    times, values = _series(series)
    if not to_ms > from_ms:
        raise ValueError(f"the window is empty or backwards: {from_ms} to {to_ms}")
    if times.size < 2:
        raise ValueError("the series has fewer than two samples")
    step_ms = float(np.median(np.diff(times)))
    rate_hz = 1000.0 / step_ms
    x = _band_pass(signal, values, rate_hz, bandpass_hz, order)
    if len(notch_hz) and not notch_quality > 0:
        raise ValueError(f"the quality factor of a notch must be positive: {notch_quality}")
    for f0 in notch_hz:
        if not 0 < f0 < rate_hz / 2:
            raise ValueError(f"a notch must be above 0 and below half the sampling rate of {rate_hz:g} Hz: {f0}")
        b, a = signal.iirnotch(f0, notch_quality, fs=rate_hz)
        x = signal.filtfilt(b, a, x)
    inside = (times >= from_ms) & (times <= to_ms)
    x = x[inside]
    if x.size < 2:
        raise ValueError(f"the window has {x.size} samples, fewer than two")
    taper = signal.get_window(window, x.size, fftbins=False)
    frequency, power = signal.periodogram(x, fs=rate_hz, window=taper, detrend=False, scaling="density")
    return Spectrum(np.asarray(frequency), np.asarray(power), rate_hz / x.size, 1)


def _band_pass(signal: Any, values: np.ndarray, rate_hz: float, bandpass_hz: tuple[float, float] | None,
               order: int) -> np.ndarray:
    """The zero-phase Butterworth band-pass of :func:`emg_spectrum` and :func:`emg_periodogram`."""
    if bandpass_hz is None:
        return values
    low, high = bandpass_hz
    if not 0 < low < high < rate_hz / 2:
        raise ValueError(f"the band-pass must go from above 0 to below half the sampling rate "
                         f"of {rate_hz:g} Hz: {low} to {high}")
    if order < 1:
        raise ValueError(f"the order must be positive: {order}")
    sos = signal.butter(order, [low, high], btype="band", fs=rate_hz, output="sos")
    return signal.sosfiltfilt(sos, values)


# ---------------------------------------------------------------------------- evoked responses


@dataclass(frozen=True)
class EvokedResponse:
    """The start, the end and the size of the first phase of an evoked response in a window.

    ``baseline`` is the level of the series before the stimulus and ``threshold`` the distance from
    it at which the response begins, both in the unit of the series. ``onset_ms`` is the instant the
    response leaves the baseline and ``end_ms`` the first crossing of the baseline after the first
    peak, both on the clock of the run; ``latency_ms`` and ``duration_ms`` are the measures of the
    runner. ``amplitude`` is the distance from the baseline to the peak of the first phase, in the
    unit of the series, and ``area`` the area between that phase and the baseline from ``onset_ms``
    to ``end_ms``, in that unit times ms: ``amp`` and ``area`` of the runner. Both are sizes, whatever
    the sign of the phase, which the montage decides; on the EMG of ReMoto the first phase of the M
    wave goes down, the negative phase of the clinical montage. An instant that is not in the window
    is ``nan``, and so is what depends on it.
    """

    stimulus_ms: float
    baseline: float
    threshold: float
    onset_ms: float
    end_ms: float
    amplitude: float = math.nan
    area: float = math.nan

    @property
    def latency_ms(self) -> float:
        """From the stimulus to the start of the response: ``latency`` of the runner."""
        return self.onset_ms - self.stimulus_ms

    @property
    def duration_ms(self) -> float:
        """From the start of the response to the end of its first phase: ``duration`` of the runner."""
        return self.end_ms - self.onset_ms


def evoked_response(series: Any, from_ms: float, to_ms: float, *, stimulus_ms: float | None = None,
                    fraction: float = ONSET_FRACTION) -> EvokedResponse:
    """The latency, the duration, the amplitude and the area of an evoked response, as the CMAP is measured.

    ``series`` is a :class:`~pyremoto.Series` (``run.series("emg-raw-SOL")``) or a pair
    ``(times_ms, values)``, and the window ``from_ms <= t <= to_ms`` holds the response and nothing
    of another one before it. ``stimulus_ms`` is the instant of the stimulus; without it, the start
    of the window.

    - the baseline is the mean of the series before the stimulus, or the first point of the window
      when there is none;
    - the response begins where its distance from the baseline first reaches ``fraction`` of the
      largest distance in the window, and its first phase ends at the first crossing of the baseline
      after that, both instants interpolated linearly between the points on either side;
    - the latency runs from the stimulus to the start, and the duration from the start to the end of
      the first phase, the definitions of Cardoso de Oliveira et al. (2022, J Neural Eng 19:056022);
    - the amplitude runs from the baseline to the peak of the first phase, and the area is that of
      the first phase from its start to its end, by trapezoids between the points, as the reports and
      the criteria of conduction block measure the negative phase of a CMAP.

    The start is ``nan`` when the series does not leave the baseline in the window, or is already
    away from it at the first point of the window (the response began before it); the end is
    ``nan`` when the first phase does not come back to the baseline in the window. Measure
    ``emg-raw-<M>``, the EMG without noise: on ``emg-<M>`` the noise and the filter move the
    baseline, and a noise above ``fraction`` of the response starts it early.
    """
    times, values = _series(series)
    if not to_ms > from_ms:
        raise ValueError(f"the window is empty or backwards: {from_ms} to {to_ms}")
    if not 0 < fraction < 1:
        raise ValueError(f"the fraction must be between 0 and 1: {fraction}")
    stimulus = from_ms if stimulus_ms is None else float(stimulus_ms)
    if not stimulus <= from_ms:
        raise ValueError(f"the stimulus comes at the start of the window or before it: {stimulus} and {from_ms}")
    inside = np.flatnonzero((times >= from_ms) & (times <= to_ms))
    if inside.size == 0:
        raise ValueError(f"the window {from_ms} to {to_ms} ms has no sample of the series "
                         f"(it goes from {times[0]:g} to {times[-1]:g} ms)")
    before = values[times < stimulus]
    baseline = float(before.mean()) if before.size else float(values[inside[0]])
    distance = np.abs(values[inside] - baseline)
    threshold = fraction * float(distance.max())
    nan = math.nan
    if not threshold > 0 or distance[0] >= threshold:
        return EvokedResponse(stimulus, baseline, threshold, nan, nan)
    up = int(np.argmax(distance >= threshold))
    i = inside[up]
    onset = float(times[i - 1] + (threshold - distance[up - 1]) / (distance[up] - distance[up - 1])
                  * (times[i] - times[i - 1]))
    sign = math.copysign(1.0, values[i] - baseline)
    phase = sign * (values[inside[up:]] - baseline)
    back = np.flatnonzero(phase <= 0)
    if back.size == 0:
        return EvokedResponse(stimulus, baseline, threshold, onset, nan)
    k = int(back[0])                     # phase[:k] is above the baseline, phase[k] is not
    j = inside[up + k]
    then, now = float(phase[k - 1]), float(phase[k])
    end = float(times[j - 1] + then / (then - now) * (times[j] - times[j - 1]))
    # the area as the runner adds it: from the onset (where the distance is the threshold) to the
    # first point, the points of the phase, and from the last of them to the end (where it is zero)
    above, span = phase[:k], times[i:j]
    area = ((threshold + float(above[0])) / 2 * (float(times[i]) - onset)
            + float(np.sum((above[1:] + above[:-1]) / 2 * np.diff(span))) + then / 2 * (end - float(times[j - 1])))
    return EvokedResponse(stimulus, baseline, threshold, onset, end, float(above.max()), area)


@dataclass(frozen=True)
class TwoPointConduction:
    """The response to a proximal stimulus against that to a distal one, as a study of conduction reads them.

    ``distance_m`` is the distance between the two points of the stimulus. ``velocity_m_s`` is that
    distance over the difference of the latencies, the conduction velocity of the stretch between
    the points, carried by the fastest axons; ``nan`` when the proximal latency is not later.
    ``amplitude_ratio``, ``area_ratio`` and ``duration_ratio`` are the proximal over the distal:
    a conduction block between the points lowers the first two, and the temporal dispersion raises
    the third.
    """

    distance_m: float
    velocity_m_s: float
    amplitude_ratio: float
    area_ratio: float
    duration_ratio: float

    @property
    def amplitude_drop(self) -> float:
        """The fraction of the distal amplitude lost at the proximal point: ``1 − amplitude_ratio``."""
        return 1.0 - self.amplitude_ratio

    @property
    def area_drop(self) -> float:
        """The fraction of the distal area lost at the proximal point: ``1 − area_ratio``."""
        return 1.0 - self.area_ratio

    @property
    def duration_increase(self) -> float:
        """The fraction by which the duration grows from the distal to the proximal point: ``duration_ratio − 1``."""
        return self.duration_ratio - 1.0


def two_point_conduction(distal: EvokedResponse, proximal: EvokedResponse, distance_m: float) -> TwoPointConduction:
    """The conduction between two points of stimulus of a nerve, from the response to each (issue #126).

    ``distal`` and ``proximal`` are the :func:`evoked_response` of the same muscle to the stimulus
    nearer and farther from it, ``distance_m`` m apart along the nerve: two runs of a scenario
    that differ only in :meth:`~pyremoto.Scenario.move_stimulus`. The measures are those of the
    criteria of conduction block and of temporal dispersion, which compare the negative phase of
    the CMAP at the two points: the ratios of the amplitude, of the area and of the duration, and
    the velocity between the points. They are measures, not a diagnosis: the guide gives the
    published criteria and where each holds.

    >>> d = evoked_response(distal_run.series("emg-raw-SOL"), 5, 25, stimulus_ms=5)
    >>> p = evoked_response(proximal_run.series("emg-raw-SOL"), 5, 25, stimulus_ms=5)
    >>> two_point_conduction(d, p, distance_m=0.12).amplitude_drop
    """
    if isinstance(distance_m, bool) or not isinstance(distance_m, (int, float)) or not distance_m > 0:
        raise ValueError(f"distance_m is the distance between the points, in m, above 0; got {distance_m!r}")
    delay = proximal.latency_ms - distal.latency_ms
    velocity = distance_m / (delay / 1000.0) if delay > 0 else math.nan
    return TwoPointConduction(float(distance_m), velocity, _ratio(proximal.amplitude, distal.amplitude),
                              _ratio(proximal.area, distal.area), _ratio(proximal.duration_ms, distal.duration_ms))


def _ratio(a: float, b: float) -> float:
    return a / b if b != 0 and not math.isnan(b) else math.nan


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

    ``trains`` is a :class:`~pyremoto.SpikeOutput` (``run.spikes("spikes-SOL")``) or a sequence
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


# ---------------------------------------------------------------------------- recruitment


@dataclass(frozen=True)
class Trapezoid:
    """The phases of one trapezoidal contraction, as windows ``(from_ms, to_ms)``: ``rise`` from the
    start of the ramp up to the plateau, ``plateau`` the plateau, and ``fall`` from the end of the
    plateau to the end of the ramp down. ``level`` is the mean of the target on the plateau, in its
    own unit (a percentage of the maximal force, for instance). The phases follow one another; the
    plateau may start where the rise ends, and the fall where the plateau ends.
    """

    rise: tuple[float, float]
    plateau: tuple[float, float]
    fall: tuple[float, float]
    level: float

    def __post_init__(self) -> None:
        a, b = self.rise
        c, d = self.plateau
        e, f = self.fall
        if not a < b <= c < d <= e < f:
            raise ValueError(f"the phases must follow one another: rise {self.rise}, plateau {self.plateau}, "
                             f"fall {self.fall}")


def trapezoid_phases(target: Any, *, low: float = 0.02, high: float = 0.98) -> Trapezoid:
    """The phases of the trapezoid of a target: the force shown to the subject, or the force itself.

    ``target`` is a :class:`~pyremoto.Series` or a pair ``(times_ms, values)`` with one contraction
    that rises from about zero to a positive plateau and comes back down; cut a series with several
    first. With ``top`` its largest value, the plateau goes from the first to the last sample at or
    above ``high·top``; the rise starts at the last sample before the plateau at or below
    ``low·top``, and the fall ends at the first sample after the plateau at or below it. A target
    that does not start and end below ``low·top`` is refused.
    """
    if not 0 <= low < high <= 1:
        raise ValueError(f"the fractions must satisfy 0 <= low < high <= 1: {low} and {high}")
    times, values = _series(target)
    top = float(np.max(values)) if values.size else math.nan
    if not top > 0:
        raise ValueError("the target has no positive value")
    above = np.flatnonzero(values >= high * top)
    first, last = int(above[0]), int(above[-1])
    before = np.flatnonzero(values[:first] <= low * top)
    after = np.flatnonzero(values[last + 1:] <= low * top)
    if before.size == 0 or after.size == 0:
        raise ValueError("the target must start and end near zero, around one plateau")
    start, end = int(before[-1]), last + 1 + int(after[0])
    return Trapezoid((float(times[start]), float(times[first])), (float(times[first]), float(times[last])),
                     (float(times[last]), float(times[end])), float(values[first:last + 1].mean()))


@dataclass(frozen=True)
class Recruitment:
    """The recruitment of each unit in one trapezoidal contraction, one position per unit.

    Every array is in the order of the trains given, and the forces are in the unit of the force
    given. ``recruitment`` is the force at the first discharge of the ramp up (the recruitment
    threshold) and ``derecruitment`` the force at the last discharge of the ramp down, the force
    interpolated linearly between its samples. ``recruitment_rate_hz`` is 1000 over the mean of the
    first :data:`RECRUITMENT_INTERVALS` intervals from the first discharge of the ramp up;
    ``plateau_rate_hz`` the rate of :func:`discharge_statistics` on the plateau; ``rate_slope`` the
    least-squares slope of the instantaneous rate (1000 over each interval) against the force at the
    middle of the interval, over the intervals of the ramp up, in spikes/s per unit of force.

    What cannot be measured is ``nan``, never zero: a unit that first fires on the plateau has no
    recruitment threshold (``on_plateau`` says which), a unit that stops before the ramp down has no
    derecruitment threshold, and the slope needs :data:`MIN_INTERVALS` intervals on the ramp up.
    """

    recruitment: np.ndarray
    derecruitment: np.ndarray
    recruitment_rate_hz: np.ndarray
    plateau_rate_hz: np.ndarray
    rate_slope: np.ndarray
    on_plateau: np.ndarray

    @property
    def recruited(self) -> np.ndarray:
        """Which units were recruited on the ramp up."""
        return np.isfinite(self.recruitment)

    def summary(self) -> dict[str, float]:
        """Across the units: how many there are, how many were recruited on the ramp up and on the
        plateau; the extremes, the quartiles, the mean and the SD of the recruitment thresholds; the
        median of the other quantities; and the least-squares line of the plateau rate against the
        recruitment threshold (``plateau_rate_slope``, ``plateau_rate_intercept``, Pearson's
        ``plateau_rate_r`` and the ``plateau_rate_units`` it takes), ``nan`` with fewer than three."""
        th = self.recruitment[np.isfinite(self.recruitment)]
        out: dict[str, float] = {"units": float(len(self.recruitment)), "recruited": float(th.size),
                                 "recruited_on_plateau": float(np.sum(self.on_plateau))}
        for name, q in (("min", 0), ("q1", 25), ("median", 50), ("q3", 75), ("max", 100)):
            out["recruitment_" + name] = float(np.percentile(th, q)) if th.size else math.nan
        out["recruitment_mean"] = float(th.mean()) if th.size else math.nan
        out["recruitment_sd"] = float(th.std(ddof=1)) if th.size > 1 else math.nan
        for name in ("derecruitment", "recruitment_rate_hz", "plateau_rate_hz", "rate_slope"):
            v = getattr(self, name)
            v = v[np.isfinite(v)]
            out[name + "_median"] = float(np.median(v)) if v.size else math.nan
        slope, intercept, r, n = _line(self.recruitment, self.plateau_rate_hz)
        out.update(plateau_rate_slope=slope, plateau_rate_intercept=intercept, plateau_rate_r=r,
                   plateau_rate_units=float(n))
        return out


def recruitment(trains: Any, force: Any, trapezoid: Trapezoid, *, intervals: int = RECRUITMENT_INTERVALS,
                max_isi_ms: float = math.inf) -> Recruitment:
    """The recruitment of each unit in one trapezoidal contraction: see :class:`Recruitment`.

    ``trains`` is a :class:`~pyremoto.SpikeOutput` or a sequence of arrays of spike times (ms), one
    per unit, as in :func:`discharge_statistics`. ``force`` is a :class:`~pyremoto.Series` or a pair
    ``(times_ms, values)`` in the unit the thresholds are wanted in: normalise it first (to the
    maximal force, for a percentage). ``trapezoid`` is the phases, from :func:`trapezoid_phases` or
    from the protocol. The spikes counted are those in ``(rise start, fall end]``: the first of them
    is on the ramp up if it is not after the end of the rise, and the last on the ramp down if it is
    after the start of the fall. ``intervals`` is how many intervals give the rate at recruitment.
    An interval longer than ``max_isi_ms`` is a pause: it is not a rate, so it does not enter the
    slope, the rate at recruitment is not measured if one of its intervals is a pause, and the
    plateau rate leaves it out as :func:`discharge_statistics` does.
    """
    if intervals < 1:
        raise ValueError(f"the rate at recruitment needs one interval at least: {intervals}")
    if not max_isi_ms > 0:
        raise ValueError(f"the longest interval must be positive: {max_isi_ms}")
    times, values = _series(force)
    (r0, r1), (p0, p1), (f0, f1) = trapezoid.rise, trapezoid.plateau, trapezoid.fall
    if times.size < 2 or r0 < times[0] or f1 > times[-1]:
        raise ValueError(f"the force must cover the trapezoid, from {r0} to {f1} ms")
    trains = getattr(trains, "trains", trains)
    n = len(trains)
    threshold, release, initial, slope = (np.full(n, math.nan) for _ in range(4))
    on_plateau = np.zeros(n, dtype=bool)
    plateau = discharge_statistics(trains, p0, p1, max_isi_ms).rate_hz
    for i, train in enumerate(trains):
        t = np.sort(np.asarray(train, dtype=float))
        t = t[(t > r0) & (t <= f1)]
        if t.size == 0:
            continue
        if t[-1] > f0:
            release[i] = float(np.interp(t[-1], times, values))
        if t[0] > r1:
            on_plateau[i] = t[0] <= p1
            continue
        threshold[i] = float(np.interp(t[0], times, values))
        if t.size > intervals:
            first = np.diff(t[:intervals + 1])
            if np.all((first > 0) & (first <= max_isi_ms)):
                initial[i] = 1000.0 / float(first.mean())
        rise = t[t <= r1]
        isi = np.diff(rise)
        ok = (isi > 0) & (isi <= max_isi_ms)
        if ok.sum() >= MIN_INTERVALS:
            middle = (rise[:-1] + rise[1:])[ok] / 2
            slope[i] = _line(np.interp(middle, times, values), 1000.0 / isi[ok])[0]
    return Recruitment(threshold, release, initial, plateau, slope, on_plateau)


def _line(x: Any, y: Any) -> tuple[float, float, float, int]:
    """The least-squares line of ``y`` against ``x`` over the pairs where both are finite: the slope,
    the intercept, Pearson's r and how many pairs. ``nan`` with fewer than three pairs or with all
    the ``x`` equal; ``r`` is also ``nan`` with all the ``y`` equal."""
    a = np.asarray(x, dtype=float)
    b = np.asarray(y, dtype=float)
    ok = np.isfinite(a) & np.isfinite(b)
    n = int(ok.sum())
    if n < 3:
        return math.nan, math.nan, math.nan, n
    da, db = a[ok] - a[ok].mean(), b[ok] - b[ok].mean()
    sxx, syy, sxy = float(da @ da), float(db @ db), float(da @ db)
    if sxx == 0:
        return math.nan, math.nan, math.nan, n
    slope = sxy / sxx
    r = sxy / math.sqrt(sxx * syy) if syy > 0 else math.nan
    return slope, float(b[ok].mean()) - slope * float(a[ok].mean()), r, n


# ---------------------------------------------------------------------------- persistent inward currents


@dataclass(frozen=True)
class DeltaF:
    """The paired-unit estimate of the persistent inward currents (ΔF) in one triangular contraction,
    one position per unit.

    Every array is in the order of the trains given, and the rates are in spikes/s. A unit with
    enough spikes in the window has a smoothed rate from its first spike to its last:
    ``recruitment_ms`` and ``derecruitment_ms`` are those two instants, ``recruitment_rate_hz`` and
    ``derecruitment_rate_hz`` the smoothed rate there, and ``peak_rate_hz`` its largest value at the
    points of :func:`delta_f`. ``pair_delta_f[i, j]`` is the ΔF of unit ``i`` as the test unit with
    unit ``j`` as the control, and ``pair_r[i, j]`` the correlation of their smoothed rates, both
    ``nan`` where the pair is not valid. What cannot be measured is ``nan``, never zero.
    """

    recruitment_ms: np.ndarray
    derecruitment_ms: np.ndarray
    recruitment_rate_hz: np.ndarray
    derecruitment_rate_hz: np.ndarray
    peak_rate_hz: np.ndarray
    pair_delta_f: np.ndarray
    pair_r: np.ndarray

    @property
    def pairs(self) -> np.ndarray:
        """How many valid control units each unit has as a test unit."""
        return np.sum(np.isfinite(self.pair_delta_f), axis=1)

    @property
    def delta_f(self) -> np.ndarray:
        """The ΔF of each test unit: the mean over its valid pairs; ``nan`` without one."""
        n = self.pairs
        total = np.where(np.isfinite(self.pair_delta_f), self.pair_delta_f, 0.0).sum(axis=1)
        out = np.full(n.size, math.nan)
        out[n > 0] = total[n > 0] / n[n > 0]
        return out

    def summary(self) -> dict[str, float]:
        """Across the units: how many there are, how many have a smoothed rate and how many a ΔF,
        and the valid pairs; the extremes, the quartiles, the mean and the SD of ΔF; and the median
        of the rates at recruitment, at derecruitment and at the peak."""
        d = self.delta_f
        d = d[np.isfinite(d)]
        out: dict[str, float] = {"units": float(self.recruitment_ms.size),
                                 "smoothed": float(np.sum(np.isfinite(self.recruitment_ms))),
                                 "tested": float(d.size), "pairs": float(np.sum(self.pairs))}
        for name, q in (("min", 0), ("q1", 25), ("median", 50), ("q3", 75), ("max", 100)):
            out["delta_f_" + name] = float(np.percentile(d, q)) if d.size else math.nan
        out["delta_f_mean"] = float(d.mean()) if d.size else math.nan
        out["delta_f_sd"] = float(d.std(ddof=1)) if d.size > 1 else math.nan
        for name in ("recruitment_rate_hz", "derecruitment_rate_hz", "peak_rate_hz"):
            v = getattr(self, name)
            v = v[np.isfinite(v)]
            out[name + "_median"] = float(np.median(v)) if v.size else math.nan
        return out


def delta_f(trains: Any, from_ms: float = -math.inf, to_ms: float = math.inf, *, smoothing: str = "polynomial",
            order: int = 5, window_ms: float = 2000.0, step_ms: float = 10.0, min_spikes: int = 10,
            min_lag_ms: float = 1000.0, min_r: float = 0.7, min_modulation_hz: float = 0.5,
            min_end_lag_ms: float = 0.0, min_duration_ms: float = 0.0) -> DeltaF:
    """ΔF of each unit in one triangular contraction, by the paired-unit method: see :class:`DeltaF`.

    ``trains`` is a :class:`~pyremoto.SpikeOutput` or a sequence of arrays of spike times (ms), one
    per unit, as in :func:`discharge_statistics`; the spikes counted are those in
    ``(from_ms, to_ms]``, a repeated instant once. A unit with ``min_spikes`` spikes or more gets a
    smoothed rate from the instantaneous rate (1000 over each interval, at the second spike of the
    interval): with ``smoothing="polynomial"`` a least-squares polynomial of degree ``order`` in
    time, from the first spike to the last (Orssatto et al., 2021); with ``"hanning"`` the mean of
    the instantaneous rates weighted by a Hanning window of ``window_ms`` centred on each instant; with
    ``"svr"`` a support vector regression with the values of Beauchamp et al. (2022,
    doi:10.1088/1741-2552/ac4594): a Gaussian kernel of scale 1.6 s, ``exp(-(d / 1.6)^2)``, a
    regularization of 370, a margin of 1/11 of the interquartile range of the rates of the unit, and the
    first five and the last five rates with five times the weight of the others.

    The points of a test unit are its first spike, the multiples of ``step_ms`` between its first
    and last spikes, and its last spike. A pair is valid when the test unit is recruited at least
    ``min_lag_ms`` after the control unit and derecruited at least ``min_end_lag_ms`` before it (0: no
    later than it), and fires for ``min_duration_ms`` or more; when the correlation of
    the two smoothed rates over the points of the test unit is at least ``min_r``; and when the
    control unit does not saturate, its largest rate there exceeding its rate at the recruitment of
    the test unit by more than ``min_modulation_hz``. The ΔF of the pair is the smoothed rate of the
    control unit at the first point minus its rate at the last. The defaults are the criteria of
    Orssatto et al. (2021, doi:10.1007/s11357-021-00478-z), after Gorassini et al. (2002,
    doi:10.1152/jn.00024.2001).

    The polynomial rounds a sharp peak: on a control unit whose rate follows a triangle exactly, it
    overestimates ΔF by about 0.35 spikes/s (the tests); the Hanning window, by less.
    """
    if smoothing not in ("polynomial", "hanning", "svr"):
        raise ValueError(f"the smoothing is 'polynomial', 'hanning' or 'svr': {smoothing!r}")
    if order < 1 or min_spikes < order + 2:
        raise ValueError(f"a polynomial of degree {order} needs {order + 2} spikes or more: min_spikes is {min_spikes}")
    if not (window_ms > 0 and step_ms > 0 and min_lag_ms >= 0 and min_end_lag_ms >= 0 and min_duration_ms >= 0):
        raise ValueError("the window and the step must be positive, and the lags and the duration not negative")
    trains = getattr(trains, "trains", trains)
    n = len(trains)
    first, last, at_first, at_last, peak = (np.full(n, math.nan) for _ in range(5))
    pair_df = np.full((n, n), math.nan)
    pair_r = np.full((n, n), math.nan)
    curves: list[Any] = [None] * n
    for i, train in enumerate(trains):
        t = np.unique(np.asarray(train, dtype=float))
        t = t[(t > from_ms) & (t <= to_ms)]
        if t.size < min_spikes:
            continue
        curves[i] = _smoothed_rate(t, smoothing, order, window_ms)
        first[i], last[i] = t[0], t[-1]
    smoothed = [i for i in range(n) if curves[i] is not None]
    ends = np.concatenate([first[smoothed], last[smoothed]])
    # each curve on the multiples of step_ms strictly inside its span, and at the ends of every unit
    grid: dict[int, tuple[int, np.ndarray]] = {}
    at_ends: dict[int, dict[float, float]] = {}
    for i in smoothed:
        k0, k1 = math.floor(first[i] / step_ms) + 1, math.ceil(last[i] / step_ms) - 1
        grid[i] = (k0, curves[i](np.arange(k0, k1 + 1) * step_ms))
        at_ends[i] = dict(zip(ends.tolist(), curves[i](ends).tolist()))
        at_first[i], at_last[i] = at_ends[i][first[i]], at_ends[i][last[i]]
        own = np.concatenate([[at_first[i]], grid[i][1], [at_last[i]]])
        peak[i] = float(np.nanmax(own)) if np.any(np.isfinite(own)) else math.nan

    def points(i: int, j: int) -> np.ndarray:
        """The curve of unit j at the points of unit i, whose span is inside that of j."""
        k0, values = grid[j]
        ki0 = math.floor(first[i] / step_ms) + 1
        ki1 = math.ceil(last[i] / step_ms) - 1
        return np.concatenate([[at_ends[j][first[i]]], values[ki0 - k0:ki1 - k0 + 1], [at_ends[j][last[i]]]])

    for i in smoothed:
        if last[i] - first[i] < min_duration_ms:
            continue
        test = points(i, i)
        for j in smoothed:
            if j == i or first[i] - first[j] < min_lag_ms or last[j] - last[i] < min_end_lag_ms:
                continue
            control = points(i, j)
            r = _pearson(control, test)
            if not r >= min_r:
                continue
            if not float(np.max(control)) - control[0] > min_modulation_hz:
                continue
            pair_df[i, j] = control[0] - control[-1]
            pair_r[i, j] = r
    return DeltaF(first, last, at_first, at_last, peak, pair_df, pair_r)


def _smoothed_rate(t: np.ndarray, smoothing: str, order: int, window_ms: float) -> Any:
    """The smoothed instantaneous rate of one train (sorted, without repeats), as a function of time."""
    when = t[1:]
    rate = 1000.0 / np.diff(t)
    if smoothing == "polynomial":
        # time scaled to [-1, 1], so that the least squares are well conditioned
        centre, half = (t[0] + t[-1]) / 2, (t[-1] - t[0]) / 2
        coef = np.polynomial.polynomial.polyfit((when - centre) / half, rate, order)
        return lambda x: np.polynomial.polynomial.polyval((np.asarray(x, dtype=float) - centre) / half, coef)
    if smoothing == "svr":
        return _svr_rate(when / 1000.0, rate)
    half_window = window_ms / 2

    def hanning(x: Any) -> np.ndarray:
        x = np.asarray(x, dtype=float)
        out = np.empty(x.size)
        for start in range(0, x.size, 512):
            d = when[None, :] - x[start:start + 512, None]
            w = np.where(np.abs(d) < half_window, 0.5 * (1 + np.cos(np.pi * d / half_window)), 0.0)
            total = w.sum(axis=1)
            with np.errstate(invalid="ignore", divide="ignore"):
                out[start:start + 512] = np.where(total > 0, (w @ rate) / total, math.nan)
        return out

    return hanning


#: The support vector regression of the rate of a unit: Beauchamp et al. (2022), section 2.2.3.
_SVR_SCALE_S = 1.6
_SVR_REGULARIZATION = 370.0
_SVR_MARGIN = 1.0 / 11.0        # of the interquartile range of the rates
_SVR_ENDS, _SVR_END_WEIGHT = 5, 5.0


def _svr_rate(when_s: np.ndarray, rate: np.ndarray) -> Any:
    """The rate of a unit by support vector regression, as a function of the time in ms.

    ``when_s`` are the times of the rates, in s. The weights multiply the regularization of each
    point, with the mean weight at 1, as the function of MATLAB that the source names does."""
    weight = np.ones(when_s.size)
    weight[:_SVR_ENDS] = weight[-_SVR_ENDS:] = _SVR_END_WEIGHT
    q1, q3 = np.percentile(rate, [25, 75])
    # the regression runs on times from the middle of the train: only their differences count
    beta, bias = _svr_fit(_gaussian(when_s, when_s), rate, _SVR_REGULARIZATION * weight / weight.mean(),
                          _SVR_MARGIN * float(q3 - q1))
    used = np.abs(beta) > 0

    def curve(x: Any) -> np.ndarray:
        x = np.asarray(x, dtype=float) / 1000.0
        return _gaussian(x, when_s[used]) @ beta[used] + bias

    return curve


def _gaussian(a: np.ndarray, b: np.ndarray) -> np.ndarray:
    return np.exp(-(((a[:, None] - b[None, :]) / _SVR_SCALE_S) ** 2))


def _svr_fit(kernel: np.ndarray, y: np.ndarray, limit: np.ndarray, margin: float,
             tolerance: float = 1e-7, iterations: int = 100) -> tuple[np.ndarray, float]:
    """The coefficients and the bias of a support vector regression, by an interior-point method.

    Minimizes ``b'Kb/2 - y'b + margin * sum|b|`` with ``sum(b) = 0`` and ``|b_i| <= limit_i``, the dual
    problem of the regression whose points outside the margin cost ``limit_i`` each per unit of
    distance; the fitted curve is ``K b + bias``. ``b`` is split in its positive and its negative
    parts, which leaves bounds alone and one equality (Mehrotra's predictor and corrector).
    ``tolerance`` is that of the objective, which bounds half the square of the largest distance
    between the curve and that of the solution: 1e-7 is less than 0.0005 spikes/s."""
    n = y.size
    # the kernel is smooth, so a few of its directions hold it: each step solves a system of their
    # number, and the identity in it keeps it far from singular
    values, vectors = np.linalg.eigh(kernel)
    kept = values > 1e-13 * values[-1]
    basis = np.column_stack([vectors[:, kept] * np.sqrt(values[kept]), np.ones(n)])
    ridge = np.diag(np.append(np.ones(int(kept.sum())), 0.0))
    sign = np.concatenate([np.ones(n), -np.ones(n)])
    upper = np.concatenate([limit, limit])
    cost = np.concatenate([margin - y, margin + y])
    size = max(1.0, float(np.abs(y).max()))
    x = 0.5 * upper
    slack = upper - x
    bias = float(np.median(y))
    low, high = np.full(2 * n, size), np.full(2 * n, size)     # the multipliers of the two bounds
    best, found = np.inf, (np.zeros(n), bias)
    for _ in range(iterations):
        beta = x[:n] - x[n:]
        weights = basis[:, :-1].T @ beta
        dual = sign * np.tile(basis[:, :-1] @ weights + bias, 2) + cost - low + high
        balance = float(beta.sum())
        gap = float(x @ low + slack @ high)
        # the distance to the solution, in tolerances
        away = max(gap / tolerance, float(np.abs(dual).max()) / (1e-7 * size), abs(balance) / (1e-7 * float(limit.max())))
        if away < best:
            best, found = away, (beta, bias)
        if best < 1 or away > 1e3 * max(best, 1.0) and best < 100:
            break       # it is there, or the rounding of the numbers takes it away again
        inverse = 1.0 / (low / x + high / slack)
        stiff = inverse[:n] + inverse[n:]
        system = ridge + (basis.T * stiff) @ basis

        def step(to_low: np.ndarray, to_high: np.ndarray) -> tuple[np.ndarray, float]:
            # to_low and to_high are the targets of x * low and slack * high
            right = -dual + (to_low / x - low) - (to_high / slack - high)
            asked = basis.T @ (right[:n] * inverse[:n] - right[n:] * inverse[n:])
            asked[-1] += balance
            move = np.linalg.solve(system, asked)
            return (right - sign * np.tile(basis @ move, 2)) * inverse, float(move[-1])

        def longest(dx: np.ndarray, dlow: np.ndarray, dhigh: np.ndarray) -> float:
            ratios = [np.inf]
            for value, change in ((x, dx), (slack, -dx), (low, dlow), (high, dhigh)):
                shrinks = change < 0
                if shrinks.any():
                    ratios.append(float(np.min(-value[shrinks] / change[shrinks])))
            return min(ratios)

        zero = np.zeros(2 * n)
        try:
            dx, _ = step(zero, zero)
        except np.linalg.LinAlgError:
            break       # singular to the rounding of the numbers, which happens at the end of the way
        dlow, dhigh = -low - low / x * dx, -high + high / slack * dx
        reach = min(1.0, longest(dx, dlow, dhigh))
        after = float((x + reach * dx) @ (low + reach * dlow) + (slack - reach * dx) @ (high + reach * dhigh))
        target = (after / gap) ** 3 * gap / (4 * n)
        to_low, to_high = target - dx * dlow, target + dx * dhigh
        dx, dbias = step(to_low, to_high)
        dlow, dhigh = (to_low - low * dx) / x - low, (to_high + high * dx) / slack - high
        reach = min(1.0, 0.99 * longest(dx, dlow, dhigh))
        x, slack = x + reach * dx, slack - reach * dx
        low, high, bias = low + reach * dlow, high + reach * dhigh, bias + reach * dbias
    if not best < 100:
        raise RuntimeError(f"the support vector regression did not converge in {iterations} iterations")
    beta, bias = found
    # a point inside the margin has both parts at zero but for the tolerance of the method
    return np.where(np.abs(beta) < 1e-7 * limit, 0.0, beta), bias


def _pearson(a: np.ndarray, b: np.ndarray) -> float:
    """Pearson's r; zero when either has no spread, so that the pair is not taken."""
    da, db = a - a.mean(), b - b.mean()
    saa, sbb = float(da @ da), float(db @ db)
    if not (saa > 0 and sbb > 0):
        return 0.0
    return float(da @ db) / math.sqrt(saa * sbb)


@dataclass(frozen=True)
class Synchrony:
    """The population synchrony index of a set of spike trains in a window, and what it is made of.

    ``psi`` is the index; ``coincident`` the number of coincident impulses counted (NCI) and
    ``coincident_by_chance`` the number expected if the units fired independently (NCI_indep);
    ``units`` the active units (Nu), those with a spike in the window; ``spikes`` their spikes in it;
    ``bins`` how many bins the window holds (NB); ``occurrences[x]`` in how many bins there were
    exactly ``x`` spikes.
    """

    psi: float
    coincident: float
    coincident_by_chance: float
    units: int
    spikes: int
    bins: int
    occurrences: np.ndarray


def population_synchrony(trains: Any, from_ms: float, to_ms: float, *, bin_ms: float = 1.0) -> Synchrony:
    """The population synchrony index (PSI) of Yao, Fuglevand and Enoka (2000).

    ``trains`` is a :class:`~pyremoto.SpikeOutput` (``run.spikes("spikes-SOL")``) or a sequence
    of arrays of spike times (ms), one per unit. The definition is that of J Neurophysiol 83:441-452:

    - the window is divided into bins of ``bin_ms`` (1 ms in the study), and the spikes of all the
      active units are counted in each bin; ``n_x`` is the number of bins with ``x`` spikes;
    - the coincident impulses are ``NCI = Σ n_x · c_x``, for ``x`` from 2 to the number of active
      units ``Nu``, with ``c_x = x·(x − 1)/2``, the pairs among ``x`` spikes;
    - by chance, the bins would follow the Poisson distribution of the mean ``m`` (the spikes over
      the number of bins ``NB``): ``n(x) = NB · m^x / x! · e^(−m)``, and ``NCI_indep`` is the same sum
      over ``n(x)``;
    - ``PSI = (NCI − NCI_indep) / NCI_indep``.

    The bins start at ``from_ms``, and the window holds the whole bins that fit in it: a spike
    counts when ``from_ms <= t < from_ms + NB·bin_ms``. Cardoso de Oliveira et al. (2022) measured
    it on all the units of the soleus that fired from 4 to 10 s of the force task, and read its
    changes as changes in the timing at the neuromuscular junctions, which in ReMoto are the spikes
    at the terminal (``spikes-<M>``); ``spikes-soma-<M>`` gives the index at the soma.

    For units that fire independently the PSI is close to zero, and slightly below it: a unit does
    not fire twice in one bin, which the Poisson distribution allows, and for ``Nu`` units at the same
    rate the expected value is about ``−1/Nu``. An index of 0.94 was the moderate synchrony of the
    study, and about twice that the high one.
    """
    if not (math.isfinite(from_ms) and math.isfinite(to_ms)) or not to_ms > from_ms:
        raise ValueError(f"the window must be finite and go forwards: {from_ms} to {to_ms}")
    if not bin_ms > 0:
        raise ValueError(f"the bin must be positive: {bin_ms}")
    bins = int(math.floor((to_ms - from_ms) / bin_ms + 1e-9))
    if bins < 1:
        raise ValueError(f"the window of {to_ms - from_ms} ms holds no bin of {bin_ms} ms")
    end = from_ms + bins * bin_ms
    trains = getattr(trains, "trains", trains)
    inside = []
    for train in trains:
        t = np.asarray(train, dtype=float)
        t = t[(t >= from_ms) & (t < end)]
        if t.size:
            inside.append(t)
    units = len(inside)
    spikes = int(sum(t.size for t in inside))
    counts = np.bincount(((np.concatenate(inside) - from_ms) // bin_ms).astype(int), minlength=bins) \
        if inside else np.zeros(bins, dtype=int)
    occurrences = np.bincount(counts)
    x = np.arange(occurrences.size)
    pairs = x * (x - 1) / 2.0
    upto = min(units, occurrences.size - 1)
    coincident = float(occurrences[2:upto + 1] @ pairs[2:upto + 1]) if upto >= 2 else 0.0
    m = spikes / bins
    by_chance = 0.0
    probability = math.exp(-m)          # x = 0
    for k in range(1, units + 1):
        probability *= m / k
        if k >= 2:
            by_chance += bins * probability * k * (k - 1) / 2.0
    psi = (coincident - by_chance) / by_chance if by_chance > 0 else math.nan
    return Synchrony(psi, coincident, by_chance, units, spikes, bins, occurrences)


@dataclass(frozen=True)
class Coherence:
    """The coherence between the cumulative spike trains of two groups of units, averaged over draws.

    ``frequencies_hz`` are those of the estimate, in steps of 1000 / ``window_ms``; ``coherence`` the
    magnitude-squared coherence at each one, the mean over the draws; ``z`` the mean of its Fisher
    transform, ``atanh(√C)·√(2L)``, minus the bias if one was asked for. ``segments`` is L, the
    windows of the estimate; ``units`` how many units each group had; ``draws`` how many pairs of
    groups were drawn; ``active`` and ``active_other`` the units that fired in the window, from which
    the groups were drawn (``active_other`` is 0 within one set). ``confidence_level`` is the
    coherence that one estimate of L independent windows exceeds by chance with probability
    1 − ``confidence``, ``1 − (1 − confidence)^(1/(L − 1))`` (Rosenberg et al., 1989): it holds for
    one pair of groups, not for the mean over draws, which varies less.
    """

    frequencies_hz: np.ndarray
    coherence: np.ndarray
    z: np.ndarray
    segments: int
    units: int
    draws: int
    active: int
    active_other: int
    confidence: float
    confidence_level: float

    def _band(self, low_hz: float, high_hz: float) -> np.ndarray:
        band = (self.frequencies_hz >= low_hz) & (self.frequencies_hz <= high_hz)
        if not band.any():
            raise ValueError(f"no frequency of the estimate between {low_hz} and {high_hz} Hz")
        return band

    def mean(self, low_hz: float, high_hz: float) -> float:
        """The mean coherence over the frequencies from ``low_hz`` to ``high_hz``, both included."""
        return float(np.nanmean(self.coherence[self._band(low_hz, high_hz)]))

    def area(self, low_hz: float, high_hz: float) -> float:
        """The area under ``z`` from ``low_hz`` to ``high_hz``: the sum of its values times the step."""
        step = float(self.frequencies_hz[1] - self.frequencies_hz[0])
        return float(np.nansum(self.z[self._band(low_hz, high_hz)]) * step)


def cumulative_coherence(trains: Any, from_ms: float, to_ms: float, *, other: Any = None,
                         units: int | None = None, draws: int = 100, seed: int = 1,
                         window_ms: float = 1000.0, overlap: float = 0.0, sampling_hz: float = 1000.0,
                         taper: str = "hann", confidence: float = 0.95,
                         bias_hz: tuple[float, float] | None = None) -> Coherence:
    """The coherence between the cumulative spike trains (CSTs) of two groups of motor units.

    ``trains`` is a :class:`~pyremoto.SpikeOutput` (``run.spikes("spikes-SOL")``) or a sequence of
    arrays of spike times (ms), one per unit. Within one set, each draw splits the active units at
    random into two groups of ``units`` each, with no unit in both (by default, half of the active
    units). With ``other``, a second set (another muscle), each draw takes ``units`` from each set
    (by default as many as the smaller set has active). A unit is active when it fires in the window.

    The CST of a group counts the spikes of its units in bins of 1 / ``sampling_hz``, from ``from_ms``;
    the window holds the whole bins that fit in it. The coherence is Welch's estimate in windows of
    ``window_ms`` that start every ``window_ms · (1 − overlap)``, each with its mean removed and
    multiplied by the ``taper`` (``"hann"`` or ``"boxcar"``), and it is averaged over ``draws`` pairs
    of groups drawn by NumPy's ``default_rng(seed)``. Equal groups, windows of 1 s without overlap
    and the mean coherence over many random pairs of groups are the processing of Negro, Yavuz and
    Farina (2016), who took the mean from 1 to 5 Hz (``.mean(1, 5)``); they do not name the taper.
    With ``bias_hz``, the mean of ``z`` in that band, where the units are expected not to be
    coherent, is subtracted from ``z`` before the mean over the draws. ``segments`` (L) counts the
    windows; with overlap they are not independent, and ``z`` and the confidence level, which assume
    they are, are approximations.

    In the band of 0 to 5 Hz the coherence measures the common input that the force follows, and
    from 15 to 30 Hz (beta) what is attributed to the cortex.
    """
    if not (math.isfinite(from_ms) and math.isfinite(to_ms)) or not to_ms > from_ms:
        raise ValueError(f"the window must be finite and go forwards: {from_ms} to {to_ms}")
    if not (sampling_hz > 0 and window_ms > 0):
        raise ValueError("the sampling rate and the window must be positive")
    if not 0 <= overlap < 1:
        raise ValueError(f"the overlap is a fraction from 0 up to (not including) 1: {overlap}")
    if not 0 < confidence < 1:
        raise ValueError(f"the confidence is between 0 and 1: {confidence}")
    if draws < 1:
        raise ValueError(f"at least one draw: {draws}")
    if taper not in ("hann", "boxcar"):
        raise ValueError(f"the taper is 'hann' or 'boxcar': {taper!r}")
    bins = int(math.floor((to_ms - from_ms) * sampling_hz / 1000.0 + 1e-9))
    per_window = int(round(window_ms * sampling_hz / 1000.0))
    hop = max(1, int(round(per_window * (1.0 - overlap))))
    segments = (bins - per_window) // hop + 1 if bins >= per_window else 0
    if segments < 2:
        raise ValueError(f"the window of {to_ms - from_ms} ms holds {segments} window(s) of {window_ms} ms;"
                         " the coherence needs at least 2")
    frequencies = np.fft.rfftfreq(per_window, 1.0 / sampling_hz)
    if bias_hz is not None:
        bias_band = (frequencies >= bias_hz[0]) & (frequencies <= bias_hz[1])
        if not bias_band.any():
            raise ValueError(f"no frequency of the estimate in the bias band {bias_hz}")

    def binned(spikes: Any) -> list[np.ndarray]:
        """The bin of each spike of each active unit: a CST is the count of a group's bins."""
        out = []
        for train in getattr(spikes, "trains", spikes):
            t = np.asarray(train, dtype=float)
            k = np.floor((t - from_ms) * sampling_hz / 1000.0 + 1e-9).astype(np.int64)
            k = k[(t >= from_ms) & (k >= 0) & (k < bins)]
            if k.size:
                out.append(k)
        return out

    first = binned(trains)
    second = binned(other) if other is not None else None
    if second is None:
        most = len(first) // 2
        if most < 1:
            raise ValueError(f"{len(first)} active unit(s): two groups need at least 2")
    else:
        most = min(len(first), len(second))
        if most < 1:
            raise ValueError("each set needs an active unit")
    units = most if units is None else int(units)
    if not 1 <= units <= most:
        raise ValueError(f"{units} units per group; there can be from 1 to {most}")

    window = np.hanning(per_window) if taper == "hann" else np.ones(per_window)
    starts = np.arange(segments) * hop
    rows = starts[:, None] + np.arange(per_window)[None, :]

    def spectrum(group: list[np.ndarray]) -> np.ndarray:
        cst = np.bincount(np.concatenate(group), minlength=bins).astype(float)
        x = cst[rows]
        return np.fft.rfft((x - x.mean(1, keepdims=True)) * window, axis=1)

    rng = np.random.default_rng(seed)
    total_c = np.zeros(frequencies.size)
    total_z = np.zeros(frequencies.size)
    for _ in range(draws):
        if second is None:
            order = rng.permutation(len(first))
            fa = spectrum([first[i] for i in order[:units]])
            fb = spectrum([first[i] for i in order[units:2 * units]])
        else:
            fa = spectrum([first[i] for i in rng.choice(len(first), units, replace=False)])
            fb = spectrum([second[i] for i in rng.choice(len(second), units, replace=False)])
        saa = (np.abs(fa) ** 2).mean(0)
        sbb = (np.abs(fb) ** 2).mean(0)
        sab = (fa * np.conj(fb)).mean(0)
        with np.errstate(invalid="ignore", divide="ignore"):
            c = np.clip(np.abs(sab) ** 2 / (saa * sbb), 0.0, 1.0)
        z = np.arctanh(np.sqrt(np.minimum(c, 1 - 1e-12))) * math.sqrt(2 * segments)
        if bias_hz is not None:
            z = z - np.nanmean(z[bias_band])
        total_c += c
        total_z += z
    level = 1.0 - (1.0 - confidence) ** (1.0 / (segments - 1))
    return Coherence(frequencies, total_c / draws, total_z / draws, segments, units, draws,
                     len(first), 0 if second is None else len(second), confidence, level)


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


@dataclass(frozen=True)
class JointImpedance:
    """The intrinsic and reflex paths of a joint, from :func:`parallel_cascade`.

    ``K`` (stiffness, N·m/rad), ``B`` (damping, N·m·s/rad) and ``I`` (inertia, kg·m²) are those of
    the intrinsic path; ``G`` (N·m·s/rad) is the reflex gain, the sum of ``irf``, the impulse
    response from the half-wave rectified velocity to the torque the intrinsic path leaves, at the
    lags ``lags_s``.
    """

    K: float
    B: float
    I: float
    G: float
    irf: np.ndarray
    lags_s: np.ndarray


#: The rate of the parallel cascade of van 't Veld et al. (2021), Hz: that of their device.
CASCADE_RATE_HZ = 2048.0


def parallel_cascade(position: Sequence[float], velocity: Sequence[float], torque: Sequence[float], *,
                     step_s: float, discard_s: float = 2.0, sign: float = 1.0,
                     center: bool = False) -> JointImpedance:
    """The intrinsic stiffness, damping and inertia of a joint and its reflex gain, from a
    perturbation of its position: the parallel cascade of Ludvig and Kearney (2007) as van 't Veld et
    al. (2021a) run it online, in its batch form.

    The three signals are at 2048 Hz, the rate of their device (``CASCADE_RATE_HZ``): the position
    (rad), the velocity (rad/s) and the torque (N·m). It is a port of ``onlineSepStiffIdent.m``
    (van 't Veld et al., 2021, ``Code.zip`` on 4TU.ResearchData, MIT), with its filters and lags:

    - the three signals through a Butterworth low-pass of order 2 at 100 Hz, the acceleration the
      five-point backward derivative of the filtered velocity, and the torque through a high-pass of
      order 2 at 0.033 Hz;
    - the intrinsic path, the least-squares fit of the torque on the position, the velocity and the
      acceleration (K, B and I);
    - the reflex path, the least-squares impulse response from the velocity, rectified (only its
      positive half) and high-passed, to the torque the intrinsic path leaves, both through a
      Chebyshev type I low-pass of order 8 (0.05 dB, 25 Hz) and taken every 10 samples; its lags go
      from the first above 40 ms to ``step_s`` − 60 ms, ``step_s`` being the length of a step of the
      perturbation (0.46 s in 2021a). ``G`` is its sum.

    Online, the device averages these products through low-pass filters of 0.033 Hz; here they are
    averaged over the whole window after ``discard_s`` seconds, left to the filters. ``sign`` −1
    gives K and G positive for signals in the convention of the device of 2021a, as the code of the
    group does after the trial.

    ``center`` takes the mean of the torque over the window out before the filters. The high-pass of
    0.033 Hz starts from zero, so a torque with a mean enters it as a step, whose transient lasts far
    longer than ``discard_s``: in a window of 20 s it adds to K and to G an amount proportional to the
    mean (0.76 N·m·s/rad to G for each N·m of plantar flexion with the perturbation of
    ``legacy-ankle-perturbations``). The device filters without a break and has no such start.
    False keeps the numbers of ReMoto before the option (``docs/model-notes/afferents-and-reflexes.md``,
    section 25.6); for a window cut out of a longer contraction, use True.
    """
    signal = _scipy_signal()
    fs = CASCADE_RATE_HZ
    dt = 1.0 / fs
    down = 10
    p = np.asarray(position, dtype=float)
    v = np.asarray(velocity, dtype=float)
    t = np.asarray(torque, dtype=float)
    if not p.shape == v.shape == t.shape or p.ndim != 1:
        raise ValueError(f"position, velocity and torque differ: {p.shape}, {v.shape}, {t.shape}")
    if center:
        t = t - t.mean()
    n0 = int(round(discard_s * fs))
    first = int(np.floor(0.04 / (dt * down))) + 1
    last = int(round((step_s - 0.06) / (dt * down)))
    if last < first or (p.size - n0) // down <= 2 * last:
        raise ValueError("the window is too short for the lags of the reflex")
    lp = signal.butter(2, 100 * 2 * dt, "low")
    hp = signal.butter(2, 0.033 * 2 * dt, "high")
    aa = signal.cheby1(8, 0.05, (0.04 / dt) * 2 * dt, "low")
    diff = (np.array([25 / 12, -4, 3, -4 / 3, 1 / 4]) / dt, np.array([1.0]))
    p_f = signal.lfilter(*lp, p)
    v_f = signal.lfilter(*lp, v)
    a_f = signal.lfilter(*diff, v_f)
    t_f = signal.lfilter(*hp, signal.lfilter(*lp, t))
    x = np.stack([p_f, v_f, a_f], -1)
    kbi = np.linalg.solve(x[n0:].T @ x[n0:], x[n0:].T @ t_f[n0:])
    rest = t_f - signal.lfilter(*hp, x @ kbi)
    vr = signal.lfilter(*hp, np.where(v_f < 0, 0.0, v_f))
    r_d = signal.lfilter(*aa, rest)[n0::down]
    v_d = signal.lfilter(*aa, vr)[n0::down]
    hankel = np.stack([np.concatenate((np.zeros(k), v_d[:v_d.size - k])) for k in range(first, last + 1)], -1)[last:]
    irf = np.linalg.lstsq(hankel, r_d[last:], rcond=None)[0]
    return JointImpedance(K=sign * float(kbi[0]), B=sign * float(kbi[1]), I=sign * float(kbi[2]),
                          G=sign * float(np.sum(irf)), irf=sign * irf,
                          lags_s=np.arange(first, last + 1) * dt * down)


# ---------------------------------------------------------------------------- support


def _series(series: Any) -> tuple[np.ndarray, np.ndarray]:
    """The times (ms) and the values of a :class:`~pyremoto.Series`, of a pair ``(times_ms, values)``
    or of a :class:`neo.AnalogSignal` of one channel (``signal[:, i]`` of one of several; issue #134)."""
    if hasattr(series, "times_ms") and hasattr(series, "values"):
        times, values = series.times_ms, series.values
    elif hasattr(series, "times") and hasattr(series, "magnitude") and hasattr(series, "sampling_rate"):
        values = np.asarray(series.magnitude, dtype=float)
        if values.ndim == 2:
            if values.shape[1] != 1:
                raise ValueError(f"a signal of {values.shape[1]} channels: measure one, signal[:, i]")
            values = values[:, 0]
        times = np.asarray(series.times.rescale("ms").magnitude, dtype=float)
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
