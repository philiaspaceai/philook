package id.my.philiaspace.philook.inti

/** Kana dan romaji (Hepburn), termasuk ejaan ketikan yang longgar. */
object Kana {
    private val HURUF = HashMap<Char, String>().apply {
        ("あa いi うu えe おo かka きki くku けke こko さsa しshi すsu せse そso たta ちchi つtsu てte とto なna にni ぬnu ねne のno " +
            "はha ひhi ふfu へhe ほho まma みmi むmu めme もmo やya ゆyu よyo らra りri るru れre ろro わwa をo んn がga ぎgi ぐgu げge ごgo " +
            "ざza じji ずzu ぜze ぞzo だda ぢji づzu でde どdo ばba びbi ぶbu べbe ぼbo ぱpa ぴpi ぷpu ぺpe ぽpo ゔvu ぁa ぃi ぅu ぇe ぉo ゎwa ゐi ゑe")
            .split(' ').forEach { put(it[0], it.substring(1)) }
    }
    private val GABUNG = mapOf(
        "てぃ" to "ti", "でぃ" to "di", "とぅ" to "tu", "どぅ" to "du", "でゅ" to "dyu", "てゅ" to "tyu", "ふぁ" to "fa", "ふぃ" to "fi", "ふぇ" to "fe",
        "ふぉ" to "fo", "ふゅ" to "fyu", "うぃ" to "wi", "うぇ" to "we", "うぉ" to "wo", "ゔぁ" to "va", "ゔぃ" to "vi", "ゔぇ" to "ve", "ゔぉ" to "vo",
        "ゔゅ" to "vyu", "しぇ" to "she", "じぇ" to "je", "ちぇ" to "che", "つぁ" to "tsa", "つぃ" to "tsi", "つぇ" to "tse", "つぉ" to "tso",
        "くぁ" to "kwa", "くぃ" to "kwi", "くぇ" to "kwe", "くぉ" to "kwo", "ぐぁ" to "gwa", "いぇ" to "ye",
    )
    private val DARI = HashMap<String, String>().apply {
        for ((k, r) in HURUF) if (k !in "ぁぃぅぇぉゎをんぢづゐゑ") put(r, k.toString())
        for (k in "きぎしじちにひびぴみり") for ((y, v) in listOf('ゃ' to "a", 'ゅ' to "u", 'ょ' to "o")) {
            val r = HURUF.getValue(k); val d = if (r.startsWith("sh") || r.startsWith("ch") || r.startsWith("j")) r.dropLast(1) else r.dropLast(1) + "y"
            put(d + v, "$k$y")
        }
        for ((k, r) in GABUNG) put(r, k)
        // Ejaan Kunrei dan ketikan papan ketik.
        ("si:し ti:ち tu:つ hu:ふ zi:じ di:ぢ du:づ wo:を nn:ん sya:しゃ syu:しゅ syo:しょ tya:ちゃ tyu:ちゅ tyo:ちょ zya:じゃ zyu:じゅ zyo:じょ " +
            "jya:じゃ jyu:じゅ jyo:じょ dya:ぢゃ dyu:ぢゅ dyo:ぢょ cha:ちゃ chu:ちゅ cho:ちょ tsu:つ xtsu:っ ltsu:っ la:ら li:り lu:る le:れ lo:ろ").split(' ')
            .forEach { val (a, b) = it.split(':'); put(a, b) }
    }

    fun hira(s: String) = buildString(s.length) { for (c in s) append(if (c in 'ァ'..'ヶ') c - 96 else c) }
    fun kata(s: String) = buildString(s.length) { for (c in s) append(if (c in 'ぁ'..'ゖ') c + 96 else c) }

