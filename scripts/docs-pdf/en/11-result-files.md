# The result files

Every simulation of ReMoto, made in the browser, on the command line or from Python, writes the same thing:
a manifest, the configuration used and one table for each output. This chapter describes those files and
lists every output there is, with the name and the unit of each one. It is the reference for whoever will
analyze the results outside the simulator, and for writing measures (`mean(forca-SOL)`) in batches and in
sweeps.

## What a simulation writes

| File | What it is |
|---|---|
| `manifest.json` | The identity of the simulation: its code, the name and the SHA-256 of the scenario, the **seed**, the **engine version**, the status (`DONE`, `FAILED`, `CANCELLED`) and the dates of start and end |
| `config.json` | The scenario exactly as it ran, already with the duration and the seed used. Running it again with the same engine version gives the same numbers |
| `results/` | One file per output, in CSV |
| `results/catalogo.csv` | The index of the outputs of that simulation: one line per file, with the kind, the quantity and the unit |

The folder the command line writes (`remoto run -o folder`) and the `.zip` the browser exports have the
same content. The only difference is the compression: in the folder, each CSV is compressed
(`forca-SOL.csv.gz`); in the `.zip`, it is not (`forca-SOL.csv`). The Python package reads both without you
having to care about it; Excel, R and pandas open both formats (pandas reads `.csv.gz` directly).

Only what the simulation has is written: a scenario without afferents has no `disparos-SOL-Ia`, and the
outputs of the tendon only exist with the Hill muscle.

## The three file formats

The `catalogo.csv` classifies each output as one of three kinds.

### Series (`serie`)

A quantity sampled at every integration step. Two columns: the time in ms and the value, with the unit in
the header.

```
t_ms,valor[N]
0.0,0.0
0.05,17.483283980380477
0.1,17.5210
```

With the default step of 0.05 ms, that is 20,000 lines per simulated second.

### Spikes (`disparos`)

One line per spike: the instant, in ms, and the number of the unit that fired.

```
t_ms,unidade
33.5,795
33.5,796
34.05,12
```

The number of the unit is the index of the neuron inside the group, the same as in the column `unidade` of
the property tables and of the summary table. In the motoneurons, the numbering follows the order of
recruitment: the S units first, then the FR and the FF. A neuron that did not fire does not appear in the
file.

### Table (`tabela`)

Anything else: one line per neuron, per motor unit or per instant, with several columns and the unit of
each one in the header.

## The catalog: one line per output

The file `results/catalogo.csv` describes the outputs of that simulation:

| Column | Content | Examples |
|---|---|---|
| `nome` | The name of the file, without the extension | `forca-SOL`, `disparos-SOL-Ia` |
| `tipo` | `serie`, `disparos` or `tabela` | |
| `grupo` | `biomecanico`, `neural` or `geral` | |
| `elemento` | The part of the model | `musculo`, `emg`, `tendao`, `articulacao`, `fuso`, `otg`, `motoneuronios`, `aferentes`, `interneuronios`, `tratos` |
| `nucleo` | The muscle, the pool of interneurons or `DT` (tracts) | `SOL`, `IN_ext`, `DT` |
| `subtipo` | The type inside the pool | `Ia`, `RC`, `CM_ext`, `FF` |
| `grandeza` | What is measured | `muscleForce`, `EMG`, `spikeTimes`, `jointAngle` |
| `ponto` | Where, when there is more than one place | `terminal`, `soma`, `estimulo`, `filtrado`, `bruto` |
| `unidade` | The unit of the values | `N`, `mV`, `N.m`, `graus`, `Hz` |
| `rotulo` | A short description | `Raw EMG`, `MNs at terminal` |
| `indice` | The neuron or the motor unit, in the outputs of a single cell | `851` |

The names of the outputs are fixed and do not change with the language of the simulator. The Python package
takes each one by an English name too (`force-SOL` for `forca-SOL`); the table of the two names is on the page
*Outside the browser* of the guide, in the part on Python. The units in the
files are fixed too, and a few are written in Portuguese: `graus` (degrees), `normalizado` (normalized) and
`% CVM` (% MVC). In the lists below, `<M>` is a muscle (`SOL`, `MG`, `LG` or `TA`) and `<n>` is the number
of a unit.

## Every output

### Muscle and EMG

