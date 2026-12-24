"""The measures computed in Python: the processing of the experiment and the discharge of each unit."""

from __future__ import annotations

import math

import numpy as np
import pytest

from pyremoto import (DE_FREITAS_NOTCHES_HZ, Spectrum, Trapezoid, cumulative_coherence, delta_f, discharge_statistics,
                      emg_periodogram, emg_spectrum, evoked_response, population_synchrony, power_law, recruitment,
                      steady, trapezoid_phases, two_point_conduction)
from pyremoto import analysis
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


# ---------------------------------------------------------------------------- the spectrum


def _tones(powers, duration_ms=12000, seed=1):
    """A sum of sines, each with the power given and a random phase."""
    t = _times(duration_ms)
    rng = np.random.default_rng(seed)
    v = np.zeros_like(t)
    for f, power in powers.items():
        v += np.sqrt(2 * power) * np.sin(2 * np.pi * f * t / 1000 + rng.uniform(0, 2 * np.pi))
    return t, v


def test_the_definitions_of_the_mean_and_the_median_frequency():
    # density 3 at each hertz from 50 to 99 and 1 from 100 to 300: 150 and 201 of power
    f = np.arange(0.0, 501.0)
    p = np.where((f >= 50) & (f < 100), 3.0, np.where((f >= 100) & (f <= 300), 1.0, 0.0))
    sp = Spectrum(f, p, 1.0, 1)
    assert sp.mean_frequency() == pytest.approx(float(f @ p / p.sum()))
    # half of the power, 175.5, is the 150 up to 99 Hz and 25.5 more: each hertz holds its power
    # from the one before it, so the half falls at 99 + 25.5
    assert sp.median_frequency() == pytest.approx(124.5)
    # within a band, only that band counts
    assert sp.mean_frequency((100, 300)) == pytest.approx(200)
    # 201 hertz of power 1, from 100 to 300: the half, 100.5, falls at 99 + 100.5
    assert sp.median_frequency((100, 300)) == pytest.approx(199.5)
    # centred, as medfreq of MATLAB: each hertz holds its power from half a hertz below it to half a
    # hertz above, so the 150 reach 99.5 Hz and the 25.5 more fall at 99.5 + 25.5
    assert sp.median_frequency(centred=True) == pytest.approx(125.0)
    # and the band cuts half a hertz at each end: 200 of power from 100 to 300, the half at
    # 100 + 100
    assert sp.median_frequency((100, 300), centred=True) == pytest.approx(200.0)
    assert sp.median_frequency((100.25, 300), centred=True) == pytest.approx(200.125)


def test_the_mean_and_the_median_frequency_of_a_signal_of_known_spectrum():
    # 3.5 of power at 60 Hz and 1 at each of 100, 140, 180, 220 and 260 Hz: 8.5 in all, so the
    # half, 4.25, falls inside the tone of 100 Hz, and the mean is (60·3.5 + 900) / 8.5
    powers = {60: 3.5, 100: 1.0, 140: 1.0, 180: 1.0, 220: 1.0, 260: 1.0}
    t, v = _tones(powers)
    sp = emg_spectrum((t, v), 4000, 10000, bandpass_hz=None)
    assert sp.mean_frequency() == pytest.approx((60 * 3.5 + 900) / 8.5, abs=0.1)
    assert sp.median_frequency() == pytest.approx(100, abs=1)
    assert float(sp.power.sum()) * sp.resolution_hz == pytest.approx(8.5, rel=0.02)


def test_the_mean_frequency_weighs_each_tone_by_its_power():
    t = _times(10000)
    v = np.sin(2 * np.pi * 50 * t / 1000) + 2 * np.sin(2 * np.pi * 150 * t / 1000)
    sp = emg_spectrum((t, v), 4000, 10000, bandpass_hz=None)
    # powers 1/2 and 2: (50·0.5 + 150·2) / 2.5
    assert sp.mean_frequency() == pytest.approx(130, abs=0.5)
    # the integral of the density is the power of the series
    assert float(sp.power.sum()) * sp.resolution_hz == pytest.approx(2.5, rel=0.02)


def test_the_estimate_of_the_study_one_hertz_and_segments_of_one_second_half_shared():
    t = _times(12000)
    v = np.sin(2 * np.pi * 120 * t / 1000)
    sp = emg_spectrum((t, v), 4000, 10000)
    assert sp.resolution_hz == pytest.approx(1.0)
    assert np.diff(sp.frequency_hz) == pytest.approx(np.ones(sp.frequency_hz.size - 1))
    # 6 s in segments of 1 s that start every 0.5 s
    assert sp.segments == 11
    assert sp.frequency_hz[np.argmax(sp.power)] == pytest.approx(120)


def test_the_band_pass_takes_out_what_is_slow_before_the_spectrum():
    t = _times(12000)
    v = np.sin(2 * np.pi * 100 * t / 1000) + 3 * np.sin(2 * np.pi * 2 * t / 1000)
    filtered = emg_spectrum((t, v), 4000, 10000).mean_frequency()
    raw = emg_spectrum((t, v), 4000, 10000, bandpass_hz=None).mean_frequency()
    assert filtered == pytest.approx(100, abs=3)
    assert raw < 50


