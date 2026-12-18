"""The readers of van 't Veld et al. (2021a and 2021b) on small MAT v7.3 files laid out as their zips."""

from __future__ import annotations

import io
import zipfile

import numpy as np
import pytest

from pyremoto.datasets import DatasetError, load_vantveld2021a, load_vantveld2021b
from pyremoto.datasets.vantveld2021 import ramp_onsets, restore_emg_samples, synchronize_emg

from datasets_helpers import fake_record

h5py = pytest.importorskip("h5py")

FS = 2048.0
ZIP_A, ZIP_B = "13642952/Data.zip", "Data.zip"


@pytest.fixture(autouse=True)
def _cache(tmp_path, monkeypatch):
    monkeypatch.setenv("PYREMOTO_CACHE", str(tmp_path / "cache"))


def _chars(text: str) -> np.ndarray:
    return np.array([[ord(c)] for c in text], dtype=np.uint16)


def _sawtooth(n: int) -> np.ndarray:
    return np.mod(2 * np.arange(n), 64).astype(float)


def _mat(ach: np.ndarray, emg: np.ndarray, settings: dict, session: dict, sysid: dict | None = None) -> bytes:
    """A trial as the device writes it: ``OutputData`` with the channels as rows of ``AchData`` and
    as columns of ``EMGData``, and the settings as 1×1 arrays."""
    buf = io.BytesIO()
    with h5py.File(buf, "w") as f:
        o = f.create_group("OutputData")
        o["AchData"] = ach
        o["EMGData"] = emg.T
        for name, values in (("TrialSettings", settings), ("SessionSettings", session), ("SysID", sysid or {})):
            g = o.create_group(name)
            for k, v in values.items():
                g[k] = v if isinstance(v, np.ndarray) else np.array([[float(v)]])
    return buf.getvalue()


