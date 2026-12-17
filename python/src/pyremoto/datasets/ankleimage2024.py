"""AnkleImage (Zhang et al., 2024, Sci Data; BioImage Archive S-BIAD1482, CC BY 4.0;
``datasets/ankleimage2024.md``): the isometric dorsiflexion and plantar flexion on a pedal at seven
angles, with ultrasound of the muscles.

The reader reads the MAT files of tasks 1 and 2 (``ScientificData/Task 1/Sub_Axx/*.mat`` and
``Task 2/...``), one recording a file: task 1 is the isometric dorsiflexion (the muscle ``"TA"``),
task 2 the isometric plantar flexion (``"triceps surae"``), 4 people each (A01 to A04), at seven
angles of the pedal from −15 to 15°. The angle is that of the name of the file (``info["angle_deg"]``):
the names write three of them with an underscore (``angle_5``, ``angle_10``, ``angle_15``), read as
the negative ones (``angle_0`` is 0); which sign is dorsiflexion the article does not say. One file
has no angle in its name (``Task 2/Sub_A03/nonisometric.mat``): its angle is ``None``. The trials of
the files are those of two guided ramps, not the maximal contractions the article describes.

In A03 of task 1 at 0°, ``angle0_trial1.mat`` is the same file as ``angle0.mat`` (the same sha256
in the record), of 110,001 samples like the seven ``angleX.mat`` of A03 and A04, not one of the
trials; the first trial is in ``angle0_trial1_1.mat`` and ``angle0_trial1_2.mat``, and those with a
suffix of the other two trials (``angle0_trial2_1.mat``, ...) repeat the raw channels of their
trial, with other processed cycles.

The series, from the raw channels of the files (``V``, not filtered):

- ``"loadcell_right"`` and ``"loadcell_left"``: the load cells under the pedal (±10 V for ±300 lb;
  by the article the torque is the force times 0.1 m, positive in dorsiflexion); no N·m in the files;
- ``"target"``: in the files of 110,001 samples, the second column of ``loadcell_right``, the
  target of the ramps;
- ``"emg1"`` and ``"emg2"``: the surface EMG (``emg_1``, ``emg_2``); in task 2 two of the soleus
  and the gastrocnemii, which ones the files do not say;
- ``"trig"``: the trigger of the frames of the ultrasound (0 or 1);
- ``"ankle_angle"``: ``ankle_anglle`` of the files of 110,001 samples of task 1, unit not given.

The processed cycles some files add (``loadcell1``, ``loadcell_nor1``, ``PA_*``, ``R*``, the
``*_new`` copies, ...) and the spreadsheets and documents of results are not read. ``info`` gives
the task (1 or 2), ``angle_deg``, the ``trial`` and the ``suffix`` of the name (``angle0_trial1_2``:
trial 1, suffix 2), the name of the ``file``, its number of ``samples`` and ``rate_assumed``.

**The rate.** A file that holds ``time`` (s) gives its own: 1 kHz in the trials of A01 and A04 of
task 1 (7 s) and 10 kHz in those of A03 (6 s). The others do not carry it, and the reader assumes
it (``info["rate_assumed"]``): 10 kHz in the files of 110,001 samples (11 s; the trigger pulses
every 10 samples, the ultrasound at 1000 frames per second, and their EMG has almost no power above
a tenth of the rate), 1 kHz in the others (A02 of task 1, 8 and 10 s; the trigger every 50
samples, as in the files of 1 kHz that carry ``time``).
"""

from __future__ import annotations

import re
from typing import Iterable, Iterator

import numpy as np

from .files import DatasetFolder, load_mat
from .recording import Recording, series

__all__ = ["load_ankleimage2024", "SUBJECTS", "RATE_ASSUMED_HZ"]

KEY = "ankleimage2024"
SUBJECTS = ("A01", "A02", "A03", "A04")
#: The rate assumed for a file without ``time``: by its number of samples, else the default.
RATE_ASSUMED_HZ = {110001: 10000.0}
DEFAULT_RATE_HZ = 1000.0
TASK_MUSCLE = {1: "TA", 2: "triceps surae"}
TASK_MOVEMENT = {1: "dorsiflexion", 2: "plantar flexion"}

_NAME = re.compile(r"^(?:.*/)?Task ([12])/Sub_(A\d+)/([^/]+\.mat)$")
_ANGLE = re.compile(r"angle(_?)(\d+)")
_TRIAL = re.compile(r"_trial(\d+)(?:_(\d+))?")
_VARIABLES = ["time", "emg_1", "emg_2", "loadcell_right", "loadcell_left", "trig", "ankle_anglle"]
_LABELS = {"loadcell_right": "right load cell", "loadcell_left": "left load cell", "target": "target of the ramps",
           "emg1": "surface EMG, channel 1", "emg2": "surface EMG, channel 2", "trig": "trigger of the ultrasound",
           "ankle_angle": "ankle_anglle of the file"}


