package id.my.philiaspace.philook.inti

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.ln1p

/** Letak satu huruf di hasil akhir: bagian a..b (0..1) sebuah kotak sepanjang arah bacanya. */
class Letak(val k: Kotak, val a: Double, val b: Double, val yakin: Double, val ragu: Boolean = false)

/** Satu bagian tulisan yang utuh: sebaris, sebalon, atau separagraf. [batas]: jumlah huruf tiap barisnya. */
class Bagian(val teks: String, val letak: List<Letak>, val batas: List<Int>, val tegak: Boolean, val kotak: List<Kotak>, val kecil: Boolean = false)

/** Peluang dua baris bersambung, menurut regresi logistik. Berkasnya: geseran, tab, lalu bobot tiap ciri, urut seperti di [Cerdas.sambung]. */
private class Penyambung(berkas: Berkas) {
    private val geser: Double; private val bobot: DoubleArray
    init { val b = berkas.buka("model/sambung.txt"); val s = ByteArray(b.remaining()); b.get(s); val f = String(s, Charsets.UTF_8).trim().split('\t'); geser = f[0].toDouble(); bobot = f[1].split(' ').map { it.toDouble() }.toDoubleArray() }
    fun peluang(x: DoubleArray): Double { require(bobot.size == x.size); var z = geser; for (i in x.indices) z += bobot[i] * x[i]; return 1 / (1 + Math.exp(-z)) }
}

/**
 * Sistem cerdas: menyusun baris-baris yang terbaca menjadi bagian tulisan yang siap disentuh, tanpa perlu tahu jenis fotonya.
 * 1. Kotak yang berdekatan dikelompokkan menjadi balon atau paragraf, dan furigana dipisahkan.
 * 2. Tiap pasang baris berurutan diputuskan: bersambung atau tidak.
 * 3. Huruf yang kurang yakin diperiksa dengan kamus, lalu diberi tanda.
 */
class Cerdas(berkas: Berkas, private val huruf: Abjad, private val kamus: Pembetul, private val kunci: Float = KUNCI) {
    companion object {
        /** Huruf yang peluangnya di bawah ini diberi tanda "kurang yakin". Di foto uji, dua dari tiga huruf bertanda sebenarnya benar, dan yang tidak bertanda benar lebih dari 99%. */
        const val RAGU = .9
        /** Huruf yang lebih yakin dari ini tidak boleh diubah kamus. */
        const val KUNCI = .95f
        /** Dua kotak dianggap tulisan yang sama kalau bertumpuk lebih dari SENTUH. Kotak lama boleh diganti kalau lebih dari TUTUP bagiannya tercakup. */
        private const val SENTUH = .3; private const val TUTUP = .7
    }
    private val penyambung = Penyambung(berkas)
    private fun d(b: Boolean) = if (b) 1.0 else 0.0
    private fun c(q: Huruf): Char = huruf[q.atas].let { if (it.length == 1) it[0] else '〓' }

    // ---------- baca ulang

    private fun meragukan(k: Kotak) = k.u.any { it.puncak < RAGU }

