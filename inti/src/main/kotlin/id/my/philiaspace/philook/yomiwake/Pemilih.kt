package id.my.philiaspace.philook.yomiwake

import id.my.philiaspace.philook.yomiwake.Model.Companion.laci

/**
 * Menilai kisi dan memilih jalur terbaik: CRF linear di atas semua potongan yang mungkin.
 *
 * Nilai sebuah jalur adalah jumlah nilai simpulnya ditambah nilai sambungan tiap dua simpul yang bersebelahan. Sambungan hanya
 * melihat keadaan simpul: golongan kata, bentuk konjugasi terluarnya, dan pengenal katanya kalau kata itu cukup sering.
 * Nomor dan susunan cirinya harus sama persis dengan pelatihnya.
 */
internal class Pemilih(private val model: Model) {
    private data class Keadaan(val golongan: Int, val luar: Int, val kata: Int)
    private val awal = Keadaan(-1, 0, 0)

    /** Jalur terbaik sebagai nomor simpul. [peluang] tiap simpul ada di jalur yang benar baru dihitung kalau diminta. */
    class Jalur(val pilihan: IntArray, val peluang: DoubleArray)

    fun pilih(t: String, s: List<Simpul>, denganPeluang: Boolean = false): Jalur {
        val l = t.length; val m = s.size; val n = nilai(t, s)
        val keadaan = Array(m) { i -> val x = s[i]; if (x.lema != null) Keadaan(x.lema.kelas, x.rantai.luar, x.lema.sendiri) else Keadaan(x.luar, 0, if (x.luar == Kisi.TANDA) -t[x.a].code else 0) }
        val mulai = Array(l + 1) { IntArray(0) }; val akhir = Array(l + 1) { IntArray(0) }
        s.indices.groupBy { s[it].a }.forEach { (a, v) -> mulai[a] = v.toIntArray() }; s.indices.groupBy { s[it].z }.forEach { (z, v) -> akhir[z] = v.toIntArray() }
        // Simpul dengan keadaan sama dihitung sekali saja: di tiap batas huruf, keadaan di kiri dan kanannya beserta nilai sambungannya.
        val kiri = Array(l + 1) { q -> if (q == 0) listOf(awal) else akhir[q].map { keadaan[it] }.distinct() }; val kanan = Array(l + 1) { q -> if (q == l) listOf(awal) else mulai[q].map { keadaan[it] }.distinct() }
        val ki = Array(l + 1) { q -> kiri[q].withIndex().associate { it.value to it.index } }; val ka = Array(l + 1) { q -> kanan[q].withIndex().associate { it.value to it.index } }
        val sambung = Array(l + 1) { q -> Array(kiri[q].size) { x -> IntArray(kanan[q].size) { y -> sambungan(kiri[q][x], kanan[q][y]) } } }

        val v = LongArray(m) { BUNTU }; val dari = IntArray(m) { -1 }; var ujung = -1
        for (q in 0..l) {
            val baik = LongArray(kiri[q].size) { if (q == 0) 0 else BUNTU }; val siapa = IntArray(kiri[q].size) { -1 }
            if (q > 0) for (i in akhir[q]) { val x = ki[q].getValue(keadaan[i]); if (v[i] > baik[x]) { baik[x] = v[i]; siapa[x] = i } }
            val datang = LongArray(kanan[q].size) { BUNTU }; val mana = IntArray(kanan[q].size) { -1 }
            for (x in baik.indices) if (baik[x] > BUNTU) for (y in datang.indices) { val u = baik[x] + sambung[q][x][y]; if (u > datang[y]) { datang[y] = u; mana[y] = siapa[x] } }
            if (q == l) ujung = mana[0] else for (i in mulai[q]) { val y = ka[q].getValue(keadaan[i]); if (datang[y] > BUNTU) { v[i] = datang[y] + n[i] - model.bias; dari[i] = mana[y] } }
        }
        val o = ArrayList<Int>(); var i = ujung; while (i >= 0) { o.add(i); i = dari[i] }; o.reverse()
        return Jalur(o.toIntArray(), if (denganPeluang) peluang(l, n, keadaan, mulai, akhir, ki, ka, sambung) else DoubleArray(0))
    }

