package id.kamusjepang.philook.inti

import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicInteger

/**
 * Pusat aplikasi. Tampilan (web/app.js) bertanya lewat alamat /api/..., dijawab oleh [jawab].
 * Pekerjaan yang lama (baca foto, ambil suara) langsung dijawab "ok", lalu hasilnya menyusul lewat [peristiwa].
 */
class Inti(private val berkas: Berkas, folderData: File, private val folderCache: File, suaraEdge: Boolean = true, private val peristiwa: (String, String) -> Unit) {
    val simpanan = Simpanan(folderData)
    val kamus = Kamus(berkas)
    val mesin by lazy { Mesin(berkas) }
    private val pemecah = Pemecah(kamus)
    private val pembaca by lazy { Pembaca(mesin) }
    private val pembacaKata by lazy { PembacaKata(pembaca, Pembetul(berkas, mesin.huruf), pemecah) }
    private val suara = Suara(File(folderCache, "suara"), edge = suaraEdge)
    private val kerjaFoto = Executors.newSingleThreadExecutor { Thread(it, "baca-foto") }
    private val kerjaSuara = Executors.newCachedThreadPool { Thread(it, "suara").apply { isDaemon = true } }
    val folderFoto = File(folderCache, "foto").apply { mkdirs() }

    class Foto(val id: Int, val citra: Citra) { @Volatile var kotak: List<Kotak> = emptyList(); @Volatile var batal = false }
    private val nomor = AtomicInteger((System.currentTimeMillis() / 1000 % 100000).toInt())
    @Volatile private var foto: Foto? = null
    private var pemanasan: Future<*>? = null

    /** Muat model pembaca foto di belakang layar begitu kamera dibuka. */
    fun siapkanFoto() { if (pemanasan == null) pemanasan = kerjaFoto.submit { runCatching { mesin.panaskan(); pembacaKata } } }

    /** Daftarkan foto baru. Gambar JPEG-nya harus sudah ada di folderFoto dengan nama <nomor>.jpg. */
    fun nomorFoto() = nomor.incrementAndGet()
    fun fotoBaru(id: Int, citra: Citra) {
        foto?.batal = true; foto = Foto(id, citra)
        folderFoto.listFiles()?.filter { it.name != "$id.jpg" }?.forEach { it.delete() }
        peristiwa("foto-siap", json(mapOf("i" to id, "w" to citra.w, "h" to citra.h)))
    }

    private fun kirimKata(f: Foto, s: List<Kotak>, maju: Double, selesai: Boolean, mulai: Long, bagian: Boolean = false) {
        if (f.batal) return
        val k = pembacaKata.kata(s)
        peristiwa("foto-kata", json(mapOf("i" to f.id, "maju" to maju, "selesai" to selesai, "bagian" to bagian, "dtk" to (System.nanoTime() - mulai) / 1e9, "kata" to k.map {
            mapOf("q" to it.q.map { q -> q.map { v -> Math.round(v * 10) / 10.0 } }, "x" to it.sisa.take(24), "y" to it.yakin, "kc" to it.kecil.takeIf { b -> b }, "lb" to it.label) + kamus.baris(it.temuan) + mapOf("s" to it.teks)
        })))
    }

    private fun bacaFoto(f: Foto) = kerjaFoto.submit {
        val t = System.nanoTime()
        try {
            f.kotak = pembaca.foto(f.citra, batal = { f.batal }) { s, m -> f.kotak = s; if (m < 1) kirimKata(f, s, m, false, t) }
            kirimKata(f, f.kotak, 1.0, true, t); if (!f.batal) simpanan.setel("dtk-foto", "%.1f".format(java.util.Locale.US, (System.nanoTime() - t) / 1e9))
        } catch (e: Throwable) { peristiwa("foto-gagal", json(mapOf("i" to f.id, "sebab" to e.toString()))) }
    }

