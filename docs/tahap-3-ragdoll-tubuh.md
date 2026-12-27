# Tahap 3: ragdoll dan tubuh

Isi bab 5 dan 6 serta `A-4` di `docs/prompt-gabungan.md`. Tahap 4 baru dimulai setelah kamu konfirmasi.

## Yang selesai

| Butir | Isi |
|---|---|
| A-9, L4-183 | Ragdoll dihitung juga di server: server menentukan di mana tubuh berakhir dan apa yang dibentur, client menghaluskan. Mayat tinggal di dunia dan barangnya tetap di sana |
| L1-12, L3-7.17, L3-7.18 | Cara jatuh menurut sebabnya: berlutut, terhuyung, kaki lemas, tersandung, terlempar, kejang, meronta di air. Tangan mencari luka sebelum lemas |
| L3-7.1, 7.2, 7.118 | Tersangkut di pagar dan tangga, berguling di lereng, luka dari tiap benturan |
| L3-7.3, 7.8 | Mengapung atau tenggelam, terbawa arus, bisa ditarik ke darat |
| L3-7.4, 7.14 | Seret, panggul, lempar, dan tangkap orang yang jatuh |
| L3-7.5, 7.119 | Kejang singkat, dan mayat yang jadi kaku lalu lemas lagi |
| L3-7.7 | Tertimbun pasir: sulit bernapas sampai digali |
| L3-7.9 sampai 7.13, 7.15, 7.16 | Terlempar dari kendaraan, jatuh dari kasur dan tempat tinggi, menimpa orang, tersungkur, jatuh terlentang, tersandung |
| L1-8 | Kotak kena per bagian tubuh, mengikuti pose. F3+B menampilkannya |
| L1-9 | Armor melindungi hanya bagian yang ditutupinya, bisa penyok dan berlubang. Perisai menahan, tapi hantaman keras melukai lengannya |
| A-4, L4-186 | Pincang, menyeret kaki, melompat satu kaki, kruk, merangkak, menendang dan mendorong tanpa lengan |
| L1-17 | Tangan utama yang cedera mengurangi bidikan, kecepatan, dan tenaga. Tangan lain bisa terlatih |
| A-8 | Buram, warna pudar, berkedip hitam, guncangan, buta sebelah, denging telinga, detak jantung. Semua bisa dikecilkan |
| L1-13 | Layar mati menyebut penyebab dan catatan kejadian. Stetoskop untuk memeriksa orang dan mayat |
| L1-15 | Respawn atau gentayangan, dan CPR oleh pemain lain |
| L1-16 | Uap napas, pakaian robek dan bernoda, mencuci, menjahit |
| L3-4.12, 4.15, 4.25 | Armor dipasang bertahap, adrenalin menunda nyeri, tubuh yang terlatih |

`L3-7.6` (jatuh bersama saat bergulat) ikut tahap 7, karena bergulat baru ada di sana. Potongan tubuh yang bisa ditendang (`L4-184`) dan yang ditulis tentang gore di `L4-187` serta `L4-188` ikut tahap 4.

## Cara mencoba

Dunia baru, mode Survival, cheat aktif. Ketik `/bodysim heal` di antara dua percobaan dan tekan F5 untuk melihat dari luar.

