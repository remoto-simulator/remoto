"""The torque of the ankle against open data: its variability, EMG against torque, force–velocity,
force–length and the share of the three heads of the triceps surae (issue #100), with pyremoto.

Running this file measures, in ReMoto and in the people, what section 23 of ``MODEL-NOTES.md``
compares, and regenerates its tables:

    python python/examples/ankle_torque.py run    --out results/ankle-torque
    python python/examples/ankle_torque.py people --out results/ankle-torque \\
        --bradford DIR --crouzier DIR --ankleimage DIR
    python python/examples/ankle_torque.py report --out results/ankle-torque

``run`` simulates what is missing and keeps one small JSON record per run (the measures, the seed
and the engine version); it can be stopped and started again, and it deletes each run once measured
unless ``--keep-runs``. ``people`` measures the same things in the public data, read from the
folders given (each as its repository lays it out) by the readers of ``pyremoto.datasets``
(``load_bradford2023``, ``load_crouzier``, ``load_ankleimage2024``), which check each file against
its record in ``datasets/`` before reading it, and writes ``people.json``. ``report`` reads both
and writes ``report-MAXIMUM.md``, with the option ``--maximum`` in the name.

**The people.**

- Bradford, Tweedell and Leahy (2023; OSF 9s3u6, CC0; ``datasets/bradford2023.md``): the
  dorsiflexion of 6 people on a Biodex, the ankle at 15° of plantarflexion. The plateaus of 20 s at
  10, 25 and 50% MVC (``RAH``, 3 trials a level), the sinusoids of 0.2 Hz from 0 to 10, 25 and 50%
  (``SINE``), the maximal isometric contractions (``DFMVC``) and the maximal isokinetic ones at 30,
  90 and 300 °/s (``ISOK``, 5 a speed), the torque and 4 fine wires in the tibialis anterior. Only
  the files of the fine wires (``fwEMG``) are read; the torque is in % MVC in the plateaus and the
  sinusoids, in N·m in ``DFMVC`` and ``ISOK``.
- Crouzier et al. (Zenodo 5003879, CC0; ``datasets/crouzier.md``): the RMS of the surface EMG of
  the medial and lateral gastrocnemius and the soleus, in % of that of the maximal contraction, of
  20 people at 20% MVC and in a ramp from 10 to 70% MVC.
- AnkleImage (Zhang et al., 2024; BioImage Archive S-BIAD1482, CC BY 4.0;
  ``datasets/ankleimage2024.md``): the isometric dorsiflexion (task 1) and plantarflexion (task 2)
  of 4 people each at 7 angles of the pedal, from −15 to 15°. The trials in the files are those of
  two guided ramps, not the maximal ones: only the peak of each is read, to show that it hardly
  changes with the angle; it gives no torque–angle relation to compare.

**The runs**, seeds 1 to 5 unless said, step 0.05 ms:

- ``levels``: the public scenario A11 (``legacy-trapezoid-ta``) as published, with the rate of
  its tract held constant for 12 s at the value that gives 10, 25 and 50% of the maximal torque of
  the model (``--maximum``; linear between the points of the calibration); the torque and
  ``emg-raw-TA`` from 2 to 12 s.
- ``sine``: A11 with the rate of the tract following, point by point through the same calibration,
  a target that goes from 0 to 10, 25 and 50% and back as a sinusoid of 0.2 Hz, after 2 s at the
  base; 22 s, the last 15 s (three periods) measured.
- ``isokinetic``: A11 with the Hill muscle (``cdMuscleModel`` "hill", the muscle of
  ``legacy-stretch-reflex``) and the tract in a Poisson process at the rate of the maximal
  contraction. The ankle is held at −25° (plantarflexion) for 1 s and then taken at
  30, 90 or 300 °/s to +15° (``cdJointModel`` "imposed"), the range of Bradford et al.; seed 1.
- ``angles``: the maximal contraction at a fixed angle, from −25 to 15° every 5°, of A11 (the
  tibialis anterior) and of A12 (``legacy-trapezoid-triceps``, the soleus and the two
  gastrocnemii, the knee extended), each with the Hill muscle and with the muscle of the scenario
  (the second-order system, ``SOCDS``); 2.5 s, the mean of the last second; seed 1.
- ``triceps``: A12 as published with the tract constant at 10 to 70% of its maximal torque and at
  the maximal contraction, 5 s, from 2 to 5 s.

**The maximum** (``--maximum``). By default the 100% in A12 is the maximal contraction of the whole pool,
the definition of section 46: 355.21 N·m, with the tract at 1650 spikes/s. The pool of A11 has none:
no command up to 2000 spikes/s, the end of the search, makes all of its units fire. Its 100% is the
torque there, 48.42 N·m, with 38 to 44 of the 50 FF units active, and not a maximum of the whole pool.
With ``--maximum 250`` the 100% is the torque at 250 spikes/s, 17.46 and 173.31 N·m, which leaves most
of the fast units silent: a level in % of it is 0.36 of that level in A11 and 0.49 in A12. Each keeps
its own records, runs and report.

These torques, and the rate of the tract at each level, are of the engine of 4.12.0. Until 4.11.0 they
were 51.33 N·m (at 850 spikes/s) and 346.89 (at 600), and 18.97 and 180.7 with ``--maximum 250``: the
tables of sections 23.1 to 23.5 (``sine`` and ``triceps`` with seeds 1 to 3) and 46.4 were measured so.

**The measures**, the same in the people and in ReMoto:

- the torque on a plateau: ``steady`` (low-pass of 25 Hz, order 4, zero phase; the regression line
  removed), its CV and SD in % MVC over 10 s (the people: the middle 10 s of the 20 s at the level
  of the target, ``Memory``; a trial whose torque ends before is skipped);
  its spectrum by Welch's method at 1 kHz with segments of 5 s (0.2 Hz), the share of the power
  below 1 Hz, from 1 to 5 Hz and from 5 to 15 Hz, and its median frequency from 0.2 to 15 Hz;
- the EMG on a plateau: its RMS after a zero-phase band-pass of 20 to 2000 Hz of order 4, over the
  same window; the exponent of the RMS against the mean torque, the slope of the line of their
  logarithms over the plateaus. The people: each fine wire whose RMS on the plateaus of 10% is at
  least twice that at rest (from 0.5 s to 0.5 s before the target rises) and which is not stuck at
  the end of its range, the median of the wires; ReMoto: the surface EMG of the muscle (it has no
  intramuscular one);
- the sinusoid: the delay of the torque on the envelope of the EMG (rectified after the band-pass,
  low-pass of 5 Hz), the lag of the peak of their cross-correlation, from the end of the first
  period to the end of the target in the people (about 10 to 35 s), 7 to 22 s in ReMoto; a wire
  counts if that peak is at least 0.5. In the people also the delay of the torque on the target, by
  the same cross-correlation;
- the isokinetic contraction: the peak torque where the speed is at least 0.9 of the one set, over
  the maximal isometric torque (the people: the best of the ``DFMVC`` file; ReMoto: the maximal
  contraction of the Hill muscle at −15°, the angle of the people's), and the torque 10° after the
  start of the movement (−15° in ReMoto, about 15° of plantarflexion in the people) over the same;
- the torque–angle relation (ReMoto only): the maximal torque at each angle, and over the largest
  from −15 to 15°;
- the share of the heads: the RMS of each muscle at each level in % of that of the maximal
  contraction, after a band-pass of 20 to 1000 Hz (ReMoto; the people's processing is that of the
  study).

It needs pyremoto with the extra ``analysis`` (SciPy) and ``remoto-cli.jar`` (``REMOTO_JAR``, or
built in the repository).
"""

