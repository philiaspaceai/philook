package id.my.philiaspace.philook.inti

import org.junit.Assert.*
import org.junit.Test

class HarianTest {
    @Test fun semuaAdaDiKamus() {
        val salah = Harian.semua.filter { it.bagian.joinToString("") { b -> b.first } != it.kata || Bahan.kamus.tepat(it.kata, it.baca) == null }
            .map { "${it.kata}|${it.baca} bagian=${it.bagian.joinToString("") { b -> b.first } == it.kata} ada=${Bahan.kamus.tulisan(it.kata).map { h -> h.baca }}" }
        println(salah.joinToString("\n")); assertTrue(salah.isEmpty())
    }
    @Test fun bergantiTiapHari() {
        val n = Harian.semua.size; val hari = 20446L; assertEquals(n / 5 * 5, (0 until n / 5).flatMap { Harian.untuk(hari - hari % n + it) }.map { it.kata }.toSet().size)
        assertNotEquals(Harian.untuk(1).map { it.kata }, Harian.untuk(2).map { it.kata }); assertEquals(5, Harian.untuk(hari).map { it.kata }.toSet().size)
    }
}
