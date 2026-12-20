"""The readers of exams (issue #134): EDF, EDF+, BDF and OTB+ written here by the specification and
by the layout of OTBioLab+, and, where the downloaded files are, the open files of two datasets.

The open files are looked for under ``PYREMOTO_OPEN_DATA``, the folder that holds the datasets
downloaded as their records in ``datasets/`` say, one folder per key (``grison2025/``,
``caillet2023/``); without it those tests are skipped.
"""

from __future__ import annotations

import importlib.util
import io
import json
import os
import tarfile
import zipfile
from datetime import datetime
from pathlib import Path

import numpy as np
import pytest

from pyremoto import evoked_response, read_edf, read_exam, read_otb
from pyremoto.analysis import _series

OPEN_DATA = Path(os.environ["PYREMOTO_OPEN_DATA"]) if os.environ.get("PYREMOTO_OPEN_DATA") else None


# ------------------------------------------------------------------ files written by the specification

def _field(value, width: int) -> bytes:
    text = str(value)
    assert len(text) <= width, text
    return text.ljust(width).encode("latin-1")


def _digital(values, pmin, pmax, dmin, dmax):
    d = np.round((np.asarray(values, float) - pmin) / (pmax - pmin) * (dmax - dmin) + dmin)
    return np.clip(d, dmin, dmax).astype(np.int64)


def write_edf(path: Path, signals: list[dict], *, kind: str = "EDF", record_s: float = 1.0,
              onsets: list[float] | None = None, notes: list[tuple[int, float, float, str]] = (),
              start=("01.02.26", "10.20.30"), records_field: int | None = None,
              patient: str = "MCH-0234567 F 02-MAY-1951 Haagse_Harry",
              recording: str = "Startdate 02-MAR-2002 EMG561 BK/JOP Sony.") -> Path:
    """An EDF, EDF+ (``"EDF+C"``, ``"EDF+D"``) or BDF file: each signal a dict of ``label``,
    ``unit``, ``samples`` (per record), ``values`` (physical), ``physical`` and ``digital``
    ranges; ``notes`` the annotations, ``(record, onset_s, duration_s, text)``."""
    bdf = kind.startswith("BDF")
    width = 3 if bdf else 2
    n_records = len(signals[0]["values"]) // signals[0]["samples"]
    onsets = list(onsets) if onsets is not None else [r * record_s for r in range(n_records)]
    columns = []
    for s in signals:
        pmin, pmax = s.get("physical", (-10.0, 10.0))
        dmin, dmax = s.get("digital", (-8388608, 8388607) if bdf else (-32768, 32767))
        columns.append(dict(s, pmin=pmin, pmax=pmax, dmin=dmin, dmax=dmax,
                            digital=_digital(s["values"], pmin, pmax, dmin, dmax).reshape(n_records, s["samples"])))
    if "+" in kind:
        blocks = []
        for r, on in enumerate(onsets):
            b = f"+{on:g}\x14\x14\x00".encode()
            for rec, onset, dur, text in notes:
                if rec == r:
                    b += (f"+{onset:g}" + (f"\x15{dur:g}" if dur else "") + f"\x14{text}\x14\x00").encode("utf-8")
            blocks.append(b)
        size = max(len(b) for b in blocks)
        size += (-size) % width
        columns.append(dict(label=("BDF" if bdf else "EDF") + " Annotations", unit="", samples=size // width,
                            pmin=-1, pmax=1, dmin=-32768, dmax=32767, notes=[b.ljust(size, b"\x00") for b in blocks]))
    ns = len(columns)
    head = (b"\xffBIOSEMI" if bdf else _field("0", 8)) + _field(patient, 80) + _field(recording, 80)
    head += _field(start[0], 8) + _field(start[1], 8) + _field(256 * (ns + 1), 8)
    head += _field(kind if "+" in kind else ("24BIT" if bdf else ""), 44)
    head += _field(n_records if records_field is None else records_field, 8) + _field(f"{record_s:g}", 8)
    head += _field(ns, 4)
    for key, w in (("label", 16), ("transducer", 80), ("unit", 8), ("pmin", 8), ("pmax", 8), ("dmin", 8),
                   ("dmax", 8), ("prefilter", 80), ("samples", 8), ("reserved", 32)):
        for c in columns:
            value = c.get(key, "")
            if isinstance(value, float):
                value = str(int(value)) if value.is_integer() else f"{value:g}"
            head += _field(value, w)
    data = bytearray()
    for r in range(n_records):
        for c in columns:
            if "notes" in c:
                data += c["notes"][r]
            elif bdf:
                d = c["digital"][r] & 0xFFFFFF
                data += np.stack([d & 0xFF, (d >> 8) & 0xFF, (d >> 16) & 0xFF], axis=-1).astype(np.uint8).tobytes()
            else:
                data += c["digital"][r].astype("<i2").tobytes()
    path.write_bytes(head + bytes(data))
    return path