from __future__ import annotations

import argparse
import json
import math
import shutil
import statistics
import sys
from pathlib import Path

import numpy as np
from scipy import signal

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto import Scenario, run_local, steady  # noqa: E402
from pyremoto.datasets.ankleimage2024 import load_ankleimage2024  # noqa: E402
from pyremoto.datasets.bradford2023 import SUBJECTS as BRADFORD_SUBJECTS, load_bradford2023  # noqa: E402
from pyremoto.datasets.crouzier import load_crouzier  # noqa: E402

SCENARIOS = Path(__file__).resolve().parents[2] / "scenarios"

TA = ("legacy-trapezoid-ta", "CM_flex", ("TA",))
TRICEPS = ("legacy-trapezoid-triceps", "CM_ext", ("SOL", "MG", "LG"))

# The calibration of each maximum: the torque that is 100% (N·m); the grid of the tibialis anterior (rate
# of the tract, spikes/s; mean |torque| from 2 to 5 s, % of the maximal torque; seeds 1 to 3), from the
# base at which the pool is silent; the rates of the levels, linear on the grid (with 250, those of
# section 15 for 10 and 50%); and the rate of the maximal contraction, in a Poisson process.
MAXIMA = {
    "whole": {
        "TA_MVC_NM": 48.42,
        "TA_GRID": [(62.5, 0.0), (80, 0.04), (100, 0.99), (120, 3.54), (140, 7.49), (150, 9.76), (160, 11.79),
                    (180, 16.15), (200, 21.22), (220, 26.41), (250, 34.97), (300, 43.91), (350, 48.68), (400, 52.0),
                    (500, 57.47), (600, 61.27), (800, 70.68), (1000, 77.79)],
        "TA_RATES": {10: 151.194, 25: 214.559, 50: 369.874},
        "TA_MAX_RATE": 2000.0,
        "TRICEPS_MVC_NM": 355.21,
        "TRICEPS_RATES": {10: 103.359, 20: 130.406, 30: 154.754, 40: 185.44, 50: 269.386, 60: 429.181, 70: 605.775},
        "TRICEPS_MAX_RATE": 1650.0,
    },
    "250": {
        "TA_MVC_NM": 17.46,
        "TA_GRID": [(62.5, 0.0), (80, 0.12), (100, 2.75), (120, 9.82), (140, 20.77), (150, 27.06), (160, 32.7),
                    (180, 44.79), (200, 58.86), (220, 73.24), (250, 96.98)],
        "TA_RATES": {10: 120.334, 25: 146.728, 50: 187.407},
        "TA_MAX_RATE": 250.0,
        "TRICEPS_MVC_NM": 173.31,
        "TRICEPS_RATES": {10: 86.226, 20: 102.634, 30: 116.202, 40: 129.14, 50: 141.289, 60: 152.983, 70: 164.891},
        "TRICEPS_MAX_RATE": 250.0,
    },
}
CALIBRATED_SINCE = "inj1"  # the last suffix of the engine of 4.12.0, which the calibration was made with
CAL = dict(MAXIMA["whole"])  # the one in use: ``main`` puts there the one asked for
TRICEPS_LEVELS = tuple(MAXIMA["250"]["TRICEPS_RATES"])

LEVELS = (10, 25, 50)
LEVEL_MS, LEVEL_WINDOW = 12000.0, (2000.0, 12000.0)
SINE_HZ, SINE_LEAD_MS, SINE_MS, SINE_WINDOW = 0.2, 2000.0, 22000.0, (7000.0, 22000.0)
ISO_START, ISO_END, ISO_HOLD_MS = -25.0, 15.0, 1000.0
SPEEDS = (30, 90, 300)
ANGLES = (-25, -20, -15, -10, -5, 0, 5, 10, 15)
ANGLE_MS, ANGLE_WINDOW = 2500.0, (1500.0, 2500.0)
TRICEPS_MS, TRICEPS_WINDOW = 5000.0, (2000.0, 5000.0)
EMG_BAND_HZ = (20.0, 2000.0)
TRICEPS_BAND_HZ = (20.0, 1000.0)
BANDS_HZ = ((0.0, 1.0), (1.0, 5.0), (5.0, 15.0))


# ---------------------------------------------------------------------------- scenarios


def ta_rate(percent: float) -> float:
    """The rate of the tract that gives ``percent`` of the maximal torque, linear on the grid."""
    rates, pcts = zip(*CAL["TA_GRID"])
    if not 0 <= percent <= pcts[-1]:
        raise ValueError(f"{percent}% is outside the calibration")
    return float(np.interp(percent, pcts, rates))


def constant(group: tuple, rate: float, duration_ms: float, *, poisson: bool = False) -> Scenario:
    """The scenario with its tract at a constant rate from 0 to the end (the mean interval 0)."""
    base, tract, _ = group
    s = Scenario.load(SCENARIOS / f"{base}.json")
    s.duration_ms = duration_ms
    s.table("CONFIGURATION").set({"TFIN": duration_ms})
    if s.table("DESCENDING_COMMANDS").set({"CD_SIGNAL": "constant", "MOD_TYPE": "rate", "TINI": 0,
                                           "TFIN": duration_ms, "AMP": rate, "WIDTH": 0},
                                          CD_NUCLEUS="DT", CD_NEURON_TYPE=tract) != 1:
        raise SystemExit(f"{base} has no signal of the tract {tract}")
    values = {"MEAN": 0, "DISTRIBUTION": "P"} if poisson else {"MEAN": 0}
    s.table("NEURON_TYPE").set(values, CD_NUCLEUS="DT", CD_NEURON_TYPE=tract)
    return s


