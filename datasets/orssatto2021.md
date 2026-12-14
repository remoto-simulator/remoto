# Orssatto et al. 2021, PICs-ageing

Record of a public dataset, inspected on 2026-12-14 for issue #115. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

**Not redistributed.** The source declares no licence. No file of this dataset is redistributed in
this repository, and its data serve only for comparison.

- Source: https://github.com/orssatto/PICs-ageing (the default branch, `main`; no DOI). No commit is
  pinned: the hashes below identify the files that were read.
- Downloaded: 2026-12-14.
- Licence checked: none on GitHub / no DOI → no licence: for comparison only.
- Files: 12, 180 KB; GitHub publishes no md5 or sha256, so the hashes below were computed after the
  download.
- Format: 3 CSV files with `,` and `NA` for a missing value, plus 7 R scripts and an `.Rproj`. How
  to open: `csv.DictReader` or `pandas.read_csv(f, na_values='NA')`.
- Subjects: 42 in the participants file (25 old and 17 young). `df-data` has 43 identifiers: `MY4`
  is not in the participants file.
- Channels: the soleus and the tibialis anterior; variables per unit, with no signals.
  - `df-data-30-04-21.csv`: 1,043 units (SOL 328, TA 715), with ΔF (629 with a value), `fmax`, the
    recruitment and derecruitment thresholds, sex and age;
  - `composite-data-04-06-21.csv`: 861 units from 37 participants, with the composite ΔF (233 with a
    value);
  - `data-participants.csv`: the peak maximal torque of the soleus and the TA, and the level of
    physical activity.
- Force or torque: the peak torque of each participant (`pt_soleus_best`, `pt_ta_best`; no unit in
  the file, probably N·m); there is no signal.
- Used for: issue #96, ΔF and `fmax` of the soleus and the TA of young and old adults, for
  comparison only.
- Problems: no licence; the README has only the title and one paragraph; the coding of `sex` (1 and
  2) is not explained; participant `MY4` is not in the participants file.

## Files

The files that were read, from the default branch, with their size in bytes and the md5 and sha256
computed after the download: GitHub publishes no hash.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `composite-data-04-06-21.csv` | 31,164 | `da5864c89ae5c6dd8ac85919cd5ad0fd` | `29ddef804ef54e9ea1a6c1ae62f1cb51f5a91bfc8013b76a5d18fa11cc263ebb` |
| `data-participants.csv` | 2,076 | `9f85d11874c5d6481955e8724a8cdc30` | `c7769bfc3a3ccf42b31424b82365c939abd8ef167357cf4f8f7c28dc1d84494c` |
| `df-data-30-04-21.csv` | 124,157 | `55164b62271ab6a727a947b32d85a285` | `36a26cb247cf4e566c03a99caeca741edfb320bd03755f67622bdec082620826` |
| `helper-standardised-difference.R` | 620 | `750e5eb2e5da1ff764a2aa04d31b7132` | `5528eb62c91ead26ce9749010757c816833796c768ef39d55b03cec23ba74170` |
| `Project - Lucas soleus-tibialis.Rproj` | 205 | `c8d3f84a410f46d4d8b03a268e313e35` | `3a81ccc25a62f1a31c7d3404389935ced50831abea5e848408745ad1a1bf6126` |
| `q0-participant-demographics.R` | 2,439 | `26f2e02045788224a2c010d4d6972c02` | `8f22632daec2a014337b8f82c67451141172f10c0956dc91bfebfee2f2661649` |
| `q0-peak-torque-and-activity.R` | 1,987 | `e54dd9ec7e9035c25994d772f4309a43` | `75f2b0d24420d29a73d1454800bb13054849551fcd9a7dc72454c20fba745b8e` |
| `q1-fmax-deltaf-rt-models-and-plots.R` | 7,364 | `ce531cb1b373b3bbf99f21a6a8c1e36b` | `1b0a0ff97e1c78d4077849839e7bd477534b8cbf4ca6654162ee850378462008` |
| `q1-md-plots.R` | 6,734 | `d29d12a1e6a4c59bb3d9c767f0ecf63e` | `1f39265d2aa0365cb9eda1d733798c89467ecb52bf8af359b0d26ae54a3eb0e1` |
| `q1b-composite-deltaf-md-plots.R` | 5,875 | `92235a4b5349eed80fac4c3224296cee` | `58319929714176e036956f4d2f480ece59097c3a5a91041f3be7723db5ad710b` |
| `q2-predictive-model.R` | 1,777 | `b30f7d0a19e90a0fcdad97261c037d94` | `93afb29de3ec34eba9f19a747b44d18a391606a79f537d247783c026b6540027` |
| `README.md` | 346 | `e98152544ea7f10d268222507b086895` | `4a544740cea887589b92dc5443ad3e524e3dbb1e994690fa92b491d332b43fef` |
