package id.my.philiaspace.philook

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Suara buatan HP: pilihan terakhir kalau tidak ada internet. */
class Ucap(private val c: Context) {
    private var mesin: TextToSpeech? = null
    private var bisa = false

    @Synchronized fun ucap(teks: String): Boolean {
        if (mesin == null) {
            val siap = CountDownLatch(1); var hidup = false; mesin = TextToSpeech(c) { hidup = it == TextToSpeech.SUCCESS; siap.countDown() }
            siap.await(3, TimeUnit.SECONDS); bisa = hidup && (mesin?.setLanguage(Locale.JAPAN) ?: -2) >= TextToSpeech.LANG_AVAILABLE; mesin?.setSpeechRate(.85f)
            if (!bisa) { tutup(); return false }
        }
        return mesin?.speak(teks, TextToSpeech.QUEUE_FLUSH, null, "kata") == TextToSpeech.SUCCESS
    }
    fun tutup() { mesin?.shutdown(); mesin = null }
}
