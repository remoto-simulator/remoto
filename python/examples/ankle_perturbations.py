"""Perturbations of the position of the ankle against van 't Veld et al. (2021a and 2021b): the
intrinsic stiffness K and the reflex gain G, the M1 and M2 stretch reflexes, and the EMG of the
reflex to the pulse-step perturbation (section 25 of ``MODEL-NOTES.md``, issues #102 and #147), and
the M2 with the group II afferents on (section 25.4, issue #146).

    python ankle_perturbations.py run    --out FOLDER --vantveld2021a DIR --vantveld2021b DIR
    python ankle_perturbations.py people --out FOLDER --vantveld2021a DIR --vantveld2021b DIR
    python ankle_perturbations.py report --out FOLDER

``run`` simulates what is missing, from the public scenario E8 (``legacy-ankle-perturbations``)
and the position read from the published files, and keeps for each run a small ``.npz`` of the
signals it measures and a ``.json`` record (``--keep-runs`` keeps the folders of the runs too).
``people`` measures the same things in the published files, read with
``pyremoto.datasets.load_vantveld2021a`` and ``load_vantveld2021b``. ``report`` writes
``results.json`` and prints the tables; every number of sections 25, 25.3 and 25.4 that comes
from these runs is in that file.

**The data.** Van 't Veld et al. (2021a; 4TU.ResearchData, collection 5281478, CC BY 4.0;
``datasets/vantveld2021a.md``): ten adults hold 0 or −5 N·m under a pulse-step perturbation of
0.035 rad, while the device identifies K and G online. Van 't Veld et al. (2021b; 4TU 15281625,
CC BY 4.0; ``datasets/vantveld2021b.md``): ten adults hold −3 N·m under ramp-and-hold perturbations,
49 per trial, twelve trials each. Nothing of either is in the repository but the position of E8.

**The runs**, all with step 0.05 ms:

- ``spacing``: E8 as published (CM_ext at 53 spikes/s, the Ia afferents of the four muscles on, no
  fusimotor drive), the position of subject 6 (``Trial4C1R1``, the last 20 s of its second period,
  at −4.8 N·m) after 2 s at rest, with a point every 0.5, 1, 2 and 4 ms (E8 has one every 2 ms, and
  the points of 2 ms are checked to be those of the scenario), seeds 1, 2 and 3. K and G come from
  the last 18 s.
- ``smooth``: the same at 0.5 ms, with the position through a Butterworth low-pass of order 4 at
  100 Hz run forwards and backwards, seeds 1, 2 and 3: what the content of the position above
  100 Hz does.
- ``ramps``: the same scenario with CM_ext at 61 spikes/s and, after 2 s at rest, the 49 ramps of
  each of the twelve trials of subject 1 of 2021b (``Trial4C1R1`` to ``R12``), the measured
  position every 1 ms, each from 0.8 s before its start to 1.1 s after, one run per trial, the
  seed the number of the trial.
- ``group2``: the runs of ``ramps`` with the group II afferents of the four muscles and the
  interneurons gII on (``II`` and ``gII`` in ``NEURON_TYPE``; off in E8), their synapses as E8 has
  them, those of configuration 24.
- ``group2-postural``: the first of them (``Trial4C1R1``, seed 1) with the synapses of the group II
  afferents of the triceps surae on the interneurons and of the interneurons on its motoneurons
  taken from the public scenario ``legacy-postural-control`` (``GMAX`` and ``CONNECTIVITY``).

**How it is measured.**

- K and G: :func:`pyremoto.parallel_cascade` (the online identification of the device in its batch
  form) on the last 18 s of the window, at 2048 Hz. In ReMoto the angle and the torque of the run
  are interpolated at 2048 Hz from 2 s on and the velocity is the derivative of that angle (the
  imposed angle comes with no velocity); in the people the same 18 s at the end of each period,
  with the velocity the device measured. To see what the spacing of the points does to the method
  alone, the people are also measured with their position replaced by the line through its values
  every 0.5, 1, 2 and 4 ms, and the velocity its derivative, as in ReMoto.
- The EMG, in the people and in ReMoto: with no trend, through a causal Butterworth high-pass of
  order 2 at 5 Hz, rectified; in ReMoto ``emg-raw-*`` processed at the step of the run and
  averaged over bins of 1/2048 s. Each segment is divided by the background of its subject (or
  run), the mean over all its segments of the 40 ms before the start. On the ramps the onset of M1
  is the first instant after 30 ms at which the mean of the soleus stays above twice the background
  for 3 ms (the rule of section 25); on the pulse-step it is the first instant after 30 ms at which
  the mean reaches half its peak over the background between 30 and 100 ms, since the mean of 33
  perturbations of a run crosses twice its background before the reflex. The onset of the soleus
  serves the gastrocnemii too. M1 is the mean over 20 ms from it (and over its first 10 ms), M2 over
  20 to 45 ms after it, all minus 1.
- The ramps: the start of each is the rise of the digital channel in the people, the start of the
  ramp of the reference in ReMoto. For each subject (or for the twelve runs together), the mean of
  each of the 49 conditions and the linear regression of it on the acceleration (175 against
  140 rad/s²), the velocity (per rad/s) and the duration (per 10 ms), each coefficient over the
  mean, with the standard error of the residuals; in ReMoto also the coefficients of each run.
- The pulse-step of 2021a: the start of each perturbation into dorsiflexion is a rise of the
  reference of the device (``getStretchIndices.m`` of the code of the group, read as text), the
  EMG brought to the clock of the device by the reader and taken at the sample nearest each start
  (``alignSortEMGData.m``); in the people the periods at −5 N·m, in ReMoto the runs of ``spacing``
  and ``smooth``, at the rises of the reference of the period they follow. ``people`` also checks
  the synchronisation of each trial: the correlation of the copy of the position that the EMG system
  recorded with the position at the times given to the EMG, at lags of −3 to 3 samples.
- With the group II afferents (``group2``, ``group2-postural``): the same measures of the ramps,
  and the spikes per s of each fibre or neuron of the motoneurons, the Ia and group II afferents and
  the interneurons gII, at rest (from 0.5 s to the first ramp) and over the ramps; and, for each set
  of runs of the ramps, the mean EMG over its background in bins of 5 ms from 30 to 160 ms.
"""

