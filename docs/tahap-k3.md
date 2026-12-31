# Tahap K3: AI mob di Rust (irisan 1: dasar dan zombie; irisan 2: skeleton, creeper, spider)

**Irisan 1.** Keluarga zombie yang berjalan di darat (zombie, husk, zombie villager) sekarang dijalankan seluruhnya oleh Rust. Goal dan target goal vanilla mereka dicabut, termasuk yang ditambahkan mod lain; semuanya dikembalikan kalau jenis itu dipindah ke vanilla. Zombified piglin masih vanilla.

## Irisan 2: skeleton, creeper, spider

Skeleton, stray, bogged, wither skeleton, creeper, spider, dan cave spider sekarang juga dijalankan Rust. Keputusan bertarung ada di `native/mind/src/tactics.rs` (satu panggilan `aiTactics` per tick, sebelum `aiTick`); apa yang harus diingat mob disimpan Java dan dikirim balik, jadi Rust tidak menyimpan apa-apa. Java hanya mengumpulkan (garis pandang, teman di garis tembak, serigala/kucing, terbakar) dan menjalankan (strafe, tarik busur, tembak, swell, lompat). Pemilihan target masih di `RustAi.java` seperti zombie.

- **Pemanah:** mundur kalau target lebih dekat dari 6 blok, hanya ke tempat yang aman (bukan jurang, lava, api); menyamping pada 6 sampai 15 blok; sesudah menembak mencari tempat tersembunyi dalam 5 blok lalu keluar lagi; menahan tembakan kalau tidak terlihat atau ada teman di garis; tarik 20 tick, jeda 40 (sulit 20; bogged 70 atau 50); lengan terluka parah tidak bisa menarik; tanpa busur bertarung dekat (goal cerdik dari `Clever` tetap dipakai); terbakar matahari mencari teduh; menjauhi serigala.
- **Creeper:** kalau target menghadapnya, memutar ke samping atau belakang (perlu ruang; di lorong sempit ia lurus saja); lebih pelan kalau dekat dan tidak terlihat; swell dengan aturan vanilla (3 blok, garis pandang, batal di 7 blok); menjauhi kucing dan ocelot. Creeper bermuatan tidak diubah.
- **Spider:** netral di tempat terang seperti vanilla; memanjat tembok (sel di samping blok penuh, hanya naik-turun, tidak menyamping di udara); melompat dari 2 sampai 4 blok atau dari atas; kalau target tidak menghadapnya, naik ke tempat tinggi di dekatnya.
- **Lebar badan:** A* sekarang memakai lebar. Spider (1,4) butuh celah 2 blok; cave spider (0,7) lewat celah 1 blok. Pada badan 0,625 sampai 1 di dekat pintu terbuka, ia bergeser sedikit ke kiri dan kanan bergantian.
- **Sakelar:** jenis baru ada di daftar kedua, `rustAiMoreKinds`, bawaan menyala untuk ketujuhnya (semua tesnya lulus). Dunia lama yang confignya sudah punya `rustAiKinds` tetap mendapat daftar kedua dengan nilai bawaan; `/bodysim ai <mob> vanilla` menghapus dari keduanya.
- **Waktu tick** (campuran: separuh husk, sisanya skeleton berbusur, creeper, spider; sekali jalan, rata-rata dan terburuk ms):

| Mob | Vanilla | Rust | `RustAi.tick` |
|---|---|---|---|
| 100 | 2,6 (13,7) | 3,6 (11,7) | 0,75 (1,6) |
| 300 | 6,5 (23,2) | 5,1 (13,9) | 0,72 (1,8) |
| 500 | 12,1 (275) | 9,0 (18,3) | 2,7 (6,3) |

- **Masih lemah:** pada 100 mob campur Rust lebih lambat dari vanilla pada jalan yang satu itu; penyergapan spider sederhana dan belum punya tes game; skeleton tidak menghindari jalan yang kena matahari (hanya kabur sesudah terbakar); berlindung hanya dicari sesudah menembak; creeper di ruang sempit datang dari depan.

## Irisan 5: evoker, ravager, shulker, zoglin, hoglin, piglin brute

Keenamnya sekarang dijalankan Rust dan **menyala sebagai bawaan**.

