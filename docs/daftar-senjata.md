# Daftar fitur senjata ala Bodycam dan PUBG

Dibuat 1 Januari 2027 untuk RealHumanCraft. Acuan hanya rasa dan kelengkapan dari game Bodycam dan PUBG (Steam). Model, animasi, suara, nama, dan kode tetap dibuat sendiri.

## Cara baca

- **[ADA]:** sudah ada di rencana (prompt-lanjutan-10 atau daftar-animasi bertanda ADA). Nomor di kurung menunjuk ide atau bagiannya.
- **[BARU]:** tambahan dari daftar ini, belum ada di rencana. Tanda "(daftar-animasi)" berarti sudah pernah diusulkan sebagai BARU di daftar animasi, tapi belum masuk prompt. Nomor 2301-2310 adalah ide yang baru ditawarkan dan belum dipilih.
- **Aturan mod tetap berlaku:** tanpa HP, ragdoll XPBD, gore 3D, balistik di Rust, FPP = kamera di kepala model TPP (satu render), tiap fitur punya animasi dan model 3D dengan variasi, armor hanya armor vanilla (1931), sisa peluru tanpa angka di HUD.

## 1. Memegang dan gerak

- [ADA] FPP dari kepala model TPP, badan, tangan, dan kaki sendiri terlihat saat menunduk (aturan mod)
- [ADA] Idle memegang senjata api, minimal 10 var (1942)
- [ADA] Inspect senjata: putar, cek laras, tarik kokang sedikit (1941)
- [ADA] Lari membawa senjata, gaya beda tiap golongan (1943)
- [ADA] Lompat dan mendarat, senjata terayun spring-damper (1944)
- [ADA] Condong kiri dan kanan untuk mengintip (Bodycam)
- [ADA] Berlindung di balik tembok dan mundur sambil membidik (Bodycam)
- [ADA] Senjata dekat tembok diangkat atau ditarik ke dada (1927)
- [ADA] Pistol satu tangan kalau lengan cedera atau memegang barang (1948)
- [ADA] Jongkok dan tiarap dengan animasi sendiri (1947)
- [BARU] Jalan pelan sambil membidik, kecepatan beda tiap senjata
- [BARU] Sprint: senapan diangkat ke dada, tidak bisa menembak sampai diturunkan, 4 var
- [BARU] Jeda dari sprint ke tembak beda tiap senjata, senapan berat paling lambat
- [BARU] Jalan jongkok dan lari jongkok membawa senjata, 4 var
- [BARU] Merayap tiarap, senjata di lengan, senapan panjang terseret, 4 var
- [BARU] Guling ke samping saat tiarap untuk menghindar, 2 var
- [BARU] Transisi berdiri, jongkok, tiarap dengan senjata, tidak bisa menembak selama transisi
- [BARU] Condong saat jongkok dan tiarap (sudut lebih kecil saat tiarap)
- [BARU] Condong bisa tahan tombol atau toggle di pengaturan
- [BARU] Freelook: kepala menoleh tanpa memutar badan dan laras, tetap dari kepala model TPP
- [BARU] Batas putaran freelook sesuai leher, tidak bisa 360 derajat
- [BARU] Posisi siaga rendah dan siaga tinggi, tombol ganti, 4 var
- [BARU] Mode aman di ruang sempit atau ramai: laras ditarik ke dada, tidak menunjuk orang
- [BARU] Senapan dibawa santai di bahu atau selempang, laras ke bawah di desa, 4 var (daftar-animasi)
- [BARU] Mengacungkan senjata tanpa menembak, menurunkan tanda damai, 4 var (daftar-animasi)
- [BARU] Pindah bahu, bidik dari kiri, 2 var (daftar-animasi)
- [BARU] Naik tangga: senapan otomatis ke punggung atau selempang, pistol bisa tetap di satu tangan
- [BARU] Melompati pagar atau tembok rendah dengan senjata di tangan, 4 var
- [BARU] Berenang: senapan ke punggung, tidak bisa menembak di air dalam
- [BARU] Membuka pintu sambil memegang senjata: dorong bahu atau tangan kiri, 4 var
- [BARU] Menyandarkan senjata ke tepi blok atau sudut tembok untuk menstabilkan bidikan
- [BARU] Inersia: belok cepat membuat senjata telat mengikuti, makin berat makin telat
- [BARU] Berat senjata mengurangi kecepatan jalan dan menambah capek lewat stamina
- [BARU] Lengan capek kalau lama mengangkat senjata, bidikan makin goyang (2309)

