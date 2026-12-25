"""The motoneuron of ReMoto in the NEURON simulator, measured by the protocol of protocol.json (issue #218).

    nrnivmodl PATH/TO/python/neuron       # once, in a working folder of your own
    python PATH/TO/python/neuron/measure.py neuron.json

It runs from the folder where nrnivmodl left the mechanisms. NEURON 9.0.2 was used.
"""

import argparse
import json
import math
from pathlib import Path

from neuron import h

HERE = Path(__file__).resolve().parent
h.load_file("stdrun.hoc")


class Cell:
    """Soma and dendrite of one segment each, with the values of one entry of cells.json."""

    def __init__(self, values, protocol):
        self.soma = h.Section(name="soma")
        self.dend = h.Section(name="dend")
        self.dend.connect(self.soma(1), 0)
        side = math.sqrt(100 / math.pi)     # an area of 100 um2, in which 1 mA/cm2 is 1 nA
        for section, part in ((self.soma, "Soma"), (self.dend, "Dend")):
            section.nseg = 1
            section.L = section.diam = side
            # the two halves in series are the coupling: R (MOhm) = 0.01 Ra L / (pi d2 / 4)
            section.Ra = 1 / values["gCoupling"] / (0.01 * side / (math.pi * side**2 / 4))
            section.cm = values["capacitance" + part] * 1000        # nF in 100 um2 to uF/cm2
            section.insert("pas")
            section(0.5).pas.g = values["gLeak" + part]             # uS in 100 um2 to S/cm2
            section(0.5).pas.e = 0
        self.coupling = 1 / (self.dend(0.5).ri() + self.soma(1).ri())
        spike = self.spike = h.PulseSoma(self.soma(0.5))
        na, kf, ks = values["sodium"], values["fastPotassium"], values["slowPotassium"]
        assert na["pulse"] == kf["pulse"] == ks["pulse"]
        spike.thr, spike.refractory, spike.width = values["threshold"], protocol["refractoryMs"], na["pulse"]
        spike.gna, spike.ena, spike.alpham, spike.betam = na["gmax"], na["e"], na["alphaM"], na["betaM"]
        spike.alphah, spike.betah = na["alphaH"], na["betaH"]
        spike.gkf, spike.ekf, spike.alphan, spike.betan = kf["gmax"], kf["e"], kf["alpha"], kf["beta"]
        spike.gks, spike.eks, spike.alphaq, spike.betaq = ks["gmax"], ks["e"], ks["alpha"], ks["beta"]
        self.calcium = None
        if "persistentCalcium" in values:
            ca = values["persistentCalcium"]
            self.calcium = h.PulseCalcium(self.dend(0.5))
            self.calcium._ref_vsoma = self.soma(0.5)._ref_v
            self.calcium.thr, self.calcium.gamma = values["thresholdCa"], protocol["gammaCa"]
            self.calcium.g, self.calcium.e = ca["gmax"], ca["e"]
            self.calcium.alpha, self.calcium.beta = ca["alpha"], ca["beta"]
        self.excitation = values["dendriticExcitation"]
        self.clamp = h.IClamp(self.soma(0.5))
        self.clamp.delay = 0
        self.synapses = []

    def run(self, current, until, duration, synaptic=0.0, trains=(), grid=None):
        """The spikes, and the potential of the soma on the grid, in ms, when one is given."""
        self.clamp.amp, self.clamp.dur = current, until
        self.synapses = []
        if synaptic:
            ex = self.excitation
            for train in trains:
                s = h.PulseSynapse(self.dend(0.5))
                s.g, s.e, s.width, s.alphaT, s.beta = synaptic, ex["e"], ex["pulse"], ex["alphaTmax"], ex["beta"]
                connection = h.NetCon(None, s)
                connection.delay = 0
                self.synapses.append((connection, train, s))     # a NetCon alone does not keep its target
        spikes = h.Vector()
        detector = h.NetCon(self.spike, None)
        detector.record(spikes)
        vs = h.Vector().record(self.soma(0.5)._ref_v, grid) if grid else None
        h.finitialize(0)
        for connection, train, _ in self.synapses:
            for instant in train:
                connection.event(instant)
        h.continuerun(duration)
        # a copy: the view of as_numpy() dies with the vector
        return list(spikes), vs.as_numpy().copy() if grid else None


