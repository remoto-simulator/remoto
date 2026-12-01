# Comparison protocol between independent implementations

> **Status: draft, not agreed.** This is the ReMoto side's proposal for issue
> [#9](https://github.com/rogeriocisi/remoto/issues/9). Nothing in it binds either side yet. Every
> point that needs a joint decision is marked **D1**, **D2**, … and listed in
> [section 9](#9-decisions-to-take), each with a proposed default, so the agreement can be a pass over
> that list. When a decision is taken, its line in the table changes from *proposed* to *agreed*,
> with the date, and the text above it is edited to match.

## 1. What this is for

Two programs implement motoneuron, motor unit pool and reflex loop models independently: ReMoto
(Java, this repository) and MyoGen (Python on NEURON). When both are given the same model, the same
parameters and the same input, their outputs should agree **up to the numerical error of each one**.
A difference larger than that is either a modelling difference that nobody declared, or a defect on
one side. Both are worth finding, and neither can be found by comparing figures by eye.

The protocol fixes **what is compared, with which parameters, how each quantity is measured, how
large a difference has to be before it counts, and in what format the outputs come out**, so that
the comparison runs as a script and its result is a table.

It has three levels, one issue each, in this order:

| level | issue | what runs | randomness |
|---|---|---|---|
| 1 | [#14](https://github.com/rogeriocisi/remoto/issues/14) | one isolated motoneuron, current injected in the soma | none |
| 2 | [#15](https://github.com/rogeriocisi/remoto/issues/15) | a nucleus of 100 motor units | frozen first, then free (section 6) |
| 3 | [#16](https://github.com/rogeriocisi/remoto/issues/16) | the closed loop of the tendon tap | frozen first, then free |

A level starts only when the previous one is explained. A disagreement in the isolated neuron would
otherwise reappear, amplified, in every number of the nucleus and the loop.

**Out of scope.** Agreement with experimental data. Two implementations can agree with each other
and both be far from a muscle; that question belongs to
[#22](https://github.com/rogeriocisi/remoto/issues/22) and
[#25](https://github.com/rogeriocisi/remoto/issues/25), and this protocol only gives them two
outputs that are known to compute the same thing.

## 2. The same model on both sides

ReMoto has two families of motoneuron membrane, chosen per scenario by `cdMotoneuronModel`, both
behind the sealed interface `MotoneuronMembraneModel`:

- **pulse** (the default, the original model): two compartments, ionic conductances switched by
  pulses of fixed duration (Destexhe, 1997), as published in Cisi and Kohn (2008);
- **continuous** (`ContinuousMotoneuronMembrane`): the same two compartments, with Hodgkin-Huxley
  gates integrated at every step. Soma: fast sodium (m³h), persistent sodium (p³), fast potassium
  (n⁴), slow potassium (r²). Dendrite: L-type calcium gate, scaled by the neuromodulation gain γ.
  Gates advance by exponential Euler, which is what NEURON's `cnexp` does; potentials by fourth-order
  Runge-Kutta.

**D1 — which membrane is compared.** Proposed: the **continuous** one. It is the formulation that
has a counterpart on the other side; comparing the pulse membrane with a Hodgkin-Huxley one would
measure the difference between two models, which is a legitimate study but not this one. The pulse
membrane enters only as a ReMoto-internal reference, measured with the same routine (section 5), so
that the distance between the two families is on record next to the distance between the two
implementations.

**D2 — the voltage convention.** ReMoto measures potentials **from rest**: rest is 0 mV, E_Na =
120 mV, E_K = −10 mV, leak reverses at rest. Proposed: outputs are exchanged in the convention of
the side that produces them, with the resting potential declared in the manifest (section 8), and
the comparison script converts. Neither side changes its internal convention for the comparison.

## 3. Parameters: one file, read by both sides

The comparison is only as good as the claim that both sides ran the same parameters. Transcribing
a table by hand from one program into the other is where that claim usually breaks.

**D3 — the parameter exchange.** Proposed: one JSON file per neuron (level 1) and one table per
nucleus (level 2, one row per unit), with **every field carrying its unit in its name**
(`somaCapacitance_nF`, `gNaFast_uS`, …). Both sides read that file; neither side writes parameters
by hand. The file is versioned in the comparison directory (section 8), and its SHA-256 goes into
every run manifest, so a result can always be traced to the exact parameters it used.

The first set is proposed to be the parameter set the continuous membrane was written against, as
ReMoto fills it today (issues #12 and #29, including the persistent sodium with its own gradient
along the pool): three neurons of the soleus pool, the first of each type, S, FR and FF. **D4.**

## 4. Numerical rules common to all levels

### 4.1 Integration step

ReMoto integrates with a fixed step, 0.05 ms by default. NEURON can run with a fixed step or with
CVODE.

**D5 — the step.** Proposed: both sides run with a **fixed step of 0.05 ms**, and each side also runs
at **0.025 ms**. The second run is not a second comparison: it measures each implementation's own
step error, which is what the tolerance in 4.3 is made of. CVODE on the NEURON side is allowed as an
extra column, never as the only one, because then the two sides would differ in method and step at
once.

### 4.2 Spike detection

ReMoto's continuous membrane detects a spike when the soma potential crosses its threshold upward,
and **interpolates the instant linearly within the step** (`Membrane.spikeInstant`), with the
refractory gate opening at the exact instant. Without the interpolation, an instant carries an
error of half a step on average and a whole step at worst; with it, 0.0013 ms on average at
0.05 ms (measured over 200 currents from 8 to 20 nA, issue #14).

**D6 — the spike definition.** Proposed: a spike is the upward crossing of a declared soma
potential, with the instant interpolated linearly within the step, on both sides. The level is a
parameter in the file of section 3, so both sides cross the same line. If the MyoGen side takes
spike times from a NEURON `NetCon`, it states how that detection stamps the instant under the
integration method in use; if it does not interpolate, the side records the soma potential and
applies this definition to it.

### 4.3 Tolerance: derived, not chosen

A tolerance smaller than the numerical error of either side compares discretisations, not models.
So the tolerance of each quantity is **not a number agreed in advance**; it is computed from the
runs of 4.1:

> For a quantity *q*, let *e*ᵣ = |*q*(0.05) − *q*(0.025)| on the ReMoto side and *e*ₘ the same on
> the MyoGen side. Each is an estimate of that side's step error at 0.05 ms for a first-order method
> (the error halves with the step, so the difference between the two runs is about the error at the
> coarser one). The difference between implementations at 0.05 ms **counts** when it is larger
> than *e*ᵣ + *e*ₘ plus the resolution of the measurement itself (the bisection tolerance of the
> rheobase, for instance).

A difference that does not count is reported, not hidden. A difference that counts is explained
before the level is closed: by a parameter, an equation, a unit, a defect, or a declared modelling
choice.

**What is known on the ReMoto side today** (pulse membrane, soleus type S of scenario 24, isolated,
from issue #14): the steady firing rate converges with the step at order ≈ 1, and at 0.05 ms it is
about **0.7 to 0.8 % above** the converged value, moving down as the step is refined. That is the
expected size of *e*ᵣ for firing rates; the same measurement for the continuous membrane is still
to be made (section 10).

**D7 — the fallback tolerance.** For quantities where the step runs do not give a usable error (a
rheobase that does not move between steps, for instance), proposed: 1 % relative, or the
measurement resolution, whichever is larger.

## 5. Level 1 — the isolated motoneuron (#14)

No network, no synapses, no randomness. The neuron starts at rest; current is injected in the soma.
Each measurement starts from a fresh neuron, because measuring changes the state.

The definitions below are those of `br.remoto.core.protocol.MotoneuronCharacterization`, which
already implements them on the ReMoto side. The MyoGen side implements the same definitions, not
its own preferred ones; where a definition is a bad choice, it is changed here for both.

| quantity | unit | definition |
|---|---|---|
| input resistance | MΩ | steady soma displacement under a sub-threshold step of **0.5 nA**, read at **500 ms**, divided by the current |
| membrane time constant | ms | the **slow component** of the charging transient under the same 0.5 nA step: −1 / slope of a least-squares fit of ln(V∞ − V) against time, between **20 and 80 ms** after the step |
| charging time to 63 % | ms | time for the soma to cover 63.2 % of the way to V∞. Reported, not compared: in a two-compartment neuron with a low-resistance soma it measures the fast soma charge, 3 to 20 times shorter than the time constant |
| rheobase | nA | the smallest sustained current that produces at least one spike in a **1000 ms** step, by bisection between 0 and a declared maximum, to **0.01 nA** |
| f–I curve | Hz | for each current, a **1000 ms** step; spikes in the first **200 ms** are discarded; rate = (n − 1) / (last − first) over the remaining spikes; 0 when fewer than two remain |
| AHP amplitude | mV | a **20 nA, 1 ms** pulse produces one spike; the deepest point below rest after it, within the first **200 ms** of the run |
| AHP duration | ms | from that spike to the moment the potential comes back to **10 %** of the amplitude |

**D8 — the currents of the f–I curve.** The curve is only informative between the rheobase and the
ceiling set by the refractory period (200 Hz with a 5 ms refractory period). In the pulse membrane
that ceiling is reached a little above 10 nA, so a sweep from 10 to 30 nA would measure only the
ceiling. Proposed: from the rheobase of each neuron to rheobase + 10 nA, in steps of 0.5 nA, plus
two points beyond the ceiling to check that both sides hold it.

**D9 — persistent inward currents.** Proposed: level 1 runs first with **γ = 0** (L-type calcium
off), which isolates the soma channels. A second pass, at a γ to be agreed, adds the hysteresis of
the f–I curve: the same currents swept up and then down without resetting the neuron between
points, reporting the current at which firing starts on the way up and stops on the way down. That
difference is what the persistent current is about, and it is also what the bistability scenario
([#17](https://github.com/rogeriocisi/remoto/issues/17)) depends on.

**Deliverable** (as in #14): the table of section 8 for each neuron and each step, the f–I curves
side by side, and each difference that counts explained in one line.

## 6. Level 2 — a nucleus of 100 units (#15)

Quantities: recruitment order, mean and standard deviation of the firing rate of each unit, CV₂ of
the interspike interval, and the resulting force.

### 6.1 Randomness is the main obstacle, and it can be removed

A ReMoto run draws its **population** — thresholds, conduction velocities, positions of the motor
units — from the seed, and its descending command is stochastic. Measured with `remoto converge
--seeds`, changing only the seed moves the mean force by **about 10 to 12 %**: 9.7 % in a scenario
whose descending command is deterministic, 12.2 % in scenario 17. Since the first has no
stochastic input, almost all of that comes from redrawing the population. With a fixed population and a fixed
input, the step error of the whole network is around **0.15 %** ([MODEL-NOTES.md](../MODEL-NOTES.md), section 2). Two
implementations compared with free randomness would therefore have a noise floor about 70 times
larger than the effect the comparison is looking for.

**D10 — frozen first.** Proposed: level 2 runs first with **nothing drawn**:

- the **population** is a table of section 3, one row per unit, with every per-unit parameter
  written out (a gradient applied by each side would be one more place to differ);
- the **input** is a set of spike trains, exchanged as a file of instants, delivered through
  synapses with declared parameters, or a declared injected current (a ramp, for recruitment).

Under that, the two implementations should agree per unit and per spike train, within the
tolerance of 4.3, and the comparison is as sharp as level 1. Only after that is explained does the
**free** version run: each side draws its own population and input from its own generator,
**N seeds per side** (proposed N = 20), and the comparison is between distributions: the difference
of the means against the spread across seeds, never one run against one run.

### 6.2 Definitions

| quantity | definition |
|---|---|
| recruitment order | the order of the first spike of each unit under the ramp; compared by Spearman's rank correlation between the two sides, and by the list of pairs that swap |
| firing rate | per unit, as in the f–I curve of section 5, over a declared steady window |
| CV₂ of the ISI | for consecutive intervals, 2·\|ISIₙ₊₁ − ISIₙ\| / (ISIₙ₊₁ + ISIₙ), averaged over the window (Holt et al., 1996), per unit |
| force | the sum of the motor unit twitches, only if both sides use the same twitch and force model (**D11**) |

**D11 — force.** The force depends on the muscle model as much as on the neurons. Proposed: force is
compared only if both sides can run the same twitch model with the same parameters; otherwise the
spike trains are the result of level 2, and force is reported per side without a comparison.

**A condition on the ReMoto side that is already met.** Until commit `889a890` (engine version
`syn2`), synaptic events arriving in the same integration step lost part of their charge, which
lowered the force of every network scenario ([MODEL-NOTES.md](../MODEL-NOTES.md), section 8). ReMoto results from before
that engine version must not be used in this comparison.

## 7. Level 3 — the closed loop of the tendon tap (#16)

Quantities: the bursts of the Ia and group II afferents, the intrafusal tension, and their
modulation by fusimotor drive. MyoGen already has the tendon tap reflex.

This level is the least specified on purpose: its details depend on what levels 1 and 2 teach. What
can be fixed now:

- the **tap** is a declared length perturbation of the muscle (amplitude, rise time, duration),
  identical on both sides, with the joint held otherwise;
- the **spindle** on the ReMoto side is the Mileusnic model, which reproduces its source in open
  loop ([MODEL-NOTES.md](../MODEL-NOTES.md), section 6). Proposed: before the loop is closed, the two spindles are
  compared **in open loop**, under the same imposed stretch and the same static and dynamic
  fusimotor rates, which is the regime in which the spindle model was validated;
- the **afferent fibres** of ReMoto draw a Gaussian term at every step ([MODEL-NOTES.md](../MODEL-NOTES.md), section 5),
  so their realisation changes with the step. The frozen version of 6.1 applies here too: the
  afferent spike trains are compared first with the receptor output as input, and the loop is
  closed last.

**D12** — the tap, the fusimotor rates and the γ levels, to be agreed after level 2.

## 8. Output format

**D13 — the format.** Proposed: one directory per run, the same on both sides, and nothing else is
read by the comparison script.

```
<level>/<neuron-or-nucleus>/<implementation>-<step>/
  manifest.json      implementation, version, commit, engine version (ReMoto), step, method,
                     seed (or "frozen"), resting potential, SHA-256 of the parameter file
  measures.csv       quantity,neuron,value,unit
  fi.csv             current_nA,rate_Hz            (level 1)
  spikes.csv         unit,time_ms                  (levels 2 and 3)
  trace-<name>.csv   time_ms,value                 (any continuous signal, with the unit in the manifest)
```

CSV with a header line, a dot as decimal separator, UTF-8, times in ms. Each side writes its own
directories; the **comparison script** reads two of them and writes the table of differences, with
the tolerance of 4.3 next to each one, and the figures side by side.

**D14 — where it lives.** Proposed: the parameter files, the comparison script and the agreed
outputs in a `comparison/` directory of this repository, so that the comparison is rerun by anyone
from a clone and its result is tied to a commit. The MyoGen side's runner lives where its
maintainers prefer, and only its outputs need to land here.

## 9. Decisions to take

| | decision | proposed | state |
|---|---|---|---|
| D1 | which membrane is compared | the continuous one; the pulse one as an internal reference | proposed |
| D2 | voltage convention | each side its own, resting potential in the manifest | proposed |
| D3 | parameter exchange | one JSON file per neuron, one table per nucleus, units in the field names, hash in the manifest | proposed |
| D4 | first neurons | the first S, FR and FF neurons of the soleus pool | proposed |
| D5 | step | fixed 0.05 ms on both sides, plus 0.025 ms on each; CVODE only as an extra column | proposed |
| D6 | spike definition | upward crossing of a declared soma potential, interpolated within the step | proposed |
| D7 | fallback tolerance | 1 % or the measurement resolution, whichever is larger | proposed |
| D8 | f–I currents | rheobase to rheobase + 10 nA by 0.5 nA, plus two points past the ceiling | proposed |
| D9 | persistent currents | γ = 0 first; then up-and-down sweep at an agreed γ | proposed |
| D10 | randomness at level 2 | frozen population and input first; then N = 20 seeds per side | proposed |
| D11 | force at level 2 | only with the same twitch model on both sides | proposed |
| D12 | level 3 details | after level 2 | open |
| D13 | output format | section 8 | proposed |
| D14 | location | `comparison/` in this repository | proposed |
| D15 | who runs each side | ReMoto side: this repository's maintainers; MyoGen side: to be named | open |

## 10. State on the ReMoto side

**Done.**

- The measuring routine of level 1, `MotoneuronCharacterization`, with the definitions of section 5
  and tests against closed-form answers where they exist (a passive membrane: Rn = 1/g and τ = C/g).
- Spike instants interpolated within the step, which D6 assumes.
- The continuous membrane, selectable per scenario (D1).
- The synaptic charge defect that would have biased level 2, fixed in engine version `syn2`.
- A tool to measure step sensitivity and the seed noise floor of a scenario: `remoto converge
  --seeds`.

**Missing before level 1 can run.**

1. The step error of the **continuous** membrane, measured as in 4.3 (only the pulse membrane has it
   today).
2. A runner that reads the parameter file of section 3 and writes the directories of section 8; today
   `MotoneuronCharacterization` is called from tests, not from the command line.
3. The agreement on the decisions of section 9.
4. The MyoGen side, which needs Python 3.12 and a compiled NEURON 8.2.7.

## References

- Cisi, R. R. L.; Kohn, A. F. Simulation system of spinal cord motor nuclei and associated nerves
  and muscles, in a Web-based architecture. *Journal of Computational Neuroscience*, 25(3), 520–542,
  2008.
- Destexhe, A. Conductance-based integrate-and-fire models. *Neural Computation*, 9(3), 503–514,
  1997.
- Holt, G. R.; Softky, W. R.; Koch, C.; Douglas, R. J. Comparison of discharge variability in vitro
  and in vivo in cat visual cortex neurons. *Journal of Neurophysiology*, 75(5), 1806–1814, 1996.
