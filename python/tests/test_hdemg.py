"""The EMG of a grid of electrodes (issue #165): the volume conductor against its closed forms."""

import math

import numpy as np
import pytest

pytest.importorskip("scipy")

from pyremoto.hdemg import (SOURCE_RATE_HZ, STEP_MM, Conductor, Fibres, Grid, fibre_current, grid_emg,  # noqa: E402
                            surface_potential)

STEP = 0.25


def _diff(g, a, b, span_al, span_ac):
    """G at (along, across) a minus G at b, in mm: the constant of the transform cancels."""
    def at(p):
        return g[int(round(p[0] / STEP)) + int(round(span_al / STEP)), int(round(p[1] / STEP)) + int(round(span_ac / STEP))]
    return at(a) - at(b)


def test_with_no_layers_it_is_twice_the_infinite_anisotropic_muscle():
    c = Conductor(across=0.1, along=0.5, fat=0.05, skin=0.1, skin_mm=0.0)
    depth = 4.0
    g = surface_potential(depth, c, 0.0, 0.0, 60.0, 30.0, step_mm=STEP, size=(4096, 2048))

    def exact(p):
        z, x, y = p[0] * 1e-3, p[1] * 1e-3, depth * 1e-3
        return 2 / (4 * math.pi * c.across * math.sqrt(c.along)) / math.sqrt((x * x + y * y) / c.across + z * z / c.along)

    ref = (40.0, 20.0)
    for p in [(0.0, 0.0), (2.0, 0.0), (0.0, 2.0), (5.0, 3.0), (10.0, -4.0)]:
        want = exact(p) - exact(ref)
        assert _diff(g, p, ref, 60.0, 30.0) == pytest.approx(want, rel=0.01)


def test_with_one_conductivity_it_is_the_homogeneous_half_space():
    s = 0.2
    c = Conductor(across=s, along=s, fat=s, skin=s, skin_mm=1.0)
    depth, fat = 3.0, 2.0
    g = surface_potential(depth, c, fat, 0.0, 60.0, 30.0, step_mm=STEP, size=(4096, 2048))
    below = depth + fat + 1.0

    def exact(p):
        r = math.sqrt(p[0] ** 2 + p[1] ** 2 + below ** 2) * 1e-3
        return 2 / (4 * math.pi * s * r)

    ref = (40.0, 20.0)
    for p in [(0.0, 0.0), (3.0, 0.0), (0.0, 3.0), (6.0, 6.0)]:
        assert _diff(g, p, ref, 60.0, 30.0) == pytest.approx(exact(p) - exact(ref), rel=0.01)


def test_the_layers_spread_and_lower_the_potential():
    g0 = surface_potential(3.0, Conductor(skin_mm=0.0), 0.0, 0.0, 40.0, 20.0, step_mm=STEP)
    g1 = surface_potential(3.0, Conductor(skin_mm=1.0), 2.0, 0.0, 40.0, 20.0, step_mm=STEP)
    centre = (int(40 / STEP), int(20 / STEP))
    assert g1[centre] - g1.min() < g0[centre] - g0.min()


def test_the_current_of_a_fibre_sums_to_zero_and_starts_at_the_end_plate():
    z = np.arange(-160, 161) * STEP
    t = np.arange(0, 20, 0.1)
    i = fibre_current(z, t, end_plate_mm=2.0, ends_mm=(-34.0, 35.0), velocity=4.0)
    assert np.abs(i.sum(axis=1)).max() < 1e-9 * np.abs(i).max() * len(z)
    assert np.abs(i[0]).max() == 0.0
    # 5 ms after the discharge the front is 20 mm from the end plate on each side
    k = int(round(5 / 0.1))
    front = z[np.abs(i[k]) > 1e-3 * np.abs(i[k]).max()]
    assert front.min() == pytest.approx(2.0 - 20.0, abs=1.0)
    assert front.max() == pytest.approx(2.0 + 20.0, abs=1.0)


def test_the_grid_has_64_electrodes_4_mm_apart():
    e = Grid().electrodes()
    assert e.shape == (64, 2)
    assert sorted(set(np.round(np.diff(np.unique(e[:, 0])), 6))) == [4.0]
    assert np.unique(e[:, 1]).tolist() == [-8.0, -4.0, 0.0, 4.0, 8.0]


class _Spikes:
    def __init__(self, neurons, trains):
        self.neurons, self.trains = neurons, trains


class _Neuron:
    def __init__(self, index):
        self.index = index


