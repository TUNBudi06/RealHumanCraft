# Tahap K3: AI mob di Rust (irisan 1: dasar dan zombie; irisan 2: skeleton, creeper, spider)

**Irisan 1.** Keluarga zombie yang berjalan di darat (zombie, husk, zombie villager) sekarang dijalankan seluruhnya oleh Rust. Goal dan target goal vanilla mereka dicabut, termasuk yang ditambahkan mod lain; semuanya dikembalikan kalau jenis itu dipindah ke vanilla. Zombified piglin menyusul di irisan 8.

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

Sapi, mooshroom, babi, domba, dan ayam dijalankan Rust. Waktu itu bawaannya vanilla karena tidak lebih ringan; sejak irisan 8 **menyala sebagai bawaan**.

- **Sama seperti vanilla:** mengambang, panik (ke air kalau terbakar), kawin, tergoda makanan (babi juga wortel pancing; 5 detik tidak tergoda lagi sesudah makanan disimpan), anak mengikuti induk, domba makan rumput, jalan santai yang menghindari air, menoleh ke pemain dan ke sekitar. Bertelur, melayang, menunggang babi, petir pada mooshroom tetap milik entitinya (tidak diubah dan tidak dites khusus).
- **Tempat (waktu itu; sejak irisan 15 keputusan di `land.rs`):** keputusan di `RustAiFarm.java`, jalur dan langkah di Rust. Mengambang, makan rumput, dan menoleh memakai goal milik game sebagai "tangan". Hewan yang diam tidak dikirim ke Rust; yang jauh dari pemain memutuskan lebih jarang dengan peluang yang disesuaikan.
- **Tetap vanilla:** hewan yang diberi goal oleh mod lain (dari awal atau belakangan). Ayam yang ditunggangi (chicken jockey) waktu itu juga; sejak irisan 9 jalannya di Rust.
- **Waktu tick:** angka terbaru ada di irisan 8.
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
- **"Bug sapi" (terjawab, bukan bug AI):** sapi yang tampak berhenti 1,4-1,5 blok sebelum tujuan ternyata masih berjalan lurus ke sana ketika batas 300 tick tes habis. Lintasan terpanjang butuh 231 tick tanpa beban; di bawah beban jawaban jalur datang terlambat, karena server tes tick tanpa jeda. Batas tes untuk ternak sekarang 600 tick.

## Irisan 8: piglin, zombified piglin, golem salju, beruang kutub, hewan ber-brain; semua bawaan Rust

Keputusan 1 Januari 2027: setiap jenis yang sudah dipindah **menyala sebagai bawaan**, lebih ringan atau tidak. Vanilla hanya pilihan per jenis (`rustAiVanillaKinds`, `/bodysim ai <mob> vanilla`) (sejak irisan 12 tidak ada lagi yang pindah sendiri). `rustAiFarmKinds` tidak dipakai lagi.

"Di Rust" di sini tidak selalu berarti keputusannya ditulis dalam bahasa Rust. Tabel kedua menulis siapa yang memutuskan.

### Semua jenis vanilla

| Keadaan | Jenis |
|---|---|
| Bawaan Rust | zombie, husk, zombie villager, drowned, skeleton, stray, bogged, wither skeleton, creeper, spider, cave spider, pillager, vindicator, evoker, ravager, vex, witch, iron golem, snow golem, enderman, endermite, silverfish, slime, magma cube, phantom, blaze, ghast, shulker, breeze, warden, zoglin, hoglin, piglin, piglin brute, zombified piglin, polar bear, sapi, mooshroom, babi, domba, ayam, kambing, unta, armadillo, sniffer, allay; sejak irisan 9 (hanya jalannya) kelinci, serigala, kucing, ocelot, rubah, beo, penyu, lebah, panda, llama, trader llama, kuda, keledai, bagal, kuda tengkorak, kuda zombie, katak, strider, chicken jockey; dan kelelawar |
| Bawaan Rust sejak irisan 10 | cod, salmon, pufferfish, tropical fish, kecebong, cumi, glow squid, lumba-lumba, guardian, elder guardian, axolotl (hanya jalannya) |
| Bawaan Rust sejak irisan 11 | wither; ender dragon (hanya rute keliling titiknya) |
| Masih vanilla, irisan lain | villager dan pedagang keliling (tahap 8) |
| Tidak dikerjakan | giant dan illusioner (tidak muncul di permainan biasa) |

Katak sempat dibatalkan di irisan 8 (move control-nya hanya bergerak selagi navigasi game berjalan); irisan 9 menyelesaikannya dengan mengganti isi navigasi itu.

Jenis bawaan Rust tetap vanilla selama: `NoAi`, menumpang sesuatu, ravager atau hoglin yang dikendalikan mob penunggang, unta yang dinaiki, raider yang sedang raid, patroli, atau Johnny, badan lebih dari 8 blok, dan hewan ternak yang diberi goal mod lain.

### Siapa yang memutuskan

