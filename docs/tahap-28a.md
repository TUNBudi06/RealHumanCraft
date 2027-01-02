# Tahap 28a-1: villager tampil dan bergerak seperti manusia (irisan pertama)

Entity-nya tetap Villager, WanderingTrader, dan ZombieVillager vanilla. Yang diganti cara menggambarnya.

## Yang jalan

- **Badan:** sama dengan pemain (dua lengan bersiku, tangan, lutut). Semua sistem badan memakai jalur yang sama dengan pemain: luka dan darah dilukis di kulit, potong anggota badan, ragdoll, baju robek, panah menancap, tali, barang di dua tangan, perban, armor, mayat, sorotan. Kode khusus lengan bersilang dihapus.
- **Server:** tidak perlu diubah. Model digambar setinggi zombie (tanpa pengecilan 0,9375), jadi letak luka di server pas dengan yang terlihat.
- **Kulit:** disusun di komputer pemain dari lapisan di `textures/entity/folk/` (buat ulang dengan `python3 art-source/villagers.py`): 5 warna kulit, 4 gaya rambut laki-laki dan 4 perempuan, 7 warna rambut (satu dari delapan beruban), 5 warna mata, baju per jenis bioma, pakaian kerja per profesi, profesi mod lain diwarnai dari ID-nya. Petani dan nelayan memakai topi bertepi lebar.
- **Wajah tetap saat berubah:** zombie villager dan yang disembuhkan membawa angka wajah orangnya (attachment `folk_seed`).
- **Wajah dan gerak:** lihat `docs/animations.md`.
- **Sakelar:** config client `humanVillagers` (bawaan menyala) mengembalikan tampilan vanilla setelah F3+T atau mulai ulang. `villagerFaces` mengatur jarak ekspresi.

## Yang belum atau lemah

- Tampilan vanilla (`humanVillagers` mati) sudah dicoba: tidak crash, tetapi pose tangan hilang.
- **Lengan dan kaki villager dan pedagang keliling sekarang bisa jadi donor cangkok (2 Januari 2027).** Kulit yang tercangkok diambil dari wajah dan kulit orang itu sendiri (dari angka UUID-nya). Lengan bajunya memakai baju polos, bukan baju profesinya, karena profesinya tidak ikut tersimpan. Villager yang pernah jadi zombie lalu disembuhkan bisa tampak beda warna kulit di bagian cangkok. Kalau `humanVillagers` dimatikan, kulit cangkokan villager tidak digambar.
- Menggeleng, makan, minum, armor, mayat di layar tubuh, dan ekspresi marah belum difoto khusus.
- **Bekerja menyentuh bloknya (2 Januari 2027):** villager yang bekerja mencari blok profesinya dalam jangkauan (sekali sedetik), lalu tangannya diantar ke titik terdekat blok itu lewat IK dua tulang dan menepuk-nepuk di sana. Kalau bloknya tidak ketemu, gerak tangan lama di udara dipakai. Adegan `fight_folk_site` ditulis, belum difoto.
- Biaya per frame untuk 50 villager belum diukur.
- Makhluk tanpa AI (NoAI) dianggap melayang oleh permainan, jadi sikunya terangkat. Ini sudah begitu untuk semua makhluk berbadan orang.
- Sudah dilihat dengan AI menyala (`fight_folk_live`): mengambil pekerjaan sendiri, bekerja menghadap bloknya, lari ketakutan dari zombie. Kadang mereka masih naik ke atas blok kerjanya; itu jalan vanilla dan dibereskan di tahap 8.
