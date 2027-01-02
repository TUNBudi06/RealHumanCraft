# Tahap 8: AI villager

Rancangannya di `rancangan-tahap-8.md`. Irisan 1 dikerjakan sepotong-sepotong.

## Irisan 1, potongan 1: identitas (2 Januari 2027)

- Tiap villager punya nama, umur, tujuh sifat (pemberani, baik hati, rajin, ramah, ingin tahu, tenang, jujur, masing-masing 0 sampai 100), dan satu kesukaan.
- Ditarik sekali oleh Rust (`native/mind/src/folk.rs`, `mindFolk`) dari angka yang sama dengan wajahnya, jadi villager di dunia lama langsung mendapat identitas yang sama setiap kali, dan yang jadi zombie lalu disembuhkan tetap orang yang sama. Laki-laki atau perempuan ikut wajahnya.
- Kebanyakan sifat ada di tengah (rata-rata tiga tarikan). Umur dewasa 18 sampai 80, yang tua lebih sedikit. Anak 4 sampai 12 tahun, dan jadi 18 saat dewasa.
- Nama (campur Indonesia dan internasional, 40 laki-laki dan 40 perempuan) dan kesukaan ada di `data/realhumancraft/folk/people.json`. Sekarang dibaca dari dalam mod, belum lewat datapack.
- Disimpan sebagai attachment `realhumancraft:identity`, ikut mati dan pindah bentuk.
- `/bodysim folk` menunjukkan siapa villager terdekat dalam 8 blok.
- Tes: unit Rust `the_same_number_is_the_same_person_and_people_differ`, GameTest `aVillagerIsSomeoneAndStaysThem`.

## Irisan 1, potongan 2: kebutuhan (2 Januari 2027)

- Tujuh kebutuhan, 0 (baik) sampai 1 (mendesak): lapar, haus, capek, kotor, kesepian, takut, sakit. Dihitung Rust (`needs` di `folk.rs`, `mindNeeds`) tiap detik dari apa yang sedang dikerjakan: bekerja lebih cepat lapar, capek, dan kotor; tidur memulihkan capek dan memperlambat lapar; hujan atau air menghapus haus dan kotor; ada villager lain dalam 4 blok menghapus kesepian; bahaya (panik) membuat takut, yang reda dalam beberapa jam game. Sakit diambil langsung dari tubuh (nyeri, darah hilang, demam).
- Villager yang lapar dan punya makanan di sakunya memakan satu (roti, wortel, kentang, bit dari pekerjaan vanilla).
- Disimpan sebagai attachment `realhumancraft:needs`. `/bodysim folk` menunjukkannya.
- Tes: unit Rust `a_day_makes_them_hungry_and_tired_and_a_night_rests_them`, dan GameTest `aVillagerIsSomeoneAndStaysThem` sekarang juga memeriksa hari kerja, makan roti, dan tidur.

## Irisan 1, potongan 3: nama di atas kepala setelah kenal (2 Januari 2027)

- Mengklik kanan villager (berdagang atau tidak) membuatmu kenal dengannya. Sejak itu namanya muncul di atas kepalanya kalau kamu dalam 8 blok, juga sesudah keluar-masuk dunia.
- Siapa yang kenal disimpan di villager (attachment `realhumancraft:known_by`, paling banyak 64 pemain; yang paling lama kenal dilupakan duluan). Nama hanya dikirim ke pemain yang kenal.
- Nama dari name tag tetap menang.
- Tes: GameTest `aVillagerIsSomeoneAndStaysThem` memeriksa pemain jadi kenal sesudah bicara.

## Irisan 1, potongan 4: pilihan kegiatan (2 Januari 2027)

- Rust (`choose` di `folk.rs`, `mindChoose`) menilai tujuh pilihan tiap detik: tidur, makan atau minum, bekerja, berkumpul, duduk istirahat, mandi, bersembunyi, dari jam, sifat, dan kebutuhan. Yang rajin bekerja sampai sekitar jam 6 sore, yang malas berhenti sekitar jam 4 dan lebih cepat duduk kalau capek (2636). Yang pemberani dan tenang lebih lama sebelum bersembunyi. Anak tidak bekerja.
- Untuk sekarang hanya ditunjukkan `/bodysim folk` ("lebih ingin"); otak bawaan game masih yang menjalankan villager.
- Tes: unit Rust `a_day_goes_work_eat_meet_sleep_and_fear_comes_first`; GameTest memeriksa villager yang segar pada jam 10 pagi ingin bekerja.

