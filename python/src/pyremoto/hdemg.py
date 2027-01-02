"""The EMG of a grid of surface electrodes over a muscle of a run, with the true discharges (issue #165).

The decomposition of :mod:`pyremoto.decomposition` was measured against discharges that a person
edited after another decomposition (MODEL-NOTES.md section 33): agreeing with them is not being right.
In a run the discharges of every motor unit are known, so this module gives the monopolar EMG of a
grid of electrodes over the muscle of a run, made from those discharges, against which the
decomposition can be scored unit by unit ("The EMG of a grid of electrodes" in MODEL-NOTES.md).

It is a tool of pyremoto, not of the engine: it reads the discharges at the end plate of each unit
(``spikes-<muscle>``) and its place in the section of the muscle (``table-motor-units-<muscle>``)
from a finished run, and no scenario or output of the engine changes. The surface EMG of the engine,
one electrode per muscle with a curve of Hermite-Rodriguez per unit (section 21), is not used.

**The volume conductor** is the planar layered one of Farina and Merletti (2001, IEEE Trans Biomed
Eng 48:637-646, doi:10.1109/10.923782): the muscle a half-space, anisotropic, under two isotropic
layers, the subcutaneous tissue and the skin, with the air above. For a point source of current in
the muscle, the potential on the skin is solved in the domain of the spatial frequencies (``kx``
across the fibres, ``kz`` along them): in each layer the potential is a sum of ``exp(+-k y)``, with
``k = sqrt(kx^2 + kz^2)`` in the isotropic layers and ``k_m = sqrt(kx^2 + (s_along / s_across)
kz^2)`` in the muscle, and the potential and the normal current are continuous at each interface,
with no current through the skin into the air. That gives::

    Phi(kx, kz) = I exp(-k_m d) / (P (s_across k_m + J / P))
    P = cosh(k t_s) cosh(k t_f) + (s_s / s_f) sinh(k t_s) sinh(k t_f)
    J = s_f k cosh(k t_s) sinh(k t_f) + s_s k sinh(k t_s) cosh(k t_f)

for a source at a depth ``d`` below the surface of the muscle, ``t_s``, ``s_s`` and ``t_f``, ``s_f``
the thicknesses and the conductivities of the skin and of the subcutaneous layer. With no layers it
is twice the potential of the source in the infinite muscle, as the image in the surface gives
(``tests/test_hdemg.py`` checks both limits). A circular electrode averages the potential over its
area: the transfer is multiplied by ``2 J1(k r) / (k r)``. The inverse transform is taken once per
depth, on a grid of 0.5 mm, the step of the sources along the fibres and of their depths and sides.

**The source** is that of the same authors (Farina et al. 2008, J Neurophysiol 100:1223-1233,
doi:10.1152/jn.90219.2008, after Farina et al. 2004): the intracellular action potential of
Rosenfalck (1969), ``V(s) = 96 s^3 exp(-s)`` mV with ``s`` in mm behind the front, starts at the end
plate and runs to the two tendons at the conduction velocity, ``Vm(z, t) = V(v t - |z - z_ep|)``
between the ends of the fibre and zero beyond them; the membrane current per unit length is
``sigma_i pi a^2`` times the second derivative of ``Vm`` along the fibre (Halatsis et al. 2026,
arXiv:2609.17216, section 3.5: ``sigma_i`` 1 S/m and ``a`` 50 um, a scale), so that it starts at
the end plate and stops at the tendons, and sums to zero along the fibre.

**The values** (:class:`Conductor` and :class:`Fibres`) are those of the simulations of Farina et
al. (2008, Table 1) where the run does not set them:

- the conductivities: the muscle 0.1 S/m across the fibres and 0.5 along them, the subcutaneous
  tissue 0.05, the skin 0.1; the skin 1 mm thick;
- the fibres of a unit spread at 20 per mm^2 in a circular territory (after Armstrong et al. 1988),
  200 per mm^2 in the muscle; the end plates and the ends at the tendons spread over 5 mm each;
- the conduction velocity 4.0 +- 0.35 m/s, from 3.2 to 5.0 m/s, the slowest the smallest unit.

The run gives the rest: the place of each unit in the section of the muscle (depth and side, as the
engine draws it, section 21); the depth of the muscle below the skin, the ``skinLayer`` of the
configuration, whose part below the skin is the subcutaneous layer here; and the number of fibres
of each unit: those of a circular section as wide as the ``thickness<muscle>`` of the
configuration, shared in proportion to the twitch of the unit, as Fuglevand et al. (1993) make the
number of fibres follow the force. The fibres of a unit lie in its territory below the surface of
the muscle; the conductor below that surface is the muscle, without a deep boundary. The length of the fibres is that of the tibialis anterior of Ward et al. (2009, Clin
Orthop Relat Res 467:1074, Table 3), 68.3 mm, with the end plates in the middle. Each unit is
simulated by at most ``Fibres.simulated`` fibres drawn in its territory, each weighing the share of
the unit it stands for; a unit with fewer fibres has all of them.

**The grid** defaults to 13 rows along the fibres and 5 columns, 4 mm apart, 64 electrodes of 1 mm
(the corner of the first row has none), as the grids of Avrillon et al. (2024), centred over the
middle of the muscle and 10 mm from the end plates along the fibres, so that they lie under it.
Noise is white and Gaussian, independent between electrodes, at ``snr_db`` below the mean power of
the EMG of the electrodes.

Needs SciPy (``pip install "pyremoto[analysis]"``).
"""

