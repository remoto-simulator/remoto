"""The depression of the H reflex of the soleus by trains and by pairs of pulses: the comparison of issue #213.

One pair of values, ``TAU`` and ``VARIATION``, sets the depression of the Ia synapses on the motoneurons. This
script measures whether one pair gives both what people show in trains of 10 pulses and what they show in pairs
of pulses 1 to 5 s apart, on version 3 of the calibrated profile of the ankle. It regenerates the tables of section 14.7 of
``MODEL-NOTES.md``:

    python python/examples/h_reflex_depression.py run    --out results/h-reflex-depression
    python python/examples/h_reflex_depression.py report --out results/h-reflex-depression

``run`` simulates what is missing and keeps one small JSON record per run; it can be stopped and started again.
``report`` prints the tables. The values of the people (``PEOPLE``) are published ones, most of them read off
figures, so there is nothing to download.

**The runs.** ``legacy-h-reflex-m-wave`` with the profile, pulses of 1 ms in the tibial nerve, the first 100 ms
after the start, seeds 1 to 5:

1. the recruitment curve, 60 currents. In each seed it gives the currents of three sizes of the first reflex
   (``SIZES``): 19% of Mmax, half of Hmax, and 42% of Mmax;
2. one pulse at each size with every conductance of the Ia synapses on the motoneurons times 0.30 to 1.00;
3. pairs of pulses 1, 2, 2.5, 4 and 5 s apart, and trains of 10 pulses at 1 Hz, for the pairs of values of
   ``VALUES``. Those that the fit uses, and the train of the large reflex, also at half the step.

**The short cut.** At rest the Ia fibres fire once with each pulse, so every synapse that a pulse reaches has the
same history and the same fraction s of its conductance. The reflex of a pulse is then that of a single pulse with
the conductances times s, which the runs of 2 give for any ``TAU`` and ``VARIATION``. The runs of 3 check it.

On a desktop of 12 threads, six runs at a time, the 1 060 runs take about 50 min. It needs pyremoto and
``remoto-cli.jar`` (``REMOTO_JAR``, or built in the repository).
"""

from __future__ import annotations

import argparse
import importlib.util
import json
import math
import shutil
import statistics
import subprocess
import sys
import tempfile
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "python" / "src"))

from pyremoto import Scenario, run_local  # noqa: E402

FIRST_MS, WIDTH_MS, AFTER_MS = 100.0, 1.0, 60.0
HALF_STEP_WIDTH_MS = 1.03  # a pulse lasts the steps within its width, both ends included: 1.05 ms at both steps
CURRENTS_MA = tuple(round(2.97551 + k * (23.30769 - 2.97551) / 59, 3) for k in range(60))
SEEDS = (1, 2, 3, 4, 5)
SIZES = ("small", "half", "large")
SCALES = tuple(round(0.30 + 0.02 * k, 2) for k in range(36))
GMAX_PROFILE_NS = 330.0
INTERVALS_MS = (1000, 2000, 2500, 4000, 5000)
PROFILE = (2500.0, 7.5)
VALUES = {"profile": PROFILE, "nearest": (1600.0, 29.5)}  # TAU (ms) and VARIATION (%)
RATES_HZ = (0.1, 0.2, 0.3125, 0.5, 1.0, 2.0, 5.0)
FALL = (0.3, 2.3, 7.9, 24.0, 57.0, 68.3, 70.2)  # % at those rates: Cenal Cisneros et al. (2026), section 14.1
# what is left of the first reflex (%): (source, size, what, people); an interval in ms is a pair of pulses
PEOPLE = (
    ("Floeter and Kohn (1997)", "small", "second pulse", 37.0),
    ("Floeter and Kohn (1997)", "small", "plateau", 24.0),
    ("Floeter and Kohn (1997)", "large", "second pulse", 61.0),
    ("Floeter and Kohn (1997)", "large", "plateau", 47.0),
    ("Ozyurt et al. (2020)", "half", 1000, 40.0),
    ("Ozyurt et al. (2020)", "half", 2000, 56.0),
    ("Ozyurt et al. (2020)", "half", 5000, 90.0),
    ("Ozyurt et al. (2020), Hmax", "large", 1000, 58.6),
    ("Field-Fote et al. (2006)", "small", 2500, 52.0),
    ("Field-Fote et al. (2006)", "small", 5000, 80.0),
    ("Field-Fote et al. (2006)", "large", 2500, 61.0),
    ("Field-Fote et al. (2006)", "large", 5000, 82.0),
    ("Stein et al. (2007)", "half", 1000, 60.0),
    ("Stein et al. (2007)", "half", 2000, 76.0),
    ("Stein et al. (2007)", "half", 4000, 87.0),
    ("Stein et al. (2007)", "half", 5000, 98.0),
)
TARGETS = (0, 1, 5, 6)  # the lines of PEOPLE that the fit uses; the others are predictions
# the runs repeated at half the step: those of the targets, and the train of the large reflex
HALF_STEP = {("small", "train"), ("half", 2000), ("half", 5000), ("large", "train")}
# the range of the rule of the profile (section 37.11)
TAUS, VARIATIONS = range(700, 5001, 100), [5.5 + 0.5 * k for k in range(90)]


