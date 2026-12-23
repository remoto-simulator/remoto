# Lacourpaille, Nordez and Hug 2017 (torque of plantar flexion against the ankle angle)

Record of a public dataset, inspected on 2026-12-23 for issue #205. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: doi 10.5061/dryad.6ch89 (Dryad), from its copy in Zenodo (https://zenodo.org/records/5010807).
  Article: Lacourpaille, Nordez and Hug, *The nervous system does not compensate for an acute change in the
  balance of passive force between synergist muscles*, J Exp Biol 220:3455-3463, 2017, doi 10.1242/jeb.163303
  (https://hal.science/hal-03347462).
- Downloaded: 2026-12-23, three files. The record has more, not downloaded: the EMG and the shear modulus.
- Licence checked: CC0, in Zenodo.
- Files: 3, 96 KB; the md5 of each matched the one of Zenodo.
- Format: xlsx, one sheet each, and a text (rtf). How to open: `openpyxl` or `pandas.read_excel`; the last
  rows of each sheet are notes, not data.
- Subjects: 24 (12 men and 12 women), 23.8 ± 4.0 years. The age, sex, mass, height and tested leg of each
  one are in the file.
- Task: prone, the hip and the knee straight; two isometric maximal contractions of plantar flexion of 3 s
  at 30° of plantar flexion, at 0° and at 25° of dorsiflexion.
- Channels: the maximal torque of each person at each angle, in N·m. By the article, it is the largest mean
  of 300 ms **minus the passive torque**.
- Values computed here from the file, by sex: mean ± SD between the people, and the quartiles.

  | sex | ankle | people | mean ± SD, N·m | first quartile | median | third quartile |
  |---|---|---:|---:|---:|---:|---:|
  | men | 30° of plantar flexion | 12 | 58.7 ± 10.8 | 50.4 | 57.5 | 69.1 |
  | men | 0° | 12 | 150.2 ± 29.5 | 136.1 | 161.6 | 170.7 |
  | men | 25° of dorsiflexion | 12 | 204.6 ± 60.4 | 168.6 | 200.8 | 251.6 |
  | women | 30° of plantar flexion | 12 | 36.3 ± 13.3 | 26.6 | 31.8 | 41.6 |
  | women | 0° | 12 | 68.6 ± 24.0 | 54.3 | 60.9 | 80.1 |
  | women | 25° of dorsiflexion | 12 | 79.8 ± 25.5 | 66.0 | 76.5 | 81.4 |

  The torque of each person over their own at 0°: 40.0 ± 8.1% at 30° of plantar flexion and 134.6 ± 25.9%
  at 25° of dorsiflexion in the men, 55.0 ± 17.3% and 121.1 ± 32.5% in the women. The two sexes together
  give 47.5 ± 16.5, 109.4 ± 49.3 and 142.2 ± 78.2 N·m, the values of Table 1 of the article.
- Used for: nothing yet. Collected for the calibration of the torque against the angle (issue #200), so it
  is not for the gate of section 42 of the model notes.
- Problems:
  - The voluntary activation was not measured, so a part of the change with the angle may be neural.
  - The two sexes differ by a factor of two: use the ratios of each person, or one sex.
  - Three angles only, and the torque is of all the plantar flexors.

## Files

The files that were read, with their size in bytes, the md5 published by Zenodo, which matched, and the
sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `Dryad_Torque.xlsx` | 39,563 | `01f1a31cbe548b03c2cee600f5e4a181` | `1d4c2a740ca9908dc6a7158cbdf3634645fe07f1b64d18367101d094cf060ae1` |
| `Dryad_Demographics.xlsx` | 41,262 | `1ae421b16588a024d31c02cf3891c24a` | `c050ffe17eb2d3d4125d1a3ac72e6737d6f4ed0193eb2d305e9836336937675e` |
| `README_for_Dryad_Torque.rtf` | 15,227 | `75e492d81e64e692e4c1f323731e824e` | `5385a4c46da0ae69c595ead9433d002402348aebc1ae088804c288469edb476d` |
