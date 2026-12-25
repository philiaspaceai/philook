package id.my.philiaspace.philook.inti

import java.io.File

/** Setelan, riwayat, dan Koleksi. Disimpan sebagai teks sederhana: satu baris satu data, kolom dipisah tab. */
class Simpanan(private val folder: File) {
    class Simpan(val kata: String, val baca: String, val waktu: Long)
    private val setelan = LinkedHashMap<String, String>()
    private val koleksi = ArrayList<Simpan>()

    init {
        folder.mkdirs()
        baca("setelan.tsv").forEach { val f = it.split('\t', limit = 2); if (f.size == 2) setelan[f[0]] = f[1] }
        baca("koleksi.tsv").forEach { val f = it.split('\t'); if (f.size >= 3) koleksi.add(Simpan(f[0], f[1], f[2].toLongOrNull() ?: 0)) }
    }
    // Kalau aplikasinya mati saat menulis, salinan sebelumnya masih ada.
    private fun baca(nama: String): List<String> { val f = File(folder, nama); val c = File(folder, "$nama.lama"); return (if (f.exists()) f else c).takeIf { it.exists() }?.readLines()?.filter { it.isNotEmpty() } ?: emptyList() }
    private fun tulis(nama: String, isi: List<String>) {
        val f = File(folder, nama); val t = File(folder, "$nama.baru"); val c = File(folder, "$nama.lama")
        java.io.FileOutputStream(t).use { it.write(isi.joinToString("\n", postfix = "\n").toByteArray()); it.fd.sync() }
        if (f.exists()) { c.delete(); f.renameTo(c) }; t.renameTo(f)
    }
    private fun bersih(s: String) = s.replace(Regex("[\\t\\r\\n]"), " ")

    @Synchronized fun setelan(): Map<String, String> = LinkedHashMap(setelan)
    @Synchronized fun setel(k: String, v: String?) { if (v == null) setelan.remove(k) else setelan[bersih(k)] = bersih(v); tulis("setelan.tsv", setelan.map { "${it.key}\t${it.value}" }) }
    @Synchronized fun koleksi(): List<Simpan> = ArrayList(koleksi)
    @Synchronized fun tambah(kata: String, baca: String) { if (koleksi.none { it.kata == kata && it.baca == baca }) { koleksi.add(Simpan(bersih(kata), bersih(baca), System.currentTimeMillis())); simpanKoleksi() } }
    @Synchronized fun lepas(kata: String, baca: String) { if (koleksi.removeAll { it.kata == kata && it.baca == baca }) simpanKoleksi() }
    private fun simpanKoleksi() = tulis("koleksi.tsv", koleksi.map { "${it.kata}\t${it.baca}\t${it.waktu}" })
}
