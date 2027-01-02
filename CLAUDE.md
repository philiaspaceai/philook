# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

PhiLook adalah kamus Jepang-Indonesia untuk Android: cari kata, atau foto tulisan Jepang lalu sentuh katanya. Kamus dan pembaca foto jalan tanpa internet. Nama di kode, komentar, teks aplikasi, dan pesan commit semuanya berbahasa Indonesia.

## Perintah

Butuh JDK 21, Android SDK 36, NDK 29.0.14206865, CMake, dan Ninja. Setelah clone tanpa `--recurse-submodules`: `git submodule update --init --recursive`.

```sh
# Mesin kamus untuk komputer. Wajib ada sebelum :inti:test, Meja, dan Nilai.
cmake -S mesin -B /tmp/mesin -G Ninja -DCMAKE_CXX_COMPILER=g++-14 -DCMAKE_C_COMPILER=gcc-14 -DCMAKE_BUILD_TYPE=Release
cmake --build /tmp/mesin --target philook
mkdir -p bahan/host && cp /tmp/mesin/libphilook.so bahan/host/

./gradlew :inti:test                                  # semua uji mesin, memakai kamus dan model asli
./gradlew :inti:test --tests '*KamusTest.kalimat'     # satu uji
./gradlew :inti:test --tests '*YomiwakeTest*'         # setelah menyentuh pemotong kalimat
./gradlew :inti:test --rerun                          # wajib kalau yang berubah hanya bahan/aset, Gradle tidak melihatnya
./gradlew :app:lintDebug                              # peringatan tingkat error menggagalkan build
./gradlew :app:assembleDebug                          # APK untuk HP 64-bit dan 32-bit
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest -Pphilook.abi=x86_64   # untuk emulator
./gradlew :app:bundleRelease -Pphilook.toko=true      # AAB Play Store
```

Tanpa Android SDK, `:inti` dan `:meja` tetap bisa dibangun dan diuji: arahkan `ANDROID_HOME` ke folder kosong dan tambahkan `--configure-on-demand`, misalnya `./gradlew --configure-on-demand :inti:test :meja:installDist`. Aplikasinya sendiri lalu diuji oleh CI.

Uji yang memakai internet dilewati kecuali diminta: `PHILOOK_SUARA=1` (SuaraTest) dan `PHILOOK_UNDUH=1` (GudangTest). `PHILOOK_PAKET=<folder>` menguji paket kamus buatan `alat/kamus-baru.sh` (PembaruanTest).

Uji di emulator ada di `JalanTest.kt`. Setelah kedua APK terpasang, satu uji dijalankan dengan:

```sh
adb shell am instrument -w -e class id.my.philiaspace.philook.JalanTest#jalanLengkap id.my.philiaspace.philook.test/androidx.test.runner.AndroidJUnitRunner
```

### Mencoba tampilan di komputer (Meja)

```sh
./gradlew :meja:run                                        # http://127.0.0.1:8123, data sementara
./gradlew :meja:run --args="8123 /tmp/philook-data"        # Koleksi dan setelan disimpan
```

Berkas di `tampilan/web` disajikan langsung, jadi perubahannya cukup dimuat ulang di browser; perubahan Kotlin perlu dijalankan ulang. Kamera dan galeri ditiru dengan `/api/hp/pasang-foto?foto=<jpg>` lalu `/api/hp/galeri`. Tambahkan `?tgl=2026-12-25` untuk meniru tanggal (kata harian, maskot Natal). Pembaruan dicoba dengan `-Dphilook.versi=1.0.0 -Dphilook.pembaruan=http://...`, yaitu versi aplikasi yang ditiru dan alamat folder berisi `kamus-<FORMAT>.txt` dan `versi.txt`.

### Menilai pembaca foto

```sh
./gradlew :meja:installDist
java -Dphilook.utas=4 -cp "meja/build/install/meja/lib/*" id.my.philiaspace.philook.meja.Nilai <folder foto> <hasil.json> [foto sekaligus] [bagian/jumlah] [opsi,opsi]
```

