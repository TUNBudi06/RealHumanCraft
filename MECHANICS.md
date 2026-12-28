# Angka permainan

Hanya berisi yang sudah ada di mod. Angka untuk tahap berikutnya ada di `docs/plan.md`.
Gerak dan serangan orang sehat masih persis Minecraft 1.21.1. Sejak tahap 4, HP pemain mengikuti kondisi tubuh, dan perut kenyang tidak lagi mengisi HP.

| Hal | Nilai | Asal |
|---|---|---|
| Berat pemain | 70 kg | perkiraan (orang dewasa) |
| Berat mob | lebar² × tinggi × 108 kg/m³ | perkiraan, disetel supaya pemain 70 kg |
| Jalan | 4,317 m/dtk | Minecraft 1.21.1, diukur tes otomatis |
| Tinggi lompat | 1,25 blok | Minecraft 1.21.1, diukur tes otomatis |
| Hitungan mesin | 20 kali per detik | tick Minecraft |
| Gravitasi ragdoll | 18 m/dtk² | perkiraan, antara dunia nyata (9,8) dan Minecraft (32) |
| Gesekan / pantulan ragdoll | 0,6 / 0,15 | perkiraan |
| Ragdoll paling banyak / hilang setelah | 40 / 30 detik; laptop ringan 12 / 10, PC kuat 150 / 90 | perkiraan, bisa diatur |
| GPU dipakai mulai / semua kartu / CUDA | 12 / 600 / 50 ragdoll bergerak | diukur, lihat `docs/tahap-a.md` |
| Langkah hitung per tick | 8 dekat, 5 dari 24 blok, 3 dari 48 blok | perkiraan |
| Ragdoll berhenti total | setelah 2 detik di tempat | perkiraan |
| Dorongan pukulan | 9 kg·m/dtk per damage | perkiraan |
| Batas sudut sendi | per mob | perkiraan, `data/minecraft/skeleton/` |
| Lapisan tubuh | kulit, otot, tulang, organ | permintaanmu |
| Ukuran semua luka | seolah tiap makhluk punya 20 HP | pilihan kami |
| Kekuatan dada pemain (kulit / otot / tulang) | 2 / 5 / 8 damage | perkiraan, `data/realhumancraft/anatomy/template/` |
| Kekuatan organ (jantung / paru / otak) | 4 / 5 / 3 damage | perkiraan |
| Tulang retak / patah | rusak 50% / 100% | perkiraan |
| Api | tiap bagian tubuh kena 25% damage | perkiraan |
| Jatuh | betis menanggung semua, paha 60%, tulang pinggang 40% di atas 3 damage | perkiraan |
| Reaksi jatuh keras | mulai 4 damage jatuh | perkiraan |
| Lama reaksi kena hit / ledakan / jatuh keras | 0,4 / 1,2 / 1,0 detik | perkiraan |
| Pandangan / tangan ikut reaksi | 50% / 60% dari gerakan badan | perkiraan, supaya tidak pusing |
| Panel info | F7 | pilihan kami |
| FPS yang dijaga | 60 | dari permintaanmu, bisa diubah |
| Batas tick server | 40 md | pilihan kami |
| Detail turun / kembali setelah | 2 / 8 detik | pilihan kami |
| Berbaring di lantai | Z | pilihan kami |
| Pingsan / mati karena darah hilang | 38% / 50% | perkiraan |
| Pingsan / mati karena kurang oksigen | kurang 60% / 90% | perkiraan |
| Pingsan karena nyeri | mulai 80%, 12 detik | perkiraan |
| Darah keluar per detik: luka penuh / arteri / bekas putus | 0,12% / 0,8% / 0,6% | perkiraan |
| Luka menutup sendiri | sampai 75% terbuka; kalau ditekan, semua | perkiraan |
| Tekan luka | darah keluar setengahnya | perkiraan |
| Arteri paha robek | pingsan 60 detik, mati 87 detik; ditekan 108 dan 135 detik | diukur tes otomatis |
| HP yang langsung hilang saat terluka | 35% dari damage, tidak pernah mematikan di bawah 20 damage | perkiraan |
| Tidur di kasur / lantai | sembuh 6 kali / 2 kali | perkiraan |
| Kebutuhan habis (protein / karbohidrat / vitamin / cairan / tidur) | 120 / 40 / 180 / 30 / 60 menit | perkiraan |
| Rusak permanen | organ yang pernah rusak 70% atau lebih | perkiraan |
| Tangan gemetar karena kurang tidur | istirahat di bawah 30% | perkiraan |
| Makan dan minum dengan lengan cedera | 1,4 kali lebih lama | perkiraan |
| Panah patah saat dicabut tangan | 30% | perkiraan |
| Cabut paksa / patahkan / dengan tang | 1 / 1,2 / 4 detik | perkiraan |
| Infeksi mulai mematikan | demam di atas 60% | perkiraan |
| Infeksi dibiarkan: demam / mati | 287 / 1482 detik | diukur tes otomatis |
| Racun 45 detik | 68% racun darah | perkiraan |
| Muntah | saat mual penuh, buang cairan 8% | perkiraan |
| Infeksi zombie sampai mati | 40 menit | perkiraan |
| Tanda luka per pemain | paling banyak 48 | perkiraan |
| Cabut panah / patahkan | G / Shift+G | pilihan kami |
| Panah lepas: dicabut / dipatahkan / dengan tang | detik ke-0,6 / 0,75 / 3,4 | mengikuti gerakannya |
| Cacat setelah respawn | tetap ada, bisa dimatikan | pilihanmu |
| Bagian Rust yang error istirahat | 30 detik | perkiraan |
| Lirik jam | B | pilihan kami |
| Smartwatch memperingatkan | oksigen di bawah 90%, detak di atas 130 atau di bawah 45 | perkiraan |
| Data tubuh per pemain | paling banyak 32 KB per detik; yang di atas 48 blok tiap 2 detik | perkiraan, bisa diatur |
| RAM untuk luka makhluk | paling banyak 16 MB | perkiraan, bisa diatur |
| Memori video | paling banyak 512 MB | permintaanmu |
| Kartu grafis disebut kuat | mulai 6.000 MB memori | perkiraan, bisa diatur |
| Napas istirahat / terengah | 14 / 45 kali per menit | perkiraan |
| Terengah setelah lari / pulih | sekitar 8 / 14 detik | perkiraan |
| Lutut menapak beda tinggi | sampai setengah blok | perkiraan |
| Ganti pose | 0,15-0,4 detik | perkiraan |
| Kaget sebelum jatuh / sampai pingsan / sampai mati | 0,17-0,25 / 0,5-0,85 / 0,2-0,38 detik lagi | perkiraan |
| Lama suntikan / epinefrin / infus / perban | 4,8 / 3,3 / 9,5 / 6 detik, tiap orang beda sedikit | perkiraan |
| Semua darah seorang | 5 liter | perkiraan |
| Kecepatan darah dari arteri | 1,9 m/dtk saat jantung memompa | perkiraan |
| Darah berhenti setelah mati | 12 detik | perkiraan |
| Noda / genangan kering | 90 / 600 detik | perkiraan |
| Noda hilang di hujan / air | sekitar 40 / 4 detik | perkiraan |
| Noda paling banyak | 600, dan 64 per chunk; bisa diatur | perkiraan |
| Dorongan terguling saat lemas | 3-3,8 m/dtk di ketinggian satu blok, ke samping | perkiraan |
| Mayat tinggal di dunia | 10 menit, paling banyak 24 per dimensi; bisa diatur | perkiraan |
| Lama otot masih bereaksi saat sekarat | 2,5 detik, bisa diatur | perkiraan |
| Kaku mayat: mulai / penuh / lemas lagi | 1 / 4 / 20-25 menit | perkiraan |
| Tubuh paling berat yang bisa dipanggul | 90 kg | perkiraan |
| Terjatuh karena kaki kena saat lari / pukulan / ledakan | mulai 1,5 / 5 / 4 damage | perkiraan |
| Tersandung mayat / barang saat lari | 30% / 3%; lebih sering saat gelap atau panik | perkiraan |
| Pincang | sampai 85% lebih lambat menurut lukanya | perkiraan |
| Satu kaki / dengan kruk | 42% / 62% dari kecepatan biasa | perkiraan |
| Merangkak: dua lengan / satu / tanpa lengan | 18% / 10% / 5% dari kecepatan biasa | perkiraan |
| Tangan yang bukan tangan utama | 55% terampil, terlatih dalam sekitar 20 menit kerja | perkiraan |
| Tendang / dorong tanpa lengan | 2,5 / 0,5 damage | perkiraan |
| Bagian armor: helm / baju / celana / sepatu | 15% / 40% / 30% / 15% dari satu set penuh | perkiraan |
| Pasang helm / baju / celana / sepatu | 1,5 / 3,2 / 2,8 / 2,4 detik; melepas 60%-nya | perkiraan |
| Adrenalin | menahan 75% nyeri, paling lama 60 detik, pulih dalam 10 menit | perkiraan |
| Terlatih / turun lagi | sekitar 30 menit latihan / 4 jam tanpa latihan | perkiraan |
| Untung terlatih | lari 8% lebih cepat dan 25% lebih hemat; pukulan dan menambang 15% lebih kuat; beban 30% lebih ringan | perkiraan |
| Gentayangan | 5 menit, sampai 12 blok dari mayat; lamanya bisa diatur | perkiraan |
| CPR | 8,5 detik; tidak bisa kalau otak hancur 95% atau tubuh terbakar 65% | perkiraan |
| Memeriksa dengan stetoskop | 5,5 detik | perkiraan |
| Mencuci di kuali / menjahit robekan | 4,5 detik, satu tingkat air / 5,5 detik, satu benang | perkiraan |

## Gore (tahap 4)

| Hal | Nilai | Asal |
|---|---|---|
| Mayat jadi tulang | sesuai lama mayat tinggal (10 menit), 0x di tempat beku, 1,6x di panas atau air | pilihan kami |
| Hewan pemakan bangkai | rubah dan serigala liar dalam 8 blok, mulai busuk 8% | pilihan kami |
| Lecet jatuh | mulai 2 damage jatuh | perkiraan |
| Luka 3D digambar | sampai 20 blok, paling banyak 16 tubuh per gambar; lebih sedikit kalau FPS turun | diukur |
| Tetesan dari potongan atau senjata | tiap 0,3 detik; bilah basah 8 detik | perkiraan |

## Zombie (perkiraan)

| Nilai | Angka |
|---|---|
| Gigitan sampai menular | 3 |
| Zombie yang muncul sendiri per area | 2 |
| Besar gerombolan | 5 sampai 8 |
| Jarak lihat / dengar / cium darah | 24 / 32 / 24 balok |
