"""The comparison of the second gate: the predictions against people, by the rules of section 42.6 of the model notes.

    python second_compare.py predictions.json --deposited https://doi.org/10.5281/zenodo.… --sha256 <of that file>

It runs after ``second_predict.py write`` and after the file is in a public repository kept by a third party. It writes
``comparison.json`` and ``comparison.md`` beside the predictions. This is the only program of the second gate that has the values
of its people, and it runs no simulation.
"""

from __future__ import annotations

import argparse
import hashlib
import json
import sys
from dataclasses import dataclass
from pathlib import Path
from typing import Any, Iterable, Sequence

sys.path[:0] = [str(Path(__file__).resolve().parent), str(Path(__file__).resolve().parents[1] / "src")]

import compare as first
import conditions as c
import second_conditions as s
import second_experiment as e
from compare import H_REFLEX, NERVE, POOL, STRETCH, over_seeds


@dataclass(frozen=True)
class People:
    """A row of the list: the quartiles of the people, the median or, in its place, the mean, and the mean and the SD between
    them, which give the band that is near."""

    group: str
    name: str
    q1: float
    median: float
    q3: float
    mean: float
    sd: float
    unit: str


#: The list of section 42.6, and its table of what is near.
PEOPLE = {
    13: People(POOL, "variation of the intervals, SOL, at 40%", 16.2, 18.6, 20.9, 18.55, 3.54, "%"),
    14: People(POOL, "rate of units with the same threshold, SOL, MG and LG, at 40%", 9.5, 10.6, 11.6, 10.56, 1.52, "spikes/s"),
    15: People(POOL, "peak rate, SOL", 9.1, 9.8, 11.0, 9.87, 1.63, "spikes/s"),
    16: People(POOL, "brace height, SOL", 35.9, 43.1, 51.1, 43.57, 10.18, "%"),
    17: People(POOL, "recruitment threshold, TA, in a trapezoid to 50%", 26.2, 30.8, 35.4, 30.8, 6.9, "% of the maximum"),
    18: People(POOL, "CV of the torque, plantar flexion, at 20%", 0.84, 1.42, 2.00, 1.42, 0.86, "%"),
    19: People(NERVE, "time to the peak of the twitch, TA", 68.6, 74.9, 81.2, 74.9, 9.4, "ms"),
    20: People(NERVE, "half relaxation of the twitch, triceps surae", 90.3, 99.0, 107.7, 99.0, 13.0, "ms"),
    21: People(H_REFLEX, "V wave in the maximal contraction, SOL", 0.34, 0.46, 0.58, 0.46, 0.174, "of the M wave"),
    22: People(H_REFLEX, "largest H reflex in a contraction of 10 to 15%, TA", 10.3, 13.2, 16.1, 13.2, 4.4, "% of Mmax"),
    23: People(H_REFLEX, "largest H reflex at rest, MG", 27.0, 37.6, 48.2, 37.6, 15.8, "% of Mmax"),
    24: People(STRETCH, "size of the first response, SOL, standing", 1.7, 2.3, 2.9, 2.3, 0.9, "% of Mmax"),
}
#: The quartiles of the other recording of 15 and 16, which is published beside them and does not count.
OTHER_RECORDING = {15: (9.5, 10.7, 11.2), 16: (38.9, 42.3, 50.5)}
#: The measures near which a value of the model was known when the list was written.
NOT_BLIND = (13, 14, 18, 20)
#: How many hits give the verdict of each group. The nerve has none, and the stretch reflex needs its latency too.
ENOUGH = {POOL: 3, NERVE: None, H_REFLEX: 2, STRETCH: 1}
#: The latency of the first response to a stretch in people: measure 12 of the first gate.
LATENCY = (first.PEOPLE[12].q1, first.PEOPLE[12].q3)
HIT, NEAR, FAR = "hit", "near", "far"


def word(found: Sequence[float | None], people: People) -> str:
    """What is said of a measure, from its median at the two steps."""
    if None in found:
        return FAR
    if all(people.q1 <= v <= people.q3 for v in found):
        return HIT
    # 1e-9: a value at the very limit stays inside
    return NEAR if all(abs(v - people.mean) <= people.sd + 1e-9 for v in found) else FAR


