# Senter UV, obor dan lentera api biru (bagian 6, 1 Januari 2027)

Permintaan di `prompt-lanjutan-10.md` ("Senter UV", "Obor biru") dan 2153. Kerucut sorot dan siapa yang silau dihitung di Rust (`native/mind/src/zombie.rs`); Java (`UvLight`) hanya mencari lampu dan api biru di dekat tiap zombie dan mengecek apakah ada blok di antaranya.

## Di game

- **Senter UV** (tab RealHumanCraft: alat). Klik kanan untuk menyalakan atau mematikan. Sorotnya kerucut 25 derajat sampai 16 blok, terlihat sebagai kabut ungu tipis dan titik di tempat sorot kena. Lengan yang memegang lurus mengikuti arah pandang.
- **Baterai**: satu baterai 40 menit menyala. Senter mati sendiri kalau baterai habis atau disimpan. Pegang baterai di tangan lain lalu klik kanan senter untuk memasangnya. Persen baterai ada di tooltip.
- **Rusak kalau jatuh**: jatuh dari 5 blok atau lebih, senter di tangan punya peluang 25% pecah.
- **Obor dan lentera api biru**: soul torch (juga yang di dinding), soul lantern, soul campfire yang menyala, dan soul fire membutakan zombie di dekatnya, dipegang atau dipasang. Lebih lemah dan lebih pendek dari senter: obor sekitar 3 blok, lentera dan api unggun sedikit lebih jauh. Tanpa baterai.
- **Zombie yang tersorot atau dekat api biru** langsung buta, menutup muka dengan kedua lengan (`zombie_cover_face`), dan mundur menjauhi cahayanya. Setelah cahaya hilang dia masih silau beberapa detik dan meraba-raba (`zombie_grope`). Zombie yang sedang mencengkeram atau menggigit tidak melepaskan korbannya.
- Cahaya terhalang blok padat (juga barrier dan kaca), jadi zombie di balik dinding tidak kena.
- Cocok untuk 2153: obor biru di tembok desa membuat zombie yang mendekat buta dan tersesat.

## Resep

- Senter UV: kaca tipis, amethyst shard, kaca tipis di atas; iron ingot, copper ingot, iron ingot di tengah; iron ingot, redstone, iron ingot di bawah.
- Baterai (2 buah): iron nugget, redstone, copper ingot dari atas ke bawah.

## Angka di `tuning.rs`

| Angka | Nilai | Arti |
|---|---|---|
| `UV_BLINDS` | 0,3 | cahaya UV atau api biru di mata yang membuat silau penuh |
| `RECOILS` | 0,7 | kecepatan mundur |
| `BACKS_OFF` | 5 blok | seberapa jauh dia mundur |
| `EYES` | 1,6 blok | tinggi mata zombie |

Kekuatan cahaya turun makin jauh dari sumber dan makin ke tepi kerucut. Tiap zombie menimbang 4 cahaya terdekat.

## Tes

- Rust: kerucut senter membutakan hanya di dalam kerucut dan jangkauan, tidak tembus dinding, zombie yang memegang korban tetap memegang; api biru membutakan dari dekat saja, dan silaunya bertahan sebentar sesudahnya (meraba).
- GameTest (`ZombieSenseTests`): villager menyorotkan senter ke zombie di malam hari, zombie buta dan menutup muka, lalu bisa melihat lagi setelah senter dimatikan; obor biru dua blok dari zombie membutakan dan hilang lagi kalau obornya diambil; baterai masuk dari tangan lain dan senter kosong tidak mau menyala.

## Belum

- Villager penjaga dan penambang membawa senter sendiri: menunggu AI villager tahap 8. Senter yang dipegang villager sudah berfungsi.
- Isi ulang baterai lewat listrik TZS Tech: menunggu tahap listrik.
- Silau pada manusia (2157).
