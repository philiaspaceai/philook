package id.my.philiaspace.philook.yomiwake

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import id.my.philiaspace.philook.inti.Halaman
import id.my.philiaspace.philook.inti.Kamus
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.LongBuffer

/**
 * Jaringan saraf kecil yang membaca seluruh kalimat, lalu membantu dua hal: memilih kata kamus di potongan yang bacaannya
 * diperebutkan, dan memilih arti yang dipakai di kalimat itu. Potongannya sendiri tetap dari [Pemilih].
 *
 * `otak.onnx` mengubah kalimat dan letak katanya menjadi dua sidik berisi 128 angka. Nilai sebuah calon adalah hasil kali sidik
 * itu dengan vektor calonnya di `otak.bin`. Kata dikenali dari tulisan dan bacaannya, dan arti dari isinya, jadi keduanya tetap
 * berlaku waktu kamusnya diperbarui. Arti yang isinya berubah hanya tidak lagi dipilihkan.
 */
internal class Otak(private val kamus: Kamus, onnx: ByteBuffer, bin: ByteBuffer) {
    /** Baris vektor 8 bit di berkas yang dipetakan, masing-masing dengan skala dan biasnya. */
    private class Tabel(b: ByteBuffer, n: Int) {
        private val skala = FloatArray(n) { b.getFloat() }; private val bias = FloatArray(n) { b.getFloat() }; private val b = b.duplicate(); private val awal = b.position()
        init { (b as java.nio.Buffer).position(awal + n * D) }
        fun nilai(i: Int, s: FloatArray): Float { var x = 0f; val p = awal + i * D; for (j in 0 until D) x += s[j] * b.get(p + j); return x * skala[i] + bias[i] }
    }
    private class Token(val id: LongArray, val awal: IntArray, val akhir: IntArray)
    class Kata(val a: Int, val z: Int) { lateinit var baca: FloatArray; lateinit var arti: FloatArray }

    private val dunia = OrtEnvironment.getEnvironment(); private val sesi: OrtSession
    private val suara: Float; private val batas: Float
    private val huruf = HashMap<String, Int>(); private val nilaiHuruf: FloatArray; private val asing: Float; private var terpanjang = 1
    private val kunciKata: IntArray; private val tabelKata: Tabel; private val kunciArti: LongArray; private val letakArti: IntArray; private val tabelArti: Tabel
    /** Vektor untuk semua arti di sebuah halaman, atau kosong kalau katanya belum dipelajari. */
    private val dikenal = object : LinkedHashMap<Int, IntArray>(256, .75f, true) { override fun removeEldestEntry(e: Map.Entry<Int, IntArray>) = size > 2000 }

    init {
        val b = bin.duplicate().order(ByteOrder.LITTLE_ENDIAN); check(b.getInt() == 0x33574d59) { "bukan berkas otak Yomiwake" }
        suara = b.getFloat(); batas = b.getFloat(); nilaiHuruf = FloatArray(b.getInt())
        for (i in nilaiHuruf.indices) {
            nilaiHuruf[i] = b.getFloat(); val s = ByteArray(b.getShort().toInt()); b.get(s); val h = String(s, Charsets.UTF_8); huruf[h] = i
            if (i > 3 && !byteMentah(h)) terpanjang = maxOf(terpanjang, h.length)
        }
        asing = minOf(nilaiHuruf.minOrNull()!!, 0f) - 10
        kunciKata = IntArray(b.getInt()).also { for (i in it.indices) it[i] = b.getInt() }; tabelKata = Tabel(b, kunciKata.size)
        val n = b.getInt(); val m = b.getInt(); kunciArti = LongArray(n) { b.getLong() }; letakArti = IntArray(n) { b.getInt() }; tabelArti = Tabel(b, m)
        sesi = OrtSession.SessionOptions().use { o -> o.setIntraOpNumThreads(2); o.addConfigEntry("session.intra_op.allow_spinning", "0"); o.setCPUArenaAllocator(false); dunia.createSession(onnx, o) }
    }

    /** Pemotong huruf unigram: pembagian dengan jumlah nilai tertinggi. Huruf yang tidak dikenal menjadi byte UTF-8. */
    private fun potongHuruf(teks: String): Token {
        val t = teks.replace(' ', '▁'); val l = t.length; val v = DoubleArray(l + 1) { Double.NEGATIVE_INFINITY }; v[0] = .0; val dari = IntArray(l + 1); val id = IntArray(l + 1)
        for (i in 0 until l) {
            if (v[i] == Double.NEGATIVE_INFINITY) continue; val satu = Character.charCount(t.codePointAt(i)); var ada = false
            for (j in i + 1..minOf(l, i + terpanjang)) {
                val s = t.substring(i, j); val k = huruf[s] ?: continue; if (k < 4 || byteMentah(s)) continue
                if (j == i + satu) ada = true; if (v[i] + nilaiHuruf[k] > v[j]) { v[j] = v[i] + nilaiHuruf[k]; dari[j] = i; id[j] = k }
            }
            if (!ada && v[i] + asing > v[i + satu]) { v[i + satu] = v[i] + asing; dari[i + satu] = i; id[i + satu] = -1 }
        }
        val o = ArrayList<IntArray>(); o.add(intArrayOf(2, l, l)); var j = l
        while (j > 0) {
            if (id[j] >= 0) o.add(intArrayOf(id[j], dari[j], j)) else for (x in t.substring(dari[j], j).toByteArray().reversed()) o.add(intArrayOf(huruf["<0x%02X>".format(x)] ?: 0, dari[j], j))
            j = dari[j]
        }
        o.add(intArrayOf(1, 0, 0)); o.reverse()
        return Token(LongArray(o.size) { o[it][0].toLong() }, IntArray(o.size) { o[it][1] }, IntArray(o.size) { o[it][2] })
    }

