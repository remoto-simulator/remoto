# Caillet et al. 2022, PLoS Comput Biol (a calibrated pool)

Record of a public dataset, inspected on 2026-12-14 for issue #115. None of its files is in this
repository: they are downloaded from the source below, and the table at the end gives the hashes of
the files that were read.

**Not redistributed.** The source declares no licence. No file of this dataset is redistributed in
this repository, and its data serve only for comparison.

- Source: https://github.com/ArnaultCAILLET/Caillet-et-al-2022-PLOS_Comput_Biol (the default branch,
  `main`; no DOI). No commit is pinned: the hashes below identify the files that were read. Article:
  Caillet, Phillips, Farina and Modenese 2022, "Estimation of the firing behaviour of a complete
  motoneuron pool by combining EMG signal decomposition and realistic motoneuron modelling".
- Downloaded: 2026-12-14.
- Licence checked: none on GitHub / no DOI → no licence: for comparison only.
- Files: 100, 143 MB; GitHub publishes no md5 or sha256, so the hashes below were computed after the
  download. They are the Python code (3 main scripts and 26 modules), the experimental input data
  and the results.
- Format:
  - `Input_Exp_Data/*.mat`: MAT v5. All four hold `MUPulses` (a cell with the discharge samples of
    each unit), `fsamp` = 2048 Hz and `ref_signal` (the reference force). `TA_50.mat` is the full
    output of the decomposition, with `IPTs`, `PNR`, `SIG` 13×5 and `discardChannelsVec`.
  - `Results/<set>/*.npy`: only the headers were read.
    - The experimental force and time are `float64` (`exp_force`, `time_array`, 61,440 to 70,656
      samples).
    - `validation_Size_distributions` is `float64` (n×2).
    - The predicted discharges of 400 neurons (`PRED_discharge_times`), the experimental discharges
      and the metrics of the calibration are arrays of objects. They need `allow_pickle=True` and
      were not loaded: unpickling third-party data runs code.
- Subjects: 4 recordings. `GM_30` has 27 units and `TA_35_H` 21, both from Hug. `TA_35_D` has 32
  units, from Del Vecchio. `TA_50` has 14 units, from Hug. The repository does not say how many
  subjects they come from.
- Channels: only the decomposed discharges of HD-EMG (GM or TA) and the reference force; there is no
  raw EMG, apart from the structures of `TA_50`.
- Force or torque: `ref_signal` in the `.mat` files and `exp_force` in the `.npy` files, with no
  declared unit (probably %MVC).
- Used for: nothing yet. Downloaded for issue #94 (the reconstructed discharges of a whole pool against those of
  the simulator); no comparison was made. Three of its recordings may be of people of `hug2021jap`, which was used
  (`MODEL-NOTES.md`, section 42.1).
- Problems: no licence. The main results are pickled (`dtype=object`), which calls for a conversion
  in an isolated environment. The `.mat` of `TA_50` holds path names from the authors' computer
  (`SIGFilePath`, `SIGFileName`).

## Files

The files that were read, from the default branch, with their size in bytes and the md5 and sha256
computed after the download: GitHub publishes no hash.

