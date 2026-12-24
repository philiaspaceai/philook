#!/bin/bash
# Catat sambungan PhiLook ke penyedia font Google selama 12 detik pertama setelah dibuka. Harus kosong: kalau tersambung,
# Android ikut menutup PhiLook setiap kali layanan Google di HP itu memperbarui diri.
app=id.kamusjepang.philook; adb shell am force-stop $app; adb shell am start -n $app/.MainActivity > /dev/null
adb shell 'a=$(date +%s); n=0; while [ $(($(date +%s) - a)) -lt 12 ]; do dumpsys activity providers com.google.android.gms/.fonts.provider.FontsProvider | grep id.kamusjepang.philook; n=$((n+1)); done; echo "diperiksa $n kali" >&2' | tr -d '\r' | sed -E 's/^ *//; s/[0-9]+:id/id/; s/ \+[^ ]*$//' | sort | uniq -c