Opsinya tertulis di `Nilai.kt`; `philook.utas` adalah jumlah potongan yang dibaca bersamaan (bawaannya 1). Opsi `potong` memberi gambarnya langsung ke Phigan dan hanya berguna untuk mencocokkan `Phigan.kt` dengan aslinya. Mutu aplikasi dinilai tanpa opsi itu: pernah ada perubahan yang hasil Phigan-nya tetap bagus, tetapi balon manga turun 4 sampai 9 poin di alur lengkapnya. Periksa semua jenis foto (papan, struk, tulisan tangan, halaman manga, dan balon lepas), karena yang menolong satu jenis sering merusak jenis lain. Ukur dengan ini sebelum dan sesudah mengubah aturan pembaca foto: aturan yang kelihatannya masuk akal bisa saja memperburuk hasil. Foto dari pengguna tidak boleh masuk repo publik ini, jadi `FotoTest` memakai `Kotak` tiruan.

## Susunan besar

**Tampilan ↔ mesin.** Seluruh tampilan adalah HTML/CSS/JS biasa di `tampilan/web`, dijalankan dalam WebView. Tampilan bertanya dengan `tanya('cari', {q})`, yaitu `fetch('/api/cari?q=...')`, dan `Inti.jawab` menjawabnya. Pekerjaan lama (baca foto, suara, unduhan) langsung dijawab, lalu hasilnya menyusul lewat `peristiwa(nama, isi)` yang diterima di JS dengan `saat(nama, f)`.

Mesin yang sama dipakai oleh dua tuan rumah:

| | HP (`app/`) | Komputer (`meja/`) |
| --- | --- | --- |
| Permintaan | `MainActivity.layani` mencegat permintaan WebView | `Meja.kt`, server HTTP |
| Peristiwa | `evaluateJavascript` | aliran `/api/peristiwa` |
| `/api/hp/*` (kamera, izin, galeri, versi) | `MainActivity.jawabHp` | `tiruan` di `Meja.kt` |

Alamat `hp/` baru di `MainActivity` perlu tiruannya di `Meja.kt` supaya tampilannya tetap bisa dicoba di komputer.

**`:inti` adalah Kotlin murni tanpa Android**, dengan target JVM 8. ONNX Runtime di sana `compileOnly`, karena `:app` memakai versi Android sedangkan `:meja` dan uji memakai versi JVM.

**JavaScript** tidak memakai bundler atau modul. Semua berkas berbagi satu ruang nama dan urutan `<script>` di `index.html` menentukan. `mulai.js` dimuat terakhir. Lensa (`#lup`) hanya satu dan berpindah antar layar sebagai logo, tombol cari, dan kaca pembesar. Sifat yang bergantung pada tempatnya (kelas, `pointer-events`, label) hanya diatur di `jadi()` dalam `lensa.js`; mengaturnya di tempat lain pernah membuat lensa tidak bisa digeser.

**Kamus.** Pencarian kata dan konjugasi dikerjakan hoshidicts (C++, submodul) lewat `mesin/jembatan.cpp` dan `Hoshi.kt`. Isi halaman kata berada di `bahan/aset/kamus/*.bin`, dibaca `Kamus.kt`.

**Kamus nama** (`KamusNama.kt`, berkasnya di `bahan/aset/nama`) berisi nama orang, tempat, dan perusahaan dari JMnedict JP-ID. Nama memakai kelas `Halaman` yang sama dengan nomor mulai dari `KamusNama.DASAR`, dan di tampilan bertanda `nm`. Aturannya: kosakata selalu didahulukan, dan nama selalu terlihat berbeda (warna ungu, cap "Nama dari JMnedict"). Karena 桜/さくら ada di keduanya, `kunci()` di `dasar.js` membedakannya, sedangkan Koleksi hanya menyimpan tulisan dan bacaan. Di kalimat dan foto, `Pemecah.nama` menyatukan kanji lepas hasil Yomiwake kalau gabungannya sebuah nama. `NamaTest` menjaga supaya kata biasa seperti 二羽 dan 三名 tidak ikut berubah.

**Dari kalimat ke kata.** `Pemecah.pecah` menjalankan Yomiwake, lalu tiga tahap khusus PhiLook dengan urutan ini: `Hormat.rapikan`, `majemuk`, `nama`. Ketiganya mengubah hasil di semua tempat sekaligus (pencarian kalimat, kalimat contoh, foto). Sebelum memakai aturan baru, bandingkan jawaban `/api/pecah` dari versi lama dan baru di ribuan kalimat dan baca semua yang berubah; salahnya hampir selalu di kata yang tidak terpikir.

