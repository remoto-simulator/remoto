# Analysis recipes in Python

This chapter gathers the analyses most often asked for, ready to copy: force and its variability,
recruitment, discharge statistics, EMG, H reflex and M wave, sweep curves, intracellular signals and
comparison across seeds. They all start from a simulation already made, in the browser (the `.zip` of
*Export (ZIP)*) or on the command line (the folder of `remoto run`), and use the `pyremoto` package with
NumPy; some also use Matplotlib, SciPy or pandas.

Installing `pyremoto` and the first script are in the chapter *The command line and Python, step by
step*. For the recipes here, install also:

```
pip install "pyremoto[analysis]" matplotlib pandas
```

The numbers shown are those of real simulations: the soleus contraction (scenario A1) with 2 s simulated
and the seed of the scenario, the H reflex (scenario B1) and the force task of `legacy-force-task`, with
the engine version
`remoto-legacy-2b5-rng1-syn2-int1-strict1-nrv1-hill1-gam1-ap1-trc1-gnp1-rate1-fw1-fat1-srs1-jnt1-pls1-fsc1-flt1-spm1-xtk1-tsw2-mfo1-fdp1-tsd1-sqo2-nsw1-mas1-pca1-gto1-chn1-scp1-cmp1` (release 4.11.0). With another engine version or another
seed, yours will be different.

## Opening a simulation and seeing what it has

```python
from pyremoto import Run

run = Run("results/soleus")              # the folder of remoto run, or the .zip from the browser
print(run.provenance())                  # seed, engine version, step, duration, hash of the scenario

for output in run.outputs():             # every output; run.outputs("series") filters by kind
    print(output.english_name, output.english_kind, output.unit, output.label)
```

There are four readers, one for each kind of file:

| Method | Reads | Returns |
|---|---|---|
| `run.series("force-SOL")` | a series | `.times_ms`, `.values` (NumPy arrays) and `.unit` |
| `run.spikes("spikes-SOL")` | spikes | `.neurons` (who they are) and `.trains` (one array of instants, in ms, per neuron; empty for those that did not fire); `.count`, the total number of spikes |
| `run.signals("signals-SOL-S-1")` | the signals of a stored neuron | `.times_ms`, `.columns["Vs"]`, `.units["Vs"]` |
| `run.table("table-summary")` | a table | a list of dictionaries, one per row, with the values as text |

In Python each output has an English name, used in this chapter, and `run["force-SOL"]` opens it in the form of
its kind. The names of the files, in Portuguese (`forca-SOL`), are in the chapter *The result files*, and work
in the same places; `python -m pyremoto info` shows the two side by side.

## Force: mean, standard deviation and coefficient of variation

```python
f = run.series("force-SOL")
t, v = f.times_ms, f.values

plateau = (t >= 1000) & (t <= 2000)                # the window, in ms
mean, sd = v[plateau].mean(), v[plateau].std(ddof=1)
print(f"force from 1 to 2 s: {mean:.1f} ± {sd:.2f} {f.unit}  (CV {100 * sd / mean:.2f} %)")
```

```
force from 1 to 2 s: 345.0 ± 5.27 N  (CV 1.53 %)
```

The window matters more than it seems: the start of the contraction, while the force is still rising,
does not belong in a measure of variability.

**As in an experiment.** In studies of force variability, the signal is filtered and the slow trend is
removed before the standard deviation is computed. `steady` does that (the default is that of Watanabe
et al., 2013: a 25 Hz low-pass filter of 4th order, with the regression line subtracted):

```python
from pyremoto import steady

s = steady(run.series("force-SOL"), 1000, 2000)
print(f"mean {s.mean:.1f}, SD {s.sd:.3f}, CV {100 * s.cv:.3f} %, slope {s.slope:.2f} N/s")
```

```
mean 345.0, SD 4.901, CV 1.421 %, slope -6.74 N/s
```

The same function measures the torque (`run.series("torque")`), the angle and, with `rectify=True,
cutoff_hz=5`, the envelope of the EMG.

## Spikes, EMG and force in one figure

```python
import numpy as np
import matplotlib.pyplot as plt

mn = run.spikes("spikes-SOL")
emg = run.series("emg-SOL")
f = run.series("force-SOL")

fig, ax = plt.subplots(3, 1, sharex=True, figsize=(7, 6))
for n, train in zip(mn.neurons, mn.trains):
    ax[0].plot(train, np.full(len(train), n.index), ".", markersize=1, color="k")
ax[0].set_ylabel("motoneuron")
ax[1].plot(emg.times_ms, emg.values, linewidth=0.4)
ax[1].set_ylabel(f"EMG [{emg.unit}]")
ax[2].plot(f.times_ms, f.values)
ax[2].set_ylabel(f"force [{f.unit}]")
ax[2].set_xlabel("time [ms]")
fig.tight_layout()
fig.savefig("soleus.png", dpi=150)
```

