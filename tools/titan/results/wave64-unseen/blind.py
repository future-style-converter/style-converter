# blind.py <samples.json> <before dir> <after dir> <out dir> <key file> - one picture per sample: Chrome, then each phone in two versions, order shuffled.
import json,sys,random,os
from PIL import Image,ImageDraw,ImageFont
S,B,A,O,K=sys.argv[1:6]; os.makedirs(O,exist_ok=True); random.seed(sum(map(ord,S))*64)
s=json.load(open(S)); s=s if isinstance(s,list) else s['samples']
f=ImageFont.truetype('/System/Library/Fonts/Supplemental/Arial.ttf',20); key={}; listing=[]
w,h,g,t=390,600,12,30
for x in s:
    i=x['id']; key[i]={'ios':random.choice('PQ'),'android':random.choice('PQ')} # the letter that is the NEW one
    cols=[('Chrome',lambda n:f'{A}/chrome/{n}')]
    for p,name in(('ios','iPhone'),('android','Android')):
        for l in 'PQ': cols.append((f'{name} {l}',(lambda n,p=p,l=l:f'{A if key[i][p]==l else B}/{p}/{n}')))
    im=Image.new('RGB',(len(cols)*(w+g)+g,len(x['scrolls'])*(h+t+g)+g),(120,120,120)); d=ImageDraw.Draw(im)
    for r,sc in enumerate(x['scrolls']):
        for c,(n,path) in enumerate(cols):
            X=g+c*(w+g); Y=g+r*(h+t+g); d.text((X,Y+3),f'{n}  scrolled {sc}',fill=(255,255,255),font=f)
            q=path(f'{i}@{sc}.png')
            if os.path.exists(q): im.paste(Image.open(q).convert('RGB'),(X,Y+t))
            else: d.text((X,Y+60),'MISSING',fill=(255,0,0),font=f)
    im.save(f'{O}/{i}.png'); listing.append({k:x.get(k) for k in('id','title','category','shows','html','css','scrolls')})
json.dump(key,open(K,'w')); json.dump(listing,open(O+'/samples.json','w'),indent=1,ensure_ascii=False); print(len(listing),'sheets')
