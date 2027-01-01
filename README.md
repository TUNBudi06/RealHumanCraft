# RealHumanCraft

Mod Minecraft (NeoForge 1.21.1) dengan simulasi tubuh manusia: ragdoll untuk semua mob, luka per bagian tubuh, organ, darah, infeksi, racun, cacat permanen, dan jam tangan yang membaca detak jantung. Hitungannya dikerjakan library Rust.

*A Minecraft mod (NeoForge 1.21.1) that simulates the human body. The heavy work runs in a Rust library.*

**Status:** pondasi, animasi dasar, optimasi, ragdoll, gerak tubuh, serta gore dan efek 3D selesai, masih dikembangkan. Library Rust baru tersedia untuk Linux x64, dan mod tidak berjalan tanpanya: di sistem lain game berhenti saat mulai dengan pesan yang menyebut platform dan sebabnya.

## Membangun

Perlu Java 21 dan Rust.

```
./gradlew build
```

Hasilnya satu file jar di `build/libs`. Taruh di folder `mods` bersama NeoForge 21.1.268 atau yang lebih baru.

## Mencoba

`/bodysim` berisi semua perintah tes, F7 menampilkan panel info. Cara mencoba tiap fitur ada di [docs/tahap-6-medis.md](docs/tahap-6-medis.md), [docs/tahap-5-zombie.md](docs/tahap-5-zombie.md), [docs/tahap-4-gore.md](docs/tahap-4-gore.md), [docs/tahap-3-ragdoll-tubuh.md](docs/tahap-3-ragdoll-tubuh.md), [docs/tahap-2-optimasi.md](docs/tahap-2-optimasi.md), [docs/tahap-1-animasi.md](docs/tahap-1-animasi.md) dan [docs/tahap-a.md](docs/tahap-a.md), daftar animasi di [docs/animations.md](docs/animations.md), dan rencana berikutnya di [docs/prompt-gabungan.md](docs/prompt-gabungan.md).

## Lisensi

Boleh dipakai, diubah untuk diri sendiri, dan dikirim perbaikannya lewat pull request. **Tidak boleh** diganti namanya, dijual, atau diunggah ulang. Lengkapnya di [LICENSE](LICENSE).
