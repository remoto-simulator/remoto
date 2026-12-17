# Turner, Pasquereau and DeLong 2026 (pyramidal tract and corticostriatal neurons of the macaque motor cortex, DANDI:001636)

Record of a public dataset, downloaded and read on 2026-12-16 for issue #101 (section 26 of
`MODEL-NOTES.md`). None of its files is in this repository: they are downloaded from the source
below, and the table at the end gives the hashes of the files that were read.

- Source: https://dandiarchive.org/dandiset/001636/0.261124.1906 (DANDI Archive, version
  0.261124.1906 of 2026-11-24; DOI 10.48324/dandi.001636/0.261124.1906).
- Downloaded: 2026-12-16, all 439 NWB files of that version (2,678,722,809 bytes), and the LINDI index
  of each one (`https://lindi.neurosift.org/dandi/dandisets/001636/assets/<asset id>/nwb.lindi.json`,
  a JSON map of the HDF5 file made by Neurosift, not part of the dataset).
- Licence checked: CC BY 4.0 (`spdx:CC-BY-4.0` in the metadata of the version).
- Files: 439, 2,678,722,809 bytes; the sha256 computed after the download matched the
  `dandi:sha2-256` that DANDI publishes for each asset, on all 439; they are below.
- Format: NWB 2 (HDF5). How to open: `pynwb` or `h5py`; here, without them, through the LINDI index
  of each file, with NumPy and the standard library (`python/examples/pyramidal_tract_isi.py`).
- Subjects: two rhesus macaques, before and after hemiparkinsonism by MPTP into the left internal
  carotid artery. Leu moved the wrist (1992–1993): 98 files before MPTP, 35 after and 15 more after
  with no behaviour (`ecephys` only). Venus moved the elbow (1999–2000): 154 before and 137 after. The
  task is step tracking against a torque motor: a hold in the centre target, a lateral target, the
  movement, a hold in the target and the reward; in Venus some trials carry a torque perturbation.
- Channels:
  - the units (`units`): the spike times, all on a grid of 1 ms; `neuron_projection_type` (the
    pyramidal tract neurons, PTNs, identified by antidromic activation from the cerebral peduncle,
    the corticostriatal neurons from the posterior putamen, and their combinations); `is_post_mptp`
    and `unit_name`;
  - the trials (`intervals/trials`), with the times of the events, among them
    `center_target_appearance_time` and `lateral_target_appearance_time` (the go signal);
  - the angle, the velocity and the torque of the joint, every 10 ms in Leu and every 1 ms in Venus,
    and in Venus five EMGs and the LFP at 1 kHz; the trials of a file are put one after the other
    with gaps of about 3 s.
- Force or torque: the torque of the joint (`WristTorque`, `ElbowTorque`); in Leu it is NaN in all
  98 files before MPTP and in one of the 35 after.
- Used for: issue #101 (section 26 of `MODEL-NOTES.md`): the intervals between the spikes of the PTNs
  while the joint is held still in the centre target, and their equivalent gamma order.
- Problems:
  - the task has no period of steady torque against a load, which issue #101 assumed: the steady
    part of a trial is the hold in the centre target before the go signal;
  - the inventory of issue #115 (2026-12-14) recorded the draft, with no DOI; the version
    0.261124.1906, with a DOI, was already published and has the same 439 assets;
  - the 15 files of Leu with no behaviour have no trials, so none of their units has a window.

## Files

The files that were read, with their size in bytes and the sha256 computed after the download, which
matched the one published by DANDI.

