"""The screening of Morris and the indices of Sobol against functions whose answers are known."""

import math

import numpy as np
import pytest

from pyremoto.sensitivity import SEED, morris, morris_design, sobol, sobol_design


def _ishigami(rows, a=7.0, b=0.1):
    x = np.array([[row["x1"], row["x2"], row["x3"]] for row in rows])
    return np.sin(x[:, 0]) + a * np.sin(x[:, 1]) ** 2 + b * x[:, 2] ** 4 * np.sin(x[:, 0])


ISHIGAMI = {"x1": (-math.pi, math.pi), "x2": (-math.pi, math.pi), "x3": (-math.pi, math.pi)}


def test_the_morris_trajectories_move_one_parameter_at_a_time_inside_the_bounds():
    bounds = {"a": (0.0, 1.0), "b": (10.0, 20.0), "c": (-5.0, 5.0)}
    design = morris_design(bounds, trajectories=6, levels=4, seed=3, run_seed=40)
    assert len(design.rows) == 6 * 4
    assert design.unit.min() >= 0 and design.unit.max() <= 1
    for t in range(6):
        block = design.unit[t * 4:(t + 1) * 4]
        moved = np.count_nonzero(np.diff(block, axis=0), axis=1)
        assert list(moved) == [1, 1, 1], "each step of a trajectory changes exactly one parameter"
        changed = sorted(int(np.flatnonzero(step)[0]) for step in np.diff(block, axis=0))
        assert changed == [0, 1, 2], "each parameter moves once per trajectory"
        assert np.allclose(np.abs(np.diff(block, axis=0)).sum(axis=1), 2 / 3)
        assert {row[SEED] for row in design.rows[t * 4:(t + 1) * 4]} == {40 + t}
    for row in design.rows:
        for name, (low, high) in bounds.items():
            assert low <= row[name] <= high


def test_morris_gives_the_slope_of_a_linear_measure_over_the_range_and_no_spread():
    bounds = {"a": (0.0, 2.0), "b": (0.0, 10.0), "c": (5.0, 6.0)}
    design = morris_design(bounds, trajectories=8, seed=1)
    y = [3 * row["a"] - 0.5 * row["b"] + 0 * row["c"] for row in design.rows]
    effects = morris(design, y)
    assert effects["a"].mu == pytest.approx(6.0)
    assert effects["a"].mu_star == pytest.approx(6.0)
    assert effects["b"].mu == pytest.approx(-5.0)
    assert effects["b"].mu_star == pytest.approx(5.0)
    assert effects["c"].mu_star == pytest.approx(0.0, abs=1e-12)
    for index in effects.values():
        assert index.sigma == pytest.approx(0.0, abs=1e-9)
        assert index.n == 8


def test_morris_spreads_the_effects_of_an_interaction_and_skips_missing_measures():
    bounds = {"a": (0.0, 1.0), "b": (0.0, 1.0), "c": (0.0, 1.0)}
    design = morris_design(bounds, trajectories=20, seed=2)
    y = [row["a"] * row["b"] for row in design.rows]
    effects = morris(design, {"product": y})["product"]
    assert effects["a"].sigma > 0.1 and effects["b"].sigma > 0.1
    assert effects["c"].mu_star == 0
    y[0] = math.nan
    first = morris(design, y)
    assert sum(index.n for index in first.values()) == 3 * 20 - 1


def test_sobol_finds_the_indices_of_the_ishigami_function():
    # Analytic values for a = 7, b = 0.1 (Ishigami and Homma, 1990; Saltelli et al., 2008)
    design = sobol_design(ISHIGAMI, 8192, seed=5, seed_factor=False)
    assert len(design.rows) == 8192 * 5
    indices = sobol(design, _ishigami(design.rows), bootstrap=100, seed=6)
    expected = {"x1": (0.3139, 0.5576), "x2": (0.4424, 0.4424), "x3": (0.0, 0.2437)}
    for name, (first, total) in expected.items():
        assert indices[name].first == pytest.approx(first, abs=0.04), name
        assert indices[name].total == pytest.approx(total, abs=0.04), name
        low, high = indices[name].total_ci
        assert low <= indices[name].total <= high
    assert set(indices) == {"x1", "x2", "x3"}


def test_the_seed_as_a_factor_takes_the_share_of_the_noise():
    design = sobol_design({"a": (0.0, 1.0)}, 4096, seed=7, seeds=(1, 10_000))
    assert design.factors == ("a", SEED)
    assert all(1 <= row[SEED] <= 10_000 for row in design.rows)
    noise = np.random.default_rng(0).normal(size=10_001)
    # a uniform on [0, 1] times sqrt(12) has variance 1, as the noise: half and half
    y = [math.sqrt(12) * row["a"] + noise[row[SEED]] for row in design.rows]
    indices = sobol(design, y, bootstrap=0)
    assert indices["a"].total == pytest.approx(0.5, abs=0.07)
    assert indices[SEED].total == pytest.approx(0.5, abs=0.07)
    assert math.isnan(indices["a"].first_ci[0])


def test_the_runs_of_a_sobol_design_differ_only_in_the_swapped_column():
    design = sobol_design({"a": (0.0, 1.0), "b": (2.0, 3.0)}, 16, seed=8, seed_factor=False)
    a, b = design.unit[:16], design.unit[16:32]
    for i in range(2):
        ab = design.unit[(2 + i) * 16:(3 + i) * 16]
        assert np.array_equal(ab[:, i], b[:, i])
        assert np.array_equal(np.delete(ab, i, axis=1), np.delete(a, i, axis=1))
    assert {row[SEED] for row in design.rows} == {1}


def test_what_a_study_cannot_use_is_refused():
    with pytest.raises(ValueError, match="lower to a higher"):
        morris_design({"a": (1.0, 1.0)}, 4)
    with pytest.raises(ValueError, match="even"):
        morris_design({"a": (0.0, 1.0)}, 4, levels=3)
    with pytest.raises(ValueError, match="seed is not a parameter"):
        sobol_design({SEED: (1, 10)}, 8)
    design = morris_design({"a": (0.0, 1.0)}, 4)
    with pytest.raises(ValueError, match="8 runs, and there are 3"):
        morris(design, [1.0, 2.0, 3.0])
    with pytest.raises(ValueError, match="not of Sobol"):
        sobol(design, [0.0] * 8)
