"""The parameters of a neuropathy from the exams of the ankle, with the noise of an exam: the
inference and the recovery test of issue #112, with ``pyremoto.inference``.

**The exams and the parameters** are those of the sensitivity study of issue #131
(``disease_sensitivity.py``, section 16 of ``MODEL-NOTES.md``): the M waves of the soleus and of the
tibialis anterior after a supramaximal pulse on the posterior tibial and the common peroneal nerve
(``cmap``), the H reflex of the soleus alone (``h``), and five parameters of a neuropathy, the same in
both pools, each over the range of that study with its source: ``loss`` and ``reinnervation``
(the axis of the loss of motoneurons), ``velocity_mean``, ``velocity_sd`` and ``block`` (the axis of
the demyelination and of the block).

**The measures and the noise of the exam.** A measure enters the inference only with the
coefficient of variation of repeated exams of one person, from a study of test-retest: the
between-session-test coefficients of variation of Kong, Lesser and Gozani (2009, *Biomed Eng
Online* 8:33, doi:10.1186/1475-925X-8-33, Table 4: 29 people, 25 of them with symptoms, two sessions
3 to 7 days apart, each nerve tested twice per session, the cursors set by the device, outliers of
categories I and II removed). The latency of the H reflex takes that of the mean latency of the F
wave of the tibial nerve, a late response along the same nerve and the cord, as a stand-in: that
study has no H reflex. The amplitude of the H reflex, the durations and the areas have no
coefficient of variation from such a study and stay out, unless ``--noise`` gives one.

The latency of the M wave is that of ``remoto sweep``, from the pulse to the start of the first
phase, and its amplitude from the baseline to the peak of that phase (issue #120), as the distal
motor latency and the amplitude of the CMAP of the study, recorded in other muscles and with another
device. The amplitudes of ReMoto are not calibrated against those of a person (issue #112, comment of
13/12): that does not matter in simulated data, where the person and the model are the same, but a
real exam would enter as ratios to a control.

**The runs.** ``run`` draws ``--train`` + ``--test`` rows from the uniform prior over the ranges, each
with a seed of its own (``prior_design``, seed ``--design-seed``), and runs every row in both exams,
in parts of ``--chunk`` rows, ``--jobs`` at a time; a part that is there is not run again.
``design.json`` keeps the rows, their seeds and the SHA-256 of the healthy scenario of each exam
(``Scenario.to_json``), and each row of the measures the engine that ran it, so every run can be
made again.

**The surrogate and the test.** ``report`` trains the surrogate on the first ``--train`` rows (the
last fifth of them held out) and runs the recovery test on the ``--test`` others, which it did not
see: their measures get the noise of the exam (``add_noise``, seed ``--noise-seed``), and the
posterior of each comes from a bank of ``--draws`` draws of the prior. It writes ``surrogate.npz``,
``cases.csv`` (one row per case), ``recovery.csv`` and ``report.md``.

**The check in ReMoto.** ``check`` takes the first ``--cases`` cases of the test, draws a row of each
posterior and runs it in ReMoto: the surrogate against ReMoto where the posterior is, and the
measures of that run against those observed, in standard deviations of the noise.

Run::

    python python/examples/disease_inference.py run --train 2000 --test 400 --jobs 4 --out results/inference
    python python/examples/disease_inference.py report --out results/inference
    python python/examples/disease_inference.py check --cases 50 --jobs 4 --out results/inference

It needs pyremoto and ``remoto-cli.jar`` (``REMOTO_JAR``, or built in the repository).
"""

from __future__ import annotations

import argparse
import csv
import hashlib
import json
import math
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parent))
from disease_sensitivity import EXAMS, PARAMETERS, exam_scenario, runs, value  # noqa: E402

from pyremoto import sweep_local  # noqa: E402
from pyremoto.inference import Bank, Surrogate, add_noise, fit_surrogate, prior_design, recovery  # noqa: E402
from pyremoto.sensitivity import SEED, Design  # noqa: E402

#: The coefficient of variation of each measure in repeated exams of one person, with its source.
NOISE = {
    "M_SOL_latency": (0.095, "distal motor latency, tibial nerve (Kong et al., 2009, Table 4)"),
    "M_SOL_amp": (0.236, "CMAP amplitude, tibial nerve (Kong et al., 2009, Table 4)"),
    "M_TA_latency": (0.081, "distal motor latency, deep peroneal nerve (Kong et al., 2009, Table 4)"),
    "M_TA_amp": (0.187, "CMAP amplitude, deep peroneal nerve (Kong et al., 2009, Table 4)"),
    "H_SOL_latency": (0.038, "mean F-wave latency, tibial nerve, as a stand-in (Kong et al., 2009, Table 4)"),
}

