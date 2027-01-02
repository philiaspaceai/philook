package id.my.philiaspace.philook.meja

import id.my.philiaspace.philook.inti.*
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

/**
 * Baca semua foto di sebuah folder dan tulis hasilnya sebagai JSON. Pakai: Nilai <folder foto> <hasil.json> [utas] [bagian/jumlah] [opsi,opsi].
 * Opsi: kuno, manga, potong (fotonya sudah berupa satu potongan tulisan, tidak perlu dicari letaknya), mentah (sertakan tiap kotak dan hurufnya).
 */
object Nilai {
    @JvmStatic fun main(a: Array<String>) {
        siapkanMesin(); val berkas = BerkasFolder(File(System.getProperty("philook.bahan") ?: "bahan/aset")); val utasModel = (System.getProperty("philook.utas") ?: "1").toInt(); val mesin = Mesin(berkas, utasModel); val pembaca = Pembaca(mesin); val cerdas = Cerdas(berkas, mesin.huruf, Pembetul(berkas, mesin.huruf)); val k = PembacaKata(Pemecah(Kamus(berkas)))
        val (b, n) = (a.getOrNull(3) ?: "0/1").split('/').map { it.toInt() }; val opsi = (a.getOrNull(4) ?: "").split(','); val manga = "manga" in opsi; val pakai = Pilihan("kuno" in opsi)
        val f = File(a[0]).listFiles()!!.filter { it.extension in setOf("jpg", "png") }.sorted().filterIndexed { i, _ -> i % n == b }; val o = java.util.concurrent.ConcurrentHashMap<String, Any>(); val kolam = Executors.newFixedThreadPool(a[2].toInt()); val beres = AtomicInteger()
        for (x in f) kolam.submit {
            try {
                val im = bacaGambar(x); val t = System.nanoTime(); val detik = { (System.nanoTime() - t) / 1e9 }; var pertama = 0.0
                fun huruf(u: List<Huruf>) = u.joinToString("") { mesin.huruf[it.atas] }
                o[x.name] = if ("potong" in opsi) mesin.baca(im).let { l -> mapOf("teks" to l.joinToString("") { huruf(it.u) }, "dtk" to detik()) } else {
                    val s = pembaca.foto(im, pakai = pakai) { _, _ -> if (pertama == 0.0) pertama = detik() }; val baca = detik(); val awal = cerdas.rakit(s, manga); val komik = manga || cerdas.halamanManga(awal); val l = if (komik) pembaca.manga(im, s, cerdas, pakai).second else awal; val kata = k.kata(l)
                    fun bagian(g: Bagian) = mapOf("t" to g.teks, "kecil" to g.kecil, "tegak" to g.tegak, "x" to g.kotak.maxOf { it.rupa.b[0] }, "y" to g.kotak.minOf { it.rupa.a[1] }, "ragu" to g.letak.joinToString("") { if (it.ragu) "1" else "0" }, "batas" to g.batas)
                    mapOf("bagian" to l.map(::bagian), "manga" to komik, "kata" to kata.filter { !it.kecil }.map { it.teks + "=" + it.temuan.h.kata + if (it.ragu) "?" else "" }, "dtk" to detik(), "pertama" to pertama, "baca" to baca) +
                        if ("mentah" in opsi) mapOf("S" to s.s.map { q -> mapOf("q" to q.q.toList(), "arah" to q.arah, "t" to huruf(q.u), "y" to q.u.map { it.puncak }, "x" to q.u.map { it.x }) }) else emptyMap()
                }
            } catch (e: Throwable) { e.printStackTrace() }
            if (beres.incrementAndGet() % 10 == 0) System.err.println("${beres.get()}/${f.size}")
        }
        kolam.shutdown(); kolam.awaitTermination(3, java.util.concurrent.TimeUnit.HOURS); File(a[1]).writeText(json(o.toSortedMap())); println("baca ${mesin.hitungBaca} potongan")
    }
}