def sine_scenario(peak: float) -> Scenario:
    s = constant(TA, ta_rate(0.0), SINE_MS)
    t = np.arange(0.0, SINE_MS + 1, 10.0)
    target = np.where(t < SINE_LEAD_MS, 0.0,
                      peak * (1 - np.cos(2 * math.pi * SINE_HZ * (t - SINE_LEAD_MS) / 1000.0)) / 2)
    rate = [ta_rate(x) for x in target]
    s.table("DESCENDING_COMMANDS").set({"CD_SIGNAL": "series"}, CD_NUCLEUS="DT", CD_NEURON_TYPE=TA[1])
    s.settings.setdefault("tractSeries", {})[f"DT:{TA[1]}"] = [[float(a), round(b, 4)] for a, b in zip(t, rate)]
    return s


def hill(s: Scenario, angle: float, angle_points: list | None = None) -> Scenario:
    """The Hill muscle, the ankle at ``angle`` (degrees, dorsiflexion positive); with points, imposed."""
    s.settings["cdMuscleModel"] = "hill"
    s.settings["jointAngle"] = angle
    if angle_points is not None:
        s.settings["cdJointModel"] = "imposed"
        s.settings["jointAngleSignal"] = {"shape": "series", "tini": 0.0, "tfin": s.duration_ms, "amp": 0.0,
                                          "freq": 0.0, "width": 0.0, "delay": 0.0, "modFreq": 0.0,
                                          "modFactor": 0.0, "points": angle_points}
    return s


def isokinetic_scenario(speed: float) -> Scenario:
    move_ms = (ISO_END - ISO_START) / speed * 1000.0
    duration = ISO_HOLD_MS + move_ms + 300.0
    s = constant(TA, CAL["TA_MAX_RATE"], duration, poisson=True)
    span_deg = ISO_END - ISO_START
    points = [[0.0, 0.0], [ISO_HOLD_MS, 0.0], [ISO_HOLD_MS + move_ms, span_deg], [duration, span_deg]]
    return hill(s, ISO_START, points)


def angle_scenario(group: tuple, model: str, angle: float) -> Scenario:
    s = constant(group, CAL["TA_MAX_RATE" if group is TA else "TRICEPS_MAX_RATE"], ANGLE_MS, poisson=True)
    if model == "hill":
        return hill(s, angle)
    s.settings["jointAngle"] = angle
    return s


# ---------------------------------------------------------------------------- measures


def series(run, name: str) -> tuple[np.ndarray, np.ndarray]:
    s = run.series(name)
    return np.asarray(s.times_ms, float), np.asarray(s.values, float)


def window(t: np.ndarray, x: np.ndarray, w: tuple[float, float]) -> np.ndarray:
    return x[(t >= w[0]) & (t <= w[1])]


def bandpass(x: np.ndarray, fs: float, band: tuple[float, float]) -> np.ndarray:
    return signal.sosfiltfilt(signal.butter(4, band, btype="band", fs=fs, output="sos"), x)


def lowpass(x: np.ndarray, fs: float, cutoff: float) -> np.ndarray:
    return signal.sosfiltfilt(signal.butter(4, cutoff, btype="low", fs=fs, output="sos"), x)


def torque_measures(t: np.ndarray, x: np.ndarray, w: tuple[float, float], mvc: float) -> dict:
    """``x`` in % MVC. The steady measures and the spectrum of the fluctuation."""
    st = steady((t, x), *w)
    fs = 1000.0 / float(np.median(np.diff(t)))
    k = max(1, int(round(fs / 1000.0)))
    y = lowpass(x, fs, 25.0)[::k]
    ty = t[::k]
    y = window(ty, y, w)
    f, p = signal.welch(y, fs=fs / k, window="hann", nperseg=5000, noverlap=2500, detrend="linear")
    keep = (f > 0) & (f <= 15.0)
    total = float(p[keep].sum())
    shares = {f"{a:g}-{b:g}": float(p[(f > a) & (f <= b)].sum()) / total for a, b in BANDS_HZ}
    band = (f >= 0.2) & (f <= 15.0)
    c = np.cumsum(p[band])
    mdf = float(f[band][int(np.searchsorted(c, c[-1] / 2))])
    return {"mean_pct": st.mean, "sd_pct": st.sd, "cv_pct": 100.0 * st.cv, "shares": shares, "mdf_hz": mdf,
            "mvc_nm": mvc}


def rms(x: np.ndarray) -> float:
    return float(np.sqrt(np.mean(x * x)))


def envelope_lag(t: np.ndarray, emg: np.ndarray, torque: np.ndarray, w: tuple[float, float]) -> dict:
    """The delay (ms) of the torque on the EMG envelope: the lag of the peak of the cross-correlation."""
    fs = 1000.0 / float(np.median(np.diff(t)))
    k = max(1, int(round(fs / 1000.0)))
    env = lowpass(np.abs(bandpass(emg, fs, EMG_BAND_HZ)), fs, 5.0)[::k]
    tq = lowpass(torque, fs, 5.0)[::k]
    return peak_lag(t[::k], env, tq, w)


def peak_lag(t: np.ndarray, x: np.ndarray, y: np.ndarray, w: tuple[float, float]) -> dict:
    """The delay (ms) of y on x, both at 1 kHz: the lag of the peak of their cross-correlation over the
    window, within ±500 ms, and that peak."""
    a, b = signal.detrend(window(t, x, w)), signal.detrend(window(t, y, w))
    lags = np.arange(-500, 501)
    cc = np.array([np.dot(a[max(0, -L):len(a) - max(0, L)], b[max(0, L):len(b) - max(0, -L)]) for L in lags])
    cc /= math.sqrt(float(a @ a) * float(b @ b))
    i = int(np.argmax(cc))
    return {"lag_ms": float(lags[i]), "r": float(cc[i])}


def measure_level(run, level: int) -> dict:
    t, tq = series(run, "torque")
    pct = 100.0 * np.abs(tq) / CAL["TA_MVC_NM"]
    te, emg = series(run, "emg-raw-TA")
    fs = 1000.0 / float(np.median(np.diff(te)))
    return {"torque": torque_measures(t, pct, LEVEL_WINDOW, CAL["TA_MVC_NM"]),
            "emg_rms": rms(window(te, bandpass(emg, fs, EMG_BAND_HZ), LEVEL_WINDOW))}


