# de Freitas and Kohn 2024, PLOS ONE

Record of a public dataset, inspected on 2026-12-14 for issue #115. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: doi 10.17605/OSF.IO/MXTQG.
- Downloaded: 2026-12-14: `EMG_data.zip`; 2026-12-16, for issue #97: `Processing Codes.zip`, the
  MATLAB code of the authors, read as text and never run.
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
  - The unit of `W` is not declared. Its values are those of volts at the electrode: `W` divided by `G` is 0.2 to 0.4 V, the range of a
    converter, and the RMS of the soleus at 5% MVC is 3 to 27 µV (issue #217). The MUAPs, 4 to 205 µV peak to peak, are on the same scale.
- Force or torque: none. No `.mat` in the zip has a variable of force or torque; only `W`, `G` and
  `sFreq`, or `MUAPc` and `sFreq`.
- Used for: issue #97, the spectrum and amplitude of the surface EMG of the triceps surae and the TA
  at 5, 10 and 20% MVC, and the shape of the surface MUAPs. The force is known only through the
  nominal level. `python/examples/ankle_emg_spectrum.py` replicates the measures in ReMoto, and
  section 21 of `MODEL-NOTES.md` compares them. Issue #217, the amplitude of the surface MUAPs and the RMS of the EMG of
  the triceps surae: `python/examples/muap_amplitude.py` and section 21.6.
- The processing of the paper, from the code of the authors (`MDF/calc_MDF.m`): one periodogram of
  the whole recording with a symmetric Hamming window, without removing the mean, and the median
  frequency by `medfreq` of MATLAB between 20 and 1000 Hz; the MUAPs are spike-triggered averages
  from 30 ms before to 45 ms after each discharge, their mean over the first 100 samples removed.
  In pyremoto: `emg_periodogram` and `median_frequency((20, 1000), centred=True)`. The order of the
  band-pass and the quality of the notches are in neither the paper nor the code.
- Reader: `pyremoto.datasets.load_defreitas2024` (issue #142), which checks the files against the
  table below; `python/examples/ankle_emg_spectrum.py people` measures the people of section 21 of
  MODEL-NOTES with it.
- Problems: the force is not in the published data, as issue #97 suspected; the unit of `W` is not
  declared; the README calls a section "Singla processing". Four standard deviations of the paper are
  not those of the data: the median frequency of the EMG of the MG at 10% (20.428 Hz in the data,
  20.248 printed) and that of the MUAPs of the SO, the MG and the LG (45.6, 43.0 and 50.8 Hz in the
  data; 4.534, 17.592 and 6.121 printed, the 17.592 being that of the TA).

## Files

The files that were read, with their size in bytes, the md5 published by OSF, which matched, and the
sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `EMG_data.zip` | 1,112,830,590 | `cf6480e5b4491813255403ea9d3434a1` | `8bd6b96392fb9cabfaf3df5dc6b2f51ebbafffb07e7adce94aca2b4ed81acd4f` |
| `Processing Codes.zip` | 21,841,967 | `d554994d0f20a86f7f89916f99b881a5` | `a48d0ebcaf64a1f376c1674c69c9f1585ee070cdb19d7c0c0cb027608d57ef7d` |
