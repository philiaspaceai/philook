package id.kamusjepang.philook.inti

import java.io.File

/** Bahan bersama untuk uji: kamus dan mesin yang asli, bukan tiruan. */
object Bahan {
    val berkas: Berkas by lazy {
        Hoshi.pemuat = { System.load(File(System.getProperty("philook.mesin")).absolutePath) }
        BerkasFolder(File(System.getProperty("philook.bahan")))
    }
    val kamus by lazy { Kamus(berkas) }
}
