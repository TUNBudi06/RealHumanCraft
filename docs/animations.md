# Daftar animasi

Aturan: fitur tanpa baris "jadi" atau "dites" di sini belum boleh dianggap selesai.
Status: `belum`, `jadi`, `dites`. Kalau FPP dan TPP berbeda, ditulis terpisah, misal `TPP jadi`.
Durasi dalam detik adalah **perkiraan awal**, disetel lagi saat animasinya dibuat. "Loop" berarti terus berulang selama kondisinya ada.
Kolom T = tahap saat animasi pertama kali dibutuhkan.
Baris T3 dan T4 berlaku untuk pemain: file gerakannya ada di `src/main/resources/assets/realhumancraft/player_animations/`, dan FPP memakai file yang sama dengan TPP. Mob masih memakai reaksi kena hit bawaan Minecraft.
Gerakan pemain T5 dibuat di Blockbench (`art-source/player_stage5.bbmodel`), gerakan tahap A di `art-source/player_stageA.bbmodel`.

**Masih kaku atau kurang pas:**
- Panah di betis tidak bisa dijangkau tangan, jadi tangannya hanya menunjuk ke sana.
- FPP saat memegang panah di perut atau kaki: tangannya di luar layar, yang terlihat ujung bahu. Saat mencabutnya sudah terlihat.
- Kantong infus menembus sedikit punggung tangan yang mengangkatnya.
- Membantu pemain pingsan yang tergeletak belum pernah dites dengan dua orang.
- Tangan hanya mengikuti letak panah. "Pegang luka" masih selalu ke perut.
- Saat memasang armor, bagian yang dipasang tidak terlihat di tangan; ia muncul di badan di akhir gerakan.
- Orang tanpa lengan dan kaki mendorong badan ke depan, tidak berguling ke samping.
- CPR ke pemain sungguhan baru dites di tes server; gambarnya diambil dengan villager.

Pingsan tampil sebagai ragdoll; file `faint` dipakai kalau ragdoll atau Rust mati. Lengan hilang di TPP terlihat sebagai lengan yang terpotong.

Langkah interaktif di layar tubuh (tahap 6): selama pemain mengerjakannya, gerak kerja yang sama berjalan lalu bolak-balik di bagian tengahnya (`Works.Work.time`), dan setelah langkah selesai diteruskan sampai akhir. Animasi di layar (perban melilit, torniket diputar, jahitan, jarum, panah ditarik) digambar 2D oleh `Steps.java`. Status: jadi; difoto, gerak bolak-baliknya belum dilihat sebagai video.

## Gerakan prosedural (dihitung Rust, crate `motion`)

Ditambahkan di atas semua animasi lain, untuk pemain dan mob berbentuk manusia (zombie, skeleton, piglin, dan sejenisnya).

| Nama | FPP/TPP | Pemicu | Status |
|---|---|---|---|
| Napas, lebih cepat setelah lari atau kurang oksigen | FPP + TPP | Selalu | dites |
| Pindah berat badan dan lirikan kecil, acak per orang | TPP | Berdiri diam | dites |
| Badan condong saat lari, berhenti, dan belok | FPP + TPP | Bergerak | dites |
| Kepala dan lengan tertinggal lalu berayun | FPP + TPP | Gerakan mendadak | dites |
| Lengan lemas menggantung dan berayun | TPP | Lengan patah atau ototnya robek | dites |
| Siku dan lutut menekuk, langkah menapak tanah | TPP | Jalan, lari, lompat | dites |
| Lutut meredam pendaratan | FPP + TPP | Mendarat | dites |
| Kaki menapak beda tinggi | TPP | Berdiri di tepi slab atau tangga | dites |
| Tangan memegang panah di tempatnya | FPP + TPP | Panah menancap, tangan kosong | dites |

## Item medis (tahap 1.3)

Tangan, alat, dan jarum dihitung Rust dari waktu saja (`native/motion/src/work.rs`), jadi FPP, TPP, dan server selalu sama. Postur badannya dari Blockbench (`treat_arm`, `treat_body`, `treat_leg`, `treat_other` di `art-source/player_stageB.bbmodel`), alatnya dari `syringe`, `epinephrine`, `drip_bag`, dan `bandage.bbmodel`. Efek masuk sedikit demi sedikit; kalau diserang, bergerak, atau ganti barang, sisanya tidak masuk. Lama tiap orang berbeda sedikit.

| Item | Tahapan | Tempat | Detik | FPP/TPP | Ke diri / orang lain | Status |
|---|---|---|---|---|---|---|
| Pereda nyeri | buka tutup, arahkan, tusuk, tekan pelan, tahan, cabut, usap | otot lengan atas | 4.8 | FPP + TPP | dites / dites (villager) | dites |
| Booster | sama | lemak perut | 4.8 | FPP + TPP | dites / jadi | dites |
| Epinefrin | buka tutup, ayun, tekan, tahan, cabut, usap | paha luar, tembus celana | 3.3 | FPP + TPP | dites / jadi | dites |
| Infus dan kantong darah | tusuk, angkat kantong, tunggu habis, turunkan, cabut | lipatan siku | 9.5 | FPP + TPP | dites / dites (domba) | dites |
| Perban | 4 putaran, ikat dengan dua tarikan | luka terparah | 6 | FPP + TPP | dites / jadi | dites |
| Lepas perban lama | dibuka pelan, lalu dipasang yang baru | sama | 3.3 | FPP + TPP | dites / jadi | dites |
| Cabut benda | genggam, 2-6 tarikan pelan sambil tahan napas, keluar, tekan luka | tempat benda | 1.7 + dalamnya | FPP + TPP | dites / jadi | dites |

Bagian bisa dipilih (layar tubuh atau bidikan, tahap 6): gerak tangan menuju bagian yang dipilih (`Works.spot`, semua bagian badan manusia). Diri sendiri: lengan memakai `treat_arm`, paha dan betis `treat_leg`, sisanya `treat_body`; orang lain `treat_other` (berdiri), atau `treat_leg` (berlutut) untuk kaki, atau kalau ia rebah di tanah atau pendek. Pada makhluk bukan manusia tangan menuju kira-kira tingginya. FPP dan TPP memakai satu sumber. Yang difoto: torniket ke paha villager dan empat gerak tahap 6 (lengan sendiri, dada pasien); bagian lain belum dilihat satu per satu. Membidik paha atau betis sendiri dari FPP masih lemah: tangan sering di tepi bawah layar.

Menjangkau orang lain (semua kerja kecuali gergaji): seluruh badan penolong yang digambar diputar ke arah luka dan bergeser maju sampai sekitar 0,65 blok di awal, kembali di akhir; kalau tangannya masih kurang, badan membungkuk (paling banyak sedikit untuk orang berdiri). Wajah penolong tidak boleh lebih dekat dari 2 piksel ke kulit orang yang ditolong, dan kerja yang pendek membungkuk serta bergeser lebih sedikit supaya tidak menyentak. Posisi asli di server tetap; badan tidak menembus blok, dan mata FPP ikut maju. Untuk kerja di kepala pasien yang rebah, kedua lengannya diletakkan sepanjang badan dan wajahnya diputar menghadap atas. Pada pasien yang rebah, kerja ada di sisi anggota badan yang menghadap ke atas dan ke penolong (atau di luka aslinya kalau terlihat), dan lengan atau kakinya ditarik sedikit ke arah penolong. Akibatnya tangan belum selalu sampai: pada 1 blok selisih terburuk 5-8 piksel (biasanya di bawah 4), dan makin jauh makin kurang, terutama torniket (kerja paling pendek). Belat dan torniket: tongkat putarnya kelihatan di tangan yang memutar. Perban di lengan sendiri: gulungannya kecil, di balik lengan, dengan pita ke luka. Yang difoto: bidai dan suntik pada orang berdiri, jahit dan operasi pada pasien di meja, perban dan torniket pada diri sendiri, antiseptik, masker, dan cabut panah pada orang lain. Masih lemah: operasi perut yang tertutup lengan pasien, dan tangan yang berhenti sebelum sampai.

## Darah dan bentuk luka (tahap 1.4)

Tetesan dan noda dihitung Rust (`native/blood`) dari darah yang benar-benar keluar dari tubuh, bentuk luka di kulit dilukis `native/wounds`. Gambar nodanya dibuat di VectorCraft (`art-source/blood.vectorcraft`). Noda hanya ada di komputer masing-masing pemain.

| Nama | FPP/TPP | Pemicu | Yang terlihat | Status |
|---|---|---|---|---|
| Semburan arteri | FPP + TPP | Arteri robek | Berdenyut ikut detak jantung, melemah saat darah menipis | dites |
| Aliran vena | FPP + TPP | Luka dalam | Mengalir rata | dites |
| Rembesan luka kecil | FPP + TPP | Luka dangkal | Menetes sesekali | dites |
| Darah dari bekas putus | FPP + TPP | Bagian tubuh putus | Menyembur lalu melemah | dites |
| Percikan pukulan | FPP + TPP | Kena benda tajam, panah, ledakan | Searah pukulan, lebih banyak kalau dalam | dites |
| Berhenti saat jantung berhenti | TPP | Mati | Tinggal merembes sebentar | dites |
| Genangan | FPP + TPP | Darah jatuh di blok | Menyatu, melebar, terpotong di tepi blok | dites |
| Mengalir di dinding | FPP + TPP | Darah kena dinding | Turun pelan lalu berhenti | dites |
| Mengering | FPP + TPP | Waktu | Menggelap jadi cokelat | dites |
| Tercuci | FPP + TPP | Hujan, air | Memudar pelan, di air cepat | dites (hujan) |
| Perban di kulit | FPP + TPP | Diperban | Lilitan, darah merembes lewat, melorot kalau tua | dites |
| Memar berubah warna | FPP + TPP | Pukulan tumpul, waktu | Merah, ungu, hijau, kuning, hilang | dites |
| Derajat luka bakar | FPP + TPP | Api | Merah, melepuh, gosong | dites |
| Luka tembus | FPP + TPP | Proyektil tembus | Lubang masuk kecil, keluar robek | dites (cuma lukisannya, belum ada senjata api) |

