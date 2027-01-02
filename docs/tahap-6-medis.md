# Tahap 6: medis

Status: **bagian pertama item, layar tubuh, dan langkah interaktif (L4-134, L4-135, L4-139, sebagian L4-140 dan L4-147)**.

## Yang sudah jadi

Semua item di bawah bisa dipakai ke diri sendiri (klik kanan) atau ke pemain dan mob lain (klik kanan mereka). Efeknya baru terjadi kalau dikerjakan sampai selesai.

| Item | Guna | Resep (bebas bentuk) |
|---|---|---|
| Torniket | Menghentikan pendarahan lengan atau kaki, termasuk arteri. Lebih dari 5 menit otot mulai rusak. Pakai lagi untuk melepas | Kulit, benang, tongkat |
| Bidai | Tulang patah menyambung lurus dan lebih cepat, pincang berkurang | 2 tongkat, benang |
| Gips | Seperti bidai tetapi lebih baik: tulang menyambung 3 kali lebih cepat (bidai 2 kali) dan sakitnya separuh; anggota itu agak kaku. Boleh dipasang menimpa bidai (bidainya kembali). Pukulan atau jatuh keras (4 dari 20 darah ke atas) meretakkannya, lalu dia sama dengan bidai; sekali lagi, lepas. Lepas sendiri saat tulang sembuh | 2 tepung tulang, kertas, benang |
| Salep luka bakar | Hanya untuk luka bakar: sembuh sekitar 2 kali lebih cepat dan tidak sesakit itu. Habis sekitar 10 menit; tidak bisa dioles lagi selama masih lebih dari separuh | Sarang lebah, buah beri manis, botol kaca (jadi 2) |
| Kotak P3K | Sekaligus di satu bagian yang terbuka atau berdarah: antiseptik, perban baru (perban lama diganti), dan sepertiga dosis pereda nyeri. Sekitar 11 detik; kalau diputus tidak terpakai. Empat kali pakai. Tidak menghentikan arteri dan tidak menolong tulang. Di layar tubuh cukup oles antiseptiknya | Antiseptik, 2 perban, kulit |
| Antiseptik | Menghilangkan infeksi ringan, mengurangi yang sudah berat | Botol kaca, gula, arang |
| Kit jahit | Menutup sayatan dalam | Butir besi, benang, kertas |
| Bius lokal | Satu bagian tubuh mati rasa sekitar 5 menit: sakitnya turun 90%, tindakan di situ hampir tidak terasa dan pasien tidak meronta. Tidak bisa disuntik lagi selama masih lebih dari separuh. Ketuk memilih bagian yang paling sakit | Butir besi, botol kaca, tebu |
| Masker bius | Ditahan di wajah 6 detik: tertidur dalam beberapa detik, bangun sesudah 3-4 menit, lalu pusing dan goyah sekitar 30 detik. Sekali pakai | Kulit, botol kaca, batang besi, mata laba-laba fermentasi |
| Medkit bedah | Memperbaiki organ dan arteri yang rusak di satu bagian dan meluruskan tulang bengkok. 3 kali pakai, sekitar 20 detik | 2 batang besi, gunting, benang, kulit |
| Gergaji tulang | Mengamputasi lengan atau kaki. 32 kali pakai, sekitar 15 detik (mayat 8 detik) | Berbentuk: 3 batang besi; 2 butir besi, 1 tongkat |
| Pinset (L4-141) | Mencabut ujung panah patah dan sengat dengan halus. 64 kali pakai | Berbentuk: 4 butir besi, 1 batang besi |
| Meja operasi (blok) | Tempat berbaring; operasi di atasnya lebih berhasil | Berbentuk: 3 wol putih, 3 batang besi, 2 batang besi untuk kaki |

Untuk antibiotik, pakai serum luka yang sudah ada.

## Layar tubuh (L4-130 sampai 133, 138, 139, 145, sebagian 140)

