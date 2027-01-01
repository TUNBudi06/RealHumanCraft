# Prompt lanjutan 10 (RealHumanCraft)

Lanjutan dari prompt lanjutan 9. Kerjakan setelah semua isi lanjutan 7, 8, dan 9 masuk ke rencana, kecuali ada catatan urutan lain di bawah. Semua aturan di file sebelumnya tetap berlaku (Sonnet untuk koding berat, commit atas nama pemilik mod, tick target 8 ms dan maksimal 20 ms, VRAM maksimal 3 GB dan RAM maksimal 12 GB (lihat bagian Prioritas), tanpa shader, tanpa HP).

## Prioritas: hasil maksimal, sambil dioptimasi (keputusan pemilik mod 1 Januari 2027)
- Fitur dibuat dengan hasil maksimal: jangan menurunkan detail atau memotong fitur demi kinerja.
- Tapi tiap fitur langsung dibuat ringan sejak awal ("bikin feature tapi optimasi juga supaya tidak terlalu berat"): pakai LOD, instancing, atlas, cache, hitung di Rust, thread terpisah untuk kerja berat, dan batasi jumlah partikel, decal, dan mayat. Optimasi jalan bareng fitur, bukan ditunda.
- Batas keras: VRAM maksimal 3 GB dan RAM maksimal 12 GB (heap JVM plus memori native Rust, untuk seluruh game dengan mod ini). Ini menggantikan batas memori lama (VRAM 2 GB, JVM 8-10 GB).
- Target tick 8 ms dan batas 20 ms per tick tetap jadi target kerja. Kalau satu fitur terpaksa melewatinya, catat di log kinerja dan cari cara ringan dulu sebelum menurunkan kualitas.
- Tidak membuat renderer baru (Vulkan atau Rust). Log kinerja memberi peringatan saat mendekati batas.
- Animasi: tidak memakai neural network. Tetap pakai sistem yang sudah ada (animasi buatan sendiri dengan banyak variasi, blending, IK, dan spring-damper).

## Aturan variasi animasi (wajib untuk semua animasi, pilihan pemilik mod)
Pemilik mod tidak mau gerak yang monoton. Setiap jenis gerakan wajib punya banyak variasi, bukan satu animasi yang diulang.
- **Jumlah minimal:** idle minimal 10 variasi, gerakan yang sering muncul (jalan, lari, reload, bidik, ganti senjata, ambil barang, kerja) minimal 4 sampai 6 variasi, gerakan jarang minimal 2.
- **Pemilihan variasi:** dipilih acak berbobot, tidak boleh variasi yang sama dua kali berturut-turut, dan ikut keadaan (capek, cedera, takut, sifat, umur, senjata yang dipegang).
- **Variasi kecil di tiap putaran:** kecepatan, besar ayunan, dan waktu tiap animasi digeser sedikit acak supaya dua putaran tidak pernah sama persis.
- **Berlaku untuk semua:** pemain, villager NPC manusia, mob humanoid, dan senjata. Tetap memakai sistem pose, penghalus animasi, dan IK yang sudah ada.
- **Tes:** poles animasi lewat video mencatat berapa variasi yang benar-benar muncul per jenis gerakan, dan menandai jenis yang terasa berulang.

## Senjata api buatan sendiri (pengganti dukungan mod senjata di tahap 12)
Dibuat dari awal di mod ini, tanpa mod senjata lain, dengan balistik dan luka dihitung di Rust lewat sistem tubuh yang sudah ada. Tetap ada API supaya peluru dari mod lain bisa membuat luka realistis. Daftar senjata di bawah dipilih pemilik mod.
- **Golongan:** pistol, SMG, AR, DMR, sniper.
- **Setiap senjata:** model 3D sendiri, animasi isi ulang (penuh dan taktis, masing-masing dengan beberapa variasi), bidik, tembak, macet dan membetulkan macet, ganti senjata, idle senjata minimal 10 variasi, inspeksi senjata, suara sendiri.
- **Nama dan desain:** terinspirasi senjata nyata, tapi nama dan bentuk dibuat sendiri supaya tidak memakai merek dagang.

### Daftar senjata (15, dipilih pemilik mod 31 Desember 2026)
Nama di bawah hanya acuan bentuk dan cara kerja. Di dalam game nama dan model dibuat sendiri.
- **Pistol (4):** acuan Glock 17 (semi otomatis, polimer), Beretta M9 (semi otomatis, slide terbuka), Desert Eagle (kaliber besar, recoil besar), dan satu revolver (silinder 6 peluru, isi ulang satu per satu atau pakai speedloader, kokang manual atau double action).
- **SMG (2):** acuan UZI (magasin di gagang, otomatis), P90 (magasin di atas, isi banyak).
- **AR (4):** acuan M4A1, AK-47, AKM, HK416. AK-47 dan AKM dibedakan dari bobot, recoil, dan suara.
- **DMR (2):** acuan SKS (isi lewat stripper clip dari atas), SVD Dragunov.
- **Sniper (3):** acuan Remington 700 (bolt action), AWM (bolt action, kaliber besar), Kar98k (bolt action, isi lewat stripper clip).
- **Animasi isi ulang per jenis mekanisme:** magasin lepas, silinder revolver, stripper clip, dan bolt action punya animasi sendiri, masing-masing dengan variasi sesuai aturan variasi animasi (penuh, taktis, terburu-buru, tangan cedera, sambil jongkok atau tiarap).
- **Kerusakan dan perawatan:** kotor, macet, dan aus memakai sistem alat dan perawatan yang sudah ada.

### Rincian sistem senjata
- **Balistik di Rust:** peluru punya kecepatan, jatuh karena gravitasi, angin ringan, dan tembus atau memantul tergantung blok dan sudut. Luka memakai sistem tubuh tanpa HP: tembus organ, pendarahan, patah tulang, peluru tertinggal di tubuh yang bisa diambil lewat sistem medis.
- **Peluru:** tiap kaliber punya item sendiri (pistol, revolver, senapan menengah, senapan besar), dibuat lewat sistem perajin dan ekonomi desa (selongsong, mesiu, timah), dan selongsong kosong jatuh ke tanah sebagai benda 3D.
- **Recoil dan bidik:** recoil per senjata ikut kekuatan, capek, dan cedera lengan. Bidik lewat pelatuk kanan dengan animasi naik ke bahu, pernapasan menggoyang bidikan sniper, dan menahan napas sebentar memakai stamina.
- **Suara:** tembakan, kokang, isi ulang, dan selongsong jatuh punya suara sendiri, memakai fisika suara (gema di gua, teredam di balik tembok). Suara tembakan memancing reaksi AI di jarak sesuai kaliber.
- **NPC dan senjata:** penjaga desa dan bandit bisa memakai senjata sesuai ekonomi dan peran, dengan AI berlindung, menembak dari balik tembok, dan mundur saat peluru habis. Villager biasa takut suara tembakan.
- **Ragdoll:** tertembak memicu reaksi tubuh dan ragdoll sesuai bagian yang kena, bukan efek terlempar berlebihan.
- **Kinerja:** peluru dihitung sebagai sinar cepat di Rust, bukan entity berat. Model senjata memakai LOD dan atlas di VRAM 2 GB.
- **Tes:** tembak ke tiap bagian tubuh, ke tiap jenis blok, dan rekam semua animasi isi ulang untuk dicek di poles animasi lewat video.

### Acuan rasa menembak: game Bodycam (Steam), pilihan pemilik mod 31 Desember 2026
Acuan utama rasa senjata adalah game Bodycam (Reissad Studio, Steam): aim, isi ulang, tembakan, dan recoil yang terasa nyata. Hanya acuan rasa dan gerak. Model, animasi, suara, dan kode tetap dibuat sendiri, tidak ada aset game itu yang diambil.
- **Kamera ala bodycam:** kamera FPP menempel di dada atau kepala tubuh TPP (tetap satu render), dengan sedikit efek lensa lebar di pinggir layar, goyang ikut napas, langkah, dan hentakan recoil. Bisa dimatikan di pengaturan.
- **Aim:** senjata punya bobot, jadi bidikan telat sedikit mengikuti gerak kepala dan tidak langsung nempel ke tengah layar. Naik ke bidik lewat animasi ke bahu, titik bidik ikut posisi laras, bukan crosshair tetap.
- **Recoil:** tiap tembakan menyentak laras, tangan, dan bahu, lalu balik pelan. Tembakan beruntun makin melenceng kalau tidak dikendalikan. Pistol lebih liar, senapan ke bahu lebih stabil, kaliber besar menggoyang kamera lebih keras.
- **Isi ulang:** tangan beneran memegang magasin, peluru, atau bolt sesuai mekanisme. Isi ulang taktis menyimpan magasin sisa, isi ulang darurat menjatuhkannya. Sisa peluru dicek lewat gerak lihat magasin, bukan angka di HUD.
- **Gerak badan:** condong kiri dan kanan untuk mengintip, berlindung di balik tembok, dan mundur sambil membidik.
- **Suara:** tembakan keras dan kering di luar, berdengung di ruang tertutup dan memicu telinga berdenging (sistem yang sudah ada), selongsong jatuh terdengar di lantai keras.
- **Reaksi orang tertembak:** jatuh atau terduduk sesuai bagian yang kena, sering tidak langsung roboh, tanpa terlempar berlebihan.
- **Poles lewat video:** rekam tes tiap senjata (aim, recoil, isi ulang, goyang kamera) dan bandingkan rasanya dengan acuan ini sebelum dianggap selesai.

### Ide senjata tambahan 1921-1930 (semua dipilih pemilik mod 31 Desember 2026)
1921. **Senter dan laser:** senter di laras menerangi gua dan rumah gelap memakai sistem cahaya yang ada, cahayanya goyang ikut tangan, dan bisa membuat NPC silau (memakai reaksi silau 1918).
1922. **Peredam suara:** suara tembakan lebih pelan dan jarak reaksi AI mengecil, peluru sedikit lebih lambat.
1923. **Ganti mode tembak:** tunggal, burst, atau otomatis sesuai senjata, dengan animasi jempol memindah tuas.
1924. **Senjata macet:** peluru tersangkut kalau kotor atau aus, dibenerin dengan animasi kokang manual (beberapa variasi).
1925. **Teropong dan red dot:** bidik lewat lensa beneran, gambar di dalam lensa diperbesar (render ke tekstur kecil, hemat VRAM), sekeliling lensa tetap terlihat.
1926. **Senjata dibawa di badan:** pistol di sarung paha, senapan di punggung atau selempang, terlihat di model TPP dan bergoyang ikut langkah (spring-damper).
1927. **Senjata dekat tembok:** laras yang menabrak blok otomatis diangkat atau ditarik ke dada, tidak menembus blok.
1928. **Peluru dihitung satuan:** magasin setengah isi tetap tersimpan sebagai item, bisa diisi peluru satu per satu dengan animasi.
1929. **Bidikan gemetar:** detak jantung tinggi, kehilangan darah, takut, atau lengan cedera membuat bidikan gemetar sesuai sistem tubuh.
1930. **Bekas tembakan di dunia:** lubang peluru di blok sebagai decal (dibatasi jumlahnya dan hilang pelan), serpihan kayu dan batu, percikan di logam.

### Ide senjata 1931, 1932, 1937 (dipilih pemilik mod 31 Desember 2026)
1931. **Armor vanilla menahan peluru:** tidak ada item rompi atau helm baru. Armor bawaan Minecraft (kulit, rantai, besi, emas, berlian, netherite) dipakai apa adanya, tiap bahan punya daya tahan peluru beda sesuai kaliber. Peluru yang tertahan tetap bisa bikin memar atau tulang retak lewat sistem tubuh, dan durability armor berkurang.
1932. **Pedagang senjata dan peluru:** profesi villager baru yang menjual, membeli, dan memperbaiki senjata serta peluru, karena peluru butuh pasokan rutin. Harga dan stok ikut ekonomi desa, bahan dari perajin (selongsong, mesiu, timah).
1937. **Peluru nyasar:** peluru yang meleset atau tembus tetap jalan dengan balistik Rust dan bisa kena orang, hewan, atau blok di belakang target.
1940. **Jejak bukti tembakan (versi hemat):** tiap kejadian tembak disimpan sebagai catatan kecil (posisi, waktu dalam game, penembak, kaliber), puluhan byte per catatan, di data wilayah desa. Catatan hanya dibaca saat penjaga menyelidiki kejadian, tidak diperiksa tiap tick, dan terhapus otomatis setelah beberapa hari dalam game. Penjaga mencocokkan selongsong, bercak darah, dan lubang peluru (yang sudah dibatasi di 1930) dengan catatan itu untuk mencari pelaku.

