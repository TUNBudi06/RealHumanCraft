# Tahap 5: zombie, AI mob di Rust, dan medis zombie

Status: **selesai sebagian**. Yang belum ada tercantum di bawah.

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

## Belum ada

- AI bawaan mob lain belum dipindah ke Rust, dan belum ada setelan AI per mob atau file JSON perilaku luka per mob.
- Model zombie belum dibuat ulang (rahang 3D, daging copot lebih banyak, kepala pecah, warna darah zombie, urat di korban terinfeksi).
- Zombie bekas pemain belum bisa disembuhkan; serum belum butuh sampel dari zombie.
- Tarikan kamera saat dicengkeram dan digigit.
- Isolasi, karantina, dan dokter menunggu klinik (tahap 9).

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
