package id.my.philiaspace.philook.inti

import java.util.zip.Inflater

/**
 * Kamus nama dari JMnedict JP-ID: tempat, orang, perusahaan, dan seterusnya. Terpisah dari kosakata: isinya ratusan ribu nama yang
 * tulisannya sering bentrok dengan kata biasa, jadi hanya dipakai di belakang kosakata dan selalu diberi tanda.
 *
 * Berkasnya disusun alat/nama.mjs: baris terurut menurut tulisan lalu bacaan yang lazim, dikompres per blok.
 */
class KamusNama(berkas: Berkas) {
    private val isi = Paket(berkas.buka("nama/isi.bin"))
    private val kunci = Paket(berkas.buka("nama/kunci.bin"))
    private val urutBaca = Angka(berkas.buka("nama/urut-baca.bin"))
    private val saring = berkas.buka("nama/saring.bin")
    val jumlah get() = urutBaca.jumlah
    private val simpan = object : LinkedHashMap<Int, List<String>>(32, .75f, true) { override fun removeEldestEntry(e: Map.Entry<Int, List<String>>) = size > 24 }

    private fun blok(n: Int): List<String> = synchronized(simpan) {
        simpan.getOrPut(n) {
            val m = isi.bita(n); val inf = Inflater(true); val o = java.io.ByteArrayOutputStream(m.size * 4); val b = ByteArray(8192); inf.setInput(m + 0)
            while (!inf.finished()) { val k = inf.inflate(b); if (k == 0 && inf.needsInput()) break; o.write(b, 0, k) }
            inf.end(); String(o.toByteArray(), Charsets.UTF_8).split('\n')
        }
    }
    private fun baris(n: Int) = blok(n / PER_BLOK)[n % PER_BLOK]
    private fun tulisanDi(n: Int) = baris(n).substringBefore('\t')
    private fun bacaanDi(n: Int) = baris(n).split('\t', limit = 3).let { Kana.hira(it[1].ifEmpty { it[0] }) }
    private fun kenal(n: Int) = baris(n).substringAfterLast('\t').toIntOrNull() ?: 0

    fun halaman(id: Int): Halaman {
        val (kata, baca, jenis, arti, kenal) = baris(id - DASAR).split('\t')
        return Halaman(id, listOf(kata, baca, arti, jenis.replace(' ', '|'), "", "", "", "", Kana.romaji(baca.ifEmpty { kata }), "", "", "", "", kenal).joinToString("\t"))
    }

    /** Mungkinkah [s] sebuah nama? Kadang salah menjawab ya, tidak pernah salah menjawab tidak. */
    private fun mungkin(s: CharSequence): Boolean {
        var h = 0; var g = 7; for (c in s) { h = h * 31 + c.code; g = (g xor c.code) * 0x01000193 }
        val bit = saring.capacity().toLong() * 8
        for (j in 0 until 8) { val p = ((h + j * g + j * j).toLong() and 0xffffffffL) % bit; if (saring.get((p shr 3).toInt()).toInt() and (1 shl (p and 7).toInt()) == 0) return false }
        return true
    }

    private inline fun pertama(jumlah: Int, sebelum: (Int) -> Boolean): Int { var a = 0; var z = jumlah; while (a < z) { val m = (a + z) ushr 1; if (sebelum(m)) a = m + 1 else z = m }; return a }
    /** Baris pertama yang tulisannya tidak di depan [s]. */
    private fun letak(s: String): Int {
        val b = maxOf(0, pertama(kunci.jumlah) { kunci.teks(it) < s } - 1); val l = blok(b); var i = 0
        while (i < l.size && l[i].substringBefore('\t') < s) i++
        return b * PER_BLOK + i
    }

    /** Semua bacaan nama yang tulisannya persis [s], dari yang paling lazim. */
    fun tulisan(s: String): List<Halaman> {
        if (s.isEmpty() || !mungkin(s)) return emptyList()
        val o = ArrayList<Halaman>(); var n = letak(s); while (n < jumlah && tulisanDi(n) == s) o.add(halaman(DASAR + n++)); return o
    }

    /** Nama yang bacaannya persis [kana], yang paling dikenal di depan. */
    fun bacaan(kana: String, maks: Int): List<Halaman> {
        val h = Kana.hira(kana); if (h.isEmpty()) return emptyList()
        val a = pertama(jumlah) { bacaanDi(urutBaca[it]) < h }; val o = ArrayList<Pair<Int, Int>>()
        var i = a; while (i < jumlah && o.size < 400) { val n = urutBaca[i++]; if (bacaanDi(n) != h) break; o.add(n to kenal(n)) }
        return o.sortedWith(compareBy({ -it.second }, { it.first })).take(maks).map { halaman(DASAR + it.first) }
    }

    /** Nama yang tulisannya diawali [s], yang paling dikenal di depan. Satu bacaan untuk satu tulisan. */
    fun awalan(s: String, maks: Int): List<Halaman> {
        if (s.isEmpty()) return emptyList(); val o = ArrayList<Pair<Int, Int>>(); var n = letak(s); var lalu = ""
        while (n < jumlah && o.size < 300) { val t = tulisanDi(n); if (!t.startsWith(s)) break; if (t != lalu && t != s) o.add(n to kenal(n)); lalu = t; n++ }
        return o.sortedWith(compareBy({ -it.second }, { it.first })).take(maks).map { halaman(DASAR + it.first) }
    }

    companion object {
        /** Nomor halaman nama dimulai dari sini, jauh di atas nomor kosakata. */
        const val DASAR = 100_000_000
        /** Sama dengan alat/nama.mjs. */
        private const val PER_BLOK = 64
    }
}
