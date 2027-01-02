package id.my.philiaspace.philook.inti

/** Pembaca foto yang dipakai. Phigan selalu aktif; pembaca tambahan modelnya diunduh terpisah dan dinyalakan sendiri oleh pengguna. */
class Keahlian(private val simpanan: Simpanan, private val gudang: Gudang) {
    private val tambahan = listOf("kuno")
    init {
        // Sampai 1.10.0 pembaca tambahan hanya dipakai di mode Kustom, dan daftarnya memuat pembaca yang sekarang sudah digantikan Phigan.
        val s = simpanan.setelan(); val lama = s["keahlian"].orEmpty().split(',')
        if (s["pembaca"] == "kustom") { simpanan.setel("keahlian", "kuno".takeIf { it in lama }); simpanan.setel("pembaca", null) } else if (lama.any { it in listOf("teliti", "kedua", "balon", "balon-presisi") }) simpanan.setel("keahlian", null)
    }
    private fun dipilih(): Set<String> = simpanan.setelan()["keahlian"].orEmpty().split(',').filter { it in tambahan }.toSet()
    fun pakai(id: String, ya: Boolean) { if (id !in tambahan) return; val l = if (ya) dipilih() + id else dipilih() - id; simpanan.setel("keahlian", l.joinToString(",").ifEmpty { null }) }

    /** Yang benar-benar dipakai sekarang. Model yang belum terunduh dianggap tidak dipilih. */
    fun pilihan() = Pilihan(kuno = "kuno" in dipilih() && gudang.ada("kuno"))

    fun daftar(): Map<String, Any?> { val l = dipilih(); return mapOf("daftar" to listOf(mapOf("id" to "phigan", "ukuran" to UKURAN, "ada" to true, "pakai" to true)) + tambahan.map {
        mapOf("id" to it, "ukuran" to gudang.ukuran(it), "unduhan" to true, "ada" to gudang.ada(it), "maju" to gudang.maju(it), "pakai" to (it in l && gudang.ada(it)))
    }) }

    private companion object {
        /** Ukuran kedua pencari dan Phigan di dalam aplikasi, dalam bita. */
        const val UKURAN = 51_410_000L
    }
}
