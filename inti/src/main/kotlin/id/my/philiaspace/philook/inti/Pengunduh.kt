package id.my.philiaspace.philook.inti

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request

/** Kegagalan yang boleh ditunjukkan ke pengguna; [pesan] sudah ditulis untuk mereka. */
class Gagal(val pesan: String) : IOException(pesan)

/**
 * Mengambil berkas besar lewat internet. Unduhan yang terputus dilanjutkan dari bagian yang sudah ada, dan berkasnya baru
 * dianggap jadi setelah sidik jari SHA-256-nya cocok.
 */
class Pengunduh(private val klien: OkHttpClient = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()) {
    /** Bagian yang sudah masuk disimpan di sebelah berkas jadinya. */
    fun sebagian(ke: File) = File(ke.parentFile, "${ke.nameWithoutExtension}.sebagian")

    /**
     * Unduh ke [ke] sampai selesai; [alamat] dicoba berurutan, [tambahan] = ruang lain yang masih dibutuhkan setelah unduhannya selesai.
     * Mengembalikan false kalau dibatalkan; kegagalan lain dilempar sebagai [Gagal].
     */
    fun unduh(ke: File, ukuran: Long, sidik: String, alamat: List<String>, tambahan: Long = 0, batal: () -> Boolean = { false }, lapor: (Double) -> Unit = {}): Boolean {
        val s = sebagian(ke); ke.parentFile.mkdirs()
        if (ke.parentFile.usableSpace < ukuran - s.length() + tambahan + CADANGAN) throw Gagal("Ruang di HP kurang. Butuh sekitar ${(ukuran + tambahan + CADANGAN) / 1_000_000} MB kosong.")
        var rusak = false
        for (u in alamat) repeat(2) {
            try {
                if (!ambil(s, ukuran, u, batal, lapor)) return false
                if (sidik(s) == sidik) { ke.delete(); if (s.renameTo(ke)) return true } else { rusak = true; s.delete() }
            } catch (e: IOException) { if (batal()) return false }
        }
        throw Gagal(if (rusak) "Berkas yang diterima tidak utuh. Coba lagi nanti." else "Unduhannya terputus. Cek internetnya, lalu coba lagi. Bagian yang sudah masuk tidak hilang.")
    }

    private fun ambil(f: File, ukuran: Long, alamat: String, batal: () -> Boolean, lapor: (Double) -> Unit): Boolean {
        if (f.length() > ukuran) f.delete(); var n = f.length(); if (n == ukuran) return true
        val c = klien.newCall(minta(alamat).apply { if (n > 0) header("Range", "bytes=$n-") }.build())
        c.execute().use { x ->
            if (!x.isSuccessful) throw IOException("HTTP ${x.code}")
            if (x.code != 206) n = 0 // servernya mengirim dari awal lagi
            RandomAccessFile(f, "rw").use { o ->
                o.setLength(n); o.seek(n); val s = x.body.byteStream(); val t = ByteArray(1 shl 16); var akhir = 0L
                while (true) {
                    if (batal()) { c.cancel(); return false }
                    val k = s.read(t); if (k < 0) break; if (n + k > ukuran) throw IOException("kepanjangan"); o.write(t, 0, k); n += k
                    val w = System.nanoTime(); if (w - akhir > 200_000_000) { akhir = w; lapor(n.toDouble() / ukuran) }
                }
                o.fd.sync()
            }
        }
        if (n != ukuran) throw IOException("belum lengkap"); lapor(1.0); return true
    }

    /** Isi sebuah catatan kecil, atau null kalau servernya bilang tidak ada. Gangguan lain dilempar sebagai IOException. */
    fun teks(alamat: String): String? = klien.newCall(minta(alamat).header("Cache-Control", "no-cache").build()).execute().use { x ->
        if (x.code == 404) return null; if (!x.isSuccessful) throw IOException("HTTP ${x.code}")
        val s = x.body.source(); s.request(BATAS_TEKS + 1); if (s.buffer.size > BATAS_TEKS) throw IOException("kepanjangan"); s.buffer.readUtf8()
    }

    private fun minta(alamat: String) = Request.Builder().url(alamat).header("User-Agent", "PhiLook")
    private fun sidik(f: File): String { val m = MessageDigest.getInstance("SHA-256"); f.inputStream().use { s -> val t = ByteArray(1 shl 16); while (true) { val k = s.read(t); if (k < 0) break; m.update(t, 0, k) } }; return m.digest().joinToString("") { "%02x".format(it) } }

    private companion object { const val CADANGAN = 30_000_000L; const val BATAS_TEKS = 16_384L }
}
