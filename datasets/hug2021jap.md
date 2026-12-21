# Hug et al. 2021, J Appl Physiol

Record of a public dataset, inspected on 2026-12-14 for issues #95 and #94. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: doi 10.6084/m9.figshare.12126627 (figshare, version 1). Article: Hug, Del Vecchio,
  Avrillon, Farina and Tucker, *Muscles from the same muscle group do not necessarily share common
  drive: evidence from the human triceps surae*, J Appl Physiol 130:342-354, 2021,
  doi 10.1152/japplphysiol.00635.2020.
- Downloaded: 2026-12-14: `IntraCoH.zip` and, later that day, the three `Inter_COH_*.zip` of the
  coherence between muscles (6.7 MB together); for issue #94, `Raw_S1_to_S6.zip`, one of the three
  zips of the decompositions (7.3 GB); for issue #95, the other two, `Raw_S7_to_S12.zip` and
  `Raw_S13_to_S18.zip` (12.4 GB), the md5 published by figshare matched for both.
- Licence checked: CC BY 4.0 in DataCite.
- Files: the 4 zips of the coherence, 12.9 MB, and the 3 raw zips, 21.1 GB; the md5 published by figshare matched for each; the sha256 are below.
  `IntraCoH.zip` holds 38 `.mat` files and their 38 `__MACOSX/._*` companions (not extracted); the
  `Inter_COH_<A>-<B>.zip` hold 22, 26 and 22 `.mat` files, two per subject, one per muscle, over
  the same interval. The same file name appears in more than one zip with different contents (the
  interval differs), so each zip is extracted to a folder of its own name. No name contains `..`,
  no path is absolute and no entry is a link.
- Format: MAT v5 (MATLAB 5.0, MACI64, created in November 2019). How to open: `scipy.io.loadmat`.
  `S<subject>_<muscle>_cleaned_ToeNeutral_intraCOH.mat` holds `firings_new`, a binary matrix of one
  row per motor unit and one column per sample, and `ref_signal_new`, the force, not calibrated,
  which the description says was not used for the coherence.
