// Aplikasi Android PhiLook.
plugins { alias(libs.plugins.android.application) }

// Kunci tanda tangan rilis tidak disimpan di repo. Kalau variabelnya tidak ada, APK rilis ditandatangani kunci debug.
val kunci = providers.environmentVariable("PHILOOK_KUNCI").orNull
// HP 32-bit (armeabi-v7a) masih banyak dipakai. Play Store mengirim bagian yang cocok saja; APK di GitHub memuat keduanya.
val abi = providers.gradleProperty("philook.abi").getOrElse("arm64-v8a,armeabi-v7a").split(",")
// Play Store membatasi bagian utama aplikasi 200 MB, jadi di sana kamus dan modelnya menjadi paket aset (lihat paket/).
val toko = providers.gradleProperty("philook.toko").orNull == "true"

android {
    namespace = "id.my.philiaspace.philook"
    compileSdk = 36
    ndkVersion = "29.0.14206865"

    defaultConfig {
        applicationId = "id.my.philiaspace.philook"
        minSdk = 26
        targetSdk = 36
        versionCode = 16
        versionName = "1.11.0"
        buildConfigField("boolean", "TOKO", "$toko")
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        ndk { abiFilters += abi }
        externalNativeBuild { cmake { targets += "philook"; arguments += listOf("-DANDROID_STL=c++_static", "-DCMAKE_BUILD_TYPE=Release") } }
    }
    externalNativeBuild { cmake { path = file("../mesin/CMakeLists.txt"); version = "3.22.1+" } }

    signingConfigs {
        if (kunci != null) create("rilis") {
            storeFile = file(kunci); storePassword = System.getenv("PHILOOK_SANDI"); keyAlias = "philook"; keyPassword = System.getenv("PHILOOK_SANDI")
        }
    }
    buildTypes {
        release { isMinifyEnabled = false; signingConfig = signingConfigs.findByName("rilis") ?: signingConfigs.getByName("debug") }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    buildFeatures { buildConfig = true }
    lint { abortOnError = true; checkReleaseBuilds = false }

    // Tampilan, kamus, dan model dibaca langsung dari foldernya masing-masing.
    // Kalimat dan jawaban Yomiwake yang sama dipakai uji di komputer dan di HP.
    sourceSets.getByName("androidTest") { resources.directories += "../inti/src/test/resources" }
    sourceSets.getByName("main") { assets.directories += if (toko) listOf("../tampilan") else listOf("../tampilan", "../bahan/aset") }
    if (toko) assetPacks += ":paket" else for (n in listOf("debug", "release")) sourceSets.getByName(n) { manifest.srcFile("src/github/AndroidManifest.xml"); res.directories += "src/github/res" }
    // Berkas ini dipetakan ke memori langsung dari dalam APK, jadi tidak boleh dikompres.
    androidResources { noCompress += listOf("bin", "table", "filter", "onnx", "txt", "woff2", "webp", "avif") }
}

dependencies {
    implementation(project(":inti"))
    implementation(libs.onnx.android)
    implementation(libs.activity.ktx)
    implementation(libs.core.ktx)
    implementation(libs.core.splashscreen)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.exifinterface)
    androidTestImplementation(libs.junit)
    androidTestImplementation(libs.test.core)
    androidTestImplementation(libs.test.runner)
    androidTestImplementation(libs.test.rules)
    androidTestImplementation(libs.test.ext.junit)
    androidTestImplementation(libs.uiautomator)
}