def _m_wave(times_ms: np.ndarray, at_ms: float = 0.0) -> np.ndarray:
    """A biphasic response, negative first, starting about 4 ms after ``at_ms``, mV."""
    t = times_ms - at_ms
    return -5.0 * np.exp(-((t - 6.0) / 1.2) ** 2) + 2.0 * np.exp(-((t - 9.5) / 1.8) ** 2)


# ------------------------------------------------------------------ EDF, EDF+ and BDF

def test_an_edf_file_gives_each_signal_at_its_rate_in_its_physical_range(tmp_path):
    t_fast, t_slow = np.arange(3000) / 1000, np.arange(750) / 250
    path = write_edf(tmp_path / "a.edf", [
        dict(label="EMG R SOL", unit="mV", samples=1000, values=2 * np.sin(2 * np.pi * 7 * t_fast),
             physical=(-5.0, 5.0), transducer="Ag/AgCl", prefilter="HP:10Hz LP:1kHz"),
        dict(label="Force", unit="N", samples=250, values=100 + 20 * t_slow, physical=(0.0, 400.0))])
    exam = read_edf(path)
    assert exam.format == "EDF" and exam.channels == ["EMG R SOL", "Force"]
    assert exam.start == datetime(2026, 2, 1, 10, 20, 30) and exam.blocks == [(0.0, 3000.0)]
    assert exam.annotations == [] and exam.info["records"] == 3
    emg, force = exam.series["EMG R SOL"], exam.series["Force"]
    assert emg.unit == "mV" and force.unit == "N"
    assert exam.info["channels"]["EMG R SOL"]["rate_hz"] == 1000 and exam.info["channels"]["Force"]["rate_hz"] == 250
    assert exam.info["channels"]["EMG R SOL"]["prefilter"] == "HP:10Hz LP:1kHz"
    np.testing.assert_allclose(emg.times_ms, 1000 * t_fast)
    np.testing.assert_allclose(force.times_ms, 1000 * t_slow)
    np.testing.assert_allclose(emg.values, 2 * np.sin(2 * np.pi * 7 * t_fast), atol=10 / 65535)
    np.testing.assert_allclose(force.values, 100 + 20 * t_slow, atol=400 / 65535)
    assert "patient" not in exam.info and "recording" not in exam.info  # who it is stays in the file
    assert read_edf(path, identification=True).info["patient"].startswith("MCH-0234567")


def test_volts_are_given_in_mv_and_labels_are_made_unique(tmp_path):
    values = np.linspace(-500, 500, 200)  # µV
    path = write_edf(tmp_path / "b.edf", [dict(label="", unit="uV", samples=100, values=values,
                                               physical=(-1000.0, 1000.0)),
                                          dict(label="EMG", unit="V", samples=100, values=values / 1e6,
                                               physical=(-0.001, 0.001)),
                                          dict(label="EMG", unit="%", samples=100, values=values / 10,
                                               physical=(-100.0, 100.0))])
    exam = read_edf(path)
    assert exam.channels == ["channel 1", "EMG", "EMG (2)"]
    assert [exam.series[c].unit for c in exam.channels] == ["mV", "mV", "%"]
    np.testing.assert_allclose(exam.series["channel 1"].values, values / 1000, atol=1e-4)
    np.testing.assert_allclose(exam.series["EMG"].values, values / 1000, atol=1e-4)
    assert exam.info["channels"]["EMG"]["unit_in_file"] == "V"
    kept = read_edf(path, millivolts=False)
    assert kept.series["channel 1"].unit == "uV"
    np.testing.assert_allclose(kept.series["channel 1"].values, values, atol=0.1)
    only = read_edf(path, channels=["EMG (2)", 0])
    assert only.channels == ["channel 1", "EMG (2)"]
    with pytest.raises(KeyError, match="no channel 'ECG'"):
        read_edf(path, channels=["ECG"])


