package id.my.philiaspace.philook.inti

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/**
 * Satu huruf yang terbaca: kandidat beserta peluangnya, dan letaknya (0..1) sepanjang arah baca.
 * Setelah dua pembaca dipadukan: [gembok] = keduanya sepakat, [bobot] = seberapa berat pembaca yang menang.
 */
class Huruf(val k: LinkedHashMap<Int, Float>, var x: Double, val gembok: Boolean = false, val bobot: Double = .5) {
    val puncak get() = k.values.maxOrNull() ?: 0f
    /** Nomor huruf dengan peluang tertinggi. */
    val atas = k.entries.maxByOrNull { it.value }?.key ?: 0
    fun di(x: Double) = Huruf(k, x, gembok, bobot)
    /** Enam kandidat teratas saja. */
    fun ringkas(): Huruf { val b = k.entries.sortedByDescending { it.value }.take(6); val s = b.filter { it.value > .004f }.ifEmpty { b.take(1) }; return Huruf(LinkedHashMap<Int, Float>().apply { for ((i, v) in s) put(i, v) }, x, gembok, bobot) }
}

/** Daftar semua huruf yang dikenal para pembaca. Huruf baru dari pembaca lain ditambahkan di belakang. */
class Abjad(awal: List<String>) {
    private val isi = ArrayList(awal); private val nomor = HashMap<String, Int>().apply { awal.forEachIndexed { i, s -> putIfAbsent(s, i) } }
    @Synchronized operator fun get(i: Int): String = isi[i]
    @Synchronized fun nomor(s: String): Int = nomor.getOrPut(s) { isi.add(s); isi.size - 1 }
}

/** Penghubung ke model-model pembaca foto. Tiap model baru dimuat saat pertama dipakai. */
class Mesin(private val berkas: Berkas, private val utas: Int = 4, private val gudang: Gudang? = null) {
    private val env = OrtEnvironment.getEnvironment()
    val huruf: Abjad
    /** Pengganti tiap huruf: dirinya sendiri, huruf Jepang padanannya, atau -1 kalau dibuang. */
    private val peta: IntArray
    private val peta2 by lazy { val l = teks("huruf-kedua").split('\n'); IntArray(l.size) { i -> l[i].let { if (it == "x") -1 else if (it.startsWith("+")) huruf.nomor(it.substring(1)) else it.toInt() } } }

    init {
        val l = teks("huruf").split('\n'); huruf = Abjad(l.map { it.substringBefore('\t') })
        peta = IntArray(l.size) { i -> l[i].substringAfter('\t').let { if (it.isEmpty()) i else if (it == "x") -1 else it.toInt() } }
    }
    private fun teks(nama: String): String { val b = berkas.buka("model/$nama.txt"); val s = ByteArray(b.remaining()); b.get(s); return String(s, Charsets.UTF_8) }

    private fun sesi(nama: String): OrtSession = OrtSession.SessionOptions().use { o ->
        o.setIntraOpNumThreads(utas); o.setInterOpNumThreads(1); o.addConfigEntry("session.intra_op.allow_spinning", "0")
        // Tanpa ini tiap model menyimpan ruang kerja terbesarnya masing-masing: memori puncaknya hampir dua kali lipat, padahal tidak lebih cepat.
        o.setCPUArenaAllocator(false); o.setMemoryPatternOptimization(false)
        env.createSession(gudang?.buka(nama) ?: berkas.buka("model/$nama.onnx"), o)
    }
    private val pencari by lazy { sesi("cari") }
    private val pencari2 by lazy { sesi("cari-kedua") }
    private val cepat by lazy { sesi("baca") }
    private val teliti by lazy { sesi("baca-teliti") }
    private val kedua by lazy { sesi("baca-kedua") }
    /** Muat model yang pasti dipakai lebih awal supaya foto pertama tidak menunggu. */
    fun panaskan(denganKedua: Boolean = false) { pencari; cepat; if (denganKedua) { kedua; pencari2; peta2 } }

    /** Model tambahan yang bisa diunduh dan dihapus, jadi bisa dilepas lagi dari ingatan. */
    private val tambahan = HashMap<String, OrtSession>()
    @Synchronized private fun tambahan(nama: String) = tambahan.getOrPut(nama) { sesi(nama) }
    @Synchronized fun lepas(nama: String) { tambahan.remove(nama)?.close() }

    @Volatile var hitungBaca = 0; private set
    @Volatile var hitungTeliti = 0; private set

    private fun ruang(n: Int): FloatBuffer = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    class Letak(val q: FloatArray, val nilai: Float)

