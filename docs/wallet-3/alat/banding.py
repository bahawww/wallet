#!/usr/bin/env python3
"""banding.py SNAPSHOT GAMBAR_SPEC HASIL.png [--hanya x,y,w,h[,r] ...] [--abaikan x,y,w,h ...]   (dp; butuh Pillow)
Membandingkan snapshot KitShot (tanpa bar sistem, lebar dp sama) dengan gambar spec.
--hanya: hanya kotak itu yang diperiksa, r = radius sudutnya. Persennya terhadap kotak, bukan seluruh gambar.
Hasil: kiri spec, tengah aplikasi, kanan beda (merah). LOLOS kalau letak dan warna dalam toleransi.
Keluar 0 = LOLOS, 1 = GAGAL, 2 = berkas atau perintah salah."""
import os,sys
from PIL import Image, ImageChops as C, ImageDraw, ImageFilter
a=sys.argv[1:];skip=[];hanya=[]
def salah(t):print(t);sys.exit(2)
for o,L,k in(('--abaikan',skip,(4,)),('--hanya',hanya,(4,5))):
    while o in a:
        i=a.index(o)
        try:v=[float(t) for t in a[i+1].split(',')]
        except(IndexError,ValueError):salah(__doc__)
        if len(v) not in k or min(v[2:4])<=0:salah(__doc__)
        L.append(v);del a[i:i+2]
if len(a)!=3:salah(__doc__)
try:app,spec=(Image.open(p).convert('RGB') for p in a[:2])
except OSError as e:salah(f'GAGAL: {e}')
w,h=spec.size;galat=[]
S=1.5 # gambar spec selalu 1,5 px per dp
if app.width!=w:
    if abs(app.width/w-1)>.02:galat.append(f'lebar aplikasi {app.width/S:.0f} dp, spec {w/S:.0f} dp: samakan KitFrame')
    if app.height==1000 or app.width==1000:galat.append(f'gambar dikecilkan ke {app.width}x{app.height}: pakai KitShot (useDeviceResolution)')
    app=app.resize((w,round(app.height*w/app.width)),Image.LANCZOS)
if abs(app.height-h)>3:galat.append(f'tinggi aplikasi {app.height/S:.0f} dp, spec {h/S:.0f} dp: samakan KitFrame atau height')
if app.height<h:o=Image.new('RGB',(w,h),(255,0,255));o.paste(app,(0,0));app=o
app=app.crop((0,0,w,h))
# bar status, garis gestur, dan sudut layar bukan milik aplikasi
mask=Image.new('L',(w,h),255);d=ImageDraw.Draw(mask);d.rectangle((0,0,w,44*S),fill=0);d.rectangle((0,h-18*S,w,h),fill=0)
c=46*S
for x in(0,w-c):d.rectangle((x,h-c,x+c,h),fill=0)
for x,y,ww,hh in skip:d.rectangle((x*S,y*S,(x+ww)*S,(y+hh)*S),fill=0)
if hanya: # tepi kotak 2 dp ke dalam: tepinya boleh bergeser dan bercampur dengan latar yang boleh beda
    m=Image.new('L',(w,h),0);dm=ImageDraw.Draw(m)
    for x,y,ww,hh,*q in hanya:dm.rounded_rectangle(((x+2)*S,(y+2)*S,(x+ww-2)*S-1,(y+hh-2)*S-1),max(0,(q or[0])[0]-2)*S,fill=255)
    mask=C.multiply(mask,m)
N=mask.histogram()[255] if hanya else w*h
if N<100:salah('GAGAL: kotak --hanya di luar gambar atau di daerah yang tidak diperiksa')
def puncak(q):
    r,g,b=q.split();return C.lighter(C.lighter(r,g),b)
# geser yang diizinkan: 1 dp mendatar, 2 dp tegak. Beda = yang tetap beda setelah dicari di sekitarnya, dari dua arah:
# yang ada di aplikasi tapi tidak di spec, dan yang ada di spec tapi hilang di aplikasi.
def sisa(p,q):
    best=None
    for dx in(-2,-1,0,1,2):
        for dy in(-3,-2,-1,0,1,2,3):
            v=puncak(C.difference(p,C.offset(q,dx,dy)));best=v if best is None else C.darker(best,v)
    return best