def test_the_annotations_of_edf_plus_give_the_stimuli(tmp_path):
    times = np.arange(3000) / 1000
    path = write_edf(tmp_path / "c.edf", [dict(label="EMG", unit="mV", samples=1000, values=np.zeros(3000))],
                     kind="EDF+C", notes=[(0, 0.25, 0.001, "Stim 10.0 mA"), (1, 1.5, 0, "stim"), (2, 2.2, 0, "Marker")])
    exam = read_exam(path)
    assert exam.format == "EDF+C" and exam.channels == ["EMG"]
    assert [(a.onset_ms, a.duration_ms, a.text) for a in exam.annotations] == \
        [(250.0, 1.0, "Stim 10.0 mA"), (1500.0, 0.0, "stim"), (2200.0, 0.0, "Marker")]
    np.testing.assert_array_equal(exam.stimuli(text="STIM"), [250.0, 1500.0])
    np.testing.assert_array_equal(exam.stimuli(), [250.0, 1500.0, 2200.0])
    np.testing.assert_allclose(exam.series["EMG"].times_ms, 1000 * times)
    with pytest.raises(ValueError, match="not both"):
        exam.stimuli(text="stim", channel="EMG")


def test_the_records_of_edf_plus_d_keep_their_onsets_and_the_m_wave_is_measured_as_in_a_run(tmp_path):
    """Three sweeps of 50 ms, 1 and 1.5 s apart, a stimulus 5 ms into each: the times keep the gaps,
    and evoked_response gives on the file what it gives on the values written."""
    sweep = np.arange(500) / 10  # ms, 10 kHz
    onsets = [0.0, 1.0, 2.5]
    values = np.concatenate([_m_wave(sweep, 5.0) * (1 + 0.1 * k) for k in range(3)])
    path = write_edf(tmp_path / "d.edf", [dict(label="EMG L AH", unit="mV", samples=500, values=values,
                                               physical=(-20.0, 20.0))],
                     kind="EDF+D", record_s=0.05, onsets=onsets,
                     notes=[(k, on + 0.005, 0, "stimulus") for k, on in enumerate(onsets)])
    exam = read_edf(path)
    assert exam.format == "EDF+D"
    np.testing.assert_allclose(exam.blocks, [(0.0, 50.0), (1000.0, 1050.0), (2500.0, 2550.0)])
    emg = exam.series["EMG L AH"]
    np.testing.assert_allclose(emg.times_ms[500:503], [1000.0, 1000.1, 1000.2])
    stimuli = exam.stimuli(text="stim")
    np.testing.assert_allclose(stimuli, [5.0, 1005.0, 2505.0])
    for k, at in enumerate(stimuli):
        found = evoked_response(exam.sweep("EMG L AH", at), at + 2, at + 30, stimulus_ms=at)
        own = evoked_response((sweep + 1000 * onsets[k], values[500 * k: 500 * (k + 1)]), at + 2, at + 30,
                              stimulus_ms=at)
        assert 3.5 < found.latency_ms < 4.5
        assert found.latency_ms == pytest.approx(own.latency_ms, abs=0.01)
        assert found.amplitude == pytest.approx(own.amplitude, abs=2e-3)
        assert found.area == pytest.approx(own.area, rel=1e-3)
    # on the whole channel the sweeps before would be in the baseline
    assert evoked_response(emg, stimuli[2] + 2, stimuli[2] + 30, stimulus_ms=stimuli[2]).amplitude != \
        pytest.approx(found.amplitude, abs=2e-3)
    assert exam.sweep("EMG L AH", 1005.0, before_ms=2, after_ms=3).times_ms[[0, -1]].tolist() == \
        pytest.approx([1003.0, 1008.0])
    with pytest.raises(ValueError, match="no sample"):
        exam.sweep("EMG L AH", 1500.0, before_ms=5, after_ms=5)


