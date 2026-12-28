# galcut.py <out.png> <tree> <run> <ios> <android> <property...> — per sample a row: Chrome without | Chrome with | web | iPhone | Android
import sys,json,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__))); import gallery as g
from PIL import Image,ImageDraw,ImageFont
import glob
out,tree,run,ios,droid=sys.argv[1:6]; want=sys.argv[6:]; idx=json.load(open(g.G+'/places.json')); sec=f'{tree}/tools/titan/runs/{run}/sections/ordinary-pages'; man=json.load(open(sec+'/manifest.json'))['wpt']['results']; cache={}
def pic(pl,pg):
    if (pl,pg) not in cache:
        if pl=='chrome': p=man[f'css/ordinary-pages/{pg}.html']['browserRef']['path']; p=p if os.path.isabs(p) else f'{tree}/{p}'
        else: q=glob.glob({'web':sec+'/screenshots','ios':ios,'android':droid}[pl]+f'/**/wpt__ordinary-pages__{pg}.png',recursive=True); p=q[0] if q else None
        im=p and Image.open(p).convert('RGBA'); cache[(pl,pg)]=im and Image.alpha_composite(Image.new('RGBA',im.size,(255,)*4),im).convert('RGB')
    return cache[(pl,pg)]
def cut(pl,c,k):
    q=idx[c['id']]; im=pic(pl,f"{q['page']}-{k}"); b=Image.new('RGB',(g.CW,g.CH),(255,)*3)
    if im: x,y=8+q['x'],8+q['y']; b.paste(im.crop((x,y,x+g.CW,y+g.CH)))
    return b
cs=[c for c in g.cells() if c.get('visible') and (c['property'] in want or c['id'] in want)]; f=ImageFont.truetype('/System/Library/Fonts/Helvetica.ttc',13)
im=Image.new('RGB',(170+5*(g.CW+4),20+len(cs)*(g.CH+4)),(205,210,225)); d=ImageDraw.Draw(im)
for k,t in enumerate(('Chrome without','Chrome with','web','iPhone','Android')): d.text((174+k*(g.CW+4),3),t,fill=(0,0,0),font=f)
for n,c in enumerate(cs):
    y=20+n*(g.CH+4); d.text((4,y+30),c['id'],fill=(0,0,0),font=f); t=c['decl']
    for j in range(0,min(len(t),96),24): d.text((4,y+48+j//24*15),t[j:j+24],fill=(0,0,0),font=f)
    for k,(p,q) in enumerate((('chrome','bare'),('chrome','with'),('web','with'),('ios','with'),('android','with'))): im.paste(cut(p,c,q),(174+k*(g.CW+4),y))
im.save(out); print(im.size,len(cs))