Di semua jenis, jalur dan langkah dihitung Rust. Memilih target dilakukan Java (`RustAi.look`), indra brain game, atau (jenis irisan 9) goal game, tidak di Rust.

| Jenis | Keputusan selain memilih target |
|---|---|
| skeleton dan variannya, creeper, spider, cave spider, pillager, vindicator, witch, drowned, phantom, blaze, ghast, vex, evoker | taktik bertarung di Rust (`tactics.rs`); kapan menganggur dan ke mana di Java; mantra evoker memakai goal game |
| zombie, husk, zombie villager | pikiran gerombolan di Rust (`zombie.rs`); kejar dan pukul di Java |
| enderman, golem besi, silverfish, slime, magma cube, endermite, ravager, shulker | Java; buka-tutup dan peluru shulker memakai goal game |
| zoglin, hoglin, piglin brute | Java (`RustAiBrutes`), dari ingatan brain game |
| warden, breeze | Java untuk memilih lawan dan berjalan; pose dan serangan memakai behavior game |
| piglin, kambing, unta, armadillo, sniffer, allay | **behavior game** semuanya (barter, mengagumi emas, marah, berburu, kabur, joget, menunggang, menyeruduk, menggali, mengambil barang). Hanya jalan (`MoveToTargetSink`) yang diganti Rust |
| zombified piglin, golem salju, beruang kutub | Java; marah universal dan mengambang beruang memakai goal game |
| sapi, mooshroom, babi, domba, ayam | sejak irisan 15 **Rust** (`land.rs`): lihat "Irisan 15" |
| penyu, lebah, panda, katak, strider, chicken jockey | **goal dan behavior game semuanya**, termasuk memilih target. Hanya jalur dan langkah yang Rust |
| serigala, kucing, ocelot, beo | sejak irisan 13 **Rust** (`land.rs`): lihat "Irisan 13" untuk yang tetap di game dan sebabnya |
| rubah, kelinci, kuda, keledai, bagal, kuda tengkorak, kuda zombie, llama, trader llama | sejak irisan 14 **Rust** (`land.rs`): lihat "Irisan 14" |
| kelelawar | Java (`RustAiBat`): bergantung dan terbang seperti aturan vanilla |
| cod, salmon, tropical fish, pufferfish | **Rust** (`water.rs`): panik, menjauhi pemain, mengikuti ketua, berenang iseng. Pembentukan kawanan di Java (data milik ikan); pufferfish mengembang memakai goal game |
| kecebong | **Rust**: panik, tergoda slime ball, berenang. Behavior brain dibekukan |
| cumi, glow squid | **Rust**: semburan berenang dan kabur |
| lumba-lumba | **Rust**: berenang iseng, menggigit balik, menjauhi guardian. Memilih lawan, bernapas, mencari air, harta karun, Dolphin's Grace, lompat, mainan, dan ikut perahu memakai goal game |
| guardian, elder guardian | **Rust**: berkeliling dan pulang. Memilih mangsa di Java; sinar memakai goal game; Mining Fatigue tetap dari entitinya |
| axolotl | **behavior brain game semuanya** (termasuk pura-pura mati, berburu, mengikuti); hanya jalannya Rust |
| wither | **Rust** (`boss.rs`): memilih target (termasuk membalas), tembakan kepala tengah, waktu dan pilihan dua kepala samping, terbang ke target. Keliling iseng dan menoleh memakai goal game; fase isi tenaga, ledakan, merusak blok, penyembuhan, boss bar, kematian tidak disentuh |
| ender dragon | **Rust** hanya rute di antara 24 titik (`findPath`). Semua fase, memilih titik dan target, kemudi terbang, serangan, kristal, portal, telur, dan dragon fight tetap game |

### Perilaku

- **Piglin** (dewasa dan bayi): semua behavior brain dijalankan sebagai "tangan", jadi aturan dan animasinya milik game. Pintu kayu dibuka (tidak ditutup lagi). Jalan yang tidak bisa dicapai dicatat (`CANT_REACH_WALK_TARGET_SINCE`). Selama menunggang ia kembali ke AI game.
- **Zombified piglin:** netral; marah bersama, memanggil kawan, masa marah dari entitinya; marah universal; telur penyu diinjak seperti zombie.
- **Bug lama yang diperbaiki:** pikiran gerombolan zombie (`Undead`) ikut mengatur zombified piglin, sehingga ia menyerang villager dan pemain tanpa diprovokasi, juga saat AI-nya vanilla. Sekarang ia tidak diikutkan.
- **Golem salju:** melempar tiap 20 tick dalam 10 blok, diam selagi melempar, menghindari air.
- **Beruang kutub:** netral; menyerang pemain kalau ada anaknya, yang membuatnya marah, dan rubah; berdiri sebelum memukul; anak lari kalau dipukul dan mengikuti induk; yang dewasa panik kalau terbakar.
- **Ikatan:** mob yang dituntun tali dijalankan oleh game selama tali menariknya.

### Tes (`PortTests.java`)

