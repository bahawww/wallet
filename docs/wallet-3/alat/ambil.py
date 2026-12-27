#!/usr/bin/env python3
"""Membongkar bundel/*.txt dan bundel-gambar/*.txt. Dari docs/wallet-3: python3 alat/ambil.py [tujuan]. Bawaan: folder di atas alat/.
Semua diperiksa dulu (utuh, jalur aman), baru ditulis. Sesudahnya melaporkan biner wajib yang belum ada atau rusak."""
import base64
import hashlib
import re
import sys
from pathlib import Path

HERE = Path(__file__).resolve().parent.parent
DEST = Path(sys.argv[1] if len(sys.argv) > 1 else HERE).resolve()
SAFE = re.compile(r"[A-Za-z0-9_+-][A-Za-z0-9._+-]*(/[A-Za-z0-9_+-][A-Za-z0-9._+-]*)*")


def place(name):
    path = DEST / name
    if not SAFE.fullmatch(name) or not path.resolve().is_relative_to(DEST) or path.is_symlink():
        sys.exit(f"DITOLAK, jalur keluar dari folder: {name!r}")
    return path


files, bundles = {}, sorted((HERE / "bundel").glob("*.txt")) + sorted((HERE / "bundel-gambar").glob("*.txt"))
if not bundles:
    sys.exit("bundel/*.txt tidak ada")
for b in bundles:
    raw = b.read_bytes().decode().rstrip("\n") + "\n"
    cut = raw.rfind("=== AKHIR ")
    end = raw[cut:].split() if cut >= 0 else []
    body = raw[:max(cut, 0)]
    if len(end) != 4 or hashlib.sha256(body.encode()).hexdigest() != end[3]:
        sys.exit(f"{b.name}: terpotong atau berubah, ambil lagi")
    parts = re.split(r"^=== (.+)\n", body, flags=re.M)[1:]
    if len(parts) // 2 != int(end[2]):
        sys.exit(f"{b.name}: jumlah berkas tidak cocok")
    for name, text in zip(parts[::2], parts[1::2]):
        b64 = name.startswith("b64:")
        files[place(name.removeprefix("b64:"))] = base64.b64decode(text) if b64 else text[:-1].encode()
for path, text in files.items():
    path.parent.mkdir(parents=True, exist_ok=True)
    if not path.exists() or path.read_bytes() != text:
        path.write_bytes(text)
print(f"{len(files)} berkas di {DEST}")

table = HERE / "bundel" / "biner.tsv"
if table.exists():
    for line in table.read_text().splitlines()[1:]:
        name, _, sha, need = line.split("\t")
        path = place(name)
        if path.exists() and hashlib.sha256(path.read_bytes()).hexdigest() != sha:
            print("RUSAK, ambil lagi:", name)
        elif need == "wajib" and not path.exists():
            print("BELUM ADA:", name)