## Irisan 1, potongan 5: langkah ikut kebutuhan (2 Januari 2027)

- Villager yang capek atau sakit berjalan lebih pelan, yang takut lebih cepat, paling banyak sepertiga (`Identity.pace`). Ini kebutuhan pertama yang benar-benar terlihat di game.

## Irisan 1, potongan 6: pilihan mulai menjalankan villager, di balik config (2 Januari 2027)

- Config server `villagerDays`, **bawaan menyala sejak 2 Januari 2027** atas keputusanmu (sebelumnya mati). Kalau dinyalakan, villager yang pilihannya "duduk istirahat" berhenti berjalan selama detik itu (`FolkSync.follow`). Otak bawaan game tetap jalan untuk semua yang lain, jadi menyalakannya tidak merusak desa.
- Tes: GameTest `aVillagerIsSomeoneAndStaysThem` memeriksa villager yang capek berhenti berjalan.

## Sampai mana, dan langkah berikutnya

Berhenti 2 Januari 2027 di b5cf59d karena batas kredit. Langkah berikutnya untuk sesi yang melanjutkan:

- **Jadi 2 Januari 2027:** jadwal game tidak lagi memasang ulang kegiatan villager selagi ia bekerja atau berkumpul karena pilihan Rust (`BrainMixin.rhc$keep`, `FolkSync.keeps`). Penjagaan tiap tick dihapus. Tes: villager yang ingin bekerja tetap WORK saat jadwal jam 5 sore dijalankan.
- Makan, mandi, dan istirahat juga jadi 2 Januari 2027: villager dipindah ke kegiatan santai (IDLE) dan jadwal game tidak mengirimnya kembali ke kerja atau kumpul selama Rust memilih itu. Tidur dan panik tetap milik game.
- **Simpan per desa jadi 2 Januari 2027 (`Villages.java`):** satu file per desa (titik kumpulnya) di `data/realhumancraft/villages/`, berisi nama, umur, sifat, kebutuhan, dan kapan terakhir terlihat tiap warga. Diperbarui tiap 10 detik per villager, ditulis saat dunia disimpan dan saat server berhenti. Ditulis ke file sementara lalu ditukar, dengan nomor versi dan checksum, lima salinan digilir, dan file rusak diganti salinan baik terbaru tanpa menyentuh desa lain. Pindah desa menghapus orangnya dari desa lama. Tes `aVillageKeepsItsPeopleAndSurvivesADamagedFile`.
- **Siang 1 jam, malam 30 menit (2 Januari 2027, `Clock.java`):** config server `dayMinutes` (bawaan 60) dan `nightMinutes` (bawaan 30). Sesudah game memajukan jam satu tick, jam dikembalikan sehingga hanya maju sebagian, jadi jadwal villager, bulan, dan apa pun yang membaca jam dunia ikut. Kebutuhan villager dihitung dari jam game, jadi lapar dan capek juga ikut melambat. Pemulihan luka dan fisiologi lain masih memakai detik nyata; menyusul. Tes `theDayLastsAnHourAndTheNightHalfOfOne`.
- **Mode observasi (2 Januari 2027):** `/bodysim folk watch` (menyala dan mati bergantian, untuk operator) menampilkan tiap detik di atas hotbar nama villager terdekat dalam 16 blok, apa yang lebih ingin ia lakukan, dan dua kebutuhannya yang paling mendesak.
- Dengan ini irisan 1 (dasar) lengkap. Berikutnya irisan 2 (bahaya dan tubuh): kabur, berteriak, sembunyi, menolong yang jatuh, menonton dari jauh, villager yang luka. Kebutuhan takut dan pilihan "bersembunyi" sudah ada sebagai dasarnya.
- Catatan tes: tes kelompok `hitbox` ("... is met ...") kadang gagal bersama dengan "No sequences finished" karena chunk tes belum berdetak dalam batas waktunya; ini sudah terjadi sebelum perubahan villager dan biasanya lulus saat diulang.
- (Rencana awal langkah ini:) Diamkan otak bawaan game hanya untuk kegiatan yang sudah diambil alih: pada villager, behavior jadwal harian (`VillagerGoalPackages` untuk REST, MEET, WORK) dicegah memasang ulang kegiatan selagi `Identity.WANTS` berbeda. Cara paling kecil: mixin pada `Brain.updateActivityFromSchedule` yang tidak jalan untuk villager selama `villagerDays` menyala dan Rust sudah memilih, lalu `FolkSync.follow` memasang kegiatannya sendiri (IDLE untuk makan, mandi, istirahat). Tes: villager rajin tetap WORK jam 5 sore tanpa dijaga tiap tick.
- Lihat di log game Budi baris "Rust refused a blow: ..." kalau masih muncul, dan betulkan dari angkanya.


