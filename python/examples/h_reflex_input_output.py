"""The input-output curve of the H reflex of the soleus at rest: the comparison of issue #212.

How much of the motoneuron pool answers for each fraction of the Ia fibres that a pulse fires, in the
version 3 of the calibrated profile of the ankle (``scenarios/calibrated/profiles/``), against the 16 relaxed people of
McComas, de Bruin and Fu (2018, J Neurophysiol 119:887, doi:10.1152/jn.00273.2017). It regenerates the
tables of section 14.6 of ``MODEL-NOTES.md``:

    python python/examples/h_reflex_input_output.py run    --out results/h-reflex-input-output
    python python/examples/h_reflex_input_output.py report --out results/h-reflex-input-output

``run`` simulates what is missing and keeps one small JSON record per run; it can be stopped and started
again. ``report`` prints the tables. The values of the people are published ones, so there is nothing to
download.

**The runs.** ``legacy-h-reflex-m-wave`` with the profile, one pulse of 0.2 ms in the tibial nerve, as in the
article, 100 ms after the start, from 10 to 60 mA (``CURRENTS_MA``), seeds 1 to 5. The conditions
(``CONDITIONS``) are the profile as it is, the conductance of the Ia synapses on the motoneurons of the
triceps surae over the range that the rule of the profile allows (300 to 360 nS, section 37.11), a constant
current in the soma of every motoneuron of the soleus (a pool at rest nearer its threshold, the hypothesis
of the issue), and that conductance fitted again with the current. For each current of the soma, a run of
1 s without a pulse counts the motoneurons that fire on their own (``rest``).

**The measures.**

- The output is that of the article: the H reflex over the maximal M wave less the M wave of the same pulse,
  ``H / (Mmax - M)``, peak to peak of ``emg-SOL``, the M wave from 2 to 20 ms after the pulse and the H reflex
  from 20 to 55 ms. It is not read where the M wave is within 5% of the maximal one.
- The input, counted: the Ia fibres of the soleus that the pulse fired, of the 400 (``spikes-stimulus-SOL-Ia``).
  The article cannot count them. It takes the fibres recruited as a cumulative normal curve between the
  intensity of the first Ia fibres and that of the maximal H reflex, 3 SD on each side of the middle;
  ``report`` gives the output read that way too, with the current of the first Ia fibre that fires and the
  first current at which the H reflex is at 95% of its largest.
- The motoneurons of the reflex: those of the soleus that fire from 15 to 60 ms after the pulse, of the 900.

On a desktop of 12 threads, six runs at a time, the 2 900 runs take about 45 min. It needs pyremoto and
``remoto-cli.jar`` (``REMOTO_JAR``, or built in the repository).
"""

from __future__ import annotations

import argparse
import collections
import importlib.util
import json
import shutil
import statistics
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path
from statistics import NormalDist

import numpy as np

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "python" / "src"))

from pyremoto import Scenario, run_local  # noqa: E402

PULSE_MS, WIDTH_MS, END_MS = 100.0, 0.2, 160.0
REST_MS = 1000.0  # the run without a pulse
CURRENTS_MA = tuple(10.0 + 0.5 * k for k in range(29)) + (26.0, 28.0, 30.0, 32.0, 34.0, 36.0, 38.0, 40.0, 60.0)
SEEDS = (1, 2, 3, 4, 5)
IA_FIBRES, MOTONEURONS = 400, 900
GMAX_PROFILE_NS = 330.0
# label: (constant current in the soma of the motoneurons of the soleus (nA), GMAX of the Ia synapses (nS))
CONDITIONS = {"profile": (0.0, 330.0)}
CONDITIONS.update({f"gmax-{g}": (0.0, float(g)) for g in (300, 315, 345, 360)})
CONDITIONS.update({f"{i:g}nA": (i, 330.0) for i in (2.0, 2.5, 3.0, 3.5)})
CONDITIONS.update({f"3nA-gmax-{g}": (3.0, float(g)) for g in (240, 255, 270, 285, 300, 315)})
TRICEPS = ("SOL", "MG", "LG")
POINTS = (10, 43, 80)  # % of the Ia fibres
PEOPLE = {10: 9.7, 43: 28.1, 80: 51.5}  # mean of the 16 people (%); 10% is in the text, the others in its Fig. 3
PEOPLE_SD_AT_10 = 13.9  # the only spread that the article gives; from 1 to 32% among the people