def compare(data: dict[str, Any]) -> dict[str, Any]:
    """The word of each measure and the verdict of each group, from the predictions."""
    values: dict[tuple[str, int, float, int], dict[str, Any]] = {}
    for row in data["values"]:
        key = (row["model"], row["measure"], row["step_factor"], row["seed"])
        if key in values:
            raise ValueError(f"the predictions have two values for {key}")
        values[key] = row
    asked = set(e.asked())
    if set(values) != asked:
        raise ValueError(f"the predictions are not those of the protocol: {len(asked - set(values))} values missing and "
                         f"{len(set(values) - asked)} that it does not have")

    measures = []
    for k, people in PEOPLE.items():
        row: dict[str, Any] = {"measure": k, "group": people.group, "name": people.name, "unit": people.unit,
                               "people": [people.q1, people.median, people.q3],
                               "near": [people.mean - people.sd, people.mean + people.sd], "blind": k not in NOT_BLIND}
        for model in s.ASKED:
            if k not in s.ASKED[model]:
                continue

            def medians(of) -> list[float | None]:
                return [over_seeds([of(values[model, k, f, seed]) for seed in s.SEEDS]) for f in c.STEP_FACTORS]

            def detail(name: str):
                return lambda value: (value.get("detail") or {}).get(name)

            found = medians(lambda value: value["value"])
            row[model] = {"value": found[0], "value_at_half_step": found[1], "word": word(found, people),
                          "distance_iqr": None if None in found else abs(found[0] - people.median) / (people.q3 - people.q1),
                          "all_units": medians(lambda value: value["all_units"]),
                          "seeds": [values[model, k, 1.0, seed]["value"] for seed in s.SEEDS],
                          # only where the whole pool does not fire in the maximal contraction
                          "maximum_at_hz": next((d["maximum_at_hz"] for f in c.STEP_FACTORS for seed in s.SEEDS
                                                 if (d := values[model, k, f, seed].get("detail")) and d.get("whole_pool") is False), None),
                          "why": sorted({values[model, k, f, seed]["why"] for f in c.STEP_FACTORS for seed in s.SEEDS} - {None})}
            if k in OTHER_RECORDING:
                low, _, high = OTHER_RECORDING[k]
                row[model]["inside_the_other_recording"] = None not in found and all(low <= v <= high for v in found)
            if k == 17:
                row[model]["decomposed"] = medians(detail("decomposed"))
            if k == 24:
                latency = row[model]["latency_ms"] = medians(detail("latency_ms"))
                row[model]["latency_hit"] = None not in latency and all(LATENCY[0] <= v <= LATENCY[1] for v in latency)
        row["closer"] = first._closer(row)
        measures.append(row)

    return {"measures": measures, "groups": {name: _group(name, [r for r in measures if r["group"] == name]) for name in ENOUGH},
            "calibrated_closer": [r["measure"] for r in measures if r["closer"] == s.CALIBRATED],
            "comparator_closer": [r["measure"] for r in measures if r["closer"] == s.COMPARATOR],
            "decided_by_a_missing_value": [r["measure"] for r in measures if r["closer"] is not None
                                           and None in (r[s.CALIBRATED]["distance_iqr"], r[s.COMPARATOR]["distance_iqr"])]}


def _group(name: str, own: list[dict[str, Any]]) -> dict[str, Any]:
    enough = ENOUGH[name]

    def count(model: str, rows: Iterable[dict[str, Any]], what: str = HIT) -> int:
        return sum(r[model]["word"] == what for r in rows)

    found: dict[str, Any] = {"of": len(own), "enough": enough, "hits": count(s.CALIBRATED, own), "near": count(s.CALIBRATED, own, NEAR),
                             "hits_of_the_comparator": count(s.COMPARATOR, own)}
    found["passes"] = None if enough is None else found["hits"] >= enough
    blind = [r for r in own if r["blind"]]
    if len(blind) < len(own):
        found["blind"] = {"of": len(blind), "hits": count(s.CALIBRATED, blind)}
    if name == POOL:
        found["hits_with_the_fibres_on"] = count(s.FIBRES_ON, own)
    if name == STRETCH:
        # the size and the latency, by the note of 2026-12-23
        found["latency_hit"] = own[0][s.CALIBRATED]["latency_hit"]
        found["passes"] = found["passes"] and found["latency_hit"]
    return found


def _number(value: float | None) -> str:
    return "none" if value is None else f"{value:.3g}"


def _pair(values: Sequence[float | None]) -> str:
    return " / ".join(_number(v) for v in values)


