# Tahap 2: optimasi dan multithreading

Isi bab 3 di `docs/prompt-gabungan.md`. Tahap 3 baru dimulai setelah kamu konfirmasi.

## Yang selesai

| Butir | Isi |
|---|---|
| 6.1 | Saat mulai, log mencatat inti, thread, RAM, SIMD, dan kartu grafis |
| 6.2 | Pertama kali dibuka, mod mengukur komputer sekitar satu detik di belakang, menyimpan profilnya, dan memilih preset yang cocok. Preset yang kamu pilih sendiri tidak diganti |
| 6.3 | Satu kelompok thread pekerja untuk semua sistem, jumlahnya menurut inti (8 inti: 6 pekerja). Yang tidak mendesak punya satu thread berprioritas rendah |
| 6.4 | AVX2 dipakai kalau prosesornya punya, kalau tidak pindah ke cara biasa. Dipilih saat jalan, hasilnya sama |
| 6.5 | Data dipakai ulang tiap tick. Hitungan 40 ragdoll di CPU cuma satu kali minta memori, gerakan hidup nol |
| 6.6 | Kalau FPS di bawah target atau tick di atas batas selama 2 detik, detail turun satu tingkat. Setelah tenang 8 detik naik lagi. Kalau bolak-balik, tunggunya makin lama |
| 6.7 | Berapa pun jumlah kartu grafis dibagi kerja. Kartu panas (di atas 76 derajat) atau sibuk diberi lebih sedikit. Kartu yang menganggur satu menit dilepas supaya memorinya kembali. Kalau game digambar iGPU padahal ada dGPU, log dan panel memberi tahu |
| 6.8 | Detail diturunkan dan batas data tubuh dibagi dua kalau RAM komputer tinggal kurang dari 768 MB |
| 6.9 | Server dedicated tidak memuat bagian gambar sama sekali. Tubuh yang jauh dari pemain dihitung di belakang, di luar tick |
| 6.10 | Panel performa: tekan F7 dua kali |
| L3-10 | Tiap sistem punya nama, jatah waktu, dan angka di panel. Yang melewati jatah jadi merah dan dicatat di log, dan cuma detail sistem itu yang turun |

Yang bisa dimatikan di pengaturan: ragdoll, darah, gerakan hidup, luka di kulit, dan penurunan detail otomatis. Berat tubuh, kondisi tubuh, pengobatan, jam, dan jaringan tidak bisa dimatikan karena itu inti modnya.

AI villager, zombie, suara, dan bau belum ada, jadi belum punya jatah. Tempatnya sudah siap: satu baris per sistem.

## Cara mencoba

| Coba | Yang harus terjadi |
|---|---|
| Tekan F7 sekali | Panel tubuhmu |
| Tekan F7 lagi | Panel performa: FPS, biaya tiap sistem, prosesor, memori, kartu grafis |
| Tekan F7 ketiga kali | Panel hilang |
| `/bodysim device` | Data komputermu, hasil ukur, dan preset yang cocok |
| `/bodysim device test` | Diukur ulang, hasilnya muncul sekitar satu detik kemudian |
| `/bodysim costs` | Biaya tiap sistem di server (perlu cheat aktif) |
| Pengaturan mod, "FPS yang dijaga" diisi 240, dan FPS-mu di bawah itu | Di panel performa detail turun bertahap: sedikit dikurangi, dikurangi, paling ringan |
| Isi kembali 60 | Setelah sekitar 8 detik tenang, detail naik satu tingkat, lalu seterusnya |
| Matikan "Luka terlihat di kulit" | Kulit kembali bersih, lukanya tetap dihitung |
| `/bodysim panic budget` | Pesan singkat, game tetap jalan |
| Jalankan launcher dengan `prime-run` | Peringatan iGPU di panel hilang |

## Hasil ukur

Dunia datar, jendela kecil, 100 mob. Di dunia biasa FPS lebih rendah. Angka "detail" selalu penuh di semua baris ini.

| Komputer | 100 mob | 100 mob berdarah | 100 mob mati | Tick server terberat |
|---|---|---|---|---|
| Laptop ini, Intel | 259 FPS | 288 | 290 | 10,9 md |
| Laptop ini, RTX 2050 | 289 FPS | 277 | 293 | 10,4 md |
| Laptop ini, Intel + Sodium | 383 FPS | 339 | 379 | 13,3 md |
| Lemah, tiruan: satu inti prosesor ini, Intel | 31 FPS tepat setelah 100 mob muncul | 125 | 104 | 34,7 md |

Di komputer lemah tiruan, mod memilih preset ringan sendiri, dan kembali ke preset sedang waktu semua inti dipakai lagi.

| Yang diukur | Sebelum | Sesudah |
|---|---|---|
| Satu ragdoll di CPU | 82-84 mikrodetik | 57 (tanpa AVX2: 64) |
| 40 ragdoll di CPU | 615-750 mikrodetik | 470-520 (tanpa AVX2: 570-615) |
| Gerakan 40 orang | 51 mikrodetik | 37 |
| Tambahan tick server, 20 pemain + 100 mob luka (target 2 md) | 0,12 md | 0,07-0,20 md |
| RAM Java seluruh game | 440-720 MB | 460-850 MB |
| RAM Rust | di bawah 1 MB | 0,2-1,3 MB |

RAM Java naik turun menurut kapan Java bersih-bersih, jadi selisihnya bukan ukuran yang tepat. AVX2 juga dicoba di kondisi tubuh, darah, dan lukisan luka: tidak lebih cepat, jadi tidak dipakai di sana.

## Yang perlu kamu tahu

- **FPS di laptop ini hampir sama dengan tahap 1.** Hitungan mod memang sudah kecil. Untungnya terasa di komputer lemah dan nanti waktu AI, gore 3D, dan villager masuk.
- **PC kuat belum dites** karena aku tidak punya komputernya. Komputer lemah cuma tiruan: kartu grafis dan RAM-nya tetap milik laptop ini.
- **Sekali macet saat keluar.** Dari belasan kali tes otomatis, satu kali game berhenti di "Saving worlds" waktu ditutup. Tidak terulang, jadi penyebabnya belum diketahui. Tempat berhentinya di kode Minecraft yang menunggu chunk selesai, sebelum bagian mod ini. Kalau kamu mengalaminya, kirim log-nya.
- **Panas prosesor** cuma ditampilkan. Yang memengaruhi pembagian kerja hanya panas kartu grafis.
- Dua pemain sungguhan di server dedicated belum dites, karena perlu persetujuan EULA darimu.