from __future__ import annotations

import argparse
import json
import shutil
import sys
import time
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto import Scenario, parallel_cascade, run_local, __version__  # noqa: E402
from pyremoto.datasets import load_vantveld2021a, load_vantveld2021b  # noqa: E402

REPOSITORY = Path(__file__).resolve().parents[2]
E8 = REPOSITORY / "scenarios" / "legacy-ankle-perturbations.json"
POSTURAL = REPOSITORY / "scenarios" / "legacy-postural-control.json"
FS = 2048.0
REST_MS = 2000.0
#: The torque of ReMoto at rest: the passive torque at 0° with no command, from 2 s on (section 25; -2.789 until
#: release 4.10.0, a mean that held the end of the burst at the start of the run, issue #188).
TORQUE_REST_NM = -2.470
MUSCLES = ("SOL", "MG", "LG", "TA")
TRICEPS = ("SOL", "MG", "LG")

E8_SUBJECT, E8_TRIAL, E8_PERIOD, E8_SECONDS = "006", "Trial4C1R1", 1, 20.0
E8_RATE = 53.0
SPACINGS_MS = (0.5, 1.0, 2.0, 4.0)
SPACING_SEEDS = (1, 2, 3)
SMOOTH_MS, SMOOTH_HZ = 0.5, 100.0
WINDOW_S = 18.0

RAMP_SUBJECT = "001"
RAMP_TRIALS = tuple(f"Trial4C1R{i}" for i in range(1, 13))
RAMP_RATE = 61.0
PRE_S, POST_S = 0.8, 1.1
BEFORE, AFTER = int(0.1 * FS), int(0.2 * FS)

RATES_FROM_MS = 500.0
GROUP2_SETS = ("ramps", "group2-ramps", "group2-postural-ramps")

THRESHOLD, STAYS_MS, FROM_MS, PEAK_TO_MS = 2.0, 3.0, 30.0, 100.0
WINDOWS = {"m1": (0.0, 20.0), "m1_10ms": (0.0, 10.0), "m2": (20.0, 45.0)}


# ---------------------------------------------------------------------------- the scenarios


def points(t_s: np.ndarray, angle_rad: np.ndarray, spacing_ms: float, start_ms: float = 0.0) -> list[list[float]]:
    """[ms, degrees] every ``spacing_ms``, the line through the samples of the device, as in E8."""
    tt = np.arange(0.0, t_s[-1] * 1000.0 + 1e-9, spacing_ms)
    a = np.interp(tt, t_s * 1000.0, np.degrees(angle_rad))
    return [[round(start_ms + float(x), 3), round(float(y), 4)] for x, y in zip(tt, a)]


def e8_segment(rec) -> tuple[np.ndarray, int]:
    """The position of E8 (rad, the last 20 s of the period) and the index where it starts."""
    end = rec.info["periods"][E8_PERIOD]["end"]
    start = end - int(E8_SECONDS * FS)
    return rec.series["position"].values[start:end], start


def e8_points(rec, spacing_ms: float, lowpass_hz: float | None = None) -> list[list[float]]:
    """The points of E8 every ``spacing_ms``; with ``lowpass_hz``, of the position through a
    Butterworth low-pass of order 4 run forwards and backwards (no delay)."""
    seg, _ = e8_segment(rec)
    if lowpass_hz is not None:
        from scipy import signal

        seg = signal.filtfilt(*signal.butter(4, lowpass_hz / (FS / 2)), seg)
    t = np.arange(seg.size) / FS
    return [[0.0, round(float(np.degrees(seg[0])), 4)]] + points(t, seg, spacing_ms, REST_MS)


def scenario(pts: list[list[float]], duration_ms: float, rate: float) -> Scenario:
    s = Scenario.load(E8)
    s.duration_ms = duration_ms
    s.table("CONFIGURATION").set({"TFIN": duration_ms})
    assert s.table("DESCENDING_COMMANDS").set({"AMP": float(rate), "TFIN": duration_ms},
                                              CD_NUCLEUS="DT", CD_NEURON_TYPE="CM_ext") == 1
    signal = dict(s.settings["jointAngleSignal"])
    signal.update({"tfin": duration_ms, "points": [[float(a), float(b)] for a, b in pts]})
    s.settings["jointAngleSignal"] = signal
    return s


def group_ii(s: Scenario, synapses: str = "configuration") -> Scenario:
    """The group II afferents of the four muscles and the interneurons gII on. ``synapses``:
    ``"configuration"`` keeps those of E8 (configuration 24); ``"postural"`` takes, for the triceps
    surae, the ``GMAX`` and ``CONNECTIVITY`` of its afferents on the interneurons and of the
    interneurons on its motoneurons from ``legacy-postural-control``."""
    nt = s.table("NEURON_TYPE")
    assert nt.set({"ACTIVE": 1}, CD_NEURON_TYPE="II") == 4
    assert nt.set({"ACTIVE": 1}, CD_NEURON_TYPE="gII") == 2
    if synapses == "postural":
        source, ct = Scenario.load(POSTURAL).table("CONDUCTANCE_TYPE"), s.table("CONDUCTANCE_TYPE")
        for m in TRICEPS:
            for kind, nucleus, pre in [("AF II-IN gII", "IN_ext", m)] + [
                    (f"IN gII-MN {u}", m, "IN_ext") for u in ("S", "FR", "FF")]:
                (row,) = source.rows(CD_CONDUCTANCE_TYPE=kind, CD_NUCLEUS=nucleus, CD_NUCLEUS_PRE=pre)
                assert ct.set({"GMAX": row["GMAX"], "CONNECTIVITY": row["CONNECTIVITY"]},
                              CD_CONDUCTANCE_TYPE=kind, CD_NUCLEUS=nucleus, CD_NUCLEUS_PRE=pre) == 1
    elif synapses != "configuration":
        raise ValueError(synapses)
    return s


