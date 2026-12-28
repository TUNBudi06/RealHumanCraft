# Prompt lanjutan 5 (RealHumanCraft)

Kerjakan setelah semua bagian prompt lanjutan 4 lolos tes dan disetujui. Semua aturan di prompt sebelumnya tetap berlaku, termasuk aturan anti kaku, satu sumber pose untuk FPP dan TPP, arsitektur AI hidup, multithread di Rust, efek 3D, layar tubuh interaktif, dan mode bertarung otomatis. Fokus tetap kehidupan villager, ragdoll, dan medis realistis. Tidak ada unsur agama, tidak ada sistem suhu tubuh, dan tidak ada zombie besar. Kalau ada bagian lanjutan 4 yang perlu dibenerin, kerjakan bagian koreksi di file ini dulu.

## Pertarungan dan medis
1. **Telinga berdenging:** ledakan, tembakan mod, atau benturan keras di dekat kepala membuat suara game teredam dan berdenging beberapa detik sampai beberapa menit, makin dekat makin lama. Ledakan yang sangat dekat bisa merusak gendang telinga (darah menetes dari telinga, pendengaran satu sisi turun sampai sembuh atau permanen), dan villager yang terkena menutup telinga, menggeleng, dan bicara lebih keras. Suara yang teredam ikut sisi telinga yang rusak, dan bisa dikurangi di config.
2. **Sengatan lebah dan alergi:** tiap villager dan pemain punya peluang alergi sengatan yang tersimpan di data tubuh. Sengatan membuat bengkak dan merah di titik sengatan di model 3D, nyeri, dan gatal. Yang alergi bisa bengkak menyebar, wajah dan bibir membengkak, sesak napas, sampai pingsan kalau tidak ditangani. Penanganan: cabut sengat dengan dikerok (bukan dijepit, supaya racun tidak terperas), kompres dingin, dan suntikan auto-injector untuk reaksi berat. Animasi wajib: mengibas lebah, menepuk bagian yang disengat, mencabut sengat dari layar tubuh, menggaruk, napas berat, dan menyuntik paha. Lanjutkan sistem sengatan lebah yang sudah ada di prompt lanjutan 1, jangan duplikasi.
3. **Senjata terlepas dari tangan:** tangkisan keras, bentrok senjata yang kalah, pukulan ke tangan atau pergelangan, tangan berkeringat atau berdarah, jari putus, dan lengan patah bisa membuat senjata terlempar dari genggaman. Senjata terbang sesuai arah pukulan memakai fisika, lalu jatuh atau menancap di dunia. Pemilik bisa memungutnya dengan animasi membungkuk cepat yang membuatnya rentan, atau berganti ke senjata cadangan atau tangan kosong. Mob juga bisa terlucuti dan berebut memungut senjata. Genggaman yang kuat (keahlian, kedua tangan, sarung tangan) mengurangi peluang terlepas.
4. **Lawan pura-pura mati:** sebagian perampok, tentara, atau villager licik yang kalah bisa menjatuhkan diri ke ragdoll dan diam seperti mati, dengan napas yang sangat pelan. Saat pemain lengah, membalikkan badan, atau mendekat untuk menjarah, dia bangun dengan animasi cepat dan menyerang atau kabur. Tanda yang bisa dibaca pemain yang teliti: dada masih naik turun pelan, tidak ada genangan darah yang membesar, mata berkedip, dan tidak ada kaku mayat. Memeriksa denyut lewat layar tubuh atau menusuk pelan membongkar sandiwaranya. Zombie dan hewan tidak melakukan ini.
5. **Darah di bilah senjata:** pedang, kapak, pisau, dan tombak ternoda darah di model 3D sesuai bagian bilah yang mengenai tubuh, makin banyak setelah tiap serangan, dan menetes saat diam. Darah mengering jadi lebih gelap. Senjata bisa dilap dengan kain lewat animasi mengusap bilah, atau dicuci di air. Darah yang dibiarkan mempercepat karat dan mengurangi ketajaman, dan bilah kotor menaikkan risiko infeksi pada luka yang dibuatnya. Villager menjauh atau takut melihat orang membawa senjata berdarah di desa, dan penjaga bisa menghampiri untuk bertanya.
6. **Rebranding skin dokter dan perawat:** dokter dan perawat villager harus langsung bisa dibedakan dari jauh, dari villager biasa dan dari satu sama lain. Buat model dan tekstur baru di Blockbench yang memakai kerangka tubuh mod ini:
    - **Dokter:** jas putih panjang sampai lutut dengan kancing, kemeja dan celana panjang di dalam, stetoskop menggantung di leher, saku dada berisi alat tulis dan senter kecil, kacamata untuk sebagian dokter, dan tas dokter kulit saat datang ke rumah pasien.
    - **Perawat:** seragam rapi berwarna lembut (misalnya biru muda atau hijau muda) dengan lengan pendek, celana panjang, sepatu tertutup, penutup kepala atau rambut diikat, jam di saku dada, dan sabuk atau tas kecil berisi perban, gunting, dan termometer.
    - **Perlengkapan sesuai tugas:** saat operasi atau mengurus pasien infeksi, keduanya memakai gaun operasi, masker, sarung tangan, dan penutup kepala sebagai lapisan yang dipakai dan dilepas dengan animasi. Saat wabah, pelindung wajib dari bagian medis zombie tampil di model.
    - **Kotor dan rusak:** jas dan seragam bisa terkena darah, kotoran, dan cairan, menjadi noda 3D yang bertahan sampai dicuci, dan bisa sobek terkena serangan memakai sistem pakaian sobek yang sudah ada.
    - **Tingkat dan variasi:** dokter senior dan dokter muda dibedakan lewat detail kecil (misalnya warna pin atau papan nama), dan tiap dokter dan perawat punya variasi wajah, rambut, warna kulit, dan postur supaya tidak kembar. Tidak ada simbol agama.
    - **Tetap cocok dengan sistem tubuh:** luka, bekas luka, perban, gips, prostetik, dan anggota yang hilang tetap terlihat benar di atas pakaian baru, dan potongan tubuh memakai tekstur pakaian ini di bagian luarnya.
7. **Animasi dokter dan perawat:** semua gerakan tenaga medis wajib beranimasi penuh, memakai satu sumber pose yang sama untuk FPP dan TPP dan aturan anti kaku yang sudah ada. Minimal:
    - **Dokter:** berjalan cepat tapi tenang menuju pasien, berlutut di samping pasien di tanah, memeriksa denyut di leher dan pergelangan, mendengarkan dada dengan stetoskop, menyenter mata, meraba perut dan anggota yang patah, menulis di catatan, mencuci tangan sebelum dan sesudah menangani, memakai dan melepas sarung tangan dan masker, operasi dengan tangan yang stabil, dan menjelaskan kondisi ke keluarga dengan gestur tangan.
    - **Perawat:** berlari kecil saat dipanggil, mendorong kursi roda dan ranjang, menggotong tandu berdua dengan langkah seirama, memasang infus dan mengatur tetesannya, mengganti perban, menyuapi dan memberi minum pasien, membetulkan selimut, menenangkan pasien yang meronta, memberikan alat ke dokter saat operasi, dan membersihkan dan merapikan klinik.
    - **Reaksi:** wajah dan postur ikut keadaan (fokus saat operasi, lega saat pasien selamat, lesu dan sedih saat pasien meninggal, lelah setelah shift panjang dengan bahu turun dan langkah lambat), dan tangan gemetar sebentar setelah kasus berat.
    - **Kerja sama:** dokter dan perawat bergerak tanpa saling tembus, saling memberi jalan di ruang sempit, dan melakukan tindakan berdua dengan posisi tangan yang tepat (IK dua tulang) di tubuh pasien.
    - **Tes:** semua animasi dicek di FPP, TPP, dan multiplayer, termasuk saat dokter atau perawat sendiri terluka atau pincang.

## Kehidupan tenaga medis
8. **Murid dokter:** villager muda bisa menjadi murid dokter di klinik. Awalnya dia hanya memegang dan menyerahkan alat, membersihkan, dan mengamati, lalu bertahap boleh memperban, menyuntik, menjahit luka kecil, dan akhirnya operasi kecil di bawah pengawasan, sesuai keahlian yang naik dari pengalaman. Murid yang ceroboh bisa membuat kesalahan kecil yang dikoreksi dokter, dengan animasi dokter menunjukkan cara yang benar. Kalau dokter meninggal atau pindah, murid yang sudah cukup ahli menggantikannya. Skinnya versi sederhana seragam dokter (misalnya jas lebih pendek tanpa stetoskop) supaya bisa dibedakan.
9. **Shift jaga:** dokter dan perawat bergantian jaga siang dan malam sesuai jadwal klinik, dengan serah terima pasien saat pergantian (animasi membaca catatan bersama dan menunjuk pasien). Yang jaga malam lama-lama terlihat mengantuk (menguap, mengucek mata, bersandar), bergerak lebih lambat, dan langkah interaktifnya lebih goyang, memakai sistem tidur dan lelah yang sudah ada. Klinik kecil yang kekurangan tenaga membuat satu orang jaga terlalu lama, dan pasien malam harus membangunkan dokter di rumahnya.
10. **Dokter bisa salah:** diagnosis dokter memakai peluang yang ikut keahlian, kelelahan, cahaya, dan seberapa jelas gejalanya, sehingga dokter yang capek atau kurang ahli bisa salah menebak penyakit atau luka dalam (misalnya mengira memar biasa padahal pendarahan dalam). Kesalahan tercatat di riwayat pasien dan baru ketahuan saat gejala memburuk atau diperiksa ulang. Pasien atau keluarga bisa meminta pendapat dokter lain di desa lain, dan dokter yang sering salah kehilangan kepercayaan warga, sedangkan yang mengakui dan memperbaiki kesalahannya tetap dihormati.
11. **Peluit darurat:** penjaga, perawat, dan dokter membawa peluit. Saat menemukan korban, serangan, atau kebakaran, mereka meniup peluit dengan animasi dan pola bunyi berbeda (panggilan medis, bahaya zombie, kebakaran). Villager yang mendengar bereaksi sesuai pola dan keberaniannya: tenaga medis dan penjaga datang ke arah suara, warga biasa berlindung atau membantu. Suara peluit ikut sistem suara dan jarak, teredam oleh dinding, dan pemain bisa membuat dan meniup peluit sendiri.
12. **Dokter keliling:** desa kecil yang tidak punya klinik dikunjungi dokter atau murid dokter dari desa terdekat seminggu sekali, berjalan kaki atau naik kuda dengan tas dokter. Dia membuka tempat periksa sementara di balai desa atau rumah kepala desa, warga antre membawa keluhan, dan kasus berat dibawa ke klinik besar. Jadwalnya tercatat di papan desa, bisa batal kalau cuaca buruk, jalan berbahaya, atau ada wabah di desanya sendiri, dan dokter keliling bisa diserang zombie atau perampok di jalan sehingga butuh pengawal.

## Pertarungan dan ragdoll
13. **Kabur dari pertarungan:** lawan yang luka parah, kehilangan senjata, atau kalah jumlah bisa kabur dengan animasi lari terpincang sesuai lukanya (memegang luka, menyeret kaki, menoleh ke belakang). Dia meninggalkan jejak tetesan darah 3D di tanah yang makin jarang kalau lukanya mulai berhenti berdarah, dan jejak itu bisa diikuti pemain, penjaga, anjing, atau zombie yang mengendus darah. Yang kabur bisa bersembunyi, minta tolong ke desa lain, pingsan di jalan karena kehilangan darah, atau kembali membawa teman.
14. **Jatuh dari ketinggian sesuai cara mendarat:** cedera jatuh dihitung dari bagian tubuh yang menyentuh tanah pertama kali di ragdoll XPBD, bukan hanya dari tinggi jatuh. Kaki duluan: patah pergelangan, kaki, atau lutut, dan benturan bisa naik ke pinggul dan tulang belakang. Tangan duluan: patah pergelangan atau lengan. Bokong atau punggung duluan: cedera tulang belakang dan bisa lumpuh. Kepala duluan: gegar otak, patah tulang leher, paling fatal. Berguling saat mendarat, mendarat di air, jerami, salju, atau daun mengurangi cedera, dan menekuk lutut saat mendarat dengan sengaja mengurangi cedera kaki.
15. **Bertarung di kegelapan:** di tempat gelap, bidikan dan tangkisan lebih sering meleset, lawan baru terlihat saat dekat atau terkena cahaya, dan suara langkah jadi petunjuk utama. Obor bisa dipegang di tangan kiri dengan kuda-kuda khusus: menerangi sekitar, mengayun obor untuk menghalau, membakar lawan atau zombie, dan bisa jatuh atau padam saat terkena pukulan, air, atau angin. Lentera di sabuk menerangi lebih sedikit tapi membebaskan dua tangan.
16. **Mengikat tawanan:** lawan yang menyerah atau pingsan bisa diikat tangannya dengan tali lewat animasi (memutar lengan ke belakang, melilit pergelangan, menarik simpul), dan kakinya bisa ikut diikat. Tawanan yang terikat berjalan pelan, bisa dituntun dengan tali, didudukkan, atau diserahkan ke penjaga untuk dikurung. Ikatan yang buruk bisa dilepas pelan-pelan oleh tawanan yang kuat atau licik, dan ikatan terlalu kencang lama-lama membuat tangannya kebas dan kebiruan memakai sistem sirkulasi yang sudah ada.
17. **Didorong dari tepi:** dorongan, tendangan, atau hantaman perisai di tepi tebing, tangga, jembatan, tembok, atau atap bisa membuat lawan kehilangan keseimbangan dan jatuh memakai ragdoll XPBD. Yang terdorong punya refleks: tangan meraih tepi, pagar, atau tali di dekatnya, atau meraih penyerang dan ikut menyeretnya. Berat badan, kuda-kuda, dan stamina menentukan seberapa mudah didorong, dan villager dan mob ikut bisa memakai dan terkena dorongan ini.
18. **Bergantung dan ditarik dari tepi:** orang yang berhasil meraih tepi menggantung dengan animasi tangan mencengkeram dan kaki mencari pijakan. Stamina genggaman berkurang terus, lebih cepat kalau tangan terluka atau badan berat, dan dia bisa berusaha naik sendiri. Penolong bisa merunduk dan menarik dengan tangan (butuh kekuatan, bisa ikut tertarik kalau lemah), melempar tali, atau dibantu dua orang. Penyerang bisa juga menginjak tangan yang mencengkeram. Kalau genggaman habis, dia jatuh dan cedera dihitung dari cara mendarat.
19. **Penjaga patroli malam:** penjaga berkeliling desa di malam hari mengikuti rute yang berganti-ganti, membawa obor atau lentera dan peluit, mengecek pintu dan jendela rumah, menyapa warga yang masih di luar, menyuruh anak pulang, dan menghalau zombie di pinggir desa. Penjaga yang patroli lama terlihat mengantuk dan lebih lengah, bergantian dengan penjaga lain di tengah malam, dan menemukan korban, pencuri, atau kebakaran lalu meniup peluit sesuai polanya. Desa yang patrolinya rapat lebih jarang kemasukan zombie dan pencuri.
20. **Papan pengumuman interaktif:** papan pengumuman di balai desa dan alun-alun (yang sudah ada di prompt lanjutan 3) dikembangkan menjadi blok 3D yang bisa didekati dan dibaca. Isinya ditulis otomatis oleh kepala desa, dokter, dan penjaga: jadwal dokter keliling dan jam besuk klinik, peringatan wabah dan aturan karantina, catatan wabah, poster buronan, orang hilang, lowongan kerja, acara desa, latihan lonceng bahaya, dan berita kematian tanpa unsur agama. Pemain bisa menempel kertas sendiri. Kertas memudar, sobek kena hujan, dan dicopot kalau sudah lewat, dan villager berhenti membaca papan lalu membicarakan isinya.

## Suara
21. **Remaster suara blok:** ganti suara bawaan blok dengan suara baru yang lebih realistis dan berlapis, dibuat sendiri, atau dari pustaka suara yang lisensinya membolehkan dipakai dan disertakan di dalam mod yang dijual (lihat aturan lisensi suara di bawah). Jangan mengambil suara dari mod atau resource pack lain. Cakupan: langkah kaki per bahan (batu, kayu, papan, kerikil, pasir, tanah, rumput, salju, daun, logam, wol dan karpet, kaca, air dangkal, lumpur), memasang dan menghancurkan blok, pintu, pintu jebakan, gerbang, peti, tangga, dan blok mekanis. Tiap aksi punya beberapa variasi acak dengan nada dan volume sedikit berbeda supaya tidak terdengar berulang. Langkah ikut berat dan kondisi tubuh (berlari, jongkok, pincang, memakai armor, membawa beban, telanjang kaki), blok basah karena hujan terdengar berbeda, dan semuanya lewat sistem suara raytrace yang sudah ada di prompt lanjutan 1 (gema, peredaman, bocor lewat celah). Blok dari mod lain memakai suara sesuai bahannya lewat JSON. Config: pakai suara remaster atau suara vanilla.
22. **Teriakan minta tolong terdengar sesuai jarak:** teriakan korban yang terluka, terjebak, atau dicengkeram zombie memakai sistem suara raytrace: makin jauh makin pelan, teredam kalau di gua, di balik tembok, atau di bawah reruntuhan, dan bergema di lorong. Penolong (pemain, penjaga, perawat) harus mencari arahnya dari suara, dan villager yang mendengar bereaksi sesuai keberaniannya. Korban yang makin lemah teriakannya makin pelan dan serak, lalu hanya erangan.
23. **Napas dan detak jantung saat sekarat:** saat kondisi pemain parah (kehilangan darah, syok, hampir pingsan), suara dunia perlahan makin jauh dan teredam, sementara napas sendiri dan detak jantung makin jelas, dengan tempo detak mengikuti detak jantung dari sistem fisiologi. Saat pulih, suara dunia kembali pelan-pelan. Bisa dikurangi atau dimatikan di config.

## Penyusupan
24. **Mengendap pelan:** jongkok dan berjalan pelan membuat langkah nyaris tidak terdengar, terutama di karpet, wol, rumput, dan tanah, sedangkan kerikil, daun kering, kayu tua, dan air tetap berbunyi. Jangkauan suara langkah dihitung oleh sistem suara gameplay di server, sehingga penjaga, villager, dan zombie hanya bereaksi kalau benar-benar mendengar. Armor logam, luka yang membuat pincang, dan napas terengah membuat lebih berisik. Animasi mengendap memakai badan yang menekuk penuh.
25. **Pengalih perhatian:** pemain dan mob cerdas bisa melempar batu, botol, atau barang kecil ke arah lain dengan animasi lempar. Bunyi jatuhnya mengikuti bahan permukaan dan sistem suara, dan penjaga, villager, atau zombie yang mendengar menoleh lalu memeriksa sumbernya, memberi waktu untuk lewat, kabur, atau menyerang dari belakang. Penjaga yang sering tertipu jadi lebih curiga.

