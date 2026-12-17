"""Crouzier et al. (Zenodo 5003879, CC0; ``datasets/crouzier.md``): summary values of the triceps
surae of 20 people, one row per person, in five xlsx spreadsheets.

The record has no signal: the study processed the EMG and gives one value per person, so the reader
returns one :class:`CrouzierSubject` per person, with the spreadsheets asked for (``parts``):

- ``"activation"`` (``Dryad_Muscle_Activation.xlsx``): the RMS of the surface EMG of the medial
  (``GM``) and lateral (``GL``) gastrocnemius and the soleus (``SOL``), in % of that of the maximal
  isometric plantar flexion, averaged over 8 trials (4 a session, 2 sessions): on a plateau at 20%
  MVC (:attr:`~CrouzierSubject.hold`) and at every 10% of a ramp from 10 to 70% MVC
  (:attr:`~CrouzierSubject.ramp`);
- ``"reliability"`` (``Dryad_EMG_Reliability.xlsx``): the same RMS on the plateau at 20% MVC, each
  session apart (:attr:`~CrouzierSubject.sessions`); the ICC and the %SEM between the sessions, one
  value per muscle for the group written on the row of subject 1, are not read;
- ``"torque"`` (``Dryad_Torque.xlsx``): the maximal torque of plantar flexion, N·m, the best of 3
  maximal contractions at 0°;
- ``"architecture"`` (``Dryad_Muscle_Architecture.xlsx``): the volume (MRI, mm³), the length of the
  fascicles (cm), their pennation angle (°) and the PCSA (cm²) of each muscle, measured at 0°;
- ``"demographics"`` (``Dryad_Demographics.xlsx``): the age (years), the mass (kg), the height (cm)
  and the leg tested (``"R"`` or ``"L"``; all ``"R"``); the date of inclusion is not read.

A row of data is one whose first cell (``Subject #``) is a number; the notes on the columns below
the data are not read. The task is isometric plantar flexion at 0° of the ankle; the knee is not
given in the spreadsheets.
"""

from __future__ import annotations

import re
from dataclasses import dataclass, field
from typing import Iterable

from .files import DatasetError, DatasetFolder, read_xlsx

__all__ = ["load_crouzier", "CrouzierSubject", "PARTS", "MUSCLES"]

KEY = "crouzier"
MUSCLES = ("GM", "GL", "SOL")
#: The spreadsheet of each part.
PARTS = {"activation": "Dryad_Muscle_Activation.xlsx", "reliability": "Dryad_EMG_Reliability.xlsx",
         "torque": "Dryad_Torque.xlsx", "architecture": "Dryad_Muscle_Architecture.xlsx",
         "demographics": "Dryad_Demographics.xlsx"}

_ACTIVATION = re.compile(r"^(GM|GL|SOL)_(\d+)%_(hold|during_ramp) \(% max\)$")
_SESSION = re.compile(r"^Session([12])_(GM|GL|SOL)_20%_hold \(% max\)$")
_ARCHITECTURE = re.compile(r"^(Volume|Fascicle_length|Pennation_angle|PCSA)_(GM|GL|SOL) \((mm3|cm|°|cm2)\)$")
_ARCHITECTURE_FIELD = {"Volume": "volume_mm3", "Fascicle_length": "fascicle_length_cm",
                       "Pennation_angle": "pennation_deg", "PCSA": "pcsa_cm2"}
_DEMOGRAPHICS = {"Age": "age_years", "Weight (kg)": "mass_kg", "Height (cm)": "height_cm", "Tested leg": "leg"}


@dataclass
class CrouzierSubject:
    """One person of Crouzier et al. The fields of a part not read are ``None``.

    - ``subject``: the number of the row (1 to 20); ``sex``: ``"M"`` or ``"F"`` (``Gender``);
    - ``hold``: the RMS on the plateau, by level (% MVC: only 20) and muscle, % of that of the MVC;
    - ``ramp``: the RMS during the ramp, by level (10 to 70% MVC) and muscle, % of that of the MVC;
    - ``sessions``: the RMS on the plateau at 20% MVC in the first and in the second session, by
      muscle, % of that of the MVC;
    - ``max_torque_nm``: the maximal torque of plantar flexion, N·m;
    - ``volume_mm3``, ``fascicle_length_cm``, ``pennation_deg``, ``pcsa_cm2``: by muscle;
    - ``age_years``, ``mass_kg``, ``height_cm``, ``leg``;
    - ``sources``: the spreadsheets the values were read from.
    """

    subject: int
    sex: str | None = None
    hold: dict[int, dict[str, float]] | None = None
    ramp: dict[int, dict[str, float]] | None = None
    sessions: tuple[dict[str, float], dict[str, float]] | None = None
    max_torque_nm: float | None = None
    volume_mm3: dict[str, float] | None = None
    fascicle_length_cm: dict[str, float] | None = None
    pennation_deg: dict[str, float] | None = None
    pcsa_cm2: dict[str, float] | None = None
    age_years: float | None = None
    mass_kg: float | None = None
    height_cm: float | None = None
    leg: str | None = None
    sources: list[str] = field(default_factory=list)


