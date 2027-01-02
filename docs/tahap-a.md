# Tahap A: pondasi

Daftar langkahnya ada di `docs/rencana-lanjutan.md`. Tiap langkah punya cara mencoba di sini. Pakai dunia Survival dengan cheat aktif, dan `/bodysim heal` di antara dua percobaan.

## A2: hati merah diganti, dunia lama aman

- **Siluet tubuh** di kiri hotbar menggantikan hati. Bagian yang nyeri berubah kuning, oranye, lalu merah, dan berkedip saat memburuk. Darah menetes di bagian yang berdarah, dan bagian yang putus menjadi gelap. Kalau tulang belakang putus atau kamu pingsan, bagian itu tidak terasa.
- **Tidak ada angka lagi** soal tubuhmu sendiri. F7 menampilkan yang kamu rasakan dengan kata-kata, lalu hasil pemeriksaan terakhir. Sampai ada dokter di tahap D, `/bodysim body` berlaku sebagai pemeriksaan.
- **Damage dan heal dari Minecraft atau mod lain** tetap diterjemahkan ke tubuh. Makan kenyang tidak mengisi HP.
- **Data tersimpan punya nomor versi.** Dunia dari tahap 5 terbaca tanpa perubahan. Dunia tanpa mod ini: HP yang kurang jadi luka umum, bar makanan jadi kebutuhan protein dan karbohidrat, efek racun masuk ke darah. Sekali saja, saat pertama masuk.

| Coba | Yang harus terjadi |
|---|---|
| `/bodysim hit left_forearm cut 5` | Lengan bawah kiri di siluet memerah dan menetes |
| `/bodysim hit left_forearm blunt 2` lalu F7 | Tertulis "agak nyeri", tanpa angka |
| `/bodysim body` lalu F7 | Hasil pemeriksaan lengkap muncul |
| `/bodysim amputate right_forearm` | Bagian itu gelap di siluet |

## A3: jam tangan

- **Tiga jam**: jam biasa (waktu saja, bocor kalau berenang lama), jam digital (waktu, detak jantung, langkah), dan smartwatch (juga oksigen dan suhu badan, bergetar kalau oksigen di bawah 90%, detak di atas 130, atau di bawah 45). Resepnya ada di buku resep dan tab kreatif "RealHumanCraft: Alat".
- **Dua pergelangan** di inventaris, di samping gambar tubuh. Klik kanan memasang jam di tangan yang bukan tangan utama, Shift + klik kanan di tangan satunya. Kalau mod Curios terpasang, dipakai slot "Pergelangan" milik Curios (dicoba dengan Curios 9.6.1). Jam di slot sendiri tidak pindah otomatis kalau Curios dipasang belakangan; lepas dulu.
- **Tombol B** melirik jam: lengan yang benar terangkat dan angkanya muncul di layar. Angkanya hanya tampil saat melirik atau saat jam memberi peringatan.
- Jam rusak kalau pergelangannya kena hantaman. Jam rusak tidak hilang, cuma mati, dan bisa diperbaiki dengan besi di landasan. Jam jatuh kalau lengannya putus atau pemakainya mati (kecuali `keepInventory`).

| Coba | Yang harus terjadi |
|---|---|
| `/give @s realhumancraft:smartwatch`, klik kanan, tekan B | Lengan kiri terangkat, layar jam muncul |
| Pakai smartwatch, `/bodysim set oxygen 70` | Jam bergetar dan menulis "OKSIGEN!" merah |
| `/bodysim hit left_forearm blunt 8` tiga kali | Kaca jam pecah, jam mati |
| `/bodysim amputate left_forearm` | Jam jatuh ke tanah |

Belum ada: smartwatch memanggil bantuan lewat radio darurat, karena radionya baru ada di bagian 37.

## A4: jenis tubuh

Tiap jenis tubuh rusak dengan caranya sendiri, dan semuanya bergerak lebih lambat kalau kakinya rusak.

- **Tulang** (skeleton dan sejenisnya): tidak berdarah dan tidak pingsan. Tulang retak, lalu lengan atau kaki yang patah terlempar kalau kena hantaman lagi. Senjatanya jatuh kalau tangannya lepas.
- **Logam** (iron golem): penyok, bunyi besi, lengan bisa copot. Klik kanan dengan besi batangan memperbaikinya sedikit demi sedikit, termasuk lengan yang copot.
- **Api** (blaze, breeze): apinya meredup saat terluka lalu menyala lagi. Air menyakitinya empat kali lebih kuat.
- **Lendir** (slime, magma cube): mengecil saat terluka lalu tumbuh lagi. Tebasan kuat memotong sebagian jadi slime kecil.
- **Mayat hidup** (zombie dan sejenisnya): tidak merasa sakit, tidak pingsan, darahnya gelap dan kental.
- Warna darah mengikuti makhluknya, misalnya enderman ungu.

