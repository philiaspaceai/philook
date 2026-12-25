#!/bin/bash
# Pasang versi Play Store (AAB yang sudah dipecah bundletool) di emulator dan jalankan uji yang sama.
set -u; mkdir -p layar; bash alat/siapkan-emulator.sh
for i in 1 2 3 4; do adb shell am force-stop com.google.android.apps.nexuslauncher; adb shell input keyevent KEYCODE_HOME; sleep 5; done
folder=$(mktemp -d); unzip -qo paket/build/toko.apks -d "$folder"; mapfile -t apk < <(find "$folder" -name '*.apk'); printf '%s\n' "${apk[@]##*/}"
adb install-multiple -r "${apk[@]}" || exit 1
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
bash alat/jalankan-uji.sh || exit 1
adb shell pm path id.my.philiaspace.philook; adb pull /sdcard/Android/data/id.my.philiaspace.philook/files/layar/. layar/ || true
grep -E 'PHILOOK|PhiLook *:|FATAL' layar/logcat.txt | tail -30
bash alat/periksa-kamus.sh || exit 1
grep -q '^OK (' layar/hasil.txt
