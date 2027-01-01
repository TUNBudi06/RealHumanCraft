# Status PRIORITAS SEKARANG lanjutan 10 (diperbarui 1 Januari 2027)

Yang dikerjakan di rangkaian bagian 1 sampai 7 dari `prompt-lanjutan-10.md`. Butir lain di PRIORITAS SEKARANG yang tidak ada di tabel ini belum disentuh di rangkaian ini.

| Bagian | Isi | Status | Rincian |
|---|---|---|---|
| Perbaikan awal | 6 GameTest yang gagal di cabang | selesai | commit 46e20e4 |
| 1 | Jatuh dari ladder dan tangga untuk yang bukan manusia | selesai | `jatuh-dari-tangga.md`, `animasi-tangga.md` |
| 2 | Cabut paksa anggota tubuh saat grab | selesai, roda G dan animasi gore ditambah | `cabut-paksa-anggota.md` |
| 3 | Dimakan hidup-hidup (6, 2141-2143, 2149) | selesai | `dimakan-hidup-hidup.md` |
| Tombol | Audit bentrok, roda grab, semua tombol bisa diatur ulang per adegan | selesai | `tombol.md` |
| 4 | Penawar bius, antibiotik, audit item medis (2146 sebagian) | selesai | `penawar-bius.md` |
| 5 | Aturan indra zombie: tidak terbakar, buta di matahari, pulih pelan, bau darah terbawa angin, jejak darah, berlindung (2151, 2155) | selesai | `indra-zombie.md` |
| 6 | Obor dan lentera api biru, senter UV | selesai | `cahaya-zombie.md` |
| Animasi | Cabut paksa dengan IK penuh; daftar semua animasi yang terpasang | selesai | `cabut-paksa-anggota.md`, `animasi-terpasang.md` |
| Bug respawn | Respawn biasa memberi tubuh baru yang sehat; cacat ikut respawn hanya lewat config `keepDisabilitiesOnRespawn` (mati secara default) | selesai | `respawn-dan-gentayangan.md` |
| 7 | Patroli desa, peluang menang sekitar 76% lewat config | selesai, dasar (2161-2170 sebagian belum) | `patroli-desa.md` |
| Sesudah 7 | Senjata dua tangan dan rombak animasi senjata (2376) | selesai untuk senjata jarak dekat; senjata api belum ada di mod | `animasi-terpasang.md` |
| Sesudahnya | Rombak semua animasi dasar pemain dengan IK | kelompok 1 (jalan, lari, berhenti, 2441-2443, 2450) kelompok 2 (lompat, jatuh, jongkok) kelompok 3 (renang, terbang) kelompok 4 (menambang, menggali, menaruh blok) dan kelompok 5 (busur, tameng) selesai; makan, tidur dan duduk masih keyframe lama; kelompok lain antre | `animasi-terpasang.md` |
| Sesudahnya | Bug petunjuk tombol di HUD yang tidak muncul | selesai | `tombol.md` |
| Sesudahnya | Rombak tali dan borgol | selesai | `tali-dan-borgol.md` |
| Sesudahnya | Tahanan 2471-2480 | 2471, 2472, 2473, 2477, 2479 dan 2480 selesai. 2474-2476 dan 2478 menunggu sistem bandit | `tahanan.md` |
| Sesudahnya | Malam 2481-2490 | 2481, 2482 dan 2490 selesai, 2486 selesai untuk pemain, sisanya belum | `malam.md` |
| Sesudahnya | Warga membangun rumah (tahap pertama) | lokasi dan urutan di Rust, tukang tebang pohon dan pasang blok satu per satu | `warga-membangun.md` |
| Sesudahnya | Pertarungan jarak dekat 2461-2469 | selesai, kecuali AI yang memutar ke belakang (2469) | `pertarungan-jarak-dekat.md` |
| Sesudahnya | Gentayangan lengkap (2451-2460, peluang hidup, defibrilator) | selesai kecuali penolong NPC dan 2453 | `respawn-dan-gentayangan.md` |
| Sesudahnya | Mayat membusuk sampai jadi kerangka | selesai | `mayat-membusuk.md` |
| Sesudahnya | Ambil barang ala PUBG: tombol X, ambil otomatis, daftar di samping inventori | selesai | `ambil-barang.md` |

Semua yang "selesai" lolos `./gradlew build` (termasuk `cargo test` dan `animationTest`) dan `./gradlew runGameTestServer`, tapi belum dicek di game dengan mata kecuali yang disebut di file rinciannya.