    fun romaji(teks: String): String {
        val s = hira(teks); val o = StringBuilder(); var ganda = false; var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == 'っ') { ganda = true; i++; continue }
            if (c == 'ー') { if (o.isNotEmpty() && o.last() in "aiueo") o.append(o.last()); i++; continue }
            var r = HURUF[c] ?: if (c.code < 128 && c.isLetterOrDigit()) c.toString() else ""
            val n = s.getOrNull(i + 1)
            val g = if (n != null) GABUNG["$c$n"] else null
            if (g != null) { r = g; i++ } else if (n != null && n in "ゃゅょ" && r.endsWith("i")) {
                val v = when (n) { 'ゃ' -> "a"; 'ゅ' -> "u"; else -> "o" }
                r = if (r.startsWith("sh") || r.startsWith("ch") || r.startsWith("j")) r.dropLast(1) + v else r.dropLast(1) + "y" + v; i++
            }
            if (ganda) { r = (if (r.startsWith("ch")) "t" else r.take(1)) + r; ganda = false }
            o.append(r); i++
        }
        return o.toString()
    }

    /** Ubah awalan romaji menjadi hiragana. Pasangan: kana yang jadi, dan sisa huruf yang belum lengkap. */
    fun dariRomaji(mentah: String): Pair<String, String> {
        val s = mentah.lowercase().replace("tch", "cch"); val o = StringBuilder(); var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\'') { i++; continue }
            if (c == '-') { o.append('ー'); i++; continue }
            if (c == 'n' && i + 1 < s.length && s[i + 1] !in "aiueoy") { o.append('ん'); i += if (s[i + 1] == '\'' || (s[i + 1] == 'n' && (i + 2 >= s.length || s[i + 2] !in "aiueoy"))) 2 else 1; continue }
            if (c == 'm' && i + 1 < s.length && s[i + 1] in "bmp") { o.append('ん'); i++; continue }
            if (i + 1 < s.length && c == s[i + 1] && c in "bcdfghjkprstz") { o.append('っ'); i++; continue }
            var ok = false
            for (n in 4 downTo 1) if (i + n <= s.length) { val k = DARI[s.substring(i, i + n)]; if (k != null) { o.append(k); i += n; ok = true; break } }
            if (ok) continue
            if (c == 'n' && i + 1 == s.length) { o.append('ん'); i++; continue }
            return o.toString() to s.substring(i)
        }
        return o.toString() to ""
    }

    private val MAKRON = mapOf('ā' to listOf("aa", "a-"), 'ī' to listOf("ii", "i-"), 'ū' to listOf("uu", "u-"), 'ē' to listOf("ei", "ee", "e-"), 'ō' to listOf("ou", "oo", "o-"))

    /** Semua tulisan kana yang mungkin untuk sebuah romaji utuh. Kosong kalau ada huruf yang tidak bisa jadi kana. */
    fun kemungkinan(teks: String): List<String> {
        val asal = teks.lowercase().replace('’', '\'').filter { !it.isWhitespace() }
        var v = listOf(asal)
        for ((m, ganti) in MAKRON) v = v.flatMap { x -> if (m in x) ganti.map { x.replace(m.toString(), it) } else listOf(x) }
        v = v + v.filter { "ny" in it }.map { it.replace("ny", "n'y") } + v.filter { "nn" in it }.map { it.replace("nn", "n'n") } +
            v.filter { it.length > 2 && it.endsWith("wa") }.map { it.dropLast(2) + "ha" } + v.filter { Regex("([aiueo])\\1").containsMatchIn(it) }.map { it.replace(Regex("([aiueo])\\1"), "$1-") }
        return v.mapNotNull { x -> dariRomaji(x).takeIf { it.second.isEmpty() && it.first.isNotEmpty() }?.first }.distinct()
    }

    /** Ejaan longgar untuk saran ketikan. Harus sama dengan `lentur` di alat/data.mjs. */
    fun lentur(s: String) = s.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }.replace("ou", "o").replace(Regex("([aiueo])\\1+"), "$1")
    fun lenturKetikan(teks: String): String {
        val polos = teks.lowercase().map { MAKRON[it]?.get(0) ?: it.toString() }.joinToString("").filter { !it.isWhitespace() }
        val (k, sisa) = dariRomaji(polos)
        // n di ujung bisa berarti ん atau awal な-に-ぬ; romajinya tetap n, jadi aman.
        return lentur(romaji(k) + sisa)
    }

    fun kanji(c: Char) = c in '\u3400'..'\u9fff' || c == '々' || c == '〆' || c == 'ヶ' || c in '\uf900'..'\ufaff'
    private val TITIK = "がぎぐげござじずぜぞだぢづでどばびぶべぼガギグゲゴザジズゼゾダヂヅデドバビブベボ".zip("かきくけこさしすせそたちつてとはひふへほカキクケコサシスセソタチツテトハヒフヘホ").toMap()
    /** Huruf dasarnya kalau [c] memakai dakuten: が -> か. Selain itu null. */
    fun bertitik(c: Char): Char? = TITIK[c]
    fun hiragana(c: Char) = c in '\u3041'..'\u309f'
    fun katakana(c: Char) = c in '\u30a1'..'\u30fa' || c == 'ー'
    fun jepang(c: Char) = kanji(c) || hiragana(c) || katakana(c)
}
