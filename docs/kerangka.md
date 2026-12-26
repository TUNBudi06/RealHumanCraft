# Kerangka ragdoll

File: `data/<modid>/skeleton/<mob>.json`, misalnya `data/minecraft/skeleton/zombie.json`. Bisa ditaruh di datapack, tanpa ngoding. `/reload` memuat ulang.
Mob tanpa file dapat kerangka otomatis dari bagian modelnya.

```json
{
  "template": "realhumancraft:template/quadruped",
  "parts": {
    "head": {"parent": "body", "mass": 12, "x": [-40, 50], "y": [-35, 35], "z": [-25, 25]},
    "*leg": {"parent": "body", "mass": 7, "x": [-60, 60], "bend": {"at": 0.5, "x": [0, 110]}},
    "*ear": {"rigid": true}
  }
}
```

| Isi | Arti |
|---|---|
| `template` | Mulai dari kerangka lain. Tersedia: humanoid, quadruped, bird, spider, fish, tentacles, worm, loose, soft |
| `root` | Bagian utama. Kosong: yang paling besar |
| `loose` | `true`: semua bagian lepas dan berjatuhan |
| `soft` | `true`: tubuh lembek seperti slime |
| `parts` | Nama bagian model. `*` cocok dengan apa saja |
| `parent` | Bagian tempat sendi ini menempel. Kosong: yang terdekat |
| `mass` | Persen dari berat tubuh. Kosong: dari ukurannya |
| `x`, `y`, `z` | Batas sudut [terkecil, terbesar] dalam derajat, searah sumbu bagian induknya. `x` minus = ayun ke depan |
| `bend` | Siku atau lutut: letaknya (0 sampai 1) dan batas sudutnya |
| `rigid` | `true`: menempel kaku, tidak punya sendi |
