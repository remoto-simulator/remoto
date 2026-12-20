"""Exams of people, read as pyremoto reads a run: EDF, EDF+ and BDF, and the OTB+ of OT
Bioelettronica (issue #134).

>>> from pyremoto import read_exam, evoked_response
>>> exam = read_exam("exam.edf")                 # .edf, .bdf or .otb+, told by its first bytes
>>> exam.series["EMG R SOL"]                     # a Series per channel, as run.series(...) gives
>>> for t in exam.stimuli(text="stim"):          # the instants of its annotations, ms
...     sweep = exam.sweep("EMG R SOL", t)       # from 10 ms before the stimulus to 100 ms after
...     print(evoked_response(sweep, t + 4, t + 22, stimulus_ms=t))
>>> block = exam.to_neo()                        # a neo.Block; needs the extra "neo"

Each channel is a :class:`~pyremoto.Series`, its times in ms from the start the file gives, so the
measures of pyremoto (``evoked_response``, ``steady``, ``emg_spectrum``...) read an exam as they read
a run; they also read a channel of the :class:`neo.Block` of :meth:`Exam.to_neo`
(``signal[:, i]``). By default a channel in volts (V, mV, µV, nV) is given in mV, the unit of the
EMG of a run (``millivolts=False`` keeps the unit of the file).

**EDF, EDF+ and BDF.** The European Data Format (Kemp et al. 1992, Electroencephalogr Clin
Neurophysiol 82:391), its extension EDF+ (Kemp and Olivan 2003, Clin Neurophysiol 114:1755) and BDF,
the variant of 24 bits of BioSemi, read by the published specification, with NumPy alone:

- every signal, scaled from its digital to its physical range (``physical minimum + (digital −
  digital minimum) × physical range / digital range``), at its own rate (samples per record over the
  duration of a record);
- the annotations of EDF+ and BDF+ (the signal ``EDF Annotations``), with their onset, duration and
  text: an electromyograph writes there the instants of its stimuli, which :meth:`Exam.stimuli`
  returns;
- in EDF+D, where the records need not follow each other (a file of separate sweeps), the onset of
  each record, from its first annotation: the times of the samples keep the gaps, and
  :attr:`Exam.blocks` gives each stretch recorded without one (one segment each in Neo).

A label left empty becomes ``"channel N"``; a label used twice gets ``" (2)"``. The fields of the
header that identify the person and the recording (``patient``, ``recording``) are left out of
:attr:`Exam.info` unless ``identification=True``.

**OTB+.** The file of OTBioLab+, the software of the amplifiers of OT Bioelettronica (Quattrocento,
Sessantaquattro...): a tar archive holding the samples of each device (``.sig``, the channels
interleaved) and its description (an ``.xml`` of the same name): the rate, the bits of the converter
and, per adapter, its gain and its channels. The samples are converted as OT Bioelettronica's own
reader does, ``counts × 5 / 2^bits / gain`` V: in mV for the adapters of electrodes, in V for the
auxiliary inputs (the force, the trigger), and left in counts for the channels of control of the
device (the ramp, the buffer, the accelerometer), whose unit the file does not give. Only devices
of 16 bits are read. On a Quattrocento file of Caillet et al. (2023), whose 256 channels the authors
also published in mV, each channel so converted correlates with theirs above 0.996 after the same
band-pass, and theirs are 0.965 to 0.987 times it (why not 1 was not looked into: their processing
is not given). A channel is named after its input and its place on the adapter: ``"MULTIPLE IN 1 7"``,
``"AUX 2 (AUX Trigger)"``. The ``.sip`` tracks that OTBioLab+ computes (the path of a contraction)
are not read, and the person's data in ``patient.xml`` (the name, the birth date) are never read;
only the time of the recording and the version of OTBioLab+ are.

What is not read: OTB4 and the other formats of OT Bioelettronica, devices of 24 bits, and the
exports of other electromyographs, unless they write EDF.
"""

from __future__ import annotations

