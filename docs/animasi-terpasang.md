# Animasi yang sudah terpasang di kode (1 Januari 2027)

Bahan untuk merombak semua animasi supaya lebih realistis (aturan "procedural dan IK penuh" di `prompt-lanjutan-10.md`). Daftar ini hanya yang benar-benar ada di kode sekarang. Daftar rencana lengkap ada di `daftar-animasi.md`; status per fitur dan hasil cek di `animations.md`.

## Cara membaca

- **Keyframe:** file di `assets/realhumancraft/player_animations/`, diputar lewat playerAnimator, ditambahkan di atas pose dasar. Ditulis oleh skrip di `art-source/` (reactions.py, grapple.py, zombie_light.py, dan skrip lama) dan dicek `animationTest` untuk yang terdaftar di `build.gradle`.
- **Prosedural + IK:** dihitung di Rust (`native/motion`) dari waktu dan keadaan. Tangan dan kaki diberi titik tujuan lalu lengan dan kaki disusun IK dua tulang (`limbs.rs`, bahu-siku-tangan dan pinggul-lutut-kaki, dengan arah siku). Badan (condong, putar, turun) diatur langsung. Belum ada full-body IK yang menyusun tulang belakang dari tujuan tangan.
- **Ragdoll:** fisika XPBD (`native/ragdoll`), untuk jatuh, pingsan, dan mati.
- **Status rombak:** semua dianggap kasar sampai kamu cek di game; yang sudah kamu sebut kurang realistis ditandai.

## Ringkasan

- 87 animasi keyframe (file JSON).
- 14 modul gerak prosedural di Rust, dengan ratusan variasi dari waktu dan benih acak.
- IK saat ini: dua tulang per lengan dan kaki. Full-body IK, look-at umum, dan sambungan gaya fisik ke ragdoll untuk tarikan atau dorongan belum ada.

## Keyframe

### Reaksi kena serangan dan luka (dibuat `art-source/reactions.py`)

| Nama | Panjang | Dipakai | FPP/TPP | Cara |
|---|---|---|---|---|
| `hit_head` | 0.6 s, sekali | pemain; mob humanoid tidak | FPP + TPP | keyframe ditambahkan di atas pose, arah dorongan ikut pukulan |
| `hit_chest` | 0.6 s, sekali | pemain; mob humanoid tidak | FPP + TPP | keyframe ditambahkan di atas pose, arah dorongan ikut pukulan |
| `hit_belly` | 0.65 s, sekali | pemain; mob humanoid tidak | FPP + TPP | keyframe ditambahkan di atas pose, arah dorongan ikut pukulan |
| `hit_left_arm` | 0.58 s, sekali | pemain; mob humanoid tidak | FPP + TPP | keyframe ditambahkan di atas pose, arah dorongan ikut pukulan |
| `hit_right_arm` | 0.58 s, sekali | pemain; mob humanoid tidak | FPP + TPP | keyframe ditambahkan di atas pose, arah dorongan ikut pukulan |
| `hit_left_leg` | 0.58 s, sekali | pemain; mob humanoid tidak | FPP + TPP | keyframe ditambahkan di atas pose, arah dorongan ikut pukulan |
| `hit_right_leg` | 0.58 s, sekali | pemain; mob humanoid tidak | FPP + TPP | keyframe ditambahkan di atas pose, arah dorongan ikut pukulan |
| `stagger` | 1.35 s, sekali | pemain; `stagger` juga zombie | FPP + TPP | keyframe |
| `hard_fall` | 1.6 s, sekali | pemain; `stagger` juga zombie | FPP + TPP | keyframe |
| `limb_lost` | 1.7 s, sekali | pemain; `stagger` juga zombie | FPP + TPP | keyframe |
| `armor_hit` | 0.4 s, sekali | pemain; `stagger` juga zombie | FPP + TPP | keyframe |
| `shield_left_hit` | 0.5 s, sekali | pemain; `stagger` juga zombie | FPP + TPP | keyframe |
| `shield_right_hit` | 0.5 s, sekali | pemain; `stagger` juga zombie | FPP + TPP | keyframe |
| `stuck_head` | 0.6 s, sekali | pemain | FPP + TPP | keyframe, tertancap panah |
| `stuck_chest` | 0.6 s, sekali | pemain | FPP + TPP | keyframe, tertancap panah |
| `stuck_belly` | 0.6 s, sekali | pemain | FPP + TPP | keyframe, tertancap panah |
| `stuck_left_arm` | 0.6 s, sekali | pemain | FPP + TPP | keyframe, tertancap panah |
| `stuck_right_arm` | 0.6 s, sekali | pemain | FPP + TPP | keyframe, tertancap panah |
| `stuck_left_leg` | 0.6 s, sekali | pemain | FPP + TPP | keyframe, tertancap panah |
| `stuck_right_leg` | 0.6 s, sekali | pemain | FPP + TPP | keyframe, tertancap panah |
| `hold_stuck` | 2.8 s, loop | pemain | FPP + TPP | keyframe, tertancap panah |
| `hold_wound` | 6.2 s, loop | pemain; `get_up` juga villager | FPP + TPP | keyframe, `get_up` memakai badan penuh di villager |
| `breathless` | 5.8 s, loop | pemain; `get_up` juga villager | FPP + TPP | keyframe, `get_up` memakai badan penuh di villager |
| `kneel` | 6.6 s, loop | pemain; `get_up` juga villager | FPP + TPP | keyframe, `get_up` memakai badan penuh di villager |
| `faint` | 1.8 s, tahan di akhir | pemain; `get_up` juga villager | FPP + TPP | keyframe, `get_up` memakai badan penuh di villager |
| `get_up` | 2.8 s, sekali | pemain; `get_up` juga villager | FPP + TPP | keyframe, `get_up` memakai badan penuh di villager |
| `wake` | 4.5 s, sekali | pemain; `get_up` juga villager | FPP + TPP | keyframe, `get_up` memakai badan penuh di villager |
| `wake_front` | 4.5 s, sekali | pemain; `get_up` juga villager | FPP + TPP | keyframe, `get_up` memakai badan penuh di villager |
| `revived` | 4 s, sekali | pemain; `get_up` juga villager | FPP + TPP | keyframe, `get_up` memakai badan penuh di villager |

