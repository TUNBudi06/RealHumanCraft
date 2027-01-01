# Animasi naik dan turun tangga, ladder, sulur, dan scaffolding (1 Januari 2027)

Permintaan pemilik mod 1 Januari 2027 20:37: naik dan turun tangga blok serta ladder yang realistis, apa pun gerakannya harus realistis. Semua keputusan gerak ada di Rust (`native/motion/src/climb.rs`); Java (`Motion.java`) hanya mengirim apa yang ada di bawah kaki dan menggerakkan model. FPP dan TPP memakai model yang sama (kamera di kepala model TPP), jadi tangan yang memegang anak ladder juga terlihat dari mata sendiri.

## Ladder, sulur, dan scaffolding

- Tangan dan kaki memegang anak ladder satu per satu dan diam di tempatnya selama badan naik melewatinya, lalu pindah ke anak yang lebih tinggi. Tangan lepas sedikit dari anak ladder saat berpindah, siku turun saat tangan di depan bahu, lengan lurus ke atas saat meraih tinggi.
- Badan berputar menghadap dinding ladder (kecuali badan pemain sendiri di FPP, supaya pandangan tidak ikut berputar). Kepala melihat ke atas saat naik, sesekali ke bawah mencari anak berikutnya saat turun.
- Cara memanjat (dipilih acak berbobot, tidak pernah sama dua kali berturut-turut, juga setelah turun dan naik lagi, dan berganti tiap 1,5 sampai 3,5 siklus):
  1. Silang: tangan kanan bersama kaki kiri, lalu sebaliknya (paling sering).
  2. Satu sisi: tangan dan kaki sisi yang sama bersama.
  3. Hati-hati: satu anggota badan per langkah, tiga selalu memegang (lebih sering saat turun, di sulur, dan di scaffolding).
  4. Bersemangat: raihan panjang, gerak cepat, kepala tegak (hanya naik, jarang kalau capek).
  5. Capek: pinggul menjauh dari ladder, kepala menunduk, lengan lurus di antara tarikan.
  6. Menyayangi kaki: kaki yang luka hanya ikut dan bergerak jauh lebih sedikit, lengan yang menarik; badan goyah (kaki yang luka juga selalu bergerak lebih sedikit di cara lain).
  7. Zombie: telat, tangan menampar anak ladder, kadang kaki terpeleset lalu naik lagi, badan goyah.
  8. Merosot: turun cepat dengan kaki di sisi ladder dan tangan longgar di dada (kadang dipilih saat turun, selalu kalau turun lebih cepat dari memanjat biasa).
- Variasi kecil tiap siklus: besar raihan 90-110% dan waktu tiap tangan dan kaki sedikit telat atau cepat, jadi dua siklus tidak pernah sama persis.
- Diam di ladder (berhenti atau jongkok): 10 variasi kecil bergantian tiap 1,8 sampai 4,2 detik: menoleh kiri, menoleh kanan, melihat ke bawah, melihat ke atas, ganti pegangan kanan, ganti pegangan kiri, bersandar ke ladder, mengibas lengan kanan, mengibas lengan kiri, membetulkan pijakan. Lepas satu tangan hanya kalau dua tangan ada.
- Satu lengan hilang: lengan itu tergantung, badan miring ke lengan yang memegang. Kedua lengan hilang: dada menempel ke ladder.
- FPP: pandangan turun naik sedikit tiap tarikan, dan turun saat kaki terpeleset.

## Tangga blok

- Kaki menapak tepat di tengah anak tangga, dihitung dari posisi di sepanjang arah tangga (bukan dari jam), jadi langkah selalu pas dengan anak tangga. Pinggul naik dan turun mengikuti kaki, dan lompatan tinggi bawaan Minecraft setiap setengah blok dihilangkan dari model.
- Naik: kaki depan diangkat tinggi melewati bibir anak tangga, pinggul baru naik saat kaki depan mendorong, badan condong ke depan. Turun: kaki depan menjulur ke bawah sementara lutut belakang menekuk menahan berat, badan sedikit tegak ke belakang, mata ke anak tangga.
- Cara melangkah (acak berbobot, tidak sama dua kali berturut-turut, berganti tiap 4 anak tangga): bergantian kaki, selalu kanan dulu, selalu kiri dulu, tergesa-gesa (lebih sering kalau lari), waspada (mata ke anak tangga, lebih sering saat turun, tangan sedikit terbuka saat turun), berat (satu tangan menekan lutut depan, kalau capek), zombie (kaku, tersendat, goyah).
- Kaki luka: naik dengan kaki sehat dulu, turun dengan kaki yang sakit dulu, seperti yang diajarkan fisioterapi.
- Tiap anak tangga sedikit beda: tinggi ayunan kaki dan condong badan 92-108%.

## Cara mengecek di laptop

1. `./gradlew build` lalu `./gradlew runGameTestServer` (tidak ada tes GameTest baru untuk ini; tes lama harus tetap lulus, termasuk `rustErrorsNeverStopTheGame` yang memakai ukuran baru `Motion.INPUT` 39 dan `Motion.OUTPUT` 86).
2. `cd native && cargo test -p rhc_motion` (70 tes, 14 di antaranya tes baru climb).
3. Di game, F5 (TPP):
   - Pasang ladder di tembok 10 blok, naik dan turun beberapa kali. Cek: badan menghadap tembok, tangan di anak ladder dan tidak ikut naik saat memegang, kaki menapak, cara memanjat berganti. Kalau badan malah membelakangi tembok, tanda putaran di `Motion.climb` (baris `pose.mulPose(Axis.YP.rotation(turn))`) perlu dibalik.
   - Berhenti di tengah ladder (jongkok): harus ada gerakan kecil bergantian.
   - Turun ladder dengan menahan tombol mundur: sesekali merosot.
   - Naik dan turun tangga batu panjang: kaki harus tepat di anak tangga, badan tidak melompat-lompat. Kalau kaki menapak di udara setengah anak tangga, cek `along` di `Motion.climbs` (tangga menghadap utara dan timur).
   - Beri diri kaki patah (`/bodysim` atau luka dari jatuh): naik tangga dengan kaki sehat dulu.
   - `/summon zombie` dan `/summon villager` di bawah ladder dan tangga: zombie memanjat dengan kikuk, villager (kalau modelnya manusia) seperti pemain.
4. F5 ke FPP: naik ladder sambil melihat ke depan, tangan harus terlihat meraih anak ladder dan pandangan tidak berputar.

## Yang belum

- Makhluk yang bukan berbentuk manusia (laba-laba, hewan berkaki empat) belum punya animasi tangga sendiri; ini hanya untuk model berbentuk manusia (pemain, villager manusia, zombie, skeleton, piglin, dan sejenisnya).
- Jatuh dari ladder dan terjungkal di tangga sudah dibuat, lihat `docs/jatuh-dari-tangga.md`. Naik dari air ke ladder belum.
