"""Writes protocol.json: what is measured, the same for ReMoto and for NEURON (issue #218).

    python protocol.py

The instants of the synaptic input are regular trains, each axon with its own period and phase, so that there
is no random draw in the comparison. They are rounded to 0.001 ms, off the grid of every step.
"""

import json
import math
from pathlib import Path

HERE = Path(__file__).resolve().parent
AXONS = 100
TRAIN_MS = 1000.0


def instants(k):
    period = 20 + 0.13 * k
    phase = (0.6180339887 * (k + 1)) % 1
    n = math.floor(TRAIN_MS / period - phase) + 1
    return [round((phase + i) * period, 3) for i in range(n) if (phase + i) * period < TRAIN_MS]


# currents: about 1.1, 1.5, 2 and 3 times the rheobase of ReMoto at 0.00625 ms, in nA; synapticGmax: the
# conductance of each of the axons, in uS, that makes the unit fire at the synaptic input
INPUTS = {
    "1-none": {"currents": [6.1, 8.3, 11.1, 16.6], "synapticGmax": 1.2},
    "825-none": {"currents": [21.5, 29.3, 39.1, 58.6], "synapticGmax": 7.0},
    "900-none": {"currents": [44.7, 60.9, 81.2, 121.8], "synapticGmax": 22.0},
    "1-sustained": {"currents": [3.6, 4.9, 6.5, 9.7], "synapticGmax": 1.0},
    "825-sustained": {"currents": [16.2, 22.0, 29.4, 44.1], "synapticGmax": 5.5},
    "900-sustained": {"currents": [40.4, 55.2, 73.5, 110.3], "synapticGmax": 20.0},
}

# Written on 2026-12-25, before the first comparison. Of NEURON, only its convergence with itself had been
# looked at; of ReMoto, the rheobase, the afterhyperpolarization and the number of spikes, to choose the
# currents. The input resistance of the unit 1 had been seen on both sides. The differences are from NEURON,
# in %; those of the instants of the spikes, in ms, are the largest of each train.
TOLERANCES = {
    "finestStep": 0.00625,
    "defaultStep": 0.05,
    "passive": 0.1,               # input resistance and time constant, at every step
    "rheobaseFinest": 0.2,
    "ahpFinest": 1.0,             # amplitude and duration
    "ahpDefault": 3.0,
    "rateDefault": 1.0,           # the rate of a train after 200 ms
    "sameSpikesFinest": True,     # the same number in every train
    "instantFinest": 0.5,         # ms, in a train of 1 s
    "instantFalls": 0.25,         # the largest difference at the finest step over that at the default step
}

PROTOCOL = {
    "refractoryMs": 5.0,          # of the soma, setting mnSomaRefractoryPeriod
    "gammaCa": 0.3,               # of the cells with the persistent calcium current
    "probe": 0.5,                 # nA
    "probeMs": 500.0,
    "tauFromMs": 20.0,            # stretch of the charge where the slow component is fitted
    "tauToMs": 80.0,
    "rheobaseMax": 100.0,         # nA
    "rheobaseTolerance": 0.0002,  # nA
    "trainMs": TRAIN_MS,
    "ahpCurrent": 60.0,           # nA, for ahpPulseMs
    "ahpPulseMs": 1.0,
    "ahpWindowMs": 400.0,
    "tolerances": TOLERANCES,
    "inputs": INPUTS,
    "synapticInstants": [instants(k) for k in range(AXONS)],
}

if __name__ == "__main__":
    (HERE / "protocol.json").write_text(json.dumps(PROTOCOL) + "\n", encoding="utf-8", newline="\n")