def ramp_points(rec) -> tuple[list[list[float]], list[float], float]:
    """The 49 ramps of a trial one after the other: the points, the start of each ramp (ms) and the
    duration of the run."""
    pos = rec.series["position"].values
    pts, starts, t0 = [[0.0, 0.0]], [], REST_MS
    for j in rec.info["ramp_onsets"]:
        seg = pos[j - int(PRE_S * FS): j + int(POST_S * FS)]
        seg = seg - seg[int(PRE_S * FS)]
        pts += points(np.arange(seg.size) / FS, seg, 1.0, t0)
        starts.append(t0 + PRE_S * 1000.0)
        t0 += (PRE_S + POST_S) * 1000.0 + 1.0
    duration = t0 + 200.0
    pts.append([duration, 0.0])
    return pts, starts, duration


# ---------------------------------------------------------------------------- the signals of a run


def emg_grid(result, muscle: str, start_s: float, n: int) -> np.ndarray:
    """The EMG of a muscle processed as in the people, on the grid of 1/2048 s from ``start_s``."""
    from scipy import signal

    e = result.series(f"emg-raw-{muscle}")
    t = np.asarray(e.times_ms) / 1000.0
    x = np.asarray(e.values, dtype=float)
    fs = 1.0 / float(np.median(np.diff(t)))
    b, a = signal.butter(2, 5.0 / (fs / 2), "high")
    xr = np.abs(signal.lfilter(b, a, x - x.mean()))
    keep = t >= start_s
    idx = ((t[keep] - start_s) * FS).astype(int)
    ok = idx < n
    total = np.bincount(idx[ok], weights=xr[keep][ok], minlength=n)
    count = np.bincount(idx[ok], minlength=n)
    return total / np.maximum(count, 1)


def spacing_signals(result) -> dict:
    a, q = result.series("joint-angle"), result.series("torque")
    t = np.asarray(q.times_ms) / 1000.0
    tt = np.arange(REST_MS / 1000.0, t[-1], 1.0 / FS)
    out = {"angle": np.radians(np.interp(tt, np.asarray(a.times_ms) / 1000.0, a.values)),
           "torque": np.interp(tt, t, q.values)}
    for m in MUSCLES:
        out[f"emg_{m}"] = emg_grid(result, m, REST_MS / 1000.0, tt.size)
    rates = {}
    for m in MUSCLES:
        for group in (m, f"{m}-Ia"):
            try:
                trains = result.spikes(f"spikes-{group}").trains
            except KeyError:
                continue
            rates[group] = sum(int((np.asarray(x) > REST_MS + 2000.0).sum()) for x in trains) / (E8_SECONDS - 2.0)
    return {"arrays": out, "rates": rates}


def identify(angle: np.ndarray, torque: np.ndarray, step_s: float) -> dict:
    velocity = np.gradient(angle, 1.0 / FS)
    r = parallel_cascade(angle, velocity, torque, step_s=step_s, discard_s=2.0, sign=-1.0)
    return {"K": r.K, "B": r.B, "I": r.I, "G": r.G}


def ramp_segments(result, starts_ms: list[float]) -> dict:
    out = {}
    q = result.series("torque")
    t0 = float(np.asarray(q.times_ms)[0]) / 1000.0
    n = int((float(np.asarray(q.times_ms)[-1]) / 1000.0 - t0) * FS)
    for m in TRICEPS:
        y = emg_grid(result, m, t0, n)
        idx = [int(round((s / 1000.0 - t0) * FS)) for s in starts_ms]
        out[m] = np.stack([y[i - BEFORE:i + AFTER] for i in idx])
    tq, tqt = np.asarray(q.values), np.asarray(q.times_ms)
    out["torque_before"] = np.array([tq[(tqt > s - 150) & (tqt < s - 50)].mean() for s in starts_ms])
    return out


def ramp_rates(result, duration_ms: float) -> dict:
    """Spikes per s of each fibre or neuron of the motoneurons, the Ia and group II afferents of each
    muscle and the interneurons gII: at rest (from 0.5 s to the first ramp) and over the ramps."""
    out = {"rest": {}, "ramps": {}}
    groups = [g for m in MUSCLES for g in (m, f"{m}-Ia", f"{m}-II")] + ["IN_ext-gII", "IN_flex-gII"]
    for group in groups:
        try:
            trains = result.spikes(f"spikes-{group}").trains
        except KeyError:
            continue
        for key, (a, b) in {"rest": (RATES_FROM_MS, REST_MS), "ramps": (REST_MS, duration_ms)}.items():
            n = sum(int(((np.asarray(x) >= a) & (np.asarray(x) < b)).sum()) for x in trains)
            out[key][group] = n / len(trains) / ((b - a) / 1000.0)
    return out


# ---------------------------------------------------------------------------- run


def cases(args):
    parts = args.parts.split(",")
    if "spacing" in parts:
        for dt in SPACINGS_MS:
            for seed in SPACING_SEEDS:
                yield f"spacing-{dt:g}ms-seed{seed}", "spacing", (dt, seed, None)
    if "smooth" in parts:
        for seed in SPACING_SEEDS:
            yield f"smooth-{SMOOTH_MS:g}ms-{SMOOTH_HZ:g}hz-seed{seed}", "smooth", (SMOOTH_MS, seed, SMOOTH_HZ)
    if "ramps" in parts:
        for i, trial in enumerate(RAMP_TRIALS, start=1):
            yield f"ramps-{trial}-seed{i}", "ramps", (trial, i)
    if "group2" in parts:
        for i, trial in enumerate(RAMP_TRIALS, start=1):
            yield f"group2-ramps-{trial}-seed{i}", "group2", (trial, i, "configuration")
    if "group2-postural" in parts:
        yield f"group2-postural-ramps-{RAMP_TRIALS[0]}-seed1", "group2", (RAMP_TRIALS[0], 1, "postural")


