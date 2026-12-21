"""The decomposition of high-density EMG (issue #116) on mixtures whose sources are known."""

from __future__ import annotations

import numpy as np
import pytest

pytest.importorskip("scipy")

from pyremoto.decomposition import agreement, common_discharges, decompose, rate_of_agreement  # noqa: E402

RATE = 2048.0
#: The reference of a mixture is the onset of each MUAP, which a separation vector can mark up to its
#: 30 samples later, plus the delays of the extension: the lag allowed is wider than the default.
LAG = 40


def mixture(seed: int = 1, channels: int = 16, units: int = 6, seconds: float = 20.0, snr_db: float = 20.0,
            muap: int = 30):
    """Trains of 8 to 14 Hz with a CV of 10% of their intervals, each through a MUAP of its own on each
    channel (two derivatives of Gaussians of random size, width and delay), and white noise."""
    rng = np.random.default_rng(seed)
    n = int(seconds * RATE)
    trains = []
    for _ in range(units):
        isi = RATE / rng.uniform(8, 14)
        s, spikes = rng.uniform(0, isi), []
        while s < n - muap:
            spikes.append(int(s))
            s += isi * (1 + 0.1 * rng.standard_normal())
        trains.append(np.array(spikes))
    emg = np.zeros((channels, n))
    t = np.arange(muap)
    for spikes in trains:
        pulses = np.zeros(n)
        pulses[spikes] = 1.0
        for c in range(channels):
            shape = np.zeros(muap)
            for _ in range(2):
                mu, sd, a = rng.uniform(8, 22), rng.uniform(1.5, 4), rng.normal(0, 1)
                shape += a * -(t - mu) / sd * np.exp(-0.5 * ((t - mu) / sd) ** 2)
            emg[c] += np.convolve(pulses, shape)[:n]
    emg += rng.standard_normal(emg.shape) * np.sqrt((emg ** 2).mean() / 10 ** (snr_db / 10))
    return emg, trains


@pytest.fixture(scope="module")
def known():
    emg, trains = mixture()
    return emg, trains, decompose(emg, RATE, extended_channels=160, iterations=40)


def test_every_source_is_found_once(known):
    emg, trains, d = known
    assert d.extension == 10 and d.window == (0, emg.shape[1])
    assert d.units == len(trains) and d.found > d.units and d.duplicates
    a = agreement(d.discharges, trains, max_lag=LAG)
    assert a.matched(0.9) == len(trains)
    assert (d.sil >= 0.88).all() and np.all(np.abs(d.cov - 0.1) < 0.03)


def test_a_window_is_decomposed_alone_and_its_discharges_counted_from_the_start(known):
    emg, trains, _ = known
    window = (8192, 32768)
    d = decompose(emg, RATE, window=window, extended_channels=160, iterations=40)
    assert d.window == window and all(((t >= window[0]) & (t < window[1])).all() for t in d.discharges)
    assert agreement(d.discharges, trains, window=window, max_lag=LAG).matched(0.9) == len(trains)


def test_the_rate_of_agreement():
    a = np.arange(100, 20000, 200.0)
    assert rate_of_agreement(a, a) == (1.0, 0)
    assert rate_of_agreement(a, a + 12) == (1.0, -12)
    assert rate_of_agreement(a, a + 50)[0] == 0.0  # beyond the lag
    assert rate_of_agreement(a, a + 50, max_lag=60) == (1.0, -50)
    assert rate_of_agreement(a, a[::2])[0] == pytest.approx(0.5)  # 50 common of 100
    assert rate_of_agreement(a, np.array([]))[0] == 0.0
    assert common_discharges(a, np.array([a[3] + 1.0]), max_lag=0) == (1, 0)  # one sample of tolerance


def test_the_agreement_pairs_one_to_one():
    a, b = np.arange(0, 20000, 200.0), np.arange(77, 20000, 333.0)
    r = agreement([b, a, a], [a, b])
    assert r.found == 3 and r.reference == 2 and r.matched() == 2
    assert {(p[0], p[1]) for p in r.pairs} in ({(1, 0), (0, 1)}, {(2, 0), (0, 1)})
    r = agreement([a], [a, b])
    assert r.roa.tolist() == [1.0, 0.0] and r.matched() == 1 and r.median_roa() == 1.0
    r = agreement([a], [a], window=(0, 10000))
    assert r.roa.tolist() == [1.0]


def test_bad_input_is_refused():
    with pytest.raises(ValueError):
        decompose(np.zeros(100), RATE)
    with pytest.raises(ValueError):
        decompose(np.zeros((4, 100)), RATE, window=(50, 200))
