package id.my.philiaspace.philook.inti

import kotlin.math.abs
import kotlin.math.hypot

/** Hitungan bentuk yang dipakai pembaca foto. Titik disimpan berselang-seling: x0,y0,x1,y1,... */
object Geometri {
    class Miring(val cx: Double, val cy: Double, val ux: Double, val uy: Double, val a: Double, val b: Double) {
        fun sudut(la: Double = a, lb: Double = b): FloatArray {
            val px = ux * la / 2; val py = uy * la / 2; val qx = -uy * lb / 2; val qy = ux * lb / 2
            return floatArrayOf((cx - px - qx).toFloat(), (cy - py - qy).toFloat(), (cx + px - qx).toFloat(), (cy + py - qy).toFloat(), (cx + px + qx).toFloat(), (cy + py + qy).toFloat(), (cx - px + qx).toFloat(), (cy - py + qy).toFloat())
        }
    }

    /** Selubung cembung; titik masuk harus sudah urut menurut y lalu x. */
    private fun selubung(p: IntArray): IntArray {
        val n = p.size / 2; if (n < 3) return p
        val o = IntArray(p.size * 2 + 4); var k = 0
        fun silang(a: Int, b: Int, x: Int, y: Int) = (o[b * 2] - o[a * 2]).toLong() * (y - o[a * 2 + 1]) - (o[b * 2 + 1] - o[a * 2 + 1]).toLong() * (x - o[a * 2])
        for (i in 0 until n) { while (k >= 2 && silang(k - 2, k - 1, p[i * 2], p[i * 2 + 1]) <= 0) k--; o[k * 2] = p[i * 2]; o[k * 2 + 1] = p[i * 2 + 1]; k++ }
        val t = k + 1
        for (i in n - 2 downTo 0) { while (k >= t && silang(k - 2, k - 1, p[i * 2], p[i * 2 + 1]) <= 0) k--; o[k * 2] = p[i * 2]; o[k * 2 + 1] = p[i * 2 + 1]; k++ }
        return o.copyOf(maxOf(1, k - 1) * 2)
    }

    /** Persegi miring terkecil yang memuat semua titik. */
    fun terkecil(titik: IntArray): Miring {
        val h = selubung(titik); val n = h.size / 2; var best: Miring? = null
        for (i in 0 until n) {
            val j = (i + 1) % n; var ux = (h[j * 2] - h[i * 2]).toDouble(); var uy = (h[j * 2 + 1] - h[i * 2 + 1]).toDouble(); val l = hypot(ux, uy); if (l == 0.0) { if (n > 1) continue; ux = 1.0; uy = 0.0 } else { ux /= l; uy /= l }
            var a0 = 1e18; var a1 = -1e18; var b0 = 1e18; var b1 = -1e18
            for (k in 0 until n) { val x = h[k * 2].toDouble(); val y = h[k * 2 + 1].toDouble(); val a = x * ux + y * uy; val b = -x * uy + y * ux; if (a < a0) a0 = a; if (a > a1) a1 = a; if (b < b0) b0 = b; if (b > b1) b1 = b }
            val s = best; if (s == null || (a1 - a0) * (b1 - b0) < s.a * s.b) { val ca = (a0 + a1) / 2; val cb = (b0 + b1) / 2; best = Miring(ca * ux - cb * uy, ca * uy + cb * ux, ux, uy, a1 - a0, b1 - b0) }
        }
        return best!!
    }

    fun luas(p: FloatArray): Double { var s = 0.0; val n = p.size / 2; for (i in 0 until n) { val j = (i + 1) % n; s += p[i * 2].toDouble() * p[j * 2 + 1] - p[j * 2].toDouble() * p[i * 2 + 1] }; return abs(s) / 2 }

    /** Luas irisan dua segi empat cembung (Sutherland-Hodgman). */
    fun irisan(a: FloatArray, b: FloatArray): Double {
        var s = 0.0; for (i in 0 until 4) { val j = (i + 1) % 4; s += b[i * 2].toDouble() * b[j * 2 + 1] - b[j * 2].toDouble() * b[i * 2 + 1] }
        val arah = if (s >= 0) 1.0 else -1.0; var p = a
        for (i in 0 until 4) {
            val j = (i + 1) % 4; val x0 = b[i * 2]; val y0 = b[i * 2 + 1]; val dx = (b[j * 2] - x0).toDouble(); val dy = (b[j * 2 + 1] - y0).toDouble(); val n = p.size / 2; if (n == 0) return 0.0
            val o = ArrayList<Float>(n * 2 + 4); fun sisi(k: Int) = arah * (dx * (p[k * 2 + 1] - y0) - dy * (p[k * 2] - x0))
            for (k in 0 until n) {
                val m = (k + 1) % n; val u = sisi(k); val v = sisi(m)
                if (u >= 0) { o.add(p[k * 2]); o.add(p[k * 2 + 1]) }
                if ((u >= 0) != (v >= 0)) { val t = (u / (u - v)).toFloat(); o.add(p[k * 2] + t * (p[m * 2] - p[k * 2])); o.add(p[k * 2 + 1] + t * (p[m * 2 + 1] - p[k * 2 + 1])) }
            }
            p = o.toFloatArray()
        }
        return if (p.size < 6) 0.0 else luas(p)
    }
    /** Bagian yang tertutup, dibanding kotak yang lebih kecil. */
    fun tumpuk(a: FloatArray, b: FloatArray) = irisan(a, b) / maxOf(1.0, minOf(luas(a), luas(b)))
    /** Irisan dibanding gabungan: 1 kalau kotaknya sama persis. */
    fun iou(a: FloatArray, b: FloatArray): Double { val i = irisan(a, b); return i / maxOf(1.0, luas(a) + luas(b) - i) }
    /** Bagian dari a yang tertutup b. */
    fun tertutup(a: FloatArray, b: FloatArray) = irisan(a, b) / maxOf(1.0, luas(a))
    /** Kotak yang sama dengan tepi dilebarkan [d] piksel ke segala arah. */
    fun lebarkan(q: FloatArray, d: Double): FloatArray {
        fun arah(a: Int, b: Int): DoubleArray { val x = (q[b * 2] - q[a * 2]).toDouble(); val y = (q[b * 2 + 1] - q[a * 2 + 1]).toDouble(); val n = hypot(x, y); return if (n < 1e-6) doubleArrayOf(0.0, 0.0) else doubleArrayOf(x / n * d, y / n * d) }
        val u = arah(0, 1); val v = arah(0, 3); val o = q.copyOf()
        for ((i, s) in listOf(-1 to -1, 1 to -1, 1 to 1, -1 to 1).withIndex()) { o[i * 2] += (s.first * u[0] + s.second * v[0]).toFloat(); o[i * 2 + 1] += (s.first * u[1] + s.second * v[1]).toFloat() }
        return o
    }
}