def run(args) -> None:
    folder = Path(args.out)
    (folder / "records").mkdir(parents=True, exist_ok=True)
    e8_rec = None
    for name, part, p in cases(args):
        record = folder / "records" / f"{name}.json"
        if record.exists():
            continue
        print(name, flush=True)
        if part in ("spacing", "smooth"):
            if e8_rec is None:
                e8_rec = next(load_vantveld2021a(args.vantveld2021a, subjects=[E8_SUBJECT], trials=[E8_TRIAL]))
                published = Scenario.load(E8).settings["jointAngleSignal"]["points"]
                if e8_points(e8_rec, 2.0) != [[float(a), float(b)] for a, b in published]:
                    raise SystemExit("the points of 2 ms are not those of E8")
                seg, first = e8_segment(e8_rec)
                up = rises(e8_rec.series["position_reference"].values)
                e8_rises = up[(up >= first) & (up < first + seg.size)] - first
            dt, seed, lowpass = p
            s = scenario(e8_points(e8_rec, dt, lowpass), REST_MS + E8_SECONDS * 1000.0, E8_RATE)
        else:
            trial, seed = p[:2]
            rec = next(load_vantveld2021b(args.vantveld2021b, subjects=[RAMP_SUBJECT], trials=[trial], emg=False))
            pts, starts, duration = ramp_points(rec)
            s = scenario(pts, duration, RAMP_RATE)
            if part == "group2":
                group_ii(s, p[2])
        t0 = time.time()
        result = run_local(s, folder / "runs" / name, seed=seed, jar=args.jar, java=args.java)
        seconds = time.time() - t0
        data = {"name": name, "part": part, "seed": seed, "step_ms": 0.05, "engine": result.engine_version,
                "seconds": round(seconds, 1), "pyremoto": __version__}
        if part in ("spacing", "smooth"):
            sig = spacing_signals(result)
            arr = sig["arrays"]
            data.update({"spacing_ms": dt, "lowpass_hz": lowpass,
                         "points": len(s.settings["jointAngleSignal"]["points"]),
                         "rate_cm_ext": E8_RATE, **identify(arr["angle"], arr["torque"], 0.46),
                         "torque_from_rest": float(np.mean(arr["torque"][int(2 * FS):]) - TORQUE_REST_NM),
                         "spikes_per_s": sig["rates"]})
            np.savez_compressed(folder / "records" / f"{name}.npz", **arr, rises=e8_rises)
        else:
            seg = ramp_segments(result, starts)
            data.update({"trial": trial, "rate_cm_ext": RAMP_RATE, "duration_ms": duration,
                         "torque_before_from_rest": float(np.mean(seg["torque_before"]) - TORQUE_REST_NM)})
            if part == "group2":
                data.update({"synapses_group_ii": p[2], "spikes_per_s": ramp_rates(result, duration)})
            np.savez_compressed(folder / "records" / f"{name}.npz", **seg,
                                conditions=rec.info["conditions"], starts_ms=np.array(starts))
        record.write_text(json.dumps(data, indent=1), encoding="utf-8")
        print(" ", {k: (round(v, 3) if isinstance(v, float) else v) for k, v in data.items()
                    if k in ("K", "G", "torque_from_rest", "torque_before_from_rest", "seconds")}, flush=True)
        if not args.keep_runs:
            shutil.rmtree(folder / "runs" / name, ignore_errors=True)


# ---------------------------------------------------------------------------- the measures of the EMG


def process_emg(x: np.ndarray) -> np.ndarray:
    from scipy import signal

    b, a = signal.butter(2, 5.0 / (FS / 2), "high")
    return np.abs(signal.lfilter(b, a, x - x.mean()))


def normalise(seg: np.ndarray, t: np.ndarray) -> np.ndarray:
    return seg / np.nanmean(seg[:, (t >= -40) & (t < 0)])


def m1_onset(mean: np.ndarray, t: np.ndarray) -> float:
    """The first instant after 30 ms at which the mean stays above twice the background for 3 ms."""
    n = int(round(STAYS_MS / (t[1] - t[0])))
    above = mean > THRESHOLD
    for i in np.flatnonzero(t >= FROM_MS):
        if above[i:i + n].all():
            return float(t[i])
    return float("nan")


def half_onset(mean: np.ndarray, t: np.ndarray) -> float:
    """The first instant after 30 ms at which the mean reaches half its peak (above the background)
    between 30 and 100 ms."""
    w = (t >= FROM_MS) & (t < PEAK_TO_MS)
    half = 1.0 + (np.max(mean[w]) - 1.0) / 2.0
    return float(t[np.flatnonzero(w & (mean >= half))[0]])


def effects(amplitude: np.ndarray, conditions: np.ndarray) -> dict:
    """The regression of the mean of each condition on the acceleration (175 against 140 rad/s²),
    the velocity (per rad/s) and the duration (per 10 ms), each coefficient over the mean."""
    keys = sorted({tuple(np.round(c, 4)) for c in conditions})
    y = np.array([np.nanmean(amplitude[np.all(np.isclose(conditions, k, atol=1e-4), 1)]) for k in keys])
    k = np.array(keys)
    x = np.column_stack([np.ones(len(k)), (k[:, 2] > 157.5).astype(float), k[:, 1] - 2.5, (k[:, 0] - 0.0525) / 0.01])
    b, res = np.linalg.lstsq(x, y, rcond=None)[:2]
    se = np.sqrt(np.diag(res[0] / (len(y) - 4) * np.linalg.inv(x.T @ x)))
    m = float(np.mean(y))
    return {"mean": m, "acceleration": float(b[1] / m), "velocity": float(b[2] / m), "duration": float(b[3] / m),
            "se_acceleration": float(se[1] / m), "se_velocity": float(se[2] / m), "se_duration": float(se[3] / m),
            "conditions": len(keys)}


