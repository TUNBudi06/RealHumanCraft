# Angka permainan

Hanya berisi yang sudah ada di mod. Angka untuk tahap berikutnya ada di `docs/plan.md`.
Gerak, serangan, HP, dan kontrol lain masih persis Minecraft 1.21.1; mod belum mengubahnya.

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
| Dorongan pukulan | 9 kg·m/dtk per damage | perkiraan |
| Batas sudut sendi | per mob | perkiraan, `data/minecraft/skeleton/` |
| Panel info | F7 | pilihan kami |
