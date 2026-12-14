# Hug et al. 2021, J Appl Physiol

Record of a public dataset, inspected on 2026-12-14 for issue #95. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: doi 10.6084/m9.figshare.12126627 (figshare, version 1). Article: Hug, Del Vecchio,
  Avrillon, Farina and Tucker, *Muscles from the same muscle group do not necessarily share common
  drive: evidence from the human triceps surae*, J Appl Physiol 130:342-354, 2021,
  doi 10.1152/japplphysiol.00635.2020.
- Downloaded: 2026-12-14: only `IntraCoH.zip`. Not downloaded: the three `Inter_COH_*.zip` of the
  coherence between muscles (6.4 MB together) and the three `Raw_*.zip` of the decompositions
  (20.1 GB).
- Licence checked: CC BY 4.0 in DataCite.
- Files: 1 zip, 6.2 MB; the md5 published by figshare matched; its sha256 is below. The zip holds 38
  `.mat` files and their 38 `__MACOSX/._*` companions (not extracted); no name contains `..`, no
  path is absolute and no entry is a link.
- Format: MAT v5 (MATLAB 5.0, MACI64, created in November 2019). How to open: `scipy.io.loadmat`.
  `S<subject>_<muscle>_cleaned_ToeNeutral_intraCOH.mat` holds `firings_new`, a binary matrix of one
  row per motor unit and one column per sample, and `ref_signal_new`, the force, not calibrated,
  which the description says was not used for the coherence.
- Sampling rate: **not in these files**. The description of the record puts `fsamp` only in the
  raw files. At 2048 Hz, the rate of the high-density EMG systems of these studies, the median
  interval of the units (about 200 samples in the gastrocnemii and 250 in the soleus) is a rate of
  10 and 8 spikes/s; that rate is an assumption of the analysis, not a value read.
- Subjects and units: the files of 17 of the 18 subjects (none of S2), 10 with the soleus (4 to 13
  units), 17 with the medial gastrocnemius (4 to 32) and 11 with the lateral one (4 to 11). The
  trains cover 41,671 to 175,885 samples, 20 to 86 s at 2048 Hz.
- Task: according to the description of the record, `ToeNeutral` is the standing heel raise, one of
  the five conditions of the raw files (10, 30 and 50% MVC in isometric plantarflexion, `ToeNeutral`
  and `ToeIn`). **The trains for the coherence are of that one condition**: the levels of force
  are only in the raw files.
- Used for: issue #95, the coherence between the cumulative spike trains of two groups of units of
  one muscle, against ReMoto with the same number of units per group (MODEL-NOTES, section 11).
- Problems: the sampling rate is not in the files of the coherence; the levels of force are only
  in the raw files.

## Files

The files that were read, with their size in bytes, the md5 published by figshare, which matched,
and the sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `IntraCoH.zip` | 6,192,553 | `2747f7ca07c8c4f1f06095180cc3bd0a` | `088d21e1721646aef934fb086c9e13f82d7c960265bedeb71dfdb1e4fba1dd53` |