- **Ketuk** klik kanan: seperti dulu. Saat mengobati orang lain dan crosshair menunjuk bagian yang memang butuh item itu (atau tempat suntik yang cocok), bagian itu yang dipakai; selain itu yang paling butuh. **Tahan** sekitar 0,3 detik: layar tubuh.
- Model di layar adalah makhluk aslinya, digambar lewat render yang sama dengan di dunia: kulit, luka, darah, perban, panah, armor. Yang pingsan atau lemas ditampilkan **berdiri dengan pose netral**, bukan pose ragdollnya. Posisi kursor dicocokkan dengan bagian model di 3D.
- Bagian yang tidak cocok untuk item digelapkan: torniket, bidai, dan gips hanya lengan dan kaki, salep hanya luka bakar, jahit hanya sayatan terbuka tanpa benda menancap, antiseptik hanya luka terbuka atau infeksi, suntik dan infus di tempatnya, tang hanya yang ada panahnya. Perban boleh di mana saja. Aturannya satu (`Actions.fits`), dipakai layar dan server.
- Yang tampil hanya yang bisa dilihat atau dirasakan. "Patah" dan "infeksi" baru muncul setelah stetoskop: untuk diri sendiri dari pemeriksaan terakhir, untuk orang lain dari pemeriksaan yang kamu selesaikan (diingat sampai keluar dari dunia).
- Tang: tiap panah satu pilihan. Belum ada gerak tarik dengan mouse.
- Layar tertutup sendiri kalau kamu pingsan, mati, atau kehilangan dua hati atau lebih sejak dibuka, pasien mati atau lebih dari 3,5 blok, atau item lepas dari tangan.
- Klien hanya mengirim tangan, sasaran, bagian, dan nomor panah; server memeriksa jarak, garis pandang, item, bagian, dan kesibukan.

## Langkah interaktif (L4-134, L4-135, L4-139, L4-140)

Setelah bagian dipilih di layar tubuh, layar mendekat ke bagian itu dan ada langkah beberapa detik; permainan tetap jalan. Gerak kerja di dunia (dilihat semua orang) berlangsung selama langkah, berputar di tengah gerakannya, lalu diselesaikan. **Ketuk** tidak berubah dan nilainya sama dengan hasil sedang (0,6). Hasil 0,6 ke atas tidak pernah merugikan.

| Langkah | Kalau jelek | Kalau bagus |
|---|---|---|
| Perban (5 putaran; tarikan dari jari-jari putaran) | sedikit lapisan atau longgar: darah tetap merembes. Terlalu kencang di lengan atau kaki: ujung di bawahnya kebiruan, otot rusak pelan (mentok 60%), sampai perban diganti | sama dengan ketuk |
| Torniket (roda) | kurang kencang: darah dan arteri tetap bocor sebagian | sama dengan ketuk; lamanya tetap dihitung |
| Jahit (5 titik) | bekas luka lebih besar; jahitan lemah terbuka kalau dipakai lari atau bekerja keras sebelum luka menutup | bekas luka lebih kecil |
| Suntik / infus | agak meleset: memar. Meleset jauh: memar, obat tidak masuk, item tidak terpakai | sama dengan ketuk |
| Bidai (luruskan dulu) | tulang patah menyambung bengkok | sama dengan ketuk |
| Gips (luruskan dulu) | tulang patah menyambung bengkok | sama dengan ketuk |
| Antiseptik, salep (gosok) | sebagian tertutup: efek sebagian | sama dengan ketuk |
| Tang (tarik) | cepat atau miring: lebih sobek, lebih berdarah, lebih sakit | sedikit lebih ringan |

