package id.my.philiaspace.philook.inti

/** Kata majemuk: kata kerja dalam bentuk sambung yang langsung diikuti kata kerja atau sifat lain, seperti 使い + 切る. */
class Majemuk(private val kamus: Kamus) {
    private val sufiks = HashMap<Int, String?>()

    /**
     * Arti [h] sebagai akhiran kata kerja: 切る = melakukan sampai tuntas, bukan memotong. Kamus menaruhnya di kelompok arti tersendiri.
     * Null kalau tidak ada, atau kalau arti itu memang yang pertama.
     */
    fun sufiks(h: Halaman): String? = synchronized(sufiks) { sufiks.getOrPut(h.id) {
        if (h.nama || h.kata in BUKAN) return@getOrPut null
        val grup = kamus.entri(h).flatMap { e -> (e["grup"] as? List<*>).orEmpty().map { it as Map<*, *> } }; fun kelas(g: Map<*, *>, k: String) = (g["kelas"] as? List<*>)?.contains(k) == true
        val g = grup.firstOrNull { kelas(it, "sufiks") } ?: grup.firstOrNull { kelas(it, "verba bantu") }
        if (g == null || g === grup.first()) null else (g["makna"] as List<*>).mapNotNull { ((it as Map<*, *>)["arti"] as? List<*>)?.firstOrNull()?.toString()?.substringBefore(';')?.replace(KURUNG, "")?.trim() }.filter { it.isNotEmpty() }.distinct().take(3).joinToString("; ")
    } }

    /**
     * Kata utuh yang ada di kamus dan diawali [awal] dalam bentuk sambung: 使いきれない adalah 使いきる, bukan 使い + 切れる. Kalau [awal] ditulis
     * dengan kana, kata pertamanya harus sama dengan [pilihan] Yomiwake, supaya なりだす (成る) tidak menjadi 鳴り出す.
     */
    fun utuh(teks: String, awal: String, pilihan: Halaman): Temuan? = kamus.sentuh(teks).firstOrNull { it.cocok == teks && it.dasar.length > awal.length && it.dasar.startsWith(awal) && berubah(it.h) && (awal.any { c -> Kana.kanji(c) } || (bagian(it.h).firstOrNull()?.first?.kata ?: pilihan.kata) == pilihan.kata) }

    /** Kata kerja yang bentuk sambungnya persis [s], dari yang paling lazim: 使い -> 使う. */
    fun sambung(s: String): List<Halaman> = kamus.diAwal(s, 200).filter { it.cocok == s && it.langkah == SAMBUNG && kerja(it.h) }.map { it.h }.sortedBy { kamus.peringkat(it.id) }

    /** Dua kata penyusun sebuah kata majemuk, kalau tulisan dan cara bacanya sama-sama pas: 使いきる = 使う + 切る. */
    fun bagian(h: Halaman): List<Pair<Halaman, String?>> {
        if (h.nama || !berubah(h)) return emptyList(); val ejaan = LinkedHashSet<String>(); ejaan += h.kata; h.utama?.let { ejaan += kamus.halaman(it).kata }
        for (e in kamus.entri(h)) { val b = e["bentuk"] as? Map<*, *> ?: continue; for (k in listOf("daftar", "kanji")) (b[k] as? List<*>)?.forEach { x -> ejaan += (if (x is List<*>) x.firstOrNull() else x).toString() } }
        for (s in ejaan) for (n in 1 until s.length) {
            val a = s.substring(0, n); val b = s.substring(n); val sifat = b in SIFAT; if (a.none { Kana.kanji(it) } || !sifat && b.none { Kana.kanji(it) }) continue
            val dua = kamus.tulisan(b).filter { if (sifat) sufiks(it) != null || "sufiks" in it.kelas else kerja(it) && it.baca.length > 1 }; if (dua.isEmpty()) continue
            for (x in sambung(a) + kamus.tulisan(a + "る").filter { "verba ichidan" in it.kelas }) for (y in dua) if (x.kata != h.kata && renyou(x) + Kana.hira(y.baca) == Kana.hira(h.baca)) return listOf(x to null, y to (if (sifat || y.kata in AKHIRAN) sufiks(y) else null))
        }
        return emptyList()
    }

    /** Cara baca bentuk sambungnya: つかう -> つかい, たべる -> たべ. */
    private fun renyou(h: Halaman): String { val b = Kana.hira(h.baca); return if ("ichidan" in h.kelas) b.dropLast(1) else b.dropLast(1) + (I.getOrNull(U.indexOf(b.last())) ?: b.last()) }

    companion object {
        private val SAMBUNG = listOf("continuative")
        private const val U = "うくぐすつぬぶむる"; private const val I = "いきぎしちにびみり"
        private val SIFAT = setOf("やすい", "易い", "にくい", "難い", "づらい", "辛い")
        /** Kata kerja kedua yang di kata majemuk hampir selalu dipakai dengan arti akhirannya. */
        private val AKHIRAN = setOf("切る", "込む", "出す", "合う", "始める", "終わる", "続ける", "直す", "過ぎる", "抜く", "尽くす", "損なう", "回る", "返す")
        /** Punya arti akhiran di kamus, tetapi bukan setelah kata kerja seperti ini (違いありません, 聞き捨てならん). */
        private val BUKAN = setOf("有る", "在る", "ある", "成る", "なる", "たい", "無い", "ない", "居る", "いる", "為る", "する", "見る", "みる")
        /** Akhiran yang juga berlaku kalau kata di depannya terbaca sebagai kata benda (待ち切れない). Yang lain bisa keliru: 我が振り直せ. */
        val SETELAH_BENDA = setOf("切る", "切れる", "続ける", "始める", "終わる", "終える", "合う")
        private val KURUNG = Regex("\\s*\\([^)]*\\)")
        fun kerja(h: Halaman) = "verba godan" in h.kelas || "verba ichidan" in h.kelas
        /** Bentuk kamus dari bentuk sambung [s] milik [h], dengan tulisan yang sama: しめ -> しめる, おし -> おす. */
        fun kamusnya(h: Halaman, s: String) = if ("ichidan" in h.kelas) s + "る" else s.dropLast(1) + (U.getOrNull(I.indexOf(s.last())) ?: s.last())
        /** Kata yang bisa berubah bentuk: kata kerja dan kata sifat-i. */
        fun berubah(h: Halaman) = kerja(h) || "adjektiva-i" in h.kelas
    }
}
