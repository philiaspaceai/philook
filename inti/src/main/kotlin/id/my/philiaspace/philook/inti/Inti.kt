package id.my.philiaspace.philook.inti

import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** Semua yang bergantung pada data kamus, supaya bisa diganti sekaligus saat ada kamus baru. */
private class Rak(berkas: Berkas, mesin: () -> Mesin) {
    val kamus = Kamus(berkas)
    val pemecah = Pemecah(kamus)
    val pembacaKata by lazy { PembacaKata(pemecah) }
    private val pembetul by lazy { Pembetul(berkas, mesin().huruf) }
    val cerdas by lazy { Cerdas(berkas, mesin().huruf, pembetul) }
    val balon by lazy { Balon(mesin(), pembetul) }

    private val siaga = AtomicBoolean()
    /** Memuat model kalimat di belakang layar, supaya kalimat pertama tidak menunggu. Aman dipanggil berkali-kali. */
    fun siagakan() { if (siaga.compareAndSet(false, true)) Thread({ runCatching { kamus.yomiwake.baca("日本") } }, "muat-yomiwake").apply { isDaemon = true; priority = Thread.MIN_PRIORITY }.start() }
}

/**
 * Pusat aplikasi. Tampilan (web/app.js) bertanya lewat alamat /api/..., dijawab oleh [jawab].
 * Pekerjaan yang lama (baca foto, ambil suara) langsung dijawab "ok", lalu hasilnya menyusul lewat [peristiwa].
 */
class Inti(private val berkas: Berkas, folderData: File, private val folderCache: File, private val folderInduk: File = folderData.absoluteFile.parentFile, suaraEdge: Boolean = true, versi: String? = null, sdk: Int = 0, private val peristiwa: (String, String) -> Unit) {
    val simpanan = Simpanan(folderData)
    private val gudang = Gudang(File(folderInduk, "model"))
    private val keahlian = Keahlian(simpanan, gudang)
    val mesin by lazy { Mesin(berkas, gudang = gudang) }
    private val pembaca by lazy { Pembaca(mesin) }
    val pembaruan = Pembaruan(File(folderInduk, "pembaruan"), berkas, simpanan, versi, sdk) { peristiwa("pembaruan", it) }
    @Volatile private var rak = pembaruan.pakai { Rak(it, ::mesin) }
    val kamus get() = rak.kamus
    private val suara = Suara(File(folderCache, "suara"), edge = suaraEdge)
    private val kerjaFoto = Executors.newSingleThreadExecutor { Thread(it, "baca-foto") }
    private val kerjaSuara = Executors.newCachedThreadPool { Thread(it, "suara").apply { isDaemon = true } }
    val folderFoto = File(folderCache, "foto").apply { mkdirs() }

    /** [manga]: null = sistem yang memutuskan, selain itu pilihan pengguna di layar foto. */
    class Foto(val id: Int, val citra: Citra) {
        @Volatile var bacaan = Bacaan(emptyList()); @Volatile var batal = false; @Volatile var manga: Boolean? = null
        val balon = HashMap<String, Bagian?>()
    }
    private val nomor = AtomicInteger((System.currentTimeMillis() / 1000 % 100000).toInt())
    @Volatile private var foto: Foto? = null
    private var pemanasan: Future<*>? = null

    /** Muat model pembaca foto di belakang layar begitu kamera dibuka. */
    fun siapkanFoto() { rak.siagakan(); if (pemanasan == null) pemanasan = kerjaFoto.submit { runCatching { mesin.panaskan(keahlian.pilihan().kedua); rak.cerdas; rak.pembacaKata } } }

    /** Daftarkan foto baru. Gambar JPEG-nya harus sudah ada di folderFoto dengan nama <nomor>.jpg. */
    fun nomorFoto() = nomor.incrementAndGet()
    fun fotoBaru(id: Int, citra: Citra) {
        foto?.batal = true; foto = Foto(id, citra)
        folderFoto.listFiles()?.filter { it.name != "$id.jpg" }?.forEach { it.delete() }
        peristiwa("foto-siap", json(mapOf("i" to id, "w" to citra.w, "h" to citra.h)))
    }

