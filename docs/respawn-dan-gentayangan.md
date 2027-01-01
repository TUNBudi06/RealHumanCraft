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

## Menghidupkan kembali (2455)

- **CPR:** jongkok, lalu klik kanan mayat dengan tangan kosong. **Defibrilator:** klik kanan dengan defibrilator. Alat ini mengisi daya 1,5 detik lalu mengejutkan mayat dengan suara dan percikan, dan bisa dipakai 30 kali.
- **Urutannya:** pendarahan harus dihentikan dulu. Kalau darah yang hilang lebih dari 70%, darah harus diberi dulu.
- **Peluang berhasil:**
  - Defibrilator 75% kalau jantungnya yang berhenti, dan 55% untuk sebab lain.
  - CPR 55% kalau napasnya yang berhenti (tenggelam atau paru rusak), 15% kalau jantung, dan 30% untuk sebab lain.
  - Peluang makin kecil makin lama mati (sampai 70% lebih kecil) dan makin banyak darah hilang.
  - Percobaan yang gagal bisa diulang, dan ada pesan yang menjelaskan alasannya.

## Saat gentayangan

- **2451:** melihat tubuh sendiri dari luar, sudah ada.
- **2452:** dunia diberi selubung abu-abu, kabutnya abu-abu, dan suara dunia jadi 35%. Ini bukan desaturasi sungguhan, karena mod tidak memakai shader.
- **2454:** waktu gentayangan dikali seberapa utuh tubuhnya (paling sedikit 30% dan 20 detik). Darah hilang, luka bakar, dan organ rusak memotong waktunya.
- **2458:** orang lain bisa membuka barang mayat dengan klik kanan tangan kosong, dan arwahnya cuma bisa melihat. Penjarahan oleh bandit NPC belum ada, karena bandit belum ada.
- **2459:** mayat yang kehilangan 4 anggota tubuh atau lebih (misalnya dimakan) atau sudah mulai membusuk tidak bisa dihidupkan lagi.

## Setelah hidup lagi

- **2456:** pingsan 7 detik, lemas, dan sekitar satu menit mudah pingsan sebentar lagi (peluang 4% tiap putaran tubuh).
- **2457:** catatan kejadian kematiannya terhapus, dan pandangan berputar (nausea) selama 12 detik.

## Respawn (2460)

- Tubuh lama tertinggal sebagai mayat sendiri, lengkap dengan lukanya, dan ikut membusuk sampai jadi tulang seperti mayat lain. Barangnya jatuh di dekat mayat itu.

## Tes

- `theDeadCanComeBack`
- `aRevivalTakesTriesAndTheOldBodyStaysAfterARespawn`

## Belum

- Penolong NPC (dokter, perawat, golem), supaya arwah juga bisa ditolong di singleplayer (lanjutan 1 bagian 24).
- 2453: arwah mengikuti penolong.
- Animasi CPR dan kejutan defibrilator di tubuh (sekarang hanya suara dan partikel).
