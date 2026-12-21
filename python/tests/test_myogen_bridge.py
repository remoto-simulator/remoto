"""The bridge to MyoGen (issue #133): what of it can be checked without MyoGen, which is AGPL-3.0 and
is not a dependency of pyremoto."""

from __future__ import annotations

import importlib.util
import re
from pathlib import Path
from types import SimpleNamespace

import numpy as np
import pytest

ROOT = Path(__file__).resolve().parents[1]


def _example():
    spec = importlib.util.spec_from_file_location("myogen_hdemg", ROOT / "examples" / "myogen_hdemg.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def test_pyremoto_neither_imports_nor_depends_on_myogen():
    """The license: MyoGen stays outside pyremoto, which only an example imports it from."""
    for path in (ROOT / "src" / "pyremoto").rglob("*.py"):
        assert not re.search(r"^\s*(import|from)\s+myogen\b", path.read_text(encoding="utf-8"), re.M), path
    assert "myogen" not in (ROOT / "pyproject.toml").read_text(encoding="utf-8").lower()


def test_the_stand_in_for_neuron_fails_when_anything_calls_it():
    space: dict = {}
    exec(_example()._STAND_IN, space)
    with pytest.raises(RuntimeError, match="NEURON is not installed"):
        space["h"].Section()
    with pytest.raises(RuntimeError, match="NEURON is not installed"):
        space["load_mechanisms"]("folder")


def test_the_spike_trains_are_binned_at_the_rate_of_the_emg():
    """MyoGen bins each train at its ``sampling_period``: Neo sets it from ``sampling_rate`` (a
    ``sampling_period`` given to Neo is only an annotation, and the period stays 1 s)."""
    pq = pytest.importorskip("quantities")
    pytest.importorskip("neo")
    block = _example().spike_block([[10.0, 500.0, 1999.9, 2000.0], []], 2000.0, 2048.0, ["TA 1", "TA 2"])
    trains = block.segments[0].spiketrains
    assert [t.name for t in trains] == ["TA 1", "TA 2"]
    assert trains[0].units == pq.ms and float(trains[0].t_stop.rescale(pq.ms)) == 2000.0
    assert float(trains[0].sampling_period.rescale(pq.ms)) == pytest.approx(1000.0 / 2048.0)
    assert list(trains[0].magnitude) == [10.0, 500.0, 1999.9] and len(trains[1]) == 0
    bins = float((trains[0].t_stop / trains[0].sampling_period).simplified)
    assert bins == pytest.approx(4096)


def test_the_noise_is_the_ratio_asked_below_each_channel_in_the_window():
    t = np.arange(20480) / 2048.0
    emg = np.vstack([np.sin(2 * np.pi * 100 * t), 5 * np.sin(2 * np.pi * 80 * t)])
    emg[:, :2048] = 0.0
    window = (4096, 18432)
    noisy = _example().add_noise(emg, window, 20.0, seed=3)
    noise = noisy - emg
    snr = 10 * np.log10((emg[:, window[0]:window[1]] ** 2).mean(axis=1) / (noise ** 2).mean(axis=1))
    assert snr == pytest.approx([20.0, 20.0], abs=0.1)
    assert np.array_equal(noisy, _example().add_noise(emg, window, 20.0, seed=3))


def test_the_window_is_where_the_force_is_at_least_0_8_of_its_largest():
    step = 0.05
    times = np.arange(0, 20000 + step / 2, step)
    force = np.interp(times, [0, 1000, 7000, 13000, 19000, 20000], [0, 0, 100, 100, 0, 0])
    run = SimpleNamespace(series=lambda name: SimpleNamespace(times_ms=times, values=force))
    start, stop = _example().plateau_window(run, "TA", 2048.0)
    assert start / 2048.0 == pytest.approx(1 + 0.8 * 6, abs=0.06)
    assert stop / 2048.0 == pytest.approx(19 - 0.8 * 6, abs=0.06)


def test_the_threshold_is_the_force_at_the_first_discharge_on_the_rise_over_the_plateau():
    pytest.importorskip("scipy")
    step = 0.05
    times = np.arange(0, 20000 + step / 2, step)
    force = np.interp(times, [0, 1000, 7000, 13000, 19000, 20000], [0, 0, 60, 60, 0, 0])
    run = SimpleNamespace(series=lambda name: SimpleNamespace(times_ms=times, values=force))
    early = np.arange(2500.0, 17000.0, 80.0)        # first discharge at 15 N, a quarter of the plateau
    late = np.arange(9000.0, 12000.0, 80.0)         # first discharge on the plateau: no threshold
    threshold = _example().thresholds_over_level(run, "TA", [early, late])
    assert threshold[0] == pytest.approx(0.25, abs=0.01)
    assert np.isnan(threshold[1])