import io
import math
import re
import tarfile
import xml.etree.ElementTree as ET
from dataclasses import dataclass, field
from datetime import datetime
from pathlib import Path
from typing import Any, BinaryIO, Iterable, Sequence

import numpy as np

from .run import Output, Series

__all__ = ["Exam", "Annotation", "read_exam", "read_edf", "read_otb"]

#: The factor of each unit of voltage to mV.
_TO_MV = {"V": 1000.0, "mV": 1.0, "uV": 1e-3, "µV": 1e-3, "μV": 1e-3, "nV": 1e-6}
#: The reference of the converter of OT Bioelettronica, V: counts × 5 / 2^bits / gain.
OTB_VOLTS = 5.0


@dataclass(frozen=True)
class Annotation:
    """One annotation of an exam: its onset in ms from the start of the file, its duration in ms
    (0 when the file gives none) and its text."""

    onset_ms: float
    duration_ms: float
    text: str


@dataclass
class Exam:
    """An exam read from a file.

    - ``source``: the file;
    - ``format``: ``"EDF"``, ``"EDF+C"``, ``"EDF+D"``, ``"BDF"``, ``"BDF+C"``, ``"BDF+D"`` or ``"OTB+"``;
    - ``start``: the date and time of the start of the recording, as the file gives it, or ``None``
      (an anonymised file often has 1 January 1985);
    - ``series``: one :class:`~pyremoto.Series` per channel, by name, its times in ms from ``start``;
    - ``annotations``: those of the file, in the order of their onsets;
    - ``blocks``: the stretches recorded without a gap, ``(from_ms, to_ms)``; one, but in EDF+D;
    - ``info``: what else the file says: per channel (``info["channels"][name]``) its unit in the
      file, rate, transducer, filters, gain...; and of the file, its records, its device...
    """

    source: str
    format: str
    start: datetime | None
    series: dict[str, Series]
    annotations: list[Annotation] = field(default_factory=list)
    blocks: list[tuple[float, float]] = field(default_factory=list)
    info: dict[str, Any] = field(default_factory=dict)

    @property
    def channels(self) -> list[str]:
        """The names of the channels, in the order of the file."""
        return list(self.series)

    def stimuli(self, *, text: str | None = None, channel: str | None = None, threshold: float | None = None,
                falling: bool = False, refractory_ms: float = 0.0) -> np.ndarray:
        """The instants of the stimuli, ms, from the annotations or from a channel of trigger.

        Without ``channel``, the onsets of the annotations whose text contains ``text`` (without
        regard to case; every annotation with a text when ``text`` is None). With ``channel``, the
        instants where that channel crosses ``threshold``, in its unit, going up (going down with
        ``falling``), at the first sample past it. The threshold has no default: a trigger input
        left unplugged is noise, and halfway between its lowest and highest value it would cross
        at every sample or so. A crossing within ``refractory_ms`` of the one before is left out
        (a trigger that bounces).
        """
        if channel is None:
            if threshold is not None or falling:
                raise ValueError("a threshold is that of a channel of trigger: give the channel")
            wanted = None if text is None else text.casefold()
            return np.array([a.onset_ms for a in self.annotations
                             if a.text and (wanted is None or wanted in a.text.casefold())], dtype=float)
        if text is not None:
            raise ValueError("give the text of the annotations or the channel of trigger, not both")
        s = self._channel(channel)
        if threshold is None:
            raise ValueError(f"the threshold of the channel {channel!r}, in {s.unit or 'its unit'}: "
                             "a trigger has no default one")
        v = s.values
        if v.size < 2:
            return np.array([], dtype=float)
        above = v > threshold if not falling else v < threshold
        edges = np.flatnonzero(above[1:] & ~above[:-1]) + 1
        times = s.times_ms[edges]
        kept: list[float] = []
        for t in times:
            if not kept or t - kept[-1] >= refractory_ms:
                kept.append(float(t))
        return np.array(kept, dtype=float)

    def sweep(self, channel: str, at_ms: float, *, before_ms: float = 10.0, after_ms: float = 100.0) -> Series:
        """The samples of ``channel`` from ``before_ms`` before ``at_ms`` to ``after_ms`` after it,
        on the clock of the exam: the sweep of one stimulus among several. ``evoked_response``
        takes the mean of the series before the stimulus as its baseline, so it measures a response
        of an exam on its sweep, not on the whole channel, where the responses before it would be
        in that mean."""
        if not (before_ms >= 0 and after_ms > 0):
            raise ValueError(f"a sweep runs from before the instant to after it: {before_ms} and {after_ms} ms")
        s = self._channel(channel)
        inside = (s.times_ms >= at_ms - before_ms) & (s.times_ms <= at_ms + after_ms)
        if not inside.any():
            raise ValueError(f"the channel {channel!r} has no sample from {at_ms - before_ms:g} to "
                             f"{at_ms + after_ms:g} ms")
        return Series(output=s.output, times_ms=s.times_ms[inside], values=s.values[inside], unit=s.unit)

    def _channel(self, name: str) -> Series:
        if name not in self.series:
            raise KeyError(f"no channel {name!r} in {self.source}; the channels are {self.channels}")
        return self.series[name]

    def to_neo(self):
        """The exam as a :class:`neo.Block`: one :class:`neo.Segment` per block, in it one
        :class:`neo.AnalogSignal` per rate and unit, its channels named in its array annotation
        ``channel_names``, and the annotations as a :class:`neo.Event` (``labels`` their texts,
        the array annotation ``duration_ms`` their durations). A channel is read with
        ``signal[:, i]``, which the measures of pyremoto take as they take a series. Needs the
        extra "neo" (``pip install "pyremoto[neo]"``).
        """
        try:
            import neo
            import quantities as pq
        except ImportError as e:  # pragma: no cover - depends on the installation
            raise ImportError('to_neo needs Neo: pip install "pyremoto[neo]" '
                              '(or "./python[neo]" from the repository)') from e

        block = neo.Block(name=Path(self.source).name, description=f"exam in {self.format}",
                          file_origin=self.source, rec_datetime=self.start)
        block.annotate(format=self.format, simulated=False,
                       **{k: v for k, v in self.info.items() if isinstance(v, (str, int, float, bool))})
        groups: dict[tuple[float, str], list[str]] = {}
        for name, s in self.series.items():
            groups.setdefault((self.info["channels"][name]["rate_hz"], s.unit), []).append(name)
        for b, (t0, t1) in enumerate(self.blocks):
            segment = neo.Segment(name=f"block {b + 1}", index=b)
            last = b == len(self.blocks) - 1
            for (rate, unit), names in groups.items():
                if not rate > 0:  # a signal without samples in its records
                    continue
                half = 500.0 / rate
                columns, first = [], None
                for name in names:
                    s = self.series[name]
                    inside = (s.times_ms >= t0 - half) & ((s.times_ms < t1 - half) | last)
                    columns.append(s.values[inside])
                    if first is None and inside.any():
                        first = float(s.times_ms[inside][0])
                length = min(c.size for c in columns)
                if length == 0:
                    continue
                units, kept = _quantity(unit)
                signal = neo.AnalogSignal(np.column_stack([c[:length] for c in columns]), units=units,
                                          sampling_rate=rate * pq.Hz, t_start=first * pq.ms,
                                          name=f"{unit or 'no unit'} at {rate:g} Hz",
                                          array_annotations={"channel_names": np.array(names)})
                if kept:
                    signal.annotate(unit=kept)
                segment.analogsignals.append(signal)
            # an annotation goes with the block it falls in, or with the one before the gap it falls in
            upto = math.inf if last else self.blocks[b + 1][0]
            notes = [a for a in self.annotations if (t0 if b else -math.inf) <= a.onset_ms < upto]
            if notes:
                segment.events.append(neo.Event(
                    times=np.array([a.onset_ms for a in notes]) * pq.ms, labels=np.array([a.text for a in notes]),
                    name="annotations", array_annotations={"duration_ms": np.array([a.duration_ms for a in notes])}))
            block.segments.append(segment)
        return block

    def __repr__(self) -> str:
        return (f"Exam({self.format} {Path(self.source).name}, {len(self.series)} channels, "
                f"{len(self.annotations)} annotations, {len(self.blocks)} block(s))")


