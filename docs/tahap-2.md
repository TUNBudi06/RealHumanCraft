# Tahap 2: ragdoll

## Yang sudah jalan

- Semua mob vanilla yang hidup dan pemain jatuh sebagai ragdoll saat mati. Siku dan lutut manusia, zombie, dan sejenisnya ikut menekuk; zirah, bulu domba, dan benda di tangan ikut bergerak.
- Dorongan mengikuti cara mati: pukulan dan panah mendorong bagian yang kena, ledakan melempar semua bagian. Server hanya mengirim datanya, Rust di client yang menghitung.
- Slime dan magma cube lembek. Blaze, vex, dan breeze jatuh berantakan. Di air, tubuh mengapung.
- Orang pertama: saat kamu mati, pandangan ikut jatuh bersama kepalamu. Bisa dimatikan di pengaturan.
- Mob dari mod lain dapat kerangka otomatis. Cara membuat kerangka sendiri ada di `docs/kerangka.md`.
- Tempat hitung: otomatis, paksa iGPU, paksa dGPU, atau paksa CPU. Kalau GPU gagal atau terlambat, hitungan pindah ke CPU.

## Cara ngetes

1. Buka mod, buat dunia dengan cheat aktif, tekan **F7**.
2. Ketik perintah ini:

| Perintah | Yang harus terjadi |
|---|---|
| `/bodysim ragdoll zombie` | Zombie muncul 3 blok di depanmu lalu jatuh, lutut dan siku menekuk |
| `/bodysim ragdoll slime` | Memantul lembek |
| `/bodysim ragdoll blaze` | Bagian-bagiannya berjatuhan |
| `/bodysim ragdoll ender_dragon` | Naga jatuh lemas sambil efek matinya jalan |
| `/bodysim gpu` | Daftar GPU dan tempat hitung yang sedang dipakai |
| `/bodysim gpu bench` | Perbandingan CPU dan GPU, hasilnya muncul setelah beberapa detik |

3. Coba di tangga, di tepi tebing, dan di air.
4. Ledakkan TNT di dekat beberapa sapi.
5. Ketik `/kill` dalam mode survival: pandanganmu ikut jatuh. Tekan F5 untuk melihat dari luar.
6. Pengaturan: menu Mods, pilih RealHumanCraft, lalu Config.

## CPU lawan GPU

Diukur di dalam game di komputer ini, milidetik per tick. "Menahan" = game harus menunggu. "Hasil" = data kembali, tanpa menahan game.

| Ragdoll bergerak | CPU menahan | iGPU menahan / hasil | dGPU menahan / hasil |
|---|---|---|---|
| 1 | 0,05 | 0,32 / 6,3 | 0,21 / 4,0 |
| 10 | 0,16 | 0,37 / 6,7 | 0,27 / 5,3 |
| 50 | 2,45 | 0,49 / 6,9 | 0,39 / 5,9 |
| 200 | 1,83 | 0,60 / 7,4 | 0,63 / 5,6 |
| 1000 | 7,49 | 1,52 / 10,0 | 2,15 / 16,6 |

Angka CPU naik turun karena berbagi prosesor dengan game: di luar game, 50 ragdoll butuh sekitar 1,5 dan 200 sekitar 5,7 milidetik.
Karena itu mode otomatis memakai CPU di bawah 30 ragdoll bergerak dan GPU dari 30 ke atas. Ragdoll yang sudah diam tidak dihitung.
Kalau shader pack aktif atau FPS di bawah 40, mode otomatis memilih iGPU. Kalau cuma ada satu GPU dan sedang sibuk, hitungan tetap di CPU.

## Waktu tick

| Ukuran | Sebelum (tahap 1) | Sesudah (tahap 2) |
|---|---|---|
| Rata-rata tick server | sekitar 9,6 md, dengan 72 makhluk | 4,8-6,0 md, dengan jauh lebih sedikit makhluk |
| Hitungan ragdoll di client, 40 ragdoll | - | paling banyak 2,6 md |

Dua angka server itu tidak bisa dibandingkan langsung karena jumlah makhluknya beda. Ragdoll tidak dihitung di server; server hanya mengirim satu pesan kecil tiap ada yang mati.

## Batasan

- Bagian tubuh satu ragdoll bisa saling menembus, dan antar ragdoll tidak bertabrakan.
- Sudah dites bersama Sodium dan Iris tanpa shader. Belum dites bersama mod mob lain.
- Belum dites dengan dua pemain di server, dan belum di Windows atau macOS.
- Dudukan zirah (armor stand) sengaja tidak dapat ragdoll.
