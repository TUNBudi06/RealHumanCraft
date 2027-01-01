# Jatuh dari ladder dan tangga, untuk semua makhluk (1 Januari 2027)

Lanjutan dari `animasi-tangga.md` (bagian "Yang belum") dan nomor 2192 dan 2208 di `prompt-lanjutan-10.md`. Semua keputusan di Rust (`native/motion/src/slip.rs`); Java (`Slips.java`) hanya mengirim keadaan tubuh dan menjalankan hasilnya. Pose menggantung ada di `native/motion/src/climb.rs`, jatuhnya memakai ragdoll 3D yang sudah ada (`Fallen`, `Tumbles.fall`).

## Ladder, sulur, dan scaffolding

- Orang (pemain, villager, zombie, dan yang berbentuk manusia) sangat jarang tergelincir kalau segar, kering, dan dua tangannya sehat. Peluangnya naik kalau capek, basah (hujan atau air), zombie (kikuk), satu lengan luka atau hilang, gelap, dan merosot cepat.
- Yang tergelincir tidak langsung jatuh: satu tangan lepas dan badan menggantung di tangan yang lebih kuat. Tangan yang lepas meraih-raih anak ladder, kaki menendang mencari pijakan, badan berayun di bawah tangan dan menoleh ke atas, pandangan FPP turun dan bergoyang.
- Dari menggantung: tangan satunya bisa memegang lagi (lebih susah kalau capek atau zombie), atau pegangan lepas dan badan jatuh menjauh dari dinding sebagai ragdoll yang meronta. Paling lama 2,5 detik menggantung. Pukulan saat menggantung membuat pegangan cepat lepas.
- Pukulan keras saat memanjat langsung melempar dari ladder; pukulan ringan bisa membuat satu tangan lepas.
- Tanpa tangan yang bisa memegang (dua lengan hilang atau patah parah), hanya kaki di anak ladder: cepat melorot jatuh.
- Hewan berkaki empat (sapi, babi, serigala, dan lainnya) tidak bisa berpegangan pada anak ladder: kalau di atas 1,5 blok, segera jatuh sebagai ragdoll. Slime dan magma cube juga jatuh. Laba-laba dan makhluk terbang tidak pernah jatuh dari ladder.
- Di bawah 1,5 blok dari tanah tidak ada yang jatuh (kaki sudah menapak); anak ladder di bawah tidak dihitung sebagai lantai.

## Tangga blok

- Lari turun tangga paling sering tersandung, lari naik lebih jarang, jalan turun jarang sekali. Kaki luka, capek, zombie, basah, dan gelap menambah peluang. Hewan berkaki empat jauh lebih mantap.
- Tersandung saat turun: badan terjungkal ke depan mengikuti kecepatannya lalu ragdoll menggelinding di anak tangga. Saat naik: jatuh ke anak tangga di depannya.
- Setelah jatuh ada jeda 3 detik sebelum bisa jatuh lagi. Semua ini mati kalau config `tumbles` dimatikan.

## Cara mengecek di laptop

1. `cd native && cargo test -p rhc_motion` (tes baru: `slip::tests` 7 tes, `climb::tests::hanging_by_one_hand_reaches_up_straight_and_kicks`).
2. `./gradlew runGameTestServer`: tes baru `acowcannotholdontoaladder`, `someonewhoslipshangsbyonehandbeforefalling`, `aspiderneverfallsoffaladder` (semua di `SlipTests.java`). Ukuran `Motion.INPUT` sekarang 40.
3. Di game:
   - Ladder 10 blok, naik turun lama dalam hujan atau sambil lapar: sesekali satu tangan lepas, menggantung, lalu memegang lagi atau jatuh. Cek TPP (F5) dan FPP: tangan yang memegang lurus ke atas, tangan satunya meraih, kaki menendang.
   - Pukul villager yang sedang di ladder.
   - Dorong sapi ke ladder setinggi 3 blok: jatuh sebagai ragdoll. Laba-laba memanjat dan tidak jatuh.
   - Lari turun tangga batu panjang dengan kaki patah: sesekali terjungkal dan menggelinding.

## Yang belum

- Animasi khusus hewan berkaki empat saat menaiki tangga blok (mereka memakai gerak bawaan Minecraft, hanya jatuhnya yang baru).
- Naik dari air ke ladder.
