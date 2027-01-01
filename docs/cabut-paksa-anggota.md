# Cabut paksa anggota tubuh saat memegang (1 Januari 2027)

Permintaan di `prompt-lanjutan-10.md` (Cabut paksa anggota tubuh). Keputusan seberapa jauh tiap tarikan merobek ada di Rust (`native/wounds/src/tear.rs`); Java (`Grapple.tear`) hanya mengirim bagian tubuh, tenaga, dan keadaannya, lalu menjalankan hasilnya lewat sistem luka dan potongan tubuh yang sudah ada.

## Cara main

- Pegang orang atau mob (G, seperti biasa), lalu **tahan G** untuk membuka roda pilihan, arahkan mouse ke "Cabut lengan kanan/kiri", "Cabut kaki kanan/kiri" atau "Cabut kepala", lalu lepas G (atau klik kiri). Bagian itu terus ditarik sendiri sampai putus, atau sampai tangan dipakai untuk hal lain. Tekan G sebentar tetap melepas pegangan, dan Shift tetap menjatuhkan orang yang dipegang ke tanah. Detail roda ada di `docs/tombol.md`.
- Jeda antar tarikan sekitar 0,7 detik.

## Animasi dan gore

- Tarikan bergantian tiga gaya supaya tidak kaku (FPP dan TPP, kedua tangan terlihat di FPP): `tear_pull` (tarik lurus, badan condong ke belakang), `tear_twist` (cengkeram lalu puntir badan ke kiri-kanan), `tear_brace` (kaki ditahankan ke badan korban, condong jauh ke belakang).
- Saat putus: `tear_rip`, yang mencabut terlempar sedikit ke belakang dengan potongan terangkat di tangan.
- Korban yang masih sadar meronta dengan seluruh badan (`torn_strain`: punggung melengkung, kepala terlempar ke belakang, tangan menggapai, kaki menendang). Yang pingsan hanya tersentak.
- Anggota yang ditarik ikut tertarik keluar dari tempatnya di model, makin jauh tiap tarikan (kulit dan otot meregang), dan bergetar. Nilainya `<bagian>.stretch` di keadaan luka, hilang lagi kalau tarikan berhenti atau bagian itu putus.
- Darah mulai keluar di sendi begitu kulit mulai robek, makin banyak tiap tarikan. Saat putus ada semburan beberapa kali dari tunggul, lalu potongan bertulang langsung ada di tangan.
- Semua animasi ditulis oleh `art-source/grapple.py` (memakai `reactions.py`) dan ikut dicek `animationTest` (tidak ada gerak lebih dari 40 derajat atau 4 piksel per tick).

## Yang dihitung di Rust

- Yang menahan: kulit, otot, dan tulang bagian itu dari file anatomi (tulang dihitung 60% karena tarikan memisahkan sendi, bukan mematahkan tulang).
- Tarikan harus melewati sekitar sepertiga dari yang menahan sebelum ada yang lepas; sisanya terkoyak sedikit demi sedikit.
- Lebih mudah kalau bagian itu sudah teriris, tulangnya patah, sendinya sudah lepas, atau membusuk (zombie). Korban yang sadar dan melawan lebih sulit. Satu tangan hanya setengah tenaga; efek Strength menambah tenaga.
- Sendi lepas duluan (dislokasi), baru kulit robek dan berdarah, rasa sakit naik tiap tarikan.
- Contoh dari tes: lengan bawah orang dewasa 2 tarikan, paha sekitar 4 sampai 5. Kepala dengan leher sehat tidak bisa dicabut tangan orang biasa; leher yang sudah teriris, patah, atau busuk bisa, dan itu langsung membunuh.

## Hasilnya

- Anggota yang lepas dipotong lewat sistem potong yang sudah ada dengan ujung robek (bukan potongan rapi): darah, gore 3D di tunggul, dan potongannya lengkap dengan tulang di dalamnya. Potongan langsung ada di tangan yang mencabut (kalau tangan penuh, jatuh di tanah).
- Kepala yang dicabut ikut bersama lehernya, dan korban langsung meninggal.
- Badan dan perut tidak bisa dicabut (muncul pesan).

## Cara mengecek di laptop

1. `cd native && cargo test -p rhc_wounds tear` (5 tes).
2. `./gradlew runGameTestServer`: `aforearmistornoffinafewpulls`, `aheadcomesoffonlyaruinedneck` dan `apartchosenonthewheelispulleduntilitcomesoff` di `GrappleTests.java`.
3. Di game: pegang villager, tahan G, pilih "Cabut lengan kanan". Cek ketiga gaya tarik dan sentakan saat putus di F5 dan FPP, lengan korban yang tertarik keluar, darah di sendi dan semburan saat putus, potongan di tangan. Coba kepala villager (tidak lepas), lalu kepala zombie yang sudah lama busuk.

## Yang belum

- Memilih bagian lewat layar tubuh interaktif (sekarang lewat roda G).
- Animasi tarik khusus mob (mob yang memegang belum bisa mencabut; ini untuk pemain).