## Kehidupan desa
26. **Penjual koran desa:** villager pembawa berita berkeliling alun-alun dan jalan desa sambil meneriakkan isi terbaru papan pengumuman (wabah, buronan, jadwal dokter keliling, acara), dengan animasi melambai dan membawa lembaran. Warga berhenti mendengarkan lalu membicarakan beritanya, dan berita bisa dilebih-lebihkan dari mulut ke mulut.
27. **Rapat desa:** saat ada masalah besar (wabah, buronan, serangan, pemilihan dokter atau penjaga), kepala desa memanggil warga ke balai desa. Warga duduk dan berdiri berkerumun dengan animasi, tetua dan warga berbicara bergantian, ada yang setuju atau protes, dan hasilnya dicatat lalu ditempel di papan pengumuman. Pemain bisa datang dan ikut bicara lewat pilihan dialog atau voice chat, dan pendapatnya dipengaruhi reputasinya.
28. **Jam malam:** saat bahaya (wabah, banyak zombie, buronan berbahaya), kepala desa mengumumkan jam malam lewat papan pengumuman, penjual koran, dan lonceng. Setelah jam itu, penjaga patroli menyuruh warga masuk rumah, mengunci pintu, dan memeriksa orang yang masih di luar. Warga yang melanggar ditegur atau diantar pulang, dan pemain yang melanggar menurunkan reputasinya kecuali tenaga medis yang sedang bertugas.

## Medis
29. **Catatan identitas medis:** tiap villager dan pemain punya catatan medis berisi golongan darah, alergi (termasuk alergi sengatan), penyakit lama, obat rutin, cacat, dan prostetik. Dokter dan perawat bisa membacanya dari layar tubuh atau buku riwayat pasien, dan informasi yang belum pernah diperiksa ditampilkan sebagai belum diketahui sampai dites. Catatan ini dipakai untuk transfusi, memilih obat, dan menghindari reaksi alergi.

## Gerak tubuh dan kontrol
30. **Animasi jongkok baru:** ganti pose jongkok vanilla dengan jongkok yang realistis: lutut menekuk dalam, pinggul turun, punggung sedikit condong, kepala tetap tegak, dan tangan mengikuti item yang dipegang. Transisi berdiri ke jongkok dan sebaliknya halus, ada variasi jongkok rendah saat mengendap dan jongkok setengah saat bertarung, dan kondisi tubuh mengubah pose (kaki terluka membuat jongkok miring dan berat di satu sisi, lutut patah tidak bisa jongkok penuh, lelah membuat bangkit lebih lambat). Memakai satu sumber pose untuk FPP dan TPP, IK dua tulang supaya kaki menapak benar di tangga dan slab, dan aturan anti kaku yang sudah ada.
31. **Tiarap (prone):** posisi tiarap dengan tombol sendiri: tubuh rebah tengkurap, merayap pakai siku dan lutut dengan animasi bergantian, sangat lambat, hitbox sependek satu blok sehingga bisa masuk celah setinggi satu blok, lebih sulit dilihat dan didengar, dan bidikan busur lebih stabil. Transisi dari berdiri atau jongkok ke tiarap dan sebaliknya beranimasi (berlutut, menahan dengan tangan, lalu rebah), dan bisa berguling ke samping. Luka di siku, lutut, dada, atau perut membuat merayap sakit, lebih lambat, dan bisa membuka luka, merayap di kerikil atau tanah kotor menaikkan risiko infeksi luka terbuka, dan baju jadi kotor. Orang yang tiarap bisa diinjak, ditarik kakinya, atau digigit zombie yang merangkak. Villager dan mob terlatih juga bisa tiarap untuk berlindung.
32. **Rekap semua tombol:** kumpulkan semua tombol dan kombinasi dari prompt awal sampai lanjutan 5 (medis dan layar tubuh, pengobatan interaktif, mode bertarung, gulat dan dorong, jongkok, tiarap, voice chat, memanggul dan menyeret tubuh, peluit, dan semua yang lain) ke satu daftar di file KEYBINDS.md dan di kategori RealHumanCraft di menu Controls Minecraft. Setiap aksi harus bisa diganti tombolnya, tidak boleh ada tombol yang bentrok dengan vanilla atau sesama fitur mod ini di konteks yang sama, dan aksi yang jarang dipakai digabung ke menu radial supaya tombolnya tidak terlalu banyak. Laporkan daftar lengkapnya ke aku sebelum dikunci, termasuk usulan tombol bawaan dan bentrok yang ditemukan.
33. **HUD petunjuk tombol:** overlay kecil di pinggir layar yang menampilkan tombol yang bisa dipakai sesuai situasi saat itu, supaya pemain tidak bingung. Contoh: saat memegang perban muncul petunjuk tahan klik kanan untuk layar tubuh, saat dicengkeram zombie muncul tombol meronta, saat di tepi tebing muncul tombol meraih tepi, saat melihat korban pingsan muncul tombol periksa, seret, atau panggul, dan saat dalam mode bertarung muncul tangkis, tendang, dan serangan penutup kalau tersedia. Petunjuk memakai tombol yang sudah diatur pemain (bukan tombol bawaan), memudar setelah aksi itu sering dipakai, muncul lagi kalau lama tidak dipakai, tidak menutupi bagian penting layar, dan ikut skala GUI. Config: selalu tampil, hanya untuk aksi baru, atau mati, plus posisi dan ukuran.

## Gerak tubuh tambahan
34. **Lompat dan mendarat realistis:** lompatan punya ancang-ancang singkat (lutut menekuk, lengan ke belakang), badan dan lengan bergerak di udara, dan pendaratan menekuk lutut dengan kuat sesuai tinggi jatuh. Mendarat keras membuat terhuyung atau berguling, lompatan dengan kaki terluka lebih rendah dan sakit, dan lompat sambil berlari lebih jauh dari lompat diam. Satu sumber pose untuk FPP dan TPP.
35. **Memanjat tepi:** pemain dan villager bisa meraih dan menarik badan naik ke tepi setinggi satu sampai dua blok dengan animasi tangan mencengkeram, siku menekuk, kaki mencari pijakan, lalu mengangkat badan. Butuh stamina, lebih lambat saat membawa beban atau memakai armor berat, dan gagal atau tidak bisa kalau lengan patah, tangan terluka, atau anggota hilang. Memakai IK dua tulang supaya tangan tepat di tepi blok.
36. **Duduk di mana saja:** pemain dan villager bisa duduk di tanah, tangga, slab, tepi blok dengan kaki menggantung, batang kayu, atau bangku, dengan pose yang menyesuaikan bentuk tempat duduk. Duduk memulihkan stamina lebih cepat, orang terluka dan lelah memilih duduk lebih sering, dan villager duduk mengobrol, makan, atau melamun sesuai sistem kehidupan yang sudah ada.

## Villager hidup seperti manusia nyata
Tujuan bagian ini adalah villager yang terasa seperti orang sungguhan, dengan acuan rasa dunia yang hidup seperti Red Dead Redemption 2, GTA IV, dan kehidupan nyata. Acuan ini hanya untuk rasa, jangan menyalin kode, aset, atau desain dari game itu. Semua di bawah ini memperluas arsitektur AI hidup di prompt lanjutan 3, bukan sistem baru yang terpisah, dan tetap tanpa unsur agama.
37. **Kebutuhan manusia berlapis:** selain makan, tidur, dan aman, villager punya kebutuhan diterima orang lain, dihargai, punya tujuan, merasa berguna, istirahat dari kerja, hiburan, privasi, dan berkembang. Kebutuhan yang lama tidak terpenuhi mengubah suasana hati dan keputusan (kesepian membuat mencari teman, merasa tidak berguna membuat murung atau ganti pekerjaan).
38. **Kepribadian yang konsisten tapi bisa berubah:** tiap villager punya sifat dasar (ramah atau pendiam, rajin atau malas, berani atau penakut, jujur atau licik, sabar atau pemarah, pelit atau dermawan, rapi atau berantakan, rasa ingin tahu) yang membentuk semua pilihannya. Pengalaman besar (kehilangan keluarga, selamat dari serangan, dibantu orang asing, dikhianati) bisa menggeser sifatnya pelan-pelan.
39. **Ingatan dan cerita hidup:** villager mengingat kejadian penting dalam hidupnya dan orang yang terlibat, menceritakannya ke orang lain, dan ingatan kecil memudar seiring waktu sedangkan ingatan besar bertahan. Tiap villager punya ringkasan riwayat hidup yang bisa dibaca di buku sensus atau saat diajak bicara lama.
40. **Tujuan hidup pribadi:** villager punya cita-cita jangka panjang (punya rumah sendiri, menikah, jadi dokter, menabung untuk toko, pindah ke kota, membangun ulang rumah yang terbakar) dan mengambil langkah kecil menuju tujuan itu setiap hari, bisa berhasil, tertunda, atau menyerah.
41. **Hubungan sosial yang beragam:** teman dekat, sahabat, saingan, musuh, kenalan, tetangga, rekan kerja, guru dan murid, pasangan, mantan, dan keluarga besar, masing-masing dengan nilai kedekatan dan kepercayaan. Hubungan tumbuh dari waktu bersama, bantuan, dan kejadian, dan rusak oleh pertengkaran, pengkhianatan, atau jarak.
42. **Percakapan yang hidup:** villager mengobrol dengan topik yang berasal dari kejadian nyata di dunia (cuaca, panen, wabah, pemain, gosip, berita dari papan pengumuman, harga di pasar), dengan gestur tangan, ekspresi, dan jarak yang sesuai kedekatan. Percakapan bisa jadi tawa, debat, curhat, atau pertengkaran, dan pemain yang lewat bisa mendengar potongannya.
43. **Emosi yang terlihat dan menular:** senang, sedih, marah, takut, malu, bangga, rindu, cemas, dan lega tampil lewat wajah, postur, kecepatan jalan, dan suara. Emosi menular ke orang di sekitar (kepanikan menyebar saat serangan, kegembiraan saat pesta), dan duka bertahan lama setelah kehilangan dengan tahap yang wajar.
44. **Rutinitas yang tidak kaku:** jadwal harian tetap ada tapi bisa dilanggar karena alasan nyata: bangun kesiangan, mampir ke teman, terlambat kerja karena hujan, membolos karena sakit atau malas, lembur saat panen, atau berhenti menonton keributan di jalan.
45. **Kebiasaan kecil:** tiap villager punya kebiasaan unik (bersiul, menggaruk kepala, minum di kedai tiap sore, jalan-jalan sore di tepi sungai, menyapa semua orang, mengomel soal cuaca) yang membuatnya bisa dikenali.
46. **Belajar dan keahlian:** keahlian naik dari praktik, belajar dari orang lain, membaca buku di perpustakaan, dan sekolah desa. Anak belajar dari orang tua dan guru, villager tua mengajar yang muda, dan pengetahuan bisa hilang kalau satu-satunya ahli meninggal tanpa murid.
47. **Ekonomi rumah tangga:** keluarga mengatur uang perak: membeli makanan, menabung, berutang, meminjamkan ke tetangga, membayar pajak, dan memutuskan membeli barang besar. Keluarga miskin dan kaya hidup berbeda, dan kesenjangan bisa memicu iri, bantuan, atau kejahatan.
48. **Konflik dan penyelesaian:** perselisihan soal tanah, utang, hewan yang masuk ladang, gosip, atau cinta bisa diselesaikan dengan bicara, minta maaf, dibawa ke kepala desa, atau berujung perkelahian, dan hasilnya tercatat di ingatan kedua pihak.
49. **Kepedulian dan tolong-menolong:** warga bergotong royong membangun rumah tetangga, menolong yang sakit, membawa makanan ke keluarga yang berduka, menjaga anak tetangga, dan memperbaiki rumah setelah bencana, sesuai kedekatan dan sifat mereka.
50. **Budaya tanpa agama:** tiap desa mengembangkan kebiasaan, lagu, cerita rakyat, permainan anak, pakaian, masakan, cara menyapa, perayaan panen, ulang tahun, pernikahan, dan peringatan kematian sendiri, yang berubah pelan dan bercampur saat warga pindah dan desa bertemu.
51. **Pertumbuhan dan penuaan:** tubuh, wajah, suara, kekuatan, dan cara berjalan berubah dari bayi sampai lansia, dan setiap tahap punya peran: anak bermain dan belajar, remaja mencari jati diri dan pekerjaan, dewasa bekerja dan berkeluarga, lansia menasihati dan menjaga cucu.
52. **Simulasi bertingkat (wajib demi performa):** villager di dekat pemain disimulasikan penuh dengan animasi dan AI lengkap, villager di chunk yang termuat tapi jauh disimulasikan lebih jarang, dan desa di chunk yang tidak termuat disimulasikan secara abstrak di Rust (data kebutuhan, hubungan, pekerjaan, kelahiran, kematian, pembangunan dihitung ringkas per beberapa menit game). Saat chunk dimuat lagi, hasil abstrak diterapkan ke dunia sehingga desa terlihat sudah hidup selama pemain pergi. Semua berjalan di thread terpisah dan mengikuti batas komputasi di prompt lanjutan 3.

## Pengembara dan jaringan desa
53. **Sang pengembara:** profesi villager pengembara yang berjalan keluar desa dengan bekal, tongkat, dan tas, menjelajah ke arah acak atau mengikuti sungai dan jalan lama. Dia membuat catatan dan peta kasar, bisa terluka, sakit, tersesat, diserang zombie atau perampok, beristirahat di kemah, atau tidak kembali. Pengembara juga datang dari luar ke desa pemain membawa kabar.
54. **Menemukan desa lain:** saat pengembara menemukan desa, dia mengunjunginya, berkenalan, lalu pulang membawa kabar dan peta. Mulai saat itu kedua desa saling tahu, dan kepala desa bisa memutuskan menjalin hubungan (dagang, kunjungan, pernikahan antar desa, saling bantu). Kalau pengembara menemukan dua desa atau lebih, semua desa itu masuk ke jaringan yang saling terhubung.
55. **Jalan dibangun bertahap oleh villager, bukan saat loading:** jalan antar desa tidak dihitung atau dibuat saat dunia dimuat. Rute pertama adalah jejak yang benar-benar dilalui pengembara. Setelah kedua desa sepakat, tim konstruksi dari salah satu atau kedua desa berjalan dan membangun jalan sedikit demi sedikit dari ujung masing-masing sampai bertemu, memakai pencarian rute lokal per potongan pendek (beberapa chunk) di background thread Rust, bukan satu pathfinding panjang. Jalan berkembang dari jejak tanah, jalan setapak, jalan kerikil, sampai jalan batu dengan pinggiran, sesuai kas desa dan seberapa sering dilalui, dan melanjutkan sistem jalan antar desa di prompt lanjutan 3.
56. **Peta dari pemain:** pemain bisa membuat peta biasa Minecraft atau peta khusus yang ditandai, lalu menyerahkannya ke kepala desa. Kepala desa mempelajari peta, menandai desa, sumber daya, dan bahaya yang terlihat di peta, dan bisa memerintahkan pengembara memeriksa lokasinya atau langsung menugaskan tim konstruksi membuat jalan ke tempat yang ditandai pemain, sesuai kas dan prioritas desa. Pemain dapat reputasi dan bisa diminta ikut mengawal.
57. **Kehidupan di jalan:** jalan yang sudah jadi dipakai pedagang, karavan, tukang pos, pengembara, pengungsi, dan pasangan yang berkunjung, dengan pos istirahat, sumur, rambu petunjuk arah dengan nama desa, dan kedai pinggir jalan yang muncul di jalan ramai. Jalan yang jarang dipakai pelan-pelan ditumbuhi rumput, dan perampok bisa mencegat di bagian sepi.

## Tim konstruksi, jalan, dan jembatan
58. **Tim konstruksi:** desa yang cukup besar membentuk tim konstruksi berisi mandor, tukang bangunan, tukang kayu, tukang batu, dan pekerja angkut, dengan skin dan perlengkapan sendiri. Mandor membaca rencana, membagi tugas, dan mengawasi, sedangkan pekerja mengangkut bahan, menggali, meratakan tanah, memasang blok, dan beristirahat bergantian.
59. **Proyek bertahap dan terlihat:** setiap proyek (rumah, klinik, gudang, tembok, jalan, jembatan) dimulai dengan menandai lahan pakai pasak dan tali, mengumpulkan bahan di tumpukan, memasang perancah, lalu dibangun blok demi blok dengan animasi memalu, menggergaji, memasang, dan mengangkat. Pembangunan berhenti saat malam, hujan deras, bahan habis, atau ada bahaya, dan dilanjutkan esok harinya.
60. **Bahan dari dunia nyata:** bahan diambil dari penebang kayu, penambang, dan tukang batu desa, dibeli dari pedagang, atau diminta dari pemain lewat pekerjaan sampingan. Bahan diangkut dengan tangan, gerobak, atau kuda, dan kekurangan bahan membuat proyek tertunda.
61. **Jembatan:** saat jalan bertemu sungai, jurang, atau lembah, tim konstruksi membangun jembatan sesuai lebar dan kemampuan desa: jembatan papan sederhana, jembatan tali, jembatan kayu dengan tiang di dasar sungai, sampai jembatan batu melengkung untuk desa besar. Pembangunan beranimasi (memasang tiang, menarik tali, memasang papan sambil diikat tali pengaman), bisa ada pekerja yang jatuh dan terluka memakai sistem tubuh, dan jembatan bisa rusak karena banjir atau usia lalu diperbaiki.
62. **Kecelakaan kerja konstruksi:** pekerja bisa terjatuh dari perancah, tertimpa bahan, terpukul palu, atau tergores gergaji, ditolong rekannya dan dibawa ke klinik, dan proyek melambat saat pekerja kurang. Mandor yang ceroboh atau proyek terburu-buru menaikkan risiko.
63. **Tidak merusak milik pemain:** proyek desa tidak boleh menghancurkan bangunan, ladang, atau blok milik pemain. Kalau rute terhalang, jalan memutar, atau kepala desa meminta izin pemain lewat dialog.

## Desa tumbuh jadi kota
64. **Tingkatan pemukiman:** kemah, dusun, desa, desa besar, kota kecil, sampai kota, melanjutkan sistem desa naik level di prompt lanjutan 3. Tiap tingkat butuh jumlah warga, kas, bangunan, dan jalan tertentu, dan membuka bangunan, profesi, dan aturan baru.
65. **Rencana tata kota:** saat desa tumbuh, kepala desa dan tim konstruksi merencanakan perluasan: jalan utama, alun-alun, pasar, blok rumah, kawasan kerja (bengkel, peternakan, tambang), dan kawasan penting (klinik besar, sekolah, balai kota, penjara, pemadam). Rumah lama bisa direnovasi atau diganti yang lebih besar, dan gaya bangunan ikut tradisi desa dan bioma.
66. **Bangunan kota:** kota membuka rumah sakit, sekolah, perpustakaan besar, pasar tertutup, bank penyimpanan perak, kantor pos, penginapan, bengkel kereta kuda, pelabuhan untuk desa tepi air, menara jam, lampu jalan, saluran air, dan pemakaman yang lebih besar.
67. **Masalah kota:** kota besar punya masalah sendiri: kepadatan, harga rumah naik, kejahatan lebih banyak, penyakit lebih cepat menyebar, sampah dan selokan, kemacetan gerobak di pasar, dan warga yang merasa asing satu sama lain. Kota butuh lebih banyak penjaga, petugas kebersihan, dan dokter.
68. **Desa bisa merosot:** desa yang kena wabah, gagal panen berturut-turut, sering diserang, atau ditinggal warganya bisa turun tingkat, rumah kosong rusak, dan jalan ke desa itu sepi.

