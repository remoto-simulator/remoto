# OSF 3maut, 2026 (ΔF in young, old and very old adults)

Record of a public dataset, inspected on 2026-12-14 for issue #115. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: https://osf.io/3maut/ (an OSF project; no DOI recorded).
- Downloaded: 2026-12-14. Only `database.csv`, `README.txt` and `R-code_PICs_aging.R`; the 79 edited
  files (4.9 GB) were not downloaded.
- Licence checked: CC BY 4.0 on OSF / no DataCite record → CC BY 4.0.
- Files: 3, 324 KB; the md5 published by OSF matched on all 3; their sha256 are below.
- Format: CSV with `;` and a decimal point, UTF-8. How to open: `csv.DictReader(f, delimiter=';')`
  or `pandas.read_csv(f, sep=';')`.
- Subjects: 79 (P1 to P79, with no gaps in the numbering): 29 young (Y), 26 old (O) and 24 very old
  (VO); 37 women and 42 men. Task: isometric triangular dorsiflexion ramps up to 20% of the maximal
  torque.
- Channels: the tibialis anterior only, by surface HD-EMG. The CSV holds variables per motor unit,
  not signals: 2,325 units, 6 to 63 per participant (median 26). The columns per unit are `force_rt`
  and `force_drt` (%MVT), `dr_rt`, `dr_drt` and `max_dr` (pps), `rate_modulation`, `muap` (mV),
  `delta_f` (pps), `delta_fnorm` (%), `brace_height`, `acceleration` and `attenuation`. The columns
  per participant (age, mass, maximal torque in N·m, functional tests) repeat on every row.
- Force or torque: only the maximal dorsiflexion torque of each participant (`mvf_ta`, N·m, 14 to
  58) and the thresholds in %MVT; there is no torque signal.
- Used for: issue #96, ΔF and discharge rates of the TA by age group (694 units with `delta_f`, from
  73 participants).
- Reader: `pyremoto.datasets.load_osf_3maut` (issue #142), which checks the files against the table
  below; `python/examples/persistent_inward_currents.py people` measures the people of section 17 of
  MODEL-NOTES with it.
- Problems: the preprint reports 89 participants and the CSV has 79, the same number as the edited
  files. The 10 missing are not in `database.csv`. The muscle is the TA; the soleus does not appear.

## Files

The files that were read, with their size in bytes, the md5 published by OSF, which matched, and the
sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `database.csv` | 319,680 | `17774fd65c5ccfedd7726863ad8439a1` | `e4f37ef7413cd7d06ed2a186da834c1f8849f2e416672c03654871818672081b` |
| `R-code_PICs_aging.R` | 9,286 | `c2d7e0c17fae7370c947b6e9f599781e` | `4ec8bb10fd83896bf86c11f4755ef53829b20cd85758f4e31632b09bdcbc1540` |
| `README.txt` | 3,188 | `55afa0adb2e824746b29b23cc8eb5025` | `c8bbeb35e3a32c827a85a401ad15d44eb5663d4d45a079eb46119b3a0d008726` |