def calibrated():
    spec = importlib.util.spec_from_file_location("calibrated", ROOT / "scripts" / "calibrated-scenarios.py")
    module = importlib.util.module_from_spec(spec)
    spec.loader.exec_module(module)
    return module


def scenario(current_ma: float, scale: float = 1.0, pulses: int = 1, period_ms: float = 0.0,
             values: tuple[float, float] = PROFILE, half_step: bool = False) -> Scenario:
    """The soleus at rest with the profile and ``pulses`` pulses of ``current_ma``, ``period_ms`` apart."""
    s = Scenario.from_json(calibrated().build_text(
        {"from": "legacy-h-reflex-m-wave", "profile": "ankle-3", "name": "213", "description": "issue #213",
         "origin": {"name": "213", "source": "ReMoto 4"}}, "213"))
    last_ms = FIRST_MS + (pulses - 1) * period_ms
    s.duration_ms = last_ms + AFTER_MS
    s.table("CONFIGURATION").set({"TFIN": last_ms + AFTER_MS})
    if half_step:
        s.step_ms = s.step_ms / 2.0  # the engine reads this one, and not the STEP of the table
    nerve = {"START": FIRST_MS, "STOP": last_ms + 5.0, "PEAK": current_ma}
    if pulses > 1:
        nerve["FREQUENCY"] = 1000.0 / period_ms
    if s.table("NERVE").set(nerve, CD_NERVE="PTN") != 1:
        raise SystemExit("NERVE has not one row of the PTN")
    s.settings.setdefault("nerveStimulus", {}).setdefault("PTN", {})["pulseWidth"] = HALF_STEP_WIDTH_MS if half_step else WIDTH_MS
    for kind in ("S", "FR", "FF"):
        synapse = {"CD_CONDUCTANCE_TYPE": f"AF Ia-MN {kind}"}
        if s.table("SYNAPTIC_DYNAMICS").set({"TAU": values[0], "VARIATION": values[1]}, DYNAMIC_TYPE="D", **synapse) < 1:
            raise SystemExit(f"no depression in {synapse}")
        if scale != 1.0 and s.table("CONDUCTANCE_TYPE").set({"GMAX": round(GMAX_PROFILE_NS * scale, 3)}, **synapse) < 1:
            raise SystemExit(f"no conductance {synapse}")
    return s


def read(folder: Path, name: str) -> dict | None:
    p = folder / "records" / f"{name}.json"
    return json.loads(p.read_text(encoding="utf-8")) if p.exists() else None


def one(folder: Path, name: str, options: dict) -> None:
    path = folder / "records" / f"{name}.json"
    if path.exists():
        return
    options = dict(options)
    seed = options.pop("seed")
    pulses, period_ms = options.get("pulses", 1), options.get("period_ms", 0.0)
    (folder / "runs").mkdir(parents=True, exist_ok=True)
    work = Path(tempfile.mkdtemp(prefix="run-", dir=folder / "runs"))
    try:
        r = run_local(scenario(**options), work / "out", seed=seed, threads=2)
        e = r.series("emg-SOL")
        t, v = np.asarray(e.times_ms, float), np.asarray(e.values, float)

        def peak_to_peak(pulse: int, lo: float, hi: float) -> float:
            start = FIRST_MS + pulse * period_ms
            k = (t >= start + lo) & (t < start + hi)
            return float(v[k].max() - v[k].min())

        out = {"name": name, "seed": seed, **options, "engine": r.engine_version,
               "m_mv": [peak_to_peak(k, 2.0, 20.0) for k in range(pulses)],
               "h_mv": [peak_to_peak(k, 20.0, 55.0) for k in range(pulses)]}
        if hasattr(r, "close"):
            r.close()
        path.parent.mkdir(parents=True, exist_ok=True)
        partial = path.with_suffix(".partial")
        partial.write_text(json.dumps(out), encoding="utf-8")
        partial.replace(path)
    finally:
        shutil.rmtree(work, ignore_errors=True)


