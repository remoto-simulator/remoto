# Bradford, Tweedell and Leahy 2023 (fine-wire and HD-EMG of the soleus)

Record of a public dataset, inspected on 2026-12-14 for issue #115. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: https://osf.io/9s3u6/ (an OSF project; no DOI recorded).
- Downloaded: 2026-12-14: `Data_distribution_statement.txt`, the spreadsheet for the conversion of
  the torque, the 5 example scripts, the 2 files of metadata of the HD-EMG
  (`hdEMG_Data_Directory.xlsx` and `HDsEMGmetaData.docx`), the 26 fine-wire files of S01 and one
  HD-EMG plateau (`S01_RAH25_1.csv`). The rest (31.5 GB) was not downloaded.
- Licence checked: CC0 1.0 on OSF / no DataCite record → CC0. `Data_distribution_statement.txt` says
  only "Approved for public release; distribution is unlimited".
- Files: 36, 0.88 GB; the md5 published by OSF matched on all 36; their sha256 are below.
- Format: CSV with `,` and a decimal point. How to open: `pandas.read_csv`; the example scripts of
  the dataset (`load_fwEMGcsv.py` and `load_hdEMGcsv.py`, plus their `.m` versions) only read and
  plot.
- Subjects: 6 on OSF (S01 to S05 and S07). The spreadsheet for the conversion of the torque marks
  subject 6 with "Biosemi not working", which explains why S06 is missing. There are 14 conditions:
  - baseline;
  - MVC of dorsiflexion and of plantar flexion;
  - isokinetic at 30, 90 and 300°/s;
  - isotonic at 25 and 50% MVC;
  - ramp and plateau at 10, 25 and 50% MVC;
  - sinusoid at 10, 25 and 50% MVC.
- Channels:
  - Fine wire (`fwEMG/Sxx/*.csv`):
    - the columns are `Time` (s), `Torque` (%MVC, according to the example script), `Angular
      Velocity`, `Position`, `Memory` (the target, in %MVC), `fwEMG 1` to `fwEMG 4` (mV) and
      `Synch`, at 10 kHz;
    - the channels end before the end of the file (at 15 s in `ISOT_25_1` and at 38 s in `RAH_10_1`,
      in files of 85 s), and the remaining rows hold only `Memory`;
    - `fwEMG 4` goes from −6.08 to 6.08 in all 26 files of S01;
    - the `DFMVC` files hold only the torque and `Synch`, and the isokinetic ones only the torque,
      the velocity and the position: `hdEMG_Data_Directory.xlsx` says these files have no fine-wire
      EMG.
  - HD-EMG (`hdEMG/Sxx/*.csv`):
    - 134 columns: `Time` in ms (a step of 0.4883 ms, that is, 2048 Hz) and 126 channels of the grid
      (`MA1` to `MN9`, 14×9), in µV;
    - and `soleus_proximal`, `soleus_distal`, `reference_medialEpicondyle`, `torque`, `trigger`,
      `angular_position` and `angular_velocity`, all in µV according to `HDsEMGmetaData.docx`.
- Force or torque: yes, in both systems.
  - In the fine-wire files, the `Torque` column is already in %MVC.
  - In the HD-EMG files, `torque` is in µV of the Biosemi and becomes %MVC through `((µV/1e6) × 5 ×
    Scale) + Offset`, with `Scale` and `Offset` per subject in the sheet "Isometric Scaling
    Factors", followed by a 5 Hz low-pass Butterworth filter.
  - Neither gives N·m; only %MVC.
- Used for: issue #100, fine-wire and surface EMG of the soleus with the torque, in ramps, plateaus
  and sinusoids.
- Problems:
  - there is no torque in N·m: the absolute MVC of each subject is not in the downloaded files;
  - the script `load_hdEMGcsv.py` labels the time as seconds, but the column is in ms;
  - `hdEMG_Data_Directory.xlsx` flags bad trials: `S02_ISOT25_3`, `S04_ISOT50_3` and `S04_RAH50_3`;
  - some names do not match between the two systems: `S04_ISOT25_5` corresponds to `S04_ISOT_25_3`,
    and S07 uses `ISOT25_2_n`.

## Files

