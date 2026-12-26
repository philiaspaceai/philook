package id.my.philiaspace.philook.inti

import java.io.File
import java.io.IOException
import java.util.zip.Deflater
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Pembaruan kamus dan aplikasi. Servernya dipalsukan, tapi kamusnya asli: kamus bawaan yang diberi edisi lebih baru. */
class PembaruanTest {
    private companion object {
        const val RUMAH = "https://server.contoh"
        val bawaan = File(System.getProperty("philook.bahan"))
        val kini by lazy { Bahan.berkas.let { Edisi.dari(File(bawaan, "kamus/info.json").readBytes()) } }
        val nanti by lazy { Edisi("2099.1.2.0", kini.jlpt) }
        fun bungkus(isi: Map<String, ByteArray>) = File.createTempFile("paket", ".zip").apply { deleteOnExit(); ZipOutputStream(outputStream().buffered()).use { z -> z.setLevel(Deflater.BEST_SPEED); for ((n, b) in isi) { z.putNextEntry(ZipEntry(n)); z.write(b) } } }
        fun info(e: Edisi) = String(File(bawaan, "kamus/info.json").readBytes()).replace(kini.revisi, e.revisi).replace(kini.jlpt, e.jlpt).toByteArray()
        val BERKAS = listOf("halaman.bin", "isi.bin", "katamata.bin", "peringkat.bin", "urut-baca.bin", "urut-kata.bin", "urut-romaji.bin", "blobs.bin", "hash.table", "bloom.filter", "mesin.json")
        val paket by lazy { bungkus(BERKAS.associate { "kamus/$it" to File(bawaan, "kamus/$it").readBytes() } + mapOf("kamus/info.json" to info(nanti), "gambar/baru.avif" to byteArrayOf(1, 2, 3))) }
    }

    /** Server palsu: alamat ke isi. Berkas yang tidak terdaftar dijawab 404; [putus] membuat semuanya gagal. */
    private class Server { val isi = HashMap<String, () -> ByteArray>(); val minta = ArrayList<String>(); @Volatile var putus = false }
    private fun Server.catatan(nama: String, vararg k: Pair<String, Any>) { isi["/$nama"] = { k.joinToString("\n") { "${it.first}=${it.second}" }.toByteArray() } }
    private fun Server.kamus(zip: File, e: Edisi = nanti, sidik: String? = null, alamat: String = "$RUMAH/k.zip") {
        catatan("kamus-${Pembaruan.FORMAT}.txt", "revisi" to e.revisi, "jlpt" to e.jlpt, "ukuran" to zip.length(), "bentang" to 1000, "sidik" to (sidik ?: Suara.sha256(zip.readBytes())), "alamat" to alamat); isi["/k.zip"] = { zip.readBytes() }
    }
    private fun Server.aplikasi(versi: String, b: ByteArray, android: Int = 26) { catatan("versi.txt", "versi" to versi, "android" to android, "ukuran" to b.size, "sidik" to Suara.sha256(b), "alamat" to "$RUMAH/a.apk"); isi["/a.apk"] = { b } }

