#!/usr/bin/env python3
"""Membuat bundel/wajib.txt (7 biner wajib) dan bundel-gambar/<spec>.txt (gambar satu spec), isi base64.
Jalankan sesudah bundel.py: python3 alat/bundel-gambar.py. Dibongkar oleh ambil.py. Bentuk: `=== b64:jalur`, isi, penutup `=== AKHIR jumlah sha256`."""
import base64, hashlib, importlib.util
from pathlib import Path
D = Path(__file__).resolve().parent.parent
MAX = 10_800_000
s = importlib.util.spec_from_file_location("gs", D / "alat/gambar-spec.py"); gs = importlib.util.module_from_spec(s); s.loader.exec_module(gs)

def tulis(path, files):
    body = "".join(f"=== b64:{f}\n{base64.b64encode((D / f).read_bytes()).decode()}\n" for f in files)
    path.write_text(f"{body}=== AKHIR {len(files)} {hashlib.sha256(body.encode()).hexdigest()}\n")
    return path.stat().st_size

wajib = [l.split("\t")[0] for l in (D / "bundel/biner.tsv").read_text().splitlines()[1:] if l.endswith("wajib")]
print("wajib.txt", len(wajib), tulis(D / "bundel/wajib.txt", wajib))
O = D / "bundel-gambar"; O.mkdir(exist_ok=True)
for f in O.glob("*.txt"): f.unlink()
H, _ = gs.sebut(); G = {}
for k, L in H.items(): G.setdefault(k.split()[0], []).extend(L)
sisa = sorted(set(gs.P) - {n for L in G.values() for n in L})
for n in sisa:  # tidak ada di baris "Gambar:"
    if n.startswith("widget-"): G.setdefault("widget", []).append(n)
    elif n.startswith("benda-"): G.setdefault("05b-benda-kertas", []).append(n)
    elif "/baru/tablet-" not in gs.P[n]: print("TIDAK IKUT:", n)  # gambar tablet 1x: hanya untuk halaman
for k, L in G.items():
    files = [str(Path(gs.P[n]).relative_to(D)) for n in dict.fromkeys(L)]
    if k == "07-tablet": files = [f for f in files if "/baru/" not in f]
    bagian, besar = [[]], 0
    for f in files:
        n = (D / f).stat().st_size * 4 // 3 + 200
        if besar + n > MAX: bagian.append([]); besar = 0
        bagian[-1].append(f); besar += n
    for i, b in enumerate(bagian):
        if b: print(k, len(b), tulis(O / (f"{k}.txt" if len(bagian) == 1 else f"{k}-{i + 1}.txt"), b))
