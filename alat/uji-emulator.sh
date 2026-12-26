#!/bin/bash
# Pasang aplikasi di emulator, jalankan ujinya, lalu ambil tangkapan layar dan catatannya.
set -u; mkdir -p layar
# Emulator yang baru menyala masih sibuk, dan layar utamanya sering macet. Tunggu tenang dan tutup dialog macetnya, supaya tidak menutupi aplikasi.
bash alat/siapkan-emulator.sh
for i in 1 2 3 4; do
  adb shell am force-stop com.google.android.apps.nexuslauncher; adb shell input keyevent KEYCODE_HOME; sleep 5
  beban=$(adb shell cat /proc/loadavg | cut -d. -f1); macet=$(adb shell dumpsys window windows | grep -c "Application Not Responding"); echo "beban $beban, dialog macet $macet"
done
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
bash alat/jalankan-uji.sh || exit 1
adb pull /sdcard/Android/data/id.my.philiaspace.philook/files/layar/. layar/ || true
grep -E 'PHILOOK|PhiLookWeb.*E |FATAL' layar/logcat.txt | tail -40
# Hanya kalau uji pembaruannya jalan (dilewati di emulator 32-bit yang WebView-nya terlalu lama).
if grep -q 'PHILOOK paket kamus uji' layar/logcat.txt; then bash alat/periksa-kamus.sh || exit 1; fi
# Layar pembuka: buka seperti pengguna biasa dan rekam. Variannya bergantian tiap kali dibuka.
adb shell am force-stop id.my.philiaspace.philook
for n in 1 2 3 4 5; do
  adb shell screenrecord --time-limit 11 --size 540x1200 /sdcard/pembuka.mp4 & sleep 1.5
  adb shell am start -W -n id.my.philiaspace.philook/.MainActivity | grep -E 'TotalTime|LaunchState'; wait %1 2>/dev/null; sleep 1
  adb pull /sdcard/pembuka.mp4 layar/30-pembuka-$n.mp4 > /dev/null; adb shell am force-stop id.my.philiaspace.philook; sleep 1
done
adb logcat -d -s PhiLook:I | tail -20
grep -q '^OK (' layar/hasil.txt
