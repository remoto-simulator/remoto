"""OSF 3maut (2026; https://osf.io/3maut/, CC BY 4.0; ``datasets/osf-3maut.md``): the motor units of
the tibialis anterior of young, old and very old adults in a triangular dorsiflexion.

The dataset is a table, not signals: ``database.csv`` has one row per motor unit, decomposed from
the surface high-density EMG of the tibialis anterior in isometric triangular dorsiflexions up to
20% of the maximal voluntary torque (MVT), with the measures the authors made on each unit and, on
every row of a participant, the variables of that participant. 79 participants (``P1`` to ``P79``):
29 young (``Y``), 26 old (``O``) and 24 very old (``VO``); 2,325 units. The reader returns one
:class:`MotorUnit3maut` per row, with the columns that the comparisons use and their units.

What the file does not say:

- **no trains and no torque**: the 79 edited files of the decomposition are not part of what the
  record checks, so :func:`~pyremoto.delta_f` cannot be run on these people; their ΔF is the one of
  the authors' pipeline, whose criteria of pairing (and the duration of the ramps) are in a
  preprint the record did not read;
- **ΔF and the brace only where the unit met those criteria**: elsewhere ``delta_f_hz``,
  ``delta_f_norm_pct``, ``brace_height_pct``, ``acceleration_hz_per_pct`` and
  ``attenuation_hz_per_pct`` are ``nan``;
- the rates are in pulses per second (pps) as the file writes them, that is spikes/s: the suffix
  ``_hz`` follows :class:`~pyremoto.DeltaF`; the thresholds are in % of the participant's MVT, and
  the MVT itself (``mvt_nm``) in N·m.

The preprint reports 89 participants; the file has 79 (see the record).
"""

from __future__ import annotations

import math
from dataclasses import dataclass
from typing import Iterable

from .files import DatasetError, DatasetFolder, number, read_csv_table

__all__ = ["load_osf_3maut", "MotorUnit3maut", "GROUPS"]

KEY = "osf-3maut"
FILE = "database.csv"

#: The age groups as the file codes them, and what they are.
GROUPS = {"Y": "young", "O": "old", "VO": "very old"}

# field of MotorUnit3maut: column of database.csv
_COLUMNS = {
    "age_years": "age",
    "mvt_nm": "mvf_ta",
    "recruitment_threshold_pct": "force_rt",
    "derecruitment_threshold_pct": "force_drt",
    "recruitment_rate_hz": "dr_rt",
    "derecruitment_rate_hz": "dr_drt",
    "peak_rate_hz": "max_dr",
    "rate_modulation_hz": "rate_modulation",
    "muap_mv": "muap",
    "delta_f_hz": "delta_f",
    "delta_f_norm_pct": "delta_fnorm",
    "brace_height_pct": "brace_height",
    "acceleration_hz_per_pct": "acceleration",
    "attenuation_hz_per_pct": "attenuation",
}
_TEXT = ("participant", "group_age", "sex", "mu_n")


