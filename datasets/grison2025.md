# Grison et al. 2025 (HD-EMG of the tibialis anterior, MUniverse)

Record of a public dataset, inspected on 2026-12-14 for issue #115. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: doi 10.7910/DVN/ID1WNQ (Harvard Dataverse). Article: Grison, Mendez Guerra, Clarke,
  Muceli, Ibáñez Pereda and Farina 2025, J Physiol 603.8, doi 10.1113/JP287913.
- Downloaded: 2026-12-14: the 43 `.json` and `.tab` files and one `.edf` run (10% MVC, 77 MB); the
  other 9 `.edf` runs (1.26 GB) were not downloaded.
- Licence checked: CC BY 4.0 on Dataverse / CC BY 4.0 in DataCite → CC BY 4.0.
  `dataset_description.json` says "CC0 BY 4.0", which is neither.
- Files: 44, 77 MB; the md5 published by Dataverse matched on all 44; their sha256 are below.
- Format: BIDS with the extension for EMG (BEP042). Each run has `_emg.edf`, `_emg.json`,
  `_channels.tab`, `_electrodes.tab` and `_coordsystem.json`; Dataverse converted the `.tsv` files
  to `.tab`.
  - The EDF is plain EDF (not EDF+): 131 signals at 10,240 Hz in records of 1 s; the run at 10%
    lasts 30 s.
  - The header of the EDF has empty labels, types, units and filters, and an anonymised date and
    patient. The names, types and units are only in `_channels.tab`, in the same order.
  - How to open: `mne.io.read_raw_edf` or `pyedflib`, with the names from `_channels.tab`; or
    `mne_bids`, after renaming `.tab` to `.tsv`.
- Subjects: 1 (`sub-01`; age, sex and handedness blank in `participants.tab`). Task: isometric
  trapezoidal dorsiflexion contractions (ramps of 5%/s), one run at each of 10 levels: 10, 15, 20,
  25, 30, 35, 40, 50, 60 and 70% MVC.
- Channels: 131 in each of the 10 runs.
  - 128 of surface EMG (mV), in two grids of 64 electrodes 4 mm apart (GR04MM1305, OT
    Bioelettronica) over the right tibialis anterior; filter from 10 to 4400 Hz.
  - 3 MISC: the requested path and the performed path (%MVC), and the voltage of the load cell (V).
  - No intramuscular channel.
- Force or torque: yes: the voltage of the load cell (V, with no calibration factor in the metadata)
  and the performed torque, in %MVC.
- Used for: nothing yet. Downloaded for issue #94 (discharges of the TA at 10 levels of force); no comparison
  with ReMoto was made (`MODEL-NOTES.md`, section 42.1). The discharges are not in this copy: the EMG has to be
  decomposed.
- Problems:
  - no run has a label of intramuscular EMG; the Dataverse copy is surface only;
  - the grids are called `Grid8` and `Grid9` in `_channels.tab`, and `Grid1` and `Grid2` in
    `_emg.json`;
  - in `_channels.tab`, `low_cutoff` = 4400 and `high_cutoff` = 10 are swapped;
  - the name of the dataset says "Griston";
  - one subject only; the number of participants in the article was not checked.

## Files

