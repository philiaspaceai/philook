package id.my.philiaspace.philook.inti

/** Sepotong kata di dalam kalimat atau baris foto. [temuan] kosong untuk tanda baca dan kata yang tidak ada di kamus. */
class Potong(val mulai: Int, val akhir: Int, val teks: String, val temuan: Temuan?)

/** Memecah kalimat menjadi kata kamus. Yang memilih potongan dan bacaannya adalah Yomiwake. */
class Pemecah(private val kamus: Kamus) {
    /** Baris foto yang sama dipecah berkali-kali: untuk menyambung kotaknya, untuk hasil sementara, lalu untuk hasil akhir. */
    private val simpan = object : LinkedHashMap<String, List<Potong>>(64, .75f, true) { override fun removeEldestEntry(e: Map.Entry<String, List<Potong>>) = size > 300 }

    /** Satu kata utuh, yang paling umum. */
    fun kata(s: String): Temuan? = kamus.sentuh(s).firstOrNull { it.cocok == s }

    private val hormat = Hormat(kamus)

    /** [cepat]: cukup potongannya, untuk hasil sementara dan untuk memeriksa sambungan. Hasil lengkap yang sudah ada tetap dipakai. */
    fun pecah(teks: String, cepat: Boolean = false): List<Potong> = synchronized(simpan) { simpan[teks] ?: if (cepat) simpan[CEPAT + teks] else null }
        ?: potong(kamus, teks, cepat = cepat).let { nama(teks, majemuk(teks, hormat.rapikan(teks, it))) }.also { synchronized(simpan) { simpan[if (cepat) CEPAT + teks else teks] = it } }

    /**
     * Kata kerja majemuk yang dipecah Yomiwake disatukan lagi kalau ada di kamus, karena arti potongannya menyesatkan: 使いきれる berarti
     * "bisa menghabiskan", bukan "memakai" + "putus". Kalau tidak ada, bagian keduanya memakai artinya sebagai akhiran.
     */
    private fun majemuk(teks: String, p: List<Potong>): List<Potong> {
        val o = ArrayList<Potong>(p.size); var i = 0; val m = kamus.majemuk
        while (i < p.size) {
            val x = p[i]; var pakai = 1; var jadi = x
            if (sambung(x) && i + 1 < p.size) for (j in minOf(p.size, i + 3) downTo i + 2) {
                if (!(i + 1 until j).all { ekor(p[it]) } || !(i + 1 until j - 1).all { sambung(p[it]) }) continue; val s = teks.substring(x.mulai, p[j - 1].akhir)
                val t = m.utuh(s, x.teks, x.temuan!!.h) ?: continue; val h = lazim(kamus, t.h, s); jadi = Potong(x.mulai, p[j - 1].akhir, s, Temuan(h, s, t.dasar, 0, t.langkah, t.dari.takeIf { _ -> h === t.h })); pakai = j - i; break
            }
            val d = o.lastOrNull(); val t = x.temuan
            if (pakai == 1 && t != null && d != null && ekor(x) && sambung(d) && (d.temuan!!.langkah.isNotEmpty() || t.h.kata in Majemuk.SETELAH_BENDA)) m.sufiks(t.h)?.let { jadi = Potong(x.mulai, x.akhir, x.teks, Temuan(t.h, t.cocok, t.dasar, t.olah, t.langkah, t.dari, t.aturan, it)) }
            o.add(jadi); i += pakai
        }
        return o
    }
    /** Kata kerja dalam bentuk sambung, atau kata benda dengan tulisan yang sama (待ち, 振り). */
    private fun sambung(x: Potong): Boolean { val t = x.temuan ?: return false; return t.langkah == listOf("continuative") && Majemuk.kerja(t.h) || t.langkah.isEmpty() && x.teks.any { Kana.kanji(it) } && kamus.majemuk.sambung(x.teks).isNotEmpty() }
    private fun ekor(x: Potong) = x.temuan != null && !x.temuan.h.nama && Majemuk.berubah(x.temuan.h)