### Ide animasi dan rasa senjata 1941-1950 (semua dipilih pemilik mod 31 Desember 2026)
Semua mengikuti aturan variasi animasi (idle minimal 10, gerakan lain 4 sampai 6) dan satu render FPP/TPP.
1941. **Inspect senjata:** tombol untuk melihat senjata, memutar, cek laras, menarik kokang sedikit, dengan banyak variasi per senjata.
1942. **Idle memegang senjata:** membetulkan pegangan, cek magasin, mengusap laras, jari geser dari pelatuk, minimal 10 variasi.
1943. **Lari membawa senjata:** senapan diturunkan ke dada, pistol ditarik dekat badan, gaya beda tiap jenis.
1944. **Lompat dan mendarat:** senjata ikut terayun (spring-damper), bidikan goyang setelah mendarat lalu stabil lagi.
1945. **Ganti senjata:** pistol dicabut dari sarung, senapan diturunkan ke punggung dulu, memakai posisi bawa di badan dari 1926.
1946. **Tembak dari pinggang:** tanpa bidik, sebaran peluru lebih lebar, senjata di depan perut.
1947. **Tembak jongkok dan tiarap:** recoil lebih kecil, gerak badan terbatas, animasi sendiri tiap posisi.
1948. **Satu tangan:** kalau satu lengan cedera atau memegang barang, pistol dipegang satu tangan dan recoil lebih liar.
1949. **Kilatan dan asap moncong:** kilatan singkat dan asap tipis dari laras setelah tembakan beruntun, partikel dibatasi.
1950. **Laras panas:** tembakan terus menaikkan panas laras, akurasi turun, keluar uap kena hujan atau air, dingin pelan.

### Ide 1954 (dipilih pemilik mod 1 Januari 2027)
1954. **Tertembak di anggota gerak:** kaki yang kena membuat pincang atau jatuh tergantung tulang dan otot yang rusak, tangan yang kena membuat senjata bisa lepas, bidikan goyang, atau isi ulang lambat (memakai pegangan satu tangan 1948). Unpicked dari daftar ini: 1951-1953, 1955-1960.

### Senjata di kehidupan desa: 1962, 1963, 1965, 1968 (dipilih pemilik mod 1 Januari 2027)
1962. **Patroli bersenjata:** penjaga berkeliling desa dan jalan antar desa, makin rawan wilayahnya (catatan kejahatan, bandit dekat, jejak tembakan 1940) makin sering patroli.
1963. **Berburu pakai senapan:** villager pemburu menembak hewan buruan, daging, kulit, dan tulangnya masuk ekonomi desa, memakai balistik dan anatomi hewan yang ada.
1965. **Selongsong didaur ulang:** selongsong kosong bisa dipungut dan dijual ke pedagang senjata (1932) untuk diisi ulang menjadi peluru.
1968. **Anak dan senjata, tidak ada larangan tetap:** sikap keluarga ditentukan sistem kepribadian, nilai, dan latar keluarga, bukan aturan keras. Keluarga pemburu bisa mengajari anak yang lebih besar berburu sambil diawasi, keluarga bandit atau kelompok kriminal bisa melatih lebih awal, keluarga biasa marah atau takut kalau pemain memberi senjata ke anak, dan reputasi pemain di keluarga itu berubah. Umur, kekuatan, dan latihan anak memengaruhi bidikan dan recoil. Tambahan dari Claude: anak kecil yang memegang senjata tanpa diawasi punya risiko kecelakaan realistis (salah tembak, recoil membuat jatuh), dan warga sekitar bereaksi.
Unpicked: 1961, 1964, 1966, 1967, 1969, 1970.

### Peluru nyambung ke sistem lain: 1971-1980 (semua dipilih pemilik mod 1 Januari 2027)
Semua memakai sistem yang sudah ada di mod, tidak membuat sistem terpisah.
1971. **Kaca pecah bertahap:** kaca retak di titik kena (decal dibatasi), tembakan berikutnya memecahkan, serpihan jadi benda kecil yang bisa melukai kaki tanpa alas.
1972. **Tembak kabel dan alat listrik:** kabel putus, trafo rusak atau meledak, lampu mati, breaker trip, memakai jaringan listrik TZS Tech dan proteksinya.
1973. **Tembak lampu dan obor:** lampu pecah dan cahaya dinamis mati, ruangan gelap dipakai AI dan pemain untuk bersembunyi.
1974. **Tembak gembok dan engsel:** pintu terkunci bisa dibuka paksa, berisik (fisika suara, memancing AI), dan ada peluang peluru memantul.
1975. **Peluru di air:** kecepatan turun cepat di air, sasaran di bawah permukaan susah kena, memakai balistik Rust.
1976. **Tembak barang di tangan:** item yang dipegang bisa jatuh atau rusak, ember bocor, botol pecah, memakai sistem item 3D.
1977. **Tembak tangki dan pipa:** pipa bocor menyemburkan air lewat sistem air, tangki bahan bakar bocor dan bisa terbakar.
1978. **Tembak ternak dan kendaraan:** kuda yang kena bisa jatuh dan menjatuhkan penunggang, gerobak rusak, roda kereta tambang lepas.
1979. **Tembak tali katrol dan jembatan:** tali putus, beban gantung jatuh memakai fisika katrol lanjutan 8.
1980. **Api dari tembakan:** tembakan ke jerami kering, mesiu, atau bahan bakar bisa menyulut api yang menyebar mengikuti angin.

### AI baku tembak: 1981-1990 (semua dipilih pemilik mod 1 Januari 2027)
Ditulis di AI Rust (utility AI, HTN/GOAP, memori AI, sistem sinyal AI) dan memakai kepribadian, emosi, dan hubungan villager yang sudah ada.
1981. **Ditekan tembakan:** peluru yang lewat dekat menaikkan rasa takut, NPC menunduk, bidikan memburuk, dan enggan keluar dari tempat berlindung.
1982. **Ingat posisi terakhir:** saat target hilang, NPC mencari ke titik terakhir yang terlihat atau terdengar (memori AI), tidak tahu posisi sebenarnya.
1983. **Menebak arah suara:** NPC menoleh dan bergerak ke arah tembakan dari fisika suara, makin jauh makin meleset.
1984. **Isi ulang di tempat aman:** mundur ke balik penutup dulu, teman memberi tembakan penutup selama isi ulang.
1985. **Membersihkan ruangan:** penjaga masuk rumah bertahap, mengintip sudut, membuka pintu pelan, memeriksa tiap ruangan.
1986. **Panik menembak asal:** NPC penakut atau tanpa pengalaman menembak sembarangan dan boros peluru, membaik dengan pengalaman.
1987. **Pura-pura menyerah lalu menyerang:** bandit dengan kepribadian licik bisa angkat tangan lalu menyerang saat pemain lengah.
1988. **Melempar barang untuk mengalihkan:** NPC melempar batu atau botol ke arah lain agar musuh menoleh, memakai sistem lempar.
1989. **Jarak sesuai senjata:** sniper mencari tempat tinggi dan jauh, SMG mendekat, pistol tetap dekat penutup.
1990. **Menolong teman yang jatuh:** menarik atau membalut teman yang luka bila aman, atau meninggalkannya bila terlalu berbahaya, tergantung sifat dan hubungan.

### Ide 1991 (dipilih pemilik mod 1 Januari 2027)
1991. **Pasang aksesoris pakai tangan:** teropong, red dot, grip, dan peredam dipasang lewat animasi memutar atau menggeser di meja kerja atau di tangan, bukan langsung menempel dari menu, dengan variasi animasi. Unpicked dari daftar ini: 1992-2000.

### Tahanan dan tali: 2007, 2009 (dipilih pemilik mod 1 Januari 2027)
2007. **Membawa orang yang diikat:** tahanan bisa dituntun memakai tali, digendong di bahu, atau dinaikkan ke kuda dan gerobak, dengan animasi sendiri dan memakai sistem ragdoll dan gendong yang ada.
2009. **Villager menolong yang diikat:** warga yang melihat temannya atau keluarganya diikat bisa melepaskan ikatan, lapor penjaga, atau takut dan lari, tergantung sifat, hubungan, dan siapa yang mengikat.
Unpicked: 2001-2006, 2008, 2010.

### Aturan AI mob (penegasan pemilik mod 1 Januari 2027)
Tidak ada mob yang tetap memakai AI vanilla. Semua mob (termasuk piglin, semua hewan, mob air, snow golem, dan bos) harus memakai AI Rust, sesuai aturan dua tingkat di lanjutan 6. Kalau di build masih ada mob yang jatuh ke goal atau brain vanilla, itu dianggap bug.

### Penjara desa: 2011 (dipilih pemilik mod 1 Januari 2027)
2011. **Penjara desa:** desa yang cukup besar membangun sel tahanan (bangunan desa biasa), penjaga memberi makan dan menjaga tahanan bergiliran sesuai jadwal kerja. Tahanan tetap memakai sistem tubuh, lapar, haus, dan medis. Unpicked: 2012-2020.

### Reaksi warga terhadap mayat: 2040 (dipilih pemilik mod 1 Januari 2027)
2040. **Mayat memicu reaksi warga:** villager yang menemukan mayat bisa berteriak, lari, lapor ke penjaga, atau menangis dan mendekat kalau mengenalnya, tergantung sifat, emosi, dan hubungan. Kejadian ini masuk memori AI dan bisa memicu penyelidikan (1940) dan trauma. Kalau sudah ada reaksi serupa di file sebelumnya, perluas yang ada, jangan buat sistem kedua. Unpicked: 2021-2039.

### PLC gaya Siemens dan HMI: 2076 (dipilih pemilik mod 1 Januari 2027)
Penegasan pemilik mod: PLC di mod bergaya PLC asli, mengikuti gaya Siemens (S7 dan TIA Portal), bukan logika sederhana buatan sendiri. Ini memperluas PLC industri di lanjutan 8, bukan sistem kedua.
- **Bahasa pemrograman:** Ladder (LAD) dengan kontak NO/NC, coil, set/reset, timer TON/TOF/TP, counter CTU/CTD, pembanding, dan PID; plus GRAPH (sequence gaya S7-GRAPH) dengan step, transisi, dan aksi untuk proses berurutan seperti pompa, konveyor, dan mesin bertahap.
- **Struktur program gaya Siemens:** OB (OB1 siklus utama), FC, FB, dan DB; alamat I/Q/M (I0.0, Q0.0, M0.0) dan tag bernama; tabel tag dan data block bisa dilihat.
- **Siklus scan:** baca input, jalankan program, tulis output tiap siklus, dengan waktu siklus yang bisa dilihat dan watchdog kalau kelamaan.
- **Mode RUN/STOP dan online monitor:** jalur aktif menyala hijau, nilai tag terlihat langsung, bisa force input dan output untuk tes (berbahaya kalau lupa dilepas).
- **Download ke CPU:** program ditulis di layar editor 3D atau laptop teknisi, lalu di-download ke CPU; program salah bisa bikin mesin jalan tak terduga.
- **Diagnosa:** lampu status CPU (RUN, STOP, ERROR, MAINT), buffer diagnosa yang mencatat error modul, kabel putus, atau modul I/O rusak.
2076. **HMI dan layar operator:** panel layar di ruang kontrol (gaya panel Siemens) terhubung ke tag PLC, menampilkan status mesin, alarm, tren, dan tombol operator. Pemain bisa menyusun layar HMI sendiri (tombol, lampu, angka, grafik tren, daftar alarm). Operator villager membaca HMI dan bisa salah baca atau telat bereaksi kalau capek, nyambung ke kelelahan dan kerja villager.
Unpicked dari 2061-2090: selain 2076.

