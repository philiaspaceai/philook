package id.my.philiaspace.philook.inti

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.text.Normalizer

/** Satu huruf yang terbaca: calon beserta peluangnya, dan letaknya (0..1) sepanjang arah baca. */
class Huruf(val k: LinkedHashMap<Int, Float>, val x: Double) {
    val puncak = k.values.maxOrNull() ?: 0f
    /** Nomor huruf dengan peluang tertinggi. */
    val atas = k.entries.maxByOrNull { it.value }?.key ?: 0
    fun di(x: Double) = Huruf(k, x)
}

/** Daftar huruf Phigan. Huruf lain (dari pembaca naskah kuno atau kamus) ditambahkan di belakang. */
class Abjad(awal: List<String>) {
    private val isi = ArrayList(awal); private val nomor = HashMap<String, Int>().apply { awal.forEachIndexed { i, s -> putIfAbsent(s, i) } }
    @Synchronized operator fun get(i: Int): String = isi[i]
    @Synchronized fun nomor(s: String): Int = nomor.getOrPut(s) { isi.add(s); isi.size - 1 }
}

/**
 * Penghubung ke model-model pembaca foto: pencari letak, Phigan, dan pembaca naskah kuno. Tiap model baru dimuat saat pertama dipakai.
 * [utas]: paling banyak 4, dan selalu menyisakan satu inti prosesor. Tanpa itu layarnya macet selama fotonya dibaca.
 */
class Mesin(private val berkas: Berkas, val utas: Int = (Runtime.getRuntime().availableProcessors() - 1).coerceIn(1, 4), private val gudang: Gudang? = null) {
    private val env = OrtEnvironment.getEnvironment()
    private fun teks(nama: String): String { val b = berkas.buka("model/$nama.txt"); val s = ByteArray(b.remaining()); b.get(s); return String(s, Charsets.UTF_8) }
    private val phigan = Phigan(env, teks("phigan-huruf")) { sesi(it, 1) } // Phigan hampir tidak jadi lebih cepat kalau satu potongan dikeroyok, jadi beberapa potongan dibaca bersamaan
    val huruf = Abjad(phigan.daftar)

    private fun sesi(nama: String, utas: Int = this.utas): OrtSession = OrtSession.SessionOptions().use { o ->
        o.setIntraOpNumThreads(utas); o.setInterOpNumThreads(1); o.addConfigEntry("session.intra_op.allow_spinning", "0")
        // Tanpa ini tiap model menyimpan ruang kerja terbesarnya masing-masing: memori puncaknya hampir dua kali lipat, padahal tidak lebih cepat.
        o.setCPUArenaAllocator(false); o.setMemoryPatternOptimization(false)
        // Bobot 4 dan 8 bit dibuka sekali saat dimuat. Tanpa ini dibuka ulang di tiap bacaan, dan bacanya dua kali lebih lama.
        o.addConfigEntry("session.disable_quant_qdq", "1")
        env.createSession(gudang?.buka(nama) ?: berkas.buka("model/$nama.onnx"), o)
    }
    private val pencari by lazy { sesi("cari") }
    private val pencariManga by lazy { sesi("cari-manga") }
    /** Muat model yang pasti dipakai lebih awal supaya foto pertama tidak menunggu. */
    fun panaskan() { pencari; phigan.panaskan() }

    /** Model tambahan yang bisa diunduh dan dihapus, jadi bisa dilepas lagi dari ingatan. */
    private val tambahan = HashMap<String, OrtSession>()
    @Synchronized private fun tambahan(nama: String) = tambahan.getOrPut(nama) { sesi(nama, 1) }
    @Synchronized fun lepas(nama: String) { tambahan.remove(nama)?.close() }

    private val hitung = java.util.concurrent.atomic.AtomicInteger(); val hitungBaca get() = hitung.get()

    private fun ruang(n: Int): FloatBuffer = ByteBuffer.allocateDirect(n * 4).order(ByteOrder.nativeOrder()).asFloatBuffer()

    class Letak(val q: FloatArray, val nilai: Float)

    /** Cari letak tulisan. [sisi] = ukuran sisi terpanjang yang dilihat model. */
    fun letak(im: Citra, sisi: Int) = letak(im, sisi, pencari, .2f, .45f, 1.4, .2)
    /** Pencari kecil yang dilatih dengan halaman komik: lebih jeli untuk tulisan tegak, sedikit, dan bergaya. */
    fun letakManga(im: Citra, sisi: Int = 1280) = letak(im, sisi, pencariManga, .15f, .25f, 1.5, .0)

    /** [ambang] tiap piksel, [batas] rata-rata sebuah kotak, [mekar] = pemekaran kotaknya, [lebar] = tambahan di kedua ujungnya. */
    private fun letak(im: Citra, sisi: Int, model: OrtSession, ambang: Float, batas: Float, mekar: Double, lebar: Double): List<Letak> {
        val r = minOf(2.0, sisi.toDouble() / maxOf(im.h, im.w)); val H = maxOf(32, Math.rint(im.h * r / 32).toInt() * 32); val W = maxOf(32, Math.rint(im.w * r / 32).toInt() * 32)
        val p = peluang(im.ubah(W, H, if (r < 1) Citra.Cara.LUAS else Citra.Cara.KUBIK), model)
        return gumpalan(p, W, H, ambang).mapNotNull { titik ->
            val m = Geometri.terkecil(titik); if (minOf(m.a, m.b) < 3) return@mapNotNull null
            val nilai = rata(p, W, H, m); if (nilai < batas) return@mapNotNull null
            val e = m.a * m.b * mekar / (2 * (m.a + m.b)); val f = lebar * (minOf(m.a, m.b) + 2 * e)
            val q = m.sudut(m.a + 2 * e + (if (m.a >= m.b) f else 0.0), m.b + 2 * e + (if (m.b > m.a) f else 0.0))
            for (i in 0 until 4) { q[i * 2] *= im.w.toFloat() / W; q[i * 2 + 1] *= im.h.toFloat() / H }
            Letak(urut(q), nilai)
        }
    }

