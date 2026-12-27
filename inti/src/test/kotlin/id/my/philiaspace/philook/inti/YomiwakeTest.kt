package id.my.philiaspace.philook.inti

import org.junit.Assert.*
import org.junit.Test

class YomiwakeTest {
    private val k = Bahan.kamus

    /** Jawabannya harus sama dengan Yomiwake yang asli. Kunci di yomiwake.tsv dibuat oleh program di repo Yomiwake. */
    @Test fun samaDenganAslinya() {
        val soal = javaClass.getResource("/yomiwake.tsv")!!.readText().lines().filter { it.isNotEmpty() }.map { it.split('\t') }
        val beda = soal.mapNotNull { (t, harap) ->
            val p = k.yomiwake.baca(t).joinToString(" ") { p -> t.substring(p.mulai, p.akhir) + if (p.kata.isEmpty()) "" else p.kata.joinToString("+", ":") { "${it.h.kata}/${it.h.baca}" } }
            if (p == harap) null else "$t\n  $p\n  $harap (harap)"
        }
        println("${soal.size} kalimat, ${beda.size} beda\n" + beda.take(10).joinToString("\n"))
        // Data kamus berubah tiap hari, jadi sedikit beda masih wajar.
        assertTrue(soal.size > 1000 && beda.size <= soal.size / 100)
    }

    @Test fun bentukRangkaian() {
        for ((t, harap) in listOf("行かなければならない" to "harus", "噛まないで" to "-ないで", "ご用意" to "hormat", "食べました" to "-た")) assertTrue("$t ${k.yomiwake.baca(t)[0].kata[0].langkah}", harap in k.yomiwake.baca(t)[0].kata[0].langkah)
    }

    /** Bacaan mengikuti kata di sekitarnya. */
    @Test fun bacaanGanda() {
        for ((t, kata, baca) in listOf(Triple("このカレーは辛いけどおいしい", "辛い", "からい"), Triple("別れが辛い", "辛い", "つらい"), Triple("市場で魚を買った", "市場", "いちば"))) assertTrue(t, k.yomiwake.baca(t).any { p -> p.kata.any { it.h.kata == kata && it.h.baca == baca } })
    }

    /** Arti yang dipakai di kalimat ditaruh di depan, dan nomornya menunjuk arti yang sama di isi lengkapnya. */
    @Test fun artiDiKalimat() {
        for ((t, kata, harap) in listOf(Triple("彼は先に帰った", "先", "lebih dulu"), Triple("演説会を開く", "開く", "mengadakan"), Triple("お酒を飲む", "飲む", "minum"), Triple("すごいですね", "凄い", "hebat"))) {
            val x = Pemecah(k).pecah(t).first { it.temuan?.h?.kata == kata }.temuan!!; val e = k.ringkas(x)
            assertTrue("$t: ${e["a"]}", harap in e["a"].toString()); assertEquals(x.makna, e["m"]); assertTrue(k.makna(x.h)[x.makna].any { harap in it })
        }
        // Kata yang dicari sendirian tidak punya kalimat, jadi urutan artinya tetap menurut kamus.
        assertNull(k.ringkas(k.diAwal("先")[0])["m"])
    }

    /** Cara cepat dipakai untuk hasil sementara di foto. Potongannya harus sama supaya katanya tidak bergeser di layar. */
    @Test fun cepatSamaPotongannya() {
        for (t in listOf("今日は早く帰らないといけないのに、まだ仕事が終わらない。", "市場で魚を買った", "夜が更けると本性を現すぞ")) {
            val c = k.yomiwake.baca(t, cepat = true); assertEquals(k.yomiwake.baca(t).map { it.mulai to it.akhir }, c.map { it.mulai to it.akhir }); assertTrue(c.all { p -> p.kata.all { it.makna < 0 } })
        }
    }

    @Test fun panjangDanAneh() {
        assertTrue(k.yomiwake.baca("").isEmpty())
        for (t in listOf("ーーー", "っ", "\n\n", "ABC 123", "😀食べる😀", "ん", "ー々〆", "あ".repeat(500), "吾輩は猫である。".repeat(60))) { val p = k.yomiwake.baca(t); assertEquals(t, p.joinToString("") { t.substring(it.mulai, it.akhir) }) }
    }

    @Test fun kecepatan() {
        val t = listOf("今日は早く帰らないといけないのに、まだ仕事が終わらない。", "すごーい、ご用意できましたか？", "この先行き止まり"); t.forEach { k.yomiwake.baca(it) }
        val m = System.nanoTime(); repeat(30) { t.forEach { k.yomiwake.baca(it) } }; val ms = (System.nanoTime() - m) / 1e6 / 90
        println("rata-rata kalimat %.1f ms".format(ms)); assertTrue(ms < 60)
    }
}
