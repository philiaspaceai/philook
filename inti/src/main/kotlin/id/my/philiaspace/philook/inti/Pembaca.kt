package id.my.philiaspace.philook.inti

/**
 * Satu baris tulisan yang sudah terbaca. arah: 0 mendatar, 1 tegak. [u]: hurufnya, urut baca.
 * [belah]: berada di tepi potongan foto, jadi mungkin hanya sebagian dari tulisannya.
 */
class Kotak(val q: FloatArray, val u: List<Huruf>, val arah: Int, val belah: Boolean = false) {
    val mutu = Pembaca.mutu(u)
    val yakin = Pembaca.yakin(u)
    val rupa by lazy { Rupa.Bentuk(q, arah) }
    fun ganti(q: FloatArray = this.q, belah: Boolean = this.belah) = Kotak(q, u, arah, belah)
}

/** Hasil mentah sebuah foto. */
class Bacaan(val s: List<Kotak>)

/** Yang bisa dipilih pengguna. Phigan selalu dipakai. */
class Pilihan(val kuno: Boolean = false)

/** Alur baca foto: cari letak tulisan, luruskan, baca dengan Phigan, lalu pilih kotak terbaik di tiap tempat. */
class Pembaca(private val mesin: Mesin) {
    companion object {
        fun mutu(u: List<Huruf>) = if (u.isEmpty()) -9.0 else u.sumOf { it.puncak - .45 }
        fun yakin(u: List<Huruf>) = if (u.isEmpty()) 0.0 else u.sumOf { it.puncak.toDouble() } / u.size
        /** Tulisan yang sudah terbaca seyakin ini tidak dibaca lagi. */
        const val AMBANG = .95
        private const val TERENDAH = .3
        /** Tulisan yang lebih panjang dari ini tidak dibaca sebagai satu balon: hurufnya jadi terlalu kecil di gambar, dan surat tulisan tangan malah memburuk. */
        private const val BALON = 45
        /** Foto manga dengan bagian tulisan sebanyak ini atau kurang dianggap foto satu-dua balon, bukan halaman utuh. */
        private const val SEDIKIT = 3
        /** Jumlah huruf yang harus diganti, ditambah, atau dibuang supaya [a] menjadi [b]. */
        fun beda(a: String, b: String): Int { var p = IntArray(b.length + 1) { it }; for ((i, x) in a.withIndex()) { val q = IntArray(b.length + 1); q[0] = i + 1; for (j in 1..b.length) q[j] = minOf(p[j] + 1, q[j - 1] + 1, p[j - 1] + if (x != b[j - 1]) 1 else 0); p = q }; return p[b.length] }
        /** Kotak dari dua ukuran foto yang setumpuk ini berisi tulisan yang sama. */
        private const val SAMA = .8
    }
    private val kolam = java.util.concurrent.Executors.newFixedThreadPool(mesin.utas) { Thread(it, "phigan").apply { isDaemon = true } }

    /** Baca satu kotak. Kotak yang ternyata berisi beberapa baris menghasilkan satu [Kotak] per baris. */
    private fun baca(im: Citra, q: FloatArray, kuno: Boolean): List<Kotak> {
        val (pj, lb) = Citra.ukuran(q); if (minOf(pj, lb) < 8) return emptyList()
        val m = maxOf(2.0, .05 * minOf(pj, lb)); val L = mesin.baca(im.potong(q, m), cepat = true); val ux = (q[2] - q[0]) / pj; val uy = (q[3] - q[1]) / pj; val vx = (q[6] - q[0]) / lb; val vy = (q[7] - q[1]) / lb
        val o = L.map { b ->
            if (L.size == 1) { // satu baris: kotak dari pencari lebih pas daripada gabungan hurufnya
                val a = if (b.tegak) b.kotak[1] else b.kotak[0]; val z = if (b.tegak) b.kotak[3] else b.kotak[2]; val n = if (b.tegak) lb else pj
                Kotak(q, b.u.map { it.di(((a + (z - a) * it.x - m) / n).coerceIn(0.0, 1.0)) }, if (b.tegak) 1 else 0)
            } else { val k = b.kotak; Kotak(floatArrayOf(k[0], k[1], k[2], k[1], k[2], k[3], k[0], k[3]).let { p -> FloatArray(8) { i -> val x = p[i and 6] - m; val y = p[i or 1] - m; (if (i % 2 == 0) q[0] + ux * x + vx * y else q[1] + uy * x + vy * y).toFloat() } }, b.u, if (b.tegak) 1 else 0) }
        }
        if (!kuno) return o
        // Naskah kuno: dipakai hanya kalau pembacanya lebih yakin daripada Phigan.
        val v = mesin.kuno(im.potong(q)); return if (v.isNotEmpty() && yakin(v) > yakin(o.flatMap { it.u })) listOf(Kotak(q, v, if (lb > pj) 1 else 0)) else o
    }