| File | Bytes | md5 | sha256 |
|---|---:|---|---|
| `.gitignore` | 25 | `455cf8102950c47986036dd4c90c09d7` | `bccf594e58107666f9312f377b91875dd83eba28309ba6f90342ce86b11f3d23` |
| `1_MAIN_MN_model.py` | 21,942 | `8a7c5be368a2bee5ed41bb9dabc32063` | `6251cc724cf4fd524ba0e4d9d8df491e09772ed3a7a0f371fcdb69c51e729b7c` |
| `2_MN_Model_validation.py` | 13,750 | `9a2c517e5258d86702a3efef28fdd877` | `d5eb9967f9190228d249ae72fd3e23c960fda8b22380bd2e49a4ef2943e18962` |
| `3_plot_stored_MN_model_results.py` | 6,365 | `29fb404c8403d60eb4ea7666aa2aee13` | `5de4dee92f9716c514cb8e847fd571979e0d0fc9af71820a56b89f43b450ce8e` |
| `Anaconda_environment_required.txt` | 404 | `8df7d0cf32a26f77c0f4a24a2a6f7453` | `9808bb2b01379021dad2303ef8165da77c0a303db8ec0f9feea7996a04b3b600` |
| `Code_architecture.pptx` | 42,760 | `4e85898fe403836cc0cbb32d7efeed51` | `b0ccde043dad63f1be72fafb392507f044f365fc38bb6c7742cb1f5bb795a07a` |
| `environment.yml` | 9,182 | `2a45813f2bdfd6fec37bc61f9e82b276` | `68ed97c641c3f70e9c9a5af952183c66df122b641e1571fcd7ff156fcaf849d6` |
| `Input_Exp_Data/GM_30.mat` | 525,933 | `51e8f1e551952074e70bea53f9c510a5` | `ab619071ee08f2ed1cd0bfc7223bdde639195aa60dfb4acdb25e54747a97c345` |
| `Input_Exp_Data/TA_35_D.mat` | 85,268 | `7d60e810d33911e57eb7c68fbc0cf8d8` | `e56e420ebf6b4a0d938d51641eb9fdfea117eefa02af0f3f6b97a2da184d4b41` |
| `Input_Exp_Data/TA_35_H.mat` | 78,640 | `8931244076f47c8c8e69f961b4148e59` | `69936e641436aa1235beb17f0b4d0084ede160d6c3d12d95535e6571f3800b2e` |
| `Input_Exp_Data/TA_50.mat` | 42,383,945 | `27bd1f46e3dd3bbb37dbc7d1cbc761c1` | `571a5c60f9fdbc41e9e8e590f7fa62871e4acf5de90b2fec1e403a99f84ee823` |
| `load_MN_model_results_MOD.py` | 4,867 | `4ce00aa7b36ac6e78780803eb4b49ac6` | `65397ee198440dab1fe8f43559c5cc1f7361e370bf1a7216465191a361f3395f` |
| `MN_Modules/ARP_distrib_MOD.py` | 2,883 | `31ab7a0513bf1e0441bb0198fe7ed706` | `3327cbc22a21fe347d86e4f1ffba15cb017a5f61e343c057a08d80e9cd443280` |
| `MN_Modules/build_nan_matrix_MOD.py` | 965 | `83c13c53b163ca6ccc3b0cc17177f9c3` | `f8227b6fcfd15fd88b74116521357fbe2f1be9bdde2147784ee5d8260bd56b40` |
| `MN_Modules/But_filter_MOD.py` | 1,165 | `8797859ebb6a15b87361d34de17cb64e` | `9c44e5dac30b904948d9fef8d29e8df10320575f5588375f75b2fbc7c43f47c3` |
| `MN_Modules/calibrated_sizes_MOD.py` | 712 | `fcceb9a4bc6ca2ef73b9d71ce40a888e` | `10384505695c00e6c2159d6fdae73dd83d4949a08e035f475fc4f782cfb7001b` |
| `MN_Modules/Cm_derec_sensitivity_MOD.py` | 3,558 | `4e08e76af906e7f707ffc65cf6e431d3` | `56c62112c44f00f03514f9e42fbd929118dc557277d5f6baa2636c1086804db6` |
| `MN_Modules/CST_MOD.py` | 2,828 | `10b8ac7875fd47350cfdfeaa5e2d19ba` | `f6ebd7395227474562fe598c72e142bc118e89203b75d525aa3e6e7efde765d1` |
| `MN_Modules/Curr_input_MOD.py` | 2,306 | `bc4cf03485f2e7af57bac91e475763a5` | `ccd426b5d0a37e90a7d1e8c1d7fd0568c97f651fa5ed11b8a84ed66d9673b565` |
| `MN_Modules/delta_ft1_calib_MOD.py` | 883 | `555b044577e43f278cc75f4baa93959d` | `9ac26c1908d1021516f8dcc671743f91ba8fb828b00b0e5abe378c5e867ab16a` |
| `MN_Modules/delta_ft1_noncalib_MOD.py` | 986 | `9c5f82d37efe631e9097ee270c566d1d` | `59d032ea29a49d3b4218141496dd1d05172e8ba0347f81338f1184d5e8cba590` |
| `MN_Modules/error_func.py` | 1,859 | `0bd1f311f431f5fb42f8dc29ce49876e` | `e654b30bc4d53e6a0841c3376a3f0fb305f163f5e641d9fa133365f404b02220` |
| `MN_Modules/exp_ARP_MOD.py` | 5,959 | `3f5afcaa461f344772f4fb92fd6bda65` | `b5f420bc50d1b4d0fcf0f8e19a95b6ba4a0a6a166f985fe72754762fd9205e08` |
| `MN_Modules/EXP_DATA_PROCESSING_MOD.py` | 2,667 | `ac6919f6a803fb86ed8eab901fc88867` | `084ea6e70cf2a73f2b0808bb7c7f9c66a8739428ba3cfddc93875532c72e1e74` |
| `MN_Modules/EXP_THRESHOLDS_MOD.py` | 2,827 | `d5cecfd93f3005e22bf982006cb66a75` | `d1bdbff8073234c57e4af33135492f9794c92fba83f0625d51f6c127468095c0` |
| `MN_Modules/FF_filt_func.py` | 2,901 | `a82a41ce2c390492637d35ffeac4dc71` | `842367c15c5e579696522b6dafa6e863807f6c92b12b734e181c143ed3c35f98` |
| `MN_Modules/Hanning_filter_MOD.py` | 1,232 | `ba78b99bd90b8d49f0b318fd32a2868a` | `4116d35689f1452b1fde8e342f2fbfff82ad34497c9491ce90671f6851007f9d` |
| `MN_Modules/IDF_MOD.py` | 3,946 | `cc9cb0a394a990da07afec2dd28609dc` | `ecb90c1a5b603cbd08c0905dda0c7820fa3c639340a412bbf27294220a68ff0e` |
| `MN_Modules/MN_distirbution_MOD.py` | 1,645 | `a539bffad9cc972d8999a778b99914ea` | `2a3edb005b7d2caf3bd3a42f80963eb8930cd792b40779ea642d4f702bb2c602` |
| `MN_Modules/PLOTS.py` | 20,271 | `a25f71fe023e42515856d150d7b81a8c` | `cc4696dc3f03c0be78e9ff247968bd9093a74b61ac3cc37c1fca04124f2a6f37` |
| `MN_Modules/RC_LIF_MOD.py` | 4,720 | `d6216eabdc2af07cd957de5bfa34824e` | `8617edeb9bdfb0e98306ad7f49edaeddff29b7b55736c832e33c40e9b7002ead` |
| `MN_Modules/Regression.py` | 1,689 | `004514a06909e79858fea4ffa4e84eb3` | `2ac4484ccb51a215e5b069efb9b63daac0d6d55429b42b80a4f7b00b2ed90f36` |
| `MN_Modules/Reshaping_MOD.py` | 1,292 | `267b40dab6ee698b24859ac272f6b070` | `85af25770f23ac91e6c7a583941583c71dafb018286b2ba53f82653307b7816d` |
| `MN_Modules/RMS_func.py` | 581 | `241d6c0f26e7ac9b12c58c0dd94758b6` | `f3536be00c90debace19f2dca0bb1437be2d3b2c5ebd5980eb18b70f9867b6d0` |
| `MN_Modules/run_LIF_simulation_MOD.py` | 1,742 | `19c8764bbc53d1ad2f62e401d901cdb3` | `ead0c9218471a7a1a24761dcebc6145b7d8ac955aea1eb97856622d193446ab6` |
| `MN_Modules/Simplified_Size_calibration_MOD.py` | 5,597 | `6cf210a24571fc9a000350ce38d2d1a6` | `16f67e1cd4881bd5f2289b314d8b982f8582aa761ec9985ef0557030c33f625e` |
| `MN_Modules/subset_coher_MOD.py` | 2,983 | `cb5e7d584fdac2bdf58fa9e60af967c6` | `6b2e132c1a9031a743ce186ad8eadaf902c59736473c7a8a57e53cbbddfa4214` |
| `MN_Modules/Virtual_pop_size_arp_MOD.py` | 1,053 | `45bb5aeeb51e5943e0181bd01a4f6867` | `1f3c15638c6bd2095a844fe196f7a9bd1ea26f54f1d0f59a1c67cb18f6c763c2` |
| `MN_properties_relationships_MOD.py` | 2,151 | `25b912cdd1c7f2c6f7131ced2f7fede6` | `9b841c293baf8ed7223194d6cda1e260bb635bd83dcf42224210adfe8f701f54` |
| `README.md` | 949 | `43016752ebbcf2c5a744ff33f1ad9d0e` | `05c98e41e78045f0a058011fbbcb2cd3055d149f06890aadcfa76aaef165b08d` |
| `Results/GM_30/Hug_GM_30_calib_FIDF.npy` | 14,820,791 | `a776376610fc2372776e67001c5c21bd` | `f0228c61bd0857d0b449ec66023650d4f5d21c7abe019d40dac6437dc9f431be` |
| `Results/GM_30/Hug_GM_30_calib_nRMSE.npy` | 933 | `702a0fa10395c0e717ea5aeabf855358` | `6634016e0d7b8eff382e5f49a67e546909c421eb3699348d057c8d5235c7716a` |
| `Results/GM_30/Hug_GM_30_calib_onset_error.npy` | 953 | `c86aee0095081e935b043a1a4ff82215` | `04213479668d62e8efb42f2e95e68428a1947506718ac24f3fa3cc72e4610314` |
| `Results/GM_30/Hug_GM_30_calib_r2.npy` | 933 | `f348573424fdfdd6ef0047162ae95bd7` | `b512230dd277a063ab70e0eb6d9aef7178451fb1bd5cabb44a4b011acc7e6b0b` |
| `Results/GM_30/Hug_GM_30_exp_discharge_times.npy` | 19,590 | `483909448dd0b7d65e9edc42cce47e9f` | `0f3a7a0b15a01e5fc5b47dbb6785b41717aa06331f996153ebb0b7edddde7678` |
| `Results/GM_30/Hug_GM_30_exp_force.npy` | 548,992 | `0d22d368071151c421e49d317775c479` | `28db0ec52f656895bfbbbbe8ab712412106b219563c4a96d3e30b1528403d0e6` |
| `Results/GM_30/Hug_GM_30_MAIN_results.npy` | 1,375 | `7385717b42cad27e1a38976f53f09b9a` | `332099077bd136038f81378c0f04f15ff32aeed72363672027d906789b944bc7` |
| `Results/GM_30/Hug_GM_30_parameters.npy` | 1,152 | `47d9c9a13e52f7136558294e641ca3c4` | `64a089e285352529892e41dd6664c8e11d0781565640fa7de023c2a23c95ed08` |
| `Results/GM_30/Hug_GM_30_PRED_discharge_times.npy` | 714,356 | `48f373fa463dfda1086d99b34297105c` | `1f3c36f7812855ee9580b8456b1f7e9b064e182538ccd0f7e41063ec9b0666b1` |
| `Results/GM_30/Hug_GM_30_time_array.npy` | 548,992 | `73a23fad816a3741293684ad6900ab05` | `b9e0b1fa741e25e4ee16b9d30e931ecacbfc5adf5bf3ba298eb3980a27e789d4` |
| `Results/GM_30/Hug_GM_30_validation_FIDF_sim_test.npy` | 14,820,791 | `f6029cf066c58263947fe16579013c4b` | `15b243bed8bbaa5c93424092d9f9406964db8405dcb13d4d00588e3b56a86c4c` |
| `Results/GM_30/Hug_GM_30_validation_nRMSE.npy` | 953 | `aa36623293385ddec31c45fc3856dc1d` | `2c5f3b81d69bb0f519cba9a219391daaebad4679241f8f5f324c86b5f0173895` |
| `Results/GM_30/Hug_GM_30_validation_onset_error.npy` | 953 | `7e600f3c53ae4106f1594f9de0f92b29` | `c6b8d9bb1a3939516a33db8e186d6da5f4f6405c658fa2b8ef699165921779fc` |
| `Results/GM_30/Hug_GM_30_validation_r2.npy` | 953 | `579413628b68d7ab7bccdfb6da5c6746` | `3b8646249c95f8c4cefa133af44cd7a84a8cf71c03ab84a30118a61c1bd82a20` |
| `Results/GM_30/Hug_GM_30_validation_Size_distributions.npy` | 560 | `140065e870ee343005e2e581a18994a7` | `c9755631ce49432954b88cd7970583bef9e513c8437ab057b82e44bf8ec26dd8` |
| `Results/TA_35_D/DelVecchio_TA_35_D_calib_FIDF.npy` | 15,730,249 | `71498c9f2ab0989dcec8e9f742c991c2` | `c2332d6184dae4c5d97d5024f978f4beb14fdb3735244741f9d794cf2add07db` |
| `Results/TA_35_D/DelVecchio_TA_35_D_calib_nRMSE.npy` | 1,063 | `6761e74e478c6fd641599516c4e59b10` | `00d80943e349885d9401b95dab7bf4ebdfd64e430fe5ec1fb62018489eaad767` |
| `Results/TA_35_D/DelVecchio_TA_35_D_calib_onset_error.npy` | 1,063 | `0095fea9eab9ba0ebd12190fe071f8e4` | `a2572b7d8b2bfeab0a4948f81b184bde1bee7ee31b697eff3ba5de53ef9f8ee1` |
| `Results/TA_35_D/DelVecchio_TA_35_D_calib_r2.npy` | 1,063 | `2888cad76e00370bca7063350ed0b51c` | `135b3be24f33db6a584e035618a0b8c41eedbcc95c3e8a5c064917776483e26f` |
| `Results/TA_35_D/DelVecchio_TA_35_D_exp_discharge_times.npy` | 23,965 | `fe775bbf9e9acea90de70a5218cf6126` | `6782c943f0b1e391b612f5d91cf18bc334b7fc234df5129b91364a0574bf861d` |
| `Results/TA_35_D/DelVecchio_TA_35_D_exp_force.npy` | 491,648 | `ff674ba953eacce36eb103d8212a3d8c` | `b810bf073244183ab2209377bbe5165a566f7dd6d983fda4b0682d98ba770b6b` |
| `Results/TA_35_D/DelVecchio_TA_35_D_MAIN_results.npy` | 1,512 | `55d42191090c69230643af6a6ab99167` | `52a084ddb4b196fa56b64181b49dadbed801eb98eeda7f954abd66812081610a` |
| `Results/TA_35_D/DelVecchio_TA_35_D_parameters.npy` | 480 | `4eb42ec29e4f590b25b2aace666fc3dc` | `125c021d703f3709b32d59568ac1cc7b5b5401372e12e52721ebddcfa7a56809` |
| `Results/TA_35_D/DelVecchio_TA_35_D_PRED_discharge_times.npy` | 804,913 | `d007a947ebad4519fa6fd45ecd63aa60` | `f0753f1af1f988ab5eeb93a34040f2eeb80b4e9bd2a15e4264f8fa86cc53b9c8` |
| `Results/TA_35_D/DelVecchio_TA_35_D_time_array.npy` | 491,648 | `0c6e0c975ea9aef15ae185c51986fff7` | `3bca86054b641f375702a9b33c92153dd24f28a252126def1b5f96c570fb2881` |
| `Results/TA_35_D/DelVecchio_TA_35_D_validation_FIDF_sim_test.npy` | 15,730,249 | `e1e68aa6c1cb28b6ce0bc381c150e3c1` | `b32c4e6e1e6b4687b7c05712a37499e8324ee872dcf2f59b643e5d2749fcf7b9` |
| `Results/TA_35_D/DelVecchio_TA_35_D_validation_nRMSE.npy` | 1,063 | `1dd40e5de23f9567c4f603448febd588` | `87f26190a69e9ece7f4f00234c72bbb478794966fe12238dbf3276d4e10331f9` |
| `Results/TA_35_D/DelVecchio_TA_35_D_validation_onset_error.npy` | 1,063 | `ee8f6e81c7c8806787cbd409962a2fb5` | `74aa174b28e7139fb5c28402be3d938e45b25fb1cf0af6ccbd05ed61fbf18ecf` |
| `Results/TA_35_D/DelVecchio_TA_35_D_validation_r2.npy` | 1,063 | `5f81629613651fb887f10fb9feff412b` | `b40ceb7713424d6a06105990493da2ac80bb9a43dd1f61c3cd56373e0509e457` |
| `Results/TA_35_D/DelVecchio_TA_35_D_validation_Size_distributions.npy` | 640 | `8a0722de14c858129529a6c986dc5359` | `bfcb520d8994660ff990d15d3ce25c22f900a06a66c63edf39d0be52d466947a` |
| `Results/TA_35_H/Hug_TA_35_H_calib_FIDF.npy` | 10,323,089 | `7c96478f88ebceb705bcc96ba9f6fe1b` | `de45d4212a16204c81d16d5826e85bc83bb948368f9331ba1b5459fa9af0aee9` |
| `Results/TA_35_H/Hug_TA_35_H_calib_nRMSE.npy` | 821 | `0487708298386fdddc38020f3115c58e` | `4679ceba0ceaabfd62b665f4fb2559739c33b11a8b393049b7dcf6faf6100d23` |
| `Results/TA_35_H/Hug_TA_35_H_calib_onset_error.npy` | 821 | `c2ba6c64bd88d9b6ad23b23a56b89adf` | `aaead90ffd4f4119188ce3faf0eb5451e46e18af93d6a49e52503d92a9e85218` |
| `Results/TA_35_H/Hug_TA_35_H_calib_r2.npy` | 821 | `42a7def019fdcdc31632e81bb1efab03` | `1cced8292606e4f8964418f47c61af96b5b98b100f7134ecdc678d0bd23735b1` |
| `Results/TA_35_H/Hug_TA_35_H_exp_discharge_times.npy` | 13,726 | `e9ca678253f5a6e41a8be2a544a33c81` | `cd3c58a28228be33602ef0dfcb1a9a11f8a0d7c3ba79fc3d262730f78b07f6a6` |
| `Results/TA_35_H/Hug_TA_35_H_exp_force.npy` | 491,648 | `ff674ba953eacce36eb103d8212a3d8c` | `b810bf073244183ab2209377bbe5165a566f7dd6d983fda4b0682d98ba770b6b` |
| `Results/TA_35_H/Hug_TA_35_H_MAIN_results.npy` | 1,239 | `0d67de78695625fbb88b147006715abd` | `2792b671012b6952bee1260ea9c552ff142b9466e78ad7284bab2bd8a4db8201` |
| `Results/TA_35_H/Hug_TA_35_H_parameters.npy` | 480 | `a43bf873c10f8f5d81531bb1e3e79d92` | `cc64ff4ee0e20c24ff9cd6b379f5bb8b18edd0923cde3a1bb5afb9e21abd13da` |
| `Results/TA_35_H/Hug_TA_35_H_PRED_discharge_times.npy` | 788,388 | `02dba0e712ee2cbd83fcd26cd5be6009` | `82cd9593437b3f31b34ba1d0af37aead8375e3d4cfc0e661e289d948d8762cd2` |
| `Results/TA_35_H/Hug_TA_35_H_time_array.npy` | 491,648 | `0c6e0c975ea9aef15ae185c51986fff7` | `3bca86054b641f375702a9b33c92153dd24f28a252126def1b5f96c570fb2881` |
| `Results/TA_35_H/Hug_TA_35_H_validation_FIDF_sim_test.npy` | 10,323,089 | `29a161d3c5223a43b626351d86928abc` | `77a8923960cf4ee6775be2759cd65b7239ccecfb6cbb522e972edf061c1549a3` |
| `Results/TA_35_H/Hug_TA_35_H_validation_nRMSE.npy` | 821 | `40be94272fa0a604c651b307b5960a15` | `5d4d45236383afd46e9efc4f32691312da56ec4c3333d66ea5400d500581852e` |
| `Results/TA_35_H/Hug_TA_35_H_validation_onset_error.npy` | 821 | `76eb202fa8d33e54021cbbe16711d10a` | `6bf823f0473aaf893a64ee1f89e28207ee7a486565cac5139d39c5a8719afbb1` |
| `Results/TA_35_H/Hug_TA_35_H_validation_r2.npy` | 821 | `b60d440f694b89e455c37855bfa4bbd5` | `9fa6b5db1344c5298a9a2e91bf2570d11bc7dd01c282b283518ac18540f2e51f` |
| `Results/TA_35_H/Hug_TA_35_H_validation_Size_distributions.npy` | 464 | `524c4b01782d449cdcdb1e291ff701cc` | `49ec4eafbb23c67006aff4ddcdc9a922463f4842bdc0e1778228c61cf057680d` |
| `Results/TA_50/Hug_TA_50_calib_FIDF.npy` | 7,914,389 | `aa7fa2119e4af0b89c444e893d148abb` | `63cf7e7e7ec528db9aa0408183905127d32a6243be81901c501c16c342eab226` |
| `Results/TA_50/Hug_TA_50_calib_nRMSE.npy` | 667 | `431784722ee2878ee82b660c353a4a28` | `e7582ccbb20442672eaece40f00fc8c516e849f1cdf17f5873ba1eea624a372b` |
| `Results/TA_50/Hug_TA_50_calib_onset_error.npy` | 667 | `6e873d4030afc3b2a39e3cf45ca26ce7` | `5e66945b454b02b0eac42d4e4171058f60ce37e154be76af9cefe1ddc1746546` |
| `Results/TA_50/Hug_TA_50_calib_r2.npy` | 667 | `33b925e0f497b045c2463f24934cbc95` | `387a1a46090484bbddc56727b1e9f6a2de4056fa8bc7c0a80e24fc409c440686` |
| `Results/TA_50/Hug_TA_50_exp_discharge_times.npy` | 10,711 | `b5459a1fa216e071f5912a3cfc8670cb` | `c7783d7f1b3c664045095859a338fccd7901a4908dc8ebb749caf527061ee51d` |
| `Results/TA_50/Hug_TA_50_exp_force.npy` | 565,376 | `47f82b008ab484da3391e9823c1f0464` | `4e3409415cbd1362ca40aa32202edef8e0ac65afa564e07af19235a8a81e0085` |
| `Results/TA_50/Hug_TA_50_MAIN_results.npy` | 1,057 | `aac90a15c307f62c203251b7e9e9e79a` | `7b6efd2d4296264940976c7bf72a66e61641d6207b468bcb5e17f13da021b695` |
| `Results/TA_50/Hug_TA_50_parameters.npy` | 1,152 | `0eae8f41bd4eaecd3ee383dd5821b229` | `ba1b238fe95c080c053cbf09dbb6c8ee0537679e417e231d6bcf2ef0c9365ed5` |
| `Results/TA_50/Hug_TA_50_PRED_discharge_times.npy` | 2,410,794 | `b626c09650222bdc78a1943c27b303e2` | `5fc1b275cbf71759fcc4f92527bb1ec691d288fba5e7d3a4a4e066b535491772` |
| `Results/TA_50/Hug_TA_50_time_array.npy` | 565,376 | `bf5b8f5e901bea74d321a9b1c50025be` | `a022b1a7b6797a4dbc757ddd0f913da6d30479e827dee6e181f751acfd62e042` |
| `Results/TA_50/Hug_TA_50_validation_FIDF_sim_test.npy` | 7,914,389 | `961cbb7d6ddc614ffe2ce3f5d93fad7b` | `d05f28e1ab79599476a5b57bbc9d27311e008883b5e737abc2194d7f4708ee04` |
| `Results/TA_50/Hug_TA_50_validation_nRMSE.npy` | 667 | `57e0e87073538ab08e740c33a9d1b8ca` | `8f8ba8697c0c704b3534bfa9c86264e38944b44a96e4437be5d388a0cca1caf6` |
| `Results/TA_50/Hug_TA_50_validation_onset_error.npy` | 667 | `7872241d96dd0899ae6596f3eeb49565` | `eb105f9df691ba61c91da6772661d6ce603a303df52fc1a02120165b1d177b78` |
| `Results/TA_50/Hug_TA_50_validation_r2.npy` | 667 | `b5dafbce2cf3352b435ba73849544190` | `278f14cc253af6950bbfd7bb7ac5dfdfd9bf9856182e64d4da7fc9ee713dd8e2` |
| `Results/TA_50/Hug_TA_50_validation_Size_distributions.npy` | 352 | `b50053e653b877ded689ba49241e1bc5` | `63415448e0fb0cab9d8cb556f9d9138ae72d86b30d32a17ca94c45958f533369` |
