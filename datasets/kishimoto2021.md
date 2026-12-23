# Kishimoto et al. 2021 (activation, twitch and torque of the plantar flexors)

Record of a public dataset, inspected on 2026-12-23 for issue #205. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: the repository https://github.com/joannadiong/Kishimoto_et_al_2021_JAP, at the commit
  `f82ec2a7f4df6161bcebf5bb8b68cd40fe263d5c`. Article: Kishimoto, Héroux, Gandevia, Butler and Diong,
  *Estimation of maximal muscle electromyographic activity from the relationship between muscle activity and
  voluntary activation*, J Appl Physiol 130, 2021, doi 10.1152/japplphysiol.00557.2020: only the abstract was
  read.
- Downloaded: 2026-12-23, one file of the repository. The raw signals are in another place and were not
  downloaded.
- Licence checked: MIT, for the repository.
- Files: 1, 97,531 bytes (`data/proc/subjects_data.json`); its git hash matched the one of the repository.
- Format: json, one entry per person. How to open: `json.load`. The file states no unit: the ones below
  come from the code of the repository.
- Subjects: 25 (18 men and 7 women), 29.0 ± 10.3 years (19 to 64). The age, sex, height and mass of each one
  are in the file.
- Task: seated, the knee at 90° of flexion, the ankle at 5° of dorsiflexion (abstract), isometric plantar
  flexion at ten levels, 1 to 100%, with an interpolated twitch and one at rest in each level.
- Channels: summary values per person, with no signal.
  - `mvc_torque`: the largest torque of five maximal contractions, in **N·m**, the torque at the start of the
    trial removed.
  - `torque`, by level: the mean torque, in **% of `mvc_torque`**, not in N·m.
  - `rest_ptp` and `sit_ptp`: the twitch at rest and the interpolated one, also in % of `mvc_torque`;
    `activation` is 100 (1 - `sit_ptp`/`rest_ptp`).
  - The EMG of SOL, MG, LG and TA, and the maximal M wave.
- Values computed here from the file, over the 25 people:

  | measure | mean ± SD | first quartile | median | third quartile |
  |---|---:|---:|---:|---:|
  | maximal torque, N·m | 148.4 ± 41.0 | 119.2 | 158.0 | 171.0 |
  | twitch at rest, N·m (median of the ten levels) | 29.7 ± 7.3 | 23.4 | 29.3 | 32.7 |
  | the same, % of the maximal torque | 21.1 ± 6.2 | 16.3 | 20.9 | 25.0 |

  The maximal torque is 160.4 ± 36.5 N·m in the men and 117.4 ± 37.2 N·m in the women.

  | level | activation, %, mean ± SD | its quartiles and median | torque, % of the maximal, mean ± SD | its quartiles and median |
  |---:|---:|---|---:|---|
  | 1 | 1.1 ± 1.4 | 0.7, 1.6, 1.9 | 1.9 ± 1.2 | 1.0, 1.9, 2.2 |
  | 5 | 4.5 ± 1.8 | 2.9, 4.8, 5.4 | 5.5 ± 2.1 | 4.8, 5.4, 6.0 |
  | 10 | 9.5 ± 3.3 | 8.6, 9.1, 10.4 | 9.8 ± 3.6 | 8.6, 10.4, 11.8 |
  | 15 | 16.4 ± 4.2 | 13.1, 16.2, 18.6 | 15.1 ± 4.1 | 14.3, 15.5, 16.3 |
  | 25 | 29.0 ± 7.3 | 23.0, 28.0, 33.9 | 25.8 ± 6.2 | 24.8, 25.4, 26.3 |
  | 50 | 52.8 ± 9.0 | 44.9, 52.8, 56.1 | 45.6 ± 12.3 | 35.9, 50.0, 51.4 |
  | 75 | 73.7 ± 8.5 | 69.6, 75.6, 78.7 | 66.0 ± 14.4 | 51.0, 71.8, 75.9 |
  | 90 | 86.4 ± 8.6 | 82.9, 87.3, 92.6 | 83.8 ± 13.6 | 76.3, 82.0, 93.9 |
  | 95 | 91.8 ± 5.3 | 87.3, 93.3, 96.2 | 95.1 ± 13.7 | 85.2, 95.9, 103.8 |
  | 100 | 95.3 ± 4.9 | 92.5, 96.8, 99.6 | 101.7 ± 15.5 | 92.0, 96.6, 101.5 |

- Used for: nothing yet. Collected for the calibration of the torque of the plantar flexors (issue #200), so
  it is not for the gate of section 42 of the model notes.
- Problems:
  - The full article was not reached, so the pulse of the twitch is not known here.
  - The knee is flexed, so the gastrocnemii are short: its torque is not to be mixed with that of a straight
    knee.
  - The torque in the maximal trial is 144% of `mvc_torque` in one person, 136% in another. In five of the
    trials of low level the activation comes out below zero.

## Files

The file that was read, with its size in bytes, and the md5 and the sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `subjects_data.json` | 97,531 | `052542d869bc7896aa6da50bc48b5992` | `1aa9a8879706788f5731bbcc475522c5cf1b27f5184160c365093591204c5288` |