def read_exam(source: str | Path | BinaryIO, *, channels: Iterable[str | int] | None = None,
              millivolts: bool = True, identification: bool = False) -> Exam:
    """An exam in EDF, EDF+, BDF or OTB+, the format told by the first bytes of the file:
    :func:`read_edf` for the first three, :func:`read_otb` for the last (``identification`` is that
    of :func:`read_edf`)."""
    stream, name, close = _stream(source)
    try:
        head = stream.read(8)
        stream.seek(0)
        if head[:1] == b"0" or head == b"\xffBIOSEMI":
            return _read_edf(stream, name, channels, millivolts, identification)
        if tarfile.is_tarfile(stream):
            stream.seek(0)
            return _read_otb(stream, name, channels)
        raise ValueError(f"{name}: neither EDF, BDF nor OTB+ (first bytes {head!r})")
    finally:
        if close:
            stream.close()


def read_edf(source: str | Path | BinaryIO, *, channels: Iterable[str | int] | None = None,
             millivolts: bool = True, identification: bool = False) -> Exam:
    """An exam in EDF, EDF+ or BDF (BDF+): every signal, or those of ``channels`` (names, as the
    exam names them, or positions from 0), and every annotation. See the module for what is read.
    ``source`` is a path or a binary file open for reading."""
    stream, name, close = _stream(source)
    try:
        return _read_edf(stream, name, channels, millivolts, identification)
    finally:
        if close:
            stream.close()