    /** Pencari kedua: dilatih dengan halaman komik, jadi lebih jeli untuk tulisan tegak, kecil, dan bergaya. */
    fun letakKedua(im: Citra, sisi: Int = 1280) = letak(im, sisi, ambang = .15f, batas = .25f, mekar = 1.5, lebar = .0, s = pencari2)

    /** Cari letak tulisan. `sisi` = ukuran sisi terpanjang yang dilihat model. */
    fun letak(im: Citra, sisi: Int, naik: Double = 2.0, ambang: Float = .2f, batas: Float = .45f, mekar: Double = 1.4, lebar: Double = .2, s: OrtSession = pencari): List<Letak> {
        val r = minOf(naik, sisi.toDouble() / maxOf(im.h, im.w)); val H = maxOf(32, Math.rint(im.h * r / 32).toInt() * 32); val W = maxOf(32, Math.rint(im.w * r / 32).toInt() * 32)
        val k = im.ubah(W, H, if (r < 1) Citra.Cara.LUAS else Citra.Cara.KUBIK); val n = W * H; val x = ruang(3 * n); val a = FloatArray(n)
        for (c in 0..2) { val t = FloatArray(256) { (it / 255f - RATA[c]) / SIMPANG[c] }; var i = c; for (j in 0 until n) { a[j] = t[k.d[i].toInt() and 255]; i += 3 }; x.put(a) }
        (x as java.nio.Buffer).rewind()
        val p = FloatArray(n)
        OnnxTensor.createTensor(env, x, longArrayOf(1, 3, H.toLong(), W.toLong())).use { t -> s.run(mapOf(s.inputNames.first() to t)).use { (it[0] as OnnxTensor).floatBuffer.get(p) } }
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
        val w = minOf(3200, maxOf(8, Math.ceil(48.0 * g.w / g.h).toInt())); return baca(g, w, maxOf(320, (w + 7) / 8 * 8), if (telitiSekali) teliti else cepat, peta)
    }
    /** Pembaca kedua. Potongan tegak diputar dulu, karena begitulah model ini dilatih. */
    fun bacaKedua(c: Citra): List<Huruf> {
        val g = if (c.h > c.w) c.putar() else c; val w = Math.rint(48.0 * g.w / g.h).toInt().coerceIn(16, 3200); return baca(g, w, w, kedua, peta2).map { it.ringkas() }
    }

    private fun baca(g: Citra, w: Int, mw: Int, s: OrtSession, peta: IntArray): List<Huruf> {
        val k = g.ubah(w, 48, if (g.h > 48) Citra.Cara.LUAS else Citra.Cara.KUBIK); val x = ruang(3 * 48 * mw); val a = FloatArray(mw)
        for (c in 0..2) for (y in 0 until 48) { var i = y * w * 3 + c; for (j in 0 until w) { a[j] = ((k.d[i].toInt() and 255) / 255f - .5f) / .5f; i += 3 }; java.util.Arrays.fill(a, w, mw, 0f); x.put(a) }
        (x as java.nio.Buffer).rewind()
        return OnnxTensor.createTensor(env, x, longArrayOf(1, 3, 48, mw.toLong())).use { t -> s.run(mapOf(s.inputNames.first() to t)).use { r ->
            val o = r[0] as OnnxTensor; val T = o.info.shape[1].toInt(); val C = o.info.shape[2].toInt(); val f = o.floatBuffer; val b = FloatArray(C)
            urai(maxOf(1, minOf(T, Math.ceil(T.toDouble() * w / mw).toInt() + 1)), peta) { (f as java.nio.Buffer).position(it * C); f.get(b); b }
        } }
    }

