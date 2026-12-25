// Server kecil untuk mencoba tampilan di browser komputer dengan mesin kamus dan pembaca foto yang asli.
plugins { alias(libs.plugins.kotlin.jvm); application }

kotlin { jvmToolchain(21) }
dependencies { implementation(project(":inti")); implementation(libs.onnx.jvm) }
application { mainClass.set("id.my.philiaspace.philook.meja.MejaKt") }
// Kamus dan tampilan dicari dari akar repo, bukan dari folder meja/.
tasks.named<JavaExec>("run") { workingDir = rootDir }