- **Evoker:** menjauhi pemain yang lebih dekat dari 8 blok, diam selama merapal. Mantra (taring, memanggil vex, wololo) memakai goal mantra milik game sebagai "tangan": syarat, jeda, suara, dan partikelnya persis vanilla; jalan dan pemilihan target dari mod ini.
- **Ravager:** mengejar dan menyeruduk lewat Rust; kalau ada daun di antara dia dan target (dan `mobGriefing` menyala) ia menerobos lurus, daun hancur oleh kode entitinya. Pingsan sesaat dan raungan tetap milik entitinya. Selama ditunggangi mob, ia dikembalikan ke AI game, karena penunggang mengendalikannya lewat goal game.
- **Shulker:** tidak pernah berjalan. Buka-tutup dan peluru memakai goal game sebagai tangan; teleport dan armor tetap dari entitinya.
- **Zoglin, hoglin, brute (mob "brain"):** sensor dan ingatan brain tetap jalan, tetapi semua behavior-nya dibekukan (`mixin/BrainMixin`), jadi tidak ada dua AI. Keputusannya di `RustAiBrutes.java` dari ingatan itu. Hoglin: takut jamur warped/portal/respawn anchor, kawin, anak mengikuti induk, menjaga jarak dari piglin, kabur kalau kalah jumlah; zombifikasi tidak tersentuh. Brute: musuh yang membuatnya marah, pemain dalam 12 blok, lalu wither; berkeliling di rumah; membuka pintu kayu. Tidak ada barter.
- **Sakelar:** sama seperti jenis lain. Pindah ke vanilla cukup melepas pembekuan brain; targetnya tetap.
- **Raid dan patroli:** evoker dan ravager yang ikut raid atau patroli tetap vanilla.
- **Perbaikan yang ketahuan lewat tes:** drowned sekarang mau terjun ke air yang dalam dari tepi (dulu jalur menolaknya).

**Waktu itu tetap vanilla:** breeze dan warden (lihat Irisan 7).

**Masih lemah:** brute tidak menutup lagi pintu yang dibukanya; hoglin dan zoglin tidak punya gerakan menoleh iseng; keputusan ketiga mob brain ada di Java, belum di Rust; ingatan target brute dan hoglin dibaca seperti vanilla tetapi batas "tidak bisa dijangkau" (`CANT_REACH_WALK_TARGET_SINCE`) tidak dihitung.

**Tes tambahan irisan 4:** drowned menuju air siang hari dan naik malam hari, kucing menahan phantom, vex mengambil target pemiliknya, silverfish masuk batu.

## Irisan 6: hewan ternak (tingkat port)

Sapi, mooshroom, babi, domba, dan ayam bisa dijalankan Rust, tetapi **bawaannya vanilla**: pada uji waktu Rust tidak lebih ringan. Nyalakan per jenis dengan `/bodysim ai <mob> rust` atau config `rustAiFarmKinds`.

- **Sama seperti vanilla:** mengambang, panik (ke air kalau terbakar), kawin, tergoda makanan (babi juga wortel pancing; 5 detik tidak tergoda lagi sesudah makanan disimpan), anak mengikuti induk, domba makan rumput, jalan santai yang menghindari air, menoleh ke pemain dan ke sekitar. Bertelur, melayang, menunggang babi, petir pada mooshroom tetap milik entitinya (tidak diubah dan tidak dites khusus).
- **Tempat:** keputusan di `RustAiFarm.java`, jalur dan langkah di Rust. Mengambang, makan rumput, dan menoleh memakai goal milik game sebagai "tangan". Hewan yang diam tidak dikirim ke Rust; yang jauh dari pemain memutuskan lebih jarang dengan peluang yang disesuaikan.
- **Tetap vanilla:** hewan yang diberi goal oleh mod lain (dari awal atau belakangan), ayam yang ditunggangi (chicken jockey), dan semua hewan lain (kelinci dan beruang kutub belum dikerjakan).
- **Waktu tick** (hewan diam dan jalan santai, tiga kali jalan, rata-rata ms per tick):

| Hewan | Vanilla | Rust |
|---|---|---|
| 100 | 1,2 sampai 1,5 | 1,6 sampai 1,8 |
| 300 | 3,6 sampai 4,0 | 4,1 sampai 4,3 |
| 500 | 6,4 sampai 7,3 | 6,9 sampai 7,8 |

  Sebabnya: AI vanilla untuk hewan diam sudah sangat murah. Sebagian besar waktu `RustAi.tick` habis di `aiTick` saat ada yang berjalan; server tes tick tanpa jeda, jadi kemungkinan besar itu menunggu thread pencari jalan. Di game sungguhan bisa lebih ringan, tetapi belum terukur.
