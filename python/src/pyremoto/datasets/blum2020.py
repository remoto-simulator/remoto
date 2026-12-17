"""Blum et al. (2020, eLife, "Diverse and complex muscle spindle afferent firing properties emerge
from multiscale muscle mechanics"; Zenodo 4315453, CC0; ``datasets/blum2020.md``): Ia afferents of
the rat on passive stretch, with the protocols of the history of the stretch.

The reader reads ``spindle_data.zip`` (1.6 GB; the other zip of the source, ``model_data.zip``, has
the fits of the model of the article and is not in the record): 20 MAT files under ``eLife_data/``,
one per afferent:

- the 11 healthy afferents (:data:`HEALTHY`), from four animals: ``aff004`` to ``aff021`` (animal 0),
  ``aff101`` to ``aff107`` (animal 1), ``aff406`` (animal 4), ``aff502`` and ``aff503`` (animal 5);
- 3 afferents of rats treated with oxaliplatin (:data:`OXALIPLATIN`), in the same layout;
- 6 afferents with the axon stimulated (``affS01`` to ``affS09``), in another layout (``pre``,
  ``stim`` and ``post``), which this reader does not read.

Each file of the first two kinds holds a struct ``proc_data``, one element per trial, and a struct
``info`` with ``trial_type``, the protocol of each trial: ``accel_ramp``, ``trad_ramp``,
``accel_series``, ``trad_series`` and ``ramp`` (a ramp, held and released), ``triangle_series``
(triangles one after the other), ``timetri`` (two triangles 0, 1, 4 or 10 s apart), ``amptri`` (a
small triangle before a test triangle) and ``pseudorand``. This reader returns each trial as one
:class:`~pyremoto.datasets.Recording`: the discharges of the afferent (``spiketimes``) as a
:class:`~pyremoto.SpikeOutput` of one unit (``element="aferentes"``, subtype ``Ia``), and three
:class:`~pyremoto.Series` at the rate of the kinematics of the file:

- ``"length"``: the position of the servomotor that stretches the musculotendon. The README gives
  **no unit**; it is read as **mm** (its stretches are of 1, 2 and 3), an assumption
  (``info["length_unit_assumed"]``);
- ``"velocity"``: the velocity of the servomotor, as the file has it, in mm/s with the same
  assumption;
- ``"force"``: the force at the tendon, with **no unit** in the README (its unit is left empty).

The kinematics are at 2 kHz in the files of animal 0 and at 10 kHz in those of animals 1, 4 and 5;
the README says 2 kHz for animals 0 and 1, but the files of animal 1 are at 10 kHz: the rate of a
recording is that of its ``time``. At 10 kHz the length is noisy enough that its derivative needs
smoothing before it gives the phases of a stretch. The membrane potential of the afferent
(``PotMem``) is not returned.

The times of a trial are on a clock that does not start at 0 (``info["t0_s"]``); they are returned
in ms from its first sample, the discharges on the same clock. ``subject`` is the name of the file
(``"aff502"``); the name inside it is ``info["affname"]``, which differs for the last three
(``aff106``, ``aff202`` and ``aff203``). The file ``aff021`` has 38 trials and 39 protocols in
``trial_type``: they are paired in order, and ``info["trial_type_certain"]`` is false for its
trials. A trial with no protocol has ``condition`` ``""``. The muscle is the triceps surae, from the
article (``"TS"``; the files do not name it).
"""

from __future__ import annotations

import re
from typing import Iterable, Iterator

import numpy as np

from .files import DatasetFolder, load_mat
from .recording import Recording, series, spike_output

__all__ = ["load_blum2020", "HEALTHY", "OXALIPLATIN"]

KEY = "blum2020"
ZIP = "spindle_data.zip"
MUSCLE = "TS"
#: The healthy afferents, by the names of their files.
HEALTHY = ("aff004", "aff015", "aff017", "aff021", "aff101", "aff102", "aff103", "aff107", "aff406", "aff502",
           "aff503")
#: The afferents of the rats treated with oxaliplatin.
OXALIPLATIN = ("affOX02", "affOX04", "affOX05")

_FILE = re.compile(r"^(?:.*/)?(aff(?:\d{3}|OX\d+|S\d+))_proc\.mat$")


def _trial_type(x) -> str:
    if isinstance(x, str):
        return x
    x = np.ravel(np.asarray(x))
    return str(x[0]) if x.size else ""


