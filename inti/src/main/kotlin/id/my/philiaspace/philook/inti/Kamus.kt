package id.my.philiaspace.philook.inti

import id.my.philiaspace.philook.yomiwake.Yomiwake
import java.text.Normalizer
import java.util.zip.Inflater

/** Satu halaman kata: satu tulisan dengan satu cara baca. */
class Halaman(val id: Int, rekaman: String) {
    private val f = rekaman.split('\t')
    val kata get() = f[0]
    val baca get() = f[1].ifEmpty { f[0] }
    val arti get() = f[2]
    val kelas get() = f[3]
    val umum get() = f[4] == "1"
    val jlpt get() = f[5].toIntOrNull()
    val jpdb get() = f[6].toIntOrNull()
    val pitch get() = f[7].split(',').mapNotNull { it.toIntOrNull() }
    val romaji get() = f[8]
    val isi get() = f[11].split('|').filter { it.isNotEmpty() }.map { x -> x.split(':').let { it[0].toInt() to it[1].toInt() } }
    val utama get() = f[12].toIntOrNull()
    /** Dari kamus nama (JMnedict), bukan kosakata (Jitendex). */
    val nama get() = id >= KamusNama.DASAR
    /** Seberapa dikenal sebuah nama (0 ke atas), menurut banyaknya nama lain yang memuatnya. */
    val kenal get() = f.getOrNull(13)?.toIntOrNull() ?: 0
    private fun patah(s: String) = if (s.isEmpty()) null else s.split(' ').map { x -> x.split(':').let { listOf(it[0].toInt(), it[1].toDouble()) } }

    /** Bentuk ringkas untuk tampilan. Nama kolomnya sama dengan yang dipakai web/app.js. */
    fun ringkas(): Map<String, Any?> = linkedMapOf(
        "i" to id, "k" to kata, "b" to baca, "r" to romaji, "a" to arti, "p" to pitch.takeIf { it.isNotEmpty() }, "j" to jlpt, "f" to jpdb,
        "c" to kelas.replace("|", ", ").ifEmpty { null }, "t" to patah(f[9]), "u" to patah(f[10]), "nm" to nama.takeIf { it },
    )
}

/** Hasil pencarian mesin: `cocok` adalah potongan teks yang cocok, `langkah` jejak konjugasi, `dari` tulisan lain yang menuju halaman ini, `akhiran` artinya kalau dipakai sebagai akhiran kata kerja, `makna` nomor arti yang dipakai di kalimatnya (-1 kalau tidak yakin). */
class Temuan(val h: Halaman, val cocok: String, val dasar: String, val olah: Int, val langkah: List<String>, val dari: String?, val aturan: String = "", val akhiran: String? = null, val makna: Int = -1)

class Kamus(berkas: Berkas) {
    /** Pemotong kalimat. Modelnya ikut aplikasi, bukan ikut data kamus. */
    val yomiwake = Yomiwake(this, { berkas.baca("model/yomiwake.bin") }, { berkas.buka("model/otak.onnx") }, { berkas.buka("model/otak.bin") })
    private val halaman = Paket(berkas.buka("kamus/halaman.bin"))
    private val isi = Paket(berkas.buka("kamus/isi.bin"))
    private val urutBaca = Angka(berkas.buka("kamus/urut-baca.bin"))
    private val urutKata = Angka(berkas.buka("kamus/urut-kata.bin"))
    private val urutRomaji = Angka(berkas.buka("kamus/urut-romaji.bin"))
    private val peringkat = Angka(berkas.buka("kamus/peringkat.bin"))
    private val sesi: Long
    val nama = KamusNama(berkas)
    val kanji = KamusKanji(berkas)
    val majemuk = Majemuk(this)
    /** Banyaknya halaman kosakata, tanpa nama. */
    val jumlah get() = halaman.jumlah

    init {
        Hoshi.muat()
        sesi = Hoshi.buka(berkas.folderMesin().toByteArray())
        check(sesi != 0L) { "mesin kamus gagal dibuka" }
    }

    fun halaman(id: Int) = if (id >= KamusNama.DASAR) nama.halaman(id) else Halaman(id, halaman.teks(id - 1))
    fun peringkat(id: Int) = if (id >= KamusNama.DASAR) Int.MAX_VALUE else peringkat[id - 1]

    /* ---------- mesin ---------- */

    /** Semua kata yang cocok di AWAL teks, dari yang terpanjang. Konjugasi ikut dikenali. */
    fun diAwal(teks: String, maks: Int = 48, pindai: Int = 20): List<Temuan> = temuan(Hoshi.cari(sesi, teks.toByteArray(), maks, pindai))
    /** Seperti [diAwal], tetapi kata yang sama muncul lagi untuk tiap panjang yang cocok (行かなければ, 行かな, ...). */
    fun semua(teks: String): List<Temuan> = temuan(Hoshi.semua(sesi, teks.toByteArray(), 20))

