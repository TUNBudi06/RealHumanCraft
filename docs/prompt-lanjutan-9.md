# Prompt lanjutan 9 (RealHumanCraft)

Ini lanjutan dari prompt lanjutan 8, karena lanjutan 8 sudah hampir penuh. Semua aturan di prompt sebelumnya tetap berlaku: tanpa HP (mati hanya karena sebab nyata), satu render untuk FPP dan TPP, tanpa shader pack, VRAM mod maksimal 2 GB, AI semua mob di Rust dua tingkat dengan Java sebagai penghubung tipis, batas tick target 8 ms dan maksimal 20 ms, semua item 3D dan beranimasi, semua fitur punya animasi lengkap dan halus, tidak ada unsur agama, tidak ada sistem suhu tubuh, dan pemain hanya berperan sebagai pengembara (tidak menikah, tidak punya anak, tidak jadi kepala desa atau warga resmi). Masukkan bagian di bawah ke sistem yang sudah ada di tahap yang paling cocok, jangan buat sistem kedua.

## AI kehidupan ala game dunia terbuka (1779 sampai 1878)

Pemilik mod ingin perilaku NPC yang dikenal dari game dunia terbuka besar (Red Dead Redemption 2, GTA V, dan yang sudah diperlihatkan untuk GTA VI) ada di RealHumanCraft, lengkap dan detail. Game itu hanya acuan rasa dan ide perilaku. Jangan menyalin nama, tokoh, dialog, aset, suara, animasi, atau kode dari game itu, dan tulis semua perilaku dengan cara sendiri.

Aturan untuk seluruh bagian ini:
- **Perluas, jangan dobel:** sebagian besar ide sudah punya dasar di prompt sebelumnya: arsitektur AI hidup di lanjutan 3 bagian 5 (identitas, kebutuhan, utility AI, jadwal, ingatan, hubungan, persepsi, emosi, bark, kegiatan kecil, kejadian emergen, dialog, kerumunan, tingkat simulasi, multithreading), kriminal dan hukum di lanjutan 3 nomor 59 sampai 67, pertarungan di lanjutan 3 nomor 56 sampai 103, perilaku kecil, persepsi, dan dialog teks di lanjutan 5, cara berpikir villager, bandit, dan revisi AI Rust di lanjutan 6, HUD dan tombol di lanjutan 7, serta suara, ekonomi, dan kelistrikan di lanjutan 8. Tiap nomor di bawah menyebut bagian yang diperluasnya. Tambahkan rinciannya ke modul itu.
- **Semua di Rust:** keputusan, ingatan, sinyal, dan simulasi berjalan di thread pekerja Rust. Java hanya mengirim snapshot dan menerapkan perintah, sesuai revisi AI Rust di lanjutan 6.
- **Animasi:** tiap perilaku punya animasi FPP dan TPP dari satu render, dengan transisi halus (1878).
- **Ikut tingkat AI:** tiap nomor aktif sesuai tingkat AI di bagian optimasi: T1 (dekat, AI penuh), T2 (menengah, lebih jarang), T3 (jauh, kasar), T4 (chunk tidak dimuat, statistik per desa).
- **Bisa dimatikan:** tiap kelompok A sampai M punya saklar config sendiri dan masuk menu pengaturan dalam game (1298).
- **Penyesuaian dari daftar:** "hari ibadah" dihapus karena tidak ada unsur agama. Polisi diganti penjaga desa dan kota. Senjata api tidak ada karena tidak ada mod senjata yang dipakai, jadi menodong memakai pedang, tombak, busur, atau crossbow. Telepon diganti telegraf kota dari lanjutan 8 dan telepon kabel sederhana yang baru ditambahkan di 1812.

### A. Rutinitas dan jadwal hidup (1779 sampai 1788)
Memperluas lapisan 4 (jadwal), 10 (kegiatan kecil), dan 14 (simulasi) di lanjutan 3 bagian 5, kalender dunia di lanjutan 5, dan siklus umur di lanjutan 6.

- **Jadwal harian penuh per orang (1779):** jadwal disimpan sebagai daftar blok waktu per villager (bangun, bersih diri, sarapan, berangkat, kerja, istirahat siang, pulang, makan malam, waktu bebas, ngobrol, tidur), dibuat dari templat per profesi, umur, dan tahap hidup, lalu digeser acak dan oleh sifat (yang rajin bangun lebih awal, pemalas telat). Blok bukan perintah kaku: utility AI tetap memilih, jadwal hanya menaikkan skor kegiatan yang cocok dengan jamnya. Jadwal berbeda per hari kalender (hari kerja, hari pasar, hari libur). Datanya ringkas, sekitar 24 sampai 40 blok per minggu dengan beberapa byte per blok (jam mulai, jenis kegiatan, ID tempat). Aktif di semua tingkat. Di T3 dan T4 jadwal dipakai untuk menghitung di mana villager berada dan apa hasil kerjanya per jam. Animasi: bangun dari kasur, meregangkan badan, cuci muka di baskom atau sumur, berpakaian, dan mengunci pintu saat berangkat.
- **Jadwal mingguan (1780):** tiap minggu kalender punya hari pasar (sudah ada), hari libur, hari bersih desa (kerja bakti menyapu jalan, membersihkan saluran, memperbaiki pagar, diatur dewan desa), dan hari belanja ke kota untuk warga yang tinggal dekat kota. Tidak ada hari ibadah. Desa yang berdekatan memakai hari pasar berbeda supaya pedagang keliling bisa berpindah. Hari khusus tampil di papan pengumuman dan diumumkan lewat pengeras suara desa (1604) kalau ada.
- **Rutinitas berubah karena cuaca (1781):** hujan menurunkan skor kerja di luar dan menaikkan skor berteduh dan kerja di dalam. Orang memakai caping, tudung, atau jas hujan 3D dari kulit atau kain berminyak (pakaian biasa, bukan penghangat tubuh), berlari kecil sambil menutup kepala saat hujan mendadak, mengangkat jemuran, dan menutup jendela. Jalanan sepi dan warung ramai. Saat badai petir semua masuk rumah dan penggembala menggiring ternak pulang. Kerja yang tertunda dikejar setelah hujan reda. Tidak ada efek dingin ke tubuh.
- **Rutinitas berubah karena musim (1782):** memperluas musim di kalender lanjutan 5. Musim tanam semua petani dan buruh musiman ke ladang sejak pagi buta, musim panen kerja lembur sampai gelap dengan obor dan gotong royong, musim dingin lebih banyak kerja di rumah (menenun, memperbaiki alat, mengawetkan makanan), dan anak sekolah libur di musim panen untuk membantu. Panjang siang tiap musim menggeser jam bangun dan tidur.
- **Kegiatan kecil di sela kerja (1783):** memperluas lapisan 10 dengan daftar kegiatan sela per profesi dan benda di sekitar: minum dari kendi, ngopi atau menghisap pipa di depan bengkel, menggaruk kepala, mengelap keringat dengan lengan atau kain, mengecek dan mengasah alat, mengikat ulang tali sepatu, meregangkan punggung, dan melamun memandang jauh. Dipilih saat rasa lelah atau bosan naik, dengan jeda supaya tidak berulang. Hanya di T1.
- **Tempat tetap dan tempat favorit (1784):** tempat nongkrong favorit yang sudah ada diperluas menjadi klaim tempat per benda: kursi di meja makan rumah, bangku di warung, pojok di kedai, batu di tepi sungai untuk memancing. Disimpan sebagai posisi blok di data villager. Kalau tempatnya sedang diduduki orang lain, dia menunggu, mencari tempat lain sambil menggerutu, atau meminta dengan sopan atau kasar sesuai sifat dan hubungan. Pemain yang sering duduk di kursi orang lain dikomentari. Kalau benda itu dihancurkan, ingatan kecil tercatat dan dia memilih tempat baru.
- **Perjalanan yang masuk akal (1785):** villager tidak pernah muncul atau berpindah tiba-tiba di depan pemain. Di T1 dan T2 dia berjalan sungguhan lewat pathfinding bertingkat. Di T3 dan T4 posisinya dihitung di sepanjang jalur kasar (graf jalan desa dan antar desa) dari waktu dan kecepatan, sehingga saat chunk dimuat dia muncul di titik yang masuk akal di jalan, bukan sudah di tujuan. Kemunculan saat chunk dimuat hanya di luar pandangan pemain atau di dalam bangunan. Perjalanan memakai jalan yang ada, berhenti di persimpangan, dan memakai jalan pintas yang sudah jadi jalan setapak.
- **NPC punya urusan sendiri (1786):** tiap villager punya satu sampai tiga tujuan harian yang bisa diamati (mengantar barang ke desa sebelah, menagih utang, mencari hewan hilang, membeli obat untuk anak, menemui pacar, memperbaiki atap), dibuat dari kebutuhan, anggaran rumah tangga, hubungan, dan kejadian. Tujuan tampil di mode observasi, dan pemain bisa tahu lewat dialog ("mau ke mana?") atau dengan mengamati tingkahnya. Tujuan yang gagal atau tertunda masuk ingatan dan dibawa ke hari berikutnya. Ini yang membuat tiap orang terasa seperti tokoh utama di ceritanya sendiri.
- **Jadwal terganggu kejadian (1787):** sinyal kejadian (bagian Sistem sinyal) bisa menyela rencana, misalnya melihat kebakaran, kecelakaan, perkelahian, atau orang jatuh. Rencana yang disela disimpan di tumpukan rencana dan dilanjutkan setelah kejadian selesai atau dia kehilangan minat, dengan langkah yang tersisa dicek ulang (misalnya warung ternyata sudah tutup). Kejadian besar (duka, luka sendiri) bisa membatalkan sisa hari.
- **Tidur yang nyata (1788):** jam tidur ikut umur (anak tidur awal dan tidur siang, lansia bangun pagi buta), profesi (penjaga malam tidur siang, tukang roti bangun dini hari), dan keadaan (begadang menjaga orang sakit, susah tidur setelah trauma, mabuk tertidur di mana saja). Kurang tidur masuk ke sistem tubuh dan persepsi lanjutan 5 (lambat, salah kerja, reaksi telat). Orang yang tidur bisa terbangun oleh sinyal suara sesuai kerasnya dan dalamnya tidur. Animasi: menguap, mematikan lilin atau lampu (saklar lanjutan 8), mengunci pintu, berbaring, berbalik badan, mendengkur, dan terbangun kaget.

### B. Menyapa dan interaksi dengan pemain (1789 sampai 1798)
Memperluas lapisan 12 (dialog) di lanjutan 3, dialog teks dan menyapa di lanjutan 5, dan tombol yang berubah sesuai keadaan serta scroll aksi (1292) di lanjutan 7.

- **Tombol sapa (1789):** aksi sapa di tombol interaksi saat melihat villager dalam sekitar 6 blok, tanpa membuka menu. Pemain melambai, mengangguk, atau mengangkat tangan (animasi dipilih otomatis dari jarak, sedang berlari, atau sedang membawa barang), dan villager membalas dengan sapaan pendek (bubble teks dan suara bukan kata yang sudah ada) sesuai hubungan, suasana hati, reputasi, dan jam. Sapaan menaikkan hubungan sedikit dengan batas harian supaya tidak bisa diulang-ulang untuk farming. Kalau pemain bicara lewat voice chat ke arah villager dalam jarak dengar, itu juga dihitung sapaan (cukup dari adanya suara, tanpa STT).
- **Ejek atau tantang (1790):** aksi kedua di tombol yang sama lewat scroll. Villager bereaksi sesuai sifat emosi dan keberanian: mengabaikan, balas mengejek, menantang adu tinju (memakai duel nomor 91 lanjutan 3 dengan tangan kosong), atau lapor penjaga kalau ejekan berulang (mengganggu ketertiban, denda kecil). Mengejek anak, lansia, atau orang cacat menurunkan reputasi lebih banyak dan bisa ditegur warga lain. Animasi: menunjuk, tertawa mengejek, mendorong dada.
- **Menenangkan (1791):** aksi untuk orang yang marah atau panik: pemain mengangkat dua telapak tangan dan bicara pelan. Peluang berhasil dari hubungan, reputasi, keadaan pemain (berdarah atau memegang senjata menurunkan peluang), dan seberapa tinggi emosinya. Kalau berhasil, emosinya turun, perkelahian batal, dan orang panik berhenti lari dan bisa ditanya. Kalau gagal, dia makin marah atau makin takut. Dipakai juga untuk hewan yang ketakutan dan kuda yang kaget (1854). Tetua, orang tua, dan sahabat juga memakai aksi ini ke sesama villager.
- **Ancam dan todong (1792):** memperluas nomor 84 lanjutan 3. Pemain membidik dengan busur atau crossbow, atau mengacungkan pedang atau tombak ke orang dalam jarak dekat sambil menahan tombol. Reaksinya dari sifat, jumlah teman di sekitar, dan keadaan tubuh: mengangkat tangan, berlutut memohon, menyerahkan dompet atau barang, kabur zig-zag, atau melawan. Selama menodong pemain bisa memberi perintah singkat (serahkan barang, buka pintu, diam, pergi). Menodong memancarkan sinyal ancaman yang memancing saksi dan penjaga, tercatat sebagai kejahatan kalau terlihat, dan diingat korban sangat kuat. Penjaga juga memakai todong untuk menangkap.
- **Mengingat sapaan (1793):** ingatan sosial menyimpan penghitung sapaan, ejekan, dan pertolongan per orang sebagai angka kecil yang pudar pelan. Yang sering disapa menyapa duluan, memanggil nama pemain, dan mengajak mampir. Yang sering diejek bersikap dingin, pura-pura tidak melihat, atau balas menyindir. Masuk ke lapisan hubungan yang ada, bukan sistem baru.
- **Interaksi dengan hewan (1794):** aksi kontekstual ke hewan peliharaan dan ternak: membelai, memuji, memarahi, memberi isyarat diam, dan mengamati (pemain berjongkok melihat). Hewan bereaksi (ekor bergoyang, menunduk, kabur, mendekat), dan ingatan hewan (1856) mencatatnya. Aba-aba ke anjing gembala memakai sistem penggembala di lanjutan 8. Villager juga membelai hewan desa saat lewat.
- **Menu kontekstual (1795):** satu tombol membuka roda pilihan kecil yang isinya ditentukan profesi, keadaan, dan tempat: pedagang (lihat barang, tawar, jual), dokter (periksa, minta obat, bayar), penjaga (lapor, tanya buronan, bayar denda), pemandu (sewa), pemilik penginapan (sewa kamar), dan siapa pun (sapa, tanya kabar, tanya arah, ajak jalan, beri barang). Ini memperluas HUD tombol dinamis lanjutan 7 dan dialog teks lanjutan 5, bukan menu terpisah. Pilihan yang sedang tidak bisa (dokter sedang mengoperasi) tampil redup dengan alasannya.
- **Bicara saat jalan bareng (1796):** villager yang diajak ikut, atau yang disewa (pemandu, pengawal), berjalan di samping pemain dengan kecepatan yang disamakan (steering menjaga jarak sekitar 1,2 blok di sisi), mengobrol potongan dialog dari kejadian dan ingatan nyata, berhenti bicara dan menoleh saat pemain berhenti, lanjut saat jalan lagi, dan diam saat ada bahaya. Kalau pemain terlalu jauh, obrolan putus dan dia memanggil supaya ditunggu.
- **Bertanya arah (1797):** pemain bisa menanyakan desa, rumah seseorang (alamat 1610), tempat kerja, atau orang. Villager menjawab dari ingatan tempatnya: menunjuk dengan tangan ke arah yang benar (IK lengan ke arah tujuan), menyebut belokan, atau mengaku tidak tahu. Orang yang jarang bepergian bisa salah, dan pembohong atau orang yang benci pemain bisa sengaja menyesatkan. Jawaban menambah tempat ke peta pemain sebagai belum pasti (peta wilayah 1603).
- **Menolak bicara (1798):** villager menolak dialog kalau sedang sibuk penting (mengoperasi, memadamkan api, mengejar maling), takut atau benci pada pemain, berduka berat, atau pemain sedang berdarah dan memegang senjata. Animasi: mengangkat tangan menolak, memalingkan muka, mempercepat langkah, menutup pintu. Pemain bisa mencoba lagi nanti, dan desakan berulang menurunkan hubungan.