    /** Mengisi sidik tiap [kata] di dalam kalimatnya. */
    fun baca(teks: String, kata: List<Kata>) {
        if (kata.isEmpty()) return; val t = potongHuruf(teks); val n = kata.size; val q = Array(4) { LongArray(n) }
        for ((i, k) in kata.withIndex()) {
            var x = 1; var y = t.id.size - 2; while (t.akhir[x] <= k.a) x++; while (t.awal[y] >= k.z) y--
            q[0][i] = x.toLong(); q[1][i] = y + 1L; q[2][i] = minOf(k.a - t.awal[x], 7).toLong(); q[3][i] = (t.akhir[y] - k.z).coerceIn(0, 7).toLong()
        }
        val masuk = LinkedHashMap<String, OnnxTensor>()
        try {
            masuk["ids"] = OnnxTensor.createTensor(dunia, LongBuffer.wrap(t.id), longArrayOf(1, t.id.size.toLong()))
            for ((i, nama) in listOf("a", "z", "ki", "ka").withIndex()) masuk[nama] = OnnxTensor.createTensor(dunia, LongBuffer.wrap(q[i]), longArrayOf(n.toLong()))
            sesi.run(masuk).use { r ->
                val f = (r.get(0) as OnnxTensor).floatBuffer; val g = (r.get(1) as OnnxTensor).floatBuffer
                for (k in kata) { k.baca = FloatArray(D).also { f.get(it) }; k.arti = FloatArray(D).also { g.get(it) } }
            }
        } finally { masuk.values.forEach { it.close() } }
    }

    /** Memilih satu dari [calon] (diurutkan dari peluang CRF tertinggi), atau null kalau pilihan CRF sebaiknya dibiarkan. */
    fun <T> pilih(k: Kata, calon: List<Triple<T, Int, Double>>): T? {
        if (calon.size < 2) return null; var terbaik: T? = null; var tertinggi = Double.NEGATIVE_INFINITY
        for ((n, c) in calon.take(CALON).withIndex()) {
            // Kata yang tidak dikenal jaringan ini diserahkan ke CRF: kalau ia yang teratas, pilihannya tidak diubah.
            val i = kunciKata.binarySearch(c.second); if (i < 0) { if (n == 0) return null; continue }
            val v = tabelKata.nilai(i, k.baca) + suara * Math.log(c.third + 1e-4); if (v > tertinggi) { tertinggi = v; terbaik = c.first }
        }
        return terbaik
    }

    /** Nomor arti (dari nol, di entri pertama halaman itu) yang dipakai di kalimat ini, atau -1 kalau tidak yakin atau katanya belum dipelajari. */
    fun arti(k: Kata, h: Halaman): Int {
        val c = dikenal.getOrPut(h.id) { vektor(h) }; if (c.size < 2) return -1
        val v = DoubleArray(c.size) { tabelArti.nilai(c[it], k.arti).toDouble() }; val t = v.indices.maxByOrNull { v[it] }!!
        return if (1 / v.sumOf { Math.exp(it - v[t]) } >= batas) t else -1
    }
    private fun vektor(h: Halaman): IntArray {
        if (h.nama || h.isi.isEmpty()) return IntArray(0)
        val o = kamus.makna(h).map { val i = kunciArti.binarySearch(sidikArti(h.kata, h.baca, it.joinToString(""))); if (i < 0) return IntArray(0); letakArti[i] }
        return o.toIntArray()
    }

    companion object {
        private const val D = 128
        /** Calon di potongan yang sama yang masih dipertimbangkan. */
        private const val CALON = 16
        private fun byteMentah(s: String) = s.length == 6 && s.startsWith("<0x")
        /** Pengenal sebuah arti dari kata dan isinya. Tanda baca tidak dihitung. */
        fun sidikArti(kata: String, baca: String, arti: String): Long {
            var h = -0x340d631b7bdddcdbL
            for (c in "$kata\t$baca\t$arti") if (c == '\t' || c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' || c.code >= 0x3040) h = (h xor c.code.toLong()) * 0x100000001b3L
            return h
        }
    }
}