    private fun temuan(jawaban: ByteArray): List<Temuan> {
        val o = ArrayList<Temuan>()
        for (b in String(jawaban, Charsets.UTF_8).split('\n')) {
            if (b.isEmpty()) continue
            val f = b.split('\t')
            for (g in f[7].split(',')) {
                val n = g.toIntOrNull() ?: continue
                o.add(Temuan(halaman(Math.abs(n)), f[0], f[1], f[2].toInt(), f[3].split('|').filter { it.isNotEmpty() }, if (n < 0) f[4] else null, f[6]))
            }
        }
        return o
    }

    private val urutan = Comparator<Temuan> { a, b ->
        var c = a.olah - b.olah
        if (c == 0) c = a.langkah.size - b.langkah.size
        if (c == 0) c = (if (b.dasar == b.cocok) 1 else 0) - (if (a.dasar == a.cocok) 1 else 0)
        if (c == 0) c = (if (a.dari != null) 1 else 0) - (if (b.dari != null) 1 else 0)
        if (c == 0) c = (if (b.h.umum) 1 else 0) - (if (a.h.umum) 1 else 0)
        if (c == 0) c = peringkat(a.h.id).compareTo(peringkat(b.h.id))
        if (c == 0) c = a.h.id - b.h.id
        c
    }

    /** Buang halaman kembar dan ejaan sampingan yang ejaan utamanya sudah ada. */
    private fun rapikan(x: List<Temuan>): List<Temuan> {
        val satu = LinkedHashMap<Int, Temuan>()
        for (t in x) if (t.h.id !in satu) satu[t.h.id] = t
        return satu.values.filter { t -> val u = t.h.utama; u == null || u !in satu || t.h.kata == t.dasar }
    }

    /** Semua temuan untuk sepotong teks, dikelompokkan dari kecocokan terpanjang dan diurutkan menurut kewajaran. */
    fun sentuh(teks: String): List<Temuan> = rapikan(diAwal(teks).groupBy { it.cocok.length }.toSortedMap(reverseOrder()).values.flatMap { it.sortedWith(urutan) })

    /** Halaman dengan tulisan persis `kata`. Kalau `baca` kosong, yang paling umum. */
    fun tepat(kata: String, baca: String? = null): Halaman? = (tulisan(kata).let { l -> if (baca == null) l.firstOrNull() else l.firstOrNull { it.baca == baca } }) ?: nama.tulisan(kata).firstOrNull { baca == null || it.baca == baca }

    /** Semua cara baca sebuah tulisan, dari yang paling umum. */
    fun tulisan(kata: String): List<Halaman> =
        String(Hoshi.tepat(sesi, kata.toByteArray()), Charsets.UTF_8).split('\n').filter { it.isNotEmpty() }.map { it.split('\t') }.filter { it[0] == kata }
            .flatMap { it[3].split(',') }.mapNotNull { it.toIntOrNull() }.map { Math.abs(it) }.distinct().map { halaman(it) }.sortedBy { peringkat(it.id) }

    /* ---------- pencarian ketikan ---------- */

    private fun rentang(u: Angka, kunci: (Halaman) -> String, awalan: String): IntRange {
        fun batas(lewati: Boolean): Int {
            var a = 0; var z = u.jumlah
            while (a < z) {
                val m = (a + z) ushr 1; val k = kunci(halaman(u[m] + 1))
                val c = if (lewati && k.startsWith(awalan)) -1 else k.compareTo(awalan)
                if (c < 0) a = m + 1 else z = m
            }
            return a
        }
        return batas(false) until batas(true)
    }

    private fun terbaik(u: Angka, r: IntRange, n: Int): List<Int> {
        val q = java.util.PriorityQueue<Int>(n + 1, compareByDescending { peringkat[it] })
        for (i in r) { val h = u[i]; if (q.size < n) q.add(h) else if (peringkat[h] < peringkat[q.peek()]) { q.poll(); q.add(h) } }
        return q.sortedBy { peringkat[it] }.map { it + 1 }
    }

    private fun saran(teks: String, latin: Boolean, n: Int): List<Halaman> {
        val o = LinkedHashSet<Int>()
        if (latin) {
            val z = Kana.lenturKetikan(teks); if (z.isEmpty()) return emptyList()
            o += terbaik(urutRomaji, rentang(urutRomaji, { Kana.lentur(it.romaji) }, z), n)
        } else {
            o += terbaik(urutKata, rentang(urutKata, { it.kata }, teks), n)
            val h = Kana.hira(teks)
            if (h.all { !Kana.kanji(it) }) o += terbaik(urutBaca, rentang(urutBaca, { Kana.hira(it.baca) }, h), n)
        }
        val id = o.sortedBy { peringkat(it) }
        return id.map { halaman(it) }.filter { it.utama == null || it.utama !in o }.take(n)
    }