    /**
     * Masukkan hasil baca ulang sepotong foto ke bacaan yang sudah ada. Tulisan yang terlewat ditambahkan. Bacaan lama hanya diganti
     * kalau memang kurang yakin, tertutup penuh oleh bacaan baru, dan bacaan barunya yakin di semua huruf. Selain itu yang lama tetap:
     * potongan foto sering membelah kata di tepinya, dan belahannya tidak boleh menggantikan kata yang utuh. Huruf lama yang yakin juga
     * harus tetap ada di bacaan barunya, dengan urutan yang sama.
     */
    fun sisipkan(lama: Bacaan, baru: Bacaan): Bacaan {
        val o = lama.s; val yakin = o.filter { !meragukan(it) }; val sisa = o.filter { meragukan(it) }
        val n = baru.s.filter { y -> yakin.none { Geometri.tumpuk(it.q, y.q) > SENTUH } }; val semua = sisa + n
        val ortu = IntArray(semua.size) { it }; fun akar(i: Int): Int { var x = i; while (ortu[x] != x) x = ortu[x]; return x }
        for (i in sisa.indices) for (j in sisa.size until semua.size) if (Geometri.tumpuk(semua[i].q, semua[j].q) > SENTUH) ortu[akar(i)] = akar(j)
        val buang = HashSet<Kotak>(); val tambah = ArrayList<Kotak>()
        for (g in semua.indices.groupBy { akar(it) }.values) {
            val a = g.filter { it < sisa.size }.map { semua[it] }; val c = g.filter { it >= sisa.size }.map { semua[it] }; if (c.isEmpty()) continue
            fun huruf(l: List<Kotak>) = l.sumOf { it.u.size }
            fun urut(l: List<Kotak>) = l.sortedBy { x -> if (x.rupa.tegak) -x.rupa.c[0] * 4 + x.rupa.c[1] else x.rupa.c[1] * 4 + x.rupa.c[0] }
            fun terjaga(): Boolean { var i = 0; val t = urut(c).flatMap { it.u }.map { it.atas }; return urut(a).flatMap { x -> x.u.filter { it.puncak >= RAGU } }.all { h -> while (i < t.size && t[i] != h.atas) i++; i++ < t.size } }
            if (a.isEmpty() || a.all { x -> c.sumOf { Geometri.tertutup(x.q, it.q) } > TUTUP } && huruf(c) >= huruf(a) && c.none { meragukan(it) || it.belah } && terjaga()) { buang.addAll(a); tambah.addAll(c) }
        }
        return Bacaan(o.filter { it !in buang } + tambah)
    }

    // ---------- baris yang bersambung

    private class Blok(val i: List<Int>, val tegak: Boolean, val a: DoubleArray, val b: DoubleArray) { val furi = ArrayList<Int>() }

    /** Kelompokkan kotak yang berdekatan menjadi balon atau paragraf. Furigana dipisahkan. */
    private fun blok(S: List<Kotak>): List<Blok> {
        val R = S.map { it.rupa }; val n = S.size; val ortu = IntArray(n) { it }; fun akar(i: Int): Int { var x = i; while (ortu[x] != x) { ortu[x] = ortu[ortu[x]]; x = ortu[x] }; return x }
        fun tindih(p: Rupa.Bentuk, q: Rupa.Bentuk, t: Int) = maxOf(0.0, minOf(p.b[t], q.b[t]) - maxOf(p.a[t], q.a[t])) / maxOf(1e-6, minOf(p.b[t] - p.a[t], q.b[t] - q.a[t]))
        val kecil = BooleanArray(n)
        for (i in 0 until n) for (j in 0 until n) {
            val p = R[i]; val q = R[j]; if (i == j || p.tebal >= .62 * q.tebal || p.tegak != q.tegak && p.w >= 1.3 * p.h) continue
            val jarak = if (q.tegak) p.a[0] - q.b[0] else q.a[1] - p.b[1]
            if (jarak > -.75 * p.tebal - .12 * q.tebal && jarak < .45 * q.tebal && tindih(p, q, if (q.tegak) 1 else 0) > .7) { kecil[i] = true; break }
        }
        for (i in 0 until n) for (j in i + 1 until n) {
            val p = R[i]; val q = R[j]; if (kecil[i] || kecil[j] || p.tegak != q.tegak || maxOf(p.tebal, q.tebal) > 1.75 * minOf(p.tebal, q.tebal)) continue
            val s = if (p.tegak) 0 else 1; val t = 1 - s; val tebal = (p.tebal + q.tebal) / 2; val g = maxOf(p.a[s], q.a[s]) - minOf(p.b[s], q.b[s]); val g2 = maxOf(p.a[t], q.a[t]) - minOf(p.b[t], q.b[t])
            if (g < 1.25 * tebal && tindih(p, q, t) > .35 || g < -.6 * tebal && g2 < .9 * tebal) ortu[akar(i)] = akar(j)
        }
        val o = (0 until n).filter { !kecil[it] }.groupBy { akar(it) }.values.map { I ->
            val tegak = I.count { R[it].tegak } * 2 >= I.size; val s = if (tegak) 0 else 1; val L = ArrayList<ArrayList<Int>>()
            for (i in I.sortedBy { if (tegak) -R[it].c[0] else R[it].c[1] }) if (L.isNotEmpty() && abs(R[i].c[s] - R[L.last().last()].c[s]) < .5 * R[i].tebal) L.last().add(i) else L.add(arrayListOf(i))
            Blok(L.flatMap { l -> l.sortedBy { R[it].c[1 - s] } }, tegak, DoubleArray(2) { z -> I.minOf { R[it].a[z] } }, DoubleArray(2) { z -> I.maxOf { R[it].b[z] } })
        }
        for (k in 0 until n) if (kecil[k]) o.minByOrNull { b -> (0..1).sumOf { z -> maxOf(0.0, b.a[z] - R[k].c[z], R[k].c[z] - b.b[z]).let { it * it } } }?.furi?.add(k)
        return o
    }