def recruitment_cases() -> dict[str, dict]:
    return {f"recruitment/i{c:g}-s{seed}": {"seed": seed, "current_ma": c} for seed in SEEDS for c in CURRENTS_MA}


def recruitment(folder: Path, seed: int) -> dict | None:
    """The currents of the three sizes in one seed, from its recruitment curve; ``None`` when a run is missing."""
    d = [read(folder, f"recruitment/i{c:g}-s{seed}") for c in CURRENTS_MA]
    if not all(d):
        return None
    m, h = np.array([r["m_mv"][0] for r in d]), np.array([r["h_mv"][0] for r in d])
    top = int(np.argmax(h))
    mmax, hmax = float(m.max()), float(h[top])
    rise = np.maximum.accumulate(h[: top + 1]) + 1e-9 * np.arange(top + 1)  # np.interp needs it to increase
    wanted = {"small": 0.19 * mmax, "half": 0.5 * hmax, "large": min(0.42 * mmax, 0.97 * hmax)}
    return {"mmax": mmax, "hmax": hmax,
            **{size: round(float(np.interp(x, rise, CURRENTS_MA[: top + 1])), 3) for size, x in wanted.items()}}


def cases(folder: Path) -> dict[str, dict]:
    """The runs of steps 2 and 3, which need the recruitment curves."""
    out = {}
    for seed in SEEDS:
        sizes = recruitment(folder, seed)
        if sizes is None:
            raise SystemExit(f"runs of the recruitment curve of seed {seed} are missing: run again")
        for size in SIZES:
            base = {"seed": seed, "current_ma": sizes[size]}
            for scale in SCALES:
                out[f"scale-{scale:.2f}/{size}-s{seed}"] = {**base, "scale": scale}
            for label, values in VALUES.items():
                for half in (False, True):
                    more = {**base, "values": values, "half_step": half}
                    where = label + ("-half-step" if half else "")
                    for dt in INTERVALS_MS:
                        if not half or (size, dt) in HALF_STEP:
                            out[f"{where}/{size}-pair-{dt}-s{seed}"] = {**more, "pulses": 2, "period_ms": float(dt)}
                    if not half or (size, "train") in HALF_STEP:
                        out[f"{where}/{size}-train-s{seed}"] = {**more, "pulses": 10, "period_ms": 1000.0}
    return out


def launch_all(folder: Path, todo: dict[str, dict], jobs: int) -> int:
    def launch(item):
        name, options = item
        p = subprocess.run([sys.executable, __file__, "one", "--out", str(folder), "--name", name, "--options",
                            json.dumps(options)], capture_output=True, text=True)
        print(name, "done" if p.returncode == 0 else p.stderr[-600:], flush=True)
        return p.returncode != 0

    missing = [(n, o) for n, o in todo.items() if read(folder, n) is None]
    with ThreadPoolExecutor(jobs) as pool:
        return sum(pool.map(launch, missing))


def run(folder: Path, jobs: int) -> None:
    failed = launch_all(folder, recruitment_cases(), jobs)
    if not failed:
        failed = launch_all(folder, cases(folder), jobs)
    if failed:
        raise SystemExit(f"{failed} runs failed")


def engine_rule(tau: float, variation: float, period_ms: float, pulses: int) -> list[float]:
    """The fraction of the conductance at each pulse: each takes VARIATION% of what is left (``SynapseGroup``)."""
    a, out = 1.0 - variation / 100.0, [1.0]
    for _ in range(pulses - 1):
        out.append(a * out[-1] + (1.0 - a * out[-1]) * (1.0 - math.exp(-period_ms / tau)))
    return out


def fixed_rule(tau: float, variation: float, period_ms: float, pulses: int) -> list[float]:
    """Not in the engine: each pulse takes the synapse to 1 − VARIATION%, so the losses of a train do not add up."""
    return [1.0] + [1.0 - variation / 100.0 * math.exp(-period_ms / tau)] * (pulses - 1)


