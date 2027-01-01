# Ambil barang ala PUBG

Barang di tanah tidak lagi terambil hanya karena diinjak. Ada tiga cara mengambilnya.

## Tombol ambil (X)

- Tekan X untuk mengambil barang yang sedang dilihat dalam jarak 3 blok. Kalau tidak ada yang dilihat, yang diambil adalah barang yang paling dekat dengan kaki.
- Badan membungkuk dengan IK penuh dari Rust (`rhc_motion::pick`):
  - Pinggul turun dan mundur, lutut menekuk, dan kedua telapak kaki tetap di tanah. Kaki di sisi tangan yang mengambil maju setengah langkah.
  - Punggung membungkuk secukupnya saja. Barang yang dekat diambil sambil jongkok, dan barang yang jauh dengan membungkuk lebih dalam.
  - Tangan dibawa ke barang lewat dua tulang lengan, lalu barangnya dibawa ke pinggul waktu badan berdiri lagi. Tangan satunya bertumpu di lutut, dan kepala melihat ke barang.
- Barangnya masuk tepat saat tangan sampai (tick ke 6 dari 14). Animasi yang sama terlihat di orang pertama (kamera ikut turun bersama kepala) dan dari luar.
- Tombolnya bisa diganti di Controls, di bagian Tangan.

## Ambil otomatis (Shift + X)

- Shift + X menyalakan atau mematikan ambil otomatis untuk diri sendiri, berguna kalau mau mengambil banyak barang sekaligus.
- Pilihan ini tersimpan per pemain dan tetap ada sesudah mati.
- Bawaan server diatur di config `autoPickup`, bawaannya mati.

## Daftar barang di samping inventori

- Setiap kali inventori atau peti dibuka, muncul daftar "Di tanah" di kirinya (atau di kanannya kalau layar sempit). Isinya barang dalam jarak kira-kira 2,75 blok, yang terdekat di atas. Daftarnya bisa digulir, dan arahkan kursor ke baris untuk melihat keterangan barangnya.
- **Seret dari daftar ke slot:** barangnya masuk ke slot itu. Kalau slot itu sudah terisi barang lain, barangnya masuk ke slot kosong mana saja.
- **Klik sambil Shift, atau klik lalu lepas di daftar:** barangnya masuk ke slot kosong mana saja.
- **Seret dari inventori ke daftar:** barangnya dijatuhkan ke tanah.
- Tidak ada di inventori mode kreatif.

## Tes

- Rust: `the_feet_stay_on_the_ground_while_the_hips_go_down`, `the_hand_gets_to_the_thing_on_the_ground`, dan `it_starts_and_ends_standing_and_never_jumps`.
- GameTest: `thingsOnTheGroundAreTakenOnPurpose`.

## Belum

- Barang tidak terlihat di tangan waktu badan berdiri lagi.
- Panah yang menancap di tanah masih terambil otomatis seperti di Minecraft biasa.
