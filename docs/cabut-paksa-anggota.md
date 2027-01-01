# Cabut paksa anggota tubuh saat memegang (1 Januari 2027)

Permintaan di `prompt-lanjutan-10.md` (Cabut paksa anggota tubuh). Keputusan seberapa jauh tiap tarikan merobek ada di Rust (`native/wounds/src/tear.rs`); Java (`Grapple.tear`) hanya mengirim bagian tubuh, tenaga, dan keadaannya, lalu menjalankan hasilnya lewat sistem luka dan potongan tubuh yang sudah ada.

## Cara main

- Pegang orang atau mob (G, seperti biasa), lalu **tahan G** untuk membuka roda pilihan, arahkan mouse ke "Cabut lengan kanan/kiri", "Cabut kaki kanan/kiri" atau "Cabut kepala", lalu lepas G (atau klik kiri). Bagian itu terus ditarik sendiri sampai putus, atau sampai tangan dipakai untuk hal lain. Tekan G sebentar tetap melepas pegangan, dan Shift tetap menjatuhkan orang yang dipegang ke tanah. Detail roda ada di `docs/tombol.md`.
- Jeda antar tarikan sekitar 0,7 detik.

## Animasi dan gore

- **IK penuh (diperbarui 1 Januari 2027):** tarikan tidak lagi keyframe. `native/motion/src/hold.rs` (act `TORE`) mengunci kedua tangan penarik ke bagian yang ditarik di badan korban, yang ikut bergeser keluar makin jauh sesuai robekan, lalu lengan disusun IK dua tulang. Badan penarik mengambil pegangan, menarik dengan condong ke belakang dan turun, lalu melepas tegangan, tiap 0,7 detik. Tiga cara bergantian: lurus, puntir badan, kaki ditahankan ke badan korban. Untuk kaki korban, penarik membungkuk rendah. Berlaku untuk cengkeram kerah dan kunci leher, FPP dan TPP.
- Korban ikut disusun: lengan yang ditarik terulur ke penarik, tangan lain mendorong dan mencakar, kaki yang ditarik terangkat, kepala tertarik dengan kedua tangan naik ke tangan penarik, punggung melengkung dan badan menyentak.
- Saat cabut berhenti (putus, pilih aksi lain, atau lepas) tangan melepas pelan (`TORE_END`). Tes `every_pull_moves_without_a_jump` memastikan tidak ada lompatan di semua pegangan dan bagian.
- Saat putus: keyframe `tear_rip`, yang mencabut terlempar sedikit ke belakang dengan potongan terangkat di tangan.
- Anggota yang ditarik ikut tertarik keluar dari tempatnya di model, makin jauh tiap tarikan (kulit dan otot meregang), dan bergetar. Nilainya `<bagian>.stretch` di keadaan luka, hilang lagi kalau tarikan berhenti atau bagian itu putus.
- Darah mulai keluar di sendi begitu kulit mulai robek, makin banyak tiap tarikan. Saat putus ada semburan beberapa kali dari tunggul, lalu potongan bertulang langsung ada di tangan.
- Belum: anggota korban ditarik lewat ragdoll XPBD (sekarang lewat IK korban dan regangan model), kaki penarik yang mencari pijakan di blok, full-body IK tulang belakang.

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
