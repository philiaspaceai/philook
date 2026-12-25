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

/** Baca semua foto di sebuah folder dan tulis hasilnya sebagai JSON. Pakai: Nilai <folder foto> <hasil.json> [utas] [bagian/jumlah] [opsi,opsi]. Opsi: tanpa-teliti, tanpa-kedua, tanpa-balon, presisi, kuno, manga, mentah (sertakan tiap kotak dan bacaannya). */
object Nilai {
    @JvmStatic fun main(a: Array<String>) {
        siapkanMesin(); val berkas = BerkasFolder(File(System.getProperty("philook.bahan") ?: "bahan/aset")); val mesin = Mesin(berkas, 1); val pembaca = Pembaca(mesin); val pembetul = Pembetul(berkas, mesin.huruf); val cerdas = Cerdas(berkas, mesin.huruf, pembetul); val balon = Balon(mesin, pembetul); val k = PembacaKata(Pemecah(Kamus(berkas)))
        val (b, n) = (a.getOrNull(3) ?: "0/1").split('/').map { it.toInt() }; val opsi = (a.getOrNull(4) ?: "").split(','); val manga = "manga" in opsi
        val pakai = Pilihan("tanpa-teliti" !in opsi, "tanpa-kedua" !in opsi, if ("tanpa-balon" in opsi) null else if ("presisi" in opsi) "balon-presisi" else "balon", "kuno" in opsi)
        val f = File(a[0]).listFiles()!!.filter { it.extension in setOf("jpg", "png") }.sorted().filterIndexed { i, _ -> i % n == b }; val o = java.util.concurrent.ConcurrentHashMap<String, Any>(); val kolam = Executors.newFixedThreadPool(a[2].toInt()); val beres = AtomicInteger()
        for (x in f) kolam.submit {
            try {
                val im = bacaGambar(x); val t = System.nanoTime(); val detik = { (System.nanoTime() - t) / 1e9 }; var pertama = 0.0
                val s = pembaca.foto(im, pakai = pakai) { _, _ -> if (pertama == 0.0) pertama = detik() }; val baca = detik(); val l = cerdas.rakit(s, manga); val rakit = detik() - baca
                val halaman = manga || balon.halamanManga(l); val l2 = if (halaman && pakai.balon != null) balon.perbaiki(im, l, pakai.balon!!, manga, HashMap()) else l; val ahli = detik() - baca - rakit; val kata = k.kata(l2)
                fun mentah(k: Kotak) = mapOf("q" to k.q.toList(), "arah" to k.arah, "teliti" to k.teliti) + listOf("u" to k.u, "b" to k.b).associate { (n, u) -> n to listOf(u.joinToString("") { mesin.huruf[it.atas] }, if (u.isEmpty()) 0.0 else Pembaca.yakin(u), u.map { h -> listOf(h.x, h.k.map { listOf(mesin.huruf[it.key], it.value) }) }) }
                fun bagian(g: Bagian) = mapOf("t" to g.teks, "kecil" to g.kecil, "ahli" to g.ahli, "tegak" to g.tegak, "x" to g.kotak.maxOf { it.rupa.b[0] }, "y" to g.kotak.minOf { it.rupa.a[1] }, "ragu" to g.letak.joinToString("") { if (it.ragu) "1" else "0" }, "batas" to g.batas, "kotak" to g.letak.fold(ArrayList<Pair<Kotak, Int>>()) { l, v -> if (l.lastOrNull()?.first === v.k) l[l.size - 1] = v.k to l.last().second + 1 else l.add(v.k to 1); l }.map { it.second })
                o[x.name] = mapOf("bagian" to l2.map(::bagian), "tanpa" to l.map { it.teks }, "ahli" to l.zip(l2).filter { it.second.ahli }.map { (x, y) -> listOf(x.teks, y.teks, x.letak.map { it.yakin }, y.letak.map { it.yakin }, x.letak.map { if (it.ragu) 1 else 0 }, x.batas.size, x.tegak) }, "manga" to halaman, "kata" to kata.filter { !it.kecil }.map { it.teks + "=" + it.temuan.h.kata + if (it.ragu) "?" else "" }, "dtk" to detik(), "pertama" to pertama, "baca" to baca, "rakit" to rakit, "balon" to ahli) + if ("mentah" !in opsi) emptyMap() else mapOf("S" to s.s.map(::mentah), "M" to s.m.map(::mentah))
            } catch (e: Throwable) { e.printStackTrace() }
            if (beres.incrementAndGet() % 10 == 0) System.err.println("${beres.get()}/${f.size}")
        }
        kolam.shutdown(); kolam.awaitTermination(1, java.util.concurrent.TimeUnit.HOURS); File(a[1]).writeText(json(o.toSortedMap())); println("baca ${mesin.hitungBaca} teliti ${mesin.hitungTeliti}")
    }
}
