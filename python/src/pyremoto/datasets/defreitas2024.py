"""De Freitas and Kohn (2024, PLOS ONE 19(4):e0302632; OSF 10.17605/OSF.IO/MXTQG, CC BY 4.0;
``datasets/defreitas2024.md``): the surface EMG and the surface MUAPs of the soleus, the two
gastrocnemii and the tibialis anterior.

``EMG_data.zip`` is read in place, one MAT v5 file at a time. It has two parts:

- ``"emg"``: the interference pattern of 20 participants (``1`` to ``20``) in isometric
  contractions of 30 s at constant force at 5, 10 and 20% MVC, one file per participant, muscle and
  level (``surface_interference_pattern_EMG/<participant>/<muscle>/<level>/<muscle>_<level>.mat``,
  240 files): ``W_<muscle>``, 600,001 samples at the rate of the file (``sFreq``, 20 kHz), and
  ``G_<muscle>``, whose inverse is the gain of the acquisition (the README of the zip), kept in
  ``info["gain"]``.
- ``"muaps"``: 294 surface MUAPs decomposed from weak contractions, one file per MUAP
  (``surface_MUAPs/<participant>/<muscle>/MUAP_<muscle>_<n>.mat``): 2 muscles per participant, so
  10 participants per muscle (SO 101 MUAPs, MG 75, LG 69, TA 49; 2 to 23 per participant and
  muscle): ``MUAPc``, 1,501 samples (75 ms) at ``sFreq``. Each is the spike-triggered average of
  the surface EMG from 30 ms before to 45 ms after each discharge of one unit, its mean over the
  first 100 samples removed (the code of the authors): the discharge is at 30 ms
  (``info["discharge_ms"]``).

What the files do not say:

- **The unit of the signals is not declared**, neither of ``W`` nor of ``MUAPc``: the series have
  no unit (``unit=""``, ``info["unit_declared"]`` false). Their peaks are of the order of 1e-4, as
  volts at the skin would be, with the gain already taken out; the README does not say so.
- **There is no force**: no file has a variable of force or torque. The level is the nominal one
  (``info["level_pct"]``).
- The signals were filtered by the authors before they were published, from 20 Hz to 1 kHz
  (zero-phase Butterworth) and by zero-phase notches at 60 Hz and its odd multiples up to 900 Hz
  (``DE_FREITAS_NOTCHES_HZ``); the order of the band-pass and the quality of the notches are in
  neither the paper nor the code. Their median frequency, as the study took it, is
  ``emg_periodogram(series, 0, end, bandpass_hz=None).median_frequency((20, 1000), centred=True)``.

The muscles are named as in the dataset: ``"SO"``, ``"MG"``, ``"LG"`` and ``"TA"``.
"""

from __future__ import annotations

import re
from typing import Iterable, Iterator

import numpy as np

from ..analysis import DE_FREITAS_NOTCHES_HZ
from .files import DatasetError, DatasetFolder, load_mat
from .recording import Recording, series

__all__ = ["load_defreitas2024", "MUSCLES", "LEVELS_PCT", "DISCHARGE_MS", "FILTERED_HZ"]

KEY = "defreitas2024"
ZIP = "EMG_data.zip"
#: The muscles, as the dataset names them.
MUSCLES = ("SO", "MG", "LG", "TA")
#: The levels of the interference pattern, in % MVC.
LEVELS_PCT = (5, 10, 20)
#: Where the discharge falls in a MUAP: 30 ms after its first sample.
DISCHARGE_MS = 30.0
#: The band-pass the authors applied before publishing (the README of the zip); the notches are
#: :data:`~pyremoto.DE_FREITAS_NOTCHES_HZ`.
FILTERED_HZ = (20.0, 1000.0)

# <participant>/<muscle>/<level>/<muscle>_<level>.mat and <participant>/<muscle>/MUAP_<muscle>_<n>.mat
_EMG = re.compile(r"^(?:.*/)?surface_interference_pattern_EMG/(\d+)/(SO|MG|LG|TA)/(5|10|20)/"
                  r"(SO|MG|LG|TA)_(5|10|20)\.mat$")
_MUAP = re.compile(r"^(?:.*/)?surface_MUAPs/(\d+)/(SO|MG|LG|TA)/MUAP_(SO|MG|LG|TA)_(\d+)\.mat$")
_ALIASES = {"SOL": "SO"}


def _muscles(muscles: Iterable[str] | None) -> set[str] | None:
    if muscles is None:
        return None
    out = set()
    for m in muscles:
        name = _ALIASES.get(m.upper(), m.upper())
        if name not in MUSCLES:
            raise ValueError(f"{m!r} is not a muscle of {KEY}: {', '.join(MUSCLES)}")
        out.add(name)
    return out