The files that were read, with their size in bytes, the md5 published by OSF, which matched, and the
sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `Data_distribution_statement.txt` | 55 | `ae821a6979f984ff1685dcf368ddebe6` | `73b8fcb4b7fe9371b422905b43c53cba01301f453db9fcae9f16007036977f2d` |
| `fwEMG/S01/S01_DFMVC.csv` | 4,049,661 | `ba0263a120fe51047b7d8c67268e766b` | `5e0dc4600dac44728898afb33ab0b2a635cd80a9d15458e76dc326ee1736c76d` |
| `fwEMG/S01/S01_ISOK_30.csv` | 2,125,406 | `cab05119a1854848cfe13ed261fe32d2` | `a956d7512e353098afdc93215dbe0ee6498ebedf6728b80f0b33519e402f2916` |
| `fwEMG/S01/S01_ISOK_300.csv` | 1,408,716 | `b1da87a89d517c2bd6ac4e91d65edb88` | `bef8d40f29d98ed74708ef750296fe3124b37474fdde1df834116b16f2a41fd0` |
| `fwEMG/S01/S01_ISOK_90.csv` | 1,625,137 | `36a7060c3fe131f5bc20e47bf0693855` | `f5ac8f9b17c7b22a85ec03f76b54b7cf5159f8e34ba77cf0e214b34c263a6239` |
| `fwEMG/S01/S01_ISOT_25_1.csv` | 26,124,623 | `f66b32d80a3e215aeb75638ff4c0a559` | `05237593dbd330098410a710a3de678e1ebb17e0d0495f526b1f6395a175672c` |
| `fwEMG/S01/S01_ISOT_25_2.csv` | 26,051,248 | `c6ad0c9281f388db656994481580cd71` | `b4f54066e0d20cccb92b61fa2e1b2fc76a1b8ebebecef11661edcf0c9e93e93d` |
| `fwEMG/S01/S01_ISOT_25_3.csv` | 26,405,358 | `0cc8158fb262381fbdac892abc609317` | `861b9911b041aa1585428a93ad5d2362178513efa1bee2aea9aed90eea093b48` |
| `fwEMG/S01/S01_ISOT_25_4.csv` | 26,281,821 | `cf1601b1aaadc39ebff8359ac294a705` | `c11f9614b35ddfce1228e45ccdc28b0b0e0dc5f75a65f5e44162c6517b6db9fe` |
| `fwEMG/S01/S01_ISOT_25_5.csv` | 26,240,824 | `77823a0d95d1d23e2106c81de1cfd8bc` | `4f4bedf9f8f1c337d68c7d6cf20afc2b2a418dbb99d122e4370d05abcf27e949` |
| `fwEMG/S01/S01_ISOT_50_1.csv` | 28,958,924 | `fbfa501215a141af97303569be326c98` | `70c9ba3036727ca008c07ee73b2258716d8eee540186ba4417a8927ea3b2dd7c` |
| `fwEMG/S01/S01_ISOT_50_2.csv` | 26,057,865 | `b6fc4bbf40d75e75025996f3b5bdf16f` | `faf49a0430a28cdb6b85cec15841d2b00ba2f740579f3a13626c67b2790e701b` |
| `fwEMG/S01/S01_ISOT_50_3.csv` | 26,290,976 | `4ccfa986223ae68c649efde512a8ba1e` | `68b826f4348014a696a8ad922ae63d0f697d9ca74ec55b19de03c993cc951a63` |
| `fwEMG/S01/S01_ISOT_50_4.csv` | 26,460,327 | `8b9d4ef886c863c4667f3d9cce950a2a` | `ae5ca48f13b3501611c6b2dbd24559fb60d51ef16a7e678e30969d512561bff7` |
| `fwEMG/S01/S01_ISOT_50_5.csv` | 26,330,489 | `fb1a8d35e33fdcaeed00375ee83651a9` | `4c6de2388adc7b1d1df42aed3ec677668f20360861624188b08b03b66242207a` |
| `fwEMG/S01/S01_RAH_10_1.csv` | 39,989,587 | `1cfac733423e25200b852e0c6484de1e` | `577115ebafd75f7e5c9d4eff79897bb3f6cb6a23349a1e80a785f266fe12146d` |
| `fwEMG/S01/S01_RAH_10_2.csv` | 39,529,219 | `c5eddbbbc37a5801ff7e696aab4c1d6f` | `04024b1bcdd16af878d75db9240cc009aad8745e918494cdbe04e144a2c8b95d` |
| `fwEMG/S01/S01_RAH_10_3.csv` | 39,842,457 | `a4764b9f8bb9f1f8dcaceb063d00b984` | `ea25471664f5670dedbbcc0aa9553446837151f473d8c0ca1542442fbd067ef4` |
| `fwEMG/S01/S01_RAH_25_1.csv` | 40,005,757 | `7020f5ca213c4c0b70fc7926855e1e0d` | `a7f6cc676bc03b04ce34df3a2ddc537de39a209f079e2d65f1fe37e52751f776` |
| `fwEMG/S01/S01_RAH_25_2.csv` | 39,720,016 | `8c042f8d8fcbbe3f0126a254ff6fe962` | `2a9c74eefb454efeed64907af51d1519ed2308498dfad09ae6890a88f823f3ab` |
| `fwEMG/S01/S01_RAH_25_3.csv` | 40,818,771 | `d314b926c43193474ad00949bc8c0e10` | `45aa365e734a00bf4d630c7b85cef266ba44495c08b46c8e7c07a2acf877bc58` |
| `fwEMG/S01/S01_RAH_50_1.csv` | 40,105,024 | `9a9c4df1314234ad4b5c523324a1b6c6` | `b688ead0c3666ded296d119821a0ce74629b1f729b846ce9b5a5db33f1315b8c` |
| `fwEMG/S01/S01_RAH_50_2.csv` | 40,026,558 | `cef9178f7952febfeec997645d0c4281` | `7c865f293f7d58c23ed13ae09777f5383972e0ae375ad944f01195112a1b2205` |
| `fwEMG/S01/S01_RAH_50_3.csv` | 40,037,495 | `e756ebcbd330617c9b83ee8a31ef2171` | `7f004e7bb2986abf2e0eba90e12628fa660bf39ecf9f260a7d9374751f969ed2` |
| `fwEMG/S01/S01_SINE_10.csv` | 29,955,798 | `9f0909427402220cf0dcd2c2c300205a` | `ce0c1a5733eb81cbb91f6b4d96a665d1f15dd246a284a0e41e921182a5b7394b` |
| `fwEMG/S01/S01_SINE_25.csv` | 30,285,423 | `9bfa3841ed7270e5ed2638a3affc8407` | `397cbc6b89b05e516e7ff29c44cae31c95df6c1564d3818fab3f15173d10c480` |
| `fwEMG/S01/S01_SINE_50.csv` | 30,090,967 | `d5109fb46d3862a81498e512e8dcf8d0` | `96c5b205aec64795fc4342e5e9caa30c5b2b89ba59ed1539d0cbdb398a5cdbc4` |
| `hdEMG/hdEMG_Data_Directory.xlsx` | 33,288 | `9ffdcb8775830895916e04c47b6e9f61` | `b7a84145f09bcf308ff0b005096048700d609afdd24e0d45ecd94b469525e8d0` |
| `hdEMG/HDsEMGmetaData.docx` | 13,573 | `689671c0a482bbde1b95611a01cd8eba` | `58d3e4f9a0a21f24e1500b7cc5a6377c84be8f3c5205c4127d7cfc5e8b354967` |
| `hdEMG/S01/S01_RAH25_1.csv` | 218,320,621 | `aaa28e8df7a7131e88d461985c936b15` | `df9d00903a17a76043cccc7e21f3df6b9b0848b2f3daf97724f96f5fa9c27b02` |
| `Instructions and Values for Biosemi Torque (uV) to Biodex Torque (%MVIC) Conversion.xlsx` | 13,854 | `fc85b4c437a69d997ddc543b844a849f` | `1f5099412779e06406f1694a4f55ca4661041d26d8eddd00fa1b9b87d7752feb` |
| `Sample scripts to import and visualize data/load_fwEMGcsv.m` | 1,067 | `f0a90133ba7afe13e17434adc0d999bd` | `299cf0ad356d42c653388ed00c97fb586e1411ce62178e06a7346353d571b36f` |
| `Sample scripts to import and visualize data/load_fwEMGcsv.py` | 809 | `40e7a43541d6101bbcccc0ec3895491e` | `3268af258a8936fb77daaecb5a6814b3238dbe95522354109cdf30fc4f8fcea6` |
| `Sample scripts to import and visualize data/load_hdEMGcsv.m` | 3,305 | `ce26649e9509c3b6c60c183ba15c25db` | `7bfaa32b944a53cac24b0ade004980d8e7632b6c7d594e59efc03aa371bb4595` |
| `Sample scripts to import and visualize data/load_hdEMGcsv.py` | 1,095 | `6707a6d0166be99f2e26d52ca391dc7f` | `edd6f2b328e94d9ad669eab73fbb5d3777982df03d5164ac042ef2954522783e` |
| `Sample scripts to import and visualize data/readme.txt` | 119 | `4ebafddc7b6ff9b9ac581547e6300742` | `43fa54ed3509bfdbe4b62937d7e787e46e97d8ca59bf4aa4be1872cc25c3f186` |
