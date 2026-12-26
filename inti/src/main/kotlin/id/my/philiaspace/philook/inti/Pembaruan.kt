package id.my.philiaspace.philook.inti

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URI
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import java.util.zip.ZipFile

/** Nomor seperti 1.2.0 atau 2026.12.21.0, dibandingkan per angka. */
fun bandingNomor(a: String, b: String): Int {
    val x = a.split('.').map { it.toIntOrNull() ?: 0 }; val y = b.split('.').map { it.toIntOrNull() ?: 0 }
    for (i in 0 until maxOf(x.size, y.size)) (x.getOrElse(i) { 0 }).compareTo(y.getOrElse(i) { 0 }).let { if (it != 0) return it }
    return 0
}

/** Data kamus dikenali dari revisi Jitendex JP-ID dan revisi level JLPT-nya. */
data class Edisi(val revisi: String, val jlpt: String) : Comparable<Edisi> {
    override fun compareTo(other: Edisi) = bandingNomor(revisi, other.revisi).let { if (it != 0) it else bandingNomor(jlpt, other.jlpt) }
    companion object {
        /** Dari kamus/info.json. */
        fun dari(b: ByteArray): Edisi { val t = String(b, Charsets.UTF_8); val (r, j) = listOf("revisi", "jlpt").map { Regex("\"$it\":\"([0-9.]+)\"").find(t)?.groupValues?.get(1) ?: "0" }; return Edisi(r, j) }
    }
}

/** Bahan bawaan, kecuali kamus kosakata dan kamus namanya yang diambil dari folder hasil unduhan. */
class BerkasPembaruan(private val bawaan: Berkas, folder: File) : Berkas {
    private val baru = BerkasFolder(folder); private val adaNama = File(folder, "nama/info.json").isFile
    /** Data kanji baru ada sejak 1.6.0, jadi kamus unduhan yang lebih lama memakai yang bawaan. */
    private val adaKanji = File(folder, "kamus/kanji.bin").isFile
    private fun unduhan(nama: String) = nama.startsWith("kamus/") && (adaKanji || nama != "kamus/kanji.bin") || adaNama && nama.startsWith("nama/")
    override fun buka(nama: String) = if (unduhan(nama)) baru.buka(nama) else bawaan.buka(nama)
    override fun baca(nama: String) = if (unduhan(nama)) baru.baca(nama) else bawaan.baca(nama)
    override fun folderMesin() = baru.folderMesin()
}

/**
 * Pembaruan kamus dan aplikasi. Servernya hanya dua catatan kecil di rilis GitHub (baris kunci=nilai) yang menunjuk berkas terbarunya.
 *
 * Kamus baru dibongkar ke folder sendiri dan dicoba dulu. Kamus lama tidak disentuh sampai yang baru terbukti bisa dibuka,
 * dan kamus bawaan di dalam aplikasi selalu ada sebagai jaring pengaman.
 *
 * [alamatKamus] dan [alamatVersi] bisa diganti untuk uji. [versi] = versi aplikasi ini, atau null kalau aplikasinya diperbarui oleh Play Store.
 */