def calibrated():
    spec = importlib.util.spec_from_file_location("calibrated", ROOT / "scripts" / "calibrated-scenarios.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def change(s: Scenario, table: str, values: dict, **where) -> None:
    if s.table(table).set(values, **where) != 1:
        raise SystemExit(f"{table} has not one row {where}")


def scenario(label: str, current_ma: float | None) -> Scenario:
    """The soleus at rest with the profile and one pulse of ``current_ma``; with ``None``, 1 s without a pulse."""
    background_na, gmax_ns = CONDITIONS[label]
    name = f"212 {label}"
    s = Scenario.from_json(calibrated().build_text(
        {"from": "legacy-h-reflex-m-wave", "profile": "ankle-3", "name": name, "description": "issue #212",
         "origin": {"name": name, "source": "ReMoto 4"}}, name))
    pulse_ms = PULSE_MS if current_ma is not None else REST_MS
    end_ms = pulse_ms + END_MS - PULSE_MS
    s.duration_ms = end_ms
    s.table("CONFIGURATION").set({"TFIN": end_ms})
    # without a pulse: a current below the threshold of every fibre, after the second that is read
    change(s, "NERVE", {"START": pulse_ms, "STOP": pulse_ms + 5.0, "PEAK": current_ma if current_ma is not None else 1.0},
           CD_NERVE="PTN")
    s.settings.setdefault("nerveStimulus", {}).setdefault("PTN", {})["pulseWidth"] = WIDTH_MS
    for kind in ("S", "FR", "FF"):
        if background_na:
            change(s, "INJECTED_CURRENT", {"IMAX": background_na, "CD_SIGNAL": "none", "ACTIVE": 1, "TINI": 0, "TFIN": end_ms},
                   CD_NUCLEUS="SOL", CD_NEURON_TYPE=kind)
        if gmax_ns != GMAX_PROFILE_NS:
            for muscle in TRICEPS:
                for source in TRICEPS:
                    change(s, "CONDUCTANCE_TYPE", {"GMAX": gmax_ns}, CD_CONDUCTANCE_TYPE=f"AF Ia-MN {kind}",
                           CD_NUCLEUS=muscle, CD_NUCLEUS_PRE=source)
    return s


def record_path(folder: Path, label: str, current_ma: float | None, seed: int) -> Path:
    name = "rest" if current_ma is None else f"i{current_ma:g}"
    return folder / "records" / label / f"{name}-s{seed}.json"


def one(folder: Path, label: str, current_ma: float | None, seed: int) -> None:
    path = record_path(folder, label, current_ma, seed)
    if path.exists():
        return
    (folder / "runs").mkdir(parents=True, exist_ok=True)
    work = Path(tempfile.mkdtemp(prefix="run-", dir=folder / "runs"))
    try:
        r = run_local(scenario(label, current_ma), work / "out", seed=seed, threads=2)
        pulse_ms = PULSE_MS if current_ma is not None else REST_MS
        out = {"label": label, "current_ma": current_ma, "seed": seed, "engine": r.engine_version}
        # an output with no spike at all is not written
        ia = r.spikes("spikes-stimulus-SOL-Ia").trains if "spikes-stimulus-SOL-Ia" in r else []
        mn = r.spikes("spikes-SOL").trains if "spikes-SOL" in r else []

        def fired(trains, lo, hi) -> int:
            return sum(1 for train in trains if any(lo <= t < hi for t in train))

        out["motoneurons_alone"] = fired(mn, 20.0, pulse_ms)
        out["ia_alone"] = fired(ia, 0.0, pulse_ms)
        if current_ma is not None:
            e = r.series("emg-SOL")
            t, v = np.asarray(e.times_ms, float), np.asarray(e.values, float)

            def peak_to_peak(lo, hi) -> float:
                k = (t >= pulse_ms + lo) & (t < pulse_ms + hi)
                return float(v[k].max() - v[k].min())

            out["m_mv"], out["h_mv"] = peak_to_peak(2.0, 20.0), peak_to_peak(20.0, 55.0)
            out["ia_fired"] = fired(ia, pulse_ms, pulse_ms + 3.0)
            out["motoneurons_direct"] = fired(mn, pulse_ms, pulse_ms + 15.0)
            out["motoneurons_reflex"] = fired(mn, pulse_ms + 15.0, pulse_ms + 60.0)
        if hasattr(r, "close"):
            r.close()
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(json.dumps(out), encoding="utf-8")
    finally:
        shutil.rmtree(work, ignore_errors=True)


def cases() -> list[tuple[str, float | None, int]]:
    out: list = []
    resting = {}
    for label, (background_na, _) in CONDITIONS.items():
        resting.setdefault(background_na, label)  # the Ia synapses are silent without a pulse: one run per current
        out += [(label, current, seed) for seed in SEEDS for current in CURRENTS_MA]
    out += [(label, None, seed) for label in resting.values() for seed in SEEDS]
    return out


def run(args) -> None:
    folder = Path(args.out)
    missing = [c for c in cases() if not record_path(folder, *c).exists()]

    def launch(c):
        p = subprocess.run([sys.executable, __file__, "one", "--out", str(folder), "--case", c[0],
                            "rest" if c[1] is None else str(c[1]), str(c[2])], capture_output=True, text=True)
        print(*c, "done" if p.returncode == 0 else p.stderr[-600:], flush=True)

    with ThreadPoolExecutor(args.jobs) as pool:
        list(pool.map(launch, missing))


def curve(folder: Path, label: str, seed: int) -> dict | None:
    """The measures of one condition and one seed, or ``None`` when a run is missing."""
    paths = [record_path(folder, label, current, seed) for current in CURRENTS_MA]
    if not all(p.exists() for p in paths):
        return None
    d = [json.loads(p.read_text(encoding="utf-8")) for p in paths]
    x = np.array([r["current_ma"] for r in d])
    m, h = np.array([r["m_mv"] for r in d]), np.array([r["h_mv"] for r in d])
    ia = 100.0 * np.array([r["ia_fired"] for r in d]) / IA_FIBRES
    reflex = 100.0 * np.array([r["motoneurons_reflex"] for r in d]) / MOTONEURONS
    mmax = float(m.max())
    output = np.where(mmax - m > 0.05 * mmax, 100.0 * h / np.maximum(mmax - m, 1e-12), np.nan)
    rising = np.concatenate(([True], np.diff(ia) > 0))  # the currents at which more Ia fibres fire
    out = {"Hmax_Mmax": float(h.max()) / mmax, "Mmax_mv": mmax, "engine": d[0]["engine"],
           "alone_before_the_pulse": max(r["motoneurons_alone"] for r in d)}
    answering = ia[reflex > 0]
    out["ia_at_the_first_motoneuron"] = float(answering.min()) if answering.size else float("nan")
    for p in POINTS:
        out[f"output_{p}"] = float(np.interp(p, ia[rising], output[rising]))
        out[f"reflex_{p}"] = float(np.interp(p, ia[rising], reflex[rising]))
    # the input as the article estimates it
    first_ia = float(x[ia > 0].min())
    at_hmax = float(x[h >= 0.95 * h.max()].min())
    middle, sd = (first_ia + at_hmax) / 2.0, (at_hmax - first_ia) / 6.0
    for p in POINTS:
        out[f"output_article_{p}"] = float(np.interp(middle + sd * NormalDist().inv_cdf(p / 100.0), x, output))
    out["first_ia_ma"], out["hmax_ma"] = first_ia, at_hmax
    return out


def spread(values, decimals: int = 1) -> str:
    values = [v for v in values if v == v]
    if not values:
        return "–"
    return f"{statistics.mean(values):.{decimals}f} ({min(values):.{decimals}f}–{max(values):.{decimals}f})"


def report(args) -> None:
    folder = Path(args.out)
    curves = {label: [c for c in (curve(folder, label, seed) for seed in SEEDS) if c] for label in CONDITIONS}
    alone: dict = collections.defaultdict(list)
    for label, (background_na, _) in CONDITIONS.items():
        for seed in SEEDS:
            p = record_path(folder, label, None, seed)
            if p.exists():
                alone[background_na].append(json.loads(p.read_text(encoding="utf-8"))["motoneurons_alone"])
    print("## The output, H/(Mmax − M) in %, by the Ia fibres that fire: mean of the seeds (range)\n")
    print("| condition | current in the soma (nA) | Ia synapses (nS) | 10% of the Ia fibres | 43% | 80% | distance | Hmax/Mmax "
          "| Ia fibres at the first motoneuron (%) | motoneurons that fire on their own in 1 s | seeds |")
    print("|---|---|---|---|---|---|---|---|---|---|---|")
    print(f"| people (mean of 16) | | | {PEOPLE[10]} | {PEOPLE[43]} | {PEOPLE[80]} | | | | | |")
    for label, (background_na, gmax_ns) in CONDITIONS.items():
        c = curves[label]
        if not c:
            continue
        means = {p: statistics.mean(x[f"output_{p}"] for x in c) for p in POINTS}
        distance = sum(abs(means[p] - PEOPLE[p]) for p in POINTS)
        cells = [spread([x[f"output_{p}"] for x in c]) + ("" if abs(means[p] - PEOPLE[p]) <= PEOPLE_SD_AT_10 else " *")
                 for p in POINTS]
        print(f"| `{label}` | {background_na:g} | {gmax_ns:g} | " + " | ".join(cells) + f" | {distance:.1f} | "
              + spread([x["Hmax_Mmax"] for x in c], 2) + " | " + spread([x["ia_at_the_first_motoneuron"] for x in c])
              + " | " + (spread(alone[background_na], 0) if alone[background_na] else "–") + f" | {len(c)} |")
    print("\n* more than 13.9 points from the mean of the people\n")
    print("## The same, with the input as the article estimates it, and the motoneurons of the reflex (% of the 900)\n")
    print("| condition | output at 10% | 43% | 80% | first Ia fibre (mA) | Hmax (mA) | motoneurons at 10% | 43% | 80% |")
    print("|---|---|---|---|---|---|---|---|---|")
    for label in CONDITIONS:
        c = curves[label]
        if not c:
            continue
        print(f"| `{label}` | " + " | ".join(spread([x[f"output_article_{p}"] for x in c]) for p in POINTS) + " | "
              + spread([x["first_ia_ma"] for x in c]) + " | " + spread([x["hmax_ma"] for x in c]) + " | "
              + " | ".join(spread([x[f"reflex_{p}"] for x in c]) for p in POINTS) + " |")
    engines = sorted({x["engine"] for c in curves.values() for x in c})
    print(f"\n{sum(len(c) for c in curves.values()) * len(CURRENTS_MA)} runs with a pulse; engine " + ", ".join(engines))


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("command", choices=["run", "one", "report"])
    p.add_argument("--out", required=True, help="the folder of the records and the tables")
    p.add_argument("--jobs", type=int, default=6, help="runs at a time (each takes two threads)")
    p.add_argument("--case", nargs=3, metavar=("CONDITION", "CURRENT", "SEED"), help="for one: the run to make")
    args = p.parse_args()
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")  # the tables have en dashes
    if args.command == "one":
        one(Path(args.out), args.case[0], None if args.case[1] == "rest" else float(args.case[1]), int(args.case[2]))
    else:
        {"run": run, "report": report}[args.command](args)


if __name__ == "__main__":
    main()