## 2. Membidik

- [ADA] Naik ke bidik lewat animasi ke bahu, bidikan berbobot (aim Bodycam)
- [ADA] Titik bidik ikut posisi laras, bukan crosshair tetap (aim Bodycam)
- [ADA] Tembak dari pinggang, sebaran lebih lebar, senjata di depan perut (1946)
- [ADA] Teropong dan red dot lewat lensa beneran, render ke tekstur kecil (1925)
- [ADA] Napas menggoyang bidikan sniper, tahan napas memakai stamina (rincian sistem)
- [ADA] Bidikan gemetar karena detak jantung, darah hilang, takut, lengan cedera (1929)
- [BARU] Bidik lewat iron sight beneran di model senjata (2301)
- [BARU] Waktu naik bidik beda per senjata, stock, dan attachment
- [BARU] Bidik tahan atau toggle, terpisah untuk iron sight dan teropong, bisa diatur
- [BARU] Bidik dari bahu tanpa lewat sight (setengah bidik), sebaran di antara pinggang dan bidik penuh
- [BARU] Senjata dimiringkan 45 derajat untuk sight samping, 2 var
- [BARU] Bidik dari atas bahu untuk yang main TPP, tetap satu render
- [BARU] Zeroing teropong 100, 200, 300 m dan seterusnya, animasi putar kenop
- [BARU] Zeroing iron sight lewat daun bidik naik pada senapan tertentu
- [BARU] Teropong variabel: putar ring pembesaran dengan animasi tangan
- [BARU] Bayangan tepi teropong kalau kepala tidak pas di belakang lensa
- [BARU] Kilau lensa teropong terlihat musuh dari jauh saat kena matahari
- [BARU] Lensa basah hujan atau kena lumpur, perlu dilap dengan animasi
- [BARU] Kecerahan red dot bisa diatur, redup di malam hari
- [BARU] Goyang bidikan naik saat jalan, baru berhenti lari, lompat, atau terluka
- [BARU] Jongkok mengurangi goyang, tiarap paling stabil
- [BARU] Bipod di tepi blok atau saat tiarap, bidikan hampir diam (daftar-animasi)
- [BARU] Tahan napas kelamaan membuat napas tersengal dan goyang lebih parah sesudahnya
- [BARU] Pandangan kabur dan menyempit saat kehilangan darah ikut memengaruhi bidikan
- [BARU] Mata dominan bisa dipilih di pengaturan
- [BARU] Teropong besar di jarak dekat terasa sempit dan lambat
- [BARU] Tanpa crosshair, titik kecil opsional di pengaturan (default mati)

## 3. Menembak, mode tembak, dan recoil

