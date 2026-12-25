package id.my.philiaspace.philook.inti

import org.junit.Assert.assertEquals
import org.junit.Test

class BilanganTest {
    @Test fun angkaDenganSatuan() {
        for ((t, h) in listOf("四八〇円" to "480 yen", "1,280円" to "1.280 yen", "千五百円" to "1.500 yen", "二万三千円" to "23.000 yen", "3階" to "lantai 3", "２０２４年" to "tahun 2024", "十二月" to "bulan 12", "10時30分" to "jam 10|30 menit", "一人" to "", "三日" to "", "五円" to "5 yen", "2時間" to ""))
            assertEquals(t, h, Bilangan.cari(t).joinToString("|") { it.label })
    }
}
