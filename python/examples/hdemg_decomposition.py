"""The decomposition of high-density EMG of pyremoto against the discharges of a public dataset
(issue #116; "The decomposition of high-density EMG" in ``MODEL-NOTES.md``).

Running this file decomposes again the raw EMG of Avrillon et al. (2024; figshare 24640944, CC BY
4.0; ``datasets/avrillon2024.md``), the tibialis anterior of subject S1 from 10 to 80% MVC under four
grids of 64 electrodes, with ``pyremoto.decomposition`` and the settings that MUedit stored with each
file, and measures the agreement of the units found with the two references of the file:

    python python/examples/hdemg_decomposition.py --avrillon DIR --out results/hdemg

``DIR`` is the folder where the record was downloaded. ``--levels 10 30`` and ``--grids 1 2`` choose
the files and the grids (all by default). Each grid is decomposed on its own, in the window where the
target is at least 0.8 of its largest value (``load_avrillon2024_grids``), and compared with:

- **the edited discharges** (``edition.Distimeclean``), those of MUedit after manual editing, the
  units that the authors kept;
- **the automatic discharges** (``signal.Dischargetimes``), those of MUedit before editing.

Both trains are cut to the window; a unit of the reference and a unit found are paired one to one
(the Hungarian assignment on the rate of agreement, RoA), and a pair is a match from a RoA of 0.3, the
threshold of the duplicates of the files. It writes ``agreement.csv``, one line per grid, and
``pairs.csv``, one line per unit of a reference, with the RoA and the lag of its pair (in samples,
added to the reference), and prints the totals.
"""

from __future__ import annotations

import argparse
import csv
import time
from pathlib import Path

import numpy as np

from pyremoto.datasets import load_avrillon2024_grids
from pyremoto.decomposition import agreement, decompose

LEVELS = (10, 20, 30, 40, 50, 60, 70, 80)
MATCH = 0.3


def run(folder: str, out: Path, levels=LEVELS, grids=(1, 2, 3, 4)) -> list[dict]:
    out.mkdir(parents=True, exist_ok=True)
    rows, pairs = [], []
    for level in levels:
        g = load_avrillon2024_grids(folder, f"{level}% MVC")
        p = g.parameters
        for grid in grids:
            t0 = time.perf_counter()
            d = decompose(g.emg[grid - 1], g.rate_hz, window=g.window, extended_channels=int(p["nbextchan"]),
                          iterations=int(p["NITER"]), sil_threshold=float(p["silthr"]),
                          duplicates_threshold=float(p["duplicatesthresh"]))
            seconds = time.perf_counter() - t0
            row = {"level_pct": level, "grid": grid, "window_s": round((g.window[1] - g.window[0]) / g.rate_hz, 2),
                   "found": d.found, "kept": d.units, "seconds": round(seconds, 1)}
            for label, ref in (("edited", g.edited[grid - 1]), ("automatic", g.automatic[grid - 1])):
                a = agreement(d.discharges, ref, window=g.window)
                row[f"{label}_units"] = a.reference
                row[f"{label}_matched"] = a.matched(MATCH)
                row[f"{label}_roa90"] = a.matched(0.9)
                row[f"{label}_median_roa"] = round(a.median_roa(MATCH), 4)
                lag = {j: k for _, j, _, k in a.pairs}
                for j in range(a.reference):
                    pairs.append({"level_pct": level, "grid": grid, "reference": label, "unit": j + 1,
                                  "roa": round(float(a.roa[j]), 4), "lag_samples": lag.get(j, "")})
            rows.append(row)
            print(", ".join(f"{k} {v}" for k, v in row.items()), flush=True)
    for name, table in (("agreement.csv", rows), ("pairs.csv", pairs)):
        with open(out / name, "w", newline="", encoding="utf-8") as f:
            w = csv.DictWriter(f, fieldnames=list(table[0]))
            w.writeheader()
            w.writerows(table)
    for label in ("edited", "automatic"):
        n = sum(r[f"{label}_units"] for r in rows)
        m = sum(r[f"{label}_matched"] for r in rows)
        h = sum(r[f"{label}_roa90"] for r in rows)
        roa = [q["roa"] for q in pairs if q["reference"] == label and q["roa"] >= MATCH]
        print(f"{label}: {m} of {n} units matched (RoA >= {MATCH}), {h} with RoA >= 0.9, "
              f"median RoA of the matches {np.median(roa):.3f}")
    print(f"found {sum(r['kept'] for r in rows)} units in {len(rows)} grids, "
          f"{sum(r['seconds'] for r in rows) / 60:.1f} min")
    return rows


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--avrillon", required=True, help="the folder of the record avrillon2024")
    p.add_argument("--out", default="results/hdemg", help="where to write agreement.csv and pairs.csv")
    p.add_argument("--levels", type=int, nargs="*", default=list(LEVELS), help="the files, in %% MVC")
    p.add_argument("--grids", type=int, nargs="*", default=[1, 2, 3, 4], help="the grids, 1 to 4")
    a = p.parse_args(argv)
    run(a.avrillon, Path(a.out), levels=a.levels, grids=a.grids)


if __name__ == "__main__":
    main()
