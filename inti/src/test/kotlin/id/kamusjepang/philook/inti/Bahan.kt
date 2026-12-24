package id.kamusjepang.philook.inti

import java.io.File

/** Bahan bersama untuk uji: kamus dan mesin yang asli, bukan tiruan. */
object Bahan {
    val berkas: Berkas by lazy {
        Hoshi.pemuat = { System.load(File(System.getProperty("philook.mesin")).absolutePath) }
        BerkasFolder(File(System.getProperty("philook.bahan")))
    }
    val kamus by lazy { Kamus(berkas) }
    private val mesin by lazy { Mesin(berkas) }
    val pembacaKata by lazy { PembacaKata(Pembaca(mesin), Pembetul(berkas, mesin.huruf), Pemecah(kamus)) }
    /** Satu huruf yang terbaca dengan yakin, untuk membuat hasil baca tiruan. */
    fun huruf(c: Char, x: Double) = Huruf(linkedMapOf(mesin.huruf.indexOf(c.toString()).also { require(it >= 0) { "$c tidak dikenal" } } to .99f), x)
}