def measure_sine(run) -> dict:
    t, tq = series(run, "torque")
    te, emg = series(run, "emg-raw-TA")
    pct = 100.0 * np.abs(tq) / CAL["TA_MVC_NM"]
    lag = envelope_lag(te, emg, np.interp(te, t, pct), SINE_WINDOW)
    w = window(t, lowpass(pct, 1000.0 / float(np.median(np.diff(t))), 5.0), SINE_WINDOW)
    return {**lag, "torque_min_pct": float(w.min()), "torque_max_pct": float(w.max())}


def measure_isokinetic(run, speed: float) -> dict:
    t, tq = series(run, "torque")
    _, ang = series(run, "joint-angle")
    _, vel = series(run, "muscle-velocity-TA")
    _, length = series(run, "muscle-length-normalized-TA")
    fs = 1000.0 / float(np.median(np.diff(t)))
    tq = lowpass(np.abs(tq), fs, 25.0)
    moving = (t > ISO_HOLD_MS) & (t < ISO_HOLD_MS + (ISO_END - ISO_START) / speed * 1000.0)
    k = int(np.flatnonzero(moving)[np.argmax(tq[moving])])
    at = int(np.flatnonzero(moving & (ang >= ISO_START + 10.0))[0])
    k1 = slice(None, None, max(1, int(round(fs / 1000.0))))
    return {"peak_nm": float(tq[k]), "peak_angle": float(ang[k]), "nm_at_minus15": float(tq[at]),
            "muscle_velocity_at_minus15": float(vel[at]), "length_norm_at_minus15": float(length[at]),
            "before_move_nm": float(np.mean(window(t, tq, (ISO_HOLD_MS - 300, ISO_HOLD_MS)))),
            "trace": {"t_ms": t[k1].round(1).tolist(), "angle": ang[k1].round(3).tolist(),
                      "torque_nm": tq[k1].round(4).tolist(), "muscle_velocity": vel[k1].round(4).tolist()}}


def measure_angle(run, muscles: tuple[str, ...]) -> dict:
    t, tq = series(run, "torque")
    out = {"torque_nm": float(np.mean(window(t, tq, ANGLE_WINDOW)))}
    for m in muscles:
        tf, f = series(run, f"force-{m}")
        out[f"force_{m}"] = float(np.mean(window(tf, f, ANGLE_WINDOW)))
        name = f"muscle-length-normalized-{m}"
        if name in run.catalog:
            tl, ln = series(run, name)
            out[f"length_{m}"] = float(np.mean(window(tl, ln, ANGLE_WINDOW)))
    return out


def measure_triceps(run) -> dict:
    t, tq = series(run, "torque")
    out = {"torque_pct": 100.0 * abs(float(np.mean(window(t, tq, TRICEPS_WINDOW)))) / CAL["TRICEPS_MVC_NM"]}
    for m in TRICEPS[2]:
        te, emg = series(run, f"emg-raw-{m}")
        fs = 1000.0 / float(np.median(np.diff(te)))
        out[f"rms_{m}"] = rms(window(te, bandpass(emg, fs, TRICEPS_BAND_HZ), TRICEPS_WINDOW))
    return out


# ---------------------------------------------------------------------------- the people

SINE_MIN_R = 0.5  # the least peak of the cross-correlation for a wire to count in the sinusoid
PLATEAU_S = 10.0  # the middle 10 s of the plateau of the target (20 s, from 10 to 30 s of the file)
ISOK_SPEEDS = (30, 90, 300)


def stuck(x: np.ndarray) -> bool:
    """A channel that is not EMG: more than half of its samples at the ends of its range."""
    top = float(np.max(np.abs(x)))
    return top > 0 and float(np.mean(np.abs(x) >= 0.99 * top)) > 0.5


def channel(rec, name: str) -> tuple[np.ndarray, np.ndarray]:
    """A series of a recording of Bradford et al.: its times in s and its values. The files write
    their times to the 0.1 ms, so rounding the ms of the series to it gives the seconds of the file."""
    s = rec.series[name]
    return np.round(s.times_ms / 1000.0, 4), s.values


def wires(rec) -> list[tuple[str, str]]:
    """The fine wires of a recording that have values: (the column of the file, the series)."""
    return [(rec.info["columns"][n], n) for n in rec.series if n.startswith("emg")]


def file_name(rec) -> str:
    return rec.source.rsplit("/", 1)[-1]


def target_times(rec) -> tuple[float, float, float, float]:
    """From the target (``Memory``): when it leaves 0, reaches its level, leaves it and comes back (s)."""
    t, m = channel(rec, "target")
    top = float(m.max())
    on, hold = np.flatnonzero(m > 0.01 * top), np.flatnonzero(m >= 0.95 * top)
    return float(t[on[0]]), float(t[hold[0]]), float(t[hold[-1]]), float(t[on[-1]])


def bradford_plateau(rec) -> dict:
    """The torque and the EMG of the middle 10 s of the plateau; the rest before the ramp.

    A trial whose torque ends before that window (``S04_RAH_50_3``, 9.3 s) is skipped."""
    start, hold0, hold1, _ = target_times(rec)
    target = float(np.max(rec.series["target"].values))
    mid = (hold0 + hold1) / 2
    w = (mid - PLATEAU_S / 2, mid + PLATEAU_S / 2)
    rest = (0.5, start - 0.5)
    t, tq = channel(rec, "torque")
    if t[-1] < w[1]:
        return {"file": file_name(rec), "target_pct": target,
                "skipped": f"the torque ends at {t[-1]:.1f} s, before {w[1]:.1f} s"}
    out = {"file": file_name(rec), "target_pct": target, "window_s": w,
           "torque": torque_measures(1000.0 * t, tq, (1000.0 * w[0], 1000.0 * w[1]), math.nan), "emg": {}}
    for c, name in wires(rec):
        te, x = channel(rec, name)
        if x.size == 0 or stuck(x) or te[-1] < w[1]:
            continue
        fs = 1.0 / float(np.median(np.diff(te)))
        y = bandpass(x, fs, EMG_BAND_HZ)
        out["emg"][c] = {"rms": rms(window(te, y, w)), "rest": rms(window(te, y, rest))}
    return out