## Gerak dan postur

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Jalan normal | FPP + TPP | Jalan, tubuh sehat | loop | ya | 7 | dites (prosedural) |
| Pincang kiri | FPP + TPP | Kaki kiri luka | loop | ya | 7 | dites |
| Pincang kanan | FPP + TPP | Kaki kanan luka | loop | ya | 7 | dites |
| Nyeret kaki | FPP + TPP | Kaki patah | loop | ya | 7 | dites |
| Bungkuk pegang perut | FPP + TPP | Luka perut | loop | ya | 7 | jadi, lewat Pegang luka |
| Lengan lemas kiri/kanan | FPP + TPP | Lengan patah atau lumpuh | loop | ya | 7 | dites |
| Lompat satu kaki | FPP + TPP | Satu kaki hilang tanpa kruk | loop | ya | 7 | dites |
| Jalan pakai kruk | FPP + TPP | Memegang kruk | loop | ya | 7 | dites |
| Jalan dengan prostetik kaki | FPP + TPP | Memakai kaki palsu | loop | ya | 7 | belum |
| Merangkak pakai tangan | FPP + TPP | Kedua kaki hilang | loop | ya | 7 | dites |
| Merangkak kaki diseret | FPP + TPP | Lumpuh pinggang ke bawah | loop | ya | 7 | dites |
| Merangkak tanpa tangan | FPP + TPP | Lengan dan kaki hilang | loop | ya | 7 | dites |
| Guling | FPP + TPP | Lengan dan kaki hilang, ke samping | loop | ya | 7 | jadi: mendorong badan, tidak berguling |
| Naik tangga/blok sesuai kondisi | FPP + TPP | Beda tinggi pijakan | loop | ya | 7 | dites |
| Naik turun tangga blok, kaki di anak tangga, 8 cara | FPP + TPP | Di setengah bawah tangga sambil jalan | loop | ya | 7 | ditulis, belum dicek di game |
| Naik turun ladder, sulur, scaffolding, 8 cara, 10 variasi diam | FPP + TPP | Di blok yang bisa dipanjat | loop | ya | 7 | ditulis, belum dicek di game |
| Tergelincir di ladder, menggantung satu tangan | FPP + TPP | Satu tangan lepas (slip.rs) | sampai pegangan lagi atau jatuh, paling lama 2,5 | ya | 7 | ditulis, belum dicek di game |
| Jatuh dari ladder atau terjungkal di tangga | 3D ragdoll | Lepas pegangan, tersandung anak tangga | sampai diam | ya | 7 | ditulis, belum dicek di game |
| Cabut paksa anggota tubuh, IK penuh (`hold.rs` act TORE): kedua tangan dikunci ke bagian korban, tarik lurus, puntir, atau kaki menahan badan korban, bergantian | FPP + TPP | roda G saat memegang orang, pilih "Cabut ..." | 0.7 per tarikan | ya | 7 | ditulis, dites tanpa lompatan di Rust, belum dicek di game |
| Anggota putus di tangan, terlempar ke belakang (`tear_rip`) | FPP + TPP | tarikan terakhir cabut paksa | 0.68 | ya | 7 | ditulis, dites batas gerak, belum dicek di game |
| Korban melawan saat dicabut, IK (`hold.rs`): lengan yang ditarik terulur, tangan lain mendorong, punggung melengkung, badan menyentak; anggota meregang keluar dan bergetar | TPP (dan FPP korban) | dicabut paksa | 0.7 per tarikan | ya | 7 | ditulis, dites tanpa lompatan di Rust, belum dicek di game |
| Zombie buta di matahari tersandung (`stagger`, sedikit terdorong ke samping) | TPP | zombie buta di sinar matahari langsung sambil berjalan | 0.6 | tidak | 6 | dites di server |
| Zombie menutup muka dan mundur dari cahaya (`zombie_cover_face`) | TPP | tersorot senter UV atau dekat api biru | 1.0 | tidak | 6 | ditulis, dites batas gerak dan di server, belum dicek di game |
| Zombie meraba-raba saat buta (`zombie_grope`) | TPP | masih silau sesudah cahaya hilang, atau buta di matahari | 1.2 | tidak | 6 | ditulis, dites batas gerak dan di server, belum dicek di game |
| Memegang senter UV yang menyala: lengan lurus mengikuti arah pandang, sorot ungu tipis dan titik di tempat kena | FPP + TPP | klik kanan senter | terus | tidak | 5 | ditulis, belum dicek di game |
| Korban meronta saat ditarik | TPP | Tiap tarikan | 0.4 | ya | 7 | memakai reaksi hit_left_arm/hit_right_arm |
| Zombie berlutut mengerumuni dan menggigit tubuh yang jatuh | TPP | Orang jatuh di antara zombie (feast.rs) | loop selama masih ada | ya | 7 | ditulis, belum dicek di game |
| Tubuh meronta lalu meringkuk lalu lemas saat dimakan | 3D ragdoll | Sedang dimakan hidup-hidup | sampai lepas atau mati | ya | 7 | ditulis, belum dicek di game |
| Serang dan mining satu lengan | FPP + TPP | Klik kiri, satu lengan hilang | 0.5 | ya | 7 | dites |
| Tendang | FPP + TPP | Klik kiri, kedua lengan hilang | 0.6 | tidak | 7 | dites |
| Dorong pakai badan | FPP + TPP | Klik kanan, kedua lengan hilang | 0.6 | tidak | 7 | dites |
| Jalan masa pemulihan | FPP + TPP | Setelah operasi kaki | loop | ya | 7 | belum |

## Ragdoll dan tubuh (tahap 3)

Yang bertanda *prosedural* dihitung Rust. Sisanya dibuat di Blockbench (`art-source/player_stage3.bbmodel`).

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Berlutut lalu ambruk (prosedural) | FPP + TPP | Mati atau pingsan karena darah habis | 1.8-2.1 | tidak | 3 | dites |
| Terhuyung mundur (prosedural) | FPP + TPP | Kena hantaman di dada | 1.0-1.2 | tidak | 3 | dites |
| Kaki mendadak lemas (prosedural) | FPP + TPP | Tulang belakang putus | 0.3 | tidak | 3 | dites |
| Memegang luka, meringkuk, kejang, meronta (ragdoll) | FPP + TPP | Sekarat menurut sebabnya | sampai 2.5 | tidak | 3 | dites |
| Terjatuh dan bangun lagi (ragdoll) | FPP + TPP | Kaki kena saat lari, pukulan keras, ledakan, tersandung | 0.7-8 | tidak | 3 | dites |
| Terlempar dari kendaraan, jatuh dari kasur (ragdoll) | FPP + TPP | Tabrakan, demam atau mimpi buruk | 0.7-8 | tidak | 3 | jadi |
| Menyeret tubuh | FPP + TPP | G di dekat tubuh yang lemas | loop | ya | 3 | dites |
| Memanggul tubuh | FPP + TPP | G sekali lagi | loop | ya | 3 | dites |
| Melempar tubuh | FPP + TPP | G memanggul, lalu klik kiri | 0.7 | tidak | 3 | dites |
| Menangkap orang yang jatuh | FPP + TPP | G tepat setelah ia ambruk | 1.7 | ya | 3 | dites |
| Berenang sambil menarik korban | FPP + TPP | G di air | loop | ya | 3 | dites |
| Hantaman tertahan armor | FPP + TPP | Kena di bagian yang berarmor | 0.4 | ya | 3 | dites |
| Perisai menahan hantaman berat (kiri / kanan) | FPP + TPP | Menangkis pukulan keras | 0.5 | ya | 3 | dites |
| Memeriksa dengan stetoskop (prosedural) | FPP + TPP | Klik kanan orang atau mayat | 5.5 | ya | 3 | dites |
| Arwah keluar dari tubuh | FPP + TPP | Memilih Gentayangan | 2 | tidak | 3 | dites |
| Arwah melayang | FPP + TPP | Selama gentayangan | loop | ya | 3 | dites |
| Arwah kembali ke tubuh | FPP + TPP | Dihidupkan lagi | 1.3 | tidak | 3 | dites |
| Bangun setelah dihidupkan, memegang dada | FPP + TPP | Setelah berdiri lagi | 4.0 | ya | 3 | dites |
| CPR | FPP + TPP | Jongkok, klik kanan mayat, tangan kosong | 8.5 | ya | 3 | dites (villager) |
| Pasang helm / baju / celana / sepatu | FPP + TPP | Armor masuk slot | 1.5 / 3.2 / 2.8 / 2.4 | tidak | 3 | dites |
| Lepas helm / baju / celana / sepatu | FPP + TPP | Armor keluar slot | 60% dari memasang | tidak | 3 | jadi, gerakannya sama |
| Mencuci pakaian di kuali | FPP + TPP | Tangan kosong, klik kanan kuali berisi air | 4.5 | ya | 3 | dites |
| Menjahit robekan | FPP + TPP | Klik kanan dengan benang | 5.5 | ya | 3 | dites |
| Uap napas ikut irama dada (prosedural) | FPP + TPP | Selama bernapas, jelas di tempat dingin | loop | - | 3 | dites |
| Kaku mayat (ragdoll) | TPP | Mayat berumur 1-25 menit | - | - | 3 | dites (tes server) |