lebih=C.multiply(sisa(app,spec),mask);hilang=C.multiply(sisa(spec,app),mask);best=C.lighter(lebih,hilang)
def bagian(im):return im.histogram()[255]*100/N
hard=best.point(lambda v:255 if v>48 else 0)          # bentuk, teks, ikon
# bidang warna: hanya tempat yang rata di kedua gambar, jadi cara menghaluskan tepi huruf tidak ikut dihitung
def rata(im,k=5,n=3):
    if n:im=im.filter(ImageFilter.MedianFilter(n))
    return puncak(C.difference(im.filter(ImageFilter.MaxFilter(k)),im.filter(ImageFilter.MinFilter(k)))).point(lambda v:255 if v<=6 else 0)
flat=C.multiply(C.multiply(rata(app),rata(spec)),mask)
beda=C.multiply(puncak(C.difference(app.filter(ImageFilter.BoxBlur(2)),spec.filter(ImageFilter.BoxBlur(2)))),flat)
soft=beda.point(lambda v:255 if v>3 else 0)
area=beda.point(lambda v:255 if v>8 else 0)           # ubin, kartu, atau latar yang tidak seharusnya ada atau hilang
# garis tipis (pemisah, tepi kartu, garis kiri): beda kecil yang menerus 43 dp ke satu arah, di tempat yang polos di gambar satunya
tipis=C.lighter(C.multiply(lebih,rata(spec,9,0)),C.multiply(hilang,rata(app,9,0))).point(lambda v:255 if v>12 else 0)
def menerus(im,ax,ay):
    for i in range(6):
        g=1<<i;q=C.offset(im,-g*ax,-g*ay);k=ImageDraw.Draw(q)
        k.rectangle((w-g,0,w,h) if ax else (0,h-g,w,h),fill=0);im=C.darker(im,q)
    return im
garis=C.lighter(menerus(tipis,1,0),menerus(tipis,0,1))
ph=bagian(hard);ps=bagian(soft)
# kotak 24 dp (saling menindih) paling beda, supaya tahu harus lihat di mana
g=round(24*S)
def kotak(im,batas):
    L=[]
    for y in range(0,h-g//2,g//2):
        for x in range(0,w-g//2,g//2):
            v=im.crop((x,y,min(x+g,w),min(y+g,h)));p=v.histogram()[255]/(v.width*v.height)
            if p>batas:L.append((p,x/S,y/S))
    return sorted(L,reverse=True)
cell=kotak(hard,.04);warna=kotak(area,.5);baris=garis.getbbox()
red=Image.composite(Image.new('RGB',(w,h),(230,0,40)),Image.blend(app,Image.new('RGB',(w,h),'white'),.7),C.lighter(C.lighter(hard,area),tipis if baris else hard))
X=[max(0,round((min(b[0] for b in hanya)-16)*S)),max(0,round((min(b[1] for b in hanya)-16)*S)),min(w,round((max(b[0]+b[2] for b in hanya)+16)*S)),min(h,round((max(b[1]+b[3] for b in hanya)+16)*S))] if hanya else [0,0,w,h]
lw=X[2]-X[0];o=Image.new('RGB',(lw*3+40,X[3]-X[1]),(128,128,132))
for i,im in enumerate((spec,app,red)):o.paste(im.crop(X),(i*(lw+20),0))
os.makedirs(os.path.dirname(a[2]) or '.',exist_ok=True);o.save(a[2])
ok=not galat and ph<=1.0 and ps<=6.0 and not cell and not warna and not baris
print(f'{"LOLOS" if ok else "GAGAL"}: bentuk {ph:.2f}% (maks 1), warna {ps:.2f}% (maks 6), kotak beda {len(cell)}, kotak warna {len(warna)}, garis {"ada" if baris else "tidak"} (maks 0)')
for t in galat:print('  '+t)
def lihat(nama,L):
    dekat=[]
    for p,x,y in L:
        if all(abs(x-u)>24 or abs(y-v)>24 for u,v in dekat):
            dekat.append((x,y));print(f'  {nama} di x {x:.0f} y {y:.0f} dp ({p*100:.0f}%)')
        if len(dekat)==6:break
lihat('bentuk',cell);lihat('warna',warna)
if baris:print(f'  garis di sekitar x {baris[0]/S:.0f} y {baris[1]/S:.0f} sampai y {baris[3]/S:.0f} dp')
sys.exit(0 if ok else 1)
