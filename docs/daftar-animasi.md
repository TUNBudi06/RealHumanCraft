# Daftar lengkap animasi RealHumanCraft

Dibuat 1 Januari 2027.

Ini daftar semua animasi yang harus ada di RealHumanCraft, dikelompokkan per kategori, dengan acuan gaya dan kedalaman GTA IV (reaksi fisik ala Euphoria), RDR2 (NPC hidup dan kebiasaan kecil), Fresh Animations (mob Minecraft yang ekspresif) dan Hytale (gerak lincah bergaya blok). Acuan hanya untuk rasa dan kelengkapan, tidak ada aset yang disalin.

## Cara baca

- **[ADA]:** sudah tertulis di rencana (prompt.md sampai prompt-lanjutan-10), nomor ide disebut kalau ada.
- **[BARU]:** tambahan dari daftar ini, belum ada di rencana.
- **Variasi:** ikut aturan variasi di lanjutan 10. Idle minimal 10 variasi, gerakan yang sering muncul 4 sampai 6, gerakan jarang minimal 2. Angka di tiap baris adalah minimal.
- **Satu render:** FPP adalah kamera di kepala model TPP, jadi semua animasi di sini otomatis berlaku untuk FPP dan TPP sekaligus. Bagian Khusus FPP hanya berisi penyesuaian kamera dan tangan.
- **Lapisan:** tiap animasi adalah keyframe Blockbench ditambah lapisan prosedural Rust (IK kaki dan tangan, napas, kedip, spring-damper, penghalus reaksi dan animasi), lalu bisa diambil alih active ragdoll atau ragdoll XPBD.
- **Kondisi tubuh:** hampir semua gerak punya versi cedera, capek, takut, mabuk, tua, dan sambil membawa barang. Ini tidak ditulis ulang di tiap baris, tapi tetap wajib.

## 1. Gerak dasar dan lokomosi

- [ADA] Jalan normal, 6 var, gaya ikut sifat, umur, emosi, tinggi badan (163, 1910)
- [ADA] Lari, 6 var, badan condong dulu sebelum mulai (penghalus animasi)
- [BARU] Jogging santai dan sprint penuh dibedakan, 4 var masing-masing
- [ADA] Lari panik, 4 var, tangan tak teratur, menoleh ke belakang (165)
- [BARU] Mulai jalan atau lari dari diam (langkah pertama), 4 var
- [ADA] Ngerem dari lari 1 sampai 3 langkah, 4 var (1904)
- [ADA] Belok melengkung, badan miring ke dalam (1903)
- [BARU] Putar di tempat 90 dan 180 derajat dengan langkah kaki, 4 var
- [BARU] Jalan mundur, 4 var
- [BARU] Jalan menyamping kiri dan kanan di luar mode bertarung, 4 var
- [ADA] Langkah di tanjakan, turunan, tangga blok, 8 cara naik dan turun tangga (1905, animasi-tangga.md)
- [ADA] Jalan di lumpur, salju, pasir (166)
- [BARU] Jalan di es, terpeleset kecil lalu seimbang lagi, 4 var
- [BARU] Jalan di air sebetis dan sepinggang, kaki diangkat tinggi, 4 var
- [BARU] Jalan menembus semak, rumput tinggi, dedaunan, tangan menyibak, 4 var
- [BARU] Jalan di jalur sempit atau balok, tangan terbuka menjaga seimbang, 2 var
- [ADA] Jongkok realistis dan jalan jongkok (30)
- [ADA] Mengendap pelan (167)
- [ADA] Tiarap dan merayap siku-lutut (31)
- [BARU] Berguling dari tiarap ke samping, tengkurap ke telentang, 2 var
- [BARU] Transisi berdiri ke jongkok ke tiarap dan balik, langsung dari lari (lempar badan ke tanah), 4 var
- [ADA] Lompat dengan ancang-ancang, pose di udara, mendarat sesuai tinggi (34)
- [BARU] Lompat di tempat, lompat jauh sambil lari, turun dari tepi, 4 var masing-masing
- [ADA] Mendarat keras: terhuyung atau berguling (34)
- [ADA] Memanjat tepi 1 sampai 2 blok (35)
- [BARU] Melompati pagar atau penghalang rendah (vault), 4 var
- [BARU] Menunduk lewat celah rendah, 2 var
- [ADA] Naik turun ladder, goyah kalau luka, 8 cara dan 10 variasi diam di ladder (173, animasi-tangga.md)
- [ADA] Naik vine dan scaffolding, turun ladder merosot cepat, 2 var (animasi-tangga.md)
- [ADA] Pegangan terakhir di tepi lalu naik atau jatuh (75)
- [BARU] Bergelantungan dan geser di tepi, 2 var
- [ADA] Mencari pegangan di tempat tinggi atau sempit (1919)
- [BARU] Berenang gaya dada, gaya bebas saat sprint, menyelam, naik ke permukaan, 4 var masing-masing
- [BARU] Mengapung diam, menginjak air di tempat, 4 var
- [BARU] Naik dari air ke darat atau ke perahu, 2 var
- [ADA] Jalan membawa beban berat, memikul, dua tangan (164, 1913)
- [ADA] Pincang kiri atau kanan sesuai luka (150, 1954)
- [ADA] Jalan pakai kruk, tongkat, prostetik, kursi roda (disabilitas di lanjutan 5)
- [ADA] Sempoyongan setelah pingsan atau mabuk (lanjutan 3)
- [ADA] Menghindar ke samping atau berguling di pertarungan (59)
- [BARU] Tersandung kecil tanpa jatuh, 6 var (kaki kena tepi blok, akar, anak tangga)

## 2. Idle dan kebiasaan kecil

Semua idle minimal 10 variasi, dicampur berbobot sesuai kondisi tubuh dan emosi, tidak boleh sama dua kali berturut-turut.

- [ADA] Idle netral: pindah tumpuan kaki, silang tangan, garuk kepala, meregang, lihat sekeliling (1902)
- [ADA] Kedip dan napas acak per orang (1901)
- [ADA] Idle capek, lapar, mengantuk, kedinginan habis hujan (146-149)
- [ADA] Idle pincang, tangan cedera, pusing, mual (150-153)
- [ADA] Idle sedih, takut, marah, senang (154-157)
- [ADA] Idle memegang senjata, obat atau perban, makanan (158-160)
- [ADA] Idle memegang senjata api: betulkan pegangan, cek magasin, usap laras (1942)
- [ADA] Kaget lalu tenang bertahap (161)
- [ADA] Mata mengikuti hal menarik lalu balik kerja (1911)
- [ADA] Usap keringat, tangan di lutut, atur napas (1917)
- [ADA] Memegang bagian tubuh yang sakit (1915)
- [BARU] Idle bosan: ketuk kaki, main jari, tendang kerikil, siul, bersenandung
- [BARU] Idle gelisah saat menunggu: lirik jam matahari atau langit, mondar-mandir pendek
- [BARU] Idle bersandar ke dinding, pagar, tiang, pohon, sesuai tempat (gaya RDR2)
- [BARU] Idle tangan di saku, tangan di pinggang, tangan di belakang badan
- [ADA] Bersin, batuk, gatal (sakit ringan di lanjutan 5)
- [BARU] Menguap lebar sambil meregang tangan ke atas
- [BARU] Mengucek mata, memijat tengkuk, memutar bahu yang pegal
- [BARU] Membetulkan baju, topi, sabuk, tas; menepuk debu dari celana
- [BARU] Menggaruk: kepala, lengan, punggung (meraih susah), kaki kena nyamuk
- [BARU] Mengusir lalat atau serangga dari muka
- [BARU] Meludah ke samping (warga kasar atau mabuk, sesuai sifat)
- [BARU] Mengendus udara saat mencium sesuatu (masakan, asap, bau busuk)
- [BARU] Melihat ke langit saat mendung atau petir
- [BARU] Mengecek isi tas atau kantong uang
- [BARU] Menggosok tangan saat dingin atau sebelum kerja
- [BARU] Menunduk melihat kaki atau sepatu berlumpur lalu menghentak
- [BARU] Idle sesuai profesi: pandai besi memutar bahu, petani melihat tanaman, penjaga melihat jauh
- [BARU] Idle sesuai umur: anak gelisah dan lompat kecil, lansia memegang pinggang
- [BARU] Idle duduk: goyang kaki, bertopang dagu, bersandar, menatap kosong
- [BARU] Idle malam: menatap api unggun atau lentera, menghangatkan tangan
- [BARU] Idle setelah bertarung: napas berat, cek luka sendiri, lihat mayat, tangan gemetar
- [BARU] Idle trauma: tersentak mendengar suara, melamun, memeluk diri (2150)

