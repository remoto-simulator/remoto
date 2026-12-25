"""ReMoto against NEURON, by the tolerances of protocol.json (issue #218).

    python compare.py remoto.json neuron.json

remoto.json comes from MotoneuronMeasuresTest, and neuron.json from measure.py; README.md has the commands.
"""

import json
import sys
from pathlib import Path

PROTOCOL = json.loads((Path(__file__).resolve().parent / "protocol.json").read_text(encoding="utf-8"))


def rate(spikes):
    steady = [t for t in spikes if t >= 200]
    return 1000 * (len(steady) - 1) / (steady[-1] - steady[0]) if len(steady) > 1 else 0.0


def percent(a, b):
    return 100 * (a - b) / b


def trains(measures):
    return [*measures["trains"], measures["synaptic"]]


def compare(remoto, neuron):
    """Per step: the differences from NEURON, in %, and of the instants of the spikes, in ms."""
    rows = {}
    for step, m in remoto.items():
        row = {q: percent(m[q], neuron[q])
               for q in ("inputResistance", "timeConstant", "rheobase", "ahpAmplitude", "ahpDuration")}
        pairs = list(zip(trains(m), trains(neuron)))
        row["spikes"] = [(len(a), len(b)) for a, b in pairs]
        row["instants"] = [max(abs(x - y) for x, y in zip(a, b)) if len(a) == len(b) else None for a, b in pairs]
        row["rates"] = [percent(rate(a), rate(b)) if rate(b) else 0.0 for a, b in pairs]
        rows[float(step)] = row
    return rows


def failures(rows, limits=PROTOCOL["tolerances"]):
    finest, default = rows[limits["finestStep"]], rows[limits["defaultStep"]]
    found = []

    def check(ok, text):
        if not ok:
            found.append(text)

    for step, row in rows.items():
        for q in ("inputResistance", "timeConstant"):
            check(abs(row[q]) <= limits["passive"], f"{q} at {step}: {row[q]:+.4f}%")
    check(abs(finest["rheobase"]) <= limits["rheobaseFinest"], f"rheobase, finest: {finest['rheobase']:+.3f}%")
    for q in ("ahpAmplitude", "ahpDuration"):
        check(abs(finest[q]) <= limits["ahpFinest"], f"{q}, finest: {finest[q]:+.3f}%")
        check(abs(default[q]) <= limits["ahpDefault"], f"{q}, default: {default[q]:+.3f}%")
    for i, (r, fine, coarse) in enumerate(zip(default["rates"], finest["instants"], default["instants"])):
        check(abs(r) <= limits["rateDefault"], f"rate of train {i}, default: {r:+.3f}%")
        check(fine is not None or not limits["sameSpikesFinest"], f"spikes of train {i}, finest: {finest['spikes'][i]}")
        if fine is not None:
            check(fine <= limits["instantFinest"], f"instants of train {i}, finest: {fine:.4f} ms")
            check(coarse is None or fine <= limits["instantFalls"] * coarse,
                  f"instants of train {i}: {coarse} ms at the default step and {fine:.4f} at the finest")
    return found


def main():
    remoto, neuron = (json.loads(Path(p).read_text(encoding="utf-8")) for p in sys.argv[1:3])
    bad = 0
    for a, b in zip(remoto, neuron["cells"], strict=True):
        assert (a["unit"], a["calcium"]) == (b["unit"], b["calcium"])
        rows = compare(a["steps"], b["measures"])
        print(f"\n## unit {a['unit']}, calcium {a['calcium']}")
        print("step | Rin % | tau % | rheobase % | AHP size % | AHP time % | spikes ReMoto/NEURON | instants, ms | rate %")
        for step in sorted(rows, reverse=True):
            r = rows[step]
            print(f"{step} | {r['inputResistance']:+.5f} | {r['timeConstant']:+.4f} | {r['rheobase']:+.4f} | "
                  f"{r['ahpAmplitude']:+.3f} | {r['ahpDuration']:+.3f} | "
                  + " ".join(f"{x}/{y}" for x, y in r["spikes"]) + " | "
                  + " ".join("-" if x is None else f"{x:.3f}" for x in r["instants"]) + " | "
                  + " ".join(f"{x:+.2f}" for x in r["rates"]))
        for text in failures(rows):
            bad += 1
            print("  beyond the tolerance:", text)
    print(f"\n{bad} beyond the tolerance")
    return bad > 0


if __name__ == "__main__":
    sys.exit(main())
