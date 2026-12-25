package id.my.philiaspace.philook.inti

/** Sepotong kata di dalam kalimat atau baris foto. [temuan] kosong untuk tanda baca dan kata yang tidak ada di kamus. */
class Potong(val mulai: Int, val akhir: Int, val teks: String, val temuan: Temuan?)

/** Memecah kalimat menjadi kata kamus. Yang memilih potongan dan bacaannya adalah Yomiwake. */
class Pemecah(private val kamus: Kamus) {
    /** Baris foto yang sama dipecah berkali-kali: untuk menyambung kotaknya, untuk hasil sementara, lalu untuk hasil akhir. */
    private val simpan = object : LinkedHashMap<String, List<Potong>>(64, .75f, true) { override fun removeEldestEntry(e: Map.Entry<String, List<Potong>>) = size > 200 }

    /** Satu kata utuh, yang paling umum. */
    fun kata(s: String): Temuan? = kamus.sentuh(s).firstOrNull { it.cocok == s }

    fun pecah(teks: String): List<Potong> = synchronized(simpan) { simpan[teks] } ?: kamus.yomiwake.baca(teks).map { p ->
        val s = teks.substring(p.mulai, p.akhir)
        Potong(p.mulai, p.akhir, s, p.kata.firstOrNull()?.let { val h = lazim(it.h, s); Temuan(h, s, h.kata, 0, it.langkah, it.dari.takeIf { _ -> h === it.h }) })
    }.also { synchronized(simpan) { simpan[teks] = it } }

    /** Yomiwake tidak membedakan ejaan kata yang ditulis dengan kana (ある = 有る atau 在る), jadi yang ditampilkan ejaan utamanya. */
    private fun lazim(h: Halaman, s: String) = h.utama?.takeIf { s.none { c -> Kana.kanji(c) } }?.let { kamus.halaman(it) }?.takeIf { it.baca == h.baca } ?: h

    companion object {
        const val PARTIKEL = "はがをにへとでものやかねよ"
        private val TUGAS = setOf("から", "まで", "より", "など", "です", "ます", "には", "では", "とは", "にも", "でも", "って", "ので", "のに", "だけ", "しか", "だ", "な", "さ", "ました", "ません", "でした", "ください", "という", "による", "により", "について", "において", "として", "ための", "ため")
        /** Kata tugas: boleh disentuh, tapi tidak perlu ditandai di foto. */
        fun kecil(s: String) = (s.length == 1 && !Kana.kanji(s[0])) || (s in TUGAS && s.none { Kana.kanji(it) })
    }
}