def load_defreitas2024(folder, *, part: str = "emg", subjects: Iterable[int] | None = None,
                       muscles: Iterable[str] | None = None, levels: Iterable[int] | None = None,
                       check: str = "hash") -> Iterator[Recording]:
    """The recordings of de Freitas and Kohn (2024) in ``folder``, one at a time.

    ``folder`` holds ``EMG_data.zip`` as the OSF serves it; it is checked against the record first
    (its size and its sha256, or with ``check``), and a missing or changed zip is named in the
    error. ``part`` is ``"emg"`` or ``"muaps"`` (see the module):

    - ``"emg"``: one :class:`Recording` per participant, muscle and level, ``condition`` ``"5% MVC"``,
      ``"10% MVC"`` or ``"20% MVC"``, with the series ``"emg"`` at the rate of the file;
      ``info`` has ``level_pct``, ``gain`` (``1/G``), ``unit_declared`` and ``filtered_hz`` and
      ``notches_hz``, the filters the authors applied;
    - ``"muaps"``: one :class:`Recording` per MUAP, ``condition`` ``"weak contraction"``, with the
      series ``"muap"`` (times from its first sample); ``info`` has ``muap`` (its number in the
      folder of its participant and muscle) and ``discharge_ms`` (30 ms).

    ``subject`` is the number of the participant, the name of its folder (``"1"`` to ``"20"``).
    ``subjects`` (those numbers), ``muscles`` (``"SO"``, ``"MG"``, ``"LG"``, ``"TA"``; ``"SOL"`` is
    read as ``"SO"``) and, for the EMG, ``levels`` (5, 10, 20) choose the recordings. They come by
    participant, then muscle in that order, then level or MUAP.
    """
    if part not in ("emg", "muaps"):
        raise ValueError(f"part must be 'emg' or 'muaps', not {part!r}")
    subjects = None if subjects is None else {int(s) for s in subjects}
    muscles = _muscles(muscles)
    if levels is not None:
        if part == "muaps":
            raise ValueError("the MUAPs have no level: they come from weak contractions")
        levels = {int(lv) for lv in levels}
        if not levels <= set(LEVELS_PCT):
            raise ValueError(f"the levels of {KEY} are {LEVELS_PCT} % MVC, not {sorted(levels - set(LEVELS_PCT))}")
    d = DatasetFolder(KEY, folder, check=check)
    try:
        d.require([ZIP])
        yield from (_emg if part == "emg" else _muaps)(d, subjects, muscles, levels)
    finally:
        d.close()


def _wanted(value, allowed) -> bool:
    return allowed is None or value in allowed


def _chosen(d: DatasetFolder, part: str, subjects, muscles, levels) -> list[tuple[int, str, int, str]]:
    """The members of the part that the filters keep, as (participant, muscle, level or MUAP,
    member), in the order of the participants, the muscles and the levels or MUAPs."""
    out = []
    for member in d.members(ZIP):
        m = (_EMG if part == "emg" else _MUAP).match(member)
        if not m:
            continue
        if part == "emg":
            subject, muscle, number = int(m.group(1)), m.group(2), int(m.group(3))
            agree = m.group(4) == muscle and int(m.group(5)) == number
        else:
            subject, muscle, number = int(m.group(1)), m.group(2), int(m.group(4))
            agree = m.group(3) == muscle
        if not agree:
            raise DatasetError(f"{ZIP}: {member} is in the folder of another muscle or level")
        if _wanted(subject, subjects) and _wanted(muscle, muscles) and _wanted(number, levels):
            out.append((subject, muscle, number, member))
    return sorted(out, key=lambda c: (c[0], MUSCLES.index(c[1]), c[2]))


def _variable(mat: dict, name: str, member: str) -> np.ndarray:
    if name not in mat:
        raise DatasetError(f"{ZIP}: {member} has no variable {name!r}")
    return np.asarray(mat[name], dtype=float).ravel()


def _emg(d: DatasetFolder, subjects, muscles, levels) -> Iterator[Recording]:
    for subject, muscle, level, member in _chosen(d, "emg", subjects, muscles, levels):
        mat = load_mat(d.read_member(ZIP, member), variable_names=[f"W_{muscle}", f"G_{muscle}", "sFreq"])
        rate = float(_variable(mat, "sFreq", member)[0])
        g = float(_variable(mat, f"G_{muscle}", member)[0])
        condition = f"{level}% MVC"
        yield Recording(
            dataset=KEY, source=f"{ZIP}:{member}", subject=str(subject), muscle=muscle, condition=condition,
            rate_hz=rate,
            series={"emg": series(KEY, "emg", _variable(mat, f"W_{muscle}", member), rate_hz=rate, unit="",
                                  nucleus=muscle, quantity="emg",
                                  label=f"surface EMG of the {muscle}, participant {subject}, {condition}")},
            info={"rate_assumed": False, "level_pct": level, "force_recorded": False, "unit_declared": False,
                  "gain": 1.0 / g, "filtered_hz": FILTERED_HZ, "notches_hz": DE_FREITAS_NOTCHES_HZ})


def _muaps(d: DatasetFolder, subjects, muscles, levels) -> Iterator[Recording]:
    for subject, muscle, number, member in _chosen(d, "muaps", subjects, muscles, None):
        mat = load_mat(d.read_member(ZIP, member), variable_names=["MUAPc", "sFreq"])
        rate = float(_variable(mat, "sFreq", member)[0])
        yield Recording(
            dataset=KEY, source=f"{ZIP}:{member}", subject=str(subject), muscle=muscle, condition="weak contraction",
            rate_hz=rate,
            series={"muap": series(KEY, "muap", _variable(mat, "MUAPc", member), rate_hz=rate, unit="",
                                   nucleus=muscle, quantity="emg", element="emg",
                                   label=f"surface MUAP {number} of the {muscle}, participant {subject}")},
            info={"rate_assumed": False, "muap": number, "discharge_ms": DISCHARGE_MS, "unit_declared": False,
                  "filtered_hz": FILTERED_HZ, "notches_hz": DE_FREITAS_NOTCHES_HZ})