### Warga membaca cuaca: 2100 (dipilih pemilik mod 1 Januari 2027)
2100. **Warga membaca cuaca:** petani dan nelayan, terutama yang tua dan berpengalaman, bisa menebak hujan, badai, atau kemarau dari awan, arah angin, dan kelembapan beberapa jam sampai sehari sebelumnya, lalu mengatur jadwal tanam, panen, melaut, dan menjemur. Tebakan bisa salah, makin tepat dengan pengalaman, dan pengetahuannya bisa diajarkan ke anak atau murid. Memakai sistem cuaca, kalender musim, jadwal kerja, dan memori AI yang ada. Unpicked dari 2081-2099.

### Bangunan dan rumah warga: 2101-2110 (semua dipilih pemilik mod 1 Januari 2027)
Memakai sistem pembangunan desa, tukang, kas desa, ekonomi, kepemilikan, dan AI villager yang sudah ada. Kalau sebagian sudah ada di file sebelumnya, perluas yang ada, jangan buat sistem kedua. Semua keputusan di AI Rust, dengan animasi FPP dan TPP.
2101. **Rumah dibangun bertahap:** pondasi, dinding, lalu atap dikerjakan tukang selama beberapa hari game, proses terlihat blok demi blok dengan perancah, bukan langsung jadi.
2102. **Rumah rusak dan bocor:** atap tua bocor saat hujan, dinding retak, kayu lapuk seiring umur bangunan dan cuaca; kalau tidak diperbaiki kerusakan bertambah.
2103. **Perluasan rumah:** keluarga yang bertambah anggota atau makin kaya menambah kamar, lantai dua, atau gudang lewat tukang desa.
2104. **Isi rumah sesuai pemilik:** perabot dan barang mengikuti profesi dan kekayaan (alat pandai besi, karung bibit petani, perabot bagus orang kaya).
2105. **Perabot bisa dipakai:** kursi diduduki, kasur ditiduri, meja untuk makan, lemari dibuka, dengan animasi untuk villager dan pemain.
2106. **Rumah kotor dan dibersihkan:** debu, lumpur, dan sampah menumpuk perlahan; penghuni menyapu dan mengepel sesuai jadwal dan sifat.
2107. **Kunci pintu dan privasi:** warga mengunci rumah saat pergi dan malam; pemain yang masuk tanpa izin dianggap penyusup atau maling dan memicu reaksi serta catatan kejahatan (2018 bila dipakai nanti, atau catatan reputasi yang ada).
2108. **Rumah kosong dan dijual:** rumah yang pemiliknya meninggal atau pindah bisa diwariskan, dijual, atau ditempati keluarga baru; pemain pengembara boleh membeli rumah sesuai aturan pemain.
2109. **Bangunan umum:** balai desa, pasar, sekolah, klinik, dan penjara (2011) dibangun memakai kas desa, ukurannya mengikuti besar dan kekayaan desa.
2110. **Gaya rumah ikut biome:** bata lumpur di gurun, kayu di hutan, atap curam di daerah bersalju, bahan diambil dari sekitar desa, juga cocok dengan mod worldgen yang dipakai.

### Warung dan kedai: 2116 (dipilih pemilik mod 1 Januari 2027)
2116. **Warung dan kedai:** warga dengan profesi atau modal tertentu membuka warung makan di rumah atau pasar, memasak dan menjual makanan; pengembara, pekerja, dan pemain membeli makan siang di sana. Harga, stok bahan, dan ramai-sepinya ikut ekonomi desa dan jadwal kerja warga.
Unpicked dari 2111-2120: selain 2116 (pemilik mod memilih hanya 2116).

### Hubungan antar desa: 2121-2127, 2129, 2130 (dipilih pemilik mod 1 Januari 2027)
Memakai jalan antar desa, ekonomi, bank, kas desa, hubungan, AI Rust, dan simulasi desa offline yang sudah ada. Kalau sebagian sudah ada di file sebelumnya (jalan, bank, kota, wabah), perluas yang ada, jangan buat sistem kedua. Desa di chunk tak termuat disimulasikan ringkas.
2121. **Perdagangan antar desa:** kafilah dagang membawa barang dari desa surplus ke desa yang kekurangan lewat jalan antar desa, harga tiap desa berbeda mengikuti stok dan permintaan; kafilah bisa dirampok bandit.
2122. **Perjanjian dan aliansi:** desa bisa sepakat saling membantu saat serangan bandit atau bencana, mengirim penjaga atau bahan; perjanjian bisa putus bila dikhianati.
2123. **Sengketa batas wilayah:** dua desa bisa berebut lahan, sungai, atau tambang, diselesaikan lewat musyawarah kepala desa, ganti rugi, atau bentrok kecil antar warga.
2124. **Perpindahan warga:** warga pindah ke desa yang lebih makmur atau aman; desa miskin pelan-pelan sepi dan bisa menjadi desa mati (rumah kosong, lalu rusak).
2125. **Pernikahan antar desa:** warga dua desa bisa menikah, keluarga jadi besanan, dan hubungan kedua desa membaik.
2126. **Kota tumbuh dari desa:** desa yang besar dan kaya berkembang menjadi kota dengan pasar besar, bank, penjaga lebih banyak, dan bangunan umum lebih lengkap.
2127. **Wabah menyebar lewat jalan:** penyakit terbawa pedagang atau pengembara ke desa lain; desa bisa menutup gerbang atau mengkarantina pendatang, memakai sistem penyakit yang ada.
2129. **Festival bersama:** beberapa desa mengadakan pasar raya atau lomba tahunan sesuai kalender; warga dari desa lain datang, menginap, dan berdagang.
2130. **Kepala desa saling berkunjung:** kepala desa datang ke desa lain untuk dagang, damai, atau minta bantuan, dengan rombongan dan penjaga, dan hasilnya mengubah hubungan antar desa.
2128. **Kabar dan surat antar desa (dipilih kemudian, 1 Januari 2027):** kabar tidak menyebar instan. Kejadian di satu desa (serangan, wabah, kematian, harga) baru diketahui desa lain setelah kurir berjalan kaki atau berkuda sampai, sesuai jarak dan kondisi jalan. Surat, berita, dan pesanan barang dibawa kurir yang bisa dirampok, tersesat, atau terlambat karena cuaca. Aliansi (2122) baru bergerak setelah kabar sampai, wabah (2127) bisa menyebar sebelum desa lain tahu, dan harga dagang (2121) tiap desa memakai kabar terakhir yang diterima. Gosip (kalau ada) ikut terbawa dan bisa berubah di jalan.

### Kelompok bandit dan kejahatan: 2131-2140 (semua dipilih pemilik mod 1 Januari 2027)
Memakai AI Rust, hubungan, reputasi, jalan antar desa, ekonomi, penjara desa (2011), dan tahanan yang sudah ada. Perluas sistem bandit yang sudah ada, jangan buat sistem kedua.
2131. **Markas bandit:** kamp atau markas tetap di hutan, gua, atau reruntuhan, dengan penjaga, gudang jarahan, dan tahanan.
2132. **Hierarki kelompok:** bos, tangan kanan, dan anak buah; kalau bos mati kelompok bisa bubar, berebut pimpinan, atau balas dendam.
2133. **Bandit merekrut warga:** warga miskin, bekas tahanan, atau yang sakit hati pada desa bisa direkrut, tergantung sifat, emosi, dan keadaan.
2134. **Pemerasan desa:** bandit meminta upeti rutin dari desa kecil; kalau tidak dibayar desa diserang atau dibakar.
2135. **Penyergapan di jalan:** bandit menunggu di titik sepi jalan antar desa untuk merampok kafilah (2121), kurir (2128), dan pengembara.
2136. **Mata-mata di desa:** bandit menyusupkan orang untuk mengintip jadwal penjaga, isi gudang, atau kas desa; bisa ketahuan.
2137. **Pasar gelap:** barang curian dan senjata ilegal dijual diam-diam, lebih murah tapi berisiko ketahuan penjaga.
2138. **Perang antar kelompok:** dua kelompok bandit berebut wilayah, saling serang, dan desa di tengahnya ikut terdampak.
2139. **Pemburu hadiah:** desa memasang hadiah untuk kepala bandit; pemain atau NPC pemburu bisa menangkap hidup atau mati.
2140. **Bandit tobat:** anggota bisa keluar dan kembali ke desa, dicurigai warga dan diincar bekas kelompoknya.

### PRIORITAS SEKARANG (pemilik mod 1 Januari 2027): kembali ke ragdoll dan medis dulu
Sebelum melanjutkan sistem lain, kerjakan dulu bagian ragdoll dan medis berikut. Fitur yang sudah ada di rencana lama (bius di lanjutan 1 bagian 21, zombie mantan warga di lanjutan 3 nomor 74, dan lainnya) dibangun dan dirapikan sekarang, bukan dibuat ulang.
1. **Animasi masih banyak yang kurang di build sekarang.** Audit semua fitur yang sudah dibangun terhadap docs/animations.md: tiap fitur wajib punya animasi FPP dan TPP. Buat daftar yang belum ada atau masih kaku, lalu lengkapi, dimulai dari ragdoll, medis, dan serangan zombie.
2. **Bius:** bius lokal dan total sesuai lanjutan 1 bagian 21 harus benar-benar jalan di game, lengkap dengan animasi suntik, pasang masker, tertidur, dan bangun, dipakai dokter NPC dan pemain saat operasi.
3. **100 villager bersamaan:** sebelumnya game macet saat banyak villager. Perbaiki sampai minimal 100 villager aktif bersamaan (AI, ragdoll, medis) jalan lancar tanpa stuck, memakai thread pool Rust dan LOD, dan buktikan dengan tes beban 100 villager.
4. **Serangan zombie ke villager harus terlihat:** serangan zombie (cengkeram, gigit, tarik jatuh) ke villager wajib tampil dengan animasi yang jelas dan hasil luka yang kelihatan, termasuk villager yang sedang tidur: tetap di pose tidur di kasur, kaget bangun, atau diserang di kasur, bukan langsung berdiri kaku atau hilang pose.
5. **Villager berubah jadi zombie:** saat serangan, beberapa villager yang tergigit bisa berubah jadi zombie bertahap (sesuai sistem infeksi dan zombie mantan warga), sehingga satu serangan bisa menambah jumlah zombie di desa.
6. **Dimakan hidup-hidup kalau jatuh:** villager atau pemain yang jatuh (terjatuh, tersandung, pingsan, atau ditarik) saat dikerumuni zombie bisa dimakan hidup-hidup: zombie berkerumun di atas tubuh, menggigit bagian tubuh, tubuh meronta lalu melemah, dengan luka, darah, dan gore 3D, dan bisa diselamatkan kalau ditolong cepat.
7. Ide tambahan ragdoll dan medis untuk bagian ini ada di daftar 2141-2150 (yang dipilih pemilik mod akan ditulis di bawah).

### Tambahan ragdoll dan medis: 2141-2150 (semua dipilih pemilik mod 1 Januari 2027, masuk PRIORITAS SEKARANG)
2141. **Dimakan bertahap:** bagian yang digigit duluan mengikuti posisi jatuh (leher, perut, tangan yang menahan); organ yang rusak memakai sistem organ.
2142. **Berebut mangsa:** beberapa zombie tarik-menarik satu tubuh, anggota tubuh bisa putus tertarik, memakai ragdoll XPBD dan gore 3D.
2143. **Sisa mayat yang dimakan:** tubuh rusak parah; bisa bangkit jadi zombie merangkak kalau kakinya habis.
2144. **Merangkak kabur:** orang dengan kaki luka atau putus merangkak menjauh, meninggalkan jejak darah, zombie mengikuti.
2145. **Bius darurat di lapangan:** suntik bius lokal cepat untuk pasien yang meronta, supaya bisa diamputasi atau dijahit di tempat.
2146. **Kelebihan bius:** dosis salah membuat napas lambat atau berhenti, perlu dibangunkan atau napas buatan.
2147. **Sadar di tengah operasi:** bius total yang kurang membuat pasien terbangun, meronta, dan kesakitan.
2148. **Ragdoll di kasur:** orang pingsan atau mati di kasur tetap dalam pose tidur alami; selimut ikut tertarik kalau tubuh diseret.
2149. **Penyelamatan dari kerumunan:** teman atau penjaga bisa menarik orang yang sedang dimakan keluar sambil menembak atau memukul zombie di atasnya.
2150. **Trauma korban selamat:** yang selamat dari dimakan atau melihat temannya dimakan bisa trauma, mimpi buruk, dan takut malam, memakai sistem emosi dan memori yang ada.