def measures(cell, protocol, currents, synaptic, grid=0.005):
    q = {}
    probe = protocol["probe"]
    v = cell.run(probe, 1e9, protocol["probeMs"], grid=grid)[1]
    steady = float(v[-1])
    q["inputResistance"] = steady / probe
    xs = [i * grid for i in range(len(v)) if protocol["tauFromMs"] <= i * grid <= protocol["tauToMs"]]
    ys = [math.log(steady - v[round(x / grid)]) for x in xs]
    mx, my = sum(xs) / len(xs), sum(ys) / len(ys)
    q["timeConstant"] = -sum((x - mx)**2 for x in xs) / sum((x - mx) * (y - my) for x, y in zip(xs, ys))
    low, high = 0.0, protocol["rheobaseMax"]
    while high - low > protocol["rheobaseTolerance"]:
        middle = (low + high) / 2
        if cell.run(middle, 1e9, protocol["trainMs"])[0]:
            high = middle
        else:
            low = middle
    q["rheobase"] = high
    spikes, v = cell.run(protocol["ahpCurrent"], protocol["ahpPulseMs"], protocol["ahpWindowMs"], grid=grid)
    q["ahpSpikes"] = spikes
    at = int(v.argmin())
    back = next(i for i in range(at, len(v)) if v[i] >= 0.1 * v[at])
    crossing = back - (v[back] - 0.1 * v[at]) / (v[back] - v[back - 1])
    q["ahpAmplitude"] = -float(v[at])
    q["ahpDuration"] = float(crossing * grid - spikes[0])
    q["trains"] = [cell.run(i, 1e9, protocol["trainMs"])[0] for i in currents]
    q["synaptic"] = cell.run(0, 0, protocol["trainMs"], synaptic, protocol["synapticInstants"])[0]
    return q


def variable_step(tolerance=1e-10, largest=0.02):
    """With these two, the instants of the spikes are within 0.00002 ms of the ones of tighter settings."""
    h.cvode_active(1)
    h.cvode.atol(tolerance)
    h.cvode.rtol(0)
    h.cvode.maxstep(largest)
    h.cvode.condition_order(2)


def fixed_step(step, order=0):
    h.cvode_active(0)
    h.secondorder = order
    h.steps_per_ms = 1 / step
    h.dt = step


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("out")
    parser.add_argument("--tolerance", type=float, default=1e-10)
    parser.add_argument("--maxstep", type=float, default=0.02)
    parser.add_argument("--cell", type=int, default=-1, help="only this entry of cells.json")
    options = parser.parse_args()
    cells = json.loads((HERE / "cells.json").read_text(encoding="utf-8"))["cells"]
    protocol = json.loads((HERE / "protocol.json").read_text(encoding="utf-8"))
    variable_step(options.tolerance, options.maxstep)
    out = []
    for index, values in enumerate(cells):
        if options.cell in (-1, index):
            given = protocol["inputs"][f"{values['unit']}-{values['calcium']}"]
            cell = Cell(values, protocol)
            assert abs(cell.coupling / values["gCoupling"] - 1) < 1e-9
            out.append({"unit": values["unit"], "calcium": values["calcium"],
                        "measures": measures(cell, protocol, given["currents"], given["synapticGmax"])})
            del cell
    result = {"neuron": h.nrnversion(), "tolerance": options.tolerance, "maxstep": options.maxstep, "cells": out}
    Path(options.out).write_text(json.dumps(result) + "\n", encoding="utf-8", newline="\n")


if __name__ == "__main__":
    main()
