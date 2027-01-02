# Tombol mod dan cara remap (1 Januari 2027, diperbarui dengan roda grab dan tombol layar tubuh)

Semua tombol RealHumanCraft dan tombol bawaan Minecraft yang diberi arti baru, per keadaan. Sumber kebenarannya `KeyPlan.java`: tombol mod mengambil default dari sana, dan GameTest `everypresshasonemeaningineachsituation` (`KeyTests.java`) gagal kalau dua aksi di keadaan yang sama memakai tekanan yang sama (tombol dan pengubah Shift/Ctrl yang sama) tanpa urutan prioritas, kalau aksi yang butuh Shift jatuh di keadaan di mana Shift sendiri sudah punya arti, atau kalau default tombol mod memakai tombol bawaan Minecraft. Tes yang sama juga gagal kalau ada tombol mod yang tidak punya kelompok di menu Controls, atau tidak punya nama dalam bahasa Inggris dan Indonesia, atau pilihan roda grab yang tidak punya nama. Kalau menambah tombol atau aksi baru, tambahkan juga barisnya di `KeyPlan.java` dan di tabel ini.

Semua tombol bisa diatur ulang, di setiap adegan. Satu-satunya yang tetap adalah Esc (tutup layar, batal) dan arah mouse di roda grab. Tombol bawaan Minecraft yang dipakai mod (klik kiri, klik kanan, Shift, Ctrl, W A S D, Spasi, E, 1 sampai 9) mengikuti pengaturan Minecraft sendiri, jadi kalau diatur ulang di sana, arti mod ikut pindah.

## Tombol mod (bisa di-remap)

Di menu Controls tombol mod dibagi ke lima kelompok, supaya yang dicari gampang ketemu.

### RealHumanCraft: tangan, cengkeram, dan tubuh

| Nama di menu Controls | Default | Dipakai untuk |
|---|---|---|
| Seret / panggul / turunkan tubuh, cengkeram orang, roda pilihan saat memegang (`key.realhumancraft.body`) | G | bawa dan letakkan tubuh, cengkeram orang, buka roda pilihan saat memegang (tekan sebentar: lepas), buka tas medis |
| Cabut panah (`key.realhumancraft.grab`) | G | cabut panah atau senjata yang menancap, sambil jongkok patahkan batang panah |
| Lap darah di muka (`key.realhumancraft.face`) | G | lap darah di muka dan lensa |
| Ambil barang (`key.realhumancraft.pick_item`) | X | ambil barang di tanah yang dilihat, sambil jongkok nyalakan atau matikan ambil otomatis |

### RealHumanCraft: tubuh dan posisi

| Nama di menu Controls | Default | Dipakai untuk |
|---|---|---|
| Berbaring / bangun (`key.realhumancraft.lie`) | Z | berbaring dan bangun, sambil jongkok duduk dan berdiri |
| Tiarap / bangun (`key.realhumancraft.prone`) | V | tiarap dan bangun dari tiarap |
| Lihat jam tangan (`key.realhumancraft.watch`) | B | lihat jam tangan |

### RealHumanCraft: bertarung

| Nama di menu Controls | Default | Dipakai untuk |
|---|---|---|
| Bertahan, tangkis, menghindar (`key.realhumancraft.guard`) | R (tahan) | bertahan, menangkis, menghindar |
| Angkat atau turunkan kuda-kuda (`key.realhumancraft.stance`) | tidak ada | angkat atau turunkan kuda-kuda |

Senjata sendiri (pedang, kapak, busur) memakai klik kiri dan klik kanan Minecraft, jadi diatur ulang di kelompok Gameplay Minecraft.

### RealHumanCraft: layar tubuh dan perawatan

Hanya berlaku selama layar tubuh terbuka, jadi boleh sama dengan tombol dunia (menu Controls tidak mewarnai merah karena keduanya tidak pernah aktif bersamaan).

