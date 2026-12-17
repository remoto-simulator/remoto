"""Krenn, Gordineer and Stokic (2026; figshare 31946604, CC BY 4.0; ``datasets/krenn2026.md``): the
EMG of the soleus after single stimuli of the tibial nerve and of the lumbosacral roots, at eight
widths of the pulse.

``SourceData_SoleusEMG_PNS_TSS.csv`` is one long table, one row per sample: the participant
(``ID01`` to ``ID12``), the kind of stimulus, the width of the pulse (µs), its intensity (mA), the
clock of the session (s), the number of the response, the time from the stimulus (ms) and the EMG of
the soleus (µV). Two kinds of stimulus:

- ``"PNS"``: the tibial nerve in the popliteal fossa, 60 intensities at each width (720 responses
  per width over the 12 participants);
- ``"TSS"``: transcutaneous spinal stimulation, 42 intensities at each width (504 per width).

The widths are 50, 100, 200, 300, 500, 700, 1000 and 2000 µs, for both kinds; 9,792 responses in
all. The reader returns one :class:`Recording` per response (per stimulus), its EMG as the series
``"emg"``:

- **on the clock of the file**: the times are those of ``Time_ms``, from the stimulus, so they go
  from −10 to 100 ms and the stimulus is at 0 (``info["stimulus_ms"]``), which is what
  :func:`~pyremoto.evoked_response` takes as ``stimulus_ms``;
- **in mV**, the unit of the EMG of a run: the file has µV, divided by 1000 here;
- **at 4 kHz**: the file does not write the rate, it follows from the step of ``Time_ms``
  (0.25 ms in every response), which the reader checks.

What the file does not say: which part of a response is the M wave, the H reflex or the response of
the posterior roots (that comes from the latency, by a window); the start of every response carries
the artefact of the stimulus (the EMG reaches −24 mV). The intensity is that of the stimulator, in
mA, the same in every sample of a response (checked). ``info`` has ``stimulus``, ``pulse_width_us``,
``intensity_ma``, ``response`` (the number of the response within its participant, kind and width,
from 1), ``real_time_s`` (the clock of the session at the stimulus, the sample at 0 ms) and
``stimulus_ms``.
"""

from __future__ import annotations

import io
from typing import Iterable, Iterator

import numpy as np

from .files import DatasetError, DatasetFolder
from .recording import Recording, series

__all__ = ["load_krenn2026", "STIMULI", "WIDTHS_US"]

KEY = "krenn2026"
FILE = "SourceData_SoleusEMG_PNS_TSS.csv"
COLUMNS = ["ParticipantID", "StimType", "PulseDuration_us", "StimIntensity_mA", "RealTime_s",
           "ResponseNumber", "Time_ms", "EMG_Soleus_uV"]

#: The kinds of stimulus of the file, and where the stimulus was.
STIMULI = {"PNS": "the tibial nerve in the popliteal fossa", "TSS": "transcutaneous spinal stimulation"}
#: The widths of the pulse, µs.
WIDTHS_US = (50, 100, 200, 300, 500, 700, 1000, 2000)


def _subject(s) -> str:
    return f"ID{int(s):02d}" if isinstance(s, int) else str(s).strip().upper()


def _stimulus(s: str) -> str:
    up = str(s).strip().upper()
    if up not in STIMULI:
        raise ValueError(f"a stimulus is {' or '.join(STIMULI)}, not {s!r}")
    return up


class _Response:
    """The samples of one response: the rows of the file that follow each other are kept as text and
    turned into numbers when the next response starts (so that the 4.3 million rows of the file do
    not stay as text), and the parts of a response that comes back later in the file are joined."""

    __slots__ = ("intensity", "parts", "times", "emg", "clock")

    def __init__(self, intensity: str):
        self.intensity = intensity
        self.parts: list[tuple[np.ndarray, np.ndarray, np.ndarray]] = []
        self.times: list[str] = []
        self.emg: list[str] = []
        self.clock: list[str] = []

    def close(self, where: str) -> None:
        if not self.times:
            return
        try:
            self.parts.append((np.array(self.times, dtype=float), np.array(self.emg, dtype=float),
                               np.array(self.clock, dtype=float)))
        except ValueError as e:
            raise DatasetError(f"{KEY}: {where}: {e}") from None
        self.times, self.emg, self.clock = [], [], []

    def arrays(self) -> tuple[np.ndarray, np.ndarray, np.ndarray]:
        return tuple(np.concatenate([p[i] for p in self.parts]) for i in range(3))


