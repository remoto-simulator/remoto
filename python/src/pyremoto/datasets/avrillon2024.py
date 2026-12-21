"""Avrillon, Hug, Enoka, Caillet and Farina (2024, eLife 13:RP97085; figshare 24640944, CC BY 4.0;
``datasets/avrillon2024.md``): the motor units of the tibialis anterior of one subject from 10 to 80%
MVC, identified from four grids of 64 electrodes.

The record has the eight files of subject S1 in dorsiflexion, ``S1_<level>_DF.otb+_decomp.mat_edited.mat``
at 10, 20, 30, 40, 50, 60, 70 and 80% MVC, the output of MUedit after manual editing, one trapezoidal
contraction each (a ramp of 5% MVC/s; a plateau of 20 s up to 40%, 15 s at 50 and 60% and about 10 s
at 70 and 80%). The other files of the source (the dorsiflexion of S2 to S8 and the knee extension)
are not in the record, so they are not read. What a file has, and how it is returned:

- ``edition.Distimeclean``, the discharges of each unit after editing, one cell per grid, in samples
  counted from 1, at ``signal.fsamp`` (2048 Hz): the trains, in ms from the first sample, the units
  of the four grids together (see below);
- ``signal.path``, the force, and ``signal.target``, the trapezoid shown to the subject: the series
  ``"force"`` and ``"target"``, both **in % MVC** (calibrated by the authors: the target goes from 0
  to the level of the file name and the force follows it);
- ``parameters``, the settings of the decomposition: ``duplicatesthresh`` (0.3) is used below;
- ``signal.data``, the EMG of the 256 electrodes and the auxiliary channels, is read only by
  :func:`load_avrillon2024_grids`, below.

**The raw EMG of each grid** (issue #116). :func:`load_avrillon2024_grids` returns, for one file, the
EMG of each grid of 64 electrodes, as stored (rows 1 to 64 of ``signal.data`` for the first grid, 65
to 128 for the second, and so on), with the two references of its units: ``edition.Distimeclean``,
the discharges after editing, and ``signal.Dischargetimes``, those of the automatic decomposition of
MUedit before editing, both in samples counted from 0, grid by grid and without merging the
duplicates; and the settings of ``parameters``. The window that MUedit decomposed is not in the
file: ``window`` is the samples where the target is at least ``parameters.thresholdtarget`` (0.8) of
its largest value, the plateau and the top of the ramps (this reader's choice).

**The units found by two grids.** A unit under two grids can be identified by both. With
``duplicates="remove"`` (the default) they are merged after the criterion of MUedit for duplicates:
two units of different grids are the same when they share at least ``duplicatesthresh`` of their
discharges (the threshold of the file), and of the two the unit whose intervals have the lower
coefficient of variation stays. How the shared discharges are counted is this reader's: those of
the unit with fewer discharges that have a discharge of the other within one sample
(:data:`DUPLICATE_TOLERANCE`), at the lag of up to 10 samples (about 5 ms) either way that gives the
most (:data:`DUPLICATE_MAX_LAG`). The pairs are taken in order (grid by grid, unit by unit), and a
unit already removed takes no further part. In the eight files this finds one pair at 40% MVC and
21 at 60% MVC, which leaves 611 units (60 to 88 a file). ``info["grid"]`` gives the grid (1 to 4) of each unit returned
and ``info["duplicates"]`` each pair found: the unit kept, the one removed (as ``(grid, unit)``,
counted from 1 in the order of the file) and the share of common discharges. With
``duplicates="keep"`` every unit of every grid is returned.
"""

from __future__ import annotations

import math
import re
from dataclasses import dataclass, field
from typing import Iterable, Iterator, Sequence

import numpy as np

from .files import DatasetFolder, load_mat
from .recording import Recording, series, spike_output

__all__ = ["load_avrillon2024", "load_avrillon2024_grids", "Grids", "merge_grids", "common_share",
           "DUPLICATE_TOLERANCE", "DUPLICATE_MAX_LAG", "DUPLICATE_THRESHOLD"]

KEY = "avrillon2024"
#: Two discharges are common when they are this many samples apart or fewer.
DUPLICATE_TOLERANCE = 1
#: The largest lag (samples) between the trains of two grids that is tried.
DUPLICATE_MAX_LAG = 10
#: ``duplicatesthresh`` of the files, for a file without it.
DUPLICATE_THRESHOLD = 0.3

_NAME = re.compile(r"^S(\d+)_(\d+)_DF\.otb\+_decomp\.mat_edited\.mat$")


def _cells(c) -> list:
    """The elements of a cell read with ``squeeze_me``: an array of objects, or a single element."""
    if isinstance(c, np.ndarray) and c.dtype == object:
        return list(c.ravel())
    return [c]