- **Mode sederhana** (`simpleSteps`, klien, bawaan mati): cukup tahan tombol, hasil sedang.
- **Goyang kursor:** dari nyeri, darah hilang, kurang tidur atau adrenalin habis, terhuyung, dan tangan pengganti yang belum terlatih (`vital.skill`); diri sendiri 1,3 kali. Belum ada nilai keahlian medis di mod, jadi tidak ada bantuan bidik dokter.
- **Punggung sendiri** tidak bisa diperban: dada dan perut digelapkan saat dilihat dari belakang atau kalau semua lukanya di punggung (ketuk juga ditolak).
- **Server yang memutuskan** (`Actions.step`): klien hanya mengirim mutu (0-1), tarikan perban, sasaran, dan bagian. Harus ada tindakan yang sedang menunggu langkah, pada sasaran dan bagian itu; NaN ditolak; nilai dijepit 0-1; dikirim sebelum 0,75 detik paling tinggi dinilai sedang; tidak dikirim 30 detik: batal. Selesainya tidak pernah lebih cepat daripada ketuk. Terpukul, bergerak, atau Esc: batal, item utuh.
- Nilai baru per bagian tubuh (`tight`, `slack`, `seam`) ikut tersimpan dan tersinkron; save lama terbaca (nol). Angkanya di `native/physiology/src/tuning.rs`.
- Kodenya: `Steps.java` (langkah dan gambarnya), `BodyScreen.java`, `Actions.java`.

## Bius dan operasi

- **Dosis masker** dihitung di Rust dari lamanya ditahan (tanda di batang = satu dosis, ketuk juga), berat tubuh (kira-kira, dari ukurannya) dan darah yang hilang. Kurang: tidur sebentar atau cuma pusing. Lebih: napas melambat (di atas 1,1) dan berhenti (2,0). Hewan kecil mati kalau diberi dosis penuh. Server membatasi mutu dengan lamanya kerja yang benar-benar berjalan.
- Saat tidur tidak merasa sakit. Bangun juga di tengah operasi. Pemain lain yang sadar bisa lolos: menjauh, memukul, atau terluka membatalkan.
- Mob dari daging juga tertidur dan terkulai seperti orang pingsan; mayat hidup dan yang bukan daging tidak bisa dibius.
- **Operasi** hanya bisa dipilih di layar tubuh kalau organ rusak (diketahui sesudah stetoskop) atau tulang bengkok. Sekitar 4 detik sesudah mulai, tubuh dibelah: berdarah, dan kalau sadar serta tidak dibius sakit sekali dan bisa pingsan. Bergerak, terpukul, atau Esc: sayatan tetap terbuka, organ tidak diperbaiki, satu pemakaian hilang.
- **Langkahnya tiga:** tarik pisau menyusuri garis, cari titik rusak lalu tahan diam, jahit 5 titik.
- **Hasil** (`native/physiology/src/surgery.rs`): berhasil; cacat (separuh diperbaiki, bekas lebih besar); infeksi; gagal (berdarah lagi, tidak diperbaiki). Dipengaruhi mutu tangan, tidur/mati rasa/sadar, ke diri sendiri, terang tempatnya, antiseptik, nyeri, dan darah. Berbaring di meja operasi menaikkan peluangnya.
- Otak, mata, telinga, dan tulang belakang hanya pulih paling banyak separuh dari yang menetap.

## Bentuk dan gerak torniket, bidai, gips, antiseptik, salep, kit jahit

- Di badan (dunia, ragdoll, mayat, gambar inventori, layar tubuh): torniket berupa pita ketat dengan tongkat pemutar dan penjepit; bidai berupa dua bilah kayu dengan tiga ikatan; jahitan berupa benang gelap melintang di sayatan; antiseptik berupa noda iodin yang pudar sekitar 90 detik; gips berupa selubung putih (garis gelap kalau retak, torniket tetap terlihat); salep berupa kilap pucat di luka bakar, hanya dilukis di kulit pemain (makhluk lain belum). Kodenya `Wear.java`, lewat `Wounds3d` seperti perban.
- Dengan "deepWounds" mati, semuanya hanya dilukis di kulit pemain (makhluk lain tidak, sama seperti perban).
- Jahitan disimpan sebagai tanda pada luka (bit `SEWN` di `Marks`), ikut tersimpan dan tersinkron, dan hilang saat sayatan tertutup. Save lama tetap terbaca.
- Semua item punya model 3D dan tekstur sendiri (`art-source/firstaid.py`). Geraknya di `native/motion/src/work.rs`; gips memakai gerak bidai, salep gerak antiseptik, kotak P3K gerak perban, dan melepas torniket punya gerak sendiri.
- Villager sekarang juga menampilkan luka dan perban.

## Meja operasi, gergaji tulang, pinset

