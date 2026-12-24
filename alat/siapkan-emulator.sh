#!/bin/bash
# Tunggu emulator yang baru menyala sampai tenang. Sekitar 40 detik setelah menyala, layanan Google di dalamnya memulai ulang diri,
# dan Android ikut menutup semua aplikasi ber-WebView yang sedang terbuka (WebView menyambung ke penyedia font Google).
adb shell settings put global hide_error_dialogs 1; lama=; tenang=0
for i in $(seq 1 48); do
  p=$(timeout 10 adb shell pidof com.google.android.gms.persistent | tr -d '\r'); if [ "$p" = "$lama" ]; then tenang=$((tenang + 5)); else echo "layanan Google: ${lama:-belum ada} -> ${p:-mati}"; tenang=0; lama=$p; fi
  [ $tenang -ge 60 ] && break; sleep 5
done; echo "layanan Google tenang $tenang detik"