| Nama di menu Controls | Default | Dipakai untuk |
|---|---|---|
| Bagian berikutnya (`key.realhumancraft.screen_next`) | Tab | pilih bagian tubuh berikutnya, dengan Shift mundur |
| Pilih, simpan tanda, selesai (`key.realhumancraft.screen_choose`) | Enter | pilih bagian, simpan tanda, "sudah cukup" di langkah perawatan |
| Bagian yang sama lagi (`key.realhumancraft.screen_again`) | R | ulangi bagian terakhir |
| Putar badan (`key.realhumancraft.screen_turn_round`) | B | lihat punggung |
| Gulingkan (`key.realhumancraft.screen_turn_over`) | T | gulingkan badan |
| Tandai bagian (`key.realhumancraft.screen_mark`) | N | tulis catatan di bagian |
| Atur ulang tampilan (`key.realhumancraft.screen_reset`) | 0 | kembalikan tampilan |
| Sembunyikan armor (`key.realhumancraft.screen_hide`) | H | sembunyikan armor |
| Geser kiri / kanan (`screen_left`, `screen_right`) | panah kiri / kanan | geser tampilan |
| Naik (`screen_up`) | panah atas | geser tampilan, kencangkan torniket, warna tanda berikutnya |
| Turun (`screen_down`) | panah bawah | geser tampilan, kendurkan torniket, warna tanda sebelumnya |

Tombol 1 sampai 9 di layar tubuh memakai tombol hotbar Minecraft, jadi ikut pengaturan hotbar.

### RealHumanCraft: mesin

| Nama di menu Controls | Default | Dipakai untuk |
|---|---|---|
| Panel info mesin (`key.realhumancraft.panel`) | F7 | panel info mesin |

Ketiga tombol G sengaja berbagi satu tombol. Kalau ditekan, yang jalan adalah aksi pertama yang mungkin dilakukan menurut urutan di tabel keadaan di bawah. Kalau di-remap ke tombol berbeda, masing-masing jalan sendiri-sendiri dengan urutan yang sama di antara aksi yang masih satu tombol. Menu Controls tidak mewarnai merah tombol mod yang sengaja berbagi dengan tombol mod lain (`Keys.Shared`), tapi tetap mewarnai merah kalau bentrok dengan tombol Minecraft atau mod lain.

Tidak ada default tombol dunia dari mod yang jatuh di tombol bawaan Minecraft (W A S D, Spasi, Shift, Ctrl, E, Q, F, T, /, L, P, Tab, 1 sampai 9, F1, F2, F3, F5, F11). Tombol layar tubuh boleh, karena hanya jalan di dalam layar.

## Per keadaan

Angka di kolom Urutan: di keadaan yang sama, untuk tombol yang sama, yang kecil didahulukan.

### Berdiri, tangan bebas

| Tekan | Aksi | Urutan |
|---|---|---|
| G | letakkan tubuh yang dibawa | 0 |
| G | cabut senjata yang menancap di orang yang dibidik | 1 |
| G | cabut panah di badan sendiri (Shift + G: patahkan batangnya) | 2 |
| G | cengkeram orang yang dibidik | 4 |
| G | seret tubuh yang lemas atau ambil potongan | 5 |
| G | lap darah di muka | 8 |
| G | buka tas medis kalau ada yang luka | 12 |
| X / Shift + X | ambil barang di tanah / ambil otomatis nyala atau mati | |
| Shift + klik kanan dengan tangan kosong ke obor, lentera atau api unggun | padamkan atau nyalakan | 8 |
| Z / Shift + Z | berbaring atau bangun / duduk atau berdiri | |
| V | tiarap | |
| B | lihat jam | |
| R (tahan) | bertahan | |
| F7 | panel info | |
| Klik kanan dengan barang yang bisa dilempar (tahan) | bidik lemparan | 5 |
| Klik kanan dengan alat medis | rawat diri sendiri atau yang dibidik (tahan untuk diri sendiri) | 6 |
| Shift + klik kanan tangan kosong | periksa tubuh | 6 |
| Klik kanan dengan senter UV | nyalakan atau matikan; dengan baterai di tangan lain: pasang baterai | 7 |