from __future__ import annotations

import math
from dataclasses import dataclass, field
from typing import TYPE_CHECKING, Sequence

import numpy as np

if TYPE_CHECKING:  # pragma: no cover
    from .run import Run

__all__ = ["Grid", "Conductor", "Fibres", "GridEMG", "grid_emg", "surface_potential", "fibre_current"]

STEP_MM = 0.5           # the grid of the inverse transform and of the fibres
SOURCE_RATE_HZ = 10240  # the rate at which the MUAPs and the EMG are made, before the decimation
ROSENFALCK_MV = 96.0


@dataclass(frozen=True)
class Grid:
    """A grid of electrodes on the skin: rows along the fibres, columns across them (mm)."""

    rows: int = 13
    columns: int = 5
    spacing_mm: float = 4.0
    diameter_mm: float = 1.0
    along_mm: float = 10.0
    """The centre of the grid along the fibres, from the middle of the end plates."""
    across_mm: float = 0.0
    """The centre of the grid across the fibres, from the middle of the muscle."""
    missing: tuple[tuple[int, int], ...] = ((0, 0),)
    """The (row, column) with no electrode: the corner of a grid of 13 by 5 with 64 electrodes."""

    def electrodes(self) -> np.ndarray:
        """The (along, across) of each electrode in mm, row by row, without the missing ones."""
        out = []
        for r in range(self.rows):
            for c in range(self.columns):
                if (r, c) in self.missing:
                    continue
                out.append((self.along_mm + (r - (self.rows - 1) / 2) * self.spacing_mm,
                            self.across_mm + (c - (self.columns - 1) / 2) * self.spacing_mm))
        return np.array(out, dtype=float)


@dataclass(frozen=True)
class Conductor:
    """The layered volume conductor: conductivities in S/m and thicknesses in mm."""

    across: float = 0.1
    along: float = 0.5
    fat: float = 0.05
    skin: float = 0.1
    skin_mm: float = 1.0
    fat_mm: float | None = None
    """None: the ``skinLayer`` of the run less the skin."""