| Coba | Yang harus terjadi |
|---|---|
| `/summon skeleton`, pukul lengannya dengan kapak beberapa kali | Pecahan tulang, lengan lepas, busurnya jatuh |
| `/summon iron_golem`, `/bodysim amputate left_upper_arm @e[type=iron_golem,limit=1]`, lalu klik kanan dengan besi batangan | Lengan pendek, lalu kembali utuh |
| `/summon blaze` lalu siram dengan air | Meredup dan berasap |
| `/summon slime ~ ~ ~3 {Size:2}` lalu tebas dengan pedang | Mengecil dan pecahannya jadi slime kecil |

Belum ada: kaki yang putus belum terlihat pada hewan berkaki empat dan villager. Lukanya tetap dihitung.

## A5: data yang dikirim dan disimpan

- **Hanya perubahan yang dikirim.** Nama seperti `chest.bleed` dikirim sekali saat masuk dunia, setelah itu cukup nomornya. Angkanya setengah ukuran biasa, dan perubahan yang tidak terlihat dilewati. Packet-nya tetap dikompresi Minecraft.
- **Pemain lain tidak menerima data pribadimu** seperti detak jantung, tekanan darah, dan gizi. Dari jarak lebih dari 48 blok yang dikirim cuma yang kelihatan (luka kulit, bagian putus, pingsan), tiap 2 detik.
- **Batas per pemain** 32 KB per detik, diatur di Aturan dunia. Tubuhmu sendiri selalu dikirim, yang dekat didahulukan, yang tertunda menyusul.
- **Luka di kulit** dikirim sebagai sekitar 10 byte per luka (tempat, jenis, ukuran), bukan gambar.

Hasil ukur: satu sapi luka selama 5 detik memakai 279 byte. Kalau semua datanya dikirim utuh tiap kali, 1.790 byte.

| Coba | Yang harus terjadi |
|---|---|
| `/bodysim net` | Pemakaian per sistem, batas, dan berapa kali ditunda. Di dunia sendiri hanya baris Tubuh yang terisi, karena sisanya tidak lewat jaringan |
| F7 | Baris "Data tubuh diterima" |
| `/bodysim data` | Jumlah pemain dan makhluk yang punya data, ukurannya, dan ukuran file mod di disk termasuk cadangan |
| `/bodysim data clean` | Data semua mob yang dimuat dihapus, pemain tidak disentuh |

Batas umur untuk mayat, riwayat pasien, dan noda darah dibuat bersama fiturnya, karena data itu belum ada.

## A6: cache di disk dan RAM

- **Kerangka dan anatomi dikompilasi sekali** ke folder game `realhumancraft/cache` (crate `rkyv`), lalu dibaca Rust lewat memory-map (`memmap2`). Kalau datapack atau versi mod berubah, filenya dibuat ulang sendiri. Folder itu aman dihapus.
- **Yang tidak dipakai tidak dimuat.** Anatomi satu jenis makhluk baru dibuat di RAM saat makhluk itu pertama kali terluka.
- **Data luka lebih kecil**: 40 nilai memakai 624 byte, sebelumnya 2.240.
- **Mob jauh** (lebih dari 48 blok dari semua pemain) dihitung tiap 2 detik, bukan tiap setengah detik.
- **Batas RAM** untuk luka makhluk 16 MB, diatur di Aturan dunia. Kalau lewat, makhluk yang paling lama tidak terluka sembuh sendiri. Data pemain tidak pernah dihapus.

| Coba | Yang harus terjadi |
|---|---|
| `/bodysim memory` | RAM Java, RAM Rust, luka makhluk, dan ukuran cache |
| Hapus folder `realhumancraft/cache` lalu buka dunia | Folder dibuat lagi, semuanya jalan seperti biasa |

Cache pathfinding, resep obat, dan klip animasi masuk ke rak yang sama saat fiturnya dibuat.

## A7: dua GPU bekerja bersamaan

