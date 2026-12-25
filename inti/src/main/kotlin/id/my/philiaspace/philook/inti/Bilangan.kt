package id.my.philiaspace.philook.inti

/** Angka di foto dibaca bersama satuannya: 四八〇円 menjadi "480 yen", 3階 menjadi "lantai 3". */
object Bilangan {
    class Hasil(val mulai: Int, val akhir: Int, val satuan: String, val label: String)

    private const val DIGIT = "〇一二三四五六七八九"
    private val POLA = Regex("([0-9０-９][0-9０-９,，.．]*|[〇一二三四五六七八九十百千万億]+)(円|年|月|日|時|分|秒|人|名|本|枚|個|階|歳|才|回|台|冊|杯|番|号|匹|泊)(?!間)")
    private val DEPAN = mapOf("月" to "bulan", "日" to "tanggal", "時" to "jam", "階" to "lantai", "番" to "nomor", "号" to "nomor")
    private val BELAKANG = mapOf(
        "円" to "yen", "分" to "menit", "秒" to "detik", "人" to "orang", "名" to "orang", "本" to "batang", "枚" to "lembar", "個" to "buah", "歳" to "tahun", "才" to "tahun",
        "回" to "kali", "台" to "unit", "冊" to "buku", "杯" to "gelas", "匹" to "ekor", "泊" to "malam",
    )

    fun cari(t: String): List<Hasil> = POLA.findAll(t).mapNotNull { m ->
        val s = m.groupValues[1]; val u = m.groupValues[2]; val latin = s[0] !in DIGIT && s[0] !in "十百千万億"
        // Satu angka kanji sebelum satuan (一人, 三日) biasanya kata tersendiri di kamus.
        if (!latin && s.length < 2 && u != "円") return@mapNotNull null
        val n = nilai(s) ?: return@mapNotNull null; val angka = "%,d".format(java.util.Locale.GERMANY, n)
        val label = when {
            u == "年" -> if (n in 1000..2999) "tahun $n" else "$angka tahun"
            u in DEPAN -> "${DEPAN[u]} $n"
            else -> "$angka ${BELAKANG[u]}"
        }
        Hasil(m.range.first, m.range.last + 1, u, label)
    }.toList()

    fun nilai(s: String): Long? {
        if (s[0] in DIGIT || s[0] in "十百千万億") {
            if (s.all { it in DIGIT }) return s.map { DIGIT.indexOf(it) }.joinToString("").toLongOrNull()
            var total = 0L; var bagian = 0L; var a = -1L
            for (c in s) when (c) {
                '十', '百', '千' -> { bagian += (if (a < 0) 1 else a) * (if (c == '十') 10 else if (c == '百') 100 else 1000); a = -1 }
                '万', '億' -> { bagian += maxOf(0, a); total += (if (bagian == 0L) 1 else bagian) * (if (c == '万') 10_000L else 100_000_000L); bagian = 0; a = -1 }
                else -> a = if (a < 0) DIGIT.indexOf(c).toLong() else a * 10 + DIGIT.indexOf(c)
            }
            return total + bagian + maxOf(0, a)
        }
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFKC).filter { it.isDigit() }.takeIf { it.length in 1..12 }?.toLongOrNull()
    }
}
