package id.kamusjepang.philook.inti

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** Satu huruf yang terbaca: kandidat beserta peluangnya, dan letaknya (0..1) sepanjang arah baca. */
class Huruf(val k: LinkedHashMap<Int, Float>, var x: Double) {
    val puncak get() = k.values.maxOrNull() ?: 0f
    fun di(x: Double) = Huruf(k, x)
}

/** Penghubung ke tiga model PP-OCRv6: pencari letak tulisan, pembaca cepat, dan pembaca teliti. */
class Mesin(private val berkas: Berkas, private val utas: Int = 4) {
    private val env = OrtEnvironment.getEnvironment()
    val huruf: Array<String>
    /** Pengganti tiap huruf: dirinya sendiri, huruf Jepang padanannya, atau -1 kalau dibuang. */
    private val peta: IntArray

    init {
        val b = berkas.buka("model/huruf.txt"); val s = ByteArray(b.remaining()); b.get(s); val l = String(s, Charsets.UTF_8).split('\n')
        huruf = Array(l.size) { l[it].substringBefore('\t') }
        peta = IntArray(l.size) { i -> l[i].substringAfter('\t').let { if (it.isEmpty()) i else if (it == "x") -1 else it.toInt() } }
    }

    private fun sesi(nama: String): OrtSession = OrtSession.SessionOptions().use { o ->
        o.setIntraOpNumThreads(utas); o.setInterOpNumThreads(1); o.addConfigEntry("session.intra_op.allow_spinning", "0")
        env.createSession(berkas.buka("model/$nama.onnx"), o)
    }
    private val pencari by lazy { sesi("cari") }
    private val cepat by lazy { sesi("baca") }
    private val teliti by lazy { sesi("baca-teliti") }
    /** Muat semua model lebih awal supaya foto pertama tidak menunggu. */
    fun panaskan(denganTeliti: Boolean = false) { pencari; cepat; if (denganTeliti) teliti }

    @Volatile var hitungBaca = 0; private set
    @Volatile var hitungTeliti = 0; private set

    private fun ruang(n: Int): FloatBuffer = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    class Letak(val q: FloatArray, val nilai: Float)

    /** Cari letak tulisan. `sisi` = ukuran sisi terpanjang yang dilihat model. */
    fun letak(im: Citra, sisi: Int, naik: Double = 2.0, ambang: Float = .2f, batas: Float = .45f, mekar: Double = 1.4, lebar: Double = .2): List<Letak> {
        val r = minOf(naik, sisi.toDouble() / maxOf(im.h, im.w)); val H = maxOf(32, Math.rint(im.h * r / 32).toInt() * 32); val W = maxOf(32, Math.rint(im.w * r / 32).toInt() * 32)
        val k = im.ubah(W, H, if (r < 1) Citra.Cara.LUAS else Citra.Cara.KUBIK); val n = W * H; val x = ruang(3 * n); val a = FloatArray(n)
        for (c in 0..2) { val t = FloatArray(256) { (it / 255f - RATA[c]) / SIMPANG[c] }; var i = c; for (j in 0 until n) { a[j] = t[k.d[i].toInt() and 255]; i += 3 }; x.put(a) }
        (x as java.nio.Buffer).rewind()
        val p = FloatArray(n)
        OnnxTensor.createTensor(env, x, longArrayOf(1, 3, H.toLong(), W.toLong())).use { t -> pencari.run(mapOf(pencari.inputNames.first() to t)).use { (it[0] as OnnxTensor).floatBuffer.get(p) } }
        return gumpalan(p, W, H, ambang).mapNotNull { titik ->
            val m = Geometri.terkecil(titik); if (minOf(m.a, m.b) < 3) return@mapNotNull null
            val nilai = rata(p, W, H, m); if (nilai < batas) return@mapNotNull null
            val e = m.a * m.b * mekar / (2 * (m.a + m.b)); val f = lebar * (minOf(m.a, m.b) + 2 * e)
            val q = m.sudut(m.a + 2 * e + (if (m.a >= m.b) f else 0.0), m.b + 2 * e + (if (m.b > m.a) f else 0.0))
            for (i in 0 until 4) { q[i * 2] *= im.w.toFloat() / W; q[i * 2 + 1] *= im.h.toFloat() / H }
            Letak(urut(q), nilai)
        }
    }

