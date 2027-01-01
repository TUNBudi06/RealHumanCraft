# Tahanan (2471-2480)

Lanjutan dari `tali-dan-borgol.md`. Semua di bawah ini berlaku untuk orang yang sudah diikat atau diborgol.

| No | Fitur | Status | Cara kerjanya |
| --- | --- | --- | --- |
| 2471 | Karung di kepala | selesai | Klik kanan tahanan dengan karung (resep: 3 gandum di bawah, 1 benang di tengah, 2 benang di atas). Pemain jadi buta, layarnya tertutup anyaman karung, pendengarannya tinggal 60%, dan ketikannya di chat jadi "mhmm". Mob kehilangan targetnya, dan suaranya tinggal 25%. Karungnya terlihat di kepala dari luar. Shift + klik kanan dengan tangan kosong melepasnya dan mengembalikan karungnya |
| 2472 | Menggeledah | selesai | Shift + G dengan tangan kosong. Barang pemain terbuka seperti peti dan bisa diambil. Barang mob jatuh di kakinya. Ada peluang 30% satu barang disembunyikan dan tidak ketemu |
| 2473 | Kabur | sebagian | Tali melonggar 2,5 kali lebih cepat kalau tidak ada pemain dalam 10 blok yang bisa melihatnya, dan lebih lambat kalau kepalanya ditutup karung. Borgol tetap tidak bisa lepas. Menyogok penjaga belum ada |
| 2474 | Sidang desa | belum | Menunggu sistem bandit dan kepala desa |
| 2475 | Kerja paksa | belum | Menunggu AI kerja warga |
| 2476 | Tukar tawanan | belum | Menunggu sistem bandit |
| 2477 | Tahanan sakit atau luka | sudah lewat simulasi tubuh | Luka, pendarahan, dan infeksi tahanan terus jalan. Kalau tidak dirawat, dia bisa mati |
| 2478 | Dibebaskan teman | belum | Menunggu sistem bandit |
| 2479 | Dendam | selesai | Mob yang pernah kamu ikat lalu lepas akan menyerangmu kalau melihatmu dalam 16 blok. Warga desa menyebarkan gosip buruk tentangmu, jadi harga naik dan golem bisa memusuhimu. Dendam mob hilang kalau servernya dimuat ulang |
| 2480 | Tobat | selesai | Perampok (pillager, vindicator, dan sejenisnya) yang ditahan 2 hari Minecraft dalam 48 blok dari lonceng desa berubah jadi warga biasa. Warga baru itu punya gosip baik tentang penangkapnya |

## Tes

- `aPrisonerIsHoodedSearchedAndMayTurn`: karung, kabur lebih lambat di bawah karung, chat teredam, penggeledahan (dari 20 kali, busurnya ketemu paling sedikit 8 kali), dan tobat di dekat lonceng.