def test_bdf_reads_24_bits(tmp_path):
    digital = np.array([-8388608, -1, 0, 1, 8388607, -4194304] * 50)
    path = write_edf(tmp_path / "e.bdf", [dict(label="EXG1", unit="uV", samples=100, values=digital.astype(float),
                                               physical=(-8388608.0, 8388607.0), digital=(-8388608, 8388607))],
                     kind="BDF")
    exam = read_exam(path, millivolts=False)
    assert exam.format == "BDF"
    np.testing.assert_array_equal(exam.series["EXG1"].values, digital)
    plus = write_edf(tmp_path / "f.bdf", [dict(label="EXG1", unit="uV", samples=100, values=np.zeros(300))],
                     kind="BDF+C", notes=[(1, 1.25, 0, "Stim")])
    assert read_edf(plus).format == "BDF+C" and read_edf(plus).stimuli().tolist() == [1250.0]


def test_a_file_with_records_not_counted_or_missing_is_read_as_far_as_it_goes(tmp_path):
    values = np.arange(400) / 100
    unknown = write_edf(tmp_path / "g.edf", [dict(label="a", unit="", samples=100, values=values)], records_field=-1)
    assert read_edf(unknown).info["records"] == 4 and "truncated" not in read_edf(unknown).info
    short = write_edf(tmp_path / "h.edf", [dict(label="a", unit="", samples=100, values=values)], records_field=6)
    exam = read_edf(short)
    assert exam.info["records"] == 4 and exam.info["truncated"] is True
    assert exam.series["a"].values.size == 400


def test_what_is_not_an_exam_is_refused(tmp_path):
    other = tmp_path / "x.edf"
    other.write_bytes(b"PK\x03\x04" + bytes(600))
    with pytest.raises(ValueError, match="neither EDF, BDF nor OTB"):
        read_exam(other)
    flat = write_edf(tmp_path / "y.edf", [dict(label="a", unit="", samples=10, values=np.zeros(10),
                                               digital=(5, 5))])
    with pytest.raises(ValueError, match="same digital minimum and maximum"):
        read_edf(flat)
    with pytest.raises(ValueError, match="256 bytes"):
        read_edf(io.BytesIO(b"0" * 100))


# ------------------------------------------------------------------ OTB+

GRID = "MULTIPLE IN 1 (Channel 1-&gt;64) - "


