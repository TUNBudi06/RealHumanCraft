# Prompt gabungan RealHumanCraft

Satu rencana untuk semua permintaanmu. Teks asli prompt awal, lanjutan 1, 3, dan 4 ada di bawah, dikelompokkan per topik. Teks asli lanjutan 5 sampai 9 tetap di `prompt-lanjutan-5.md` sampai `prompt-lanjutan-9.md`; di sini hanya urutan dan koreksinya. Prompt 2 tidak berdiri sendiri karena sudah kamu gabung ke dalam prompt 3, jadi tidak ada yang kurang.

**Cara membaca**
- Tiap bagian punya kode asal: `A` prompt awal, `L1`, `L3`, `L4` lanjutan. Contoh: `L4-24` adalah butir 24 di lanjutan 4. `L5` sampai `L9` menunjuk ke file promptnya: `L5-13` adalah butir 13, `L5 b.708` adalah baris 708.
- Kalimat "bagian 26" di dalam teks menunjuk ke bagian 26 **prompt asalnya sendiri**, jadi di teks `L1` artinya `L1-26`.
- Kalau dua teks bertentangan, yang berlaku adalah tabel "Kalau bertabrakan" di bawah. Sisanya: prompt yang lebih baru menang.
- Kalau beberapa prompt membahas hal yang sama, itu **satu sistem** yang diperluas, bukan sistem kedua.

## Urutan kerja gabungan (kamu setujui)

Tahap baru dimulai setelah tahap sebelumnya lolos tes dan kamu setujui.

| Tahap | Isi | Bagian | Status |
|---|---|---|---|
| Pondasi | Jembatan Rust, data, dua GPU, jenis tubuh, jam tangan | A-1 sampai A-3, A-9, L1-1 sampai L1-7 | selesai |
| 1 | Animasi dasar, item medis, luka dan darah | L3-1, L3-2, L3-3 | selesai |
| 2 | Optimasi dan multithreading | Bab 3 | selesai |
| 3 | Ragdoll dan tubuh: hitbox, armor per bagian, animasi meninggal, ragdoll nyangkut dan berguling, menyeret, pincang dan merangkak, efek kamera, gentayangan | Bab 5 dan 6, A-4 | selesai |
| 4 | Gore dan semua efek 3D: tubuh bersegmen, 28 titik potong, luka dan darah 3D. Atas pesanmu, dikerjakan sampai selesai tanpa persetujuan per efek; sisanya di `tahap-4-gore.md` | Bab 7 | selesai |
| 5 | AI mob di Rust, zombie, dan medis zombie | Bab 8 | selesai (kecuali klinik di tahap 9), lihat `tahap-5-zombie.md` |
| K1 | Koreksi kecil: tersandung, shader pack, jalur jalan Rust, VRAM, anggaran tick | L5 b.708-720, b.329, L6 b.384-385 | selesai |
| H | HUD petunjuk tombol yang berubah otomatis menurut item yang dipegang atau dipakai (pedang, buku, perban, jam tangan) dan keadaan saat itu; datanya per item atau tag item, jadi item mod lain ikut. Dengan tombol yang diatur pemain di Controls dan `KEYBINDS.md` untuk aksi yang sudah ada. Didahulukan atas permintaanmu | L5-33, L5-32 | selesai, tombolnya menunggu persetujuanmu di `KEYBINDS.md` |
| 6 | Medis: pengobatan per bagian tubuh (mulai dari layar tubuh interaktif), item sisanya, bius, transplantasi, racun | Bab 9, L5-1 sampai L5-7 bagian medis | selesai 2 Januari 2027, kecuali yang menunggu dokter (tahap 9), senjata api (tahap 12), dan tes dua pemain; lihat `tahap-6-medis.md` |
| K2 | Koreksi besar: tanpa HP untuk semua makhluk, satu jalur data tubuh, versi save, pilihan GPU per sistem dan `realhumancraft-perf.log`, satu render untuk FPP dan TPP | L6 b.223-237, b.407-421, b.325-331, b.399-405, L5 b.373-411 | selesai |
| 7 | Pertarungan dan mode bertarung otomatis, gerakan per senjata, lempar, item 3D, lalu jongkok, tiarap, lompat, panjat, duduk | Bab 10, L3-7.146 sampai L3-7.175, L5-13 sampai L5-20, L5-24, L5-25, L5-30, L5-31, L5-34 sampai L5-36, L6 b.239-323 | selesai 2 Januari 2027, kecuali tes dua pemain dan baris "Belum" di `tahap-7.md` |
| K3 | AI **semua** mob di Rust, bawaan menyala untuk semua jenis walau tidak lebih ringan (keputusan 1 Jan 2027); vanilla hanya pilihan per jenis dan cadangan kalau Rust gagal. Urutan: piglin dan hewan darat, mob air, ender dragon dan wither, lalu keputusan yang masih di game/Java (warden, breeze, hoglin, zoglin, brute). Villager dan pedagang keliling di tahap 8 | L6 b.370-397 | selesai 2 Januari 2027, kecuali "Yang belum ada" di `tahap-k3.md` |
| 28a-1 | Model manusia untuk villager dan penghalus geraknya. Dimajukan ke sebelum tahap 8, disetujui 31 Desember 2026 | L9 b.347-373 | selesai 2 Januari 2027, kecuali foto dan ukuran biaya per frame di `tahap-28a.md` |
| 8 | AI villager dan simulasi bertingkat. Rancangannya disetujui 31 Desember 2026: `rancangan-tahap-8.md` | L3-5 di bab 12, L5-37 sampai L5-52, L5 b.266-371 | sedang dikerjakan, lihat `tahap-8.md` |
| 9 | Dunia medis: dokter, klinik, ambulans, farmasi, kartu medis | Bab 11, L5-8 sampai L5-12, L5-29 | belum |
| 10 | Desa, perak, kehidupan, pengembara, jalan, pembangunan, kota, kendaraan, ekonomi. Rancangan dan perkiraan CPU/RAM dulu | Bab 12, L5-26 sampai L5-28, L5-53 sampai L5-96, bagian ekonomi dan kendaraan L5 | belum |
| 11 | Jagal hewan, buku panduan, quest, preset, perintah admin | Bab 13 dan 15 | belum |
| 12 | Fisika suara, lalu voice chat sendiri, dialog, API suara villager, senjata (ditahan sampai lanjutan 10) | Bab 14, L1-43, L5-21 sampai L5-23, L5 b.491-546 | belum |
| 13 | Sistem lanjutan 6: umur, sekolah, profesi, pemain sebagai pengembara, dunia yang berjalan sendiri, bandit, tambang, alat | Sisa L6, urutannya di L6 b.491-502 | belum |
| 14 | HUD, tombol, dan pengaturan tambahan; item vanilla tanpa HP (ramuan, golden apple, totem, efek status); medis dan pertolongan tambahan, juga di desa | L7 b.12-37, b.175-179 | belum |
| 15 | Hewan vanilla tambahan; pertanian dan peternakan ditulis ulang, tanpa tanaman atau hewan baru | L7 b.39-47, b.147-173 | belum |
| 16 | Cahaya dinamis sendiri, efek visual dunia, optimasi tambahan | L7 b.49-56, b.64-87 | belum |
| 17 | Multiplayer dan kompatibilitas, alat pengembang | L7 b.101-118 | belum |
| 18 | Ekonomi dan sosial lanjutan 7 | L7 b.120-146 | belum |
| 19 | Penginapan, tukang air, pasar ikan, penyelundup, peta, alamat, pengeras suara; uang harus berputar; suara alam, langkah, dan tubuh | L8 b.5-65, b.348-364 | belum |
| 20 | Desa dari mod struktur, gaya per biome, Terralith, Tectonic, dan YUNG's, penjelajah gua | L8 b.67-99, L9 b.209 | belum |
| 21 | Katrol, kereta tambang, kereta gantung, lift, pedati, perahu layar, tembok, gerbang, jam dinding | L8 b.101-116, b.137-143 | belum |
| 22 | Mesin gerak: poros, roda gigi, sabuk, gearbox, mesin, aus. **Rancangan data dan perkiraan CPU/RAM untuk tahap 22 sampai 28 kutunjukkan dulu** | L8 b.153-171, b.345 | belum |
| 23 | Pembangkit dan bangunannya | L8 b.173-216 | belum |
| 24 | Jaringan listrik dan proteksi | L8 b.218-238 | belum |
| 25 | Elektronik, PLC, ruang kendali | L8 b.240-272 | belum |
| 26 | Listrik di desa, dijalankan villager | L8 b.128-136, b.145-151, b.274-283, b.295-326 | belum |
| 27 | Air dengan gravitasi dan aliran, PLTA, pengolahan air, irigasi | L8 b.285-293, 1653, 1657, 1664, 1665, 1677 | belum |
| 28 | Alat listrik dan bahan bakar | L8 b.328-343 sisanya | belum |
| 28a | Animasi baru untuk semua mob, penghalus reaksi dan gerak, gerak alami 1901 sampai 1920, video per mob sampai kamu setujui | L9 b.317-346, b.375-397 | belum |
| 28b | Dasar AI baru: tingkat T1 sampai T4, 32 KB per villager, sistem sinyal dan API-nya | L9 b.170-194, b.399-493 | belum |
| 28c | Kehidupan harian: kelompok A, K, L | L9 b.17-29, b.142-160 | belum |
| 28d | Menyapa dan reaksi ke pemain: kelompok B, C | L9 b.31-57 | belum |
| 28e | Hukum dan reputasi: kelompok D, E | L9 b.59-81 | belum |
| 28f | Kejadian di jalan dan geng: kelompok F, G | L9 b.83-107 | belum |
| 28g | Pertarungan, hewan, ekonomi yang terlihat: kelompok H, I, J | L9 b.109-140 | belum |
| 28h | Transisi halus untuk semua kelompok (M), uji beban, laporan | L9 b.162-168, b.495-499 | belum |
| 29 | Tambang yang lebih hidup, paling akhir | L8 b.118-126 | belum |
| L10 | PRIORITAS SEKARANG lanjutan 10: ragdoll, medis, zombie, tombol | `prompt-lanjutan-10.md` | dihentikan 2 Januari 2027; yang sudah dikoding dicatat di "Jadi duluan, disambungkan nanti" di bawah, sisanya masuk tahapnya masing-masing |
| Terpisah | Add-on renderer cahaya, bukan bagian mod utama. Dikerjakan setelah mod stabil | L7 b.58-62 | nanti |

**Yang kuubah dari urutan aslimu, dan alasannya**
- **Koreksi dipecah tiga.** K1 kecil dan memperbaiki yang sekarang salah, jadi duluan. K2 harus sebelum pertarungan, karena serangan dan kematian dibangun di atasnya. K3 sebelum villager, karena villager memakai AI yang sama.
- **Lanjutan 6 minta menunggu lanjutan 5 selesai.** Yang maju hanya koreksi yang mengubah tahap lain (K1, K2, K3) dan bagian senjata serta item 3D di tahap 7. Sisanya di tahap 13.
- **Aturan pengikat L6 b.423-489** (prioritas, jalan keluar kalau macet, tombol mati per sistem, versi sederhana dulu) berlaku mulai sekarang di semua tahap.
- **Gore 3D sebelum zombie.** Lanjutan 4 minta zombie dulu. Tapi model zombie baru harus memakai tubuh bersegmen dari gore 3D. Kalau zombie dulu, modelnya dibuat dua kali.
- **Dokter dan klinik setelah AI villager.** Dokter, perawat, dan petani obat adalah villager, jadi memakai AI yang sama.
- **Lanjutan 7, 8, dan 9** memakai urutan tahap yang tertulis di L8 b.369-394 dan L9 b.501-510. Aturan 3D, animasi lengkap dan halus (L7 b.5-10), dan keamanan data (L7 b.89-99) berlaku mulai sekarang di semua tahap.
- **Yang ditarik ke tahap 8:** bentuk data villager 32 KB, tingkat T1 sampai T4, dan jalur sinyal dibuat sejak awal, supaya tahap 28b memperluas dan tidak menulis ulang. Fiturnya tetap di tahap 28b.
- **Pose orang yang diikat** (L8 b.367) adalah koreksi hasil yang sudah ada, jadi masuk sisa tahap 7.
- **Sisa tahap B sampai F** dari lanjutan 1 dibagi ke tahap 3 sampai 12, jadi tidak ada yang hilang.
- Bab 1, bab 2, aturan animasi di bab 4, dan batas komputasi (`L3-10`) berlaku di semua tahap. Bab 16 hanya disimpan sebagai arsip.

## Jadi duluan, disambungkan nanti (dicatat 2 Januari 2027)

Fitur di bawah ini sudah dikoding lebih awal dari tahapnya, saat antrean lanjutan 10 dikerjakan. Kamu memutuskan fitur ini tidak dibongkar, karena semuanya lolos build dan GameTest.

Saat tahapnya tiba, fitur ini **disambungkan** ke sistem tahap itu dan tidak dibuat ulang. Kolom terakhir menyebut apa yang perlu disambungkan.

**Aturan mulai 2 Januari 2027:** ide baru hanya dicatat di rencana ini, dan tidak dikoding sebelum tahapnya tiba.

| Fitur (dokumen) | Tahap seharusnya | Yang perlu disambungkan saat tahapnya tiba |
|---|---|---|
| Jatuh dari tangga untuk yang bukan manusia (`jatuh-dari-tangga.md`) | 7 | Memakai sistem panjat tahap 7 yang lengkap |
| Cabut paksa anggota tubuh saat grab, roda G, IK penuh (`cabut-paksa-anggota.md`) | 7 (gore dari 4) | Ikut mode bertarung tahap 7 |
| Dimakan hidup-hidup (`dimakan-hidup-hidup.md`) | 5 | Sudah di tahapnya. Tinggal karantina dan dokter di tahap 9 |
| Audit tombol dan tombol per adegan (`tombol.md`) | H / 14 | Digabung dengan layar pengaturan tambahan tahap 14 |
| Penawar bius dan antibiotik (`penawar-bius.md`) | 6 | Sudah di tahapnya. Dokter yang memakainya menunggu tahap 9 |
| Indra zombie dan obor api biru, senter UV (`indra-zombie.md`, `cahaya-zombie.md`) | 5 dan 16 | Cahaya api biru diikutkan ke cahaya dinamis sendiri tahap 16 |
| Respawn memberi tubuh sehat, gentayangan lengkap: peluang hidup, defibrilator, dunia abu-abu, menjarah mayat (`respawn-dan-gentayangan.md`) | 3 (gentayangan), 6 (defibrilator) | Penolong NPC (dokter, perawat, golem) dan arwah yang mengikuti penolong (2453) di tahap 9. Animasi CPR dan kejutan defibrilator di tahap 7 |
| Patroli desa, penjaga, peluang menang 76% (`patroli-desa.md`) | 8 dan 10 | Penjaga memakai otak villager tahap 8 (sifat, jadwal, ingatan). Bantuan aliansi dan sisa 2161-2170 di tahap 10 |
| Senjata dua tangan dengan IK (`animasi-terpasang.md`) | 7 | Sudah di tahapnya. Senjata api di tahap 12 |
| Rombak animasi dasar pemain dengan IK, kelompok 1 sampai 5 (`animasi-terpasang.md`) | 7, dan 28a untuk mob | Makan, tidur, dan duduk ke IK di tahap 7. Animasi mob di 28a |
| Rombak tali dan borgol (`tali-dan-borgol.md`) | 7 (pose orang diikat) | Sudah di tahapnya. Mengikat ke kursi menunggu perabot |
| Tahanan: karung, geledah, kabur, dendam, tobat (`tahanan.md`) | 13 (bandit) dan 28e (hukum) | Sidang, kerja paksa, tukar tawanan, dan dibebaskan teman (2474-2476, 2478) setelah bandit di tahap 13 dan hukum di 28e. Dendam dan tobat disambungkan ke ingatan villager tahap 8 |
| Malam gelap ikut bulan, mata menyesuaikan, kabut pagi dan embun (`malam.md`) | 16 | Digabung dengan cahaya dinamis dan efek visual dunia tahap 16 |
| Obor, lentera, dan api unggun dipadamkan dan dinyalakan (`malam.md`) | 16, dan 28c | Warga menyalakan lampu malam dan memadamkannya saat tidur (2483) lewat jadwal villager tahap 8 dan 28c |
| Warga membangun rumah, tahap pertama (`warga-membangun.md`) | 10 | Memakai otak villager tahap 8, lalu ekonomi, bahan, pembagian kerja, gerobak, perancah, dan kecelakaan kerja di tahap 10 |
| Pertarungan jarak dekat 2461-2469 (`pertarungan-jarak-dekat.md`) | 7 | Sudah di tahapnya. AI yang memutar ke belakang (2469) di K3 |
| Mayat membusuk sampai kerangka (`mayat-membusuk.md`) | 5 | Sudah di tahapnya |
| Ambil barang ala PUBG: tombol X, ambil otomatis, daftar di samping inventori (`ambil-barang.md`) | 14 | Digabung dengan HUD dan pengaturan tambahan tahap 14 |

Sisa antrean lanjutan 10 yang belum dikoding (sistem bandit, sisa malam 2483-2485 dan 2487-2489, pembagian kerja membangun) juga masuk tahapnya: bandit dan pencuri malam (2488) di 13, sisa malam di 16 dan 28c, dan pembagian kerja di 10.

## Ide baru yang dipilih, menunggu tahapnya (mulai 2 Januari 2027)

Ide-ide ini hanya dicatat dan belum dikoding. Ide yang tahapnya sedang berjalan langsung dikerjakan, dan ditandai "dikerjakan".

| No | Ide | Tahap | Catatan |
|---|---|---|---|
| 2503 | Sepsis: infeksi yang dibiarkan menyebar ke darah, demam tinggi, lemas, lalu organ gagal satu per satu | 6 | dikerjakan 2 Januari 2027, lihat `tahap-6-medis.md` |
| 2515 | Ramuan napas di air: paru tidak kemasukan air, tapi tetap lelah berenang | 14 | Soal kedinginan tidak dipakai karena belum ada sistem suhu tubuh |
| 2516 | Ramuan lihat malam: penglihatan gelap seperti kelelawar (arahan pemilik mod), mata lebih sensitif, dan silau lebih parah kalau tiba-tiba kena terang | 14 | Disambungkan ke adaptasi mata 2482 yang sudah ada (`malam.md`) |
| 2517 | Ramuan jatuh pelan: ragdoll jatuh lambat, dan tidak ada tulang patah karena jatuh | 14 | |
| 2518 | Ramuan kura-kura: badan berat dan kaku, susah lari, tapi tulang lebih tahan patah | 14 | |
| 2519 | Ramuan lemah: otot lengan lemas, ayunan pelan, dan senjata gampang jatuh | 14 | |
| 2520 | Beacon dan conduit: di dekatnya luka sembuh sedikit lebih cepat, tanpa menambah nyawa | 14 | |
| 2532 | Bola api dari blaze, ghast, atau dispenser: luka bakar di titik yang kena, baju bisa terbakar, bola api besar membuat ragdoll terpental | 7 | Dicek 2 Januari 2027, sudah jalan lewat sistem yang ada. Bola api kecil adalah proyektil api, jadi luka bakarnya jatuh di titik kena. Luka di bagian berbaju melubangi bajunya. Bola api ghast meledak, dan ledakan adalah satu-satunya yang boleh melempar badan. Panah dari sumber mana pun sudah menancap |
| 2533 | Wither rose: yang menghitam hanya bagian tubuh yang menyentuh bunga (biasanya kaki atau tangan), lalu menyebar pelan kalau dibiarkan | 14 | Memakai daging mati (`wither`) per bagian yang sudah ada dan menjalar ke arah badan |
| 2541 | Darah muncrat mengikuti denyut jantung dari arteri yang putus, melemah saat tekanan darah turun | 4 | Dicek 2 Januari 2027, sudah ada di `native/blood`: arteri memancar mengikuti jantung, melemah saat ditekan, diperban, atau darah berkurang, dan berhenti saat mati |
| 2542 | Genangan darah melebar pelan di bawah tubuh yang berdarah | 4 | Sudah ada di `native/blood`: genangan membesar sesuai banyaknya darah |
| 2543 | Jejak darah saat tubuh diseret | 4 | Sebagian sudah terjadi: tubuh yang berdarah meneteskan darah di sepanjang jalan saat diseret. Olesan memanjang di lantai belum ada |
| 2544 | Cipratan darah menempel di dinding dan lantai sesuai arah pukulan | 4 | Sudah ada: noda darah menempel di dinding dan lantai, dan kering lalu hilang kena hujan |
| 2545 | Tulang kelihatan di luka dalam dan potongan | 4 | Sudah ada: tulang menonjol dan penampang potongan (`tahap-4-gore.md`) |
| 2546 | Usus keluar dari luka perut yang besar | 4 | Sudah ada sebagian: usus di luka dalam. Usus yang menjuntai keluar belum |
| 2547 | Bola mata lepas dari rongga karena pukulan keras atau ledakan | 4 (tambahan) | Baru. Memakai bagian mata dan organ mata yang sudah ada |
| 2548 | Jari putus | 4 | Sudah ada: jari di 28 titik potong |
| 2549 | Telinga putus | 4 | Sudah ada: telinga di 28 titik potong |
| 2550 | Gigi copot karena pukulan di mulut, jatuh sebagai benda kecil | 4 (tambahan) | Baru |
| 2551 | Mayat kaku beberapa jam setelah mati, lalu lemas lagi sehari kemudian | 3 (tambahan) | Baru. Sendi ragdoll mayat makin kaku lalu lepas lagi, memakai jam mati yang sudah dicatat untuk stetoskop |
| 2552 | Lebam mayat: darah turun ke bagian bawah tubuh, kulit di situ jadi ungu | 4 (tambahan) | Baru. Digabung dengan mayat membusuk (`mayat-membusuk.md`): warna dilukis di sisi yang paling bawah |
| 2553 | Jatuh dari kuda: penunggang yang pingsan atau kena tembak jatuh sebagai ragdoll, kaki bisa nyangkut di sanggurdi | 3 | Digabung dengan `L3-7.73` (jatuh dari kuda), ditambah pingsan dan kena tembak sebagai penyebab |
| 2554 | Terseret kuda kalau kaki nyangkut, sampai kuda berhenti | 3 | Digabung dengan `L3-7.73` |
| 2555 | Mayat di air mengapung telungkup, lalu tenggelam, dan muncul lagi beberapa hari kemudian | 3 | Digabung dengan `L3-7.3` (ragdoll di air) dan mayat membusuk: muncul lagi karena membengkak |
| 2557 | Ditabrak minecart cepat: tulang kaki patah dan badan terlempar | 3 | Digabung dengan `L3-7.74` (ditabrak) |
| 2558 | Warga menutupi mayat dengan kain sebelum dikubur | 8 | Baru. Bagian dari kebiasaan warga terhadap orang yang meninggal |
| 2559 | Mayat atau korban berat diangkat berdua, satu memegang bahu, satu kaki | 6 (tambahan) | Digabung dengan `L3-7.144` (memindahkan pasien berdua) dan memanggul yang sudah ada. Perlu tes dua pemain |
| 2560 | Mayat tetap dalam pose terakhirnya, misalnya masih memegang senjata atau lukanya | 3 (tambahan) | Baru. Pose terakhir ragdoll dibekukan saat mati, lalu ikut mayat kaku (2551) |
| 2564 | Alat bantu dengar untuk pendengaran yang rusak karena ledakan atau telinga putus | 9 | Memakai pendengaran dan telinga yang sudah ada. Dibuat atau dipasang oleh dokter desa |
| 2570 | Cek kontrol: dokter meminta pasien kembali beberapa hari kemudian untuk melihat perkembangan luka | 9 | Digabung dengan `L3-7.143` (pemeriksaan ulang di rumah): pasien bisa datang ke klinik atau didatangi |
| 2571 | Otopsi: dokter membedah mayat untuk tahu penyebab mati, hasilnya dicatat di surat kematian | 9 | Memakai sebab kematian dari Rust (`death.rs`) dan perkiraan stetoskop pada mayat yang sudah ada |
| 2572 | Donor organ dari mayat yang masih segar untuk transplantasi, dengan izin keluarga | 9 | Digabung dengan transplantasi tahap 6 dan ambil anggota dari mayat. Izin keluarga butuh hubungan villager dari tahap 8 |
| 2573 | Alat bedah direbus dulu; yang kotor membuat infeksi | 9 | Digabung dengan `L3-7.134` (alat medis kotor) dan `L4-100` |
| 2574 | Dokter yang belum berpengalaman kadang salah menebak penyakit | 9 | Baru. Peluangnya dari keahlian dokter, seperti keahlian medis pemain di tahap 6 |
| 2575 | Obat kedaluwarsa kurang manjur dan kadang membuat mual | 9 | Baru. Umur obat dicatat di itemnya |
| 2576 | Warga muda ikut membantu dokter dan lama-lama bisa jadi dokter | 9 | Memakai pendidikan dan pekerjaan villager dari tahap 8 |
| 2577 | Pasien yang takut operasi bisa lari dari klinik | 9 | Baru. Takutnya dari sifat villager |
| 2578 | Darah di lantai dan meja ruang operasi menaikkan risiko infeksi kalau tidak dibersihkan | 9 | Digabung dengan `L3-7.133` (ruang operasi steril) dan noda darah yang sudah ada |
| 2579 | Saat banyak korban, dokter menangani yang paling parah dulu | 9 | Digabung dengan `L1-38` dan `L3-7.127` (triase) |
| 2580 | Catatan pasien: riwayat sakit, alergi, dan operasi tiap warga yang bisa dibaca dokter | 9 | Digabung dengan rekam medis klinik yang sudah direncanakan. Disimpan bersama data tubuh di disk, bukan di jatah 32 KB ingatan villager. Ringkas (kode penyakit, tanggal, bagian tubuh), dan entri lama diringkas |
| 2581 | Pipi memerah saat marah atau malu | 28a | Digabung dengan ekspresi wajah villager (`animations.md`, marah sudah ada): warna pipi dilukis di kulit wajah |
| 2582 | Tangan dan lutut gemetar saat bertemu zombie atau sesudah melihat kekerasan | 28a | Digabung dengan gemetar shock yang sudah ada pada pemain, dipicu rasa takut villager |
| 2583 | Mata berkaca-kaca dan suara bergetar sebelum menangis | 28a | Digabung dengan air mata pemain (`tahap-4-gore.md`) |
| 2584 | Keringat dingin: wajah basah dan pucat saat gugup, sakit, atau mau pingsan | 28a | Digabung dengan pucat dan keringat pemain yang sudah ada |
| 2585 | Tangan mengepal dan rahang mengeras saat menahan marah | 28a | Baru. Tingkat sebelum marah penuh |
| 2586 | Menutup muka dengan tangan saat melihat mayat atau luka parah | 28a | Baru. Memakai gerak menutup muka zombie (`zombie_cover_face`) sebagai dasar |
| 2587 | Orang takut mundur pelan dengan tangan di depan badan | 28a | Baru. Jalan mundur dari AI tahap 8, pose lengannya di 28a |
| 2588 | Warga berani berdiri di depan anak atau keluarganya saat ada bahaya | 8 | Baru. Keputusan AI memakai hubungan keluarga, posenya di 28a |
| 2589 | Pasien mengelus bagian yang sakit sambil meringis | 28a | Digabung dengan memegang luka (`hold_wound`) pemain dan ekspresi sakit villager |
| 2590 | Warga yang sedih atau kelelahan berjalan membungkuk dengan bahu turun | 28a | Digabung dengan gaya jalan per orang; dipicu suasana hati dan capek dari tahap 8 |
| 2591 | Anak jatuh, lututnya lecet, lalu menangis dan lari ke orang tua minta dipeluk | 8 | Lecet lutut karena jatuh sudah ada. Lari ke orang tua memakai hubungan keluarga tahap 8 |
| 2592 | Anak menangis atau kabur saat melihat orang terluka | 8 | Baru. Takut dari pandangan villager ke darah dan luka |
| 2593 | Anak meniru gerakan orang dewasa, misalnya pura-pura mengobati boneka | 8 | Baru. Bagian dari bermain anak |
| 2594 | Anak kecil yang capek atau terluka digendong di punggung atau pinggang | 8 | Digabung dengan `L3-8.21` (anak minta digendong) dan memanggul yang sudah ada |
| 2595 | Lansia memakai tongkat, jalan pelan, sering berhenti, gampang jatuh di tanah licin | 8 | Digabung dengan `L3-8.22` (lansia bertongkat) dan jalan licin yang sudah ada |
| 2596 | Tulang lansia rapuh: jatuh ringan bisa mematahkan pinggul | 8 | Baru. Umur menurunkan kekuatan tulang di Rust |
| 2597 | Lansia pikun kadang lupa jalan pulang dan harus dicari warga | 8 | Baru. Memakai ingatan tempat villager tahap 8 |
| 2598 | Pendengaran lansia turun, harus dipanggil keras atau didekati | 8 | Memakai pendengaran yang sudah ada, diturunkan oleh umur |
| 2599 | Cucu menuntun kakek atau nenek berjalan dan membawakan barangnya | 8 | Baru. Memakai hubungan keluarga dan pegangan tangan (`Grapple`) |
| 2600 | Anak demam jadi rewel dan lemas, lalu orang tuanya membawanya ke dokter desa | 8, 9 | Demam sudah ada di fisiologi. Dibawa ke dokter di tahap 9 |
| 2611 | Serigala menggigit kaki atau lengan lalu menarik badan korban ke belakang | 28a (tambahan) | Keputusan serigala sudah di Rust (K3 irisan 13). Menarik badan memakai menyeret tubuh yang sudah ada |
| 2612 | Kawanan serigala mengepung: satu dari depan, yang lain dari samping dan belakang | 28a (tambahan) | Digabung dengan kawanan serigala Rust dan memutar ke belakang (2469) |
| 2613 | Beruang kutub menindih korban yang jatuh, tulang rusuk bisa patah | 28a (tambahan) | Keputusan beruang sudah di Rust (K3 irisan 16). Tindihan memakai gulat di tanah (`Posture`) dan luka rusuk |
| 2614 | Tendangan kaki belakang kuda membuat korban terpental dan tulang patah | 28a (tambahan) | Baru. Kuda sudah di Rust; terpental memakai ragdoll |
| 2615 | Kambing menyeruduk sampai korban jatuh dari tebing | 28a (tambahan) | Serudukan kambing vanilla diberi luka tumpul dan ragdoll. Satu-satunya dorongan hewan yang boleh melempar badan, seperti ledakan |
| 2616 | Sapi atau hoglin yang marah menusuk perut atau paha dengan tanduk | 28a (tambahan) | Baru. Luka tusuk dari tanduk lewat jalur luka yang ada |
| 2617 | Korban yang kena jaring laba-laba dibungkus dan susah bergerak | 28a (tambahan) | Baru. Memakai ikatan badan (`Prisoners`, tali) sebagai dasar |
| 2618 | Menyelam ke air membuat lebah berhenti menyengat | 28a (tambahan) | Baru. Lebah sudah di Rust |
| 2619 | Anjing peliharaan sendiri bisa menggigit kalau kaget atau sedang sakit | 28a (tambahan) | Baru. Memakai rasa sakit dan kaget dari tubuh serigala |
| 2620 | Korban yang diam total membuat beberapa hewan berhenti menyerang | 28a (tambahan) | Baru. Beruang dan serigala menilai gerak korban |
| 2621 | Yang tidak bisa berenang panik di air dalam: meronta, kepala timbul tenggelam | 3 (tambahan) | Digabung dengan tenggelam meronta lalu melemas yang sudah ada. Bisa berenang atau tidak dari keahlian orangnya (tahap 8 untuk villager) |
| 2622 | Menyelamatkan orang tenggelam dari belakang sambil menjaga kepalanya di atas air | 3 (tambahan) | Digabung dengan `L3-7.8` (ditarik dari air) |
| 2623 | Korban yang panik bisa menyeret penolongnya ikut ke bawah | 3 (tambahan) | Baru. Bagian dari `L3-7.8`; peluang dari kekuatan dan stamina, seperti lepas dari pegangan |
| 2625 | Arus sungai menyeret badan dan bisa menabrakkannya ke batu | 3 (tambahan) | Digabung dengan `L3-7.3` (terbawa arus). Tabrakan memberi luka tumpul |
| 2626 | Lompat ke air dangkal: kepala kena dasar, leher bisa patah | 3 (tambahan) | Baru. Memakai patah leher dan saraf yang sudah ada |
| 2628 | Armor dan tas penuh membuat cepat tenggelam | 3 (tambahan) | Digabung dengan `L3-7.3` (mengapung atau tenggelam sesuai pakaian) |
| 2629 | Mayat di sungai hanyut ke hilir | 3 (tambahan) | Digabung dengan `L3-7.3` dan 2555 |
| 2630 | Tubuh yang masuk lava langsung hilang, tanpa simulasi terbakar habis, supaya ringan | 3 (tambahan) | Diubah atas pesanmu 2 Januari 2027. Ragdoll dan mayat yang menyentuh lava dihapus saat itu juga. Barang bawaannya hilang seperti barang vanilla di lava |
| 2631 | Anak mendapat campuran sifat orang tuanya, dengan sedikit acak | 10 | Bersama kelahiran (tahap 10). Sifat sudah ada sejak tahap 8 irisan 1 |
| 2632 | Sifat berubah karena kejadian: selamat dari serangan zombie membuat lebih penakut atau lebih berani | 8 irisan 4 | Bersama ingatan; ingatan besar menggeser sifat sedikit |
| 2633 | Yang pemberani maju duluan saat desa diserang atau ada orang tenggelam | 8 irisan 2 | Bersama bahaya dan menolong yang jatuh |
| 2634 | Warga jujur mengembalikan barangmu yang jatuh, yang tidak jujur mengambilnya | 8 irisan 4 | Bersama reaksi ke perbuatan pemain |
| 2635 | Warga yang ingin tahu mengintip pemain bekerja atau melihat mayat dari dekat | 8 irisan 3 | Bersama menonton dari jauh dan gerak alami |
| 2636 | Yang rajin kerja sampai sore, yang malas sering duduk istirahat | 8 irisan 1 | Bersama jadwal harian |
| 2637 | Warga baik hati berhenti menolong orang luka walau bukan kenalannya | 8 irisan 2 | Bersama menolong yang jatuh |
| 2638 | Warga tenang tidak ikut lari saat bahaya dan bisa mengarahkan yang lain | 8 irisan 2 | Bersama kabur dan emosi menular |
| 2639 | Memberi barang kesukaan warga membuatnya lebih akrab denganmu | 8 irisan 4 | Bersama hubungan. Kesukaan sudah ada sejak irisan 1 |
| 2640 | Nama warga muncul di atas kepala hanya kalau kamu sudah kenal, misalnya setelah mengobrol | 8 irisan 1 | Dikerjakan 2 Januari 2027, lihat `tahap-8.md` |
| 2641 | Warga yang pernah kamu tolong atau sakiti mengenalimu lagi | 8 irisan 4 | Bersama ingatan; siapa yang sudah kenal sudah dicatat sejak 2640 |
| 2642 | Kabar tentang pemain, baik atau buruk, pindah dari warga ke warga | 8 irisan 4 | Gosip sudah di rancangan irisan 4 |
| 2643 | Dua warga yang sering bersama jadi sahabat dan saling menolong | 8 irisan 4 | Bersama hubungan |
| 2644 | Warga yang pernah bertengkar saling menghindar atau menyindir | 8 irisan 4 | Bersama hubungan dan komentar pendek |
| 2645 | Warga berduka beberapa hari kalau sahabat atau keluarganya mati, dan kerja lebih lambat | 8 irisan 4 | Bersama emosi; keluarga dari tahap 10 |
| 2646 | Warga datang ke makam orang yang disayanginya | 8 irisan 6 | Digabung dengan "dimakamkan dan diziarahi keluarganya" yang sudah ada di rencana |
| 2647 | Warga yang kamu selamatkan mau membantu gratis sekali | 8 irisan 4 | Utang budi dicatat di ingatan besar yang tidak dipangkas |
| 2648 | Kalau kamu berbohong atau mencuri, warga itu menolak berdagang sementara | 8 irisan 4 | Bersama reaksi ke perbuatan pemain. Dagang tetap vanilla, hanya ditolak |
| 2649 | Kejadian kecil dilupakan pelan-pelan, yang besar diingat lama | 8 irisan 4 | Sudah di rancangan: ingatan memudar, yang terlemah dipangkas duluan, 512 ingatan per villager |
| 2650 | Orang tua menceritakan kejadian besar ke anaknya, jadi anak ikut tahu | 8 irisan 4 | Bersama gosip, dari orang tua ke anak |
| 2670 | Catatan kelahiran dan kematian desa: jumlah lahir, mati, dan penyebabnya, bisa dilihat di balai desa | 10 | Sebab kematian dari Rust (`death.rs`) sudah ada |
| 2671 | Daftar warga di balai desa: siapa tinggal di rumah mana, profesinya, dan keluarganya | 10 | Identitas villager sudah ada sejak tahap 8 |
| 2672 | Peta desa di dinding balai yang ikut berubah saat desa menambah rumah atau jalan | 10 | Bersama membangun desa |
| 2673 | Catatan kejadian desa: serangan zombie, kebakaran, dan bencana dengan tanggal dan korbannya | 10 | Bersama ingatan besar desa |
| 2674 | Papan orang hilang: warga yang hilang atau diculik, pemain bisa membantu mencari | 10 | Bersama penculikan dan tahanan |
| 2675 | Catatan panen dan stok: desa tahu berapa makanan yang disimpan dan berapa lama cukup | 10 | Bersama ekonomi |
| 2676 | Kas desa: pajak masuk, pengeluaran untuk bangunan, gaji penjaga, dan obat | 10 | Bersama uang perak |
| 2677 | Rapat warga di balai untuk memutuskan hal besar, misalnya membangun tembok atau pindah desa | 10 | Baru |
| 2678 | Sejarah desa: buku di balai tentang kapan desa berdiri, kepala desa dari masa ke masa, dan kejadian besar | 10 | Bersama 2673 |
| 2679 | Sensus musiman: tiap awal musim desa menghitung ulang warga yang lahir, pindah, dan mati | 10 | Bersama kalender dunia (tahap 8 irisan 6) |
| 2680 | Catatan pemain di balai: jasa dan kesalahanmu ke desa, dipakai warga untuk menentukan sikap | 10 | Bersama 2641 dan 2648 |
| 2681 | Pemilihan kepala desa tiap beberapa tahun; calon yang disukai dan jujur lebih mudah menang. Pemain tidak bisa jadi kepala desa | 10 | Memakai sifat jujur dan hubungan |
| 2682 | Kepala desa yang korup kadang mengambil kas desa; kalau ketahuan warga marah dan bisa menggantinya | 10 | Bersama 2676 dan 2681 |
| 2683 | Tiap desa punya aturan sendiri, misalnya larangan membawa senjata di pasar | 10 | Baru |
| 2684 | Pencuri atau yang berkelahi, pemain atau warga, kena denda atau kerja bakti | 10 | Bersama 2683 dan penjara |
| 2685 | Kerja bakti: warga gotong royong memperbaiki jalan, pagar, atau rumah | 10 | Bersama membangun desa |
| 2686 | Ronda malam: warga bergantian berjaga selain penjaga tetap | 8 irisan 5 | Bersama ronda penjaga |
| 2687 | Kepala desa meminta tolong pemain untuk urusan desa, dibayar atau mendapat kepercayaan | 10 | Baru |
| 2688 | Perjanjian antar desa: dagang, saling bantu, atau berselisih soal batas | 10 | Bersama karavan |
| 2689 | Kepala desa meninggal: desa berduka dan langsung memilih pengganti | 10 | Bersama 2645 dan 2681 |
| 2690 | Warga protes di balai kalau pajak terlalu mahal atau makanan kurang | 10 | Bersama 2675, 2676, dan 2677 |
| 2691 | Dua warga yang akrab lama-lama berpacaran, lalu menikah dengan acara kecil di desa | 10 | Pernikahan sudah di tahap 10. Pemain tidak menikah dan tidak punya anak |
| 2692 | Suami istri berbagi kerja: satu bekerja di luar, satu mengurus rumah, bisa bergantian | 10 | Bersama jadwal harian tahap 8 |
| 2693 | Suami istri bertengkar karena kurang makanan atau uang, lalu bisa berbaikan | 10 | Bersama hubungan dan kebutuhan |
| 2694 | Pasangan yang sering bertengkar bisa pisah rumah | 10 | Bersama 2693 |
| 2695 | Hamil dan melahirkan: perut membesar pelan, bidan membantu, ada risiko | 10 dan 9 | Kelahiran di tahap 10, bidan dan risikonya di tahap 9 |
| 2696 | Kadang lahir anak kembar | 10 | Bersama 2695 |
| 2697 | Orang tua yang bekerja menitipkan anak ke kakek nenek | 10 | Bersama 2599 dan jadwal |
| 2698 | Rumah dan barang orang yang meninggal turun ke anak atau pasangannya | 10 | Bersama daftar warga (2671) |
| 2699 | Anak yatim diasuh kerabat atau tetangga | 10 | Bersama 2698 |
| 2700 | Silsilah keluarga beberapa generasi bisa dilihat di balai desa | 10 | Bersama daftar warga (2671) dan sejarah desa (2678) |
| Mob mati tidak langsung menjatuhkan barang | Barang tetap di mayat. Mayat orang atau monster diperiksa dulu (tahan periksa tubuh) lalu barangnya muncul di panel sekitar ala PUBG. Hewan harus dipotong dulu, sederhana saja: kaki, badan, dan kepala masing-masing memberi sekian daging, kepala bisa dibuang atau jadi makanan babi. Config untuk kembali ke jatuh biasa | 11 | Permintaanmu 2 Januari 2027: "kayak asli tapi simple". Bersama jagal hewan di tahap 11 dan ambil barang ala PUBG |
| 2701 | Jatuh dan diangkat sesuai berat badan dan kekuatan: anak lebih ringan, orang gemuk lebih berat. Ramuan Strength membuat lebih kuat: mengangkat dan memanggul orang berat lebih mudah, pukulan lebih keras, bangun lebih cepat | 28a | Direvisi olehmu 2 Januari 2027. Angkanya diatur di Rust: Strength I menambah kekuatan angkat sekitar 30 persen, Strength II sekitar 60 persen |
| 2702 | Baju profesi ikut ragdoll: celemek, jubah, dan topi berkibar atau copot saat jatuh | 28a | Bersama model villager manusia (28a-1) |
| 2703 | Alat kerja di tangan villager terlempar saat ia ambruk | 28a | Bersama 2702 |
| 2704 | Villager yang sadar melindungi kepala dengan tangan sebelum menyentuh tanah | 28a | Refleks jatuh yang sudah ada untuk pemain dipakai juga |
| 2705 | Bangun pelan: mendorong badan dengan tangan dulu lalu berdiri, sambil meringis | 28a | Bersama 2704 |
| 2706 | Warga di dekatnya bisa menangkap orang yang pingsan sebelum jatuh | 8 | Bersama sifat penolong (Identity) |
| 2707 | Villager yang tidur gelisah bisa jatuh dari kasur | 8 | Bersama langkah istirahat dan mimpi buruk |
| 2708 | Pintu yang dibuka keras bisa membuat villager di baliknya terhuyung | 28a | |
| 2709 | Villager yang terlalu capek ambruk di tempat kerja, warga lain datang menolong | 8 | Bersama kebutuhan (needs) dan 2706 |
| 2710 | Mayat villager di jalan membuat warga berhenti, kaget, lalu memanggil penjaga | 8 | Bersama duka dan penjaga desa |
| 2721 | Sapi, kelinci, dan domba dikuliti dulu untuk kulit atau wol, baru dipotong | 11 | Bersama mob tidak langsung drop |
| 2722 | Darah hewan yang dipotong ditampung ember, bisa dibuang atau jadi pupuk | 11 | |
| 2723 | Sisa tulang jadi tepung tulang | 11 | |
| 2724 | Jeroan (hati, usus, jantung) bisa dimasak atau jadi makanan anjing | 11 | Bersama gizi makanan |
| 2725 | Bangkai yang lama dibiarkan dagingnya busuk, hanya untuk babi atau zombie | 11 | Bersama kesegaran item |
| 2726 | Pisau jagal lebih cepat dan memberi daging lebih banyak daripada pedang atau kapak | 11 | |
| 2727 | Villager tukang jagal memotong ternak warga dan menjual dagingnya | 11 | Bersama profesi muncul sendiri |
| 2728 | Dari mayat bandit atau zombie bisa ditemukan barang, surat, atau kunci | 11 | Bersama mob tidak langsung drop |
| 2729 | Sebagian barang tersembunyi di saku atau sepatu, butuh periksa lebih lama | 11 | |
| 2730 | Mayat yang sudah digeledah diberi tanda | 11 | |
| Aturan makanan | Makanan tidak punya tingkat matang atau keamanan. Hanya ada kategori basi: segar lalu basi | 11 | Keputusanmu 2 Januari 2027. Karena itu 2732 (daging setengah matang) tidak diambil |
| 2731 | Masak di wajan atau api unggun, dibalik, gosong kalau kelamaan | 11 | Tanpa tingkat matang, sesuai aturan makanan: hanya jadi atau gosong |
| 2733 | Roti dan daging matang lama-lama basi, lebih cepat di musim panas | 11 | Kategori basi dari aturan makanan |
| 2734 | Daging diasinkan atau diasap agar lebih lama basinya | 11 | Bersama 2733 |
| 2735 | Makanan di lumbung atau gudang sejuk lebih lama basinya | 11 | Bersama 2733 |
| 2736 | Satu villager memasak di rumah, keluarganya makan bersama | 8 | Bersama kebutuhan makan dan keluarga |
| 2737 | Bau daging panggang menarik hewan dan zombie dari jauh | 11 | |
| 2738 | Kelaparan bertahap: lemas, lalu kurus, lalu pingsan | 11 | Bersama fisiologi di Rust |
| 2739 | Makan terlalu banyak membuat jalan pelan dan mual | 11 | Bersama 2738 |
| 2740 | Tukang masak desa membuat sup, roti, dan pai dari bahan yang ada | 8 | Bersama profesi muncul sendiri |
| 2741 | Kabar duka menyebar: warga terdekat tahu duluan, yang lain lewat obrolan | 8 | Bersama gosip dan ingatan. Tanpa unsur agama, sesuai keputusan desain |
| 2742 | Keluarga berlutut dan menangis di dekat mayat, tidak mau meninggalkannya | 8 | Bersama takut melihat mayat (bd371d9) dan keluarga |
| 2743 | Dua warga memanggul ragdoll mayat ke kuburan desa | 8 | Bersama membawa tubuh |
| 2744 | Kuburan desa: warga menggali lubang dan memasang nisan bertuliskan nama | 8 | Nama dari Identity |
| 2745 | Barang dan rumah almarhum jatuh ke keluarganya | 8 | Sama dengan 2698 |
| 2746 | Rumah tanpa ahli waris dibiarkan, lalu diisi pendatang baru | 8 | Bersama 2745 |
| 2747 | Profesi yang ditinggal diisi warga lain atau murid magangnya | 8 | Bersama profesi muncul sendiri |
| 2748 | Kalau matinya karena luka, penjaga mencari pelakunya dari saksi | 8 | Bersama WOUNDED_BY dan 2749 |
| 2749 | Warga yang melihat pembunuhan ingat pelakunya, termasuk pemain | 8 | Bersama ingatan per villager |
| 2750 | Warga yang melihat mayat mimpi buruk dan susah tidur beberapa malam | 8 | Bersama takut melihat mayat dan 2707 |
| 2751 | Penjaga patroli malam keliling desa membawa obor | 8 | Bersama jadwal dan cahaya dinamis tahap 16 |
| 2752 | Lonceng desa dibunyikan saat bahaya, warga masuk rumah | 8 | Bersama langkah sembunyi |
| 2753 | Penjaga bisa terluka dan dirawat seperti warga lain | 8 | |
| 2754 | Penjaga berlatih bertarung di siang hari | 8 | |
| 2755 | Pos jaga di pintu masuk desa | 8 | |
| 2756 | Penjaga bisa capek dan lengah kalau jaga terlalu lama | 8 | Bersama kebutuhan (needs) |
| 2757 | Warga yang berani bisa direkrut jadi penjaga | 8 | Bersama sifat berani (Identity) |
| 2758 | Penjara desa untuk pelaku yang tertangkap | 8 | Bersama tali dan borgol |
| 2759 | Hadiah untuk yang menangkap buronan | 8 | Bersama 2748 dan 2749 |
| 2760 | Penjaga korup bisa disuap | 8 | Bersama sifat jujur (Identity) |
| 2769 | Suara beliung bergema di gua dan menarik mob dari lorong lain | 5 | Bersama indra zombie (pendengaran) |
| 2770 | Villager penambang turun bersama, memasang obor, dan menjual hasilnya ke bank | 8 | Bersama profesi muncul sendiri (penambang) |
| 2772 | Tenggelam bertahap | 6 | Bersama napas dan oksigen di fisiologi |
| 2775 | Mayat mengapung, hanyut, lalu terdampar | 28a | Bersama ragdoll di air |
| 2776 | Nelayan desa | 8 | Bersama profesi muncul sendiri |
| 2780 | Villager membangun dan memperbaiki jembatan | 8 | Bersama pembangun (Builders) |
| 2781 | Petir menyambar pohon atau rumah kayu dan membuat kebakaran | 16 | Bersama efek visual dunia |
| 2782 | Api menjalar dari rumah ke rumah, warga membuat antrean ember untuk memadamkan | 8 | Bersama 2781 dan lonceng bahaya (2752) |
| 2783 | Warga yang terjebak api mendapat luka bakar di bagian tubuh yang kena | 6 | Luka bakar per bagian yang sudah ada |
| 2784 | Sungai meluap di musim hujan, sawah dan rumah dekat air kebanjiran | 16 | Bersama musim |
| 2787 | Gotong royong memperbaiki rumah dan jalan sesudah bencana | 8 | Bersama pembangun (Builders) |
| 2788 | Warga yang rumahnya hancur menumpang di rumah tetangga atau balai desa | 8 | Bersama 2746 |
| 2789 | Desa tetangga mengirim makanan dan tukang kalau hubungannya baik | 8 | Bersama hubungan antar desa |
| 2790 | Desa yang pernah kebanjiran membangun rumah baru di tempat lebih tinggi | 8 | Bersama simpanan per desa (Villages) |
| 2793 | Sekolah desa: anak belajar di rumah guru pagi hari, yang bolos dicari orang tuanya | 8 | Bersama jadwal |
| 2794 | Anak yang lebih besar membantu orang tua di sawah, kandang, atau bengkel | 8 | Bersama langkah kerja |
| 2795 | Anak iseng mencuri buah atau mengganggu hewan, dimarahi kalau ketahuan | 8 | |
| 2796 | Anak tidak mau keluar malam dan menempel orang tua saat badai | 8 | Bersama takut (needs) |
| 2797 | Tinggi badan, suara, dan kekuatan berubah pelan seiring umur | 28a | Bersama umur di Identity dan 2701 |
| 2798 | Anak meniru gerakan profesi orang tuanya saat bermain | 28a | Bersama animasi kerja villager |
| 2799 | Warga dewasa melindungi anak kalau ada bahaya di dekatnya | 8 | Bersama sifat berani |
| 2800 | Anak yatim diasuh kerabat atau tetangga | 8 | Sama dengan 2699 |
| 2801 | Hari pasar seminggu sekali di alun-alun, desa tetangga ikut datang | 8 | Bersama jadwal dan hubungan antar desa |
| 2802 | Harga bisa ditawar: pedagang pelit susah turun, yang ramah memberi diskon | 8 | Bersama sifat (Identity) |
| 2803 | Barang langka di desa harganya naik, yang melimpah turun | 8 | Bersama bank dan gudang desa |
| 2804 | Pedagang keliling membawa gerobak atau kuda antar desa dengan rute tetap | 8 | |
| 2805 | Pedagang keliling bisa dirampok, pemain bisa dibayar jadi pengawal | 8 | Bersama 2804 |
| 2806 | Hasil panen disimpan bersama di gudang desa untuk musim sulit | 8 | Bersama simpanan per desa |
| 2807 | Warga bisa berutang ke pedagang, yang tidak membayar dicap buruk | 8 | Bersama reputasi |
| 2808 | Pedagang nakal menjual barang rusak, ketahuan membuat reputasinya jatuh | 8 | Bersama sifat jujur |
| 2810 | Desa yang sering berdagang lama-lama punya jalan batu menggantikan jalan setapak | 8 | Bersama pembangun (Builders) |
| 2812 | Penyakit bergejala bertahap: lemas, lalu batuk atau demam, lalu sembuh atau makin parah. Ikut menentukan sampai umur berapa seseorang hidup | 8 | Tambahanmu 2 Januari 2027. Bersama umur takdir humanoid dan fisiologi di Rust |
| 2815 | Tabib desa meracik obat dari tanaman, tiap penyakit butuh bahan berbeda. Tabib punya tingkat kemampuan, dari yang sakti sampai yang gadungan | 8 | Tambahanmu 2 Januari 2027. Bersama profesi muncul sendiri dan tanaman obat |
| Tongkat pemeriksa NPC | Item khusus yang hanya didapat di mode kreatif. Diarahkan ke NPC, menampilkan kriterianya: nama, umur, sifat, kebutuhan, penyakit, tingkat kemampuan, dan lain-lain | 8 | Idemu 2 Januari 2027. Lanjutan dari `/bodysim folk watch` |
| 2821 | Anjing warga menggonggong kalau ada orang asing atau zombie di malam hari | 8 | Bersama indra hewan |
| 2822 | Kucing desa tinggal di rumah, mengusir tikus, dan kabur kalau dikejar anak | 8 | |
| 2823 | Peternak memberi pakan tiap pagi, ternak yang lapar kurus dan jarang beranak | 8 | Bersama profesi dan jenis kelamin hewan |
| 2824 | Sapi atau ayam bisa sakit, menular ke kandang, dagingnya tidak layak | 11 | Bersama 2812 dan kategori basi |
| 2825 | Pagar rusak membuat ternak keluyuran, warga berkeliling mencarinya | 8 | |
| 2826 | Bandit mencuri ternak di malam hari, penjaga mengejar pelakunya | 8 | Bersama saksi dan penjaga (9fa0579) |
| 2827 | Warga sedih kalau hewan peliharaannya mati, bisa dikubur di belakang rumah | 8 | Bersama berduka (2742) |
| 2828 | Anjing galak atau serigala menggigit, luka gigitan perlu dibersihkan | 6 | Bersama luka dan infeksi |
| 2829 | Ternak dijual di hari pasar, harganya ikut umur dan gemuknya | 8 | Bersama hari pasar (2801) |
| 2830 | Anak hewan mengikuti induknya dan tumbuh pelan-pelan | 28a | Bersama jenis kelamin hewan |
| 2831 | Reputasi pemain per desa: membantu warga menaikkannya, mencuri atau menyakiti menurunkannya | 8 | Bersama saksi (9fa0579) dan simpanan per desa |
| 2832 | Desa tetangga sudah mendengar soal pemain sebelum ia datang | 8 | Bersama kabar menyebar (98625a7) |
| 2833 | Reputasi baik: warga menyapa duluan, memberi makanan, atau mengajak mampir | 8 | |
| 2834 | Reputasi jelek: pintu ditutup, pedagang menolak, penjaga mengawasi | 8 | |
| 2835 | Warga yang pernah ditolong membalas, misalnya menolong pemain yang terluka | 8 | Bersama perban oleh villager (d0470dc) |
| 2836 | Satu dua warga bisa jadi sahabat: obrolan lebih panjang dan info rahasia | 8 | |
| 2837 | Warga yang keluarganya disakiti pemain menaruh dendam dan bisa menyerang diam-diam | 8 | Bersama keluarga (Kin) |
| 2838 | Reputasi jatuh bisa dipulihkan pelan dengan kerja untuk desa atau membayar denda | 8 | |
| 2839 | Warga yang percaya menitipkan barang atau surat untuk dikirim ke desa lain | 8 | |
| 2840 | Anak-anak meniru pemain saat bermain kalau ia terkenal di desa itu | 8 | Bersama 2798 |
| 2841 | Warga menyalakan lilin atau lentera saat gelap dan mematikannya sebelum tidur | 8 | Bersama cahaya dinamis tahap 16 |
| 2842 | Warga mengunci pintu di malam hari, pemain harus mengetuk dan menunggu dibukakan | 8 |  |
| 2843 | Warga yang punya pekerjaan penting atau sedang sedih begadang di dapur atau teras | 8 | Bersama berduka (2742) |
| 2844 | Suara mendengkur terdengar dari luar rumah, ada yang mengigau memanggil nama | 8 | Nama dari Identity |
| 2845 | Ledakan, teriakan, atau gonggongan membangunkan warga, lalu mereka mengintip dari jendela | 8 | Bersama mimpi buruk (8aa9b30) |
| 2846 | Ronda malam: warga bergantian jaga pos dengan kentongan | 8 | Bersama 2751 dan 2755 |
| 2847 | Bandit menyelinap ke rumah yang pintunya tidak dikunci | 8 | Bersama 2842 |
| 2848 | Pengembara atau warga miskin tidur di emperan atau di atas jerami | 8 | Bersama 2866 |
| 2849 | Warga bangun bertahap: ada yang langsung kerja, ada yang bermalas-malasan | 8 | Bersama sifat rajin (Identity) |
| 2850 | Warga yang tidurnya terganggu berjalan lebih pelan dan mudah marah besoknya | 8 | Bersama kebutuhan lelah |
| 2851 | Rumah dibangun bertahap: fondasi, dinding, atap, lalu pintu dan jendela, tiap tahap terlihat | 8 | Bersama pembangun (Builders) |
| 2852 | Villager tukang kayu dan batu membangun dan memperbaiki rumah warga | 8 | Bersama profesi muncul sendiri |
| 2853 | Warga mengumpulkan kayu dan batu dulu, pembangunan berhenti kalau bahan habis | 8 |  |
| 2854 | Rumah tua pelan-pelan rusak: bocor, pintu macet, perlu diperbaiki | 8 |  |
| 2855 | Keluarga yang makin besar menambah kamar atau lantai | 8 | Bersama keluarga (Kin) |
| 2856 | Tukang bisa jatuh dari atap atau kejatuhan balok | 8 | Bersama luka dan ragdoll |
| 2857 | Warga membayar tukang dengan uang atau barang, pemain juga bisa menyewa | 8 | Bersama bank |
| 2858 | Gaya rumah ikut biome: gurun, salju, dan hutan punya bentuk sendiri | 8 | Bersama model rumah beragam |
| 2859 | Warga bergotong royong membangun balai desa, sumur, dan gudang bersama | 8 | Bersama 2787 |
| 2860 | Rumah yang lama kosong ditumbuhi tanaman dan jadi sarang mob | 8 | Bersama 2746 |
| Model rumah beragam | Rumah villager punya banyak model dan desain, dari 1 sampai paling tinggi 5 lantai, juga menara dan bentuk bangunan lain | 8 | Idemu 2 Januari 2027. Bersama 2851, 2855, dan 2858 |
| 2866 | Warga kaya berbaju rapi dan berwarna, yang miskin lusuh dan bertambal | 28a | Bersama model villager manusia (28a-1) |
| 2874 | Pelanggar aturan desa didenda uang atau kerja bakti | 8 | Bersama aturan desa di rencana lama |
| 2875 | Kepala desa korup menaikkan pajak, lama-lama warga protes | 8 | Sama dengan 2690. Pemain tetap tidak bisa jadi kepala desa |
| 2878 | Dua warga yang berselisih soal tanah atau utang diadili kepala desa | 8 | Bersama 2807 |
| 2880 | Warga yang tidak suka pemimpinnya pindah ke desa lain | 8 | Bersama 2746 |
| Tukang jalan dan bahan jalan | Villager tukang jalan merawat dan memperbaiki jalan desa. Bahan jalan beragam, tidak selalu jalan tanah kuning bawaan: tanah liat, kerikil, batu, cobblestone, dan lainnya sesuai biome dan kekayaan desa | 8 | Idemu 2 Januari 2027. Bersama 2810 |
| 2881 | Kaki yang lama cedera membuat warga berjalan dengan tongkat, pelan dan pincang | 28a | Bersama cacat setelah dihidupkan lagi dan kruk yang sudah ada di rencana |
| 2882 | Warga buta hafal jalan desanya, meraba dinding, dan mudah tersesat di tempat baru | 8 | Bersama mata hilang di luka |
| 2883 | Warga buta dituntun anjing peliharaannya | 8 | Bersama 2821 |
| 2884 | Warga yang tidak bisa bicara memakai isyarat tangan, gelembung obrolannya jadi ikon | 8 |  |
| 2885 | Warga yang kehilangan kaki pindah ke kerja duduk, seperti penjahit atau juru tulis | 8 | Bersama profesi muncul sendiri |
| 2886 | Keluarga membuat tanjakan atau memindahkan kasur ke lantai bawah | 8 | Bersama 2855 dan keluarga (Kin) |
| 2887 | Anak atau pasangan membantu makan, mandi, dan berjalan | 8 | Bersama keluarga (Kin) |
| 2888 | Warga cacat pelan-pelan mahir memakai tangan yang tersisa atau alat bantu | 8 |  |
| 2889 | Sebagian warga kasihan, sebagian mengejek, tergantung sifatnya | 8 | Bersama sifat (Identity) |
| 2890 | Pemain yang kehilangan tangan atau mata harus menyesuaikan cara main dan alatnya | 6 | Sebagian sudah ada (satu tangan, prostetik); sisanya digabung di sana |
| Aturan inti: simulasi latar belakang | Dunia tetap hidup di luar jangkauan pemain. Desa yang chunk-nya tidak dimuat tetap disimulasikan kasar di Rust: proyek jalan antar desa tetap maju dan potongan yang sudah jadi dipasang saat chunk dimuat, pedagang keliling, kabar antar desa, umur, panen, dan serangan. Jarak desa vanilla sekitar 300 sampai 700 blok, jadi tanpa ini dua desa hampir tidak pernah bertemu | 8 | Keputusanmu 2 Januari 2027. Bersama tingkat simulasi T1 sampai T4 dan simpanan per desa (Villages) |
| 2891 | Bekal perjalanan: roti kering, air di kantong kulit, perban di tas; tas penuh membuat jalan berat | 10 |  |
| 2892 | Di hutan lebat atau kabut kompas dan peta jadi penting, tanpa itu mudah berputar-putar | 16 | Bersama kabut pagi |
| 2893 | Pemain menggambar peta pelan-pelan dari tempat yang sudah dilewati | 10 |  |
| 2894 | Warga bisa ditanya jalan ke desa lain, jawabannya kadang salah kalau ia tidak tahu | 8 | Bersama simulasi latar belakang |
| 2896 | Pasang tenda dan api unggun untuk istirahat, tidur di alam terbuka mudah terbangun | 10 | Bersama 2845 |
| 2897 | Desa besar punya penginapan: bayar untuk tidur aman dan makan | 8 |  |
| 2898 | Pemain bisa ikut rombongan pedagang agar lebih aman di jalan | 8 | Bersama 2804 |
| 2899 | Papan penunjuk arah dan tugu batu di persimpangan antar desa | 8 | Bersama 2810 dan tukang jalan |
| 2900 | Jurnal perjalanan otomatis: tempat yang dikunjungi, orang yang ditemui, kejadian penting | 10 |  |
| 2901 | Desa yang lama tidak dikunjungi tetap menambah rumah, warga, dan ladang | 8 | Dari simulasi latar belakang |
| 2902 | Warga bercerita apa yang terjadi selama pemain pergi: siapa lahir, siapa meninggal | 8 | Bersama kabar menyebar (98625a7) |
| 2903 | Umur terus berjalan: anak kecil sudah besar saat pemain kembali, yang tua bisa sudah meninggal | 8 | Bersama umur di Identity |
| 2904 | Musim dan panen tetap jalan walau chunk tidak dimuat | 8 | Dari simulasi latar belakang |
| 2905 | Desa jauh bisa diserang bandit atau zombie, hasilnya dihitung kasar | 8 | Dari simulasi latar belakang |
| 2906 | Rumah pemain yang lama kosong dan tidak dikunci bisa dibobol | 8 | Bersama 2842 dan 2847 |
| 2907 | Ternak pemain yang tidak diurus kurus, kabur, atau mati | 8 | Bersama 2823 |
| 2908 | Mayat yang ditinggal tetap membusuk sampai tulang walau pemain jauh | 6 | Bersama pembusukan yang sudah ada |
| 2909 | Hubungan antar desa bisa membaik atau memburuk saat pemain tidak ada | 8 | Bersama hubungan antar desa |
| 2910 | Warga yang kenal pemain menitip surat di penginapan atau kotak surat rumahnya | 8 | Bersama 2839 |
| 2911 | Jejak kaki hewan dan orang bisa dilacak | 16 | Bersama efek visual dunia |
| 2912 | Hewan atau orang yang terluka meninggalkan jejak darah yang bisa diikuti | 6 | Bersama darah di tanah yang sudah ada |
| 2915 | Jebakan untuk menangkap hewan buruan | 11 | Bersama jagal hewan |
| 2916 | Serigala berburu berkawanan | 28b | Bersama taktik mob di Rust |
| 2918 | Villager pemburu desa | 8 | Bersama profesi muncul sendiri |
| 2919 | Musim kawin hewan | 8 | Bersama jenis kelamin hewan dan musim |
| 2923 | Minecart yang kencang menabrak tubuh sampai terpental sesuai kecepatannya | 28a | Bersama ragdoll dan luka benturan |
| 2924 | Tubuh yang kena ledakan terlempar sampai membentur dinding, luka benturnya ikut dihitung | 28a | Bersama luka benturan di Rust |
| 2925 | Mayat bisa saling menindih dan menumpuk secara fisik, tidak tembus | 28a | Bersama solver ragdoll |
| 2926 | Kaku mayat: mayat lama kaku, saat diangkat posenya tidak lemas lagi | 6 | Bersama pembusukan dan memanggul (Carry) |
| 2928 | Orang yang kakinya tersangkut sanggurdi terseret kuda yang berlari | 28a | Bersama ragdoll |
| 2941 | Mob buta mengejar arah suara langkah, berjalan jongkok membuatnya kehilangan jejak | 5 | Bersama indra zombie (pendengaran) dan mata rusak (Undead.unseen) |
| 2943 | Mob buta menyerang membabi buta ke arah suara terakhir | 5 | Bersama 2941. Sekarang mob buta hanya melepas target yang lebih jauh dari 2,5 blok |
| 2944 | Yang tuli tidak mendengar teriakan, lonceng, atau langkah dari belakang | 5 | Bersama telinga di luka dan pendengaran pemain |
| 2945 | Melempar batu atau barang membuat mob yang tidak melihat menoleh ke arah bunyinya | 5 | Bersama 2941 |
| 2949 | Mata butuh waktu menyesuaikan saat masuk gua atau keluar ke terang | 16 | Sama dengan mata menyesuaikan di malam.md |
| 2950 | Anjing dan kucing lebih peka bau dan suara, tahu ada mob sebelum warga | 8 | Bersama 2821 |
| 2959 | Kerja bakti bersih-bersih desa seminggu sekali | 8 | Bersama gotong royong (2787) |
| 2960 | Kotoran ternak dikumpulkan jadi pupuk untuk ladang | 8 | Bersama 2722 dan petani |
| 2971 | Mood harian: senang, biasa, sedih, atau kesal, terlihat dari cara jalan dan wajah | 8 | Bagian emosi. Bersama kebutuhan (needs) dan model wajah villager |
| 2972 | Warga yang lama kesal bisa membentak orang atau membanting barang | 8 | Bagian emosi |
| 2973 | Pasangan cemburu kalau pasangannya sering mengobrol dengan orang lain | 8 | Bagian emosi. Bersama keluarga (Kin) |
| 2974 | Warga yang keluarganya pindah desa sering melamun dan menanyakan kabar | 8 | Bagian emosi. Bersama 2880 |
| 2975 | Pesta atau panen bagus membuat mood satu desa naik | 8 | Bagian emosi |
| 2976 | Kerja terus tanpa istirahat membuat warga mudah marah dan salah kerja | 8 | Bagian emosi. Bersama kebutuhan lelah |
| 2977 | Warga yang ketahuan mencuri atau gagal berjalan menunduk dan menghindar | 8 | Bagian emosi |
| 2978 | Warga yang karyanya dipuji bekerja lebih semangat | 8 | Bagian emosi |
| 2979 | Desa yang sering diserang warganya jadi mudah panik | 8 | Bagian emosi. Bersama takut (needs) dan ingatan bencana |
| 2980 | Satu warga yang sedih atau senang memengaruhi orang di sekitarnya | 8 | Bagian emosi. Bersama kabar menyebar |
| Jenis kelamin hewan | Semua hewan punya jantan dan betina, tetap per hewan (dunia lama mendapat yang acak tapi tetap). Modelnya beda terlihat (misalnya ayam jago dan betina, sapi jantan bertanduk besar, domba dan kambing jantan bertanduk). Kawin butuh jantan dan betina. Jantan lebih galak melindungi kawanan, betina melindungi anak | 28a dan AI hewan Rust | Permintaanmu 2 Januari 2027. Model digabung dengan rombak animasi semua mob (28a), perilaku dengan keputusan hewan di Rust (K3 irisan 13 sampai 15). Disimpan di entity |
| Profesi muncul sendiri | Profesi muncul dari kebutuhan desa dan sifat warga. Desa kurang makanan: warga rajin jadi petani lalu membuka dan membangun sawah sendiri (mencangkul, mengalirkan air, pagar, gubuk). Desa butuh batu atau bijih: seseorang membuka tambang sendiri (pintu tambang, penyangga, rel, gudang). Begitu juga peternak membuat kandang, nelayan membuat dermaga, penebang mengelola hutan. Dikerjakan bertahap dengan animasi seperti warga membangun rumah | 10 | Permintaanmu 2 Januari 2027. Digabung dengan warga membangun (`warga-membangun.md`, tahap 8 rancangan bangun sudah jadi duluan), penambang, dan catatan panen desa (2675). Sifat dan kebutuhan dari tahap 8 memilih siapa yang mengambil profesi |
| Siang dan malam lebih panjang | Siang 1 jam dan malam 30 menit waktu nyata (config `dayMinutes`, `nightMinutes`) | 8 | Jam dan kebutuhan villager ikut sejak 2 Januari 2027. Pemulihan luka, kalender (4 musim x 30 hari), dan fase bulan menyusul saat tahapnya |
| Tombol berganti per adegan, dengan roda kalau masih ganda | Kalau satu tekanan di satu adegan masih punya lebih dari satu arti untuk yang dibidik, tahan tombolnya untuk membuka roda pilihan kecil seperti roda pegangan G; HUD selalu menunjukkan arti tombol saat itu | H (lanjutan) | Permintaanmu 2 Januari 2027. Bentrok yang ada sudah direkap dan dibetulkan di `tombol.md` |

## Kalau bertabrakan

| Hal | Teks yang bertentangan | Yang berlaku |
|---|---|---|
| Urutan kerja | A-11, L1-45, L3, L4 punya urutan sendiri | Tabel di atas |
| Info tubuh di HUD | A-8 menampilkan organ dan angka, L1-1 tidak | Hanya yang terasa dan terlihat. Detail dari hasil pemeriksaan (`L1-1`) |
| Animasi FPP | A-7 membuat animasi FPP sendiri, L3 satu sumber pose | Satu pose untuk FPP dan TPP, badan penuh terlihat di FPP (`L3`) |
| Uang | L1-24 dan L1-36 memakai emerald, emas, dan diamond | Koin perak untuk semua harga, iuran BPJS, dan upah (`L3-9`). Tingkat kekayaan BPJS tetap naik kalau villager melihat emas, diamond, atau netherite |
| Ambulans | L1-25 kendaraan bersirine, L3 kereta kuda | Kereta kuda dengan lonceng (`L3-4.26`, `L3-7.137`) |
| Tulisan nisan | L1-31 cuma tanggal, L3 dan L4 pakai nama | Nama dan tanggal, pesan boleh ditambah (`L3-4.5`, `L4-124`) |
| Zombie dan cahaya | L3-7.95 obor membuat zombie mundur, L4-10 cuma ragu | Zombie ragu dan melambat, tidak kabur. Hewan liar tetap mundur |
| Zombie yang luka | L3-7.82 bisa kabur, L4-90 terus maju | Zombie tidak pernah kabur karena luka. Mob lain bisa |
| Jenis zombie | - | Tidak ada zombie raksasa atau varian baru (`L4-1`) |
| Penentu ragdoll | A-9 dihitung di client, L4-183 server menentukan posisi akhir | Server menentukan posisi akhir, client menghaluskan di antaranya |
| Jumlah langkah ragdoll | Sekarang 8, 5, atau 3 per tick menurut jarak, L4-183 minta 8 sampai 16 | 8 sampai 16 di dekat pemain, lebih sedikit kalau jauh atau komputer berat |
| Suhu | L1-26 mengukur suhu badan, L3 tanpa suhu dari cuaca | Demam tetap ada. Cuaca tidak memengaruhi tubuh hidup; uap napas dan menggigil hanya tampilan. Dingin tetap memperlambat busuknya mayat dan potongan tubuh |
| Klik kanan item medis | Sekarang langsung dipakai, L4-130 membuka layar tubuh | Tahan klik kanan membuka layar tubuh, begitu tahap 6 jadi |
| Cacat setelah respawn | L1-14 minta ditanyakan | Tetap ada, bisa dimatikan. Sudah kamu putuskan |
| Shader pack | L1-7 dan L4 minta peringatan, deteksi Iris/Oculus, dan peta normal/specular | Semua dibuang. Efek harus bagus di render vanilla, dan mod tidak crash kalau Iris terpasang (L5 b.715) |
| Tersandung | L3-7.16 dan teks L1, L4: mayat dan barang membuat jatuh | Hanya benda diam (batu, akar, tepi blok, tangga, lubang, pagar rendah). Mayat, potongan, mob, dan barang terdorong; yang lewat cuma limbung. Benda yang terjepit dihitung diam (L5 b.708) |
| HP | L1-1 menerjemahkan HP vanilla, mob memakai HP | Tidak ada HP. Mati hanya dari otak, jantung, darah habis, napas berhenti, atau organ vital. Mob mod lain tanpa data tubuh tetap memakai HP dan dicatat di log (L6 b.223, b.407) |
| Batas waktu tick | L1-4 minta 2 md | Target 8 md untuk seluruh mod, batas keras 20 md (L5 b.329) |
| VRAM | L1-7 minta 512 MB | Bawaan sekitar 2 GB di dGPU (L5 b.715) |
| Voice chat | L3 memberi opsi Simple Voice Chat | Voice chat sendiri saja, setelah fisika suara stabil (L5 b.491) |
| Ingatan dan hubungan villager | L5 menyebut 50-100 dan 500 ingatan, 250 hubungan. L9 minta 256 ingatan dan 128 hubungan | 512 ingatan dan 128 hubungan, dalam jatah 32 KB per villager (dinaikkan dari 24 KB pada 2 Januari 2027) (L9 b.414). Bisa diatur |
| Ukuran data dunia di disk | L5 b.335 minta batas 5 GB per dunia | Keputusan 2 Januari 2027: tanpa batas ukuran di disk, tetap disimpan ringkas. Gantinya peringatan: saat membuat dunia baru dan saat pertama membuka dunia lama dengan mod ini, tampil pemberitahuan bahwa data dunia makin besar seiring waktu, dengan perkiraan pertumbuhannya. Ukuran data mod dunia itu sekarang terlihat di layar config dan `/bodysim data`. RAM dan VRAM tetap ikut batas yang berlaku. Jalan sejak 2 Januari 2027: pesan sekali per dunia ke pemilik atau operator saat masuk (dicatat di `data/realhumancraft_told.txt`), dan `/bodysim data` menambahkan ukuran file mod di disk termasuk cadangan. Angka pertumbuhan di pesan (32 KB per villager) dicek lagi saat data villager tahap 8 jadi |
| Jarak tingkat AI | L5 memakai 96 dan 192 blok, L9 48 dan 128 blok | T1 sampai 48, T2 sampai 128, T3 lebih jauh, T4 tidak dimuat (L9 b.404) |
| Kelistrikan | L8 b.129 sederhana, L8 b.153 lengkap | Lengkap; yang sederhana jadi lapisan dasarnya |
| "Dikerjakan sekarang" di listrik dan air | Judul L8 b.153 dan b.285, tapi L8 b.346 menaruhnya di tahap 22-28 | Tahap 22 sampai 28 |
| Hitungan listrik dan air | L8 minta 3-5 md | Di thread Rust terpisah. Bagian di server tetap masuk target 8 md, batas keras 20 md |
| Cadangan CPU kalau GPU gagal | GPU wajib, L7 b.87 dan b.105 | Di client hanya sementara lalu kembali ke GPU. Server tanpa GPU jalan di CPU dengan peringatan |
| Golden apple | L6 luka hanya sembuh lewat pengobatan, L7 b.34 menyembuhkan semua | **Jadi 2 Januari 2027 (`Regrowth.java`, `HealingMixin`):** Instant Health (diminum, splash, lingering, atau lewat perintah) menumbuhkan satu anggota yang hilang; enchanted golden apple menyembuhkan luka, tulang, organ, darah, infeksi, racun, dan bekas luka, lalu menumbuhkan semua anggota. Tumbuh dari pangkal ke ujung, satu bagian tiap detik, prostetik di bagian itu lepas jadi barang, dan cangkokan di bagian itu hilang. Undead tidak. Config server `magicHealing` (bawaan menyala) mematikannya untuk dunia realistis. Tes `healingGrowsOneLimbBackAndAnEnchantedAppleEverything`. Belum: animasi tumbuh yang membesar pelan (sekarang muncul per bagian), dan yang sedang tumbuh tidak dilanjutkan sesudah server dimulai ulang. Direvisi 2 Januari 2027: golden apple biasa menyembuhkan seperti ramuan healing saja, tanpa menumbuhkan anggota tubuh. Ramuan healing menumbuhkan satu anggota yang hilang per ramuan. Enchanted golden apple mengembalikan semuanya, termasuk semua anggota yang putus. Bisa dibuat realistis di config |
| Dagang villager | Menu vanilla, L9 b.354 menyembunyikannya | Menu vanilla dipakai sampai ekonomi perak dan stok nyata jadi, lalu disembunyikan |
| Bahasa suara | L5: tanpa suara bicara bawaan, L8 b.39 pengumuman Jepang | Hanya pengeras suara desa yang berbahasa Jepang, bisa dimatikan |
| Lama perpindahan animasi | L9 b.323 150-400 md, b.368 150-300 md | 150-300 md, memenuhi keduanya |
| Tahan klik kanan | Item medis membuka layar tubuh, senjata lempar membidik | Tergantung item yang dipegang |
| Satu tombol, beberapa aksi | L5-32 melarang bentrok dalam konteks yang sama | Berlaku untuk semua tombol mod dan semua tahap: sedikit tombol, fungsinya berganti menurut keadaan (item, yang dilihat, kondisi tubuh, bertarung, dicengkeram). Fitur baru memakai sistem ini dulu sebelum menambah tombol. Yang jalan adalah aksi yang syaratnya terpenuhi; kalau ada beberapa, yang paling mendesak menang. G adalah tombol aksi, urutannya: turunkan tubuh yang sedang dibawa, cabut panah di badan sendiri, seret atau panggul tubuh yang dilihat, usap darah di muka. Tiap aksi tetap bisa diberi tombol sendiri di Controls. HUD menampilkan aksi yang akan jalan. Yang dihitung bentrok hanya aksi yang bisa aktif bersamaan tanpa urutan prioritas |
| Suara | Mod akan dijual | Hanya suara yang boleh dijual dan disebar ulang, dicatat di `SOUNDS_LICENSE.md`. Yang meragukan ditanyakan (L5 b.722) |

## Satu sistem, beberapa prompt

| Sistem | Semua bagiannya |
|---|---|
| Menyeret dan mengangkat tubuh | L1-20, L3-7.4, L3-7.105, L3-7.139, L3-7.140, L4-65, L4-128 |
| Potongan tubuh dan menyambungnya | A-6C, L3-7.33, L4-25, L4-47, L4-48, L4-53, L4-55, L4-56 |
| Pembusukan mayat | L1-31, L3-7.23, L3-7.36, L4-12, L4-29, L4-77 |
| Rontgen dan alat periksa | L1-26, L3-4.1, L3-4.3, L3-4.24, L3-7.117, L4-107, L4-117 |
| Riwayat pasien | L1-13, L1-27, L3-4.2, L4-144, L4-146 |
| Golongan dan kantong darah | L3-7.129, L3-7.130, L4-57, L4-101 |
| Infeksi zombie | A-5B, L1-29, L4-13, L4-16 sampai L4-23, L4-92 |
| Darah di layar dan di tangan | L3-7.29, L3-7.43, L4-50, L4-51 |
| Semburan arteri | A-10, L3-3, L4-35, L4-58, L4-181. Dasarnya sudah jadi di tahap 1 |
| Ragdoll XPBD | A-9, L4-183. **Penghitung yang ada sekarang sudah XPBD**, jadi diperluas, tidak ditulis ulang |
| Orang jatuh dari luka, lalu limbung | L1-12, L3-1, L3-7.17, L3-7.18. Dasarnya sudah jadi di tahap 1 |
| Triase | L1-38, L3-7.127 |
| Menyerah, diikat, dan penjara | L3-7.83, L3-7.96, L3-8.1, L4-168 |

## Kode yang sudah jadi dan kena koreksi

Hasil pencarian di kode pada 29 Desember 2026. Yang termasuk K1 sudah dibetulkan.

| Koreksi | Yang kena | Tahap |
|---|---|---|
| Tanpa HP | `Vitals.apply` menulis kondisi tubuh ke HP dan membunuh lewat `hurt`; `Injuries.onDamage` masih meneruskan damage vanilla (pukulan seharga HP penuh langsung membunuh, dan mob selain pemain mati karena HP habis); juga `Fallen`, `Tumbles`, `Scrapes`, `Hitboxes`, `Limbs`, `Undead`, `Bodies`, `Ghost`, `Gait`, `BodySimCommand` | K2 |
| Satu render FPP dan TPP | `Senses.onHand` masih memakai tangan FPP vanilla | K2 |
| AI mob | `Undead.java` dan `Paths.java`: Rust memilih tujuan, tapi jalan dan sasaran masih lewat goal dan navigasi vanilla. Mob selain zombie sepenuhnya vanilla | K3 |

## Yang perlu kamu putuskan

Tidak ada yang menghalangi K1 dan tahap 6.

| Kapan | Pertanyaan | Usulanku |
|---|---|---|
| Kapan saja | Tes server dua pemain butuh persetujuan EULA Minecraft | Balas "aku setuju EULA Minecraft" |
| Tahap 5 | A-5B: infeksi setelah 3 gigitan. L4-13: tiap gigitan punya peluang. Pakai yang mana? | Tiap gigitan punya peluang, gigitan ketiga yang tidak diobati pasti menular |
| Tahap H | Daftar semua tombol dan bentroknya sebelum dikunci (L5-32) | Kukirim di tahap H; aksi baru menyusul di tahapnya masing-masing |
| Tahap 12 | Senjata tetap ada, kemungkinan dibuat sendiri dari awal dan bukan lewat mod senjata lain. Rinciannya? | Bagian senjata ditahan sampai lanjutan 10 |

## Daftar isi

1. Tujuan dan aturan umum
2. Arsitektur dan data
3. Performa, memori, dan GPU
4. Animasi dan gerak
5. Tubuh, kesehatan, armor, dan HUD
6. Ragdoll, meninggal, dan gentayangan
7. Luka, darah, gore, dan efek 3D
8. AI mob dan zombie
9. Medis dan pertolongan
10. Pertarungan
11. Dunia medis: dokter, klinik, dan farmasi
12. Villager dan desa
13. Jagal hewan
14. Suara dan voice chat
15. Panduan, quest, preset, dan admin
16. Cara kerja dari tiap prompt (teks asli)

# Bab 1. Tujuan dan aturan umum

### `A-pembuka` Pembuka

Aku mau bikin mod Minecraft dengan simulasi tubuh manusia yang realistis: ragdoll physics, organ dalam, luka dan bekas luka, cacat permanen, item medis, animasi FPP dan TPP lengkap, efek kamera dan HUD, plus gore. Perhitungan berat dikerjakan library native Rust. Kerjakan bertahap, bikin rencana dulu sebelum nulis kode.

### `A-aturan` ATURAN UTAMA: SEMUA AKSI DAN KONDISI WAJIB PUNYA ANIMASI

- Setiap aksi, item, dan kondisi tubuh di dokumen ini harus punya animasi FPP dan TPP. Nggak boleh ada fitur yang "jalan" tanpa animasi.
- Bikin file docs/animations.md berisi tabel semua animasi: nama, FPP/TPP, pemicu, durasi, bisa diputus atau nggak, status (belum/jadi/dites). Update tabel ini tiap tahap.
- Di akhir tiap tahap, cek tabel itu dan laporkan ke aku animasi mana yang belum ada.

### `A-langkah0` LANGKAH 0, CEK DULU

- Baca project ini: loader (NeoForge/Forge/Fabric), versi Minecraft, versi Java, mapping, dan mod lain yang dipakai. Kalau folder masih kosong, tanya aku loader dan versinya dulu.
- Tanya aku sebelum nambah library baru apa pun, Java maupun Rust crate. Usulan library animasi (misal playerAnimator atau GeckoLib) juga tanya dulu.
- Model dan animasi keyframe dibuat di Blockbench, jadi format export harus cocok dengan library animasi yang dipilih.

### `L1-pembuka` Pembuka

- Ini lanjutan dari prompt mod simulasi tubuh yang sudah kamu kerjakan. Project-nya sudah jalan, jadi JANGAN mulai ulang dan jangan ubah yang sudah ada kecuali perlu buat fitur di bawah. Semua aturan dari prompt awal tetap berlaku: semua kalkulasi di Rust (GPU kalau cocok, selalu ada jalur CPU), tiap aksi dan kondisi wajib punya animasi FPP dan TPP dan dicatat di docs/animations.md, tanya aku dulu sebelum nambah library atau crate, dan commit atas namaku saja tanpa Co-Authored-By atau nama Claude.

### `L1-langkah0` LANGKAH 0

- Baca dulu kode yang sudah ada dan docs/animations.md, lalu kasih aku ringkasan: tahap mana yang sudah selesai, mana yang sedang jalan.
- Bikin rencana buat fitur di bawah dan tunjukkan ke aku sebelum nulis kode, termasuk di tahap mana tiap fitur paling pas disisipkan.

### `L1-alat` ALAT YANG SUDAH TERPASANG (WAJIB DIPAKAI)

- Aku sudah memasang alat-alat ini. Pakai sesuai fungsinya, jangan bikin aset dengan cara lain kalau alatnya ada:
  - Blockbench (MCP blockbench): semua model 3D dan animasi keyframe (badan, organ, alat medis, kursi roda, tandu, ambulans, klinik, mob).
  - TextureCraft (MCP texturecraft): cat tekstur langsung di model 3D, buat luka, bekas luka, pembusukan, darah, kulit donor, pakaian robek.
  - VectorCraft (MCP vectorcraft): ikon HUD, siluet tubuh, label triase, kartu BPJS, layar catatan medis dan statistik.
  - MaterialCraft: pola prosedural yang bisa diulang (darah, kulit busuk, karat, kain).
  - PhotoCraft: merapikan tekstur piksel akhir, film rontgen, dan gambar UI.
  - AniCraft: animasi 2D buat HUD (detak jantung, ikon pendarahan, layar mati, efek UI).
  - SoundCraft: efek suara (detak jantung, napas, erangan, sirine ambulans, defibrilator, alat medis).
  - Trailer dan video promosi mod aku bikin sendiri pakai Remotion, jadi nggak perlu dibuat di sini.
- Alat yang punya MCP dipakai langsung lewat MCP-nya. Alat yang belum bisa kamu kendalikan langsung (tanpa MCP), siapkan spesifikasinya (ukuran, palet warna, daftar frame, durasi suara, nama file, lokasi simpan) lalu minta aku mengerjakannya, atau cek dulu apakah sekarang sudah ada MCP-nya.
- Sebelum mulai, cek MCP mana yang tersambung dan laporkan ke aku kalau ada yang nggak bisa dipakai.
- Simpan file sumber (.bbmodel, file proyek Craft) di folder art-source/ terpisah dari aset hasil export di src/main/resources/assets/.

### `L3-pembuka` Pembuka

Ini lanjutan dari prompt awal dan prompt lanjutan 1. Semua aturan di dua prompt itu tetap berlaku. Fokus utama mod ini tiga hal: kehidupan villager yang terasa nyata, ragdoll, dan medis realistis. Semua fitur lain adalah pendukung untuk tiga hal itu. Kalau ada fitur yang ternyata berat atau mengganggu kualitas tiga hal utama, sederhanakan fitur itu atau tunda, dan laporkan. Mod ini tidak memakai unsur agama tertentu (rumah ibadah, ritual, atau doa) dan tidak punya sistem suhu tubuh dari cuaca.

### `L4-pembuka` Pembuka

Kerjakan setelah semua tahap prompt lanjutan 3 lolos tes dan disetujui. Fokus utama tetap kehidupan villager yang terasa nyata, ragdoll, dan medis realistis. Semua aturan di prompt sebelumnya tetap berlaku, termasuk aturan anti kaku, satu sumber pose untuk FPP dan TPP, arsitektur AI hidup, multithreading, optimasi adaptif, dan batas komputasi.

# Bab 2. Arsitektur dan data

### `A-1` ARSITEKTUR JAVA + RUST

- Rust di folder native/ sebagai cdylib. Jembatan ke Java pakai FFM (Panama) kalau Java 21+, kalau nggak pakai crate jni. Pilih sesuai versi Java project, jelaskan alasannya.
- SEMUA kalkulasi, ringan maupun berat, dikerjakan di Rust: solver ragdoll, fisiologi (darah, oksigen, nyeri, infeksi, penyembuhan), damage berlapis, IK prosedural, peluang hasil operasi, transplantasi, jagal, kesegaran item, partikel dan aliran darah, pembaruan tekstur luka/bekas luka.
- Java cuma jadi lapisan tipis: entity, render, input, sinkron jaringan, config, dan memanggil Rust. Java nggak boleh punya logika hitungan sendiri, kecuali versi fallback darurat.
- GPU:
  - Pakai wgpu compute shader di client untuk kerja massal: batch semua ragdoll sekaligus, partikel dan aliran darah, noda di blok, dan pembuatan tekstur luka/bekas luka.
  - Hasil dibaca balik secara async (double buffer), jangan sampai nahan frame atau tick.
  - Hitungan kecil per entity (fisiologi satu pemain, damage satu hit) tetap di CPU Rust, karena biaya kirim ke GPU lebih mahal dari hitungannya. Di CPU pakai rayon untuk paralel dan SIMD bila bisa.
  - Ukur dulu (benchmark CPU vs GPU) sebelum memindahkan sesuatu ke GPU, laporkan hasilnya ke aku.
  - Server dedicated biasanya nggak punya GPU, jadi semua yang jalan di server wajib punya jalur CPU Rust. Di client, kalau GPU/wgpu gagal (driver lama, laptop iGPU), otomatis pindah ke CPU tanpa crash.
  - Dukung iGPU dan dGPU: enumerasi semua adapter wgpu. Kalau dGPU sedang sibuk render shader pack (deteksi Iris/Oculus aktif, atau beban frame tinggi), kalkulasi compute dipindah ke iGPU supaya FPS nggak turun. Kalau cuma ada satu GPU, pakai itu dengan batas beban. Hasil tetap lewat CPU, jadi beda adapter nggak masalah.
  - Pilihan di config: otomatis / paksa iGPU / paksa dGPU / paksa CPU, plus info adapter yang terdeteksi di layar debug.
- Java menangani render akhir dan animasi berdasarkan data dari Rust.
- Data dikirim batch per tick lewat buffer supaya overhead native kecil.
- Build Rust lewat task Gradle, dibundel di jar per platform (windows-x64, linux-x64, macos-x64, macos-arm64), di-extract saat runtime. Kalau gagal dimuat, mod jatuh ke versi Java sederhana dan nggak crash.

### `L1-2` KEAMANAN NATIVE, JENIS TUBUH KHUSUS, JARINGAN, DAN UKURAN SAVE

- Rust panic dan error native:
  - Semua fungsi yang dipanggil dari Java dibungkus catch_unwind, jadi panic di Rust nggak pernah membuat JVM atau Minecraft crash. Error dikembalikan ke Java sebagai kode error, ditulis ke log mod (dengan stack trace Rust), lalu sistem yang error dinonaktifkan sementara atau pindah ke fallback, dan pemain dapat pesan singkat.
  - Error GPU (device lost, out of memory VRAM) ditangani sama: pindah ke GPU lain atau CPU tanpa crash.
  - Ada tes yang sengaja memicu panic dan error buat memastikan penanganannya jalan.
- Jenis tubuh khusus buat mob tanpa darah atau organ biasa, diatur lewat JSON anatomi:
  - Tulang (skeleton, wither skeleton, stray): nggak berdarah, tapi tulang bisa retak, patah, dan lepas. Panah menancap di sela tulang.
  - Logam (iron golem): penyok, retak, dan bagian bisa copot. Diperbaiki pakai besi, bukan obat.
  - Api dan unsur (blaze): nggak luka biasa, tapi nyalanya meredup kalau rusak, dan padam kena air.
  - Lendir (slime, magma cube): terbelah dan menyusut.
  - Mayat hidup (zombie, husk, drowned): darah hitam yang kental dan nggak mengalir deras, organ busuk, nggak merasakan nyeri jadi nggak melambat karena luka kecuali tulang atau otot putus.
  - Makhluk Nether dan End sesuai jenisnya. Mob dari mod lain bisa memilih salah satu jenis ini di JSON.
- Bandwidth multiplayer:
  - Data tubuh dikirim sebagai perubahan saja (delta), bukan seluruh data tiap tick, dan dikompresi.
  - Tekstur luka nggak dikirim sebagai gambar: kirim parameter luka (posisi, jenis, ukuran, tahap), dan tiap client membuat teksturnya sendiri di GPU.
  - Entity yang jauh dapat update lebih jarang dan versi ringkas (LOD jaringan).
  - Voice chat pakai Opus dengan bitrate yang bisa diatur, cuma dikirim ke pemain dalam jangkauan.
  - Batas bandwidth per pemain di config server, dan layar debug menampilkan pemakaian bandwidth per sistem.
- Ukuran save dan data yang menumpuk:
  - Batas jumlah dan umur buat mayat, bangkai, ragdoll, riwayat pasien yang lama, log catatan kematian, dan noda darah. Lewat batas, data tertua diringkas atau dihapus otomatis (misal riwayat lebih dari 100 hari in-game diringkas).
  - Data disimpan ringkas (biner terkompresi) per region atau per pemain, bukan satu file raksasa.
  - Cache yang bisa dibangun ulang (pathfinding, data statis) disimpan terpisah dari data save dan aman dihapus.
  - Command admin buat melihat ukuran data mod dan membersihkannya.
- Mayat di multiplayer sengaja dibiarkan terbuka: pemain lain boleh menjarah barang, memotong anggota tubuh, atau memperlakukan mayat sesukanya, sebagai bagian dari gameplay. Jangan tambahkan proteksi mayat. Admin tetap bisa mengatur lewat izin server kalau perlu.

### `L1-3` STRUKTUR KODE RUST

- Kode Rust harus rapi dan mudah dibaca. Satu sistem satu modul, satu tanggung jawab satu fungsi.
- Pakai cargo workspace dengan beberapa crate, misalnya:
  - core: tipe data bersama (bagian tubuh, luka, ID entity).
  - ffi: satu-satunya tempat jembatan ke Java, tipis, cuma terjemah data lalu panggil crate lain.
  - ragdoll, physiology, wounds, infection, poison, surgery, butchery, ai, pathfinding, audio (akustik dan raytrace), voice (mikrofon, Opus, jaringan), medical (klinik, dokter, BPJS, farmasi), gpu (wgpu dan penjadwal dua GPU), cache (mmap dan data statis), save (versi dan migrasi data).
- Di tiap crate, pisah per file sesuai sub-bagian (misal physiology/blood.rs, physiology/oxygen.rs, physiology/shock.rs), bukan satu file raksasa.
- Fungsi pendek dengan nama jelas yang menggambarkan isinya (misal hitung_laju_pendarahan bukan calc2). Nama boleh bahasa Inggris, yang penting konsisten.
- Konstanta dan angka penting jangan ditulis langsung di tengah kode, taruh di file konstanta atau dibaca dari config.
- Tiap modul punya komentar doc singkat di atasnya yang menjelaskan apa yang dikerjakan.
- Jalankan cargo fmt dan cargo clippy tanpa warning sebelum commit.
- Kalau kode yang sudah ada belum seperti ini, rapikan bertahap tanpa mengubah perilakunya, dan pastikan tes tetap lulus.
- Bikin docs/arsitektur-rust.md yang menjelaskan tiap crate dan hubungannya.

### `L1-4` HAL TEKNIS

- Server yang menentukan semua hasil (damage, bagian yang kena, pendarahan, hasil operasi, infeksi). Client cuma menampilkan dan mengirim input, supaya nggak bisa dicurangi. Client boleh memprediksi efek visual, tapi dikoreksi server. Kalau kode yang sudah ada menghitung hasil di client, pindahkan ke server.
- Versi data save: semua data tubuh pemain, mob, item donor, dan bangkai punya nomor versi skema. Saat mod di-update, data lama dimigrasi otomatis dan dunia lama nggak boleh rusak. Ada tes migrasi dari versi sebelumnya.
- Unit test di Rust (cargo test) buat solver ragdoll, fisiologi, damage berlapis, armor, AI dan pathfinding mob, racun, infeksi, dan peluang hasil operasi, plus tes yang membandingkan hasil jalur CPU dan GPU supaya sama. Tes jalan otomatis waktu build Gradle.
- File bahasa id_id dan en_us, semua teks lewat file bahasa. Pindahkan teks yang sudah ditulis langsung di kode.
- Target performa: tambahan waktu tick server dari mod ini maksimal sekitar 2 ms dengan 20 pemain dan 100 mob aktif, dan client tetap di atas 60 FPS di laptop dengan iGPU pada setelan default. Ukur di tiap tahap, dan laporkan ke aku kalau nggak tercapai.

# Bab 3. Performa, memori, dan GPU

### `L1-5` OPTIMASI MEMORI (RAM SEHEMAT MUNGKIN)

- Prinsip: data statis disimpan di disk sebagai cache dan dibaca seperlunya, data dinamis (yang berubah tiap tick) di RAM. Yang nggak sedang dipakai jangan ditahan di RAM.
- Data statis di disk:
  - Kerangka dan anatomi JSON, resep racik obat, tabel kelangkaan bijih per dunia, data peluru mod senjata, dan klip animasi keyframe dikompilasi sekali ke format biner ringkas (misal rkyv atau bincode) di folder cache, lalu dibaca lewat memory-map (mmap) dari Rust. OS yang mengatur bagian mana yang masuk RAM, dan bagian yang jarang dipakai otomatis keluar.
  - Cache dibangun ulang otomatis kalau JSON, datapack, atau versi mod berubah (cek hash).
  - Cache pathfinding per chunk disimpan ke disk saat chunk di-unload, dan dibaca lagi saat chunk dimuat.
- Data dinamis di RAM, tapi cuma yang aktif:
  - Kondisi tubuh, luka, dan ragdoll cuma untuk entity yang sedang dimuat. Saat chunk di-unload atau pemain logout, datanya disimpan ke data save dan dilepas dari RAM.
  - Riwayat pasien, catatan kematian, dan rekam medis cuma dimuat saat dibuka, sisanya di disk.
  - Mob yang jauh pakai data tubuh versi ringkas (LOD data), detail penuh cuma untuk yang dekat pemain.
- Bentuk data di Rust:
  - Struktur ringkas dan rapat: struct-of-arrays untuk data per entity, angka dikecilkan bila cukup (f16 atau integer terkuantisasi buat nilai seperti darah dan sudut sendi).
  - Tanpa alokasi baru tiap tick: pakai arena atau pool yang dipakai ulang. Buffer batch ke Java dan ke GPU juga dipakai ulang.
  - Hindari salinan data antara Java dan Rust: pakai buffer bersama (FFM MemorySegment atau direct ByteBuffer).
- Tekstur luka dan bekas luka: atlas bersama dan streaming, cuma resolusi tinggi untuk pemain dekat, sisanya resolusi rendah. Tekstur yang lama nggak terlihat dilepas dari VRAM dan RAM.
- Batas memori bisa diatur di config (misal maksimal sekian MB untuk data tubuh dan ragdoll), dengan pengusiran LRU kalau lewat batas.
- Layar debug dan command buat lihat pemakaian RAM, VRAM, dan cache disk per sistem.
- Ukur pemakaian RAM sebelum dan sesudah tiap tahap, dan laporkan ke aku. Kalau menaruh sesuatu di disk ternyata bikin tick lebih lambat, laporkan dan usulkan jalan tengahnya.

### `L1-6` PAKAI iGPU DAN dGPU BERSAMAAN

- Kalau ada dua GPU (misal laptop dengan iGPU Intel/AMD dan dGPU NVIDIA), dua-duanya dipakai bersamaan, bukan cuma pindah dari satu ke yang lain.
- Buka dua device wgpu sekaligus, satu per adapter, masing-masing dengan antrean kerja sendiri di Rust.
- Pembagian awal:
  - dGPU: render game dan shader pack, plus compute yang hasilnya langsung dipakai render (tekstur luka dan bekas luka, partikel darah yang tampil).
  - iGPU: compute yang hasilnya dibaca balik ke CPU (batch solver ragdoll, aliran darah, noda di blok, perhitungan daya tarik bau dan suara buat zombie, AI dan pathfinding batch yang cocok di GPU).
- Penjadwal kerja di Rust mengukur waktu tiap GPU secara berkala dan membagi beban sesuai kecepatan dan sibuknya masing-masing. Kalau dGPU lagi berat karena shader, lebih banyak kerja dipindah ke iGPU, dan sebaliknya kalau iGPU kewalahan.
- Data antar GPU lewat RAM, dan itu ada biayanya. Jadi kerjaan yang saling bergantung dikerjakan di GPU yang sama, dan cuma hasil akhirnya yang dipindah. iGPU memakai RAM sistem, jadi hemat salinan untuk data yang dibaca balik ke CPU.
- Kalau salah satu GPU gagal, error, atau di-disable driver, semua kerja otomatis pindah ke GPU yang tersisa atau ke CPU tanpa crash.
- Config: otomatis (dua GPU), cuma dGPU, cuma iGPU, cuma CPU, dan persentase manual pembagian beban.
- Layar debug menampilkan dua adapter, beban tiap GPU, dan pembagian kerjanya.
- Benchmark: satu GPU vs dua GPU dengan jumlah ragdoll dan mob yang sama, laporkan FPS dan waktu tick ke aku. Kalau dua GPU ternyata lebih lambat di suatu kerjaan karena biaya salin, kerjaan itu tetap di satu GPU.

### `L1-7` HARDWARE ACUAN

- Mesin tes utama: laptop MSI Thin GF63 12UCX, dGPU NVIDIA RTX 2050 4 GB VRAM ditambah iGPU Intel, di Linux (CachyOS) dan Windows. Semua target performa di bagian 4 diukur di laptop ini pada setelan default.
- VRAM cuma 4 GB dan dipakai bareng game dan shader pack, jadi batasi pemakaian VRAM mod ini (misal maksimal sekitar 512 MB di dGPU pada setelan default, bisa diatur di config). Tekstur luka, buffer ragdoll, dan buffer suara harus muat dalam batas itu, sisanya dipindah ke iGPU yang memakai RAM sistem.
- RTX 2050 mendukung CUDA, jadi jalur CUDA kelas berat di bagian 44 dites di laptop ini. Ukur juga apakah CUDA benar-benar lebih cepat dari wgpu di GPU kelas ini, karena di GPU kecil bedanya bisa tipis.
- Laptop tipis cepat panas, jadi perhatikan juga suhu dan throttling saat benchmark lama, dan laporkan kalau performa turun karena panas.
- Peringatan shader pack:
  - Saat game dibuka, deteksi Iris/Oculus dengan shader pack aktif, lalu nilai kekuatan hardware (VRAM, model GPU, hasil benchmark singkat pertama kali).
  - Kalau hardware di bawah ambang "PC kuat", tampilkan layar peringatan sekali: shader pack nggak disarankan karena bikin mod ini berat, dengan tombol "Matikan shader", "Tetap pakai", dan "Jangan tampilkan lagi".
  - "Matikan shader" menonaktifkan shader pack lewat API Iris/Oculus, cuma kalau pemain menekan tombol itu. Mod ini nggak boleh mematikan shader diam-diam.
  - Hardware kelas atas nggak dapat peringatan.
  - Kalau tetap pakai shader di hardware lemah, mod otomatis turun ke preset lebih ringan dan menaruh lebih banyak kerja di iGPU.
  - Config: ambang hardware, matikan peringatan sepenuhnya.
- Sediakan preset config "laptop rendah", "laptop sedang", dan "PC kuat", dengan preset default yang pas buat laptop ini.

### `L3-6` Optimasi adaptif ke perangkat

Melanjutkan aturan optimasi, dua GPU, dan hardware acuan di prompt lanjutan 1. Tujuannya memakai perangkat semaksimal mungkin tanpa mengorbankan FPS dan TPS.
- `L3-6.1` **Deteksi perangkat saat start:** jumlah core fisik dan logis, dukungan SIMD (SSE4, AVX2, AVX-512, atau NEON), ukuran RAM yang tersedia, dan GPU yang dipakai beserta dukungan compute-nya. Hasilnya dicatat di log.
- `L3-6.2` **Benchmark singkat pertama kali:** mengukur kecepatan Rust core untuk ragdoll, AI, dan suara, lalu menyimpan profil perangkat. Bisa diulang lewat command atau menu.
- `L3-6.3` **Thread pool menyesuaikan:** jumlah worker dihitung dari core yang ada, menyisakan core untuk server thread, render thread, dan OS. Tugas dibagi per prioritas (fisika dan AI dekat duluan, simulasi jauh belakangan).
- `L3-6.4` **SIMD otomatis:** jalur kode untuk AVX2 atau NEON dipilih saat runtime dengan fallback ke kode biasa, jadi satu build jalan di semua CPU.
- `L3-6.5` **Data-oriented:** data villager dan tubuh disimpan dalam bentuk struct of arrays dan memory pool atau arena, supaya cache-friendly dan minim alokasi tiap tick.
- `L3-6.6` **Budget dinamis:** tiap sistem punya jatah waktu per tick dan per frame. Kalau frame time atau tick time naik melewati batas, LOD, jumlah villager AI penuh, resolusi efek darah, dan jarak simulasi turun otomatis, lalu naik lagi saat beban ringan.
- `L3-6.7` **Semua GPU dipakai maksimal:** ikuti bagian iGPU dan dGPU bersamaan di prompt lanjutan 1, lalu tambahkan:
   - Dukung lebih dari dua GPU (misalnya PC dengan dua dGPU), penjadwal membagi beban ke semua adapter yang ada, bukan dibatasi dua.
   - Semua sistem baru di prompt ini (AI villager batch, persepsi, simulasi desa jauh, efek darah, deformasi luka, raytrace suara) wajib didaftarkan ke penjadwal GPU yang sama, dengan pilihan GPU mana yang paling cocok dan fallback ke CPU.
   - Di Linux dengan PRIME atau Optimus, pastikan render game berjalan di dGPU dan beri peringatan di log kalau game ternyata jalan di iGPU.
   - Tidak ada GPU yang menganggur saat game berat: kalau satu GPU di bawah sekitar 50 persen sementara yang lain penuh, penjadwal memindahkan kerja yang bisa dipindah.
   - Batas VRAM dan suhu tetap dihormati, jadi "maksimal" berarti seimbang dan efisien, bukan memaksa GPU sampai throttling.
- `L3-6.8` **Pemakaian RAM terkendali:** cache dibatasi sesuai RAM yang tersedia dan dibersihkan otomatis, tanpa menekan JVM sampai GC berat.
- `L3-6.9` **Server dan client terpisah:** server dedicated hanya menjalankan logika, tanpa beban render dan efek visual.
- `L3-6.10` **Overlay performa:** tampilan opsional yang menunjukkan waktu per sistem, pemakaian core, dan level LOD saat ini, untuk mengecek apa yang paling berat.
- `L3-6.11` **Uji di beberapa kelas perangkat:** laptop kelas menengah sebagai acuan, PC kuat, dan perangkat lemah, lalu laporkan FPS dan TPS di tiap kelas.

### `L3-10` Batas komputasi dan optimasi (wajib)

- Semua fitur di prompt ini wajib mengikuti bagian optimasi adaptif ke perangkat, arsitektur AI hidup, dan multithreading AI di bagian 5 dan 6: dihitung di Rust, dibagi ke thread pool, memakai GPU kalau cocok, punya LOD, punya jatah waktu per tick, dan bisa dimatikan di config.
- Tiap fitur baru harus didaftarkan ke overlay performa dengan namanya sendiri, supaya bebannya bisa dilihat terpisah.
- Semua fitur di prompt ini berbasis kejadian, bukan dihitung tiap tick. Contohnya hutang, warisan, buronan, dan cerita hanya diproses saat ada kejadian atau sekali per hari game.
- **Jejak kaki:** memakai kolam decal dengan batas jumlah per chunk (misalnya 64) yang paling lama otomatis dihapus, disimpan sebagai data ringkas, dan hanya dirender di dekat pemain.
- **Bau:** disimpan sebagai grid kasar per chunk (misalnya sel 4 x 4 blok) yang diperbarui beberapa kali per detik di Rust, bukan per blok per tick. Mob hanya membaca nilai sel di sekitarnya.
- **Hewan berkelompok:** satu keputusan dihitung per kelompok, bukan per hewan, dan memakai LOD yang sama dengan villager.
- **Saksi dan pengenalan wajah:** hanya dicek saat kejahatan terjadi, memakai sistem persepsi yang sudah ada.
- **Cerita turun-temurun:** hanya memilih satu kejadian dari buku sejarah dan menampilkan teks, hampir tanpa biaya.
- **Perang dan kereta:** pertempuran besar dan perjalanan karavan atau kereta yang jauh dari pemain disimulasikan secara statistik, dan baru disimulasikan penuh saat pemain mendekat.
- **Benteng, parit, dan jebakan:** perencanaan bangunan dihitung sekali saat desa memutuskan membangun, lalu dikerjakan blok demi blok dengan batas jumlah blok per detik. Jebakan hanya dicek saat ada entity di atasnya.
- **Kelompok zombie dan pencarian korban:** zombie yang bergerak berkelompok memakai satu tujuan bersama dan pathfinding yang dibagi, bukan dihitung sendiri-sendiri. Pencarian korban memakai daftar korban yang sudah diketahui, bukan memindai seluruh desa.
- **Suara menarik zombie:** memakai sistem suara yang sudah ada dengan radius terbatas, dan hanya zombie di chunk yang dimuat yang bereaksi penuh.
- **Animasi idle:** pemilihan idle dihitung beberapa kali per detik dari kondisi yang sudah ada, dan villager jauh hanya memakai idle dasar.
- **Trauma dan duka:** hanya mengubah beberapa angka emosi dan jadwal sekali saat kejadian, lalu turun pelan, hampir tanpa biaya.
- **Penyimpanan:** data desa (sejarah, hubungan, kas, gudang) disimpan per desa dalam format biner ringkas, dimuat saat desa dekat pemain, dan riwayat lama dipadatkan supaya ukuran save tidak membengkak.
- **Cuaca dan bulan:** efek kabut, purnama, dan badai hanya mengubah beberapa parameter global (jarak pandang, laju spawn, jadwal) saat cuaca berganti, bukan dihitung per entity tiap tick.
- **Mayat dan potongan tubuh:** jumlah mayat dan potongan tubuh per area dibatasi di config, yang paling lama dibersihkan otomatis, dan tetesan serta cipratan darah memakai kolam decal yang sama dengan jejak kaki.
- **Ragdoll dan pertarungan:** deteksi senjata menancap, tabrakan ragdoll dengan blok, dan pembusukan mayat dihitung di Rust dengan LOD. Mayat jauh dari pemain berhenti disimulasikan fisiknya dan pembusukannya dihitung dari waktu saja.
- Ukur beban tiap fitur di overlay performa, dan laporkan fitur yang melewati jatah waktunya.

# Bab 4. Animasi dan gerak

### `A-7` ANIMASI WAJIB (minimal, tambah kalau perlu)

TPP:
- Jalan normal, pincang kiri/kanan, nyeret kaki, bungkuk pegang perut, lengan lemas tergantung.
- Lompat satu kaki, jalan pakai kruk, merangkak pakai tangan, merangkak tanpa tangan, guling.
- Sempoyongan, berlutut lemas, jatuh pingsan, bangun dari pingsan.
- Reaksi kena hit per bagian tubuh (kepala, dada, perut, lengan, kaki), terhuyung kena ledakan.
- Batuk darah, sesak napas, gemetar karena shock atau demam.
- Pakai setiap item medis ke diri sendiri dan ke pemain lain.
- Transisi mulus ke ragdoll saat mati, dan dari ragdoll ke bangun kalau cuma pingsan.
FPP:
- Tangan memegang luka kalau nggak pegang item, tangan berdarah.
- Head bob sesuai gaya jalan (pincang miring, merangkak rendah dan bergoyang, kruk berirama).
- Tangan gemetar saat darah rendah, shock, atau nyeri, aim jadi kurang stabil.
- Pakai setiap item medis: buka perban dan balut, pasang torniket dan kencangkan, pasang bidai, buka kotak P3K, oles antiseptik, jahit luka, suntik (lepas tutup jarum, suntik, buang), pasang infus.
- Tampilan lengan yang diamputasi (hilang atau prostetik) di FPP.
- Animasi kamera saat jatuh pingsan dan saat bangun.

### `L1-animasi` ATURAN ANIMASI: REALISTIS, NGGAK KAKU

- Semua animasi harus terasa hidup dan berbobot, bukan pose kaku yang loncat dari satu posisi ke posisi lain.
- Gabungkan keyframe dari Blockbench dengan animasi prosedural di Rust: IK buat tangan dan kaki yang menapak di blok, physics ringan (spring/damper) buat bagian yang bergoyang (kepala, lengan lemas, tas, tandu, prostetik), dan blending antar animasi.
- Transisi antar animasi selalu di-blend beberapa tick (misal jalan ke pincang, berdiri ke berlutut, hidup ke sekarat ke ragdoll), nggak ada potongan mendadak.
- Ada anticipation dan follow-through: badan ancang-ancang sebelum gerakan besar, dan bagian tubuh masih bergerak sedikit setelah gerakan selesai.
- Ada variasi kecil acak (kecepatan, sudut, timing) supaya gerakan yang sama nggak terlihat identik tiap kali, dan napas halus serta pergeseran berat badan saat diam (idle).
- Berat dan kondisi tubuh ngaruh ke gerak: bawa tandu atau barang berat bikin langkah lebih pelan dan badan condong, luka bikin gerak lebih hati-hati, kelelahan bikin gerak lunglai.
- Kecepatan animasi ikut kecepatan gerak asli entity (kaki nggak meluncur di tanah).
- FPP dan TPP harus sinkron: tangan di FPP melakukan hal yang sama dengan model TPP di waktu yang sama.
- Tes tiap animasi di game dari dekat, dari jauh, dan dalam gerakan lambat, lalu catat di docs/animations.md kalau masih kaku dan perlu diperbaiki.

### `L3-1` Audit dan perbaikan animasi kaku

Audit semua animasi tubuh yang sudah ada, lalu benahi dengan aturan ini:
- `L3-1.1` **Interpolasi:** semua rotasi dan posisi bagian model wajib diinterpolasi pakai partialTick di render, jangan cuma diupdate per tick.
- `L3-1.2` **Transisi:** tiap pergantian pose pakai blending 150 sampai 400 ms dengan easing (ease-in-out, atau spring untuk gerak refleks). Dilarang lompat pose langsung.
- `L3-1.3` **Gerak sekunder:** kepala, lengan, dan torso punya delay dan overshoot kecil (follow-through) pakai spring-damper di Rust. Bagian tubuh tidak boleh bergerak serempak.
- `L3-1.4` **Variasi:** tiap animasi punya sedikit acak di timing dan amplitudo, jadi dua kejadian yang sama tidak pernah persis identik.

Animasi baru yang wajib ada:
- **Kaget saat pingsan atau sekarat:** sebelum jatuh ada sentakan kaget sekitar 0,2 detik (kepala tersentak ke belakang, bahu naik, tangan refleks ke arah luka atau ke depan), lalu lutut lemas duluan, badan limbung, baru jatuh jadi ragdoll. Jangan langsung ambruk lurus.
- **Bangun dari pingsan:** mata berkedip pelan dan kamera buram, menoleh pelan, bertumpu siku, duduk, bertumpu satu lutut, lalu berdiri dengan badan goyah. Total 3 sampai 6 detik tergantung parahnya.
- **Lemas setelah bangun:** selama 10 sampai 60 detik (ikut kondisi darah dan oksigen) jalan sempoyongan, kamera agak goyang, langkah pendek, sesekali tangan meraih dinding atau blok terdekat, dan bisa jatuh lagi kalau dipaksa lari. Kekuatan lemasnya ikut kondisi tubuh, bukan nilai tetap.
- **Saat meninggal:** sentakan terakhir singkat sebelum ragdoll penuh, lalu tubuh benar-benar lepas tanpa gerak aktif.

### L3: Acuan gaya animasi

- Acuan rasa animasi adalah add-on Bedrock "Actions & Stuff" dan resource pack animasi Java sejenis (misalnya Fresh Animations, Not Enough Animations, dan First-person Model): gerakan halus dan ekspresif untuk pemain dan mob, tangan FPP yang beranimasi saat makan, minum, memakai item, berenang, memanjat, dan berinteraksi, serta mob yang berkedip, menoleh, dan bereaksi.
- Acuan ini hanya untuk rasa dan kualitas gerak. Jangan menyalin model, tekstur, file animasi, atau aset apa pun dari add-on atau pack itu. Semua animasi dibuat sendiri di Blockbench dan Rust.
- Tambahan dari acuan ini: ekspresi wajah sederhana (berkedip, mata menyipit saat sakit, mulut terbuka saat kaget atau berteriak) untuk pemain dan villager, dan animasi tangan FPP untuk semua aksi di prompt ini.
- **FPP dan TPP benar-benar sinkron:** pakai satu sumber pose. Rust menghitung satu pose tubuh per entity tiap frame (keyframe, IK, ragdoll, idle, dan gerak prosedural), lalu pose yang sama dipakai untuk TPP dan FPP. Di FPP, tubuh penuh pemain dirender dengan kamera di posisi mata kepala model (seperti First-person Model), sehingga tangan, kaki, dan badan yang terlihat dari mata pemain sama persis dengan yang dilihat pemain lain. Jangan membuat animasi tangan FPP terpisah yang bisa beda dari TPP.
  - Kepala di FPP disembunyikan atau dipotong supaya tidak menghalangi kamera, dan kamera dijaga tidak masuk ke dalam blok atau tubuh sendiri.
  - Goyangan kamera dari kepala (saat jalan, pincang, pusing, terhuyung) diredam dan bisa diatur atau dimatikan di config supaya tidak bikin pusing.
  - Saat ragdoll atau pingsan, kamera FPP mengikuti kepala ragdoll dengan peredaman, atau pindah ke kamera lepas yang halus kalau kepala berputar terlalu ekstrem.
  - Item di tangan memakai posisi tangan dari pose yang sama, dengan sedikit penyesuaian sudut supaya tetap enak dilihat di FPP.
  - Tes: rekam FPP dan TPP dari dua pemain bersamaan untuk aksi yang sama, lalu bandingkan.
- Karena mod ini sudah punya animasinya sendiri, kalau pemain memasang pack animasi lain, mod ini tetap memakai animasinya sendiri untuk aksi tubuh, luka, dan medis, dan sebisa mungkin tidak bentrok dengan pack itu.

### `A-4` GERAK SESUAI KONDISI TUBUH

- Kedua kaki utuh tapi luka: pincang, nyeret, jalan pelan.
- Satu kaki hilang: lompat-lompat satu kaki, atau jalan pakai kruk (item) dengan animasi kruk.
- Kedua kaki hilang: merangkak pakai tangan dan badan (tarik badan maju), kecepatan sangat pelan, nggak bisa lompat atau sprint, posisi kamera turun ke dekat tanah, hitbox mengecil.
- Satu lengan hilang: cuma bisa pegang satu item, mining dan serangan lebih lemah, nggak bisa pakai item dua tangan.
- Kedua lengan hilang: nggak bisa pegang item, cuma bisa nendang dan dorong, merangkak tanpa tangan kalau kaki juga hilang (guling atau dorong pakai badan).
- Lumpuh pinggang ke bawah: merangkak pakai tangan, kaki diseret.
- Semua gerak ini pakai IK prosedural di Rust, supaya tangan dan kaki benar-benar menapak di blok, termasuk naik tangga dan blok tidak rata.

### L3: Animasi idle hidup

Animasi diam pemain dan villager harus mencerminkan kondisi tubuh, emosi, dan barang yang dipegang. Beberapa idle bisa aktif bersamaan dan dicampur dengan bobot (misalnya pincang sambil sedih), kondisi yang paling berat diutamakan, dan tiap idle muncul dengan jeda dan variasi acak supaya tidak berulang. Semuanya sinkron FPP dan TPP dan memakai aturan anti kaku.
- `L3-7.146` **Idle capek:** bahu turun, napas berat, sesekali mengelap keringat.
- `L3-7.147` **Idle lapar:** memegang perut, kadang terdengar bunyi perut.
- `L3-7.148` **Idle mengantuk:** menguap, kepala terangguk, mata sayu.
- `L3-7.149` **Idle kedinginan habis kehujanan:** memeluk badan sendiri sebentar setelah kehujanan atau keluar dari air. Ini hanya tampilan, tanpa sistem suhu tubuh.
- `L3-7.150` **Idle pincang:** berat badan ditumpu ke kaki yang sehat, dan kaki yang sakit sedikit diangkat.
- `L3-7.151` **Idle tangan cedera:** tangan yang sakit dipegang tangan lainnya atau digantung lemas.
- `L3-7.152` **Idle pusing:** badan sedikit oleng dan sesekali memegang kepala.
- `L3-7.153` **Idle mual:** menutup mulut dan badan agak membungkuk.
- `L3-7.154` **Idle sedih:** kepala menunduk dan gerakan pelan.
- `L3-7.155` **Idle takut:** melirik kiri dan kanan, badan tegang, dan mudah tersentak.
- `L3-7.156` **Idle marah:** tangan mengepal dan napas cepat.
- `L3-7.157` **Idle senang:** badan rileks, kadang tersenyum atau bersiul.
- `L3-7.158` **Idle memegang senjata:** sesekali mengecek mata pedang, memutar pisau, atau menyesuaikan genggaman.
- `L3-7.159` **Idle memegang obat atau perban:** sesekali mengecek isi atau membolak-balik item.
- `L3-7.160` **Idle memegang makanan:** sesekali melirik atau mencium makanannya.
- `L3-7.161` **Kaget lalu tenang:** dari idle takut atau kaget kembali ke normal secara bertahap, bukan langsung.
- `L3-7.162` **Duduk dan berdiri dengan tumpuan:** orang yang luka, lemas, atau lansia bertumpu ke lutut, kursi, atau dinding saat duduk dan berdiri.

### L3: Animasi gerak dan interaksi

- `L3-7.163` **Gaya jalan per sifat:** villager pemberani berjalan tegap, penakut agak membungkuk dan cepat, pemalas menyeret kaki, dan lansia lebih lambat. Gaya jalan juga ikut emosi dan kondisi tubuh.
- `L3-7.164` **Jalan membawa beban:** badan condong ke depan dan langkah lebih berat saat membawa barang banyak, menggotong orang, atau memakai armor berat.
- `L3-7.165` **Lari panik:** tangan bergerak tidak teratur, langkah tidak rapi, dan sering menoleh ke belakang saat kabur dari bahaya.
- `L3-7.166` **Jalan di lumpur atau salju:** langkah lebih berat, pelan, dan kaki terangkat lebih tinggi, dengan jejak yang lebih dalam.
- `L3-7.167` **Mengendap:** saat berjongkok atau menyelinap, langkah pelan dan hati-hati dengan badan rendah.
- `L3-7.168` **Menoleh ke suara:** kepala menoleh lebih dulu, lalu badan ikut berputar kalau suaranya penting atau berbahaya.
- `L3-7.169` **Melindungi mata:** tangan menutupi mata saat ada cahaya sangat terang, debu, atau serpihan beterbangan.
- `L3-7.170` **Menutup telinga:** tangan menutup telinga saat ada ledakan atau suara sangat keras di dekat.
- `L3-7.171` **Mundur selangkah:** mundur kaget saat tiba-tiba melihat sesuatu di depan, seperti mob, mayat, atau orang muncul.
- `L3-7.172` **Membuka pintu beranimasi:** tangan mendorong atau menarik gagang, dan pintu terbuka mengikuti gerakan tangan, bukan langsung terbuka.
- `L3-7.173` **Naik tangga dan ladder:** tangan dan kaki bergantian dengan benar, makin lambat dan goyah kalau tangan atau kaki terluka.
- `L3-7.174` **Duduk di kursi atau tanah:** posisi duduk menyesuaikan tempatnya (kursi, bangku, tanah, tepi blok), dengan transisi duduk dan berdiri yang mulus.
- `L3-7.175` **Mengambil barang dari tanah:** berjongkok atau membungkuk untuk mengambil barang, dan lebih susah serta lambat kalau punggung atau kaki sakit.

### L3: Fitur baru

- `L3-4.11` **Kelelahan setelah sprint:** setelah lari lama pemain berhenti dengan tangan di lutut sambil ngos-ngosan, lamanya ikut kondisi paru dan jantung.

# Bab 5. Tubuh, kesehatan, armor, dan HUD

### `A-2` ANATOMI DAN ORGAN

- Lapisan: kulit, otot, tulang, organ.
- Organ: otak, tulang belakang (leher, dada, pinggang), jantung, paru kiri/kanan, hati, lambung, usus, ginjal kiri/kanan, arteri besar (leher, lengan, paha).
- Hit menembus lapisan sesuai jenis: tumpul (memar, patah), tajam (sayatan, tusukan, arteri), proyektil (tembus, bisa kena organ di belakangnya), ledakan (luka banyak titik, bisa putus), api/lava (luka bakar), jatuh (patah kaki, tulang belakang).
- Fisiologi:
  - Volume darah, tekanan, detak jantung, oksigen.
  - Paru kena: napas pendek, stamina turun. Jantung kena: tekanan anjlok, cepat mati kalau nggak ditangani.
  - Hati/ginjal kena: pendarahan dalam yang lambat. Tulang belakang: lumpuh sesuai ketinggian luka. Otak: pingsan, gegar, atau mati.
  - Shock kalau darah di bawah ambang.

### `A-3` HIDUP, MATI PELAN, DAN CACAT PERMANEN

- Selama masih ada pendarahan, darah terus turun dan pemain mati pelan-pelan (lemas, pandangan gelap, pingsan, mati). Kecepatan tergantung luka.
- Kalau pendarahan sudah berhenti (dihentikan item atau luka kecil yang menutup sendiri), pemain bisa bertahan hidup, tapi kerusakan yang parah jadi cacat permanen.
- Cacat permanen disimpan di data pemain dan tetap ada setelah relog. Opsi config: hilang saat respawn atau tetap.
- Contoh cacat: kaki diamputasi, lengan diamputasi, tulang yang sembuh tapi pincang, buta satu mata (pandangan menyempit sebelah), pendengaran berkurang, lumpuh sebagian.
- Prostetik (kaki/lengan palsu) mengembalikan sebagian fungsi, tapi nggak 100%.

### `A-4B` MAKAN, MINUM, DAN TIDUR UNTUK PENYEMBUHAN

- Kecepatan sembuh (luka, tulang, darah, infeksi, pemulihan operasi) dipengaruhi gizi, cairan, dan tidur.
- Gizi sederhana per makanan: protein (bantu otot dan luka), karbo (stamina), vitamin (lawan infeksi), cairan (darah). Potongan dari fitur jagal punya nilai sendiri.
- Kurang makan atau minum: sembuh melambat, darah pulih pelan. Gizi bagus: sembuh lebih cepat.
- Tidur di kasur mempercepat sembuh besar-besaran (tulang, bekas operasi). Kurang tidur: tangan gemetar, pandangan berat, sembuh lambat. Tidur di lantai atau tanpa kasur cuma bantu sedikit.
- Animasi wajib: makan dan minum saat luka (satu tangan kalau lengan cedera), berbaring dan bangun dengan luka/cacat.

### `A-8` KAMERA, SUARA, DAN HUD

- Kamera: shake saat kena, blur dan tunnel vision saat darah rendah, warna pudar, pandangan hitam berkedip sebelum pingsan, telinga berdenging setelah ledakan, kamera miring saat jatuh, pandangan sempit sebelah kalau satu mata buta, efek pusing saat demam atau overdosis.
- Suara: detak jantung, napas, erangan nyeri, batuk, suara balut perban dan suntik.
- HUD: siluet tubuh dengan warna tiap bagian, ikon pendarahan, patah, infeksi, nyeri, panel detail organ dan luka dibuka dengan tombol.
- Semua efek bisa dikecilkan atau dimatikan di config client.

### `L1-1` KESEHATAN PENGGANTI HP VANILLA DAN JAM TANGAN DIGITAL

- Hati merah vanilla diganti total oleh sistem tubuh sendiri. Pastikan nggak ada sisa logika HP vanilla yang bentrok (regen dari bar makanan vanilla, instant health, damage langsung ke HP). Semua damage dan penyembuhan lewat sistem tubuh di Rust. Mod lain yang memberi damage atau heal ke HP vanilla diterjemahkan ke sistem tubuh.
- Kondisi tubuh nggak langsung terlihat lengkap, harus dirasakan atau diperiksa:
  - Tanpa alat, pemain cuma tahu yang bisa dirasakan dan dilihat: lokasi nyeri, luka di kulit, darah yang keluar, napas berat, pandangan kabur. Aturan ini menggantikan HUD di bagian 8 prompt awal: siluet tubuh cuma menampilkan informasi ini (tanpa angka dan tanpa panel organ), dan panel detail organ cuma terisi dari hasil pemeriksaan terakhir.
  - Dunia lama yang sudah dimainkan dengan HP vanilla dimigrasi: HP dan efek pemain yang ada diterjemahkan ke kondisi tubuh yang setara saat mod versi ini pertama dimuat.
  - Detail lengkap (volume darah, organ rusak, tulang retak, racun, infeksi tahap awal) baru diketahui setelah diperiksa dokter atau alat periksa (bagian 26).
- Slot aksesori baru khusus pergelangan tangan buat jam tangan digital:
  - Jam tangan digital menampilkan di HUD: detak jantung, saturasi oksigen, suhu badan perkiraan, langkah, dan jam. Bisa bergetar dan memberi peringatan kalau detak jantung atau oksigen berbahaya.
  - Tingkat jam: jam biasa (waktu saja), jam digital (detak jantung), smartwatch (detak jantung, oksigen, peringatan darurat, bisa terhubung ke radio darurat bagian 37 buat memanggil bantuan otomatis saat pingsan).
  - Jam bisa dipakai di pergelangan kiri atau kanan (pilih saat memasang, bisa dipindah). Model TPP dan FPP mengikuti sisi yang dipilih, dan animasi melirik jam memakai lengan yang benar.
  - Jam bisa rusak kena hantaman atau air, dan jatuh ke tanah kalau lengan tempat jam dipakai diamputasi.
  - Pakai slot aksesori dari mod Curios atau Accessories kalau terpasang, kalau nggak, tambah slot sendiri di inventaris.
- Animasi wajib: melirik jam tangan (FPP mengangkat pergelangan), jam bergetar, memasang dan melepas jam.

### `L1-8` HITBOX PER BAGIAN TUBUH

- Vanilla cuma punya satu hitbox, jadi buat hitbox per bagian (kepala, leher, dada, perut, lengan kiri/kanan, kaki kiri/kanan) yang ikut pose dan animasi, termasuk saat merangkak, berlutut, dan bagian yang diamputasi.
- Bagian yang kena dihitung di server dari titik tabrakan proyektil, atau raycast untuk serangan jarak dekat.
- Mob lain pakai bagian dari kerangka JSON-nya.
- Mode debug buat menampilkan hitbox per bagian di game.

### `L1-9` ARMOR PER BAGIAN TUBUH

- Helm melindungi kepala dan leher, chestplate dada, perut, dan lengan atas, leggings perut bawah dan paha, sepatu kaki bawah.
- Armor mengurangi tembusan per lapisan sesuai bahan dan jenis serangan. Tumpul tetap bisa bikin memar dan patah di balik armor, tajam dan proyektil lebih banyak tertahan.
- Armor bisa penyok atau berlubang di bagian yang kena, dan kerusakannya tampil di model.
- Shield menahan hit dari depan, tapi tangan yang pegang shield bisa cedera kalau kena hantaman berat.
- Armor dari mod lain dibaca dari nilai atributnya, dan bisa diatur lebih rinci lewat JSON.
- Animasi wajib: reaksi kena hit yang tertahan armor, shield menahan hantaman berat.

### `L1-14` CACAT SAAT RESPAWN

- Respawn bisa dua cara: tetap cacat (cacat permanen ikut ke tubuh baru) atau normal lagi. Dua-duanya harus didukung lewat config.
- Default-nya jangan ditentukan sendiri: tanya aku dulu sebelum mengisi nilai default.

### `L1-16` TAMPILAN PAKAIAN DAN NAPAS

- Pakaian dan armor robek dan kena noda darah di bagian yang luka, terlihat di model TPP dan lengan FPP. Robekan membuka luka di bawahnya. Noda bisa dicuci di air atau kuali, robekan dijahit atau armor diperbaiki di anvil.
- Napas kelihatan sebagai uap kecil di depan mulut. Ritmenya ikut kondisi tubuh: cepat dan pendek saat sesak, kelelahan, panik, atau paru luka; pelan dan dalam saat istirahat; hilang saat mati. Uap lebih jelas di biome dingin dan malam.
- Animasi wajib: perubahan ritme napas, mencuci pakaian berdarah, menjahit robekan.

### `L1-17` TANGAN DOMINAN

- Saat pertama main, pemain memilih tangan dominan (kanan atau kiri), mengikuti setelan main hand Minecraft.
- Cedera atau amputasi di tangan dominan berpengaruh lebih besar: aim lebih goyah, menulis/menjahit/operasi lebih lambat dan berisiko, serangan lebih lemah. Tangan non-dominan bisa dilatih pelan-pelan kalau tangan dominan hilang.
- Animasi FPP dan TPP mengikuti tangan dominan (cermin otomatis).

### L3: Fitur baru

- `L3-4.12` **Ganti armor bertahap:** pasang dan lepas armor butuh waktu per bagian (helm, dada, celana, sepatu) dengan animasinya masing-masing, bukan langsung menempel.
- `L3-4.15` **Adrenalin:** saat bahaya, nyeri tertunda sebentar dan baru terasa setelah aman. Efek ini punya batas waktu dan bisa habis.
- `L3-4.25` **Kebiasaan tubuh:** pemain yang sering lari jadi lebih kuat staminanya, yang sering membawa beban jadi lebih kuat ototnya, dan yang lama tidak beraktivitas pelan-pelan menurun lagi.

# Bab 6. Ragdoll, meninggal, dan gentayangan

### `A-9` RAGDOLL

- Bagian tubuh lengkap dengan batas sudut sendi realistis dan massa berbeda. Bagian yang diamputasi ikut hilang dari ragdoll.
- Momentum hantaman diteruskan ke bagian yang kena, collision ke blok, gesekan, pantulan kecil.
- Simulasi di client lewat Rust, server cuma kirim event dan gaya hantaman.
- Batas jumlah ragdoll, hilang otomatis, LOD buat yang jauh.
- Berlaku ke SEMUA mob, vanilla dan dari mod lain:
  - Kerangka ragdoll per mob dibuat data-driven (JSON di data/<modid>/skeleton/<entity>.json): bagian, sendi, batas sudut, massa.
  - Mob vanilla dapat kerangka buatan tangan: humanoid (pemain, zombie, skeleton, villager, piglin), hewan berkaki empat (sapi, babi, kuda, serigala), burung (ayam, burung beo), laba-laba (8 kaki), creeper, dan lainnya.
  - Mob dari mod lain tanpa JSON dapat kerangka otomatis dari bagian model-nya (ModelPart/bone), dengan massa dihitung dari ukuran kotak.
  - Mob yang bentuknya khusus punya perlakuan sendiri: slime dan magma cube jadi soft body yang lembek, ghast dan phantom dengan tentakel/sayap lemas, ender dragon dan wither dengan kerangka besar sendiri, blaze dan vex bagian-bagiannya berjatuhan.
  - Sistem anatomi, luka, dan organ juga mengikuti JSON yang sama, dengan versi lebih sederhana buat hewan dan monster.
  - Config: daftar mob yang dikecualikan, dan opsi ragdoll cuma buat mob tertentu kalau mau hemat.

### `L1-12` ANIMASI MENINGGAL YANG DINAMIS

- Pemain dan mob nggak langsung roboh atau hilang saat HP habis. Ada fase sekarat yang dihitung di Rust dari kondisi tubuh, lalu transisi mulus ke ragdoll.
- Pakai active ragdoll: otot ragdoll masih bertenaga lalu melemah pelan-pelan, jadi tubuh masih bereaksi dan mencoba bertahan, bukan langsung lemas. Kekuatan otot turun sesuai darah, oksigen, dan kerusakan otak atau tulang belakang.
- Gerak sekarat tergantung penyebab dan posisi:
  - Pendarahan: makin lemas, berlutut, menahan badan dengan satu tangan, lalu ambruk.
  - Kena tembak atau panah di dada: terhuyung ke arah datangnya hantaman, tangan memegang dada.
  - Kena kepala atau otak: langsung lemas total tanpa perlawanan.
  - Tulang belakang putus: kaki langsung lemas, badan atas masih bergerak sebentar.
  - Ledakan: terlempar, lalu ragdoll penuh.
  - Jatuh dari tinggi: benturan sesuai bagian yang kena duluan.
  - Racun atau infeksi: kejang ringan, meringkuk, napas tersengal.
  - Tenggelam: meronta lalu melemas di air.
  - Lagi lari: momentum terus, tersandung dan jatuh ke depan.
- Tubuh berusaha menahan jatuh (tangan ke depan, ke tembok, atau ke blok terdekat) kalau masih punya tenaga, memakai IK ke blok di sekitar.
- Tiap kematian sedikit berbeda karena dihitung dari kondisi dan lingkungan saat itu, bukan satu animasi keyframe yang sama.
- Pemain di sekitar bisa memegangi atau menangkap tubuh yang jatuh.
- FPP: kamera ikut gerak tubuh saat sekarat (miring, turun, goyang), pandangan menggelap dan suara menjauh, lalu pindah ke kamera arwah kalau memilih gentayangan.
- Berlaku ke semua mob dengan kerangka masing-masing (hewan rebah ke samping, laba-laba meringkuk kakinya, dan seterusnya).
- Config: lama fase sekarat, matikan active ragdoll kalau berat.
- Animasi wajib: semua variasi di atas, plus transisi dari sekarat ke ragdoll dan dari ragdoll ke bangun setelah dihidupkan.

### `L1-13` PENYEBAB KEMATIAN DAN CATATAN MEDIS

- Layar mati menampilkan penyebab yang jelas, misalnya "kehabisan darah dari arteri paha kiri", "infeksi zombie tahap akhir", plus catatan medis singkat: urutan luka dan kejadian beberapa menit terakhir, organ yang rusak, dan item yang sempat dipakai.
- Catatan medis bisa dibuka saat hidup (tombol yang sama dengan panel organ), tapi cuma berisi yang dirasakan pemain dan hasil pemeriksaan terakhir sesuai bagian 1. Pemain lain bisa memeriksa lewat item stetoskop atau medkit supaya tahu apa yang harus ditangani.
- Mayat juga bisa diperiksa untuk lihat penyebab matinya.
- Animasi wajib: memeriksa pasien atau mayat dengan stetoskop/medkit.

### `L1-15` MATI: GENTAYANGAN ATAU RESPAWN

- Saat mati, pemain memilih di layar mati: respawn langsung, atau tetap mati dan gentayangan menunggu ditolong.
- Gentayangan: pemain jadi arwah tembus pandang di dekat mayatnya, bisa melihat dan bergerak terbatas di sekitar mayat, nggak bisa berinteraksi dengan dunia. Mayat tetap ada di dunia dengan semua luka dan barangnya.
- Selama gentayangan ada batas waktu (atur di config). Kalau lewat dan belum ditolong, pemain respawn biasa. Pemain bisa memilih respawn kapan saja.
- Arwah bisa ditolong pemain lain di multiplayer, atau dokter NPC (bagian 24), sesuai kondisi mayat: mayat yang otaknya hancur, terbakar habis, atau sudah lama nggak bisa dihidupkan lagi.
- Pemain yang dihidupkan kembali bangun di tubuh yang sama, dengan luka dan cacat yang belum diobati masih ada (beda dengan respawn).
- Animasi wajib: arwah keluar dari tubuh, arwah melayang di sekitar mayat, arwah kembali ke tubuh, bangun setelah dihidupkan.

### L3: Ragdoll

- `L3-7.1` **Ragdoll nyangkut:** tubuh yang jatuh bertabrakan dengan pagar, tangga, perabot, dan sudut blok, lalu tersangkut atau terlipat di sana, tidak menembus.
- `L3-7.2` **Berguling di tangga dan lereng:** jatuh di tangga atau bukit membuat tubuh berguling dan terpental sesuai kemiringan, dengan luka dihitung dari tiap benturan bagian tubuh.
- `L3-7.3` **Ragdoll di air:** orang pingsan atau mayat mengapung atau tenggelam sesuai isi paru dan pakaian, terbawa arus, dan bisa tersangkut di tepi.
- `L3-7.4` **Angkat, seret, dan lempar mayat:** mayat bisa diangkat di bahu, diseret, dilempar, atau dijatuhkan dari tempat tinggi, dengan ragdoll yang mengikuti.
- `L3-7.5` **Kejang:** saat sekarat, keracunan berat, atau gegar parah, tubuh bisa kejang singkat lewat active ragdoll, lalu lemas.
- `L3-7.6` **Jatuh bersama saat bergulat:** dua orang yang sedang bergulat, mencekik, atau saling dorong di tepi bisa jatuh bersama sebagai dua ragdoll yang saling bertabrakan.
- `L3-7.7` **Tertindih benda:** kejatuhan pasir, kerikil, blok, atau pohon yang tumbang membuat tubuh tertindih, sulit bernapas, dan perlu ditolong orang lain untuk digali atau diangkat.
- `L3-7.8` **Ditarik dari air:** penyelamat bisa menarik korban tenggelam atau pingsan dari air ke darat dengan animasi berenang sambil memegang korban, lalu meletakkannya di tepi untuk ditolong.
- `L3-7.9` **Ragdoll di kendaraan:** penumpang kereta kuda, minecart, atau perahu ikut terguncang saat kendaraan menabrak, terguling, atau terbalik, dan bisa terlempar keluar sebagai ragdoll.
- `L3-7.10` **Jatuh dari kasur:** villager atau pemain yang mengigau karena demam atau mimpi buruk bisa terjatuh dari kasur dengan ragdoll singkat.
- `L3-7.11` **Jatuh saat tidur di tempat tinggi:** tidur di tepi atap, tebing, atau tempat tinggi tanpa pagar berisiko berguling dan jatuh saat tidur.
- `L3-7.12` **Jatuh menimpa orang lain:** tubuh yang jatuh dari atas bisa menimpa orang di bawahnya, melukai keduanya sesuai berat dan tinggi jatuh, dan bisa membuat orang di bawah ikut jatuh sebagai ragdoll.
- `L3-7.13` **Tersungkur saat kaki kena saat berlari:** pemain atau villager yang berlari lalu kena panah, tebasan, atau tembakan di kaki langsung tersungkur ke depan sebagai ragdoll singkat, lalu bangun dengan kaki pincang.
- `L3-7.14` **Menangkap orang yang jatuh:** orang yang pingsan atau terjatuh di dekat pemain bisa ditangkap sebelum menyentuh tanah, lalu diturunkan pelan dengan animasi, mencegah luka akibat jatuh.
- `L3-7.15` **Terdorong jatuh ke belakang:** pukulan atau dorongan kuat membuat tubuh jatuh terlentang sebagai ragdoll, lalu bangun pelan dengan animasi bangun, dan kepala bisa terbentur kalau jatuh ke blok keras.
- `L3-7.16` **Tersandung mayat atau benda:** berlari di atas mayat, potongan tubuh, atau barang yang tergeletak bisa membuat tersandung, terutama saat gelap atau panik.
- `L3-7.17` **Limbung sebelum ambruk:** orang yang kehabisan darah atau oksigen bisa berdiri limbung beberapa detik, meraih sesuatu, lalu ambruk sebagai ragdoll, bukan langsung jatuh.
- `L3-7.18` **Mencengkeram luka saat jatuh:** saat jatuh karena luka, ragdoll tetap menahan tangan di bagian yang sakit lewat active ragdoll sebelum akhirnya lemas.

### L3: Pertolongan di tempat

- `L3-7.118` **Jatuh dari tebing:** tubuh yang jatuh dari tebing membentur tiap blok yang dilewati, dan luka dihitung dari setiap benturan.
- `L3-7.119` **Kaku mayat:** beberapa jam setelah meninggal, mayat menjadi kaku sehingga ragdoll-nya tidak lagi lemas, lalu lemas kembali setelah waktu tertentu.

### L4: Acuan teknik: Limb by Limb

Pakai repo https://github.com/sh4de0/limb-by-limb sebagai acuan teknik untuk gore 3D dan ragdoll. Clone ke folder referensi terpisah di luar source RealHumanCraft, lalu baca terutama AGENTS.md, `client/gore` (TornMeshBuilder, TornMesh, StumpRenderer, TissueStrands, SpineMesh, Blood, BloodStains, GoreMaterial, SkinMap), `client/grab/TearResistance`, `ragdoll` (Ragdoll, RigidBox, Joint, Contact), `client/pose/TwoBoneIk`, `client/handicap`, `limb`, dan `tools/gore_textures.py`.

Aturan lisensi (wajib): Limb by Limb berlisensi LGPL-3.0-only. Jangan salin kode, tekstur, model, atau nama dan ikonnya ke RealHumanCraft. Pelajari cara kerjanya, lalu tulis ulang sendiri, sebagian besar di core Rust. Kalau suatu saat ada kode yang benar-benar diambil, kode itu tetap LGPL dan sumbernya wajib dibuka, jadi tanyakan dulu ke saya sebelum melakukannya. Catat di laporan bagian mana yang terinspirasi dari repo ini.
- `L4-183` **Ragdoll XPBD jadi solver utama:** semua ragdoll di RealHumanCraft memakai Extended Position-Based Dynamics (Müller dkk. 2020), menggantikan solver ragdoll yang belum ditentukan metodenya di prompt awal. Ini mencakup orang pingsan dan mati, mayat, zombie dan villager yang jatuh, potongan tubuh, kepala, tubuh tanpa kepala, tubuh yang dipanggul atau di tandu, dan anggota yang lemas. Aturannya:
  - Tiap langkah: gerakkan kotak sesuai kecepatannya, betulkan posisi supaya sendi tetap tersambung dan tidak menembus blok, lalu hitung kecepatan baru dari selisih posisi. Pakai beberapa substep kecil per tick (mulai dari 8 sampai 16, disesuaikan budget perangkat), bukan satu langkah besar.
  - Tubuh terdiri dari kotak kaku yang mengikuti bagian model: kepala, leher, dada, perut, panggul, lengan atas, lengan bawah, tangan, paha, betis, dan kaki. Titik potong yang sudah putus memisahkan kotaknya menjadi ragdoll sendiri.
  - Tiap sendi punya kelenturan (compliance) dan batas gerak sesuai anatomi: siku dan lutut hanya menekuk ke satu arah, leher lebih lentur dari punggung, bahu dan pinggul bisa berputar luas, dan tidak ada sendi yang menekuk ke arah yang mustahil kecuali tulangnya patah atau sendinya lepas, yang membuat batas sendi itu longgar.
  - Kondisi tubuh mengubah kelenturan: pingsan dan mati lemas, kaku mayat membuat sendi kaku bertahap sesuai waktu, patah tulang menambah titik tekuk di tengah tulang, dan orang yang masih setengah sadar menahan sedikit (kepala dan tangan melindungi diri).
  - Kontak dengan blok memakai bentuk tabrakan blok yang asli, termasuk tangga, slab, pagar, dan tepi, dengan gesekan sesuai bahan (es licin, lumpur menahan), supaya tubuh bisa melipat di tepi, merosot di tangga, dan nyangkut.
  - Ragdoll yang diam tidur dan tidak dihitung sampai blok di sekitarnya berubah, ada yang menabrak, atau ada gaya baru. Ragdoll jauh dari pemain memakai substep lebih sedikit atau dibekukan dalam pose terakhir.
  - Hasilnya deterministik: awal dan dunia yang sama menghasilkan gerak yang sama, supaya server dan klien sinkron di multiplayer. Server menentukan posisi akhir dan klien menginterpolasi di antaranya.
  - Ditulis di core Rust, banyak ragdoll dihitung paralel di thread pool, dan batch besar bisa dikirim ke iGPU sesuai aturan multi-GPU di lanjutan-1, dengan tes yang membandingkan hasil CPU dan GPU harus sama.
  - Tidak boleh ada ragdoll yang meledak, bergetar terus, atau melayang. Ada batas kecepatan dan pemulihan otomatis kalau angka tidak valid, dengan log untuk debug.
  - Tes: jatuh dari ketinggian, jatuh di tangga dan tepi, ditendang, ditumpuk, di dalam air, di tandu, ratusan ragdoll sekaligus di overlay performa, dan perbandingan sinkron dua klien.
- `L4-184` **Potongan dan mayat bisa ditendang dan dipukul:** berjalan ke kepala menendangnya, ke tubuh mendorongnya, dan pukulan melempar ke arah menjauh dari pukulan, lebih jauh saat berlari, dan jatuh dari tepi atau tangga dengan melipat.
- `L4-185` **IK dua tulang:** siku dan lutut ditekuk dengan inverse kinematics dua segmen supaya tangan dan kaki tepat mendarat di sasaran, misalnya tangan memegang luka, kaki di anak tangga, atau tangan penolong di dada pasien.
- `L4-186` **Anggota hilang berpengaruh ke gerak:** satu kaki membuat pemain melompat-lompat lebih lambat dengan lompatan lemah, tanpa kaki merangkak, tanpa anggota sama sekali tidak bisa bergerak, dan mob tanpa lengan tidak bisa memukul dan menjatuhkan busurnya. Sesuaikan dengan sistem cacat, kruk, dan kaki palsu yang sudah ada.
- `L4-189` **Tes visual otomatis:** contoh cara AGENTS.md: tes yang membuka game, membuat dunia uji, menjalankan langkah-langkah, mengukur, dan mengambil screenshot, termasuk tes beban dengan kerumunan zombie cacat untuk membandingkan frame rate antar build. Buat tes serupa untuk RealHumanCraft dan pakai screenshot-nya di alur persetujuan efek 3D.

# Bab 7. Luka, darah, gore, dan efek 3D

### `A-5` LUKA, BEKAS LUKA, DAN INFEKSI

- Jenis luka: lecet, memar, sayatan, tusukan, luka tembus proyektil, luka bakar, patah tulang terbuka, robek.
- Luka tampil di skin pemain sebagai layer tekstur dinamis di posisi kena (bukan cuma ikon HUD), terlihat di FPP (tangan) dan TPP.
- Tahap penyembuhan: luka segar (berdarah) -> tertutup -> keropeng -> bekas luka. Visualnya berubah tiap tahap.
- Bekas luka permanen di skin (sayatan jadi garis, luka bakar jadi kulit berbeda warna, jahitan meninggalkan pola). Config: bekas luka permanen atau memudar.
- Luka yang nggak dibersihkan bisa infeksi: demam, efek pandangan, HP turun pelan. Diobati antiseptik atau antibiotik.

### `A-6B` LUBANG LUKA DAN PROYEKTIL YANG MENANCAP

- Proyektil (panah, trident, baut crossbow, dan senjata dari mod lain kalau ada API-nya) bisa menancap di bagian tubuh yang kena, di posisi dan sudut asli tabrakannya, dengan kedalaman sesuai gaya.
- Proyektil yang menancap tampil di model TPP, di tangan/lengan pada FPP, dan ikut bergerak dengan bagian tubuhnya (ikut animasi jalan, ikut ragdoll saat mati).
- Selama menancap: luka nggak bisa sembuh, nyeri tinggi, gerak bagian itu terganggu. Pendarahannya kecil karena tertahan proyektil.
- Cara mencabut:
  - Cabut paksa: cepat, tapi pendarahan langsung naik dan bisa robek lebih parah. Panah bisa patah, ujungnya tertinggal di dalam.
  - Cabut pakai alat (tang/medkit bedah): lebih lama, pendarahan kecil, ujung yang tertinggal bisa diambil.
  - Patahkan batangnya saja: gerak lebih leluasa, tapi ujung tetap di dalam dan bisa infeksi.
  - Pemain lain bisa mencabutkan, termasuk dari mayat/ragdoll, dan panahnya bisa diambil lagi sebagai item kalau nggak patah.
- Lubang luka: luka tembus dan tusukan tampil sebagai lubang dengan kesan kedalaman (tekstur gelap + geometri kecil yang masuk ke dalam), ada lubang masuk dan lubang keluar kalau tembus. Di mode gore "penuh", lubang besar dari ledakan atau senjata berat bisa tembus pandang.
- Lubang berdarah aktif (netes, mengalir ke bawah mengikuti gravitasi dan posisi tubuh), lalu ikut tahap sembuh di bagian 5 sampai jadi bekas luka.
- Ragdoll dinamis: proyektil yang menancap menambah massa dan bisa nyangkut di blok; ragdoll yang kena panah lagi setelah mati tetap bereaksi (terdorong, panah baru ikut menancap).
- Animasi wajib: reaksi saat tertancap per bagian tubuh, pegang panah yang menancap, cabut paksa, cabut pakai alat, patahkan batang, mencabutkan di pemain lain atau di ragdoll.

### `A-10` GORE

- Partikel darah sesuai luka (semburan arteri, tetes luka kecil), noda di blok yang memudar, jejak darah saat merangkak.
- Dismemberment dari ledakan atau senjata tajam, potongan jadi ragdoll terpisah. Organ bisa terlihat pada luka parah.
- Config client: off / ringan / penuh. Default "ringan".

### `L3-3` Efek luka dan darah realistis

- `L3-3.1` Bentuk luka ikut penyebabnya: sayatan memanjang, tusukan kecil tapi dalam, memar berubah warna seiring hari, luka bakar ikut derajatnya, luka tembak punya lubang masuk dan keluar.
- `L3-3.2` Darah arteri menyembur berdenyut ikut detak jantung, darah vena mengalir stabil, luka kecil cuma merembes. Alirannya melemah kalau tekanan darah turun dan berhenti kalau jantung berhenti.
- `L3-3.3` Darah membeku pelan, genangannya melebar ikut permukaan blok, lalu mengering dan menggelap. Hujan dan air membersihkannya pelan-pelan.
- `L3-3.4` Jumlah darah yang keluar sesuai volume darah tubuh, jangan berlebihan seperti film.
- `L3-3.5` Intensitas efek bisa diatur atau dimatikan di config.

### L3: Luka dan gore

- `L3-7.19` **Patah tulang terbuka:** tulang yang menonjol terlihat di model sampai ditangani dan dibidai.
- `L3-7.20` **Luka bakar bertahap:** kulit memerah, melepuh, lalu menghitam sesuai derajat luka bakar, dan berubah selama penyembuhan.
- `L3-7.21` **Pecahan kaca dan serpihan:** menembus kaca atau kena ledakan menimbulkan banyak luka sayat kecil, dan serpihan yang tertancap harus dicabut.
- `L3-7.22` **Bekas serangan di blok:** panah, peluru, dan tebasan yang meleset meninggalkan bekas di dinding dan blok, memakai kolam decal yang dibatasi.
- `L3-7.23` **Mayat membusuk bertahap:** mayat yang dibiarkan berubah warna, membengkak, dikerumuni lalat, lalu tinggal tulang, sesuai waktu, suhu, dan apakah di dalam air.
- `L3-7.24` **Luka tembus:** panah, tombak, atau proyektil yang menembus tubuh meninggalkan luka masuk dan luka keluar di dua sisi model, dengan pendarahan dari keduanya.
- `L3-7.25` **Kedalaman luka berlapis:** luka dangkal hanya di kulit, luka sedang memperlihatkan lapisan daging, dan luka paling parah sampai ke tulang, dengan tampilan dan pendarahan yang berbeda di tiap lapisan.
- `L3-7.26` **Luka cakaran:** serangan serigala, beruang, kucing, atau zombie meninggalkan tiga atau empat garis luka sejajar sesuai arah cakaran.
- `L3-7.27` **Luka benda tumpul:** palu, batu, atau pukulan berat menimbulkan memar gelap, bengkak, dan bentuk yang sedikit penyok di bagian yang kena, bukan sayatan.
- `L3-7.28` **Cipratan sesuai arah serangan:** darah memercik ke arah yang mengikuti ayunan atau arah tembakan, mengenai blok, baju, dan orang di dekatnya.
- `L3-7.29` **Darah di kamera FPP:** cipratan yang sangat dekat membuat noda darah sebentar di layar FPP yang memudar sendiri, dan bisa dimatikan di config.
- `L3-7.30` **Tetesan darah saat berjalan:** orang yang berdarah meninggalkan jejak tetesan di tanah, makin rapat dan besar kalau pendarahannya makin parah, dan bisa diikuti seperti jejak kaki.
- `L3-7.31` **Darah membeku di luka:** luka yang mulai berhenti berdarah terlihat menggumpal dan menggelap di model.
- `L3-7.32` **Pemotongan bertahap:** tebasan lemah hanya melukai, dan anggota tubuh baru bisa terpotong oleh tebasan kuat atau tebasan berulang di tempat yang sama, sesuai ketajaman dan berat senjata.
- `L3-7.33` **Potongan tubuh sebagai item:** anggota tubuh yang terlepas menjadi item yang bisa dibawa. Kalau masih segar dan dibawa ke klinik cukup cepat, dokter bisa mencoba menyambungnya dengan peluang berhasil yang ikut waktu dan kondisinya.
- `L3-7.34` **Ujung amputasi:** bagian yang terpotong terlihat berbeda sebelum dirawat (luka terbuka dan berdarah), setelah dirawat (diperban), dan setelah sembuh (tertutup bekas luka).
- `L3-7.35` **Luka tetap terlihat di mayat:** semua luka terakhir terbawa ke mayat, sehingga bisa dipakai untuk penyelidikan penyebab kematian.
- `L3-7.36` **Mayat didatangi hewan:** bangkai yang dibiarkan di luar bisa didatangi serigala, rubah, atau burung pemakan bangkai, yang mempercepat rusaknya mayat.
- `L3-7.37` **Mayat mob ikut sistem:** zombie, skeleton, hewan, dan mob lain juga meninggalkan mayat dengan luka sesuai jenis tubuhnya (misalnya tulang retak untuk skeleton), memakai batas jumlah mayat dan LOD yang sama.
- `L3-7.38` **Luka tembak dari mod senjata:** kalau mod senjata terpasang, ukuran luka, kedalaman, dan pendarahan ikut kaliber dan jarak tembak, dan peluru bisa tertinggal di dalam tubuh sampai dikeluarkan lewat operasi.
- `L3-7.39` **Luka dalam akibat ledakan:** ledakan dekat bisa melukai organ dalam (paru, telinga dalam, perut) tanpa luka yang terlihat dari luar, sehingga baru ketahuan lewat gejala atau pemeriksaan.
- `L3-7.40` **Tertusuk saat jatuh:** jatuh ke panah yang menancap, pagar runcing, atau jebakan berpaku membuat tubuh tertusuk dengan luka sesuai benda dan kecepatan jatuh.
- `L3-7.41` **Patah tulang terlihat bengkok:** lengan atau kaki yang patah terlihat bengkok tidak wajar di model sampai dibidai atau dioperasi.
- `L3-7.42` **Genangan darah mengalir:** darah di permukaan mengalir turun mengikuti kemiringan blok dan tangga, lalu berhenti dan mengering.
- `L3-7.43` **Tangan berdarah di FPP:** tangan pemain terlihat kena darah setelah mengobati, mencabut benda, atau bertarung, dan hilang setelah dicuci dengan air.
- `L3-7.44` **Armor penyok dan bolong:** armor yang kena serangan terlihat penyok, tergores, atau berlubang di bagian yang kena, dan perlindungan di bagian itu turun sampai diperbaiki.
- `L3-7.45` **Darah di salju dan pasir:** darah di salju dan pasir terlihat lebih jelas dan lebih lama hilang, dan bisa diikuti seperti jejak.
- `L3-7.46` **Senjata meneteskan darah:** senjata yang baru melukai meneteskan darah sebentar ke tanah sampai kering atau dibersihkan.
- `L3-7.47` **Jejak kaki berdarah:** menginjak genangan darah membuat jejak kaki merah selama beberapa langkah yang makin pudar.
- `L3-7.48` **Perkiraan waktu kematian:** dokter atau pemain dengan keahlian medis bisa memperkirakan kapan seseorang meninggal dari kaku mayat, suhu jasad, dan tahap pembusukan.
- `L3-7.49` **Luka pertahanan:** luka di lengan dan tangan menunjukkan korban sempat menangkis serangan, dan terlihat saat penyelidikan mayat.
- `L3-7.50` **Mencocokkan senjata:** bentuk dan ukuran luka bisa dicocokkan ke jenis senjata (pedang, kapak, pisau, panah, palu, cakaran, gigitan) saat penyelidikan.
- `L3-7.51` **Syok melihat luka sendiri:** saat pertama kali melihat luka parah di tubuhnya sendiri, layar pemain sempat buram dan napasnya cepat, lalu kembali normal. Villager juga bisa panik atau pingsan.
- `L3-7.52` **Menahan sakit:** saat dijahit, dicabut benda, atau dioperasi tanpa bius, pasien menggigit gigi, mengepal tangan, dan sesekali tersentak, dengan suara rintihan.
- `L3-7.53` **Pucat karena kehilangan darah:** makin banyak darah hilang, kulit makin pucat dan bibir makin putih, bertahap sesuai volume darah.
- `L3-7.54` **Luka kepala berdarah lebih deras:** luka kecil di kepala dan wajah berdarah lebih banyak daripada luka seukuran di bagian lain, sesuai kenyataan, walaupun tidak selalu berbahaya.
- `L3-7.55` **Luka dari serpihan tulang:** patah tulang yang sangat parah bisa merobek kulit dari dalam, menjadi patah tulang terbuka dengan risiko infeksi tinggi.

### L3: Pertolongan di tempat

- `L3-7.115` **Memar dari jatuh:** jatuh dari tempat tinggi menimbulkan memar di bagian tubuh yang menghantam tanah lebih dulu, dihitung dari benturan ragdoll, dan memar berubah warna seiring hari.
- `L3-7.120` **Luka gores duri:** melewati semak berduri atau semak beri membuat luka gores tipis di bagian tubuh yang menyentuhnya.
- `L3-7.121` **Lecet:** jatuh, terseret, atau tersandung membuat lecet di lutut, siku, dan telapak tangan.
- `L3-7.122` **Bekas gigitan zombie:** gigitan zombie meninggalkan bekas gigi yang terlihat di model dan menjadi tanda untuk pemeriksaan infeksi.
- `L3-7.123` **Bekas luka di wajah:** bekas luka besar di wajah terlihat oleh villager, yang bereaksi berbeda (takut, kasihan, atau segan) sesuai sifatnya.
- `L3-7.124` **Pucat kebiruan:** kulit dan bibir menjadi pucat kebiruan saat kekurangan oksigen, misalnya saat tenggelam, tercekik, atau paru terluka.

### L3: Fitur baru

- `L3-4.10` **Bekas jahitan:** luka yang dijahit meninggalkan garis jahitan di skin dan model sampai sembuh, lalu berubah jadi bekas luka tipis.

### L4: Gore 3D

Acuan rasanya mod "Limb by Limb" dan mod dismemberment Java sejenis: anggota tubuh yang lepas menjadi benda 3D sungguhan, bukan sekadar hilang dari model. Ini hanya acuan rasa, jangan menyalin model, tekstur, atau kode dari mod mana pun.
- `L4-24` **Model bersegmen:** model pemain, villager, dan zombie dipecah menjadi segmen yang lebih banyak (kepala, leher, dada, perut, lengan atas, lengan bawah, tangan, paha, betis, kaki) di Blockbench, memakai kerangka yang sama dengan sistem tubuh, sehingga potongan bisa terjadi di beberapa titik per anggota tubuh. Titik potong ada 28: tiap lengan 6 (bahu, lengan atas, siku, lengan bawah, pergelangan, dan jari-jari tangan), tiap kaki 6 (pangkal paha, paha, lutut, betis, pergelangan kaki, dan jari-jari kaki), leher 1, pinggang 1, dan tiap telinga 1. Kehilangan jari memengaruhi genggaman senjata dan alat, dan kehilangan jari kaki memengaruhi keseimbangan dan lari. Potongan terjadi di titik terdekat dari tempat serangan kena, dan jumlah titik bisa ditambah atau dikurangi di config sesuai performa.
- `L4-25` **Potongan jadi benda 3D:** anggota tubuh yang terpotong menjadi entity 3D dengan fisika ragdoll sendiri (terpental, berguling, memantul, tersangkut), membawa pakaian, armor, item yang dipegang, luka, dan noda darahnya, lalu bisa diambil sebagai item seperti di prompt sebelumnya.
- `L4-26` **Penampang potongan:** di ujung potongan dan di bagian tubuh yang tersisa dipasang tutup mesh 3D yang menunjukkan lapisan kulit, daging, dan tulang sesuai titik potong, dengan bentuk yang ikut jenis senjata (tebasan rata, robekan tidak rata, hantaman hancur). Struktur dalam terlihat sebagai geometri 3D, bukan gambar datar: kulit di luar, lapisan lemak tipis, otot, pembuluh darah besar, dan tulang di tengah dengan penampang tulang (bagian luar keras dan sumsum di dalam). Struktur ini disiapkan per titik potong sesuai anatomi bagian itu, misalnya dua tulang di lengan bawah dan betis, satu tulang di lengan atas dan paha, dan ruas tulang di leher. Penampang yang sama terlihat di potongan yang lepas dan di bagian tubuh yang tersisa.
- `L4-27` **Luka 3D berkedalaman:** luka besar tidak hanya berupa tekstur, tapi punya kedalaman lewat lapisan mesh atau decal berkedalaman (parallax), sehingga terlihat cekung dari samping dan dari dekat di FPP.
- `L4-28` **Darah 3D:** semburan, tetesan, dan genangan darah memakai partikel 3D yang terkena gravitasi dan bertabrakan dengan blok dan tubuh, lalu menjadi decal saat mendarat.
- `L4-29` **Potongan di dunia:** potongan tubuh membusuk bertahap seperti mayat, bisa didatangi hewan, dan dibatasi jumlahnya per area sesuai batas komputasi.
- `L4-30` **Gore bisa diatur:** intensitas, jumlah potongan, penampang, dan darah 3D bisa diatur atau dimatikan di config, dengan pilihan sensor (potongan diganti efek sederhana tanpa penampang).
- `L4-31` **Performa:** segmen dan penampang disiapkan sebelumnya per titik potong (bukan memotong mesh secara bebas saat runtime), fisika potongan dihitung di Rust dengan LOD, dan potongan yang jauh disederhanakan atau dihapus lebih cepat.
- `L4-32` **Potongan tidak bersih:** tebasan senjata tumpul atau tebasan lemah bisa membuat anggota tubuh hanya setengah putus, masih menggantung oleh kulit dan otot, dan terayun mengikuti gerak sampai dipotong dokter atau lepas sendiri.
- `L4-33` **Tulang menonjol dari potongan:** di potongan yang tidak rata, ujung tulang yang patah menonjol keluar dari penampang dengan bentuk patahan yang tajam.
- `L4-34` **Jari terpotong satu per satu:** jari tangan dan jari kaki bisa terpotong satu per satu sesuai tempat serangan kena, dengan pengaruh ke genggaman dan keseimbangan sesuai jumlah dan jari mana yang hilang.
- `L4-35` **Semburan berdenyut dari potongan:** darah arteri dari potongan menyembur berdenyut mengikuti detak jantung, melemah pelan seiring tekanan darah turun, dan berhenti saat diikat tourniquet atau jantung berhenti.
- `L4-36` **Darah mengalir di pakaian:** noda darah di pakaian turun dari luka mengikuti gravitasi dan bentuk tubuh, meresap, dan menetes dari ujung kain.
- `L4-37` **Batuk darah:** luka di paru atau tenggorokan membuat korban batuk dengan cipratan darah kecil dari mulut.
- `L4-38` **Luka koyak gigitan hewan:** gigitan serigala, beruang, atau hewan liar meninggalkan luka koyak dengan tepi sobek tidak rata dan bekas taring.
- `L4-39` **Luka tembus berserpih:** peluru atau panah yang mengenai tulang membuat luka keluar lebih besar dan tidak rata, dengan serpihan tulang yang bisa tertinggal di dalam.
- `L4-40` **Kulit terkelupas:** gesekan keras, luka bakar berat, atau terseret jauh membuat lapisan kulit terkelupas dan memperlihatkan lapisan di bawahnya.
- `L4-41` **Genangan di bawah mayat:** setelah meninggal, genangan darah di bawah mayat melebar pelan lalu berhenti dan mengering, sesuai luka dan sisa darah.
- `L4-42` **Ekspresi terakhir:** wajah mayat menyimpan ekspresi saat meninggal (kaget, kesakitan, tenang), sampai berubah karena kaku mayat dan pembusukan.
- `L4-43` **Organ dalam terlihat:** luka dada atau perut yang sangat parah memperlihatkan organ 3D sederhana bergaya Minecraft (usus, paru, tulang rusuk), memakai lapisan yang sama dengan penampang potongan, dan menjadi tanda butuh operasi darurat.
- `L4-44` **Tulang rusuk patah terlihat:** rusuk yang patah parah membuat dada terlihat penyok atau tidak simetris di model, dengan napas yang lebih pendek di sisi itu.
- `L4-45` **Tengkorak retak:** luka kepala berat memperlihatkan retakan di tulang kepala sebagai geometri 3D, dengan risiko gegar dan pendarahan otak.
- `L4-46` **Kepala terpotong membawa ekspresi:** kepala yang lepas tetap membawa ekspresi terakhir pemiliknya, sesuai sistem ekspresi terakhir mayat.
- `L4-47` **Potongan bisa ditumpuk dan dibawa:** potongan tubuh bisa disimpan di peti, tas, atau gerobak, dengan berat sesuai bagiannya, dan tetap membusuk sesuai waktu dan tempat penyimpanan.
- `L4-48` **Potongan membeku di tempat dingin:** potongan tubuh dan mayat di salju, es, atau tempat dingin membusuk jauh lebih lambat dan tampak membeku.
- `L4-49` **Kabut darah:** serangan sangat keras atau ledakan dekat menimbulkan semburan halus seperti kabut merah sebentar, memakai partikel voxel paling kecil, lalu mengendap menjadi bintik-bintik di sekitarnya.
- `L4-50` **Darah di kamera FPP saat kena muka:** cipratan darah yang mengenai wajah pemain menempel lebih lama di layar FPP dan bisa dilap dengan tombol sendiri memakai animasi tangan menyeka muka, dan bisa dimatikan di config.
- `L4-51` **Cap tangan berdarah:** memegang dinding, pintu, atau benda saat tangan berdarah meninggalkan cap tangan berdarah yang bisa dibersihkan, dan bisa dipakai sebagai petunjuk penyelidikan.
- `L4-52` **Serat otot robek terlihat:** luka dalam di paha, lengan, atau betis memperlihatkan serat otot 3D yang robek di dalam luka, memakai lapisan otot dari penampang potongan.
- `L4-53` **Potongan segar berkedut dan bisa disambung:** anggota tubuh yang baru lepas berkedut sebentar sebelum diam, sebagai tanda masih segar. Selama masih segar, potongan bisa disambung kembali (replantasi) di klinik oleh dokter berkeahlian tinggi, melanjutkan sistem penyambungan di prompt sebelumnya. Kesegaran turun seiring waktu dan ditampilkan saat potongan diperiksa. Membungkus potongan dengan kain bersih dan menyimpannya di wadah dingin berisi es memperpanjang waktu segarnya, sedangkan dibiarkan di tempat panas atau kotor mempercepat busuknya. Hasil sambungan bisa berhasil penuh, berhasil dengan gerak terbatas, atau gagal dan harus diamputasi lagi, dengan peluang yang ikut kesegaran, kebersihan potongan, rapi atau tidaknya potongan, dan keahlian dokter. Potongan juga bisa ditanam ke orang lain sebagai cangkok dengan peluang lebih kecil dan risiko ditolak tubuh, yang butuh golongan darah cocok dan obat rutin.
- `L4-54` **Pola cipratan menunjukkan arah serangan:** pola noda darah di dinding, lantai, dan benda memanjang sesuai arah dan kecepatan cipratan, sehingga saat penyelidikan bisa dibaca dari mana serangan datang, posisi korban, dan jenis senjata.
- `L4-55` **Animasi operasi menyambung:** saat replantasi, dokter menyambung secara bertahap dengan animasi: membersihkan potongan, menyambung tulang, menyambung pembuluh darah, lalu menjahit otot dan kulit. Tiap tahap bisa gagal kalau dokter lelah, cahaya kurang, atau pasien tidak stabil.
- `L4-56` **Kotak es medis:** wadah 3D khusus untuk menyimpan potongan tubuh atau organ, berisi es yang mencair pelan dan harus diganti. Selama esnya masih ada, kesegaran isinya turun jauh lebih lambat.
- `L4-57` **Bank darah dingin:** kantong darah lebih awet kalau disimpan di lemari atau ruang dingin klinik, dan kantong yang dibiarkan di suhu biasa cepat rusak dan tidak bisa dipakai.
- `L4-58` **Pembuluh darah terlihat di potongan:** di penampang potongan, pembuluh darah besar terlihat dan masih menyemburkan darah sampai dijepit dokter atau penolong memakai penjepit dengan animasi, yang menghentikan semburan dari pembuluh itu.
- `L4-59` **Darah menetes dari potongan yang dibawa:** potongan tubuh yang dibawa tanpa dibungkus meneteskan darah di sepanjang jalan, meninggalkan jejak tetesan yang bisa diikuti dan menarik zombie atau hewan pemangsa.
- `L4-60` **Luka bertumpuk:** beberapa serangan di tempat yang sama menumpuk menjadi satu luka yang makin lebar dan dalam, dengan geometri dan pendarahan yang ikut bertambah, bukan beberapa luka terpisah yang saling menimpa.
- `L4-61` **Darah kering mengelupas:** noda darah lama di kulit dan pakaian mengering, retak, lalu mengelupas pelan sebelum hilang atau dibersihkan.
- `L4-62` **Luka di telapak tangan dan kaki:** menginjak paku, pecahan kaca, atau jebakan, dan menggenggam bilah pisau atau pedang menimbulkan luka di telapak, yang membuat jalan pincang atau genggaman melemah sampai sembuh.
- `L4-63` **Anggota setengah putus ikut ragdoll:** bagian tubuh yang masih tersambung serat atau kulit menjadi kotak ragdoll sendiri yang disambung sendi sangat lentur, sehingga menggantung, berayun mengikuti gerak tubuh, dan terseret saat tubuh jatuh. Sambungan itu bisa putus kalau ditarik, tersangkut, atau terkena serangan lagi, memakai sistem serat yang meregang lalu putus.
- `L4-64` **Mayat bergeser saat ditusuk:** menusuk, membacok, atau menancapkan senjata ke mayat atau orang pingsan memberi dorongan kecil ke kotak ragdoll di titik kena, sehingga tubuhnya terguncang dan bergeser sedikit, dan senjata yang menancap ikut terbawa saat tubuh bergerak.
- `L4-65` **Menyeret tubuh:** pemain atau villager bisa menyeret orang pingsan, terluka, atau mayat dengan memegang kedua tangan, satu tangan, kerah, atau kaki. Bagian yang dipegang mengikuti tangan penyeret lewat sendi ke ragdoll, sisa tubuh terseret di tanah dengan kepala dan kaki yang tertinggal, langkah penyeret lebih lambat sesuai berat, dan seretan meninggalkan jejak di tanah, salju, atau darah. Menyeret orang dengan patah tulang atau luka parah menambah nyeri dan memperparah lukanya.
- `L4-66` **Terbawa ledakan:** ledakan memberi dorongan ke tiap kotak ragdoll sesuai jarak dan arah dari pusat ledakan, sehingga tubuh terpental, berputar, dan mendarat realistis. Orang yang masih sadar bisa langsung pingsan, dan anggota tubuh yang sudah terluka atau paling dekat dengan ledakan bisa putus di titik potong terdekat dengan sobekan kasar.
- `L4-67` **Anggota terlempar oleh pukulan keras:** serangan sangat keras yang memutus anggota tubuh memberi potongan itu kecepatan dan putaran sesuai arah dan kekuatan serangan, sehingga terbang, berputar, lalu jatuh dan berguling sebagai ragdoll, dengan cipratan darah mengikuti lintasannya.
- `L4-68` **Aliran darah mengikuti posisi tubuh:** darah dari luka mengalir mengikuti gravitasi sesuai posisi ragdoll saat itu: luka di sisi bawah menetes ke tanah dan membentuk genangan, luka di sisi atas mengalir ke samping tubuh, dan arahnya berubah kalau tubuh dibalik atau dipindah.
- `L4-69` **Usus terburai:** luka terbuka yang sangat parah di perut membuat sebagian usus keluar sebagai rantai ruas 3D bergaya Minecraft yang ikut ragdoll, menggantung, dan terseret. Kondisi ini darurat: pasien cepat syok, risiko infeksi tinggi, dan penolong harus menutupnya dengan kain basah bersih sebelum dioperasi. Bisa disensor lewat opsi gore.

### L4: Semua efek jadi 3D

Rombak semua efek visual mod ini supaya berbentuk 3D, bukan tekstur datar atau partikel 2D, dengan tetap memakai gaya kotak-kotak Minecraft (voxel dan cuboid kecil) supaya menyatu dengan dunia.
- `L4-70` **Darah 3D:** semua darah (semburan, tetesan, cipratan, genangan, noda di baju dan senjata, darah di air) memakai partikel voxel 3D yang terkena gravitasi dan bertabrakan, lalu menjadi decal tipis berkedalaman di blok, bukan gambar datar.
- `L4-71` **Luka 3D:** sayatan, tusukan, cakaran, gigitan, luka tembak, luka bakar, lecet, dan patah tulang terbuka punya geometri sendiri (cekungan, tepi luka, tulang yang menonjol), sehingga terlihat timbul atau cekung dari samping dan dari dekat di FPP. Memar dan pucat boleh tetap berupa perubahan warna.
- `L4-72` **Benda medis 3D:** perban, gips, bidai, penyangga leher, infus dan selangnya, jahitan, kateter, masker, sarung tangan, dan prostetik terpasang sebagai model 3D di tubuh, ikut pose dan ragdoll, dan berubah tampilan (perban kotor, gips retak).
- `L4-73` **Model villager 3D:** remodel villager supaya lebih detail tapi tetap bergaya Minecraft: wajah dengan hidung, mata, dan mulut yang bisa berekspresi, rambut, pakaian berlapis sesuai profesi dan musim, dan tubuh bersegmen yang sama dengan pemain dan zombie, sehingga semua sistem tubuh berlaku.
- `L4-74` **Model zombie 3D:** zombie memakai model bersegmen yang sama dengan bagian remodel zombie, dengan kulit, daging yang terbuka, pakaian robek, dan bekas gigitan sebagai geometri 3D.
- `L4-75` **Pakaian dan armor 3D:** pakaian dan armor punya lapisan 3D yang bisa robek, penyok, berlubang, dan terkena noda di bagian yang kena serangan.
- `L4-76` **Efek tubuh 3D:** uap napas, keringat, air mata, muntah, liur, dan lalat memakai partikel voxel 3D kecil, bukan sprite datar.
- `L4-77` **Potongan tubuh dan mayat 3D:** sudah diatur di bagian gore 3D, dan mayat membusuk bertahap dengan geometri yang ikut berubah (membengkak, menyusut, sampai tinggal tulang).
- `L4-78` **Konsisten di semua mob:** hewan dan mob lain yang ikut sistem tubuh juga memakai darah, luka, dan potongan 3D sesuai jenis tubuhnya.
- `L4-79` **Performa dan pengaturan:** efek 3D memakai instancing di GPU, batas jumlah partikel dan decal per area, dan LOD (jauh dari pemain berubah jadi versi sederhana atau 2D). Config menyediakan tingkat kualitas efek (rendah, sedang, tinggi) dan pilihan kembali ke efek 2D untuk perangkat lemah. Target performa di prompt sebelumnya tetap berlaku.

### L4: Efek 3D lain

- `L4-93` **Ekspresi sakit di wajah:** pemain dan villager meringis, memejamkan mata, dan mengatupkan gigi sesuai tingkat nyeri, memakai sistem ekspresi wajah yang sudah ada.
- `L4-94` **Keringat dingin:** butir keringat 3D kecil muncul di wajah dan leher saat syok, demam, atau sangat takut.
- `L4-95` **Bibir pecah dan pucat:** bibir terlihat kering, pecah-pecah, dan pucat saat dehidrasi atau kehilangan banyak darah.
- `L4-96` **Rambut berantakan dan kotor:** rambut terlihat kusut, kotor, atau terkena darah setelah bertarung, pingsan, atau lama sakit, dan kembali rapi setelah mandi atau beristirahat.
- `L4-97` **Bekas cakaran di pintu dan dinding:** serangan zombie meninggalkan bekas cakaran dan goresan 3D di pintu, dinding kayu, dan jendela yang bisa diperbaiki tukang bangunan.
- `L4-98` **Barang berserakan setelah serangan:** setelah serangan atau perkelahian, pot pecah, kursi terbalik, barang jatuh dari rak, dan pintu rusak tetap terlihat sampai dirapikan penghuni.
- `L4-99` **Noda darah di kasur klinik:** sprei dan kasur klinik terkena darah pasien dan harus diganti, dan kasur kotor menambah risiko infeksi.
- `L4-100` **Alat operasi di meja:** pisau bedah, gunting, penjepit, dan jarum jahit terlihat sebagai model 3D di meja operasi, kotor setelah dipakai, dan bersih lagi setelah disterilkan.
- `L4-101` **Kantong darah dan botol obat 3D:** kantong darah, botol infus, dan botol obat terlihat sebagai model 3D yang isinya berkurang sesuai pemakaian.
- `L4-102` **Bekas suntikan:** titik kecil dan memar tipis muncul di tempat jarum masuk, lalu memudar setelah beberapa hari.
- `L4-103` **Bengkak 3D:** bagian tubuh yang terbentur, terkilir, patah, atau tersengat terlihat menggembung sebagai geometri 3D, bukan hanya berubah warna, lalu mengempis pelan seiring sembuh atau dikompres.
- `L4-104` **Monitor detak jantung:** layar kecil 3D di samping kasur klinik yang garisnya bergerak sesuai detak jantung pasien, berbunyi pelan tiap detak, berubah saat pasien kritis, dan menjadi garis lurus dengan bunyi panjang saat jantung berhenti.
- `L4-105` **Lampu operasi:** lampu 3D di atas meja operasi yang bisa diarahkan, membuat area operasi terang sehingga detail luka terlihat jelas. Operasi dalam cahaya redup punya peluang gagal lebih tinggi.
- `L4-106` **Defibrilator:** alat 3D dengan dua pad yang ditempel ke dada pasien dengan animasi, badan pasien tersentak saat kejut diberikan, monitor detak jantung ikut berubah, dan peluang jantung berdetak lagi ikut waktu sejak henti jantung dan keahlian penolong.
- `L4-107` **Tensimeter:** manset dipasang di lengan dan dipompa dengan animasi, jarum atau angka bergerak, dan hasil tekanan darah tercatat di pemeriksaan.
- `L4-108` **Dada naik turun:** napas terlihat dari dada yang naik turun, cepat dan dangkal saat sesak atau panik, pelan dan dalam saat tidur, dan berhenti saat napas berhenti.
- `L4-109` **Pembuluh leher berdenyut:** denyut pembuluh di leher terlihat samar saat jantung berdetak kencang, misalnya setelah berlari, saat panik, atau saat demam tinggi.
- `L4-110` **Perut membuncit karena pendarahan dalam:** pendarahan dalam di perut membuat perut perlahan membuncit dan keras, menjadi tanda bahaya yang bisa dilihat dan diraba dokter.
- `L4-111` **Jari kebiruan:** ujung jari tangan dan kaki menjadi kebiruan saat kekurangan oksigen, syok, atau sirkulasi buruk.
- `L4-112` **Melepas benang jahitan:** setelah luka sembuh, dokter mencabut benang jahitan satu per satu dengan gunting dan penjepit memakai animasi, dan meninggalkan bekas titik kecil di sekitar bekas luka.
- `L4-113` **Mata berair:** mata berair dengan butir air mata 3D kecil saat nyeri, sedih, atau terkena asap.
- `L4-114` **Tangan gemetar:** tangan gemetar halus di FPP dan TPP saat takut, kehilangan banyak darah, atau gula darah turun, yang juga membuat bidikan dan tindakan medis kurang stabil.
- `L4-115` **Jejak kaki pincang:** jejak kaki yang terluka lebih dangkal, lebih pendek, dan tidak rata, sehingga pelacak bisa tahu korban sedang pincang.
- `L4-116` **Tanda bahaya yang bisa dibaca:** kondisi gawat punya tanda yang bisa dikenali pemain tanpa HUD, misalnya bibir biru, napas tersengal, perut keras, kulit pucat berkeringat, dan mata tidak fokus. Buku panduan menjelaskan arti tiap tanda.
- `L4-117` **Pemeriksaan pupil:** menyorot mata dengan senter medis membuat pupil mengecil secara normal, sedangkan pupil yang tidak bereaksi, tidak sama besar, atau terlalu besar atau kecil menjadi tanda gegar otak, keracunan, atau kondisi kritis.
- `L4-118` **Bekas infus:** memar kecil dan bekas tusukan muncul di punggung tangan atau lipatan siku setelah jarum infus dicabut, lalu memudar dalam beberapa hari.

### L4: Standar detail efek 3D (wajib)

- **Ukuran voxel:** partikel darah dan efek tubuh memakai voxel sekitar 1/32 sampai 1/16 blok, cukup kecil untuk terlihat halus dari dekat tapi tetap bergaya Minecraft. Ukuran tetes, cipratan, dan genangan bervariasi acak, tidak seragam.
- **Resolusi tekstur:** tekstur tubuh, luka, dan pakaian memakai resolusi lebih tinggi dari vanilla (misalnya 64x64 atau 128x128 per model) supaya detail luka, jahitan, dan lapisan terlihat, dengan palet warna yang tetap cocok dengan Minecraft.
- **Lapisan luka:** tiap luka besar minimal punya tiga lapisan geometri dan warna: kulit di tepi, daging di dalam, dan tulang atau lapisan terdalam untuk luka paling parah. Tepi luka tidak rata, sedikit menggembung, dan warnanya berubah seiring waktu (segar, menggumpal, mengering, sembuh).
- **Darah berperilaku:** warna darah segar lebih terang dan basah, lalu menggelap dan kusam saat mengering. Darah meresap ke kain, mengalir di permukaan miring, menetes dari tepi blok, dan membentuk percikan memanjang sesuai arah dan kecepatan.
- **Variasi:** tidak ada dua luka, cipratan, atau genangan yang identik. Bentuk, ukuran, dan posisi diacak dari aturan, bukan dari beberapa gambar yang diulang.
- **Material:** efek basah (darah segar, keringat, air mata) sedikit mengilap, efek kering kusam, dan kain menyerap noda. Kalau shader pack aktif, pakai normal dan specular map supaya pantulan cahaya terlihat benar.
- **Gerak bersama tubuh:** semua efek yang menempel di tubuh (luka, perban, darah, pakaian robek) mengikuti pose, deformasi, dan ragdoll tanpa melayang, tertinggal, atau tembus.
- **Dari dekat di FPP:** semua efek dicek dari jarak sangat dekat di FPP dan TPP, dalam terang dan gelap, dan tidak boleh terlihat kosong, berkedip, atau tembus pandang.
- **Proses kerja:** untuk tiap jenis efek, buat contoh dulu, ambil tangkapan layar dari dekat dan dari jauh, tunjukkan ke aku, lalu lanjutkan ke efek berikutnya setelah aku setujui. Simpan contoh yang disetujui sebagai acuan untuk efek sejenis.

### L4: Acuan teknik: Limb by Limb

- `L4-172` **Permukaan sobekan bertangga:** bagian yang putus dibagi menjadi kolom-kolom kecil, sekitar setengah piksel model, dan tiap kolom berakhir di tinggi sendiri, sehingga permukaan sobekan kasar dan tidak rata seperti aslinya. Terapkan ini pada 28 titik potong RealHumanCraft, dengan potongan senjata tajam lebih rata dan sobekan tangan, gigitan, atau ledakan lebih kasar.
- `L4-173` **Lapisan jaringan di penampang:** dari luar ke dalam: kulit dengan tepi bergelombang yang basah darah di dekat tepinya dan beberapa lipatan kulit yang menggulung keluar, gumpalan lemak, berkas otot yang tiap berkasnya putus di panjang berbeda dengan celah gelap di antaranya, lalu tulang di tengah yang patah dan berongga, atau sendi tempat tulang lepas: bonggol di satu potongan dan mangkuknya di potongan lain. Makin dalam warnanya makin gelap.
- `L4-174` **Pakaian sobek terpisah dari kulit:** lapisan luar (lengan baju, celana, armor kain) adalah cangkang tipis yang sobek di tempat berbeda dari kulit dan berumbai, jadi pakaian dan kulit tidak terpotong di garis yang sama.
- `L4-175` **Kulit potongan memakai tekstur tubuh pemiliknya:** bagian luar potongan dan pangkal memakai skin pemain atau tekstur mob itu sendiri, dipetakan per sisi kotak model, sedangkan bagian dalam memakai satu tekstur gore 128x128 yang dibuat oleh skrip generator, supaya potongan zombie, villager, dan pemain tetap terlihat milik tubuhnya.
- `L4-176` **Pangkal potongan mengikuti tubuh:** pangkal di bahu, pinggul, atau leher digambar setelah model diberi pose, jadi ikut jongkok, berbalik, dan mengayun, dan darah mengalir di sisi badan di bawah lengan yang putus.
- `L4-177` **Serat jaringan yang meregang lalu putus:** saat bagian tubuh tertarik lepas, serat daging dan urat di antara dua potongan mula-mula kendur, lalu menegang dan menipis, lalu putus di saat masing-masing, dan ujungnya memantul balik ke potongannya lalu menggantung.
- `L4-178` **Tahap tahanan saat ditarik:** bagian tubuh yang ditarik melewati tahap menahan (tarikan menumpuk dan sobekan terbuka sedikit), menyerah sekaligus, lalu robek terus, dengan tabel tahap per bagian tubuh. Pakai ini untuk gigitan zombie yang menarik, tarikan hewan, dan anggota yang tersangkut.
- `L4-179` **Tulang belakang saat kepala putus paksa:** kalau kepala terlepas karena ditarik (bukan dipotong), ruas tulang belakang bisa ikut tertarik, tiap ruas punya badan ruas, tonjolan ke belakang, tonjolan samping, dan cakram di bawahnya, makin ke bawah makin lebar, dengan sumsum tulang belakang menggantung di ujungnya. Ini sesuai dengan penampang leher yang memperlihatkan ruas tulang.
- `L4-180` **Simulasi sebagai fungsi murni waktu:** serat yang putus, tahap sobekan, dan semburan darah dihitung dari waktu dan posisi potongan, bukan dari angka acak per frame, supaya hasilnya sama di semua pemain multiplayer dan di frame rate berapa pun. Mesh potongan dibuat sekali per varian dan pengaturan gore, lalu disimpan di cache.
- `L4-181` **Darah per detak jantung:** luka segar menyemburkan darah mengikuti detak lalu menetes, sesuai sistem semburan berdenyut yang sudah ada.
- `L4-182` **Noda darah di blok:** tetesan yang jatuh tegak menjadi bundar dan yang jatuh miring memanjang, noda di dinding mengalir ke bawah, genangan membesar di tempat darah terus jatuh, lalu mengering lebih gelap dan memudar. Gabungkan dengan pool decal yang sudah ada.
- `L4-187` **Mode tanpa merah:** saat gore dimatikan, bentuk sobekan tetap sama tapi memakai warna kulit, tanpa merah dan tulang, sesuai opsi sensor yang sudah ada.
- `L4-188` **Mob yang berbeda bahan:** tengkorak (skeleton) hanya tulang tanpa darah, golem dan armor stand dari bahan sendiri, dan tiap jenis tubuh punya cara patah sendiri: tulang berongga patah miring dan retak, kayu menjadi serpihan panjang, cangkang retak memperlihatkan isinya.

# Bab 8. AI mob dan zombie

### `A-5B` GIGITAN DAN INFEKSI ZOMBIE

- Gigitan zombie jadi jenis luka sendiri, posisinya sesuai bagian yang digigit, tampil sebagai bekas gigi berdarah di skin.
- Setelah 3 gigitan (angka bisa diatur di config), pemain kena infeksi zombie. Gigitan yang langsung dibersihkan antiseptik mengurangi peluang.
- Infeksi berjalan bertahap seperti pembusukan, mulai dari bagian yang digigit:
  1. Inkubasi: demam ringan, lapar lebih cepat.
  2. Kulit di sekitar gigitan menghitam dan menyebar pelan di skin, bagian itu nyeri.
  3. Bagian itu membusuk: fungsinya turun (kaki pincang berat, lengan lemah), bau busuk (partikel), darah ikut tercemar.
  4. Menyebar ke badan: lemah, pandangan kehijauan, kadang kehilangan kendali sesaat.
  5. Mati. Bangkit jadi zombie itu opsional (config, default mati):
     - Multiplayer: pemain yang bangkit jadi zombie bisa disembuhkan pemain lain (dilemahkan dulu, lalu diberi obat penawar), kembali jadi manusia dengan cacat dari infeksinya.
     - Singleplayer: langsung respawn seperti biasa, di tempat mati tertinggal mayat (atau zombie berwujud pemain kalau opsinya aktif) yang membawa barang-barangnya.
- Cara menghentikan:
  - Amputasi bagian yang terinfeksi sebelum sampai badan. Boleh potong sendiri pakai golok, kapak, atau gergaji, dengan nyeri dan pendarahan besar, lalu harus segera ditangani.
  - Obat penawar langka (resep mahal) yang memperlambat atau menghentikan, nggak menyembuhkan kerusakan yang sudah terjadi.
- Spawn zombie dibuat natural:
  - Normalnya sedikit: cuma 1 sampai 2 zombie dalam satu area, bukan gerombolan tiap malam. Aturan spawn vanilla zombie diganti, dan jumlah ini bisa diatur di config.
  - Gerombolan 5 sampai 8 zombie cuma muncul dari event: zombie makan mayat atau bangkai (bau darah menarik zombie lain dari sekitar), suara keras (ledakan, tembakan dari mod lain), jejak darah pemain yang pendarahan, dan malam tertentu yang jarang.
  - Zombie dalam gerombolan bergerak bersama mengikuti sumber yang menarik mereka, lalu menyebar lagi kalau sumbernya hilang.
  - Server mengatur event dan jumlah supaya beban tetap ringan, dan perhitungan "daya tarik" (bau, suara, darah) dikerjakan di Rust.
- Zombie mencabik-cabik:
  - Zombie bisa menerkam, menahan, menggigit, dan merobek daging. Kalau pemain jatuh atau pingsan, beberapa zombie bisa mengerumuni dan mencabik anggota tubuh sampai putus.
  - Zombie juga makan mayat dan bangkai hewan, bagian tubuh hilang satu per satu dari ragdoll.
  - Ada aksi melepaskan diri dari cengkeraman (tekan tombol berulang).
- Animasi wajib: diterkam, digigit per bagian tubuh, dicengkeram dan melepaskan diri, potong anggota tubuh sendiri (FPP dan TPP), tahap-tahap pembusukan di skin, zombie merobek dan makan mayat, gerombolan datang mengerumuni, bangkit jadi zombie, disembuhkan kembali jadi manusia.

### `L1-10` SEMUA LOGIKA DAN AI MOB DIBANGUN ULANG DI RUST

- Semua logika AI mob dipindah ke Rust: pathfinding, pilih target, keputusan serang/kabur/mengejar, persepsi (penglihatan, suara, bau darah), perilaku gerombolan, dan reaksi terhadap luka.
- Java cuma jadi lapisan tipis: kirim keadaan dunia sekitar mob (blok, entity terdekat, suara) ke Rust secara batch per tick, terima keputusan, lalu jalankan gerakan dan aksinya lewat AI goal/brain Minecraft.
- Pathfinding di Rust pakai cache area per chunk supaya ratusan mob nggak menghitung ulang jalur tiap tick. Mob yang jauh dari pemain dihitung lebih jarang (LOD AI).
- Mob vanilla diganti satu per satu, mulai dari zombie (paling penting buat sistem gigitan dan gerombolan), lalu hewan, lalu monster lain. Tiap mob yang sudah diganti harus tetap berperilaku masuk akal dibanding vanilla.
- Mob dari mod lain tetap pakai AI bawaannya secara default, dan bisa diikutkan ke AI Rust lewat JSON. Jangan rusak mod lain yang mengubah AI.
- Config: pilih per mob mau AI Rust atau AI vanilla, buat jaga-jaga kalau ada bentrok.
- Benchmark AI vanilla vs AI Rust dengan jumlah mob yang sama, laporkan ke aku.

### `L1-11` REAKSI MOB YANG LUKA

- Mob ikut kondisi tubuhnya: kaki luka bikin pincang dan jalan pelan, kaki hilang bikin merangkak atau nggak bisa ngejar, lengan atau kaki depan luka bikin serangan lemah.
- Mob yang pendarahan meninggalkan jejak darah yang bisa diikuti pemain, dan makin lemas kalau darahnya terus turun.
- Hewan yang luka parah cenderung kabur, monster yang luka bisa jadi lebih agresif atau mundur sesuai jenisnya (atur lewat JSON per mob).
- Mob yang pingsan atau sekarat bisa dihabisi atau dibiarkan.
- Perhitungan kondisi dan keputusan perilaku dikerjakan di Rust, Java cuma menjalankan AI goal-nya.
- Animasi wajib: mob pincang, merangkak, kabur sambil luka, sekarat, pingsan.

### `L1-29` RUANG ISOLASI, KARANTINA, DAN PENYEMBUHAN INFEKSI

- Klinik punya ruang isolasi (blok pintu dan dinding khusus, kasur isolasi) buat pasien infeksi zombie atau wabah.
- Alur infeksi zombie di klinik:
  1. Pemain atau villager yang kena gigitan atau serangan zombie dibawa ke klinik, diperiksa (tes darah, bagian 26) untuk tahu tahap infeksinya.
  2. Kalau positif, dikarantina di ruang isolasi. Pasien nggak boleh keluar sampai dinyatakan aman, dan pemain yang masuk harus pakai masker dan sarung tangan, kalau nggak bisa ikut tertular.
  3. Dokter menjalankan pengobatan: bersihkan luka, antibiotik, obat penawar zombie, dan amputasi kalau sudah menyebar.
  4. Peluang sembuh dihitung di Rust dengan probabilitas dari: tahap infeksi saat masuk, berapa lama sejak digigit, jumlah gigitan, kualitas obat, kebersihan ruang, gizi dan tidur pasien, dan keahlian dokter. Makin awal ditangani, makin tinggi peluang.
  5. Hasilnya bisa sembuh total, sembuh dengan cacat, infeksi berhenti tapi butuh obat rutin, atau gagal dan berlanjut ke tahap akhir. Kalau berubah jadi zombie di ruang isolasi, ruangannya menahan dia agar nggak kabur.
- Pemain bisa melihat persentase peluang sembuh kalau diperiksa dengan alat periksa.
- Ruang isolasi juga dipakai buat penyakit menular lain dan korban bencana massal yang terinfeksi.
- Animasi wajib: memasukkan pasien ke isolasi, memakai masker dan sarung tangan, dokter mengobati di balik kaca, pasien gelisah di kasur isolasi, pasien keluar setelah sembuh, pasien berubah jadi zombie di ruang isolasi.

### L4: Zombie

- `L4-1` **Hanya zombie biasa:** jangan menambah zombie raksasa atau varian zombie besar. Zombie tetap zombie biasa seukuran manusia (termasuk zombie mantan warga dan zombie anak dari vanilla), dan semua sistem di prompt sebelumnya memakai zombie ini.
- `L4-2` **Remodel zombie:** buat ulang model dan tekstur zombie di Blockbench supaya lebih realistis dan cocok dengan sistem tubuh mod ini (kulit pucat membusuk, pakaian robek, luka dan bekas gigitan, tubuh yang bisa kehilangan anggota). Model memakai kerangka yang sama dengan sistem tubuh sehingga hitbox, luka, amputasi, dan ragdoll tetap jalan. Zombie mantan warga tetap memakai wajah dan baju aslinya di atas model ini.
- `L4-3` **Animasi zombie:** jalan terseok tidak rata, kepala dan lengan bergerak tidak serempak, menoleh ke suara, mengendus bau darah, berlari pendek saat mengejar, tersandung, merangkak kalau kaki rusak, dan bangkit dari tanah dengan gerakan kaku. Tiap zombie punya variasi gaya jalan acak. Semua memakai aturan anti kaku dan active ragdoll.
- `L4-4` **Mencengkeram lalu menggigit:** zombie yang cukup dekat bisa mencengkeram korban (pemain, villager, atau hewan) dengan animasi menarik. Selama dicengkeram, korban bergerak lambat dan bisa meronta lewat tombol, mendorong, menyerang kepala zombie, atau dibantu orang lain. Kalau tidak lepas dalam beberapa saat, zombie menggigit bagian tubuh yang paling dekat (leher, bahu, lengan, atau tangan), memakai sistem gigitan, infeksi, dan bekas gigitan yang sudah ada. Armor di bagian itu bisa menahan gigitan. Cengkeraman sinkron di FPP dan TPP, dengan kamera FPP sedikit tertarik ke arah zombie.
- `L4-5` **Kepala titik lemah:** serangan ke kepala paling efektif membunuh zombie. Luka di badan dan anggota tubuh hanya memperlambat atau melumpuhkan sebagian, sesuai sistem tubuh zombie.
- `L4-6` **Zombie merangkak:** zombie yang kakinya putus atau patah tetap mengejar sambil merangkak dengan tangan, lebih lambat dan lebih rendah, sehingga mudah terlewat di rumput tinggi atau gelap.
- `L4-7` **Zombie mantan warga membawa cacatnya:** villager atau pemain yang berubah jadi zombie tetap membawa cacat, bekas luka, gips, atau prostetiknya saat hidup, yang memengaruhi cara jalan dan serangannya.
- `L4-8` **Zombie di air:** zombie bergerak pelan dan berat di air, bisa tenggelam ke dasar lalu berjalan di dasar, dan bisa mencengkeram dan menyeret korban ke bawah air.
- `L4-9` **Zombie terjebak:** zombie bisa terjebak di lubang, jebakan, ruang isolasi, atau ruangan yang pintunya ditutup, lalu terus menggedor dan mengerang sampai dilepas atau dibunuh.
- `L4-10` **Zombie ragu dengan cahaya:** obor, lentera, dan lampu membuat zombie ragu dan melambat saat mendekat, tapi tidak membuatnya kabur. Zombie yang lapar atau sudah melihat mangsa tetap maju.
- `L4-11` **Zombie mengikuti jejak darah:** zombie bisa mencium dan mengikuti tetesan dan jejak darah, sehingga korban yang berdarah lebih mudah dilacak, memakai sistem bau dan tetesan darah yang sudah ada.
- `L4-12` **Membakar mayat zombie:** mayat zombie paling aman dibuang dengan dibakar, sehingga tidak menularkan dan tidak menarik lalat. Membakar butuh kayu atau minyak, dan asapnya terlihat dari jauh. Mayat zombie yang dibiarkan menambah risiko wabah di sekitarnya.

### L4: Medis zombie

- `L4-13` **Membersihkan gigitan cepat:** gigitan zombie yang langsung dicuci dengan air bersih atau alkohol dan diobati dalam waktu singkat menurunkan peluang infeksi zombie, makin cepat makin besar penurunannya. Gigitan yang dibiarkan atau dibalut kotor menaikkan peluangnya.
- `L4-14` **Bekas cengkeraman:** cengkeraman zombie meninggalkan memar dan cakaran di lengan atau bahu yang terlihat di model, memakai sistem luka yang sama, dan cakaran bisa terinfeksi biasa.
- `L4-15` **Serum anti infeksi:** obat suntik untuk infeksi luka biasa (bukan infeksi zombie), dibuat di farmasi dari bahan tanaman obat dan bahan langka, atau dibeli di klinik dengan perak. Menghentikan infeksi luka di tahap awal dan memperlambatnya di tahap lanjut, dengan efek samping ringan seperti demam dan lemas sebentar. Disuntik di lengan atas memakai animasi suntik yang sudah ada.
- `L4-16` **Serum anti zombie:** serum langka untuk infeksi zombie, dibuat di farmasi atau klinik besar dari bahan sangat langka dan butuh dokter berkeahlian tinggi. Kalau disuntik di tahap awal infeksi, peluang sembuh total tinggi. Di tahap tengah, serum memperlambat infeksi dan menaikkan peluang di alur karantina dan penyembuhan yang sudah ada. Di tahap akhir, serum hampir tidak berpengaruh. Serum juga bisa dipakai sebagai pencegahan sebelum bertempur, memberi perlindungan sementara yang mengurangi peluang gigitan menular. Efek sampingnya lebih berat (demam tinggi, mual, pingsan sebentar), stoknya terbatas, dan harganya mahal.
- `L4-17` **Tes infeksi zombie:** tes darah atau alat periksa di klinik bisa mendeteksi infeksi zombie sebelum gejalanya muncul, sehingga korban bisa segera dikarantina dan diberi serum di tahap awal.
- `L4-18` **Gejala bertahap:** infeksi zombie berjalan bertahap dengan gejala yang terlihat dan terasa: demam dan lemas, mata memerah, kulit makin pucat keabuan, rasa lapar yang aneh, halusinasi ringan dan layar berubah warna, lalu kehilangan kesadaran sebelum berubah. Tiap tahap memengaruhi animasi idle, gerak, dan keputusan villager.
- `L4-19` **Bahan serum dari zombie:** sampel darah dari zombie tertentu (misalnya zombie yang baru berubah atau zombie mantan dokter) menjadi bahan langka untuk serum anti zombie. Mengambil sampel butuh alat medis dan sarung tangan, dan berisiko tertular.
- `L4-20` **Amputasi untuk menghentikan infeksi:** gigitan di tangan atau kaki bisa diamputasi cepat untuk menghentikan penyebaran infeksi zombie, dengan peluang berhasil yang ikut waktu sejak digigit dan keahlian yang melakukan. Amputasi memakai sistem amputasi, bius, dan prostetik yang sudah ada.
- `L4-21` **Karantina rumah:** kalau ruang isolasi klinik penuh, rumah keluarga korban dijadikan tempat karantina sementara, pintunya ditandai, dan dijaga penjaga. Keluarga di dalamnya tidak boleh keluar sampai dinyatakan aman.
- `L4-22` **Pelindung wajib:** dokter, perawat, dan penjaga yang mengurus korban infeksi zombie harus memakai masker dan sarung tangan. Tanpa pelindung, risiko tertular naik, dan kepala desa bisa mewajibkannya saat wabah.
- `L4-23` **Catatan wabah:** dokter mencatat jumlah warga yang terinfeksi, sembuh, dan berubah, dan catatan itu terpampang di balai desa dan masuk buku sejarah desa.

### L4: Efek 3D zombie

- `L4-80` **Pembusukan bertahap di model:** zombie yang baru berubah masih mirip manusia dengan kulit pucat, sedangkan zombie lama kulitnya mengelupas, dagingnya terbuka, dan tulangnya mulai terlihat, dihitung dari lama sejak berubah.
- `L4-81` **Mata zombie:** mata keruh, merah, atau kosong sesuai tahap busuk, dan sedikit bersinar samar di tempat gelap supaya terlihat menyeramkan tanpa menjadi lampu.
- `L4-82` **Urat menghitam:** pola urat gelap di kulit yang makin menyebar dan makin tebal seiring pembusukan.
- `L4-83` **Mulut dan gigi:** rahang yang bisa terbuka lebar saat mengerang dan menggigit, gigi kotor, patah, dan sebagian copot, memakai geometri 3D.
- `L4-84` **Bekas luka penyebab mati:** zombie membawa luka penyebab kematiannya dulu, misalnya bekas gigitan di leher atau luka sayatan, yang terlihat di model.
- `L4-85` **Darah zombie berbeda:** darah zombie lebih gelap, kental, dan lambat mengalir dibanding darah manusia, dengan warna merah kehitaman.
- `L4-86` **Lalat di sekitar zombie lama:** zombie yang sudah lama membusuk dikerumuni partikel lalat 3D kecil yang beterbangan, makin banyak di tahap busuk akhir.
- `L4-87` **Liur dan cairan menetes:** cairan menetes dari mulut zombie saat mengejar mangsa atau mengendus bau darah.
- `L4-88` **Tanpa uap napas:** zombie tidak mengeluarkan uap napas di cuaca dingin, sehingga pemain yang jeli bisa membedakannya dari orang hidup dari jauh.
- `L4-89` **Daging lebih mudah copot:** serangan ke zombie melepaskan serpihan daging dan potongan lebih banyak daripada manusia karena tubuhnya sudah membusuk.
- `L4-90` **Tanpa reaksi sakit:** zombie yang terluka tidak meringis atau memegang luka, hanya terdorong sesuai kekuatan serangan, lalu terus maju.
- `L4-91` **Kepala hancur:** serangan sangat keras ke kepala zombie menimbulkan efek kepala pecah 3D sesuai pengaturan gore, dan bisa disensor di config.
- `L4-92` **Perubahan bertahap pada korban:** pemain atau villager yang terinfeksi menunjukkan perubahan di model sebelum berubah: urat menghitam menyebar dari bekas gigitan, mata memerah, dan kulit makin pucat keabuan, sesuai tahap gejala.

# Bab 9. Medis dan pertolongan

### `A-6` ITEM MEDIS (masing-masing wajib punya animasi FPP dan TPP)

- Perban / kasa: hentikan pendarahan kecil-sedang.
- Torniket: hentikan pendarahan arteri lengan/kaki, kalau terlalu lama bagian itu rusak.
- Bidai: kaki/lengan patah.
- Kotak P3K (first aid): bersihkan luka, perban, obat dasar sekaligus, waktu pakai lebih lama.
- Antiseptik: cegah infeksi.
- Tang / alat cabut: cabut proyektil dan ujung yang tertinggal dengan pendarahan kecil.
- Kit jahit: tutup sayatan dalam, meninggalkan bekas jahitan.
- Suntikan pereda nyeri: kurangi efek nyeri (gemetar, blur, gerak lambat) untuk sementara. Overdosis kalau terlalu sering (napas melambat, pingsan).
- Adrenalin: bangun dari pingsan, tenaga sementara, detak jantung naik.
- Antibiotik: obati infeksi.
- Penawar racun dan arang aktif.
- Obat penawar zombie (langka).
- Kantong darah / infus: tambah volume darah pelan-pelan.
- Medkit bedah: perbaiki organ, butuh waktu lama dan nggak bisa sambil jalan.
- Kruk dan prostetik kaki/lengan.
- Gergaji bedah, alat sterilisasi, blok autoclave, blok pendingin medis, meja operasi, obat imunosupresan.
- Pemain lain bisa mengobati pemain yang luka atau pingsan (animasi mengobati orang lain juga).

### `A-6C` TRANSPLANTASI ANGGOTA TUBUH

- Pemain yang cacat (kaki/lengan diamputasi, atau rusak permanen sampai pincang) bisa ganti dengan anggota tubuh donor lewat operasi.
- Sumber donor: mayat pemain lain dan mayat zombie (atau mob mayat hidup humanoid lain lewat JSON). Diambil dengan gergaji bedah, jadi item "kaki/lengan donor" yang menyimpan asal, kondisi, dan kesegarannya.
- Kondisi donor ikut data luka: anggota tubuh yang patah, tertancap panah, atau hancur kena ledakan nggak bisa dipakai atau kualitasnya rendah.
- Disterilkan pakai alat sterilisasi (item kecil buat satu donor, atau blok autoclave yang butuh air dan panas). Boleh dilewati, tapi risiko infeksi berat dan gagal jauh lebih tinggi.
- Kesegaran: donor membusuk pelan, bisa diawetkan di blok pendingin medis.
- Operasi bebas, nggak wajib ikut prosedur lengkap:
  - Prosedur lengkap (meja operasi, medkit bedah, bius, sambung tulang, sambung otot, jahit, dikerjakan pemain lain) memberi hasil terbaik.
  - Pemain boleh operasi di mana saja (di lantai, di kasur), operasi diri sendiri, pakai alat seadanya (pisau biasa, benang biasa), atau melewati langkah apa pun.
  - Tiap langkah yang dilewati atau diganti menaikkan risiko: tanpa bius nyeri dan shock berat (bisa pingsan di tengah operasi), tanpa meja hasil kurang rapi, operasi sendiri lebih lambat dan aim gemetar, alat seadanya bikin bekas luka lebih parah dan fungsi anggota tubuh lebih rendah.
  - Hasil dihitung dari kombinasi langkah, alat, kondisi pasien, dan kebersihan, jadi tiap operasi bisa beda hasilnya (sukses penuh, sukses dengan cacat ringan, infeksi, gagal).
  - Ini juga berlaku buat operasi lain (cabut proyektil, jahit luka, perbaiki organ).
- Setelah operasi: masa pemulihan (gerak terbatas, pakai kruk), risiko penolakan tubuh yang dikurangi dengan obat imunosupresan (item).
- Donor zombie:
  - Kulitnya tetap kehijauan di skin pemain, bekas jahitan terlihat di sambungan.
  - Kalau sterilisasinya kurang, ada risiko infeksi zombie (efek pelan: lapar, lemah, pandangan kehijauan) yang harus diobati.
  - Opsi config buat kelebihan/kekurangan kecil (misal tahan racun tapi lebih lambat sembuh).
- Donor pemain: pakai skin donornya di bagian itu, jadi terlihat beda dari tubuh asli.
- Hasil transplantasi tersimpan permanen dan sinkron ke pemain lain.
- Animasi wajib: ambil anggota tubuh dari mayat, sterilkan di alat dan di autoclave, simpan di pendingin, baringkan pasien di meja operasi atau di lantai, operasi diri sendiri, tiap langkah operasi (FPP dokter dan TPP), reaksi pasien tanpa bius, bangun setelah operasi, jalan masa pemulihan.

### `A-5C` RACUN

- Racun masuk ke darah dan dihitung di sistem fisiologi Rust, bukan cuma efek vanilla.
- Jenis:
  - Racun laba-laba gua, ramuan racun, dan panah racun: mual, muntah, pusing, merusak hati dan ginjal pelan-pelan. Racun berat bisa bikin rusak permanen.
  - Wither: jaringan menghitam dan mati di bagian yang kena, menyebar kalau nggak diobati.
  - Keracunan makanan: dari daging mentah atau busuk, sakit perut, muntah, dehidrasi.
  - Racun dari mod lain bisa didaftarkan lewat JSON.
- Obat: penawar racun, arang aktif (buat keracunan makanan), banyak minum, dan istirahat. Opsi config apakah susu masih menghapus racun seperti vanilla.
- Animasi wajib: muntah, memegang perut, sempoyongan pusing, minum penawar, efek kamera mual dan pandangan berbayang.

### `L3-2` Animasi pakai item medis

- `L3-2.1` Semua item medis punya durasi dan tahapan, tidak boleh instan. Bisa batal kalau diserang atau bergerak, dan kalau batal efeknya tidak penuh.
- `L3-2.2` **Suntikan:** buka tutup jarum, arahkan ke titik suntik, tusuk, tekan pelan, tahan sebentar, cabut, lalu tekan bekasnya. Titik suntik ikut jenis obat:
   - Booster: subkutan di perut.
   - Pereda nyeri: intramuskular di lengan atas bagian samping.
   - Auto-injector epinefrin: paha luar, boleh tembus celana.
   - Infus dan transfusi: lipatan siku.
- `L3-2.3` **Cabut benda:** panah atau proyektil dicabut pelan dengan tarikan bertahap, badan menegang, napas tertahan, dan darah keluar setelah tercabut. Makin dalam tertancap, makin lama dan makin sakit.
- `L3-2.4` **Perban:** dililit beberapa putaran lalu diikat. Perban lama dilepas pelan.

### `L1-18` KURSI RODA

- Item kursi roda buat pemain yang kedua kakinya hilang, lumpuh pinggang ke bawah, atau sedang masa pemulihan operasi.
- Lebih cepat dari merangkak, didorong pakai tangan (butuh minimal satu lengan, dua lengan lebih cepat). Susah di tanjakan dan nggak bisa naik tangga atau blok setinggi satu, butuh ramp (slab/stairs). Bisa didorong pemain lain dari belakang.
- Bisa jatuh terguling di turunan curam atau kalau kena hantaman, pemain ikut jatuh.
- Bisa di-craft dari kayu (lambat) sampai besi (cepat), dan dokter NPC bisa menjual atau meminjamkan.
- Animasi wajib: naik dan turun kursi roda, mendorong roda, didorong orang lain, terguling, FPP tangan memutar roda.

### `L1-19` TAS MEDIS

- Item tas khusus alat dan obat medis dengan slot sendiri, nggak makan tempat inventaris utama. Bisa dipakai di punggung dan kelihatan di model TPP.
- Tingkat tas: kain (kecil), kulit (sedang), tas paramedis (besar, buat paramedis dan dokter).
- Akses cepat lewat tombol, dan alat di tas bisa dipakai langsung saat mengobati tanpa memindah ke hotbar.
- Animasi wajib: membuka tas, mengambil alat, memasang dan melepas tas.

### `L1-20` TANDU, MENYERET, DAN MENEMANI

- Tandu lipat: item yang bisa dibawa pemain. Dibuka di dekat korban, korban dipindah ke tandu, lalu digotong dua pemain (satu di depan, satu di belakang) atau diseret satu pemain dengan lambat. Bisa dimasukkan ke ambulans.
- Menyeret badan: pemain bisa menyeret teman yang pingsan, sekarat, atau mayat pelan-pelan ke tempat aman, dengan gerakan ragdoll yang ikut terseret dan jejak darah di tanah.
- Menemani teman yang sekarat: pemain bisa jongkok dan memegang tangan teman yang sekarat atau pingsan. Detak jantung dan napas teman sedikit lebih stabil dan laju sekaratnya sedikit melambat selama ditemani, nggak menyembuhkan.
- Animasi wajib: membuka tandu, memindah korban ke tandu, menggotong berdua, menyeret badan (FPP dan TPP), jongkok memegang tangan.

### `L1-21` BIUS LOKAL DAN TOTAL

- Bius lokal (suntikan): mematikan rasa di satu bagian tubuh, pasien tetap sadar. Cocok buat jahit, cabut proyektil, dan operasi kecil. Efeknya habis setelah beberapa menit.
- Bius total (masker gas atau infus): pasien tidur selama operasi besar (transplantasi, perbaikan organ). Takaran dihitung dari berat badan dan kondisi darah di Rust. Kelebihan dosis bikin napas melambat sampai berhenti, kurang dosis bikin pasien bangun di tengah operasi.
- Di FPP pasien yang dibius total: layar menghitam pelan, lalu bangun dengan pandangan kabur dan pusing.
- Animasi wajib: suntik bius lokal, pasang masker bius, pasien tertidur, bangun dari bius.

### `L1-22` SENGATAN LEBAH DAN ALERGI

- Sengatan lebah meninggalkan sengat di kulit (bisa dicabut), bikin bengkak, merah, dan nyeri di bagian yang disengat. Sengatan di leher atau muka bisa mengganggu napas.
- Sebagian kecil pemain alergi sengatan (acak, tercatat di riwayat pasien setelah reaksi pertama). Alergi parah memicu syok anafilaksis: sesak, pandangan gelap, pingsan, bisa mati kalau nggak segera disuntik adrenalin.
- Banyak sengatan sekaligus (sarang diganggu) bisa berbahaya walau nggak alergi.
- Item baru: epinefrin auto-injector, krim anti gatal dari racik obat.
- Animasi wajib: mengibas lebah, mencabut sengat, menggaruk, bengkak di skin, menyuntik auto-injector ke paha.

### L3: Pertolongan di tempat

- `L3-7.104` **Posisi pemulihan:** teman atau villager yang pingsan bisa dimiringkan dengan animasi supaya tidak tersedak muntah atau darah. Pingsan telentang dengan luka kepala atau keracunan menambah risiko tersedak.
- `L3-7.105` **Membawa badan berat:** menggotong atau memanggul orang pingsan membuat jalan lebih lambat, stamina cepat habis, dan tidak bisa berlari atau memanjat. Bebannya ikut berat tubuh dan armor yang dipakai korban.
- `L3-7.106` **Pingsan di tempat bahaya:** pingsan di air, dekat lava atau api, di tepi jurang, atau di tengah serangan bisa menjadi fatal kalau tidak segera ditolong, misalnya tenggelam, terbakar, jatuh, atau diserang zombie.
- `L3-7.107` **Villager memberi pertolongan pertama:** villager yang peduli, penjaga, atau dokter yang melihat korban bisa menekan luka, memasang perban atau bidai, memiringkan korban, lalu memanggil bantuan atau membawanya ke klinik. Keputusan menolong ikut sifat, hubungan, dan bahaya di sekitar.
- `L3-7.108` **Keluarga menunggu di klinik:** keluarga dan teman datang dan menunggu di ruang tunggu saat anggotanya dioperasi atau dirawat, terlihat cemas, lalu bereaksi lega atau berduka sesuai hasilnya.
- `L3-7.109` **Cek nadi dan napas:** pemain bisa berjongkok di samping korban untuk meraba nadi di leher atau pergelangan dan melihat napasnya, dengan animasi, lalu tahu apakah korban masih hidup, pingsan, atau sudah meninggal. Hasilnya kasar (kuat, lemah, tidak ada), dan alat medis memberi hasil lebih tepat.
- `L3-7.110` **Tangan refleks menahan jatuh:** saat jatuh ke depan atau terdorong, tangan otomatis terulur menahan badan lewat active ragdoll. Jatuh keras dengan cara ini bisa membuat pergelangan tangan terkilir atau patah.
- `L3-7.111` **Kaki lemas saat pertama berdiri:** setelah lama berbaring atau duduk karena sakit, operasi, atau rawat inap, berdiri pertama kali membuat badan goyah, lutut gemetar, dan perlu berpegangan sebentar.
- `L3-7.112` **Menangis di samping korban:** keluarga, pasangan, atau sahabat berlutut dan menangis di samping orang yang terluka parah atau meninggal, memegang tangannya, dan enggan pergi sampai dibujuk.
- `L3-7.113` **Kerumunan penasaran:** villager berkumpul menonton kejadian seperti perkelahian, kecelakaan, atau mayat, berbisik satu sama lain, dan penjaga menyuruh mereka minggir. Villager penakut menonton dari jauh, yang penasaran mendekat.
- `L3-7.114` **Terima kasih ke penolong:** keluarga korban mendatangi siapa pun yang menolong, pemain atau villager, untuk berterima kasih, kadang membawa hadiah, dan hubungan mereka naik.
- `L3-7.116` **Pingsan karena kaget:** villager yang sangat penakut atau sedang lemah bisa pingsan saat melihat kejadian mengerikan, misalnya mayat, potongan tubuh, atau keluarganya terluka, lalu jatuh sebagai ragdoll dan bangun dengan animasi bangun yang sudah ada.
- `L3-7.117` **Pemeriksaan mata:** dokter atau pemain dengan senter medis bisa menyorot mata pasien untuk mengecek gegar otak dan kesadaran, dengan animasi, dan hasilnya membantu diagnosis.

### L3: Medis tambahan

- `L3-7.126` **Tanda vital saat diperiksa:** saat pasien diperiksa dokter atau dengan alat medis, muncul panel tanda vital (detak jantung, napas, tekanan darah, oksigen) yang hanya terlihat oleh pemeriksa dan hilang setelah pemeriksaan selesai.
- `L3-7.127` **Triase warna:** saat bencana atau banyak korban, dokter dan paramedis memasang gelang merah (darurat), kuning (bisa menunggu), hijau (ringan), atau hitam (meninggal) ke tiap korban, dan villager penolong mengikuti urutan itu.
- `L3-7.128` **Infus bisa tercabut:** pasien yang gelisah, mengigau, atau bergerak tiba-tiba bisa mencabut atau menarik infusnya sendiri, membuat sedikit pendarahan dan infus harus dipasang ulang.
- `L3-7.129` **Stok kantong darah terbatas:** klinik punya stok kantong darah per golongan yang berkurang tiap transfusi dan harus diisi dari donor. Kalau stok golongan tertentu habis, pasien harus menunggu donor atau dirujuk ke klinik lain.
- `L3-7.130` **Tes darah:** dokter mengambil sampel darah dengan animasi, lalu hasilnya (infeksi, racun, golongan darah, kadar darah) keluar setelah beberapa menit game dan tercatat di rekam medis.
- `L3-7.131` **Pemulihan sebagai animasi idle:** selama masa sembuh, animasi diam pemain dan villager ikut kondisi tubuh: sesekali menggaruk bekas luka yang gatal saat hampir sembuh, memegang atau meringis di bagian yang nyeri, lebih sering gelisah dan susah tidur di malam hari karena nyeri malam, dan gerakan makin luwes seiring sembuh. Perban di model makin tipis dan bekas luka makin pudar seiring hari. Variasi dan frekuensinya acak supaya tidak berulang.
- `L3-7.132` **Jadwal minum obat:** obat dari dokter punya jadwal minum. Minum tepat waktu mempercepat sembuh, terlambat atau lupa memperlambatnya, dan pengingatnya muncul di jam tangan atau buku catatan medis.
- `L3-7.133` **Ruang operasi steril:** operasi di ruang operasi klinik yang bersih punya risiko infeksi jauh lebih kecil daripada operasi di lapangan atau di rumah, dan kebersihan ruang turun kalau tidak dirawat.
- `L3-7.134` **Alat medis kotor dan rusak:** alat medis kotor setelah dipakai dan harus disterilkan dengan merebus di air mendidih atau memakai alkohol. Alat kotor menambah risiko infeksi, dan alat yang sering dipakai bisa tumpul atau rusak.
- `L3-7.135` **Catatan kematian dokter:** saat ada yang meninggal, dokter menulis penyebab kematian berdasarkan luka dan pemeriksaan, dan catatan itu masuk ke sensus desa dan buku sejarah desa.
- `L3-7.136` **Istirahat setelah operasi besar:** setelah operasi besar, pasien harus beristirahat di kasur klinik atau memakai kursi roda selama beberapa hari game sebelum boleh berjalan. Memaksa berjalan lebih awal bisa membuat jahitan robek atau pemulihan melambat.
- `L3-7.137` **Ambulans darurat:** saat membawa korban gawat, kereta ambulans melaju lebih cepat dengan bunyi lonceng, dan villager di jalan minggir memberi jalan.
- `L3-7.138` **Dokter bisa kelelahan:** setelah banyak tindakan atau operasi berturut-turut, dokter NPC atau pemain dokter kelelahan, tangannya kurang stabil, dan peluang gagal operasi naik sampai beristirahat.
- `L3-7.139` **Lecet karena diseret:** korban yang diseret di tanah kasar, batu, atau kerikil mendapat lecet tambahan, sedangkan diseret di rumput atau salju lebih aman.
- `L3-7.140` **Salah mengangkat korban:** mengangkat atau menyeret korban yang cedera leher atau punggung tanpa hati-hati bisa memperparah cederanya sampai lumpuh, dengan peluang yang ikut parahnya cedera.
- `L3-7.141` **Penyangga leher:** alat medis untuk korban yang dicurigai cedera leher atau punggung, dipasang sebelum korban dipindahkan, dan mencegah cedera bertambah parah saat diangkat atau dibawa dengan tandu.
- `L3-7.142` **Luka infeksi berbau:** luka yang terinfeksi parah dan membusuk mengeluarkan partikel samar dan bau yang menarik lalat, membuat villager di dekatnya menjauh, dan menjadi tanda perlu segera diobati.
- `L3-7.143` **Pemeriksaan ulang di rumah:** dokter keliling mendatangi pasien yang sudah pulang dari klinik untuk mengecek luka, jahitan, dan obatnya sesuai jadwal kontrol.
- `L3-7.144` **Memindahkan pasien berdua:** pasien yang berat atau cedera parah perlu dua orang untuk dipindahkan dari tandu ke kasur atau meja operasi dengan animasi bersama, dan memindahkan sendiri berisiko menjatuhkan atau memperparah cedera.
- `L3-7.145` **Infus botol kaca:** botol infus terlihat di tiang samping kasur dengan isi yang berkurang pelan sesuai tetesan, dan harus diganti saat habis.

### L4: Pengobatan per bagian tubuh (interaktif)

Semua item medis (perban, kasa, torniket, bidai, antiseptik, salep, jahit luka, suntik, infus, penyangga leher, gips, kain penutup usus) dipakai di bagian tubuh yang dipilih, bukan langsung menyembuhkan seluruh tubuh. Ini memperluas animasi pakai item medis di lanjutan-3 dan aturan HUD di lanjutan-1 (tanpa alat periksa, pemain hanya tahu yang bisa dirasakan dan dilihat), jangan buat sistem kedua.
- `L4-130` **Layar tubuh interaktif:** memegang item medis lalu menahan klik kanan membuka layar berisi model 3D tubuh sendiri atau tubuh pasien. Model bisa diputar dengan mouse, digeser, dan di-zoom, dan bagian tubuh yang ditunjuk kursor menyala. Bagian dipilih sampai ketelitian 28 titik potong dan bagian badan (kepala, wajah, leher, dada, perut, punggung, panggul, bahu, lengan atas, siku, lengan bawah, pergelangan, telapak dan jari, paha, lutut, betis, pergelangan kaki, telapak dan jari kaki), kiri dan kanan. Game tidak berhenti saat layar terbuka, jadi tetap ada bahaya.
- `L4-131` **Memilih luka di bagian itu:** kalau satu bagian punya beberapa luka, tiap luka ditampilkan sebagai titik di model 3D dengan keterangan yang bisa dirasakan dan dilihat (berdarah deras, sobek, bengkak, sakit saat digerakkan). Keterangan lebih rinci seperti patah atau infeksi hanya muncul setelah diperiksa dengan alat. Pemain memilih luka mana yang ditangani.
- `L4-132` **Item hanya bisa di bagian yang masuk akal:** bagian yang tidak cocok untuk item yang dipegang digelapkan, misalnya torniket hanya di lengan dan kaki dan dipasang di atas luka, bidai di tulang panjang dan sendi, penyangga leher hanya di leher, infus di lipatan siku atau punggung tangan, dan suntik di tempat sesuai jenis obatnya. Memasang di tempat salah tetap bisa untuk item seperti perban, tapi tidak berguna.
- `L4-133` **Bidik langsung di dunia:** selain layar tubuh, pemain bisa membidik bagian tubuh pasien langsung dengan crosshair (raycast ke kotak per bagian tubuh) lalu menahan klik kanan, dan di FPP bisa menunduk melihat tubuh sendiri lalu membidik kaki atau lengan sendiri. Bagian yang dibidik menyala tipis sebelum dipakai.
- `L4-134` **Langkah interaktif per item:** memakai item bukan hanya menahan tombol, tapi ada langkah singkat yang memengaruhi hasil:
  - Perban: gerakkan mouse memutar mengikuti arah balutan, tiap putaran menambah lapisan. Terlalu longgar darah tetap merembes, terlalu kencang di lengan atau kaki membuat ujungnya kebiruan.
  - Torniket: kencangkan dengan scroll sampai darah berhenti. Kurang kencang darah tetap keluar, terlalu lama terpasang merusak anggota itu, dan waktunya tercatat di riwayat pasien.
  - Jahit luka: klik titik-titik sepanjang luka berurutan, dan jarak serta kerapian jahitan menentukan bekas luka dan risiko jahitan terbuka.
  - Suntik dan infus: arahkan jarum ke titik yang menyala, tahan supaya tidak goyang, lalu tekan perlahan. Meleset membuat memar atau harus diulang.
  - Bidai dan gips: luruskan anggota dulu dengan menahan dan menarik, lalu pasang. Kalau tidak diluruskan, tulang menyambung bengkok.
  - Antiseptik dan salep: oles dengan menggerakkan kursor di atas luka sampai tertutup.
  - Tiap langkah punya mode sederhana di config (cukup tahan tombol) untuk yang tidak suka langkah interaktif.
- `L4-135` **Keahlian dan kondisi memengaruhi langkah:** tangan gemetar karena nyeri, kehilangan darah, atau dingin membuat kursor bergoyang. Pemain berpengalaman atau dokter mendapat bantuan bidik, dan menangani tubuh sendiri lebih sulit daripada menangani orang lain, misalnya punggung sendiri tidak bisa diperban sendiri.
- `L4-136` **Animasi dan efek di bagian yang dipilih:** setelah bagian dipilih, animasi tangan mengarah ke tepat bagian itu memakai IK dua tulang, sinkron FPP dan TPP dari satu sumber pose. Perban, bidai, jahitan, dan bekas suntikan muncul sebagai efek 3D di tempat yang sama, ikut bergerak dengan tubuh, dan bisa diganti atau dilepas dari layar tubuh.
- `L4-137` **Mengobati orang lain:** pasien sadar harus diam selama langkah berlangsung. Villager yang percaya akan diam, yang takut atau kesakitan bisa meronta dan menggagalkan langkah sampai ditenangkan atau dibius. Orang pingsan atau mayat ditangani dalam posisi ragdoll-nya, dan pasien bisa dibalik atau dimiringkan dari layar tubuh supaya punggung terjangkau.
- `L4-138` **Pilihan cepat:** pemain bisa menekan tombol angka untuk bagian yang sering dipakai, atau mengulang bagian terakhir dengan satu tombol, dan HUD menyarankan bagian yang paling darurat (misalnya pendarahan terberat menyala lebih terang).
- `L4-139` **Multiplayer dan keamanan:** klien hanya mengirim bagian, luka, dan hasil langkah, lalu server memeriksa jarak, waktu langkah, dan item, dan server yang menentukan hasil akhir supaya tidak bisa dicurangi.
- `L4-140` **Mencabut benda yang menancap:** pisau, panah, serpihan kayu, atau senjata yang menancap dipilih di layar tubuh, lalu ditarik pelan dengan menahan dan menggeser mouse ke arah keluar sesuai sudut masuknya. Ditarik cepat atau miring memperparah pendarahan dan merobek jaringan, jadi penolong sebaiknya menyiapkan perban atau penekan dulu. Benda yang menancap dalam di dada, perut, atau leher sebaiknya dibiarkan sampai di klinik.
- `L4-141` **Mengambil peluru atau serpihan dengan pinset:** di layar tubuh, luka di-zoom lalu pemain mencari posisi peluru atau serpihan yang samar terlihat (lebih jelas dengan sinar X), menjepitnya dengan pinset, dan menariknya keluar perlahan. Jepitan yang meleset menambah nyeri dan pendarahan, dan serpihan yang tertinggal bisa menyebabkan infeksi.
- `L4-142` **Memasang kembali sendi yang lepas:** bahu, siku, jari, atau lutut yang lepas dipilih di layar tubuh, lalu pemain menarik dan memutar anggota itu dengan mouse ke arah yang benar sampai sendi masuk dengan bunyi. Arah yang salah menambah nyeri dan bisa mematahkan tulang, dan setelah terpasang anggota itu perlu digendong atau dibidai beberapa hari.
- `L4-143` **Memeriksa denyut di bagian tubuh:** mengklik leher, pergelangan tangan, atau lipatan paha di layar tubuh membuat penolong merasakan denyut, ditampilkan sebagai getaran halus dan suara detak sesuai detak jantung sebenarnya: cepat, lemah, tidak teratur, atau tidak ada. Denyut di anggota yang tertorniket atau tertekan bisa lemah atau hilang.
- `L4-144` **Catatan otomatis dari layar tubuh:** setiap tindakan yang dilakukan lewat layar tubuh tercatat otomatis di riwayat pasien yang sudah ada, dengan bagian tubuh, item, waktu, hasil langkah, dan nama penolong atau dokter.
- `L4-145` **Tampilan luka di layar tubuh sama dengan di dunia:** model di layar tubuh memakai model 3D, luka, darah, perban, jahitan, dan efek yang sama persis dengan yang terlihat di dunia, termasuk pakaian dan armor yang bisa dilepas atau digeser dari layar untuk melihat luka di bawahnya.
- `L4-146` **Menandai bagian untuk diperiksa nanti:** dokter atau pemain bisa memberi tanda berwarna dan catatan singkat di bagian tubuh pasien, misalnya curiga patah atau cek infeksi besok. Tanda ini terlihat oleh tenaga medis lain di klinik dan tersimpan di riwayat pasien.
- `L4-147` **Tes:** setiap item di setiap bagian yang valid, item di bagian tidak valid, layar tubuh di FPP dan TPP, menangani diri sendiri dan orang lain, pasien meronta, mode sederhana, dan multiplayer dengan dua klien.

# Bab 10. Pertarungan

### L3: Pertarungan beranimasi

- `L3-7.56` **Jenis serangan:** tiap senjata punya serangan tebas, tusuk, dan hantam dengan animasi sendiri. Arah serangan dipilih dari gerak mouse (kiri, kanan, atas, bawah, tusuk), dan serangan beruntun membentuk kombo dengan animasi lanjutan yang mulus.
- `L3-7.57` **Hasil serangan ikut jenisnya:** tebasan membuat sayatan memanjang dan bisa memotong bagian tubuh, tusukan membuat luka dalam dan bisa menancap, hantaman membuat memar, patah tulang, dan gegar.
- `L3-7.58` **Senjata menancap:** pedang, kapak, tombak, panah, dan pisau bisa menancap di tubuh, perisai, atau blok kayu. Senjata yang menancap harus dicabut dengan animasi tarikan, dan selama menancap pemiliknya tidak bisa menyerang dengan senjata itu.
- `L3-7.59` **Tangkis, parry, dan menghindar:** menahan serangan dengan senjata atau perisai, parry dengan timing tepat yang membuat lawan terhuyung, dan menghindar ke samping atau mundur, semuanya beranimasi dan memakai stamina.
- `L3-7.60` **Stamina dan berat senjata:** senjata berat lebih lambat tapi lebih kuat, ayunan memakai stamina, dan saat lelah ayunan melambat dan meleset.
- `L3-7.61` **Pukulan ke kepala bikin pingsan:** hantaman keras ke kepala bisa membuat knock-out tanpa membunuh, dengan peluang ikut kekuatan pukulan dan helm.
- `L3-7.62` **Cekik dan kunci:** dari belakang atau saat lawan terhuyung, pemain bisa mencekik atau mengunci lawan untuk melumpuhkannya tanpa membunuh, berguna untuk menangkap pencuri. Lawan bisa meronta dan lepas.
- `L3-7.63` **Senjata tersangkut di perisai atau tulang:** ayunan kuat bisa membuat senjata tersangkut sebentar, membuka celah serangan balik.
- `L3-7.64` **Animasi realistis:** semua serangan memakai aturan anti kaku di bagian 1 (ancang-ancang, follow-through, blending, berat badan berpindah, kaki menapak), sinkron FPP dan TPP, dan dibuat keyframe dasarnya di Blockbench lalu dilapis gerak prosedural di Rust.
- `L3-7.65` **Mob ikut sistem ini:** zombie, villager, penjaga, perampok, dan tentara memakai jenis serangan, tangkis, dan reaksi luka yang sama sesuai kemampuannya.
- `L3-7.66` **Serangan dari belakang:** menyerang lawan yang tidak sadar (dari belakang atau saat dia sibuk) memberi luka lebih parah, dan bisa dilakukan diam-diam dengan berjongkok.
- `L3-7.67` **Lempar senjata:** pisau, kapak, dan tombak bisa dilempar dengan animasi ancang-ancang, terbang mengikuti fisika, dan menancap di tubuh atau kayu sampai diambil lagi.
- `L3-7.68` **Senjata jatuh dari tangan:** tangan yang terkena pukulan keras, patah, atau terluka parah bisa melepaskan senjata, yang jatuh ke tanah dan bisa diambil siapa saja.
- `L3-7.69` **Tangan kosong:** tinju, tendangan, siku, dan dorongan dengan animasi sendiri, memakai sistem luka yang sama (memar, hidung berdarah, gigi copot, gegar).
- `L3-7.70` **Ketajaman senjata:** senjata tajam makin tumpul setiap dipakai, sehingga lukanya lebih dangkal dan lebih sering tersangkut. Senjata bisa diasah di anvil atau batu asah oleh pemain, atau dibayar ke villager pandai besi (weaponsmith atau toolsmith) memakai perak.
- `L3-7.71` **Darah di senjata:** senjata kena noda darah setelah melukai, bisa dibersihkan dengan kain atau air, dan senjata kotor menambah risiko infeksi luka yang ditimbulkannya.
- `L3-7.72` **Terpental dari ledakan:** tubuh terlempar sesuai jarak, arah, dan kekuatan ledakan, dengan luka bakar, serpihan, telinga berdengung, dan anggota tubuh yang bisa lepas kalau sangat dekat.
- `L3-7.73` **Jatuh dari kuda:** saat kuda terjatuh, kaget, atau terluka, penunggangnya terlempar sebagai ragdoll, dan kakinya bisa tersangkut di sanggurdi lalu terseret.
- `L3-7.74` **Ditabrak:** ditabrak kereta kuda, minecart, atau mob besar membuat tubuh terpental dengan luka sesuai kecepatan dan berat penabrak.
- `L3-7.75` **Pegangan terakhir:** saat jatuh dari tepi, pemain atau villager bisa refleks berpegangan ke tepi blok sebentar, dengan waktu bertahan yang ikut stamina dan luka tangan, lalu bisa naik lagi atau jatuh.
- `L3-7.76` **Organ keluar:** luka perut yang sangat parah bisa membuat isi perut terlihat, menyebabkan syok dan pendarahan berat, dan butuh operasi darurat.
- `L3-7.77` **Darah dari mulut dan hidung:** muncul sebagai tanda luka dalam, patah tulang rusuk yang mengenai paru, atau pukulan keras di kepala, dan bisa membantu dokter mendiagnosis.
- `L3-7.78` **Darah di air:** darah menyebar di air, memudar terbawa arus, dan menarik ikan pemangsa atau mob air di sekitarnya.
- `L3-7.79` **Dorong dengan perisai:** pemain bisa mendorong lawan dengan perisai, membuat lawan mundur, terhuyung, atau jatuh, dan membuka celah serangan.
- `L3-7.80` **Serangan sambil berlari:** serangan saat berlari lebih kuat tapi lebih sulit dikontrol, lebih mudah meleset, dan membuat penyerang terhuyung kalau ditangkis.
- `L3-7.81` **Serangan dari atas:** melompat dari tempat tinggi sambil menyerang memberi kerusakan besar, tapi penyerang bisa ikut terluka dari pendaratan sesuai tinggi jatuh.
- `L3-7.82` **Mob kabur saat luka parah:** zombie, hewan, perampok, dan mob lain yang hampir mati bisa mundur, pincang kabur, atau bersembunyi, sesuai jenis dan sifatnya. Zombie yang terinfeksi parah tetap bisa nekat.
- `L3-7.83` **Lawan menyerah:** perampok, pencuri, atau villager yang kalah dan terluka bisa berlutut dan mengangkat tangan. Pemain bisa membiarkan pergi, menangkap dan membawa ke penjara, atau tetap menyerang, dan pilihan itu memengaruhi reputasi.
- `L3-7.84` **Mengancam dengan senjata:** mengacungkan senjata ke villager membuat villager penakut mundur, memohon, atau menyerahkan barang, sementara villager pemberani melawan atau memanggil penjaga. Ancaman tercatat sebagai kejahatan kalau dilihat saksi.
- `L3-7.85` **Serangan balik setelah parry:** setelah parry yang tepat, ada jendela waktu singkat untuk serangan balik yang lebih kuat dengan animasi khusus.
- `L3-7.86` **Perkelahian di kedai:** villager yang sedang emosi bisa bertengkar sampai berkelahi di kedai, villager lain menonton atau melerai, dan penjaga datang memisahkan dan menangkap kalau parah.
- `L3-7.87` **Mengambil senjata lawan:** senjata yang terjatuh dari tangan lawan bisa diambil dan dipakai siapa saja, termasuk lawan yang merebutnya kembali.
- `L3-7.88` **Bertarung dalam gelap:** dalam gelap akurasi serangan dan tangkisan turun, lawan sulit terlihat, dan suara langkah serta napas jadi petunjuk penting untuk tahu posisi lawan.
- `L3-7.89` **Dikepung banyak lawan:** saat dikepung, tangkisan hanya menahan serangan dari depan, serangan dari samping dan belakang lebih sering kena, dan lawan bergiliran mencari celah.
- `L3-7.90` **Kelelahan bertarung lama:** makin lama bertarung, stamina terkuras, ayunan makin pelan, tangkisan makin sering jebol, dan napas terengah terlihat di animasi.
- `L3-7.91` **Duel:** dua pemain atau villager bisa sepakat berduel lewat ajakan, dan duel tidak dianggap kejahatan oleh penjaga. Duel berhenti saat salah satu menyerah, pingsan, atau terluka parah, sesuai aturan yang disepakati di awal (sampai menyerah, sampai luka pertama, atau sampai pingsan).
- `L3-7.92` **Menyerang orang yang tidur:** pemain atau villager yang sedang tidur lebih mudah diserang, tapi bisa terbangun karena suara langkah, pintu, atau barang jatuh, sesuai kerasnya suara dan seberapa lelap tidurnya. Serangan ke orang tidur tercatat sebagai kejahatan berat kalau ada saksi.
- `L3-7.93` **Mendobrak pintu:** pintu yang dikunci bisa didobrak dengan tendangan atau bahu beberapa kali, berisik, bisa didengar villager di sekitar, merusak pintu, dan bisa membuat kaki atau bahu cedera ringan.
- `L3-7.94` **Senjata improvisasi:** sekop, cangkul, kapak kerja, obor, kursi, dan benda lain bisa dipakai bertarung, dengan luka sesuai bentuknya (tumpul, tajam, atau terbakar), lebih lambat dan kurang akurat dibanding senjata asli, dan bisa rusak.
- `L3-7.95` **Obor sebagai senjata:** obor bisa menimbulkan luka bakar ringan, membakar pakaian, dan membuat zombie dan hewan liar mundur, tapi bisa padam kena air atau hujan.
- `L3-7.96` **Tali dan borgol:** pencuri, perampok, atau lawan yang sudah menyerah atau dikunci bisa diikat dengan tali atau diborgol, lalu dituntun ke penjara. Tahanan yang terikat bisa mencoba melepaskan diri, dan ikatan yang terlalu kencang atau terlalu lama bisa melukai pergelangan.
- `L3-7.97` **Kontrol senjata:** klik kiri untuk serangan biasa (arah dari gerak mouse). Untuk senjata yang bisa dilempar (pisau, kapak, tombak), tahan klik kanan untuk ancang-ancang dan membidik, lalu klik kiri selama klik kanan ditahan untuk melempar. Melepas klik kanan tanpa klik kiri membatalkan lemparan. Tangkis memakai perisai di tangan kedua, atau tombol tangkis sendiri yang bisa diatur kalau tidak ada perisai. Semua tombol bisa diubah di menu kontrol, dan tutorial serta jalur bertarung mengajarkan kontrol ini.
- `L3-7.98` **Lepas dari cekikan:** korban yang dicekik atau dikunci bisa melawan balik dengan menyikut, menginjak kaki, atau membenturkan kepala ke belakang, dengan peluang ikut stamina dan kekuatan kedua pihak.
- `L3-7.99` **Senjata dua tangan:** kapak besar, palu besar, dan tombak panjang dipegang dua tangan dengan animasinya sendiri, lebih kuat tapi lebih lambat, dan tidak bisa dipakai bersama perisai.
- `L3-7.100` **Jangkauan senjata:** tiap senjata punya jangkauan sendiri. Tombak bisa menyerang dari jauh tapi lemah di jarak dekat, pisau harus dekat tapi sangat cepat, dan pedang di tengah-tengah.
- `L3-7.101` **Kekuatan lemparan dari lama tarikan:** makin lama klik kanan ditahan, lemparan makin jauh dan kuat, tapi bidikan makin goyang dan stamina berkurang, terutama kalau lengan terluka.
- `L3-7.102` **Lemparan bisa ditangkis:** pisau, kapak, atau tombak yang dilempar bisa ditangkis perisai lalu memantul atau jatuh, dan bisa dihindari dengan menghindar tepat waktu.
- `L3-7.103` **Ganti senjata beranimasi:** mengganti senjata memakai animasi mencabut dari pinggang, punggung, atau sarung, lebih lama untuk senjata besar dan lebih cepat untuk pisau, dan tidak bisa menyerang selama animasi berjalan.

### L3: Pertolongan di tempat

- `L3-7.125` **Pertarungan di multiplayer:** client hanya mengirim input (arah gerak mouse, tombol, waktu tekan), sedangkan server yang menentukan jenis serangan, kena atau tidak, bagian tubuh yang kena, hasil tangkis dan parry, dan luka. Client boleh memprediksi animasi supaya terasa responsif, tapi dikoreksi server. Kompensasi lag dipakai supaya timing parry tetap adil.

### L3: Tutorial pertarungan

- `L3-7.176` **Tutorial wajib:** saat pertama kali memegang senjata, pemain mendapat tutorial bertahap yang bisa dilewati dan diulang dari buku panduan. Isinya: cara memilih arah tebas, tusuk, dan hantam dari gerak mouse, cara membuat kombo, menangkis, parry dengan timing, menghindar, serangan dari belakang, melempar senjata, mencabut senjata yang menancap, mencekik dan mengunci, serta mengasah senjata.
- `L3-7.177` **Tempat latihan di desa:** tiap desa punya tempat latihan sebagai struktur yang ikut digenerate (lapangan dengan boneka jerami, sasaran panah, dan rak senjata kayu), atau dibangun sendiri oleh villager kalau desanya belum punya. Penjaga, pemanah, dan pemain berlatih di sana, keahlian mereka naik seiring latihan, dan latihan bisa menimbulkan cedera ringan. Pelatih villager bisa mengajari gerakan dengan bayaran perak, dan layar menunjukkan apakah serangan, tangkis, dan parry sudah tepat.
- `L3-7.178` **Petunjuk di layar:** petunjuk tombol kecil yang muncul saat aksi tersedia (misalnya cabut senjata, cekik, pegangan), bisa dimatikan di config, dan otomatis berkurang setelah pemain terbiasa.
- `L3-7.179` **Halaman di buku panduan:** semua gerakan pertarungan, jenis luka yang ditimbulkannya, dan cara merawat senjata tercatat di buku panduan medis dan bertarung, dengan gambar animasinya.

### L3: Fitur baru

- `L3-4.13` **Hit reaction per bagian:** kena di bahu membuat bahu terdorong, kena di kaki membuat lutut tertekuk, kena di kepala membuat kepala tersentak, dan arahnya ikut arah pukulan.
- `L3-4.14` **Terhuyung:** pukulan keras membuat mundur beberapa langkah dan butuh waktu untuk seimbang lagi.

### L4: Mode bertarung otomatis (gaya Mo' Bends)

Ini melanjutkan bagian Pertarungan beranimasi di lanjutan-3 (jenis serangan, arah dari mouse, kombo, tangkis, parry, stamina), jangan buat sistem kedua. Acuan rasa animasinya adalah mod Mo' Bends: tubuh yang benar-benar menekuk di siku, lutut, dan pinggang, kuda-kuda yang jelas, dan ayunan yang melibatkan seluruh badan. Pakai hanya sebagai acuan rasa, jangan salin kode, model, atau animasinya. Semua tetap dari satu sumber pose di Rust, sinkron FPP dan TPP, dan mengikuti aturan anti kaku di lanjutan-3.
- `L4-148` **Masuk mode bertarung otomatis:** memegang senjata jarak dekat (pedang, kapak, pisau, tombak, palu, gada, tongkat, atau senjata dari mod lain lewat tag) otomatis mengubah pose ke kuda-kuda bertarung dengan transisi halus sekitar 250 sampai 400 ms, bukan langsung berganti. Mengganti ke item biasa, menyarungkan senjata dengan tombol, atau lama tidak ada bahaya mengembalikan pose santai.
- `L4-149` **Kuda-kuda per jenis senjata:** tiap senjata punya kuda-kuda sendiri: pedang dipegang di depan agak menyamping dengan lutut sedikit menekuk, kapak dan palu dipegang dua tangan di depan perut atau di bahu, pisau dipegang rendah dekat badan, tombak diarahkan ke depan dengan satu kaki di depan, dan senjata dengan perisai menaruh perisai di depan dada. Senjata dua tangan dan satu tangan dibedakan, dan tangan dominan (dari lanjutan-1) menentukan sisi.
- `L4-150` **Tubuh menekuk seluruhnya:** siku, lutut, pinggang, dan punggung menekuk sungguhan saat menyerang, bukan hanya lengan yang berputar. Ayunan dimulai dari kaki dan pinggul, lalu bahu, lalu lengan, dan berat badan pindah ke kaki depan saat menebas.
- `L4-151` **Gerak dalam mode bertarung:** berjalan dalam kuda-kuda memakai langkah menyamping dan mundur yang menjaga badan menghadap lawan, berlari menurunkan senjata ke samping atau belakang dengan badan condong ke depan, jongkok menurunkan kuda-kuda, dan melompat sambil menyerang memakai ayunan dari atas.
- `L4-152` **Kombo berantai beranimasi:** serangan beruntun berganti animasi (tebas kanan, tebas kiri, tusuk, ayunan berputar penuh sebagai penutup kombo) dan tiap animasi menyambung dari posisi akhir animasi sebelumnya. Kombo terputus kalau terlambat, ditangkis, atau stamina habis, dan ayunan berputar membuat penyerang terbuka kalau meleset.
- `L4-153` **Bereaksi terhadap lawan:** badan dan kepala mengikuti lawan terdekat yang sedang dilawan, kuda-kuda menahan saat lawan bersiap menyerang, dan terkena serangan membuat tubuh terhuyung ke arah pukulan lalu kembali ke kuda-kuda.
- `L4-154` **Kondisi tubuh mengubah kuda-kuda:** luka, patah, kelelahan, dan anggota yang hilang mengubah pose: kaki terluka membuat kuda-kuda pincang dan berat di satu sisi, lengan terluka membuat senjata dipegang lebih rendah atau pindah tangan, lelah membuat bahu turun dan napas terengah, dan hampir pingsan membuat ujung senjata menyentuh tanah.
- `L4-155` **Busur dan senjata jarak jauh:** memegang busur atau panah otomatis ke kuda-kuda memanah dengan kaki menyamping, menarik tali melibatkan bahu dan punggung, dan membidik membuat badan sedikit miring, dengan napas yang memengaruhi goyang bidikan.
- `L4-156` **Villager, penjaga, zombie ikut:** penjaga, pemanah, tentara, perampok, dan villager yang memegang senjata memakai mode bertarung yang sama, dengan kuda-kuda yang rapi untuk yang terlatih dan kaku atau ragu untuk warga biasa. Zombie tidak punya kuda-kuda, tapi tetap memakai tubuh yang menekuk saat menerjang dan mencengkeram.
- `L4-157` **Alur satu serangan:** setiap serangan punya empat fase dengan animasi dan aturan sendiri: ancang-ancang (senjata ditarik ke belakang, bisa dibaca lawan, bisa dibatalkan ke tangkis), ayunan (cepat, punya jalur hitbox yang mengikuti bilah senjata frame demi frame, bukan satu titik di depan pemain), kena (reaksi di tubuh lawan dan di tangan penyerang), dan pemulihan (follow-through lalu kembali ke kuda-kuda, saat itu penyerang rentan). Panjang tiap fase ikut berat senjata, stamina, dan keahlian.
- `L4-158` **Hitbox mengikuti bilah:** bilah, kepala kapak, atau ujung tombak di-sweep di antara posisi tiap frame, sehingga yang terkena adalah bagian tubuh yang benar-benar dilalui bilah. Bagian tubuh, sudut, dan kecepatan bilah saat kena menentukan luka, dan ujung pedang yang hanya menyerempet menghasilkan sayatan dangkal sedangkan tengah bilah yang kena penuh menghasilkan luka dalam.
- `L4-159` **Rasa kena (hit feel):** saat kena, animasi kedua pihak berhenti sangat singkat (hit stop sekitar 40 sampai 90 ms, lebih lama untuk pukulan berat), kamera bergetar kecil ke arah pukulan, bunyi berbeda untuk daging, tulang, kayu, logam, dan armor, dan tangan penyerang ikut tertahan seolah ada perlawanan. Semua bisa dikurangi atau dimatikan di config.
- `L4-160` **Efek menancap:** tusukan atau ayunan kuat yang masuk dalam membuat senjata menancap dengan kedalaman yang terlihat di model 3D: sebagian bilah masuk ke tubuh, darah merembes di sekitarnya, dan lawan bereaksi sesuai tempatnya (memegang senjata yang menancap, berlutut, terhuyung, atau jatuh). Penyerang bisa menahan senjata tetap menancap sambil mendorong lawan, memutar bilah untuk luka lebih parah, menendang lawan untuk mencabut, atau melepaskan senjata dan meninggalkannya menancap. Mencabut memakai animasi tarikan dengan tahanan, semburan darah, dan bunyi, dan senjata yang tertahan di tulang butuh tarikan lebih kuat.
- `L4-161` **Senjata menancap di dunia:** ayunan yang meleset bisa menancap di pintu, tiang, meja, atau batang pohon, dan butuh waktu untuk dicabut, membuka celah untuk lawan. Panah dan pisau lempar menancap di tempat jatuhnya dengan sudut sesuai lintasan.
- `L4-162` **Memotong anggota tubuh:** tebasan dengan kekuatan, ketajaman, dan sudut yang cukup ke titik potong (sistem 28 titik) memutus anggota itu, yang terlempar sesuai arah tebasan. Tebasan yang kurang kuat berhenti di tulang dan membuat senjata tersangkut, menjadi potongan setengah putus. Pemotongan pertama di satu pertarungan bisa memicu gerak lambat singkat (opsional di config, mati otomatis di multiplayer).
- `L4-163` **Bentrok senjata:** dua serangan yang bertemu membuat bilah beradu dengan percikan api, bunyi denting, dan kedua pihak terpental sedikit. Mendorong dari posisi bentrok (adu kuat) memakai stamina, dan yang kalah terdorong mundur atau senjatanya terlepas.
- `L4-164` **Armor bereaksi:** serangan ke armor logam memercikkan api dan bisa meleset ke samping kalau sudutnya buruk, armor penyok dan tergores di model 3D, dan tusukan ke celah armor (ketiak, leher, belakang lutut) melewati armor. Tebasan di armor kulit atau kain memotong kainnya dulu sebelum kulit.
- `L4-165` **Jejak dan cipratan dari bilah:** bilah yang berdarah meninggalkan cipratan tipis searah ayunan, dan darah yang menempel di bilah menetes saat diam, memakai sistem darah 3D yang sudah ada.
- `L4-166` **Status lawan:** lawan bisa terhuyung, kehilangan keseimbangan, berlutut, jatuh, atau terlucuti, dan setiap status punya animasi dan jendela waktu yang bisa dimanfaatkan untuk serangan kuat, cekik, atau menahan lawan.
- `L4-167` **Serangan penutup:** lawan yang berlutut, jatuh, atau sangat lemah bisa diberi serangan penutup dengan animasi khusus per senjata (misalnya menusuk ke bawah, menebas leher, atau menghantam), yang tetap memakai sistem luka biasa dan bisa ditolak lawan dengan meronta kalau dia masih kuat. Tidak ada serangan penutup terhadap orang yang menyerah atau anak.
- `L4-168` **Menyerah dan ampun:** villager, perampok, atau tentara yang kalah bisa menjatuhkan senjata dan menyerah dengan animasi mengangkat tangan, dan pemain bisa memilih membiarkan, mengikat, atau membawanya ke penjaga, yang memengaruhi reputasi.
- `L4-169` **Lawan juga pintar:** mob bersenjata membaca ancang-ancang pemain, menangkis atau mundur, mengitari pemain, menunggu celah setelah kombo meleset, dan bekerja sama dalam kelompok (satu menahan, satu menyerang dari samping), sesuai keahlian dan keberaniannya.
- `L4-170` **Bisa diatur:** di config bisa memilih mode bertarung otomatis atau manual dengan tombol, kecepatan transisi, dan mematikan pose bertarung untuk item tertentu.
- `L4-171` **Tes:** semua jenis senjata di FPP dan TPP, transisi masuk dan keluar, kombo lengkap, kuda-kuda dengan luka dan anggota hilang, mob bersenjata, dan multiplayer dengan dua klien supaya pose yang dilihat pemain lain sama.

### `L1-43` KOMPATIBEL MOD SENJATA API

- Dukung mod senjata api populer (misal TACZ, Vic's Point Blank, atau yang tersedia untuk loader dan versi project ini). Tanya aku dulu mod mana yang mau didukung.
- Peluru jadi jenis proyektil sendiri: luka tembus dengan lubang masuk dan keluar, kaliber dan kecepatan menentukan kedalaman tembusan dan kerusakan organ, bisa tertahan armor sesuai bahan, peluru bisa tertinggal di dalam dan dicabut seperti proyektil lain.
- Shotgun bikin banyak luka kecil, senjata berat bisa memutus anggota tubuh, suara tembakan menarik zombie (sistem gerombolan).
- Integrasi lewat soft dependency: mod tetap jalan kalau mod senjata nggak terpasang. Tambah API kecil supaya mod senjata lain bisa daftar data pelurunya lewat JSON.

- Flashbang: kalau mod senjata yang terpasang punya flashbang atau granat kejut, efeknya diterjemahkan ke sistem tubuh: buta sementara (pandangan putih memudar), tuli dan telinga berdenging, disorientasi, lebih parah kalau melihat langsung atau dekat. Fitur ini cuma aktif lewat integrasi mod, nggak ada flashbang bawaan.

# Bab 11. Dunia medis: dokter, klinik, dan farmasi

### `L1-23` VILLAGER DAN GOLEM IKUT SISTEM TUBUH

- Villager kena sistem luka, organ, pendarahan, dan cacat versi lengkap (bukan versi sederhana mob lain). Villager yang luka bisa pincang, minta tolong ke pemain dengan suara dan gerakan, dan dibawa ke klinik oleh perawat atau golem.
- Villager yang cacat permanen tetap bekerja dengan kemampuan berkurang, misalnya petani berkaki satu bekerja lebih lambat.
- Golem besi jadi penolong: kalau menemukan villager atau pemain yang pingsan, sekarat, atau gentayangan di dekat desa, golem mengangkat dan membawanya ke klinik terdekat. Golem tetap melindungi korban dari zombie di jalan.
- Animasi wajib: villager luka minta tolong, villager pincang bekerja, golem mengangkat dan membawa korban.

### `L1-24` DOKTER NPC

- Villager dengan profesi baru "dokter", punya blok kerja sendiri (meja medis), bisa didapat di desa atau diubah dari villager biasa.
- AI dokter dibuat canggih dan dikerjakan di Rust: mendeteksi pemain atau arwah yang butuh pertolongan di sekitar (lewat suara, jejak darah, mayat), datang membawa peralatan, memeriksa kondisi tubuh lewat data catatan medis, lalu memutuskan urutan penanganan sendiri berdasarkan yang paling mengancam nyawa dulu.
- Menolong arwah yang gentayangan (bukan pemain yang sudah respawn), dengan langkah yang detail sesuai kondisi mayat, misalnya:
  - Hentikan pendarahan dulu: torniket di arteri, perban, jahit luka.
  - Cabut proyektil yang menancap.
  - Kurang darah: pasang infus darah sampai volume cukup.
  - Tulang patah: pasang bidai.
  - Tangan atau kaki hilang: pasang anggota tubuh donor atau prostetik kalau dokter punya stoknya.
  - Organ rusak: operasi dengan medkit bedah.
  - Terakhir, pakai defibrilator untuk menghidupkan jantung. Bisa gagal dan diulang beberapa kali, peluang berhasil dihitung dari kondisi tubuh dan seberapa lama sudah mati.
- Kalau peralatan atau stok kurang, dokter melakukan yang dia bisa, dan peluang berhasil turun.
- Dokter juga bisa mengobati pemain yang masih hidup, dengan bayaran emerald atau trade, dan jual item medis.
- Asuransi kesehatan (BPJS versi game):
  - Default gratis: tiap pemain otomatis dapat BPJS gratis (seperti bantuan dari pemerintah) selama belum ketahuan punya emas atau barang yang lebih berharga. Pengobatan di dokter NPC dan klinik gratis atau sangat murah, termasuk saat ditolong waktu gentayangan.
  - Tingkat kekayaan bertingkat: emas -> diamond -> netherite. Kalau villager mana pun melihat pemain memegang, memakai (armor/alat), atau menukar barang dari tingkat itu, status pemain naik ke tingkat tersebut dan BPJS gratisnya nonaktif. Status cuma naik ke tingkat tertinggi yang pernah terlihat, nggak turun sendiri. Deteksi pakai penglihatan villager dari sistem persepsi AI di Rust, dan kabarnya menyebar ke klinik terdekat.
  - Iuran bulanan in-game dibayar sesuai tingkat: tingkat emas bayar emas, tingkat diamond bayar diamond, tingkat netherite bayar netherite (atau setara). Kalau nggak bayar, bayar penuh tiap berobat. Pemain tanpa BPJS aktif tetap boleh bayar langsung.
  - Harga iuran dan biaya pengobatan disesuaikan dengan kelangkaan barang di dunia itu: saat dunia dibuat (atau saat mod pertama dipasang), hitung di Rust seberapa sering bijih emas, diamond, dan ancient debris muncul dari pengaturan world generation, termasuk perubahan dari mod worldgen atau datapack. Makin langka, iurannya makin sedikit butirnya. Nilainya disimpan per dunia dan bisa dilihat dengan command.
  - Ada antrean: kalau dokter sedang menangani banyak pasien, pemegang BPJS menunggu giliran, sedangkan yang bayar penuh bisa jalur cepat. Kasus gawat darurat (arwah gentayangan, pendarahan arteri) selalu didahulukan.
  - Iuran nunggak bikin kartu nonaktif sampai dilunasi. Di multiplayer, status dan kartu terikat ke pemain dan nggak bisa dipakai orang lain.
  - Status BPJS tercatat di riwayat pasien.
  - Besaran iuran, potongan biaya, lama antrean, dan aturan deteksi tingkat kekayaan bisa diatur di config, dan fiturnya bisa dimatikan.
  - Animasi wajib: daftar dan tunjukkan kartu ke dokter, bayar iuran diamond, menunggu antrean, villager kaget melihat pemain membawa emas, diamond, atau netherite.
- Dokter bisa luka, takut, atau kabur kalau ada zombie di sekitar, dan bisa terinfeksi.
- Item baru: defibrilator (bisa juga dipakai pemain), dengan suara dan efek kejut.
- Animasi wajib: dokter berlari datang membawa tas medis, memeriksa mayat, tiap langkah penanganan di atas, pasang infus, pasang anggota tubuh, defibrilator (charge, tempel, kejut, tubuh tersentak), dokter bereaksi saat gagal dan saat berhasil.

### `L1-25` KLINIK DAN AMBULANS

- Struktur baru: klinik kecil yang bisa muncul di desa (seperti bangunan desa lain) atau dibangun pemain dari blok-blok medis. Isinya ruang periksa, ruang tindakan dengan meja operasi, beberapa kasur pasien, lemari obat, pendingin medis buat donor, dan garasi ambulans.
- Tiap klinik punya 1 dokter dan 3 perawat. Perawat profesi villager sendiri dengan tugas berbeda dari dokter:
  - Perawat menjemput dan menggotong pasien, pasang infus, ganti perban, kasih obat, jaga pasien di kasur, dan bantu dokter saat operasi (pegang alat, pasang bius).
  - Dokter yang memeriksa, memutuskan penanganan, operasi, dan pakai defibrilator.
  - Kalau dokter sibuk, perawat menangani kasus ringan sendiri dan memanggil dokter buat kasus berat.
- Alur pasien luka berat atau arwah gentayangan:
  - Klinik tahu ada korban (lewat laporan villager, suara, jejak darah, atau pemain yang memanggil lewat item/tombol darurat).
  - Kalau dekat: dua perawat datang dan menggotong pasien pakai tandu.
  - Kalau jauh: ambulans datang. Ambulans entity kendaraan yang dikemudikan perawat, cari jalan di darat ke lokasi (pathfinding di Rust), bawa tandu, perawat di belakang menstabilkan pasien selama perjalanan (hentikan pendarahan, infus).
  - Pasien dibawa ke ruang tindakan, ditangani dokter dan perawat sesuai urutan di bagian 24, lalu dirawat di kasur sampai cukup pulih.
  - Pemain yang dirawat bisa pulang kapan saja, tapi kalau keluar lebih cepat pemulihannya kurang.
- Kalau klinik penuh atau tenaga medis sibuk, korban berikutnya menunggu, kecuali gawat darurat. Antrean dan BPJS ikut aturan di bagian 24.
- Tenaga medis bisa luka, terinfeksi, atau mati, dan diganti villager baru setelah beberapa waktu. Ambulans bisa rusak dan perlu diperbaiki.
- Config: jumlah dokter dan perawat per klinik, jarak batas gotong vs ambulans, matikan ambulans kalau berat buat server.
- Animasi wajib: perawat berlari datang, angkat dan gotong tandu berdua, masukkan dan keluarkan tandu dari ambulans, ambulans datang dan pergi (lampu dan sirine), perawat menstabilkan pasien di ambulans, pindahkan pasien ke meja dan kasur, perawat bantu operasi, ganti perban dan infus di kasur, pasien turun dari kasur dan pulang.

### `L1-26` SINAR X DAN ALAT PERIKSA

- Blok rontgen di klinik (butuh listrik/redstone): pasien berbaring atau berdiri di depannya, lalu muncul layar hasil rontgen yang menampilkan tulang dan bagian dalam dari data tubuh asli di Rust: tulang patah dan retak, proyektil atau ujung panah dan peluru yang tertinggal, posisi organ yang rusak, dan sambungan anggota tubuh hasil transplantasi.
- Hasil rontgen bisa disimpan jadi item film rontgen, bisa dilihat lagi atau diberikan ke dokter lain.
- Alat periksa lain:
  - Stetoskop: dengar detak jantung dan napas (suara ikut kondisi), deteksi paru yang kena.
  - Tensimeter: tekanan darah dan tanda shock.
  - Termometer: suhu badan dan demam infeksi.
  - Oksimeter: kadar oksigen darah.
  - Alat tes darah: cek racun, infeksi, dan infeksi zombie tahap awal sebelum gejala terlihat.
  - Monitor pasien di kasur klinik: detak jantung, tekanan, oksigen secara langsung, dengan alarm kalau kondisi turun.
- Tanpa alat periksa, pemain dan dokter cuma tahu luka yang terlihat di luar. Luka dalam, tulang retak, dan racun baru ketahuan setelah diperiksa, jadi catatan medis di bagian 13 ikut terisi lebih lengkap setelah pemeriksaan.
- Dokter NPC dan perawat memakai alat-alat ini dulu sebelum memutuskan penanganan, dan hasilnya mempengaruhi peluang berhasil.
- Animasi wajib: pasien diposisikan di rontgen, layar rontgen menyala, melihat film rontgen, pakai stetoskop di dada dan punggung, pasang manset tensimeter, pasang termometer, jepit oksimeter, ambil sampel darah, perawat memasang monitor.

### `L1-27` RIWAYAT PASIEN

- Tiap klinik menyimpan rekam medis tiap pemain yang pernah ditangani: luka dan penyakit sebelumnya, operasi dan transplantasi, obat yang pernah dipakai, cacat permanen, hasil rontgen, dan status BPJS.
- Alergi obat: tiap pemain punya kemungkinan kecil alergi terhadap obat tertentu (acak saat pertama main, bisa dimatikan di config). Alergi baru ketahuan setelah reaksi pertama atau tes, lalu tercatat di riwayat. Obat yang bikin alergi memicu ruam, sesak, atau syok kalau dipakai lagi.
- Dokter NPC membaca riwayat sebelum menangani: menghindari obat yang alergi, tahu ada transplantasi yang perlu imunosupresan, tahu tulang yang pernah patah.
- Pemain bisa melihat riwayatnya sendiri di klinik atau lewat buku rekam medis, dan dokter pemain lain bisa membukanya dengan izin pemiliknya.
- Riwayat disimpan per dunia dan ikut versi data save (bagian 4). Di multiplayer, klinik yang berbeda bisa berbagi riwayat lewat config.
- Animasi wajib: dokter membuka dan menulis rekam medis, pemain membaca buku rekam medis, reaksi alergi.

### `L1-28` RESEP DOKTER

- Obat tertentu (antibiotik kuat, pereda nyeri kuat, imunosupresan, obat penawar zombie, bius total) cuma bisa dibeli atau diambil dari lemari obat klinik dengan item resep dari dokter NPC.
- Dokter memberi resep setelah memeriksa pasien dan sesuai kondisi yang tercatat di riwayat pasien. Resep berlaku untuk satu jenis obat, jumlah tertentu, dan punya masa berlaku.
- Obat yang diracik sendiri di meja farmasi nggak butuh resep, tapi kualitasnya tergantung keahlian (bagian 33).
- Animasi wajib: dokter menulis resep, menyerahkan resep, menukar resep di lemari obat.

### `L1-30` DOKTER SPESIALIS

- Selain dokter umum, ada villager spesialis dengan blok kerja masing-masing:
  - Ahli bedah: operasi organ dan transplantasi, peluang berhasil lebih tinggi.
  - Dokter gigi: gigi copot atau patah akibat pukulan di muka, pasang gigi palsu.
  - Dokter hewan: mengobati hewan ternak dan peliharaan yang luka atau sakit.
  - Ahli infeksi: menangani ruang isolasi dan infeksi zombie dengan peluang sembuh lebih tinggi.
- Dokter umum merujuk pasien ke spesialis kalau kasusnya di luar kemampuannya. Klinik kecil cuma punya dokter umum, spesialis ada di klinik desa besar atau bisa diubah dari villager.
- Animasi wajib: masing-masing spesialis bekerja dengan alatnya.

### `L1-31` RUANG MAYAT DAN KUBURAN

- Mayat pemain, villager, dan mob humanoid bisa diangkat (digotong atau pakai tandu) dan dipindah.
- Ruang mayat di klinik: blok laci pendingin mayat. Mayat yang disimpan nggak membusuk, nggak bau, dan nggak menarik zombie. Mayat tetap bisa diperiksa (penyebab kematian, rontgen) dan barangnya diambil.
- Mayat yang dibiarkan membusuk bertahap (tampilan berubah, bau busuk jadi partikel) dan baunya menarik zombie dan gerombolan (sistem di bagian 5B prompt awal).
- Kuburan: gali liang, turunkan mayat, timbun, lalu pasang nisan yang cuma bertuliskan tanggal meninggal, tanpa nama. Mayat yang dikubur hilang dari dunia dan nggak menarik zombie lagi.
- Mayat arwah yang masih gentayangan nggak bisa dikubur sampai pemiliknya respawn atau batas waktunya habis.
- Opsi config: zombie bisa menggali kuburan yang dangkal (kedalaman kubur berpengaruh), dan matikan pembusukan kalau berat.
- Perawat atau villager bisa membawa mayat villager ke ruang mayat atau menguburnya sendiri.
- Animasi wajib: mengangkat dan menggotong mayat, memasukkan dan mengeluarkan mayat dari laci pendingin, menggali, menurunkan mayat ke liang, menimbun, memasang nisan, tahap pembusukan.

### `L1-32` MAYAT SEBAGAI PETUNJUK

- Mayat menyimpan jejak penyebab kematian: jenis luka, arah datangnya serangan, proyektil yang tertinggal, bekas gigitan, racun di darah.
- Pemain bisa menyelidiki mayat pakai alat periksa (bagian 26) dan catatan medis (bagian 13) untuk tahu apa atau siapa yang membunuh: mob apa, senjata apa, atau pemain mana (di multiplayer, nama pemain baru terlihat kalau buktinya cukup, misalnya proyektil dengan tanda pemilik).
- Jejak di sekitar mayat (jejak darah, jejak kaki mob) bisa diikuti ke arah pembunuhnya.
- Animasi wajib: memeriksa luka mayat, mencabut barang bukti, mengikuti jejak.

### `L1-33` RACIK OBAT

- Blok baru meja farmasi buat meracik obat dan item medis sendiri, jadi pemain nggak harus beli dari dokter.
- Bahan dari dunia: tanaman obat baru yang tumbuh di biome tertentu (misal lidah buaya buat luka bakar, jahe buat demam, tanaman pahit buat penawar racun), plus bahan vanilla seperti arang, madu, gula, kain, alkohol hasil fermentasi, dan bagian hewan dari fitur jagal.
- Proses bertahap, bukan resep crafting instan: tumbuk, rebus, saring, campur, lalu isi ke botol, jarum suntik, atau kemasan. Tiap tahap punya waktu dan alat sendiri (lumpang, panci di atas api, saringan, timbangan).
- Kualitas obat tergantung bahan, takaran, dan alat. Takaran salah bisa bikin obat lemah, ada efek samping, atau malah beracun. Hitungan kualitas dan efek di Rust.
- Obat yang bisa diracik: antiseptik, perban steril, pereda nyeri, antibiotik sederhana, penawar racun, arang aktif, obat demam, salep luka bakar. Obat langka (penawar zombie, imunosupresan, adrenalin) butuh bahan langka dan tahap lebih banyak.
- Obat punya tanggal kedaluwarsa, makin lama makin lemah. Disimpan di lemari obat atau pendingin biar awet.
- Klinik dan dokter NPC juga meracik obat dari meja farmasinya sendiri, dan stoknya bisa habis.
- Resep bisa dipelajari dari buku resep (ditemukan di klinik atau dibeli dari dokter) atau dicoba-coba sendiri.
- Kompatibel mod lain lewat tag dan JSON, supaya tanaman atau bahan dari mod lain bisa dipakai.
- Animasi wajib: menumbuk di lumpang, merebus dan mengaduk, menyaring, menimbang, mengisi botol dan jarum suntik, memberi label, plus animasi perawat atau dokter meracik di klinik.

### `L1-34` TANAMAN OBAT LIAR, PEDAGANG OBAT, DAN RUMAH SAKIT TERBENGKALAI

- Tanaman obat liar tumbuh di biome tertentu (misal rawa, hutan lebat, gunung, gurun) dan cuma bisa dipanen di waktu atau musim tertentu (siang/malam, cuaca, atau musim kalau ada mod musim). Bisa juga ditanam sendiri dengan syarat tanah dan cahaya.
- Pedagang obat keliling: muncul seperti wandering trader, menjual obat dan bahan langka (penawar zombie, bius, bahan racik) dengan harga mahal, kadang menjual obat palsu yang efeknya lemah.
- Rumah sakit terbengkalai: struktur langka di dunia, berisi alat medis bagus (kursi roda, rontgen rusak yang bisa diperbaiki, lemari obat, catatan resep langka), tapi dijaga gerombolan zombie dan penuh mayat.
- Animasi wajib: memanen tanaman obat, berdagang dengan pedagang obat.

### `L1-35` PETANI OBAT DAN PETANI YANG LEBIH CANGGIH

- Petani vanilla ditulis ulang dengan AI di Rust (ikut bagian 10) supaya lebih realistis dan modern:
  - Merencanakan lahan sendiri: menilai tanah di sekitar desa (cahaya, air, jenis tanah, biome), lalu memperluas area kerjanya sendiri pelan-pelan dengan mencangkul tanah baru, membuat saluran air, dan memasang pagar supaya hewan nggak masuk. Perluasan dibatasi radius desa dan nggak merusak bangunan atau lahan pemain (blok buatan pemain dan area yang di-claim dihindari).
  - Rotasi tanaman dan kesuburan tanah: tanah yang ditanami jenis sama terus jadi kurang subur, petani merotasi tanaman dan memakai pupuk (bone meal, kompos dari composter).
  - Jadwal kerja realistis: menanam, menyiram, memupuk, memanen, menyimpan hasil ke lumbung atau chest desa, istirahat siang, pulang malam.
  - Bekerja sama: beberapa petani membagi lahan, saling membantu saat panen besar, dan mengajari villager pengangguran jadi petani kalau lahan butuh tenaga.
  - Ikut sistem tubuh: petani bisa kelelahan, cedera (cangkul, terkilir), kena sengatan lebah, keracunan tanaman, dan bekerja lebih lambat kalau luka atau cacat.
- Petani obat (profesi baru):
  - Blok kerja: rak pengering herbal. Menanam dan merawat tanaman obat dari bagian 34, memanen sesuai waktu dan musim yang tepat, mengeringkan, lalu mengirim bahan ke meja farmasi dan klinik.
  - Bisa mencari tanaman obat liar di biome sekitar dan memindahkannya ke kebun desa.
  - Stok bahan dari petani obat menentukan seberapa banyak obat yang bisa diracik klinik. Kalau kebun obat rusak atau petaninya mati, stok obat desa menipis.
  - Menjual bahan dan bibit tanaman obat ke pemain, dan membeli tanaman obat langka yang pemain temukan.
- Rantai yang saling berhubungan: petani biasa memberi makan desa (gizi buat penyembuhan), petani obat memasok bahan ke farmasi, farmasi memasok obat ke klinik, klinik merawat petani yang cedera. Kalau satu mata rantai terganggu (misal serangan zombie membunuh petani obat), dampaknya terasa ke rantai lain.
- Config: radius maksimal perluasan lahan, matikan perluasan otomatis, matikan AI petani baru (balik ke vanilla).
- Animasi wajib: mencangkul tanah baru, menggali saluran air, memasang pagar, menanam, menyiram, memupuk, memanen, membawa hasil ke lumbung, menjemur herbal, petani obat memeriksa tanaman, petani kelelahan dan beristirahat.

### `L1-36` PARAMEDIS PEMAIN

- Pemain bisa melamar kerja di klinik jadi paramedis lewat dokter NPC.
- Dapat tugas dari klinik (jemput korban, bawa ke klinik, bantu operasi, antar obat), dibayar emerald per tugas, dan dapat akses ke stok alat medis dan ambulans klinik.
- Ambulans bisa dikemudikan pemain paramedis, dengan sirine dan lampu. Ambulans punya tempat tandu dan lemari alat.
- Reputasi paramedis naik kalau berhasil menolong dan turun kalau pasien mati karena lalai, berpengaruh ke bayaran dan akses alat langka.
- Animasi wajib: semua animasi perawat juga bisa dipakai pemain paramedis, plus mengemudi ambulans.

### `L1-37` PANGGILAN DARURAT

- Item radio darurat (bisa di-craft) buat memanggil bantuan: ambulans klinik terdekat, paramedis pemain yang sedang bertugas, atau anggota tim di multiplayer.
- Lokasi pemanggil dikirim ke klinik dan paramedis. Kalau pemain pingsan atau gentayangan, radio bisa memanggil otomatis kalau diaktifkan.
- Jangkauan radio terbatas, terhalang di gua dalam atau Nether, bisa diperluas dengan blok antena.
- Animasi wajib: menekan tombol radio, berbicara ke radio, radio berbunyi saat menerima panggilan.

### `L1-38` BENCANA MASSAL DAN TRIASE

- Event langka yang bikin banyak korban sekaligus di desa: ledakan, serangan gerombolan zombie, atau runtuhnya bangunan.
- Klinik masuk mode bencana: dokter dan perawat memakai triase dengan label warna (merah: segera, kuning: bisa menunggu, hijau: ringan, hitam: nggak bisa ditolong). Pemain juga bisa memasang label triase pakai item.
- Ambulans bolak-balik, kasur tambahan darurat di luar klinik, stok obat cepat habis jadi pemain bisa bantu meracik atau mengantar.
- Event diumumkan lewat lonceng desa dan villager yang berlarian.
- Config: frekuensi event, matikan event.
- Animasi wajib: memasang label triase, villager panik, perawat menangani beberapa korban di lantai.

### L3: Fitur baru

- `L3-4.1` **Mesin rontgen:** blok klinik untuk melihat tulang patah, retak, dan proyektil yang nyangkut di tubuh. Hasilnya tampil sebagai siluet tulang, dan dokter NPC memakainya sebelum operasi.
- `L3-4.2` **Rekam medis antar desa:** riwayat pasien (luka, operasi, alergi, golongan darah, cacat) tersimpan per pemain dan terbawa saat berobat di klinik desa lain.
- `L3-4.3` **Stetoskop:** item untuk mendengar napas dan detak jantung pasien, dengan suara yang berubah sesuai kondisi (napas berat, jantung cepat atau lemah, paru kemasukan air).
- `L3-4.16` **Operasi dengan animasi:** dokter NPC terlihat mencuci tangan, memakai sarung tangan, membius, mengoperasi, dan menjahit secara bertahap.
- `L3-4.17` **Pulang dari rawat inap:** pemain dapat surat keterangan dan obat bawaan setelah rawat inap selesai.
- `L3-4.23` **Senter kepala:** dipakai di slot kepala, membantu dokter operasi di malam hari atau di gua, dan baterainya bisa habis.
- `L3-4.24` **Termometer:** item untuk mengecek demam sendiri atau orang lain tanpa ke klinik, memakai nilai demam dari sistem infeksi dan penyakit yang sudah ada. Tidak ada sistem suhu lingkungan atau suhu tubuh dari cuaca.
- `L3-4.26` **Ambulans kereta kuda:** kendaraan klinik yang ditarik kuda untuk menjemput korban jauh, dengan kusir dan paramedis NPC.
- `L3-4.27` **Apotek 24 jam:** satu villager farmasi berjaga malam dengan harga lebih mahal dan stok terbatas.

# Bab 12. Villager dan desa

### `L3-5` Pola hidup villager realistis

Tujuannya membuat dunia Minecraft terasa hidup. Tulis ulang AI villager supaya perilakunya meniru kehidupan nyata, dengan acuan rasa seperti warga di GTA IV dan RDR2: tiap villager terasa punya kehidupan sendiri, bukan sekadar berdiri menunggu pemain.
- **Rutinitas harian:** bangun, sarapan, berangkat kerja, istirahat siang, pulang, kumpul, lalu tidur. Jadwal tiap villager sedikit berbeda dan bisa bergeser karena cuaca, sakit, atau kejadian.
- **Kebutuhan:** lapar, capek, butuh bersosialisasi, dan butuh merasa aman memengaruhi apa yang dikerjakan.
- **Interaksi antar villager:** ngobrol, menyapa tetangga, bertengkar kecil, membantu, dan pacaran, dengan animasi yang wajar.
- **Reaksi ke kejadian:** kabur dan berteriak saat ada bahaya, menonton dari jauh saat ada keributan, menolong saat ada yang jatuh, dan berkumpul saat ada kejadian besar.
- **Reaksi ke pemain:** ingat perlakuan pemain, takut kalau pemain sering menyerang, dan ramah kalau pemain sering membantu.
- **Berjalan alami:** kecepatan dan jalur jalan bervariasi, berhenti sebentar, menoleh, dan menghindari orang lain dengan halus.
- **Pasar desa:** pada hari tertentu villager berkumpul berjualan di lapak, dan pemain bisa ikut berjualan.
- **Acara desa:** pernikahan, panen raya, dan perayaan yang membuat villager berkumpul, dengan musik dan makanan.
- **Pencuri dan penjaga:** sebagian kecil villager bisa mencuri, dan penjaga desa mengejar dan menangkapnya.
- **Villager tanpa rumah:** villager yang tidak punya rumah tidur di luar dan lebih gampang sakit, dan bisa ditolong pemain dengan dibuatkan rumah.
- **Penjaga desa dari zombie:** profesi baru penjaga yang ronda malam dengan obor dan senjata sederhana, berjaga di pos dan gerbang, membunyikan lonceng saat zombie datang, dan bertarung dengan sistem luka yang sama (bisa digigit, terinfeksi, dan dirawat di klinik). Villager lain mengungsi ke rumah atau tempat aman saat lonceng berbunyi. Penjaga bergantian shift, bisa capek, dan jumlahnya ikut besar desa. Golem besi tetap ada sebagai pendukung, bukan satu-satunya pelindung.
- **Pemanah desa:** profesi pemanah yang berjaga di menara dan tembok, menembak zombie dari jauh dengan busur, mengambil kembali anak panah, dan membuat atau membeli panah dari fletcher. Akurasinya ikut jarak, angin, malam, dan kondisi tubuhnya.
- **Tentara (kalau ada mod senjata):** kalau mod senjata terpasang, desa yang cukup besar bisa punya tentara penjaga dengan senjata dari mod itu, patroli berkelompok, dan berlindung di balik tembok saat bertempur. Tanpa mod senjata, peran ini tidak muncul dan desa memakai penjaga dan pemanah saja.
- **Villager proaktif membangun:** villager tidak cuma menunggu, tapi mengambil inisiatif sendiri seperti manusia sungguhan, sesuai nama mod RealHumanCraft. Desa yang sering diserang zombie merencanakan dan membangun pertahanan sendiri secara bertahap: pagar kayu, lalu tembok batu, gerbang, menara jaga, parit, dan lampu atau obor di sekeliling. Bahan dikumpulkan dan diangkut sendiri oleh villager, pembangunannya kelihatan blok demi blok, dan kerusakan setelah serangan diperbaiki. Desa yang tumbuh juga membangun rumah baru untuk keluarga baru. Bangunan dan lahan pemain tidak boleh diganggu, area dan batas bangunan bisa diatur di config, dan fitur ini bisa dimatikan.
- **Hidup tetap jalan tanpa pemain:** kejadian di desa (kerja, sakit, menikah, meninggal) tetap berjalan secara disederhanakan saat pemain jauh, jadi waktu pemain kembali desanya sudah berubah.
- Semua bagian AI yang berat dihitung di Rust dengan LOD (villager jauh disederhanakan) dan bisa dimatikan di config untuk kembali ke vanilla.

#### Arsitektur AI hidup (wajib, ini inti RealHumanCraft)
Targetnya: pemain yang diam di tengah desa selama satu hari game harus bisa melihat kehidupan yang terus berjalan dan tidak pernah persis sama, seperti warga di GTA IV dan RDR2. Terapkan semua lapisan ini, rancang strukturnya dulu dan tunjukkan sebelum menulis kode.

**1. Identitas tiap villager**
- Nama, umur, jenis kelamin, keluarga, rumah, tempat kerja, dan tempat nongkrong favorit, disimpan permanen.
- Sifat dengan nilai 0 sampai 100: keberanian, keramahan, kerajinan, kejujuran, rasa ingin tahu, emosi (tenang atau mudah marah), dan kepedulian. Diturunkan sebagian dari orang tua dan sedikit berubah karena pengalaman besar.
- Kesukaan dan ketidaksukaan kecil: makanan favorit, takut gelap, suka hujan, tidak suka kucing, dan sejenisnya, yang memunculkan komentar dan pilihan berbeda.
- Keahlian kerja yang naik seiring waktu, jadi villager senior kerjanya lebih cepat dan hasilnya lebih baik.

**2. Kebutuhan dan keadaan**
- Lapar, haus, capek, kebersihan, kebutuhan bersosialisasi, rasa aman, kesehatan (dari sistem tubuh mod), dan kebutuhan uang atau barang.
- Kebutuhan naik turun secara alami dan memengaruhi keputusan. Villager yang lapar dan miskin lebih mungkin mencuri, yang capek kerjanya lambat, yang kesepian mencari teman ngobrol.

**3. Pengambilan keputusan**
- Utility AI: tiap beberapa detik (lebih jarang untuk villager jauh) hitung skor tiap pilihan dari kebutuhan, sifat, emosi, jadwal, hubungan, dan keadaan sekitar, lalu pilih yang tertinggi dengan sedikit acak supaya tidak bisa ditebak.
- Pilihan yang dieksekusi memakai rencana bertahap (misalnya mau makan: cek tas, pulang, ambil makanan, duduk, makan, cuci tangan) dan bisa dibatalkan kalau ada kejadian yang lebih penting.
- Tidak boleh ada urutan tugas kaku atau villager yang mematung tanpa alasan.

**4. Jadwal harian dan mingguan**
- Jadwal dasar per profesi dan per umur (anak, dewasa, lansia), dengan geseran acak beberapa menit game per villager.
- Hari kerja dan hari libur, hari pasar, hari kumpul warga, dan acara musiman.
- Jadwal berubah karena cuaca, sakit, duka, perayaan, atau serangan.

**5. Ingatan**
- Ingatan kejadian: siapa, apa, di mana, kapan, dan seberapa kuat kesannya. Kejadian kuat (diselamatkan, diserang, kehilangan keluarga) diingat lama, kejadian kecil cepat pudar.
- Ingatan tempat: lokasi bahaya, tempat makanan, rumah teman, dan jalur aman.
- Ingatan memengaruhi perilaku, misalnya menghindari tempat temannya mati atau berterima kasih lagi saat bertemu penolongnya.

**6. Hubungan sosial**
- Nilai hubungan dua arah dengan tiap villager dan pemain: kenal, teman, sahabat, saingan, musuh, pacar, pasangan, keluarga.
- Hubungan berubah lewat obrolan, bantuan, pertengkaran, hadiah, dan kejadian bersama.
- Struktur sosial desa: tetua desa yang dihormati, tokoh yang disukai, dan villager yang dijauhi.

**7. Persepsi**
- Penglihatan dengan sudut dan jarak terbatas, berkurang di malam hari dan dalam hujan, dan terhalang blok.
- Pendengaran dengan jarak sesuai kerasnya suara dan teredam dinding.
- Kabar menyebar lewat obrolan dari mulut ke mulut, bisa berubah atau dilebih-lebihkan, jadi tidak semua villager tahu seketika.

**8. Emosi**
- Takut, marah, sedih, senang, jijik, dan terkejut, dengan nilai yang naik cepat lalu turun pelan.
- Emosi tampil di animasi (postur, kecepatan jalan, ekspresi kalau memungkinkan), suara, dan pilihan kata.
- Emosi menular: kepanikan menyebar di keramaian, suasana pesta membuat villager di sekitarnya ikut senang.

**9. Reaksi ambien dan bark**
- Komentar pendek kontekstual saat melihat sesuatu: pemain berdarah, pincang, membawa senjata, berlari di dalam rumah, merusak tanaman, atau memberi bantuan.
- Menoleh ke suara keras, mundur kalau pemain terlalu dekat, menghindar saat berpapasan, mengeluh saat hujan, menyapa kenalan, dan diam saat berduka.
- Bark tidak boleh diulang terlalu sering oleh villager yang sama, dan ada jeda antar bark supaya tidak berisik.

**10. Kegiatan kecil di sela-sela**
- Duduk di bangku, bersandar di tembok, menyapu, menyiram tanaman, memberi makan hewan, bermain dengan anak, merokok pipa atau minum di depan rumah, menguap, menggaruk kepala, melihat langit, dan mengobrol di depan pintu.
- Kegiatan dipilih dari benda di sekitar (bangku, sumur, meja, hewan) supaya terasa menyatu dengan desa.

**11. Kejadian emergen**
- Sistem di atas harus bisa menciptakan cerita tanpa skrip, misalnya pencuri ketahuan lalu bertengkar lalu ditangkap penjaga, villager penakut kabur saat serangan lalu tersesat dan dicari keluarganya, dua tetangga akrab lalu menikah, atau anak meniru profesi orang tuanya.
- Simpan catatan kejadian desa yang bisa dibaca pemain di papan pengumuman atau buku sejarah desa.

**12. Dialog**
- Pemain bisa menyapa, bertanya kabar, bertanya tentang orang lain atau kejadian, minta tolong, berdagang, mengancam, menghibur, atau mengajak.
- Jawaban dirangkai dari templat yang dipilih berdasarkan sifat, emosi, hubungan, ingatan, dan kejadian terbaru, dengan banyak variasi supaya tidak terasa berulang.
- Villager bisa memulai obrolan dengan pemain sendiri, misalnya minta tolong mengantar obat atau menceritakan kejadian.

**13. Gerak dan kerumunan**
- Jalan dengan kecepatan dan gaya sesuai umur, sifat, emosi, dan kondisi tubuh.
- Penghindaran halus antar villager dan pemain, berhenti sebentar saat berpapasan dengan kenalan, dan jalur jalan yang terbentuk alami menuju tempat ramai.
- Dalam kepanikan, kerumunan lari menjauh dari bahaya tanpa saling tembus.

**14. Performa dan simulasi**
- Tingkat 1 (dekat pemain): semua lapisan aktif.
- Tingkat 2 (jarak menengah): keputusan lebih jarang, tanpa bark dan kegiatan kecil.
- Tingkat 3 (jauh atau chunk tidak dimuat): disimulasikan per jam game secara statistik (kerja, makan, sakit, menikah, lahir, meninggal) supaya desa tetap berubah saat ditinggal.
- Semua perhitungan berat di Rust, dengan batas waktu per tick dan pembagian beban ke beberapa tick. Jumlah villager dengan AI penuh bisa diatur di config.

**16. Multithreading AI (wajib)**
- Perhitungan AI villager (utility scoring, perencanaan, pathfinding, persepsi, ingatan, dan simulasi tingkat 3) berjalan di thread pool Rust (misalnya rayon), terpisah dari server thread Minecraft.
- Alurnya: di awal tick, server thread mengambil snapshot data yang dibutuhkan (posisi, blok sekitar yang relevan, kebutuhan, kejadian baru), lalu mengirimnya ke Rust. Worker menghitung tanpa menyentuh dunia Minecraft sama sekali, lalu mengembalikan daftar perintah (jalan ke sini, ambil barang, mulai animasi, ucapkan bark). Perintah itu diterapkan di server thread pada tick berikutnya.
- Dilarang mengubah dunia, entity, atau inventory dari thread selain server thread. Semua perubahan lewat antrean perintah.
- Pakai double buffering supaya server thread tidak pernah menunggu worker. Kalau hasil belum siap, villager melanjutkan perintah sebelumnya.
- Perintah yang sudah basi (target hilang, blok berubah) divalidasi ulang di server thread sebelum dijalankan.
- Jumlah thread bisa diatur di config dan default-nya menyisakan core untuk server dan render.
- Panic di worker ditangkap dan villager itu kembali ke AI sederhana, tanpa membuat game crash.

**15. Pengujian**
- Buat mode observasi yang menampilkan kebutuhan, emosi, pilihan sekarang beserta skornya, dan ingatan terbaru tiap villager.
- Uji dengan diam di desa satu hari penuh dalam game dan laporkan kegiatan yang terlihat kaku, berulang, atau tidak masuk akal.

#### Ekonomi, antar desa, dan siklus hidup
- **Pajak dan kas desa:** villager membayar iuran dari hasil kerjanya ke kas desa, dan kas dipakai untuk membangun benteng, klinik, dan menggaji penjaga, pemanah, dan dokter. Kas yang kosong membuat pembangunan dan gaji tertunda.
- **Pedagang antar desa:** karavan membawa barang dari satu desa ke desa lain dengan pengawal, dan bisa diserang zombie atau perampok di jalan. Barang yang hilang memengaruhi stok desa tujuan.
- **Jalan antar desa:** villager pelan-pelan membuat jalan setapak ke desa tetangga yang sering dikunjungi, dari tanah yang terinjak sampai jalan batu, tanpa merusak bangunan pemain.
- **Pindah desa:** villager bisa pindah ke desa lain karena menikah, mencari kerja, atau desanya rusak, sambil membawa ingatan dan hubungannya.
- **Desa minta bantuan:** desa yang diserang atau kena wabah mengirim utusan untuk minta tolong ke desa lain atau ke pemain, dan desa yang ditolong mengingatnya.
- **Kelahiran dan tumbuh besar:** villager melewati tahap bayi, anak, remaja, dewasa, dan lansia, dengan model, kecepatan, dan perilaku berbeda di tiap tahap. Lama tiap tahap bisa diatur di config.
- **Meninggal karena tua:** lansia makin sering sakit, bergerak lebih lambat, dan akhirnya meninggal wajar, lalu dimakamkan dan diziarahi keluarganya.
- **Musim memengaruhi kerja:** musim tanam, panen, dan musim dingin mengubah jadwal. Di musim dingin villager lebih banyak di dalam rumah, menyimpan makanan, dan menyalakan perapian.
- **Rumah sewa:** pemain bisa menyewa atau membeli rumah di desa, menjadi warga resmi, punya tetangga, dan ikut acara desa.
- **Pekerjaan sampingan:** villager menawarkan pekerjaan kecil ke pemain, misalnya mengantar barang, berjaga malam, mencari ternak yang hilang, atau mengantar obat, dengan bayaran.
- **Reputasi per desa:** tiap desa punya pandangan sendiri ke pemain, dan kabar perbuatan pemain menyebar ke desa lain lewat pedagang dan utusan, jadi reputasi di desa jauh bisa berubah sebelum pemain datang.

### L3: Fitur baru

- `L3-4.4` **Pemakaman villager:** villager yang meninggal dikubur di makam desa oleh villager lain, dan villager di sekitarnya berduka sebentar (animasi dan jadwal kerja melambat).
- `L3-4.5` **Batu nisan pemain:** nisan muncul di tempat pemain mati, bisa diukir nama dan pesan.
- `L3-4.6` **Peti mati dan kain kafan:** bisa di-craft (kayu dan kain) untuk makam pemain atau villager. Jenazah yang dikafani atau dimasukkan peti tidak membusuk dan tidak menarik mob.
- `L3-4.7` **Ziarah:** villager sesekali datang ke makam keluarganya, berdiri sebentar, dan menaruh bunga. Jadwalnya masuk rutinitas harian villager.
- `L3-4.8` **Cedera kerja villager:** tiap profesi punya risiko sendiri, misalnya pandai besi luka bakar, penebang kayu kena kapak, nelayan tenggelam, dan petani terkilir. Cedera ini masuk sistem luka yang sama dan dirawat di klinik desa.
- `L3-4.9` **Kesejahteraan desa:** desa yang punya klinik aktif dan makam terawat membuat villager lebih betah, lebih cepat berkembang, dan harga dagangnya lebih baik. Desa tanpa itu pelan-pelan murung dan produktivitasnya turun.
- `L3-4.18` **Villager menolong spontan:** villager terdekat lari menolong atau memanggil dokter kalau melihat orang jatuh atau pingsan.
- `L3-4.19` **Gosip desa:** villager membicarakan kejadian seperti serangan zombie atau kematian, dan itu memengaruhi suasana desa.
- `L3-4.20` **Anak villager belajar profesi:** anak villager mengikuti orang tuanya bekerja, termasuk dokter dan petani obat, lalu mewarisi profesinya saat dewasa.
- `L3-4.21` **Villager ingat jasa pemain:** villager yang pernah ditolong pemain memberi diskon, hadiah, atau sapaan khusus, dan ingatan itu pelan-pelan memudar kalau lama tidak bertemu.
- `L3-4.22` **Keluarga villager:** villager punya pasangan dan anak yang tinggal serumah, dan keluarganya ikut berduka kalau ada yang meninggal.

### L3: Bangunan dan pemerintahan desa

- `L3-8.1` **Penjara desa:** desa punya bangunan penjara. Pencuri yang ditangkap penjaga, atau pemain yang menyerang warga, ditahan beberapa hari game. Tahanan diberi makan, bisa dijenguk keluarga, dan bisa mencoba kabur. Lama hukuman ikut beratnya perbuatan dan bisa diatur di config.
- `L3-8.2` **Kepala desa:** villager yang dipilih warga dari tetua atau tokoh yang paling disukai, lewat pemilihan sederhana tiap beberapa tahun game. Kepala desa membuat aturan (jam malam, larangan keluar saat wabah, pembagian kas), mendamaikan pertengkaran, mengurus hutang yang menunggak, menerima utusan desa lain, dan memimpin rapat di balai desa. Kepala desa yang buruk bisa diganti warga.
- `L3-8.3` **Balai desa:** tempat kepala desa dan tetua rapat, villager berkumpul saat ada masalah, dan papan pengumuman, poster buronan, serta buku sejarah desa disimpan.
- `L3-8.4` **Gudang desa:** tempat stok makanan dan barang bersama desa, diisi dari pajak dan hasil kerja. Bisa dijarah, terbakar, atau rusak karena hama, dan isinya memengaruhi ketahanan desa saat gagal panen.
- `L3-8.5` **Perpustakaan:** bangunan berisi buku pengetahuan, termasuk buku medis, pertanian, dan sejarah desa. Pemain dan villager bisa membaca, dan villager yang sering membaca keahliannya naik lebih cepat.
- `L3-8.6` **Kedai:** tempat villager nongkrong sore dan malam, makan, minum, mengobrol, bergosip, dan kadang bertengkar. Pemilik kedai adalah profesi sendiri, kedai jadi tempat kabar menyebar paling cepat, dan musisi desa bermain di sana.
- `L3-8.7` **Tempat mandi umum:** sumber air atau pemandian di desa tempat villager mandi dan mencuci, dan villager yang jarang mandi lebih mudah terkena penyakit kulit.
- `L3-8.8` **Pemadam kebakaran desa:** desa yang cukup besar membangun menara air dan menunjuk villager pemadam yang datang membawa ember dan alat saat lonceng kebakaran berbunyi, sehingga api lebih cepat padam.
- `L3-8.9` **Rumah terbengkalai:** rumah yang penghuninya meninggal tanpa ahli waris pelan-pelan rusak, berdebu, dan ditumbuhi tanaman, sampai ditempati villager baru atau diperbaiki tukang bangunan.
- `L3-8.10` **Desa naik level:** desa berkembang dari kampung kecil, desa, sampai kota kecil berdasarkan jumlah warga, kas, dan bangunan. Tiap level membuka bangunan dan profesi baru, misalnya klinik besar, sekolah, penjara, dan tentara.
- `L3-8.11` **Peta desa:** papan peta di balai desa yang menunjukkan rumah, klinik, gudang, menara, makam, dan jalan, dan diperbarui otomatis saat desa membangun.
- `L3-8.12` **Sensus desa:** jumlah warga, kelahiran, kematian, pindah, dan penyebab kematian dicatat tiap musim dan bisa dibaca di balai desa.
- `L3-8.13` **Tradisi tiap desa:** tiap desa punya kebiasaan sendiri yang dibuat acak saat desa lahir, misalnya pakaian khas, makanan khas, cara merayakan panen, cara memakamkan, dan salam. Tradisi terbawa oleh villager yang pindah desa dan bisa bercampur pelan-pelan.
- `L3-8.14` **Musisi desa:** villager yang memainkan musik di acara desa, kedai, dan pemakaman, dengan animasi memainkan alat musik. Jangan membuat atau memasukkan file musik apa pun. Siapkan slot suara di sounds.json dan folder kosong yang jelas namanya (misalnya per jenis acara), dan tulis di docs cara menambah musik sendiri. Kalau slot masih kosong, musisi tetap beranimasi tanpa suara.

### L3: Rumah dan kehidupan sehari-hari

- `L3-8.15` **Isi rumah dan barang berharga:** rumah villager berisi banyak barang yang sesuai profesi dan kekayaannya (perabot, peti berisi makanan, alat kerja, uang, obat, buku, perhiasan, dan barang kenangan). Villager yang makin kaya menambah isi rumahnya, dan yang miskin rumahnya sederhana. Semua isi rumah bisa dijarah pemain, tapi ada akibatnya: pemilik menyadari barangnya hilang, saksi bisa melapor ke penjaga, pelaku bisa dikejar dan dipenjara, reputasi di desa turun, dan kabarnya menyebar ke desa lain. Penjarahan saat pemilik pergi atau malam hari lebih kecil risikonya ketahuan.
- `L3-8.16` **Kebun pribadi:** rumah bisa punya kebun kecil sayur, bunga, atau tanaman obat yang dirawat pemiliknya, dan hasilnya dipakai sendiri atau dijual di pasar.
- `L3-8.17` **Lampu rumah:** lampu dan perapian menyala dan padam sesuai penghuni bangun, beraktivitas, atau tidur, jadi desa terlihat hidup dari kejauhan di malam hari.
- `L3-8.18` **Pakaian sesuai musim:** villager berganti pakaian sesuai musim dan cuaca (baju tebal di musim dingin, baju tipis di musim panas, jas hujan atau tudung saat hujan) sebagai tampilan dan kebiasaan. Tidak ada sistem suhu tubuh, jadi pakaian tidak memengaruhi kondisi tubuh.
- `L3-8.19` **Tidur siang di hari libur:** villager memakai hari libur untuk tidur siang, bersantai, atau berkunjung ke kerabat.
- `L3-8.20` **Jalan-jalan sore:** pasangan atau sahabat berjalan-jalan berdua di sore hari, mengobrol, dan duduk di tempat favorit.
- `L3-8.21` **Anak minta digendong:** anak kecil yang capek minta digendong orang tuanya, lalu digendong dengan animasi.
- `L3-8.22` **Lansia bertongkat:** villager lansia berjalan lebih lambat dengan tongkat, sesekali berhenti untuk istirahat.
- `L3-8.23` **Bersenandung saat kerja:** villager kadang bersenandung atau bersiul kecil saat bekerja, lebih sering kalau suasana hatinya baik.
- `L3-8.24` **Kesal kalau kebunnya diinjak:** villager menegur atau marah kalau pemain atau villager lain menginjak kebun dan tanamannya.
- `L3-8.25` **Mengantar makan siang:** anak atau pasangan mengantar makan siang ke tempat kerja keluarganya.
- `L3-8.26` **Minum pagi di depan rumah:** villager minum kopi atau teh di depan rumah di pagi hari sambil menyapa yang lewat.
- `L3-8.27` **Kehujanan:** saat hujan turun tiba-tiba, villager di luar berlari mencari tempat teduh sambil menutupi kepala.
- `L3-8.28` **Ngobrol di ruang tunggu:** villager yang menunggu di klinik mengobrol satu sama lain soal penyakit dan kabar desa.
- `L3-8.29` **Memanggil anak pulang:** orang tua memanggil anaknya pulang menjelang malam, dan anak yang bandel pulang terlambat lalu ditegur.
- `L3-8.30` **Mengelus hewan:** villager mengelus kucing, anjing, atau ternak yang lewat, lebih sering untuk hewan peliharaannya sendiri.
- `L3-8.31` **Kaget dikejutkan:** villager terlonjak kaget kalau didekati diam-diam dari belakang atau mendengar suara keras dekat, lalu marah atau tertawa sesuai sifatnya.
- `L3-8.32` **Menolak pemberian:** villager menolak barang atau bantuan dari orang yang tidak dia sukai.
- `L3-8.33` **Menghindari orang yang dibenci:** villager memilih jalan lain kalau melihat orang yang dia benci di depannya.
- `L3-8.34` **Melambai dari jauh:** villager melambaikan tangan ke kenalan yang terlihat dari kejauhan.
- `L3-8.35` **Tertawa bersama:** villager yang mengobrol akrab kadang tertawa bersama dengan animasi dan suara.
- `L3-8.36` **Menangis sendirian:** villager yang berduka kadang menangis sendirian di rumah atau di makam, dan menjadi lebih pendiam selama beberapa hari.

### L3: Profesi, ekonomi, dan perjalanan

- `L3-8.37` **Tukang bangunan:** profesi yang khusus membangun dan memperbaiki rumah, benteng, dan jalan desa, sehingga villager lain tidak perlu meninggalkan pekerjaannya. Bekerja dari rencana desa dan kas desa.
- `L3-8.38` **Penambang desa:** menambang di gua dekat desa untuk batu, bijih, dan batu bara, dengan risiko reruntuhan, gas beracun, jatuh, dan tersesat. Penambang yang tidak pulang dicari oleh keluarga atau penjaga.
- `L3-8.39` **Pemburu:** berburu hewan untuk daging dan kulit, menjaga agar hewan tidak habis di satu area, dan bisa terluka diserang hewan liar.
- `L3-8.40` **Tukang pos:** mengantar surat dan paket antar villager dan antar desa, termasuk surat untuk pemain ke kotak surat di rumahnya.
- `L3-8.41` **Penggembala:** villager yang membawa ternak ke padang rumput di pagi hari, menjaganya dari hewan liar, dan memasukkannya kembali ke kandang sore hari.
- `L3-8.42` **Anjing penjaga kandang:** anjing desa berjaga di dekat kandang dan rumah, menggonggong kalau ada rubah, serigala, zombie, atau pencuri, dan bisa terluka saat melawan.
- `L3-8.43` **Gaji dan pengangguran:** villager dibayar dari hasil kerja atau kas desa. Villager tanpa pekerjaan pelan-pelan jadi miskin, lebih mungkin mencuri, atau pindah ke desa lain untuk mencari kerja.
- `L3-8.44` **Toko pemain:** pemain bisa membuka toko di bangunan miliknya di desa, mengisi rak, dan memasang harga. Villager datang belanja sesuai kebutuhan dan uangnya, dan toko bisa dirampok.
- `L3-8.45` **Upah harian:** pemain bisa menyewa villager untuk bekerja di lahan, membangun rumah, atau menjaga barang, dengan bayaran harian. Villager yang dibayar kurang atau diperlakukan buruk bisa berhenti.
- `L3-8.46` **Kereta kuda villager:** villager kaya punya kereta kuda untuk mengangkut barang ke pasar atau desa lain, dengan jalur yang mengikuti jalan desa.
- `L3-8.47` **Perahu nelayan:** nelayan berangkat pagi dengan perahu dan pulang membawa ikan. Saat badai, perahu bisa terbalik dan nelayan bisa tenggelam atau hilang.
- `L3-8.48` **Kuda bisa luka dan capek:** kuda punya sistem tubuh sederhana (stamina, luka kaki, pincang, patah) dan butuh istirahat, makan, dan perawatan.
- `L3-8.49` **Pos istirahat:** penginapan kecil di antara desa yang dijaga seorang villager, tempat pedagang, pengawal, dan pemain menginap, makan, dan berlindung dari malam atau badai.
- `L3-8.50` **Rambu jalan:** villager memasang papan petunjuk arah dan jarak ke desa tetangga di persimpangan jalan, dan memperbaikinya kalau rusak.
- `L3-8.51` **Pedagang keliling desa:** villager yang berkeliling dari rumah ke rumah menjual barang kecil, membawa kabar dari desa lain, dan bisa dirampok di jalan.

### L3: Pemain dan desa

- `L3-8.52` **Anak angkat dan murid:** pemain bisa mengangkat anak yatim villager yang lalu tinggal di rumah pemain dan tumbuh besar, atau mengajari villager menjadi dokter, perawat, atau petani obat.
- `L3-8.53` **Surat dari villager:** villager yang mengenal pemain sesekali mengirim surat lewat tukang pos, misalnya berterima kasih, mengundang ke acara, mengabarkan kejadian, atau minta tolong. Isinya dibuat dari ingatan dan hubungan villager itu.
- `L3-8.54` **Teman perjalanan:** villager yang akrab bisa diajak ikut berpetualang, membantu bertarung atau mengobati sesuai profesinya, memakai sistem tubuh yang sama, dan bisa terluka, cacat, atau meninggal. Keluarganya menunggu dan bereaksi saat dia pulang atau tidak pulang.
- `L3-8.55` **Buku harian pemain:** buku yang otomatis mencatat kejadian penting yang dialami pemain (luka berat, operasi, menyelamatkan orang, kematian teman, penjarahan, gelar) lengkap dengan hari dan tempat.
- `L3-8.56` **Gelar dari desa:** pemain mendapat gelar dari perbuatannya, misalnya "Dokter Desa", "Pahlawan Desa", atau "Pencuri", dan villager memanggil pemain dengan gelar itu dalam dialog dan bark.
- `L3-8.57` **Kartu identitas desa:** pemain yang menjadi warga resmi mendapat kartu identitas. Penjaga memeriksanya di gerbang saat jam malam atau saat desa sedang waspada, dan orang asing tanpa kartu lebih diawasi.
- `L3-8.58` **Villager minta dikawal:** villager yang takut berjalan sendiri, misalnya pedagang, lansia, atau dokter yang dipanggil ke desa lain, meminta pemain mengawalnya dengan bayaran. Di jalan bisa ada serangan zombie, hewan liar, atau perampok.

### L3: Kriminal dan hukum

- `L3-8.59` **Pasar gelap:** pedagang rahasia yang muncul di tempat tersembunyi atau malam hari, membeli barang curian dengan harga murah dan menjual barang langka atau terlarang dengan harga mahal. Ketahuan berdagang di sana menurunkan reputasi.
- `L3-8.60` **Kunci dan gembok:** pintu, peti, dan lemari bisa dikunci. Pemain bisa membobolnya dengan alat bobol dan minigame singkat, dengan keahlian yang naik seiring latihan, dan suara bobolan bisa didengar villager di sekitar.
- `L3-8.61` **Barang curian bertanda:** barang hasil jarah membawa tanda pemiliknya. Kalau dijual atau dipakai di desa yang sama, pemilik atau saksi bisa mengenalinya. Tanda hilang setelah dijual ke pasar gelap atau dibawa cukup jauh.
- `L3-8.62` **Saksi mata:** villager yang melihat kejahatan mengingat pelakunya. Pemain bisa menyogok, mengancam, atau mengejar saksi sebelum dia sampai ke penjaga. Saksi yang penakut lebih mudah diancam, yang jujur lebih susah disogok.
- `L3-8.63` **Wajah dikenali:** topeng, tudung, atau helm membuat pemain lebih susah dikenali saat berbuat jahat. Villager tetap bisa mengenali dari baju, suara, atau barang yang dibawa, dengan peluang lebih kecil.
- `L3-8.64` **Hadiah buronan:** pemain atau villager yang sering berbuat jahat dipasang poster buronan di papan pengumuman desa. Penjaga lebih waspada, dan pemain lain atau pemburu hadiah NPC bisa menangkapnya untuk mendapat hadiah dari kas desa.
- `L3-8.65` **Hutang piutang:** villager bisa meminjam uang ke villager lain atau ke pemain, dengan tenggat. Yang menunggak ditagih, hubungannya memburuk, dan bisa dilaporkan ke kepala desa.
- `L3-8.66` **Perampok jalanan:** kelompok perampok yang tinggal di kamp tersembunyi dan mencegat karavan atau pemain di jalan sepi. Pemain bisa melawan, menyerahkan barang, menawar, atau kabur, dan perampok yang tertangkap dibawa ke penjara desa.
- `L3-8.67` **Balas dendam:** keluarga atau sahabat korban pembunuhan bisa mengincar pelakunya, termasuk pemain, dengan cara sesuai sifatnya (menyerang langsung, menyewa orang, atau melapor). Dendam bisa reda seiring waktu atau setelah ganti rugi.

### L3: Pertahanan, bencana, dan zombie

- `L3-8.68` **Ronda malam warga:** selain penjaga resmi, villager dewasa bergantian ronda malam di sekitar rumah dengan obor dan kentongan, dan ikut membunyikan tanda bahaya.
- `L3-8.69` **Jebakan:** villager memasang jebakan di sekitar desa untuk zombie, misalnya lubang berpaku, jerat, dan tombak tersembunyi. Jebakan bisa melukai pemain, villager, dan hewan memakai sistem luka yang sama, perlu dirawat dan dipasang ulang, dan villager memberi tanda atau memperingatkan warganya soal letaknya.
- `L3-8.70` **Menara pengawas dengan lonceng:** penjaga di menara melihat bahaya dari jauh, dengan jarak pandang yang turun di malam hari, kabut, dan hujan, lalu membunyikan lonceng dengan pola berbeda untuk zombie, kebakaran, atau serangan desa lain. Seluruh desa bereaksi sesuai pola itu.
- `L3-8.71` **Gerbang dibuka dan ditutup:** penjaga menutup gerbang saat malam atau saat bahaya dan membukanya pagi hari. Villager yang telat pulang harus memanggil penjaga, dan orang asing diperiksa sebelum masuk.
- `L3-8.72` **Gudang senjata:** tempat penjaga mengambil dan mengembalikan senjata dan armor. Stoknya diisi dari pandai besi dan kas desa, bisa kosong kalau dijarah, dan penjaga tanpa senjata bertarung lebih buruk.
- `L3-8.73` **Parit berisi air atau api:** desa yang sering diserang menggali parit di luar tembok, diisi air atau, untuk desa yang lebih maju, minyak yang bisa dibakar saat serangan besar.
- `L3-8.74` **Zombie mantan warga:** villager yang mati karena infeksi bisa bangkit menjadi zombie yang masih memakai baju dan wajah aslinya. Keluarga dan teman mengenalinya, bereaksi sedih atau ragu menyerang, dan namanya tercatat di buku sejarah desa.
- `L3-8.75` **Zombie mengikuti suara:** lonceng, ledakan, teriakan, dan suara pertempuran menarik zombie dari jauh sesuai kerasnya suara, memakai sistem suara yang sudah ada. Membunyikan lonceng jadi pilihan dengan risiko.
- `L3-8.76` **Mencari korban:** setelah serangan, villager dan penjaga menyisir desa mencari yang luka, pingsan, atau hilang, membawa korban ke klinik dengan tandu, dan mendata siapa yang tewas.
- `L3-8.77` **Pemakaman massal:** kalau korbannya banyak, desa membuat makam bersama dengan nisan berisi nama-nama korban dan mengadakan acara duka.
- `L3-8.78` **Desa trauma:** setelah serangan besar, villager lebih penakut dan waspada selama beberapa hari, jarang keluar malam, kepala desa memberlakukan jam malam, dan suasana desa pulih pelan-pelan.
- `L3-8.79` **Kebakaran:** api dari perapian, lampu, atau petir bisa membakar rumah. Villager berteriak, berkumpul, dan memadamkan bersama memakai ember air, lalu tukang bangunan memperbaiki. Korban luka bakar dibawa ke klinik.
- `L3-8.80` **Gagal panen:** cuaca buruk atau hama bisa merusak panen, membuat makanan langka dan harga naik, villager kelaparan dan lebih mudah sakit, dan desa bisa minta bantuan desa lain.
- `L3-8.81` **Wabah dari mayat:** mayat manusia atau hewan yang tidak dikubur atau dibakar lama-lama membusuk, menarik lalat, dan menjadi sumber penyakit bagi desa di sekitarnya.
- `L3-8.82` **Sumur bersih dan kotor:** sumur bisa tercemar oleh mayat, kotoran ternak, atau banjir, membuat villager yang minum sakit perut atau diare. Sumur bisa dibersihkan dan ditutup supaya aman.
- `L3-8.83` **Perang antar desa:** desa yang hubungannya buruk, terutama karena rebutan lahan, air, atau dendam lama, bisa saling menyerang memakai penjaga, pemanah, dan tentara. Pemain bisa memihak, menengahi, atau tidak ikut campur, dan semua korban memakai sistem tubuh yang sama.
- `L3-8.84` **Pengungsi:** desa yang hancur karena serangan, kebakaran, atau perang mengirim penduduknya mengungsi ke desa lain. Desa penerima bisa menerima atau menolak, dan pengungsi membawa ingatan, keahlian, dan tradisinya.
- `L3-8.85` **Bulan purnama:** di malam bulan purnama zombie muncul lebih banyak dan lebih agresif, penjaga ditambah, dan villager pulang lebih awal. Untuk pemain: malam lebih terang sehingga jarak pandang lebih jauh, tapi bahaya di luar lebih tinggi, dan serangan zombie ke desa lebih sering terjadi.
- `L3-8.86` **Kabut tebal:** kabut muncul di pagi hari atau di biome tertentu. Untuk pemain: jarak pandang turun (efek kabut di render dan persepsi), suara terdengar lebih jauh daripada yang terlihat, lebih mudah tersesat dan jatuh, dan zombie bisa muncul dekat tanpa terlihat. Penjaga di menara juga sulit melihat, jadi desa lebih rawan.
- `L3-8.87` **Badai:** villager berlindung di rumah, pekerjaan luar berhenti, atap yang rusak bisa bocor, dan petir bisa menyebabkan kebakaran. Untuk pemain: jalan lebih licin dan suara hujan menutupi suara langkah musuh.

### L3: Hewan dan alam

- `L3-8.88` **Hewan liar lebih pintar:** serigala berburu berkelompok dan mengepung mangsa, rubah mencuri ternak dan barang di malam hari, dan hewan pemangsa menghindari desa yang dijaga dengan baik.
- `L3-8.89` **Jejak kaki:** pemain, villager, dan mob meninggalkan jejak di tanah, salju, pasir, dan lumpur yang bisa diikuti pemain, penjaga, dan pemburu. Jejak memudar seiring waktu dan cepat hilang karena hujan.
- `L3-8.90` **Bau badan dan darah:** luka berdarah, bangkai, dan makanan mengeluarkan bau yang menyebar terbawa angin. Zombie dan hewan pemangsa bisa mencium dari jauh dan datang ke sumbernya.

### L3: Sosial dan keluarga

- `L3-8.91` **Warisan:** rumah, barang, dan uang villager yang meninggal jatuh ke pasangan atau anaknya. Kalau tidak ada keluarga, masuk ke kas desa dan rumahnya bisa dihuni villager lain.
- `L3-8.92` **Cerita turun-temurun:** villager lansia sesekali berkumpul dengan anak-anak di dekat perapian atau di alun-alun dan menceritakan kejadian besar dari buku sejarah desa (serangan besar, kebakaran, pahlawan, kematian penting). Isinya dirangkai dari templat dan data kejadian, dan bisa sedikit dilebih-lebihkan.
- `L3-8.93` **Anak nakal:** sesekali anak villager iseng, misalnya melempar batu, masuk rumah orang, memetik kebun tetangga, atau mengikuti pemain. Orang tuanya menegur, dan sifat anak memengaruhi seberapa sering dia nakal.
- `L3-8.94` **Anak hilang:** anak yang bermain terlalu jauh bisa tersesat. Keluarganya panik, desa ramai-ramai mencari dengan obor dan memanggil nama anak itu, dan pemain bisa ikut mencari lewat jejak kaki.
- `L3-8.95` **Cemburu:** villager bisa cemburu kalau pasangannya terlalu akrab dengan villager lain atau pemain, yang memicu pertengkaran, menjauh, atau putus, tergantung sifatnya.
- `L3-8.96` **Persahabatan erat:** dua villager yang bersahabat sering menghabiskan waktu bersama, saling membantu, membela saat ada masalah, dan sangat berduka kalau salah satunya meninggal.
- `L3-8.97` **Tetangga ribut:** pertengkaran soal batas kebun, ternak yang masuk lahan, atau suara berisik. Bisa mereda sendiri, didamaikan kepala desa, atau didamaikan pemain.
- `L3-8.98` **Kenalan baru:** villager pindahan pelan-pelan berkenalan dengan tetangga, dari canggung dan menjaga jarak sampai akrab, dan kecepatannya ikut sifat keramahan masing-masing.
- `L3-8.99` **Gosip tentang villager lain:** villager membicarakan villager lain, misalnya yang baru menikah, yang sakit, atau yang ketahuan mencuri. Gosip memengaruhi hubungan dan reputasi orang yang dibicarakan, dan bisa salah atau dilebih-lebihkan.
- `L3-8.100` **Minta maaf dan baikan:** villager yang bertengkar bisa berbaikan, kadang dengan memberi hadiah kecil atau lewat bantuan teman, dan villager yang gengsian butuh waktu lebih lama.
- `L3-8.101` **Bantu tetangga:** villager membantu tetangga mengangkat barang, memperbaiki pagar, menjaga anak, atau merawat yang sakit, dan bantuan itu menaikkan hubungan.
- `L3-8.102` **Kangen:** villager yang keluarganya pindah atau pergi jauh kadang melamun, menatap ke arah jalan, dan mengirim surat lewat tukang pos.
- `L3-8.103` **Bangga:** orang tua dan keluarga terlihat senang dan bercerita ke tetangga kalau anaknya menjadi dokter, penjaga, atau berhasil menolong orang.
- `L3-8.104` **Bosan dan ganti profesi:** villager yang terlalu lama di pekerjaan yang sama bisa bosan, kerjanya melambat, dan sesekali memutuskan belajar profesi lain kalau ada tempat kerja yang kosong.
- `L3-8.105` **Teman masa kecil:** anak-anak villager yang tumbuh bersama punya hubungan awal yang kuat dan tetap akrab sampai dewasa, kecuali ada kejadian yang merusaknya.
- `L3-8.106` **Dijauhi warga:** villager yang sering mencuri, bikin ribut, atau menyakiti orang dikucilkan, jarang diajak ngobrol atau diundang ke acara, dan bisa berubah kalau perilakunya membaik.
- `L3-8.107` **Nasehat tetua:** villager lansia memberi nasehat ke yang lebih muda, dan nasehat itu memengaruhi keputusan mereka, misalnya berhenti mencuri, berbaikan, atau berhati-hati di malam hari.
- `L3-8.108` **Pinjam barang:** tetangga saling meminjam alat atau makanan, dan ada yang lupa atau sengaja tidak mengembalikan, yang memengaruhi hubungan mereka.
- `L3-8.109` **Merayakan kabar baik:** kelahiran bayi, pernikahan, atau kesembuhan dari sakit parah membuat tetangga dan teman datang mengucapkan selamat dan membawa makanan atau hadiah kecil.
- `L3-8.110` **Kelompok pertemanan:** villager membentuk kelompok sendiri, misalnya kelompok petani, penjaga, atau anak muda, yang sering nongkrong bersama dan saling membela.
- `L3-8.111` **Penonton duel dan latihan:** villager berkumpul menonton duel atau latihan penjaga di tempat latihan, bersorak mendukung jagoannya, dan bubar saat selesai.
- `L3-8.112` **Pahlawan desa disambut:** penjaga, dokter, atau pemain yang menyelamatkan banyak orang atau mengusir serangan besar disambut warga saat pulang, dielu-elukan di alun-alun, dan dicatat di buku sejarah desa.
- `L3-8.113` **Mengajari anak bertarung:** orang tua yang bekerja sebagai penjaga atau pemanah mengajak anaknya berlatih memakai pedang kayu atau busur kecil, dan anak itu lebih mungkin menjadi penjaga saat dewasa.
- `L3-8.114` **Senjata di rumah:** sebagian rumah villager menyimpan senjata sederhana untuk menjaga diri, sesuai sifat dan profesi penghuninya, dan senjata itu bisa dicuri.
- `L3-8.115` **Membela rumah:** saat zombie atau pencuri masuk rumah, penghuni yang pemberani melawan dengan senjata di rumah atau benda apa saja yang ada (alat kerja, panci, kursi), sementara yang penakut bersembunyi, kabur, atau berteriak minta tolong.
- `L3-8.116` **Menemani pasien di malam hari:** keluarga atau pasangan menginap di klinik, tidur di kursi samping kasur pasien, dan terbangun kalau pasien gelisah.
- `L3-8.117` **Nama bayi dari orang yang dihormati:** villager kadang menamai bayinya sesuai nama pahlawan desa, dokter yang menyelamatkan keluarganya, atau pemain kalau hubungannya sangat baik.
- `L3-8.118` **Bekal untuk yang pergi jauh:** keluarga menyiapkan makanan dan barang untuk anggota yang akan pergi jauh, seperti penjaga yang mengawal, pedagang, atau nelayan, dan memberikannya sebelum berangkat.
- `L3-8.119` **Mengantar dan menyambut di gerbang:** keluarga mengantar anggota yang berangkat sampai gerbang desa, melambai sampai tidak terlihat, dan menyambut atau berlari memeluk saat dia pulang.

### L3: Perasaan

- `L3-8.120` **Kesepian:** villager yang tinggal sendiri tanpa teman dekat makin murung, jarang keluar rumah, dan kesehatannya pelan-pelan menurun, sampai ada yang mengajaknya berteman.
- `L3-8.121` **Takut kehilangan:** villager yang pernah kehilangan keluarga menjadi lebih protektif, melarang anaknya bermain jauh, dan lebih panik saat ada bahaya.
- `L3-8.122` **Lega:** villager yang selamat dari bahaya terlihat lega, memeluk keluarganya, menangis, atau duduk lemas sebentar.
- `L3-8.123` **Malu:** villager yang ketahuan berbuat salah atau ditolak cintanya menghindari orang tertentu selama beberapa hari dan berbicara lebih sedikit.
- `L3-8.124` **Terima kasih yang tulus:** villager yang nyawanya diselamatkan pemain mengingatnya dengan sangat kuat, sesekali datang membawa hadiah, membela pemain di depan warga lain, dan menceritakannya ke keluarganya.
- `L3-8.125` **Marah yang dipendam:** villager penakut yang disakiti tidak langsung membalas, tapi rasa marahnya tersimpan dan bisa muncul belakangan, misalnya melapor ke penjaga, menyebar gosip, atau menolak membantu saat dibutuhkan.

### L3: Kehidupan seputar luka dan medis

- `L3-8.126` **Anak takut darah:** anak villager menangis, menutup mata, atau lari ke orang tuanya saat melihat orang terluka, darah, atau mayat, dan bisa mimpi buruk setelahnya.
- `L3-8.127` **Makanan untuk yang sakit:** keluarga atau tetangga memasak sup atau bubur dan mengantarkannya ke kamar atau klinik untuk villager atau pemain yang sedang sakit atau dirawat.
- `L3-8.128` **Cerita luka:** villager yang punya bekas luka besar atau cacat suka menceritakan asal-usulnya saat diajak ngobrol, dan ceritanya diambil dari kejadian asli di catatan medisnya.
- `L3-8.129` **Villager pensiun:** villager yang cacat berat atau sudah tua berhenti bekerja, lebih banyak di rumah atau di bangku desa, diurus keluarganya, dan profesinya diwariskan atau diisi villager lain.
- `L3-8.130` **Villager cacat tetap bekerja:** villager yang kehilangan tangan, kaki, atau penglihatan pindah ke pekerjaan yang sesuai kemampuannya, misalnya menjaga toko, mengajar, atau mencatat di balai desa, dan kecepatan kerjanya ikut cacatnya.
- `L3-8.131` **Prostetik untuk villager:** villager yang diamputasi bisa dibuatkan kaki atau tangan palsu di klinik dengan bahan dan biaya perak, memakai sistem prostetik yang sama dengan pemain, sehingga bisa kembali bekerja sebagian.
- `L3-8.132` **Merawat orang tua yang sakit:** anak dan keluarga bergantian menjaga orang tua yang sakit lama, mengantar ke klinik, dan mengatur jadwal kerjanya sendiri, sehingga kerja mereka ikut melambat.
- `L3-8.133` **Dukungan bersama:** warga berkumpul di rumah keluarga atau di alun-alun untuk menemani dan menyemangati keluarga villager yang sakit parah, hilang, atau baru mengalami kecelakaan, tanpa unsur agama tertentu, dan suasana duka atau harapan memengaruhi emosi warga.
- `L3-8.134` **Takut tempat kejadian:** villager menghindari tempat keluarganya meninggal atau tempat dia pernah terluka parah, memilih jalan memutar, dan rasa takut itu pelan-pelan berkurang seiring waktu.
- `L3-8.135` **Berubah setelah sembuh:** villager yang selamat dari luka parah bisa berubah sifatnya, misalnya lebih berhati-hati, lebih menghargai keluarga, lebih pemberani, atau malah trauma dan penakut, tergantung sifat awal dan kejadiannya.
- `L3-8.136` **Menanyakan kabar:** tetangga dan teman yang bertemu villager atau pemain yang baru sembuh menanyakan keadaannya, ikut senang, atau memberi nasehat.
- `L3-8.137` **Menjenguk dengan bunga:** teman dan keluarga datang ke klinik membawa bunga atau makanan untuk pasien rawat inap, dan kunjungan itu sedikit memperbaiki suasana hati pasien.
- `L3-8.138` **Menolak berobat karena mahal:** villager miskin menunda ke klinik sampai penyakitnya parah. Pemain bisa membantu membayar dengan perak, dan villager itu mengingat bantuannya.
- `L3-8.139` **Dokter desa dihormati:** dokter yang sering berhasil menyembuhkan disegani warga, sering disapa dan diberi hadiah kecil, dan pendapatnya didengar di balai desa. Dokter yang sering gagal kehilangan kepercayaan warga.
- `L3-8.140` **Belajar dari kejadian:** setelah ada kejadian buruk, villager mengubah perilakunya, misalnya lebih hati-hati di dekat sungai setelah ada yang tenggelam, tidak keluar malam setelah serangan zombie, atau memasang pagar di tepi jurang. Perubahan ini pelan-pelan memudar kalau lama tidak terjadi lagi.

### `L3-9` Mata uang perak

- Mata uang utama adalah koin perak. Uang tidak berbentuk item di inventory, tapi berupa saldo angka per pemain dan per villager, ditampilkan di HUD dompet dan layar inventory.
- Logam dan permata bisa ditukar ke perak dan sebaliknya di penukar uang (villager di balai desa atau pedagang). Kurs awal di config, misalnya 1 gold ingot = 10 perak, 1 diamond = 100 perak, 1 netherite ingot = 1.000 perak, dan emerald vanilla dikonversi ke perak dengan kurs sendiri. Penukar mengambil potongan kecil.
- Semua harga, gaji, pajak, kas desa, hutang, upah, toko pemain, dan klinik memakai perak. Semua bagian prompt sebelumnya yang menyebut emerald sebagai uang diganti ke perak.
- Uang yang dijarah dari rumah, peti, atau mayat langsung masuk ke saldo pelakunya sebagai angka, dan pemiliknya kehilangan saldo sebesar itu.
- Saldo disimpan di server dan divalidasi di sana supaya tidak bisa dicurangi.

### L4: Kehidupan

- `L4-119` **Anak menunggu orang tua pulang:** menjelang jam pulang kerja, anak villager duduk atau bermain di depan rumah sambil menunggu, lalu berlari menyambut dan memeluk orang tuanya saat terlihat datang. Kalau orang tuanya tidak pulang (terluka, hilang, atau meninggal), anak itu terlihat bingung dan sedih, dan memicu keluarga atau tetangga mencari.
- `L4-120` **Cerita serangan zombie di kedai:** pengalaman diserang zombie menjadi bahan obrolan di kedai dan alun-alun, diceritakan oleh yang selamat dan kadang dilebih-lebihkan, dan memengaruhi rasa takut warga.
- `L4-121` **Latihan lonceng bahaya:** desa sesekali mengadakan latihan lonceng bahaya di siang hari, sehingga warga tahu harus berlindung ke mana dan penjaga tahu posnya. Desa yang sering latihan lebih cepat dan lebih tertib saat serangan sungguhan.
- `L4-122` **Menyembunyikan anggota keluarga yang terinfeksi:** villager bisa menyembunyikan anggota keluarganya yang digigit dari penjaga dan dokter karena takut dipisahkan, sehingga infeksi bisa menyebar diam-diam di desa. Pemain atau penjaga bisa menemukannya lewat gejala, gosip, atau suara dari rumah.
- `L4-123` **Penjaga berat hati:** penjaga atau villager yang harus menghadapi zombie mantan teman atau keluarganya ragu sebentar sebelum menyerang, dan bisa menolak atau berduka setelahnya.
- `L4-124` **Acara perpisahan tanpa jasad:** keluarga yang anggotanya berubah menjadi zombie atau hilang mengadakan acara perpisahan di makam desa tanpa jasad, dengan nisan berisi nama, tanpa unsur agama tertentu.
- `L4-125` **Desa waspada wabah:** saat banyak warga terinfeksi, kepala desa bisa menutup pasar dan kedai, membatasi keluar masuk desa, dan warga menjaga jarak, jarang berkumpul, dan lebih sering diam di rumah sampai wabah reda.
- `L4-126` **Curiga pada orang asing:** saat wabah, orang luar yang datang (pemain, pedagang, atau pengungsi) diperiksa dulu di gerbang oleh penjaga atau dokter, dan yang terlihat bergejala ditolak atau dikarantina.
- `L4-127` **Penyintas dihormati:** villager atau pemain yang sembuh dari infeksi zombie disegani warga, sering ditanya ceritanya, dan dicatat di buku sejarah desa.
- `L4-128` **Villager menyeret korban dari bahaya:** penjaga atau warga yang berani menarik korban yang pingsan atau terluka ke tempat aman saat ada serangan, kebakaran, atau zombie, memakai sistem menyeret tubuh. Keberanian dan hubungan dengan korban menentukan siapa yang mau, dan villager penakut hanya berteriak minta tolong.
- `L4-129` **Enggan menyentuh mayat:** sebagian villager tidak mau memegang mayat dan hanya keluarga, penggali kubur, penjaga, atau tenaga medis yang mau mengurusnya. Warga lain menjaga jarak, menutup hidung, atau memanggil orang yang mau, dan rasa enggan ini berkurang kalau mereka sudah sering melihat kematian, misalnya saat wabah.

# Bab 13. Jagal hewan

### `A-10B` FITUR JAGAL (BUTCHERING) HEWAN

- Hewan yang mati (sapi, babi, domba, ayam, kelinci, kuda, kambing, dan mob hewan lain) nggak langsung drop daging, tapi meninggalkan bangkai (ragdoll yang bisa diangkat jadi blok/entity bangkai).
- Anatomi sederhana per hewan, dibuat data-driven (JSON di data/<modid>/anatomy/<entity>.json): bagian potongan, organ, tulang, kulit, berat tiap bagian.
- Tahap jagal, tiap tahap dengan alat dan animasi FPP + TPP sendiri:
  1. Gantung bangkai di blok kait / meja jagal.
  2. Keluarkan darah (ada ember darah sebagai item).
  3. Kuliti: dapat kulit mentah (diolah jadi leather), kualitas tergantung kerapian.
  4. Keluarkan jeroan: hati, jantung, usus, ginjal, lambung jadi item terpisah.
  5. Potong per bagian: contoh sapi -> has dalam, iga, sengkel, paha, brisket, buntut, tulang; babi -> perut, iga, paha; ayam -> dada, paha, sayap, ceker.
- Alat: pisau jagal, golok/cleaver, gergaji tulang, kait gantung. Alat tumpul bikin hasil lebih sedikit.
- Hasil bergantung cara mati: daging yang kena panah, ledakan, atau api jadi rusak/berkurang di bagian yang kena (pakai data luka dari sistem tubuh).
- Tiap potongan punya resep masak sendiri, nilai gizi beda, dan kesegaran (busuk pelan kalau nggak disimpan, opsi di config).
- Kompatibel dengan mod lain:
  - Mob dari mod lain bisa ditambah lewat file JSON anatomi tanpa ngoding.
  - Item potongan pakai tag (misal c:foods/raw_meat, c:raw_beef) supaya resep mod lain (Farmer's Delight dan sejenisnya) tetap jalan.
  - Ada API Java kecil buat mod lain daftar anatomi, alat, dan potongan.
  - Kalau ada mod jagal lain terpasang, kasih opsi config buat matikan fitur ini supaya nggak bentrok.
- Cuma berlaku buat hewan, bukan pemain atau villager.
- Animasi wajib: gantung bangkai, keluarkan darah, kuliti, ambil jeroan, potong tiap bagian, gergaji tulang, angkat dan bawa bangkai, plus animasi bangkai bereaksi (bergoyang saat dipotong, bagian hilang setelah diambil).

# Bab 14. Suara dan voice chat

### `L1-44` SIMULASI SUARA REALISTIS DAN VOICE CHAT (BUATAN SENDIRI)

- Sistem suara dibuat sendiri dari nol di Rust, berdasarkan cara kerja akustik yang sebenarnya, bukan menyalin kode mod lain (cek dan hormati lisensi Sound Physics Remastered atau mod sejenis, jangan ambil kodenya). Tujuannya menggantikan mod seperti itu, jadi kalau mod itu terpasang, kasih peringatan dan opsi pakai salah satu saja.
- Dua bagian:
  - Suara buat gameplay (server): seberapa jauh suara tembakan, teriakan, erangan, ledakan, dan suara pemain di voice chat terdengar oleh zombie, villager, dan dokter NPC. Perambatan sederhana per blok (tembok tebal meredam, pintu terbuka meneruskan, gua memantulkan). Selalu aktif, dibuat ringan, jalan di CPU server.
  - Suara buat telinga pemain (client), opsional di config:
    - Raytrace suara dari sumber ke pendengar dan ke blok sekitar: pantulan, gema (reverb dihitung dari ukuran dan bahan ruangan), peredaman kalau terhalang (occlusion), suara bocor lewat celah dan merambat di lorong, efek Doppler buat sumber bergerak, dan posisi surround/HRTF yang akurat.
    - Bahan blok punya sifat akustik sendiri (batu memantul, wol dan karpet meredam, kayu di tengah-tengah, air meredam dan mengubah warna suara). Blok dari mod lain diatur lewat JSON atau ditebak dari jenis materialnya.
    - Raytrace dijalankan di GPU lewat wgpu compute (pakai iGPU/dGPU sesuai bagian 6), dengan jalur CPU kalau GPU nggak ada. Hasilnya diolah jadi filter dan reverb di OpenAL bawaan Minecraft atau mixer audio di Rust.
- Voice chat dalam game:
  - Pemain bisa bicara lewat mikrofon, dengan push-to-talk atau deteksi suara, tombol mute, dan pengaturan volume per pemain.
  - Suaranya ikut sistem suara di atas: makin jauh makin pelan, terhalang tembok jadi teredam, bergema di gua, dan terdengar oleh zombie dan villager.
  - Kondisi tubuh mempengaruhi suara: napas tersengal, suara serak saat sekarat, nggak bisa bicara saat pingsan, arwah yang gentayangan cuma bisa didengar arwah lain atau sama sekali nggak (pilihan config).
  - Rekam mikrofon, encode dan decode Opus, dan kirim audio lewat jalur jaringan sendiri (UDP terpisah dari koneksi game, terenkripsi), semuanya di Rust. Server cuma meneruskan audio ke pemain dalam jangkauan.
  - Mikrofon cuma aktif kalau pemain menyalakan voice chat sendiri di pengaturan, nggak pernah aktif diam-diam. Ada indikator di HUD saat mikrofon menyala.
  - Kalau Simple Voice Chat atau mod voice lain terpasang, kasih opsi pakai itu saja dan mod ini cuma menambahkan efek suara dan efek kondisi tubuh lewat API-nya.
- CUDA dan NVIDIA:
  - GPU yang direkomendasikan buat mod ini adalah NVIDIA. Tulis ini di README dan halaman mod.
  - Kalau ada GPU NVIDIA, kerja compute kelas berat di GPU itu (raytrace suara, batch ragdoll, aliran darah, AI batch) pakai backend CUDA (fitur cargo terpisah, misal lewat crate cudarc), dan iGPU atau GPU lain tetap pakai wgpu. Pembagian dua GPU di bagian 6 tetap berlaku.
  - Kernel yang sama harus punya versi wgpu, supaya GPU AMD, Intel, iGPU, dan Mac tetap jalan. Hasil CUDA dan wgpu dites harus sama.
  - Pilih CUDA otomatis cuma kalau driver NVIDIA dan runtime-nya ada dan benchmark awal membuktikan lebih cepat dari wgpu di mesin itu. Kalau CUDA gagal dimuat, pindah ke wgpu tanpa crash.
  - CUDA cuma dipakai buat kerjaan kelas berat (raytrace suara penuh, batch ragdoll besar, simulasi aliran darah dan partikel massal, AI dan pathfinding batch). Kerjaan ringan dan menengah tetap di wgpu atau CPU Rust, karena biaya menyiapkan CUDA nggak sebanding.
  - Config: CUDA otomatis, paksa CUDA, matikan CUDA (pakai wgpu), plus daftar kerjaan berat mana saja yang boleh lewat CUDA dan ambang ukuran batch kapan sebuah kerjaan dianggap berat. Layar debug menampilkan backend yang dipakai per kerjaan.
  - Tanya aku dulu sebelum nambah crate CUDA.
- Config: suara mati, ringan (peredaman saja), penuh (raytrace, pantulan, gema), jumlah ray dan batas suara yang diproses sekaligus, voice chat on/off, kualitas audio voice chat, jangkauan bicara.
- Benchmark beban CPU/GPU tiap level, dan latensi voice chat, laporkan ke aku.
- Animasi wajib: mulut atau kepala bergerak saat bicara di voice chat, ikon bicara di atas kepala.

# Bab 15. Panduan, quest, preset, dan admin

### `L1-39` BUKU PANDUAN MEDIS (WAJIB)

- Buku "Panduan Medis" dalam game yang didapat saat pertama masuk dunia.
- Isinya terbuka bertahap sesuai pengalaman pemain: halaman luka saat pertama kali luka, halaman pendarahan saat pertama berdarah, halaman klinik saat pertama menemukan klinik, halaman infeksi saat pertama digigit zombie, dan seterusnya. Halaman yang belum terbuka tampil terkunci dengan petunjuk singkat.
- Tiap halaman menjelaskan gejala, cara menangani, alat dan obat yang dibutuhkan, dan resep racik obat yang relevan, dengan gambar dari VectorCraft dan PhotoCraft.
- Bisa dicari, punya daftar isi, dan bisa dibuka lewat tombol. Isi lewat file bahasa (id_id dan en_us).
- Pakai mod Patchouli kalau terpasang, kalau nggak, bikin tampilan buku sendiri.
- Animasi wajib: membuka dan membalik halaman buku.

### `L1-40` PRESET KESULITAN

- Mod ini dirancang realistis, jadi preset default adalah Realistis dan semua angka di prompt ini mengacu ke preset itu.
- Preset tambahan buat pemain lain atau buat ngetes: Santai (luka sembuh lebih cepat, pendarahan lebih lambat, infeksi lebih jarang, cacat hilang saat respawn) dan Hardcore (semua lebih keras, satu nyawa, cacat permanen).
- Preset cuma mengatur kumpulan setelan config sekaligus, setelan masing-masing tetap bisa diubah satu-satu.
- Di server, preset diatur admin dan berlaku buat semua pemain.

### `L1-41` PERINTAH ADMIN SERVER

- Command /bodysim dengan izin admin (permission level atau mod izin seperti LuckPerms kalau ada): sembuhkan pemain sebagian atau total, reset cacat, pasang atau lepas luka buat ngetes, lihat kondisi tubuh pemain lain, hidupkan arwah yang gentayangan, atur status BPJS dan tingkat kekayaan, mulai atau matikan event bencana dan gerombolan zombie, reload config dan JSON, bersihkan mayat dan ragdoll, dan lihat statistik performa mod.
- Semua command tercatat di log server.

### `L1-42` STATISTIK DAN ACHIEVEMENT MEDIS

- Statistik per pemain: jumlah patah tulang, liter darah hilang, operasi yang dijalani dan dilakukan, nyawa yang diselamatkan, kali gentayangan, kali dihidupkan, gigitan zombie yang selamat, anggota tubuh yang hilang dan diganti. Dilihat di menu statistik dan di buku rekam medis.
- Achievement atau advancement medis, misalnya: Operasi Sendiri Tanpa Bius, Selamat dari 3 Gigitan Zombie, Hidup Lagi di Tangan Dokter Desa, Potong Kaki Sendiri, Menyelamatkan 10 Nyawa, Ketahuan Bawa Diamond, Selamat dari Syok Anafilaksis, Paramedis Teladan.
- Ditulis lewat sistem advancement vanilla supaya muncul di layar achievement dan bisa diubah lewat datapack.

### L3: Jalur belajar dan quest

Selain tutorial, pemain belajar lewat jalur quest yang diberikan villager, supaya tahu cara melakukan tiap sistem sambil bermain. Quest tercatat di buku panduan dengan langkah, petunjuk, dan hadiah, bisa dilewati, dan tidak memaksa urutan bermain.
- `L3-7.180` **Jalur medis:** diberikan dokter klinik. Contoh langkah: memasang perban, menekan luka, memasang bidai, mengecek nadi dan napas, memiringkan korban pingsan, menyuntik, mencabut panah, menjahit luka kecil, membawa korban dengan tandu, lalu membantu operasi. Hadiahnya alat medis yang lebih baik dan izin bekerja di klinik.
- `L3-7.181` **Jalur bertarung:** diberikan pelatih di tempat latihan. Contoh langkah: tebas, tusuk, dan hantam ke boneka jerami, membuat kombo, menangkis, parry dan serangan balik, menghindar, melempar senjata, mencabut senjata yang menancap, dorong dengan perisai, mengunci lawan, dan mengasah senjata. Hadiahnya senjata latihan dan keahlian awal.
- `L3-7.182` **Jalur bertahan hidup:** diberikan penjaga atau pemburu. Contoh langkah: mengikuti jejak kaki dan tetesan darah, membersihkan sumur, mengubur mayat, mencari korban setelah serangan, dan bertahan di malam bulan purnama.
- `L3-7.183` **Jalur warga desa:** diberikan kepala desa. Contoh langkah: berkenalan dengan tetangga, menukar logam ke perak di balai desa, membantu tetangga, menyewa rumah, menjadi warga resmi, dan menghadiri acara desa.
- `L3-7.184` **Jalur penyelidikan:** diberikan dokter atau penjaga. Contoh langkah: memeriksa mayat, memperkirakan waktu kematian, mencocokkan luka dengan senjata, dan menemukan pelakunya.
- `L3-7.185` **Quest harian dari villager:** selain jalur utama, villager memberi quest kecil yang muncul dari keadaan desa (mengantar obat, mencari anak hilang, mengawal pedagang, menangkap pencuri), memakai sistem yang sudah ada sehingga tetap terasa alami.
- `L3-7.186` **Petunjuk bertahap:** kalau pemain terlihat kesulitan di satu langkah, petunjuk di buku panduan dan dari pemberi quest makin jelas, dan semua petunjuk bisa dimatikan di config.

# Bab 16. Cara kerja dari tiap prompt (teks asli)

### `A-11` CARA KERJA

- Urutan: (1) jembatan Java-Rust, (2) solver ragdoll, (3) anatomi dan damage berlapis, (4) fisiologi, mati pelan, cacat permanen, makan dan tidur, (5) luka, bekas luka, infeksi di skin, lubang luka dan proyektil menancap, gigitan dan infeksi zombie, racun, (6) item medis dan transplantasi, (7) gerak sesuai kondisi tubuh dan IK, (8) semua animasi TPP, (9) semua animasi FPP, kamera, suara, HUD, (10) gore, (11) fitur jagal hewan, (12) config dan optimasi.
- Tiap tahap harus bisa di-build dan dites di game. Jelaskan ke aku cara ngetesnya sebelum lanjut, termasuk command buat memicu kondisi tertentu (misal /bodysim amputate left_leg, /bodysim bleed artery_thigh_left, /bodysim embed arrow chest, /bodysim carcass cow).
- Ukur waktu tick sebelum dan sesudah tiap tahap, laporkan ke aku.
- Tes multiplayer di server dedicated lokal.
- Commit atas namaku saja, tanpa Co-Authored-By atau nama Claude.

### `L1-45` CARA KERJA

- Kerjakan berurutan per tahap di bawah. Tahap berikutnya baru mulai setelah tahap sebelumnya bisa di-build, dites di game, dan aku setujui. Kalau ada bagian yang lebih masuk akal dipindah ke tahap lain, usulkan dulu ke aku.
  - Tahap A, pondasi: bagian 1 sampai 7 (kesehatan pengganti HP dan jam tangan, keamanan native dan jenis tubuh, struktur kode Rust, hal teknis, optimasi memori, dua GPU dan CUDA, hardware acuan). Rapikan kode yang sudah ada ke struktur baru di tahap ini.
  - Tahap B, tubuh dan pertarungan: bagian 8 sampai 16 (hitbox, armor, AI mob di Rust, reaksi mob luka, animasi meninggal, penyebab kematian, cacat saat respawn, gentayangan, tampilan pakaian dan napas).
  - Tahap C, gerak dan alat pribadi: bagian 17 sampai 23 (tangan dominan, kursi roda, tas medis, tandu dan menyeret, bius, sengatan lebah, villager dan golem).
  - Tahap D, dunia medis: bagian 24 sampai 38 (dokter, klinik dan ambulans, alat periksa, riwayat pasien, resep, isolasi, spesialis, ruang mayat, mayat sebagai petunjuk, racik obat, tanaman obat, petani, paramedis, panggilan darurat, bencana massal).
  - Tahap E, panduan dan pengelolaan: bagian 39 sampai 42 (buku panduan, preset, perintah admin, statistik dan achievement). Buku panduan diisi bertahap sejak tahap B setiap ada sistem baru, dan dirapikan di tahap ini.
  - Tahap F, suara dan kompatibilitas: bagian 43 dan 44 (mod senjata api, simulasi suara dan voice chat).
- Tiap fitur di atas harus bisa di-build dan dites di game. Jelaskan cara ngetesnya sebelum lanjut, termasuk command baru (misal /bodysim hitbox show, /bodysim deathlog, /bodysim wound <mob> left_leg).
- Update docs/animations.md, dan di akhir laporkan animasi mana yang belum ada.

### L3: Cara kerja

Kerjakan bertahap, dan tiap tahap baru dimulai setelah tahap sebelumnya lolos tes dan disetujui:
1. **Animasi dasar:** bagian 1 (perbaikan animasi kaku), bagian 2 (animasi item medis), dan bagian 3 (efek luka dan darah). Ini yang paling dulu karena animasi saat ini masih terasa kaku.
2. **Optimasi dan multithreading:** bagian 6 dan aturan multithreading AI di bagian 5, supaya sistem berikutnya langsung dibangun di atas fondasi yang ringan.
3. **Ragdoll, gore, dan pertarungan:** bagian 7, mulai dari ragdoll dan luka, lalu pertarungan dan kontrolnya, lalu pertolongan di tempat dan medis tambahan, lalu animasi idle dan gerak, lalu tutorial dan jalur quest.
4. **Fitur kecil:** bagian 4.
5. **AI villager:** bagian 5, mulai dari arsitektur AI hidup, lalu rutinitas, penjaga, pemanah, benteng, ekonomi, dan siklus hidup.
6. **Desa:** bagian 8 dan 9, mulai dari bangunan dan pemerintahan desa serta mata uang perak, lalu kehidupan, sosial, dan perasaan, lalu kriminal, pertahanan, dan alam.
7. Bagian 10 (batas komputasi) berlaku di semua tahap.

Aturan umum:
- Kalau sebuah fitur di prompt ini sudah ada dari prompt sebelumnya (misalnya sinar X, riwayat pasien, alat periksa, dan tandu), perluas yang sudah ada, jangan membuat sistem kedua.
- Keyframe dasar dibuat di Blockbench lewat MCP-nya, tekstur lewat alat yang sudah terpasang, dan lapisan prosedural (spring, IK, goyah, variasi) di Rust.
- Semua animasi sinkron di FPP dan TPP lewat satu sumber pose, dan memakai aturan anti kaku di bagian 1.
- Tes tiap tahap:
  - Unit test di Rust untuk logika baru (hasil serangan, ketajaman, saldo perak, hubungan dan emosi, keputusan kepala desa, keputusan AI villager).
  - Tes dalam game: tiap animasi dari dekat dan dalam gerak lambat, satu hari penuh di desa dengan mode observasi, dan tes multiplayer dua pemain untuk pertarungan dan saldo.
  - Ukur FPS dan TPS di overlay performa pada laptop acuan.
- Setelah tiap tahap, laporkan apa yang sudah jadi, hasil tes dan performa, dan bagian yang masih terasa kaku atau belum masuk akal.

### L4: Cara kerja

- Kerjakan zombie dulu, lalu medis zombie, lalu gore 3D dan perombakan semua efek jadi 3D, lalu pengobatan per bagian tubuh, lalu mode bertarung otomatis, lalu kehidupan. Sebelum mulai gore 3D dan ragdoll, baca dulu repo acuan di bagian Acuan teknik: Limb by Limb. Tiap bagian baru dimulai setelah bagian sebelumnya lolos tes dan disetujui.
- Tes zombie: cengkeraman dan gigitan di FPP dan TPP, cengkeraman di multiplayer (server yang menentukan hasil), peluang sembuh dengan serum di tiap tahap infeksi, dan performa dengan banyak zombie di overlay performa.
- Setelah tiap bagian, laporkan apa yang sudah jadi, hasil tes, dan bagian yang masih terasa kaku.