### C. Kesadaran dan reaksi terhadap pemain (1799 sampai 1808)
Memperluas lapisan 7 (persepsi) dan 9 (bark) di lanjutan 3, perilaku kecil, persepsi, kebersihan, dan reaksi ke tubuh pemain di lanjutan 5, dan menebak niat orang lain di lanjutan 6.

- **Menyadari orang yang terlalu dekat (1799):** tiap villager punya radius ruang pribadi (0,8 sampai 2 blok, dari sifat, kebiasaan desa, dan hubungan). Orang asing atau pemain yang berdiri di dalamnya lebih dari beberapa detik menaikkan rasa risih bertahap: melirik, mundur, bertanya ada perlu apa, menyuruh menjauh, lalu marah atau memanggil penjaga. Di keramaian (pasar, antrean) radiusnya mengecil. Dihitung dari jarak di spatial hash, sangat murah.
- **Menyadari dikuping (1800):** dua villager yang mengobrol (obrolan antar villager lanjutan 5) mengecek orang yang berdiri dekat tanpa ikut bicara. Kalau topiknya pribadi atau gosip, mereka merendahkan suara (jangkauan sinyal suara obrolan turun), berhenti bicara, menoleh, atau mengusir halus. Pemain yang mengendap dan tidak terlihat bisa menguping penuh dan mendapat kabar atau gosip itu di jurnal, sesuai penyusupan lanjutan 5.
- **Reaksi ke pakaian (1801):** penampilan pemain dinilai dari data tubuh dan pakaian: noda darah di baju (lanjutan 4), lumpur, basah kuyup, robek, zirah penuh di desa yang damai, topeng atau tudung, dan senjata yang terlihat di punggung atau pinggang. Hasilnya angka kesan yang dipakai menebak niat (lanjutan 6): curiga, takut, bertanya, menawarkan baju, atau dokter mendekat. Baju bagus dan rapi membuat pedagang lebih ramah tapi menaikkan harga tawaran pertama.
- **Reaksi ke bau dan kebersihan (1802):** memakai kebersihan dan bau tubuh di lanjutan 5, tanpa sistem suhu. Pemain yang lama tidak mandi, atau berbau darah, bangkai, asap, atau kotoran ternak, punya radius bau. Villager di dalam radius menutup hidung, menjauh, berkomentar, menolak duduk semeja, dan pemilik penginapan menyarankan mandi. Hewan buruan mencium dari jauh (1852). Mandi, ganti baju, dan sabun mengurangi bau.
- **Reaksi ke senjata terhunus (1803):** memegang senjata di tangan (tidak disarungkan) di tempat ramai memancarkan sinyal ancaman ringan tiap detik. Orang di sekitar melirik, menjauh pelan-pelan, menarik anaknya, pedagang menutup sebagian lapak, dan penjaga mendekat lalu meminta senjata disarungkan. Menyarungkan senjata (animasi ganti senjata nomor 103 lanjutan 3) menghentikan sinyal. Alat kerja (cangkul, kapak kerja, sekop) tidak dihitung kecuali diacungkan ke orang.
- **Reaksi ke mayat (1804):** penemu mayat bereaksi dari sifat dan hubungan: menjerit (sinyal teriakan), lari, mendekat dan memeriksa nadi (nomor 109 lanjutan 3), menutupi dengan kain, memanggil keluarga, atau lapor ke penjaga dan dokter untuk pemeriksaan mayat (lanjutan 6). Mayat orang yang dikenal memicu duka. Mayat yang dibiarkan lama menimbulkan bau dan kerumunan. Mayat zombie ditangani lain (jijik, dibakar).
- **Reaksi ke luka pemain (1805):** villager membaca keadaan tubuh pemain yang terlihat (pincang, berdarah, tangan diperban, anggota hilang, pucat). Yang peduli menawarkan bantuan, memberi perban, memanggil dokter, atau memapah ke klinik, yang jijik menjauh, dan anak kecil bertanya polos (disatukan dengan reaksi ke cacat di lanjutan 5). Luka parah memancarkan sinyal butuh tolong yang menarik relawan penolong (1358).
- **Reaksi ke perilaku aneh (1806):** memperluas reaksi ke pemain yang aneh di lanjutan 5 dengan penghitung keanehan per tempat: melompat terus, berlari di dalam rumah, masuk rumah tanpa izin, membuka peti orang, naik ke atap, menggali di halaman orang, atau menumpuk blok di jalan. Tuan rumah menegur, mengusir, memanggil penjaga, atau menutup pintu. Masuk rumah orang tanpa izin di malam hari dianggap mau mencuri.
- **Reaksi ke kendaraan (1807):** memacu kuda atau pedati di jalan desa membuat warga minggir, melompat menghindar, dan memaki, dan penjaga menegur atau mendenda. Menabrak orang (nomor 74 lanjutan 3) memicu pengejaran dan laporan. Kuda yang ditambat sembarangan di depan toko dikomentari. Pengendara villager juga memperlambat di dalam desa.
- **Tatapan dan lirikan (1808):** sistem arah kepala dan mata dengan urutan prioritas: orang yang sedang bicara dengannya, suara keras, orang asing, orang berdarah, pemain terkenal (1823), hewan. Orang melirik sebentar yang lewat, menatap lama yang aneh atau terkenal, dan memalingkan muka dari orang yang dibenci. Hanya di T1, target dipilih tiap 5 sampai 10 tick, dan putaran kepala dihaluskan di client.

### D. Saksi, laporan, dan hukum (1809 sampai 1818)
Memperluas kriminal dan hukum nomor 59 sampai 67 dan jalur penyelidikan nomor 184 di lanjutan 3, pengadilan desa di lanjutan 5, pemeriksaan mayat (1086) di lanjutan 6, dan cukai serta pemeriksaan (1599) di lanjutan 8.

- **Saksi kejahatan (1809):** memperluas saksi mata nomor 62. Saksi membuat catatan saksi berisi ID pelaku kalau dia kenal, atau ciri-ciri kalau tidak (warna baju utama, topeng atau tudung, tinggi badan, senjata, kuda), ditambah tempat, waktu, arah kabur, dan tingkat yakin. Tingkat yakin dihitung dari jarak, cahaya, cuaca, lama melihat, dan keadaan saksi (mabuk, mengantuk, penglihatan kabur). Catatan memudar seiring waktu, dan ciri yang detail hilang lebih dulu.
- **Lari melapor (1810):** saksi benar-benar berjalan atau berlari ke penjaga, pos jaga, atau kantor desa terdekat lewat pathfinding, dan laporan baru ada saat dia sampai dan bicara. Di jalan dia bisa berteriak (sinyal yang membuat penjaga terdekat datang lebih cepat), bercerita ke warga lain yang ikut melapor, atau dihadang pelaku. Di T4 laporan dihitung dari perkiraan waktu tempuh.
- **Mencegah saksi melapor (1811):** pemain bisa mengejar dan menahan saksi (kunci, cekik, atau ikat dari nomor 62 dan 96 lanjutan 3, tanpa harus membunuh), menyuap dengan perak (peluang dari sifat jujur), mengancam (lebih mudah ke penakut), membujuk (lebih mudah kalau hubungannya baik), atau membunuh (yang bisa membuat saksi baru kalau ada yang melihat). Saksi yang disuap bisa berubah pikiran belakangan dan tetap melapor, memakai marah yang dipendam nomor 125. Penjaga juga bisa menekan saksi yang ketahuan berbohong.
- **Laporan cepat di kota maju (1812):** kota yang punya telegraf (lanjutan 8) atau telepon kabel mengirim laporan ke pos lain hampir seketika. Telepon kabel adalah alat baru yang sederhana: pesawat telepon 3D di pos jaga, kantor desa, klinik, dan rumah orang kaya, tersambung kabel ke sentral kecil yang dijaga operator villager, dan butuh listrik desa (lanjutan 8). Saksi menelepon dari tempat terdekat yang punya pesawat, jadi penjaga di gerbang lain langsung siaga. Kabel putus atau listrik padam memutus jalur ini, dan memutus kabel dengan sengaja adalah kejahatan. Desa tanpa listrik tetap memakai pelari dan kurir. Animasi: memutar engkol atau tombol, bicara di gagang, operator menyambung colokan di papan sentral.
- **Ciri-ciri pelaku (1813):** penjaga mencari dengan mencocokkan ciri di catatan saksi ke orang yang dia lihat. Pemain bisa ganti baju, melepas atau memakai topeng (nomor 63), membersihkan darah, ganti kuda, atau bersembunyi sampai pencarian mereda. Ciri khas dari sistem tubuh (bekas luka, anggota hilang, pincang, perban) tidak bisa disamarkan dan menaikkan peluang dikenali. Pencarian punya area yang melebar dari tempat pelaku terakhir terlihat dan menyempit lagi saat ada laporan baru.
- **Hadiah kepala dan poster buronan (1814):** memperluas nomor 64. Poster 3D di papan pengumuman memuat sketsa wajah yang dibangkitkan dari ciri di catatan saksi (warna baju, rambut, topeng, makin yakin saksinya makin mirip), besar hadiah dari kas desa atau dewan wilayah, dan daftar kejahatannya. Pemburu hadiah adalah profesi villager baru yang berkeliling antar desa, membaca poster, melacak lewat kabar dan informan (1157), dan bekerja dalam kelompok kecil, lebih suka menangkap hidup-hidup karena hadiahnya lebih besar. Poster menyebar ke desa lain lewat kurir dan karavan. Pemain pengembara juga bisa jadi pemburu hadiah untuk bandit dan villager buronan.
- **Daerah siaga (1815):** setelah kejahatan berat, desa naik ke tingkat siaga selama beberapa hari: patroli penjaga lebih banyak dengan rute yang berubah, gerbang memeriksa lebih ketat (memakai pemeriksaan 1599), warga curiga ke orang asing, toko tutup lebih awal, dan anak dilarang keluar malam. Siaga turun pelan-pelan. Tingkatnya terlihat di papan pengumuman, pengumuman pengeras suara, dan judul nama desa di HUD saat masuk wilayah.
- **Bayar denda (1816):** kantor desa atau pos jaga menerima pembayaran denda dengan nota bernomor (aturan ekonomi multiplayer). Denda menghapus status buronan untuk kejahatan ringan dan sedang di wilayah itu, poster dicopot, dan siaga turun. Kejahatan berat (membunuh warga) tidak bisa didenda dan harus lewat pengadilan desa (lanjutan 5) atau kabur ke wilayah lain. Uang denda masuk kas desa dan ikut berputar (lanjutan 8).
- **Saksi bohong atau salah ingat (1817):** catatan saksi bisa salah karena yakinnya rendah (salah warna baju, salah orang yang mirip), sengaja dipalsukan (saksi benci orang tertentu, pelaku asli menuduh orang lain, bandit memfitnah), atau berubah lewat gosip. Orang yang dituduh salah bisa ditangkap, dan pemain bisa membersihkan namanya atau nama orang lain dengan bukti (saksi lain, hasil pemeriksaan mayat, barang curian bertanda nomor 61). Penuduh palsu yang ketahuan ikut dihukum.
- **Penyelidikan (1818):** memperluas jalur penyelidikan nomor 184. Penjaga menjalankan rencana bertahap: datang ke tempat kejadian, memeriksa darah, jejak kaki di tanah basah atau salju, cap tangan berdarah (lanjutan 4), senjata yang tertinggal, dan panah yang menancap, bertanya ke warga sekitar dan mengambil catatan saksi mereka, mengikuti jejak sampai beberapa ratus blok, dan memanggil dokter untuk mayat. Hasilnya kesimpulan dengan tingkat yakin yang bisa salah, ditulis di buku catatan penjaga yang bisa dibaca pemain. Di T1 dan T2 terlihat dengan animasi (berjongkok melihat jejak, menunjuk, mencatat), di T4 dihitung sebagai peluang.