- Rust dan vanilla: barter dua emas batangan (jumlah emas tidak pernah bertambah atau hilang lebih dari satu), piglin dengan pedang dan crossbow, piglin menjauhi api jiwa, zombified piglin marah bersama, kambing, unta, armadillo, sniffer tergoda makanan, kambing menyeruduk, allay mengambil barang.
- Rust saja: pindah AI di tengah mengagumi emas, pemain berbaju emas dibiarkan, piglin berubah di overworld, golem salju melempar, beruang berdiri lalu memukul rubah.
- **Belum dites:** piglin memungut dan memakai baju emas, marah karena emas ditambang atau peti dibuka, berburu hoglin, kabur dari zombified, merayakan dan berjoget, menunggang, bayi piglin; unta duduk, armadillo menggulung, sniffer menggali; beruang dengan anak atau melawan pemain; sistem luka, ragdoll, digendong, dan grapple khusus pada jenis baru (memakai jalur yang sama dengan jenis lama).

### Waktu tick

Satu server tes, rata-rata ms per tick, dua kali jalan sesudah jalan pertama yang dingin.

| Jenis | 100: vanilla / Rust | 300: vanilla / Rust | 500: vanilla / Rust |
|---|---|---|---|
| hewan ternak (diam, jalan santai) | 1,2-1,6 / 1,7-2,1 | 3,8-4,1 / 3,7-3,9 | 6,5-6,7 / 6,7-7,1 |
| campur (husk, skeleton, creeper, spider) | 2,4-2,9 / 2,4-2,5 | 7,1-8,2 / 5,4-6,0 | 10,0-12,8 / 8,5-8,7 |
| husk | 3,0-3,1 / 2,1 | 6,7 / 5,4-5,8 | 11,4-11,6 / 7,5-8,2 |
| beruang kutub | 2,2-2,5 / 3,7-3,8 | 5,0-5,1 / 6,0-6,8 | 7,8-8,3 / 8,5-9,2 |
| golem salju | 1,3-1,4 / 1,7-1,9 | 3,5-3,9 / 3,9-4,1 | 5,9-6,0 / 5,9-6,4 |
| piglin | 3,0-3,2 / 3,2-3,3 | 9,1-9,7 / 8,7-9,5 | 15,8-16,2 / 16,4-16,7 |
| zombified piglin | 3,4 / 1,9-2,1 | 9,0-9,3 / 4,2-4,5 | 12,1-12,7 / 5,6-5,9 |

Apa adanya:

- **Lebih lambat di Rust:** beruang kutub (di semua jumlah), hewan ternak pada 100 (sekitar 0,4 sampai 0,9 ms), golem pada 100.
- **Hewan ternak:** `RustAi.tick` hanya 0,2 ms dari selisih itu, jadi bukan menunggu thread jalur. Sebab sisanya belum ditemukan.
- **Beruang:** `RustAi.tick` 1,8 sampai 2,3 ms pada 100 dan 300 tetapi hanya 1,0 pada 500. Dugaan: badannya lebar sehingga pencarian jalan lama, dan server tes yang tick tanpa jeda menunggu pekerja saat tick-nya pendek. Belum dibuktikan dan tidak diperbaiki.
- **Piglin:** sama saja dengan vanilla, karena keputusannya tetap behavior game.
- Game sungguhan memberi jeda 50 ms antar tick; itu belum diukur.

## Irisan 9: hewan darat sisanya (hanya jalannya di Rust)

Kelinci, serigala, kucing, ocelot, rubah, beo, penyu, lebah, panda, llama, trader llama, kuda, keledai, bagal, kuda tengkorak, kuda zombie, katak, strider, kelelawar, dan chicken jockey **menyala sebagai bawaan**. Yang masih vanilla tinggal mob air, ender dragon, wither, villager, dan pedagang keliling (serta giant dan illusioner).

**Batasnya harus dibaca apa adanya:** kecuali kelelawar, untuk jenis-jenis ini Rust **tidak memutuskan apa pun**. Jinak, duduk, mengikuti dan teleport ke pemilik, meminta makan, membela, tidur, hadiah kucing, rubah menerkam, beo di bahu, bertelur, sarang lebah, dan seterusnya tetap goal atau behavior game, tanpa dicabut atau ditulis ulang. Yang diganti hanya pencarian jalan dan langkahnya.

Per jenis ("led" = hanya jalur dan langkahnya yang Rust):

| Jenis | Jalur | Keputusan, termasuk target, di game | Keputusan di Java mod |
|---|---|---|---|
| kelinci | led | semua (goal) | tidak ada |
| serigala | led | semua (goal) | tidak ada |
| kucing | led | semua (goal) | tidak ada |
| ocelot | led | semua (goal) | tidak ada |
| rubah | led | semua (goal) | tidak ada |
| beo | led | semua (goal) | tidak ada |
| penyu | led | semua (goal) | tidak ada |
| lebah | led | semua (goal) | tidak ada |
| panda | led | semua (goal) | tidak ada |
| llama | led | semua (goal) | tidak ada |
| trader llama | led | semua (goal) | tidak ada |
| kuda | led | semua (goal) | tidak ada |
| keledai | led | semua (goal) | tidak ada |
| bagal | led | semua (goal) | tidak ada |
| kuda tengkorak | led | semua (goal) | tidak ada |
| kuda zombie | led | semua (goal) | tidak ada |
| strider | led | semua (goal) | tidak ada |
| katak | led | semua (behavior brain) | tidak ada |
| chicken jockey | led | semua (goal penunggang dan ayam) | tidak ada |
| kelelawar | tidak memakai jalur | tidak ada | semua: bergantung, terbang, bangun (`RustAiBat`) |

