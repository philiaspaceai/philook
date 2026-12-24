#!/bin/bash
# Jalankan uji yang sudah terpasang di emulator. Kalau lebih dari 5 menit berarti macet: simpan layar, catatan, dan isi semua utasnya.
set -u; app=id.kamusjepang.philook; mkdir -p layar; adb logcat -c
timeout 300 adb shell am instrument -w -r $app.test/androidx.test.runner.AndroidJUnitRunner | tee layar/hasil.txt
if [ "${PIPESTATUS[0]}" = 124 ]; then
  echo "::error::Uji macet lebih dari 5 menit"; adb exec-out screencap -p > layar/macet-layar.png
  p=$(adb shell pidof $app | tr -d '\r'); echo "proses $p"; adb root; sleep 4; adb wait-for-device
  for n in 1 2; do adb shell kill -3 "$p"; sleep 4; done
  adb pull /data/anr layar/anr
  for f in $(ls -t layar/anr/* | head -1); do echo "== $f"; grep -E -A28 '^"(main|Instr:|Ucap|suara|baca-foto|UiAutomation|ThreadPoolForeg|JavaBridge|CameraX-)' "$f" | cut -c1-180 | head -260; done
  echo "== layar"; adb shell dumpsys window | grep -E "mCurrentFocus|mFocusedApp|Not Responding"
fi
adb logcat -d > layar/logcat.txt