class _Run:
    """A run of one unit of the TA that fires once, 10 mm deep, on the middle line."""

    duration_ms = 40.0

    def __init__(self, depth_mm=10.0, fire_ms=10 * 1000 / 2048, side_mm=0.0):  # on a sample of both rates
        self.depth_mm, self.fire_ms, self.side_mm = depth_mm, fire_ms, side_mm
        self.scenario = {"legacy": {"tables": {"MISCELLANEOUS": {
            "columns": ["PROPERTY", "ID_CONFIGURATION", "DESCRIPTION", "VALUE"],
            "rows": [["thicknessTA", 24, "", 18.0], ["skinLayer", 24, "", 1.5]]}}}}

    def table(self, name):
        assert name == "tabela-unidades-motoras-TA"
        return [{"unidade": "1", "pico_abalo[N]": "1.0", "posicao_y[mm]": str(self.depth_mm),
                 "posicao_z[mm]": str(self.side_mm)}]

    def spikes(self, name):
        assert name == "disparos-TA"
        return _Spikes([_Neuron(1)], [np.array([self.fire_ms])])


def test_the_muap_of_one_fibre_is_its_current_through_the_conductor():
    from scipy.signal import resample_poly

    run = _Run()
    area = math.pi * 9.0 ** 2
    one = Fibres(density_muscle=1 / area, simulated=1, end_plate_spread_mm=0.0, tendon_spread_mm=0.0)
    g = grid_emg(run, "TA", fibres=one, snr_db=None, grid=Grid(rows=3, columns=1, missing=()))
    assert g.fibres.tolist() == [1] and g.velocity.tolist() == [4.0]
    assert [d.tolist() for d in g.discharges] == [[10]]

    # the same fibre, from the current of fibre_current and the potential of surface_potential
    z = np.arange(-80, 81) * STEP_MM
    t = np.arange(int(20 * SOURCE_RATE_HZ / 1000)) * 1000.0 / SOURCE_RATE_HZ
    i = fibre_current(z, t, 0.0, (-one.length_mm / 2, one.length_mm / 2), 4.0, one)
    pot = surface_potential(10.0 - 1.5, Conductor(), 0.5, 1.0, 80.0, 10.0, size=(2048, 256))
    rows = (np.round(g.electrodes[:, 0] / STEP_MM).astype(int)[None, :] - np.round(z / STEP_MM).astype(int)[:, None]) + 160
    want = 1e3 * STEP_MM * 1e-3 * (i @ pot[rows, 20]).T
    want = resample_poly(want, 1, SOURCE_RATE_HZ // 2048, axis=1)
    assert np.abs(g.muaps[0] - want).max() < 0.02 * np.abs(want).max()

    # the discharge puts the MUAP in the EMG at its time
    k = g.discharges[0][0]
    n = g.muaps.shape[2]
    assert np.abs(g.emg[:, k:k + n - 8] - g.muaps[0][:, :n - 8]).max() < 0.02 * np.abs(want).max()


def test_a_deeper_unit_gives_a_smaller_and_wider_muap():
    area = math.pi * 9.0 ** 2
    one = Fibres(density_muscle=1 / area, simulated=1, end_plate_spread_mm=0.0, tendon_spread_mm=0.0)
    grid = Grid(rows=3, columns=1, missing=())
    shallow = grid_emg(_Run(depth_mm=4.0), "TA", fibres=one, snr_db=None, grid=grid)
    deep = grid_emg(_Run(depth_mm=12.0), "TA", fibres=one, snr_db=None, grid=grid)
    assert np.ptp(deep.muaps[0]) < 0.5 * np.ptp(shallow.muaps[0])


def test_the_fibres_beyond_the_edge_of_the_section_count_where_they_are():
    # a unit at the edge of the muscle with a territory 5 mm wide: some of its fibres are beyond 9 + 1 mm, on either side
    many = Fibres(density_muscle=400 / (math.pi * 9.0 ** 2))
    for side in (-8.9, 8.9):
        narrow, wide = (grid_emg(_Run(depth_mm=10.0, side_mm=side), "TA", fibres=many, snr_db=None,
                                 grid=Grid(rows=3, columns=columns, missing=())) for columns in (3, 9))
        # the electrodes of the narrow grid are in the wide one, which reaches farther
        same = [int(np.flatnonzero(np.all(wide.electrodes == e, axis=1))[0]) for e in narrow.electrodes]
        assert np.abs(narrow.muaps[0] - wide.muaps[0][same]).max() < 0.02 * np.abs(narrow.muaps[0]).max()


def test_the_noise_is_set_by_the_snr():
    area = math.pi * 9.0 ** 2
    one = Fibres(density_muscle=1 / area, simulated=1)
    clean = grid_emg(_Run(depth_mm=4.0), "TA", fibres=one, snr_db=None)
    noisy = grid_emg(_Run(depth_mm=4.0), "TA", fibres=one, snr_db=10.0)
    assert noisy.noise_mv == pytest.approx(math.sqrt(np.mean(clean.emg ** 2) / 10), rel=1e-9)