def bradford_sine(rec) -> dict:
    """The delay of the torque on the EMG envelope, from the end of the first period to the end."""
    start, _, _, end = target_times(rec)
    w = (start + 1.0 / SINE_HZ, end)
    t, tq = channel(rec, "torque")
    tm, target = channel(rec, "target")
    fs = 1.0 / float(np.median(np.diff(t)))
    k = max(1, int(round(fs / 1000.0)))
    out = {"torque_on_target": peak_lag(1000.0 * t[::k], np.interp(t, tm, target)[::k],
                                        lowpass(tq, fs, 5.0)[::k], (1000.0 * w[0], 1000.0 * w[1]))}
    for c, name in wires(rec):
        te, x = channel(rec, name)
        if x.size == 0 or stuck(x) or te[-1] < w[1] or t[-1] < w[1]:
            continue
        out[c] = envelope_lag(1000.0 * te, x, np.interp(te, t, tq), (1000.0 * w[0], 1000.0 * w[1]))
    return out


def bradford_isokinetic(rec, speed: float, mvc_nm: float) -> dict:
    t, tq = channel(rec, "torque")
    v = np.interp(t, *channel(rec, "velocity"))
    pos = np.interp(t, *channel(rec, "position"))
    fs = 1.0 / float(np.median(np.diff(t)))
    tq = lowpass(tq, fs, 25.0)
    on = tq > 0.3 * tq.max()
    edges = np.flatnonzero(np.diff(on.astype(int)))
    peaks, at10, vmax, peak_v = [], [], [], []
    for a, b in zip(edges[::2], edges[1::2]):
        seg = slice(a, b + 1)
        top = float(v[seg].max())
        if top < 0.8 * float(v.max()):  # the way back, or a movement that stopped short
            continue
        vmax.append(top)
        iso = (v[seg] >= 0.9 * min(speed, top))
        still = np.flatnonzero(v[: a + 1] <= 1.0)  # the footplate starts to move after the last of these
        start = int(still[-1]) if still.size else a
        k = int(np.argmax(np.where(iso, tq[seg], -np.inf)))
        peaks.append(float(tq[seg][k]))
        peak_v.append(float(v[seg][k]))
        # the torque 10° after the footplate starts to move, if the speed is reached there
        moved = np.flatnonzero(pos[start:b + 1] - pos[start] >= 10.0)
        at10.append(float(tq[start + moved[0]]) if moved.size else math.nan)
    return {"peak_nm": peaks, "peak_velocity": peak_v, "max_velocity": vmax, "at10_nm": at10, "mvc_nm": mvc_nm,
            "peak_over_mvc": statistics.median(peaks) / mvc_nm,
            "at10_over_mvc": statistics.median([x for x in at10 if not math.isnan(x)]) / mvc_nm}


def bradford(folder: Path) -> dict:
    """The six people of the record, each file read by ``load_bradford2023`` and checked against the
    record before it is read."""
    def first(**chosen):
        return next(load_bradford2023(folder, **chosen), None)

    out = {}
    for s in BRADFORD_SUBJECTS:
        print("bradford", s, flush=True)
        rec = {"plateaus": {}, "sines": {}, "isokinetic": {}}
        # The level of a plateau is that of its target: two files named 25 (S04_RAH_25_2 and _3) hold a
        # target of 10% MVC.
        trials = [bradford_plateau(r) for r in load_bradford2023(folder, subjects=[s], tasks=["RAH"])]
        rec["skipped"] = [x for x in trials if "skipped" in x]
        for lv in LEVELS:
            rec["plateaus"][lv] = [x for x in trials if "skipped" not in x and abs(x["target_pct"] - lv) < 0.1 * lv]
            # one sinusoid a level, some named with a suffix (S03_SINE_10_1, S04_SINE_25_2): the first by name
            sine = first(subjects=[s], tasks=["SINE"], levels=[lv])
            if sine is not None:
                rec["sines"][lv] = {"file": file_name(sine), **bradford_sine(sine)}
        mvc = first(subjects=[s], tasks=["DFMVC"])
        if mvc is not None:
            t, tq = channel(mvc, "torque")
            rec["mvc_nm"] = float(lowpass(tq, 1.0 / float(np.median(np.diff(t))), 25.0).max())
            for v in ISOK_SPEEDS:
                iso = first(subjects=[s], tasks=["ISOK"], speeds=[v])
                if iso is not None:
                    rec["isokinetic"][v] = bradford_isokinetic(iso, v, rec["mvc_nm"])
        out[s] = rec
    return out


def crouzier(folder: Path) -> dict:
    """The RMS of the GM, GL and SOL in % max, per subject: at the 20% hold and on the ramp."""
    return {p.subject: {"hold": p.hold, "ramp": p.ramp} for p in load_crouzier(folder, parts=["activation"])}


def ankleimage(folder: Path) -> dict:
    """The peak of each trial of tasks 1 and 2 (the right load cell, V, after a low-pass of 10 Hz and
    without the mean of its first 0.5 s), by subject and angle: what the files allow to read. Each
    file at the rate the reader gives it (``rec.rate_hz``; #100 took every file at 1 kHz)."""
    out = {}
    for rec in load_ankleimage2024(folder):
        if "loadcell_right" not in rec.series:
            continue
        x = rec.series["loadcell_right"].values
        if x.size < 1000:
            continue
        y = lowpass(x, rec.rate_hz, 10.0) - float(np.mean(x[:int(0.5 * rec.rate_hz)]))
        a = rec.info["angle_deg"]
        if a is None:  # Task 2/Sub_A03/nonisometric.mat
            continue
        trial = {"file": rec.info["file"], "samples": int(x.size), "rate_hz": rec.rate_hz,
                 "rate_assumed": rec.info["rate_assumed"], "peak_v": float(np.max(np.abs(y)))}
        if "target" in rec.series:  # the second column of the load cell, the trace it follows
            trial["second_column_peak_v"] = float(np.max(np.abs(rec.series["target"].values)))
        out.setdefault(f"Task {rec.info['task']}", {}).setdefault(f"Sub_{rec.subject}", {}).setdefault(a, []) \
            .append(trial)
    return out


def people(args) -> None:
    folder = Path(args.out)
    folder.mkdir(parents=True, exist_ok=True)
    path = folder / "people.json"
    out = json.loads(path.read_text(encoding="utf-8")) if path.exists() else {}  # the datasets not given stay
    for key, read in (("crouzier", crouzier), ("ankleimage", ankleimage), ("bradford", bradford)):
        if getattr(args, key):
            out[key] = read(Path(getattr(args, key)))
            path.write_text(json.dumps(out, indent=1, default=float) + "\n", encoding="utf-8")


# ---------------------------------------------------------------------------- run


