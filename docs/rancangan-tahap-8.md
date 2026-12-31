# Rancangan tahap 8: AI villager

Belum dikoding. Menunggu persetujuan. Sumber permintaan: bab 12 bagian `L3-5` di `prompt-gabungan.md`, `prompt-lanjutan-5.md` baris 266-371, dan bentuk data dari `prompt-lanjutan-9.md` baris 399-493.

## Isi tahap ini

Villager yang hidup: punya sifat, kebutuhan, jadwal, ingatan, teman, dan emosi, lalu memilih sendiri mau melakukan apa.

**Tidak termasuk, masuk tahap 10:** uang perak, pasar, membangun desa, pernikahan dan kelahiran, karavan, pindah desa. Tempat datanya sudah disiapkan di sini. Dokter dan klinik masuk tahap 9, suara dan obrolan bersuara tahap 12.

## Cara kerjanya

1. **Java mengumpulkan** posisi, waktu, cuaca, orang dan benda di sekitar, kejadian baru, dan keadaan tubuh. Sekali kirim per tick untuk semua villager.
2. **Rust berpikir di thread pekerja.** Server tidak menunggu; hasil dipakai di tick berikutnya. Kalau belum siap, villager meneruskan yang sedang dikerjakan.
3. **Java menjalankan** perintahnya setelah dicek lagi: jalan ke sini, duduk, makan, sapa, kabur.

Brain vanilla didiamkan seperti pada hoglin (`BrainMixin`), indranya tetap jalan. Pencarian jalan memakai `nav.rs` dan `drive.rs` yang sudah ada. Dagang, stok ulang, dan profesi tetap vanilla di tahap ini. Menu dagangnya baru diganti setelah ekonomi perak jadi.

| Lapisan | Isi |
|---|---|
| Identitas | nama, umur, keluarga, rumah, tempat kerja, 7 sifat (0-100), kesukaan |
| Kebutuhan | lapar, haus, capek, bersih, teman, aman, sehat (dari sistem tubuh) |
| Keputusan | sampai 40 pilihan dinilai, yang tertinggi menang dengan sedikit acak, lalu rencana sampai 8 langkah |
| Ingatan | 256 per villager, memudar; yang besar bertahan |
| Hubungan | 128 per villager, dua arah |
| Emosi | takut, marah, sedih, senang, jijik, terkejut; menular di keramaian |
| Persepsi | sudut pandang, terhalang blok, malam dan hujan, suara |

Villager yang sedang tidur, kerja, atau makan tidak dinilai ulang, kecuali ada kejadian penting.

## Empat tingkat jarak

| Tingkat | Jarak | Keputusan | Isi |
|---|---|---|---|
| T1 | sampai 48 blok | tiap 1-2 tick, bergilir | semua |
| T2 | 48-128 blok | tiap 5 tick | tanpa komentar, lirikan, dan kegiatan kecil |
| T3 | lebih jauh, chunk dimuat | tiap 20 tick atau lebih | jalur kasar, hanya kejadian penting |
| T4 | chunk tidak dimuat | tiap jam dunia, per desa | dihitung ringkas |

Kalau jatah waktu habis, villager terjauh turun tingkat dulu. Pencarian jalur baru paling banyak 4 sampai 6 per tick. Jalur yang sering dipakai disimpan.

Suara, teriakan, api, dan lonceng lewat satu antrean sinyal sejak awal. Blok sensor dan API-nya menyusul di tahap 28b.

## Perkiraan beban

Ini **perkiraan**, belum diukur untuk villager. Dasarnya AI mob yang sudah jadi: sekitar 470 mob di Rust memakai 1,1 sampai 1,7 ms per tick di server.

| Villager dekat pemain | Thread server per tick | Thread pekerja per tick | RAM data villager |
|---|---|---|---|
| 50 | 0,3-0,6 ms | sekitar 1-2 ms | 1,2 MB |
| 200 | 1-2 ms | sekitar 2-3 ms | 4,8 MB |
| 500 | 2,5-4,5 ms | sekitar 3-5 ms | 12 MB |

- Angka thread pekerja mengikuti perkiraan di lanjutan 9: 40 villager T1 1-2 ms, 150 villager T2 sekitar 1 ms.
- RAM: jatah tetap 24 KB per villager. Isinya antara lain ingatan 256 x 32 byte, hubungan 128 x 16 byte, dan cadangan 8 KB. Luka dan organ dihitung terpisah.
- Data yang hampir penuh dipangkas dari ingatan terlemah. Keluarga, utang, rumah, dan catatan saksi aktif tidak dipangkas.
- Target AI di thread server 2-3 ms per tick. Seluruh mod tetap target 8 ms, batas keras 20 ms.
- Simpanan: sekitar 5-15 KB per villager di disk setelah dikompres.
- Diukur dengan 50, 100, 300, 500, dan 1.000 villager sebelum nilai bawaan dikunci. Kalau lebih berat dari vanilla tanpa alasan, dibetulkan dulu.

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

1. **Model manusia untuk villager dibuat dulu.** Saran: ya, sebelum irisan 1. Kalau tidak, animasinya dibuat dua kali. Lanjutan 9 menaruhnya di tahap 28a.
2. **Nama villager.** Saran: nama Indonesia dan internasional campur, daftar di file yang bisa diubah.
3. **Villager di dunia lama.** Saran: diberi identitas otomatis; profesi, level, dan dagangannya tidak berubah.
