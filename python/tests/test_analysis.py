"""The measures computed in Python: the processing of the experiment and the discharge of each unit."""

from __future__ import annotations

import math

import numpy as np
import pytest

from pyremoto import discharge_statistics, power_law, steady
from pyremoto.analysis import detrend, envelope, lowpass

STEP_MS = 0.05  # the step of the engine: 20 kHz


def _times(duration_ms):
    return np.arange(0, duration_ms + STEP_MS / 2, STEP_MS)


def _gain(freq_hz, cutoff_hz, order=4):
    t = _times(4000)
    out = lowpass(np.sin(2 * np.pi * freq_hz * t / 1000), cutoff_hz, step_ms=STEP_MS, order=order)
    middle = (t > 1000) & (t < 3000)
    return float(np.ptp(out[middle]) / 2)


# ---------------------------------------------------------------------------- the filter


def test_the_filter_passes_what_is_below_the_cutoff_and_halves_what_is_on_it():
    assert _gain(2, 25) == pytest.approx(1.0, abs=1e-3)
    # forwards and backwards: the gain of the Butterworth filter squared, 1/2 at the cutoff
    assert _gain(25, 25) == pytest.approx(0.5, abs=2e-3)
    assert _gain(100, 25) < 1e-4
    # a filter of half the order, run twice, is the other reading of "4th order": less steep
    assert _gain(50, 25, order=2) > 10 * _gain(50, 25, order=4)


def test_the_filter_does_not_delay_the_signal():
    t = _times(3000)
    bump = np.exp(-0.5 * ((t - 1500) / 40) ** 2)
    out = lowpass(bump, 25, step_ms=STEP_MS)
    assert t[np.argmax(out)] == pytest.approx(1500, abs=STEP_MS)


def test_a_bad_filter_is_refused():
    x = np.zeros(1000)
    for bad in ({"cutoff_hz": 0}, {"cutoff_hz": 10_000}, {"cutoff_hz": 25, "order": 0}):
        with pytest.raises(ValueError):
            lowpass(x, step_ms=STEP_MS, **bad)
    with pytest.raises(ValueError, match="too short"):
        lowpass(np.zeros(10), 25, step_ms=STEP_MS)


def test_detrending_takes_the_line_and_leaves_the_rest():
    t = _times(1000)
    wave = np.sin(2 * np.pi * 7 * t / 1000)
    left = detrend(t, 3.0 + 0.002 * t + wave)
    assert np.allclose(left, wave - np.polyval(np.polyfit(t, wave, 1), t), atol=1e-9)
    assert abs(left.mean()) < 1e-9


# ---------------------------------------------------------------------------- the steady measures


def test_the_fluctuation_of_a_force_does_not_count_its_drift():
    t = _times(5000)
    # a torque of 80 N·m that drifts 2 N·m over the window, with a 10 Hz fluctuation of 0.5 N·m
    # and a 400 Hz ripple the 25 Hz filter removes
    slow = 0.5 * np.sin(2 * np.pi * 10 * t / 1000)
    torque = 80 + 2.0 * (t - 2000) / 3000 + slow + 0.3 * np.sin(2 * np.pi * 400 * t / 1000)
    found = steady((t, torque), 2000, 5000)
    assert found.samples == 60_001
    assert found.mean == pytest.approx(81.0, abs=0.01)
    assert found.sd == pytest.approx(0.5 / math.sqrt(2), rel=0.01)
    assert found.cv == pytest.approx(found.sd / found.mean)
    # N·m per second; the line fitted to a sine is not flat, hence the tolerance
    assert found.slope == pytest.approx(2.0 / 3.0, abs=0.02)
    # with the drift left in, and with the ripple left in, the standard deviation is larger
    assert steady((t, torque), 2000, 5000, remove_trend=False).sd > 1.5 * found.sd
    assert steady((t, torque), 2000, 5000, cutoff_hz=None).sd == pytest.approx(
        math.sqrt(0.5 ** 2 / 2 + 0.3 ** 2 / 2), rel=0.01)


def test_a_negative_torque_has_a_positive_coefficient_of_variation():
    t = _times(3000)
    found = steady((t, -50 + np.sin(2 * np.pi * 5 * t / 1000)), 1000, 2000)
    assert found.mean == pytest.approx(-50, abs=0.01) and found.cv == pytest.approx(found.sd / 50)


def test_the_envelope_of_an_emg_follows_its_amplitude():
    t = _times(4000)
    amplitude = np.where(t < 2000, 1.0, 3.0)
    emg = amplitude * np.sin(2 * np.pi * 120 * t / 1000)
    low = steady((t, emg), 500, 1500, cutoff_hz=5, rectify=True, remove_trend=False)
    high = steady((t, emg), 2500, 3500, cutoff_hz=5, rectify=True, remove_trend=False)
    # the mean of |sin| is 2/π
    assert low.mean == pytest.approx(2 / math.pi, rel=0.01)
    assert high.mean == pytest.approx(3 * 2 / math.pi, rel=0.01)
    assert np.allclose(envelope(emg, step_ms=STEP_MS)[(t > 500) & (t < 1500)], 2 / math.pi, rtol=0.02)