### Sakit, racun, kondisi (loop yang membesar dan mengecil)

| Nama | Panjang | Dipakai | FPP/TPP | Cara |
|---|---|---|---|---|
| `fever` | 2.4 s, loop | pemain | FPP + TPP | keyframe |
| `poisoned` | 4 s, loop | pemain | FPP + TPP | keyframe |
| `dizzy` | 3.0 s, loop | pemain | FPP + TPP | keyframe |
| `sick_belly` | 3.2 s, loop | pemain | FPP + TPP | keyframe |
| `vomit` | 2 s, sekali | pemain | FPP + TPP | keyframe |
| `cough_blood` | 1.5 s, sekali | pemain | FPP + TPP | keyframe |
| `shiver_shock` | 0.6 s, loop | pemain | FPP + TPP | keyframe |
| `shiver_tired` | 2.4 s, loop | pemain | FPP + TPP | keyframe |
| `burning` | 0.8 s, loop | pemain | FPP + TPP | keyframe |
| `arm_lost` | 2.4 s, loop | pemain | FPP + TPP | keyframe |

### Makan, minum, memakai barang

| Nama | Panjang | Dipakai | FPP/TPP | Cara |
|---|---|---|---|---|
| `eat_hurt` | 1.6 s, loop | pemain | FPP + TPP | keyframe |
| `eat_one_hand` | 2.2 s, loop | pemain | FPP + TPP | keyframe |
| `eat_charcoal` | 1.6 s, loop | pemain | FPP + TPP | keyframe |
| `drink_hurt` | 1.6 s, loop | pemain | FPP + TPP | keyframe |
| `drink_one_hand` | 2.2 s, loop | pemain | FPP + TPP | keyframe |
| `drink_antidote` | 1.6 s, loop | pemain | FPP + TPP | keyframe |
| `wear_head` | 1.2 s, loop | pemain | FPP + TPP | keyframe |
| `wear_chest` | 1.6 s, loop | pemain | FPP + TPP | keyframe |
| `wear_legs` | 1.4 s, loop | pemain | FPP + TPP | keyframe |
| `wear_feet` | 1.4 s, loop | pemain | FPP + TPP | keyframe |

### Medis (kerja di `work.rs` + keyframe badan)

