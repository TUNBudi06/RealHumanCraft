# Membuat anatomi mob sendiri

Satu file JSON per mob: `data/<modid>/anatomy/<nama mob>.json` di dalam datapack atau mod. Setelah mengubah file, ketik `/reload`.
Mob tanpa file dapat anatomi otomatis: bentuk manusia kalau badannya tinggi, bentuk hewan kalau tidak.

## Contoh paling pendek

```json
{"template": "realhumancraft:template/quadruped"}
```

Template yang ada: `humanoid`, `quadruped`, `creeper`, `bird`, `fish`, `insect`, `boneless`.

## Mengubah sebagian

Yang ditulis di file menang atas template. `null` menghapus.

```json
{
  "template": "realhumancraft:template/humanoid",
  "toughness": [1, 1, 2, 1],
  "regions": {
    "chest": {"part": "chest", "box": [-0.39, 0.57, -0.195, 0.39, 0.75, 0.195], "skin": 2, "muscle": 5, "bone": 8}
  },
  "organs": {
    "heart": {"in": "chest", "box": [-0.03, 0.63, -0.05, 0.17, 0.69, 0.14], "strength": 4},
    "kidney_left": null
  }
}
```

| Isian | Arti |
|---|---|
| `toughness` | Pengali kekuatan kulit, otot, tulang, organ. `0` berarti tidak punya: tengkorak memakai `[0, 0, 1, 0]` |
| `body` | Jenis tubuh: `flesh`, `undead`, `bone`, `metal`, `flame`, `slime`. Tanpa isian ini, mob dari tag skeleton jadi `bone` dan mob dari tag undead jadi `undead` |
| `blood` | Warna darah, misalnya `"0x1f6b3a"`, atau `"none"` kalau tidak berdarah |
| `regions` | Bagian tubuh |
| `part` | Kelompok bagian, misalnya `left_forearm` termasuk `left_arm` |
| `box` | Kotak dari sudut terkecil ke terbesar: kiri-kanan (kiri positif), tinggi (0 kaki, 1 kepala), depan-belakang (depan positif). Satuannya pecahan dari lebar dan tinggi hitbox |
| `skin`, `muscle`, `bone` | Damage yang dibutuhkan untuk merusak lapisan itu, dihitung seolah semua makhluk punya 20 HP |
| `beyond` | Bagian yang ikut putus kalau bagian ini putus, misalnya betis di bawah paha. Hanya bagian dengan `part` berawalan `left_` atau `right_` yang bisa putus |
| `load` | Bagian dari benturan jatuh yang ditanggung, untuk kaki dan tulang belakang |
| `organs` | Organ. `in` = bagian tempatnya, `strength` = kekuatannya, `shallow: true` = letaknya di depan tulang, seperti arteri dan mata. Awal namanya menentukan fungsinya: `brain`, `eye`, `ear`, `spine_neck`, `spine`, `heart`, `lung`, `liver`, `kidney`, `stomach`, `intestines`, `artery`. Nama lain cuma bisa terluka |

Kotak bagian mengikuti pose: berdiri, jongkok, tiarap, telentang, tidur di ranjang, duduk, berlutut (terikat, menyerah, menindih) dan ragdoll (pingsan, mati, diseret, digotong). Untuk badan yang tidak berdiri, panah, lemparan, dan bidikan hanya mengenai bagian tubuh yang tergambar (`Hitboxes.picked`); kotak fisiknya tidak diubah supaya tidak nyangkut di tembok. Di client, ragdoll dibidik lewat kotak di sekeliling ragdoll-nya, lalu server yang menentukan bagiannya.

Kalau menghapus satu bagian, hapus juga organ di dalamnya. File yang salah dilaporkan di log, dan mob itu memakai anatomi otomatis.

## Gizi makanan

Isi `data/realhumancraft/data_maps/item/nutrition.json` bisa ditambah dari datapack atau mod lain. `1` berarti kebutuhan penuh:

```json
{"values": {"minecraft:bread": {"carbs": 0.3}, "contoh:jus": {"vitamins": 0.2, "water": 0.3}}}
```

Makanan yang tidak terdaftar dapat gizi perkiraan dari nilai lapar Minecraft.

## Armor

Tiap armor cuma melindungi bagian yang ditutupinya: helm kepala dan leher; baju dada, perut, dan lengan atas; celana perut dan paha; sepatu betis. Kekuatannya dibaca dari angka armornya sendiri, juga armor dari mod lain. Untuk mengaturnya lebih rinci, buat `data/realhumancraft/data_maps/item/armor.json`:

```json
{"values": {"contoh:rompi": {"points": 16, "toughness": 2, "sharp": 1.5, "blunt": 0.6, "covers": ["chest", "belly"]}}}
```

| Isian | Arti |
|---|---|
| `points`, `toughness` | Kekuatan seolah armor itu menutup seluruh tubuh, 0 sampai 30. Kosong: dari barangnya |
| `sharp`, `blunt` | Pengali untuk serangan tajam dan tumpul |
| `covers` | Bagian yang ditutupi. Kosong: yang biasa untuk slotnya |

## Jenis serangan

Mod lain ikut lewat tag: `realhumancraft:blunt` dan `realhumancraft:pierce` untuk jenis damage, `realhumancraft:cuts` dan `realhumancraft:pierces` untuk senjata, `realhumancraft:bites` untuk mob yang menggigit.