    /** Rakit bacaan menjadi kata lalu kirim ke tampilan. Hasil sementara tidak memanggil spesialis balon dan tidak diberi tanda ragu. */
    private fun kirimKata(f: Foto, maju: Double, selesai: Boolean, mulai: Long, bagian: Boolean = false) {
        if (f.batal) return; val r = rak; val pakai = keahlian.pilihan(); var l = r.cerdas.rakit(f.bacaan, f.manga == true, selesai); val manga = f.manga ?: (pakai.balon != null && r.balon.halamanManga(l))
        if (selesai && pakai.balon != null) l = r.balon.perbaiki(f.citra, l, pakai.balon, f.manga == true, f.balon, halaman = manga) { f.batal }
        if (f.batal) return
        peristiwa("foto-kata", json(mapOf("i" to f.id, "maju" to maju, "selesai" to selesai, "bagian" to bagian, "manga" to manga, "dtk" to (System.nanoTime() - mulai) / 1e9, "kata" to r.pembacaKata.kata(l, !selesai).map {
            mapOf("q" to it.q.map { q -> q.map { v -> Math.round(v * 10) / 10.0 } }, "x" to it.sisa.take(24), "y" to it.yakin, "kc" to it.kecil.takeIf { b -> b }, "rg" to it.ragu.takeIf { b -> b }, "lb" to it.label) + r.kamus.baris(it.temuan) + mapOf("s" to it.teks)
        })))
    }
    private fun kerjakan(f: Foto, isi: (Long) -> Unit) = kerjaFoto.submit { val t = System.nanoTime(); try { if (!f.batal) isi(t) } catch (e: Throwable) { peristiwa("foto-gagal", json(mapOf("i" to f.id, "sebab" to e.toString()))) } }

    private fun bacaFoto(f: Foto) = kerjakan(f) { t ->
        f.bacaan = pembaca.foto(f.citra, pakai = keahlian.pilihan(), batal = { f.batal }) { s, m -> f.bacaan = s; if (m < 1) kirimKata(f, m, false, t) }
        kirimKata(f, 1.0, true, t); if (!f.batal) simpanan.setel("dtk-foto", "%.1f".format(java.util.Locale.US, (System.nanoTime() - t) / 1e9))
    }

    /** Baca ulang sepotong foto untuk tulisan kecil yang terlewat. Kata yang sudah terbaca yakin tidak ditimpa. */
    private fun bacaBagian(f: Foto, x: Int, y: Int, w: Int, h: Int) = kerjakan(f) { t ->
        f.bacaan = rak.cerdas.sisipkan(f.bacaan, pembaca.bagian(f.citra, x, y, w, h, keahlian.pilihan()) { f.batal }); kirimKata(f, 1.0, true, t, true)
    }

    // ---------- model yang diunduh terpisah
    private val sedangUnduh = java.util.concurrent.ConcurrentHashMap<String, java.util.concurrent.atomic.AtomicBoolean>()
    private fun unduh(id: String) {
        val henti = java.util.concurrent.atomic.AtomicBoolean(); if (!gudang.kenal(id) || sedangUnduh.putIfAbsent(id, henti) != null) return
        kerjaSuara.submit {
            val sebab = try { if (gudang.unduh(id, { henti.get() }) { peristiwa("unduhan", json(mapOf("id" to id, "maju" to it))) }) { keahlian.pakai(id, true); null } else "" } catch (e: Gagal) { e.pesan } catch (e: Throwable) { "Unduhannya gagal. Coba lagi nanti." }
            sedangUnduh.remove(id); peristiwa("unduhan", json(mapOf("id" to id, "selesai" to true, "gagal" to sebab?.takeIf { it.isNotEmpty() })))
        }
    }
    /** Dikerjakan di antrean baca foto, supaya modelnya tidak dicabut saat sedang dipakai. */
    private fun hapusModel(id: String) { if (!gudang.kenal(id)) return; sedangUnduh[id]?.set(true); keahlian.pakai(id, false); kerjaFoto.submit { mesin.lepas(id); gudang.hapus(id); peristiwa("unduhan", json(mapOf("id" to id, "selesai" to true))) } }
    private fun daftarPembaca() = keahlian.daftar() + mapOf("unduh" to sedangUnduh.keys.toList())

    private fun koleksi() = simpanan.koleksi().mapNotNull { s -> kamus.tepat(s.kata, s.baca)?.let { mapOf("w" to s.waktu, "e" to it.ringkas()) } }

