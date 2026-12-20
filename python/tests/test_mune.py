"""The estimates of the number of motor units (issue #127), on scans and contractions made here."""

import itertools

import numpy as np
import pytest

from pyremoto import CmapScan, cmap_scan, incremental_mune, munix, staircase_mune
from pyremoto.scenario import Scenario


def scan_of(sizes, thresholds, intensities, spread=0.0, seed=1) -> CmapScan:
    """A scan whose M wave is the plain sum of the units, each threshold drawn again at each stimulus."""
    rng = np.random.default_rng(seed)
    x = np.asarray(intensities, dtype=float)[:, None]
    drawn = np.asarray(thresholds) * (1 + spread * rng.standard_normal((x.size, len(sizes))))
    return CmapScan(x[:, 0], ((x > drawn) * np.asarray(sizes)).sum(1))


def test_the_largest_m_wave_is_the_mean_of_the_top_of_the_scan():
    scan = CmapScan(np.arange(40.0), np.concatenate([np.zeros(20), np.full(18, 5.0), [4.0, 6.0]]))
    assert scan.maximum == 5.0
    assert CmapScan(scan.intensities[::-1], scan.responses[::-1]).maximum == 5.0
    with pytest.raises(ValueError, match="same length"):
        CmapScan([1, 2], [1, 2, 3])
    with pytest.raises(ValueError, match="finite"):
        CmapScan([1, 2], [1, np.nan])


def test_equal_units_without_fluctuation_are_counted_exactly():
    thresholds = np.linspace(10, 20, 40)
    scan = scan_of(np.full(40, 0.2), thresholds, np.linspace(9, 21, 500))
    estimate = incremental_mune(scan)
    assert (estimate.steps, estimate.units) == (10, pytest.approx(40))
    assert estimate.mean_step == pytest.approx(0.2)
    stairs = staircase_mune(scan, tolerance=1e-9, search="exact")
    assert stairs.units == 40
    assert stairs.levels == pytest.approx(np.arange(41) * 0.2)
    assert stairs.error == pytest.approx(0, abs=1e-12)


def test_the_alternation_raises_the_incremental_estimate():
    rng = np.random.default_rng(3)
    sizes, thresholds = rng.uniform(0.1, 0.3, 80), np.sort(rng.uniform(10, 16, 80))
    intensities = np.linspace(9, 18, 900)
    still = incremental_mune(scan_of(sizes, thresholds, intensities))
    moving = [incremental_mune(scan_of(sizes, thresholds, intensities, 0.0165, seed)).units for seed in range(20)]
    assert np.mean(moving) > 1.2 * still.units


def test_a_short_scan_counts_the_steps_it_has():
    scan = CmapScan([1, 2, 3, 4], [0.0, 0.1, 0.3, 0.3])
    estimate = incremental_mune(scan, maximum=0.9)
    assert (estimate.steps, estimate.mean_step, estimate.units) == (2, pytest.approx(0.15), pytest.approx(6))
    empty = incremental_mune(CmapScan([1, 2], [0.0, 0.0]))
    assert empty.steps == 0 and np.isnan(empty.units)
    with pytest.raises(ValueError, match="1 or more"):
        incremental_mune(scan, steps=0)


def test_the_exact_staircase_is_the_best_of_all_by_brute_force():
    rng = np.random.default_rng(1)
    for _ in range(20):
        y = rng.uniform(0, 1, 9)
        scan = CmapScan(np.arange(9.0), y)
        for tolerance in (0.02, 0.05, 0.1):
            found = staircase_mune(scan, tolerance=tolerance, search="exact")
            ordered = np.sort(y)

            def smallest(units):
                best = np.inf
                for cuts in itertools.combinations(range(1, 9), units):
                    groups = np.split(ordered, cuts)
                    best = min(best, sum(np.abs(g - np.median(g)).sum() for g in groups) / 9)
                return best

            assert found.error == pytest.approx(smallest(found.units))
            assert found.error < tolerance
            assert found.units == 0 or smallest(found.units - 1) >= tolerance
            assert len(found.levels) == found.units + 1
            nearest = np.abs(y[:, None] - found.levels[None, :]).min(1).mean()
            assert nearest == pytest.approx(found.error)
            near = staircase_mune(scan, tolerance=tolerance)
            assert near.error < tolerance and near.units >= found.units
            assert len(near.levels) == near.units + 1
    with pytest.raises(ValueError, match="'local' or 'exact'"):
        staircase_mune(scan, search="best")
    with pytest.raises(ValueError, match="no staircase of 2 steps"):
        staircase_mune(CmapScan(np.arange(9.0), np.arange(9.0)), tolerance=0.01, largest=2)


