# Rencana RealHumanCraft

Status: **Tahap A (pondasi)** dan **tahap 1 lanjutan (animasi dasar)** selesai, lihat `docs/tahap-a.md` dan `docs/tahap-1-animasi.md`. **Tahap 2 (optimasi)** juga selesai, lihat `docs/tahap-2-optimasi.md`. Tahap 3 menunggu konfirmasimu. Urutan yang berlaku ada di `docs/prompt-gabungan.md`.

## Keputusan dasar

| Hal | Pilihan | Alasan |
|---|---|---|
| Loader / versi | NeoForge 21.1.x, Minecraft 1.21.1 | Iris, Farmer's Delight, playerAnimator, dan GeckoLib tersedia di versi ini |
| Java | 21 | Versi yang dibawa Minecraft 1.21.1 |
| Mapping | Mojang + Parchment | Bawaan template resmi NeoForge |
| Jembatan Java-Rust | crate `jni` | Di Java 21, FFM masih *preview*: tiap pemain harus menambah `--enable-preview` di launcher. FFM baru final di Java 22 |
| Library animasi | *playerAnimator* untuk pemain, *GeckoLib* untuk mob, item, dan blok (kamu setujui) | Keduanya memakai file dari Blockbench. playerAnimator sudah terpasang di dalam jar sejak tahap 3; GeckoLib menyusul di tahap 5-6, saat ada item, blok, atau mob buatan sendiri |

Crate yang kamu sebut sendiri dan boleh dipakai: `jni` (tahap 1), `rayon` dan `wgpu` (tahap 2). Yang lain ditanyakan dulu.

## Aturan yang berlaku di semua tahap

1. Fitur belum selesai kalau animasi FPP dan TPP-nya belum ada di `docs/animations.md` dengan status "jadi". Tahap 3-7 karena itu memakai animasi versi awal sejak fiturnya dibuat; tahap 8 dan 9 menghaluskan dan melengkapinya.
2. Hitungan ada di `native/`. Java hanya entity, render, input, jaringan, dan config.
3. Data lewat satu buffer batch per tick, bukan satu panggilan per entity.
4. Rust gagal dimuat: game berhenti dengan pesan. Rust error saat jalan: bagian itu diulang, tidak crash, tanpa pengganti di Java (keputusan 1 Januari 2027).
5. Tidak ada yang dipindah ke GPU sebelum benchmark CPU vs GPU dilaporkan.
6. Tiap tahap berakhir dengan: build, tes di game, tes server dedicated, waktu tick sebelum/sesudah, daftar animasi yang belum ada, cara ngetes, commit.

## Pembagian kerja

```
server: entity -> batch -> Rust CPU -> batch -> entity + paket jaringan
client: paket  -> batch -> Rust (iGPU / dGPU / CPU) -> data pose, partikel, tekstur -> render Java
```

Server tidak pernah memakai GPU. Fisiologi satu pemain dan damage satu hit selalu di CPU.

## Tahap

| # | Isi | Dites dengan | Selesai kalau |
|---|---|---|---|
| 1 | Jembatan Java-Rust, batch per tick, build Gradle, bundel per platform, fallback, panel debug, pengukur tick | `/bodysim status`, `/bodysim bench`, F7 | Rust dan fallback memberi hasil sama; dedicated server jalan |
| 2 | Solver ragdoll, kerangka JSON per mob, kerangka otomatis mob mod lain, soft body, LOD; `wgpu`: daftar adapter, pilihan otomatis/iGPU/dGPU/CPU, benchmark | `/bodysim ragdoll <mob>`, `/bodysim gpu` | Semua mob vanilla jatuh wajar; GPU gagal pindah ke CPU |
| 3 | Lapisan kulit/otot/tulang/organ, jenis hit, anatomi JSON | `/bodysim hit chest pierce 6` | Hit menembus lapisan sesuai jenisnya |
| 4 | Darah, tekanan, jantung, oksigen, shock, mati pelan, cacat permanen, makan, minum, tidur | `/bodysim bleed artery_thigh_left`, `/bodysim amputate left_leg` | Pendarahan membunuh pelan; cacat bertahan setelah relog |
| 5 | Luka dan bekas luka di skin, infeksi, lubang luka, proyektil menancap, gigitan dan infeksi zombie, spawn dan gerombolan, racun | `/bodysim embed arrow chest`, `/bodysim bite left_arm`, `/bodysim poison food` | Tiap tahap luka terlihat FPP dan TPP |
| 6 | Semua item medis, operasi bebas, transplantasi, autoclave, pendingin, meja operasi | `/bodysim give medkit`, `/bodysim surgery` | Hasil operasi berubah sesuai langkah yang dilewati |
| 7 | Gerak sesuai kondisi, IK, hitbox, kruk, prostetik | `/bodysim paralyze waist` | Tangan dan kaki menapak di tangga dan blok tidak rata |
| 8 | Semua animasi TPP | `/bodysim anim <nama>` | Semua baris TPP "dites" |
| 9 | Semua animasi FPP, kamera, suara, HUD | `/bodysim anim <nama>`, H | Semua baris FPP "dites"; tiap efek bisa dimatikan |
| 10 | Darah, noda, jejak, dismemberment; off / ringan / penuh | `/bodysim gore full` | Default "ringan" |
| 11 | Jagal hewan, bangkai, alat, potongan, tag, API Java | `/bodysim carcass cow` | Mob mod lain bisa ditambah lewat JSON |
| 12 | Layar config, optimasi, uji jangka panjang | `/bodysim bench` | Laporan tick dari tahap 1 sampai 12 |

## Angka yang sudah ditentukan di permintaan

| Aturan | Nilai awal | Tahap |
|---|---|---|
| Gigitan sampai terinfeksi | 3 (config) | 5 |
| Zombie normal per area | 1-2 (config) | 5 |
| Zombie per gerombolan event | 5-8 | 5 |
| Setelah mati karena infeksi | mati; bangkit jadi zombie opsional | 5 |
| Gore | "ringan" | 10 |

## Risiko

- **Windows dan macOS.** Komputer ini cuma bisa membuat library Linux. Kamu minta fokus ke Linux dulu, jadi ini dikerjakan nanti. Tiga platform lain harus dibuat di mesinnya masing-masing atau di layanan build. Sampai itu ada, mod tidak berjalan di sana.
- **Mod lain.** Mob mod lain yang memakai model biasa dapat kerangka otomatis. Mob yang digambar GeckoLib untuk sementara jatuh sebagai satu bagian kaku, sampai GeckoLib dipasang.
- **Shader.** Sodium dan Iris dipakai untuk tes, tanpa shader pack, sesuai permintaanmu. Tampilan dengan shader pack karena itu tidak dicek.
- **Beban.** Batas jumlah ragdoll dan LOD sudah ditentukan dari hasil ukur, lihat `docs/tahap-2.md`.

## Pertanyaan terbuka

1. **Build Windows dan macOS**: lewat layanan build seperti GitHub Actions, atau komputer lain?