def test_the_periodogram_is_one_segment_the_whole_window():
    t = _times(12000)
    v = np.sin(2 * np.pi * 120 * t / 1000)
    sp = emg_periodogram((t, v), 2000, 12000)
    # 10 s at 20 kHz, both ends included: 200001 samples
    assert sp.segments == 1
    assert sp.resolution_hz == pytest.approx(20000 / 200001)
    assert sp.frequency_hz[np.argmax(sp.power)] == pytest.approx(120, abs=sp.resolution_hz)
    # the integral of the density is the power of the series, 1/2, with the window or without it
    assert float(sp.power.sum()) * sp.resolution_hz == pytest.approx(0.5, rel=0.01)
    box = emg_periodogram((t, v), 2000, 12000, window="boxcar")
    assert float(box.power.sum()) * box.resolution_hz == pytest.approx(0.5, rel=0.01)


def test_the_periodogram_band_pass_takes_out_what_is_below_20_and_above_1000_hz():
    t = _times(6000)
    v = np.sin(2 * np.pi * 150 * t / 1000) + 3 * np.sin(2 * np.pi * 5 * t / 1000) + 3 * np.sin(2 * np.pi * 3000 * t / 1000)
    filtered = emg_periodogram((t, v), 1000, 5000)
    raw = emg_periodogram((t, v), 1000, 5000, bandpass_hz=None)
    assert filtered.mean_frequency() == pytest.approx(150, abs=2)
    assert raw.mean_frequency() > 1000
    assert filtered.median_frequency((20, 1000), centred=True) == pytest.approx(150, abs=0.5)


def test_the_notches_take_out_the_mains_and_its_harmonics():
    t = _times(6000)
    v = np.sin(2 * np.pi * 60 * t / 1000) + np.sin(2 * np.pi * 180 * t / 1000) + np.sin(2 * np.pi * 250 * t / 1000)
    sp = emg_periodogram((t, v), 1000, 5000, notch_hz=DE_FREITAS_NOTCHES_HZ)
    assert DE_FREITAS_NOTCHES_HZ == (60, 180, 300, 420, 540, 660, 780, 900)
    # only the tone of 250 Hz stays, less the 2 or 3 % that the notches of 180 and 300 Hz take of it
    assert sp.mean_frequency() == pytest.approx(250, abs=1)
    assert float(sp.power.sum()) * sp.resolution_hz == pytest.approx(0.49, abs=0.01)
    without = emg_periodogram((t, v), 1000, 5000)
    assert float(without.power.sum()) * without.resolution_hz == pytest.approx(1.5, rel=0.02)


def test_the_periodogram_refuses_a_bad_notch_or_an_empty_window():
    t = _times(3000)
    v = np.sin(2 * np.pi * 100 * t / 1000)
    with pytest.raises(ValueError, match="notch"):
        emg_periodogram((t, v), 0, 3000, notch_hz=(15000,))
    with pytest.raises(ValueError, match="quality"):
        emg_periodogram((t, v), 0, 3000, notch_hz=(60,), notch_quality=0)
    with pytest.raises(ValueError, match="fewer than two"):
        emg_periodogram((t, v), 1000.01, 1000.02)
    with pytest.raises(ValueError, match="band-pass"):
        emg_periodogram((t, v), 0, 3000, bandpass_hz=(20, 12000))


def test_a_window_shorter_than_a_segment_or_a_bad_band_is_refused():
    t = _times(3000)
    v = np.sin(2 * np.pi * 100 * t / 1000)
    with pytest.raises(ValueError, match="fewer than"):
        emg_spectrum((t, v), 1000, 1500)
    with pytest.raises(ValueError, match="band-pass"):
        emg_spectrum((t, v), 0, 3000, bandpass_hz=(10, 20000))
    sp = emg_spectrum((t, v), 0, 3000)
    with pytest.raises(ValueError, match="no frequency"):
        sp.mean_frequency((20000, 30000))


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


# ---------------------------------------------------------------------------- recruitment

# a trapezoid of 30 (% of the maximal force): rest to 1 s, a ramp of 10 %/s to 4 s, a plateau to
# 14 s, a ramp down to 17 s and rest to 20 s, one sample per millisecond
_KNOTS = ([0, 1000, 4000, 14000, 17000, 20000], [0, 0, 30, 30, 0, 0])
_FORCE_T = np.arange(0.0, 20001.0)
_FORCE = (_FORCE_T, np.interp(_FORCE_T, *_KNOTS))
_PHASES = Trapezoid((1000, 4000), (4000, 14000), (14000, 17000), 30.0)


def _proportional_ramp(first_ms, a, b):
    """Spikes on the ramp up from ``first_ms`` whose instantaneous rate is exactly ``a + b·F`` at the
    middle of each interval, F the force of the ramp (0.01 per ms from 1 s): each interval solves
    ``1000/Δ = a + b·c·(u + Δ/2)`` with ``u`` the time from the start of the ramp."""
    c = 0.01
    t = [float(first_ms)]
    while True:
        k = a + b * c * (t[-1] - 1000)
        step = (-k + math.sqrt(k * k + 2000 * b * c)) / (b * c)
        if t[-1] + step > 4000:
            return np.array(t)
        t.append(t[-1] + step)


