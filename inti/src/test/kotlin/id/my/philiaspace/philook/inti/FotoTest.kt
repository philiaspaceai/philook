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

    @Test fun semuaKeahlian() {
        val p = Pembaca(Bahan.mesin); var kabar = 0; val s = p.foto(warung) { _, m -> kabar++; assertTrue(m in 0.0..1.0) }; assertTrue(kabar > 1); val l = Bahan.cerdas.rakit(s); val t = teks(l); for (m in menu) assertTrue("$m tidak terbaca: $t", m in t)
        val b = Balon(Bahan.mesin, Bahan.pembetul); assertFalse("papan menu bukan manga", b.halamanManga(l))
        // Dipaksa sebagai manga pun, menunya tetap harus terbaca, dan hasil kedua diambil dari simpanan.
        val simpan = HashMap<String, Bagian?>(); val m = Bahan.cerdas.rakit(s, true); val x = b.perbaiki(warung, m, "balon", true, simpan); assertTrue(simpan.isNotEmpty()); val u = teks(x); assertTrue("$u", menu.count { it in u } >= 7); assertEquals(u, teks(b.perbaiki(warung, m, "balon", true, simpan)))
    }

    /** Semua kombinasi pilihan Kustom harus tetap menghasilkan bacaan yang masuk akal. */
    @Test fun keahlianDimatikan() {
        val p = Pembaca(Bahan.mesin)
        for (x in listOf(Pilihan(teliti = false, kedua = false, balon = null), Pilihan(teliti = false), Pilihan(kedua = false))) { val t = teks(Bahan.cerdas.rakit(p.foto(warung, pakai = x))); assertTrue("teliti=${x.teliti} kedua=${x.kedua}: $t", menu.count { it in t } >= 6) }
    }

    /** Baca ulang sepotong foto hanya boleh menambah yang terlewat atau memperjelas yang kurang yakin. */
    @Test fun bacaUlang() {
        fun kotak(t: String, x: Int, lebar: Int, yakin: Double = .99): Kotak {
            fun u(p: Double) = t.mapIndexed { i, h -> Huruf(linkedMapOf(Bahan.mesin.huruf.nomor(h.toString()) to p.toFloat()), (i + .5) / t.length) }
            return Kotak(floatArrayOf(x.toFloat(), 0f, (x + lebar).toFloat(), 0f, (x + lebar).toFloat(), 40f, x.toFloat(), 40f), u(yakin), 0, true, u(yakin))
        }
        fun hasil(lama: Kotak, vararg baru: Kotak) = Bahan.cerdas.sisipkan(Bacaan(listOf(lama)), Bacaan(baru.toList())).s.map { k -> k.u.joinToString("") { Bahan.mesin.huruf[it.atas] } }
        Bahan.mesin.panaskan(true); val harga = kotak("四八〇円", 0, 160); val ragu = kotak("四八〇円", 0, 160, .35)
        assertEquals("belahan di tepi potongan", listOf("四八〇円"), hasil(harga, kotak("四", 0, 40))); assertEquals("huruf yang terbaca dobel", listOf("四八〇円"), hasil(harga, kotak("四八八〇円", 0, 160)))
        assertEquals("tulisan yang terlewat", listOf("四八〇円", "枝豆"), hasil(harga, kotak("枝豆", 300, 80))); assertEquals("yang kurang yakin diperjelas", listOf("四五〇円"), hasil(ragu, kotak("四五〇円", 2, 158)))
        assertEquals("yang kurang yakin tidak diganti belahan", listOf("四八〇円"), hasil(ragu, kotak("四", 0, 40))); assertEquals("hurufnya tidak boleh berkurang", listOf("四八〇円"), hasil(ragu, kotak("四円", 0, 160)))
    }

    /** Kotak tegak di kolom selebar 100. [x]: letak tiap hurufnya kalau tidak rata. [b]: bacaan pembaca kedua. */
    private fun tegak(t: String, y: Int, tinggi: Int, yakin: Double = .99, b: String = t, belah: Boolean = false, x: List<Double>? = null): Kotak {
        fun u(t: String) = t.mapIndexed { i, h -> Huruf(linkedMapOf(Bahan.mesin.huruf.nomor(h.toString()) to yakin.toFloat()), x?.get(i) ?: ((i + .5) / t.length)) }
        return Kotak(floatArrayOf(0f, y.toFloat(), 100f, y.toFloat(), 100f, (y + tinggi).toFloat(), 0f, (y + tinggi).toFloat()), u(t), 1, true, u(b), belah = belah)
    }
    private fun isi(b: Bacaan) = b.s.map { k -> k.u.joinToString("") { Bahan.mesin.huruf[it.atas] } }
    private fun kata(vararg k: Kotak) = Bahan.pembacaKata.kata(Bahan.cerdas.rakit(Bacaan(k.toList()))).joinToString(" ") { it.teks }

    /** Menggeser lensa membaca ulang potongan foto. Potongannya membelah tulisan, dan belahannya tidak boleh menggantikan yang utuh. */
    @Test fun geserLensa() {
        Bahan.mesin.panaskan(true); val judul = tegak("誰が駒鳥", 0, 400, .6); val awal = Bacaan(listOf(judul))
        assertEquals("belahan di tepi potongan", listOf("誰が駒鳥"), isi(Bahan.cerdas.sisipkan(awal, Bacaan(listOf(tegak("が駒鳥", 90, 310, belah = true))))))
        assertEquals("sama panjang, tetapi huruf depannya terpotong", listOf("誰が駒鳥"), isi(Bahan.cerdas.sisipkan(awal, Bacaan(listOf(tegak("が駒鳥の", 90, 310, belah = true))))))
        assertEquals("yang terlewat tetap ditambahkan walau di tepi", listOf("誰が駒鳥", "長篠"), isi(Bahan.cerdas.sisipkan(awal, Bacaan(listOf(tegak("長篠", 900, 200, belah = true))))))
        // Potongan sungguhan: hasil di tepinya bertanda belah, kecuali tepi itu memang tepi fotonya.
        val b = Pembaca(Bahan.mesin).bagian(warung, 0, 0, warung.w / 2, warung.h / 2); assertTrue(b.s.any { it.belah }); assertTrue(b.s.any { !it.belah }); assertFalse(Pembaca(Bahan.mesin).bagian(warung, 0, 0, warung.w, warung.h).s.any { it.belah })
    }

    /** 上 (jilid) dan 長篠 (nama pengarang) dipisah oleh celah, jadi bukan 上長 + 篠. Kata yang hurufnya memang renggang tidak ikut dipisah. */
    @Test fun celahAntarTulisan() {
        Bahan.mesin.panaskan(true); assertEquals("上 長篠 も き", kata(tegak("上", 0, 90), tegak("長篠もき", 150, 380))); assertEquals("上 長篠 も き", kata(tegak("上長篠もき", 0, 500, x = listOf(.1, .5, .62, .75, .87))))
        assertEquals("領収書", kata(tegak("領", 0, 90), tegak("収書", 150, 190))); assertEquals("長篠", kata(tegak("長篠", 0, 200)))
    }

    /** Dua pembaca hanya berbeda dakuten. Pembaca kedua lebih dipercaya, tetapi が dari pembaca pertama tetap tersisa sebagai calon untuk wasit kamus. */
    @Test fun dakuten() {
        Bahan.mesin.panaskan(true); fun ga(a: String, b: String) = Bahan.cerdas.padu(tegak(a, 0, 300, .9, b)).last().let { h -> h.k.getValue(Bahan.mesin.huruf.nomor("が")) / h.puncak }
        assertEquals(1f, ga("住民か", "住民が")); assertTrue(ga("住民が", "住民か") > .2f)
        assertEquals('か', Kana.bertitik('が')); assertEquals(null, Kana.bertitik('か')); assertEquals(null, Kana.bertitik('ぱ'))
    }

    @Test fun dibatalkan() { var n = 0; val s = Pembaca(Bahan.mesin).foto(warung, batal = { n++ > 6 }); assertTrue(s.m.isEmpty()) }

    @Test fun selaras() {
        assertEquals("用意のできた", Balon.polos("用意の「できた」。")); assertEquals(1, Balon.beda("できばた", "できた")); assertEquals(3, Balon.beda("", "abc"))
        assertEquals(listOf(true, true, true), Balon.selaras("できばた", "できた").toList()); assertEquals(listOf(true, false, true), Balon.selaras("永大で", "永太で").toList()); assertEquals(listOf(false, false), Balon.selaras("", "あい").toList())
    }
}
