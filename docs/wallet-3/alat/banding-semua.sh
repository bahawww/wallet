#!/bin/bash
# banding-semua.sh FOLDER_SNAPSHOT [FOLDER_HASIL] [--paket NAMA] [--tahap2] [--abaikan x,y,w,h ...]
# Tiap snapshot KitShot (..._<nama gambar>.png) dibandingkan dengan gambar/<nama>.webp atau gambar/baru/<nama>.webp.
# Nama gambar tanpa -l/-d/-k (l-usap, akun-naik, tombol3-beranda) juga ketemu.
# --paket NAMA: hanya snapshot yang paket atau kelas ujinya diawali NAMA (kerangka, filter, BalanceForecast). Untuk folder yang dipakai beberapa pekerja.
# Snapshot bernama uji-... (tanpa gambar spec) dilewati.
# --tahap2: gambar yang ada di catatan/wilayah.tsv dibandingkan hanya kotaknya (lembar, menu, popup, toast di atas halaman kosong).
# Keluar 0 = semua LOLOS dan lengkap, 1 = ada yang GAGAL, 2 = perintah salah, 3 = LOLOS tetapi ada gambar atau snapshot tanpa pasangan.
D=$(cd "$(dirname "$0")/.." && pwd); S=$1; H=/tmp/banding; T=; U=; shift
case "$1" in ''|--*) ;; *) H=$1; shift;; esac
O=(); while [ $# -gt 0 ]; do if [ "$1" = --tahap2 ]; then T=1; elif [ "$1" = --paket ]; then U=$2; shift; else O+=("$1"); fi; shift; done
[ -d "$S" ] || { echo "GAGAL: folder $S tidak ada"; exit 2; }
cari(){ local x; for x in "$1" "${1%-[ldkt]}"; do for w in "$D/gambar/$x.webp" "$D/gambar/baru/$x.webp"; do [ -f "$w" ] && { m=$x; return 0; }; done; done; return 1; }
n=0; g=0; ada=; tanpa=; lama=0
for f in "$S"/*${U:+[._]${U}*_*}.png; do
  [ -e "$f" ] || break
  m=$(basename "$f" .png); m=${m##*_}; case "$m" in uji-*) continue;; esac
  if ! cari "$m"; then
    # snapshot 2.0 (PaparazziScreenshotTest) selalu punya sisi 1000 px
    if python3 -c 'import struct,sys;b=open(sys.argv[1],"rb").read(24);sys.exit(1000 not in struct.unpack(">II",b[16:24]))' "$f"; then lama=$((lama+1)); else tanpa="$tanpa $m"; fi; continue
  fi
  ada="$ada $m"; W=(); if [ -n "$T" ]; then for k in $(awk -F'|' -v n="$m" '$1==n{gsub(";"," ",$2);print $2}' "$D/catatan/wilayah.tsv"); do W+=(--hanya "$k"); done; fi
  n=$((n+1)); if r=$(python3 "$D/alat/banding.py" "$f" "$w" "$H/$m.png" ${W[@]+"${W[@]}"} ${O[@]+"${O[@]}"} 2>&1); then echo "$m: ${r%%$'\n'*}"; else g=$((g+1)); echo "$m: $r"; fi
done
[ $n -eq 0 ] && [ -z "$tanpa" ] && { echo "GAGAL: tidak ada snapshot KitShot di $S${U:+, paket $U}"; exit 2; }
k=0
[ -n "$tanpa" ] && { k=1; echo; echo "PERINGATAN, snapshot TANPA GAMBAR (tidak dibandingkan, periksa ejaan namanya):$tanpa"; }
belum=$(python3 "$D/alat/gambar-spec.py" --belum ${T:+--tahap2} ${U:+--paket} $ada) || { k=1; echo; echo "$belum"; }
[ $lama -gt 0 ] && echo "($lama snapshot 2.0 dilewati)"
echo; echo "$((n-g)) dari $n LOLOS$([ $k = 1 ] && echo ', BELUM LENGKAP: lihat PERINGATAN'). Lihat gambarnya di $H"
[ $g -gt 0 ] && exit 1; [ $k = 1 ] && exit 3; exit 0