def read_otb(source: str | Path | BinaryIO, *, channels: Iterable[str | int] | None = None) -> Exam:
    """An exam in OTB+, the file of OTBioLab+: every channel of every device in it, or those of
    ``channels`` (names, or positions from 0 in the order of the exam). See the module for what is
    read. ``source`` is a path or a binary file open for reading (a member of a zip, for instance)."""
    stream, name, close = _stream(source)
    try:
        return _read_otb(stream, name, channels)
    finally:
        if close:
            stream.close()


# ------------------------------------------------------------------------------------------ EDF

def _read_edf(f: BinaryIO, source: str, channels, millivolts: bool, identification: bool) -> Exam:
    head = f.read(256)
    if len(head) < 256:
        raise ValueError(f"{source}: a header of EDF has 256 bytes; the file has {len(head)}")
    bdf = head[:8] == b"\xffBIOSEMI"
    if not bdf and head[:8].strip() != b"0":
        raise ValueError(f"{source}: not EDF nor BDF (version {head[:8]!r})")
    text = head.decode("latin-1")
    reserved = text[192:236].strip()
    plus = reserved.startswith(("EDF+", "BDF+"))
    discontinuous = reserved in ("EDF+D", "BDF+D")
    kind = ("BDF" if bdf else "EDF") + ((("+D" if discontinuous else "+C")) if plus else "")
    header_bytes = _int(text[184:192], "the bytes of the header", source)
    records = _int(text[236:244], "the number of records", source)
    duration_s = _float(text[244:252], "the duration of a record", source)
    ns = _int(text[252:256], "the number of signals", source)
    if ns < 1 or header_bytes != 256 * (ns + 1):
        raise ValueError(f"{source}: {ns} signals need a header of {256 * (ns + 1)} bytes, not {header_bytes}")
    rest = f.read(256 * ns)
    if len(rest) < 256 * ns:
        raise ValueError(f"{source}: the header of the signals is cut short")
    rest_text = rest.decode("latin-1")
    widths = (("label", 16), ("transducer", 80), ("unit", 8), ("physical_min", 8), ("physical_max", 8),
              ("digital_min", 8), ("digital_max", 8), ("prefilter", 80), ("samples", 8), ("reserved", 32))
    fields: dict[str, list[str]] = {}
    offset = 0
    for key, w in widths:
        fields[key] = [rest_text[offset + i * w: offset + (i + 1) * w].strip() for i in range(ns)]
        offset += w * ns
    samples = [_int(v, "the samples of a record", source) for v in fields["samples"]]
    if min(samples) < 0:
        raise ValueError(f"{source}: a signal with {min(samples)} samples in a record")
    width = 3 if bdf else 2
    record_bytes = width * sum(samples)
    if record_bytes == 0:
        raise ValueError(f"{source}: the records have no samples")
    data = f.read()
    available = len(data) // record_bytes if record_bytes else 0
    truncated = records > available or (records < 0 and len(data) % record_bytes != 0)
    if records < 0 or records > available:
        records = available
    raw = np.frombuffer(data, dtype=np.uint8, count=records * record_bytes).reshape(records, record_bytes)
    starts = np.concatenate([[0], np.cumsum(samples)]) * width

    notes_at = [i for i in range(ns) if fields["label"][i] in ("EDF Annotations", "BDF Annotations")]
    names = _names([fields["label"][i] for i in range(ns) if i not in notes_at])
    signal_at = [i for i in range(ns) if i not in notes_at]
    if duration_s <= 0 and any(samples[i] for i in signal_at):
        raise ValueError(f"{source}: records of {duration_s:g} s, with samples in them")
    wanted = _wanted(channels, names, source)

    # the onsets of the records, s: from their first annotation in EDF+, else one after the other
    onsets = np.arange(records) * duration_s
    annotations: list[Annotation] = []
    if notes_at:
        kept_onsets = []
        for r in range(records):
            first = None
            for i in notes_at:
                block = raw[r, starts[i]:starts[i + 1]].tobytes()
                for k, (onset, dur, texts) in enumerate(_tals(block, source)):
                    if first is None and k == 0 and i == notes_at[0]:
                        first = onset  # the time-keeping annotation of the record
                        texts = [t for t in texts[1:] if t] if texts and not texts[0] else texts
                    for t in texts:
                        if t:
                            annotations.append(Annotation(onset * 1000.0, dur * 1000.0, t))
            kept_onsets.append(first if first is not None else (kept_onsets[-1] + duration_s if kept_onsets else 0.0))
        onsets = np.array(kept_onsets, dtype=float)
        annotations.sort(key=lambda a: a.onset_ms)

    series: dict[str, Series] = {}
    channel_info: dict[str, dict[str, Any]] = {}
    times_of: dict[int, np.ndarray] = {}
    for name, i in zip(names, signal_at):
        if wanted is not None and name not in wanted:
            continue
        n = samples[i]
        dmin, dmax = _float(fields["digital_min"][i], "a digital minimum", source), \
            _float(fields["digital_max"][i], "a digital maximum", source)
        pmin, pmax = _float(fields["physical_min"][i], "a physical minimum", source), \
            _float(fields["physical_max"][i], "a physical maximum", source)
        if dmax == dmin:
            raise ValueError(f"{source}: the channel {name!r} has the same digital minimum and maximum ({dmin:g})")
        cells = raw[:, starts[i]:starts[i + 1]]
        if bdf:
            b = cells.reshape(records, n, 3).astype(np.int32)
            digital = (b[..., 0] | (b[..., 1] << 8) | (b[..., 2] << 16))
            digital = np.where(digital >= 1 << 23, digital - (1 << 24), digital).reshape(-1)
        else:
            digital = np.ascontiguousarray(cells).view("<i2").reshape(-1)
        values = pmin + (digital.astype(float) - dmin) * ((pmax - pmin) / (dmax - dmin))
        unit_in_file = fields["unit"][i]
        unit = unit_in_file
        if millivolts and unit_in_file in _TO_MV:
            values = values * _TO_MV[unit_in_file]
            unit = "mV"
        rate = n / duration_s if duration_s > 0 else float("nan")
        if n not in times_of:
            step = 1000.0 * duration_s / n if n else 0.0
            times_of[n] = (onsets[:, None] * 1000.0 + np.arange(n)[None, :] * step).reshape(-1)
        series[name] = _series(name, times_of[n], values, unit, fields["transducer"][i])
        channel_info[name] = {"unit_in_file": unit_in_file, "rate_hz": rate, "transducer": fields["transducer"][i],
                              "prefilter": fields["prefilter"][i], "physical": (pmin, pmax),
                              "digital": (dmin, dmax), "samples_per_record": n}
    if wanted is not None:
        series = {name: series[name] for name in names if name in series}

    info: dict[str, Any] = {"records": int(records), "record_duration_s": duration_s, "channels": channel_info,
                            "reserved": reserved}
    if truncated:
        info["truncated"] = True  # the file ends before the records its header declares
    if identification:
        info["patient"] = text[8:88].strip()
        info["recording"] = text[88:168].strip()
    return Exam(source=source, format=kind, start=_start(text[168:176], text[176:184]), series=series,
                annotations=annotations, blocks=_blocks(onsets, duration_s), info=info)