- **Meja operasi** (`OperatingTable.java`): dua blok seperti tempat tidur, tinggi 13/16 blok. Klik kanan dengan tangan kosong untuk berbaring (kepala di ujung kepala); bangun dengan tombol berbaring atau lompat. Tubuh yang digendong diletakkan dengan klik kanan meja atau tombol meletakkan sambil melihatnya. Pasien yang dibius tetap di meja saat tertidur dan bangun. Satu orang per meja. Dihancurkan dengan beliung.
- **Gergaji tulang:** hanya lengan dan kaki. Pada yang hidup harus dipilih di layar tubuh (ketuk tidak pernah memotong), hanya tubuh daging; pada diri sendiri bukan lengan yang memegang gergaji. Langkahnya gesek maju mundur (8 gesekan): nilai dari tetap di garis dan irama. Hasil jelek: puntung lebih kasar dan berdarah lebih banyak. Darah di puntung deras kecuali ada torniket di atasnya. Sakit dan syok kalau sadar dan tidak mati rasa. Anggota lepas saat gergaji tembus (70% dari lama kerja), dipegang tangan yang menahan, lalu diletakkan di samping pasien (82%). Diputus di tengah (sesudah 3 detik, sebelum tembus): sayatan dalam dan tulang cedera tertinggal, tidak ada potongan. Diputus sesudah tembus: potongan langsung diletakkan. Langkah dengan mouse berhenti dulu di tengah gergaji, lalu lanjut dari situ. Urutan geraknya di `docs/animations.md`. Infeksi zombi hilang kalau belum menjalar melewati tempat potong.
- **Mayat** (termasuk mayat hidup yang sudah mati): ketuk memotong anggota yang dibidik; hasilnya item potongan tubuh seumur mayatnya.
- **Pinset:** hanya ujung panah patah dan sengat, tidak bisa panah utuh. Langkahnya: jepit ujung kecil yang samar di luka (ikut berdenyut), tarik pelan searah garis; tergelincir menambah sakit dan darah. 1,5 kali lebih lama dari tang, sobeknya paling sedikit. Ledakan di mod ini tidak meninggalkan serpihan, jadi tidak ada serpihan untuk dicabut.

## Pasien meronta, sendi lepas, nadi, riwayat, tanda, sorotan (L4-133, L4-137, L4-142 sampai L4-144, L4-146)

- **Meronta:** hanya mob dari daging yang sadar dan bukan musuh; pemain, mayat, mayat hidup, dan yang pingsan tidak pernah. Saat langkah berlangsung, mulai detik ke-1 lalu tiap 1,25 detik: peluang = (nyeri + 0,4 kalau baru dipukul - 0,2 kalau baru diobati dengan baik - 0,5) x 2. Tiga kali: tindakan batal, item utuh. Pereda nyeri, menunggu, dan bekerja dengan baik menurunkannya.
- **Sendi lepas:** bahu, siku, lutut (atau satu jari di lengan bawah) bisa lepas kena pukulan tumpul atau jatuh yang keras (di atas 4 dari 20 darah, 6% per poin, paling tinggi 35%; tulang patah tidak lepas). Sakit, anggota lemah, tampak bengkok. Dikembalikan dengan tangan kosong di layar tubuh; salah arah menambah sakit dan merusak tulang. Sesudahnya "longgar" sekitar satu jam, separuhnya dengan bidai; dipakai keras tanpa bidai tidak membaik. Angka di `native/physiology/src/tuning.rs`.
- **Nadi:** leher, pergelangan, selangkangan. Hanya kata (cepat, lambat, teratur, lemah, tidak beraturan, tidak teraba) dan denyut kecil selama 8 detik. Pergelangan di bawah torniket tidak teraba; di bawah perban terlalu ketat atau torniket longgar lemah.
- **Riwayat:** tindakan, nadi, tanda, dan guling masuk `Journal` (siapa, apa, di mana, bagaimana), tampil saat diperiksa dengan stetoskop dan di layar kematian. Seperti sebelumnya, riwayat tidak disimpan ke dunia dan dilupakan setelah 10 menit.
- **Tanda:** satu per bagian, paling banyak 8 per tubuh, catatan 48 huruf, dibersihkan dan diperiksa server, disimpan, terlihat semua orang.
- **Sorotan:** bagian di bawah bidikan menyala samar kalau item di tangan bisa mengobatinya; matikan di `regionHighlight`. Pada ragdoll hanya di dunia sendiri. Sorotannya tembus pandang dari depan maupun belakang model.

