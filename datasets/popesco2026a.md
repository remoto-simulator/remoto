# Popesco et al. 2026 (caffeine and WPHF; soleus metrics, 1)

Record of a public dataset, inspected on 2026-12-14 for issue #115. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: doi 10.5281/zenodo.20510676. Article: Popesco, Lanfranchi et al., J Neurophysiol, doi
  10.1152/jn.00611.2025 ("Caffeine enhances soleus motoneuron output and preserves torque during
  repetitive wide-pulse high-frequency stimulation").
- Downloaded: 2026-12-14.
- Licence checked: cc-by-4.0 on Zenodo / CC BY 4.0 in DataCite → CC BY 4.0.
- Files: 6, 1.1 MB; the md5 published by Zenodo matched on all 6; their sha256 are below.
- Format: an xlsx with 4 sheets (`Data`, `Trains`, `MU_analysis`, `MUpair_analysis`) and one CSV per
  sheet, with `;` and a decimal comma, plus a text README. How to open: `pandas.read_csv(f, sep=';',
  decimal=',')`, or `read_excel` with `sheet_name`.
- Subjects: 24 in `Data` (caffeine and placebo; before, midway and after); 23 with motor units, 20
  of them with units of the soleus; 16 in `Trains`.
- Channels: metrics derived per unit, with no discharge times. There are 1,751 units: GM 959, SOL
  515, TA 277. The columns are the brace height, the peak discharge rate, the slopes of acceleration
  and attenuation, the recruitment and derecruitment thresholds, and the SSD. The pairs for ΔF are
  6,942: GM 4,598, SOL 1,360, TA 984. Per participant: MVC, TTI, sustained EMG of SOL and GM,
  voluntary activation, potentiated doublet, and H/M of SOL and GM.
- Force or torque: the MVC and the torque–time integrals per participant and per WPHF train; there
  is no signal.
- Used for: nothing yet. Downloaded for issue #96 (ΔF, brace height and peak discharge rate of the soleus); no
  comparison with ReMoto was made. **Do not compare ReMoto with it:** it is in the list of the second gate of
  the ankle, which did not run yet (`docs/model-notes/calibration-and-person.md`, section 42.6).
- Problems:
  - the names of the CSV files do not match their contents: `Data_caffeine_MUpair.csv` holds the
    `MU_analysis` sheet (per unit), and `Data_caffeine_MUpair_analysis.csv` holds the pairs;
  - `Bhnorm` is there only where `Bhraw` is 1 or more, a cut that neither the README nor the article
    gives (seen on 2027-01-02);
  - the names of the two sessions do not agree inside the article. Its Table 2 gives the peak rates with the names of the
    file, and the numbers of units with the two names the other way round. So does its Fig. 5A, with the brace height of
    the soleus: the 29 units that the file calls placebo, before the capsule, are its *caffeine, Pre* (seen on 2027-01-02);
  - the README says the muscles are GM and SOL, but there are 277 units and 984 pairs of the TA;
  - `Data_caffeine_Data.csv` has 1,517 rows, of which only 128 hold data.

## Files

The files that were read, with their size in bytes, the md5 published by Zenodo, which matched, and
the sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `2026-06-05_Dataset_caffeine.txt` | 12,301 | `060f2412ad8545727c965a41eee6e97e` | `edc264799bc04ea6c1cd06b0e0d68fc3a8c5c394425d888026a44d582de56d0b` |
| `Data_caffeine.xlsx` | 607,861 | `ecb0d603757c3e3b2fccabf158da768b` | `2a4d8978678da37993115a74f89aa0d264e384cf8f17130ea2addbc68c8e36e1` |
| `Data_caffeine_Data.csv` | 30,613 | `eab815b0581cad4cc588054ae479b524` | `3331b40eeb4b2df484be9a6f364c30bc2fb475db39b96c75302c6dc2edadd5d6` |
| `Data_caffeine_MUpair.csv` | 179,375 | `318665527dfd976ba5d265a05340b814` | `6fb17605637c6e91e62d81349b031060007daf0a96a2780579cc135068b72bbd` |
| `Data_caffeine_MUpair_analysis.csv` | 265,926 | `cd8f4815b9f300334880833b03603f4f` | `3ea1b01c26ef23ea506cd3ceaac61d787faa39a1e2ba3daeea8103f5591c512f` |
| `Data_caffeine_Trains.csv` | 13,805 | `bd7244bc3b8ebeb9c3d16a771d5284b7` | `c41e0606b781ed08aa8da2b793122643980ae0e3f9fb4b47d2a187b28b709f38` |
