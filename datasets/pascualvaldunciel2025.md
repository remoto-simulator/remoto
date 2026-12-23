# Pascual-Valdunciel et al. 2025 (inhibition of single motor units of the TA and of the SOL)

Record of a public dataset, inspected on 2026-12-23 for issue #205. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: doi 10.5281/zenodo.25561854 (Zenodo). Article: Pascual-Valdunciel, Cónsul, Brownstone, Beato,
  Farina, Nascimento and Özyurt, *Personalized mapping of inhibitory spinal cord circuits in humans via
  noninvasive neural decoding and in silico modeling*, Sci Adv 11:eadz5524, 2025, doi 10.1126/sciadv.adz5524
  (https://pmc.ncbi.nlm.nih.gov/articles/PMC13155565/).
- Downloaded: 2026-12-23, only three tables, by byte ranges, from the folder `AAA_FINAL_RESULTS` of the only
  file of the record, a zip of 105.8 MB.
- Licence checked: CC BY 4.0, in Zenodo and in DataCite.
- Files: 3, 119 KB; the size and the CRC-32 of each matched those of the zip.
- Format: csv, one row per motor unit. How to open: `pandas.read_csv`. No unit is stated: the times agree with
  the article in ms after the stimulus. The last row of `SOL_RECURRENT` is a sum, not a unit.
- Subjects: 18 in the whole article (10 men and 8 women). In the tables, by their codes: 11 in
  `TA_RECIPROCAL`, 9 in `TA_RECURRENT` and 8 in `SOL_RECURRENT`.
- Task, only of `TA_RECIPROCAL`: seated, dorsiflexion at 10% MVC for 300 s, one pulse of 1 ms on the tibial
  nerve every 2 s, at 1.1 times the threshold of the soleus H reflex. It is the inhibition **of the TA from the
  tibial nerve**.
- Channels: the start, the end, the duration and the amplitude of the inhibition of each unit, in the PSTH and
  in the frequencygram (`PSF`), its rate and variation, and whether it passed the threshold (`INHIB_BOX_*`).
- Values of `TA_RECIPROCAL`, computed here from the file, over the units with an inhibition in the PSTH: 123 of
  280, the number of the article, of 9 people. The duration is 43.6 ± 8.7 ms (SD over the units; the
  article gives 42 ± 7), and 40.0 ± 8.6 ms as the mean and the SD of the means of the 9 people. In the surface
  EMG it is 24.5 ± 11.2 ms (SD between 8 people), the 25 ± 11 of the article. The start is 40.0 ± 4.1 ms after the
  stimulus, over the units.
- Used for: nothing yet. Collected for the comparison of the inhibitory circuits (issue #201), so it is not
  for the gate of section 42 of the model notes.
- Problems:
  - **The article does not describe the two tables called `RECURRENT`**: its experiments are the silent
    period of a hand muscle and the reciprocal inhibition of the TA. The nerve, the stimulus and the posture of
    these tables were not found, so they are not to be used until they are. Few units pass the threshold in
    them: 16 of 356 in the TA and 22 of 202 in the SOL, of 4 people each.
  - The article counts 8 people in the reciprocal inhibition; the table has units with inhibition of 9.
  - The direction is the opposite of that of the classic studies, from the peroneal nerve to the soleus.
  - The amplitude is normalised, by a rule that the main text does not give.

## Files

The files that were read, with their size in bytes, and the md5 and the sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `SOL_RECURRENT_final_dataset.csv` | 23,238 | `6d19fc5ca0467fa1fee2e9970bf6a8bf` | `701bc77c7a11e949e52285d3818a7c668e99d03d459a1b894df65b8a7f222675` |
| `TA_RECURRENT_final_dataset.csv` | 47,016 | `c3a381852d3c0c3eb05510c614a551a3` | `45306deb7e7cc6a08d911a5e0877c9163c4fdc69afed8fb23e5e7c3ebe445f98` |
| `TA_RECIPROCAL_final_dataset.csv` | 48,276 | `e6c8310477d2dc538fc9ff3f37aa0f50` | `3581e2e121e9bf61e6c18834e8a3716da70f319fda9e49269e085f8f60fbf66e` |