    /** Jawaban JSON untuk sebuah alamat, atau null kalau alamatnya tidak dikenal. */
    fun jawab(alamat: String, q: Map<String, String>): String? {
        fun a(k: String) = q[k] ?: ""
        return when (alamat) {
            "awal" -> json(mapOf(
                "setelan" to simpanan.setelan(), "koleksi" to koleksi(), "jumlah" to kamus.jumlah,
                "harian" to Harian.untuk(a("hari").toLongOrNull() ?: (System.currentTimeMillis() / 86400000)).mapNotNull { h -> kamus.tepat(h.kata, h.baca)?.let { e -> mapOf("e" to e.ringkas(), "bag" to h.bagian.map { listOf(it.first, it.second) }) } },
            ))
            "cari" -> { rak.siagakan(); json(kamus.cari(a("q"))) }
            "kata" -> (a("i").toIntOrNull()?.takeIf { it in 1..kamus.jumlah || it - KamusNama.DASAR in 0 until kamus.nama.jumlah }?.let { kamus.halaman(it) } ?: kamus.tepat(a("k"), q["b"]) ?: kamus.tepat(a("k")) ?: kamus.sentuh(a("k")).firstOrNull()?.h)?.let { json(kamus.lengkap(it)) } ?: "null"
            "kanji" -> kamus.kanji.lengkap(a("k"), kamus)?.let { json(it) } ?: "null"
            "sentuh" -> json(kamus.sentuh(a("t").take(40)).take(8).map { kamus.baris(it) + mapOf("s" to it.cocok) })
            "pecah" -> json(rak.pemecah.pecah(a("t").take(300)).map { p -> mapOf("dari" to p.mulai, "sampai" to p.akhir, "e" to p.temuan?.let { kamus.ringkas(it) }) })
            "setel" -> { simpanan.setel(a("k"), q["v"]); "true" }
            "koleksi" -> { if (a("aksi") == "tambah") simpanan.tambah(a("k"), a("b")) else simpanan.lepas(a("k"), a("b")); json(simpanan.koleksi().size) }
            "suara" -> {
                val n = a("n"); kerjaSuara.submit { val h = runCatching { suara.ambil(a("k"), a("b")) }.getOrNull(); peristiwa("suara", json(mapOf("n" to n, "sumber" to h?.sumber, "url" to h?.let { "/suara/" + it.berkas.name }))) }
                "true"
            }
            "siap-foto" -> { siapkanFoto(); "true" }
            "baca" -> foto?.takeIf { it.id == a("i").toIntOrNull() }?.let { bacaFoto(it); "true" } ?: "false"
            "bagian" -> foto?.takeIf { it.id == a("i").toIntOrNull() }?.let { bacaBagian(it, a("x").toInt(), a("y").toInt(), a("w").toInt(), a("h").toInt()); "true" } ?: "false"
            "manga" -> foto?.takeIf { it.id == a("i").toIntOrNull() }?.let { f -> f.manga = a("on") == "1"; kerjakan(f) { t -> kirimKata(f, 1.0, true, t) }; "true" } ?: "false"
            "pembaca" -> { q["mode"]?.let { keahlian.mode(it) }; q["pakai"]?.let { keahlian.pakai(it, a("on") == "1") }; q["unduh"]?.let { unduh(it) }; q["batal"]?.let { sedangUnduh[it]?.set(true) }; q["hapus"]?.let { hapusModel(it) }; json(daftarPembaca()) }
            // Nomor kata berbeda di tiap edisi, jadi tampilan sendiri yang meminta kamus barunya dipakai, lalu memuat ulang semua katanya.
            "pembaruan" -> { if (q["pakai"] == "1" && pembaruan.menunggu) rak = pembaruan.pakai { Rak(it, ::mesin) }; pembaruan.jawab(q) }
            "tutup-foto" -> { foto?.batal = true; foto = null; "true" }
            else -> null
        }
    }

    /** Berkas hasil kerja: /foto/12.jpg dan /suara/abc-0.mp3. */
    fun hasil(alamat: String): File? {
        val (jenis, nama) = alamat.trim('/').split('/').takeIf { it.size == 2 } ?: return null
        if (!Regex("[a-z0-9-]+\\.(jpg|mp3)").matches(nama)) return null
        return (when (jenis) { "foto" -> File(folderFoto, nama); "suara" -> File(File(folderCache, "suara"), nama); else -> return null }).takeIf { it.exists() }
    }
}