## 3. Transisi dan postur

- [ADA] Blending 150 sampai 400 ms di semua pergantian, tanpa pose lompat (lanjutan 3, 2254)
- [ADA] Batas kecepatan sendi, ancang-ancang dan sisa gerak (penghalus animasi)
- [ADA] Duduk dan berdiri dengan tumpuan lutut, kursi, dinding (162)
- [ADA] Duduk sesuai tempat: kursi, bangku, tanah, tepi blok kaki menggantung, tangga (174, 36, 1916)
- [ADA] Pose duduk: selonjor, jongkok, bersila, bersandar (1916)
- [BARU] Duduk ke tanah dari berdiri tanpa tumpuan dan sebaliknya, 4 var
- [BARU] Berbaring ke tanah, miring, telentang, tengkurap, dan bangun lagi, 4 var
- [ADA] Bangun dari pingsan bertahap 3 sampai 6 detik (lanjutan 3)
- [ADA] Bangun dari jatuh terlentang (15)
- [BARU] Bangun dari tengkurap, dari miring, dari posisi terlipat, 4 var masing-masing (active ragdoll ke animasi)
- [BARU] Berlutut satu kaki dan dua kaki, lalu berdiri, 4 var
- [BARU] Masuk dan keluar kasur, tarik selimut, 4 var
- [BARU] Berdiri dari kursi sambil mendorong meja, 2 var
- [BARU] Balik badan cepat saat dipanggil dari belakang, 4 var
- [BARU] Transisi jalan ke jongkok ke mengambil barang tanpa berhenti, 2 var
- [BARU] Postur dasar per orang: tegap, bungkuk, condong, bahu turun (dari sifat, umur, capek)
- [BARU] Postur membawa bayi atau anak di pinggang, 2 var
- [ADA] Keluar masuk mode bertarung 250 sampai 400 ms (148)

## 4. Interaksi benda, pintu, lingkungan

- [ADA] Tangan menyentuh benda beneran lewat IK ke titik pegang (1906)
- [ADA] Buka dan tutup pintu: dorong, tarik gagang (172)
- [BARU] Buka pintu pelan sambil mengintip, buka pintu buru-buru, tendang pintu sampai terbuka, 4 var
- [ADA] Mendobrak pintu terkunci pakai tendangan atau bahu (93)
- [ADA] Menahan pintu dari dalam, memasang palang dan papan barikade (2203, 2209)
- [BARU] Mengunci dan membuka kunci pintu, ketuk pintu, 4 var
- [BARU] Trapdoor, gerbang pagar, jendela: buka, tutup, melompat keluar jendela
- [ADA] Mengambil barang dari tanah, lebih lambat kalau punggung sakit (175)
- [BARU] Menaruh barang ke tanah, melempar barang pelan ke orang, 4 var
- [ADA] Menyerahkan barang ke orang lain dengan IK (1906)
- [BARU] Menerima barang, memeriksa, lalu menyimpan ke tas, 4 var
- [BARU] Buka peti dan barrel: angkat tutup, membungkuk melihat isi, tutup, 4 var
- [BARU] Pakai crafting table, furnace (masukkan bahan, kipas api), anvil, grindstone, loom
- [ADA] Menarik tuas dan menekan tombol (1906)
- [BARU] Menyalakan dan mematikan obor, lentera, lilin, api unggun
- [BARU] Meletakkan dan menghancurkan blok: sekop menggali, beliung mengayun, kapak menebang, tangan kosong memukul, 6 var per alat
- [ADA] Menambang realistis dengan alat kerja tukang (penambang lanjutan 6)
- [BARU] Menebang pohon: ayun, cek arah jatuh, mundur saat pohon tumbang
- [BARU] Menanam, menyiram, memanen, mencangkul, 4 var masing-masing
- [BARU] Memakai dan melepas armor per bagian: helm, baju, celana, sepatu, 2 var
- [BARU] Ganti baju di rumah (pakaian lanjutan 5)
- [BARU] Membaca buku atau papan pengumuman, menulis di buku, 4 var
- [BARU] Melihat peta dan kompas, menunjuk arah, 2 var
- [BARU] Membunyikan lonceng desa, tiup peluit (peluit di lanjutan 5)
- [BARU] Memasang dan mengambil item frame, lukisan, papan tanda
- [BARU] Memakai tempat tidur untuk set spawn: duduk di tepi lalu rebah
- [BARU] Mengisi dan menuang ember, botol, 2 var
- [BARU] Memancing: lempar kail, tunggu, sentak, tarik ikan, 4 var
- [BARU] Memberi makan hewan, menuntun hewan pakai tali, menggiring ternak
- [BARU] Mengelus, menepuk, menggendong hewan kecil
- [ADA] Memakai mesin, tuas, PLC dan HMI buatan mod (lanjutan 8, 2076)
- [BARU] Mengetik di panel HMI, memutar katup air, menyambung kabel, 2 var
- [ADA] Menutup mata saat silau, menutup telinga saat ledakan (169, 170, 1918)
- [ADA] Mundur selangkah kaget melihat sesuatu (171)
- [BARU] Menggeser perabot berat dengan dorongan badan, 2 var

## 5. Makan, minum, tidur, kebersihan

- [ADA] Makan dan minum beranimasi dengan tangan FPP (acuan gaya lanjutan 3)
- [BARU] Makan per jenis makanan: roti disobek, apel digigit, sup disendok, daging dikunyah lama, 4 var masing-masing
- [BARU] Makan di meja: duduk, potong, suap, minum, lap mulut, 6 var
- [BARU] Makan sambil berdiri atau jalan, sambil kerja istirahat, 4 var
- [BARU] Minum dari botol, cangkir, ember, sumur, sungai dengan tangan ditangkup, 4 var
- [BARU] Tersedak makanan atau minuman lalu batuk, 2 var
- [ADA] Muntah dan mual (sakit dan keracunan)
- [BARU] Memasak: aduk panci, balik daging, tiup api, cicip, 4 var
- [BARU] Menghidangkan makanan dan membereskan piring, 2 var
- [ADA] Tidur di kasur dengan pose alami (2148)
- [BARU] Pose tidur: telentang, miring kiri dan kanan, meringkuk, tengkurap, 10 var, berganti posisi di malam hari
- [ADA] Mendengkur dan mengigau (lanjutan 6, 8, 9)
- [ADA] Jatuh dari kasur saat mimpi buruk atau diserang (10, 2191)
- [BARU] Bangun tidur: meregang, duduk di tepi kasur, menguap, kucek mata, 6 var
- [BARU] Tertidur di kursi atau sambil duduk, kepala terangguk, 4 var
- [BARU] Tidur di tanah atau kantong tidur saat perjalanan, 4 var
- [ADA] Mandi dan mencuci (lanjutan 3, 5)
- [BARU] Cuci muka dan tangan di ember atau sungai, 4 var
- [BARU] Sikat gigi, sisir rambut, cukur, 2 var masing-masing
- [ADA] Mencuci pakaian dan menjemur (lanjutan 3, 5)
- [ADA] Buang air di jamban (lanjutan 5, 8)
- [ADA] Menyapu rumah dan halaman (lanjutan 3, 5, 9)
- [BARU] Mengelap meja, menata barang, membersihkan darah di lantai, 4 var
- [BARU] Membuang sampah dan mengosongkan pispot, 2 var

## 6. Kerja dan profesi villager

Tiap gerakan kerja minimal 4 sampai 6 variasi, ditambah versi capek, cedera, dan keahlian (pemula canggung, ahli rapi).

