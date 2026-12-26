package id.my.philiaspace.philook.inti

import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.ln1p

/** Hasil mentah sebuah foto: kotak dari pencari bawaan ([s]) dan dari pencari kedua ([m]). */
class Bacaan(val s: List<Kotak>, val m: List<Kotak> = emptyList())

/** Letak satu huruf di hasil akhir: bagian a..b (0..1) sebuah kotak sepanjang arah bacanya. */
class Letak(val k: Kotak, val a: Double, val b: Double, val yakin: Double, val ragu: Boolean = false)

/** Satu bagian tulisan yang utuh: sebaris, sebalon, atau separagraf. [batas]: jumlah huruf tiap barisnya. */
class Bagian(val teks: String, val letak: List<Letak>, val batas: List<Int>, val tegak: Boolean, val kotak: List<Kotak>, val kecil: Boolean = false, val ahli: Boolean = false) {
    /** Semua hurufnya disepakati dua pembaca. */
    val sepakat get() = kotak.all { k -> k.padu.orEmpty().all { it.gembok } }
}

/** Bobot hasil latihan (89 angka). Tiap baris berkasnya: nama, geseran, lalu bobot tiap ciri, urut seperti di kode yang memakainya. */
private class Otak(berkas: Berkas) {
    private class Baris(val geser: Double, val bobot: DoubleArray)
    private val isi: Map<String, Baris>
    init {
        val b = berkas.buka("model/otak.txt"); val s = ByteArray(b.remaining()); b.get(s)
        isi = String(s, Charsets.UTF_8).trim().split('\n').associate { l -> val f = l.split('\t'); f[0] to Baris(f[1].toDouble(), f[2].trim().split(' ').map { it.toDouble() }.toDoubleArray()) }
    }
    /** Peluang (0..1) menurut regresi logistik. */
    fun peluang(nama: String, x: DoubleArray): Double { val b = isi.getValue(nama); require(b.bobot.size == x.size); var z = b.geser; for (i in x.indices) z += b.bobot[i] * x[i]; return 1 / (1 + Math.exp(-z)) }
}

/**
 * Sistem cerdas: memadukan dua pencari dan dua pembaca menjadi bagian-bagian tulisan yang siap disentuh, tanpa perlu tahu jenis fotonya.
 * 1. Di tempat dua pencari menemukan kotak yang berbeda, dipakai yang bacaannya lebih meyakinkan.
 * 2. Huruf yang dibaca berbeda ditimbang; yang sama digembok.
 * 3. Kamus menjadi wasit untuk huruf yang belum digembok.
 * 4. Tiap pasang baris berurutan diputuskan: bersambung atau tidak.
 */
class Cerdas(berkas: Berkas, private val huruf: Abjad, private val kamus: Pembetul) {
    private companion object {
        /** Peluang benar yang di bawahnya sebuah huruf diberi tanda "kurang yakin". */
        const val RAGU = .9
        /** Dua pembaca hanya beda dakuten: yang bertitik benar kira-kira tiga dari empat kali di foto uji. */
        const val TITIK = 1.1
        /** Dua kotak dianggap tulisan yang sama kalau bertumpuk lebih dari SENTUH. Kotak lama boleh diganti kalau lebih dari TUTUP bagiannya tercakup. */
        const val SENTUH = .3; const val TUTUP = .7
    }
    private val otak = Otak(berkas)
    private fun d(b: Boolean) = if (b) 1.0 else 0.0
    private fun c(q: Huruf): Char = huruf[q.atas].let { if (it.length == 1) it[0] else '〓' }

    // ---------- 1 dan 2: dua bacaan dipadukan huruf demi huruf

