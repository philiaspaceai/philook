package id.my.philiaspace.philook.inti

/**
 * Satu kotak tulisan yang sudah terbaca. arah: 0 mendatar, 1 tegak, 2 terbalik.
 * [u] bacaan pembaca bawaan, [b] bacaan pembaca kedua (kosong kalau belum atau tidak dipakai), [baru] = ditemukan pencari kedua.
 */
/** [belah]: berada di tepi potongan foto, jadi mungkin hanya sebagian dari tulisannya. */
class Kotak(val q: FloatArray, val u: List<Huruf>, val arah: Int, val teliti: Boolean, val b: List<Huruf> = emptyList(), val baru: Boolean = false, val belah: Boolean = false) {
    val mutu = Pembaca.mutu(u)
    val yakin = Pembaca.yakin(u)
    val rupa by lazy { Rupa.Bentuk(q, arah) }
    fun ganti(q: FloatArray = this.q, u: List<Huruf> = this.u, b: List<Huruf> = this.b, baru: Boolean = this.baru, belah: Boolean = this.belah) = Kotak(q, u, arah, teliti, b, baru, belah)
    // Hitungan sistem cerdas untuk kotak ini, disimpan supaya tidak diulang tiap kali hasilnya dirakit.
    var padu: List<Huruf>? = null; var sama = 0; var nilai: Double? = null; var tanda: DoubleArray? = null
}

/** Pembaca yang dipakai. Bawaannya: semua yang ikut di dalam aplikasi, dan sistem yang memilih. */
class Pilihan(val teliti: Boolean = true, val kedua: Boolean = true, val balon: String? = "balon", val kuno: Boolean = false)

/** Alur baca foto: cari letak, luruskan, coba beberapa arah, baca, lalu pilih hasil terbaik. */
class Pembaca(private val mesin: Mesin) {
    companion object {
        fun mutu(u: List<Huruf>) = if (u.isEmpty()) -9.0 else u.sumOf { it.puncak - .45 }
        fun yakin(u: List<Huruf>) = if (u.isEmpty()) 0.0 else u.sumOf { it.puncak.toDouble() } / u.size
        const val AMBANG = .93
    }

    /** Potongan tegak dipotong per huruf lalu dijejerkan mendatar dengan huruf tetap berdiri. */
    private fun tegakkan(c: Citra, u: List<Huruf>): Citra? {
        if (u.size < 2) return null
        val h = c.h; val w = c.w; val x = u.map { it.x * h }; val b = ArrayList<Double>()
        b.add(maxOf(0.0, x[0] - (x[1] - x[0]) * .55)); for (i in 1 until x.size) b.add((x[i - 1] + x[i]) / 2); b.add(minOf(h.toDouble(), x.last() + (x.last() - x[x.size - 2]) * .55))
        val o = ArrayList<Citra>()
        for (i in 0 until b.size - 1) {
            val a = b[i].toInt(); var k = c.kotak(0, a, w, maxOf(a + 2, b[i + 1].toInt())); val t = maxOf(k.h, (w * .6).toInt())
            if (k.h < t) k = k.tepi((t - k.h) / 2, (t - k.h + 1) / 2)
            o.add(k.ubah(maxOf(4, (w * minOf(w.toDouble() / k.h, 1.25)).toInt()), w, Citra.Cara.LURUS))
        }
        return Citra.jejer(o)
    }

    private fun satu(c: Citra, teliti: Boolean): Pair<List<Huruf>, Int> {
        val h = c.h; val w = c.w; val r = h.toDouble() / w; val calon = ArrayList<Pair<List<Huruf>, Int>>()
        if (r >= 1.15) { // tegak, atau beberapa huruf bertumpuk
            val u = mesin.baca(c.putar(), teliti); calon.add(u to 1)
            if (u.isNotEmpty()) tegakkan(c, u)?.let { v -> val u2 = mesin.baca(v, teliti); if (u2.isNotEmpty()) calon.add(u2.map { it.di(u[minOf(u.size - 1, (it.x * u.size).toInt())].x) } to 1) }
            if (r < 2.2) calon.add(mesin.baca(c, teliti) to 0)
        } else {
            val u = mesin.baca(c, teliti); calon.add(u to 0)
            if (yakin(u) < .6 && r < .8 && minOf(h, w) > 14) calon.add(mesin.baca(c.balik(), teliti) to 2)
        }
        if (r >= .7 && r < 3.4 && minOf(h, w) > 12 && calon.maxOf { yakin(it.first) } < .92) for (k in 2..4) if (h.toDouble() / k / w in .36..1.25) {
            val v = mesin.baca(Citra.jejer((0 until k).map { i -> c.kotak(0, i * h / k, w, (i + 1) * h / k).ubah(maxOf(1, (w * .95).toInt()), w, Citra.Cara.LURUS) }), teliti)
            if (v.size == k) calon.add(v.mapIndexed { i, q -> q.di((i + .5) / k) } to 1)
        }
        return calon.maxByOrNull { mutu(it.first) + if (it.second < 2) .15 else -.3 }!!
    }

