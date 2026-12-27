#!/usr/bin/env python3
"""gambar-spec.py               periksa: tiap gambar punya satu baris di catatan/*-gambar.tsv, tiap baris punya gambar, wilayah.tsv cocok,
                             tiap nama di baris "Gambar:" ada, tiap gambar disebut spec. Keluar 1 kalau ada yang kurang.
gambar-spec.py --belum [--tahap2] [--paket] NAMA...   (--paket: tanpa gambar yang juga disebut spec lain)
                             gambar layar (atau kit) yang sama dengan NAMA tetapi belum punya snapshot. Dipakai banding-semua.sh.
Baris yang query-nya diawali "-", "widget.html", "pdf.html", layar HP di luar aplikasi (s=luar, s=terakhir), atau memuat nav=3 (tiga tombol),
dan gambar -mendatar- (tahap 6) bukan layar KitShot: tidak dibandingkan, dilihat dengan mata."""
import collections, glob, os, re, sys
D = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
P = {os.path.splitext(os.path.basename(f))[0]: f for f in glob.glob(D + '/gambar/*.webp') + glob.glob(D + '/gambar/baru/*.webp')}
baris = collections.defaultdict(list)
for f in sorted(glob.glob(D + '/catatan/*-gambar.tsv')):
    for l in open(f, encoding='utf-8'):
        if '|' in l and l[0] != '#':
            n, q = l.rstrip('\n').split('|', 1)
            baris[os.path.basename(n)].append((os.path.basename(f), n, q))
wil = {l.split('|')[0]: l.rstrip('\n').split('|')[1] for l in open(D + '/catatan/wilayah.tsv', encoding='utf-8') if '|' in l and l[0] != '#'}
layar = lambda n: not any(q.startswith(('-', 'widget.html', 'pdf.html', 's=luar', 's=terakhir')) or 'nav=3' in q or '-mendatar-' in n for _, _, q in baris[n])

def sebut():
    """berkas spec -> nama gambar di baris "Gambar", "-x-l/d" dilengkapi dari nama utuh sebelumnya."""
    H, mati = collections.defaultdict(list), []
    for f in sorted(glob.glob(D + '/[0-9]*.md') + glob.glob(D + '/layar/*.md') + [D + '/PEDOMAN.md']):
        k = os.path.basename(f)[:-3]
        for l in open(f, encoding='utf-8'):
            if not re.match(r'(\*\*)?Gambar\b.*?[:=]|Contoh benar', l): continue
            utuh = ''; K = k + ' ' + m[1] if (m := re.match(r'Gambar (\w+):', l)) else k  # "Gambar fitur:" = modul lain, ditagih sendiri
            l = re.sub(r'\{([^}]*)\}', lambda m: '@' + m[1].replace(',', '@') + '@', re.sub(r'gambar/|baru/|\.webp', '', l))
            for t in re.findall(r'-?[a-z0-9@]+(?:-[a-z0-9@]+)*(?:/[a-z](?![a-z0-9]))*', re.sub(r'\([^)]*\)', '', l)):
                t, *x = t.split('/')
                L = [t] if '@' not in t else [t.split('@')[0] + y for y in t.split('@')[1:-1]]
                L += [L[0][:-1] + y for y in x]
                for n in L:
                    if n[0] != '-':
                        if n in P: H[K].append(n); utuh = n
                        elif re.search(r'-[ldk]$', n): mati.append(f'{k}: {n}')
                    else:
                        b = re.sub(r'-[ldk]$', '', utuh).split('-')
                        c = next((c for i in range(len(b), 0, -1) if (c := '-'.join(b[:i]) + n) in P), None)
                        if c: H[K].append(c)
                        elif len(n) > 1: mati.append(f'{k}: {n} (sesudah {utuh})')
    return H, mati

def main(a):
    H, mati = sebut()
    if a[:1] == ['--belum']:
        dua = '--tahap2' in a; ada = {n for n in a[1:] if n[:2] != '--'}
        hitung = collections.Counter(n for L in H.values() for n in set(L)); buruk = 0
        for k, L in H.items():
            if not any(n in ada and hitung[n] == 1 for n in L): continue
            K = [n for n in dict.fromkeys(L) if n not in ada and layar(n) and not ('--paket' in a and hitung[n] > 1)]
            nanti = [n for n in K if dua and n not in wil and not n.startswith('kom-')]
            K = [n for n in K if n not in nanti]
            if K: buruk = 1; print(f'PERINGATAN, gambar spec {k} BELUM PUNYA SNAPSHOT: ' + ' '.join(K))
            if nanti: print(f'({k}, menunggu layarnya di tahap 3 dan 4: ' + ' '.join(nanti) + ')')
        return buruk
    semua = {n for L in H.values() for n in L}
    G = [('gambar tanpa baris di catatan/*-gambar.tsv', sorted(n for n in P if n not in baris)),
         ('baris tanpa gambar', sorted(n for n in baris if n not in P)),
         ('gambar dengan lebih dari satu baris', sorted(f'{n} ({", ".join(b[0] for b in v)})' for n, v in baris.items() if len(v) > 1)),
         ('folder di baris tidak sama dengan letak gambar', sorted(n for n, v in baris.items() if n in P and ('/baru/' in P[n]) != v[0][1].startswith('baru/'))),
         ('wilayah.tsv tanpa gambar', sorted(n for n in wil if n not in P)),
         ('disebut spec, gambarnya tidak ada', mati),
         ('gambar yang tidak disebut baris "Gambar" mana pun', sorted(n for n in P if n not in semua and layar(n)))]
    for t, L in G:
        if L: print(f'{t} ({len(L)}): ' + ', '.join(L))
    ok = not any(L for _, L in G)
    print('LENGKAP:' if ok else 'BELUM:', len(P), 'gambar,', len(baris), 'baris,', len(wil), 'wilayah')
    return 0 if ok else 1

if __name__ == '__main__': sys.exit(main(sys.argv[1:]))
