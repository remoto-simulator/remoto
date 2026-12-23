# Takahashi et al. 2024 (quiet standing)

Record of a public dataset, inspected on 2026-12-14 for issue #115. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

**Not redistributed.** The source declares no licence. No file of this dataset is redistributed in
this repository, and its data serve only for comparison.

- Source: https://osf.io/sqruz/ (an OSF project; no DOI recorded). Article: doi
  10.1371/journal.pone.0297540, as cited in issue #102.
- Downloaded: 2026-12-14.
- Licence checked: none on OSF / no DOI → no licence: for comparison only.
- Files: 1 (`Variables.zip`), 27 KB; the md5 published by OSF matched; its sha256 is below.
- Format: a zip with 9 MAT v5 files (MATLAB 5.0, macOS, September 2023), each with a 1×1 struct
  whose fields are scalars per subject and condition (`<variable>_<subject>_<condition>`); the zip
  also holds a `.DS_Store` and a `__MACOSX` folder. How to open: `scipy.io.loadmat`.
- Subjects: 22, each in 6 conditions (fields `_1_1` to `_22_6`).
- Channels: derived variables only. EMG: the iEMG of SOL and TA, the TA/SOL ratio and a
  co-activation index. COP: SD, ellipse, mean frequency and mean velocity, AP and ML. Also the heart
  rate and the SAM scales (arousal and valence). There is no raw EMG and no COP signal.
- Force or torque: none.
- Used for: nothing yet. Downloaded for issue #102 (the orders of magnitude of the co-activation and of the
  postural sway); no comparison with ReMoto was made (`MODEL-NOTES.md`, sections 25 and 42.1).
- Problems: issue #102 expected EMG of SOL and TA at 1 kHz; the OSF project holds only the final
  variables. The raw data, if they exist, are elsewhere. No file describes the 6 conditions.

## Files

The files that were read, with their size in bytes, the md5 published by OSF, which matched, and the
sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `Variables.zip` | 28,007 | `a1b9ea91e7ced97e3a25f11e78359432` | `01935e8e81d0c6c532ce45b18c8041e527459869f640b3778ec0a580b8883675` |
