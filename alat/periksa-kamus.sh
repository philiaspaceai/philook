#!/bin/bash
# Setelah uji pembaruan: buka aplikasinya dari awal dua kali. Kamus unduhannya harus dipakai lagi, bukan kembali ke bawaan.
for n in 1 2; do
  adb shell am force-stop id.my.philiaspace.philook; adb logcat -c; adb shell am start -W -n id.my.philiaspace.philook/.MainActivity | grep TotalTime
  for _ in $(seq 20); do catatan=$(adb logcat -d -s PhiLook:I | grep 'dibuka dalam'); [ -n "$catatan" ] && break; sleep 1; done
  echo "${catatan##*: }"; grep -q 'kamus 2099\.1\.2\.0 dibuka' <<< "$catatan" || { echo "Kamus unduhan tidak dipakai setelah aplikasi dibuka lagi."; exit 1; }
done
