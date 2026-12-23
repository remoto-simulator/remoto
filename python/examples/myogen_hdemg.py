"""High-density surface EMG of a ReMoto run, simulated by MyoGen, and its decomposition against the
discharges that made it (issue #133; section 34 of ``MODEL-NOTES.md``).

**MyoGen and its license.** MyoGen (Sîmpetru, Molinari and others; https://github.com/NsquaredLab/MyoGen,
version 0.13.0 on PyPI) simulates the surface EMG of a muscle as a cylinder of layers (bone, muscle,
fat and skin; the volume conductor of Farina, Mesin, Martina and Merletti, 2004), its fibres given to
motor units by territories that grow with the threshold of each unit. It is licensed AGPL-3.0-or-later;
ReMoto and pyremoto are MIT. So no file of MyoGen is in this repository, and pyremoto neither imports it
nor lists it among its dependencies: this file imports it when it runs, in an environment where it was
installed apart, and anyone who distributes the two together distributes a work under the AGPL. The
equations of the continuous membrane of the motoneuron came from two mechanisms of MyoGen, whose use
the NER Lab authorized (issue #11; section 43 of ``MODEL-NOTES.md``).

**The interface.** MyoGen takes spike trains from outside: ``SurfaceEMG.simulate_surface_emg`` reads a
``neo.Block`` with one ``Segment`` per pool and one ``SpikeTrain`` per motor unit, in the order of the
thresholds given to ``Muscle``; it bins each train at its ``sampling_period`` and convolves it with the
motor unit action potential (MUAP) of the unit at each electrode, centred on the discharge, the MUAPs
computed first by ``simulate_muaps``. Neo sets the period from ``sampling_rate`` (a ``sampling_period``
given to it is only an annotation, and the period stays 1 s), so the trains here are in ms with the
rate of the EMG (``spike_block``). The MUAPs are computed by MyoGen's ``ExecutionPolicy`` route, which
prepares the volume conductor once for all the fibres: about 0.06 s per fibre here, against seconds per
fibre by the default route. Its package imports NEURON when it loads, although the surface EMG does
not use NEURON; where NEURON is not installed (on Windows it has an installer of its own) this file puts
a stand-in module on the path that fails if anything calls it.

**The bridge.** A run of A11 (``scenarios/legacy-trapezoid-ta.json``, the tibialis anterior in a
trapezoid of 30% MVC) gives:

- the discharges of each motoneuron at its terminal (``disparos-TA``), the spike trains of the Block;
- the peak of the twitch of each unit (``pico_abalo`` of ``tabela-unidades-motoras-TA``), its threshold
  in MyoGen over the largest: so the territory of a unit, and the number of its fibres, grow with its
  force (the largest unit takes ``--max-territory`` of the area of the muscle, MyoGen's default).

The muscle is a cylinder of the cross-sectional area and the fibre length of the tibialis anterior
(the physiological cross-sectional area, 10.9 cm², and the fibre length, 6.83 cm, of Ward, Eng,
Smallwood and Lieber, 2009, Clin Orthop Relat Res 467:1074, table 3): a radius of 18.6 mm, and a length
of 68.3 mm, which is also the mean length of its fibres. The rest (fat 0.3 mm, skin 1.29 mm,
conductivities, a conduction velocity of 4.2 m/s) is MyoGen's default, set for the first dorsal
interosseous; each is an option here. The grid is one of the four over the tibialis anterior in the
files of Avrillon et al. (2024; ``datasets/avrillon2024.md``): 13 by 5 electrodes 4 mm apart
(``GR04MM1305`` in the files), rows along the fibres, centred on the middle of the fibres, monopolar,
sampled at 2048 Hz, with one corner left out (64 electrodes). The radius of an electrode, 0.5 mm, is
this file's choice.

**The fibres.** MyoGen computes the potential of each fibre of a unit apart, and a tibialis anterior at
its density of 350 fibres per mm² has 380,000. ``--fibre-density`` draws fewer, 35 per mm² by default (a
tenth), and the EMG is then multiplied by 350 over it: each fibre drawn stands for that many, and the
MUAP of a unit is the sum over a sample of its territory. Only the units that discharge in the window get
their MUAPs computed; the others add nothing to the EMG. With 35 per mm², a run of A11 takes about 15
minutes, most of it the MUAPs; ``--cache`` keeps the MUAP of each unit on disk, so that a run stopped
(MyoGen stops when the memory runs short) goes on where it was.

**The decomposition.** White Gaussian noise ``--snr-db`` below the EMG of each channel in the window is
added, and ``pyremoto.decomposition.decompose`` takes the grid apart, with its defaults, in the window
where the force of the muscle, averaged over 100 ms, is at least 0.8 of its largest value (that of
``hdemg_decomposition.py`` on the people). The units found are paired with the true trains, those of the
units that discharge twice or more in the window, by ``agreement``, and a pair is a match from a rate of
agreement (RoA) of 0.3. The recruitment threshold of each unit, over the level, is read from the force of
the muscle as section 15 reads the thresholds of A11 (``thresholds_over_level``), to see which units a
decomposition finds.

    python python/examples/myogen_hdemg.py --run results/a11 --out results/myogen-a11

``results/a11`` is a run of A11 (``java -jar remoto-cli/target/remoto-cli.jar run
scenarios/legacy-trapezoid-ta.json -o results/a11``).
It writes ``units.csv``, one line per unit that discharges in the window (its type, twitch, fibres,
the distance of the centre of its territory from the middle of the grid, the peak-to-peak of its MUAP,
its recruitment threshold over the level, its discharges, and the RoA and lag of its pair),
``summary.json`` with the settings and the totals (the medians of the units found, of those not found
and of all), and with ``--save-emg`` the EMG, the true discharges and the window in ``emg.npz``.

Needs, besides pyremoto with ``analysis`` and ``neo``: ``pip install myogen==0.13.0`` (on Windows
without a C compiler, its dependencies and its source on the path, since its wheels are for Linux and
macOS only).
"""

