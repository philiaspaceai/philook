package id.kamusjepang.philook.inti

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot

/** Satu kotak tulisan yang sudah terbaca. arah: 0 mendatar, 1 tegak, 2 terbalik. */
class Kotak(val q: FloatArray, val u: List<Huruf>, val arah: Int, val teliti: Boolean) {
    val mutu = Pembaca.mutu(u)
    val yakin = Pembaca.yakin(u)
}

/** Alur baca foto: cari letak, luruskan, coba beberapa arah, baca, lalu pilih hasil terbaik. */
class Pembaca(private val mesin: Mesin) {
    companion object {
        fun mutu(u: List<Huruf>) = if (u.isEmpty()) -9.0 else u.sumOf { it.puncak - .45 }
        fun yakin(u: List<Huruf>) = if (u.isEmpty()) 0.0 else u.sumOf { it.puncak.toDouble() } / u.size
        const val AMBANG = .93
    }

    /** Potongan tegak dipotong per huruf lalu dijejerkan mendatar dengan huruf tetap berdiri. */
    private fun tegakkan(c: Citra, u: List<Huruf>): Citra? {
        if (u.size < 2) return null
        val h = c.h; val w = c.w; val x = u.map { it.x * h }; val b = ArrayList<Double>()
        b.add(maxOf(0.0, x[0] - (x[1] - x[0]) * .55)); for (i in 1 until x.size) b.add((x[i - 1] + x[i]) / 2); b.add(minOf(h.toDouble(), x.last() + (x.last() - x[x.size - 2]) * .55))
        val o = ArrayList<Citra>()
        for (i in 0 until b.size - 1) {
            val a = b[i].toInt(); var k = c.kotak(0, a, w, maxOf(a + 2, b[i + 1].toInt())); val t = maxOf(k.h, (w * .6).toInt())
            if (k.h < t) k = k.tepi((t - k.h) / 2, (t - k.h + 1) / 2)
            o.add(k.ubah(maxOf(4, (w * minOf(w.toDouble() / k.h, 1.25)).toInt()), w, Citra.Cara.LURUS))
        }
        return Citra.jejer(o)
    }

    private fun satu(c: Citra, teliti: Boolean): Pair<List<Huruf>, Int> {
        val h = c.h; val w = c.w; val r = h.toDouble() / w; val calon = ArrayList<Pair<List<Huruf>, Int>>()
        if (r >= 1.15) { // tegak, atau beberapa huruf bertumpuk
            val u = mesin.baca(c.putar(), teliti); calon.add(u to 1)
            if (u.isNotEmpty()) tegakkan(c, u)?.let { v -> val u2 = mesin.baca(v, teliti); if (u2.isNotEmpty()) calon.add(u2.map { it.di(u[minOf(u.size - 1, (it.x * u.size).toInt())].x) } to 1) }
            if (r < 2.2) calon.add(mesin.baca(c, teliti) to 0)
        } else {
            val u = mesin.baca(c, teliti); calon.add(u to 0)
            if (yakin(u) < .6 && r < .8 && minOf(h, w) > 14) calon.add(mesin.baca(c.balik(), teliti) to 2)
        }
        if (r >= .7 && r < 3.4 && minOf(h, w) > 12 && calon.maxOf { yakin(it.first) } < .92) for (k in 2..4) if (h.toDouble() / k / w in .36..1.25) {
            val v = mesin.baca(Citra.jejer((0 until k).map { i -> c.kotak(0, i * h / k, w, (i + 1) * h / k).ubah(maxOf(1, (w * .95).toInt()), w, Citra.Cara.LURUS) }), teliti)
            if (v.size == k) calon.add(v.mapIndexed { i, q -> q.di((i + .5) / k) } to 1)
        }
        return calon.maxByOrNull { mutu(it.first) + if (it.second < 2) .15 else -.3 }!!
    }

    private fun baca(im: Citra, q: FloatArray, teliti: Boolean): Kotak? {
        val (u, a) = satu(im.potong(q), teliti); return if (u.isEmpty()) null else Kotak(q, u, a, teliti)
    }

