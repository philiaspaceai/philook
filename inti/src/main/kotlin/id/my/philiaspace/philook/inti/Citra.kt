package id.my.philiaspace.philook.inti

/** Gambar 8 bit, tiga saluran berurutan B, G, R (urutan yang diharapkan pencari PP-OCR). */
class Citra(val w: Int, val h: Int, val d: ByteArray = ByteArray(w * h * 3)) {
    init { require(w > 0 && h > 0 && d.size >= w * h * 3) }

    private class Ketuk(val awal: IntArray, val bobot: Array<FloatArray>)

    private fun ketuk(asal: Int, tuju: Int, cara: Cara): Ketuk {
        val skala = asal.toDouble() / tuju; val awal = IntArray(tuju)
        val b = Array(tuju) { x ->
            if (cara == Cara.HALUS) {
                val s = maxOf(1.0, skala); val c = (x + .5) * skala; val i0 = maxOf(0, (c - 2 * s + .5).toInt()); val i1 = minOf(asal, (c + 2 * s + .5).toInt()); awal[x] = i0
                val g = DoubleArray(maxOf(1, i1 - i0)) { k -> lembut((i0 + k + .5 - c) / s) }; val n = g.sum(); FloatArray(g.size) { (g[it] / n).toFloat() }
            } else if (cara == Cara.LUAS && skala > 1) {
                val a = x * skala; val z = minOf(asal.toDouble(), a + skala); val i0 = Math.floor(a + 1e-9).toInt(); val i1 = minOf(asal, Math.ceil(z - 1e-9).toInt()); awal[x] = i0
                FloatArray(maxOf(1, i1 - i0)) { k -> ((minOf(z, i0 + k + 1.0) - maxOf(a, (i0 + k).toDouble())) / (z - a)).toFloat() }
            } else {
                val f = (x + .5) * skala - .5; val i = Math.floor(f).toInt(); val t = (f - i).toFloat()
                if (cara == Cara.KUBIK) { awal[x] = i - 1; kubik(t) } else { awal[x] = i; floatArrayOf(1 - t, t) }
            }
        }
        return Ketuk(awal, b)
    }

    /** HALUS: kubik yang melebar saat mengecilkan, seperti Pillow. */
    enum class Cara { LUAS, KUBIK, LURUS, HALUS }

    /** Ubah ukuran. Baris sumber dihitung sekali lalu disimpan melingkar, jadi hemat ingatan untuk foto besar. */
    fun ubah(W: Int, H: Int, cara: Cara): Citra {
        if (W == w && H == h) return this
        val kx = ketuk(w, W, cara); val ky = ketuk(h, H, cara); val o = Citra(W, H); val n = ky.bobot.maxOf { it.size } + 1
        val simpan = Array(n) { FloatArray(W * 3) }; val isi = IntArray(n) { -1 }; val jumlah = FloatArray(W * 3)
        // Ratakan ketukan mendatar supaya putaran dalamnya sederhana.
        val pj = kx.bobot.maxOf { it.size }; val ix = IntArray(W * pj); val bx = FloatArray(W * pj)
        for (x in 0 until W) { val b = kx.bobot[x]; for (k in 0 until pj) { ix[x * pj + k] = (kx.awal[x] + minOf(k, b.size - 1)).coerceIn(0, w - 1) * 3; bx[x * pj + k] = if (k < b.size) b[k] else 0f } }
        fun baris(y: Int): FloatArray {
            val s = y % n; val r = simpan[s]; if (isi[s] == y) return r
            isi[s] = y; val a = y * w * 3
            for (x in 0 until W) {
                var p = 0f; var q = 0f; var t = 0f; val m = x * pj
                for (k in m until m + pj) { val i = a + ix[k]; val g = bx[k]; p += g * (d[i].toInt() and 255); q += g * (d[i + 1].toInt() and 255); t += g * (d[i + 2].toInt() and 255) }
                val j = x * 3; r[j] = p; r[j + 1] = q; r[j + 2] = t
            }
            return r
        }
        for (y in 0 until H) {
            java.util.Arrays.fill(jumlah, 0f); val b = ky.bobot[y]
            for (k in b.indices) { val r = baris((ky.awal[y] + k).coerceIn(0, h - 1)); val g = b[k]; for (i in jumlah.indices) jumlah[i] += g * r[i] }
            val a = y * W * 3; for (i in jumlah.indices) o.d[a + i] = bulat(jumlah[i])
        }
        return o
    }