    /** Semua baris dari satu kotak pencari. */
    private class Kelompok(val q: FloatArray, val k: List<Kotak>) { val u = k.flatMap { it.u }; val mutu = mutu(u); val yakin = yakin(u) }

    /** Kotak bertumpuk: kotak besar menang hanya kalau lebih baik daripada gabungan kotak kecil di dalamnya. */
    private fun pilih(s: List<Kelompok>): Bacaan {
        val a = s.filter { it.yakin >= TERENDAH }.sortedByDescending { Geometri.luas(it.q) }.toMutableList(); val o = ArrayList<Kelompok>()
        while (a.isNotEmpty()) {
            val x = a.removeAt(0); val i = a.filter { Geometri.tumpuk(x.q, it.q) >= .5 }; val p = ArrayList<Kelompok>(); for (y in i.sortedByDescending { it.mutu }) if (p.all { Geometri.tumpuk(y.q, it.q) < .45 }) p.add(y)
            if (i.isEmpty() || x.mutu >= p.sumOf { maxOf(0.0, it.mutu) } - .05) { o.add(x); a.removeAll(i.toSet()) }
        }
        return Bacaan(o.flatMap { it.k })
    }

    /** Baca kotak-kotak [l] yang belum terbaca, lalu tambahkan ke [s]. Beberapa dibaca bersamaan, tetapi hasilnya diambil urut supaya selalu sama. */
    private fun tambah(im: Citra, l: List<Mesin.Letak>, s: ArrayList<Kelompok>, pakai: Pilihan, sudah: List<Kotak>, batal: () -> Boolean, lapor: (Double) -> Unit) {
        val perlu = l.map { it.q }.filter { q -> s.none { Geometri.iou(q, it.q) > SAMA || it.yakin >= AMBANG && Geometri.tertutup(q, it.q) > .9 } && sudah.none { it.yakin >= AMBANG && Geometri.tertutup(q, it.q) > .7 } }
        val antre = perlu.map { q -> kolam.submit(java.util.concurrent.Callable { if (batal()) emptyList() else baca(im, q, pakai.kuno) }) }
        try { for ((i, x) in antre.withIndex()) {
            x.get().takeIf { it.isNotEmpty() }?.let { s.add(Kelompok(perlu[i], it)) }; if (batal()) return
            if (i % 4 == 3) lapor((i + 1.0) / perlu.size)
        } } catch (e: java.util.concurrent.ExecutionException) { throw e.cause ?: e } finally { antre.forEach { it.cancel(false) } }
    }

    /**
     * Baca foto bertahap. [lapor] dipanggil tiap ada kemajuan supaya hasil pertama cepat terlihat. [batal] diperiksa di sela pekerjaan.
     * Fotonya dicari di beberapa [ukuran]: yang kecil menemukan tulisan besar, yang besar menemukan tulisan kecil. [sudah]: kotak yang sudah terbaca sebelumnya.
     */
    fun foto(im: Citra, ukuran: List<Int> = listOf(800, 1600), pakai: Pilihan = Pilihan(), sudah: List<Kotak> = emptyList(), batal: () -> Boolean = { false }, lapor: (Bacaan, Double) -> Unit = { _, _ -> }): Bacaan {
        val s = ArrayList<Kelompok>(); var hasil = Bacaan(emptyList())
        for ((n, uk) in ukuran.withIndex()) {
            if (batal()) return hasil
            tambah(im, mesin.letak(im, uk), s, pakai, sudah, batal) { hasil = pilih(s); lapor(hasil, (n + it) / ukuran.size) }; if (batal()) return hasil
            hasil = pilih(s); lapor(hasil, (n + 1.0) / ukuran.size)
        }
        return hasil
    }