## Reaksi dan kondisi tubuh

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Kena hit: kepala | FPP + TPP | Hit di kepala | 0.6 | ya | 3 | dites |
| Kena hit: dada | FPP + TPP | Hit di dada | 0.6 | ya | 3 | dites |
| Kena hit: perut | FPP + TPP | Hit di perut | 0.65 | ya | 3 | dites |
| Kena hit: lengan kiri | FPP + TPP | Hit di lengan kiri | 0.58 | ya | 3 | dites |
| Kena hit: lengan kanan | FPP + TPP | Hit di lengan kanan | 0.58 | ya | 3 | dites |
| Kena hit: kaki kiri | FPP + TPP | Hit di kaki kiri | 0.58 | ya | 3 | dites |
| Kena hit: kaki kanan | FPP + TPP | Hit di kaki kanan | 0.58 | ya | 3 | dites |
| Oleng menabrak benda yang bisa bergeser (mayat, potongan, orang tergeletak, mob, item): memakai "Kena hit: kaki kiri/kanan" acak, langkah melambat; bendanya yang terdorong | FPP + TPP | Kaki menabrak sambil berjalan atau lari | 0.5 | ya | K1 | jadi, pemain saja; villager dan zombie cuma melambat |
| Terhuyung kena ledakan | FPP + TPP | Ledakan dekat | 1.35 | tidak | 3 | dites |
| Terbakar, menepuk api | FPP + TPP | Kena api atau lava | loop | ya | 3 | dites |
| Jatuh keras dan kaki patah | FPP + TPP | Jatuh dari ketinggian | 1.6 | tidak | 3 | dites |
| Anggota tubuh putus | FPP + TPP | Dismemberment | 1.7 | tidak | 4 | dites |
| Sempoyongan | FPP + TPP | Darah rendah | loop | ya | 4 | dites |
| Berlutut lemas | FPP + TPP | Darah sangat rendah | loop | ya | 4 | dites |
| Jatuh pingsan | FPP + TPP | Darah, oksigen, atau nyeri lewat ambang | 1.8 | tidak | 4 | dites |
| Terbaring pingsan | FPP + TPP | Selama pingsan | loop | tidak | 4 | dites |
| Bangun dari pingsan | FPP + TPP | Kondisi membaik atau adrenalin | 2.5 | tidak | 4 | dites |
| Transisi mati ke ragdoll | FPP + TPP | Mati | 0.2 | tidak | 2 | dites |
| Ragdoll ke bangun | TPP | Pingsan selesai | 1.0 | tidak | 4 | dites |
| Batuk darah | FPP + TPP | Paru luka | 1.5 | ya | 4 | dites |
| Sesak napas | FPP + TPP | Oksigen rendah | loop | ya | 4 | dites |
| Gemetar shock | FPP + TPP | Shock | loop | ya | 4 | dites |
| Gemetar demam | FPP + TPP | Infeksi | loop | ya | 5 | dites |
| Gemetar kurang tidur | FPP + TPP | Kurang tidur | loop | ya | 4 | dites |
| Pegang luka | FPP + TPP | Luka aktif, tangan kosong | loop | ya | 4 | dites |
| Tangan berdarah | FPP | Luka lengan atau menyentuh luka | loop | ya | 5 | dites |
| Overdosis, napas lambat | FPP + TPP | Pereda nyeri berlebihan | loop | tidak | 6 | belum |
| Bagian mati rasa karena torniket | FPP + TPP | Torniket terlalu lama | loop | ya | 6 | belum |

## Makan, minum, tidur

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Makan saat luka | FPP + TPP | Pakai makanan | 1.6 | ya | 4 | dites |
| Makan satu tangan | FPP + TPP | Pakai makanan, lengan cedera | 2.2 | ya | 4 | dites |
| Minum saat luka | FPP + TPP | Pakai minuman | 1.6 | ya | 4 | dites |
| Minum satu tangan | FPP + TPP | Pakai minuman, lengan cedera | 2.2 | ya | 4 | dites |
| Berbaring dengan luka/cacat | FPP + TPP | Tidur di kasur | 2.0 | ya | 4 | dites |
| Berbaring di lantai | FPP + TPP | Tidur tanpa kasur | 2.0 | ya | 4 | dites |
| Bangun tidur dengan luka/cacat | FPP + TPP | Selesai tidur | 2.0 | tidak | 4 | dites |

## Luka di skin (perubahan visual)

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Luka segar menetes | FPP + TPP | Luka baru | loop | tidak | 5 | dites |
| Luka tertutup | FPP + TPP | Pendarahan berhenti | transisi | tidak | 5 | dites |
| Keropeng | FPP + TPP | Sembuh sebagian | transisi | tidak | 5 | jadi |
| Bekas luka terbentuk | FPP + TPP | Sembuh | transisi | tidak | 5 | dites |
| Darah mengalir ikut gravitasi | FPP + TPP | Lubang luka aktif | loop | tidak | 5 | dites |
| Infeksi luka membengkak | FPP + TPP | Luka kotor | transisi | tidak | 5 | dites |

## Proyektil menancap

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Tertancap: kepala | FPP + TPP | Proyektil kena kepala | 0.6 | tidak | 5 | dites |
| Tertancap: dada | FPP + TPP | Proyektil kena dada | 0.6 | tidak | 5 | dites |
| Tertancap: perut | FPP + TPP | Proyektil kena perut | 0.6 | tidak | 5 | dites |
| Tertancap: lengan | FPP + TPP | Proyektil kena lengan | 0.6 | tidak | 5 | dites |
| Tertancap: kaki | FPP + TPP | Proyektil kena kaki | 0.6 | tidak | 5 | dites |
| Pegang panah yang menancap | FPP + TPP | Tangan kosong, ada proyektil | loop | ya | 5 | dites |
| Cabut paksa | FPP + TPP | Aksi cabut | 1.0 | tidak | 5 | dites |
| Cabut paksa, batang patah | FPP + TPP | Gagal saat cabut paksa | 1.0 | tidak | 5 | dites |
| Cabut pakai alat | FPP + TPP | Pakai tang atau medkit | 4.0 | ya | 5 | dites |
| Patahkan batang | FPP + TPP | Aksi patahkan | 1.2 | tidak | 5 | dites |
| Cabutkan dari pemain lain | FPP + TPP | Klik kanan pemain lain | 4.0 | ya | 5 | dites |
| Cabut dari ragdoll | FPP + TPP | Klik kanan mayat | 1.5 | ya | 5 | belum |
| Ragdoll kena panah lagi | TPP | Mayat ditembak | 0.4 | tidak | 5 | belum |
| Disengat lebah: sentakan | FPP + TPP | Sengatan lebah | 0.6 | tidak | 6 | jadi, meminjam reaksi kena pukul; belum difoto |
| Cabut sengat | FPP + TPP | Aksi cabut | seperti cabut panah | tidak | 6 | jadi, meminjam gerak cabut; belum difoto |
| Mengibas lebah, menggaruk | FPP + TPP | Ada lebah, gatal | - | ya | 6 | belum |

## Zombie

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Diterkam | FPP + TPP | Zombie menerkam | 0.8 | tidak | 5 | belum |
| Digigit: leher | FPP + TPP | Gigitan di leher | 0.8 | tidak | 5 | belum |
| Digigit: badan | FPP + TPP | Gigitan di badan | 0.8 | tidak | 5 | belum |
| Digigit: lengan | FPP + TPP | Gigitan di lengan | 0.8 | tidak | 5 | belum |
| Digigit: kaki | FPP + TPP | Gigitan di kaki | 0.8 | tidak | 5 | belum |
| Dicengkeram | FPP + TPP | Ditahan zombie | loop | tidak | 5 | belum |
| Melepaskan diri | FPP + TPP | Tekan tombol berulang | sampai lepas | tidak | 5 | belum |
| Dicabik sampai putus | FPP + TPP | Dikerumuni saat jatuh atau pingsan | 3.0 | tidak | 5 | belum |
| Pembusukan tahap 1: demam | FPP + TPP | Infeksi zombie berjalan | loop | tidak | 5 | belum |
| Pembusukan tahap 2: kulit menghitam | FPP + TPP | Infeksi zombie berjalan | loop | tidak | 5 | belum |
| Pembusukan tahap 3: bagian membusuk | FPP + TPP | Infeksi zombie berjalan | loop | tidak | 5 | belum |
| Pembusukan tahap 4: hilang kendali sesaat | FPP + TPP | Infeksi zombie berjalan | loop | tidak | 5 | belum |
| Pembusukan tahap 5: mati | FPP + TPP | Infeksi zombie berjalan | loop | tidak | 5 | belum |
| Zombie merobek mayat | TPP | Zombie menemukan mayat | 2.0 | ya | 5 | belum |
| Zombie makan mayat | TPP | Setelah merobek | loop | ya | 5 | belum |
| Gerombolan mengerumuni | TPP | Event gerombolan | loop | ya | 5 | belum |
| Bangkit jadi zombie | FPP + TPP | Mati terinfeksi, opsi aktif | 4.0 | tidak | 5 | belum |
| Disembuhkan jadi manusia | FPP + TPP | Dilemahkan lalu diberi penawar | 5.0 | tidak | 5 | belum |
| Potong lengan sendiri | FPP + TPP | Golok, kapak, atau gergaji | 5.0 | ya | 5 | belum |
| Potong kaki sendiri | FPP + TPP | Golok, kapak, atau gergaji | 5.0 | ya | 5 | belum |

