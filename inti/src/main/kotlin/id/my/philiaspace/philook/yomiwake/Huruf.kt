package id.my.philiaspace.philook.yomiwake

/** Pengelompokan huruf Jepang yang dipakai kisi dan ciri. Mengubahnya membuat model tidak berlaku lagi. */
internal object Huruf {
    const val HIRAGANA = 1; const val KATAKANA = 2; const val PANJANG = 3; const val KANJI = 4; const val ANGKA = 8; const val LATIN = 16; const val LAIN = 32

    fun hiragana(c: Char) = c in '\u3041'..'\u309f'
    fun katakana(c: Char) = c in '\u30a1'..'\u30fa' || c == 'ー'
    /** Huruf yang boleh menjadi bagian sebuah kata kamus. */
    fun bisaKata(c: Char) = jenis(c) == KANJI || hiragana(c) || katakana(c)

    fun jenis(c: Char) = when (c) {
        in '\u3041'..'\u309f' -> HIRAGANA
        in '\u30a1'..'\u30fa', in '\u30fd'..'\u30ff' -> KATAKANA
        'ー' -> PANJANG
        in '\u3400'..'\u9fff', '々', '〆', 'ヶ', in '\uf900'..'\ufaff' -> KANJI
        in '0'..'9', in '０'..'９' -> ANGKA
        in 'a'..'z', in 'A'..'Z', in 'ａ'..'ｚ', in 'Ａ'..'Ｚ' -> LATIN
        else -> LAIN
    }
    fun jepang(c: Char) = jenis(c) < ANGKA

    /** Gabungan jenis huruf dalam sebuah tulisan (bit), tanpa menghitung ー. */
    fun naskah(s: String): Int { var k = 0; for (c in s) { val j = jenis(c); if (j != PANJANG) k = k or j }; return k }

    /** Vokal suku kata: 0 a, 1 i, 2 u, 3 e, 4 o, atau -1. */
    fun vokal(c: Char): Int { val h = if (c in 'ァ'..'ヶ') c - 96 else c; return VOKAL.indexOfFirst { h in it } }
    private val VOKAL = arrayOf("あぁかがさざただなはばぱまやゃらわゎ", "いぃきぎしじちぢにひびぴみり", "うぅくぐすずつづぬふぶぷむゆゅるゔ", "えぇけげせぜてでねへべぺめれ", "おぉこごそぞとどのほぼぽもよょろを")
}