### Item medis dan kategori inventory (pemilik mod 1 Januari 2027, masuk PRIORITAS SEKARANG)
- **Item medis lengkap dan bisa dipakai:** semua item medis di rencana (perban, kasa, jarum dan benang jahit, suntik bius lokal, masker bius total, infus, obat, antibiotik, pereda nyeri, penawar zombie, gips, bidai, tandu, medkit, alat bedah, dan lainnya) harus benar-benar ada sebagai item, punya model 3D, tooltip yang jelas, resep atau sumber (klinik, pedagang, crafting), dan bisa dipakai dengan animasi FPP dan TPP. Audit item yang belum ada atau belum berfungsi dan lengkapi.
- **Tab kategori terpisah di inventory kreatif:** item mod dibagi ke tab sendiri-sendiri dengan ikon masing-masing, minimal: Medis (alat dan obat), Senjata dan amunisi (termasuk aksesoris), Furnitur dan perabot (termasuk furnitur medis seperti kasur rumah sakit dan meja operasi), Bahan dan komponen, Alat, serta Listrik dan mesin (TZS Tech, PLC, HMI). Urutan item di tiap tab rapi dan dikelompokkan.

### Aturan indra zombie (pemilik mod 1 Januari 2027, masuk PRIORITAS SEKARANG)
- **Zombie tidak terbakar di siang hari.** Hapus efek terbakar matahari vanilla untuk semua zombie mod ini (termasuk zombie mantan warga dan husk), di AI Rust, bukan lewat cadangan Java.
- **Siang hari zombie buta:** di bawah cahaya siang zombie tidak bisa melihat target. Mereka bergerak pelan, tersandung, dan hanya mengandalkan suara (fisika suara) dan bau.
- **Mencium darah:** zombie tetap bisa mencium bau darah dan luka dari jauh, terbawa angin, lalu mengikuti jejak dan tetesan darah ke sumbernya, memakai sistem bau (lanjutan 3 nomor 90) dan jejak darah (lanjutan 4 nomor 11) yang sudah ada. Orang yang berdarah, mayat segar, dan korban yang dimakan (2141-2143) menarik zombie di siang hari.
- **Buta karena cahaya, bukan karena jam:** zombie menjadi buta saat terkena cahaya matahari langsung (dihitung dari sky light dan waktu siang di posisinya). Di tempat teduh, di dalam rumah tanpa jendela terang, di gua, dan di malam hari zombie bisa melihat seperti biasa. Keluar dari sinar matahari, penglihatannya pulih pelan beberapa detik.
- **Senter UV:** item baru (tab Alat) berupa senter UV bertenaga baterai untuk gua dan tempat gelap. Zombie yang tersorot langsung buta selama disorot dan sebentar setelahnya, mundur, menutup muka, atau meraba-raba, dengan animasi. Senter punya sudut sorot dan jarak terbatas, baterai habis dan bisa diganti atau diisi ulang (nyambung ke listrik TZS Tech), dan bisa rusak kalau jatuh. Villager penjaga dan penambang bisa membawanya. Sorot UV dihitung di Rust sebagai kerucut cahaya.
- **Obor biru sebagai pengganti senter UV:** soul torch dan soul lantern (obor dan lentera api biru) juga membutakan zombie di dekatnya, lebih lemah dan jaraknya lebih pendek dari senter UV, tapi tanpa baterai. Bisa dipegang atau dipasang di dinding gua dan pinggir desa.

### Perbaikan bug dari build (pemilik mod 1 Januari 2027, masuk PRIORITAS SEKARANG)
- **Bayangan rusak saat zombie menyerang orang tidur:** saat zombie menyerang villager atau pemain yang sedang tidur, bayangan (shadow) model jadi rusak. Cari penyebabnya dan perbaiki, lalu cek juga pose tidur tetap benar saat diserang (lihat prioritas nomor 4).
- **Hitbox mengikuti pose:** hitbox villager (dan pemain) harus sesuai posisi tubuh sebenarnya: berdiri, jongkok, duduk, tidur atau berbaring, merangkak, pingsan, ragdoll, digendong, dan diikat. Serangan, peluru, dan interaksi mengenai bagian tubuh sesuai pose, bukan kotak berdiri vanilla.

### Tambahan pemilik mod 1 Januari 2027 15:50 (masuk PRIORITAS SEKARANG)
- **Pisau potong dan sabet:** pisau (dan senjata tajam lain) bisa menyabit atau memotong anggota tubuh, misalnya kaki. Anggota tubuh bisa putus dalam satu sabetan kalau kena tepat di sendi dengan tenaga cukup, atau setelah beberapa kali sabetan, tergantung kekuatan pemegang, ketajaman dan jenis pisau, sudut, dan tebal bagian tubuh. Memakai sistem luka, amputasi, dan gore 3D yang ada, dengan animasi FPP dan TPP.
- **Hitbox mengikuti pose untuk semua makhluk:** aturan hitbox per pose berlaku untuk semua mob dan pemain, bukan hanya villager (zombie merangkak, hewan berbaring, iron golem jatuh, dan lainnya).
- **Ragdoll untuk semua mob:** semua mob mendukung ragdoll sesuai bentuk tubuhnya: iron golem, snow golem, semua hewan (berkaki empat, burung, ikan), monster, dan bos, dengan kerangka dan sendi sendiri, memakai solver ragdoll XPBD yang ada.
- **Cabut paksa anggota tubuh:** saat memegang (grab) orang atau mob, pemain menekan tombol, memilih anggota tubuh (lewat layar tubuh interaktif atau arah bidikan), lalu mencabutnya paksa dengan animasi tarik dan rontaan. Hasilnya darah, gore 3D, dan potongan kerangka tulang yang masih tersambung di anggota yang tercabut. Butuh tenaga cukup; bagian yang kuat butuh beberapa tarikan. Kalau kepala yang dicabut, korban langsung meninggal.

### Koreksi bug bayangan (penjelasan pemilik mod 1 Januari 2027 15:55)
"Bayangan rusak" maksudnya: saat zombie menyerang villager yang tidur, zombie memukul udara di tempat villager seolah-olah berdiri (hitbox berdiri vanilla), bukan tubuh yang berbaring di kasur. Perbaikannya: ragdoll dan hitbox semua makhluk harus mengikuti pose yang terlihat (lihat aturan hitbox per pose). Serangan ke orang tidur mengenai tubuh di kasur.

### Zombie, cahaya, dan patroli: 2151-2155, 2157, 2160 (dipilih pemilik mod 1 Januari 2027)
2151. **Zombie berlindung siang hari:** zombie yang buta mencari tempat gelap (gua, rumah kosong, bawah pohon), jadi tempat teduh di siang hari berbahaya.
2152. **Sarang zombie di gua:** gua dalam menjadi sarang, banyak zombie diam berdiri, bangun kalau mendengar suara atau mencium darah.
2153. **Cahaya untuk pertahanan desa:** penjaga memasang obor biru dan lampu UV di tembok desa, zombie yang mendekat jadi buta dan tersesat.
2154. **Menyamarkan bau:** lumpur, abu, atau bau busuk dioles ke badan supaya zombie tidak mencium darah, tapi warga jijik dan bisa infeksi kulit.
2155. **Menutup luka untuk bersembunyi:** luka yang diperban rapat mengurangi bau darah, luka terbuka menarik zombie dari jauh.
2157. **Silau pada manusia:** lampu UV atau kilatan ke mata manusia membuat silau sebentar, memakai sistem mata yang ada.
2160. **Penambang waspada, berkelompok:** penambang membawa senter UV dan obor biru, berangkat ramai-ramai dan hanya yang mau (sesuai sifat dan keberanian), mundur kalau mencium bau busuk atau mendengar erangan di gua.
- **Patroli dan keseimbangan:** desa wajib punya penjaga patroli (siang dan malam). Peluang menang patroli melawan serangan zombie biasa diseimbangkan di sekitar 76% supaya desa tidak habis, tapi tetap ada korban dan kerugian. Angka ini bisa diatur di config (misalnya untuk menambah zombie nanti). Keseimbangan dijaga otomatis: makin banyak zombie, desa membangun pertahanan dan merekrut penjaga; desa yang terlalu lemah bisa minta bantuan aliansi (2122). Tujuannya tetap imbang, tidak terlalu mudah dan tidak membuat semua villager mati.
Unpicked: 2156, 2158, 2159.

### Bius dan pembalik bius (pemilik mod 1 Januari 2027)
- Ada bius (lokal dan total) dan penawar bius (membangunkan): obat pembalik yang membangunkan pasien bius total lebih cepat atau menghentikan efek bius lokal, dan dipakai juga untuk menolong kelebihan dosis bius (2146). Salah dosis penawar bisa membuat pasien bangun kesakitan di tengah operasi. Item, animasi suntik, dan efeknya mengikuti sistem bius yang ada.

### Serangan besar, desa hancur, dan bangun ulang (pemilik mod 1 Januari 2027 18:04)
- **Ukuran serangan realistis, bisa besar:** gerombolan zombie tidak dibatasi ukuran desa. Serangan bisa kecil atau sangat besar. Serangan biasa tetap diseimbangkan di sekitar 76% menang untuk patroli, tapi gerombolan besar bisa mengalahkan desa.
- **Desa kalah:** kalau serangan terlalu besar, desa hancur (rumah rusak atau terbakar, gudang dijarah, warga tewas atau berubah jadi zombie). Warga yang selamat lari mengungsi ke desa aliansi, hutan, atau gua, membawa barang seadanya, lalu kembali dan membangun ulang pelan-pelan setelah aman, atau pindah dan membangun desa baru di tempat lain.
- **Lonceng desa:** warga atau penjaga yang melihat zombie membunyikan lonceng. Warga lain lari ke rumah, mengunci pintu, atau menuju tempat aman (2165).
- **Penjaga bisa terluka:** penjaga yang luka mundur untuk diobati, posnya diisi cadangan (2168). Desa yang diserang terus-menerus makin lemah.
- **Korban gigitan dipisahkan:** warga yang tergigit dipisahkan dari yang lain sebelum berubah, masih sempat diberi serum zombie.
- **2161-2170 semua dipilih:** 2161 jadwal jaga bergiliran, 2162 latihan penjaga, 2163 tembok dan gerbang bertahap, 2164 sukarelawan saat serangan, 2165 tempat aman saat serangan, 2166 gudang senjata desa, 2167 jebakan di luar tembok, 2168 penjaga terluka diganti, 2169 laporan patroli, 2170 kekalahan dan pemulihan (nyambung ke desa hancur di atas).

### Villager membangun sendiri, dari desa sampai kota (pemilik mod 1 Januari 2027 18:04)
Memperluas "Desa tumbuh jadi kota" (lanjutan 5) dan tim konstruksi yang sudah ada, bukan membuat ulang.
- **Membangun desa otomatis:** kalau kelompok villager cocok (cukup orang, ada tukang, bahan, dan lahan yang layak), mereka otomatis mendirikan desa baru, lalu desa tumbuh jadi kota seiring penduduk dan kas bertambah.
- **Pohon penghalang ditebang sendiri:** pohon yang menghalangi bangunan, jalan, atau lahan ditebang warga sendiri, kayunya dipakai, dan bibit ditanam ulang di tempat lain.
- **Membangun secara realistis dengan pembagian kerja:** penebang menebang dan mengangkut kayu, penambang mengambil batu dan bijih, pengangkut membawa bahan ke lokasi, tukang membangun blok demi blok mengikuti rancangan, dengan perancah, alat kerja tukang, dan animasi kerja. Bangunan naik bertahap sesuai bahan yang datang, tidak muncul sekaligus.
- Semua logika pembangunan di AI Rust dan memakai sistem ekonomi, bahan bangunan, dan alat kerja yang sudah ada.