### E. Reputasi dan kehormatan (1819 sampai 1824)
Memperluas reputasi per desa dan sistem kabar di lanjutan 3, menyapa dan mengenali di lanjutan 5, dan penyeimbang ekonomi di lanjutan 6.

- **Kehormatan atau nama baik (1819):** reputasi per desa dipecah jadi dua sumbu: kehormatan (baik sampai jahat) dan ketenaran (tidak dikenal sampai terkenal). Tindakan yang dilihat saksi menggeser kehormatan dengan bobot yang bisa diatur di config (menolong orang kecil, membunuh warga besar sekali), dan ketenaran naik dari tindakan besar apa pun. Reputasi wilayah di dewan wilayah adalah rata-rata berbobot desa-desanya. Tindakan yang tidak dilihat siapa pun tidak dihitung, kecuali terbongkar belakangan. Di jurnal pemain tampil sebagai kata (dihormati, disegani, dicurigai, dibenci), angka hanya di mode debug.
- **Efek reputasi ke harga (1820):** pengali harga dari kehormatan dan hubungan pribadi. Yang terhormat dapat diskon kecil dan ditawari barang langka, yang dibenci dimahalkan, ditolak, atau hanya dilayani pasar gelap. Batas pengalinya di config dan ikut keseimbangan ekonomi lanjutan 6 supaya harga tidak rusak.
- **Efek reputasi ke sapaan (1821):** templat sapaan dipilih dari kehormatan dan ketenaran: menyapa duluan sambil menunduk hormat, mengangkat topi, menyindir, meludah ke tanah, memaki, atau menyuruh anaknya masuk rumah. Satu sistem dengan 1789 dan 1793.
- **Reputasi menyebar lewat gosip (1822):** tiap tindakan besar menjadi item kabar dengan kekuatan tertentu, lalu menyebar lewat obrolan, pedagang, karavan, pengembara, tamu penginapan (1576), dan informan, dengan kemungkinan dilebih-lebihkan atau salah orang. Desa jauh tahu belakangan dan mungkin dengan versi yang sudah berubah. Memakai sistem kabar yang ada.
- **Dikenali dari jauh (1823):** pemain yang terkenal dikenali dari jarak lebih jauh: disoraki, diikuti anak-anak, didatangi orang yang minta bantuan atau pekerjaan, ditantang pemuda yang ingin ikut terkenal, atau dihindari. Ketenaran jahat memancing pemburu hadiah dan penjaga. Penyamaran memperpendek jarak dikenali.
- **Kebaikan kecil dihitung (1824):** daftar kebaikan kecil berbobot kecil dengan batas harian: menolong orang jatuh, mengembalikan barang hilang (barang bertanda pemilik), memberi makan pengemis, membantu mengangkat karung, menuntun anak tersesat pulang, memadamkan api kecil. Dihitung hanya kalau dilihat orang atau diceritakan penerimanya.

### F. Kejadian acak di jalan (1825 sampai 1834)
Memperluas perampok jalanan nomor 66 di lanjutan 3, pengembara dan jaringan desa di lanjutan 5, sistem dunia yang jalan sendiri dan bandit (1154) di lanjutan 6.

- **Pembuat kejadian jalan (dasar untuk 1825 sampai 1834):** modul Rust yang memilih kejadian di jalan dan alam dekat pemain dari wilayah, jam, cuaca, musim, dan keadaan dunia (banyak bandit, kemarau, wabah, perang antar desa). Tiap kejadian dibangun dari NPC, hewan, dan benda sungguhan yang memakai AI biasa, bukan adegan berskrip yang membeku, jadi hasilnya bisa berubah sesuai tindakan pemain. Ada jeda antar kejadian, batas jumlah kejadian aktif per pemain, dan kejadian tidak muncul di depan mata pemain. Daftar kejadian dan peluangnya ada di file JSON supaya bisa ditambah lewat datapack. Kejadian yang tidak didatangi pemain selesai sendiri secara kasar (karavan yang dirampok kehilangan barang, orang terluka ditolong atau mati) dan hasilnya masuk kabar.
- **Orang minta tolong di jalan (1825):** variasi yang memakai sistem tubuh: kaki patah karena jatuh dari kuda, digigit serigala atau laba-laba, tersengat lebah, pedati dengan roda patah (bisa diperbaiki dengan alat tukang), orang tersesat yang minta diantar (memakai peta 1603), atau orang yang kehabisan air. Menolong memberi perak, kebaikan kecil, ingatan kuat, dan kemungkinan pertemuan ulang (1834).
- **Jebakan pura-pura minta tolong (1826):** sebagian orang yang minta tolong adalah bandit yang menyergap orang yang berhenti. Tandanya bisa dibaca kalau pemain teliti: luka tidak cocok dengan cerita atau darahnya tidak mengalir, jejak banyak kaki di semak, kuda tertambat di balik pohon, burung dan serangga di sekitar diam (suara alam 1619). Villager penolong juga bisa jadi korban jebakan, dan kabarnya membuat warga lebih curiga.
- **Perampokan di jalan (1827):** pedagang atau karavan dicegat bandit. Pemain bisa menolong (karavan berterima kasih, diskon di desa tujuan, kabar baik), mengabaikan, atau ikut merampok (reputasi turun dan jadi buronan kalau ada saksi yang selamat). Barang yang hilang mengurangi stok desa tujuan, sesuai pedagang antar desa di lanjutan 3.
- **Tahanan kabur (1828):** tahanan dari penjara desa kabur dengan tangan masih terikat (pose diikat di lanjutan 8), dan penjaga mengejar sambil meniup peluit. Pemain bisa membantu menangkap untuk upah atau malah membebaskannya dengan memotong tali (kejahatan kalau terlihat). Tahanan yang lolos bisa bergabung dengan bandit.
- **Perkelahian warga (1829):** dua villager bertengkar lalu adu tinju di jalan (tangan kosong nomor 69 lanjutan 3) karena utang, cemburu, ejekan, atau mabuk. Pemain bisa melerai dengan aksi menenangkan atau memisahkan secara fisik lewat grappling, atau hanya menonton bersama kerumunan penasaran (nomor 113). Yang kalah bisa terluka dan perlu ditolong.
- **Orang mabuk (1830):** memakai sistem mabuk di tubuh: jalan sempoyongan lewat keseimbangan active ragdoll, menyanyi keras, muntah, mengajak berkelahi, kehilangan dompet, atau tertidur di jalan. Pemain bisa menuntunnya pulang (kebaikan kecil) atau mencopet dompetnya (kejahatan). Orang mabuk lebih mudah jatuh ke sumur atau sungai (lanjutan 6).
- **Kecelakaan pedati atau kuda (1831):** pedati terbalik di tikungan atau turunan licin (fisika kendaraan lanjutan 5), kuda lepas dan mengamuk, atau orang tertimpa muatan, semuanya dengan ragdoll dan luka nyata. Muatan yang tumpah bisa dijarah warga yang lewat, dan pemilik ingat siapa yang membantu dan siapa yang mengambil.
- **Pengembara dan pedagang keliling (1832):** orang asing yang lewat dengan kabar dari desa jauh (mengisi peta pemain), barang yang jarang ada di desa, atau tawaran kerja (mengawal, mengantar surat, mencari barang). Mereka menginap di penginapan atau berkemah di jalan, dan bisa dirampok atau terluka seperti siapa pun.
- **Orang yang mengikuti pemain (1833):** penggemar dari pemain yang terkenal, pengemis yang berharap diberi, mata-mata bandit (1157), atau pemburu hadiah. Mereka membuntuti dari jarak tertentu, berhenti saat pemain berhenti, dan bersembunyi atau pura-pura sibuk saat dilihat. Pemain bisa menyadarinya dari lirikan dan suara langkah di belakang (subtitle 1297), lalu menghadapi, mengusir, atau menangkapnya.
- **Pertemuan ulang (1834):** orang yang pernah ditolong atau dirugikan pemain bisa muncul lagi beberapa hari kemudian, sungguhan dan bukan dibuat ulang, karena AI-nya memilih rute yang lewat dekat pemain kalau ingatannya kuat. Yang ditolong membalas budi (hadiah, kabar penting, ikut membela saat pemain diserang). Yang dirugikan membalas (menolak menolong, melapor, menyewa orang).

### G. Kelompok dan geng (1835 sampai 1841)
Memperluas kelompok bandit (1154) dan tentara bayaran (1155) di lanjutan 6, kerja kelompok di revisi AI Rust lanjutan 6, dan balas dendam nomor 67 di lanjutan 3.

- **Kelompok bergerak bersama (1835):** struktur kelompok di ECS dengan pemimpin dan anggota, dipakai keluarga, rombongan kerja, karavan, patroli, dan bandit. Formasi jalan mengikuti lebar jalan (berbaris di jalan sempit, berdampingan di jalan lebar, anak dan lansia di tengah), kecepatan menyesuaikan anggota paling lambat (lansia, pincang, membawa beban), dan kelompok menunggu yang tertinggal. Pathfinding hanya dihitung untuk pemimpin, dan anggota mengikuti dengan jarak relatif, jadi jauh lebih hemat CPU.
- **Formasi dan peran dalam geng (1836):** tiap anggota geng punya peran: pemimpin, pengintai, pemanah, petarung, penjaga kuda dan markas, juru masak. Saat menyergap, pengintai memberi tanda dengan siulan atau isyarat tangan (sinyal), pemanah naik ke tempat tinggi, petarung maju, dan penjaga kuda bersiap untuk kabur. Peran dipilih dari keahlian dan sifat, dan bisa diganti kalau anggotanya mati.
- **Kemah geng yang hidup (1837):** memperluas markas bandit. Kemah punya jadwal sendiri: jaga bergiliran, memasak di api unggun, mengasah dan memperbaiki senjata, membagi jarahan, bercerita dan bernyanyi di api unggun, tidur di tenda, dan merawat anggota yang terluka dengan pengetahuan medis seadanya. Pemain bisa mengintai dari jauh untuk memilih waktu menyerang (saat banyak yang tidur atau pergi merampok). Kemah pindah kalau lokasinya ketahuan atau sering diserang.
- **Wilayah geng (1838):** geng menguasai area tertentu yang tercatat sebagai kumpulan chunk, dengan pos jaga di batasnya dan tanda peringatan (kain warna di tiang, tulang hewan, papan coretan). Orang yang masuk diperingatkan dulu dengan teriakan, lalu diserang kalau terus masuk. Pedagang dan pemain bisa membayar uang lewat supaya aman (pemerasan). Wilayah melebar atau menyusut sesuai menang kalahnya geng, dan tampil di peta pemain kalau sudah diketahui.
- **Moral kelompok (1839):** tiap kelompok punya nilai moral dari jumlah anggota yang masih bisa bertarung, banyaknya luka, keadaan pemimpin, dan siapa yang unggul. Kalau pemimpinnya jatuh, moral turun tajam: anggota ragu, mundur, menyerah (nomor 83 lanjutan 3), atau kabur tercerai-berai. Pemimpin baru bisa muncul lewat perebutan kepemimpinan yang sudah ada.
- **Balas dendam geng (1840):** geng mencatat siapa yang membunuh anggotanya, lalu mengirim regu ke jalan atau desa tempat pelaku sering terlihat, memasang hadiah sendiri, atau menyerang desa yang membantu pelaku. Dendam memudar kalau geng bubar, berganti pemimpin, atau sudah terbalas.
- **Rekrut dan pengkhianatan (1841):** villager miskin, diusir, atau buronan bisa direkrut geng. Anggota yang tidak puas (bagian jarahan kecil, pemimpin kejam) bisa keluar, pindah geng, melapor ke penjaga demi ampunan, atau membunuh pemimpinnya. Pemain bisa membujuk anggota supaya berkhianat lewat dialog atau perak, dan mata-mata di dalam geng memakai informan (1157).

### H. Pertarungan dan bertahan hidup (1842 sampai 1850)
Memperluas pertarungan nomor 56 sampai 103 di lanjutan 3, mode bertarung otomatis gaya Mo' Bends di lanjutan 4, pura-pura mati di lanjutan 5, tanpa HP dan daftar gerakan bertarung per senjata di lanjutan 6, dan perilaku per mob di revisi AI Rust lanjutan 6. Semua luka tetap dari sistem tubuh, tidak ada HP.

