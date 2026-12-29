# Tahap 7a: inti pertarungan

Bagian pertama tahap 7. Server tes (144) dan self-test (42 dari 42) lulus. Belum dimainkan dengan tangan.

## Yang jalan

- Satu pukulan punya empat bagian: ancang-ancang, tebas, lanjutan, pulih. Bilahnya yang melukai, bukan klik: bagian tubuh pertama yang tersentuh yang luka. Balok menghentikan bilah.
- Sharpness, fire aspect, knockback, looting, keausan, kritis, statistik, PvP, mode kreatif, dan event serangan mod lain tetap berlaku karena pendaratannya lewat serangan Minecraft sendiri.
- Klien hanya bilang "tekan" dan "lepas". Klaim kena dari klien ditolak.
- Golongan senjata: pedang, kapak, pisau, tombak, gada, dua tangan besar, perisai, tangan kosong, seadanya, busur. Dikenali dari tag `realhumancraft:weapon/<golongan>` (bisa diisi data pack), lalu jenis vanilla, lalu damage dan kecepatan serang.
- Lelah, luka, lemah, atau mabuk: lebih lambat, lebih lebar, sering meleset. Lengan yang hilang atau patah tidak memukul; yang lain ganti.
- Zombie, skeleton, piglin, dan illager mengayun dengan jalur yang sama. Otaknya tidak diubah.
- `combat = false` di pengaturan server mengembalikan serangan Minecraft.

## Cara main

| Yang dilakukan | Hasil |
|---|---|
| Klik kiri | pukulan ringan |
| Geser mouse sedikit lalu klik | tebas dari kanan atau kiri, dari atas, atau tusuk |
| Klik berkali-kali | kombo sampai 5 |
| Tahan klik kiri | pukulan berat |
| Sambil lari, melompat, jongkok | pukulan khusus |
| Tangan kosong, lihat ke bawah dekat orang | tendang |
| Klik kiri saat menangkis | hantam dengan perisai |
| Membidik balok | menambang seperti biasa, kecuali kuda-kuda terangkat dan musuh dekat |

Pengaturan klien **Kuda-kuda bertarung**: sendiri, dengan tombol, atau tidak pernah. **Barang tanpa kuda-kuda** untuk mematikannya per barang.

## Lama pukulan (tick) dan berapa pukulan sampai roboh / mati

Jangkauan dalam balok dari mata. Damage memakai bahan besi. Kena: dada, kepala, lengan bawah kanan.

| Golongan | Ancang | Tebas | Lanjut | Pulih | Jangkauan | Damage | Villager | Zombie | Pemain |
|---|---|---|---|---|---|---|---|---|---|
| Pedang | 5,0 | 4,0 | 1,6 | 6,0 | 3,0 | 6 | 3/6, 1/3, 10/36 | >99, 2/2, >99 | 3/7, 1/3, 10/37 |
| Kapak | 8,0 | 6,2 | 2,9 | 6,0 | 2,8 | 9 | 2/4, 1/2, 5/14 | >99, 1/1, 21/21 | 2/3, 1/2, 9/11 |
| Tangan | 5,0 | 4,0 | 1,3 | 6,0 | 2,2 | 1 | 36/>99, 12/45, 36/>99 | >99, 23/23, >99 | 36/>99, 12/52, 36/>99 |
| Tombak | 6,5 | 5,1 | 2,4 | 6,0 | 3,8 | 9 | 2/58, 1/1, 8/>99 | >99, 1/1, >99 | 2/58, 1/1, 8/>99 |
| Gada | 11,5 | 9,0 | 4,2 | 7,4 | 2,8 | 6 | 10/>99, 1/4, 10/>99 | >99, 3/3, >99 | 10/>99, 1/4, 10/>99 |
| Perisai | 5,0 | 4,0 | 1,3 | 6,0 | 2,2 | 1 | 36/>99, 12/49, 36/>99 | >99, 25/25, >99 | 36/>99, 12/50, 36/>99 |
| Seadanya | 7,2 | 5,6 | 2,6 | 6,0 | 2,6 | 4,5 | 12/>99, 4/5, 12/>99 | >99, 3/3, >99 | 12/>99, 4/5, 12/>99 |
| Busur | 5,0 | 4,0 | 1,3 | 6,0 | 2,4 | 1 | 36/>99, 12/45, 36/>99 | >99, 24/24, >99 | 36/>99, 12/45, 36/>99 |

Angkanya dari tes `blowsuntildownanddead` (pukulan kena penuh, jeda 0,5 detik); sedikit berubah tiap jalan karena luka memakai acak. Pedang besi ke dada polos: roboh 3 sampai 4 kali, dibiarkan mati sekitar 28 detik kemudian; baju besi kira-kira 6, berlian 10. Kedalaman luka ikut bagian bilah dan kecepatannya: ujung menyerempet dangkal, tengah bilah dalam.

## Yang tersisa

- 7b yang belum: senjata tertancap (badan, perisai, kayu) dan mencabutnya; mob pintar (membaca ancang-ancang, menangkis, mengitari, bergiliran, kabur pincang) di crate `mind`.
- 7c: melempar, gulat, cekik, pukulan penghabisan (`Fighting.press`).
- 7d: jongkok, tiarap, duduk, panjat.
- 7e: item 3D. Tahap ini memakai model item yang ada.
- Menyarungkan senjata belum ada, hanya mencabut.
- Kuda-kuda manual hanya terlihat di layar sendiri; orang lain melihat yang otomatis.
- Serangan vanilla pemain ke makhluk bertubuh hanya lewat bilah. Mod yang memanggil `Player.attack` sendiri akan ditolak, kecuali fake player.
- Tusukan ke lengan yang jauh dari tangan pemegang senjata bisa kena dada dulu, karena jalur bilahnya melintang.
- Tendangan singkat dan kaku; gerak kaki saat memutari lawan masih langkah biasa.


# Tahap 7b (sebagian)

| Yang dilakukan | Hasil |
|---|---|
| Tahan R (tanpa perisai) | senjata atau kepalan menyilang di depan badan; menahan serangan dari depan, memakan napas; jebol kalau kehabisan napas |
| Tekan R sesaat sebelum kena (6 tick + jeda jaringan, paling banyak 4) | parry: lawan terpental dan tidak bisa apa-apa sebentar (lebih lama kalau ia berlari) |
| Klik kiri dalam 25 tick setelah parry | serangan balik, 1,6 kali lebih kuat |
| R sambil S, A, atau D | menghindar mundur atau ke samping, memakan napas |

- Ancang-ancang bisa dibatalkan ke tangkis.
- Dua bilah yang bertemu: keduanya terpental, ada percikan dan dentang; yang jauh lebih lemah senjatanya lepas.
- Pukulan keras ke lengan bawah yang memegang senjata, atau patah, menjatuhkannya sebagai barang biasa.
- Jeda sekejap saat kena, pandangan tersentak, bunyi daging, tulang, kayu, logam, atau zirah (`hitStop`, `hitSounds`, `shake` di pengaturan klien).
- Kena dari belakang atau saat tidur lebih parah. Mob lebih sering meleset dalam gelap.
- Pukulan tidak lagi melempar orang: dorongan dibatasi, hanya ledakan yang melempar.
