# Tahap 5: zombie, AI mob di Rust, dan medis zombie

Status: **selesai**, kecuali isolasi, karantina, dan dokter yang menunggu klinik di tahap 9. Sisa terakhir dikerjakan 2 Januari 2027, lihat "Sisa tahap 5" di bawah.

## Yang sudah jadi

- **Indra dan perilaku zombie** dihitung Rust (crate `mind`): melihat, mendengar lari dan ledakan, mencium darah, ikut gerombolan, ragu di tempat terang, merangkak lambat tanpa kaki.
- **Cengkeram dan gigit.** Tekan sneak 3 kali atau pukul zombienya untuk lepas. Di korban yang tumbang, dua zombie bisa mencabik anggota badan.
- **Infeksi.** Gigitan ketiga menularkan (bisa diatur). Mencuci luka di air segera bisa membatalkan satu gigitan.
- **Gerombolan.** Zombie yang muncul sendiri dibatasi 2 per area; darah, suara, mayat, atau malam sial mendatangkan 5 sampai 8.
- **Mayat.** Dimakan zombie, bisa dibakar. Pemain yang mati karena infeksi bisa bangkit (`zombiesRise`, bawaan mati).
- **Serum zombie, serum luka, tes darah.**
- **Mob luka.** Hewan lari dari penyerangnya, monster jadi lebih cepat.
- **Tampilan zombie.** Tiga tahap busuk di atas model asli: urat gelap, daging terbuka, rusuk, gigi, mata keruh atau merah yang samar terlihat di gelap, liur, lalat.
- **Pencari jalan Rust** untuk zombie yang menuju suara atau bau (`rustPaths`, bawaan nyala).

## Sisa tahap 5 (selesai 2 Januari 2027)

- **AI mob lain di Rust:** sudah dikerjakan di tahap K3 (`tahap-k3.md`).
- **Rahang 3D:** zombie, husk, dan drowned punya rahang sendiri yang berengsel di bawah telinga, dengan gigi dan mulut gelap di belakangnya. Rahangnya mengunyah pelan, menganga lebar saat memburu, dan sebagian zombie tua rahangnya menggantung lepas. Warna rahang ikut jenisnya.
- **Daging copot:** mulai tahap busuk 1, sobekan daging menggantung di lengan dan dada. Sobekannya selalu menjuntai ke bawah dan berayun mengikuti gerak.
- **Kepala pecah:** tengkorak yang tulangnya kena pukulan keras (`head.bone` di atas 0,25) terlihat retak dengan luka merah.
- **Darah zombie:** cipratan dan tetesan darah zombie sudah cokelat kehitaman dan kental sejak dulu. Sekarang luka 3D di badan zombie juga gelap dan kering, tidak merah segar.
- **Urat di korban terinfeksi:** infeksi zombie (`vital.zombie`) sekarang dikirim ke klien dan dilukis di kulit pemain sebagai urat gelap yang berkelok dan bercabang. Makin parah infeksinya, makin banyak uratnya. Lukisannya sama di CPU dan GPU.
- **Serum butuh sampel:** klik kanan zombie yang mati, diikat, dipegang, atau tumbang dengan botol kaca untuk mendapat Sampel Darah Zombie. Resep serum zombie sekarang memakai sampel ini sebagai ganti daging busuk.
- **Zombie bekas pemain bisa disembuhkan:** zombie yang bangkit dari pemain diberi tanda. Suntik serum ke zombie itu (klik kanan dengan serum) saat dia diikat, dipegang, atau tumbang. Dia meronta 10 detik. Kalau pemainnya masih gentayangan, pemain itu hidup lagi di tubuh itu tanpa infeksi, dan perlengkapannya kembali. Kalau pemainnya sudah respawn atau tidak online, tubuh itu jadi tenang sebagai mayat dan perlengkapannya jatuh.
- **Tarikan kamera:** waktu dicengkeram zombie, pandangan tertarik sedikit ke arahnya, dan tersentak setiap kali digigit. Kuatnya ikut setelan efek kamera.

## Belum ada