- **Berlindung yang pintar (1842):** AI menilai titik berlindung dari raycast ke arah ancaman: tembok, pohon, gerobak, batu, pintu, tumpukan karung. Tiap titik dinilai dari tinggi, bahan (kayu bisa tembus panah berat atau hancur), jarak ke musuh, dan jalur kabur. Terhadap pemanah, skeleton, dan crossbow pillager, orang berlindung dan mengintip lalu membalas. Kalau pelindungnya hancur atau musuh memutar, dia pindah. Dalam jarak dekat dia menjaga pohon atau meja di antara dirinya dan lawan yang lebih besar. Titik berlindung di sekitar desa disimpan di cache per chunk supaya tidak dihitung ulang terus.
- **Mengepung (1843):** perencana kelompok membagi peran: penahan di depan, pengapit di samping, dan satu atau dua memutar ke belakang, memanfaatkan aturan dikepung nomor 89. Dipakai penjaga, tentara bayaran, pillager, dan bandit. Gerombolan zombie tidak memakai ini karena mereka mengalir sebagai kawanan, sesuai revisi AI Rust.
- **Menyerah (1844):** memperluas nomor 83. Keputusan menyerah dihitung dari moral kelompok (1839), luka (pendarahan, tulang patah, napas), jumlah teman yang masih berdiri, dan sifat. Animasi melempar senjata, berlutut, dan mengangkat tangan. Pemain dan penjaga bisa menerima, mengikat, atau mengabaikan. Orang licik bisa pura-pura menyerah lalu menyerang saat didekati, dan itu diingat semua yang melihat.
- **Pura-pura mati atau kabur diam-diam (1845):** memperluas nomor 4 lanjutan 5. Musuh yang terluka merangkak menjauh meninggalkan jejak darah, atau diam di ragdoll menunggu kesempatan. Pemain bisa memeriksa nadi untuk tahu, dan jejak darah bisa diikuti.
- **Menolong teman yang jatuh (1846):** anggota kelompok yang terluka diseret ke tempat aman (menyeret tubuh yang sudah ada), ditekan lukanya, dibalut cepat, atau dipanggul (nomor 105), dengan risiko kena serangan selama menolong. Kelompok besar punya satu orang yang tugasnya merawat. Keputusan menolong ikut kepedulian, hubungan dengan korban, dan bahaya saat itu.
- **Berteriak memberi tahu (1847):** teriakan pendek antar anggota sebagai sinyal: musuh terlihat (dengan arah), isi ulang panah atau ganti senjata, tolong, mundur, kepung. Teriakan memakai suara bukan kata dan bubble di mod utama, atau suara dari paket suara kalau dipasang. Musuh juga mendengarnya dan bisa memanfaatkannya. Pemain bisa memberi teriakan yang sama ke pengikut atau pengawal sewaan.
- **Ketakutan dan panik (1848):** warga biasa yang terjebak pertarungan merunduk, menutup kepala, lari zig-zag menjauh dari sumber suara, masuk rumah dan mengunci pintu, bersembunyi di bawah meja, atau menarik anaknya. Sebagian membeku di tempat. Panik menular lewat emosi (lapisan 8) dan kerumunan (1869).
- **Kehabisan amunisi dan tenaga (1849):** jumlah panah dihitung nyata di tabung. Kalau habis, pemanah ganti ke pedang atau pisau, mundur memungut panah yang tertancap, atau minta dari teman. Stamina rendah (nomor 60 dan 90) membuat orang mundur sebentar untuk mengatur napas, dengan animasi terengah dan bertumpu di lutut.
- **Menilai lawan (1850):** AI memperkirakan kekuatan lawan dari yang terlihat: zirah, senjata, ukuran tubuh, luka yang terlihat, ketenaran (1823), dan jumlah. Orang menghindari lawan yang jelas lebih kuat kecuali terpaksa (keluarganya terancam, terpojok, atau sangat pemberani). Perkiraan bisa salah, misalnya pemain berzirah lusuh yang ternyata jago.

### I. Hewan (1851 sampai 1856)
Memperluas hewan vanilla tambahan di lanjutan 7, AI hewan tingkat port di revisi AI Rust lanjutan 6, aturan kuda vanilla dengan penyesuaian kecil di lanjutan 5, dan penggembala lengkap di lanjutan 8. Hewan tetap memakai AI tingkat port yang setia pada vanilla. Perilaku di bawah adalah lapisan kecil di atasnya yang bisa dimatikan per jenis di config, dan tidak mengubah spawn atau cara main vanilla yang besar.

- **Hewan liar dengan rantai makanan (1851):** pemangsa vanilla benar-benar berburu sesuai lapar: serigala mengejar domba, kelinci, dan rubah, rubah mencuri ayam dan memakan buah beri, beruang kutub menangkap ikan di air, dan kucing liar mengejar ayam. Mangsa yang tertangkap mati dengan sistem tubuh (luka gigitan, darah) dan bangkainya didatangi pemakan bangkai (serigala lain, rubah, dan mob dari mod hewan lain lewat tag). Pemangsa yang kenyang tidur atau berbaring. Jumlah perburuan dibatasi supaya populasi tidak habis, dan ikut penyeimbang di lanjutan 6.
- **Hewan takut bau dan suara (1852):** hewan buruan mendengar langkah lewat sinyal suara (lari lebih berisik dari mengendap, zirah besi berisik), mencium bau pemain (1802) dan bau darah dari jarak lebih jauh kalau angin ke arah mereka (kalau sistem angin ada), dan kabur sebelum terlihat. Hewan yang kabur memancarkan sinyal yang membuat kawanannya ikut kabur.
- **Hewan peliharaan mengikuti pemiliknya (1853):** anjing dan kucing milik villager mengikuti pemiliknya ke tempat kerja, menunggu di luar, tidur di dekat rumah, menggonggong ke orang asing dan zombie (sinyal), dan membela pemiliknya saat diserang. Anjing yang pemiliknya meninggal menunggu di rumah atau makamnya dan pelan-pelan diadopsi warga lain.
- **Kuda yang bisa kaget (1854):** tetap kuda vanilla dengan penyesuaian kecil, tanpa sistem ras atau ikatan khusus. Satu nilai kepekaan kaget acak per kuda membuat kuda takut serigala, zombie, api, ledakan, dan petir. Kuda yang kaget berdiri dengan kaki depan terangkat dan bisa menjatuhkan penunggangnya (jatuh dari kuda nomor 73 lanjutan 3), atau lari. Penunggang bisa menenangkan dengan aksi 1791.
- **Hewan ternak dengan rutinitas (1855):** ternak keluar kandang pagi, digiring ke padang, minum di kolam atau sungai, pulang sore, bersuara minta makan saat lapar, dan menunggu di gerbang kandang. Memakai penggembala, menghitung ternak, dan padang bergilir di lanjutan 8.
- **Hewan yang ingat (1856):** tiap hewan menyimpan sedikit ingatan (paling banyak 4 orang) tentang siapa yang menyakitinya dan siapa yang memberinya makan. Hewan menghindar dari yang menyakiti dan mendekat ke yang memberi makan, dan ingatannya memudar dalam beberapa hari dunia. Ukurannya kecil sekali (beberapa byte per orang).

### J. Ekonomi dan pekerjaan yang terlihat (1857 sampai 1862)
Memperluas kerja dan ekonomi warga dan Bank di lanjutan 5, pedagang antar desa di lanjutan 3, cara pemain mencari perak di lanjutan 6, uang muka (1149), retribusi (1148), dan uang harus berputar di lanjutan 8.

- **Pedagang dengan stok nyata (1857):** barang dagangan pedagang adalah barang sungguhan di gudang atau lapaknya, bukan daftar tukar tanpa batas. Barang yang diborong habis, harga sisanya naik, dan stok baru datang dari kiriman, panen, atau buatan perajin. Pemain bisa memesan barang yang habis dengan uang muka (1149). Stok tampil di lapak 3D sebagai barang yang tertata, jadi lapak yang kosong terlihat kosong.
- **Tawar-menawar (1858):** dialog tawar singkat: pemain menawar harga, pedagang membalas, dan berulang sampai sepakat atau batal. Hasilnya ikut hubungan, reputasi (1820), sifat pedagang (serakah, butuh uang), keahlian bicara pemain yang naik dengan latihan, keadaan barang (hampir basi lebih murah), dan jam (menjelang tutup lebih murah). Menawar terlalu rendah membuat pedagang tersinggung. Animasi: menggeleng, menghitung dengan jari, mengangkat barang, berjabat tangan saat sepakat.
- **Pekerjaan yang bisa diikuti pemain (1859):** memperluas cara pemain mencari perak di lanjutan 6. Pemain bisa langsung ikut kerja kecil tanpa menu: mengambil karung dari tumpukan lalu mengangkutnya ke gudang, memberi pakan ternak, menimba air, atau membantu memanen. Villager yang melihat mencatatnya sebagai tugas dan membayar per tugas lewat sistem upah. Kerja yang asal-asalan (karung dijatuhkan, pakan salah) mengurangi upah.
- **Kiriman barang (1860):** memperluas karavan di lanjutan 3. Pedati pengantar barang bolak-balik antar desa dengan kusir, jadwal, dan muatan nyata dari stok. Kiriman bisa telat karena cuaca, roda rusak, atau jalan longsor, dan bisa dirampok. Pemain bisa disewa jadi pengawal atau kusir pengganti.
- **Toko buka tutup (1861):** tiap toko punya jam buka dari jadwal pemiliknya, papan buka atau tutup 3D, dan pintu yang dikunci saat tutup dan hari libur. Pemiliknya benar-benar pulang ke rumah. Klinik tetap punya dokter jaga (shift jaga di lanjutan 5). Pemain bisa mengetuk pintu toko yang tutup, dan pemilik yang ramah bisa membuka untuk keperluan mendesak dengan harga lebih mahal.
- **Pengemis dan pengamen (1862):** memperluas pengemis di lanjutan 5 dan pertunjukan jalanan di lanjutan 5. Pengemis duduk di tempat ramai, meminta perak atau makanan, berterima kasih dan mengingat pemberinya, dan pergi kalau diusir. Pengamen memainkan alat musik 3D (animasi memetik, meniup, memukul) dengan wadah uang di depannya, dan warga berkerumun lalu memberi. Memberi dihitung sebagai kebaikan kecil (1824).

### K. Bicara, emosi, dan ingatan (1863 sampai 1868)
Memperluas lapisan 5 (ingatan), 8 (emosi), dan 9 (bark) di lanjutan 3, obrolan antar villager dan bicara di tengah kegiatan di lanjutan 5, dan sistem kabar.

- **Obrolan antar NPC yang nyambung (1863):** obrolan dibangun dari item kabar dan ingatan sungguhan yang punya ID kejadian. Topik dipilih dari kejadian paling baru dan paling kuat yang dimiliki salah satu orang, lalu yang lain menanggapi dari ingatannya sendiri (sudah tahu, belum tahu, punya versi lain). Harga diambil dari indikator ekonomi desa, panen dari data ladang, cuaca dari kalender, dan perampokan dari catatan kejahatan, jadi obrolannya selalu benar sesuai dunia. Orang yang baru tahu menyimpan kabar itu dan bisa meneruskannya.
- **Obrolan tentang pemain (1864):** topik khusus tentang perbuatan pemain, dari kabar dan reputasi. Kalau pemain mendekat dan terlihat, mereka berhenti, berbisik, atau mengganti topik (1800). Pemain yang menguping tahu apa yang orang pikirkan tentang dirinya.
- **Suasana hati yang kelihatan (1865):** emosi dipetakan ke postur (bahu turun, kepala menunduk, dada tegak), kecepatan jalan, ekspresi wajah (alis dan mulut kalau model wajah mendukung), dan suara bukan kata. Dibuat sebagai lapisan pose tambahan yang ringan di atas animasi utama.
- **Ingatan kejadian (1866):** kejadian besar desa disimpan sekali sebagai ingatan bersama desa, dan tiap villager hanya menyimpan rujukan ke kejadian itu beserta kesan pribadinya, supaya tidak ada ratusan salinan yang sama. Kejadian dibahas beberapa hari lalu memudar, dan kejadian yang sangat besar masuk buku sejarah desa.
- **Mood menular (1867):** tiap desa punya satu nilai suasana hati desa dari kejadian (kabar buruk menurunkan, pesta dan panen bagus menaikkan). Suasana hati tiap orang ditarik pelan ke suasana desa dan ke orang-orang dekatnya. Sangat murah karena hanya satu angka per desa.
- **Kalimat sesuai keadaan (1868):** bark dari templat dengan syarat (cuaca, luka pemain, pakaian, kuda pemain, jam, musim, kejadian desa terbaru), dengan jeda per orang dan per topik supaya tidak berulang. Templat ada di file bahasa sehingga bisa diterjemahkan, dan paket suara bisa membacakannya.

### L. Keramaian dan kota (1869 sampai 1874)
Memperluas lapisan 13 (gerak dan kerumunan) dan kerumunan penasaran nomor 113 di lanjutan 3, jarak pribadi dan antre di lanjutan 5, dan antrean di lanjutan 1.

- **Kerumunan yang bereaksi bersama (1869):** kerumunan diperlakukan sebagai satu kelompok sementara. Saat menonton, orang membentuk lingkaran dengan jarak dari pusat kejadian dan yang di belakang berjinjit atau mencari celah. Saat ada bahaya, kerumunan berhamburan menjauh dari sumber sinyal memakai satu medan aliran (flow field) yang dihitung sekali untuk seluruh kerumunan, bukan pathfinding per orang, sehingga ringan. Orang bisa terjatuh dan terinjak dalam kepanikan besar, memakai ragdoll dan aturan tersandung yang sudah ada.
- **Antre dan berdesakan (1870):** titik antre di toko, klinik, bank, sumur, dan loket, dengan antrean sebagai daftar urut. Orang yang suka menyerobot (sifat) bisa ditegur atau diajak berkelahi. Pemain juga harus antre, dan menyerobot menurunkan hubungan dengan yang antre. Jalur cepat di klinik untuk gawat darurat tetap seperti di lanjutan 1.
- **Lalu lintas pedati dan kuda (1871):** pengendara mengikuti sisi jalan (kiri atau kanan diatur di config), menyalip saat aman, berhenti dan bergantian di persimpangan, memberi jalan ke pejalan kaki, membunyikan lonceng pedati, dan marah atau mengumpat kalau dihalangi.
- **Pejalan kaki menghindari tabrakan (1872):** penghindaran lokal (gaya RVO) di steering supaya orang saling minggir tanpa saling tembus. Orang yang bersenggolan minta maaf atau menggerutu, dan senggolan keras bisa menjatuhkan barang bawaan.
- **Kepadatan sesuai jam (1873):** keramaian muncul dari jadwal, bukan dari spawn: pasar ramai pagi, warung ramai sore, jalan sepi malam. Di kota, pengunjung dari desa sekitar datang di hari pasar dan pulang sore.
- **Pengamen dan tontonan jalanan (1874):** memperluas pertunjukan jalanan di lanjutan 5. Titik tontonan menarik penonton sesuai minat dan waktu luang masing-masing. Penonton bertepuk tangan, memberi perak, dan pergi kalau bosan.

### M. Teknik di balik layar (1875 sampai 1878)
Memperluas lapisan 14 dan 16 di lanjutan 3, optimasi AI di lanjutan 5, dan revisi AI Rust di lanjutan 6. Angka dan aturannya ada di bagian optimasi di bawah.

