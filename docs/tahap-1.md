# Tahap 1: jembatan Java-Rust

## Yang sudah jalan

- Library Rust dibuat otomatis saat build, dibundel di jar, lalu dimuat saat game mulai.
- Tiap tick, semua makhluk hidup dikirim ke Rust dalam satu panggilan. Hasilnya berat, kecepatan, dan momentum. Angka ini jadi bahan solver ragdoll di tahap 2.
- Kalau library Rust hilang, rusak, atau error, mod pindah ke hitungan Java dan game tetap jalan.
- Belum ada kondisi tubuh atau gerakan baru, jadi tahap ini tidak membutuhkan animasi.

## Cara ngetes

1. Klik dua kali `realhumancraft.jar` di `build/libs`, atau jalankan `./gradlew runClient`. Minecraft terbuka dengan mod terpasang.
2. Buat dunia baru dengan cheat aktif.
3. Tekan **F7**. Panel di kiri atas harus menulis "Mesin hitung: Rust".
4. Diam: kecepatan 0. Jalan: sekitar 4,32 m/dtk. Lari: sekitar 5,6 m/dtk.
5. Ketik perintah ini di chat:

| Perintah | Yang harus terjadi |
|---|---|
| `/bodysim status` | Mesin yang dipakai, jumlah tubuh, waktu hitung, waktu tick |
| `/bodysim bench` | Perbandingan kecepatan Rust dan Java |
| `/bodysim engine java` | Panel berubah jadi "Java (cadangan)", angka tetap sama |
| `/bodysim engine rust` | Kembali ke Rust |

## Server multiplayer lokal (belum dites)

Server dedicated Minecraft meminta persetujuan EULA Mojang, dan itu keputusanmu. Kalau setuju:

1. Jalankan `./gradlew runServer` sekali. Server berhenti sendiri.
2. Baca EULA, lalu ubah `eula=false` jadi `eula=true` di `run/server/eula.txt`.
3. Di `run/server/server.properties`, ubah `online-mode` jadi `false`, untuk tes lokal saja.
4. Jalankan `./gradlew runServer` lagi, lalu dari game masuk ke `localhost`.

## Hasil ukur

Minecraft 1.21.1 di komputer ini, dunia datar baru, 72 makhluk hidup.

| Ukuran | Hasil |
|---|---|
| Tambahan beban mod per tick | sekitar 0,015-0,025 milidetik |
| Rata-rata tick server, sudah termasuk mod | sekitar 9,6 milidetik (batas 50) |

Rata-rata tick diambil beberapa detik setelah dunia dibuat, saat game masih memuat, jadi lebih tinggi dari permainan biasa.
"Sebelum" berarti angka itu dikurangi beban mod, karena beban mod diukur langsung.

| Jumlah tubuh | Rust | Java |
|---|---|---|
| 1 | 0,07 µs | 0,01 µs |
| 100 | 0,19 µs | 0,20 µs |
| 10.000 | 11,6 µs | 21,0 µs |

Untuk satu tubuh, biaya memanggil Rust lebih besar dari hitungannya. Karena itu data selalu dikirim sekaligus. Angka Java berubah-ubah antar percobaan (21-41 µs untuk 10.000 tubuh).

## Batasan

- Jar baru berisi library Linux x64. Di Windows dan macOS mod memakai cadangan Java sampai library-nya dibuat.
- Pilihan iGPU/dGPU/CPU masuk tahap 2, bersama hitungan pertama yang layak dipindah ke GPU.
