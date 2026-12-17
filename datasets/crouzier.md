# Crouzier et al. (summary spreadsheets of the triceps surae)

Record of a public dataset, inspected on 2026-12-14 for issue #115. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: Zenodo, record 5003879 (https://zenodo.org/records/5003879).
- Downloaded: 2026-12-14.
- Licence checked: cc-zero on Zenodo / CC0 1.0 in DataCite → CC0.
- Files: 10, 111 KB; the md5 published by Zenodo matched on all 10; their sha256 are below.
- Format: 5 xlsx spreadsheets, one sheet each, with the notes on the columns below the data. The 5
  `README_for_Dryad_*.rtf` are the same file (same md5) and describe the 5 spreadsheets. How to
  open: `openpyxl` or `pandas.read_excel`; the data rows are those with a numeric `Subject #` (1 to
  20).
- Subjects: 20 (10 women and 10 men, 18 to 39 years old, all tested on the right leg). Task: an
  isometric plantar flexion plateau at 20% MVC and a ramp from 10 to 70% MVC.
- Channels: GM, GL and SOL; summary values per subject only. The RMS of the EMG is normalised to
  that of the MVC (% max), at 20% in the plateau and every 10% during the ramp. The reliability
  between two sessions comes as ICC and %SEM. The architecture, from MRI and ultrasound, gives the
  volume (mm³), fascicle length (cm), pennation angle (°) and PCSA (cm²), measured at 0° of plantar
  flexion.
- Force or torque: the maximal plantar flexion torque of each subject (N·m, 70 to 169), the best of
  3 MVCs at 0°; there is no torque signal.
- Used for: issue #100, as a reference range for the division of activation among GM, GL and SOL and
  for the PCSA.
- Reader: `pyremoto.datasets.load_crouzier` (issue #142), which checks the files against the table
  below; `python/examples/ankle_torque.py people` measures the people of section 23 of MODEL-NOTES
  with it.
- Problems: the files are named `Dryad_*` and are on Zenodo. `Date of inclusion` comes as an Excel
  serial number (42644 = October 2016).

## Files

The files that were read, with their size in bytes, the md5 published by Zenodo, which matched, and
the sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `Dryad_Demographics.xlsx` | 10,600 | `0379957608201751bfb01b2b6f3be72a` | `e4523050a218d989658cbf718cce321e551bdc949d2eea85d959ee1a46f70aba` |
| `Dryad_EMG_Reliability.xlsx` | 13,692 | `5c40ad87397ba64152ecc0556dcf3213` | `866b3426712a0e5ae6a99956b61db640f9e67fa8c10be857d98ad0e0ae70ec2e` |
| `Dryad_Muscle_Activation.xlsx` | 18,360 | `9a866dda5f05a0633a0532352a32c6f5` | `26b974637a4f11a20c955bd8f884ea9c73eb2f4aedf6f82f8b0f8a8928afc230` |
| `Dryad_Muscle_Architecture.xlsx` | 17,165 | `1a807f5ab02a005266e5cc977b553da1` | `97cf5e795f687709b97be34358b0a548c61798baae9e836efdb3a0c0ad0e262b` |
| `Dryad_Torque.xlsx` | 9,936 | `e77aec487d1141902c5024957e05110e` | `9d5765cb4918ca420cfa9041b2515918397b023221c5509afe13b0953305bed8` |
| `README_for_Dryad_Demographics.rtf` | 8,771 | `5dbf39e8539f30099b8e1cb89145172d` | `335b721583eda9f58aa645a54c1ea5321ce3ad5909c19e5a16d82f608b2e0714` |
| `README_for_Dryad_EMG_Reliability.rtf` | 8,771 | `5dbf39e8539f30099b8e1cb89145172d` | `335b721583eda9f58aa645a54c1ea5321ce3ad5909c19e5a16d82f608b2e0714` |
| `README_for_Dryad_Muscle_Activation.rtf` | 8,771 | `5dbf39e8539f30099b8e1cb89145172d` | `335b721583eda9f58aa645a54c1ea5321ce3ad5909c19e5a16d82f608b2e0714` |
| `README_for_Dryad_Muscle_Architecture.rtf` | 8,771 | `5dbf39e8539f30099b8e1cb89145172d` | `335b721583eda9f58aa645a54c1ea5321ce3ad5909c19e5a16d82f608b2e0714` |
| `README_for_Dryad_Torque.rtf` | 8,771 | `5dbf39e8539f30099b8e1cb89145172d` | `335b721583eda9f58aa645a54c1ea5321ce3ad5909c19e5a16d82f608b2e0714` |
