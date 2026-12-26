# Tahap 5 bagian A: luka di kulit, infeksi, panah menancap, dan racun

Bagian zombie (gigitan, gerombolan, mayat, bangkit jadi zombie) **belum dibuat**. Lihat usulan urutannya di `docs/rencana-lanjutan.md`.

## Yang sudah jalan

- **Luka terlihat di kulit**, di tempat yang kena: memar, sayatan, lubang, dan luka bakar. Tampil di badan dan di tanganmu sendiri. Rust yang melukisnya; server cuma mengirim letak, jenis, dan ukuran lukanya.
- **Luka berubah.** Segar dan berdarah, menutup, berkeropeng, lalu jadi bekas luka. Memar hilang tanpa bekas. Darah mengalir ke bawah mengikuti posisi badan. Menekan luka bikin tanganmu berdarah, dan air mencucinya.
- **Infeksi.** Luka terbuka membawa kuman. Kalau tubuh kalah, lukanya bengkak dan bernanah, kamu demam, lalu bisa mati. Air mencuci luka yang belum parah.
- **Panah dan trident menancap** di bagian yang kena, juga di mob dan di mayat yang jatuh, dan ikut bergerak bersamanya. Lukanya tidak sembuh selama tertancap, nyeri, dan panah di kaki memperlambat jalan.
- **Mencabut panah.** Dengan tangan cepat, tapi berdarah dan 30% batangnya patah. Dengan tang aman dan ujung yang tertinggal ikut terambil. Batangnya juga bisa sengaja dipatahkan. Pemain lain bisa mencabutkan.
- **Racun masuk ke darah**, tidak lagi memotong HP. Racun ramuan, laba-laba gua, dan panah bikin mual, sempoyongan, muntah, dan merusak hati dan ginjal. Efek wither mematikan jaringan di bagian yang terakhir kena, lalu menyebar. Daging mentah dan busuk bisa bikin keracunan makanan.
- **Gerakan sendiri** untuk mencabut, mematahkan batang, mencabutkan orang lain, tertancap di tiap bagian, memegang panah, muntah, sakit perut, keracunan, demam, minum penawar, dan makan arang aktif. Dibuat di Blockbench, tampil dari mata sendiri dan dari luar.
- **Item baru dengan model sendiri:** tang medis, penawar racun, arang aktif, lengkap dengan resep.
- **Mod lain** bisa mendaftarkan racunnya lewat `data_maps/item/poison.json` dan `data_maps/mob_effect/poison.json`.

## Cara ngetes

Dunia Survival dengan cheat aktif. F5 untuk melihat dari luar, F7 untuk panel. Tiap selesai satu baris, ketik `/bodysim heal`.

| Perintah | Yang harus terjadi |
|---|---|
| `/bodysim hit chest cut 5` | Sayatan berdarah di dada |
| lalu `/bodysim stabilize` dan `/bodysim pass 400`, tiga kali | Sayatannya jadi bekas luka |
| `/bodysim infect right_forearm` | Lengan bengkak bernanah dan kamu demam |
| `/bodysim clean` | Infeksinya hilang (pengganti antiseptik) |
| `/bodysim embed arrow right_forearm` | Panah menancap di lengan, terlihat juga dari matamu |
| tombol **G** | Panah dicabut paksa |
| **Shift+G** | Batangnya dipatahkan, ujungnya tinggal di dalam |
| klik kanan sambil pegang tang medis | Panah atau ujungnya dicabut pelan, 4 detik, sambil diam |
| `/bodysim embed trident belly @e[type=cow,limit=1]` | Trident menancap di sapi |
| `/bodysim poison venom 60` | Mual, sempoyongan, lalu muntah |
| `/bodysim poison food 60` | Sakit perut, lalu muntah |
| `/bodysim poison wither 60` | Bagian yang terakhir kena menghitam |

Mencabutkan panah pemain lain: jongkok dan klik kanan dengan tangan kosong, atau klik kanan dengan tang.

Setelan baru di Aturan dunia: bekas luka memudar, susu menghilangkan racun, dan lama infeksi zombie. Tiga-tiganya mengikuti bawaan: tidak, tidak, 40 menit.

## Hasil ukur

| Ukuran | Tahap 4 | Sekarang |
|---|---|---|
| Rata-rata tick server | 1,5-2,5 md | 2,4 md |
| 100 sapi terluka, tiap 10 tick | sekitar 0,8 md | sekitar 1,0 md |
| Melukis kulit satu pemain | - | 0,3-0,5 md, paling sering 4 kali per detik |

Infeksi yang dibiarkan menurut tes: demam setelah sekitar 5 menit, mati setelah sekitar 25 menit.

## Tes yang lolos

- 33 tes Rust, 9 tes server tanpa tampilan, dan 18 langkah tes di dalam game.
- Luka, infeksi, jaringan mati, dan panah difoto dari mata sendiri dan dari luar.
- Kode Rust sudah dirapikan dan bersih dari peringatan `cargo clippy`.

## Belum ada

- Tangan yang memegang panah selalu ke dada, belum mengikuti letak panahnya (langkah A9).
- Bekas jahitan (menunggu alat jahit), lubang luka berbentuk 3D, berat panah di ragdoll, dan menembak atau mencabut panah dari mayat.
- Mencabutkan panah pemain lain belum dites dengan dua pemain sungguhan, karena server terpisah menunggu persetujuan EULA-mu.
- Rust mati: luka tetap dihitung, tapi tidak dilukis di kulit.
