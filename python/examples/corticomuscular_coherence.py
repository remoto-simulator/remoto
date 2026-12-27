"""The descending command as a latent input: corticomuscular coherence, the coherence between
cumulative spike trains and the variability of the force of the tibialis anterior (issue #101).

No descending spike train of a person is open. What is open is the EEG together with the HD-EMG of
the tibialis anterior during steady contractions (Zicher et al., Maribor, DKUM 96397, CC BY 4.0;
``datasets/zicher2025.md``), from which three measures of the common input come: the coherence
between the EEG and the cumulative spike train (CST) of the decomposed motor units, the coherence
between the CSTs of two groups of those units (issue #95) and the variability of the force. This
file measures the three in the people and in ReMoto, with an oscillation in the beta band (15 to
30 Hz) and a slow common modulation added to the command:

    python python/examples/corticomuscular_coherence.py people --out FOLDER --zicher DIR
    python python/examples/corticomuscular_coherence.py run    --out FOLDER
    python python/examples/corticomuscular_coherence.py report --out FOLDER
    python python/examples/corticomuscular_coherence.py search --out FOLDER

``people`` decomposes each file of ``DIR`` (``S1.zip`` to ``S7.zip`` as the repository gives them,
or their folders) and keeps one JSON record per file in ``FOLDER/people/`` and its spike times in an
``.npz`` beside it; it can be stopped and started again. ``run`` simulates what is missing and keeps
one record per run in ``FOLDER/records-MAXIMUM/`` (with ``--keep``, it keeps the outputs named of each
run, with the SHA-256 of all of them in ``outputs.sha256``). ``report`` writes
``FOLDER/report-MAXIMUM.md`` and ``FOLDER/summary-MAXIMUM.json``. ``search`` is a trial of ``pyremoto.calibrate`` on the case of the grid (issue
#153): as many runs as the grid, at 20% MVC with seed 1, in which the calibration chooses the rate,
the order and the two depths against the medians of the people; it needs neither the dataset nor the
other steps, keeps one record per run in ``FOLDER/search-MAXIMUM/`` and writes its ``report.md``. MAXIMUM is that of the
option ``--maximum``, below.

**The people.** Seven men, the right tibialis anterior, isometric dorsiflexion with the knee at 75°
and the foot at 30° of plantarflexion, trapezoids of 10 s up, 60 s held and 10 s down at 15, 20, 25
and 30% MVC, two of each; four grids of 64 electrodes at 2048 Hz and 31 EEG channels at 1 kHz,
synchronized by a common trigger.

- *The plateau*: from the protocol, the force, low-pass filtered at 1 Hz, crosses half of the way
  from rest (the median of the first 5 s) to its 95th percentile in the middle of each ramp of 10 s;
  the hold runs from 5 s after the first crossing to 5 s before the last, less 2 s at each end.
- *The decomposition* (after Negro et al. 2016): the channels whose SD is below 0.3 or above 3 times
  the median are left out, the rest band-passed from 20 to 500 Hz (order 2, zero phase), extended
  with delays to 1000 rows and whitened (the eigenvalues above the mean of the lower half). Over the
  middle 20 s of the plateau, from up to 200 starting points drawn among the samples of high
  activity, FastICA (contrast x³/3, orthogonal to every vector already found) and then the mean of
  the whitened data at the spikes, while the silhouette (SIL) rises. A spike is a peak of y·|y| at
  least 10 ms after the last, in the upper of two k-means clusters of the peaks; a unit counts with
  a SIL (squared distances) of at least 0.9, 4 to 35 spikes/s and a CoV of the intervals below 0.4.
  The separation vector found is applied to the whole plateau and the spikes found again there
  (same rules); two units with more than 30% of their spikes within 0.5 ms of each other, at some
  lag up to 10 ms, are one, the one of higher SIL kept.
- *The EEG*: the Laplacian of Cz, Cz less the mean of FC1, FC2, CP1 and CP2, put on the time of the
  EMG by a straight line through the triggers that the two systems share (of the lines through two pairs
  of triggers with a slope within 1% of 1, the one that pairs the most within 20 ms; a file where
  fewer than 5 pair has no EEG measure). If the EEG of a file does not pair, that of the other
  contraction at the same level is tried: in four files the EEG of the two contractions is swapped.

**The runs**: the public scenario A11 (``legacy-trapezoid-ta``), its tract ``CM_flex`` (400
gamma axons, order 4) at the rate that gives the level by the calibration of ``--maximum``, as a
``series`` signal on the rate (``MOD_TYPE`` ``rate``, ``MEAN`` 0) of points every 2 ms:
``rate · (1 + d · s(t) + b · β(t))``, where ``s`` is Gaussian noise low-pass filtered at 5 Hz and
``β`` Gaussian noise band-pass filtered from 15 to 30 Hz (4th-order Butterworth, zero phase), each
with unit SD over the run and drawn from the seed of the run (1 s longer at each end, and cut). The
plateau is in the series because the engine reads ``MEAN`` as a whole number of ms (7.06 runs as
7, 142.9 spikes/s), as the original database stored it. ``d`` is the depth of the slow common
modulation of issue #95 and ``b`` that of the beta oscillation; ``order`` replaces the order of the
tract (``tractStd``). A modulation or another order moves the mean torque, so the rate of such a
run comes from short runs of 6 s (the torque from 2 to 6 s): one at the calibrated rate, the rate
moved by the difference between the calibrated rates of the level and of the torque it gave, and, if
a second one at that rate still misses the level by more than 1% MVC, moved once more in the same
way. 32 s, step 0.05 ms, measured from 2 to 32 s. ``β`` is ReMoto's stand-in for the EEG: it is the
oscillation itself, with no noise of measurement and nothing else of the cortex.

**The maximum** (``--maximum``). No command up to 2000 spikes/s makes all the units of A11 fire, so it has
no maximal contraction by the definition of section 46 of ``MODEL-NOTES.md``. By default the 100% is the
torque with the tract at 2000 spikes/s, 48.42 N·m, where 38 to 44 of its 50 FF units fire. With
``--maximum 250`` it is the torque with the tract at 250 spikes/s, 17.46 N·m, which leaves most of the
fast units silent: a level in % of it is 0.36 of that level. Each keeps its own records and its own report.

These torques, and the rate of the tract at each level, are of the engine of 4.12.0. Until 4.11.0 they
were 51.33 N·m, the whole pool at 850 spikes/s, and 18.97: the tables of section 26 have the second.

**The measures**, the same code in both:

- the force: ``steady`` (25 Hz, detrended), its CV; in the people the force less the rest;
- the units: the median of their rates and of the CoV of their intervals (those below 250 ms);
- the coherence of two CSTs (``cumulative_coherence`` of pyremoto): two groups of half of the units,
  100 draws, windows of 1 s with a Hann taper and no overlap, its mean from 1 to 5 Hz and from 15 to
  30 Hz. ReMoto takes as many units per group as the median of the people at the level;
- the coherence of the EEG (in ReMoto, ``β``) with the CST of all the units of the people (in
  ReMoto, as many units, drawn 100 times): the same windows, the mean from 15 to 30 Hz, and the
  level that one estimate passes by chance 5% of the time, 1 − 0.05^(1/(L − 1)) for L windows. In
  the people a window whose RMS of the EEG is above 3 times the median is left out, in both;
- the control of the decomposition (``report``): the coherence of two CSTs of the people from 100 to
  250 Hz, where units are not expected to be coherent, against 1/L.

It needs pyremoto with the extra ``analysis`` (SciPy) and ``remoto-cli.jar`` (``REMOTO_JAR``, or
``--jar``).
"""
from __future__ import annotations