## Sengatan lebah dan alergi (L1-22)

- Lebah tidak menusuk seperti pisau: sengatnya tertinggal di bagian tubuh acak, dengan memar kecil (bengkak, merah, nyeri) dan sentakan. Sengat dicabut seperti panah (tombol cabut, tangan kosong, tang, layar tubuh), tidak bisa patah, tidak berdarah, tidak jadi item.
- **Racun** (hanya pemain; pengganti efek racun lebah, jadi tidak dihitung dua kali): satu sengatan tidak berbahaya, belasan sekaligus bisa sesak dan pingsan. Sengat yang dibiarkan masih memompa racun 1-2 menit, jadi cepat dicabut lebih baik. Sengatan di kepala atau leher membuat napas berat beberapa menit.
- **Alergi:** 5% pemain (`beeAllergyPercent` di config server, 0 mematikan), tetap untuk tiap pemain di tiap world. Separuhnya ringan (sesak lalu reda sendiri), separuhnya parah: napas menutup dan tekanan darah turun, pingsan sekitar 1,5 menit, mati kalau tidak disuntik epinefrin. Epinefrin menghentikannya; sengatan baru memulainya lagi. Reaksinya tercatat di riwayat pasien.
- Angkanya di `native/physiology/src/tuning.rs`; kodenya `Stings.java`. Belum pernah dicoba dengan lebah sungguhan di permainan, dan sengat di badan belum difoto.

## Transplantasi anggota tubuh

- **Donor:** satu lengan atau satu kaki (dari bahu/pinggul atau lebih ke ujung) milik pemain (mayatnya), zombie, husk, atau drowned. Mutunya turun karena lama mati (segar sampai 5 menit, tidak berguna setelah 20 menit; lebih cepat di tempat panas), tulang patah, luka tusuk/sayat/bakar, ujung hancur, infeksi, busuk, dan asal mayat hidup. Keterangan item menulisnya dengan kata.
- **Persiapan:** alat sterilisasi (satu kali pakai, anggota di tangan lain), autoclave (air + panas di bawahnya, 20 detik; satu anggota atau empat alat), pendingin medis (6 anggota dan kantong darah; es atau salju menahan pembusukan). Isinya tersimpan dan jatuh kalau bloknya dihancurkan.
- **Operasi:** anggota di satu tangan, medkit bedah (atau pedang/gunting dan benang) di tangan lain, pilih puntung di layar tubuh. Langkahnya: bersihkan, sambung tulang, sambung pembuluh dan otot, jahit. Sisi harus sama dan donor tidak boleh terlalu pendek.
- **Hasil:** berhasil, berhasil tetapi lemah menetap, berhasil tetapi infeksi, atau gagal (anggota terbuang, puntung berdarah). Meja operasi, bius, cahaya, antiseptik, steril, mutu donor, darah pasien, dan mutu langkah semuanya mengubah peluang. Angkanya di `native/physiology/src/transplant.rs` dan `tuning.rs`.
- **Sesudahnya:** anggota baru lemah kira-kira dua hari (lebih cepat kalau istirahat dan kenyang). Anggota orang lain ditolak pelan-pelan (nyeri, demam, lalu jaringannya mati) kecuali minum obat imunosupresan (satu dosis sehari, infeksi jadi lebih mudah). Anggota sendiri tidak pernah ditolak. Anggota zombie yang tidak steril bisa membawa infeksinya.
- **Tampilan:** kulit donor dengan jahitan di sambungan. Bertahan setelah respawn seperti cacat lain; kalau dipotong lagi, potongannya masih tampak milik donor.

## Prostetik

