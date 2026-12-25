package id.my.philiaspace.philook.inti

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SambungTest {
    private fun mendatar(t: String, x: Float, y: Float, h: Float = 40f) = kotak(t, floatArrayOf(x, y, x + t.length * h, y, x + t.length * h, y + h, x, y + h), 0)
    private fun tegak(t: String, x: Float, y: Float, w: Float = 40f) = kotak(t, floatArrayOf(x, y, x + w, y, x + w, y + t.length * w, x, y + t.length * w), 1)
    private fun kotak(t: String, q: FloatArray, arah: Int) = t.mapIndexed { i, c -> Bahan.huruf(c, (i + .5) / t.length) }.let { Kotak(q, it, arah, false, it) }
    private fun baca(vararg k: Kotak) = Bahan.pembacaKata.kata(Bahan.cerdas.rakit(Bacaan(k.toList())))

    @Test fun kataTerpotongGantiBaris() {
        val a = baca(mendatar("駅前の喫茶店で会", 100f, 100f), mendatar("おう", 100f, 150f)); val x = a.first { it.teks == "会おう" }; assertEquals("会う", x.temuan.h.kata); assertEquals(2, x.q.size)
        assertTrue(baca(mendatar("手伝ってく", 100f, 100f), mendatar("れない", 100f, 155f)).any { it.teks == "手伝ってくれない" })
        // Tulisan tegak: baris berikutnya ada di kiri.
        assertTrue(baca(tegak("駅前の喫茶店で会", 300f, 100f), tegak("おう", 240f, 100f)).any { it.teks == "会おう" })
    }

    @Test fun kataJanggalTidakDibuat() {
        assertTrue(baca(mendatar("これは昨日のま", 100f, 100f), mendatar("なおさら", 100f, 150f)).none { it.teks == "まなお" })
        assertTrue(baca(mendatar("このお店のサ", 100f, 100f), mendatar("ポート", 100f, 150f)).any { it.teks == "サポート" })
    }

    @Test fun daftarTidakDisambung() {
        val t = baca(mendatar("焼き鳥", 100f, 100f), mendatar("枝豆", 100f, 150f), mendatar("冷奴", 500f, 150f)).map { it.teks }; assertEquals(setOf("焼き鳥", "枝豆", "冷奴"), t.toSet())
        assertTrue(baca(mendatar("駅前の喫茶店で会", 100f, 100f), mendatar("おう", 700f, 150f)).none { it.teks == "会おう" }) // tidak sejajar
        assertTrue(baca(mendatar("駅前の喫茶店で会", 100f, 100f), mendatar("おう", 100f, 400f)).none { it.teks == "会おう" }) // terlalu jauh
    }

    /** Dua kolom bersebelahan sering terbaca sebagai satu baris panjang. Katanya tidak boleh menyeberangi celahnya. */
    @Test fun duaKolom() {
        val a = baca(mendatar("今日は会", 100f, 100f), mendatar("社長の話", 420f, 100f), mendatar("明日も会", 100f, 150f), mendatar("員が来る", 420f, 150f)).map { it.teks }
        assertTrue("$a", "会社" !in a && "会員" !in a); assertTrue("$a", "社長" in a && "今日" in a && "明日" in a)
    }
}
