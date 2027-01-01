# Dimakan hidup-hidup (1 Januari 2027)

`prompt-lanjutan-10.md` PRIORITAS SEKARANG nomor 6, dengan 2141 (dimakan bertahap) dan 2142 (berebut mangsa). Keputusan di Rust (`native/mind/src/feast.rs`); Java (`Feast.java`) mengirim keadaan tubuh dan zombie di sekitarnya, lalu menjalankan hasilnya lewat gigitan, luka, dan ragdoll yang sudah ada.

## Kapan

- Pemain atau villager yang sedang jatuh (ragdoll hidup: tersandung, terjatuh dari tangga, ditarik, pingsan, terpukul roboh) dan ada zombie dalam jarak sekitar 2,6 blok.

## Yang terjadi

- Zombie menyebar mengelilingi tubuh (paling banyak 5, yang lain menunggu di belakang), masing-masing tetap di tempatnya, berlutut (jongkok) dan membungkuk ke tubuh. Akal Rust zombie yang biasa berhenti selama itu.
- Gigitan pertama mengikuti cara tubuh jatuh:
  - Telentang dan masih melawan: tangan yang diangkat menutupi muka digigit duluan (sekitar 4 detik pertama), lalu leher dari arah kepala, perut dan lengan atas dari samping, dan kaki dari arah kaki.
  - Tengkurap: tengkuk, paha, lengan atas.
  - Miring: leher, lengan dan paha yang di atas.
- Gigitan memakai sistem gigitan yang ada: luka robek, darah, gore 3D, hitungan gigitan untuk infeksi zombie.
- Dua zombie di anggota tubuh yang sama bisa tarik-menarik sampai anggota itu putus (tidak untuk leher dan badan).
- Tubuh meronta (ragdoll menggeliat), lalu meringkuk saat melemah, dan akhirnya lemas. Tenaganya turun karena lemah, darah hilang, dan lama dimakan (habis sekitar 25 detik). Yang pingsan tidak melawan. Pemain melihat pesan "Mereka menindihmu: lawan!".
- Selama ada zombie di atasnya, tubuh tidak bisa bangun. Kalau zombie dibunuh atau disingkirkan cepat, tubuh bangun sendiri setelah sekitar satu detik dengan luka yang sudah ada.

## Cara mengecek di laptop

1. `cd native && cargo test -p rhc_mind feast` (5 tes).
2. `./gradlew runGameTestServer`: `someonedownamongzombiesiseatenandcanbesaved` di `GrappleTests.java`.
3. Di game: buat villager jatuh (pukul keras atau dorong dari tangga) di dekat 2-3 zombie. Cek zombie berlutut mengelilingi, gigitan di tangan dulu lalu leher dan perut, villager meronta lalu lemas, dan kalau zombie dibunuh villager bangun. Coba juga pemain sendiri (F5 dan FPP).

## Yang belum

- Sisa mayat yang dimakan bangkit jadi zombie merangkak (2143) dan merangkak kabur meninggalkan jejak darah (2144).
- Animasi khusus zombie mengunyah (sekarang jongkok, membungkuk, dan gerak gigit yang ada).
