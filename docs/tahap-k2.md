# Tahap K2: tanpa HP

Siapa pun yang punya data tubuh tidak lagi punya angka nyawa. Angka HP Minecraft selalu penuh dan hanya dipakai untuk mengakhiri hidup, di satu tempat (`Health.java`). Semua damage dan penyembuhan masuk ke tubuh. Mob dari mod lain tanpa data tubuh tetap memakai HP aslinya, dan ini ditulis sekali di log per jenis. Kalau Rust bermasalah, Minecraft mengambil alih, jadi mob tetap bisa mati.

## Apa yang membunuh tiap jenis tubuh

| Tubuh | Mati karena |
|---|---|
| Orang (pemain, villager, illager, witch) dan hewan | otak, jantung, darah habis, napas berhenti, organ gagal |
| Zombie | otak rusak (termasuk kepala hancur), kepala putus |
| Skeleton | tengkorak hancur, tulang leher putus, terlalu banyak tulang patah |
| Iron golem | inti di dada hancur (bisa diperbaiki dengan besi) |
| Slime, magma cube, snow golem | inti kena, atau massa tinggal sedikit; snow golem meleleh di air |
| Blaze, breeze | inti api rusak |
| Ender dragon, wither | otak, jantung, atau total damage; boss bar menunjukkan kondisi tubuh |

- Damage tanpa luka: tenggelam dan terjepit jadi kurang udara, racun jadi racun di darah, sisanya jadi beban ke seluruh tubuh yang sembuh sendiri dan baru membunuh kalau terus berlangsung.
- Pukulan tumpul tidak merusak organ lebih dari batas kekuatannya, kecuali ke kepala yang tengkoraknya sudah pecah. Jadi dipukul tangan 200 kali di badan tidak membunuh.
- Pukulan tumpul keras di kepala kadang memecahkan pembuluh di dalam tengkorak; korbannya mati sekitar 10 menit kemudian kalau tidak dioperasi.
- Jantung yang robek parah berhenti memompa.
- Dunia lama: HP yang kurang jadi beban tubuh yang sama besar, sekali saja.

## Aturan Minecraft yang dulu membaca HP

Sekarang yang dibaca adalah kondisi tubuh (satu mixin, `HealthReadMixin`).

| Aturan | Sekarang |
|---|---|
| Makan untuk kuda, llama, unta, serigala, kucing | makanan menyembuhkan tubuh; barang hanya terpakai kalau ada luka |
| Kawin kuda | hanya kalau tidak terluka |
| Witch minum ramuan, memilih ramuan lempar | dari kondisi tubuh sendiri dan target |
| Boss bar raid, wither, naga; retak golem; ekor dan suara serigala | turun sesuai kondisi |
| Jarak jatuh yang berani diambil mob dan creeper; shulker teleport; axolotl pura-pura mati | dari kondisi |
| Regenerasi, mode damai, makanan pemain | mengisi tubuh; kelaparan berhenti di batas biasanya |
| Naga yang hinggap terbang lagi setelah cukup terluka | dari kondisi |
| Skor `health` | kondisi dari 20 |
| Mooshroom dicukur, ikan atau axolotl masuk ember | lukanya ikut |

`/data` dan selector `nbt={Health:...}` masih melihat angka penuh. Villager di Minecraft tidak memperbaiki golem, hanya pemain.

## Pukulan tangan

Orang pingsan setelah sekitar 12 pukulan ke kepala atau 36 ke badan, mati setelah sekitar 50 ke kepala. Tengkorak zombie pecah setelah sekitar 20-25.

## Mob khusus

- Creeper punya kantong mesiu di dada; luka tajam atau peluru yang masuk dalam ke situ bisa menyalakannya. Tangan kosong tidak.
- Enderman yang hampir mati teleport menjauh.
- Ghast yang kantong gasnya robek turun pelan; phantom dan vex jatuh kalau sayap atau intinya rusak.
- Silverfish, endermite, lebah, kelelawar dan ikan kecil punya satu tempat vital.

