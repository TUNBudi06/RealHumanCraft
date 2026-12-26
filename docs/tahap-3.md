# Tahap 3: anatomi dan luka berlapis

## Yang sudah jalan

- Tubuh pemain punya kulit, otot, tulang, dan 19 organ: otak, dua mata, tulang belakang (leher, dada, pinggang), jantung, dua paru, hati, lambung, usus, dua ginjal, arteri leher, lengan, dan paha.
- Semua mob vanilla punya anatomi sendiri yang lebih sederhana. Tengkorak cuma punya tulang, slime tidak punya tulang. Mob dari mod lain dapat anatomi otomatis. Cara membuat sendiri ada di `docs/anatomi.md`.
- Luka tergantung serangannya:

| Serangan | Akibat |
|---|---|
| Tumpul: tangan kosong, zombie, golem, anvil | Memar, tulang retak atau patah |
| Sayat: pedang, kapak | Sayatan panjang tapi dangkal, bisa kena arteri |
| Tusuk: gigitan serigala, laba-laba, kaktus, trident | Lubang kecil yang dalam, bisa kena organ |
| Proyektil: panah | Paling dalam, bisa menembus lengan lalu masuk ke dada |
| Ledakan | Luka robek dan bakar di seluruh tubuh, paling parah di sisi yang dekat |
| Api dan lava | Kulit terbakar dulu, lalu otot |
| Jatuh | Betis dan paha patah, lalu tulang pinggang |

- Tempat kena mengikuti arah pandang pemain atau arah panah. Pukulan mob mengenai bagian acak.
- Luka tersimpan bersama dunia, dikirim ke pemain di sekitar, dan hilang saat respawn.
- Kena hit, terkena ledakan, terbakar, dan jatuh keras punya animasi FPP dan TPP. Pandangan ikut bergerak setengahnya. Pengaturan bawaan Minecraft "Damage Tilt" ikut mengaturnya; 0% mematikannya.

## Cara ngetes

1. Buka mod, buat dunia dengan cheat aktif, tekan **F7**. Panel di kiri atas menampilkan luka di tubuhmu.
2. Ketik perintah ini. Tekan F5 untuk melihat dari luar, lalu ulangi:

| Perintah | Yang harus terjadi |
|---|---|
| `/bodysim hit chest pierce 6` | Dada berlubang, otot dan tulang rusak, kadang jantung atau paru ikut kena |
| `/bodysim hit chest cut 6` | Dada tersayat, organ biasanya aman |
| `/bodysim hit head blunt 3` | Kepala terpental, muncul memar |
| `/bodysim hit left_leg fall 10` | Badan jatuh bertumpu; tulang kaki kiri retak atau patah |
| `/bodysim hit chest blast 5` | Terhuyung |
| `/bodysim body` | Daftar semua luka |
| `/bodysim heal` | Sembuh total |
| `/bodysim body @e[type=cow,limit=1,sort=nearest]` | Luka sapi terdekat |

3. Jenis serangan: `blunt`, `cut`, `pierce`, `projectile`, `blast`, `burn`, `fall`. Nama bagian tubuh muncul saat kamu menekan Tab.
4. Coba yang asli: biarkan zombie memukulmu, lompat dari 14 blok, sentuh api, panah seekor sapi lalu lihat lukanya.
5. Sodium dan Iris otomatis terpasang di game tes ini, tanpa shader. Untuk main tanpa keduanya: `./gradlew runClientPlain`.

## Hasil ukur

Tes otomatis di dalam game, dengan dan tanpa Sodium dan Iris, shader mati. Kedua hasilnya lolos semua.

| Ukuran | Sebelum (tahap 2) | Sesudah (tahap 3) |
|---|---|---|
| Rata-rata tick server | 4,8-6,0 md | 1,7-2,6 md |
| Hitungan luka per hit | - | 0,01 md; beberapa hit pertama sejak game dibuka 0,1-0,25 md |
| Hitungan ragdoll di client, 40 ragdoll | paling banyak 2,6 md | paling banyak 1,2-1,7 md |

Tahap ini tidak membuat server lebih cepat: rata-rata tick turun karena tesnya sekarang lebih panjang, jadi beban saat dunia baru dimuat ikut terbagi. Yang pasti, luka hanya dihitung saat ada yang kena, bukan tiap tick.

Tes server mencoba 42.746 hit pada 82 jenis makhluk: semua bagian tubuh bisa kena, dan semua organ bisa terluka.

## Perbaikan ragdoll dari tahap 2

Tubuh berkaki dan tangan tipis, seperti tengkorak, dulu terus bergetar dan merayap di lantai. Sekarang semua berhenti beberapa detik setelah jatuh.

## Belum ada

- **Akibat luka.** Pendarahan, pincang, sembuh pelan, anggota tubuh putus, dan mati pelan masuk tahap 4. Sekarang luka cuma dicatat, dan HP tetap seperti Minecraft biasa.
- **Luka di kulit.** Tampilannya masuk tahap 5.
- **Animasi yang masih kurang:** semua animasi tahap 3 sudah ada. Dari 198 baris di `docs/animations.md`, 187 masih "belum", semuanya milik tahap 4 sampai 11. Mob masih memakai reaksi kena hit bawaan Minecraft.
- **Siku dan lutut** belum menekuk di animasi ini; menekuk saat jadi ragdoll sudah jalan.
- GeckoLib belum dipasang karena belum ada mob, item, atau blok buatan sendiri yang memakainya. Rencananya dipindah ke tahap 5-6.
- Belum dites dengan dua pemain di server, dan belum di Windows atau macOS.
- Kalau Rust tidak aktif, luka tetap ada tapi hanya di kulit dan otot.

Animasi pemain memakai playerAnimator buatan KosmX (lisensi MIT), dibawa di dalam jar.