def cases(args) -> list[tuple[str, str, object]]:
    """(name, part, parameters) of every run asked for."""
    out = []
    if "levels" in args.parts:
        out += [(f"level{lv}-s{s}", "levels", (lv, s)) for lv in LEVELS for s in args.seeds]
    if "sine" in args.parts:
        out += [(f"sine{lv}-s{s}", "sine", (lv, s)) for lv in LEVELS for s in args.seeds]
    if "isokinetic" in args.parts:
        out += [(f"isokinetic{v}", "isokinetic", (v, 1)) for v in SPEEDS]
    if "angles" in args.parts:
        out += [(f"angle-{g}-{m}-{a:+d}", "angles", (g, m, a, 1)) for g in ("ta", "triceps")
                for m in ("hill", "socds") for a in ANGLES]
    if "triceps" in args.parts:
        out += [(f"triceps{lv}-s{s}", "triceps", (lv, s)) for lv in [*TRICEPS_LEVELS, "max"] for s in args.seeds]
    return out


def simulate(part: str, p) -> tuple[Scenario, int]:
    if part == "levels":
        return constant(TA, CAL["TA_RATES"][p[0]], LEVEL_MS), p[1]
    if part == "sine":
        return sine_scenario(p[0]), p[1]
    if part == "isokinetic":
        return isokinetic_scenario(p[0]), p[1]
    if part == "angles":
        return angle_scenario(TA if p[0] == "ta" else TRICEPS, p[1], p[2]), p[3]
    rate = CAL["TRICEPS_MAX_RATE"] if p[0] == "max" else CAL["TRICEPS_RATES"][p[0]]
    return constant(TRICEPS, rate, TRICEPS_MS, poisson=p[0] == "max"), p[1]


def measure(part: str, p, result) -> dict:
    if part == "levels":
        return measure_level(result, p[0])
    if part == "sine":
        return measure_sine(result)
    if part == "isokinetic":
        return measure_isokinetic(result, p[0])
    if part == "angles":
        return measure_angle(result, (TA if p[0] == "ta" else TRICEPS)[2])
    return measure_triceps(result)


def current(path: Path) -> dict:
    """The record in ``path``, if its engine is one the calibration above is for (4.12.0 or later).

    A record of an earlier engine has other commands and is in % of another torque.
    """
    record = json.loads(path.read_text(encoding="utf-8"))
    if CALIBRATED_SINCE not in (record.get("engine") or "").split("-"):
        raise SystemExit(f"{path} is of an engine before 4.12.0, and the calibration of this example is not for it: "
                         "use another --out, or run with a jar of 4.12.0 or later")
    return record


def run(args) -> None:
    folder = Path(args.out)
    records = folder / f"records-{args.maximum}"
    records.mkdir(parents=True, exist_ok=True)
    for name, part, p in cases(args):
        record = records / f"{name}.json"
        if record.exists():
            current(record)
            continue
        print(name, flush=True)
        scenario, seed = simulate(part, p)
        result = run_local(scenario, folder / f"runs-{args.maximum}" / name, seed=seed, jar=args.jar, java=args.java)
        data = {"name": name, "part": part, "parameters": list(p), "seed": seed,
                "engine": result.manifest.get("engineVersion"), **measure(part, p, result)}
        record.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")
        if not args.keep_runs:
            shutil.rmtree(folder / f"runs-{args.maximum}" / name, ignore_errors=True)


# ---------------------------------------------------------------------------- report


def clean(values) -> list[float]:
    return [float(x) for x in values if x is not None and not math.isnan(float(x))]


def span(values, digits: int = 2) -> str:
    """The median and, in brackets, the range."""
    v = clean(values)
    if not v:
        return "—"
    f = f"{{:.{digits}f}}"
    if len(v) == 1:
        return f.format(v[0])
    return f"{f.format(statistics.median(v))} [{f.format(min(v))}–{f.format(max(v))}]"


def quartiles(values, digits: int = 1) -> str:
    """The median and, in brackets, the first and third quartiles."""
    v = clean(values)
    f = f"{{:.{digits}f}}"
    q1, _, q3 = statistics.quantiles(v, n=4)
    return f"{f.format(statistics.median(v))} [{f.format(q1)}, {f.format(q3)}]"


def slope(x, y) -> float:
    return float(np.polyfit(np.log(np.asarray(x, float)), np.log(np.asarray(y, float)), 1)[0])


def people_summary(pj: dict) -> dict:
    """One value per subject of Bradford et al.: the median of its trials, of its good wires."""
    out = {}
    for s, rec in pj.get("bradford", {}).items():
        plateaus = rec["plateaus"]
        low = plateaus.get(str(LEVELS[0]), [])
        wires = sorted({c for p in low for c in p["emg"]})
        good = [c for c in wires
                if all(c in p["emg"] for p in low) and low
                and statistics.mean(p["emg"][c]["rms"] for p in low)
                >= 2 * statistics.mean(p["emg"][c]["rest"] for p in low)]
        r = {"wires": good, "levels": {}, "sine_lag_ms": {}, "target_lag_ms": {}, "isokinetic": {}}
        for lv in LEVELS:
            trials = plateaus.get(str(lv), [])
            if not trials:
                continue
            r["levels"][lv] = {
                "trials": len(trials),
                "mean_pct": statistics.median(p["torque"]["mean_pct"] for p in trials),
                "cv_pct": statistics.median(p["torque"]["cv_pct"] for p in trials),
                "sd_pct": statistics.median(p["torque"]["sd_pct"] for p in trials),
                "below1": statistics.median(p["torque"]["shares"]["0-1"] for p in trials),
                "mdf_hz": statistics.median(p["torque"]["mdf_hz"] for p in trials),
                "rms": {c: statistics.mean(p["emg"][c]["rms"] for p in trials if c in p["emg"]) for c in good}}
            sine = rec["sines"].get(str(lv), {})
            if "torque_on_target" in sine:
                r["target_lag_ms"][lv] = sine["torque_on_target"]["lag_ms"]
            lags = [sine[c]["lag_ms"] for c in good if c in sine and sine[c]["r"] >= SINE_MIN_R]
            if lags:
                r["sine_lag_ms"][lv] = statistics.median(lags)
        if good and all(lv in r["levels"] for lv in LEVELS):
            exps, ratios = [], {lv: [] for lv in LEVELS[:-1]}
            for c in good:
                xs = [p["torque"]["mean_pct"] for lv in LEVELS for p in plateaus[str(lv)] if c in p["emg"]]
                ys = [p["emg"][c]["rms"] for lv in LEVELS for p in plateaus[str(lv)] if c in p["emg"]]
                exps.append(slope(xs, ys))
                for lv in LEVELS[:-1]:
                    ratios[lv].append(r["levels"][lv]["rms"][c] / r["levels"][LEVELS[-1]]["rms"][c])
            r["exponent"] = statistics.median(exps)
            r["ratio_to_top"] = {lv: statistics.median(v) for lv, v in ratios.items()}
        for v, iso in rec.get("isokinetic", {}).items():
            r["isokinetic"][int(v)] = {"peak_over_mvc": iso["peak_over_mvc"], "at10_over_mvc": iso["at10_over_mvc"],
                                       "peak_velocity": statistics.median(iso["peak_velocity"]),
                                       "max_velocity": max(iso["max_velocity"]), "mvc_nm": iso["mvc_nm"]}
        out[s] = r
    return out