## Boss

Pedang atau panah butuh pukulan sebanyak Minecraft biasa (naga 200 HP, wither 300 HP): naga 29 pedang ke kepala atau 73 ke badan, 17 atau 62 panah; wither 47 pedang. Wither di bawah separuh tetap kebal panah. Kristal menyembuhkan naga.

## Biaya

Mikrodetik, sesudah pemanasan, dibanding commit 5e48265.

| | satu pukulan | satu ronde |
|---|---|---|
| 100 hewan terluka | 33 (dulu 18) | 383 (dulu 974) |
| 200 hewan sehat | 17 (dulu 11) | 299 (dulu 594) |
| 30 mob berkelahi | 78 (dulu 45) | 726 (dulu 648) |

## Versi save

Semua yang ditulis mod ke dunia punya satu nomor format (sekarang 2; tanpa nomor berarti 0). Attachment menyimpan nomornya sendiri, tiap makhluk di datanya, dan dunia di `data/realhumancraft_format.txt`. Data lama naik lewat migrasi kecil, satu per langkah; langkah pertama memindahkan HP yang kurang jadi beban tubuh, sekali saja.

- Sebelum migrasi pertama sebuah dunia, dibuat cadangan `realhumancraft-backups/*.zip` di folder dunia (level.dat, playerdata, folder entities, file milik mod). Terrain tidak ikut. Paling banyak 3 disimpan. Cadangan dibuat saat dunia dibuka, sebelum server jalan.
- Kalau cadangan gagal, data lama tidak dimigrasi dan dicoba lagi saat dibuka berikutnya.
- Dunia dari versi mod yang lebih baru: ada peringatan, dibuatkan cadangan, nomornya tidak diturunkan.
- Data yang tidak bisa dibaca (atau dari versi lebih baru) disalin apa adanya ke `realhumancraft:kept` di data makhluknya.

## Salinan data tubuh

Sumbernya satu: attachment `injuries`, yang diubah oleh Rust. Semua penulis mengganti seluruh map, jadi cache bisa mengenali perubahan.

| Salinan | Sifat |
|---|---|
| data di klien | dibangun dari sumber lewat `Net` |
| `Net` (yang sudah dikirim ke tiap penonton) | cache pengiriman |
| `Gait`, `Limbs`, `Motion`, ragdoll, jasad, gambar kulit | dibangun ulang dari sumber |
| data yang dikirim ke thread Rust untuk makhluk jauh | hasilnya dibuang kalau sumber sudah berubah |
| hasil periksa (`exam`, dan `BodyScreen` untuk orang lain) | sengaja foto pada satu saat |
| tag ember ikan, potongan tubuh berupa barang | tempat simpan selagi tidak jadi makhluk |

Tidak ada salinan yang dihapus, karena tidak ada yang bisa beda diam-diam.

## Perangkat per sistem

`compute` (global) dan `compute_ragdolls`, `compute_skin` (AUTO = ikut global) di config klien, juga di layar config. `noCpuFallback` = kalau kartu grafis yang dipaksa gagal, sistem itu berhenti dengan pesan (ragdoll jadi animasi mati biasa, luka tidak dilukis). Semua berlaku tanpa restart.

| Sistem | Backend |
|---|---|
| ragdolls | CPU, GPU (wgpu), CUDA |
| skin (lukisan luka) | CPU, GPU (wgpu) |
| weight, fallen, vitals, actions, watches, network, mind, seen, motion, blood, hints, poses, gore, draw_blood, draw_ragdolls | hanya CPU |

Daftarnya satu: enum `Cost`; sistem baru yang bisa pakai GPU ditandai `true` di sana.

## Log dan profiler

