"""cek.py NAMA FOLDER_SNAPSHOT [--paket P] [--tahap2]: sama dengan banding-semua + banding-halus, 4 sekaligus, ringkas. Hasil: $WALLET_HASIL/cek-NAMA/ (bawaan /tmp/wallet-hasil)"""
import sys,os,glob,json,hashlib,subprocess as sp
from concurrent.futures import ThreadPoolExecutor as T
R=os.path.dirname(os.path.dirname(os.path.abspath(__file__)))+'/';S=os.environ.get('WALLET_HASIL','/tmp/wallet-hasil')+'/'
a=sys.argv[1:];t2='--tahap2' in a;p=a[a.index('--paket')+1] if '--paket' in a else ''
D=S+'cek-'+a[0];os.makedirs(D,exist_ok=True)
W={}
def sidik(*f):return hashlib.md5(b''.join(open(x,'rb').read() for x in f)).hexdigest()
ALAT=sidik(R+'alat/banding.py',R+'alat/banding-halus.py',R+'catatan/wilayah.tsv')
os.makedirs(S+'cek-cache',exist_ok=True)
for l in open(R+'catatan/wilayah.tsv'):
    k=l.rstrip('\n').split('|')
    if len(k)>1 and l[0]!='#':W[k[0]]=k[1].split(';')
def satu(f):
    n=os.path.basename(f)[:-4].split('_')[-1]
    if n.startswith('uji-'):return
    g=[q for x in(n,n[:-2] if n[-2:] in('-l','-d','-k','-t') else n) for q in(f'{R}gambar/{x}.webp',f'{R}gambar/baru/{x}.webp') if os.path.exists(q)]
    if not g:return (n,'TANPA GAMBAR','')
    o=f'{D}/{n}.png';h=[]
    if t2:
        for b in W.get(n) or W.get(os.path.basename(g[0])[:-5],[]):
            if b.strip():h+=['--hanya',b]
    c=S+'cek-cache/'+sidik(f,g[0])+ALAT[:8]+str(int(t2))
    if os.path.exists(c) and os.path.exists(o):return tuple(json.load(open(c)))
    h_=ukur(n,f,g,o,h);json.dump(h_,open(c,'w'));return h_
def ukur(n,f,g,o,h):
    r=sp.run(['python3',R+'alat/banding.py',f,g[0],o,*h],capture_output=True,text=True)
    if r.returncode==0:return (n,'LOLOS','')
    q=sp.run(['python3',R+'alat/banding-halus.py',o]+([] if t2 else ['--penuh']),capture_output=True,text=True)
    return (n,'HALUS' if q.returncode==0 else 'GAGAL',q.stdout.strip()[-150:]+' | '+r.stdout[:75])
F=[f for f in sorted(glob.glob(a[1]+'/*.png')) if not p or f'.{p}' in f or f'_{p}' in f]
with T(4) as e:H=[x for x in e.map(satu,F) if x]
c={k:sum(x[1]==k for x in H) for k in('LOLOS','HALUS','GAGAL','TANPA GAMBAR')};print(a[0],c)
for x in H:
    if x[1] in('GAGAL','TANPA GAMBAR'):print(' ',x[1],x[2] or x[0])