def text(found: dict[str, Any], head: dict[str, Any]) -> str:
    """The comparison as a page in Markdown."""
    rows, groups = found["measures"], found["groups"]
    lines = [f"# The second gate of the ankle profile, {head['tag']}", "",
             f"Predictions: {head['deposited']}, SHA-256 `{head['predictions_sha256']}`. Code of the analysis: `{head['code_sha256']}`. "
             f"The model and the engine are those of {s.RELEASE}.", "",
             f"The values are medians over seeds {s.SEEDS[0]} to {s.SEEDS[-1]}, at the step of the scenario / at half of it. A hit is between "
             "the quartiles of people at the two steps. Near is a miss by one SD between people or less from their mean. The verdict counts "
             "only the hits. The distance is that from the median of the people, in interquartile ranges.", "",
             "| # | Measure | People | Near | Ankle profile | | Distance | Before the calibration | | Distance | Closer |",
             "|---|---|---|---|---|---|---|---|---|---|---|"]
    for r in rows:
        low, middle, high = r["people"]
        lines.append(f"| {r['measure']}{'' if r['blind'] else ' ᵇ'} | {r['name']} | {middle:g} ({low:g} to {high:g}) {r['unit']} | "
                     f"{r['near'][0]:.3g} to {r['near'][1]:.3g} | " + " | ".join(
                         f"{_pair((x['value'], x['value_at_half_step']))} | {x['word']} | {_number(x['distance_iqr'])}"
                         for x in (r[s.CALIBRATED], r[s.COMPARATOR])) + f" | {r['closer'] or 'neither'} |")
    lines += ["", "ᵇ Not blind: a value of the model near it was known when the list was written.", "",
              "| Group | Hits | Near | Needed | Verdict | Hits before the calibration |", "|---|---|---|---|---|---|"]
    for name, g in groups.items():
        verdict = "none: the hits only" if g["passes"] is None else "passes" if g["passes"] else "does not pass"
        if name == POOL:
            verdict += ", with the sensory fibres off"
        if name == STRETCH:
            verdict += ": it needs the latency too"
        lines.append(f"| {name} | {g['hits']} of {g['of']} | {g['near']} | {'–' if g['enough'] is None else g['enough']} | {verdict} | "
                     f"{g['hits_of_the_comparator']} |")
    pool, latency, missing = [r for r in rows if r["group"] == POOL], rows[-1], found["decided_by_a_missing_value"]
    lines += ["", "**What is published beside the count and gives no verdict:**", "",
              "- Without the measures that are not blind: " + "; ".join(
                  f"{name}, {g['blind']['hits']} of {g['blind']['of']}" for name, g in groups.items() if "blind" in g) + ".",
              f"- With the sensory fibres on, {groups[POOL]['hits_with_the_fibres_on']} of {len(pool)} in the motor pool: " + "; ".join(
                  f"{r['measure']}, {_pair((r[s.FIBRES_ON]['value'], r[s.FIBRES_ON]['value_at_half_step']))}, {r[s.FIBRES_ON]['word']}"
                  for r in pool) + ".",
              "- With every unit that fires: " + "; ".join(
                  f"{r['measure']}, {_pair(r[s.CALIBRATED]['all_units'])} and {_pair(r[s.COMPARATOR]['all_units'])} before the calibration"
                  for r in pool if r["measure"] != 18) + ".",
              "- 17 with the units that the decomposition finds: " + " and ".join(
                  _pair(r[model]["decomposed"]) for r in rows if r["measure"] == 17 for model in c.MODELS) + " before the calibration.",
              "- 15 and 16 against the other recording of the same people: " + "; ".join(
                  f"{k}, {low:g} to {high:g}, {'inside' if r[s.CALIBRATED]['inside_the_other_recording'] else 'outside'}"
                  for k, (low, _, high) in OTHER_RECORDING.items() for r in rows if r["measure"] == k) + ".",
              f"- The latency of the response of 24: {_pair(latency[s.CALIBRATED]['latency_ms'])} ms, "
              f"{'inside' if latency[s.CALIBRATED]['latency_hit'] else 'outside'} the {LATENCY[0]:g} to {LATENCY[1]:g} ms of the people of "
              f"measure 12; before the calibration, {_pair(latency[s.COMPARATOR]['latency_ms'])} ms."]
    lines.append(f"- The ankle profile is closer to the people in {len(found['calibrated_closer'])} of {len(rows)} measures"
                 + (f"; in {', '.join(map(str, missing))} one of the models gives no value and the other counts as the closer one."
                    if missing else "."))
    for model in s.ASKED:
        partial = {r["measure"]: r[model]["maximum_at_hz"] for r in rows if model in r and r[model]["maximum_at_hz"] is not None}
        if partial:
            why = (", the rate of its publications, above the limit of 100 of section 26.4" if model == s.COMPARATOR
                   else ", the last command of the grid")
            lines.append(f"- In {', '.join(map(str, partial))} the maximal contraction of the {model} model is that at "
                         f"{max(partial.values()):g} spikes/s{why}. The whole pool does not fire there, so a level in % of its torque is a "
                         "smaller part of the pool.")
    whys = [(r["measure"], model, why) for r in rows for model in s.ASKED if model in r for why in r[model]["why"]]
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
        print(f"the predictions came from another version of the analysis ({data['code_sha256']}), and this one is {now}", file=sys.stderr)
        return 2
    head = {"tag": data["tag"], "commit": data["commit"], "code_sha256": now, "deposited": args.deposited, "predictions_sha256": digest}
    found = compare(data)
    page = text(found, head)
    folder = args.predictions.parent
    (folder / "comparison.json").write_text(json.dumps({**head, **found}, indent=1, ensure_ascii=False) + "\n", encoding="utf-8",
                                            newline="\n")
    (folder / "comparison.md").write_text(page, encoding="utf-8", newline="\n")
    print(page)
    return 0


if __name__ == "__main__":
    sys.exit(main())