class ShortCut:
    def __init__(self, folder: Path):
        self.reflex = {}
        for size in SIZES:
            for seed in SEEDS:
                d = [read(folder, f"scale-{scale:.2f}/{size}-s{seed}") for scale in SCALES]
                if not all(d):
                    raise SystemExit(f"runs with the conductances scaled are missing ({size}, seed {seed}): run again")
                h = np.array([r["h_mv"][0] for r in d])
                self.reflex[size, seed] = 100.0 * h / h[-1]

    def left(self, size: str, seed: int, fraction: float) -> float:
        return float(np.interp(fraction, SCALES, self.reflex[size, seed]))

    def fraction(self, size: str, seed: int, left: float) -> float:
        """The fraction of the conductance that leaves ``left``% of the reflex."""
        rise = np.maximum.accumulate(self.reflex[size, seed]) + 1e-9 * np.arange(len(SCALES))
        return float(np.interp(left, rise, SCALES))

    def value(self, rule, tau: float, variation: float, size: str, what) -> float:
        if what in ("second pulse", "plateau"):
            s = rule(tau, variation, 1000.0, 10)
            pulses = s[1:2] if what == "second pulse" else s[4:]
        else:
            pulses = rule(tau, variation, float(what), 2)[1:]
        return statistics.mean(self.left(size, seed, x) for seed in SEEDS for x in pulses)

    def fall(self, rule, tau: float, variation: float, rate_hz: float) -> float:
        s = rule(tau, variation, 1000.0 / rate_hz, 10)[1:]
        return 100.0 - statistics.mean(statistics.median(self.left("half", seed, x) for x in s) for seed in SEEDS)


def rms(errors) -> float:
    errors = list(errors)
    return math.sqrt(sum(e * e for e in errors) / len(errors))


def spread(values, decimals: int = 0) -> str:
    return f"{statistics.mean(values):.{decimals}f} ({min(values):.{decimals}f}–{max(values):.{decimals}f})"


def measured(folder: Path, where: str, size: str, what) -> list[float]:
    """What is left of the reflex (%), one value per seed, in the runs of step 3."""
    kind = "train" if what in ("second pulse", "plateau") else f"pair-{what}"
    out = []
    for seed in SEEDS:
        d = read(folder, f"{where}/{size}-{kind}-s{seed}")
        if d:
            h = d["h_mv"]
            out.append(100.0 * (statistics.mean(h[4:]) if what == "plateau" else h[1]) / h[0])
    return out


def name_of(what) -> str:
    return f"pair, {what / 1000:g} s" if isinstance(what, int) else f"train at 1 Hz, {what}"


