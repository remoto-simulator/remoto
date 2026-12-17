"""Caillet, Avrillon, Kundu, Yu, Phillips, Modenese and Farina (2023, eNeuro 10:ENEURO.0064-23.2023;
figshare 22149287, CC BY 4.0; ``datasets/caillet2023.md``): the motor units of the tibialis anterior
identified from four grids of 64 electrodes.

The record is one zip, ``Caillet_et_al_2023_supplementary_data.zip``, and the ten MAT files that are
read from inside it: those of ``Supplementary_data/PROCESSED_256_CHANNELS/Final_datasets_4_64/``,
the four grids decomposed one by one and merged with the duplicates removed, which the README of the
dataset calls the largest samples of the study. The zip has files of the same names in
``Final_datasets_256`` (the 256 channels decomposed together): they are other files, and they are not
read. The files are read from the zip in place, or from a copy of it extracted under the folder (the
whole zip or a part of it, as long as the files stay in a folder ``Final_datasets_4_64``); where both
are there, the extracted copy is read.

One file per subject and level, the isometric dorsiflexion at 30% MVC (S1 to S6) and at 50% MVC
(S1, S3, S4 and S6), one trapezoidal contraction each (a ramp of about 5% MVC/s; a plateau of about
20 s at 30% and 14 s at 50%). What a file has, and how it is returned:

- ``MUPulses``, the discharges of each unit in samples counted from 1, at the rate of the file
  (``fsamp``, 2048 Hz): the trains, in ms from the first sample;
- ``PNR``, the pulse-to-noise ratio of each unit (dB): ``info["pnr_db"]``. The authors kept a few
  units below 28 dB whose trains looked right;
- ``ref_signal``, the force: the series ``"force"``, **not calibrated**. The README gives it in
  volts, but in each file its maximum is exactly 1, so it appears divided by its own maximum (the
  unit is given as ``"a.u."``); in ``S2_30MVC.mat`` its sign is inverted (it falls during the
  contraction). The level of the contraction is only in the file name (``condition`` and
  ``info["level_pct"]``): a comparison in % MVC scales the force so that its plateau is the level;
- ``SIG``, the EMG of the 256 electrodes, is not read.

The check against the record is of the files that are read: before anything is read, each file
chosen has to be there, with the size of the record (an extracted file, or the zip that holds it),
and each is compared with the hash of the record as it is read, so that it is read once. The zip as
a whole is not hashed: it holds 4 GB of raw signals that are not read. ``DatasetFolder.require(names,
within="Final_datasets_4_64/")`` would check the same files, but it reads each of them once to hash
it and the reader would read it again: here each file of about 150 MB is read once.
"""

from __future__ import annotations

import hashlib
import re
from pathlib import Path
from typing import Iterable, Iterator

import numpy as np

from .files import DatasetError, DatasetFolder, FileCheck, Verification, load_mat
from .recording import Recording, series, spike_output

__all__ = ["load_caillet2023", "ZIP", "FOLDER"]

KEY = "caillet2023"
#: The one file of the source.
ZIP = "Caillet_et_al_2023_supplementary_data.zip"
#: The folder of the zip whose files are read (the four grids merged, duplicates removed).
FOLDER = "Final_datasets_4_64"

_NAME = re.compile(r"^S(\d+)_(\d+)MVC\.mat$")


def _units(mu) -> list[np.ndarray]:
    """The units of a ``MUPulses`` read with ``squeeze_me``: a cell of several becomes an array of
    objects, and that of a single unit the array of its samples, which is one unit, not several."""
    if isinstance(mu, np.ndarray) and mu.dtype == object:
        return [np.asarray(u, dtype=float).ravel() for u in mu.ravel()]
    return [np.asarray(mu, dtype=float).ravel()]


def _locate(d: DatasetFolder, name: str) -> tuple[Path | None, str | None]:
    """Where the file ``name`` of ``Final_datasets_4_64`` is: a path of an extracted copy, or the
    member of the zip; ``(None, None)`` when it is in neither."""
    path = d.path(name, within=f"{FOLDER}/")
    if path is not None:
        return path, None
    if d.path(ZIP) is not None:
        for member in d.members(ZIP):
            if member == f"{FOLDER}/{name}" or member.endswith(f"/{FOLDER}/{name}"):
                return None, member
    return None, None


