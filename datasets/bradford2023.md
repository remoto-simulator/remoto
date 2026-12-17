# Bradford, Tweedell and Leahy 2023 (fine-wire and HD-EMG of the tibialis anterior, with the torque)

Record of a public dataset, inspected on 2026-12-14 for issue #115 and read on 2026-12-16 for issue
#100 (section 23 of `MODEL-NOTES.md`). None of its files is in this repository: they are downloaded
from the source below, and the table at the end gives the hashes of the files that were read.

- Source: https://osf.io/9s3u6/ (an OSF project; no DOI recorded).
- Downloaded: 2026-12-14: `Data_distribution_statement.txt`, the spreadsheet for the conversion of
  the torque, the 5 example scripts, the 2 files of metadata of the HD-EMG
  (`hdEMG_Data_Directory.xlsx` and `HDsEMGmetaData.docx`), the 26 fine-wire files of S01 and one
  HD-EMG plateau (`S01_RAH25_1.csv`). The rest (31.5 GB) was not downloaded then. 2026-12-16: the
  fine-wire files of S02, S03, S04, S05 and S07 (114 files, 2,756,039,562 bytes). The other HD-EMG
  files were not downloaded.
- Licence checked: CC0 1.0 on OSF / no DataCite record → CC0. `Data_distribution_statement.txt` says
  only "Approved for public release; distribution is unlimited".
- Files: 150, 3,699,245,795 bytes; the md5 published by OSF matched on all 150; their sha256 are
  below.
- Format: CSV with `,` and a decimal point. How to open: `pandas.read_csv`; the example scripts of
  the dataset (`load_fwEMGcsv.py` and `load_hdEMGcsv.py`, plus their `.m` versions) only read and
  plot.
- Subjects: 6 on OSF (S01 to S05 and S07); the article (Sci Data 10:434, 2023) describes 7, aged 18
  to 45, the dominant leg, the hip at 85° and the knee 40° below full extension, the ankle locked at
  15° of plantar flexion for the MVC and the plateaus. The spreadsheet for the conversion of the
  torque marks subject 6 with "Biosemi not working", which explains why S06 is missing. There are 14
  conditions:
  - baseline;
  - MVC of dorsiflexion and of plantar flexion;
  - isokinetic at 30, 90 and 300°/s (five maximal dorsiflexions a speed, from about 25° of plantar
    flexion to about 15° of dorsiflexion, the foot relaxed on the way back);
  - isotonic at 25 and 50% MVC;
  - ramp and plateau at 10, 25 and 50% MVC (3 to 5 a level; in the files the target `Memory` rises
    from 5 to 10 s, stays at the level from 10 to 30 s and comes back by 35 s);
  - sinusoid at 10, 25 and 50% MVC (0.2 Hz, from 0 to the level, six periods from 5 to 35 s).
- Channels:
  - Fine wire (`fwEMG/Sxx/*.csv`):
    - the columns are `Time` (s), `Torque`, `Angular Velocity` (°/s), `Position` (°), `Memory`
      (the target, in %MVC), `fwEMG 1` to `fwEMG 4` (mV, four fine wires in the tibialis anterior)
      and `Synch`, at 10 kHz (the `DFMVC` and `ISOK` files at 1 kHz, `S07_DFMVC.csv` at 100 Hz);
    - the channels end before the end of the file (at 15 s in `ISOT_25_1` and at 38 s in `RAH_10_1`,
      in files of 85 s), and the remaining rows hold only `Memory`;
    - `fwEMG 4` goes from −6.08 to 6.08 in all 26 files of S01: there it is a square wave between
      −5 and 5 (more than half of the samples at ±5), not EMG; in S02 it is EMG;
    - the velocity is clipped at about 127 °/s (126.5 in the files of S01 at 300 °/s): the article
      gives 25.575 °/s per volt and an output of ±5 V, so 300 °/s is never measured;
    - the `DFMVC` files hold only the torque and `Synch`, and the isokinetic ones only the torque,
      the velocity and the position: `hdEMG_Data_Directory.xlsx` says these files have no fine-wire
      EMG.
  - HD-EMG (`hdEMG/Sxx/*.csv`):
    - 134 columns: `Time` in ms (a step of 0.4883 ms, that is, 2048 Hz) and 126 channels of the grid
      (`MA1` to `MN9`, 14×9), in µV;
    - and `soleus_proximal`, `soleus_distal`, `reference_medialEpicondyle`, `torque`, `trigger`,
      `angular_position` and `angular_velocity`, all in µV according to `HDsEMGmetaData.docx`.
- Force or torque: yes, in both systems.
  - In the fine-wire files, the `Torque` column is in N·m in `DFMVC` and `ISOK` (as the article says;
    the peak of the `DFMVC` file of S01 is 49.6 N·m) and in %MVC in the other files.
  - In the HD-EMG files, `torque` is in µV of the Biosemi and becomes %MVC through `((µV/1e6) × 5 ×
    Scale) + Offset`, with `Scale` and `Offset` per subject in the sheet "Isometric Scaling
    Factors", followed by a 5 Hz low-pass Butterworth filter.
