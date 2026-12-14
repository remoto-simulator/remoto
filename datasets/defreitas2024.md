# de Freitas and Kohn 2024, PLOS ONE

Record of a public dataset, inspected on 2026-12-14 for issue #115. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: doi 10.17605/OSF.IO/MXTQG.
- Downloaded: 2026-12-14: only `EMG_data.zip`; `Processing Codes.zip` was not downloaded.
- Licence checked: CC BY 4.0 on OSF / CC BY 4.0 in DataCite → CC BY 4.0.
- Files: 1 zip, 1.04 GB; the md5 published by OSF matched; its sha256 is below. The zip holds 534
  `.mat` files and a `README.txt`, also 1.04 GB uncompressed; no name in it contains `..` and no
  path is absolute. It was read without being extracted.
- Format: MAT v5 (MATLAB 5.0, Windows). How to open: `scipy.io.loadmat`.
  - Interference pattern
    (`surface_interference_pattern_EMG/<participant>/<muscle>/<level>/<muscle>_<level>.mat`, 240
    files): `W_<muscle>` (600,001 samples, 30 s), `G_<muscle>` and `sFreq` = 20,000 Hz in all of
    them.
  - MUAPs (`surface_MUAPs/<participant>/<muscle>/MUAP_<muscle>_<n>.mat`, 294 files): `MUAPc` (1,501
    samples, 75 ms) and `sFreq` = 20,000.
- Subjects: 20. Task: isometric contractions at constant force at 5, 10 and 20% MVC, for the 4
  muscles (20 × 4 × 3 = 240), and weak contractions for the MUAPs. The MUAPs cover 2 muscles per
  participant, 2 to 23 MUAPs per muscle.
- Channels: surface EMG of the soleus (SO), the medial gastrocnemius (MG), the lateral gastrocnemius
  (LG) and the tibialis anterior (TA). Filter from 20 Hz to 1 kHz, with zero-phase notches from 60
  to 900 Hz at the odd multiples of 60.
  - The README says `1/G` is the gain of the acquisition; `G` goes from 5e-6 to 5e-4 across the
    files.
  - The unit of `W` is not declared.
- Force or torque: none. No `.mat` in the zip has a variable of force or torque; only `W`, `G` and
  `sFreq`, or `MUAPc` and `sFreq`.
- Used for: issue #97, the spectrum and amplitude of the surface EMG of the triceps surae and the TA
  at 5, 10 and 20% MVC, and the shape of the surface MUAPs. The force is known only through the
  nominal level.
- Problems: the force is not in the published data, as issue #97 suspected; the unit of `W` is not
  declared; the README calls a section "Singla processing".

## Files

The files that were read, with their size in bytes, the md5 published by OSF, which matched, and the
sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `EMG_data.zip` | 1,112,830,590 | `cf6480e5b4491813255403ea9d3434a1` | `8bd6b96392fb9cabfaf3df5dc6b2f51ebbafffb07e7adce94aca2b4ed81acd4f` |
