package id.my.philiaspace.philook

import java.io.File
import java.io.RandomAccessFile
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest

/** Server HTTP kecil di dalam HP, pengganti rilis GitHub. Mendukung lanjutan unduhan (Range). */
class ServerUji : AutoCloseable {
    private val s = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1")); private val berkas = HashMap<String, File>(); private val teks = HashMap<String, String>()
    val rumah = "http://127.0.0.1:${s.localPort}/"; val minta: MutableList<String> = java.util.Collections.synchronizedList(ArrayList())
    init { Thread { while (!s.isClosed) runCatching { s.accept() }.getOrNull()?.let { c -> Thread { runCatching { c.use { layani(it) } } }.start() } }.start() }

    /** Catatan [nama] berisi [isi] ditambah ukuran, sidik jari, dan alamat [f]. */
    fun sajikan(nama: String, isi: String, alamat: String, f: File) {
        val m = MessageDigest.getInstance("SHA-256"); f.inputStream().use { i -> val b = ByteArray(1 shl 20); while (true) { val n = i.read(b); if (n < 0) break; m.update(b, 0, n) } }
        berkas[alamat] = f; teks[nama] = isi + "ukuran=${f.length()}\nbentang=1\nsidik=${m.digest().joinToString("") { "%02x".format(it) }}\nalamat=$rumah$alamat\n"
    }

    private fun layani(c: Socket) {
        val baris = c.getInputStream().bufferedReader().run { generateSequence { readLine()?.takeIf { it.isNotEmpty() } }.toList() }; val nama = baris[0].split(' ')[1].trimStart('/'); minta += nama; val o = c.getOutputStream()
        val awal = baris.firstOrNull { it.startsWith("Range:", true) }?.substringAfter("bytes=")?.substringBefore('-')?.toLong() ?: 0
        teks[nama]?.toByteArray()?.let { b -> o.write("HTTP/1.1 200 OK\r\nContent-Length: ${b.size}\r\nConnection: close\r\n\r\n".toByteArray()); o.write(b); return }
        val f = berkas[nama] ?: return o.write("HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n".toByteArray())
        o.write("HTTP/1.1 ${if (awal > 0) "206 Partial Content" else "200 OK"}\r\nContent-Length: ${f.length() - awal}\r\nConnection: close\r\n\r\n".toByteArray())
        RandomAccessFile(f, "r").use { r -> r.seek(awal); val b = ByteArray(1 shl 18); while (true) { val n = r.read(b); if (n < 0) break; o.write(b, 0, n) } }
    }
    override fun close() = s.close()
}
