package id.my.philiaspace.philook.inti

import org.junit.Assert.*
import org.junit.Test

/** Kamus nama (JMnedict): ditemukan, dibedakan dari kosakata, dan tidak merusak pemotongan kalimat. */
class NamaTest {
    private val k = Bahan.kamus; private val p = Pemecah(k)
    /** Potongan kalimat; nama ditulis [tulisan/bacaan]. */
    private fun potong(t: String) = p.pecah(t).joinToString(" ") { if (it.temuan?.h?.nama == true) "[${it.teks}/${it.temuan!!.h.baca}]" else it.teks }
    @Suppress("UNCHECKED_CAST") private fun hasil(q: String, bagian: String) = (k.cari(q)[bagian] as Collection<Map<String, Any?>>).map { (it["e"] as Map<String, Any?>).let { e -> "${e["k"]}/${e["b"]}" } }

    @Test fun namaDiKalimat() {
        for ((t, harap) in listOf(
            "津田沼に行く" to "[津田沼/つだぬま] に 行く", "田中さんは東京に住んでいる" to "[田中/たなか] さん は 東京 に 住んでいる", "大谷翔平がホームランを打った" to "[大谷翔平/おおたにしょうへい] が ホームラン を 打った",
            "伊藤健太" to "[伊藤/いとう] [健太/けんた]", "中野君" to "[中野/なかの] 君", "上田さん" to "[上田/うえだ] さん", "長谷川先生" to "[長谷川/はせがわ] 先生", "鬼滅の刃を見た" to "[鬼滅の刃/きめつのやいば] を 見た",
            "虎ノ門" to "[虎ノ門/とらのもん]", "清水寺" to "[清水寺/きよみずでら]", "スタバに寄る" to "[スタバ/スタバ] に 寄る",
        )) assertEquals(harap, potong(t))
    }

    /** Kata biasa yang kebetulan juga nama orang tetap dibaca sebagai kata biasa. */
    @Test fun kataBiasaTidakDiganti() {
        for (t in listOf("子犬が二羽いる", "二人で三名分", "日本人の先生", "桜が咲いた", "今日中に終わる", "店員さん", "社長さんと看護師さん", "人名を書く", "山中で迷った", "猫と犬", "昨日は学校を休んだ")) assertFalse("$t -> ${potong(t)}", '[' in potong(t))
    }

    @Test fun pencarianTerpisah() {
        assertEquals("桜/さくら", hasil("桜", "hasil").first()); assertEquals("桜/さくら", hasil("桜", "nama").first())
        for (q in listOf("津田沼", "つだぬま", "tsudanuma")) assertEquals(q, "津田沼/つだぬま", hasil(q, "nama").first())
        assertEquals("田中/たなか", hasil("tanaka", "nama").first()); assertEquals("新宿/しんじゅく", hasil("新宿", "nama").first())
        assertTrue(k.cari("田中").let { it["tepat"] == 0 && it["namaTepat"] == true }); assertTrue(hasil("は", "nama").isEmpty()); assertTrue(hasil("猫", "hasil").first() == "猫/ねこ")
    }

    @Test fun halamanNama() {
        val h = k.nama.tulisan("新宿").first(); val l = k.lengkap(h); assertTrue(h.nama && l["nm"] == true && (l["lain"] as List<*>).size >= 3)
        assertEquals(h.id, k.halaman(h.id).id); assertNull(k.halaman(1).ringkas()["nm"])
        assertTrue((k.lengkap(k.tepat("桜", "さくら")!!)["jadiNama"] as List<*>).isNotEmpty()); assertFalse(k.tepat("桜", "さくら")!!.nama)
        assertEquals("津田沼", k.tepat("津田沼", "つだぬま")?.kata) // yang disimpan di Koleksi harus ketemu lagi
        assertTrue(k.nama.tulisan("大谷翔平").first().arti.endsWith("pemain bisbol)"))
    }

    @Test fun ujungDaftar() {
        val n = k.nama; for (i in listOf(0, 63, 64, n.jumlah - 1)) { val h = n.halaman(KamusNama.DASAR + i); assertTrue(h.kata, n.tulisan(h.kata).any { it.id == h.id }) }
        for (s in listOf("", "!", "\uffff", "あ".repeat(200), "食べる")) { n.tulisan(s); n.bacaan(s, 5); n.awalan(s, 5) }
        assertTrue(n.tulisan("食べる").isEmpty())
    }

    @Test fun kecepatan() {
        val t = "田中さんと伊藤健太が津田沼駅で大谷翔平に会って、新宿の清水寺まで歩いた。"; Pemecah(k).pecah(t); val m = System.nanoTime(); repeat(20) { Pemecah(k).pecah(t) }; val ms = (System.nanoTime() - m) / 2e7
        val c = System.nanoTime(); for (q in listOf("たなか", "山", "sakura", "東")) k.cari(q); val cs = (System.nanoTime() - c) / 4e6; println("pecah %.1f ms, cari %.1f ms".format(ms, cs)); assertTrue(ms < 60 && cs < 120)
    }
}
