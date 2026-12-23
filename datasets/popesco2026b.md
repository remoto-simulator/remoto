# Popesco et al. 2026 (susceptibility to cramps; soleus metrics, 2)

Record of a public dataset, inspected on 2026-12-14 for issue #115. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: doi 10.5281/zenodo.20629907. The README cites the title "Muscle cramps susceptibility is
  associated with muscle-specific modulation of human motoneuron discharge patterns", with no DOI
  for the article ("N/A").
- Downloaded: 2026-12-14.
- Licence checked: cc-by-4.0 on Zenodo / CC BY 4.0 in DataCite → CC BY 4.0.
- Files: 5, 807 KB; the md5 published by Zenodo matched on all 5; their sha256 are below.
- Format: an xlsx with 3 sheets (`Data`, `MU_analysis`, `MUpair_analysis`), 3 CSV files with `;` and
  a decimal comma, and a text README. How to open: as for [`popesco2026a`](popesco2026a.md).
- Subjects: 28 rows in `Data`; 26 participants with motor units (21 with units of the soleus);
  groups `Control` and `Cramp`, before and after.
- Channels: derived metrics, with no discharge times. There are 656 units (GM 473, SOL 183), with
  the same columns as in `popesco2026a`, and 3,810 pairs for ΔF (GM 3,403, SOL 407). Per
  participant: the extra and the mean torque of the WPHF, sustained EMG, MVC, voluntary activation,
  H and M of SOL and GM, cramp threshold frequency and force-tracking error.
- Force or torque: values per participant; there is no signal.
- Used for: nothing yet. Downloaded for issue #96 (ΔF and SSD of the soleus, controls against participants
  susceptible to cramps); no comparison with ReMoto was made (`MODEL-NOTES.md`, section 42.1).
- Problems:
  - there is no CSV of the `Data` sheet: `Data_cramp_data.csv` holds the `MU_analysis` sheet;
  - `Data_cramp_MU.csv` and `Data_cramp_MUpair.csv` are the same file, the pairs;
  - the `Data` sheet has the `Warmup500` column twice;
  - the `Data` sheet exists only in the xlsx.

## Files

The files that were read, with their size in bytes, the md5 published by Zenodo, which matched, and
the sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `2026-07-13_Dataset_cramp_Readme.txt` | 11,037 | `b875ae13e12af9f5962470c9f82ca52d` | `e41a9cc998746e81f1d17411e1499bd9dec29c8c94a3f7e8610e8729acec144d` |
| `Data_cramp.xlsx` | 364,306 | `a871e653a0c2b54296f6f2543bdc7454` | `d96505b519e24a9c09c0a1c3f1b3bf7e13b0d4ea8af16f0bec1bb328ef2ce98f` |
| `Data_cramp_data.csv` | 86,184 | `080241abce9f2ac6aac7197d064eadf8` | `fea08bc045a7fa3317e5284bb56e251773a286110b7e24ae12533bd3c2765dfb` |
| `Data_cramp_MU.csv` | 182,536 | `5be5521d8a14f707578be5607a366bde` | `65a9e626dac21593ae34a1f3b4a30539a58d8d77328be39a881fc82aca8dc185` |
| `Data_cramp_MUpair.csv` | 182,536 | `5be5521d8a14f707578be5607a366bde` | `65a9e626dac21593ae34a1f3b4a30539a58d8d77328be39a881fc82aca8dc185` |
