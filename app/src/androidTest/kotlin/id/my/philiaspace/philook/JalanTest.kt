package id.my.philiaspace.philook

import id.my.philiaspace.philook.inti.Citra
import id.my.philiaspace.philook.inti.Inti
import id.my.philiaspace.philook.inti.Pembaruan
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Debug
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.webkit.WebView
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.Timeout
import org.junit.runner.RunWith

/** Menjalankan aplikasi sungguhan di emulator: kamus dari dalam APK, WebView, kamera tiruan, dan pembaca foto. */
@RunWith(AndroidJUnit4::class)
class JalanTest {
    private val alat = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    private val paket = ApplicationProvider.getApplicationContext<Aplikasi>()
    private val folder = File(paket.getExternalFilesDir(null), "layar").apply { mkdirs() }

    /** Kalau ada yang macet, ujinya gagal dan menunjukkan baris mana yang menunggu, bukan diam selamanya. */
    @get:Rule val batasWaktu: Timeout = Timeout.seconds(if (android.os.Process.is64Bit()) 330 else 900)

    /** Xiaomi melarang aplikasi dibuka oleh alat uji, kecuali diberi izin "buka jendela saat di latar belakang". Pengguna biasa tidak butuh izin ini. */
    @Before fun izinkanXiaomi() {
        if (!Build.MANUFACTURER.equals("Xiaomi", true)) return
        perintah("appops set ${paket.packageName} 10021 allow"); println("PHILOOK izin Xiaomi: " + perintah("appops get ${paket.packageName} 10021").trim())
    }

    /** Tiap uji mulai seperti baru dipasang. */
    @Before fun kosongkan() {
        for (k in listOf("kenal", "pertama", "riwayat", "pembaca", "keahlian", "nanti-kamus", "nanti-aplikasi")) paket.inti.jawab("setel", mapOf("k" to k))
        for (k in listOf("食べる" to "たべる", "猫" to "ねこ", "唐揚げ" to "からあげ")) paket.inti.jawab("koleksi", mapOf("aksi" to "lepas", "k" to k.first, "b" to k.second))
        // Pengecekan hariannya tidak boleh menghubungi server sungguhan di tengah uji.
        paket.inti.jawab("setel", mapOf("k" to "cek-baru", "v" to System.currentTimeMillis().toString()))
    }

    /** Emulator 32-bit terakhir (Android 11) membawa WebView tahun 2020, jadi tampilannya tidak bisa diuji di sana. Di Android lain wajib bisa. */
    private val webBaru = MainActivity.versiWeb(WebView.getCurrentWebViewPackage()) >= MainActivity.WEBVIEW
    private fun perluTampilan() { if (Build.VERSION.SDK_INT <= 30) assumeTrue("WebView-nya terlalu lama", webBaru) }