def _tals(block: bytes, source: str) -> list[tuple[float, float, list[str]]]:
    """The time-stamped annotation lists of one record: ``+onset[\\x15duration]\\x14text\\x14...\\x00``."""
    out = []
    for tal in block.split(b"\x00"):
        if not tal:
            continue
        parts = tal.split(b"\x14")
        stamp = parts[0].decode("latin-1")
        onset, _, duration = stamp.partition("\x15")
        if not re.fullmatch(r"[+-]\d+(\.\d*)?", onset) or (duration and not re.fullmatch(r"\d+(\.\d*)?", duration)):
            raise ValueError(f"{source}: an annotation without an onset or with a malformed duration: {stamp!r}")
        texts = [p.decode("utf-8", "replace") for p in parts[1:-1]] if len(parts) > 2 else \
            [p.decode("utf-8", "replace") for p in parts[1:] if p]
        out.append((float(onset), float(duration) if duration else 0.0, texts))
    return out


def _blocks(onsets: np.ndarray, duration_s: float) -> list[tuple[float, float]]:
    """The stretches of records that follow each other, (from_ms, to_ms)."""
    if onsets.size == 0:
        return []
    blocks, begin = [], float(onsets[0])
    for prev, nxt in zip(onsets[:-1], onsets[1:]):
        if abs(nxt - (prev + duration_s)) > 1e-6 * max(1.0, duration_s):
            blocks.append((begin * 1000.0, float(prev + duration_s) * 1000.0))
            begin = float(nxt)
    blocks.append((begin * 1000.0, float(onsets[-1] + duration_s) * 1000.0))
    return blocks