<figure>
<img src="../img/python-soleus-en.png" alt="Spikes, EMG and force of the soleus">
<figcaption><b>Figure 5.</b> What the program above draws for the soleus contraction: each dot of the top
chart is the spike of one motoneuron, with those of lowest threshold at the bottom.</figcaption>
</figure>

`n.index` is the number of the motoneuron (1 is the one of lowest threshold). The list `mn.trains` comes
in the order of the summary table, which is not that of the index; that is why the chart uses `n.index`,
and not the position in the list.

## Recruitment: who fired, and when

```python
active = [n for n, train in zip(mn.neurons, mn.trains) if len(train) > 0]
print(len(active), "of", len(mn.neurons), "motoneurons fired;", mn.count, "spikes")

by_type = {}
for n in active:
    by_type[n.type] = by_type.get(n.type, 0) + 1
print(by_type)

# the instant of the first spike of each unit, in the order of the index
ordered = sorted(zip(mn.neurons, mn.trains), key=lambda pair: pair[0].index)
first = [(n.index, train[0]) for n, train in ordered if len(train)]
```

```
340 of 900 motoneurons fired; 7198 spikes
{'S': 340}
```

In a scenario with a ramp command (A3, A4), `first` against the value of the command at that instant is
the recruitment curve of the pool. The threshold and the rheobase of each motoneuron are in
`run.table("table-motoneurons-SOL")`.

For the train of one neuron by its name:

```python
soma = run.spikes("spikes-soma-SOL")
trains = {n.name: train for n, train in zip(soma.neurons, soma.trains)}
train = trains["MN S 1"]
rate = 1000 / np.diff(train)                       # the instantaneous rate, in Hz
print(f"MN S 1: {len(train)} spikes; mean instantaneous rate {rate.mean():.1f} Hz")
```

```
MN S 1: 31 spikes; mean instantaneous rate 15.7 Hz
```

## Discharge statistics: rate, CV and CV₂ per unit

`discharge_statistics` does, unit by unit, the same computations as the results screen and `remoto
sweep`: the mean rate, the CV of the intervals and the CV₂, only for the units with three intervals or
more in the window.

```python
from pyremoto import discharge_statistics

stats_mn = discharge_statistics(mn, 1000, 2000)     # the window, in ms
r = stats_mn.summary()
print(f"{r['measured']:.0f} units measured; median rate {r['rate_hz_median']:.1f} Hz; "
      f"ISI CV {r['isi_cv_median']:.3f}; CV2 {r['cv2_median']:.3f}")
```

```
285 units measured; median rate 12.6 Hz; ISI CV 0.126; CV2 0.143
```

`stats_mn.rate_hz`, `stats_mn.isi_cv` and `stats_mn.cv2` are arrays with one value per unit (`nan` for
those not measured), ready for a histogram or for a comparison with recorded units. A fourth argument,
`max_isi_ms`, leaves the pauses out: `discharge_statistics(mn, 1000, 2000, 300)`.

## EMG: RMS, envelope and spectrum

```python
emg = run.series("emg-SOL")
t, v = emg.times_ms, emg.values
step_s = (t[1] - t[0]) / 1000
window = (t >= 1000) & (t <= 2000)

rms = np.sqrt(np.mean(v[window] ** 2))
print(f"RMS of the EMG from 1 to 2 s: {1000 * rms:.1f} µV")

from pyremoto.analysis import envelope
env = envelope(v, 5.0, step_ms=t[1] - t[0])         # rectifies and filters at 5 Hz
print(f"mean envelope: {1000 * env[window].mean():.1f} µV")

from scipy.signal import welch
freq, power = welch(v[window], fs=1 / step_s, nperseg=8192)
cumulative = np.cumsum(power)
median = freq[np.searchsorted(cumulative, cumulative[-1] / 2)]
print(f"median frequency of the EMG: {median:.0f} Hz")
```

```
RMS of the EMG from 1 to 2 s: 22.4 µV
mean envelope: 15.5 µV
median frequency of the EMG: 203 Hz
```

`emg-SOL` is the EMG as an amplifier would give it (noise, attenuation and a 50 to 1000 Hz filter). To
apply your own processing, start from `emg-raw-SOL`, which has neither noise nor filter. The EMG is
sampled at every step of the simulation (20 kHz with the default step); to compare it with a recording
at 2 kHz, filter and resample.

