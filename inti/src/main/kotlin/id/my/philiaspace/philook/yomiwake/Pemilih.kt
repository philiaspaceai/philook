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

    fun pilih(t: String, s: List<Simpul>): List<Simpul> {
        val l = t.length; val m = s.size; val n = nilai(t, s)
        val keadaan = Array(m) { i -> val x = s[i]; if (x.lema != null) Keadaan(x.lema.kelas, x.rantai.luar, x.lema.sendiri) else Keadaan(x.luar, 0, if (x.luar == Kisi.TANDA) -t[x.a].code else 0) }
        val mulai = Array(l + 1) { IntArray(0) }; val akhir = Array(l + 1) { IntArray(0) }
        s.indices.groupBy { s[it].a }.forEach { (a, v) -> mulai[a] = v.toIntArray() }; s.indices.groupBy { s[it].z }.forEach { (z, v) -> akhir[z] = v.toIntArray() }
        val v = LongArray(m) { BUNTU }; val dari = IntArray(m) { -1 }
        // Per keadaan cukup simpul terbaiknya saja yang diteruskan.
        fun terbaik(q: Int): List<Pair<Keadaan, Int>> { val b = LinkedHashMap<Keadaan, Int>(); for (i in akhir[q]) if (v[i] > BUNTU) { val o = b[keadaan[i]]; if (o == null || v[i] > v[o]) b[keadaan[i]] = i }; return b.toList() }
        fun datang(kiri: List<Pair<Keadaan, Int>>, ke: Keadaan): Pair<Long, Int> { var u = BUNTU; var d = -1; for ((k, i) in kiri) { val x = v[i] + sambungan(k, ke); if (x > u) { u = x; d = i } }; return u to d }
        for (q in 0 until l) {
            val kiri = if (q > 0) terbaik(q) else emptyList(); if (q > 0 && kiri.isEmpty()) continue; val h = HashMap<Keadaan, Pair<Long, Int>>()
            for (i in mulai[q]) { val (u, d) = h.getOrPut(keadaan[i]) { if (q == 0) sambungan(awal, keadaan[i]).toLong() to -1 else datang(kiri, keadaan[i]) }; v[i] = u + n[i] - model.bias; dari[i] = d }
        }
        val o = ArrayList<Simpul>(); var i = datang(terbaik(l), awal).second
        while (i >= 0) { o.add(s[i]); i = dari[i] }
        o.reverse(); return o
    }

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

    private companion object { const val BUNTU = Long.MIN_VALUE / 4 }
}
