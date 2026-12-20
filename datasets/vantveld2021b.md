# van 't Veld et al. 2021b (M1 and M2 stretch reflexes of the plantar flexors)

Record of a public dataset, downloaded on 2026-12-16 for issue #102. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hash of
the file that was read.

- Source: 4TU.ResearchData, item 15281625 (https://data.4tu.nl/articles/_/15281625), DOI
  10.4121/15281625.v1. Article: van 't Veld, van Asseldonk, van der Kooij and Schouten 2021, Journal
  of Neurophysiology 126:1015–1029, "Disentangling acceleration-, velocity- and duration-dependency
  of the short- and medium-latency stretch reflexes in the ankle plantarflexors", DOI
  10.1152/jn.00704.2020. The article itself was not read: the pages of the publisher, of PubMed and of
  the repository of the TU Delft refused automated access.
- Downloaded: 2026-12-16 (the server of 4TU answered with an error 500 for half an hour first).
- Licence checked: CC BY 4.0 on 4TU and in DataCite, and in `!LICENSE_data.md` → CC BY 4.0.
- Files: 1 in the item, `Data.zip` (2.07 GB; 195 entries, 2.20 GB uncompressed); the md5 published
  by 4TU matched. No name in it contains `..` and no path is absolute. The code of the article is in
  another item of 4TU, which was not downloaded.
- Format: the trials and the sessions are MAT v7.3 (HDF5), read with `h5py`; the protocol
  (`Stretch_Characteristics.mat`) is MAT v5. A trial holds `AchData` (the 11 signals of the actuator
  of van 't Veld et al. 2021a, at 2048 Hz), `EMGData` (soleus, tibialis anterior, medial and lateral
  gastrocnemius, a digital channel and a sawtooth, at 2048 Hz), `fbTq` (the torque fed back) and
  `TrialSettings`, with `redCondOrder`, the 49 perturbations of the trial in the order they came
  (duration, maximal velocity and maximal acceleration of the ramp).
- Subjects: 10 adults, 12 trials each of `E11_StretchCharacteristics`, all with perturbations: 49
  ramp-and-hold perturbations in dorsiflexion per trial, 5,880 in all, at a target of −3 N·m (plantar
  flexion; the mean torque of a trial, from the torque at rest, is −3.29 to −4.00 N·m, median
  −3.63, over the 120 trials). The ramps combine a maximal acceleration of 140 or 175 rad/s², a
  maximal velocity of 2, 2.5 or 3 rad/s and a duration of 30 to 75 ms in steps of 5 (49 of the 60
  combinations: the short ones do not reach the high velocities), hold for 0.45 s and come back,
  every 3 to 5 s.
- Channels: as in 2021a. The digital channel of the EMG goes high at the start of each ramp and stays
  high during its acceleration (its width is the maximal velocity over the maximal acceleration),
  49 times per trial, so it gives the start of each perturbation on the clock of the EMG.
- Used for: issue #102, the latency of the M1 reflex and the dependence of the M1 and M2 reflexes of
  the soleus and the gastrocnemii on the acceleration, the velocity and the duration of the ramp,
  against those of ReMoto, the same code on both (`MODEL-NOTES.md`, section 25). Issue #145, the
  same dependence of M1 over its first 10 ms (`MODEL-NOTES.md`, section 25.2). Issue #147, the same
  dependence in ReMoto from the 12 trials of subject 1 (`MODEL-NOTES.md`, section 25). Issue #146,
the M2 of the triceps surae with the group II afferents of ReMoto on (`MODEL-NOTES.md`, section 25.4).
- Reader: `pyremoto.datasets.load_vantveld2021b` (issue #147), which checks `Data.zip` against the
  table below and reads each trial from it, without extracting it, with the start of each ramp on
  the clock of the actuator and on that of the EMG; `python/examples/ankle_perturbations.py`
  measures the people and ReMoto of section 25 with it.
- Problems: the windows of M1 and M2 of the article are not known here (the article was not read);
  those of section 25 are defined from the EMG itself, by a rule given there. No sample of the EMG was
  missing in the 120 trials (the sawtooth always rises by 2).

## Files

The file that was read, with its size in bytes, the md5 published by 4TU.ResearchData, which
matched, and the sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `Data.zip` | 2,066,987,098 | `b91d77b208aa438d3ef02706109f3f52` | `4784753128611d60740d4d03c0d9557f970fc94d70107a6c75104d0dc80a7e50` |