    /** Baca foto bertahap. `lapor` dipanggil tiap ada kemajuan supaya hasil pertama cepat terlihat. `batal` diperiksa di sela pekerjaan. */
    fun foto(im: Citra, ukuran: List<Int> = listOf(800, 1600), teliti: Boolean = true, batal: () -> Boolean = { false }, lapor: (List<Kotak>, Double) -> Unit = { _, _ -> }): List<Kotak> {
        var s = ArrayList<Kotak>(); var pasti = emptyList<Kotak>()
        for ((n, uk) in ukuran.withIndex()) {
            val l = mesin.letak(im, uk); if (batal()) return pasti
            // Yang sudah terbaca yakin di ukuran sebelumnya dengan letak yang sama tidak perlu dibaca lagi.
            val perlu = l.filter { x -> s.none { it.yakin >= AMBANG && mirip(it.q, x.q) } }
            for ((i, x) in perlu.withIndex()) {
                if (batal()) return pasti
                baca(im, x.q, false)?.let { s.add(it) }
                if (i % 12 == 11) { pasti = pilih(s.filter { it.yakin >= .3 }); lapor(pasti, (n + (i + 1.0) / perlu.size) / (ukuran.size + 1)) }
            }
            pasti = pilih(s.filter { it.yakin >= .3 }); lapor(pasti, (n + 1.0) / (ukuran.size + 1))
        }
        if (teliti) {
            val ragu = s.withIndex().filter { it.value.yakin < AMBANG }.sortedByDescending { it.value.yakin }; val baru = ArrayList(s)
            for ((n, r) in ragu.withIndex()) {
                if (batal()) return pasti
                val v = baca(im, r.value.q, true); if (v != null && v.mutu >= r.value.mutu - .1 * r.value.u.size) baru[r.index] = v
                if (n % 6 == 5) { pasti = pilih(baru.filter { it.yakin >= .3 }); lapor(pasti, (ukuran.size + (n + 1.0) / ragu.size) / (ukuran.size + 1)) }
            }
            s = baru
        }
        pasti = pilih(s.filter { it.yakin >= .3 }); lapor(pasti, 1.0); return pasti
    }

    private fun mirip(a: FloatArray, b: FloatArray): Boolean { val i = Geometri.irisan(a, b); return i / (Geometri.luas(a) + Geometri.luas(b) - i) > .8 }

    /** Kotak bertumpuk: kotak besar menang hanya kalau lebih baik daripada gabungan kotak kecil di dalamnya. */
    fun pilih(s: List<Kotak>): List<Kotak> {
        val a = s.sortedByDescending { Geometri.luas(it.q) }.toMutableList(); val o = ArrayList<Kotak>()
        while (a.isNotEmpty()) {
            val x = a.removeAt(0); val i = a.filter { Geometri.tumpuk(x.q, it.q) >= .5 }; if (i.isEmpty()) { o.add(x); continue }
            val p = ArrayList<Kotak>(); for (y in i.sortedByDescending { it.mutu }) if (p.all { Geometri.tumpuk(y.q, it.q) < .45 }) p.add(y)
            if (x.mutu >= p.sumOf { maxOf(0.0, it.mutu) } - .05) { o.add(x); a.removeAll(i.toSet()) }
        }
        return o
    }

    /** Sambung kotak yang jelas satu baris: 調|剤|薬局 ke bawah, atau 日 本 橋 ke samping. */
    fun rantai(s: List<Kotak>): List<List<Kotak>> {
        class B(val x: Kotak) {
            val cx = (x.q[0] + x.q[2] + x.q[4] + x.q[6]) / 4.0; val cy = (x.q[1] + x.q[3] + x.q[5] + x.q[7]) / 4.0
            val w = hypot((x.q[0] - x.q[2]).toDouble(), (x.q[1] - x.q[3]).toDouble()); val h = hypot((x.q[0] - x.q[6]).toDouble(), (x.q[1] - x.q[7]).toDouble()); val n = x.u.size
            val tegak = x.arah == 1 || (n == 1 && h > .4 * w)
        }
        val b = s.map { B(it) }; val o = ArrayList<List<Kotak>>()
        for (tegak in listOf(true, false)) {
            val g = b.filter { if (tegak) it.tegak else it.x.arah == 0 }.sortedBy { if (tegak) it.cy else it.cx }; val lanjut = HashMap<Int, Int>(); val pakai = HashSet<Int>()
            for (i in g.indices) {
                var best = -1; var jr = 0.0; val a = g[i]
                for (j in i + 1 until g.size) {
                    if (j in pakai) continue; val c = g[j]; val p = if (tegak) a.w to c.w else a.h to c.h; val kecil = minOf(p.first, p.second); val besar = maxOf(p.first, p.second)
                    val dx = if (tegak) abs(a.cx - c.cx) else abs(a.cy - c.cy); val gap = if (tegak) (c.cy - c.h / 2) - (a.cy + a.h / 2) else (c.cx - c.w / 2) - (a.cx + a.w / 2)
                    if (besar / kecil < 1.5 && dx < .3 * kecil && gap > -.35 * kecil && gap < (if (minOf(a.n, c.n) <= 2 && !tegak) 1.3 else .7) * kecil && (best < 0 || gap < jr)) { best = j; jr = gap }
                }
                if (best >= 0) { lanjut[i] = best; pakai.add(best) }
            }
            for (i in g.indices) if (i !in pakai && i in lanjut) { val r = arrayListOf(g[i].x); var k = i; while (k in lanjut) { k = lanjut.getValue(k); r.add(g[k].x) }; o.add(r) }
        }
        return o
    }

