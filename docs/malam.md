# Malam dan kegelapan (2481-2490)

| No | Fitur | Status | Cara kerjanya |
| --- | --- | --- | --- |
| 2481 | Malam benar-benar gelap | selesai | Cahaya langit malam digelapkan lewat light map (`Night.adjust`, `LightmapMixin`). Bulan mati menyisakan 18% cahaya, dan bulan purnama menambah 32%. Cahaya lampu di dekatnya tidak ikut digelapkan, dan gua tidak berubah. Slider brightness masih bisa menerangkan |
| 2482 | Mata menyesuaikan gelap | selesai | Sesudah dari tempat terang, mata langsung silau. Lalu butuh beberapa detik sampai belasan detik untuk terbiasa dengan gelap, dan yang terbiasa melihat 25% lebih terang |
| 2483 | Lampu rumah warga | belum | Bisa memakai 2486: warga menyalakan lentera di malam hari dan memadamkannya saat tidur |
| 2484 | Jam malam desa | belum | Warga vanilla sudah masuk rumah di malam hari. Penjaga yang menanyai orang di luar belum ada |
| 2485 | Suara malam | belum | |
| 2486 | Obor dan lentera dinyalakan atau dipadamkan | selesai untuk pemain | Shift + klik kanan dengan tangan kosong pada obor, obor jiwa, lentera, lentera jiwa, atau api unggun. Lampu yang padam tidak memberi cahaya dan tidak berasap. Kalau dihancurkan, yang jatuh tetap lampu yang menyala. Tidak ada bahan bakar yang habis. `Lamps.toggle` sudah siap dipakai NPC, tapi warga belum memakainya |
| 2487 | Mimpi buruk | belum | |
| 2488 | Pencuri malam | belum | Menunggu sistem bandit |
| 2489 | Bintang dan arah | belum | |
| 2490 | Subuh dan embun | selesai | Dari sedikit sebelum matahari terbit sampai matahari sudah tinggi, ada kabut tipis putih keabu-abuan (jarak pandang sampai 56 blok), kecuali saat hujan atau di dalam air. Rumput yang berembun licin (seperempat licinnya es), jadi langkah bisa tergelincir seperti di salju |

Malam gelap dan kabut pagi bisa dimatikan di config klien `darkNights`.

## Tes

- GameTest `lightsArePutOutAndLitByHand`: obor, lentera, dan api unggun bisa dipadamkan, tidak memberi cahaya, lalu bisa dinyalakan lagi.
- Klien sudah dicoba jalan dengan mixin baru (screenshot otomatis di Xvfb). Tampilan malamnya belum dilihat dengan mata.
