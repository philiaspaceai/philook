package id.my.philiaspace.philook.meja

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import id.my.philiaspace.philook.inti.*
import java.io.File
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors

/**
 * Server uji: menyajikan folder tampilan/web dan menjawab /api seperti aplikasi aslinya.
 * Pakai: Meja [port] [folder data]. Kamera ditiru dengan foto dari -Dphilook.foto=<berkas jpg>.
 * Pembaruan ditiru dengan -Dphilook.pembaruan=<alamat folder berisi kamus-<FORMAT>.txt dan versi.txt> dan -Dphilook.versi=<versi aplikasi>.
 */
fun main(a: Array<String>) {
    siapkanMesin(); val port = a.getOrNull(0)?.toInt() ?: 8123; val data = File(a.getOrNull(1) ?: Files.createTempDirectory("philook").toString())
    val web = File(System.getProperty("philook.web") ?: "tampilan/web"); val pendengar = CopyOnWriteArrayList<HttpExchange>()
    val inti = Inti(BerkasFolder(File(System.getProperty("philook.bahan") ?: "bahan/aset")), File(data, "data"), File(data, "cache"), versi = System.getProperty("philook.versi"), sdk = 36) { nama, isi ->
        for (p in pendengar) try { synchronized(p) { p.responseBody.write("data: {\"nama\":\"$nama\",\"isi\":$isi}\n\n".toByteArray()); p.responseBody.flush() } } catch (e: Exception) { pendengar.remove(p) }
    }
    System.getProperty("philook.pembaruan")?.let { inti.pembaruan.alamatKamus = "$it/kamus-${Pembaruan.FORMAT}.txt"; inti.pembaruan.alamatVersi = "$it/versi.txt" }
    val mime = mapOf("html" to "text/html; charset=utf-8", "css" to "text/css; charset=utf-8", "js" to "text/javascript; charset=utf-8", "webp" to "image/webp", "jpg" to "image/jpeg", "png" to "image/png", "svg" to "image/svg+xml", "woff2" to "font/woff2", "mp3" to "audio/mpeg")
    // Tiruan bagian yang di HP dikerjakan Android: kamera, galeri, izin. Fotonya dipilih dengan /api/hp/pasang-foto?foto=<berkas jpg>.
    var berkasFoto = System.getProperty("philook.foto"); var izin = false
    fun kirim(f: File): String { val id = inti.nomorFoto(); f.copyTo(File(inti.folderFoto, "$id.jpg"), true); Thread { inti.fotoBaru(id, bacaGambar(f)) }.start(); return "true" }
    fun tiruan(p: String, q: Map<String, String>): String? = when (p) {
        "pasang-foto" -> { berkasFoto = q["foto"]; "true" }
        "izin" -> { izin = q["ok"] == "1"; "true" }
        "kamera" -> { if (q["minta"] == "1") izin = true; json(mapOf("izin" to izin, "senter" to true)) }
        "jepret", "galeri" -> berkasFoto?.let { kirim(File(it)) } ?: "false"
        "contoh" -> kirim(File(web, "../contoh/warung.jpg"))
        "versi" -> json(mapOf("versi" to (System.getProperty("philook.versi") ?: "meja")))
        "pasang" -> { println("Pasang ${inti.pembaruan.apkSiap()}"); "true" }
        else -> null
    }
    fun HttpExchange.balas(b: ByteArray, jenis: String, kode: Int = 200) { responseHeaders["Content-Type"] = jenis; responseHeaders["Cache-Control"] = "no-store"; sendResponseHeaders(kode, if (b.isEmpty()) -1 else b.size.toLong()); responseBody.use { it.write(b) } }
    val s = HttpServer.create(InetSocketAddress("127.0.0.1", port), 0); s.executor = Executors.newCachedThreadPool()
    s.createContext("/") { x ->
        try {
            val p = x.requestURI.path; val q = (x.requestURI.rawQuery ?: "").split('&').filter { '=' in it }.associate { URLDecoder.decode(it.substringBefore('='), "UTF-8") to URLDecoder.decode(it.substringAfter('='), "UTF-8") }
            when {
                p == "/api/peristiwa" -> { x.responseHeaders["Content-Type"] = "text/event-stream"; x.sendResponseHeaders(200, 0); x.responseBody.write(": halo\n\n".toByteArray()); x.responseBody.flush(); pendengar.add(x) }
                p.startsWith("/api/hp/") -> x.balas((tiruan(p.removePrefix("/api/hp/"), q) ?: "null").toByteArray(), "application/json")
                p.startsWith("/api/") -> inti.jawab(p.removePrefix("/api/"), q)?.let { x.balas(it.toByteArray(), "application/json") } ?: x.balas("null".toByteArray(), "application/json")
                p.startsWith("/foto/") || p.startsWith("/suara/") -> inti.hasil(p)?.let { x.balas(it.readBytes(), mime.getValue(it.extension)) } ?: x.balas(ByteArray(0), "text/plain", 404)
                p.startsWith("/gambar/") -> (inti.pembaruan.gambar(p.removePrefix("/gambar/")) ?: File(System.getProperty("philook.bahan") ?: "bahan/aset", p.trimStart('/'))).takeIf { it.isFile }?.let { x.balas(it.readBytes(), "image/avif") } ?: x.balas(ByteArray(0), "text/plain", 404)
                else -> File(web, if (p == "/") "index.html" else p.trimStart('/')).takeIf { it.isFile && it.canonicalPath.startsWith(web.canonicalPath) }?.let { x.balas(it.readBytes(), mime[it.extension] ?: "application/octet-stream") } ?: x.balas(ByteArray(0), "text/plain", 404)
            }
        } catch (e: Throwable) { e.printStackTrace(); runCatching { x.balas("null".toByteArray(), "application/json", 500) } }
    }
    s.start(); println("PhiLook di http://127.0.0.1:$port")
}
