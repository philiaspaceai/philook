package id.kamusjepang.philook.meja

import id.kamusjepang.philook.inti.*
import java.awt.image.BufferedImage
import java.awt.image.DataBufferByte
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import javax.imageio.ImageIO

fun bacaGambar(f: File): Citra {
    val a = ImageIO.read(f); val b = if (a.type == BufferedImage.TYPE_3BYTE_BGR) a else BufferedImage(a.width, a.height, BufferedImage.TYPE_3BYTE_BGR).also { it.graphics.drawImage(a, 0, 0, null) }
    return Citra(a.width, a.height, (b.raster.dataBuffer as DataBufferByte).data)
}

fun siapkanMesin() { Hoshi.pemuat = { System.load(File(System.getProperty("philook.mesin") ?: "bahan/host/libphilook.so").absolutePath) } }

/** Baca semua foto di sebuah folder dan tulis hasilnya sebagai JSON. Pakai: Nilai <folder foto> <hasil.json> [utas] [bagian/jumlah] [opsi] */
object Nilai {
    @JvmStatic fun main(a: Array<String>) {
        siapkanMesin(); val berkas = BerkasFolder(File(System.getProperty("philook.bahan") ?: "bahan/aset")); val mesin = Mesin(berkas, 1); val pembaca = Pembaca(mesin); val kamus = Kamus(berkas)
        val k = PembacaKata(pembaca, Pembetul(berkas, mesin.huruf), Pemecah(kamus)); val (b, n) = (a.getOrNull(3) ?: "0/1").split('/').map { it.toInt() }
        val f = File(a[0]).listFiles()!!.filter { it.extension == "jpg" }.sorted().filterIndexed { i, _ -> i % n == b }; val o = java.util.concurrent.ConcurrentHashMap<String, Any>(); val kolam = Executors.newFixedThreadPool(a[2].toInt()); val beres = AtomicInteger()
        val cepatSaja = a.getOrNull(4) == "cepat"
        for (x in f) kolam.submit {
            try {
                val im = bacaGambar(x); val t = System.nanoTime(); var pertama = 0.0; var s2 = 0.0
                val s = pembaca.foto(im, teliti = !cepatSaja) { _, p -> val d = (System.nanoTime() - t) / 1e9; if (pertama == 0.0) pertama = d; if (p < .67) s2 = d }
                val w = (System.nanoTime() - t) / 1e9; val kata = k.kata(s); val t2 = (System.nanoTime() - t) / 1e9 - w
                o["cc/" + x.name] = mapOf("teks" to pembaca.rantai(s).plus(s.map { listOf(it) }).map { r -> k.let { _ -> teks(k, r) } }, "baris" to k.teks(s), "kata" to kata.filter { !it.kecil }.map { it.teks + "=" + it.temuan.h.kata }, "dtk" to w, "pertama" to pertama, "dua" to s2, "kata_dtk" to t2)
            } catch (e: Throwable) { e.printStackTrace() }
            if (beres.incrementAndGet() % 10 == 0) System.err.println("${beres.get()}/${f.size}")
        }
        kolam.shutdown(); kolam.awaitTermination(1, java.util.concurrent.TimeUnit.HOURS); File(a[1]).writeText(json(o.toSortedMap())); println("baca ${mesin.hitungBaca} teliti ${mesin.hitungTeliti}")
    }
    private fun teks(k: PembacaKata, r: List<Kotak>) = k.benahi(r)
}