def test_a_window_outside_the_series_is_refused():
    t = _times(1000)
    with pytest.raises(ValueError, match="has 0 samples"):
        steady((t, np.ones_like(t)), 2000, 3000)
    with pytest.raises(ValueError, match="backwards"):
        steady((t, np.ones_like(t)), 500, 500)


# ---------------------------------------------------------------------------- the discharge


def test_the_statistics_of_each_unit():
    regular = np.arange(100.0, 1100.0, 100.0)                  # 10 Hz, no variation
    alternating = np.cumsum([100, 50, 150, 50, 150, 50, 150])  # intervals 50 and 150
    found = discharge_statistics([regular, alternating, [], [10.0, 20.0, 30.0]])
    assert list(found.spikes) == [10, 7, 0, 3] and list(found.intervals) == [9, 6, 0, 2]
    assert list(found.active) == [True, True, False, True]
    assert list(found.measured) == [True, True, False, False]
    assert found.rate_hz[0] == pytest.approx(10.0) and found.isi_cv[0] == pytest.approx(0.0)
    assert found.cv2[0] == pytest.approx(0.0)
    assert found.rate_hz[1] == pytest.approx(10.0)
    assert found.isi_cv[1] == pytest.approx(np.std([50, 150] * 3, ddof=1) / 100)
    assert found.cv2[1] == pytest.approx(1.0)                  # 2·100/200 for every pair
    # a silent unit and one with two intervals are not measured: nan, never zero
    assert all(math.isnan(v) for v in (found.rate_hz[2], found.rate_hz[3], found.cv2[3]))
    summary = found.summary()
    assert (summary["units"], summary["active"], summary["measured"]) == (4, 3, 2)
    assert summary["rate_hz_mean"] == pytest.approx(10.0) and summary["cv2_median"] == pytest.approx(0.5)


def test_the_window_and_the_pause():
    train = np.array([0.0, 100, 200, 300, 400, 1400, 1500, 1600, 1700, 1800])
    whole = discharge_statistics([train])
    assert whole.intervals[0] == 9 and whole.rate_hz[0] == pytest.approx(1000 / 200)
    # the gap of 1 s is a pause: left out, with the pairs it would make
    steady_firing = discharge_statistics([train], max_isi_ms=300)
    assert steady_firing.intervals[0] == 8 and steady_firing.rate_hz[0] == pytest.approx(10.0)
    assert steady_firing.cv2[0] == pytest.approx(0.0)
    # the window is open at its start and closed at its end, as in the runner
    assert discharge_statistics([train], 100, 400).spikes[0] == 3
    with pytest.raises(ValueError):
        discharge_statistics([train], max_isi_ms=0)


# ---------------------------------------------------------------------------- across levels


def test_the_slope_of_a_power_law_and_its_interval():
    x = np.array([10, 20, 30, 40, 50, 60, 70, 80.0])
    exact = power_law(x, 0.02 * x ** 0.8)
    assert exact.slope == pytest.approx(0.8) and exact.intercept == pytest.approx(math.log10(0.02))
    assert exact.high - exact.low < 1e-9 and exact.r == pytest.approx(1.0) and exact.points == 8
    assert np.allclose(exact(x), 0.02 * x ** 0.8)

    noise = np.array([1.08, 0.93, 1.05, 0.9, 1.1, 0.97, 1.02, 0.95])
    fit = power_law(x, 0.02 * x ** 0.8 * noise)
    assert fit.low < 0.8 < fit.high and fit.low < fit.slope < fit.high
    # the interval is the one of the slope of a simple regression, with n − 2 degrees of freedom
    lx, ly = np.log10(x), np.log10(0.02 * x ** 0.8 * noise)
    slope, intercept = np.polyfit(lx, ly, 1)
    residual = ly - (slope * lx + intercept)
    se = math.sqrt(residual @ residual / 6 / ((lx - lx.mean()) @ (lx - lx.mean())))
    assert fit.slope == pytest.approx(slope) and fit.high - fit.slope == pytest.approx(2.4469 * se, rel=1e-4)
    assert power_law(x, 0.02 * x ** 0.8 * noise, confidence=0.5).high < fit.high


def test_points_that_have_no_logarithm_are_left_out():
    fit = power_law([0, 10, 20, 40, 80], [1, 1, 2, 4, math.nan])
    assert fit.points == 3 and fit.slope == pytest.approx(1.0)
    with pytest.raises(ValueError, match="three positive points"):
        power_law([1, 2, -3], [1, 2, 3])
