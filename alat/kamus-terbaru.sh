#!/bin/bash
# Ganti bahan/aset/kamus dengan data terbaru yang sudah diterbitkan, supaya APK baru langsung membawa kamus terbaru.
# Tanpa internet atau tanpa data yang lebih baru, bahan yang ada di repo tetap dipakai.
set -euo pipefail
cd "$(dirname "$0")/.."
format=$(sed -nE 's/.*const val FORMAT = ([0-9]+).*/\1/p' inti/src/main/kotlin/id/my/philiaspace/philook/inti/Pembaruan.kt)
sementara=$(mktemp -d); trap 'find "$sementara" -type f -delete; rmdir "$sementara"' EXIT
if ! curl -fsSL --retry 3 "https://github.com/philiaspaceai/philook/releases/download/kamus/kamus-$format.txt" -o "$sementara/catatan"; then echo "Belum ada data kamus yang diterbitkan. Memakai yang ada di repo."; exit 0; fi
ambil() { sed -n "s/^$1=//p" "$sementara/catatan"; }
kini=$(jq -r '.revisi + "-" + .jlpt' bahan/aset/kamus/info.json); baru="$(ambil revisi)-$(ambil jlpt)"
if [ "$(printf '%s\n' "$kini" "$baru" | sort -V | tail -1)" = "$kini" ]; then echo "Kamus di repo sudah yang terbaru ($kini)."; exit 0; fi
curl -fsSL --retry 3 "$(ambil alamat)" -o "$sementara/kamus.zip"
echo "$(ambil sidik)  $sementara/kamus.zip" | sha256sum -c --quiet
unzip -qo "$sementara/kamus.zip" -d bahan/aset; echo "Kamus di APK ini: $baru (di repo: $kini)."