| Nama | Panjang | Dipakai | FPP/TPP | Cara |
|---|---|---|---|---|
| `treat_arm` | 3 s, loop | pemain | FPP + TPP | badan keyframe; tangan dan alat prosedural dari `work.rs` dengan IK dua tulang (`limbs.rs`) |
| `treat_body` | 3 s, loop | pemain | FPP + TPP | badan keyframe; tangan dan alat prosedural dari `work.rs` dengan IK dua tulang (`limbs.rs`) |
| `treat_leg` | 3 s, loop | pemain | FPP + TPP | badan keyframe; tangan dan alat prosedural dari `work.rs` dengan IK dua tulang (`limbs.rs`) |
| `treat_other` | 3 s, loop | pemain | FPP + TPP | badan keyframe; tangan dan alat prosedural dari `work.rs` dengan IK dua tulang (`limbs.rs`) |
| `saw_stand` | 4 s, loop | pemain | FPP + TPP | badan keyframe; tangan dan alat prosedural dari `work.rs` dengan IK dua tulang (`limbs.rs`) |
| `saw_kneel` | 4 s, loop | pemain | FPP + TPP | badan keyframe; tangan dan alat prosedural dari `work.rs` dengan IK dua tulang (`limbs.rs`) |
| `saw_self` | 4 s, loop | pemain | FPP + TPP | badan keyframe; tangan dan alat prosedural dari `work.rs` dengan IK dua tulang (`limbs.rs`) |
| `sew` | 1.2 s, loop | pemain | FPP + TPP | badan keyframe; tangan dan alat prosedural dari `work.rs` dengan IK dua tulang (`limbs.rs`) |
| `wash` | 0.8 s, loop | pemain | FPP + TPP | badan keyframe; tangan dan alat prosedural dari `work.rs` dengan IK dua tulang (`limbs.rs`) |
| `snap` | 1.2 s, sekali | pemain | FPP + TPP | badan keyframe; tangan dan alat prosedural dari `work.rs` dengan IK dua tulang (`limbs.rs`) |
| `cpr` | 0.55 s, loop | pemain | FPP + TPP | badan keyframe; tangan dan alat prosedural dari `work.rs` dengan IK dua tulang (`limbs.rs`) |
| `scratch` | 2.2 s, sekali | pemain | FPP + TPP | badan keyframe; tangan dan alat prosedural dari `work.rs` dengan IK dua tulang (`limbs.rs`) |
| `swat` | 1.2 s, sekali | pemain | FPP + TPP | badan keyframe; tangan dan alat prosedural dari `work.rs` dengan IK dua tulang (`limbs.rs`) |

### Membawa tubuh dan pertolongan

| Nama | Panjang | Dipakai | FPP/TPP | Cara |
|---|---|---|---|---|
| `carry_drag` | 2 s, loop | pemain | FPP + TPP | keyframe |
| `carry_shoulder` | 2.4 s, loop | pemain | FPP + TPP | keyframe |
| `carry_catch` | 1.7 s, loop | pemain | FPP + TPP | keyframe |
| `carry_swim` | 1.6 s, loop | pemain | FPP + TPP | keyframe |
| `carry_toss` | 0.7 s, sekali | pemain | FPP + TPP | keyframe |
| `crawl` | 1 s, loop | pemain | FPP + TPP | keyframe |
| `company` | 4 s, loop | pemain | FPP + TPP | keyframe |
| `kick` | 0.6 s, sekali | pemain | FPP + TPP | keyframe |
| `shove` | 0.55 s, sekali | pemain | FPP + TPP | keyframe |

### Jam tangan

| Nama | Panjang | Dipakai | FPP/TPP | Cara |
|---|---|---|---|---|
| `watch_left_look` | 2.8 s, sekali | pemain | FPP + TPP | keyframe |
| `watch_right_look` | 2.8 s, sekali | pemain | FPP + TPP | keyframe |
| `watch_left_on` | 1.6 s, sekali | pemain | FPP + TPP | keyframe |
| `watch_right_on` | 1.6 s, sekali | pemain | FPP + TPP | keyframe |
| `watch_left_off` | 1.3 s, sekali | pemain | FPP + TPP | keyframe |
| `watch_right_off` | 1.3 s, sekali | pemain | FPP + TPP | keyframe |
| `watch_left_buzz` | 1.2 s, sekali | pemain | FPP + TPP | keyframe |
| `watch_right_buzz` | 1.2 s, sekali | pemain | FPP + TPP | keyframe |

### Tidur, berbaring, hantu