def load_krenn2026(folder, *, stimuli: Iterable[str] | None = None, subjects: Iterable | None = None,
                   widths_us: Iterable[int] | None = None, check: str = "hash") -> Iterator[Recording]:
    """The responses of Krenn et al. (2026) in ``folder``, one :class:`Recording` per stimulus.

    ``stimuli`` keeps the kinds of stimulus given (``"PNS"``, ``"TSS"``), ``subjects`` the
    participants (``"ID01"`` or ``1``) and ``widths_us`` the widths of the pulse (µs). The file is
    checked against the record first (``check``: ``"hash"``, ``"size"`` or ``"none"``; the hash of
    its 186 MB takes a few seconds the first time, and is then kept in the cache of pyremoto), and a
    missing or changed file is named in the error. The file is read whole before the first
    recording comes, in the order of the file: participant, kind, width, response.

    Each recording has ``subject`` (``"ID01"`` ...), ``muscle`` ``"SOL"``, ``condition`` the kind of
    stimulus (``"PNS"`` or ``"TSS"``), ``rate_hz`` 4000 (from the step of the times), the series
    ``"emg"`` in mV on the clock of the stimulus, and ``info`` (see the module).
    """
    stimuli = None if stimuli is None else {_stimulus(s) for s in stimuli}
    subjects = None if subjects is None else {_subject(s) for s in subjects}
    widths = None if widths_us is None else {str(int(w)) for w in widths_us}
    d = DatasetFolder(KEY, folder, check=check)
    try:
        d.require([FILE])
        with d.open(FILE) as fh:
            responses = _read(fh, stimuli, subjects, widths)
    finally:
        d.close()
    grids: dict[tuple, np.ndarray] = {}
    for (subject, kind, width, number), r in responses.items():
        yield _recording(subject, kind, width, number, r, grids)


def _read(fh, stimuli, subjects, widths) -> dict[tuple, _Response]:
    text = io.TextIOWrapper(fh, encoding="utf-8-sig", newline="")
    header = [c.strip() for c in text.readline().rstrip("\r\n").split(",")]
    if header != COLUMNS:
        raise DatasetError(f"{KEY}: {FILE} has the columns {header}, not {COLUMNS}")
    responses: dict[tuple, _Response] = {}
    key = None
    current = None
    for line_number, line in enumerate(text, start=2):
        cells = line.rstrip("\r\n").split(",")
        if len(cells) != 8:
            if not line.strip():
                continue
            raise DatasetError(f"{KEY}: line {line_number} of {FILE} has {len(cells)} cells, not 8")
        subject, kind, width, intensity, clock, number, t, emg = cells
        if ((subjects is not None and subject not in subjects) or (stimuli is not None and kind not in stimuli)
                or (widths is not None and width not in widths)):
            continue
        k = (subject, kind, width, number)
        if k != key:  # the rows of a response follow each other in the file; if not, they are joined
            if current is not None:
                current.close(_where(key))
            key = k
            current = responses.get(k)
            if current is None:
                current = responses[k] = _Response(intensity)
        if intensity != current.intensity:
            raise DatasetError(f"{KEY}: the intensity changes within the response {_where(k)} (line {line_number})")
        current.times.append(t)
        current.emg.append(emg)
        current.clock.append(clock)
    if current is not None:
        current.close(_where(key))
    return responses


def _where(key) -> str:
    subject, kind, width, number = key
    return f"{subject} {kind} {width} µs, response {number}"


def _recording(subject: str, kind: str, width: str, number: str, r: _Response, grids: dict) -> Recording:
    where = _where((subject, kind, width, number))
    times, emg, clock = r.arrays()
    try:
        intensity = float(r.intensity)
    except ValueError as e:
        raise DatasetError(f"{KEY}: {where}: {e}") from None
    order = np.argsort(times, kind="stable")
    times, emg, clock = times[order], emg[order], clock[order]
    steps = np.diff(times)
    if times.size < 2 or not np.allclose(steps, steps[0], rtol=0, atol=1e-6) or not steps[0] > 0:
        raise DatasetError(f"{KEY}: the samples of {where} are not on a regular grid of times")
    step = float(steps[0])
    rate = round(1000.0 / step, 6)
    grid_key = (float(times[0]), step, times.size)
    grid = grids.get(grid_key)
    if grid is None or not np.array_equal(grid, times):
        grid = times
        grid.flags.writeable = False
        grids[grid_key] = grid
    width_us = int(width)
    label = f"soleus EMG, {subject}, {kind} {width_us} µs, {intensity:g} mA"
    return Recording(
        dataset=KEY, source=FILE, subject=subject, muscle="SOL", condition=kind, rate_hz=rate,
        series={"emg": series(KEY, "emg", emg / 1000.0, times_ms=grid, unit="mV", nucleus="SOL", quantity="emg",
                              label=label, element="emg")},
        info={"stimulus": kind, "stimulus_site": STIMULI.get(kind, ""), "pulse_width_us": width_us,
              "intensity_ma": intensity, "response": int(number),
              "real_time_s": float(clock[int(np.argmin(np.abs(times)))]), "stimulus_ms": 0.0,
              "rate_assumed": False, "emg_unit_in_file": "µV"})