- `logs/realhumancraft-perf.log`, file baru tiap sesi, 5 terakhir disimpan, paling besar 5 MB. Level `performanceLog`: OFF, SHORT (bawaan), DETAILED, VERY_DETAILED (tiap 1 detik).
- Beban GPU, suhu, dan clock hanya dari sysfs dan NVML; yang tidak tersedia ditulis "unknown".
- `/bodysim record` (30 detik), `/bodysim devices`, `/bodysim export`.
- Kalau sistem mod gagal: satu baris ringkas di log game, file lengkap `logs/realhumancraft-crash-*.txt`, satu baris untuk pemain.
- Tidak ada nama, chat, alamat, koordinat, atau path folder rumah.

## Config tanpa restart

Semua config klien, server, dan komputer berlaku langsung, kecuali:
- `ragdolls`, `exceptMobs`, `onlyMobs`: berlaku untuk kematian berikutnya; ragdoll yang sudah ada tetap sampai waktunya habis.
- `strongMemory`: dipakai saat komputer diukur berikutnya.

Tidak ada yang butuh restart.

## Satu badan untuk orang pertama dan ketiga

- Di orang pertama, badanmu sendiri digambar sekali, sama seperti yang dilihat orang lain. Lengan bawaan Minecraft mati. Kepala, topi, dan helm hanya disembunyikan dari kameramu.
- Benda di tangan digambar oleh Minecraft seperti biasa (bentuk, posisi, dan geraknya sama), lalu lengan badanmu ditaruh di tempat benda itu dengan IK. Benda dibawa sedikit ke dalam supaya utuh di layar, juga di jendela 4:3.
- Kamera berada di mata pada kepala itu. Arah pandang tetap dari mouse; bidikan tetap di tanda silang. Tinggi mata dan jangkauan di server tidak berubah.
- Melihat ke bawah: kaki digeser maju dan badan atas tetap di belakang (hanya gambar), jadi terlihat tangan, tepi dada, dan kaki. Saat merawat, badan atas mundur lebih jauh. Di tandu, kepala sedikit terangkat.
- Berenang: kalau tangan kosong, lengan mengikuti kayuhan.
- Peta digambar besar di depan mata.
- Opsi klien `firstPersonBody` (bawaan hidup). Mati = tangan dan kamera Minecraft. Ada mod First Person Model atau Real Camera: otomatis mati.
- Diuji: badan digambar 1 kali di orang pertama dan 1 di orang ketiga, 0 lengan bawaan. Waktu per gambar di komputer ini (tengah dari 3 sampel bergantian): 2,04 sampai 2,22 ms dengan badan, 1,52 sampai 1,79 ms dengan tangan Minecraft.
- Batas: ember dan perahu dihitung server dari mata, jadi bisa sedikit meleset dari tanda silang.

## Tes server yang dulu kadang gagal

- `whatTakesPeopleOffTheirFeet`: pasir kadang meretakkan kepala, lalu villager pingsan lebih lama dari waktu tunggu tes. Itu perilaku yang benar; tesnya yang salah menduga.
- `someoneAwakeLiesOnAStretcherAndGetsUp`: chunk kadang belum hidup, jadi tandu belum berdetak. Tes sekarang menunggu dulu.
- Masih kadang gagal saat komputer sibuk: `rustFindsAWay`, `costsCanBeRecordedAndExported`, `fistsKnockOutLongBeforeTheyKill`, `aCrowdStaysFast`, `zombiesGrabAndBite`, `specialBodiesBreakTheirOwnWay`.

## Belum
- `woodenDoorShutByRust` pernah gagal; 18 putaran tidak mengulanginya, sebabnya belum diketahui.
- Perilaku khusus dan angka pukulan belum dicoba di game dengan layar.
- Satu render FPP dan TPP: belum dicoba dengan shader Iris atau mod First Person Model terpasang, dan belum dicoba multiplayer.
- Belum dicoba: `noCpuFallback` dengan kartu yang benar-benar gagal; ringkasan crash dari error Java di tick.