- [ADA] Kerja dengan alat kerja tukang, memakai tangan dominan (lanjutan 6, 1920)
- [ADA] Petani: mencangkul, menanam, menyiram, memanen, mengangkut karung (pertanian lanjutan 7)
- [ADA] Peternak: memerah susu, mencukur domba, memberi makan, membersihkan kandang (lanjutan 7)
- [BARU] Tukang jagal: menyembelih, memotong daging di talenan, menggantung daging
- [BARU] Nelayan: menebar jala, memancing dari dermaga, membersihkan ikan
- [ADA] Pandai besi: menempa di anvil, memompa ubub, mencelup besi panas, mengasah (70)
- [BARU] Pembuat senjata dan perkakas: meluruskan bilah, memasang gagang, menguji tajam
- [BARU] Pembuat armor: memukul pelat, memasang tali kulit, mengukur badan pembeli
- [BARU] Pembuat panah: meraut batang, memasang bulu, menguji busur
- [BARU] Penyamak kulit: merentang kulit, mengerik, menjahit
- [BARU] Tukang batu: memahat batu, memasang batu bata, mengaduk adukan
- [ADA] Tukang bangunan: pasang balok, naik scaffolding, memikul bahan (lanjutan 5, 2181-2190)
- [BARU] Tukang kayu: menggergaji, menyerut, memaku, mengukur
- [BARU] Penenun dan gembala: memintal wol, menenun di loom, menggiring domba
- [BARU] Pustakawan dan juru tulis: menata rak, menulis, mencap surat
- [BARU] Pembuat peta: menggambar peta, mengukur dengan alat, menunjuk di peta
- [ADA] Dokter dan perawat: periksa pasien, jahit, operasi, rawat (skin dan animasi lanjutan 5)
- [ADA] Penambang: menambang, memasang penyangga, membawa senter UV dan obor biru (lanjutan 6, 2160)
- [ADA] Penjaga dan patroli: jalan patroli, berdiri jaga, menyorot lentera, memeriksa orang (2160, patroli lanjutan 10)
- [BARU] Penjaga gerbang: membuka dan menutup gerbang, memeriksa barang bawaan
- [ADA] Pedagang dan warung: melayani, menimbang, menghitung perak, menata dagangan (2116, 1857)
- [ADA] Bankir: menghitung koin, mencatat, menukar bijih (Bank lanjutan 5)
- [ADA] Kusir dan kurir: mengemudi kereta, memuat barang, mengantar surat (lanjutan 5)
- [ADA] Perajin kendaraan: merakit roda, memasang as, mengecat (lanjutan 5)
- [ADA] Penjaga kandang dan pandai besi kuda: memasang tapal, memberi makan kuda (lanjutan 5)
- [ADA] Guru: menulis di papan, menunjuk, membagi buku (sekolah lanjutan 6)
- [ADA] Tukang listrik dan operator: memasang kabel, naik tiang, membaca alat ukur (lanjutan 8)
- [BARU] Juru masak kedai: memasak banyak panci, membawa nampan, menuang minuman
- [BARU] Tukang cuci, penjahit, tukang cukur: mencuci, menjahit baju, memotong rambut
- [BARU] Penjaga penjara: mengunci sel, memberi makan tahanan, menuntun tahanan (2011)
- [ADA] Penggali kubur: menggali, menurunkan jenazah, menimbun (kematian dan duka lanjutan 5)
- [BARU] Istirahat kerja: duduk di peti, minum, ngobrol, makan bekal, 6 var
- [BARU] Kerja berdua: menggotong balok, menarik gergaji dua orang, oper barang berantai
- [ADA] Luka di tempat kerja: jari terpukul palu, punggung salah angkat (lanjutan 5)

## 7. Sosial dan emosi

- [ADA] Gerak mulut ikut suku kata, ekspresi wajah, kontak mata saat bicara (tubuh saat bicara lanjutan 5)
- [ADA] Gestur bicara: angguk, geleng, angkat bahu, menunjuk arah (1912)
- [ADA] Ekspresi wajah naik turun bertahap (1907)
- [ADA] Jaga jarak pribadi dan minggir saat papasan (1909)
- [ADA] Menyapa pemain dan warga (sapaan lanjutan 9 bagian B)
- [BARU] Sapaan: lambai, angkat topi, angguk, tepuk bahu, jabat tangan, 6 var sesuai kedekatan
- [BARU] Pamitan dan melambai dari jauh, 4 var
- [ADA] Memeluk dan menepuk bahu saat menghibur (lanjutan 5)
- [ADA] Tertawa, menangis (lanjutan 3, 5)
- [BARU] Tertawa kecil, tertawa terbahak sampai pegang perut, menahan tawa, 4 var
- [BARU] Menangis diam, terisak, meraung, mengusap air mata, 4 var
- [BARU] Marah: menunjuk muka, menghentak kaki, membanting barang, 4 var
- [BARU] Bertengkar dua orang: saling dorong, saling tunjuk, dilerai orang ketiga (86)
- [BARU] Malu dan canggung: menunduk, menggaruk tengkuk, memalingkan muka
- [BARU] Bangga dan senang: dada membusung, kepalan tangan kemenangan, tepuk tangan, 4 var
- [BARU] Kaget kabar buruk: tangan ke mulut, terduduk lemas, 4 var
- [BARU] Berbisik: mendekat, tangan menutup mulut, lirik sekitar
- [BARU] Menguping: pura-pura sibuk sambil miringkan kepala
- [BARU] Curiga: menyipit, melipat tangan, mengamati dari atas ke bawah
- [ADA] Memohon, mundur, menyerahkan barang saat diancam (84)
- [ADA] Menyerah berlutut dan mengangkat tangan (83, 168)
- [BARU] Mengusir: kibas tangan, menunjuk ke luar, menutup pintu di depan muka
- [ADA] Tawar-menawar dan jual beli (1858)
- [BARU] Gestur tawar: geleng sambil angkat tangan, pura-pura pergi, jabat tangan sepakat
- [ADA] Obrolan antar villager yang terlihat (lanjutan 5)
- [BARU] Ngobrol kelompok 3 sampai 5 orang: bergantian bicara, yang lain mendengar dan bereaksi
- [ADA] Menari dan hiburan bersama (lanjutan 5)
- [BARU] Menari berpasangan, menari sendiri, tepuk tangan ikut irama, 6 var
- [BARU] Bermain musik: seruling, gendang, kecapi (pakai note block), 2 var
- [BARU] Bersulang dan minum di kedai, mabuk bernyanyi, 4 var
- [ADA] Pacaran dan pernikahan warga (sosial dan keluarga lanjutan 3)
- [BARU] Bergandengan tangan, duduk berdua, mencium pipi atau kening (warga dewasa), 2 var
- [ADA] Duka: meratapi jenazah, menutup mata mayat (1201, duka lanjutan 5)
- [BARU] Berdiri di depan kubur, menaruh bunga, menunduk diam, 4 var
- [ADA] Reaksi warga terhadap mayat (2040)
- [BARU] Jijik: mundur, menutup hidung, muntah melihat gore (reaksi ke gore lanjutan 5)

## 8. Anak dan lansia

- [ADA] Tahap umur mengubah gerak: bayi, anak, remaja, dewasa, lansia (siklus umur lanjutan 6)
- [BARU] Bayi: digendong, disusui botol, menangis, tidur di ayunan, merangkak, 4 var masing-masing
- [BARU] Balita: jalan goyah, jatuh duduk, minta digendong mengangkat tangan
- [ADA] Menggendong anak atau bayi (lanjutan 5, 6, 8, 10)
- [BARU] Cara gendong: di pinggang, di dada, di punggung, di bahu, 4 var
- [ADA] Anak bermain (lanjutan 5, 6, 10)
- [BARU] Permainan anak: kejar-kejaran, petak umpet, lompat tali, main lempar bola, main pedang kayu, 4 var masing-masing
- [BARU] Anak: lari lincah dan canggung, lompat-lompat, menarik baju orang tua, merajuk
- [ADA] Sekolah: duduk di bangku, angkat tangan, menulis (sekolah lanjutan 6)
- [BARU] Anak dimarahi: menunduk, cemberut, kabur; anak digendong menangis dibujuk
- [BARU] Remaja: bersandar malas, nongkrong berkelompok, mencoba berlatih pedang
- [ADA] Lansia: jalan lebih lambat dan bungkuk (163, 1910)
- [BARU] Lansia: pegang pinggang saat berdiri, jalan pakai tongkat, duduk lama di bangku, 4 var
- [BARU] Lansia: tangan gemetar halus, menyipit membaca, dipapah keluarga
- [BARU] Lansia bercerita ke anak-anak yang duduk melingkar, 2 var
- [ADA] Orang tua menjaga anak saat bahaya (keluarga lanjutan 6)
- [BARU] Menarik anak ke belakang badan, menutupi anak dengan badan, lari sambil menggendong