import argparse
import gzip
import hashlib
import io
import json
import math
import shutil
import sys
import zipfile
from pathlib import Path

import numpy as np
from scipy import io as sio
from scipy import signal

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto import (Run, Scenario, calibrate, common_modulation, cumulative_coherence, relative_error,  # noqa: E402
                      run_local, set_descending_command, steady, sweep_local)
from pyremoto.output_names import file_name  # noqa: E402

SCENARIOS = Path(__file__).resolve().parents[2] / "scenarios"

LEVELS = (15, 20, 25, 30)
LOW_HZ, BETA_HZ, HIGH_HZ = (1.0, 5.0), (15.0, 30.0), (100.0, 250.0)
DRAWS = 100
WINDOW_MS = 1000.0
DECOMP_S = 20.0
ROWS = 1000
SIL_MIN, RATE_HZ, COV_MAX = 0.9, (4.0, 35.0), 0.4
EEG_LAPLACIAN = ("Cz", ("FC1", "FC2", "CP1", "CP2"))
EEG_REJECT = 3.0

TRACT = "CM_flex"
# The calibration of each maximum: the torque that is 100% (N·m); the rate of the tract (spikes/s) and the
# mean |torque| from 2 to 5 s in % of it (seeds 1 to 3); and the rates that ``search`` may choose.
MAXIMA = {
    "whole": {"TA_MVC_NM": 48.42,
              "TA_GRID": [(62.5, 0.0), (80, 0.04), (100, 0.99), (120, 3.54), (140, 7.49), (150, 9.76), (160, 11.79),
                          (180, 16.15), (200, 21.22), (220, 26.41), (250, 34.97), (300, 43.91), (350, 48.68),
                          (400, 52.0), (500, 57.47), (600, 61.27), (800, 70.68), (1000, 77.79)],
              "SEARCH_RATE_HZ": (190.0, 210.0)},
    "250": {"TA_MVC_NM": 17.46,
            "TA_GRID": [(62.5, 0.0), (80, 0.12), (100, 2.75), (120, 9.82), (140, 20.77), (150, 27.06), (160, 32.7),
                        (180, 44.79), (200, 58.86), (220, 73.24), (250, 96.98)],
            "SEARCH_RATE_HZ": (130.0, 150.0)},
}
CALIBRATED_SINCE = "inj1"  # the last suffix of the engine of 4.12.0, which the calibration was made with
CAL = dict(MAXIMA["whole"])  # the one in use: ``main`` puts there the one asked for
RUN_MS, RUN_WINDOW = 32000.0, (2000.0, 32000.0)
PROBE_MS, PROBE_WINDOW = 6000.0, (2000.0, 6000.0)
SERIES_STEP_MS = 2.0
GRID_LEVEL = 20
# (d, b, order): the depths at the order of the tract as published, and the order at four of their points
GRID = [(d, b, 4.0) for d in (0.0, 0.01, 0.02, 0.05) for b in (0.0, 0.025, 0.05, 0.1)] + \
       [(d, b, k) for k in (1.0, 10.0) for d in (0.0, 0.02) for b in (0.0, 0.05)]
LEVEL_TOLERANCE = 1.0  # % MVC: a second short run when the first one misses the level by more
LEVEL_SEEDS = (1, 2, 3, 4, 5)
GROUPS = (3, 5, 7, 10, 14, 20)
TOTALS = (5, 10, 14, 20, 28, 40)

# The search: the people at 20% MVC, as the table of section 26.2 of MODEL-NOTES.md gives them (the
# lowest, the first quartile, the median, the third quartile and the highest of the seven), the
# targets (the medians, at the median number of units per group) and the ranges of the grid.
PEOPLE_20 = {"force_cv": (1.16, 1.30, 1.36, 2.00, 2.57), "cst_low": (0.15, 0.44, 0.62, 0.69, 0.76),
             "cst_beta": (0.06, 0.13, 0.32, 0.38, 0.55)}
PEOPLE_20_UNITS, PEOPLE_20_PER_GROUP, PEOPLE_20_EEG = 26, 12, 0.086
SEARCH_TRIALS = len(GRID)
SEARCH_SPACE = {"order": (1.0, 10.0), "slow_depth": (0.0, 0.05), "beta_depth": (0.0, 0.1)}  # and SEARCH_RATE_HZ
SEARCH_SEEDS = (1, 2, 3)  # that of the search, and those that the best command runs again with
SEARCH_LEVEL_WEIGHT = 5.0  # the level is a condition of the comparison: 1% MVC off it costs 0.25


# ---------------------------------------------------------------------------- shared measures


def band_mean(freqs: np.ndarray, values: np.ndarray, band: tuple[float, float]) -> float:
    k = (freqs >= band[0]) & (freqs <= band[1])
    return float(np.mean(values[k]))


def signal_coherence(x: np.ndarray, cst: np.ndarray, keep: np.ndarray | None = None) -> dict:
    """The coherence of a signal with a CST, both at 1 kHz from the same instant: windows of 1 s, Hann,
    no overlap, the mean removed in each; ``keep`` says which windows count."""
    n = int(WINDOW_MS)
    segments = min(x.size, cst.size) // n
    rows = np.arange(segments)[:, None] * n + np.arange(n)[None, :]
    if keep is not None:
        rows = rows[keep[:segments]]
    taper = np.hanning(n)
    fx = np.fft.rfft((x[rows] - x[rows].mean(1, keepdims=True)) * taper, axis=1)
    fc = np.fft.rfft((cst[rows] - cst[rows].mean(1, keepdims=True)) * taper, axis=1)
    sxx, scc = (np.abs(fx) ** 2).mean(0), (np.abs(fc) ** 2).mean(0)
    with np.errstate(invalid="ignore", divide="ignore"):
        coh = np.abs((fx * np.conj(fc)).mean(0)) ** 2 / (sxx * scc)
    freqs = np.fft.rfftfreq(n, 1e-3)
    return {"beta": band_mean(freqs, coh, BETA_HZ), "low": band_mean(freqs, coh, LOW_HZ),
            "segments": int(rows.shape[0]), "level": 1.0 - 0.05 ** (1.0 / (rows.shape[0] - 1)),
            "spectrum": coh}