- [ADA] Recoil fisik menggerakkan laras, tangan, bahu, dan badan, lalu balik pelan (recoil Bodycam)
- [ADA] Pola recoil sendiri tiap senjata (animasi tembakan Bodycam)
- [ADA] Kamera FPP ikut tersentak dari kepala model TPP (animasi tembakan Bodycam)
- [ADA] Recoil ikut kekuatan, capek, dan cedera lengan (rincian sistem)
- [ADA] Pistol liar, senapan ke bahu stabil, kaliber besar menggoyang kamera keras (recoil Bodycam)
- [ADA] Tembakan beruntun makin melenceng kalau tidak dikendalikan (recoil Bodycam)
- [ADA] Ganti mode tembak tunggal, burst, otomatis dengan jempol (1923)
- [ADA] Laras panas menurunkan akurasi, keluar uap kena hujan (1950)
- [ADA] Recoil lebih kecil saat jongkok dan tiarap (1947)
- [BARU] Pola recoil tetap per senjata plus acak kecil, jadi pemain bisa belajar mengendalikan
- [BARU] Tembakan pertama menyentak lebih besar, lalu stabil kalau dikendalikan
- [BARU] Laju tembak beda tiap senjata, terasa di suara dan recoil
- [BARU] Semi otomatis harus melepas pelatuk, revolver double action pelatuknya berat
- [BARU] Revolver single action: palu dikokang jempol dulu, animasi sendiri
- [BARU] Bolt action dikokang tiap tembakan, bisa tanpa turun bidikan (daftar-animasi)
- [BARU] DMR: recoil lebih besar dari AR tapi lebih akurat
- [BARU] Burst 2 atau 3 peluru sesuai senjata
- [BARU] Tembakan pertama dari laras dingin sedikit beda titik kenanya
- [BARU] Senjata kosong: klik kosong, slide terkunci di belakang, 4 var (daftar-animasi)
- [BARU] Pengaman senjata on dan off dengan animasi jempol
- [BARU] Tembak buta dari balik penutup, 2 var (daftar-animasi)
- [BARU] Tembak sambil mundur dan menyamping, 4 var (daftar-animasi)
- [BARU] Tembak dari atas kuda atau gerobak, 2 var (daftar-animasi)
- [BARU] Tembak telentang setelah jatuh, 2 var (daftar-animasi)
- [BARU] Tembak saat condong, recoil ikut mendorong badan ke samping
- [BARU] Tembak tangan kiri kalau tangan kanan cedera
- [BARU] Kaliber besar mendorong badan penembak mundur, bisa jatuh kalau pijakan jelek
- [BARU] Pegangan salah pada kaliber besar bisa memar bahu lewat sistem tubuh
- [BARU] Salah tembak langka kalau jatuh dengan jari di pelatuk dan pengaman mati

## 4. Isi ulang

- [ADA] Magasin lepas: penuh, taktis, darurat, tangan cedera, jongkok, tiarap (daftar senjata)
- [ADA] Taktis menyimpan magasin sisa, darurat menjatuhkannya (isi ulang Bodycam)
- [ADA] Revolver satu per satu dan speedloader (daftar senjata)
- [ADA] Stripper clip untuk SKS dan Kar98k, bolt action (daftar senjata)
- [ADA] Tangan beneran memegang magasin, peluru, dan bolt (isi ulang Bodycam)
- [ADA] Cek sisa peluru dengan melihat magasin (isi ulang Bodycam)
- [ADA] Isi ulang lambat kalau tangan tertembak (1954, 2310)
- [ADA] Isi ulang manual beda gerakan tiap senjata (2303 sejalan dengan daftar senjata)
- [BARU] Isi ulang kosong lebih lama dari taktis karena harus tarik kokang atau tekan slide release
- [BARU] Sisa satu peluru di kamar saat isi ulang taktis
- [BARU] Isi ulang bisa dibatalkan di tengah, magasin tidak hilang
- [BARU] Revolver dan bolt bisa menembak di sela mengisi satu-satu
- [BARU] Isi ulang saat lari dan isi ulang panik dengan peluru jatuh, 4 var (daftar-animasi)
- [BARU] Tiarap: badan miring sedikit untuk magasin panjang
- [BARU] Letak magasin (rompi kain, kantong paha, saku, tas) mengubah kecepatan dan animasi
- [BARU] Magasin jatuh jadi benda 3D dan bisa dipungut (daftar-animasi)
- [BARU] Magasin gagal terkunci saat panik atau tangan gemetar, harus ditepuk ulang
- [BARU] Urutan cek macet: tepuk magasin, kokang, lihat kamar
- [BARU] Cek kamar: tarik slide sedikit untuk lihat peluru, 2 var
- [BARU] Bolt didorong maju dengan telapak kalau kotor
- [BARU] Magasin atas ala P90 dilepas dan dipasang dari atas, animasi khusus
- [BARU] Magasin di gagang ala UZI dimasukkan dari bawah gagang
- [BARU] Magasin ala AK dimiringkan lalu diayun masuk
- [BARU] Suara isi ulang beda per senjata dan per lantai tempat magasin jatuh
- [BARU] NPC memakai animasi isi ulang yang sama, bisa salah kalau panik