def _start(date: str, time: str) -> datetime | None:
    try:
        day, month, year = (int(x) for x in date.split("."))
        hour, minute, second = (int(x) for x in time.split("."))
        return datetime(1900 + year if year >= 85 else 2000 + year, month, day, hour, minute, second)
    except ValueError:
        return None


# ------------------------------------------------------------------------------------------ OTB+

def _read_otb(f: BinaryIO, source: str, channels) -> Exam:
    try:
        archive = tarfile.open(fileobj=f, mode="r:")
    except tarfile.TarError as e:
        raise ValueError(f"{source}: not an OTB+ file (not a tar archive)") from e
    with archive:
        members = {m.name: m for m in archive.getmembers() if m.isfile()}
        sigs = sorted(n for n in members if n.lower().endswith(".sig"))
        if not sigs:
            raise ValueError(f"{source}: no .sig in the archive: not an OTB+ file of OTBioLab+ (OTB4 is not read)")
        entries: list[tuple[str, np.ndarray, float, str, dict[str, Any]]] = []
        devices = []
        for sig in sigs:
            xml_name = sig[:-4] + ".xml"
            if xml_name not in members:
                raise ValueError(f"{source}: {sig} has no {xml_name} to describe it")
            device = ET.fromstring(archive.extractfile(members[xml_name]).read())
            attrs = device.attrib
            total = _int(attrs.get("DeviceTotalChannels", ""), "the channels of the device", source)
            bits = _int(attrs.get("ad_bits", ""), "the bits of the converter", source)
            rate = _float(attrs.get("SampleFrequency", ""), "the rate", source)
            if bits != 16:
                raise ValueError(f"{source}: a device of {bits} bits; only those of 16 bits are read")
            data = archive.extractfile(members[sig]).read()
            whole = len(data) // (2 * total)
            counts = np.frombuffer(data, dtype="<i2", count=whole * total).reshape(whole, total)
            devices.append({"name": attrs.get("Name", ""), "file": sig, "channels": total, "rate_hz": rate,
                            "ad_bits": bits, "samples": whole, "cut": len(data) % (2 * total) != 0})
            for adapter in device.iter("Adapter"):
                a = adapter.attrib
                kind = a.get("ID", "")
                gain = _float(a.get("Gain", "1"), "the gain of an adapter", source)
                first = _int(a.get("ChannelStartIndex", "0"), "the first channel of an adapter", source)
                chans = list(adapter.iter("Channel"))
                for c in chans:
                    ca = c.attrib
                    column = first + _int(ca.get("Index", "0"), "the index of a channel", source)
                    if not 0 <= column < total:
                        raise ValueError(f"{source}: a channel at column {column} of a device of {total}")
                    head = re.split(r" \(| - ", ca.get("Prefix", ""))[0].strip()
                    label = " ".join(ca.get("ID", "").split())
                    if not head:
                        name = label or f"channel {column + 1}"
                    elif len(chans) > 1:
                        name = f"{head} {_int(ca.get('Index', '0'), 'the index of a channel', source) + 1}"
                    else:
                        name = f"{head} ({label})" if label else head
                    channel_gain = _float(ca.get("Gain", "1"), "the gain of a channel", source)
                    if kind == "AdapterControl":
                        values, unit = counts[:, column].astype(float), ""
                    elif kind.startswith("Direct connection to Auxiliary"):
                        values = counts[:, column] * (OTB_VOLTS / 2 ** bits / (gain * channel_gain))
                        unit = "V"
                    else:
                        values = counts[:, column] * (1000.0 * OTB_VOLTS / 2 ** bits / (gain * channel_gain))
                        unit = "mV"
                    entries.append((name, values, rate, unit, {
                        "adapter": kind, "adapter_description": a.get("Description", ""), "gain": gain * channel_gain,
                        "high_pass_hz": _maybe(a.get("HighPassFilter")), "low_pass_hz": _maybe(a.get("LowPassFilter")),
                        "sensor": label, "sensor_description": ca.get("Description", ""),
                        "muscle": ca.get("Muscle", ""), "side": ca.get("Side", ""), "device": attrs.get("Name", ""),
                        "file": sig, "column": column, "converted": kind != "AdapterControl"}))
        start, software = None, ""
        if "patient.xml" in members:  # only the time and the software: never the person's data
            abstract = ET.fromstring(archive.extractfile(members["patient.xml"]).read())
            start = _iso(abstract.findtext("time"))
            software = (abstract.findtext("software_version") or "").strip()
        not_read = sorted(n for n in members if n.lower().endswith(".sip"))

    names = _names([e[0] for e in entries])
    if len(devices) > 1:
        names = _names([f"{Path(e[4]['file']).stem} / {n}" for e, n in zip(entries, names)])
    wanted = _wanted(channels, names, source)
    series: dict[str, Series] = {}
    channel_info: dict[str, dict[str, Any]] = {}
    times_of: dict[tuple[float, int], np.ndarray] = {}
    for name, (_, values, rate, unit, extra) in zip(names, entries):
        if wanted is not None and name not in wanted:
            continue
        key = (rate, values.size)
        if key not in times_of:
            times_of[key] = np.arange(values.size) * (1000.0 / rate)
        series[name] = _series(name, times_of[key], values, unit, extra["sensor_description"] or extra["adapter"])
        channel_info[name] = {"unit_in_file": unit, "rate_hz": rate, **extra}
    end = max((s.times_ms[-1] + 1000.0 / channel_info[n]["rate_hz"] for n, s in series.items() if s.times_ms.size),
              default=0.0)
    info: dict[str, Any] = {"channels": channel_info, "devices": devices, "software": software,
                            "not_read": not_read}
    return Exam(source=source, format="OTB+", start=start, series=series, annotations=[],
                blocks=[(0.0, end)], info=info)


