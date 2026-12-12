# Analyzing on the screen itself

A good part of the analysis of an experiment can be done without leaving the results screen. Below the
menus of the chart there are four blocks of options, which appear according to the chart chosen: **EMG**,
**Statistics per unit**, **Analysis** and **Advanced graphic settings**. After changing an option, click
**Plot**. What the screen computes is what **Download CSV** takes.

## The EMG: sampling, filter, noise and attenuation

With the *EMG* chart, the **EMG** block controls how the signal is processed, as in an electromyography
amplifier. The default EMG (filtered from 50 to 1000 Hz, with noise and attenuation) is the one the engine
records; with other options, the screen rebuilds it from the raw EMG.

| Option | What it does | Default |
|---|---|---|
| **Sampling** | All samples, or 1 of 2, or 1 of 5 | all |
| **EMG filtering** | Turns the band-pass filter on | on |
| **From [Hz] to [Hz]** | The band of the filter. It must stay above 0 Hz and below half the sampling frequency of the EMG (one sample per integration step); if it goes past, the server says what the limit of that simulation is | 50 to 1000 |
| **Filter** | A 1st-order low-pass with a 2nd-order high-pass, or 3rd order for both | 1st/2nd |
| **EMG noise** | Adds noise to the signal | on |
| **Noise model** | *White*, the noise of the original ReMoto, proportional to the signal; or *Layered*, the noise of a real recording | White |
| **EMG attenuation** | Applies the attenuation and the widening of the potential of each unit according to its depth in the muscle | on |

Turn off the filter, the noise and the attenuation to see the **raw EMG**: the plain sum of the potentials
of the motor units. Choose a stored unit in the *Motor units* menu to see the potential of a single unit.

### The layered noise

The *Layered* model reproduces the noise of a real recording, which is the same at rest and during the
contraction, and does not go away when the muscle is still. Each layer has its own level:

| Field | What it is | Default |
|---|---|---|
| **SNR (dB)** | How many dB the noise floor stays below the RMS of the simulated EMG; the other layers follow in the same proportion. Empty: the levels in µV hold as they are | 20 |
| **Floor (µV RMS)** | The background noise of the amplifier and of the electrode | 5 |
| **Spectral slope** | 0 is white noise; −1 is pink | −0.5 |
| **AC coupling (Hz)** | The high-pass of the amplifier | 10 |
| **Floor up to (Hz)** | Up to which frequency the floor goes | 1000 |
| **Mains (µV RMS)** and **Mains frequency** | The 60 Hz or 50 Hz interference | 2; 60 Hz |
| **Baseline drift (µV RMS)** | The slow oscillation of the baseline | 20 |

A level of 0 turns the layer off. The 50 to 1000 Hz band of the filter removes the drift: turn the filter
off to see it. To use the levels of **a recording of your own**, the command line has `remoto emg-noise`,
which measures the noise of the rest segments of a file and returns the values ready for these fields
(chapter *The command line and Python, step by step*).

## Statistics per unit: rate, CV and CV₂

The charts *Mean Discharge Rate per Unit*, *ISI CV per Unit* and *ISI CV₂ per Unit* exist for motoneurons,
afferents, tracts and interneurons. Each one draws **one point per unit** and summarizes the distribution:
how many units were measured, the median, the mean and the standard deviation across them. These are the
measures used to compare a simulation with recordings of single motor units.

| Quantity | Definition |
|---|---|
| **Mean rate** | The number of intervals divided by their sum, in Hz: the discharge rate of the unit while it is firing |
| **ISI CV** | The standard deviation of the interspike intervals of the unit divided by their mean. 0 is perfectly regular firing; 1 is that of a Poisson process |
| **CV₂** | The mean of 2·\|ISI₂ − ISI₁\| / (ISI₂ + ISI₁) over the pairs of neighboring intervals. It measures the local irregularity, and so it is not inflated by a slow change of the rate |

The **Statistics per unit** block defines what enters the computation:

| Field | What it does |
|---|---|
| **Window from [ms] to [ms]** | Only the spikes inside the window count. Empty: the whole simulation |
| **Longest interval [ms]** | An interval above this value is a pause, not an interval: it is left out, and with it the CV₂ pairs it would join. Empty: no limit |

Only a unit with **three intervals or more** in the window enters. Choose the window of steady firing (the
plateau of a contraction), not the whole run: the start of a contraction, when the units are being
recruited, inflates the variability.

### Comparing with recorded units: the geometric coverage

In **Reference distribution (CSV)**, send a file with the same quantity measured in units recorded in an
experiment, one unit per line (columns separated by comma, semicolon or tab; decimal point), and choose the
**Column**. The file is read in your browser, and only the values of the chosen column go with each
request: nothing is stored on the server.

