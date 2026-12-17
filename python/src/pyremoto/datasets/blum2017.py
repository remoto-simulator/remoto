"""Blum et al. (2017, PLoS Comput Biol, "Force encoding in muscle spindles during stretch of passive
muscle"; Zenodo 4963103, CC0; ``datasets/blum2017.md``): Ia afferents of the cat on passive stretch.

The record has one zip, ``PLoSCompBioData2018-09-14.zip``, of 162 MAT files, one per afferent and
series of trials, named ``aff<NN>_mn0_<MM>_<type>_proc.mat``: the afferent (``aff01`` to ``aff12``),
the number of the series, and the kind of trial:

- ``accel_ramp``, ``trad_ramp``, ``accel_series`` and ``trad_series``: a ramp, held and released
  (in ``trad_series`` at 5 to 45 mm/s, the acceleration and the velocity covarying);
- ``triangle_series``: five triangles, stretch and release, one after the other.

Each file holds a struct ``data``, one element per trial, which this reader returns as one
:class:`~pyremoto.datasets.Recording` each: the discharges of the afferent (``spiketimes``, detected
at 20 kHz, in s from the start of the trial) as a :class:`~pyremoto.SpikeOutput` of one unit
(``element="aferentes"``, subtype ``Ia``), and three :class:`~pyremoto.Series` at the rate of the
file, 2 kHz:

- ``"length"``: the change of length of the musculotendon at the calcaneus, in **mm**, as the README
  gives it; it is not the length of the muscle, which the files do not carry;
- ``"velocity"``: its velocity, in mm/s, as the file has it;
- ``"force"``: the musculotendon force at the calcaneus, in **N** as the README gives it. Its scale
  was not checked against the figures of the article (``info["force_scale_checked"]``).

Times are in ms from the first sample of the trial (``time`` starts at 0 in every file). The muscle
is the triceps surae, from the article (``"TS"``; the files do not name it). The README says the
afferents 1 to 10 entered the fit of the model of the article and 11 and 12 only the regressions of
the initial burst (``info["in_fit"]``). The zip has no table of the acceleration or the peak velocity
of a trial: that comes from the signals themselves.
"""

from __future__ import annotations

import re
from typing import Iterable, Iterator

import numpy as np

from .files import DatasetFolder, load_mat
from .recording import Recording, series, spike_output

__all__ = ["load_blum2017", "TRIAL_TYPES"]

KEY = "blum2017"
ZIP = "PLoSCompBioData2018-09-14.zip"
#: The kinds of trial of the record, as the names of its files give them.
TRIAL_TYPES = ("accel_ramp", "trad_ramp", "accel_series", "trad_series", "triangle_series")
MUSCLE = "TS"

_FILE = re.compile(r"^(?:.*/)?((aff(\d+))_mn\d+_\d+)_(" + "|".join(TRIAL_TYPES) + r")_proc\.mat$")


def _afferent(value) -> int:
    """An afferent as a number: ``4``, ``"4"``, ``"aff04"``."""
    if isinstance(value, str):
        m = re.fullmatch(r"(?:aff)?0*(\d+)", value.strip(), re.IGNORECASE)
        if not m:
            raise ValueError(f"not an afferent of {KEY}: {value!r}")
        return int(m.group(1))
    return int(value)


def _vector(x) -> np.ndarray:
    return np.atleast_1d(np.asarray(x, dtype=float)).ravel()


def load_blum2017(folder, *, afferents: Iterable[int | str] | None = None,
                  trial_types: Iterable[str] | None = None, check: str = "hash") -> Iterator[Recording]:
    """The trials of Blum et al. (2017) in ``folder``, one :class:`Recording` each, in the order of
    the names of the files and of the trials in each file.

    ``afferents`` (numbers, or names as ``"aff04"``) and ``trial_types`` (of :data:`TRIAL_TYPES`)
    choose the files. The zip is checked against the record first, and if it is missing or has
    changed the error names it. Each recording has ``subject`` the afferent (``"aff04"``),
    ``condition`` the kind of trial, and in ``info`` the series (``"file"``, as
    ``"aff04_mn0_58"``), the index of the trial in it (``"trial"``, from 0), the species, and the
    time of the first sample on the clock of the file (``"t0_s"``).
    """
    afferents = None if afferents is None else {_afferent(a) for a in afferents}
    if trial_types is not None:
        trial_types = set(trial_types)
        unknown = trial_types - set(TRIAL_TYPES)
        if unknown:
            raise ValueError(f"{KEY} has no trial type {sorted(unknown)}; it has {', '.join(TRIAL_TYPES)}")
    d = DatasetFolder(KEY, folder, check=check)
    try:
        d.require([ZIP])
        for member in sorted(d.members(ZIP), key=lambda m: m.rsplit("/", 1)[-1]):
            m = _FILE.match(member)
            if not m:
                continue
            stem, name, number, kind = m.group(1), m.group(2), int(m.group(3)), m.group(4)
            if afferents is not None and number not in afferents:
                continue
            if trial_types is not None and kind not in trial_types:
                continue
            data = load_mat(d.read_member(ZIP, member), variable_names=["data"], squeeze_me=True,
                            struct_as_record=False)["data"]
            for k, trial in enumerate(np.atleast_1d(data)):
                yield _recording(f"{ZIP}:{member}", stem, name, number, kind, k, trial)
    finally:
        d.close()


def _recording(source: str, stem: str, name: str, number: int, kind: str, k: int, trial) -> Recording:
    time = _vector(trial.time)
    t0 = float(time[0])
    times_ms = (time - t0) * 1000.0
    rate = float(round(1.0 / float(np.median(np.diff(time))), 3)) if time.size > 1 else None
    spikes_ms = (_vector(trial.spiketimes) - t0) * 1000.0
    label = f"{name}, {kind}, trial {k}"
    out = {
        "length": series(KEY, "length", _vector(trial.Length), times_ms=times_ms, unit="mm", nucleus=MUSCLE,
                         quantity="length", label="change of musculotendon length"),
        "velocity": series(KEY, "velocity", _vector(trial.Velocity), times_ms=times_ms, unit="mm/s",
                           nucleus=MUSCLE, quantity="velocity", label="musculotendon velocity"),
        "force": series(KEY, "force", _vector(trial.Force), times_ms=times_ms, unit="N", nucleus=MUSCLE,
                        quantity="force", label="musculotendon force"),
    }
    return Recording(
        dataset=KEY, source=source, subject=name, muscle=MUSCLE, condition=kind, rate_hz=rate,
        spikes=spike_output(KEY, MUSCLE, [spikes_ms], label=f"Ia afferent {label}", element="aferentes",
                            subtype="Ia", category="AF"),
        series=out,
        info={"file": stem, "trial": k, "species": "cat", "in_fit": number <= 10, "t0_s": t0,
              "rate_assumed": False, "spikes_detected_hz": 20000.0, "force_scale_checked": False})