    /** Baca ulang sepotong foto dengan perbesaran, untuk tulisan kecil yang terlewat. */
    private fun bacaBagian(f: Foto, x: Int, y: Int, w: Int, h: Int) = kerjaFoto.submit {
        val t = System.nanoTime()
        try {
            val c = f.citra.kotak(x, y, x + w, y + h); val x0 = x.coerceIn(0, f.citra.w - 1); val y0 = y.coerceIn(0, f.citra.h - 1); val sisi = maxOf(c.w, c.h)
            val baru = pembaca.foto(c, listOf(minOf(1280, maxOf(640, sisi * 2)) / 32 * 32), batal = { f.batal }).map { k -> Kotak(FloatArray(8) { i -> k.q[i] + if (i % 2 == 0) x0 else y0 }, k.u, k.arah, true) }
            f.kotak = pembaca.pilih(f.kotak + baru); kirimKata(f, f.kotak, 1.0, true, t, true)
        } catch (e: Throwable) { peristiwa("foto-gagal", json(mapOf("i" to f.id, "sebab" to e.toString()))) }
    }

    private fun koleksi() = simpanan.koleksi().mapNotNull { s -> kamus.tepat(s.kata, s.baca)?.let { mapOf("w" to s.waktu, "e" to it.ringkas()) } }

    /** Jawaban JSON untuk sebuah alamat, atau null kalau alamatnya tidak dikenal. */
    fun jawab(alamat: String, q: Map<String, String>): String? {
        fun a(k: String) = q[k] ?: ""
        return when (alamat) {
            "awal" -> json(mapOf(
                "setelan" to simpanan.setelan(), "koleksi" to koleksi(), "jumlah" to kamus.jumlah,
                "harian" to Harian.untuk(a("hari").toLongOrNull() ?: (System.currentTimeMillis() / 86400000)).mapNotNull { h -> kamus.tepat(h.kata, h.baca)?.let { e -> mapOf("e" to e.ringkas(), "bag" to h.bagian.map { listOf(it.first, it.second) }) } },
            ))
            "cari" -> json(kamus.cari(a("q")))
            "kata" -> (a("i").toIntOrNull()?.takeIf { it in 1..kamus.jumlah }?.let { kamus.halaman(it) } ?: kamus.tepat(a("k"), q["b"]) ?: kamus.tepat(a("k")) ?: kamus.sentuh(a("k")).firstOrNull()?.h)?.let { json(kamus.lengkap(it)) } ?: "null"
            "sentuh" -> json(kamus.sentuh(a("t").take(40)).take(8).map { kamus.baris(it) + mapOf("s" to it.cocok) })
            "pecah" -> json(pemecah.pecah(a("t").take(300)).map { p -> mapOf("dari" to p.mulai, "sampai" to p.akhir, "e" to p.temuan.firstOrNull()?.h?.ringkas()) })
            "setel" -> { simpanan.setel(a("k"), q["v"]); "true" }
            "koleksi" -> { if (a("aksi") == "tambah") simpanan.tambah(a("k"), a("b")) else simpanan.lepas(a("k"), a("b")); json(simpanan.koleksi().size) }
            "suara" -> {
                val n = a("n"); kerjaSuara.submit { val h = runCatching { suara.ambil(a("k"), a("b")) }.getOrNull(); peristiwa("suara", json(mapOf("n" to n, "sumber" to h?.sumber, "url" to h?.let { "/suara/" + it.berkas.name }))) }
                "true"
            }
            "siap-foto" -> { siapkanFoto(); "true" }
            "baca" -> foto?.takeIf { it.id == a("i").toIntOrNull() }?.let { bacaFoto(it); "true" } ?: "false"
            "bagian" -> foto?.takeIf { it.id == a("i").toIntOrNull() }?.let { bacaBagian(it, a("x").toInt(), a("y").toInt(), a("w").toInt(), a("h").toInt()); "true" } ?: "false"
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