**Kata majemuk** (`Majemuk.kt`): kata kerja bentuk sambung + kata kerja lain disatukan kalau gabungannya ada di kamus (使いきれる = 使いきる). Kalau tidak ada, bagian keduanya memakai kelompok arti "sufiks" atau "verba bantu" dari kamus, dikirim ke tampilan sebagai `sf`, dan `kunci()` membedakannya dari kata biasa. `Majemuk.bagian` mengisi "Terdiri dari" di halaman kata, hanya kalau tulisan dan bacaan kedua bagiannya sama-sama pas.

**Bentuk hormat** (`Hormat.kt`): di pola お…ください, お…になる, お…します, dan お…の方, isinya dianggap kata kerja. Bentuknya diubah ke bentuk biasa lalu Yomiwake ditanya lagi, jadi ベルトをおしめ下さい = 締める dan bukan おしめ (popok). Kata benda yang wajar tanpa を (おつりください) didaftar di `BENDA`.

**Kanji** (`KamusKanji.kt`, satu berkas `bahan/aset/kamus/kanji.bin`) berisi arti dan bacaan dari KANJIDIC JP-ID, ditambah 24 kata paling lazim untuk tiap kanji. Katanya disimpan sebagai tulisan dan bacaan, bukan nomor, supaya tetap cocok dengan edisi kamus mana pun. Kamus unduhan yang dibuat sebelum 1.6.0 tidak memuat berkas ini, jadi `BerkasPembaruan` memakai yang bawaan. Di `kata.js`, halaman kata dan halaman kanji berbagi satu `jejak` (tombol kembali) lewat `pasangHalaman`; `kataKini` kosong di halaman kanji.

