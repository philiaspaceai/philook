package id.my.philiaspace.philook.inti

/** Kata untuk beranda. Lima kata per hari, berganti tiap hari, dan baru berulang setelah semuanya kebagian. */
object Harian {
    class Kata(val kata: String, val baca: String, val bagian: List<Pair<String, String>>)

    val semua: List<Kata> by lazy {
        Harian::class.java.getResourceAsStream("/kata-harian.txt")!!.use { it.readBytes() }.toString(Charsets.UTF_8).split('\n').filter { '|' in it }.map { b ->
            val f = b.split('|'); Kata(f[0], f[1], f.drop(2).map { x -> x.substringBefore('=') to x.substringAfter('=') })
        }
    }

    /** `hari` = jumlah hari sejak 1970 menurut jam HP. */
    fun untuk(hari: Long, n: Int = 5): List<Kata> {
        val s = semua; val langkah = 37 // tidak punya faktor bersama dengan jumlah kata, jadi urutannya teracak rapi
        var l = langkah; while (fpb(l, s.size) != 1) l++
        return (0 until n).map { s[(((hari * n + it) % s.size * l) % s.size).toInt()] }
    }
    private fun fpb(a: Int, b: Int): Int = if (b == 0) a else fpb(b, a % b)
}