### Memegang orang (grab)

| Tekan | Aksi |
|---|---|
| G ditahan | buka roda pilihan (lihat di bawah) |
| G ditekan sebentar tanpa menunjuk apa-apa | lepas pegangan, sama seperti dulu |
| Shift | jatuhkan ke tanah |
| Klik kiri | pukul lutut, atau cekik kalau memegang dari belakang |
| Klik kanan | lempar (dengan tali di tangan: ikat) |
| B, F7 | tetap jalan |

Panah dan senjata yang menancap tidak bisa dicabut selama memegang atau dipegang, supaya G selalu berarti roda pilihan atau lepas.

### Roda pilihan grab (G ditahan saat memegang)

Seperti roda ganti senjata di GTA. Game tidak berhenti (karena multiplayer), tapi kamera hampir diam (sekitar seperdua puluh kecepatan biasa) supaya mouse bisa dipakai menunjuk.

Perbaikan 1 Januari 2027: di versi pertama roda mulai ulang terus selama G ditahan (tombol yang ditahan mengirim tekanan berulang), jadi pilihan tidak pernah tertahan dan melepas G malah melepas pegangan. Sekarang tekanan berulang diabaikan selama roda terbuka, arah mouse dibaca tiap frame, dan scroll bisa dipakai.

| Tekan | Aksi |
|---|---|
| Arah mouse | tunjuk pilihan (searah jarum jam dari atas: lepaskan, pukul atau cekik, cabut kepala, cabut lengan kanan, cabut kaki kanan, jatuhkan ke tanah, cabut kaki kiri, cabut lengan kiri, lempar); irisan yang ditunjuk menyala merah, di tengah ada daerah mati kecil |
| Scroll mouse | pindah ke pilihan berikutnya atau sebelumnya, melewati yang redup; mouse baru mengambil alih lagi kalau digeser |
| Lepas G atau klik kiri | lakukan pilihan yang ditunjuk |
| Klik kanan atau Esc | batal, tidak terjadi apa-apa |
| Tekan G sebentar tanpa menunjuk | lepas pegangan |

Pilihan cabut yang tidak bisa (bagiannya sudah putus, atau makhluknya tidak punya bagian itu) tampil redup dan tidak bisa dipilih. Cabut yang sudah dipilih terus ditarik sendiri setiap 0,7 detik sampai putus, sampai pegangan lepas, atau sampai tangan dipakai untuk hal lain (pukul, jatuhkan, lempar, pilihan roda lain). Cekik dari roda menahan cekikan tanpa perlu menahan klik kiri; pilih lagi (Berhenti mencekik) atau klik kiri untuk melepasnya. Keputusan seberapa jauh tiap tarikan tetap di Rust (`tear.rs`).

Kenapa tekan sebentar tetap melepas: dalam perkelahian melepas pegangan harus cepat, jadi tidak perlu membuka roda dulu.

### Dipegang orang atau zombie

| Tekan | Aksi |
|---|---|
| Klik kiri | meronta ke arah gerak |
| Shift | melepaskan diri dari cengkeraman zombie |

### Bergulat di tanah

| Tekan | Aksi |
|---|---|
| Klik kiri | pukul |
| Spasi | bangun (yang di atas) atau melepaskan diri (yang di bawah) |
| Shift | sama dengan Spasi |

### Membawa tubuh

| Tekan | Aksi |
|---|---|
| G | pindah ke pundak atau letakkan |
| Shift + G | lepaskan |
| Klik kiri | lempar (di pundak) atau lepaskan |
| Klik kanan ke meja operasi atau tandu | baringkan di sana |

### Membidik lemparan

| Tekan | Aksi |
|---|---|
| Klik kiri | lempar sekarang |
| Klik kanan | batal |

### Bertahan (R ditahan)

| Tekan | Aksi |
|---|---|
| Klik kiri | tangkis |
| S / A / D | menghindar ke belakang / kiri / kanan |

### Tiarap

