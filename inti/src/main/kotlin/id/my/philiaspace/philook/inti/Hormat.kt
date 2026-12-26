package id.my.philiaspace.philook.inti

/**
 * お + kata kerja dalam bentuk hormat: お…ください, お…になる, お…します, お…の方. Kalau ditulis dengan kana, bunyinya sering sama dengan kata
 * benda, dan Yomiwake memilih bendanya: ベルトをおしめ下さい dibaca おしめ (popok), padahal 締める. Di pola ini isinya kata kerja, jadi
 * bentuknya diubah ke bentuk biasa (ベルトをしめる), lalu Yomiwake ditanya sekali lagi.
 */
internal class Hormat(private val kamus: Kamus) {
    fun rapikan(teks: String, p: List<Potong>): List<Potong> {
        if ('お' !in teks) return p; val o = ArrayList<Potong>(p.size); var i = 0
        while (i < p.size) {
            val x = p[i]; if (teks[x.mulai] != 'お') { o.add(x); i++; continue }
            val dariBenda = o.lastOrNull()?.teks == "を"
            // おかけください (silakan duduk) ada sebagai satu kata, tetapi di belakang を artinya lain: 電話をおかけください.
            val ekor = MOHON.firstOrNull { dariBenda && x.teks.endsWith(it) && x.teks.length > it.length + 2 }
            if (ekor != null) {
                val z = x.akhir - ekor.length; val h = kerja(teks, x.mulai, z)
                if (h != null) { o.add(potong(teks, x.mulai, z, h)); o.addAll(Pemecah.potong(kamus, ekor, z)); i++; continue }
            }
            val j = (i + 1..minOf(p.size - 1, i + 2)).firstOrNull { berakhiran(p, it) }; val inti = if (j == null) "" else teks.substring(x.mulai + 1, p[j].mulai)
            // おすすめ (rekomendasi) sudah pas, sedangkan すすめる paling sering berarti 進める (memajukan).
            // Yang sudah terbaca sebagai kata kerja dibiarkan, kecuali kana di belakang を yang masih bisa berarti beberapa kata kerja.
            val sudah = j == i + 1 && x.temuan?.let { t -> Majemuk.kerja(t.h) && ("continuative" !in t.langkah || inti.any { Kana.kanji(it) } || !dariBenda && kamus.majemuk.sambung(inti).any { it.kata == t.h.kata }) } == true
            val h = if (j == null || sudah || inti == "すすめ" || !dariBenda && inti in BENDA) null else kerja(teks, x.mulai, p[j].mulai)
            if (h == null) { o.add(x); i++ } else { o.add(potong(teks, x.mulai, p[j!!].mulai, h)); i = j }
        }
        return o
    }

    private fun potong(teks: String, a: Int, z: Int, h: Halaman): Potong { val s = teks.substring(a, z); return Potong(a, z, s, Temuan(h, s, h.kata, 0, listOf("hormat", "continuative"), null)) }

    /** Kata di [n] adalah bagian belakang pola hormat. */
    private fun berakhiran(p: List<Potong>, n: Int): Boolean {
        val k = p[n].temuan?.h?.kata; val b = p.getOrNull(n + 1); val kb = b?.temuan?.h?.kata
        return k in BELAKANG || p[n].teks == "に" && kb in JADI || p[n].teks == "の" && b != null && (b.teks == "方" || b.teks == "かた" || b.teks == "お客様" || b.teks == "お客さま")
    }

    /** Kata kerja di dalam お…: しめ -> 締める. Null kalau isinya bukan bentuk sambung, atau お memang huruf pertama katanya (おわり dari 終わる). */
    private fun kerja(teks: String, a: Int, z: Int): Halaman? {
        val s = teks.substring(a + 1, z); if (s.length !in 2..6 || s.any { !Kana.hiragana(it) && !Kana.kanji(it) }) return null
        val calon = kamus.majemuk.sambung(s).filter { it.kata !in BUKAN }; if (calon.isEmpty() || s.none { Kana.kanji(it) } && kamus.majemuk.sambung("お$s").isNotEmpty()) return null
        if (s.any { Kana.kanji(it) }) return calon[0]
        val awal = maxOf(teks.lastIndexOfAny(charArrayOf('。', '！', '？', '\n', ' ', '　'), a) + 1, a - 40, 0); val biasa = Majemuk.kamusnya(calon[0], s)
        val t = kamus.yomiwake.baca(teks.substring(awal, a) + biasa).lastOrNull()?.takeIf { it.akhir - it.mulai == biasa.length }?.kata?.firstOrNull()?.h?.let { it.utama?.let { u -> kamus.halaman(u) } ?: it }
        return calon.firstOrNull { it.id == t?.id } ?: calon.firstOrNull { it.kata == t?.kata } ?: calon[0]
    }

    companion object {
        private val MOHON = listOf("ください", "下さい")
        private val BELAKANG = setOf("下さい", "下さる", "為る", "する", "致す", "願う", "頂く", "申し上げる")
        private val JADI = setOf("成る", "なる", "為さる", "なさる")
        private val BUKAN = setOf("居る", "為る", "有る", "在る", "凍てる", "経つ")
        /** Kata benda dan ungkapan yang wajar di depan ください atau します walau tanpa を. */
        private val BENDA = setOf(
            "つり", "釣り", "かわり", "代わり", "替わり", "しぼり", "絞り", "にぎり", "握り", "むすび", "結び", "つまみ", "摘み", "ひたし", "浸し", "まもり", "守り", "まけ", "負け", "こめ", "さけ", "かし", "こし", "越し", "いで", "出で",
            "すまし", "だし", "しまい", "仕舞い", "終い", "たがい", "互い", "ひらき", "開き", "気に入り", "きにいり", "見合い", "みあい", "まいり", "参り", "もらし", "漏らし", "となり", "隣り", "つれ", "としより", "年寄り", "しりあい", "知り合い", "通し", "とおし", "連れ", "便り", "たより", "さらい", "まき", "このみ", "好み", "きまり", "決まり",
        )
    }
}