    /** Kelompokkan langkah waktu menjadi huruf; tiap huruf menyimpan semua kandidat Jepangnya. */
    private fun urai(T: Int, peta: IntArray, langkah: (Int) -> FloatArray): List<Huruf> {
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

    /** Satu huruf dari pembaca balon: letaknya (0..1) di dalam potongan: kiri, atas, kanan, bawah. */
    class HurufBalon(val c: String, val yakin: Double, val kotak: DoubleArray)
    private val hurufBalon by lazy { val v = teks("huruf-balon").split('\n'); v + List(6818 - v.size) { "" } + listOf('!', '?').let { l -> l.flatMap { a -> l.map { b -> "$a$b" } } + l.flatMap { a -> l.flatMap { b -> l.map { c -> "$a$b$c" } } } } }

    /** Baca satu balon atau paragraf utuh sekaligus, hurufnya sudah urut baca. [nama]: balon atau balon-presisi. */
    fun balon(im: Citra, nama: String): List<HurufBalon> {
        var lo = 1e-4; var hi = 1000.0; fun petak(n: Int, k: Double) = Math.ceil(n * k / 14).toInt()
        repeat(50) { val k = (lo + hi) / 2; if (petak(im.h, k).toLong() * petak(im.w, k) <= 256) lo = k else hi = k }
        val r = lo * 16 / 14; val W = petak(im.w, lo) * 16; val H = petak(im.h, lo) * 16; val w = Math.rint(im.w * r).toInt().coerceIn(1, W); val h = Math.rint(im.h * r).toInt().coerceIn(1, H); val k = im.ubah(w, h, Citra.Cara.HALUS)
        // Sisa ruangnya diisi warna tepi yang paling sering, supaya tidak terlihat seperti garis balon.
        val latar = FloatArray(3) { c -> val v = IntArray(2 * (w + h)); var n = 0; for (x in 0 until w) { v[n++] = k.d[x * 3 + c].toInt() and 255; v[n++] = k.d[((h - 1) * w + x) * 3 + c].toInt() and 255 }; for (y in 0 until h) { v[n++] = k.d[y * w * 3 + c].toInt() and 255; v[n++] = k.d[(y * w + w - 1) * 3 + c].toInt() and 255 }; v.sort(); ((v[(n - 1) / 2] + v[n / 2]) / 2).toFloat() }
        val x = ruang(3 * H * W); val a = FloatArray(W)
        for (c in 2 downTo 0) for (y in 0 until H) { java.util.Arrays.fill(a, latar[c]); if (y < h) { var i = y * w * 3 + c; for (j in 0 until w) { a[j] = (k.d[i].toInt() and 255).toFloat(); i += 3 } }; x.put(a) }
        (x as java.nio.Buffer).rewind(); val s = tambahan(nama)
        return OnnxTensor.createTensor(env, x, longArrayOf(1, 3, H.toLong(), W.toLong())).use { t -> s.run(mapOf(s.inputNames.first() to t)).use { o ->
            val b = (o["boxes"].get() as OnnxTensor).floatBuffer; val p = (o["scores"].get() as OnnxTensor).floatBuffer; val id = (o["ids"].get() as OnnxTensor).longBuffer; val u = (o["order"].get() as OnnxTensor).longBuffer
            List(u.remaining()) { n -> val j = u[n].toInt(); HurufBalon(hurufBalon.getOrElse(id[j].toInt()) { "" }, p[j].toDouble(), DoubleArray(4) { (b[j * 4 + it] / (if (it % 2 == 0) w else h)).toDouble() }) }
        } }
    }

    private val hurufKuno by lazy { teks("huruf-kuno").let { t -> IntArray(t.length) { huruf.nomor(t[it].toString()) } } }
    /** Pembaca naskah kuno (kuzushiji): satu baris per potongan. */
    fun kuno(c: Citra): List<Huruf> {
        val k = (if (c.h > c.w * .8) c.putar() else c).ubah(384, 32, Citra.Cara.LURUS); val x = ruang(3 * 32 * 384)
        for (z in 2 downTo 0) for (i in 0 until 32 * 384) x.put((k.d[i * 3 + z].toInt() and 255) / 127.5f - 1)
        (x as java.nio.Buffer).rewind(); val s = tambahan("kuno")
        return OnnxTensor.createTensor(env, x, longArrayOf(1, 3, 32, 384)).use { t -> s.run(mapOf(s.inputNames.first() to t)).use { r ->
            val o = r[0] as OnnxTensor; val T = o.info.shape[1].toInt(); val C = o.info.shape[2].toInt(); val f = o.floatBuffer; val b = FloatArray(C); val i = ArrayList<Int>(); val p = ArrayList<Float>()
            for (n in 0 until T) { (f as java.nio.Buffer).position(n * C); f.get(b); var m = 0; for (j in 1 until C) if (b[j] > b[m]) m = j; if (m == 0) break; var z = 0.0; for (v in b) z += Math.exp((v - b[m]).toDouble()); i.add(m); p.add((1 / z).toFloat()) }
            List(i.size) { n -> Huruf(linkedMapOf(hurufKuno[i[n] - 1] to p[n]), (n + .5) / i.size) }
        } }
    }

    companion object {
        private val RATA = floatArrayOf(.485f, .456f, .406f)
        private val SIMPANG = floatArrayOf(.229f, .224f, .225f)
    }
}
