# Tahap 8: AI villager

Rancangannya di `rancangan-tahap-8.md`. Irisan 1 dikerjakan sepotong-sepotong.

## Irisan 1, potongan 1: identitas (2 Januari 2027)

- Tiap villager punya nama, umur, tujuh sifat (pemberani, baik hati, rajin, ramah, ingin tahu, tenang, jujur, masing-masing 0 sampai 100), dan satu kesukaan.
- Ditarik sekali oleh Rust (`native/mind/src/folk.rs`, `mindFolk`) dari angka yang sama dengan wajahnya, jadi villager di dunia lama langsung mendapat identitas yang sama setiap kali, dan yang jadi zombie lalu disembuhkan tetap orang yang sama. Laki-laki atau perempuan ikut wajahnya.
- Kebanyakan sifat ada di tengah (rata-rata tiga tarikan). Umur dewasa 18 sampai 80, yang tua lebih sedikit. Anak 4 sampai 12 tahun, dan jadi 18 saat dewasa.
- Nama (campur Indonesia dan internasional, 40 laki-laki dan 40 perempuan) dan kesukaan ada di `data/realhumancraft/folk/people.json`. Sekarang dibaca dari dalam mod, belum lewat datapack.
- Disimpan sebagai attachment `realhumancraft:identity`, ikut mati dan pindah bentuk.
- `/bodysim folk` menunjukkan siapa villager terdekat dalam 8 blok.
- Tes: unit Rust `the_same_number_is_the_same_person_and_people_differ`, GameTest `aVillagerIsSomeoneAndStaysThem`.

**Belum:** sifat belum memengaruhi apa pun (menunggu keputusan di potongan berikutnya), nama belum tampil di atas kepala, pedagang keliling belum diberi identitas, nama belum lewat datapack.
