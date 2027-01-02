# Tahap 7a: inti pertarungan

Bagian pertama tahap 7. Server tes (144) dan self-test (42 dari 42) lulus. Belum dimainkan dengan tangan.

## Yang jalan

- Satu pukulan punya empat bagian: ancang-ancang, tebas, lanjutan, pulih. Bilahnya yang melukai, bukan klik: bagian tubuh pertama yang tersentuh yang luka. Balok menghentikan bilah.
- Sharpness, fire aspect, knockback, looting, keausan, kritis, statistik, PvP, mode kreatif, dan event serangan mod lain tetap berlaku karena pendaratannya lewat serangan Minecraft sendiri.
- Klien hanya bilang "tekan" dan "lepas". Klaim kena dari klien ditolak.
- Golongan senjata: pedang, kapak, pisau, tombak, gada, dua tangan besar, perisai, tangan kosong, seadanya, busur. Dikenali dari tag `realhumancraft:weapon/<golongan>` (bisa diisi data pack), lalu jenis vanilla, lalu damage dan kecepatan serang.
- Lelah, luka, lemah, atau mabuk: lebih lambat, lebih lebar, sering meleset. Lengan yang hilang atau patah tidak memukul; yang lain ganti.
- Zombie, skeleton, piglin, dan illager mengayun dengan jalur yang sama. Otaknya tidak diubah.
- `combat = false` di pengaturan server mengembalikan serangan Minecraft.

## Cara main

| Yang dilakukan | Hasil |
|---|---|
| Klik kiri | pukulan ringan |
| Geser mouse sedikit lalu klik | tebas dari kanan atau kiri, dari atas, atau tusuk |
| Klik berkali-kali | kombo sampai 5 |
| Tahan klik kiri | pukulan berat |
| Sambil lari, melompat, jongkok | pukulan khusus |
| Tangan kosong, lihat ke bawah dekat orang | tendang |
| Klik kiri saat menangkis | hantam dengan perisai |
| Membidik balok | menambang seperti biasa, kecuali kuda-kuda terangkat dan musuh dekat |

Pengaturan klien **Kuda-kuda bertarung**: sendiri, dengan tombol, atau tidak pernah. **Barang tanpa kuda-kuda** untuk mematikannya per barang.

## Lama pukulan (tick) dan berapa pukulan sampai roboh / mati

Jangkauan dalam balok dari mata. Damage memakai bahan besi. Kena: dada, kepala, lengan bawah kanan.

| Golongan | Ancang | Tebas | Lanjut | Pulih | Jangkauan | Damage | Villager | Zombie | Pemain |
|---|---|---|---|---|---|---|---|---|---|
| Pedang | 5,0 | 4,0 | 1,6 | 6,0 | 3,0 | 6 | 3/6, 1/3, 10/36 | >99, 2/2, >99 | 3/7, 1/3, 10/37 |
| Kapak | 8,0 | 6,2 | 2,9 | 6,0 | 2,8 | 9 | 2/4, 1/2, 5/14 | >99, 1/1, 21/21 | 2/3, 1/2, 9/11 |
| Tangan | 5,0 | 4,0 | 1,3 | 6,0 | 2,2 | 1 | 36/>99, 12/45, 36/>99 | >99, 23/23, >99 | 36/>99, 12/52, 36/>99 |
| Tombak | 6,5 | 5,1 | 2,4 | 6,0 | 3,8 | 9 | 2/58, 1/1, 8/>99 | >99, 1/1, >99 | 2/58, 1/1, 8/>99 |
| Gada | 11,5 | 9,0 | 4,2 | 7,4 | 2,8 | 6 | 10/>99, 1/4, 10/>99 | >99, 3/3, >99 | 10/>99, 1/4, 10/>99 |
| Perisai | 5,0 | 4,0 | 1,3 | 6,0 | 2,2 | 1 | 36/>99, 12/49, 36/>99 | >99, 25/25, >99 | 36/>99, 12/50, 36/>99 |
| Seadanya | 7,2 | 5,6 | 2,6 | 6,0 | 2,6 | 4,5 | 12/>99, 4/5, 12/>99 | >99, 3/3, >99 | 12/>99, 4/5, 12/>99 |
| Busur | 5,0 | 4,0 | 1,3 | 6,0 | 2,4 | 1 | 36/>99, 12/45, 36/>99 | >99, 24/24, >99 | 36/>99, 12/45, 36/>99 |

