package id.my.philiaspace.philook.inti

import org.junit.Assert.*
import org.junit.Test

class KanjiTest {
    private val k = Bahan.kamus
    @Suppress("UNCHECKED_CAST") private fun daftar(x: Any?) = x as List<Map<String, Any?>>

    @Test fun artiDanBacaan() {
        assertTrue(k.kanji.jumlah > 10_000)
        for ((c, arti) in listOf("右" to "kanan", "権" to "hak", "春" to "musim semi", "食" to "makan", "沼" to "rawa", "猫" to "kucing")) assertTrue(c, arti in (k.kanji.ringkas(c)!!["a"] as String).split("; "))
        val s = k.kanji.ringkas("食")!!; assertEquals(9, s["g"]); assertEquals(2, s["s"]); assertTrue("た.べる" in s["kun"] as String && "ショク" in s["on"] as String)
        for (c in listOf("あ", "A", "", "\uffff", "食べる")) assertNull(c, k.kanji.ringkas(c))
    }

    @Test fun kanjiPenyusunKata() {
        assertEquals(listOf("引", "越"), k.kanji.dalam("引っ越し").map { it["k"] }); assertEquals(listOf("人"), k.kanji.dalam("人々").map { it["k"] }.filter { it != "々" }); assertTrue(k.kanji.dalam("ひらがな").isEmpty())
        assertEquals(listOf("沼", "地"), daftar(k.lengkap(k.tepat("沼地")!!)["kanji"]).map { it["k"] }); assertEquals(4, daftar(k.lengkap(k.nama.tulisan("大谷翔平").first())["kanji"]).size)
    }

    /** Kata contohnya harus benar-benar ada di kamus dan memuat kanjinya. */
    @Test fun kataYangMemakai() {
        for (c in listOf("食", "沼", "春", "込")) { val l = daftar(k.kanji.lengkap(c, k)!!["kata"]); assertTrue("$c ${l.size}", l.size >= 10 && l.all { c in it["k"] as String && it["nm"] == null }) }
        assertEquals("食べる", daftar(k.kanji.lengkap("食", k)!!["kata"]).first()["k"])
    }

    @Test fun cariSatuKanji() { assertNotNull(k.cari("沼")["kanji"]); assertNull(k.cari("沼地")["kanji"]); assertNull(k.cari("は")["kanji"]) }
}