    /** Gumpalan piksel yang menyambung (8 arah), diwakili ujung kiri dan kanan tiap baris: cukup untuk selubung cembungnya. */
    private fun gumpalan(p: FloatArray, W: Int, H: Int, ambang: Float): List<IntArray> {
        var ry = IntArray(1024); var ra = IntArray(1024); var rz = IntArray(1024); var ortu = IntArray(1024); var n = 0
        fun akar(i: Int): Int { var x = i; while (ortu[x] != x) { ortu[x] = ortu[ortu[x]]; x = ortu[x] }; return x }
        var lalu = 0; var lalu1 = 0
        for (y in 0 until H) {
            val mulai = n; var x = 0; val b = y * W; var j = lalu
            while (x < W) {
                if (p[b + x] <= ambang) { x++; continue }
                val a = x; while (x < W && p[b + x] > ambang) x++
                if (n == ry.size) { ry = ry.copyOf(n * 2); ra = ra.copyOf(n * 2); rz = rz.copyOf(n * 2); ortu = ortu.copyOf(n * 2) }
                ry[n] = y; ra[n] = a; rz[n] = x - 1; ortu[n] = n
                while (j < lalu1 && rz[j] < a - 1) j++
                var k = j; while (k < lalu1 && ra[k] <= x) { val u = akar(k); val v = akar(n); if (u != v) ortu[maxOf(u, v)] = minOf(u, v); k++ }
                n++
            }
            lalu = mulai; lalu1 = n
        }
        val isi = LinkedHashMap<Int, ArrayList<Int>>(); for (i in 0 until n) isi.getOrPut(akar(i)) { ArrayList() }.add(i)
        return isi.values.map { l ->
            val o = ArrayList<Int>(l.size * 4); var i = 0
            while (i < l.size) { val y = ry[l[i]]; var a = ra[l[i]]; var z = rz[l[i]]; i++; while (i < l.size && ry[l[i]] == y) { a = minOf(a, ra[l[i]]); z = maxOf(z, rz[l[i]]); i++ }; o.add(a); o.add(y); if (z != a) { o.add(z); o.add(y) } }
            o.toIntArray()
        }
    }

    private fun rata(p: FloatArray, W: Int, H: Int, m: Geometri.Miring): Float {
        val q = m.sudut(); var x0 = W; var x1 = 0; var y0 = H; var y1 = 0
        for (i in 0 until 4) { x0 = minOf(x0, q[i * 2].toInt()); x1 = maxOf(x1, q[i * 2].toInt() + 1); y0 = minOf(y0, q[i * 2 + 1].toInt()); y1 = maxOf(y1, q[i * 2 + 1].toInt() + 1) }
        var s = 0.0; var n = 0; val ha = m.a / 2 + .5; val hb = m.b / 2 + .5
        for (y in maxOf(0, y0)..minOf(H - 1, y1)) for (x in maxOf(0, x0)..minOf(W - 1, x1)) { val dx = x - m.cx; val dy = y - m.cy; if (Math.abs(dx * m.ux + dy * m.uy) <= ha && Math.abs(-dx * m.uy + dy * m.ux) <= hb) { s += p[y * W + x]; n++ } }
        return if (n == 0) 0f else (s / n).toFloat()
    }

    /** Urutkan sudut: kiri atas, kanan atas, kanan bawah, kiri bawah. */
    private fun urut(q: FloatArray): FloatArray {
        val s = (0..3).sortedBy { q[it * 2] }; val k = s.take(2).sortedBy { q[it * 2 + 1] }; val n = s.drop(2).sortedBy { q[it * 2 + 1] }
        val o = FloatArray(8); listOf(k[0], n[0], n[1], k[1]).forEachIndexed { i, j -> o[i * 2] = q[j * 2]; o[i * 2 + 1] = q[j * 2 + 1] }; return o
    }

