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

## Belum
- Creeper meledak saat kantong ledaknya kena, enderman teleport saat sekarat, ghast mengempis, phantom dan vex jatuh: belum ada perilaku khusus.
- Makhluk kecil masih memakai anatomi hewan/serangga/ikan, belum anatomi satu titik.
- Ender dragon yang sedang hinggap tidak terbang lagi karena damage.
- Kuda dan serigala tidak bisa disembuhkan dengan makanan (HP mereka selalu penuh).
- Boss bar raid tidak turun sampai ada raider mati.
- Sisa K2: satu jalur data tubuh, versi save, pilihan GPU per sistem, log performa, satu render FPP dan TPP.