    /** Yang ejaan longgarnya persis sama: "tokyo" untuk 東京. */
    private fun setara(teks: String): List<Halaman> {
        val z = Kana.lenturKetikan(teks); if (z.isEmpty()) return emptyList()
        val r = rentang(urutRomaji, { Kana.lentur(it.romaji) }, z); val o = ArrayList<Halaman>()
        for (i in r) { val h = halaman(urutRomaji[i] + 1); if (Kana.lentur(h.romaji) != z) break; o.add(h) }
        return o.sortedBy { peringkat(it.id) }.take(12)
    }

    private fun varian(q: String): List<String> {
        val o = LinkedHashSet<String>(); o += q
        o += Normalizer.normalize(q, Normalizer.Form.NFKC)
        o += q.replace(Regex("[っッー]{2,}")) { it.value.take(1) }
        o += q.replace(Regex("[っッー～〜！!？?。、]+$"), "")
        if (q.any { it in 'A'..'z' || it in '0'..'9' }) { o += lebar(q); o += lebar(q.uppercase()) }
        return o.filter { it.isNotEmpty() }
    }
    private fun lebar(s: String) = s.map { if (it in '!'..'~') it + 0xfee0 else it }.joinToString("")

    fun cari(mentah: String): Map<String, Any?> {
        val q = Normalizer.normalize(mentah, Normalizer.Form.NFC).trim().replace(Regex("\\s+"), " ").take(200)
        if (q.isEmpty()) return mapOf("q" to q, "hasil" to emptyList<Any>(), "nama" to emptyList<Any>())
        val latin = q.all { it.code < 128 || it in "āīūēō’" } && q.any { it.isLetter() }
        val sumber = if (latin) varian(q.replace(" ", "")) + Kana.kemungkinan(q) else varian(q)
        val penuh = ArrayList<Temuan>()
        if (q.length <= 40) for ((n, s) in sumber.withIndex()) for (t in diAwal(s, 64, s.length)) if (t.cocok == s) penuh.add(if (n == 0 || latin) t else Temuan(t.h, t.cocok, t.dasar, t.olah + 1, t.langkah, t.dari))
        val hasil = LinkedHashMap<Int, Map<String, Any?>>()
        val rapi = rapikan(penuh.sortedWith(urutan))
        if (!latin) for (t in rapi) hasil[t.h.id] = baris(t) else {
            // Romaji tidak menunjukkan panjang vokal, jadi "kohi" bisa berarti コーヒー. Yang lebih lazim didahulukan.
            val persis = rapi.filter { it.langkah.isEmpty() }; val ada = persis.map { it.h.id }.toSet()
            val campur = persis.map { it.h to peringkat(it.h.id).toLong() } + setara(q).filter { it.id !in ada }.map { it to peringkat(it.id) * 3L }
            for ((h, _) in campur.sortedBy { it.second }) if (h.utama == null || h.utama !in hasil) hasil[h.id] = mapOf("e" to h.ringkas())
            for (t in rapi) if (t.h.id !in hasil) hasil[t.h.id] = baris(t)
        }
        val tepat = hasil.size; val n = cariNama(q, latin, sumber)
        for (h in saran(if (latin) q else sumber.first(), latin, 40)) if (h.id !in hasil && (h.utama == null || h.utama !in hasil)) hasil[h.id] = mapOf("e" to h.ringkas())
        // Tidak ada yang cocok seutuhnya: anggap kalimat, tampilkan kata demi kata.
        if (tepat == 0 && !latin) {
            val k = Pemecah(this).pecah(q).filter { it.temuan != null }
            if (k.isNotEmpty() && (hasil.isEmpty() || k.size > 1) && n.none { it.kata == q }) return mapOf("q" to q, "kalimat" to k.map { baris(it.temuan!!) + mapOf("s" to it.teks) }, "hasil" to hasil.values.take(12), "nama" to emptyList<Any>())
        }
        return mapOf("q" to q, "tepat" to tepat, "hasil" to hasil.values.take(48), "nama" to n.map { mapOf("e" to it.ringkas()) }, "kanji" to if (q.length == 1) kanji.ringkas(q) else null, "namaTepat" to n.firstOrNull()?.let { it.kata == q || latin || Kana.hira(it.baca) == Kana.hira(q) })
    }

