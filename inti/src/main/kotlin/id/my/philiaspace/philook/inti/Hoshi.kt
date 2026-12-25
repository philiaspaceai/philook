package id.my.philiaspace.philook.inti

/** Mesin kamus hoshidicts lewat JNI. Semua teks dikirim sebagai UTF-8. Lihat mesin/jembatan.cpp. */
object Hoshi {
    /** Isi dengan cara memuat pustaka kalau System.loadLibrary tidak cocok (dipakai uji di komputer). */
    @Volatile var pemuat: () -> Unit = { System.loadLibrary("philook") }
    private val siap by lazy { pemuat() }
    fun muat() = siap

    external fun daftar(path: ByteArray, fd: Int, mulai: Long, ukuran: Long)
    external fun buka(folder: ByteArray): Long
    external fun tutup(sesi: Long)
    external fun cari(sesi: Long, teks: ByteArray, maks: Int, pindai: Int): ByteArray
    external fun semua(sesi: Long, teks: ByteArray, pindai: Int): ByteArray
    external fun tepat(sesi: Long, teks: ByteArray): ByteArray
}
