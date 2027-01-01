# Arsitektur kode Rust

Semua hitungan mod ada di `native/`. Java cuma menyiapkan data, memanggil Rust sekali per tick untuk banyak tubuh, lalu menampilkan hasilnya.

## Crate dan hubungannya

```
Java (NativeEngine) ──> ffi ──┬──> physiology ──> core, pace
                              ├──> wounds ──────> core, gpu, pace
                              ├──> ragdoll ─────> core, gpu, pace
                              ├──> motion ──────> pace
                              ├──> blood
                              ├──> gore
                              ├──> cache
                              └──> pace
```

Panah berarti "memakai". `physiology`, `wounds`, `ragdoll`, `motion`, dan `blood` tidak saling kenal, jadi satu bagian bisa diubah tanpa menyentuh yang lain.

| Crate | Tugas | Isi |
|---|---|---|
| `core` | Yang dipakai bersama | `math` vektor dan putaran, `bodies` berat dan gerak tubuh, `wound` daftar jenis kerusakan dan darah yang keluar dari tiap luka |
| `wounds` | Akibat satu pukulan, dan lukanya di kulit | `stance` letak tiap bagian tubuh menurut posenya, `hit` lapisan dan organ yang kena, `armor` yang ditahan armor, `kinds` sifat tiap jenis pukulan, `bounds` ukuran bagian tubuh, `skin` menyusun sapuan kuas (luka, noda, robekan, perban) dan melukis di CPU, `skin.wgsl` melukis di GPU, `studio` mengatur antreannya |
| `physiology` | Yang terjadi pada tubuh seiring waktu | `body` urutan satu langkah, lalu satu file per hal: `wounds`, `blood`, `oxygen`, `mind`, `needs`, `poison`, `infection`, `habit` (adrenalin dan latihan), `death`. `organ` daftar organ, `vitals` urutan nilai tubuh, `tuning` semua angka setelan |
| `mind` | Apa yang diputuskan mob | `zombie` indra dan pilihan, `group` gerombolan dan suasana hati, `path` langkah untuk zombie vanilla, `nav` kelas blok dan A*, `drive` menjalankan mob penuh (docs/tahap-k3.md), `tuning` semua angka |
| `gore` | Bentuk 3D potongan dan luka | `torn` ujung terbuka, `closed` ujung sembuh atau diperban, `digits` jari, `wound` luka berkedalaman, `site` anatomi tiap tempat potong, `field` kolom dan quad, `tuning` semua angka |
| `ragdoll` | Tubuh yang jatuh, di server dan di client | `rig` menyusun badan, `forces` otot yang sekarat, tangan yang memegang, air, dan tertimbun, `solver` hitungan CPU, `gpu` dan `ragdoll.wgsl` hitungan GPU, `world` menyimpan semuanya dan membagi kerjanya |
| `motion` | Gerakan hidup di antara animasi | `mover` satu tubuh, `spring` pegas, `limbs` lutut, siku, dan tangan yang mencari sasaran, `gait` seberapa cepat, tinggi, dan kuat dengan anggota yang tersisa, `hobble` pincang, melompat, kruk, dan merangkak, `fall` cara ambruk, `weak` sempoyongan, `work` tangan yang bekerja, `pose` ganti pose yang halus, `tuning` semua angka |
| `blood` | Darah di luar tubuh | `drops` darah yang keluar dari luka dan jatuhnya, `stains` noda yang menyatu, melebar, mengering, dan tercuci, `tuning` semua angka |
| `pace` | Prosesor dan pembagian waktu | `machine` mengenali inti, RAM, suhu, dan SIMD; `crew` semua thread pekerja dan satu thread belakang (`later`) untuk yang tidak mendesak; `wide` memilih AVX2 saat jalan; `budget` menentukan tingkat detail tiap sistem; `tuning` semua angka |
| `gpu` | Semua kartu grafis | `card` mencari kartu, tiap kartu punya thread dan antrean sendiri, `device` menjalankan program di satu kartu dan memakai ulang buffernya, `schedule` membagi kerja ke berapa pun kartu menurut pilihan pemain, kecepatan, suhu, dan kesibukannya, `health` menanyakan suhu dan kesibukan ke driver, `cuda` (fitur cargo) menjalankan program yang sama lewat CUDA |
| `cache` | Data statis di disk | Menulis file terkompilasi dan membacanya lewat memory-map |
| `ffi` | Satu-satunya pintu dari Java | `lib` fungsi yang dipanggil Java, `panics` penahan error, `memory` penghitung RAM, `later` hasil tubuh jauh yang dihitung di belakang, `bench` pengukur komputer. Hasilnya file `rhc_native` yang ikut di dalam jar |

- **Ragdoll dihitung dua kali:** server menentukan di mana tubuhnya berakhir dan apa yang dibentur, client menampilkan ragdollnya sendiri yang ditarik ke tempat yang sama.
- **Infeksi dan racun** adalah modul di `physiology`, bukan crate sendiri: keduanya mengubah nilai tubuh yang sama di setiap langkah.

## Kalau Rust error

Tidak ada pengganti di Java.

