"""The estimates of the number of motor units against the number of the model (issue #127).

The tibialis anterior of ``recruitment-ta-trapezoid`` (350 motoneurons), with the seed of the subject
fixed, so every run is the same person. In each case a share of the motoneurons is lost, the largest
first (settings ``motoneuronLoss``), and the units that stay take none or all of the orphan fibers
(``reinnervation``), so the number and the size of the units are known:

- the **CMAP scan**: ``--stimuli`` pulses of 1 ms on the common peroneal nerve, the intensity in equal
  steps from ``--from-ma`` to ``--to-ma``, each a run of its own, with the threshold of each axon drawn
  again at each stimulus (``nerveStimulus.CPN.thresholdFluctuation``, ``--fluctuations``); the response
  is the peak to peak of the EMG without noise, plus a Gaussian noise of ``--noise-uv`` on each, drawn
  ``--noises`` times: the estimates of the scan are the means over the draws, with their SD;
- the **contractions**: the same person with each axon of the descending tract at each of
  ``--intervals-ms``, the mean interval of its spikes, steady, the EMG without noise from ``--settle-ms`` to
  the end of the run. The engine reads that interval as a whole number of ms, so the rates are 1000 over
  whole numbers: 4 ms is 250 spikes/s, the maximal contraction of the scenarios.

On these, :func:`pyremoto.incremental_mune`, :func:`pyremoto.staircase_mune` (with its two searches)
and :func:`pyremoto.munix`, with the published criteria, when three epochs meet them, and at
``--area``, with every epoch above ``--smallest-area``: the surface EMG of this muscle in ReMoto is
small, and without adoption no epoch of 300 ms reaches the 20 mV·ms of the published index. Every unit
that stays adopts the same share, which multiplies its potential by one factor, so each loss without
adoption gives also the case in which the adoption keeps the M wave of the subject without loss: the
same signals times one factor, with the noise drawn after it. Writes ``estimates.csv``
and ``report.md`` under ``--out``; the scans and the EMG of the contractions stay there, and a second
call reads them instead of running again.

    REMOTO_JAR=remoto-cli/target/remoto-cli.jar python python/examples/motor_unit_number.py --out ../mune
"""

import argparse
import csv
import sys
import tempfile
import zlib
from functools import partial
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto import (CmapScan, Scenario, cmap_scan, incremental_mune, munix, run_local,  # noqa: E402
                      staircase_mune)

BASE = Path(__file__).resolve().parents[2] / "scenarios" / "recruitment-ta-trapezoid.json"
POOL, NERVE, TRACT = "TA", "CPN", "CM_flex"
EMG = f"emg-bruto-{POOL}"
STIMULUS_MS, SCAN_MS = 5.0, 30.0
SUPRAMAXIMAL_MA = 60.0
KEPT = "M wave kept"


def person(subject: int, loss: float, reinnervation: float) -> Scenario:
    s = Scenario.load(BASE)
    s.settings["subjectSeed"] = subject
    s.seed = 1
    if loss:
        s.settings["motoneuronLoss"] = {POOL: loss}
    if reinnervation:
        s.settings["reinnervation"] = {POOL: reinnervation}
    return s


def stimulated(s: Scenario, intensity: float, fluctuation: float) -> Scenario:
    s = s.copy()
    s.duration_ms = SCAN_MS
    s.table("NEURON_TYPE").set({"ACTIVE": 0}, CD_CATEGORY="TR")
    s.table("NERVE").set({"ACTIVE": 1, "START": STIMULUS_MS, "STOP": STIMULUS_MS + 0.5, "PEAK": intensity,
                          "FREQUENCY": 1.0}, CD_NERVE=NERVE)
    if fluctuation:
        s.settings["nerveStimulus"] = {NERVE: {"thresholdFluctuation": fluctuation}}
    return s


def contracting(s: Scenario, interval_ms: int, duration_ms: float) -> Scenario:
    s = s.copy()
    s.duration_ms = duration_ms
    s.table("DESCENDING_COMMANDS").set({"CD_SIGNAL": "none", "AMP": 0}, CD_NEURON_TYPE=TRACT)
    s.table("NEURON_TYPE").set({"MEAN": interval_ms}, CD_NUCLEUS="DT", CD_NEURON_TYPE=TRACT)
    return s