def reflexes(segments: dict, t: np.ndarray, conditions: np.ndarray | None, rule: str = "threshold") -> dict:
    """Onset, peak and amplitudes of the reflex of each muscle, with the onset of the soleus (by
    ``m1_onset``, or ``half_onset`` with ``rule="half"``); with ``conditions``, the effects of the
    ramps on each amplitude."""
    out = {}
    norm = {m: normalise(segments[m], t) for m in segments}
    onset = (m1_onset if rule == "threshold" else half_onset)(np.nanmean(norm["SOL"], 0), t)
    for m, n in norm.items():
        mean = np.nanmean(n, 0)
        w = (t >= onset) & (t < onset + 20)
        p = (t >= FROM_MS) & (t < PEAK_TO_MS)
        r = {"onset_ms": onset, "peak_m1_ms": float(t[w][np.argmax(mean[w])]) if w.any() else float("nan"),
             "peak_ms": float(t[p][np.argmax(mean[p])]), "peak": float(np.max(mean[p]) - 1.0),
             "segments": int(n.shape[0])}
        for name, (a, b) in WINDOWS.items():
            amp = np.nanmean(n[:, (t >= onset + a) & (t < onset + b)], 1) - 1.0
            r[name] = float(np.nanmean(amp))
            if conditions is not None:
                r[f"{name}_effects"] = effects(amp, conditions)
        out[m] = r
    return out


def rises(position_reference: np.ndarray) -> np.ndarray:
    """The starts of the perturbations into dorsiflexion: the rises of the reference, as
    ``getStretchIndices.m`` finds them (the first and the last left out)."""
    d = np.diff(position_reference)
    x = np.flatnonzero(d[:-1] > 0)
    onsets = np.concatenate(([0], np.flatnonzero(np.diff(x) > 1) + 1))
    if not np.all(np.diff(onsets) == 1):
        onsets = onsets[d[x[onsets] + 1] > 1.5e-6]
    return x[onsets][1:-1]


# ---------------------------------------------------------------------------- people


def resampled(x: np.ndarray, spacing_ms: float) -> np.ndarray:
    """The line through the values of ``x`` every ``spacing_ms``, at the samples of ``x``."""
    t = np.arange(x.size) / FS * 1000.0
    tt = np.arange(0.0, t[-1] + 1e-9, spacing_ms)
    return np.interp(t, tt, np.interp(tt, t, x))


def people_2021a(folder) -> dict:
    periods, emg, trials = [], {}, []
    t_seg = (np.arange(-BEFORE, AFTER)) / FS * 1000.0
    for rec in load_vantveld2021a(folder, emg=True):
        info = rec.info
        p, v, q = (rec.series[k].values for k in ("position", "velocity", "torque"))
        ref = rec.series["position_reference"].values
        up = rises(ref)
        t_emg = {m: rec.series[f"emg-{m}"] for m in TRICEPS}
        proc = {m: process_emg(t_emg[m].values) for m in TRICEPS}
        times_emg = t_emg["SOL"].times_ms
        t_mech = rec.series["position"].times_ms
        for k, per in enumerate(info["periods"]):
            end = per["end"]
            start = end - int((WINDOW_S + 2.0) * FS)
            if start < 0:
                continue
            row = {"subject": info["subject"], "trial": info["trial"], "period": k, "target_nm": per["target_nm"],
                   "screen": info["screen"], "K_device": per["K"], "G_device": per["G"],
                   "torque": float(np.mean(q[start + int(2 * FS):end]))}
            sl = slice(start, end)
            for name, vel in (("measured", v[sl]), ("derivative", np.gradient(p[sl], 1.0 / FS))):
                r = parallel_cascade(p[sl], vel, q[sl], step_s=info["psp_t_step_s"], sign=-1.0)
                row[f"K_{name}"], row[f"G_{name}"], row[f"B_{name}"], row[f"I_{name}"] = r.K, r.G, r.B, r.I
            for dt in SPACINGS_MS:
                pr = resampled(p[sl], dt)
                r = parallel_cascade(pr, np.gradient(pr, 1.0 / FS), q[sl], step_s=info["psp_t_step_s"], sign=-1.0)
                row[f"K_{dt:g}ms"], row[f"G_{dt:g}ms"] = r.K, r.G
            periods.append(row)
            if per["target_nm"] < -2:
                prev = info["periods"][k - 1]["end"] if k > 0 else 0
                mine = up[(up > prev) & (up < end)]
                # the sample of the EMG nearest each start, as alignSortEMGData.m takes it
                idx = np.rint(np.interp(t_mech[mine], times_emg, np.arange(times_emg.size))).astype(int)
                ok = (idx - BEFORE >= 0) & (idx + AFTER <= times_emg.size)
                key = info["subject"]
                for m in TRICEPS:
                    emg.setdefault(key, {}).setdefault(m, []).append(
                        np.stack([proc[m][i - BEFORE:i + AFTER] for i in idx[ok]]))
        # the check of the synchronisation: the copy of the position against the position at the
        # times given to the EMG, at lags of -3 to 3 samples
        sync = rec.series["emg-sync"].values
        a = np.interp(times_emg, t_mech, p)
        a, b = a - a.mean(), sync - sync.mean()
        corr = {k: float(np.corrcoef(a[3:-3], np.roll(b, k)[3:-3])[0, 1]) for k in range(-3, 4)}
        lag = max(corr, key=corr.get)
        trials.append({"subject": info["subject"], "trial": info["trial"], "periods": len(info["periods"]),
                       "emg_samples_restored": info["emg_samples_restored"],
                       "mechanical_less_emg_samples": int(p.size - times_emg.size),
                       "sync_best_lag_samples": lag, "sync_correlation": corr[lag], "sync_correlation_at_0": corr[0]})
        print(rec.source, len(info["periods"]), "periods", flush=True)
    reflex = {s: reflexes({m: np.concatenate(v) for m, v in d.items()}, t_seg, None, rule="half")
              for s, d in emg.items()}
    return {"trials": trials, "periods": periods, "reflex_pulse_step": reflex}