def write_otb(path: Path, counts: np.ndarray, *, bits: int = 16, rate: int = 2048, stem: str = "20260101120000") -> Path:
    """An OTB+ file as OTBioLab+ writes one of a Quattrocento: 3 channels of a grid (gain 150), the
    force and the trigger on the auxiliary inputs (gain 0.5) and the ramp of the device."""
    xml = (f'<?xml version="1.0" encoding="utf-8"?>\n<Device Name="QUATTROCENTO; ID=Unknown" '
           f'DeviceTotalChannels="{counts.shape[1]}" SampleFrequency="{rate}" ad_bits="{bits}"><Channels>'
           '<Adapter ID="AD1x64" Description="64 channels single adapter" Gain="150" HighPassFilter="10" '
           'LowPassFilter="500" ChannelStartIndex="0">'
           + "".join(f'<Channel ID="GR04MM1305" Prefix="{GRID}" Description="64 Adhesive Array 4 mm i.e.d." '
                     f'Gain="1" Index="{i}" Muscle="Tibialis anterior" Side="Right" />' for i in range(3))
           + '</Adapter><Adapter ID="Direct connection to Auxiliary Input" Gain="0.5" ChannelStartIndex="3">'
           '<Channel ID="AUX  Force" Prefix="AUX 1 (Channel 1) - " Description="Force Transducer" Gain="1" Index="0" />'
           '</Adapter><Adapter ID="Direct connection to Auxiliary Input" Gain="0.5" ChannelStartIndex="4">'
           '<Channel ID="AUX  Trigger" Prefix="AUX 2 (Channel 1) - " Description="Trigger Transducer" Gain="1" Index="0" />'
           '</Adapter><Adapter ID="AdapterControl" Gain="1" ChannelStartIndex="5">'
           '<Channel ID="RampChannel" Prefix="" Description="Ramp Channel" Gain="1" Index="0" />'
           '</Adapter></Channels></Device>')
    patient = ('<?xml version="1.0" encoding="utf-8"?><Abstract><time>2026-01-01T12:00:00.1234567+01:00</time>'
               '<family_name>Rossi</family_name><first_name>Maria</first_name><birth_date>1970-05-04T00:00:00</birth_date>'
               '<software_version>OTBioLab+ v.1.5.6.0</software_version></Abstract>')
    files = {f"{stem}.sig": counts.astype("<i2").tobytes(), f"{stem}.xml": xml.encode("utf-8"),
             "patient.xml": patient.encode("utf-8"), "path_1.sip": np.zeros(4).tobytes(), "DockPanel.config": b"<x/>"}
    with tarfile.open(path, "w", format=tarfile.USTAR_FORMAT) as tar:
        for name, data in files.items():
            info = tarfile.TarInfo(name)
            info.size = len(data)
            tar.addfile(info, io.BytesIO(data))
    return path


