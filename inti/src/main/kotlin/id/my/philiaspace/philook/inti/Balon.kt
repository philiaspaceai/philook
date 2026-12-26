package id.my.philiaspace.philook.inti

import java.text.Normalizer
import kotlin.math.abs

/** Spesialis balon: membaca satu bagian utuh sekaligus. Dipanggil untuk halaman komik dan tulisan tegak lain (judul buku, papan), hanya di bagian yang masih diperdebatkan dua pembaca. */
class Balon(private val mesin: Mesin, private val kamus: Pembetul) {
    /** Sebagian besar hurufnya berada di tulisan tegak yang barisnya bersambung: hampir pasti halaman komik atau novel. */
    fun halamanManga(l: List<Bagian>): Boolean { val x = l.filter { !it.kecil }; return x.filter { it.tegak && it.batas.size > 1 }.sumOf { it.teks.length } > .5 * maxOf(1, x.sumOf { it.teks.length }) }

    /** [halaman]: seluruhnya halaman komik; kalau tidak, hanya tulisan tegak yang dibantu. [paksa]: pengguna memilih Manga, jadi semua bagian yang diperdebatkan dibaca ulang. [simpan] menampung hasil supaya balon yang sama tidak dibaca dua kali. */
    fun perbaiki(im: Citra, l: List<Bagian>, nama: String, paksa: Boolean, simpan: MutableMap<String, Bagian?>, halaman: Boolean = true, batal: () -> Boolean = { false }): List<Bagian> {
        val x = l.filter { !it.kecil }; val sambung = x.filter { it.batas.size > 1 }.sumOf { it.teks.length }.toDouble() / maxOf(1, x.sumOf { it.teks.length })
        return l.map { g ->
            // Di luar halaman komik, tulisan yang terlalu pendek tidak memberinya konteks dan hasilnya lebih sering salah.
            val perlu = if (halaman) paksa || g.batas.size > 1 || sambung > .6 && g.tegak else g.tegak && g.teks.count { Kana.jepang(it) }.let { n -> n >= 4 && n > .8 * g.teks.length }
            if (batal() || g.kecil || g.sepakat || g.teks.length > 90 || !perlu) g
            else { val k = "$nama $halaman ${g.teks} ${g.kotak[0].rupa.a.joinToString { it.toInt().toString() }}"; if (k !in simpan) simpan[k] = baca(im, g, nama, halaman); simpan[k] ?: g }
        }
    }

