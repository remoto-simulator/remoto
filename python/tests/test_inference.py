"""The inference of pyremoto.inference against a simulator whose answers are known: a parameter the
measures see, one they see only with another, and one they do not see at all."""

import math

import numpy as np
import pytest

from pyremoto.inference import (Bank, Posterior, Surrogate, add_noise, fit_surrogate, prior_design, recovery)
from pyremoto.sensitivity import SEED

BOUNDS = {"a": (0.0, 1.0), "b": (10.0, 20.0), "c": (-1.0, 1.0)}
NOISE = {"y1": 0.03, "y2": 0.03}


def _simulate(rows):
    """y1 sees a; y2 sees a and b; nothing sees c."""
    return [{"y1": math.exp(1 + row["a"]), "y2": 2 + row["a"] + 0.1 * row["b"], "y3": 5.0} for row in rows]


@pytest.fixture(scope="module")
def surrogate():
    design = prior_design(BOUNDS, 800, seed=1)
    return fit_surrogate(design.rows, _simulate(design.rows), BOUNDS, ["y1", "y2"], epochs=800, seed=2)


def test_the_prior_design_draws_inside_the_bounds_with_a_seed_per_run():
    design = prior_design(BOUNDS, 500, seed=3)
    assert len(design.rows) == 500 and design.unit.shape == (500, 3)
    for row in design.rows:
        for name, (lo, hi) in BOUNDS.items():
            assert lo <= row[name] <= hi
        assert 1 <= row[SEED] <= 1_000_000
    assert prior_design(BOUNDS, 500, seed=3).rows == design.rows
    with pytest.raises(ValueError, match="seed"):
        prior_design({"seed": (1, 2)}, 3)


def test_the_surrogate_learns_the_measures_and_says_how_far_off_it_is(surrogate):
    assert surrogate.n_train == 640 and surrogate.n_held_out == 160
    assert np.all(surrogate.error < 0.01), "about 1% of the measure on the held-out runs"
    test = prior_design(BOUNDS, 50, seed=9).rows
    for predicted, true in zip(surrogate.predict(test), _simulate(test)):
        for k in ("y1", "y2"):
            assert predicted[k] == pytest.approx(true[k], rel=0.03)


def test_the_same_runs_and_seed_give_the_same_surrogate_and_it_survives_a_file(surrogate, tmp_path):
    design = prior_design(BOUNDS, 800, seed=1)
    again = fit_surrogate(design.rows, _simulate(design.rows), BOUNDS, ["y1", "y2"], epochs=800, seed=2)
    assert all(np.array_equal(w, v) for w, v in zip(surrogate.weights, again.weights))
    surrogate.save(tmp_path / "s.npz")
    loaded = Surrogate.load(tmp_path / "s.npz")
    assert loaded.names == surrogate.names and loaded.measures == surrogate.measures
    assert loaded.epoch == surrogate.epoch and loaded.settings == surrogate.settings
    unit = np.random.default_rng(0).random((20, 3))
    assert np.array_equal(loaded.log_unit(unit), surrogate.log_unit(unit))


def test_runs_without_a_positive_measure_are_left_out():
    design = prior_design(BOUNDS, 300, seed=4)
    measured = _simulate(design.rows)
    measured[0]["y1"] = 0.0
    measured[1]["y2"] = float("nan")
    del measured[2]["y1"]
    s = fit_surrogate(design.rows, measured, BOUNDS, ["y1", "y2"], epochs=50, seed=1)
    assert s.settings["left_out"] == 3 and s.n_train + s.n_held_out == 297


def test_the_recovery_is_calibrated_and_tells_what_the_measures_see(surrogate):
    bank = Bank(surrogate, 100_000, seed=5)
    # Over the test draws of the seeds 100 to 109 (noise 1100 to 1109), the mean coverage of a was
    # 0.500, 0.798 and 0.897 at the levels 0.5, 0.8 and 0.9; a single draw strays about 0.01 from it,
    # and that of the seed 11 strayed 0.034 at 0.8, outside the band of 99%: twelve coverages are
    # checked against bands of 99%, so a draw now and then fails even with the exact likelihood.
    truths = prior_design(BOUNDS, 1000, seed=100).rows
    rng = np.random.default_rng(1100)
    observations = [add_noise(m, NOISE, rng) for m in _simulate(truths)]
    result = recovery(bank, truths, observations, NOISE)
    for name, index in result.parameters.items():
        assert index.calibrated, (name, index.coverage, index.band)
    a, b, c = (result.parameters[k] for k in "abc")
    assert a.contraction > 0.9, "y1 alone fixes a"
    assert 0.3 < b.contraction < 0.99, "b only through y2, together with a"
    assert abs(c.contraction) < 0.05, "nothing sees c: its posterior is the prior"
    assert a.error < 0.2 * a.prior_error and c.error == pytest.approx(c.prior_error, rel=0.1)
    assert result.ess_min > 300
    assert len(result.cases) == 1000 and {"a_true", "a_mean", "a_sd", "a_0.9_low", "c_0.5_high"} <= set(result.cases[0])


def test_the_posterior_gives_intervals_and_rows_to_run_again(surrogate):
    bank = Bank(surrogate, 50_000, seed=6)
    truth = {"a": 0.4, "b": 15.0, "c": 0.0}
    posterior = bank.posterior({k: v for k, v in _simulate([truth])[0].items() if k in NOISE}, NOISE)
    lo, hi = posterior.interval(0.9)["a"]
    assert lo < 0.4 < hi and hi - lo < 0.15
    assert posterior.interval(0.9)["c"][1] - posterior.interval(0.9)["c"][0] > 1.6
    rows = posterior.draw(5, seed=1, run_seed=40)
    assert [row[SEED] for row in rows] == [40, 41, 42, 43, 44]
    assert all(set(row) == {"a", "b", "c", SEED} for row in rows)
    assert posterior.draw(5, seed=1, run_seed=40) == rows
    with pytest.raises(ValueError, match="no noise"):
        bank.posterior({"y1": 3.0}, {})
    with pytest.raises(ValueError, match="positive"):
        bank.posterior({"y1": 0.0}, NOISE)
    with pytest.raises(ValueError, match="not a measure"):
        bank.posterior({"y3": 5.0}, {"y3": 0.1})


def test_weighted_quantiles_and_the_effective_sample_size():
    samples = np.array([[0.0], [1.0], [2.0], [3.0]])
    even = Posterior(("x",), samples, np.full(4, 0.25))
    assert even.ess == pytest.approx(4)
    assert even.quantile(0.5)["x"] == pytest.approx(1.5)
    assert even.mean()["x"] == pytest.approx(1.5) and even.sd()["x"] == pytest.approx(math.sqrt(1.25))
    one = Posterior(("x",), samples, np.array([0.0, 0.0, 1.0, 0.0]))
    assert one.ess == pytest.approx(1) and one.interval(0.9)["x"] == (2.0, 2.0)


def test_the_noise_of_an_exam_has_the_coefficient_of_variation_it_is_given():
    rng = np.random.default_rng(1)
    values = np.array([add_noise({"y": 10.0, "z": 1.0}, {"y": 0.2}, rng)["y"] for _ in range(20000)])
    assert np.std(values) / np.mean(values) == pytest.approx(0.2, rel=0.03)
    assert np.median(values) == pytest.approx(10.0, rel=0.01)
    assert add_noise({"y": 10.0, "z": 1.0}, {"y": 0.2}, rng)["z"] == 1.0