## Detail kehidupan sehari-hari
Bagian ini memperdalam kehidupan villager sampai sedetail dan serealistis mungkin. Kalau ada yang sudah ada di prompt sebelumnya, lanjutkan dan perdalam sistem itu, jangan dibuat ulang.
69. **Pagi hari yang berbeda-beda:** bangun dengan animasi meregangkan badan, menguap, duduk sebentar di tepi kasur, cuci muka, merapikan kasur (yang rapi) atau membiarkannya berantakan (yang malas), ganti pakaian kerja, menyiapkan sarapan, membangunkan anak, dan yang kesiangan terburu-buru keluar sambil makan roti.
70. **Memasak dan makan:** juru masak keluarga mengambil bahan dari peti, memotong, menyalakan tungku, memasak dengan animasi, dan bisa gosong kalau ditinggal. Keluarga makan bersama di meja dengan posisi duduk tetap, mengobrol, anak yang rewel menolak sayur, dan sisa makanan disimpan atau diberikan ke hewan. Makanan ikut musim, kekayaan, dan tradisi desa, dan makanan basi bisa bikin sakit perut.
71. **Pekerjaan rumah:** menyapu, mencuci baju di sungai atau tempat mandi umum, menjemur pakaian yang bisa basah lagi kena hujan, menambal baju, membersihkan perabot, membuang sampah, mengisi air, membelah kayu bakar, dan memperbaiki atap bocor. Rumah yang tidak diurus berdebu, kotor, dan menurunkan kesehatan dan suasana hati penghuninya.
72. **Kebersihan diri:** mandi, cuci tangan sebelum makan, menyisir rambut, mencukur, memotong kuku, dan gosok gigi, dengan kebiasaan yang beda tiap orang. Yang jarang menjaga kebersihan bau, dijauhi, dan lebih sering sakit kulit, perut, atau infeksi luka.
73. **Berbelanja di pasar:** villager membawa keranjang dan perak, membandingkan harga di beberapa lapak, menawar, mengobrol dengan pedagang langganan, membeli sesuai kebutuhan dan uangnya, dan pulang membawa barang yang terlihat di tangan atau keranjang. Harga naik turun mengikuti stok, musim, dan kejadian di dunia.
74. **Bekerja dengan detail:** setiap profesi melakukan langkah kerjanya dengan animasi dan alat nyata (petani mencangkul, menanam, menyiram, memanen, mengusir burung; pandai besi memanaskan, menempa, mendinginkan; nelayan memasang umpan, menunggu, menarik; penjahit mengukur, memotong, menjahit), istirahat siang, makan bekal, mengeluh soal kerja, dan hasil kerjanya tersimpan di gudang atau dijual.
75. **Waktu luang dan hobi:** villager punya hobi sendiri (memancing, berkebun bunga, memahat kayu, bermain musik, membaca, bermain kartu atau dadu di kedai, menjahit, mengamati bintang, jalan-jalan sore, merawat hewan peliharaan), yang dilakukan di sore hari, hari libur, atau saat bosan, dan bisa jadi alasan berteman.
76. **Hewan peliharaan:** keluarga bisa memelihara anjing, kucing, atau burung yang punya nama, diberi makan, diajak bermain, tidur di dekat pemiliknya, dan ditangisi kalau mati. Anjing menjaga rumah dan menggonggong ke orang asing atau zombie.
77. **Cuaca mengubah perilaku:** saat hujan villager memakai tudung atau payung daun, berlari kecil, berteduh di bawah atap, dan menunda kerja di luar. Saat panas mereka mencari tempat teduh, minum lebih sering, dan mengipas. Petir membuat anak takut dan hewan gelisah, dan musim kemarau membuat warga khawatir soal panen.
78. **Pacaran dan menikah:** villager dewasa yang cocok saling mendekat pelan-pelan: sering mengobrol, memberi hadiah kecil, berjalan berdua, malu-malu di depan teman, dan bisa ditolak atau putus. Kalau berlanjut, keluarga kedua pihak bertemu, ada lamaran dan pernikahan dengan acara desa sesuai tradisi tanpa unsur agama, lalu pasangan tinggal di rumah sendiri atau bersama keluarga. Pernikahan bisa harmonis, sering bertengkar, atau berpisah, dan semua tetap sopan tanpa konten dewasa.
79. **Keluarga dan anak:** pasangan bisa punya anak lewat sistem kelahiran yang sudah ada (tanpa konten dewasa, cukup pengumuman dan masa hamil dengan perut membesar, ngidam, dan bidan atau dokter yang memeriksa). Orang tua menggendong, menyuapi, menidurkan bayi yang menangis malam hari, mengajari anak berjalan dan bicara, mengantar ke sekolah, menegur, memuji, dan khawatir saat anak sakit atau hilang.
80. **Anak-anak dan sekolah:** anak bermain dengan teman (kejar-kejaran, petak umpet, lompat tali, perang-perangan dengan tongkat), bertengkar lalu baikan, punya rasa ingin tahu yang membuat mereka mendekati hal berbahaya, dan pergi ke sekolah desa di mana guru mengajar membaca, menghitung, dan pengetahuan dasar. Anak yang rajin belajar punya peluang profesi lebih baik.
81. **Remaja:** remaja mulai mandiri, ikut bekerja membantu orang tua atau jadi murid profesi, nongkrong dengan teman sebaya, kadang membangkang, naksir teman, dan memilih jalan hidupnya sendiri.
82. **Merawat orang tua dan lansia:** anak dewasa menjenguk dan merawat orang tuanya yang sudah tua atau sakit, membantu berjalan, menyuapi, dan menemani. Lansia yang hidup sendirian tanpa keluarga dikunjungi tetangga atau perawat, dan yang tidak diperhatikan menjadi kesepian dan cepat lemah.
83. **Kematian, warisan, dan duka:** saat villager meninggal, keluarga berduka dengan tahap yang wajar, menyiapkan pemakaman sesuai tradisi desa tanpa unsur agama, membagi warisan rumah, perak, alat, dan hewan (bisa terjadi sengketa warisan), dan profesi yang ditinggalkan diisi murid atau orang baru. Keluarga mengunjungi makam di hari peringatan.
84. **Kebohongan kecil dan rahasia:** villager bisa berbohong kecil untuk menghindari malu, menyembunyikan utang, kesalahan, atau perasaan, dan rahasia bisa terbongkar lewat gosip atau kejadian, memengaruhi kepercayaan.
85. **Humor dan keakraban:** teman dekat saling bercanda, menggoda, tertawa bersama, dan membuat lelucon tentang kejadian di desa, dengan animasi tertawa, menepuk bahu, dan mendorong pelan. Villager yang humoris lebih disukai.
86. **Sakit di rumah:** villager yang flu atau demam ringan beristirahat di rumah, diselimuti, diberi sup oleh keluarga, dan tidak bekerja. Keluarga memutuskan kapan perlu membawa ke klinik, dan penyakit menular bisa menyebar ke anggota keluarga lain.
87. **Malam hari:** keluarga berkumpul di dekat perapian, bercerita, anak mendengar dongeng, orang dewasa membahas uang dan rencana, lampu dimatikan satu per satu, pintu dikunci, dan sebagian villager tidak bisa tidur karena cemas atau sedih lalu duduk di luar.
88. **Privasi dan sopan santun:** villager mengetuk pintu sebelum masuk rumah orang, tidak suka rumahnya dimasuki tanpa izin, menutup tirai saat ganti pakaian (tanpa konten dewasa), menyapa dengan cara sesuai tradisi, dan tersinggung kalau dihina atau diabaikan.

## Kehidupan lengkap (tambahan)
Tujuannya selengkap mungkin seperti kehidupan manusia sungguhan. Daftar di bawah bukan batas: rancang AI supaya perilaku baru muncul sendiri dari kebutuhan, kepribadian, ingatan, hubungan, uang, kesehatan, cuaca, dan kejadian di dunia, bukan hanya dari skrip per fitur. Kalau ada yang sudah ada di prompt sebelumnya, perdalam sistem itu dan jangan dibuat ulang.

### Rumah dan keluarga
- **Pindah rumah:** keluarga yang bertambah besar, lebih kaya, menikah, atau rumahnya rusak pindah ke rumah lain. Barang diangkut dengan gerobak dan dibantu tetangga, rumah lama dijual, disewakan, atau kosong.
- **Membangun dan memperbesar rumah:** keluarga menabung untuk menambah kamar, dapur, kandang, atau lantai dua, lalu memanggil tukang bangunan.
- **Menyewa dan pemilik rumah:** sebagian warga menyewa rumah dari warga kaya, membayar sewa tiap minggu, bisa telat bayar, diusir, atau dapat keringanan.
- **Pembagian tugas keluarga:** tiap anggota keluarga punya tugas (masak, cari kayu, jaga adik, beri makan ternak), yang malas ditegur, dan tugas berpindah saat ada yang sakit atau pergi.
- **Pertengkaran dan baikan dalam keluarga:** soal uang, anak, pekerjaan, atau mertua, dengan animasi bicara keras, membanting pintu, diam-diaman, lalu minta maaf.
- **Kunjungan keluarga jauh:** saudara dari desa lain datang menginap beberapa hari lewat jalan antar desa, membawa oleh-oleh dan kabar.
- **Pesta ulang tahun:** keluarga merayakan ulang tahun dengan makanan khusus, teman, dan hadiah, dan anak yang lupa dirayakan merasa sedih.

### Masyarakat
- **Arisan dan simpan pinjam:** kelompok warga mengumpulkan perak bergilir tiap minggu, ada yang menunggak, dan ada yang kabur membawa uang.
- **Kerja bakti mingguan:** warga bersama-sama membersihkan selokan, jalan, sungai, dan makam desa, dipimpin kepala desa, dan yang tidak datang digunjingkan.
- **Tetangga ribut soal batas:** batas tanah, pagar, pohon yang menjorok, dan hewan yang masuk ladang jadi bahan cekcok yang bisa dibawa ke kepala desa.
- **Organisasi warga:** kelompok tani, kelompok pemuda, kelompok ibu-ibu, dan regu penjaga sukarela yang mengadakan pertemuan dan kegiatan sendiri.
- **Tokoh masyarakat:** villager yang dihormati (tetua, dokter senior, pahlawan desa, guru) dimintai pendapat dan bisa memengaruhi keputusan desa.
- **Gosip dan reputasi pribadi:** tiap villager punya nama baik di mata warga lain yang naik turun karena perbuatan dan gosip, dan memengaruhi siapa yang mau berteman, berdagang, atau menikah dengannya.
- **Orang baru di desa:** pendatang awalnya dicurigai dan dijauhi, lalu pelan-pelan diterima kalau ramah dan rajin.
- **Kesenjangan dan kecemburuan:** warga miskin iri pada yang kaya, yang kaya bisa sombong atau dermawan, dan ketimpangan besar memicu kejahatan atau protes di rapat desa.

### Pekerjaan dan ekonomi
- **Merantau ke kota:** warga desa kecil yang menganggur atau ingin maju merantau ke kota, sebagian sukses dan mengirim perak ke keluarga, sebagian gagal dan pulang.
- **Membuka usaha:** villager yang menabung cukup bisa membuka toko, warung, bengkel, atau penginapan sendiri, bisa laris, sepi, berutang, atau bangkrut.
- **Pekerja dan majikan:** pemilik usaha mempekerjakan warga lain, menggaji, memecat, atau dimarahi pekerjanya kalau gaji telat.
- **Rantai produksi nyata:** gandum dari petani ke penggilingan ke tukang roti, kayu dari penebang ke tukang kayu ke perabot, bijih dari penambang ke pandai besi ke alat, sehingga kekurangan di satu tahap terasa di tahap berikutnya.
- **Hari pasar:** hari tertentu tiap minggu pasar lebih ramai, pedagang dari desa lain datang, dan ada hiburan jalanan.
- **Harga dan inflasi kecil:** harga barang naik saat gagal panen, wabah, atau perang, dan turun saat panen raya.
- **Utang dan penagih:** warga berutang ke tetangga atau pedagang, penagih datang ke rumah, dan utang yang tak terbayar merusak hubungan atau dibawa ke kepala desa.
- **Pensiun dan tabungan hari tua:** warga yang menabung hidup nyaman saat tua, yang tidak menabung bergantung pada anak atau bantuan desa.

### Kota dan infrastruktur
- **Petugas lampu jalan:** di kota, petugas keliling menyalakan lentera jalan tiap senja dan mematikannya pagi hari.
- **Kereta kuda umum:** kota besar punya kereta yang berjalan bolak-balik antar desa dan kota dengan jadwal, berhenti di pos, dan pemain bisa naik dengan membayar perak.
- **Jalan rusak dan diperbaiki:** jalan yang sering dilewati gerobak dan kuda berlubang dan berlumpur saat hujan, lalu ditambal tim konstruksi.
- **Gerbang kota dan pos pemeriksaan:** penjaga memeriksa orang dan barang yang masuk, terutama saat wabah atau ada buronan, dan bisa memungut bea masuk barang dagangan.
- **Air bersih dan selokan:** sumur, saluran air, dan selokan dibangun dan dirawat, dan desa tanpa air bersih atau dengan selokan mampet lebih sering terkena penyakit perut.
- **Sampah:** rumah menghasilkan sampah yang dibuang ke tempat sampah desa dan diangkut petugas kebersihan, dan desa yang kotor menarik tikus dan penyakit.
- **Penginapan dan pelancong:** pelancong dan pedagang menginap di penginapan, makan di sana, dan membawa kabar dari jauh.

### Kesehatan dan tubuh
- **Bidan desa:** profesi yang mengurus kehamilan, persalinan, perawatan bayi baru lahir, dan imunisasi, dengan skin sendiri (tanpa konten dewasa).
- **Imunisasi anak:** anak yang diimunisasi lebih tahan terhadap wabah tertentu, sebagian orang tua menolak karena takut atau kabar burung, dan desa dengan imunisasi rendah lebih rentan wabah.
- **Gizi dan pertumbuhan:** anak yang kurang makan tumbuh lebih kecil dan lebih sering sakit, dan orang dewasa yang makan tidak seimbang lebih lemah.
- **Kesehatan jiwa sehari-hari:** stres karena kerja, utang, atau kehilangan membuat villager sulit tidur, mudah marah, atau menarik diri, dan bisa membaik dengan istirahat, teman, keluarga, atau mengobrol dengan tetua. Digambarkan dengan wajar dan tidak berlebihan.
- **Usia dan kekuatan:** kekuatan, kecepatan, penglihatan, dan pendengaran turun pelan-pelan seiring usia, dan lansia butuh tongkat atau kacamata.

### Waktu, musim, dan acara
- **Kalender desa:** hari kerja dan hari libur, musim tanam dan panen, hari pasar, dan hari peringatan desa tercatat di papan pengumuman, dan villager berencana mengikuti kalender itu.
- **Acara desa sepanjang tahun:** pesta panen, lomba (lari, tarik tambang, memanah), pasar malam, pertunjukan musisi, dan peringatan hari berdirinya desa, semua tanpa unsur agama.
- **Persiapan musim:** menjelang musim dingin atau kemarau, warga menyimpan makanan, memperbaiki atap, mengumpulkan kayu bakar, dan menimbun air.
- **Bencana dan pemulihan:** banjir, kebakaran, badai, dan gagal panen mengubah kehidupan berminggu-minggu: pengungsian, dapur umum, gotong royong, dan pembangunan ulang.

### Komunikasi dan pengetahuan
- **Surat dan kabar jauh:** warga menulis surat ke keluarga di desa lain lewat tukang pos, menunggu balasan, dan kabar buruk atau baik dari surat mengubah suasana hati.
- **Cerita rakyat dan sejarah lisan:** tetua menceritakan kejadian besar desa (serangan zombie, wabah, pahlawan) ke anak-anak, dan ceritanya berubah sedikit tiap kali diceritakan.
- **Penemuan dan kemajuan:** desa yang punya sekolah, perpustakaan, dan murid yang rajin pelan-pelan menemukan cara kerja yang lebih baik (alat lebih bagus, obat baru, bangunan lebih kuat), dan pengetahuan menyebar ke desa lain lewat pedagang dan perantau.

### Sisi gelap kehidupan (tetap wajar)
- **Kecanduan minuman di kedai:** sebagian villager terlalu sering minum, menghabiskan uang keluarga, dan bertengkar, dan bisa berhenti dengan dukungan keluarga atau tetua. Tidak digambarkan sebagai hal yang keren.
- **Kenakalan remaja dan pencurian kecil:** remaja bisa mencuri buah, merusak pagar, atau berkelahi, lalu ditegur, dihukum ringan, atau dibina.
- **Penipuan di pasar:** pedagang curang mengurangi timbangan atau menjual barang rusak, ketahuan lewat keluhan dan gosip, dan kehilangan pelanggan.
- **Kesepian:** villager yang tidak punya keluarga atau teman makin murung, dan bisa membaik kalau ada yang peduli, termasuk pemain.

### Perilaku kecil yang bikin hidup
- **Bahasa tubuh:** tangan di saku atau di pinggang, bersedekap saat kesal, menunduk saat malu, menunjuk saat menjelaskan, menggaruk kepala saat bingung, mengangguk saat setuju, dan postur tegap atau bungkuk sesuai suasana hati dan umur.
- **Tatapan dan perhatian:** villager menoleh ke suara keras, menatap orang asing atau orang berdarah, melirik pemain yang membawa senjata, memandangi langit saat petir, dan menghindari tatapan orang yang dia takuti.
- **Jarak pribadi dan kerumunan:** villager menjaga jarak sesuai kedekatan, berdesakan di pasar dan acara, mengantre dengan tertib (ada yang menyerobot dan ditegur), dan berjalan di pinggir jalan untuk memberi jalan gerobak.
- **Menyapa dan mengenali:** villager menyapa orang yang dikenal dengan nama, melambai dari jauh, mengabaikan orang yang dibenci, dan mengenali pemain dari reputasi dan perbuatannya.
- **Gerak tidak sempurna:** tersandung kecil, menjatuhkan barang lalu memungutnya, lupa sesuatu lalu kembali ke rumah, salah jalan lalu berbalik, dan berhenti mengikat tali sepatu.
- **Bicara sendiri dan bersenandung:** villager bergumam saat bekerja, bersenandung, menggerutu saat lelah, dan menghitung barang dengan suara pelan.
- **Reaksi terhadap pemain yang aneh:** villager bingung atau protes kalau pemain melompat-lompat di atas meja, masuk lewat jendela, menumpuk blok di depan rumah, atau berdiri terlalu dekat.

### Pakaian dan penampilan
- **Pakaian sehari-hari dan pakaian bagus:** tiap villager punya beberapa pakaian (kerja, rumah, tidur, pesta, duka) yang dipakai sesuai waktu dan acara, disimpan di lemari, dan bisa dibeli, dijahit, atau diwariskan.
- **Mode dan tren:** gaya pakaian dari kota menyebar ke desa lewat perantau dan pedagang, anak muda mengikuti tren, dan orang tua mengomentarinya.
- **Rambut dan wajah:** rambut tumbuh dan dipotong di tukang cukur, kumis dan janggut tumbuh pada yang tidak bercukur, dan gaya rambut ikut tradisi, umur, dan selera.
- **Perhiasan dan barang pribadi:** cincin pernikahan, kalung warisan, jam saku, atau mainan kesayangan yang dijaga, bisa hilang, dicuri, atau dijual saat butuh uang.

