// Inti PhiLook: kamus, pembaca foto, suara, dan simpanan. Kotlin murni tanpa Android, jadi bisa diuji di komputer.
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins { alias(libs.plugins.kotlin.jvm) }

java { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8 }
kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_1_8); freeCompilerArgs.add("-Xjdk-release=8") } }

dependencies {
    compileOnly(libs.onnx.jvm)
    api(libs.okhttp)
    implementation(libs.jsoup)
    testImplementation(libs.onnx.jvm)
    testImplementation(libs.junit)
}

tasks.test {
    // Bahan (kamus dan model) dan pustaka mesin untuk komputer; lihat README.
    systemProperty("philook.bahan", providers.environmentVariable("PHILOOK_BAHAN").getOrElse("$rootDir/bahan/aset"))
    systemProperty("philook.mesin", providers.environmentVariable("PHILOOK_MESIN").getOrElse("$rootDir/bahan/host/libphilook.so"))
    maxHeapSize = "2g"
    testLogging { showStandardStreams = true; events("failed") }
}