def people_2021b(folder) -> dict:
    segs, conds, subjects = {m: [] for m in TRICEPS}, [], []
    for rec in load_vantveld2021b(folder):
        onsets = rec.info["emg_ramp_onsets"]
        if onsets.size != rec.info["conditions"].shape[0]:
            raise SystemExit(f"{rec.source}: {onsets.size} rises for {rec.info['conditions'].shape[0]} conditions")
        for m in TRICEPS:
            x = process_emg(rec.series[f"emg-{m}"].values)
            segs[m].append(np.stack([x[k - BEFORE:k + AFTER] if k - BEFORE >= 0 and k + AFTER <= x.size
                                     else np.full(BEFORE + AFTER, np.nan) for k in onsets]))
        conds.append(rec.info["conditions"])
        subjects += [rec.subject] * onsets.size
        print(rec.source, onsets.size, "ramps", flush=True)
    segs = {m: np.concatenate(v) for m, v in segs.items()}
    cond, subjects = np.concatenate(conds), np.array(subjects)
    t = np.arange(-BEFORE, AFTER) / FS * 1000.0
    return {s: reflexes({m: segs[m][subjects == s] for m in TRICEPS}, t, cond[subjects == s])
            for s in np.unique(subjects)}


def people(args) -> None:
    folder = Path(args.out)
    folder.mkdir(parents=True, exist_ok=True)
    t0 = time.time()
    data = {"source": "van 't Veld et al. (2021a), 4TU.ResearchData collection 5281478, and (2021b), 4TU 15281625; "
                      "CC BY 4.0 (datasets/vantveld2021a.md, datasets/vantveld2021b.md)",
            "2021a": people_2021a(args.vantveld2021a), "2021b": people_2021b(args.vantveld2021b)}
    data["seconds"] = round(time.time() - t0, 1)
    (folder / "people.json").write_text(json.dumps(data, indent=1, default=float), encoding="utf-8")
    print(folder / "people.json", data["seconds"], "s")


# ---------------------------------------------------------------------------- report


def span(values, digits: int = 2) -> dict:
    v = np.asarray([x for x in values if x is not None and np.isfinite(x)], dtype=float)
    if v.size == 0:
        return {"median": None, "min": None, "max": None, "n": 0}
    return {"median": round(float(np.median(v)), digits), "min": round(float(v.min()), digits),
            "max": round(float(v.max()), digits), "n": int(v.size)}


def text(s: dict) -> str:
    return "—" if s["median"] is None else f"{s['median']} ({s['min']}–{s['max']})"


def report_spacing(folder: Path, pj: dict | None) -> dict:
    files = sorted((folder / "records").glob("spacing-*.json")) + sorted((folder / "records").glob("smooth-*.json"))
    runs = [json.loads(p.read_text(encoding="utf-8")) for p in files]
    keys = ("spacing_ms", "lowpass_hz", "seed", "K", "G", "B", "I", "torque_from_rest", "spikes_per_s", "seconds",
            "engine")
    out = {"runs": [{k: r.get(k) for k in keys} for r in runs]}
    by = {}
    for r in runs:
        key = f"{r['spacing_ms']:g}" + (f", {r['lowpass_hz']:g} Hz" if r.get("lowpass_hz") else "")
        by.setdefault(key, []).append(r)

    def sd(v):
        return float(np.std(v, ddof=1)) if len(v) > 1 else None

    out["by_spacing"] = {key: {"K_mean": float(np.mean([r["K"] for r in rs])), "K_sd": sd([r["K"] for r in rs]),
                               "G_mean": float(np.mean([r["G"] for r in rs])), "G_sd": sd([r["G"] for r in rs]),
                               "torque_from_rest_mean": float(np.mean([r["torque_from_rest"] for r in rs])),
                               "seeds": [r["seed"] for r in rs], "K": [r["K"] for r in rs], "G": [r["G"] for r in rs]}
                         for key, rs in by.items()}
    plain = [r for r in runs if not r.get("lowpass_hz")]
    if len(plain) > 2:
        x = np.array([r["spacing_ms"] for r in plain])
        for c in ("K", "G", "torque_from_rest"):
            y = np.array([r[c] for r in plain])
            a = np.column_stack([np.ones_like(x), x])
            b, res = np.linalg.lstsq(a, y, rcond=None)[:2]
            se = np.sqrt(res[0] / (len(y) - 2) * np.linalg.inv(a.T @ a)[1, 1]) if res.size else float("nan")
            out[f"{c}_against_spacing"] = {"per_ms": float(b[1]), "se": float(se), "at_0ms": float(b[0]),
                                           "runs": len(y)}
        # K and G less the mean of their spacing: does one seed trade one path for the other?
        k = np.array([r["K"] for r in plain])
        g = np.array([r["G"] for r in plain])
        for dt in np.unique(x):
            k[x == dt] -= k[x == dt].mean()
            g[x == dt] -= g[x == dt].mean()
        out["K_G_correlation_within_spacing"] = float(np.corrcoef(k, g)[0, 1])
        out["K_sd_within_spacing"] = float(np.sqrt(np.sum(k ** 2) / (len(k) - len(np.unique(x)))))
    if pj:
        rows = pj["2021a"]["periods"]
        res = {}
        for level, sel in (("0Nm", lambda r: r["target_nm"] > -2), ("5Nm", lambda r: r["target_nm"] < -2)):
            rr = [r for r in rows if sel(r)]
            res[level] = {"periods": len(rr),
                          "K_derivative_over_measured": span([r["K_derivative"] / r["K_measured"] for r in rr], 4),
                          "G_derivative_over_measured": span([r["G_derivative"] / r["G_measured"] for r in rr], 4)}
            for dt in SPACINGS_MS:
                res[level][f"K_{dt:g}ms_over_derivative"] = span([r[f"K_{dt:g}ms"] / r["K_derivative"] for r in rr], 4)
                res[level][f"G_{dt:g}ms_over_derivative"] = span([r[f"G_{dt:g}ms"] / r["G_derivative"] for r in rr], 4)
        out["people"] = res
    return out