### Makanan dan pertanian
- **Pertanian lengkap:** menyiapkan lahan, membajak dengan hewan, menanam sesuai musim, menyiram, memupuk dengan kotoran ternak, mengusir hama dan burung, memanen, menjemur, dan menyimpan hasil di lumbung. Lahan yang terus ditanami tanpa diistirahatkan hasilnya turun.
- **Peternakan:** memberi makan, memerah susu, mengumpulkan telur, menggembala di padang, membersihkan kandang, mengobati hewan sakit, membantu hewan melahirkan, dan menyembelih untuk daging. Hewan bisa kabur, dicuri, atau diserang serigala dan zombie.
- **Mengolah dan mengawetkan makanan:** menggiling gandum, membuat roti, mengasap dan mengasinkan daging dan ikan, membuat keju, selai, dan acar, dan menyimpan makanan di ruang bawah tanah supaya tahan lama.
- **Masakan khas dan resep keluarga:** tiap desa dan keluarga punya masakan dan resep sendiri yang diwariskan, dan masakan desa lain terasa asing sampai terbiasa.
- **Kelaparan dan kelimpahan:** saat gagal panen, keluarga mengurangi porsi, menjual barang, berburu lebih sering, atau minta bantuan desa, sedangkan saat panen raya ada pesta dan harga makanan murah.

### Alam dan lingkungan
- **Penebangan dan penanaman ulang:** penebang kayu yang terus menebang tanpa menanam membuat hutan di sekitar desa gundul, tanah longsor lebih mudah terjadi, dan kepala desa bisa membuat aturan tanam ulang.
- **Ikan dan buruan berkurang:** memancing dan berburu berlebihan membuat ikan dan hewan buruan berkurang sementara, dan pulih kalau dibiarkan.
- **Sungai dan sumur tercemar:** sampah, kotoran ternak, atau mayat di dekat sumber air membuat air kotor dan memicu penyakit sampai dibersihkan.
- **Hewan liar di sekitar desa:** rubah mencuri ayam, serigala mengintai ternak di malam hari, dan burung memakan biji di ladang, sehingga warga memasang pagar, orang-orangan sawah, dan penjaga ternak.

### Pemerintahan dan hukum
- **Pemilihan kepala desa yang hidup:** calon berkampanye dengan mengunjungi rumah warga dan berjanji, warga memilih sesuai hubungan, kepentingan, dan reputasi calon, dan yang kalah bisa menerima atau menyimpan dendam.
- **Aturan desa:** kepala desa dan tetua membuat aturan (jam malam, larangan menebang, pajak, kebersihan, hewan diikat), aturan ditempel di papan pengumuman, dan warga bisa mematuhi, melanggar, atau memprotes.
- **Pajak yang adil atau tidak:** besar pajak memengaruhi kepuasan warga, pajak terlalu tinggi memicu keluhan, penghindaran pajak, atau pindah desa.
- **Pengadilan desa:** sengketa dan kejahatan disidangkan di balai desa oleh kepala desa dan tetua, dengan saksi, pembelaan, dan putusan (denda, ganti rugi, kerja sosial, penjara, diusir), dan putusan yang dianggap tidak adil memicu gunjingan.
- **Hubungan antar desa:** desa bisa bersahabat, bersaing, atau bermusuhan, membuat perjanjian dagang, saling mengirim tamu ke acara, bersaing di lomba antar desa, atau berselisih soal batas wilayah dan sumber air.

### Pendidikan dan perkembangan diri
- **Sekolah bertingkat:** desa punya sekolah dasar sederhana, kota punya sekolah lebih tinggi dan tempat belajar profesi (kedokteran, pertukangan, hukum), dan murid berprestasi bisa dikirim belajar ke kota.
- **Hari pertama kerja dan kelulusan:** anak yang lulus sekolah atau selesai menjadi murid profesi dirayakan keluarga, lalu memulai hari pertama kerja dengan canggung.
- **Gagal dan bangkit:** villager bisa gagal (usaha bangkrut, ditolak lamaran, gagal panen, kalah pemilihan), sedih beberapa waktu, lalu mencoba lagi atau mengubah tujuan hidupnya.
- **Mengajar pemain:** villager ahli bisa mengajari pemain keahlian (memasak, bertani, merawat luka, bertukang) lewat latihan bersama, dan hubungan guru dan murid bertahan.

### Disabilitas dan keberagaman
- **Hidup dengan cacat:** villager yang buta, tuli, lumpuh, kehilangan anggota tubuh, atau berprostetik tetap hidup dan bekerja dengan cara yang disesuaikan, dibantu keluarga, alat, atau hewan, dan diperlakukan beragam oleh warga (ada yang peduli, ada yang meremehkan).
- **Keberagaman fisik dan sifat:** tinggi, berat, warna kulit, bentuk wajah, suara, dan cara berjalan berbeda tiap villager, dan tidak ada stereotip yang mengikat sifat ke penampilan.

### Hiburan dan kebersamaan
- **Pertunjukan jalanan:** pengamen, pendongeng, pesulap, dan rombongan teater keliling datang ke desa, warga berkumpul menonton dan memberi perak.
- **Permainan orang dewasa:** permainan kartu, dadu, catur sederhana, dan adu panco di kedai, dengan taruhan kecil yang bisa memicu pertengkaran.
- **Olahraga dan lomba:** sepak bola sederhana di lapangan, lomba lari, memanah, dan balap kuda saat acara desa.
- **Bercerita di malam hari:** warga berkumpul di api unggun atau perapian bercerita hantu, kisah perjalanan, dan lelucon.

### Peristiwa hidup penting
- **Kelahiran anak pertama, pernikahan anak, kematian orang tua, rumah pertama, dan pensiun** menjadi titik penting yang tercatat di riwayat hidup villager, dirayakan atau diratapi bersama keluarga dan tetangga, dan memengaruhi sifat dan tujuan hidupnya setelah itu.
- **Hari biasa yang tetap bermakna:** sebagian besar hari tidak terjadi apa-apa yang besar, dan itu juga harus terasa hidup: kerja, makan, mengobrol, istirahat, dan kebiasaan kecil yang berulang dengan variasi.

## Donasi dan kepedulian sosial
89. **Kotak donasi desa:** balai desa punya kotak donasi tempat villager dan pemain menyumbang perak, makanan, pakaian, obat, atau bahan bangunan. Isinya tercatat di buku kas desa dan papan pengumuman, dan dipakai sesuai keputusan kepala desa untuk warga miskin, korban bencana, anak yatim, klinik, atau pembangunan.
90. **Penggalangan dana untuk musibah:** saat rumah terbakar, banjir, wabah, atau kepala keluarga meninggal, kepala desa atau tetangga mengumumkan penggalangan dana lewat papan pengumuman, penjual koran, dan rapat desa. Warga menyumbang sesuai kemampuan dan sifatnya (dermawan memberi banyak, pelit sedikit atau tidak sama sekali), tukang bangunan bergotong royong membangun ulang, dan perkembangan dana dan bangunannya terlihat.
91. **Memberi ke yang membutuhkan:** villager dermawan memberi makanan atau perak langsung ke pengemis, warga miskin, pengungsi, atau orang sakit, dengan animasi menyerahkan barang. Penerima berterima kasih, mengingatnya, dan bisa membalas kebaikan di kemudian hari. Ada juga yang memberi diam-diam tanpa ingin diketahui.
92. **Donasi antar desa:** desa yang kaya bisa mengirim bantuan makanan, obat, tenaga medis, atau tim konstruksi ke desa lain yang terkena musibah lewat jalan antar desa, dibawa karavan dengan pengawal, dan hubungan kedua desa membaik.
93. **Pemain sebagai donatur:** pemain bisa menyumbang ke kotak donasi, membayar biaya berobat warga miskin, membiayai pembangunan klinik atau sekolah, atau memberi langsung ke warga. Donasi besar dicatat di buku sejarah desa, papan nama donatur di bangunan yang dibiayai (bisa memilih anonim), dan menaikkan reputasi. Donasi tidak bisa menghapus kejahatan berat, dan warga curiga kalau pemain yang terkenal jahat tiba-tiba banyak menyumbang.
94. **Penyalahgunaan donasi:** kas atau donasi bisa diselewengkan oleh kepala desa atau bendahara yang licik, ketahuan lewat catatan kas yang tidak cocok atau gosip, lalu memicu rapat desa, pencopotan, atau hukuman, sehingga warga jadi lebih hati-hati.

## Skin semua jenis villager
95. **Skin per profesi dan peran:** buat model dan tekstur baru di Blockbench untuk semua jenis villager di RealHumanCraft, memakai kerangka tubuh mod ini, supaya profesi bisa dikenali dari jauh. Minimal: petani, nelayan, penebang kayu, penambang, tukang batu, tukang kayu, tukang bangunan dan mandor, pandai besi, pedagang dan pedagang karavan, pemilik kedai, juru masak, penjahit, pemburu, peternak, penjaga dan penjaga patroli malam, pemanah, tentara, pemadam kebakaran, kepala desa, tetua, guru, pustakawan, tukang pos, penjual koran, musisi, penggali kubur, pengembara, dokter, murid dokter, perawat, apoteker atau petani obat, petugas kebersihan, pengemis atau warga miskin, pencuri dan perampok, anak, remaja, dan lansia.
96. **Aturan skin:** pakaian sesuai pekerjaan dan perlengkapannya terlihat (alat di sabuk, celemek, topi, tas), variasi wajah, rambut, warna kulit, tubuh, dan umur supaya tidak kembar, pakaian berubah sesuai musim dan cuaca (mantel di musim dingin, topi caping atau topi lebar saat panas), pakaian kerja dan pakaian santai di rumah atau saat acara, warna dan pola mengikuti tradisi desa, dan tingkat kekayaan terlihat dari kualitas pakaian. Pakaian bisa kotor, basah, sobek, dan ditambal. Semua luka, perban, gips, prostetik, dan potongan tubuh tetap tampil benar di atas skin baru. Tidak ada simbol agama.

## Data dunia yang sudah lama dimainkan (wajib)
Dunia bisa dimainkan bertahun-tahun waktu nyata dengan ratusan sampai ribuan villager yang lahir dan meninggal. Ukuran save, waktu loading, dan RAM tidak boleh terus membengkak. Ini melanjutkan aturan ukuran save di prompt lanjutan 1 dan penyimpanan desa di prompt lanjutan 3.
- **Data hidup vs arsip:** villager yang masih hidup menyimpan data lengkap (kebutuhan, sifat, hubungan, ingatan, tujuan, uang, kesehatan). Saat meninggal atau pindah keluar jangkauan dunia, datanya diringkas jadi arsip kecil: nama, keluarga, profesi, tanggal lahir dan meninggal, penyebab kematian, dan beberapa peristiwa hidup terpenting. Arsip ini yang dipakai buku sejarah, makam, sensus, dan ingatan keluarganya.
- **Batas ingatan per villager:** jumlah ingatan dibatasi (misalnya 50 sampai 100 per villager, bisa diatur). Ingatan kecil memudar dan dihapus, ingatan mirip digabung jadi satu ("sering dibantu pemain"), dan hanya ingatan besar yang bertahan lama. Hubungan dengan orang yang sudah lama tidak ditemui dan tidak penting dihapus.
- **Riwayat yang dipadatkan bertahap:** catatan desa, kas, pasien, kejahatan, donasi, dan sensus disimpan rinci untuk waktu dekat, lalu diringkas per bulan, per tahun, dan seterusnya. Buku sejarah desa menyimpan peristiwa besar saja dari masa lama.
- **Penyimpanan terpisah dan malas dimuat:** data tiap desa, jalan, dan jaringan antar desa disimpan di file sendiri dalam format biner terkompresi dengan nomor versi skema. Data desa hanya dimuat ke RAM saat desa dekat pemain atau saat simulasi abstrak berjalan, lalu dilepas lagi. Dunia lama tidak membuat loading awal lebih lama, karena loading hanya membaca indeks kecil, bukan semua data.
- **Simulasi abstrak saat lama tidak dikunjungi:** saat pemain kembali ke desa yang lama ditinggal (misalnya bertahun-tahun waktu game), waktu yang lewat tidak disimulasikan per tick. Hitung secara ringkas dalam beberapa langkah besar (kelahiran, kematian, pertumbuhan desa, jalan, harga, kejadian besar) dengan batas waktu proses, berjalan di background, dan desa tampil dengan hasil itu tanpa membuat game berhenti.
- **Jalan dan bangunan desa:** jalan dan bangunan yang sudah selesai jadi blok biasa di dunia dan tidak menyimpan data tambahan. Hanya proyek yang belum selesai yang menyimpan rencana dan progresnya, dan proyek yang terlalu lama terbengkalai dibatalkan.
- **Migrasi data saat mod di-update:** setiap perubahan struktur data punya migrasi otomatis dari versi lama ke baru, dites dengan save dunia lama, dan tidak boleh menghapus villager, desa, atau riwayat. Sebelum migrasi, buat cadangan otomatis data mod.
- **Cadangan dan pemulihan:** data mod punya cadangan berkala yang dirotasi (misalnya simpan 3 cadangan terakhir), tulisan file aman dari crash (tulis ke file sementara lalu ganti), dan kalau satu file desa rusak, hanya desa itu yang dipulihkan dari cadangan atau dibuat ulang, tidak merusak seluruh dunia.
- **Batas dan pemantauan:** batas ukuran per desa dan total yang bisa diatur di config, peringatan di log kalau mendekati batas, dan command admin untuk melihat ukuran data per desa, memadatkan riwayat sekarang, dan membersihkan arsip lama.
- **Multiplayer dan server:** data disimpan di server, klien hanya menerima data villager dan desa di sekitarnya seperlunya, dan server besar tetap stabil dengan banyak desa.
- **Tes jangka panjang:** buat tes otomatis yang mensimulasikan dunia dengan banyak desa selama puluhan tahun waktu game dengan percepatan, lalu laporkan ukuran save, RAM, dan waktu loading di tahun ke-1, ke-10, dan ke-50 ke aku. Semua angka itu harus stabil, tidak naik terus.

## Config villager, desa, dan data
AI villager harus kuat, jadi nilai bawaan dibuat tinggi. Preset perangkat yang sudah ada menurunkan nilai otomatis di perangkat lemah, dan setiap nilai tetap bisa diubah satu-satu lewat file config atau layar config di dalam game. Aturan dunia (AI, desa, data) dipegang server dan admin, sedangkan klien hanya mengatur tampilan dan suara. Nilai di bawah adalah bawaan untuk preset PC kuat, dengan nilai laptop sedang dan laptop rendah di komentar.

```toml
[villager.ai]
jarak_simulasi_penuh = 96         # blok dari pemain (laptop sedang 64, rendah 40)
jarak_simulasi_sedang = 192       # dihitung lebih jarang (128, 80)
interval_keputusan_dekat = 1.0    # detik (1.5, 2.5)
interval_keputusan_sedang = 4     # detik (6, 10)
pilihan_dinilai_per_keputusan = 40 # jumlah pilihan tindakan yang dinilai (30, 20)
kedalaman_rencana = 8             # langkah rencana ke depan (6, 4)
pertimbangan_jangka_panjang = true # tujuan hidup ikut menentukan pilihan harian
jarak_persepsi = 48               # blok, melihat dan mendengar (32, 24)
maks_orang_diperhatikan = 24      # orang di sekitar yang ikut dinilai (16, 10)
simulasi_desa_offline = true
interval_desa_offline = 2         # menit game (5, 10)
thread_ai = "auto"                # atau jumlah thread
batas_waktu_ai_per_tick_ms = 8    # (5, 3)

[villager.ingatan]
maks_per_villager = 500           # (300, 150)
maks_ingatan_jangka_pendek = 100  # (60, 30)
laju_memudar = 1.0                # 2.0 = lebih cepat lupa
gosip_aktif = true
maks_hubungan_per_villager = 250  # (150, 80)

[desa]
pengembara_aktif = true
maks_pengembara_per_desa = 3
bangun_jalan_otomatis = true
bangun_jembatan = true
desa_boleh_jadi_kota = true
maks_tingkat = "kota"
kecepatan_konstruksi = 1.0
maks_proyek_bersamaan_per_desa = 4

[data]
maks_ukuran_per_desa_mb = 60      # (30, 15)
maks_ukuran_dunia_gb = 5          # total data mod per dunia, termasuk cadangan
hari_per_musim = 30               # 4 musim per tahun
padatkan_riwayat_setelah_hari = 365
arsip_peristiwa_per_villager = 50
cadangan_disimpan = 5
checksum_file = true
jurnal_tulis = true
batas_waktu_catch_up_ms = 50      # per tick, untuk desa yang lama ditinggal
```

- **AI lebih kuat bukan hanya nilai lebih besar:** villager menilai lebih banyak pilihan, membuat rencana beberapa langkah ke depan (misalnya menabung dulu, lalu membeli bahan, lalu memanggil tukang), memperhatikan lebih banyak orang di sekitar, mengingat lebih banyak dan lebih lama, dan mempertimbangkan tujuan hidup dalam keputusan harian.
- **Batas waktu per tick:** target rata-rata waktu kerja mod (AI, ragdoll, medis, desa, suara, dan sistem lain di thread utama atau yang ditunggu thread utama) sekitar 8 ms per tick, dan batas keras maksimal 20 ms per tick, termasuk saat ramai (serangan, wabah, kerumunan, banyak ragdoll). Tick Minecraft 50 ms, jadi sisanya untuk vanilla dan mod lain. Kerja di thread latar yang tidak ditunggu tick tidak dihitung, tapi harus dicatat di log pemakaian.
- **Tetap dijaga batasnya:** waktu AI per tick tidak boleh melewati batas, dan kalau mendekati batas, mod menurunkan jarak dan interval sementara secara otomatis (sistem adaptif di prompt lanjutan 3) lalu menaikkannya lagi saat longgar.
- **Benchmark:** ukur waktu AI per tick, RAM, dan frame rate dengan 50, 200, dan 500 villager di tiap preset, termasuk di laptop MSI GF63 milikku, lalu laporkan ke aku sebelum nilai bawaan dikunci.

## Keamanan data (wajib, lebih penting dari ukuran)
- **Ukuran boleh besar:** aku tidak masalah save mod ini membesar asal AI villager kuat dan datanya aman. Jadi utamakan kelengkapan dan keamanan data, bukan menekan ukuran. Batas di config tetap ada supaya bisa diatur, tapi nilai bawaannya longgar.
- **Batas total per dunia 5 GB:** semua data mod dalam satu dunia (data desa, arsip, dan cadangan) maksimal sekitar 5 GB, bisa diatur di config. Saat mencapai 80%, admin diberi peringatan di log dan di layar. Kalau mendekati batas, padatkan dulu cadangan lama dan arsip peristiwa kecil dari desa yang paling lama tidak dikunjungi, dan tetap ikuti aturan tidak ada penghapusan diam-diam di bawah. Ada command admin untuk melihat ukuran data per desa dan total dunia.
- **Batas waktu tetap ketat:** yang tidak boleh membengkak adalah waktu loading dunia, waktu tick, dan RAM, karena itu yang bikin game lag. Data besar tetap disimpan di disk dan hanya dimuat per desa saat perlu.
- **Tulis aman dari crash:** semua penulisan memakai jurnal atau file sementara lalu diganti secara atomik, jadi listrik mati atau game crash di tengah simpan tidak merusak data lama.
- **Checksum per file:** setiap file desa dan arsip punya checksum. Saat dimuat, file yang tidak cocok dianggap rusak, dipulihkan dari cadangan terbaru yang sehat, dan dicatat di log dengan jelas.
- **Validasi saat dimuat:** data yang aneh (ID villager ganda, hubungan ke villager yang tidak ada, nilai di luar batas) diperbaiki dengan aman dan dicatat, bukan bikin crash atau dihapus diam-diam.
- **Tidak ada penghapusan diam-diam:** villager, keluarga, ingatan besar, cacat, utang, dan riwayat penting tidak boleh hilang karena batas ukuran. Kalau mendekati batas, yang dipadatkan hanya hal kecil, dan pemain atau admin diberi peringatan.
- **Cadangan:** 5 cadangan terakhir dirotasi, plus cadangan otomatis sebelum update mod dan sebelum migrasi. Ada command admin untuk memulihkan satu desa dari cadangan tertentu.
- **Tes kerusakan:** buat tes otomatis yang sengaja mematikan proses saat menyimpan dan merusak sebagian file, lalu pastikan dunia tetap bisa dimuat dan data pulih tanpa kehilangan villager.
- **Keamanan dari luar:** data mod di server tidak bisa diubah klien. Klien hanya menerima data yang dia perlukan untuk tampilan, dan semua perubahan data villager diputuskan server.