    private class Lajur(val kotak: ArrayList<Kotak>, var u: List<Huruf>, val a: DoubleArray, val b: DoubleArray, val c: Double, val t: Double)
    private fun lajur(S: List<Kotak>, tegak: Boolean): List<Lajur> {
        val s = if (tegak) 0 else 1; val L = ArrayList<Lajur>()
        for (x in S) {
            val r = x.rupa; val u = x.u; val l = L.lastOrNull(); if (u.isEmpty()) continue
            if (l != null && abs(r.c[s] - l.c) < .5 * r.tipis) { l.u = l.u + u; l.kotak.add(x); for (z in 0..1) { l.a[z] = minOf(l.a[z], r.a[z]); l.b[z] = maxOf(l.b[z], r.b[z]) } }
            else L.add(Lajur(arrayListOf(x), u, r.a.copyOf(), r.b.copyOf(), r.c[s], r.tipis))
        }
        return L
    }

    /** Peluang tiap pasang baris berurutan bersambung menjadi satu kalimat. */
    private fun sambung(L: List<Lajur>, tegak: Boolean): DoubleArray {
        if (L.size < 2) return DoubleArray(0)
        val s = if (tegak) 0 else 1; val t = 1 - s; val T = L.map { l -> String(CharArray(l.u.size) { c(l.u[it]) }) }; val A = L.minOf { it.a[t] }; val pj = maxOf(1.0, L.maxOf { it.b[t] } - A)
        fun porsi(x: String, f: (Char) -> Boolean) = x.count(f).toDouble() / maxOf(1, x.length)
        fun tengah(l: List<Double>): Double { val u = l.sorted(); return (u[(u.size - 1) / 2] + u[u.size / 2]) / 2 }
        fun simpang(l: List<Double>): Double { val r = l.average(); return Math.sqrt(l.sumOf { (it - r) * (it - r) } / l.size) }
        fun jarak(l: Lajur, m: Lajur) = maxOf(l.a[s], m.a[s]) - minOf(l.b[s], m.b[s])
        val semua = T.joinToString(""); val hiraBlok = porsi(semua, Rupa::hira); val rataN = T.sumOf { it.length }.toDouble() / T.size; val tebal = tengah(L.map { it.t }); val rataUjung = L.dropLast(1).count { (it.b[t] - A) / pj > .88 }.toDouble() / (L.size - 1)
        val awal = tengah(L.map { it.a[t] }); val rataAwal = L.count { abs(it.a[t] - awal) < .6 * tebal }.toDouble() / L.size; val gg = L.zipWithNext { a, b -> jarak(a, b) }; val ragamSpasi = if (gg.size > 1) minOf(2.0, simpang(gg) / tebal) else 0.0
        val yakin = Pembaca.yakin(L.flatMap { it.u }); val ragamTebal = simpang(L.map { ln(it.t) }); fun nomor(c: Char) = c in '0'..'9' || c in '０'..'９' || c in ":：¥￥%"
        val p = DoubleArray(L.size - 1) { i ->
            val l = L[i]; val m = L[i + 1]; val u = T[i]; val v = T[i + 1]; val th = (l.t + m.t) / 2; val k = minOf(8, l.u.size); var n = 0; var lintas = false
            for (w in kamus.benahi(l.u.takeLast(8) + m.u.take(8))) { if (n < k && k < n + w.length && w.length > 1) lintas = true; n += w.length }
            val penuh = (l.b[t] - A) / pj
            penyambung.peluang(doubleArrayOf(
                d(tegak), minOf(1.5, abs(ln(l.t / m.t))), (jarak(l, m) / th).coerceIn(-1.0, 3.0), minOf(3.0, abs(l.a[t] - m.a[t]) / th), penuh, (m.b[t] - A) / pj, ln1p(u.length.toDouble()), ln1p(v.length.toDouble()), porsi(u, Rupa::hira), porsi(v, Rupa::hira),
                d(Rupa.hira(u.last())), d(Rupa.hira(v[0])), d(u.last() in "。！？!?♪」』)）"), d(v[0] in "・●○◆◇■□※★☆①②③④⑤⑥◎▶▲-－"), porsi(u, Rupa::latin), porsi(v, Rupa::latin), d(lintas), ln1p(L.size.toDouble()), ln1p(rataN), hiraBlok,
                porsi(u, ::nomor), porsi(v, ::nomor), ragamTebal, d(Rupa.kanji(u.last()) && Rupa.kanji(v[0])), if (L.size > 2) rataUjung else 0.0, rataAwal, ragamSpasi, if (penuh > .85) minOf(1.0, u.length / 9.0) else 0.0, d(maxOf(u.length, v.length) <= 4), yakin))
        }
        val r = p.average(); return DoubleArray(p.size) { .5 * p[it] + .5 * r }
    }

