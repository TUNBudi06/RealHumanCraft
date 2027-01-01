# Tali dan borgol (rombak 2 Januari 2027)

## Mengikat

- **Siapa yang bisa diikat:** orang yang sudah menyerah, pingsan, roboh, atau sedang kamu pegang (grab, termasuk kuncian leher). Klik kanan dengan tali (lead atau benang, tag `ties_hands`) atau borgol.
- **Posisi tangan:** klik kanan biasa mengikat tangan di belakang. Shift + klik kanan mengikat tangan di depan perut.
- **Kaki:** klik kanan orang yang sudah terikat dengan tali kedua untuk mengikat kakinya. Orang dengan kaki terikat tidak bisa dituntun, jadi harus digendong.
- **Meronta:** orang yang belum menyerah dan masih sadar meronta selama diikat. Lengannya direnggut ke belakang, badannya menyentak keras, dan tiap detik dia punya peluang lepas. Peluangnya dari tenaga dan kondisi tubuh kedua orang, paling besar 40% per detik, dan lebih kecil untuk borgol karena borgol lebih cepat dipasang (1,5 detik, tali 3 detik). Kalau berhasil lepas, dia mendorong pengikatnya dan talinya tetap di tangan pengikat.
- **Animasi:** tangan pengikat memutar tali di pergelangan lalu menarik simpul (`hold.rs` TYING). Untuk kaki, tangannya turun ke pergelangan kaki. Korban terikat sesekali melawan talinya. Saat sedang diikat paksa, dia melawan terus dan lebih keras. Tangan di depan atau belakang dan kaki rapat memakai IK di `hold.rs` TIED. Tes `hands_tied_in_front_are_before_the_belly_and_bound_feet_stand_together`.

## Melepas

- **Tali:** shift + klik kanan dengan tangan kosong membuka ikatan, dan talinya kembali ke kamu. Tali juga longgar sendiri pelan-pelan lalu putus.
- **Pisau, pedang, kapak atau gunting:** shift + klik kanan memotong tali dalam kurang dari sedetik. Talinya rusak dan tidak kembali.
- **Borgol:** tidak pernah longgar, tidak bisa dipotong, dan tidak bisa dibuka dengan tangan. Hanya kunci borgol yang membukanya, dan borgolnya kembali ke kamu.

## Menuntun dan tiang

- Klik kanan dengan tangan kosong untuk menuntun atau melepas tuntunan.
- Sambil menuntun, shift + klik kanan pagar (fence) dengan tangan kosong untuk mengikat orang itu ke tiang. Dia bisa bergerak paling jauh 2,5 blok dari tiang. Kalau pagarnya hancur, ikatan ke tiang lepas, tapi tangannya tetap terikat.
- Diikat ke kursi belum dibuat.

## Barang baru

- **Borgol:** resep 2 iron ingot, 2 iron nugget, dan 1 chain.
- **Kunci borgol:** resep 1 gold nugget di atas 1 iron nugget. Satu kunci membuka semua borgol.
- Keduanya ada di tab tools dan punya model 3D sendiri. Borgol yang terpasang digambar dari baja, bukan tali.

## Tes

- `cuffsNeverLoosenAndOnlyTheKeyOpensThem`
- `aBladeCutsTheRopeAndASecondRopeTiesTheFeet`
- `oneWhoFightsTheRopeCanTearFree`
- `someoneLedIsTiedToAFencePost`
- Tes lama tali tetap lolos.

## Belum

- Menutup mata dan mulut, menggeledah, sel, sidang, dan sisa 2471-2480.
- Diikat ke kursi.
- Korban yang meronta lewat ragdoll penuh.