| Tekan | Aksi |
|---|---|
| V | bangun dari tiarap |
| A atau D dua kali cepat | berguling ke kiri atau kanan |

### Menggantung di tepi

| Tekan | Aksi |
|---|---|
| Spasi | naik |
| Shift | lepas dan jatuh |
| A / D | bergeser |

### Duduk

| Tekan | Aksi |
|---|---|
| Z atau tombol gerak | berdiri |

### Hantu (setelah mati, mode roh)

| Tekan | Aksi |
|---|---|
| Spasi / Shift | naik / turun |

### Layar tubuh (terbuka)

Semua tombolnya ada di kelompok "layar tubuh dan perawatan" di atas, dengan default Tab, Enter, R, B, T, N, 0, H dan panah. Esc atau tombol inventaris Minecraft (E) menutup, 1 sampai 9 (tombol hotbar) pilih langsung. Selama layar terbuka tidak ada tombol lain yang sampai ke dunia.

### Langkah perawatan di layar tubuh

| Tekan | Aksi |
|---|---|
| Tombol "pilih" (Enter) | sudah cukup, selesai |
| Tombol "naik" (panah atas) atau W | kencangkan torniket |
| Tombol "turun" (panah bawah) atau S | kendurkan |
| Esc | hentikan |

## Bentrok yang ditemukan dan diperbaiki

1. Cabut paksa pakai Shift + G, padahal Shift saat memegang langsung menjatuhkan orang. Sempat dipindah ke Ctrl + G, lalu diganti roda pilihan G, jadi tidak ada lagi tombol gabungan saat memegang.
2. Saat memegang orang (atau dipegang), G mencabut panah di badan sendiri atau senjata yang menancap, bukan melepas pegangan, karena aksi cabut ada di urutan lebih awal. Sekarang aksi cabut tidak berlaku selama memegang atau dipegang.
3. Default tombol mod ditulis di beberapa file terpisah. Sekarang semuanya dari `KeyPlan.DEFAULTS`, jadi tes bisa memeriksanya.
4. Tombol layar tubuh (R, B, T, N, 0, H, Tab, Enter, panah) dan langkah perawatan (Enter, W, S) ditulis mati di kode, jadi tidak bisa diatur ulang. Sekarang jadi tombol Controls sendiri di kelompok "layar tubuh dan perawatan", dan 1 sampai 9 ikut tombol hotbar.
5. Teks petunjuk menulis tombol mati seperti "Klik kanan", "Shift", "[B]" atau "Enter". Sekarang teks itu (tooltip alat medis, tombol layar tubuh, pesan menyeret dan memanggul, petunjuk hidupkan lagi, langkah perawatan, roda) memakai tombol yang sedang terpasang, jadi ikut berubah setelah diatur ulang.

## Mengikat orang (`tying_someone`)

- Klik kanan: mengikat atau memborgol tangan di belakang, mengikat kaki dengan tali kedua, membuka borgol dengan kunci, atau menuntun dan melepas tuntunan dengan tangan kosong.
- Shift + klik kanan: mengikat atau memborgol tangan di depan, memotong tali dengan pisau, pedang, kapak atau gunting, membuka ikatan tali dengan tangan kosong, dan mengikat orang yang dituntun ke pagar.
- Klik kanan dengan karung: menutup kepala tahanan. Shift + klik kanan dengan tangan kosong melepas karungnya dulu, baru sesudah itu membuka ikatan.
- Shift + G dengan tangan kosong: menggeledah tahanan.

## Petunjuk tombol di HUD (audit 2 Januari 2027)

Petunjuk di pojok layar (`Hints.java`) dicek terhadap semua adegan di tabel atas. Yang tadinya tidak muncul dan sekarang muncul:

