# pagesheet.py <out dir> <tree> <run id> <ios cap dir|-> <android cap dir|-> [stem...] — per page one picture: Chrome | web | iPhone | Android,
# and a table of how many pixels differ clearly (more than 48 of 255) from Chrome, plus the height of each picture.
import sys,os,json,glob
from PIL import Image,ImageDraw
import numpy as np
out,tree,run,ios,droid=sys.argv[1:6]; S=os.path.dirname(os.path.abspath(__file__)); os.makedirs(out,exist_ok=True)
stems=sys.argv[6:] or open(S+'/pages-stems.txt').read().split()
sec=f'{tree}/tools/titan/runs/{run}/sections/ordinary-pages'; man=json.load(open(sec+'/manifest.json'))['wpt']['results'] if os.path.exists(sec+'/manifest.json') else {}
def load(p):
    im=Image.open(p).convert('RGBA'); return Image.alpha_composite(Image.new('RGBA',im.size,(255,)*4),im).convert('RGB')
def pad(im,s): c=Image.new('RGB',s,(255,255,255)); c.paste(im); return np.asarray(c).astype('int16')
def find(d,st):
    if d=='-': return None
    g=glob.glob(f'{d}/**/{glob.escape(st)}.png',recursive=True); return load(g[0]) if g else None
rows=[]
for st in stems:
    t='css/ordinary-pages/'+st.split('__')[-1]+'.html'; r=man.get(t)
    if not r: print(st,'not in the manifest'); continue
    p=r['browserRef']['path']; ref=load(p if os.path.isabs(p) else f'{tree}/{p}')
    pics=[('Chrome',ref),('web',find(sec+'/screenshots',st)),('iPhone',find(ios,st)),('Android',find(droid,st))]
    line=[st.split('__')[-1],ref.height]
    for n,im in pics[1:]:
        if im is None: line.append('-'); continue
        s=(max(ref.width,im.width),max(ref.height,im.height)); A=np.abs(pad(im,s)-pad(ref,s)).max(2)>48; d=A[16:max(17,s[1]-16),16:s[0]-16].sum(); line.append(f'{100*d/((s[0]-32)*(s[1]-32)):.1f}% h{im.height}')
    rows.append(line); show=[(n,i) for n,i in pics if i is not None]
    W=sum(i.width+8 for _,i in show); H=max(i.height for _,i in show)+16; c=Image.new('RGB',(W,H),(210,214,226)); d=ImageDraw.Draw(c); x=0
    for n,i in show: d.text((x+3,2),n,fill=(0,0,0)); c.paste(i,(x,16)); x+=i.width+8
    c.save(f'{out}/{st.split("__")[-1]}.png')
with open(out+'/table.txt','w') as f:
    for l in [['page','height','web','iPhone','Android']]+rows:
        s=f'{l[0]:<34}{l[1]!s:>7}'+''.join(f'{str(v):>17}' for v in l[2:]); print(s); f.write(s+'\n')