@dataclass(frozen=True)
class Fibres:
    """The fibres of the units: geometry, velocity and how many are simulated."""

    density_muscle: float = 200.0
    """Fibres per mm^2 of the section of the muscle."""
    density_unit: float = 20.0
    """Fibres per mm^2 of the territory of a unit."""
    length_mm: float = 68.3
    end_plate_spread_mm: float = 5.0
    tendon_spread_mm: float = 5.0
    velocity: float = 4.0
    velocity_sd: float = 0.35
    velocity_range: tuple[float, float] = (3.2, 5.0)
    radius_um: float = 50.0
    sigma_inside: float = 1.0
    simulated: int = 30


@dataclass
class GridEMG:
    """The EMG of a grid made from the discharges of a run.

    ``emg`` is electrodes x samples in mV at ``rate_hz``, from ``from_ms`` of the run;
    ``discharges`` the samples of the discharges of each unit at its end plate in the same count,
    ``units`` the number of each unit in the run (the order of :attr:`discharges` and of
    :attr:`muaps`, electrodes x samples of 20 ms from the discharge, mV), ``electrodes`` their
    (along, across) in mm.
    """

    emg: np.ndarray
    rate_hz: float
    from_ms: float
    electrodes: np.ndarray
    units: list[int]
    discharges: list[np.ndarray]
    muaps: np.ndarray
    fibres: np.ndarray
    velocity: np.ndarray
    depth_mm: np.ndarray
    across_mm: np.ndarray
    noise_mv: float
    settings: dict = field(default_factory=dict)

    def active(self, minimum: int = 1) -> list[int]:
        """The indexes (into :attr:`units`) of the units with at least ``minimum`` discharges."""
        return [i for i, d in enumerate(self.discharges) if len(d) >= minimum]


class _Transfer:
    """The transfer of the volume conductor on one grid of spatial frequencies, for every depth."""

    def __init__(self, conductor: Conductor, fat_mm: float, electrode_mm: float, along_mm: float,
                 across_mm: float, step_mm: float, size: tuple[int, int]):
        from scipy.special import j1

        n_al, n_ac = size
        h = step_mm * 1e-3
        kz = 2 * np.pi * np.fft.fftfreq(n_al, d=h)[:, None]
        kx = 2 * np.pi * np.fft.rfftfreq(n_ac, d=h)[None, :]
        k = np.sqrt(kx ** 2 + kz ** 2)
        self.km = np.sqrt(kx ** 2 + (conductor.along / conductor.across) * kz ** 2)
        ts, tf = conductor.skin_mm * 1e-3, fat_mm * 1e-3
        p = np.cosh(k * ts) * np.cosh(k * tf) + (conductor.skin / conductor.fat) * np.sinh(k * ts) * np.sinh(k * tf)
        j = conductor.fat * k * np.cosh(k * ts) * np.sinh(k * tf) + conductor.skin * k * np.sinh(k * ts) * np.cosh(k * tf)
        den = p * conductor.across * self.km + j
        with np.errstate(divide="ignore", invalid="ignore"):
            base = 1.0 / den
        base[0, 0] = 0.0  # the mean: a constant, which a source with no net current cancels
        if electrode_mm > 0:
            kr = k * electrode_mm * 1e-3 / 2
            with np.errstate(divide="ignore", invalid="ignore"):
                base = base * np.where(kr > 0, 2 * j1(kr) / kr, 1.0)
        self.base = base
        self.size = size
        self.h = h
        na, nc = int(round(along_mm / step_mm)), int(round(across_mm / step_mm))
        self.rows = np.r_[n_al - na:n_al, 0:na + 1]
        self.cols = np.r_[n_ac - nc:n_ac, 0:nc + 1]

    def at(self, depth_mm: float) -> np.ndarray:
        from scipy.fft import irfft2

        phi = self.base * np.exp(-self.km * depth_mm * 1e-3)
        g = irfft2(phi, s=self.size) / (self.h * self.h)
        return g[np.ix_(self.rows, self.cols)]