    /**
     * Potongan persegi miring yang diluruskan: q berisi x,y dari kiri atas, kanan atas, kanan bawah, kiri bawah.
     * [tepi]: piksel tambahan di sekelilingnya. Di luar fotonya, piksel terluar yang diulang.
     */
    fun potong(q: FloatArray, tepi: Double = 0.0): Citra {
        val (pj, lb) = ukuran(q); val W = maxOf(4, (pj + 2 * tepi).toInt()); val H = maxOf(4, (lb + 2 * tepi).toInt()); val o = Citra(W, H)
        val ux = (q[2] - q[0]) / pj; val uy = (q[3] - q[1]) / pj; val vx = (q[6] - q[0]) / lb; val vy = (q[7] - q[1]) / lb; val ax = q[0] - tepi * (ux + vx); val ay = q[1] - tepi * (uy + vy); var j = 0
        for (y in 0 until H) for (x in 0 until W) {
            val fx = ax + ux * x + vx * y; val fy = ay + uy * x + vy * y; val kx = Math.rint(fx * 32).toInt(); val ky = Math.rint(fy * 32).toInt(); val ix = kx shr 5; val iy = ky shr 5
            val a = TABEL[kx and 31]; val b = TABEL[ky and 31]; var p = 0f; var g = 0f; var r = 0f
            for (m in 0..3) {
                val yy = (iy - 1 + m).coerceIn(0, h - 1) * w; var pp = 0f; var gg = 0f; var rr = 0f
                for (n in 0..3) { val i = (yy + (ix - 1 + n).coerceIn(0, w - 1)) * 3; val t = a[n]; pp += t * (d[i].toInt() and 255); gg += t * (d[i + 1].toInt() and 255); rr += t * (d[i + 2].toInt() and 255) }
                val t = b[m]; p += t * pp; g += t * gg; r += t * rr
            }
            o.d[j++] = bulat(p); o.d[j++] = bulat(g); o.d[j++] = bulat(r)
        }
        return o
    }

    /** Putar 90 derajat berlawanan jarum jam: sisi atas pindah ke kiri. */
    fun putar(): Citra {
        val o = Citra(h, w)
        for (y in 0 until w) for (x in 0 until h) { val i = (x * w + (w - 1 - y)) * 3; val j = (y * h + x) * 3; o.d[j] = d[i]; o.d[j + 1] = d[i + 1]; o.d[j + 2] = d[i + 2] }
        return o
    }
    fun balik(): Citra {
        val o = Citra(w, h); val n = w * h
        for (i in 0 until n) { val a = (n - 1 - i) * 3; o.d[i * 3] = d[a]; o.d[i * 3 + 1] = d[a + 1]; o.d[i * 3 + 2] = d[a + 2] }
        return o
    }

    fun kotak(x0: Int, y0: Int, x1: Int, y1: Int): Citra {
        val a = x0.coerceIn(0, w - 1); val b = y0.coerceIn(0, h - 1); val c = x1.coerceIn(a + 1, w); val e = y1.coerceIn(b + 1, h); val o = Citra(c - a, e - b)
        for (y in b until e) System.arraycopy(d, (y * w + a) * 3, o.d, (y - b) * o.w * 3, o.w * 3)
        return o
    }

    /** Tambah tepi atas dan bawah dengan mengulang baris terluar. */
    fun tepi(atas: Int, bawah: Int): Citra {
        val o = Citra(w, h + atas + bawah)
        for (y in 0 until o.h) System.arraycopy(d, (y - atas).coerceIn(0, h - 1) * w * 3, o.d, y * w * 3, w * 3)
        return o
    }

    companion object {
        /** Panjang sisi mendatar dan tegak sebuah persegi miring. */
        fun ukuran(q: FloatArray): Pair<Double, Double> {
            fun jarak(a: Int, b: Int): Double = Math.hypot((q[a * 2] - q[b * 2]).toDouble(), (q[a * 2 + 1] - q[b * 2 + 1]).toDouble())
            return Pair(maxOf(1.0, jarak(0, 1), jarak(2, 3)), maxOf(1.0, jarak(0, 3), jarak(1, 2)))
        }
        private fun bulat(f: Float): Byte = (if (f <= 0f) 0 else if (f >= 255f) 255 else (f + .5f).toInt()).toByte()
        private fun kubik(t: Float): FloatArray {
            val a = -.75f; val u = t + 1; val v = 1 - t
            val p = ((a * u - 5 * a) * u + 8 * a) * u - 4 * a; val q = ((a + 2) * t - (a + 3)) * t * t + 1; val r = ((a + 2) * v - (a + 3)) * v * v + 1
            return floatArrayOf(p, q, r, 1f - p - q - r)
        }
        private fun lembut(v: Double): Double { val x = Math.abs(v); val a = -.5; return if (x < 1) ((a + 2) * x - (a + 3)) * x * x + 1 else if (x < 2) (((x - 5) * x + 8) * x - 4) * a else 0.0 }
        private val TABEL = Array(32) { kubik(it / 32f) }
        fun jejer(l: List<Citra>): Citra {
            val h = l[0].h; val o = Citra(l.sumOf { it.w }, h); var x = 0
            for (c in l) { for (y in 0 until h) System.arraycopy(c.d, y * c.w * 3, o.d, (y * o.w + x) * 3, c.w * 3); x += c.w }
            return o
        }
    }
}