def test_the_phases_of_a_trapezoid():
    phases = trapezoid_phases(_FORCE)
    # 98 % of 30 is reached 60 ms before the end of the ramp up, and 2 % 60 ms after its start
    assert phases.rise == pytest.approx((1060, 3940), abs=1)
    assert phases.plateau == pytest.approx((3940, 14060), abs=1)
    assert phases.fall == pytest.approx((14060, 16940), abs=1)
    assert phases.level == pytest.approx(30, abs=0.01)
    exact = trapezoid_phases(_FORCE, low=0, high=1)
    assert (exact.rise, exact.plateau, exact.fall, exact.level) == ((1000, 4000), (4000, 14000), (14000, 17000), 30)


def test_the_recruitment_of_each_unit():
    ramp = _proportional_ramp(1600, 5, 0.5)                    # recruited at 6 %, at 5 + 0.5·F spikes/s
    proportional = np.concatenate([ramp, np.arange(16600, 4000, -50)[::-1]])   # then 20/s, until 4 % down
    on_the_plateau = np.arange(5000.0, 15001.0, 100)           # first fires on the plateau, 10/s, to 20 % down
    paused = np.array([2000.0, 2100, 2200, 2700, 2800, 2900])  # from 10 %, a pause of 500 ms, quiet from 2.9 s
    found = recruitment([proportional, on_the_plateau, [], paused], _FORCE, _PHASES, max_isi_ms=300)

    assert found.recruitment[0] == pytest.approx(6.0) and found.derecruitment[0] == pytest.approx(4.0)
    assert found.rate_slope[0] == pytest.approx(0.5, rel=1e-6)
    assert found.recruitment_rate_hz[0] == pytest.approx(1000 / np.mean(np.diff(ramp[:4])))
    assert found.plateau_rate_hz[0] == pytest.approx(20.0)
    # recruited on the plateau: no threshold on the way up, one on the way down
    assert found.on_plateau.tolist() == [False, True, False, False]
    assert math.isnan(found.recruitment[1]) and found.derecruitment[1] == pytest.approx(20.0)
    assert found.plateau_rate_hz[1] == pytest.approx(10.0)
    assert math.isnan(found.recruitment_rate_hz[1]) and math.isnan(found.rate_slope[1])
    # a silent unit is not measured: nan, never zero
    for quantity in ("recruitment", "derecruitment", "recruitment_rate_hz", "plateau_rate_hz", "rate_slope"):
        assert math.isnan(getattr(found, quantity)[2]), quantity
    # the pause is not a rate: no rate at recruitment, and the four intervals of 100 ms make a flat slope
    assert found.recruitment[3] == pytest.approx(10.0)
    assert math.isnan(found.recruitment_rate_hz[3]) and found.rate_slope[3] == pytest.approx(0.0)
    assert math.isnan(found.derecruitment[3]) and math.isnan(found.plateau_rate_hz[3])
    assert found.recruited.tolist() == [True, False, False, True]
    # with no longest interval, the pause counts
    assert recruitment([paused], _FORCE, _PHASES).recruitment_rate_hz[0] == pytest.approx(1000 / (700 / 3))


def test_the_plateau_rate_against_the_threshold_and_the_summary():
    thresholds = [2.0, 6.0, 10.0, 14.0, 18.0]
    trains = []
    for th in thresholds:
        isi = 1000 / (30 - 0.5 * th)                              # the later the unit, the slower on the plateau
        trains.append(np.concatenate([np.arange(1000 + 100 * th, 4000, 100), np.arange(4000 + isi, 14000, isi)]))
    summary = recruitment(trains, _FORCE, _PHASES).summary()
    assert (summary["units"], summary["recruited"], summary["recruited_on_plateau"]) == (5, 5, 0)
    assert [summary["recruitment_" + q] for q in ("min", "q1", "median", "q3", "max")] == pytest.approx(thresholds)
    assert summary["recruitment_mean"] == pytest.approx(10.0)
    assert summary["recruitment_sd"] == pytest.approx(np.std(thresholds, ddof=1))
    assert summary["recruitment_rate_hz_median"] == pytest.approx(10.0)
    assert summary["plateau_rate_slope"] == pytest.approx(-0.5)
    assert summary["plateau_rate_intercept"] == pytest.approx(30.0)
    assert summary["plateau_rate_r"] == pytest.approx(-1.0) and summary["plateau_rate_units"] == 5
    assert summary["rate_slope_median"] == pytest.approx(0.0, abs=1e-9)   # 10/s all the way up
    assert math.isnan(summary["derecruitment_median"])                    # all stop before the ramp down


def test_what_recruitment_cannot_measure_is_refused():
    with pytest.raises(ValueError, match="follow one another"):
        Trapezoid((1000, 4000), (3000, 14000), (14000, 17000), 30.0)
    with pytest.raises(ValueError, match="one interval"):
        recruitment([[]], _FORCE, _PHASES, intervals=0)
    with pytest.raises(ValueError, match="cover the trapezoid"):
        recruitment([[]], (_FORCE_T[:10000], _FORCE[1][:10000]), _PHASES)
    with pytest.raises(ValueError, match="start and end near zero"):
        trapezoid_phases((_FORCE_T[:15000], _FORCE[1][:15000]))    # it does not come back down
    with pytest.raises(ValueError, match="no positive value"):
        trapezoid_phases((_FORCE_T, np.zeros_like(_FORCE_T)))


# ---------------------------------------------------------------------------- delta F


