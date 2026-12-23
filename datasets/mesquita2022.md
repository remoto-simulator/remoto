# Mesquita et al. 2022 (ΔF of the gastrocnemius medialis with inhibition)

Record of a public dataset, inspected on 2026-12-23 for issue #205. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: the supporting information of Mesquita, Taylor, Trajano, Škarabot, Holobar, Gonçalves and
  Blazevich, *Effects of reciprocal inhibition and whole-body relaxation on persistent inward currents
  estimated by two different methods*, J Physiol 600:2765-2787, 2022, doi 10.1113/JP282765
  (https://pmc.ncbi.nlm.nih.gov/articles/PMC9325475/). The files have no DOI of their own.
- Downloaded: 2026-12-23, from the open-data copy of PubMed Central (`PMC9325475.1`). The peer-review
  file of the same article (`s001`) was not downloaded.
- Licence checked: CC BY 4.0, stated in the article.
- Files: 2, 175 KB; the md5 of each matched the one the server of PubMed Central gives (its ETag).
- Format: xlsx. How to open: `openpyxl` or `pandas.read_excel`. `s002` is the statistical summary, one
  sheet. `s003` has the individual data, one title sheet and ten of data, the names of the columns in the
  first two rows and an empty cell where a unit or a person has no value.
- Subjects: 21 (11 men and 10 women), in two sessions: one with reciprocal inhibition (`RI`: stimulation of
  the common peroneal nerve during the contraction) and one with relaxation of the whole body (`WBR`), each
  with its control.
- Task: seated, the hip at 50°, the knee extended, the ankle at 10° of dorsiflexion. For the units, a
  trapezoid of plantar flexion to 20% MVC, 8 s up, 4 s of hold and 8 s down, with high-density EMG of the
  GM. The sheets `VibStim` are of another protocol, vibration of the tendon with stimulation.
- Channels: GM, one row per motor unit in `MU data RI` (221 units of 18 people) and `MU data WBR` (174
  units of 16 people): ΔF (Hz), recruitment and derecruitment thresholds (% MVC) and peak of the smoothed
  rate (Hz), in the control and in the condition. ΔF is there for 130 units of 15 people and for 101
  units of 15 people.
- Values of the control, computed here from the files: the median over the units of each person, then the
  quartiles over the people.

  | session | measure | people | first quartile | median | third quartile |
  |---|---|---:|---:|---:|---:|
  | RI | ΔF, Hz | 15 | 2.96 | 3.20 | 3.58 |
  | RI | peak rate, Hz | 18 | 10.65 | 12.73 | 14.77 |
  | RI | recruitment threshold, % MVC | 18 | 4.70 | 6.55 | 9.01 |
  | WBR | ΔF, Hz | 15 | 2.74 | 3.62 | 3.97 |
  | WBR | peak rate, Hz | 16 | 10.62 | 13.91 | 14.24 |
  | WBR | recruitment threshold, % MVC | 16 | 5.29 | 6.88 | 8.39 |

  The article gives means of a mixed model with their 95% confidence intervals, such as a ΔF of 3.37 Hz
  [3.00, 3.74] in the control of the first session: that interval is of the mean, not of the people.
- Reciprocal inhibition of the SOL (sheet `Supplementary Experiment RI`): the change of the rectified surface
  EMG in the inhibitory period after 100 pulses at 1 Hz on the common peroneal nerve (1 ms, 1.1 times the
  motor threshold), in a hold at 5% MVC, or from 40 to 50 ms where no such period was found. In 18
  people, computed here from the file: median −17.9%, quartiles −26.5 and −14.2%; mean −19.2 ± 13.9% (SD
  between people); it is positive in 2 of them.
- Used for: nothing yet. Collected for the calibration of the ankle profile (issue #202) and for the
  comparison of the reciprocal inhibition (issue #201), so it is not for the gate of section 42 of the model
  notes.
- Problems: the two sessions have people in common, so they are not two samples. The GM only, and the
  ankle in dorsiflexion.

## Files

The files that were read, with their size in bytes, the md5, which matched that of the server, and the
sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `TJP-600-2765-s002.xlsx` | 56,531 | `45a48594d637554b050bc16387823db3` | `889b3c3397d0250fc093d4f8490a74e48f658380ccc0a68f39186faa37e15037` |
| `TJP-600-2765-s003.xlsx` | 118,278 | `d929409389d8c50785bd79ba3e353017` | `e731bf9ee789a03b7a79b5978efbdf12bcb4602f7dc01b87c7caa94cf5a3e6b4` |
