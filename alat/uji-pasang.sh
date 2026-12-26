#!/bin/bash
# uji-pasang.sh <APK lama> <APK baru>: pasang APK rilis yang asli di emulator, seperti pengguna.
# Yang baru dipasang di HP kosong, lalu sebagai pembaruan dari yang lama, dan harus bisa dibuka.
# APK rilis berisi pustaka ARM saja, jadi emulatornya harus punya penerjemah ARM (image google_apis). Kalau penerjemahnya juga bisa 32-bit (API 30),
# bagian untuk HP 32-bit ikut dipasang dan dibuka.
set -u; lama=$1; baru=$2
nama() { "$(ls "$ANDROID_HOME"/build-tools/*/aapt2 | sort -V | tail -1)" dump packagename "$1"; }
paket=$(nama "$baru"); paketLama=$(nama "$lama"); echo "paket: $paketLama -> $paket"
bash alat/siapkan-emulator.sh
echo "Android $(adb shell getprop ro.build.version.release), $(adb shell getprop ro.product.cpu.abilist)"
pasang() { echo "pasang $*"; h=$(adb install -r "$@" 2>&1); echo "$h"; grep -q '^Success' <<< "$h" || { echo "::error::Gagal dipasang: $(tail -1 <<< "$h")"; adb logcat -d | grep -iE 'PackageManager|PackageInstaller|ApkSignature|installd|zipro' | tail -40; gagal=1; }; }
buka() {
  adb logcat -c; adb shell am start -W -n $paket/.MainActivity; sleep 15
  adb shell pidof $paket > /dev/null || { echo "::error::Terpasang, tapi langsung tertutup."; adb logcat -d | grep -E 'FATAL|AndroidRuntime|DEBUG' | tail -40; gagal=1; }
}
gagal=0
adb uninstall $paket > /dev/null 2>&1; adb uninstall $paketLama > /dev/null 2>&1
echo "== HP kosong"; pasang "$baru"; buka
adb uninstall $paket
if [ "$paketLama" = "$paket" ]; then
  echo "== pembaruan"; pasang "$lama"; buka; pasang "$baru"; buka
else
  # Sampai 1.3.0 namanya id.kamusjepang.philook. Bagi Android itu aplikasi lain, jadi keduanya harus bisa terpasang bersamaan.
  echo "== berdampingan dengan yang lama"; pasang "$lama"; pasang "$baru"; buka
fi
if adb shell getprop ro.product.cpu.abilist | grep -q armeabi-v7a && unzip -l "$baru" | grep -q lib/armeabi-v7a/; then
  adb uninstall $paket; echo "== HP 32-bit"; pasang --abi armeabi-v7a "$baru"; buka
fi
adb shell dumpsys package $paket | grep -E 'versionName|versionCode|primaryCpuAbi'
exit $gagal