## Optimasi AI villager (wajib)
Nilai config yang tinggi hanya boleh dipakai kalau AI-nya benar-benar teroptimasi. Melanjutkan batas komputasi di prompt lanjutan 3, terapkan semua ini:
- **Data berorientasi cache:** data villager disimpan dalam bentuk array per komponen (structure of arrays) atau ECS di Rust, bukan objek yang tersebar, supaya perhitungan ratusan villager sekaligus cepat dan bisa memakai SIMD.
- **Tanpa alokasi di jalur panas:** tidak ada alokasi memori baru di loop AI per tick. Pakai buffer yang dipakai ulang, arena, dan ID angka, bukan string.
- **Jadwal bergilir (time slicing):** villager tidak berpikir di tick yang sama. Keputusan dibagi rata ke beberapa tick, dan yang tidak sempat dihitung di tick ini dilanjutkan di tick berikutnya tanpa melewati batas waktu.
- **Berbasis kejadian:** villager yang sedang menjalankan rencana panjang (tidur, kerja, makan) tidak dinilai ulang tiap interval, kecuali ada kejadian yang relevan (suara keras, diserang, dipanggil, kebutuhan kritis). Kejadian dikirim lewat antrean, bukan dicek terus-menerus.
- **Pencarian ruang cepat:** pakai spatial hash atau grid per chunk untuk mencari orang, blok, dan bahaya di sekitar, bukan mengecek semua entity.
- **Skor yang di-cache:** bagian skor yang jarang berubah (sifat, jadwal, hubungan) dihitung ulang hanya saat berubah, dan hanya bagian yang cepat berubah (kebutuhan, bahaya) dihitung tiap keputusan.
- **Pathfinding bertingkat:** jalur jauh dicari di tingkat kasar (antar region, jalan desa, jalan antar desa) lalu diperhalus per potongan pendek di dekat villager, hasil jalur yang sering dipakai disimpan di cache, dan pencarian berjalan di background thread.
- **Ingatan dan gosip ringkas:** ingatan memakai struktur angka kecil, pencarian ingatan memakai indeks per orang dan per jenis kejadian, dan gosip dibatasi jumlah per percakapan.
- **Batch ke Java sekali per tick:** hasil AI (posisi tujuan, animasi, ucapan) dikirim ke sisi Java dalam satu batch per tick lewat jembatan Java-Rust yang sudah ada, bukan satu panggilan per villager.
- **Animasi hanya yang terlihat:** perhitungan pose dan animasi detail hanya untuk villager yang terlihat kamera dan dekat, yang jauh memakai animasi lebih sederhana.
- **Profiling wajib:** sediakan overlay debug dan integrasi profiler (misalnya Tracy) yang menampilkan waktu AI per sistem (keputusan, pathfinding, persepsi, ingatan, simulasi desa) per tick. Setiap fitur baru di bagian villager harus dibandingkan sebelum dan sesudah, dan yang membuat waktu per tick melewati batas harus dioptimasi dulu sebelum lanjut.

## Kalender dunia (wajib)
Ini memperluas kalender desa yang sudah ada di file ini, bukan sistem terpisah.
- **Tanggal dunia:** dunia punya tanggal, bulan, dan tahun yang berjalan dari hari Minecraft. Bawaannya 1 tahun = 4 musim × 30 hari Minecraft = 120 hari (sekitar 40 jam main), bisa diatur di config. Musim, cuaca, tanam, dan panen ikut kalender ini.
- **Kalender yang bisa dilihat:** item kalender dan blok kalender dinding yang bisa dibuka (tampil per bulan), plus kalender besar di balai desa. Isinya musim, hari pasar, hari libur, hari peringatan desa, panen, ulang tahun warga yang dikenal pemain, jadwal kontrol dokter, dan acara desa. Pemain bisa menandai tanggal sendiri.
- **Umur dan ulang tahun:** umur villager dihitung dari tanggal lahir di kalender, jadi pertumbuhan anak, tua, dan ulang tahun konsisten. Peristiwa di ingatan dan buku sejarah dicatat dengan tanggal.
- **Villager memakai kalender:** villager merencanakan kegiatan dari kalender (siap-siap hari pasar, menabung sebelum musim dingin, berangkat ke desa lain untuk acara), dan bisa lupa tanggal penting kalau sifatnya pelupa.
- **Animasi:** membuka dan membalik kalender, menandai tanggal, villager berhenti membaca kalender balai desa dan menunjuk tanggal sambil mengobrol.

## Desa bisa melupakan (wajib)
- **Lupa itu wajar:** ingatan villager yang tidak penting (sapaan biasa, belanja rutin, obrolan kecil) memudar dan benar-benar dihapus saat nilai pentingnya habis, dan ingatan mirip digabung, sesuai batas ingatan yang sudah ada.
- **Ingatan bersama desa juga memudar:** gosip dan kejadian kecil di desa (pertengkaran kecil, barang hilang yang sudah ketemu) lama-lama tidak diomongkan lagi dan dihapus dari data desa. Kejadian besar masuk buku sejarah dan bertahan, tapi rinciannya makin samar dari generasi ke generasi.
- **Yang dihapus dan yang tidak:** penghapusan ini memang bagian dari simulasi, jadi berbeda dengan aturan tidak ada penghapusan diam-diam. Yang tidak boleh hilang tetap: villager, keluarga, cacat, utang, catatan medis penting, dan peristiwa besar. Pemain yang dikenal baik atau buruk juga tidak dilupakan cepat.
- **Dampak ke ukuran:** karena hal kecil dibuang, data desa tumbuh pelan, dan batas 60 MB per desa biasanya baru dekat setelah sekitar 100 tahun game. Ukur angka pastinya saat benchmark.

## Paksa GPU per sistem dan log pemakaian lengkap (wajib)
Ini memperluas pilihan otomatis / paksa iGPU / paksa dGPU / paksa CPU di prompt awal, pilihan CUDA di lanjutan 1, dan layar debug GPU di lanjutan 1. Kerjakan bagian ini sebelum bagian kehidupan yang lebih berat supaya semuanya bisa di-debug.

### Config paksa per sistem
Selain pilihan global, tiap sistem bisa dipaksa ke perangkat tertentu:

```toml
[komputasi]
mode_global = "otomatis"        # otomatis / paksa_dgpu / paksa_igpu / paksa_cpu
cuda = "otomatis"               # otomatis / paksa / mati

[komputasi.per_sistem]          # otomatis / dgpu / igpu / cpu
raytrace_suara = "dgpu"
voice_chat_akustik = "dgpu"
ragdoll_batch = "dgpu"
aliran_darah = "dgpu"
partikel = "igpu"
persepsi_villager = "igpu"
simulasi_desa_jauh = "igpu"
pathfinding_batch = "otomatis"
ai_keputusan = "cpu"

[komputasi.paksa]
tolak_jatuh_ke_cpu = false      # true = kalau GPU yang dipaksa gagal, tampilkan error, jangan diam-diam pindah ke CPU
```

- Nilai sistem menang atas mode global. Nilai "otomatis" memakai penjadwal dan benchmark yang sudah ada.
- Kalau perangkat yang dipaksa tidak ada atau gagal, kerjaan pindah ke jalur cadangan dan itu dicatat di log sebagai peringatan, kecuali tolak_jatuh_ke_cpu menyala.
- Semua pilihan ini juga ada di layar config dalam game, dan bisa diganti tanpa restart kalau aman.

### Log pemakaian lengkap
- **File log khusus:** tulis ke logs/realhumancraft-perf.log (terpisah dari log Minecraft), dirotasi per sesi dan dibatasi ukurannya, dengan level ringkas, detail, dan sangat detail di config.
- **Isi per interval (bawaan tiap 5 detik):** pemakaian CPU total dan per thread pool mod, pemakaian iGPU dan dGPU (persen beban, VRAM terpakai dan batasnya, suhu dan clock kalau driver memberi), RAM mod, dan waktu tick mod.
- **Pembagian kerja per perangkat:** daftar kerjaan yang sedang jalan di CPU, iGPU, dan dGPU, misalnya "dGPU: raytrace_suara (CUDA) 2,1 ms, ragdoll_batch 1,4 ms; iGPU: partikel 0,8 ms, persepsi_villager 0,6 ms; CPU: ai_keputusan 3,2 ms". Tiap kerjaan mencatat backend (CUDA, wgpu, CPU), waktu rata-rata dan terburuk, ukuran batch, dan antrean.
- **Alasan penjadwal:** catat kenapa sebuah kerjaan dipindah (dipaksa config, perangkat sibuk, hasil benchmark, GPU gagal), lengkap dengan waktu kejadiannya.
- **Saat bermasalah:** lonjakan waktu tick, VRAM hampir penuh, GPU timeout, driver error, dan jatuh ke CPU dicatat dengan level peringatan atau error dan potongan keadaan saat itu.
- **Info perangkat di awal sesi:** nama CPU, iGPU, dGPU, versi driver, versi CUDA, backend wgpu yang dipakai, dan isi config komputasi yang aktif.
- **Overlay dan command:** layar debug dalam game menampilkan ringkasan yang sama secara langsung, dan ada command untuk menyalakan log detail, mengekspor log ke file, dan menampilkan pembagian kerja saat ini.
- **Ringan:** logging tidak boleh membuat lag. Penulisan ke file dilakukan di thread terpisah, dan level ringkas jadi bawaan.

## Transportasi, laut, kerajinan, dan konflik antar desa
- **Gerobak dan kereta bisa rusak:** roda patah di jalan berlubang, as roda aus, kuda capek atau terkilir, dan muatan bisa jatuh lalu dipungut orang lewat. Tukang roda memperbaiki dengan bayaran.
- **Perahu dan tukang perahu:** villager menyeberangkan orang dan barang di sungai dengan bayaran perak. Perahu bisa bocor atau terbalik, dan orang yang tidak bisa berenang bisa tenggelam (pakai sistem napas dan paru yang sudah ada).
- **Kandang kuda umum:** desa besar menyewakan kuda yang dirawat penjaga kandang. Kuda punya kondisi tubuh sendiri (lelah, luka kaki, sakit), dan kuda yang sering dipukul jadi takut dan mudah menendang.
- **Nelayan melaut:** berangkat subuh, menebar jaring atau memancing, pulang membawa ikan. Badai bisa membuat nelayan hilang di laut, dan keluarga menunggu di pantai.
- **Kapal dagang:** kota pantai mengirim barang lewat laut ke kota lain, bisa terlambat, dirampok, atau tenggelam, dan harga di pasar ikut berubah.
- **Pandai besi lengkap:** menempa, mencelup, mengasah, dan memperbaiki alat dengan langkah nyata. Pandai besi bisa kena luka bakar, serpihan logam di mata, dan sakit punggung seiring umur.
- **Tukang kayu dan penenun:** membuat mebel, pintu, perahu, kain, dan pakaian langkah demi langkah. Hasil bagus atau jelek tergantung keahlian yang naik dengan latihan, dan murid belajar dari ahlinya.
- **Rebutan wilayah:** dua desa bisa berselisih soal ladang, hutan, atau sumber air. Penyelesaiannya bisa lewat perundingan kepala desa, denda, pernikahan antar keluarga, atau bentrok kecil yang melukai warga.
- **Milisi desa:** warga muda dilatih menjaga desa dengan alat seadanya. Yang terluka dirawat lewat sistem medis biasa, dan yang tewas dimakamkan dan dikenang.
- **Surat dan kabar dari rantau:** keluarga menunggu surat dari anak yang merantau lewat kurir atau karavan. Surat bisa terlambat atau hilang, dan isinya (kabar baik, minta uang, kabar sakit) mengubah emosi keluarga.

## Kendaraan, kuda, dan perajinnya (wajib)
Acuan rasa: kehidupan transportasi di RDR2, yaitu orang-orang yang membuat, menjual, merawat, dan memakai kendaraan. Kudanya sendiri tidak dibuat ulang (lihat bagian kuda di bawah). Ini memperluas transportasi yang sudah ada di prompt lanjutan 3, lanjutan 5, dan bagian di atas (kereta kuda villager, ambulans kereta kuda, kereta kuda umum, kandang kuda umum, gerobak rusak, perahu), jangan buat sistem kedua. Semua kendaraan dibuat oleh perajin villager, bukan muncul begitu saja, dan semua pakai fisika, ragdoll penumpang, dan animasi FPP dan TPP.

### Jenis kendaraan
- **Gerobak dorong tangan:** satu roda, untuk bahan bangunan, panen, dan sampah. Didorong dengan dua tangan, berat muatan memperlambat langkah, dan bisa terguling di jalan miring.
- **Gerobak tarik dua roda:** ditarik orang, keledai, atau kuda, untuk petani dan pedagang kecil.
- **Gerobak sapi atau kerbau:** lambat tapi kuat, untuk muatan berat seperti kayu gelondongan dan batu.
- **Kereta barang empat roda:** ditarik satu atau dua kuda, muatan besar, dipakai pedagang dan karavan.
- **Kereta penumpang:** beratap, untuk kereta kuda umum antar desa dan kota.
- **Kereta mewah:** dipesan villager kaya atau kepala kota, lebih nyaman dan mahal, dan jadi sasaran perampok.
- **Kuda tunggang dan keledai beban:** memakai kuda dan keledai bawaan Minecraft, dipakai villager untuk ditunggangi dan membawa barang.
- **Perahu:** rakit, perahu dayung, dan perahu layar kecil, dibuat tukang perahu.

### Perajin dan rantai pembuatan
- **Tukang kayu:** membuat badan gerobak dan kereta, rakit, dan perahu, langkah demi langkah di bengkelnya (memotong, menyerut, merakit), dan menjual hasilnya.
- **Tukang roda:** membuat dan memperbaiki roda kayu dan as roda. Roda buatan tukang yang ahli lebih awet.
- **Pandai besi:** membuat lingkar besi roda, paku, engsel, rantai, dan tapal kuda, lalu memasang tapal kuda di bengkelnya.
- **Pembuat pelana dan tali kekang:** membuat pelana, tali kekang, tas pelana, dan tali penarik kereta dari kulit yang disiapkan penyamak kulit.
- **Peternak dan pedagang kuda:** membiakkan, menjinakkan, dan menjual kuda dan keledai bawaan Minecraft, dengan harga sesuai statistik bawaan kuda itu (kecepatan, lompatan, nyawa).
- **Bahan nyata:** kayu dari penebang, besi dari penambang dan pandai besi, kulit dari peternak dan penyamak. Kalau bahannya langka, harga naik dan pesanan lebih lama.

### Membeli, memesan, dan merawat
- **Beli jadi atau pesan khusus:** pemain dan villager bisa membeli kendaraan yang sudah jadi di bengkel, atau memesan dengan pilihan ukuran, kayu, dan warna. Perajin menyebut harga dan lama pengerjaan dalam hari kalender, dan pemesan bisa menengok pengerjaannya.
- **Villager juga membeli:** villager memesan gerobak atau kuda kalau kebutuhan dan tabungannya cukup (petani yang panennya makin banyak, pedagang yang mau ke kota lain), lewat utility AI dan rencana hidupnya.
- **Perawatan:** roda, as, dan tali aus seiring jarak dan beban, perlu dilumasi dan diganti suku cadangnya. Kendaraan yang dibiarkan kena hujan lapuk.
- **Tempat menyimpan:** gerobak disimpan di gudang atau bengkel, kuda di kandang pribadi atau kandang umum dengan biaya sewa.
- **Pencurian:** kuda dan gerobak yang ditinggal di jalan bisa dicuri, ditandai pemiliknya dengan cap, dan bisa dilacak lewat saksi.

### Fisika kendaraan
- **Badan fisik sungguhan:** tiap kendaraan punya massa, pusat berat, jarak roda, dan suspensi sederhana yang dihitung di Rust. Muatan berat atau ditumpuk tinggi menaikkan pusat berat, jadi lebih gampang terguling saat belok tajam atau di jalan miring.
- **Jalan dan permukaan:** kecepatan dan guncangan ikut permukaan: jalan batu mulus, jalan tanah biasa, lumpur dan pasir pelan dan bisa membuat roda terjebak, rumput tinggi dan semak memperlambat, dan blok tinggi atau lubang bisa mematahkan roda atau menghentikan kereta mendadak.
- **Belok dan rem:** kereta empat roda punya radius belok yang lebar dan perlu mundur untuk putar balik di jalan sempit. Rem kayu menahan di turunan, dan tanpa rem kereta berat bisa mendorong kudanya dan kehilangan kendali.
- **Kecelakaan:** tabrakan, roda patah, as roda lepas, atau kuda jatuh membuat kereta miring, terguling, atau terseret, penumpang dan kusir terlempar dengan ragdoll, muatan berhamburan memakai fisika, dan kuda bisa terluka atau terjerat tali. Orang di jalan bisa tertabrak sesuai kecepatan dan berat kereta.
- **Muatan:** barang dimuat dari peti atau dengan tangan, punya berat dan ukuran, bisa diikat dengan tali supaya tidak jatuh, dan yang tidak diikat bisa jatuh saat guncangan. Kendaraan yang terlalu berat membuat kuda cepat capek, roda cepat aus, dan tidak bisa naik tanjakan curam.

### Mengendarai
- **Kecepatan bertingkat:** jalan, sedang, dan berpacu memakai gerak kuda bawaan dengan guncangan penunggang dan kereta yang ikut kecepatan. Berpacu lama menghabiskan stamina kuda (lihat bagian kuda).
- **Kendali kusir:** tali kekang untuk mempercepat, memperlambat, belok, dan berhenti, plus perintah suara. Kusir yang ahli membuat kereta lebih halus dan jarang celaka.
- **Ikut kuda dan jalan:** kuda bisa diarahkan mengikuti jalan sendiri ke tujuan yang dipilih di peta atau papan arah, sementara pemain melihat sekitar.
- **Kamera FPP dan TPP:** FPP menampilkan tangan memegang tali kekang dan kepala kuda di depan, TPP menampilkan seluruh kereta, dan guncangan kamera ikut jalan tapi bisa dikurangi di config.

### Kuda: bawaan Minecraft dengan penyesuaian
- **Tetap vanilla:** model, animasi dasar, menjinakkan, beternak, warna, dan statistik kuda, keledai, dan bagal memakai sistem bawaan Minecraft. Jangan buat sistem kuda baru atau ras baru.
- **Penyesuaian biar terasa nyata:** stamina saat berpacu yang pulih dengan istirahat, makan, dan minum, kuda kaget dan berdiri dengan dua kaki saat dekat zombie, ledakan, api, atau bau darah (penunggang bisa terlempar pakai jatuh dari kuda yang sudah ada), luka kaki dan pincang dari sistem tubuh kuda sederhana di prompt lanjutan 3, tapal kuda yang dipasang pandai besi dan aus, dan kuda yang mati tidak hidup lagi.
- **Dipakai di kehidupan:** kuda menarik gerobak dan kereta buatan perajin, ditunggangi villager kurir, dokter keliling, dan penjaga, dan dirawat penjaga kandang.
- **Animasi:** memasang kuda ke kereta, memberi makan, menepuk leher, dan pandai besi memasang tapal kuda.

