#!/bin/bash
# Ulangi uji dari keadaan baru dipasang sebanyak $KALI, untuk memburu masalah yang hanya kadang-kadang muncul. Bukti tiap kegagalan ada di layar-<putaran>.
set -u; app=id.kamusjepang.philook; gagal=0; adb shell settings put global hide_error_dialogs 1; adb shell input keyevent KEYCODE_HOME; sleep 15
if [ -d apk-lama ]; then
  for v in apk-lama apk; do adb uninstall $app > /dev/null 2>&1; adb install $v/debug/app-debug.apk; for n in 1 2 3; do echo "== $v, buka ke-$n"; bash alat/cek-penyedia.sh; done; done; adb uninstall $app
fi
adb install -r apk/debug/app-debug.apk; adb install -r apk/androidTest/debug/app-debug-androidTest.apk
for n in $(seq 1 "$KALI"); do
  adb shell pm clear $app > /dev/null; bash alat/jalankan-uji.sh > keluaran.txt 2>&1 || { cat keluaran.txt; exit 1; }; grep -E '^Time:|^OK|^MACET|^FAILURES|shortMsg' keluaran.txt | sed "s/^/putaran $n: /"
  if ! grep -q '^OK (' layar/hasil.txt; then gagal=1; cat keluaran.txt; adb pull /sdcard/Android/data/$app/files/layar/. layar/ > /dev/null; mv layar "layar-$n"; fi
done
exit $gagal