## 9. Pertarungan tangan kosong

- [ADA] Kuda-kuda tangan kosong, tubuh menekuk penuh gaya Mo’ Bends (150)
- [ADA] Pukulan lurus, hook, uppercut, 4 var masing-masing (daftar gerakan per senjata lanjutan 6)
- [ADA] Tendangan depan dan samping, lutut, siku, sundulan (69, lanjutan 6)
- [ADA] Dorong, bekap, banting, kunci leher, cekik, cengkeram kerah (62, lanjutan 6)
- [ADA] Lepas dari cekikan: sikut, injak kaki, benturkan kepala (98)
- [ADA] Bergulat berdua di tanah dengan ragdoll aktif (lanjutan 6)
- [ADA] Pukulan ke ulu hati dan selangkangan (1208)
- [BARU] Jab cepat beruntun dan pukulan ayun lebar orang mabuk atau tak terlatih, 4 var
- [BARU] Menangkis dengan lengan, menunduk, mundur menghindar, 4 var
- [BARU] Menangkap tangan lawan lalu memelintir, 2 var
- [BARU] Tendangan ke orang yang sudah jatuh, injak, 2 var
- [BARU] Menarik rambut atau baju, menyeret lawan, 2 var
- [BARU] Menindih lawan dan memukul dari atas, yang di bawah menutupi muka, 4 var
- [BARU] Menjambak dan mencakar (perkelahian warga tak terlatih), 2 var
- [BARU] Adu dorong bahu, menjegal kaki, 2 var
- [BARU] Tangan sakit setelah memukul keras: kibas tangan, pegang buku jari
- [ADA] Lelah bertarung: napas terengah, ayunan makin pelan (90)

## 10. Senjata tajam dan tumpul

Isi wajib tiap set senjata (lanjutan 6): kuda-kuda, serangan ringan 3 arah atau lebih, serangan berat ditahan, kombo 3 sampai 5, serangan lari, lompat, jongkok, tangkis, parry, reaksi ditangkis, nyangkut, serangan penutup, sarungkan dan cabut.

- [ADA] Empat fase serangan: ancang-ancang, ayunan, kena, pulih (157)
- [ADA] Kuda-kuda per senjata dan jalan menyamping menghadap lawan (149, 151)
- [ADA] Pedang: tebas miring, datar, dari atas, tusuk, parry lalu balas, dorong gagang (lanjutan 6)
- [ADA] Kapak: ayun dari bahu, kait perisai atau kaki, hantam belakang kepala kapak, tertancap (lanjutan 6)
- [ADA] Pisau dan belati: genggam biasa dan terbalik, tusuk beruntun, tikam belakang, rangkul lalu tusuk (lanjutan 6)
- [ADA] Tombak: tusuk dan tarik, sabet batang, tahan terjangan, lempar (lanjutan 6)
- [ADA] Palu, gada, tongkat: ayun atas kepala, ayun samping, sodok, patahkan lutut (lanjutan 6)
- [ADA] Senjata dua tangan besar, putaran badan penuh (99, lanjutan 6)
- [ADA] Perisai: angkat, dorong, hantam pinggir, tahan panah, pecah (79, lanjutan 6)
- [ADA] Dua senjata bergantian kiri dan kanan (lanjutan 6)
- [ADA] Senjata seadanya: obor, sekop, cangkul, garpu jerami, batu, botol, kursi, papan (94, 95)
- [ADA] Serangan dari belakang, sambil lari, dari atas (66, 80, 81)
- [ADA] Bentrok bilah dan adu kuat (163)
- [ADA] Senjata nyangkut di perisai atau tulang, dicabut (63, 58)
- [ADA] Senjata menancap di pintu, pohon, meja (161)
- [ADA] Senjata terlepas dari tangan dan diambil lawan (68, 87)
- [ADA] Serangan penutup per senjata (167)
- [ADA] Ganti senjata: cabut dari pinggang, punggung, sarung (103)
- [BARU] Inspect senjata tajam: lihat bilah, raba mata pisau, cek keseimbangan, 6 var
- [BARU] Membersihkan darah dari bilah dengan kain atau lengan baju, 4 var (71)
- [BARU] Mengasah di batu asah dan grindstone, 4 var (70)
- [BARU] Memutar senjata di tangan (pamer), untuk yang ahli saja, 4 var
- [BARU] Salam sebelum duel: angkat bilah ke muka, tunduk, 2 var (91)
- [BARU] Meleset dan kehilangan keseimbangan, tersandung ke depan, 4 var
- [BARU] Tangkisan jebol: senjata terlempar ke samping, badan terbuka, 4 var
- [BARU] Memotong tali, rumput, semak dengan bilah, 2 var

## 11. Busur, crossbow, trident, lempar

- [ADA] Kuda-kuda memanah, tarik tali dengan bahu dan punggung, napas goyang bidikan (155)
- [ADA] Busur: tarik, tahan, lepas, ambil panah kedua dari tempat panah (lanjutan 6)
- [BARU] Tangan gemetar kalau tali ditahan terlalu lama, lepas tali tak sengaja, 2 var
- [BARU] Panahan cepat beruntun untuk pemanah ahli, 2 var
- [ADA] Crossbow: isi ulang injak dan tarik, bidik dari bahu (lanjutan 6)
- [ADA] Pemanah dekat lawan memukul dengan busur atau mundur (lanjutan 6)
- [BARU] Trident: tusuk, ancang-ancang lempar, tarik balik dengan Loyalty, berenang dengan Riptide, 4 var
- [ADA] Lempar pisau, kapak, tombak, batu dengan garis lintasan (67, 97, 101)
- [ADA] Lemparan ditangkis atau dihindari (102)
- [BARU] Lempar bola salju, telur, ramuan splash, ender pearl, 2 var masing-masing
- [BARU] Lempar granat atau bom buatan: cabut pin, ancang-ancang, lempar atas dan lempar bawah, 4 var
- [BARU] Mencabut panah dari mayat atau sasaran jerami untuk dipakai lagi, 4 var
- [BARU] Latihan di lapangan: menembak sasaran, mengecek hasil (177)

## 12. Senjata api

Berlaku untuk 15 senjata (4 pistol, 2 SMG, 4 AR, 2 DMR, 3 sniper), rasa Bodycam. Animasi umum minimal 4 sampai 6 variasi per senjata, idle minimal 10.