### Numpang
- **Menumpang villager:** pemain bisa minta tumpangan ke villager yang sedang membawa gerobak atau kereta ke arah yang sama. Mau atau tidaknya tergantung hubungan, reputasi, dan muatan: yang kenal baik memberi gratis, yang lain minta bayaran perak, dan yang curiga menolak. Pemain duduk di bak atau kursi samping kusir dan bisa turun kapan saja.
- **Villager juga numpang:** villager yang mau ke pasar, klinik, atau desa lain bisa menumpang ke tetangga atau ke kereta pemain, dan pemain bisa mengizinkan atau menolak. Korban luka bisa diangkut menumpang ke klinik.
- **Ngobrol di jalan:** penumpang dan kusir mengobrol selama perjalanan, dan obrolan itu masuk ke ingatan, hubungan, dan gosip.
- **Animasi:** melambai minta berhenti, naik ke bak, duduk terguncang, berpegangan saat jalan jelek, dan melompat turun.

### Ekonomi kendaraan
- **Harga nyata:** harga dihitung dari bahan, keahlian perajin, ukuran, dan permintaan desa. Kereta mewah jauh lebih mahal dari gerobak dorong dan harga kuda ikut statistik bawaannya.
- **Jual kembali:** kendaraan dan kuda bisa dijual kembali ke perajin atau pedagang dengan harga sesuai kondisinya.
- **Pekerjaan dari kendaraan:** pemain bisa jadi kusir angkutan, mengantar barang untuk pedagang, atau menyewakan gerobak, dan villager juga bisa memilih pekerjaan ini.
- **Kepemilikan:** tiap kendaraan dan kuda tercatat pemiliknya di data desa, bisa diwariskan, dan dipakai orang lain hanya dengan izin, kecuali dicuri.

### Data, config, dan tes
- **Data:** kendaraan dan kuda (posisi, kondisi, muatan, pemilik) disimpan di data desa atau data pemain dengan aturan keamanan data di file ini.
- **Hemat proses:** kendaraan jauh dari pemain disimulasikan ringkas di jalurnya tanpa fisika penuh, dan fisika penuh baru dipakai saat pemain dekat, sama seperti simulasi villager bertingkat.
- **Config:** bisa mengatur guncangan kamera, peluang terguling, kecepatan aus roda dan tali, kekuatan rasa takut kuda, dan jumlah kendaraan villager per desa.
- **Multiplayer:** fisika kendaraan dihitung server, klien hanya menampilkan, dan penumpang lain di kereta ikut terguncang dengan posisi yang sama di semua klien.
- **Tes:** kereta penuh muatan di turunan, belok tajam, jalan berlumpur, tabrakan dua kereta, kuda kaget zombie saat menarik kereta, dan 50 kendaraan villager aktif sekaligus tanpa melewati batas waktu per tick.

## Voice chat buatan sendiri dengan akustik nyata (wajib)
Ini memperkuat bagian suara dan voice chat di prompt lanjutan 1, jangan buat sistem suara kedua.
- **Tanpa dependensi voice chat lain:** voice chat dibuat sendiri di mod ini (Rust untuk audio dan Opus, jaringan lewat mod), bukan memakai Simple Voice Chat atau mod voice lain. Ini mengganti opsi "pakai Simple Voice Chat kalau terpasang" di prompt lanjutan 1. Simple Voice Chat cuma acuan fitur, jangan salin kodenya. Kalau pemain memasang Simple Voice Chat juga, mod tidak boleh crash, cukup tampilkan peringatan bahwa dua voice chat aktif.
- **Urutan wajib:** selesaikan dan tes dulu modul fisika suara (package audio di prompt lanjutan 1: raytrace, pantulan, gema, peredaman, penyerapan) sampai stabil, baru voice chat dibangun di atasnya. Voice chat tidak boleh punya jalur efek suara sendiri.
- **Fitur dasar setara Simple Voice Chat:** tekan untuk bicara atau aktif suara dengan ambang yang bisa diatur, jangkauan bicara normal, bisik, dan teriak, mute diri dan mute pemain lain, volume per pemain, grup bicara, pilihan mikrofon dan speaker, tes mikrofon, peredam bising dan pengatur volume otomatis, dan ikon bicara di atas kepala.
- **Suara pemain ikut fisika suara:** setiap suara dari voice chat diproses mesin akustik yang sama dengan suara game sebelum diputar: makin jauh makin pelan, pantulan dan gema dihitung dari ukuran dan bahan ruangan (gua dan aula batu bergema panjang, ruangan kayu kecil hangat dan pendek, padang terbuka hampir tanpa gema), peredaman saat terhalang tembok, pintu, atau air sesuai bahan dan tebalnya, suara bocor lewat celah dan pintu terbuka, dan bahan lembut (wol, karpet, tanaman, salju) menyerap suara.
- **Arah dan jarak terasa:** suara datang dari arah sumbernya (kiri, kanan, belakang, atas, bawah), sedikit terlambat dan berubah warnanya kalau jauh, dan terdengar dari ruangan sebelah lewat dinding dengan suara berat yang teredam.
- **Kondisi tubuh ikut:** suara pemain yang terluka, sesak, batuk, atau tercekik ikut efek kondisi tubuh dari prompt lanjutan 1, dan pendengar yang telinganya berdenging atau gendang telinganya rusak mendengar suara teredam di sisi itu.
- **Didengar dunia:** suara keras dari mikrofon terdengar zombie dan villager di dekatnya lewat persepsi suara yang sudah ada (bisa dimatikan di config). Villager bisa menoleh, kaget mendengar teriakan, atau datang menolong.
- **Hemat dan cepat:** raytrace voice chat memakai penjadwal GPU dan cache ruangan yang sama dengan suara game, hasilnya diperbarui beberapa kali per detik, bukan per paket suara, dan latensi tambahan dari efek akustik dijaga di bawah 20 ms.
- **Mikrofon tetap aman:** mikrofon hanya aktif kalau pemain menyalakannya sendiri, dan semua aturan privasi mikrofon di prompt lanjutan 1 tetap berlaku.
- **Config dan tes:** kekuatan gema, peredaman, dan penyerapan bisa diatur, ada mode ringan untuk laptop, dan tes wajib di gua, rumah kayu, aula batu, di balik tembok, di bawah air, dan dua pemain di ruangan berbeda, plus latensi di server dengan 10 pemain bicara.

## Dialog teks dan antarmuka paket suara bicara (wajib)
Ini memperluas bagian Dialog di prompt lanjutan 3 (jawaban dari templat sesuai sifat, emosi, hubungan, ingatan, dan kejadian), jangan buat sistem kedua.

### Dialog di mod utama
- **Sumber teks:** ribuan potongan kalimat ditulis di file bahasa (id_id.json dan en_us.json, bisa ditambah bahasa lain), dikelompokkan per topik (sapaan, cuaca, panen, gosip, minta tolong, sakit, duka, marah, dagang, kerja).
- **Diisi dari data:** slot di kalimat diisi dari data villager, misalnya nama, kejadian dari ingatan, harga di pasar, atau kondisi tubuh lawan bicara.
- **Dipilih utility AI:** templat dipilih dari sifat, emosi, hubungan, dan kejadian terbaru, dengan variasi acak supaya tidak berulang. Gaya bahasa ikut sifat: yang kasar pendek dan ketus, yang ramah panjang dan hangat, anak kecil polos.
- **Gelembung teks mengambang:** muncul di atas kepala dengan animasi halus, hilang sendiri, mengecil kalau jauh, dan tidak terlihat kalau terhalang tembok. Jarak terlihatnya ikut jangkauan suara (bisik, normal, teriak).
- **Kotak dialog:** saat pemain mengobrol langsung, muncul kotak di bawah layar dengan pilihan jawaban, dan villager tetap bergerak dan bereaksi selama mengobrol.
- **Gumam:** suara pendek tanpa kata (hmm, heh, tertawa, menggerutu, kaget) sesuai umur, jenis kelamin, dan emosi, lewat fisika suara mod. Ini satu-satunya suara bicara di mod utama.
- **Riwayat obrolan:** obrolan dengan pemain bisa dibuka lagi di menu.

### Tubuh saat bicara (mod utama)
- **Gerak mulut:** mulut bergerak saat gelembung teks muncul atau gumam berbunyi. Tanpa paket suara, bukaan mulut mengikuti suku kata teks (perkiraan dari huruf vokal dan panjang kata) dengan kecepatan sesuai sifat dan emosi (orang marah cepat, orang sedih pelan). Dengan paket suara, mulut mengikuti data waktu dan kerasnya audio dari paket. Mulut berhenti saat jeda dan saat tanda baca.
- **Ekspresi wajah:** alis, mata, dan mulut ikut emosi saat bicara dan mendengarkan: senyum, cemberut, alis naik saat kaget atau bertanya, mata menyipit saat curiga, mata berkaca-kaca saat sedih, dan menahan sakit kalau tubuhnya luka. Ekspresi berganti halus, tidak loncat, dan wajah yang terluka atau cacat tetap memakai ekspresi dengan batas geraknya.
- **Kontak mata:** pembicara dan pendengar saling menatap dengan sesekali memalingkan pandangan, orang pemalu atau bersalah lebih sering menunduk, dan orang marah menatap tajam.
- **Gestur sesuai isi dan emosi:** tiap jenis kalimat punya pilihan gestur: menunjuk arah saat menjelaskan tempat, mengangkat bahu saat tidak tahu, menggeleng dan mengangguk, mengayunkan tangan saat marah, menepuk bahu atau memeluk teman saat menghibur, menghitung dengan jari saat menyebut harga, menutup mulut saat tertawa atau berbisik. Gestur dipilih acak dari daftar yang cocok supaya tidak berulang, ikut sifat (orang ekspresif banyak bergerak, orang pendiam sedikit), dan ikut kondisi tubuh (lengan yang patah atau hilang tidak dipakai untuk gestur).
- **Posisi tubuh:** badan menghadap lawan bicara, jarak berdiri sesuai kedekatan, mendekat untuk berbisik, dan pendengar sesekali mengangguk atau bereaksi kecil saat lawan bicara masih bicara.
- **Animasi FPP dan TPP:** di FPP, tangan pemain ikut bergestur saat memilih jawaban tertentu (melambai, menunjuk, mengangkat tangan), dan di TPP semua gestur pemain dan villager terlihat.

### Obrolan antar villager yang terdengar dan terlihat
- **Obrolan bolak-balik:** dua villager atau lebih mengobrol bergantian dengan gelembung teks dan gumam, saling menanggapi (setuju, membantah, tertawa, kaget), memakai topik dari ingatan, gosip, dan kejadian terbaru.
- **Bisa dikuping:** pemain yang cukup dekat bisa membaca obrolan mereka, termasuk gosip tentang dirinya. Obrolan bisik hanya terbaca dari dekat, dan villager berhenti atau ganti topik kalau sadar orang yang dibicarakan mendekat.
- **Kelompok:** obrolan kelompok di kedai, pasar, atau rapat desa punya satu orang yang bicara pada satu waktu, yang lain mendengarkan, menyela, atau ikut tertawa, dan ada yang keluar dari kelompok kalau bosan.
- **Hasilnya nyata:** obrolan mengubah ingatan, hubungan, dan emosi kedua pihak, jadi bukan hiasan.
- **Hemat:** isi obrolan antar villager yang jauh dari pemain tidak dirangkai jadi teks, cukup dihitung hasilnya di data. Teks dan gelembung baru dibuat saat pemain dekat.

### Bicara di tengah kegiatan
- **Ngobrol sambil kerja:** villager bisa mengobrol sambil mencangkul, memasak, memikul barang, atau berjalan berdua, dengan animasi kerja yang tetap jalan dan kepala sesekali menoleh ke lawan bicara. Kerjanya sedikit melambat saat asyik mengobrol.
- **Memanggil dan berteriak dari jauh:** villager memanggil nama orang dari seberang jalan atau ladang dengan gelembung teks besar dan gumam keras, melambai, dan menunggu dijawab. Teriakan minta tolong terdengar lebih jauh dan memanggil warga atau penjaga lewat persepsi suara.
- **Terputus oleh kejadian:** obrolan berhenti di tengah kalimat kalau ada kejadian penting (teriakan, ledakan, zombie, orang jatuh), lalu villager menoleh, bereaksi, dan bisa melanjutkan obrolan nanti atau tidak sama sekali.
- **Disela dan menyela:** villager yang tidak sabar atau marah bisa memotong omongan orang lain, dan pemain bisa menutup kotak dialog di tengah obrolan, yang diingat villager sebagai tidak sopan kalau sering.

### Bicara dengan suara: hanya lewat paket tambahan
- **Mod utama tidak punya suara bicara:** fitur bicara dengan suara (kata-kata yang diucapkan) bawaannya mati, dan tidak bisa dinyalakan tanpa paket atau mod tambahan. Di config, pilihannya terkunci dan menampilkan keterangan "butuh paket suara" kalau belum ada paket terpasang.
- **Antarmuka paket:** mod utama menyediakan API yang jelas dan berversi untuk paket suara: menerima teks kalimat yang sudah jadi beserta data pembicara (id, umur, jenis kelamin, sifat, emosi, jarak, posisi), lalu paket mengembalikan audio. Audio dari paket tetap diputar lewat mesin fisika suara mod (gema, peredaman, arah), dan mod utama memakai data waktu dari paket untuk gerak mulut kalau ada.
- **Jenis paket yang harus bisa dibuat:** (1) paket rekaman suara sendiri (file audio per kalimat atau per potongan), (2) paket AI lokal offline (TTS untuk mengucapkan, dan pengenal suara seperti Whisper supaya villager menangkap ucapan pemain dari mikrofon), (3) paket AI online, dan (4) tanpa paket, yaitu mati.
- **Gelembung teks mati saat bicara dengan suara:** kalau paket suara aktif dan kalimat diucapkan dengan audio, gelembung teks di atas kepala otomatis tidak muncul untuk kalimat itu. Gelembung hanya kembali dipakai kalau paket error, dilepas, atau kalimat itu tidak punya audio. Untuk pemain yang tidak bisa mendengar, ada pilihan teks pendamping di config yang bawaannya mati.
- **Pemain bicara ke villager lewat mikrofon (STT):** fitur ini juga hanya lewat paket, karena butuh pengenal suara (speech to text). Paket STT (lokal seperti Whisper atau online) mengubah ucapan pemain jadi teks, lalu lewat API yang sama mod utama mencocokkan teks itu ke niat dialog (sapaan, minta tolong, tanya, ancam, dagang, nama villager) dan villager menjawab dengan sistem dialog biasa. Villager hanya mendengar ucapan yang sampai ke telinganya lewat fisika suara dan jangkauan voice chat. Tanpa paket STT, pemain tetap bicara ke villager lewat kotak dialog.
- **Paket terpisah dari mod utama:** semua model AI, file suara, dan library besar hanya ada di paket, bukan di file mod utama, supaya ukuran mod utama kecil dan lisensinya terpisah. Tiap paket wajib punya file lisensi sendiri.
- **Aturan paket online:** paket online hanya mengirim teks kalimat atau suara pemain kalau pemain menyalakannya sendiri, menampilkan dengan jelas data apa yang dikirim dan ke mana, dan tidak pernah mengirim apa pun diam-diam.
- **Aman dan cadangan:** kalau paket error, lambat, atau dilepas, mod jatuh kembali ke gelembung teks dan gumam tanpa crash, dan masalahnya dicatat di log.
- **Untuk tahap ini:** buat API dan contoh paket sederhana untuk tes (misalnya paket yang memutar bunyi beep per suku kata). Paket suara sungguhan dikerjakan terpisah nanti.

## Kehidupan yang nyambung dengan sistem tubuh (wajib)
Villager memakai sistem tubuh yang sama dengan pemain: organ, darah, luka berlapis, tulang, infeksi, racun, cacat permanen, gizi, tidur, dan ragdoll. Kondisi tubuh harus masuk ke kebutuhan, emosi, ingatan, ekonomi, dan hubungan sosial lewat utility AI, bukan ditempel sebagai efek terpisah. Contoh yang wajib ada:

### Tubuh mengubah keputusan
- **Rasa sakit dan lemas masuk skor:** villager yang kakinya patah memilih istirahat atau minta tolong, yang kehilangan banyak darah mencari tempat duduk dan bantuan, yang demam karena infeksi pulang lebih awal.
- **Kerja sesuai tubuh:** petani dengan tangan cedera minta anaknya membajak, pandai besi yang matanya rusak sebelah jadi lebih lambat dan sering meleset, kurir pincang diganti sementara.
- **Kebiasaan kesehatan:** ada yang langsung ke dokter saat luka kecil, ada yang menunda sampai infeksi, tergantung sifat (penakut, keras kepala, hemat uang) dan pengalaman buruk sebelumnya.
- **Gizi dan tidur nyata:** villager miskin yang kurang makan sembuh lebih lambat dan mudah sakit, yang kerja malam kurang tidur dan tangannya gemetar, semuanya pakai sistem gizi dan tidur yang sudah ada.

### Luka di tempat kerja dan sehari-hari
- **Kecelakaan kerja per profesi:** tukang kayu tersayat atau jarinya putus, penambang tertimpa batu, tukang konstruksi jatuh dari perancah, nelayan tenggelam, pandai besi luka bakar, peternak ditendang kuda, juru masak tersiram air panas.
- **Kecelakaan rumah tangga:** terpeleset di tangga basah, anak jatuh dari pohon, pisau dapur, dan lilin yang membakar rumah.
- **Perkelahian warga:** cekcok di kedai bisa jadi baku hantam dengan memar, gigi patah, atau hidung berdarah. Pelakunya bisa didenda atau dihukum di pengadilan desa.
- **Pertolongan pertama oleh warga:** warga yang pernah belajar dari dokter bisa menghentikan pendarahan, membebat, atau membuat bidai, dan yang tidak tahu bisa salah tangani lalu memperparah.
- **Mengangkut korban:** warga memapah, memanggul, atau mengangkut korban dengan tandu atau gerobak ke klinik, pakai ragdoll dan IK yang sudah ada.

### Cacat dan pemulihan dalam hidup sehari-hari
- **Hidup setelah amputasi:** villager yang kehilangan kaki belajar memakai kruk lalu prostetik, berganti profesi kalau perlu (misalnya dari petani ke penjual atau guru), dan tetap punya keluarga dan teman.
- **Pembuat prostetik:** profesi baru di kota yang membuat kaki dan lengan palsu dari kayu dan logam, kualitasnya beda-beda, dan harus dipasang ulang seiring waktu.
- **Fisioterapi sederhana:** pemulihan setelah patah tulang atau operasi lewat latihan bertahap yang diawasi dokter atau keluarga, dan yang malas latihan pulihnya tidak sempurna.
- **Bekas luka dan penampilan:** bekas luka besar terlihat di skin villager. Sebagian warga jadi minder, sebagian bangga sebagai tanda bertahan, dan orang lain bisa bertanya atau bergosip soal asal lukanya.
- **Perawat dari keluarga:** anggota keluarga merawat yang sakit lama atau lumpuh, kehilangan waktu kerja dan uang, bisa kelelahan dan stres, dan tetangga bisa membantu bergantian.

