package id.my.philiaspace.philook.inti

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.text.Normalizer

/** Memilih rangkaian huruf yang paling cocok dengan gambar sekaligus paling masuk akal menurut kamus (Viterbi). */
class Pembetul(berkas: Berkas, private val huruf: Abjad) {
    private val b: ByteBuffer = berkas.buka("kamus/katamata.bin").order(ByteOrder.LITTLE_ENDIAN)
    private val n = b.getInt(0); private val hAwal = 8 + 4 * n; private val cAwal = hAwal + 2 * n
    private fun mulai(i: Int) = b.getInt(4 + 4 * i)
    private fun panjang(i: Int) = mulai(i + 1) - mulai(i)
    private fun harga(i: Int) = (b.getShort(hAwal + 2 * i).toInt() and 0xffff) / 4000.0
    private fun di(i: Int, k: Int): Int { val m = mulai(i); return if (m + k >= mulai(i + 1)) -1 else b.getChar(cAwal + 2 * (m + k)).code }

    /** Rentang kata di [a, z) yang huruf ke-k-nya c. Semua kata di rentang itu sudah sama sampai huruf k-1. */
    private fun turun(a: Int, z: Int, k: Int, c: Int): Long {
        var l = a; var r = z; while (l < r) { val m = (l + r) ushr 1; if (di(m, k) < c) l = m + 1 else r = m }
        val p = l; r = z; while (l < r) { val m = (l + r) ushr 1; if (di(m, k) <= c) l = m + 1 else r = m }
        return (p.toLong() shl 32) or l.toLong()
    }

    private val normal = HashMap<Int, String>()
    /** Huruf dalam bentuk bakunya (ｶ -> カ). Selalu satu huruf, jadi panjang teks selalu sama dengan jumlah huruf yang terbaca. */
    fun baku(i: Int): String = synchronized(normal) { normal.getOrPut(i) { val x = huruf[i]; val y = Normalizer.normalize(x, Normalizer.Form.NFKC); if (y.length == 1) y else if (x.length == 1) x else LANGKA[x] ?: "〓" } }

    private fun calon(q: Huruf): LinkedHashMap<String, Double> {
        val m = q.puncak; val d = LinkedHashMap<Int, Double>()
        for ((i, p) in q.k) if (p / m >= .016 || p == m) d[i] = (p / m).toDouble()
        for ((i, p) in d.entries.map { it.key to it.value }) if (p > .2) KEMBAR[huruf[i]]?.forEach { (y, r) -> val j = huruf.nomor(y); d[j] = maxOf(d[j] ?: 0.0, p * r * .162) }
        val o = LinkedHashMap<String, Double>(); for ((i, p) in d) o[baku(i)] = -Math.log(maxOf(p, 1e-6)); return o
    }

    /** Hasil: potongan kata, urut. Panjang gabungannya sama dengan jumlah huruf. */
    fun benahi(U: List<Huruf>): List<String> = susun(U.map { calon(it) }, .614, false)

    /**
     * Kamus sebagai wasit: huruf yang lebih yakin dari [kunci] tidak disentuh, simbol tidak pernah menjadi huruf, angka tetap angka,
     * dan huruf yang diragukan hanya boleh berubah di dalam kata yang panjangnya dua huruf atau lebih.
     */
    fun wasit(U: List<Huruf>, kunci: Float, a: Double = .8): List<String> {
        val atas = U.map { huruf[it.atas].let { s -> if (s.length == 1) s[0] else '〓' } }
        return susun(U.mapIndexed { i, q ->
            val m = q.puncak; val angka = Rupa.angka(atas[i])
            if (m >= kunci || Rupa.simbol(atas[i]) && m >= .3f || angka && (m >= .9f || m >= .6f && (i > 0 && Rupa.angka(atas[i - 1]) || i + 1 < U.size && Rupa.angka(atas[i + 1])))) linkedMapOf(baku(q.atas) to 0.0) else calon(q)
        }, a, true)
    }

