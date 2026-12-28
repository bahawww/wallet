"""ukur.py hasil.png x0 x1 [y0 y1] (dp): baris tinta per pita, spec lawan aplikasi (px 1,5)"""
import sys,numpy as np
from PIL import Image
im=np.array(Image.open(sys.argv[1]).convert('L')).astype(int);lw=(im.shape[1]-40)//3
x0,x1=[int(float(v)*1.5) for v in sys.argv[2:4]];y0,y1=[int(float(v)*1.5) for v in (sys.argv[4:6] or (0,im.shape[0]/1.5))]
for n,o in(('spec',0),('app ',lw+20)):
    a=im[y0:y1,o+x0:o+x1];m=(a.max(1)-a.min(1))>60;r=[];s=None
    for y,v in enumerate(list(m)+[0]):
        if v and s is None:s=y
        if not v and s is not None:r.append(f'{s+y0}-{y+y0}');s=None
    print(n,*r)