    /** Baris untuk ditampilkan: tiap kotak dipakai sekali. */
    fun baris(s: List<Kotak>): List<List<Kotak>> {
        val pakai = java.util.Collections.newSetFromMap(java.util.IdentityHashMap<Kotak, Boolean>()); val o = ArrayList<List<Kotak>>()
        for (r in rantai(s).sortedByDescending { it.size }) if (r.none { it in pakai }) { o.add(r); pakai.addAll(r) }
        return o + s.filter { it !in pakai }.map { listOf(it) }
    }
}

/** Satu kata di foto, lengkap dengan letaknya (satuan piksel foto). */
class KataFoto(val q: List<FloatArray>, val teks: String, val sisa: String, val temuan: Temuan, val yakin: Double, val kecil: Boolean, val label: String? = null)

/** Dari kotak tulisan menjadi kata kamus yang bisa disentuh. */
class PembacaKata(private val pembaca: Pembaca, private val pembetul: Pembetul, private val pemecah: Pemecah) {
    private class Letak(val k: Kotak, val a: Double, val b: Double, val yakin: Double)

    fun benahi(b: List<Kotak>) = pembetul.benahi(b.flatMap { it.u }).joinToString("")
    /** Teks tiap baris, untuk uji dan untuk disalin. */
    fun teks(s: List<Kotak>) = pembaca.baris(s).map { benahi(it) }

    fun kata(s: List<Kotak>): List<KataFoto> {
        val o = ArrayList<KataFoto>()
        for (b in pembaca.baris(s)) {
            val u = b.flatMap { it.u }; val t = pembetul.benahi(u).joinToString(""); if (t.length != u.size || t.none { Kana.jepang(it) }) continue
            val l = ArrayList<Letak>(u.size)
            for (k in b) {
                val x = k.u.map { it.x }; val n = x.size; val d = if (n > 1) (x.last() - x[0]) / (n - 1) else 1.0
                for (i in 0 until n) l.add(Letak(k, if (i == 0) (if (n > 1) maxOf(0.0, x[0] - d * .6) else 0.0) else (x[i - 1] + x[i]) / 2, if (i == n - 1) (if (n > 1) minOf(1.0, x[i] + d * .6) else 1.0) else (x[i] + x[i + 1]) / 2, k.u[i].puncak.toDouble()))
            }
            fun kotak(r: List<Letak>): List<FloatArray> { val q = ArrayList<FloatArray>(); var i = 0; while (i < r.size) { var j = i; while (j + 1 < r.size && r[j + 1].k === r[i].k) j++; q.add(iris(r[i].k, r[i].a, r[j].b)); i = j + 1 }; return q }
            val bilangan = Bilangan.cari(t)
            for (n in bilangan) { val r = l.subList(n.mulai, n.akhir); val h = pemecah.kata(n.satuan) ?: continue; o.add(KataFoto(kotak(r), t.substring(n.mulai, n.akhir), t.substring(n.mulai), h, r.sumOf { it.yakin } / r.size, false, n.label)) }
            for (p in pemecah.pecah(t)) {
                if (bilangan.any { p.mulai < it.akhir && p.akhir > it.mulai }) continue
                val temu = p.temuan.firstOrNull() ?: continue; val r = l.subList(p.mulai, p.akhir); val y = r.sumOf { it.yakin } / r.size
                if (p.akhir - p.mulai == 1 && t.length == 1 && y < .6) continue // satu huruf ragu biasanya bukan tulisan
                o.add(KataFoto(kotak(r), p.teks, t.substring(p.mulai), temu, y, Pemecah.kecil(p.teks)))
            }
        }
        return o
    }

    /** Bagian a..b (0..1) dari sebuah kotak sepanjang arah bacanya. */
    private fun iris(k: Kotak, a: Double, b: Double): FloatArray {
        val q = k.q; fun di(i: Int, j: Int, t: Double) = floatArrayOf((q[i * 2] + (q[j * 2] - q[i * 2]) * t).toFloat(), (q[i * 2 + 1] + (q[j * 2 + 1] - q[i * 2 + 1]) * t).toFloat())
        return when (k.arah) {
            1 -> di(0, 3, a) + di(1, 2, a) + di(1, 2, b) + di(0, 3, b)
            2 -> di(0, 1, 1 - b) + di(0, 1, 1 - a) + di(3, 2, 1 - a) + di(3, 2, 1 - b)
            else -> di(0, 1, a) + di(0, 1, b) + di(3, 2, b) + di(3, 2, a)
        }
    }
}
