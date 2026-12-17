"""Bradford, Tweedell and Leahy (2023, Sci Data 10:434; OSF 9s3u6, CC0; ``datasets/bradford2023.md``):
the torque of the dorsiflexion and four fine wires in the tibialis anterior.

Six people (S01 to S05 and S07; S06 has no file), the dominant leg on a Biodex, the ankle locked at
15° of plantar flexion for the isometric tasks. The reader reads the files of the fine wires
(``fwEMG/Sxx/*.csv``), one recording a file, its ``condition`` the task as the name of the file
writes it:

- ``"RAH"``: a ramp and a plateau at 10, 25 or 50% MVC (3 to 5 files a level): the target rises
  from 5 to 10 s, stays at the level from 10 to 30 s and comes back by 35 s;
- ``"SINE"``: a sinusoid of 0.2 Hz from 0 to 10, 25 or 50% MVC, six periods from 5 to 35 s;
- ``"ISOT"``: an isotonic contraction at 25 or 50% MVC;
- ``"ISOK"``: five maximal isokinetic dorsiflexions at 30, 90 or 300 °/s, from about 25° of plantar
  flexion to about 15° of dorsiflexion, the foot relaxed on the way back;
- ``"DFMVC"``: the maximal isometric dorsiflexions.

The level (% MVC), the speed (°/s) and the trial are those of the name of the file
(``info["level_pct"]``, ``info["speed_deg_s"]``, ``info["trial"]``), not of the data: two files of
S04 named 25 (``S04_RAH_25_2`` and ``_3``) hold a target of 10%, which the series ``"target"`` says.

The series, each with only the rows where its column has a value (the channels end before the end
of the file, whose last rows hold only the target), their times in ms from the ``Time`` column (s):

- ``"torque"``: in % MVC in the RAH, SINE and ISOT files, in N·m in the DFMVC and ISOK files
  (``info["torque_unit"]``); one file (``S05_RAH_10_1``) names the column ``1 %MVC``, read as the
  torque;
- ``"target"``: the target on the screen (``Memory``), % MVC;
- ``"velocity"`` (°/s) and ``"position"`` (°, the angle of the Biodex, its zero not given), in the
  ISOK files: the velocity is clipped at about 127 °/s, so 300 °/s is never measured;
- ``"emg1"`` to ``"emg4"``: the four fine wires (``fwEMG 1`` to ``fwEMG 4``), mV, as recorded, not
  filtered; in the 26 files of S01, ``fwEMG 4`` is a square wave between −5 and 5, not EMG;
- ``"synch"``: the channel of synchronisation, its unit not given.

A column with no value in the file gives no series: the DFMVC files hold only the torque and
``Synch``, the ISOK files only the torque, the velocity, the position and ``Synch``.
``info`` gives also the ``task``, the ``torque_unit``, the column of the file of each series
(``columns``) and the number of ``rows`` of the file. The rate is that of the ``Time`` column
(``rate_hz``): 10 kHz, 1 kHz in the DFMVC and ISOK files, and 100 Hz in ``S07_DFMVC``. The HD-EMG
files (``hdEMG/``) are not read.
"""

from __future__ import annotations

import io
import re
from typing import Iterable, Iterator

import numpy as np

from .files import DatasetError, DatasetFolder
from .recording import Recording, series

__all__ = ["load_bradford2023", "SUBJECTS", "TASKS"]

KEY = "bradford2023"
#: The subjects of the record (S06 has no file).
SUBJECTS = ("S01", "S02", "S03", "S04", "S05", "S07")
TASKS = ("RAH", "SINE", "ISOT", "ISOK", "DFMVC")

#: The series of each column of the files.
COLUMNS = {"Torque": "torque", "Memory": "target", "Angular Velocity": "velocity", "Position": "position",
           "fwEMG 1": "emg1", "fwEMG 2": "emg2", "fwEMG 3": "emg3", "fwEMG 4": "emg4", "Synch": "synch"}
UNITS = {"target": "% MVC", "velocity": "°/s", "position": "°", "emg1": "mV", "emg2": "mV", "emg3": "mV",
         "emg4": "mV", "synch": ""}
LABELS = {"torque": "torque of dorsiflexion", "target": "target on the screen", "velocity": "angular velocity",
          "position": "angle of the Biodex", "synch": "synchronisation",
          **{f"emg{i}": f"fine wire {i} in the tibialis anterior" for i in range(1, 5)}}

_NAME = re.compile(r"^fwEMG/(S\d+)/\1_(RAH|SINE|ISOT|ISOK|DFMVC)(?:_(\d+))?(?:_(\d+))?\.csv$")


def _subject(s) -> str:
    text = str(s).strip().upper()
    return f"S{int(text.lstrip('S')):02d}"


def _parse(name: str) -> dict | None:
    """What the name of a file of the record says: subject, task, level or speed, trial."""
    m = _NAME.match(name)
    if not m:
        return None
    subject, task, first, second = m.group(1), m.group(2), m.group(3), m.group(4)
    out = {"subject": subject, "task": task, "level_pct": None, "speed_deg_s": None, "trial": None}
    if task == "ISOK":
        out["speed_deg_s"] = None if first is None else int(first)
    elif task != "DFMVC":
        out["level_pct"] = None if first is None else int(first)
        out["trial"] = None if second is None else int(second)
    return out