def model_summary(records: list[dict]) -> dict:
    by = {r["name"]: r for r in records}
    out = {"levels": {}, "seeds": {}, "sine_lag_ms": {}, "isokinetic": {}, "angles": {}, "triceps": {}}
    seeds = sorted({r["seed"] for r in records if r["part"] == "levels"})
    for s in seeds:
        rows = [by.get(f"level{lv}-s{s}") for lv in LEVELS]
        if all(rows):
            xs, ys = [r["torque"]["mean_pct"] for r in rows], [r["emg_rms"] for r in rows]
            out["seeds"][s] = {"exponent": slope(xs, ys),
                               "ratio_to_top": {lv: rows[i]["emg_rms"] / rows[-1]["emg_rms"]
                                                for i, lv in enumerate(LEVELS[:-1])}}
    for lv in LEVELS:
        rows = [r for r in records if r["part"] == "levels" and r["parameters"][0] == lv]
        out["levels"][lv] = {k: [r["torque"][k] for r in rows] for k in ("mean_pct", "cv_pct", "sd_pct", "mdf_hz")}
        out["levels"][lv]["below1"] = [r["torque"]["shares"]["0-1"] for r in rows]
        out["sine_lag_ms"][lv] = [r["lag_ms"] for r in records if r["part"] == "sine" and r["parameters"][0] == lv]
    ref = by.get("angle-ta-hill--15")
    for v in SPEEDS:
        r = by.get(f"isokinetic{v}")
        if r and ref:
            iso = abs(ref["torque_nm"])
            out["isokinetic"][v] = {"peak_over_mvc": r["peak_nm"] / iso,
                                    "at_minus15_over_mvc": r["nm_at_minus15"] / iso,
                                    "muscle_velocity": r["muscle_velocity_at_minus15"], "peak_angle": r["peak_angle"],
                                    "length_norm": r["length_norm_at_minus15"], "mvc_nm": iso}
    for g in ("ta", "triceps"):
        for m in ("hill", "socds"):
            names = {a: f"angle-{g}-{m}-{a:+d}" for a in ANGLES}
            torques = {a: abs(by[n]["torque_nm"]) for a, n in names.items() if n in by}
            if torques:
                top = max((t for a, t in torques.items() if -15 <= a <= 15), default=max(torques.values()))
                out["angles"][f"{g}-{m}"] = {a: {"nm": t, "relative": t / top} for a, t in torques.items()}
    for lv in TRICEPS_LEVELS:
        rows = []
        for s in seeds:
            r, mx = by.get(f"triceps{lv}-s{s}"), by.get(f"tricepsmax-s{s}")
            if r and mx:
                rows.append({"torque_pct": r["torque_pct"],
                             **{m: 100.0 * r[f"rms_{m}"] / mx[f"rms_{m}"] for m in TRICEPS[2]}})
        if rows:
            out["triceps"][lv] = rows
    return out


