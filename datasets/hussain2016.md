# Hussain and Frey-Law 2016 (torque of the ankle against the angle and the velocity)

Record of a public dataset, inspected on 2026-12-23 for issue #205. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: the supplementary files of Hussain and Frey-Law, *3D strength surfaces for ankle plantar- and
  dorsi-flexion in healthy adults: an isometric and isokinetic dynamometry study*, J Foot Ankle Res 9:43, 2016,
  doi 10.1186/s13047-016-0174-1 (https://pmc.ncbi.nlm.nih.gov/articles/PMC5105238/). They have no DOI of
  their own.
- Downloaded: 2026-12-23, from the open-data copy of PubMed Central (`PMC5105238.1`).
- Licence checked: CC BY 4.0, stated in the article.
- Files: 2, 90 KB; the md5 of each matched the one the server of PubMed Central gives (its ETag).
- Format: doc (Word 97), one table each: `MOESM1` is Table S1, plantar flexion, and `MOESM2` is Table S2,
  dorsiflexion. How to open: any word processor.
- Subjects: 53 (26 men of 27.1 ± 6.6 years and 27 women of 29.5 ± 9.0 years).
- Task: seated, the hip at about 80° and the knee at about 60° of flexion. Maximal contractions, isometric
  and then isokinetic at 30, 60, 90, 120 and 180°/s, with the ankle from 10° of dorsiflexion to 30° of plantar
  flexion.
- Channels: only the means and the SD between the people, by sex, for 6 velocities and 5 angles; nothing per
  person. The passive torque of each angle was removed.
- Values: the maximal torque in N·m, mean (SD between the people). The two rows below are the static ones;
  the other velocities are in the files.

  | direction | sex | 10° of dorsiflexion | 0° | 10° | 20° | 30° of plantar flexion |
  |---|---|---:|---:|---:|---:|---:|
  | plantar flexion | men | 77.8 (25.4) | 73.2 (15.3) | 67.4 (21.7) | 50.7 (17.7) | 32.3 (14.7) |
  | plantar flexion | women | 52.7 (18.5) | 50.4 (15.9) | 46.2 (18.1) | 38.1 (17.9) | 29.2 (9.8) |
  | dorsiflexion | men | 32.9 (12.9) | 40.5 (11.8) | 46.9 (7.1) | 45.8 (8.1) | 40.9 (11.5) |
  | dorsiflexion | women | 22.1 (7.0) | 25.8 (7.0) | 28.1 (7.5) | 27.2 (7.7) | 25.4 (5.4) |

- Used for: nothing yet. Collected for the calibration of the torque against the angle and the velocity
  (issue #200), so it is not for the gate of section 42 of the model notes.
- Problems:
  - The authors suspect the static plantar flexion at 10° of dorsiflexion and at 0°, and also fit their
    surface without it.
  - The missing points of a person were filled with a surface fitted to that person, and a cell with more than
    half of them missing was left out. The number of people of each cell is not given.
  - The activation was not measured, and the torque of plantar flexion is low, with the knee flexed.

## Files

The files that were read, with their size in bytes, the md5, which matched that of the server, and the
sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `13047_2016_174_MOESM1_ESM.doc` | 45,056 | `0051ee0ea765c38323086b4bbce2dfa4` | `87ecb7e250a33d8b081078e4f2b54607296621fb9020574b851ea17f064e338c` |
| `13047_2016_174_MOESM2_ESM.doc` | 44,544 | `de0a0d025d7649e8b9f97071f3040e67` | `e4ac371cfcfa32a439b851c14b84eae7680bd70e73ef5ad086a535292e2e8c49` |