    /**
     * Susun foto manga. Balon yang hurufnya masih ada yang diragukan dibaca sekali lagi sebagai satu gambar utuh, karena Phigan lebih paham balon daripada baris lepas.
     * Foto yang isinya hanya satu-dua balon juga dicari sekali lagi dengan pencari khusus manga. Di halaman utuh pencari itu malah memecah balon yang sudah benar.
     * [simpan] menampung hasilnya supaya balon yang sama tidak dibaca dua kali. Hasil: bacaan yang mungkin bertambah, dan bagian-bagiannya.
     */
    fun manga(im: Citra, b: Bacaan, cerdas: Cerdas, pakai: Pilihan = Pilihan(), simpan: MutableMap<String, Bagian?> = HashMap(), batal: () -> Boolean = { false }): Pair<Bacaan, List<Bagian>> {
        val l = cerdas.rakit(b, true); if (l.count { !it.kecil } > SEDIKIT) return b to balon(im, l, cerdas, false, simpan, batal)
        val c = cariManga(im, b, pakai, batal); return c to balon(im, cerdas.rakit(c, true), cerdas, true, simpan, batal)
    }

    private fun cariManga(im: Citra, b: Bacaan, pakai: Pilihan = Pilihan(), batal: () -> Boolean = { false }): Bacaan {
        val s = ArrayList(b.s.map { Kelompok(it.q, listOf(it)) }); tambah(im, mesin.letakManga(im), s, pakai, emptyList(), batal) { }; return if (batal()) b else pilih(s)
    }

    /** [semua]: balon yang terdiri dari beberapa baris dibaca ulang walaupun sudah yakin. */
    private fun balon(im: Citra, l: List<Bagian>, cerdas: Cerdas, semua: Boolean, simpan: MutableMap<String, Bagian?>, batal: () -> Boolean): List<Bagian> {
        fun kunci(g: Bagian) = g.teks + " " + g.kotak[0].rupa.a.joinToString { it.toInt().toString() }
        val perlu = l.filter { g -> !g.kecil && g.teks.length <= BALON && (semua && g.kotak.size > 1 || g.letak.any { it.yakin < AMBANG }) && kunci(g) !in simpan }
        val antre = perlu.map { g -> g to kolam.submit(java.util.concurrent.Callable { if (batal()) null else balon(im, g, cerdas, semua) }) }
        try { for ((g, x) in antre) { val h = x.get(); if (batal()) return l; simpan[kunci(g)] = h } } catch (e: java.util.concurrent.ExecutionException) { throw e.cause ?: e } finally { antre.forEach { it.second.cancel(false) } }
        return l.map { simpan[kunci(it)] ?: it }
    }
    private fun balon(im: Citra, g: Bagian, cerdas: Cerdas, semua: Boolean): Bagian? {
        val R = g.kotak.map { it.rupa }; val t = R.map { it.tipis }.sorted().let { it[it.size / 2] }; val e = .28 * t
        val x0 = maxOf(0.0, R.minOf { it.a[0] } - e).toInt(); val y0 = maxOf(0.0, R.minOf { it.a[1] } - e).toInt(); val x1 = minOf(im.w.toDouble(), R.maxOf { it.b[0] } + e).toInt(); val y1 = minOf(im.h.toDouble(), R.maxOf { it.b[1] } + e).toInt(); if (x1 - x0 < 8 || y1 - y0 < 8) return null
        val k = mesin.baca(im.kotak(x0, y0, x1, y1)).map { b -> val (a, c, d, f) = b.kotak; Kotak(floatArrayOf(x0 + a, y0 + c, x0 + d, y0 + c, x0 + d, y0 + f, x0 + a, y0 + f), b.u, if (b.tegak) 1 else 0) }; if (k.isEmpty()) return null
// Bacaan utuh dipercaya kecuali jauh lebih ragu, atau isinya sangat berbeda (berarti potongannya memuat tulisan lain).
        val baru = cerdas.satukan(k); val y = baru.letak.sumOf { it.yakin } / baru.letak.size; val lama = g.letak.sumOf { it.yakin } / g.letak.size
        return if (y < .6 || y < lama - .1 || !semua && baru.teks.length < .85 * g.teks.length || g.teks.length > 6 && beda(g.teks, baru.teks) >= .5 * g.teks.length) null else baru
    }