    /** Peluang tiap simpul menurut semua jalur yang mungkin (maju-mundur). */
    private fun peluang(l: Int, n: IntArray, keadaan: Array<Keadaan>, mulai: Array<IntArray>, akhir: Array<IntArray>, ki: Array<Map<Keadaan, Int>>, ka: Array<Map<Keadaan, Int>>, sambung: Array<Array<IntArray>>): DoubleArray {
        val m = n.size; val s = model.skala.toDouble(); val maju = DoubleArray(m) { NOL }; val mundur = DoubleArray(m) { NOL }; var total = NOL
        for (q in 0..l) {
            val d = DoubleArray(sambung[q].size) { if (q == 0) .0 else NOL }; if (q > 0) for (i in akhir[q]) { val x = ki[q].getValue(keadaan[i]); d[x] = tambah(d[x], maju[i]) }
            val u = DoubleArray(ka[q].size) { NOL }; for (x in d.indices) if (d[x] > NOL) for (y in u.indices) u[y] = tambah(u[y], d[x] + sambung[q][x][y] / s)
            if (q == l) total = u[0] else for (i in mulai[q]) { val y = u[ka[q].getValue(keadaan[i])]; if (y > NOL) maju[i] = y + n[i] / s }
        }
        for (q in l downTo 1) {
            val r = DoubleArray(ka[q].size) { if (q == l) .0 else NOL }; if (q < l) for (i in mulai[q]) if (mundur[i] > NOL) { val y = ka[q].getValue(keadaan[i]); r[y] = tambah(r[y], mundur[i] + n[i] / s) }
            val u = DoubleArray(sambung[q].size) { NOL }; for (x in u.indices) for (y in r.indices) if (r[y] > NOL) u[x] = tambah(u[x], r[y] + sambung[q][x][y] / s)
            for (i in akhir[q]) mundur[i] = u[ki[q].getValue(keadaan[i])]
        }
        return DoubleArray(m) { if (maju[it] > NOL && mundur[it] > NOL) Math.exp(maju[it] + mundur[it] - total) else .0 }
    }
    private fun tambah(a: Double, b: Double): Double { val x = maxOf(a, b); val y = minOf(a, b); return if (y <= NOL || x - y > 40) x else x + Math.log1p(Math.exp(y - x)) }

    /** Peringkat kekerapan menjadi 13 kelompok. */
    private fun kelompok(p: Int) = minOf(31 - Integer.numberOfLeadingZeros(maxOf(p, 1) / 250 + 1), 12)