| Nama | Panjang | Dipakai | FPP/TPP | Cara |
|---|---|---|---|---|
| `lie_bed` | 2.0 s, tahan di akhir | pemain | FPP + TPP | keyframe |
| `lie_floor` | 2.0 s, tahan di akhir | pemain | FPP + TPP | keyframe |
| `ghost_rise` | 2 s, sekali | pemain | FPP + TPP | keyframe |
| `ghost_float` | 4 s, loop | pemain | FPP + TPP | keyframe |
| `ghost_return` | 1.3 s, loop | pemain | FPP + TPP | keyframe |

### Cabut paksa dan zombie

| Nama | Panjang | Dipakai | FPP/TPP | Cara |
|---|---|---|---|---|
| `tear_rip` | 0.68 s, sekali | pemain | FPP + TPP | keyframe saat putus; tarikannya sendiri IK di `hold.rs` |
| `zombie_cover_face` | 1.0 s, sekali | zombie | TPP | keyframe ditambahkan di atas pose zombie (`Clutch`) |
| `zombie_grope` | 1.2 s, sekali | zombie | TPP | keyframe ditambahkan di atas pose zombie (`Clutch`) |

## Prosedural + IK di Rust

| Modul | Isi | Variasi | Dipakai | Cara |
|---|---|---|---|---|
| `lib.rs`, `mover.rs`, `pose.rs`, `spring.rs` | berdiri, napas, berat badan, langkah, kaki di tanah tidak rata, pegas di kepala dan lengan | acak per orang dan per detik | pemain, villager | prosedural, IK kaki dua tulang |
| `gait.rs`, `hobble.rs` | pincang, menyeret kaki, melompat satu kaki, kruk, merangkak dengan tangan menapak | dari kaki yang tersisa | pemain, villager | prosedural, IK kaki dan tangan |
| `crouch.rs` | mengendap, setengah jongkok bertarung, berlutut ke tiarap, berguling setelah jatuh | beberapa | pemain | prosedural, IK kaki |
| `climb.rs` | ladder (8 cara: Crossed, Careful, Eager, Tired, Sparing, Clumsy, Slide, dan biasa), tangga blok (Turns, Right, Left, Hurried, Watchful, Heavy, Spared, Stumbling), vine, scaffolding, menggantung satu tangan | tidak ada dua siklus sama | pemain, villager | prosedural, tangan dan kaki ke anak tangga |
| `slip.rs` | tergelincir dari ladder dan tangga, menggantung lalu lepas | per bentuk tubuh | semua makhluk | keputusan; pose dari `climb.rs` |
| `perch.rs` | naik tepi, menggantung di tepi, duduk | beberapa | pemain | prosedural |
| `fall.rs`, `weak.rs` | pingsan dan mati sambil berdiri sampai ragdoll mengambil alih; baru sadar, goyah, mencari dinding | beberapa | pemain, villager | prosedural lalu ragdoll |
| `strike.rs` | pukulan per senjata (10 kelas: pedang, tangan kosong, kapak, pisau, tombak, gada, pedang besar, perisai, improvisasi, busur) dan gerak: kanan, kiri, atas, tusuk, lari, lompat, rendah, cabut senjata, siku, bertahan, terpental, balas, menghindar 3 arah, angkat berat, sundulan, bidik | 4 fase per pukulan, variasi benih | pemain, villager, mob humanoid | prosedural, IK lengan ke jalur bilah |
| `hold.rs` | bidik lempar, lempar badan, cengkeram kerah, dicengkeram, kunci leher, dikunci, berlutut, diikat, mengikat, tiga eksekusi, bergulat di atas dan di bawah, lutut, sundulan, sikut, injak; **cabut paksa** (baru) | acak per detik, cabut paksa 3 cara bergantian | pemain, villager | prosedural, IK lengan; cabut paksa: kedua tangan dikunci ke bagian yang ditarik |
| `work.rs` | kerja medis per alat (cabut, suntik, infus, perban, torniket, bidai dan gips, antiseptik, jahit, masker, operasi, gergaji, pasang sendi, periksa) | fase dan gerak tangan acak | pemain | prosedural, IK tangan ke luka dan alat |

## Lainnya