    /** Baca sepotong foto dengan perbesaran, untuk tulisan kecil yang terlewat. Letak hasilnya sudah dalam satuan foto utuh. */
    fun bagian(im: Citra, x: Int, y: Int, w: Int, h: Int, pakai: Pilihan = Pilihan(), sudah: List<Kotak> = emptyList(), batal: () -> Boolean = { false }): Bacaan {
        val c = im.kotak(x, y, x + w, y + h); val x0 = x.coerceIn(0, im.w - 1); val y0 = y.coerceIn(0, im.h - 1); val sisi = minOf(1280, maxOf(640, maxOf(c.w, c.h) * 2)) / 32 * 32
        // Sisi potongan yang juga sisi fotonya tidak membelah apa pun.
        fun belah(k: Kotak): Boolean { val a = k.rupa.a; val b = k.rupa.b; val e = .12 * k.rupa.tipis; return a[0] < e && x0 > 0 || a[1] < e && y0 > 0 || b[0] > c.w - e && x0 + c.w < im.w || b[1] > c.h - e && y0 + c.h < im.h }
        fun geser(k: Kotak, dx: Int, dy: Int) = FloatArray(8) { i -> k.q[i] + if (i % 2 == 0) dx else dy }
        return Bacaan(foto(c, listOf(sisi), pakai, sudah.map { it.ganti(q = geser(it, -x0, -y0)) }, batal).s.map { k -> k.ganti(q = geser(k, x0, y0), belah = belah(k)) })
    }
}

/** Satu kata di foto, lengkap dengan letaknya (satuan piksel foto). [ragu]: ada hurufnya yang kurang yakin. */
class KataFoto(val q: List<FloatArray>, val teks: String, val sisa: String, val temuan: Temuan, val yakin: Double, val kecil: Boolean, val ragu: Boolean, val label: String? = null)

/** Dari bagian tulisan menjadi kata kamus yang bisa disentuh. */
class PembacaKata(private val pemecah: Pemecah) {
    /** [cepat]: untuk hasil sementara, lihat [Pemecah.pecah]. */
    fun kata(s: List<Bagian>, cepat: Boolean = false): List<KataFoto> {
        val o = ArrayList<KataFoto>()
        for (g in s) for ((a, z) in layak(g)) {
            val t = g.teks.substring(a, z); val l = g.letak.subList(a, z); if (t.none { Kana.jepang(it) }) continue
            fun kotak(r: List<Letak>): List<FloatArray> { val q = ArrayList<FloatArray>(); var i = 0; while (i < r.size) { var j = i; while (j + 1 < r.size && r[j + 1].k === r[i].k) j++; q.add(iris(r[i].k, r[i].a, r[j].b)); i = j + 1 }; return q }
            fun kataFoto(r: List<Letak>, mulai: Int, teks: String, temu: Temuan, kecil: Boolean, label: String? = null) = KataFoto(kotak(r), teks, t.substring(mulai), temu, r.sumOf { it.yakin } / r.size, kecil, r.any { it.ragu }, label)
            val bilangan = Bilangan.cari(t)
            for (n in bilangan) { val h = pemecah.kata(n.satuan) ?: continue; o.add(kataFoto(l.subList(n.mulai, n.akhir), n.mulai, t.substring(n.mulai, n.akhir), h, g.kecil, n.label)) }
            for (p in pemecah.pecah(t, cepat)) {
                if (bilangan.any { p.mulai < it.akhir && p.akhir > it.mulai }) continue
                val temu = p.temuan ?: continue; val r = l.subList(p.mulai, p.akhir)
                if (p.akhir - p.mulai == 1 && t.length == 1 && r[0].yakin < .6) continue // satu huruf ragu biasanya bukan tulisan
                o.add(kataFoto(r, p.mulai, p.teks, temu, g.kecil || Pemecah.kecil(p.teks)))
            }
        }
        return o
    }

