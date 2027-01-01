# Perbaikan bug tangga, pintu, dan iron golem (1 Januari 2027)

Tiga bug dari tes main di `prompt-lanjutan-10.md`. Semua keputusan ada di Rust (`native/mind`), Java hanya mengumpulkan data dan menjalankan hasilnya.

## 1. Zombie di tangga berputar-putar

Penyebab yang ketemu di `native/mind/src/drive.rs`:

- **Naik tangga dari samping atau belakang.** Jalur A* boleh naik ke anak tangga dari sisi mana pun, tapi gerak menahan lompatan di semua tangga. Dari samping atau belakang tangga setinggi satu blok penuh, jadi mob mentok terus dan terlihat berputar di tempat. Sekarang lompatan hanya ditahan selama mob tidak terbentur; kalau terbentur, ia naik seperti ke blok biasa.
- **Berdiri di setengah bawah anak tangga.** Kaki di ketinggian 0,5 dianggap di dalam blok tangga, jadi pencarian jalan baru dimulai dari dalam tangga. Sekarang mulai dari atas tangga itu.
- **Ladder dan sulur.** Mob yang tidak bisa memanjat dinding berdiri diam di bawah ladder, karena tujuannya tepat di atas kepala dan tidak ada yang mendorongnya. Sekarang ia mendorong ke dinding di belakang ladder dan melompat, cara game memanjat.

Tes Rust (simulasi fisika tangga dengan setengah bawah dan setengah atas): naik dari depan, dari samping, turun, tangga satu lebar di antara tembok, mulai dari setengah anak tangga, dan naik ladder.

## 2. Zombie pindah target saat pintu ditutup

Modul baru `native/mind/src/pursue.rs`:

- Zombie tetap mengejar target yang tidak terlihat selama masih mendengar (langkah, lari, pukulan; teredam pintu), mencium (darah, atau dari jarak 3 blok), atau belum 60 detik sejak terakhir merasakannya.
- Tanpa suara atau bau, ia pergi ke tempat terakhir melihat target. Dengan suara atau bau, ia menuju target.
- Selama mengejar target yang tak terlihat, ia hanya pindah ke mangsa lain yang jaraknya 3 blok atau kurang.
- **Gedor dan dobrak pintu (2201, 2202):** pintu kayu jebol setelah 12 detik di hard, 18 detik di normal, 24 detik di easy. Pintu besi 5 kali lebih lama, dan hanya digedor kalau zombie tahu ada orang di baliknya. Tiap zombie lain di pintu yang sama menambah kecepatan 50%, maksimal 4 zombie. Tidak merusak apa pun kalau gamerule `mobGriefing` mati atau difficulty peaceful.
- **Cari jalan memutar (2205):** pintu kayu diberi biaya jalan tambahan dan pintu besi jauh lebih tinggi, jadi kalau ada jalan lain yang tidak terlalu jauh, jalan itu yang dipilih.

## 3. Iron golem diam saat warga diserang

Modul baru `native/mind/src/guard.rs`, dipanggil tiap 5 tick:

- Villager yang terluka dalam 10 detik terakhir "berteriak". Golem dalam jarak 48 blok berlari ke sana dengan kecepatan penuh.
- Siapa pun yang melukai villager, atau sedang mengincar villager atau golem, diserang lebih dulu daripada monster yang lebih dekat, sampai jarak 32 blok. Monster biasa tetap 16 blok.
- Pemain yang dibenci desa (reputasi -100 atau kurang) atau yang membuat golem marah tetap diserang, seperti aturan game.

## Cara mengecek di laptop

1. `./gradlew build` lalu `./gradlew runGameTestServer`. Tes baru ada di `AiTests.java`: `aGolemGoesFirstForWhoHurtsAVillager` dan `aZombieKeepsAfterSomeoneBehindAShutDoor`. Tes lama tangga (`stairsbyrustai`) dan pintu juga harus tetap lulus.
2. Di game (difficulty normal):
   - Bangun tangga dari samping rumah, berdiri di atasnya, lalu `/summon zombie` di bawah. Zombie harus naik tanpa berputar, juga dari samping. Coba ladder di tembok juga.
   - Biarkan zombie melihatmu, lalu masuk rumah dan tutup pintu kayu. Zombie harus tetap menggedor sampai pintu retak lalu jebol. Diam di jarak jauh dari pintu: setelah sekitar 60 detik zombie menyerah.
   - Di desa dengan iron golem, `/summon zombie` di dekat villager yang jauh dari golem. Golem harus berlari ke arah villager dan menyerang zombie itu.

## Yang belum

- Animasi naik dan turun tangga serta ladder yang realistis untuk semua makhluk (permintaan 1 Januari 2027 20:37): belum dikerjakan. Belum ada animasi ladder sama sekali, jadi perlu dibuat dan dicek di klien.
- Tim penjaga, barikade, menahan pintu, dan sisa nomor 2201-2210 lainnya.