    /**
     * Nama orang dan tempat jarang ada di kosakata, jadi Yomiwake memecahnya menjadi kanji lepas (津 + 田 + 沼). Potongan seperti itu
     * disatukan kalau gabungannya memang sebuah nama. Kata biasa yang utuh tidak pernah diganti.
     */
    private fun nama(teks: String, p: List<Potong>): List<Potong> {
        val o = ArrayList<Potong>(); var i = 0
        fun potong(a: Int, z: Int, h: Halaman) { val s = teks.substring(a, z); o.add(Potong(a, z, s, Temuan(h, s, h.kata, 0, emptyList(), null))) }
        while (i < p.size) {
            val a = p[i].mulai; var pakai = 0
            for (j in minOf(p.size, i + MAKS_NAMA) downTo i + 1) {
                if (!bolehNama(teks, p, i, j)) continue; val z = p[j - 1].akhir; val bagian = p.subList(i, j)
                val h = kamus.nama.tulisan(teks.substring(a, z)).firstOrNull { pantas(it, bagian, p.getOrNull(j)?.teks) }
                if (h != null) potong(a, z, h) else { val n = if (bagian.all { lepas(it) } && bagian.any { it.temuan == null }) namaLengkap(teks, a, z) else null; if (n == null) continue; potong(a, n.first, n.second); val s = teks.substring(n.first, z); if (n.third != null) potong(n.first, z, n.third!!) else o.add(Potong(n.first, z, s, kata(s))) }
                pakai = j - i; break
            }
            if (pakai == 0) { val h = disapa(p[i], p.getOrNull(i + 1)); if (h != null) potong(a, p[i].akhir, h) else o.add(p[i]); pakai = 1 }; i += pakai
        }
        return o
    }

    /** Nama keluarga yang dikenal, di depan sapaan, dibaca sebagai nama walau ada di kosakata: 上田 berarti うえだ di 上田さん, bukan じょうでん. */
    private fun disapa(x: Potong, berikut: Potong?): Halaman? {
        val h = x.temuan?.h ?: return null; if (berikut?.teks !in ORANG || x.teks.length !in 2..3 || h.nama || x.teks.any { !Kana.kanji(it) }) return null
        return kamus.nama.tulisan(x.teks).firstOrNull { "keluarga" in it.jenis && it.kenal >= DIKENAL }
    }

    /** Nama orang yang tidak terkenal dibaca dari nama keluarga dan nama depannya: 伊藤 + 健太. Bagian kedua kosong kalau isinya sapaan (中野 + 君). */
    private fun namaLengkap(teks: String, a: Int, z: Int): Triple<Int, Halaman, Halaman?>? {
        if (z - a !in 3..6 || (a until z).any { !Kana.kanji(teks[it]) }) return null
        ORANG.firstOrNull { z - a - it.length >= 2 && teks.startsWith(it, z - it.length) }?.let { s -> kamus.nama.tulisan(teks.substring(a, z - s.length)).firstOrNull { "keluarga" in it.jenis }?.let { return Triple(z - s.length, it, null) } }
        return (a + 1 until z).mapNotNull { m ->
            val k = kamus.nama.tulisan(teks.substring(a, m)).firstOrNull { "keluarga" in it.jenis } ?: return@mapNotNull null
            val d = kamus.nama.tulisan(teks.substring(m, z)).firstOrNull { h -> h.jenis.any { it in DEPAN } } ?: return@mapNotNull null
            Triple(m, k, d)
        }.filter { (m, k, d) -> m - a >= 2 && z - m >= 1 && k.kenal + d.kenal > 0 }.maxByOrNull { (m, k, d) -> k.kenal + d.kenal + (if (m - a == 2) 12 else 0) }
    }
    private val Halaman.jenis get() = kelas.split('|')

    /** Potongan yang tidak berarti sendirian: di luar kosakata, atau satu kanji lepas (termasuk ノ di 虎ノ門). */
    private fun lepas(x: Potong) = x.temuan == null || x.teks.length == 1 && (Kana.kanji(x.teks[0]) || x.teks == "ノ") && x.temuan.langkah.isEmpty()

    private fun bolehNama(teks: String, p: List<Potong>, i: Int, j: Int): Boolean {
        val a = p[i].mulai; val z = p[j - 1].akhir; if (z - a !in 2..12 || j - i == 1 && p[i].temuan != null) return false
        for (n in a until z) if (!Kana.jepang(teks[n])) return false
        return (a until z).any { !Kana.hiragana(teks[it]) } && (i until j).all { p[it].temuan?.langkah.isNullOrEmpty() } && (i until j).any { lepas(p[it]) }
    }

