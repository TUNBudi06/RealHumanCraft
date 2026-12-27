# Rencana fitur lanjutan

Status: **Tahap A selesai** (A1 sampai A10). Urutan sesudahnya diganti oleh permintaan lanjutan 3. **Tahap 1 selesai**, tahap 2 menunggu persetujuanmu.

## Urutan yang berlaku sekarang

Fokusnya villager, ragdoll, dan pengobatan yang realistis. Fitur lain mendukung ketiganya. Tahap baru dimulai setelah tahap sebelumnya lolos tes dan kamu setujui.

| Tahap | Isi | Status |
|---|---|---|
| **1** | Animasi dasar: gerakan tidak kaku, item medis, luka dan darah | selesai, lihat `docs/tahap-1-animasi.md` |
| 2 | Optimasi dan multithreading | menunggu persetujuanmu |
| 3 | Ragdoll, gore, pertarungan | belum |
| 4 | Fitur kecil | belum |
| 5 | AI villager (rancangannya kutunjukkan dulu) | belum |
| 6 | Desa | belum |
| 7 | Batas pemakaian komputer | dijaga di semua tahap |

Ditunda dari tahap 1: ekspresi muka, badan penuh di FPP setiap saat, golongan darah, bidai, tourniquet, dan operasi.

Tabel B sampai F di bawah disimpan sebagai daftar isi saja, bukan urutan kerja.

## Posisi sekarang

| Tahap lama | Status |
|---|---|
| 1 jembatan Rust, 2 ragdoll, 3 anatomi, 4 darah dan cacat | selesai |
| 5A luka di kulit, infeksi, panah, racun | selesai, termasuk gerakan khusus dan model item |
| 5B zombie, mayat, gerombolan | belum |
| 6 sampai 12 | belum |

## Alat yang kamu pasang

| Alat | Hasil cek |
|---|---|
| Blockbench, PhotoCraft | Dipakai untuk gerakan, model, dan tekstur tahap 5 |
| VectorCraft, AniCraft, SoundCraft | Dipakai sejak tahap A untuk siluet, jam, dan suara |
| MaterialCraft, TextureCraft | Tersambung, belum dipakai |

File sumbernya ada di `art-source/`.

## Urutan lama

Tahap A sampai F-mu tetap. Sisa tahap lama kuselipkan di tempat yang paling pas, supaya tidak ada yang dikerjakan dua kali.

| Tahap | Isi baru | Sisa tahap lama yang masuk | Alasan |
|---|---|---|---|
| A pondasi | 1-7 | IK, pegas, dan campuran gerakan dari tahap 7 | Aturan animasimu butuh ini sebelum animasi lain dibuat |
| B tubuh dan pertarungan | 8-16 | 5B zombie, 10 darah dan bagian putus | Zombie langsung dibuat dengan AI Rust (bagian 10), jadi tidak ditulis ulang |
| B2 alat medis | - | 6 item medis, operasi, transplantasi; sisa 7 (kruk, kaki palsu, pincang) | Bius, tandu, dokter, dan klinik memakai semua ini |
| C gerak dan alat pribadi | 17-23 | - | |
| D dunia medis | 24-38 | 11 jagal hewan | Racik obat memakai bagian hewan |
| E panduan dan pengelolaan | 39-42 | 12 layar config dan uji panjang | |
| F suara dan kompatibilitas | 43-44 | - | |

Tahap lama 8 dan 9 (semua animasi, kamera, suara, HUD) tidak lagi jadi tahap sendiri. Tiap tahap harus menyelesaikan animasinya sendiri.

## Isi tahap A, dalam langkah yang masing-masing bisa kamu coba