def _counts(n: int = 2048) -> np.ndarray:
    rng = np.random.default_rng(3)
    c = np.zeros((n, 6), dtype=np.int64)
    c[:, :3] = rng.integers(-2000, 2000, size=(n, 3))
    c[:, 3] = 15000 + (np.arange(n) // 100)
    c[:, 4] = np.where((np.arange(n) % 512) < 10, 32767, 0)  # a pulse of 10 samples every 250 ms
    c[:, 5] = np.arange(n) % 32768
    return c


def test_an_otb_file_gives_its_channels_in_mv_and_v_as_its_device_converts_them(tmp_path):
    counts = _counts()
    exam = read_otb(write_otb(tmp_path / "a.otb+", counts))
    assert exam.format == "OTB+"
    assert exam.channels == ["MULTIPLE IN 1 1", "MULTIPLE IN 1 2", "MULTIPLE IN 1 3", "AUX 1 (AUX Force)",
                             "AUX 2 (AUX Trigger)", "RampChannel"]
    emg = exam.series["MULTIPLE IN 1 2"]
    assert emg.unit == "mV" and exam.info["channels"]["MULTIPLE IN 1 2"]["rate_hz"] == 2048
    np.testing.assert_allclose(emg.values, counts[:, 1] * 5 / 2 ** 16 / 150 * 1000)
    np.testing.assert_allclose(emg.times_ms, np.arange(2048) / 2.048)
    force = exam.series["AUX 1 (AUX Force)"]
    assert force.unit == "V"
    np.testing.assert_allclose(force.values, counts[:, 3] * 5 / 2 ** 16 / 0.5)
    ramp = exam.series["RampChannel"]
    assert ramp.unit == "" and exam.info["channels"]["RampChannel"]["converted"] is False
    np.testing.assert_array_equal(ramp.values, counts[:, 5])
    assert exam.info["channels"]["MULTIPLE IN 1 1"]["muscle"] == "Tibialis anterior"
    assert exam.start.isoformat() == "2026-01-01T12:00:00.123456+01:00"
    assert exam.info["software"] == "OTBioLab+ v.1.5.6.0" and exam.info["not_read"] == ["path_1.sip"]
    text = repr(exam.info) + repr(exam.annotations)
    assert "Rossi" not in text and "Maria" not in text and "1970" not in text  # the person is never read
    assert exam.blocks == [(0.0, 1000.0)]


def test_the_trigger_of_an_otb_file_gives_the_stimuli(tmp_path):
    exam = read_exam(write_otb(tmp_path / "b.otb+", _counts()))
    trigger = "AUX 2 (AUX Trigger)"
    np.testing.assert_allclose(exam.stimuli(channel=trigger, threshold=2.5), [250.0, 500.0, 750.0])
    np.testing.assert_allclose(exam.stimuli(channel=trigger, threshold=2.5, falling=True),
                               np.array([10, 522, 1034, 1546]) / 2.048)
    assert exam.stimuli(channel=trigger, threshold=2.5, refractory_ms=300).tolist() == [250.0, 750.0]
    with pytest.raises(ValueError, match="no default"):
        exam.stimuli(channel=trigger)
    with pytest.raises(KeyError, match="no channel"):
        exam.stimuli(channel="AUX 3", threshold=1)


def test_an_otb_file_in_a_zip_and_one_of_other_bits_or_no_samples(tmp_path):
    path = write_otb(tmp_path / "c.otb+", _counts())
    with zipfile.ZipFile(tmp_path / "c.zip", "w") as z:
        z.write(path, "S1/c.otb+")
    with zipfile.ZipFile(tmp_path / "c.zip") as z, z.open("S1/c.otb+") as f:
        exam = read_exam(f, channels=["AUX 1 (AUX Force)"])
    assert exam.channels == ["AUX 1 (AUX Force)"] and exam.format == "OTB+"
    with pytest.raises(ValueError, match="24 bits"):
        read_otb(write_otb(tmp_path / "d.otb+", _counts(), bits=24))
    empty = tmp_path / "e.otb+"
    with tarfile.open(empty, "w") as tar:
        info = tarfile.TarInfo("notes.txt")
        tar.addfile(info, io.BytesIO(b""))
    with pytest.raises(ValueError, match="no .sig"):
        read_exam(empty)


# ------------------------------------------------------------------ Neo

class _Times:
    def __init__(self, s):
        self.s = s

    def rescale(self, unit):
        assert unit == "ms"
        return type("Q", (), {"magnitude": self.s * 1000})()


class _Signal:
    """What the measures read of a neo.AnalogSignal: times, magnitude and a rate."""

    def __init__(self, times_s, values):
        self.times, self.magnitude, self.sampling_rate = _Times(times_s), values, 1.0


def test_the_measures_take_a_signal_of_one_channel_as_neo_gives_it():
    t = np.arange(400) / 10  # ms
    v = _m_wave(t, 5.0)
    own = evoked_response((t, v), 7, 30, stimulus_ms=5)
    found = evoked_response(_Signal(t / 1000, v.reshape(-1, 1)), 7, 30, stimulus_ms=5)
    assert found == own
    times, values = _series(_Signal(t / 1000, v))
    np.testing.assert_allclose(times, t) and np.testing.assert_array_equal(values, v)
    with pytest.raises(ValueError, match="measure one"):
        _series(_Signal(t / 1000, np.column_stack([v, v])))


def test_an_exam_is_a_neo_block_and_its_channels_are_measured_there(tmp_path):
    neo = pytest.importorskip("neo")
    pq = pytest.importorskip("quantities")
    sweep = np.arange(500) / 10
    onsets = [0.0, 1.0, 2.5]
    path = write_edf(tmp_path / "n.edf", [
        dict(label="EMG L AH", unit="uV", samples=500, values=1000 * np.tile(_m_wave(sweep, 5.0), 3),
             physical=(-20000.0, 20000.0)),
        dict(label="EMG R AH", unit="uV", samples=500, values=500 * np.tile(_m_wave(sweep, 5.0), 3),
             physical=(-20000.0, 20000.0)),
        dict(label="Temp", unit="degC", samples=5, values=np.full(15, 32.0), physical=(0.0, 50.0))],
        kind="EDF+D", record_s=0.05, onsets=onsets, notes=[(k, on + 0.005, 0.0002, "stim") for k, on in enumerate(onsets)])
    exam = read_edf(path)
    block = exam.to_neo()
    assert isinstance(block, neo.Block) and len(block.segments) == 3
    assert block.annotations["format"] == "EDF+D" and block.rec_datetime == exam.start
    for k, segment in enumerate(block.segments):
        emg, temp = segment.analogsignals
        assert list(emg.array_annotations["channel_names"]) == ["EMG L AH", "EMG R AH"]
        assert emg.shape == (500, 2) and float(emg.sampling_rate.rescale("Hz").magnitude) == 10000
        assert float(emg.t_start.rescale("ms").magnitude) == pytest.approx(1000 * onsets[k])
        assert emg.units == pq.mV and temp.shape == (5, 1)
        event = segment.events[0]
        assert list(event.labels) == ["stim"]
        assert float(event.times.rescale("ms").magnitude[0]) == pytest.approx(1000 * onsets[k] + 5)
        assert event.array_annotations["duration_ms"][0] == pytest.approx(0.2)
        at = float(event.times.rescale("ms").magnitude[0])
        on_neo = evoked_response(emg[:, 0], at + 2, at + 30, stimulus_ms=at)
        on_series = evoked_response(exam.sweep("EMG L AH", at), at + 2, at + 30, stimulus_ms=at)
        assert on_neo.latency_ms == pytest.approx(on_series.latency_ms)
        assert on_neo.amplitude == pytest.approx(on_series.amplitude)
    odd = read_edf(write_edf(tmp_path / "o.edf", [dict(label="x", unit="9**9**9", samples=10, values=np.zeros(10))]))
    signal = odd.to_neo().segments[0].analogsignals[0]  # a unit from the file is never evaluated
    assert signal.units == pq.dimensionless and signal.annotations["unit"] == "9**9**9"
    otb = read_otb(write_otb(tmp_path / "n.otb+", _counts())).to_neo()
    emg, force_and_trigger, ramp = otb.segments[0].analogsignals
    assert emg.shape == (2048, 3) and emg.units == pq.mV and force_and_trigger.units == pq.V
    assert ramp.units == pq.dimensionless


def _example():
    spec = importlib.util.spec_from_file_location("m_wave_exam",
                                                  Path(__file__).resolve().parents[1] / "examples" / "m_wave_exam.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


@pytest.mark.parametrize("on_neo", [False, True])
def test_the_example_measures_the_m_wave_of_an_exam_as_on_the_values_written(tmp_path, on_neo):
    """``m_wave_exam.py --exam``: three sweeps of an EDF+D, the stimuli from the annotations, each M
    wave on its sweep, by the Series of the exam or by its neo.Block."""
    if on_neo:
        pytest.importorskip("neo")
    sweep = np.arange(500) / 10
    onsets = [0.0, 1.0, 2.5]
    values = np.concatenate([_m_wave(sweep, 7.0) * (1 + 0.1 * k) for k in range(3)])
    path = write_edf(tmp_path / "m.edf", [dict(label="EMG R SOL", unit="mV", samples=500, values=values,
                                               physical=(-20.0, 20.0))],
                     kind="EDF+D", record_s=0.05, onsets=onsets,
                     notes=[(k, on + 0.005, 0, "stim 30 mA") for k, on in enumerate(onsets)])
    _example().main(["--skip-remoto", "--out", str(tmp_path / "out"), "--exam", str(path), "--channel", "EMG R SOL",
                     "--annotation", "stim"] + (["--neo"] if on_neo else []))
    rows = next(iter(json.loads((tmp_path / "out" / "m_wave.json").read_text(encoding="utf-8")).values()))["rows"]
    assert len(rows) == 3
    for k, row in enumerate(rows):
        own = evoked_response((sweep + 1000 * onsets[k], values[500 * k: 500 * (k + 1)]), 1000 * onsets[k] + 9,
                              1000 * onsets[k] + 27, stimulus_ms=1000 * onsets[k] + 5)
        assert row["latency_ms"] == pytest.approx(own.latency_ms, abs=0.01)
        assert row["amplitude"] == pytest.approx(own.amplitude, abs=2e-3)
        assert row["area"] == pytest.approx(own.area, rel=1e-3)


# ------------------------------------------------------------------ the open files

GRISON = "grison2025/Grison_et_al_2025/sub-01/emg/sub-01_task-isometric10percentmvc_run-01_emg.edf"
CAILLET = "caillet2023/Caillet_et_al_2023_supplementary_data.zip"


@pytest.mark.skipif(OPEN_DATA is None or not (OPEN_DATA / GRISON).is_file(),
                    reason="the EDF of Grison et al. (2025) is not downloaded (PYREMOTO_OPEN_DATA)")
def test_the_edf_of_grison_et_al():
    """Plain EDF from BIDS (datasets/grison2025.md): 131 signals at 10,240 Hz in 30 records of 1 s, the
    labels and units empty. The requested path of the contraction, the 129th signal, holds 10% MVC
    on its plateau, as the name of the run says, and the performed path follows it."""
    path = OPEN_DATA / GRISON
    assert path.stat().st_size == 80_520_192
    exam = read_exam(path)
    assert exam.format == "EDF" and len(exam.channels) == 131 and exam.info["records"] == 30
    assert exam.start == datetime(1985, 1, 1)  # anonymised
    assert {exam.info["channels"][c]["rate_hz"] for c in exam.channels} == {10240.0}
    requested, performed = exam.series["channel 129"].values, exam.series["channel 130"].values
    assert requested.size == 307_200 and exam.series["channel 129"].times_ms[-1] == pytest.approx(30000 - 1000 / 10240)
    assert np.median(requested[100_000:200_000]) == pytest.approx(10.0)
    assert np.corrcoef(requested, performed)[0, 1] > 0.8
    emg = exam.series["channel 1"].values
    assert 0.01 < np.std(emg) < 1  # mV in the dataset's channels.tab


@pytest.mark.skipif(OPEN_DATA is None or not (OPEN_DATA / CAILLET).is_file(),
                    reason="the zip of Caillet et al. (2023) is not downloaded (PYREMOTO_OPEN_DATA)")
def test_the_otb_of_caillet_et_al_is_the_emg_that_its_authors_published():
    """``S1_30MVC.otb+`` (Quattrocento, 4 grids of 64, datasets/caillet2023.md) against ``SIG`` of
    ``S1_30MVC.mat``, the same EMG in mV as the authors processed it: after the same band-pass, each
    of 12 of their channels is a channel of the file times 0.95 to 1.0 (on all 256, 0.965 to 0.987;
    their processing is not given)."""
    signal = pytest.importorskip("scipy.signal")
    sio = pytest.importorskip("scipy.io")
    with zipfile.ZipFile(OPEN_DATA / CAILLET) as z:
        with z.open("Supplementary_data/RAW_HDEMG_SIGNALS/S1/S1_30MVC.otb+") as f:
            exam = read_exam(f)
        with z.open("Supplementary_data/PROCESSED_256_CHANNELS/Final_datasets_4_64/S1_30MVC.mat") as f:
            sig = sio.loadmat(io.BytesIO(f.read()))["SIG"]
    assert exam.format == "OTB+" and len(exam.channels) == 265
    grid = [c for c in exam.channels if c.startswith("MULTIPLE IN")]
    assert len(grid) == 256 and {exam.series[c].unit for c in grid} == {"mV"}
    assert exam.info["channels"][grid[0]]["rate_hz"] == 2048
    sos = signal.butter(2, [20, 500], "band", fs=2048, output="sos")
    ours = np.column_stack([exam.series[c].values for c in grid])
    ours = signal.sosfiltfilt(sos, ours - ours.mean(0), axis=0)
    for cell in list(sig.flat)[:12]:
        theirs = np.asarray(cell, float).ravel()
        theirs = signal.sosfiltfilt(sos, theirs - theirs.mean())
        assert theirs.size == ours.shape[0]
        corr = (ours - ours.mean(0)).T @ theirs / (np.linalg.norm(ours - ours.mean(0), axis=0) * np.linalg.norm(theirs))
        j = int(np.argmax(np.abs(corr)))
        assert corr[j] > 0.99
        assert 0.95 < np.dot(ours[:, j], theirs) / np.dot(ours[:, j], ours[:, j]) < 1.0
