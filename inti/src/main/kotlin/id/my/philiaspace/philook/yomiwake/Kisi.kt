package id.my.philiaspace.philook.yomiwake

import id.my.philiaspace.philook.inti.Halaman
import id.my.philiaspace.philook.inti.Kamus
import id.my.philiaspace.philook.inti.Temuan

/** Satu potongan yang mungkin: huruf [a]..[z]. Tanpa [lema] berarti di luar kamus, dan [luar] menyebut jenisnya (lihat [Kisi]). */
internal class Simpul(val a: Int, val z: Int, val lema: Lema?, val luar: Int, val rantai: Rantai, val olah: Int = 0, val sama: Boolean = false, val dari: String? = null, val longgar: Boolean = false) {
    /** Berakhir di tengah suku kata (きょ|う). Hanya dipakai kalau bunyi panjang di belakangnya ikut diambil. */
    var terpotong = false
    val alihan get() = dari != null
    fun panjangkan(z: Int) = Simpul(a, z, lema, luar, rantai, olah, sama, dari, true)
}

/** Mengumpulkan semua potongan yang mungkin di sebuah kalimat, termasuk bentuk lisan yang tidak dikenali mesin kamusnya. */
internal class Kisi(private val kamus: Kamus, private val kata: Kosakata) {
    companion object {
        /** Jenis potongan di luar kamus. */
        const val TANDA = 1; const val KANJI = 2; const val KATAKANA = 3; const val HIRAGANA = 4; const val ANGKA = 6; const val LATIN = 7

        private const val KECIL = "ぁぃぅぇぉゃゅょゎァィゥェォッャュョヮー"; private const val VOKAL_KECIL = "ぁぃぅぇぉァィゥェォ"; private const val VOKAL = "あいうえおアイウエオ"

        /** Bentuk tata bahasa yang tidak dikenali mesin konjugasi: tulisan, kata, rantai. */
        private val TAMBAHAN = arrayOf(
            Triple("でした", "です", "-た"), Triple("し", "する", "continuative"),
            Triple("ではありません", "ではない", "negative|-ます"), Triple("じゃありません", "じゃない", "negative|-ます"),
            Triple("ではありませんでした", "ではない", "-た|negative|-ます"), Triple("じゃありませんでした", "じゃない", "-た|negative|-ます"),
        )
        /** Yang menempel ke pangkal ingkar: 行か + なければならない. */
        private val INGKAR = arrayOf("なけれ", "なくて", "なくちゃ", "なきゃ", "ずに", "ざる", "ねば")

        /** ーー di ujung tanpa tanda seru adalah garis putus (まさかーー), bukan bunyi panjang. */
        fun garisPutus(t: String, a: Int, z: Int) = z - a >= 2 && t[a] == 'ー' && t[z - 1] == 'ー' && (z >= t.length || t[z] !in "！!？?")

        /** Huruf kecil di z menyambung suku kata sebelumnya, kecuali kalau hanya pemanjang di ujung (すごぉ、 助けてっ). */
        private fun sambung(t: String, z: Int): Boolean {
            if (z >= t.length || t[z] !in KECIL) return false; if (t[z] in "ゃゅょゎャュョヮ") return true
            var q = z; while (q < t.length && t[q] in "ぁぃぅぇぉァィゥェォッー") q++
            return q < t.length && Huruf.bisaKata(t[q]) || Huruf.katakana(t[z - 1]) && t[z] != 'ッ'
        }

        /** Panjang ekor pemanjang di z (思う|ーー, ね|ぇ, もう|っ). っ hanya dihitung kalau tidak menggandakan huruf di belakangnya. */
        private fun ekor(t: String, z: Int): Int {
            var e = z; val l = t.length
            while (e < l) {
                val c = t[e]; val d = t.getOrNull(e + 1)
                val lanjut = c == 'ー' || (c == '〜' || c == '～') && e > 0 && (Huruf.hiragana(t[e - 1]) || t[e - 1] == 'ー') && (d == null || !Huruf.bisaKata(d) && Huruf.jenis(d) == Huruf.LAIN) ||
                    c in VOKAL_KECIL && e > 0 || (c == 'っ' || c == 'ッ') && (d == null || !Huruf.bisaKata(d) || d in "っッー")
                if (!lanjut) break; e++
            }
            return if (garisPutus(t, z, e)) 0 else e - z
        }
    }

    private val kosong = kata.rantai("")
    private val tambahan by lazy { TAMBAHAN.mapNotNull { (t, k, r) -> kamus.tepat(k, k)?.let { Triple(t, kata.lema(it), kata.rantai(r)) } } }