## 5. Amunisi dan magasin

- [ADA] Item peluru per kaliber, dibuat perajin dan ekonomi desa (rincian sistem)
- [ADA] Magasin setengah isi tetap tersimpan, diisi satu per satu (1928, 2304)
- [ADA] Selongsong kosong jatuh 3D, dipungut, dan didaur ulang (rincian sistem, 1965)
- [ADA] Pedagang senjata dan peluru (1932)
- [BARU] Jenis peluru per kaliber: biasa, ujung lunak untuk berburu, tembus armor, tracer, subsonik
- [BARU] Tracer: jejak cahaya terlihat dan memberi tahu arah penembak
- [BARU] Subsonik: lebih pelan, sangat sunyi dengan peredam, jatuh lebih banyak
- [BARU] Peluru isi ulang buatan sendiri bisa gagal tembak atau lemah
- [BARU] Peluru basah atau tua lebih sering gagal
- [BARU] Magasin pegas lemah membuat macet kalau lama diisi penuh
- [BARU] Alat pengisi magasin membuat isi peluru lebih cepat
- [BARU] Berat peluru dan magasin dihitung di inventori
- [BARU] Kotak, kantong, dan sabuk peluru sebagai wadah, 2 var isi (daftar-animasi)
- [BARU] Peluru lepas di kantong berbunyi saat lari
- [BARU] Jenis peluru bisa dicampur di satu magasin, urutannya dicatat
- [BARU] Peluru kena api meletup kecil, bukan ledakan besar
- [BARU] Cek isi magasin dari berat: diangkat dan digoyang, animasi sendiri

## 6. Attachment

- [ADA] Senter dan laser (1921)
- [ADA] Peredam (1922)
- [ADA] Teropong dan red dot (1925)
- [ADA] Pasang attachment pakai tangan di meja kerja atau di tangan (1991)
- [BARU] Sight: red dot, holografik, teropong tetap 2x, 3x, 4x, 6x, 8x, teropong variabel, teropong sniper 8x sampai 15x
- [BARU] Sight samping atau red dot kecil di atas teropong
- [BARU] Rel aksesoris atas, bawah, dan samping, tiap senjata punya slot sendiri
- [BARU] Grip depan: vertikal, miring, setengah, tipis, masing-masing efek recoil dan bidik beda
- [BARU] Kompensator: laras kurang naik, suara lebih keras ke samping
- [BARU] Flash hider: kilatan moncong lebih kecil
- [BARU] Muzzle brake untuk sniper besar
- [BARU] Stock lipat dan bisa diatur panjang, bantalan pipi untuk sniper
- [BARU] Magasin besar, magasin kembar diikat, magasin drum
- [BARU] Bipod lipat (daftar-animasi)
- [BARU] Sabuk peluru di stock sniper untuk isi cepat
- [BARU] Selempang satu titik dan dua titik, mengubah cara bawa dan ganti senjata
- [BARU] Laser terlihat NPC dan membuat mereka sadar sedang dibidik
- [BARU] Senter mode kedip untuk menyilaukan (reaksi silau 1918)
- [BARU] Peredam aus dan perlu dibersihkan, makin panas makin kurang efektif
- [BARU] Attachment menambah berat dan mengubah goyang serta waktu bidik
- [BARU] Attachment terlihat di model TPP, juga saat senjata di punggung
- [BARU] Attachment bisa rusak, lepas, atau bergeser kalau senjata jatuh atau kena peluru
- [BARU] Attachment buatan perajin desa dengan kualitas beda
- [BARU] Cat dan kamuflase senjata dari perajin, pudar ikut pemakaian