def emg_of(s: Scenario, file: Path, from_ms: float = 0.0) -> tuple[np.ndarray, np.ndarray, dict[str, float]]:
    """The EMG from ``from_ms`` on, the units that fired there and the mean torque; from ``file`` when it is there."""
    if not file.exists():
        file.parent.mkdir(parents=True, exist_ok=True)
        with tempfile.TemporaryDirectory(prefix="remoto-mune-") as folder:
            run = run_local(s, Path(folder) / "run")
            emg, torque = run.series(EMG), run.series("torque")
            inside = emg.times_ms >= from_ms
            active = sum(bool((train >= from_ms).any()) for train in run.spikes(f"disparos-{POOL}").trains)
            np.savez_compressed(file, t=emg.times_ms[inside], v=emg.values[inside], active=active,
                                torque=torque.values[torque.times_ms >= from_ms].mean())
    with np.load(file) as kept:
        return kept["t"], kept["v"], {"active": int(kept["active"]), "torque": float(kept["torque"])}


def scan_of(s: Scenario, fluctuation: float, file: Path, args) -> CmapScan:
    if not file.exists():
        file.parent.mkdir(parents=True, exist_ok=True)
        scan = cmap_scan(stimulated(s, args.from_ma, fluctuation), NERVE, EMG,
                         np.linspace(args.from_ma, args.to_ma, args.stimuli), window_ms=(STIMULUS_MS, SCAN_MS))
        np.savetxt(file, np.column_stack([scan.intensities, scan.responses]), delimiter=",",
                   header="intensity_mA,response_mV", comments="")
    values = np.loadtxt(file, delimiter=",", skiprows=1)
    return CmapScan(values[:, 0], values[:, 1])


def units_left(loss: float) -> int:
    size = sum(int(r["QUANTITY"]) for r in Scenario.load(BASE).table("NEURON_TYPE")
               if r["CD_NUCLEUS"] == POOL and r["CD_CATEGORY"] == "MN")
    return size - int(size * loss)


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("--out", type=Path, required=True)
    parser.add_argument("--subjects", type=int, nargs="+", default=[1, 2, 3])
    parser.add_argument("--cases", nargs="+", default=["0:0", "0.25:0", "0.5:0", "0.75:0", "0.25:1", "0.5:1", "0.75:1"],
                        help="loss:reinnervation, both from 0 to 1")
    parser.add_argument("--fluctuations", type=float, nargs="+", default=[0.0165, 0.0])
    parser.add_argument("--stimuli", type=int, default=500)
    parser.add_argument("--from-ma", type=float, default=10.0)
    parser.add_argument("--to-ma", type=float, default=22.0)
    parser.add_argument("--noise-uv", type=float, default=5.0)
    parser.add_argument("--noises", type=int, default=20, help="draws of the noise for each scan")
    parser.add_argument("--intervals-ms", type=int, nargs="+", default=[10, 8, 7, 6, 5, 4],
                        help="mean interval of the spikes of each axon of the tract, in whole ms")
    parser.add_argument("--duration-ms", type=float, default=1400.0)
    parser.add_argument("--settle-ms", type=float, default=500.0)
    parser.add_argument("--area", type=float, default=5.0, help="where the index is read, in mV·ms of an epoch")
    parser.add_argument("--smallest-area", type=float, default=1.0)
    args = parser.parse_args()

    rows = []
    for subject in args.subjects:
        healthy = None
        for case in args.cases:
            loss, reinnervation = (float(x) for x in case.split(":"))
            s = person(subject, loss, reinnervation)
            name = f"s{subject}-loss{loss:g}-reinnervation{reinnervation:g}"
            t, v, _ = emg_of(stimulated(s, SUPRAMAXIMAL_MA, 0), args.out / "m-wave" / f"{name}.npz")
            scans = {fluctuation: scan_of(s, fluctuation, args.out / "scans" / f"{name}-fluctuation{fluctuation:g}.csv",
                                          args) for fluctuation in args.fluctuations}
            contractions, torques = [], []
            for interval in args.intervals_ms:
                ct, cv, about = emg_of(contracting(s, interval, args.duration_ms),
                                       args.out / "contractions" / f"{name}-interval{interval}.npz", args.settle_ms)
                contractions.append((ct, cv))
                torques.append(about["torque"])
            if not loss:
                healthy = float(np.ptp(v))
            # A uniform adoption multiplies the EMG of every unit by one factor, so the case of the adoption
            # that gives the M wave back is the case without adoption times that factor: no run of its own.
            factors = {f"{100 * reinnervation:g}%": 1.0}
            if loss and not reinnervation and healthy:
                factors[KEPT] = healthy / float(np.ptp(v))
            for adopted, factor in factors.items():
                row = {"subject": subject, "loss": loss, "reinnervation": adopted, "units": units_left(loss),
                       "factor": factor}
                row.update(estimates_of(f"{name} {adopted}", (t, factor * v), {
                    fluctuation: CmapScan(scan.intensities, factor * scan.responses)
                    for fluctuation, scan in scans.items()}, [(ct, factor * cv) for ct, cv in contractions], args))
                row["torque_max_nm"] = max(torques) if factor == 1 else float("nan")
                rows.append(row)
                print(", ".join(f"{k} {x if isinstance(x, str) else format(x, '.4g')}" for k, x in row.items()),
                      flush=True)
            write(args, rows)


