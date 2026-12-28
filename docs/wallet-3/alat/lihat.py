import sys
from PIL import Image
# lihat.py hasil.png keluar.png x,y,w,h ... (dp)
im=Image.open(sys.argv[1]);lw=(im.width-40)//3;S=1.5;rows=[]
for b in sys.argv[3:]:
    x,y,w,h=[int(float(v)*S) for v in b.split(',')]
    r=Image.new('RGB',(w*3+20,h),(128,128,132))
    for i in range(3): r.paste(im.crop((i*(lw+20)+x,y,min(i*(lw+20)+x+w,i*(lw+20)+lw),y+h)),(i*(w+10),0))
    rows.append(r.resize((r.width*2,r.height*2),0))
o=Image.new('RGB',(max(r.width for r in rows),sum(r.height+12 for r in rows)),(128,128,132));y=0
for r in rows:o.paste(r,(0,y));y+=r.height+12
o.save(sys.argv[2]);print(o.size)