### Desa membangun, tumbuh, dan hancur: 2171-2180 (semua dipilih pemilik mod 1 Januari 2027)
2171. **Memilih lokasi desa:** warga memilih tempat dekat air, tanah datar, hutan, dan batu, jauh dari sarang zombie.
2172. **Kemah pendiri:** desa baru mulai dari tenda dan api unggun, lalu gubuk, baru rumah kayu dan batu.
2173. **Rancangan kota:** kepala desa atau tukang senior membuat denah jalan, alun-alun, pasar, dan zona rumah sebelum kota melebar.
2174. **Tambang dan hutan desa:** desa punya area tebang dan tambang sendiri; hutan bisa habis kalau tidak ditanam ulang.
2175. **Rumah sesuai kemampuan:** warga miskin membangun rumah kecil dari kayu, yang kaya rumah batu bertingkat.
2176. **Kecelakaan kerja bangunan:** tukang bisa jatuh dari perancah, tertimpa balok, atau terkena kapak, memakai sistem medis.
2177. **Pengungsi di desa lain:** warga yang lari diterima desa aliansi, membuat kamp pengungsi, rebutan makanan, dan bisa memicu ketegangan.
2178. **Puing dan penjarahan:** desa hancur meninggalkan puing, barang berharga, dan mayat yang bisa dijarah bandit atau pemain.
2179. **Bangun ulang pakai sisa:** warga yang kembali memungut batu dan kayu dari puing; rumah yang masih berdiri diperbaiki duluan.
2180. **Kota jadi pusat wilayah:** kota besar melindungi desa kecil di sekitarnya, menarik pajak, dan mengirim penjaga saat ada serangan.
- **Usulan sesi laptop (dipilih):** jejak kehancuran (rumah gosong, kuburan, zombie bekas warga yang masih berkeliaran); warga yang ditolong pemain saat serangan lebih ramah dan memberi harga murah; pengungsi bisa datang ke rumah pemain, pemain boleh menampung atau mengantar mereka.

### Kerja bangunan dan kehidupan kota: 2181-2190 (semua dipilih pemilik mod 1 Januari 2027)
2181. **Gerobak dan hewan angkut:** bahan bangunan dibawa dengan gerobak, kuda, atau keledai; jalan jelek memperlambat dan gerobak bisa terbalik.
2182. **Tukang magang:** tukang muda belajar dari senior, awalnya lambat dan sering salah pasang, lama-lama makin rapi.
2183. **Upah dan mogok tukang:** tukang dibayar harian dari kas desa; telat bayar membuat kerja melambat atau berhenti.
2184. **Musim memengaruhi bangunan:** hujan dan musim dingin menghentikan kerja, bahan basah, pembangunan molor.
2185. **Bangunan gagal:** bangunan asal-asalan bisa retak, bocor, atau roboh, apalagi kena gempa atau ledakan.
2186. **Kebakaran kota:** rumah kayu yang rapat mudah merembet; warga membuat barisan ember, kota besar punya pos pemadam.
2187. **Saluran air dan sumur kota:** kota membangun sumur, saluran, dan got; kalau buruk muncul banjir dan penyakit.
2188. **Pemakaman desa:** korban serangan dikubur di pemakaman desa dengan upacara duka, makam bisa dikunjungi keluarga.
2189. **Tugu peringatan:** desa yang pernah hancur membuat tugu atau papan nama korban; warga mengingat serangan itu bertahun-tahun.
2190. **Kota bertingkat sosial:** pusat kota untuk orang kaya dan pejabat, pinggiran untuk buruh dan pendatang, muncul kawasan kumuh kalau kota tumbuh terlalu cepat.

### Ragdoll dan animasi tambahan: 2191-2200 (semua dipilih pemilik mod 1 Januari 2027, masuk PRIORITAS SEKARANG)
2191. **Jatuh dari kasur:** orang yang diserang saat tidur bisa jatuh dari kasur, membentur lantai, lalu merangkak atau lari.
2192. **Ragdoll di pintu dan tangga:** tubuh yang jatuh di tangga menggelinding turun, yang jatuh di ambang pintu menahan pintu tetap terbuka.
2193. **Ragdoll di air:** mayat mengapung, tenggelam pelan, atau terbawa arus; tubuh pingsan di air bisa tenggelam.
2194. **Pegangan terakhir:** orang sekarat meraih sesuatu (kaki orang, pintu, rumput) sebelum lemas.
2195. **Rontaan saat digigit:** korban menendang, mendorong muka zombie, atau menutup leher dengan tangan, tiap rontaan berbeda.
2196. **Menyeret mayat:** pemain dan warga bisa menyeret mayat dari kaki atau tangan, tubuh ikut ragdoll di tanah.
2197. **Kejang dan sekarat:** tubuh kejang, napas tersengal, lalu diam, dengan variasi tiap kematian.
2198. **Animasi mengobati orang lain:** memasang perban, tourniquet, atau suntik ke orang lain dengan tangan tepat di bagian tubuhnya.
2199. **Reaksi tubuh tertembak:** bagian yang kena tersentak sesuai arah dan kaliber; orang bisa jatuh, berlutut, atau tetap lari.
2200. **Ragdoll mob khusus:** slime memantul lalu kempes, batang blaze rontok, wither jatuh berat, kaki laba-laba meringkuk.

### Titik lemah mob khusus (pemilik mod 1 Januari 2027 19:04)
- **Inti slime (dan magma cube):** slime punya inti di dalam tubuhnya. Tebasan atau tusukan yang mengenai inti langsung membunuh slime; serangan ke bagian lain hanya merusak atau memecah tubuh jelinya.
- **Jantung warden:** jantung warden yang berkelip di dadanya adalah titik lemah. Pedang netherite yang ditancapkan tepat ke jantung langsung menewaskan warden. Serangan lain tetap mengikuti aturan kesehatan tanpa HP.

### Bug dari tes main pemilik mod (1 Januari 2027 19:04, kerjakan awal setelah reset)
- **Zombie di tangga berputar-putar sendiri:** zombie yang berada di tangga berputar di tempat, tidak naik atau turun menuju target. Perbaiki pathfinding dan gerak zombie di tangga.
- **Zombie langsung pindah target saat pintu ditutup:** begitu pintu ditutup, zombie langsung meninggalkan target dan mencari yang lain. Seharusnya zombie tetap mengejar target yang ia tahu ada di balik pintu: menggedor, mencoba mendobrak, atau mencari jalan lain (jendela, pintu lain), dan baru menyerah setelah lama tidak mendengar atau mencium target.
- **Status AI villager:** laporkan sampai mana AI villager Rust (tahap 8) dan apa yang masih vanilla.

### Zombie dan pintu: 2201-2210 (semua dipilih pemilik mod 1 Januari 2027, nyambung ke bug pintu dan tangga)
2201. **Gedor pintu:** zombie memukul pintu berulang; pintu kayu retak bertahap lalu jebol, pintu besi jauh lebih lama.
2202. **Dorong bersama:** beberapa zombie menekan pintu bersama, makin banyak makin cepat jebol.
2203. **Menahan pintu dari dalam:** warga atau pemain menahan pintu dengan badan, lemari, atau palang kayu.
2204. **Mengintip lewat celah:** zombie melihat atau mencium lewat jendela dan celah pintu; tangannya bisa masuk lewat jendela pecah.
2205. **Mencari jalan memutar:** kalau pintu kuat, zombie mengelilingi rumah mencari jendela, pintu belakang, atau atap rendah.
2206. **Mengingat target di dalam:** zombie menunggu lama di luar rumah setelah mendengar suara di dalam, membuat warga terjebak.
2207. **Suara dari dalam memancing:** batuk, tangis bayi, atau langkah di dalam rumah membuat zombie makin giat menggedor.
2208. **Zombie naik tangga dengan benar:** naik turun tangga biasa dan tangga kayu dengan animasi mendaki; bisa jatuh dan terguling.
2209. **Barikade rumah:** warga memasang papan di jendela dan pintu saat lonceng berbunyi; papan bisa dijebol.
2210. **Kabur lewat belakang:** warga yang pintunya hampir jebol lari lewat pintu lain, jendela, atau loteng.

### AI mob dan ragdoll: 2214, 2217-2221, 2224, 2225 (dipilih pemilik mod 1 Januari 2027)
2214. **Laba-laba memanjat dan menjebak:** menunggu di langit-langit gua, turun ke mangsa, membuat sarang jaring.
2217. **Serigala berburu berkawanan:** mengepung mangsa, satu mengalihkan perhatian, yang lain menggigit kaki.
2218. **Pillager merencanakan serangan:** mengintai desa dulu, menyerang saat penjaga ganti shift atau malam hari.
2219. **Tubuh bertabrakan dengan tubuh (wajib, penegasan pemilik mod):** sejak awal pemilik mod minta collision. Mayat dan tubuh ragdoll saling bertumpuk dan bertindih, tidak saling tembus, dan tidak membuat bug (tubuh terlempar, bergetar, atau menembus blok). Berlaku untuk semua ragdoll dan semua mob.
2220. **Ragdoll terlempar ledakan (fisika wajib):** creeper dan TNT melempar tubuh sesuai jarak dan arah ledakan, anggota tubuh bisa putus.
2221. **Panah tetap menancap:** panah menancap di tubuh dan ikut bergerak bersama ragdoll sampai dicabut.
2224. **Ragdoll digendong:** tubuh lemas di pundak bergoyang mengikuti langkah, tangan dan kepala menggantung.
2225. **Kaku mayat:** mayat yang sudah lama menjadi kaku, posenya tetap saat diangkat atau dipindahkan.
Unpicked: 2211-2213, 2215, 2216, 2222, 2223.

### Fisika tubuh dan medis: 2226, 2228, 2231, 2234, 2235 (dipilih pemilik mod 1 Januari 2027)
2226. **Berat tubuh nyata:** tiap tubuh punya berat; orang gemuk lebih susah digendong dan ditarik, anak mudah diangkat.
2228. **Jatuh menimpa orang:** tubuh yang jatuh dari atas bisa menimpa dan melukai orang di bawahnya.
2231. **Tubuh terbakar:** ragdoll yang terbakar meringkuk, kulit menghitam bertahap, api bisa merembet ke tubuh lain. Orang yang terbakar bereaksi sesuai pengetahuan dan sifatnya: yang tahu caranya mencari air atau berguling-guling di tanah untuk memadamkan api, yang panik lari tanpa arah, dan orang lain di sekitarnya bisa menyiramkan air atau memadamkan apinya.
2234. **Ragdoll di kendaraan:** tubuh di gerobak atau di atas kuda bergoyang dan bisa jatuh kalau jalannya kasar.
2235. **Pasien meronta di meja operasi:** pasien yang tidak cukup dibius menendang dan menarik diri, perlu ditahan orang.
Unpicked: 2227, 2229, 2230, 2232, 2233.

### Bug dari tes main: iron golem diam saja (pemilik mod 1 Januari 2027 19:14)
- Iron golem di desa diam saja saat ada serangan, tidak melindungi warga. Periksa apakah AI Rust iron golem sudah jalan atau putus di jembatan Java, lalu perbaiki supaya golem berpatroli, mengejar zombie dan bandit, dan melindungi warga (masuk daftar bug pertama setelah reset, bersama bug tangga dan pintu).

### AI warga saat bahaya: 2236-2245 (semua dipilih pemilik mod 1 Januari 2027)
2236. **Menolong yang terbakar atau tenggelam:** warga melempar ember air, menarik orang dari air, atau memukul api dengan kain.
2237. **Panik menular:** satu orang berteriak, yang lain ikut lari; warga yang tenang bisa menenangkan.
2238. **Melapor ke penjaga:** warga yang melihat zombie atau bandit lari ke pos penjaga atau iron golem.
2239. **Orang tua melindungi anak:** menggendong anak, menyembunyikannya di lemari atau ruang bawah tanah.
2240. **Pahlawan dadakan:** warga biasa yang berani nekat menolong, bisa selamat atau ikut jadi korban.
2241. **Pengecut meninggalkan teman:** warga penakut lari duluan, lalu dijauhi warga lain.
2242. **Dokter di tengah serangan:** dokter menolong korban di tempat aman dan minta dijaga penjaga.
2243. **Golem dan penjaga bekerja sama:** golem menahan gerombolan di depan, penjaga menembak dari belakang.
2244. **Mengumpulkan mayat sesudah serangan:** mayat dikumpulkan, dikenali keluarga, lalu dikubur.
2245. **Cek gigitan sesudah serangan:** semua warga diperiksa, yang tergigit diasingkan.