## 7. Balistik

- [ADA] Kecepatan peluru, jatuh karena gravitasi, angin ringan (rincian sistem)
- [ADA] Tembus atau memantul sesuai blok dan sudut (rincian sistem, 2306)
- [ADA] Peluru nyasar tetap jalan dan bisa kena yang di belakang (1937)
- [ADA] Peluru di air melambat cepat (1975)
- [ADA] Peluru dihitung sebagai sinar cepat di Rust (kinerja)
- [ADA] Kaca, kabel, lampu, gembok, barang di tangan, pipa, ternak, tali, api (1971-1980)
- [ADA] API supaya peluru mod lain tetap membuat luka realistis (senjata buatan sendiri)
- [BARU] Waktu tempuh peluru terasa di jarak jauh, sasaran bergerak harus didahului
- [BARU] Peluru melambat sepanjang jalan, energi saat kena ikut jarak
- [BARU] Tabel tembus per blok: daun, kaca, kayu tipis, papan, pintu, tanah, batu, besi
- [BARU] Tembus tubuh: peluru keluar dengan sisa energi dan bisa kena orang di belakang
- [BARU] Peluru pecah atau penyok setelah kena tulang atau blok keras, mengubah luka
- [BARU] Memantul di permukaan air kalau sudutnya rendah
- [BARU] Angin cuaca memengaruhi sniper jarak jauh, terlihat dari daun dan asap
- [BARU] Tembak naik atau turun lereng tidak sama dengan tembak datar
- [BARU] Tampilan debug lintasan, tembus, dan mantul di mode pengembang untuk tes

## 8. Suara

- [ADA] Suara sendiri untuk tembakan, kokang, isi ulang, selongsong jatuh (rincian sistem)
- [ADA] Fisika suara: gema di gua, teredam di balik tembok (rincian sistem, 2307)
- [ADA] Keras dan kering di luar, berdengung di dalam, telinga berdenging (suara Bodycam)
- [ADA] Peredam mengecilkan jarak reaksi AI (1922)
- [ADA] Suara tembakan memancing AI sesuai kaliber (rincian sistem)
- [BARU] Suara berubah ikut jarak: dekat tajam, jauh tumpul dan bergemuruh
- [BARU] Di jarak jauh kilatan terlihat dulu, suara menyusul sesuai kecepatan suara
- [BARU] Retakan peluru supersonik lewat dekat, lalu dentuman tembakan menyusul
- [BARU] Desing peluru subsonik dan peluru memantul lewat dekat
- [BARU] Suara kena beda: daging, tulang, kayu, logam, batu, tanah, air, kaca, armor
- [BARU] Arah tembakan bisa ditebak lewat suara 3D, gema lembah bisa menyesatkan
- [BARU] Ekor gema beda di hutan, padang, gua, rumah, dan lembah
- [BARU] Bunyi mekanisme: klik mode tembak, pengaman, slide terkunci, magasin masuk
- [BARU] Gemerincing peralatan makin keras kalau bawa banyak barang
- [BARU] Senjata berbunyi kalau terbentur tembok atau pagar
- [BARU] Pendengaran turun sementara bertingkat, bisa rusak permanen kalau sering menembak di dalam ruangan
- [BARU] Pelindung telinga sederhana mengurangi denging tapi juga suara sekitar

## 9. Efek visual