def _oscillator(rate_hz, from_ms, to_ms, step_ms=0.5):
    """The spikes (ms) of an integrate-and-fire oscillator whose rate is ``rate_hz(t)``: the phase
    grows by the rate times the step and a spike resets it by one. With a step of 0.5 ms and a whole
    start the instants are exact in floating point."""
    phase, t, out = 0.0, float(from_ms), []
    while t < to_ms:
        phase += rate_hz(t) * step_ms / 1000.0
        if phase >= 1.0:
            out.append(t)
            phase -= 1.0
        t += step_ms
    return np.array(out)


def _drive(t_ms):
    """A triangle: 0 to 1 in 10 s and back in 10 s."""
    t = t_ms / 1000.0
    return t / 10 if t <= 10 else max(0.0, (20 - t) / 10)


def _control_rate(t_ms):
    return 8 + 12 * _drive(t_ms)                       # 8 to 20 spikes/s with the drive


def _test_rate(t_ms):
    return 6 + 10 * max(0.0, _drive(t_ms) - 0.2)


_CONTROL = _oscillator(_control_rate, 0, 19900)
# recruited with the drive at 0.4 (4 s) and derecruited at 0.2 (18 s): ΔF = 12 × 0.2 = 2.4 spikes/s
_HYSTERESIS = _oscillator(_test_rate, 4000, 18000)
# recruited and derecruited at 0.4 (4 s and 16 s): ΔF = 0
_NONE = _oscillator(_test_rate, 4000, 16000)


@pytest.mark.parametrize("smoothing, hysteresis, none, initial, peak", [
    # the numbers of an independent implementation of the same recipe in pure Python; the polynomial
    # rounds the triangle of the control unit, 1.2 spikes/s above it at recruitment and 1.3 below it
    # at the peak
    ("polynomial", 2.747815556, -0.122826882, 9.158886637, 18.714804837),
    ("hanning", 2.439817650, -0.091096948, 8.482516247, 19.644837928),
])
def test_delta_f_of_a_pair_of_known_hysteresis(smoothing, hysteresis, none, initial, peak):
    found = delta_f([_CONTROL, _HYSTERESIS], smoothing=smoothing)
    assert found.pairs.tolist() == [0, 1]
    assert math.isnan(found.delta_f[0])                  # the control has no earlier unit
    assert found.delta_f[1] == pytest.approx(hysteresis, abs=1e-6)
    assert found.delta_f[1] == pytest.approx(2.4, abs=0.4)
    assert found.pair_delta_f[1, 0] == found.delta_f[1] and found.pair_r[1, 0] > 0.98
    assert found.recruitment_ms.tolist() == [_CONTROL[0], _HYSTERESIS[0]]
    assert found.derecruitment_ms.tolist() == [_CONTROL[-1], _HYSTERESIS[-1]]
    assert found.recruitment_rate_hz[0] == pytest.approx(initial, abs=1e-6)
    assert found.peak_rate_hz[0] == pytest.approx(peak, abs=1e-6)
    flat = delta_f([_CONTROL, _NONE], smoothing=smoothing)
    assert flat.delta_f[1] == pytest.approx(none, abs=1e-6)
    assert abs(flat.delta_f[1]) < 0.4


def test_delta_f_with_the_support_vector_regression():
    found = delta_f([_CONTROL, _HYSTERESIS], smoothing="svr")
    # the triangle goes from 8 to 20 spikes/s. The regression leaves alone the distances below its margin, 1/11 of the
    # interquartile range of the rates (about 0.5 spikes/s here), and its kernel rounds the ends and the peak
    assert found.delta_f[1] == pytest.approx(2.4, abs=0.4)
    assert found.recruitment_rate_hz[0] == pytest.approx(8, abs=1.0)
    assert found.peak_rate_hz[0] == pytest.approx(20, abs=1.1)
    assert abs(delta_f([_CONTROL, _NONE], smoothing="svr").delta_f[1]) < 0.4


@pytest.mark.parametrize("count, spread", [(9, 0.1), (60, 0.02), (60, 0.2), (250, 0.1)])
def test_the_support_vector_regression_is_the_optimum(count, spread):
    """The conditions that only the solution meets: the points inside the margin have no weight, those on it have a weight
    below the limit, those outside it have the limit, each with the sign of its side, and the weights add up to zero."""
    noise = np.random.default_rng(count)
    when = np.cumsum(noise.uniform(0.05, 0.12, count))
    rate = 10 + 5 * np.sin(when / 3) + spread * 10 * noise.standard_normal(count)
    limit = np.linspace(100, 900, count)
    margin = 0.25
    kernel = analysis._gaussian(when, when)
    weight, bias = analysis._svr_fit(kernel, rate, limit, margin)
    distance = rate - (kernel @ weight + bias)
    assert abs(weight.sum()) < 1e-5
    assert np.all(np.abs(weight) <= limit * (1 + 1e-9))
    inside, full = weight == 0, np.abs(weight) > limit * (1 - 1e-6)
    on_it = ~inside & ~full
    assert np.all(np.abs(distance[inside]) <= margin + 1e-5)
    assert np.allclose(np.abs(distance[on_it]), margin, atol=1e-5)
    assert np.all(np.abs(distance[full]) >= margin - 1e-5)
    assert np.array_equal(np.sign(distance[~inside]), np.sign(weight[~inside]))