    private inner class Hp(val server: Server = Server(), val folder: File = File.createTempFile("pembaruan", "").also { it.delete() }, versi: String? = "1.2.0", bawaan: Berkas = Bahan.berkas) {
        val pesan = java.util.concurrent.LinkedBlockingQueue<String>(); var jam = 1_000_000_000_000L; val simpanan = Simpanan(File(folder, "data"))
        private val klien = OkHttpClient.Builder().addInterceptor { c ->
            if (server.putus) throw IOException("putus"); val p = c.request().url.encodedPath; synchronized(server.minta) { server.minta += p }; val awal = c.request().header("Range")?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0
            val b = server.isi[p]?.invoke(); Response.Builder().request(c.request()).protocol(Protocol.HTTP_1_1).code(if (b == null) 404 else if (awal > 0) 206 else 200).message("").body((b?.copyOfRange(awal, b.size) ?: ByteArray(0)).toResponseBody()).build()
        }.build()
        val p = Pembaruan(File(folder, "pembaruan"), bawaan, simpanan, versi, 34, Pengunduh(klien), { jam }, "$RUMAH/kamus-${Pembaruan.FORMAT}.txt", "$RUMAH/versi.txt") { pesan.add(it) }
        val isi get() = File(folder, "pembaruan").list()!!.toSet()
        fun suruh(vararg q: Pair<String, String>) = p.jawab(mapOf(*q))
        /** Tunggu sampai pekerjaannya selesai, lalu kembalikan kabar terakhirnya. */
        fun tunggu(syarat: (String) -> Boolean): String { while (true) { val s = pesan.poll(60, java.util.concurrent.TimeUnit.SECONDS) ?: throw AssertionError("tidak ada kabar"); if (syarat(s)) return s } }
        fun cek(cara: String = "sekarang"): String { suruh("cek" to cara); return tunggu { "\"memeriksa\":false" in it } }
        fun unduh(apa: String): String { suruh("unduh" to apa); return tunggu { "\"jalan\":true" !in it } }
        fun kata() = p.pakai { b -> Kamus(b).diAwal("飲みました").first().h.kata }
    }
    private val kamusBaru = { s: String -> "\"baru\":\"2099.1.2.0\"" in s }

    @Test fun nomor() {
        assertTrue(bandingNomor("1.10.0", "1.9.9") > 0); assertTrue(bandingNomor("1.2", "1.2.0") == 0); assertTrue(bandingNomor("2026.9.30.0", "2026.10.1.0") < 0)
        assertTrue(Edisi("2026.1.1.0", "2026.2.1") > Edisi("2026.1.1.0", "2026.1.1")); assertTrue(Edisi("2026.1.2.0", "2025.1.1") > Edisi("2026.1.1.0", "2026.1.1"))
        assertTrue("edisi bawaan harus lengkap", kini.revisi != "0" && kini.jlpt != "0")
    }

    /** Dari tawaran sampai dipakai, termasuk setelah aplikasinya dibuka lagi. */
    @Test fun kamusBerganti() {
        val h = Hp(); h.server.kamus(paket); assertEquals("飲む", h.kata()); assertEquals(kini, h.p.edisi)
        assertTrue(h.cek().let { kamusBaru(it) && "\"siap\":false" in it }); val s = h.unduh("kamus"); assertTrue(s, "\"siap\":true" in s && "\"pesan\"" !in s)
        assertEquals("kamus lama tetap dipakai sampai diminta", kini, h.p.edisi); assertTrue(h.p.menunggu); assertNull(h.p.gambar("baru.avif"))
        assertEquals("飲む", h.kata()); assertEquals(nanti, h.p.edisi); assertFalse(h.p.menunggu); assertEquals(3L, h.p.gambar("baru.avif")!!.length()); assertNull(h.p.gambar("../kamus/info.json"))
        assertFalse(kamusBaru(h.suruh())); assertEquals(setOf("kamus-${Pembaruan.FORMAT}-2099.1.2.0-${kini.jlpt}", "kamus.txt"), h.isi)
        val lagi = Hp(h.server, h.folder); assertEquals("飲む", lagi.kata()); assertEquals(nanti, lagi.p.edisi)
        // Aplikasi versi berikutnya sudah membawa kamus yang sama: hasil unduhannya tidak dibutuhkan lagi.
        val setara = object : Berkas by Bahan.berkas { override fun baca(nama: String) = if (nama == "kamus/info.json") info(nanti) else Bahan.berkas.baca(nama) }
        val baru = Hp(h.server, h.folder, bawaan = setara); assertEquals("飲む", baru.kata()); assertNull(baru.p.gambar("baru.avif")); assertEquals(setOf("kamus.txt"), baru.isi)
    }

