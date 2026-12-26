# Rencana fitur lanjutan

Status: **menunggu persetujuanmu**. Belum ada kode fitur baru di bawah ini yang ditulis.

## Posisi sekarang

| Tahap lama | Status |
|---|---|
| 1 jembatan Rust, 2 ragdoll, 3 anatomi, 4 darah dan cacat | selesai |
| 5A luka di kulit, infeksi, panah, racun | kodenya selesai, gerakan khusus dan model item menunggu izin Blockbench |
| 5B zombie, mayat, gerombolan | belum |
| 6 sampai 12 | belum |

## Alat yang kamu pasang

| Alat | Hasil cek |
|---|---|
| Blockbench | Tersambung. Membuat file bisa, **mengedit ditolak** |
| VectorCraft, MaterialCraft, AniCraft | Tersambung |
| TextureCraft, PhotoCraft, SoundCraft | **Akses ditolak** |

Selama izinnya ditolak, aku tidak membuat model, tekstur, animasi, atau suara dengan cara lain. File sumbernya nanti disimpan di `art-source/`.

## Usulan urutan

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
| A1 | Kode Rust dipecah jadi beberapa crate tanpa mengubah perilaku, `docs/arsitektur-rust.md`, tes yang sengaja bikin error | `/bodysim panic`: game tetap jalan, muncul pesan singkat |
| A2 | Nomor versi data dan migrasi dunia lama, hati merah diganti, info tubuh cuma yang terasa | Buka dunia lama; lukanya harus sama |
| A3 | Slot pergelangan dan tiga tingkat jam | Pakai jam, lihat detak jantung |
| A4 | Jenis tubuh: tulang, logam, api, lendir, mayat hidup | `/bodysim hit` ke skeleton, golem, blaze, slime, zombie |
| A5 | Kiriman data cuma perubahan, batas umur data, perintah bersih-bersih | `/bodysim net`, `/bodysim data` |
| A6 | Cache data statis di disk, batas RAM | `/bodysim memory` |
| A7 | Dua GPU sekaligus, luka kulit dilukis di GPU, batas VRAM | `/bodysim gpu` |
| A8 | Preset laptop dan PC, peringatan shader pack | Layar config |
| A9 | Gerakan prosedural: IK, pegas, napas, variasi | Jalan di tangga, berdiri diam |
| A10 | CUDA, cuma kalau terbukti lebih cepat dari wgpu | `/bodysim gpu bench` |

Tiap langkah dilaporkan waktu tick, FPS, dan RAM-nya, dan tahap B menunggu kamu setujui.

## Yang perlu kamu tahu

- **Sudah ada:** semua pintu masuk dari Java ke Rust sudah menahan panic, hasil ditentukan server, ada pilihan iGPU/dGPU/CPU dengan pindah otomatis, dan tes Rust jalan tiap build. Itu tinggal diperluas.
- **Belum sesuai aturan baru:** ragdoll memakai satu GPU pada satu waktu, luka kulit dilukis di CPU, dan data tubuh dikirim utuh tiap ada perubahan.
- **Buffer bersama:** memakai ByteBuffer. FFM di Java 21 masih harus dinyalakan pemain secara manual.
- **Shader:** kamu pernah minta tes tanpa shader pack. Peringatan shader di bagian 7 berarti aku perlu satu kali tes dengan shader pack. Aku tidak memasangnya tanpa izinmu.
- **Target 2 ms** dengan 20 pemain dan 100 mob belum pernah diukur. Angka sekarang dari satu pemain.
- **Windows:** laptop acuanmu juga memakai Windows, tapi fokus tetap Linux dulu sesuai pesanmu sebelumnya.

## Yang perlu kamu putuskan

1. Apakah urutan di atas boleh dipakai?
2. Setelah respawn, cacat **tetap** atau **hilang**? Sekarang bawaannya hilang, dan itu dulu pilihanku.
3. Izin Blockbench, TextureCraft, PhotoCraft, dan SoundCraft.
4. Library Rust baru, satu per satu boleh atau tidak:

| Library | Untuk | Dipakai di |
|---|---|---|
| `memmap2` | Membaca cache langsung dari disk | A6 |
| `rkyv` | Format cache biner | A6 |
| `half` | Angka kecil supaya RAM hemat | A6 |
| `cudarc` | CUDA | A10 |
| `cpal` | Mikrofon | F |
| `opus` | Kompresi suara | F |
| `chacha20poly1305` | Enkripsi voice chat | F |

5. Mod senjata api mana yang didukung (TACZ, Point Blank, atau lainnya)? Baru perlu dijawab sebelum tahap F.
6. Persetujuan EULA Minecraft untuk tes server dua pemain. Cukup balas "aku setuju EULA Minecraft".