def test_the_support_vector_regression_near_a_singular_system(monkeypatch):
    # close to the solution the system can be singular to the rounding of the numbers: what was reached is kept
    when, rate = 0.1 * np.arange(1, 41), 10 + np.sin(np.arange(40))
    whole = analysis._svr_rate(when, rate)(np.array([2000.0]))
    solve, calls = np.linalg.solve, []

    def until(last):
        def limited(*args):
            calls.append(1)
            if len(calls) > last:
                raise np.linalg.LinAlgError("Singular matrix")
            return solve(*args)
        calls.clear()
        monkeypatch.setattr(np.linalg, "solve", limited)

    until(1000)
    analysis._svr_rate(when, rate)
    until(len(calls) - 2)
    assert analysis._svr_rate(when, rate)(np.array([2000.0])) == pytest.approx(whole, abs=5e-3)
    until(4)
    with pytest.raises(RuntimeError, match="did not converge"):
        analysis._svr_rate(when, rate)


@pytest.mark.parametrize("rate", [np.full(200, 4.0), np.where(np.arange(200) % 7 == 0, 5.0, 4.0),
                                  4 + 1e-6 * np.arange(200)])
def test_the_support_vector_regression_of_a_steady_unit(rate):
    # no spread between the quartiles leaves a margin of zero
    curve = analysis._svr_rate(0.25 * np.arange(1, 201), rate)
    assert curve(np.array([10e3, 25e3, 40e3])) == pytest.approx([4, 4, 4], abs=0.02)


def test_the_limits_of_the_time_that_a_unit_fires():
    # the test unit fires from 4 to 18 s, and the control until 19.9 s
    def pairs(**limits):
        return delta_f([_CONTROL, _HYSTERESIS], **limits).pairs.tolist()

    assert pairs(min_end_lag_ms=1500) == [0, 1]
    assert pairs(min_end_lag_ms=2500) == [0, 0]
    assert pairs(min_duration_ms=13000) == [0, 1]
    assert pairs(min_duration_ms=14500) == [0, 0]
    with pytest.raises(ValueError, match="not negative"):
        pairs(min_end_lag_ms=-1)


def test_the_pairs_that_delta_f_does_not_take():
    early = _oscillator(_test_rate, 500, 18000)        # recruited 0.5 s after the control
    assert delta_f([_CONTROL, early]).pairs.tolist() == [0, 0]
    assert delta_f([_CONTROL, early], min_lag_ms=400).pairs.tolist() == [0, 1]
    saturated = _oscillator(lambda t: min(_control_rate(t), _control_rate(3000)), 0, 19900)
    assert delta_f([saturated, _HYSTERESIS]).pairs.tolist() == [0, 0]
    stops_first = _oscillator(_control_rate, 0, 17000)
    assert delta_f([stops_first, _HYSTERESIS]).pairs.tolist() == [0, 0]
    # a control whose rate does not follow the test unit
    opposite = _oscillator(lambda t: 20 - 12 * _drive(t) if t >= 10000 else 8 + 12 * _drive(t), 0, 19900)
    assert delta_f([opposite, _HYSTERESIS]).pairs.tolist() == [0, 0]
    # too few spikes in the window: no smoothed rate, nan
    short = delta_f([_CONTROL, _HYSTERESIS], 0, 4400)
    assert math.isnan(short.recruitment_ms[1]) and short.pairs.tolist() == [0, 0]
    # the order of the trains does not matter, and a repeated spike counts once
    swapped = delta_f([_HYSTERESIS, np.concatenate([_CONTROL, _CONTROL[:5]]), []])
    assert swapped.pairs.tolist() == [1, 0, 0]
    assert swapped.delta_f[0] == pytest.approx(delta_f([_CONTROL, _HYSTERESIS]).delta_f[1], abs=1e-12)
    assert math.isnan(swapped.recruitment_ms[2])


def test_the_summary_of_delta_f():
    summary = delta_f([_CONTROL, _HYSTERESIS, _NONE, []]).summary()
    assert (summary["units"], summary["smoothed"], summary["tested"], summary["pairs"]) == (4, 3, 2, 2)
    assert summary["delta_f_min"] == pytest.approx(-0.122826882, abs=1e-6)
    assert summary["delta_f_max"] == pytest.approx(2.747815556, abs=1e-6)
    assert summary["delta_f_median"] == pytest.approx((2.747815556 - 0.122826882) / 2, abs=1e-6)
    empty = delta_f([[], [1.0, 2.0]]).summary()
    assert empty["tested"] == 0 and math.isnan(empty["delta_f_median"]) and math.isnan(empty["peak_rate_hz_median"])


def test_what_delta_f_cannot_measure_is_refused():
    with pytest.raises(ValueError, match="smoothing"):
        delta_f([_CONTROL], smoothing="spline")
    with pytest.raises(ValueError, match="needs 7 spikes"):
        delta_f([_CONTROL], min_spikes=6)
    with pytest.raises(ValueError, match="positive"):
        delta_f([_CONTROL], step_ms=0)


# ---------------------------------------------------------------------------- across levels


# ---------------------------------------------------------------------------- synchrony


