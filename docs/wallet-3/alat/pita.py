"""pita.py gambar.webp x0 x1 y0 y1 (dp): pita tinta di satu gambar"""
import sys,numpy as np
from PIL import Image
im=np.array(Image.open(sys.argv[1]).convert('L')).astype(int);x0,x1,y0,y1=[int(float(v)*1.5) for v in sys.argv[2:6]]
a=im[y0:y1,x0:x1];m=(a.max(1)-a.min(1))>60;r=[];s=None
for y,v in enumerate(list(m)+[0]):
    if v and s is None:s=y
    if not v and s is not None:r.append(f'{s+y0}-{y+y0}');s=None
print(*r)
