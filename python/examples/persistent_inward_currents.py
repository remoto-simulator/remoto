"""ΔF of the persistent inward currents in a triangular contraction of the tibialis anterior (issue
#96): the people's side, with pyremoto.

Running this file measures, in the people, what section 17 of ``MODEL-NOTES.md`` compares with the
public scenario A13 (``delta-f-ta-triangle``), the numbers of three rows of the validity matrix:
"ΔF of the persistent inward currents in a triangular contraction", "ΔF in that contraction with
the dendritic persistent current on" and "Peak rate and rate at recruitment in that contraction":

    python python/examples/persistent_inward_currents.py people --out results/delta-f --osf DIR

``people`` reads ``database.csv`` of OSF 3maut from ``DIR`` (as the OSF project lays it out; the
file is checked against ``datasets/osf-3maut.md``) and writes ``people.json`` under ``--out``.

**The people.** OSF 3maut (2026; https://osf.io/3maut/, CC BY 4.0; ``datasets/osf-3maut.md``): the
motor units of the tibialis anterior decomposed from surface high-density EMG in isometric
triangular dorsiflexions up to 20% of the maximal voluntary torque (MVT), one row per unit; 29
young (``Y``), 26 old (``O``) and 24 very old (``VO``) adults.

**The measures.** The file has no trains, only the measures of the authors per unit, so these are
their numbers summarised, not measured again: :func:`pyremoto.delta_f` (the paired-unit method with
the criteria of Orssatto et al., 2021) runs on the trains of the model, and the criteria of the
authors (in their preprint) were not read. By age group, and for the old and very old together:

- the participants, the units, the units with a ΔF and the participants with one;
- for ΔF (spikes/s), the thresholds of recruitment and derecruitment (% MVT) and the rates at
  recruitment, at derecruitment and at the peak (spikes/s): the median and the quartiles over the
  units that have the value (linear interpolation between the order statistics, NumPy's default);
- ΔF as the mean ± SD (n − 1) of the median of each participant with a ΔF;
- Pearson's r of ΔF against the recruitment threshold, over the units with both.

The model's side of section 17 is not run here.
"""

from __future__ import annotations

import argparse
import json
import math
import sys
from pathlib import Path

import numpy as np

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto.datasets.osf_3maut import GROUPS, load_osf_3maut  # noqa: E402

SOURCE = ("OSF 3maut (2026), https://osf.io/3maut/ (CC BY 4.0), database.csv: the tibialis anterior, "
          "isometric triangular dorsiflexions to 20% of the maximal voluntary torque; datasets/osf-3maut.md")
#: The age groups summarised: those of the file, the old and very old together, and all.
SETS = {"Y": ("Y",), "O": ("O",), "VO": ("VO",), "O+VO": ("O", "VO"), "all": ("Y", "O", "VO")}
#: The measures per unit summarised: the field of MotorUnit3maut and its unit.
MEASURES = {
    "delta_f_hz": "spikes/s",
    "recruitment_threshold_pct": "% MVT",
    "derecruitment_threshold_pct": "% MVT",
    "recruitment_rate_hz": "spikes/s",
    "derecruitment_rate_hz": "spikes/s",
    "peak_rate_hz": "spikes/s",
}


def quartiles(values) -> dict:
    """The median and the quartiles over the finite values (linear interpolation), and how many."""
    v = np.asarray([x for x in values if math.isfinite(x)], dtype=float)
    if v.size == 0:
        return {"n": 0, "median": None, "q1": None, "q3": None}
    q1, median, q3 = np.percentile(v, [25, 50, 75])
    return {"n": int(v.size), "median": float(median), "q1": float(q1), "q3": float(q3)}


def summarise(units) -> dict:
    """The numbers of section 17 over a set of units."""
    participants = sorted({u.participant for u in units}, key=lambda p: (len(p), p))
    with_df = [u for u in units if u.has_delta_f]
    out = {"participants": len(participants), "units": len(units), "units_with_delta_f": len(with_df),
           "participants_with_delta_f": len({u.participant for u in with_df})}
    for field, unit in MEASURES.items():
        out[field] = {"unit": unit, **quartiles(getattr(u, field) for u in units)}
    medians = [float(np.median([u.delta_f_hz for u in with_df if u.participant == p]))
               for p in participants if any(u.participant == p for u in with_df)]
    out["delta_f_hz_per_participant"] = {
        "what": "the median of each participant with a ΔF; their mean and SD (n − 1)",
        "n": len(medians), "mean": float(np.mean(medians)) if medians else None,
        "sd": float(np.std(medians, ddof=1)) if len(medians) > 1 else None}
    both = [(u.recruitment_threshold_pct, u.delta_f_hz) for u in with_df if math.isfinite(u.recruitment_threshold_pct)]
    out["r_delta_f_recruitment_threshold"] = {
        "n": len(both), "r": float(np.corrcoef(np.asarray(both).T)[0, 1]) if len(both) > 2 else None}
    return out