def _trains(seed, units=50, duration_ms=60000, rate_hz=10, cv=0.15, common_hz=0.0, share=0.0):
    """Independent, nearly regular trains; with ``common_hz``, each unit also takes each spike of a
    common Poisson train with the probability ``share``, at the same instant for all that take it."""
    rng = np.random.default_rng(seed)
    common = np.cumsum(rng.exponential(1000 / common_hz, int(duration_ms * common_hz / 500) + 10)) if common_hz else np.array([])
    common = common[common < duration_ms]
    trains = []
    for _ in range(units):
        mean_isi = 1000 / rate_hz
        isi = np.clip(rng.normal(mean_isi, cv * mean_isi, int(duration_ms / mean_isi * 2) + 10), 5, None)
        t = rng.uniform(0, mean_isi) + np.cumsum(isi)
        t = t[t < duration_ms]
        trains.append(np.sort(np.concatenate([t, common[rng.random(common.size) < share]])))
    return trains


def test_the_population_synchrony_index_counts_as_yao_et_al():
    # bins of 1 ms from 0 to 10: three spikes in the first, one in the third and one in the sixth
    s = population_synchrony([[0.5, 2.5], [0.6, 5.5], [0.7]], 0, 10)
    assert (s.units, s.spikes, s.bins) == (3, 5, 10)
    assert list(s.occurrences) == [7, 2, 0, 1]
    # NCI: one bin of three spikes, three pairs; by chance, Poisson of mean 0.5 up to x = 3
    m = 0.5
    by_chance = 10 * sum(math.exp(-m) * m ** x / math.factorial(x) * x * (x - 1) / 2 for x in (2, 3))
    assert s.coincident == 3
    assert s.coincident_by_chance == pytest.approx(by_chance)
    assert s.psi == pytest.approx((3 - by_chance) / by_chance)


def test_independent_units_are_at_the_level_of_chance():
    values = [population_synchrony(_trains(seed), 0, 60000).psi for seed in range(1, 6)]
    # a unit does not fire twice in a bin: about −1/50 below zero, with the spread of the sample
    assert all(-0.05 < v < 0.03 for v in values), values
    assert np.mean(values) < 0


def test_common_spikes_raise_the_index_and_more_of_them_raise_it_more():
    values = [population_synchrony(_trains(1, common_hz=5, share=share), 0, 60000).psi
              for share in (0.0, 0.1, 0.2, 0.4)]
    assert values[1] > 0.2
    assert values == sorted(values)
    assert values[3] > 2 * values[2] > 2 * values[1]


def test_the_window_holds_whole_bins_and_a_bad_window_is_refused():
    s = population_synchrony([[0.2, 9.9, 10.4]], 0, 10.5)
    # ten whole bins: the spike at 10.4 is past them
    assert (s.bins, s.spikes) == (10, 2)
    assert math.isnan(population_synchrony([[]], 0, 10).psi)
    with pytest.raises(ValueError):
        population_synchrony([[1.0]], 0, math.inf)
    with pytest.raises(ValueError):
        population_synchrony([[1.0]], 0, 0.5)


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


# ---------------------------------------------------------------------------- evoked responses


def _evoked():
    """The response of ResponseMeasureTest of the runner: baseline 0.5, latency 2.1 ms, first phase 3.9 ms."""
    times = np.round(np.arange(301) * 0.1, 10)
    response = np.where(times <= 12, 0.0,
                        np.where(times <= 14, -(times - 12),
                                 np.where(times <= 18, -2 + (times - 14),
                                          np.where(times < 20, 2 - (times - 18), 0.0))))
    return times, 0.5 + response


def test_the_latency_and_the_duration_are_those_of_the_runner():
    found = evoked_response(_evoked(), 11, 30, stimulus_ms=10)
    assert found.baseline == pytest.approx(0.5) and found.threshold == pytest.approx(0.1)
    assert found.onset_ms == pytest.approx(12.1) and found.end_ms == pytest.approx(16.0)
    assert found.latency_ms == pytest.approx(2.1) and found.duration_ms == pytest.approx(3.9)
    assert evoked_response(_evoked(), 10, 30).latency_ms == pytest.approx(2.1)   # stimulus at the window start
    assert evoked_response(_evoked(), 0, 30).onset_ms == pytest.approx(12.1)     # no point before it
    assert evoked_response(_evoked(), 11, 30, stimulus_ms=10, fraction=0.5).onset_ms == pytest.approx(13.0)


def test_the_amplitude_and_the_area_are_those_of_the_runner():
    """From the baseline to the peak of the first phase, 2, and its area, 4 less the 0.005 below the threshold."""
    found = evoked_response(_evoked(), 11, 30, stimulus_ms=10)
    assert found.amplitude == pytest.approx(2.0) and found.area == pytest.approx(3.995)
    times, values = _evoked()
    upside_down = evoked_response((times, 1 - values), 11, 30, stimulus_ms=10)   # another montage
    assert upside_down.amplitude == pytest.approx(2.0) and upside_down.area == pytest.approx(3.995)
    # a smooth first phase, a half sine of 3 and 4 ms: the integral from where it reaches 5 % of 3
    t = np.round(np.arange(601) * 0.05, 10)
    sine = np.where((t > 10) & (t < 14), -3 * np.sin(np.pi * (t - 10) / 4), 0.0)
    half = evoked_response((t, sine), 6, 30, stimulus_ms=5)
    start = math.asin(0.05) * 4 / math.pi
    assert half.amplitude == pytest.approx(3.0)
    assert half.area == pytest.approx(12 / math.pi * (math.cos(math.pi * start / 4) + 1), abs=2e-3)