from __future__ import annotations

import argparse
import csv
import importlib.util
import json
import math
import sys
import tempfile
import time
from pathlib import Path

import numpy as np

from pyremoto import Run
from pyremoto.decomposition import DEFAULTS, agreement, decompose

#: The density of fibres of MyoGen's muscle (fibres per mm²), its default; the EMG is scaled to it.
FULL_DENSITY = 350.0
#: The tibialis anterior: physiological cross-sectional area (mm²) and fibre length (mm), Ward et al.
#: (2009), table 3.
TA_AREA_MM2 = 1090.0
TA_FIBRE_MM = 68.3
MATCH = 0.3

_STAND_IN = '''"""A stand-in for NEURON, put on the path by myogen_hdemg.py where NEURON is not installed:
MyoGen imports it when it loads, and its surface EMG does not use it."""


class _NoNeuron:
    def __getattr__(self, name):
        raise RuntimeError("NEURON is not installed")

    def __call__(self, *args, **kwargs):
        raise RuntimeError("NEURON is not installed")


h = _NoNeuron()
load_mechanisms = _NoNeuron()
'''


def import_myogen():
    """MyoGen, with a stand-in for NEURON on the path when NEURON is not installed (the module
    docstring says why). The stand-in is a file, so that the processes MyoGen starts find it too."""
    if importlib.util.find_spec("neuron") is None:
        folder = Path(tempfile.gettempdir()) / "pyremoto-myogen-without-neuron"
        (folder / "neuron").mkdir(parents=True, exist_ok=True)
        (folder / "neuron" / "__init__.py").write_text(_STAND_IN, encoding="utf-8")
        sys.path.append(str(folder))
    import myogen
    from myogen import simulator
    from myogen.utils.neo import signal_to_grid
    return myogen, simulator, signal_to_grid