- Empat barang: kaki pasak kayu, kaki besi bersendi, lengan pengait, tangan besi. Dipasang (sekitar 5 detik) di puntung yang sudah sembuh: tidak terbuka, tidak berdarah, tanpa torniket. Dilepas dengan tangan kosong di layar tubuh, atau dengan barang yang sama. Anggota yang masih ada tidak bisa dipasangi; transplantasi harus melepasnya dulu.
- **Kaki:** berjalan pincang, bukan melompat satu kaki atau merangkak. Kecepatan sesudah terbiasa: kayu 65%, besi 85% (dua-duanya prostetik sedikit lebih lambat). Lompat lebih rendah. Kayu tidak bisa lari.
- **Lengan:** bisa memegang, memasang, dan kerja dua tangan lagi, lebih lemah dan lambat (kayu 50%, besi 75%), dan lebih goyang saat menjahit.
- Pemakai baru mulai dari 60% dan terbiasa setelah dipakai bergerak sekitar satu hari Minecraft.
- Tidak bisa luka atau sakit; pukulan hanya berbunyi. Pukulan sangat keras bisa mematahkan yang kayu atau melepas yang besi. Kalau sisa anggotanya terpotong, prostetiknya jatuh sebagai barang. Ikut dibawa setelah respawn seperti cacat lain.

## Kursi roda

- Kayu (60% kecepatan jalan) dan besi (90%). Klik kanan barang di lantai untuk meletakkan, klik kanan kursi untuk duduk, Shift untuk turun. Beberapa pukulan, atau Shift sambil memukul, membongkarnya jadi barang.
- W/S maju dan mundur, **A/D berbelok**. Perlu paling sedikit satu lengan; dua lebih cepat; lengan prostetik dihitung sebagian. Yang pingsan tidak bisa menjalankan.
- Naik slab dan tangga, tidak pernah satu blok penuh. Menggelinding sendiri di turunan kecil. Jatuh lebih dari sekitar satu blok, atau pukulan keras, membuatnya terbalik dan penumpang terlempar (klik kanan untuk menegakkan).
- Orang lain bisa mendorong: klik kanan dari belakang dengan tangan kosong, klik lagi untuk melepas. Pendorong berjalan lebih pelan, hanya satu orang.
- Tubuh yang sedang dibawa bisa didudukkan (tombol bawa atau klik kanan sambil melihat kursinya). Shift-klik kanan menurunkan penumpang yang pingsan.
- Villager bisa naik sendiri seperti ke perahu kalau kursinya kosong; bentuk duduk villager mengikuti bawaan Minecraft.

## Tandu

- Resep: 4 tongkat dan 2 wol (baris `tongkat, wol, tongkat` dua kali). Klik kanan lantai untuk meletakkan; jongkok sambil memukul melipatnya jadi barang, hanya kalau kosong dan tidak dipegang.
- **Membaringkan:** tubuh yang digendong diletakkan dengan klik kanan tandu atau tombol meletakkan. Pemain sadar berbaring dengan klik kanan dari samping dengan tangan kosong, bangun dengan Shift. Pengobatan tetap bisa; tandu bukan meja operasi.
- **Mengangkat:** klik kanan dengan tangan kosong di ujung depan atau belakang, klik lagi untuk melepas. Dua orang: tandu setinggi pinggang, keduanya berjalan 75%, lebih dari sekitar 3,4 blok yang menyimpang melepas. Sendirian: diseret, 40%. Pukulan 4 dari 20 darah ke atas membuat pegangan lepas.
- Saat diangkat tandu tidak menabrak blok. Tubuh tanpa ragdoll (hewan) hanya dipindahkan, tidak dipegang.

## Tas medis

- Kain (9 tempat), kulit (18), paramedis (27). Hanya barang medis (tag `realhumancraft:medical`); tas tidak bisa masuk tas.
- Klik kanan: membuka. Jongkok + klik kanan: digendong di punggung (yang lama kembali ke tangan). Di inventori ada slot tas di atas slot jam. Terlihat di punggung pemain, ragdoll, dan mayat; jatuh saat mati kecuali `keepInventory`.
- **Tombol G** (paling akhir): tas digendong, tangan utama kosong, melihat makhluk terluka atau diri sendiri terluka. Klik **kanan** barang di layar tas: masuk ke tangan. Setelah tindakan selesai sisanya kembali ke tas. Obat yang tidak memakai tindakan (tes darah, sterilisator) tetap di tangan.

