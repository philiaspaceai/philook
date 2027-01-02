package id.my.philiaspace.philook.inti

import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Phigan 1.0, pembaca tulisan: satu potongan gambar menjadi huruf-huruf yang sudah urut baca.
 * Satu badan jaringan ([badan]) melayani dua cara baca. Yang pertama mencari huruf satu per satu lalu menyambungkannya ([perHuruf]),
 * yang kedua menyusuri tiap baris sekaligus ([perBaris]). Keduanya dicocokkan letaknya dan peluangnya digabung.
 *
 * Salinan `recognizer.py` dari https://github.com/philiaspaceai/phigan (Apache 2.0). Angka-angkanya harus sama persis dengan di sana.
 */
class Phigan(private val env: OrtEnvironment, teks: String, private val sesi: (String) -> OrtSession) {
    /** Satu huruf: calon dan peluangnya (nomor huruf di daftar Phigan), [tanda] = ゛ atau ゜ yang ditulis terpisah, dan letaknya di potongan. */
    class H(val calon: List<Pair<Int, Float>>, val tanda: Int, val kotak: FloatArray, val baris: Int)
    /** [tegak] untuk tiap baris. */
    class Hasil(val huruf: List<H>, val tegak: List<Boolean>)

    val daftar: List<String> = teks.split('\n')
    private val tolak = daftar.lastIndexOf("")
    private val tanda = intArrayOf(daftar.indexOf("゛"), daftar.indexOf("゜"))
    private val bisaBertanda = BooleanArray(daftar.size) { bertanda(daftar[it]) }
    private val badan by lazy { sesi("phigan-badan") }
    private val huruf by lazy { sesi("phigan-huruf") }
    private val baris by lazy { sesi("phigan-baris") }
    private val kelas by lazy { sesi("phigan-kelas") }
    fun panaskan() { badan; huruf; baris; kelas }

    private class Peta(val h: Int, val w: Int)

    /**
     * Tulisan pendek dibaca dulu dalam ukuran kecil, lalu diulang dalam ukuran penuh kalau ada huruf yang kurang yakin.
     * Ukuran penuh membuat dua-tiga huruf jadi raksasa, padahal lama bacanya sebanding dengan luas gambarnya. Tidak ada di Phigan aslinya.
     */
    fun bacaCepat(im: Citra): Hasil {
        val tebal = RINGKAS / SEL.toDouble(); val n = max(36, ceil(max(im.w, im.h).toDouble() / min(im.w, im.h) * tebal).toInt() * ceil(tebal).toInt())
        if (n <= 180) baca(im, n).let { h -> if (h.huruf.isNotEmpty() && h.huruf.all { it.calon[0].second >= CUKUP }) return h }
        return baca(im)
    }

