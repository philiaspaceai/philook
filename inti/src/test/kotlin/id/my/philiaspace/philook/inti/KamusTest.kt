package id.my.philiaspace.philook.inti

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.LongAdder
import java.util.stream.IntStream
import java.util.zip.Inflater
import java.util.zip.InflaterInputStream

class KamusTest {
    private val k = Bahan.kamus

    @Suppress("UNCHECKED_CAST")
    private fun hasil(q: String) = (k.cari(q)["hasil"] as Iterable<Map<String, Any?>>).toList()
    @Suppress("UNCHECKED_CAST")
    private fun kata(x: Map<String, Any?>) = (x["e"] as Map<String, Any?>)["k"] as String

    @Test fun ketikan() {
        val harap = linkedMapOf(
            "食べる" to "食べる", "たべる" to "食べる", "taberu" to "食べる", "tabemashita" to "食べる", "食べられなかった" to "食べる", "neko" to "猫", "ネコ" to "猫",
            "tokyo" to "東京", "toukyou" to "東京", "arigato" to "ありがとう", "arigatou" to "ありがとう", "konnichiwa" to "今日は", "sushi" to "寿司", "susi" to "寿司",
            "koohii" to "コーヒー", "kohi" to "コーヒー", "shinbun" to "新聞", "shimbun" to "新聞", "kinyoubi" to "金曜日", "onna" to "女", "kitte" to "切手",
            "itta" to "行く", "良かった" to "良い", "ｶﾞﾗｽ" to "ガラス", "すごーい" to "凄い", "CD" to "ＣＤ", "木漏れ日" to "木漏れ日", "しています" to "する", "ramen" to "ラーメン",
        )
        val salah = harap.filter { (q, w) -> hasil(q).take(2).none { kata(it) == w } }.map { (q, w) -> "$q -> ${hasil(q).take(5).map { kata(it) }} (harap $w)" }
        println(salah.joinToString("\n")); assertTrue(salah.joinToString("\n"), salah.isEmpty())
    }

    @Test fun saranSaatMengetik() {
        for ((q, w) in listOf("tabe" to "食べる", "tab" to "食べる", "たべ" to "食べる", "食" to "食べる", "nih" to "日本", "gak" to "学校")) assertTrue("$q ${hasil(q).map { kata(it) }}", w in hasil(q).map { kata(it) })
    }

    @Test fun kalimat() {
        val p = Pemecah(k); val salah = ArrayList<String>()
        for (s in listOf("今日|は|天気|が|いい|です|ね", "日本|の|お茶|を|飲みたい", "東京都|港区", "ここ|で|写真を撮らないで|ください", "営業中", "本日|の|おすすめ", "改札口|を|出て|右", "この先|行き止まり",
            "私|は|学生|です", "開けっぱなし|に|しないで|ください", "コーヒー|を|飲む", "足元|に|ご注意|ください", "立入禁止", "猫|が|好き")) {
            val g = p.pecah(s.replace("|", "")).joinToString("|") { it.teks }; if (g != s) salah += "$g  (harap $s)"
        }
        // Kata yang ditulis dengan kana ditampilkan dengan ejaannya yang paling lazim.
        for ((s, w) in listOf("元気がある" to "有る", "どうすんの" to "どう")) if (p.pecah(s).none { it.temuan?.h?.kata == w }) salah += "$s ${p.pecah(s).map { it.temuan?.h?.kata }}"
        println("BEDA KALIMAT\n" + salah.joinToString("\n")); assertTrue(salah.joinToString("\n"), salah.isEmpty())
    }

    @Test fun halamanLengkap() {
        val h = k.tepat("食べる", "たべる")!!; val j = json(k.lengkap(h))
        assertTrue(j.contains("memakan") || j.contains("makan")); assertTrue(j.contains("\"entri\"")); assertTrue(k.tulisan("生").size > 2)
        assertNull(k.tepat("食べる", "ngawur"))
    }

    /** Catatan yang menyebut kamus referensi dibuang saat data dirakit, jadi tidak boleh ada yang lolos. */
    @Test fun kamusReferensiTidakBocor() {
        val isi = Paket(Bahan.berkas.buka("kamus/isi.bin")); val teks = "\"[^\"\\\\]*+(?:\\\\.[^\"\\\\]*+)*+\""
        val catatan = Regex("\"(?:catatan|penjelasan)\":\\[(?:$teks,?)*+]|\"konsep\":$teks")
        val nama = Regex("k(?:ou|ō|o)jien|(?:ou|ō|o)bunsha|sankoku|sanseid(?:ou|ō|o)|shinmeikai|daijisen|daijirin|広辞苑|旺文社|新明解|三省堂|大辞泉|大辞林", RegexOption.IGNORE_CASE)
        val banyak = LongAdder(); val bocor = ConcurrentLinkedQueue<String>()
        IntStream.range(0, isi.jumlah).parallel().forEach { i ->
            val blok = InflaterInputStream((isi.bita(i) + 0).inputStream(), Inflater(true)).reader().readText()
            for (m in catatan.findAll(blok)) { banyak.increment(); if (nama.containsMatchIn(m.value)) bocor += m.value }
        }
        println("$banyak catatan diperiksa"); assertTrue("$banyak", banyak.sum() > 10_000); assertTrue(bocor.take(5).joinToString("\n"), bocor.isEmpty())
    }

    @Test fun kecepatan() {
        val q = listOf("t", "ta", "tab", "taberu", "食べられなかった", "a", "k", "し", "日本語を勉強しています"); q.forEach { k.cari(it) }
        val t = System.nanoTime(); repeat(20) { q.forEach { k.cari(it) } }; val ms = (System.nanoTime() - t) / 1e6 / 20 / q.size
        println("rata-rata pencarian %.2f ms".format(ms)); assertTrue(ms < 60)
    }
}