- [ADA] Kilatan dan asap moncong, partikel dibatasi (1949)
- [ADA] Lubang peluru decal, serpihan kayu dan batu, percikan di logam (1930)
- [ADA] Selongsong 3D keluar, memantul, dan berbunyi (rincian sistem, 2308)
- [ADA] Kamera ala bodycam dengan sedikit efek lensa lebar, bisa dimatikan (kamera Bodycam)
- [ADA] Uap dari laras panas kena hujan (1950)
- [BARU] Kilatan moncong menerangi sekitar sesaat lewat cahaya dinamis
- [BARU] Asap tembakan menggantung di ruang tertutup
- [BARU] Tanah muncrat kena tanah, air terciprat kena air
- [BARU] Daun rontok dan ranting patah kena peluru
- [BARU] Percikan dan kabut darah sesuai kaliber di gore 3D
- [BARU] Lubang keluar lebih besar di dinding tipis
- [BARU] Udara bergetar di atas laras setelah tembakan beruntun
- [BARU] Selongsong panas mengepul sebentar dan bisa menyulut jerami kering (langka)
- [BARU] Motion blur ringan ala bodycam, opsional
- [BARU] Tepi layar gelap dan warna pudar saat ditekan tembakan
- [BARU] Layar kabur, goyang, dan pudar saat tertembak, sesuai sistem tubuh tanpa HP

## 10. Kerusakan dan perawatan senjata

- [ADA] Kotor, macet, dan aus memakai sistem alat dan perawatan (daftar senjata)
- [ADA] Macet dibetulkan dengan kokang manual, beberapa variasi (1924, 2305)
- [BARU] Membersihkan senjata: bongkar, sikat laras, oles minyak, rakit lagi, 2 var (daftar-animasi)
- [BARU] Jenis macet: gagal masuk, selongsong tersangkut, dua peluru berebut masuk, gagal tembak, masing-masing cara beresnya sendiri
- [BARU] Kondisi bertahap: baru, baik, aus, rusak, tidak bisa dipakai
- [BARU] Cepat kotor di lumpur, pasir, salju, dan air
- [BARU] Laras tersumbat bisa pecah kalau dipaksa menembak
- [BARU] Karat kalau disimpan basah lama
- [BARU] Laras aus menurunkan akurasi pelan-pelan, bisa diganti di pedagang (1932)
- [BARU] Senjata jatuh dari tinggi bisa merusak sight atau menggeser zeroing
- [BARU] Kena peluru atau ledakan bisa merusak senjata
- [BARU] Perbaikan di meja kerja dengan suku cadang, atau oleh perajin desa
- [BARU] Alat pembersih sebagai item: sikat laras, minyak, kain
- [BARU] Senjata murah buatan desa lebih sering macet

## 11. Reaksi tubuh tertembak dan ragdoll

- [ADA] Luka tanpa HP: tembus organ, pendarahan, patah tulang, peluru tertinggal (rincian sistem)
- [ADA] Reaksi sesuai arah, kaliber, dan bagian: tersentak, terhuyung, jatuh, berlutut, tetap lari (2199, animasi tembakan Bodycam)
- [ADA] Tanpa efek terlempar berlebihan (rincian sistem)
- [ADA] Kaki kena pincang atau jatuh, tangan kena senjata bisa lepas (1954)
- [ADA] Hitbox mengikuti pose (hitbox lanjutan-10)
- [ADA] Ditekan tembakan: menunduk, bidikan memburuk (1981)
- [BARU] Reaksi per bagian: kepala tersentak, bahu terpelintir, perut terlipat, paha tertekuk, 4 var (daftar-animasi)
- [BARU] Tangan refleks ke luka lalu melihat darah di tangan, 4 var (daftar-animasi)
- [BARU] Kena di badan tapi tetap maju, 6 var (daftar-animasi)
- [BARU] Reaksi ditekan tembakan: menunduk, lari merunduk, tutup kepala, 6 var (daftar-animasi)
- [BARU] Tubuh yang sudah ragdoll tetap bereaksi kecil saat ditembak lagi
- [BARU] Yang tertembak berusaha merangkak ke penutup atau menekan lukanya
- [BARU] Kena dada atau perut membuat napas sesak dan bicara terputus
- [BARU] Kena kepala tidak selalu mati seketika, tergantung bagian otak dan sudut
- [BARU] Kena tulang belakang membuat lumpuh sebagian lewat sistem saraf
- [BARU] Luka masuk kecil, luka keluar besar, terlihat di gore 3D
- [BARU] Tembak menempel badan membuat luka bakar mesiu
- [BARU] Mayat bisa jadi penutup, tembus atau tidak tergantung kaliber
- [BARU] Pemain yang kena: kamera tersentak ke arah tembakan dan bidikan terganggu