    /** [batas]: jumlah petak 16 piksel terbanyak, yang menentukan seberapa besar gambarnya dilihat. Model ini dilatih dengan 256. */
    fun baca(im: Citra, batas: Int = 256): Hasil {
        if (min(im.w, im.h) < 6) return KOSONG
        val (s, gh, gw) = petak(im.h, im.w, batas); val W = gw * SEL; val H = gh * SEL
        val w = Math.rint(im.w * s).toInt().coerceIn(1, W); val h = Math.rint(im.h * s).toInt().coerceIn(1, H); val sx = w.toDouble() / im.w; val sy = h.toDouble() / im.h
        val k = im.ubah(w, h, if (s < 1) Citra.Cara.LUAS else Citra.Cara.KUBIK)
        OnnxTensor.createTensor(env, gambar(k, W, H), longArrayOf(1, 3, H.toLong(), W.toLong()), OnnxJavaType.UINT8).use { t -> badan.run(mapOf("image" to t)).use { o ->
            fun ambil(n: String) = o[n].get() as OnnxTensor
            val kotak = temukan(isi(ambil("heat")), isi(ambil("box")), isi(ambil("ruby")), H / 4, W / 4) ?: return KOSONG
            val peta = mapOf("f4" to ambil("f4"), "f8" to ambil("f8"), "f16" to ambil("f16")); val n = kotak.size
            var urut = emptyList<Int>(); var lp = emptyArray<FloatArray>(); var id = emptyArray<IntArray>(); var tnd = FloatArray(0)
            jalan(huruf, peta, mapOf("boxes" to tensor(FloatArray(n * 4) { kotak[it / 4][it % 4] }, 1, n, 4), "geo" to tensor(bentuk(kotak), 1, n, 4))) { r ->
                val (a, b) = golongkan(r["features"].get() as OnnxTensor, false); lp = a; id = b; tnd = isi(r["mark"].get() as OnnxTensor)
                urut = urutkan(isi(r["pair"].get() as OnnxTensor), isi(r["start"].get() as OnnxTensor), isi(r["end"].get() as OnnxTensor)).filter { id[it][0] != tolak }
            }
            if (urut.isEmpty()) return KOSONG
            val K = urut.map { kotak[it] }; val L = pecah(K); val keluar = ArrayList<H>(); val arah = ArrayList<Boolean>()
            for ((no, l) in L.withIndex()) {
                val tegak = l.tegak ?: (h > 1.5 * w); arah.add(tegak); val batas = if (L.size == 1) lebarkan(l.kotak, tegak, 9f, .16f, w, h) else lebarkan(l.kotak, tegak, .35f, .10f, w, h)
                val grid = listOf("f4" to 4, "f8" to 8, "f16" to 16).associate { (f, st) -> val u = peta.getValue(f).info.shape; "grid$st" to contoh(batas, tegak, Peta(u[2].toInt(), u[3].toInt()), st) }
                val S = jalan(baris, peta, grid + mapOf("vertical" to OnnxTensor.createTensor(env, longArrayOf(if (tegak) 1 else 0)))) { r -> val (a, b) = golongkan(r["features"].get() as OnnxTensor, true); urai(a, b) }
                gabung(l.i, batas, tegak, S, K, urut.map { lp[it] }, urut.map { id[it] }, urut.map { floatArrayOf(tnd[it * 3 + 1], tnd[it * 3 + 2]) }, no, keluar)
            }
            return Hasil(keluar.map { q -> H(q.calon, q.tanda, FloatArray(4) { (q.kotak[it] / if (it % 2 == 0) sx else sy).toFloat() }, q.baris) }, arah)
        } }
    }

    // ---------- gambar dan tensor

    private fun langsung(n: Int): ByteBuffer = ByteBuffer.allocateDirect(n).order(ByteOrder.nativeOrder())
    private fun tensor(a: FloatArray, vararg bentuk: Int): OnnxTensor { val b = langsung(a.size * 4).asFloatBuffer(); b.put(a); (b as java.nio.Buffer).rewind(); return OnnxTensor.createTensor(env, b, LongArray(bentuk.size) { bentuk[it].toLong() }) }
    /** Jalankan model. [sekali]: masukan yang hanya dipakai di sini, langsung dilepas dari ingatan sesudahnya. */
    private inline fun <T> jalan(s: OrtSession, tetap: Map<String, OnnxTensor>, sekali: Map<String, OnnxTensor>, f: (OrtSession.Result) -> T): T = try { s.run(tetap + sekali).use(f) } finally { sekali.values.forEach { it.close() } }
    private fun isi(t: OnnxTensor): FloatArray { val f: FloatBuffer = t.floatBuffer; val a = FloatArray(f.remaining()); f.get(a); return a }

    /** Gambar ditaruh di kiri atas; sisanya diisi warna tepi yang paling tengah, terpisah untuk tiap warna. */
    private fun gambar(k: Citra, W: Int, H: Int): ByteBuffer {
        val w = k.w; val h = k.h; val x = langsung(3 * W * H); val a = ByteArray(W)
        for (c in 2 downTo 0) { // gambarnya BGR, modelnya minta RGB
            val n = IntArray(256); for (i in 0 until w) { n[k.d[i * 3 + c].toInt() and 255]++; n[k.d[((h - 1) * w + i) * 3 + c].toInt() and 255]++ }; for (i in 0 until h) { n[k.d[i * w * 3 + c].toInt() and 255]++; n[k.d[(i * w + w - 1) * 3 + c].toInt() and 255]++ }
            fun ke(z: Int): Int { var s = 0; for (v in 0..255) { s += n[v]; if (s > z) return v }; return 255 }
            val m = w + h; val latar = ((ke(m - 1) + ke(m)) / 2).toByte()
            for (y in 0 until H) { java.util.Arrays.fill(a, latar); if (y < h) { var i = y * w * 3 + c; for (j in 0 until w) { a[j] = k.d[i]; i += 3 } }; x.put(a) }
        }
        (x as java.nio.Buffer).rewind(); return x
    }

