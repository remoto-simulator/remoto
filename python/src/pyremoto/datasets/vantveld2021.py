"""Van 't Veld et al. (2021a and 2021b; 4TU.ResearchData, CC BY 4.0; ``datasets/vantveld2021a.md``
and ``datasets/vantveld2021b.md``): the ankle of ten adults on a device that turns it, with the
torque, the position and the surface EMG of the soleus, the tibialis anterior and the two
gastrocnemii.

- **2021a**, :func:`load_vantveld2021a`: the separation of intrinsic stiffness and reflex gain.
  ``13642952/Data.zip`` holds, for each subject, four trials of ``D01_SepStiffnessIdent`` (some
  subjects have three), each of five periods of 60 s at a mean torque of 0 or −5 N·m, under a
  pulse-step perturbation of 0.035 rad, with the estimates of the device's online identification.
- **2021b**, :func:`load_vantveld2021b`: the stretch reflexes. ``Data.zip`` holds, for each
  subject, twelve trials of ``E11_StretchCharacteristics``, each of 49 ramp-and-hold perturbations
  into dorsiflexion, one per condition of duration, maximal velocity and maximal acceleration.

The reader returns one :class:`Recording` per trial. Its mechanical signals, at the 2048 Hz of the
device, are the series ``"position"`` and ``"position_reference"`` (rad), ``"velocity"`` and
``"velocity_reference"`` (rad/s) and ``"torque"`` (N·m), with times from the first sample. They are
read as the code of the group reads them (``Code.zip``, MIT; read as text, not run: ``loadData.m``):

- the positions less their first sample and less half the amplitude of the perturbation
  (0.035 rad), so that the perturbation of 2021a goes from −0.0175 to +0.0175 rad;
- the torque less the torque at rest that the device recorded at the start of the trial, or of the
  session when the trial says so (``isLocalTqNorm``);
- in the convention of the device, which is the opposite of that of the articles (positive in
  dorsiflexion there): the code of the group changes the sign of what it identifies, not of the
  signals.

With ``emg=True`` the EMG comes as ``"emg-SOL"``, ``"emg-TA"``, ``"emg-MG"`` and ``"emg-LG"`` (µV,
as recorded, unfiltered), with the samples the EMG system lost put back by repeating the last one,
as ``interpolateEMGData.m`` does (the sawtooth of the last channel says where; ``info`` gives how
many). Its clock is its own, and in 2021a it is brought to that of the device: the EMG system also
recorded the position (``"Achilles Sync."``), and :func:`synchronize_emg`, a port of
``synchronizePosEMG.m``, sets the first and the last high levels of that copy on those of the
measured position and spaces the samples in between evenly. In 2021b the EMG system recorded a
digital channel, high during each ramp, and its rising edges give the onsets on the EMG's own clock
(``info["emg_ramp_onsets"]``), as the group used it; the times of the EMG there start at its first
sample.

``info`` has, for both, ``"subject"`` and ``"trial"`` as the files name them, ``"fs_hz"``,
``"initial_torque"`` and ``"emg_samples_restored"``; for 2021a ``"psp_t_step_s"`` (the length of a
step of the perturbation, which sets the longest lag of the reflex), ``"psp_t_edge_s"``,
``"screen"`` (what the subject saw: ``"K"`` or ``"G"``) and ``"periods"``, one dict per period:
``"end"`` (the index of its last sample + 1, as the code of the group places it), ``"target_nm"``
and the online ``"K"`` and ``"G"`` of the device at its end (positive, as the file has them); for
2021b ``"conditions"`` (49 rows of duration in s, maximal velocity in rad/s and maximal acceleration
in rad/s², in the order of the ramps), ``"ramp_onsets"`` (the sample of the device at which each
ramp of the reference starts) and ``"torque_target_nm"``.
"""

from __future__ import annotations

import io
import re
from typing import Iterable, Iterator

import numpy as np

from .files import DatasetError, DatasetFolder
from .recording import Recording, series

__all__ = ["load_vantveld2021a", "load_vantveld2021b", "synchronize_emg", "restore_emg_samples",
           "ramp_onsets"]

