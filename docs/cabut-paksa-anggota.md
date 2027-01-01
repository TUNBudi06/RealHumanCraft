# Cabut paksa anggota tubuh saat memegang (1 Januari 2027)

Permintaan di `prompt-lanjutan-10.md` (Cabut paksa anggota tubuh). Keputusan seberapa jauh tiap tarikan merobek ada di Rust (`native/wounds/src/tear.rs`); Java (`Grapple.tear`) hanya mengirim bagian tubuh, tenaga, dan keadaannya, lalu menjalankan hasilnya lewat sistem luka dan potongan tubuh yang sudah ada.

## Cara main

- Pegang orang atau mob (G, seperti biasa), lalu **tahan G** untuk membuka roda pilihan, arahkan mouse ke "Cabut lengan kanan/kiri", "Cabut kaki kanan/kiri" atau "Cabut kepala", lalu lepas G (atau klik kiri). Bagian itu terus ditarik sendiri sampai putus, atau sampai tangan dipakai untuk hal lain. Tekan G sebentar tetap melepas pegangan, dan Shift tetap menjatuhkan orang yang dipegang ke tanah. Detail roda ada di `docs/tombol.md`.
- Tiap tarikan memutar animasi tarik dua tangan dengan badan condong ke belakang dan kaki menahan (FPP dan TPP), dan korban tersentak meronta.
- Jeda antar tarikan sekitar 0,7 detik.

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
2. `./gradlew runGameTestServer`: `aforearmistornoffinafewpulls` dan `aheadcomesoffonlyaruinedneck` di `GrappleTests.java`.
3. Di game: pegang villager, tahan G, pilih "Cabut lengan kanan". Cek animasi tarik di F5 dan FPP, darah di tunggul, potongan di tangan. Coba kepala villager (tidak lepas), lalu kepala zombie yang sudah lama busuk.

## Yang belum

- Memilih bagian lewat layar tubuh interaktif (sekarang lewat bidikan).
- Animasi tarik khusus mob (mob yang memegang belum bisa mencabut; ini untuk pemain).
