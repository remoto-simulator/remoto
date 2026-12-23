# Jakubowski et al. 2024 (torque and stiffness of the ankle, young and older adults)

Record of a public dataset, inspected on 2026-12-23 for issue #205. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: doi 10.5061/dryad.k98sf7mfx (Dryad), from its copy in Zenodo (https://zenodo.org/records/11401231).
  Article: Jakubowski, Ludvig, Lee and Perreault, *Aging Does Not Alter Ankle, Muscle, and Tendon Stiffness at
  Low Loads Relevant to Stance*, 2024 (https://pmc.ncbi.nlm.nih.gov/articles/PMC11647747/).
- Downloaded: 2026-12-23, the two files of the record.
- Licence checked: CC0, in Zenodo.
- Files: 2, 144 KB; the md5 of each matched the one of Zenodo.
- Format: xlsx, two sheets (`Data` and `Subject information`), and a text (md). How to open: `openpyxl` or
  `pandas.read_excel`; the name of the column of the soleus starts with a space.
- Subjects: 34, of whom 17 young (9 women, 8 men; 18 to 35 years) and 17 older (9 women, 8 men; more than 60
  years). The numbers of the people go from 1 to 48, with gaps.
- Task: the knee at 15° of flexion and the ankle at 90°; pseudo-random perturbations of 10° during an
  isometric contraction of plantar flexion held from 0 to 30% of the maximum.
- Channels: `Data` has one line per trial, 17 to 27 for each person: torque (N·m and % MVC), force, stiffness
  of the ankle, of the muscle and of the tendon, and the activation of the TA, LG, MG and soleus (% MVC).
  `Subject information` has the age group, the sex and the maximal torque of each person.
- Values computed here from the file: mean ± SD between the people, and the quartiles.

  | group | people | maximal torque, N·m | first quartile | median | third quartile |
  |---|---:|---:|---:|---:|---:|
  | young | 17 | 81.6 ± 32.0 | 57.8 | 66.1 | 98.9 |
  | older | 17 | 52.3 ± 22.0 | 40.1 | 42.8 | 68.2 |

  Stiffness of the ankle of the young, N·m/rad. At rest, it is the mean of the trials of each person below
  1 N·m. At the other torques, it is a parabola fitted to the trials of each person, read only inside the
  range of that person.

  | torque, N·m | people | mean ± SD | first quartile | median | third quartile |
  |---:|---:|---:|---:|---:|---:|
  | about 0 | 15 | 22.1 ± 6.4 | 18.9 | 20.9 | 25.7 |
  | 5 | 17 | 60.9 ± 8.1 | 54.8 | 58.7 | 64.1 |
  | 10 | 17 | 89.2 ± 9.1 | 82.5 | 86.6 | 89.8 |
  | 15 | 15 | 112.5 ± 11.6 | 106.1 | 108.4 | 116.9 |
  | 20 | 8 | 135.0 ± 17.5 | 122.9 | 127.5 | 149.7 |

- Used for: nothing yet. Collected for the calibration of the stiffness (issue #188) and of the maximal torque
  (issue #200), so it is not for the gate of section 42 of the model notes.
- Problems:
  - The stiffness is the mean gain from 1 to 3 Hz, so the intrinsic part and the reflex are together.
  - At 20 N·m only the 8 strongest people are left: the spread there is not that of the group.
  - The maximal torque is low for young adults, and the activation was not measured.

## Files

The files that were read, with their size in bytes, the md5 published by Zenodo, which matched, and the
sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `Data.xlsx` | 143,130 | `c8182cf80d0069a9038e72d34d2e9e11` | `5b1aa9c709a140d1834245bc4f7ca82d56e890beb85be8b3795447a84974e074` |
| `README.md` | 702 | `47cb8a5f1ae2bc98fa5c7e963e2aacc1` | `275b8d8d112ee5701a00aef15c51e28710d0f14f04d8226cc9964c72176c2180` |