def report_people_kg(pj: dict) -> dict:
    rows = pj["2021a"]["periods"]
    out = {}
    for level, sel in (("0Nm", lambda r: r["target_nm"] > -2), ("5Nm", lambda r: r["target_nm"] < -2)):
        rr = [r for r in rows if sel(r)]
        subjects = sorted({r["subject"] for r in rr})
        o = {"periods": len(rr), "torque": span([r["torque"] for r in rr])}
        for c, d in (("K", 1), ("G", 2)):
            each = [[r[f"{c}_measured"] for r in rr if r["subject"] == s] for s in subjects]
            o[f"{c}_median_of_subjects"] = span([np.median(v) for v in each], d)
            o[f"{c}_lowest_of_subjects"] = span([np.min(v) for v in each], d)
        out[level] = o
    return out


def report_pulse_step(folder: Path, pj: dict | None) -> dict:
    """The reflex EMG of each run of ``spacing`` at the rises of the reference, by the rule of the
    people (``half_onset``), and the span of the people at −5 N·m."""
    t = np.arange(-BEFORE, AFTER) / FS * 1000.0
    runs = {}
    for p in sorted((folder / "records").glob("spacing-*.npz")) + sorted((folder / "records").glob("smooth-*.npz")):
        d = np.load(p, allow_pickle=False)
        up = d["rises"]
        up = up[(up - BEFORE >= 0) & (up + AFTER <= d["emg_SOL"].size)]
        runs[p.stem] = reflexes({m: np.stack([d[f"emg_{m}"][i - BEFORE:i + AFTER] for i in up]) for m in TRICEPS},
                                t, None, rule="half")
    out = {"remoto": runs}
    if pj:
        subj = pj["2021a"]["reflex_pulse_step"]
        out["people"] = {m: {k: span([subj[s][m][k] for s in subj], 2 if k in ("peak", "m1", "m1_10ms", "m2") else 1)
                             for k in ("onset_ms", "peak_ms", "peak", "m1", "m1_10ms", "m2")} for m in TRICEPS}
        out["remoto_e8"] = {m: {k: span([r[m][k] for n, r in runs.items() if n.startswith("spacing-2ms-")],
                                        2 if k in ("peak", "m1", "m1_10ms", "m2") else 1)
                                for k in ("onset_ms", "peak_ms", "peak", "m1", "m1_10ms", "m2")} for m in TRICEPS}
    return out


def report_ramps(folder: Path, pj: dict | None, prefix: str = "ramps") -> dict:
    t = np.arange(-BEFORE, AFTER) / FS * 1000.0
    files = sorted((folder / "records").glob(f"{prefix}-*.npz"))
    out = {}
    if files:
        loaded = [np.load(p, allow_pickle=False) for p in files]
        cond = np.concatenate([d["conditions"] for d in loaded])
        pooled = reflexes({m: np.concatenate([d[m] for d in loaded]) for m in TRICEPS}, t, cond)
        each = [reflexes({m: d[m] for m in TRICEPS}, t, d["conditions"]) for d in loaded]
        spread = {}
        for m in TRICEPS:
            for w in WINDOWS:
                for c in ("acceleration", "velocity", "duration"):
                    v = [e[m][f"{w}_effects"][c] for e in each]
                    sd = float(np.std(v, ddof=1)) if len(v) > 1 else None
                    spread[f"{m}_{w}_{c}"] = {"mean": float(np.mean(v)), "sd": sd, "n": len(v),
                                              "se": sd / np.sqrt(len(v)) if sd is not None else None,
                                              "min": float(np.min(v)), "max": float(np.max(v)),
                                              "positive": int(sum(1 for x in v if x > 0))}
                for k in ("onset_ms", "peak_m1_ms", "m1", "m1_10ms", "m2"):
                    v = [e[m][k] for e in each]
                    spread[f"{m}_{k}"] = {"mean": float(np.nanmean(v)), "min": float(np.nanmin(v)),
                                          "max": float(np.nanmax(v)), "n": len(v)}
        out["remoto"] = {"trials": len(files), "pooled": pooled, "between_trials": spread,
                         "torque_before_from_rest": float(np.mean([np.mean(d["torque_before"]) for d in loaded])
                                                          - TORQUE_REST_NM)}
        records = [json.loads(p.with_suffix(".json").read_text(encoding="utf-8")) for p in files]
        rates = [r["spikes_per_s"] for r in records if "spikes_per_s" in r]
        if rates:
            out["remoto"]["spikes_per_s"] = {k: {g: float(np.mean([r[k][g] for r in rates])) for g in rates[0][k]}
                                             for k in rates[0]}
    if pj:
        subj = pj["2021b"]
        summary = {}
        for m in TRICEPS:
            s = {"onset_ms": span([subj[k][m]["onset_ms"] for k in subj], 1),
                 "peak_m1_ms": span([subj[k][m]["peak_m1_ms"] for k in subj], 1)}
            for w in WINDOWS:
                s[w] = span([subj[k][m][w] for k in subj])
                for c in ("acceleration", "velocity", "duration"):
                    vals = [subj[k][m][f"{w}_effects"][c] for k in subj]
                    s[f"{w}_{c}"] = {**span(vals), "positive": int(sum(1 for x in vals if x > 0))}
            summary[m] = s
        out["people"] = summary
        if RAMP_SUBJECT in subj:
            # the subject whose ramps ReMoto follows, with the standard errors of its own regressions
            one = subj[RAMP_SUBJECT]
            out["people_subject_" + RAMP_SUBJECT] = {
                m: {**{k: one[m][k] for k in ("onset_ms", "peak_m1_ms", "m1", "m1_10ms", "m2")},
                    **{f"{w}_effects": one[m][f"{w}_effects"] for w in WINDOWS}} for m in TRICEPS}
            if "remoto" in out:
                # ReMoto's twelve trials together less the subject, over the standard error of the difference
                z = {}
                for m in TRICEPS:
                    for w in WINDOWS:
                        a, b = out["remoto"]["pooled"][m][f"{w}_effects"], one[m][f"{w}_effects"]
                        for c in ("acceleration", "velocity", "duration"):
                            z[f"{m}_{w}_{c}"] = float((a[c] - b[c]) / np.hypot(a[f"se_{c}"], b[f"se_{c}"]))
                out["remoto_less_subject_" + RAMP_SUBJECT + "_in_standard_errors"] = z
    return out