- Used for: issue #100 (section 23 of `MODEL-NOTES.md`), the torque and the fine-wire EMG of the
  tibialis anterior on the plateaus and the sinusoids, and the maximal isometric and isokinetic
  torque.
- Reader: `pyremoto.datasets.load_bradford2023` (issue #142), which checks the files against the
  table below; `python/examples/ankle_torque.py people` measures the people of section 23 of
  MODEL-NOTES with it.
- Problems:
  - the record of 2026-12-14 said that the soleus was the muscle and that no file gave N·m: the
    article puts the four fine wires in the tibialis anterior, just proximal to the grid (the HD-EMG
    files add two channels named for the soleus), and `DFMVC` and `ISOK` give N·m;
  - the script `load_hdEMGcsv.py` labels the time as seconds, but the column is in ms;
  - `hdEMG_Data_Directory.xlsx` flags bad trials: `S02_ISOT25_3`, `S04_ISOT50_3` and `S04_RAH50_3`;
  - `S05_RAH_10_1.csv` names its torque column `1 %MVC` instead of `Torque`;
  - in `S04_RAH_10_1.csv` the target stops at 8.6% and the channels at 9.3 s, before the plateau;
    `S04_RAH_25_2.csv` and `S04_RAH_25_3.csv` hold a target of 10%, not 25%, and the torque
    follows it;
  - in the isokinetic files of S02, S05 and S07 the torque also passes 30% of its peak between the
    movements at the set speed, where the speed stays at or below 35 °/s (in some, negative: toward
    plantar flexion);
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
| `fwEMG/S02/S02_DFMVC.csv` | 4,063,373 | `bf90f5b29c44ea7b1df8e6f555318df7` | `3967445a74ec1961784131093d1705bae5d909c7d4ee7c0c4c7aaf23a633b684` |
| `fwEMG/S02/S02_ISOK_30.csv` | 2,275,563 | `8e2d4138cfa95007f07b0630667037ba` | `e1888449daf2570d424e488f426e72dc0f87d919217c3703f9b5cb5bd8aba0b1` |
| `fwEMG/S02/S02_ISOK_300.csv` | 1,652,682 | `a559dec50239d14102ec503a61c23206` | `237464c6a0753bbf1e8df77c9b1d9acceae8baf69a6fceb93e16781699c2c2bf` |
| `fwEMG/S02/S02_ISOK_90.csv` | 1,433,525 | `31b49732541bac4f35a3c4aeeaaa839e` | `a7433d4ec353c11a430099f3ba74068f1db0e0bde789bf043e30e16941077eb4` |
| `fwEMG/S02/S02_ISOT_25_1.csv` | 27,023,807 | `518f801a79e8c10c0b9c2e54b29c2b1c` | `377dd0d0eba84b4038d81d946626a072150d3e3360c9ffc00dfc3e55f3a9258e` |
| `fwEMG/S02/S02_ISOT_25_2.csv` | 26,602,948 | `80192741edc47098b49c574204873c77` | `45a35353ea0ddf5108e2746ae4b7babc0b4629a4a21bce2ada03f365542d3d3d` |
| `fwEMG/S02/S02_ISOT_25_3.csv` | 26,614,619 | `a345e950620b23f58d2a2a260fb8439f` | `8b4772db553db0c3a315d4104a509a1c7575ec7c881b074382d52291d4792642` |
| `fwEMG/S02/S02_ISOT_25_4.csv` | 26,570,065 | `ee8b4e093fe436a25cdb77f6d1a1152b` | `bcaad969e43897a2bbb2c5203dd56df8fae3e51b8881d58bdf42a864aa81dcb2` |
| `fwEMG/S02/S02_ISOT_50_1.csv` | 26,628,630 | `07f9c878e2f0b5f6e22472e978588d58` | `5da9715cdec89ce5b621df58198ac0608e51ab07f1c94d00579fe39694ae2c57` |
| `fwEMG/S02/S02_ISOT_50_2.csv` | 26,626,105 | `f36b308256ce630d3419e9eb7c62b7dc` | `f06726d954b40995c0f02b2c94ff9fdb3c4570c6a5fb3ed83eda8ed305a903d1` |
| `fwEMG/S02/S02_ISOT_50_3.csv` | 26,668,781 | `2a2e7f6a4264bef5035ba83b0ee10968` | `c1452f23cdd6ecddf7ede5dec24c1c01087b32ce8dadc448b43ea7a0bc777ea6` |
| `fwEMG/S02/S02_RAH_10_1.csv` | 30,095,558 | `1a90a17c4a5d3620b21ea90845a54300` | `2f8fedacfcb10923a190e81b668623a154a8408c9da59d582e0101d575c880de` |
| `fwEMG/S02/S02_RAH_10_2.csv` | 31,205,650 | `c5ca71b5edcd2dd6c0c5bde4481597d9` | `74229686679b577ed1439fbaf93398cfe78506edcf8a8fe9ac55aadb7a9a0bd9` |
| `fwEMG/S02/S02_RAH_10_3.csv` | 29,932,308 | `eea1ce3e99e4419a53e2c7a09d7f84bb` | `7f4e023a0709184d699d193aad0316741414191613b559b59688b681c7f895b2` |
| `fwEMG/S02/S02_RAH_25_1.csv` | 30,368,084 | `fc9e0aeca0e6aca25bd9e8858d09d0e7` | `2e306a7f0e1436bd65bb0f6eb69d236783ea30cd2284fc8ef54879d0ccc60ca8` |
| `fwEMG/S02/S02_RAH_25_2.csv` | 30,561,408 | `d6074fbe83ec3c1f8ea241a4b7f1ef99` | `72a5abbcf5f25068770ebec5b9206197818569f95f534beb3bf6acd0ad060e05` |
| `fwEMG/S02/S02_RAH_25_3.csv` | 30,217,941 | `0c7b20aec3aabb6c03861bca6fcaa559` | `d2bf3174f9a6a165a7c412afe1d3586fa1e35603b0fe5f73e288bd66eb4b294e` |
| `fwEMG/S02/S02_RAH_50_1.csv` | 31,011,723 | `4c55de0bbd6bf1dcb40fc802f7d1a558` | `6df9a8d2b03f81d71601fd9ffb200951a462a902c285759addebe7dd29723d3e` |
| `fwEMG/S02/S02_RAH_50_2.csv` | 30,422,121 | `91f87161abbeafafebfd6db291823a73` | `91ed24e3fc31b11c2123d4d1360e3028532cce9f51cca1b5478531df197eef15` |
| `fwEMG/S02/S02_RAH_50_3.csv` | 30,658,597 | `1c13d02b7a4176ead3de736eed699c8a` | `2e1baf02091cc961652d4aadb1a2b73c058a7bbcc743dec0fe03fc953fe4056b` |
| `fwEMG/S02/S02_SINE_10.csv` | 29,889,073 | `3dc4348ae717e25440fbcdd84163f5a3` | `3377691f4558bcd51accb1963a06b1dba35b0d5c6477b6b2ab560a4137a096de` |
| `fwEMG/S02/S02_SINE_25.csv` | 30,310,954 | `70fb89c51b4059ab3675161c8aaaee83` | `7ac9b862e1ac51f028bef2a505fdc4ed24f2e04409ae991768905622e67fe9eb` |
| `fwEMG/S02/S02_SINE_50.csv` | 30,276,011 | `5eb51c68192bbb3468bf97b74cefe151` | `3e935e0853082d15eda457edefe909113677adabf37101417a6a05ca24ac31af` |
| `fwEMG/S03/S03_DFMVC.csv` | 4,339,082 | `88401414967618ddddeef6b1c6aa1fa1` | `cc398725e9823dcf9cfb5cc02599edd0b5933749db8dfa55aefa51dbbca84b8d` |
| `fwEMG/S03/S03_ISOK_30.csv` | 1,712,298 | `0e7cb0b0b659f817f16c0564302a8a38` | `d3a151fa1dad1c2959ffeb3f2d66abceaa40e5db9a1344483b1ec6dfe1db5f5b` |
| `fwEMG/S03/S03_ISOK_300.csv` | 1,315,829 | `2d5cf6c0001eedc34360b68555e497ee` | `ad6711f09642a4e39f8c08d160fab2630f6fdc4fa21365afe82b8a7e1bd3613a` |
| `fwEMG/S03/S03_ISOK_90.csv` | 1,503,650 | `c43ad56556bdfd0a16606291ede51a74` | `d8436d5d3e8b9c0c0320b7c637bfc7abad91e63675297189d17c48e2ab1313d4` |
| `fwEMG/S03/S03_ISOT_25_1.csv` | 28,037,409 | `a9b1addd50f710ac6513f35eb8373f52` | `bba513ef41a63e59168c039ae624774ff7d430472ab0166e69bca22483956ada` |
| `fwEMG/S03/S03_ISOT_25_2.csv` | 27,606,001 | `e22620f58f654d2167e8d62c6931fef9` | `3877602521b22d041539eef87d394eef54334904f9b1ce4792716d7bc71fee51` |
| `fwEMG/S03/S03_ISOT_25_3.csv` | 26,061,903 | `92b1a4b620a1fc8e198f37ee826c34fb` | `04f300f2fcb98627dd89a717678d5832d11c4f4a4218c2f757d689dee3310f5c` |
| `fwEMG/S03/S03_ISOT_50_1.csv` | 27,309,440 | `d4742f37a716b3aab3b8fd73e8024905` | `300b03ec00a2abf7d9c0b95274ac93e02d95d72350aaae6d951f7cf9eeface28` |
| `fwEMG/S03/S03_ISOT_50_2.csv` | 26,367,396 | `abff9f0a7b5f4a06359c560c04c1e4e5` | `f5d6c59bfc11d434a02db9ad32ad821722135f1fd1ff59a168ee6531cf348bb0` |
| `fwEMG/S03/S03_ISOT_50_3.csv` | 26,768,645 | `78b6f107e78f02492a8274a9680d9914` | `2253e3e25d944c62c376336daf11004c02e3c5f461e65c382d900d4dd82f893d` |
| `fwEMG/S03/S03_RAH_10_1.csv` | 30,093,219 | `d51c0561d786c6a6f3d4f14aa1e9ecbf` | `76ae17880bf6c41321a4afe6b00bb4808efab4e8051f124b5083b732311479ca` |
| `fwEMG/S03/S03_RAH_10_2.csv` | 30,724,348 | `800516ee31072efafed63d30a168169a` | `ebc67aedc0f34ac47a2dad1815ca4d0c766098a6c93c03d872ca1f9b2884d8ea` |
| `fwEMG/S03/S03_RAH_10_3.csv` | 30,445,489 | `1c30a4998fbf7482588e97ca42b752f0` | `8af535c6711b7c549a836fb5508c3823409524013f7b0ed5e2905748232ad3c7` |
| `fwEMG/S03/S03_RAH_25_1.csv` | 30,550,928 | `a269fe24c91b6d85834525df6b49a8e1` | `6e7c1d7c9a46a6d2c19bfcac1e12a3b55d717892876e98b289f736543952e7a1` |
| `fwEMG/S03/S03_RAH_25_2.csv` | 30,551,796 | `92d90625858e201caff68b34a16d92f4` | `88d3872ff6ab8e6b0e84484f41767fd1d1bf4b7c13574107b4107b01fb34c6eb` |
| `fwEMG/S03/S03_RAH_25_3.csv` | 30,736,241 | `f457c5934f07efeba237d50243a756dd` | `d78b00b7db97462bc4b3e0fe1e62c828c11f4ad6c627d54f06be83c57836f2af` |
| `fwEMG/S03/S03_RAH_50_1.csv` | 30,993,683 | `67ab9c39818ff807dc3b30907e787ae7` | `22fcb170904e24d74986ed8eadcb5a42e7714034d6f24d417bce19d27a69e6e6` |
| `fwEMG/S03/S03_RAH_50_2.csv` | 30,528,244 | `66acc23e7f56db0f632c15677bf94a48` | `a6137a1177ea9365956098ca1841580b0e5aa6a1e520b5e4434d1ff4cd2f2ca4` |
| `fwEMG/S03/S03_RAH_50_3.csv` | 30,525,630 | `853bf426af3101f13e162d74126ebe78` | `c8cf435af645ddb5bfbdc519ddab55ad822b97744154365dcd995d296840c96d` |
| `fwEMG/S03/S03_SINE_10_1.csv` | 29,669,921 | `f0b7edf7bcba44f14edf71a5a81c96a9` | `b657ef0c3f5dc2a13a84aaa9db78c2cb226967585748a830a7875801af582720` |
| `fwEMG/S03/S03_SINE_25_1.csv` | 30,252,494 | `2ac75059052cb9530fa1efd42f937fc8` | `325aa1a8d582cdfd5c15bec14c84d7ad48418f4d6d0f7bb8d0a9a370e26c9387` |
| `fwEMG/S03/S03_SINE_50.csv` | 30,279,061 | `bc716d00049246e7f962b1580478d640` | `a3965cf7a7035f30bb871210b072c05c6bd0e1b303b0b1b254fd807052acc06c` |
| `fwEMG/S04/S04_DFMVC.csv` | 3,980,254 | `43a6b7eb807776962d937c73a6302828` | `e98fa2a46672f0b6bbaeee12655eb7c32b9439ae1a5b47df4b7adee6db86c64c` |
| `fwEMG/S04/S04_ISOK_30.csv` | 1,806,967 | `2f8fa6611096f9d7316fd3180112937b` | `7588d9e2ba614cfd382fa602ccb26939420fbbfbbc8afa93311cda1143cca827` |
| `fwEMG/S04/S04_ISOK_300.csv` | 1,435,558 | `fb785364f822bd2b0d7c34df1d6973d6` | `026c53f0f495e2f71762f66500c551286ff649e8133dd98a363e8c96da29f798` |
| `fwEMG/S04/S04_ISOK_90.csv` | 1,349,335 | `5a1d9f74cc0f57acdaf0e530c062ee03` | `44c09f264e0f76aa112043e860a0fa08c88194bb7e2da2c57d264f70e91c5f20` |
| `fwEMG/S04/S04_ISOT_25_1.csv` | 26,779,119 | `54f72e51a880a40f4006c06877a0d513` | `a20877d7493e587ffb833e4dae446603c8167b144eceafcf8b9b88fb9be63537` |
| `fwEMG/S04/S04_ISOT_25_2.csv` | 26,573,173 | `4b2653082773d45f012630be93f81616` | `029f63f4a6281243567da716c958ee137a81f90e95b118b241ad099cc28ce6c8` |
| `fwEMG/S04/S04_ISOT_25_3.csv` | 26,453,063 | `b3c6ee922586a470a0794a32b21032a4` | `8a50dcf56d7a437ceeebc98154f9c4d9d06c5aa9d55cb19532d631bc61a7809c` |
| `fwEMG/S04/S04_ISOT_25_4.csv` | 26,675,707 | `5c293dbbc37f0616cc8fa6501a17f58a` | `875ff84835d3ae7c3ed2294ab1e27505d1e63fb22edd8804445c221ea99a6ca6` |
| `fwEMG/S04/S04_ISOT_50_1.csv` | 26,916,922 | `e8c664562da980f1d28811d383407b94` | `a48146b15d111811c9647289f4f91aee6f77bbe8ba8f212dcffcf2636149e399` |
| `fwEMG/S04/S04_ISOT_50_2.csv` | 26,283,165 | `b07e5d48ce16df9adc547b688a9bcc8f` | `032d0f8ea6ba9abeac00782184339923ed2dabee5896167daff539aecbb7209f` |
| `fwEMG/S04/S04_ISOT_50_3.csv` | 27,064,089 | `ee1f7cc72813dba38f7e27feca89b600` | `bdbd0581d2f18a084aa095f8c577dbb1556d3a947c30efc754af6c168a2595a3` |
| `fwEMG/S04/S04_ISOT_50_4.csv` | 26,380,799 | `39d0f500e1ca4e1663a11c20c1d5a7f5` | `622c5a06bbd5172b45d9d01a239915f781c5421f4ca5fc2cd18d3cfbeba7daa4` |
| `fwEMG/S04/S04_RAH_10_1.csv` | 7,271,038 | `4d6bfdebd652e7e211668967e4374061` | `0a24e96c3fefdf1f3af26db43097ae04a2d53b822771be83847cec9bfad1a7aa` |
| `fwEMG/S04/S04_RAH_10_2.csv` | 30,648,907 | `32a8ca33828bd131c3ffd431cd83f95f` | `7fb6e2c18668eb6b4f9e9f55abb888c9d099ef64d12cd9759a1ab6367cefb8af` |
| `fwEMG/S04/S04_RAH_10_3.csv` | 30,438,625 | `bd3a4029733c43a7896f6fb314ed16c4` | `f00425a1f1498212923abde8389475b4a6e4a0c0cc4b8ee8711cd6d0aabcf141` |
| `fwEMG/S04/S04_RAH_25_1.csv` | 30,732,740 | `3bc65ff4c60be754341fe8f625ac656e` | `f1ff54fa17e40fd697b4925ace4a6051381a7aa4ce9dcb5c8d265fbbeadb54f1` |
| `fwEMG/S04/S04_RAH_25_2.csv` | 30,130,293 | `a3fada179e5f3ec982cc13736bc519bb` | `9319eac17e11fbcbee855437dd04c0e58b63cb64ec13f450951352a3caf52595` |
| `fwEMG/S04/S04_RAH_25_3.csv` | 31,717,766 | `c5379c3c66b127a2afee273a29e09aca` | `d356e1769612939859ac8c2b1967fc386a22471ed489464206ae2a9bf95df053` |
| `fwEMG/S04/S04_RAH_50_1.csv` | 30,349,151 | `662bc1114c7844abc9bf4862d1905a85` | `2f4464a0b95f76018b2fc16ed5b3416da0a47c0ae1afdaaef9ddf057fe59444e` |
| `fwEMG/S04/S04_RAH_50_2.csv` | 30,584,299 | `0b040dabc6b28cd7787d928c0aee70ef` | `1bd208203bb8c2c5c83e451086d0aad88449951a09b086ad4973cdb38b095bbe` |
| `fwEMG/S04/S04_RAH_50_3.csv` | 29,418,416 | `35576fa3192448182d7524d8dec54f3b` | `dc4f3915818b3bf7beb2d9a754d56c402f72ca59e5d4f95abb32aca882145b8a` |
| `fwEMG/S04/S04_RAH_50_4.csv` | 30,084,470 | `9577683b1728d613215898babd5af3b2` | `a8ed63ab3ff433c5d30dc59974b4cad408552b6883f906bb9b9ada01f64e4e44` |
| `fwEMG/S04/S04_SINE_10.csv` | 29,834,091 | `9c3a75277157095612d6f4a30c1148ce` | `1eed947b3f6eed13793f7eefe56b41a70bf2f9bd4719dfe3958f1d5437c3ea35` |
| `fwEMG/S04/S04_SINE_25_2.csv` | 30,157,079 | `2fc0a475ef0fcdd4224ddd3c1cd33110` | `51a8b1e2550aa5ecff0a41b6bdd1c53082d725033fdfa54bbc8ed525de7d8487` |
| `fwEMG/S04/S04_SINE_50.csv` | 29,946,871 | `b9e1ed826deb4217d36e609bba734b59` | `1fe5c84ee30ba0429f57a0f77b990fad545d938b9d09688a81d6027ed7c0f084` |
| `fwEMG/S05/S05_DFMVC.csv` | 3,828,981 | `fed196279ca0d022ab200a756124e5c8` | `c012d1ea5c09b63476038249b66be0b3ae9bb5df9ca43b001c0575d7225eaa11` |
| `fwEMG/S05/S05_ISOK_30.csv` | 1,782,281 | `29ec083e516878c06c5fed94b0229654` | `3b10c3f1ae5747add8831a81a4e7d7af81e5b144503167ec1169702aa5c62c2f` |
| `fwEMG/S05/S05_ISOK_300.csv` | 1,299,124 | `a23cbb0c3c17e812ad2cb510804f6659` | `2def5fc26bdd70d0151a946979148288dc000bf6ec62e2e971a7bf8504b36c01` |
| `fwEMG/S05/S05_ISOK_90.csv` | 1,470,060 | `87823cd4d2322732a944af6d91f3dfac` | `0efe9c776dda0a7a17f74509495780e346966d5c2796f417975d52a0d9945c7f` |
| `fwEMG/S05/S05_ISOT_25_1.csv` | 26,951,773 | `1932bd5454975ea4f3840b89c8224cf0` | `5d4a4871080b4ad46785093cbe6aa6a543bc4c2c03bdab1fafb1bc115950cd85` |
| `fwEMG/S05/S05_ISOT_25_2.csv` | 26,753,271 | `96b62ce7ed984463abc1f9d8e67b374a` | `4fb459f0bb9a1763f559aab1a4ca8d2e1b43da93553153f9aafa310a53a31a8c` |
| `fwEMG/S05/S05_ISOT_25_3.csv` | 27,857,311 | `31a23960f250640d977245a237312d37` | `ef6914c22a92d4125ef67a33e2216610cd619b2b01ab819c696bc703a92a8737` |
| `fwEMG/S05/S05_ISOT_50_1.csv` | 26,619,032 | `1eaf9943b83732d966b8c3a199bdbdc9` | `81db5d33a1b29e6739b48e6862a7fc490d1c0e01c4262d6d3b90fb69f571b427` |
| `fwEMG/S05/S05_ISOT_50_2.csv` | 27,154,168 | `11f891b6052ab550971a11347cdf2c59` | `1fa922aebe473ef998191e52e86a393cc507995b8e61e573ec8dd1e5e8232a3d` |
| `fwEMG/S05/S05_ISOT_50_3.csv` | 26,732,319 | `bd937a861f66fb8f131fe9800c19298d` | `083fd358d8f9831666fa25290eb07b630052a6771c171a28f70482afe728c00c` |
| `fwEMG/S05/S05_RAH_10_1.csv` | 30,560,931 | `33c6f92fffe8f883f2799210588f83ce` | `e278323336966eb7f60b1e3c4f40b2a1dc19a913612a859f93cec935ca6e64f1` |
| `fwEMG/S05/S05_RAH_10_2.csv` | 29,921,665 | `8a1ac24c312ab907a14c3e1e835d2130` | `3db17ca17ede6174010ea94248e19b076f86a9ac8948988e056ced29af31266b` |
| `fwEMG/S05/S05_RAH_10_3.csv` | 30,236,793 | `0d3722e335c7efe18740431994fa3630` | `5bfcf52ac390ed6c91925f59a65275fe56f05dd93f0ef8d0f7cd98bb186d9265` |
| `fwEMG/S05/S05_RAH_25_1.csv` | 30,736,901 | `dbd2f1dbca461454daa2b105e52ea094` | `0b3644265d2ff2e84cb69d656dcb6d94c0efed2a98abb5e5d552c4bede80fc59` |
| `fwEMG/S05/S05_RAH_25_2.csv` | 30,265,774 | `25605623b04bf983ac195015f2674561` | `b7f8e48fe704fb9563041c65a5ff7d6cd6757abe2c748d3b1425f247bedcab5e` |
| `fwEMG/S05/S05_RAH_25_3.csv` | 30,173,804 | `9740e795f1370350d0e2c703c8fa0035` | `ea613b43c7f4a6896b111941a7fa3596b8c96d00b9a1d30766766146e674ae94` |
| `fwEMG/S05/S05_RAH_50_1.csv` | 30,335,283 | `9bde369a2efe031e18ec967cb4929efb` | `30c748c16de42033b0da32b8dded516cc34997361bcdd34f2d756e258d89bf5c` |
| `fwEMG/S05/S05_RAH_50_2.csv` | 30,438,282 | `091203507f94c5459f5194d453020490` | `1f2aa029547cd9cb0dcd745477d13bb266c2c8ef771e4441979ba4fdf6d7e8fb` |
| `fwEMG/S05/S05_RAH_50_3.csv` | 29,896,748 | `834523afe9996a63552a6a0140d4d0c3` | `e9fb428a37e033208a2629e48cc8f9ec53f27300636681f82c68c01ec814dd5a` |
| `fwEMG/S05/S05_SINE_10.csv` | 29,955,099 | `dea8243430bf17515082c14e299c5029` | `18e028e2501d57e0043ae8574ad92daff85265cabb30d00668027d8740b0a771` |
| `fwEMG/S05/S05_SINE_25.csv` | 29,892,971 | `e9546bf13b2c7c46dd7a4dd97aa4029a` | `bd6f300e8b57c65bbcc70d0d82efa2e58d39645a45da91530bb9e4b7eedb8eaa` |
| `fwEMG/S05/S05_SINE_50.csv` | 30,170,112 | `1ab2af5a6076386d2504ca2482048186` | `5dab958358f51f33cc45fe82121c3ca8d3714d828fca638fd7813bb7a0cf21fa` |
| `fwEMG/S07/S07_DFMVC.csv` | 392,047 | `29336014d80d2ed60267cbf460ae3d44` | `f9f43db7cb4b45e06217585f1ff1485d992ccaf0973d727f1ccf3e144e403581` |
| `fwEMG/S07/S07_ISOK_30.csv` | 1,908,836 | `bdef9f2ec9d4fe524375844ee2ee9d67` | `79c24b020e5023b79f2e24be2c27e4711549c6c764364b797891f86a3b3a7899` |
| `fwEMG/S07/S07_ISOK_300.csv` | 1,979,212 | `fc75eb45e61f10154ddf099634e30f0f` | `94e0f4bd39fdcb6cc4cf5665273f27cc5afd477da85a41289dd4040df73903eb` |
| `fwEMG/S07/S07_ISOK_90.csv` | 1,726,209 | `4f347d6d20244172bbd00a61a4fcd359` | `b4ac998f18f1ffa785f201526e46aef05d0fe6f28466150a0a4fcd7128926109` |
| `fwEMG/S07/S07_ISOT_25_1.csv` | 26,580,415 | `cce8672c207bfe7410243be90307f994` | `030f470bca836781c761b07f1dc175a811fe6ac87e560cd29d7713e59ba53909` |
| `fwEMG/S07/S07_ISOT_25_2.csv` | 26,458,382 | `a275a02d886e601d026c07c2275ed08d` | `21183f7716f83166a92e022e7193f260283110a1bf8aa06f6013c562f4302972` |
| `fwEMG/S07/S07_ISOT_25_3.csv` | 27,569,527 | `86a6576865bd6cb1c1cbc8b6cd9c4a26` | `41731ae1dac1df8c09ba146c6dd90375b99ddf5d2745969458385602ac83bab6` |
| `fwEMG/S07/S07_ISOT_50_1.csv` | 26,823,863 | `7b6d0149a85c70297875ee5d6dc5e936` | `8a4c745171dfd6243d6b915fee73357560a2e2336e82fca4eaee51edf5abf581` |
| `fwEMG/S07/S07_ISOT_50_2.csv` | 26,960,648 | `6543aa2053189f838b472bdb5b28a704` | `b8a8d504313b9deea452d18fc328804b8577ba4cb382fc2626b1132ca84ef81f` |
| `fwEMG/S07/S07_ISOT_50_3.csv` | 26,706,907 | `bdf7e8ebd177a886ae8426082a60be5f` | `8c8cf7dacaf328472f5ec7d5f376d43f9c9468994e8cf34c6d6fea6dd5ef39c7` |
| `fwEMG/S07/S07_RAH_10_1.csv` | 30,420,706 | `1bc1747d6d640a1fb87130f2bd036af9` | `517d7e3f74f5ebdec50a8e5f245960c397ee86cad58e58e853c677036a0010d9` |
| `fwEMG/S07/S07_RAH_10_2.csv` | 30,610,440 | `2dfc10246e73f9ed5769aad868a50d03` | `db203d68d6c4091b02a0b9313887f3f051b3450d3313d6a49d5afb80ca8f8ca2` |
| `fwEMG/S07/S07_RAH_10_3.csv` | 29,901,672 | `7dc547235301f3b7c8281ce053331301` | `5fa86a0f5ffd720db58530f0fb63890aed8d8dd548caef46527dc1e046e344af` |
| `fwEMG/S07/S07_RAH_25_1.csv` | 30,423,420 | `a4e102aa4ffb620e5c1a2a3e1b88c25e` | `321b4fd4db3b2dfafbc221dfa55f0c89aca0e8ae26252f2f8154b50c69d93859` |
| `fwEMG/S07/S07_RAH_25_2.csv` | 30,763,312 | `e20f3931437606f5ad6418cc0e9d0484` | `41928ce534571de5da5fe9c44dc08b527c7cfd285c9e1958e9443224ac99a4a6` |
| `fwEMG/S07/S07_RAH_25_3.csv` | 30,740,960 | `6cbdbe9bfe35a138fb0d3862e71288e7` | `3370117bcdcc99330e6d1b7645f4fbb55b77b54e4bb92c244df7e4099a4cbc51` |
| `fwEMG/S07/S07_RAH_50_1.csv` | 30,413,165 | `3fa38c3f998f4c4cc3cf79471a8187b5` | `528ae8325568020b1e14ecbb1ee20486280bf082ba0494e2413d36a7b2d20453` |
| `fwEMG/S07/S07_RAH_50_2.csv` | 30,892,156 | `bf4a9c054fe1ea9478a4d163b6c2d00a` | `e1320bd7a82948a702163866f8adaa1fbadbed02cf084d9ec73b0bfb9d8e0230` |
| `fwEMG/S07/S07_RAH_50_3.csv` | 30,490,503 | `8133d136528f0612c444ffa4024ef989` | `9993b848a037d3f33fa3c74f288bc5aa033442c87109fac540916cca10671036` |
| `fwEMG/S07/S07_SINE_10.csv` | 29,839,276 | `516cb66c26e38c7099ebd4cfd49126da` | `0cb827d08ce43ef3f0e362bb805b818d71c43466ba317463af2d4af1e8771149` |
| `fwEMG/S07/S07_SINE_25.csv` | 30,440,289 | `87c70debdac36434fdb60fef43b7585e` | `79c8d03968ac35e9d362da532110fcc135f7a94133ac8a62f0190c200b7159db` |
| `fwEMG/S07/S07_SINE_50.csv` | 30,470,804 | `2b269f49d673ef8b0506c34a2500334b` | `0b8c90bebd75e98651f16809aacb34f10792be04a64fcb28db881819d017053a` |
| `hdEMG/hdEMG_Data_Directory.xlsx` | 33,288 | `9ffdcb8775830895916e04c47b6e9f61` | `b7a84145f09bcf308ff0b005096048700d609afdd24e0d45ecd94b469525e8d0` |
| `hdEMG/HDsEMGmetaData.docx` | 13,573 | `689671c0a482bbde1b95611a01cd8eba` | `58d3e4f9a0a21f24e1500b7cc5a6377c84be8f3c5205c4127d7cfc5e8b354967` |
| `hdEMG/S01/S01_RAH25_1.csv` | 218,320,621 | `aaa28e8df7a7131e88d461985c936b15` | `df9d00903a17a76043cccc7e21f3df6b9b0848b2f3daf97724f96f5fa9c27b02` |
| `Instructions and Values for Biosemi Torque (uV) to Biodex Torque (%MVIC) Conversion.xlsx` | 13,854 | `fc85b4c437a69d997ddc543b844a849f` | `1f5099412779e06406f1694a4f55ca4661041d26d8eddd00fa1b9b87d7752feb` |
| `Sample scripts to import and visualize data/load_fwEMGcsv.m` | 1,067 | `f0a90133ba7afe13e17434adc0d999bd` | `299cf0ad356d42c653388ed00c97fb586e1411ce62178e06a7346353d571b36f` |
| `Sample scripts to import and visualize data/load_fwEMGcsv.py` | 809 | `40e7a43541d6101bbcccc0ec3895491e` | `3268af258a8936fb77daaecb5a6814b3238dbe95522354109cdf30fc4f8fcea6` |
| `Sample scripts to import and visualize data/load_hdEMGcsv.m` | 3,305 | `ce26649e9509c3b6c60c183ba15c25db` | `7bfaa32b944a53cac24b0ade004980d8e7632b6c7d594e59efc03aa371bb4595` |
| `Sample scripts to import and visualize data/load_hdEMGcsv.py` | 1,095 | `6707a6d0166be99f2e26d52ca391dc7f` | `edd6f2b328e94d9ad669eab73fbb5d3777982df03d5164ac042ef2954522783e` |
| `Sample scripts to import and visualize data/readme.txt` | 119 | `4ebafddc7b6ff9b9ac581547e6300742` | `43fa54ed3509bfdbe4b62937d7e787e46e97d8ca59bf4aa4be1872cc25c3f186` |