def test_a_response_not_whole_in_the_window_has_no_number():
    assert math.isnan(evoked_response(_evoked(), 13, 30, stimulus_ms=10).latency_ms)   # began before it
    cut = evoked_response(_evoked(), 11, 15.5, stimulus_ms=10)
    assert cut.latency_ms == pytest.approx(2.1) and math.isnan(cut.duration_ms)        # no way back in it
    assert math.isnan(cut.amplitude) and math.isnan(cut.area)
    assert math.isnan(evoked_response(_evoked(), 21, 30, stimulus_ms=10).area)         # no response
    assert math.isnan(evoked_response(_evoked(), 21, 30, stimulus_ms=10).onset_ms)     # no response
    with pytest.raises(ValueError, match="stimulus"):
        evoked_response(_evoked(), 11, 30, stimulus_ms=12)
    with pytest.raises(ValueError, match="no sample"):
        evoked_response(_evoked(), 40, 50)
    with pytest.raises(ValueError, match="fraction"):
        evoked_response(_evoked(), 11, 30, fraction=0)


def test_two_points_give_the_ratios_and_the_velocity_between_them():
    # issue #126: the response of _evoked() at the distal point, and at the proximal one 0.1 m
    # farther, 2 ms later and half as large: 50 m/s, half the amplitude and of the area
    times, values = _evoked()
    distal = evoked_response((times, values), 11, 30, stimulus_ms=10)
    proximal = evoked_response((times, 0.5 + 0.5 * np.interp(times - 2, times, values - 0.5)), 11, 30, stimulus_ms=10)
    found = two_point_conduction(distal, proximal, distance_m=0.1)
    assert found.distance_m == 0.1
    assert found.velocity_m_s == pytest.approx(50.0)
    assert found.amplitude_ratio == pytest.approx(0.5) and found.amplitude_drop == pytest.approx(0.5)
    assert found.area_ratio == pytest.approx(0.5) and found.area_drop == pytest.approx(0.5)
    assert found.duration_ratio == pytest.approx(1.0) and found.duration_increase == pytest.approx(0.0, abs=1e-12)
    same = two_point_conduction(distal, distal, distance_m=0.1)
    assert math.isnan(same.velocity_m_s) and same.amplitude_drop == 0 and same.duration_increase == 0
    for bad in (0, -0.1, True):
        with pytest.raises(ValueError, match="distance_m"):
            two_point_conduction(distal, proximal, distance_m=bad)


# ---------------------------------------------------------------------------- coherence


def _modulated_pool(units, rate_hz, duration_ms, depth, *, signal_seed=0, unit_seed=0):
    """Units firing as Poisson processes whose rate follows one slow signal (0.5-4 Hz), common to all."""
    signal_rng = np.random.default_rng(signal_seed)
    t = np.arange(int(duration_ms)) / 1000.0
    freqs, phases = signal_rng.uniform(0.5, 4.0, 8), signal_rng.uniform(0, 2 * np.pi, 8)
    s = np.sin(2 * np.pi * freqs[:, None] * t[None, :] + phases[:, None]).sum(0)
    rate = np.clip(rate_hz * (1 + depth * s / s.std()), 0, None) / 1000.0
    rng = np.random.default_rng(unit_seed)
    return [np.nonzero(rng.random(t.size) < rate)[0] + 0.5 for _ in range(units)]


def test_cumulative_coherence_of_independent_units_stays_at_chance():
    c = cumulative_coherence(_modulated_pool(40, 10, 60000, 0.0), 0, 60000, draws=20)
    assert (c.segments, c.units, c.active, c.draws) == (60, 20, 40, 20)
    assert c.frequencies_hz[1] == pytest.approx(1.0)
    assert c.confidence_level == pytest.approx(1 - 0.05 ** (1 / 59))
    # the mean of the estimate for independent groups is about 1/L, below the 95 % level of one estimate
    assert 0.5 / 60 < c.mean(1, 5) < c.confidence_level
    assert c.mean(15, 30) < c.confidence_level


def test_cumulative_coherence_grows_with_the_common_input_in_its_band():
    low = [cumulative_coherence(_modulated_pool(40, 10, 60000, d), 0, 60000, draws=20) for d in (0.0, 0.1, 0.3)]
    assert low[0].mean(1, 5) < low[1].mean(1, 5) < low[2].mean(1, 5)
    assert low[2].mean(1, 5) > 5 * low[2].confidence_level
    assert low[0].area(1, 5) < low[1].area(1, 5) < low[2].area(1, 5)
    # the common signal is below 5 Hz: the beta band stays at chance
    assert all(c.mean(15, 30) < c.confidence_level for c in low)


def test_cumulative_coherence_between_two_sets():
    a = _modulated_pool(20, 10, 60000, 0.3, signal_seed=1, unit_seed=1)
    alone = _modulated_pool(20, 10, 60000, 0.3, signal_seed=2, unit_seed=2)
    shared = _modulated_pool(20, 10, 60000, 0.3, signal_seed=1, unit_seed=3)
    apart = cumulative_coherence(a, 0, 60000, other=alone, draws=10)
    together = cumulative_coherence(a, 0, 60000, other=shared, draws=10)
    assert (apart.units, apart.active, apart.active_other) == (20, 20, 20)
    assert apart.mean(1, 5) < apart.confidence_level < together.mean(1, 5)