**Yomiwake** (`inti/.../yomiwake/`, dipakai lewat `Pemecah.kt`) memotong kalimat dan memilih kata serta bacaannya: `Kisi` mengumpulkan semua potongan yang mungkin, `Pemilih` menilainya dengan `Model` (`bahan/aset/model/yomiwake.bin`), `Otak` membaca seluruh kalimat dengan jaringan saraf kecil (`otak.onnx`, `otak.bin`) untuk memilih ulang kata di potongan yang diperebutkan dan memilih artinya, lalu `Rangkai` menjalankan aturan potong. Kode dan modelnya salinan dari [proyek Yomiwake](https://github.com/philiaspaceai/yomiwake), tempat modelnya dilatih dan dinilai. PhiLook tidak mengambil apa pun dari sana saat dibangun. Modelnya ikut aplikasi, bukan ikut data kamus, jadi kamus unduhan memakai model yang sama. Hasilnya dipakai di pencarian kalimat (`Kamus.cari`), kalimat contoh (`/api/pecah`), dan foto (`PembacaKata`).

Yang khusus PhiLook, tidak ada di proyek aslinya:

- `Pemecah.lazim` menampilkan ejaan utama untuk kata yang ditulis kana (ある menjadi 有る, bukan 在る; すごい menjadi 凄い, bukan スゴイ).
- Arti pilihan `Otak` dibawa `Temuan.makna` dan dikirim sebagai `m`: nomor arti di entri pertama, dihitung dari nol melewati semua grupnya, dengan `a` berisi arti itu. Halaman kata menampilkannya sebagai "Kemungkinan arti di kalimat ini" kalau bukan arti pertama. Kata "kemungkinan" disengaja: waktu yakin pun sekitar satu dari sepuluh masih salah, jadi semua arti lain harus tetap terlihat. Isi arti bisa berbeda di ejaan lain, jadi dihitung untuk halaman yang ditampilkan (`tampil`).
- Modelnya dimuat di belakang layar waktu kamera dibuka atau pencarian pertama (`Rak.siagakan`), karena memuatnya makan satu sampai tiga detik di HP lambat.
- Hasil sementara di foto memakai cara `cepat` (tanpa `Otak`). Potongannya sama, jadi kotaknya tidak bergeser waktu hasil akhirnya datang.
- `Yomiwake.bentuk` memberi nama rangkaian: `harus` (行かなければならない), `-ないで`, dan `hormat` (ご用意). Namanya diterjemahkan di `Bentuk.kt`, dan `imbuhan` di `cari.js` mencocokkan hasil terjemahannya, jadi keduanya harus diubah bersama.

Arti dikenali dari isinya (`Otak.sidikArti`). Kata yang terjemahannya berubah di kamus baru tidak lagi dipilihkan artinya sampai `otak.bin` dirakit ulang di proyek Yomiwake; tidak ada yang rusak, hanya kembali ke urutan kamus.

`otak.onnx` harus dikecilkan dengan `reduce_range=True`; tanpa itu hasilnya kacau di prosesor x86 lama (sebagian mesin CI), walau di HP tetap benar.

Untuk memasang versi baru: ganti `yomiwake.bin`, `otak.onnx`, dan `otak.bin`, samakan perubahan di `Kisi`, `Pemilih`, `Otak`, `Rangkai`, dan `Kosakata`, lalu buat ulang `inti/src/test/resources/yomiwake.tsv`. Tiap barisnya kalimat, tab, lalu potongannya dipisah spasi: `teks:kata/baca+kata/baca`, atau `teks` saja kalau di luar kamus. Jawabannya dari perintah `jawab` di program aslinya (nomor halamannya dicari di `hal.tsv`), dan kalimatnya dari `uji/*.tsv` serta `bahan/latih/tulis.tsv` di sana.

**Pembaruan** (`Pembaruan.kt`, tampilannya `baru.js`). Aplikasi membaca dua catatan `kunci=nilai` di rilis GitHub: `kamus-<FORMAT>.txt` di rilis `kamus`, dan `versi.txt` di rilis terbaru (hanya APK GitHub). Paket kamus dibongkar ke folder sendiri, dicoba dulu, dan baru dipakai setelah tampilan meminta `pembaruan?pakai=1`. `Inti` memegang semua yang bergantung pada kamus dalam satu `Rak` yang diganti sekaligus. Nomor kata (`i`) berbeda di tiap edisi, jadi tampilan harus memuat ulang semua katanya setelah itu (`terapkanKamus`). Kamus unduhan yang dua kali gagal dibuka akan dibuang, dan kamus bawaan dipakai lagi.

**Baca foto**, urut dari `Inti.bacaFoto`:

1. `Mesin.kt`: semua model ONNX. `letak` mencari tulisan dengan PP-OCRv6; gambar besar dihitung per potongan yang bertumpuk (`peluang`), karena sekaligus memorinya hampir 1 GB.
2. `Phigan.kt`: pembacanya, salinan `recognizer.py` dari [repo Phigan](https://github.com/philiaspaceai/phigan). Hasilnya harus sama persis dengan aslinya; `FotoTest.samaDenganAslinya` menjaganya.
   Yang tidak ada di aslinya hanya `bacaCepat`, yang dipakai alur foto: tulisan pendek dibaca dulu dalam ukuran kecil dan diulang penuh kalau ada huruf yang kurang yakin.
3. `Pembaca.kt`: menghasilkan `Bacaan` berisi satu `Kotak` per baris. Fotonya dicari di dua ukuran, yang sudah terbaca yakin tidak dibaca lagi, dan beberapa potongan dibaca bersamaan. Satu potongan yang dikeroyok beberapa utas hampir tidak lebih cepat.
4. `Cerdas.kt`: menyambung baris dan memberi tanda "kurang yakin". Huruf yang ragu diperiksa kosakatanya oleh `Pembetul.kt`.
5. `PembacaKata`: mengubah hasilnya menjadi kata yang bisa disentuh, dikirim sebagai peristiwa `foto-kata`.

Yang sudah dicoba dan jangan diulang tanpa alasan: ukuran pencarian kedua 1280 memangkas sepertiga waktunya, tetapi papan yang penuh tulisan kecil turun 1,7 poin. Di Xiaomi 14, 60% waktunya dipakai pencarian kedua itu; arena memori, spinning, dan XNNPACK tidak membuatnya lebih cepat (XNNPACK malah empat kali lebih lambat). `Mesin.utas` selalu menyisakan satu inti prosesor: tanpa itu layarnya macet, dan emulator CI mati di tengah uji.

Foto manga (dikenali `Cerdas.halamanManga`, atau dipilih lewat tombol Manga) disusun `Pembaca.manga`: baris satu balon selalu disambung, dan balon yang diragukan dibaca sebagai satu gambar utuh. Foto satu-dua balon juga dicari sekali lagi dengan `cari-manga.onnx`; tanpa itu balon lepas turun dari 94 ke 88. Pencari itu jangan dipakai di halaman utuh (turun 1 poin) atau di foto lain (tulisan tangan turun 2 poin).

Untuk memasang Phigan baru: salin berkas dari `src/phigan/models` di sana (`detector` = `cari`, `encoder` = `phigan-badan`, `chars` = `phigan-huruf`, `lines` = `phigan-baris`, `classifier` = `phigan-kelas`), tulis ulang `phigan-huruf.txt` dari `characters` di `vocab.json` (satu kelas per baris), samakan `Phigan.kt`, lalu buat ulang `inti/src/test/resources/phigan/jawaban.tsv` (nama gambar, teks, rata-rata keyakinan) dengan programnya.

Hasil sementara dikirim beberapa kali sebelum `selesai`. Semua pekerjaan foto berjalan di satu utas (`kerjaFoto`). Lensa yang diam di bagian kosong memicu baca ulang (`bacaBagian`), dan `Cerdas.sisipkan` menjaga supaya kata yang sudah yakin tidak ditimpa. Potongan yang dibaca ulang membelah tulisan di tepinya, jadi kotak di tepi ditandai `belah` dan hanya boleh menambah, tidak pernah menggantikan.

Model tambahan yang diunduh (naskah kuno) diatur `Gudang.kt` (alamat dan SHA-256) dan dinyalakan lewat `Keahlian.kt`. `Gudang` menghapus berkas model yang tidak dikenalnya lagi.

**Dua bentuk rilis.** APK di GitHub memuat semuanya. Dengan `-Pphilook.toko=true`, `bahan/aset` pindah ke paket aset `:paket` karena batas 200 MB Play Store, dan `BuildConfig.TOKO` mematikan suara Edge serta pembaruan aplikasi (izin pasang APK hanya ada di `app/src/github`). Keduanya diuji terpisah di CI.

## Yang mudah terlewat

- Gambar maskot (Ayumu) di `tampilan/web/img` adalah salinan, dan aslinya ada di repo publik `ayumu-assets`. Tiap kostum punya empat pose di `maskot/<kostum>`, dan `acara.js` memilih foldernya menurut tanggal HP. Tangan yang terangkat di pose `sambut` adalah tempat lensa di layar sapaan, jadi kostum baru perlu tanggal di `JADWAL` dan letak tangannya di `TANGAN`. Untuk melihatnya di komputer, buka `?tgl=2027-01-01`.
- Perkenalan (`tur.js`) memakai layar foto, halaman kata, dan pencarian yang sesungguhnya. Yang tiruan hanya fotonya, bernomor -1, dengan hasil baca yang ditulis tangan di `KATA_TUR`. Selama `tur.n` bukan 0, `TA` dan `--ta` ikut bertambah setinggi pemandunya, jadi layar yang menempel di atas harus memakai keduanya. Mengubah `#rana`, `#baki`, `.simpan`, atau `#fcari` berarti menjalankan perkenalannya lagi (ujinya `perkenalan` di `JalanTest`).
- Petunjuk yang muncul sekali (`sekali()` di `tur.js`) dicatat di setelan `tip-<nama>`.
- APK dan AAB memuat dua bagian: arm64-v8a dan armeabi-v7a (HP 32-bit). Pustaka C++ baru harus tersedia untuk keduanya, dan `bangun-rilis.sh` menolak kalau salah satunya hilang. Di CI, bagian 32-bit diuji di Android 11, emulator terakhir yang punya penerjemah ARM 32-bit. WebView di sana versi 83, jadi yang diuji hanya mesin dan pembaca fotonya (`mesinTanpaTampilan`), bukan tampilannya.
- Tampilan butuh WebView 105 ke atas (`MainActivity.WEBVIEW`); di bawah itu pengguna diminta memperbarui WebView. Kalau `gaya.css` atau JavaScript memakai fitur browser yang lebih baru, naikkan angkanya.
- Uji JVM di komputer memakai libstdc++, sedangkan HP memakai libc++, jadi urutan hasil mentah dari mesin boleh berbeda.
- Kamus dan model dipetakan ke memori langsung dari dalam APK. Jenis berkas baru di `bahan/aset` harus masuk `noCompress` di `app/build.gradle.kts`, kalau tidak `openFd` gagal di HP.
- Ciri di `yomiwake/Pemilih.kt`, jenis huruf di `Huruf.kt`, dan golongan di `Kosakata.kt` harus sama persis dengan pelatihnya. Sedikit saja berbeda, hasilnya rusak tanpa pesan apa pun; `YomiwakeTest.samaDenganAslinya` menjaganya. Uji itu membolehkan 1% berbeda karena data kamus berubah tiap hari, dan `kamus.yml` ikut menjalankannya.
- `mesin/cari.cpp` adalah salinan `lookup.cpp` dari hoshidicts yang ditambah cara mencari semua panjang. Periksa lagi waktu submodulnya diperbarui.
- `bahan/aset/model/sambung.txt` berisi bobot untuk memutuskan dua baris bersambung atau tidak. Urutannya harus sama dengan urutan ciri di `Cerdas.sambung`. `otak.onnx` dan `otak.bin` milik Yomiwake, bukan pembaca foto.
- Model Phigan menyimpan bobot 4 dan 8 bit. Opsi `session.disable_quant_qdq` di `Mesin.sesi` membukanya sekali saat dimuat; tanpa itu bacanya dua kali lebih lama.
- Nama paketnya `id.my.philiaspace.philook` dan tidak bisa diganti lagi setelah terdaftar di Play Store. Sampai 1.3.0 namanya `id.kamusjepang.philook`, yang bagi Android adalah aplikasi lain: tidak bisa ditimpa, dan Koleksinya tidak ikut pindah.
- Repo ini berdiri sendiri. Saat dibangun tidak ada kode, data, atau kunci yang diambil dari repo Philia Space lain; Yomiwake dan Phigan adalah salinan yang diperbarui dengan tangan. Yang dipakai dari luar hanya rilis publik `jitendex-jp-id`, `jmnedict-jp-id`, `kanjidic-jp-id`, dan `jidict-frequency-yomitan`, dicari lewat `index.json` masing-masing seperti di Yomitan.
- `bahan/aset/kamus`, `bahan/aset/gambar`, dan `bahan/aset/nama` dibuat oleh `alat/kamus-baru.sh`: `nama.mjs` menyusun kamus nama, `rakit.mjs` mengunduh rilis Jitendex JP-ID dan JLPT dan merakit `kamus.db`, `data.mjs` mengubahnya menjadi berkas untuk aplikasi, lalu `kanji.mjs` menambahkan data kanji dari hasil itu. Jangan disunting langsung.
- `alat/sumber` memuat dua data yang tidak ada di rilis-rilis itu, dalam bentuk tabel yang diringkas: `nada.tsv.gz` dari 大辞泉 (kata, bacaan hiragana, posisi nada) dan `kekerapan.tsv.gz` dari JPDB v2.2 (kata, bacaan hiragana, peringkat biasa, peringkat ㋕ saat ditulis dengan kana). Sumbernya tidak punya alamat pembaruan, jadi versi barunya harus diganti dengan tangan.
- Bentuk isi entri di `isi.bin` ditulis `alat/ringkas-isi.mjs` dan dibaca `tampilan/web`. Catatan yang menyebut kamus referensi (Koujien, Shinmeikai, dan lainnya) sengaja dibuang di sana dan tidak boleh bocor; ada ujinya di `KamusTest`.
- Rilis baru JMnedict JP-ID dan KANJIDIC JP-ID tidak memicu pembaruan sendiri. Isinya ikut diperbarui saat Jitendex JP-ID atau JLPT punya rilis baru.
- Kalau susunan `bahan/aset/kamus` atau `bahan/aset/nama` berubah sampai aplikasi lama tidak bisa membacanya, naikkan `FORMAT` di `Pembaruan.kt`. Aplikasi lama tetap membaca catatan dengan nomor lamanya, jadi berkas untuk format lama di rilis `kamus` jangan dihapus.
- Rilis `kamus` tidak boleh dihapus atau dijadikan rilis terbaru: aplikasi yang terpasang mengunduh dari sana, dan `versi.txt` diambil dari rilis terbaru.
- Berkas di `unduhan/` (model untuk versi sampai 1.10.0) tidak boleh dipindah atau dihapus: aplikasi yang sudah terpasang mengunduh dari alamat itu.
- Kalau data yang keluar dari HP berubah, `PRIVASI.md` dan `toko/formulir.md` harus ikut diperiksa.

## CI dan rilis

- `Uji` jalan di tiap push ke `main`: uji `:inti`, aplikasi di emulator, dan versi Play Store di emulator. Tangkapan layar dan catatannya ada di artefak `layar` dan `layar-toko`. Kalau gagalnya "Emulatornya mati di tengah uji", jalankan ulang job yang gagal saja. Kalau matinya berkali-kali di uji yang sama, penyebabnya bisa aplikasinya: pembaca foto yang memakai semua inti prosesor pernah mematikan emulatornya empat kali berturut-turut.
- Uji di HP sungguhan (`HP asli`, jatah gratis 5 HP sehari) dijalankan dari tab Actions, atau dengan mengubah `alat/hp-asli.env`. Logcat-nya memuat baris `PHILOOK waktu:` berisi lama tiap langkah baca foto. Mengubah `alat/uji-berulang.sh` atau `uji-berulang.yml` menyalakan 12 emulator.
- `Kamus baru` (`kamus.yml`) jalan tiap hari. Kalau ada rilis Jitendex JP-ID atau JLPT yang belum diterbitkan, datanya dirakit, diuji, dan diunggah ke rilis `kamus`. Tidak butuh kunci. GitHub mematikan jadwal di repo publik yang 60 hari tanpa kegiatan; nyalakan lagi dari tab Actions.
- Untuk rilis: naikkan `versionCode` dan `versionName` di `app/build.gradle.kts`, tulis ulang `CATATAN-RILIS.md` (catatan rilis di GitHub), dan tulis ulang `toko/catatan.txt` (catatan di Play Store: baris pertama nomor versinya, sisanya paling banyak 500 huruf). Pemilik repo lalu menjalankan `Rilis` sendiri dari tab Actions. Di antara commit rilis dan tombol itu jangan mendorong commit `[skip ci]`, karena `Rilis` menuntut `Uji` yang lulus untuk commit terakhir.
- `Rilis` juga membuat AAB dan mengirimnya ke Play Store lewat job terpisah (`alat/kirim-play.py`, akses dari secret `PLAY_AKUN`). Tanpa secret itu, rilisnya hanya ke GitHub. Kalau kirimannya gagal, tekan **Re-run failed jobs**; versi yang sudah terkirim dilewati. Tujuannya `JALUR` di skrip itu: `alpha` (pengujian tertutup), diganti `production` setelah PhiLook boleh terbit ke publik. `Cek akses Play Store` memeriksa kuncinya tanpa mengubah apa pun, dan `alat/uji-kirim-play.py` menguji skripnya dengan server tiruan.
- `HP asli` hanya bisa dijalankan dari `main` (kunci Firebase menolak yang lain). Xiaomi kadang menolak sentuhan dan tombol buatan (`input event inject fail` di logcat): geseran lensanya dilewati, tetapi `jalanLengkap` masih bisa gagal di tombol kembali. Itu bukan kesalahan aplikasi.
- `alat/uji-pasang.sh` memasang APK rilis yang asli (bukan debug) di emulator: baru, lalu sebagai pembaruan dari rilis sebelumnya. `Rilis` menjalankannya sebelum menerbitkan, dan `Pasang rilis` (`pasang.yml`) menjalankannya untuk dua rilis terakhir di beberapa versi Android. APK rilis hanya berisi pustaka ARM (64-bit dan 32-bit), jadi emulatornya harus punya penerjemah ARM; API 33 tidak punya dan selalu gagal dengan `NO_MATCHING_ABIS`.
- `Rilis` menolak kalau versinya sudah terbit, `Uji` untuk commit yang sama belum lulus, APK-nya gagal dipasang, atau tanda tangannya bukan kunci PhiLook. APK-nya membawa kamus terbaru dari rilis `kamus`, bukan selalu yang ada di repo.
- Pesan "package appears to be invalid" di HP muncul juga kalau unduhan APK-nya rusak. Cocokkan dulu SHA-256 berkasnya dengan `versi.txt` di rilis sebelum mencari kesalahan di kode.