def _vector(x) -> np.ndarray:
    return np.atleast_1d(np.asarray(x, dtype=float)).ravel()


def load_blum2020(folder, *, afferents: Iterable[str] | None = None, trial_types: Iterable[str] | None = None,
                  check: str = "hash") -> Iterator[Recording]:
    """The trials of Blum et al. (2020) in ``folder``, one :class:`Recording` each, afferent by
    afferent in the order of :data:`HEALTHY` and :data:`OXALIPLATIN`, and trial by trial in each.

    ``afferents`` are names of files (``"aff502"``); by default the 11 healthy ones. Those of the
    axon stimulated (``affS*``) are refused: their layout is another. ``trial_types`` keeps the
    trials of those protocols (``"timetri"``, ``"triangle_series"``, ...); a file is read whole
    either way, so choosing the afferents is what saves time (the largest file is 358 MB). The zip
    is checked against the record first, and if it is missing or has changed the error names it.
    ``info`` has the index of the trial in its file (``"trial"``, from 0), ``"affname"``,
    ``"group"`` (``"healthy"`` or ``"oxaliplatin"``), ``"trial_type_certain"`` and ``"t0_s"``.
    """
    known = HEALTHY + OXALIPLATIN
    wanted = list(HEALTHY) if afferents is None else list(dict.fromkeys(afferents))
    for a in wanted:
        if re.fullmatch(r"affS\d+", a):
            raise ValueError(f"{KEY}: {a} has the layout of the afferents with the axon stimulated, which is not read")
        if a not in known:
            raise ValueError(f"{KEY} has no afferent {a!r}; it has {', '.join(known)}")
    wanted.sort(key=known.index)
    types = None if trial_types is None else set(trial_types)
    d = DatasetFolder(KEY, folder, check=check)
    try:
        d.require([ZIP])
        members = {}
        for member in d.members(ZIP):
            m = _FILE.match(member)
            if m:
                members[m.group(1)] = member
        for name in wanted:
            member = members.get(name)
            if member is None:
                continue
            mat = load_mat(d.read_member(ZIP, member), variable_names=["proc_data", "info"], squeeze_me=True,
                           struct_as_record=False)
            trials = np.atleast_1d(mat["proc_data"])
            info = mat["info"]
            protocols = [_trial_type(x) for x in np.atleast_1d(info.trial_type)]
            certain = len(protocols) == len(trials)
            affname = str(getattr(info, "affname", name))
            group = "oxaliplatin" if name in OXALIPLATIN else "healthy"
            for k, trial in enumerate(trials):
                kind = protocols[k] if k < len(protocols) else ""
                if types is not None and kind not in types:
                    continue
                yield _recording(f"{ZIP}:{member}", name, kind, k, trial,
                                 {"affname": affname, "group": group, "trial_type_certain": certain})
            del mat, trials
    finally:
        d.close()


def _recording(source: str, name: str, kind: str, k: int, trial, extra: dict) -> Recording:
    time = _vector(trial.time)
    t0 = float(time[0])
    times_ms = (time - t0) * 1000.0
    rate = float(round(1.0 / float(np.median(np.diff(time))), 3)) if time.size > 1 else None
    spikes_ms = (_vector(trial.spiketimes) - t0) * 1000.0
    out = {
        "length": series(KEY, "length", _vector(trial.Length), times_ms=times_ms, unit="mm", nucleus=MUSCLE,
                         quantity="length", label="position of the servomotor"),
        "force": series(KEY, "force", _vector(trial.Force), times_ms=times_ms, unit="", nucleus=MUSCLE,
                        quantity="force", label="force at the tendon, no unit given"),
    }
    if hasattr(trial, "Velocity"):
        out["velocity"] = series(KEY, "velocity", _vector(trial.Velocity), times_ms=times_ms, unit="mm/s",
                                 nucleus=MUSCLE, quantity="velocity", label="velocity of the servomotor")
    return Recording(
        dataset=KEY, source=source, subject=name, muscle=MUSCLE, condition=kind, rate_hz=rate,
        spikes=spike_output(KEY, MUSCLE, [spikes_ms], label=f"Ia afferent {name}, {kind or 'no protocol'}, trial {k}",
                            element="aferentes", subtype="Ia", category="AF"),
        series=out,
        info={"trial": k, "species": "rat", "t0_s": t0, "rate_assumed": False, "length_unit_assumed": True,
              "force_unit": None, **extra})
