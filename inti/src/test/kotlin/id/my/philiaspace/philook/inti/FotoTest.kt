package id.my.philiaspace.philook.inti

import java.io.File
import javax.imageio.ImageIO
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Membaca foto contoh dengan model sungguhan. */
class FotoTest {
    private fun citra(f: File): Citra { val g = ImageIO.read(f); val c = Citra(g.width, g.height); for (y in 0 until g.height) for (x in 0 until g.width) { val p = g.getRGB(x, y); val i = (y * g.width + x) * 3; c.d[i] = (p shr 16).toByte(); c.d[i + 1] = (p shr 8).toByte(); c.d[i + 2] = p.toByte() }; return c }
    private val warung by lazy { citra(File(System.getProperty("philook.bahan"), "../../tampilan/contoh/warung.jpg")) }
    private val menu = listOf("焼き鳥", "枝豆", "唐揚げ", "餃子", "冷奴", "味噌汁", "漬物", "熱燗")
    private fun teks(l: List<Bagian>) = Bahan.pembacaKata.kata(l).filter { !it.kecil }.map { it.teks }

    @Test fun menu() {
        var kabar = 0; val s = Pembaca(Bahan.mesin).foto(warung) { _, m -> kabar++; assertTrue(m in 0.0..1.0) }; assertTrue(kabar > 1); val l = Bahan.cerdas.rakit(s); val t = teks(l); for (m in menu) assertTrue("$m tidak terbaca: $t", m in t)
        assertFalse("papan menu bukan manga", Bahan.cerdas.halamanManga(l)); val u = teks(Bahan.cerdas.rakit(s, true)); assertTrue("dipaksa sebagai manga: $u", menu.count { it in u } >= 7)
        // Yang sudah terbaca yakin tidak dibaca lagi waktu lensanya diam di situ.
        val n = Bahan.mesin.hitungBaca; Pembaca(Bahan.mesin).bagian(warung, 0, 0, warung.w, warung.h, sudah = s.s); assertTrue("${Bahan.mesin.hitungBaca - n} dari ${s.s.size}", Bahan.mesin.hitungBaca - n < s.s.size / 2)
    }

    /** Gambar dan jawabannya dari program asli Phigan (tests/images di repo phigan). Hitungan yang meleset sedikit saja di Phigan.kt ketahuan di sini. */
    @Test fun samaDenganAslinya() {
        for (l in javaClass.getResource("/phigan/jawaban.tsv")!!.readText().trim().lines()) {
            val (nama, harap, yakin) = l.split('\t'); val h = Bahan.mesin.baca(citra(File(javaClass.getResource("/phigan/$nama")!!.toURI()))); val u = h.flatMap { it.u }
            assertEquals(nama, harap, u.joinToString("") { Bahan.mesin.huruf[it.atas] }); assertEquals(nama, yakin.toDouble(), Pembaca.yakin(u), .002)
        }
    }

    /** Halaman manga memakai pencari khusus, lalu tiap balon dibaca utuh. Balon yang sama tidak dibaca dua kali. */
    @Test fun balonManga() {
        val im = citra(File(javaClass.getResource("/phigan/bubble.png")!!.toURI())); val p = Pembaca(Bahan.mesin); val simpan = HashMap<String, Bagian?>(); val (b, l) = p.manga(im, p.foto(im), Bahan.cerdas, simpan = simpan)
        assertEquals("今日はいい天気ですね!", l.filter { !it.kecil }.joinToString("") { it.teks }); assertTrue(Bahan.cerdas.halamanManga(l)); assertTrue(simpan.isNotEmpty()); val n = simpan.size; p.manga(im, b, Bahan.cerdas, simpan = simpan); assertEquals(n, simpan.size)
        // Katanya masih bisa disentuh: tiap huruf punya letak di dalam gambarnya.
        for (g in l) { assertEquals(g.teks.length, g.letak.size); assertTrue(g.kotak.all { it.rupa.a[0] >= -2 && it.rupa.b[0] <= im.w + 2 }) }
        assertEquals(1, Pembaca.beda("できばた", "できた")); assertEquals(3, Pembaca.beda("", "abc"))
    }

    /** Gambar besar dicari per potongan supaya hemat memori. Tulisan yang melintasi batas potongannya tidak boleh terbelah. */
    @Test fun pencariPerPotongan() {
        val besar = warung.ubah(warung.w * 1600 / maxOf(warung.w, warung.h), warung.h * 1600 / maxOf(warung.w, warung.h), Citra.Cara.KUBIK); val kecil = Bahan.mesin.letak(besar, 992); val l = Bahan.mesin.letak(besar, 1600)
        assertTrue("${l.size} ${kecil.size}", l.size >= kecil.size); val hilang = kecil.filter { k -> l.none { Geometri.iou(it.q, k.q) > .6 } }; assertTrue("${hilang.size} dari ${kecil.size} berubah", hilang.size <= kecil.size / 6)
    }