## Menemani

- Jongkok + klik kanan tangan kosong sudah dipakai untuk memeriksa, jadi "Genggam tangannya" adalah tombol di layar tubuh, untuk pemain atau villager yang pingsan atau terluka berat dan masih bernapas.
- Kamu berlutut selama diam. Perdarahan dan kerusakan otak karena kurang udara dikali 0,85 (`COMPANY_STEADIES`). Tidak menyembuhkan. Berjalan, memegang barang, terpukul, atau menjauh menghentikannya.

## Gerak lebah

- Lebah marah dalam 2 blok dari mata: mengibas. Sekitar 3 menit sesudah disengat: menggaruk. Paling sering tiap 6-10 detik, tidak saat tangan sibuk. Hanya tampilan.

## Melihat tangan sendiri saat bekerja

- Pasien di meja operasi atau tandu yang sedang diangkat dikerjakan sambil berdiri, bukan berlutut.
- Mengobati paha atau betis sendiri: kepala naik dan mundur sedikit; mati kalau efek kamera (damage tilt) dimatikan.

## Tambahan 2 Januari 2027 (sisa tahap 6)

- **Keahlian medis (L4-135):** setiap tindakan yang dikerjakan dengan tangan (bukan ketuk) menambah keahlian (`vital.medic`), lebih banyak kalau hasilnya bagus. Dari nol sampai paling ahli butuh sekitar 150 tindakan. Orang yang paling ahli gemetarnya tinggal kurang dari separuh. Keahlian tetap ada sesudah respawn.
- **Dingin membuat gemetar:** tangan gemetar lebih kuat kalau membeku di salju bubuk, atau berada di bioma bersalju pada malam hari jauh dari api.
- **Auto-injector epinefrin:** satu dosis penuh adrenalin dalam setengah detik ke paha, tanpa langkah dan tanpa keahlian. Resepnya pena epinefrin, butir besi, dan redstone.
- **Krim anti gatal:** menghentikan gatal sengatan, mengurangi sedikit nyeri, dan mengurangi bengkak. Resepnya botol kaca, rumput laut, gula, dan susu (jadi 2).
- **Anggota zombie hasil transplantasi:** bonusnya tidak terasa sakit karena mati rasa terus. Kutukannya membusuk pelan (sekitar sepertiga dalam sehari Minecraft) kecuali ditahan dengan serum zombie. Bersama risiko infeksi yang sudah ada, ini jadi bonus dan kutukan anggota zombie.
- **Sepsis (2503, dipilih pemilik mod 2 Januari 2027), dihitung Rust:**
  - Luka dengan infeksi di atas 50% yang dibiarkan membuat kuman masuk darah. Paling parah, dalam 20 menit darahnya sudah penuh kuman.
  - Tandanya demam tinggi dan lemas.
  - Organ gagal satu per satu: penyaring darah (hati dan ginjal) di 35%, paru di 55%, jantung di 75%, dan otak di 90%.
  - Kematian karena organ yang rusak sepsis dicatat sebagai infeksi yang menyebar ke darah.
  - Antibiotik menurunkannya dengan cepat. Kalau lukanya sudah bersih, sepsis turun pelan sendiri.
  - Tes darah sekarang juga menunjukkan sepsis.
  - Tesnya di Rust: `an_infection_left_alone_goes_into_the_blood_and_takes_the_organs_one_by_one`.
- **Penyangga leher (L3-7.141):**
  - Dipasang dengan klik kanan ke orang lain atau ke diri sendiri, dan dilepas dengan cara yang sama (barangnya kembali). Bentuknya kerah putih dengan tali biru di antara dagu dan bahu.
  - Memanggul atau menyeret orang yang lehernya patah (tulang leher 30% ke atas) tanpa penyangga merusak saraf leher setiap detik, lebih parah kalau dipanggul, dan menambah sakit. Dengan penyangga tidak terjadi apa-apa.
  - Resepnya kulit, wol, kulit di atas, dan benang di bawah. Memindahkan dengan dua orang sudah bisa lewat tandu.
