package id.my.philiaspace.philook.inti

import java.io.File
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Menghubungi server sungguhan, jadi hanya jalan kalau diminta: PHILOOK_SUARA=1. */
class SuaraTest {
    @Test fun sumber() {
        assumeTrue(System.getenv("PHILOOK_SUARA") == "1")
        val f = File.createTempFile("suara", "").also { it.delete() }; val s = Suara(f)
        for ((k, b) in listOf("猫" to "ねこ", "食べる" to "たべる", "積ん読" to "つんどく", "開けっぱなし" to "あけっぱなし")) { val t = System.nanoTime(); val h = s.ambil(k, b); println("$k ${h?.sumber} ${h?.berkas?.length()} ${(System.nanoTime() - t) / 1000000} ms") }
    }

    /** Tiap sumber dicoba sendiri-sendiri, supaya cadangannya ketahuan kalau berhenti bekerja. */
    @Test fun cadangan() {
        assumeTrue(System.getenv("PHILOOK_SUARA") == "1")
        val f = File.createTempFile("suara", "").also { it.delete() }; val s = Suara(f)
        for (n in Suara.SUMBER.indices) for ((k, b) in listOf("猫" to "ねこ", "食べる" to "たべる")) {
            val t = System.nanoTime(); val h = runCatching { s.dari(n, k, b) }
            println("${Suara.SUMBER[n]} $k ${h.getOrNull()?.let { "${it.size} bita, mp3=${Suara.mp3(it)}" } ?: h.exceptionOrNull() ?: "tidak ada"} ${(System.nanoTime() - t) / 1000000} ms")
        }
    }

    /** Versi Google Play tidak boleh menghubungi Edge sama sekali. Semua server dipalsukan, jadi tidak butuh internet. */
    @Test fun tanpaEdge() {
        fun dihubungi(edge: Boolean): Set<String> {
            val tujuan = java.util.Collections.synchronizedSet(LinkedHashSet<String>())
            val klien = okhttp3.OkHttpClient.Builder().addInterceptor { c -> tujuan += c.request().url.host; okhttp3.Response.Builder().request(c.request()).protocol(okhttp3.Protocol.HTTP_1_1).code(404).message("kosong").body("".toResponseBody()).build() }.build()
            val f = File.createTempFile("suara", "").also { it.delete() }; assertNull(Suara(f, klien, edge).ambil("猫", "ねこ")); return tujuan
        }
        assertEquals(setOf("assets.languagepod101.com", "www.japanesepod101.com", "jisho.org"), dihubungi(false))
        assertTrue("speech.platform.bing.com" in dihubungi(true))
    }
}
