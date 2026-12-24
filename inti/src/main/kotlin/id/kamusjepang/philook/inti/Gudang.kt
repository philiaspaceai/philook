package id.kamusjepang.philook.inti

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Model tambahan yang tidak ikut di dalam aplikasi: diunduh kalau diminta, bisa dihapus kapan saja.
 * Isinya diperiksa dengan sidik jari SHA-256, jadi berkas yang rusak atau diganti orang tidak pernah dipakai.
 */
class Gudang(private val folder: File, private val daftar: List<Barang> = DAFTAR, private val klien: OkHttpClient = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()) {
    /** [alamat] dicoba berurutan. Alamatnya selalu menunjuk versi tertentu, bukan "yang terbaru". */
    class Barang(val id: String, val ukuran: Long, val sidik: String, val alamat: List<String>)
    /** [pesan] ditulis untuk pengguna. */
    class Gagal(val pesan: String) : IOException(pesan)

    private fun barang(id: String) = daftar.first { it.id == id }
    // Sidik jarinya ikut di nama berkas: kalau modelnya diperbarui, berkas lama otomatis tidak dianggap lagi.
    private fun berkas(b: Barang) = File(folder, "${b.id}-${b.sidik.take(12)}.onnx")
    private fun sebagian(b: Barang) = File(folder, "${b.id}-${b.sidik.take(12)}.sebagian")

    fun kenal(id: String) = daftar.any { it.id == id }
    fun ukuran(id: String) = barang(id).ukuran
    fun ada(id: String) = barang(id).let { berkas(it).length() == it.ukuran }
    /** Bagian yang sudah terunduh (0..1). Unduhan yang terputus dilanjutkan dari sini. */
    fun maju(id: String) = barang(id).let { if (ada(id)) 1.0 else sebagian(it).length().toDouble() / it.ukuran }
    fun buka(id: String): ByteBuffer? = if (!kenal(id) || !ada(id)) null else RandomAccessFile(berkas(barang(id)), "r").use { it.channel.map(FileChannel.MapMode.READ_ONLY, 0, it.length()).order(ByteOrder.LITTLE_ENDIAN) }
    fun hapus(id: String) { barang(id).let { berkas(it).delete(); sebagian(it).delete() } }

    /** Unduh sampai selesai. Mengembalikan false kalau dibatalkan; kegagalan lain dilempar sebagai [Gagal]. */
    fun unduh(id: String, batal: () -> Boolean = { false }, lapor: (Double) -> Unit = {}): Boolean {
        val b = barang(id); if (ada(id)) return true; folder.mkdirs(); folder.listFiles { f -> f.name.startsWith("$id-") && f != berkas(b) && f != sebagian(b) }?.forEach { it.delete() }
        if (folder.usableSpace < b.ukuran - sebagian(b).length() + CADANGAN) throw Gagal("Ruang di HP kurang. Butuh sekitar ${(b.ukuran + CADANGAN) / 1_000_000} MB kosong.")
        var rusak = false
        for (u in b.alamat) repeat(2) {
            try {
                if (!ambil(b, u, batal, lapor)) return false
                if (sidik(sebagian(b)) == b.sidik) { berkas(b).delete(); if (sebagian(b).renameTo(berkas(b))) return true } else { rusak = true; sebagian(b).delete() }
            } catch (e: IOException) { if (batal()) return false }
        }
        throw Gagal(if (rusak) "Berkas yang diterima tidak utuh. Coba lagi nanti." else "Unduhannya terputus. Cek internetnya, lalu coba lagi. Bagian yang sudah masuk tidak hilang.")
    }

    private fun ambil(b: Barang, alamat: String, batal: () -> Boolean, lapor: (Double) -> Unit): Boolean {
        val f = sebagian(b); if (f.length() > b.ukuran) f.delete(); var n = f.length(); if (n == b.ukuran) return true
        val r = Request.Builder().url(alamat).header("User-Agent", "PhiLook").apply { if (n > 0) header("Range", "bytes=$n-") }.build(); val c = klien.newCall(r)
        c.execute().use { x ->
            if (!x.isSuccessful) throw IOException("HTTP ${x.code}")
            if (x.code != 206) n = 0 // servernya mengirim dari awal lagi
            RandomAccessFile(f, "rw").use { o ->
                o.setLength(n); o.seek(n); val s = x.body.byteStream(); val t = ByteArray(1 shl 16); var akhir = 0L
                while (true) {
                    if (batal()) { c.cancel(); return false }
                    val k = s.read(t); if (k < 0) break; if (n + k > b.ukuran) throw IOException("kepanjangan"); o.write(t, 0, k); n += k
                    val w = System.nanoTime(); if (w - akhir > 200_000_000) { akhir = w; lapor(n.toDouble() / b.ukuran) }
                }
                o.fd.sync()
            }
        }
        if (n != b.ukuran) throw IOException("belum lengkap"); lapor(1.0); return true
    }

    private fun sidik(f: File): String { val m = MessageDigest.getInstance("SHA-256"); f.inputStream().use { s -> val t = ByteArray(1 shl 16); while (true) { val k = s.read(t); if (k < 0) break; m.update(t, 0, k) } }; return m.digest().joinToString("") { "%02x".format(it) } }

    companion object {
        private const val CADANGAN = 30_000_000L
        val DAFTAR = listOf(
            Barang("balon-presisi", 49_452_686, "89cd5b46c519749e9413de33ae666d7137e228228fc09f309154a8f8b2f47076", listOf(
                "https://huggingface.co/muscgab/manga-ocr-charspot/resolve/2727722459d7878ea17440ca8e47612179ba47cc/base/model_q8.onnx",
                "https://raw.githubusercontent.com/philiaspaceai/philook/main/unduhan/balon-presisi.onnx",
            )),
            Barang("kuno", 42_442_247, "fd75b2c435d053fab9f9e563393ee5b6654a41434b2358b50fb63498a2c85b79", listOf(
                "https://raw.githubusercontent.com/ndl-lab/ndlkotenocr-lite/ede4283845cdc0ba2bda8b7ebfc3dc80b33c92c8/src/model/parseq-ndl-32x384-tiny-10.onnx",
                "https://huggingface.co/nakamura196/ndlkotenocr-lite-onnx/resolve/2c73efa062991c557137a55153d393c21d78caea/2026-03/parseq-ndl-32x384-tiny-10.onnx",
            )),
        )
    }
}
