# Arsitektur kode Rust

Semua hitungan mod ada di `native/`. Java cuma menyiapkan data, memanggil Rust sekali per tick untuk banyak tubuh, lalu menampilkan hasilnya.

## Crate dan hubungannya

```
Java (NativeEngine) ──> ffi ──┬──> physiology ──┐
                              ├──> wounds ──────┼──> core
                              └──> ragdoll ─────┘
```

Panah berarti "memakai". `physiology`, `wounds`, dan `ragdoll` tidak saling kenal, jadi satu bagian bisa diubah tanpa menyentuh yang lain.

| Crate | Tugas | Isi |
|---|---|---|
| `core` | Yang dipakai bersama | `math` vektor dan putaran, `bodies` berat dan gerak tubuh, `wound` daftar jenis kerusakan |
| `wounds` | Akibat satu pukulan, dan lukanya di kulit | `hit` lapisan dan organ yang kena, `kinds` sifat tiap jenis pukulan, `bounds` ukuran bagian tubuh, `skin` melukis luka |
| `physiology` | Yang terjadi pada tubuh seiring waktu | `body` urutan satu langkah, lalu satu file per hal: `wounds`, `blood`, `oxygen`, `mind`, `needs`, `poison`, `infection`, `death`. `organ` daftar organ, `vitals` urutan nilai tubuh, `tuning` semua angka setelan |
| `ragdoll` | Tubuh yang jatuh | `rig` menyusun badan, `solver` hitungan CPU, `gpu` dan `ragdoll.wgsl` hitungan GPU, `world` menyimpan semuanya dan memilih CPU atau GPU |
| `ffi` | Satu-satunya pintu dari Java | `lib` fungsi yang dipanggil Java, `panics` penahan error. Hasilnya file `rhc_native` yang ikut di dalam jar |

- **Kode GPU masih di dalam `ragdoll`**, karena baru ragdoll yang memakainya. Di langkah A7, saat kulit juga dilukis di GPU, bagian umumnya dipindah ke crate sendiri.
- **Infeksi dan racun** adalah modul di `physiology`, bukan crate sendiri: keduanya mengubah nilai tubuh yang sama di setiap langkah.

## Kalau Rust error

1. Setiap fungsi yang dipanggil Java lewat `guarded` di `panics.rs`. Panic ditahan di sana, dan Java menerima kode `-2`.
2. Log mendapat pesan error lengkap dengan jejak fungsinya.
3. Hanya bagian yang rusak yang istirahat 30 detik, lalu dicoba lagi. Bagian lain jalan terus.
4. Pemain mendapat satu pesan singkat di chat.

| Bagian | Penggantinya selama istirahat |
|---|---|
| Berat tubuh, pukulan, kondisi tubuh | Hitungan cadangan yang lebih sederhana di Java |
| Luka di kulit | Tidak dilukis, tapi tetap dihitung |
| Ragdoll | Animasi mati dan pingsan biasa |

Kartu grafis yang hilang di tengah jalan bukan panic: ragdoll langsung pindah ke CPU.

Cara mencoba: `/bodysim panic bodies`, `hits`, `vitals`, `skin`, atau `ragdolls`.

## Aturan menulis

- Satu sistem satu modul, fungsi pendek, dan komentar pembuka yang menjelaskan isi file.
- Angka setelan ditaruh di file setelan. Tubuh sudah semua di `tuning.rs`. Di `wounds` dan `ragdoll` angkanya masih di bagian atas tiap file dan sebagian di dalam fungsi; dipindah bertahap waktu bagian itu disentuh.
- `ragdoll.wgsl` dan `solver.rs` harus diubah bersama, begitu juga `bodies.rs` dan `JavaEngine.java`. Ada tes yang membandingkan hitungan CPU dan GPU ragdoll.
- Sebelum disimpan, dari folder `native`: `cargo fmt`, `cargo clippy --all-targets`, dan `cargo test`, semuanya tanpa peringatan.
