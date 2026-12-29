# Tahap K2: tanpa HP

Siapa pun yang punya data tubuh tidak lagi punya angka nyawa. Angka HP Minecraft selalu penuh dan hanya dipakai untuk mengakhiri hidup, di satu tempat (`Health.java`). Semua damage dan penyembuhan masuk ke tubuh. Mob dari mod lain tanpa data tubuh tetap memakai HP aslinya, dan ini ditulis sekali di log per jenis. Kalau Rust bermasalah, Minecraft mengambil alih, jadi mob tetap bisa mati.

## Apa yang membunuh tiap jenis tubuh

| Tubuh | Mati karena |
|---|---|
| Orang (pemain, villager, illager, witch) dan hewan | otak, jantung, darah habis, napas berhenti, organ gagal |
| Zombie | otak rusak (termasuk kepala hancur), kepala putus |
| Skeleton | tengkorak hancur, tulang leher putus, terlalu banyak tulang patah |
| Iron golem | inti di dada hancur (bisa diperbaiki dengan besi) |
| Slime, magma cube, snow golem | inti kena, atau massa tinggal sedikit; snow golem meleleh di air |
| Blaze, breeze | inti api rusak |
| Ender dragon, wither | otak, jantung, atau total damage; boss bar menunjukkan kondisi tubuh |

- Damage tanpa luka: tenggelam dan terjepit jadi kurang udara, racun jadi racun di darah, sisanya jadi beban ke seluruh tubuh yang sembuh sendiri dan baru membunuh kalau terus berlangsung.
- Pukulan tumpul tidak merusak organ lebih dari batas kekuatannya, kecuali ke kepala yang tengkoraknya sudah pecah. Jadi dipukul tangan 200 kali di badan tidak membunuh.
- Pukulan tumpul keras di kepala kadang memecahkan pembuluh di dalam tengkorak; korbannya mati sekitar 10 menit kemudian kalau tidak dioperasi.
- Jantung yang robek parah berhenti memompa.
- Dunia lama: HP yang kurang jadi beban tubuh yang sama besar, sekali saja.

## Aturan Minecraft yang dulu membaca HP

Sekarang yang dibaca adalah kondisi tubuh (satu mixin, `HealthReadMixin`).

| Aturan | Sekarang |
|---|---|
| Makan untuk kuda, llama, unta, serigala, kucing | makanan menyembuhkan tubuh; barang hanya terpakai kalau ada luka |
| Kawin kuda | hanya kalau tidak terluka |
| Witch minum ramuan, memilih ramuan lempar | dari kondisi tubuh sendiri dan target |
| Boss bar raid, wither, naga; retak golem; ekor dan suara serigala | turun sesuai kondisi |
| Jarak jatuh yang berani diambil mob dan creeper; shulker teleport; axolotl pura-pura mati | dari kondisi |
| Regenerasi, mode damai, makanan pemain | mengisi tubuh; kelaparan berhenti di batas biasanya |
| Naga yang hinggap terbang lagi setelah cukup terluka | dari kondisi |
| Skor `health` | kondisi dari 20 |
| Mooshroom dicukur, ikan atau axolotl masuk ember | lukanya ikut |

`/data` dan selector `nbt={Health:...}` masih melihat angka penuh. Villager di Minecraft tidak memperbaiki golem, hanya pemain.

## Pukulan tangan

Orang pingsan setelah sekitar 12 pukulan ke kepala atau 36 ke badan, mati setelah sekitar 50 ke kepala. Tengkorak zombie pecah setelah sekitar 20-25.

## Mob khusus

- Creeper punya kantong mesiu di dada; luka tajam atau peluru yang masuk dalam ke situ bisa menyalakannya. Tangan kosong tidak.
- Enderman yang hampir mati teleport menjauh.
- Ghast yang kantong gasnya robek turun pelan; phantom dan vex jatuh kalau sayap atau intinya rusak.
- Silverfish, endermite, lebah, kelelawar dan ikan kecil punya satu tempat vital.

## Boss

Pedang atau panah butuh pukulan sebanyak Minecraft biasa (naga 200 HP, wither 300 HP): naga 29 pedang ke kepala atau 73 ke badan, 17 atau 62 panah; wither 47 pedang. Wither di bawah separuh tetap kebal panah. Kristal menyembuhkan naga.

## Biaya

Mikrodetik, sesudah pemanasan, dibanding commit 5e48265.

| | satu pukulan | satu ronde |
|---|---|---|
| 100 hewan terluka | 33 (dulu 18) | 383 (dulu 974) |
| 200 hewan sehat | 17 (dulu 11) | 299 (dulu 594) |
| 30 mob berkelahi | 78 (dulu 45) | 726 (dulu 648) |

## Belum
- `woodenDoorShutByRust` pernah gagal; 18 putaran tidak mengulanginya, sebabnya belum diketahui.
- Perilaku khusus dan angka pukulan belum dicoba di game dengan layar.
- Sisa K2: satu jalur data tubuh, versi save, pilihan GPU per sistem, log performa, satu render FPP dan TPP.
