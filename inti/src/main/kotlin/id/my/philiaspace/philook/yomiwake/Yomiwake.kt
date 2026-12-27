package id.my.philiaspace.philook.yomiwake

import id.my.philiaspace.philook.inti.Halaman
import id.my.philiaspace.philook.inti.Kamus
import java.nio.ByteBuffer

/**
 * Yomiwake memotong kalimat Jepang dan memilih kata kamus serta bacaan yang tepat untuk tiap potongannya.
 *
 * Model dan aturannya disalin dari proyek Yomiwake; cara memperbaruinya ada di CLAUDE.md. Modelnya dibuka saat pertama dipakai.
 */
class Yomiwake(private val kamus: Kamus, model: () -> ByteArray, onnx: () -> ByteBuffer, bin: () -> ByteBuffer) {
    /** [dari]: tulisan lain yang menuju halaman ini. [langkah]: jejak konjugasinya. [makna]: nomor arti yang dipakai di kalimat ini, atau -1 kalau tidak yakin. */
    class Kata(val h: Halaman, val langkah: List<String>, val dari: String?, val makna: Int = -1)
    /** Huruf [mulai] sampai [akhir]. [kata] kosong untuk tanda baca dan kata di luar kamus, dan lebih dari satu kalau dirangkai. */
    class Potongan(val mulai: Int, val akhir: Int, val kata: List<Kata>)

    private val model by lazy { Model(model()) }
    private val kosakata by lazy { Kosakata(kamus, this.model) }
    private val kisi by lazy { Kisi(kamus, kosakata) }
    private val pemilih by lazy { Pemilih(this.model) }
    private val otak by lazy { Otak(kamus, onnx(), bin()) }

    /**
     * [mentah]: tanpa aturan potong, seperti yang dipilih modelnya. [tampil]: halaman yang nanti ditampilkan untuk kata itu, karena
     * artinya bisa ditulis berbeda di ejaan lain. [cepat]: tanpa jaringan saraf. Potongannya sama, tetapi bacaan yang diperebutkan
     * lebih sering salah dan artinya tidak dipilihkan.
     */
    @Synchronized fun baca(teks: String, mentah: Boolean = false, cepat: Boolean = false, tampil: (Halaman, String) -> Halaman = { h, _ -> h }): List<Potongan> {
        val o = ArrayList<Potongan>(); var a = 0
        while (a < teks.length) {
            val z = batas(teks, a); val t = teks.substring(a, z); val (jalur, sidik) = pilih(t, cepat)
            for (r in if (mentah) Rangkai.mentah(jalur) else Rangkai.susun(t, jalur)) o.add(Potongan(a + r.a, a + r.z, r.kata.mapIndexed { i, x -> Kata(x.lema!!.h, if (i == 0) bentuk(r) else x.rantai.langkah, x.dari, if (i > 0) -1 else sidik[x.a]?.let { otak.arti(it, tampil(x.lema.h, t.substring(r.a, r.z))) } ?: -1) }))
            a = z
        }
        return o
    }

    /** Potongan terbaik menurut CRF, dengan kata yang dipilih ulang oleh otak, beserta sidik tiap kata menurut huruf awalnya. */
    private fun pilih(t: String, cepat: Boolean): Pair<List<Simpul>, Map<Int, Otak.Kata>> {
        val s = kisi.susun(t); val j = pemilih.pilih(t, s, !cepat); val jalur = j.pilihan.map { s[it] }.toMutableList(); if (cepat) return jalur to emptyMap()
        val kata = jalur.withIndex().filter { it.value.lema != null }.map { it.index to Otak.Kata(it.value.a, it.value.z) }; otak.baca(t, kata.map { it.second })
        for ((n, k) in kata) {
            // Kata yang sama bisa muncul beberapa kali dengan jejak konjugasi berbeda, jadi peluangnya dijumlahkan dulu.
            val c = LinkedHashMap<Int, DoubleArray>(); for ((i, x) in s.withIndex()) if (x.a == k.a && x.z == k.z && x.lema != null) { val e = c.getOrPut(x.lema.h.id) { doubleArrayOf(.0, i.toDouble()) }; e[0] += j.peluang[i]; if (j.peluang[i] > j.peluang[e[1].toInt()]) e[1] = i.toDouble() }
            val baru = otak.pilih(k, c.values.map { val x = s[it[1].toInt()]; Triple(x, x.lema!!.kunci, it[0]) }.sortedByDescending { it.third }) ?: continue
            if (baru.lema!!.h.id != jalur[n].lema!!.h.id) jalur[n] = baru
        }
        return jalur to kata.associate { it.second.a to it.second }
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