Angkanya dari tes `blowsuntildownanddead` (pukulan kena penuh, jeda 0,5 detik); sedikit berubah tiap jalan karena luka memakai acak. Pedang besi ke dada polos: roboh 3 sampai 4 kali, dibiarkan mati sekitar 28 detik kemudian; baju besi kira-kira 6, berlian 10. Kedalaman luka ikut bagian bilah dan kecepatannya: ujung menyerempet dangkal, tengah bilah dalam.

## Yang tersisa

- 7c, 7d, dan irisan pertama 7e sudah jadi (lihat bagiannya di bawah). Yang tersisa dari ketiganya tertulis di baris "Belum" masing-masing.
- **Makan dan minum lewat IK (2 Januari 2027):** lihat `animasi-terpasang.md` kelompok 5. Tidur dan duduk belum IK.
- **Menyarungkan senjata (2 Januari 2027):** ganti ke tangan kosong dari senjata jarak dekat membuat tangan kembali ke pinggul, atau ke punggung untuk kapak, tombak, senjata besar, dan gada. Gerakannya kebalikan dari mencabut (`strike.rs`, gerak `SHEATHE`), dan senjatanya tetap terlihat di tangan sampai tersimpan.
- **Kuda-kuda manual (2 Januari 2027):** sekarang dikirim lewat server, jadi pemain lain melihat kuda-kuda yang sama.
- Serangan vanilla pemain ke makhluk bertubuh hanya lewat bilah. Mod yang memanggil `Player.attack` sendiri akan ditolak, kecuali fake player.
- Tusukan ke lengan yang jauh dari tangan pemegang senjata bisa kena dada dulu, karena jalur bilahnya melintang.
- **Tendangan dan langkah menyamping (2 Januari 2027):** tendangan sekarang ditekuk dulu, dilecutkan dengan pinggul memutar dan lengan seberang mengayun ke belakang, lalu kaki ditekuk balik sebelum turun. Lutut juga memutar pinggul. Berjalan ke samping saat kuda-kuda membuat kaki bergeser: kaki depan membuka, kaki belakang menyusul, tanpa menyilang.


# Tahap 7b (sebagian)

| Yang dilakukan | Hasil |
|---|---|
| Tahan R (tanpa perisai) | senjata atau kepalan menyilang di depan badan; menahan serangan dari depan, memakan napas; jebol kalau kehabisan napas |
| Tekan R sesaat sebelum kena (6 tick + jeda jaringan, paling banyak 4) | parry: lawan terpental dan tidak bisa apa-apa sebentar (lebih lama kalau ia berlari) |
| Klik kiri dalam 25 tick setelah parry | serangan balik, 1,6 kali lebih kuat |
| R sambil S, A, atau D | menghindar mundur atau ke samping, memakan napas |

- Ancang-ancang bisa dibatalkan ke tangkis.
- Dua bilah yang bertemu: keduanya terpental, ada percikan dan dentang; yang jauh lebih lemah senjatanya lepas.
- Pukulan keras ke lengan bawah yang memegang senjata, atau patah, menjatuhkannya sebagai barang biasa.
- Jeda sekejap saat kena, pandangan tersentak, bunyi daging, tulang, kayu, logam, atau zirah (`hitStop`, `hitSounds`, `shake` di pengaturan klien).
- Kena dari belakang atau saat tidur lebih parah. Mob lebih sering meleset dalam gelap.
- Pukulan tidak lagi melempar orang: dorongan dibatasi, hanya ledakan yang melempar. Pukulan apa pun tidak mengangkat kaki lebih dari sekitar 0,3 blok; Knockback mendorong lebih jauh sepanjang tanah. Belum dibatasi: lemparan golem dan hoglin.
- Perisai di tangan kedua yang diangkat sesaat sebelum kena juga parry; selain itu blok vanilla seperti biasa.
- Serangan yang menunggu jeda jaringan hanya mendarat dengan senjata yang mengayunnya.

## Senjata tertancap