- **Roda grab terbuka:** klik kiri untuk melakukan yang ditunjuk, klik kanan untuk menutup roda.
- **Dipegang orang:** sekarang ada juga Shift untuk melepaskan diri, bukan cuma klik kiri.
- **Bergulat:** Shift untuk menggeliat.
- **Memanggul atau menyeret:** Shift + tombol tubuh untuk melepas.
- **Tiarap:** kiri atau kanan dua kali untuk berguling.
- **Bergantung di tepian:** geser ke kanan, bukan hanya ke kiri.
- **Bertarung:** tombol kuda-kuda untuk semua senjata jarak dekat dan tangan kosong (tadinya hanya pedang dan kapak), dan selama kuda-kuda terangkat, klik kiri untuk menangkis.
- **Berdiri biasa:** tombol berbaring dan tiarap.

Yang berubah:

- Paling banyak 7 baris sekaligus (tadinya 5). Baris yang mendesak, seperti melepaskan diri, selalu di atas.
- Dengan pengaturan default "hanya yang baru" (`keyHints = NEW_ONLY`), petunjuk yang sudah sering dipakai memudar dan bisa tidak muncul lagi. Pilih ALWAYS di pengaturan klien kalau ingin semua selalu tampil.
- KeyTests sekarang juga memastikan setiap petunjuk di `key_hints/*.json` punya teks dalam dua bahasa.

## Cara remap

1. Options, Controls, Key Binds, cari kelompok yang namanya diawali RealHumanCraft (tangan, tubuh, bertarung, layar tubuh, mesin).
2. Klik tombol di sebelah nama aksi, tekan tombol baru. Untuk aksi dengan Shift (misalnya Shift + Z duduk), yang di-remap adalah tombol utamanya (Z). Shift mengikuti tombol Sneak Minecraft, jadi ikut berubah kalau tombol itu di-remap.
3. Kalau tombol baru sudah dipakai Minecraft atau mod lain, menu mewarnai merah. Pilih tombol lain supaya keduanya tidak jalan bersamaan.
4. Petunjuk di HUD selalu menulis tombol yang sedang terpasang, jadi langsung ikut setelah remap.

## Rekap bentrok (2 Januari 2027)

Dicek dari daftar tombol di `KeyPlan.java` (yang diuji `KeyTests`) dan dari kode yang benar-benar menangkap tombolnya.

| Tekanan | Yang bentrok | Sekarang |
|---|---|---|
| Shift + klik kanan tangan kosong ke orang | periksa tubuh (6) dan, pada tahanan, lepas karung (1), buka ikatan (4), ikat ke pagar (5) | **Dibetulkan.** Dulu periksa tubuh menang di sisi pemain sebelum server sempat membuka ikatan, jadi ikatan dan karung tidak bisa dilepas dengan tangan kosong. Sekarang orang yang terikat atau berkarung diurus tahanan dulu, sesuai urutan di daftar. Periksa tubuh tetap untuk orang yang tidak terikat, dan untuk diri sendiri (bidik udara) |
| Shift + klik kanan tangan kosong ke obor, lentera, api unggun | padamkan atau nyalakan (8) dan periksa tubuh (6) | Tidak bentrok: periksa tubuh hanya saat bidikan kena orang atau udara, lampu hanya saat kena blok |
| Shift + G | patahkan panah di badan sendiri, geledah tahanan, lepaskan tubuh yang dibawa | Tidak bentrok: tiap arti hanya ada di adegannya sendiri (bebas, mengikat, membawa), dan tiap adegan hanya punya satu |
| X | ambil barang (mod) dan "muat hotbar" vanilla | Bentrok **hanya di mode kreatif**, karena muat hotbar vanilla hanya jalan di kreatif. Di survival X hanya milik mod. Kalau mengganggu, ubah salah satunya di Controls |

**Permintaanmu: tombol berganti per adegan.** Sudah begitu sebagian: satu tombol punya arti berbeda tiap adegan (bebas, memegang orang, mengikat, membawa, gulat), dan HUD petunjuk tombol (tahap H) menunjukkan arti tombol saat itu. Yang belum, dicatat di rencana: kalau dalam satu adegan satu tekanan masih punya lebih dari satu arti yang mungkin untuk yang dibidik, tahan tombolnya untuk membuka roda pilihan kecil seperti roda pegangan G.
