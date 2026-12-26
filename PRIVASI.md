# Kebijakan Privasi PhiLook

Berlaku sejak 25 Desember 2026, untuk aplikasi Android **PhiLook Kamus Jepang Indonesia** (`id.my.philiaspace.philook`) yang dibuat oleh Philia Space.

**Singkatnya:** PhiLook tidak punya akun, iklan, pelacak, atau server sendiri. Foto dan pencarianmu tidak keluar dari HP. Internet hanya dipakai saat kamu menekan tombol suara, untuk mengecek pembaruan paling sering sekali sehari (bisa dimatikan), dan saat kamu sendiri mengunduh sesuatu.

## Yang diproses di HP saja

- **Foto dan kamera.** Kamera hanya menyala di layar Foto, setelah kamu memberi izin. Foto dibaca di HP, oleh model yang sudah ada di dalam aplikasi atau yang kamu unduh sendiri, dan tidak pernah dikirim ke mana pun. Satu salinan foto terakhir disimpan sementara di folder cache aplikasi, dan diganti saat kamu mengambil foto berikutnya.
- **Pencarian.** Kamusnya ada di dalam aplikasi, jadi kata yang kamu cari tidak dikirim ke internet. Enam pencarian terakhir disimpan di HP supaya mudah dibuka lagi.
- **Koleksi dan pengaturan.** Kata yang kamu simpan, waktu menyimpannya, pilihan bentuk huruf, dan pilihan pembaca foto disimpan di HP.
- **Teks atau gambar dari aplikasi lain** hanya diterima kalau kamu sendiri yang membagikannya ke PhiLook, lalu diperlakukan sama seperti di atas.

## Yang dikirim lewat internet

Saat kamu menekan tombol suara, **kata itu dan cara bacanya** dikirim lewat sambungan terenkripsi (HTTPS) untuk mengambil rekaman pengucapannya. Sumbernya dicoba berurutan sampai ada yang punya:

1. JapanesePod101 (`assets.languagepod101.com`, `www.japanesepod101.com`)
2. Jisho (`jisho.org`)
3. Suara buatan Microsoft Edge (`speech.platform.bing.com`), **hanya di APK dari GitHub**. Versi Google Play tidak memakainya.

Seperti saat membuka situs web biasa, layanan tersebut bisa melihat alamat IP-mu. PhiLook tidak menyertakan nama, akun, atau penanda perangkat. Cara mereka mengolah permintaan itu mengikuti kebijakan privasi masing-masing. Kalau rekamannya tidak ada atau HP sedang tanpa internet, dipakai suara bawaan HP, yang dijalankan oleh aplikasi text-to-speech di HP-mu.

Rekaman yang sudah diambil disimpan di cache HP (paling banyak sekitar 60 MB), jadi kata yang sama tidak perlu diminta lagi.

Di layar Tentang ada pembaca foto tambahan yang tidak ikut di dalam aplikasi. Kalau kamu menekan **Unduh**, berkasnya diambil lewat HTTPS dari Hugging Face (`huggingface.co`) atau GitHub (`raw.githubusercontent.com`). Yang dikirim hanya permintaan berkas itu, tanpa foto, kata, atau data lain tentangmu. Berkasnya disimpan di HP dan bisa dihapus dari layar yang sama.

Waktu PhiLook dibuka, paling sering sekali sehari, aplikasinya mengambil satu catatan kecil dari GitHub (`github.com`) untuk mengetahui apakah ada kamus baru. APK dari GitHub juga mengambil catatan versi aplikasi terbaru; versi Google Play tidak, karena diperbarui lewat Play Store. Kalau kamu menekan **Perbarui** atau **Unduh**, berkasnya diambil dari GitHub juga. Yang dikirim hanya permintaan berkas itu, tanpa kata, foto, versi yang kamu pakai, atau data lain tentangmu. Pengecekannya bisa dimatikan lewat **Cek otomatis** di layar Tentang.

Tautan di layar Tentang dibuka di browser, dan situs yang dibuka punya kebijakannya sendiri.

## Cadangan Android

Kalau pencadangan Android aktif di HP-mu, Koleksi, riwayat, dan pengaturan bisa ikut dicadangkan ke akun Google milikmu sendiri. Foto, rekaman suara, pembaca foto tambahan, dan kamus unduhan tidak ikut. Philia Space tidak bisa melihat cadangan itu, dan kamu bisa mematikannya di pengaturan HP.

## Menyimpan dan menghapus data

Philia Space tidak menerima atau menyimpan data apa pun dari aplikasi ini, jadi tidak ada yang dijual atau dibagikan. Semua data di HP terhapus kalau kamu menghapus aplikasinya, atau lewat **Pengaturan > Aplikasi > PhiLook > Penyimpanan > Hapus data**. Izin kamera bisa dicabut kapan saja, dan fitur lain tetap jalan.

## Anak-anak

PhiLook tidak ditujukan khusus untuk anak-anak dan tidak meminta data pribadi dari siapa pun.

## Perubahan dan kontak

Kalau kebijakan ini berubah, versi barunya dimuat di halaman ini, dan riwayat perubahannya terbuka di GitHub. Pertanyaan soal privasi bisa dikirim ke email developer di halaman PhiLook di Google Play, atau lewat [GitHub Issues](https://github.com/philiaspaceai/philook/issues). Jangan menulis data pribadi di sana, karena halamannya terbuka untuk umum.

---

## Privacy Policy (English summary)

PhiLook (`id.my.philiaspace.philook`), by Philia Space, has no accounts, ads, analytics, or servers of its own. Photos, text recognition, and dictionary searches are processed entirely on your device. The internet is used only when you tap the sound button, for an update check at most once a day (which you can turn off), and when you choose to download something. When you tap the sound button, that word and its reading are sent over HTTPS to JapanesePod101 or Jisho to fetch the pronunciation (the APK from GitHub can also use Microsoft Edge text-to-speech; the Google Play version does not); as with any web request, those services can see your IP address. Optional models are downloaded over HTTPS from Hugging Face or GitHub; the request contains no photos, words, or other data about you, and the models run on your device. The update check fetches a small file from GitHub to see whether a newer dictionary is available (the APK from GitHub also checks for a newer app version; the Google Play version does not). The request contains no data about you, and updates are downloaded only when you tap the button. Recent searches, saved words, and settings stay on your device, and may be included in your own Android backup if you have it enabled. Uninstalling the app or clearing its data deletes everything stored on the device. Contact: the developer email on Google Play, or GitHub Issues.
