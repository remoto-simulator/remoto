"""The four protocols of threshold tracking on the node of Ranvier of ReMoto, against the people of Howells
et al. (2012), whose parameters the node has (issue #128, section 29 of ``MODEL-NOTES.md``).

    REMOTO_JAR=remoto-cli/target/remoto-cli.jar python python/examples/threshold_tracking.py --out ../tracking

For the motor and the sensory axon, at 34 °C (the skin of the people was at 33.9 ± 0.2 and 34.0 ± 0.2 °C) and
at 36 °C (the temperature of the parameters), with the conditioning pulse of the recovery cycle at 3
thresholds, the one of the article, and at 1.05, which is a spike and little more. It writes
``results.json``, with the curves and the measures of every condition, prints the measures beside those of the
people and, with ``--figure``, draws the curves (needs Matplotlib).

**The people.** The median nerve of 10 adults, a test pulse of 1 ms, mean ± standard error, as published:
Howells, Trevillion, Bostock and Burke (2012, *J Physiol* 590:1625-1640; PMC3413487). The text gives the
numbers below; nothing is read from its figures here.
"""

import argparse
import json
import sys
from dataclasses import asdict
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "src"))

from pyremoto import threshold_tracking  # noqa: E402

#: measure: ((mean, standard error) of the motor axons, the same of the sensory ones)
PEOPLE = {
    "strengthDurationTimeConstant": ((425, 23), (561, 49)),
    "TEd90-100": ((45.7, 0.7), (41.3, 1.2)),
    "restingIvSlope": ((0.57, 0.02), (0.75, 0.07)),
    "TEh100Peak": (None, (-359, 12)),
    "relativeRefractoryPeriod": ((2.8, 0.1), (3.5, 0.1)),
    "refractoriness": ((8.5, 2.9), (31, 4)),
    "superexcitability": ((-22.0, 2.2), (-16.0, 2.2)),
}
CONDITIONS = ((34.0, 3.0), (34.0, 1.05), (36.0, 3.0))


def main(argv: list[str] | None = None) -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    p.add_argument("--out", required=True)
    p.add_argument("--figure", action="store_true", help="also draw the curves at 34 °C (needs Matplotlib)")
    args = p.parse_args(argv)
    out = Path(args.out)
    out.mkdir(parents=True, exist_ok=True)

    results = {}
    for k, axon in enumerate(("motor", "sensory")):
        runs = {c: threshold_tracking(axon, temperature_c=c[0], conditioning=c[1]) for c in CONDITIONS}
        results[axon] = runs
        first = runs[CONDITIONS[0]]
        print(f"\n{axon}, {first.engine}\n{'measure':30}{'people':>16}"
              + "".join(f"{f'{t:g} °C, {c:g}x':>14}" for t, c in CONDITIONS) + "  unit")
        for name in first.measures:
            people = PEOPLE.get(name, (None, None))[k]
            print(f"{name:30}{'' if people is None else f'{people[0]:g} ± {people[1]:g}':>16}"
                  + "".join(f"{r.measures[name]:14.3g}" for r in runs.values()) + f"  {first.units[name]}")
    (out / "results.json").write_text(json.dumps(
        {axon: [asdict(r) for r in runs.values()] for axon, runs in results.items()}, indent=1,
        ensure_ascii=False, default=lambda a: a.tolist()), encoding="utf-8")
    print(f"\n{out / 'results.json'}")
    if args.figure:
        figure({axon: runs[CONDITIONS[0]] for axon, runs in results.items()}, out / "threshold-tracking.png")


def figure(results: dict, file: Path) -> None:
    """The four protocols, the motor axon in black and the sensory one in blue."""
    import matplotlib

    matplotlib.use("Agg")
    import matplotlib.pyplot as plt

    fig, ((a, b), (c, d)) = plt.subplots(2, 2, figsize=(9, 7), constrained_layout=True)
    for (axon, r), color in zip(results.items(), ("black", "tab:blue")):
        w, i = r.strength_duration
        a.plot(w, i * w, "o-", color=color, label=axon)
        for k, e in enumerate(r.electrotonus):
            b.plot(e.times_ms, e.reduction_percent, ".-", color=color, lw=0.8, label=axon if k == 0 else None)
        c.plot(r.current_threshold[1], r.current_threshold[0], "o-", color=color, label=axon)
        d.semilogx(*r.recovery, "o-", color=color, label=axon)
    for ax, title, x, y in (
            (a, "Strength–duration", "width of the pulse (ms)", "threshold charge (control threshold × ms)"),
            (b, "Threshold electrotonus", "time from the start of the current (ms)", "threshold reduction (%)"),
            (c, "Current–threshold", "threshold reduction (%)", "current (% of the threshold)"),
            (d, "Recovery cycle", "interval (ms)", "threshold change (%)")):
        ax.set(title=title, xlabel=x, ylabel=y)
        ax.axhline(0, color="grey", lw=0.5)
        ax.legend(frameon=False)
    d.set_ylim(-40, 100)
    fig.savefig(file, dpi=150)
    print(file)


if __name__ == "__main__":
    main()
