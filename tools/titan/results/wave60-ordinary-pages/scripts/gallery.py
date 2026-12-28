# gallery.py build <pages out dir>  — lays the samples out in pages of 2 x 7 fixed places, once with and once without the property under test.
# gallery.py judge <tree> <run> <ios cap|-> <android cap|-> <out.json> — cuts every sample out of every picture and measures it against Chrome.
import sys,json,os,glob,re
S=os.path.dirname(os.path.abspath(__file__)); G=S+'/gallery'; CW,CH,COLS,ROWS=179,140,2,7
def cells():
    out=[]
    for f in ('boxes','paint','effects','text','flow'):
        p=f'{G}/{f}.json'
        if not os.path.exists(p): continue
        for i,c in enumerate(json.load(open(p))): c['id']=f'{f}-{i:03d}'; out.append(c)
    return out
def build(dst):
    os.makedirs(dst,exist_ok=True); vis=[c for c in cells() if c.get('visible')]; n=COLS*ROWS; idx={}
    for old in glob.glob(dst+'/gallery-*.html'): os.remove(old)
    for k in range(0,len(vis),n):
        part=vis[k:k+n]
        for kind in ('with','bare'):
            css='\n'.join(c.get('css','') for c in part); body=''
            for j,c in enumerate(part):
                h=c['html']; d=c['decl'].strip().rstrip(';') if kind=='with' else ''
                m=re.search(r'<[^<>]*\sdata-t(?:="")?[^<>]*>',h); tag=m.group(0); t2=re.sub(r'\sdata-t(?:="")?','',tag)
                if d:
                    q=d.replace('"',"'"); t2=re.sub(r'style="([^"]*)"',lambda s:f'style="{s.group(1).rstrip(";")};{q}"',t2) if 'style="' in t2 else re.sub(r'(/?>)$',f' style="{q}"\\1',t2)
                h=h.replace(tag,t2,1); x,y=(j%COLS)*CW,(j//COLS)*CH
                body+=f'<div class="cell" style="left:{x}px;top:{y}px">{h}</div>\n'
                idx[c['id']]=dict(page=f'gallery-{k//n:02d}',x=x,y=y)
            open(f'{dst}/gallery-{k//n:02d}-{kind}.html','w').write(f'<!DOCTYPE html><html><head><meta charset="utf-8"><title>gallery {k//n} {kind}</title>\n<style>body{{margin:0;font:13px/18px Arial,sans-serif}}\n.stage{{position:relative;width:358px;height:{ROWS*CH}px}}\n.cell{{position:absolute;width:160px;height:120px}}\n{css}</style></head><body><div class="stage">\n{body}</div></body></html>')
    json.dump(idx,open(G+'/places.json','w')); print(len(vis),'samples on',(len(vis)+n-1)//n,'pages, twice')
def judge(tree,run,ios,droid,out):
    from PIL import Image; import numpy as np
    idx=json.load(open(G+'/places.json')); sec=f'{tree}/tools/titan/runs/{run}/sections/ordinary-pages'; man=json.load(open(sec+'/manifest.json'))['wpt']['results']; cache={}
    def pic(plat,page):
        k=(plat,page)
        if k in cache: return cache[k]
        if plat=='chrome':
            r=man.get(f'css/ordinary-pages/{page}.html'); p=r and r['browserRef']['path']; p=p and (p if os.path.isabs(p) else f'{tree}/{p}')
        else:
            d={'web':sec+'/screenshots','ios':ios,'android':droid}[plat]; g=[] if d=='-' else glob.glob(f'{d}/**/wpt__ordinary-pages__{page}.png',recursive=True); p=g and g[0]
        if not p: cache[k]=None; return None
        im=Image.open(p).convert('RGBA'); im=Image.alpha_composite(Image.new('RGBA',im.size,(255,)*4),im).convert('RGB'); cache[k]=im; return im
    def cut(plat,c,kind):
        pl=idx[c['id']]; im=pic(plat,f"{pl['page']}-{kind}"); 
        if im is None: return None
        b=Image.new('RGB',(CW,CH),(255,255,255)); x,y=16+pl['x']-8,16+pl['y']-8; b.paste(im.crop((max(0,x),max(0,y),x+CW,y+CH)),(max(0,-x),max(0,-y))); return b
    def d(a,b): return None if a is None or b is None else int((np.abs(np.asarray(a).astype('int16')-np.asarray(b).astype('int16')).max(2)>48).sum())
    rows=[]
    for c in cells():
        r={k:c.get(k) for k in ('id','property','category','decl','visible','why','shows')}
        if c.get('visible'):
            w,b=cut('chrome',c,'with'),cut('chrome',c,'bare'); r['effect']=d(w,b)
            for p in ('web','ios','android'): x=cut(p,c,'with'); y=cut(p,c,'bare'); r[p]=dict(off=d(x,w),bareOff=d(y,b),effect=d(x,y))
        rows.append(r)
    json.dump(rows,open(out,'w'),indent=0); v=[r for r in rows if r['visible']]; print(len(v),'samples;',sum(1 for r in v if not r['effect']),'show nothing in Chrome')
if __name__=='__main__': (build if sys.argv[1]=='build' else judge)(*sys.argv[2:])
