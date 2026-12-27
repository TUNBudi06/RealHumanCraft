# Tahap 1 lanjutan: animasi dasar, item medis, darah

Tahap pertama dari urutan baru di `docs/rencana-lanjutan.md`. Tahap 2 (optimasi dan multithreading) menunggu persetujuanmu.

## Yang selesai

| Langkah | Isi |
|---|---|
| 1.1 | Pergantian pose dihaluskan, kepala dan lengan menyusul gerakan badan, waktu dan besar gerakan sedikit acak tiap orang |
| 1.2 | Kaget lalu lutut lemas sebelum pingsan atau mati, bangun bertahap 3-6 detik, lemas 10-60 detik setelahnya: sempoyongan, lutut goyah, pegangan dinding |
| 1.3 | Suntikan, epinefrin, infus, transfusi, perban, dan cabut benda punya tahapan. Kalau diserang atau bergerak, berhenti dan efeknya cuma sebagian |
| 1.2b | Orang pingsan atau mati terguling ke samping sampai tergeletak, tidak lagi kadang tertahan duduk jongkok. Pandangan FPP miring ke arah yang sama dengan kepala; sebelumnya terbalik |
| 1.4 | Darah berdenyut dari arteri, mengalir dari vena, menetes dari luka kecil. Noda menyatu, mengering, dan tercuci. Luka di kulit berbeda menurut penyebabnya |

Daftar per animasi ada di `docs/animations.md`.

## Cara mencoba

Buka dunia baru, mode Survival, cheat aktif. Ketik `/bodysim heal` di antara dua percobaan. Tekan F5 untuk ganti sudut pandang. Untuk gerak lambat ketik `/tick rate 5`, dan `/tick rate 20` untuk kembali.

| Ketik atau lakukan | Yang harus terjadi |
|---|---|
| Lari lalu berhenti mendadak | Badan condong, kepala dan lengan masih terayun |
| `/bodysim faint 5` | Kaget sebentar, lutut lemas, terguling ke samping. Lima detik kemudian bangun pelan dan sempoyongan |
| `/bodysim set weak 60`, jalan di samping dinding | Tangan sesekali memegang dinding |
| `/give @s realhumancraft:painkiller`, klik kanan sekali | Buka tutup, tusuk lengan, tekan pelan, cabut, usap |
| Sama, tapi jalan di tengah suntikan | Berhenti, efeknya sebagian |
| `/bodysim hit left_forearm cut 5`, lalu pakai `realhumancraft:bandage` | Dililit empat kali lalu diikat; darah merembes di perban |
| `/bodysim embed arrow left_thigh`, tekan G | Ditarik sedikit demi sedikit, lalu luka ditekan |
| Klik kanan villager sambil memegang `realhumancraft:saline` | Kantong diangkat, isinya turun pelan |
| `/bodysim hit left_thigh cut 3` | Darah mengalir rata, menetes ke tanah |
| `/bodysim bleed artery_neck` | Darah menyembur ikut detak jantung |
| Sama, menghadap dinding | Noda mengalir turun di dinding |
| `/weather rain` | Noda memudar pelan |
| `/bodysim hit chest burn 9`, lalu `belly burn 2` | Gosong di dada, merah di perut |
| Setelan mod, Banyaknya darah: 0 | Tidak ada tetesan dan noda; luka di kulit ikut tanpa darah |

Tes otomatis:

```
cd native && cargo test --offline --workspace
./gradlew --offline runGameTestServer
./gradlew --offline runClientPlain -Prhc.selftest=$PWD/build/hasil.json
```

## Hasil ukur

Laptop acuan (RTX 2050 + Intel), dunia datar, jendela kecil. Di dunia biasa FPS lebih rendah.

| Yang diukur | Hasil | Target |
|---|---|---|
| Tambahan tick server, 20 pemain + 100 mob luka | 0,12 md rata-rata | 2 md |
| Sama, 100 mob berdarah dan 1 pemain | 0,54 md | 2 md |
| FPS, 100 mob: Intel / RTX / Intel + Sodium | 249-262 / 288 / 331 | 60 |
| FPS, 100 mob berdarah, 433 noda, 132 tetes (Intel) | 327 | 60 |
| FPS, 40 ragdoll jatuh: Intel / RTX / Intel + Sodium | 236-261 / 274 / 381 | 60 |
| Hitungan gerak di komputer pemain | 0,07-0,16 md per tick | - |
| Hitungan darah di komputer pemain | 0,03 md biasa, 0,29 md paling ramai | - |
| RAM Java seluruh game / RAM Rust | 440-720 MB / di bawah 1 MB | - |

FPS naik turun sekitar 20% antar pengukuran, jadi selisih kecil tidak berarti apa-apa.

## Yang masih kaku

- Bangun dari tanah masih dengan lutut lurus.
- Saat jalan naik tangga, kaki belum menyesuaikan tinggi blok. Saat berdiri sudah.
- Muka belum bergerak: belum ada kelopak mata atau ekspresi yang terlihat orang lain.
- Panah di betis tidak terjangkau tangan. Memegang panah di perut atau kaki di FPP hanya menampilkan ujung bahu.
- Kantong infus menembus sedikit punggung tangan.
- Luka di kulit hanya untuk pemain. Mob berdarah, tapi kulitnya belum berubah.
- Darah hewan keluar dari depan badannya, bukan persis dari letak luka.
- Suara item medis masih memakai suara bawaan Minecraft.

## Batas yang perlu diketahui

- Noda darah hanya ada di komputer masing-masing pemain. Pemain yang baru masuk tidak melihat noda lama, atau pengobatan yang sudah berjalan.
- **Belum dites dengan dua pemain sungguhan.** Tes server memakai pemain buatan. Tes sungguhan butuh persetujuan EULA Minecraft darimu: balas "aku setuju EULA Minecraft".