def report(folder: Path) -> None:
    cut = ShortCut(folder)
    sizes = {seed: recruitment(folder, seed) for seed in SEEDS}
    if not all(sizes.values()):
        raise SystemExit("runs of the recruitment curves are missing: run again")
    print("## The first reflex, and how much of the conductance halves it: mean of the seeds (range)\n")
    print("| size | current (mA) | % of Mmax | % of Hmax | fall of the conductance that halves the reflex (%) |")
    print("|---|---|---|---|---|")
    for size in SIZES:
        h = {seed: read(folder, f"scale-1.00/{size}-s{seed}")["h_mv"][0] for seed in SEEDS}
        print(f"| {size} | {spread([sizes[s][size] for s in SEEDS], 2)} | "
              f"{spread([100 * h[s] / sizes[s]['mmax'] for s in SEEDS])} | {spread([100 * h[s] / sizes[s]['hmax'] for s in SEEDS])} | "
              f"{spread([100 * (1 - cut.fraction(size, s, 50.0)) for s in SEEDS])} |")
    lines = {(size, what): None for _, size, what, _ in PEOPLE}
    print("\n## The runs against the short cut: what is left of the first reflex (%), mean of the seeds (range)\n")
    print("| size | protocol | " + " | ".join(
        f"{t:g} ms, {v:g}%: runs | half the step | short cut" for t, v in VALUES.values()) + " |")
    print("|---|---|" + "---|" * (3 * len(VALUES)))
    for size, what in lines:
        cells = []
        for label, values in VALUES.items():
            for where in (label, label + "-half-step"):
                v = measured(folder, where, size, what)
                cells.append((spread(v) if v else "–") + (f" [{len(v)} of {len(SEEDS)} seeds]" if 0 < len(v) < len(SEEDS) else ""))
            cells.append(f"{cut.value(engine_rule, *values, size, what):.0f}")
        print(f"| {size} | {name_of(what)} | " + " | ".join(cells) + " |")

    grid = [(float(t), float(v)) for t in TAUS for v in VARIATIONS]
    table = {rule: {g: [cut.value(rule, *g, size, what) - people for _, size, what, people in PEOPLE] for g in grid}
             for rule in (engine_rule, fixed_rule)}
    trains = {g: [cut.fall(engine_rule, *g, hz) - x for hz, x in zip(RATES_HZ, FALL)] for g in grid}

    def nearest(rule, lines_used):
        return min(grid, key=lambda g: rms(table[rule][g][k] for k in lines_used))

    chosen, fixed = nearest(engine_rule, TARGETS), nearest(fixed_rule, TARGETS)
    columns = [("the profile", engine_rule, PROFILE), ("nearest to the four targets", engine_rule, chosen),
               ("a fixed value after each pulse", fixed_rule, fixed)]
    print("\n## People and the short cut: what is left of the first reflex (%)\n")
    print("| source | size | protocol | people | conductance that it asks for (%) | "
          + " | ".join(f"{n}: {t:g} ms, {v:g}%" for n, _, (t, v) in columns) + " |")
    print("|---|---|---|---|---|" + "---|" * len(columns))
    for k, (source, size, what, people) in enumerate(PEOPLE):
        asked = spread([100 * cut.fraction(size, s, people) for s in SEEDS])
        print(f"| {source}{' *' if k in TARGETS else ''} | {size} | {name_of(what)} | {people:g} | {asked} | "
              + " | ".join(f"{cut.value(rule, *g, size, what):.0f}" for _, rule, g in columns) + " |")
    for hz, x in zip(RATES_HZ, FALL):
        asked = spread([100 * cut.fraction("half", s, 100 - x) for s in SEEDS])
        print(f"| Cenal Cisneros et al. (2026) | half | train at {hz:g} Hz, median of pulses 2 to 10 | {100 - x:.0f} | {asked} | "
              + " | ".join(f"{100 - cut.fall(rule, *g, hz):.0f}" for _, rule, g in columns) + " |")
    print("| rms error of the four targets | | | | | "
          + " | ".join(f"{rms(table[rule][g][k] for k in TARGETS):.1f}" for _, rule, g in columns) + " |")
    print("\n* the four targets of the fit; the other lines are predictions\n")
    inside = sum(all(abs(table[engine_rule][g][k]) <= 10.0 for k in TARGETS) for g in grid)
    print(f"Pairs of values of the grid ({len(grid)}) with the four targets within 10 points: {inside} with the rule of the "
          f"engine, {sum(all(abs(table[fixed_rule][g][k]) <= 10.0 for k in TARGETS) for g in grid)} with a fixed value\n")

    protocols = {"Floeter and Kohn, trains": (0, 1, 2, 3), "Ozyurt et al., pairs": (4, 5, 6),
                 "Field-Fote et al., pairs": (8, 9, 10, 11), "Stein et al., pairs": (12, 13, 14, 15)}

    def errors(g):
        return [rms(table[engine_rule][g][k] for k in used) for used in protocols.values()] + [rms(trains[g])]

    print("## The pair of values nearest to each protocol alone, and its rms error (points) in the others\n")
    names = [*protocols, "Cenal Cisneros et al., trains"]
    print("| fitted to | TAU (ms) | VARIATION (%) | " + " | ".join(names) + " |")
    print("|---|---|---|" + "---|" * len(names))
    print("| the profile | {:g} | {:g} | ".format(*PROFILE) + " | ".join(f"{x:.1f}" for x in errors(PROFILE)) + " |")
    for k, name in enumerate(names):
        g = nearest(engine_rule, protocols[name]) if name in protocols else min(grid, key=lambda g: rms(trains[g]))
        print(f"| {name} | {g[0]:g} | {g[1]:g} | " + " | ".join(f"{x:.1f}" for x in errors(g)) + " |")
    print("\nengine " + read(folder, f"scale-1.00/half-s{SEEDS[0]}")["engine"])


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("command", choices=["run", "one", "report"])
    p.add_argument("--out", required=True, help="the folder of the records")
    p.add_argument("--jobs", type=int, default=6, help="runs at a time (each takes two threads)")
    p.add_argument("--name", help="for one: the record to write")
    p.add_argument("--options", help="for one: the options of the run, in JSON")
    args = p.parse_args()
    if hasattr(sys.stdout, "reconfigure"):
        sys.stdout.reconfigure(encoding="utf-8")  # the tables have en dashes
    folder = Path(args.out)
    if args.command == "one":
        one(folder, args.name, json.loads(args.options))
    elif args.command == "run":
        run(folder, args.jobs)
    else:
        report(folder)


if __name__ == "__main__":
    main()