### Hantaman iron golem (pemilik mod 1 Januari 2027 19:18)
- **Animasi serangan baru iron golem:** ayunan lengan berat dengan ancang-ancang yang terlihat, beberapa variasi (hantaman ke atas, sapuan samping, hantaman ke bawah), FPP dan TPP untuk korbannya.
- **Korban terpental:** hantaman melempar tubuh secara fisik lewat ragdoll XPBD, jarak dan arah sesuai kekuatan ayunan dan berat tubuh (2226). Korban bisa menabrak dinding, jatuh dari tempat tinggi, patah tulang, atau pingsan sesuai sistem luka.
- **Cara menahan:** hantaman bisa ditahan atau dikurangi: menangkis dengan perisai (tetap terdorong mundur, lengan bisa cedera, perisai bisa rusak), memasang kuda-kuda sebelum kena (terdorong lebih pendek), menghindar ke samping atau berguling saat ancang-ancang terlihat, atau berlindung di balik blok. Tanpa tangkisan korban terpental penuh.

### Penegasan: reanimasi semua mob (pemilik mod 1 Januari 2027 19:21)
- Pemilik mod ingin semua mob dianimasikan ulang dan gerakannya tidak itu-itu saja supaya terasa segar. Ini memakai "Rombak animasi semua mob" (lanjutan 9, tahap 28a, gaya Fresh Animations tanpa dependensi) dan aturan variasi animasi di awal file ini (idle minimal 10 variasi, gerakan umum 4-6 variasi), berlaku untuk semua mob termasuk iron golem, hewan, monster, dan bos. Variasi dipilih acak berbobot, tidak berulang berurutan, dan dipengaruhi kondisi tubuh, luka, lelah, dan sifat.

### Animasi mob segar: 2246-2255 (semua dipilih pemilik mod 1 Januari 2027, bagian dari rombak animasi semua mob)
2246. **Idle sesuai tempat:** zombie di hutan bersandar ke pohon, di desa mengendus pintu, di gua diam bergoyang pelan.
2247. **Golem santai:** golem mengelus bunga, menemani anak bermain, atau memeriksa retakan di badannya.
2248. **Kebiasaan hewan:** sapi mengibas ekor mengusir lalat, babi berguling di lumpur, ayam mandi debu.
2249. **Kucing dan anjing manja:** menggeliat, menggaruk telinga, mengikuti pemilik, tidur di kaki kasur.
2250. **Skeleton berderak:** tulang goyah kalau lama diam, membetulkan rahang atau lengan yang longgar.
2251. **Creeper gelisah:** bergoyang pelan, mengintip dari balik pohon, mundur kalau kucing mendekat.
2252. **Enderman aneh:** memiringkan kepala, memindah blok pelan, gemetar kalau kena hujan.
2253. **Mob lelah dan luka:** pincang, memegang luka, napas berat, langkah makin pelan.
2254. **Transisi halus:** perpindahan antar gerakan menyambung, tidak patah atau meloncat pose.
2255. **Gerak mengikuti cuaca:** hujan membuat menunduk dan jalan cepat, angin kencang membuat badan condong.
- Daftar lengkap semua animasi (acuan GTA IV, RDR2, Fresh Animations, Hytale) ada di `daftar-animasi.md` di folder yang sama: 586 baris di 21 kategori, tanda [ADA] untuk yang sudah di rencana dan [BARU] untuk tambahan. Pakai daftar itu sebagai checklist animasi, ikut aturan variasi di atas.

### Aturan wajib: setiap fitur punya animasi dan model 3D (pemilik mod 1 Januari 2027 20:22)
- Mulai sekarang setiap fitur, baik yang sudah ada maupun yang baru, wajib punya animasi (FPP dan TPP, ikut aturan variasi) dan bentuk 3D (item, blok, alat, dan efek berbentuk 3D di tangan, di tanah, di rak, dan di tubuh). Fitur tanpa animasi atau tanpa model 3D dianggap belum selesai.
- Semua baris di `daftar-animasi.md`, termasuk seluruh 321 baris [BARU], dipilih pemilik mod dan masuk rencana.

### Donor darah: 2265 (dipilih pemilik mod 1 Januari 2027)
2265. **Donor darah:** warga sehat bisa mendonorkan darah ke kantong darah (memakai sistem golongan darah dan kantong darah yang ada), lalu lemas sebentar setelah donor, dengan animasi dan item 3D. Unpicked: 2256-2264.

### Darah dan transfusi: 2266-2270 (semua dipilih pemilik mod 1 Januari 2027)
2266. **Golongan darah harus cocok:** transfusi salah golongan memicu reaksi, demam, atau kematian.
2267. **Bank darah desa:** klinik menyimpan kantong darah di pendingin; stok bisa habis saat serangan besar.
2268. **Darah kedaluwarsa:** kantong lama rusak dan tidak bisa dipakai.
2269. **Tes cocok sebelum transfusi:** dokter mencampur tetes darah dulu, dengan animasi.
2270. **Transfusi langsung:** dalam keadaan darurat tanpa kantong, darah dialirkan dari orang ke orang lewat selang.

### Animasi tangga dan aturan realistis (pemilik mod 1 Januari 2027 20:37)
- Animasi naik dan turun tangga (tangga blok dan tangga kayu/ladder) yang realistis untuk semua makhluk. Aturan umum: apa pun gerakannya harus realistis.

### Gerak realistis sehari-hari: 2271-2273, 2275-2280 (dipilih pemilik mod 1 Januari 2027; 2274 tidak dipilih)
2271. **Melewati rintangan:** lompat kecil di parit, menunduk di pintu rendah, menyamping di celah sempit.
2272. **Membuka pintu sungguhan:** tangan memegang gagang, mendorong atau menarik; pintu berat dibuka dengan bahu.
2273. **Naik turun kasur dan kursi:** duduk dulu lalu rebahan; bangun pelan sambil bertumpu tangan.
2275. **Berjalan di salju, lumpur, dan pasir:** kaki sedikit tenggelam, langkah lebih berat, bisa terpeleset.
2276. **Berenang realistis:** gaya renang beda tiap orang; yang tidak bisa berenang panik dan megap-megap.
2277. **Memanjat tebing dan pagar:** tangan mencari pegangan, kaki mencari pijakan, bisa tergelincir.
2278. **Jongkok mengambil barang:** lutut ditekuk dan tangan meraih, bukan sekadar menunduk.
2279. **Menoleh dan melirik:** kepala dan mata mengikuti suara atau orang lewat sebelum badan berputar.
2280. **Kaget kecil:** tersentak saat mendengar suara keras, tangan refleks melindungi muka.

### Emosi dan ekspresi: 2281-2290 (semua dipilih pemilik mod 1 Januari 2027)
2281. **Ekspresi wajah:** alis, mata, dan mulut berubah saat senang, takut, marah, sedih, atau kesakitan.
2282. **Menangis:** bahu naik turun, menutup muka, air mata; bisa dipeluk orang lain.
2283. **Tertawa bersama:** warga yang mengobrol tertawa, menepuk bahu, atau menunjuk sambil tertawa.
2284. **Marah dan berdebat:** tangan menunjuk, suara keras, bisa saling dorong sebelum berkelahi.
2285. **Pelukan dan salam:** bersalaman, memeluk keluarga yang pulang, melambai ke tetangga.
2286. **Gugup:** kaki bergerak-gerak, menggaruk kepala, tidak berani menatap mata.
2287. **Capek sehabis kerja:** duduk mengelap keringat, meregangkan punggung, minum.
2288. **Bosan:** menendang batu, memainkan jari, memandang langit.
2289. **Duka di makam:** berlutut, menaruh bunga, diam lama.
2290. **Anak bermain:** kejar-kejaran, petak umpet, lompat tali, jatuh lalu menangis.

### Kerja dan profesi yang terlihat nyata: 2291-2299 (dipilih pemilik mod 1 Januari 2027; 2300 tidak dipilih)
2291. **Petani bertahap:** mencangkul, menabur benih, menyiram, mencabut gulma, memanen, dan mengangkut ke lumbung.
2292. **Pandai besi:** memanaskan besi, menempa, mencelup ke air, dengan asap dan percikan api.
2293. **Tukang roti:** menguleni adonan, memasukkan ke oven, mengambil roti panas sambil meniup tangan.
2294. **Nelayan:** melempar jala, menarik, memilih ikan, menjemur jala.
2295. **Penebang:** mengayun kapak miring, berteriak awas saat pohon tumbang, memotong batang.
2296. **Penjahit:** mengukur badan, memotong kain, menjahit, mencobakan baju ke pelanggan.
2297. **Pedagang pasar:** menata dagangan, berteriak menawarkan, tawar-menawar, menghitung uang.
2298. **Peternak:** memerah sapi, memberi makan, membersihkan kandang, menggiring hewan.
2299. **Penjaga pos:** berdiri tegak, melirik sekitar, menguap saat malam, tegap lagi saat mendengar suara.

### Animasi tembakan, recoil, dan reaksi ragdoll ala Bodycam (pemilik mod 1 Januari 2027 21:20)
- Animasi menembak harus sesuai dengan acuan rasa game Bodycam (Steam): recoil fisik yang menggerakkan lengan, bahu, dan badan penembak (bukan hanya kamera), kamera FPP ikut tersentak dari kepala model TPP, dan tiap senjata punya pola recoil sendiri.
- Tubuh yang tertembak bereaksi lewat ragdoll sesuai arah, kaliber, dan bagian yang kena (tersentak, terhuyung, jatuh, berlutut, atau tetap lari), menyambung ke 2199. Acuan rasa saja, tanpa aset Bodycam.

- **Daftar lengkap fitur senjata ala Bodycam dan PUBG:** lihat daftar-senjata.md (19 kategori, 315 item: 79 ADA, 236 BARU untuk dipilih pemilik mod).

### Senjata tambahan dan bahan peledak (pemilik mod 1 Januari 2027 22:10)
- **Semua item di `daftar-senjata.md` dipilih**, termasuk seluruh 236 item [BARU].
- **Tambah shotgun dan LMG** ke daftar 15 senjata (acuan bentuk saja, nama dan model dibuat sendiri): shotgun pump action dengan isi peluru satu per satu dan sebaran peluru (pellet) dihitung di balistik Rust; LMG dengan sabuk peluru atau magasin besar, berat, recoil tinggi, lebih stabil saat tiarap atau ditumpu bipod.
- **Bahan peledak dan lemparan:** C4 (ditempel ke blok, pintu, atau badan, diledakkan dengan pemicu jarak jauh; ledakan memakai ragdoll terlempar 2220, gore, dan kerusakan blok mengikuti aturan mobGriefing), granat (cabut pin, tahan atau langsung lempar, timer, pecahan melukai sesuai jarak dan perlindungan), molotov (botol pecah, api menyebar di tanah dan tubuh memakai sistem luka bakar dan 2231), flashbang (silau dan berdenging memakai sistem mata dan telinga, efek ke NPC dan mob). Smoke grenade tidak dibuat. Semua dengan animasi FPP dan TPP, lintasan lempar memakai preview busur yang sudah ada, dan model 3D.
- **Rombak api dan asap yang alami tapi ringan:** api digambar ulang agar lebih alami (lidah api bergerak, menyebar mengikuti bahan yang mudah terbakar dan angin, padam bertahap meninggalkan bara dan bekas gosong), dan asap dari api, ledakan, dan cerobong juga alami (naik, terbawa angin, menipis). Wajib ringan: partikel sedikit dan dipakai ulang (instancing/pool), LOD menurut jarak, batas jumlah per chunk, simulasi sebaran di Rust dengan anggaran tick, tanpa shader pack.