- **Anjuran membiarkan yang menancap dalam (L4-140):** benda yang tertancap lebih dalam dari separuh tidak langsung dicabut. Pesan menjelaskan bahwa lukanya akan berdarah hebat, dan cabut lagi dalam 5 detik kalau tetap mau. Pisau, kapak, dan pedang yang menancap di badan sudah ada sejak tahap 7 (`Wedged`).

## Belum ada

- Profesi dokter (tahap 9), ketelitian 28 titik potong (yang dipakai bagian tubuh yang sudah ada).
- Langkah belum pernah dimainkan dengan tetikus sungguhan; angka kesulitannya perkiraan.
- Serpihan atau peluru yang tertinggal di badan (belum ada yang menimbulkannya).
- Serpihan dan peluru yang menancap menunggu senjata api (tahap 12).
- Membidik badan sendiri di dunia (L4-133 bagian diri): dari mata sendiri hanya garis tengah badan yang bisa dibidik, jadi untuk diri sendiri ketuk tetap otomatis; pakai layar tubuh.
- Tes dua klien multiplayer (L4-147).
- Tandu dan tas medis belum dicoba dua pemain atau dengan tombol sungguhan. Tes server untuk tandu kadang gagal karena entitas tidak diperbarui di posisi uji acak (tes kursi roda lama juga begitu).
- Prostetik dan kursi roda belum dicoba dua pemain atau dengan tombol sungguhan (mendorong, berbelok, turunan, anak tangga). Gerak mengikat, ragdoll, mayat, dan layar tubuh dengan prostetik belum difoto. Lengan terlipat villager tidak digambari prostetik.
- Transplantasi: belum dicoba dengan tetikus sungguhan atau dua pemain. Kulit donor hanya digambar di tubuh pemain dan mayatnya (pasien mob tidak berubah warna). Lengan penduduk desa dan kerangka belum bisa jadi donor (menunggu model villager lengkap dan tahap 9). Kaki sendiri tidak tampak dari sudut pandang orang pertama saat diam, jadi belum difoto di sana.
- Bius dan operasi belum dicoba dengan tetikus sungguhan atau dua pemain; layar pasien yang menggelap dan bangun buram belum difoto.
- Lilitan, bilah, dan jahitan di mayat serta ragdoll memakai jalur gambar yang sama, tetapi belum difoto. Lengan ramping juga belum dilihat.

## Cara mencoba

| Coba | Yang harus terjadi |
|---|---|
| `/bodysim bleed left_thigh`, pakai torniket | Darah berhenti |
| Pakai torniket lagi | Dilepas, itemnya kembali |
| Jatuh sampai tulang patah, pakai bidai | Tulang tidak bengkok |
| Pakai gips, lalu kena pukulan keras dua kali | Retak, lalu lepas |
| Kena api, pakai salep | Luka bakar cepat sembuh |
| Klik kanan pemain atau mob luka dengan item | Kamu mengobatinya |
| Klik kanan meja operasi dengan tangan kosong | Kamu berbaring; lompat untuk bangun |
| Gendong tubuh pingsan, klik kanan meja | Dia terbaring lurus di meja |
| Potong lengan bawah, pegang lengan zombie di satu tangan dan medkit bedah di tangan lain, pilih puntung di layar tubuh | Setelah empat langkah lengan hijau tersambung dengan jahitan |
| `/bodysim hit left_forearm bite 6`, gergaji di layar tubuh pada lengan atas | Lengan putus, pasang torniket agar tidak banyak berdarah |
| Letakkan tandu, gendong tubuh pingsan, klik tandu; dua orang klik ujungnya | Tubuh ikut terangkat |
| Jongkok + klik kanan tas, lalu G sambil terluka | Tas terbuka; klik kanan perban, pakai, sisanya kembali ke tas |
| `/bodysim embed arrow chest`, patahkan (jongkok + cabut), pakai pinset | Ujungnya tercabut |
