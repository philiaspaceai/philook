package id.my.philiaspace.philook.inti

/**
 * Pilihan pembaca foto. Otomatis: semua keahlian bawaan dipakai dan sistem yang memutuskan kapan memanggilnya.
 * Kustom: pengguna memilih sendiri keahliannya, termasuk yang modelnya diunduh terpisah.
 */
class Keahlian(private val simpanan: Simpanan, private val gudang: Gudang) {
    /** [ukuran] dalam bita, untuk yang sudah ada di dalam aplikasi. Yang diunduh ukurannya dari [Gudang]. */
    private class Jenis(val id: String, val ukuran: Long, val wajib: Boolean = false)

    val otomatis get() = simpanan.setelan()["pembaca"] != "kustom"
    fun mode(v: String) = simpanan.setel("pembaca", if (v == "kustom") "kustom" else null)
    private fun dipilih(): Set<String> = (simpanan.setelan()["keahlian"] ?: BAWAAN).split(',').filter { it.isNotEmpty() }.toSet()
    fun pakai(id: String, ya: Boolean) { if (JENIS.none { it.id == id && !it.wajib }) return; val l = dipilih().toMutableSet(); if (ya) l.add(id) else l.remove(id); simpanan.setel("keahlian", JENIS.map { it.id }.filter { it in l }.joinToString(",")) }

    /** Yang benar-benar dipakai sekarang. Model yang belum terunduh dianggap tidak dipilih. */
    fun pilihan(): Pilihan {
        if (otomatis) return Pilihan()
        val l = dipilih().filter { !gudang.kenal(it) || gudang.ada(it) }.toSet()
        return Pilihan("teliti" in l, "kedua" in l, if ("balon-presisi" in l) "balon-presisi" else if ("balon" in l) "balon" else null, "kuno" in l)
    }

    fun daftar(): Map<String, Any?> { val l = dipilih(); return mapOf("mode" to if (otomatis) "otomatis" else "kustom", "daftar" to JENIS.map {
        val unduh = gudang.kenal(it.id); mapOf("id" to it.id, "ukuran" to if (unduh) gudang.ukuran(it.id) else it.ukuran, "wajib" to it.wajib.takeIf { x -> x }, "unduhan" to unduh.takeIf { x -> x }, "ada" to (!unduh || gudang.ada(it.id)), "maju" to if (unduh) gudang.maju(it.id) else null, "pakai" to (it.wajib || it.id in l && (!unduh || gudang.ada(it.id))))
    }) }

    private companion object {
        const val BAWAAN = "teliti,kedua,balon"
        val JENIS = listOf(Jenis("cetak", 31_039_890, true), Jenis("teliti", 76_554_979), Jenis("kedua", 23_151_660), Jenis("balon", 12_950_817), Jenis("balon-presisi", 0), Jenis("kuno", 0))
    }
}