## 12. Armor dan helm (hanya armor vanilla)

- [ADA] Armor vanilla menahan peluru sesuai bahan dan kaliber, tanpa item rompi atau helm baru (1931)
- [ADA] Peluru tertahan tetap bisa memar atau retak tulang, durability turun (1931)
- [BARU] Kena kepala memakai helm: kepala terpental, linglung sebentar, 4 var (daftar-animasi)
- [BARU] Cakupan per bagian: helm menutup kepala atas, zirah menutup dada, leher dan wajah tetap terbuka
- [BARU] Peluru bisa memantul dari helm kalau sudutnya miring
- [BARU] Titik armor yang sering kena makin penyok dan makin lemah
- [BARU] Serpihan peluru dari armor bisa melukai leher atau lengan
- [BARU] Peluru tembus armor mengalahkan bahan yang lebih lemah
- [BARU] Armor berat menambah capek dan suara langkah
- [BARU] Armor terlihat penyok dan berlubang di model

## 13. Inventori dan berat

- [BARU] Slot senjata terbatas: dua senapan (punggung dan selempang) dan satu pistol di sarung
- [BARU] Berat total senjata, peluru, dan armor memengaruhi stamina, kecepatan, dan suara
- [BARU] Letak barang menentukan kecepatan ambil (kantong dada lebih cepat dari tas)
- [BARU] Tas kecil, sedang, besar dari perajin, menambah kapasitas dan berat
- [BARU] Ambil senjata dari tanah atau mayat dengan animasi, tidak instan, 4 var
- [BARU] Buang senjata ke tanah jadi benda 3D, bisa diambil NPC
- [BARU] Pindahkan attachment dari senjata di tanah ke senjata sendiri (animasi 1991)
- [BARU] Senjata di punggung terlihat dan bisa tersangkut di tempat sempit
- [BARU] Menyerahkan senjata ke orang lain, laras ke bawah, 2 var (daftar-animasi)
- [BARU] Menu lingkar cepat untuk pilih senjata, peluru, dan granat

## 14. Ganti senjata dan holster

- [ADA] Senjata dibawa di badan: paha, punggung, selempang, bergoyang ikut langkah (1926)
- [ADA] Ganti senjata: pistol dicabut dari sarung, senapan ke punggung dulu (1945)
- [BARU] Ganti cepat ke pistol saat senapan macet atau kosong (daftar-animasi)
- [BARU] Senapan dilepas ke selempang lalu cabut pistol, lebih cepat dari ditaruh ke punggung
- [BARU] Sarungkan senjata supaya tangan kosong, tombol sendiri
- [BARU] Letak sarung bisa dipilih: paha, pinggang, dada, ketiak
- [BARU] Cabut cepat dengan risiko tembakan pertama lebih meleset
- [BARU] Ganti senjata saat jongkok dan tiarap dengan animasi sendiri
- [BARU] Pistol di sarung bisa direbut lawan dari dekat

## 15. Granat dan barang lempar

- [BARU] Lempar granat atau bom buatan: cabut pin, ancang-ancang, lempar atas dan bawah, 4 var (daftar-animasi)
- [BARU] Tahan setelah pin dicabut untuk mempersingkat waktu, meledak di tangan kalau kelamaan
- [BARU] Lempar melambung, datar, atau menggelinding, memantul di blok dengan fisika
- [BARU] Lempar sambil condong, jongkok, dan tiarap
- [BARU] Granat pecahan: serpihan dihitung sebagai sinar di Rust, luka per bagian tubuh
- [BARU] Granat asap menutupi pandangan AI dan pemain, terbawa angin
- [BARU] Granat kejut bawaan: buta putih, tuli, berdenging (sekarang baru lewat integrasi mod, lanjutan-1)
- [BARU] Bom api botol, apinya menyebar ikut angin (memakai api 1980)
- [BARU] Dinamit bersumbu untuk tambang dan serangan bandit
- [BARU] NPC berteriak peringatan, menghindar, atau menendang balik granat
- [BARU] Ledakan melempar ragdoll sesuai jarak dan arah (2220)
- [BARU] Granat dibuat perajin dan dijual pedagang (1932)

