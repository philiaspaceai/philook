package id.kamusjepang.philook

import android.app.Application
import android.content.Context
import id.kamusjepang.philook.inti.Berkas
import id.kamusjepang.philook.inti.Hoshi
import id.kamusjepang.philook.inti.Inti
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/** Kamus dan model dibaca langsung dari dalam APK, jadi tidak ada penyalinan saat pertama dibuka. */
class BerkasApk(private val c: Context) : Berkas {
    override fun buka(nama: String): ByteBuffer = c.assets.openFd(nama).use { a ->
        FileInputStream(a.fileDescriptor).channel.map(FileChannel.MapMode.READ_ONLY, a.startOffset, a.length).order(ByteOrder.LITTLE_ENDIAN)
    }

    override fun folderMesin(): String {
        val f = File(c.filesDir, "mesin").apply { mkdirs() }
        File(f, ".hoshidicts_1").apply { if (!exists()) createNewFile() }
        File(f, "index.json").writeBytes(c.assets.open("kamus/mesin.json").use { it.readBytes() })
        for (n in listOf("blobs.bin", "hash.table", "bloom.filter")) c.assets.openFd("kamus/$n").use { a ->
            Hoshi.daftar(File(f, n).path.toByteArray(), a.parcelFileDescriptor.dup().detachFd(), a.startOffset, a.length)
        }
        return f.path
    }
}

class Aplikasi : Application() {
    /** Penerima peristiwa: layar yang sedang terbuka. */
    @Volatile var layar: MainActivity? = null

    val inti: Inti by lazy { Inti(BerkasApk(this), File(filesDir, "data"), cacheDir) { nama, isi -> layar?.peristiwa(nama, isi) } }

    override fun onCreate() { super.onCreate(); Thread({ inti }, "buka-kamus").start() }
}