def plateau_window(run: Run, muscle: str, rate_hz: float, share: float = 0.8) -> tuple[int, int]:
    """The samples ``[start, stop)`` at ``rate_hz`` where the force of ``muscle``, averaged over
    100 ms, is at least ``share`` of its largest value."""
    s = run.series(f"forca-{muscle}")
    step = float(np.median(np.diff(s.times_ms)))
    n = max(1, int(round(100.0 / step)))
    smooth = np.convolve(s.values, np.ones(n) / n, mode="same")
    above = np.flatnonzero(smooth >= share * smooth.max())
    t0, t1 = s.times_ms[above[0]], s.times_ms[above[-1]]
    return int(math.ceil(t0 * rate_hz / 1000.0)), int(math.floor(t1 * rate_hz / 1000.0)) + 1


def thresholds_over_level(run: Run, muscle: str, trains_ms) -> np.ndarray:
    """The recruitment threshold of each unit over the level of the contraction: the force of the
    muscle, low-passed at 10 Hz, at its first discharge on the rise (``pyremoto.recruitment``, with an
    interval over 250 ms a pause), over the mean of that force on the plateau, the phases from
    ``trapezoid_phases`` of the same force; ``nan`` for a unit that first fires on the plateau. Section
    15 of ``MODEL-NOTES.md`` reads the thresholds of A11 the same way, from the torque."""
    from pyremoto import recruitment, trapezoid_phases
    from pyremoto.analysis import lowpass

    s = run.series(f"forca-{muscle}")
    force = lowpass(s.values, 10.0, step_ms=float(np.median(np.diff(s.times_ms))))
    phases = trapezoid_phases((s.times_ms, force))
    r = recruitment(list(trains_ms), (s.times_ms, force), phases, max_isi_ms=250.0)
    level = force[(s.times_ms > phases.plateau[0]) & (s.times_ms <= phases.plateau[1])].mean()
    return np.asarray(r.recruitment, dtype=float) / level


def units_of(run: Run, muscle: str) -> list[dict]:
    """The motor units of ``muscle`` in the order of the spike file: number, type and twitch (N)."""
    rows = run.table(f"tabela-unidades-motoras-{muscle}")
    out = [{"unit": int(r["unidade"]), "type": r["tipo"], "twitch_n": float(r["pico_abalo[N]"])} for r in rows]
    return sorted(out, key=lambda u: u["unit"])


def spike_block(trains_ms, duration_ms: float, rate_hz: float, names, *, name: str = ""):
    """The spike trains as MyoGen reads them: a ``neo.Block`` with one ``Segment`` (one pool) and one
    ``SpikeTrain`` per unit, in ms, whose sampling period, ``1 / sampling_rate``, is the bin of MyoGen
    (Neo takes the rate, not the period: a ``sampling_period`` given to it is only an annotation, and
    the period stays 1 s)."""
    import neo
    import quantities as pq

    pool = neo.Segment(name="Pool_0")
    for t, label in zip(trains_ms, names):
        t = np.asarray(t, dtype=float)
        pool.spiketrains.append(neo.SpikeTrain(t[t < duration_ms] * pq.ms, t_stop=duration_ms * pq.ms,
                                               sampling_rate=rate_hz * pq.Hz, name=label))
    block = neo.Block(name=name)
    block.segments.append(pool)
    return block