| Name | Kind | Unit | What it is |
|---|---|---|---|
| `forca-<M>` | series | N | The force of the muscle |
| `forca-um-<M>-<n>` | series | N | The force of a stored motor unit (with the twitch models) |
| `emg-<M>` | series | mV | The surface EMG as an amplifier would give it: with noise, attenuation and a 50 to 1000 Hz filter |
| `emg-bruto-<M>` | series | mV | The EMG without noise and without filter, with the attenuation by depth |
| `emg-bruto-sem-atenuacao-<M>` | series | mV | The EMG without noise, without filter and without attenuation: the plain sum of the potentials |
| `emg-bruto-um-<M>-<n>`, `emg-bruto-um-sem-atenuacao-<M>-<n>` | series | mV | The potential of a stored motor unit, in the EMG |
| `musculo-comprimento-<M>`, `musculo-velocidade-<M>`, `musculo-aceleracao-<M>` | series | m, m/s, m/s² | The kinematics of the fascicle |
| `musculo-comprimento-normalizado-<M>` | series | normalized | The length divided by the optimal length |
| `musculo-ativacao-<M>`, `musculo-ativacao-s-<M>`, `musculo-ativacao-f-<M>` | series | normalized | The total activation, that of the slow units and that of the fast ones (Hill muscle) |
| `musculo-forca-ativa-s-<M>`, `musculo-forca-ativa-f-<M>`, `musculo-forca-paralela-<M>`, `musculo-forca-viscosa-<M>` | series | normalized | The parts of the force in the Hill muscle |
| `musculo-forca-normalizada-<M>` | series | % MVC | The force as a percentage of the maximum voluntary contraction |
| `musculo-angulo-penacao-<M>` | series | degrees | The pennation angle |
| `tendao-comprimento-<M>`, `tendao-forca-<M>` | series | m, N | The tendon (Hill muscle) |
| `mt-comprimento-<M>`, `mt-braco-momento-<M>` | series | m | The length of the musculotendon unit and the moment arm at the ankle |
| `tabela-unidades-motoras-<M>` | table | | One line per motor unit (see below) |

### Joint

| Name | Kind | Unit | What it is |
|---|---|---|---|
| `torque` | series | N·m | The total torque at the ankle. Negative is plantar flexion; positive, dorsiflexion |
| `articulacao-angulo` | series | degrees | The angle of the ankle. 0° is the foot at 90° to the leg; positive is dorsiflexion |
| `articulacao-velocidade` | series | degrees/s | The angular velocity |
| `articulacao-torque-muscular`, `articulacao-torque-gravitacional`, `articulacao-torque-passivo` | series | N·m | The parts of the torque |
| `articulacao-disturbio` | series | N·m | The disturbance torque |
| `articulacao-centro-massa`, `articulacao-centro-pressao` | series | mm | In the inverted pendulum |

### Proprioceptors

| Name | Kind | Unit | What it is |
|---|---|---|---|
| `fuso-ia-<M>`, `fuso-ii-<M>` | series | Hz | The rate the spindle commands for the Ia and II fibers of the muscle |
| `otg-ib-<M>` | series | Hz | The rate the tendon organ commands for the Ib fibers |

### Spikes

| Name | What it is |
|---|---|
| `disparos-<M>` | The motoneurons of the muscle, **at the terminal** of the axon (the end plate): what the muscle receives |
| `disparos-soma-<M>` | The same motoneurons, **at the soma**: what the spinal cord decided |
| `disparos-<M>-Ia`, `disparos-<M>-II`, `disparos-<M>-Ib` | The afferent fibers of the muscle, at the terminal (arriving at the spinal cord) |
| `disparos-estimulo-<M>-Ia` (and `-II`, `-Ib`) | The same fibers, at the point of the electrical stimulus of the nerve |
| `disparos-IN_ext-RC`, `-IaIn`, `-IbIn`, `-gII` (and `IN_flex`) | The interneurons of each side, by type |
| `disparos-DT-<tract>` | The axons of a descending tract or of a noise source |

In the files, the tracts have the internal names of the model:

| On the screen | In the file |
|---|---|
| CM_ext, CM_flex | `CM_ext`, `CM_flex` |
| ExcINs_ext, ExcINs_flex | `RBE_ext`, `RBE_flex` |
| InhINs_ext, InhINs_flex | `RBI_ext`, `RBI_flex` |

The difference between `disparos-<M>` and `disparos-soma-<M>` is the conduction along the axon: the delay,
the collision with antidromic spikes and the conduction block. For the force and the EMG, the terminal is
what counts; for the firing rate of the motoneuron, both give the same, except in those cases.

### Tracts