def _subject(s) -> str:
    text = str(s).strip().upper()
    return f"A{int(text.lstrip('A')):02d}"


def _parse(name: str) -> dict | None:
    m = _NAME.match(name)
    if not m:
        return None
    file = m.group(3)
    angle = _ANGLE.search(file)
    trial = _TRIAL.search(file)
    return {"task": int(m.group(1)), "subject": m.group(2), "file": file,
            "angle_deg": None if angle is None else (-1 if angle.group(1) else 1) * int(angle.group(2)),
            "trial": None if trial is None else int(trial.group(1)),
            "suffix": None if trial is None or trial.group(2) is None else int(trial.group(2))}


def load_ankleimage2024(folder, *, tasks: Iterable[int] | None = None, subjects: Iterable | None = None,
                        angles: Iterable[int] | None = None, check: str = "hash") -> Iterator[Recording]:
    """The recordings of tasks 1 and 2 of AnkleImage in ``folder``, one at a time, in the order of
    their names.

    ``tasks`` (1, 2), ``subjects`` (``"A01"`` or 1, ...) and ``angles`` (degrees, as the names give
    them; a filter of angles leaves out the file without one) choose the files; those chosen are
    checked against the record first, and a missing or changed one is named in the error.
    """
    tasks = None if tasks is None else {int(t) for t in tasks}
    subjects = None if subjects is None else {_subject(s) for s in subjects}
    angles = None if angles is None else {int(a) for a in angles}
    d = DatasetFolder(KEY, folder, check=check)
    try:
        chosen = []
        for name in sorted(d.record.names):
            p = _parse(name)
            if p is None or (tasks is not None and p["task"] not in tasks) \
                    or (subjects is not None and p["subject"] not in subjects) \
                    or (angles is not None and p["angle_deg"] not in angles):
                continue
            chosen.append((name, p))
        d.require([name for name, _ in chosen])
        for name, p in chosen:
            with d.open(name) as fh:
                yield _recording(name, p, fh.read())
    finally:
        d.close()


def _recording(name: str, p: dict, data: bytes) -> Recording:
    mat = load_mat(data, variable_names=_VARIABLES, squeeze_me=True)
    arrays = {k: np.asarray(mat[k], dtype=float) for k in _VARIABLES if k in mat}
    samples = max((a.shape[0] for a in arrays.values() if a.ndim >= 1 and a.size > 1), default=0)
    time = arrays.get("time")
    if time is not None and time.size > 1:
        rate, assumed = round(1.0 / float(np.median(np.diff(time.ravel()))), 6), False
    else:
        rate, assumed = RATE_ASSUMED_HZ.get(samples, DEFAULT_RATE_HZ), True
    out = {}

    def add(key: str, values: np.ndarray, unit: str = "V") -> None:
        out[key] = series(KEY, key, values, rate_hz=rate, unit=unit, nucleus=TASK_MUSCLE[p["task"]],
                          quantity=key, label=_LABELS[key])

    cell = arrays.get("loadcell_right")
    if cell is not None:
        add("loadcell_right", cell[:, 0] if cell.ndim == 2 else cell)
        if cell.ndim == 2 and cell.shape[1] > 1:
            add("target", cell[:, 1])
    if "loadcell_left" in arrays:
        add("loadcell_left", arrays["loadcell_left"])
    for i in (1, 2):
        if f"emg_{i}" in arrays:
            add(f"emg{i}", arrays[f"emg_{i}"])
    if "trig" in arrays:
        add("trig", arrays["trig"], unit="")
    if "ankle_anglle" in arrays:
        add("ankle_angle", arrays["ankle_anglle"], unit="")
    movement = TASK_MOVEMENT[p["task"]]
    condition = (f"{movement}, not isometric" if p["angle_deg"] is None else f"{movement} {p['angle_deg']:+d}°")
    return Recording(
        dataset=KEY, source=name, subject=p["subject"], muscle=TASK_MUSCLE[p["task"]], condition=condition,
        rate_hz=rate, series=out,
        info={"task": p["task"], "angle_deg": p["angle_deg"], "trial": p["trial"], "suffix": p["suffix"],
              "file": p["file"], "samples": int(samples), "rate_assumed": assumed, "force_calibrated": False})
