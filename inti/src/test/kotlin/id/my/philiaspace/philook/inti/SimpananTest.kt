package id.my.philiaspace.philook.inti

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class SimpananTest {
    @Test fun bertahanSetelahDibukaLagi() {
        val f = File.createTempFile("simpanan", "").also { it.delete() }
        Simpanan(f).run { setel("huruf", "mincho"); tambah("猫", "ねこ"); tambah("花火", "はなび"); tambah("猫", "ねこ"); lepas("花火", "はなび") }
        Simpanan(f).run { assertEquals("mincho", setelan()["huruf"]); assertEquals(listOf("猫"), koleksi().map { it.kata }) }
        // Aplikasi mati tepat setelah berkas lama digeser: salinannya tetap terbaca.
        File(f, "koleksi.tsv").renameTo(File(f, "koleksi.tsv.lama")); assertEquals(listOf("猫"), Simpanan(f).koleksi().map { it.kata })
    }
}