| Name | Kind | Unit | What it is |
|---|---|---|---|
| `trato-isi-medio-<tract>` | series | ms | The mean interval between spikes that the scenario commands for the tract, over time |

### Signals of a stored neuron

`sinais-<M>-<type>-<n>` (motoneuron, for example `sinais-SOL-S-1`) and `sinais-IN_ext-<type>-<n>`
(interneuron) are tables with one line per step and one column per signal:

| Column | Unit | What it is |
|---|---|---|
| `t_ms` | ms | The time |
| `Vs`, `Vd` | mV | The potential of the soma and that of the dendrite (motoneurons only), in relation to rest |
| `gNa`, `gKf`, `gKs` | nS | The conductances of sodium, of fast potassium and of slow potassium |
| `gCa` | nS | The calcium conductance of the dendrite (motoneurons only) |
| `gExc-dend`, `gInib-dend`, `gExc-soma`, `gInib-soma` | nS | The synaptic conductances, excitatory and inhibitory, in each compartment |

Only the neurons marked to store signals have this file (in the editor, *Index of MNs that will have
signals stored*).

### Property tables

| Name | One line per | Columns |
|---|---|---|
| `tabela-motoneuronios-<M>` | motoneuron | `unidade`, `tipo`, `cd` (the name, such as `MN S 1`), `limiar[mV]`, `velocidade_axonio[m/s]`, `resistencia_entrada[MOhm]`, `reobase[nA]`, `limiar_axonio[mA]`, `posicao`, `guardado` |
| `tabela-unidades-motoras-<M>` | motor unit | `unidade`, `tipo`, `cd`, `pico_abalo[N]`, `tempo_contracao[ms]`, `meia_relaxacao[ms]`, `amplitude_muap[mV]`, `posicao_y[mm]`, `posicao_z[mm]`, `atenuacao[%]`, `alargamento[%]`, `guardada` |
| `tabela-aferentes-<M>` | afferent fiber | `unidade`, `tipo`, `cd`, `limiar_recrutamento`, `velocidade_axonio[m/s]`, `limiar_axonio[mA]` |
| `tabela-interneuronios-IN_ext` (and `IN_flex`) | interneuron | `unidade`, `tipo`, `cd`, `limiar[mV]`, `resistencia_entrada[MOhm]`, `reobase[nA]`, `posicao`, `guardado` |

They are the values each cell received **in that simulation**, after the random draws.

### General tables

| Name | What it is |
|---|---|
| `tabela-resumo` | One line per neuron of the whole scenario: `nucleo`, `categoria` (MN, AF, IN, TR), `tipo`, `cd`, `unidade`, `disparos`, `freq_primeiro_intervalo[Hz]`, `freq_regime[Hz]`, `freq_intervalo_1[Hz]` to `freq_intervalo_4[Hz]`, `gmax_exc_dendrito[uS]`, `gmax_inib_dendrito[uS]`, `disparos_recebidos_exc`, `disparos_recebidos_inib`, `limiar[mV]`, `resistencia_entrada[MOhm]` |
| `tabela-parametros` | The step (`passo`, in ms), the duration (`duracao`, in ms) and the noise/EMG relation (`ruido_emg`) of the simulation |
| `catalogo` | The index described above |

## How much space it takes

The size grows with the simulated duration, with the number of series outputs and with the number of
spikes. For an order of magnitude: the contraction of the soleus (A1), with 0.3 s simulated, writes 48 files
that add up to about 2 MB compressed; each series of 1 s with the default step has 20,000 lines. A scenario
with the four muscles, the Hill muscle and 30 s simulated can reach hundreds of megabytes. If space is a
problem, increase the integration step only after checking that the result does not change (`remoto
converge`), or analyze and delete.

## Opening without ReMoto

The files are ordinary CSV, with a decimal point and a comma between the columns:

```python
import pandas as pd

force = pd.read_csv("results/soleus/results/forca-SOL.csv.gz")
print(force.columns.tolist())        # ['t_ms', 'valor[N]']
print(force["valor[N]"].mean())
```

In R, `read.csv(gzfile("forca-SOL.csv.gz"))`. In MATLAB, decompress first (`gunzip`) and use `readtable`.
In Excel, decompress and open the `.csv`; on systems set up for a decimal comma, use *Data → From
Text/CSV* and choose the point as the decimal separator.

The package `pyremoto`, described in the next chapters, saves that work: it reads the folder or the `.zip`
and hands over each output as NumPy vectors, with the unit.