- **Ragdoll XPBD** (`native/ragdoll`): semua makhluk yang jatuh, pingsan, mati, dilempar, atau dipanggul lemas.
- **Zombie** (`Clutch.java`, Java, client): mencengkeram dan menggigit dengan lengan dan kepala diarahkan ke leher korban (juga orang tidur), korban meronta; bangun dari berbaring. Prosedural sederhana di Java, belum di Rust.
- **Villager** (`Folk.java`): model manusia dengan gerak dari sistem yang sama dengan pemain.
- **Senter UV** (`Limbs.java`): lengan lurus mengikuti arah pandang. Prosedural sederhana di Java.
- **Cabut paksa, regangan** (`Limbs.java`): anggota yang ditarik bergeser keluar dan bergetar sesuai seberapa jauh robek.
- **Zombie dimakan** (`Feast.java`): zombie berlutut di atas tubuh yang di tanah. Pose vanilla jongkok.

## Cabut paksa dengan IK (pertama dari aturan IK penuh)

- Penarik: kedua tangan dikunci ke bagian yang ditarik (lengan, kaki, atau kepala korban), yang bergeser keluar makin jauh sesuai robekan, lalu lengan disusun IK. Tiap tarikan mengambil pegangan, menarik dengan condong ke belakang dan turun, lalu melepas tegangan. Tiga cara bergantian: lurus, puntir badan, dan kaki ditahankan ke badan korban. Untuk kaki korban, penarik membungkuk rendah.
- Korban: lengan yang ditarik terulur lurus ke arah penarik, tangan lainnya mendorong dan mencakar; kaki yang ditarik terangkat; kepala tertarik dengan kedua tangan korban naik ke tangan penarik. Punggung melengkung dan badan menyentak melawan.
- Tarikan berjalan sendiri tiap 0,7 detik selama cabut berlangsung, dan saat berhenti tangan melepas pelan dalam 6 tick, tanpa lompatan (tes `every_pull_moves_without_a_jump` di `hold.rs`).
- Tiga animasi keyframe tarik dan satu keyframe meronta yang sempat dibuat sudah dihapus karena diganti IK ini. `tear_rip` tetap untuk saat putus.
- Belum: anggota korban ditarik lewat ragdoll XPBD (sekarang lewat IK korban dan regangan model), kaki penarik yang mencari pijakan di blok, dan full-body IK.

## Senjata dua tangan dengan IK (2376, kedua dari aturan IK penuh)

- Kapak, palu atau pedang besar, dan tombak (trident) dipegang dua tangan. Tangan kedua dikunci ke gagang lewat IK di `strike.rs` pada setiap bingkai, bukan hanya di keyframe. Pegangannya di depan tangan pertama untuk tombak, dan di bawahnya untuk kapak dan palu.
- Kalau kedua tangan tidak sampai, kedua tangan digeser bersama sepanjang gagang sampai dua lengan sama-sama sampai. Telapak tangan, bukan ujung lengan, yang menempel ke gagang.
- Berlaku di semua serangan, kuda-kuda, balas serangan, dan menghindar. Tidak berlaku saat terpental dari tangkisan, menarik senjata yang tertancap, menyiku, menyundul, dan mencabut senjata.
- Membawa senjata saat tidak bertarung (`carry`): 10 cara untuk kapak dan palu, dan 10 cara untuk tombak. Lima di antaranya juga dipakai saat berjalan. Ganti cara tiap 12 detik dengan perpindahan halus 1,5 detik. Ada napas, goyang badan, ayunan langkah saat berjalan, dan sesekali tangan kedua melonggar lalu memegang lagi. Kaki tetap jalan seperti biasa.
- Satu tangan saja kalau tangan kiri memegang barang, lengan kiri hilang, sedang memakai barang, tidur, berenang, naik kendaraan, memanjat, terbang, atau roboh.
- Tes: `both_hands_stay_on_the_haft_through_every_move_and_carry` (telapak kurang dari 1 px dari garis gagang) dan `a_carry_changes_now_and_then_and_never_jumps` (kurang dari 1,5 px per tick, minimal 10 cara).
- Belum: senjata api (belum ada di mod), pistol dua tangan saat membidik, jari putus yang melemahkan pegangan, dan pegangan goyang karena cedera.

## Animasi dasar pemain, kelompok 1: jalan, lari, berhenti (2441, 2442, 2443, 2450)