def report(args) -> None:
    folder = Path(args.out)
    kept = folder / f"records-{args.maximum}"
    records = [current(p) for p in sorted(kept.glob("*.json"))]
    if not records:
        raise SystemExit(f"no records in {kept}: run first")
    pj = json.loads((folder / "people.json").read_text(encoding="utf-8")) if (folder / "people.json").exists() else {}
    ps, ms = people_summary(pj), model_summary(records)
    engines = sorted({r["engine"] for r in records})
    lines = [f"# The torque of the ankle against open data (issue #100)", "",
             f"Engine: {', '.join(engines)}; {len(records)} runs. The 100% of ReMoto: {CAL['TA_MVC_NM']:g} N·m in the "
             f"tibialis anterior and {CAL['TRICEPS_MVC_NM']:g} N·m in the triceps surae (--maximum {args.maximum}).", ""]

    lines += ["## Variability of the torque on the plateaus of the tibialis anterior", "",
              "| level | side | n | mean (% MVC) | CV (%) | SD (% MVC) | power below 1 Hz | MDF 0.2–15 Hz (Hz) |",
              "|---|---|---:|---|---|---|---|---|"]
    for lv in LEVELS:
        pp = [r["levels"][lv] for r in ps.values() if lv in r["levels"]]
        if pp:
            lines.append(f"| {lv}% | people | {len(pp)} | {span([x['mean_pct'] for x in pp], 1)} | "
                         f"{span([x['cv_pct'] for x in pp])} | {span([x['sd_pct'] for x in pp], 3)} | "
                         f"{span([x['below1'] for x in pp])} | {span([x['mdf_hz'] for x in pp], 1)} |")
        m = ms["levels"].get(lv)
        if m and m["cv_pct"]:
            lines.append(f"| {lv}% | ReMoto | {len(m['cv_pct'])} | {span(m['mean_pct'], 1)} | {span(m['cv_pct'])} | "
                         f"{span(m['sd_pct'], 3)} | {span(m['below1'])} | {span(m['mdf_hz'], 1)} |")

    lines += ["", "## EMG against torque", "",
              "| side | n | exponent of the RMS against the torque | RMS at 10% / at 50% | RMS at 25% / at 50% |",
              "|---|---:|---|---|---|"]
    pe = [r for r in ps.values() if "exponent" in r]
    if pe:
        lines.append(f"| people (fine wires) | {len(pe)} | {span([r['exponent'] for r in pe])} | "
                     f"{span([r['ratio_to_top'][10] for r in pe])} | {span([r['ratio_to_top'][25] for r in pe])} |")
    if ms["seeds"]:
        sv = list(ms["seeds"].values())
        lines.append(f"| ReMoto (surface) | {len(sv)} | {span([r['exponent'] for r in sv])} | "
                     f"{span([r['ratio_to_top'][10] for r in sv])} | {span([r['ratio_to_top'][25] for r in sv])} |")
    lines += ["", "| sinusoid to | people: delay of the torque on the EMG (ms) | n | ReMoto (ms) | n "
              "| people: delay of the torque on the target (ms) | n |",
              "|---|---|---:|---|---:|---|---:|"]
    for lv in LEVELS:
        p = [r["sine_lag_ms"][lv] for r in ps.values() if lv in r["sine_lag_ms"]]
        m = ms["sine_lag_ms"].get(lv, [])
        g = [r["target_lag_ms"][lv] for r in ps.values() if lv in r["target_lag_ms"]]
        lines.append(f"| {lv}% | {span(p, 0)} | {len(p)} | {span(m, 0)} | {len(m)} | {span(g, 0)} | {len(g)} |")

    lines += ["", "## Isokinetic dorsiflexion (force–velocity)", "",
              "| speed set (°/s) | people: speed at the peak (°/s) | people: peak / maximal | "
              "people: 10° after the start / maximal | ReMoto: at −15° / maximal at −15° | "
              "ReMoto: velocity of the muscle at −15° (m/s) | ReMoto: peak / maximal (angle of the peak) |",
              "|---|---|---|---|---|---|---|"]
    for v in SPEEDS:
        p = [r["isokinetic"][v] for r in ps.values() if v in r["isokinetic"]]
        m = ms["isokinetic"].get(v)
        cells = [span([x["peak_velocity"] for x in p], 0), span([x["peak_over_mvc"] for x in p]),
                 span([x["at10_over_mvc"] for x in p])]
        cells += [f"{m['at_minus15_over_mvc']:.2f}", f"{m['muscle_velocity']:.3f}",
                  f"{m['peak_over_mvc']:.2f} ({m['peak_angle']:+.1f}°)"] if m else ["—"] * 3
        lines.append(f"| {v} | " + " | ".join(cells) + " |")
    mvc = [r["isokinetic"][SPEEDS[0]]["mvc_nm"] for r in ps.values() if SPEEDS[0] in r["isokinetic"]]
    if mvc:
        lines += ["", f"Maximal isometric torque of the people (N·m): {span(mvc, 1)}; of the Hill TA at −15°: "
                  f"{ms['isokinetic'].get(SPEEDS[0], {}).get('mvc_nm', math.nan):.2f} N·m."]

    lines += ["", "## Maximal torque against the angle (ReMoto)", "",
              "| angle (°) | " + " | ".join(f"{k} (N·m; relative)" for k in ms["angles"]) + " |",
              "|---|" + "---|" * len(ms["angles"])]
    for a in ANGLES:
        cells = [f"{c[a]['nm']:.2f}; {c[a]['relative']:.2f}" if a in c else "—" for c in ms["angles"].values()]
        lines.append(f"| {a:+d} | " + " | ".join(cells) + " |")
    ai = pj.get("ankleimage", {})
    for task, subs in ai.items():
        angles = sorted({a for s in subs.values() for a in map(int, s)})
        lines += ["", f"AnkleImage, {task}: the peak of each trial (V), by angle of the pedal (file name)", "",
                  "| subject | " + " | ".join(f"{a:+d}" for a in angles) + " |", "|---|" + "---|" * len(angles)]
        for sub, by_angle in subs.items():
            cells = []
            for a in angles:
                trials = [t for t in by_angle.get(str(a), []) if "_trial" in t["file"]]
                cells.append(span([t["peak_v"] for t in trials]) if trials else "—")
            lines.append(f"| {sub} | " + " | ".join(cells) + " |")

    cz = pj.get("crouzier", {})
    lines += ["", "## The share of the heads of the triceps surae (RMS in % of the maximal contraction)", "",
              "| level | people GM | people GL | people SOL | ReMoto MG | ReMoto LG | ReMoto SOL "
              "| ReMoto torque (% MVC) |",
              "|---|---|---|---|---|---|---|---|"]
    for lv in TRICEPS_LEVELS:
        kind = "ramp"
        p = {m: [cz[s][kind][str(lv)][m] for s in cz if str(lv) in cz[s].get(kind, {})] for m in ("GM", "GL", "SOL")}
        m = ms["triceps"].get(lv, [])
        cells = [span(p[x], 1) if p[x] else "—" for x in ("GM", "GL", "SOL")]
        cells += [span([r[x] for r in m], 1) if m else "—" for x in ("MG", "LG", "SOL")]
        cells.append(span([r["torque_pct"] for r in m], 1) if m else "—")
        lines.append(f"| {lv}% | " + " | ".join(cells) + " |")
    hold = {m: [cz[s]["hold"]["20"][m] for s in cz if "hold" in cz[s]] for m in ("GM", "GL", "SOL")}
    if hold["GM"]:
        lines += ["", "People, the plateau at 20%: " + ", ".join(f"{m} {span(v, 1)}" for m, v in hold.items())
                  + "; median [first and third quartiles] on the ramp: "
                  + "; ".join(f"{lv}%: " + ", ".join(f"{m} {quartiles([cz[s]['ramp'][str(lv)][m] for s in cz])}"
                                                    for m in ("GM", "GL", "SOL")) for lv in TRICEPS_LEVELS) + "."]

    (folder / f"report-{args.maximum}.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    (folder / f"summary-{args.maximum}.json").write_text(json.dumps({"people": ps, "model": ms}, indent=1, default=float) + "\n",
                                         encoding="utf-8")
    print("\n".join(lines))


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("command", choices=["run", "people", "report"])
    p.add_argument("--out", required=True)
    p.add_argument("--parts", nargs="+", choices=["levels", "sine", "isokinetic", "angles", "triceps"],
                   default=["levels", "sine", "isokinetic", "angles", "triceps"])
    p.add_argument("--seeds", type=int, nargs="+", default=[1, 2, 3, 4, 5])
    p.add_argument("--maximum", choices=list(MAXIMA), default="whole",
                   help="the 100%% of ReMoto: the whole pool active (in A11 the tract at 2000 spikes/s), or the tract at 250 (%(default)s)")
    p.add_argument("--keep-runs", action="store_true")
    p.add_argument("--jar")
    p.add_argument("--java")
    p.add_argument("--bradford")
    p.add_argument("--crouzier")
    p.add_argument("--ankleimage")
    args = p.parse_args(argv)
    CAL.update(MAXIMA[args.maximum])
    if hasattr(sys.stdout, "reconfigure"):  # a console that cannot print "−" or "°" prints "?"
        sys.stdout.reconfigure(errors="replace")
    if args.command == "run":
        run(args)
    elif args.command == "people":
        people(args)
    else:
        report(args)


if __name__ == "__main__":
    main()