def _square(n: int, first_high: int, period: int) -> np.ndarray:
    """±0.0175 rad, low first, high from ``first_high`` for half of each period, low at the end."""
    x = np.full(n, -0.0175)
    for start in range(first_high, n - period, period):
        x[start:start + period // 2] = 0.0175
    return x


def _trial_a(n: int = 8192, emg_late: int = 100, emg_early: int = 50, local: bool = True) -> bytes:
    pos = 1.3 + _square(n, 500, 1000)                     # the raw angle of the device, rad
    ach = np.zeros((11, n))
    ach[0] = np.arange(n) / FS
    ach[1] = pos
    ach[2] = np.gradient(pos, 1 / FS)
    ach[3] = -3.0 + 2.0 * (pos - 1.3)
    ach[5] = pos + 0.001
    ach[6] = ach[2]
    m = n - emg_late - emg_early
    emg = np.zeros((6, m))
    emg[0] = np.arange(m, dtype=float)                    # the soleus counts its samples
    emg[1:4] = 1.0
    emg[4] = 1.3e6 + 1.0e6 * pos[emg_late:n - emg_early]  # the copy of the angle, in counts of the ADC
    emg[5] = _sawtooth(m)
    offset = 100
    sysid = {"Reflexive": np.zeros((1, n - offset)), "holdEndIndices": np.array([[3000.0, 7000.0]]),
             "holdStates": np.array([[0.1, -4.9], [40.0, 80.0], [5.0, 9.0]])}
    settings = {"fsAch": FS, "fsEMG": FS, "initialTorque": -2.5, "isLocalTqNorm": 1.0 if local else 0.0,
                "pspTStep": 0.46, "pspTEdge": 0.04, "subjectScreen": _chars("Intrinsic")}
    return _mat(ach, emg, settings, {"InitialTorque": -3.0}, sysid)


def _trial_b(starts=(2000, 6000), is_pert: float = 1.0, rows=2) -> bytes:
    n = 10000
    vref = np.zeros(n)
    for s in starts:
        vref[s:s + 40] = np.linspace(0.0, 2.5, 40)
        vref[s + 40:s + 100] = 2.5
        vref[s + 100:s + 140] = np.linspace(2.5, 0.0, 40)
    pos = 1.2 + np.cumsum(vref) / FS
    ach = np.zeros((11, n))
    ach[1], ach[2], ach[3], ach[5], ach[6] = pos, vref, -4.0, pos, vref
    lag = 1000                                            # the EMG starts 1000 samples after the device
    emg = np.zeros((6, n - lag))
    for s in starts:
        emg[4, s - lag + 3:s - lag + 43] = 5.0            # the digital channel: high in the acceleration
    emg[5] = _sawtooth(n - lag)
    cond = np.array([[0.05, 0.06][:rows], [2.5, 3.0][:rows], [175.0, 140.0][:rows]])
    settings = {"fsAch": FS, "fsEMG": FS, "initialTorque": -1.0, "isLocalTqNorm": 1.0, "isPert": is_pert,
                "redCondOrder": cond, "torqueTarget": -3.0}
    return _mat(ach, emg, settings, {"InitialTorque": -1.5})


@pytest.fixture
def folder_a(tmp_path, monkeypatch):
    (tmp_path / "13642952").mkdir()
    with zipfile.ZipFile(tmp_path / ZIP_A, "w") as z:
        z.writestr("Subject006/D01_SepStiffnessIdent/Trial4C1R1.mat", _trial_a())
        z.writestr("Subject006/D01_SepStiffnessIdent/Trial4C2R1.mat", _trial_a(local=False))
        z.writestr("Subject006/D02_Other/Trial1.mat", b"not read")
        z.writestr("Subject010/D01_SepStiffnessIdent/Trial4C1R1.mat", _trial_a(emg_late=0, emg_early=0))
    fake_record(monkeypatch, "vantveld2021a", tmp_path, [ZIP_A])
    return tmp_path


@pytest.fixture
def folder_b(tmp_path, monkeypatch):
    with zipfile.ZipFile(tmp_path / ZIP_B, "w") as z:
        z.writestr("Subject001/E11_StretchCharacteristics/Trial4C1R1.mat", _trial_b())
        z.writestr("Subject001/E11_StretchCharacteristics/Trial4C1R2.mat", _trial_b(is_pert=0.0))
        z.writestr("Subject002/E11_StretchCharacteristics/Trial4C1R1.mat", _trial_b(rows=1))
    fake_record(monkeypatch, "vantveld2021b", tmp_path, [ZIP_B])
    return tmp_path


def test_2021a_signals_are_read_as_the_group_reads_them(folder_a):
    recs = list(load_vantveld2021a(folder_a))
    assert [(r.subject, r.condition) for r in recs] == [("006", "Trial4C1R1"), ("006", "Trial4C2R1"),
                                                         ("010", "Trial4C1R1")]
    r = recs[0]
    assert r.dataset == "vantveld2021a" and r.rate_hz == FS
    assert r.source == f"{ZIP_A}:Subject006/D01_SepStiffnessIdent/Trial4C1R1.mat"
    pos = r.series["position"].values
    assert pos[0] == pytest.approx(-0.0175) and pos.max() == pytest.approx(0.0175)
    assert r.series["position_reference"].values[0] == pytest.approx(-0.0175)
    # the torque less the torque at rest of the trial (local) or of the session
    assert r.series["torque"].values[0] == pytest.approx(-3.0 - 0.035 - (-2.5))
    assert recs[1].series["torque"].values[0] == pytest.approx(-3.0 - 0.035 - (-3.0))
    assert r.series["torque"].unit == "N·m" and r.series["velocity"].unit == "rad/s"
    np.testing.assert_allclose(r.series["position"].times_ms[:2], [0.0, 1000 / FS])
    i = r.info
    assert (i["psp_t_step_s"], i["screen"], i["initial_torque"]) == (0.46, "Intrinsic", -2.5)
    # the ends of the periods, moved by the samples SysID lacks, and K and G as the file has them
    assert i["periods"] == [{"end": 3100, "target_nm": 0.1, "K": 40.0, "G": 5.0},
                            {"end": 7100, "target_nm": -4.9, "K": 80.0, "G": 9.0}]
    assert "emg-SOL" not in r.series


def test_2021a_filters_and_a_missing_zip(folder_a, tmp_path, monkeypatch):
    assert [r.condition for r in load_vantveld2021a(folder_a, subjects=[6], trials=["Trial4C2R1"])] == ["Trial4C2R1"]
    assert [r.subject for r in load_vantveld2021a(folder_a, subjects=["10"])] == ["010"]
    other = tmp_path / "other"
    other.mkdir()
    fake_record(monkeypatch, "vantveld2021a", other, [], absent=(ZIP_A,))
    with pytest.raises(DatasetError, match="missing"):
        list(load_vantveld2021a(other))


def test_2021a_emg_is_brought_to_the_clock_of_the_device(folder_a):
    r, _, whole = load_vantveld2021a(folder_a, emg=True)
    sol = r.series["emg-SOL"]
    # the EMG started 100 samples after the device and stopped 50 before it
    np.testing.assert_allclose(sol.times_ms, (100 + sol.values) / FS * 1000.0)
    assert sol.unit == "µV" and r.info["emg_samples_restored"] == 0
    np.testing.assert_allclose(whole.series["emg-SOL"].times_ms, np.arange(8192) / FS * 1000.0)
    assert set(r.series) >= {"emg-SOL", "emg-TA", "emg-MG", "emg-LG", "emg-sync"}


def test_synchronisation_when_the_emg_started_first_or_ends_high():
    n = 6000
    t = np.arange(n) / FS
    mech = _square(n, 500, 1000)
    # the EMG started 80 samples before the device and stopped 30 samples after it
    full = np.concatenate((np.full(80, -0.0175), mech, np.full(30, -0.0175)))
    times = synchronize_emg(mech, 5.0 + 100.0 * full, t)
    np.testing.assert_allclose(times, (np.arange(full.size) - 80) / FS, atol=1e-9)
    # both end high: the last falling edges set the end
    high = mech.copy()
    high[-300:] = 0.0175
    times = synchronize_emg(high, 100.0 * high[40:], t)
    np.testing.assert_allclose(times, (np.arange(n - 40) + 40) / FS, atol=1e-9)


def test_lost_emg_samples_are_put_back_by_repeating_the_last():
    e = np.zeros((6, 20))
    e[0] = np.arange(20.0)
    e[5] = _sawtooth(20)
    lost = np.delete(e, [7, 8, 9], axis=1)
    back, n = restore_emg_samples(lost)
    assert n == 3 and back.shape == (6, 20)
    np.testing.assert_array_equal(back[0, 6:11], [6, 6, 6, 6, 10])
    np.testing.assert_array_equal(back[5], e[5])
    assert restore_emg_samples(e)[1] == 0


def test_2021b_ramps_from_the_reference_and_from_the_digital_channel(folder_b):
    recs = list(load_vantveld2021b(folder_b, subjects=[1]))
    assert [r.condition for r in recs] == ["Trial4C1R1"]  # R2 has no perturbations
    r = recs[0]
    i = r.info
    np.testing.assert_array_equal(i["ramp_onsets"], [2001, 6001])  # the first sample that moves
    np.testing.assert_array_equal(i["emg_ramp_onsets"], [1003, 5003])
    np.testing.assert_allclose(i["conditions"], [[0.05, 2.5, 175.0], [0.06, 3.0, 140.0]])
    assert (i["torque_target_nm"], i["initial_torque"]) == (-3.0, -1.0)
    assert r.series["torque"].values[0] == pytest.approx(-3.0)
    assert r.series["position"].values[0] == pytest.approx(-0.0175)
    assert r.series["emg-digital"].values.max() == 5.0
    assert "emg-SOL" not in next(load_vantveld2021b(folder_b, subjects=[1], emg=False)).series
    with pytest.raises(DatasetError, match="2 ramps for 1 conditions"):
        list(load_vantveld2021b(folder_b, subjects=[2]))


def test_ramp_onsets_go_back_to_the_last_still_sample():
    v = np.zeros(100)
    v[10:20] = np.linspace(0.0, 1.0, 10)
    v[20:30] = 1.0
    v[60:70] = np.linspace(0.0, 2.0, 10)
    np.testing.assert_array_equal(ramp_onsets(v), [11, 61])
