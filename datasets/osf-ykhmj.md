# OSF ykhmj (posterior root reflexes by transcutaneous spinal stimulation)

Record of a public dataset, inspected on 2026-12-18 for issue #110. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

- Source: https://osf.io/ykhmj/ (an OSF project of Krenn et al., "Characteristics of posterior root
  reflexes evoked by transcutaneous spinal stimulation with various pulse durations"; no DOI
  recorded). The 12 people are those of `datasets/krenn2026.md`.
- Downloaded: 2026-12-18. Only the 89 files of pairs of pulses of 1000 µs with the unipolar
  electrode (`*_TSS-UP_PRD_PD1000us_ISI*ms.csv`, in `RAW DATA/Session 1 - UP1/` and
  `RAW DATA/Session 2 - UP2 BP2/`); the other 341 files of the project (31.3 GB: the pulses of
  50 µs, the bipolar electrode and the single pulses) were not downloaded.
- Licence checked: CC-By Attribution 4.0 International on OSF / no DataCite record → CC BY 4.0.
- Files: 89, 3.42 GB; the md5 published by OSF matched on all 89; their sha256 are below.
- Format: a CSV per participant, session and interval, with `,` and a decimal point, one row per
  sample of a continuous recording (392,317 rows in the file of `ID01` at 50 ms in session 1). The columns are `ID`,
  `Session`, `StimConfig`, `StimProtocol`, `PulseDuration_us`, `Time_s`, 15 EMG channels in µV
  (`AD1`, `RF1`, `VL1`, `VM1`, `PL1`, `TA1`, `MH1`, `LH1`, `MG1`, `LG1`, `SO1`, `RF2`, `TA2`,
  `MH2`, `SO2`, each with `_uV`) and `STM_mA`. How to open: `numpy.loadtxt` from the sixth column,
  or `pandas.read_csv`.
- Subjects: 12 in session 1 (`ID01` to `ID12`), 6 in session 2 (`ID01` to `ID06`). Intervals of
  25, 50, 100, 200 and 400 ms, one file each.
- Channels: the 15 muscles at 4 kHz (a step of 0.25 ms). The recording comes in segments, one per
  intensity, and `Time_s` starts again at 0 in each. `STM_mA` marks only the first pulse of each
  pair, in one sample that holds its intensity; the second comes the interval later. Most files
  hold 12 pairs, three intensities with four pairs each, 5 s apart; those of `ID08` in session 1
  hold 22 (11 intensities).
- Force or torque: none.
- Used for: issue #110, the depression of the posterior root reflexes by a pair of pulses, against
  that of the simulator, in MODEL-NOTES, section 14.4.
- Reader: none in pyremoto.
- Problems: the five files of `ID09` in session 1 are named 100, 125, 150, 1200 and 1400 ms. The
  spacing of the marks (5.005 s plus the interval) and the place of the second response give 100,
  25, 50, 200 and 400 ms: a 1 is prefixed to four of the names. `ID08` has no file of 25 ms in
  session 1. In the file of `ID03` at 200 ms in session 1 the spacing of the marks is irregular, but
  the second response comes 200 ms after the first. The suffixes 1 and 2 of the channels are not
  explained in the files.

## Files