- **Library tidak bisa dimuat** (platform belum ada, file rusak): game berhenti saat mulai. Pesannya dua bahasa dan menyebut platform serta sebabnya.
- **Satu bagian panic atau menolak:**
  1. Setiap fungsi yang dipanggil Java lewat `guarded` di `panics.rs`. Panic ditahan di sana, Java menerima kode `-2`, dan Rust membuang keadaan bagian itu yang mungkin setengah jadi.
  2. Log mendapat pesan error lengkap sekali untuk satu rentetan, dan pemain satu pesan di chat.
  3. Bagian itu saja istirahat 1 detik, dua kali lebih lama tiap gagal lagi dalam semenit, paling lama 30 detik.
  4. Selama itu yang ia gerakkan menyimpan keadaan terakhirnya.

| Bagian | Selama istirahat |
|---|---|
| Pukulan | Disimpan dan diulang sesudahnya (sesudah panic dicoba sekali lagi seketika dulu). Hilang kalau dunia ditutup sebelum itu |
| Kondisi tubuh | Tidak berubah; obat dan makanan dicatat dan diberikan sesudahnya |
| Berat tubuh dan gaya jalan | Angka terakhir; tubuh yang belum pernah ditanya berjalan seperti sehat |
| Tindakan (pengobatan, operasi) | Menunggu |
| Mob di Rust | Berdiri diam, tetap milik Rust |
| Ragdoll | Diam di pose terakhir, lalu dibuat lagi dari pose itu |
| Luka di kulit, darah | Gambar dan noda terakhir; percikan baru menunggu |
| Tunggul potongan | Ujung rata sampai bentuknya bisa dihitung |
| Luka 3D, kotak kena, gerak dan gaya pegang | Tidak digambar atau tidak dijalankan |

Kartu grafis yang hilang di tengah jalan bukan panic: ragdoll langsung pindah ke CPU.

Cara mencoba: `/bodysim panic bodies`, `hits`, `vitals`, `skin`, `ragdolls`, `cache`, `motion`, `blood`, `budget`, `gore`, atau `mind`.

## Yang masih dikerjakan Java

Java adalah jembatan ke game: entity, event, jaringan, simpan, render, input, config, dan menerapkan jawaban Rust. Keputusan yang masih ada di Java atau di kode game:

- Jenis serangan dari sumber kerusakan, akibat sesudah Rust menjawab (armor, gigitan menularkan, tubuh terbelah berarti mati), dan kapan tubuh berarti mati bagi Minecraft.
- Syarat mulai dan batalnya tindakan, pegangan, gendong, lempar, dan tali.
- AI: hewan darat dan air yang hanya jalannya di Rust (irisan 6, 9, 10: perilakunya goal dan brain game), villager, fase ender dragon, mob yang diberi goal oleh mod lain, dan mob yang kamu pindah ke vanilla lewat perintah atau `rustAiVanillaKinds`.
- `Paths`: kalau Rust tidak menemukan jalan yang lebih dekat, pencarian game yang dipakai.
- Nyawa makhluk tanpa anatomi: angka Minecraft biasa.

## Thread, SIMD, dan waktu

- Hanya `pace::crew` yang membuat thread hitungan CPU. Jumlahnya inti fisik dikurangi dua, paling banyak delapan, atau angka dari pengaturan. Kerja kecil tetap di thread pemanggil karena membaginya lebih mahal.
- Yang tidak mendesak (tubuh jauh, lukisan luka di CPU) masuk `crew::later`: satu thread berprioritas rendah. Java mengambil hasilnya di putaran berikutnya. Kalau tubuhnya berubah sementara itu, hasil lama dibuang.
- `pace::wide` hanya dipakai di ragdoll dan motion. Di fisiologi, darah, dan luka AVX2 sudah diukur dan tidak lebih cepat.
- Sistem baru: tambah satu baris di `Cost.java` dengan jatah waktunya, bungkus kerjanya dengan `RealHumanCraft.timed`, dan pakai `Cost.X.pick(...)` untuk angka yang boleh turun. Panel performa menampilkannya sendiri. Rust tidak perlu diubah.

## Aturan menulis

- Satu sistem satu modul, fungsi pendek, dan komentar pembuka yang menjelaskan isi file.
- Angka setelan ditaruh di file setelan. Tubuh sudah semua di `tuning.rs`. Di `wounds` dan `ragdoll` angkanya masih di bagian atas tiap file dan sebagian di dalam fungsi; dipindah bertahap waktu bagian itu disentuh.
- `ragdoll.wgsl`, `ragdoll.cu`, dan `solver.rs` harus diubah bersama (cara membuat ulang `ragdoll.ptx` ada di baris pertama `ragdoll.cu`), begitu juga `skin.rs` dan `skin.wgsl`, `vitals.rs` dan `Vitals.KEYS`. Ada tes yang membandingkan hitungan CPU dan GPU ragdoll.
- Sebelum disimpan, dari folder `native`: `cargo fmt`, `cargo clippy --all-targets`, dan `cargo test`, semuanya tanpa peringatan.
- Program GPU tidak boleh menyimpan larik besar di variabel sendiri: kartu memesannya untuk semua thread sekaligus, ratusan MB. Pakai buffer kerja (`Program.work`).