    @Synchronized private fun susun(C: List<LinkedHashMap<String, Double>>, tebak: Double, ketat: Boolean): List<String> {
        val N = C.size
        class S(val harga: Double, val dari: Int, val teks: String, val lepas: Boolean)
        class J(val a: Int, val z: Int, val g: Double, val t: String)
        val B = arrayOfNulls<S>(N + 1); B[0] = S(0.0, -1, "", false)
        for (i in 0 until N) {
            val s0 = B[i] ?: continue; val z = s0.harga
            val utama = C[i].entries.minByOrNull { it.value }!!.key
            for ((x, p) in C[i]) {
                if (ketat && x != utama) continue
                val c = x[0]; val w = z + (if (ketat) 0.0 else tebak * p) + (if (Kana.kanji(c) && c != 'ヶ' && c != '〆') 15.97 else if (Kana.hiragana(c) || Kana.katakana(c)) 2.362 else 7.864) * (if (s0.lepas) .615 else 1.0)
                if (B[i + 1].let { it == null || w < it.harga }) B[i + 1] = S(w, i, x, true)
            }
            var s = listOf(J(0, n, 0.0, ""))
            for (j in i until minOf(N, i + 16)) {
                val s2 = ArrayList<J>()
                for (v in s) for ((x, p) in C[j]) { if (x.length != 1) continue; val r = turun(v.a, v.z, j - i, x[0].code); val a = (r ushr 32).toInt(); val e = r.toInt(); if (a < e) s2.add(J(a, e, v.g + tebak * p, v.t + x)) }
                if (s2.isEmpty()) break
                s2.sortBy { it.g }; s = if (s2.size > 40) s2.subList(0, 40).toList() else s2
                for (v in s) if (panjang(v.a) == j - i + 1 && (!ketat || j > i || v.t == utama)) { val w = z + v.g + .864 + .302 * harga(v.a) + (if (v.t.length == 1) 1.2 else 0.0); if (B[j + 1].let { it == null || w < it.harga }) B[j + 1] = S(w, i, v.t, false) }
            }
        }
        val o = ArrayList<String>(); var i = N; while (i > 0) { val s = B[i]!!; o.add(s.teks); i = s.dari }; o.reverse(); return o
    }

    companion object {
        private val LANGKA = mapOf("𠮷" to "吉", "𠮟" to "叱")
        private val KEMBAR = HashMap<String, HashMap<String, Double>>().apply {
            fun kembar(s: String, r: Double) { for (x in s) for (y in s) if (x != y) getOrPut(x.toString()) { HashMap() }.let { m -> m[y.toString()] = maxOf(r, m[y.toString()] ?: 0.0) } }
            "カ力 ロ口 ニ二 タ夕 エ工 ト卜 ハ八 へヘ べベ ぺペ りリ ー一 ミ三 チ千 ッツ っつ ャヤ ュユ ョヨ ゃや ゅゆ ょよ ァア ィイ ゥウ ェエ ォオ ぁあ ぃい ぅう ぇえ ぉお ヮワ ヶケ 日目曰 〇0○O".split(' ').forEach { kembar(it, .12) }
            "ー-一—―_~〜ｰ1丨| シツ ソンリ ヌス クケワタ コユ ウワラ テチ ナメ セヤ マア レル ノ/ノ 干千 土士 未末 大犬太 王玉 人入 鳥烏 さき ほは るろ ねれわ めぬ いり こご".split(' ').forEach { kembar(it, .012) }
            "かきくけこさしすせそたちつてとはひふへほカキクケコサシスセソタチツテトハヒフヘホ".zip("がぎぐげござじずぜぞだぢづでどばびぶべぼガギグゲゴザジズゼゾダヂヅデドバビブベボ").forEach { (a, b) -> kembar("$a$b", .05) }
            "はばぱ ひびぴ ふぶぷ へべぺ ほぼぽ ハバパ ヒビピ フブプ ヘベペ ホボポ".split(' ').forEach { kembar(it, .08) }
        }
    }
}