## Racun

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Muntah | FPP + TPP | Mual berat | 2.0 | tidak | 5 | dites |
| Memegang perut sakit | FPP + TPP | Keracunan makanan | loop | ya | 5 | dites |
| Sempoyongan pusing | FPP + TPP | Racun di darah | loop | ya | 5 | dites |
| Minum penawar | FPP + TPP | Pakai penawar | 1.6 | ya | 5 | dites |
| Makan arang aktif | FPP + TPP | Pakai arang aktif | 1.6 | ya | 5 | dites |
| Jaringan wither menyebar | FPP + TPP | Terkena wither | loop | tidak | 5 | dites |

## Item medis ke diri sendiri

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Perban / kasa: buka lalu balut | FPP + TPP | Tahan klik kanan | 3.0 | ya | 6 | jadi, lihat Item medis |
| Torniket: pasang lalu kencangkan | FPP + TPP | Tahan klik kanan | 3.5 | ya | 6 | jadi, lihat Medis (tahap 6) |
| Bidai: pasang | FPP + TPP | Tahan klik kanan | 4.0 | ya | 6 | jadi, lihat Medis (tahap 6) |
| Kotak P3K: buka, bersihkan, balut | FPP + TPP | Tahan klik kanan | 11.0 | ya | 6 | jadi, memakai gerak perban |
| Antiseptik: oles | FPP + TPP | Tahan klik kanan | 2.0 | ya | 6 | jadi, lihat Medis (tahap 6) |
| Tang / alat cabut | FPP + TPP | Tahan klik kanan | 4.0 | ya | 6 | jadi, lihat Item medis |
| Kit jahit: jahit luka | FPP + TPP | Tahan klik kanan | 6.0 | ya | 6 | jadi, lihat Medis (tahap 6) |
| Pereda nyeri: lepas tutup, suntik, buang | FPP + TPP | Tahan klik kanan | 2.5 | ya | 6 | jadi, lihat Item medis |
| Adrenalin: lepas tutup, suntik, buang | FPP + TPP | Tahan klik kanan | 2.0 | ya | 6 | jadi, lihat Item medis |
| Penawar bius: lepas tutup, suntik di lengan atas atau paha, buang | FPP + TPP | Tahan klik kanan | 4.8 | ya | 6 | memakai gerak suntik pereda nyeri, dites di server |
| Antibiotik: lepas tutup, suntik di lengan atas atau paha, buang | FPP + TPP | Tahan klik kanan | 4.8 | ya | 6 | memakai gerak suntik pereda nyeri, dites di server |
| Antibiotik: minum | FPP + TPP | Tahan klik kanan | 1.6 | ya | 6 | belum |
| Obat penawar zombie | FPP + TPP | Tahan klik kanan | 2.5 | ya | 6 | belum |
| Imunosupresan: minum | FPP + TPP | Tahan klik kanan | 1.6 | ya | 6 | belum |
| Kantong darah / infus: pasang | FPP + TPP | Tahan klik kanan | 4.0 | ya | 6 | jadi, lihat Item medis |
| Medkit bedah: perbaiki organ | FPP + TPP | Tahan klik kanan | 20.0 | ya | 6 | jadi, lihat tabel Medis (tahap 6) |
| Prostetik: pasang dan lepas | FPP + TPP | Tahan klik kanan | 5.0 | ya | 6 | belum |
| Kruk: ambil dan simpan | FPP + TPP | Ganti ke/dari kruk | 0.8 | ya | 6 | belum |

