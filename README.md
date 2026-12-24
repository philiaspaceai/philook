# PhiLook

Kamus Jepang–Indonesia untuk Android dari komunitas [Philia Space](https://philiaspace.my.id/). Satu lensa untuk semuanya: arahkan ke tulisan Jepang, artinya muncul di dalam kaca.

- 296 ribu kata, dicari dengan kanji, kana, romaji, bentuk konjugasi, atau satu kalimat utuh.
- Foto menu, papan, atau buku, lalu sentuh katanya. Bagian yang terlewat dibaca ulang begitu lensa diam di atasnya.
- Suara dari JapanesePod101, LanguagePod101, Jisho, lalu Edge. Tanpa internet memakai suara buatan HP.
- Kata yang disimpan jadi stiker di Koleksi.
- Kamus dan pembaca foto jalan tanpa internet. Foto tidak pernah keluar dari HP.

APK ada di halaman [Releases](https://github.com/philiaspaceai/philook/releases). Versi web kamusnya: [kamusjepang.id](https://kamusjepang.id).

## Isi repo

| Folder | Isi |
| --- | --- |
| `app/` | Aplikasi Android: kamera, galeri, layar pembuka, dan WebView |
| `tampilan/web/` | Seluruh tampilan (HTML, CSS, JavaScript biasa) |
| `inti/` | Kamus, pemecah kalimat, pembaca foto, dan suara dalam Kotlin murni |
| `mesin/` | Mesin kamus [hoshidicts](https://github.com/Manhhao/hoshidicts) dan jembatannya ke Kotlin |
| `meja/` | Server kecil untuk mencoba tampilan di komputer |
| `alat/` | Skrip pembuat bahan (data kamus dan daftar huruf) |

Data kamus dan model pembaca foto tidak disimpan di git. Ambil `bahan.tar` dari Releases dengan tag `bahan-1`, lalu buka di folder `bahan/`.

## Membangun

Butuh JDK 21, Android SDK 36, NDK 29, CMake, dan Ninja.

```sh
git clone --recurse-submodules https://github.com/philiaspaceai/philook
cd philook
./gradlew :app:assembleDebug
```

Mencoba tampilannya di komputer: bangun `mesin/` dengan CMake (GCC 14 ke atas), taruh hasilnya di `bahan/host/libphilook.so`, lalu `./gradlew :meja:run`.

## Lisensi

Kode berlisensi [GPLv3](LICENSE). Mesin kamus, cara mengambil suara, dan `EdgeTtsToken.kt` berasal dari [Hoshi Reader Android](https://github.com/HuangAntimony/hoshi-reader-android) (GPLv3). Data kamus CC BY-SA 4.0. Daftar lengkapnya di [PIHAK-KETIGA.md](PIHAK-KETIGA.md).

Maskot dan logo Philia Space milik Philia Space dan tidak termasuk dalam lisensi kode.