- **Tiap kartu punya pekerja sendiri** di Rust, jadi mengirim dan menunggu GPU tidak lagi menahan game. Waktu tiap kartu diukur terus, dan yang melambat mendapat bagian lebih kecil.
- **Otomatis** memakai kartu yang tidak sedang menggambar game untuk ragdoll. Mulai 600 ragdoll dipakai dua-duanya. Di setelan mod ada juga: dua kartu dengan persentase sendiri, cuma iGPU, cuma dGPU, dan cuma CPU.
- **Kartu yang error** berhenti dipakai, dan kerjanya pindah ke kartu lain atau CPU di tick yang sama.
- **Batas memori video** 512 MB, bisa diatur. Sejak langkah A10 pemakaian sebenarnya 45 MB; sebelumnya diam-diam hampir 500 MB, dan panel tidak menghitungnya.
- **Luka di kulit** dilukis di luar thread game. Thread game sekarang terpakai 0,08 md per lukisan, sebelumnya 0,26 md.

Hasil ukur di laptop ini, dalam milidetik (terblokir / hasil kembali). CPU menahan game selama angkanya.

| Ragdoll | CPU | Intel | RTX 2050 | Berdua |
|---|---|---|---|---|
| 10 | 0,15 | 0,02 / 2,8 | 0,01 / 1,6 | 0,02 / 2,1 |
| 200 | 0,80 | 0,10 / 3,2 | 0,16 / 2,1 | 0,15 / 2,9 |
| 1000 | 3,44 | 0,42 / 4,6 | 0,36 / 8,4 | 0,55 / 4,1 |

Jadi dua kartu untuk satu pekerjaan baru menguntungkan kalau ragdollnya sangat banyak.

| Lukisan luka sekaligus | CPU | Intel | RTX 2050 |
|---|---|---|---|
| 1 | 0,13 | 0,75 | 0,38 |
| 16 | 1,20 | 5,16 | 3,32 |
| 64 | 4,66 | 9,98 | 10,00 |

Melukis luka di GPU kalah karena hasilnya harus dikirim balik. Mode otomatis melukis di CPU, dan GPU dipakai kalau kamu memilih satu kartu atau pembagian manual.

| Coba | Yang harus terjadi |
|---|---|
| `/bodysim gpu` atau F7 | Dua kartu dengan bagian kerja, waktu, kesibukan, dan memorinya |
| `/bodysim gpu bench` | Tabel seperti di atas untuk laptopmu |
| Setelan mod, Tempat hitung: Dua kartu, lalu bunuh 10 mob | Dua kartu tampil bekerja di F7 |

## A8: preset dan peringatan shader

- **Tiga preset** di setelan mod: Laptop ringan, Laptop sedang (bawaan), dan PC kuat. Preset mengatur jumlah ragdoll, lama ragdoll, batas memori video, dan seberapa sering luka dilukis ulang.

| Preset | Ragdoll | Detik | Memori video | Luka dilukis tiap |
|---|---|---|---|---|
| Laptop ringan | 12 | 10 | 128 MB | 12 tick |
| Laptop sedang | 40 | 30 | 512 MB | 5 tick |
| PC kuat | 150 | 90 | 1.024 MB | 2 tick |

- **Peringatan shader**: kalau shader pack menyala dan kartu yang menggambar game kurang kuat, muncul layar dengan tiga pilihan: matikan shader, tetap pakai, atau jangan tampilkan lagi. Tampil sekali tiap game dibuka.
- **Kartu disebut kuat** kalau memorinya minimal 6.000 MB (bisa diatur) dan lulus tes kecepatan singkat. RTX 2050 4 GB dan Intel di laptop ini terhitung tidak kuat.
- Selama shader menyala di kartu yang tidak kuat, efek mod otomatis lebih ringan.

| Coba | Yang harus terjadi |
|---|---|
| Setelan mod, Preset: PC kuat | Batas ragdoll dan memori video ikut berubah |
| Nyalakan shader pack | Layar peringatan tampil dengan nama kartumu |

**Belum dites dengan shader pack sungguhan**, karena kamu minta jangan pakai shader. Tesnya memakai status shader yang dipalsukan.

**Tips FPS:** di laptop ini Linux menggambar Minecraft dengan kartu Intel, bukan RTX 2050. Supaya RTX dipakai, isi "Wrapper command" di launcher dengan `prime-run`, atau pasang variabel `__NV_PRIME_RENDER_OFFLOAD=1` dan `__GLX_VENDOR_LIBRARY_NAME=nvidia`.