    private fun simpul(a: Int, z: Int, t: Temuan, longgar: Boolean = false) = Simpul(a, z, kata.lema(t.h), 0, kata.rantai(t.langkah.joinToString("|")), t.olah, t.dasar == (t.dari ?: t.h.kata), t.dari, longgar)

    private class Isi { val m = LinkedHashMap<Long, Simpul>(); fun kunci(x: Simpul) = x.z.toLong() shl 32 or x.lema!!.h.id.toLong(); fun ada(x: Simpul) = m[kunci(x)]; fun taruh(x: Simpul) { m[kunci(x)] = x }; fun kalauKosong(x: Simpul) { m.putIfAbsent(kunci(x), x) } }

    /** Tulisan yang bunyinya dipanjangin: すごーい, かっわいい, へぇ, おねーさん, ありがとー. */
    private fun bunyiPanjang(t: String, i: Int, m: Isi) {
        val l = minOf(t.length, i + 18)
        // 0: buang pemanjangnya. 1: ganti dengan vokal penuh. 2: buang っ penekan di depan huruf yang biasa digandakan.
        for (cara in 0..2) {
            val s = StringBuilder(); val ke = IntArray(40); var beda = 0; ke[0] = i
            for (p in i until l) {
                val c = t[p]; if (!Huruf.bisaKata(c) && c != '〜' && c != '～') break
                val q = if (s.isNotEmpty()) s.last() else '\u0000'; val ada = s.isNotEmpty(); val d = if (p + 1 < l) t[p + 1] else null
                val panjang = c == 'ー' && ada && (Huruf.hiragana(q) || q >= '\u3400'); val v = VOKAL_KECIL.indexOf(c)
                val kecil = v in 0..4 && ada && Huruf.vokal(q) == v && Huruf.hiragana(q)
                val tekan = c == 'っ' && ada && d != null && d !in "かきくけこさしすせそたちつてとぱぴぷぺぽ"
                if (cara == 0 && (panjang || kecil || tekan) || cara == 1 && (tekan || panjang && Huruf.vokal(q) < 0) || cara == 2 && c == 'っ' && ada && d != null && d in "つかきくさすせ") { beda++; ke[s.length] = p + 1; continue }
                if (cara == 1 && (panjang || kecil)) {
                    val w = Huruf.vokal(q); s.append(if (kecil) VOKAL[v] else if (w == 3) (if (beda % 2 == 0) 'え' else 'い') else if (w == 4) 'う' else VOKAL[w]); beda++
                } else s.append(c)
                ke[s.length] = p + 1
            }
            if (beda == 0 || s.isEmpty()) continue; val u = s.toString()
            for (f in kamus.semua(u)) {
                val n = f.cocok.length; if (n > u.length || f.olah > 1) continue; val z = ke[n]
                if (z - i <= n && cara != 1 || sambung(t, z) && ekor(t, z) == 0) continue
                val berubah = (0 until n).any { x -> ke[x + 1] - ke[x] > 1 || cara == 1 && u[x] != t[minOf(t.length - 1, ke[x + 1] - 1)] }
                if (berubah && (n > 1 || f.cocok[0] >= '\u3400')) m.kalauKosong(simpul(i, z, f, true))
            }
        }
    }

    /** Singkatan lisan: すんの = するの, 行こっ = 行こう, やばっ = やばい, 見たげる = 見てあげる. */
    private fun singkatan(t: String, i: Int, m: Isi) {
        val l = minOf(t.length, i + 18)
        for (p in i + 1 until l) {
            val c = t[p]; val q = t[p - 1]; val d = t.getOrNull(p + 1); if (!Huruf.bisaKata(q)) break
            val ganti = ArrayList<String>(); var berhentiDiSini = true
            if (c == 'ん' && d != null && d in "のなじ") ganti += "る"
            if (c == 'っ' && (d == null || !Huruf.bisaKata(d))) { if (Huruf.vokal(q) == 4) ganti += "う"; ganti += "い" }
            if ((c == 'た' || c == 'だ') && d == 'げ') { ganti += if (c == 'た') "てあ" else "であ"; berhentiDiSini = false }
            for (x in ganti) {
                val letak = p - i + x.length
                for (f in kamus.semua(t.substring(i, p) + x + t.substring(p + 1, l))) {
                    val n = f.cocok.length; if (if (berhentiDiSini) n != letak else n <= letak) continue
                    if (x == "る" && f.langkah.isNotEmpty() && !f.langkah[0].startsWith("-いる")) continue
                    val z = i + n - (x.length - 1); if (!sambung(t, z)) m.kalauKosong(simpul(i, z, f, true))
                }
            }
        }
    }

