# Caillet et al. 2023, eNeuro

Record of a public dataset, inspected on 2026-12-14 for issue #94. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: doi 10.6084/m9.figshare.22149287 (figshare, version 1). Article: Caillet, Avrillon,
  Kundu, Yu, Phillips, Modenese and Farina, *Larger and Denser: An Optimal Design for Surface Grids
  of EMG Electrodes to Identify Greater and More Representative Samples of Motor Units*, eNeuro
  10(9), ENEURO.0064-23.2023, 2023, doi 10.1523/ENEURO.0064-23.2023.
- Downloaded: 2026-12-14, the one file of the record, `Caillet_et_al_2023_supplementary_data.zip`
  (4.0 GB). The md5 published by figshare matched; the sha256 is below.
- Licence checked: CC BY 4.0 in DataCite.
- Files: the zip holds 97 entries, 4.23 GB uncompressed: a `README.docx`; the raw signals of the 256
  electrodes (`RAW_HDEMG_SIGNALS/S<n>/*.otb+`); and the decomposed and manually edited spike trains
  (`PROCESSED_256_CHANNELS/`) in three versions, the 256 channels decomposed together
  (`Final_datasets_256`), each grid of 64 channels on its own (`Individual_64ch_grids`), and the four
  grids merged with the duplicates removed (`Final_datasets_4_64`), which the README calls the
  largest samples of the study. No name contains `..`, no path is absolute and no entry is a link.
  Only `Final_datasets_4_64` and the README were extracted; the table gives their hashes.
- Format: MAT v5 (MATLAB 5.0, PCWIN64, created in February 2023). How to open:
  `scipy.io.loadmat`. Each `S<subject>_<level>MVC.mat` holds `MUPulses`, a cell of one vector of
  discharge times (in samples, counted from 1) per motor unit, `PNR`, the pulse-to-noise ratio of
  each unit (dB), `fsamp`, `ref_signal`, the force, and `SIG`, the EMG.
- Sampling rate: **2048 Hz, read** from `fsamp` in each of the ten files (the README gives the same).
- Force: not calibrated. The README gives `ref_signal` in volts, with the gain of the load cell
  needed to convert it to newtons in the manufacturer's documentation; in the ten files its maximum
  is exactly 1.0, so it appears divided by its own maximum. In `S2_30MVC.mat` it falls during the
  contraction (the sign is inverted) and its maximum is at the end of the record. The level of each
  contraction is only in the file name; a comparison in % of the maximal voluntary contraction (MVC)
  scales the force so that the plateau equals the nominal level.
- Subjects, muscle and units: the tibialis anterior of 6 subjects, isometric dorsiflexion at 30% MVC
  (6 files) and 50% MVC (S1, S3, S4 and S6; none of S2 and S5), 39 to 85 units per file (566 in all),
  2 to 6 with a PNR below 28 dB in each (kept by the authors when the train looked right).
- Task, as read from the force: one trapezoidal contraction per file, 37.7 to 42.3 s. At 30% MVC the
  rise lasts 5.8 to 6.8 s (about 5% MVC/s) and the plateau 19.5 to 20.2 s; at 50% MVC, 9.6 to 11.8
  s and 13.8 to 14.6 s. These are the corners of a trapezoid fitted to the force by least squares,
  not values given by the authors.
- Used for: issue #94, the recruitment thresholds and the rate coding of the tibialis anterior in a
  trapezoidal contraction, against ReMoto in the same contraction; issue #158, the shape of the
  surface MUAPs of the tibialis anterior (section 21.3 of MODEL-NOTES), from the 40 files of
  `Individual_64ch_grids` (`S<n>_<level>MVC_AI_grid<g>_edited.mat`, read inside the zip, whose
  hash is below, without extracting them): each holds the monopolar EMG of one grid of 13 by 5
  electrodes (`SIG`), its edited discharges (`MUPulses`), `PNR` and `fsamp` (2048). The raw
  `.otb+` files name the grids `GR04MM1305`, 4 mm between the electrodes. The orientation of the
  grids against the fibres is not in the files; the analysis takes the longer side as along them.
- Reader: `pyremoto.datasets.load_caillet2023` (issue #142), which checks the files against the
  table below; `python/examples/motor_unit_recruitment.py people` measures the people of section 15
  of MODEL-NOTES with it.
- Problems: the force is not calibrated and in one file its sign is inverted; the level is only in
  the file name.

## Files

The files that were read, with their size in bytes, the md5 published by figshare, which matched,
and the sha256 computed after the download. The ten `.mat` files are those of
`Supplementary_data/PROCESSED_256_CHANNELS/Final_datasets_4_64/` inside the zip; their sha256 was
computed after extraction.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `Caillet_et_al_2023_supplementary_data.zip` | 4,329,960,296 | `4ba6e721dd7fc1cb1ebec2d3162670c5` | `aa004fdde2d70626f7bf74ebe200cf25f82401e2abde9c683ef0d7418325e7bb` |
| `S1_30MVC.mat` | 153,150,571 | | `49aafc4fa11e5d5fbc42264a41e63cdece1c16a01f69fce3fcd509f16b9c782b` |
| `S1_50MVC.mat` | 166,622,642 | | `2f48f0dacf7e79d7ef6c2de55682dc9d891e332b473704b7986a4894f0b3933f` |
| `S2_30MVC.mat` | 152,562,515 | | `96b7133634d440a471153a79bbea4a29577a9c652b47f8b03062fb5a8afe5c8c` |
| `S3_30MVC.mat` | 162,299,337 | | `022fbb7e9d8207b63a06f8d23f0b607fcf13689417fd30fbcee4fb3c1c4a244a` |
| `S3_50MVC.mat` | 170,297,888 | | `7ed34d9f7387deaf6bc72816797edd761d37ce06032828e80eeef9cae5289c30` |
| `S4_30MVC.mat` | 151,939,614 | | `3ac48b9684710ef30413caac9bb583c6afdffffa488ee83fcd32e81911deaa6b` |
| `S4_50MVC.mat` | 163,710,374 | | `a494cfabba54c993adab95dd482ed7b257c7b038ac3523a3a4123619b3dcb45d` |
| `S5_30MVC.mat` | 154,364,519 | | `37d62461bb3fc0b6e6e22438dfc28d692e504e7f8b0bc0e9d253663d759648e9` |
| `S6_30MVC.mat` | 155,269,825 | | `fcb12fa349c184233134619823ebf0d15dc531dd91157cd8f7c13ed3bc2ef8ba` |
| `S6_50MVC.mat` | 165,300,843 | | `1918ea9b2f82fef7595775403155b02b83c0d2dbff9f419fa5ed14c85eecea18` |