Irisan 1 sudah punya identitas, kebutuhan, pilihan, dan satu pilihan yang dijalankan. Berikutnya, masih di balik `villagerDays`:

1. ~~Bekerja sampai jam kerja orangnya.~~ Jadi 2 Januari 2027: dengan `villagerDays` menyala, villager dewasa yang punya tempat kerja dan ingin bekerja tetap bekerja, termasuk sesudah jam kerja game (jam 3 sore), jadi yang rajin bekerja sampai sekitar jam 6. Dijaga tiap tick, karena jadwal game mengembalikan kegiatannya tiap detik. Pulang lebih awal bagi yang malas belum ada.
2. ~~Berkumpul.~~ Jadi 2 Januari 2027: dengan `villagerDays` menyala, villager yang kesepian dan tahu titik kumpul desanya (bel) pergi berkumpul kapan saja siang hari, bukan hanya di jam kumpul game (sore).
3. ~~Mandi dan minum.~~ Jadi 2 Januari 2027: dengan `villagerDays` menyala, villager yang kotor, atau haus lebih dari lapar, berjalan ke air terdekat dalam 12 blok. Di samping air (1 blok) haus dan kotornya hilang seperti di dalam air; ini berlaku juga tanpa config.
4. Config sudah menyala sebagai bawaan. Berikutnya otak bawaan didiamkan untuk bagian yang sudah diambil alih (istirahat, kerja, kumpul, air), seperti hoglin (`BrainMixin`).
5. Simpan dan muat per desa (rancangan bagian Penyimpanan) dan mode observasi.

**Belum:** sifat dan kebutuhan belum memengaruhi apa pun (menunggu keputusan di potongan berikutnya), pedagang keliling belum diberi identitas, nama belum lewat datapack.

## Irisan 2, potongan pertama: takut melihat mayat dan darah (2 Januari 2027)

Villager yang melihat villager atau pemain tergeletak mati dalam 12 blok, tanpa terhalang, langsung takut paling sedikit 70 persen. Yang melihat orang berdarah takut paling sedikit 35 persen. Angkanya di `folk.rs` (`SAW_BODY`, `SAW_BLOOD`), Java hanya mencari siapa yang terlihat (`Identity.sights`). Takut yang tinggi membuatnya memilih sembunyi dan berjalan lebih cepat, lewat pilihan dan langkah yang sudah ada. `/bodysim folk watch` menulis "melihat mayat" atau "melihat darah". Tes `aVillagerIsFrightenedByABodyMoreThanByBlood`.

Keberanian ikut menentukan: yang paling penakut hampir setengah lagi lebih takut, yang paling berani sekitar separuhnya (`folk.rs`, masukan kesebelas `needs`).

Villager yang memilih sembunyi sesudah melihat mayat berjalan menjauh sekitar 12 blok darinya (`FolkSync.follow`, `Identity.BODY_AT`).

Villager yang baik hati (sifat kind 60 ke atas) mendatangi orang berdarah yang dilihatnya dan menatapnya, kecuali sedang sembunyi. Untuk sekarang ia hanya menemani, belum merawat.

Warga yang melihat mayat memanggil penjaga (2710): tiap lima detik golem besi terdekat dalam 24 blok berjalan ke mayat itu (`FolkSync.guard`).

Villager baik hati yang sudah di samping orang berdarah memasang perban di bagian yang paling berdarah dan belum dibalut, tiap lima detik (`FolkSync.bandage`). Perbannya dari saku villager itu, sedangkan cleric memakai persediaannya sendiri.