@dataclass(frozen=True)
class MotorUnit3maut:
    """One motor unit of the tibialis anterior in OSF 3maut (one row of ``database.csv``).

    - ``participant`` (``"P1"`` ...), ``group`` (``"Y"``, ``"O"`` or ``"VO"``: :data:`GROUPS`),
      ``sex`` (``"F"`` or ``"M"``), ``age_years`` and ``mvt_nm``, the maximal voluntary
      dorsiflexion torque (N·m): the participant's, repeated on each of their units;
    - ``unit``: the number of the unit within its participant (``mu_n``);
    - ``recruitment_threshold_pct`` and ``derecruitment_threshold_pct``: the torque at the first
      and at the last discharge, in % of the MVT (``force_rt``, ``force_drt``);
    - ``recruitment_rate_hz``, ``derecruitment_rate_hz`` and ``peak_rate_hz``: the discharge rate at
      recruitment, at derecruitment and at its peak, spikes/s (``dr_rt``, ``dr_drt``, ``max_dr``),
      and ``rate_modulation_hz``, the peak minus the rate at recruitment;
    - ``muap_mv``: the peak to peak of the action potential of the unit, mV;
    - ``delta_f_hz``: ΔF, spikes/s, and ``delta_f_norm_pct``, ΔF normalised (%), ``nan`` where the
      unit did not meet the criteria of the authors;
    - ``brace_height_pct`` (% of a right triangle), ``acceleration_hz_per_pct`` and
      ``attenuation_hz_per_pct`` (spikes/s per % MVT): the brace measures, ``nan`` likewise.
    """

    participant: str
    group: str
    sex: str
    age_years: float
    mvt_nm: float
    unit: int
    recruitment_threshold_pct: float
    derecruitment_threshold_pct: float
    recruitment_rate_hz: float
    derecruitment_rate_hz: float
    peak_rate_hz: float
    rate_modulation_hz: float
    muap_mv: float
    delta_f_hz: float
    delta_f_norm_pct: float
    brace_height_pct: float
    acceleration_hz_per_pct: float
    attenuation_hz_per_pct: float

    @property
    def has_delta_f(self) -> bool:
        return not math.isnan(self.delta_f_hz)


def _group(token: str) -> str:
    t = token.strip()
    if t.upper() in GROUPS:
        return t.upper()
    for code, name in GROUPS.items():
        if t.lower() == name:
            return code
    raise ValueError(f"an age group is one of {', '.join(GROUPS)} (or {', '.join(GROUPS.values())}), not {token!r}")


def _participant(p) -> str:
    return f"P{p}" if isinstance(p, int) else str(p).strip().upper()


def load_osf_3maut(folder, *, groups: Iterable[str] | None = None, participants: Iterable | None = None,
                   check: str = "hash") -> list[MotorUnit3maut]:
    """The motor units of OSF 3maut in ``folder``, one :class:`MotorUnit3maut` per row of
    ``database.csv``, in the order of the file.

    ``groups`` keeps the age groups given (``"Y"``, ``"O"``, ``"VO"``, or ``"young"``, ``"old"``,
    ``"very old"``) and ``participants`` the participants given (``"P1"`` or ``1``). Only
    ``database.csv`` is checked against the record (``check``: ``"hash"``, ``"size"`` or
    ``"none"``); a missing or changed file is named in the error. ``R-code_PICs_aging.R``, the code
    of the authors that came with the data, is not read.
    """
    groups = None if groups is None else {_group(g) for g in groups}
    participants = None if participants is None else {_participant(p) for p in participants}
    with DatasetFolder(KEY, folder, check=check) as d:
        d.require([FILE])
        with d.open(FILE) as fh:
            header, rows = read_csv_table(fh)
    header = [h.strip() for h in header]
    missing = [c for c in (*_TEXT, *_COLUMNS.values()) if c not in header]
    if missing:
        raise DatasetError(f"{KEY}: {FILE} has no column {', '.join(missing)}")
    at = {c: header.index(c) for c in (*_TEXT, *_COLUMNS.values())}
    out = []
    for line, row in enumerate(rows, start=2):
        if not any(c.strip() for c in row):
            continue
        if len(row) < len(header):
            raise DatasetError(f"{KEY}: line {line} of {FILE} has {len(row)} cells, the header {len(header)}")
        participant = row[at["participant"]].strip()
        group = row[at["group_age"]].strip()
        if groups is not None and group not in groups:
            continue
        if participants is not None and participant not in participants:
            continue
        try:
            values = {field: number(row[at[column]]) for field, column in _COLUMNS.items()}
            unit = int(number(row[at["mu_n"]]))
        except ValueError as e:
            raise DatasetError(f"{KEY}: line {line} of {FILE}: {e}") from None
        out.append(MotorUnit3maut(participant=participant, group=group, sex=row[at["sex"]].strip(), unit=unit,
                                  **values))
    return out