### Api seperti dunia nyata: 2311, 2313, 2314, 2317-2319 (dipilih pemilik mod 1 Januari 2027)
Prinsip pemilik mod: api harus berperilaku seperti di dunia nyata, tetap ringan.
2311. **Kebakaran rumah dan pemadam kebakaran:** api merambat dari dapur, lampu, atau tungku; warga berteriak dan membentuk barisan ember. Profesi baru **pemadam kebakaran**: pos pemadam di desa besar dan kota, seragam dan alat (ember, kapak, tangga, selang), jadwal jaga, berlari ke sumber asap, memadamkan, dan menyelamatkan orang. Desa dan kota bisa membangun **hidran** atau tandon air yang tersambung ke jaringan air TZS Tech, dipakai pemadam dengan selang.
2313. **Luka bakar bertingkat:** merah, melepuh, sampai gosong; tiap tingkat punya cara rawat sendiri (air dingin, salep, perban, operasi kulit).
2314. **Tuli sementara karena ledakan:** suara jadi samar dan berdenging, pulih pelan.
2317. **Hewan kabur dari api:** sapi, kuda, dan ayam lari panik dan bisa menabrak orang.
2318. **Zombie terbakar:** zombie yang kena molotov berjalan sambil terbakar, api bisa berpindah ke benda dan tubuh lain.
2319. **Memadamkan dengan tanah dan pasir:** api di tanah bisa ditimbun tanah atau pasir, bukan hanya disiram air.
- **Perilaku api nyata:** api butuh bahan bakar dan udara; merambat lebih cepat ke kayu kering, daun, dan kain, ke atas lebih cepat daripada ke samping, dan mengikuti angin; hujan memperlambat dan memadamkan; ruangan tertutup penuh asap lalu api meredup karena kurang udara. Unpicked: 2312, 2315, 2316, 2320.

### Infeksi zombie dan perubahan tubuh: 2331-2334, 2336-2338 (dipilih pemilik mod 1 Januari 2027)
2331. **Tahap infeksi terlihat:** demam, pucat, urat menghitam menjalar dari bekas gigitan, mata merah, lalu kejang sebelum berubah.
2332. **Amputasi untuk menyelamatkan:** gigitan di tangan atau kaki bisa dipotong cepat sebelum infeksi menyebar.
2333. **Korban menyembunyikan gigitan:** warga yang tergigit diam-diam menutupi luka karena takut diasingkan.
2334. **Berubah saat tidur:** korban yang tidak ketahuan berubah tengah malam di rumahnya sendiri.
2336. **Zombie ingat kebiasaan:** zombie bekas warga kadang kembali ke rumah atau tempat kerjanya dulu.
2337. **Tubuh zombie membusuk (penyeimbang, pemilik mod: supaya mudah dibunuh):** makin lama zombie makin rusak, lambat, tulangnya rapuh, dan anggota tubuhnya mudah putus, sehingga zombie tua lebih mudah dibunuh daripada zombie yang baru berubah.
2338. **Kebal sebagian:** sedikit warga tahan infeksi; darahnya bisa dipakai membuat serum.
Unpicked: 2335, 2339, 2340.

### Cara melawan zombie: 2341, 2342, 2344-2349 (dipilih pemilik mod 1 Januari 2027)
2341. **Tusuk kepala jarak dekat:** pisau atau obeng ke pelipis atau mata langsung mematikan, tapi harus dekat.
2342. **Tombak dan galah:** menjaga jarak, menusuk dari balik pagar.
2344. **Memancing dengan suara:** melempar botol atau membunyikan lonceng untuk mengalihkan gerombolan.
2345. **Patahkan kaki dulu:** zombie yang kakinya patah jadi merangkak dan lebih mudah dihindari.
2346. **Membakar sarang:** menyiram bensin atau minyak ke sarang di gua lalu membakarnya; asapnya bisa berbahaya di ruang tertutup.
2347. **Tameng dan dorong:** mendorong zombie dengan tameng sampai jatuh, lalu menusuk.
2348. **Kerja tim:** satu menahan, satu membunuh, lebih aman daripada sendirian.
2349. **Senyap:** bergerak pelan dan jongkok supaya tidak terdengar.
Unpicked: 2343, 2350.

### Bensin (pemilik mod 1 Januari 2027 22:57)
- **Item bensin:** bensin dalam jeriken atau botol (model 3D, isi berkurang sesuai pemakaian), didapat dari pedagang atau kilang/penyulingan di jaringan TZS Tech.
- **Dituang dan dibakar:** bensin bisa dituang membentuk jejak atau genangan di tanah, blok, dan tubuh (animasi menuang FPP dan TPP), lalu dinyalakan dengan korek, obor, atau percikan; api menjalar mengikuti jejak bensin memakai sistem api nyata. Uap bensin bisa meledak kecil di ruang tertutup. Tubuh yang tersiram bensin terbakar lebih cepat (2231, luka bakar 2313).
- **Pemakaian sehari-hari:** bensin membantu menyalakan kayu untuk api unggun dan kemah, tungku (furnace), dan mesin atau generator TZS Tech; tanpa bensin kayu basah susah menyala.
- **Bahan molotov:** molotov dibuat dari botol, bensin, dan kain.

### Kemah dan bertahan di luar desa: 2351, 2352, 2355, 2356, 2358, 2360 (dipilih pemilik mod 1 Januari 2027)
2351. **Membuat kemah:** tenda, api unggun, dan alas tidur dipasang bertahap dengan animasi.
2352. **Jaga malam di kemah:** satu orang berjaga, yang lain tidur, bergantian.
2355. **Mencari kayu bakar:** kayu basah susah menyala (bisa dibantu bensin), kayu kering dikumpulkan di bawah terpal.
2356. **Tali dan terpal:** tempat teduh darurat dari tali, terpal, dan dahan.
2358. **Peta dan kompas:** bisa tersesat tanpa peta; tanda di pohon untuk jalan pulang.
2360. **Pulang membawa cerita:** warga yang pulang dari jauh bercerita ke tetangga dan kabar menyebar.
Unpicked: 2353, 2354, 2357, 2359.

### Jari putus dan pegangan dua tangan: 2376 (dipilih pemilik mod 1 Januari 2027 23:22)
2376. **Jari putus:** tebasan ke tangan bisa memotong jari satu per satu; pegangan senjata dan alat melemah sesuai jari yang hilang.
- **Pegangan dua tangan yang nyata (wajib):** senjata dan alat yang di dunia nyata dipegang dua tangan (senapan, SMG, shotgun, LMG, kapak besar, tombak, palu besar, dan lainnya) harus dipegang dengan kedua tangan di posisi yang benar (tangan kedua di handguard atau gagang depan), termasuk pistol yang dipegang dua tangan saat membidik. Rombak semua animasi memegang, berjalan, membidik, menembak, reload, dan menyerang dengan senjata supaya terlihat nyata, FPP dan TPP. Tangan atau jari yang cedera atau hilang mengubah pegangan (satu tangan, goyang, reload lambat).

### Tangan dan pegangan: 2385, 2387, 2390 (dipilih pemilik mod 1 Januari 2027)
2385. **Memegang dua benda:** senter di tangan kiri dan pistol di tangan kanan dengan pose nyata (misalnya senter disilangkan di bawah pistol).
2387. **Membawa orang luka:** satu tangan menopang teman, tangan lain menembak, gerak lambat dan bidikan goyang.
2390. **Isyarat tangan:** memberi kode diam, maju, mundur, atau berkumpul ke teman dan NPC; penjaga dan NPC sekutu memahaminya.
Unpicked: 2371-2375, 2377-2380 (kecuali 2376), 2381-2384, 2386, 2388, 2389.

### NPC sekutu dan teman: 2391-2400 (semua dipilih pemilik mod 1 Januari 2027)
2391. **Merekrut pengawal:** membayar warga atau penjaga untuk ikut berjalan bersama pemain (sesuai peran pemain sebagai pengembara).
2392. **Perintah sederhana:** ikut, tunggu di sini, jaga tempat ini, serang, mundur (memakai roda pilihan dan isyarat tangan 2390).
2393. **Teman mengobati pemain:** kalau pemain jatuh, teman NPC menarik ke tempat aman dan memasang perban.
2394. **Teman bisa takut:** yang penakut kabur kalau gerombolan terlalu besar.
2395. **Teman mengingat kebaikan:** makin sering ditolong, makin setia dan berani.
2396. **Teman bisa terluka dan mati:** lukanya permanen; keluarganya berduka kalau ia mati.
2397. **Berbagi barang:** memberi amunisi, makanan, atau obat ke teman.
2398. **Formasi:** yang di depan memakai tameng, yang di belakang menembak; bisa bertukar posisi.
2399. **Teman mengomel:** kalau pemain gegabah, teman mengeluh atau menolak ikut.
2400. **Teman punya tujuan sendiri:** bisa pamit pulang kalau keluarganya membutuhkan.

### Bandit dan penjarahan: 2401-2410 (semua dipilih pemilik mod 1 Januari 2027)
2401. **Bandit menyamar:** berpura-pura jadi pedagang atau pengungsi, lalu menyerang saat lengah.
2402. **Bandit menyerah:** yang kalah bisa melempar senjata dan mengangkat tangan, lalu ditawan (memakai sistem tali dan tahanan 2007, 2009).
2403. **Interogasi tawanan:** ditanya lokasi markas; tawanan bisa berbohong.
2404. **Bandit luka kabur:** menyeret kaki ke markas, meninggalkan jejak darah.
2405. **Mengambil mayat teman:** bandit kembali menyeret teman yang jatuh kalau aman.
2406. **Razia jalan palsu:** bandit membuat pos palsu dan meminta uang lewat.
2407. **Bandit memakai zombie:** menggiring gerombolan zombie ke desa musuh.
2408. **Bos bandit berpengawal:** lebih kuat, perlengkapan lebih baik, sulit didekati.
2409. **Hadiah kepala:** membawa bukti ke kepala desa untuk mendapat imbalan (2139).
2410. **Markas bisa direbut:** setelah dibersihkan, markas bisa dijadikan pos penjaga desa.

### Peredam dan kewaspadaan NPC (pemilik mod 1 Januari 2027 23:27)
Tujuan: pemain bisa menembak kawanan bandit diam-diam dengan peredam, dan bandit baru sadar saat melihat temannya mati. Dihitung di AI Rust memakai fisika suara dan sistem indra yang ada.
1. **Suara tembakan teredam:** peredam memperpendek jarak dengar. Bandit yang agak jauh tidak mendengar; yang dekat mendengar bunyi pelan, tidak mengenalinya sebagai tembakan, hanya menoleh atau bingung.
2. **Tingkat waspada per NPC:** tenang, curiga, siaga, bertarung. Naik dari yang didengar, dilihat, atau dicium, tanpa langsung tahu posisi pemain.
3. **Sadar lewat mayat:** melihat teman jatuh, darah, atau mayat membuat curiga atau langsung siaga, tergantung jarak dan apakah kejadiannya terlihat. Teman yang jatuh di belakangnya tidak ketahuan sampai ia menoleh.
4. **Suara lain tetap terdengar:** tubuh jatuh, teriakan, peluru mengenai logam atau kaca, dan selongsong jatuh bisa memicu curiga.
5. **Setelah sadar:** bandit berteriak memberi tahu yang lain, mencari perlindungan, dan memperkirakan arah tembakan dari posisi dan luka mayat, bukan langsung tahu posisi pemain.
6. **Kembali tenang:** kalau lama tidak terjadi apa-apa, yang curiga kembali tenang tapi lebih sering berpatroli.
Berlaku untuk semua humanoid (villager, penjaga desa, bandit dari kelompok pillager, witch, dan NPC manusia lain), juga mob lain yang punya indra.

### Main senyap: 2411-2413, 2415-2420 (dipilih pemilik mod 1 Januari 2027; 2414 tidak dipilih)
2411. **Bayangan dan gelap:** berdiri di tempat gelap membuat sulit terlihat; obor di dekat pemain membuat mudah ketahuan (memakai cahaya dinamis yang ada).
2412. **Rumput tinggi dan semak:** tiarap di rumput tinggi membuat nyaris tak terlihat.
2413. **Langkah mengikuti permukaan:** memakai fisika suara yang sudah ada (raytrace suara, pantulan, gema, peredaman, lanjutan 1 dan 5) dan suara langkah per permukaan (lanjutan 8): kayu dan kerikil berisik, rumput dan tanah pelan, lari lebih keras dari jalan, jongkok paling pelan. Jarak dengar NPC dihitung dari hasil raytrace itu, jadi dinding dan pintu meredam langkah.
2415. **Menyembunyikan mayat:** menyeret mayat ke semak atau rumah supaya tidak ditemukan (2196).
2416. **Melempar batu untuk mengalihkan:** NPC menoleh dan memeriksa arah bunyi.
2417. **Serangan senyap dari belakang:** mencekik atau memukul kepala sampai pingsan tanpa suara.
2418. **Anjing penjaga:** lebih peka bau dan suara; gonggongannya membuat semua siaga.
2419. **Mematikan lampu:** memadamkan obor atau lampu supaya area gelap.
2420. **Tanda waspada halus:** tanpa tanda seru di atas kepala; hanya gerak kepala dan badan NPC yang menunjukkan ia curiga.