    private fun sejajar(A: List<Huruf>, B: List<Huruf>): List<Pair<Int, Int>> {
        val n = A.size; val m = B.size; val D = Array(n + 1) { DoubleArray(m + 1) }
        for (i in 0..n) D[i][0] = i.toDouble(); for (j in 0..m) D[0][j] = j.toDouble()
        val C = Array(n) { i -> DoubleArray(m) { j -> val a = A[i]; val b = B[j]; (if (a.atas == b.atas) 0.0 else if (a.atas in b.k || b.atas in a.k) .55 else 1.0) + minOf(.6, abs(a.x - b.x) * 3) } }
        for (i in 1..n) for (j in 1..m) D[i][j] = minOf(D[i - 1][j] + 1, D[i][j - 1] + 1, D[i - 1][j - 1] + C[i - 1][j - 1])
        val o = ArrayList<Pair<Int, Int>>(); var i = n; var j = m
        while (i > 0 || j > 0) {
            if (i > 0 && j > 0 && abs(D[i][j] - D[i - 1][j - 1] - C[i - 1][j - 1]) < 1e-9) { i--; j--; o.add(i to j) }
            else if (i > 0 && abs(D[i][j] - D[i - 1][j] - 1) < 1e-9) { i--; o.add(i to -1) } else { j--; o.add(-1 to j) }
        }
        o.reverse(); return o
    }

    private fun lt(p: Double): Double { val x = p.coerceIn(.005, .995); return ln(x / (1 - x)) }
    /** Geser sebuah peluang sejauh [d] satuan logit. */
    private fun geser(p: Double, d: Double) = 1 / (1 + Math.exp(-(lt(p) + d)))
    private fun kedua(q: Huruf): Double { var a = 0f; var b = 0f; for (v in q.k.values) if (v > a) { b = a; a = v } else if (v > b) b = v; return b.toDouble() }
    private fun jenis(c: Char) = doubleArrayOf(d(Rupa.simbol(c)), d(Rupa.kanji(c)), d(Rupa.hira(c)), d(Rupa.kata(c) || c == 'ー'), d(Rupa.angka(c)))

    /** Padukan dua bacaan sebuah kotak. Hasilnya disimpan di kotaknya, jadi cukup dihitung sekali. */
    fun padu(k: Kotak): List<Huruf> = k.padu ?: hitungPadu(k).also { k.padu = it }
    private fun hitungPadu(x: Kotak): List<Huruf> {
        val A = x.u; val B = x.b; if (A.isEmpty() || B.isEmpty()) { x.sama = 0; return B.ifEmpty { A } }
        val J = sejajar(A, B); val tebal = ln(maxOf(4.0, x.rupa.tipis)) - 3.5; val tegak = d(x.rupa.tegak); val ya = lt(Pembaca.yakin(A)); val yb = lt(Pembaca.yakin(B)); val n = ln1p(maxOf(A.size, B.size).toDouble())
        val sama = J.count { (i, j) -> i >= 0 && j >= 0 && A[i].atas == B[j].atas }; x.sama = sama; val sepakat = sama.toDouble() / J.size; val baru = d(x.baru); val o = ArrayList<Huruf>(J.size)
        for ((z, p) in J.withIndex()) {
            val (i, j) = p
            if (i < 0 || j < 0) {
                val q = if (i >= 0) A[i] else B[j]; val dariB = i < 0
                val w = otak.peluang("satu", doubleArrayOf(lt(q.puncak.toDouble()), d(dariB), tegak, if (dariB) yb else ya, if (dariB) ya else yb, n, tebal, *jenis(c(q)), sepakat, d(z == 0 || z == J.size - 1), baru))
                if (w >= .5) o.add(Huruf(q.k, q.x, false, w)); continue
            }
            val a = A[i]; val b = B[j]; val k = LinkedHashMap<Int, Float>(); val letak = (a.x + b.x) / 2
            if (a.atas == b.atas) { for (q in listOf(a, b)) for ((h, v) in q.k) k[h] = (k[h] ?: 0f) + v / 2; o.add(Huruf(k, letak, true, .5)); continue }
            val pa = a.puncak.toDouble(); val pb = b.puncak.toDouble(); val ta = jenis(c(a)); val tb = jenis(c(b)); val ciri = DoubleArray(23)
            doubleArrayOf(lt(pa), lt(pb), pa - kedua(a), pb - kedua(b), (b.k[a.atas] ?: 0f).toDouble(), (a.k[b.atas] ?: 0f).toDouble(), tegak, ya, yb, n, tebal).copyInto(ciri)
            for (t in 0..4) { ciri[11 + 2 * t] = ta[t]; ciri[12 + 2 * t] = tb[t] }; ciri[21] = sepakat; ciri[22] = baru
            // Kalau bedanya hanya dakuten (か dan が), titiknya lebih sering terlewat daripada terlihat padahal tidak ada.
            val w = otak.peluang("beda", ciri).let { p -> when (Kana.bertitik(c(b)) to Kana.bertitik(c(a))) { c(a) to null -> geser(p, TITIK); null to c(b) -> geser(p, -TITIK); else -> p } }
            for ((q, u) in listOf(a to 1 - w, b to w)) { val m = q.puncak; for ((h, v) in q.k) k[h] = (k[h] ?: 0f) + (u * v / m * .98).toFloat() }
            o.add(Huruf(k, letak, false, maxOf(w, 1 - w)))
        }
        return o
    }