def surface_potential(depth_mm: float, conductor: Conductor, fat_mm: float, electrode_mm: float,
                      along_mm: float, across_mm: float, step_mm: float = STEP_MM,
                      size: tuple[int, int] = (2048, 1024)) -> np.ndarray:
    """The potential on the skin (V) of a point source of 1 A in the muscle.

    The source is ``depth_mm`` below the surface of the muscle; the result is on the grid of
    ``step_mm`` from ``-along_mm`` to ``along_mm`` along the fibres (rows) and from ``-across_mm``
    to ``across_mm`` across them (columns), averaged over a circular electrode of diameter
    ``electrode_mm`` (0: a point). ``size`` is the grid of the transform (along, across), whose
    span must be several times the result's.
    """
    return _Transfer(conductor, fat_mm, electrode_mm, along_mm, across_mm, step_mm, size).at(depth_mm)


def fibre_current(z_mm: np.ndarray, t_ms: np.ndarray, end_plate_mm: float, ends_mm: tuple[float, float],
                  velocity: float, fibres: Fibres = Fibres()) -> np.ndarray:
    """The membrane current per unit length of one fibre (A/m), times x places along it.

    ``z_mm`` is an even grid along the fibre that reaches beyond both ends, ``t_ms`` the times from
    the discharge at the end plate, ``velocity`` in m/s.
    """
    s = velocity * t_ms[:, None] - np.abs(z_mm[None, :] - end_plate_mm)   # mm behind the front
    s = np.clip(s, 0.0, None)
    vm = ROSENFALCK_MV * 1e-3 * s ** 3 * np.exp(-s)                          # V
    inside = (z_mm >= ends_mm[0]) & (z_mm <= ends_mm[1])
    vm = vm * inside[None, :]
    h = (z_mm[1] - z_mm[0]) * 1e-3
    d2 = np.zeros_like(vm)
    d2[:, 1:-1] = (vm[:, 2:] - 2 * vm[:, 1:-1] + vm[:, :-2]) / (h * h)
    a = fibres.radius_um * 1e-6
    return fibres.sigma_inside * math.pi * a * a * d2


def _table(run: "Run", muscle: str) -> list[dict[str, str]]:
    return run.table(f"tabela-unidades-motoras-{muscle}")


def _miscellaneous(run: "Run", name: str) -> float:
    t = run.scenario["legacy"]["tables"]["MISCELLANEOUS"]
    cols = {c: i for i, c in enumerate(t["columns"])}
    for r in t["rows"]:
        if r[cols["PROPERTY"]] == name:
            return float(r[cols["VALUE"]])
    raise KeyError(f"MISCELLANEOUS {name} is not in the scenario of the run")


def _velocities(sizes: np.ndarray, fibres: Fibres) -> np.ndarray:
    """The velocities in the order of the sizes: the normal quantiles, clipped, the slowest the smallest."""
    from scipy.stats import norm

    n = len(sizes)
    q = norm.ppf((np.arange(n) + 0.5) / n)
    v = np.clip(fibres.velocity + fibres.velocity_sd * q, *fibres.velocity_range)
    out = np.empty(n)
    out[np.argsort(sizes, kind="stable")] = v
    return out