### Kehidupan witch: 2421-2430 (semua dipilih pemilik mod 1 Januari 2027)
2421. **Pondok witch:** tinggal di rawa atau hutan terpencil, dengan kuali, rak ramuan, dan kebun tanaman aneh.
2422. **Membuat ramuan sungguhan:** mengumpulkan bahan, mengaduk di kuali; ramuan bisa gagal dan meledak kecil.
2423. **Dukun desa:** sebagian witch menjual ramuan obat ke warga, menjadi saingan dokter.
2424. **Dicurigai warga:** warga menyalahkan witch saat ada wabah atau panen gagal.
2425. **Diusir atau pondoknya dibakar:** warga yang marah bisa menyerang pondok witch.
2426. **Racun diam-diam:** witch jahat menaruh racun di sumur atau makanan.
2427. **Penawar racun dari witch:** hanya witch yang tahu penawar racun tertentu.
2428. **Murid witch:** anak yatim atau orang buangan bisa menjadi murid.
2429. **Perdagangan gelap ramuan:** ramuan berbahaya dijual ke bandit (pasar gelap 2137).
2430. **Witch dan zombie:** ramuan tertentu membuat zombie jinak sebentar atau justru lebih ganas.

### Aturan animasi: procedural dan IK penuh (pemilik mod 1 Januari 2027 23:41)
- Semua animasi memakai IK penuh dan animasi prosedural supaya terlihat realistis, bukan keyframe tetap saja: tangan dikunci ke titik pegang (senjata, gagang pintu, anak tangga, tubuh korban, alat kerja), kaki menapak mengikuti permukaan (foot IK di tangga, lereng, blok tidak rata), kepala dan mata mengikuti target (look-at), tulang belakang dan bahu menyesuaikan (full-body IK), dan gaya fisik (tarikan, dorongan, tabrakan, recoil) disambung ke ragdoll XPBD lewat active ragdoll / blend fisik. Keyframe tetap dipakai sebagai pose dasar dan variasi, lalu IK dan fisika menyesuaikannya dengan dunia.
- Dimulai dari cabut paksa (full IK), lalu senjata dua tangan, memanjat tangga, membuka pintu, dan seterusnya. Solver IK dan prosedural dihitung di Rust dengan anggaran tick dan LOD (jauh = IK disederhanakan).
- Daftar semua animasi yang sudah ada di kode dicatat di docs/animasi-terpasang.md sebagai bahan rombak.

### Respawn dan gentayangan (penegasan dan bug, pemilik mod 1 Januari 2027 23:59)
- **Aturan:** respawn biasa = tubuh baru yang normal dan sehat, tanpa luka dan tanpa cacat (ini default config). Luka dan cacat hanya tetap ada kalau pemain memilih gentayangan (ghost) lalu dihidupkan kembali di tubuh yang sama (lanjutan 1 bagian 14-15). Opsi config "cacat ikut respawn" tetap ada tapi mati secara default.
- **Bug:** saat ini setelah respawn tubuh pemain masih membawa luka. Perbaiki supaya respawn mereset semua luka, darah, organ, tulang, infeksi, bius, dan efek tubuh lain.
- **Fitur belum ada:** layar mati dengan pilihan respawn atau gentayangan, masa gentayangan dengan batas waktu, dan proses menolong atau menghidupkan kembali mayat (lanjutan 1 bagian 15 dan bagian menolong arwah) belum dibangun. Bangun sesuai rencana itu.

### Mati dan gentayangan: 2451-2460 (semua dipilih pemilik mod 2 Januari 2027, masuk fitur gentayangan)
2451. **Melihat tubuh sendiri:** saat gentayangan, kamera keluar dari badan dan pemain melihat mayatnya.
2452. **Dunia memudar:** warna menjadi abu-abu dan suara teredam selama gentayangan.
2453. **Melihat penolong:** arwah bisa mengikuti orang yang sedang merawat mayatnya.
2454. **Waktu gentayangan mengikuti kondisi mayat:** mayat yang rusak parah membuat waktunya lebih pendek.
2455. **Dihidupkan dengan RJP atau alat:** teman atau dokter melakukan pertolongan sesuai penyebab kematian.
2456. **Bangun lemah:** setelah dihidupkan badan lemas, pusing, dan mudah pingsan sebentar.
2457. **Ingatan kabur:** sesaat bingung arah dan lupa apa yang baru terjadi.
2458. **Mayat dijarah saat gentayangan:** bandit bisa mengambil barang dari mayat, arwah hanya bisa melihat.
2459. **Mayat dimakan zombie:** kalau dimakan sampai habis, tidak bisa dihidupkan lagi.
2460. **Respawn meninggalkan mayat lama:** mayat lama tetap ada dan barangnya bisa diambil.
Unpicked: 2431-2450.

### Mengambil barang ala PUBG (pemilik mod 2 Januari 2027 00:10)
- **Tanpa auto pick up (default):** item di tanah tidak otomatis masuk inventori saat dilewati. Pemain mengambil item dengan menekan tombol ambil (bisa di-remap) sambil membidik item, dengan animasi membungkuk atau jongkok mengambil (IK tangan ke item).
- **Auto pick up opsional:** bisa diaktifkan di pengaturan bagi yang mau.
- **Panel sekitar (ala PUBG):** saat membuka inventori, di samping muncul daftar item di sekitar pemain (radius kecil, termasuk isi mayat dan peti yang terbuka). Item dipindah dengan drag and drop dari panel sekitar ke inventori, ke slot tubuh atau tas, atau sebaliknya untuk dijatuhkan; klik cepat memindahkan satu tumpuk. Cocok untuk mengambil banyak item sekaligus.
- Berat dan kapasitas tas tetap berlaku; item yang terlalu berat tidak bisa diambil. Aman untuk multiplayer (diproses di server, satu item hanya bisa diambil satu orang).

### Hewan dan gerak tubuh: 2431, 2432, 2441-2443, 2450 (dipilih pemilik mod 2 Januari 2027)
2431. **Hewan takut pemain yang sering membunuh:** kawanan mengingat dan lari lebih cepat dari pemain itu.
2432. **Induk melindungi anak:** induk menyerang kalau anaknya didekati.
2441. **Perpindahan berat badan:** berhenti dari lari membuat badan condong ke depan dulu baru tegak.
2442. **Kaki menahan di lereng:** satu lutut menekuk lebih dalam di tanah miring (foot IK).
2443. **Mengerem saat lari:** kaki sedikit selip di tanah licin, lumpur, atau salju.
2450. **Gerak sesuai umur dan badan:** lansia berjalan pelan dan bungkuk, anak lincah, orang gemuk lebih berat.
Unpicked: 2433-2440, 2444-2449.

### Rombak semua animasi dasar pemain dengan IK (pemilik mod 2 Januari 2027 00:20)
- Semua animasi dasar pemain bawaan Minecraft dirombak memakai IK penuh dan prosedural (aturan IK di atas), FPP dan TPP: berjalan, berlari, berhenti, melompat, jatuh, jongkok, berenang, terbang (elytra dan mode kreatif), memanjat, memukul tangan kosong, mengayun kapak, pedang, dan pisau, menambang, menaruh blok, makan dan minum, memakai busur, memegang tameng, tidur, dan duduk. Berat badan, inersia, dan keseimbangan terasa; kaki menapak nyata; ayunan senjata mengikuti berat senjata dan tenaga.

### Pertarungan jarak dekat: 2461-2469 (dipilih pemilik mod 2 Januari 2027; 2470 tidak dipilih)
2461. **Ayunan mengikuti berat senjata:** kapak besar lambat tapi keras, pisau cepat tapi dangkal.
2462. **Senjata tersangkut:** kapak bisa menancap di tulang atau kayu dan harus ditarik.
2463. **Tangkis dan balas:** menangkis tepat waktu membuat lawan terbuka.
2464. **Menyerang sambil lari:** lebih kuat tapi susah berhenti dan mudah meleset.
2465. **Lelah mengayun:** makin lama bertarung, ayunan makin lambat.
2466. **Senjata patah:** senjata kayu dan batu bisa patah saat kena tulang atau logam.
2467. **Serangan ke kaki:** lawan jatuh berlutut dan mudah dihabisi.
2468. **Dorong dengan bahu:** membuat lawan mundur atau jatuh dari tepi.
2469. **Dua lawan sekaligus:** harus memutar badan; lawan di belakang menyerang saat lengah.

### Bug HUD tombol dan rombak tali/borgol (pemilik mod 2 Januari 2027 00:31)
- **Bug:** beberapa petunjuk tombol di HUD tidak muncul. Audit semua konteks dan pastikan setiap aksi yang bisa dilakukan saat itu tampil di HUD dengan tombol hasil remap.
- **Rombak tali dan borgol:** tali dan borgol untuk mengikat orang, termasuk secara paksa: mencengkeram (grab), menjatuhkan atau menekan korban, lalu mengikat tangan di depan atau belakang, kaki, atau keduanya, dengan animasi IK penuh (tangan pengikat mengikuti pergelangan korban) dan korban yang meronta. Peluang berhasil tergantung tenaga, luka, dan apakah korban pingsan atau diam. Korban terikat bisa berusaha melepaskan diri (tali bisa longgar atau putus, borgol tidak), dituntun, digendong, atau diikat ke tiang atau kursi. Borgol butuh kunci; tali bisa dipotong pisau. Menyambung ke sistem tahanan 2007, 2009, 2011 dan 2402.

### Tahanan: 2471-2480 (semua dipilih pemilik mod 2 Januari 2027, menyambung ke rombak tali dan borgol)
2471. **Menutup mata dan mulut:** karung atau kain di kepala tahanan supaya tidak melihat dan tidak berteriak.
2472. **Menggeledah tahanan:** mengambil senjata dan barang; tahanan bisa menyembunyikan sesuatu.
2473. **Kabur dari sel:** tahanan mencari celah, menyogok penjaga, atau menunggu penjaga lengah.
2474. **Sidang desa:** kepala desa memutuskan hukuman, warga ikut menonton.
2475. **Hukuman kerja:** tahanan dipekerjakan membangun tembok atau menambang.
2476. **Tukar tawanan:** desa dan bandit saling menukar orang yang ditawan.
2477. **Tahanan sakit atau luka:** perlu dirawat; kalau dibiarkan bisa mati.
2478. **Dibebaskan teman:** kelompok bandit menyerang penjara untuk membebaskan bosnya.
2479. **Dendam tahanan:** yang pernah ditawan pemain mengingatnya dan bisa membalas dendam.
2480. **Tahanan tobat:** lama-lama bisa menjadi warga biasa.

### Malam dan kegelapan: 2481-2490 (semua dipilih pemilik mod 2 Januari 2027, 2486 diubah)
2481. **Malam benar-benar gelap:** tanpa lampu hanya terlihat bayangan; bulan purnama lebih terang dari bulan sabit.
2482. **Mata menyesuaikan gelap:** setelah dari tempat terang butuh beberapa detik untuk melihat di gelap.
2483. **Lampu rumah warga:** jendela menyala di malam hari, padam saat warga tidur.
2484. **Jam malam desa:** warga masuk rumah saat malam; yang keluar ditanya penjaga.
2485. **Suara malam membuat waspada:** ranting patah dan erangan jauh membuat NPC waspada.
2486. **Obor dan lentera bisa dinyalakan dan dimatikan (diubah pemilik mod):** obor, lentera, dan lampu bisa dinyalakan atau dipadamkan oleh pemain dan NPC (menyambung ke 2419), tanpa habis bahan bakar.
2487. **Mimpi buruk:** warga yang trauma terbangun berteriak di malam hari.
2488. **Pencuri malam:** bandit menyelinap masuk rumah saat warga tidur.
2489. **Bintang dan arah:** orang tua bisa menunjuk arah dengan bintang saat tersesat.
2490. **Subuh dan embun:** pagi ada kabut tipis dan rumput basah, langkah lebih licin.
