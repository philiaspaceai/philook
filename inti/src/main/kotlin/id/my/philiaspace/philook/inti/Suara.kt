package id.my.philiaspace.philook.inti

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString
import org.jsoup.Jsoup

/**
 * Suara pengucapan, dicoba berurutan: JapanesePod101, LanguagePod101, Jisho, lalu suara buatan Edge.
 * Cara menghubungi tiap sumber diambil dari Hoshi Reader Android (GPLv3): features/audio dan features/tts.
 * Rekaman yang sudah pernah diambil disimpan, jadi kali berikutnya tidak butuh internet.
 * Versi Google Play tidak memakai Edge ([edge] = false), karena jalurnya tidak resmi; di sana langsung suara bawaan HP.
 */
class Suara(private val folder: File, private val klien: OkHttpClient = OkHttpClient.Builder().connectTimeout(4, TimeUnit.SECONDS).readTimeout(6, TimeUnit.SECONDS).callTimeout(8, TimeUnit.SECONDS).build(), edge: Boolean = true) {
    class Hasil(val berkas: File, val sumber: String)

    private val dipakai = if (edge) SUMBER else SUMBER - "Edge"
    private val soket by lazy { klien.newBuilder().callTimeout(0, TimeUnit.SECONDS).build() }

    fun ambil(kata: String, baca: String): Hasil? {
        folder.mkdirs(); val kunci = sha256("$kata\t$baca".toByteArray()).take(24)
        for ((n, s) in dipakai.withIndex()) File(folder, "$kunci-$n.mp3").let { if (it.length() > 200) { it.setLastModified(System.currentTimeMillis()); return Hasil(it, s) } }
        for (n in dipakai.indices) {
            val b = try { dari(n, kata, baca) } catch (e: Exception) { if (n == 0 && e is java.net.UnknownHostException) return null; null } ?: continue
            if (!mp3(b)) continue
            val f = File(folder, "$kunci-$n.mp3"); val t = File(folder, "$kunci.sementara"); t.writeBytes(b); if (!t.renameTo(f)) continue
            rapikan(); return Hasil(f, SUMBER[n])
        }
        return null
    }

    /** Satu sumber saja, menurut urutan [SUMBER]. */
    internal fun dari(n: Int, kata: String, baca: String): ByteArray? = when (n) { 0 -> jpod(kata, baca); 1 -> lpod(kata, baca); 2 -> jisho(kata, baca); else -> edge(baca) }

    /** Simpan paling banyak 60 MB; yang paling lama tidak diputar dibuang dulu. */
    private fun rapikan() {
        val f = folder.listFiles { x -> x.name.endsWith(".mp3") } ?: return; var total = f.sumOf { it.length() }
        for (x in f.sortedBy { it.lastModified() }) { if (total < 60_000_000) break; total -= x.length(); x.delete() }
    }

    private fun minta(url: String, form: Map<String, String>? = null): Response {
        val r = Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Mobile Safari/537.36")
        if (form != null) r.post(FormBody.Builder().apply { form.forEach { (k, v) -> add(k, v) } }.build())
        return klien.newCall(r.build()).execute()
    }
    private fun unduh(url: String): ByteArray? = minta(url).use { if (it.isSuccessful) it.body.bytes().takeIf { b -> b.size < 4_000_000 } else null }
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
    private fun mutlak(dasar: String, nilai: String): String? = runCatching { URI(dasar).resolve(nilai.trim()).takeIf { it.scheme == "http" || it.scheme == "https" }?.toASCIIString()?.replaceFirst("http://", "https://") }.getOrNull()

    private fun jpod(kata: String, baca: String): ByteArray? {
        val kanaSaja = kata == baca && kata.all { it.code in 0x3040..0x30ff }
        val q = listOfNotNull(if (kanaSaja) null else "kanji=${enc(kata)}", "kana=${enc(baca)}").joinToString("&")
        val b = unduh("https://assets.languagepod101.com/dictionary/japanese/audiomp3.php?$q") ?: return null
        // Kalau rekamannya tidak ada, server ini tetap mengirim MP3 pengganti yang isinya selalu sama.
        return b.takeIf { mp3(it) && sha256(it) != "ae6398b5a27bc8c0a771df6c907ade794be15518174773c58c7c7ddd17098906" }
    }