- Tusukan dalam atau pukulan berat (pedang, kapak, pisau, tombak, dua tangan) bisa tertinggal di badan (lebih sering di tulang), di perisai, atau di kayu kalau ayunannya luput. Potongan ringan hampir tidak pernah. Peluang dan dalamnya dihitung `strike.rs` dari dalam luka, Sharpness, keausan, tenaga, dan apa yang kena. Kreatif tidak pernah.
- Blok yang bisa menahan bilah: tag `realhumancraft:catches_blades`.
- Barangnya pindah saat itu juga dari tangan ke satu tempat saja: daftar tertancap di badan, atau entitas `lodged` (kayu dan perisai). Kalau tempatnya hilang (badan dibuang, anggota badan putus, `bodysim heal`, blok dihancurkan, perisai disimpan, pemegangnya mati) barangnya jatuh dan tidak pernah hilang sendiri. Jadi tidak bisa tergandakan atau lenyap.
- Cabut dengan tombol yang sama seperti mencabut panah (G), dengan membidik senjatanya; siapa saja boleh. Badan yang rebah dicabut sambil berlutut; yang berdiri, perisai, dan kayu disentak sambil berdiri: tiap sentakan berat badan ke belakang, lutut menekuk, dan bilahnya mengendur sedikit. Senjata di badan rebah dipegang dua tangan. Di tulang lebih lama. Luka berdarah lagi saat bilahnya keluar. Tendangan ke badan menjatuhkan senjatanya.
- Mob mencabut senjatanya sendiri kalau dekat, sementara itu bertangan kosong.

## Mob pintar

Skeleton, piglin, dan illager bersenjata jarak dekat (bukan zombie, penyihir, atau pemanah). Diputuskan `native/mind/src/melee.rs` sekali jalan untuk semuanya: membaca ancang-ancang lalu menangkis, parry, atau mundur menurut kepandaiannya; paling banyak dua menyerang satu sasaran sekaligus, yang lain mengitari di samping dan belakang; menunggu celah setelah ayunan yang luput; yang luka parah kabur dan bersembunyi. Kepandaian dan nyali dari UUID per jenis, kepandaian ikut tingkat kesulitan. 40 mob sekitar 0,04 ms sekali pikir (tiap 2 tick). Sakelar server **`cleverMobs`** (bawaan nyala); mati juga kalau `combat = false`.

- Illager tidak memakai model manusia: ancang-ancang dan tangkisnya digambar di lengannya, tapi lebih kaku daripada skeleton.
- Saat menyentak senjata di kayu atau perisai, tangan bisa berhenti sedikit di bawah gagang yang mencuat ke samping.
- Berlutut mencabut dari badan rebah memakai gerak mencabut panah dengan dua tangan; genggamannya belum selalu pas di gagang.

# Tahap 7c: lempar, gulat, penghabisan, menyerah, ikat

Tombol dan aturan klik kanan ada di KEYBINDS.md; daftar gerak di animations.md.

- **Lempar** (`Throws`, `Thrown`): server dan garis bidik memakai fungsi terbang yang sama. Barang menancap di badan, perisai, atau kayu lewat jalur senjata tertancap, atau jatuh jadi barang biasa; selalu tepat satu pemegang. Perisai dan parry tepat waktu menahan. Suara benturan menarik zombie. Garis: config klien `throwLine` (off, short, full).
- **Pegangan** (`Grapple`, `Posture`): kerah dari depan, kunci leher dari belakang atau saat lawan terpental. Cekikan bekerja lewat fisiologi (udara ke otak), bukan timer. Zombie dan skeleton tidak bisa dicekik; zombie menggigit. Gulat di tanah memakai pose (satu telentang, satu mengangkang), bukan ragdoll, supaya terbaca dari mata; kotak kena orang lain masih menganggap keduanya tegak. Peluang lepas dari kekuatan dan stamina keduanya.
- **Penghabisan**: hanya pada yang rebah, pingsan, atau hampir habis; tidak pada bayi, yang menyerah, atau yang terikat. Yang masih kuat bisa menangkisnya.
- **Menyerah**: illager, villager, piglin yang kalah membuang senjata dan berlutut, memakai keberanian yang sama dengan `melee.rs`.
- **Tali**: lead atau benang (tag `realhumancraft:ties_hands`). Tersimpan di save, pelan-pelan longgar. Untuk pemain: config server `tiePlayers`.

Belum: borgol (menyusul), reputasi, penjara, dan saksi (tahap 10). Mob tidak mencengkeram atau melempar atas kemauannya sendiri. Belum dicoba dengan dua pemain sungguhan.

# Tahap 7d (bagian pertama): jongkok, tiarap, lompat

Tombol ada di KEYBINDS.md, daftar gerak di animations.md.