Saksi dan penyelidikan (2748, 2749): villager yang melihat mayat dan bisa melihat pelakunya mengingatnya (attachment `witnessed`, 8 terakhir, ikut tersimpan). Penjaga yang dipanggil menyerang pelaku yang diingat saksi kalau masih dalam 32 blok, termasuk pemain survival; kalau tidak ada, ia hanya datang melihat mayat.

Kabar menyebar (2741): tiap 10 detik villager memberi tahu warga dalam 4 blok siapa pembunuh yang ia ingat (`FolkSync.gossip`). Penjaga juga bertanya ke warga dalam 16 blok darinya, jadi yang hanya mendengar kabar ikut dihitung.

Trauma (2750): villager yang melihat mayat terguncang selama 3 hari game (attachment `shaken`). Saat tidur, tiap detik ada peluang 1 banding 120 mimpi buruk yang membangunkannya (`FolkSync.nightmare`).

Keluarga (`Kin.java`, attachment `kin`): saat dua villager punya anak (`VillagerBreedMixin`), anak itu tercatat sebagai anak mereka dan keduanya jadi pasangan. Tersimpan dan tetap ada sesudah mati. Villager yang sudah ada sebelumnya belum punya keluarga.

Keluarga berduka (2742): villager yang melihat mayat pasangan, anak, atau orang tuanya tidak lari, tapi mendatanginya lalu berlutut di sampingnya.

Warisan (2745): saat villager mati, isi sakunya pindah ke pasangannya, lalu anak, lalu orang tua, yang pertama masih hidup dalam 64 blok (`Kin.inherit`). Rumahnya ikut, lihat di bawah.

Rumah ikut diwariskan: kasur almarhum (tanda rumah villager di game) pindah ke ahli waris yang belum punya kasur (`Kin.house`).

Menangis: villager yang berlutut di samping keluarganya terisak pelan tiap 3 detik, dengan air mata jatuh (`FolkSync.cry`, suara villager dipelankan dan partikel air).

Kuburan desa (2744): saat villager bernama mati, papan nisan kayu dengan nama dan umurnya dipasang berjajar mulai 6 blok dari tempat kumpul desa, paling banyak 25 nisan (`Graves.java`). Villager yang tidak tahu tempat kumpul desanya tidak dapat nisan. Mayatnya belum dibawa ke sana.

Mayat dipanggul ke kuburan (2743): villager dewasa yang bebas dalam 16 blok mendatangi mayat yang menunggu kuburnya, memanggulnya di bahu (pegangan bahu yang sama dengan pemain, `Carry.bear`), membawanya ke nisannya, lalu membaringkannya ke tanah (`Graves.bear`). Satu mayat satu pemanggul. Yang menunggu tidak tersimpan: sesudah server dimulai ulang, mayat tetap di tempatnya.

Menggali lubang: villager bebas lain mendatangi nisan yang menunggu dan menggali 5 detik (ayunan, tanah terlempar, suara sekop). Pemanggul menunggu di nisan sampai lubangnya jadi, atau ikut menggali kalau tidak ada yang lain. Mayat sendiri memang tidak bertahan sesudah server dimulai ulang, jadi antrean kubur tidak perlu disimpan.

Indra (2 Januari 2027): semua yang dilihat villager (mayat, darah, pelaku) butuh mata yang masih berfungsi (`Identity.eyes`: buta total tidak melihat, buta sebelah sampai 7 blok). Kabar pembunuhan sampai lewat telinga, jadi villager tuli (kedua telinga rusak lewat 0,7) tidak mendengarnya (`Identity.hears`, 2944). Mob lain dengan mata rusak juga tidak bisa melihat targetnya (`Undead.unseen`, `SensingMixin`). Mob buta yang belum punya target mendengar langkah, pukulan, dan jatuhnya sesuatu dalam 16 blok lalu berjalan ke sana, dan dalam 2,5 blok menyerang yang membuat suara (`Undead.noise`, 2941 dan 2943). Hanya mob yang sedang buta yang diperiksa, supaya tidak berat.

Berikutnya, potongan pertama sesudah reset: satu mayat dipanggul dua orang, dengan tandu yang sudah ada (tandu sekarang hanya digerakkan pemain, jadi perlu diubah).