- **Perbaikan yang ketahuan lewat tes:** badan selebar 0,625 sampai 1 (sapi, domba, babi) tidak lagi nyangkut di gerbang pagar terbuka atau memotong sudut ke api; target yang dipasang dari luar saat tidak terlihat (pemilik vex, perintah) tidak lagi langsung dibuang; vex yang serangannya berhenti tanpa kena tidak lagi menggantung di atas lawan.

## Irisan 7: warden dan breeze, dua bug

Warden dan breeze sekarang dijalankan Rust dan **menyala sebagai bawaan**.

- **Cara kerja** (`RustAiHands.java`, `mixin/BrainMixin`): indra, ingatan, dan pergantian aktivitas brain tetap milik game. Pose dan serangan berwaktu memakai objek behavior milik brain mob itu sendiri sebagai "tangan" (keluar tanah, masuk tanah, turun dari tunggangan, raungan, mengendus, sonic boom, berenang, menoleh; breeze: tembak, tembak saat terjebak, lompat jauh, pilih titik meluncur), jadi waktunya persis dan pindah AI tidak memutus apa pun. Pukulan warden memakai `MeleeAttack` milik game.
- **Ditulis ulang di sisi mod:** memilih lawan yang diraung atau diserang, melepas lawan, kapan mengendus, ke mana berjalan (santai, memeriksa suara, mengejar), batas lama berjalan, dan pose meluncur breeze. Jalur dan langkahnya Rust.
- **Tetap dari entitinya:** tingkat marah, getaran, detak jantung, sulur, kegelapan, animasi, dan breeze memantulkan panah.
- **Beda dari vanilla:** warden tidak mulai berjalan atau mengendus selagi baru dipanggil, supaya selalu jadi keluar tanah. Jalur Rust tidak lewat lava, padahal warden vanilla tahan.
- **Masih lemah:** breeze di Rust lebih jarang meluncur (sekitar 19 lawan 29 kali per 70 detik); jumlah tembakan dan lompatannya sama.
- **Sakelar:** `/bodysim ai warden|breeze rust|vanilla`, atau `rustAiVanillaKinds`.
- **Bug hoglin (diperbaiki):** waktu mundur, hoglin tetap memakai tujuan jalan lama yang melewati piglin, lalu terpojok di belakang mereka. Vanilla menghapus tujuan lama saat mulai mundur. Sekarang tujuan yang mendekati ancaman dibuang, dan mencari tempat baru dicoba sepuluh kali.
- **Ketahuan lewat film (diperbaiki):** warden dan breeze sempat ikut taktik bertarung dengan nomor laba-laba, sehingga warden melompati mangsanya.
- **Bug sapi (belum terbukti, tidak diubah):** sapi berhenti sekitar 1,5 blok sebelum tujuan tidak terulang dalam kira-kira 2.500 kali coba di lintasan kampung, termasuk posisi awal acak dan parit air.

## Pembagian kerja

| Bagian | Tempat |
|---|---|
| Kelas blok per section, A* | `native/mind/src/nav.rs` |
| Kapan mencari jalur, arah langkah, pintu, memberi jalan | `native/mind/src/drive.rs` |
| Pilihan perhatian (lihat, dengar, cium, gerombolan) | `native/mind/src/zombie.rs` (tahap 5, tidak berubah) |
| Mencabut goal, mengirim section dan posisi, menjalankan hasil, serangan, pintu, telur penyu | `RustAi.java` |
| Perubahan blok | `mixin/BlockChangeMixin.java` |

## Dunia yang dikenal Rust

- Satu byte per blok: jenis (4 bit) dan tinggi tabrakan dalam seperdelapan blok (4 bit). Jenisnya: kosong, padat, pagar/tembok/gerbang tertutup (1,5), pintu kayu tertutup, pintu besi, pintu/gerbang/trapdoor terbuka, bisa dipanjat, air, lava, berbahaya (api, magma, kaktus, semak berry, campfire, powder snow), anak tangga.
- Diambil dari tipe jalur game, tag, keadaan blok, dan bentuk tabrakan, jadi blok mod lain ikut.
- Section dikirim saat pertama dibutuhkan, paling banyak 48 per tick. Paling banyak 4096 section (16 MB), yang paling lama tidak dipakai dibuang. Chunk yang dilepas ikut dibuang. Setiap perubahan blok di section yang sudah dikirim langsung diteruskan. Yang belum dikirim dianggap tertutup.

## Jalur

