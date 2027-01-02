package id.my.philiaspace.philook.inti

import java.io.File
import java.io.IOException
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Pengelola model tambahan. Servernya dipalsukan, jadi tidak butuh internet. */
class GudangTest {
    private val isi = ByteArray(300_000) { (it * 31 + it / 251).toByte() }
    private val barang = Gudang.Barang("kuno", isi.size.toLong(), Suara.sha256(isi), listOf("https://satu.contoh/a", "https://dua.contoh/a"))
    private fun folder() = File.createTempFile("gudang", "").also { it.delete() }
    /** [server] menerima nama server dan posisi awal yang diminta, lalu mengembalikan kode HTTP dan isinya. */
    private fun gudang(f: File, minta: MutableList<String> = ArrayList(), server: (String, Int) -> Pair<Int, ByteArray>) = Gudang(f, listOf(barang), Pengunduh(OkHttpClient.Builder().addInterceptor { c ->
        val awal = c.request().header("Range")?.removePrefix("bytes=")?.removeSuffix("-")?.toInt() ?: 0; minta += "${c.request().url.host} $awal"; val (kode, b) = server(c.request().url.host, awal)
        Response.Builder().request(c.request()).protocol(Protocol.HTTP_1_1).code(kode).message("").body(b.toResponseBody()).build()
    }.build()))
    private fun dari(awal: Int, sampai: Int = isi.size) = isi.copyOfRange(awal, sampai)

    @Test fun utuh() {
        val f = folder(); val g = gudang(f) { _, a -> 200 to dari(a) }; assertFalse(g.ada("kuno")); assertNull(g.buka("kuno")); var maju = 0.0
        assertTrue(g.unduh("kuno") { maju = it }); assertTrue(g.ada("kuno")); assertEquals(1.0, maju, 0.0); assertEquals(1.0, g.maju("kuno"), 0.0)
        val b = g.buka("kuno")!!; assertEquals(isi.size, b.remaining()); assertEquals(isi[12345], b.get(12345)); assertEquals(1, f.listFiles()!!.size)
        g.hapus("kuno"); assertFalse(g.ada("kuno")); assertEquals(0, f.listFiles()!!.size)
    }

    /** Internet putus di tengah jalan: percobaan berikutnya hanya meminta sisanya. */
    @Test fun lanjut() {
        val f = folder(); val minta = ArrayList<String>(); var mati = false
        val g = gudang(f, minta) { _, a -> if (mati) throw IOException("putus"); mati = true; 200 to dari(a, 100_000) }
        try { g.unduh("kuno"); fail() } catch (e: Gagal) { assertTrue(e.pesan, "tidak hilang" in e.pesan) }
        assertEquals(1.0 / 3, g.maju("kuno"), 1e-9); assertFalse(g.ada("kuno")); minta.clear()
        assertTrue(gudang(f, minta) { _, a -> 206 to dari(a) }.unduh("kuno")); assertEquals(listOf("satu.contoh 100000"), minta)
    }

    /** Server yang tidak mendukung lanjutan mengirim dari awal: hasilnya tetap harus utuh. */
    @Test fun lanjutDariAwal() {
        val f = folder(); try { gudang(f) { _, a -> if (a > 0) throw IOException("putus"); 200 to dari(0, 70_000) }.unduh("kuno"); fail() } catch (_: Gagal) { }
        val g = gudang(f) { _, _ -> 200 to isi }; assertTrue(g.unduh("kuno")); assertTrue(g.ada("kuno"))
    }

    /** Alamat pertama hilang atau isinya diganti orang: pindah ke alamat kedua, dan isi yang salah tidak pernah dipakai. */
    @Test fun cadangan() {
        val minta = ArrayList<String>(); assertTrue(gudang(folder(), minta) { s, a -> if (s == "satu.contoh") 404 to ByteArray(0) else 200 to dari(a) }.unduh("kuno")); assertEquals("dua.contoh 0", minta.last())
        val palsu = isi.copyOf().also { it[5] = 99 }; assertTrue(gudang(folder()) { s, a -> 200 to if (s == "satu.contoh") palsu else dari(a) }.unduh("kuno"))
        val f = folder(); val g = gudang(f) { _, _ -> 200 to palsu }; try { g.unduh("kuno"); fail() } catch (e: Gagal) { assertTrue(e.pesan, "tidak utuh" in e.pesan) }; assertFalse(g.ada("kuno")); assertEquals(0, f.listFiles()!!.size)
        val h = gudang(folder()) { _, _ -> 200 to isi + isi }; try { h.unduh("kuno"); fail() } catch (_: Gagal) { }; assertFalse(h.ada("kuno"))
    }

    @Test fun dibatalkan() { val f = folder(); var n = 0; val g = gudang(f) { _, a -> 200 to dari(a) }; assertFalse(g.unduh("kuno", { n++ > 2 })); assertFalse(g.ada("kuno")); assertTrue(g.maju("kuno") < 1) }

    @Test fun keahlian() {
        val f = folder(); val g = gudang(f) { _, a -> 200 to dari(a) }; val s = Simpanan(folder()); val k = Keahlian(s, g); assertFalse(k.pilihan().kuno)
        k.pakai("kuno", true); assertFalse("belum terunduh", k.pilihan().kuno); g.unduh("kuno"); assertTrue(k.pilihan().kuno); assertTrue(Keahlian(s, g).pilihan().kuno)
        k.pakai("phigan", false); k.pakai("tidak-ada", true); k.pakai("kuno", false); assertFalse(k.pilihan().kuno); assertNull(s.setelan()["keahlian"])
        // Setelan dari versi lama: naskah kuno hanya ikut kalau memang dipakai, yaitu di mode Kustom.
        for ((mode, harap) in listOf("kustom" to true, null to false)) { s.setel("pembaca", mode); s.setel("keahlian", "teliti,kedua,balon,kuno"); assertEquals(harap, Keahlian(s, g).pilihan().kuno); assertNull(s.setelan()["pembaca"]) }
    }

    /** Model dari versi lama yang tidak dikenal lagi dihapus; unduhan yang sedang berjalan tidak. */
    @Test fun modelLama() {
        val f = folder().apply { mkdirs() }; val lama = File(f, "balon-presisi-89cd5b46c519.onnx").apply { writeText("x") }; try { gudang(f) { _, a -> if (a > 0) throw IOException("putus"); 200 to dari(0, 70_000) }.unduh("kuno"); fail() } catch (_: Gagal) { }
        assertFalse(lama.exists()); val g = gudang(f) { _, a -> 206 to dari(a) }; assertTrue(g.maju("kuno") > 0); assertTrue(g.unduh("kuno"))
    }

    /** Menghubungi server sungguhan dan mengunduh sekitar 42 MB, jadi hanya jalan kalau diminta: PHILOOK_UNDUH=1. */
    @Test fun sungguhan() {
        assumeTrue(System.getenv("PHILOOK_UNDUH") == "1")
        for (b in Gudang.DAFTAR) for (u in b.alamat) { val g = Gudang(folder(), listOf(Gudang.Barang(b.id, b.ukuran, b.sidik, listOf(u)))); val t = System.nanoTime(); val h = runCatching { g.unduh(b.id) }; println("${b.id} $h ${(System.nanoTime() - t) / 1000000} ms ${u.take(60)}"); g.hapus(b.id) }
    }
}
