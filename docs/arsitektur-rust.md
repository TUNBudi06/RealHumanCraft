# Arsitektur kode Rust

Semua hitungan mod ada di `native/`. Java cuma menyiapkan data, memanggil Rust sekali per tick untuk banyak tubuh, lalu menampilkan hasilnya.

## Crate dan hubungannya

```
Java (NativeEngine) ──> ffi ──┬──> physiology ──> core
                              ├──> wounds ──────> core, gpu
                              ├──> ragdoll ─────> core, gpu
                              ├──> motion
                              ├──> blood
                              └──> cache
```

Panah berarti "memakai". `physiology`, `wounds`, `ragdoll`, `motion`, dan `blood` tidak saling kenal, jadi satu bagian bisa diubah tanpa menyentuh yang lain.

| Crate | Tugas | Isi |
|---|---|---|
| `core` | Yang dipakai bersama | `math` vektor dan putaran, `bodies` berat dan gerak tubuh, `wound` daftar jenis kerusakan dan darah yang keluar dari tiap luka |
| `wounds` | Akibat satu pukulan, dan lukanya di kulit | `hit` lapisan dan organ yang kena, `kinds` sifat tiap jenis pukulan, `bounds` ukuran bagian tubuh, `skin` menyusun sapuan kuas dan melukis di CPU, `skin.wgsl` melukis di GPU, `studio` mengatur antreannya |
| `physiology` | Yang terjadi pada tubuh seiring waktu | `body` urutan satu langkah, lalu satu file per hal: `wounds`, `blood`, `oxygen`, `mind`, `needs`, `poison`, `infection`, `death`. `organ` daftar organ, `vitals` urutan nilai tubuh, `tuning` semua angka setelan |
| `ragdoll` | Tubuh yang jatuh | `rig` menyusun badan, `solver` hitungan CPU, `gpu` dan `ragdoll.wgsl` hitungan GPU, `world` menyimpan semuanya dan membagi kerjanya |
| `motion` | Gerakan hidup di antara animasi | `mover` satu tubuh, `spring` pegas, `limbs` lutut, siku, dan tangan yang mencari sasaran, `tuning` semua angka |
| `blood` | Darah di luar tubuh | `drops` darah yang keluar dari luka dan jatuhnya, `stains` noda yang menyatu, melebar, mengering, dan tercuci, `tuning` semua angka |
| `gpu` | Semua kartu grafis | `card` mencari kartu, tiap kartu punya thread dan antrean sendiri, `device` menjalankan program di satu kartu dan memakai ulang buffernya, `schedule` membagi kerja menurut pilihan pemain dan kecepatan kartu, `cuda` (fitur cargo) menjalankan program yang sama lewat CUDA |
| `cache` | Data statis di disk | Menulis file terkompilasi dan membacanya lewat memory-map |
| `ffi` | Satu-satunya pintu dari Java | `lib` fungsi yang dipanggil Java, `panics` penahan error, `memory` penghitung RAM. Hasilnya file `rhc_native` yang ikut di dalam jar |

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
| Darah di luar tubuh | Partikel debu Minecraft saat kena pukul, tanpa noda |

Kartu grafis yang hilang di tengah jalan bukan panic: ragdoll langsung pindah ke CPU.

Cara mencoba: `/bodysim panic bodies`, `hits`, `vitals`, `skin`, `ragdolls`, `cache`, `motion`, atau `blood`.

## Aturan menulis

- Satu sistem satu modul, fungsi pendek, dan komentar pembuka yang menjelaskan isi file.
- Angka setelan ditaruh di file setelan. Tubuh sudah semua di `tuning.rs`. Di `wounds` dan `ragdoll` angkanya masih di bagian atas tiap file dan sebagian di dalam fungsi; dipindah bertahap waktu bagian itu disentuh.
- `ragdoll.wgsl`, `ragdoll.cu`, dan `solver.rs` harus diubah bersama (cara membuat ulang `ragdoll.ptx` ada di baris pertama `ragdoll.cu`), begitu juga `bodies.rs` dan `JavaEngine.java`. Ada tes yang membandingkan hitungan CPU dan GPU ragdoll.
- Sebelum disimpan, dari folder `native`: `cargo fmt`, `cargo clippy --all-targets`, dan `cargo test`, semuanya tanpa peringatan.
- Program GPU tidak boleh menyimpan larik besar di variabel sendiri: kartu memesannya untuk semua thread sekaligus, ratusan MB. Pakai buffer kerja (`Program.work`).