    /** Baca ulang sepotong foto hanya boleh menambah yang terlewat atau memperjelas yang kurang yakin. */
    @Test fun bacaUlang() {
        fun kotak(t: String, x: Int, lebar: Int, yakin: Double = .99): Kotak {
            fun u(p: Double) = t.mapIndexed { i, h -> Huruf(linkedMapOf(Bahan.mesin.huruf.nomor(h.toString()) to p.toFloat()), (i + .5) / t.length) }
            return Kotak(floatArrayOf(x.toFloat(), 0f, (x + lebar).toFloat(), 0f, (x + lebar).toFloat(), 40f, x.toFloat(), 40f), u(yakin), 0)
        }
        fun hasil(lama: Kotak, vararg baru: Kotak) = Bahan.cerdas.sisipkan(Bacaan(listOf(lama)), Bacaan(baru.toList())).s.map { k -> k.u.joinToString("") { Bahan.mesin.huruf[it.atas] } }
        val harga = kotak("四八〇円", 0, 160); val ragu = kotak("四八〇円", 0, 160, .35)
        assertEquals("belahan di tepi potongan", listOf("四八〇円"), hasil(harga, kotak("四", 0, 40))); assertEquals("huruf yang terbaca dobel", listOf("四八〇円"), hasil(harga, kotak("四八八〇円", 0, 160)))
        assertEquals("tulisan yang terlewat", listOf("四八〇円", "枝豆"), hasil(harga, kotak("枝豆", 300, 80))); assertEquals("yang kurang yakin diperjelas", listOf("四五〇円"), hasil(ragu, kotak("四五〇円", 2, 158)))
        assertEquals("yang kurang yakin tidak diganti belahan", listOf("四八〇円"), hasil(ragu, kotak("四", 0, 40))); assertEquals("hurufnya tidak boleh berkurang", listOf("四八〇円"), hasil(ragu, kotak("四円", 0, 160)))
    }

    /** Kotak tegak di kolom selebar 100. [x]: letak tiap hurufnya kalau tidak rata. */
    private fun tegak(t: String, y: Int, tinggi: Int, yakin: Double = .99, belah: Boolean = false, x: List<Double>? = null): Kotak {
        fun u(t: String) = t.mapIndexed { i, h -> Huruf(linkedMapOf(Bahan.mesin.huruf.nomor(h.toString()) to yakin.toFloat()), x?.get(i) ?: ((i + .5) / t.length)) }
        return Kotak(floatArrayOf(0f, y.toFloat(), 100f, y.toFloat(), 100f, (y + tinggi).toFloat(), 0f, (y + tinggi).toFloat()), u(t), 1, belah)
    }
    private fun isi(b: Bacaan) = b.s.map { k -> k.u.joinToString("") { Bahan.mesin.huruf[it.atas] } }
    private fun kata(vararg k: Kotak) = Bahan.pembacaKata.kata(Bahan.cerdas.rakit(Bacaan(k.toList()))).joinToString(" ") { it.teks }

    /** Menggeser lensa membaca ulang potongan foto. Potongannya membelah tulisan, dan belahannya tidak boleh menggantikan yang utuh. */
    @Test fun geserLensa() {
        val judul = tegak("誰が駒鳥", 0, 400, .6); val awal = Bacaan(listOf(judul))
        assertEquals("belahan di tepi potongan", listOf("誰が駒鳥"), isi(Bahan.cerdas.sisipkan(awal, Bacaan(listOf(tegak("が駒鳥", 90, 310, belah = true))))))
        assertEquals("sama panjang, tetapi huruf depannya terpotong", listOf("誰が駒鳥"), isi(Bahan.cerdas.sisipkan(awal, Bacaan(listOf(tegak("が駒鳥の", 90, 310, belah = true))))))
        assertEquals("yang terlewat tetap ditambahkan walau di tepi", listOf("誰が駒鳥", "長篠"), isi(Bahan.cerdas.sisipkan(awal, Bacaan(listOf(tegak("長篠", 900, 200, belah = true))))))
        // Potongan sungguhan: hasil di tepinya bertanda belah, kecuali tepi itu memang tepi fotonya.
        val b = Pembaca(Bahan.mesin).bagian(warung, 0, 0, warung.w / 2, warung.h / 2); assertTrue(b.s.any { it.belah }); assertTrue(b.s.any { !it.belah }); assertFalse(Pembaca(Bahan.mesin).bagian(warung, 0, 0, warung.w, warung.h).s.any { it.belah })
    }

    /** 上 (jilid) dan 長篠 (nama pengarang) dipisah oleh celah, jadi bukan 上長 + 篠. Kata yang hurufnya memang renggang tidak ikut dipisah. */
    @Test fun celahAntarTulisan() {
        assertEquals("上 長篠 も き", kata(tegak("上", 0, 90), tegak("長篠もき", 150, 380))); assertEquals("上 長篠 も き", kata(tegak("上長篠もき", 0, 500, x = listOf(.1, .5, .62, .75, .87))))
        assertEquals("領収書", kata(tegak("領", 0, 90), tegak("収書", 150, 190))); assertEquals("長篠", kata(tegak("長篠", 0, 200)))
    }

    /** Kamus hanya boleh mengubah huruf yang kurang yakin, dan hanya kalau hasilnya kata. */
    @Test fun wasitKamus() {
        fun u(vararg h: Pair<String, Float>) = h.mapIndexed { i, (t, p) -> Huruf(linkedMapOf(Bahan.mesin.huruf.nomor(t.take(1)) to p).apply { if (t.length > 1) put(Bahan.mesin.huruf.nomor(t.substring(1)), 1 - p) }, (i + .5) / h.size) }
        fun baca(vararg h: Pair<String, Float>) = Bahan.cerdas.rakit(Bacaan(listOf(Kotak(floatArrayOf(0f, 0f, 40f * h.size, 0f, 40f * h.size, 40f, 0f, 40f), u(*h), 0))))[0]
        baca("喫" to .99f, "荼茶" to .55f, "店" to .99f).let { assertEquals("喫茶店", it.teks); assertEquals(listOf(false, true, false), it.letak.map { l -> l.ragu }) }
        assertEquals("yang yakin tidak disentuh", "喫荼店", baca("喫" to .99f, "荼茶" to .97f, "店" to .99f).teks)
    }

    @Test fun dibatalkan() { var n = 0; val utuh = Pembaca(Bahan.mesin).foto(warung).s.size; val s = Pembaca(Bahan.mesin).foto(warung, batal = { n++ > 12 }); assertTrue(s.s.size < utuh) }
}
