# Tahap 4: darah, mati pelan, cacat, makan, dan tidur

## Yang sudah jalan

- **Tubuh yang hidup.** Darah, tekanan, detak jantung, oksigen, dan nyeri dihitung terus. HP pemain sekarang mengikuti kondisi tubuh, bukan sebaliknya.
- **Mati pelan.** Luka berdarah menguras darah sampai kamu lemas, pandangan gelap, berlutut, pingsan, lalu mati. Luka kecil menutup sendiri. Diam dengan tangan kosong berarti menekan luka, dan itu memperlambat darah yang keluar.
- **Tiap organ berbeda.** Paru luka bikin sesak dan batuk darah. Jantung luka membunuh dalam hitungan detik. Hati dan ginjal berdarah pelan di dalam. Otak luka bikin pingsan atau mati.
- **Pingsan.** Badan jatuh sebagai ragdoll dan kamera ikut kepala. Setelah sadar, badan berdiri lagi pelan-pelan.
- **Cacat permanen.** Lengan atau kaki putus, tulang yang sembuh bengkok, mata buta, telinga tuli, dan tulang belakang rusak tidak bisa sembuh. Semuanya tersimpan bersama pemain.
- **Akibatnya terasa.** Lengan yang hilang tidak bisa memegang apa pun, dan tangan satunya mengambil alih. Mata buta menggelapkan setengah layar. Telinga rusak mengecilkan suara. Kaki hilang atau tulang belakang rusak bikin kamu merangkak.
- **Gizi, minum, dan tidur.** Tiap makanan punya protein, karbohidrat, vitamin, dan cairan. Lapar, haus, atau kurang tidur memperlambat sembuh. Kasur mempercepat sembuh 6 kali, lantai 2 kali.
- **Hewan** juga berdarah, melemah, dan bisa mati pelan. Zombie dan mayat hidup lain tidak berdarah.

## Cara ngetes

Buat dunia **Survival** dengan cheat aktif (di Creative tubuhmu tidak berdarah), tekan **F7** untuk panel, dan F5 untuk melihat dari luar.

| Perintah | Yang harus terjadi |
|---|---|
| `/bodysim bleed artery_thigh_left` | Darah turun. Pingsan sekitar 1-2 menit, mati sekitar setengah menit setelahnya |
| `/bodysim stabilize` | Semua pendarahan berhenti (pengganti perban sampai tahap 6) |
| `/bodysim amputate left_leg` | Kaki kiri putus, kamu merangkak |
| `/bodysim amputate right_forearm` | Lengan kanan putus, tangan kiri mengambil alih |
| `/bodysim bleed eye_right` | Sisi kanan layar gelap |
| `/bodysim faint 5` | Pingsan 5 detik, lalu bangun |
| `/bodysim set blood 85`, lalu `75`, lalu `64` | Sempoyongan, gemetar shock, berlutut lemas |
| `/bodysim set oxygen 45` | Sesak napas |
| `/bodysim set sleep 5` | Gemetar dan mata berat karena kurang tidur |
| `/bodysim pass 600` | Tubuhmu langsung melewati 10 menit |
| `/bodysim body` | Kondisi tubuh dan semua luka |
| `/bodysim heal` | Sembuh total, termasuk cacat |

- Tekan **Z** untuk berbaring di lantai. Z lagi, jalan, atau lompat untuk bangun.
- Setelah kaki putus, ketik `/bodysim stabilize`, keluar dari dunia, lalu masuk lagi. Kakinya harus tetap hilang.
- Lukai badan, lalu makan apel emas atau minum. Coba lagi dengan satu lengan putus.
- **Cacat setelah mati** bawaannya tetap ada. Untuk menghilangkannya tiap respawn (dunia lama menyimpan setelan lamanya): menu Mods > RealHumanCraft > Config > Aturan dunia, atau file `config/realhumancraft-server.toml`.

## Hasil ukur

| Ukuran | Sebelum (tahap 3) | Sesudah (tahap 4) |
|---|---|---|
| Rata-rata tick server | 1,7-2,6 md | 1,5-2,5 md |
| Darah, napas, sembuh: 1 pemain | - | sekitar 0,3 md tiap 10 tick |
| Darah, napas, sembuh: 100 sapi terluka | - | sekitar 0,8 md tiap 10 tick (1,9 md saat komputer juga menjalankan game) |

Makhluk yang tidak terluka tidak dihitung sama sekali.

Arteri paha robek total menurut tes: pingsan setelah 108 detik dan mati setelah 135 detik kalau lukanya ditekan; tanpa ditekan 60 dan 87 detik.

## Tes yang lolos

- 24 tes Rust dan 6 tes server tanpa tampilan. Isinya antara lain mati pelan, selamat setelah pendarahan berhenti, totem, sapi kehabisan darah, serta cacat yang tetap ada setelah data pemain disimpan dan dimuat ulang.
- 17 langkah tes di dalam game, dengan dan tanpa Sodium dan Iris.
- Semua animasi tahap 4 difoto dan diperiksa, FPP dan TPP.

## Belum ada

- **Animasi yang masih kurang:** semua 20 animasi tahap 4 sudah ada. Dari 198 baris di `docs/animations.md`, 167 masih "belum", semuanya milik tahap 5 sampai 11.
- **Pincang** dan gerak khusus tiap cedera masuk tahap 7. Sementara ini merangkak memakai gerakan bawaan Minecraft, dan tulang bengkok baru tercatat.
- **Perban, bidai, infus, dan kaki palsu** masuk tahap 6. Pendarahan besar sementara cuma bisa ditekan, atau dihentikan dengan totem dan perintah.
- **Luka di kulit** masuk tahap 5. Ujung anggota tubuh yang putus masih polos, dan potongannya belum jatuh ke tanah (tahap 10).
- **Siku dan lutut** belum menekuk di animasi, jadi berlutut dan duduk memakai kaki lurus.
- Belum dites dengan dua pemain di server dedicated. Itu butuh persetujuanmu atas EULA Minecraft.
- Fokusnya Linux dulu sesuai permintaanmu. Di Windows dan macOS, mod sementara memakai cadangan Java: darah dan mati pelan tetap ada, tapi organ tidak ikut dihitung.
- Semua angka tubuh adalah perkiraan untuk permainan, bukan data medis.
