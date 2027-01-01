# Mayat membusuk sampai jadi kerangka

Kebusukan (`vital.rot`) naik dari 0 ke 1 selama 60% umur mayat (`corpseMinutes`, atau `pieceMinutes` untuk potongan tubuh). Sisa 40% umurnya mayat berbaring sebagai kerangka, lalu hilang dan meninggalkan 1 sampai 3 tulang.

## Tahapnya

| Busuk | Yang terlihat |
| --- | --- |
| 0 sampai 0,3 | Kulit makin pucat dan kebiruan |
| 0,3 sampai 0,7 | Bercak busuk hijau kehitaman menyebar ke seluruh badan, dengan urat gelap di tepinya. Lalat datang |
| 0,6 sampai 0,95 | Daging rontok sepetak demi sepetak dan tulang terlihat di baliknya, dengan tepi daging yang gelap |
| 0,95 ke atas | Tinggal kerangka |

## Bentuk kerangkanya

- **Kepala:** tengkorak dengan dua rongga mata, lubang hidung, gigi, dan celah rahang.
- **Badan:** rusuk dengan tulang dada di tengah, perut yang kosong, dan tulang belakang di punggung.
- **Lengan dan kaki:** satu tulang di atas sendi, dan dua tulang di bawah siku atau lutut.

## Yang mempercepat

- **Panas, air, dan api:** bioma panas dan air mempercepat kebusukan, dan api atau lava menambah 25% setiap kali.
- **Bioma dingin:** mayat tidak membusuk sama sekali.
- **Hewan:** serigala liar dan rubah memakan mayat yang sudah matang, kecuali mayat pemain.

## Yang terkait

- Mayat yang busuknya 0,3 ke atas tidak bisa dihidupkan lagi (`respawn-dan-gentayangan.md`).
- Mayat pemain sesudah respawn ikut membusuk dengan cara yang sama.

## Tes

- Rust: `a_dead_body_rots_down_to_a_skeleton`, yang memeriksa bahwa rongga mata gelap dan tulang pipi terang.
- GameTest: `corpsesFallAndStay`, yang membusukkan mayat zombie sampai habis lalu menjatuhkan tulang.

## Catatan

Kerangkanya dilukis di kulit model pemain. Bentuk badannya tetap balok model pemain, jadi tidak jadi lebih kurus.
