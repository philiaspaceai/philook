package id.my.philiaspace.philook.inti

import kotlin.math.hypot

/** Jenis huruf dan bentuk kotak, dipakai sistem cerdas untuk menimbang. */
object Rupa {
    fun angka(c: Char) = c in '0'..'9' || c in '０'..'９' || latin(c) || c in 'Ａ'..'Ｚ' || c in 'ａ'..'ｚ'
    fun latin(c: Char) = c in 'A'..'Z' || c in 'a'..'z'
    fun hira(c: Char) = c in 'ぁ'..'ん'
    fun kata(c: Char) = c in 'ァ'..'ヶ'
    fun kanji(c: Char) = c in '一'..'\u9fff' || c == '々'
    fun jepang(c: Char) = c in '\u3041'..'\u30ff' || c in '\u3400'..'\u9fff' || c in "々〆ヶ"
    /** Bukan huruf, bukan angka, dan bukan garis yang mirip huruf. */
    fun simbol(c: Char) = !(angka(c) || hira(c) || kata(c) || c == 'ー' || kanji(c) || c in "〆〇|｜/／-－—―_~")

    /** Bentuk sebuah kotak: lebar, tinggi, tengah, batas kiri-atas (a) dan kanan-bawah (b). Sumbu 0 = x, 1 = y. */
    class Bentuk(q: FloatArray, arah: Int) {
        val w = (hypot((q[0] - q[2]).toDouble(), (q[1] - q[3]).toDouble()) + hypot((q[6] - q[4]).toDouble(), (q[7] - q[5]).toDouble())) / 2
        val h = (hypot((q[0] - q[6]).toDouble(), (q[1] - q[7]).toDouble()) + hypot((q[2] - q[4]).toDouble(), (q[3] - q[5]).toDouble())) / 2
        val c = DoubleArray(2) { s -> (0..3).sumOf { q[it * 2 + s].toDouble() } / 4 }
        val a = DoubleArray(2) { s -> (0..3).minOf { q[it * 2 + s] }.toDouble() }
        val b = DoubleArray(2) { s -> (0..3).maxOf { q[it * 2 + s] }.toDouble() }
        val tegak = h > 1.25 * w || (arah == 1 && h > .8 * w)
        /** Tebal baris: lebar kolom untuk tulisan tegak, tinggi baris untuk tulisan mendatar. */
        val tebal = if (tegak) w else h
        val tipis = minOf(w, h)
        /** Kotak luarnya bersentuhan; dipakai untuk melewati hitungan irisan yang pasti nol. */
        fun bertemu(o: Bentuk) = a[0] < o.b[0] && o.a[0] < b[0] && a[1] < o.b[1] && o.a[1] < b[1]
    }

    private val KIRI = "力口二夕工卜八三千"; private val KANAN = "カロニタエトハミチ"; private const val GARIS = "一-－—―ー−"
    /** Huruf kembar rupa diputuskan oleh tetangganya: garis setelah kana = ー, kanji mirip katakana di antara katakana = katakana. */
    fun kembaran(t: String): String {
        val o = t.toCharArray()
        fun kt(c: Char) = kata(c) || c == 'ー'
        fun kn(c: Char) = kt(c) || hira(c)
        for (i in o.indices) {
            val c = o[i]; val a = if (i > 0) o[i - 1] else continue; val b = t.getOrNull(i + 1)
            if (c in GARIS && !(b != null && (kanji(b) || angka(b))) && (kt(a) || hira(a) && (c != '一' || b == null || !(kn(b) && (a in "のがはもをにとで" || b == 'つ'))))) o[i] = 'ー'
            else if (c in KIRI && b != null && kt(a) && (kt(b) || b in GARIS)) o[i] = KANAN[KIRI.indexOf(c)]
        }
        return String(o)
    }
}
