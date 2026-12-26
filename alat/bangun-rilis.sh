#!/bin/bash
# Bangun APK (GitHub) dan AAB (Play Store) yang bertanda tangan ke rilis/, dari kode dan kamus yang sama, lalu periksa hasilnya.
# KUNCI_RILIS berisi "<sandi>.<berkas .jks dalam base64>". Kuncinya hanya ditulis ke folder sementara.
set -euo pipefail
cd "$(dirname "$0")/.."
sidik=223440105a18ac81894926c0500ca2fa60af4465b8a6075e99177456409ee10d # kunci PhiLook; kunci lain tidak bisa memperbarui aplikasi yang sudah terpasang

isi=$(printf %s "${KUNCI_RILIS:?KUNCI_RILIS belum diisi}" | tr -d '[:space:]')
sementara=$(mktemp -d); trap 'find "$sementara" -type f -delete; rmdir "$sementara"' EXIT
export PHILOOK_KUNCI="$sementara/philook.jks" PHILOOK_SANDI="${isi%.*}"
if [ -n "${GITHUB_ACTIONS:-}" ]; then echo "::add-mask::$PHILOOK_SANDI"; fi
if [ "$isi" = "$PHILOOK_SANDI" ] || ! printf %s "${isi##*.}" | base64 -d > "$PHILOOK_KUNCI" 2> /dev/null; then echo "::error::Isi KUNCI_RILIS tidak lengkap. Salin ulang seluruh teksnya."; exit 1; fi

bash alat/kamus-terbaru.sh
./gradlew --no-daemon :app:assembleRelease
./gradlew --no-daemon :app:bundleRelease -Pphilook.toko=true

versi=$(sed -nE 's/^ *versionName = "([^"]+)".*/\1/p' app/build.gradle.kts)
mkdir -p rilis; apk="rilis/PhiLook-$versi.apk"; cp app/build/outputs/apk/release/app-release.apk "$apk"
alat="$ANDROID_HOME/build-tools/36.0.0"
"$alat/apksigner" verify --print-certs "$apk" | grep -qi "SHA-256 digest: $sidik" || { echo "::error::Tanda tangan APK bukan kunci PhiLook."; exit 1; }
"$alat/zipalign" -c -P 16 4 "$apk"
info=$("$alat/aapt2" dump badging "$apk")
grep -q "^package: name='id.my.philiaspace.philook' .*versionName='$versi'" <<< "$info" || { echo "::error::Nama atau versi APK tidak cocok."; exit 1; }
if grep -q application-debuggable <<< "$info"; then echo "::error::APK masih mode uji."; exit 1; fi
aab="rilis/PhiLook-$versi-playstore.aab"; cp app/build/outputs/bundle/release/app-release.aab "$aab"
# Tanpa salah satunya, sebagian HP akan ditolak dengan pesan "tidak kompatibel".
for a in arm64-v8a armeabi-v7a; do for p in philook onnxruntime; do
  unzip -l "$apk" | grep -q " lib/$a/lib$p.so" && unzip -l "$aab" | grep -q " base/lib/$a/lib$p.so" || { echo "::error::Pustaka $p untuk $a tidak ada."; exit 1; }
done; done
keytool -printcert -jarfile "$aab" | tr -d : | grep -qi "SHA256 *$sidik" || { echo "::error::Tanda tangan AAB bukan kunci PhiLook."; exit 1; }

# Catatan yang dibaca aplikasi untuk mengetahui ada versi baru (Pembaruan.kt).
cat > rilis/versi.txt <<ISI
versi=$versi
android=$(sed -nE "s/^(minSdkVersion|sdkVersion):'([0-9]+)'.*/\2/p" <<< "$info")
ukuran=$(stat -c %s "$apk")
sidik=$(sha256sum "$apk" | cut -d' ' -f1)
alamat=https://github.com/philiaspaceai/philook/releases/download/v$versi/PhiLook-$versi.apk
ISI
cat rilis/versi.txt