- **Cara kerja** (`mixin/NavigationMixin`, `mixin/FlyingNavigationMixin`): jalur yang diminta goal hanya berisi tujuannya. Rust mencari jalan ke sana, dan tiap tick simpul jalur itu diganti langkah berikutnya, lalu diberikan ke move control milik mob. Bagi goal dan move control, perjalanan sedang berlangsung seperti biasa; karena itu katak, penyu, beo, dan lebah bisa.
- **Pindah AI:** tidak ada goal yang dicabut, jadi jinak, pemilik, barang di mulut, dan telur tidak tersentuh. Perjalanan yang sedang berlangsung dicari ulang oleh pencari jalan yang baru.
- **Kelelawar** tidak memakai navigasi, jadi aturannya ditulis ulang di `RustAiBat.java` (`mixin/BatMixin`).
- **Strider:** jalur Rust menganggap lava sebagai lantai untuknya.
- **Chicken jockey:** goal penunggangnya menyetir navigasi ayam seperti biasa; jalannya Rust.
- **Ditunggangi pemain:** penunggang menyetir seperti biasa; tidak ada yang berubah.
- **Batas:** jalur titipan itu selalu mengaku bisa dicapai dan hanya punya satu simpul, jadi goal atau mod lain yang memeriksa panjang jalur atau `canReach` mendapat jawaban yang berbeda dari vanilla. Kalau Rust tidak menemukan jalan, perjalanan berakhir. Mob yang dituntun tali tetap dijalankan game.

**Tes (`PortTests.java`):**

- Rust dan vanilla: berjalan memutari tembok (strider melewati lava) untuk tiap jenis; kelelawar terbang; kelinci lari dari serigala; serigala, kucing, beo jinak datang ke pemilik; serigala duduk tetap diam; serigala jauh teleport; serigala membela pemilik; serigala dijinakkan lalu meminta; beo naik ke bahu; ocelot dan rubah memburu ayam; rubah membawa barang temuan; kuda, llama, panda, penyu, katak tergoda makanan; kelinci, serigala, kucing, rubah, kuda, llama, lebah berkembang biak; lebah membawa serbuk sari pulang, mengambil nektar, menyengat saat marah; penyu bertelur di rumah; chicken jockey berjalan.
- Rust saja: pindah AI di tengah jalan.
- Susulan irisan 8: piglin memakai emas, piglin kabur dari zombified, unta duduk lalu berdiri, armadillo menggulung, beruang menjaga anaknya.
- **Belum dites:** kucing tidur di kasur dan hadiah paginya, rubah tidur (tes berburu memasang targetnya), beo berjoget, menunggang kuda atau strider oleh pemain, karavan dan ludah llama, sifat panda, lidah dan telur katak, anak penyu, kelelawar bergantung, pindah AI di tengah aksi selain jalan, luka, ragdoll, digendong, dan grapple pada jenis baru.

**Belum diukur:** waktu tick jenis-jenis ini. Adegan film `fight_ai_wolf`, `fight_ai_cat`, `fight_ai_fox`, `fight_ai_horse`, `fight_ai_bee` sudah ditulis, belum dijalankan.

## Irisan 10: mob air

Ikan (cod, salmon, pufferfish, tropical fish), kecebong, cumi, glow squid, lumba-lumba, guardian, elder guardian, dan axolotl **menyala sebagai bawaan**. **Wither dan ender dragon belum dikerjakan** di irisan ini (lihat irisan 11).