- **Berhenti dari lari (2441):** saat kecepatan lari turun mendadak, kaki berhenti dulu. Badan terlempar condong ke depan, lengan terayun ke depan, dan lutut menekuk, lalu badan tegak lagi lewat pegas. Saat melambat, badan tidak lagi ditarik ke belakang. Tes `stopping_from_a_run_throws_the_trunk_forward_and_back_upright`.
- **Selip saat mengerem (2443):** di es (dari gesekan blok), salju dan lumpur, kaki depan terlempar lurus ke depan di atas tanah yang licin. Lutut kaki lain menekuk menahan berat, badan condong ke belakang, dan kedua lengan keluar untuk menjaga keseimbangan, sekitar setengah detik. Tes `on_ice_the_feet_skid_and_the_trunk_leans_back`.
- **Lereng (2442):** foot IK saat berdiri sudah ada sejak tahap sebelumnya. Tiap kaki mencari tanah di bawahnya, dan lutut di sisi yang lebih rendah menekuk lebih dalam. Saat berjalan, kaki belum menapak ke ketinggian blok.
- **Umur (2450):** villager tua (berambut abu-abu) berjalan bungkuk, langkahnya lebih pendek, dan ayunan lengannya lebih kecil. Tes `the_old_stoop`. Anak dan badan gemuk belum, karena mod belum menyimpan data bentuk badan.

## Animasi dasar pemain, kelompok 2: lompat, jatuh, jongkok

- **Lompat sambil lari:** kaki terbelah di udara. Kaki yang tadinya di depan memimpin dengan paha ke depan dan lutut menekuk, kaki yang menolak tertinggal di belakang. Lompat di tempat tetap menekuk kedua lutut sama rata. Tes `a_running_jump_splits_the_legs_and_a_standing_one_does_not`.
- **Jatuh jauh:** kalau jatuh lebih cepat dari sekitar 0,55 blok per tick, lengan berputar dan kaki menendang-nendang mencari keseimbangan, lalu berhenti saat mendarat. Lompatan kecil tidak memicu ini. Tes `a_long_fall_wheels_the_arms`.
- **Mendarat:** lutut menekuk sesuai tinggi jatuh, jatuh keras sampai jongkok penuh dan terhuyung ke samping, dan berguling kalau mendarat sambil lari. Semua ini sudah ada dari tahap sebelumnya.
- **Jongkok dan mengendap:** sudah memakai IK dua tulang. Kaki tetap di tanah, termasuk di blok yang lebih rendah (`crouch.rs`).

## Animasi dasar pemain, kelompok 3: renang dan terbang (`swim.rs`, `SwimView`)

- **Mengapung di air dalam:** tangan menyapu keluar dan masuk di bawah permukaan, kaki mengayuh bergantian, dan kepala terangkat. Iramanya lebih cepat saat kehabisan napas. Berlaku untuk semua humanoid, termasuk villager.
- **Berenang (gaya bebas):** saat pose renang Minecraft, tiap lengan menjulur ke depan, menarik ke pinggul, lalu kembali di atas air dengan siku tinggi, bergantian. Kaki menendang tiga kali per kayuhan, dan kepala menoleh ke atas untuk mengambil napas tiap dua kayuhan. Makin cepat berenang, makin cepat kayuhannya.
- **Elytra:** lengan ke belakang dan sedikit terbuka seperti sayap, lalu makin rapat saat menukik. Kaki rapat dan sedikit bergetar kena angin.
- **Terbang kreatif:** saat melayang, kaki menggantung longgar dan bergoyang. Saat bergerak, kaki dan lengan tertarik ke belakang.
- Perpindahan antar-mode dan keluar-masuk mode dalam 6 tick, tanpa lompatan. Tiap badan punya irama sendiri. Tes di `swim.rs`.
- Ini animasi prosedural (ritme sendi), bukan IK. Tangan belum mengunci ke permukaan air.

## Animasi dasar pemain, kelompok 4: memukul, menambang, menaruh blok (`tool.rs`, `ToolView`)