- Isolasi, karantina, dan dokter menunggu klinik (tahap 9).
- Rahang 3D untuk zombie villager belum disesuaikan dengan kepala villager.

## Tes tambahan

- Rust: `the_infection_shows_as_veins_that_spread`.
- GameTest: `aRisenPlayerIsCuredWithSerumFromZombieBlood`.
- Klien sudah dicoba dengan screenshot otomatis: rahang terlihat di zombie dan husk.

## Serangan yang terlihat dan villager yang bangkit

- Cengkeram dan gigitan terlihat: tangan zombie meraih korban, badan condong, kepala menyambar; korban mendorong dan tersentak (`Clutch.java`).
- Villager yang tidur tetap berbaring sampai digigit (tidak melihat zombie datang). Zombie membungkuk ke ranjang lalu menggigit (Rust: `BITES_SLEEPER`). Korban masih berbaring sebentar, meronta, lalu bangun dan lari.
- Villager yang mati karena zombie (langsung, kehabisan darah, atau infeksi) bisa bangkit jadi zombie villager 5 sampai 15 detik kemudian: sulit normal 50%, hard 100%, easy tidak. Pekerjaan, dagangan, nama, anak-anak, wajah, bekas luka, dan anggota yang hilang ikut terbawa. Mayat yang dibakar, dibawa, dibersihkan, atau tanpa kepala tidak bangkit.
- Untuk yang tidur di ranjang, zombie mengincar leher pada tubuh yang tergambar (bukan titik di bantal, dan bukan tempat ia berdiri): berhenti di sisi ranjang, membungkuk, dan menggigit leher. Kotak tubuh dan kotak bagian tubuh kini rebah memanjang di ranjang (`Hitboxes`), jadi pukulan, luka, dan darah mengikuti. Villager yang digigit di ranjang tidak lagi terdorong miring ke dalam kasur.
- Batas: antrean bangkit tidak disimpan, jadi mayat tetap mayat kalau dunia ditutup sebelum waktunya. Kalau mayat dimatikan di setelan (`corpseMinutes` 0), dipakai perubahan bawaan game.

## Cara mencoba

| Coba | Yang harus terjadi |
|---|---|
| Survival, `/summon zombie` di dekatmu | Zombie mencengkeram, lalu menggigit |
| Tekan sneak 3 kali saat dicengkeram | Lepas |
| Digigit 3 kali, lalu pakai tes darah | Tertulis terinfeksi |
| Pakai serum zombie segera | Biasanya sembuh |
| Lari atau ledakkan TNT jauh dari zombie | Zombie mendatangi |
| Lihat zombie dari dekat | Mata keruh dan urat; makin lama makin busuk |
| Bakar mayat | Berasap, tinggal tulang |
| `/demo fight_bed_bite` | Husk menggigit villager yang tidur, ia bangun dan lari |
| `/demo fight_turn` | Villager mati kehabisan darah lalu bangkit |

## Ukuran

- Jalan 12 balok melewati tembok: Rust sekitar 0,16 ms, bawaan Minecraft sekitar 0,35 ms. Di lantai polos keduanya hampir sama. Rust sekarang jadi bawaan (`rustPaths`): mengerti pintu terbuka, pagar, api, air dalam, anak tangga, dan menyerahkan ke pencari Minecraft kalau tidak bisa lebih dekat lagi (misalnya pintu tertutup). Belum bisa memanjat tangga, berenang, atau mencari jalan memutar yang lebih jauh dari 12 balok.
- AI zombie: di bawah 0,2 ms per tick.
- Uji 20 pemain dan 100 mob: sesudah dihemat, median **2,0 ms** (1,8 sampai 2,6 ms) dari 20 kali jalan, dibanding 2,45 ms sebelumnya. Target 2 ms masih sering terlewat sedikit. Penghematannya: pemeriksaan "siapa menyenggol badan" sekali per tick, dan fisika 5 langkah (bukan 8) untuk badan yang jauh dari pemain atau saat lebih dari 16 badan bergerak bersamaan.
- RAM dan FPS belum diukur ulang untuk tahap ini.