    // ---------- 1: pencari mana yang dipercaya di tiap tempat

    private val simpanBahasa = object : LinkedHashMap<String, Double>(256, .75f, true) { override fun removeEldestEntry(e: MutableMap.MutableEntry<String, Double>?) = size > 4000 }
    /** Seberapa masuk akal sebuah bacaan menurut kamus: huruf yang jatuh di dalam kata panjang dihitung, huruf lepas mengurangi. */
    private fun bahasa(u: List<Huruf>): Double {
        if (u.isEmpty()) return 0.0
        return simpanBahasa.getOrPut(u.joinToString("") { huruf[it.atas] }) { kamus.wasit(u.map { Huruf(linkedMapOf(it.atas to 1f), it.x, true) }, .614).sumOf { w -> if (w.length > 1) (if (Rupa.jepang(w[0])) w.length.toDouble() else 0.0) else if (Rupa.jepang(w[0]) && w[0] !in Pemecah.PARTIKEL) -.7 else 0.0 } }
    }
    private fun nilai(x: Kotak): Double = x.nilai ?: hitungNilai(x).also { x.nilai = it }
    private fun hitungNilai(x: Kotak): Double { padu(x); return (listOf(x.u, x.b).sumOf { u -> u.sumOf { it.puncak - .45 } + .5 * bahasa(u) }) / 2 + .5 * x.sama }

    /** Buang kotak yang sebagian besar sudah tertutup kotak lebih besar. */
    private fun saring(l: List<Kotak>): List<Kotak> { val o = ArrayList<Kotak>(); for (x in l.sortedByDescending { Geometri.luas(it.q) }) if (o.all { Geometri.tertutup(x.q, it.q) < .6 }) o.add(x); return o }

    private fun pilih(b: Bacaan): List<Kotak> {
        val s = b.s.filter { it.u.isNotEmpty() || it.b.isNotEmpty() }; val m = b.m.filter { it.u.isNotEmpty() || it.b.isNotEmpty() }; if (m.isEmpty()) return s
        val semua = s + m; val n = s.size; val ortu = IntArray(semua.size) { it }; fun akar(i: Int): Int { var x = i; while (ortu[x] != x) { ortu[x] = ortu[ortu[x]]; x = ortu[x] }; return x }
        for (i in 0 until n) for (j in n until semua.size) if (semua[i].rupa.bertemu(semua[j].rupa) && Geometri.tumpuk(semua[i].q, semua[j].q) > .4) ortu[akar(i)] = akar(j)
        val o = ArrayList<Kotak>()
        for (g in semua.indices.groupBy { akar(it) }.values) {
            val a = g.filter { it < n }.map { semua[it] }; val c = g.filter { it >= n }.map { semua[it] }
            if (a.isEmpty()) o.addAll(c.filter { y -> Pembaca.yakin(y.b) >= .7 && y.b.any { Rupa.jepang(c(it)) } })
            else if (c.isEmpty()) o.addAll(a) else { val r = saring(c); o.addAll(if (r.sumOf { nilai(it) } > a.sumOf { nilai(it) } + .3) r else a) }
        }
        return o
    }

    /** Ada hurufnya yang diberi tanda "kurang yakin". */
    private fun meragukan(k: Kotak) = if (k.b.isEmpty()) k.yakin < Pembaca.AMBANG else yakinHuruf(k).any { it < RAGU }