## Spectrum of the force, the torque or the angle

```python
f = run.series("force-SOL")
x = f.values[window] - f.values[window].mean()      # without the mean
freq, power = welch(x, fs=1 / step_s, nperseg=len(x))
band = (freq > 0) & (freq <= 30)
plt.figure()
plt.semilogy(freq[band], power[band])
plt.xlabel("frequency [Hz]")
plt.ylabel("spectral density [N²/Hz]")
plt.savefig("force-spectrum.png", dpi=150)
```

The resolution in frequency is the inverse of the duration of the window: 1 s gives 1 Hz. To see a
tremor of 8 to 12 Hz or the modulation of an oscillatory command (scenarios C1, C4), use windows of
several seconds.

## The force task: mean and median frequencies of the EMG, and synchrony

Cardoso de Oliveira, Watanabe and Kohn (2022), the study of the ReMoto_AIDP scenarios, measured the soleus
in the force task from 4 to 10 s: the mean (MNF) and the median (MDF) frequencies of the spectrum of the
EMG, and the population synchrony index (PSI) of Yao, Fuglevand and Enoka (2000). `emg_spectrum` and
`population_synchrony` compute them with the definitions of those papers. The simulation is the scenario
`legacy-force-task` with its 12 s and its seed (`remoto run scenarios/legacy-force-task.json -o
results/force-task`).

```python
from pyremoto import Run, emg_spectrum, population_synchrony

task = Run("results/force-task")

sp = emg_spectrum(task.series("emg-raw-SOL"), 4000, 10000)
print(f"MNF {sp.mean_frequency():.1f} Hz, MDF {sp.median_frequency():.1f} Hz "
      f"({sp.segments} segments of 1 s)")

sync = population_synchrony(task.spikes("spikes-SOL"), 4000, 10000)
print(f"PSI {sync.psi:.3f}: {sync.units} active units, {sync.spikes} spikes in {sync.bins} bins of 1 ms")
```

```
MNF 131.8 Hz, MDF 119.5 Hz (11 segments of 1 s)
PSI 0.095: 830 active units, 152092 spikes in 6000 bins of 1 ms
```

The defaults of `emg_spectrum` are the processing of the study: the whole series through a zero-phase
1st-order Butterworth band-pass of 10 to 500 Hz, then Welch's method with a Hamming window and segments of
1 s (1 Hz of resolution) shared by half. Start from `emg-raw-SOL`, the EMG without the noise and the
filter of the amplifier. `sp.frequency_hz` and `sp.power` are the spectrum itself, for a figure, and a band
limits the two frequencies to it: `sp.median_frequency((20, 500))`.

De Freitas and Kohn (2024) measured the soleus, the gastrocnemii and the tibialis anterior at 5, 10 and
20% MVC with another processing: the EMG through a zero-phase band-pass of 20 to 1000 Hz and notches at
60 Hz and its odd harmonics up to 900 Hz, then one periodogram of the whole window with a Hamming window,
and the MDF between 20 and 1000 Hz. `emg_periodogram` does that processing:

```python
from pyremoto import DE_FREITAS_NOTCHES_HZ, emg_periodogram

one = emg_periodogram(task.series("emg-raw-SOL"), 4000, 10000, notch_hz=DE_FREITAS_NOTCHES_HZ)
print(f"MDF {one.median_frequency((20, 1000), centred=True):.1f} Hz "
      f"({one.segments} periodogram, {one.resolution_hz:.3f} Hz of resolution)")
```

```
MDF 122.5 Hz (1 periodogram, 0.167 Hz of resolution)
```

`centred=True` is the rule of `medfreq` of MATLAB, the one of the study: the power of each frequency is
spread over half the resolution on each side, and the median is read between the frequencies. The study
does not give the order of its band-pass nor the quality of its notches; `order` (4 by default) and
`notch_quality` (30) set them.

The PSI counts the spikes of all the active units in bins of 1 ms and compares the pairs of spikes that
fall in the same bin with those expected of units that fire independently: about zero for independent
units, slightly below, and higher the more the units fire together. `spikes-SOL` are the spikes at the
terminals, where the study took them; `spikes-soma-SOL` gives the index at the soma, before the
dispersion of the conduction (0.159 in this simulation). The values of the study are in its Table 3 and
its Figure 10.

## Common input: the coherence between cumulative spike trains