    /** Pangkal kata kerja yang diikuti bentuk ingkar: 行か + なければならない, 寝 + ないといけない. */
    private fun pangkalIngkar(t: String, i: Int, temuan: List<Temuan>, m: Isi) {
        val l = t.length
        fun ingkar(p: Int) = INGKAR.any { t.startsWith(it, i + p) }
        fun pangkal(p: Int, f: Temuan) = m.kalauKosong(Simpul(i, i + p, kata.lema(f.h), 0, kata.rantai("mizenkei"), f.olah, false, f.dari))
        for (f in temuan) {
            val p = f.dasar.length; if (p < 1 || f.langkah.isEmpty() || i + p >= l || f.cocok.length <= p) continue
            val u = "うくぐすつぬぶむる".indexOf(f.dasar[p - 1]); if (u < 0 || t[i + p - 1] != "わかがさたなばまら"[u] || !t.startsWith(f.dasar.substring(0, p - 1), i)) continue
            if (ingkar(p)) pangkal(p, f)
        }
        for (f in temuan) {
            val p = f.dasar.length - 1; if (p < 1 || f.langkah.isEmpty() || i + p >= l || f.cocok.length <= p || f.dasar[p] != 'る' || "v1" !in f.aturan || !t.startsWith(f.dasar.substring(0, p), i)) continue
            if (t.startsWith("ないと", i + p) && i + p + 3 < l && t[i + p + 3] in "いだなダ" || ingkar(p)) pangkal(p, f)
        }
    }

    fun susun(t: String): List<Simpul> {
        val o = ArrayList<Simpul>(); val l = t.length
        for (i in 0 until l) {
            val c = t[i]; if (!Huruf.bisaKata(c) || c in KECIL) continue
            var z = i; while (z < l && z - i < 20 && Huruf.bisaKata(t[z])) z++
            val temuan = kamus.semua(t.substring(i, z)); val m = Isi()
            for (f in temuan) {
                val akhir = i + f.cocok.length; val terpotong = sambung(t, akhir); if (terpotong && ekor(t, akhir) == 0) continue
                if (f.cocok.length > 2 && f.cocok.endsWith("ざる") && (t.startsWith("を得", akhir) || t.startsWith("をえ", akhir))) continue
                val x = simpul(i, akhir, f); x.terpotong = terpotong; val y = m.ada(x)
                if (y == null || x.olah < y.olah || x.olah == y.olah && y.alihan && !x.alihan) m.taruh(x)
            }
            pangkalIngkar(t, i, temuan, m); bunyiPanjang(t, i, m); singkatan(t, i, m)
            // Ekor pemanjang ikut ke kata di depannya: 思うー, もうっ, ねぇ.
            for (y in m.m.values.toList()) { val e = ekor(t, y.z); if (e > 0 && y.z < l) m.kalauKosong(y.panjangkan(y.z + e)) }
            for ((s, h, r) in tambahan) if (t.startsWith(s, i)) m.taruh(Simpul(i, i + s.length, h, 0, r, sama = true))
            // Paling banyak 24 halaman untuk tiap panjang potongan.
            for (x in m.m.values.filter { !it.terpotong }.groupBy { it.z }.toSortedMap().values)
                o += x.sortedWith(compareBy({ it.olah }, { it.lema!!.peringkat }, { it.lema!!.h.kata }, { it.lema!!.h.baca })).take(24)
        }
        luarKamus(t, o); return o
    }

    private fun luarKamus(t: String, o: MutableList<Simpul>) {
        val l = t.length; var i = 0; fun taruh(a: Int, z: Int, jenis: Int) { o.add(Simpul(a, z, null, jenis, kosong)) }
        while (i < l) {
            val j = Huruf.jenis(t[i])
            if (j == Huruf.ANGKA || j == Huruf.LATIN) { val a = i; while (i < l && Huruf.jenis(t[i]) == j) i++; taruh(a, i, if (j == Huruf.ANGKA) ANGKA else LATIN); continue }
            if (j == Huruf.LAIN) { taruh(i, i + 1, TANDA); i++; continue }
            val kt = j == Huruf.KATAKANA || j == Huruf.PANJANG; var e = i
            while (e < l) { val q = Huruf.jenis(t[e]); if (if (kt) q == Huruf.KATAKANA || q == Huruf.PANJANG else q == j || j == Huruf.HIRAGANA && q == Huruf.PANJANG) e++ else break }
            if (kt) { taruh(i, e, KATAKANA); if (e - i > 1) taruh(i, i + 1, KATAKANA) } else for (x in i + 1..minOf(e, i + 4)) taruh(i, x, if (j == Huruf.KANJI) KANJI else HIRAGANA)
            i++
        }
    }
}
