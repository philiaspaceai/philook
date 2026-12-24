// Kamus, model pembaca foto, dan gambarnya sebagai paket aset Play Store: ikut terpasang bersama aplikasinya, tanpa unduhan terpisah.
// Hanya dipakai saat membuat AAB (-Pphilook.toko=true); APK biasa tetap memuat semuanya sendiri.
plugins { id("com.android.asset-pack") }

assetPack {
    packName = "kamus"
    dynamicDelivery { deliveryType = "install-time" }
}

// apkToko: pecah AAB debug menjadi APK seperti yang dipasang Play Store, untuk diuji di emulator.
val alatPaket by configurations.creating
dependencies { alatPaket("com.android.tools.build:bundletool:1.18.3") }
tasks.register<JavaExec>("apkToko") {
    val aab = rootProject.layout.projectDirectory.file("app/build/outputs/bundle/debug/app-debug.aab"); val hasil = layout.buildDirectory.file("toko.apks")
    mustRunAfter(":app:bundleDebug"); classpath = alatPaket; mainClass = "com.android.tools.build.bundletool.BundleToolMain"
    doFirst {
        hasil.get().asFile.parentFile.mkdirs()
        // Kunci debug yang sama dengan APK ujinya; letaknya berbeda di tiap komputer.
        val kunci = listOfNotNull(System.getenv("ANDROID_USER_HOME"), System.getenv("XDG_CONFIG_HOME")?.let { "$it/.android" }, System.getProperty("user.home") + "/.android")
            .map { File(it, "debug.keystore") }.firstOrNull { it.exists() } ?: error("Kunci debug tidak ditemukan")
        args("--ks=$kunci", "--ks-pass=pass:android", "--ks-key-alias=androiddebugkey", "--key-pass=pass:android")
    }
    args("build-apks", "--overwrite", "--bundle=$aab", "--output=${hasil.get()}", "--device-spec=${rootProject.file("alat/emulator.json")}", "--aapt2=${System.getenv("ANDROID_HOME")}/build-tools/36.0.0/aapt2")
}