- **Tingkat detail AI berdasarkan jarak (1875):** empat tingkat T1 sampai T4 dengan jatah waktu sendiri, dijelaskan di bagian optimasi.
- **Simulasi saat tidak dilihat (1876):** di T4 tiap desa disimulasikan per jam dunia sebagai satu paket: kerja, makan, hasil panen, perdagangan, sakit, kelahiran, kematian, kejahatan, dan kabar. Saat chunk dimuat lagi, hasilnya diterapkan dengan konsisten: villager ada di posisi yang masuk akal di jalurnya (1785), stok berubah, dan kejadian tercatat di buku desa.
- **Animasi kontekstual (1877):** variasi animasi didapat dari klip dasar dikalikan pengubah, bukan ratusan ribu klip. Pengubahnya umur, bentuk tubuh, luka dan pincang, emosi, cuaca, barang di tangan, dan permukaan tanah, memakai lapisan pose tambahan dan IK. Tiap orang punya parameter gaya gerak sendiri (panjang langkah, ayunan tangan, kecepatan) dari tinggi, berat, umur, dan sifat, jadi dua orang tidak bergerak persis sama. Tiap aksi punya minimal 3 sampai 5 variasi klip dasar.
- **Transisi halus antar perilaku (1878):** perpindahan perilaku memakai blending dengan aturan transisi dan inertialization yang murah, tanpa patah atau loncat: menoleh dulu sebelum badan berputar, menaruh alat dulu sebelum berlari, dan melambat dulu sebelum berhenti. Ini berlaku untuk semua perilaku di bagian A sampai L.

## Sistem sinyal AI (interaktif, dua arah dengan mesin dan mod lain)
Sinyal di sini artinya kejadian kecil yang dipancarkan ke dunia supaya NPC, hewan, mesin, pemain, dan mod lain bisa bereaksi: suara, sesuatu yang terlihat, bau, getaran, kabar, dan sinyal dari mesin (redstone, saklar, breaker, SCADA). Ini menyatukan peluit, lonceng bahaya, kentongan, terompet (1633), pengeras suara desa (1604), teriakan minta tolong, dan persepsi di revisi AI Rust menjadi satu jalur, jangan buat jalur kedua untuk masing-masing.

- **Bentuk sinyal:** struct kecil di Rust (sekitar 32 sampai 48 byte): jenis, sumber (ID entitas, blok, atau mesin), posisi, waktu, kekuatan, jangkauan, saluran, prioritas, data tambahan (ID pelaku, arah, ID desa), dan umur. Jenis sinyal terdaftar di registry dengan ID angka, bukan string.
- **Saluran:**
  - **Suara:** jangkauan dan peredaman dari mesin fisika suara yang sudah ada. Untuk AI dipakai hasil murah (perkiraan peredaman lewat graf ruangan dan portal yang disimpan di cache per chunk), dan raytrace penuh hanya untuk suara yang juga diputar ke pemain.
  - **Penglihatan:** kejadian yang terlihat (darah, mayat, api, senjata terhunus, orang berlari, kuda lepas) dicek dengan kerucut pandang dan raycast hanya untuk pendengar calon yang sudah lolos saringan jarak.
  - **Bau:** radius yang memudar dari sumber, dibelokkan arah angin kalau ada.
  - **Getaran:** langkah berat, ledakan, pintu didobrak, dan bangunan runtuh, dipakai warden, laba-laba, dan orang yang sedang tidur.
  - **Kabar:** saluran lambat lewat mulut, sistem kabar yang sudah ada.
  - **Mesin:** redstone, saklar, breaker, alarm, telegraf, telepon kabel, dan data SCADA.
- **Sumber sinyal dari makhluk:** teriakan (tolong, awas, pencuri, kebakaran), peluit dan polanya, lonceng bahaya, kentongan, terompet, pengumuman darurat pengeras suara, anjing menggonggong, ternak panik, ledakan, tulang patah, napas sekarat, perkelahian, pintu didobrak, kaca pecah, api, mayat, darah, senjata terhunus (1803), todong (1792), panggilan pengintai bandit (1836), teriakan dalam pertarungan (1847), langkah kaki, dan suara voice chat pemain (kerasnya ikut volume suara yang terdeteksi).
- **Sumber sinyal dari mesin dan blok:** pressure plate, tripwire, tombol, tuas, observer, sensor siang malam, saklar dan lampu (lanjutan 8), listrik padam, breaker trip, alarm kebakaran (1652), bel pintu (1656), alarm di ruang kendali SCADA, gerbang otomatis (1649), katrol otomatis dan remotnya, dan lonceng vanilla.
- **Penerima dan reaksi:** tiap villager, mob, dan hewan punya saringan jenis sinyal yang dia pedulikan. Sinyal yang lolos masuk ke persepsi, menaikkan skor pilihan di utility AI, atau menyela rencana (1787). Contoh: lonceng bahaya membuat warga mengungsi dan penjaga ke gerbang, teriakan tolong membuat relawan (1358) dan penjaga datang, listrik padam membuat warga menyalakan lilin dan tukang listrik datang, alarm kebakaran membuat warga membawa ember, bel pintu membuat penghuni membuka pintu, dan breaker trip di gardu membuat teknisi berangkat. Reaksi bergantung sifat, tidur atau bangun, jarak, dan apakah orang itu bisa mendengar (tuli di sistem tubuh).
- **Dua arah dengan mesin:**
  - **Blok penerima sinyal:** blok sensor 3D yang mengubah sinyal AI di sekitarnya menjadi redstone atau sinyal listrik, misalnya sensor teriakan di pos jaga yang menyalakan lampu merah dan membunyikan lonceng otomatis, sensor kerumunan di gerbang, atau sensor langkah di gudang. Jenis sinyal yang didengar dan kekuatan minimal diatur di blok.
  - **Blok pemancar sinyal:** redstone, tombol darurat di rumah, atau board elektronik memancarkan sinyal AI, misalnya tombol darurat yang memancarkan minta tolong ke penjaga terdekat, sirene listrik yang memancarkan tanda bahaya, atau pengumuman otomatis.
  - **Board dan PLC (lanjutan 8):** board sensor bisa membaca sinyal AI sebagai masukan dan menulis sinyal AI sebagai keluaran, sehingga warga bisa membuat sistem keamanan desa sendiri (misalnya gerbang menutup kalau ada sinyal zombie dekat tembok dan lampu jalan menyala).
  - **SCADA:** layar ruang kendali menampilkan sinyal darurat desa di peta (kebakaran, serangan, padam), dan operator villager mengirim petugas.
- **Pemain mengirim sinyal:** tombol teriak dengan pilihan lewat scroll (tolong, awas, kemari, pergi, pencuri), peluit dengan pola, membunyikan lonceng atau kentongan, voice chat yang keras, menyalakan api tanda, dan isyarat tangan tanpa suara ke pengikut, pengawal, atau anjing (diam, ikut, tunggu, serang, mundur) yang hanya bisa dilihat penerima yang melihat ke arahnya, cocok untuk mengendap. Semua beranimasi di FPP dan TPP.
- **Bisa dipakai mod lain:** API sinyal di Rust (trait) dan di Java (event di bus NeoForge yang diteruskan lewat jembatan). Mod lain bisa mendaftarkan jenis sinyal baru lewat JSON atau kode, memancarkan sinyal, dan mendengarkan sinyal. Datapack bisa menambah reaksi villager untuk jenis sinyal tertentu. Blok dari mod lain dipetakan lewat tag (misalnya blok alarm atau lonceng dari mod lain menjadi jenis sinyal lonceng). Mod lain yang tidak memakai API tetap ikut lewat suara vanilla yang dibunyikannya, yang dipetakan ke jenis sinyal lewat tabel di config.
- **Ringan:** sinyal masuk antrean dan diproses di thread pekerja. Penerima dicari lewat spatial hash, sinyal sejenis dari tempat yang berdekatan digabung, ada batas sinyal per tick (bawaan 256, sisanya ditunda menurut prioritas, sinyal darurat tidak pernah ditunda), dan tiap penerima mengecek paling banyak 8 sinyal terkuat per keputusan. Di T3 hanya sinyal berprioritas tinggi yang diproses, dan di T4 sinyal desa (lonceng, padam, serangan) dihitung sebagai kejadian desa sekali saja.
- **Multiplayer:** semua sinyal dihitung di server. Client hanya menerima efeknya (suara, animasi, subtitle).
- **Debug:** overlay sinyal menampilkan lingkaran jangkauan, garis ke penerima yang bereaksi, dan alasan penerima yang mengabaikan. Jumlah sinyal per tick dan waktunya masuk log kinerja.
- **Animasi:** menoleh ke arah sinyal, berhenti, menangkupkan tangan ke telinga, menunjuk ke arah suara, dan saling memberi tahu.

## Nyambung ke sistem yang sudah ada (wajib)
Tiap kelompok A sampai M harus memakai sistem yang sudah ada, bukan membuat versi sendiri:
- **Tubuh, medis, dan tanpa HP:** semua keputusan membaca keadaan tubuh (nyeri, pendarahan, patah, pingsan, mabuk, kantuk, buta, tuli, cacat). Luka dari 1825, 1829, 1831, 1842 sampai 1850, dan 1851 memakai sistem luka dan medis, dan kematian hanya dari sebab nyata.
- **Ragdoll dan gore:** jatuh, terinjak kerumunan, tertabrak, terlempar dari kuda, dan mayat memakai ragdoll XPBD yang sudah ada. Mayat, darah, dan luka terbuka menjadi sumber sinyal penglihatan dan bau.
- **Pertarungan:** semua gerak bertarung memakai daftar gerakan per senjata dan aturan nomor 56 sampai 103.
- **Kehidupan villager:** jadwal, kebutuhan, sifat, nilai hidup, anggaran rumah tangga, siklus umur, sekolah, dan profesi di lanjutan 3, 5, dan 6.
- **Ekonomi dan bank:** harga, stok, upah, utang, denda, hadiah kepala, dan cukai lewat nota bernomor dan aturan ekonomi multiplayer, ikut uang harus berputar di lanjutan 8.
- **Desa dan dewan wilayah:** siaga desa, poster, pengadilan, hadiah kepala dari kas desa atau dewan wilayah, ID dan nama desa (1603), dan alamat (1610).
- **Bandit dan tentara bayaran:** kelompok G dan kejadian F memakai bandit (1154), tentara bayaran (1155), penculikan (1156), dan informan (1157).
- **Listrik, mesin, dan air:** sinyal dari saklar, lampu, padam, breaker, SCADA, telegraf, dan telepon kabel. Pekerja listrik dan air bereaksi ke sinyalnya.
- **Suara dan voice chat:** semua sinyal suara lewat fisika suara yang sudah ada, dan suara voice chat pemain terdengar oleh villager sesuai jangkauannya.
- **Item 3D:** poster, pesawat telepon, papan buka tutup, wadah uang pengamen, tanda wilayah geng, dan blok sensor sinyal semuanya 3D dan beranimasi.
- **HUD dan tombol:** sapa, ejek, tenangkan, todong, teriak, dan isyarat tangan memakai tombol yang berubah sesuai keadaan dan scroll (1292), dan masuk KEYBINDS.md.
- **Mod worldgen dan struktur:** pathfinding dan perjalanan (1785, 1835) harus jalan di medan curam Tectonic dan biome Terralith (biaya lereng, lebih memilih jalan yang ada, tidak nyangkut di tebing), kemah geng dan markas bandit bisa menempati reruntuhan dan struktur YUNG's yang sudah dipetakan (pengambilalihan struktur di lanjutan 8) tanpa mengubah blok aslinya, dan suara alam serta perilaku hewan memakai tag biome Terralith. Diuji di dunia dengan Terralith, Tectonic, dan YUNG's terpasang bersamaan.

### Tabel sambungan per nomor (wajib)
Tiap fitur AI harus membaca dari dan menulis ke sistem mod yang sudah ada, tidak ada yang berdiri sendiri. Kolom "baca" adalah data yang dipakai untuk memutuskan, kolom "tulis" adalah sistem yang diubah oleh hasilnya. Semua juga memakai animasi FPP dan TPP dari satu render dan AI Rust, jadi itu tidak ditulis ulang di tiap baris.

