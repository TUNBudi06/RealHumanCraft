# Tahap 4: gore dan efek 3D

Semua bentuk dihitung Rust (crate `gore`, `wounds`, `blood`). Sesuai pesanmu "jalankan sampai selesai", tiap efek tidak menunggu persetujuanmu; tiap langkah tetap dipotret dari FPP dan TPP, dan kamu bisa minta diubah kapan saja.

## Yang sudah jadi

- **Potongan.** Penampang 3D (kulit, lemak, otot, pembuluh, tulang), 28 titik potong, potongan jadi benda berfisika yang bisa diambil, anggota setengah putus menggantung, jari dan telinga.
- **Luka berkedalaman.** Sayatan, lubang (keluar lebih robek), gigitan, cakaran sejajar, luka bakar bertahap, bengkak dan penyok, tulang menonjol, rusuk, usus, retak tengkorak, serat otot. Luka di tempat sama menyatu. Tulang bengkok membuat anggota badan miring.
- **Darah.** Tetes berbentuk kubus, cipratan yang menunjukkan arah, jejak kaki berdarah, tetesan dari potongan dan senjata, cap tangan, kabut pada cipratan besar, darah di layar (usap dengan **G**).
- **Tampilan tubuh.** Pucat, bibir dan jari kebiruan, meringis, mata tertutup, air mata dan keringat, gemetar, pandangan buram sesaat saat melihat luka parah sendiri.
- **Mayat.** Menghijau seiring waktu (lambat di tempat beku, cepat di panas atau air), lalat, serigala liar dan rubah ikut memakan, meninggalkan tulang. Stetoskop pada mayat memberi perkiraan waktu kematian, jenis senjata, dan luka pertahanan.
- **Jejak di dunia.** Duri dan kaktus menggores, jatuh membuat lutut dan telapak lecet, stalagmit menusuk, ledakan melempar serpihan, pedang dan panah menggores balok, jejak pincang, perban 3D.
- **Pengaturan.** `gore` (tanpa merah / daging dan tulang / lengkap), `deepWounds`, `cameraBlood`, `blood`. Di keramaian, luka 3D hanya digambar untuk yang terdekat dan jumlahnya dibatasi.

## Cara mencoba

| Coba | Yang harus terjadi |
|---|---|
| `/bodysim amputate left_forearm` | Lengan bawah lepas dengan penampang, jatuh ke tanah |
| `/bodysim hit chest cut 12` | Sayatan berongga di dada, darah mengalir |
| `/bodysim hit left_forearm blunt 24` | Bengkak; kalau patah, anggota badan miring |
| Dipukul zombie | Memar dengan goresan cakar |
| `/bodysim set blood 70` | Kulit dan bibir pucat |
| Bunuh mob, lalu `/bodysim rot 80` di dekatnya | Mayat menghijau, lalat |
| Stetoskop pada mayat | Sebab, perkiraan waktu, jenis senjata |
| Jatuh dari 5 balok | Lutut atau lengan lecet |

## Ukuran (MSI Thin GF63, dunia datar, 100 mob)

| | Sebelum tahap 4 | Sesudah |
|---|---|---|
| FPS Intel: 100 mob / berdarah / mati | 290 / 356 / 330 | 217 / 254 / 239 |
| FPS RTX 2050 | 301 / 410 / 413 | 514 / 602 / 611 |
| RAM Java | 490–860 MB | 487–800 MB |
| RAM Rust | 0,7–1,0 MB | 0,2–1,0 MB |
| Tambahan server, 20 pemain + 100 mob (GameTest) | 1,3–1,7 ms | 1,4–1,7 ms; naik sampai 2,9 ms saat komputer sibuk |

Angka FPS naik-turun cukup besar antar percobaan, jadi bandingkan kasarnya saja. Di Intel luka 3D memakan FPS paling banyak.

## Batasan

- Goresan di balok belum kulihat di layar (di foto tertutup panahnya); lalat baru terlihat sebagai titik kecil.
- Wajah berekspresi, pucat, dan jari kebiruan hanya pada pemain; mob hanya mendapat luka 3D (yang berbentuk manusia) dan warna busuk.
- Belum ada: darah kering mengelupas, denyut leher, bekas suntikan, rambut kusut, muntah, cakaran zombie di pintu, mayat membengkak, luka telapak karena memegang bilah, salju menahan noda.
- Menyambung potongan, kotak es, meja operasi, monitor, defibrilator, model villager dan zombie baru ada di tahap 5–12. Luka tembak dari mod senjata di tahap 12.
- Belum dites dengan dua pemain di server dedicated (perlu persetujuan EULA darimu).

## Acuan

Mod "Limb by Limb" hanya jadi acuan teknik: kolom robek setengah piksel, lapisan jaringan, baju robek di tempat lain dari kulit, helai serat, mode tanpa merah, mesh yang disimpan, rantai tulang belakang, dan putus bertahap. Tidak ada kode, tekstur, model, atau nama yang disalin.