| Coba | Yang harus terjadi |
|---|---|
| `/summon villager`, lalu bunuh | Ambruk menurut lukanya, mayatnya tinggal |
| Tekan V di dekat mayat | Diseret. V lagi: dipanggul. V lagi: diturunkan pelan |
| Klik kiri saat memanggul | Mayat terlempar |
| Bunuh mob di atas tangga | Berguling turun, tidak menembus blok |
| `/bodysim corpses clear` | Semua mayat hilang |
| F3+B | Kotak kecil di tiap bagian tubuh |
| `/bodysim hit left_shin blunt 8` | Pincang dan menyeret kaki kiri |
| `/bodysim amputate left_shin`, lalu `/bodysim stabilize` | Melompat dengan satu kaki |
| Sama, sambil memegang `realhumancraft:crutch` | Berjalan dengan kruk, lebih cepat |
| `/bodysim amputate right_shin` juga | Merangkak, pandangan dekat tanah |
| `/bodysim amputate left_forearm` dan `right_forearm`, klik kiri | Menendang; klik kanan mendorong |
| Pasang satu set armor besi | Helm, baju, celana, dan sepatu dipasang satu per satu. Yang belum terpasang belum melindungi |
| Biarkan zombie memukulmu | Armor penyok atau bernoda di tempat yang kena |
| `/bodysim hit chest cut 5` tanpa armor | Baju robek dan berdarah |
| Tangan kosong, klik kanan kuali berisi air | Noda dicuci, air turun satu tingkat |
| Klik kanan dengan benang | Robekan dijahit |
| `/bodysim set blood 68` | Warna memudar, pinggir gelap, detak jantung terdengar |
| Ledakkan TNT di dekatmu | Pandangan terguncang, telinga berdenging |
| `/time set midnight` di tempat bersalju | Uap napas jelas, lebih cepat setelah lari |
| Mati, lalu pilih Gentayangan | Keluar dari tubuh, melayang sampai 12 blok dari mayat |
| Pemain lain jongkok dan klik kanan mayatmu dengan tangan kosong | CPR 8,5 detik, lalu kamu bangun dengan luka yang sama |
| Sendirian: `/bodysim revive @s` saat jadi arwah | Sama, tanpa penolong |
| Klik kanan villager dengan `realhumancraft:stethoscope` | Diperiksa beberapa detik, hasilnya muncul di chat dan panel F7 |

## Hasil ukur

Dunia datar, jendela kecil, 100 mob. Di dunia biasa FPS lebih rendah.

| Yang diukur | Sebelum (tahap 2) | Sesudah |
|---|---|---|
| FPS Intel: 100 mob / berdarah / mati | 259 / 288 / 290 | 290 / 356 / 330 |
| FPS RTX 2050: 100 mob / berdarah / mati | 289 / 277 / 293 | 301 / 410 / 413 |
| Tambahan tick server, 100 mob hidup | 0,07-0,20 md | 0,3-0,6 md |
| Tambahan tick server, 100 mob baru mati | - | 0,9-1,1 md |
| Tes server: 20 pemain, 100 mob luka, 26 mayat (batas 2 md) | - | 1,3-1,7 md, hampir semuanya mayat |
| RAM Java seluruh game | 460-850 MB | 490-860 MB |
| RAM Rust | 0,2-1,3 MB | 0,7-1,0 MB |

FPS lebih tinggi bukan karena tahap ini lebih ringan: di tes "berdarah" dan "mati" pemainnya pingsan dipukul mob dan pandangannya gelap, jadi angkanya tidak sebanding persis.

## Yang perlu kamu tahu

- **Mayat dihitung server.** Itu bagian paling mahal di tahap ini, sekitar 0,07 md per mayat yang masih bergerak. Karena itu paling banyak 24 mayat per dimensi, dan bisa diubah di Aturan dunia. Mayat yang sudah diam hampir gratis.
- **Dua pemain sungguhan belum dites,** jadi CPR, menyeret, dan menangkap pemain lain baru lolos di tes server. Tes dengan server dedicated perlu persetujuan EULA darimu.
- **Tabrakan kendaraan, tersandung, dan jatuh dari kasur** sudah ditulis tapi belum dilihat langsung di game.
- **Armor kuda dan armor dari mod lain** memakai rumus dari angka barangnya; belum dites dengan mod lain.
- **Belum ada suara** napas dan erangan. Suara tubuh lain masuk tahap 12.
- Saat dipasang, armor belum terlihat di tangan. Orang tanpa lengan dan kaki mendorong badannya ke depan, tidak berguling.
- Armor yang dilepas langsung berhenti melindungi, walau gerakannya masih berjalan.

## Yang dipelajari dari Limb by Limb

Hanya gagasannya: siku dan lutut mencari sasaran, satu kaki berarti melompat, tanpa kaki merangkak, mob tanpa lengan menjatuhkan busurnya, dan tes yang membuka game lalu memotret. Tidak ada kode, gambar, model, atau nama yang diambil.