    /**
     * Potongan lepas boleh menjadi nama apa saja kalau ada yang di luar kosakata. Kalau semuanya ada di kosakata, namanya harus dikenal
     * atau diikuti sapaan, karena 二羽 dan 三名 memang nama orang, tapi hampir selalu berarti "dua ekor" dan "tiga orang".
     * Kalau ada kata utuhnya, hanya nama khusus yang panjang, atau tempat seperti 清水寺.
     */
    private fun pantas(h: Halaman, p: List<Potong>, berikut: String?): Boolean {
        val s = h.kata; val jenis = h.jenis; if (s.length == 2 && s[0] in ANGKA && s[1] in SATUAN) return false
        if (p.all { lepas(it) }) return p.any { it.temuan == null || it.teks == "ノ" } || s[0] !in ANGKA && (h.kenal >= DIKENAL || berikut in SAPAAN && jenis.any { it == "keluarga" || it in DEPAN })
        return s.length >= 4 && jenis.any { it in KHUSUS } || s.length >= 3 && "tempat" in jenis && s.last() in BANGUNAN && p.last().teks.length == 1 && p.first().teks.length >= 2 && p.first().teks.all { Kana.kanji(it) }
    }

    companion object {
        /** Potongan seperti yang dipilih Yomiwake. [geser] ditambahkan ke letaknya. */
        internal fun potong(kamus: Kamus, teks: String, geser: Int = 0, cepat: Boolean = false): List<Potong> = kamus.yomiwake.baca(teks, cepat = cepat, tampil = { h, s -> lazim(kamus, h, s) }).map { p ->
            val s = teks.substring(p.mulai, p.akhir)
            Potong(p.mulai + geser, p.akhir + geser, s, p.kata.firstOrNull()?.let { val h = lazim(kamus, it.h, s); Temuan(h, s, h.kata, 0, it.langkah, it.dari.takeIf { _ -> h === it.h }, makna = it.makna) })
        }
        /** Yomiwake tidak membedakan ejaan kata yang ditulis dengan kana (ある = 有る atau 在る), jadi yang ditampilkan ejaan utamanya. */
        private fun lazim(kamus: Kamus, h: Halaman, s: String) = h.utama?.takeIf { s.none { c -> Kana.kanji(c) } }?.let { kamus.halaman(it) }?.takeIf { it.baca == h.baca || s.none { c -> Kana.katakana(c) } && Kana.hira(it.baca) == Kana.hira(h.baca) } ?: h
        private const val MAKS_NAMA = 8
        private const val CEPAT = "\u0000"
        private val KHUSUS = setOf("tokoh", "stasiun", "perusahaan", "lembaga", "karya", "produk", "karakter")
        private val DEPAN = setOf("depan", "perempuan", "laki-laki")
        private val SAPAAN = setOf("さん", "くん", "君", "ちゃん", "様", "さま", "氏", "先生", "殿", "先輩")
        /** Sapaan untuk orang; 先生 dan 先輩 juga sering mengikuti kata biasa. */
        private val ORANG = setOf("さん", "くん", "君", "ちゃん", "様", "さま", "氏", "殿")
        private const val SATUAN = "名羽人本枚匹頭個回年月日時分秒円歳才階台冊杯件度倍点"
        private const val ANGKA = "一二三四五六七八九十百千万何数両"
        private const val BANGUNAN = "寺城宮橋"
        private const val DIKENAL = 24
        const val PARTIKEL = "はがをにへとでものやかねよ"
        private val TUGAS = setOf("から", "まで", "より", "など", "です", "ます", "には", "では", "とは", "にも", "でも", "って", "ので", "のに", "だけ", "しか", "だ", "な", "さ", "ました", "ません", "でした", "ください", "という", "による", "により", "について", "において", "として", "ための", "ため")
        /** Kata tugas: boleh disentuh, tapi tidak perlu ditandai di foto. */
        fun kecil(s: String) = (s.length == 1 && !Kana.kanji(s[0])) || (s in TUGAS && s.none { Kana.kanji(it) })
    }
}