def _units(grid) -> list[np.ndarray]:
    """The units of one grid: a cell of several is an array of objects; that of a single unit is the
    array of its samples, which is one unit, not several; an empty cell has none."""
    if isinstance(grid, np.ndarray) and grid.dtype == object:
        return [np.sort(np.asarray(u, dtype=float).ravel()) for u in grid.ravel()]
    u = np.asarray(grid, dtype=float).ravel()
    return [np.sort(u)] if u.size else []


def common_share(a: Sequence[float], b: Sequence[float], *, tolerance: float = DUPLICATE_TOLERANCE,
                 max_lag: int = DUPLICATE_MAX_LAG) -> float:
    """The share of the discharges of the unit with fewer that the other has within ``tolerance``,
    at the lag of ``-max_lag`` to ``max_lag`` (whole samples) that gives the most. ``a`` and ``b``
    are sorted discharge times in samples."""
    a, b = np.asarray(a, dtype=float), np.asarray(b, dtype=float)
    if a.size == 0 or b.size == 0:
        return 0.0
    best = 0
    for lag in range(-max_lag, max_lag + 1):
        c = b + lag
        i = np.clip(np.searchsorted(c, a), 1, c.size - 1)
        near = np.minimum(np.abs(a - c[i - 1]), np.abs(a - c[i])) <= tolerance
        best = max(best, int(near.sum()))
    return best / min(a.size, b.size)


def _cv(t: np.ndarray) -> float:
    d = np.diff(t)
    return float(d.std(ddof=1) / d.mean()) if d.size > 2 else math.inf


def merge_grids(grids: Sequence[Sequence[Sequence[float]]], threshold: float = DUPLICATE_THRESHOLD, *,
                tolerance: float = DUPLICATE_TOLERANCE, max_lag: int = DUPLICATE_MAX_LAG):
    """The units of several grids together, each unit found by two grids once (see the module).

    ``grids`` is, for each grid, the discharge times of its units in samples. Returns the units kept,
    as ``(grid, unit)`` counted from 0 in the order given, and the pairs found, as ``(kept, removed,
    share)``."""
    every = [(g, k, np.sort(np.asarray(u, dtype=float).ravel())) for g, units in enumerate(grids)
             for k, u in enumerate(units)]
    out: set[int] = set()
    pairs = []
    for i in range(len(every)):
        for j in range(i + 1, len(every)):
            if every[i][0] == every[j][0] or i in out or j in out:
                continue
            share = common_share(every[i][2], every[j][2], tolerance=tolerance, max_lag=max_lag)
            if share >= threshold:
                kept, removed = (i, j) if _cv(every[i][2]) <= _cv(every[j][2]) else (j, i)
                out.add(removed)
                pairs.append(((every[kept][0], every[kept][1]), (every[removed][0], every[removed][1]), share))
    kept = [(g, k) for n, (g, k, _) in enumerate(every) if n not in out]
    return kept, pairs


def load_avrillon2024(folder, *, conditions: Iterable[str] | None = None, duplicates: str = "remove",
                      check: str = "hash") -> Iterator[Recording]:
    """The recordings of Avrillon et al. (2024) in ``folder``, one per file, from 10 to 80% MVC: the
    tibialis anterior (``muscle`` ``"TA"``) of subject S1.

    ``conditions`` (``"10% MVC"`` to ``"80% MVC"``) chooses the files; only those are checked against
    the record, first, and a missing or changed one is named in the error. ``duplicates`` is
    ``"remove"`` (the units found by two grids once; the default) or ``"keep"`` (see the module).
    """
    if duplicates not in ("remove", "keep"):
        raise ValueError(f"duplicates must be 'remove' or 'keep', not {duplicates!r}")
    conditions = None if conditions is None else set(conditions)
    d = DatasetFolder(KEY, folder, check=check)
    try:
        chosen = []
        for name in d.record.names:
            m = _NAME.match(name)
            if m and (conditions is None or f"{int(m.group(2))}% MVC" in conditions):
                chosen.append((name, int(m.group(1)), int(m.group(2))))
        d.require([c[0] for c in chosen])
        for name, subject, level in chosen:
            with d.open(name) as fh:
                mat = load_mat(fh, variable_names=["edition", "signal", "parameters"], squeeze_me=True,
                               struct_as_record=False)
            signal, edition = mat["signal"], mat["edition"]
            rate = float(signal.fsamp)
            grids = [[u - 1.0 for u in _units(g)] for g in _cells(edition.Distimeclean)]
            threshold = float(getattr(mat.get("parameters"), "duplicatesthresh", DUPLICATE_THRESHOLD))
            if duplicates == "remove":
                kept, pairs = merge_grids(grids, threshold)
            else:
                kept, pairs = [(g, k) for g, units in enumerate(grids) for k in range(len(units))], []
            trains = [grids[g][k] * 1000.0 / rate for g, k in kept]
            condition = f"{level}% MVC"
            yield Recording(
                dataset=KEY, source=name, subject=f"S{subject}", muscle="TA", condition=condition, rate_hz=rate,
                spikes=spike_output(KEY, "TA", trains, label=f"TA units, S{subject}, {condition}"),
                series={"force": series(KEY, "force", np.asarray(signal.path, dtype=float).ravel(), rate_hz=rate,
                                        unit="% MVC", nucleus="TA", quantity="force", label="force"),
                        "target": series(KEY, "target", np.asarray(signal.target, dtype=float).ravel(), rate_hz=rate,
                                         unit="% MVC", nucleus="TA", quantity="target", label="target")},
                info={"rate_assumed": False, "force_calibrated": True, "level_pct": float(level),
                      "grid": np.array([g + 1 for g, _ in kept], dtype=int),
                      "units_per_grid": [len(u) for u in grids],
                      "duplicates": [((a[0] + 1, a[1] + 1), (b[0] + 1, b[1] + 1), float(s)) for a, b, s in pairs],
                      "duplicates_threshold": threshold if duplicates == "remove" else None})
    finally:
        d.close()