def _check(d: DatasetFolder, names: list[str], check: str) -> dict[str, tuple[Path | None, str | None]]:
    """Finds the files and checks what can be checked before reading them (the sizes of the
    extracted files and of the zip), raising :class:`DatasetError` with every one missing or changed."""
    out = Verification(KEY, d.folder)
    where = {}
    zip_checked = False
    for name in names:
        entry = d.record.file(name)
        path, member = _locate(d, name)
        where[name] = (path, member)
        if path is None and member is None:
            out.checks.append(FileCheck(name, "missing", detail=f"neither under the folder in {FOLDER}/ nor in {ZIP}"))
        elif path is not None:
            size = path.stat().st_size
            if check != "none" and size != entry.bytes:
                out.checks.append(FileCheck(name, "changed", str(path),
                                            f"{size:,} bytes, the record has {entry.bytes:,}"))
            else:
                out.checks.append(FileCheck(name, "ok" if check != "none" else "unchecked", str(path)))
        else:
            out.checks.append(FileCheck(name, "ok" if check != "none" else "unchecked", f"{ZIP}:{member}"))
            if not zip_checked:
                zip_checked = True
                z = d.path(ZIP)
                size, expected = z.stat().st_size, d.record.file(ZIP).bytes
                if check != "none" and size != expected:
                    out.checks.append(FileCheck(ZIP, "changed", str(z), f"{size:,} bytes, the record has {expected:,}"))
    out.raise_if_failed()
    return where


def _read(d: DatasetFolder, name: str, path: Path | None, member: str | None, check: str) -> bytes:
    """The bytes of a file of the record, compared with the record as they are read."""
    data = path.read_bytes() if path is not None else d.read_member(ZIP, member)
    entry = d.record.file(name)
    where = str(path) if path is not None else f"{ZIP}:{member}"
    if check != "none" and len(data) != entry.bytes:
        raise DatasetError(f"{KEY}: changed: {name} ({where}: {len(data):,} bytes, the record has {entry.bytes:,})")
    if check == "hash":
        algorithm, expected = ("sha256", entry.sha256) if entry.sha256 else ("md5", entry.md5)
        if expected and hashlib.new(algorithm, data).hexdigest() != expected:
            raise DatasetError(f"{KEY}: changed: {name} ({where}: another {algorithm})")
    return data


def load_caillet2023(folder, *, subjects: Iterable[int] | None = None, conditions: Iterable[str] | None = None,
                     check: str = "hash") -> Iterator[Recording]:
    """The recordings of Caillet et al. (2023) in ``folder``, one per file, in the order of the
    record: the tibialis anterior (``muscle`` ``"TA"``) of one subject at one level.

    ``subjects`` (numbers, 1 to 6) and ``conditions`` (``"30% MVC"``, ``"50% MVC"``) choose the
    files; only those are checked and read. ``check`` is that of :class:`DatasetFolder`: a missing
    file, or one of another size, is named in the error before anything is read, and one with another
    hash when it is read. ``folder`` holds the zip, a copy extracted from it, or both (see the module).
    """
    subjects = None if subjects is None else {int(s) for s in subjects}
    conditions = None if conditions is None else set(conditions)
    d = DatasetFolder(KEY, folder, check=check)
    try:
        chosen = []
        for name in d.record.names:
            m = _NAME.match(name)
            if not m:
                continue
            subject, level = int(m.group(1)), int(m.group(2))
            if (subjects is None or subject in subjects) and (conditions is None or f"{level}% MVC" in conditions):
                chosen.append((name, subject, level))
        where = _check(d, [c[0] for c in chosen], check)
        for name, subject, level in chosen:
            path, member = where[name]
            mat = load_mat(_read(d, name, path, member, check),
                           variable_names=["MUPulses", "PNR", "fsamp", "ref_signal"], squeeze_me=True)
            rate = float(mat["fsamp"])
            trains = [(u - 1.0) * 1000.0 / rate for u in _units(mat["MUPulses"])]
            condition = f"{level}% MVC"
            yield Recording(
                dataset=KEY, source=name if path is not None else f"{ZIP}:{member}", subject=f"S{subject}",
                muscle="TA", condition=condition, rate_hz=rate,
                spikes=spike_output(KEY, "TA", trains, label=f"TA units, S{subject}, {condition}"),
                series={"force": series(KEY, "force", np.asarray(mat["ref_signal"], dtype=float).ravel(), rate_hz=rate,
                                        unit="a.u.", nucleus="TA", quantity="force",
                                        label="force, not calibrated (divided by its maximum)")},
                info={"rate_assumed": False, "force_calibrated": False, "level_pct": float(level),
                      "pnr_db": np.atleast_1d(np.asarray(mat.get("PNR", []), dtype=float)).ravel(),
                      "folder": FOLDER})
    finally:
        d.close()