- **Jongkok** menggantikan pose vanilla. Aturan sneak vanilla (berhenti di tepi, kotak badan, klik sambil jongkok) tetap.
- **Langkah:** server menilai seberapa keras langkah dari tanah di bawahnya (wol, karpet, tanah, rumput: nyaris senyap kalau mengendap atau tiarap, teredam kalau berjalan tegak; kerikil, daun, kayu, air paling keras), jongkok atau tidak, zirah logam, pincang, dan terengah, lalu memberikannya ke pendengaran zombie yang sudah ada. Dihitung hanya untuk sasaran zombie, sekali tiap pikir.
- **Tiarap** (`Prone`): server yang memutuskan; setinggi perenang sehingga muat di celah satu blok, dan tidak pernah berdiri ke langit-langit (juga setelah relog atau siuman). Berakhir saat mati, pingsan, rebah, menunggang, masuk air, elytra, dipegang atau diikat. Jauh lebih lambat, tidak bisa lompat, zombie baru melihatnya dari 5 blok, bidikan busur lebih lurus. Merayap dengan luka di lengan bawah, tulang kering, dada, atau perut: sakit, lebih lambat, berdarah lagi, dan di tanah atau kerikil bisa infeksi (perban mencegah dua yang terakhir).
- **Lompat:** tinggi dan jauhnya tetap vanilla; kaki terluka menurunkan tinggi (sudah ada) dan sekarang juga sakit.

Belum: memanjat tepian, bergelantungan, duduk, villager dan mob yang tiarap, pengalihan perhatian, baju kotor, ditarik kaki atau diinjak secara khusus saat tiarap. Belum dicoba dengan dua pemain sungguhan.

# Tahap 7d (bagian kedua): memanjat tepi, bergelantungan, duduk

Hanya pemain. Tombol ada di KEYBINDS.md, gerak di animations.md, logika di `Perch.java`.

- **Panjat** baru mulai setelah lompatan gagal: lompat masih ditahan, masih menekan maju ke dinding, sudah lewat puncak, dan tepinya 1 sampai 2 blok dari tanah tempat melompat (dari air juga bisa). Butuh napas; ditolak kalau lengan rusak atau hilang, kaki tidak bisa berjalan, dua tangan penuh, atau tidak ada ruang di atas. Tidak bisa di es, blok yang melukai, pagar, dan tembok.
- **Bergelantungan:** dari jongkok di tepi lalu lompat, atau meraih saat jatuh (makin tinggi jatuhnya dan makin buruk lengannya makin sering meleset). Lama bertahan dari napas, lengan, dan zirah. Blok hilang, pukulan keras, pingsan, mati, keluar, atau pindah dimensi membuat jatuh; jarak jatuh dihitung dari tempat lepas.
- **Duduk:** jongkok + Z. Di tanah, di tepi (kaki menggantung), di slab atau tangga. Napas pulih lebih cepat. Kena pukul, masuk air, pingsan, atau alas hilang langsung berdiri. Kotak badan jadi lebih pendek. Tidak disimpan: sesudah memuat ulang sudah berdiri.
- Server yang memutuskan; klien pemain mengikuti jalur yang sama dari angka yang sama.

Belum: villager memanjat atau duduk sendiri (juga mengobrol dan makan sambil duduk), klik kanan untuk duduk, bertumpu ke dinding atau kursi, menghadap selain empat arah, tepi di sudut luar (geser berhenti di ujung), kaki yang benar-benar menyentuh tonjolan blok. Duduk di tepi hanya menggeser gambar badan, kotak badannya tetap di tempat berdiri. Belum dicoba di server terpisah dengan jeda jaringan dan belum dengan dua pemain.

# Tahap 7e (irisan pertama): senjata dan alat vanilla dalam 3D

Pedang, kapak, beliung, sekop, cangkul (keenam bahan), trisula, gada, busur, busur silang, panah, gunting, pemantik, joran, dan obor tampil 3D di tangan, di tanah, dilempar, tertancap, di bingkai, dan di kepala. Inventaris dan hotbar tetap memakai ikon datar.

- **Pembuat:** `python3 art-source/items3d.py` menulis model dan tekstur (digambar sendiri) ke `src/main/resources/resourcepacks/item_models`. Jangan diedit tangan.
- **Bentuk:** tiap model berbaring di tempat gambar datar vanilla (pegangan, panjang, bidang, transformasi tampilan sama), jadi pose, sapuan bilah, jangkauan, lemparan, dan senjata tertancap tidak berubah.
- **Paket resource:** dinyalakan sekali saat pertama jalan (catatan di `config/realhumancraft-item-models.seen`); pemain mematikannya di layar paket resource. Paket lain yang membawa model item ini menang. Paket yang hanya mengganti tekstur hanya mengubah ikon.
- **Tanah:** model tanah lebih sederhana (sekitar 40 sisi). Dengan 500 pedang besi di tanah, semuanya terlihat (satu kali ukur, 1280x720, dua klien berjalan bersamaan): tanpa Sodium 134 FPS (vanilla 116), dengan Sodium dan Iris 396 FPS (vanilla 504). Atlas blok tetap 1024x512.
- **Trisula di tangan** memakai model 3D bawaan Minecraft; model mod ini untuk di tanah, bingkai, dan tertancap.