| Nomor | Baca dari | Tulis ke |
|---|---|---|
| 1779 | profesi, siklus umur, kalender, sifat | jadwal villager, posisi T3/T4, hasil kerja |
| 1780 | kalender, dewan desa, pasar desa | papan pengumuman, pengeras suara (1604), jadwal |
| 1781 | cuaca, pakaian 3D, kerja warga | jadwal, stok warung, ternak (penggembala) |
| 1782 | kalender musim, pertanian lanjutan 7, sekolah | jadwal, hasil panen, buruh musiman |
| 1783 | kebutuhan (lelah), alat kerja tukang | ketajaman alat, mood |
| 1784 | identitas villager, blok di rumah dan warung | ingatan, hubungan, bark |
| 1785 | pathfinding bertingkat, graf jalan desa | posisi villager, jalan setapak |
| 1786 | kebutuhan, anggaran rumah tangga, hubungan, kabar | ingatan, rencana HTN, dialog |
| 1787 | sistem sinyal, persepsi | tumpukan rencana, ingatan |
| 1788 | siklus umur, profesi, tubuh (kantuk, mabuk), sinyal suara | tubuh (kurang tidur), lampu dan saklar, pintu |
| 1789 | hubungan, reputasi, mood, voice chat | hubungan, ingatan sosial |
| 1790 | sifat, duel nomor 91, penjaga | hubungan, reputasi, denda |
| 1791 | emosi, tubuh pemain (darah, senjata) | emosi target, kuda dan hewan |
| 1792 | sifat, senjata per jenis, sinyal saksi | catatan saksi, catatan kejahatan, inventaris korban |
| 1793 | ingatan sosial | hubungan, templat sapaan |
| 1794 | AI hewan tingkat port, penggembala | ingatan hewan (1856), mood hewan |
| 1795 | profesi, HUD tombol dinamis, dialog teks | ekonomi, medis, hukum (sesuai pilihan) |
| 1796 | steering, kabar dan ingatan, sinyal bahaya | dialog, peta pemain |
| 1797 | ingatan tempat, alamat (1610), peta (1603) | peta pemain |
| 1798 | emosi, duka, kesibukan, tubuh pemain | hubungan |
| 1799 | spatial hash, sifat, hubungan | emosi, sinyal ke penjaga |
| 1800 | obrolan antar villager, penyusupan | jangkauan suara obrolan, jurnal pemain |
| 1801 | darah di baju, pakaian, zirah, senjata terlihat | tebakan niat, harga tawaran pertama |
| 1802 | kebersihan dan bau tubuh | jarak pribadi, sinyal bau ke hewan |
| 1803 | senjata di tangan, ganti senjata nomor 103 | sinyal ancaman, patroli penjaga |
| 1804 | mayat, ragdoll, pemeriksaan mayat (1086) | duka, laporan, kerumunan |
| 1805 | tubuh pemain (luka, pincang, cacat) | relawan (1358), klinik, sinyal butuh tolong |
| 1806 | blok dan peti milik warga, jam | catatan kejahatan, reputasi |
| 1807 | fisika kendaraan, kuda, ditabrak nomor 74 | denda, laporan, ragdoll korban |
| 1808 | persepsi, ketenaran (1823) | rotasi kepala di client |
| 1809 | persepsi, cahaya dinamis, cuaca, tubuh saksi | catatan saksi |
| 1810 | pathfinding, pos jaga | laporan ke penjaga, sinyal teriakan |
| 1811 | sifat saksi, perak, grappling dan tali | catatan saksi, ingatan (marah dipendam) |
| 1812 | telegraf, telepon kabel, listrik desa | laporan antar pos, siaga gerbang |
| 1813 | catatan saksi, ciri tubuh, pakaian | pencarian penjaga |
| 1814 | catatan saksi, kas desa, dewan wilayah | papan pengumuman, profesi pemburu hadiah, kabar |
| 1815 | catatan kejahatan, penjaga, pemeriksaan 1599 | patroli, jam toko, HUD nama desa |
| 1816 | catatan kejahatan, pengadilan desa | kas desa, nota bernomor, status buronan |
| 1817 | catatan saksi, gosip, pemeriksaan mayat | tuduhan, pengadilan, reputasi |
| 1818 | jejak, darah, cap tangan, panah tertancap | buku catatan penjaga, tuduhan |
| 1819 | catatan saksi, kabar | reputasi desa dan wilayah, jurnal pemain |
| 1820 | reputasi, hubungan, keseimbangan ekonomi | harga pedagang |
| 1821 | reputasi, ketenaran | templat sapaan |
| 1822 | sistem kabar, karavan, penginapan, informan | reputasi desa jauh |
| 1823 | ketenaran, penyamaran | kerumunan, pemburu hadiah, tawaran kerja |
| 1824 | barang bertanda pemilik, saksi | reputasi, ingatan penerima |
| 1825 | tubuh dan medis, kendaraan, peta | kejadian jalan, ingatan, perak |
| 1826 | bandit, suara alam (1619) | ingatan warga, kabar |
| 1827 | bandit, karavan, stok desa | stok desa tujuan, reputasi, buronan |
| 1828 | penjara, pose diikat, peluit | kejadian, bandit (tahanan bergabung) |
| 1829 | utang, cemburu, mabuk, tangan kosong nomor 69 | luka, kerumunan, denda |
| 1830 | mabuk di tubuh, active ragdoll | dompet, kecelakaan sumur atau sungai |
| 1831 | fisika kendaraan, ragdoll | luka, muatan tumpah, ingatan pemilik |
| 1832 | kabar desa jauh, stok, tawaran kerja | peta pemain, penginapan, kontrak kerja |
| 1833 | ketenaran, informan, hadiah kepala | sinyal langkah, subtitle (1297) |
| 1834 | ingatan kuat, rute | hubungan, hadiah, bantuan dalam pertarungan |
| 1835 | pathfinding pemimpin, tubuh anggota paling lambat | posisi kelompok |
| 1836 | keahlian, sifat, bandit | peran kelompok, sinyal siulan |
| 1837 | markas bandit, makanan, medis seadanya | jadwal kemah, luka anggota |
| 1838 | chunk wilayah, peta | peta pemain, pemerasan (perak) |
| 1839 | luka anggota, pemimpin, jumlah | menyerah, kabur, perebutan pemimpin |
| 1840 | catatan pembunuhan, kabar | regu balas dendam, hadiah buatan geng |
| 1841 | kemiskinan, buronan, informan | anggota geng, laporan ke penjaga |
| 1842 | raycast blok, cache chunk, jenis senjata lawan | posisi berlindung |
| 1843 | dikepung nomor 89, perencana kelompok | peran tempur |
| 1844 | moral (1839), tubuh, sifat | status menyerah, tali dan borgol |
| 1845 | ragdoll, darah | jejak darah, ingatan |
| 1846 | tubuh korban, menyeret dan memanggul | posisi korban, perban, luka |
| 1847 | sinyal, paket suara | sinyal antar anggota |
| 1848 | emosi, kerumunan | posisi warga, pintu terkunci |
| 1849 | tabung panah, stamina | senjata dipakai, panah dipungut |
| 1850 | zirah, senjata, tubuh, ketenaran | pilihan bertarung atau menghindar |
| 1851 | lapar hewan, AI tingkat port, penyeimbang | luka dan bangkai, populasi |
| 1852 | sinyal suara, bau pemain, angin | kabur kawanan |
| 1853 | pemilik villager, sinyal | sinyal gonggong, membela pemilik |
| 1854 | kuda vanilla, sinyal (api, ledakan, petir) | jatuh dari kuda nomor 73 |
| 1855 | penggembala, kalender, kandang | posisi ternak, hasil susu dan wol |
| 1856 | kejadian yang dialami hewan | ingatan hewan |
| 1857 | gudang dan lapak, kiriman, perajin | stok, harga, pesanan dengan uang muka |
| 1858 | hubungan, reputasi, sifat, makanan basi | harga sepakat, keahlian bicara pemain |
| 1859 | tugas warga, sistem upah | upah pemain, stok gudang |
| 1860 | karavan, cuaca, fisika kendaraan | stok desa, kejadian perampokan |
| 1861 | jadwal pemilik, kalender | pintu toko, papan buka tutup |
| 1862 | donasi dan kepedulian, pertunjukan jalanan | perak, kebaikan kecil |
| 1863 | sistem kabar, indikator ekonomi, ladang, kalender | ingatan pendengar, kabar |
| 1864 | kabar, reputasi | jurnal pemain (kalau menguping) |
| 1865 | emosi | lapisan pose, ekspresi wajah, suara bukan kata |
| 1866 | kejadian desa | ingatan bersama desa, buku sejarah desa |
| 1867 | kejadian desa, hubungan | mood desa dan pribadi |
| 1868 | cuaca, tubuh pemain, kalender | bark, paket suara |
| 1869 | sinyal bahaya, aturan tersandung | flow field kerumunan, ragdoll terinjak |
| 1870 | titik antre, sifat, antrean klinik | urutan layanan, hubungan |
| 1871 | kendaraan, jalan desa | lalu lintas, emosi pengendara |
| 1872 | steering | barang bawaan jatuh, bark |
| 1873 | jadwal semua warga | kepadatan tempat |
| 1874 | pertunjukan jalanan, waktu luang | penonton, perak pengamen |
| 1875 | jarak ke pemain, anggaran tick | tingkat AI tiap villager |
| 1876 | data desa, kalender | hasil simulasi desa saat chunk dimuat |
| 1877 | tubuh, umur, emosi, cuaca, barang di tangan | pose dan animasi |
| 1878 | perilaku lama dan baru | blending animasi |

## Rombak animasi semua mob (gaya sendiri, rasa seperti Fresh Animations)
Pemilik mod memilih semua mob vanilla mendapat animasi baru buatan mod ini sendiri. Rasanya mengikuti gaya resource pack Fresh Animations: lebih ekspresif dan hidup (berkedip, telinga dan ekor bergerak, menoleh, bernapas, jalan lebih luwes) tapi tetap terlihat seperti Minecraft. Ini memperluas aturan animasi realistis di lanjutan 1, audit animasi kaku dan acuan gaya animasi di lanjutan 3 (yang sudah menyebut Fresh Animations sebagai acuan rasa), zombie remodel dan IK dua tulang (nomor 185) di lanjutan 4, dan aturan 3D dan animasi lengkap di lanjutan 7. Jangan buat sistem animasi kedua: semua mob memakai sistem pose yang sama dengan pemain dan villager.

- **Tanpa ketergantungan dan tanpa salin:** tidak memakai Entity Model Features (EMF), Entity Texture Features (ETF), atau Fresh Animations sebagai dependensi. Model, tekstur, file animasi, dan aset dari pack itu tidak boleh disalin atau dibongkar. Fresh Animations hanya jadi contoh gaya. Semua model dan animasi dibuat sendiri di Blockbench (lewat MCP Blockbench) dan Rust.
- **Bentuk model tetap terlihat vanilla:** siluet, ukuran, dan warna mob dijaga mirip vanilla supaya tetap terasa Minecraft. Model hanya dipecah jadi lebih banyak bagian bertulang (kelopak mata, telinga, ekor beruas, rahang, leher, sendi kaki) supaya bisa bergerak, ditambah bagian untuk sistem tubuh (organ, potongan gore) yang sudah ada.
- **Satu sistem pose untuk semua mob:** Rust menghitung satu pose per mob tiap frame dari keyframe Blockbench, blending, IK, lapisan prosedural, dan ragdoll, sama seperti satu sumber pose untuk FPP dan TPP. Klip keyframe dikompilasi sekali ke format biner ringkas lalu dibaca lewat memory-map (aturan cache di lanjutan 1).
- **Blending dan transisi:** tiap pergantian gerak di-blend 150 sampai 400 ms dengan easing atau inertialization (1878), dan gerak bisa dicampur per bagian tubuh, misalnya jalan sambil menoleh, makan sambil telinga bergerak, atau lari sambil pincang. Tidak ada pose yang lompat.
- **Lapisan prosedural (di Rust, di atas keyframe):**
  - **Menoleh:** kepala, lalu leher, lalu badan menoleh ke yang dilihat atau didengar (target dari persepsi dan sistem sinyal), dengan batas sudut per mob.
  - **Napas:** dada atau perut naik turun, lebih cepat saat lari, takut, atau terluka, dan berhenti saat mati.
  - **Berkedip dan mata:** kedip acak, mata menyipit saat sakit, melebar saat kaget, dan menutup saat tidur.
  - **Telinga dan ekor:** spring-damper yang ikut gerak badan dan emosi (telinga tegak saat waspada, rebah saat takut atau marah, ekor bergoyang saat senang, terselip saat takut).
  - **Kaki menapak:** IK kaki supaya kaki dan kuku menapak pas di tanah miring, tangga, slab, dan tepi blok, termasuk hewan berkaki empat dan laba-laba berkaki delapan, tanpa kaki melayang atau menembus blok.
  - **Berat badan:** badan miring saat belok, condong saat menanjak, dan terhentak sedikit saat mendarat.
  - **Variasi:** timing dan amplitudo sedikit acak per mob supaya dua mob sejenis tidak bergerak persis sama, dan gaya gerak per mob ikut ukuran, umur (anak hewan lebih lincah dan canggung), dan keadaan tubuh.
- **Set gerakan per mob (wajib untuk tiap mob vanilla):** diam (beberapa variasi idle: menggaruk, mengendus, menggoyang badan, melihat sekitar), jalan, lari, makan, minum, tidur, kaget, kena pukul (dari arah pukulan), pincang, dan mati yang bersambung ke ragdoll. Ditambah gerak khusus sesuai jenisnya, misalnya kucing menjilat badan, anjing atau serigala menggaruk telinga, sapi mengunyah, ayam mematuk, kuda mengibas ekor dan mendengus, babi mengendus tanah, domba menggeleng, laba-laba memanjat dan turun di benang, creeper mengendap dan menggembung, skeleton menarik busur dengan tulang yang berderak, enderman memegang blok, ghast bernapas berat, dan mob air berenang mengikuti arus. Boss tetap memakai pola serangan vanilla dengan animasi yang lebih halus.
- **Nyambung ke sistem tubuh:** animasi membaca keadaan tubuh dari sistem tubuh semua mob tanpa HP (lanjutan 6): pincang dari kaki luka, tulang patah, atau anggota hilang (nomor 186 lanjutan 4), gemetar saat nyeri atau syok, lemas saat pendarahan, lambat saat lapar atau sakit, dan napas tersengal saat paru luka. Kena pukul dan mati bersambung ke active ragdoll dan ragdoll XPBD tanpa potongan, dan luka serta gore tampil di model baru.
- **Nyambung ke AI dan sinyal:** menoleh, kaget, kabur, dan tegang membaca sinyal (bagian Sistem sinyal) dan emosi hewan. AI hewan tetap AI tingkat port yang setia pada vanilla (revisi AI Rust di lanjutan 6), hanya tampilannya yang dirombak.
- **Satu render:** mob dirender sekali dan semua efek (luka, darah, item 3D yang tertancap) ikut pose yang sama, sesuai aturan satu render.
- **Hemat, dalam jatah VRAM 2 GB dan tanpa shader:** mob dekat diupdate tiap frame dengan semua lapisan, mob menengah tulangnya diupdate setengah atau seperempat frame dan tanpa kedip, telinga, dan ekor, dan mob jauh memakai model dengan tulang lebih sedikit dan idle dasar saja. Mob di luar pandangan kamera tidak dihitung posenya. Model memakai instancing dan atlas tekstur yang sudah ada. Waktu pose per frame dan VRAM untuk model mob dicatat di log kinerja, dan target bawaan adalah kerumunan 100 mob campur di layar tetap lancar di laptop pemilik mod.
- **Pack animasi lain:** kalau pemain tetap memasang Fresh Animations atau pack sejenis, mod ini memakai animasinya sendiri untuk mob yang ditanganinya dan menulis peringatan di log, supaya tidak ada dua sistem yang menggerakkan model yang sama.
- **Bisa dimatikan:** config per jenis mob untuk kembali ke animasi vanilla (sistem tubuh, luka, dan ragdoll tetap jalan).

