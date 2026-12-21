# Avrillon et al. 2024, eLife

Record of a public dataset, inspected on 2026-12-14 for issue #94. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: doi 10.6084/m9.figshare.24640944 (figshare, version 1), titled after the preprint, *The
  decoding of extensive samples of motor units in human muscles reveals the rate coding of entire
  motoneuron pools*. Article: Avrillon, Hug, Enoka, Caillet and Farina, *The identification of
  extensive samples of motor units in human muscles reveals diverse effects of neuromodulatory
  inputs on the rate coding*, eLife 13, RP97085, 2024, doi 10.7554/eLife.97085.
- Downloaded: 2026-12-14, the eight files of subject S1 in dorsiflexion, `S1_<level>_DF.otb+_decomp.mat_edited.mat`
  (1.4 GB). Not downloaded: the other 116 files of the record (13.4 GB), the dorsiflexion of S2 to
  S8 and the knee extension (`*_KE.*`, the vastus lateralis) of all subjects. The md5 published by
  figshare matched for each file; the sha256 are below.
- Licence checked: CC BY 4.0 in DataCite.
- Format: MAT v5 (MATLAB 5.0, MACI64, created in March 2023), the output of MUedit. How to open:
  `scipy.io.loadmat(..., squeeze_me=True, struct_as_record=False)`. Each file holds three
  structures: `signal`, with the EMG of four grids of 64 electrodes (`data`, 265 rows), `fsamp`,
  `target`, the trapezoid shown to the subject, and `path`, the force; `parameters`, the settings of
  the decomposition; and `edition`, with the discharge times after manual editing, one cell per grid
  (`Distimeclean`, in samples, counted from 1). `signal.Dischargetimes` has those of the automatic
  decomposition, before editing, one row per grid. In `signal.data` the rows 1 to 64 are the first grid,
  65 to 128 the second, and so on (issue #116: the units of each grid decomposed again from its rows
  pair with the edited units of the same grid); `signal.EMGmask` leaves out no electrode in the eight
  files.
- Sampling rate: **2048 Hz, read** from `signal.fsamp` in each of the eight files.
- Force: in % of the maximal voluntary contraction (MVC). `target` goes from 0 to the level in the
  file name (10 to 80) and `path` follows it, its plateau averaging 10.4, 20.3, 30.4, 40.0, 49.6,
  59.8, 70.1 and 80.1% MVC.
- Subject, muscle and units: the tibialis anterior of S1, isometric dorsiflexion at 10, 20, 30, 40,
  50, 60, 70 and 80% MVC. The four grids give 60 to 100 units per file; the same unit can appear in
  two grids, and with the duplicate criterion of the decomposition (`parameters.duplicatesthresh`,
  0.3) one pair was found at 40% MVC and 21 at 60% MVC, which leaves 60 to 88 distinct units per
  file (611 in all).
- Task, as read from `target`: one trapezoidal contraction per file, 30.6 to 48.5 s, with a rise and
  a fall at 5% MVC/s (1.9 s at 10% MVC to 15.3 s at 80% MVC) and a plateau of 20 s up to 40% MVC,
  15 s at 50 and 60% MVC and 10.6 s at 70 and 80% MVC.
- Used for: issue #94, the recruitment thresholds and the rate coding of the tibialis anterior in a
  trapezoidal contraction, against ReMoto in the same contraction (with `caillet2023`, from the same
  laboratory and protocol, at 30 and 50% MVC); issue #116, the agreement of the decomposition of
  pyremoto with the edited and the automatic discharges of the files (section 33 of MODEL-NOTES).
- Reader: `pyremoto.datasets.load_avrillon2024` (issue #142), which checks the files against the
  table below, and `load_avrillon2024_grids` (issue #116), the raw EMG of each grid with its edited and
  automatic discharges; `python/examples/motor_unit_recruitment.py people` measures the people of section 15
  of MODEL-NOTES with it.
- Problems: the units of one file are spread over four grids and have to be merged; one subject was
  read.

## Files

The files that were read, with their size in bytes, the md5 published by figshare, which matched,
and the sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `S1_10_DF.otb+_decomp.mat_edited.mat` | 134,244,941 | `8aa18b97cb769ef7b92e5bfb3a2daeae` | `aa3dcaeb7b8e652804a39bc4e654cb6f1361d28a2bf03d539194382104a12570` |
| `S1_20_DF.otb+_decomp.mat_edited.mat` | 163,369,193 | `d7684a00c96ea4f4328aa86437482a4a` | `6528f1b0e7a2136932d1f7dbd87397505392bc4dc25cee345cda069aaae98721` |
| `S1_30_DF.otb+_decomp.mat_edited.mat` | 203,865,079 | `8bca48c2646fae4768a48e4f934740da` | `53b0e58bd355adb3d42deff4aabbb4b45fddc8090fd39c02df7dd20d3bdfe019` |
| `S1_40_DF.otb+_decomp.mat_edited.mat` | 206,682,515 | `523abfd77baaba19bcae242f03baf42c` | `498a544bb685e0f46c9701bbcd65b6b463c270a4626efb165575ea3e36a38156` |
| `S1_50_DF.otb+_decomp.mat_edited.mat` | 188,424,495 | `4f9ab03cb5ffb2d55e283cbf3cb01217` | `1ffd84bebfd8790ff15fbec79c17693c742a6a809742b64406d69ec0d911390e` |
| `S1_60_DF.otb+_decomp.mat_edited.mat` | 232,769,516 | `63d4d97e8cafdeb4cd97281e31730ca8` | `f973a978ffad4c1535788496d37c44f444e3c80e5312789db7ff20f2c32c6b6d` |
| `S1_70_DF.otb+_decomp.mat_edited.mat` | 193,948,017 | `031fb05f5a9c43f8804b359fec0cad42` | `88752adde35ad8eab59c9be7258f09187441d10d7229f38a934b013b5f0739a5` |
| `S1_80_DF.otb+_decomp.mat_edited.mat` | 190,690,259 | `e00396b31972a05173bdbbb9f77c2853` | `097ff7a8542aa6505ce43be1ea92f85bbbc3ebe67a1ef3c114aaa9a426fb3e0c` |