def cst_of(trains_ms: list[np.ndarray], from_ms: float, bins: int) -> np.ndarray:
    k = np.concatenate([np.floor(t - from_ms).astype(np.int64) for t in trains_ms]) if trains_ms else np.zeros(0, int)
    return np.bincount(k[(k >= 0) & (k < bins)], minlength=bins).astype(float)


def unit_statistics(trains_ms: list[np.ndarray]) -> dict:
    rates, covs = [], []
    for t in trains_ms:
        isi = np.diff(t)
        isi = isi[isi < 250.0]
        if isi.size > 5:
            rates.append(1000.0 / float(np.mean(isi)))
            covs.append(float(np.std(isi) / np.mean(isi)))
    return {"rate": float(np.median(rates)) if rates else math.nan,
            "cov": float(np.median(covs)) if covs else math.nan}


def cst_coherence(trains_ms: list[np.ndarray], a: float, b: float, units: int | None, seed: int) -> dict:
    c = cumulative_coherence(trains_ms, a, b, units=units, draws=DRAWS, seed=seed)
    return {"low": c.mean(*LOW_HZ), "beta": c.mean(*BETA_HZ), "units": c.units, "segments": c.segments,
            "level": c.confidence_level}


# ---------------------------------------------------------------------------- the people


def read_mat(source: Path, member: str | None) -> dict:
    if member is None:
        return sio.loadmat(source)
    with zipfile.ZipFile(source) as z:
        return sio.loadmat(io.BytesIO(z.read(member)))


def files_of(folder: Path) -> list[tuple[str, int, int, Path, str | None]]:
    """(subject, level, repetition, source, member) of every file, from zips or extracted folders."""
    out = []
    for s in range(1, 8):
        z, d = folder / f"S{s}.zip", folder / f"S{s}"
        for lv in LEVELS:
            for rep in (1, 2):
                name = f"{lv}_{rep}.mat"
                if (d / name).exists():
                    out.append((f"S{s}", lv, rep, d / name, None))
                elif z.exists():
                    out.append((f"S{s}", lv, rep, z, f"S{s}/{name}"))
    return out


def plateau(force: np.ndarray, fs: float) -> tuple[int, int, float]:
    """The hold of the trapezoid, from the protocol: the force, low-pass filtered at 1 Hz, crosses half
    of the way from rest (the median of the first 5 s) to its 95th percentile in the middle of each
    ramp of 10 s, so the hold runs from 5 s after the first crossing to 5 s before the last; 2 s more
    are left out at each end."""
    f = signal.filtfilt(*signal.butter(2, 1.0 / (fs / 2)), force)
    rest = float(np.median(f[:int(5 * fs)]))
    half = rest + 0.5 * (float(np.percentile(f, 95)) - rest)
    above = np.flatnonzero(f > half)
    return int(above[0] + 7 * fs), int(above[-1] - 7 * fs), rest


def kmeans2(v: np.ndarray) -> tuple[np.ndarray, np.ndarray]:
    c = np.array([v.min(), v.max()], dtype=float)
    lab = np.zeros(v.size, bool)
    for _ in range(50):
        lab = np.abs(v - c[1]) < np.abs(v - c[0])
        if lab.all() or not lab.any():
            break
        new = np.array([v[~lab].mean(), v[lab].mean()])
        if np.allclose(new, c):
            break
        c = new
    return lab, c


def spikes_of(y: np.ndarray, fs: float) -> tuple[np.ndarray, float]:
    if np.mean(y ** 3) < 0:
        y = -y
    s = y * np.abs(y)
    peaks, _ = signal.find_peaks(s, distance=max(1, int(0.01 * fs)))
    if peaks.size < 10:
        return peaks[:0], 0.0
    h = s[peaks]
    lab, c = kmeans2(h)
    within, between = np.sum((h[lab] - c[1]) ** 2), np.sum((h[lab] - c[0]) ** 2)
    return peaks[lab], float((between - within) / max(within, between)) if max(within, between) > 0 else 0.0


def cov_isi(spikes: np.ndarray, fs: float) -> float:
    isi = np.diff(spikes) / fs
    isi = isi[isi < 0.25]
    return float(np.std(isi) / np.mean(isi)) if isi.size > 5 else math.inf


def accepted(spikes: np.ndarray, sil: float, seconds: float, fs: float) -> bool:
    rate = spikes.size / seconds
    return sil >= SIL_MIN and RATE_HZ[0] <= rate <= RATE_HZ[1] and cov_isi(spikes, fs) < COV_MAX