    /** Baca satu potongan mendatar. */
    fun baca(g: Citra, telitiSekali: Boolean): List<Huruf> {
        hitungBaca++; if (telitiSekali) hitungTeliti++
        val w = minOf(3200, maxOf(8, Math.ceil(48.0 * g.w / g.h).toInt())); val mw = maxOf(320, (w + 7) / 8 * 8)
        val k = g.ubah(w, 48, if (g.h > 48) Citra.Cara.LUAS else Citra.Cara.KUBIK); val x = ruang(3 * 48 * mw); val a = FloatArray(mw)
        for (c in 0..2) for (y in 0 until 48) { var i = y * w * 3 + c; for (j in 0 until w) { a[j] = ((k.d[i].toInt() and 255) / 255f - .5f) / .5f; i += 3 }; java.util.Arrays.fill(a, w, mw, 0f); x.put(a) }
        (x as java.nio.Buffer).rewind()
        val s = if (telitiSekali) teliti else cepat
        return OnnxTensor.createTensor(env, x, longArrayOf(1, 3, 48, mw.toLong())).use { t -> s.run(mapOf(s.inputNames.first() to t)).use { r ->
            val o = r[0] as OnnxTensor; val T = o.info.shape[1].toInt(); val C = o.info.shape[2].toInt(); val f = o.floatBuffer; val b = FloatArray(C)
            urai(maxOf(1, minOf(T, Math.ceil(T.toDouble() * w / mw).toInt() + 1))) { (f as java.nio.Buffer).position(it * C); f.get(b); b }
        } }
    }

    /** Kelompokkan langkah waktu menjadi huruf; tiap huruf menyimpan semua kandidat Jepangnya. */
    private fun urai(T: Int, langkah: (Int) -> FloatArray): List<Huruf> {
        class Kumpul(val t0: Int, var t1: Int, val k: LinkedHashMap<Int, Float>)
        val o = ArrayList<Kumpul>(); var lalu = 0; val ti = IntArray(12); val tp = FloatArray(12)
        for (t in 0 until T) {
            val p = langkah(t); java.util.Arrays.fill(tp, -1f); var kecil = -1f
            for (i in p.indices) { val v = p[i]; if (v > kecil) { var j = 11; while (j > 0 && tp[j - 1] < v) { tp[j] = tp[j - 1]; ti[j] = ti[j - 1]; j-- }; tp[j] = v; ti[j] = i; kecil = tp[11] } }
            var d = LinkedHashMap<Int, Float>()
            for (j in 0 until 12) { if (tp[j] < 0) break; val m = peta[ti[j]]; if (m >= 0) d[m] = (d[m] ?: 0f) + tp[j] }
            fun puncak() = d.entries.maxByOrNull { it.value }?.key ?: 0
            if (ti[0] != 0 && puncak() == 0) { // huruf asing tanpa padanan: ambil tebakan Jepang terbaik
                val e = LinkedHashMap(d.filterKeys { it != 0 }); d = if (e.isEmpty()) linkedMapOf(0 to 1f) else e
            }
            val b = puncak(); if (b == 0) { lalu = 0; continue }
            val q = if (b == lalu) o.last().also { it.t1 = t } else Kumpul(t, t, LinkedHashMap()).also { o.add(it) }
            for ((i, v) in d) if (i != 0) q.k[i] = maxOf(v, q.k[i] ?: 0f)
            lalu = b
        }
        return o.map { Huruf(it.k, ((it.t0 + it.t1) / 2.0 + .5) / T) }
    }

    companion object {
        private val RATA = floatArrayOf(.485f, .456f, .406f)
        private val SIMPANG = floatArrayOf(.229f, .224f, .225f)
    }
}
