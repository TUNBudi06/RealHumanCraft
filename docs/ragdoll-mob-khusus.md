# Ragdoll slime, magma cube, blaze, wither, dan mob yang menunggang (1 Januari 2027)

Sebelumnya `Fallen.suits` menolak slime dan magma cube (tubuh jeli), blaze (tubuh api), wither, dan mob yang sedang menunggang atau ditunggangi, jadi tubuh mereka tidak jadi ragdoll di server dan hanya hilang cara vanilla. Kerangka ragdoll di klien untuk mereka sudah ada (`slime.json` dan `magma_cube.json` soft, `blaze.json` loose, `wither.json` dengan bahu, rusuk, ekor, dan tiga kepala).

## Yang berubah (Java, `Fallen.java`)

- Semua makhluk dengan anatomi sekarang bisa jadi mayat ragdoll, termasuk slime, magma cube, blaze, dan wither.
- Penunggang dilempar dari tunggangannya dulu (`stopRiding`), dan tunggangan yang jatuh melepaskan penunggangnya (`ejectPassengers`), lalu keduanya jatuh sebagai ragdoll masing-masing. Contoh: skeleton jockey, chicken jockey, zombie di atas kuda.
- Slime dan magma cube yang besar tergeletak sekitar 2,5 detik (memantul lalu kempes di klien), lalu Minecraft memecahnya jadi slime kecil seperti biasa. Slime paling kecil tetap tergeletak seperti mayat lain.
- Wither yang mati jatuh berat sebagai ragdoll dan bar bosnya langsung disembunyikan, jadi tidak ada bar kosong selama mayatnya masih ada.
- Slime, magma cube, blaze, dan wither tetap tidak bisa dijatuhkan atau pingsan saat masih hidup (hanya mayatnya), dan bagian tubuh mereka yang terpotong tidak jadi potongan tubuh terpisah, sama seperti sebelumnya.

## Cara mengecek di laptop

1. `./gradlew build` lalu `./gradlew runGameTestServer`: tes mayat dan potongan tubuh yang lama harus tetap lulus.
2. Di game:
   - `/summon slime ~ ~ ~ {Size:4}` lalu bunuh: tubuhnya harus tergeletak dan kempes sebentar, lalu pecah jadi slime kecil. Ulangi dengan magma cube.
   - `/summon blaze` lalu bunuh: batang-batangnya rontok ke tanah dan tetap di sana.
   - `/summon wither`, tunggu sampai bisa diserang, lalu bunuh: wither jatuh dari udara, bar bos hilang, nether star tetap jatuh.
   - `/summon skeleton ~ ~ ~ {Passengers:[]}` di atas kuda atau spider jockey alami: bunuh penunggangnya, ia jatuh dari tunggangan sebagai ragdoll; bunuh tunggangannya, penunggangnya turun.

## Yang belum

- Ragdoll server untuk slime masih satu kotak keras (klien yang menggambar jelinya lembek); slime belum memantul lebih tinggi dari benda lain.
- Animasi FPP dan TPP khusus saat penunggang terlempar belum dibuat (ragdoll jatuh biasa yang dipakai).
