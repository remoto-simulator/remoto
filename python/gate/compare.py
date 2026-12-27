"""The comparison of the gate: the predictions against people, by the rules of section 42 of the model notes.

    python compare.py predictions.json --deposited https://doi.org/10.5281/zenodo.… --sha256 <of that file>

It runs after ``predict.py write`` and after the file is in a public repository kept by a third party. It writes
``comparison.json`` and ``comparison.md`` beside the predictions. This is the only program of the gate that has the values
of people, and it runs no simulation.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import math
import sys
from dataclasses import dataclass
from pathlib import Path
from typing import Any, Sequence

import numpy as np

sys.path[:0] = [str(Path(__file__).resolve().parent), str(Path(__file__).resolve().parents[1] / "src")]

import conditions as c


@dataclass(frozen=True)
class People:
    """A row of the list: the quartiles of the people, and the median or, in its place, the mean."""

    group: str
    name: str
    q1: float
    median: float
    q3: float
    unit: str


POOL, NERVE, H_REFLEX, STRETCH = "motor pool", "nerve", "H reflex", "stretch reflex"

#: The table of section 42.2; measure 12 is that of the note of 2026-12-23 on its recorded files (section 42.5).
PEOPLE = {
    1: People(POOL, "ΔF, SOL", 2.11, 2.79, 3.20, "pps"),
    2: People(POOL, "peak rate, TA", 14.1, 15.3, 16.3, "pps"),
    3: People(POOL, "recruitment threshold, TA", 6.1, 8.6, 9.7, "% of the maximum"),
    4: People(POOL, "variation of the rate, SOL", 6.9, 8.9, 10.4, "%"),
    5: People(POOL, "rate on the plateau, MG", 7.7, 8.8, 9.9, "pps"),
    6: People(POOL, "CV of the torque, dorsiflexion", 1.56, 1.76, 2.13, "%"),
    7: People(NERVE, "M wave at 1.5 times its threshold, SOL", 41.6, 53.0, 64.4, "% of Mmax"),
    8: People(NERVE, "time to the peak of the twitch, plantar flexors", 107.7, 116.1, 124.5, "ms"),
    9: People(H_REFLEX, "H reflex at 1.5 times the motor threshold, SOL", 16.3, 25.0, 33.7, "% of Mmax"),
    10: People(H_REFLEX, "second H reflex over the first, 100 ms apart, SOL", 0.20, 0.32, 0.44, ""),
    11: People(H_REFLEX, "latency of the H reflex, SOL", 26.0, 27.5, 28.9, "ms"),
    12: People(STRETCH, "latency of the first response, SOL", 40.4, 41.5, 43.3, "ms"),
}
#: Measure 11 is published beside the mean of the people of measure 7 (section 42.5).
OTHER_LATENCY = 30.6
#: Section 42.4: how many hits each group needs.
ENOUGH = {POOL: 3, NERVE: 1, H_REFLEX: 2, STRETCH: 1}
#: The fewest seeds with a value that give a median: with fewer, the model gives no value.
MIN_SEEDS = 3


def over_seeds(values: Sequence[float | None]) -> float | None:
    """The median over the seeds that have a value; None when most of them have none."""
    kept = [v for v in values if v is not None]
    return float(np.median(kept)) if len(kept) >= MIN_SEEDS else None


def compare(data: dict[str, Any]) -> dict[str, Any]:
    """The hits, the verdict of each group and the comparator, from the predictions."""
    values: dict[tuple[str, int, float, int], dict[str, Any]] = {}
    for row in data["values"]:
        key = (row["model"], row["measure"], row["step_factor"], row["seed"])
        if key in values:
            raise ValueError(f"the predictions have two values for {key}")
        values[key] = row
    asked = {(model, k, f, s) for model in c.MODELS for k in PEOPLE for f in c.STEP_FACTORS for s in c.SEEDS}
    if set(values) != asked:
        raise ValueError(f"the predictions are not those of the protocol: {len(asked - set(values))} values missing and "
                         f"{len(set(values) - asked)} that it does not have")

    measures = []
    for k, people in PEOPLE.items():
        row: dict[str, Any] = {"measure": k, "group": people.group, "name": people.name, "unit": people.unit,
                               "people": [people.q1, people.median, people.q3]}
        for model in c.MODELS:
            found, everyone = ([over_seeds([values[model, k, f, s][field] for s in c.SEEDS]) for f in c.STEP_FACTORS]
                               for field in ("value", "all_units"))
            whole, half = found
            inside = [v is not None and people.q1 <= v <= people.q3 for v in found]
            row[model] = {"value": whole, "value_at_half_step": half, "inside": inside, "hit": all(inside),
                          "all_units": everyone[0], "all_units_at_half_step": everyone[1],
                          "distance_iqr": None if None in found else abs(whole - people.median) / (people.q3 - people.q1),
                          "seeds": [values[model, k, 1.0, s]["value"] for s in c.SEEDS],
                          # only where the whole pool does not fire in the maximal contraction
                          "maximum_at_hz": next((d["maximum_at_hz"] for f in c.STEP_FACTORS for s in c.SEEDS
                                                 if (d := values[model, k, f, s].get("detail")) and d.get("whole_pool") is False), None),
                          "why": sorted({values[model, k, f, s]["why"] for f in c.STEP_FACTORS for s in c.SEEDS} - {None})}
        row["closer"] = _closer(row)
        measures.append(row)

    groups = {}
    for name, enough in ENOUGH.items():
        own = [r for r in measures if r["group"] == name]
        hits = sum(r[c.CALIBRATED]["hit"] for r in own)
        groups[name] = {"hits": hits, "of": len(own), "enough": enough, "passes": hits >= enough,
                        "hits_of_the_comparator": sum(r[c.COMPARATOR]["hit"] for r in own)}
    return {"measures": measures, "groups": groups,
            "calibrated_closer": [r["measure"] for r in measures if r["closer"] == c.CALIBRATED],
            "comparator_closer": [r["measure"] for r in measures if r["closer"] == c.COMPARATOR],
            "neither": [r["measure"] for r in measures if r["closer"] is None],
            "decided_by_a_missing_value": [r["measure"] for r in measures if r["closer"] is not None
                                           and None in (r[c.CALIBRATED]["distance_iqr"], r[c.COMPARATOR]["distance_iqr"])]}


def _closer(row: dict[str, Any]) -> str | None:
    """The model closer to the median of the people. Where one gives no value, it is the other one."""
    first, second = (row[model]["distance_iqr"] for model in c.MODELS)
    first, second = math.inf if first is None else first, math.inf if second is None else second
    return None if first == second else c.CALIBRATED if first < second else c.COMPARATOR


def text(found: dict[str, Any], head: dict[str, Any]) -> str:
    """The comparison as a page in Markdown."""
    def number(value: float | None) -> str:
        return "none" if value is None else f"{value:.3g}"

    lines = [f"# The gate of the ankle model, {head['tag']}", "",
             f"Predictions: {head['deposited']}, SHA-256 `{head['predictions_sha256']}`. Code of the analysis: `{head['code_sha256']}`.", "",
             "The values are medians over seeds 1 to 5, at the step of the scenario / at half of it. The distance is that from "
             "the median of the people, in interquartile ranges, at the step of the scenario.", "",
             "| # | Measure | People | Calibrated | Hit | Distance | Before the calibration | Hit | Distance | Closer |",
             "|---|---|---|---|---|---|---|---|---|---|"]
    for r in found["measures"]:
        a, b = r[c.CALIBRATED], r[c.COMPARATOR]
        low, middle, high = r["people"]
        lines.append(f"| {r['measure']} | {r['name']} | {middle:g} ({low:g} to {high:g}) {r['unit']} | " + " | ".join(
            f"{number(x['value'])} / {number(x['value_at_half_step'])} | {'yes' if x['hit'] else 'no'} | {number(x['distance_iqr'])}"
            for x in (a, b)) + f" | {r['closer'] or 'neither'} |")
    lines += ["", "| Group | Hits | Needed | Verdict | Hits before the calibration |", "|---|---|---|---|---|"]
    lines += [f"| {name} | {g['hits']} of {g['of']} | {g['enough']} | {'passes' if g['passes'] else 'does not pass'} | "
              f"{g['hits_of_the_comparator']} |" for name, g in found["groups"].items()]
    missing = found["decided_by_a_missing_value"]
    lines += ["", f"The calibrated model is closer to the people in {len(found['calibrated_closer'])} of {len(PEOPLE)} measures"
              + (f"; in {', '.join(map(str, missing))} one of the models gives no value and the other counts as the closer one."
                 if missing else "."), "",
              f"Measure 11 beside the mean of the people of measure 7: {OTHER_LATENCY} ms.", "",
              "With every unit that fires, which does not count: " + "; ".join(
                  f"measure {r['measure']}, {number(r[c.CALIBRATED]['all_units'])} and "
                  f"{number(r[c.COMPARATOR]['all_units'])} before the calibration"
                  for r in found["measures"] if r["measure"] <= 5) + "."]
    for model in c.MODELS:
        partial = {r["measure"]: r[model]["maximum_at_hz"] for r in found["measures"] if r[model]["maximum_at_hz"] is not None}
        if partial:
            why = (", the rate of its publications, above the limit of 100 of section 26.4" if model == c.COMPARATOR
                   else ", the last command of the grid")
            lines += ["", f"In {', '.join(map(str, partial))} the maximal torque of the {model} model is that at "
                      f"{max(partial.values()):g} spikes/s{why}. The whole pool does not fire there, so a level in % of it is a smaller part of the pool."]
    whys = [(r["measure"], model, why) for r in found["measures"] for model in c.MODELS for why in r[model]["why"]]
    if whys:
        lines += ["", "Values that a model does not give:", ""]
        lines += [f"- measure {k}, {model}: {' '.join(why.split())[:400]}" for k, model, why in whys]
    return "\n".join(lines) + "\n"


def main(argv: Sequence[str] | None = None) -> int:
    for stream in (sys.stdout, sys.stderr):
        stream.reconfigure(encoding="utf-8")
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("predictions", type=Path)
    parser.add_argument("--deposited", required=True, help="the public address of the deposited file")
    parser.add_argument("--sha256", required=True, help="the SHA-256 of the deposited file")
    args = parser.parse_args(argv)
    raw = args.predictions.read_bytes()
    digest = hashlib.sha256(raw).hexdigest()
    if digest != args.sha256.strip().lower():
        print(f"this file is not the deposited one: its SHA-256 is {digest}", file=sys.stderr)
        return 2
    if not args.deposited.startswith("https://"):
        print("--deposited is the https address of the file in the public repository", file=sys.stderr)
        return 2
    data = json.loads(raw)
    from predict import code_sha256
    now = code_sha256()
    if data["code_sha256"] != now:
        print(f"the predictions came from another version of the analysis ({data['code_sha256']}), and this one is {now}",
              file=sys.stderr)
        return 2
    head = {"tag": data["tag"], "commit": data["commit"], "code_sha256": now, "deposited": args.deposited,
            "predictions_sha256": digest}
    found = compare(data)
    page = text(found, head)
    folder = args.predictions.parent
    (folder / "comparison.json").write_text(json.dumps({**head, **found}, indent=1, ensure_ascii=False) + "\n",
                                            encoding="utf-8", newline="\n")
    (folder / "comparison.md").write_text(page, encoding="utf-8", newline="\n")
    print(page)
    return 0


if __name__ == "__main__":
    sys.exit(main())