def _iso(value: str | None) -> datetime | None:
    if not value:
        return None
    m = re.match(r"(\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2})(\.\d+)?([+-]\d{2}:\d{2}|Z)?", value.strip())
    if not m:
        return None
    try:
        return datetime.fromisoformat(m.group(1) + (m.group(2) or "")[:7] + (m.group(3) or "").replace("Z", "+00:00"))
    except ValueError:
        return None


# ------------------------------------------------------------------------------------------ shared

def _stream(source) -> tuple[BinaryIO, str, bool]:
    if hasattr(source, "read"):
        name = str(getattr(source, "name", "") or "<file>")
        if isinstance(source, (io.BytesIO, io.BufferedReader, io.FileIO)) and source.seekable():
            return source, name, False
        return io.BytesIO(source.read()), name, True  # a member of a zip: read once, not sought in
    path = Path(source)
    return open(path, "rb"), str(path), True


def _names(labels: Sequence[str]) -> list[str]:
    out, seen = [], {}
    for i, label in enumerate(labels):
        base = label or f"channel {i + 1}"
        seen[base] = seen.get(base, 0) + 1
        out.append(base if seen[base] == 1 else f"{base} ({seen[base]})")
    return out


def _wanted(channels, names: list[str], source: str) -> set[str] | None:
    if channels is None:
        return None
    wanted = set()
    for c in channels:
        if isinstance(c, (int, np.integer)):
            if not 0 <= c < len(names):
                raise KeyError(f"{source} has {len(names)} channels; no channel at position {c}")
            wanted.add(names[c])
        elif c in names:
            wanted.add(c)
        else:
            raise KeyError(f"no channel {c!r} in {source}; the channels are {names}")
    return wanted