def estimates_of(name: str, m_wave: tuple, scans: dict, contractions: list, args) -> dict[str, float]:
    """Each estimate of one case: those of the scan averaged over the draws of the noise, and the index."""
    row = {"m_wave_mv": float(np.ptp(m_wave[1]))}
    for fluctuation, scan in scans.items():
        rng = np.random.default_rng(zlib.crc32(f"{name} {fluctuation}".encode()))
        noisy = [scan.with_noise(args.noise_uv / 1000, rng) for _ in range(args.noises)]
        key = f"{100 * fluctuation:g}"
        for label, estimate in (("incremental", incremental_mune), ("local", staircase_mune),
                                ("exact", partial(staircase_mune, search="exact"))):
            units = [estimate(one).units for one in noisy]
            row[f"{label}_{key}"] = float(np.mean(units))
            row[f"sd_{label}_{key}"] = float(np.std(units, ddof=1)) if len(units) > 1 else 0.0
    at_area = {"area": args.area, "smallest_area": args.smallest_area, "largest_icmuc": None, "smallest_ratio": 0.0}
    for label, criteria in (("munix", {}), ("index", at_area)):
        try:
            found = munix(m_wave, contractions, **criteria)
            values = (found.munix, int(found.accepted.sum()), 1000 * found.musix, float(found.areas.max()))
        except ValueError as refused:
            print(f"{name}, {label}: {refused}", flush=True)
            values = (float("nan"), 0, float("nan"), float("nan"))
        row.update(zip((label, f"{label}_epochs", f"{label}_size_uv", f"{label}_largest_area"), values))
    return row


def write(args, rows: list[dict]) -> None:
    with open(args.out / "estimates.csv", "w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, list(rows[0]))
        writer.writeheader()
        writer.writerows(rows)
    scans = [k for k in rows[0] if k.split("_")[0] in ("incremental", "local", "exact")]
    estimates = [*scans, "munix", "index"]
    healthy = {r["subject"]: r for r in rows if not r["loss"]}
    subjects = ", ".join(str(x) for x in sorted({r["subject"] for r in rows}))
    lines = ["# The estimates of the number of motor units against the number of the model (issue #127)", "",
             f"{args.stimuli} stimuli from {args.from_ma:g} to {args.to_ma:g} mA, noise {args.noise_uv:g} µV,"
             f" {args.noises} draws of it averaged; means of the subjects"
             f" {subjects}, in brackets the smallest and the largest. The columns of the scan end with the"
             f" fluctuation, in %; munix is the index with the published criteria, index the same at {args.area:g}"
             f" mV·ms, with the epochs above {args.smallest_area:g}. {KEPT}: the adoption that gives the M wave"
             " of the subject without loss, from the runs without adoption times one factor.", "",
             "| loss | reinnervation | units | M wave (mV) | " + " | ".join(estimates) + " |",
             "|---:|---:|---:|---:|" + "---:|" * len(estimates)]
    relative = ["", "Each over that of the same subject without loss:", "", *lines[-2:]]
    for case in dict.fromkeys((r["loss"], r["reinnervation"]) for r in rows):
        group = [r for r in rows if (r["loss"], r["reinnervation"]) == case]
        head = f"| {100 * case[0]:g}% | {case[1]} | "
        lines.append(head + f"{group[0]['units']} | {spread([r['m_wave_mv'] for r in group], 2)} | "
                     + " | ".join(spread([r[k] for r in group], 0) for k in estimates) + " |")
        both = [(r, healthy[r["subject"]]) for r in group if r["subject"] in healthy]
        if both:
            ratios = [spread([r[k] / h[k] for r, h in both], 2) for k in ["m_wave_mv", *estimates]]
            relative.append(head + f"{group[0]['units'] / both[0][1]['units']:.2f} | " + " | ".join(ratios) + " |")
    (args.out / "report.md").write_text("\n".join(lines + relative) + "\n", encoding="utf-8")


def spread(values: list[float], digits: int) -> str:
    known = [x for x in values if np.isfinite(x)]
    if not known:
        return "—"
    text = f"{np.mean(known):.{digits}f}"
    return text if len(values) == 1 else f"{text} [{min(known):.{digits}f}–{max(known):.{digits}f}]"


if __name__ == "__main__":
    main()