KEY_A, ZIP_A = "vantveld2021a", "13642952/Data.zip"
KEY_B, ZIP_B = "vantveld2021b", "Data.zip"
FS_HZ = 2048.0
PERTURBATION_RAD = 0.035
#: The columns of ``AchData`` (0-based), as ``loadData.m`` takes them.
COLUMNS = {"time": 0, "position": 1, "velocity": 2, "torque": 3, "position_reference": 5,
           "velocity_reference": 6}
#: The rows of ``EMGData``.
EMG_CHANNELS = ("SOL", "TA", "MG", "LG")
_TRIAL = re.compile(r"^Subject(\d{3})/([^/]+)/(Trial\w+)\.mat$")


def _h5():
    try:
        import h5py
    except ImportError as e:  # pragma: no cover
        raise ImportError("van 't Veld et al. (2021) is in MAT v7.3 files, which need h5py: "
                          "pip install \"pyremoto[datasets]\"") from e
    return h5py


def _scalar(group, name: str, default=None):
    if name not in group:
        return default
    return float(np.asarray(group[name]).ravel()[0])


def _text(dataset) -> str:
    return "".join(chr(int(c)) for c in np.asarray(dataset).ravel())


def restore_emg_samples(emg: np.ndarray, sawtooth_row: int = 5) -> tuple[np.ndarray, int]:
    """The EMG (channels × samples) with each lost sample put back by repeating the one before, as
    ``interpolateEMGData.m``: the sawtooth rises by 2 each sample, modulo 64, so a step of another
    size says how many samples are missing (the fewest it can be)."""
    emg = np.asarray(emg, dtype=float)
    saw = emg[sawtooth_row]
    d = np.diff(saw)
    missing = np.flatnonzero((d != 2) & (d != -62))
    if missing.size == 0:
        return emg, 0
    parts, start, added = [], 0, 0
    for k in missing:
        n = int(np.mod(saw[k + 1] - saw[k] - 2, 64) // 2)
        parts.append(emg[:, start:k + 1])
        fill = np.repeat(emg[:, k:k + 1], n, axis=1)
        fill[sawtooth_row] = np.mod(saw[k] + 2 * np.arange(1, n + 1), 64)
        parts.append(fill)
        start, added = k + 1, added + n
    parts.append(emg[:, start:])
    return np.concatenate(parts, axis=1), added


def _levels(x: np.ndarray) -> tuple[float, float]:
    """The low and the high level of a two-level signal, without its overshoots: the most frequent
    value in the lower three quarters of its range and in the upper quarter (``hist`` of 5000 bins)."""
    counts, edges = np.histogram(x, bins=5000)
    centres = (edges[:-1] + edges[1:]) / 2
    low = centres[int(np.argmax(counts[:3750]))]
    high = centres[3749 + int(np.argmax(counts[3749:]))]
    return float(low), float(high)


def _first(mask: np.ndarray) -> int:
    """The 1-based position of the first true, as MATLAB's ``find(..., 1, 'first')``."""
    i = np.flatnonzero(mask)
    if i.size == 0:
        raise DatasetError("the synchronisation signal never reaches its high level")
    return int(i[0]) + 1


def synchronize_emg(sync_mech: np.ndarray, sync_emg: np.ndarray, t_mech: np.ndarray) -> np.ndarray:
    """The times of the EMG samples on the clock of the device: a port of ``synchronizePosEMG.m``
    (van 't Veld et al., 2021, MIT) for the case of 2021a, both at the same rate.

    The copy of the position that the EMG system recorded is scaled to the levels of the measured
    position (``sync_mech``, centred as the reader centres it); the first sample above zero of each
    sets the start, and the last edge of each the end, and the samples in between are spaced evenly.
    Where the EMG started before the device, or ended after it, its times are extended at the same
    spacing."""
    sync_mech = np.asarray(sync_mech, dtype=float)
    t_mech = np.asarray(t_mech, dtype=float)
    lo_m, hi_m = _levels(sync_mech)
    lo_e, hi_e = _levels(np.asarray(sync_emg, dtype=float))
    s = (np.asarray(sync_emg, dtype=float) - lo_e) / (hi_e - lo_e) * (hi_m - lo_m) + lo_m
    n_m, n_e = sync_mech.size, s.size
    start = _first(sync_mech > 0) - _first(s > 0)
    rm, re_ = sync_mech[::-1], s[::-1]
    if s[-1] <= 0:
        if sync_mech[-1] <= 0:
            end = _first(re_ > 0) - _first(rm > 0)
        else:
            last_low = int(np.flatnonzero(sync_mech <= 0)[-1]) + 1
            end = _first(re_ > 0) - (_first(sync_mech[:last_low][::-1] > 0) + n_m - last_low)
    else:
        if sync_mech[-1] <= 0:
            last_high = int(np.flatnonzero(sync_mech > 0)[-1]) + 1
            end = _first(re_ <= 0) - (_first(sync_mech[:last_high][::-1] <= 0) + n_m - last_high)
        else:
            end = _first(re_ <= 0) - _first(rm <= 0)
    t0 = t_mech[max(start, 0)]
    t1 = t_mech[n_m - 1 + min(end, 0)]
    inner = np.linspace(t0, t1, n_e + min(start, 0) - max(end, 0))
    dt = float(np.mean(np.diff(inner)))
    before = np.arange(start, 0) * dt + inner[0] if start < 0 else np.empty(0)
    after = np.arange(1, end + 1) * dt + inner[-1] if end > 0 else np.empty(0)
    return np.concatenate((before, inner, after))


def ramp_onsets(velocity_reference: np.ndarray, *, moving: float = 0.5, still: float = 1e-3) -> np.ndarray:
    """The sample at which each ramp of the reference starts: for each rise of the velocity of the
    reference above ``moving`` (rad/s), the first sample after the last one at or below ``still``."""
    v = np.asarray(velocity_reference, dtype=float)
    up = v > moving
    rises = np.flatnonzero(up[1:] & ~up[:-1]) + 1
    return np.array([j - int(np.argmax(v[j::-1] <= still)) + 1 for j in rises], dtype=int)


def _names(z: DatasetFolder, zip_name: str, part: str, subjects, trials) -> list[tuple[str, str, str]]:
    want_s = None if subjects is None else {f"{int(s):03d}" if not isinstance(s, str) else s.zfill(3)
                                            for s in subjects}
    want_t = None if trials is None else set(trials)
    out = []
    for m in z.members(zip_name):
        g = _TRIAL.match(m)
        if not g or g.group(2) != part:
            continue
        if (want_s is None or g.group(1) in want_s) and (want_t is None or g.group(3) in want_t):
            out.append((m, g.group(1), g.group(3)))
    return sorted(out)


def _mechanical(dataset: str, ach: np.ndarray, settings, session) -> tuple[dict, float]:
    out = {}
    for name in ("position", "position_reference"):
        x = ach[COLUMNS[name]].astype(float)
        out[name] = x - x[0] - PERTURBATION_RAD / 2
    for name in ("velocity", "velocity_reference"):
        out[name] = ach[COLUMNS[name]].astype(float)
    local = _scalar(settings, "isLocalTqNorm", 0.0) == 1
    tq0 = _scalar(settings, "initialTorque") if local else _scalar(session, "InitialTorque")
    out["torque"] = ach[COLUMNS["torque"]].astype(float) - tq0
    return out, float(tq0)


def _series(dataset: str, signals: dict, fs: float) -> dict:
    units = {"position": "rad", "position_reference": "rad", "velocity": "rad/s",
             "velocity_reference": "rad/s", "torque": "N·m"}
    return {k: series(dataset, k, v, rate_hz=fs, unit=units[k], element="articulacao") for k, v in signals.items()}


def load_vantveld2021a(folder, *, subjects: Iterable | None = None, trials: Iterable[str] | None = None,
                       emg: bool = False, check: str = "hash") -> Iterator[Recording]:
    """The trials of the separation of intrinsic stiffness and reflex gain (2021a), one
    :class:`Recording` each, checked against ``datasets/vantveld2021a.md`` first.

    ``subjects`` as numbers (6) or as the files write them (``"006"``); ``trials`` as ``"Trial4C1R1"``.
    """
    h5py = _h5()
    z = DatasetFolder(KEY_A, folder, check=check)
    z.require([ZIP_A])
    for member, subject, trial in _names(z, ZIP_A, "D01_SepStiffnessIdent", subjects, trials):
        with h5py.File(io.BytesIO(z.read_member(ZIP_A, member)), "r") as f:
            o = f["OutputData"]
            ts, session = o["TrialSettings"], o["SessionSettings"]
            ach = np.asarray(o["AchData"])
            fs = _scalar(ts, "fsAch")
            signals, tq0 = _mechanical(KEY_A, ach, ts, session)
            sysid = o["SysID"]
            reflex = np.asarray(sysid["Reflexive"]).ravel()
            offset = ach.shape[1] - reflex.size
            ends = np.asarray(sysid["holdEndIndices"]).ravel().astype(int) + offset
            states = np.asarray(sysid["holdStates"]).T
            periods = [{"end": int(e), "target_nm": float(st[0]), "K": float(st[1]), "G": float(st[2])}
                       for e, st in zip(ends, states)]
            screen = _text(ts["subjectScreen"]) if "subjectScreen" in ts else ""
            info = {"subject": subject, "trial": trial, "fs_hz": fs, "initial_torque": tq0,
                    "psp_t_step_s": _scalar(ts, "pspTStep"), "psp_t_edge_s": _scalar(ts, "pspTEdge"),
                    "screen": screen, "periods": periods, "emg_samples_restored": 0}
            out = _series(KEY_A, signals, fs)
            if emg:
                e = np.asarray(o["EMGData"]).T
                e, info["emg_samples_restored"] = restore_emg_samples(e)
                t_mech = np.arange(ach.shape[1]) / fs
                times = synchronize_emg(signals["position"], e[4], t_mech) * 1000.0
                fs_e = _scalar(ts, "fsEMG")
                info["fs_emg_hz"] = fs_e
                for i, m in enumerate(EMG_CHANNELS):
                    out[f"emg-{m}"] = series(KEY_A, f"emg-{m}", e[i], times_ms=times, unit="µV", nucleus=m)
                out["emg-sync"] = series(KEY_A, "emg-sync", e[4], times_ms=times, unit="")
        yield Recording(dataset=KEY_A, source=f"{ZIP_A}:{member}", subject=subject, muscle=None,
                        condition=trial, rate_hz=fs, series=out, info=info)


def load_vantveld2021b(folder, *, subjects: Iterable | None = None, trials: Iterable[str] | None = None,
                       emg: bool = True, check: str = "hash") -> Iterator[Recording]:
    """The trials of the stretch reflexes (2021b), one :class:`Recording` each, checked against
    ``datasets/vantveld2021b.md`` first. Trials without perturbations (``isPert`` 0) are skipped."""
    h5py = _h5()
    z = DatasetFolder(KEY_B, folder, check=check)
    z.require([ZIP_B])
    for member, subject, trial in _names(z, ZIP_B, "E11_StretchCharacteristics", subjects, trials):
        with h5py.File(io.BytesIO(z.read_member(ZIP_B, member)), "r") as f:
            o = f["OutputData"]
            ts, session = o["TrialSettings"], o["SessionSettings"]
            if _scalar(ts, "isPert", 1.0) != 1:
                continue
            ach = np.asarray(o["AchData"])
            fs = _scalar(ts, "fsAch")
            signals, tq0 = _mechanical(KEY_B, ach, ts, session)
            conditions = np.asarray(ts["redCondOrder"]).T.astype(float)
            onsets = ramp_onsets(signals["velocity_reference"])
            if onsets.size != conditions.shape[0]:
                raise DatasetError(f"{member}: {onsets.size} ramps for {conditions.shape[0]} conditions")
            info = {"subject": subject, "trial": trial, "fs_hz": fs, "initial_torque": tq0,
                    "conditions": conditions, "ramp_onsets": onsets,
                    "torque_target_nm": _scalar(ts, "torqueTarget"), "emg_samples_restored": 0}
            out = _series(KEY_B, signals, fs)
            if emg:
                e = np.asarray(o["EMGData"]).T
                e, info["emg_samples_restored"] = restore_emg_samples(e)
                fs_e = _scalar(ts, "fsEMG")
                high = e[4] > 4
                info["emg_ramp_onsets"] = np.flatnonzero(high[1:] & ~high[:-1]) + 1
                info["fs_emg_hz"] = fs_e
                for i, m in enumerate(EMG_CHANNELS):
                    out[f"emg-{m}"] = series(KEY_B, f"emg-{m}", e[i], rate_hz=fs_e, unit="µV", nucleus=m)
                out["emg-digital"] = series(KEY_B, "emg-digital", e[4], rate_hz=fs_e, unit="")
        yield Recording(dataset=KEY_B, source=f"{ZIP_B}:{member}", subject=subject, muscle=None,
                        condition=trial, rate_hz=fs, series=out, info=info)
