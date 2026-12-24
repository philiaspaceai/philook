package id.kamusjepang.philook.inti

import java.io.File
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
}
