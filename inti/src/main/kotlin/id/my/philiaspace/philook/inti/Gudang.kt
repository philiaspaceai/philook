package id.my.philiaspace.philook.inti

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/**
 * Model tambahan yang tidak ikut di dalam aplikasi: diunduh kalau diminta, bisa dihapus kapan saja.
 * Isinya diperiksa dengan sidik jari SHA-256, jadi berkas yang rusak atau diganti orang tidak pernah dipakai.
 */
class Gudang(private val folder: File, private val daftar: List<Barang> = DAFTAR, private val pengunduh: Pengunduh = Pengunduh()) {
    /** [alamat] dicoba berurutan. Alamatnya selalu menunjuk versi tertentu, bukan "yang terbaru". */
    class Barang(val id: String, val ukuran: Long, val sidik: String, val alamat: List<String>)

    private fun barang(id: String) = daftar.first { it.id == id }
    // Sidik jarinya ikut di nama berkas: kalau modelnya diperbarui, berkas lama otomatis tidak dianggap lagi.
    private fun berkas(b: Barang) = File(folder, "${b.id}-${b.sidik.take(12)}.onnx")
    private fun sebagian(b: Barang) = pengunduh.sebagian(berkas(b))

    fun kenal(id: String) = daftar.any { it.id == id }
    fun ukuran(id: String) = barang(id).ukuran
    fun ada(id: String) = barang(id).let { berkas(it).length() == it.ukuran }
    /** Bagian yang sudah terunduh (0..1). Unduhan yang terputus dilanjutkan dari sini. */
    fun maju(id: String) = barang(id).let { if (ada(id)) 1.0 else sebagian(it).length().toDouble() / it.ukuran }
    fun buka(id: String): ByteBuffer? = if (!kenal(id) || !ada(id)) null else RandomAccessFile(berkas(barang(id)), "r").use { it.channel.map(FileChannel.MapMode.READ_ONLY, 0, it.length()).order(ByteOrder.LITTLE_ENDIAN) }
    fun hapus(id: String) { barang(id).let { berkas(it).delete(); sebagian(it).delete() } }

    /** Unduh sampai selesai. Mengembalikan false kalau dibatalkan; kegagalan lain dilempar sebagai [Gagal]. */
    fun unduh(id: String, batal: () -> Boolean = { false }, lapor: (Double) -> Unit = {}): Boolean {
        val b = barang(id); if (ada(id)) return true
        folder.listFiles { f -> f.name.startsWith("$id-") && f != berkas(b) && f != sebagian(b) }?.forEach { it.delete() }
        return pengunduh.unduh(berkas(b), b.ukuran, b.sidik, b.alamat, batal = batal, lapor = lapor)
    }

    companion object {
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
