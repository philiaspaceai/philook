package id.my.philiaspace.philook.inti

import org.junit.Assert.*
import org.junit.Test

class MajemukTest {
    private val k = Bahan.kamus
    private fun pecah(t: String) = Pemecah(k).pecah(t).filter { it.temuan != null }
    private fun kata(t: String) = pecah(t).joinToString(" ") { it.teks + "=" + it.temuan!!.h.kata }

    @Test fun utuh() {
        for ((t, harap) in listOf("使いきれる" to "使いきる", "使い切れない" to "使い切る", "乗り切れる" to "乗り切る", "言い切れる" to "言い切る", "数えきれない" to "数えきれない", "使いやすい" to "使いやすい", "飛び込めない" to "飛び込む")) assertEquals(t, "$t=$harap", kata(t))
        assertEquals("中身=中身 を=を 残さず=残す 使いきれる=使いきる", kata("中身を残さず使いきれる")); assertEquals(listOf("potential"), pecah("使いきれる").single().temuan!!.langkah)
    }

    /** Yang tidak menempel langsung, atau gabungannya berarti lain, tetap terpisah. */
    @Test fun tetapTerpisah() {
        assertEquals("糸=糸 が=が 切れる=切れる", kata("糸が切れる")); assertFalse("鳴り出す" in kata("雨になりだす")); assertEquals(3, pecah("紙を切り、出す").count { it.temuan!!.h.kata in listOf("紙", "切る", "出す") })
    }

    /** Akhiran memakai arti akhirannya, tetapi hanya setelah kata kerja. */
    @Test fun akhiran() {
        fun akhir(t: String) = pecah(t).last().temuan!!
        assertTrue("tuntas" in akhir("食べきる").akhiran!!); assertTrue("tuntas" in akhir("逃げきれない").akhiran!!); assertTrue("mudah" in akhir("食べやすい").akhiran!!)
        for (t in listOf("糸が切れる", "違いありません", "紙を切る", "使い切る")) assertNull(t, akhir(t).akhiran)
        val r = k.baris(akhir("食べきる"))["e"] as Map<*, *>; assertEquals(true, r["sf"]); assertTrue("tuntas" in r["a"].toString()); assertNull(k.tepat("切る")!!.ringkas()["sf"])
    }

    @Test fun terdiriDari() {
        fun bagian(s: String) = k.majemuk.bagian(k.tepat(s)!!).joinToString("+") { it.first.kata }
        for ((s, harap) in listOf("使いきる" to "使う+切る", "飛び込む" to "飛ぶ+込む", "見直す" to "見る+直す", "食べ始める" to "食べる+始める", "出会う" to "出る+会う", "食べる" to "", "見える" to "", "水" to "")) assertEquals(s, harap, bagian(s))
        assertEquals(2, (k.lengkap(k.tepat("使い切る")!!)["bagian"] as List<*>).size)
    }

    @Test fun bacaJson() {
        assertEquals(mapOf("a" to listOf(1.0, -2.5, true, null), "b" to mapOf("c" to "x\"y\\ あ\n")), bacaJson("{ \"a\": [1, -2.5, true, null], \"b\": {\"c\":\"x\\\"y\\\\ \\u3042\\n\"}, }".replace(", }", "}")))
        assertEquals(emptyList<Any>(), bacaJson("[]")); assertEquals(emptyMap<String, Any>(), bacaJson("{}"))
    }

    @Test fun kecepatan() { val t = "この布は裂けやすいので、最後まで使いきれるように丁寧に縫い続けた。"; repeat(5) { Pemecah(k).pecah(t) }; val m = System.nanoTime(); repeat(20) { Pemecah(k).pecah(t) }; val ms = (System.nanoTime() - m) / 2e7; println("majemuk %.1f ms".format(ms)); assertTrue(ms < 80) }
}