def test_the_staircase_in_the_simulations_of_chen():
    """The simulation of Chen et al. (2023): sizes exponential from 25 µV on with a scale of 200 µV,
    thresholds 12 ± 1 mA, 500 stimuli, no alternation, noise of 5 µV. Their Table I gives, as the mean
    of five trials, 17.6, 53.0, 105.2 and 149.4 for 20, 50, 100 and 150 units: the local search comes
    near it, and the exact minimum of the same criterion finds about half the units."""
    for units in (20, 50, 100, 150):
        local, exact = [], []
        for seed in range(5):
            rng = np.random.default_rng([units, seed])
            sizes, thresholds = 0.025 + rng.exponential(0.2, units), rng.normal(12, 1, units)
            scan = scan_of(sizes, thresholds, np.linspace(thresholds.min() - 0.01, thresholds.max() + 0.01, 500))
            scan = scan.with_noise(0.005, rng)
            local.append(staircase_mune(scan).units)
            exact.append(staircase_mune(scan, search="exact").units)
        print(units, np.mean(local), np.mean(exact))
        assert 0.75 * units <= np.mean(local) <= 1.0 * units
        assert 0.45 * units <= np.mean(exact) <= 0.6 * units


def biphasic(times, size=1.0, width=10.0):
    return size * np.sin(2 * np.pi * times / width) * ((times >= 0) & (times < width))


def test_the_index_is_the_number_of_units_in_the_ideal_case():
    """Equal potentials that never overlap: ICMUC is the number of units at every force (Li et al., 2012)."""
    step, units = 0.1, 60
    t = np.arange(0, 300, step)
    m_wave = (t, units * biphasic(t - 5))
    contractions = [(t, sum(biphasic(t - 10 * k) for k in range(spikes))) for spikes in (4, 8, 16, 30)]
    index = munix(m_wave, contractions, smallest_area=1, smallest_ratio=0)
    assert index.icmuc == pytest.approx(np.full(4, units), rel=1e-6)
    assert index.munix == pytest.approx(units, rel=1e-6)
    assert index.musix == pytest.approx(2.0, rel=1e-3)
    assert index.accepted.all()


def test_the_index_keeps_the_epochs_that_meet_the_criteria():
    step = 0.5
    t = np.arange(0, 900, step)
    rng = np.random.default_rng(1)
    m_wave = (t[:60], 10 * biphasic(t[:60]))
    contractions = [(t, size * rng.standard_normal(t.size)) for size in (0.01, 0.3, 0.6, 1.2)]
    index = munix(m_wave, contractions)
    assert index.areas.size == 12
    assert not index.accepted[:3].any(), "the weakest contraction is under the 20 mV·ms"
    assert index.accepted[3:].all()
    assert index.fit.slope < 0
    with pytest.raises(ValueError, match="0 of 12 epochs"):
        munix(m_wave, contractions, smallest_area=1e6)
    with pytest.raises(ValueError, match="shorter than the epoch"):
        munix(m_wave, [(t[:10], t[:10])])
    with pytest.raises(ValueError, match="the M wave is zero"):
        munix((t, 0 * t), contractions)


def test_the_scan_asks_for_a_nerve_that_is_on():
    data = {"seed": 1, "durationMs": 50, "legacy": {"tables": {"NERVE": {
        "columns": ["CD_NERVE", "ACTIVE", "PEAK"], "rows": [["PTN", 1, 12], ["CPN", 0, 0]]}}}}
    scenario = Scenario(data)
    with pytest.raises(ValueError, match="the nerve CPN is off"):
        cmap_scan(scenario, "CPN", "emg-bruto-TA", [10, 11])
    with pytest.raises(KeyError, match="no nerve 'XYZ'"):
        cmap_scan(scenario, "XYZ", "emg-bruto-TA", [10, 11])
    with pytest.raises(ValueError, match="two intensities"):
        cmap_scan(scenario, "PTN", "emg-bruto-SOL", [10])