def decompose(x: np.ndarray, fs: float, seg: tuple[int, int], seed: int = 1) -> tuple[list[dict], dict]:
    """The units of ``x`` (channels × samples, filtered): found over ``seg``, then over all of ``x``."""
    lags = int(math.ceil(ROWS / x.shape[0]))
    n = x.shape[1] - lags + 1

    def extended(a: int, b: int) -> np.ndarray:
        return np.vstack([x[:, a + k:b + k] for k in range(lags)]).astype(np.float32)

    xe = extended(seg[0], min(seg[1], n))
    mean = xe.mean(axis=1, keepdims=True)
    xe -= mean
    lam, e = np.linalg.eigh(((xe @ xe.T) / xe.shape[1]).astype(np.float64))
    keep = lam > np.mean(lam[:lam.size // 2])
    white = (e[:, keep] / np.sqrt(lam[keep])).T.astype(np.float32)
    z = white @ xe
    del xe
    act = np.sum(z * z, axis=0)
    rng = np.random.default_rng(seed)
    start = np.flatnonzero((act > np.percentile(act, 90)) & (act < np.percentile(act, 99.9)))
    rng.shuffle(start)
    used = np.zeros(z.shape[1], bool)
    basis = np.zeros((z.shape[0], 0), np.float32)
    found, tried, fails = [], 0, 0
    seconds = z.shape[1] / fs
    for t in start:
        if tried >= 200 or fails >= 60:
            break
        if used[t]:
            continue
        used[max(0, t - int(0.02 * fs)):t + int(0.02 * fs)] = True
        tried += 1
        w = z[:, t] - basis @ (basis.T @ z[:, t])
        w /= np.linalg.norm(w)
        for _ in range(40):
            y = w @ z
            new = (z @ (y * y)) / z.shape[1] - 2.0 * y.mean() * w
            new -= basis @ (basis.T @ new)
            new /= np.linalg.norm(new)
            done = abs(abs(float(new @ w)) - 1.0) < 1e-4
            w = new
            if done:
                break
        basis = np.hstack([basis, w[:, None]])
        y = w @ z
        if np.mean(y ** 3) < 0:
            w, y = -w, -y
        sp, sil = spikes_of(y, fs)
        for _ in range(10):
            if sp.size < 20:
                break
            w2 = z[:, sp].mean(axis=1)
            w2 /= np.linalg.norm(w2)
            sp2, sil2 = spikes_of(w2 @ z, fs)
            if sil2 <= sil:
                break
            w, sp, sil = w2, sp2, sil2
        if accepted(sp, sil, seconds, fs):
            found.append(w)
            r = w - basis @ (basis.T @ w)
            basis = np.hstack([basis, (r / np.linalg.norm(r))[:, None]])
            fails = 0
        else:
            fails += 1
    # the vectors over the whole recording: y = (whitening' w)' (extended x − mean)
    units = []
    filters = np.stack([white.T @ w for w in found]) if found else np.zeros((0, white.shape[1]), np.float32)
    total = x.shape[1] - lags + 1
    for f in filters:
        y = np.zeros(total)
        for k in range(lags):
            part = f[k * x.shape[0]:(k + 1) * x.shape[0]]
            y += part @ x[:, k:k + total] - float(part @ mean[k * x.shape[0]:(k + 1) * x.shape[0], 0])
        sp, sil = spikes_of(y, fs)
        if accepted(sp, sil, total / fs, fs):
            units.append({"spikes": sp, "sil": sil})
    return dedupe(units, fs), {"tried": tried, "found": len(found), "lags": lags, "dims": int(keep.sum())}


def dedupe(units: list[dict], fs: float) -> list[dict]:
    keep: list[dict] = []
    tol, lag_max = max(1, int(round(0.0005 * fs))), int(0.01 * fs)
    for u in sorted(units, key=lambda u: -u["sil"]):
        if not any(shared(u["spikes"], k["spikes"], tol, lag_max) > 0.3 * min(u["spikes"].size, k["spikes"].size)
                   for k in keep):
            keep.append(u)
    return keep


def shared(a: np.ndarray, b: np.ndarray, tol: int, lag_max: int) -> int:
    best = 0
    for lag in range(-lag_max, lag_max + 1):
        i = np.searchsorted(b, a + lag)
        near = np.minimum(np.abs(b[np.clip(i, 0, b.size - 1)] - (a + lag)),
                          np.abs(b[np.clip(i - 1, 0, b.size - 1)] - (a + lag)))
        best = max(best, int(np.sum(near <= tol)))
    return best


def eeg_on_emg_time(d: dict, emg_fs: float) -> tuple[np.ndarray, np.ndarray, float, int] | None:
    """The Laplacian of Cz, its times on the clock of the EMG (s), the largest residual of the line
    through the triggers (ms) and how many triggers it went through; None when fewer than 5 triggers
    of the two systems pair."""
    labels = [str(c[0][0]) for c in d["eegChannelLabels"]]
    eeg = d["eeg"].astype(float)
    centre, ring = EEG_LAPLACIAN
    lap = eeg[labels.index(centre)] - np.mean([eeg[labels.index(c)] for c in ring], axis=0)
    trig = d["emgRefTriggerSignal"].ravel()
    u = (np.flatnonzero(np.diff((trig > (trig.max() + trig.min()) / 2).astype(int)) == 1) + 1) / emg_fs
    fse = float(d["fSampEEG"].ravel()[0])
    marks = np.sort(d["eegTriggerSignalSample"].ravel().astype(float)) / fse
    e = marks[np.r_[True, np.diff(marks) > 0.1]]  # a pulse is marked twice, 1 ms apart
    # the pulses come at irregular intervals of 5 to 7 s and the two clocks differ by a fraction of a
    # percent: of the lines through two pairs of pulses with a slope within 1% of 1, the one that pairs
    # the most pulses within 20 ms pairs them all, and a pulse missing in one system is left out
    def paired(slope, icept):
        k = np.abs(u[:, None] - slope * e[None, :] - icept).argmin(axis=1)
        return np.flatnonzero(np.abs(u - slope * e[k] - icept) < 0.02), k

    best = (np.zeros(0, int), None)
    for a in range(u.size):
        for b in range(e.size):
            for a2 in range(a + 1, u.size):
                for b2 in range(b + 1, e.size):
                    slope = (u[a2] - u[a]) / (e[b2] - e[b])
                    if abs(slope - 1.0) < 0.01:
                        i, k = paired(slope, u[a] - slope * e[b])
                        if i.size > best[0].size:
                            best = (i, k)
    i, k = best
    if i.size < 5:
        return None
    slope, icept = np.polyfit(e[k[i]], u[i], 1)
    resid = u[i] - (slope * e[k[i]] + icept)
    return lap, slope * np.arange(lap.size) / fse + icept, float(1000 * np.max(np.abs(resid))), int(i.size)


EEG_KEYS = ("eeg", "eegChannelLabels", "fSampEEG", "eegTriggerSignalSample")


def measure_file(source: Path, member: str | None,
                 other: tuple[Path, str | None] | None = None) -> tuple[dict, list[np.ndarray]]:
    """The measures of one contraction. ``other`` is the file of the other contraction at the same
    level: if the trigger of the EEG of this file does not pair with that of its EMG, the EEG of the
    other file is tried (in two pairs of files of the dataset the EEG of the two contractions is
    swapped, and its trigger pairs with the EMG of the other file)."""
    d = read_mat(source, member)
    cells = d["emg"]
    x = np.vstack([cells[i, j].ravel() for j in range(cells.shape[1]) for i in range(cells.shape[0])
                   if cells[i, j].size]).astype(float)
    fs = float(d["fSampEMG"].ravel()[0])
    force = d["emgRefAux"].ravel().astype(float)
    a, b, rest = plateau(force, fs)
    sd = np.std(x, axis=1)
    good = (sd > 0.3 * np.median(sd)) & (sd < 3 * np.median(sd))
    xf = signal.filtfilt(*signal.butter(2, [20 / (fs / 2), 500 / (fs / 2)], "band"), x[good], axis=1)[:, a:b]
    mid, half = (b - a) // 2, int(DECOMP_S * fs / 2)
    units, info = decompose(xf, fs, (mid - half, mid + half))
    trains = [1000.0 * (a + u["spikes"]) / fs for u in units]
    from_ms, to_ms = 1000.0 * a / fs, 1000.0 * b / fs
    record = {"plateau_s": [a / fs, b / fs], "channels": int(good.sum()), **info, "units": len(units),
              "sil": [round(u["sil"], 4) for u in units], **unit_statistics(trains)}
    t = np.arange(force.size) / fs * 1000.0
    st = steady((t, force - rest), from_ms, to_ms)
    record["force"] = {"cv_pct": 100.0 * st.cv, "mean": st.mean}
    if len(units) >= 2:
        record["cst"] = cst_coherence(trains, from_ms, to_ms, None, 1)
    aligned = eeg_on_emg_time(d, fs)
    if aligned is None and other is not None:
        d2 = read_mat(*other)
        aligned = eeg_on_emg_time({**d, **{k: d2[k] for k in EEG_KEYS}}, fs)
        if aligned is not None:
            record["eeg_from_other_file"] = True
    if aligned is None:
        record["eeg_unpaired"] = True
        return record, trains
    lap, te, resid, pulses = aligned
    grid = np.arange(from_ms, to_ms, 1.0)
    eeg = np.interp(grid / 1000.0, te, lap)
    bins = grid.size
    cst = cst_of(trains, from_ms, bins)
    n = int(WINDOW_MS)
    rms = np.sqrt(np.mean(signal.detrend(eeg[:bins // n * n].reshape(-1, n), axis=1) ** 2, axis=1))
    keep = rms <= EEG_REJECT * np.median(rms)
    if units:
        c = signal_coherence(eeg, cst, keep)
        record["eeg"] = {k: v for k, v in c.items() if k != "spectrum"}
        record["eeg"]["spectrum_15_30"] = [round(float(v), 4) for v in c["spectrum"][15:31]]
    record["eeg_trigger_residual_ms"] = resid
    record["eeg_trigger_pulses"] = pulses
    record["eeg_windows_rejected"] = int((~keep).sum())
    return record, trains


def people(args) -> None:
    out = Path(args.out) / "people"
    out.mkdir(parents=True, exist_ok=True)
    files = files_of(Path(args.zicher))
    where = {(f[0], f[1], f[2]): (f[3], f[4]) for f in files}
    for subject, lv, rep, source, member in files:
        name = f"{subject}-{lv}-{rep}"
        if (out / f"{name}.json").exists():
            continue
        print(name, flush=True)
        record, trains = measure_file(source, member, where.get((subject, lv, 3 - rep)))
        record.update(subject=subject, level=lv, repetition=rep)
        np.savez_compressed(out / f"{name}.npz", *[np.round(t, 3) for t in trains])
        (out / f"{name}.json").write_text(json.dumps(record, indent=1) + "\n", encoding="utf-8")


# ---------------------------------------------------------------------------- ReMoto


def ta_rate(percent: float) -> float:
    """The rate of the tract that gives ``percent`` of the MVC with no modulation."""
    rates, pcts = zip(*CAL["TA_GRID"])
    return float(np.interp(percent, pcts, rates))


def drive(seed: int) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
    """The times (ms), the slow signal s and the beta signal β of a run: drawn from its seed."""
    return common_modulation(seed, RUN_MS, SERIES_STEP_MS)


def scenario(rate: float, d: float, b: float, order: float, seed: int, duration_ms: float) -> Scenario:
    s = Scenario.load(SCENARIOS / "legacy-trapezoid-ta.json")
    s.duration_ms = duration_ms
    s.table("CONFIGURATION").set({"TFIN": duration_ms})
    # MEAN is read as a whole number of ms, as the original database stored it (7.06 runs as 7 ms,
    # 142.9 spikes/s): the plateau goes into the series with the rest, and MEAN to 0
    if s.table("NEURON_TYPE").set({"MEAN": 0}, CD_NUCLEUS="DT", CD_NEURON_TYPE=TRACT) != 1:
        raise SystemExit(f"no tract {TRACT}")
    s.table("DESCENDING_COMMANDS").set({"CD_SIGNAL": "series", "MOD_TYPE": "rate", "TINI": 0,
                                        "TFIN": duration_ms, "AMP": 0, "WIDTH": 0},
                                       CD_NUCLEUS="DT", CD_NEURON_TYPE=TRACT)
    t, slow, beta = drive(seed)
    keep = t <= duration_ms
    values = rate * (1.0 + d * slow[keep] + b * beta[keep])
    s.settings.setdefault("tractSeries", {})[f"DT:{TRACT}"] = [[float(a), round(float(v), 4)]
                                                               for a, v in zip(t[keep], values)]
    std = s.settings.get("tractStd") or {}
    if isinstance(std, str):
        std = json.loads(std.replace("'", '"'))
    std[f"DT:{TRACT}"] = order
    s.settings["tractStd"] = std
    return s


def cases(commands: list[tuple[float, float, float]]) -> list[tuple[str, dict]]:
    out = [(f"grid-d{d:g}-b{b:g}-k{k:g}", {"level": GRID_LEVEL, "d": d, "b": b, "order": k, "seed": 1})
           for d, b, k in GRID]
    for d, b, k in commands:
        for lv in LEVELS:
            for seed in LEVEL_SEEDS:
                if lv == GRID_LEVEL and seed == 1:
                    continue
                out.append((f"level{lv}-d{d:g}-b{b:g}-k{k:g}-s{seed}",
                            {"level": lv, "d": d, "b": b, "order": k, "seed": seed}))
    return out


def torque_of(result, a: float, b: float):
    tq = result.series("torque")
    return steady((np.asarray(tq.times_ms, float), 100.0 * np.abs(np.asarray(tq.values, float)) / CAL["TA_MVC_NM"]), a, b)


def units_of(result, a: float, b: float) -> list[np.ndarray]:
    """The units that a decomposition would keep: 4 to 35 spikes/s and a CoV below 0.4 in the window."""
    out = []
    for t in result.spikes("spikes-TA").trains:
        t = t[(t >= a) & (t < b)]
        isi = np.diff(t)
        isi = isi[isi < 250.0]
        if RATE_HZ[0] <= 1000.0 * t.size / (b - a) <= RATE_HZ[1] and isi.size > 5 \
                and np.std(isi) / np.mean(isi) < COV_MAX:
            out.append(t)
    return out


def measure_run(result, seed: int) -> dict:
    a, b = RUN_WINDOW
    units = units_of(result, a, b)
    st = torque_of(result, a, b)
    u = unit_statistics(units)
    out = {"torque_mean_pct": st.mean, "torque_cv_pct": 100.0 * st.cv, "units": len(units),
           "unit_rate": u["rate"], "cov": u["cov"], "cst": {}, "beta_cst": {}}
    for n in GROUPS:
        if 2 * n <= len(units):
            out["cst"][str(n)] = cst_coherence(units, a, b, n, 1)
    if len(units) >= 2:
        out["cst"]["half"] = cst_coherence(units, a, b, None, 1)
    t, _, beta = drive(seed)
    grid = np.arange(a, b, 1.0)
    bsig = np.interp(grid, t, beta)
    rng = np.random.default_rng(seed)
    for n in TOTALS:
        if n <= len(units):
            out["beta_cst"][str(n)] = float(np.mean([
                signal_coherence(bsig, cst_of([units[i] for i in rng.choice(len(units), n, replace=False)],
                                              a, grid.size))["beta"] for _ in range(DRAWS)]))
    if units:
        whole = signal_coherence(bsig, cst_of(units, a, grid.size))
        out["beta_cst"]["all"] = whole["beta"]
        out["beta_level"] = whole["level"]
    return out


def keep_only(run_dir: Path, keep: list[str]) -> None:
    """Write ``outputs.sha256`` (the SHA-256 of every output, decompressed, and its name) and delete
    the outputs not named in ``keep``; ``config.json`` and ``manifest.json`` stay."""
    keep = [file_name(name) for name in keep]
    lines = []
    for f in sorted(p for p in (run_dir / "results").iterdir() if p.name.endswith(".csv.gz")):
        h = hashlib.sha256()
        with gzip.open(f, "rb") as fh:
            for chunk in iter(lambda: fh.read(1 << 20), b""):
                h.update(chunk)
        lines.append(f"{h.hexdigest()}  {f.name}")
        if f.name[:-len(".csv.gz")] not in keep:
            f.unlink()
    (run_dir / "outputs.sha256").write_text("\n".join(lines) + "\n", encoding="ascii")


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
    commands = [(0.0, 0.0, 4.0)] + [tuple(float(v) for v in c.split(",")) for c in args.command or []]
    for name, p in cases(commands):
        record = records / f"{name}.json"
        if record.exists():
            current(record)
            continue
        print(name, flush=True)
        rate, probe = ta_rate(p["level"]), []
        if p["d"] or p["b"] or p["order"] != 4.0:
            # the modulation, or another order, moves the mean torque: a short run at the calibrated rate, the rate moved
            # by the difference between the calibrated rates of the target and of what it gave, and,
            # if a second short run at that rate still misses the level, moved once more in the same way
            # (the slope of the calibration, not that of two short runs, whose torques are noisy)
            rates, pcts = zip(*CAL["TA_GRID"])

            def short(r: float) -> float:
                res = run_local(scenario(r, p["d"], p["b"], p["order"], p["seed"], PROBE_MS),
                                folder / f"runs-{args.maximum}" / f"{name}-probe", seed=p["seed"], jar=args.jar, java=args.java)
                got = torque_of(res, *PROBE_WINDOW).mean
                shutil.rmtree(folder / f"runs-{args.maximum}" / f"{name}-probe", ignore_errors=True)
                probe.append({"rate": r, "torque_mean_pct": got})
                return got

            target = ta_rate(p["level"])
            got0 = short(rate)
            r1 = max(rates[0], rate - (float(np.interp(got0, pcts, rates)) - target))
            got1 = short(r1)
            rate = r1
            if abs(got1 - p["level"]) > LEVEL_TOLERANCE:
                rate = max(rates[0], r1 - (float(np.interp(got1, pcts, rates)) - target))
        result = run_local(scenario(rate, p["d"], p["b"], p["order"], p["seed"], RUN_MS), folder / f"runs-{args.maximum}" / name,
                           seed=p["seed"], jar=args.jar, java=args.java)
        data = {"name": name, **p, "tract_rate": rate, "probe": probe, "engine": result.manifest.get("engineVersion"),
                **measure_run(result, p["seed"])}
        record.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")
        if args.keep:
            keep_only(folder / f"runs-{args.maximum}" / name, args.keep.split(","))
        elif not args.keep_runs:
            shutil.rmtree(folder / f"runs-{args.maximum}" / name, ignore_errors=True)


# ---------------------------------------------------------------------------- search


def search(args) -> None:
    """The calibration on the case of the grid: ``SEARCH_TRIALS`` runs, then the best command with the
    other two seeds. A run is kept under the hash of its scenario, so the search can be stopped and
    started again: the same call tries the same candidates."""
    folder = Path(args.out) / f"search-{args.maximum}"
    (folder / "records").mkdir(parents=True, exist_ok=True)
    a, b = (int(v) for v in RUN_WINDOW)
    group = PEOPLE_20_PER_GROUP
    level, cv = f"mean(torque,{a},{b})", f"cv(torque,{a},{b})"
    # the records of a search that already ran have these names, so they stay as they were
    low = f"coherence(disparos-TA,{a},{b},{LOW_HZ[0]:g},{LOW_HZ[1]:g},{group})"
    beta = f"coherence(disparos-TA,{a},{b},{BETA_HZ[0]:g},{BETA_HZ[1]:g},{group})"
    targets = {level: GRID_LEVEL / 100.0 * CAL["TA_MVC_NM"], cv: PEOPLE_20["force_cv"][2] / 100.0,
               low: PEOPLE_20["cst_low"][2], beta: PEOPLE_20["cst_beta"][2]}
    weights = {level: SEARCH_LEVEL_WEIGHT}

    def record(candidate: Scenario) -> dict:
        key = hashlib.sha256(candidate.to_json().encode("utf-8")).hexdigest()[:16]
        kept, out = folder / "records" / f"{key}.json", folder / "runs" / key
        if not kept.exists():
            # a design of one row, whose kept run has its manifest
            row = sweep_local(candidate, design=[{"seed": candidate.seed}], measures=list(targets), out=out,
                              keep_runs=True, jar=args.jar, java=args.java)[0]
            result = Run(out / "run-1")
            data = {"seed": candidate.seed, "engine": result.manifest.get("engineVersion"),
                    "measures": {name: row[name] for name in targets}, **measure_run(result, candidate.seed)}
            kept.write_text(json.dumps(data, indent=1) + "\n", encoding="utf-8")
            shutil.rmtree(out, ignore_errors=True)
        return current(kept)

    base = Scenario.load(SCENARIOS / "legacy-trapezoid-ta.json")
    base.duration_ms, base.seed = RUN_MS, 1
    base.table("CONFIGURATION").set({"TFIN": RUN_MS})
    # the trapezoid of the scenario goes out: the tract gets a constant rate, as in the grid
    base.table("DESCENDING_COMMANDS").set({"CD_SIGNAL": "none"}, CD_NUCLEUS="DT", CD_NEURON_TYPE=TRACT)
    set_descending_command(base, TRACT, rate_hz=ta_rate(GRID_LEVEL))

    def said(trial) -> None:
        print(trial.number, {k: round(v, 4) for k, v in trial.params.items()}, f"cost {trial.cost:.3f}", flush=True)

    found = calibrate(base, targets, tract=TRACT, space={"rate_hz": CAL["SEARCH_RATE_HZ"], **SEARCH_SPACE}, weights=weights, n_trials=args.trials,
                      simulate=lambda candidate: record(candidate)["measures"], progress=said)
    lines = ["| trial | seed | d | b | order | rate (spikes/s) | torque (% MVC) | force CV (%) | CST coh. 1–5 Hz "
             "| CST coh. 15–30 Hz | β–CST coh. | cost | cost, on the measures of the grid | in the range "
             "| in the middle half |", "|" + "---|" * 15]
    rows = []
    for trial, seed in [(t, base.seed) for t in found.trials] + [(found.trials[found.last_drop], s)
                                                                  for s in SEARCH_SEEDS if s != base.seed]:
        r = record(found.candidate(trial, seed=seed))
        got = {"force_cv": r["torque_cv_pct"], "cst_low": at_size(r["cst"], group, "low"),
               "cst_beta": at_size(r["cst"], group, "beta")}
        eeg = at_size(r["beta_cst"], PEOPLE_20_UNITS)
        # the cost of the grid: the same targets on the measures of the table of section 26.3
        grid = {level: r["torque_mean_pct"] / 100.0 * CAL["TA_MVC_NM"], cv: got["force_cv"] / 100.0, low: got["cst_low"],
                beta: got["cst_beta"]}
        flags = [PEOPLE_20[k][0] <= v <= PEOPLE_20[k][4] for k, v in got.items()] + [eeg >= PEOPLE_20_EEG]
        half = [PEOPLE_20[k][1] <= v <= PEOPLE_20[k][3] for k, v in got.items()]
        cost = relative_error(r["measures"], targets, weights=weights)
        rows.append({"trial": trial.number, "seed": seed, **trial.params, "cost": cost, "beta_cst_matched": eeg,
                     "cost_on_grid_measures": relative_error(grid, targets, weights=weights), **got, "inside": flags,
                     "middle": half, "torque_mean_pct": r["torque_mean_pct"], "units": r["units"],
                     "unit_rate": r["unit_rate"], "cov": r["cov"], "measures": r["measures"], "engine": r["engine"]})
        p = trial.params
        lines.append(f"| {trial.number} | {seed} | {100 * p['slow_depth']:.2f}% | {100 * p['beta_depth']:.2f}% | "
                     f"{p['order']:.1f} | {p['rate_hz']:.1f} | {r['torque_mean_pct']:.1f} | {got['force_cv']:.2f} | "
                     f"{got['cst_low']:.2f} | {got['cst_beta']:.3f} | {eeg:.3f} | {cost:.3f} | "
                     f"{rows[-1]['cost_on_grid_measures']:.3f} | {''.join('y' if f else '·' for f in flags)} | "
                     f"{''.join('y' if f else '·' for f in half)} |")
    lines += ["", f"The cost stopped falling at trial {found.last_drop} of {len(found.trials)} (counted from 0); "
              f"the lowest is {found.cost:.3f}."]
    for margin in (0.1, 0.25):
        near = found.near(margin)
        lines.append(f"- within {margin:g} of it: {len(near)} trial(s), {sorted(t.number for t in near)}; " + "; ".join(
            f"{name} from {lo:.4g} to {hi:.4g} of {found.space[name][0]:g} to {found.space[name][1]:g}"
            for name, (lo, hi) in found.spread(margin).items()))
    (folder / "report.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    (folder / "summary.json").write_text(json.dumps({"targets": targets, "weights": found.weights, "space": found.space,
                                                     "best_so_far": found.best_so_far, "rows": rows}, indent=1) + "\n",
                                         encoding="utf-8")
    print("\n".join(lines))


# ---------------------------------------------------------------------------- report


def span(values, digits: int = 2) -> str:
    v = np.asarray([x for x in values if x is not None and np.isfinite(x)], dtype=float)
    if not v.size:
        return "—"
    return f"{np.median(v):.{digits}f} [{v.min():.{digits}f}–{v.max():.{digits}f}]"


def quartiles(values, digits: int = 2) -> str:
    v = np.asarray([x for x in values if x is not None and np.isfinite(x)], dtype=float)
    if not v.size:
        return "—"
    q1, med, q3 = np.percentile(v, [25, 50, 75])
    return f"{med:.{digits}f} [{q1:.{digits}f}–{q3:.{digits}f}; {v.min():.{digits}f}–{v.max():.{digits}f}]"


def at_size(table: dict, n: float, key: str | None = None) -> float:
    """A measure taken at several numbers of units, interpolated at ``n``."""
    pts = sorted((int(k), v if key is None else v[key]) for k, v in table.items() if k.isdigit())
    if not pts or n > pts[-1][0] or n < pts[0][0]:
        return math.nan
    return float(np.interp(n, [p[0] for p in pts], [p[1] for p in pts]))


def control_high(folder: Path, recs: list[dict]) -> None:
    """The coherence of two CSTs of the people from 100 to 250 Hz, where units are not expected to be
    coherent: a control of the decomposition (duplicated or merged units would raise it), from the
    spike times kept beside each record."""
    for r in recs:
        f = folder / "people" / f"{r['subject']}-{r['level']}-{r['repetition']}.npz"
        if "cst" in r and f.exists():
            with np.load(f) as z:
                trains = [z[k] for k in z.files]
            a, b = (1000.0 * t for t in r["plateau_s"])
            c = cumulative_coherence(trains, a, b, draws=DRAWS, seed=1)
            r["cst"]["high"] = c.mean(*HIGH_HZ)
            r["cst"]["chance"] = 1.0 / c.segments


def people_table(recs: list[dict]) -> dict:
    """Per level, each measure per subject (the mean of its two contractions)."""
    out = {}
    for lv in LEVELS:
        subj: dict[str, list[dict]] = {}
        for r in recs:
            if r["level"] == lv:
                subj.setdefault(r["subject"], []).append(r)
        if not subj:
            continue

        def per_subject(f):
            vals = []
            for v in subj.values():
                xs = [x for x in (f(r) for r in v) if x is not None and np.isfinite(x)]
                if xs:
                    vals.append(float(np.mean(xs)))
            return vals

        out[lv] = {"files": sum(len(v) for v in subj.values()), "subjects": len(subj),
                   "units": per_subject(lambda r: r["units"]),
                   "per_group": per_subject(lambda r: r.get("cst", {}).get("units")),
                   "rate": per_subject(lambda r: r.get("rate")), "cov": per_subject(lambda r: r.get("cov")),
                   "force_cv": per_subject(lambda r: r["force"]["cv_pct"]),
                   "cst_low": per_subject(lambda r: r.get("cst", {}).get("low")),
                   "cst_beta": per_subject(lambda r: r.get("cst", {}).get("beta")),
                   "cst_high": per_subject(lambda r: r.get("cst", {}).get("high")),
                   "cst_chance": per_subject(lambda r: r.get("cst", {}).get("chance")),
                   "eeg_beta": per_subject(lambda r: r.get("eeg", {}).get("beta")),
                   "eeg_level": per_subject(lambda r: r.get("eeg", {}).get("level")),
                   "eeg_above": sum(1 for v in subj.values() for r in v
                                    if "eeg" in r and r["eeg"]["beta"] > r["eeg"]["level"])}
    return out


def inside(x: float, values: list[float]) -> bool:
    """Within the range of the subjects."""
    return bool(values) and np.isfinite(x) and min(values) <= x <= max(values)


def middle(x: float, values: list[float]) -> bool:
    """Within the middle half of the subjects (from the first to the third quartile)."""
    if not values or not np.isfinite(x):
        return False
    q1, q3 = np.percentile(values, [25, 75])
    return bool(q1 <= x <= q3)


def report(args) -> None:
    folder = Path(args.out)
    recs = [json.loads(p.read_text(encoding="utf-8")) for p in sorted((folder / "people").glob("*.json"))]
    control_high(folder, recs)
    ppl = people_table(recs)
    lines = ["# Corticomuscular coherence, CST coherence and force variability of the tibialis anterior", "",
             "## The people (Zicher et al.)", "",
             "| level | subjects (files) | units | units per group | rate (spikes/s) | CoV | force CV (%) "
             "| CST coh. 1–5 Hz | CST coh. 15–30 Hz | EEG–CST coh. 15–30 Hz | its 5% chance level "
             "| files above it |", "|---|---|---|---|---|---|---|---|---|---|---|---|"]
    for lv, row in ppl.items():
        lines.append(f"| {lv}% | {row['subjects']} ({row['files']}) | {span(row['units'], 0)} | "
                     f"{span(row['per_group'], 0)} | {span(row['rate'], 1)} | {span(row['cov'])} | "
                     f"{quartiles(row['force_cv'])} | {quartiles(row['cst_low'])} | {quartiles(row['cst_beta'])} | "
                     f"{quartiles(row['eeg_beta'], 3)} | {span(row['eeg_level'], 3)} | {row['eeg_above']} of {row['files']} |")
    lines += ["", "Median [range] across the subjects, each the mean of its two contractions, and for the three "
              "measures of the fit and the EEG median [first–third quartile; range]; the last column counts files.", "", "The control of the decomposition: the CST coherence from 100 to 250 Hz, where the units "
              "are not expected to be coherent, against 1/L, its mean for independent groups.", "",
              "| level | CST coh. 100–250 Hz | 1/L |", "|---|---|---|"]
    for lv, row in ppl.items():
        lines.append(f"| {lv}% | {span(row['cst_high'], 3)} | {span(row['cst_chance'], 3)} |")
    lines.append("")
    runs = [current(p) for p in sorted((folder / f"records-{args.maximum}").glob("*.json"))]
    out = {"people": ppl, "runs": []}
    if runs and ppl:
        lines += ["## ReMoto", "", f"100% is {CAL['TA_MVC_NM']:g} N·m (--maximum {args.maximum}).", "",
                  "Each run is compared with the people of the level nearest its mean torque, at their median "
                  "number of units per group (CST coherence) and of units (coherence with β). *range* says "
                  "whether the force CV, the CST coherence from 1 to 5 Hz and that from 15 to 30 Hz are each "
                  "within the range of the subjects, and whether the coherence of β with the CST is at least "
                  "the median of the people with the EEG; *middle* says whether the first three are within the "
                  "middle half of the subjects (first to third quartile).", "",
                  "| run | rate (spikes/s) | torque (% MVC) | force CV (%) | units | rate | CoV "
                  "| CST coh. 1–5 Hz | CST coh. 15–30 Hz | β–CST coh. | β–CST, all units | range | middle |",
                  "|---|---|---|---|---|---|---|---|---|---|---|---|---|"]
        for r in sorted(runs, key=lambda r: r["name"]):
            lv = min(ppl, key=lambda v: abs(v - r["torque_mean_pct"]))
            row = ppl[lv]
            n_g, n_t = float(np.median(row["per_group"])), float(np.median(row["units"]))
            low, beta = at_size(r["cst"], n_g, "low"), at_size(r["cst"], n_g, "beta")
            eeg = at_size(r["beta_cst"], n_t)
            flags = [inside(r["torque_cv_pct"], row["force_cv"]), inside(low, row["cst_low"]),
                     inside(beta, row["cst_beta"]), bool(np.isfinite(eeg) and eeg >= float(np.median(row["eeg_beta"])))]
            half = [middle(r["torque_cv_pct"], row["force_cv"]), middle(low, row["cst_low"]),
                    middle(beta, row["cst_beta"])]
            r.update(compared_level=lv, cst_low_matched=low, cst_beta_matched=beta, beta_cst_matched=eeg,
                     inside=flags, middle=half)
            lines.append(f"| {r['name']} | {r['tract_rate']:.1f} | {r['torque_mean_pct']:.1f} | {r['torque_cv_pct']:.2f} | "
                         f"{r['units']} | {r['unit_rate']:.1f} | "
                         f"{r['cov']:.3f} | {low:.2f} | {beta:.3f} | {eeg:.3f} | "
                         f"{r['beta_cst'].get('all', math.nan):.3f} | {''.join('y' if f else '·' for f in flags)} | "
                         f"{''.join('y' if f else '·' for f in half)} |")
        out["runs"] = runs
        lines.append("")
    (folder / f"report-{args.maximum}.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    (folder / f"summary-{args.maximum}.json").write_text(json.dumps(out, indent=1, default=float) + "\n", encoding="utf-8")
    print("\n".join(lines))


def main() -> None:
    ap = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    sub = ap.add_subparsers(dest="command_name", required=True)
    for name in ("people", "run", "report", "search"):
        p = sub.add_parser(name)
        p.add_argument("--out", required=True)
        if name == "people":
            p.add_argument("--zicher", required=True)
        if name != "people":
            p.add_argument("--maximum", choices=list(MAXIMA), default="whole",
                           help="the 100%% of ReMoto: the tract at 2000 spikes/s, or at 250 (%(default)s)")
        if name in ("run", "search"):
            p.add_argument("--jar")
            p.add_argument("--java")
        if name == "search":
            p.add_argument("--trials", type=int, default=SEARCH_TRIALS, help="how many commands to try (%(default)s)")
        if name == "run":
            p.add_argument("--keep-runs", action="store_true")
            p.add_argument("--keep", help="outputs to keep in each run, separated by commas (catalog,spikes-TA,"
                                          "torque), with outputs.sha256 of all of them; the rest is deleted")
            p.add_argument("--command", action="append",
                           help="d,b,order: a command to run at the four levels with every seed (repeatable)")
    a = ap.parse_args()
    CAL.update(MAXIMA[getattr(a, "maximum", "whole")])
    {"people": people, "run": run, "report": report, "search": search}[a.command_name](a)


if __name__ == "__main__":
    main()
