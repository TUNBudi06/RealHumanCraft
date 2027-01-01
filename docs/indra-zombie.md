# Aturan indra zombie (bagian 5, 1 Januari 2027)

Permintaan di `prompt-lanjutan-10.md` ("Aturan indra zombie") dan 2151 (berlindung siang hari). Semua keputusan ada di Rust (`native/mind/src/zombie.rs`, angkanya di `tuning.rs`). Java (`Undead.think`, `Smells`) hanya mengumpulkan data: cahaya di mata zombie, tempat teduh terdekat, angin, dan tetesan darah.

## Aturannya di game

- **Tidak terbakar matahari.** Semua zombie mod ini (zombie, zombie villager, drowned, husk) tidak terbakar di siang hari. Yang memutuskan Rust, lewat pilihan server `zombiesBurnInSun` (bawaan mati). Kalau dinyalakan, zombie terbakar seperti vanilla.
- **Buta karena cahaya, bukan karena jam.** Cahaya di mata dihitung di posisi mata zombie: 1 di tempat terbuka siang hari, lebih kecil saat fajar, senja, dan hujan, sedikit di bawah atap yang langitnya terang, dan 0 di tempat teduh, di dalam rumah, di gua, dan malam hari. Dari 0,55 ke atas zombie silau sampai buta total.
- **Pulih pelan.** Keluar dari sinar matahari, silaunya turun selama 5 detik. Penglihatan sudah kembali sebagian setelah sekitar 2,5 detik, dan penuh setelah 5 detik.
- **Saat buta:** tidak melihat siapa pun (juga lewat mata vanilla, jadi target yang sempat dilihat langsung hilang), jalan setengah kecepatan, kadang tersandung (animasi `stagger`), dan tidak ikut zombie lain karena tidak melihatnya. Suara dan bau tetap jalan seperti biasa.
- **Berlindung (2151).** Zombie buta yang tidak mendengar atau mencium apa-apa berjalan ke tempat teduh terdekat (di bawah atap atau pohon, sampai 12 blok). Jadi tempat teduh di siang hari berbahaya.
- **Mencium darah terbawa angin.** Angin berubah arah pelan sepanjang hari dan lebih kencang saat hujan. Bau orang yang berdarah, mayat segar, dan tetesan darah tercium sampai 2 kali lebih jauh dari arah hilir angin, dan setengah kalau dari arah hulu.
- **Jejak darah.** Orang yang berdarah cukup deras meninggalkan tetesan tiap sekitar 1,5 blok, begitu juga potongan tubuh segar dan senjata yang baru dipakai memotong. Tetesan tercium sampai 16 blok dan bertahan 5 menit (kurang dari 2 menit kalau kehujanan). Zombie memilih tetesan yang paling dekat dan paling baru, jadi jejak diikuti ke ujung yang segar, ke arah orang yang berdarah. Luka yang diperban rapat membuat darah berhenti mengalir, jadi jejak berhenti (2155).
- Pilihan server `zombiesSunBlind` (bawaan nyala) mematikan silau matahari kalau tidak diinginkan. GameTest mematikannya untuk tes lain karena dunia tes ada di bawah matahari siang.

## Angka di `tuning.rs`

| Angka | Nilai | Arti |
|---|---|---|
| `SUN_BLINDS` | 0,55 | cahaya di mata yang membuat silau penuh |
| `GLARE_FADES` | 5 s | waktu silau hilang sesudah keluar dari sinar matahari |
| `BLIND` | 0,5 | di atas ini tidak melihat sama sekali |
| `BLIND_PACE` | 0,5 | kecepatan jalan saat buta |
| `STUMBLES` | 0,05 | peluang tersandung tiap pikir (4 kali per detik) saat buta dan berjalan |
| `DOWNWIND` / `UPWIND` | 1,0 / 0,5 | bau dari hilir tercium lebih jauh, dari hulu lebih dekat |
| `AGE_COST` | 0,5 blok per detik | tetesan lama kalah dari yang baru |
| `REACHED` | 1,5 blok | tetesan sedekat ini dianggap sudah dicapai, lanjut ke berikutnya |

## Tes

- Rust (`cargo test -p rhc_mind`): buta di matahari tapi tetap mendengar dan mencium dan tidak terbakar; penglihatan kembali dalam 1,5 sampai 5 detik; di gua siang hari tetap melihat; tersandung dan mencari teduh; tidak ikut tetangga saat buta; bau darah lebih jauh dari hilir angin; jejak diikuti ke ujung yang segar.
- GameTest (`ZombieSenseTests`): zombie di siang hari tidak terbakar dan buta, malam hari melihat lagi tidak instan tapi dalam 6 detik; orang berdarah meninggalkan jejak tiap beberapa langkah dan tidak meninggalkan jejak kalau tidak berdarah.

## Cek di game

1. Siang hari di padang rumput: zombie tidak terbakar, berjalan pelan dan kadang tersandung, tidak mengejar kalau kamu jongkok diam. Lari di dekatnya: dia mengejar suara.
2. Masuk rumah atau gua: zombie yang mengikuti ke dalam mulai melihatmu lagi beberapa detik kemudian.
3. Lukai diri sampai berdarah lalu jalan menjauh: zombie di belakangmu mengikuti jejak, lebih cepat menemukanmu dari arah hilir angin.

## Belum

- Senter UV dan obor atau lentera api biru (bagian 6).
- Animasi meraba-raba dan menutup muka khusus zombie buta (ikut bagian 6 dengan silau UV).
