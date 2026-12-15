"""The sizes of the motor units that stay after a loss, with the two rules of reinnervation: the
measure of issue #122, with pyremoto.

**The rules.** ``reinnervation`` is the fraction of the fibers of the lost motoneurons that the
ones that stay adopt (issue #91). With the rule ``uniform`` (the default) every unit that stays
takes the same share, so its twitch and its MUAP grow by one factor. With ``neighbors`` (issue
#122) the fibers of each lost unit go to eight units that stay, drawn at random and ranked from the
largest to the smallest, which take 0.35, 0.35, 0.1, 0.1, 0.03, 0.03, 0.02 and 0.02 of them, the
rule of the model of Sleutjes et al. (2023, J Neural Eng 20:056039). The fibers adopted in all are
the same.

**The runs.** The soleus of ``projectfr-h-reflex-m-wave`` (900 motoneurons), a run of 1 ms for
the table of its motor units, with each seed of the subject (``--subjects``, settings
``subjectSeed``), which draws the positions of the units and the neighbors. For each seed, the
healthy pool and every combination of the loss (``--losses``, from the largest motoneuron down),
the reinnervated fraction (``--fractions``) and the rule. 0.65 is the middle of the efficacy of
60 to 70% that Sleutjes et al. found plausible.

**The measures**, over the units that stay, from ``tabela-unidades-motoras-SOL``:

- the factor of each unit, its twitch over that of the same unit in the healthy pool: the share of
  the units that adopted nothing (factor 1), the smallest, the median and the largest;
- the size of each unit at the skin, the amplitude of its MUAP times the attenuation to the skin,
  over the median size of the healthy pool: the median, the 90th percentile and the largest, and
  the share of the units that stay smaller than that median, units of a normal or low voltage;
- the largest unit as a share of the sum of the sizes of the units that stay, a stand-in for the
  largest step of a scan of the M wave over its maximum (it ignores the cancellation of phases and
  the thresholds of the axons);
- the mean size of the units that stay over that of the healthy pool.

Run::

    python python/examples/reinnervation_sizes.py --out results/reinnervation

It needs pyremoto and ``remoto-cli.jar`` (``REMOTO_JAR``, or built in the repository). It writes
``units.csv`` (one row per run) and ``report.md``.
"""

from __future__ import annotations

import argparse
import csv
import statistics
import sys
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto import Scenario, run_local  # noqa: E402

BASE = Path(__file__).resolve().parents[2] / "scenarios" / "projectfr-h-reflex-m-wave.json"
POOL = "SOL"
TABLE = f"tabela-unidades-motoras-{POOL}"
RULES = ("uniform", "neighbors")


def scenario(subject: int, loss: float, fraction: float, rule: str) -> Scenario:
    s = Scenario.load(BASE)
    settings = s.data["legacy"].setdefault("settings", {})
    settings["subjectSeed"] = subject
    if loss > 0:
        settings["motoneuronLoss"] = {POOL: loss}
        settings["reinnervation"] = {POOL: fraction}
        settings["reinnervationRule"] = {POOL: rule}
    return s


def units(subject: int, loss: float, fraction: float, rule: str, folder: Path) -> list[dict]:
    name = f"s{subject}-l{loss}-r{fraction}-{rule}"
    run = run_local(scenario(subject, loss, fraction, rule), folder / name, duration_ms=1)
    rows = []
    for row in run.table(TABLE):
        rows.append({"unit": int(row["unidade"]), "twitch": float(row["pico_abalo[N]"]),
                     "size": float(row["amplitude_muap[mV]"]) * (1 - float(row["atenuacao[%]"]) / 100)})
    rows.sort(key=lambda r: r["unit"])
    return rows


