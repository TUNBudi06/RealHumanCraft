# Tahap K3: AI mob di Rust (irisan pertama: dasar dan zombie)

Keluarga zombie yang berjalan di darat (zombie, husk, zombie villager) sekarang dijalankan seluruhnya oleh Rust. Goal dan target goal vanilla mereka dicabut, termasuk yang ditambahkan mod lain; semuanya dikembalikan kalau jenis itu dipindah ke vanilla. Drowned dan zombified piglin masih vanilla.

## Pembagian kerja

| Bagian | Tempat |
|---|---|
| Kelas blok per section, A* | `native/mind/src/nav.rs` |
| Kapan mencari jalur, arah langkah, pintu, memberi jalan | `native/mind/src/drive.rs` |
| Pilihan perhatian (lihat, dengar, cium, gerombolan) | `native/mind/src/zombie.rs` (tahap 5, tidak berubah) |
| Mencabut goal, mengirim section dan posisi, menjalankan hasil, serangan, pintu, telur penyu | `RustAi.java` |
| Perubahan blok | `mixin/BlockChangeMixin.java` |

## Dunia yang dikenal Rust

- Satu byte per blok: jenis (4 bit) dan tinggi tabrakan dalam seperdelapan blok (4 bit). Jenisnya: kosong, padat, pagar/tembok/gerbang tertutup (1,5), pintu kayu tertutup, pintu besi, pintu/gerbang/trapdoor terbuka, bisa dipanjat, air, lava, berbahaya (api, magma, kaktus, semak berry, campfire, powder snow), anak tangga.
- Diambil dari tipe jalur game, tag, keadaan blok, dan bentuk tabrakan, jadi blok mod lain ikut.
- Section dikirim saat pertama dibutuhkan, paling banyak 48 per tick. Paling banyak 4096 section (16 MB), yang paling lama tidak dipakai dibuang. Chunk yang dilepas ikut dibuang. Setiap perubahan blok di section yang sudah dikirim langsung diteruskan. Yang belum dikirim dianggap tertutup.

## Jalur

- A* 3D: langkah naik 0,6, lompat 1,25, jatuh aman 3 blok, tidak memotong sudut, tidak menyerong di tepi.
- Yang tidak bisa berenang hanya masuk air dalam untuk keluar darinya. Lava dan blok berbahaya terlarang; di sebelahnya mahal.
- Paling banyak 1500 simpul per pencarian dan 18000 per tick. Sisanya menunggu; mob diurutkan dari yang terdekat ke pemain.
- Pencarian jalan di thread pekerja (`pace`), hasilnya diambil pada panggilan berikutnya sesuai urutan minta.
- Jalur dicari ulang kalau blok di jalurnya berubah, tujuan bergeser cukup jauh, atau 40 tick tanpa kemajuan.
- Kalau tujuan tidak terjangkau, mob berjalan ke titik terdekat lalu berhenti.

## Perilaku

- Pemain (yang terlihat) didahulukan, lalu villager, golem, dan anak penyu. Yang memukul dikejar, dan zombie menganggur di sekitarnya ikut.
- Sesudah 100 tick tidak terlihat, ia menuju tempat terakhir.
- Serangan lewat `doHurtTarget`, jadi ayunan tahap 7 tetap berlaku.
- Pintu kayu didobrak hanya di kesulitan sulit, oleh yang bisa mendobrak, dengan `mobGriefing` menyala, selama 240 tick.
- Yang tumbang, pingsan, dipegang, diikat, atau menyerah tidak digerakkan.
- Menganggur: sesekali jalan acak; mencari telur penyu dalam 6 blok.
- Bakar matahari, tenggelam jadi drowned, bala bantuan, pincang, dan merangkak tetap milik kode yang sudah ada.

## Jarak dan anggaran

Setiap tick dalam 32 blok dari pemain, setiap 3 tick sampai 64, setiap 20 tick di luar itu. Kalau anggaran `MIND` terlampaui, yang jauh dijarangkan dulu.

## Sakelar

- Config `rustAi` (semua) dan `rustAiKinds` (per jenis). Bawaan: menyala untuk zombie, husk, zombie villager.
- `/bodysim ai <mob> rust|vanilla`: pindah saat itu juga, target, posisi, dan luka tetap.
- `/bodysim ai debug`: percikan di sepanjang jalur dan satu baris di atas hotbar tentang mob yang dipandang (tujuan, keadaan, panjang jalur, simpul, waktu).
- Kalau Rust gagal untuk satu mob, ia pindah ke vanilla dengan satu baris log. `rustAi` juga butuh `zombieAi` menyala.
- `rustPaths` hanya berarti untuk zombie yang masih vanilla.

## Tes

- Rust: kelas blok dan jalur (`nav.rs`), mengikuti jalur, blok diubah, masukan ngawur (`drive.rs`), pemilih (`zombie.rs`).
- Game (`AiTests.java`): semua lintasan tes jalur ditambah kolam dalam, jurang, tangga, sudut tembok, dan kampung; lorong pintu besi dan pintu tertutup, kandang pagar, jurang, parit air dan lava yang harus berhenti; kelas blok; blok dipasang di jalur; sakelar; pintu didobrak di kesulitan sulit; tidak ada goal vanilla.
- Pembanding vanilla untuk lintasan baru tidak wajib lulus.

## Waktu tick

Server tes, 12 CPU logis, arena 64 x 64 dengan tembok, husk mengejar 8 villager, semua dengan detail penuh, 200 tick sesudah 100 tick pemanasan. Dua kali jalan, rata-rata dan terburuk dalam ms untuk satu tick server utuh.

| Husk | Vanilla | Rust | `RustAi.tick` |
|---|---|---|---|
| 100 | 4,2 sampai 4,4 (terburuk 11 sampai 18) | 1,8 sampai 2,1 (5 sampai 7) | 0,6 sampai 0,7 (3 sampai 5) |
| 300 | 6,9 sampai 7,2 (15 sampai 19) | 5,0 sampai 5,1 (10 sampai 13) | 1,1 sampai 1,2 (3) |
| 500 | 10,0 sampai 10,7 (18 sampai 23) | 7,7 sampai 8,0 (15 sampai 18) | 1,8 (2 sampai 3) |

Dijalankan dengan `RHC_AI_BENCH=1`. Server tes tick tanpa jeda, jadi waktu menunggu pekerja ikut terhitung.

## Yang belum ada

- Jalur kasar antar chunk. Tujuan jauh dicapai sepotong demi sepotong, dan labirin besar bisa membuat mob berhenti di jalan buntu.
- Mendatangi desa (`MoveThroughVillage`), menoleh ke pemain saat menganggur, memperingatkan lewat `HurtByTarget` persis seperti vanilla.
- Berenang, terbang, membuka pintu dengan tangan, dan lebar lebih dari satu blok.
- Penunggang dan tunggangan (tetap vanilla).
- Bentuk blok yang berbeda menurut posisi dipakai satu kelas per keadaan.
- Tes dua klien, dunia dengan mod worldgen, dan benchmark campuran jenis.
- Persepsi, ingatan, dan perencana yang lebih dalam dari permintaan: irisan ini memakai pemilih tahap 5.

## Jenis berikutnya

Skeleton (jaga jarak, cari lindungan), creeper, spider (memanjat), drowned (3D air), lalu tingkat penuh lainnya, lalu tingkat port (hewan).