- Sampling rate: **not in the files of the coherence**. The description of the record puts `fsamp` only in the
  raw files. At 2048 Hz, the rate of the high-density EMG systems of these studies, the median
  interval of the units (about 200 samples in the gastrocnemii and 250 in the soleus) is a rate of
  10 and 8 spikes/s; that rate is an assumption of the analysis, not a value read. In the raw files
  it is read: `fsamp` is 2048 in each of the 49 files extracted for issue #94, and in each of the 122
  files of the three levels of the 17 subjects (issue #95). The assumption agrees with every raw file
  read; the files of the coherence still do not carry the rate.
- Subjects and units: the files of 17 of the 18 subjects (none of S2), 10 with the soleus (4 to 13
  units), 17 with the medial gastrocnemius (4 to 32) and 11 with the lateral one (4 to 11). The
  trains cover 41,671 to 175,885 samples, 20 to 86 s at 2048 Hz.
- Task: according to the description of the record, `ToeNeutral` is the standing heel raise, one of
  the five conditions of the raw files (10, 30 and 50% MVC in isometric plantarflexion, `ToeNeutral`
  and `ToeIn`). **The trains for the coherence are of that one condition**: the levels of force
  are only in the raw files.
- Pairs of muscles (`Inter_COH_*`): the medial gastrocnemius with the soleus in 11 subjects (2 to 13
  units in the smaller muscle), with the lateral gastrocnemius in 13 (2 to 11), and the lateral
  gastrocnemius with the soleus in 11 (1 to 8), 15.6 to 73.5 s at 2048 Hz.
- Raw files (`Raw_S1_to_S6.zip`, read for issue #94): 154 entries, 7.36 GB uncompressed, a folder
  per subject, S1 to S6, with `<code>_<level>_<muscle>.mat` for the levels 10, 30 and 50 and
  `<code>_ToeNeutral_<muscle>.mat` and `<code>_ToeIn_<muscle>.mat`, where `<code>` is a code of
  letters per subject (not copied here). Some pairs of level and muscle are missing: the lateral
  gastrocnemius at 10% MVC is only in S1 (as `_GLl`) and S2, and at 50% MVC it is not in S5. No name
  contains `..`, no path is absolute and no entry is a link; one `.DS_Store`. Only the 49 files of
  the three levels were extracted, each to `Raw_S1_to_S6/S<n>/`.
- Format of the raw files: MAT v5 (MATLAB 5.0, MACI64, created in 2019), the output of the DEMUSE
  decomposition. `MUPulses` is a cell of one vector of discharge times (in samples, counted from 1)
  per motor unit; `PNR`, the pulse-to-noise ratio of each unit (dB); `IPTs`, the pulse trains; `SIG`,
  the monopolar EMG of a grid, a cell of one signal per electrode: 13 by 5 electrodes 8 mm apart in
  the gastrocnemii and 8 by 4 electrodes 10 mm apart in the soleus (`IED`, in mm, in each file;
  `discardChannelsVec` marks the channels left out; read for issue #158); `ref_signal`, the force; `startSIGInt` and `stopSIGInt`,
  the interval decomposed (s); and paths on the computer of the laboratory. With `squeeze_me=True` a
  file of one unit gives the vector of that unit, not a cell. The interval does not mark where the
  trains are: in the soleus of S1 at 10% MVC it is 115 to 135 s, and the trains cover 25 to 228 s.
- Force of the raw files: **not calibrated**, in counts with an offset (about -3.0e6 at rest in S1,
  rising by 0.4e6 at 10% MVC and 1.1e6 at 30% MVC), the same in the files of the three muscles of
  one level. The level is only in the file name. Each file holds three trapezoidal contractions (in
  the force of S6 at 30% MVC there are four, and no unit discharges in one of them), with rises of
  4.5 to 6.7 s at the three levels and plateaus of 19.0 to 20.4 s at 10 and 30% MVC and 13.8 to 15.2
  s at 50% MVC, the corners of a trapezoid fitted to the force by least squares.
- Units of the raw files: 1 to 31 per file, 472 in all (77, 143, 55, 57, 63 and 77 in S1 to S6), 469
  with a PNR of 28 dB or more. A unit is not always tracked in the three contractions of its file.
- The other two raw zips (read for issue #95): `Raw_S7_to_S12.zip`, 156 entries, 7.95 GB
  uncompressed, and `Raw_S13_to_S18.zip`, 116 entries, 5.45 GB, with the names, the format and the
  checks of the first one (no `..`, no absolute path, no link; `.DS_Store` files and `__MACOSX`
  companions). Only the files of the three levels were extracted: 44 and 29, which with the 49 of
  the first zip make 122 files of 17 subjects (S14 has none of the levels; the files of the standing
  heel raise, `ToeNeutral` and `ToeIn`, stay in the zips). 1,182 units in all (472, 470 and 240 in
  the three zips). Each file at 10, 30 and 50% MVC is present for 17, 17 and 16 subjects in the
  medial gastrocnemius, 13, 14 and 14 in the soleus and 7, 14 and 10 in the lateral gastrocnemius.
- Sampling rate of the raw files: `fsamp` is 2048 in each of the 122 files, the rate the analysis of
  the coherence files assumed.
- Muscles recorded together: in each subject and level, the force (`ref_signal`) is the same array,
  sample for sample, in the files of the two or three muscles, so their discharges share one time
  base and the coherence between muscles can be measured at each level. Each file holds three
  contractions (four in the force of S6 at 30% MVC, as above).
- Used for: issue #95, the coherence between the cumulative spike trains of two groups of units of
  one muscle and of two muscles, against ReMoto with the same number of units per group
  (MODEL-NOTES, section 11); issue #94, the recruitment thresholds and the rate coding of the
  soleus and the gastrocnemii in trapezoidal contractions, from the raw files of S1 to S6; issue
  #95 again, the same coherence at 10, 30 and 50% MVC from the raw files of the 17 subjects; issue
  #155, the short-term synchrony between pairs of units of one muscle at the three levels (section
  21.2); issue #158, the shape of the surface MUAPs, averaged from `SIG` over the discharges of each
  unit at 10 and 30% MVC (section 21.3). The orientation of the grids against the fibres is not in
  the files; those analyses take the longer side of each grid as along the fibres.
- Reader: `pyremoto.datasets.load_hug2021` (issue #142), which checks the files against the table
  below; `python/examples/triceps_coherence.py people` measures the people of section 11 of
  MODEL-NOTES with it, and `motor_unit_recruitment.py people` those of section 15.
- Problems: the sampling rate is not in the files of the coherence; the levels of force are only
  in the raw files, and there only in the file name, with the force not calibrated; the subject code
  in the names of the raw files.

## Files

The files that were read, with their size in bytes, the md5 published by figshare, which matched,
and the sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `IntraCoH.zip` | 6,192,553 | `2747f7ca07c8c4f1f06095180cc3bd0a` | `088d21e1721646aef934fb086c9e13f82d7c960265bedeb71dfdb1e4fba1dd53` |
| `Inter_COH_GL-SOL.zip` | 1,945,914 | `65ed0cf71bc9a19d4f46a827500cfc5d` | `ab0b0731774b27edc3aec095da326fcbf2d8de5675a2ab48ef48a5ca17607bd7` |
| `Inter_COH_GM-GL.zip` | 2,184,985 | `4535cfa883e28e321f62c1ff5ac24c7c` | `f5f6012fe6acbfdf565e39349785402a246192b01c07cad58d3dab7bdc5e4631` |
| `Inter_COH_GM-SOL.zip` | 2,529,998 | `0ae15a85fcd03875fe4a6c0303fc8a00` | `d5ad3968156f95698cbdba012c9b975af5506e6e2fb3a6cf0d9e86fc613ca7ad` |
| `Raw_S1_to_S6.zip` | 7,830,544,840 | `7371d27066a8136aa109ad3781f99ea4` | `307dd72db4e1eee7048841b1f6cf92eec8bd9b56509b1a43a344f967c1184ac9` |
| `Raw_S7_to_S12.zip` | 7,886,619,754 | `c07b7282767b94b3a611b848fe6c1b30` | `ca96e05e1b15a12a4f403828157e8943f28aaa98dc0910ac391dac082c09e369` |
| `Raw_S13_to_S18.zip` | 5,401,407,952 | `f122ab2af7f9860b5595995d72cc53ae` | `550f982a2757a8e6b70ef095c07b7118bb6a4a59ebe74643bcf241282352cc4c` |