- [ADA] Idle memegang senjata api, 10 var (1942)
- [ADA] Inspect: putar senjata, cek laras, tarik kokang sedikit (1941)
- [ADA] Naik ke bidik ke bahu, bidikan berbobot, tahan napas sniper (aim Bodycam)
- [ADA] Recoil per senjata: laras, tangan, bahu tersentak lalu balik (recoil Bodycam)
- [ADA] Isi ulang magasin lepas: penuh, taktis, darurat, tangan cedera, jongkok, tiarap (daftar senjata lanjutan 10)
- [ADA] Isi ulang revolver satu per satu dan speedloader
- [ADA] Isi ulang stripper clip (SKS, Kar98k) dan bolt action
- [ADA] Isi peluru satu per satu ke magasin (1928)
- [ADA] Cek sisa peluru dengan melihat magasin (isi ulang Bodycam)
- [ADA] Ganti mode tembak dengan jempol (1923)
- [ADA] Senjata macet, kokang manual beberapa variasi (1924)
- [ADA] Lari membawa senjata, gaya beda tiap jenis (1943)
- [ADA] Lompat dan mendarat, senjata terayun (1944)
- [ADA] Ganti senjata, cabut dari sarung paha atau punggung (1945, 1926)
- [ADA] Tembak dari pinggang, jongkok, tiarap (1946, 1947)
- [ADA] Pistol satu tangan kalau lengan cedera (1948)
- [ADA] Condong kiri dan kanan mengintip, berlindung di balik tembok (Bodycam)
- [ADA] Senjata dekat tembok diangkat atau ditarik ke dada (1927)
- [ADA] Bidikan gemetar karena detak jantung, darah, takut (1929)
- [ADA] Pasang dan lepas peredam, senter, teropong (1921, 1922, 1925)
- [BARU] Senapan dibawa santai: di bahu, di selempang, laras ke bawah saat jalan di desa, 4 var
- [BARU] Mengacungkan senjata ke orang tanpa menembak, menurunkan senjata tanda damai, 4 var (84)
- [BARU] Pistol whip: memukul pakai gagang atau popor, 4 var
- [BARU] Tembak buta dari balik penutup, senjata diangkat di atas atau samping tembok, 2 var
- [BARU] Tembak sambil mundur dan sambil jalan menyamping, 4 var
- [BARU] Tembak dari atas kuda atau kereta, 2 var
- [BARU] Tembak sambil berbaring telentang setelah jatuh, 2 var
- [BARU] Pindah bahu (bidik kiri), 2 var
- [BARU] Sniper: pasang bipod di tepi blok, atur teropong, kokang bolt tanpa turun bidikan, 4 var
- [BARU] Isi ulang saat lari dan isi ulang panik dengan peluru jatuh, 4 var
- [BARU] Senjata kosong: klik kosong, lihat senjata, buang atau ganti ke pistol, 4 var
- [BARU] Membersihkan senjata: bongkar, sikat laras, oles minyak, rakit lagi, 2 var (perawatan lanjutan 10)
- [BARU] Memungut selongsong dan magasin kosong dari tanah, 2 var (1965)
- [BARU] Mengisi peluru ke kantong atau sabuk peluru, 2 var
- [BARU] Menyerahkan senjata ke orang lain, laras dijaga ke bawah, 2 var
- [ADA] NPC baku tembak: ditekan, isi ulang di tempat aman, bersihkan ruangan, panik menembak asal (1981-1990)
- [BARU] Isyarat tangan tim: tunjuk arah, tahan, maju, mundur, diam, 6 var (dipakai penjaga dan bandit)

## 13. Reaksi kena serangan

Gaya GTA IV: tubuh bereaksi dari arah dan bagian yang kena, lalu berusaha tetap berdiri sebelum menyerah ke ragdoll.

- [ADA] Hit stop 40 sampai 90 ms dan kamera bergetar ke arah pukulan (159)
- [ADA] Terhuyung ke arah pukulan lalu kembali ke kuda-kuda (153)
- [ADA] Status: terhuyung, hilang seimbang, berlutut, jatuh, terlucuti (166)
- [ADA] Kena pukul dari depan, belakang, kiri, kanan untuk semua mob (set gerakan per mob lanjutan 9)
- [ADA] Reaksi tertembak per bagian dan kaliber: jatuh, berlutut, tetap lari (2199)
- [ADA] Tertembak di kaki pincang atau jatuh, di tangan senjata lepas (1954)
- [ADA] Senjata menancap: lawan memegang bilah yang menancap (160)
- [BARU] Reaksi per bagian: kepala tersentak, bahu terpelintir, perut terlipat, paha tertekuk, 4 var masing-masing
- [BARU] Kena di kepala saat memakai helm: kepala terpental, linglung sebentar, 4 var
- [BARU] Tangan refleks ke luka setelah kena, lalu melihat darah di tangan, 4 var
- [BARU] Menahan sakit sambil tetap melawan (gigi dikatup, napas pendek), 4 var
- [BARU] Kaget diserang dari belakang: terlonjak, balik badan, 4 var
- [BARU] Terdorong ke dinding lalu merosot, 2 var
- [BARU] Reaksi ditekan tembakan: menunduk, merunduk lari, menutup kepala, 6 var (1981)
- [BARU] Reaksi kena benda tumpul di perut: terbatuk, membungkuk (1208)
- [ADA] Telinga berdenging dan linglung setelah ledakan (lanjutan 5)
- [ADA] Tersengat lebah dan alergi (lanjutan 5)
- [BARU] Reaksi kena api: menepuk baju yang terbakar, berguling memadamkan api, lari panik, 4 var
- [BARU] Reaksi tersetrum listrik: kaku bergetar, terlempar dari sumber, 2 var (listrik lanjutan 8)
- [BARU] Reaksi kena racun atau gas: batuk, mata berair, memegang leher, 4 var
- [BARU] Reaksi kena benda jatuh dari atas: tunduk melindungi kepala, 2 var
- [ADA] Reaksi serangan balik setelah parry (85)

## 14. Jatuh, ragdoll, Euphoria

Ragdoll utama XPBD, active ragdoll untuk tubuh yang masih sadar (mirip Euphoria: otot berusaha menjaga seimbang, melindungi kepala, meraih pegangan).

- [ADA] Limbung sebelum ambruk, meraih sesuatu (17)
- [ADA] Mencengkeram luka saat jatuh (18)
- [ADA] Tangan menahan saat jatuh, cedera pergelangan (1914)
- [ADA] Ragdoll nyangkut di pagar, tangga, perabot (1)
- [ADA] Berguling di tangga dan lereng (2, 2192)
- [ADA] Ragdoll di air: mengapung, tenggelam, terbawa arus (3, 2193)
- [ADA] Tertindih pasir, blok, pohon tumbang (7)
- [ADA] Jatuh bersama saat bergulat (6)
- [ADA] Jatuh menimpa orang lain (12)
- [ADA] Tersungkur saat kaki kena sambil lari (13)
- [ADA] Menangkap orang yang jatuh (14)
- [ADA] Terdorong jatuh ke belakang, kepala terbentur (15)
- [ADA] Tersandung mayat atau benda statis; benda dinamis hanya didorong (16, koreksi tersandung)
- [ADA] Terpental dari ledakan (72)
- [ADA] Jatuh dari kuda, kaki tersangkut sanggurdi terseret (73)
- [ADA] Ditabrak kereta, minecart, mob besar (74)
- [ADA] Ragdoll di kendaraan saat tabrakan atau terbalik (9)
- [ADA] Terpental hantaman iron golem (hantaman iron golem lanjutan 10)
- [ADA] Ragdoll di ambang pintu menahan pintu tetap terbuka (2192)
- [ADA] Ragdoll di kasur tetap pose tidur, selimut ikut tertarik (2148)
- [BARU] Active ragdoll jaga seimbang: kaki menapak cepat, tangan mengayun, kadang berhasil tidak jatuh, 6 var
- [BARU] Melindungi kepala dengan lengan saat jatuh ke belakang atau berguling, 4 var
- [BARU] Jatuh dari tempat tinggi: tangan dan kaki meronta di udara sebelum mendarat, 4 var
- [BARU] Terpeleset di es, darah, lumpur: kaki meluncur, jatuh duduk atau telentang, 4 var
- [BARU] Tersandung lalu lari tertatih beberapa langkah sebelum jatuh atau seimbang, 4 var (gaya GTA IV)
- [BARU] Terlempar menabrak dinding lalu merosot, menabrak kaca dan menembusnya, 2 var
- [BARU] Jatuh dari tangga ladder: tangan lepas satu, menggantung, lalu jatuh, 2 var
- [BARU] Jatuh ke air dari tinggi: cipratan, tenggelam sebentar, muncul megap-megap, 2 var
- [BARU] Ragdoll menggulung di air terjun atau arus deras, 2 var
- [BARU] Bangun dari ragdoll dengan cara yang sesuai pose akhir (tengkurap, telentang, miring), 4 var masing-masing
- [BARU] Meringkuk kesakitan di tanah setelah jatuh, berguling pelan, 4 var
- [ADA] Menyeret, memanggul, membopong, menggotong korban (4, 1202, 2196)
- [BARU] Tubuh yang diseret: kepala terantuk, tangan terseret, baju tersingkap, ragdoll setengah aktif
- [ADA] Ragdoll mob khusus: slime kempes, blaze rontok, wither jatuh berat, laba-laba meringkuk (2200)