    private fun nilai(t: String, s: List<Simpul>): IntArray {
        val l = t.length; val w = model.bobot
        // Jenis huruf (jn[i + 2]) dan hurufnya (ch[i + 3]), dengan penanda ujung kalimat.
        val jn = IntArray(l + 4) { 64 }; val ch = IntArray(l + 6); for (i in 0 until l) { jn[i + 2] = Huruf.jenis(t[i]); ch[i + 3] = t[i].code }
        for (i in 0..2) { ch[i] = 1; ch[l + 3 + i] = 2 }
        return IntArray(s.size) { i ->
            val x = s[i]; if (x.lema == null && x.luar == Kisi.TANDA) return@IntArray 0
            val a = x.a; val z = x.z; var v = 0; fun f(jenis: Int, p: Int, q: Int) { v += w[laci(jenis, p, q)] }; fun f(jenis: Int, p: Int, q: Int, r: Int) { v += w[laci(jenis, p, q, r)] }
            val teks = t.substring(a, z); val naskah = Huruf.naskah(teks); val tulisan = teks.hashCode(); val n = minOf(z - a, 8); val jKiri = jn[a + 1]; val jKanan = jn[z + 2]
            val kiri1 = ch[a + 2]; val kiri2 = kiri1 * 65537 + ch[a + 1]; val kanan1 = ch[z + 3]; val kanan2 = kanan1 * 65537 + ch[minOf(z + 4, l + 5)]
            val h = x.lema; val g = h?.kelas ?: x.luar; val luar = if (h != null) x.rantai.luar else 0
            f(1, kiri1, ch[a + 3]); f(2, ch[a + 1] * 65537 + kiri1, ch[a + 3]); f(3, kiri1, ch[a + 3] * 65537 + ch[a + 4]); f(4, (jn[a] * 128 + jKiri) * 128 + jn[a + 2], jn[a + 3])
            f(5, g, naskah * 16 + n); f(6, g * 64 + luar, jKiri * 128 + jKanan); f(7, g * 64 + luar, kanan1); f(8, g, kiri1); f(9, tulisan, 0); f(10, tulisan, kanan1)
            if (h != null) {
                val k = h.kunci; val pr = kelompok(h.peringkat); val sama = if (x.sama) 1 else 0
                f(11, k, 0); f(12, k, sama + naskah * 2); f(13, pr, naskah * 16 + n, h.naskah); f(14, x.olah * 4 + sama * 2 + (if (x.alihan) 1 else 0), naskah * 128 + h.naskah); f(15, pr, g); f(29, pr, 0)
                if (x.longgar) { f(30, 1, pr); f(30, 2, ch[z + 2] * 65537 + kanan1); f(30, 3, g) }
                if (x.rantai.panjang > 0) { f(16, x.rantai.sidik, g); f(17, luar, kanan1, g); f(18, k, luar); f(28, x.rantai.panjang, minOf(n, 6)) }
                if (h.sendiri != 0) { f(19, k, kanan1); f(20, k, kiri1); f(21, k, kiri2); f(22, k, kanan2); f(23, k, jKiri * 128 + jKanan) }
                if (h.ganda) {
                    f(63, k, kiri2); f(64, k, kanan2); f(65, k, kiri1); f(66, k, kanan1); f(86, k, kiri1 * 65537 + kanan1)
                    fun isi(q: Int) = jn[q + 2] == Huruf.KANJI || jn[q + 2] == Huruf.KATAKANA
                    // Kata isi terdekat di kiri dan kanan, melompati paling banyak tiga hiragana.
                    var q = a - 1; var lompat = 0; while (q >= 0 && jn[q + 2] == Huruf.HIRAGANA && lompat < 3) { q--; lompat++ }
                    if (q >= 0 && isi(q)) { f(80, k, ch[q + 3]); f(81, k, ch[q + 3] * 65537 + ch[q + 2]); f(84, k, ch[q + 3], if (lompat == 0) 0 else ch[a + 2]) }
                    q = z; lompat = 0; while (q < l && jn[q + 2] == Huruf.HIRAGANA && lompat < 3) { q++; lompat++ }
                    if (q < l && isi(q)) { f(82, k, ch[q + 3]); f(83, k, ch[q + 3] * 65537 + ch[q + 4]); f(85, k, ch[q + 3], if (lompat == 0) 0 else ch[z + 3]) }
                    // Semua kanji dan katakana di sekitarnya.
                    val sampai = minOf(l, z + Model.KONTEKS)
                    for (c in maxOf(0, a - Model.KONTEKS) until sampai) {
                        if (c in a until z || !isi(c)) continue; f(60, k, ch[c + 3])
                        if (c + 1 < sampai && c + 1 != a && jn[c + 3] == jn[c + 2]) f(62, k, ch[c + 3] * 65537 + ch[c + 4])
                    }
                }
            } else { f(24, g, naskah * 16 + n); f(25, g * 16 + n, jKiri * 128 + jKanan) }
            f(26, naskah * 16 + n, jKiri * 128 + jKanan); f(27, ch[z + 2], kanan1, g)
            v
        }
    }

    private fun sambungan(a: Keadaan, b: Keadaan): Int {
        val w = model.bobot; val kiri = a.golongan + 1; val kanan = b.golongan + 1; val luar = a.luar; var v = w[laci(40, kiri, kanan)].toInt()
        if (luar != 0) { v += w[laci(41, kiri * 64 + luar, kanan)]; v += w[laci(42, luar, kanan)]; if (b.kata != 0) v += w[laci(43, luar, b.kata)] }
        if (a.kata != 0) v += w[laci(44, a.kata, kanan)]; if (b.kata != 0) v += w[laci(45, kiri, b.kata)]; if (a.kata != 0 && b.kata != 0) v += w[laci(46, a.kata, b.kata, luar)]
        return v
    }

    private companion object { const val BUNTU = Long.MIN_VALUE / 4; const val NOL = -1e30 }
}
