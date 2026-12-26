#!/bin/bash
# Rakit data kamus dari rilis Jitendex JP-ID, JLPT, JMnedict JP-ID, dan KANJIDIC JP-ID terbaru, lalu bungkus menjadi pembaruan yang bisa diunduh aplikasi.
#   alat/kamus-baru.sh <folder berisi node_modules/budoux> <program impor> <folder hasil>
# Hasil: aset/ (pengganti isi bahan/aset), kamus-<format>-<edisi>.zip, dan catatannya kamus-<format>.txt yang dibaca aplikasi.
set -euo pipefail
akar=$(cd "$(dirname "$0")/.." && pwd); budoux=$(realpath "$1"); impor=$(realpath "$2"); mkdir -p "$3"; hasil=$(realpath "$3")
format=$(sed -nE 's/.*const val FORMAT = ([0-9]+).*/\1/p' "$akar/inti/src/main/kotlin/id/my/philiaspace/philook/inti/Pembaruan.kt")

mkdir -p "$hasil/rakit" "$hasil/aset/kamus" "$hasil/aset/gambar"
node "$akar/alat/nama.mjs" "$hasil/aset/nama"
node --no-warnings "$akar/alat/rakit.mjs" "$hasil/rakit/kamus.db" "$hasil/aset/gambar"
BUDOUX="$budoux" node --no-warnings "$akar/alat/data.mjs" "$hasil/rakit/kamus.db" "$hasil/rakit"
(cd "$hasil/rakit/banku" && zip -q -r ../banku.zip .); "$impor" "$hasil/rakit/banku.zip" "$hasil/rakit/mesin"
node "$akar/alat/kanji.mjs" "$hasil/rakit"
cp "$hasil/rakit"/*.bin "$hasil/rakit/info.json" "$hasil/rakit/mesin/philook"/{blobs.bin,hash.table,bloom.filter} "$hasil/aset/kamus/"
cp "$hasil/rakit/mesin/philook/index.json" "$hasil/aset/kamus/mesin.json"

# Data yang tiba-tiba menyusut hampir pasti rusak.
isi() { jq -r ".$2" "$1/kamus/info.json"; }
lama=$(isi "$akar/bahan/aset" halaman); baru=$(isi "$hasil/aset" halaman); echo "Halaman kata: $lama -> $baru"
if [ "$baru" -lt $((lama * 98 / 100)) ]; then echo "::error::Jumlah kata turun dari $lama ke $baru, jadi datanya tidak diterbitkan."; exit 1; fi

namaLama=$(jq -r .nama "$akar/bahan/aset/nama/info.json"); namaBaru=$(jq -r .nama "$hasil/aset/nama/info.json"); echo "Nama: $namaLama -> $namaBaru"
if [ "$namaBaru" -lt $((namaLama * 98 / 100)) ]; then echo "::error::Jumlah nama turun dari $namaLama ke $namaBaru, jadi datanya tidak diterbitkan."; exit 1; fi

revisi=$(isi "$hasil/aset" revisi); jlpt=$(isi "$hasil/aset" jlpt); nama="kamus-$format-$revisi-$jlpt.zip"
(cd "$hasil/aset" && find kamus gambar nama -type f | LC_ALL=C sort | zip -q -9 -X "$hasil/$nama" -@)
cat > "$hasil/kamus-$format.txt" <<ISI
revisi=$revisi
jlpt=$jlpt
ukuran=$(stat -c %s "$hasil/$nama")
bentang=$(du -sb --apparent-size "$hasil/aset" | cut -f1)
sidik=$(sha256sum "$hasil/$nama" | cut -d' ' -f1)
alamat=https://github.com/philiaspaceai/philook/releases/download/kamus/$nama
ISI
cat "$hasil/kamus-$format.txt"