    /**
     * Rentang yang boleh dipecah menjadi kata. Sambungan antarkotak dibatalkan kalau celahnya lebar (misalnya dua kolom yang bersebelahan),
     * atau hanya menghasilkan kata janggal: kata langka tanpa kanji, atau hiragana bertemu katakana.
     */
    private fun layak(g: Bagian): List<Pair<Int, Int>> {
        val t = g.teks; val l = g.letak; val renggang = renggang(g); if (g.kotak.size < 2 && g.batas.size < 2 && renggang.isEmpty()) return listOf(0 to t.length)
        val gantiBaris = HashSet<Int>(); var s = 0; for (b in g.batas) { s += b; gantiBaris.add(s) }
        val p = pemecah.pecah(t, true); val o = ArrayList<Pair<Int, Int>>(); var awal = 0; val poros = if (g.tegak) 1 else 0
        for (n in 1 until t.length) {
            val a = l[n - 1].k; val b = l[n].k; if (a === b) { if (n in renggang && salahSambung(t, awal, n, p)) { o.add(awal to n); awal = n }; continue }
            val celah = if (n in gantiBaris) 0.0 else (b.rupa.a[poros] - a.rupa.b[poros]) / minOf(a.rupa.tipis, b.rupa.tipis); val jauh = celah > 1.2
            val x = p.firstOrNull { it.temuan != null && it.mulai < n && it.akhir > n }; val h = x?.temuan?.h
            val bagus = !jauh && (x == null || !(Kana.hiragana(t[n - 1]) && Kana.katakana(t[n])) && !(Kana.katakana(t[n - 1]) && Kana.hiragana(t[n])) && (x.teks.any { Kana.kanji(it) } || x.teks.length >= 3 && (h!!.umum || (h.jpdb ?: 999999) < 20000)))
            if (!bagus || celah > .4 && salahSambung(t, awal, n, p)) { o.add(awal to n); awal = n }
        }
        o.add(awal to t.length); return o
    }

    /** Huruf yang letaknya jauh dari huruf sebelumnya di kotak yang sama (dibandingkan jarak huruf lainnya), misalnya karena ada tulisan kecil di antaranya. */
    private fun renggang(g: Bagian): Set<Int> {
        val o = HashSet<Int>(); var n = 0
        while (n < g.letak.size) {
            val k = g.letak[n].k; val u = k.u; var z = n; while (z < g.letak.size && g.letak[z].k === k) z++
            if (u.size == z - n && u.size >= 4) { val j = u.zipWithNext { p, q -> q.x - p.x }; val biasa = j.sorted()[j.size / 2]; for (i in j.indices) if (j[i] > 2.2 * biasa && Kana.jepang(g.teks[n + i]) && Kana.jepang(g.teks[n + i + 1])) o.add(n + i + 1) }
            n = z
        }
        return o
    }

    /**
     * Ada celah di huruf ke-[n], dan kata yang melewatinya menyisakan satu kanji lepas (上長 + 篠), padahal kalau dipisah di celah itu
     * kedua sisinya utuh: 上 (jilid) dan 長篠 (nama pengarang).
     */
    private fun salahSambung(t: String, awal: Int, n: Int, p: List<Potong>): Boolean {
        val i = p.indexOfFirst { it.temuan != null && it.mulai < n && it.akhir > n }; val sisa = p.getOrNull(i + 1)?.teks; if (i < 0 || sisa == null || sisa.length != 1 || !Kana.kanji(sisa[0])) return false
        val kiri = pemecah.pecah(t.substring(awal, n), true).last(); val kanan = pemecah.pecah(t.substring(n), true)[0]
        return kiri.temuan != null && kanan.temuan != null && n + kanan.akhir > p[i].akhir
    }

    /** Bagian a..b (0..1) dari sebuah kotak sepanjang arah bacanya. */
    private fun iris(k: Kotak, a: Double, b: Double): FloatArray {
        val q = k.q; fun di(i: Int, j: Int, t: Double) = floatArrayOf((q[i * 2] + (q[j * 2] - q[i * 2]) * t).toFloat(), (q[i * 2 + 1] + (q[j * 2 + 1] - q[i * 2 + 1]) * t).toFloat())
        return when (k.arah) {
            1 -> di(0, 3, a) + di(1, 2, a) + di(1, 2, b) + di(0, 3, b)
            2 -> di(0, 1, 1 - b) + di(0, 1, 1 - a) + di(3, 2, 1 - a) + di(3, 2, 1 - b)
            else -> di(0, 1, a) + di(0, 1, b) + di(3, 2, b) + di(3, 2, a)
        }
    }
}