### Poles animasi lewat video (wajib)
Pemilik mod melihat animasi di video hasil uji masih kacau, jadi tiap animasi mob harus dipoles dan dicek dengan video sebelum dianggap selesai.
- **Rekam otomatis:** perluas tes visual otomatis (nomor 189 lanjutan 4) supaya membuka dunia uji, memunculkan tiap mob satu per satu, menjalankan semua gerakannya berurutan (diam, jalan, lari, makan, minum, tidur, kaget, kena pukul dari depan dan belakang, pincang, mati ke ragdoll, menanjak, turun tangga, di tepi blok), dan merekam video pendek dari dua sudut (samping dan tiga perempat depan) ditambah satu rekaman FPP dari pemain yang melihatnya. Video disimpan per mob di folder uji dengan nama yang jelas.
- **Cek otomatis sebelum video dilihat:** ukur dan laporkan pose yang lompat (perubahan sudut sendi terlalu besar dalam satu frame), kaki yang tergelincir atau melayang saat menapak, bagian yang menembus blok atau badan sendiri, getar terus-menerus, dan transisi yang lebih cepat dari 150 ms. Animasi yang gagal cek ini diperbaiki dulu.
- **Dilihat pemilik mod:** video dikirim ke pemilik mod per kelompok mob (ternak, hewan liar, mob air, hostile, villager dan illager, boss). Pemilik mod menandai yang masih kacau, lalu sesi coding memperbaiki dan merekam ulang sampai disetujui.
- **Perbandingan:** tiap video punya versi sebelum dan sesudah, supaya kelihatan apa yang berubah.

## Villager tampil dan bergerak sebagai NPC manusia (cara 2, pilihan pemilik mod)
Di dalam game villager tetap entity Villager vanilla, tapi bentuk, animasi, otak, dan dialognya NPC manusia penuh seperti pemain. Dengan cara ini raid, iron golem, zombie villager, mod struktur desa, mod lain yang mencari villager, dan dunia lama tetap jalan, sementara pemain melihat dan berinteraksi dengan manusia. Ini memperjelas model villager 3D (nomor 73 lanjutan 4) dan skin semua jenis villager (lanjutan 5), jangan buat entity kedua.

- **Entity tetap Villager:** tipe entity, ID, dan data vanilla dipertahankan. Data mod (ID ke data AI di Rust, tubuh, keluarga) disimpan sebagai data tambahan di entity lewat attachment NeoForge, sehingga dunia lama dan mod lain tidak rusak. Villager bawaan dunia lama diubah pelan-pelan saat chunk dimuat, sesuai alur pengambilalihan desa di lanjutan 8. Wandering trader ikut cara yang sama.
- **Model manusia penuh:** model villager vanilla (kepala besar, hidung panjang, dan lengan satu balok yang bersilang di dada) diganti total dengan tubuh bersegmen yang sama dengan pemain: kepala, leher, badan atas dan bawah, dua lengan terpisah dengan siku dan pergelangan, dua tangan, dua kaki dengan lutut dan pergelangan. Gaya tetap Minecraft, dengan wajah berekspresi dan skin per profesi dari lanjutan 5. Semua sistem tubuh, luka, gore, ragdoll, item 3D di tangan, dan pakaian 3D berlaku sama seperti pemain.
- **Perbaikan bug lengan bersilang:** di hasil sekarang, lengan villager yang menekuk bisa tiba-tiba lurus karena model vanilla hanya punya satu balok lengan yang dipaksa jadi dua tangan. Dengan model baru tidak ada lagi pose lengan bersilang bawaan dan tidak ada pergantian model di tengah gerak. Semua pose lengan berasal dari sistem pose yang sama, dan tiap pergantian pose lewat penghalus animasi di bawah. Tes khusus: villager diam, bekerja, berdagang, memegang barang, lalu kembali diam, ratusan kali, tanpa satu pun lengan yang meloncat.
- **AI dan animasi sendiri:** goal dan brain vanilla villager dimatikan (revisi AI Rust di lanjutan 6), dan semua gerak memakai sistem pose untuk semua mob di atas.
- **Dagang dan dialog sendiri:** menu tukar vanilla disembunyikan. Jual beli lewat menu kontekstual (1795), stok nyata (1857), tawar-menawar (1858), dan ekonomi perak yang sudah ada. Profesi vanilla tetap diisi sesuai profesi mod yang paling dekat supaya mod lain yang membaca profesi tetap jalan, dan barang dagangan tambahan dari mod lain bisa dimasukkan ke stok pedagang lewat config atau diabaikan.
- **Perilaku vanilla yang tetap ada, dengan penyesuaian:** raid tetap menyerang villager (warga mengungsi dan penjaga bertahan memakai sistem sinyal), iron golem tetap menjaga, zombie tetap bisa mengubah villager jadi zombie villager dan bisa disembuhkan lewat medis zombie (lanjutan 4), dan efek Hero of the Village diterjemahkan jadi kenaikan kehormatan (1819). Villager yang tersambar petir tidak berubah jadi witch secara bawaan, karena itu diganti luka sambaran petir di sistem tubuh, tapi bisa dinyalakan lagi di config.

## Penghalus reaksi dan penghalus animasi (wajib untuk semua mob)
Ini dipakai oleh rombak animasi semua mob dan villager NPC manusia di atas, dan memperluas aturan anti kaku di lanjutan 1 dan 3. Tujuannya supaya villager dan mob kelihatan berpikir seperti manusia, tidak bolak-balik dan tidak patah-patah.

### Penghalus reaksi (otak)
- **Emosi turun pelan:** takut, marah, dan kaget naik cepat tapi turun pelan. Zombie yang hilang di balik pohon tidak langsung membuat villager tenang, rasa takutnya masih ada beberapa detik sehingga dia tetap menjauh.
- **Jeda sebelum ganti niat (histeresis):** niat baru baru dipilih kalau skornya jauh lebih tinggi dari niat sekarang (selisih minimal di config), dan setelah ganti niat ada waktu tahan minimal sebelum boleh ganti lagi, kecuali keadaan darurat. Ini mencegah villager lari, balik, lalu lari lagi.
- **Persepsi dirata-rata:** yang dilihat dan didengar dihitung rata-rata beberapa tick (misalnya rata-rata bergerak 5 sampai 10 tick), bukan langsung dari satu tick, sehingga satu kedip pandangan tidak mengubah keputusan.
- **Waktu reaksi:** orang butuh sekitar 0,2 sampai 0,5 detik untuk sadar sesuatu, lebih lama kalau capek, mengantuk, mabuk, atau sedang fokus kerja, dan lebih cepat kalau waspada atau sifatnya awas. Memakai reaksi tidak instan di lanjutan 5.
- **Mata dulu, lalu kepala, badan, dan kaki:** saat bereaksi, mata dan kepala menoleh dulu, lalu badan berputar, lalu kaki mulai melangkah, dengan jeda kecil di tiap tahap. Hewan memakai urutan yang sama sesuai bentuk tubuhnya.

### Penghalus animasi (badan)
- **Blending:** tiap pergantian gerakan dicampur 0,15 sampai 0,3 detik, tidak pernah meloncat, termasuk saat AI tiba-tiba ganti niat.
- **Batas kecepatan sendi:** siku, lutut, leher, bahu, dan pinggang punya kecepatan putar maksimal per frame, sehingga tidak ada sendi yang patah atau lurus tiba-tiba. Hanya ragdoll dan pukulan keras yang boleh melewati batas ini.
- **Ancang-ancang dan sisa gerak:** sebelum lari badan condong dulu, sebelum melompat lutut menekuk, dan setelah berhenti badan sedikit bergoyang lalu diam.
- **Kaki menempel di tanah:** kaki yang sedang menapak dikunci di tempatnya lewat IK kaki, tidak boleh tergelincir atau melayang, dan baru dilepas saat melangkah.
- **Gerak sekunder:** baju, rambut, tas, sabuk alat, ekor, dan telinga ikut berayun sedikit telat dari badan lewat spring-damper.
- **Cek otomatis:** pose yang meloncat melebihi batas sudut per frame, kaki yang tergelincir, dan transisi yang terlalu cepat ditandai di log beserta mob, animasi, dan waktunya, dan ikut cek otomatis di poles animasi lewat video.

### Gerak alami tambahan (1901 sampai 1920, dipilih pemilik mod)
Semua ini memakai sistem pose, penghalus animasi, IK, dan sistem suara yang sudah ada. Berlaku untuk villager NPC manusia dan mob humanoid, hewan memakai versi sesuai bentuk tubuhnya bila masuk akal. Semua angka di config.
- **1901 Kedip dan napas acak:** tiap NPC punya jeda kedip dan irama napas sendiri dengan sedikit acak, ikut keadaan tubuh (napas cepat saat capek, takut, atau sesak). Tidak ada dua NPC yang kedip atau napas serempak.
- **1902 Berat badan pindah saat diam:** NPC yang berdiri lama kadang memindah tumpuan ke kaki lain, menyilangkan tangan, menggaruk kepala, meregang, atau melihat sekeliling. Pilihan gerakan ikut sifat, umur, capek, dan cedera (kaki yang sakit tidak dipakai menumpu).
- **1903 Belok melengkung:** jalur jalan dihaluskan jadi lengkungan, badan sedikit miring ke dalam belokan saat lari. Putar di tempat hanya untuk belok tajam saat diam.
- **1904 Ngerem saat berhenti:** berhenti dari lari ada satu sampai tiga langkah pengereman dan badan condong ke belakang sedikit, makin cepat makin panjang. Berhenti dari jalan cukup satu langkah kecil.
- **1905 Langkah ikut tanah:** naik tanjakan atau tangga langkah lebih pendek dan badan condong ke depan, turun langkah ditahan dan badan condong ke belakang. Tanah licin, lumpur, salju, dan pasir mengubah panjang langkah dan keseimbangan. Kaki tetap dikunci lewat IK kaki.
- **1906 Tangan menyentuh benda beneran:** buka pintu, ambil barang, pegang pagar atau tangga, menarik tuas, dan menyerahkan barang memakai IK tangan ke titik pegang benda itu. Titik pegang didefinisikan per blok dan per item (data, bisa ditambah mod lain), dengan cadangan titik umum kalau tidak ada. Tangan tidak boleh menembus benda.
- **1907 Ekspresi wajah bertahap:** senyum, cemberut, takut, kaget, sakit, dan capek naik turun pelan lewat penghalus yang sama, kecuali kaget yang naik cepat tapi turunnya tetap pelan. Ekspresi ikut emosi dari otak dan rasa sakit dari sistem tubuh.
- **1908 Suara ikut gerak:** suara langkah keluar tepat saat kaki menapak (dari IK kaki, bukan timer), napas dan gesekan kain ikut irama gerak badan dan pakaian yang dipakai. Memakai sistem suara langkah dan fisika suara yang sudah ada.
- **1909 Jaga jarak pribadi:** NPC menjaga jarak pribadi ke orang lain (lebih dekat untuk keluarga dan teman, lebih jauh untuk orang asing atau yang dibenci). Saat papasan di jalan sempit, salah satu minggir pelan atau memiringkan badan, bukan saling tabrak atau menembus. Dihitung di AI Rust dengan biaya kecil (hanya tetangga terdekat).
- **1910 Variasi gaya jalan:** tiap NPC punya gaya jalan sendiri (panjang langkah, ayunan tangan, posisi bahu, kecepatan) dari umur, tinggi, sifat, profesi, dan suasana hati. Yang tua lebih bungkuk, yang capek atau cedera menyeret kaki, yang senang langkahnya lebih ringan, yang sedih kepala menunduk.
- **1911 Mata mengikuti hal menarik:** NPC melirik orang lewat, suara keras, cahaya, atau barang yang dipegang pemain, lalu kembali ke kerjanya. Memakai urutan mata, kepala, badan dari penghalus reaksi, dengan batas berapa lama boleh menatap (menatap terlalu lama ke orang asing dianggap tidak sopan oleh NPC lain).
- **1912 Gestur saat bicara:** tangan ikut bergerak saat dialog, mengangguk kalau setuju, menggeleng kalau menolak, mengangkat bahu kalau tidak tahu. Banyaknya gestur ikut sifat dan emosi, dan disinkronkan dengan teks atau voice pack.
- **1913 Membawa barang berat mengubah postur:** berat barang dari data item. Barang berat (karung, balok, mayat, peti) dibawa dua tangan atau dipikul, badan condong, langkah pendek dan pelan, dan tidak bisa lari. Memakai sistem berat dan capek yang sudah ada.
- **1914 Tangan menahan saat jatuh:** saat terpeleset atau tersandung, tangan refleks menahan ke arah jatuh sebelum ragdoll mengambil alih, dengan peluang cedera pergelangan atau lengan. Orang pingsan atau tidak sadar tidak menahan.
- **1915 Memegang bagian yang sakit:** NPC memegang atau melindungi bagian tubuh yang sakit dari sistem tubuh (perut dipegangi, lengan luka ditahan tangan lain, kepala dipijit). Tangan yang dipakai memegang luka tidak bisa dipakai kerja.
- **1916 Duduk dan berbaring sesuai tempat:** kursi, bangku, tanah, tangga, dan kasur punya titik duduk dan pose berbeda, dengan variasi selonjor, jongkok, bersila, atau bersandar, sesuai umur, capek, dan cedera.
- **1917 Mengusap keringat dan mengatur napas:** setelah kerja berat atau lari, NPC mengusap dahi, tangan di lutut, napas terengah, lalu pulih bertahap sesuai stamina.
- **1918 Menutup mata saat silau:** keluar dari tempat gelap ke terang atau menatap matahari, NPC menyipit dan menutupi mata dengan tangan beberapa detik. Memakai sistem cahaya dinamis yang sudah ada.
- **1919 Mencari pegangan di tempat sempit atau tinggi:** di tangga, tepi tebing, atau jembatan tanpa pagar, tangan meraih dinding atau pegangan terdekat lewat IK tangan, dan jalan lebih pelan. NPC yang takut ketinggian lebih kaku.
- **1920 Tangan dominan:** tiap NPC punya tangan dominan (sebagian kecil kidal). Kerja, menyerang, mengambil, dan memberi barang memakai tangan itu, dan cedera di tangan dominan menurunkan kemampuan kerja lebih besar.
- **Tes:** ikut poles animasi lewat video dan cek otomatis (kaki tergelincir, tangan menembus benda, langkah tidak pas suara, NPC menembus NPC lain). Biaya per NPC dicatat di log kinerja, gerak sekunder dan IK tangan hanya untuk NPC dekat.