The files that were read, with their size in bytes, the md5 published by Dataverse, which matched,
and the sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `Grison_et_al_2025/dataset_description.json` | 1,323 | `b4928844676e2c5403a43d8f7048dd4a` | `d0995468e1d0fbb27afcb025f25c1690be6126601b146bb2496d50fe154dee4f` |
| `Grison_et_al_2025/participants.json` | 538 | `33c700854a54acaf47ab8ea8f4628fbd` | `f534f139417db6e4f5906ceed7c9e2d60da97633792ab795fc0fd9285946d5d6` |
| `Grison_et_al_2025/participants.tab` | 51 | `61c1cbe6a781e5247603104696360670` | `0c4bf931267f3e3d682cbd144aa2d6daa0bc72293049eea5c98cda24b00b136c` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric10percentmvc_run-01_channels.tab` | 12,405 | `af5307b0d29a9eadcebcafcd7e7db213` | `930d70e47c98c65ffa1a3fa51bbc69ae3eb2e77dd3e61fdd2e14ae5f99956fd3` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric10percentmvc_run-01_coordsystem.json` | 60 | `73b6e114f6b55c861ff5619d56262721` | `8b0d22d52dfa314d2a079fd8e04f493f832d0a1893ea6a0c97d3f01929864712` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric10percentmvc_run-01_electrodes.tab` | 2,625 | `d25ad3e6d9bad8b8a489f20953330517` | `b8228fbfabb3bde06f868573c1e7cd8edb7d0e84263497c7d0f8112ef336d961` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric10percentmvc_run-01_emg.edf` | 80,520,192 | `3e6e4a0c8e80fa25ea4ce467be1abd1d` | `6e3801c2d519f1d7705128e126bcb0a7591f0550d2bf52523d6105d0d3862cdb` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric10percentmvc_run-01_emg.json` | 3,125 | `5bf659d66f1b761a20f524726128f991` | `03dd4239a8e6ea6bc801e0c15373d24832804e70cafeefbd26a3e41170cd1a82` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric15percentmvc_run-01_channels.tab` | 12,405 | `b7792796bea795bb9f633e157d36a010` | `1e6a23644d191791932c42a6fbd5541a30bccf3dd991199d6c4db98274b14eac` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric15percentmvc_run-01_coordsystem.json` | 60 | `73b6e114f6b55c861ff5619d56262721` | `8b0d22d52dfa314d2a079fd8e04f493f832d0a1893ea6a0c97d3f01929864712` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric15percentmvc_run-01_electrodes.tab` | 2,625 | `d25ad3e6d9bad8b8a489f20953330517` | `b8228fbfabb3bde06f868573c1e7cd8edb7d0e84263497c7d0f8112ef336d961` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric15percentmvc_run-01_emg.json` | 3,125 | `5bf659d66f1b761a20f524726128f991` | `03dd4239a8e6ea6bc801e0c15373d24832804e70cafeefbd26a3e41170cd1a82` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric20percentmvc_run-01_channels.tab` | 12,405 | `af5307b0d29a9eadcebcafcd7e7db213` | `930d70e47c98c65ffa1a3fa51bbc69ae3eb2e77dd3e61fdd2e14ae5f99956fd3` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric20percentmvc_run-01_coordsystem.json` | 60 | `73b6e114f6b55c861ff5619d56262721` | `8b0d22d52dfa314d2a079fd8e04f493f832d0a1893ea6a0c97d3f01929864712` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric20percentmvc_run-01_electrodes.tab` | 2,625 | `d25ad3e6d9bad8b8a489f20953330517` | `b8228fbfabb3bde06f868573c1e7cd8edb7d0e84263497c7d0f8112ef336d961` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric20percentmvc_run-01_emg.json` | 3,125 | `5bf659d66f1b761a20f524726128f991` | `03dd4239a8e6ea6bc801e0c15373d24832804e70cafeefbd26a3e41170cd1a82` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric25percentmvc_run-01_channels.tab` | 12,405 | `b7792796bea795bb9f633e157d36a010` | `1e6a23644d191791932c42a6fbd5541a30bccf3dd991199d6c4db98274b14eac` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric25percentmvc_run-01_coordsystem.json` | 60 | `73b6e114f6b55c861ff5619d56262721` | `8b0d22d52dfa314d2a079fd8e04f493f832d0a1893ea6a0c97d3f01929864712` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric25percentmvc_run-01_electrodes.tab` | 2,625 | `d25ad3e6d9bad8b8a489f20953330517` | `b8228fbfabb3bde06f868573c1e7cd8edb7d0e84263497c7d0f8112ef336d961` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric25percentmvc_run-01_emg.json` | 3,125 | `5bf659d66f1b761a20f524726128f991` | `03dd4239a8e6ea6bc801e0c15373d24832804e70cafeefbd26a3e41170cd1a82` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric30percentmvc_run-01_channels.tab` | 12,405 | `4eba20f3944e55bb904dd97432736fe2` | `935a1f7bd796972ff769d7f91620073ab9f7c28dcc6aabf3722159f84c431f58` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric30percentmvc_run-01_coordsystem.json` | 60 | `73b6e114f6b55c861ff5619d56262721` | `8b0d22d52dfa314d2a079fd8e04f493f832d0a1893ea6a0c97d3f01929864712` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric30percentmvc_run-01_electrodes.tab` | 2,625 | `d25ad3e6d9bad8b8a489f20953330517` | `b8228fbfabb3bde06f868573c1e7cd8edb7d0e84263497c7d0f8112ef336d961` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric30percentmvc_run-01_emg.json` | 3,125 | `5bf659d66f1b761a20f524726128f991` | `03dd4239a8e6ea6bc801e0c15373d24832804e70cafeefbd26a3e41170cd1a82` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric35percentmvc_run-01_channels.tab` | 12,405 | `af5307b0d29a9eadcebcafcd7e7db213` | `930d70e47c98c65ffa1a3fa51bbc69ae3eb2e77dd3e61fdd2e14ae5f99956fd3` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric35percentmvc_run-01_coordsystem.json` | 60 | `73b6e114f6b55c861ff5619d56262721` | `8b0d22d52dfa314d2a079fd8e04f493f832d0a1893ea6a0c97d3f01929864712` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric35percentmvc_run-01_electrodes.tab` | 2,625 | `d25ad3e6d9bad8b8a489f20953330517` | `b8228fbfabb3bde06f868573c1e7cd8edb7d0e84263497c7d0f8112ef336d961` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric35percentmvc_run-01_emg.json` | 3,125 | `5bf659d66f1b761a20f524726128f991` | `03dd4239a8e6ea6bc801e0c15373d24832804e70cafeefbd26a3e41170cd1a82` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric40percentmvc_run-01_channels.tab` | 12,405 | `bc8992d980084b49493abdc29113c38a` | `cee8c1125cce194390772fd5201e3923665345821c03e98f0c6632d4b279c15b` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric40percentmvc_run-01_coordsystem.json` | 60 | `73b6e114f6b55c861ff5619d56262721` | `8b0d22d52dfa314d2a079fd8e04f493f832d0a1893ea6a0c97d3f01929864712` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric40percentmvc_run-01_electrodes.tab` | 2,625 | `d25ad3e6d9bad8b8a489f20953330517` | `b8228fbfabb3bde06f868573c1e7cd8edb7d0e84263497c7d0f8112ef336d961` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric40percentmvc_run-01_emg.json` | 3,125 | `5bf659d66f1b761a20f524726128f991` | `03dd4239a8e6ea6bc801e0c15373d24832804e70cafeefbd26a3e41170cd1a82` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric50percentmvc_run-01_channels.tab` | 12,405 | `b7792796bea795bb9f633e157d36a010` | `1e6a23644d191791932c42a6fbd5541a30bccf3dd991199d6c4db98274b14eac` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric50percentmvc_run-01_coordsystem.json` | 60 | `73b6e114f6b55c861ff5619d56262721` | `8b0d22d52dfa314d2a079fd8e04f493f832d0a1893ea6a0c97d3f01929864712` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric50percentmvc_run-01_electrodes.tab` | 2,625 | `d25ad3e6d9bad8b8a489f20953330517` | `b8228fbfabb3bde06f868573c1e7cd8edb7d0e84263497c7d0f8112ef336d961` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric50percentmvc_run-01_emg.json` | 3,125 | `5bf659d66f1b761a20f524726128f991` | `03dd4239a8e6ea6bc801e0c15373d24832804e70cafeefbd26a3e41170cd1a82` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric60percentmvc_run-01_channels.tab` | 12,405 | `af5307b0d29a9eadcebcafcd7e7db213` | `930d70e47c98c65ffa1a3fa51bbc69ae3eb2e77dd3e61fdd2e14ae5f99956fd3` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric60percentmvc_run-01_coordsystem.json` | 60 | `73b6e114f6b55c861ff5619d56262721` | `8b0d22d52dfa314d2a079fd8e04f493f832d0a1893ea6a0c97d3f01929864712` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric60percentmvc_run-01_electrodes.tab` | 2,625 | `d25ad3e6d9bad8b8a489f20953330517` | `b8228fbfabb3bde06f868573c1e7cd8edb7d0e84263497c7d0f8112ef336d961` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric60percentmvc_run-01_emg.json` | 3,125 | `5bf659d66f1b761a20f524726128f991` | `03dd4239a8e6ea6bc801e0c15373d24832804e70cafeefbd26a3e41170cd1a82` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric70percentmvc_run-01_channels.tab` | 12,405 | `b7792796bea795bb9f633e157d36a010` | `1e6a23644d191791932c42a6fbd5541a30bccf3dd991199d6c4db98274b14eac` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric70percentmvc_run-01_coordsystem.json` | 60 | `73b6e114f6b55c861ff5619d56262721` | `8b0d22d52dfa314d2a079fd8e04f493f832d0a1893ea6a0c97d3f01929864712` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric70percentmvc_run-01_electrodes.tab` | 2,625 | `d25ad3e6d9bad8b8a489f20953330517` | `b8228fbfabb3bde06f868573c1e7cd8edb7d0e84263497c7d0f8112ef336d961` |
| `Grison_et_al_2025/sub-01/emg/sub-01_task-isometric70percentmvc_run-01_emg.json` | 3,125 | `5bf659d66f1b761a20f524726128f991` | `03dd4239a8e6ea6bc801e0c15373d24832804e70cafeefbd26a3e41170cd1a82` |