- **Keputusan di Rust** (`native/mind/src/water.rs`, satu panggilan `aiSea` per tick): lihat tabel "Siapa yang memutuskan". Java hanya mengumpulkan keadaan (`RustAiSea.java`) dan menjalankan. Rust tidak menyimpan apa-apa; peluang dihitung per tick yang terlewat.
- **Jalur:** tiga dimensi, hanya lewat air (flag `WATER_ONLY`), diberikan ke move control lewat navigasi mob sendiri seperti irisan 9. Di luar air tidak ada jalur, jadi ikan menggelepar seperti di game.
- **Goal:** hanya goal yang diambil alih yang dicabut dan dikembalikan saat pindah ke vanilla; goal lain, termasuk dari mod lain, tetap jalan dan didahulukan kalau menggerakkan mob.
- **Beda dari vanilla:** titik renang diundi 40 kali, bukan 10, supaya kolam kecil tetap terpakai; squid yang kabur tidak mengeluarkan gelembung; kecebong tidak menoleh iseng ke pemain.
- **Tes, Rust dan vanilla:** tiap jenis berpindah sendiri dan tetap di air; cod menjauhi pemain dan menggelepar di darat; cumi menyembur menjauh; pufferfish mengembang; lumba-lumba menggigit balik; guardian dan elder membakar cumi; kecebong tergoda; dua cod berkawanan. Rust saja: guardian pindah AI bolak-balik.
- **Belum dites:** harta karun, Dolphin's Grace, lompatan lumba-lumba, pura-pura mati axolotl, ember berisi ikan atau axolotl, tali pada cumi dan lumba-lumba, Mining Fatigue, luka dan ragdoll pada jenis ini.
- Adegan film `fight_ai_fish`, `fight_ai_dolphin`, `fight_ai_guardian` sudah ditulis, belum dijalankan. `fight_ai_wither` tidak ada karena wither belum dikerjakan.

### Waktu tick (irisan 10)

Rata-rata ms per tick, satu server tes, dua kali jalan sesudah jalan pertama yang dingin.

| Jenis | 100: vanilla / Rust | 300: vanilla / Rust | 500: vanilla / Rust |
|---|---|---|---|
| serigala | 1,4-1,5 / 1,2-1,6 | 5,3-5,6 / 4,1 | 6,1-6,3 / 6,4-6,6 |
| kuda | 1,7 / 3,3-3,4 | 4,7-4,9 / 6,4-6,7 | 7,8 / 10,0-10,1 |
| cod di kolam | 1,0 / 1,1 | 2,2 / 2,9-3,2 | 3,5-3,6 / 4,4-4,8 |
| beruang kutub | 2,3-2,7 / 4,0-4,5 | 4,4-4,8 / 7,2-7,3 | 7,3-7,4 / 8,0-9,7 |

- **Lebih lambat di Rust:** kuda di semua jumlah, cod pada 300 dan 500, beruang kutub. Serigala kira-kira sama.
- Angka di atas diukur tanpa jeda antar tick; sebabnya diperiksa di irisan 11.

## Irisan 11: wither, ender dragon, dan ukuran waktu

### Waktu tick dengan jeda

Server tes berjalan tanpa jeda, sedangkan server sungguhan memberi para pekerja sampai 50 ms di antara tick. Benchmark sekarang berhenti 20 ms di luar waktu yang diukur, untuk vanilla dan Rust. Rata-rata ms per tick, dua kali jalan sesudah jalan pertama yang dingin.

| Jenis | 100: vanilla / Rust | 300: vanilla / Rust | 500: vanilla / Rust |
|---|---|---|---|
| beruang kutub | 9,1 / 3,2-6,4 | 9,0-9,5 / 8,7-9,2 | 10,7-11,2 / 10,7 |
| kuda | 7,9-8,5 / 7,6 | 9,4-9,7 / 9,0-9,1 | 10,3-10,7 / 10,8-11,0 |
| cod di kolam | 6,1-6,3 / 6,2-6,6 | 7,8-8,1 / 9,1-9,8 | 8,3-9,4 / 9,2-9,8 |
| ternak campur | 5,6-7,5 / 8,9-9,0 | 10,1-10,6 / 10,4-10,5 | 9,1-9,7 / 10,8-11,3 |

- **Beruang kutub dan kuda tidak lagi lebih lambat.** Dugaan irisan 10 benar: sebagian besar selisihnya adalah menunggu pencarian jalan dari tick sebelumnya.
- **Masih lebih lambat di sebagian ukuran:** cod pada 300 (1 sampai 2 ms) dan ternak pada 100 dan 500 (1 sampai 3 ms). `RustAi.tick` di thread server 1,2 sampai 3,5 ms.
- Angka mutlaknya jauh lebih tinggi daripada tanpa jeda, untuk keduanya (dugaan: prosesor melambat sesudah berhenti; tidak dibuktikan), jadi hanya bandingkan di dalam tabel ini.
- Karena masih ada yang lebih lambat, `take()` di `drive.rs` sekarang **tidak menunggu** (`try_recv`): hasil yang belum jadi diambil di tick berikutnya, dan selama satu kumpulan pencarian belum kembali tidak ada yang meminta lagi. Benchmark **tidak diulang** sesudah perubahan ini.

### Wither

**Rust sebagai bawaan** (`native/mind/src/boss.rs`, `RustAiWither.java`, `mixin/WitherMixin`).

- Dua goal milik mod menggantikan `HurtByTargetGoal`/`NearestAttackableTargetGoal` dan `RangedAttackGoal` di prioritas yang sama; goal lain (keliling terbang, menoleh, milik mod lain) tetap.
- Angka dan urutannya disalin dari game: tengkorak tengah tiap 40 tick dalam 20 blok, kepala samping tiap 40 sampai 59 tick, tengkorak biru sesudah 16 giliran menganggur, naik sampai 5 blok di atas target (sejajar kalau tinggal setengah darah).
- **Tidak ada fallback ke AI game.** Kalau Rust gagal, ingatannya diulang dari awal, satu baris log, dan ditanya lagi tick berikutnya.
- Yang tidak disentuh: 220 tick isi tenaga, ledakan, merusak blok, penyembuhan, boss bar, kematian, nether star.

