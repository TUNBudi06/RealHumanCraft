# Tahap 6: medis

Status: **bagian pertama item, dan bagian pertama layar tubuh**.

## Yang sudah jadi

Empat item, semuanya bisa dipakai ke diri sendiri (klik kanan) atau ke pemain dan mob lain (klik kanan mereka). Efeknya baru terjadi kalau dikerjakan sampai selesai.

| Item | Guna | Resep (bebas bentuk) |
|---|---|---|
| Torniket | Menghentikan pendarahan lengan atau kaki, termasuk arteri. Lebih dari 5 menit otot mulai rusak. Pakai lagi untuk melepas | Kulit, benang, tongkat |
| Bidai | Tulang patah menyambung lurus dan lebih cepat, pincang berkurang | 2 tongkat, benang |
| Antiseptik | Menghilangkan infeksi ringan, mengurangi yang sudah berat | Botol kaca, gula, arang |
| Kit jahit | Menutup sayatan dalam | Butir besi, benang, kertas |

Untuk antibiotik, pakai serum luka yang sudah ada.

## Layar tubuh (L4-130 sampai 133, 138, 139, 145, sebagian 140)

- **Ketuk** klik kanan: seperti dulu. Saat mengobati orang lain dan crosshair menunjuk bagian yang memang butuh item itu (atau tempat suntik yang cocok), bagian itu yang dipakai; selain itu yang paling butuh. **Tahan** sekitar 0,3 detik: layar tubuh.
- Model di layar adalah makhluk aslinya, digambar lewat render yang sama dengan di dunia: kulit, luka, darah, perban, panah, armor. Yang pingsan atau lemas ditampilkan **berdiri dengan pose netral**, bukan pose ragdollnya. Posisi kursor dicocokkan dengan bagian model di 3D.
- Bagian yang tidak cocok untuk item digelapkan: torniket dan bidai hanya lengan dan kaki, jahit hanya sayatan terbuka tanpa benda menancap, antiseptik hanya luka terbuka atau infeksi, suntik dan infus di tempatnya, tang hanya yang ada panahnya. Perban boleh di mana saja. Aturannya satu (`Actions.fits`), dipakai layar dan server.
- Yang tampil hanya yang bisa dilihat atau dirasakan. "Patah" dan "infeksi" baru muncul setelah stetoskop: untuk diri sendiri dari pemeriksaan terakhir, untuk orang lain dari pemeriksaan yang kamu selesaikan (diingat sampai keluar dari dunia).
- Tang: tiap panah satu pilihan. Belum ada gerak tarik dengan mouse.
- Layar tertutup sendiri kalau kamu pingsan, mati, atau kehilangan dua hati atau lebih sejak dibuka, pasien mati atau lebih dari 3,5 blok, atau item lepas dari tangan.
- Klien hanya mengirim tangan, sasaran, bagian, dan nomor panah; server memeriksa jarak, garis pandang, item, bagian, dan kesibukan.

## Bentuk dan gerak torniket, bidai, antiseptik, kit jahit

- Di badan (dunia, ragdoll, mayat, gambar inventori, layar tubuh): torniket berupa pita ketat dengan tongkat pemutar dan penjepit; bidai berupa dua bilah kayu dengan tiga ikatan; jahitan berupa benang gelap melintang di sayatan; antiseptik berupa noda iodin yang pudar sekitar 90 detik. Kodenya `Wear.java`, lewat `Wounds3d` seperti perban.
- Dengan "deepWounds" mati, semuanya hanya dilukis di kulit pemain (makhluk lain tidak, sama seperti perban).
- Jahitan disimpan sebagai tanda pada luka (bit `SEWN` di `Marks`), ikut tersimpan dan tersinkron, dan hilang saat sayatan tertutup. Save lama tetap terbaca.
- Keempat item punya model 3D dan tekstur sendiri (`art-source/firstaid.py`) serta gerak sendiri (`native/motion/src/work.rs`).
- Villager sekarang juga menampilkan luka dan perban.

## Belum ada

- Mini-game tiap item (L4-134), tangan gemetar dan keahlian (L4-135), ketelitian 28 titik potong (yang dipakai bagian tubuh yang sudah ada), pasien meronta (L4-137).
- L4-141 sampai L4-144 dan L4-146 (pinset, sendi lepas, denyut, catatan dari layar, tanda periksa). Catatan "dipakai/diberi" yang sudah ada tetap tertulis.
- Menarik panah dengan menggeser mouse (L4-140 baru pilihannya).
- Membidik badan sendiri di dunia (L4-133 bagian diri): dari mata sendiri hanya garis tengah badan yang bisa dibidik, jadi untuk diri sendiri ketuk tetap otomatis; pakai layar tubuh.
- Sorotan tipis di dunia sebelum dipakai (L4-133).
- Tes dua klien multiplayer (L4-147).
- Kotak P3K, medkit bedah, prostetik, gergaji bedah, autoclave, pendingin, meja operasi, obat imunosupresan.
- Transplantasi, bius, sengatan lebah dan alergi, kursi roda, tas medis, tandu.
- Gerak melepas torniket masih gerak perban.
- Lilitan, bilah, dan jahitan di mayat serta ragdoll memakai jalur gambar yang sama, tetapi belum difoto. Lengan ramping juga belum dilihat.

## Cara mencoba

| Coba | Yang harus terjadi |
|---|---|
| `/bodysim set left_thigh.bleed 60`, pakai torniket | Darah berhenti |
| Pakai torniket lagi | Dilepas, itemnya kembali |
| Jatuh sampai tulang patah, pakai bidai | Tulang tidak bengkok |
| Klik kanan pemain atau mob luka dengan item | Kamu mengobatinya |
