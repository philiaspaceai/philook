#!/bin/bash
# Ulangi uji dari keadaan baru dipasang sampai gagal atau sampai $KALI kali, untuk memburu masalah yang hanya kadang-kadang muncul.
set -u; app=id.kamusjepang.philook; adb shell settings put global hide_error_dialogs 1; adb shell input keyevent KEYCODE_HOME; sleep 15
adb install -r apk/debug/app-debug.apk; adb install -r apk/androidTest/debug/app-debug-androidTest.apk
for n in $(seq 1 "$KALI"); do
  adb shell pm clear $app > /dev/null; bash alat/jalankan-uji.sh > keluaran.txt 2>&1; grep -E '^Time:|^OK|^MACET|^FAILURES' keluaran.txt | sed "s/^/putaran $n: /"
  if ! grep -q '^OK (' layar/hasil.txt; then cat keluaran.txt; adb pull /sdcard/Android/data/$app/files/layar/. layar/ > /dev/null; [ -n "${PERIKSA_PEREKAM:-}" ] && grep -q '^"main"' keluaran.txt && echo "perekam bekerja" && exit 0; exit 1; fi
done
[ -z "${PERIKSA_PEREKAM:-}" ]
