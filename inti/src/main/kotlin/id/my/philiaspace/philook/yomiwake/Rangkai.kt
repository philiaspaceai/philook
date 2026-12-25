package id.my.philiaspace.philook.yomiwake

/** Potongan jadi. [kata] berisi simpul kata utamanya lebih dulu, lalu kata lain yang ikut dirangkai (行かなければならない = 行く + なければならない). */
internal class Rangkaian(var a: Int, var z: Int, val kata: ArrayList<Simpul>, var rantai: String) {
    val panjang = if (rantai.isEmpty()) 0 else rantai.count { it == '|' } + 1
    fun golongan(huruf: String) = kata.firstOrNull()?.lema?.huruf?.any { it in huruf } == true
    fun tambah(q: Rangkaian, rantaiBaru: String) { z = q.z; for (x in q.kata) if (kata.none { it.lema!!.h.id == x.lema!!.h.id }) kata.add(x); rantai = rantaiBaru }
}

/**
 * Aturan potong, dijalankan sesudah model memilih jalurnya: kata kerja utuh bersama akhirannya (行かなければならない, 噛まないで),
 * お/ご menempel ke kata di belakangnya, dan sisa bunyi panjang ikut kata di depannya.
 */
internal class Rangkai private constructor(private val t: String) {
    companion object {
        private val HARUS = setOf("ならない", "なりません", "ならぬ", "ならん", "いけない", "いけません", "いかん", "だめ", "ダメ", "駄目")
        private val INGKAR = listOf("なければ", "なくて", "なくちゃ", "なきゃ", "なけりゃ", "なくた", "ねば", "ずに", "ざる")
        private val SYARAT = listOf("なければ", "なくては", "なくちゃ", "なきゃ", "ねば", "なけりゃ")
        private val SOPAN = listOf("ましょ", "ます", "ませ", "まし"); private val KASAR = listOf("おっ", "おる", "おり", "やが")
        private const val PEMANJANG = "ーっッぁぃぅぇぉァィゥェォ〜～"

        fun mentah(jalur: List<Simpul>) = jalur.map { Rangkaian(it.a, it.z, if (it.lema == null) ArrayList() else arrayListOf(it), it.rantai.teks) }
        fun susun(t: String, jalur: List<Simpul>): List<Rangkaian> = Rangkai(t).susun(mentah(jalur))
    }

    private val jadi = ArrayList<Rangkaian>()

    private fun susun(l: List<Rangkaian>): List<Rangkaian> {
        var i = 0
        while (i < l.size) {
            val p = l[i]; val d = jadi.lastOrNull(); var pakai = 1
            if (d == null) jadi.add(p)
            else if (d.kata.isNotEmpty() && sisaBunyiPanjang(p)) d.z = p.z
            else { val n = if (d.kata.isNotEmpty()) sambung(d, p, l.getOrNull(i + 1)) else 0; if (n > 0) pakai = n else if (!awalanHormat(d, p)) jadi.add(p) }
            i += pakai
        }
        return jadi
    }

    private fun teks(p: Rangkaian?) = if (p == null) "" else t.substring(p.a, p.z)
    private fun jepangDi(i: Int) = i < t.length && Huruf.jepang(t[i])

    private fun sisaBunyiPanjang(p: Rangkaian): Boolean {
        val s = teks(p); if (p.kata.isNotEmpty() || !s.all { it in PEMANJANG } || Kisi.garisPutus(t, p.a, p.z)) return false
        val q = t[p.a - 1]; return Huruf.jepang(q) && (s[0] != 'ー' || s.length == 1 || Huruf.jenis(q) != Huruf.KANJI)
    }

    /** Menyambung [p] (dan kadang [b] di belakangnya) ke [d]. Mengembalikan banyaknya potongan yang terpakai. */
    private fun sambung(d: Rangkaian, p: Rangkaian, b: Rangkaian?): Int {
        val s = teks(p); val ds = teks(d); val bs = teks(b); val pangkal = d.rantai == "mizenkei"; val sambungan = d.rantai == "continuative"; val kerja = d.golongan("Vvs")
        fun satu(r: String): Int { d.tambah(p, r); return 1 }
        fun dua(): Int { d.tambah(p, "harus"); d.tambah(b!!, "harus"); return 2 }
        // 行か + なければ(ならない), lalu 探さなければ + ならない, lalu 行かなくて + は + いけない
        if ((pangkal || sambungan && kerja) && INGKAR.any { s.startsWith(it) }) return satu("harus")
        if (SYARAT.any { ds.endsWith(it) } && (d.panjang > 0 || d.rantai == "harus") && s in HARUS) return satu("harus")
        if (ds.endsWith("なくて") && "negative" in d.rantai && s == "は" && bs in HARUS) return dua()
        if ("negative" in d.rantai && listOf("ない", "ねえ", "ねー", "ん").any { ds.endsWith(it) } && d.golongan("VvsUX")) {
            if (s == "で" && !bs.startsWith("ある") && !bs.startsWith("あり") && bs != "も") return satu("-ないで") // 噛まない + で
            if (s == "と" && bs in HARUS) return dua() // しない + と + いけない
            if (s == "と" && (!jepangDi(p.z) || t[p.z] in "なねよ" && !jepangDi(p.z + 1))) return satu("harus") // 帰らないと di ujung kalimat
        }
        if (sambungan && kerja && SOPAN.any { s.startsWith(it) }) return satu("-ます") // 行き + ましょうか
        if ((pangkal || sambungan) && kerja && s.startsWith("ない") && s.length > 2) return satu("harus") // し + ないといけない
        if (s == "そう" && d.golongan("n") && d.panjang == 0 && (!jepangDi(p.z) || t[p.z] in "だなにでじ")) return satu("-そう") // 幸せ + そう
        if (KASAR.any { s.startsWith(it) } && d.rantai.startsWith("continuative") && p.golongan("VXU")) return satu("-おる") // なり + おった
        return 0
    }

    /** お, ご + kata benda atau pangkal kata kerja: ご用意, お待ち. */
    private fun awalanHormat(d: Rangkaian, p: Rangkaian): Boolean {
        if (teks(d) !in listOf("お", "ご", "御") || p.kata.isEmpty() || p.golongan("P")) return false
        if (!(p.panjang == 0 && p.golongan("NsnK?OS") || p.rantai == "continuative" && p.golongan("V"))) return false
        jadi[jadi.size - 1] = Rangkaian(d.a, p.z, ArrayList(p.kata.take(1) + d.kata), p.rantai); return true
    }
}