    private fun golongkan(ciri: OnnxTensor, perBaris: Boolean): Pair<Array<FloatArray>, Array<IntArray>> {
        val s = langsung(4).asFloatBuffer(); s.put(0, if (perBaris) 1f else 0f)
        OnnxTensor.createTensor(env, s, longArrayOf()).use { l -> kelas.run(mapOf("features" to ciri, "line" to l)).use { r ->
            val p = r["logp"].get() as OnnxTensor; val n = p.info.shape[0].toInt(); val k = p.info.shape[1].toInt(); val a = isi(p); val b = (r["ids"].get() as OnnxTensor).longBuffer
            return Array(n) { i -> a.copyOfRange(i * k, i * k + k) } to Array(n) { i -> IntArray(k) { b[i * k + it].toInt() } }
        } }
    }

    // ---------- cara pertama: huruf satu per satu

    /** Puncak peta panas menjadi kotak huruf. Furigana dikenali lalu dibuang. */
    private fun temukan(panas: FloatArray, kotak: FloatArray, furi: FloatArray, H: Int, W: Int): List<FloatArray>? {
        val n = H * W; var I = (0 until n).filter { panas[it] > .1f }; if (I.isEmpty()) return null
        I = I.sortedByDescending { panas[it] }.let { if (it.size > 2048) it.subList(0, 2048) else it }
        val B = I.map { i ->
            val cx = (i % W + kotak[i]) * 4; val cy = (i / W + kotak[n + i]) * 4; val w = exp(kotak[2 * n + i]) * 4; val h = exp(kotak[3 * n + i]) * 4
            floatArrayOf(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
        }
        val hidup = BooleanArray(B.size) { true }; val o = ArrayList<Int>()
        for (i in B.indices) {
            if (!hidup[i]) continue; o.add(i); val p = B[i]; val lp = luas(p); val px = (p[2] - p[0]) * .3f / 2; val py = (p[3] - p[1]) * .3f / 2; val cx = (p[0] + p[2]) / 2; val cy = (p[1] + p[3]) / 2
            for (j in i + 1 until B.size) if (hidup[j]) {
                val q = B[j]; val iris = max(0f, min(p[2], q[2]) - max(p[0], q[0])) * max(0f, min(p[3], q[3]) - max(p[1], q[1]))
                if (iris / (lp + luas(q) - iris + 1e-6f) >= .35f || abs((q[0] + q[2]) / 2 - cx) <= px && abs((q[1] + q[3]) / 2 - cy) <= py) hidup[j] = false
            }
        }
        return o.filter { furi[I[it]] < .5f }.map { B[it] }.ifEmpty { null }
    }
    private fun luas(b: FloatArray) = max(0f, b[2] - b[0]) * max(0f, b[3] - b[1])

    private fun bentuk(B: List<FloatArray>): FloatArray {
        val u = B.map { max(it[2] - it[0], it[3] - it[1]) }.sorted()[(B.size - 1) / 2]; val o = FloatArray(B.size * 4)
        for ((i, b) in B.withIndex()) { o[i * 4] = (b[0] + b[2]) / 2 / u; o[i * 4 + 1] = (b[1] + b[3]) / 2 / u; o[i * 4 + 2] = max(1f, b[2] - b[0]) / u; o[i * 4 + 3] = max(1f, b[3] - b[1]) / u }
        return o
    }

    private fun logSoftmax(a: DoubleArray) { val m = a.maxOrNull()!!; var s = 0.0; for (v in a) s += exp(v - m); val l = ln(s); for (i in a.indices) a[i] = a[i] - m - l }

    /** Urutan baca yang peluang seluruhnya paling tinggi: langkah serakah kalau terbukti terbaik, selain itu pencarian 64 jalur. */
    private fun urutkan(pasang: FloatArray, awal: FloatArray, akhir: FloatArray): List<Int> {
        val n = awal.size; if (n == 1) return listOf(0)
        val serakah = ArrayList<Int>(n); val pakai = BooleanArray(n); var kini = awal.indices.maxByOrNull { awal[it] }!!; serakah.add(kini); pakai[kini] = true
        while (serakah.size < n) {
            var j = -1; for (k in 0 until n) if (!pakai[k] && (j < 0 || pasang[kini * n + k] > pasang[kini * n + j])) j = k
            if (akhir[kini] > pasang[kini * n + j]) { j = -1; for (k in 0 until n) if (!pakai[k] && (j < 0 || awal[k] > awal[j])) j = k }
            serakah.add(j); pakai[j] = true; kini = j
        }
        val L = Array(n) { i -> DoubleArray(n + 1) { j -> if (j == n) akhir[i].toDouble() else if (i == j) -1e4 else pasang[i * n + j].toDouble() }.also { logSoftmax(it) } }
        val A = DoubleArray(n) { awal[it].toDouble() }.also { logSoftmax(it) }
        fun jumlah(s: List<Int>): Double { var z = A[s[0]] + L[s[n - 1]][n]; for (i in 1 until n) z += L[s[i - 1]][s[i]]; return z }
        val dasar = jumlah(serakah); if (dasar >= A.maxOrNull()!! + L.sumOf { it.maxOrNull()!! } - 1e-6) return serakah
        class J(val nilai: Double, val ujung: Int, val dari: J?, val pakai: java.util.BitSet)
        class C(val nilai: Double, val j: J, val k: Int)
        var l = (0 until n).sortedByDescending { A[it] }.take(64).map { J(A[it], it, null, java.util.BitSet(n).apply { set(it) }) }
        repeat(n - 1) {
            val c = java.util.PriorityQueue<C>(65) { a, b -> a.nilai.compareTo(b.nilai) }
            for (j in l) for (k in 0 until n) if (!j.pakai[k]) { val v = j.nilai + L[j.ujung][k]; if (c.size < 64) c.add(C(v, j, k)) else if (v > c.peek().nilai) { c.poll(); c.add(C(v, j, k)) } }
            l = c.map { J(it.nilai, it.k, it.j, (it.j.pakai.clone() as java.util.BitSet).apply { set(it.k) }) }
        }
        var j: J? = l.maxByOrNull { it.nilai + L[it.ujung][n] }; val o = ArrayList<Int>(n); while (j != null) { o.add(j.ujung); j = j.dari }; o.reverse()
        return if (jumlah(o) > dasar + 1e-9) o else serakah
    }

    // ---------- cara kedua: sebaris sekaligus

    private class Baris(val i: IntArray, val kotak: FloatArray, val tegak: Boolean?)

    /** Huruf yang sudah urut dipotong menjadi baris di tempat letaknya mundur atau melompat ke samping. */
    private fun pecah(K: List<FloatArray>): List<Baris> {
        val n = K.size; if (n == 1) return listOf(Baris(intArrayOf(0), K[0], null))
        val s = tengah(K.map { max(it[2] - it[0], it[3] - it[1]) }) + 1e-3f; var t = 0; var d = 0; val dx = FloatArray(n - 1); val dy = FloatArray(n - 1)
        for (i in 0 until n - 1) {
            dx[i] = (K[i + 1][0] + K[i + 1][2]) / 2 - (K[i][0] + K[i][2]) / 2; dy[i] = (K[i + 1][1] + K[i + 1][3]) / 2 - (K[i][1] + K[i][3]) / 2
            if (max(abs(dx[i]), abs(dy[i])) < 3 * s) { if (abs(dy[i]) > abs(dx[i])) { if (dy[i] > 0) t++ } else if (dx[i] > 0) d++ }
        }
        val tegak = t > d; val tebal = tengah(K.map { if (tegak) it[2] - it[0] else it[3] - it[1] }); val o = ArrayList<Baris>(); var awal = 0
        fun tutup(z: Int) { val I = IntArray(z - awal) { awal + it }; o.add(Baris(I, floatArrayOf(I.minOf { K[it][0] }, I.minOf { K[it][1] }, I.maxOf { K[it][2] }, I.maxOf { K[it][3] }), tegak)); awal = z }
        for (i in 0 until n - 1) { val u = if (tegak) dy[i] else dx[i]; val v = if (tegak) dx[i] else dy[i]; if (u < -.3f * s || abs(v) > .75f * max(tebal, .5f * s)) tutup(i + 1) }
        tutup(n); return o
    }

    private fun lebarkan(b: FloatArray, tegak: Boolean, ujung: Float, sisi: Float, w: Int, h: Int): FloatArray {
        val t = if (tegak) b[2] - b[0] else b[3] - b[1]; val a = if (tegak) sisi * t else ujung * t; val c = if (tegak) ujung * t else sisi * t
        return floatArrayOf(max(0f, b[0] - a), max(0f, b[1] - c), min(w.toFloat(), b[2] + a), min(h.toFloat(), b[3] + c))
    }

    /** Titik-titik yang dilihat cara kedua: [LINTANG] titik melintang untuk tiap langkah sepanjang baris. */
    private fun contoh(b: FloatArray, tegak: Boolean, p: Peta, st: Int): OnnxTensor {
        val panjang = if (tegak) b[3] - b[1] else b[2] - b[0]; val tebal = max(2f, if (tegak) b[2] - b[0] else b[3] - b[1]); val T = ceil((panjang / tebal * LINTANG).toDouble()).toInt().coerceIn(6, 672); val o = FloatArray(LINTANG * T * 2); var n = 0
        for (i in 0 until LINTANG) for (j in 0 until T) {
            val u = (i + .5f) / LINTANG; val t = (j + .5f) / T; val x = b[0] + (if (tegak) u else t) * (b[2] - b[0]); val y = b[1] + (if (tegak) t else u) * (b[3] - b[1])
            o[n++] = x / (p.w * st) * 2 - 1; o[n++] = y / (p.h * st) * 2 - 1
        }
        return tensor(o, 1, LINTANG, T, 2)
    }

    /** Langkah-langkah CTC menjadi huruf: letak tengahnya (0..1) dan calonnya. */
    private fun urai(lp: Array<FloatArray>, id: Array<IntArray>): List<Pair<Float, LinkedHashMap<Int, Float>>> {
        val n = lp.size; val o = ArrayList<Pair<Float, LinkedHashMap<Int, Float>>>(); var t = 0
        while (t < n) {
            val a = id[t][0]; if (a == tolak) { t++; continue }
            var u = t; while (u + 1 < n && id[u + 1][0] == a) u++
            val d = LinkedHashMap<Int, Float>()
            for (w in max(0, t - 1)..min(n - 1, u + 1)) { if ((w < t || w > u) && id[w][0] != tolak) continue; for (k in id[w].indices) { val c = id[w][k]; if (c != tolak) d[c] = max(d[c] ?: DASAR, lp[w][k]) } }
            o.add((t + u + 1) / 2f / n to d); t = u + 1
        }
        return o
    }

    // ---------- kedua bacaan digabung

    private fun gabung(I: IntArray, batas: FloatArray, tegak: Boolean, S: List<Pair<Float, LinkedHashMap<Int, Float>>>, K: List<FloatArray>, lp: List<FloatArray>, id: List<IntArray>, tnd: List<FloatArray>, no: Int, o: ArrayList<H>) {
        val s = if (tegak) 1 else 0; val lo = batas[s]; val hi = batas[s + 2]; val besar = tengah(I.map { max(K[it][2] - K[it][0], K[it][3] - K[it][1]) })
        val A = I.map { (K[it][s] + K[it][s + 2]) / 2 }; val B = S.map { lo + it.first * (hi - lo) }; val n = A.size; val m = B.size
        val harga = Array(n + 1) { DoubleArray(m + 1) { 1e9 } }; val langkah = Array(n + 1) { ByteArray(m + 1) }; for (i in 0..n) harga[i][0] = i * .6; for (j in 0..m) harga[0][j] = j * .6
        for (i in 0 until n) for (j in 0 until m) {
            val c = min(1.3, abs(A[i] - B[j]) / besar.toDouble() * 1.2) - if ((S[j].second[id[I[i]][0]] ?: DASAR) > -4) .3 else 0.0
            val a = harga[i][j] + c; val b = harga[i][j + 1] + .6; val d = harga[i + 1][j] + .6; val k = if (a <= b && a <= d) 0 else if (b <= d) 1 else 2
            langkah[i + 1][j + 1] = k.toByte(); harga[i + 1][j + 1] = if (k == 0) a else if (k == 1) b else d
        }
        val P = ArrayList<IntArray>(); var i = n; var j = m
        while (i > 0 || j > 0) when (if (i > 0 && j > 0) langkah[i][j].toInt() else if (i > 0) 1 else 2) { 0 -> { i--; j--; P.add(intArrayOf(i, j)) }; 1 -> { i--; P.add(intArrayOf(i, -1)) }; else -> { j--; P.add(intArrayOf(-1, j)) } }
        for ((p, q) in P.asReversed().map { it[0] to it[1] }) {
            val k = if (p >= 0) I[p] else -1; val c: Map<Int, Float>
            if (q < 0) { if (lp[k][0] < ln(.3f)) continue; c = LinkedHashMap<Int, Float>().apply { for (z in id[k].indices) if (id[k][z] != tolak) put(id[k][z], lp[k][z]) } }   // hanya terlihat cara pertama
            else if (p < 0) { c = S[q].second; if (c.values.maxOrNull()!! < ln(.97f)) continue }                                                                             // hanya terlihat cara kedua: harus sangat yakin
            else { val x = HashMap<Int, Float>(); for (z in id[k].indices) x[id[k][z]] = lp[k][z]; val y = S[q].second; c = LinkedHashMap<Int, Float>().apply { for (h in x.keys + y.keys) if (h != tolak) put(h, .5f * max(x[h] ?: DASAR, DASAR) + .5f * max(y[h] ?: DASAR, DASAR)) } }
            var atas = c.entries.sortedByDescending { it.value }.take(12).map { it.key to it.value }
            if (p >= 0 && q >= 0) { val u = atas[0].second; var z = 0.0; for ((_, v) in atas) z += exp((v - u).toDouble()); val l = ln(z).toFloat(); atas = atas.map { (h, v) -> h to v - u - l } }
            val t = if (k >= 0 && max(tnd[k][0], tnd[k][1]) > .99f && bisaBertanda[atas[0].first]) tanda[if (tnd[k][1] > tnd[k][0]) 1 else 0] else -1
            val kotak = if (k >= 0) K[k] else if (tegak) floatArrayOf(batas[0], B[q] - besar / 2, batas[2], B[q] + besar / 2) else floatArrayOf(B[q] - besar / 2, batas[1], B[q] + besar / 2, batas[3])
            o.add(H(atas.map { (h, v) -> h to min(1f, exp(v)) }, t, kotak, no))
        }
    }

    private fun tengah(l: List<Float>): Float { val u = l.sorted(); return (u[(u.size - 1) / 2] + u[u.size / 2]) / 2 }

    companion object {
        private const val SEL = 16
        private const val LINTANG = 12
        private const val DASAR = -14f
        /** Tinggi baris, dalam piksel, di bacaan pertama [bacaCepat], dan keyakinan tiap huruf supaya bacaan itu langsung dipakai. */
        private const val RINGKAS = 64
        private const val CUKUP = .97f
        private val KOSONG = Hasil(emptyList(), emptyList())
        /** Skala dan jumlah petak 16 piksel (tinggi, lebar) supaya gambarnya paling banyak [batas] petak. */
        private fun petak(h: Int, w: Int, batas: Int): Triple<Double, Int, Int> {
            var a = 1e-4; var b = 1000.0; fun p(n: Int, k: Double) = ceil(n * k / 14)
            repeat(60) { val k = (a + b) / 2; if (p(h, k) * p(w, k) <= batas) a = k else b = k }
            return Triple(a * SEL / 14, p(h, a).toInt(), p(w, a).toInt())
        }
        /** Kana yang tidak punya bentuk bertitik, tetapi di manga kadang ditulis dengan ゛ atau ゜ (あ゛). */
        private fun bertanda(s: String): Boolean {
            val c = s.singleOrNull() ?: return false
            return (c in 'ぁ'..'ん' || c in 'ァ'..'ン') && c !in "ゕゖヵヶゐゑヰヱっッぅゥ" && Normalizer.normalize(s, Normalizer.Form.NFD).length == 1 && Normalizer.normalize("$s\u3099", Normalizer.Form.NFC).length == 2 && Normalizer.normalize("$s\u309a", Normalizer.Form.NFC).length == 2
        }
    }
}
