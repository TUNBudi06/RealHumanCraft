# Penawar bius dan antibiotik (bagian 4)

Dua obat suntik baru, plus audit semua item medis.

## Cara pakai di game

- **Penawar bius** (`anaesthetic_reversal`): tahan klik kanan ke diri sendiri atau pasien, suntik di otot lengan atas atau paha, sama seperti pereda nyeri. Bius umum dari masker keluar dari darah jauh lebih cepat, jadi pasien bangun lebih cepat. Bius lokal di satu tempat juga hilang lebih cepat. Dua dosis sekaligus membuat pasien bangun kaget dengan jantung berdebar (adrenalin naik).
- **Antibiotik** (`antibiotic`): suntik dengan cara yang sama. Selama sekitar 20 menit di darah, kuman di setiap luka ditekan terus, berapa pun kekuatan tubuh sendiri. Tidak menyembuhkan gigitan zombie (itu tetap pakai penawar zombie atau amputasi).
- Resep: penawar bius = iron nugget, glass bottle, cocoa beans (atas ke bawah). Antibiotik = iron nugget, glass bottle, brown mushroom. Keduanya masuk tag item medis, jadi bisa masuk tas medis.

## Siapa yang memutuskan

Semua efek dihitung di Rust (`native/physiology`):

| Angka | Nilai | Arti |
|---|---|---|
| `REVERSAL_LASTS` | 90 s | lama satu dosis penawar bius di darah |
| `ANTIBIOTIC_LASTS` | 1200 s | lama satu dosis antibiotik di darah |
| `REVERSES` | 0,05 per detik | bius umum yang dikeluarkan satu dosis penuh |
| `REVERSES_LOCAL` | 12x | seberapa cepat bius lokal hilang dibanding biasa |
| `REVERSAL_JOLTS` | 1,0 | di atas ini pasien bangun kaget |
| `ANTIBIOTIC_KILLS` | 0,004 per detik | kuman yang dibunuh di tiap luka |

Java hanya menambah `vital.reversal` dan `vital.antibiotic` saat suntikan selesai (dosis terbagi kalau suntikan diputus di tengah, seperti obat lain), lalu mengirim ke Rust lewat urutan `Vitals.KEYS` yang sama dengan `vitals.rs`.

## Animasi

Memakai kerja suntik pereda nyeri (FPP dan TPP): buka tutup, tusuk, tekan, cabut, buang. Barisnya ada di `docs/animations.md`.

## Tes

- Rust: 3 tes baru di `native/physiology/src/lib.rs` (penawar mempercepat bangun dan dosis berlebih mengagetkan, penawar mengembalikan napas orang yang kebanyakan bius, penawar mengakhiri bius lokal dan antibiotik menekan kuman).
- GameTest `areversalwakesandanantibioticfightsgerms`: pasien yang dibius bangun kurang dari setengah waktu kalau diberi penawar, dan luka berkuman yang diberi antibiotik kumannya jauh lebih sedikit setelah 2 menit.

## Audit item medis

Semua 44 item medis diperiksa: punya model, nama dan tooltip dalam dua bahasa, dan resep. Yang tidak ada dari daftar di spesifikasi hanya penawar bius dan antibiotik, dan keduanya sekarang ditambahkan. Kasa tidak dibuat sebagai item sendiri karena perannya sudah dipegang perban dan kotak P3K.

## Cek di game

1. Bius villager dengan masker, lalu suntik penawar bius. Dia harus bangun jauh lebih cepat daripada villager lain yang dibius bersamaan.
2. Beri dua suntikan penawar bius berturut-turut ke pemain yang dibius: bangun dengan detak jantung tinggi di jam tangan.
3. Biarkan luka kotor sampai bernanah, suntik antibiotik, tunggu beberapa menit: demamnya turun.
