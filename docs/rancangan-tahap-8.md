# Rancangan tahap 8: AI villager

Belum dikoding. Menunggu persetujuan. Sumber permintaan: bab 12 bagian `L3-5` di `prompt-gabungan.md`, dan `prompt-lanjutan-5.md` baris 266-371.

## Isi tahap ini

Villager yang hidup: punya sifat, kebutuhan, jadwal, ingatan, teman, dan emosi, lalu memilih sendiri mau melakukan apa.

**Tidak termasuk, masuk tahap 10:** uang perak, pasar, membangun desa, pernikahan dan kelahiran, karavan, pindah desa. Tempat datanya sudah disiapkan di sini. Dokter dan klinik masuk tahap 9, suara dan obrolan bersuara tahap 12.

## Cara kerjanya

1. **Java mengumpulkan** posisi, waktu, cuaca, orang dan benda di sekitar, kejadian baru, dan keadaan tubuh. Sekali kirim per tick untuk semua villager.
2. **Rust berpikir di thread pekerja.** Server tidak menunggu; hasil dipakai di tick berikutnya. Kalau belum siap, villager meneruskan yang sedang dikerjakan.
3. **Java menjalankan** perintahnya setelah dicek lagi: jalan ke sini, duduk, makan, sapa, kabur.

Brain vanilla didiamkan seperti pada hoglin (`BrainMixin`), indranya tetap jalan. Pencarian jalan memakai `nav.rs` dan `drive.rs` yang sudah ada. Dagang, stok ulang, dan profesi tetap milik vanilla, jadi profesi dari mod lain tetap jalan.

| Lapisan | Isi |
|---|---|
| Identitas | nama, umur, keluarga, rumah, tempat kerja, 7 sifat (0-100), kesukaan |
| Kebutuhan | lapar, haus, capek, bersih, teman, aman, sehat (dari sistem tubuh) |
| Keputusan | sampai 40 pilihan dinilai, yang tertinggi menang dengan sedikit acak, lalu rencana sampai 8 langkah |
| Ingatan | 500 per villager, memudar; yang besar bertahan |
| Hubungan | 250 per villager, dua arah |
| Emosi | takut, marah, sedih, senang, jijik, terkejut; menular di keramaian |
| Persepsi | sudut pandang, terhalang blok, malam dan hujan, suara |

Villager yang sedang tidur, kerja, atau makan tidak dinilai ulang, kecuali ada kejadian penting.

## Tiga tingkat jarak

| Tingkat | Jarak | Berpikir | Isi |
|---|---|---|---|
| Penuh | sampai 96 blok | tiap 1 detik, bergilir | semua |
| Sedang | sampai 192 blok | tiap 4 detik | tanpa komentar dan kegiatan kecil |
| Jauh atau tidak dimuat | lebih jauh | tiap 2 menit game per desa | dihitung ringkas |

## Perkiraan beban

Ini **perkiraan**, belum diukur untuk villager. Dasarnya AI mob yang sudah jadi: sekitar 470 mob di Rust memakai 1,1 sampai 1,7 ms per tick di server.

| Villager dekat pemain | Thread server per tick | Thread pekerja per tick | RAM data villager |
|---|---|---|---|
| 50 | 0,3-0,6 ms | di bawah 0,1 ms | 1-2 MB |
| 200 | 1-2 ms | 0,1-0,3 ms | 4-6 MB |
| 500 | 2,5-4,5 ms | 0,3-0,8 ms | 10-15 MB |

- RAM: ingatan 500 x 32 byte, hubungan 250 x 16 byte, sisanya sekitar 1 KB, jadi sekitar 21 KB per villager.
- Batas keras AI villager 8 ms per tick. Kalau mendekati batas, yang terjauh ditunda dulu.
- Simpanan: sekitar 5-15 KB per villager di disk setelah dikompres.
- Diukur dengan 50, 200, dan 500 villager sebelum nilai bawaan dikunci. Kalau lebih berat dari vanilla tanpa alasan, dibetulkan dulu.

## Penyimpanan

Satu file per desa, biner terkompresi, dengan nomor versi dan checksum. Ditulis ke file sementara lalu ditukar. Lima cadangan digilir. Desa yang rusak dipulihkan sendiri tanpa menyentuh desa lain. Loading dunia hanya membaca indeks kecil.

## Urutan pengerjaan

Tiap irisan bisa dimainkan, dites, dan difilmkan.

1. **Dasar:** identitas, sifat, kebutuhan, jadwal harian, keputusan, simpan dan muat, mode observasi. Terlihat: bangun, makan, kerja, istirahat, kumpul, pulang, tidur.
2. **Bahaya dan tubuh:** kabur, berteriak, sembunyi, menolong yang jatuh, menonton dari jauh, villager yang luka.
3. **Gerak alami:** berpapasan, menoleh, berhenti menyapa, gaya jalan menurut umur dan emosi, duduk, bersandar, menyapu.
4. **Sosial:** ingatan, hubungan, gosip, emosi menular, komentar pendek, reaksi ke perbuatan pemain.
5. **Penjaga dan pemanah:** ronda, lonceng, bergiliran, mengungsi.
6. **Jauh dan lama:** simulasi ringkas saat ditinggal, kalender, tes 50 tahun game, tes file rusak.

## Yang perlu kamu putuskan

1. **Jumlah villager dengan AI penuh.** Saran: 200 di laptopmu, bisa dinaikkan.
2. **Nama villager.** Saran: nama Indonesia dan internasional campur, daftar di file yang bisa diubah.
3. **Villager di dunia lama.** Saran: diberi identitas otomatis; profesi, level, dan dagangannya tidak berubah.