#: The two axes of the disease of issue #136.
AXES = {"loss of motoneurons and reinnervation": ("loss", "reinnervation"),
        "demyelination and conduction block": ("velocity_mean", "velocity_sd", "block")}

LEVELS = (0.5, 0.8, 0.9, 0.95)
BOUNDS = {name: limits for name, (limits, _) in PARAMETERS.items()}


def _part(folder: Path, exam: str, start: int) -> Path:
    return folder / f"{exam}-{start:06d}.json"


def _sweep(folder: Path, rows: list[dict], exams, chunk: int, jobs: int, threads: int, prefix: str = "") -> None:
    parts = [(exam, start) for exam in exams for start in range(0, len(rows), chunk)]
    todo = [(exam, start) for exam, start in parts if not _part(folder, prefix + exam, start).exists()]
    print(f"{len(rows)} runs per exam, {len(parts) - len(todo)} of {len(parts)} parts done", flush=True)

    def one(part):
        exam, start = part
        result = sweep_local(exam_scenario(exam), measures=EXAMS[exam]["measures"],
                             design=runs(_Rows(rows[start:start + chunk])), threads=threads)
        measured = [{k: (None if isinstance(v, float) and math.isnan(v) else v) for k, v in row.items()}
                    for row in result]
        _part(folder, prefix + exam, start).write_text(json.dumps(measured), encoding="utf-8")
        return f"{prefix}{exam} {start}..{start + chunk - 1}"

    with ThreadPoolExecutor(jobs) as pool:
        for done in pool.map(one, todo):
            print("done", done, flush=True)


class _Rows:
    """What ``runs`` of the sensitivity study reads of a design: its rows."""

    def __init__(self, rows):
        self.rows = rows


def run(args: argparse.Namespace) -> None:
    folder = Path(args.out)
    folder.mkdir(parents=True, exist_ok=True)
    design = prior_design(BOUNDS, args.train + args.test, seed=args.design_seed)
    kept = {"design_seed": args.design_seed, "train": args.train, "test": args.test, "names": design.names,
            "bounds": design.bounds, "rows": design.rows,
            "scenarios": {exam: {"name": exam_scenario(exam).name, "step_ms": exam_scenario(exam).step_ms,
                                 "duration_ms": exam_scenario(exam).duration_ms,
                                 "sha256": hashlib.sha256(exam_scenario(exam).to_json().encode("utf-8")).hexdigest()}
                          for exam in EXAMS}}
    path = folder / "design.json"
    if path.exists():
        old = json.loads(path.read_text(encoding="utf-8"))
        if old["rows"] != json.loads(json.dumps(design.rows)) or old["scenarios"] != kept["scenarios"]:
            sys.exit(f"{path} holds another design or other scenarios: give the arguments it was made with, "
                     "or another --out")
    else:
        path.write_text(json.dumps(kept, indent=1), encoding="utf-8")
    _sweep(folder, design.rows, list(EXAMS), args.chunk, args.jobs, args.threads)


def _load(folder: Path):
    kept = json.loads((folder / "design.json").read_text(encoding="utf-8"))
    rows = kept["rows"]
    measured = [dict() for _ in rows]
    engines = set()
    for exam in EXAMS:
        got = []
        for path in sorted(folder.glob(f"{exam}-*.json")):
            got += json.loads(path.read_text(encoding="utf-8"))
        if len(got) != len(rows):
            sys.exit(f"{exam}: {len(got)} of {len(rows)} runs; run them first")
        for row, wanted, out in zip(got, rows, measured):
            if row[SEED] != wanted[SEED]:
                sys.exit(f"{exam}: the runs are not in the order of the design")
            engines.add(row["engineVersion"])
            out |= {m: value(row, m) for m in EXAMS[exam]["measures"]}
    return kept, rows, measured, sorted(engines)


def _noise(args: argparse.Namespace) -> dict[str, tuple[float, str]]:
    noise = dict(NOISE)
    for item in args.noise or []:
        name, _, cv = item.partition("=")
        noise[name] = (float(cv), "given with --noise")
    return noise


