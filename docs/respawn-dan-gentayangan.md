# Respawn dan gentayangan

## Aturan sekarang

- **Respawn biasa:** tubuh baru yang normal dan sehat. Semua luka, darah, organ, tulang, infeksi, bius, dan efek tubuh lain hilang. Prostetik yang terpasang jatuh di dekat mayat lama, barang lain mengikuti aturan Minecraft.
- **Gentayangan lalu dihidupkan lagi:** pemain kembali ke tubuh yang sama, dengan luka dan cacat yang belum diobati masih ada (`Ghost.revive`).
- **Config `keepDisabilitiesOnRespawn`:** kalau dinyalakan, cacat permanen (anggota tubuh hilang, tulang bengkok, prostetik, cangkok, kerusakan organ yang menetap selain otak dan jantung, bekas luka) ikut ke tubuh baru. Default mati. Kuncinya baru, jadi config lama yang masih berisi `keepDisabilities = true` tidak ikut terbawa dan dunia lama langsung memakai default mati.

Kodenya di `Ghost.reborn`, dipanggil dari `PlayerEvent.Clone` saat pemain mati. GameTest: `ServerTests` bagian cacat dan respawn.

## Yang sudah ada

- Tombol "Gentayangan" di layar mati (`DeathView`), selama masa gentayangan config `ghostMinutes` (default 5 menit) masih berlaku dan mayatnya masih utuh.
- Arwah melayang di sekitar mayat sampai 12 blok, dengan hitungan mundur. Lewat batas waktu, pemain respawn biasa.
- Pemain lain menghidupkan mayat dengan CPR: jongkok dan klik kanan mayat dengan tangan kosong. Command admin `/bodysim revive`.
- Mayat yang otaknya hancur, kepalanya lepas, jadi zombie, atau terbakar habis tidak bisa dihidupkan.

## Yang belum (antre sesudah senjata dua tangan)

- Peluang hidup kembali dari kondisi mayat dan lama mati, bisa gagal dan diulang; langkah pertolongan sesuai lanjutan 1 bagian 24 (hentikan pendarahan, infus darah, bidai, lalu defibrilator).
- Penolong NPC (dokter, perawat, golem), supaya arwah juga bisa ditolong di singleplayer.