## 16. Pertarungan jarak dekat dengan senjata

- [BARU] Pistol whip dan hantam popor, 4 var (daftar-animasi)
- [BARU] Sangkur di laras senapan, tusukan memakai sistem luka pisau
- [BARU] Dorong laras ke badan lawan untuk bikin jarak
- [BARU] Rebut senjata lawan dari dekat, 4 var, memakai senjata lepas (lanjutan-5)
- [BARU] Tepis laras lawan ke samping saat dia menembak dari dekat
- [BARU] Pisau cepat tangan kiri tanpa ganti senjata

## 17. AI NPC memakai senjata

- [ADA] Penjaga dan bandit memakai senjata sesuai ekonomi dan peran, berlindung, mundur saat peluru habis (rincian sistem)
- [ADA] Villager biasa takut suara tembakan (rincian sistem)
- [ADA] Ditekan tembakan, ingat posisi terakhir, tebak arah suara (1981-1983)
- [ADA] Isi ulang di tempat aman, bersihkan ruangan, panik menembak asal (1984-1986)
- [ADA] Pura-pura menyerah, lempar barang mengalihkan, jarak sesuai senjata, tolong teman (1987-1990)
- [ADA] Patroli bersenjata dan berburu pakai senapan (1962, 1963)
- [BARU] Isyarat tangan tim: tunjuk, tahan, maju, mundur, diam, 6 var (daftar-animasi)
- [BARU] Akurasi NPC ikut pengalaman, capek, luka, cahaya, dan jarak, tanpa bidikan sempurna
- [BARU] NPC memakai condong, jongkok, dan tiarap dengan animasi yang sama seperti pemain
- [BARU] NPC mengapit dari samping dan maju bergantian (satu maju, satu menembak)
- [BARU] NPC menyerah kalau kalah jumlah atau luka parah, menjatuhkan senjata
- [BARU] NPC mengambil senjata dan peluru dari mayat kawan
- [BARU] NPC membetulkan macet dan isi ulang dengan animasi, bisa gagal kalau panik
- [BARU] NPC memakai granat dan asap untuk maju atau mundur
- [BARU] NPC sniper pindah posisi setelah beberapa tembakan
- [BARU] Penjaga memberi peringatan dulu sebelum menembak, tergantung peran
- [BARU] Hanya NPC dekat yang menghitung bidikan penuh, yang jauh disederhanakan (target tick 8/20 ms)

## 18. HUD minimal

- [ADA] Tanpa angka peluru, sisa dicek lewat lihat magasin (isi ulang Bodycam)
- [BARU] HUD default kosong: tanpa crosshair dan tanpa bar darah
- [BARU] Ikon kecil sebentar saat ganti mode tembak, bisa dimatikan
- [BARU] Hasil cek magasin berupa kata: penuh, setengah, hampir habis
- [BARU] Kompas opsional di atas layar, default mati
- [BARU] Angka zeroing muncul sebentar saat menyetel teropong
- [BARU] Tiap elemen HUD bisa dimatikan untuk mode realistis penuh
- [BARU] Penanda teman opsional untuk multiplayer

## 19. Latihan dan tes

- [ADA] Poles lewat video: rekam aim, recoil, isi ulang, goyang kamera tiap senjata (Bodycam)
- [ADA] Tes tembak ke tiap bagian tubuh dan tiap jenis blok (rincian sistem)
- [BARU] Lapangan tembak di desa dengan sasaran kayu dan jarak bertanda untuk latihan dan zeroing
- [BARU] Kemampuan menembak naik lewat latihan: kontrol recoil dan isi ulang makin cepat
- [BARU] Layar uji pengembang: grafik recoil, sebaran, dan waktu bidik per senjata