    private fun baca(im: Citra, g: Bagian, nama: String, halaman: Boolean): Bagian? {
        val R = g.kotak.map { it.rupa }; val t = R.map { it.tipis }.sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2 }; val e = .28 * t
        val x0 = maxOf(0.0, R.minOf { it.a[0] } - e).toInt(); val y0 = maxOf(0.0, R.minOf { it.a[1] } - e).toInt(); val x1 = minOf(im.w.toDouble(), R.maxOf { it.b[0] } + e + if (g.tegak) .25 * t else 0.0).toInt(); val y1 = minOf(im.h.toDouble(), R.maxOf { it.b[1] } + e).toInt()
        if (x1 - x0 < 8 || y1 - y0 < 8) return null
        val c = im.kotak(x0, y0, x1, y1); val h = mesin.balon(c, nama).filter { it.c.isNotBlank() }; if (h.isEmpty()) return null
        // Bacaan yang ada hanya diganti kalau spesialisnya tidak jauh lebih ragu. Tanpa ini, surat tulisan tangan yang tegak malah memburuk.
        val yakin = h.sumOf { it.yakin } / h.size; if (yakin <= .6 || yakin <= g.letak.sumOf { it.yakin } / g.letak.size - KALAH) return null
        val lama = polos(g.teks); val baru = polos(h.joinToString("") { it.c }); if (lama.length > 6 && beda(lama, baru) >= .5 * lama.length) return null
        // Di luar halaman komik spesialisnya hanya juri ketiga untuk satu-dua huruf. Kalau bedanya lebih banyak, ia sedang menebak.
        if (!halaman && beda(lama, baru) > maxOf(if (lama.length < 6) 1.0 else 2.0, .2 * lama.length)) return null
        // Huruf-hurufnya dikelompokkan per baris supaya katanya bisa ditandai seperti biasa.
        val s = if (g.tegak) 0 else 1; val p = 1 - s; val ukuran = doubleArrayOf(c.w.toDouble(), c.h.toDouble()); val asal = doubleArrayOf(x0.toDouble(), y0.toDouble())
        class H(val c: Char, val y: Double, val a: DoubleArray, val b: DoubleArray)
        val l = h.flatMap { v -> val a = DoubleArray(2) { asal[it] + v.kotak[it] * ukuran[it] }; val b = DoubleArray(2) { asal[it] + v.kotak[it + 2] * ukuran[it] }; (if (v.c.codePointCount(0, v.c.length) == 1) kamus.baku(mesin.huruf.nomor(v.c)) else v.c).map { H(it, v.yakin, a, b) } }
        val L = ArrayList<ArrayList<H>>()
        for (v in l) { val u = L.lastOrNull()?.last(); if (u != null && abs((v.a[s] + v.b[s]) - (u.a[s] + u.b[s])) / 2 < .6 * maxOf(v.b[s] - v.a[s], u.b[s] - u.a[s]) && v.a[p] >= u.a[p] - .3 * (u.b[p] - u.a[p])) L.last().add(v) else L.add(arrayListOf(v)) }
        val teks = String(CharArray(l.size) { l[it].c }); val sama = selaras(g.teks, teks); val letak = ArrayList<Letak>()
        for (b in L) {
            val a = DoubleArray(2) { z -> b.minOf { it.a[z] } }; val z = DoubleArray(2) { i -> b.maxOf { it.b[i] } }; val k = Kotak(floatArrayOf(a[0].toFloat(), a[1].toFloat(), z[0].toFloat(), a[1].toFloat(), z[0].toFloat(), z[1].toFloat(), a[0].toFloat(), z[1].toFloat()), emptyList(), if (g.tegak) 1 else 0, true)
            val n = maxOf(1.0, z[p] - a[p]); for (v in b) letak.add(Letak(k, (v.a[p] - a[p]) / n, (v.b[p] - a[p]) / n, v.y, v.y < .5 || v.y < RAGU && !sama[letak.size]))
        }
        return Bagian(teks, letak, L.map { it.size }, g.tegak, g.kotak, ahli = true)
    }

    companion object {
        private const val RAGU = .9
        private const val KALAH = .1
        private const val BUANG = "·・･.．,，、。:：;!！?？~〜～-–—―_|()（）[]「」『』【】<>〈〉《》\"“”'‘’/／\\●■▲△○◯◎★☆※→←↑↓*…‥♡♥❤♪♫♬ーｰ─━"
        /** Teks tanpa tanda baca dan garis, untuk dibandingkan. */
        fun polos(s: String) = Normalizer.normalize(s, Normalizer.Form.NFKC).filter { !it.isWhitespace() && it !in BUANG }.lowercase()
        fun beda(a: String, b: String): Int { var p = IntArray(b.length + 1) { it }; for ((i, x) in a.withIndex()) { val q = IntArray(b.length + 1); q[0] = i + 1; for (j in 1..b.length) q[j] = minOf(p[j] + 1, q[j - 1] + 1, p[j - 1] + if (x != b[j - 1]) 1 else 0); p = q }; return p[b.length] }
        /** Untuk tiap huruf [b]: apakah [a] juga membaca huruf yang sama di tempat itu. */
        fun selaras(a: String, b: String): BooleanArray {
            val D = Array(a.length + 1) { IntArray(b.length + 1) }; for (i in 0..a.length) D[i][0] = i; for (j in 0..b.length) D[0][j] = j
            for (i in 1..a.length) for (j in 1..b.length) D[i][j] = minOf(D[i - 1][j] + 1, D[i][j - 1] + 1, D[i - 1][j - 1] + if (a[i - 1] != b[j - 1]) 1 else 0)
            val o = BooleanArray(b.length); var i = a.length; var j = b.length
            while (i > 0 && j > 0) if (D[i][j] == D[i - 1][j - 1] + (if (a[i - 1] != b[j - 1]) 1 else 0)) { i--; j--; o[j] = a[i] == b[j] } else if (D[i][j] == D[i - 1][j] + 1) i-- else j--
            return o
        }
    }
}