Belum (makanan, buku, ember, dan fisika item menyusul di irisan kedua di bawah): item mod, item di rak, instancing, ikon datar untuk yang sangat jauh, bagian item yang bergerak, ukur FPS dengan 50 villager pemegang alat.

# Tahap 7e (irisan kedua): barang jatuh tergeletak, makanan, buku, wadah, bahan

- **Tergeletak** (`LyingItems`, `Resting`; hanya gambar di klien, entitas dan memungutnya tetap vanilla): barang berjungkir selagi melayang, memantul sekali, lalu rebah di permukaan di bawah kedua ujungnya (tanah, slab, tangga, bibir anak tangga). Benda pipih dan panjang rebah di sisinya dengan arah acak yang tetap (dari id entitas); balok duduk di satu sisi. Tumpukan jadi onggokan kecil (1/2/3/4/5 salinan seperti vanilla). Di air mengapung dan terombang sedikit miring. Lava tidak diperlakukan khusus. Berlaku untuk semua item termasuk dari mod lain, dengan transformasi tanahnya sendiri; yang menggambar dirinya sendiri (peti, perisai, kepala) tetap vanilla. Permukaan baru dilihat ulang hanya kalau posisi balok barang atau balok di bawahnya berubah.
- Pengaturan klien **`itemsLie`** (bawaan nyala; mati = vanilla). Renderer tidak dipasang kalau `itemphysic` atau `itemphysiclite` ada.
- **Model baru** (dibuat `art-source/items3d.py`, tekstur digambar sendiri): apel, apel emas (juga yang dimantrai), roti, wortel, kentang, kentang panggang, bit, irisan semangka, kue kering, semua daging dan ikan mentah serta matang (sapi, babi, ayam, domba, kelinci, kod, salmon), daging busuk, beri, empat buku, kertas, peta kosong, ember (kosong, air, lava, susu, salju), botol, ramuan (biasa, lempar, menetap; warna hanya di cairan), mangkuk dan sup, tongkat, tulang, benang, lead, tiga batangan, berlian, zamrud, batu bara, arang.
- **Ukur** (satu klien bergantian, 500 barang campur di layar, Sodium dan Iris, `crowd_items`): model mod ini dengan barang rebah 265 dan 267 FPS; vanilla 221 dan 231 FPS.
- **Sudah dicek dari irisan pertama:** kilau mantra, bilah daya tahan, pedang di kepala, pedang jatuh rebah, trisula dilempar, dan paket resource lain yang membawa `iron_sword` menang.

Belum: kompas dan jam (jarumnya lewat banyak bingkai model, dibiarkan vanilla), peta terisi (punya gambarnya sendiri), ember berisi ikan, item mod ini sendiri, model lain yang tidak disebut di atas. Permukaan tidak dilihat ulang kalau hanya balok di bawah ujung barang yang berubah. Salinan di onggokan memakai tinggi tanah salinan pertama.

# Pose orang terikat (koreksi)

- **Pose** (`hold.rs` TIED): lengan di belakang badan, lengan bawah bersilang, siku keluar, bahu ditarik. Tangan dan siku diukur pada badan, jadi bungkuk dan goyangan tidak membuat lengan menembus badan. Badan villager dan illager lebih tebal, lengannya dibuat lebih ke belakang. Berjalan: langkah hanya separuh ayunan vanilla dan bahu bergoyang. Bangun dari berlutut dihaluskan 5 tick.
- **Tali** (`RopeView`): lapisan gambar yang diukur dari lengan yang sedang digambar, tanpa simulasi. Tiga lilitan di tiap pergelangan, ikatan yang merangkul keduanya, simpul, dan dua ujung pendek. Tali tuntun menggantikan garis lama.
- **Tangan tidak bisa dipakai** (server): selain yang sudah ditolak, sekarang juga mematahkan balok, memungut barang, menukar tangan, sisa pakai item dan peti yang sedang terbuka saat diikat, serta mob terikat membuka pintu, memanen, memungut, memanah, atau memanggil taring.
- **Belum:** ikatan kaki, borgol, penjara, mati rasa. Menjatuhkan barang (tombol Q) masih bisa. Orang terikat yang terkapar ragdoll tidak digambari tali.
