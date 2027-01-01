# Titik lemah mob dan pisau pemutus anggota badan (1 Januari 2027)

Dua permintaan pemilik mod di `prompt-lanjutan-10.md` (titik lemah 19:04, pisau potong 15:50). Semua keputusan di Rust (`native/wounds/src/blade.rs`, `hit.rs`, `sever.rs`); Java hanya mengirim senjata apa yang memukul dan titik lemah tubuh mana, lalu menjalankan hasilnya. Tanpa HP: yang membunuh adalah kerusakan tubuh.

## Yang dikirim Java (Hitboxes.java, 5 angka baru di kepala pukulan)

- Jenis bilah: 0 tidak diketahui, 1 pisau, 2 pedang (juga pedang besar), 3 kapak, 4 tombak; dari `Fighting.Arm.of`, jadi senjata mod lain lewat tag `weapon/*` ikut.
- Bahan: kayu, batu, besi, emas, berlian, netherite (0 untuk yang lain), dan seberapa aus (durability terpakai).
- Titik lemah: 1 inti slime dan magma cube, 2 jantung warden, 0 tidak ada; dan nomor organ jantung (inti) di anatomi.
- Hasil pukulan punya angka baru "mati seketika"; kalau 1, `Injuries.struck` langsung mematikan.

## Inti slime dan magma cube

- Tusukan yang jalurnya menembus inti langsung membunuh. Tebasan membunuh kalau masih ada tenaga saat sampai di inti.
- Pukulan tumpul, atau yang mengenai bagian lain, hanya merusak dan memecah jeli seperti sebelumnya (slime juga tetap mati kalau jelinya habis).

## Jantung warden

- Hanya tusukan pedang netherite yang lurus (tidak menyerempet) dan jalurnya menembus jantung yang langsung menewaskan warden. Pedang berlian, tebasan, kapak, atau pukulan lain tetap ikut aturan kesehatan biasa.

## Pisau dan bilah lain memutus anggota badan

- Berlaku untuk bilah yang dikenal (pisau, pedang, kapak, tombak) saat menebas. Bilah yang tidak dikenal tetap memakai aturan lama.
- Satu sabetan cukup kalau kena sendi (pangkal lengan atau paha, siku, lutut, pergelangan, leher) dengan tenaga cukup: di sendi bilah lewat di antara tulang, jadi butuh sekitar sepertiga tenaga dibanding memotong tulang di tengah.
- Di tengah tulang, anggota badan baru putus setelah beberapa sabetan: begitu tulang dan otot sudah teriris sekitar 85%, sabetan yang lebih kecil menyelesaikannya.
- Yang dihitung: tenaga pukulan (kekuatan pemegang sudah ada di dalamnya), ketajaman bahan (kayu paling tumpul, netherite paling tajam, makin aus makin tumpul), jenis bilah (kapak paling berat, pisau ringan, tombak paling sedikit), sudut (menyerempet jauh lebih lemah), dan tebal bagian tubuh (paha lebih sulit dari lengan bawah).
- Contoh dari tes: pisau besi dengan tenaga 10 di lutut memutus betis sekali sabet, di tengah tulang kering tidak; pedang besi tenaga 8 di tengah paha butuh beberapa sabetan.

## Cara mengecek di laptop

1. `cd native && cargo test -p rhc_wounds` (41 tes, 6 tes baru: bilah, titik lemah, pisau di lutut, sabetan berulang).
2. `./gradlew build` lalu `./gradlew runGameTestServer`: tes lama luka dan pertarungan harus tetap lulus (`HEADER` 28 dan `RESULT` 17 sekarang).
3. Di game:
   - `/summon slime ~ ~ ~ {Size:3}`: tusuk (serangan tusuk pedang atau pisau) tepat di tengah badan, slime mati sekali tusuk; pukul pinggirnya, hanya terluka.
   - `/summon warden`: pedang netherite, serangan tusuk ke dada, warden mati; pedang berlian tidak.
   - Villager atau zombie: pisau besi, sabet lutut atau siku, anggota badan bisa putus sekali sabet kalau tenaga penuh (charge), di tengah tulang butuh beberapa kali.

## Yang belum

- Animasi FPP dan TPP khusus untuk menusuk inti atau jantung, efek inti slime pecah, dan jantung warden yang berkelip belum dibuat (animasi tusuk dan tebas yang ada tetap dipakai).
- Cabut paksa anggota tubuh saat grab belum dikerjakan.
