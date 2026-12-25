package id.my.philiaspace.philook

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Size
import android.view.View
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.exifinterface.media.ExifInterface
import id.my.philiaspace.philook.inti.Citra
import id.my.philiaspace.philook.inti.Inti
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.Executors

/** Kamera dan pemuatan foto. Gambar kameranya tampil di belakang halaman yang tembus pandang. */
class Kamera(private val a: ComponentActivity, private val jendela: PreviewView, private val inti: () -> Inti, private val gagal: (String) -> Unit) {
    private var sedia: ProcessCameraProvider? = null
    private var kamera: Camera? = null
    @Volatile private var pemotret: ImageCapture? = null
    @Volatile private var mau = false
    @Volatile private var antre = false
    private val kerja = Executors.newSingleThreadExecutor()

    val ada get() = a.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    val senterAda get() = a.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)

    fun hidup(x: Int, y: Int, w: Int, h: Int) {
        mau = true; antre = false; jendela.layoutParams = FrameLayout.LayoutParams(w, h).apply { leftMargin = x; topMargin = y }; jendela.visibility = View.VISIBLE
        val f = ProcessCameraProvider.getInstance(a)
        f.addListener({
            if (!mau || a.isDestroyed) return@addListener
            try {
                val p = f.get(); sedia = p; p.unbindAll()
                val rasio = AspectRatioStrategy(AspectRatio.RATIO_4_3, AspectRatioStrategy.FALLBACK_RULE_AUTO)
                val lihat = Preview.Builder().setResolutionSelector(ResolutionSelector.Builder().setAspectRatioStrategy(rasio).build()).build().apply { surfaceProvider = jendela.surfaceProvider }
                val potret = ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).setJpegQuality(94).setResolutionSelector(
                    ResolutionSelector.Builder().setAspectRatioStrategy(rasio).setResolutionStrategy(ResolutionStrategy(Size(MAKS, MAKS * 3 / 4), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)).build(),
                ).build()
                val arah = if (p.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA)) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
                kamera = p.bindToLifecycle(a, arah, lihat, potret); pemotret = potret
                if (antre) { antre = false; jendela.postDelayed({ jepret() }, 500) } // beri waktu cahayanya menyesuaikan dulu
            } catch (e: Exception) { mau = false; antre = false; gagal("Kameranya gagal dibuka. Tutup aplikasi lain yang memakai kamera, lalu coba lagi.") }
        }, ContextCompat.getMainExecutor(a))
    }

    fun mati() { mau = false; antre = false; pemotret = null; kamera = null; sedia?.unbindAll(); jendela.visibility = View.GONE }
    fun senter(on: Boolean) { kamera?.cameraControl?.enableTorch(on) }

    /** Tombol yang ditekan sebelum kameranya siap diantre, lalu dipotret begitu siap. */
    fun jepret(): Boolean {
        val p = pemotret ?: run { antre = mau; return mau }; val f = File(a.cacheDir, "potret.jpg")
        p.takePicture(ImageCapture.OutputFileOptions.Builder(f).build(), kerja, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(o: ImageCapture.OutputFileResults) { masukkan { f.inputStream() } }
            override fun onError(e: ImageCaptureException) = gagal("Fotonya gagal diambil, coba lagi.")
        })
        return true
    }

    fun dariGaleri(u: Uri) { kerja.execute { masukkan { a.contentResolver.openInputStream(u)!! } } }
    fun contoh() { kerja.execute { masukkan { a.assets.open("contoh/warung.jpg") } } }

    /** Tegakkan, kecilkan seperlunya, lalu serahkan ke pembaca foto. */
    private fun masukkan(buka: () -> InputStream) {
        try {
            val b = buka().use { it.readBytes() }; val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeByteArray(b, 0, b.size, o)
            if (o.outWidth <= 0) { gagal("Berkas itu bukan gambar yang bisa dibuka."); return }
            val besar = maxOf(o.outWidth, o.outHeight); o.inJustDecodeBounds = false; o.inSampleSize = 1; while (besar / (o.inSampleSize * 2) >= MAKS) o.inSampleSize *= 2
            var m = BitmapFactory.decodeByteArray(b, 0, b.size, o) ?: run { gagal("Berkas itu bukan gambar yang bisa dibuka."); return }
            val arah = runCatching { ExifInterface(ByteArrayInputStream(b)) }.getOrNull(); val putar = arah?.rotationDegrees ?: 0; val cermin = arah?.isFlipped ?: false
            val s = minOf(1f, MAKS.toFloat() / maxOf(m.width, m.height))
            if (putar != 0 || cermin || s < 1f) { val t = Matrix().apply { if (cermin) postScale(-1f, 1f); postRotate(putar.toFloat()); postScale(s, s) }; m = Bitmap.createBitmap(m, 0, 0, m.width, m.height, t, true) }
            val w = m.width; val h = m.height; val bgr = ByteArray(w * h * 3); val baris = IntArray(w); var i = 0
            for (y in 0 until h) { m.getPixels(baris, 0, w, 0, y, w, 1); for (p in baris) { bgr[i++] = p.toByte(); bgr[i++] = (p shr 8).toByte(); bgr[i++] = (p shr 16).toByte() } }
            val n = inti().nomorFoto(); File(inti().folderFoto, "$n.jpg").outputStream().use { m.compress(Bitmap.CompressFormat.JPEG, 92, it) }; m.recycle()
            inti().fotoBaru(n, Citra(w, h, bgr))
        } catch (e: OutOfMemoryError) { gagal("Fotonya terlalu besar untuk memori HP ini.") } catch (e: Exception) { gagal("Fotonya gagal dibuka, coba yang lain.") }
    }

    companion object { const val MAKS = 3264 }
}