def _sheet(d: DatasetFolder, name: str) -> tuple[list, list[list]]:
    """The header and the rows of data of the only sheet of a spreadsheet of the record."""
    with d.open(name) as fh:
        book = read_xlsx(fh)
    if len(book) != 1:
        raise DatasetError(f"{KEY}: {name} has {len(book)} sheets, the reader expects one")
    rows = next(iter(book.values()))
    if not rows or not rows[0] or rows[0][0] != "Subject #":
        raise DatasetError(f"{KEY}: {name} does not start with a header 'Subject #'")
    data = [r for r in rows[1:] if r and isinstance(r[0], float)]
    return rows[0], data


def _number(name: str, row: list, i: int) -> float:
    value = row[i] if i < len(row) else None
    if not isinstance(value, float):
        raise DatasetError(f"{KEY}: {name}, subject {row[0]:g}: the cell of column {i + 1} is {value!r}, not a number")
    return value


def load_crouzier(folder, *, parts: Iterable[str] | None = None, subjects: Iterable[int] | None = None,
                  check: str = "hash") -> list[CrouzierSubject]:
    """The people of Crouzier et al. in ``folder``, in the order of the rows of the first spreadsheet read.

    ``parts`` (all five by default) chooses the spreadsheets read, and only those are checked
    against the record; ``subjects`` (1 to 20) the people. A missing or changed spreadsheet is named
    in the error.
    """
    parts = list(PARTS) if parts is None else list(dict.fromkeys(parts))
    unknown = [p for p in parts if p not in PARTS]
    if unknown:
        raise ValueError(f"the parts are {', '.join(PARTS)}, not {unknown}")
    subjects = None if subjects is None else {int(s) for s in subjects}
    out: dict[int, CrouzierSubject] = {}
    with DatasetFolder(KEY, folder, check=check) as d:
        d.require([PARTS[p] for p in parts])
        for part in parts:
            name = PARTS[part]
            head, rows = _sheet(d, name)
            for row in rows:
                n = int(row[0])
                if subjects is not None and n not in subjects:
                    continue
                s = out.setdefault(n, CrouzierSubject(subject=n))
                s.sources.append(name)
                sex = head.index("Gender") if "Gender" in head else None
                if sex is not None and sex < len(row) and isinstance(row[sex], str):
                    s.sex = row[sex]
                _PARSERS[part](s, name, head, row)
    return list(out.values())


def _activation(s: CrouzierSubject, name: str, head: list, row: list) -> None:
    s.hold, s.ramp = {}, {}
    for i, h in enumerate(head):
        m = _ACTIVATION.match(str(h or ""))
        if m:
            kind = s.hold if m.group(3) == "hold" else s.ramp
            kind.setdefault(int(m.group(2)), {})[m.group(1)] = _number(name, row, i)
    if not s.ramp:
        raise DatasetError(f"{KEY}: {name} has no column of the ramp")


def _reliability(s: CrouzierSubject, name: str, head: list, row: list) -> None:
    sessions: tuple[dict, dict] = ({}, {})
    for i, h in enumerate(head):
        m = _SESSION.match(str(h or ""))
        if m:
            sessions[int(m.group(1)) - 1][m.group(2)] = _number(name, row, i)
    if not all(sessions):
        raise DatasetError(f"{KEY}: {name} has not the columns of the two sessions")
    s.sessions = sessions


def _torque(s: CrouzierSubject, name: str, head: list, row: list) -> None:
    if "Max_torque (N.m)" not in head:
        raise DatasetError(f"{KEY}: {name} has no column 'Max_torque (N.m)'")
    s.max_torque_nm = _number(name, row, head.index("Max_torque (N.m)"))


def _architecture(s: CrouzierSubject, name: str, head: list, row: list) -> None:
    values: dict[str, dict[str, float]] = {f: {} for f in _ARCHITECTURE_FIELD.values()}
    for i, h in enumerate(head):
        m = _ARCHITECTURE.match(str(h or ""))
        if m:
            values[_ARCHITECTURE_FIELD[m.group(1)]][m.group(2)] = _number(name, row, i)
    if not all(values.values()):
        raise DatasetError(f"{KEY}: {name} has not the columns of the architecture")
    for f, v in values.items():
        setattr(s, f, v)


def _demographics(s: CrouzierSubject, name: str, head: list, row: list) -> None:
    for column, f in _DEMOGRAPHICS.items():
        if column not in head:
            raise DatasetError(f"{KEY}: {name} has no column {column!r}")
        i = head.index(column)
        setattr(s, f, row[i] if f == "leg" else _number(name, row, i))


_PARSERS = {"activation": _activation, "reliability": _reliability, "torque": _torque,
            "architecture": _architecture, "demographics": _demographics}