## A9: gerakan yang hidup

Crate Rust `motion` menghitung gerakan kecil untuk semua yang berbentuk manusia, di atas animasi yang sudah ada: napas, pindah berat badan, ayunan kepala dan lengan, siku dan lutut, pijakan kaki, dan tangan yang mencari panah. Daftarnya ada di `animations.md`. Biayanya 0,06 sampai 0,1 md per tick di komputer pemain, server tidak ikut menghitung.

| Coba | Yang harus terjadi |
|---|---|
| Berdiri diam, lihat dari F5 | Dada naik turun, sesekali pindah tumpuan |
| Lari lalu berhenti mendadak | Badan condong lalu kembali, lengan masih berayun, napas cepat |
| Lompat | Lutut menekuk saat mendarat |
| Berdiri di tepi slab | Satu kaki di atas, satu di bawah |
| `/bodysim embed arrow left_thigh`, tangan kosong | Tangan memegang panah di paha. Ganti `chest`, `belly`, atau `right_upper_arm` |
| `/bodysim hit left_upper_arm blunt 14`, lalu jalan | Lengan kiri menggantung lemas |

Tangan di FPP dan garis bidik tetap akurat: kamera hanya miring dan turun sedikit, tidak pernah berubah arah naik turun.

## A10: CUDA

- Hitungan ragdoll punya versi CUDA (`ragdoll.cu`, crate `cudarc`), dengan hasil yang dites sama dengan CPU dan jalur biasa.
- **Otomatis**: hanya untuk kerja berat (mulai 50 ragdoll bergerak). Keduanya bergantian mengerjakan ragdoll sungguhan sampai jelas mana yang lebih cepat, dan CUDA harus menang lebih dari 10%. Yang kalah melepas memorinya.
- Di setelan mod: CUDA otomatis, selalu, atau dimatikan, dan batas jumlah ragdollnya. Panel F7 menulis "(CUDA)" kalau sedang dipakai.
- Tanpa kartu NVIDIA, atau driver lebih tua dari CUDA 13.5, jalur biasa yang dipakai.

**Hasilnya di RTX 2050: CUDA tidak lebih cepat.** Waktu sampai hasil kembali, dalam milidetik (tiga kali ukur):

| Ragdoll | Jalur biasa | CUDA |
|---|---|---|
| 50 | 0,9 - 1,0 | 1,1 - 1,3 |
| 200 | 1,2 - 1,3 | 1,3 - 1,5 |
| 600 | 2,9 | 2,7 - 3,2 |
| 1000 | 7,8 - 8,3 | 7,4 - 7,5 |

Awalnya CUDA menang 15 sampai 27%. Saat mencari sebabnya ketahuan jalur biasa memesan hampir 500 MB memori video. Setelah itu diperbaiki, memorinya 45 MB dan kecepatannya menyamai CUDA; di kartu Intel jalur biasa jadi sekitar 40% lebih cepat. CUDA mungkin baru berguna untuk kerja berat lain di tahap F.

| Coba | Yang harus terjadi |
|---|---|
| `/bodysim gpu bench` | Kolom CUDA ikut tampil |
| Setelan mod: CUDA selalu, mulai dari 1 ragdoll, tempat hitung dGPU, lalu bunuh mob | "(CUDA)" di F7 |

## Hasil ukur akhir tahap A

| Yang diukur | Hasil | Target |
|---|---|---|
| Tambahan tick server, 20 pemain + 100 mob, semua terluka | 0,07 md rata-rata, 0,34 md di tick yang menghitung tubuh | 2 md |
| FPS dengan 100 mob di depan mata, kartu Intel | 218 | 60 |
| Sama, RTX 2050 | 276 | 60 |
| Sama, Intel dengan Sodium | 348 | 60 |
| FPS saat 40 ragdoll jatuh, Intel / RTX / Sodium | 198 / 262 / 431 | 60 |
| Memori video mod | 45 MB, 80 MB lagi kalau CUDA dipakai | 512 MB |
| RAM Java seluruh game / RAM Rust | 450 - 725 MB / di bawah 1 MB | - |

Dunia tesnya datar dan jendelanya kecil, jadi FPS di dunia biasa lebih rendah. Pemain tesnya buatan di satu komputer: kiriman jaringan ke 20 pemain sungguhan belum terukur.