| File | Bytes | sha256 |
|---|---:|---|
| `sub-Leu/sub-Leu_ses-Leu++l10001++PreMPTP++Depth25700um++19930123_behavior+ecephys.nwb` | 916,332 | `563e0e0ad5edeaeecbf9dd127df6dbb53aac3d307cc273e4279df25b71a6c1bf` |
| `sub-Leu/sub-Leu_ses-Leu++l10002++PreMPTP++Depth23080um++19930123_behavior+ecephys.nwb` | 801,006 | `f57b2a87bcc56184f6d0766089c70e51ca789b3eec0bffbf0a4136170b055cd1` |
| `sub-Leu/sub-Leu_ses-Leu++l10003++PreMPTP++Depth23680um++19930123_behavior+ecephys.nwb` | 759,682 | `ff7e94927d2fa3876124e0269beb76efe0e10b4d7d16fc2ad037bd3bf356cfa6` |
| `sub-Leu/sub-Leu_ses-Leu++l10101++PreMPTP++Depth24200um++19930124_behavior+ecephys.nwb` | 915,215 | `73ec04e1e3fca91cfd8531038a96a59f44d9a7485cdc6315827c68f8facd3cfd` |
| `sub-Leu/sub-Leu_ses-Leu++l10102++PreMPTP++Depth22000um++19930124_behavior+ecephys.nwb` | 780,456 | `f3ece4ceb7fed4c7249575920a99d0c28691dec7cadd55ad30389ef115518759` |
| `sub-Leu/sub-Leu_ses-Leu++l10103++PreMPTP++Depth22900um++19930124_behavior+ecephys.nwb` | 776,174 | `b2d8c626a44eed27d2ff2940567e0124756a5696cca261b6302a76438db1193f` |
| `sub-Leu/sub-Leu_ses-Leu++l10501++PreMPTP++Depth24700um++19930312_behavior+ecephys.nwb` | 794,221 | `d199c2dff14911e47fb73231cfccb88a77049bad651e9ace462c160bd607d723` |
| `sub-Leu/sub-Leu_ses-Leu++l10601++PreMPTP++Depth22990um++19930313_behavior+ecephys.nwb` | 798,169 | `94e24e7cfc07a4b99a601935c528af9625b19fa575d99ef54256ffe95e25cea6` |
| `sub-Leu/sub-Leu_ses-Leu++l10602++PreMPTP++Depth21820um++19930313_behavior+ecephys.nwb` | 861,575 | `5c09c443b0afdd04c73fc0c6a5cdfb91042c6b4e2e24d57f19665a9115c0873e` |
| `sub-Leu/sub-Leu_ses-Leu++l10603++PreMPTP++Depth22130um++19930313_behavior+ecephys.nwb` | 810,075 | `ce3d2ce6676d9e52a775961220f81e17eec2e91d0073a452f820eec03454e34e` |
| `sub-Leu/sub-Leu_ses-Leu++l10701++PreMPTP++Depth23030um++19930315_behavior+ecephys.nwb` | 824,876 | `e1575a7596478291d642b93d69a9e87bd6b035a30c1817a570552e9837426e2d` |
| `sub-Leu/sub-Leu_ses-Leu++l10802++PreMPTP++Depth22750um++19930315_behavior+ecephys.nwb` | 820,420 | `4ff57cd4bc1abc2c769c7d501b998855d07a50052cd5d74f6af564c2c4cf88d6` |
| `sub-Leu/sub-Leu_ses-Leu++l10901++PreMPTP++Depth22750um++19930316_behavior+ecephys.nwb` | 935,847 | `923d4a879a2a8938392c0035c9996180a03b369f110482da9ce51c75b734b2d9` |
| `sub-Leu/sub-Leu_ses-Leu++l10902++PreMPTP++Depth22310um++19930316_behavior+ecephys.nwb` | 934,364 | `d8ed34dd2cab858c84c73539ba98d1e24c3994ee80a0af3b4bc1a4b64780813c` |
| `sub-Leu/sub-Leu_ses-Leu++l11001++PreMPTP++Depth21850um++19930317_behavior+ecephys.nwb` | 912,144 | `bc43925082a25e4dd18474a29020c04d624c270a2b770553fb710713e1a754c2` |
| `sub-Leu/sub-Leu_ses-Leu++l11101++PreMPTP++Depth22000um++19930318_behavior+ecephys.nwb` | 922,580 | `0878ae42e1434bc1dd8cfc287a9cd048341434cc816c5d66e94987b7a5ff14f7` |
| `sub-Leu/sub-Leu_ses-Leu++l11201++PreMPTP++Depth23130um++19930319_behavior+ecephys.nwb` | 924,406 | `dc43fb826707a021ec85e4d52551ac34ef559a44828546ec516ccf11d2af790f` |
| `sub-Leu/sub-Leu_ses-Leu++l11202++PreMPTP++Depth21050um++19930319_behavior+ecephys.nwb` | 802,090 | `de417b3e54b8cca42a5f98867f40825dd0484a99b630c6f03d7ccfcdacf4026d` |
| `sub-Leu/sub-Leu_ses-Leu++l11401++PreMPTP++Depth21130um++19930323_behavior+ecephys.nwb` | 803,323 | `c07730585bd66eed4bb4ed331b4090599c2e287e49fc891e2c55ffdd50d689ba` |
| `sub-Leu/sub-Leu_ses-Leu++l11402++PreMPTP++Depth21430um++19930323_behavior+ecephys.nwb` | 814,700 | `b7e965e61815f9ebe2cdb2e04d55993397fed7dd38a7ac340c6bf3345429b159` |
| `sub-Leu/sub-Leu_ses-Leu++l11501++PreMPTP++Depth21510um++19930324_behavior+ecephys.nwb` | 797,122 | `7bf1b985128579b2597c124a53c369d8ba58709b7710cffdf61339a41eb841b6` |
| `sub-Leu/sub-Leu_ses-Leu++l11601++PreMPTP++Depth22550um++19930325_behavior+ecephys.nwb` | 909,494 | `933eeabfb9b515c1fb495050ce2f3149215a72bb5f1ce7a36d0fd20359295436` |
| `sub-Leu/sub-Leu_ses-Leu++l11603++PreMPTP++Depth21780um++19930325_behavior+ecephys.nwb` | 935,525 | `33ec6027e138198b822264155ed82f0abca5f4b7c555a9730c0807e28b074657` |
| `sub-Leu/sub-Leu_ses-Leu++l11701++PreMPTP++Depth22300um++19930329_behavior+ecephys.nwb` | 952,096 | `d6ac20ebcba81d35a587910664c047ef3ca19dc3fcb9222844434c3d8fd301d0` |
| `sub-Leu/sub-Leu_ses-Leu++l11702++PreMPTP++Depth22000um++19930329_behavior+ecephys.nwb` | 926,037 | `6792885f8e8e40c23054e27be88f478e29e6488a6a268bac31355e8277eddc03` |
| `sub-Leu/sub-Leu_ses-Leu++l11801++PreMPTP++Depth22770um++19930330_behavior+ecephys.nwb` | 938,313 | `fa28b99e4415278ab449094e1b1f5237132e72b41e3638830da96de493da0e7c` |
| `sub-Leu/sub-Leu_ses-Leu++l11802++PreMPTP++Depth21800um++19930330_behavior+ecephys.nwb` | 968,870 | `40461640d96f2e88a71a26edddabea1ce6603197a81a7b8db8a3b46ff9934ae7` |
| `sub-Leu/sub-Leu_ses-Leu++l11901++PreMPTP++Depth21870um++19930331_behavior+ecephys.nwb` | 791,812 | `57bd382a623a14a61bea61e112b3836c9584f621177b5b187c1e550897000f86` |
| `sub-Leu/sub-Leu_ses-Leu++l11902++PreMPTP++Depth22100um++19930331_behavior+ecephys.nwb` | 940,796 | `84fa2e4531d4e3d1ab55a4c49f5b8cc7fa53ae9584227042c75388157fa3c967` |
| `sub-Leu/sub-Leu_ses-Leu++l11903++PreMPTP++Depth21920um++19930331_behavior+ecephys.nwb` | 830,376 | `d90b05331f3e561aebee912dc0811d7f263fae95da954e67bd635a365cb3e2e1` |
| `sub-Leu/sub-Leu_ses-Leu++l12001++PreMPTP++Depth22520um++19930401_behavior+ecephys.nwb` | 751,271 | `cff171840629c52d94ad03509cc8054dc4d6125850b9843d074620868676050d` |
| `sub-Leu/sub-Leu_ses-Leu++l12002++PreMPTP++Depth22400um++19930401_behavior+ecephys.nwb` | 911,958 | `dea49751c994ff3ae5d58601c14ca544f490788423e15f56717d4de0c2ee516a` |
| `sub-Leu/sub-Leu_ses-Leu++l12003++PreMPTP++Depth22800um++19930401_behavior+ecephys.nwb` | 789,488 | `f27bfd4d79dff55c098805ab5d407b1227e11e32ed2bd1a439ccd52f271de347` |
| `sub-Leu/sub-Leu_ses-Leu++l12004++PreMPTP++Depth23200um++19930401_behavior+ecephys.nwb` | 802,499 | `558741f9dd690a662bd43c261b1fc306e9354ea4bd6adaf43c80f6d1cc3ad220` |
| `sub-Leu/sub-Leu_ses-Leu++l12101++PreMPTP++Depth23700um++19930402_behavior+ecephys.nwb` | 876,706 | `496ede9bbb891e7ecc3df60299acbd6ad60dc31de3270f0b787031df79d2fee8` |
| `sub-Leu/sub-Leu_ses-Leu++l12103++PreMPTP++Depth23920um++19930402_behavior+ecephys.nwb` | 918,605 | `c979a0eb3fa6f2392b747c51630365a2ab07f1600d5798b1f328507de9503168` |
| `sub-Leu/sub-Leu_ses-Leu++l12202++PreMPTP++Depth21400um++19930403_behavior+ecephys.nwb` | 793,900 | `9199b39a3ac663f540c80854abcf173bc35bc601a730be3ea29f4f7f77ad03d6` |
| `sub-Leu/sub-Leu_ses-Leu++l12203++PreMPTP++Depth22000um++19930403_behavior+ecephys.nwb` | 813,760 | `a0728584a8bcf7183b9bdbe779a71a5be74f07db8fb5fbba197375f83b7d57cc` |
| `sub-Leu/sub-Leu_ses-Leu++l12401++PreMPTP++Depth23600um++19930405_behavior+ecephys.nwb` | 936,312 | `151298375beec6356023399972424816bff2950a4fb0b2ebe43f2327202434e1` |
| `sub-Leu/sub-Leu_ses-Leu++l12402++PreMPTP++Depth22700um++19930405_behavior+ecephys.nwb` | 829,265 | `7242c327882b10b60ffd0a4b3f7c589f55b55728490afe83142e141ea9679613` |
| `sub-Leu/sub-Leu_ses-Leu++l12403++PreMPTP++Depth23000um++19930405_behavior+ecephys.nwb` | 926,374 | `623cc0536ce3b458a0fb57fde8b0f81fc055529ab2708aa8ccef4620705f9fa8` |
| `sub-Leu/sub-Leu_ses-Leu++l12501++PreMPTP++Depth23460um++19930406_behavior+ecephys.nwb` | 758,092 | `d29fa59aa2024d222db3cf616924b96703b740968b6a23cfc888c3e18c929469` |
| `sub-Leu/sub-Leu_ses-Leu++l12601++PreMPTP++Depth24000um++19930407_behavior+ecephys.nwb` | 784,508 | `a776cee3543e06f8c66439f62ed82b53a62ac4697dcf9bbf9e8a44574fd30f64` |
| `sub-Leu/sub-Leu_ses-Leu++l12602++PreMPTP++Depth22330um++19930407_behavior+ecephys.nwb` | 787,045 | `18bcc1c2e08fd650ca60b3efdd518b850eae3f249bae33bd498392b7b91961d2` |
| `sub-Leu/sub-Leu_ses-Leu++l12701++PostMPTP++Depth23150um++19930612_behavior+ecephys.nwb` | 873,983 | `d19f71b0de2bfa3e96e982f73d1435e155e619f4a02fced6dd43991b57f951ff` |
| `sub-Leu/sub-Leu_ses-Leu++l13002++PostMPTP++Depth21620um++19930626_ecephys.nwb` | 580,224 | `bc814eaad6d574912109c52471cdc4ec0d969533b840cee36fdccb4ec65edb94` |
| `sub-Leu/sub-Leu_ses-Leu++l13003++PostMPTP++Depth22650um++19930626_ecephys.nwb` | 592,942 | `dd7690572c823104739ba9a8af9a62fad28009296405cdea340b4dc9055a121f` |
| `sub-Leu/sub-Leu_ses-Leu++l13103++PostMPTP++Depth23000um++19930627_ecephys.nwb` | 582,690 | `e8ecf853d71e50c697f1f836e5071a6ddefe36e4ba1c782f8ceee4a70704d26b` |
| `sub-Leu/sub-Leu_ses-Leu++l13201++PostMPTP++Depth22660um++19930708_ecephys.nwb` | 604,857 | `6ad7abf687d224f1bf9e90ce04f1d79e98df0293c26ad70ec90df4fd974a1994` |
| `sub-Leu/sub-Leu_ses-Leu++l13202++PostMPTP++Depth22600um++19930708_ecephys.nwb` | 582,092 | `b5c1ac85669beebe2dd9c7c97cfcd5671aad9ef32d04049510eb88112b151f78` |
| `sub-Leu/sub-Leu_ses-Leu++l13301++PostMPTP++Depth21790um++19930709_ecephys.nwb` | 613,158 | `6247ace0f9d4fb8358c76848abaee9ff60396c64d6d6f13a304869464db9bbe9` |
| `sub-Leu/sub-Leu_ses-Leu++l13401++PostMPTP++Depth22130um++19930709_ecephys.nwb` | 593,317 | `d9dfcf403ac7536c49867b29ae1d01f6f469edcf4da91459f52b9c85e9c0327c` |
| `sub-Leu/sub-Leu_ses-Leu++l13501++PostMPTP++Depth21200um++19930710_ecephys.nwb` | 584,917 | `620ae1d731b537e1d5eef9aac78f072d09d33a6cb84aa8c5f2e07fc035576c64` |
| `sub-Leu/sub-Leu_ses-Leu++l13502++PostMPTP++Depth21120um++19930710_ecephys.nwb` | 575,420 | `e1cc013283dbe3047adae318167c3b97b21cc1712fb18400135eaefa690815fd` |
| `sub-Leu/sub-Leu_ses-Leu++l13602++PostMPTP++Depth21900um++19930711_ecephys.nwb` | 601,780 | `7f1d6645ba05112181ff0d0d7d14c428fec9f803eee889ba382b6dc749217298` |
| `sub-Leu/sub-Leu_ses-Leu++l13701++PostMPTP++Depth20560um++19930812_ecephys.nwb` | 693,562 | `ad25920cbd0137b97520ed378ea29e6302565cf7653a29f9418f56d3daa88a88` |
| `sub-Leu/sub-Leu_ses-Leu++l13702++PostMPTP++Depth20360um++19930812_ecephys.nwb` | 579,419 | `6770885cafac0b8bee503e17ccbdf359737d0007a495acdc74b6fb0da159cb1d` |
| `sub-Leu/sub-Leu_ses-Leu++l13801++PostMPTP++Depth22500um++19930816_ecephys.nwb` | 584,735 | `e295dc1de2d4ebea48e6961a3a99199529e5c3e8a306f59e1bbaf7ec2f5e3254` |
| `sub-Leu/sub-Leu_ses-Leu++l13901++PostMPTP++Depth22890um++19930817_ecephys.nwb` | 603,198 | `d586c4c0c336ff69cf486a3047ebd720f079009fdd5de843e2556d8630d07171` |
| `sub-Leu/sub-Leu_ses-Leu++l13902++PostMPTP++Depth23870um++19930817_ecephys.nwb` | 698,307 | `a20bb91040f5595d9bc1cffb61f05d16ea26211e238bf5a0ef654d52bd20b798` |
| `sub-Leu/sub-Leu_ses-Leu++l14001++PostMPTP++Depth22890um++19930830_behavior+ecephys.nwb` | 938,079 | `68314d8f3b14d376d549a361192a04e5ff39674a5332075eb44ce605cffcd3c4` |
| `sub-Leu/sub-Leu_ses-Leu++l14002++PostMPTP++Depth23240um++19930830_behavior+ecephys.nwb` | 1,072,845 | `130ddf38abc0ade77cf38ee3edfc4d9c70a7d9b3144327bcc10e94c58c0f99c6` |
| `sub-Leu/sub-Leu_ses-Leu++l14101++PostMPTP++Depth23270um++19930831_behavior+ecephys.nwb` | 943,575 | `a36d8ec511d27c184335d95ef2a3d0f27451312f198df951bd0b811ff02d158e` |
| `sub-Leu/sub-Leu_ses-Leu++l14102++PostMPTP++Depth23130um++19930831_behavior+ecephys.nwb` | 939,548 | `99ffdd2cafc3b89558d3cb4cca4f2d5808fbb7d7e9032cc2646aadd22440c2fa` |
| `sub-Leu/sub-Leu_ses-Leu++l14103++PostMPTP++Depth23340um++19930831_behavior+ecephys.nwb` | 981,389 | `0e44e1e9d37fb9bfd9550fdc9bb1f0d28f608898aea5b5b1f040203352e8a89d` |
| `sub-Leu/sub-Leu_ses-Leu++l14201++PostMPTP++Depth23260um++19930901_behavior+ecephys.nwb` | 1,098,714 | `afc06551e6dac323f73293ea1d431cc8da4c6c166221e2e12abc3e9162448827` |
| `sub-Leu/sub-Leu_ses-Leu++l14501++PostMPTP++Depth22500um++19930903_behavior+ecephys.nwb` | 1,108,289 | `e6d20a5ef36975e3a147338a18d24c9692ef37bcff6d9c983eb70f125a8e93f3` |
| `sub-Leu/sub-Leu_ses-Leu++l14601++PostMPTP++Depth23260um++19930909_behavior+ecephys.nwb` | 1,060,370 | `ccd7c6ca1bf9e7ca006d77e9a52484c644050fa42dad7ae46fa253f2d309eef3` |
| `sub-Leu/sub-Leu_ses-Leu++l14602++PostMPTP++Depth23600um++19930909_behavior+ecephys.nwb` | 1,064,147 | `e34630b266c14f9db181cad3409581f273ceeec32fbdc594ce391413d20d5bbd` |
| `sub-Leu/sub-Leu_ses-Leu++l14701++PostMPTP++Depth23670um++19930910_behavior+ecephys.nwb` | 1,104,041 | `140be88ea78c1e2e9ce63b636d11666a40b9a655ea680c781ed24e76c35b22fb` |
| `sub-Leu/sub-Leu_ses-Leu++l14801++PostMPTP++Depth22800um++19930911_behavior+ecephys.nwb` | 1,121,878 | `377ba74ae459896e063fad724b3e905f935d312e9ebf287d948407817d8a1968` |
| `sub-Leu/sub-Leu_ses-Leu++l14802++PostMPTP++Depth23500um++19930911_behavior+ecephys.nwb` | 705,372 | `f18f6ade84483921b3083a775464f313808c817145ba805140d08e6ab950ca2c` |
| `sub-Leu/sub-Leu_ses-Leu++l14803++PostMPTP++Depth23800um++19930911_behavior+ecephys.nwb` | 943,307 | `fa0a7d9e83e7f99553ddc72ed1feb1088dd0f8aa94ed3f5a2cf41c83dd8d9325` |
| `sub-Leu/sub-Leu_ses-Leu++l14804++PostMPTP++Depth23820um++19930911_behavior+ecephys.nwb` | 955,895 | `3776e2b621410c1c99ee583cf589bf27a1df5be9c45a9e2ad2f70cc973b2ffc9` |
| `sub-Leu/sub-Leu_ses-Leu++l15001++PostMPTP++Depth22240um++19930914_behavior+ecephys.nwb` | 954,951 | `5dd84adcd22c3538a2a7d936723ac1a18fd9cd58135284fa6c2357cc3888bdc2` |
| `sub-Leu/sub-Leu_ses-Leu++l15601++PostMPTP++Depth22730um++19931119_behavior+ecephys.nwb` | 1,039,574 | `0cb8666610bf4e238b914e180bb25d2024c6d97e28b2809ab1985e1bd114f289` |
| `sub-Leu/sub-Leu_ses-Leu++l15602++PostMPTP++Depth22930um++19931119_behavior+ecephys.nwb` | 920,949 | `7ae46ef59482214487879b743462e47c6adb90a7e66e6d1b862e0b5f3d8038d7` |
| `sub-Leu/sub-Leu_ses-Leu++l15701++PostMPTP++Depth22450um++19931121_behavior+ecephys.nwb` | 1,107,076 | `2897057c0be4dd18ff3aef74f6920bd80e840faa52b77e0b21a9d05e30c522c6` |
| `sub-Leu/sub-Leu_ses-Leu++l15702++PostMPTP++Depth23600um++19931121_behavior+ecephys.nwb` | 1,083,248 | `0f509a62e1a5c5fb73ccb6c419cf86213bc0f281d1424cf8c8bc7f1266d676aa` |
| `sub-Leu/sub-Leu_ses-Leu++l15703++PostMPTP++Depth24550um++19931121_behavior+ecephys.nwb` | 1,091,755 | `6e789ae197860673b00dc0d671dba91a038d33a045e508084adde46f5f295fdd` |
| `sub-Leu/sub-Leu_ses-Leu++l15801++PostMPTP++Depth23700um++19931122_behavior+ecephys.nwb` | 1,096,053 | `24a296741d4cb53001a4880a7444e67ab79d8771e4503f2c3cc354b2aa6cd3f6` |
| `sub-Leu/sub-Leu_ses-Leu++l15901++PostMPTP++Depth23800um++19931123_behavior+ecephys.nwb` | 1,064,249 | `1f4e95807822027efd36a937ab28dc82df41a5ac1af1ffa8eb2ebb1df0ff6520` |
| `sub-Leu/sub-Leu_ses-Leu++l16001++PostMPTP++Depth23900um++19931123_behavior+ecephys.nwb` | 1,060,980 | `ada8c86e938136a9fa8034417d25f583f11b8d150b8deacad1e7e3ff0aa47024` |
| `sub-Leu/sub-Leu_ses-Leu++l16002++PostMPTP++Depth24070um++19931123_behavior+ecephys.nwb` | 916,591 | `9323109767bc48d98d2ced1aebbc72cb4f752b454c2ea11526532d285c1d0097` |
| `sub-Leu/sub-Leu_ses-Leu++l16101++PostMPTP++Depth23070um++19931125_behavior+ecephys.nwb` | 1,047,387 | `e621d10d29e5fa1ba990bd8698c7d894e904ec8b6d0b13d119df3827ef46f719` |
| `sub-Leu/sub-Leu_ses-Leu++l16102++PostMPTP++Depth23360um++19931125_behavior+ecephys.nwb` | 896,571 | `194365b7f37f99900cbe839333ca1da1a5bca8af0bfd2b50704d2af86108b57c` |
| `sub-Leu/sub-Leu_ses-Leu++l16103++PostMPTP++Depth22880um++19931125_behavior+ecephys.nwb` | 883,526 | `58a174dec9d6cd3990dd541991e4a88131f767eaff0adb9977e37cea4fc8f375` |
| `sub-Leu/sub-Leu_ses-Leu++l16201++PostMPTP++Depth22950um++19931126_behavior+ecephys.nwb` | 1,054,705 | `8c306ab3b627c80e85efa694e772ecb2f43a69348e97250c19d99e501a1e8a06` |
| `sub-Leu/sub-Leu_ses-Leu++l16301++PostMPTP++Depth23000um++19931129_behavior+ecephys.nwb` | 1,381,611 | `fc011b2e9f19e111a91001eef02a51d1df341ede7e1ced13e1a81e7c75edc653` |
| `sub-Leu/sub-Leu_ses-Leu++l16302++PostMPTP++Depth23400um++19931129_behavior+ecephys.nwb` | 1,065,809 | `b321a65d079b8e4d3c3d510e8f4707bdf3dfc8d78483bc37c2481f4819ceb0b6` |
| `sub-Leu/sub-Leu_ses-Leu++l16401++PostMPTP++Depth23400um++19931130_behavior+ecephys.nwb` | 1,067,890 | `b84d5b50a9d5f1062da008129db1cb4426a3dd39a83801ad9999ba915b8bcdb2` |
| `sub-Leu/sub-Leu_ses-Leu++l16402++PostMPTP++Depth23600um++19931130_behavior+ecephys.nwb` | 1,026,333 | `88b79dc9cf3e0b353f850dc12b647ed561c268c2829a774afb3e47bcfb3be796` |
| `sub-Leu/sub-Leu_ses-Leu++l16403++PostMPTP++Depth26400um++19931130_behavior+ecephys.nwb` | 1,070,484 | `6a07afbe53f2863074d89c1fc07a8c113fd1a23fc4056989d6ffb29053f3870a` |
| `sub-Leu/sub-Leu_ses-Leu++l16501++PostMPTP++Depth25000um++19931201_behavior+ecephys.nwb` | 935,981 | `fc1799e9e8b9a0788652e678d9e7fae67ede63f759d04c338d0e4d9c0e00d35d` |
| `sub-Leu/sub-Leu_ses-Leu++l4701++PreMPTP++Depth22360um++19920806_behavior+ecephys.nwb` | 794,378 | `f3254dc65cb812affd3bd15d2d3876414bacc4929d5f87b5c598ab3babf973da` |
| `sub-Leu/sub-Leu_ses-Leu++l4702++PreMPTP++Depth23540um++19920806_behavior+ecephys.nwb` | 771,676 | `f6dd5abf24612e67a6f3ebc5562d55408698a5790248b6a1ad218ef56ed4b3bc` |
| `sub-Leu/sub-Leu_ses-Leu++l5001++PreMPTP++Depth23360um++19920810_behavior+ecephys.nwb` | 758,574 | `76cd8fe94c8ee92da024dd47456fb6776d8102e15de964ff049778258e26738f` |
| `sub-Leu/sub-Leu_ses-Leu++l5002++PreMPTP++Depth23170um++19920810_behavior+ecephys.nwb` | 763,689 | `213f96228a30b12cb1cc4904d778a9541638e3c3bc74b17a2e925bc3412cb230` |
| `sub-Leu/sub-Leu_ses-Leu++l5101++PreMPTP++Depth23210um++19920811_behavior+ecephys.nwb` | 730,543 | `d9347cf4cca882603b1f4f707f73323a6a25f23152a8753f5f5533ea93cdbe03` |
| `sub-Leu/sub-Leu_ses-Leu++l5102++PreMPTP++Depth22400um++19920811_behavior+ecephys.nwb` | 771,714 | `d2af4d03ee2185596955857c79916ba24f321d74469807e64c31f6424ea66604` |
| `sub-Leu/sub-Leu_ses-Leu++l5201++PreMPTP++Depth21710um++19920812_behavior+ecephys.nwb` | 777,973 | `325972a6f0ac13e8ae3a0e145dbb65da02fab93767c54b825addf31868a208fa` |
| `sub-Leu/sub-Leu_ses-Leu++l5401++PreMPTP++Depth22550um++19920813_behavior+ecephys.nwb` | 787,345 | `adbc29bbb4da1cd0244a2c207ef67b5196d5ae6ad404a5b4fe827820a4aeedd2` |
| `sub-Leu/sub-Leu_ses-Leu++l5501++PreMPTP++Depth25310um++19920814_behavior+ecephys.nwb` | 758,991 | `fd94b3676d1b5c08498dab1f2768fff19671ae82ac2cd3fddc7f6b7409d1c618` |
| `sub-Leu/sub-Leu_ses-Leu++l5502++PreMPTP++Depth24200um++19920814_behavior+ecephys.nwb` | 759,486 | `68eb1d46172ae5625aea32b0fa9d2629aab6ca45b0576be2b1f2f3556a6ff359` |
| `sub-Leu/sub-Leu_ses-Leu++l5601++PreMPTP++Depth25240um++19920817_behavior+ecephys.nwb` | 776,742 | `b6db5dcb78de90d5b1fdcf5308b25b27ce2fdfce6fa74f1cefefab1971f47cfb` |
| `sub-Leu/sub-Leu_ses-Leu++l5602++PreMPTP++Depth21020um++19920817_behavior+ecephys.nwb` | 768,571 | `05a05871e4b30d4eb02819e25ff60b9b71b301da3ed9d5c0a607b1e1888353fb` |
| `sub-Leu/sub-Leu_ses-Leu++l5603++PreMPTP++Depth21070um++19920817_behavior+ecephys.nwb` | 761,931 | `5166fe3c7dfa84683d91bf69051c86bebca25bcb00953d736a88bb1eb1d1a25c` |
| `sub-Leu/sub-Leu_ses-Leu++l5701++PreMPTP++Depth21750um++19920818_behavior+ecephys.nwb` | 714,503 | `0e20f9a4e0d18d6a19fbb9b9a4fdb40f2a0e210386f10edfd333232a8d6dc2b5` |
| `sub-Leu/sub-Leu_ses-Leu++l6001++PreMPTP++Depth24180um++19920820_behavior+ecephys.nwb` | 765,989 | `0d0b86c3b1a5da945b646c9e11cfd02c08c92316d3c490c8532e4bae747eab6f` |
| `sub-Leu/sub-Leu_ses-Leu++l6002++PreMPTP++Depth22120um++19920820_behavior+ecephys.nwb` | 764,221 | `83262d9e57eeab5869f887e0f6ca18662008f004bd45a76f20547fdde895036c` |
| `sub-Leu/sub-Leu_ses-Leu++l6003++PreMPTP++Depth22330um++19920820_behavior+ecephys.nwb` | 746,497 | `dbd9f1178ad21ff46d06557aa1b167c63e0ed1755017e14b3e3b3d839b61388f` |
| `sub-Leu/sub-Leu_ses-Leu++l6004++PreMPTP++Depth22680um++19920820_behavior+ecephys.nwb` | 783,182 | `46a4cb5028c4e544c005bf62550de0efdbf1d0f8cdce9849e9f5e167f30bb5a5` |
| `sub-Leu/sub-Leu_ses-Leu++l6101++PreMPTP++Depth22630um++19920821_behavior+ecephys.nwb` | 771,165 | `96f1ec76084a06faa90f6b2544d5113690df17df1c3748b25262bc7b35720262` |
| `sub-Leu/sub-Leu_ses-Leu++l6102++PreMPTP++Depth22920um++19920821_behavior+ecephys.nwb` | 764,444 | `490106f14c29e669d620cfd4b05bf76f509212cd0751db3fbfdb4c9df3c8c514` |
| `sub-Leu/sub-Leu_ses-Leu++l6201++PreMPTP++Depth23000um++19920930_behavior+ecephys.nwb` | 781,797 | `e12b420e7df0cf205baf1f75ad23f1294c95cb8edb55d5cda27199233187f5fb` |
| `sub-Leu/sub-Leu_ses-Leu++l6601++PreMPTP++Depth20680um++19921002_behavior+ecephys.nwb` | 772,884 | `f1b10067d67f685ee87d41bce0f4718e2eb69f1f7a68f2a0f5fb0647acbca555` |
| `sub-Leu/sub-Leu_ses-Leu++l6702++PreMPTP++Depth21690um++19921004_behavior+ecephys.nwb` | 785,012 | `19ff73a03c3ea7aa53fd3f130ca76fa496ca4862439975d2ec3dc00d9813db73` |
| `sub-Leu/sub-Leu_ses-Leu++l6703++PreMPTP++Depth22060um++19921004_behavior+ecephys.nwb` | 755,587 | `a2f4979ae0397db21fd2ddd4c6ee1c9320868520bad33392c50787156b469bbb` |
| `sub-Leu/sub-Leu_ses-Leu++l6801++PreMPTP++Depth23660um++19921005_behavior+ecephys.nwb` | 765,927 | `c1682adbfe1e8213fc6ac5c63690b39b3f5bad88b340103f4c27399f325a0666` |
| `sub-Leu/sub-Leu_ses-Leu++l6802++PreMPTP++Depth23510um++19921005_behavior+ecephys.nwb` | 778,979 | `c3f459ec0289e991832067d2fd989d771992e701ad47673868f2649b272f9ec7` |
| `sub-Leu/sub-Leu_ses-Leu++l7001++PreMPTP++Depth21780um++19921007_behavior+ecephys.nwb` | 780,838 | `2f415d407fadaf967f01ce253f9b8a113c9a7fc552377ccb80f0c048ab4b14a6` |
| `sub-Leu/sub-Leu_ses-Leu++l7101++PreMPTP++Depth23680um++19921008_behavior+ecephys.nwb` | 785,806 | `9f32614c06901c4cbb5b79135228e508c5368ecd34b20b1be3d6e6c29e04a277` |
| `sub-Leu/sub-Leu_ses-Leu++l7102++PreMPTP++Depth22590um++19921008_behavior+ecephys.nwb` | 782,092 | `2b9ef5f449f678d7ce94fd40f61a189b631e4df9ecc6180cb8c2c701fd2acd7c` |
| `sub-Leu/sub-Leu_ses-Leu++l7103++PreMPTP++Depth22750um++19921008_behavior+ecephys.nwb` | 770,253 | `67397e410380b72f0decb50112f0bc6efdbe98d7e7fddc8e2605e6882d117e76` |
| `sub-Leu/sub-Leu_ses-Leu++l7201++PreMPTP++Depth22710um++19921009_behavior+ecephys.nwb` | 771,355 | `e70b04d922950508b891c72a896d3c3dadd3f5b250af148106e74549e825d46c` |
| `sub-Leu/sub-Leu_ses-Leu++l7202++PreMPTP++Depth22830um++19921009_behavior+ecephys.nwb` | 761,456 | `ad53e2508af42484b1a4f3f531a3e6da0b6bfe0867c8f2097cd540d0f187b1df` |
| `sub-Leu/sub-Leu_ses-Leu++l7301++PreMPTP++Depth22660um++19921011_behavior+ecephys.nwb` | 781,823 | `76b85e6d82187d4d2d4a5460fe5ca11d69f60b7bbcc0b8fef7f1016c45d046f0` |
| `sub-Leu/sub-Leu_ses-Leu++l7401++PreMPTP++Depth24760um++19921012_behavior+ecephys.nwb` | 775,118 | `44e56f5e451a65372fd4117348abbd553fed805ee4ea1ccb3ba1e2b77eb39716` |
| `sub-Leu/sub-Leu_ses-Leu++l7501++PreMPTP++Depth25910um++19921013_behavior+ecephys.nwb` | 793,302 | `7ad3c96cf7cfd054c84071702c395dd7dd076abe8c6f83288c72ab0b65559ca9` |
| `sub-Leu/sub-Leu_ses-Leu++l7504++PreMPTP++Depth23240um++19921013_behavior+ecephys.nwb` | 778,073 | `bb5e33d23903cf0e6272176bc9f803d4019836ebbce122cf10abfd320d29cdb4` |
| `sub-Leu/sub-Leu_ses-Leu++l7505++PreMPTP++Depth23470um++19921013_behavior+ecephys.nwb` | 806,217 | `b5dcc712b276ed270f0d77af3702e7188767136621f110c9f5302c1fb5cfb2ff` |
| `sub-Leu/sub-Leu_ses-Leu++l7601++PreMPTP++Depth25200um++19921014_behavior+ecephys.nwb` | 760,736 | `c0d1421bed6761300d730a2053a3eb37ae8b9b2cbe27bcb4e990e7faa3d24a2a` |
| `sub-Leu/sub-Leu_ses-Leu++l7602++PreMPTP++Depth21040um++19921014_behavior+ecephys.nwb` | 766,741 | `cf2ce00cc25a04ba0786e5546633c28a75913e455343f320739936933a982fbe` |
| `sub-Leu/sub-Leu_ses-Leu++l7603++PreMPTP++Depth21360um++19921014_behavior+ecephys.nwb` | 778,569 | `8fce2ffe30e93359a4d09356acec9bc02d4cd4a983224816b71ceda6d72051a1` |
| `sub-Leu/sub-Leu_ses-Leu++l8701++PreMPTP++Depth21940um++19921213_behavior+ecephys.nwb` | 727,566 | `4d3c174e29d320a86ce877970f86cf51bdb4d8d56d3760e85b4bf06b4680a105` |
| `sub-Leu/sub-Leu_ses-Leu++l9001++PreMPTP++Depth23000um++19930113_behavior+ecephys.nwb` | 806,118 | `41d2253d184f1f5e7d18358fb62bb995927171c98ef99e75087dd50bae31e51c` |
| `sub-Leu/sub-Leu_ses-Leu++l9002++PreMPTP++Depth21670um++19930113_behavior+ecephys.nwb` | 785,803 | `ad5852d47bee84d51c49ad4a78b2d4d7f213b86ee384c42853821e1073bc7296` |
| `sub-Leu/sub-Leu_ses-Leu++l9101++PreMPTP++Depth22920um++19930114_behavior+ecephys.nwb` | 698,315 | `c2a3acbd5de3ceb631831d73683ce89931f1548c1e24313d2a029fdaad57853b` |
| `sub-Leu/sub-Leu_ses-Leu++l9102++PreMPTP++Depth23370um++19930114_behavior+ecephys.nwb` | 694,092 | `a8a6e69bda0eb15b97b56f96163c2357ac3b0a006a6ed374d475a3c9c7b4a5dc` |
| `sub-Leu/sub-Leu_ses-Leu++l9103++PreMPTP++Depth23710um++19930114_behavior+ecephys.nwb` | 723,472 | `86a6156e04da9a9f3a1cdeeafa9765ec5dbf138c08c62b564bc89f3a04a091eb` |
| `sub-Leu/sub-Leu_ses-Leu++l9204++PreMPTP++Depth24860um++19930116_behavior+ecephys.nwb` | 747,919 | `77bc7a68ece84a230d91e42477595e9d805899142c4fe7c4dc3bd368533ced2a` |
| `sub-Leu/sub-Leu_ses-Leu++l9301++PreMPTP++Depth25100um++19930117_behavior+ecephys.nwb` | 731,408 | `6aca133cb4961257b98511e245ea1fecb518d2fa04de456eae18764cc0f4db30` |
| `sub-Leu/sub-Leu_ses-Leu++l9601++PreMPTP++Depth23840um++19930120_behavior+ecephys.nwb` | 700,491 | `20ee9c7645f28dfaf37f704ab401de96e5d399db50bb408fe79d60f2da2cc9fc` |
| `sub-Leu/sub-Leu_ses-Leu++l9602++PreMPTP++Depth23130um++19930120_behavior+ecephys.nwb` | 717,904 | `6aec1783dfe4662fe6c4dbf9ae9a0a16160d3c5874b3e8ce476e6d0f610bc618` |
| `sub-Leu/sub-Leu_ses-Leu++l9801++PreMPTP++Depth24000um++19930121_behavior+ecephys.nwb` | 767,744 | `7e061ccf3bcab1f798bfb34d7b54af66a216dc257597fbf166843aebe37fb8e8` |
| `sub-Leu/sub-Leu_ses-Leu++l9802++PreMPTP++Depth22870um++19930121_behavior+ecephys.nwb` | 805,546 | `0bbf1af2c74473c58d8da0836f52a397327f48731d902fb63ff6603e9110bb4d` |
| `sub-Leu/sub-Leu_ses-Leu++l9803++PreMPTP++Depth23390um++19930121_behavior+ecephys.nwb` | 758,330 | `4184d23283f10d4eb2ec238187cb9a7515f94c817dc03bd544126cfc6ce725bc` |
| `sub-Leu/sub-Leu_ses-Leu++l9901++PreMPTP++Depth23580um++19930122_behavior+ecephys.nwb` | 779,811 | `2048bf50e9884bdfa7c4c94188b6ef3223f6ceba51f6070599a4c1bcf447ac71` |
| `sub-Venus/sub-Venus_ses-Venus++v0502++PreMPTP++Depth22130um++19990406_behavior+ecephys.nwb` | 4,918,459 | `0adc6c2fda1708a1834ff0b5b139619b1c6164353f22f8e2636fb321359fbc8a` |
| `sub-Venus/sub-Venus_ses-Venus++v0601++PreMPTP++Depth19500um++19990407_behavior+ecephys.nwb` | 4,740,830 | `9a99c58c0ba5363a217c70b5f028d0e75c3441528c65cf52e1d0c672c8c0ae3e` |
| `sub-Venus/sub-Venus_ses-Venus++v1001++PreMPTP++Depth19000um++19990409_behavior+ecephys.nwb` | 4,108,702 | `79bbd8c4f2b586bf282011594f0951f313eb4307bae1ab2482e3fefd4936a79e` |
| `sub-Venus/sub-Venus_ses-Venus++v1002++PreMPTP++Depth19800um++19990409_behavior+ecephys.nwb` | 4,744,519 | `5e559315fddc84cd7285941cd109b27183caf1ac285365dc211c711c449f5574` |
| `sub-Venus/sub-Venus_ses-Venus++v1003++PreMPTP++Depth20000um++19990409_behavior+ecephys.nwb` | 4,451,349 | `65dd0eb8c3c9549c681d8b725ff81df69bf057b9bccd4e53aa9c82bc6592382f` |
| `sub-Venus/sub-Venus_ses-Venus++v1004++PreMPTP++Depth20470um++19990409_behavior+ecephys.nwb` | 3,928,963 | `cf176a84067651b9be12762f3231f21be99a54d5501bdc7f800f2860c2bc073b` |
| `sub-Venus/sub-Venus_ses-Venus++v1005++PreMPTP++Depth17880um++19990412_behavior+ecephys.nwb` | 4,871,204 | `2d9b59e9ca59fb21e4e97bf66adf8ac7e548139c503362f8f34a671fc2cdc15a` |
| `sub-Venus/sub-Venus_ses-Venus++v1006++PreMPTP++Depth18770um++19990412_behavior+ecephys.nwb` | 5,176,442 | `5aab40145749dae90499fe9e10930334d689326a98122e3c17400565f06c0951` |
| `sub-Venus/sub-Venus_ses-Venus++v1101++PreMPTP++Depth17900um++19990413_behavior+ecephys.nwb` | 2,967,793 | `3b5d300e88019bbbec5de3a7ad791db57307d74ecc14b699e637339cb2d83c9f` |
| `sub-Venus/sub-Venus_ses-Venus++v1102++PreMPTP++Depth17410um++19990413_behavior+ecephys.nwb` | 2,809,589 | `229c0bb7f0d49389fb6dc4965362fb1c0d19e998e91f5dacb8a8e1ac3897134a` |
| `sub-Venus/sub-Venus_ses-Venus++v1103++PreMPTP++Depth18000um++19990413_behavior+ecephys.nwb` | 4,549,085 | `7df975186d2c5f6ab1125f8df01b488ed65ac799b191139e15089f3a8b77b200` |
| `sub-Venus/sub-Venus_ses-Venus++v1301++PreMPTP++Depth18200um++19990415_behavior+ecephys.nwb` | 2,738,267 | `b60bc9172357d0529ac034c697135105110a03bdde893ff9c3f9fe6d41ef0b4a` |
| `sub-Venus/sub-Venus_ses-Venus++v1302++PreMPTP++Depth18770um++19990415_behavior+ecephys.nwb` | 4,149,832 | `fef36cc370e54cbd06d877909312cac68e4baba8a1fe8d0949aad47e45f7f5eb` |
| `sub-Venus/sub-Venus_ses-Venus++v1303++PreMPTP++Depth18250um++19990415_behavior+ecephys.nwb` | 4,574,417 | `9a78e5a26ab792b974d4b4efba3ddde28709a762b186d651db95f917607a37a1` |
| `sub-Venus/sub-Venus_ses-Venus++v1304++PreMPTP++Depth19350um++19990415_behavior+ecephys.nwb` | 4,111,062 | `998cd10a2a226b2094c541fc0b4713d88d59d803f8e0fd9a704367c92c3ae84e` |
| `sub-Venus/sub-Venus_ses-Venus++v1305++PreMPTP++Depth18430um++19990415_behavior+ecephys.nwb` | 3,614,980 | `2ebe4d51dd16e2b6e22b39c107903e29d5234e6fe8f516047c3953773c28c521` |
| `sub-Venus/sub-Venus_ses-Venus++v1401++PreMPTP++Depth22990um++19990511_behavior+ecephys.nwb` | 4,928,637 | `ff72a38f5380d9510badf39e86d6dcfe343d6f133fc816ca6555ec0ffd1c4498` |
| `sub-Venus/sub-Venus_ses-Venus++v1402++PreMPTP++Depth23700um++19990511_behavior+ecephys.nwb` | 5,093,591 | `98fd30f620432e788b4edb2b697f6409b84b7db29cdcd8d320cebaca55b54113` |
| `sub-Venus/sub-Venus_ses-Venus++v1403++PreMPTP++Depth23270um++19990512_behavior+ecephys.nwb` | 4,210,194 | `267be750438423360efeca2eca5063edafc0daedebaa76810aaa2a16348b7f62` |
| `sub-Venus/sub-Venus_ses-Venus++v1501++PreMPTP++Depth19700um++19990513_behavior+ecephys.nwb` | 10,057,902 | `1a892f28b1d4739af9836d755c83933a703a445e9210323cf8fc000c2cfa2a31` |
| `sub-Venus/sub-Venus_ses-Venus++v1601++PreMPTP++Depth17800um++19990517_behavior+ecephys.nwb` | 8,287,805 | `f2cc2bc7e9b2b25944f6528f8f465728e7ea8e1d91c1b9e3eec3c58e4b8e81e2` |
| `sub-Venus/sub-Venus_ses-Venus++v1602++PreMPTP++Depth18000um++19990517_behavior+ecephys.nwb` | 6,919,618 | `232d38a16243dd2e9c5e40840e35e82a36619fc74a70ea3e9ad41836ad8b6fe2` |
| `sub-Venus/sub-Venus_ses-Venus++v1702++PreMPTP++Depth17500um++19990518_behavior+ecephys.nwb` | 9,494,777 | `e1e6ee38f8177d6f97e63baa78a3eb50a687d82d2076e6394fb8c617f466daca` |
| `sub-Venus/sub-Venus_ses-Venus++v1703++PreMPTP++Depth18200um++19990518_behavior+ecephys.nwb` | 9,695,929 | `6ab15e75034299fe77f5ce45889b1b958e677d97b2291b56d001a7a689652b7f` |
| `sub-Venus/sub-Venus_ses-Venus++v1801++PreMPTP++Depth17900um++19990520_behavior+ecephys.nwb` | 3,290,924 | `f9edc4a71f0351020a2024aa00b2228e06cf803328702353eda05909b644694d` |
| `sub-Venus/sub-Venus_ses-Venus++v1802++PreMPTP++Depth18190um++19990520_behavior+ecephys.nwb` | 5,452,563 | `4e9455a5d6f4d23a6dcfcc0f7c9decc93ebca71704a817b4c288ca7c3320511b` |
| `sub-Venus/sub-Venus_ses-Venus++v1901++PreMPTP++Depth18570um++19990520_behavior+ecephys.nwb` | 5,707,341 | `5b51715770b2762cd6d37973701616a63f1199051cf64eb4c443c14f856adb33` |
| `sub-Venus/sub-Venus_ses-Venus++v1902++PreMPTP++Depth18500um++19990520_behavior+ecephys.nwb` | 11,036,625 | `38899eb4e7c8e09e74105c8b0a0ab3d8fc4ea74b29170afc7d17f9695ae2f2f4` |
| `sub-Venus/sub-Venus_ses-Venus++v2001++PreMPTP++Depth22520um++19990524_behavior+ecephys.nwb` | 3,466,549 | `b1c1e0a68981db265a644f223c829717f7790d157221cea7c6cfea4f2543dfca` |
| `sub-Venus/sub-Venus_ses-Venus++v2301++PreMPTP++Depth16780um++19990526_behavior+ecephys.nwb` | 5,369,994 | `1eb15293f063dd7af714559a389d71f4eb8d95cc392efe8b7ab68a7946816a5e` |
| `sub-Venus/sub-Venus_ses-Venus++v2302++PreMPTP++Depth16900um++19990526_behavior+ecephys.nwb` | 5,222,154 | `7e9511f83e8024a2f67084af0fd105ab91e2a21f6c075d93ba0b7236a1d2334a` |
| `sub-Venus/sub-Venus_ses-Venus++v2401++PreMPTP++Depth22400um++19990526_behavior+ecephys.nwb` | 4,010,727 | `d9db915ea20962b9b3611c7f5dd2981876a37849efcc2042cb5c3da6a8b8b423` |
| `sub-Venus/sub-Venus_ses-Venus++v2501++PreMPTP++Depth20670um++19990527_behavior+ecephys.nwb` | 4,465,692 | `ace13b9f3039c1a890d63e2cfa24e74a47f09241dac429cb1a076b2c42bba7c6` |
| `sub-Venus/sub-Venus_ses-Venus++v2502++PreMPTP++Depth20100um++19990527_behavior+ecephys.nwb` | 7,748,033 | `0d8c06bf52616a53961d26c63bb95119187a07908b3fd79dbb2f1c3797432847` |
| `sub-Venus/sub-Venus_ses-Venus++v2601++PreMPTP++Depth18560um++19990601_behavior+ecephys.nwb` | 4,339,376 | `ebe75d6703886fe340ec8440d6c16123a83309aefdf98813e56842395efb0c3b` |
| `sub-Venus/sub-Venus_ses-Venus++v2602++PreMPTP++Depth18720um++19990601_behavior+ecephys.nwb` | 2,817,285 | `34f2e128c8b44a359a1982ab3345398b059fa2a7cd3bf4c00bfbfeb6ba27e78b` |
| `sub-Venus/sub-Venus_ses-Venus++v2701++PreMPTP++Depth19650um++19990607_behavior+ecephys.nwb` | 8,709,936 | `9f11a9f94227882eec772dfddf5880e080f8a09998d3a7d18f292e8745801a49` |
| `sub-Venus/sub-Venus_ses-Venus++v2703++PreMPTP++Depth19880um++19990607_behavior+ecephys.nwb` | 5,539,928 | `eb202a0c33e57e32ca018b8b2f59409c9420c058c8640fdfaad998fab3fe474f` |
| `sub-Venus/sub-Venus_ses-Venus++v2704++PreMPTP++Depth19400um++19990608_behavior+ecephys.nwb` | 4,558,551 | `0945b4f143105f6e2da8506328651539ae5ab488bdea966878d89c9669b85080` |
| `sub-Venus/sub-Venus_ses-Venus++v2705++PreMPTP++Depth19720um++19990608_behavior+ecephys.nwb` | 5,127,426 | `2f415e99f6437ec26c02c5178163e69da915b3fdb0add59ca44136c591bc7c96` |
| `sub-Venus/sub-Venus_ses-Venus++v2706++PreMPTP++Depth19980um++19990608_behavior+ecephys.nwb` | 4,324,501 | `7f1d6eb64c7234d4e9b619573f2c4df9216d10524ad4c5beb84340f2c304f44e` |
| `sub-Venus/sub-Venus_ses-Venus++v2707++PreMPTP++Depth20940um++19990609_behavior+ecephys.nwb` | 3,204,503 | `d7c250d63236c97fd9d8360bb50898ff4e35039c2926ca7b40a113ad69e3c03c` |
| `sub-Venus/sub-Venus_ses-Venus++v2801++PreMPTP++Depth18750um++19990610_behavior+ecephys.nwb` | 2,798,776 | `3a56db0e9fdcf5937f39193d3ffbc583b90f205913e47227115a75971a95e73d` |
| `sub-Venus/sub-Venus_ses-Venus++v2802++PreMPTP++Depth19600um++19990610_behavior+ecephys.nwb` | 5,859,708 | `e70081449b6e519ae80a5367737697f844f5daca344d14e1e1ce465665dd73d1` |
| `sub-Venus/sub-Venus_ses-Venus++v2803++PreMPTP++Depth19900um++19990610_behavior+ecephys.nwb` | 2,420,158 | `950576da87c9d2aa063ab510aaa00727e1267211a2fcbba7a8173da01795f7da` |
| `sub-Venus/sub-Venus_ses-Venus++v2804++PreMPTP++Depth19300um++19990611_behavior+ecephys.nwb` | 3,892,568 | `3cb1bf18469ce19a4481058b5142a48fa8b50f2177b1bf76a29134126a022b24` |
| `sub-Venus/sub-Venus_ses-Venus++v2805++PreMPTP++Depth19940um++19990611_behavior+ecephys.nwb` | 4,898,907 | `3b964eb21f9c67b66b1e9c2efeadc06bf4df201ab45a7012d54561391e9b5cdf` |
| `sub-Venus/sub-Venus_ses-Venus++v2806++PreMPTP++Depth19800um++19990611_behavior+ecephys.nwb` | 5,856,488 | `e0b602c0985e2d8678e8f9377a80fba2c6d69f15080620a0e64eb905f0371940` |
| `sub-Venus/sub-Venus_ses-Venus++v2807++PreMPTP++Depth18530um++19990616_behavior+ecephys.nwb` | 3,815,307 | `77b8fe9d8bcd904b7403169a6e179bf36b92fc171e290c4dcdc03f588eb672d5` |
| `sub-Venus/sub-Venus_ses-Venus++v2808++PreMPTP++Depth18800um++19990616_behavior+ecephys.nwb` | 4,222,874 | `15548a919802ba1c8b767af050ab9a7396a21ca86a619225ed5c99848b4132d1` |
| `sub-Venus/sub-Venus_ses-Venus++v2809++PreMPTP++Depth19100um++19990616_behavior+ecephys.nwb` | 6,431,361 | `a9a6fc929c70ab6016c460565066d41927a00e27645032f7de749e211619816f` |
| `sub-Venus/sub-Venus_ses-Venus++v2810++PreMPTP++Depth18900um++19990617_behavior+ecephys.nwb` | 3,927,527 | `c3eb6bbb7571de4ec5841b7fb1c039bb88a7875088cb627f8237ade19f16c623` |
| `sub-Venus/sub-Venus_ses-Venus++v2811++PreMPTP++Depth19000um++19990617_behavior+ecephys.nwb` | 4,940,921 | `968f62f962e0030e519818aba1764e831bf01ca9dd9f5974b9b539000214a22f` |
| `sub-Venus/sub-Venus_ses-Venus++v2901++PreMPTP++Depth20550um++19990618_behavior+ecephys.nwb` | 3,472,258 | `dfe58f3ca564a0a3ae56c1b14727b4bb1d1f266f47f205e6fe82b207372f1528` |
| `sub-Venus/sub-Venus_ses-Venus++v2902++PreMPTP++Depth21000um++19990618_behavior+ecephys.nwb` | 4,636,504 | `fd3c1162fe1287090bfdf35ee48db59810fd750c5cb3b1c9cf908270b706993f` |
| `sub-Venus/sub-Venus_ses-Venus++v2903++PreMPTP++Depth21900um++19990618_behavior+ecephys.nwb` | 5,280,110 | `f94ca47e47b18ef4b9b6eb832847c5db2f5afa9b001f594b9d5477b3bc660cc1` |
| `sub-Venus/sub-Venus_ses-Venus++v2904++PreMPTP++Depth22110um++19990621_behavior+ecephys.nwb` | 4,810,951 | `f4e7e34c7eb504c56798532802cea6af215a36b89646c43e7be97dfc900e31af` |
| `sub-Venus/sub-Venus_ses-Venus++v2905++PreMPTP++Depth22130um++19990621_behavior+ecephys.nwb` | 3,111,606 | `eedcd2cdce08c3bc4a2bbd4fb8e2fb778d0a0ddcdc3b8d9042c8454671892254` |
| `sub-Venus/sub-Venus_ses-Venus++v2906++PreMPTP++Depth22900um++19990621_behavior+ecephys.nwb` | 5,332,183 | `7e062001d97d3a7dc6a4fcf6d12e7a1bd2df631169d36169a5511998f7ac917f` |
| `sub-Venus/sub-Venus_ses-Venus++v2907++PreMPTP++Depth22400um++19990621_behavior+ecephys.nwb` | 4,956,828 | `6dcbea74bd9b8d2bde5dabef0e7c20d7cbf3c56adba8912a09877ef5e43ec464` |
| `sub-Venus/sub-Venus_ses-Venus++v3001++PreMPTP++Depth17500um++19990623_behavior+ecephys.nwb` | 3,748,146 | `8e00e5e5d82afa8754356c32aa5d4ac6e1bba37ba91a53516d4da1f905b20246` |
| `sub-Venus/sub-Venus_ses-Venus++v3002++PreMPTP++Depth17800um++19990623_behavior+ecephys.nwb` | 4,695,357 | `909e2de64383c3f041db72b539dae96cb2f97e008cd0a8ff89d36edd54bd55e8` |
| `sub-Venus/sub-Venus_ses-Venus++v3003++PreMPTP++Depth18230um++19990623_behavior+ecephys.nwb` | 3,938,068 | `e818b2a60df6da425d4aa29befe4dfcb6431473b2797b4f2b499f02f0b8082d0` |
| `sub-Venus/sub-Venus_ses-Venus++v3004++PreMPTP++Depth17600um++19990623_behavior+ecephys.nwb` | 4,544,343 | `9a379eeb48e5ff7487b134d9a7afca47d7723967e395aff92c04ff115f67cc71` |
| `sub-Venus/sub-Venus_ses-Venus++v3005++PreMPTP++Depth17700um++19990623_behavior+ecephys.nwb` | 2,586,949 | `d50be27452b7023afb7f158596fc4eebc228a131428d6a6a9b939bb6330fef6d` |
| `sub-Venus/sub-Venus_ses-Venus++v3006++PreMPTP++Depth18200um++19990623_behavior+ecephys.nwb` | 5,083,868 | `4675391746a4ce8956fed81b6ef2fdf13b7e4a4a71c8478b521ad145c48c0a1f` |
| `sub-Venus/sub-Venus_ses-Venus++v3007++PreMPTP++Depth18400um++19990623_behavior+ecephys.nwb` | 5,123,146 | `158096557d4516f745f738d80aba5beee06727c864480330288a185e8ac5fb66` |
| `sub-Venus/sub-Venus_ses-Venus++v3101++PreMPTP++Depth17450um++19990625_behavior+ecephys.nwb` | 3,384,295 | `01d6f42eaae3d4fa1c60326df37a56ab44948300aefe25b9485e2fe2099f7628` |
| `sub-Venus/sub-Venus_ses-Venus++v3102++PreMPTP++Depth17600um++19990625_behavior+ecephys.nwb` | 2,780,691 | `8331ff92cbd1d87319fbfcfdf4ecd1600aebe4f28581345d8be7632e846d4b48` |
| `sub-Venus/sub-Venus_ses-Venus++v3103++PreMPTP++Depth17800um++19990625_behavior+ecephys.nwb` | 4,157,889 | `570b0400925004b8cff22112de39544a27b67d02288e4e4017fd4e1b5c64caca` |
| `sub-Venus/sub-Venus_ses-Venus++v3104++PreMPTP++Depth18160um++19990625_behavior+ecephys.nwb` | 4,068,598 | `4cc9f5f0cf2e1c439b3e79cc0e3e164d506de2622607a20ea640a3f836517841` |
| `sub-Venus/sub-Venus_ses-Venus++v3105++PreMPTP++Depth18200um++19990628_behavior+ecephys.nwb` | 3,257,537 | `777a9aeb5a1eb0df4ba10ab4c0dc5d76e72b882c462b0a0110dc34d1dbb007af` |
| `sub-Venus/sub-Venus_ses-Venus++v3106++PreMPTP++Depth18500um++19990628_behavior+ecephys.nwb` | 3,230,394 | `9164db6160deb48e16d1dd6f3857336dd81de4f997badf1c7aeb1cd08c3df65a` |
| `sub-Venus/sub-Venus_ses-Venus++v3107++PreMPTP++Depth18100um++19990629_behavior+ecephys.nwb` | 3,285,020 | `778746b0006dc9f1621e9b8ed5d14c71e684d4e8b5440d2e152ce9a5fc0be45f` |
| `sub-Venus/sub-Venus_ses-Venus++v3108++PreMPTP++Depth18300um++19990629_behavior+ecephys.nwb` | 3,536,129 | `86ff02921f48ef6d176af8d562ed29ffa97f8115e747b67e01a220e186eaa544` |
| `sub-Venus/sub-Venus_ses-Venus++v3109++PreMPTP++Depth18370um++19990629_behavior+ecephys.nwb` | 3,610,962 | `b23bca5a9af5e21a0da344a63fe56651928ea0dc7d06e44dbe51e7681a4c3bde` |
| `sub-Venus/sub-Venus_ses-Venus++v3201++PreMPTP++Depth18020um++19990629_behavior+ecephys.nwb` | 3,105,730 | `f6adcea3cbf33a53477081efc1516ae1bc5ad15fc6e920386f7f7c11c791d669` |
| `sub-Venus/sub-Venus_ses-Venus++v3202++PreMPTP++Depth19100um++19990630_behavior+ecephys.nwb` | 6,843,362 | `a591e8e0623d807ea49438b3cf360fc9180a97ea73e399417bad9007e6561c5b` |
| `sub-Venus/sub-Venus_ses-Venus++v3203++PreMPTP++Depth19300um++19990630_behavior+ecephys.nwb` | 3,747,389 | `dbaabefc1b64ff8e4bdc01db0ca509959541e90a2b0c085343ddd1dacef173a3` |
| `sub-Venus/sub-Venus_ses-Venus++v3204++PreMPTP++Depth19500um++19990630_behavior+ecephys.nwb` | 7,699,709 | `545906d212e4313e157e306ee1297cb7da53802a55a0ccb7281bc047b60a6523` |
| `sub-Venus/sub-Venus_ses-Venus++v3206++PreMPTP++Depth18970um++19990701_behavior+ecephys.nwb` | 4,721,906 | `3ef0e30a2d89f8d074413ab095ad31f289fcef58e436b50bf65f7e15b3f90b00` |
| `sub-Venus/sub-Venus_ses-Venus++v3207++PreMPTP++Depth19360um++19990701_behavior+ecephys.nwb` | 5,038,637 | `0978f54e46170bf83344a7a60af823d82784aa407e3058f0b039f9f795c66857` |
| `sub-Venus/sub-Venus_ses-Venus++v3208++PreMPTP++Depth19680um++19990701_behavior+ecephys.nwb` | 3,062,764 | `8029e0f2b62de81f882ade4a33bf9cf12f9a98738201bd999eb49ce0b84efb8b` |
| `sub-Venus/sub-Venus_ses-Venus++v3209++PreMPTP++Depth19400um++19990706_behavior+ecephys.nwb` | 4,915,077 | `1ddd3d7b929f46bae218c6e64fc7ff7e0b73ae1cb4686bec3fab13ba015df873` |
| `sub-Venus/sub-Venus_ses-Venus++v3210++PreMPTP++Depth19900um++19990706_behavior+ecephys.nwb` | 5,459,055 | `5d9af9cc0f48de42b2fefb53dee338cabcff4cd673bebd393e45d210791d33ec` |
| `sub-Venus/sub-Venus_ses-Venus++v3211++PreMPTP++Depth20400um++19990706_behavior+ecephys.nwb` | 4,093,654 | `3a2004d0e574c24cbc5d06df4e4c0316c29e515857bcf4a05db1efc36f7f43cc` |
| `sub-Venus/sub-Venus_ses-Venus++v3212++PreMPTP++Depth18400um++19990707_behavior+ecephys.nwb` | 4,542,013 | `a7ffb1db18cd51d40dfddeddb4f29f6d744d4c21f3c58d33e636641155a40728` |
| `sub-Venus/sub-Venus_ses-Venus++v3213++PreMPTP++Depth18400um++19990707_behavior+ecephys.nwb` | 1,654,731 | `232beddea4371ea9395fc81459729a22225a2608b04a3688cb90ee21ad726fb8` |
| `sub-Venus/sub-Venus_ses-Venus++v3214++PreMPTP++Depth20370um++19990707_behavior+ecephys.nwb` | 5,396,049 | `f126d216326b82312c2596c3aa6be4a7b3f05a9bf9098453b772111f3d31042b` |
| `sub-Venus/sub-Venus_ses-Venus++v3215++PreMPTP++Depth19300um++19990708_behavior+ecephys.nwb` | 4,583,047 | `d7367ffd365eb4907d2ad30656b0b7e3445735907611d1649e58dbdcaf4d081a` |
| `sub-Venus/sub-Venus_ses-Venus++v3216++PreMPTP++Depth20500um++19990708_behavior+ecephys.nwb` | 4,725,407 | `9a57b443fd94000d48e90d01aac551319dc4164b1f0afb12fb5e2493f041c194` |
| `sub-Venus/sub-Venus_ses-Venus++v3217++PreMPTP++Depth20700um++19990708_behavior+ecephys.nwb` | 5,200,001 | `d9272581fece73afa1eb76c2e84b993dbdf0b28b2e4747c9b63519c1ecab7063` |
| `sub-Venus/sub-Venus_ses-Venus++v3218++PreMPTP++Depth20760um++19990708_behavior+ecephys.nwb` | 5,074,567 | `78eb23aa70491798ed930dbacfecaa62de53b503335be779f168838065e4e2cc` |
| `sub-Venus/sub-Venus_ses-Venus++v3219++PreMPTP++Depth20850um++19990708_behavior+ecephys.nwb` | 5,386,182 | `b6c7dfb136489748566e7651ed6bf6e827201d6e8c4cc403853641519d867b21` |
| `sub-Venus/sub-Venus_ses-Venus++v3220++PreMPTP++Depth20500um++19990709_behavior+ecephys.nwb` | 4,649,534 | `1acdb80b37e0d4b6a8394fe4a27a4293f4650871cc1e8a7b2238040673033b8a` |
| `sub-Venus/sub-Venus_ses-Venus++v3221++PreMPTP++Depth20570um++19990709_behavior+ecephys.nwb` | 5,128,207 | `b7837dec17a0a59a2898e12a2291602927c8142cc3fb40b7a22826872a1f3f4b` |
| `sub-Venus/sub-Venus_ses-Venus++v3222++PreMPTP++Depth20900um++19990709_behavior+ecephys.nwb` | 3,755,070 | `64c6dc9caea33fe3df5150ec812df549c0abde8599e7664506c03c541384b27e` |
| `sub-Venus/sub-Venus_ses-Venus++v3223++PreMPTP++Depth21150um++19990709_behavior+ecephys.nwb` | 5,364,013 | `2d2f6fa8fe3e8f641a425e587944be610daa8b5f95f83a164b8b0d9dba95678c` |
| `sub-Venus/sub-Venus_ses-Venus++v3224++PreMPTP++Depth20300um++19990712_behavior+ecephys.nwb` | 3,546,606 | `50273f4f1fc42c5987d01df7d0fdab28444523d8da958bf462c0c755364f49af` |
| `sub-Venus/sub-Venus_ses-Venus++v3225++PreMPTP++Depth22000um++19990712_behavior+ecephys.nwb` | 5,488,383 | `8b9115d18ddfa9aa7e5de393b6198f00eb9dda35f0822ccba775a4e0bfc10902` |
| `sub-Venus/sub-Venus_ses-Venus++v3226++PreMPTP++Depth22300um++19990712_behavior+ecephys.nwb` | 4,813,902 | `376f17a3dbdc1161ec1ef72ac742cc8210d0561a22b7adce60a108989f3c2feb` |
| `sub-Venus/sub-Venus_ses-Venus++v3227++PreMPTP++Depth21570um++19990713_behavior+ecephys.nwb` | 4,523,064 | `9c1233b33d68b1156d47f74eeb5fe9bf62f639308a3ffd27d58b9ee3546985de` |
| `sub-Venus/sub-Venus_ses-Venus++v3228++PreMPTP++Depth22260um++19990713_behavior+ecephys.nwb` | 4,459,386 | `ce29cf020e9b9dcfefb009c9ba1940d35308306d8fadc5d406ab03bdef4fc559` |
| `sub-Venus/sub-Venus_ses-Venus++v3229++PreMPTP++Depth22300um++19990713_behavior+ecephys.nwb` | 4,777,778 | `f2ae2450251d85611e876bdc93e32e72896c01fddd94c2a1601151ff82ef028f` |
| `sub-Venus/sub-Venus_ses-Venus++v3230++PreMPTP++Depth22370um++19990713_behavior+ecephys.nwb` | 4,854,360 | `f1c33b3f519edab3c41845ff7de2a6e98d6e2319ed484cf4fe6058064f6d0e4f` |
| `sub-Venus/sub-Venus_ses-Venus++v3301++PreMPTP++Depth17250um++19990714_behavior+ecephys.nwb` | 2,935,964 | `97bfb6a7a41eb75a6976fcc8dcf46011142b2ba9e4204555454fb18ef66743dc` |
| `sub-Venus/sub-Venus_ses-Venus++v3302++PreMPTP++Depth17360um++19990714_behavior+ecephys.nwb` | 5,452,333 | `c14ec52da18fe2e3161b7013253bf74b50e80f3caee692948569c9db6d8ab0cc` |
| `sub-Venus/sub-Venus_ses-Venus++v3303++PreMPTP++Depth17600um++19990714_behavior+ecephys.nwb` | 3,110,852 | `c62db8f6b920d6d8293b9d2a352c2b25b7a4c35db3dc91e33c6cb66b9b0cf8bc` |
| `sub-Venus/sub-Venus_ses-Venus++v3401++PreMPTP++Depth17750um++19990715_behavior+ecephys.nwb` | 4,330,541 | `56b12db3f0a403cdb1d0ede4b015eba817cf718a5652c057e923d7e2bedf94da` |
| `sub-Venus/sub-Venus_ses-Venus++v3402++PreMPTP++Depth18280um++19990715_behavior+ecephys.nwb` | 5,302,540 | `6c87152f4b46c8e2b4322c966bfc99bc2214c5fced02342abc68aab8c42503b7` |
| `sub-Venus/sub-Venus_ses-Venus++v3403++PreMPTP++Depth18400um++19990715_behavior+ecephys.nwb` | 5,036,565 | `23f699452a6b01bea098dd4dc070b6199a601fef5c01892f57ff81b40c98957c` |
| `sub-Venus/sub-Venus_ses-Venus++v3404++PreMPTP++Depth18710um++19990716_behavior+ecephys.nwb` | 5,176,973 | `6a95f51362edaad894a11a78d533eef98d64173c6b8714cae98d00fbd5cabfd3` |
| `sub-Venus/sub-Venus_ses-Venus++v3405++PreMPTP++Depth18780um++19990716_behavior+ecephys.nwb` | 5,061,519 | `3cc3bcaead72f04b8c52cff93dd864af4759fb04ed32e9687307f454ebddecb3` |
| `sub-Venus/sub-Venus_ses-Venus++v3501++PreMPTP++Depth20460um++19990716_behavior+ecephys.nwb` | 5,342,446 | `5d7c797be437ff90dcd2eece2b7f003899bf9ced670f6e558b682d5e85e48eb2` |
| `sub-Venus/sub-Venus_ses-Venus++v3502++PreMPTP++Depth23330um++19990719_behavior+ecephys.nwb` | 4,647,674 | `cdcba48f3b8cf116680f5d66ed0d536ea23de1dcf5fa909f468c37c28390127c` |
| `sub-Venus/sub-Venus_ses-Venus++v3503++PreMPTP++Depth23230um++19990719_behavior+ecephys.nwb` | 4,600,382 | `bd49588ad9c8b9fbd79e1bf1c96896cc7acc84127dfd370e8b645d3986fae908` |
| `sub-Venus/sub-Venus_ses-Venus++v3504++PreMPTP++Depth23420um++19990719_behavior+ecephys.nwb` | 4,663,679 | `6ead24e06933713d2a2b1525974086692f480bb312557a02ac1975a80f88cdca` |
| `sub-Venus/sub-Venus_ses-Venus++v3505++PreMPTP++Depth23070um++19990719_behavior+ecephys.nwb` | 5,680,315 | `c3a9e9be94d8424ef356c9676244aea15a56d6e60b3bc2d0cc2059db8f403334` |
| `sub-Venus/sub-Venus_ses-Venus++v3506++PreMPTP++Depth23460um++19990719_behavior+ecephys.nwb` | 3,904,575 | `6a5c47dde6418e12cbe4de7708e34774ef938a72020e18801177b99b2862b4a2` |
| `sub-Venus/sub-Venus_ses-Venus++v3601++PreMPTP++Depth18300um++19990728_behavior+ecephys.nwb` | 5,748,550 | `b5588b259d0336611308445e2e68cef39b30ca2f2159a64cffe00601348252a4` |
| `sub-Venus/sub-Venus_ses-Venus++v3602++PreMPTP++Depth18600um++19990728_behavior+ecephys.nwb` | 6,271,733 | `4c02723174c5841136990013acf17490906649267f968f13ce5c3ec691ed487b` |
| `sub-Venus/sub-Venus_ses-Venus++v3603++PreMPTP++Depth17870um++19990729_behavior+ecephys.nwb` | 4,864,676 | `372eb77f3ac3981d84360749a8751ceb30a3e6b8169c3501fc6e4219f810d16b` |
| `sub-Venus/sub-Venus_ses-Venus++v3604++PreMPTP++Depth17960um++19990729_behavior+ecephys.nwb` | 5,546,815 | `a0189c6995a0928153a7bf6c25ab89ac1ee5e283b866d6300bbc5bd49d318969` |
| `sub-Venus/sub-Venus_ses-Venus++v3605++PreMPTP++Depth18650um++19990729_behavior+ecephys.nwb` | 2,432,317 | `d20abbf0ede490223ddb66b8c3e98f05a14274ac0b06fe4aa506763c62d7e84f` |
| `sub-Venus/sub-Venus_ses-Venus++v3606++PreMPTP++Depth19420um++19990729_behavior+ecephys.nwb` | 4,702,419 | `693e35ae88873fc156e486683faaff82785dbb81ae7796061dc8925d40ba0c0c` |
| `sub-Venus/sub-Venus_ses-Venus++v3607++PreMPTP++Depth19650um++19990729_behavior+ecephys.nwb` | 10,327,660 | `d54aa4c73c0a6ed40a2ce830697424f04b0ba277bec2fc011dc1b2db0541671c` |
| `sub-Venus/sub-Venus_ses-Venus++v3608++PreMPTP++Depth19320um++19990729_behavior+ecephys.nwb` | 4,031,083 | `48c60297d2f875457a2cb74669c8ca7614fef47729d52653237d4eb9ee908c21` |
| `sub-Venus/sub-Venus_ses-Venus++v3609++PreMPTP++Depth19860um++19990729_behavior+ecephys.nwb` | 4,063,626 | `95a710e4cea40e3f8a6d0eca4486fb59595db4e6b65830a868f4a66c11429922` |
| `sub-Venus/sub-Venus_ses-Venus++v3701++PreMPTP++Depth19340um++19990803_behavior+ecephys.nwb` | 3,903,051 | `3b70a38b92cd406200ca02013b42e9613f336cdd0a95b2487b447951a878530f` |
| `sub-Venus/sub-Venus_ses-Venus++v3702++PreMPTP++Depth20330um++19990803_behavior+ecephys.nwb` | 6,013,237 | `716e0a93a32c93325380cff3e1dbf048e9b138696fda40b0c6d7e0a552e2ea18` |
| `sub-Venus/sub-Venus_ses-Venus++v3703++PreMPTP++Depth21200um++19990803_behavior+ecephys.nwb` | 4,031,428 | `27723e10526772b48a15e3d7686343b2f969b9e910c204b3513d1a7678b23cb9` |
| `sub-Venus/sub-Venus_ses-Venus++v3704++PreMPTP++Depth18400um++19990803_behavior+ecephys.nwb` | 4,538,118 | `cfa2b99baf529174769a7ccabe3aee8d587a4e709532882e02a897f6576a2073` |
| `sub-Venus/sub-Venus_ses-Venus++v3705++PreMPTP++Depth19660um++19990803_behavior+ecephys.nwb` | 3,158,288 | `9cf23817fd9cbb2843b338ed992f57b09c3f92ac9aa7a5fff447b151ab751682` |
| `sub-Venus/sub-Venus_ses-Venus++v3801++PreMPTP++Depth19900um++19990805_behavior+ecephys.nwb` | 2,959,386 | `14e5f7984b7b6b138d23217b2ac74ec1f4d6d152e64c982128745f44bc543fe5` |
| `sub-Venus/sub-Venus_ses-Venus++v3802++PreMPTP++Depth20400um++19990805_behavior+ecephys.nwb` | 5,109,372 | `b963e52ae88e1f2c987213d1c5b49b9dff8818a4d9524ba4dadf7c830a398f46` |
| `sub-Venus/sub-Venus_ses-Venus++v3803++PreMPTP++Depth21400um++19990805_behavior+ecephys.nwb` | 4,300,431 | `b8b614fd40e2f91c0a56df02e8900dde71344125dbe751b256f9655cbda1ba87` |
| `sub-Venus/sub-Venus_ses-Venus++v3901++PreMPTP++Depth18300um++19990806_behavior+ecephys.nwb` | 6,309,666 | `57048b9676f3108fcc04aaf70dc345429c21f53015ec79081e709c9afd96575f` |
| `sub-Venus/sub-Venus_ses-Venus++v3902++PreMPTP++Depth17780um++19990806_behavior+ecephys.nwb` | 5,045,686 | `b781ab51222b867823013c5c5d45c23c0a7773c7568fd08771b943e271407dd8` |
| `sub-Venus/sub-Venus_ses-Venus++v3903++PreMPTP++Depth18500um++19990806_behavior+ecephys.nwb` | 6,901,088 | `a0d307205592ce71e0240df3afe7a471b2fe53db046b8b6385eea2aea0a00826` |
| `sub-Venus/sub-Venus_ses-Venus++v3904++PreMPTP++Depth18100um++19990807_behavior+ecephys.nwb` | 2,640,182 | `67dc231444bb2983c31ca5e08333c89a72ea18b5fa66e123da74e5c474f2a763` |
| `sub-Venus/sub-Venus_ses-Venus++v4001++PreMPTP++Depth21300um++19990810_behavior+ecephys.nwb` | 6,013,721 | `9815c7faac9c16bc128cb77edec6c550ee1e423460b36244532226b313ac6af5` |
| `sub-Venus/sub-Venus_ses-Venus++v4002++PreMPTP++Depth19400um++19990811_behavior+ecephys.nwb` | 3,649,520 | `7dd6e109587bc1e4b30290acb8df1e7d6386ad512751ed64e33a27c0140e2c73` |
| `sub-Venus/sub-Venus_ses-Venus++v4003++PreMPTP++Depth19880um++19990811_behavior+ecephys.nwb` | 5,928,810 | `17d91cad39d01823ef5526877b545308f562af6cb4589bb2e155f975475f1476` |
| `sub-Venus/sub-Venus_ses-Venus++v4004++PreMPTP++Depth20240um++19990811_behavior+ecephys.nwb` | 5,917,404 | `1ae4425ab206b4a08cb50545eff36354df856e0aff72642ec73b727b89816748` |
| `sub-Venus/sub-Venus_ses-Venus++v4005++PreMPTP++Depth20580um++19990811_behavior+ecephys.nwb` | 6,217,762 | `24c4ff677132ce54b1c6b7c263849e16e76ccfc110afe4c9dce2ffec6b94b4b3` |
| `sub-Venus/sub-Venus_ses-Venus++v4006++PreMPTP++Depth20500um++19990812_behavior+ecephys.nwb` | 5,826,807 | `73815ff17b4cb811dc575d92a1ad245c47104829b6e550ed424a6506dee0ce69` |
| `sub-Venus/sub-Venus_ses-Venus++v4101++PreMPTP++Depth23040um++19990813_behavior+ecephys.nwb` | 6,206,517 | `2ce427941cb6d595ea4e7cb49a4636b7ac47ec6f372e42aa6dafe448c587145f` |
| `sub-Venus/sub-Venus_ses-Venus++v4201++PreMPTP++Depth17600um++19990813_behavior+ecephys.nwb` | 3,087,858 | `99d07532656ce4cfe10d36432a3672fb0bf8dba8b80ee63c5e58540f22157c2b` |
| `sub-Venus/sub-Venus_ses-Venus++v4202++PreMPTP++Depth19500um++19990813_behavior+ecephys.nwb` | 3,206,643 | `cb42578f3aacf0046b3b657dae14e485365484c9dd425178dc69a96f267994c5` |
| `sub-Venus/sub-Venus_ses-Venus++v4203++PreMPTP++Depth19400um++19990813_behavior+ecephys.nwb` | 5,560,629 | `f885714f1ba2258a1252dc5611b61fd67eac50d41c5d29c2ced955ccc59d4bea` |
| `sub-Venus/sub-Venus_ses-Venus++v4204++PreMPTP++Depth21930um++19990813_behavior+ecephys.nwb` | 6,082,317 | `b2c22828b5ab2a74c223e22c0da2f333b3889eafa32fb25597931efa7813b9c1` |
| `sub-Venus/sub-Venus_ses-Venus++v4205++PreMPTP++Depth20110um++19990816_behavior+ecephys.nwb` | 4,425,462 | `59c482afe0aa49ab9fc44b0d3aa230d9bf7771e8beb8f0ba171aadb3fc697b8f` |
| `sub-Venus/sub-Venus_ses-Venus++v4206++PreMPTP++Depth20400um++19990816_behavior+ecephys.nwb` | 5,479,626 | `6aa49ce8aece46d02b3c7c2ebcd80771be026442b177bd1c583bfc9f63cfe262` |
| `sub-Venus/sub-Venus_ses-Venus++v4207++PreMPTP++Depth21500um++19990816_behavior+ecephys.nwb` | 5,859,419 | `549ada31f366bc16574510b2929462f90fef7c6cacb9bb0e087ca892c4d1022e` |
| `sub-Venus/sub-Venus_ses-Venus++v4301++PostMPTP++Depth19200um++20000113_behavior+ecephys.nwb` | 2,316,672 | `5bdc8ab5436e7db68ebd9d2586dadb1d5e266fcf769ec985933b8f94eba006cc` |
| `sub-Venus/sub-Venus_ses-Venus++v4302++PostMPTP++Depth18900um++20000113_behavior+ecephys.nwb` | 1,528,827 | `80f7acd1a00097333844cfce74bdd0b1ab630d3878c5279684b2b7c45cee9875` |
| `sub-Venus/sub-Venus_ses-Venus++v4401++PostMPTP++Depth19100um++20000115_behavior+ecephys.nwb` | 2,783,318 | `e459c23cfa1ae5e0014c2ef3afb5512d736744f275e2195c62b7abae06a8e75d` |
| `sub-Venus/sub-Venus_ses-Venus++v4402++PostMPTP++Depth19300um++20000115_behavior+ecephys.nwb` | 3,763,728 | `9ed073a9350abc1d72ce0a8f7f939c15f1995fd72b60cded10a668c2eb567dda` |
| `sub-Venus/sub-Venus_ses-Venus++v4403++PostMPTP++Depth18000um++20000115_behavior+ecephys.nwb` | 4,067,311 | `0cdb869bc7d39199c32114195568cebb696af7b5d3d58ff331da920128a8fe86` |
| `sub-Venus/sub-Venus_ses-Venus++v4405++PostMPTP++Depth18400um++20000115_behavior+ecephys.nwb` | 2,516,315 | `0937df83481511162d6653e59e5611a8fbb5a6fd1e7c3e2b13c7caa13f4895a3` |
| `sub-Venus/sub-Venus_ses-Venus++v4406++PostMPTP++Depth18300um++20000115_behavior+ecephys.nwb` | 9,564,968 | `68051f1134959c536c0f38465c022b1a7d0ac3d5dbb8fe6637f124d7dac9cb3e` |
| `sub-Venus/sub-Venus_ses-Venus++v4407++PostMPTP++Depth18100um++20000115_behavior+ecephys.nwb` | 8,753,337 | `7a5d9b3e2f85ba69cdeae8a32da76a6beec8f5e14fec497afde591514369c88e` |
| `sub-Venus/sub-Venus_ses-Venus++v4408++PostMPTP++Depth17960um++20000117_behavior+ecephys.nwb` | 6,369,341 | `b967747917c0e0a3ed48e7cc2f62cbd489fd9c0b7e6e0b6c65af3b1caaa9e6c4` |
| `sub-Venus/sub-Venus_ses-Venus++v4409++PostMPTP++Depth18400um++20000117_behavior+ecephys.nwb` | 3,778,661 | `2b02d0b8bb46466759c8b9f503197af3b0f6f9774312d6c0c5c2bc3c7c8a7757` |
| `sub-Venus/sub-Venus_ses-Venus++v4410++PostMPTP++Depth18800um++20000117_behavior+ecephys.nwb` | 13,178,196 | `d95aaf4208822eb8cdd8c2fb7985bb122ed6d46302e969457c97eac67e33374e` |
| `sub-Venus/sub-Venus_ses-Venus++v4411++PostMPTP++Depth18000um++20000118_behavior+ecephys.nwb` | 11,907,779 | `a93e01fd49af66a5b9dcea2446a22e79ca9a7d51b5899cac4d65ec0f04d78882` |
| `sub-Venus/sub-Venus_ses-Venus++v4412++PostMPTP++Depth19100um++20000118_behavior+ecephys.nwb` | 12,198,221 | `22a696d723903d229942504e2d9fffd0b25a46acad0e8d4b7c75fd951c7f68af` |
| `sub-Venus/sub-Venus_ses-Venus++v4501++PostMPTP++Depth17630um++20000119_behavior+ecephys.nwb` | 9,085,399 | `57a71023a3dc5b28e989f43b31d846421a73be064d5dae817b06b3190c569b44` |
| `sub-Venus/sub-Venus_ses-Venus++v4502++PostMPTP++Depth18380um++20000119_behavior+ecephys.nwb` | 11,914,735 | `a7fb532ecff53564491bf9bee9cc15ee3817719c7c008e3f225d42d70759e564` |
| `sub-Venus/sub-Venus_ses-Venus++v4503++PostMPTP++Depth18500um++20000120_behavior+ecephys.nwb` | 12,659,661 | `b780465c153d535100b2da831f89b494072ee0bed1486f5ef3c50f5eea7f77ad` |
| `sub-Venus/sub-Venus_ses-Venus++v4504++PostMPTP++Depth18750um++20000120_behavior+ecephys.nwb` | 10,681,374 | `68d4e235b73af90fcf64a76f1bc27e44af926e4b80a10e30c5a305930c183b10` |
| `sub-Venus/sub-Venus_ses-Venus++v4505++PostMPTP++Depth18900um++20000120_behavior+ecephys.nwb` | 6,404,769 | `dc085b8556274e7b92202c9122baf43cfbe2400d0ca16f7aa46138ea2e565bdd` |
| `sub-Venus/sub-Venus_ses-Venus++v4506++PostMPTP++Depth19300um++20000120_behavior+ecephys.nwb` | 12,019,618 | `9560f7c07f96849d76f2579219cf3ded2dad9329378b7e4d0cdc604b2f33d83b` |
| `sub-Venus/sub-Venus_ses-Venus++v4507++PostMPTP++Depth19180um++20000121_behavior+ecephys.nwb` | 7,982,116 | `9d41242849ad61f39d62e80474e8fe447baaa177bf9115c9295a4a09945764b2` |
| `sub-Venus/sub-Venus_ses-Venus++v4508++PostMPTP++Depth19200um++20000121_behavior+ecephys.nwb` | 12,569,996 | `ecd702204c5c76c10908a2070327932ffceb0a2cf8b61d847806ff85fdc06f33` |
| `sub-Venus/sub-Venus_ses-Venus++v4509++PostMPTP++Depth20000um++20000121_behavior+ecephys.nwb` | 5,953,787 | `998003983e17741541bf636db741c7bb40b56791860d7929f7d93c53b27f6ad0` |
| `sub-Venus/sub-Venus_ses-Venus++v4510++PostMPTP++Depth19950um++20000121_behavior+ecephys.nwb` | 13,811,022 | `ed55bd80c960ed03b8a70d41d7e8a88f79c9cf5b0ffbba7e71639a818d05c1ea` |
| `sub-Venus/sub-Venus_ses-Venus++v4511++PostMPTP++Depth18450um++20000121_behavior+ecephys.nwb` | 12,776,389 | `554b4600d205c2bacf819218b4d1e48c7f8d49243e3ab212130857cf1c4e8ad7` |
| `sub-Venus/sub-Venus_ses-Venus++v4512++PostMPTP++Depth19360um++20000121_behavior+ecephys.nwb` | 13,652,380 | `286cd18228d5613a3cf16fcf14cdde02f8edfdb868bc446428d3c5cd040afc40` |
| `sub-Venus/sub-Venus_ses-Venus++v4513++PostMPTP++Depth19480um++20000121_behavior+ecephys.nwb` | 15,872,551 | `03414443896874f69186939014ae8ce927a01abb7522b40ec83a64b323161c60` |
| `sub-Venus/sub-Venus_ses-Venus++v4514++PostMPTP++Depth19130um++20000124_behavior+ecephys.nwb` | 9,835,185 | `ec25b796d92b99e43dab1238461da5c47c92d2efe33061506bcf52575e945e49` |
| `sub-Venus/sub-Venus_ses-Venus++v4515++PostMPTP++Depth19500um++20000124_behavior+ecephys.nwb` | 6,950,785 | `db5f0fc5b3732af615463077da7a35506e7cda112d92f8d8a183db7432a250d8` |
| `sub-Venus/sub-Venus_ses-Venus++v4516++PostMPTP++Depth19500um++20000124_behavior+ecephys.nwb` | 7,438,910 | `7ee37a9d567a194e2926b0ea34429718f6223d29b7e4ee7d780b36ff9f2e7e17` |
| `sub-Venus/sub-Venus_ses-Venus++v4517++PostMPTP++Depth19860um++20000124_behavior+ecephys.nwb` | 12,762,450 | `04f6e9bdaa47a810b9e37d4547382d4003e3c5f7b6145d27d5709ac22440a511` |
| `sub-Venus/sub-Venus_ses-Venus++v4518++PostMPTP++Depth19900um++20000124_behavior+ecephys.nwb` | 12,459,666 | `627444f299d20791581baf662cd3f4d7b184fac812d72c28df68774fb0769017` |
| `sub-Venus/sub-Venus_ses-Venus++v4519++PostMPTP++Depth19110um++20000125_behavior+ecephys.nwb` | 7,681,903 | `58788aaba5feee94a2b0efb50ddc2a973303f7f496b308ccb967cd211fb568d5` |
| `sub-Venus/sub-Venus_ses-Venus++v4520++PostMPTP++Depth19870um++20000125_behavior+ecephys.nwb` | 12,140,647 | `bbed15f7e8ce4456680115694e913cda84a83c3546822e1d416f323b029395e9` |
| `sub-Venus/sub-Venus_ses-Venus++v4521++PostMPTP++Depth20170um++20000125_behavior+ecephys.nwb` | 12,417,917 | `086db47d8660b5aece996bfa9cb4decacd03d2478ac26e1c19263e26e6f90b0f` |
| `sub-Venus/sub-Venus_ses-Venus++v4522++PostMPTP++Depth22200um++20000125_behavior+ecephys.nwb` | 8,087,266 | `176124616c8798ccfe31bd615bf653fa3db4a0c31b801ef08c5a8a326c408229` |
| `sub-Venus/sub-Venus_ses-Venus++v4523++PostMPTP++Depth22420um++20000125_behavior+ecephys.nwb` | 16,012,666 | `e7f8c7b9547f3523f28bca1f9a6f5d132d387a8da72cdc34aa8d7eaf5c705744` |
| `sub-Venus/sub-Venus_ses-Venus++v4524++PostMPTP++Depth19900um++20000126_behavior+ecephys.nwb` | 24,307,892 | `312f68f151236a8cefb662c9b0d6ae483fcc03f2259c88f59210a94de34402e1` |
| `sub-Venus/sub-Venus_ses-Venus++v4525++PostMPTP++Depth20430um++20000126_behavior+ecephys.nwb` | 13,836,351 | `8690bfb2df9390f492ecdcccfbeded8f11872ba0d501882e1de2bc643772a059` |
| `sub-Venus/sub-Venus_ses-Venus++v4526++PostMPTP++Depth21110um++20000126_behavior+ecephys.nwb` | 20,636,981 | `cba2242719984ce669b1fbec77309b6855f21d432fc5dcf68f64da4d838d2897` |
| `sub-Venus/sub-Venus_ses-Venus++v4527++PostMPTP++Depth21600um++20000126_behavior+ecephys.nwb` | 15,094,146 | `12e5bff4feabe3c2b7e4c268adfa54ec45ca9d92fac8f6728acacba87f8ec164` |
| `sub-Venus/sub-Venus_ses-Venus++v4528++PostMPTP++Depth20200um++20000127_behavior+ecephys.nwb` | 23,321,591 | `958ccb7f98e371c85db3701bf4194da944dd448053edf9e4e265c03c05bab6f8` |
| `sub-Venus/sub-Venus_ses-Venus++v4529++PostMPTP++Depth20600um++20000127_behavior+ecephys.nwb` | 18,016,308 | `4e3f25caec1c68e304710b4bb310eeed7b5cb178ef97fd4bbd8d233d7538b3ea` |
| `sub-Venus/sub-Venus_ses-Venus++v4530++PostMPTP++Depth21580um++20000127_behavior+ecephys.nwb` | 10,261,816 | `4d78e461ce2dc4ce75fd5978f635fa6b1eac2b84a147398bf04c6469100cf1e1` |
| `sub-Venus/sub-Venus_ses-Venus++v4531++PostMPTP++Depth21760um++20000127_behavior+ecephys.nwb` | 14,424,258 | `4fd2b29f541cd6ae4e3dbe40299c4c18d1b0ab5f4bd291b6a4d9a17194ec29e0` |
| `sub-Venus/sub-Venus_ses-Venus++v4532++PostMPTP++Depth21250um++20000128_behavior+ecephys.nwb` | 9,090,458 | `e70154d5ed1251e5ee61e19caebd0280c8894f6ecd32df4dcd3e98f04d6b4f96` |
| `sub-Venus/sub-Venus_ses-Venus++v4533++PostMPTP++Depth21660um++20000128_behavior+ecephys.nwb` | 10,168,190 | `59da1135a0c0591670b336a4d4a0f9f214609bd0db36995e077c5d5421a68290` |
| `sub-Venus/sub-Venus_ses-Venus++v4534++PostMPTP++Depth21560um++20000128_behavior+ecephys.nwb` | 12,342,296 | `f2ffd832459dfd7facffe3d95ff083d86ad7b666720acfec283e7984fdd8406b` |
| `sub-Venus/sub-Venus_ses-Venus++v4535++PostMPTP++Depth21770um++20000128_behavior+ecephys.nwb` | 12,843,060 | `df5963e99537cd521b306bf64fd0fe80197357dfc51205d1832762f4ffee31df` |
| `sub-Venus/sub-Venus_ses-Venus++v4536++PostMPTP++Depth22550um++20000128_behavior+ecephys.nwb` | 9,160,071 | `a60a374be1707e9692aaab9e56f699d0659b3261a5e49f83718e355f9d5147b9` |
| `sub-Venus/sub-Venus_ses-Venus++v4537++PostMPTP++Depth21520um++20000128_behavior+ecephys.nwb` | 12,580,051 | `f90d0c5995567964b8c9cf05e7a9831da6f9337e9cd414e167ee0727b14fcc43` |
| `sub-Venus/sub-Venus_ses-Venus++v4601++PostMPTP++Depth18000um++20000131_behavior+ecephys.nwb` | 9,540,190 | `6ada86591a64d8eec6d285c353df8b3e5da2749fbda12953ad494b8c456dd7ef` |
| `sub-Venus/sub-Venus_ses-Venus++v4602++PostMPTP++Depth18630um++20000131_behavior+ecephys.nwb` | 19,618,531 | `94c2c0f033a0600b552cece39a44b2e7cd2211c64db25457df75447d43b7f8a3` |
| `sub-Venus/sub-Venus_ses-Venus++v4603++PostMPTP++Depth18880um++20000131_behavior+ecephys.nwb` | 28,013,724 | `5af43bc67f7b82b77d1016ef3815f7c2307e1167a3c123e21a6d59e6697d46e0` |
| `sub-Venus/sub-Venus_ses-Venus++v4604++PostMPTP++Depth18400um++20000131_behavior+ecephys.nwb` | 13,819,273 | `eb1aff1200011116c61c23b6567c9adbf2f22c91e4f8a55caf86392fc9fefc5b` |
| `sub-Venus/sub-Venus_ses-Venus++v4605++PostMPTP++Depth18650um++20000201_behavior+ecephys.nwb` | 13,494,797 | `b8ebdbb5c87fdebaefd95615e789639cc74ae8050da4c1b055863f984f17d15a` |
| `sub-Venus/sub-Venus_ses-Venus++v4606++PostMPTP++Depth19000um++20000201_behavior+ecephys.nwb` | 24,166,522 | `9ff1617d6bf398ecb5d6d32aef2bc99043df2ca8c84a1c9baf4c361ad7101173` |
| `sub-Venus/sub-Venus_ses-Venus++v4701++PostMPTP++Depth21100um++20000202_behavior+ecephys.nwb` | 9,138,586 | `a935e031f5a3935aadf3c2126096c357f5462e783bbeb2519c0899cf590e3dbe` |
| `sub-Venus/sub-Venus_ses-Venus++v4702++PostMPTP++Depth22900um++20000202_behavior+ecephys.nwb` | 11,580,264 | `d1b3ddbbbb80e5da45de2279908bc831cf4461e77e6c2f3eb8a482cc7e17174b` |
| `sub-Venus/sub-Venus_ses-Venus++v4703++PostMPTP++Depth22800um++20000202_behavior+ecephys.nwb` | 15,222,886 | `38414e48e037f4972be422768be64cfb50de05e5bfabe351e95f8898c2964d91` |
| `sub-Venus/sub-Venus_ses-Venus++v4704++PostMPTP++Depth23000um++20000202_behavior+ecephys.nwb` | 11,784,980 | `27c2cefb66648ceb0c6a5e9937ee75cce324e049b0535ca504bf79f5d2c03330` |
| `sub-Venus/sub-Venus_ses-Venus++v4801++PostMPTP++Depth17180um++20000203_behavior+ecephys.nwb` | 24,972,042 | `672b9cd78cfb9d0c105ba0f46a45a12c308a696ea136a5728f9dcf08d9b05cda` |
| `sub-Venus/sub-Venus_ses-Venus++v4802++PostMPTP++Depth17700um++20000203_behavior+ecephys.nwb` | 13,433,059 | `6fa390ecdd1f55cdf6db0d2bd356a335b165c0d4b12ce714138deaa6a76f2a3b` |
| `sub-Venus/sub-Venus_ses-Venus++v4803++PostMPTP++Depth18000um++20000203_behavior+ecephys.nwb` | 9,092,466 | `b18e2898db6eb69ad1668309cfa8d13e1e1f0e7fa0d6a33fe1389e867163a57c` |
| `sub-Venus/sub-Venus_ses-Venus++v4804++PostMPTP++Depth18200um++20000203_behavior+ecephys.nwb` | 13,756,042 | `dbdfa7cf9c49310f636a79bed9455142be3b91f15ed3bb74c9d420c86448b323` |
| `sub-Venus/sub-Venus_ses-Venus++v4805++PostMPTP++Depth18620um++20000203_behavior+ecephys.nwb` | 6,560,543 | `c2262dd486ffc682a9c3f1c49b24c6126c216104c555e3a47f68a8a7911fc150` |
| `sub-Venus/sub-Venus_ses-Venus++v4806++PostMPTP++Depth17700um++20000204_behavior+ecephys.nwb` | 20,144,308 | `923a1e422e0c9ef81a43f3998b1116c6675f6c33841c575039f4144ee6ebca9f` |
| `sub-Venus/sub-Venus_ses-Venus++v4807++PostMPTP++Depth18360um++20000204_behavior+ecephys.nwb` | 11,743,936 | `e457ce24409e8df47ec67f3c0a468e373bacb1f8f3896de2ba4fd75b4a3a0361` |
| `sub-Venus/sub-Venus_ses-Venus++v4808++PostMPTP++Depth18600um++20000204_behavior+ecephys.nwb` | 12,700,035 | `7cf3d5c8f2c9bcc7bd6bf771791d2a8c5dab0109e6f6c4fd4e158d89ffc64778` |
| `sub-Venus/sub-Venus_ses-Venus++v4809++PostMPTP++Depth18740um++20000204_behavior+ecephys.nwb` | 12,079,988 | `7ec73fe5774a4cb1ddfd4c856954c21f962f44071ce9f0595cd10af889f81df0` |
| `sub-Venus/sub-Venus_ses-Venus++v4810++PostMPTP++Depth18900um++20000204_behavior+ecephys.nwb` | 23,271,985 | `a4d1023782bd2dc13bcefa6f7b7ea1b01bd661958d91b8e286bf4209247c6542` |
| `sub-Venus/sub-Venus_ses-Venus++v4811++PostMPTP++Depth18570um++20000204_behavior+ecephys.nwb` | 4,941,553 | `ef8225c08d846a6af949578db9fc7032b0f98893753c48d4bcb21a4a5c749282` |
| `sub-Venus/sub-Venus_ses-Venus++v4812++PostMPTP++Depth18900um++20000204_behavior+ecephys.nwb` | 12,548,698 | `7b3f70058544f54ddb3bf40cd1994d5c552ee6961bfdfecfe57608348d52dd28` |
| `sub-Venus/sub-Venus_ses-Venus++v4813++PostMPTP++Depth18200um++20000207_behavior+ecephys.nwb` | 8,105,624 | `b2ff3a8e9b10c6df327e7b140d167b778cdce4d9249c9c4a17ffd1fbce99b4d4` |
| `sub-Venus/sub-Venus_ses-Venus++v4814++PostMPTP++Depth18200um++20000207_behavior+ecephys.nwb` | 24,242,617 | `1b810b04a34de8660edf358bfee4f2ebfcf03da269c73e75edb0199fada97ad9` |
| `sub-Venus/sub-Venus_ses-Venus++v4815++PostMPTP++Depth18800um++20000207_behavior+ecephys.nwb` | 24,716,179 | `3ea36cd66702d41914f3d741168c6074c4ecc63cd7311050444e8106b3e8c33d` |
| `sub-Venus/sub-Venus_ses-Venus++v4901++PostMPTP++Depth17400um++20000207_behavior+ecephys.nwb` | 12,855,030 | `fa1eaed443b8f758aa9e83da00483e6845ae37a3f77374076de1b83470baabc8` |
| `sub-Venus/sub-Venus_ses-Venus++v4902++PostMPTP++Depth17400um++20000207_behavior+ecephys.nwb` | 25,515,310 | `c83ea0080c85bf3494c46285b8e1f2cc73d6bdfdec3303cb18146d81a12ee6fa` |
| `sub-Venus/sub-Venus_ses-Venus++v4903++PostMPTP++Depth21930um++20000207_behavior+ecephys.nwb` | 6,063,891 | `13f709808d435f0a67943ab32fd6962726002c68d714bb17b42df6db82c19e4c` |
| `sub-Venus/sub-Venus_ses-Venus++v5001++PostMPTP++Depth17560um++20000211_behavior+ecephys.nwb` | 11,762,882 | `a8f4a520687bd7892f8af2b3dff62ce10f8504a81c861e68e0c322ad00e475d3` |
| `sub-Venus/sub-Venus_ses-Venus++v5002++PostMPTP++Depth18500um++20000211_behavior+ecephys.nwb` | 11,974,901 | `186a34d498482a725adfa2ddebe80309c9cb2c0b53dd974847e859d3b82113b2` |
| `sub-Venus/sub-Venus_ses-Venus++v5003++PostMPTP++Depth18800um++20000211_behavior+ecephys.nwb` | 13,299,018 | `30eb3f4d230cd862cb4d6214b19f39ad74f0af5830c86a775a04b729027aae49` |
| `sub-Venus/sub-Venus_ses-Venus++v5004++PostMPTP++Depth19000um++20000211_behavior+ecephys.nwb` | 10,121,638 | `ca6bf51d5450f05f0eba783a0e93519674ae218eee1b3fd922c67ba9d12ee3ad` |
| `sub-Venus/sub-Venus_ses-Venus++v5005++PostMPTP++Depth19150um++20000211_behavior+ecephys.nwb` | 12,564,114 | `9d787fad542839f562fd1ac19d4a554467a1244dcd512e9e396567bfe9b3a5bb` |
| `sub-Venus/sub-Venus_ses-Venus++v5006++PostMPTP++Depth19400um++20000211_behavior+ecephys.nwb` | 12,855,653 | `ebf4bda579afba50dac184ef4ffc34b6640c78b697f3503600614d4d908fbf2f` |
| `sub-Venus/sub-Venus_ses-Venus++v5101++PostMPTP++Depth17600um++20000215_behavior+ecephys.nwb` | 14,799,235 | `ef61c063589a3741978a34ef75ed80539a25aa97b6308dd0a07824b397891434` |
| `sub-Venus/sub-Venus_ses-Venus++v5102++PostMPTP++Depth19240um++20000215_behavior+ecephys.nwb` | 15,817,639 | `1ad9f55be62e3e664850f8752e15ea180ac0348fa9985ed28b3e8f650f1e71f8` |
| `sub-Venus/sub-Venus_ses-Venus++v5103++PostMPTP++Depth18200um++20000216_behavior+ecephys.nwb` | 10,767,597 | `323a10c0b3d1e7e764abb4cc0ec2414ecaea5a714c6ffc34074dd3d828f27a82` |
| `sub-Venus/sub-Venus_ses-Venus++v5104++PostMPTP++Depth19140um++20000216_behavior+ecephys.nwb` | 13,379,354 | `f7b38c3d2cfa963f6a658f2fd1a6d07b4fe91a8bebdb917fd4bfa1d4b35220fa` |
| `sub-Venus/sub-Venus_ses-Venus++v5105++PostMPTP++Depth19750um++20000216_behavior+ecephys.nwb` | 13,532,163 | `62b6d5d63ce72d61407361780c97da99c962e1b7802935088c82e8137e2f620f` |
| `sub-Venus/sub-Venus_ses-Venus++v5106++PostMPTP++Depth19900um++20000216_behavior+ecephys.nwb` | 19,150,077 | `62a880270f049db67aee3beb656886f243b9fecfcc9d03c32e8ba03f08b0bb2c` |
| `sub-Venus/sub-Venus_ses-Venus++v5107++PostMPTP++Depth20040um++20000217_behavior+ecephys.nwb` | 23,689,103 | `efcb315713c2c0fb0161d7873f39bcb5561a940b2c98331b254800480261760c` |
| `sub-Venus/sub-Venus_ses-Venus++v5108++PostMPTP++Depth19800um++20000217_behavior+ecephys.nwb` | 13,415,786 | `6ba917927024676e2a4a45054239dc5f2ecda1bca0e2392fc17c44f2a5ac94c0` |
| `sub-Venus/sub-Venus_ses-Venus++v5109++PostMPTP++Depth20600um++20000217_behavior+ecephys.nwb` | 13,994,381 | `e8ff61a360e4c1c6e3578df1d788e3e099844f22fe69d6094a7f941cc4b2f16d` |
| `sub-Venus/sub-Venus_ses-Venus++v5110++PostMPTP++Depth21000um++20000217_behavior+ecephys.nwb` | 13,555,496 | `d92c19926922569e60fc0128dd950ef2c64660d94b6cce7b6c913e6532e9da2d` |
| `sub-Venus/sub-Venus_ses-Venus++v5111++PostMPTP++Depth20860um++20000217_behavior+ecephys.nwb` | 14,760,678 | `34532eb8b468ed95cbcc229195e1d3bec4e1c4a7c1c04678cfd634447725cd65` |
| `sub-Venus/sub-Venus_ses-Venus++v5112++PostMPTP++Depth19200um++20000218_behavior+ecephys.nwb` | 9,792,251 | `7243c36a3e17c0ca6451924ab16574f0f84238a65cfe59cb8b0352018301eb9f` |
| `sub-Venus/sub-Venus_ses-Venus++v5113++PostMPTP++Depth19300um++20000218_behavior+ecephys.nwb` | 13,348,084 | `f55759af995f0a09d4e6deba3fd9f8f3803f9dce32295515139d1156cf3e4098` |
| `sub-Venus/sub-Venus_ses-Venus++v5114++PostMPTP++Depth19880um++20000218_behavior+ecephys.nwb` | 15,081,632 | `090a063902533c2621ff7af8444c4f4b6286ab95de5694a66930b1f1f99069a3` |
| `sub-Venus/sub-Venus_ses-Venus++v5115++PostMPTP++Depth20000um++20000218_behavior+ecephys.nwb` | 15,718,999 | `c54f466ba816a63dc93ab1654a734e24672b08c008bbdba4bfd2329245fb2875` |
| `sub-Venus/sub-Venus_ses-Venus++v5116++PostMPTP++Depth20500um++20000218_behavior+ecephys.nwb` | 14,447,596 | `cd66319c5e8a03e83de3b7ebe54c31d139740f53c0ee465799d39b2c13f4f5a2` |
| `sub-Venus/sub-Venus_ses-Venus++v5201++PostMPTP++Depth17700um++20000218_behavior+ecephys.nwb` | 6,788,174 | `1a7120793c490990b0b137a642605a017c6f98c7815c0d53787afdfa0921a580` |
| `sub-Venus/sub-Venus_ses-Venus++v5202++PostMPTP++Depth17900um++20000221_behavior+ecephys.nwb` | 13,375,272 | `ef1ca3752002d38f3996243a836ed590664e62efe2e605a0aee059180f422748` |
| `sub-Venus/sub-Venus_ses-Venus++v5203++PostMPTP++Depth19600um++20000221_behavior+ecephys.nwb` | 19,263,572 | `568903e5072873f5c8fca13d550a7f4379869f617965cff8e16b73de1f3f3cb4` |
| `sub-Venus/sub-Venus_ses-Venus++v5301++PostMPTP++Depth17800um++20000221_behavior+ecephys.nwb` | 16,964,099 | `42d3a59ab82449cec9de2e5afe37d61abe2495c9f5c69076971da6504bd0f382` |
| `sub-Venus/sub-Venus_ses-Venus++v5302++PostMPTP++Depth17600um++20000221_behavior+ecephys.nwb` | 11,986,992 | `537637ed1cd8ca0957f05c5d978a3524e0e45b2da5a56adf8b5aa002f9d8005f` |
| `sub-Venus/sub-Venus_ses-Venus++v5303++PostMPTP++Depth17000um++20000221_behavior+ecephys.nwb` | 18,910,519 | `05a8759aa7e5400e612246bee7debdc9d5635332321358c6b5f9af12a315bd14` |
| `sub-Venus/sub-Venus_ses-Venus++v5304++PostMPTP++Depth17200um++20000221_behavior+ecephys.nwb` | 18,577,925 | `dfa65fddbd163f241e542a57a6f4c1f1904c4e2358fca5132ad36803c3f783a0` |
| `sub-Venus/sub-Venus_ses-Venus++v5305++PostMPTP++Depth19500um++20000221_behavior+ecephys.nwb` | 16,032,441 | `b7bc40f967371572b8035f157cb17318fde87d3fc3ef5cf84688312aa1f3698d` |
| `sub-Venus/sub-Venus_ses-Venus++v5401++PostMPTP++Depth17200um++20000223_behavior+ecephys.nwb` | 8,745,143 | `7137e65f7b9f7854acfbdff813e689e5cef6e3a61b85f4fbb3fc1c59b830faab` |
| `sub-Venus/sub-Venus_ses-Venus++v5402++PostMPTP++Depth17700um++20000223_behavior+ecephys.nwb` | 13,184,540 | `8ab9096c89d2a2b23f76163afe14c5bcf01bfe677da878c483ef03f1916756ac` |
| `sub-Venus/sub-Venus_ses-Venus++v5403++PostMPTP++Depth17800um++20000223_behavior+ecephys.nwb` | 12,854,707 | `749a9c458274c6a08b035676a9253d0970f6f703640fe56b24b1f8fd17cc3a95` |
| `sub-Venus/sub-Venus_ses-Venus++v5404++PostMPTP++Depth17900um++20000223_behavior+ecephys.nwb` | 13,606,088 | `675b33cbd80274b3d26e39de18dad77db816fac1cae8b6eccae7b2a3956828d5` |
| `sub-Venus/sub-Venus_ses-Venus++v5501++PostMPTP++Depth18980um++20000225_behavior+ecephys.nwb` | 11,868,944 | `d507336988d98783655a7356488dd6bf48b37302f65b1894191a8d8c3fe02f67` |
| `sub-Venus/sub-Venus_ses-Venus++v5502++PostMPTP++Depth20400um++20000225_behavior+ecephys.nwb` | 15,479,477 | `468c34f90221d752546d1dacb2543097c6c536573dfdd393b1c5ea3e9a11d0c1` |
| `sub-Venus/sub-Venus_ses-Venus++v5503++PostMPTP++Depth21960um++20000225_behavior+ecephys.nwb` | 15,708,704 | `a1a7b030ba58dbbb1c40809cdc7c7861a086c1af64e5da626ccc2b080b804a74` |
| `sub-Venus/sub-Venus_ses-Venus++v5601++PostMPTP++Depth17270um++20000229_behavior+ecephys.nwb` | 7,408,022 | `3d1efc9db85a7bfa24d234cea72da37296d1b810e17449fa02a33ecc5caf7510` |
| `sub-Venus/sub-Venus_ses-Venus++v5602++PostMPTP++Depth17270um++20000229_behavior+ecephys.nwb` | 13,337,994 | `22ed27e9d761249b8b9b2649d50d40e6ca7ba7d08c2a4c43208586854178d131` |
| `sub-Venus/sub-Venus_ses-Venus++v5603++PostMPTP++Depth18040um++20000229_behavior+ecephys.nwb` | 14,507,228 | `a6324a24c1ad774923d5d5b77ca0305226131900f81a81ae6c0095986ef8cdc4` |
| `sub-Venus/sub-Venus_ses-Venus++v5604++PostMPTP++Depth17960um++20000229_behavior+ecephys.nwb` | 27,836,130 | `2bb826b289dfa305c5eb6a43f3b519ad22708d6e67e037952f0382b96a620e1d` |
| `sub-Venus/sub-Venus_ses-Venus++v5605++PostMPTP++Depth17000um++20000314_behavior+ecephys.nwb` | 8,168,400 | `7a134b0c9e4646d256f212cb006981da081fd762860a2333090923b363bf0eaa` |
| `sub-Venus/sub-Venus_ses-Venus++v5606++PostMPTP++Depth18500um++20000314_behavior+ecephys.nwb` | 20,886,799 | `3452ca49a8ac2b6b17d26cf8aedffd3643943e7bc225e585e86521fff8dfbede` |
| `sub-Venus/sub-Venus_ses-Venus++v5607++PostMPTP++Depth18110um++20000314_behavior+ecephys.nwb` | 28,846,794 | `e166c4826094aad4ab3efe3bda0f883904b1dbd586506ec02ee009a3a8ff4525` |
| `sub-Venus/sub-Venus_ses-Venus++v5608++PostMPTP++Depth18570um++20000314_behavior+ecephys.nwb` | 15,633,083 | `f002dbe1606085a954b8cde82b88cc1cf45651cf4052414815e17c6e3ba46ec8` |
| `sub-Venus/sub-Venus_ses-Venus++v5801++PostMPTP++Depth17770um++20000329_behavior+ecephys.nwb` | 8,971,360 | `3c91f65b596837e6fb648e287870328516400a0b784f19e7b07002d304877f3c` |
| `sub-Venus/sub-Venus_ses-Venus++v5802++PostMPTP++Depth17600um++20000329_behavior+ecephys.nwb` | 11,142,785 | `dd58127185e1d5f1c9fbc5f9847491c120f32666efdda8c7efbef17793a0c760` |
| `sub-Venus/sub-Venus_ses-Venus++v5803++PostMPTP++Depth17600um++20000330_behavior+ecephys.nwb` | 12,848,105 | `c49e7d3687b88626232996dfa9a5c91d3cf546182ebc108c0157aad826962c13` |
| `sub-Venus/sub-Venus_ses-Venus++v5804++PostMPTP++Depth17500um++20000330_behavior+ecephys.nwb` | 13,698,087 | `8c3740a3523d33c01c283db04009cda37ac1b7ff7d6304a84ab276f5ddde40ab` |
| `sub-Venus/sub-Venus_ses-Venus++v5805++PostMPTP++Depth17700um++20000330_behavior+ecephys.nwb` | 13,609,682 | `391b3ff2cc0fcdf9fdb5339ac1fd34ab40a04ae4c9170f81cbb7ef95aa0449aa` |
| `sub-Venus/sub-Venus_ses-Venus++v5806++PostMPTP++Depth17650um++20000330_behavior+ecephys.nwb` | 19,032,010 | `6c74d899048fa30bd3359bc67a75f521d3a3b695815d7bf34bc244008a1c036b` |
| `sub-Venus/sub-Venus_ses-Venus++v5807++PostMPTP++Depth18000um++20000330_behavior+ecephys.nwb` | 9,633,249 | `a435e37e76635fde4c94c762f3de5dee93fc852116e6b0d51ec48d1b83b532b3` |
| `sub-Venus/sub-Venus_ses-Venus++v5808++PostMPTP++Depth17700um++20000331_behavior+ecephys.nwb` | 13,968,048 | `621704505f714f95da3e84bbccd3c495d0adc7b6ad81245e4cc05e094095a4f6` |
| `sub-Venus/sub-Venus_ses-Venus++v5809++PostMPTP++Depth17860um++20000331_behavior+ecephys.nwb` | 14,913,306 | `2e52ee356c31a8b641ced9b7a226ae705c67f4d2da3b1294f3be775c9ead4f50` |
| `sub-Venus/sub-Venus_ses-Venus++v5810++PostMPTP++Depth18100um++20000331_behavior+ecephys.nwb` | 14,886,814 | `54af04be781b5c90370b709d125e624a8a820029dfd162f2b24b79cb03be4a28` |
| `sub-Venus/sub-Venus_ses-Venus++v5811++PostMPTP++Depth18300um++20000331_behavior+ecephys.nwb` | 30,398,448 | `caad79bfc8a68edf937d22280cef495ecc4f925a47ca37f9397634b7a246d94b` |
| `sub-Venus/sub-Venus_ses-Venus++v5813++PostMPTP++Depth18500um++20000331_behavior+ecephys.nwb` | 8,351,923 | `ae6f9e81d19600573f143ab60bf97dc49e03d3b8b799bf6c11f2dbf15eaf78f9` |
| `sub-Venus/sub-Venus_ses-Venus++v5814++PostMPTP++Depth18450um++20000331_behavior+ecephys.nwb` | 15,399,984 | `479d9fa439d58b05962a3213aa226898b08580e44f391a8785ae9c04b922f438` |
| `sub-Venus/sub-Venus_ses-Venus++v5815++PostMPTP++Depth18400um++20000403_behavior+ecephys.nwb` | 7,921,211 | `b32b048231415091ebc2078647d844e0efced96c5da9203707e0646c28f5824c` |
