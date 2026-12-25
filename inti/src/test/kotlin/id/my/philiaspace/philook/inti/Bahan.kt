package id.my.philiaspace.philook.inti

import java.io.File

/** Bahan bersama untuk uji: kamus dan mesin yang asli, bukan tiruan. */
object Bahan {
    val berkas: Berkas by lazy {
        Hoshi.pemuat = { System.load(File(System.getProperty("philook.mesin")).absolutePath) }
        BerkasFolder(File(System.getProperty("philook.bahan")))
    }
    val kamus by lazy { Kamus(berkas) }
    val mesin by lazy { Mesin(berkas) }
    val pembetul by lazy { Pembetul(berkas, mesin.huruf) }
    val cerdas by lazy { Cerdas(berkas, mesin.huruf, pembetul) }
    val pembacaKata by lazy { PembacaKata(Pemecah(kamus)) }
    /** Satu huruf yang terbaca dengan yakin, untuk membuat hasil baca tiruan. */
    fun huruf(c: Char, x: Double) = Huruf(linkedMapOf(mesin.huruf.nomor(c.toString()) to .99f), x)
}