#: The rows of ``signal.data`` of one grid.
ELECTRODES_PER_GRID = 64


@dataclass
class Grids:
    """The raw EMG of the grids of one file of Avrillon et al. (2024), with the discharges of their
    units (see the module). ``emg[g]`` is electrodes by samples; ``edited[g]`` and ``automatic[g]``
    the discharges of each unit of grid ``g``, in samples counted from 0; ``window`` ``[start, stop)``
    in samples."""

    source: str
    subject: str
    condition: str
    rate_hz: float
    emg: list[np.ndarray]
    edited: list[list[np.ndarray]]
    automatic: list[list[np.ndarray]]
    target: np.ndarray
    force: np.ndarray
    window: tuple[int, int]
    parameters: dict = field(default_factory=dict)


_PARAMETERS = ("NITER", "nbextchan", "contrastfunc", "silthr", "covthr", "duplicatesthresh", "thresholdtarget",
               "peeloff", "peeloffwin", "refineMU", "nwindows", "differentialmode", "CoVDR")


def load_avrillon2024_grids(folder, condition: str, *, check: str = "hash") -> Grids:
    """The raw EMG of the four grids of one file of Avrillon et al. (2024), ``condition`` ``"10% MVC"``
    to ``"80% MVC"``, with the edited and the automatic discharges of each grid (see the module)."""
    d = DatasetFolder(KEY, folder, check=check)
    try:
        names = [n for n in d.record.names if (m := _NAME.match(n)) and f"{int(m.group(2))}% MVC" == condition]
        if not names:
            raise ValueError(f"no file of the record is at {condition!r}")
        (name,) = names
        d.require([name])
        with d.open(name) as fh:
            mat = load_mat(fh, variable_names=["edition", "signal", "parameters"], squeeze_me=True,
                           struct_as_record=False)
    finally:
        d.close()
    signal, edition, par = mat["signal"], mat["edition"], mat.get("parameters")
    data = np.asarray(signal.data, dtype=float)
    n_grids = int(signal.ngrid)
    emg = [data[g * ELECTRODES_PER_GRID:(g + 1) * ELECTRODES_PER_GRID] for g in range(n_grids)]
    edited = [[u - 1.0 for u in _units(g)] for g in _cells(edition.Distimeclean)]
    auto = np.asarray(signal.Dischargetimes, dtype=object).reshape(n_grids, -1)
    automatic = [[np.sort(np.asarray(u, dtype=float).ravel()) - 1.0 for u in row if np.size(u) > 0] for row in auto]
    target = np.asarray(signal.target, dtype=float).ravel()
    parameters = {k: getattr(par, k) for k in _PARAMETERS if par is not None and hasattr(par, k)}
    share = float(parameters.get("thresholdtarget", 0.8))
    above = np.flatnonzero(target >= share * target.max())
    m = _NAME.match(name)
    return Grids(source=name, subject=f"S{int(m.group(1))}", condition=condition, rate_hz=float(signal.fsamp),
                 emg=emg, edited=edited, automatic=automatic, target=target,
                 force=np.asarray(signal.path, dtype=float).ravel(), window=(int(above[0]), int(above[-1]) + 1),
                 parameters=parameters)
