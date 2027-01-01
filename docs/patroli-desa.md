# Patroli desa (lanjutan 10 bagian 7)

## Intinya

Desa yang punya lonceng memakai sebagian villager dewasanya sebagai penjaga. Jumlahnya cukup supaya desa menang melawan serangan zombie biasa sekitar 76 kali dari 100, tidak lebih dan tidak kurang. Desa tetap bertahan, tapi tetap ada penjaga yang luka atau mati. Gerombolan yang jauh lebih besar dari biasanya bisa mengalahkan desa.

## Cara kerja

- **Rust memutuskan** (`native/mind/src/patrol.rs`):
  - `plan`: berapa penjaga yang dibutuhkan desa dan seberapa terlatih mereka.
    - Dihitung dari pertarungan kecil yang dimainkan 400 kali dengan seed tetap.
    - Angkanya angka game sendiri: villager dengan pedang besi, perisai dan baju rantai; golem besi; zombie tingkat normal.
    - Pertama dicari jumlah penjaga paling sedikit yang menang setidaknya sesering target. Lalu latihan penjaga (pengali pukulan 0,45 sampai 1) diturunkan sampai peluangnya pas di sekitar target.
  - `watch`: apa yang dilakukan satu penjaga.
    - Ronda 8 titik di sekeliling lonceng.
    - Melawan zombie terdekat, dan mendahulukan zombie yang mengejar villager.
    - Membunyikan lonceng sekali tiap serangan.
    - Mundur ke lonceng kalau kesehatannya di bawah 30% atau pendarahannya parah.
- **Java menjalankan** (`Patrol.java`):
  - Tiap 10 detik setiap desa dihitung ulang.
  - Villager tanpa profesi dan nitwit direkrut lebih dulu, lalu yang pengalaman kerjanya paling sedikit.
  - Penjaga mendapat pedang besi, perisai dan baju rantai dari gudang desa. Barang itu tidak jatuh ke tanah, dan dikembalikan kalau penjaga dilepas.
  - Penjaga yang sedang luka tidak dihitung, jadi posnya diisi cadangan sampai dia pulih (kesehatan 60%).
- **Giliran jaga:**
  - Penjaga dibagi dua regu, satu jaga siang dan satu jaga malam. Kalau desa cuma punya satu penjaga, dia jaga terus.
  - Penjaga yang tidak sedang jaga hidup seperti villager biasa, termasuk tidur. Tapi kalau dia melihat zombie, dia tetap mengangkat senjata.
- **Lonceng:**
  - Penjaga pertama yang melihat zombie membunyikan lonceng. Villager lain masuk rumah (perilaku lonceng Minecraft sendiri), dan semua penjaga keluar selama 30 detik.
  - Jumlah zombie di sekitar saat lonceng berbunyi dicatat sebagai ukuran serangan biasa desa itu. Makin besar serangan yang pernah datang, makin banyak penjaga yang direkrut.
- **Selama penjaga bertugas:** pikiran villager-nya sendiri ditahan (`mixin/BrainMixin`), supaya dia tidak panik dan kabur.

## Config (server)

| Kunci | Default | Isi |
|---|---|---|
| `villageGuards` | true | Nyalakan atau matikan penjaga desa |
| `patrolWinChance` | 0.76 | Seberapa sering penjaga menang melawan serangan biasa |
| `guardShare` | 0.5 | Bagian terbesar villager dewasa yang boleh jadi penjaga sekaligus |

## Batasan yang perlu diketahui

- **Desa dengan golem besi menang lebih sering dari 76%.** Golem Minecraft sendiri sudah bisa menghabisi serangan biasa (5 sampai 8 zombie). Di desa seperti itu jumlah penjaga bisa nol, dan peluangnya mendekati 100%.
- **Peluang 76% itu hasil model pertarungan di Rust, belum diukur dari pertarungan sungguhan di game.** Di game, luka, pendarahan dan jalan yang terhalang membuat hasilnya bisa bergeser. Angkanya bisa disetel lewat `patrolWinChance`.
- **Belum ada animasi khusus.** Penjaga memukul dengan ayunan biasa. Animasi bertarung pakai IK masuk bagian senjata dua tangan berikutnya.
- **Belum dibuat dari daftar 2161 sampai 2170:**
  - latihan penjaga yang terlihat
  - tembok dan gerbang bertahap
  - sukarelawan
  - jebakan
  - laporan patroli
  - bantuan aliansi
  - desa hancur dan bangun ulang

## Tes

- `cargo test` (`patrol.rs`):
  - Hasil rencana diuji ulang dengan 2000 pertarungan lain, dan menang dalam 6 poin dari target (60%, 76%, 90%).
  - Tetap ada penjaga yang mati.
  - Gerombolan 30 zombie mengalahkan desa.
  - Desa kecil melakukan apa yang dia bisa.
  - Logika ronda, melawan zombie, lonceng dan mundur.
- GameTest (`PatrolTests`):
  - Jumlah penjaga pas dan peluangnya di sekitar 76%.
  - Penjaga bersenjata dan terbagi dua regu.
  - Serangan yang lebih besar menambah penjaga, dan target yang lebih rendah mengurangi penjaga atau latihannya.
  - Penjaga memukul zombie, membunyikan lonceng, lalu mundur kalau luka parah.