The cumulative spike train (CST) of a group of motor units is the count of their spikes in bins of
1 ms. The coherence between the CSTs of two groups measures the input they share, frequency by
frequency: from 0 to 5 Hz the common drive that the force follows, from 15 to 30 Hz what is attributed
to the cortex. `cumulative_coherence` splits the active units of a muscle at random into two halves,
or takes as many from each of two muscles with `other=`, and averages over 100 draws; the defaults are
the processing of Negro, Yavuz and Farina (2016), windows of 1 s without overlap. The simulation is the
scenario `legacy-force-variability`, the triceps surae driven by 400 descending axons, with its 16 s
and its seed (`remoto run scenarios/legacy-force-variability.json -o results/force-variability`).

```python
from pyremoto import Run, cumulative_coherence

run = Run("results/force-variability")

sol = cumulative_coherence(run.spikes("spikes-SOL"), 6000, 16000)
print(f"SOL: {sol.units} units per group, {sol.segments} windows of 1 s, chance {sol.confidence_level:.2f}")
for low, high in ((1, 5), (15, 30), (100, 250)):
    print(f"  {low} to {high} Hz: {sol.mean(low, high):.2f}")
few = cumulative_coherence(run.spikes("spikes-SOL"), 6000, 16000, units=10)
print(f"SOL, 10 units per group, 1 to 5 Hz: {few.mean(1, 5):.2f}")

between = cumulative_coherence(run.spikes("spikes-SOL"), 6000, 16000, other=run.spikes("spikes-MG"))
print(f"SOL-MG: {between.units} units from each, 1 to 5 Hz: {between.mean(1, 5):.2f}")
```

```
SOL: 328 units per group, 10 windows of 1 s, chance 0.28
  1 to 5 Hz: 0.88
  15 to 30 Hz: 0.49
  100 to 250 Hz: 0.48
SOL, 10 units per group, 1 to 5 Hz: 0.20
SOL-MG: 249 units from each, 1 to 5 Hz: 0.85
```

The coherence grows with the number of units in each group, so a simulated value is compared with a
measured one at the same number: an experiment decomposes tens of units, and `units=` fixes it. The
chance level is that of one estimate of L windows, `1 − 0.05^(1/(L − 1))`; the mean over the draws
varies less, and for independent groups it is about 1/L. `sol.frequencies_hz` and `sol.coherence` are
the spectrum, for a figure, and `sol.z` its Fisher transform, whose area in a band (`sol.area(0, 5)`)
is how several studies report it.

## H reflex and M wave in one simulation

```python
run = Run("results/h-reflex")                       # scenario B1
emg = run.series("emg-SOL")
t, v = emg.times_ms, emg.values

def peak_to_peak(start, end):
    stretch = v[(t >= start) & (t <= end)]
    return stretch.max() - stretch.min()

pulse = 5.0                                         # the Start of the PTN in the scenario, in ms
print(f"M wave: {peak_to_peak(pulse + 2, pulse + 20):.2f} {emg.unit}")
print(f"H reflex: {peak_to_peak(pulse + 20, pulse + 50):.2f} {emg.unit}")

mn = run.spikes("spikes-SOL")
in_m = sum(1 for train in mn.trains if np.any((train > pulse + 2) & (train <= pulse + 20)))
in_h = sum(1 for train in mn.trains if np.any((train > pulse + 20) & (train <= pulse + 50)))
print(in_m, "motoneurons in the M wave;", in_h, "in the H reflex")
```

```
M wave: 1.62 mV
H reflex: 0.60 mV
54 motoneurons in the M wave; 218 in the H reflex
```

The windows (2 to 20 ms and 20 to 50 ms after the pulse) are those of the `hm` protocol of `remoto
sweep`. Check on the EMG chart that they separate the two responses in your scenario: with other
distances or other conduction velocities, the latencies change.

## The recruitment curve, from a sweep

The sweep writes two files: `sweep.csv`, with one row per simulation, and, with `--seeds`,
`sweep-summary.csv`, with the mean and the confidence interval of each measure for each value.

```
remoto sweep scenarios/legacy-h-reflex-m-wave.json --protocol hm --values 10,12,14,16,20 --seeds 3 -o results/hm
```