### Ender dragon

**Hanya rute terbangnya** (`findPath` di atas 24 titik, `mixin/DragonPathMixin`), menyala sebagai bawaan. Fasenya tidak dipindah: sebelas kelas fase saling terkait dengan dragon fight, kristal, dan portal dunia, dan risikonya merusak dunia terlalu besar untuk irisan ini. Kalau Rust gagal, fase mendapat "tidak ada jalan" kali itu dan bertanya lagi. `DragonHurtMixin` tidak berubah.

### Tes (`PortTests.java`)

- Wither, Rust dan vanilla: menembak dari atas dengan jeda tengah tepat 40 tick; versi setengah darah turun sejajar; tidak menembak selagi isi tenaga (150 tick pertama); mengabaikan mayat hidup, mengejar yang terdekat, lalu yang memukulnya, dan melempar tengkorak biru.
- Rust saja: pindah ke vanilla dan kembali di tengah pertarungan (target, timer kepala, goal); gagal 10 kali dan tetap Rust.
- Dragon: semua 576 pasang titik, dengan dan tanpa kristal, rute Rust sama titik demi titik dengan game; satu kegagalan dibuat, lalu Rust lagi. Urutan dan waktu fase tidak dites karena tetap kode game.
- **Belum dites:** ledakan di akhir isi tenaga, merusak blok, jumlah tembakan samping secara tepat, luka dan ragdoll pada wither, dragon yang benar-benar terbang di End.
- Tidak ada adegan film (tidak ada film lagi).

## Irisan 12: tanpa cadangan Java, dan mode demo

- `JavaEngine.java` dan semua hasil pengganti di Java dihapus, begitu juga `/bodysim engine rust|java`. Aturan saat gagal ada di `docs/arsitektur-rust.md`, bagian "Kalau Rust error"; daftar yang masih dikerjakan Java ada di bawahnya.
- Tanpa library, game berhenti saat mulai.
- Tes: tiap bagian dibuat panic; tubuh yang gagal dihitung tidak berubah; pukulan saat gagal tetap sampai; mob yang pikirannya gagal tetap Rust dan jalan lagi. Pengecekan diri di game memakai angka tetap sebagai ganti perbandingan dengan Java.
- **Mode demo:** `./gradlew runClientPlain -Prhc.demo=1` membuka dunia uji (dibuat ulang tiap kali, di `run/plain`), kendali tetap di pemain. `/demo <nama>` menyiapkan adegan dari `GoreScenes` di sekitar pemain, `/demo next` adegan berikutnya. Perintah ini hanya ada di mode itu.
- **Dunia biasa:** `./gradlew runClientPlain -Prhc.world=1` membuka dunia survival normal "Coba RealHumanCraft" (di `run/plain/saves`) dengan perintah aktif, mulai di desa terdekat. Dunia ini disimpan dan dilanjutkan setiap kali dibuka.
- **Belum dites:** library rusak di client asli (pesannya dicek di server tes), ragdoll dan gambar kulit yang pulih sesudah gagal, dan semua adegan demo selain satu.

## Irisan 13: serigala, kucing, ocelot, beo diputuskan di Rust

Rubah, juga bagian dari kelompok ini, **belum**: masih goal game, hanya jalannya Rust. Kelompok hewan kawanan (kelinci, kuda, llama, ternak, beruang kutub, golem salju, zombified piglin) belum dimulai.

**Siapa yang memutuskan** (`native/mind/src/land.rs`, satu panggilan `aiLand`; `RustAiLand.java` mengumpulkan keadaan dan menjalankan):

- **Rust:** panik (termasuk mencari air kalau terbakar), duduk, menjauhi (llama, pemain), menerjang, menggigit dan mengintai, mengikuti dan teleport ke pemilik, berkembang biak, berjalan iseng, tergoda makanan, meminta (serigala), meringkuk di dekat pemilik yang tidur dan hadiah pagi, naik ke kasur dan duduk di peti atau tungku (kucing), ikut mob lain dan naik ke bahu (beo), dan memilih target (pembela pemilik, balas dendam, marah, berburu). Aturan ditulis sekali; tiap jenis hanya punya tabel peringkat dan angka, mengikuti prioritas goal game. Tiap ekor ditanya tiap 2 tick.
- **Goal yang tetap tangan game, dan sebabnya:** mengambang dan menoleh (tidak menggerakkan kaki); `TemptGoal` kucing dan ocelot hanya dinyalakan dan dimatikan Java karena game bertanya kepadanya apakah hewan itu boleh diberi makan (jalannya tetap Rust); `ResetUniversalAngerTargetGoal` dinyalakan Java (data marah milik serigala). Joget beo, mengibas air, suara, pose jongkok kucing, menjinakkan, dan perintah duduk adalah kode entitinya.
- **Java:** mencari kasur, peti, pasangan, dan calon target; duduk, berbaring, melompat, menggigit, berkembang biak, menjatuhkan hadiah.
- Hanya goal game yang diambil alih yang dicabut; pindah ke vanilla mengembalikannya, goal mod lain tetap jalan dan didahulukan kalau menggerakkan mob. Mob tanpa goal sama sekali tetap diam. Kalau Rust gagal, mob berdiri dan ditanya lagi.

