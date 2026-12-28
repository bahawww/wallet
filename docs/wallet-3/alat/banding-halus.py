#!/usr/bin/env python3
"""banding-halus.py HASIL_BANDING.png...   Pelengkap banding.py, BUKAN penggantinya. Dibuat pemimpin, bukan bagian paket desain.
Batas sama dengan banding.py (geser 1 dp mendatar, 2 dp tegak, beda 48, kotak 4%), tetapi geserannya juga dicoba tiap
seperempat piksel: Chrome menggambar ikon dan huruf di pecahan piksel, Compose di piksel bulat.
Masukan = gambar yang ditulis banding.py. Nama yang ada di catatan/wilayah.tsv: hanya kotaknya (sama dengan --tahap2), kecuali --penuh."""
import os,sys,numpy as np
from PIL import Image,ImageChops,ImageDraw
def geser(a,fx,fy):
    ix,iy=int(np.floor(fx)),int(np.floor(fy));u,v=fx-ix,fy-iy
    r=lambda x,y:np.roll(a,(y,x),(0,1))
    return (1-u)*(1-v)*r(ix,iy)+u*(1-v)*r(ix+1,iy)+(1-u)*v*r(ix,iy+1)+u*v*r(ix+1,iy+1)
def bulat(p,q):
    b=np.full(p.shape[:2],255,np.int16);H,W=b.shape;p=p.astype(np.int16);q=np.pad(q.astype(np.int16),((3,3),(2,2),(0,0)),'edge')
    for fx in range(-2,3):
        for fy in range(-3,4):np.minimum(b,np.abs(p-q[3-fy:3-fy+H,2-fx:2-fx+W]).max(2),out=b)
    return b.astype(np.float32)
def pecah(p,q,b,sel):
    """Geseran seperempat piksel, hanya di petak 36 px yang memuat sel (18 px) dari kotak yang gagal."""
    T=36;P=6
    for y in range(0,b.shape[0],T):
        for x in range(0,b.shape[1],T):
            if not sel[y//18:y//18+2,x//18:x//18+2].any():continue
            t=b[y:y+T,x:x+T];y0,x0=max(0,y-P),max(0,x-P);pp,qq=p[y0:y+T+P,x0:x+T+P],q[y0:y+T+P,x0:x+T+P]
            for fx in np.arange(-2,2.01,.25):
                for fy in np.arange(-3,3.01,.25):
                    np.minimum(t,np.abs(pp-geser(qq,fx,fy)).max(2)[y-y0:y-y0+T,x-x0:x-x0+T],out=t)
def kotak_beda(b,m):
    k=(b>48)&m;h,w=k.shape;g=36
    return [(q,x,y) for y in range(0,h-18,18) for x in range(0,w-18,18) if (q:=k[y:y+g,x:x+g].mean())>.04]
gagal=0
D=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','catatan','wilayah.tsv');W={}
if '--penuh' not in sys.argv and os.path.exists(D):
    for l in open(D):
        k=l.rstrip('\n').split('|')
        if len(k)>1 and not l.startswith('#'):W.setdefault(k[0].strip(),[]).extend([float(v) for v in b.split(',')] for b in k[1].split(';') if b.strip())
for f in [a for a in sys.argv[1:] if a!='--penuh']:
    im=np.asarray(Image.open(f).convert('RGB'),np.float32);w=(im.shape[1]-40)//3;h=im.shape[0]
    s,a=im[:,:w],im[:,w+20:2*w+20];S=1.5
    n=os.path.basename(f)[:-4];kotak=W.get(n)
    X=Y=0;W0,H0=w,h
    if kotak:
        X=max(0,round((min(k[0] for k in kotak)-16)*S));Y=max(0,round((min(k[1] for k in kotak)-16)*S))
        G=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','gambar')
        g=[q for q in (f'{G}/{n}.webp',f'{G}/baru/{n}.webp') if os.path.exists(q)]
        if not g:sys.exit(f'GAGAL: gambar spec {n} tidak ada')
        W0,H0=Image.open(g[0]).size
    # bar status, garis gestur, dan sudut layar, sama dengan banding.py
    m=Image.new('L',(W0,H0),1);d=ImageDraw.Draw(m);c=46*S
    d.rectangle((0,0,W0,44*S),fill=0);d.rectangle((0,H0-18*S,W0,H0),fill=0)
    for x in(0,W0-c):d.rectangle((x,H0-c,x+c,H0),fill=0)
    if kotak:
        k2=Image.new('L',(W0,H0),0);d=ImageDraw.Draw(k2)
        for x,y,ww,hh,*r in kotak:d.rounded_rectangle(((x+2)*S,(y+2)*S,(x+ww-2)*S-1,(y+hh-2)*S-1),max(0,(r or [0])[0]-2)*S,fill=1)
        m=ImageChops.multiply(m.point(lambda v:v*255),k2.point(lambda v:v*255)).point(lambda v:v//255).crop((X,Y,X+w,Y+h))
    m=np.asarray(m)>0;b1,b2=bulat(a,s),bulat(s,a);L=kotak_beda(np.maximum(b1,b2),m)
    if L:
        sel=np.zeros((h//18+3,w//18+3),bool)
        for _,x,y in L:sel[y//18:y//18+2,x//18:x//18+2]=True
        pecah(a,s,b1,sel);pecah(s,a,b2,sel);L=kotak_beda(np.maximum(b1,b2),m)
    L=[(round(q*100),round((x+X)/S),round((y+Y)/S)) for q,x,y in L]
    gagal+=bool(L);print(f.split('/')[-1],'GAGAL' if L else 'LOLOS-HALUS',len(L),sorted(L,reverse=True)[:6])
sys.exit(gagal>0)