```python
import pandas as pd

summary = pd.read_csv("results/hm/sweep-summary.csv")
intensity = summary.columns[0]                      # the column of the swept parameter

fig, ax = plt.subplots(figsize=(6, 4))
for measure, name in (("M_p2p[mV]", "M wave"), ("H_p2p[mV]", "H reflex")):
    d = summary[summary["measure"] == measure]
    ax.errorbar(d[intensity], d["mean"], yerr=d["sd"], marker="o", capsize=3, label=name)
ax.set_xlabel("stimulus intensity [mA]")
ax.set_ylabel("peak to peak [mV]")
ax.legend()
fig.tight_layout()
fig.savefig("hm-curve.png", dpi=150)

m = summary[summary["measure"] == "M_p2p[mV]"]["mean"].max()
h = summary[summary["measure"] == "H_p2p[mV]"]["mean"].max()
print(f"Hmax/Mmax = {h / m:.2f}")
```

```
Hmax/Mmax = 0.41
```

<figure>
<img src="../img/python-hm-curve-en.png" alt="The recruitment curve of the M wave and the H reflex">
<figcaption><b>Figure 6.</b> The recruitment curve the program above draws: five intensities, three seeds
each, with the standard deviation across the seeds.</figcaption>
</figure>

With five intensities the curve is coarse, and so is the Hmax/Mmax: the maximum of the H reflex may lie
between two points. For a real curve, use `--range 9:25:0.5`.

The columns of `sweep-summary.csv` are the parameter, `measure`, `n`, `mean`, `sd`, `se`, `ci95_low` and
`ci95_high`. Those of `sweep.csv`, in the `hm` protocol, are the parameter, `seed`, `M_p2p[mV]`,
`H_p2p[mV]`, `M_motoneuronios` and `H_motoneuronios`.

## Signals of one neuron: potential and conductances

```python
run = Run("results/soleus")
print([name for name in run if name.startswith("signals-")])

s = run.signals("signals-SOL-S-1")
print(list(s.columns))
vs = s.columns["Vs"]
print(f"soma potential of MN S 1: from {vs.min():.1f} to {vs.max():.1f} {s.units['Vs']}")

plt.figure()
plt.plot(s.times_ms, vs)
plt.xlim(1000, 1200)
plt.xlabel("time [ms]")
plt.ylabel("Vs [mV]")
plt.savefig("vs.png", dpi=150)
```

```
['signals-SOL-FF-851', 'signals-SOL-FF-875', 'signals-SOL-S-1', 'signals-SOL-S-400', 'signals-SOL-FR-801', 'signals-SOL-FR-825']
['Vd', 'Vs', 'gNa', 'gKf', 'gKs', 'gExc-dend', 'gInib-dend', 'gExc-soma', 'gInib-soma', 'gCa']
soma potential of MN S 1: from -1.0 to 84.4 mV
```

The potentials are measured from rest: 0 mV is the resting potential. The synaptic conductances
(`gExc-dend`, `gInib-soma`...) show what reached that cell, and `gKs` shows the afterhyperpolarization
after each spike.

## Several seeds: mean and confidence interval

Running the same scenario with several seeds and summarizing one measure:

```python
from pyremoto import Scenario, run_local
from scipy import stats

scenario = Scenario.load("legacy-soleus-contraction")
values = []
for seed in range(1, 6):
    run = run_local(scenario, duration_ms=2000, seed=seed)
    f = run.series("force-SOL")
    values.append(f.values[f.times_ms >= 1000].mean())

n = len(values)
mean, sd = np.mean(values), np.std(values, ddof=1)
half = stats.t.ppf(0.975, n - 1) * sd / np.sqrt(n)
print(f"mean force: {mean:.1f} N; 95% CI: {mean - half:.1f} to {mean + half:.1f} N (n = {n})")
```

For two conditions, repeat with the scenario changed (`scenario.table("...").set(...)`, described in the
chapter *Outside the browser*) and compare the two sets of values with `stats.ttest_ind(a, b,
equal_var=False)`. Using the same seeds in the two conditions does not pair the samples: treat them as
independent.

When what you want is the same measure for many values of a parameter, `sweep_local`, or `remoto sweep
--seeds` on the command line, does the loop, runs in parallel and hands over the summary ready.

## Taking the results to other tools

- **Neo** (for Elephant and SpikeInterface): `to_neo(run)` returns a `neo.Block`, with one `SpikeTrain`
  per neuron and one `AnalogSignal` per series.
- **NWB** (to keep and to deposit): `write_nwb(run, "soleus.nwb")`, or, with no code, `python -m pyremoto
  nwb results/soleus soleus.nwb`.
- **pandas:** `pd.DataFrame({"t_ms": f.times_ms, "force": f.values})`, or `pd.read_csv` straight on the
  file.
- **MATLAB:** `scipy.io.savemat("soleus.mat", {"t": f.times_ms, "force": f.values})`.

The details of Neo and NWB are in the chapter *Outside the browser*, in the section *Taking the result
to the analysis tools*.
