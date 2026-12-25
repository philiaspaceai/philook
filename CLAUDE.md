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
./gradlew :app:lintDebug                              # peringatan tingkat error menggagalkan build
./gradlew :app:assembleDebug                          # APK arm64-v8a
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest -Pphilook.abi=x86_64   # untuk emulator
./gradlew :app:bundleRelease -Pphilook.toko=true      # AAB Play Store
```

Uji yang memakai internet dilewati kecuali diminta: `PHILOOK_SUARA=1` (SuaraTest) dan `PHILOOK_UNDUH=1` (GudangTest).

Uji di emulator ada di `JalanTest.kt`. Setelah kedua APK terpasang, satu uji dijalankan dengan:

```sh
adb shell am instrument -w -e class id.kamusjepang.philook.JalanTest#jalanLengkap id.kamusjepang.philook.test/androidx.test.runner.AndroidJUnitRunner
```

### Mencoba tampilan di komputer (Meja)

```sh
./gradlew :meja:installDist
meja/build/install/meja/bin/meja 8123 /tmp/philook-data    # jalankan dari akar repo
```

`./gradlew :meja:run` gagal karena folder kerjanya `meja/`, sedangkan data dibaca relatif dari akar repo. Berkas di `tampilan/web` disajikan langsung, jadi perubahannya cukup dimuat ulang di browser; perubahan Kotlin perlu `installDist` lagi. Kamera dan galeri ditiru dengan `/api/hp/pasang-foto?foto=<jpg>` lalu `/api/hp/galeri`. Tambahkan `?tgl=2026-12-25` untuk meniru tanggal (kata harian, maskot Natal).

### Menilai pembaca foto

```sh
java -cp "meja/build/install/meja/lib/*" id.kamusjepang.philook.meja.Nilai <folder foto> <hasil.json> [utas] [bagian/jumlah] [opsi,opsi]
```

Opsinya tertulis di `Nilai.kt`. Ukur dengan ini sebelum dan sesudah mengubah aturan pembaca foto: aturan yang kelihatannya masuk akal bisa saja memperburuk hasil.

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

**Kamus.** Pencarian kata dan konjugasi dikerjakan hoshidicts (C++, submodul) lewat `mesin/jembatan.cpp` dan `Hoshi.kt`. Isi halaman kata berada di `bahan/aset/kamus/*.bin`, dibaca `Kamus.kt`. Kalimat dipecah menjadi kata oleh `Pemecah.kt`.

**Baca foto**, urut dari `Inti.bacaFoto`:

1. `Mesin.kt`: semua model ONNX. Dua pencari letak, beberapa pembaca.
2. `Pembaca.kt`: menghasilkan `Bacaan` berisi kotak dari pencari bawaan (`s`) dan pencari kedua (`m`). Tiap `Kotak` menyimpan bacaan dua pembaca (`u` dan `b`).
3. `Cerdas.kt`: memilih kotak, memadukan kedua bacaan per huruf, menyambung baris, dan memberi tanda "kurang yakin". Kosakatanya diperiksa `Pembetul.kt`.
4. `Balon.kt`: untuk halaman manga saja, membaca ulang balon yang masih diperdebatkan.
5. `PembacaKata`: mengubah hasilnya menjadi kata yang bisa disentuh, dikirim sebagai peristiwa `foto-kata`.

Hasil sementara dikirim beberapa kali sebelum `selesai`. Semua pekerjaan foto berjalan di satu utas (`kerjaFoto`). Lensa yang diam di bagian kosong memicu baca ulang (`bacaBagian`), dan `Cerdas.sisipkan` menjaga supaya kata yang sudah yakin tidak ditimpa.

Model tambahan yang diunduh diatur `Gudang.kt` (alamat dan SHA-256), dan pilihan Otomatis/Kustom oleh `Keahlian.kt`.

**Dua bentuk rilis.** APK di GitHub memuat semuanya. Dengan `-Pphilook.toko=true`, `bahan/aset` pindah ke paket aset `:paket` karena batas 200 MB Play Store, dan `BuildConfig.TOKO` mematikan suara Edge. Keduanya diuji terpisah di CI.

## Yang mudah terlewat

- Kamus dan model dipetakan ke memori langsung dari dalam APK. Jenis berkas baru di `bahan/aset` harus masuk `noCompress` di `app/build.gradle.kts`, kalau tidak `openFd` gagal di HP.
- `bahan/aset/model/otak.txt` berisi bobot yang urutannya harus sama dengan urutan ciri di `Cerdas.kt`.
- Nomor huruf di `Abjad` bertambah saat pembaca kedua dimuat. Panggil `mesin.panaskan(true)` dulu kalau memakai nomor huruf tanpa membaca foto.
- `bahan/aset/kamus` dibuat oleh `alat/data.mjs` dari `kamus.db` milik Jitendex ID, yang tidak ada di repo ini. Jangan disunting langsung.
- Berkas di `unduhan/` tidak boleh dipindah atau dihapus: aplikasi yang sudah terpasang mengunduh dari alamat itu.
- Kalau data yang keluar dari HP berubah, `PRIVASI.md` dan `toko/formulir.md` harus ikut diperiksa.

## CI dan rilis

- `Uji` jalan di tiap push ke `main`: uji `:inti`, aplikasi di emulator, dan versi Play Store di emulator. Tangkapan layar dan catatannya ada di artefak `layar` dan `layar-toko`.
- Mengubah `alat/hp-asli.env` memicu uji di HP sungguhan (jatah gratis 5 HP sehari). Mengubah `alat/uji-berulang.sh` atau `uji-berulang.yml` menyalakan 12 emulator.
- Untuk rilis: naikkan `versionCode` dan `versionName` di `app/build.gradle.kts`, dan tulis ulang `CATATAN-RILIS.md` karena isinya menjadi catatan rilis di GitHub. Pemilik repo lalu menjalankan `Rilis` sendiri dari tab Actions.
- `Rilis` menolak kalau versinya sudah terbit, `Uji` untuk commit yang sama belum lulus, atau tanda tangannya bukan kunci PhiLook.
