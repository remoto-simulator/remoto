# Krenn, Gordineer and Stokic 2026

Record of a public dataset, inspected on 2026-12-14 for issue #115. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: doi 10.6084/m9.figshare.31946604.
- Downloaded: 2026-12-14.
- Licence checked: null in the figshare API / CC BY 4.0 in DataCite → CC BY 4.0.
- Files: 1 (`SourceData_SoleusEMG_PNS_TSS.csv`), 178 MB; the md5 published by figshare matched; its
  sha256 is below.
- Format: a long CSV with `,` and a decimal point, one row per sample (4,318,272 rows). The columns
  are `ParticipantID`, `StimType`, `PulseDuration_us`, `StimIntensity_mA`, `RealTime_s`,
  `ResponseNumber`, `Time_ms` and `EMG_Soleus_uV`. How to open: `pandas.read_csv`, then group by
  participant, type, width and response.
- Subjects: 12 (`ID01` to `ID12`). Two kinds of stimulus: PNS (peripheral nerve, 720 responses per
  width) and TSS (transcutaneous spinal stimulation, 504 per width). There are 9,792 responses, 336
  to 480 per participant and type.
- Channels: the EMG of the soleus in µV, at 4 kHz (a step of 0.25 ms in every response), in a window
  from −10 to 100 ms around the stimulus.
- Pulse widths: 50, 100, 200, 300, 500, 700, 1000 and 2000 µs, for both types. The intensity falls
  with the width: PNS from 30–500 mA at 50 µs to 1–90 mA at 2000 µs; TSS from 130–750 mA at 50 µs to
  10–145 mA at 2000 µs.
- Force or torque: none.
- Used for: issue #98, recruitment curves of the H and M waves and of the posterior roots by pulse
  width. The strength-duration curves of the M wave and the H reflex, against those of the
  simulator, are in MODEL-NOTES, section 14 (only the responses to the stimulus of the tibial
  nerve). Those of the posterior root reflexes (the responses to TSS), against the stimulus of the
  posterior roots in the simulator, are in section 14.4 (issue #110).
- Reader: `pyremoto.datasets.load_krenn2026` (issue #142), which checks the files against the table
  below; `python/examples/h_reflex_pulse_width.py people` measures the people of sections 14 and
  14.2 of MODEL-NOTES with it.
- Problems: the EMG goes from −24,182 to 8,670 µV, probably with a stimulus artefact at the start;
  check the window before measuring amplitudes. The file does not say which response is M, H or
  posterior root: that comes from the latency.

## Files

The files that were read, with their size in bytes, the md5 published by figshare, which matched,
and the sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `SourceData_SoleusEMG_PNS_TSS.csv` | 186,427,834 | `2245da2874769bbf007740f87051efe0` | `16cfabd34ae0444cf7caaeace8351caae47f88cd2365186f86af993c109bd7dc` |