- A* 3D: langkah naik 0,6, lompat 1,25, jatuh aman 3 blok, tidak memotong sudut, tidak menyerong di tepi.
- Yang tidak bisa berenang hanya masuk air dalam untuk keluar darinya. Lava dan blok berbahaya terlarang; di sebelahnya mahal.
- Paling banyak 1500 simpul per pencarian dan 18000 per tick. Sisanya menunggu; mob diurutkan dari yang terdekat ke pemain.
- Pencarian jalan di thread pekerja (`pace`), hasilnya diambil pada panggilan berikutnya sesuai urutan minta.
- Jalur dicari ulang kalau blok di jalurnya berubah, tujuan bergeser cukup jauh, atau 40 tick tanpa kemajuan.
- Kalau tujuan tidak terjangkau, mob berjalan ke titik terdekat lalu berhenti.

## Perilaku

- Pemain (yang terlihat) didahulukan, lalu villager, golem, dan anak penyu. Yang memukul dikejar, dan zombie menganggur di sekitarnya ikut.
- Sesudah 100 tick tidak terlihat, ia menuju tempat terakhir.
- Serangan lewat `doHurtTarget`, jadi ayunan tahap 7 tetap berlaku.
- Pintu kayu didobrak hanya di kesulitan sulit, oleh yang bisa mendobrak, dengan `mobGriefing` menyala, selama 240 tick.
- Yang tumbang, pingsan, dipegang, diikat, atau menyerah tidak digerakkan.
- Menganggur: sesekali jalan acak; mencari telur penyu dalam 6 blok.
- Bakar matahari, tenggelam jadi drowned, bala bantuan, pincang, dan merangkak tetap milik kode yang sudah ada.

## Illager, witch, enderman, golem besi

- **Pillager:** menjaga jarak, mundur kalau lawan dekat, memutar crossbow sambil mencari perlindungan, menahan tembakan kalau ada teman di garis tembak, bergeser menjauh dari teman di sebelahnya. **Vindicator:** menyerbu; kalau depan lawan sudah diisi teman, datang dari samping.
- **Raid, patroli, Johnny:** tetap memakai goal game. Selama raider punya raid aktif, sedang patroli, atau merayakan, goal aslinya dipasang lagi; sesudah itu kembali ke Rust. Jadi jalan ke desa, pemimpin patroli, panji, perayaan, membuka dan mendobrak pintu, dan witch menolong raider persis vanilla (tanpa formasi Rust).
- **Witch:** pilihan ramuan minum ada di kelas entitinya (tidak berubah), lemparan lewat `performRangedAttack`, jeda 60 tick, jarak 6 sampai 9, berlindung selagi minum atau menunggu.
- **Enderman:** netral; marah karena ditatap (5 tick) atau dipukul; teleport saat ditatap dari dekat atau tertinggal jauh seperti vanilla, sisanya (kena air, hujan, proyektil, siang) ada di entitinya. Jalurnya menghindari air dangkal juga. Mengambil dan menaruh blok dengan peluang dan aturan `mobGriefing` yang sama.
- **Golem besi:** menyerang monster selain creeper, membela villager yang membenci seorang pemain (hanya golem desa), tidak menyerang pembuatnya, kembali ke desa dan berkeliling di dekat warga, menawarkan bunga. Lebar 2 sel, tinggi 2,7 di A*.

## Irisan 4: drowned, yang terbang, slime, silverfish

Drowned, phantom, blaze, ghast, vex, slime, magma cube, silverfish, dan endermite sekarang dijalankan Rust dan **menyala sebagai bawaan** (semua tesnya lulus). Keputusannya di `tactics.rs`, tangannya di `RustAiMore.java`.

- **Jalur 3D** (`nav.rs`): yang terbang lewat sel udara mana pun yang muat badannya; drowned berjalan di darat dan berenang ke segala arah di air. Anggaran simpul sama.
- **Drowned:** siang hanya mengincar yang di air; menganggur menuju air (siang) atau tepi dan permukaan (malam). Pembawa trisula melempar dan menjaga jarak. Dorongan renangnya ditiru sendiri, karena move control game hanya berenang di jalur navigasinya.
- **Phantom:** berputar di atas jangkar, menukik berkala, batal kalau kena, menabrak, atau ada kucing. Aturan insomnia tidak disentuh.
- **Blaze:** tiga bola api per giliran, mundur kalau dekat. **Ghast:** melayang acak, teriak lalu menembak seperti hitungan game. **Vex:** ikut sasaran pemiliknya, menembus tembok tanpa jalur.
- **Slime dan magma cube:** arah lompatan dari jalur; lompatan dan damage tetap milik entitinya.
- **Silverfish:** memanggil yang bersembunyi sesudah dipukul, masuk ke batu kalau menganggur (sedetik sesudah diambil alih).
- Mob yang badannya lebih dari 8 blok (skala besar) tetap vanilla, supaya Rust tidak menolak seluruh kumpulan.

