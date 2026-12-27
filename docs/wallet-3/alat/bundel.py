#!/usr/bin/env python3
"""Membuat bundel/{kode,aset,spec}*.txt dan bundel/biner.tsv dari paket ini. Jalankan: python3 alat/bundel.py [folder paket]
Bentuk: baris `=== jalur`, lalu isi berkas ditambah satu baris baru. Penutup: `=== AKHIR jumlah sha256`."""
import hashlib
import sys
from pathlib import Path

ROOT = Path(sys.argv[1] if len(sys.argv) > 1 else Path(__file__).resolve().parent.parent)
OUT = ROOT / "bundel"
MAX = 900_000
TEXT = {".kt", ".xml", ".md", ".tsv", ".yml", ".sh", ".py", ".txt"}
BINARY = {".png", ".webp", ".ttf"}
NEEDED = ("aset",)  # biner di sini wajib, gambar tidak


def group(p):
    top = p.parts[0]
    if top in ("kode", "aset"):
        return "kode" if top == "kode" or p.parts[1] == "kode" else "aset"
    if top in ("layar", "teks", "alat") or len(p.parts) == 1:
        return "spec"
    return "spec" if top == "catatan" and (p.name.endswith("-gambar.tsv") or p.name == "wilayah.tsv") else None


def pack(parts):
    body = "".join(f"=== {name}\n{text}\n" for name, text in parts)
    return f"{body}=== AKHIR {len(parts)} {hashlib.sha256(body.encode()).hexdigest()}\n"


groups, binary, odd = {"kode": [], "aset": [], "spec": []}, [], []
for f in sorted(ROOT.rglob("*")):
    p = f.relative_to(ROOT)
    if not f.is_file() or p.parts[0] in ("bundel", "bundel-gambar", "ringkas") or p.name == "index.html" or any(x.startswith(("__", ".")) for x in p.parts):
        continue
    if f.suffix in BINARY:
        need = "wajib" if p.parts[0] in NEEDED else "opsional"
        binary.append(f"{p.as_posix()}\t{f.stat().st_size}\t{hashlib.sha256(f.read_bytes()).hexdigest()}\t{need}\n")
    elif f.suffix in TEXT and group(p):
        text = f.read_bytes().decode()
        if "\r" in text or any(l.startswith("=== ") for l in text.split("\n")):
            sys.exit(f"{p}: ada baris '=== ' atau CR, tidak bisa dibundel")
        groups[group(p)].append((p.as_posix(), text))
    elif group(p):
        odd.append(p.as_posix())

OUT.mkdir(exist_ok=True)
for old in OUT.iterdir():
    if old.suffix == ".txt" or old.name == "biner.tsv":
        old.unlink()
for name, files in groups.items():
    chunks, size = [[]], 0
    for item in files:
        n = len(f"=== {item[0]}\n{item[1]}\n".encode())
        if n > MAX - 200:
            sys.exit(f"{item[0]}: lebih besar dari satu bundel")
        if size + n > MAX - 200:
            chunks.append([])
            size = 0
        chunks[-1].append(item)
        size += n
    for i, chunk in enumerate(chunks):
        path = OUT / (f"{name}.txt" if len(chunks) == 1 else f"{name}-{i + 1}.txt")
        path.write_bytes(pack(chunk).encode())
        print(f"{path.name}: {len(chunk)} berkas, {path.stat().st_size} B")
(OUT / "biner.tsv").write_text("jalur\tukuran\tsha256\tperlu\n" + "".join(binary))
print(f"biner.tsv: {len(binary)} berkas")
if odd:
    print("Tidak ikut:", *odd)
