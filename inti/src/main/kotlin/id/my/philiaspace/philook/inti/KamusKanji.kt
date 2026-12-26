package id.my.philiaspace.philook.inti

/** Arti dan bacaan tiap kanji dari KANJIDIC JP-ID, beserta kata lazim yang memakainya. Berkasnya disusun alat/kanji.mjs, urut menurut kanjinya. */
class KamusKanji(berkas: Berkas) {
    private val isi = Paket(berkas.buka("kamus/kanji.bin"))
    val jumlah get() = isi.jumlah

    private fun baris(kanji: String): List<String>? {
        var a = 0; var z = isi.jumlah
        while (a < z) { val m = (a + z) ushr 1; val f = isi.teks(m).split('\t'); val c = f[0].compareTo(kanji); if (c == 0) return f; if (c < 0) a = m + 1 else z = m }
        return null
    }

    /** k = kanji, a = arti, on, kun, g = goresan, s = kelas di sekolah, u = jouyou atau jinmeiyou, f = peringkat di koran. */
    private fun ringkas(f: List<String>): Map<String, Any?> = linkedMapOf("k" to f[0], "a" to f[3], "on" to f[1], "kun" to f[2], "g" to f[4].toInt(), "s" to f[5].toIntOrNull(), "u" to f[6].ifEmpty { null }, "f" to f[7].toIntOrNull())
    fun ringkas(kanji: String) = baris(kanji)?.let { ringkas(it) }

    /** Kanji di sebuah tulisan, menurut urutannya, tanpa yang kembar. */
    fun dalam(tulisan: String) = tulisan.filter { Kana.kanji(it) }.toList().distinct().mapNotNull { ringkas(it.toString()) }

    fun lengkap(kanji: String, kamus: Kamus): Map<String, Any?>? = baris(kanji)?.let { f ->
        ringkas(f) + mapOf("kata" to f[8].split('|').filter { it.isNotEmpty() }.mapNotNull { x -> val n = x.lastIndexOf('/'); kamus.tepat(x.substring(0, n), x.substring(n + 1).ifEmpty { x.substring(0, n) })?.ringkas() })
    }
}