def report(args: argparse.Namespace) -> None:
    folder = Path(args.out)
    kept, rows, measured, engines = _load(folder)
    noise = _noise(args)
    cv = {k: v for k, (v, _) in noise.items()}
    train, test = kept["train"], kept["test"]
    surrogate = fit_surrogate(rows[:train], measured[:train], BOUNDS, list(noise), hidden=args.hidden,
                              epochs=args.epochs, seed=args.fit_seed)
    surrogate.save(folder / "surrogate.npz")
    bank = Bank(surrogate, args.draws, seed=args.bank_seed)
    rng = np.random.default_rng(args.noise_seed)
    truths, observations, skipped = [], [], 0
    for row, m in zip(rows[train:train + test], measured[train:train + test]):
        if not all(math.isfinite(m[k]) and m[k] > 0 for k in cv):
            skipped += 1
            continue
        truths.append(row)
        observations.append(add_noise({k: m[k] for k in cv}, cv, rng))
    result = recovery(bank, truths, observations, cv, levels=LEVELS)
    with (folder / "cases.csv").open("w", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, list(result.cases[0]) + [f"obs_{k}" for k in cv])
        writer.writeheader()
        for case, obs in zip(result.cases, observations):
            writer.writerow({k: f"{v:.6g}" for k, v in case.items()} | {f"obs_{k}": f"{obs[k]:.6g}" for k in cv})
    with (folder / "recovery.csv").open("w", newline="", encoding="utf-8") as f:
        writer = csv.writer(f)
        writer.writerow(["parameter", "contraction", "error", "prior_error", "n", "calibrated"]
                        + [f"coverage_{level:g}" for level in LEVELS] + [f"band_{level:g}" for level in LEVELS])
        for name, index in result.parameters.items():
            writer.writerow([name, f"{index.contraction:.4f}", f"{index.error:.4g}", f"{index.prior_error:.4g}",
                             index.n, index.calibrated] + [f"{index.coverage[level]:.4f}" for level in LEVELS]
                            + [f"{index.band[level][0]:.4f}-{index.band[level][1]:.4f}" for level in LEVELS])
    lines = ["# Recovery of the parameters of a neuropathy from the exams of the ankle (issue #112)\n",
             f"Conditions: {train} runs to train the surrogate ({surrogate.n_train} trained on, "
             f"{surrogate.n_held_out} held out, {surrogate.settings['left_out']} left out), {len(truths)} cases "
             f"to test ({skipped} without every measure), drawn from the uniform prior with the seed "
             f"{kept['design_seed']}; surrogate {list(args.hidden)}, {args.epochs} epochs, seed {args.fit_seed}, "
             f"weights of the epoch {surrogate.epoch}; bank of {args.draws} draws, seed {args.bank_seed}; "
             f"noise seed {args.noise_seed}; engine {', '.join(engines)}; "
             + "; ".join(f"`{exam}` {s['duration_ms']:g} ms, step {s['step_ms']:g} ms, SHA-256 {s['sha256'][:12]}"
                         for exam, s in kept["scenarios"].items()) + ".\n",
             "## The noise of the exam and the error of the surrogate\n",
             "| Measure | Coefficient of variation | Source | Surrogate error (held out) |", "|---|---|---|---|"]
    for k, (v, source) in noise.items():
        lines.append(f"| `{k}` | {v:.3f} | {source} | {surrogate.error[surrogate.measures.index(k)]:.4f} |")
    lines += ["\nThe error of the surrogate is the root mean square of the error of the logarithm: 0.01 is "
              "about 1% of the measure.\n",
              "## The recovery\n",
              f"Effective sample size of the posteriors: {result.ess_min:.0f} at least, {result.ess_median:.0f} "
              "in the median.\n",
              "| Parameter | Axis | Coverage 0.5 / 0.8 / 0.9 / 0.95 | Calibrated | Contraction | RMS error (prior) |",
              "|---|---|---|---|---|---|"]
    for name, index in result.parameters.items():
        axis = next(a for a, names in AXES.items() if name in names)
        lines.append(f"| `{name}` | {axis} | " + " / ".join(f"{index.coverage[level]:.3f}" for level in LEVELS)
                     + f" | {'yes' if index.calibrated else 'no'} | {index.contraction:.2f} | "
                     f"{index.error:.3g} ({index.prior_error:.3g}) |")
    lines.append("\nThe band of 99% of a coverage of " + f"{len(truths)} cases: "
                 + ", ".join(f"{level:g}: {b[0]:.3f} to {b[1]:.3f}"
                             for level, b in next(iter(result.parameters.values())).band.items()) + ".\n")
    (folder / "report.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines))


def check(args: argparse.Namespace) -> None:
    folder = Path(args.out)
    kept, rows, measured, _ = _load(folder)
    surrogate = Surrogate.load(folder / "surrogate.npz")
    cv = {k: v for k, (v, _) in _noise(args).items() if k in surrogate.measures}
    bank = Bank(surrogate, args.draws, seed=args.bank_seed)
    cases = list(csv.DictReader((folder / "cases.csv").open(encoding="utf-8")))[:args.cases]
    drawn = []
    for case in cases:
        observed = {k: float(case[f"obs_{k}"]) for k in cv}
        drawn += bank.posterior(observed, cv).draw(1, seed=args.draw_seed + int(case["case"]),
                                                   run_seed=1 + int(case["case"]))
    _sweep(folder, drawn, list(EXAMS), args.chunk, args.jobs, args.threads, prefix="check-")
    remoto = [dict() for _ in drawn]
    for exam in EXAMS:
        got = []
        for path in sorted(folder.glob(f"check-{exam}-*.json")):
            got += json.loads(path.read_text(encoding="utf-8"))
        for row, out in zip(got, remoto):
            out |= {m: value(row, m) for m in EXAMS[exam]["measures"]}
    predicted = surrogate.predict(drawn)
    lines = [f"# Check in ReMoto of {len(cases)} posteriors (issue #112)\n",
             "A row drawn from the posterior of each case, run in ReMoto. `surrogate - ReMoto`: the root mean square "
             "of the difference of the logarithms, against the held-out error of the surrogate. `ReMoto - observed`: "
             "the root mean square of the difference of the logarithms over the standard deviation of the noise "
             "(about 1 if the posterior is right and narrow), and the share within 1.645 of them (about 0.9).\n",
             "| Measure | surrogate - ReMoto | held-out error | ReMoto - observed (sd) | within 1.645 sd |",
             "|---|---|---|---|---|"]
    for k, c in cv.items():
        sigma = math.sqrt(math.log1p(c * c))
        pairs = [(math.log(p[k]), math.log(r[k]), math.log(float(case[f"obs_{k}"])))
                 for p, r, case in zip(predicted, remoto, cases) if math.isfinite(r[k]) and r[k] > 0]
        surr = math.sqrt(np.mean([(a - b) ** 2 for a, b, _ in pairs]))
        z = [(b - o) / sigma for _, b, o in pairs]
        lines.append(f"| `{k}` | {surr:.4f} | {surrogate.error[surrogate.measures.index(k)]:.4f} | "
                     f"{math.sqrt(np.mean(np.square(z))):.2f} | {np.mean(np.abs(z) < 1.645):.2f} |")
    (folder / "check.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines))


def main(argv: list[str] | None = None) -> None:
    parser = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    sub = parser.add_subparsers(dest="command", required=True)
    for name in ("run", "report", "check"):
        p = sub.add_parser(name)
        p.add_argument("--out", required=True)
        p.add_argument("--noise", action="append", metavar="MEASURE=CV",
                       help="the coefficient of variation of one more measure, or another for one of them")
        if name in ("run", "check"):
            p.add_argument("--chunk", type=int, default=50, help="rows per sweep (default 50)")
            p.add_argument("--jobs", type=int, default=1, help="sweeps at a time (default 1)")
            p.add_argument("--threads", type=int, default=1, help="engine threads of each sweep (default 1)")
        if name in ("report", "check"):
            p.add_argument("--draws", type=int, default=500_000, help="draws of the bank (default 500000)")
            p.add_argument("--bank-seed", type=int, default=112)
    r = sub.choices["run"]
    r.add_argument("--train", type=int, default=2000)
    r.add_argument("--test", type=int, default=400)
    r.add_argument("--design-seed", type=int, default=112)
    p = sub.choices["report"]
    p.add_argument("--hidden", type=int, nargs="+", default=[64, 64])
    p.add_argument("--epochs", type=int, default=4000)
    p.add_argument("--fit-seed", type=int, default=112)
    p.add_argument("--noise-seed", type=int, default=112)
    c = sub.choices["check"]
    c.add_argument("--cases", type=int, default=50)
    c.add_argument("--draw-seed", type=int, default=112)
    args = parser.parse_args(argv)
    {"run": run, "report": report, "check": check}[args.command](args)


if __name__ == "__main__":
    main()