    private fun baca(im: Citra, q: FloatArray, teliti: Boolean): Kotak? {
        val (u, a) = satu(im.potong(q), teliti); return if (u.isEmpty()) null else Kotak(q, u, a, teliti)
    }

    /**
     * Baca foto bertahap. [lapor] dipanggil tiap ada kemajuan supaya hasil pertama cepat terlihat. [batal] diperiksa di sela pekerjaan.
     * Urutannya: pencari dan pembaca bawaan, pembaca teliti untuk yang meragukan, lalu pencari dan pembaca kedua.
     */
    fun foto(im: Citra, ukuran: List<Int> = listOf(800, 1600), pakai: Pilihan = Pilihan(), sisiKedua: Int = 1280, batal: () -> Boolean = { false }, lapor: (Bacaan, Double) -> Unit = { _, _ -> }): Bacaan {
        val tahap = ukuran.size + 1 + if (pakai.kedua) 2 else 0; var s = ArrayList<Kotak>(); var pasti = Bacaan(emptyList())
        fun kabar(l: List<Kotak>, maju: Double) { pasti = Bacaan(pilih(l.filter { it.yakin >= .3 })); lapor(pasti, minOf(.99, maju / tahap)) }
        for ((n, uk) in ukuran.withIndex()) {
            val l = mesin.letak(im, uk); if (batal()) return pasti
            // Yang sudah terbaca yakin di ukuran sebelumnya dengan letak yang sama tidak perlu dibaca lagi.
            val perlu = l.filter { x -> s.none { it.yakin >= AMBANG && mirip(it.q, x.q) } }
            for ((i, x) in perlu.withIndex()) {
                if (batal()) return pasti
                baca(im, x.q, false)?.let { s.add(it) }; if (i % 12 == 11) kabar(s, n + (i + 1.0) / perlu.size)
            }
            kabar(s, n + 1.0)
        }
        if (pakai.teliti) {
            val ragu = s.withIndex().filter { it.value.yakin < AMBANG }.sortedByDescending { it.value.yakin }; val baru = ArrayList(s)
            for ((n, r) in ragu.withIndex()) {
                if (batal()) return pasti
                telitikan(im, r.value)?.let { baru[r.index] = it }; if (n % 6 == 5) kabar(baru, ukuran.size + (n + 1.0) / ragu.size)
            }
            s = baru; kabar(s, ukuran.size + 1.0)
        }
        if (!pakai.kedua && !pakai.kuno) { lapor(pasti, 1.0); return pasti }

        val S = pasti.s.toMutableList(); val M = ArrayList<Kotak>(); val dasar = ukuran.size + 1.0
        if (pakai.kedua) {
            for (i in S.indices) { if (batal()) return pasti; S[i] = S[i].ganti(b = kedua(im, S[i])); if (i % 12 == 11) { pasti = Bacaan(S.toList()); lapor(pasti, (dasar + (i + 1.0) / S.size) / tahap) } }
            val l = mesin.letakKedua(im, sisiKedua); pasti = Bacaan(S.toList()); if (batal()) return pasti
            for ((i, x) in l.withIndex()) {
                if (batal()) return pasti
                // Kotak yang praktis sama dengan kotak pencari bawaan memakai bacaan yang sudah ada.
                val r = Rupa.Bentuk(x.q, 0); val luas = Geometri.luas(x.q); val sama = S.firstOrNull { it.rupa.bertemu(r) && luas / maxOf(1.0, Geometri.luas(it.q)) in .6..1.7 && Geometri.tumpuk(it.q, x.q) > .6 }
                if (sama != null) { M.add(sama.ganti(q = x.q, baru = true)); continue }
                val a = baca(im, x.q, false).let { k -> if (k != null && pakai.teliti && k.yakin < AMBANG) telitikan(im, k) ?: k else k }; val b = mesin.bacaKedua(im.potong(x.q))
                if (a != null || b.isNotEmpty()) M.add(Kotak(x.q, a?.u?.map { it.ringkas() } ?: emptyList(), a?.arah ?: if (r.h > r.w) 1 else 0, a?.teliti ?: false, b, true))
                if (i % 12 == 11) { pasti = Bacaan(S.toList(), M.toList()); lapor(pasti, (dasar + 1 + (i + 1.0) / l.size) / tahap) }
            }
        }
        if (pakai.kuno) for (l in listOf(S, M)) for (i in l.indices) {
            if (batal()) return pasti
            // Naskah kuno: dipakai hanya kalau pembacanya lebih yakin daripada pembaca tulisan biasa.
            val k = l[i]; val v = mesin.kuno(im.potong(k.q)); if (v.isNotEmpty() && yakin(v) > maxOf(k.yakin, yakin(k.b))) l[i] = Kotak(k.q, v, if (k.rupa.tegak) 1 else k.arah, true, v, k.baru)
        }
        pasti = Bacaan(S.toList(), M.toList()); lapor(pasti, 1.0); return pasti
    }