def _series(name: str, times: np.ndarray, values: np.ndarray, unit: str, label: str) -> Series:
    out = Output(name=name, kind="serie", group="exame", element="", nucleus="", subtype="", quantity="",
                 point="", unit=unit, label=label or name, index="")
    return Series(output=out, times_ms=times, values=values, unit=unit)


def _int(value: str, what: str, source: str) -> int:
    try:
        return int(value.strip())
    except ValueError:
        raise ValueError(f"{source}: {what} is not a whole number: {value!r}") from None


def _float(value: str, what: str, source: str) -> float:
    try:
        return float(value.strip())
    except ValueError:
        raise ValueError(f"{source}: {what} is not a number: {value!r}") from None


def _maybe(value: str | None) -> float | None:
    try:
        return float(value) if value is not None else None
    except ValueError:
        return None


#: The units of a channel that Neo is given as such, spelled as quantities spells them. Any other is
#: given as dimensionless, the unit kept as an annotation: quantities reads a unit with eval, and the
#: unit comes from the file.
_NEO_UNITS = {"V": "V", "mV": "mV", "uV": "uV", "\u00b5V": "uV", "\u03bcV": "uV", "nV": "nV", "N": "N",
              "kN": "kN", "Nm": "N*m", "N.m": "N*m", "N*m": "N*m", "kg": "kg", "m": "m", "cm": "cm", "mm": "mm",
              "deg": "deg", "rad": "rad", "degC": "degC", "%": "percent", "Hz": "Hz", "s": "s", "ms": "ms",
              "mmHg": "mmHg", "m/s": "m/s", "rad/s": "rad/s", "deg/s": "deg/s", "m/s^2": "m/s**2", "m/s2": "m/s**2"}


def _quantity(unit: str):
    """The quantities unit of the unit of a channel, and the unit kept as text when it has none."""
    import quantities as pq

    spelled = _NEO_UNITS.get(unit)
    if spelled is None:
        return pq.dimensionless, unit
    return pq.Quantity(1.0, spelled).units, ""