**Temuan:** pencarian kasur kucing di game mulai dua blok di bawah lalu melompati lantainya sendiri, jadi kucing vanilla tidak pernah menemukan kasur di lantai yang sama (tes vanilla gagal). Rust meniru itu.

**Beda dari vanilla** (`shortcut:`): target berburu ditentukan jenisnya, bukan goal berburu yang masih ada; pemain yang sudah menggoda tetap bisa mengagetkan kucing; beo mengikuti mob pertama yang ditemukan.

**Tes:** perilaku lama untuk jenis ini lulus di Rust dan vanilla. Baru, Rust dan vanilla: kucing duduk di peti; kucing meringkuk di dekat pemilik yang tidur. Tes unit Rust untuk peringkat, berburu, dan kucing dengan hadiahnya.

**Belum dites di game:** hadiah pagi (butuh mengubah jam dunia), kucing di kasur, joget beo, kawanan serigala dipanggil, serigala lari dari llama, menerjang, kucing atau ocelot tergoda, pindah AI di tengah aksi untuk kucing, ocelot, dan beo, luka dan ragdoll khusus. Waktu tick belum diukur.

## Irisan 14: rubah, kelinci, kuda, llama diputuskan di Rust

Hewan ternak (dipindah di irisan 15), beruang kutub, golem salju, dan zombified piglin **belum** dipindah waktu itu: keputusannya masih di Java mod.

**Siapa yang memutuskan** (`land.rs` dan `RustAiLand.java`, cara yang sama dengan irisan 13):

- **Rust, rubah:** panik, berkembang biak (anaknya percaya pada pemberi makan), menjauhi pemain, serigala liar, dan beruang kutub, mengintai, berjongkok, menerkam, menggigit, menerjang, berteduh, tidur, ikut induk, memetik beri, mencari barang, duduk mengamati, jalan iseng, dan membela yang dipercaya. Membawa dan memakan barang adalah kode entitinya.
- **Rust, kelinci, kuda, llama:** panik, berkembang biak, tergoda makanan, ikut induk, jalan iseng, kelinci menjauh (kelinci pembunuh menyerang), llama berbaris dalam karavan, meludah, dan membela pedagang keliling.
- **Tetap goal game, dan sebabnya:** rubah tersungkur, mengambang, naik salju bubuk, menoleh, dan jalan lewat desa (memakai data POI game); kelinci memakan kebun; kuda berdiri iseng dan membanting penunggang (penjinakan); jebakan kuda tengkorak.
- **Terkaman rubah:** rubah mengintai sampai 6 blok, berjongkok penuh (15 tick), lalu menerkam mangsa yang berjarak 2 sampai 7 blok. Rust menghitung kecepatan lompatnya dari jarak (puncak 1 sampai 2 blok) dan sedikit mendahului mangsa yang bergerak; di udara tidak bisa diputus, dan menggigit dalam 2 blok. Rubah tidak melompat kecil dari jongkok; kalau mangsa kurang dari 2 blok atau sudah menunggu 40 tick, ia berdiri dan mengejar. Saat mengintai ia hanya menjauhi pemain dalam 6 blok. Rubah `vanilla` tetap memakai terkaman game.
- `TemptGoal` dan `FoxEatBerriesGoal` disimpan sebagai tangan: Java memanggilnya, Rust yang memutuskan kapan dan berjalan ke sana.

**Beda dari vanilla:** rubah berburu menurut jenisnya (di game hanya rubah yang muncul atau dimuat di dunia yang diberi selera itu, jadi dalam permainan biasa sama); karavan tidak mempercepat saat tertinggal jauh.

**Tes, Rust dan vanilla, baru:** llama meludah balik, llama ikut karavan, rubah memetik beri. Tes lama untuk jenis ini lulus. Rust saja: rubah mengintai, menerkam, dan menggigit ayam dengan pemain di belakangnya. Tes unit Rust: rubah mengintai, menerkam (lengkungnya jatuh di mangsa), dan tidur; llama.

**Belum dites di game:** rubah tidur (dunia tes selalu malam), berteduh, membela yang dipercaya, anak rubah, terkaman sampai tersungkur di salju, kelinci pembunuh, llama pedagang membela, llama dan serigala, panik kuda, anak kuda ikut induk, pindah AI di tengah aksi, luka dan ragdoll khusus. Waktu tick tidak diukur.

## Irisan 15: sapi, mooshroom, babi, domba, ayam diputuskan di Rust