class Pembaruan(
    private val folder: File, private val bawaan: Berkas, private val simpanan: Simpanan, private val versi: String?, private val sdk: Int = 0,
    private val pengunduh: Pengunduh = Pengunduh(), private val jam: () -> Long = System::currentTimeMillis,
    @Volatile var alamatKamus: String = "$RILIS/download/kamus/kamus-$FORMAT.txt", @Volatile var alamatVersi: String = "$RILIS/latest/download/versi.txt", private val kabar: (String) -> Unit,
) {
    /** Yang ditawarkan server. [ruang] = tempat yang dibutuhkan setelah dibongkar. */
    private class Tawaran(val nama: String, val edisi: Edisi?, val ukuran: Long, val ruang: Long, val sidik: String, val alamat: String)
    private class Kerja { val henti = AtomicBoolean(); @Volatile var maju = 0.0; @Volatile var memasang = false }

    private val kerja = Executors.newCachedThreadPool { Thread(it, "pembaruan").apply { isDaemon = true } }
    private val memeriksa = AtomicBoolean()
    @Volatile private var kerjaKamus: Kerja? = null
    @Volatile private var kerjaAplikasi: Kerja? = null
    /** Kamus yang sedang dipakai. */
    @Volatile var edisi = Edisi.dari(bawaan.baca("kamus/info.json")); private set
    @Volatile private var folderPakai: File? = null

    init {
        // Sisa unduhan atau pemasangan yang sudah tidak dibutuhkan. APK yang barusan dipasang ikut terhapus di sini.
        folder.mkdirs(); val pakai = listOfNotNull(tawaranKamus()?.let { zip(it) }, tawaranAplikasi()?.let { apk(it) }).flatMap { listOf(it, pengunduh.sebagian(it)) }
        folder.listFiles()?.filter { it.name.endsWith(".bongkar") || it.extension in listOf("zip", "apk", "sebagian") && it !in pakai }?.forEach { it.deleteRecursively() }
    }

    /* ---------- memilih dan memasang kamus ---------- */

    private fun folderKamus(e: Edisi) = File(folder, "kamus-$FORMAT-${e.revisi}-${e.jlpt}")
    /** Kamus unduhan yang sudah lolos percobaan dan lebih baru dari bawaan, dari yang terbaru. */
    private fun terpasang(): List<File> {
        val b = Edisi.dari(bawaan.baca("kamus/info.json"))
        return (folder.listFiles { f -> f.name.startsWith("kamus-$FORMAT-") && File(f, SIAP).exists() } ?: emptyArray()).map { it to (runCatching { edisiDi(it) }.getOrNull() ?: b) }.filter { it.second > b }.sortedByDescending { it.second }.map { it.first }
    }
    private fun edisiDi(f: File) = Edisi.dari(File(f, "kamus/info.json").readBytes())

    /**
     * Buka kamus terbaru yang ada dengan [buka]. Kalau kamus unduhan gagal dibuka, atau dua kali membuat aplikasinya mati di tengah
     * jalan, kamus itu dibuang dan yang sebelumnya dipakai lagi.
     */
    @Synchronized fun <T> pakai(buka: (Berkas) -> T): T {
        for (f in terpasang()) {
            val coba = File(f, "mencoba"); val n = runCatching { coba.readText().toInt() }.getOrDefault(0)
            if (n < 2) try {
                coba.writeText("${n + 1}"); val h = buka(BerkasPembaruan(bawaan, f)); coba.delete(); edisi = edisiDi(f); folderPakai = f; rapikan(); return h
            } catch (e: Throwable) { if (e is OutOfMemoryError) throw e }
            f.deleteRecursively()
        }
        edisi = Edisi.dari(bawaan.baca("kamus/info.json")); folderPakai = null; rapikan(); return buka(bawaan)
    }
    /** Ada kamus baru yang sudah terpasang tapi belum dipakai. */
    val menunggu get() = terpasang().firstOrNull().let { it != null && it != folderPakai }
    /** Berkas yang masih terbuka tetap bisa dibaca sampai ditutup, jadi kamus lama aman dihapus. */
    private fun rapikan() { if (kerjaKamus == null) folder.listFiles { f -> f.isDirectory && f.name.startsWith("kamus-") && f != folderPakai }?.forEach { it.deleteRecursively() } }

    /** Gambar ilustrasi yang ikut diperbarui bersama kamusnya. */
    fun gambar(nama: String): File? = folderPakai?.let { File(it, "gambar/$nama") }?.takeIf { Regex("[\\w.-]+").matches(nama) && it.isFile }

    private fun pasangKamus(zip: File, t: Tawaran) {
        val ke = folderKamus(t.edisi!!); val b = File(folder, ke.name + ".bongkar"); b.deleteRecursively()
        try {
            ZipFile(zip).use { z ->
                for (e in z.entries()) {
                    if (e.isDirectory) continue; if (!NAMA.matches(e.name)) throw IOException("berkas asing: ${e.name}")
                    val f = File(b, e.name); f.parentFile.mkdirs(); FileOutputStream(f).use { o -> z.getInputStream(e).use { it.copyTo(o, 1 shl 16) }; o.fd.sync() }
                }
            }
            if (edisiDi(b) != t.edisi) throw IOException("edisinya tidak cocok"); periksa(BerkasPembaruan(bawaan, b))
            ke.deleteRecursively(); if (!b.renameTo(ke)) throw IOException("tidak bisa dipindah"); File(ke, SIAP).writeText(t.sidik)
        } finally { b.deleteRecursively(); zip.delete() }
    }

    /** Dibuka dan dipakai mencari beberapa kata yang pasti ada, sebelum menggantikan kamus lama. */
    private fun periksa(b: Berkas) {
        val k = Kamus(b); val harap = Regex("\"halaman\":(\\d+)").find(String(b.baca("kamus/info.json")))?.groupValues?.get(1)?.toInt()
        if (k.jumlah != harap || k.diAwal("食べました").firstOrNull()?.h?.kata != "食べる" || k.tepat("猫", "ねこ")?.let { k.lengkap(it) } == null || k.nama.tulisan("新宿").none { it.baca == "しんじゅく" } || k.nama.bacaan("たなか", 9).none { it.kata == "田中" } || k.kanji.ringkas("食") == null) throw IOException("kamusnya tidak bisa dipakai"); b.buka("kamus/katamata.bin")
    }

    /* ---------- tawaran dari server ---------- */

    private fun simpan(nama: String, isi: String?) { val f = File(folder, nama); if (isi == null) f.delete() else { val t = File(folder, "$nama.baru"); t.writeText(isi); t.renameTo(f) } }
    private fun baca(nama: String): Map<String, String>? = File(folder, nama).takeIf { it.isFile }?.readLines()?.filter { '=' in it }?.associate { it.substringBefore('=').trim() to it.substringAfter('=').trim() }
    private fun Map<String, String>.nomor(k: String) = this[k]?.takeIf { Regex("[0-9]+(\\.[0-9]+)*").matches(it) }
    private fun Map<String, String>.angka(k: String) = this[k]?.toLongOrNull()?.takeIf { it > 0 }

    /** Berkasnya harus di server yang sama dengan catatannya. Catatan yang tidak lengkap dianggap tidak ada. */
    private fun Map<String, String>.tawaran(nama: String, edisi: Edisi?, dari: String): Tawaran? {
        val sidik = this["sidik"]?.takeIf { Regex("[0-9a-f]{64}").matches(it) }; val alamat = this["alamat"]?.takeIf { a -> runCatching { URI(a).run { host == URI(dari).host && scheme == URI(dari).scheme } }.getOrDefault(false) }
        return Tawaran(nama, edisi, angka("ukuran") ?: return null, angka("bentang") ?: 0, sidik ?: return null, alamat ?: return null)
    }
    private fun tawaranKamus(): Tawaran? { val c = baca("kamus.txt") ?: return null; val e = Edisi(c.nomor("revisi") ?: return null, c.nomor("jlpt") ?: return null); return c.tawaran(e.revisi, e, alamatKamus)?.takeIf { e > edisi } }
    private fun tawaranAplikasi(): Tawaran? { val c = (if (versi == null) null else baca("versi.txt")) ?: return null; val v = c.nomor("versi") ?: return null; return c.tawaran(v, null, alamatVersi)?.takeIf { bandingNomor(v, versi!!) > 0 && (c.angka("android") ?: 0) <= sdk } }

    private val otomatis get() = simpanan.setelan()["cek-otomatis"] != "0"
    private val terakhir get() = simpanan.setelan()["cek-baru"]?.toLongOrNull() ?: 0

    /** Tanya server apakah ada yang baru. Tanpa [diminta], paling sering sekali sehari dan tidak pernah mengeluh kalau gagal. */
    private fun cek(diminta: Boolean) {
        val lewat = jam() - terakhir; if (!diminta && (!otomatis || lewat in 0 until SEHARI)) return; if (!memeriksa.compareAndSet(false, true)) return; kabarkan()
        kerja.submit {
            val gagal = runCatching { simpan("kamus.txt", pengunduh.teks(alamatKamus)); if (versi != null) simpan("versi.txt", pengunduh.teks(alamatVersi)); simpanan.setel("cek-baru", jam().toString()) }.isFailure
            memeriksa.set(false); kabarkan(if (gagal && diminta) "Belum bisa mengecek. Cek internetnya, lalu coba lagi." else null)
        }
    }

    /* ---------- mengunduh ---------- */

    private fun zip(t: Tawaran) = File(folder, "${folderKamus(t.edisi!!).name}.zip")
    private fun apk(t: Tawaran) = File(folder, "PhiLook-${t.nama}.apk")
    /** APK versi baru yang sudah utuh dan tinggal dipasang. */
    fun apkSiap(): File? = tawaranAplikasi()?.let { t -> apk(t).takeIf { it.length() == t.ukuran } }

    private fun unduhKamus() {
        val t = tawaranKamus() ?: return; synchronized(this) { if (kerjaKamus != null || folderKamus(t.edisi!!).let { File(it, SIAP).exists() }) return; kerjaKamus = Kerja() }
        jalankan(kerjaKamus!!, t, zip(t), { kerjaKamus = null }) { pasangKamus(zip(t), t) }
    }
    private fun unduhAplikasi() { val t = tawaranAplikasi() ?: return; synchronized(this) { if (kerjaAplikasi != null || apkSiap() != null) return; kerjaAplikasi = Kerja() }; jalankan(kerjaAplikasi!!, t, apk(t), { kerjaAplikasi = null }) { } }

    private fun jalankan(k: Kerja, t: Tawaran, ke: File, usai: () -> Unit, lanjut: () -> Unit) {
        folder.listFiles { f -> f.isFile && f.extension in listOf(ke.extension, "sebagian") && f.name.substringBefore('-') == ke.name.substringBefore('-') && f.nameWithoutExtension != ke.nameWithoutExtension }?.forEach { it.delete() }
        k.maju = pengunduh.sebagian(ke).length().toDouble() / t.ukuran; kabarkan()
        kerja.submit {
            val sebab = try {
                if (ke.length() == t.ukuran || pengunduh.unduh(ke, t.ukuran, t.sidik, listOf(t.alamat), t.ruang, { k.henti.get() }) { k.maju = it; kabarkan() }) { k.memasang = true; kabarkan(); lanjut() }; null
            } catch (e: Gagal) { e.pesan } catch (e: Throwable) { "Pembaruannya gagal dipasang, jadi yang lama tetap dipakai. Coba lagi nanti." }
            usai(); kabarkan(sebab)
        }
    }

    /* ---------- untuk tampilan ---------- */

    private fun kabarkan(pesan: String? = null) = kabar(json(keadaan() + mapOf("pesan" to pesan)))

    private fun keadaan(): Map<String, Any?> {
        val s = simpanan.setelan()
        fun isi(kini: String, t: Tawaran?, k: Kerja?, ke: File?, siap: Boolean, nanti: String?) = mapOf(
            "kini" to kini, "baru" to t?.nama, "ukuran" to t?.ukuran, "jalan" to (k != null), "memasang" to (k?.memasang == true), "siap" to siap, "nanti" to (t != null && nanti == t.sidik.take(12)),
            "maju" to (k?.maju ?: if (t == null || ke == null) 0.0 else pengunduh.sebagian(ke).length().toDouble() / t.ukuran),
        )
        val k = tawaranKamus(); val a = tawaranAplikasi()
        return mapOf(
            "otomatis" to otomatis, "cek" to terakhir, "memeriksa" to memeriksa.get(),
            "kamus" to isi(edisi.revisi, k, kerjaKamus, k?.let { zip(it) }, menunggu, s["nanti-kamus"]) + mapOf("jlptSaja" to (k != null && k.edisi!!.revisi == edisi.revisi)),
            "aplikasi" to versi?.let { isi(it, a, kerjaAplikasi, a?.let { x -> apk(x) }, apkSiap() != null, s["nanti-aplikasi"]) },
        )
    }

    /** Perintah dari tampilan; selalu dijawab keadaan terbarunya. */
    fun jawab(q: Map<String, String>): String {
        q["otomatis"]?.let { simpanan.setel("cek-otomatis", if (it == "1") null else "0") }
        when (q["cek"]) { "1" -> cek(false); "sekarang" -> cek(true) }
        when (q["unduh"]) { "kamus" -> unduhKamus(); "aplikasi" -> unduhAplikasi() }
        when (q["batal"]) { "kamus" -> kerjaKamus?.henti?.set(true); "aplikasi" -> kerjaAplikasi?.henti?.set(true) }
        when (q["nanti"]) { "kamus" -> tawaranKamus()?.let { simpanan.setel("nanti-kamus", it.sidik.take(12)) }; "aplikasi" -> tawaranAplikasi()?.let { simpanan.setel("nanti-aplikasi", it.sidik.take(12)) } }
        return json(keadaan())
    }

    companion object {
        /** Naikkan kalau susunan berkas di bahan/aset/kamus atau bahan/aset/nama berubah, supaya aplikasi lama tidak menerima data yang tidak dikenalnya. */
        const val FORMAT = 2
        private const val RILIS = "https://github.com/philiaspaceai/philook/releases"
        private const val SIAP = "siap"
        private const val SEHARI = 86_400_000L
        private val NAMA = Regex("(kamus|gambar|nama)/[\\w.-]+")
    }
}
