#!/bin/bash
# Pasang aplikasi di emulator, jalankan ujinya, lalu ambil tangkapan layar dan catatannya.
set -u; mkdir -p layar
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb logcat -c
adb shell am instrument -w -r id.kamusjepang.philook.test/androidx.test.runner.AndroidJUnitRunner | tee layar/hasil.txt
adb logcat -d > layar/logcat.txt
adb pull /sdcard/Android/data/id.kamusjepang.philook/files/layar/. layar/ || true
grep -E 'PHILOOK|PhiLookWeb.*E |FATAL' layar/logcat.txt | tail -40
# Layar pembuka: buka sebagai pengguna biasa dan potret beberapa kali.
adb shell am force-stop id.kamusjepang.philook
for n in 1 2 3 4; do
  adb shell am start -W -n id.kamusjepang.philook/.MainActivity | grep -E 'TotalTime|LaunchState'; sleep 4
  adb shell am force-stop id.kamusjepang.philook; sleep 1
  adb shell am start -n id.kamusjepang.philook/.MainActivity > /dev/null & sleep .55; adb exec-out screencap -p > layar/30-pembuka-$n.png; sleep 3; adb shell am force-stop id.kamusjepang.philook; sleep 1
done
grep -q '^OK (' layar/hasil.txt