With the reference, the chart shows the two distributions (the simulated one and the recorded one) and the
**geometric coverage**: from 0% (nothing in common) to 100% (the simulation reproduces the whole recorded
distribution). The densities are estimated with a Gaussian kernel with Scott's bandwidth, each one divided
by its peak. The coverage needs at least two measured units with different values on each side. Because it
depends on these choices, a coverage computed here compares with another one computed here; with values
published by another program, only approximately.

## Analysis: basic statistics and FFT

Tick **Analysis** and choose the **Kind of analysis**.

### Basic statistical parameters

It computes, on the series that is on the chart: the **number of points**, the **mean**, the **variance**,
the **standard deviation**, the **coefficient of variation** (standard deviation divided by the mean, no
unit), the **minimum value** and the **maximum value**. Each one has its own checkbox, to show only the
ones you want. The variance and the standard deviation are those of the whole series (divisor n). The chart
gets three horizontal lines: the mean, the mean minus one standard deviation and the mean plus one.

### The window of the analysis

By default, the analysis covers the whole series. To analyze **only a stretch**, tick *Advanced graphic
settings* and fill in the **X axis** (from... to...), in ms: the statistics and the FFT then cover only
what is inside those limits. The limit of the Y axis only crops the drawing, and does not enter the
computation. Zooming the chart with the mouse does not change the analysis either.

This is how you measure, for example, the mean force and the coefficient of variation of the force on the
plateau of a contraction: the *Muscle Force* chart, *Analysis* on, *Advanced graphic settings* on, X axis
from 2000 to 5000.

### FFT

The amplitude spectrum of the series, against the frequency in Hz. It serves to see how much of an
oscillation of the command reaches the force or the EMG, the tremor, the frequency content of the EMG.

| Field | What it does |
|---|---|
| **Number of points used in FFT** | How many samples enter, from the start of the window. The number is rounded up to the next power of 2, padding with zeros. Empty: the whole window |
| **Periodic signal** | Unticked, the amplitude is the modulus of the transform. Ticked, it is 2 × modulus / n, which gives the amplitude of each sinusoidal component in the unit of the signal |
| **X axis**, **Y axis** (from... to...) | The limits of the chart of the spectrum: for example, from 0 to 50 Hz to look at the force |

The frequency resolution is the sampling frequency divided by the number of points: with the step of
0.05 ms (20 kHz) and 5 s of signal, about 0.15 Hz. Discount the mean before interpreting the first point of
the spectrum (0 Hz), which is the mean level of the signal.

The FFT exists only for series sampled at a constant time step: a force, a potential, the EMG, an angle.
Spike times, instantaneous rates, intervals and charts of one quantity against another have no FFT, and the
option does not appear for them.

## Advanced graphic settings: comparing side by side

Tick **Advanced graphic settings** to build a figure with several charts.

| Option | What it does |
|---|---|
| **Number of subplots** | From 1 to 8, one below the other |
| **Subplot** | Which of them is the current one: it is where the next *Plot* draws, and where *Download CSV* and *Download PNG* come from. A click on a subplot also makes it the current one |
| **Hold On** | The next *Plot* draws over what is already in the current subplot, instead of replacing it. The two curves need axes with the same units; otherwise, the screen warns you |
| **X axis**, **Y axis** (from... to...) | The limits of the axes. That of the X axis is also the window of the analysis |
| **Title**, **X label**, **Y label**, **Legend** | The texts of the figure |
| **Plot color**, **Darker**, **Random colors** | The color of the curve |
| **Chart height** | From 100 to 2000 px (default 300) |
| **Font size** | From 6 to 40 px (default 12) |

Two common uses:

- **Lining up in time what goes in and what comes out.** Three subplots: the raster of the motoneurons in
  the first, the EMG in the second, the force in the third. Since they share the time axis, zooming one
  zooms all of them.
- **Overlaying two curves.** With *Hold On*, plot the force of the soleus and then that of the medial
  gastrocnemius in the same subplot, each with its own color and its own legend.

To compare **two different simulations** (two conditions, two seeds), the screen does not overlay one on
the other: download the CSV of each one, or use the summary of a batch (next chapter), the command line or
Python (Part V).

## Taking the data with you

| What | How | Format |
|---|---|---|
| The chart on the screen, with the options applied | **Download CSV**, **Download PNG** | CSV with the columns of the chart; PNG figure |
| A raw output | **files**, at the top of the panel | One CSV per output, with every point |
| The whole simulation | **Export (ZIP)** | Manifest, configuration and all the CSVs |
| For Python, Neo and NWB | **Export (NWB)** or **Use in Python** | NWB file, or the `pyremoto` commands |

The result files, with the name and the unit of each output, are described in the chapter *The result
files*.