    /**
     * Masukkan hasil baca ulang sepotong foto ke bacaan yang sudah ada. Tulisan yang terlewat ditambahkan. Bacaan lama hanya diganti
     * kalau memang kurang yakin, tertutup penuh oleh bacaan baru, dan bacaan barunya yakin di semua huruf. Selain itu yang lama tetap:
     * potongan foto sering membelah kata di tepinya, dan belahannya tidak boleh menggantikan kata yang utuh. Huruf lama yang yakin juga
     * harus tetap ada di bacaan barunya, dengan urutan yang sama.
     */
    fun sisipkan(lama: Bacaan, baru: Bacaan): Bacaan {
        val o = pilih(lama).filter { padu(it).isNotEmpty() }; val yakin = o.filter { !meragukan(it) }; val sisa = o.filter { meragukan(it) }
        val n = pilih(baru).filter { y -> padu(y).isNotEmpty() && yakin.none { Geometri.tumpuk(it.q, y.q) > SENTUH } }; val semua = sisa + n
        val ortu = IntArray(semua.size) { it }; fun akar(i: Int): Int { var x = i; while (ortu[x] != x) x = ortu[x]; return x }
        for (i in sisa.indices) for (j in sisa.size until semua.size) if (Geometri.tumpuk(semua[i].q, semua[j].q) > SENTUH) ortu[akar(i)] = akar(j)
        val buang = HashSet<Kotak>(); val tambah = ArrayList<Kotak>()
        for (g in semua.indices.groupBy { akar(it) }.values) {
            val a = g.filter { it < sisa.size }.map { semua[it] }; val c = g.filter { it >= sisa.size }.map { semua[it] }; if (c.isEmpty()) continue
            fun huruf(l: List<Kotak>) = l.sumOf { padu(it).size }
            fun urut(l: List<Kotak>) = l.sortedBy { x -> if (x.rupa.tegak) -x.rupa.c[0] * 4 + x.rupa.c[1] else x.rupa.c[1] * 4 + x.rupa.c[0] }
            fun terjaga(): Boolean { var i = 0; val t = urut(c).flatMap { padu(it) }.map { it.atas }; return urut(a).flatMap { x -> val y = yakinHuruf(x); padu(x).filterIndexed { j, _ -> y[j] >= RAGU } }.all { h -> while (i < t.size && t[i] != h.atas) i++; i++ < t.size } }
            if (a.isEmpty() || a.all { x -> c.sumOf { Geometri.tertutup(x.q, it.q) } > TUTUP } && huruf(c) >= huruf(a) && c.none { meragukan(it) || it.belah } && terjaga()) { buang.addAll(a); tambah.addAll(c) }
        }
        return Bacaan(o.filter { it !in buang } + tambah)
    }

