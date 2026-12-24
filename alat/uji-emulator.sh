#!/bin/bash
# Pasang aplikasi di emulator, jalankan ujinya, lalu ambil tangkapan layar dan catatannya.
set -u; mkdir -p layar
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell settings put global hide_error_dialogs 1 # dialog macet milik emulator jangan menutupi layar
adb logcat -c
adb shell am instrument -w -r id.kamusjepang.philook.test/androidx.test.runner.AndroidJUnitRunner | tee layar/hasil.txt
adb logcat -d > layar/logcat.txt
adb pull /sdcard/Android/data/id.kamusjepang.philook/files/layar/. layar/ || true
grep -E 'PHILOOK|PhiLookWeb.*E |FATAL' layar/logcat.txt | tail -40
# Layar pembuka: buka seperti pengguna biasa dan rekam. Variannya bergantian tiap kali dibuka.
adb shell am force-stop id.kamusjepang.philook
for n in 1 2 3 4 5; do
  adb shell screenrecord --time-limit 7 --size 540x1200 /sdcard/pembuka.mp4 & sleep 1.5
  adb shell am start -W -n id.kamusjepang.philook/.MainActivity | grep -E 'TotalTime|LaunchState'; wait %1 2>/dev/null; sleep 1
  adb pull /sdcard/pembuka.mp4 layar/30-pembuka-$n.mp4 > /dev/null; adb shell am force-stop id.kamusjepang.philook; sleep 1
done
grep -q '^OK (' layar/hasil.txt
