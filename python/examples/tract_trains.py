"""Spike trains made outside ReMoto as the descending command: the public scenario C9.

The scenario ``projectfr-descending-command`` drives the motoneurons of the soleus with 400 axons
of the tract CM_ext, each an independent gamma process of order 10 at 60 spikes/s. This script
gives the same 400 axons about the same mean rate with a statistic the generator of ReMoto cannot
make: part of the spikes is shared. Each axon fires an independent gamma process of order 10 at
59 spikes/s, and takes, with probability 0.05, each spike of a common Poisson source at 20 spikes/s,
so that about 20 axons fire together at each spike of the source. Spikes closer than 1 ms to the
previous one of the same axon are dropped, and the times are rounded to 0.01 ms.

The trains go into the settings of the scenario (key ``tractSpikeTrains``, issue #106), checked by
``Scenario.set_tract_trains``, and the scenario is written where ``--out`` says, laid out as the other
public scenarios, with one train per line:

    python python/examples/tract_trains.py --out scenarios/descending-command-common-input.json
    python python/examples/tract_trains.py --csv trains.csv     # also the trains, as axon,time_ms

The numbers come from NumPy's ``default_rng`` with the seed ``--seed`` (106), so the file is the
same on every machine with the same NumPy.
"""

from __future__ import annotations

import argparse
import csv
import json
import sys
from pathlib import Path

import numpy as np

HERE = Path(__file__).resolve().parent
sys.path.insert(0, str(HERE.parent / "src"))

from pyremoto import Scenario  # noqa: E402

BASE = HERE.parent.parent / "scenarios" / "projectfr-descending-command.json"
TRACT = "DT:CM_ext"
AXONS = 400
DURATION_MS = 1000.0
OWN_RATE = 59.0       # spikes/s of the independent gamma process of each axon
ORDER = 10            # its order, that of the tract in the base scenario
COMMON_RATE = 20.0    # spikes/s of the common Poisson source
SHARE = 0.05          # the probability that an axon takes a spike of the source
REFRACTORY_MS = 1.0

NAME = "Descending command with common input (imported spike trains)"
DESCRIPTION = ("The soleus of A5 driven by the same 400 descending axons at the same mean rate, about 60"
               " spikes/s, but with spike trains made outside ReMoto and given to the tract"
               " (tractSpikeTrains): each axon fires a gamma process of order 10 at 59 spikes/s of its"
               " own and takes 5% of the spikes of a common Poisson source at 20 spikes/s, so about 20"
               " axons fire together at each spike of the source, which the generator of ReMoto, whose"
               " axons are independent, does not do. At seed 1, from 300 to 1000 ms, the population"
               " synchrony index of the soleus is 10.1 against 1.7 in A5, and 78 units fire against 59,"
               " at the same median rate, 8.1 and 8.2 spikes/s; the force is 13.6 N against 12.2 N.")


def gamma_train(rng: np.random.Generator, rate: float, order: int, duration_ms: float) -> np.ndarray:
    """A gamma renewal process from a random phase, in ms."""
    mean = 1000.0 / rate
    n = int(duration_ms / mean * 1.5) + 20
    t = np.cumsum(rng.gamma(order, mean / order, n)) - rng.uniform(0, mean)
    return t[(t >= 0) & (t < duration_ms)]


def trains(seed: int) -> list[list[float]]:
    rng = np.random.default_rng(seed)
    common = np.cumsum(rng.exponential(1000.0 / COMMON_RATE, int(DURATION_MS / 1000 * COMMON_RATE * 2) + 20))
    common = common[common < DURATION_MS]
    result = []
    for _ in range(AXONS):
        own = gamma_train(rng, OWN_RATE, ORDER, DURATION_MS)
        shared = common[rng.random(common.size) < SHARE]
        kept: list[float] = []
        for t in np.sort(np.concatenate([own, shared])):
            t = round(float(t), 2)
            if not kept or t - kept[-1] >= REFRACTORY_MS:
                kept.append(t)
        result.append(kept)
    return result


def main() -> None:
    p = argparse.ArgumentParser(description=__doc__.split("\n\n")[0])
    p.add_argument("--out", type=Path, help="where to write the scenario")
    p.add_argument("--csv", type=Path, help="where to write the trains as axon,time_ms")
    p.add_argument("--seed", type=int, default=106)
    a = p.parse_args()

    given = trains(a.seed)
    spikes = sum(len(t) for t in given)
    print(f"{AXONS} axons, {spikes} spikes, {spikes / AXONS / (DURATION_MS / 1000):.1f} spikes/s per axon")
    if a.csv:
        with a.csv.open("w", encoding="utf-8", newline="") as f:
            w = csv.writer(f)
            w.writerow(["axon", "time_ms"])
            for axon, train in enumerate(given):
                w.writerows([axon, t] for t in train)
    if a.out:
        write(given, a.out)
        print(f"wrote {a.out}")


def write(given: list[list[float]], out: Path) -> None:
    """The base scenario with the name, the description and the trains, in the layout of its file."""
    checked = Scenario.load(BASE)
    checked.set_tract_trains(TRACT, given)  # refuses what the engine would refuse
    assert checked.table("NEURON_TYPE").rows(CD_NUCLEUS="DT", CD_NEURON_TYPE="CM_ext")[0]["QUANTITY"] == AXONS

    text = BASE.read_text(encoding="utf-8").replace("\r\n", "\n")
    base = json.loads(text)
    head = '"settings" : {\n      "tractStd" : {\n        "DT:CM_ext" : 10\n      }\n    }'
    assert text.count(head) == 1, "the settings of the base scenario changed"
    lines = ",\n".join("          [ " + ", ".join(repr(t) for t in train) + " ]" if train else "          [ ]"
                       for train in given)
    text = text.replace(head, head[:-6] + ',\n      "tractSpikeTrains" : {\n        "' + TRACT
                        + '" : [\n' + lines + "\n        ]\n      }\n    }")
    for key, value in (("name", NAME), ("description", DESCRIPTION)):
        old = f'  "{key}" : ' + json.dumps(base[key], ensure_ascii=False) + ","
        assert text.count(old) == 1, key
        text = text.replace(old, f'  "{key}" : ' + json.dumps(value, ensure_ascii=False) + ",")
    out.write_bytes(text.replace("\n", "\r\n").encode("utf-8"))


if __name__ == "__main__":
    main()
