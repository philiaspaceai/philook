package id.my.philiaspace.philook

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Outline
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.inputmethod.InputMethodManager
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.content.IntentCompat
import androidx.core.net.toUri
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import id.my.philiaspace.philook.inti.json
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream

/**
 * Satu-satunya layar. Tampilannya halaman web di dalam aplikasi (aset web/), kameranya di belakang halaman itu.
 * Halaman meminta sesuatu lewat alamat https://appassets.androidplatform.net/api/..., dijawab di [jawab] tanpa lewat internet.
 */
class MainActivity : ComponentActivity() {
    private val aplikasi get() = application as Aplikasi
    private val setelan by lazy { getSharedPreferences("aplikasi", MODE_PRIVATE) }
    lateinit var web: WebView private set
    private lateinit var kamera: Kamera
    private val ucap by lazy { Ucap(applicationContext) }
    @Volatile var siap = false; private set
    @Volatile private var tepi = intArrayOf(0, 0)
    private var titipan: Intent? = null
    private lateinit var tirai: View

    private val mintaKamera = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok -> setelan.edit().putBoolean("tanya", true).apply(); peristiwa("izin", json(mapOf("ok" to ok, "tolak" to (!ok && terkunci())))) }
    private val pilihFoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { u -> if (u != null) kamera.dariGaleri(u) }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        val pembuka = installSplashScreen(); super.onCreate(savedInstanceState); val mulai = System.currentTimeMillis()
        // Layar pembuka bertahan sampai berandanya siap, paling lama 4 detik. Setelah itu gambar yang sama persis
        // menutupi halaman ([tirai]) sampai halamannya benar-benar tergambar, baru dipudarkan.
        pembuka.setKeepOnScreenCondition { !siap && webViewLama() == null && System.currentTimeMillis() - mulai < 4000 }
        val gambarBuka = if (Build.VERSION.SDK_INT >= 31 && temaBuka(setelan.getInt("buka", 0)) == R.style.Tema_Buka_Maskot) R.drawable.maskot_buka_12 else R.drawable.phi_splash; gilirPembuka()
        enableEdgeToEdge(SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT), SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT))
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        aplikasi.layar = this

        val lihat = PreviewView(this).apply { visibility = View.GONE; implementationMode = PreviewView.ImplementationMode.COMPATIBLE; scaleType = PreviewView.ScaleType.FILL_CENTER }
        web = WebView(this).apply { setBackgroundColor(Color.TRANSPARENT); overScrollMode = View.OVER_SCROLL_NEVER; isVerticalScrollBarEnabled = false; isHorizontalScrollBarEnabled = false; isHapticFeedbackEnabled = false }
        val akar = FrameLayout(this).apply { setBackgroundColor(ContextCompat.getColor(context, R.color.tinta)); addView(lihat); addView(web, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)) }
        val dp = resources.displayMetrics.density; tirai = FrameLayout(this).apply {
            setBackgroundColor(ContextCompat.getColor(context, R.color.jingga)); isClickable = true
            // Android memotong gambar pembuka 288dp menjadi lingkaran 192dp.
            addView(ImageView(context).apply { setImageResource(gambarBuka); clipToOutline = true; outlineProvider = object : ViewOutlineProvider() { override fun getOutline(v: View, o: Outline) { val s = v.width / 6; o.setOval(s, s, v.width - s, v.height - s) } } }, FrameLayout.LayoutParams((288 * dp).toInt(), (288 * dp).toInt(), Gravity.CENTER))
        }
        akar.addView(tirai, FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)); setContentView(akar)
        kamera = Kamera(this, lihat, { aplikasi.inti }) { peristiwa("potret-gagal", json(mapOf("sebab" to it))) }

        ViewCompat.setOnApplyWindowInsetsListener(akar) { _, i ->
            val b = i.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()); val papan = i.getInsets(WindowInsetsCompat.Type.ime()).bottom; val d = resources.displayMetrics.density
            (web.layoutParams as FrameLayout.LayoutParams).let { if (it.bottomMargin != papan) { it.bottomMargin = papan; web.requestLayout() } }
            tepi = intArrayOf(Math.round(b.top / d), if (papan > 0) 0 else Math.round(b.bottom / d)); peristiwa("tepi", json(mapOf("a" to tepi[0], "b" to tepi[1]))); WindowInsetsCompat.CONSUMED
        }

        web.settings.apply { javaScriptEnabled = true; mediaPlaybackRequiresUserGesture = false; allowFileAccess = false; allowContentAccess = false; textZoom = 100; setSupportZoom(false); userAgentString += " PhiLookApp" }
        web.webChromeClient = object : WebChromeClient() { override fun onConsoleMessage(m: ConsoleMessage): Boolean { val t = "${m.message()} (${m.sourceId()}:${m.lineNumber()})"; if (m.messageLevel() == ConsoleMessage.MessageLevel.ERROR) Log.e("PhiLookWeb", t) else Log.i("PhiLookWeb", t); return true } }
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(v: WebView, r: WebResourceRequest): WebResourceResponse? = if (r.url.host == RUMAH) layani(r.url) else tidakAda()
            override fun shouldOverrideUrlLoading(v: WebView, r: WebResourceRequest): Boolean { if (r.url.host == RUMAH) return false; bukaLuar(r.url); return true }
            override fun onRenderProcessGone(v: WebView, d: RenderProcessGoneDetail): Boolean { recreate(); return true }
        }
        val lama = webViewLama(); if (lama == null) { web.loadUrl("https://$RUMAH/index.html"); catat("halaman dimuat") } else mintaPerbarui(lama)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) { override fun handleOnBackPressed() { web.evaluateJavascript("window.mundur?mundur():false") { if (it != "true") moveTaskToBack(true) } } })
        if (savedInstanceState == null) titipan = intent
    }

    /** WebView di HP ini kalau terlalu tua untuk tampilannya. Tanpa pemeriksaan ini yang terlihat hanya layar kosong. */
    private fun webViewLama() = WebView.getCurrentWebViewPackage()?.takeIf { versiWeb(it) in 1 until WEBVIEW }

    private fun mintaPerbarui(p: PackageInfo) {
        catat("WebView ${p.versionName} terlalu lama"); val nama = p.applicationInfo?.loadLabel(packageManager) ?: "Android System WebView"
        AlertDialog.Builder(this).setTitle("Perbarui WebView dulu, ya").setCancelable(false)
            .setMessage("PhiLook ditampilkan lewat \"$nama\", dan yang ada di HP ini sudah terlalu lama (versi ${versiWeb(p)}). Perbarui lewat Play Store, lalu buka PhiLook lagi.")
            .setPositiveButton("Buka Play Store") { _, _ -> if (runCatching { startActivity(Intent(Intent.ACTION_VIEW, "market://details?id=${p.packageName}".toUri())) }.isFailure) bukaLuar("https://play.google.com/store/apps/details?id=${p.packageName}".toUri()); finish() }
            .setNegativeButton("Tutup") { _, _ -> finish() }.show()
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); if (siap) bagikan(intent) else titipan = intent }
    override fun onResume() { super.onResume(); web.onResume() }
    override fun onPause() { super.onPause(); web.onPause() }
    override fun onDestroy() { if (aplikasi.layar === this) aplikasi.layar = null; ucap.tutup(); web.destroy(); super.onDestroy() }

    /** Teks atau gambar yang dibagikan dari aplikasi lain. */
    private fun bagikan(i: Intent) {
        val teks = i.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT) ?: i.getCharSequenceExtra(Intent.EXTRA_TEXT); val gambar = IntentCompat.getParcelableExtra(i, Intent.EXTRA_STREAM, Uri::class.java)
        if (i.action == Intent.ACTION_SEND && gambar != null) kamera.dariGaleri(gambar)
        else if ((i.action == Intent.ACTION_PROCESS_TEXT || i.action == Intent.ACTION_SEND) && !teks.isNullOrBlank()) peristiwa("teks", json(mapOf("teks" to teks.toString().trim().take(200))))
    }

    /** Layar pembuka berikutnya dipilih sekarang: φ melirik, φ berkedip, dan maskot bergantian. */
    private fun gilirPembuka() {
        if (Build.VERSION.SDK_INT < 31) return; val n = setelan.getInt("buka", 0) + 1; setelan.edit().putInt("buka", n).apply()
        splashScreen.setSplashScreenTheme(temaBuka(n))
    }
    private fun temaBuka(n: Int) = when (n % 6) { 1, 5 -> R.style.Tema_Buka_Kedip; 3 -> R.style.Tema_Buka_Maskot; else -> R.style.Tema_Buka_Melirik }

    /** Halaman sudah siap: tunggu sampai benar-benar tergambar, pudarkan gambar pembuka, lalu lensanya boleh berangkat. */
    private fun bukaTirai() {
        if (siap) return; siap = true; catat("beranda siap"); var sudah = false
        val buka = Runnable {
            if (sudah || isDestroyed) return@Runnable; sudah = true; catat("beranda tergambar")
            tirai.animate().alpha(0f).setDuration(180).withEndAction { tirai.visibility = View.GONE; peristiwa("pembuka-hilang", "{}"); titipan?.let { titipan = null; web.postDelayed({ bagikan(it) }, 250) }; reportFullyDrawn() }.start()
        }
        web.postVisualStateCallback(1, object : WebView.VisualStateCallback() { override fun onComplete(id: Long) { web.postDelayed(buka, 50) } }); web.postDelayed(buka, 1200)
    }

    private fun catat(apa: String) = Log.i("PhiLook", "$apa ${SystemClock.elapsedRealtime() - Process.getStartElapsedRealtime()} ms sejak dibuka")

    fun peristiwa(nama: String, isi: String) = runOnUiThread { if (!isDestroyed) web.evaluateJavascript("window.peristiwa&&peristiwa(\"$nama\",$isi)", null) }

    /* ---------- permintaan dari halaman ---------- */

    private fun layani(u: Uri): WebResourceResponse {
        val p = u.path ?: "/"
        return try {
            when {
                p.startsWith("/api/") -> balas("application/json", ByteArrayInputStream((jawab(p.removePrefix("/api/"), u) ?: "null").toByteArray()))
                p.startsWith("/foto/") || p.startsWith("/suara/") -> aplikasi.inti.hasil(p)?.let { balas(jenis(p), it.inputStream()) } ?: tidakAda()
                p.startsWith("/gambar/") -> balas(jenis(p), aplikasi.inti.pembaruan.gambar(p.removePrefix("/gambar/"))?.inputStream() ?: assets.open(p.trimStart('/')))
                else -> balas(jenis(p), assets.open("web$p"))
            }
        } catch (e: java.io.FileNotFoundException) { tidakAda() } catch (e: Exception) { Log.e("PhiLook", "gagal melayani $p", e); tidakAda() }
    }
    private fun balas(jenis: String, isi: InputStream) = WebResourceResponse(jenis, "utf-8", 200, "OK", mapOf("Cache-Control" to "no-store", "Access-Control-Allow-Origin" to "https://$RUMAH"), isi)
    private fun tidakAda() = WebResourceResponse("text/plain", "utf-8", 404, "Not Found", emptyMap(), ByteArrayInputStream(ByteArray(0)))
    private fun jenis(p: String) = when (p.substringAfterLast('.')) { "html" -> "text/html"; "css" -> "text/css"; "js" -> "text/javascript"; "webp" -> "image/webp"; "jpg" -> "image/jpeg"; "avif" -> "image/avif"; "svg" -> "image/svg+xml"; "woff2" -> "font/woff2"; "mp3" -> "audio/mpeg"; else -> "application/octet-stream" }

    private fun jawab(alamat: String, u: Uri): String? {
        val q = u.queryParameterNames.associateWith { u.getQueryParameter(it) ?: "" }
        return if (alamat.startsWith("hp/")) jawabHp(alamat.removePrefix("hp/"), q) else aplikasi.inti.jawab(alamat, q)
    }

    private fun jawabHp(alamat: String, q: Map<String, String>): String? = when (alamat) {
        "tepi" -> json(mapOf("a" to tepi[0], "b" to tepi[1]))
        "versi" -> json(mapOf("versi" to BuildConfig.VERSION_NAME))
        "siap" -> { runOnUiThread { bukaTirai() }; "true" }
        "bilah" -> { runOnUiThread { WindowCompat.getInsetsController(window, web).apply { isAppearanceLightStatusBars = q["gelap"] != "1"; isAppearanceLightNavigationBars = q["gelap"] != "1" } }; "true" }
        "kamera" -> kameraHp(q)
        "jepret" -> tungguUtama { kamera.jepret() }.toString()
        "senter" -> { runOnUiThread { kamera.senter(q["on"] == "1") }; "true" }
        "galeri" -> { runOnUiThread { pilihFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }; "true" }
        "contoh" -> { kamera.contoh(); "true" }
        "ucap" -> ucap.ucap(q["t"] ?: "").toString()
        "buka" -> { q["url"]?.toUri()?.let { runOnUiThread { bukaLuar(it) } }; "true" }
        "setelan" -> { runOnUiThread { startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri())) }; "true" }
        "pasang" -> (if (BuildConfig.TOKO) null else aplikasi.inti.pembaruan.apkSiap())?.let { f -> runOnUiThread { pasang(f) }; "true" } ?: "false"
        "papan-ketik" -> { runOnUiThread { web.requestFocus(); getSystemService(InputMethodManager::class.java).showSoftInput(web, 0) }; "true" }
        else -> null
    }

    private fun kameraHp(q: Map<String, String>): String {
        if (q["on"] != "1") { runOnUiThread { kamera.mati() }; return "true" }
        if (!kamera.ada) return json(mapOf("izin" to false, "tolak" to true))
        if (!punyaIzin()) {
            val tolak = terkunci(); if (q["minta"] == "1" && !tolak) runOnUiThread { mintaKamera.launch(Manifest.permission.CAMERA) }
            return json(mapOf("izin" to false, "tolak" to tolak))
        }
        val d = resources.displayMetrics.density; fun n(k: String) = Math.round((q[k]?.toFloatOrNull() ?: 0f) * d)
        runOnUiThread { kamera.hidup(n("x"), n("y"), n("w"), n("h")) }; return json(mapOf("izin" to true, "senter" to kamera.senterAda))
    }
    private fun punyaIzin() = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    /** Pernah ditolak permanen: dialog izin tidak akan muncul lagi, jadi pengguna diarahkan ke setelan HP. */
    private fun terkunci() = setelan.getBoolean("tanya", false) && !punyaIzin() && !shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)

    /** Serahkan APK versi baru ke pemasang bawaan Android, yang akan bertanya ke pengguna dan memeriksa tanda tangannya. */
    private fun pasang(f: File) {
        val u = FileProvider.getUriForFile(this, "$packageName.berkas", f)
        runCatching { startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(u, "application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }.onFailure { Log.e("PhiLook", "pemasang tidak terbuka", it) }
    }

    private fun <T> tungguUtama(f: () -> T): T { val t = java.util.concurrent.FutureTask(f); runOnUiThread(t); return t.get() }
    private fun bukaLuar(u: Uri) { if (u.scheme == "https" || u.scheme == "http") runCatching { startActivity(Intent(Intent.ACTION_VIEW, u)) } }

    companion object {
        /** Alamat yang memang disediakan Google untuk aset di dalam aplikasi. */
        const val RUMAH = "appassets.androidplatform.net"
        /** WebView tertua yang mengenal semua yang dipakai tampilan (container query dan :has() di gaya.css). */
        const val WEBVIEW = 105
        fun versiWeb(p: PackageInfo?) = p?.versionName?.substringBefore('.')?.toIntOrNull() ?: 0
    }
}
