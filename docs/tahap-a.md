# Tahap A: pondasi

Daftar langkahnya ada di `docs/rencana-lanjutan.md`. Tiap langkah punya cara mencoba di sini. Pakai dunia Survival dengan cheat aktif, dan `/bodysim heal` di antara dua percobaan.

## A2: hati merah diganti, dunia lama aman

- **Siluet tubuh** di kiri hotbar menggantikan hati. Bagian yang nyeri berubah kuning, oranye, lalu merah, dan berkedip saat memburuk. Darah menetes di bagian yang berdarah, dan bagian yang putus menjadi gelap. Kalau tulang belakang putus atau kamu pingsan, bagian itu tidak terasa.
- **Tidak ada angka lagi** soal tubuhmu sendiri. F7 menampilkan yang kamu rasakan dengan kata-kata, lalu hasil pemeriksaan terakhir. Sampai ada dokter di tahap D, `/bodysim body` berlaku sebagai pemeriksaan.
- **Damage dan heal dari Minecraft atau mod lain** tetap diterjemahkan ke tubuh. Makan kenyang tidak mengisi HP.
- **Data tersimpan punya nomor versi.** Dunia dari tahap 5 terbaca tanpa perubahan. Dunia tanpa mod ini: HP yang kurang jadi luka umum, bar makanan jadi kebutuhan protein dan karbohidrat, efek racun masuk ke darah. Sekali saja, saat pertama masuk.

| Coba | Yang harus terjadi |
|---|---|
| `/bodysim hit left_forearm cut 5` | Lengan bawah kiri di siluet memerah dan menetes |
| `/bodysim hit left_forearm blunt 2` lalu F7 | Tertulis "agak nyeri", tanpa angka |
| `/bodysim body` lalu F7 | Hasil pemeriksaan lengkap muncul |
| `/bodysim amputate right_forearm` | Bagian itu gelap di siluet |