### Medis sebagai bagian dari ekonomi dan masyarakat
- **Biaya berobat:** operasi, obat, dan rawat inap memakai sistem klinik dan BPJS yang sudah ada. Keluarga miskin bisa berutang, menjual barang, atau dibantu lewat donasi.
- **Donor darah:** warga sehat bisa mendonorkan darah di klinik kota, dan stok darah terbatas membuat operasi besar tertunda kalau kosong.
- **Wabah lewat kehidupan nyata:** penyakit menular menyebar lewat pasar, sumur, kedai, dan sekolah, dan perilaku warga (cuci tangan, menjauhi orang sakit, karantina) memengaruhi seberapa cepat menyebar.
- **Racun dan makanan basi:** makanan yang diawetkan dengan salah atau air tercemar membuat satu keluarga keracunan, dan warga belajar menghindari sumber itu lewat ingatan dan gosip.
- **Dukun obat dan pengobatan keliru:** di desa kecil tanpa dokter, ada warga yang mengobati dengan ramuan seadanya, kadang membantu, kadang memperparah, sampai dokter datang. Tanpa unsur agama atau sihir.

### Kematian dan duka
- **Mati pelan juga untuk villager:** villager yang terluka parah tanpa pertolongan bisa meninggal pelan-pelan di tempat, dan keluarganya berlari datang, menangis, atau mencoba menolong.
- **Pemeriksaan jenazah:** dokter kota bisa memeriksa jenazah untuk tahu penyebab kematian, dan hasilnya bisa membuka kejahatan (racun, ditusuk) atau penyakit yang perlu diwaspadai.
- **Pemakaman tanpa ritual agama:** jenazah dimandikan, dibungkus, dan dimakamkan di makam desa dengan nisan bernama, warga berkumpul, lalu keluarga berduka beberapa hari.
- **Duka mengubah tubuh dan perilaku:** keluarga yang berduka kurang makan dan tidur, kerja melambat, dan anak yatim dirawat kerabat atau tetangga.

### Reaksi terhadap luka, darah, dan gore
- **Melihat luka dan darah:** villager yang melihat korban berdarah bisa panik, mual, lari, atau langsung menolong, tergantung sifat dan profesi (dokter dan tentara lebih tenang).
- **Trauma setelah kejadian:** saksi pembunuhan atau serangan zombie bisa mimpi buruk, takut keluar malam, dan menghindari tempat kejadian beberapa waktu, lalu pulih pelan dengan dukungan keluarga dan teman.
- **Menilai pemain dari tubuhnya:** pemain yang datang berlumuran darah membuat warga waspada, pemain yang terlihat pincang atau luka ditawari bantuan oleh villager yang ramah, dan pemain yang sering menolong korban luka dikenal sebagai penolong.
- **Hewan dan tubuh:** anjing peliharaan menggonggong dan menarik warga ke orang yang terluka, dan hewan ternak yang terluka dirawat atau disembelih tergantung keadaan keluarga.

### Siklus hidup tubuh
- **Tubuh tumbuh dan menua:** anak tumbuh tinggi bertahap, remaja kuat dan cepat sembuh, orang tua tulangnya rapuh dan sembuh lambat, pakai sistem tubuh yang sama dengan nilai sesuai umur.
- **Kehamilan dan kelahiran secara medis:** kehamilan memengaruhi stamina dan kebutuhan makan, persalinan ditangani bidan atau dokter, dan bisa ada komplikasi yang butuh penanganan, tanpa konten dewasa.
- **Penyakit menahun:** sebagian villager tua punya sakit sendi, napas pendek, atau penglihatan kabur yang memengaruhi kerja dan kebutuhan mereka.

## Biar terasa lebih hidup dan realistis (wajib)
Bagian ini bukan fitur besar, tapi lapisan detail yang membuat villager terasa seperti orang sungguhan. Semua tetap lewat utility AI, sistem tubuh, dan ingatan yang sudah ada.

### Tubuh tiap orang berbeda
- **Bentuk tubuh dan kekuatan:** tinggi, berat, dan otot berbeda per villager, memengaruhi kecepatan jalan, berapa berat yang bisa diangkat, daya tahan luka, dan ukuran ragdoll.
- **Tangan dominan:** ada yang kidal dan kanan, memengaruhi tangan yang dipakai kerja dan bertarung, dan kalau tangan dominan cedera kerjanya jauh lebih lambat.
- **Bakat dan kelemahan bawaan:** ada yang cepat lelah, ada yang kuat begadang, ada yang mata tajam, ada yang pendengarannya kurang sejak lahir.
- **Kebugaran berubah:** pekerja kasar makin kuat, yang jarang bergerak makin lemah, yang lama terbaring otot kakinya mengecil dan harus latihan jalan lagi.

### Penyakit ringan sehari-hari
- **Pilek, batuk, sakit perut, sakit kepala, sakit gigi, dan pegal:** muncul dari kelelahan, makanan, air, kehujanan, atau tertular orang lain. Bikin kerja lambat, mood turun, dan suara batuk atau bersin terdengar.
- **Sakit gigi dan cabut gigi:** gigi berlubang dari makanan manis, sakit berhari-hari, dan bisa dicabut dokter atau tukang gigi di kota.
- **Kambuh dan bawaan:** sebagian orang punya penyakit yang sering kambuh di musim tertentu, dan keluarganya hafal tanda-tandanya.

### Kebersihan dan tubuh
- **Mandi dan cuci muka:** villager mandi di rumah, sumur, atau sungai. Yang jarang mandi tubuhnya kotor terlihat di skin, lebih rentan infeksi luka, dan dijauhi orang lain.
- **Keringat dan kotor setelah kerja:** pekerja ladang, tambang, dan bengkel pulang kotor dan berkeringat, lalu bersih-bersih sebelum makan.
- **Potong kuku, cukur, dan sisir:** perawatan diri kecil yang dilakukan pagi hari, dan yang lagi sedih atau sakit lama tampak tidak terurus.
- **Kakus dan buang air:** ada kakus di rumah atau desa, villager pergi ke sana secara singkat tanpa ditampilkan berlebihan, dan desa tanpa kakus atau selokan lebih sering kena wabah.

### Gerak kecil yang manusiawi
- **Gerakan diam:** menguap, meregangkan badan, menggaruk, memijat leher, mengucek mata, membetulkan baju, mengusap keringat, dan memindah berat badan ke kaki lain saat berdiri lama.
- **Gerak sesuai kondisi:** yang capek berjalan menunduk, yang senang berjalan lebih tegap, yang kesakitan memegangi bagian yang luka, yang kedinginan karena basah kuyup memeluk badan (tanpa sistem suhu tubuh, cukup dari kondisi basah).
- **Sentuhan sosial:** menepuk bahu, memeluk keluarga yang berduka, menggendong anak, menuntun orang tua, bergandengan dengan pasangan, dan berjabat tangan saat berdagang.
- **Membawa barang dengan benar:** barang berat dipikul atau dipanggul dengan dua tangan, langkah melambat, dan bisa terjatuh kalau tersandung.

### Persepsi dan pengetahuan yang terbatas
- **Hanya tahu yang dilihat, didengar, atau diceritakan:** villager tidak tahu semua hal di dunia. Keputusan diambil dari apa yang dia yakini, yang bisa salah atau ketinggalan.
- **Salah paham dan salah sangka:** pemain yang menolong orang berdarah bisa dikira pelakunya oleh saksi yang datang terlambat, sampai ada yang meluruskan.
- **Reaksi tidak instan:** ada jeda kecil sebelum villager sadar dan bereaksi, lebih lama kalau lelah, mengantuk, atau mabuk, dan lebih cepat kalau waspada.
- **Pandangan dan gelap:** tidak bisa melihat di belakang kepala, sulit melihat di gelap, dan bisa salah mengenali orang dari jauh.

### Ketidaksempurnaan
- **Lupa dan teledor:** lupa mengunci pintu, lupa menyiram ladang, lupa janji, salah hitung uang, atau menaruh alat di tempat yang salah.
- **Kemampuan berkembang pelan:** villager yang baru belajar sering salah, lalu makin cekatan, dan keahlian yang lama tidak dipakai menurun sedikit.
- **Suasana hati yang tidak selalu masuk akal:** kadang villager kesal tanpa alasan besar karena kurang tidur, lapar, atau sakit, dan minta maaf kemudian.
- **Kebiasaan buruk kecil:** menggigit kuku, mengunyah sambil bicara, telat bangun, atau menunda pekerjaan.

### Konsistensi biar dipercaya
- **Satu orang, satu kepribadian yang konsisten:** perilaku harus bisa ditebak secara garis besar dari sifat dan riwayatnya, tapi detail harian tetap bervariasi.
- **Akibat bertahan lama:** luka, cacat, utang, permusuhan, dan budi baik tetap terasa berminggu-minggu sampai bertahun-tahun, tidak reset diam-diam.
- **Dunia tetap jalan tanpa pemain:** saat pemain pergi, kehidupan, sakit, kelahiran, kematian, dan pembangunan tetap berlanjut lewat simulasi ringkas, dan hasilnya masuk akal saat pemain kembali.

### Reaksi ke tubuh pemain dan villager lain
- **Melihat cacat orang lain:** villager memperhatikan pemain atau warga yang diamputasi atau memakai kruk. Yang ramah menawarkan bantuan, anak kecil bisa bertanya polos, dan yang kasar mengejek lalu bisa ditegur warga lain.
- **Bau dan penampilan:** pemain yang kotor, berlumur darah, atau luka bernanah membuat orang menjaga jarak, dan dokter atau perawat menawarkan perawatan.
- **Ikut merasakan:** teman dan keluarga yang melihat orang dekatnya kesakitan ikut cemas, dan itu masuk ke emosi dan keputusan mereka (misalnya membatalkan kerja untuk menemani).

## Tambahan kehidupan, medis, ragdoll, dan desa
- **Mimpi dan tidur gelisah:** villager yang stres, berduka, atau habis melihat kejadian buruk (serangan, kematian, gore) tidurnya gelisah: membalik badan, mengigau, kebangun tengah malam lalu duduk di tepi kasur atau keluar rumah sebentar. Besoknya dia lesu, mood turun, dan lebih gampang salah kerja. Makin berat kejadiannya, makin lama berlangsung, dan pelan-pelan reda (nyambung ke trauma saksi dan duka yang sudah ada).
- **Pamit sebelum pergi jauh:** pengembara, perantau, atau pedagang yang mau pergi lama berpamitan ke keluarga dan tetangga dekat (memeluk, menepuk bahu, menitip pesan), dan keluarganya mengantar sampai batas desa. Saat pulang, dia disambut, ditanya kabar, dan kabarnya masuk ke ingatan dan gosip. Yang pergi tanpa pamit bikin keluarga cemas.
- **Barang kenangan:** villager menyimpan barang dari orang dekat yang sudah meninggal (alat kerja, pakaian, perhiasan) di peti atau dipakai sehari-hari. Barang itu tercatat di data dan ingatannya. Kalau dicuri, dirusak, atau dijual orang lain, dia sedih atau marah besar, dan hubungannya dengan pelaku turun jauh. Mengembalikan barang yang hilang menaikkan hubungan tinggi.
- **Tamu dan oleh-oleh:** villager yang berkunjung ke desa lain atau ke rumah kerabat membawa oleh-oleh sesuai profesi dan kekayaannya (hasil panen, roti, kain). Tuan rumah menyuguhkan makan dan minum, mengajak duduk, dan mengobrol. Tamu yang datang dengan tangan kosong atau tuan rumah yang pelit masuk ke ingatan dan gosip.
- **Rawat jalan dan kontrol:** dokter menyuruh pasien kembali beberapa hari kemudian untuk ganti perban, lepas jahitan, atau cek tulang. Jadwal kontrol masuk ke rencana harian villager. Yang lupa, malas, atau takut tidak datang, dan lukanya bisa infeksi atau sembuh tidak lurus. Pemain juga mendapat pengingat kontrol dari dokter.
- **Catatan pasien di klinik:** dokter mencatat riwayat tiap pasien (luka, operasi, alergi, penyakit lama, obat yang pernah diberikan) di buku klinik yang tersimpan di data desa. Saat pasien datang lagi, dokter membuka catatannya, jadi alergi dan penyakit lama ketahuan. Pasien dari desa lain belum punya catatan, jadi dokter bisa salah obat. Nyambung ke catatan identitas medis yang sudah ada, jangan duplikasi.
- **Dokter kewalahan:** saat wabah, serangan, atau kecelakaan besar, klinik penuh. Pasien antre, berbaring di lantai atau di luar, dan dokter memilah siapa yang ditangani dulu berdasarkan kondisi tubuh (berdarah hebat dan tidak bernapas lebih dulu). Dokter jadi capek, kerjanya melambat dan bisa salah, perawat dan warga ikut membantu, dan dokter dari desa lain bisa dipanggil.
- **Jatuh berantai:** orang yang ditabrak, didorong, atau jatuh dengan ragdoll bisa menubruk orang lain di dekatnya. Dorongan diteruskan lewat fisika: orang yang terkena oleng, menahan diri, atau ikut jatuh tergantung kecepatan, berat, sudut, dan kuda-kuda. Ini soal benturan badan ke badan, bukan tersandung (aturan tersandung ada di bagian koreksi tersandung di file ini).
- **Nahan pintu:** villager atau pemain bisa menahan pintu dengan badan (bahu atau punggung ke pintu) supaya zombie atau penyerang tidak masuk. Pertarungan dorong pakai fisika dan stamina: makin banyak zombie mendorong, makin berat. Penahan bisa kalah dorong, terdorong mundur, dan pintu bisa jebol. Warga lain bisa ikut menahan atau mengganjal pintu dengan barang.
- **Desa ditinggal:** lanjutan dari desa bisa merosot. Desa yang kena wabah besar, kekeringan, atau serangan berulang bisa ditinggal seluruh warganya. Mereka mengungsi ke desa lain membawa barang seadanya, rumah kosong pelan-pelan rusak (atap bolong, tanaman liar, peti kosong), dan jalan ke sana sepi. Nanti pendatang atau pengembara bisa menghuni lagi dan memperbaikinya, dan bekas warga bisa kembali mengunjungi rumah lama.
- **Kerja sambilan:** villager yang kekurangan perak (utang, biaya berobat, menabung untuk tujuan hidup) mencari kerja tambahan di malam hari atau hari libur, misalnya membantu panen orang lain, menjaga gudang, atau mengangkut barang. Akibatnya tidurnya berkurang, lebih capek, mood turun, kerja utamanya lebih sering salah, dan lebih gampang sakit atau celaka kerja.
- **Lampu rumah ikut penghuni:** cahaya di jendela rumah menyala saat ada penghuni yang bangun (menyalakan lilin atau lampu minyak dengan animasi) dan mati saat semua tidur. Rumah yang masih menyala tengah malam menandakan ada yang sakit, gelisah, bekerja sambilan, atau sedang ada masalah keluarga, dan tetangga yang melihat bisa membicarakannya atau datang menengok.
- **Jatuh dari tangga saat dipukul atau kaget:** orang yang sedang naik atau turun ladder dan terkena pukulan, tembakan, ledakan di dekatnya, atau kaget bisa lepas pegangan dan jatuh memakai ragdoll, dengan cedera sesuai tinggi jatuh dan bagian tubuh yang mendarat. Genggaman yang lemah (tangan luka, capek) membuatnya lebih mudah lepas.
- **Terpental saat tabrakan lari:** dua orang yang berlari dan bertabrakan sama-sama terpental sesuai fisika: kecepatan, berat badan, sudut, dan kuda-kuda. Yang lebih ringan atau tidak siap jatuh lebih jauh dengan ragdoll, yang lebih berat cukup oleng. Ini benturan badan ke badan seperti jatuh berantai, bukan tersandung.
- **Angkat barang berat bersama:** peti besar, balok kayu, perabot, atau pasien dewasa diangkat dua orang (atau lebih) yang memegang sisi berbeda. Langkah mereka disamakan, yang di depan memberi aba-aba, dan beban dibagi sesuai kekuatan tubuh masing-masing. Kalau satu orang terpeleset, capek, atau melepas pegangan, beban miring atau jatuh memakai fisika dan bisa menimpa kaki orang lain. Pemain bisa ikut mengangkat bersama villager. Animasi: aba-aba, mengangkat serempak, berjalan menyamping, menurunkan pelan, dan kehilangan pegangan.
- **Terjebak kebakaran rumah:** kebakaran malam bisa membuat villager yang tidur telat sadar. Asap memenuhi ruangan dari atas ke bawah, jadi yang tahu cara selamat merangkak rendah, menutup mulut dengan kain, dan keluar lewat jendela kalau pintu terhalang api. Yang terlalu lama di asap batuk, sesak, pusing, lalu pingsan, dan kerusakan paru tercatat di sistem tubuh. Korban dirawat karena luka bakar, sesak, dan batuk berhari-hari, dan keluarga bisa kehilangan rumah serta barang kenangan. Nyambung ke pemadam kebakaran desa yang sudah ada.
- **Kehilangan pekerjaan:** villager bisa kehilangan pekerjaan karena malas, sering salah kerja, sakit atau cacat lama, majikannya bangkrut, atau tokonya sendiri tutup. Setelah itu dia mencari kerja baru sesuai keahlian dan kesehatannya (bisa turun ke kerja kasar atau kerja sambilan), berutang atau menjual barang untuk bertahan, dibantu keluarga, atau pindah ke kota. Kehilangan kerja menurunkan mood, bisa memicu pertengkaran keluarga atau kebiasaan mabuk, dan menjadi gosip. Animasi: membereskan alat kerja, berjalan lesu pulang, menanyakan lowongan di papan pengumuman dan ke warga, dan ditolak atau diterima kerja.
- **Olahraga pagi:** sebagian villager (sesuai sifat, umur, dan kesehatan) punya kebiasaan olahraga pagi di jadwal hariannya: lari kecil keliling desa, peregangan, push-up, atau angkat beban sederhana (batu, karung) di halaman. Yang rutin kebugarannya naik di data tubuh (stamina, kekuatan, pulih lebih cepat dari luka), dan yang berlebihan bisa keseleo atau pegal. Orang tua berjalan pagi pelan, dan teman bisa olahraga bareng sambil mengobrol. Animasi: pemanasan, lari dengan napas berat dan keringat, peregangan, angkat beban, dan istirahat sambil mengatur napas.

## Kerja dan ekonomi warga (wajib)
Semua bagian ini memakai utility AI, ingatan, hubungan, kalender, dan ekonomi desa yang sudah ada, dan tiap kegiatan wajib punya animasi FPP dan TPP.

