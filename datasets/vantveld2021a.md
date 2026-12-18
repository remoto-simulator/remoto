# van 't Veld et al. 2021a (intrinsic stiffness and reflex gain of the ankle, position perturbations)

Record of a public dataset, downloaded on 2026-12-16 for issue #102. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hash of
each file that was read.

- Source: 4TU.ResearchData, collection 5281478 (https://data.4tu.nl/collections/_/5281478), DOI
  10.4121/c.5281478; its two items are 13642952 (`Data.zip`) and 13642937 (`Code.zip`). Article:
  van 't Veld, Schouten, van der Kooij and van Asseldonk 2021, Journal of NeuroEngineering and
  Rehabilitation 18:36, "Neurophysiological validation of simultaneous intrinsic and reflexive joint
  impedance estimates", DOI 10.1186/s12984-021-00809-3 (open, PMC7888166).
- Downloaded: 2026-12-16.
- Licence checked: the DataCite record of the collection is empty; the files of the items say CC BY
  4.0 for the data (`!LICENSE_data.md`, the README of both zips) and MIT for the code, apart from
  `shadedErrorBar.m` (LGPL-3.0) → CC BY 4.0 for the data.
- Files: `Data.zip` (3.08 GB; 124 entries, 3.19 GB uncompressed) and `Code.zip` (78 kB; 39
  entries); the md5 of both, the one published by 4TU, matched. No name in them contains `..` and
  no path is absolute. The code was read as text and not run.
- Format: the trials and the sessions are MAT v7.3 (HDF5), read with `h5py`; the protocol
  (`Ludvig_UT_Validation.mat`) and four of the six files of `Code/Processed` are MAT v5, read with
  `scipy.io.loadmat`. A trial holds `OutputData/AchData` (11 signals of the actuator at 2048 Hz:
  time, measured position, velocity and torque, motor torque, the position and velocity of the
  admittance model and four of the limiter), `EMGData` (soleus, tibialis anterior, medial and
  lateral gastrocnemius, a copy of the measured position, "Achilles Sync.", and a sawtooth that
  counts the samples, at 2048 Hz), `Drivefile` (the perturbation), `SysID` (the intrinsic stiffness,
  damping and inertia and the reflex gain that the online algorithm gave at each sample, the end of
  each hold period and its mean torque, stiffness and gain) and `TrialSettings` (`pspTStep` 0.46 s,
  `pspTEdge` 0.04 s, `pertAmplitude` 0.035 rad, `pspFiltFc` 30 Hz, the seed of the perturbation).
- Subjects: 10 adults, each with four trials of the identification (`D01_SepStiffnessIdent`, one
  of them repeated for two subjects), five hold periods of 60 s each, 200 in all: 100 at a mean
  torque of 0 N·m and 100 at −5 N·m (plantar flexion), with the intrinsic stiffness or the reflex
  gain fed back on a screen. Seated, the knee at 150°, the ankle at 90° or 95°.
- Channels: position in rad, velocity in rad/s and torque in N·m, in the convention of the device;
  the code of the group turns the sign of the estimates, so that stiffness and gain are positive.
  The torque is taken from that at rest at the start of the trial (`initialTorque`).
- Used for: issue #102, the intrinsic stiffness and the reflex gain at 0 and −5 N·m against those of
  ReMoto, the same algorithm on both (`MODEL-NOTES.md`, section 25); the measured position of one
  hold period is the perturbation of the public scenario `ankle-position-perturbations`. Issue #145,
  the reflex gain of ReMoto with the Ia→motoneuron synapses scaled, against the same people
  (`MODEL-NOTES.md`, section 25.2). Issue #147, the dependence of the intrinsic stiffness of ReMoto
  on the spacing of the points of that position, with the position of the people resampled at the
  same spacings, and the reflex EMG of the soleus and the gastrocnemii after each perturbation into
  dorsiflexion against that of ReMoto (`MODEL-NOTES.md`, section 25).
- Reader: `pyremoto.datasets.load_vantveld2021a` (issue #147), which checks `Data.zip` against the
  table below and reads each trial from it, without extracting it; with `emg=True` it brings the EMG
  to the clock of the actuator by a port of the synchronisation of the code of the group
  (`synchronizePosEMG.m`). `python/examples/ankle_perturbations.py` measures the people and ReMoto
  of section 25 with it.
- Problems: the EMG has its own clock, 1,017 to 1,334 samples shorter than that of the actuator,
  which the code of the group aligns by the copy of the position (the reader does the same); no
  sample of the EMG was missing in the 41 trials. The measured position is stored in steps of 1
  µrad. The per-period values of the article (`Code/Processed/data0Nm.mat` and `data5Nm.mat`) are
  the mean of the online estimates over the 60 s of each period; the stiffness and the gain of a
  period also move with what the subject did, since the task was to change them.

## Files

The files that were read, with their size in bytes, the md5 published by 4TU.ResearchData,
which matched, and the sha256 computed after the download; the folder is the number of the item.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `13642952/Data.zip` | 3,080,239,743 | `304cb29d21645b597938888db80abef4` | `e7bd27ce88a10168849222f0149d6e3318ade714e0dcd93fceb698ffa68a64bb` |
| `13642937/Code.zip` | 77,755 | `d9e11c0b8f7576737db710964e319362` | `54146cae0e33f46caea2ee944447d7bfe04a6b1c55ed77b58e9fc120618fc453` |