The files that were read, with their size in bytes, the md5 published by OSF, which matched, and the
sha256 computed after the download.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `RAW DATA/Session 1 - UP1/ID01_1_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 55,556,574 | `57f33399cf7cdf47346ad7719203b67b` | `2ad5e55eaf0391ccf16801b1658047f5d5a77a151cda548dd465b7dd636f22cc` |
| `RAW DATA/Session 1 - UP1/ID01_1_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 50,068,720 | `a6eb662a14183a004f4c59aea0155675` | `86af5c81256c3952e077a09b33c05434f36e0796712c73fbe377ad5303981303` |
| `RAW DATA/Session 1 - UP1/ID01_1_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 41,366,722 | `a7953d25d76574b43054b185e219351f` | `7f3210fd474ccbe56e265df5a7735d2395490e820363734c6dcafca38d2d33e7` |
| `RAW DATA/Session 1 - UP1/ID01_1_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 46,264,303 | `62a4377c56006724b6e464955a34742e` | `9d77d04bbd17d2eca52f216b4a1e388fd7dd79d120cf699583d68bef7cd0d810` |
| `RAW DATA/Session 1 - UP1/ID01_1_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 42,600,594 | `a774a4147f5e359b285dd98e4791e4f8` | `845aae15f2bb94f5590ed9e869b6b6b0f6b9c92ebf5846c455d86c326c10833d` |
| `RAW DATA/Session 1 - UP1/ID02_1_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 44,997,529 | `04c21c3facf123cdb84bd31992050179` | `860fe22e95f0a19e7456844ae75607cd4bc71b215a5163240ffb9e6bbdc7b152` |
| `RAW DATA/Session 1 - UP1/ID02_1_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 35,160,718 | `8362fe39a8fd1751f704c3a846c5377e` | `445a531ed2c61d2860d241206ec218ab9086e619fe5f169aa4d1614dc4b93d86` |
| `RAW DATA/Session 1 - UP1/ID02_1_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 45,123,696 | `36ee7e2e2b9b36bd76c0bafad795233c` | `3675935423cef3fad9eccd1d75704bbabe90ead08541f3c18770ee2eff428c63` |
| `RAW DATA/Session 1 - UP1/ID02_1_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 38,263,598 | `634ab935a0ff363f9f9601cf42c79510` | `943a9686ab817d922c7f119a9e5c73c726267e755637bb8e7269a076dfcf700e` |
| `RAW DATA/Session 1 - UP1/ID02_1_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 43,711,389 | `a252ccbb0d4eaa9b9cc681cf653480cb` | `6f9eac927814e392a21493056e69e95b84917f5b8867e27317420f1b1b2d5793` |
| `RAW DATA/Session 1 - UP1/ID03_1_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 36,914,248 | `06924b98d32829d2b214fda029a1ff37` | `0669adb09c923076a2c55a2d12559632df59b2912a6dc63e423b0ccf0af72792` |
| `RAW DATA/Session 1 - UP1/ID03_1_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 39,335,221 | `68e53d683fbc360ddf1b45333deab43a` | `353b335efc787b672a1328226ad64e95e92efeb659555c42940f4857a252697a` |
| `RAW DATA/Session 1 - UP1/ID03_1_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 42,503,340 | `c36f2e3db5a2bebeaa714c8b7a4027ab` | `5ece09a0370b500c3ae0f709fa8a52121a1f135451bba2f49043f8be71efd259` |
| `RAW DATA/Session 1 - UP1/ID03_1_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 35,167,173 | `7c40a1adc833c68170f3737c0a9ad1e8` | `06a615d1b792a7ef47483f79556e7ecdf0af39a73f165f1441a2654245be4a2d` |
| `RAW DATA/Session 1 - UP1/ID03_1_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 39,727,987 | `a966a999bfe21f7fc60cd0fcd875f9cc` | `132421c78c06ed4e46ccb08d367d27dd7b7362278b7399e5b5cba9cd5efffc0f` |
| `RAW DATA/Session 1 - UP1/ID04_1_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 38,260,695 | `fe8ae590d770521b4732c7f7e12e3143` | `6ac04e7cdf6a2eb9afdb5a6e3239a877d2c24b5490f2eca0b02b25449b82279e` |
| `RAW DATA/Session 1 - UP1/ID04_1_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 35,521,089 | `cb7dfae1b4938b06f114cafb17296742` | `b26e6b1472be91abf245475cc8e8e36ce06517617322581c2f62303c2ffa9ec6` |
| `RAW DATA/Session 1 - UP1/ID04_1_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 40,354,511 | `0731f3a6a6dba79c4fb25f939163cc0a` | `a9a0b6004ad9552d7b5ee275bf5604976f7f392a15dd531154a88421f772e0c7` |
| `RAW DATA/Session 1 - UP1/ID04_1_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 35,031,235 | `a206f70c925b44578a95430f6f4ab360` | `ac18756e7d304c5257eeb2e6b5c16f15df719c776b5e6f7904925f8f02126dde` |
| `RAW DATA/Session 1 - UP1/ID04_1_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 37,275,572 | `998f5158588dde75808980aaf85b7312` | `d4f4bce19386bd25c507d3b92687a84dbbb96f7fb4f0d663ac3775955b6503e8` |
| `RAW DATA/Session 1 - UP1/ID05_1_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 36,316,509 | `64435a28746d71dff6a9f6d0a1e4e83c` | `d936cdcf3852aa557c40d4360968280620b627fc3109e24d3e382d14ab6f9ead` |
| `RAW DATA/Session 1 - UP1/ID05_1_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 37,557,532 | `5422919051c78d7a5930b1f02d5d14a2` | `8364da9f06dba97e6674902c25f1742934750489eace4f5779467d37107f4b13` |
| `RAW DATA/Session 1 - UP1/ID05_1_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 37,390,847 | `10a8bb04af7a4f109905d996ec884ac0` | `b997456ea3562a08266de72c14a51039e0c9143ea722b1f9625d94a67b24c70c` |
| `RAW DATA/Session 1 - UP1/ID05_1_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 36,450,608 | `64597ff127681c9e84ecc55ee356680e` | `4b882ce1fdd361553d0cc3fac91a7363e25fbd239f8cb9379b90e677ab139f08` |
| `RAW DATA/Session 1 - UP1/ID05_1_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 36,344,274 | `484f1775a6387a24f3baad5e67d4df68` | `6a281ae8aaa6e5de0e50479c57d9d563c558530744a00abdc3727ec57993b476` |
| `RAW DATA/Session 1 - UP1/ID06_1_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 33,349,784 | `b727b2c57e5c5234ee08981fe1673bc5` | `a0086eb04b99ac400ce22918613e2811ce5a71a020cec4e7beae22a4a3642b51` |
| `RAW DATA/Session 1 - UP1/ID06_1_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 34,203,735 | `611a0b1c68b85fe7c2bf90d06480aaf2` | `3980c4ffca38661482235e187aec2c132463d064315089f303fe31a4b61f82a0` |
| `RAW DATA/Session 1 - UP1/ID06_1_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 37,518,959 | `86bc58cf50e702aedc1c9a3ad6f4985a` | `c2d847260254be1530d746132929e982f636c716ce9ebbdd9c4be3fdf90482e4` |
| `RAW DATA/Session 1 - UP1/ID06_1_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 35,272,937 | `2eaa195c9139159cc6bfc7953188f962` | `f956d7e1b8cab88b5509071662c1937c0d47d3fc0f28529b031faec6e04816d5` |
| `RAW DATA/Session 1 - UP1/ID06_1_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 36,401,356 | `0427fd0c90e06041466449309219ef85` | `d6a70dafbc11f4ceea94e1276586c273e9ced2f0f0a7e20d0e6518799721ec67` |
| `RAW DATA/Session 1 - UP1/ID07_1_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 34,643,986 | `8ff2d0ab87e8deecaff7b2553a3b6934` | `25b21cc71e5dbf5d5788334bd4c8887f8eb4cac62bc9b2022728bccdacb4bee4` |
| `RAW DATA/Session 1 - UP1/ID07_1_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 33,393,783 | `934ef60af081a473911372f3ed127953` | `0d821982c8ddfe4e0ad37a9ce1089cda47d100f84f66d1c29f9b6d2333986878` |
| `RAW DATA/Session 1 - UP1/ID07_1_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 35,871,794 | `8453cbc29ed95228e890d5d2165a1ba4` | `eabe479ce3e5ec2fef5184ad166078916dff9ff0760d40084253d216a22a6ad9` |
| `RAW DATA/Session 1 - UP1/ID07_1_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 34,309,375 | `84be01b2ca684cef807309d09114e9f1` | `b53b86c9bc82cfdcff63546469a5a09678ae4c9f5661bd2fecc86b9ff3a94912` |
| `RAW DATA/Session 1 - UP1/ID07_1_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 36,303,306 | `ac929dc79d9ea9f5015469503c8654d5` | `8f5018638e6b1557a7ac33c1a9cef9e002b00d28dd4fcedb1ee7c7ed09e70d10` |
| `RAW DATA/Session 1 - UP1/ID08_1_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 90,327,964 | `e4bbd50032868a926a61829ea08dc0ca` | `a2691a51ca59714cbf2d0d72af64398e3fe2ba0ce47c0f4db00284c94fea7799` |
| `RAW DATA/Session 1 - UP1/ID08_1_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 81,077,728 | `8cd228c954553a9b9a53155a7a5ad21a` | `b343a68f7d44c5911310596e1605715f2592f8bcd2dd322c67c7abf70f2cd78d` |
| `RAW DATA/Session 1 - UP1/ID08_1_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 77,043,066 | `b3ba3924be8f0c2b2274ae173814d1d9` | `d49be0c88e16c1b425cd41a0e98ac660e29d595e0787347b174e7a2b4c3b7829` |
| `RAW DATA/Session 1 - UP1/ID08_1_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 78,776,392 | `efca140f5fb501a597527df47615c837` | `a142767bdac75633edd6519a158b7008c092063334f8d65ff0b191089b955749` |
| `RAW DATA/Session 1 - UP1/ID09_1_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 33,688,099 | `3dfe9dbad0cec21d75043290a8d14f75` | `625cc6937f6434d4659475675bdbec1292bd7f938a22955b8adc9254cfabeb98` |
| `RAW DATA/Session 1 - UP1/ID09_1_TSS-UP_PRD_PD1000us_ISI1200ms.csv` | 34,118,234 | `9775b6602ae3e3f0474080df323f5c19` | `f6cee435f577b8453e0a538f6308ed5ebe510076b1c082f17177168e5a907cd2` |
| `RAW DATA/Session 1 - UP1/ID09_1_TSS-UP_PRD_PD1000us_ISI125ms.csv` | 35,447,248 | `15447742778906d45d57d0b3eab25add` | `5dee908c9d2dd89c2b36839d637bcd571a5294384ab8b491fc3e7dc63e450fc3` |
| `RAW DATA/Session 1 - UP1/ID09_1_TSS-UP_PRD_PD1000us_ISI1400ms.csv` | 38,355,769 | `c3ad87e8b5f6bec49e5920c0077103c9` | `c9369a5503acdd4d1b02ecdaf7b75ff7c98c38f015824662aa7c53c12c7165b9` |
| `RAW DATA/Session 1 - UP1/ID09_1_TSS-UP_PRD_PD1000us_ISI150ms.csv` | 33,658,736 | `81fd52f25a763ec749887853ac392f8a` | `6bafccf059b5c8798567ed2e16b7ceb33940f3b620a9bbd27fbdca5ba520cc42` |
| `RAW DATA/Session 1 - UP1/ID10_1_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 34,768,711 | `53d36b41fc3a53eeda35667756110475` | `61d4b45e908dfbd12e647a0649a633c1ddf1bf9923399880ebfd5ab86252aeaf` |
| `RAW DATA/Session 1 - UP1/ID10_1_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 35,145,125 | `e50b6704fb89219700f549ee307916aa` | `4d3d2b51befa1068d8697860addb0cdd89de55f72dd118b8b346782be4e9a5da` |
| `RAW DATA/Session 1 - UP1/ID10_1_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 35,835,147 | `0ce69719b59cc0ab53c45c712958de1c` | `a9789af35f282c34b89763455b3e803f36435541ed07854cd336fab36eef22f0` |
| `RAW DATA/Session 1 - UP1/ID10_1_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 35,349,884 | `7d991b5b5981b014e5a907d4dd288f4c` | `1e0b8489bbe8f71498adb1219ad9aaf5db7b5784c5ba8b498f0001f8216bdad8` |
| `RAW DATA/Session 1 - UP1/ID10_1_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 35,729,705 | `688904c7d841cacfba0db7ede12e1f3d` | `4b0883dc27e6d05b405bbec3495841ceb5a401b6e69d09a067dc57c96e1a66c4` |
| `RAW DATA/Session 1 - UP1/ID11_1_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 36,181,448 | `37e80ca1665f55fc02650f7d087d4904` | `3b6dfeb156311b0f5bf4c65f06b58d30e0d0a176ed046e46f2331557b9a0d28e` |
| `RAW DATA/Session 1 - UP1/ID11_1_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 35,976,179 | `4a271c0057274ade45989d7d4bf9b592` | `dfcfaa9f061029625ba0ef20610e5e03b1b67526dad07d473fb3925ee7792348` |
| `RAW DATA/Session 1 - UP1/ID11_1_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 37,679,453 | `3a2c7690f62ff93a418b1b6e054e4974` | `efe71d7fda00a494358233f1bac555bdbccbc8d1d163181b1fc702bcc7806d8c` |
| `RAW DATA/Session 1 - UP1/ID11_1_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 35,315,686 | `b85e5721f24d3dfab591d34cddca4a74` | `e7ed68f7e7f848dd831e46006549b72d7e603b3a706b815d74ffcec5fe25c894` |
| `RAW DATA/Session 1 - UP1/ID11_1_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 36,978,484 | `9e74aeda219977cc45f0f9b96ab4a0e9` | `71ead633690dd62d232f3137a33cff20823ca540b42ac10b7043cedd0bec02fb` |
| `RAW DATA/Session 1 - UP1/ID12_1_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 34,834,981 | `a757607c1db1ce51c6ec31319434ccf4` | `322e314df6fe3c15c9b3f65ae91d8f87e4e204dc3098a836e17b5e3a1d7d0576` |
| `RAW DATA/Session 1 - UP1/ID12_1_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 35,113,170 | `57e2fda9d317bd8c01c89adbb77f3339` | `47bce250b83e169295e2a6f278bbc8638aa243977acc6ea2fab658da9e0cb354` |
| `RAW DATA/Session 1 - UP1/ID12_1_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 36,320,684 | `88fe5d6f228d0c665413784494e9b8e0` | `359ca750b958256f79770ea88e28ef033743f7d57d48bc7af255c2e6c2834b34` |
| `RAW DATA/Session 1 - UP1/ID12_1_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 34,739,975 | `ad1940bb42ca3ba70b01bc5e54bb9327` | `5e225a86fe0951d0818f6ab9b69930e38693a7afa55c78926be75e615724d74c` |
| `RAW DATA/Session 1 - UP1/ID12_1_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 36,478,765 | `36c76136ec6556e25ec20260ff3f5f80` | `6ff824b387e031c8a65a9dd780984a4c31b787de999d76b3db4be2cb2666a909` |
| `RAW DATA/Session 2 - UP2 BP2/ID01_2_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 30,891,549 | `e498a24626e9308f404f6176b53616a3` | `2ec8012d2c1274cbf5aa9d754afdb8b4f31fc0ba56182345bdf3873d35c81923` |
| `RAW DATA/Session 2 - UP2 BP2/ID01_2_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 30,509,563 | `38b2d6ccc13cac75a43f16b4c80e8f45` | `922f38afc63fd088c40ed5f1b675e738612980c357dcdf4953656d7a67f2550d` |
| `RAW DATA/Session 2 - UP2 BP2/ID01_2_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 30,790,676 | `c0b0ed1e899db6c9861a5dbb97351dcc` | `831d398ac276a90ee577061af303d95b5ec44337395bc7f672a6b2ae8148f8a1` |
| `RAW DATA/Session 2 - UP2 BP2/ID01_2_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 32,496,718 | `230941c7ecc11136972458a9216c6e4f` | `f7af4173e0672dceac94b0539e0ee3c0234250db8096468d58541d00c7b0b1a2` |
| `RAW DATA/Session 2 - UP2 BP2/ID01_2_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 33,773,369 | `fffdeb503baf9322377dbb5457a31eeb` | `6e774955f9805bc633b645d172ed23c7ad90dcc505956a524d747535d1794cfb` |
| `RAW DATA/Session 2 - UP2 BP2/ID02_2_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 35,526,099 | `b00182ff1b06cb775ddddd026cdcf181` | `aff26e943aa214804b9e6252ff2699b27db5ed91aa98e0b7e1c5c66d702b72cd` |
| `RAW DATA/Session 2 - UP2 BP2/ID02_2_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 33,260,171 | `ac6553d430804b0865f9eab0fd9d87c3` | `7edcf9087bc10bff2fe1af5b5dd5ac5f6cadd3d263c4256413397738b241ac5f` |
| `RAW DATA/Session 2 - UP2 BP2/ID02_2_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 34,241,951 | `b687d16faf5bbd8447797ea8bce8810b` | `57131da89385bcd1d990b9bf7e1e6e58c2851e500085bc1189d3406159c92841` |
| `RAW DATA/Session 2 - UP2 BP2/ID02_2_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 33,594,658 | `2bd1296cee0555f2aee2a8c3e95566a0` | `32d082041808fa78c7d646e359f31e0fa3ffa568ba8589a76e5934753908c91d` |
| `RAW DATA/Session 2 - UP2 BP2/ID02_2_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 35,859,413 | `313e1a50aa42507adfe3d9f6b1ee55ef` | `0f8779404a1938bfd3035fe3a15936a96b04ac4995204fa7435659d407284feb` |
| `RAW DATA/Session 2 - UP2 BP2/ID03_2_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 35,588,427 | `780b1b05a7138979baf08fad44b9ed67` | `aa7b0266b327d1513c47139b7b611b52a57733a389306f5d030b00edf8b81b96` |
| `RAW DATA/Session 2 - UP2 BP2/ID03_2_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 34,656,758 | `3705456c15690c4cce647ba4b7e029cb` | `959516ed1d10bd3969ec7a1f2fc58a50456024d9752285a276aa59f4f6a6e89f` |
| `RAW DATA/Session 2 - UP2 BP2/ID03_2_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 39,483,558 | `7df2235647df2def66284db25bdea6a6` | `d5fe879c435477bd891e3773f936065c981670a7a24145863bd322b386e6419d` |
| `RAW DATA/Session 2 - UP2 BP2/ID03_2_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 31,998,119 | `2d12003875a07da60ea912ce2f4ed45b` | `720128df37cfc71e2ca5556548188e389c82f8bdad8751adc4d5533aac95d09b` |
| `RAW DATA/Session 2 - UP2 BP2/ID03_2_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 37,772,651 | `3b4a5b37d55ff2539dd16e223b11e9be` | `2cbd36afa5d05d308977117db5c1659945fad9409470a41c04273a670acd04ce` |
| `RAW DATA/Session 2 - UP2 BP2/ID04_2_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 34,555,239 | `83cc3fc36503f5fb31e54f1672c610d4` | `0e41656920447e19c07f66b813191bdc6376a6d27b4173646e6f7aa575d00024` |
| `RAW DATA/Session 2 - UP2 BP2/ID04_2_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 34,281,909 | `9ceb84086e1d1983ac02f039b60e9928` | `e5a0f87ae89be41008584a171b0a7b6f7f3cc9a0a12c0534ea2add2aee716fb0` |
| `RAW DATA/Session 2 - UP2 BP2/ID04_2_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 36,109,018 | `dbcf134b7b2d3649f79333ba38d785d8` | `148711f0c492e69d37f4d7f7301698fca5db6d62a845e49295c53b1bab44fb43` |
| `RAW DATA/Session 2 - UP2 BP2/ID04_2_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 35,013,752 | `ba3c32027ff56b110d4fad32b3252e2d` | `696f130f4513f2f6eda846e9ca80519c67ff0445aeb3450e97e687798f18340a` |
| `RAW DATA/Session 2 - UP2 BP2/ID04_2_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 37,967,336 | `868d48592e3baf5d3550697b68de9c4a` | `632dde1afc9109f8b11cbbd595b3793ec83215712e37a4be69e2993bd527f598` |
| `RAW DATA/Session 2 - UP2 BP2/ID05_2_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 31,421,905 | `a86d3bf29c2d6cd78e6c23101b0db868` | `e6dff108a6ebeebc292758c1a26cdf86ef357519f3e13bb458810067654bb294` |
| `RAW DATA/Session 2 - UP2 BP2/ID05_2_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 32,306,887 | `3c6ff8cc3562543350af5f21118ae970` | `df9a695d635d74e40c2148bac9140c3db878295d1728b7a31483d8da1f6c25ca` |
| `RAW DATA/Session 2 - UP2 BP2/ID05_2_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 33,184,810 | `c3c9eb54439fa64abb1e976edcd80229` | `bd0eac7b0fd4883dd37cb405b2cb2176ba96dcbea09a250a6a23b84a27526c27` |
| `RAW DATA/Session 2 - UP2 BP2/ID05_2_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 32,479,507 | `7d996fb1b5fe7ea25097bce138511042` | `3c80842d4be5c6a17e92adb1783036b8c8a30a2196276a63cf80fa9d1622c1a0` |
| `RAW DATA/Session 2 - UP2 BP2/ID05_2_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 33,092,669 | `06e9f42f69f06f34acea340b05ddbbf0` | `979e8bbecb085875dd2b7bf971e3b45f5b9900f39b6d787dd2c592d965883376` |
| `RAW DATA/Session 2 - UP2 BP2/ID06_2_TSS-UP_PRD_PD1000us_ISI025ms.csv` | 33,213,642 | `d4b66dced89fc37b84e154e074b4604c` | `d4cda94bb7e9c7612efc01eff0cf788e6f0da329fae36660edce028271228fb3` |
| `RAW DATA/Session 2 - UP2 BP2/ID06_2_TSS-UP_PRD_PD1000us_ISI050ms.csv` | 32,199,889 | `84c50eaec981f8c2f8acc8e5d51d3472` | `36f803ad710a7e35f8f77365b2e5bca89da5014e1b41f6c736f0c9ca00e8ac07` |
| `RAW DATA/Session 2 - UP2 BP2/ID06_2_TSS-UP_PRD_PD1000us_ISI100ms.csv` | 33,654,719 | `3f2dbc0a52ebd0dad10e5db7107f3ea7` | `5ca4d066fa13175631ff6fa03de0bbef30361dfcfda89c1c28071f8a244cf3e1` |
| `RAW DATA/Session 2 - UP2 BP2/ID06_2_TSS-UP_PRD_PD1000us_ISI200ms.csv` | 33,442,633 | `7b5b22f14154090c5cba81aab59905b4` | `9ab3cb1f823bbc8171dd6bd35d7438e70b48cd701348a62d8f022a973f569e2a` |
| `RAW DATA/Session 2 - UP2 BP2/ID06_2_TSS-UP_PRD_PD1000us_ISI400ms.csv` | 35,594,999 | `ef3fcfdd09b80d0de680dcb4293f2a86` | `be4b39c845aa1a6841e01b362717a0dbf2b9fd9a4e195c1f1d4a4392f97f299b` |
