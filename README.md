# PhiLook

Kamus Jepang–Indonesia untuk Android dari komunitas [Philia Space](https://philiaspace.my.id/). Satu lensa untuk semuanya: arahkan ke tulisan Jepang, tulisannya diperbesar dan artinya langsung muncul.

- 296 ribu kata dan 745 ribu nama (orang, tempat, perusahaan), dicari dengan kanji, kana, romaji, bentuk konjugasi, atau satu kalimat utuh.
- 10 ribu kanji dengan arti, bacaan, dan jumlah goresannya, dibuka dengan menyentuh kanji di sebuah kata.
- Kalimat dibaca oleh Yomiwake, model kecil yang memotong kata serta memilih bacaan dan artinya dari kata di sekitarnya: 辛い dibaca からい di depan カレー, つらい di 別れが辛い. Arti yang paling cocok dengan kalimatnya ditaruh paling atas.
- Foto menu, papan, atau buku, lalu sentuh katanya. Bagian yang terlewat dibaca ulang begitu lensa diam di atasnya.
- Papan, struk, tulisan tangan, buku, dan manga dibaca oleh Phigan, model buatan Philia Space sendiri. Huruf yang masih meragukan ditandai.
- Suara dari JapanesePod101, LanguagePod101, Jisho, lalu Edge. Tanpa internet memakai suara buatan HP.
- Kata yang disimpan jadi stiker di Koleksi.
- Kamus baru ditawarkan di beranda dan dipasang dari dalam aplikasi.
- Kamus dan pembaca foto jalan tanpa internet. Foto tidak pernah keluar dari HP.

Butuh Android 8 ke atas. Versi web kamusnya: [kamusjepang.id](https://kamusjepang.id).

## Memasang

Unduh `.apk` terbaru dari [Releases](https://github.com/philiaspaceai/philook/releases/latest), lalu buka di HP. Kalau muncul "package appears to be invalid" atau "paket tidak valid", unduhannya rusak di jalan: hapus berkasnya, unduh sekali lagi, lalu pasang. Kata yang sudah disimpan tetap ada. Mulai versi 1.2.0, pembaruan dari dalam aplikasi memeriksa unduhannya sendiri.

## Isi repo

| Folder | Isi |
| --- | --- |
| `app/` | Aplikasi Android: kamera, galeri, layar pembuka, dan WebView |
| `tampilan/web/` | Seluruh tampilan (HTML, CSS, JavaScript biasa) |
| `inti/` | Kamus, pemecah kalimat, pembaca foto, dan suara dalam Kotlin murni |
| `mesin/` | Mesin kamus [hoshidicts](https://github.com/Manhhao/hoshidicts) dan jembatannya ke Kotlin |
| `meja/` | Server kecil untuk mencoba tampilan di komputer |
| `bahan/aset/` | Data kamus yang sudah diolah, gambar kamus, dan model pembaca foto |
| `unduhan/` | Cadangan model tambahan yang diunduh dari dalam aplikasi |
| `alat/` | Perakit data kamus dari rilis [Jitendex JP-ID](https://github.com/philiaspaceai/jitendex-jp-id), [JMnedict JP-ID](https://github.com/philiaspaceai/jmnedict-jp-id), [KANJIDIC JP-ID](https://github.com/philiaspaceai/kanjidic-jp-id), dan [JLPT](https://github.com/philiaspaceai/jidict-frequency-yomitan), dan skrip APK rilis |

## Cara membaca foto

1. Pencari PP-OCRv6 menandai letak tulisan. Foto yang besar dicari per bagian supaya hemat memori (`Mesin.kt`).
2. [Phigan](https://github.com/philiaspaceai/phigan), model buatan Philia Space, membaca tiap bagian yang ditandai dengan dua cara: huruf satu per satu, dan sebaris sekaligus. Peluang keduanya digabung (`Phigan.kt`). Beberapa bagian dibaca bersamaan (`Pembaca.kt`).
3. Huruf yang masih ragu diperiksa dengan kamus dan diberi tanda (`Cerdas.kt`, `Pembetul.kt`).
4. Tiap pasang baris diputuskan bersambung atau tidak, supaya kata yang terpotong ganti baris tetap utuh.
5. Di foto manga, balon yang masih diragukan dibaca Phigan sebagai satu gambar utuh. Foto satu-dua balon dicari sekali lagi dengan pencari khusus komik.

Untuk menilai hasilnya di folder foto sendiri, jalankan `Nilai` di `meja/`.

## Membangun

Butuh JDK 21, Android SDK 36, NDK 29, CMake, dan Ninja.

```sh
git clone --recurse-submodules https://github.com/philiaspaceai/philook
cd philook
./gradlew :app:assembleDebug
```

Mencoba tampilannya di komputer: bangun `mesin/` dengan CMake (GCC 14 ke atas), taruh hasilnya di `bahan/host/libphilook.so`, lalu `./gradlew :meja:run`.

## Privasi

Foto dan pencarian tidak keluar dari HP. Penjelasan lengkapnya di [Kebijakan Privasi](PRIVASI.md).

## Lisensi

Kode berlisensi [GPLv3](LICENSE). Mesin kamus, cara mengambil suara, dan `EdgeTtsToken.kt` berasal dari [Hoshi Reader Android](https://github.com/HuangAntimony/hoshi-reader-android) (GPLv3). Data kamus CC BY-SA 4.0. Daftar lengkapnya di [PIHAK-KETIGA.md](PIHAK-KETIGA.md).

Maskot dan logo Philia Space milik Philia Space dan tidak termasuk dalam lisensi kode.