    /** Kamus unduhan yang membuat aplikasi mati saat dibuka hanya dicoba dua kali, lalu kembali ke bawaan. */
    @Test fun kamusBermasalah() {
        val h = Hp(); h.server.kamus(paket); h.cek(); h.unduh("kamus"); val f = File(h.folder, "pembaruan/kamus-${Pembaruan.FORMAT}-2099.1.2.0-${kini.jlpt}")
        File(f, "mencoba").writeText("1"); assertEquals("飲む", Hp(h.server, h.folder).kata()); assertFalse(File(f, "mencoba").exists()); assertTrue(f.exists())
        File(f, "mencoba").writeText("2"); val g = Hp(h.server, h.folder); assertEquals("飲む", g.kata()); assertEquals(kini, g.p.edisi); assertFalse(f.exists())
        // Rusak setelah terpasang, misalnya penyimpanan HP bermasalah.
        assertTrue(kamusBaru(g.cek())); g.unduh("kamus"); File(f, "kamus/halaman.bin").writeBytes(ByteArray(10)); assertEquals("飲む", g.kata()); assertEquals(kini, g.p.edisi); assertFalse(f.exists())
    }

    @Test fun paketDitolak() {
        fun coba(s: Server): Hp { val h = Hp(s); h.cek(); val k = h.unduh("kamus"); assertTrue(k, "\"pesan\":\"" in k && "\"siap\":false" in k); assertEquals("飲む", h.kata()); assertEquals(kini, h.p.edisi); assertTrue("${h.isi}", h.isi.all { it.endsWith(".txt") }); return h }
        coba(Server().apply { kamus(paket, sidik = "0".repeat(64)) })
        coba(Server().apply { kamus(bungkus(mapOf("kamus/info.json" to info(nanti)))) })
        coba(Server().apply { kamus(bungkus(mapOf("kamus/info.json" to info(Edisi("2099.9.9.0", kini.jlpt))))) })
        val h = coba(Server().apply { kamus(bungkus(mapOf("../../jahat.txt" to byteArrayOf(1), "kamus/info.json" to info(nanti)))) }); assertFalse(File(h.folder, "jahat.txt").exists() || File(h.folder.parentFile, "jahat.txt").exists())
    }

    @Test fun tidakAdaYangBaru() {
        val h = Hp(); assertFalse("server belum punya apa-apa", "\"baru\"" in h.cek())
        for (e in listOf(kini, Edisi("2020.1.1.0", kini.jlpt), Edisi(kini.revisi, "2020.1.1"))) { h.server.kamus(paket, e); assertFalse("$e", "\"baru\"" in h.cek()) }
        h.server.kamus(paket, alamat = "https://orang.lain/k.zip"); assertFalse("alamat di server lain ditolak", "\"baru\"" in h.cek()); h.server.kamus(paket, alamat = "http://server.contoh/k.zip"); assertFalse("harus terenkripsi", "\"baru\"" in h.cek())
        h.server.kamus(paket, Edisi(kini.revisi, "2099.1.1")); assertTrue(h.cek().let { "\"jlptSaja\":true" in it && "\"baru\":\"${kini.revisi}\"" in it })
        h.server.catatan("kamus-${Pembaruan.FORMAT}.txt", "revisi" to "2099.1.2.0/../x", "jlpt" to "1"); assertFalse("\"baru\"" in h.cek())
    }

