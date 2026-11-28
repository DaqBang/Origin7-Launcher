# Origin7 Launcher

Launcher peribadi Ketick gaya "OriginOS 7" untuk **Redmi Turbo 5 Max** (Android 16). Fasa 1.

## Ciri fasa 1
1. **Kaca membias sebenar**: shader AGSL membengkokkan wallpaper di tepi panel + kabur + pecahan warna
2. **Cahaya dinamik**: kilauan kaca bergerak ikut kecondongan telefon (accelerometer)
3. **Wallpaper paralaks 3D** + wallpaper "Cahaya & Bayang" yang bertukar siang/malam sendiri, atau gambar galeri
4. **Aksen auto** dari warna wallpaper (Palette), teks auto gelap/cerah
5. **Grid bebas**: 4x7 lalai, kolum 3–6, baris 5–8, berbilang halaman, alih item
6. **Folder besar** 1x1 / 2x2 / 4x2 berwarna; app dalam folder besar boleh dibuka terus
7. **Smart Stack**: widget bertindan, leret atas/bawah, bertukar sendiri ikut waktu
8. **Flip Card**: ketuk untuk terbalik (Jam/Kalendar, Bateri/Storan)
9. **Island**: muzik (main/jeda/seterusnya), pemasa & jam randik, notis cas
10. **Fizik spring** pada semua sentuhan, alihan, saiz, folder, halaman

## Ciri fasa 2
11. **Animasi buka app** membesar / didedah dari ikon yang diketuk
12. **Peralihan halaman**: Kedalaman, Kubus, Lipat, Karusel
13. **Ikon bernafas** (pilihan) + lantunan spring bila disentuh
14. **Carian sejagat**: app, kalkulator, penukar unit, kenalan, tetapan, web, Play Store
15. **Cadangan app** ikut waktu & tabiat (drawer + widget "Cadangan app")
18. **Vault**: leret kiri pada dock, buka dengan cap jari / PIN
19. **Mod tetamu**: hanya app dipilih, keluar perlu cap jari / PIN
20. **Skrin -1**: panel pantas, lampu suluh, cuaca ikut jam, media, langkah, kalendar, nota

(16 & 17 = AI, ditangguh.)

## Ciri fasa 3
21. **Panel kawalan**: Internet, Bluetooth, lampu suluh, Jangan Ganggu, mod bunyi, putaran, kamera, kunci + gelangsar kecerahan, media, dering
22. **Ketuk dua kali** = kunci skrin (Accessibility "Origin7 Lock") atau tindakan lain
23. **Gestur bucu** (4 bucu: app atau tindakan), **cubit** = mod edit, **leret bawah** boleh pilih tindakan
24. **Pek ikon** (ADW/Nova/GO) + 5 bentuk ikon
25. **Ikon bertema** ikut warna wallpaper (guna ikon monokrom Android 13)

## Guna
| Aksi | Hasil |
|---|---|
| Leret atas | Drawer + carian |
| Leret bawah | Notifikasi |
| Leret kanan dari halaman 1 | Skrin -1 |
| Leret kiri pada dock | Vault |
| Tekan lama ruang kosong | Menu home: widget, folder, halaman, wallpaper, tetapan |
| Tekan lama item | Alih / saiz / warna / folder / dock / buang |
| Butang Home di home | Balik ke halaman 1 |

Island perlu **akses notifikasi**: Tetapan > Island > Beri akses.

## Build
Push ke `main` → GitHub Actions → **Releases** > `Origin7.apk`.
Ditandatangani `app/origin.jks` (peribadi) supaya update tak padam susunan.

Minimum Android 13 (shader AGSL).
