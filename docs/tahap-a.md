# Tahap A: pondasi

Daftar langkahnya ada di `docs/rencana-lanjutan.md`. Tiap langkah punya cara mencoba di sini. Pakai dunia Survival dengan cheat aktif, dan `/bodysim heal` di antara dua percobaan.

## A2: hati merah diganti, dunia lama aman

- **Siluet tubuh** di kiri hotbar menggantikan hati. Bagian yang nyeri berubah kuning, oranye, lalu merah, dan berkedip saat memburuk. Darah menetes di bagian yang berdarah, dan bagian yang putus menjadi gelap. Kalau tulang belakang putus atau kamu pingsan, bagian itu tidak terasa.
- **Tidak ada angka lagi** soal tubuhmu sendiri. F7 menampilkan yang kamu rasakan dengan kata-kata, lalu hasil pemeriksaan terakhir. Sampai ada dokter di tahap D, `/bodysim body` berlaku sebagai pemeriksaan.
- **Damage dan heal dari Minecraft atau mod lain** tetap diterjemahkan ke tubuh. Makan kenyang tidak mengisi HP.
- **Data tersimpan punya nomor versi.** Dunia dari tahap 5 terbaca tanpa perubahan. Dunia tanpa mod ini: HP yang kurang jadi luka umum, bar makanan jadi kebutuhan protein dan karbohidrat, efek racun masuk ke darah. Sekali saja, saat pertama masuk.

| Coba | Yang harus terjadi |
|---|---|
| `/bodysim hit left_forearm cut 5` | Lengan bawah kiri di siluet memerah dan menetes |
| `/bodysim hit left_forearm blunt 2` lalu F7 | Tertulis "agak nyeri", tanpa angka |
| `/bodysim body` lalu F7 | Hasil pemeriksaan lengkap muncul |
| `/bodysim amputate right_forearm` | Bagian itu gelap di siluet |

## A3: jam tangan

- **Tiga jam**: jam biasa (waktu saja, bocor kalau berenang lama), jam digital (waktu, detak jantung, langkah), dan smartwatch (juga oksigen dan suhu badan, bergetar kalau oksigen di bawah 90%, detak di atas 130, atau di bawah 45). Resepnya ada di buku resep dan tab kreatif RealHumanCraft.
- **Dua pergelangan** di inventaris, di samping gambar tubuh. Klik kanan memasang jam di tangan yang bukan tangan utama, Shift + klik kanan di tangan satunya. Kalau mod Curios terpasang, dipakai slot "Pergelangan" milik Curios (dicoba dengan Curios 9.6.1). Jam di slot sendiri tidak pindah otomatis kalau Curios dipasang belakangan; lepas dulu.
- **Tombol B** melirik jam: lengan yang benar terangkat dan angkanya muncul di layar. Angkanya hanya tampil saat melirik atau saat jam memberi peringatan.
- Jam rusak kalau pergelangannya kena hantaman. Jam rusak tidak hilang, cuma mati, dan bisa diperbaiki dengan besi di landasan. Jam jatuh kalau lengannya putus atau pemakainya mati (kecuali `keepInventory`).

| Coba | Yang harus terjadi |
|---|---|
| `/give @s realhumancraft:smartwatch`, klik kanan, tekan B | Lengan kiri terangkat, layar jam muncul |
| Pakai smartwatch, `/bodysim set oxygen 70` | Jam bergetar dan menulis "OKSIGEN!" merah |
| `/bodysim hit left_forearm blunt 8` tiga kali | Kaca jam pecah, jam mati |
| `/bodysim amputate left_forearm` | Jam jatuh ke tanah |

Belum ada: smartwatch memanggil bantuan lewat radio darurat, karena radionya baru ada di bagian 37.
