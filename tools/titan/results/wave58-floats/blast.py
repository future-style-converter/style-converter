import json,glob,os,sys,collections
from scan import *
def props(c): return c.get('properties',[])
def quiet(c): return not (c.get('meta') or {}).get('runs') and not c.get('pseudos') and not c.get('selectors') and not c.get('media')
def tag(c): return (c.get('meta') or {}).get('sourceTag')
def role(c): return (c.get('meta') or {}).get('role')
def kwof(v): return v.upper().replace('-','_') if isinstance(v,str) else None
def zero(v): return isinstance(v,dict) and v.get('px')==0
BANDS=('Margin','Padding','Border')
INH={"Color","FontSize","FontFamily","FontWeight","FontStyle","LineHeight","ListStylePosition","ListStyleType"}
INIT={"Display":{"BLOCK"},"Position":{"STATIC"},"Float":{"NONE"},"BoxSizing":{"CONTENT_BOX","BORDER_BOX"},"OverflowX":{"VISIBLE"},"OverflowY":{"VISIBLE"}}
SIZES={"Width","MinWidth","MaxWidth","InlineSize","MinInlineSize","MaxInlineSize"}
def inert(p):
    t=p['type']; v=p.get('data')
    if t in INH: return True
    if t=='BackgroundColor': return isinstance(v,dict) and (v.get('srgb') or {}).get('a')==0
    if t.startswith('Border') and not t.endswith('Width'): return True
    if t.startswith(BANDS): return zero(v)
    return t in INIT and kwof(v) in INIT[t]
def carries(c,kids):
    if role(c)=='body-root' or (c.get('slot') or {}).get('parent'): return False
    if not quiet(c) or c.get('text'): return False
    if tag(c) and tag(c).lower() not in {"div","ol","ul","p","section","article"}: return False
    if not all(inert(p) for p in props(c)): return False
    ks=kids.get(c['id'],[])
    if len(ks)!=1: return False
    k=ks[0]
    if not quiet(k) or kw(k,'Float')!='LEFT' or kw(k,'Position') not in(None,'STATIC','RELATIVE'): return False
    if kw(k,'Display')=='NONE' or kw(k,'Clear') not in(None,'NONE'): return False
    for p in props(k):
        if p['type'] in SIZES and isinstance(p.get('data'),dict) and p['data'].get('type')=='percentage': return False
        if p['type'] in('WritingMode','Direction'): return False
    return True
def side(c):
    if role(c)=='body-root': return None
    if kw(c,'Position') in('ABSOLUTE','FIXED') or kw(c,'Display')=='NONE': return None
    f=kw(c,'Float'); return f if f in('LEFT','RIGHT') else None
def isdict(c,t):
    v=None
    for p in props(c):
        if p['type']==t: v=p.get('data')
    return isinstance(v,dict) and v.get('type')!='percentage'
def ownsize(c):
    if tag(c) and tag(c).lower()!='div': return False
    if kw(c,'Clear') not in(None,'NONE'): return False
    for p in props(c):
        if p['type'] in SIZES and isinstance(p.get('data'),dict) and p['data'].get('type')=='percentage': return False
    vert=(kw(c,'WritingMode') or 'HORIZONTAL_TB')!='HORIZONTAL_TB'
    return (not vert) or (isdict(c,'InlineSize') and isdict(c,'BlockSize')) or (isdict(c,'Width') and isdict(c,'Height'))
# U1
PAINT={"Color","BackgroundColor","FontSize","FontFamily","FontWeight","FontStyle"}
INI1={"BoxSizing":"CONTENT_BOX","OverflowX":"VISIBLE","OverflowY":"VISIBLE"}
def boxfree(c,allowed):
    for p in props(c):
        t=p['type']; v=p.get('data')
        if t.startswith('Border') and not t.endswith('Width'): continue
        if t.startswith(BANDS):
            if not zero(v): return False
            continue
        if t in allowed: continue
        if t in INI1 and kwof(v)==INI1[t]: continue
        return False
    return True
def unbreak(s): return bool(s) and all(ch=='\u00a0' or (ch.isalnum() and ord(ch)<0x2E80) for ch in s)
def tail(c,kids):
    ks=kids.get(c['id'],[])
    if len(ks)!=2: return False
    f,t=ks
    if not quiet(c) or c.get('text'): return False
    ab=kw(c,'Position') in('ABSOLUTE','FIXED')
    if (c.get('slot') or {}).get('parent') and not ab: return False
    if kw(c,'Display') not in(None,'BLOCK') or not boxfree(c,PAINT|{"Display","Position","Left","Top","Width","Height"}): return False
    if not quiet(f) or kids.get(f['id']) or kw(f,'Float')!='LEFT': return False
    if kw(f,'Position') not in(None,'STATIC') or kw(f,'Display') not in(None,'BLOCK'): return False
    if not boxfree(f,PAINT|{"Display","Position","Float","Width","Height"}) or px(f,'Width') is None or px(f,'Height') is None: return False
    if not quiet(t) or kids.get(t['id']) or kw(t,'Display')!='INLINE': return False
    if kw(t,'Position') not in(None,'STATIC') or kw(t,'Float') not in(None,'NONE'): return False
    return boxfree(t,PAINT|{"Display","Position","Float"}) and unbreak(t.get('text'))
out={'U1-inline-beside-float':[], 'U2-float-carriers':[]}
ncar=0
for f in sorted(glob.glob(S+'/*/per-test-ir/*.json')):
    comps,roots,kids=load(f); stem=os.path.basename(f)[:-5]
    if any(tail(c,kids) for c in comps): out['U1-inline-beside-float'].append(stem)
    if any(r for r in roots if role(r)=='body-root' and (kw(r,'WritingMode') or 'HORIZONTAL_TB')!='HORIZONTAL_TB'): continue
    i=0; hit=False; anyc=any(carries(r,kids) for r in roots); ncar+=anyc
    while i<len(roots):
        e=i; car=0
        while e<len(roots):
            if carries(roots[e],kids): car+=1
            elif not (side(roots[e])=='LEFT' and ownsize(roots[e])): break
            e+=1
        if e-i>=2 and car>0: hit=True; print(stem, 'run', i, e, 'carriers', car, 'of', len(roots)); i=e
        else: i+=1
    if hit: out['U2-float-carriers'].append(stem)
print(json.dumps(out,indent=1)); print('docs with any carrier',ncar)
json.dump(out,open('blast.json','w'))
