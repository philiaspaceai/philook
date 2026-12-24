package id.kamusjepang.philook.inti

/** Sepotong kata di dalam kalimat atau baris foto. */
class Potong(val mulai: Int, val akhir: Int, val teks: String, val temuan: List<Temuan>, val biaya: Double)

/** Memecah kalimat menjadi kata memakai mesin kamus sendiri, jadi bentuk konjugasi tetap satu kata. */
class Pemecah(private val kamus: Kamus) {
    private fun biaya(s: String, t: Temuan): Double {
        val n = s.length; val hr = s.all { Kana.hiragana(it) || it == 'ー' }; val rank = kamus.peringkat(t.h.id).toDouble()
        if (n == 1 && s[0] in PARTIKEL) return 5.0
        if (s in TUGAS) return 5.0
        var c = 7 + .55 * Math.log(1 + rank / 1500)
        if (hr) c += when (n) { 1 -> 14.0; 2 -> 6.0; 3 -> 2.0; else -> .4 } else if (n == 1) c += if (Kana.kanji(s[0])) 3.5 else 14.0
        if (hr && t.h.kata.any { Kana.kanji(it) }) c += 1.0
        if (t.dari != null) c += 2.5
        if (n > 1 && s.last() == 'は' && Kana.kanji(s[n - 2])) c += 6 // 今日は di tengah kalimat hampir selalu 今日 + は
        return c + t.olah * 2.0 + t.langkah.size * .35
    }

    /** Satu kata utuh, yang paling umum. */
    fun kata(s: String): Temuan? = kamus.sentuh(s).firstOrNull { it.cocok == s }

    fun pecah(teks: String): List<Potong> {
        val n = teks.length; if (n == 0) return emptyList()
        class Simpul(val harga: Double, val dari: Int, val isi: List<Temuan>, val biaya: Double)
        val b = arrayOfNulls<Simpul>(n + 1); b[0] = Simpul(0.0, -1, emptyList(), 0.0)
        fun maju(i: Int, j: Int, c: Double, isi: List<Temuan>) { val h = b[i]!!.harga + c; val s = b[j]; if (s == null || h < s.harga) b[j] = Simpul(h, i, isi, c) }
        for (i in 0 until n) {
            if (b[i] == null) continue
            val c = teks[i]
            if (!Kana.jepang(c)) { maju(i, i + 1, 0.0, emptyList()); continue }
            // Huruf kecil dan tanda panjang tidak pernah memulai kata.
            val awal = c !in "ぁぃぅぇぉっゃゅょゎァィゥェォッャュョヮーんン"
            if (awal) {
                var z = i; while (z < n && z - i < 20 && Kana.jepang(teks[z])) z++
                for ((s, k) in kamus.diAwal(teks.substring(i, z), 64, 20).groupBy { it.cocok }) {
                    val j = i + s.length
                    // Jangan memotong di tengah deretan katakana atau sebelum huruf kecil.
                    val potongKt = j < n && Kana.katakana(teks[j]) && Kana.katakana(teks[j - 1])
                    val depanKt = i > 0 && Kana.katakana(teks[i - 1]) && Kana.katakana(c)
                    if (j < n && teks[j] in "ぁぃぅぇぉっゃゅょァィゥェォッャュョー") continue
                    val u = k.sortedBy { biaya(s, it) }
                    maju(i, j, biaya(s, u[0]) + (if (potongKt) 4.0 else 0.0) + (if (depanKt) 4.0 else 0.0), u)
                }
            }
            maju(i, i + 1, 19.0, emptyList())
        }
        val o = ArrayList<Potong>(); var j = n
        while (j > 0) { val s = b[j]!!; o.add(Potong(s.dari, j, teks.substring(s.dari, j), s.isi, s.biaya)); j = s.dari }
        o.reverse(); return o
    }

    companion object {
        const val PARTIKEL = "はがをにへとでものやかねよ"
        val TUGAS = setOf("から", "まで", "より", "など", "です", "ます", "には", "では", "とは", "にも", "でも", "って", "ので", "のに", "だけ", "しか", "だ", "な", "さ", "ました", "ません", "でした", "ください", "という", "による", "により", "について", "において", "として", "ための", "ため")
        /** Kata tugas: boleh disentuh, tapi tidak perlu ditandai di foto. */
        fun kecil(s: String) = (s.length == 1 && !Kana.kanji(s[0])) || (s in TUGAS && s.none { Kana.kanji(it) })
    }
}