    private fun lpod(kata: String, baca: String): ByteArray? {
        val dasar = "https://www.japanesepod101.com/learningcenter/reference/dictionary_post"
        val isi = minta(dasar, mapOf("post" to "dictionary_reference", "match_type" to "exact", "search_query" to kata, "vulgar" to "true")).use { if (it.isSuccessful) it.body.string() else return null }
        for (r in Jsoup.parse(isi, dasar).getElementsByClass("dc-result-row")) {
            val b = r.getElementsByClass("dc-vocab_kana").firstOrNull()?.wholeText()
            if (b.isNullOrEmpty() || (baca != kata && baca != b)) continue
            val u = r.selectFirst("audio source")?.attr("src")?.let { mutlak(dasar, it) } ?: continue
            unduh(u)?.takeIf { mp3(it) }?.let { return it }
        }
        return null
    }

    private fun jisho(kata: String, baca: String): ByteArray? {
        val dasar = "https://jisho.org/search/${enc(kata)}"; val isi = minta(dasar).use { if (it.isSuccessful) it.body.string() else return null }
        val u = Jsoup.parse(isi, dasar).getElementById("audio_$kata:$baca")?.getElementsByTag("source")?.firstOrNull()?.attr("src")?.let { mutlak(dasar, it) } ?: return null
        return unduh(u)
    }

    private fun edge(teks: String): ByteArray? {
        val id = { UUID.randomUUID().toString().replace("-", "") }
        val url = "https://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1?TrustedClientToken=$TOKEN" +
            "&Sec-MS-GEC=${EdgeTtsToken.generate(System.currentTimeMillis() / 1000, TOKEN)}&Sec-MS-GEC-Version=2-143.0.3650.75&ConnectionId=${id()}"
        val r = Request.Builder().url(url).header("Origin", "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36 Edg/143.0.0.0")
            .header("Cookie", "muid=${id().uppercase()};").build()
        val o = ByteArrayOutputStream(); val beres = CountDownLatch(1); var sah = false
        val s = soket.newWebSocket(r, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                val w = DateTimeFormatter.ofPattern("EEE MMM dd yyyy HH:mm:ss 'GMT+0000 (Coordinated Universal Time)'", Locale.US).withZone(ZoneOffset.UTC).format(Instant.now())
                webSocket.send("X-Timestamp:$w\r\nContent-Type:application/json; charset=utf-8\r\nPath:speech.config\r\n\r\n{\"context\":{\"synthesis\":{\"audio\":{\"metadataoptions\":{\"sentenceBoundaryEnabled\":\"false\",\"wordBoundaryEnabled\":\"false\"},\"outputFormat\":\"audio-24khz-48kbitrate-mono-mp3\"}}}}\r\n")
                val x = teks.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                webSocket.send("X-RequestId:${id()}\r\nContent-Type:application/ssml+xml\r\nX-Timestamp:${w}Z\r\nPath:ssml\r\n\r\n<speak version=\"1.0\" xmlns=\"http://www.w3.org/2001/10/synthesis\" xml:lang=\"ja-JP\"><voice name=\"ja-JP-NanamiNeural\"><prosody rate=\"-10%\" pitch=\"+0Hz\" volume=\"+0%\">$x</prosody></voice></speak>")
            }
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                val b = bytes.toByteArray(); if (b.size < 2) return; val n = (b[0].toInt() and 255) * 256 + (b[1].toInt() and 255)
                if (n + 2 <= b.size && String(b, 2, n, Charsets.UTF_8).lineSequence().any { it.trim() == "Path:audio" }) synchronized(o) { o.write(b, 2 + n, b.size - 2 - n) }
            }
            override fun onMessage(webSocket: WebSocket, text: String) { if (text.substringBefore("\r\n\r\n").lineSequence().any { it.trim() == "Path:turn.end" }) { sah = true; beres.countDown() } }
            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) { beres.countDown() }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { beres.countDown() }
        })
        try { beres.await(9, TimeUnit.SECONDS) } finally { s.cancel() }
        return synchronized(o) { o.toByteArray() }.takeIf { sah && it.isNotEmpty() }
    }

    companion object {
        val SUMBER = listOf("JapanesePod101", "LanguagePod101", "Jisho", "Edge")
        private const val TOKEN = "6A5AA1D4EAFF4E9FB37E23D68491D6F4"
        fun mp3(b: ByteArray) = b.size > 200 && ((b[0] == 0x49.toByte() && b[1] == 0x44.toByte() && b[2] == 0x33.toByte()) || (b[0] == 0xff.toByte() && (b[1].toInt() and 0xe0) == 0xe0))
        fun sha256(b: ByteArray) = MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    }
}
