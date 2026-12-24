#!/bin/bash
# Pasang versi Play Store (AAB yang sudah dipecah bundletool) di emulator dan jalankan uji yang sama.
set -u; mkdir -p layar; adb shell settings put global hide_error_dialogs 1
for i in 1 2 3 4; do adb shell am force-stop com.google.android.apps.nexuslauncher; adb shell input keyevent KEYCODE_HOME; sleep 5; done
folder=$(mktemp -d); unzip -qo paket/build/toko.apks -d "$folder"; mapfile -t apk < <(find "$folder" -name '*.apk'); printf '%s\n' "${apk[@]##*/}"
adb install-multiple -r "${apk[@]}" || exit 1
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk; adb logcat -c
adb shell am instrument -w -r id.kamusjepang.philook.test/androidx.test.runner.AndroidJUnitRunner | tee layar/hasil.txt
adb shell pm path id.kamusjepang.philook; adb logcat -d > layar/logcat.txt; adb pull /sdcard/Android/data/id.kamusjepang.philook/files/layar/. layar/ || true
grep -E 'PHILOOK|PhiLook *:|FATAL' layar/logcat.txt | tail -30
grep -q '^OK (' layar/hasil.txt