def test_cumulative_coherence_bias_and_draws():
    trains = _modulated_pool(30, 10, 30000, 0.0)
    plain = cumulative_coherence(trains, 0, 30000, draws=10)
    unbiased = cumulative_coherence(trains, 0, 30000, draws=10, bias_hz=(100, 400))
    # the Fisher z of a coherence magnitude is not centred on zero for independent groups
    assert np.mean(plain.z[1:6]) > 0.8
    assert abs(np.mean(unbiased.z[1:6])) < 0.5
    again = cumulative_coherence(trains, 0, 30000, draws=10)
    assert np.array_equal(plain.coherence, again.coherence)
    other_seed = cumulative_coherence(trains, 0, 30000, draws=10, seed=2)
    assert not np.array_equal(plain.coherence, other_seed.coherence)
    boxcar = cumulative_coherence(trains, 0, 30000, draws=10, taper="boxcar", units=5)
    assert boxcar.units == 5 and boxcar.mean(1, 5) < boxcar.confidence_level
    half = cumulative_coherence(trains, 0, 30000, draws=10, overlap=0.5)
    assert half.segments == 59          # windows of 1 s every 0.5 s in 30 s


def test_cumulative_coherence_refuses_what_it_cannot_measure():
    trains = _modulated_pool(4, 10, 5000, 0.0)
    with pytest.raises(ValueError):
        cumulative_coherence(trains, 0, 1500)               # one window of 1 s
    with pytest.raises(ValueError):
        cumulative_coherence(trains[:1], 0, 5000)           # one active unit
    with pytest.raises(ValueError):
        cumulative_coherence(trains, 0, 5000, units=3)      # two groups of 3 from 4 units
    with pytest.raises(ValueError):
        cumulative_coherence(trains, 0, 5000, taper="hamming")
    with pytest.raises(ValueError):
        cumulative_coherence(trains, 5000, 0)
    with pytest.raises(ValueError):
        cumulative_coherence(trains, 0, 5000, overlap=1.0)
    with pytest.raises(ValueError):
        cumulative_coherence(trains, 0, 5000).mean(600, 700)


# ---------------------------------------------------------------------------- the parallel cascade


def _pulse_step(seconds=40.0, seed=3):
    """A position of ±0.0175 rad held for random lengths, with edges of 40 ms, at 2048 Hz."""
    fs = 2048.0
    rng = np.random.default_rng(seed)
    n = int(seconds * fs)
    levels = np.repeat(rng.choice([-0.0175, 0.0175], 200), rng.integers(200, 1000, 200))[:n]
    k = int(0.04 * fs)
    p = np.convolve(levels, np.ones(k) / k, mode="same")
    v = np.gradient(p, 1 / fs)
    return p, v, np.gradient(v, 1 / fs)


def test_parallel_cascade_finds_the_intrinsic_path_and_no_reflex():
    from pyremoto import parallel_cascade

    p, v, a = _pulse_step()
    r = parallel_cascade(p, v, 60.0 * p + 1.0 * v + 0.015 * a, step_s=0.46)
    assert r.K == pytest.approx(60.0, rel=0.05)
    assert r.B == pytest.approx(1.0, rel=0.15)
    assert r.I == pytest.approx(0.015, rel=0.05)
    assert abs(r.G) < 0.5
    # the lags of the reflex: from the first above 40 ms to the step less 60 ms, every 10 samples
    assert r.lags_s[0] == pytest.approx(9 * 10 / 2048) and r.lags_s[-1] == pytest.approx(82 * 10 / 2048)
    assert r.irf.shape == r.lags_s.shape == (74,)


def test_parallel_cascade_finds_the_delay_of_the_reflex_and_its_sign():
    from pyremoto import parallel_cascade

    p, v, a = _pulse_step()
    delay = int(0.06 * 2048)
    reflex = 8.0 * np.concatenate((np.zeros(delay), np.where(v > 0, v, 0.0)[:-delay]))
    torque = 60.0 * p + 1.0 * v + 0.015 * a + reflex
    r = parallel_cascade(p, v, torque, step_s=0.46)
    assert 0.055 < r.lags_s[np.argmax(r.irf)] < 0.07
    assert 4.0 < r.G < 9.0                     # one pass: the reflex leaks into the intrinsic path
    flipped = parallel_cascade(p, v, -torque, step_s=0.46, sign=-1.0)
    assert (flipped.K, flipped.G) == pytest.approx((r.K, r.G))
    with pytest.raises(ValueError):
        parallel_cascade(p[:4096], v[:4096], torque[:4096], step_s=0.46)
    with pytest.raises(ValueError):
        parallel_cascade(p, v[:-1], torque, step_s=0.46)


def test_parallel_cascade_centered_does_not_depend_on_the_mean_of_the_torque():
    from pyremoto import parallel_cascade

    p, v, a = _pulse_step()
    p, v, a = p[:20 * 2048], v[:20 * 2048], a[:20 * 2048]
    torque = 60.0 * p + 1.0 * v + 0.015 * a
    at_zero = parallel_cascade(p, v, torque - torque.mean(), step_s=0.46)
    centered = parallel_cascade(p, v, torque + 7.0, step_s=0.46, center=True)
    assert (centered.K, centered.G) == pytest.approx((at_zero.K, at_zero.G))
    # without it the transient of the mean in the high-pass goes into the reflex gain
    assert abs(parallel_cascade(p, v, torque + 7.0, step_s=0.46).G - at_zero.G) > 1.0