- **Memukul makhluk atau udara** dengan tangan kosong, pedang, kapak atau pisau sudah memakai `strike.rs` (pukulan prosedural 4 fase dengan IK lengan ke jalur bilah dan seluruh badan).
- **Menambang dengan beliung, kapak atau tangan:** tangan naik ke atas dan ke belakang bahu, lalu dipukulkan keras ke titik blok yang sedang dilihat lewat IK dua tulang, lalu kembali. Blok tinggi, rendah, dekat atau jauh semuanya kena di titiknya. Kalau terlalu jauh, lengan lurus ke arahnya.
- **Menggali dengan sekop:** tangan rendah ke depan, didorong masuk ke tanah, lalu diangkat ke arah badan.
- **Menaruh blok:** tangan terulur ke tempat blok diletakkan, lalu kembali.
- Masuk dan keluar halus dari pose sebelumnya. Untuk pemain sendiri, titiknya adalah blok yang dilihat. Untuk orang lain, titiknya 2,5 blok di depan mata. Tes `tool.rs`: tangan mendarat kurang dari 0,6 px dari titik, dan tidak ada lompatan lebih dari 2,5 px antar-langkah.
- Belum: badan ikut membungkuk ke blok rendah, dan tangan kedua ikut memegang beliung.

## Animasi dasar pemain, kelompok 5: busur, tameng, makan, tidur, duduk

- **Busur (IK):** lengan busur lurus ke arah pandangan, termasuk saat mendongak atau menunduk. Tangan tali bergerak dari busur ke pipi selama satu detik tarikan. Tarikan penuh yang ditahan lebih dari 2 detik makin bergetar. Tes `the_string_comes_back_to_the_cheek_and_a_long_draw_trembles`. Busur saat tiarap tetap memakai pose tiarap yang sudah ada.
- **Tameng (IK):** tameng naik ke depan dada dan wajah dalam 4 tick, ikut naik atau turun dengan pandangan, dan tangan lain siap di samping.
- **Makan dan minum (IK, 2 Januari 2027):** tangan yang memegang makanan naik ke mulut dalam 5 tick lewat IK dua tulang, dan mulutnya ikut miring dengan kepala saat mendongak atau menunduk. Tiap 4 tick tangan mendekat untuk menggigit lalu mundur sedikit; minum ditahan di bibir dengan goyang kecil. Tangan lain tidak diubah. Orang yang terluka tetap memakai keyframe `eat_hurt`, `eat_one_hand`, dan sejenisnya. Tes `food_goes_to_the_mouth_and_follows_the_head`.
- **Tidur (2 Januari 2027, `SleepView`):** tidur di kasur tidak lagi kaku: kepala miring ke satu sisi, satu tangan di perut naik turun ikut napas, tangan lain di samping, satu lutut sedikit menekuk. Sisinya tetap sama tiap malam untuk orang yang sama. Orang terluka tetap memakai `lie_bed`.
- **Duduk:** sudah prosedural dari Rust (`perch.rs`, `PerchView`), dengan tangan ditaruh di tepi lewat hitungan posisi. Belum IK penuh untuk kaki yang menapak.
- **Isi ulang crossbow (IK, 2 Januari 2027):** crossbow diturunkan ke depan dengan moncong ke bawah, tangan lain menarik tali dari crossbow ke dada sepanjang waktu isi, makin lambat di akhir. Saat berdiri diam, kaki di sisi tangan pemegang maju dan menekuk seperti menginjak sanggurdi. Tes `a_crossbow_is_spanned_with_the_string_pulled_up_to_the_chest`. Badan belum ikut membungkuk.

## Mengambil barang dari tanah (`pick.rs`, `PickView`)

- Badan penuh dengan IK: pinggul turun dan mundur, lutut menekuk dengan kedua telapak kaki tetap di tanah, dan kaki di sisi tangan yang mengambil maju setengah langkah.
- Punggung membungkuk secukupnya saja. Dalamnya jongkok dan bungkuk dipilih supaya bahu cukup dekat dengan barangnya.
- Tangan dibawa ke barang lewat dua tulang lengan, ditahan sebentar, lalu dibawa ke pinggul dan kembali. Tangan lain bertumpu di lutut, dan kepala melihat ke barang.
- Lamanya 14 tick. Tes di `pick.rs` memeriksa kaki tetap di tanah, tangan sampai ke barang, dan tidak ada lompatan. Lihat `ambil-barang.md`.

## Urutan rombak berikutnya (dari aturan IK penuh)

1. Senjata dua tangan: tangan kedua dikunci ke gagang (2376). Selesai, lihat di atas.
2. Memanjat tangga: tangan dan kaki sudah ke anak tangga, tinggal full-body.
3. Membuka pintu: tangan ke gagang.
4. Reaksi kena serangan: dari keyframe ke dorongan fisik (active ragdoll).