    /** Baca sepotong foto dengan perbesaran, untuk tulisan kecil yang terlewat. Letak hasilnya sudah dalam satuan foto utuh. */
    fun bagian(im: Citra, x: Int, y: Int, w: Int, h: Int, pakai: Pilihan = Pilihan(), batal: () -> Boolean = { false }): Bacaan {
        val c = im.kotak(x, y, x + w, y + h); val x0 = x.coerceIn(0, im.w - 1); val y0 = y.coerceIn(0, im.h - 1); val sisi = minOf(1280, maxOf(640, maxOf(c.w, c.h) * 2)) / 32 * 32
        // Sisi potongan yang juga sisi fotonya tidak membelah apa pun.
        fun belah(k: Kotak): Boolean { val a = k.rupa.a; val b = k.rupa.b; val e = .12 * k.rupa.tipis; return a[0] < e && x0 > 0 || a[1] < e && y0 > 0 || b[0] > c.w - e && x0 + c.w < im.w || b[1] > c.h - e && y0 + c.h < im.h }
        fun pindah(l: List<Kotak>) = l.map { k -> k.ganti(q = FloatArray(8) { i -> k.q[i] + if (i % 2 == 0) x0 else y0 }, belah = belah(k)) }
        return foto(c, listOf(sisi), pakai, sisi, batal).let { Bacaan(pindah(it.s), pindah(it.m)) }
    }

    private fun telitikan(im: Citra, k: Kotak): Kotak? = baca(im, k.q, true)?.takeIf { it.mutu >= k.mutu - .1 * k.u.size }
    private fun kedua(im: Citra, k: Kotak): List<Huruf> = im.potong(Geometri.lebarkan(k.q, maxOf(2.0, .04 * k.rupa.tipis))).let { mesin.bacaKedua(if (k.arah == 2) it.balik() else it) }

    private fun mirip(a: FloatArray, b: FloatArray): Boolean { val i = Geometri.irisan(a, b); return i / (Geometri.luas(a) + Geometri.luas(b) - i) > .8 }

    /** Kotak bertumpuk: kotak besar menang hanya kalau lebih baik daripada gabungan kotak kecil di dalamnya. */
    fun pilih(s: List<Kotak>): List<Kotak> {
        val a = s.sortedByDescending { Geometri.luas(it.q) }.toMutableList(); val o = ArrayList<Kotak>()
        while (a.isNotEmpty()) {
            val x = a.removeAt(0); val i = a.filter { Geometri.tumpuk(x.q, it.q) >= .5 }; if (i.isEmpty()) { o.add(x); continue }
            val p = ArrayList<Kotak>(); for (y in i.sortedByDescending { it.mutu }) if (p.all { Geometri.tumpuk(y.q, it.q) < .45 }) p.add(y)
            if (x.mutu >= p.sumOf { maxOf(0.0, it.mutu) } - .05) { o.add(x); a.removeAll(i.toSet()) }
        }
        return o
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
        val o = HashSet<Int>(); if (g.ahli) return o; var n = 0
        while (n < g.letak.size) {
            val k = g.letak[n].k; val u = k.padu.orEmpty(); var z = n; while (z < g.letak.size && g.letak[z].k === k) z++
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