## Item medis ke pemain lain

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Perban / kasa: buka lalu balut (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 3.0 | ya | 6 | jadi, lihat Item medis |
| Torniket: pasang lalu kencangkan (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 3.5 | ya | 6 | jadi, lihat Medis (tahap 6) |
| Bidai: pasang (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 4.0 | ya | 6 | jadi, lihat Medis (tahap 6) |
| Kotak P3K: buka, bersihkan, balut (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 11.0 | ya | 6 | jadi, memakai gerak perban |
| Antiseptik: oles (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 2.0 | ya | 6 | jadi, lihat Medis (tahap 6) |
| Tang / alat cabut (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 4.0 | ya | 6 | jadi, lihat Item medis |
| Kit jahit: jahit luka (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 6.0 | ya | 6 | jadi, lihat Medis (tahap 6) |
| Pereda nyeri: lepas tutup, suntik, buang (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 2.5 | ya | 6 | jadi, lihat Item medis |
| Adrenalin: lepas tutup, suntik, buang (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 2.0 | ya | 6 | jadi, lihat Item medis |
| Antibiotik: minum (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 1.6 | ya | 6 | belum |
| Obat penawar zombie (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 2.5 | ya | 6 | belum |
| Imunosupresan: minum (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 1.6 | ya | 6 | belum |
| Kantong darah / infus: pasang (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 4.0 | ya | 6 | jadi, lihat Item medis |
| Medkit bedah: perbaiki organ (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 20.0 | ya | 6 | jadi, lihat tabel Medis (tahap 6) |
| Prostetik: pasang dan lepas (ke pemain lain) | FPP + TPP | Tahan klik kanan pada pasien | 5.0 | ya | 6 | belum |

## Operasi dan transplantasi

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Ambil anggota tubuh dari mayat | FPP + TPP | Gergaji bedah pada mayat | 8.0 | ya | 6 | belum |
| Sterilkan di alat kecil | FPP + TPP | Alat sterilisasi | 4.0 | ya | 6 | belum |
| Sterilkan di autoclave | FPP + TPP | Klik kanan autoclave | 2.0 | ya | 6 | belum |
| Simpan / ambil di pendingin | FPP + TPP | Klik kanan pendingin | 1.0 | ya | 6 | belum |
| Baringkan pasien di meja operasi | FPP + TPP | Klik kanan meja | 2.0 | ya | 6 | belum |
| Baringkan pasien di lantai atau kasur | FPP + TPP | Tanpa meja | 2.0 | ya | 6 | belum |
| Operasi: bius | FPP + TPP | Langkah operasi | 3.0 | ya | 6 | jadi, lihat tabel Medis (tahap 6) |
| Operasi: buka sayatan | FPP + TPP | Langkah operasi | 5.0 | ya | 6 | belum |
| Operasi: potong jaringan rusak | FPP + TPP | Langkah operasi | 6.0 | ya | 6 | belum |
| Operasi: sambung tulang | FPP + TPP | Langkah operasi | 8.0 | ya | 6 | belum |
| Operasi: sambung otot | FPP + TPP | Langkah operasi | 8.0 | ya | 6 | belum |
| Operasi: perbaiki organ | FPP + TPP | Langkah operasi | 10.0 | ya | 6 | belum |
| Operasi: jahit penutup | FPP + TPP | Langkah operasi | 6.0 | ya | 6 | belum |
| Operasi diri sendiri | FPP + TPP | Tanpa dokter, tiap langkah | 1.5x lebih lama | ya | 6 | belum |
| Reaksi pasien tanpa bius | FPP + TPP | Langkah tanpa bius | loop | tidak | 6 | sebagian: nyeri, lemas, dan meronta yang sudah ada |
| Pingsan di tengah operasi | FPP + TPP | Shock saat operasi | 1.5 | tidak | 6 | belum |
| Bangun setelah operasi | FPP + TPP | Operasi selesai | 4.0 | tidak | 6 | belum |

## Tampilan lengan dan kamera

Orang pertama memakai badan yang sama dengan orang ketiga (lihat `tahap-k2.md`): semua gerak lengan, luka, baju, dan prostetik di bawah ini terlihat dari badan itu. Saat merawat atau menggergaji, kamera tetap di tempat mata Minecraft dan badan atas mundur supaya pekerjaan kelihatan. Benda di tangan memakai gerak orang pertama Minecraft (makan, busur, perisai, dan seterusnya), lengan badan mengikutinya. Berenang dengan tangan kosong: lengan mengayuh.

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Lengan hilang | FPP | Lengan diamputasi | loop | ya | 4 | dites |
| Lengan prostetik | FPP | Memakai lengan palsu | loop | ya | 6 | belum |
| Lengan donor | FPP | Transplantasi | loop | ya | 6 | belum |
| Head bob pincang | FPP | Pincang | loop | ya | 9 | dites |
| Head bob merangkak | FPP | Merangkak | loop | ya | 9 | dites |
| Head bob kruk | FPP | Pakai kruk | loop | ya | 9 | dites |
| Aim gemetar | FPP | Darah rendah, shock, nyeri | loop | ya | 9 | dites |
| Kamera shake kena hit | FPP | Kena hit | 0.3 | ya | 9 | dites |
| Blur dan tunnel vision | FPP | Darah rendah | loop | tidak | 9 | dites |
| Warna pudar | FPP | Darah rendah | loop | tidak | 9 | dites |
| Pandangan berkedip hitam | FPP | Hampir pingsan | loop | tidak | 9 | dites |
| Kamera jatuh pingsan | FPP | Pingsan | 1.5 | tidak | 9 | dites |
| Kamera bangun | FPP | Sadar | 2.5 | tidak | 9 | dites |
| Kamera miring saat jatuh | FPP | Jatuh | 0.8 | tidak | 9 | dites |
| Pandangan sempit sebelah | FPP | Buta satu mata | loop | tidak | 9 | dites |
| Efek telinga berdenging | FPP | Ledakan | 6.0 | tidak | 9 | dites |
| Pusing demam / overdosis | FPP | Demam atau overdosis | loop | tidak | 9 | demam dites, overdosis tahap 6 |
| Mual dan pandangan berbayang | FPP | Racun | loop | tidak | 9 | dites |
| Pandangan kehijauan | FPP | Infeksi zombie tahap 4 | loop | tidak | 9 | belum |
| Panel organ buka / tutup | FPP | Tombol HUD | 0.2 | ya | 9 | belum |
| Ikon HUD berdenyut | FPP | Kondisi baru atau memburuk | 0.5 | tidak | 9 | belum |

## Gore

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Semburan arteri | FPP + TPP | Arteri terbuka | loop | tidak | 1.4 | dites |
| Tetesan luka kecil | FPP + TPP | Luka kecil | loop | tidak | 1.4 | dites |
| Noda memudar di blok | FPP + TPP | Darah kena blok | lihat MECHANICS | tidak | 1.4 | dites |
| Potongan tubuh terlempar | FPP + TPP | Dismemberment | ragdoll | tidak | 4 | dites |
| Anggota setengah putus berayun | FPP + TPP | Potongan tidak bersih | loop | tidak | 4 | dites |
| Mengambil potongan | FPP + TPP (ayunan tangan) | Klik kanan tangan kosong | 0,3 | tidak | 4 | dites |
| Usap darah di muka | FPP + TPP (ayunan tangan) | Tombol G | 0,3 | tidak | 4 | dibuat, belum difoto |
| Gemetar | TPP | Banyak darah hilang atau nyeri berat | loop | tidak | 4 | dibuat, belum difoto |
| Tulang bengkok | TPP | Lengan atau kaki `crooked` | tetap | tidak | 4 | dibuat, belum difoto |
| Lalat mengitari mayat | FPP + TPP | Mayat membusuk | loop | tidak | 4 | dites |
| Jejak darah merangkak | FPP + TPP | Merangkak saat berdarah | loop | tidak | 10 | belum |

## Jagal hewan

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Angkat bangkai | FPP + TPP | Klik kanan bangkai | 1.5 | ya | 11 | belum |
| Bawa bangkai | FPP + TPP | Selama membawa | loop | ya | 11 | belum |
| Taruh bangkai | FPP + TPP | Klik kanan lantai | 1.0 | ya | 11 | belum |
| Gantung bangkai | FPP + TPP | Klik kanan kait atau meja jagal | 2.5 | ya | 11 | belum |
| Keluarkan darah | FPP + TPP | Pisau + ember | 4.0 | ya | 11 | belum |
| Kuliti | FPP + TPP | Pisau jagal | 6.0 | ya | 11 | belum |
| Ambil jeroan | FPP + TPP | Pisau jagal, tiap organ | 2.0 | ya | 11 | belum |
| Potong sapi: has dalam | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong sapi: iga | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong sapi: sengkel | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong sapi: paha | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong sapi: brisket | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong sapi: buntut | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong babi: perut | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong babi: iga | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong babi: paha | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong ayam: dada | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong ayam: paha | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong ayam: sayap | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong ayam: ceker | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong bagian: domba | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong bagian: kelinci | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong bagian: kuda | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Potong bagian: kambing | FPP + TPP | Golok atau pisau | 2.5 | ya | 11 | belum |
| Gergaji tulang | FPP + TPP | Gergaji tulang | 4.0 | ya | 11 | belum |
| Bangkai bergoyang | TPP | Tiap tahap jagal | 0.8 | tidak | 11 | belum |
| Bagian bangkai hilang | TPP | Setelah bagian diambil | 0.2 | tidak | 11 | belum |

## Jam tangan (tahap A3)

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Lirik jam (kiri / kanan) | FPP + TPP | Tombol B | 2.8 | ya | A | dites |
| Jam bergetar (kiri / kanan) | FPP layar jam bergoyang, TPP lengan tersentak | Oksigen atau detak berbahaya | 1.2 | ya | A | dites |
| Pasang jam (kiri / kanan) | FPP + TPP | Klik kanan dengan jam, atau slot pergelangan | 1.6 | ya | A | dites |
| Lepas jam (kiri / kanan) | FPP + TPP | Slot pergelangan | 1.3 | ya | A | dites |
| Jantung berdenyut di layar jam | HUD (AniCraft) | Mengikuti detak jantung | loop | - | A | dites |

## Jongkok, tiarap, dan lompat (tahap 7d)

Semua dihitung `native/motion` (`crouch.rs`, `mover.rs`, `hobble.rs`), satu pose untuk FPP dan TPP.

| Nama | FPP/TPP | Pemicu | Isi gerak | Status |
|---|---|---|---|---|
| Jongkok (menggantikan pose vanilla) | FPP + TPP | Sneak | lutut menekuk, pinggul turun dan mundur, punggung condong, kaki menapak (IK dua tulang, juga di tangga); bangkit lebih lambat kalau lelah | difilmkan |
| Jongkok setengah | FPP + TPP | Sneak saat kuda-kuda terangkat | lebih tinggi | difilmkan |
| Mengendap | FPP + TPP | Sneak sambil jalan | kaki diangkat tinggi, diletakkan pelan, kaki tumpu diam di tanah, berat pindah, lengan agak terbuka | difilmkan |
| Jongkok dengan kaki sakit | TPP | Kaki terluka | berat ke kaki sehat, kaki sakit dijulurkan; patah tidak bisa turun penuh | difilmkan |
| Turun ke tiarap dan bangun | FPP + TPP | V | berlutut, tangan ke depan, lalu rebah mengikuti putaran badan; bangun kebalikannya | difilmkan |
| Merayap | FPP + TPP | Tiarap (diam dan jalan) | bertumpu dua siku, satu lutut ditarik ke samping pinggul saat lengan seberang menjulur, seirama jarak; diam: napas. Kaki atau lengan rusak: merayap lama | difilmkan |
| Membidik busur sambil tiarap | FPP + TPP | Tarik busur | busur lurus ke arah pandang, dimiringkan; tangan penarik ke pipi | difilmkan |
| Berguling ke samping | FPP + TPP | A/D dua kali | satu putaran, lengan di atas kepala, kaki rapat | difilmkan |
| Ancang-ancang dan melayang | FPP + TPP | Lompat | lutut dan lengan mengumpul saat lepas tanah (lompatan tidak ditunda), lengan naik lalu melebar | difilmkan |
| Mendarat | FPP + TPP | Kaki menyentuh tanah | ringan: lutut meredam; keras tanpa lari: jongkok dalam, ditahan, bangkit pelan dengan langkah penyeimbang (20-26 tick) | difilmkan |
| Guling depan | FPP + TPP | Mendarat keras sambil berlari | badan menggulung di tanah lewat bahu lalu berdiri; FPP: pandangan menunduk lalu kembali (ikut setelan guncangan) | difilmkan |

## Zombie (tahap 5)

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Cengkeram (zombie dan korban) | FPP + TPP | Zombie dalam jangkauan | loop | ya | 5 | belum, pakai ayunan tangan bawaan |
| Gigit | FPP + TPP | Setelah cengkeraman | 0.6 | ya | 5 | belum, pakai ayunan tangan bawaan |
| Meronta lepas | FPP + TPP | Tekan sneak berkali-kali | 0.8 | ya | 5 | belum |
| Zombie makan mayat | TPP | Di dekat mayat | loop | ya | 5 | belum, pakai ayunan tangan bawaan |

## Medis (tahap 6)

| Nama | FPP/TPP | Pemicu | Durasi | Bisa diputus | T | Status |
|---|---|---|---|---|---|---|
| Torniket pasang: lilit lalu putar tongkatnya | FPP + TPP | Klik kanan dengan torniket | 2.0 | ya | 6 | jadi (`work.rs` Cinch); difoto pada lengan sendiri |
| Torniket lepas: tongkat diputar balik, tali ditarik | FPP + TPP | Klik kanan lagi | 2.0 | ya | 6 | jadi (`work.rs` Untie); difoto ke pasien, FPP saja |
| Pasang bidai: pasang bilah, lalu ikat | FPP + TPP | Klik kanan dengan bidai | 5.5 | ya | 6 | jadi (`work.rs` Brace); difoto pada lengan sendiri |
| Pasang gips | FPP + TPP | Klik kanan dengan gips | 5.5 | ya | 6 | jadi, meminjam gerak bidai dengan gulungan gips; difoto ke pasien, FPP saja |
| Oles salep luka bakar | FPP + TPP | Klik kanan dengan salep | 3.0 | ya | 6 | jadi, meminjam gerak antiseptik; belum difoto |
| Oles antiseptik: miringkan botol, tepuk-tepuk | FPP + TPP | Klik kanan dengan antiseptik | 3.0 | ya | 6 | jadi (`work.rs` Dab); difoto ke dada pasien, FPP saja |
| Jahit luka: tusukan kecil dengan benang | FPP + TPP | Klik kanan dengan kit jahit | 7.5 | ya | 6 | jadi (`work.rs` Stitch); difoto ke dada pasien, FPP saja |
| Suntik bius lokal | FPP + TPP | Klik kanan dengan bius lokal | 4.75 | ya | 6 | jadi, meminjam gerak dan model suntik pereda nyeri; difoto pada lengan sendiri |
| Pasang masker bius: satu tangan menahan masker, satunya memegang kepala (ke diri sendiri: dua tangan) | FPP + TPP | Klik kanan dengan masker | 6.0 | ya | 6 | jadi (`work.rs` Mask); difoto ke wajah sendiri |
| Operasi: sayat pelan, kerja kecil dua tangan di satu tempat, jahit | FPP + TPP | Klik kanan dengan medkit bedah | 20.0 | ya | 6 | jadi (`work.rs` Surgery); difoto pada perut sendiri |
| Pasien tertidur: gelap pelan, bangun buram dan goyah | FPP + TPP | Dosis masker masuk darah | 3.0-5.0 | - | 6 | jadi, memakai pingsan yang sudah ada; belum difoto |
| Pasien meronta: gambar tubuhnya tersentak dan menoleh, penduduk desa geleng | dunia + layar tubuh | Server: pasien sadar kesakitan atau takut saat langkah | 1.0 | - | 6 | jadi (`Struggling`); difoto |
| Kembalikan sendi | FPP + TPP | Langkah tangan kosong di layar tubuh | 3.0 | ya | 6 | jadi, meminjam gerak buka perban, tanpa model alat |
| Gulingkan tubuh terkulai | dunia | T di layar tubuh | seketika | - | 6 | jadi (ragdoll diputar 180 derajat, tanpa gerak penolong); tidak difoto |
| Gergaji tulang: urutan penuh, lihat di bawah | FPP + TPP | Gergaji di layar tubuh; ketuk pada mayat | 15.0 (mayat 8.0) | ya | 6 | jadi; difoto (`saw_*`, film `saw_film`), belum dilihat dua orang |
| Cabut dengan pinset | FPP + TPP | Klik kanan dengan pinset | 2.5-11 | ya | 6 | jadi, memakai gerak cabut panah dengan item pinset; difoto |
| Berbaring di meja operasi | FPP + TPP | Klik kanan meja dengan tangan kosong | seketika | ya | 6 | jadi, memakai pose berbaring di lantai; belum difoto |
| Baringkan tubuh gendongan di meja | dunia | Klik kanan meja sambil menggendong | seketika | - | 6 | jadi (ragdoll ditahan lurus di meja); difoto |
| Sterilkan anggota donor dengan alat kecil | FPP + TPP | Tahan klik kanan dengan alat sterilisasi, anggota di tangan lain | 3.0 | ya | 6 | jadi, memakai gerak kuas bawaan Minecraft; belum difoto |
| Autoclave: tutup, lampu, uap | dunia | Isi air, panas di bawah, anggota di dalam | 20.0 | - | 6 | jadi (model blok dan partikel); difoto |
| Pendingin medis: tutup, es, embun beku | dunia | Klik kanan untuk mengisi dan mengambil | seketika | - | 6 | jadi (model blok); difoto |
| Transplantasi: bersihkan, sambung tulang, sambung pembuluh, jahit; anggota donor dipegang di tempatnya | FPP + TPP | Layar tubuh pada puntung, anggota donor di satu tangan | 30.0 | ya | 6 | jadi, memakai gerak operasi ditambah anggota donor di tempat sambungan; layar langkah difoto |
| Prostetik: mengikat di puntung | FPP + TPP | Prostetik di tangan, klik kanan | 5.0 | - | 6 | jadi, memakai gerak bidai |
| Prostetik ikut mengayun bersama anggota, di puntung, mayat, ragdoll, layar tubuh | FPP + TPP | Selama dipakai | seketika | ya | 6 | jadi (kotak digambar kode); difoto |
| Kaki sendiri terlihat saat melihat ke bawah | FPP | Kaki prostetik, pandangan ke bawah | seketika | ya | 6 | jadi; difoto |
| Duduk di kursi roda, tangan mengayuh, roda berputar | FPP + TPP | Menjalankan kursi roda | 1.0 | ya | 6 | jadi; difoto |
| Mendorong kursi roda: tangan di pegangan | FPP + TPP | Klik kanan dari belakang | seketika | ya | 6 | jadi; difoto |
| Membawa tandu: tangan ke bawah di gagang | FPP + TPP | Memegang ujung tandu | seketika | ya | 6 | jadi |
| Berbaring di tandu | FPP + TPP | Klik kanan tandu kosong dari samping | seketika | ya | 6 | jadi, memakai gerak berbaring |
| Berlutut menggenggam tangan (`company`) | FPP + TPP | Tombol di layar tubuh | 4.0, berulang | ya | 6 | jadi |
| Mengibas lebah (`swat`) | FPP + TPP | Lebah marah dekat muka, tangan bebas | 1.2 | ya | 6 | jadi |
| Menggaruk sengatan (`scratch`) | FPP + TPP | Beberapa menit sesudah disengat, tangan bebas | 2.2 | ya | 6 | jadi |
| Tas medis di punggung (kotak digambar kode) | TPP | Selama digendong | seketika | ya | 6 | jadi |

**Urutan gergaji** (`work.rs` Saw; porsi dari lama kerja):

- Ambil (0-9%): gergaji naik dari samping, tangan lain menggenggam anggota di seberang potongan.
- Pasang (9-20%): mata ditaruh di garis, jeda, dua tarikan pendek.
- Gergaji (20-62%): gesekan panjang yang tidak ada yang sama, makin lambat, pendek dan tersangkut di tulang.
- Tembus (62-70%): melambat, satu gesekan kecil, anggota lepas.
- Letakkan (70-82%): tangan penahan membawa potongan ke samping pasien. Potongan mayat dibawa ke pinggul lalu masuk tas.
- Selesai (82-100%): gergaji dilap dan disimpan, tangan lain menekan puntung.

Badan, bahu, dan kepala digerakkan Rust bersama tangan (condong sedikit tertunda), jadi iramanya tidak bisa lepas. Kaki dan posisi dasarnya dari `saw_stand`, `saw_kneel`, `saw_self` (`art-source/player_stage6.bbmodel`). Ragam gesekan hanya dari waktu dan nomor entitas, jadi sama untuk semua penonton. Dibatalkan kapan saja: tangan kembali halus dalam 0,45 detik. Pada diri sendiri lebih lambat, dua jeda napas, gemetar, rahang terkatup.

**Anggota ditarik keluar dan pandangan orang pertama:** saat menggergaji pasien yang rebah, lengan ditarik menjauh dari badan (kaki direnggangkan) selama tahap ambil, sedikit melorot di potongan menjelang tembus, lalu sisanya kembali. Ini hanya gambar di klien; kotak badan di server tidak ikut berubah. Kamera naik ke atas dan sedikit ke belakang potongan (mengikuti pengaturan efek kamera; mouse masih bisa melihat sekitar). Pada paha sendiri tangan penahan memegang di atas potongan, supaya tidak menutupi mata gergaji. Berat badan penggergaji pindah kaki mengikuti gesekan.

**Masih kurang:** villager lengannya satu bagian, jadi tidak bisa ditarik (kakinya bisa); kepala pasien bisa menutupi potongan selama badannya belum diam; dari luar, kepala penggergaji sering menutupi mata gergaji; tangan tidak sampai kalau pasien lebih dari kira-kira satu blok; gesekan yang terlihat tidak mengikuti mouse di layar tubuh; pandangan dari atas kini dipakai untuk semua pekerjaan pada pasien yang rebah.

## Gerak semua pekerjaan (dibuat ulang)

Semua pekerjaan di `work.rs` kini setingkat gergaji. Waktu dan saat server tidak berubah.

- **Sama untuk semua:** alat naik dari samping dan turun lagi (0,5 detik); badan condong ke pekerjaan, sedikit berayun dan berputar mengikuti tangan dengan jeda pendek; kepala mengikuti tangan; tangan tidak pernah diam sempurna; irama tidak rata (dari waktu dan nomor entitas saja). Pada lengan sendiri badan diam.
- **Suntikan dan pena:** alat ditegakkan dan disentil dua kali untuk mengeluarkan udara, ditusuk, ditekan dua kali. **Infus:** kantong diangkat melengkung, tangan lain meratakan plester.
- **Perban:** gulungan pindah tangan di balik anggota badan (tidak pada lengan sendiri) dan ditarik kencang tiap putaran. **Torniket:** tali dilingkarkan, ditarik dua arah, tongkat diputar tiga dorongan makin berat. **Lepas torniket:** diputar balik dua kali, tali ditarik dan dikibaskan.
- **Bidai, gips, prostetik:** bilah pertama ditekan, bilah kedua diambil dari pinggul, dililit, diikat.
- **Antiseptik dan salep:** botol dimiringkan, ditepuk lima kali dari tengah ke luar.
- **Jahit:** jarum masuk, diputar tembus, benang ditarik melengkung lalu dikencangkan; tiap jahitan berbeda.
- **Operasi dan cangkok:** sayatan dua tarikan, ganti alat di samping, kerja kecil dengan jeda, darah diusap, ganti alat, simpul.
- **Dengar:** berhenti di tiap tempat, kepala miring. **Masker:** diturunkan, diangkat sedikit lalu ditekan lagi, rambut pasien diusap. **Cabut:** tarikan tidak sama, badan condong ke belakang.
- **Pasien:** yang sadar dan tidak mati rasa tersentak sedikit pada saat sakit (badan bergeser menjauh, anggota badan ditarik, napas tertahan). Salep tidak perih.
- **Orang pertama:** pasien yang rebah atau di meja dilihat dari atas, paling jauh setengah blok dari tempat berdiri (kalau lebih, kamera melewati lengan). Pada orang yang berdiri, mata tetap di tempatnya. Pada badan sendiri, posisi tubuh dari keyframe ikut dihitung.

Lembar foto: adegan `work_*` (`GoreScenes.java`), 12 gambar tiap adegan.

**Masih kurang:** jarum jahit sering tertutup anggota badan pasien yang rebah; tangan tidak sampai pada luka yang jauh; tongkat torniket tidak digambar saat diputar; gulungan perban terlalu besar di depan mata pada lengan sendiri; bentakan pasien belum dilihat dua orang.

## Reaksi kena pukul dan jatuh (dibuat ulang)

Gerak `hit_*`, `stagger`, `hard_fall`, `limb_lost`, `faint`, `get_up`, `kneel`, `hold_wound`, dan `breathless` dibuat oleh `art-source/reactions.py` (jalankan dari folder app; `--bbmodel` juga menulis `art-source/player_reactions.bbmodel` lewat Blockbench). JSON-nya satu pose tiap tick. Lihat gambar bergerak dengan adegan `film_*` (`-Prhc.film=1 -Prhc.only=film_heavy`).

| Gerak | Lama (detik) | Isi |
|---|---|---|
| `hit_head`, `hit_chest` | 0,6 | Bagian yang kena dulu, badan menyusul, kepala dan tangan terakhir; lewat sedikit lalu tenang. Lutut menekuk, satu kaki melangkah |
| `hit_belly` | 0,65 | Melipat, kedua tangan ke perut |
| `hit_*_arm`, `hit_*_leg` | 0,58 | Tangan satunya menggenggam lengan; kaki yang kena lemas, badan turun |
| `stagger` | 1,35 | Terlempar, dua langkah, tangan terbuka, lalu condong ke depan |
| `hard_fall` | 1,6 | Lutut meredam, tangan sampai tanah, dorong naik |
| `limb_lost` | 1,7 | Tersentak, melihat, mendekap, lutut lemas, gemetar |
| `faint` | 1,8 | Tangan ke dahi, lutut jatuh, rebah ke belakang |
| `get_up` | 2,8 | Miring ke samping, siku, tangan dan lutut, satu kaki, berdiri, tarik napas |
| `kneel`, `hold_wound`, `breathless` | 6,6 / 6,2 / 5,8, berulang | Napas tidak rata, berat badan pindah sedikit |

- **Arah:** server mengirim arah dorongan terhadap badan. Dari depan badan terdorong ke belakang, dari belakang ke depan, dari samping miring. Kaki ikut dimiringkan berlawanan supaya telapak tetap di tempat.
- **Kuat:** mengikuti besar luka (gores hanya tersentak, pukulan berat melipat). Pukulan ringan juga lebih cepat selesai.
- **Tidak pernah sama:** sisi putaran kepala dan ukuran diambil dari angka acak yang dikirim server, jadi semua penonton melihat hal yang sama.
- **Dua pukulan beruntun:** yang kedua ditambahkan di atas yang pertama (lapisan `second`), jumlahnya dibatasi.
- **Lengan hilang atau lemas:** hampir tidak bergerak, tidak menggenggam.
- **Tidak di atas kakinya** (berbaring, duduk, kursi roda, digendong, sedang merawat orang): gerak berdiri tidak dimainkan. Saat berlutut hanya badan atas.
- **Orang pertama:** pandangan hanya tersentak sedikit ke arah dorongan (ikut pengaturan kemiringan luka Minecraft); tangan dan benda yang dipegang ikut bergerak.
- **Mob berbentuk manusia:** dorongan yang sama dari Rust (pegas badan, kepala, lengan), tanpa keyframe.

## Pertarungan (tahap 7a)

Semua jalur dihitung `native/motion/src/strike.rs`; server menyapu bilahnya, klien menggambar angka yang sama.

| Nama | FPP/TPP | Pemicu | Status |
|---|---|---|---|
| Ancang-ancang, tebas, lanjutan, pulih (kanan, kiri, atas, tusuk) | FPP + TPP | Klik kiri; arah dari gerak mouse | dites |
| Pukulan khusus sambil lari, melompat, jongkok | FPP + TPP | Klik kiri sambil bergerak begitu | dites server, belum difoto |
| Pukulan berat (menahan di ancang-ancang) | FPP + TPP | Tahan klik kiri | belum difoto |
| Tangan kosong: kait, tendang, lurus, sikut, dorong, lutut, uppercut | FPP + TPP | Klik kiri tanpa senjata | kait dan tendang difoto |
| Perisai: hantam dan dorong | FPP + TPP | Klik kiri saat menangkis | hantam difoto |
| Kuda-kuda per golongan senjata, dengan napas | FPP + TPP | Musuh dekat atau baru memakai senjata | difoto |
| Mencabut senjata | FPP + TPP | Ganti slot | belum difoto |
| Ayunan mob (zombie, skeleton, piglin, illager) | TPP | Mob menyerang | vindicator difoto, lainnya belum |
| Skeleton mundur, menyamping, dan memanah (AI Rust) | TPP | Target dekat atau terlihat | difoto tiap tick (`fight_ai_archer`): mundur sambil tetap menghadap, panah lepas; pose lengan milik game |
| Skeleton berlindung lalu keluar (AI Rust) | TPP | Sesudah menembak, ada tembok dekat | difoto (`fight_ai_cover`) |
| Creeper mengendap memutar (AI Rust) | TPP | Pemain menghadapnya | difoto (`fight_ai_creeper`): melengkung ke sisi pemain tanpa sentakan |
| Spider memanjat dan melompat (AI Rust) | TPP | Ada tembok; target 2 sampai 4 blok | difoto (`fight_ai_spider`): naik tembok lalu melompat; miring badan mengikuti game |
| Pillager dan vindicator berkelompok (AI Rust) | TPP | Ada lawan; crossbow dan kapak | difoto (`fight_ai_band`): jalan, mundur, dan mengisi tanpa sentakan; kamera terlalu jauh dan sebagian di luar bingkai untuk menilai pose tangan |
| Witch menjaga jarak dan melempar (AI Rust) | TPP | Ada lawan | difoto (`fight_ai_witch`): mundur dan bergeser halus, ramuan terlempar; kaki terlalu kecil untuk menilai selip |
| Enderman marah (AI Rust) | TPP | Dipukul; pemain menatapnya | difoto (`fight_ai_enderman`): diam selama ditatap seperti vanilla, lalu maju tanpa sentakan |
| Golem membela (AI Rust) | TPP | Ada monster | difoto (`fight_ai_golem`): berbalik dan mengejar halus, pukulan memakai animasi vanilla |
| Drowned berenang dan naik ke darat (AI Rust) | TPP | Ada lawan di darat, malam | difoto (`fight_ai_drowned`): berenang ke tepi tanpa sentakan atau patah arah; dorongan lemah yang membuatnya diam di kolam sudah diperbaiki |
| Phantom berputar dan menukik (AI Rust) | TPP | Ada pemain | difoto (`fight_ai_phantom`, di lantai tinggi): berputar, menukik, mengenai, naik lagi, halus. Di dunia datar ia berputar di atas permukaan laut seperti vanilla |
| Blaze melayang dan menembak (AI Rust) | TPP | Ada lawan | difoto (`fight_ai_blaze`): bola api beruntun, diam di tempat tanpa getar |
| Slime melompat (AI Rust) | TPP | Ada lawan | difoto (`fight_ai_slime`): lompatan dan putaran arah halus |
| Sapi mendatangi makanan lalu berhenti (AI Rust, pilihan) | TPP | Pemain memegang gandum | difoto (`fight_ai_tempt`): jalan lalu diam menghadap, tanpa sentakan |
| Babi kawin, anaknya muncul (AI Rust, pilihan) | TPP | Dua babi diberi makan | difoto (`fight_ai_pigs`) |
| Domba makan rumput (AI Rust, pilihan) | TPP | Di atas rumput | difoto (`fight_ai_graze`): kepala turun, blok jadi tanah, bulu tumbuh |
| Ayam jalan dan menoleh (AI Rust, pilihan) | TPP | Menganggur | difoto (`fight_ai_hen`) |

## Tangkis dan menghindar (tahap 7b)

Gerak dari `strike.rs` juga, jadi FPP dan TPP sama.

| Gerak | Nomor | Isi |
|---|---|---|
| Tangkis | 9 | senjata (atau kepalan) menyilang di bawah mata, ditahan selama tombol ditahan |
| Terpental | 10 | lengan terlempar ke atas dan belakang, berat ke kaki belakang |
| Serangan balik | 11 | tarik rendah lalu tusuk panjang dengan seluruh badan |
| Menghindar mundur, kiri, kanan | 12, 13, 14 | badan condong atau memutar menjauh dengan lutut menekuk |
| Mencabut yang tertancap (berdiri) | 15 | tangan memegang gagang di tempatnya, menyentak tiga kali, lalu lepas dengan badan memutar ke belakang |
| Mencabut dari badan rebah | kerja `PULL` | berlutut, sama seperti mencabut panah |

## Lempar, pegangan, penghabisan, menyerah, dan ikat (tahap 7c)

Gerak dari `strike.rs` dan `hold.rs`, jadi FPP dan TPP sama. "difoto" berarti sudah difilmkan per tick dari samping dan dari mata.

| Gerak | Nomor | FPP/TPP | Isi | Status |
|---|---|---|---|---|
| Ancang-ancang lempar | 17 | FPP + TPP | lengan memutar lewat luar ke belakang kepala, badan memutar, tangan lain membidik; makin lama makin gemetar | difoto (kapak, trisula) |
| Melepas lemparan | 18 | FPP + TPP | ayun ke depan, lepas di tick ke-4, badan mengikuti | difoto |
| Batal lempar | | FPP + TPP | turun kembali ke kuda-kuda | difoto |
| Barang terbang | | TPP | pisau dan kapak berputar, tombak lurus | difoto |
| Cengkeram kerah | 19, 20 | FPP + TPP | dua tangan di kerah; yang dipegang memegang pergelangan | difoto |
| Kunci leher | 21, 22 | FPP + TPP | lengan melintang di leher, kepala di samping; yang dipegang menarik lengan, makin lemah | difoto, dari dua sisi |
| Lutut, sundul | | FPP + TPP | di dalam cengkeraman | difoto |
| Siku, injak, sundul belakang (meronta) | | FPP + TPP | yang dipegang melawan | difoto |
| Banting | | TPP | yang dipegang terlempar pendek lalu jadi ragdoll | difoto |
| Dorong (tangkis + serang, tangan kosong) | 4 | FPP + TPP | dua tangan mendorong | difoto |
| Sundul bebas | 16 | FPP + TPP | dekat sekali + gerak mouse ke bawah | difoto |
| Gulat di tanah | 29, 30 | FPP + TPP | satu telentang, satu berlutut mengangkang; pukulan, meronta, berguling tukar posisi. Dada lawan disembunyikan dari mata yang di bawah | difoto; FPP yang di bawah masih gelap sesaat setelah berguling |
| Penghabisan: tusuk ke bawah | 26 | FPP + TPP | dua tangan, angkat lalu hunjam | difoto |
| Penghabisan: sayat leher | 27 | FPP + TPP | tangan kiri memegang kepala, kanan menyayat | difoto |
| Penghabisan: hantam | 28 | FPP + TPP | angkat di atas kepala, hantam | difoto |
| Berlutut angkat tangan | 23 | TPP | menyerah | difoto |
| Terikat (berdiri, dituntun, atau berlutut) | 24 | FPP + TPP | lengan diputar ke belakang dan bersilang di pergelangan, bahu ditarik, badan agak bungkuk; jalan pelan dengan langkah pendek dan bahu bergoyang; sesekali meronta; lilitan tali 3D dengan simpul dan dua ujung, tali tuntun berakhir di simpul (`hold.rs` TIED, `RopeView`) | difoto (`shots/tied8`) |
| Mengikat / melepas ikatan | 25 | FPP + TPP | tali dililit, disimpul, ditarik | difoto |

## Tepi, bergelantungan, duduk (tahap 7d)

Pose dari `native/motion/src/perch.rs`, jalur badan dari `Perch.java`, tangan di bibir tepi dengan IK dua tulang (`PerchView.java`).

| Gerak | Tick | Dilihat | Isi | Film |
|---|---|---|---|---|
| Memanjat tepi | 40 (lebih lama dengan zirah dan lelah) | FPP + TPP | turun ke pegangan, kaki mencari pijakan bergantian, perut melewati bibir, lutut naik, berdiri | `fight_climb2`, `fight_climb15`, `fight_climb_heavy`, `fight_climb_hurt` |
| Turun bergelantungan | 40 | FPP + TPP | kebalikan panjat | `fight_hang` |
| Bergelantungan dan geser | terus | FPP + TPP | badan berayun lalu tenang, bernapas, tangan bergantian saat geser | `fight_hang`, `fight_hang_up` |
| Meraih tepi saat jatuh | sekitar 8 lalu gantung | TPP | tertangkap, berayun | `fight_grab` |
| Duduk dan berdiri | 16 (sampai 30 kalau lemah atau sakit) | FPP + TPP | condong dulu, turun, mengendap; yang lemah menumpu tangan | `fight_sit`, `fight_sit_weak` |
| Duduk di tepi atau anak tangga | terus | TPP | kaki menggantung dan berayun, atau kaki di anak bawah | `fight_sit_edge`, `fight_sit_stairs` |
| Barang jatuh: berjungkir, memantul, rebah atau mengapung | 8 sesudah mendarat | FPP + TPP | ikut gerak entitas; rebah di permukaan di bawahnya; di air terombang | `own_drop_fall`, `own_drop_rest` |

## AI Rust untuk zombie (tahap K3)

Tidak ada pose baru: kaki, badan, dan kepala tetap digerakkan `MoveControl`, `LookControl`, dan `JumpControl` bawaan, jadi langkah mengikuti kecepatan seperti biasa. Yang baru hanya jalurnya (`native/mind/src/drive.rs` menunjuk sampai empat blok ke depan selama lurus dan datar).

| Gerak | Dilihat | Isi | Film |
|---|---|---|---|
| Mengejar mengitari rintangan | TPP | lurus ke ujung tembok, berbelok di sudut tanpa sentakan; di dekat api unggun melambat karena terang | `fight_ai_round` |
| Lewat pintu terbuka | TPP | masuk lurus lewat celah | `fight_ai_door` |
| Naik tangga | TPP | naik dengan lompatan kecil bawaan per anak tangga | `fight_ai_stairs` |
| Gerombolan lewat celah | TPP | berdesakan, saling memberi jalan | `fight_ai_horde` |
| Evoker merapal dan menjauh (AI Rust) | TPP | Ada lawan | difoto (`fight_ai_evoker`): angkat tangan, vex keluar, deretan taring, tanpa sentakan; ada bidang gambar tinggi aneh di atas kepala (bukan dari AI, belum dicari) |
| Ravager menerobos daun (AI Rust) | TPP | Daun di antara ia dan target | difoto (`fight_ai_ravager`): menerobos daun lalu menyeruduk, gerak halus |
| Shulker membuka dan menembak (AI Rust) | TPP | Ada pemain | difoto (`fight_ai_shulker`): terbuka dan menembak, diam di tempat; tutupnya tampak melayang terlalu tinggi (bukan dari AI, belum dicari) |
| Zoglin, hoglin, brute menyerbu (AI Rust) | TPP | Ada pemain | difoto (`fight_ai_zoglin`, `fight_ai_hoglin`, `fight_ai_brute`): berjalan halus, berhenti di dekat pemain, ayunan kepala tanpa berputar di tempat |
| Warden meraung, mendatangi, memukul (AI Rust) | TPP | Kena serang dari jauh | difoto (`fight_ai_warden`): raungan penuh, jalan, ayunan, layar pemain menggelap; lompatan ala laba-laba yang terlihat di film pertama sudah diperbaiki |
| Breeze meluncur, menembak, melompat (AI Rust) | TPP | Ada pemain | difoto (`fight_ai_breeze`), di dalam kotak barrier supaya tidak keluar gambar |

## Serangan zombie yang terlihat dan bangkit

Prosedural di `Clutch.java`; bangun memakai `get_up` yang sudah ada, juga pada villager dan zombie villager.

| Gerak | Dilihat | Isi | Adegan |
|---|---|---|---|
| Zombie mencengkeram dan menggigit | TPP | kedua tangan meraih, badan condong menurut tinggi korban, kepala menyambar dan miring | `fight_bed_bite` |
| Korban meronta | TPP | tangan mendorong, kepala menghindar, tersentak saat digigit; yang tidur meronta hanya setelah digigit, kaki ikut | `fight_bed_bite` |
| Bangun dari ranjang | TPP | `get_up` 1,6 kali lebih cepat, bergeser halus dari ranjang ke lantai | `fight_bed_bite` |
| Mayat bangkit | TPP | `get_up` dari telentang, arah sama dengan mayatnya | `fight_turn` |

## Villager sebagai manusia (tahap 28a-1)

Villager, pedagang keliling, dan zombie villager digambar dengan badan pemain, jadi semua baris di atas yang berlaku untuk orang (napas, langkah, siku, lutut, luka, ragdoll, diikat) berlaku juga untuk mereka. Semuanya TPP. Difilmkan dengan adegan `fight_folk_*`.

| Nama | Pemicu | Detik | Status |
|---|---|---|---|
| Gaya jalan sendiri (panjang langkah, ayunan, irama) | Selalu, tetap per orang | loop | difoto (`fight_folk_walk`, `fight_folk_hurt`) |
| Melirik sekitar; yang beruban agak menunduk | Selalu | loop | jadi |
| Menawarkan barang | Memegang barang | 0,25 | difoto (`fight_folk_cycle`) |
| Bekerja: tangan menggapai dan menepuk | Sedang bekerja di tempat kerjanya | loop | difoto (`fight_folk_cycle`) |
| Bersorak | Sesudah raid dimenangkan | loop | difoto (`fight_folk_cycle`) |
| Menggeleng | Menolak (penghitung murung vanilla) | loop | jadi, belum difoto |
| Makan atau minum | Memakai barang | loop | jadi, belum difoto |
| Berkedip | Jeda sendiri 2,5 sampai 6 detik | 0,15 | difoto (`fight_folk_cycle`) |
| Ekspresi tenang, sakit, takut, marah, senang (dua tingkat) | Rasa sakit, panik, kena pukul, menolak, berdagang | berangsur | difoto (`fight_folk_face`); marah belum difoto khusus |
| Mata tertutup | Tidur, pingsan, mati | loop | difoto (`fight_folk_sleep`) |

Perubahan sudut lengan terbesar dalam satu tick pada film `fight_folk_cycle` (diam, kerja, sorak, dagang, ganti profesi, berulang) sekitar 4,6 derajat. Lengan yang dulu mendadak lurus sudah tidak ada karena lengan bersilang tidak ada lagi.