    private fun perintah(p: String) = ParcelFileDescriptor.AutoCloseInputStream(InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(p)).use { it.readBytes().decodeToString() }
    private fun potret(nama: String) { InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()?.let { b -> File(folder, "$nama.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 90, it) } } }
    private fun js(s: ActivityScenario<MainActivity>, kode: String): String {
        val beres = CountDownLatch(1); var h = ""; s.onActivity { it.web.evaluateJavascript(kode) { x -> h = x; beres.countDown() } }; assertTrue("JS macet: $kode", beres.await(20, TimeUnit.SECONDS)); return h
    }
    private fun tunggu(s: ActivityScenario<MainActivity>, kode: String, detik: Int = 30) {
        val batas = SystemClock.elapsedRealtime() + detik * 1000; while (js(s, "!!($kode)") != "true") { if (SystemClock.elapsedRealtime() > batas) { potret("macet"); throw AssertionError("tidak pernah terpenuhi: $kode") }; Thread.sleep(200) }
    }

    /** WebView yang terlalu lama harus dijelaskan, bukan menampilkan layar kosong. */
    @Test fun webViewLamaDijelaskan() {
        assumeTrue("WebView-nya sudah baru", !webBaru)
        ActivityScenario.launch<MainActivity>(Intent(paket, MainActivity::class.java)).use { val ada = alat.wait(Until.hasObject(By.text(java.util.regex.Pattern.compile("Buka Play Store", java.util.regex.Pattern.CASE_INSENSITIVE))), 20000); potret("00-webview-lama"); assertTrue("pesannya tidak muncul", ada) }
    }

    /** Kamus dan pembaca foto tanpa tampilan, supaya bisa diuji juga di HP 32-bit: mesin C++, ONNX, dan memorinya. */
    @Test fun mesinTanpaTampilan() {
        val kabar = LinkedBlockingQueue<Pair<String, String>>(); val folder = File(paket.cacheDir, "uji-mesin").apply { deleteRecursively(); mkdirs() }
        val inti = Inti(BerkasApk(paket), File(folder, "data"), File(folder, "cache"), suaraEdge = false, sdk = Build.VERSION.SDK_INT) { n, i -> kabar.add(n to i) }
        for ((q, harap) in listOf("食べませんでした" to "食べる", "tsudanuma" to "津田沼", "田中さんは東京に住んでいる" to "たなか", "沼" to "rawa")) { val t = SystemClock.elapsedRealtime(); val j = inti.jawab("cari", mapOf("q" to q))!!; println("PHILOOK cari $q ${SystemClock.elapsedRealtime() - t} ms"); assertTrue("$q: ${j.take(300)}", harap in j) }
        // Arti yang dipakai di kalimatnya, dipilih jaringan saraf Yomiwake. Hasilnya harus sama di HP 64-bit dan 32-bit.
        for ((t, harap) in listOf("彼は先に帰った" to "lebih dulu", "演説会を開く" to "mengadakan")) { val w = SystemClock.elapsedRealtime(); val j = inti.jawab("pecah", mapOf("t" to t))!!; println("PHILOOK kalimat $t ${SystemClock.elapsedRealtime() - w} ms"); assertTrue("$t: ${j.take(600)}", harap in j && "\"m\":" in j) }
        // Hitungan 8 bit bisa berbeda di tiap jenis prosesor, jadi jawabannya dibandingkan dengan program aslinya di HP ini juga.
        val soal = javaClass.getResource("/yomiwake.tsv")!!.readText().lines().filter { it.isNotEmpty() }.filterIndexed { n, _ -> n % 8 == 0 }.map { it.split('\t') }; val w = SystemClock.elapsedRealtime()
        val beda = soal.filter { (t, harap) -> harap != inti.kamus.yomiwake.baca(t).joinToString(" ") { p -> t.substring(p.mulai, p.akhir) + if (p.kata.isEmpty()) "" else p.kata.joinToString("+", ":") { "${it.h.kata}/${it.h.baca}" } } }
        println("PHILOOK yomiwake ${soal.size} kalimat, ${beda.size} beda, ${(SystemClock.elapsedRealtime() - w) / soal.size} ms per kalimat"); assertTrue(beda.take(5).toString(), beda.size <= soal.size / 25)
        val m = paket.assets.open("contoh/warung.jpg").use { BitmapFactory.decodeStream(it) }; val p = IntArray(m.width * m.height); m.getPixels(p, 0, m.width, 0, 0, m.width, m.height); val bgr = ByteArray(p.size * 3); var i = 0
        for (x in p) { bgr[i++] = x.toByte(); bgr[i++] = (x shr 8).toByte(); bgr[i++] = (x shr 16).toByte() }
        // Dua kali: yang pertama ikut memuat modelnya, yang kedua menunjukkan memorinya tidak terus bertambah.
        for (n in 1..2) {
            val id = inti.nomorFoto(); val t = SystemClock.elapsedRealtime(); inti.fotoBaru(id, Citra(m.width, m.height, bgr)); inti.jawab("baca", mapOf("i" to "$id"))
            var akhir: String? = null; while (akhir == null) { val (nama, isi) = kabar.poll(400, TimeUnit.SECONDS) ?: throw AssertionError("fotonya tidak selesai dibaca"); assertTrue(isi, nama != "foto-gagal"); if (nama == "foto-kata" && "\"selesai\":true" in isi) akhir = isi }
            val info = Debug.MemoryInfo().also { Debug.getMemoryInfo(it) }; println("PHILOOK mesin ${if (android.os.Process.is64Bit()) 64 else 32}-bit, foto $n: ${(SystemClock.elapsedRealtime() - t) / 1000.0} dtk, memori ${info.totalPss / 1024} MB")
            for (k in listOf("焼き鳥", "唐揚げ", "味噌汁", "餃子")) assertTrue("$k tidak terbaca", k in akhir)
        }
        // Pembagian waktunya: pencari di dua ukuran, lalu satu potongan pendek.
        val citra = Citra(m.width, m.height, bgr); fun waktu(f: () -> Unit): Long { val t = SystemClock.elapsedRealtime(); f(); return SystemClock.elapsedRealtime() - t }
        val q = inti.mesin.letak(citra, 800)[0].q; println("PHILOOK waktu: cari 800 ${waktu { inti.mesin.letak(citra, 800) }} ms, cari 1600 ${waktu { inti.mesin.letak(citra, 1600) }} ms, perkecil foto ${waktu { citra.ubah(1216, 1600, Citra.Cara.LUAS) }} ms, potong ${waktu { citra.potong(q) }} ms, baca ${waktu { inti.mesin.baca(citra.potong(q), true) }} ms, ${inti.mesin.utas} utas, debug ${BuildConfig.DEBUG}")
    }

    /** SEMENTARA: cara menjalankan pencari yang paling cepat di HP sungguhan. */
    @Test fun percobaanPencari() {
        val env = ai.onnxruntime.OrtEnvironment.getEnvironment()
        val b = BerkasApk(paket); val r = java.util.Random(1)
        fun coba(nama: String, h: Int, w: Int, arena: Boolean, spin: String, utas: Int, xnn: Boolean = false, lain: (ai.onnxruntime.OrtSession.SessionOptions) -> Unit = {}) = try {
            ai.onnxruntime.OrtSession.SessionOptions().use { o ->
                o.setIntraOpNumThreads(if (xnn) 1 else utas); o.setInterOpNumThreads(1); o.addConfigEntry("session.intra_op.allow_spinning", spin); o.setCPUArenaAllocator(arena); o.setMemoryPatternOptimization(arena); o.addConfigEntry("session.disable_quant_qdq", "1"); if (xnn) o.addXnnpack(mapOf("intra_op_num_threads" to "$utas")); lain(o)
                env.createSession(b.buka("model/cari.onnx"), o).use { s ->
                    val x = java.nio.ByteBuffer.allocateDirect(3 * h * w * 4).order(java.nio.ByteOrder.nativeOrder()).asFloatBuffer(); for (i in 0 until 3 * h * w) x.put(i, r.nextFloat() * 2 - 1)
                    val t = (1..3).map { ai.onnxruntime.OnnxTensor.createTensor(env, x, longArrayOf(1, 3, h.toLong(), w.toLong())).use { m -> val a = SystemClock.elapsedRealtime(); s.run(mapOf(s.inputNames.first() to m)).close(); SystemClock.elapsedRealtime() - a } }
                    println("PHILOOK cari $nama ${h}x$w: $t ms")
                }
            }
        } catch (e: Throwable) { println("PHILOOK cari $nama gagal: $e") }
        println("PHILOOK inti prosesor ${Runtime.getRuntime().availableProcessors()}")
        coba("sekarang", 896, 1216, false, "0", 4); coba("arena", 896, 1216, true, "0", 4); coba("putar", 896, 1216, false, "1", 4); coba("arena+putar", 896, 1216, true, "1", 4); coba("arena+putar 6", 896, 1216, true, "1", 6); coba("arena+putar 2", 896, 1216, true, "1", 2)
        coba("arena+putar", 1600, 1216, true, "1", 4); coba("xnnpack", 896, 1216, true, "0", 4, true); coba("arena tanpa qdq mati", 896, 1216, true, "1", 4) { o -> o.addConfigEntry("session.disable_quant_qdq", "0") }
        coba("sekarang", 800, 608, false, "0", 4); coba("arena+putar", 800, 608, true, "1", 4)
    }

    @Test fun jalanLengkap() {
        perluTampilan()
        val mulai = SystemClock.elapsedRealtime()
        ActivityScenario.launch<MainActivity>(Intent(paket, MainActivity::class.java)).use { s ->
            tunggu(s, "typeof layar!=='undefined' && layar==='kenal'", 60); println("PHILOOK buka ${SystemClock.elapsedRealtime() - mulai} ms"); Thread.sleep(1500); potret("01-kenal")
            js(s, "lewatiKenal();pulang()"); Thread.sleep(1200); potret("02-beranda")
            assertEquals("true", js(s, "KATA.length===5 && info.jumlah>290000"))

            js(s, "bukaCari('食べませんでした')"); tunggu(s, "document.querySelector('.utama')"); assertEquals("\"食べる\"", js(s, "PETA.get(document.querySelector('.utama').dataset.k).k")); Thread.sleep(900); potret("03-cari")
            js(s, "document.querySelector('.utama').click()"); tunggu(s, "!halKata.hidden"); Thread.sleep(900); potret("04-kata")
            js(s, "document.querySelector('.simpan').click()"); tunggu(s, "!document.querySelector('#raya').hidden"); Thread.sleep(900); potret("05-pertama"); js(s, "mundur();mundur();mundur()"); Thread.sleep(600)
            assertEquals("\"beranda\"", js(s, "layar")); assertEquals(1, paket.inti.simpanan.koleksi().size)

            // Kata yang dibuka dari sebuah kalimat mendahulukan arti yang dipakai di situ, dan semua arti lainnya tetap ada.
            js(s, "bukaCari('演説会を開く')"); tunggu(s, "[...document.querySelectorAll('#cari [data-k]')].some(x=>PETA.get(x.dataset.k).k==='開く')"); js(s, "[...document.querySelectorAll('#cari [data-k]')].find(x=>PETA.get(x.dataset.k).k==='開く').click()"); tunggu(s, "!halKata.hidden && document.querySelector('.kini')"); Thread.sleep(900); potret("05b-arti-kalimat")
            assertEquals("true", js(s, "document.querySelector('.kini').textContent.includes('mengadakan') && document.querySelectorAll('.entri:not(.kini) .makna>li').length>4")); js(s, "mundur();mundur()"); Thread.sleep(600); assertEquals("\"beranda\"", js(s, "layar"))

            // Kamera: dialog izin sungguhan, lalu kamera tiruan emulator.
            js(s, "document.querySelector('#b-foto').click()"); tunggu(s, "!document.querySelector('#izin').hidden || !document.querySelector('#bidik').hidden"); Thread.sleep(900); potret("06-izin")
            // Test Lab memberi semua izin sebelum uji dimulai, jadi di sana dialognya tidak muncul. Di emulator harus selalu muncul.
            if (Build.HARDWARE != "ranchu" && paket.checkSelfPermission(android.Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED) println("PHILOOK izin kamera sudah diberikan sebelum uji")
            else { js(s, "document.querySelector('[data-x=boleh]').click()"); val izin = alat.wait(Until.findObject(By.res(java.util.regex.Pattern.compile(".*permission_allow_foreground_only_button|.*permission_allow_button"))), 10000); potret("07-dialog"); assertTrue("dialog izin tidak muncul", izin != null); izin.click() }
            tunggu(s, "!document.querySelector('#bidik').hidden"); js(s, "document.querySelector('#rana').click()"); tunggu(s, "P.id", 60); println("PHILOOK jepretan antre lolos") // ditekan sebelum kameranya siap
            js(s, "hidup()"); tunggu(s, "!P.id && !document.querySelector('#bidik').hidden"); Thread.sleep(4000); potret("08-kamera")
            js(s, "document.querySelector('#rana').click()"); tunggu(s, "P.id && P.selesai", 240); println("PHILOOK foto kamera ${js(s, "setelan['dtk-foto']+' '+P.w+'x'+P.h")}"); Thread.sleep(600); potret("09-hasil-kamera")

            js(s, "hidup()"); Thread.sleep(1500); js(s, "document.querySelector('#contoh').click()"); tunggu(s, "P.id && P.kata.length", 240); tunggu(s, "P.selesai", 240); Thread.sleep(1200); potret("10-foto-contoh")
            val kata = js(s, "P.kata.map(x=>x.s).join(' ')"); println("PHILOOK contoh $kata"); for (k in listOf("焼き鳥", "唐揚げ", "味噌汁", "餃子", "480 yen")) assertTrue("$k tidak terbaca: $kata", k in kata || js(s, "P.kata.some(x=>x.lb==='$k')") == "true")
            js(s, "terbangKe(P.kata.findIndex(x=>x.s==='焼き鳥'))"); Thread.sleep(1500); potret("11-lensa-foto")
            // Lensanya harus tetap bisa digeser dengan jari setelah keluar-masuk Lengkapnya dan Betulkan.
            geserLensa(s, "awal"); for ((x, layar) in listOf("buka" to "!halKata.hidden", "betulkan" to "layar==='cari'")) {
                js(s, "terbangKe(P.kata.findIndex(x=>x.s==='焼き鳥'))"); tunggu(s, "P.aktif>=0"); Thread.sleep(900); js(s, "document.querySelector('#baki [data-x=$x]').click()"); tunggu(s, layar); Thread.sleep(900); alat.pressBack(); tunggu(s, "halKata.hidden && layar==='foto' && document.querySelector('#cari').hidden"); Thread.sleep(900); geserLensa(s, x)
            }
            js(s, "terbangKe(P.kata.findIndex(x=>x.s==='焼き鳥'))"); Thread.sleep(900)
            // Tombol Manga: papan menu bukan manga, jadi awalnya mati. Setelah dibalik dua kali, hasilnya harus kembali seperti semula.
            assertEquals("true", js(s, "!bManga.hidden && !P.manga")); for (nyala in listOf(true, false)) { js(s, "bManga.click()"); tunggu(s, "P.selesai && P.manga===$nyala", 120); Thread.sleep(600); potret(if (nyala) "14-manga" else "15-bukan-manga") }
            assertEquals(kata, js(s, "P.kata.map(x=>x.s).join(' ')"))
            // Lensa yang berhenti di bagian kosong memicu baca ulang. Kata yang sudah terbaca yakin tidak boleh hilang atau berubah.
            js(s, "yakinnya=P.kata.filter(x=>!x.rg&&!x.kc).map(x=>x.s)"); for ((a, b) in listOf(.42 to .34, .30 to .52, .74 to .52)) {
                js(s, "P.usai=null;terbang(P.x+P.w*$a*P.s,P.y+P.h*$b*P.s)"); tunggu(s, "Math.hypot(L.x-L.tx,L.y-L.ty)<2 && (P.usai || P.aktif>=0)", 60); Thread.sleep(300)
                val hilang = js(s, "yakinnya.filter(x=>!P.kata.some(y=>y.s===x)).join(' ')"); println("PHILOOK baca ulang di $a,$b hilang: $hilang, dibaca ulang: ${js(s, "!!P.usai")}"); assertEquals("\"\"", hilang)
            }

            // Tombol kembali HP: hasil foto -> kamera -> beranda.
            alat.pressBack(); tunggu(s, "!P.id"); alat.pressBack(); tunggu(s, "layar==='beranda'"); js(s, "bukaKoleksi()"); Thread.sleep(3000); potret("12-koleksi"); js(s, "tutupKoleksi();bukaTentang()"); Thread.sleep(900); potret("13-tentang")
            println("PHILOOK WebView ${android.webkit.WebView.getCurrentWebViewPackage()?.versionName}, sambungan font Google: " + perintah("dumpsys activity providers com.google.android.gms/.fonts.provider.FontsProvider").lines().filter { "->" in it && paket.packageName in it }.joinToString { it.trim() })
        }
    }

    /**
     * Pembaruan dari server kecil di HP ini. Kamusnya salinan kamus bawaan yang diberi edisi 2099, dan "versi baru"-nya APK ini sendiri.
     * Kamus itu sengaja dibiarkan terpasang: setelah uji selesai, alat/periksa-kamus.sh membuka ulang aplikasinya dan memastikan kamus itu yang dipakai.
     */
    @Test fun pembaruan() {
        perluTampilan()
        val zip = File(paket.cacheDir, "kamus.zip"); val t = SystemClock.elapsedRealtime()
        java.util.zip.ZipOutputStream(zip.outputStream().buffered()).use { z ->
            z.setLevel(1); for (n in paket.assets.list("kamus")!!.filter { !it.startsWith(".") && it != "index.json" }) {
                z.putNextEntry(java.util.zip.ZipEntry("kamus/$n")); if (n == "info.json") z.write(paket.assets.open("kamus/$n").readBytes().decodeToString().replace(Regex("\"revisi\":\"[^\"]+\""), "\"revisi\":\"2099.1.2.0\"").toByteArray()) else paket.assets.open("kamus/$n").use { it.copyTo(z) }
            }
        }
        val jlpt = paket.inti.pembaruan.edisi.jlpt; println("PHILOOK paket kamus uji ${zip.length() / 1_000_000} MB, ${SystemClock.elapsedRealtime() - t} ms")
        ServerUji().use { server ->
            server.sajikan("kamus-${Pembaruan.FORMAT}.txt", "revisi=2099.1.2.0\njlpt=$jlpt\n", "kamus.zip", zip); server.sajikan("versi.txt", "versi=99.0.0\nandroid=26\n", "PhiLook.apk", File(paket.applicationInfo.sourceDir))
            val asal = paket.inti.pembaruan.run { alamatKamus to alamatVersi }; paket.inti.pembaruan.alamatKamus = server.rumah + "kamus-${Pembaruan.FORMAT}.txt"; paket.inti.pembaruan.alamatVersi = server.rumah + "versi.txt"
            try {
                ActivityScenario.launch<MainActivity>(Intent(paket, MainActivity::class.java)).use { s ->
                    tunggu(s, "typeof info!=='undefined' && info.jumlah>0 && dimulai", 60); js(s, "lewatiKenal();pulang();mintaBaru({cek:'sekarang'})"); tunggu(s, "!kabar.hidden"); Thread.sleep(1200); potret("20-kabar")
                    if (BuildConfig.TOKO) { assertEquals("Play Store yang memperbarui aplikasinya", "true", js(s, "baru.aplikasi===undefined")); assertEquals(listOf("kamus-${Pembaruan.FORMAT}.txt"), server.minta) } else pasangAplikasi(s)
                    tunggu(s, "kabarKini()==='kamus'"); val u = SystemClock.elapsedRealtime(); js(s, "document.querySelector('#kabar [data-baru=unduh]').click()"); tunggu(s, "baru.kamus.jalan"); potret("23-unduh-kamus")
                    tunggu(s, "baru.kamus.kini==='2099.1.2.0'", 180); println("PHILOOK kamus berganti dalam ${SystemClock.elapsedRealtime() - u} ms"); Thread.sleep(700); potret("24-kamus-baru"); assertEquals("true", js(s, "kabar.hidden && KATA.length===5"))
                    js(s, "bukaCari('飲みませんでした')"); tunggu(s, "document.querySelector('.utama')"); assertEquals("\"飲む\"", js(s, "PETA.get(document.querySelector('.utama').dataset.k).k")); js(s, "tutupCari();bukaTentang()"); Thread.sleep(900)
                    js(s, "document.querySelector('#baru').scrollIntoView()"); Thread.sleep(400); potret("25-tentang-pembaruan"); js(s, "tutupTentang()")
                }
            } finally { paket.inti.pembaruan.alamatKamus = asal.first; paket.inti.pembaruan.alamatVersi = asal.second; zip.delete(); File(paket.filesDir, "pembaruan").listFiles { f -> f.extension in listOf("apk", "txt") }?.forEach { it.delete() } }
        }
    }

    /** Sampai dialog pemasangan Android muncul. Tidak jadi dipasang, karena itu akan mematikan ujinya. */
    private fun pasangAplikasi(s: ActivityScenario<MainActivity>) {
        val pemasang = By.pkg(java.util.regex.Pattern.compile("com\\.(google\\.)?android\\.packageinstaller")); js(s, "document.querySelector('#kabar [data-baru=unduh][data-apa=aplikasi]').click()")
        // Pertama kali: Android memberi tahu bahwa aplikasi ini belum boleh memasang aplikasi.
        assertTrue("pemasang Android tidak terbuka", alat.wait(Until.hasObject(pemasang), 120_000)); Thread.sleep(1500); potret("21-izin-pasang"); alat.pressBack(); assertTrue(alat.wait(Until.gone(pemasang), 10_000))
        tunggu(s, "document.querySelector('#kabar [data-baru=pasang]')"); perintah("appops set ${paket.packageName} REQUEST_INSTALL_PACKAGES allow"); js(s, "document.querySelector('#kabar [data-baru=pasang]').click()")
        val tombol = alat.wait(Until.findObject(By.clickable(true).text(java.util.regex.Pattern.compile("(?i)update|install"))), 60_000); potret("22-pasang"); assertTrue("dialog pasang tidak muncul", tombol != null); println("PHILOOK dialog pasang: ${tombol.text}")
        alat.pressBack(); alat.wait(Until.gone(pemasang), 10_000); js(s, "document.querySelector('#kabar [data-baru=nanti]').click()")
    }

    /** Pembaca naskah kuno di layar Tentang: diunduh sungguhan, dipakai, lalu dihapus. Kalau servernya sedang tidak bisa dihubungi, bagian itu dilewati. */
    @Test fun pembacaTambahan() {
        perluTampilan()
        ActivityScenario.launch<MainActivity>(Intent(paket, MainActivity::class.java)).use { s ->
            tunggu(s, "typeof info!=='undefined' && info.jumlah>0", 60); js(s, "lewatiKenal();pulang();bukaTentang()"); tunggu(s, "document.querySelectorAll('#pembaca .ahli li').length===2"); js(s, "document.querySelector('#pembaca').scrollIntoView()"); Thread.sleep(700); potret("16-pembaca")
            js(s, "document.querySelector('[data-unduh=kuno]').click()"); val batas = SystemClock.elapsedRealtime() + 120_000; tunggu(s, "'kuno' in turun")
            while (js(s, "!document.querySelector('[data-pakai=kuno]')") == "true" && js(s, "'kuno' in turun") == "true" && SystemClock.elapsedRealtime() < batas) Thread.sleep(300); Thread.sleep(700)
            if (js(s, "!!document.querySelector('[data-pakai=kuno][aria-checked=true]')") == "true") {
                println("PHILOOK model tambahan terunduh"); js(s, "document.querySelector('[data-hapus=kuno]').scrollIntoView({block:'end'})"); potret("17-terunduh")
                js(s, "document.querySelector('[data-pakai=kuno]').click()"); tunggu(s, "document.querySelector('[data-pakai=kuno][aria-checked=false]')"); js(s, "document.querySelector('[data-pakai=kuno]').click()"); tunggu(s, "document.querySelector('[data-pakai=kuno][aria-checked=true]')")
                js(s, "tutupTentang();bukaFoto(true);tanya('hp/contoh')"); tunggu(s, "P.id && P.selesai", 240); assertTrue(js(s, "P.kata.some(x=>x.s==='焼き鳥')") == "true")
                js(s, "tutupFoto();bukaTentang()"); tunggu(s, "document.querySelector('[data-hapus=kuno]')"); js(s, "document.querySelector('[data-hapus=kuno]').click()"); tunggu(s, "document.querySelector('[data-unduh=kuno]')")
            } else println("PHILOOK model tambahan dilewati: " + js(s, "document.querySelector('#pesan').textContent"))
        }
    }

    /** Perkenalan dari sapaan sampai rangkuman, dikerjakan seperti pengguna baru. Tidak boleh butuh izin kamera. */
    @Test fun perkenalan() {
        perluTampilan()
        ActivityScenario.launch<MainActivity>(Intent(paket, MainActivity::class.java)).use { s ->
            fun tekan(pilih: String, sampai: String) { js(s, "document.querySelector('$pilih').click()"); tunggu(s, sampai); Thread.sleep(900) }
            tunggu(s, "typeof layar!=='undefined' && layar==='kenal' && dimulai", 60); Thread.sleep(1500); tekan("#k-isi .pil", "tur.n===1"); potret("30-potret")
            tekan("#rana", "tur.n===2 && P.kata.length"); Thread.sleep(700); potret("31-lensa"); geserLensa(s, "perkenalan"); potret("32-kena")
            tekan("#baki [data-x=buka]", "tur.n===3 && !halKata.hidden"); tekan(".simpan", "document.querySelector('.simpan').dataset.t==='4'"); potret("33-simpan"); assertEquals(1, paket.inti.simpanan.koleksi().size)
            // Tombol kembali HP mundur satu langkah, dan kata yang sudah disimpan tidak terlepas lagi.
            alat.pressBack(); tunggu(s, "tur.n===2 && halKata.hidden"); Thread.sleep(600); tekan("#baki [data-x=buka]", "tur.n===3 && document.querySelector('.simpan').dataset.t==='4'"); tekan(".simpan", "tur.n===4")
            tekan("#t-saran .pil", "!document.querySelector('#t-lanjut').hidden"); potret("34-cari"); tekan("#t-lanjut", "tur.n===0 && layar==='kenal'"); potret("35-siap"); tekan("[data-t=beranda]", "layar==='beranda' && !tipEl.hidden"); potret("36-beranda")
            assertEquals("\"2\"", js(s, "setelan.kenal")); assertEquals(1, paket.inti.simpanan.koleksi().size)
        }
    }

    /** Geseran selama 0,4 detik, seperti jari. UiDevice.swipe di sebagian HP (Xiaomi) mengirim semuanya dalam 26 ms, lebih cepat dari satu gambar layar. */
    private fun geser(x0: Double, y0: Double, x1: Double, y1: Double) {
        val u = InstrumentationRegistry.getInstrumentation().uiAutomation; val mulai = SystemClock.uptimeMillis()
        fun kirim(aksi: Int, t: Double) { val e = MotionEvent.obtain(mulai, SystemClock.uptimeMillis(), aksi, (x0 + (x1 - x0) * t).toFloat(), (y0 + (y1 - y0) * t).toFloat(), 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }; u.injectInputEvent(e, true); e.recycle() }
        kirim(MotionEvent.ACTION_DOWN, 0.0); for (i in 1..20) { Thread.sleep(20); kirim(MotionEvent.ACTION_MOVE, i / 20.0) }; Thread.sleep(40); kirim(MotionEvent.ACTION_UP, 1.0)
    }

    /** Tarik lensa dengan sentuhan sungguhan sampai tepat di atas 唐揚げ. Lensanya selalu 70 piksel di atas jari. */
    private fun geserLensa(s: ActivityScenario<MainActivity>, kapan: String) {
        fun angka(k: String) = js(s, k).toDouble()
        js(s, "tuju=tengah(P.kata.find(x=>x.s==='唐揚げ').q[0])"); val d = angka("devicePixelRatio"); val x = angka("P.x+tuju[0]*P.s"); val y = angka("P.y+tuju[1]*P.s")
        js(s, "window.catat=[];if(!window.pasangCatat){window.pasangCatat=1;for(const n of ['pointerdown','pointermove','pointerup','pointercancel'])document.addEventListener(n,e=>catat.push(n[7]+(n[8]||'')+Math.round(e.clientX)+','+Math.round(e.clientY)+'>'+(e.target.id||e.target.className?.baseVal||e.target.tagName)),true)}")
        println("PHILOOK sebelum geser ($kapan): " + js(s, "[L.x,L.y,L.mode,W,H,TA,devicePixelRatio,innerWidth,innerHeight,document.elementFromPoint(L.x,L.y+40)?.id,document.elementFromPoint(L.x,L.y+40)?.tagName,document.hasFocus()].join(' ')") + " jendela " + alat.displayWidth + "x" + alat.displayHeight)
        geser(angka("L.x") * d, (angka("L.y") + 40) * d, x * d, (y + 70) * d); Thread.sleep(900)
        println("PHILOOK sentuhan ($kapan): " + js(s, "catat.length+' '+catat.slice(0,6).join(' ')+' .. '+catat.slice(-3).join(' ')+' L '+L.x+','+L.y"))
        val kena = js(s, "P.kata[P.aktif]?.s"); println("PHILOOK lensa digeser ($kapan) $kena"); assertEquals("lensa tidak ikut jari setelah $kapan", "\"唐揚げ\"", kena)
    }

    @Test fun teksDibagikan() {
        perluTampilan()
        val i = Intent(paket, MainActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "木漏れ日")
        ActivityScenario.launch<MainActivity>(i).use { s -> tunggu(s, "typeof layar!=='undefined' && layar==='cari' && document.querySelector('.utama')", 60); assertEquals("\"木漏れ日|こもれび\"", js(s, "document.querySelector('.utama').dataset.k")); Thread.sleep(900); potret("20-dibagikan") }
    }

    @Test fun suaraHpTidakMembuatMacet() {
        perluTampilan()
        ActivityScenario.launch<MainActivity>(Intent(paket, MainActivity::class.java)).use { s -> tunggu(s, "typeof info!=='undefined' && info.jumlah>0", 60); js(s, "lewatiKenal();pulang();tanya('kata',{k:'猫'}).then(e=>bukaKata(e))"); tunggu(s, "!halKata.hidden"); js(s, "document.querySelector('.tuas .bunyi').click()"); tunggu(s, "tungguSuara.size===0", 25); for (n in 1..20) { if (js(s, "!!window.suaraTerakhir") == "true") break; Thread.sleep(500) }; println("PHILOOK suara ${js(s, "window.suaraTerakhir||'suara HP'")}") }
    }
}
