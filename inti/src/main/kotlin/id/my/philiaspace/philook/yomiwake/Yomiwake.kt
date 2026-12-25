package id.my.philiaspace.philook.yomiwake

import id.my.philiaspace.philook.inti.Halaman
import id.my.philiaspace.philook.inti.Kamus

/**
 * Yomiwake memotong kalimat Jepang dan memilih kata kamus serta bacaan yang tepat untuk tiap potongannya.
 *
 * Model dan aturannya disalin dari proyek Yomiwake; cara memperbaruinya ada di CLAUDE.md. Modelnya dibuka saat pertama dipakai.
 */
class Yomiwake(private val kamus: Kamus, model: () -> ByteArray) {
    /** [dari]: tulisan lain yang menuju halaman ini. [langkah]: jejak konjugasinya. */
    class Kata(val h: Halaman, val langkah: List<String>, val dari: String?)
    /** Huruf [mulai] sampai [akhir]. [kata] kosong untuk tanda baca dan kata di luar kamus, dan lebih dari satu kalau dirangkai. */
    class Potongan(val mulai: Int, val akhir: Int, val kata: List<Kata>)

    private val model by lazy { Model(model()) }
    private val kosakata by lazy { Kosakata(kamus, this.model) }
    private val kisi by lazy { Kisi(kamus, kosakata) }
    private val pemilih by lazy { Pemilih(this.model) }

    /** [mentah]: tanpa aturan potong, seperti yang dipilih modelnya. */
    @Synchronized fun baca(teks: String, mentah: Boolean = false): List<Potongan> {
        val o = ArrayList<Potongan>(); var a = 0
        while (a < teks.length) {
            val z = batas(teks, a); val t = teks.substring(a, z); val jalur = pemilih.pilih(t, kisi.susun(t))
            for (r in if (mentah) Rangkai.mentah(jalur) else Rangkai.susun(t, jalur)) o.add(Potongan(a + r.a, a + r.z, r.kata.mapIndexed { i, x -> Kata(x.lema!!.h, if (i == 0) bentuk(r) else x.rantai.langkah, x.dari) }))
            a = z
        }
        return o
    }

    /** Bentuk seluruh rangkaiannya: 行かなければならない = harus, ご用意 = hormat. */
    private fun bentuk(r: Rangkaian) = (if (r.kata.size > 1 && r.kata.last().lema!!.h.kata in listOf("御", "お", "ご")) listOf("hormat") else emptyList()) + r.rantai.split('|').filter { it.isNotEmpty() }

    /** Ujung kalimat berikutnya, paling jauh 120 huruf. */
    private fun batas(t: String, a: Int): Int {
        val l = minOf(t.length, a + 120); var koma = -1
        for (i in a until l) {
            val c = t[i]; if (c == '\n' || c in "。！？!?" && (i + 1 >= t.length || t[i + 1] !in "。！？!?」』）)")) return i + 1
            if (Huruf.jenis(c) == Huruf.LAIN) koma = i + 1
        }
        return if (l == t.length) l else if (koma > a) koma else l
    }
}