def simulate(run: Run, *, muscle: str = "TA", rate_hz: float = 2048.0, fibre_density: float = 35.0,
             radius_mm: float | None = None, length_mm: float = TA_FIBRE_MM, fat_mm: float = 0.3,
             skin_mm: float = 1.29, velocity_m_s: float = 4.2, max_territory: float = 0.25,
             electrode_radius_mm: float = 0.5, seed: int = 1, window: tuple[int, int] | None = None,
             memory_reserve_mib: float = 1024.0, cache: str | None = None) -> dict:
    """The EMG of the grid (channels by samples, mV, without noise) for the run, and what made it."""
    import quantities as pq

    myogen, simulator, signal_to_grid = import_myogen()
    myogen.set_random_seed(seed)
    units = units_of(run, muscle)
    spikes = run.spikes(f"disparos-{muscle}")
    by_unit = {n.index: t for n, t in zip(spikes.neurons, spikes.trains)}
    trains_ms = [np.asarray(by_unit.get(u["unit"], []), dtype=float) for u in units]
    twitch = np.array([u["twitch_n"] for u in units])
    radius = math.sqrt(TA_AREA_MM2 / math.pi) if radius_mm is None else radius_mm
    if window is None:
        window = plateau_window(run, muscle, rate_hz)
    in_window = [((t * rate_hz / 1000.0 >= window[0]) & (t * rate_hz / 1000.0 < window[1])).sum() for t in trains_ms]
    active = [i for i, k in enumerate(in_window) if k >= 2]

    t0 = time.perf_counter()
    m = simulator.Muscle(
        recruitment_thresholds=twitch / twitch.max(), radius__mm=radius * pq.mm, length__mm=length_mm * pq.mm,
        mean_fiber_length__mm=length_mm * pq.mm, fiber_density__fibers_per_mm2=fibre_density * pq.mm ** -2,
        max_innervation_area_to_total_muscle_area__ratio=max_territory,
        mean_conduction_velocity__m_per_s=velocity_m_s * pq.m / pq.s, fat_thickness__mm=fat_mm * pq.mm,
        skin_thickness__mm=skin_mm * pq.mm, autorun=True)
    t_muscle = time.perf_counter() - t0
    grid = simulator.SurfaceElectrodeArray(
        num_rows=13, num_cols=5, inter_electrode_distance__mm=4 * pq.mm,
        electrode_radius__mm=electrode_radius_mm * pq.mm, bending_radius__mm=(radius + fat_mm + skin_mm) * pq.mm,
        differentiation_mode="monopolar")
    s = simulator.SurfaceEMG(muscle_model=m, electrode_arrays=[grid], sampling_frequency__Hz=rate_hz * pq.Hz,
                             MUs_to_simulate=active)
    t0 = time.perf_counter()
    s.simulate_muaps(n_jobs=1, verbose=False,
                     execution=simulator.ExecutionPolicy(max_workers=1, reserve_fraction=0.05,
                                                         reserve_min_mib=memory_reserve_mib, cache_dir=cache))
    t_muaps = time.perf_counter() - t0

    block = spike_block(trains_ms, run.duration_ms, rate_hz, [f"{muscle} {u['unit']}" for u in units],
                        name=run.scenario_name)
    t0 = time.perf_counter()
    emg_block = s.simulate_surface_emg(block, verbose=False)
    t_emg = time.perf_counter() - t0
    g = signal_to_grid(emg_block.groups[0].segments[0].analogsignals[0])        # time, rows, cols
    emg = np.asarray(g.magnitude if hasattr(g, "magnitude") else g, dtype=float)
    emg = emg.reshape(emg.shape[0], -1).T[1:] * (FULL_DENSITY / fibre_density)  # the corner left out

    # The MUAP of each unit, and where its largest value falls from the discharge: MyoGen convolves the
    # spikes with the MUAP centred on them ("same"), so the middle of the MUAP is at the discharge.
    muaps = s.muaps__Block.groups[0].segments
    ptp = np.zeros(len(units))
    peak_ms = np.full(len(units), np.nan)
    for i in active:
        signal = muaps[i].analogsignals[0]
        mu = signal_to_grid(signal)
        mu = np.asarray(mu.magnitude if hasattr(mu, "magnitude") else mu, dtype=float)
        mu = mu.reshape(mu.shape[0], -1)[:, 1:] * (FULL_DENSITY / fibre_density)
        ptp[i] = float((mu.max(axis=0) - mu.min(axis=0)).max())
        if ptp[i] > 0:
            peak_ms[i] = (int(np.argmax(np.abs(mu).max(axis=1))) - mu.shape[0] // 2) \
                / float(signal.sampling_rate.rescale(pq.Hz).magnitude) * 1000.0
    centres = m.innervation_center_positions__mm
    centres = np.asarray(centres.rescale(pq.mm).magnitude if hasattr(centres, "rescale") else centres)
    fibres = np.asarray(m.resulting_number_of_innervated_fibers)
    distance = np.hypot(centres[:, 0] - radius, centres[:, 1])
    return {"emg": emg, "rate_hz": rate_hz, "window": window, "units": units, "trains_ms": trains_ms,
            "active": active, "in_window": in_window, "fibres": fibres, "centres_mm": centres,
            "distance_mm": distance, "muap_ptp_mv": ptp, "muap_peak_ms": peak_ms, "radius_mm": radius,
            "seconds": {"muscle": round(t_muscle, 1), "muaps": round(t_muaps, 1), "emg": round(t_emg, 1)}}


def _version(package: str) -> str | None:
    from importlib.metadata import PackageNotFoundError, version
    try:
        return version(package)
    except PackageNotFoundError:
        import myogen
        return getattr(myogen, "__version__", None)


def add_noise(emg: np.ndarray, window: tuple[int, int], snr_db: float, seed: int) -> np.ndarray:
    """White Gaussian noise ``snr_db`` below the power of each channel in the window."""
    rng = np.random.default_rng(seed)
    power = (emg[:, window[0]:window[1]] ** 2).mean(axis=1, keepdims=True)
    return emg + rng.standard_normal(emg.shape) * np.sqrt(power / 10 ** (snr_db / 10))


def run(run_path: str, out: Path, *, snr_db: float = 20.0, seed: int = 1, save_emg: bool = False,
        **settings) -> dict:
    out.mkdir(parents=True, exist_ok=True)
    r = Run(run_path)
    sim = simulate(r, seed=seed, **settings)
    rate, window = sim["rate_hz"], sim["window"]
    emg = add_noise(sim["emg"], window, snr_db, seed)
    t0 = time.perf_counter()
    d = decompose(emg, rate, window=window)
    t_dec = time.perf_counter() - t0
    active = sim["active"]
    threshold = thresholds_over_level(r, settings.get("muscle", "TA"), sim["trains_ms"])
    # in the bins of MyoGen: the sample in which each discharge falls
    truth = [np.floor(sim["trains_ms"][i] * rate / 1000.0) for i in active]
    a = agreement(d.discharges, truth, window=window)
    pair = {j: (roa, lag) for _, j, roa, lag in a.pairs}

    rows = []
    for j, i in enumerate(active):
        u = sim["units"][i]
        roa, lag = pair.get(j, (0.0, ""))
        rows.append({"unit": u["unit"], "type": u["type"], "twitch_n": round(u["twitch_n"], 4),
                     "fibres": int(sim["fibres"][i]), "distance_mm": round(float(sim["distance_mm"][i]), 2),
                     "muap_ptp_mv": round(float(sim["muap_ptp_mv"][i]), 5),
                     "threshold_over_level": round(float(threshold[i]), 4),
                     "discharges": int(sim["in_window"][i]),
                     "rate_hz": round(sim["in_window"][i] / ((window[1] - window[0]) / rate), 2),
                     "roa": round(float(roa), 4), "lag_samples": lag, "found": roa >= MATCH})
    with open(out / "units.csv", "w", newline="", encoding="utf-8") as f:
        w = csv.DictWriter(f, fieldnames=list(rows[0]))
        w.writeheader()
        w.writerows(rows)

    found = [q for q in rows if q["found"]]
    summary = {
        "run": {"scenario": r.scenario_name, "seed": r.seed, "engine": r.engine_version,
                "scenario_sha256": r.scenario_sha256},
        "myogen": {**settings, "radius_mm": round(sim["radius_mm"], 2), "version": _version("myogen")},
        "noise_snr_db": snr_db, "noise_seed": seed, "decomposition": DEFAULTS | {"band_hz": list(DEFAULTS["band_hz"])},
        "window_samples": list(window), "window_s": [round(window[0] / rate, 3), round(window[1] / rate, 3)],
        "units_discharging": len(active), "units_kept": d.units, "units_found_before_duplicates": d.found,
        "matched": a.matched(MATCH), "roa_090": a.matched(0.9), "median_roa": round(a.median_roa(MATCH), 4),
        "false_units": d.units - a.matched(MATCH),
        "matched_by_type": {t: f"{sum(1 for q in found if q['type'] == t)} of "
                               f"{sum(1 for q in rows if q['type'] == t)}" for t in ("S", "FR", "FF")},
        "lags_of_matches": [min((q["lag_samples"] for q in found), default=None),
                            max((q["lag_samples"] for q in found), default=None)],
        "muap_peak_from_discharge_ms": [round(float(np.nanmin(sim["muap_peak_ms"])), 2),
                                        round(float(np.nanmax(sim["muap_peak_ms"])), 2)],
        "seconds": sim["seconds"] | {"decomposition": round(t_dec, 1)},
    }
    for label, group in (("found", found), ("not_found", [q for q in rows if not q["found"]]), ("all", rows)):
        if group:
            summary[f"median_{label}"] = {k: float(np.nanmedian([q[k] for q in group]))
                                          for k in ("twitch_n", "fibres", "distance_mm", "muap_ptp_mv", "rate_hz",
                                                    "threshold_over_level")}
    (out / "summary.json").write_text(json.dumps(summary, indent=2, ensure_ascii=False), encoding="utf-8")
    if save_emg:
        np.savez_compressed(out / "emg.npz", emg=emg.astype(np.float32), rate_hz=rate, window=np.array(window),
                            units=np.array([sim["units"][i]["unit"] for i in active]),
                            **{f"truth_{sim['units'][i]['unit']}": t for i, t in zip(active, truth)})
    print(f"{len(active)} units discharge in {window[0] / rate:.2f} to {window[1] / rate:.2f} s; "
          f"{d.units} kept, {a.matched(MATCH)} matched (RoA >= {MATCH}), {a.matched(0.9)} with RoA >= 0.9, "
          f"median RoA {a.median_roa(MATCH):.3f}; by type {summary['matched_by_type']}; "
          f"seconds {summary['seconds']}")
    return summary


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--run", required=True, help="a run of A11 (its folder or its .zip)")
    p.add_argument("--out", default="results/myogen-hdemg", help="where to write units.csv and summary.json")
    p.add_argument("--fibre-density", type=float, default=35.0, help="fibres drawn per mm² (the EMG is scaled to 350)")
    p.add_argument("--radius-mm", type=float, default=None, help="radius of the muscle (from 10.9 cm² by default)")
    p.add_argument("--length-mm", type=float, default=TA_FIBRE_MM, help="length of the muscle and of its fibres")
    p.add_argument("--fat-mm", type=float, default=0.3)
    p.add_argument("--skin-mm", type=float, default=1.29)
    p.add_argument("--velocity", type=float, default=4.2, help="conduction velocity of the fibres (m/s)")
    p.add_argument("--max-territory", type=float, default=0.25, help="territory of the largest unit over the area")
    p.add_argument("--snr-db", type=float, default=20.0)
    p.add_argument("--seed", type=int, default=1, help="seed of MyoGen and of the noise")
    p.add_argument("--save-emg", action="store_true", help="write emg.npz too")
    p.add_argument("--memory-reserve-mib", type=float, default=1024.0,
                   help="memory MyoGen leaves free for the rest of the machine")
    p.add_argument("--cache", default=None,
                   help="a folder where MyoGen keeps the MUAP of each unit, so that a run stopped goes on")
    a = p.parse_args(argv)
    run(a.run, Path(a.out), snr_db=a.snr_db, seed=a.seed, save_emg=a.save_emg, fibre_density=a.fibre_density,
        radius_mm=a.radius_mm, length_mm=a.length_mm, fat_mm=a.fat_mm, skin_mm=a.skin_mm,
        velocity_m_s=a.velocity, max_territory=a.max_territory, memory_reserve_mib=a.memory_reserve_mib,
        cache=a.cache)


if __name__ == "__main__":
    main()