    // ---------- perakitan

    private fun letak(k: Kotak): List<Letak> {
        val u = k.u; val x = u.map { it.x }; val n = x.size; val j = if (n > 1) (x.last() - x[0]) / (n - 1) else 1.0
        return List(n) { i -> Letak(k, if (i == 0) (if (n > 1) maxOf(0.0, x[0] - j * .6) else 0.0) else (x[i - 1] + x[i]) / 2, if (i == n - 1) (if (n > 1) minOf(1.0, x[i] + j * .6) else 1.0) else (x[i] + x[i + 1]) / 2, u[i].puncak.toDouble(), u[i].puncak < RAGU) }
    }

    private fun teks(u: List<Huruf>) = Rupa.kembaran(kamus.wasit(u, kunci).joinToString(""))

    /** Satu balon yang barisnya sudah urut dan semuanya bersambung. */
    fun satukan(k: List<Kotak>) = Bagian(k.joinToString("") { teks(it.u) }, k.flatMap { letak(it) }, k.map { it.u.size }, k.count { it.arah == 1 } * 2 >= k.size, k)

    /** Rakit bacaan menjadi bagian-bagian tulisan. [manga]: semua baris dalam satu balon dianggap bersambung. */
    fun rakit(b: Bacaan, manga: Boolean = false): List<Bagian> {
        val S = b.s.filter { it.u.isNotEmpty() }; val o = ArrayList<Bagian>()
        for (g in blok(S)) {
            val L = lajur(g.i.map { S[it] }, g.tegak); val p = sambung(L, g.tegak); val r = ArrayList<ArrayList<Lajur>>()
            for ((i, l) in L.withIndex()) if (i > 0 && (manga || p[i - 1] > .5)) r.last().add(l) else r.add(arrayListOf(l))
            for (l in r) o.add(Bagian(l.joinToString("") { teks(it.u) }, l.flatMap { it.kotak.flatMap { k -> letak(k) } }, l.map { it.u.size }, g.tegak, l.flatMap { it.kotak }))
            // Furigana biasanya kana semua. Yang berkanji lebih mungkin tulisan kecil biasa.
            for (i in g.furi) { val t = teks(S[i].u); o.add(Bagian(t, letak(S[i]), listOf(t.length), g.tegak, listOf(S[i]), kecil = t.none { Rupa.kanji(it) })) }
        }
        return o
    }

    /** Sebagian besar hurufnya berada di tulisan tegak yang barisnya bersambung: hampir pasti halaman komik atau novel. */
    fun halamanManga(l: List<Bagian>): Boolean { val x = l.filter { !it.kecil }; return x.filter { it.tegak && it.batas.size > 1 }.sumOf { it.teks.length } > .5 * maxOf(1, x.sumOf { it.teks.length }) }
}