def time_course(folder: Path) -> dict:
    """For each set of runs of the ramps, the EMG of each muscle over the background of the set,
    minus 1, the mean over all its ramps in bins of 5 ms from 30 to 160 ms after the start."""
    t = np.arange(-BEFORE, AFTER) / FS * 1000.0
    out = {}
    for prefix in GROUP2_SETS:
        files = sorted((folder / "records").glob(f"{prefix}-*.npz"))
        if not files:
            continue
        loaded = [np.load(p, allow_pickle=False) for p in files]
        r = {"runs": len(files), "from_ms": list(range(30, 160, 5))}
        for m in TRICEPS:
            mean = np.nanmean(normalise(np.concatenate([d[m] for d in loaded]), t), 0)
            r[m] = [float(np.nanmean(mean[(t >= a) & (t < a + 5)]) - 1.0) for a in r["from_ms"]]
        out[prefix] = r
    return out


def report(args) -> None:
    folder = Path(args.out)
    pj_path = folder / "people.json"
    pj = json.loads(pj_path.read_text(encoding="utf-8")) if pj_path.exists() else None
    results = {"spacing": report_spacing(folder, pj), "ramps": report_ramps(folder, pj),
               "pulse_step": report_pulse_step(folder, pj),
               "ramps_group2": report_ramps(folder, pj, "group2-ramps"),
               "ramps_group2_postural": report_ramps(folder, None, "group2-postural-ramps"),
               "ramps_time_course": time_course(folder)}
    if pj:
        results["people_kg"] = report_people_kg(pj)
        trials = pj["2021a"]["trials"]
        results["people_trials_2021a"] = {
            "trials": len(trials), "emg_samples_restored": sum(t["emg_samples_restored"] for t in trials),
            "mechanical_less_emg_samples": [min(t["mechanical_less_emg_samples"] for t in trials),
                                            max(t["mechanical_less_emg_samples"] for t in trials)],
            "sync_best_lag_samples": sorted({t["sync_best_lag_samples"] for t in trials}),
            "sync_correlation_lowest": min(t["sync_correlation"] for t in trials),
            "sync_correlation_at_0_lowest": min(t["sync_correlation_at_0"] for t in trials)}
        results["pulse_step_segments_people"] = span(
            [pj["2021a"]["reflex_pulse_step"][s]["SOL"]["segments"] for s in pj["2021a"]["reflex_pulse_step"]], 0)
    (folder / "results.json").write_text(json.dumps(results, indent=1, default=float), encoding="utf-8")
    sp = results["spacing"]
    print("K and G of E8 by the spacing of the points (seeds)")
    for dt, r in sp["by_spacing"].items():
        label = dt.replace(",", " ms,") if "," in dt else f"{dt} ms"
        print(f"  {label}: K {', '.join(f'{x:.1f}' for x in r['K'])} (mean {r['K_mean']:.1f}); "
              f"G {', '.join(f'{x:.2f}' for x in r['G'])}")
    rm = results["ramps"].get("remoto")
    if rm:
        print(f"Ramps, ReMoto: {rm['trials']} trials; soleus, per unit, the mean of the trials ± its standard error")
        for w in WINDOWS:
            cells = [f"{c} {rm['between_trials'][f'SOL_{w}_{c}']['mean']:.2f} ± {rm['between_trials'][f'SOL_{w}_{c}']['se'] or 0:.2f}"
                     for c in ("acceleration", "velocity", "duration")]
            print(f"  {w}: " + "; ".join(cells))
    for key, label in (("ramps_group2", "with the group II afferents"),
                       ("ramps_group2_postural", "with the group II afferents and the synapses of postural control")):
        g2 = results[key].get("remoto")
        if g2:
            cells = [f"{m} {g2['pooled'][m]['m2']:.2f}" for m in TRICEPS]
            print(f"Ramps {label}: {g2['trials']} trial{'s' if g2['trials'] != 1 else ''}; M2 over the background, minus 1: " + ", ".join(cells))
    ps = results["pulse_step"]
    if "people" in ps and ps["remoto_e8"]["SOL"]["m1"]["n"]:
        print("Pulse-step, M1 over the background minus 1: people (median of the 10) and E8 (median of the seeds)")
        for m in TRICEPS:
            print(f"  {m}: {text(ps['people'][m]['m1'])} and {text(ps['remoto_e8'][m]['m1'])}")
    print(folder / "results.json")


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("command", choices=["run", "people", "report"])
    p.add_argument("--out", required=True)
    p.add_argument("--vantveld2021a", help="the folder of datasets/vantveld2021a.md (with 13642952/Data.zip)")
    p.add_argument("--vantveld2021b", help="the folder of datasets/vantveld2021b.md (with Data.zip)")
    p.add_argument("--parts", default="spacing,smooth,ramps",
                   help="any of spacing, smooth, ramps, group2 and group2-postural, separated by commas")
    p.add_argument("--keep-runs", action="store_true")
    p.add_argument("--jar")
    p.add_argument("--java")
    args = p.parse_args(argv)
    {"run": run, "people": people, "report": report}[args.command](args)


if __name__ == "__main__":
    main()
