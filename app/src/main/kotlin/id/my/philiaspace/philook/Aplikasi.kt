package id.my.philiaspace.philook

import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.util.Log
import androidx.camera.camera2.Camera2Config
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraXConfig
import id.my.philiaspace.philook.inti.Berkas
import id.my.philiaspace.philook.inti.Hoshi
import id.my.philiaspace.philook.inti.Inti
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.FileChannel

/** Kamus bawaan dan model dibaca langsung dari dalam APK, jadi tidak ada penyalinan saat pertama dibuka. */
class BerkasApk(private val c: Context) : Berkas {
    override fun buka(nama: String): ByteBuffer = c.assets.openFd(nama).use { a ->
        FileInputStream(a.fileDescriptor).channel.map(FileChannel.MapMode.READ_ONLY, a.startOffset, a.length).order(ByteOrder.LITTLE_ENDIAN)
    }

    override fun baca(nama: String) = c.assets.open(nama).use { it.readBytes() }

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

class Aplikasi : Application(), CameraXConfig.Provider {
    /** Penerima peristiwa: layar yang sedang terbuka. */
    @Volatile var layar: MainActivity? = null

    val inti: Inti by lazy { Inti(BerkasApk(this), File(filesDir, "data"), cacheDir, suaraEdge = !BuildConfig.TOKO, versi = BuildConfig.VERSION_NAME.takeIf { !BuildConfig.TOKO }, sdk = Build.VERSION.SDK_INT) { nama, isi -> layar?.peristiwa(nama, isi) } }

    /** Cukup menyiapkan kamera belakang, supaya kameranya lebih cepat terbuka. */
    override fun getCameraXConfig(): CameraXConfig = CameraXConfig.Builder.fromConfig(Camera2Config.defaultConfig()).apply { if (packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA)) setAvailableCamerasLimiter(CameraSelector.DEFAULT_BACK_CAMERA) }.build()

    override fun onCreate() { super.onCreate(); Thread({ val t = SystemClock.elapsedRealtime(); inti; Log.i("PhiLook", "kamus ${inti.pembaruan.edisi.revisi} dibuka dalam ${SystemClock.elapsedRealtime() - t} ms") }, "buka-kamus").start() }
}
