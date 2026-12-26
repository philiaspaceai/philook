package id.my.philiaspace.philook.inti

import org.junit.Assert.*
import org.junit.Test

class HormatTest {
    private fun pecah(t: String) = Pemecah(Bahan.kamus).pecah(t).filter { it.temuan != null }
    /** Kata kamus untuk potongan yang diawali お. */
    private fun kata(t: String) = pecah(t).first { it.teks.startsWith("お") }.let { it.teks + "=" + it.temuan!!.h.kata }

    @Test fun kataKerja() {
        for ((t, harap) in listOf(
            "シートベルトをおしめ下さい" to "おしめ=締める", "シートベルトをおしめください" to "おしめ=締める", "ドアをおしめください" to "おしめ=閉める", "ベルトをおしめになる" to "おしめ=締める",
            "ボタンをおおしください" to "おおし=押す", "カードをおもちください" to "おもち=持つ", "おもちください" to "おもち=持つ", "白線の内側までお下がりください" to "お下がり=下がる", "後ろにおさがりください" to "おさがり=下がる",
            "お使いください" to "お使い=使う", "席におすわりください" to "おすわり=座る", "荷物をおあずけください" to "おあずけ=預ける", "料理をおつくりします" to "おつくり=作る", "おおりの方" to "おおり=降りる", "カバーをおかけください" to "おかけ=掛ける",
        )) assertEquals(t, harap, kata(t))
        val x = pecah("シートベルトをおしめ下さい"); assertEquals(listOf("シートベルト", "を", "おしめ", "下さい"), x.map { it.teks }); assertEquals("hormat", x[2].temuan!!.langkah[0])
        val y = Pemecah(Bahan.kamus).pecah("カバーをおかけください。"); assertEquals("カバーをおかけください。", y.joinToString("") { it.teks }); assertTrue(y.zipWithNext().all { (a, b) -> a.akhir == b.mulai })
    }

    /** Kata benda, ungkapan, dan kata yang memang berawalan お tidak ikut berubah. */
    @Test fun tetap() {
        for ((t, harap) in listOf("赤ちゃんのおしめを替える" to "おしめ=おしめ", "おもちを食べる" to "おもち=お餅", "おつりください" to "おつり=お釣り", "おにぎりください" to "おにぎり=おにぎり", "おかけください" to "おかけください=お掛け下さい", "お待ちください" to "お待ち=待つ", "お連れの方" to "お連れ=連れ")) assertEquals(t, harap, kata(t))
        for (t in listOf("おわりになる", "お側において下さい", "おとなになる")) assertTrue(t, pecah(t).none { it.temuan!!.h.kata in listOf("割る", "凍てる", "隣る") }); assertTrue(pecah("この本をおすすめします").none { it.temuan!!.h.kata == "進める" })
    }
}
