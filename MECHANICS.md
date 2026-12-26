# Angka permainan

Hanya berisi yang sudah ada di mod. Angka untuk tahap berikutnya ada di `docs/plan.md`.
Gerak, serangan, HP, dan kontrol lain masih persis Minecraft 1.21.1; mod belum mengubahnya. Luka di tahap 3 baru dicatat; akibatnya datang di tahap 4.

| Hal | Nilai | Asal |
|---|---|---|
| Berat pemain | 70 kg | perkiraan (orang dewasa) |
| Berat mob | lebar² × tinggi × 108 kg/m³ | perkiraan, disetel supaya pemain 70 kg |
| Jalan | 4,317 m/dtk | Minecraft 1.21.1, diukur tes otomatis |
| Tinggi lompat | 1,25 blok | Minecraft 1.21.1, diukur tes otomatis |
| Hitungan mesin | 20 kali per detik | tick Minecraft |
| Gravitasi ragdoll | 18 m/dtk² | perkiraan, antara dunia nyata (9,8) dan Minecraft (32) |
| Gesekan / pantulan ragdoll | 0,6 / 0,15 | perkiraan |
| Ragdoll paling banyak / hilang setelah | 40 / 30 detik | perkiraan, bisa diatur |
| GPU dipakai mulai | 30 ragdoll bergerak | diukur, lihat `docs/tahap-2.md` |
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