## 15. Luka, sekarat, mati

Tanpa HP: mati hanya karena sebab nyata, jadi tiap sebab punya tahapan gerak sendiri.

- [ADA] Kaget sebelum pingsan atau sekarat, lutut lemas duluan (lanjutan 3)
- [ADA] Lemas setelah bangun, sempoyongan 10 sampai 60 detik (lanjutan 3)
- [ADA] Sentakan terakhir sebelum ragdoll penuh (lanjutan 3)
- [ADA] Detik-detik terakhir: otot berkedut, napas tersengal, rahang terbuka (1201)
- [ADA] Kejang saat sekarat, keracunan, gegar (5, 2197)
- [ADA] Pegangan terakhir: meraih kaki orang, pintu, rumput (2194)
- [ADA] Merangkak kabur dengan jejak darah (2144)
- [ADA] Pura-pura mati (lanjutan 5)
- [ADA] Pingsan karena pukulan kepala (61)
- [BARU] Kehabisan darah: makin pucat, makin pelan, duduk bersandar, kepala jatuh, 4 var
- [BARU] Sesak napas atau paru luka: megap-megap, memegang dada, batuk darah, 4 var (77)
- [BARU] Tercekik atau tenggelam: meronta lalu melemah, 2 var
- [BARU] Serangan jantung: memegang dada, berlutut, roboh, 2 var
- [BARU] Kelaparan dan kehausan parah: lemas, jalan menyeret, duduk tak mau bangun, 2 var
- [BARU] Keracunan: muntah, kejang perut, gemetar, 4 var
- [BARU] Luka bakar parah: meringkuk, tidak mau disentuh, 2 var
- [ADA] Mati otak atau koma: tubuh diam bernapas, tanpa reaksi (1205)
- [BARU] Sekarat sambil bicara ke orang di dekatnya, menggenggam tangan penolong, 4 var
- [BARU] Memanggil tolong: melambai lemah, berteriak, merangkak ke arah orang, 4 var
- [ADA] Patah tulang terbuka terlihat (19)
- [ADA] Organ keluar dan memegang perut (76)
- [BARU] Memegang tunggul anggota yang putus, syok menatap, 4 var
- [BARU] Gemetar syok setelah luka berat, 4 var
- [BARU] Menekan luka sendiri untuk hentikan darah, 4 var
- [BARU] Mayat: kaku mayat bertahap, mata tertutup oleh orang lain, dibungkus kain (kematian dan duka lanjutan 5)
- [ADA] Cacat dan pemulihan mengubah gerak sehari-hari (lanjutan 5)

## 16. Medis

Semua item medis punya tahapan dan bisa batal kalau diserang atau bergerak (lanjutan 3). Tiap tindakan ada versi untuk diri sendiri dan untuk orang lain.

- [ADA] Suntik: buka tutup, tusuk, tekan, cabut, tekan bekas, titik suntik ikut obat (lanjutan 3)
- [ADA] Mencabut panah atau proyektil bertahap (lanjutan 3)
- [ADA] Perban: lilit, ikat, lepas perban lama (lanjutan 3)
- [ADA] Mengobati orang lain tepat di bagian tubuhnya (2198)
- [ADA] Layar tubuh interaktif: pilih bagian lalu obati (pengobatan per bagian lanjutan 4)
- [ADA] Pertolongan di tempat dan medis tambahan (lanjutan 3)
- [ADA] Bius lokal darurat, bius total, pembalik bius (2145, bius lanjutan 10)
- [ADA] Sadar di tengah operasi: pasien meronta (2147)
- [ADA] Napas buatan untuk kelebihan bius (2146)
- [BARU] CPR: tekan dada berirama, tiup napas, cek nadi di leher, 4 var
- [ADA] Defibrilator (lanjutan 1, 4)
- [BARU] Pasang tourniquet: lilit, putar batang, kunci, catat waktu, 4 var
- [BARU] Menekan luka dengan kain atau tangan sambil menunggu bantuan, 4 var
- [ADA] Menjahit luka dengan jarum dan benang (lanjutan 1, 3, 4)
- [ADA] Amputasi dan operasi (lanjutan 1, 3, 4)
- [BARU] Operasi bertahap: cuci tangan, pakai sarung tangan, sayat, jepit, jahit, pasien ditutup kain, 2 var tiap tahap
- [ADA] Bidai dan gips (lanjutan 4, 5)
- [BARU] Meluruskan tulang patah atau sendi lepas, pasien menjerit, 2 var
- [ADA] Infus dan transfusi di lipatan siku (lanjutan 3)
- [BARU] Menggantung kantong infus, mengatur tetesan, memegang tiang infus sambil jalan, 2 var
- [ADA] Tandu: mengangkat pasien ke tandu, menggotong berdua (lanjutan 1, 3, 4)
- [BARU] Memeriksa pasien: raba dahi, lihat pupil dengan lentera, dengar dada, tekan perut, 6 var
- [BARU] Minum obat: telan pil, minum ramuan pahit, meringis, 4 var
- [BARU] Mengoles salep atau membersihkan luka dengan air dan alkohol, pasien meringis, 4 var
- [BARU] Membalut kepala, mata, tangan, kaki; memasang penyangga lengan (sling), 2 var masing-masing
- [BARU] Berjalan dengan perban di mata: meraba-raba, 2 var
- [BARU] Memandikan dan menyuapi pasien yang lemah, 2 var
- [BARU] Pasien di kasur rumah sakit: mengerang, berbalik pelan, mencoba bangun, 6 var
- [BARU] Pasien meronta ditahan dua orang sebelum bius, 2 var
- [BARU] Menolong orang tertindih: menggali, mengangkat balok bersama (7)
- [ADA] Menarik korban dari air dan meletakkan di tepi (8)
- [ADA] Penyelamatan dari kerumunan zombie (2149)
- [ADA] Medis zombie dan penawar (medis zombie lanjutan 4)
- [BARU] Melahirkan dan merawat bayi baru lahir (bidan), 2 var

## 17. Zombie

Zombie biasa seukuran manusia, tidak terbakar matahari tapi buta di cahaya matahari langsung, mencium darah, mencengkeram lalu menggigit.

- [ADA] Jalan terseok tidak rata, kepala dan lengan tidak serempak, 6 var (animasi zombie lanjutan 4)
- [ADA] Menoleh ke suara, mengendus bau darah, lari pendek saat mengejar (lanjutan 4)
- [ADA] Tersandung, merangkak kalau kaki rusak, bangkit dari tanah kaku (lanjutan 4, 6)
- [ADA] Mencengkeram lalu menggigit dengan tarikan, korban meronta (4, 2195)
- [ADA] Dimakan hidup-hidup bertahap, berebut mangsa tarik-menarik (2141, 2142)
- [ADA] Sisa mayat bangkit jadi zombie merangkak (2143)
- [ADA] Zombie di air: berat, jalan di dasar, menyeret korban ke bawah (8)
- [ADA] Zombie terjebak menggedor dan mengerang (9)
- [ADA] Ragu dengan cahaya, melambat (10)
- [ADA] Mengikuti jejak darah (11)
- [ADA] Buta di sinar matahari: jalan pelan, tersandung, meraba-raba (aturan indra zombie)
- [ADA] Kena senter UV atau obor biru: menutup muka, mundur, meraba (senter UV)
- [ADA] Berlindung di tempat gelap siang hari (2151)
- [ADA] Sarang di gua: berdiri diam bergoyang, bangun kalau dengar suara (2152)
- [ADA] Idle sesuai tempat: bersandar ke pohon, mengendus pintu, bergoyang di gua (2246)
- [ADA] Gedor pintu, dorong bersama, tangan masuk lewat jendela pecah (2201, 2202, 2204)
- [ADA] Mengitari rumah mencari jalan, menunggu di luar (2205, 2206)
- [ADA] Naik tangga dengan animasi mendaki, jatuh terguling (2208)
- [ADA] Zombie mantan warga membawa cacat, gips, prostetik (7)
- [BARU] Idle zombie lain: rahang membuka menutup, kepala miring patah, tangan menggantung berayun, 10 var
- [BARU] Mengerang dan mendongak mencium udara, 4 var
- [BARU] Menerjang dari jarak dekat, menubruk korban sampai jatuh bersama, 4 var
- [BARU] Memakan mayat sambil jongkok, menoleh kalau ada suara, 4 var
- [BARU] Mengunyah daging, menarik dengan gigi, darah di mulut, 4 var
- [BARU] Kena tembak di badan: tersentak tapi tetap maju, 6 var
- [BARU] Kena di kepala: langsung lemas jadi ragdoll, 4 var
- [BARU] Bangkit setelah mati (warga jadi zombie): kejang, duduk patah-patah, berdiri, 4 var
- [BARU] Zombie tanpa lengan mendorong pakai badan, tanpa rahang mencakar, 2 var
- [BARU] Zombie menggapai dari bawah pagar atau dari lubang, 2 var
- [BARU] Zombie anak: lebih cepat, merangkak di bawah meja, 4 var
- [BARU] Husk dan drowned versi mod: husk berjalan di pasir, drowned basah lunglai, 4 var
- [BARU] Zombie villager disembuhkan: gemetar, berlutut, kembali sadar bingung, 2 var