    // ---------- 4: baris yang bersambung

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
            val r = x.rupa; val u = padu(x); val l = L.lastOrNull(); if (u.isEmpty()) continue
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
            otak.peluang("sambung", doubleArrayOf(
                d(tegak), minOf(1.5, abs(ln(l.t / m.t))), (jarak(l, m) / th).coerceIn(-1.0, 3.0), minOf(3.0, abs(l.a[t] - m.a[t]) / th), penuh, (m.b[t] - A) / pj, ln1p(u.length.toDouble()), ln1p(v.length.toDouble()), porsi(u, Rupa::hira), porsi(v, Rupa::hira),
                d(Rupa.hira(u.last())), d(Rupa.hira(v[0])), d(u.last() in "。！？!?♪」』)）"), d(v[0] in "・●○◆◇■□※★☆①②③④⑤⑥◎▶▲-－"), porsi(u, Rupa::latin), porsi(v, Rupa::latin), d(lintas), ln1p(L.size.toDouble()), ln1p(rataN), hiraBlok,
                porsi(u, ::nomor), porsi(v, ::nomor), ragamTebal, d(Rupa.kanji(u.last()) && Rupa.kanji(v[0])), if (L.size > 2) rataUjung else 0.0, rataAwal, ragamSpasi, if (penuh > .85) minOf(1.0, u.length / 9.0) else 0.0, d(maxOf(u.length, v.length) <= 4), yakin))
        }
        val r = p.average(); return DoubleArray(p.size) { .5 * p[it] + .5 * r }
    }

    // ---------- tanda "kurang yakin"

    /** Peluang tiap huruf sebuah kotak benar. */
    private fun yakinHuruf(x: Kotak): DoubleArray = x.tanda ?: run {
        val U = padu(x); val W = kamus.wasit(U); val n = U.size; val t = W.joinToString(""); val panjang = W.flatMap { w -> List(w.length) { w.length } }; val P = U.map { it.puncak.toDouble() }; val g = U.map { d(it.gembok) }; val r = x.rupa; val ya = Pembaca.yakin(x.u); val yb = Pembaca.yakin(x.b); val gr = g.average(); val pr = P.average(); val tebal = ln(maxOf(4.0, r.tipis)) - 3.5
        DoubleArray(n) { i ->
            val q = U[i]; val c = t[i].toString(); val a = maxOf(0, i - 1); val z = minOf(n, i + 2)
            otak.peluang("tanda", doubleArrayOf(g[i], if (q.gembok) 1.0 else q.bobot, P[i], P[i] - kedua(q), q.k.entries.filter { kamus.baku(it.key) == c }.maxOfOrNull { it.value.toDouble() } ?: 0.0, d(c != kamus.baku(q.atas)), d(panjang[i] > 1), minOf(panjang[i], 5) / 5.0, 0.0, gr, pr, P.subList(a, z).min(), minOf(n, 12) / 12.0, tebal,
                d(Rupa.kanji(c[0])), d(Rupa.hira(c[0])), d(Rupa.kata(c[0])), d(r.tegak), g.subList(a, z).average(), ya, yb))
        }
    }.also { x.tanda = it }

    // ---------- perakitan

    private fun letak(k: Kotak, denganTanda: Boolean): List<Letak> {
        val u = padu(k); val x = u.map { it.x }; val n = x.size; val j = if (n > 1) (x.last() - x[0]) / (n - 1) else 1.0; val y = if (denganTanda && k.b.isNotEmpty()) yakinHuruf(k) else null
        return List(n) { i -> Letak(k, if (i == 0) (if (n > 1) maxOf(0.0, x[0] - j * .6) else 0.0) else (x[i - 1] + x[i]) / 2, if (i == n - 1) (if (n > 1) minOf(1.0, x[i] + j * .6) else 1.0) else (x[i] + x[i + 1]) / 2, u[i].puncak.toDouble(), y != null && y[i] < RAGU) }
    }

    /**
     * Rakit bacaan menjadi bagian-bagian tulisan. [manga]: semua baris dalam satu balon dianggap bersambung.
     * [selesai]: hitung juga tanda kurang yakin (tidak perlu untuk hasil sementara).
     */
    fun rakit(b: Bacaan, manga: Boolean = false, selesai: Boolean = true): List<Bagian> {
        val S = pilih(b).filter { padu(it).isNotEmpty() }; val o = ArrayList<Bagian>()
        fun teks(u: List<Huruf>) = Rupa.kembaran(kamus.wasit(u).joinToString(""))
        for (g in blok(S)) {
            val L = lajur(g.i.map { S[it] }, g.tegak); val p = sambung(L, g.tegak); val r = ArrayList<ArrayList<Lajur>>()
            for ((i, l) in L.withIndex()) if (i > 0 && (manga || p[i - 1] > .5)) r.last().add(l) else r.add(arrayListOf(l))
            for (l in r) o.add(Bagian(l.joinToString("") { teks(it.u) }, l.flatMap { it.kotak.flatMap { k -> letak(k, selesai) } }, l.map { it.u.size }, g.tegak, l.flatMap { it.kotak }))
            // Furigana biasanya kana semua. Yang berkanji lebih mungkin tulisan kecil biasa.
            for (i in g.furi) { val t = teks(padu(S[i])); o.add(Bagian(t, letak(S[i], selesai), listOf(t.length), g.tegak, listOf(S[i]), kecil = t.none { Rupa.kanji(it) })) }
        }
        return o
    }
}