### Kerja
- **Magang dan naik jabatan:** remaja atau villager tanpa keahlian magang di bengkel, toko, klinik, atau ladang orang lain dengan upah kecil. Mereka mulai dari kerja ringan (menyapu bengkel, mengangkat bahan, menjaga lapak), keahliannya naik pelan lewat latihan dan diajari langsung oleh ahlinya, lalu naik jadi pekerja, pekerja ahli, dan mandor. Kalau keahlian, tabungan, dan kesempatan cukup, dia bisa membuka usaha sendiri dan jadi saingan atau rekan bekas majikannya. Murid yang malas atau ceroboh bisa ditegur, dipotong upah, atau diberhentikan. Animasi: diajari sambil ditunjuk, mencoba lalu salah, dipuji atau dimarahi, dan upacara kecil saat naik jadi ahli tanpa unsur agama.
- **Buruh harian:** villager tanpa kerja tetap berkumpul di alun-alun atau depan pasar pagi hari menunggu dipanggil. Petani, tukang bangunan, pedagang, dan pemain bisa memilih dan menyewa mereka untuk sehari (angkut barang, panen, gali, bangun rumah) dengan upah yang ditawar. Ada hari ramai dan hari sepi, dan yang tidak dapat kerja pulang dengan tangan kosong, mood turun, dan keluarganya makan lebih sedikit. Buruh yang terkenal rajin dipanggil duluan.
- **Majikan dan pekerja:** tiap pemilik usaha punya sifat sebagai majikan (baik, adil, pelit, galak, suka menunda upah). Upah dibayar sesuai kalender (harian, mingguan, atau bulanan). Pekerja yang diperlakukan baik lebih rajin dan setia, yang upahnya kecil atau sering dimarahi kerja lebih lambat, sering izin, mencuri sedikit, atau pindah ke majikan lain. Pekerja bisa minta naik upah dengan berani atau takut-takut sesuai sifatnya, dan majikan bisa setuju, menolak, atau memecat. Hubungan majikan dan pekerja tercatat di data hubungan.
- **Mogok kerja:** kalau beberapa pekerja di satu usaha atau satu bidang kerja sama-sama tidak puas (upah telat, potongan tidak adil, kecelakaan kerja yang tidak ditanggung), mereka saling bicara lewat gosip lalu bisa mogok bersama. Kerjaan desa terhambat (bangunan berhenti, panen telat, harga naik), pekerja berkumpul di depan tempat kerja, dan majikan bisa berunding, menaikkan upah, mencari buruh pengganti, atau minta kepala desa menengahi. Mogok bisa berakhir damai, gagal, atau berujung pertengkaran, tanpa jadi kerusuhan besar.
- **Usaha keluarga diwariskan:** toko, bengkel, kedai, klinik kecil, atau ladang diturunkan ke anak atau kerabat yang dilatih sejak kecil. Anak bisa senang meneruskan, terpaksa, atau menolak karena punya cita-cita lain, dan itu bisa membuat keluarga ribut. Kalau tidak ada penerus, usaha dijual, disewakan, diberikan ke murid terbaik, atau tutup. Nama usaha dan reputasinya ikut turun ke pemilik baru, dan pelanggan lama bisa tetap setia atau pindah kalau mutunya turun.

### Ekonomi
- **Sewa rumah dan tuan tanah:** villager yang belum punya rumah (pasangan baru, pendatang, yang jatuh miskin) menyewa kamar atau rumah dari warga yang punya rumah lebih. Sewa dibayar tiap bulan kalender. Tuan tanah bisa baik dan memberi kelonggaran, atau pelit dan menaikkan sewa. Penyewa yang menunggak diberi peringatan, ditagih, lalu bisa diusir dan barangnya ditahan. Penyewa juga bisa merawat atau merusak rumah sewaan. Pemain bisa menyewa rumah atau menyewakan rumahnya sendiri ke villager.
- **Lelang barang:** barang sitaan utang, warisan tanpa ahli waris, ternak, barang temuan yang tidak diambil, dan barang milik desa dijual lewat lelang di balai desa atau pasar pada tanggal yang diumumkan di papan pengumuman dan kalender. Juru lelang menyebut harga awal, peserta menawar naik dengan gestur angkat tangan, dan barang jatuh ke penawar tertinggi. Pemain bisa ikut menawar. Villager menawar sesuai kebutuhan, tabungan, dan sifatnya, dan ada yang terbawa suasana lalu menyesal.
- **Bank:** melanjutkan mata uang perak di prompt lanjutan 3 (saldo angka, bukan item) dan bank penyimpanan perak di bangunan kota di file ini, jangan buat mata uang kedua.
    - **Dompet dan tabungan:** tiap pemain dan villager punya dua saldo: dompet (perak yang dibawa) dan tabungan di bank. Perak di dompet bisa dijarah, dicopet, atau sebagian hilang saat mati atau pingsan dirampok, sedangkan tabungan aman di bank.
    - **Bank di desa dan kota:** desa kecil memakai loket di balai desa yang dijaga bendahara desa, dan kota punya gedung bank dengan teller, ruang brankas, dan penjaga. Bank buka sesuai jam dan hari di kalender, dan tutup saat hari libur.
    - **Menyimpan dan mengambil:** pemain dan villager antre di loket, menyetor atau mengambil perak, dan mendapat buku tabungan yang mencatat setiap transaksi dengan tanggal kalender. Villager menabung untuk tujuan hidupnya (rumah, toko, pernikahan, berobat) dan mengambil tabungan saat butuh.
    - **Tukar perak:** penukar uang yang sudah ada dipindah ke bank: logam dan permata ditukar ke perak dan sebaliknya dengan kurs dari config, dan bank mengambil potongan kecil. Kurs bisa naik turun pelan sesuai ketersediaan logam di desa itu, dan bank kota punya kurs lebih baik dari loket desa.
    - **Pinjaman:** bank memberi pinjaman dengan jaminan (rumah, ternak, alat, kendaraan) dan bunga dari config. Cicilan ditagih tiap bulan kalender. Yang telat dapat peringatan dan denda, dan yang terus menunggak jaminannya disita lalu dilelang lewat lelang barang. Pinjaman ini menggantikan atau menyatu dengan sistem hutang yang sudah ada, bukan sistem kedua.
    - **Bunga tabungan:** tabungan mendapat bunga kecil per tahun kalender (bisa dimatikan di config) supaya villager punya alasan menabung.
    - **Kirim perak antar kota:** pemain dan villager bisa mengirim perak ke orang di desa atau kota lain lewat bank dengan biaya kecil, dan uangnya baru sampai setelah beberapa hari kalender sesuai jarak.
    - **Rekening desa dan perkumpulan:** kas desa, perkumpulan perajin, dan usaha besar punya rekening sendiri di bank, dicatat dan bisa diaudit kepala desa.
    - **Keamanan dan kejahatan:** brankas dijaga penjaga, perampokan bank bisa terjadi dan memakai sistem kriminal, saksi, dan buronan yang sudah ada, dan tabungan warga tetap aman kecuali isi brankas fisik yang dirampok sesuai aturan config. Teller bisa curang kecil-kecilan dan ketahuan lewat audit.
    - **Data:** semua saldo, transaksi, pinjaman, dan buku tabungan disimpan dan divalidasi di server dengan aturan keamanan data di file ini, dan transaksi lama dipadatkan per bulan dan per tahun.
    - **Animasi:** antre di loket, menyerahkan dan menerima kantong perak, teller menghitung koin dan menulis di buku, membuka brankas, dan penjaga berjaga.
- **Harga beda tiap kota:** harga barang dihitung per desa dan kota dari stok dan permintaan setempat, jadi barang murah di desa penghasilnya (ikan di desa pantai, kayu di desa hutan, gandum di desa ladang) dan lebih mahal di kota yang jauh. Pedagang villager dan pemain bisa untung dengan mengangkut barang, dan harga di tujuan turun pelan kalau terlalu banyak barang yang sama datang.
- **Barter:** villager miskin atau di desa terpencil bisa menukar barang langsung tanpa perak (telur dengan kain, kayu dengan alat, jasa dengan makanan). Nilai tukarnya ditawar sesuai kebutuhan dan hubungan kedua pihak, dan pemain bisa ikut barter lewat kotak dialog.
- **Celengan:** anak-anak dan villager miskin menabung di celengan di rumah, di luar bank. Celengan bisa dicuri, jatuh dan pecah, atau sengaja dipecah saat ada kebutuhan atau acara, dengan animasi memecah dan menghitung koin.
- **Kerja borongan dan kontrak:** pemain dan villager bisa menerima kerja borongan (membangun rumah, panen satu ladang, mengantar sejumlah peti, membersihkan zombie dari tambang) dengan bayaran yang disepakati di awal dan dibayar di akhir. Hasil yang jelek, kurang, atau telat bisa dibayar kurang atau ditolak, dan yang memberi kerja bisa ingkar bayar lalu jadi sengketa yang ditengahi kepala desa.
- **Hemat dan boros:** tiap villager punya kebiasaan uang di data sifatnya. Yang hemat tabungannya naik tapi digosipkan pelit, yang boros membeli barang yang tidak perlu dan sering kehabisan perak sebelum akhir bulan kalender, lalu berutang. Kebiasaan ini bisa berubah pelan setelah kejadian besar.
- **Perkumpulan perajin:** tukang kayu, pandai besi, penenun, pedagang, atau dokter di kota besar membentuk perkumpulan yang punya ketua dan aturan. Perkumpulan mengatur harga minimum, menerima dan menguji murid, menetapkan mutu barang, mengumpulkan iuran, dan membantu anggota yang sakit, cacat, atau keluarganya berduka. Perajin di luar perkumpulan bisa menjual lebih murah tapi dicurigai mutunya, dan perselisihan antar anggota diselesaikan di rapat perkumpulan.

## Villager yang terus berkembang (wajib)
Kehidupan villager harus aktif berkembang mengikuti realitas, dengan rasa seperti RDR2 dan GTA IV. Semua fitur di file ini wajib punya animasi FPP dan TPP sesuai aturan prompt awal dan dicatat di docs/animations.md. Fitur tanpa animasi dianggap belum selesai.
- **Reaksi ke senjata terhunus:** pemain atau villager yang berjalan di desa dengan senjata terhunus membuat warga minggir, menatap waspada, dan mundur. Ibu menarik anaknya menjauh, pedagang menutup lapak, dan penjaga mendekat menyuruh senjata disarungkan, lalu makin keras kalau diabaikan. Animasi: menoleh kaget, mundur pelan, menarik tangan anak, mengangkat tangan menenangkan, penjaga menunjuk dan menegur.
- **Sapaan yang berkembang:** cara villager menyapa ikut reputasi dan kedekatan dengan pemain: diam atau memalingkan muka, mengangguk, menyapa singkat, sampai memanggil nama, melambai dari jauh, dan mengajak mengobrol atau mampir. Yang benci bisa meludah ke tanah atau menyindir. Animasi: mengangguk, melambai, mengangkat topi, memalingkan muka, berhenti dan menghadap pemain.
- **Wajah dan ciri diingat:** saksi kejahatan mengingat ciri pelaku (pakaian, warna rambut, luka, cacat, senjata, kuda) di data ingatannya, dan ciri itu ikut menyebar lewat gosip. Mengganti pakaian, menutup wajah, atau menunggu lama membuat makin susah dikenali, tapi cacat permanen tetap gampang dikenali. Animasi: saksi menunjuk, berbisik ke penjaga, menatap curiga dari dekat.
- **Kejadian acak di dunia:** di jalan dan sekitar desa muncul kejadian yang hidup sendiri: orang digigit ular minta tolong, gerobak terguling menimpa kaki, perampok menyegat pedagang, anak hilang di hutan, orang mabuk berkelahi, hewan lepas dari kandang. Kejadian itu tetap berlanjut walau pemain cuek (korban bisa ditolong orang lain, mati, atau selamat sendiri), dan hasilnya masuk ke ingatan dan gosip. Pakai sistem tubuh dan ragdoll yang sudah ada.
- **Akibat jangka panjang:** orang yang pernah ditolong pemain bisa muncul lagi berminggu-minggu kemudian untuk membalas budi (memberi barang, membantu saat diserang, memberi diskon), dan yang pernah disakiti bisa membalas dendam (menyerang saat lengah, menyebar fitnah, menyewa perampok). Ini berlaku juga antar villager.
- **Rencana hidup:** tiap villager punya target hidup (menikah, membuka toko, pindah ke kota, menjadi ahli di profesinya, menabung rumah sendiri) yang dikejar lewat langkah nyata di utility AI. Target bisa berhasil, gagal, tertunda karena sakit atau utang, atau diganti saat hidupnya berubah.
- **Naik turun nasib:** pedagang bisa bangkrut karena barang tidak laku atau dirampok, petani miskin bisa kaya karena panen bagus, dan keadaan rumah ikut berubah: diperbesar, dijual, disewakan, atau disita karena utang. Keluarga yang jatuh miskin pindah ke rumah lebih kecil atau menumpang kerabat.
- **Kebiasaan terbentuk:** perilaku yang diulang jadi kebiasaan yang tersimpan di data: yang sering ke kedai bisa jadi pemabuk, yang sering dipukul jadi penakut, yang rajin latihan jadi ahli, yang sering mencuri makin berani. Kebiasaan bisa dihentikan pelan-pelan dengan bantuan keluarga atau kejadian besar.
- **Hubungan yang berubah:** sahabat bisa bermusuhan karena utang, pengkhianatan, atau gosip, musuh bisa berdamai setelah saling menolong, dan pasangan bisa bertengkar, pisah, atau rujuk. Perubahan ini muncul dari ingatan dan emosi, bukan skrip.
- **Desa ingat peristiwa:** kejadian besar (kebakaran, serangan, wabah, pahlawan yang gugur) tetap diomongkan warga bertahun-tahun, dibuatkan tugu atau makam peringatan, dan diceritakan ke anak-anak, jadi generasi baru tahu walau tidak mengalaminya. Tanpa ritual agama.

## Koreksi: tersandung benda tidak statis (wajib)
- Ini mengganti aturan tersandung di prompt lanjutan 1, lanjutan 3 (tersandung mayat atau benda), lanjutan 4 (zombie tersandung), dan semua tempat lain yang menyebut tersandung.
- Yang bisa membuat jatuh hanya rintangan statis: batu, akar, tepi blok, anak tangga, lubang, pagar rendah, dan blok lain yang tidak bergerak.
- Benda yang tidak statis (mayat, ragdoll, potongan tubuh, orang yang tergeletak, mob, item di tanah, barang yang bisa didorong) tidak membuat jatuh. Saat kaki menabraknya, bendanya yang terdorong, bergeser, atau terguling sesuai fisika, dan yang menabrak cuma oleng sebentar, langkahnya tersendat, lalu menyeimbangkan diri lewat active ragdoll dan langsung lanjut. Tidak ada animasi jatuh dan tidak ada ragdoll penuh.
- Kalau benda itu terjepit dan benar-benar tidak bisa bergeser (misalnya mayat terjepit di antara blok), baru diperlakukan seperti rintangan statis.
- Aturan ini berlaku sama untuk pemain, villager, dan zombie, dan dites dengan berlari di atas tumpukan mayat dan item di tanah.

## Koreksi: tanpa shader pack (wajib)
- Aku tidak memakai shader pack, dan mod ini tidak perlu dirancang untuk shader pack. Ini mengganti aturan shader pack di prompt awal, lanjutan 1, dan lanjutan 4.
- Hapus layar peringatan shader pack, deteksi Iris/Oculus untuk menurunkan preset, dan jalur normal/specular map khusus shader pack. Kalau pemain lain memasang Iris/Oculus, mod tetap tidak boleh crash, tapi tidak ada penyesuaian khusus.
- VRAM 4 GB di RTX 2050 tidak lagi dibagi dengan shader pack, jadi batas VRAM bawaan mod di dGPU dinaikkan jadi sekitar 2 GB (bisa diatur di config). Sisakan cukup VRAM untuk render Minecraft vanilla dan resource pack.
- Penjadwal GPU tidak lagi memakai "dGPU sibuk karena shader" sebagai alasan memindah kerja ke iGPU. Pembagian beban tetap berdasarkan waktu dan sibuknya tiap GPU.
- Efek visual (darah basah mengilap, luka, partikel) dibuat dengan cara yang terlihat bagus di renderer vanilla.

## Aturan lisensi suara
- Mod ini akan dijual, jadi semua suara harus boleh dipakai secara komersial dan boleh disertakan di dalam file mod yang didistribusikan.
- Urutan pilihan: (1) rekam dan buat sendiri (paling aman), (2) suara berlisensi CC0 atau domain publik, (3) suara berlisensi CC BY dengan mencantumkan nama pembuat di file CREDITS dan halaman mod, (4) pustaka berbayar atau gratis yang lisensinya tertulis jelas membolehkan redistribusi di dalam produk yang dijual.
- Dilarang: lisensi NonCommercial (NC), NoDerivatives (ND) kalau suaranya diedit, lisensi yang melarang redistribusi file mentah, suara tanpa lisensi jelas, suara dari game atau mod lain, dan suara vanilla Minecraft yang disalin ke dalam mod.
- Catat setiap file suara di SOUNDS_LICENSE.md: nama file, sumber dan link, pembuat, lisensi, dan apakah diedit. File tanpa catatan tidak boleh masuk build rilis, dan tambahkan pengecekan otomatis di build.
- Kalau ragu soal lisensi suatu suara, jangan dipakai dan tanya aku dulu.

## Cara kerja
- Kerjakan koreksi tersandung benda tidak statis paling awal (bersama koreksi lain), lalu skin dan animasi dokter dan perawat, lalu pertarungan (senjata terlepas, pura-pura mati, darah di bilah), lalu medis (telinga berdenging, sengatan dan alergi), lalu kehidupan tenaga medis (murid dokter, shift jaga, dokter bisa salah, peluit darurat, dokter keliling), lalu pertarungan dan ragdoll (kabur, jatuh dari ketinggian, kegelapan dan obor, mengikat tawanan, didorong dan bergantung di tepi), lalu patroli malam dan papan pengumuman, lalu suara (remaster suara blok, teriakan, sekarat), lalu penyusupan, lalu kehidupan desa, lalu catatan identitas medis, lalu jongkok dan tiarap, lalu lompat, memanjat, dan duduk, lalu villager hidup seperti manusia nyata (mulai dari simulasi bertingkat), lalu pengembara dan jaringan desa, lalu tim konstruksi, jalan, dan jembatan, lalu desa tumbuh jadi kota, lalu detail kehidupan sehari-hari, kehidupan lengkap, dan donasi, lalu kalender dunia dan desa bisa melupakan, lalu skin semua jenis villager, lalu rekap tombol dan HUD petunjuk tombol (dikerjakan paling akhir supaya semua tombol sudah ada).
- Bagian data dunia yang sudah lama dimainkan dirancang bersamaan dengan bagian villager, bukan ditambal di akhir.
- Sebelum mulai bagian villager, pengembara, konstruksi, dan kota, kirim dulu rancangan arsitektur dan perkiraan beban CPU dan memorinya ke aku. Tes dengan dunia yang punya banyak desa, termasuk loading awal dunia baru dan dunia lama, dan pastikan loading tidak bertambah lama.
- Setelah tiap bagian, laporkan apa yang sudah jadi, hasil tes, dan bagian yang masih terasa kaku.
- Setelah bagian di atas lolos tes, lanjutkan berurutan: paksa GPU per sistem dan log pemakaian lengkap dulu, lalu transportasi, laut, kerajinan, dan konflik antar desa, lalu kendaraan, kuda, dan perajinnya, lalu fisika suara dulu sampai stabil, baru voice chat buatan sendiri dengan akustik nyata, lalu dialog teks dan antarmuka paket suara bicara, lalu kehidupan yang nyambung dengan sistem tubuh, lalu lapisan biar terasa lebih hidup dan realistis, lalu tambahan kehidupan, medis, ragdoll, dan desa, lalu kerja dan ekonomi warga, lalu villager yang terus berkembang.
- Semua fitur di file ini memperluas sistem villager, sistem tubuh, dan ragdoll yang sudah ada, bukan sistem baru yang terpisah.
- Pertahankan batas waktu AI per tick dan benchmark 50, 200, dan 500 villager di tiap preset, termasuk di MSI GF63, setelah tiap bagian.