## 18. Mob vanilla satu per satu

Set dasar tiap mob sudah [ADA] di lanjutan 9 dan 10: idle 10 var, jalan, lari, makan, minum, tidur, kaget, kena pukul dari arah pukulan, pincang, mati ke ragdoll, ditambah napas, kedip, telinga dan ekor spring-damper, IK kaki. Baris di bawah hanya gerak khusus per mob.

### Ternak dan hewan darat

- **Sapi dan mooshroom:** [ADA] kibas ekor usir lalat, mengunyah (2248); [BARU] berbaring melipat kaki, menjilat hidung, melenguh kepala naik, diperah diam
- **Babi:** [ADA] berguling di lumpur (2248); [BARU] mengendus tanah, menggali dengan moncong, berdesakan di palung makan
- **Ayam:** [ADA] mematuk, mandi debu (2248); [BARU] mengepak sayap, bertengger, mengerami telur, kabur berkotek
- **Domba:** [BARU] makan rumput kepala turun, lompat kecil anak domba, bergerombol ikut pemimpin, menggeliat habis dicukur
- **Kelinci:** [BARU] lompat zig-zag, berdiri dua kaki waspada, membersihkan muka, menggali
- **Kambing:** [BARU] memanjat tebing, menanduk, berdiri dua kaki, mengembik kepala terangkat
- **Kuda, keledai, bagal, llama:** lihat bagian 19; llama [BARU] meludah, telinga rebah saat marah, berjalan berkafilah
- **Unta:** [BARU] duduk dan bangun bertahap, dash, mengunyah, dua penunggang bergoyang
- **Armadillo:** [BARU] menggulung jadi bola saat takut, mengintip lalu membuka
- **Sniffer:** [BARU] mengendus tanah, menggali bibit, bersin, berbaring malas
- **Panda:** [BARU] berguling, duduk makan bambu, bersin, malas berbaring, panda takut gemetar
- **Beruang kutub:** [BARU] berdiri dua kaki mengancam, melindungi anak, berenang, mengguncang badan basah
- **Rubah:** [BARU] melompat menerkam ke salju, tidur meringkuk, membawa item di mulut, duduk
- **Serigala dan anjing:** [ADA] menggaruk telinga, manja, tidur di kaki kasur (2249, lanjutan 9); [BARU] menggoyang badan basah, menggeram, duduk diperintah, melolong, mengendus jejak
- **Kucing dan ocelot:** [ADA] menjilat badan, menggeliat, mengikuti pemilik (2249, lanjutan 9); [BARU] mengintai lalu menerkam, mengasah kuku, melompat ke peti, ocelot mengendap
- **Kelelawar:** [BARU] menggantung terbalik, terbang acak, berkumpul di langit-langit gua
- **Burung beo:** [BARU] bertengger di bahu, menari dekat jukebox, meniru suara sambil kepala miring
- **Lebah:** [BARU] melayang di bunga, masuk sarang, marah berputar, menyengat lalu lemas
- **Allay:** [BARU] menari di note block, membawa item, berputar riang
- **Katak dan berudu:** [BARU] melompat, lidah menangkap mangsa, berkuak pipi mengembang, berudu berenang
- **Kura-kura:** [BARU] menggali dan bertelur, menarik kepala sedikit saat takut, berenang pulang ke pantai, berjemur
- **Strider:** [BARU] menggigil di luar lava, jalan di lava bergoyang, rambut berayun

### Hewan air

- **Ikan (cod, salmon, tropis, buntal):** [BARU] berenang bergerombol, menggelepar di darat, buntal mengembang dan mengempis
- **Cumi dan cumi bercahaya:** [BARU] tentakel berdenyut, semprot tinta kabur, berputar di dalam air
- **Lumba-lumba:** [BARU] melompat keluar air, menuntun pemain, bermain dengan item
- **Axolotl:** [BARU] pura-pura mati, menyerang ikan, merangkak di dasar, insang bergerak
- **Guardian dan elder guardian:** [BARU] duri keluar masuk, mata mengikuti target, laser mengisi, berenang berputar

### Golem

- **Iron golem:** [ADA] hantaman baru dengan 3 var, korban terpental (lanjutan 10), elus bunga, menemani anak, cek retakan (2247); [BARU] jalan berat mengguncang tanah, memberi bunga, retak pincang saat rusak, diperbaiki dengan besi diam
- **Snow golem:** [BARU] melempar bola salju, meleleh di panas, kepala labu miring, mengumpulkan salju

### Monster

- **Skeleton, stray, bogged:** [ADA] berderak, betulkan rahang atau lengan (2250); [BARU] tarik busur per tulang, tulang rontok saat kena, stray menggigil dingin, bogged basah berlumut
- **Wither skeleton:** [BARU] ayunan pedang batu berat, kuda-kuda tinggi, tulang hitam retak
- **Laba-laba dan laba-laba gua:** [ADA] kaki meringkuk saat mati (2200), IK 8 kaki (lanjutan 9); [BARU] memanjat dinding, menerkam, diam di langit-langit, menggigit dengan taring
- **Creeper:** [ADA] bergoyang, mengintip dari pohon, mundur dari kucing (2251); [BARU] membengkak sebelum meledak, berhenti kalau target menjauh, mengendap pelan
- **Enderman:** [ADA] miringkan kepala, pindah blok, gemetar kena hujan (2252); [BARU] menatap balik lalu menjerit, teleport dengan partikel tubuh, mulut menganga saat marah
- **Endermite dan silverfish:** [BARU] bergerak cepat bergelombang, masuk blok, berkerumun
- **Slime dan magma cube:** [ADA] memantul lalu kempes (2200); [BARU] memampat sebelum lompat, terbelah jadi kecil, magma cube mekar terbuka saat lompat
- **Phantom:** [BARU] menukik dari langit, sayap mengepak pelan, berputar di atas orang tidur
- **Witch:** [BARU] minum ramuan, melempar ramuan, terkekeh, mengaduk kuali (humanoid, pakai set manusia)
- **Pillager, vindicator, evoker, illusioner:** [BARU] pakai set manusia: pillager bidik crossbow dan bersorak, vindicator ayun kapak brutal, evoker mengangkat tangan memanggil vex, berpesta setelah raid
- **Vex:** [BARU] melayang menembus dinding, menukik dengan pedang, menjerit
- **Ravager:** [BARU] menyeruduk, mengaum memukul mundur, menggigit, diam mendengus saat ditunggangi illager
- **Blaze:** [ADA] batang rontok saat mati (2200); [BARU] batang berputar cepat saat menyerang, melayang naik turun, berasap kena air
- **Ghast:** [BARU] tentakel melambai, menangis dengan mata tertutup, membuka mata dan mulut sebelum menembak
- **Breeze:** [BARU] melompat memutar angin, memantulkan proyektil, berputar melayang
- **Piglin dan piglin brute:** [BARU] pakai set manusia: memeriksa emas, barter, menari setelah menang, marah kalau emas diambil, brute ayun kapak
- **Zombified piglin dan zoglin:** [BARU] jalan tenang lunglai, marah berkelompok; zoglin menyeruduk membabi buta
- **Hoglin:** [BARU] menyeruduk ke atas, mundur dari warped fungus, menggaruk tanah
- **Shulker:** [BARU] cangkang membuka mengintip, menembak, menutup rapat saat kena
- **Warden:** [BARU] muncul menggali dari tanah, mengendus dengan kepala, dada berdenyut, sonic boom mengisi, tentakel telinga bergetar, masuk ke tanah lagi

