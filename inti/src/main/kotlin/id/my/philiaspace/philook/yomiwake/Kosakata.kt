package id.my.philiaspace.philook.yomiwake

import id.my.philiaspace.philook.inti.Halaman
import id.my.philiaspace.philook.inti.Kamus

/** Yang perlu diketahui model tentang sebuah halaman kata. */
internal class Lema(val h: Halaman, val kelas: Int, val huruf: String, val peringkat: Int, val kunci: Int, val sendiri: Int, val ganda: Boolean) {
    val naskah = Huruf.naskah(h.kata)
}

/** Jejak konjugasi, misalnya "-た|-ます". [luar] adalah nomor bentuk terluarnya menurut model. */
internal class Rantai(val teks: String, val luar: Int) {
    val langkah = teks.split('|').filter { it.isNotEmpty() }
    val panjang get() = langkah.size
    val sidik = teks.hashCode()
}

/** Penghubung model dengan kamus. Model mengenali kata dari tulisan dan bacaannya, bukan dari nomor halaman yang berubah di tiap edisi. */
internal class Kosakata(private val kamus: Kamus, private val model: Model) {
    private val golongan = Penomor(model.golongan); private val luar = Penomor(model.luar)
    private val lema = object : LinkedHashMap<Int, Lema>(1024, .75f, true) { override fun removeEldestEntry(e: Map.Entry<Int, Lema>) = size > 6000 }
    private val rantai = HashMap<String, Rantai>()

    private class Penomor(awal: List<String>) {
        private val m = HashMap<String, Int>(); init { for (s in awal) nomor(s) }
        fun nomor(s: String) = m.getOrPut(s) { m.size }
    }

    fun lema(h: Halaman): Lema = lema.getOrPut(h.id) {
        val g = golongan(h.kelas); val k = sidik(h.kata, h.baca)
        Lema(h, golongan.nomor(g), g, kamus.peringkat(h.id), k, if (model.sendiri.binarySearch(k) >= 0) k else 0, model.ganda.binarySearch(k) >= 0)
    }
    fun rantai(s: String): Rantai = rantai.getOrPut(s) { Rantai(s, luar.nomor(s.substringBefore('|'))) }

    companion object {
        /** Potongan nama kelas kata menjadi satu huruf golongan. Yang pertama cocok dipakai. */
        private val GOLONGAN = arrayOf(
            "partikel" to 'P', "kopula" to 'C', "verba bantu" to 'X', "adjektiva bantu" to 'Y', "bantu" to 'X', "penggolong" to 'K', "numeralia" to '9', "sufiks" to 'S', "prefiks" to 'F', "pronomina" to 'O',
            "prenominal (rentaishi)" to 'R', "konjungsi" to 'J', "interjeksi" to 'I', "ungkapan" to 'E', "adjektiva-na" to 'n', "adjektiva-i" to 'i', "kelas yoi" to 'i', "adjektiva 'taru'" to 't',
            "verba suru - termasuk" to 's', "verba suru - kelas khusus" to 's', "verba bantu suru" to 'v', "verba kuru" to 'V', "verba ichidan" to 'V', "verba godan" to 'V', "verba" to 'U',
            "partikel 'to'" to 'A', "adverbia" to 'A', "partikel no" to 'o', "nomina" to 'N',
        )

        fun golongan(kelas: String): String {
            val s = java.util.TreeSet<Char>()
            for (x in kelas.split('|')) { if (x.startsWith("verba transitif") || x.startsWith("verba intransitif")) continue; GOLONGAN.firstOrNull { it.first in x }?.let { s.add(it.second) } }
            if ('V' in s) s.remove('U')
            return if (s.isEmpty()) "?" else s.joinToString("")
        }

        /** Pengenal tetap sebuah kata dari tulisan + bacaannya. */
        fun sidik(kata: String, baca: String): Int {
            var h = 0x811c9dc5.toInt(); for (c in kata) h = (h xor c.code) * 0x01000193
            h = (h xor 9) * 0x01000193; for (c in baca) h = (h xor c.code) * 0x01000193
            h = h xor (h ushr 15); h *= 0x2c1b3c6d; h = h xor (h ushr 12)
            return h and 0x7fffffff or 1
        }
    }
}
