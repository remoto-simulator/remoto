# Zicher, McGeady, Farina, Murks and Divjak 2025 (EEG and HD-EMG of the tibialis anterior, isometric dorsiflexion)

Record of a public dataset, downloaded and read on 2026-12-16 for issue #101 (section 26 of
`MODEL-NOTES.md`). None of its files is in this repository: they are downloaded from the source
below, and the table at the end gives the hashes of the files that were read.

- Source: https://dk.um.si/IzpisGradiva.php?lang=eng&id=96397 (Digital library of the University of
  Maribor, DKUM; handle 20.500.12556/DKUM-96397, version 1.0.0, dated 2025-12-28; no DOI).
- Downloaded: 2026-12-16, all 12 files (9,158,429,682 bytes). The repository serves each file only
  after its page of terms of use is accepted (academic use, the source cited); they were accepted to
  download them.
- Licence checked: CC BY 4.0 in `metadata.xml` and in `README.txt` (whose link points to the page of
  CC0, the licence of the metadata).
- Files: 12, 9,158,429,682 bytes; the md5 published by the repository matched on all 12; their
  sha256 are below.
- Format: `README.txt` and `README.pdf`, `metadata.xml` (Dublin Core), two figures and `S1.zip` to
  `S7.zip`, each with a folder of 8 MAT files (version 5, about 180 MB each; `scipy.io.loadmat` reads
  them, except the MATLAB string objects `emgMode`, `emgElectrode` and `eegTriggerSignalValue`).
- Subjects: 7 men aged 21 to 38, the right tibialis anterior, sitting, the knee at 75° and the foot on
  a pedal at 30° of plantar flexion. Two MVCs of dorsiflexion, then two series of four trapezoids at
  15, 20, 25 and 30% MVC (10 s up, 60 s held, 10 s down, 60 s of rest between them), with the target
  and the force on a screen. One file per trapezoid: `S<n>/<level>_<repetition>.mat`.
- Channels:
  - HD-EMG (`emg`): a cell array of 26 × 10, four grids of 13 × 5 electrodes (4 mm apart; in each the
    corner cell is empty), 256 monopolar channels at 2048 Hz (`fSampEMG`), about 102 s per file;
  - the force (`emgRefAux`), in volts according to the README, sampled with the EMG;
  - EEG (`eeg`): 31 channels of the 10–20 system at 1 kHz (`fSampEEG`), in µV, referenced to FCz,
    about 130 s per file, with the labels in `eegChannelLabels`;
  - the trigger of synchronization: `emgRefTriggerSignal` in the EMG (17 pulses about 5 s apart in
    S1/20_1) and `eegTriggerSignalSample` in the EEG (a pair of samples per pulse).
- Force or torque: the force of a transducer on the pedal, with no value of the MVC in the files; the
  level is the target of the file.
- Used for: issue #101 (section 26 of `MODEL-NOTES.md`): the motor units decomposed here from the
  HD-EMG, the coherence between the EEG and their cumulative spike train, that between two groups of
  them, and the variability of the force on the plateaus
  (`python/examples/corticomuscular_coherence.py`).
- Problems:
  - the dataset has no decomposed motor units: the trains used in issue #101 are the decomposition of
    that script, not the authors';
  - `README.txt` says the EMG was band-pass filtered from 20 to 500 Hz; the files say 10 and 500 Hz
    (`emgHPF`, `emgLPF`);
  - the list of files of the README names `30_1.mat` twice; the zips hold `30_1.mat` and `30_2.mat`;
  - the EEG starts before the EMG (5.9 s before in S1/20_1) and the two clocks are not given in
    common: the times come from the trigger, through a straight line between the pulses of the two
    systems (their clocks differ by a fraction of a percent: 0.19 s over 75 s in S3/15_2);
  - in four files the trigger of the EEG does not pair with that of the EMG: S3/20_1 and S3/20_2, and
    S4/30_1 and S4/30_2. In each pair, the EEG of one file has the number of pulses (13 or 14) and the
    intervals between them (5 to 7 s, within 0.3%) of the EMG of the other, so the EEG of the two
    contractions seems to be swapped between the files; the script of issue #101 pairs each EMG with
    the EEG whose trigger matches. In the other 52 files the two systems have the same number of
    pulses (6 to 18), and every pulse pairs.

## Files

The files that were read, with their size in bytes, the md5 published by the repository, which
matched, and the sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `README.pdf` | 340,297 | `c3222732424d01cd51c4d9770114d12d` | `f4c6c69dbdaad6125684f0b7ed53d223e7aec41488eec12e00780cb12d5357aa` |
| `README.txt` | 14,338 | `4a554cce86329021bad780243121e7ca` | `1a37cd0d5bbbb1e921a3824135e70c86d23581c0375befee5ca8f3a9af78a29c` |
| `S1.zip` | 1,466,413,832 | `da35eb11e90db2d6274c40586250ecd1` | `70e9729ee846c6caa15be95f7428583cc87da191dc00a6861aa452678b2e026a` |
| `S2.zip` | 1,297,673,739 | `dedf75c68cca798405d80a90da53fe6f` | `4bb30425fbe4fa009c1e930194b78e41975cf2384606c278a51ba73f465e1c02` |
| `S3.zip` | 1,278,894,301 | `d1cd8d6771cf7ce66a57bfcbcd9af8df` | `d362939ef460c488bfb3fb2153b22f7966264ec67c4ddcddad6447b8a6e1c12d` |
| `S4.zip` | 1,249,291,811 | `6ce754d815566c8a0645bd6faa320a75` | `a1a7abedf670d22e271b155345293995fc2578da358b89519fdbd0c5e394f0ae` |
| `S5.zip` | 1,303,888,752 | `49f6ca3b014b59caa2e2c1dc4038517c` | `49edf9cac342f797e3b8dc872dda51652a43a74f2cd4b21f7179bbbf69c79792` |
| `S6.zip` | 1,223,857,444 | `e58582e5a79b38185d46db102aded07b` | `801f3c3d54ec9894e3688f7389762007d8e535db977c311a811943ddd2f70457` |
| `S7.zip` | 1,337,749,039 | `e0687b1ff3979aa7935b8b8c9d85059c` | `bb46ad8d123117794e32e8b0a91da369984324530011848602f0c6e866de437e` |
| `figure1_protocol_steps.png` | 221,891 | `8aca36a3761d143c97eabce21101e1d0` | `bfb0cc15a1bcdc148c892df9c0b2921f4b01d6843536a553de3a9fb801654f6f` |
| `figure2_mat_file_content.png` | 80,294 | `2b57a5f20f9e77afabdbe53971c8c6c1` | `7bd7012827b6a3c8945337a1e6ed7c5e6b27e6a443ad60fc32da2be87c9001cb` |
| `metadata.xml` | 3,944 | `365282bbc8cc685dad2438c696d3679e` | `0cb0c6a333f557bfba2c5c4b653fd423c23a55839281e127a64447174df6b252` |
