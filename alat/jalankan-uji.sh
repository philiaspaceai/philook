#!/bin/bash
# Jalankan uji yang sudah terpasang di emulator. Kalau lewat batas waktu (bawaan 5 menit) berarti macet:
# selagi masih macet, simpan layar, catatan, dan isi semua utasnya, baru dihentikan.
# Kode keluar 1 berarti emulatornya sendiri yang mati, jadi perintah adb berikutnya akan menunggu selamanya.
set -u; app=id.kamusjepang.philook; batas=${BATAS:-300}; mkdir -p layar; adb root > /dev/null; sleep 3; adb wait-for-device; adb logcat -c
adb shell am instrument -w -r $app.test/androidx.test.runner.AndroidJUnitRunner > layar/hasil.txt & uji=$!
for ((i = 0; i < batas; i += 2)); do kill -0 $uji 2> /dev/null || break; sleep 2; done
if kill -0 $uji 2> /dev/null; then
  echo "::warning::Uji belum selesai setelah $batas detik"; adb exec-out screencap -p > layar/macet-layar.png
  p=$(adb shell pidof $app | tr -d '\r'); echo "proses $p"; for n in 1 2; do adb shell kill -3 "$p"; sleep 5; done; adb pull /data/anr layar/anr
  f=$(ls -t layar/anr/* | head -1); echo "== utas ($f)"; grep -E -A32 '^"(main|Instr: |suara|baca-foto|buka-kamus|UiAutomation|ThreadPoolForeg|TextToSpeech)' "$f" | grep -vE '^  \| ' | cut -c1-170 | head -260
  echo "== layar"; adb shell dumpsys window | grep -E "mCurrentFocus|mFocusedApp|Not Responding"; adb shell top -b -n 1 -m 8 | head -16
  echo "== catatan"; adb logcat -d --pid="$p" | tail -40 | cut -c1-220
  kill $uji; adb shell am force-stop $app; echo "MACET" >> layar/hasil.txt
fi
timeout 20 adb shell true || { cat layar/hasil.txt; echo "::error::Emulatornya mati di tengah uji (bukan aplikasinya)"; exit 1; }
adb logcat -d > layar/logcat.txt; cat layar/hasil.txt