### Manusia dan humanoid lain

- **Villager (NPC manusia):** semua bagian 1 sampai 16 berlaku [ADA] (cara 2 lanjutan 9)
- **Wandering trader:** [BARU] menggiring llama, menggelar dagangan, minum ramuan tak terlihat saat malam, pamit menghilang

### Bos

- **Wither:** [ADA] jatuh berat saat mati (2200); [BARU] tiga kepala menoleh sendiri-sendiri, tulang rusuk mengembang, berkedip biru saat perisai aktif, menukik menabrak blok
- **Ender dragon:** [BARU] mengepak sayap berat, hinggap di pilar, menyembur napas, menyapu dengan sayap, sekarat melayang dan hancur bercahaya

## 19. Kuda dan kendaraan

Kuda tetap vanilla dengan penyesuaian kecil, jadi yang dirombak terutama animasi penunggang dan kendaraan.

- [ADA] Kuda kaget berdiri dua kaki dekat zombie, api, ledakan, darah (kuda lanjutan 5)
- [ADA] Memasang kuda ke kereta, memberi makan, menepuk leher, memasang tapal (lanjutan 5)
- [ADA] Guncangan penunggang dan kereta ikut kecepatan (lanjutan 5)
- [ADA] Tangan memegang tali kekang di FPP (lanjutan 5)
- [ADA] Jatuh dari kuda dan terseret sanggurdi (73)
- [BARU] Kuda: mengibas ekor, mendengus, menggaruk tanah dengan kuku, mengguling di tanah, minum di sungai, 10 var idle
- [BARU] Naik dan turun kuda dari kiri, naik cepat sambil lari, 4 var
- [BARU] Penunggang: duduk santai, berdiri di sanggurdi saat berpacu, menunduk saat lompat, menoleh ke belakang, 4 var
- [BARU] Menghela kuda pakai kekang dan tumit, menenangkan kuda panik, 4 var
- [BARU] Menuntun kuda jalan kaki, mengikat kuda ke pagar, 2 var
- [BARU] Menyikat kuda, memasang dan melepas pelana, 2 var
- [BARU] Kuda lelah: kepala menunduk, napas berat, busa keringat, 2 var
- [BARU] Kuda terluka pincang, jatuh dan menjatuhkan penunggang (1978)
- [ADA] Kusir di kereta: tarik kekang, perintah suara (lanjutan 5)
- [ADA] Numpang di kereta atau gerobak (lanjutan 5)
- [BARU] Penumpang: naik, duduk bergoyang, berpegangan saat belok, turun, 4 var
- [BARU] Minecart: naik, jongkok berpegangan saat cepat, terlempar saat rel putus, 2 var
- [BARU] Perahu: mendayung bergantian, mendayung berdua, terbalik dan berenang, 4 var
- [BARU] Menarik gerobak tangan sendiri, mendorong gerobak macet, 2 var
- [BARU] Memperbaiki roda kereta: mengganjal, melepas roda, memasang, 2 var
- [BARU] Babi dan strider dengan tongkat umpan: penunggang mengayun tongkat, 2 var

## 20. Cuaca dan lingkungan

- [ADA] Hujan membuat menunduk dan jalan cepat, angin kencang membuat badan condong (2255)
- [ADA] Kedinginan habis kehujanan (149, hanya tampilan tanpa suhu tubuh)
- [ADA] Warga membaca cuaca (2100)
- [BARU] Lari mencari teduh saat hujan mulai, tangan di atas kepala, 4 var
- [BARU] Mengibas air dari baju dan rambut setelah hujan atau berenang, 4 var
- [BARU] Kaget petir: tersentak, menutup telinga, anak memeluk orang tua, 4 var
- [BARU] Badai salju: jalan membungkuk, menutup muka dengan lengan, 2 var
- [BARU] Panas gurun: mengipas muka, mengusap keringat, berteduh, 4 var
- [BARU] Kabut dan gelap: jalan hati-hati tangan di depan, menyipit, 2 var
- [ADA] Menyipit dan menutup mata saat silau (1918)
- [BARU] Menghalau asap api: batuk, menutup mulut dengan kain, merunduk, 4 var
- [BARU] Memadamkan api: lempar air dengan ember, memukul api dengan kain, berantai ember, 4 var
- [BARU] Lari dari banjir atau air naik, mengangkat barang ke tempat tinggi, 2 var
- [BARU] Gempa atau ledakan jauh: oleng, berpegangan, melindungi kepala, 2 var
- [BARU] Ketinggian: takut melihat ke bawah, merapat ke dinding, lutut gemetar (1919)
- [BARU] Di gua: merunduk, meraba dinding, menoleh ke suara tetes air, 4 var
- [BARU] Di dalam air keruh atau berarus: terbawa arus, berpegangan ke batu, 2 var
- [BARU] Salju tebal: kaki tenggelam, tersandung salju, 2 var
- [BARU] Senja dan malam: menyalakan lentera sebelum gelap, menutup jendela, 2 var

## 21. Khusus FPP

Tidak ada animasi FPP terpisah. Baris ini hanya penyesuaian kamera dan tampilan tangan pada satu render yang sama.

- [ADA] Kamera di posisi mata kepala model TPP, kepala disembunyikan atau dipotong (acuan gaya lanjutan 3, 2026-12-28)
- [ADA] Goyang kamera dari kepala diredam, bisa diatur atau dimatikan (lanjutan 3)
- [ADA] Kamera ikut kepala ragdoll atau pindah ke kamera lepas saat pingsan (lanjutan 3)
- [ADA] Kamera ala bodycam dengan efek lensa lebar, bisa dimatikan (Bodycam lanjutan 10)
- [ADA] Bangun dari pingsan: kedip pelan, pandangan buram (lanjutan 3)
- [ADA] Item di tangan memakai posisi tangan dari pose yang sama, koreksi sudut kecil (lanjutan 3)
- [BARU] Melihat ke bawah memperlihatkan badan, kaki, dan item di sabuk dengan benar, tanpa tembus kamera
- [BARU] Kamera ikut hentakan badan saat mendarat, kena pukul, tersandung, dengan batas putar supaya tidak pusing
- [BARU] Kamera saat dicengkeram zombie: ditarik ke muka zombie, tangan sendiri terlihat mendorong
- [BARU] Kamera saat diseret atau dipanggul orang: melihat tanah atau punggung pembawa
- [BARU] Kamera saat tidur dan bangun: mata menutup perlahan jadi gelap, membuka dengan buram
- [BARU] Kamera saat operasi dengan bius lokal: bisa melihat dokter bekerja di bagian tubuh sendiri
- [BARU] Kamera di air: naik turun ikut kepala berenang, tangan mengayuh terlihat
- [BARU] Tes satu render: bandingkan FPP dan TPP dua pemain untuk tiap kategori di dokumen ini

## Ringkasan jumlah

Total 586 baris animasi di 21 kategori. Sebanyak 252 baris sudah ada di rencana, 321 baris baru, dan 13 baris mob berisi campuran yang sudah ada dan tambahan baru. Kategori terbesar adalah mob vanilla (53 baris, semua mob Java 1.21.1 termasuk golem, hewan air, monster, dan dua bos), lalu gerak dasar (41) dan senjata api (37).

Kalau dihitung dengan variasi minimalnya, tiap baris rata-rata 4 variasi dan tiap idle 10, jadi jumlah klip keyframe yang perlu dibuat kira-kira 2.500 sampai 3.000 sebelum lapisan prosedural Rust.