## Optimasi untuk laptop pemilik mod (24 GB RAM, RTX 2050 4 GB VRAM, tanpa shader)
Ini memperluas batas komputasi di lanjutan 3, optimasi AI villager dan log pemakaian lengkap di lanjutan 5, dan kinerja di revisi AI Rust lanjutan 6. Semua angka di bawah adalah perkiraan awal. Ukur dengan log kinerja yang sudah ada di laptop ini pada setelan default, laporkan hasilnya ke pemilik mod, lalu sesuaikan angkanya.

- **Batas waktu per tick:** Minecraft berjalan 20 tick per detik, jadi satu tick punya 50 ms untuk seluruh game (vanilla, chunk, mob, dan mod lain). Mod ini tetap target 8 ms dan maksimal 20 ms per tick di server thread. Listrik, mesin, dan air memakai 3 sampai 5 ms di thread Rust terpisah (lanjutan 8). AI dan sinyal memakai thread pekerja Rust sendiri, dan yang dihitung ke batas 8 ms hanya bagian di server thread: mengambil snapshot, menerapkan perintah, dan validasi.
- **Perkiraan waktu server thread untuk AI (target):** snapshot sekitar 0,8 sampai 1,2 ms, menerapkan perintah dan validasi sekitar 0,8 sampai 1,5 ms, antrean sinyal sekitar 0,2 sampai 0,4 ms. Total AI di server thread sekitar 2 sampai 3 ms.
- **Tingkat AI:**
  - **T1 (sampai 48 blok dari pemain):** AI penuh tiap tick atau tiap 2 tick, semua kelompok A sampai M aktif. Sekitar 40 villager, sekitar 1 sampai 2 ms di thread pekerja.
  - **T2 (48 sampai 128 blok):** keputusan tiap 5 tick, tanpa bark, lirikan, dan kegiatan kecil. Sekitar 150 villager, sekitar 1 ms.
  - **T3 (di luar 128 blok, chunk masih dimuat):** keputusan tiap 20 tick atau lebih, gerak memakai jalur kasar, hanya sinyal berprioritas tinggi.
  - **T4 (chunk tidak dimuat):** simulasi per desa per jam dunia di thread Rust (1876), hampir 0 ms di server thread.
  - Batas jarak dan jumlah villager per tingkat bisa diatur di config. Kalau jatah terlampaui, villager terjauh turun tingkat dulu, bukan semua melambat.
- **Pathfinding:** bagian yang paling berat. Paling banyak 4 sampai 6 pencarian jalur baru per tick (config), sisanya antre sesuai prioritas (darurat dulu). Jalur yang sering dipakai (rumah ke sawah, rumah ke pasar, rumah ke warung) disimpan di cache dan hanya dibuat ulang kalau blok di jalurnya berubah. Kelompok hanya menghitung jalur pemimpinnya (1835), dan kerumunan yang kabur memakai satu flow field (1869).
- **Thread pekerja:** jumlah thread pekerja AI diatur di config, dan bawaannya menyisakan core untuk server thread, render, dan thread listrik. Thread pekerja tidak pernah menyentuh dunia Minecraft, sesuai aturan multithreading di lanjutan 3.
- **Data di luar heap Java:** semua data AI ada di memori Rust (off-heap), sehingga tidak menambah beban garbage collector Java. Java hanya memegang ID dan buffer bersama.
- **RAM:** heap Java disarankan 8 sampai 10 GB, karena lebih dari itu GC cenderung lebih sering bikin patah-patah. Memori Rust untuk mod ini (AI, sinyal, cache jalur, listrik, tubuh) dibatasi lewat config dengan bawaan sekitar 1,5 GB, dan pemakaiannya per sistem tampil di layar debug dan log.
- **Jatah memori AI per villager: 24 KB (permintaan pemilik mod):** jatah data AI tetap 24 MB per 1.000 villager, yaitu 24 KB per villager, sebagai batas yang bisa diatur di config. Ini hanya data AI (identitas, kebutuhan, emosi, sifat, relasi, ingatan, reputasi, gosip, jadwal, ekonomi, barang, rencana, cache rute). Kondisi tubuh, luka, dan organ dihitung terpisah di luar 24 KB, karena ukurannya tergantung seberapa parah lukanya. Semua disimpan di Rust sebagai struct padat dengan angka, bukan teks. Nama dan tulisan hanya diubah jadi teks saat dibuka di layar debug atau dialog.
  - **Bentuk data yang dituju (perkiraan):**

```rust
// Identitas dan status, ~64 B
id: u64, nama_idx: u32, umur_hari: u16, profesi: u8,
desa_id: u32, rumah_pos: [i32; 3], keluarga_id: u32

// Kebutuhan dan emosi, ~64 B (u8 per nilai, 0-255)
lapar, haus, capek, kebersihan, sosial, aman,
senang, marah, takut, sedih, stres, bosan, ...

// Kepribadian tetap, ~16 B
berani, ramah, rajin, jujur, serakah, sabar, ...

// Relasi: 128 kenalan x 16 B = 2 KB
{ orang_id: u64, akrab: i8, percaya: i8, takut: i8,
  utang: i16, jenis: u8, terakhir_ketemu: u16 }

// Ingatan: 256 kejadian x 32 B = 8 KB
{ jenis: u16, pelaku_id: u64, korban_id: u64,
  pos: [i16; 3] (relatif desa), hari: u16,
  kuat: u8 (memudar), emosi: i8, saksi: u8 }

// Reputasi pemain dan gosip: 64 x 16 B = 1 KB
// Jadwal harian: 48 slot x 8 B = 384 B
// Kerja dan ekonomi: ~512 B (gaji, tabungan, utang, majikan, stok)
// Barang milik: 64 x 8 B = 512 B (id barang + jumlah)
// Tujuan dan rencana AI (HTN/GOAP): ~1 KB
// Cache rute jalan: ~2 KB
// Cadangan untuk fitur baru: ~8 KB
```

  - **Contoh satu villager saat dibuka di layar debug (isinya hanya contoh):**

```text
id: 48213  nama: Sarmin  umur: 34 th (hari ke-4.080)
profesi: petani  desa: Karangsari  rumah: (120, 64, -85)
keluarga: #702 (istri Warsih, anak Joko 9 th)

kebutuhan: lapar 140  haus 60  capek 190  bersih 120
           sosial 80  aman 230
emosi:     senang 90  marah 20  takut 10  sedih 150
           stres 170  bosan 40
sifat:     berani 120  ramah 200  rajin 220  jujur 210
           serakah 30  sabar 160

relasi (128 slot, 37 terisi):
  Warsih    istri      akrab +120  percaya +110
  Darto     tetangga   akrab  +60  utang -15 perak
  Pak Lurah atasan     akrab  +20  takut   +30
  Pemain    pengembara akrab  +40  percaya  +25
  ...

ingatan (256 slot, 91 terisi):
  hari 4.075  pemain nolong panen     kuat 180  emosi +60
  hari 4.071  sapi Darto mati sakit   kuat 120  emosi -30
  hari 4.060  bandit rampok pasar     kuat 240  emosi -110 (saksi)
  hari 3.990  anak lahir              kuat 255  emosi +127
  ...

reputasi pemain: penolong +45, pernah dilihat mencuri 0
gosip dibawa: "bandit di hutan utara" (dari Darto, hari 4.061)

jadwal: 05.00 bangun, 06.00 sawah, 12.00 makan,
        13.00 sawah, 17.00 pulang, 19.00 warung kopi, 21.00 tidur
ekonomi: tabungan 82 perak, utang ke bank 30 perak (cicil 2/minggu)
         gaji panen 4 perak/hari, majikan: sawah sendiri
barang:  cangkul besi x1, benih padi x40, roti x3, ...
rencana: panen sawah timur -> jual ke pengepul -> bayar cicilan
rute cache: rumah->sawah, sawah->pasar, rumah->warung
```

  - **Kalau satu villager melewati 24 KB:** yang dipangkas lebih dulu, berurutan: (1) ingatan yang paling lemah dan paling lama, dengan ingatan kuat seperti kematian keluarga atau diselamatkan tetap dijaga; (2) ingatan kecil yang mirip digabung jadi satu (misalnya lima kali disapa pemain jadi satu ingatan dengan penghitung); (3) gosip yang paling lama dan sudah tersebar; (4) relasi dengan kenalan yang paling jarang bertemu dan paling netral; (5) cache rute yang paling jarang dipakai, yang bisa dihitung ulang. Data keluarga, utang, rumah, dan ingatan yang dipakai hukum (catatan saksi yang masih aktif) tidak pernah dipangkas. Ingatan yang sudah pudar bisa dipadatkan ke ringkasan kecil di ingatan bersama desa (1866). Pangkas berjalan di thread pekerja saat villager menyentuh 90 persen jatah, bukan saat penuh.
  - **Hitungan dunia:** 1.000 villager kira-kira 24 MB, 5.000 villager kira-kira 120 MB, jadi masih kecil dibanding RAM 24 GB. Data ini ikut aturan ukuran dunia (60 MB per desa dan batas dunia 5 GB) dan disimpan terkompresi di disk.
  - **Tes:** unit test di Rust yang memastikan ukuran struct sesuai target, dan uji 1.000 dan 5.000 villager yang mencatat pemakaian memori AI di log.
- **Data per sistem lain (perkiraan):** sinyal aktif sekitar 32 sampai 48 byte per sinyal dengan antrean bawaan 4.096 sinyal (kurang dari 200 KB), cache rute desa dibatasi config (bawaan 64 MB untuk seluruh dunia), ingatan bersama desa beberapa KB per desa, dan ingatan hewan beberapa byte per hewan.
- **VRAM 4 GB, jatah mod 2 GB, tanpa shader:** tubuh yang beranimasi penuh di layar sekitar 40 sampai 60 orang. Di luar itu tulang diupdate lebih jarang (setengah atau seperempat frame), lalu pakai model lebih sederhana dengan tulang lebih sedikit, dan yang sangat jauh memakai pose sederhana tanpa lapisan pose tambahan. Data tulang tiap tubuh kecil (puluhan tulang, beberapa KB per tubuh), jadi yang paling makan VRAM tetap tekstur dan model, yang mengikuti aturan atlas, instancing, dan LOD di lanjutan 6. Ekspresi wajah dan lirikan hanya untuk orang yang dekat kamera.
- **Hemat lain:** bark, lirikan, kegiatan kecil, dan ekspresi wajah hanya di T1. Templat dialog dan bark disimpan sekali dan hanya ID-nya yang dipakai per villager. Ingatan bersama desa dipakai alih-alih salinan per orang (1866). Mood desa satu angka per desa (1867).
- **Log kinerja:** waktu tiap kelompok A sampai M, sistem sinyal, pathfinding (jumlah per tick, antrean, cache hit), jumlah villager per tingkat, memori AI per villager dan total, dan VRAM untuk tubuh dicatat terpisah di log kinerja dan overlay debug. Fitur yang membuat tick melewati batas dioptimasi dulu sebelum lanjut.

## Tes
- **GameTest headless:** saksi lari ke pos dan laporan sampai, penyelidikan mengikuti jejak, kelompok berjalan dan menunggu yang lambat, kerumunan kabur tanpa saling tembus, antrean tertib, kuda kaget menjatuhkan penunggang, sinyal lonceng membuat warga mengungsi, sinyal dari blok sensor menyalakan redstone, dan pemancar sinyal dari redstone memanggil penjaga.
- **Uji desa satu hari dunia:** diam di desa satu hari dunia dan laporkan perilaku yang kaku, berulang, atau tidak masuk akal, sesuai mode observasi di lanjutan 3.
- **Uji beban di laptop pemilik mod:** 100, 300, dan 1.000 villager di beberapa desa, dengan dan tanpa Terralith, Tectonic, dan YUNG's, laporkan waktu tick rata-rata dan terburuk, waktu tiap kelompok, memori AI, dan VRAM.
- **Uji multiplayer:** dua klien melihat reaksi, sinyal, dan kerumunan yang sama.

## Daftar tahap untuk lanjutan 9
Ikut daftar tahap di lanjutan 8. Tahap 29 (tambang yang lebih hidup) tetap paling akhir, jadi tahap di bawah dikerjakan setelah tahap 28 dan sebelum tahap 29. Aturan semua fitur dan tes dari lanjutan 7 berlaku di semua tahap ini.
- **Tahap 28a, rombak animasi semua mob dan villager NPC manusia:** sistem pose yang sama untuk semua mob vanilla, model dan set gerakan per mob, lapisan prosedural, villager tampil sebagai NPC manusia (cara 2) dengan perbaikan bug lengan bersilang, penghalus reaksi dan penghalus animasi, gerak alami tambahan 1901 sampai 1920, sambungan ke sistem tubuh dan ragdoll, dan poles animasi lewat video sampai disetujui pemilik mod. Dikerjakan pertama karena semua kelompok AI butuh animasi ini.
- **Tahap 28b, dasar AI baru:** tingkat AI T1 sampai T4, jatah 24 KB per villager dan aturan pangkas, sistem sinyal dua arah dengan blok sensor dan pemancar, API sinyal untuk mod lain, dan overlay debug.
- **Tahap 28c, kehidupan harian:** kelompok A (rutinitas), K (bicara, emosi, ingatan), dan L (keramaian).
- **Tahap 28d, interaksi dan reaksi:** kelompok B (menyapa dan interaksi) dan C (kesadaran dan reaksi).
- **Tahap 28e, hukum dan reputasi:** kelompok D (saksi, laporan, hukum, termasuk telepon kabel) dan E (reputasi).
- **Tahap 28f, jalan dan kelompok:** kelompok F (kejadian di jalan) dan G (kelompok dan geng).
- **Tahap 28g, pertarungan, hewan, dan ekonomi:** kelompok H (pertarungan), I (hewan), dan J (ekonomi yang terlihat).
- **Tahap 28h, teknik dan uji akhir:** kelompok M (animasi kontekstual dan transisi halus untuk semua kelompok), uji beban, dan laporan kinerja ke pemilik mod.