    /**
     * Peluang tiap piksel berisi tulisan. Gambar besar dihitung per potongan yang bertumpuk di sepanjang sisi panjangnya:
     * hasilnya praktis sama, tetapi memorinya jauh lebih kecil.
     */
    private fun peluang(k: Citra, model: OrtSession): FloatArray {
        val W = k.w; val H = k.h; val p = FloatArray(W * H); val tegak = H >= W; val L = maxOf(W, H); val n = (L * minOf(W, H) + PETAK - 1) / PETAK
        for (i in 0 until n) {
            val c = L * i / n; val e = L * (i + 1) / n; val a = if (i == 0) 0 else (c - TUMPANG) / 32 * 32; val z = if (i == n - 1) L else minOf(L, (e + TUMPANG + 31) / 32 * 32)
            val g = if (n == 1) k else if (tegak) k.kotak(0, a, W, z) else k.kotak(a, 0, z, H); val m = g.w * g.h; val x = ruang(3 * m); val b = FloatArray(m)
            for (s in 0..2) { val t = FloatArray(256) { (it / 255f - RATA[s]) / SIMPANG[s] }; var j = s; for (v in 0 until m) { b[v] = t[g.d[j].toInt() and 255]; j += 3 }; x.put(b) }
            (x as java.nio.Buffer).rewind()
            OnnxTensor.createTensor(env, x, longArrayOf(1, 3, g.h.toLong(), g.w.toLong())).use { t -> model.run(mapOf(model.inputNames.first() to t)).use { (it[0] as OnnxTensor).floatBuffer.get(b) } }
            if (tegak) System.arraycopy(b, (c - a) * W, p, c * W, (e - c) * W) else for (y in 0 until H) System.arraycopy(b, y * g.w + c - a, p, y * W + c, e - c)
        }
        return p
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

    /** Satu baris tulisan hasil Phigan: huruf-hurufnya, arahnya, dan kotaknya di dalam potongan (kiri, atas, kanan, bawah). */
    class Baris(val u: List<Huruf>, val tegak: Boolean, val kotak: FloatArray)

    /** Baca satu potongan. Isinya boleh lebih dari satu baris. [cepat]: lihat [Phigan.bacaCepat]. */
    fun baca(c: Citra, cepat: Boolean = false): List<Baris> {
        hitung.incrementAndGet(); val h = if (cepat) phigan.bacaCepat(c) else phigan.baca(c)
        return h.tegak.indices.mapNotNull { no ->
            val l = h.huruf.filter { it.baris == no }; if (l.isEmpty()) return@mapNotNull null; val tegak = h.tegak[no]; val s = if (tegak) 1 else 0
            val a = l.minOf { it.kotak[s] }; val z = maxOf(a + 1, l.maxOf { it.kotak[s + 2] }); val u = ArrayList<Huruf>()
            for (q in l) {
                fun di(f: Double) = (q.kotak[s] + (q.kotak[s + 2] - q.kotak[s]) * f - a) / (z - a)
                val atas = phigan.daftar[q.calon[0].first]; val calon = LinkedHashMap<Int, Float>()
                // Tanda ゛ atau ゜ yang terbaca sendiri disatukan dengan kana di depannya kalau ada bentuk gabungannya (ｶﾞ di struk).
                if (atas == "゛" || atas == "゜") { val x = u.lastOrNull(); val g = x?.let { Normalizer.normalize(huruf[it.atas] + if (atas == "゛") "\u3099" else "\u309a", Normalizer.Form.NFC) }; if (g != null && g.length == 1) { u[u.size - 1] = Huruf(linkedMapOf(huruf.nomor(g) to minOf(x.puncak, q.calon[0].second)), x.x); continue } }
                if (atas.length > 1 && !Character.isSurrogate(atas[0])) { for ((i, v) in atas.withIndex()) u.add(Huruf(linkedMapOf(huruf.nomor(v.toString()) to q.calon[0].second), di((i + .5) / atas.length))); continue } // !? = dua huruf
                for ((i, v) in q.calon) if (phigan.daftar[i].let { it.length == 1 || it.isNotEmpty() && Character.isSurrogate(it[0]) } && (v > .004f || calon.isEmpty())) calon[i] = v
                u.add(Huruf(calon, di(.5))); if (q.tanda >= 0) u.add(Huruf(linkedMapOf(q.tanda to q.calon[0].second), di(.9)))
            }
            Baris(u, tegak, floatArrayOf(l.minOf { it.kotak[0] }, l.minOf { it.kotak[1] }, l.maxOf { it.kotak[2] }, l.maxOf { it.kotak[3] }))
        }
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
        /** Luas potongan terbesar untuk pencari, dan tumpang tindihnya, dalam piksel. */
        private const val PETAK = 1_000_000; private const val TUMPANG = 96
    }
}