**Waktu tick 100 mob campur.** Dulu tercatat Rust lebih lambat dari vanilla. Itu salah ukur: ukuran itu selalu berjalan pertama, saat Java belum panas. Dengan urutan lain (tiga kali jalan): Rust 2,3-2,9 ms, vanilla 2,8-2,9 ms. Pada 300: 4,9-5,2 lawan 6,6-6,9. Pada 500: 9,1-9,2 lawan 10,4-11,5. Ukuran yang berjalan pertama jangan dipercaya.

**Masih lemah:** blaze tidak terbang di jalur 3D (ia berjalan dan naik seperti vanilla); vex dan phantom tanpa jalur.

## Jarak dan anggaran

Setiap tick dalam 32 blok dari pemain, setiap 3 tick sampai 64, setiap 20 tick di luar itu. Kalau anggaran `MIND` terlampaui, yang jauh dijarangkan dulu.

## Sakelar

- Config `rustAi` (semua) dan `rustAiVanillaKinds` (jenis yang dibiarkan vanilla; bawaan kosong, jadi jenis baru otomatis ikut). Daftar lama `rustAiKinds`/`rustAiMoreKinds` hanya dibaca saat server mulai: jenis yang dulu dihapus dari sana dipindah ke daftar baru.
- `/bodysim ai <mob> rust|vanilla`: pindah saat itu juga, target, posisi, dan luka tetap.
- `/bodysim ai debug`: percikan di sepanjang jalur dan satu baris di atas hotbar tentang mob yang dipandang (tujuan, keadaan, panjang jalur, simpul, waktu).
- Kalau Rust gagal untuk satu mob, ia pindah ke vanilla dengan satu baris log. `rustAi` juga butuh `zombieAi` menyala.
- `rustPaths` hanya berarti untuk zombie yang masih vanilla.

## Tes

- Rust: kelas blok dan jalur (`nav.rs`), mengikuti jalur, blok diubah, masukan ngawur (`drive.rs`), pemilih (`zombie.rs`).
- Game (`AiTests.java`): semua lintasan tes jalur ditambah kolam dalam, jurang, tangga, sudut tembok, dan kampung; lorong pintu besi dan pintu tertutup, kandang pagar, jurang, parit air dan lava yang harus berhenti; kelas blok; blok dipasang di jalur; sakelar; pintu didobrak di kesulitan sulit; tidak ada goal vanilla.
- Pembanding vanilla untuk lintasan baru tidak wajib lulus.

## Waktu tick

Server tes, 12 CPU logis, arena 64 x 64 dengan tembok, husk mengejar 8 villager, semua dengan detail penuh, 200 tick sesudah 100 tick pemanasan. Dua kali jalan, rata-rata dan terburuk dalam ms untuk satu tick server utuh.

| Husk | Vanilla | Rust | `RustAi.tick` |
|---|---|---|---|
| 100 | 4,2 sampai 4,4 (terburuk 11 sampai 18) | 1,8 sampai 2,1 (5 sampai 7) | 0,6 sampai 0,7 (3 sampai 5) |
| 300 | 6,9 sampai 7,2 (15 sampai 19) | 5,0 sampai 5,1 (10 sampai 13) | 1,1 sampai 1,2 (3) |
| 500 | 10,0 sampai 10,7 (18 sampai 23) | 7,7 sampai 8,0 (15 sampai 18) | 1,8 (2 sampai 3) |

Dijalankan dengan `RHC_AI_BENCH=1`. Server tes tick tanpa jeda, jadi waktu menunggu pekerja ikut terhitung.

## Yang belum ada

- Jalur kasar antar chunk. Tujuan jauh dicapai sepotong demi sepotong, dan labirin besar bisa membuat mob berhenti di jalan buntu.
- Mendatangi desa (`MoveThroughVillage`), menoleh ke pemain saat menganggur, memperingatkan lewat `HurtByTarget` persis seperti vanilla.
- Membuka pintu dengan tangan.
- Penunggang dan tunggangan (tetap vanilla).
- Bentuk blok yang berbeda menurut posisi dipakai satu kelas per keadaan.
- Tes dua klien dan dunia dengan mod worldgen.
- Persepsi, ingatan, dan perencana yang lebih dalam dari permintaan: irisan ini memakai pemilih tahap 5.

## Jenis berikutnya

Tingkat penuh lainnya, lalu sisa tingkat port (kelinci, beruang kutub, hewan lain).
