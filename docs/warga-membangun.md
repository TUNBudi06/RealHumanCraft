# Warga membangun rumah (tahap pertama)

Ini awal dari "villager membangun sendiri, dari desa sampai kota". Yang sudah ada adalah satu desa membangun satu rumah kayu sekaligus.

## Kapan desa membangun

- Setiap 20 detik, setiap desa (dikelompokkan menurut lonceng) dicek. Kalau kasur dalam 48 blok dari lonceng tidak lebih banyak dari jumlah warga, dan warganya minimal 2, desa mulai membangun rumah.
- Ukuran rumah ikut besar desa. Desa dengan kurang dari 6 warga membangun rumah 5x5, dan yang lebih besar 7x5. Dindingnya 3 blok tinggi.

## Memilih lokasi (Rust, `rhc_mind::site`)

- Tanah 33x33 di sekitar lonceng dibaca: tinggi permukaannya, air, bangunan yang sudah ada, dan batang pohon.
- Tempat yang dipilih tidak kena air atau bangunan, ada jarak satu blok di sekelilingnya, beda tingginya paling banyak 2 blok, dan paling sedikit 6 blok dari lonceng. Yang paling disukai sekitar 11 blok dari lonceng, rata, dan sedikit pohon.
- Tanah yang lebih rendah dari lantai diisi kayu gelondong sebagai fondasi.

## Urutan bangun (Rust, `rhc_mind::house`)

Fondasi, lantai papan, tiang kayu di keempat sudut, dinding lapis demi lapis (dengan pintu di depan dan jendela di samping dan belakang), atap papan setengah dengan atap yang menjorok satu blok, lalu pintu, kasur, dan obor di dinding dalam.

## Tukangnya

- Yang dipilih adalah warga tanpa profesi, lalu nitwit, lalu tukang batu. Penjaga dan tahanan tidak pernah dipilih.
- Tukang hanya bekerja siang hari. Kalau ada zombie di dekatnya, dia lari dulu.
- Kalau kayunya kurang, tukang pakai kapak, jalan ke pohon terdekat dalam 28 blok, dan menebangnya dengan 4 ayunan. Seluruh batangnya tumbang, dan bibit dari jenis kayu yang sama ditanam di bekasnya (awal 2174).
- 1 gelondong jadi 4 papan. Satu blok dinding butuh 1 papan, atap 0,5, pintu 2, dan kasur 3. Tiang dan fondasi pakai 1 gelondong.
- Lalu tukang jalan ke setiap blok, memegang bloknya, mengayun, dan memasangnya. Kalau ada kayu yang menghalangi, kayunya ikut dipakai. Kalau 20 detik tidak bisa sampai ke tempatnya, blok itu tetap dipasang supaya pembangunan tidak macet.
- Jenis kayunya ikut pohon yang terakhir ditebang.
- Kasurnya jadi tempat tinggal (POI) sungguhan, jadi desa bisa bertambah warga.

Bisa dimatikan di config server `villageBuilds`.

## Belum

- Pembagian kerja (penebang, penambang, pengangkut), gerobak, dan rumah batu bertingkat untuk warga kaya (2175 baru sebatas ukuran rumah).
- Perancah dan kecelakaan kerja (2176). Rumah sekarang cukup rendah jadi bisa dibangun dari tanah.
- Kasur dibuat dari papan saja, tanpa wol.
- Proyek yang belum selesai mulai ulang di tempat baru kalau server di-restart, dan bagian yang sudah berdiri tetap ada.
- Desa baru, rancangan kota, pengungsi, dan bangun ulang (2171-2173, 2177-2180).

## Tes

- Rust: `a_house_goes_on_flat_dry_ground_away_from_the_bell`, `nowhere_to_build_is_said_so`, dan `a_house_rises_from_the_floor_with_a_door_a_roof_a_bed_and_a_lamp`.
- GameTest: `aVillageHouseGoesUpBlockByBlock` (pintu, kasur yang jadi tempat tinggal, tiang, atap, dan jendela).
- Belum dicoba di dunia dengan desa sungguhan.