def measure(healthy: list[dict], lost: list[dict], loss: float) -> dict:
    n = len(healthy)
    kept = n - int(n * loss)  # the motoneurons lost are the last int(n * loss), from the largest down
    ref = statistics.median(r["size"] for r in healthy)
    factor = np.array([b["twitch"] / a["twitch"] for a, b in zip(healthy[:kept], lost[:kept])])
    size = np.array([r["size"] for r in lost[:kept]]) / ref
    return {"kept": kept, "adopted_nothing": float(np.mean(factor == 1)),
            "factor_min": float(factor.min()), "factor_median": float(np.median(factor)),
            "factor_max": float(factor.max()),
            "size_median": float(np.median(size)), "size_p90": float(np.quantile(size, 0.9)),
            "size_max": float(size.max()), "below_median": float(np.mean(size < 1)),
            "largest_share": float(size.max() / size.sum()),
            "mean_ratio": float(size.mean() / (np.mean([r["size"] for r in healthy]) / ref))}


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--out", required=True)
    p.add_argument("--subjects", type=int, nargs="+", default=[1, 2, 3, 4, 5])
    p.add_argument("--losses", type=float, nargs="+", default=[0.1, 0.25, 0.5, 0.75, 0.9])
    p.add_argument("--fractions", type=float, nargs="+", default=[0.65, 1.0])
    p.add_argument("--jobs", type=int, default=4)
    args = p.parse_args(argv)
    folder = Path(args.out)
    folder.mkdir(parents=True, exist_ok=True)

    cases = [(s, 0.0, 0.0, "uniform") for s in args.subjects]
    cases += [(s, l, f, r) for s in args.subjects for l in args.losses for f in args.fractions for r in RULES]
    with ThreadPoolExecutor(args.jobs) as pool:
        tables = dict(zip(cases, pool.map(lambda c: units(*c, folder / "runs"), cases)))

    rows = []
    for (s, l, f, r), table in tables.items():
        if l > 0:
            rows.append({"subject": s, "loss": l, "fraction": f, "rule": r,
                         **measure(tables[(s, 0.0, 0.0, "uniform")], table, l)})
    with (folder / "units.csv").open("w", newline="", encoding="utf-8") as fh:
        w = csv.DictWriter(fh, fieldnames=list(rows[0]))
        w.writeheader()
        w.writerows(rows)

    lines = ["# The sizes of the units that stay, with the two rules of reinnervation (issue #122)\n",
             f"The soleus of `{BASE.stem}`, {len(tables[(args.subjects[0], 0.0, 0.0, 'uniform')])} motoneurons; "
             f"seeds of the subject {args.subjects}; the mean over the seeds, and in brackets the smallest "
             "and the largest. Sizes at the skin over the median size of the healthy pool.\n",
             "| Loss | Fraction | Rule | Units that stay | Adopted nothing | Factor: smallest / median / largest "
             "| Size: median / p90 / largest | Smaller than the healthy median | Largest over the sum "
             "| Mean size over the healthy mean |",
             "|---|---|---|---|---|---|---|---|---|---|"]

    def cell(group: list[dict], key: str, digits: int = 2) -> str:
        v = [g[key] for g in group]
        return f"{np.mean(v):.{digits}f} [{min(v):.{digits}f}, {max(v):.{digits}f}]"

    for l in args.losses:
        for f in args.fractions:
            for r in RULES:
                g = [x for x in rows if x["loss"] == l and x["fraction"] == f and x["rule"] == r]
                lines.append(f"| {l} | {f} | {r} | {g[0]['kept']} | {cell(g, 'adopted_nothing')} | "
                             f"{cell(g, 'factor_min')} / {cell(g, 'factor_median')} / {cell(g, 'factor_max')} | "
                             f"{cell(g, 'size_median')} / {cell(g, 'size_p90')} / {cell(g, 'size_max')} | "
                             f"{cell(g, 'below_median')} | "
                             f"{cell(g, 'largest_share', 3)} | {cell(g, 'mean_ratio')} |")
    (folder / "report.md").write_text("\n".join(lines) + "\n", encoding="utf-8")
    print("\n".join(lines))


if __name__ == "__main__":
    main()