Beruang kutub, golem salju, dan zombified piglin **belum** dipindah. `RustAiFarm.java` dihapus.

**Siapa yang memutuskan** (`land.rs` dan `RustAiLand.java`, cara yang sama dengan irisan 13):

- **Rust:** panik (ke air kalau terbakar), kawin, tergoda makanan (babi juga wortel pancing), anak ikut induk, domba makan rumput (peluang seperti game: anak domba dua puluh kali lebih sering), dan jalan santai, dengan peringkat dan kecepatan goal vanilla.
- **Goal game sebagai tangan:** semua goal dicabut; mengambang, menoleh ke pemain, dan melihat sekitar dijalankan Java tiap tick, tidak selagi hewan tergoda, kawin, atau makan.
- `EatBlockGoal` disimpan sebagai tangan (rumput hilang, wol tumbuh, animasi kepala); Rust yang memutuskan kapan.
- Hewan yang dikirim atau kabur karena luka hanya bisa dipotong oleh panik (diputuskan di `land.rs`).
- Jalan santai memilih rumput dari sepuluh tempat, seperti vanilla; blok rumput ditandai di dunia yang dikenal Rust.
- Hewan yang diberi goal mod lain tetap vanilla.

**Beda dari vanilla:** jalan santai tidak menimbang terang tempat, hanya rumput.

**Tes:** tes ternak lama dipakai lagi tanpa dilonggarkan. Tes unit Rust untuk ternak.

**Waktu tick** (kawanan ternak 100 / 300 / 500, rata-rata tiga jalan, satu server tes): `RustAi.tick` sebelumnya 1,1 / 2,4 / 2,1 ms, sekarang 1,2 / 2,5 / 2,4 ms; tick seluruhnya 8,4 / 9,8 / 10,8 ms menjadi 8,1 / 9,8 / 10,7 ms. Sekitar ternak kini diperiksa tiap 2 detik saja.

## Irisan 16: golem salju dan beruang kutub diputuskan di Rust

- Kapan golem salju diam untuk melempar, kapan maju ke sasaran (1,25), dan jeda lemparan sedetik sekarang di `tactics.rs` (jenis `SNOWMAN`), seperti pemanah. Java hanya melempar bola salju saat Rust bilang, dan sekali saja tiap perintah.
- Memilih sasaran (mob musuh dalam jangkauan) masih di `RustAi.look`, seperti pemilihan sasaran jenis lain.
- Tes unit `a_snow_golem_stands_to_throw_once_a_second_and_comes_on_otherwise`; tes game golem salju yang lama tetap lulus.
- **Beruang kutub:** maju ke sasaran dan kapan berdiri di kaki belakang (dekat, dan cakarnya sebentar lagi boleh turun) sekarang juga di `tactics.rs` (jenis `BEAR`, perintah `REAR`). Pukulannya tetap pukulan jarak dekat umum di Java, seperti jenis lain. Tes unit `a_bear_rears_up_only_when_close_and_about_to_strike`; tes game beruang yang lama tetap lulus.
- **Zombified piglin:** jalan dan pengejarannya sudah Rust. Marahnya yang menular ke sesama dibiarkan milik entitinya sendiri, karena itu aturan game untuk mob netral, bukan keputusan AI. Pemilihan sasaran (siapa yang membuatnya marah) ada di `RustAi.look` seperti jenis lain.
- Dengan ini K3 selesai, kecuali yang tertulis di "Yang belum ada".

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
- Pencarian jalan di thread pekerja (`pace`), hasilnya diambil pada panggilan berikutnya yang sudah siap, sesuai urutan minta.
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
- Kalau Rust gagal untuk satu mob, ia tetap milik Rust: berhenti, mulai dari awal, satu baris log, lalu ditanya lagi (irisan 12). `rustAi` juga butuh `zombieAi` menyala.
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

Dijalankan dengan `RHC_AI_BENCH=1`. Angka di atas diukur tanpa jeda antar tick, jadi waktu menunggu pekerja ikut terhitung; sejak irisan 11 benchmark memakai jeda.

## Yang belum ada

- Jalur kasar antar chunk. Tujuan jauh dicapai sepotong demi sepotong, dan labirin besar bisa membuat mob berhenti di jalan buntu.
- Mendatangi desa (`MoveThroughVillage`), menoleh ke pemain saat menganggur, memperingatkan lewat `HurtByTarget` persis seperti vanilla.
- Membuka pintu dengan tangan.
- Penunggang dan tunggangan tetap vanilla (hoglin dan ravager yang ditunggangi mob, unta yang dinaiki); chicken jockey sejak irisan 9 jalannya di Rust.
- Bentuk blok yang berbeda menurut posisi dipakai satu kelas per keadaan.
- Tes dua klien dan dunia dengan mod worldgen.
- Persepsi, ingatan, dan perencana yang lebih dalam dari permintaan: irisan ini memakai pemilih tahap 5.

## Jenis berikutnya

Keputusan yang masih di game atau Java (termasuk fase ender dragon). Villager dan pedagang keliling di tahap 8.