def grid_emg(run: "Run", muscle: str = "TA", *, grid: Grid = Grid(), conductor: Conductor = Conductor(),
             fibres: Fibres = Fibres(), from_ms: float = 0.0, to_ms: float | None = None,
             rate_hz: float = 2048.0, snr_db: float | None = 20.0, seed: int = 1) -> GridEMG:
    """The monopolar EMG of a grid of electrodes over a muscle of a run, with its true discharges.

    ``from_ms`` and ``to_ms`` choose the part of the run (``to_ms`` None: to its end); the
    discharges are those whose MUAP starts in it. ``seed`` draws the fibres of each unit in its
    territory, their end plates and ends, and the noise (``snr_db`` None: no noise); the geometry
    of the units and their discharges are the run's. ``rate_hz`` must divide 10240 Hz.
    """
    from scipy.signal import resample_poly

    if SOURCE_RATE_HZ % rate_hz:
        raise ValueError(f"rate_hz must divide {SOURCE_RATE_HZ} Hz: {rate_hz}")
    down = int(SOURCE_RATE_HZ // rate_hz)
    rng = np.random.default_rng(seed)

    rows = _table(run, muscle)
    unit_no = np.array([int(r["unidade"]) for r in rows])
    order = np.argsort(unit_no, kind="stable")
    rows = [rows[i] for i in order]
    unit_no = unit_no[order]
    twitch = np.array([float(r["pico_abalo[N]"]) for r in rows])
    depth = np.array([float(r["posicao_y[mm]"]) for r in rows])
    across = np.array([float(r["posicao_z[mm]"]) for r in rows])

    thickness = _miscellaneous(run, f"thickness{muscle}")
    skin_layer = _miscellaneous(run, "skinLayer")
    fat_mm = conductor.fat_mm if conductor.fat_mm is not None else skin_layer - conductor.skin_mm
    if fat_mm < 0:
        raise ValueError(f"the skin ({conductor.skin_mm} mm) is thicker than the skinLayer of the run ({skin_layer} mm)")
    top = skin_layer                       # depth of the surface of the muscle below the skin
    radius = thickness / 2                 # the section whose fibres are shared: a circle

    area = math.pi * radius ** 2
    total = fibres.density_muscle * area
    n_fibres = np.maximum(1, np.round(total * twitch / twitch.sum())).astype(int)
    velocity = _velocities(n_fibres.astype(float), fibres)

    # the fibres of each unit: drawn in its territory, below the surface of the muscle
    t_radius = np.sqrt(n_fibres / (math.pi * fibres.density_unit))
    drawn: list[tuple[np.ndarray, np.ndarray, float]] = []
    for u in range(len(rows)):
        m = int(min(n_fibres[u], fibres.simulated))
        xs, ys = [], []
        while len(xs) < m:
            rr = t_radius[u] * np.sqrt(rng.random(4 * m))
            th = 2 * math.pi * rng.random(4 * m)
            x = across[u] + rr * np.cos(th)
            y = depth[u] + rr * np.sin(th)
            ok = y >= top
            xs.extend(x[ok].tolist())
            ys.extend(y[ok].tolist())
        drawn.append((np.array(xs[:m]), np.array(ys[:m]), n_fibres[u] / m))

    electrodes = grid.electrodes()
    span_al = fibres.length_mm / 2 + fibres.tendon_spread_mm / 2 + 1.0
    z = np.arange(-math.ceil(span_al / STEP_MM), math.ceil(span_al / STEP_MM) + 1) * STEP_MM
    reach_al = np.max(np.abs(electrodes[:, 0])) + span_al + 1.0
    # the fibres of a unit at the edge of the section lie beyond it, in a wide pool by more than the 1 mm that is left
    widest = max(float(np.abs(xs).max()) for xs, _, _ in drawn)
    reach_ac = np.max(np.abs(electrodes[:, 1])) + (radius if widest <= radius + 1.0 else widest) + 1.0
    n_al = 1 << int(math.ceil(math.log2(4 * reach_al / STEP_MM)))
    n_ac = 1 << int(math.ceil(math.log2(4 * reach_ac / STEP_MM)))
    na, nc = int(round(reach_al / STEP_MM)), int(round(reach_ac / STEP_MM))

    transfer = _Transfer(conductor, fat_mm, grid.diameter_mm, na * STEP_MM, nc * STEP_MM, STEP_MM, (n_al, n_ac))
    green: dict[int, np.ndarray] = {}

    def potential(level: int) -> np.ndarray:
        if level not in green:
            green[level] = transfer.at(level * STEP_MM)
        return green[level]

    duration_ms = 20.0
    t = np.arange(int(round(duration_ms * SOURCE_RATE_HZ / 1000))) * 1000.0 / SOURCE_RATE_HZ
    e_al = np.round(electrodes[:, 0] / STEP_MM).astype(int)
    e_ac = np.round(electrodes[:, 1] / STEP_MM).astype(int)
    z_idx = np.round(z / STEP_MM).astype(int)
    h = STEP_MM * 1e-3
    scale = fibres.sigma_inside * math.pi * (fibres.radius_um * 1e-6) ** 2 / (h * h) * h  # A per V of a step
    reach = np.arange(len(z) + 2 * int(math.ceil(fibres.end_plate_spread_mm / STEP_MM)) + 2)
    muaps_fast = np.zeros((len(rows), len(electrodes), len(t)))
    for u, (xs, ys, weight) in enumerate(drawn):
        # the potential of action of the unit, at each time and each distance from the end plate
        sv = np.clip(velocity[u] * t[:, None] - reach[None, :] * STEP_MM, 0.0, None)
        table = ROSENFALCK_MV * 1e-3 * sv ** 3 * np.exp(-sv)
        for x, y in zip(xs, ys):
            ep = int(round(fibres.end_plate_spread_mm * (rng.random() - 0.5) / STEP_MM))
            lo = (-fibres.length_mm / 2 + fibres.tendon_spread_mm * (rng.random() - 0.5)) / STEP_MM
            hi = (fibres.length_mm / 2 + fibres.tendon_spread_mm * (rng.random() - 0.5)) / STEP_MM
            vm = table[:, np.abs(z_idx - ep)] * ((z_idx >= lo) & (z_idx <= hi))[None, :]
            i_m = np.zeros_like(vm)
            i_m[:, 1:-1] = vm[:, 2:] - 2 * vm[:, 1:-1] + vm[:, :-2]
            level = int(round((y - top) / STEP_MM))
            g = potential(max(level, 0))
            col = int(round(x / STEP_MM))
            gz = g[(e_al[None, :] - z_idx[:, None]) + na, (e_ac - col) + nc]   # z x electrodes
            muaps_fast[u] += (weight * scale) * (i_m @ gz).T
    muaps_fast *= 1e3  # mV

    trains = run.spikes(f"disparos-{muscle}")
    by_unit = {n.index: tr for n, tr in zip(trains.neurons, trains.trains)}
    end = to_ms if to_ms is not None else run.duration_ms
    n_fast = int(round((end - from_ms) * SOURCE_RATE_HZ / 1000))
    emg = np.zeros((len(electrodes), n_fast + len(t)))
    discharges = []
    for u, no in enumerate(unit_no):
        tr = np.asarray(by_unit.get(int(no), []), dtype=float)
        tr = tr[(tr >= from_ms) & (tr < end)]
        idx = np.round((tr - from_ms) * SOURCE_RATE_HZ / 1000).astype(int)
        for i in idx:
            emg[:, i:i + len(t)] += muaps_fast[u]
        discharges.append(np.round((tr - from_ms) * rate_hz / 1000).astype(int))
    emg = resample_poly(emg[:, :n_fast], 1, down, axis=1)
    muaps = resample_poly(muaps_fast, 1, down, axis=2)

    noise = 0.0
    if snr_db is not None:
        power = float(np.mean(emg ** 2))
        noise = math.sqrt(power / 10 ** (snr_db / 10)) if power > 0 else 0.0
        emg = emg + noise * rng.standard_normal(emg.shape)

    settings = {"grid": grid, "conductor": conductor, "fibres": fibres, "fat_mm": fat_mm, "seed": seed,
                "snr_db": snr_db, "muscle": muscle, "thickness_mm": thickness, "skin_layer_mm": skin_layer}
    return GridEMG(emg=emg, rate_hz=rate_hz, from_ms=from_ms, electrodes=electrodes, units=unit_no.tolist(),
                   discharges=discharges, muaps=muaps, fibres=n_fibres, velocity=velocity, depth_mm=depth,
                   across_mm=across, noise_mv=noise, settings=settings)
