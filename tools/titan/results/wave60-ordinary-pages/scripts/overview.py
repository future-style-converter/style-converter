# overview.py <sheets dir> <out.png> <height> <page=title>... — pages below one another, four platforms beside one another, with readable headings.
import sys
from PIL import Image,ImageDraw,ImageFont
src,out,H=sys.argv[1],sys.argv[2],int(sys.argv[3]); f=ImageFont.truetype('/System/Library/Fonts/Helvetica.ttc',26); rows=[]
for a in sys.argv[4:]:
    n,t=a.split('='); im=Image.open(f'{src}/{n}.png').convert('RGB'); rows.append((t,im.crop((0,16,im.width,min(im.height,16+H)))))
W=max(i.width for _,i in rows); c=Image.new('RGB',(W,sum(i.height+64 for _,i in rows)),(255,255,255)); d=ImageDraw.Draw(c); y=0
for t,i in rows:
    for k,p in enumerate(('Chrome (goal)','Web','iPhone','Android')): d.text((k*398+8,y+18),(t+': ' if k==0 else '')+p,fill=(20,30,60),font=f)
    c.paste(i,(0,y+56)); y+=i.height+64
c.save(out); print(c.size)