def _q(d: dict, digits: int = 2) -> str:
    return f"{d['median']:.{digits}f} [{d['q1']:.{digits}f}, {d['q3']:.{digits}f}]"


def matrix_rows(groups: dict) -> list[dict]:
    """The people's numbers of the three rows of the matrix, as the matrix writes them."""
    y, o, vo, older = groups["Y"], groups["O"], groups["VO"], groups["O+VO"]
    return [
        {"row": "ΔF of the persistent inward currents in a triangular contraction of the TA to 20% of the "
                "maximal torque",
         "section": "17", "people": "OSF 3maut, the young adults",
         "number": f"{_q(y['delta_f_hz'])} spikes/s (median [Q1, Q3] over {y['delta_f_hz']['n']} units of "
                   f"{y['participants_with_delta_f']} participants)"},
        {"row": "ΔF in that contraction with the dendritic persistent current on, at the same peak torque",
         "section": "17", "people": "OSF 3maut, the young and the older adults",
         "number": f"young {y['delta_f_hz']['median']:.2f}; old {o['delta_f_hz']['median']:.2f}, very old "
                   f"{vo['delta_f_hz']['median']:.2f}, the two together {older['delta_f_hz']['median']:.2f} spikes/s "
                   f"(medians over the units)"},
        {"row": "Peak rate and rate at recruitment in that contraction",
         "section": "17", "people": "OSF 3maut, the young adults",
         "number": f"peak {_q(y['peak_rate_hz'], 1)} spikes/s; at recruitment {_q(y['recruitment_rate_hz'], 1)} "
                   f"spikes/s (median [Q1, Q3] over the units)"},
    ]


def people(args) -> None:
    folder = Path(args.out)
    folder.mkdir(parents=True, exist_ok=True)
    units = load_osf_3maut(args.osf, check=args.check)
    groups = {name: summarise([u for u in units if u.group in members]) for name, members in SETS.items()}
    out = {
        "source": SOURCE,
        "condition": "every unit of database.csv with the value (an empty cell is not a value); ΔF, the thresholds "
                     "and the rates as the authors measured them (their pipeline, their criteria of pairing); "
                     "quartiles by linear interpolation; r is Pearson's",
        "groups_of_the_file": GROUPS,
        "groups": groups,
        "matrix": matrix_rows(groups),
    }
    path = folder / "people.json"
    path.write_text(json.dumps(out, indent=1, ensure_ascii=False) + "\n", encoding="utf-8")
    print(f"{path}")
    print("group   participants  units  with ΔF  ΔF median [Q1, Q3]    mean ± SD of medians  "
          "peak rate             rate at recruitment   r(ΔF, threshold)")
    for name, g in groups.items():
        pp = g["delta_f_hz_per_participant"]
        print(f"{name:6s}  {g['participants']:12d}  {g['units']:5d}  {g['units_with_delta_f']:7d}  "
              f"{_q(g['delta_f_hz']):20s}  {pp['mean']:.2f} ± {pp['sd']:.2f}           "
              f"{_q(g['peak_rate_hz'], 1):20s}  {_q(g['recruitment_rate_hz'], 1):20s}  "
              f"{g['r_delta_f_recruitment_threshold']['r']:+.2f}")


def main(argv: list[str] | None = None) -> None:
    if hasattr(sys.stdout, "reconfigure"):  # Δ, τ and µ on a console that has no code for them
        sys.stdout.reconfigure(errors="replace")
    p = argparse.ArgumentParser(description=" ".join(__doc__.split("\n\n")[0].split()))
    sub = p.add_subparsers(dest="command", required=True)
    pp = sub.add_parser("people", help="summarise the units of OSF 3maut and write people.json")
    pp.add_argument("--out", required=True, help="the folder of the results")
    pp.add_argument("--osf", required=True, help="the folder where OSF 3maut was downloaded")
    pp.add_argument("--check", default="hash", choices=("hash", "size", "none"),
                    help="how the file is checked against the record")
    args = p.parse_args(argv)
    if args.command == "people":
        people(args)


if __name__ == "__main__":
    main()