    /** Nama yang cocok, selalu terpisah dari kosakata. Yang persis di depan, lalu yang tulisannya diawali ketikan itu. */
    private fun cariNama(q: String, latin: Boolean, sumber: List<String>): List<Halaman> {
        val o = LinkedHashMap<Int, Halaman>(); fun taruh(l: List<Halaman>) = l.forEach { o[it.id] = it }
        if (latin) for (s in sumber) { if (s.all { Kana.jepang(it) }) taruh(if (s.length < 2) emptyList() else nama.bacaan(s, 24)) else taruh(nama.tulisan(s).take(8)) } else {
            if (q.length > 1 || Kana.kanji(q[0])) for (s in sumber.take(3)) taruh(nama.tulisan(s).take(8)); if (q.none { Kana.kanji(it) } && q.length > 1) taruh(nama.bacaan(q, 24)); if (q.length > 1 || Kana.kanji(q[0])) taruh(nama.awalan(q, 12))
        }
        return o.values.take(24)
    }

    /** [akhiran] menggantikan artinya, dan `sf` membuat tampilan mendahulukan arti itu di halaman katanya. */
    fun ringkas(h: Halaman, akhiran: String?): Map<String, Any?> = if (akhiran == null) h.ringkas() else h.ringkas() + mapOf("a" to akhiran, "sf" to true)

    /** Kata di dalam kalimat: kalau artinya di situ sudah pasti, arti itu yang ditampilkan, dan `m` menyebut nomornya. */
    fun ringkas(t: Temuan): Map<String, Any?> { val m = if (t.akhiran == null && t.makna >= 0) makna(t.h).getOrNull(t.makna) else null; return ringkas(t.h, t.akhiran).let { if (m == null) it else it + mapOf("a" to m.take(3).joinToString("; "), "m" to t.makna) } }

    fun baris(t: Temuan): Map<String, Any?> = linkedMapOf(
        "e" to ringkas(t), "n" to t.langkah.takeIf { it.isNotEmpty() }?.map { Bentuk.nama(it) }, "s" to t.cocok.takeIf { t.langkah.isNotEmpty() }, "dari" to t.dari,
    )

    /* ---------- halaman lengkap ---------- */

    private var perBlok = 32
    private fun barisIsi(id: Int): String {
        val mampat = isi.bita(id / perBlok); val inf = Inflater(true); val o = java.io.ByteArrayOutputStream(mampat.size * 4); val buf = ByteArray(16384)
        inf.setInput(mampat + 0)
        while (!inf.finished()) { val n = inf.inflate(buf); if (n == 0 && inf.needsInput()) break; o.write(buf, 0, n) }
        inf.end()
        return String(o.toByteArray(), Charsets.UTF_8).split('\n')[id % perBlok]
    }

    /** Isi semua entri di sebuah halaman kosakata, sudah diurai. */
    fun entri(h: Halaman): List<Map<*, *>> = h.isi.map { (id, _) -> bacaJson(barisIsi(id)) as Map<*, *> }

    /** Semua arti di entri pertama halaman ini, menurut urutan kamusnya. */
    fun makna(h: Halaman): List<List<String>> = if (h.nama || h.isi.isEmpty()) emptyList() else ((bacaJson(barisIsi(h.isi[0].first)) as Map<*, *>)["grup"] as? List<*>).orEmpty()
        .flatMap { ((it as Map<*, *>)["makna"] as? List<*>).orEmpty() }.map { ((it as Map<*, *>)["arti"] as? List<*>).orEmpty().map { x -> x.toString() } }

    fun lengkap(h: Halaman): Map<String, Any?> = if (h.nama) h.ringkas() + mapOf("kanji" to kanji.dalam(h.kata), "entri" to emptyList<Any>(), "lain" to nama.tulisan(h.kata).filter { it.id != h.id }.take(12).map { it.ringkas() }, "kosakata" to tulisan(h.kata).take(4).map { it.ringkas() }) else h.ringkas() + mapOf(
        "entri" to h.isi.map { (id, tanda) -> mapOf("tanda" to TANDA.filterIndexed { i, _ -> tanda and (1 shl i) != 0 }, "isi" to Mentah(barisIsi(id))) },
        "utama" to h.utama?.let { halaman(it).let { u -> mapOf("k" to u.kata, "b" to u.baca) } },
        "lain" to tulisan(h.kata).filter { it.id != h.id }.take(8).map { it.ringkas() },
        "kanji" to kanji.dalam(h.kata),
        "bagian" to majemuk.bagian(h).map { (x, akhiran) -> ringkas(x, akhiran) },
        "jadiNama" to nama.tulisan(h.kata).take(6).map { it.ringkas() },
    )

    companion object {
        /** Urutannya sama dengan alat/data.mjs. */
        val TANDA = listOf("★", "bentuk prioritas", "bentuk tak beraturan", "bentuk kanji lama", "bacaan usang", "bentuk jarang dipakai", "bentuk ateji", "bacaan khusus")
    }
}
