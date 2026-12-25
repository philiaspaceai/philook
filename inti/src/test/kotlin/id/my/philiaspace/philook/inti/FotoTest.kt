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

    @Test fun dibatalkan() { var n = 0; val s = Pembaca(Bahan.mesin).foto(warung, batal = { n++ > 6 }); assertTrue(s.m.isEmpty()) }

    @Test fun selaras() {
        assertEquals("用意のできた", Balon.polos("用意の「できた」。")); assertEquals(1, Balon.beda("できばた", "できた")); assertEquals(3, Balon.beda("", "abc"))
        assertEquals(listOf(true, true, true), Balon.selaras("できばた", "できた").toList()); assertEquals(listOf(true, false, true), Balon.selaras("永大で", "永太で").toList()); assertEquals(listOf(false, false), Balon.selaras("", "あい").toList())
    }
}