    @Test fun sekaliSehari() {
        val h = Hp(); h.server.kamus(paket); h.server.putus = true; assertFalse("gagal diam-diam", "\"pesan\"" in h.cek("1")); assertTrue("\"pesan\":\"Belum bisa" in h.cek()); h.server.putus = false
        assertTrue("dicoba lagi setelah gagal", kamusBaru(h.cek("1"))); val n = h.server.minta.size; assertEquals(2, n); h.jam += 86_000_000; h.suruh("cek" to "1"); assertEquals(n, h.server.minta.size)
        h.jam += 500_000; h.cek("1"); assertEquals(n + 2, h.server.minta.size); h.jam -= 900_000_000; h.cek("1"); assertEquals("jam HP dimundurkan", n + 4, h.server.minta.size)
        assertTrue("\"otomatis\":false" in h.suruh("otomatis" to "0")); h.jam += 900_000_000; h.suruh("cek" to "1"); assertEquals(n + 4, h.server.minta.size); h.cek(); assertEquals(n + 6, h.server.minta.size); assertTrue("\"otomatis\":true" in h.suruh("otomatis" to "1"))
        // "Nanti" hanya berlaku untuk tawaran itu, dan tawarannya tetap ada setelah aplikasi dibuka lagi.
        assertTrue(Regex("\"kamus\":\\{[^}]*\"nanti\":true").containsMatchIn(h.suruh("nanti" to "kamus"))); assertTrue(kamusBaru(Hp(h.server, h.folder).suruh())); h.server.kamus(paket, Edisi("2099.1.3.0", kini.jlpt), sidik = "1".repeat(64)); assertTrue(Regex("\"kamus\":\\{[^}]*\"nanti\":false").containsMatchIn(h.cek()))
    }

    @Test fun aplikasiBaru() {
        val b = ByteArray(200_000) { (it * 7).toByte() }; val h = Hp(); h.server.aplikasi("1.3.0", b); assertTrue("\"baru\":\"1.3.0\"" in h.cek()); assertNull(h.p.apkSiap())
        assertTrue("\"siap\":true" in h.unduh("aplikasi")); assertEquals("PhiLook-1.3.0.apk", h.p.apkSiap()!!.name); assertEquals("PhiLook-1.3.0.apk", Hp(h.server, h.folder).p.apkSiap()!!.name)
        Hp(h.server, h.folder, versi = "1.3.0").let { assertNull(it.p.apkSiap()); assertFalse("APK yang sudah terpasang dihapus", "PhiLook-1.3.0.apk" in it.isi) }
        for ((v, a) in listOf("1.2.0" to 26, "1.1.9" to 26, "1.3.0" to 40)) { val g = Hp(); g.server.aplikasi(v, b, a); assertFalse("$v $a", "\"baru\"" in g.cek()) }
        val toko = Hp(versi = null); toko.server.aplikasi("1.3.0", b); assertFalse(toko.cek().let { "\"aplikasi\"" in it }); assertEquals("versi Play Store tidak menanyakan versi aplikasi", listOf("/kamus-${Pembaruan.FORMAT}.txt"), toko.server.minta); toko.suruh("unduh" to "aplikasi"); assertNull(toko.p.apkSiap())
    }

    /** Paket yang akan diterbitkan, dipasang persis seperti di HP. Foldernya dari PHILOOK_PAKET (lihat alat/kamus-baru.sh). */
    @Test fun paketTerbitan() {
        val dari = System.getenv("PHILOOK_PAKET"); assumeTrue(dari != null); val h = Hp(bawaan = object : Berkas by Bahan.berkas { override fun baca(nama: String) = if (nama == "kamus/info.json") info(Edisi("2000.1.1.0", kini.jlpt)) else Bahan.berkas.baca(nama) }); val f = File(dari)
        h.p.alamatKamus = "https://github.com/kamus-${Pembaruan.FORMAT}.txt"; h.server.isi["/kamus-${Pembaruan.FORMAT}.txt"] = { File(f, "kamus-${Pembaruan.FORMAT}.txt").readBytes() }; f.listFiles()!!.filter { it.extension == "zip" }.forEach { z -> h.server.isi["/philiaspaceai/philook/releases/download/kamus/${z.name}"] = { z.readBytes() } }
        assertEquals("飲む", h.kata()); assertTrue("\"baru\"" in h.cek()); val s = h.unduh("kamus"); assertTrue(s, "\"siap\":true" in s); assertEquals("飲む", h.kata()); assertEquals(Edisi.dari(File(f, "aset/kamus/info.json").readBytes()), h.p.edisi); assertTrue(h.p.gambar(File(f, "aset/gambar").list()!!.first())!!.isFile)
    }
}