| Langkah | Isi | Cara mencobanya |
|---|---|---|
| **A1 selesai** | Kode Rust dipecah jadi beberapa crate tanpa mengubah perilaku, `docs/arsitektur-rust.md`, tes yang sengaja bikin error | `/bodysim panic`: game tetap jalan, muncul pesan singkat |
| **A2 selesai** | Nomor versi data dan migrasi dunia lama, hati merah diganti, info tubuh cuma yang terasa | Buka dunia lama; lukanya harus sama |
| **A3 selesai** | Slot pergelangan dan tiga tingkat jam | Pakai jam, lihat detak jantung |
| **A4 selesai** | Jenis tubuh: tulang, logam, api, lendir, mayat hidup | `/bodysim hit` ke skeleton, golem, blaze, slime, zombie |
| **A5 selesai** | Kiriman data cuma perubahan, batas umur data, perintah bersih-bersih | `/bodysim net`, `/bodysim data` |
| **A6 selesai** | Cache data statis di disk, batas RAM | `/bodysim memory` |
| **A7 selesai** | Dua GPU sekaligus, luka kulit dilukis di GPU, batas VRAM | `/bodysim gpu` |
| **A8 selesai** | Preset laptop dan PC, peringatan shader pack | Layar config |
| **A9 selesai** | Gerakan prosedural: IK, pegas, napas, variasi | Jalan di tangga, berdiri diam |
| **A10 selesai** | CUDA, cuma kalau terbukti lebih cepat dari wgpu | `/bodysim gpu bench` |

Tiap langkah dilaporkan waktu tick, FPS, dan RAM-nya.

## Yang perlu kamu tahu

- **Sudah ada:** semua pintu masuk dari Java ke Rust sudah menahan panic, hasil ditentukan server, ada pilihan iGPU/dGPU/CPU dengan pindah otomatis, dan tes Rust jalan tiap build. Itu tinggal diperluas.
- **Belum sesuai aturan baru:** ragdoll sudah bisa memakai dua GPU dan luka kulit dilukis di CPU.
- **Buffer bersama:** memakai ByteBuffer. FFM di Java 21 masih harus dinyalakan pemain secara manual.
- **Shader:** kamu pernah minta tes tanpa shader pack. Peringatan shader di bagian 7 berarti aku perlu satu kali tes dengan shader pack. Aku tidak memasangnya tanpa izinmu.
- **Target 2 md** dengan 20 pemain dan 100 mob tercapai: 0,07 md. Rinciannya di `docs/tahap-a.md`.
- **Windows:** laptop acuanmu juga memakai Windows, tapi fokus tetap Linux dulu sesuai pesanmu sebelumnya.

## Hasil langkah A1

- Kode Rust sekarang lima crate, dijelaskan di `docs/arsitektur-rust.md`. Hitungan kondisi tubuh dibandingkan dengan kode lama pada 7.638 tubuh acak: hasilnya persis sama.
- Kalau satu bagian Rust error, cuma bagian itu yang istirahat 30 detik, dan pemain mendapat pesan singkat.
- Cara mencoba: `/bodysim panic bodies`, `hits`, `vitals`, `skin`, atau `ragdolls`. Untuk `skin` harus ada luka baru, untuk `ragdolls` harus ada mob yang mati.
- Ukuran dengan satu pemain: tick server 2,2 md, ragdoll paling lama 1,2 md per tick, kulit 0,26 md. RAM, FPS, dan 20 pemain + 100 mob belum diukur di langkah ini.

## Keputusanmu

| Hal | Jawaban |
|---|---|
| Urutan tahap | A sampai F dulu disetujui, lalu diganti urutan 1 sampai 7 di atas |
| Cacat setelah respawn | Tetap ada. Bisa dimatikan di Aturan dunia. Dunia lama menyimpan setelan lamanya |
| Blockbench, TextureCraft, PhotoCraft, SoundCraft | Boleh dipakai |
| `memmap2`, `rkyv`, `half` (A6), `cudarc` (A10), `cpal`, `opus`, `chacha20poly1305` (F) | Boleh dipakai |

## Masih menunggu jawabanmu

1. Mod senjata api mana yang didukung (TACZ, Point Blank, atau lainnya)? Baru perlu dijawab sebelum tahap F.
2. Persetujuan EULA Minecraft untuk tes server dua pemain. Cukup balas "aku setuju EULA Minecraft".
