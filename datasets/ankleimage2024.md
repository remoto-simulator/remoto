# AnkleImage (Zhang et al., 2024): the ankle on a pedal, with ultrasound

Record of a public dataset, read on 2026-12-16 for issue #100 (section 23 of `MODEL-NOTES.md`).
None of its files is in this repository: they are downloaded from the source below, and the table at
the end gives the hashes of the files that were read.

- Source: BioImage Archive, study S-BIAD1482 (DOI 10.6019/S-BIAD1482,
  https://www.ebi.ac.uk/biostudies/bioimages/studies/S-BIAD1482), the data of Zhang et al. (2024),
  a data descriptor in Scientific Data (doi:10.1038/s41597-024-04285-x).
- Downloaded: 2026-12-16, the `.mat` files of tasks 1 and 2 (189) and the 5 spreadsheets and 7
  `.docx` of results of task 1 (12), 201 files and 131.6 MB, from
  `https://ftp.ebi.ac.uk/biostudies/fire/S-BIAD/482/S-BIAD1482/Files/`. The study has 503,340 files,
  almost all of them ultrasound images, which were not downloaded.
- Licence checked: CC BY 4.0 on the BioImage Archive (the attribute `License` of the study). The
  article itself is CC BY-NC-ND 4.0; that is the licence of its text. The record of issue #115 had
  "not declared".
- Files: 201, 131.6 MB; the archive publishes no hash, so only the size was checked, against the
  `Content-Length` of the server; their sha256 are below.
- Format: MATLAB `.mat` (read by `scipy.io.loadmat`), `.xlsx` and `.docx`.
- Subjects: 10 in the article (A01 to A10, 7 men and 3 women, 26.1 ± 2.5 years); tasks 1 and 2 have
  4 each (A01 to A04).
  - Task 1: isometric dorsiflexion, seated, the knee at 90°, the foot on a pedal at 7 orientations
    from −15 to 15° (0 the pedal parallel to the ground), the surface EMG of the tibialis anterior.
  - Task 2: isometric plantar flexion on the same pedal, the EMG of the soleus and the two
    gastrocnemii (the files hold two channels, `emg_1` and `emg_2`); the knee is not given.
  - At each orientation the article describes three trials to the maximal contraction, held 2 s, and
    three trials of 7 s of two ramps up and down; it does not give the target of the ramps, nor
    which sign of the pedal is dorsiflexion (its torque is positive in dorsiflexion).
- Channels: in each trial file `emg_1` and `emg_2` (V), `loadcell_left` and `loadcell_right` (V;
  in the files of 110,001 samples `loadcell_right` has two columns, the second the target) and
  `trig`; some files add processed cycles (`loadcell1`, `loadcell_nor1`, `PA_*`, `R*`). Only the
  files that hold `time` give their rate: in task 1, 1 kHz for A01 and A04 (7 s) and 10 kHz for A03
  (60,001 samples, 6 s). A02 of task 1 (8,001 to 10,001 samples) has no `time`; its `trig` pulses
  every 50 samples, as in the files of 1 kHz. A03 and A04 add seven `angleX.mat` of 110,001 samples
  (the trials at 1000 frames per second), and all those of task 2 have 110,001: they have no
  `time`, and their `trig` pulses every 10 samples, which at 1000 frames per second is 10 kHz, so
  11 s. That is an inference, not a rate the files give; until issue #142 this record took every
  file at 1 kHz (those of A03 as 60 s, the others as 110 s).
  The names write three of the angles with an underscore (`angle_5`, `angle_10`, `angle_15`), read
  here as the negative ones; in A02 the angle 0 is also written `angle_0`.
- Force or torque: the voltage of the load cell under the pedal (±10 V for ±300 lb; the torque is
  the force times 0.1 m, positive in dorsiflexion, by the article); no N·m in the files.
- Used for: issue #100, the torque against the angle of the ankle: not possible with these files
  (below).
- Reader: `pyremoto.datasets.load_ankleimage2024` (issue #142), which checks the files against the
  table below; `python/examples/ankle_torque.py people` measures the people of section 23 of
  MODEL-NOTES with it.
- Problems:
  - the trials of each angle are three, of two ramps each, not the maximal ones: there are three
    files per angle and subject, of the length of the ramp trials, and their peaks change little
    from one angle to the next (task 1, A01: 1.9 to 2.3 V at every angle). In the files of 110 s,
    `loadcell_right` has a second column, a trace from 0 to a set value, the target of the ramps:
    the same at every angle of a subject (1.2 V in task 1, A03 and A04; 1.4 to 1.6 V in task 2).
    The peaks of those files follow it, from 0.5 V below to 0.7 V above; furthest below are those
    of A04 in task 2 at 10 and 15° (0.3 to 0.5 V) and of A01 at 15° (0.2 to 0.5 V). The maximal
    torque at each angle cannot be read, so the force–length relation cannot be compared with them;
  - the knee in task 2 and the sign of the pedal are not given;
  - the article gives 10 s for the trials of tasks 1 and 2 in its Table 2 and 7 s in its text.

## Files

The files that were read, with their size in bytes and the sha256 computed after the download; the
paths are under `Files/ScientificData/` of the study.

| File | Bytes | sha256 |
|---|---:|---|
| `Task 1/Manual labeling/A01_results_PA and normalization.xlsx` | 229,276 | `bbfa9c952672a886eeb09ae67dcda0aef0abb597c69f298473acfd0fedc956f8` |
| `Task 1/Manual labeling/A02_results_PA and normalization.xlsx` | 187,853 | `984d969769907b14f2378293a2a1dbe8ef37ec6be1c0712c26fd18a604ccad0c` |
| `Task 1/Manual labeling/A03_results_PA and normalization.xlsx` | 230,350 | `0991e53c8a9a4d0a947d45ffe12d9800622ff29ed68050c68a1cfdf3a7cced0a` |
| `Task 1/Manual labeling/A04_results_PA and normalization.xlsx` | 230,950 | `19115d880e2b5b27fcaa8a4ee6426f7a25099268a05cfe1e12acd95035495e0f` |
| `Task 1/Manual labeling/basic results/Ankle_A01/results plots.docx` | 5,834,353 | `e8616b7d1dd0ea040c63e7576cacefb9f4241a336e0c505951a6a639af707267` |
| `Task 1/Manual labeling/basic results/Ankle_A02/results plots.docx` | 7,020,998 | `e22cc6c125dd5cc83b8436ad80b6cdf8fe4809433fa752725ff651da128cc01c` |
| `Task 1/Manual labeling/basic results/Ankle_A03/results plots.docx` | 3,227,489 | `66ebd2e0d6cb9af8630228dea8b9110e4ef3d74fd55dcc6bad70ed6a4b608fbb` |
| `Task 1/Manual labeling/basic results/Ankle_A04/results plots.docx` | 5,089,245 | `d8598445fd074a84d57d02b0763e2bc7645bbeabed711f1c548ecce3b3403141` |
| `Task 1/Manual labeling/basic results/regression results.xlsx` | 37,618 | `d19e28acdb445489e2b6adecb87ee57a4d09ead4c4fb6fe8ed5dff47be23d5a5` |
| `Task 1/Sub_A01/angle0_trial1.mat` | 235,123 | `2ff19db5f96306d9b9f8359f8ed097aeeb81dd997eb9b0f9afa1f3a3b09da0dc` |
| `Task 1/Sub_A01/angle0_trial2.mat` | 226,896 | `19b596b02851c12121e6e3f11ca172a9936738c2cb9c25c7b601c7ea26557209` |
| `Task 1/Sub_A01/angle0_trial3.mat` | 226,440 | `879a93632930a7e54d177ba088fbbdb679ea6891fa69082871b8fdafda69d149` |
| `Task 1/Sub_A01/angle10_trial1.mat` | 236,490 | `e1495b51a84c1e205f4d89093a604d92160c5103653f89f3ea5a9e45e7f5d8d1` |
| `Task 1/Sub_A01/angle10_trial2.mat` | 247,125 | `8d519e737282113795e8210b54c1fe1bb772189ba850ea0bc604818136d35b48` |
| `Task 1/Sub_A01/angle10_trial3.mat` | 231,162 | `8e23f5c037a1d5988f215b0ac0bc25d0d4568149eaf5eefc7b14f737a119d8de` |
| `Task 1/Sub_A01/angle15_trial1.mat` | 207,616 | `c251fd842cb94f363b83c70ffa1c020e2b19bb7fd8c9ba6b5b8875d6b7f86fb9` |
| `Task 1/Sub_A01/angle15_trial2.mat` | 240,431 | `ce7dc22337c434400ea67ae12bee54030b4c1a5dd7eb8dd27b455ed3a0d717c0` |
| `Task 1/Sub_A01/angle15_trial3.mat` | 234,374 | `d6c439a34cfbc32935a151d3b42a1dfa63331a824722159da564382cdd26a853` |
| `Task 1/Sub_A01/angle5_trial1.mat` | 243,203 | `e14970d82154724b0740f214440ff0b74965d5cb2f6e8ee5b92e6ae80d1a6af5` |
| `Task 1/Sub_A01/angle5_trial2.mat` | 237,296 | `12a899f48b2992e008148918691147ae3357dc0c410145f4462a8e7c59d47643` |
| `Task 1/Sub_A01/angle5_trial3.mat` | 254,329 | `4f59a5471194e8ed5668c9751701d13740f9ddaf926dc8e31d4fd90bbbb40c50` |
| `Task 1/Sub_A01/angle_10_trial1.mat` | 217,295 | `83272db502e11565b0cba1442a9520ae8ddb7498a3e3afdfd4b863ff76eb4575` |
| `Task 1/Sub_A01/angle_10_trial2.mat` | 238,572 | `e4b84a78f002de3e91fb0f53317995e139d15c037ff0b75c49d135e4d3678afd` |
| `Task 1/Sub_A01/angle_10_trial3.mat` | 233,741 | `224fb7dec56a8b1fff1fae7b144e7781a8b5f811cc098d55be86ae8cd5a6081f` |
| `Task 1/Sub_A01/angle_15_trial1.mat` | 228,601 | `f7a3152d5ddd35261f25769f2321d95c0179a3898a457adc4acc52833fbba8a1` |
| `Task 1/Sub_A01/angle_15_trial2.mat` | 222,922 | `a8372b412999e1df002e0b369789bb2ccebf3e83448629266bcb68b284ca6600` |
| `Task 1/Sub_A01/angle_15_trial3.mat` | 226,690 | `054a99d169e4f03d9a8c75597461579795faeb389bce808bf7bb0847e4633fe8` |
| `Task 1/Sub_A01/angle_5_trial1.mat` | 227,763 | `890ef35ec821b63cc501f7f70a3866490e03ad60e821ccfc6db25af3755a4abe` |
| `Task 1/Sub_A01/angle_5_trial2.mat` | 236,671 | `3ba64c4f0f32847b3405ea431fbbb19c6449726b1fcce745cb53d00db42c8592` |
| `Task 1/Sub_A01/angle_5_trial3.mat` | 230,368 | `6e40968ee3b80bb91e0aea0889f7873e57a76f4d06564d6a2b10584de96810c5` |
| `Task 1/Sub_A01/results plots.docx` | 5,834,353 | `e8616b7d1dd0ea040c63e7576cacefb9f4241a336e0c505951a6a639af707267` |
| `Task 1/Sub_A02/A02_angle10_trial1_dorsiflex.mat` | 68,448 | `6801f1c653fab1e779be26262dfee0d3255674bca5e6c5899d663a83c59474db` |
| `Task 1/Sub_A02/A02_angle10_trial2_dorsiflex.mat` | 69,359 | `919ab79959ccd37fd68bd92a8e34465c6599af6db6fd9ed37c250ea906c14175` |
| `Task 1/Sub_A02/A02_angle10_trial3_dorsiflex.mat` | 69,681 | `cf348afb26971ca220727b003840571449112a94d237d73a470fbd828035ef8c` |
| `Task 1/Sub_A02/A02_angle15_trial1_dorsiflex.mat` | 68,963 | `5011eab905e63548a6355856bafdea9454cd039f69a3742495f6056fbe9d4d02` |
| `Task 1/Sub_A02/A02_angle15_trial2_dorsiflex.mat` | 68,700 | `9965e7e3772f834e2245e09c81692eb24690f895b2c2dbce834d2432141dd222` |
| `Task 1/Sub_A02/A02_angle15_trial3_dorsiflex.mat` | 69,323 | `c6ccbf03d907ba9f8f3b482df2fef7ecddf23da6245fb825517bc8c920317f78` |
| `Task 1/Sub_A02/A02_angle5_trial1_dorsiflex.mat` | 68,991 | `8c3c15c8629d5aec492cc4b180e27024272237851ce2e8aefc1f32b7cd422a4a` |
| `Task 1/Sub_A02/A02_angle5_trial2_dorsiflex.mat` | 70,197 | `5051be80c8dfbca5171d3b3298d9a383a8b43084b4f707aee4ccbdc2bfb8d92a` |
| `Task 1/Sub_A02/A02_angle5_trial3_dorsiflex.mat` | 69,913 | `10b60f88a1166899298274960865551fa2a91466ac880be837cfff229ac5c657` |
| `Task 1/Sub_A02/A02_angle_0_trial1_dorsiflex.mat` | 54,193 | `875a19396c56bd6e07ad34782b03e3e6ea0ddcddd5db47eaaa7c3bacda1cd5a4` |
| `Task 1/Sub_A02/A02_angle_0_trial2_dorsiflex.mat` | 54,292 | `1cef7a18fb48263e564a4252e56ac1fdfc4e39c891edc01e9927ca6d122b7763` |
| `Task 1/Sub_A02/A02_angle_0_trial3_dorsiflex.mat` | 55,199 | `24c816cf09c8073c01d26bac58db2874e659c92a290d6e7dcefc9c1b64c2a0b7` |
| `Task 1/Sub_A02/A02_angle_10_trial1_dorsiflex.mat` | 68,571 | `afb6bd6ba798927aba8af090aae46f8bac39bfd31b4d4197e156b7dda0f8fbf6` |
| `Task 1/Sub_A02/A02_angle_10_trial2_dorsiflex.mat` | 72,356 | `4a604a81cf2659c5f41abe55555ee346cb959484749680987a9c2626e63d35cd` |
| `Task 1/Sub_A02/A02_angle_10_trial3_dorsiflex.mat` | 71,158 | `581fd809e9844888733c0aa71fcb72603c6954254f8a4da41e87b464048095fb` |
| `Task 1/Sub_A02/A02_angle_15_trial1_dorsiflex.mat` | 70,223 | `54df6ce783a2e235aabea8dc22fa72e4ff7bc3122d1e79dbf7ee5623f7a171a6` |
| `Task 1/Sub_A02/A02_angle_15_trial2_dorsiflex.mat` | 69,594 | `ebb59fb0f73037f00e8d539242c2446ce20521362782a9a228dd121fada4c156` |
| `Task 1/Sub_A02/A02_angle_15_trial3_dorsiflex.mat` | 68,839 | `2b7a981a046d51108f41d366b12c65072c4947ef90ab5a7f2808f44d98fdd402` |
| `Task 1/Sub_A02/A02_angle_5_trial1_dorsiflex.mat` | 55,850 | `f5441328b9adee591ebc44f4bf98e0261deb4d2da50acd30831ff8f232cc69ed` |
| `Task 1/Sub_A02/A02_angle_5_trial2_dorsiflex.mat` | 68,406 | `aea74889c6d39b7364499580363abd09d3704c09a4515e6fefbc34c54b28eb91` |
| `Task 1/Sub_A02/A02_angle_5_trial3_dorsiflex.mat` | 69,310 | `35a9289d7a40d3f9138442b8843954aba9316b4e556bde3f21bf01c2cfaaf606` |
| `Task 1/Sub_A03/angle0.mat` | 598,300 | `fd16dda50c55046e87990fe55c2779b695563f81b1290dda8becfd95b99de189` |
| `Task 1/Sub_A03/angle0_trial1.mat` | 598,300 | `fd16dda50c55046e87990fe55c2779b695563f81b1290dda8becfd95b99de189` |
| `Task 1/Sub_A03/angle0_trial1_1.mat` | 792,119 | `79d4c6ab99a4dac3aa7111c881b4d259410b46b65fa3e7e0bf5e48c990e9ce2a` |
| `Task 1/Sub_A03/angle0_trial1_2.mat` | 758,489 | `17dce617823be72cdf7995102b195e3503ca1020e60b1d796bb0e2d4b8745912` |
| `Task 1/Sub_A03/angle0_trial2.mat` | 804,180 | `50f2676bea404f52a27ed768f7525c9ce677dfd2edba2fe981d6df892c36fdd3` |
| `Task 1/Sub_A03/angle0_trial2_1.mat` | 782,792 | `a8748cc635c3418cc2f22f60df0c5ef9867bcbacccac19748c1c345af61951ec` |
| `Task 1/Sub_A03/angle0_trial2_2.mat` | 772,229 | `d9b5b53dc8ba1ba47324510178192386e847f94029fb4b0497c11b68e292b0e2` |
| `Task 1/Sub_A03/angle0_trial3.mat` | 798,688 | `03e0f6bfec737e8fd7bb17d19a9224372ab7988f045771acccfe93aeb2874b5e` |
| `Task 1/Sub_A03/angle0_trial3_1.mat` | 778,615 | `5ca54ba58d7bea6df1a7d0883cd5c7231362b5eb6fa1366c623b2a851157712e` |
| `Task 1/Sub_A03/angle0_trial3_2.mat` | 765,408 | `25be6a236187610daecc921c70ad31cdb82d3022aed17dd8ead6d89fc66131c5` |
| `Task 1/Sub_A03/angle10.mat` | 606,884 | `50fb891b6edcb82f40995e1000191455baa144fdae1c89812aa9b50b43f6f9e9` |
| `Task 1/Sub_A03/angle10_trial1.mat` | 800,802 | `31abd8e230a296baaf0b6a9339990918e7b5d7541a899340a772f74359b6d688` |
| `Task 1/Sub_A03/angle10_trial2.mat` | 800,525 | `f7fa22babb4c7817cbdc26cedc6be946e6db421d0d2f474234ea36e5f994fa02` |
| `Task 1/Sub_A03/angle10_trial3.mat` | 796,373 | `bdd958bb59084ebfedd08285c5576583f283ba2d3112c2e78013ad88e25f6f28` |
| `Task 1/Sub_A03/angle15.mat` | 611,730 | `fa12c60c69c2bfa073d31239f09f598b4a0d09e87a18119d3924caa612983358` |
| `Task 1/Sub_A03/angle15_trial1.mat` | 794,271 | `ac26f7b868265847d0ca85d32c44c8937a0d531a628db41f25c9d389b421b528` |
| `Task 1/Sub_A03/angle15_trial2.mat` | 800,191 | `d31c95b08199533032446c123ee69e9b76c77f7586eb84186518117df1853641` |
| `Task 1/Sub_A03/angle15_trial3.mat` | 804,864 | `8e682266312bbbcac91f2f6be450b0dbaf1cd911ff94decda83b3b1d59a93182` |
| `Task 1/Sub_A03/angle5.mat` | 604,394 | `2e8c616ad6345e47fe575474ef9025b4b4acf50c2406cbdedcad22c82ff5e963` |
| `Task 1/Sub_A03/angle5_trial1.mat` | 789,064 | `74a68de3e30fb1c00189911c028844138fb0ce0a03c6128ff8f8dbccbe590054` |
| `Task 1/Sub_A03/angle5_trial2.mat` | 801,560 | `49dfb244c1ae6aac10c62b6dfaabde6ce0912d7e6fe339e13823af9be0349097` |
| `Task 1/Sub_A03/angle5_trial3.mat` | 800,132 | `e7103db0b4ff9c433c6821921d2802ec067b17d5070b8eb83eef691237072b9a` |
| `Task 1/Sub_A03/angle_10.mat` | 605,999 | `b4322836316bd7bd7717f7e12cba9d882648e2e2a73cdb543a6380ba1398e266` |
| `Task 1/Sub_A03/angle_10_trial1.mat` | 809,878 | `af5942a0ef3f6742473b5bbec88c471baa2fa1596b0739dcbdff7eed72935ce6` |
| `Task 1/Sub_A03/angle_10_trial2.mat` | 805,833 | `3a77afd8ce54a0832b9978b58a5393256870544941e3b50fcf9ea4ac3ecf5ed0` |
| `Task 1/Sub_A03/angle_10_trial3.mat` | 801,405 | `d88276d35e58389f4d23897c0d8c9a3ebcd12c3e6a7983fe1cb54de2a8190e3a` |
| `Task 1/Sub_A03/angle_15.mat` | 608,039 | `25a58585c169b41bb540bf4166aa4a590db2fcc1d7228173ea454d0f514437df` |
| `Task 1/Sub_A03/angle_15_trial1.mat` | 799,944 | `c5b9d8e306a959dd62ff150b5820db180d617b7251b4727969c7d45371f69e50` |
| `Task 1/Sub_A03/angle_15_trial2.mat` | 799,486 | `216b802ac669aecb0b09e06883dd2af18cdb413d12e34b3b33dd4c7aa2db8775` |
| `Task 1/Sub_A03/angle_15_trial3.mat` | 800,089 | `83f84a312ad23b1a40721b67ac31ced9c914b70e498f54f0420cde4f1f3d9a47` |
| `Task 1/Sub_A03/angle_5.mat` | 618,740 | `31ec1929f5abc0e0c51d96e5c515b3a07dde6f08b609fe50bc66b303dc027c7e` |
| `Task 1/Sub_A03/angle_5_trial1.mat` | 809,290 | `935c2d400ea45b4be5ee025708fc1fabe32523308ca23f8643f0c9502e6aedf2` |
| `Task 1/Sub_A03/angle_5_trial2.mat` | 803,800 | `bfc0b7862071eb275a979101fe80c299f803c8e27090e2a84448e4847074da57` |
| `Task 1/Sub_A03/angle_5_trial3.mat` | 802,471 | `927805d814b3a774239bb8b6723a877b9fa6ff572e8247894428aeca570b5603` |
| `Task 1/Sub_A03/results plots.docx` | 3,227,489 | `66ebd2e0d6cb9af8630228dea8b9110e4ef3d74fd55dcc6bad70ed6a4b608fbb` |
| `Task 1/Sub_A04/angle0.mat` | 633,834 | `5854b6094e181131479a1455edf2c3e6ae2dc3d9b79fdf17e14761bbe639873d` |
| `Task 1/Sub_A04/angle0_trial1.mat` | 211,168 | `02afab762cf6af34db5c1dee487b8cc055bd3da143649dd2101af02126255312` |
| `Task 1/Sub_A04/angle0_trial2.mat` | 212,032 | `9784ab972cf121188fb2b765d74f6eba15b0924dc0aeb0f71deb045d74e23d90` |
| `Task 1/Sub_A04/angle0_trial3.mat` | 210,214 | `a36a7d1575468ee414df61708c8e31f90443bdc8036bfa7b90d47a2c3168ddd5` |
| `Task 1/Sub_A04/angle10.mat` | 622,498 | `da495e0510e740669edfa85297af4f661a1e4da7be5be84a6c8257bd82cad4fe` |
| `Task 1/Sub_A04/angle10_trial1.mat` | 225,434 | `62b9804990c17f6cac2b3421a98d9f94c023e183ca134fb98fdfc71b20e5d005` |
| `Task 1/Sub_A04/angle10_trial2.mat` | 220,487 | `b584a597d86d14a63d177fa7f102364149e0c09d5e113781afaf0908ca2c59a3` |
| `Task 1/Sub_A04/angle10_trial3.mat` | 220,737 | `d852ba53fc260cdf39a7b0b2983187e8c69d011c553777e89c671cc098f50aa0` |
| `Task 1/Sub_A04/angle15.mat` | 615,521 | `74cbea2ef3402f26925d9bcfd9f5e8d136a821d51ff7171215616d1e433656e8` |
| `Task 1/Sub_A04/angle15_trial1.mat` | 228,978 | `6f6b7af9dd9b9958912cb08f229a0a8e4d264a7419e84e7025ae993a44df8d88` |
| `Task 1/Sub_A04/angle15_trial2.mat` | 229,633 | `8f87cdd3152b68434aa915abc470e14003f820ade47f922fe23714c87cdac39e` |
| `Task 1/Sub_A04/angle15_trial3.mat` | 215,578 | `9b1f3f0d7e250b00fb6f4069a548fe9398cb8c732058ed9abe72a14c68bb220e` |
| `Task 1/Sub_A04/angle5.mat` | 627,679 | `e81d1b0478f92f6d3681f0177fd18c81f8db4b74b11f77772e49a0f457bb8eef` |
| `Task 1/Sub_A04/angle5_trial1.mat` | 219,431 | `12ae91e0f1c5fd13490e6daa2dcccc0c33d85b76c1e1dc6cb12a3b59d8eae380` |
| `Task 1/Sub_A04/angle5_trial2.mat` | 231,338 | `d083c825d82022125cb5daada2a4da37e91050781b7bce4967f9e13a2932dfb0` |
| `Task 1/Sub_A04/angle5_trial3.mat` | 231,475 | `8126e727eeab3493ce1b91c3d9f836a093be7dc42b5ef6e9d57ea4e82164619c` |
| `Task 1/Sub_A04/angle_10.mat` | 611,813 | `8da9d26c154faf5c3b60e32fac803f0f0589a73527ef2ac48f6fd2d46a45f2ce` |
| `Task 1/Sub_A04/angle_10_trial1.mat` | 219,022 | `0b52b1105f2c4cdbee2922e51d124363f578cbb90e2b3ab12ad1fe1ebe8fe50f` |
| `Task 1/Sub_A04/angle_10_trial2.mat` | 229,883 | `22248b7d07282fe546db3938af979d29e727f10378a5b1c6e455527f3d91f067` |
| `Task 1/Sub_A04/angle_10_trial3.mat` | 226,670 | `667da6196b6a6df231d3b7e00f12337148fafd27a249907a0c5a15f1e500db31` |
| `Task 1/Sub_A04/angle_15.mat` | 628,081 | `d9913c3d561c860a0c4bf6af7db86627e2fc5dbfd8ec01a1a9d4b7756dc963db` |
| `Task 1/Sub_A04/angle_15_trial1.mat` | 213,721 | `92cffe8acb216b3793b02632fc9a57a1def1c5a6b673f7f09e80cddb7c52d1fb` |
| `Task 1/Sub_A04/angle_15_trial2.mat` | 209,175 | `90783800219978e90a01a912e248921af4bf30e04c27ccce5cb645610dee53cd` |
| `Task 1/Sub_A04/angle_15_trial3.mat` | 219,947 | `fff263e1159f36af1364b30e97fb8948aa25a34c6bf5d482192f0c9f71e4e4ce` |
| `Task 1/Sub_A04/angle_5.mat` | 599,713 | `4a2e6a76b8cf26a48fe514f47c87092f01c86ad990705ded3b9ba7a31e882d2f` |
| `Task 1/Sub_A04/angle_5_trial1.mat` | 209,672 | `d399b45a8167bb084e23263fd222f6e7a50b7f95ab87ac407f58c99a8dfb170f` |
| `Task 1/Sub_A04/angle_5_trial2.mat` | 221,113 | `30d06f7c070258317e9990b22bc3bc4e97c07e693d939b4c8b1eb7dd14af96f6` |
| `Task 1/Sub_A04/angle_5_trial3.mat` | 215,642 | `041ec17244b825073cff6a03bc1ccada5fa6c17bfd48a130fbfeb07eb0274f2e` |
| `Task 1/Sub_A04/results plots.docx` | 5,089,245 | `d8598445fd074a84d57d02b0763e2bc7645bbeabed711f1c548ecce3b3403141` |
| `Task 2/Sub_A01/angle10_trial1.mat` | 723,154 | `6878b3c39ec717dbd6dadb241724c8eff4549286ff3e77e8c8186c9f2f4c75d2` |
| `Task 2/Sub_A01/angle10_trial2.mat` | 720,607 | `3830997bbb2a0ae4542dda5f2a7ae07ea77b23797a94b9b3acbd83150371c415` |
| `Task 2/Sub_A01/angle10_trial3.mat` | 727,416 | `1448d1116fc32f5ca7256fb167f21d591e0ae576f2ab5b75917bc85cb47a1412` |
| `Task 2/Sub_A01/angle15_trial1.mat` | 730,181 | `57d3d93bc6625366422508da67909e941abd32d4edcb4fd9697553ae75ece314` |
| `Task 2/Sub_A01/angle15_trial2.mat` | 724,595 | `4fc1b42ea2fabfa6efcf33921144723c7ad30e1a7119ffaab9af95f677ce54d3` |
| `Task 2/Sub_A01/angle15_trial3.mat` | 710,149 | `f67abfa101dfff6341eef3cf5447923d419e162a1b25719f1d71773210f755d5` |
| `Task 2/Sub_A01/angle5_trial1.mat` | 719,544 | `b15db3ad65f25fdac68d54a840fb7590278d4265e9795df9f5653cc3b5175ecc` |
| `Task 2/Sub_A01/angle5_trial2.mat` | 715,082 | `e415e746241d4857b36b37b0745860bcdfe49e4b1e7ee1e0536b4472018530b2` |
| `Task 2/Sub_A01/angle5_trial3.mat` | 716,417 | `2bb9d93723925ceec7f0d43ff702f78936f0cc261fcdca58acb153b67978dfb4` |
| `Task 2/Sub_A01/angle_0_trial1.mat` | 722,874 | `47f0c16ce51216435bd213a7323d1f3c7b06444e9a4cc77f4915e38608f0f996` |
| `Task 2/Sub_A01/angle_0_trial2.mat` | 716,930 | `8ad7be55ac4ea5380a3ace0dee5ce95775789d3f3be77efa670c166c1c4dc25e` |
| `Task 2/Sub_A01/angle_0_trial3.mat` | 717,703 | `b9a52528c769fddd6a5f6fa0d3d9a734107feb613713e66896708cfeab20535a` |
| `Task 2/Sub_A01/angle_10_trial1.mat` | 688,375 | `ff215fc97b86750fe87da03fdd641a3283818ea6f42b51353504ce3a7bb7a085` |
| `Task 2/Sub_A01/angle_10_trial2.mat` | 687,856 | `e77733bdfc026116b2c0eded6582a3d968562e5e458a11b5c13730dcdf3dec32` |
| `Task 2/Sub_A01/angle_10_trial3.mat` | 680,269 | `bee777b3dcb784383abcb70ea3b0c4c5269eb525e06a20d9dd086c56635cc60e` |
| `Task 2/Sub_A01/angle_15_trial1.mat` | 684,416 | `d23066210097da568d9de1f248f8aa892c3064a44b8d9882af369696135d8be4` |
| `Task 2/Sub_A01/angle_15_trial2.mat` | 675,639 | `1e809aff4feeb868e974f45fd6ebc2365e5d4afb40770c8f8bef9c8d252f28d2` |
| `Task 2/Sub_A01/angle_15_trial3.mat` | 678,661 | `0aa81bc342a64831500d33091233a3de31c70973c24f9137ede6a71c7edc2d74` |
| `Task 2/Sub_A01/angle_5_trial1.mat` | 690,394 | `f1ff49d308150a9316464baf10d15ae616e71603639ee2386280ae2ecf06947f` |
| `Task 2/Sub_A01/angle_5_trial2.mat` | 688,847 | `29f59558eebca08b439940117e356ff8263a1359dcd216ee2025b936dc3c4f26` |
| `Task 2/Sub_A01/angle_5_trial3.mat` | 690,858 | `b22f9bc4509e970439695900513fa5efd6a1eb60e5479462d8903ab479a35af6` |
| `Task 2/Sub_A02/angle0_trial1.mat` | 593,811 | `a111bcca151f44aa7877d13afbed33109d79dc2f2c8b34fb122e21cd14b9be84` |
| `Task 2/Sub_A02/angle0_trial2.mat` | 581,179 | `e69de5f5e7716135f9daacc35041bc183caa704a677bcba2764beb0c12cbb37a` |
| `Task 2/Sub_A02/angle0_trial3.mat` | 592,327 | `a670b842ba816cf8c086eb2aa949f16bf4c23c5dd79f54b878a1e684fa35c43c` |
| `Task 2/Sub_A02/angle10_trial1.mat` | 600,555 | `300a4650f944527ed340b158e96a2674db68974c31638fdf1ecb3a4f32c035f9` |
| `Task 2/Sub_A02/angle10_trial2.mat` | 596,670 | `f31abc3be57d8555c3c5b6ddda05f2371223c0cbd4218bc5ed1c33cdbc1afed0` |
| `Task 2/Sub_A02/angle10_trial3.mat` | 599,104 | `ce89633dbaf3f21d4c28f8ed7fe398a45e81798eacca484b266d18683ce31a7b` |
| `Task 2/Sub_A02/angle15_trial1.mat` | 616,036 | `c9e44f74cfc3081d9352c4a6ca893a8741dafefed3b4f178df2a75240979afee` |
| `Task 2/Sub_A02/angle15_trial2.mat` | 610,531 | `ff0cf11895a1d21a43dfbb811ced31ebe360d6b56a4189ff8321d1dd094e3897` |
| `Task 2/Sub_A02/angle15_trial3.mat` | 607,638 | `28404d8b649a5109b68f208f50f63c3726305a47dfbb29f666cd14795cb8c22d` |
| `Task 2/Sub_A02/angle5_trial1.mat` | 596,609 | `b31f5708bd191e9c7de8eb41a19c688b1a06d3d744875e6b5425f0815f2f00c0` |
| `Task 2/Sub_A02/angle5_trial2.mat` | 597,069 | `835193c1cb15545af396a63052eab65a8ffae300f46c3606a8dd0dc3e406fce6` |
| `Task 2/Sub_A02/angle5_trial3.mat` | 592,030 | `d4c60f11ae726d6aeb0422fc30f8c5ec260816e10b4acdbdd9263037733280ad` |
| `Task 2/Sub_A02/angle_10_trial1.mat` | 586,911 | `9c8ed566521e02ab68839bbf2d8ffa51ccc124dc3acd5e16bbaaa806a30b4350` |
| `Task 2/Sub_A02/angle_10_trial2.mat` | 584,128 | `c0bc5653f4bece86718c1abab5ba9c0218235debed56a8f8583a241af9a2d089` |
| `Task 2/Sub_A02/angle_10_trial3.mat` | 587,017 | `ce69392f4b697d4daa3b2f796dfbd98938f994fa7bc4f1ac343ad3407a9a407f` |
| `Task 2/Sub_A02/angle_15_trial1.mat` | 586,026 | `596b3a364d6c4d52bef23e0a78526209c7c517e393ea88277b050bb785982995` |
| `Task 2/Sub_A02/angle_15_trial2.mat` | 588,545 | `824b7f3247095dfb4e99238cc36650b145b58855cfb0ade9e64ce0ca201ccef7` |
| `Task 2/Sub_A02/angle_15_trial3.mat` | 585,214 | `449d167b568f75ac8a2547bd71d365e80140ea291d54cb54cfa5b4ce0fd43eff` |
| `Task 2/Sub_A02/angle_5_trial1.mat` | 594,317 | `be6199cbefc4855f52ca096dc01204867bf1fc301727db1dcc665b358f03922c` |
| `Task 2/Sub_A02/angle_5_trial2.mat` | 591,964 | `ae9f93a491f563b28127bb15fdb0f0e73c84160ba50d35433c22d99c6811d362` |
| `Task 2/Sub_A02/angle_5_trial3.mat` | 586,328 | `3df78d420d733cb679bb74235d9b3cec82114c06418fe1c5e44a9249baf7c8f0` |
| `Task 2/Sub_A03/angle0_trial1.mat` | 633,512 | `3ec96aa4bbdbaa58614e82a71bdd9abfad57d12aef2157f5a8f9b26786aacaa2` |
| `Task 2/Sub_A03/angle0_trial2.mat` | 638,334 | `a204cf2759812fda5c81c9cdfba5ad1e9f75f958b4581c72791784744578dfd2` |
| `Task 2/Sub_A03/angle0_trial3.mat` | 633,557 | `25d2ddac21c1025238f577df7bb519d23abf00a54d21fdb3e5b68c6457bc440e` |
| `Task 2/Sub_A03/angle10_trial1.mat` | 635,596 | `7d23491bd7000c7bff2681eef9e6720704b375ad3626db97aeca3fc7e789e44f` |
| `Task 2/Sub_A03/angle10_trial2.mat` | 626,015 | `119610179381504af6f8be12bd41c4d14bf9f5d1b3980ecf2433f239482df7b6` |
| `Task 2/Sub_A03/angle10_trial3.mat` | 628,769 | `ad050b98cb0ea250d381a51f534a37367cd915978b6a8ef58fb6b0066529142a` |
| `Task 2/Sub_A03/angle15_trial1.mat` | 622,118 | `0aa7ca21198501b87b0de7aabe23ecb5d02b55362649b408cabda56eed563079` |
| `Task 2/Sub_A03/angle15_trial2.mat` | 627,754 | `79676445d20aae1489fad98456cf1541a69ec65ea9461b284290bc1c32234f12` |
| `Task 2/Sub_A03/angle15_trial3.mat` | 623,717 | `2199c8b8de5078b3ae5e229307ec7e0deb1fc328479222cd46c68aa992696eae` |
| `Task 2/Sub_A03/angle5_trial1.mat` | 618,832 | `d9d30d19ec1ebd046f1b523586ee3746e283708a5700614a38e0acef3892a617` |
| `Task 2/Sub_A03/angle5_trial2.mat` | 626,643 | `4e70b5e56c08bbfb6499cea3f30a1563a1d5d044dec795cca848fef45112217c` |
| `Task 2/Sub_A03/angle5_trial3.mat` | 623,910 | `5e7d959619a1e581d7c773be5d53a84ce79be883b22a4fa82165583da5628092` |
| `Task 2/Sub_A03/angle_10_trial1.mat` | 618,327 | `05c15d42e1a1e1b8f3e330b3f49587812a5c1925baf406584d60b52fcf61e7e9` |
| `Task 2/Sub_A03/angle_10_trial2.mat` | 619,987 | `f281a800f61b796a4d316526714f1728f548c09511b8f42c58c77e3974bb2e51` |
| `Task 2/Sub_A03/angle_10_trial3.mat` | 623,007 | `6991126c2f42d6bc402cc62c7b04a0b860cc0f1605c686901f70eae40f01fbef` |
| `Task 2/Sub_A03/angle_15_trial1.mat` | 608,177 | `459f8e5c5ab4d1e3835313ed4d311adcb4ef4877919d0cf9657f73bce65cd08f` |
| `Task 2/Sub_A03/angle_15_trial2.mat` | 608,626 | `25d709dde37ef07aca7a0f07c5551ec370b51f0470c398bd42950be5a983b555` |
| `Task 2/Sub_A03/angle_15_trial3.mat` | 604,568 | `eedfec8b633280482059df957d8721a733f96963d15b9fe2662633ea921f24f8` |
| `Task 2/Sub_A03/angle_5_trial1.mat` | 625,788 | `407dfbaf5d20d021e90fe0a8b7153275b1867e926b95f708383f195cba6e42f3` |
| `Task 2/Sub_A03/angle_5_trial2.mat` | 626,952 | `a21523289eed9a42478283d2560e3f0e83e76f38b686dcac9731562118492739` |
| `Task 2/Sub_A03/angle_5_trial3.mat` | 622,713 | `0e74492abd2313bc1b7e6a12cea04d6bcc763d48d263e61a12647855b62f276e` |
| `Task 2/Sub_A03/nonisometric.mat` | 776,309 | `d991e032472686fca8b51ca0fe92e5ec510a37835de523373782d6877cc2d5ea` |
| `Task 2/Sub_A04/angle10_trial1.mat` | 648,306 | `a4e549f3d2841108c7278b8c8b7122118989205d545301ee72de24133f8a98bf` |
| `Task 2/Sub_A04/angle10_trial2.mat` | 643,872 | `2c3b094b027c456310a58a3f51177e29dd41ee25c43095e6df804f923e581cc2` |
| `Task 2/Sub_A04/angle10_trial3.mat` | 647,651 | `f035d6c5e85cd27068a573b40280a188457777b1239fd5593e3383944ac04e17` |
| `Task 2/Sub_A04/angle15_trial1.mat` | 653,509 | `e13da485bbd786044026a222b848379a815e8bc814ef0b7446924bd78ca4d26b` |
| `Task 2/Sub_A04/angle15_trial2.mat` | 649,960 | `db3d0a95786a0057c22f763399cf11f00c1a5fa20047edefb508ec4f32c258cc` |
| `Task 2/Sub_A04/angle15_trial3.mat` | 644,080 | `e4d0d1eb0070160cd829a804e1ea7ce7a813db4e4972b47b60d5686538c5146d` |
| `Task 2/Sub_A04/angle5_trial1.mat` | 644,293 | `826fb3064997fad656a4a00d49a8c13bd126a5f6b5347edf0d2156c746c00102` |
| `Task 2/Sub_A04/angle5_trial2.mat` | 646,676 | `a26bb7a6b49e18c88dd43674e7aa450cabfd156e12434054bc19bec7162387be` |
| `Task 2/Sub_A04/angle5_trial3.mat` | 643,751 | `4256f40935b0444fc3c98450f96e96153573bb1c769522b2fc66089b3e362c31` |
| `Task 2/Sub_A04/angle_0_trial1.mat` | 642,405 | `1ae2a69d11b776affda488a70b2ec996e34a9181dcc26591ab1dd461a3080064` |
| `Task 2/Sub_A04/angle_0_trial2.mat` | 642,502 | `e18ce584e839a40ed388933b01084667a2669f5374e5b455bbc5f06a9a5b0cbe` |
| `Task 2/Sub_A04/angle_0_trial3.mat` | 643,615 | `9c1a60eb938b3726b1e4e2b9334ac51679f4fa37be73fe2616bf925c3ebba882` |
| `Task 2/Sub_A04/angle_10_trial1.mat` | 635,071 | `62792e6f4e0da439e55473c994bc3ec72b71f2194d97e47e85c99dcdad1a58d6` |
| `Task 2/Sub_A04/angle_10_trial2.mat` | 633,638 | `644ec9b81dabe6e2bd09636e46a2f7f78d8031cbf898091f5a68e1a476f5edd3` |
| `Task 2/Sub_A04/angle_10_trial3.mat` | 635,958 | `be37336284778f7f482e2a62d141d98c684dd11a6ccdc7cf2ffc63d48d52836c` |
| `Task 2/Sub_A04/angle_15_trial1.mat` | 636,735 | `e9a3e788965cdbfa62288478ec90a2f61791242f002ed41221675b0f1ebb5436` |
| `Task 2/Sub_A04/angle_15_trial2.mat` | 638,984 | `d4e030ec6c9d69812a45a8332d2c0a5bb6ade884b0905e04e7957c49d153fc81` |
| `Task 2/Sub_A04/angle_15_trial3.mat` | 633,747 | `b586c89d6298c941dcd53ec647f2ebb1ca822b71a0ce5d9c30411e96d460013f` |
| `Task 2/Sub_A04/angle_5_trial1.mat` | 644,567 | `af2081f0a09927b4afc58dea9053e632afaff6bfb18923076b40ea8d594e1303` |
| `Task 2/Sub_A04/angle_5_trial2.mat` | 633,311 | `f633d4f35d66ce559282d6870ee9eeae3e5c7995bae00215831a624462c3ec13` |
| `Task 2/Sub_A04/angle_5_trial3.mat` | 636,662 | `929e522f017c4a7c8dc112b8928163be5d9c8aae68dd497a02b449d7d0fc2f0e` |