def _condition(p: dict) -> str:
    if p["level_pct"] is not None:
        return f"{p['task']} {p['level_pct']}% MVC"
    if p["speed_deg_s"] is not None:
        return f"{p['task']} {p['speed_deg_s']}°/s"
    return p["task"]


def _read_table(data: bytes, source: str = "") -> tuple[list[str], np.ndarray]:
    """A CSV of numbers with ``,`` and a decimal point, as these files write it: its header and its
    rows as an array, an empty cell as NaN. Read by NumPy's parser, which is much faster than a
    reader of text cells for files of 30 MB."""
    text = data.decode("utf-8-sig").replace("\r\n", "\n")
    head, _, body = text.partition("\n")
    columns = head.strip().split(",")
    if not body.endswith("\n"):
        body += "\n"
    # an empty cell is a sample the channel does not have: written as nan for the parser
    body = ("\n" + body).replace("\n,", "\nnan,").replace(",,", ",nan,").replace(",,", ",nan,") \
        .replace(",\n", ",nan\n")
    try:
        table = np.loadtxt(io.StringIO(body), delimiter=",", dtype=float, ndmin=2)
    except ValueError as e:
        raise DatasetError(f"{KEY}: {source} is not a table of numbers: {e}") from e
    if table.shape[0] and table.shape[1] != len(columns):
        raise DatasetError(f"{KEY}: {source} has {table.shape[1]} columns and a header of {len(columns)}")
    return columns, table


def _wanted(value, allowed) -> bool:
    return allowed is None or value in allowed


def load_bradford2023(folder, *, subjects: Iterable | None = None, tasks: Iterable[str] | None = None,
                      levels: Iterable[int] | None = None, speeds: Iterable[int] | None = None,
                      check: str = "hash") -> Iterator[Recording]:
    """The recordings of the fine wires of Bradford et al. (2023) in ``folder``, one at a time, in the
    order of their names.

    ``subjects`` (``"S01"`` or 1, ...), ``tasks`` (``"RAH"``, ``"SINE"``, ``"ISOT"``, ``"ISOK"``,
    ``"DFMVC"``), ``levels`` (10, 25, 50: the % MVC of the name of a RAH, SINE or ISOT file) and
    ``speeds`` (30, 90, 300: the °/s of the name of an ISOK file) choose the files; a filter of levels
    leaves out the ISOK and DFMVC files, one of speeds all but the ISOK ones. The files chosen are
    checked against the record first, and a missing or changed one is named in the error.
    """
    subjects = None if subjects is None else {_subject(s) for s in subjects}
    tasks = None if tasks is None else {t.upper() for t in tasks}
    levels = None if levels is None else {int(x) for x in levels}
    speeds = None if speeds is None else {int(x) for x in speeds}
    if tasks is not None and tasks - set(TASKS):
        raise ValueError(f"the tasks are {', '.join(TASKS)}, not {sorted(tasks - set(TASKS))}")
    d = DatasetFolder(KEY, folder, check=check)
    try:
        chosen = []
        for name in sorted(d.record.names):
            p = _parse(name)
            if p is None or not (_wanted(p["subject"], subjects) and _wanted(p["task"], tasks)):
                continue
            if levels is not None and p["level_pct"] not in levels:
                continue
            if speeds is not None and p["speed_deg_s"] not in speeds:
                continue
            chosen.append((name, p))
        d.require([name for name, _ in chosen])
        for name, p in chosen:
            with d.open(name) as fh:
                yield _recording(name, p, fh.read())
    finally:
        d.close()


def _recording(name: str, p: dict, data: bytes) -> Recording:
    original, table = _read_table(data, name)
    if not original or original[0] != "Time":
        raise DatasetError(f"{KEY}: {name} does not start with a column Time")
    columns = list(original)
    if "Torque" not in columns and len(columns) > 1 and columns[1].endswith("%MVC"):
        columns[1] = "Torque"  # S05_RAH_10_1 names it "1 %MVC"
    unknown = [c for c in columns[1:] if c not in COLUMNS]
    if unknown:
        raise DatasetError(f"{KEY}: {name} has columns the reader does not know: {unknown}")
    time_s = table[:, 0]
    torque_unit = "N·m" if p["task"] in ("DFMVC", "ISOK") else "% MVC"
    out, where = {}, {}
    for i, column in enumerate(columns[1:], start=1):
        key = COLUMNS[column]
        ok = np.isfinite(table[:, i]) & np.isfinite(time_s)
        if not ok.any():
            continue
        out[key] = series(KEY, key, table[ok, i], times_ms=1000.0 * time_s[ok],
                          unit=torque_unit if key == "torque" else UNITS[key], nucleus="TA", quantity=key,
                          label=LABELS[key])
        where[key] = original[i]
    rate = round(1.0 / float(np.median(np.diff(time_s))), 6) if time_s.size > 1 else None
    return Recording(
        dataset=KEY, source=name, subject=p["subject"], muscle="TA", condition=_condition(p), rate_hz=rate,
        series=out,
        info={"task": p["task"], "level_pct": p["level_pct"], "speed_deg_s": p["speed_deg_s"], "trial": p["trial"],
              "rate_assumed": False, "torque_unit": torque_unit, "columns": where, "rows": int(time_s.size)})
