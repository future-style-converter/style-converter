# Port of MulticolNestedRows.cuts (corrected walk) over documents: which inner containers get an entry.
import json,glob,os,sys
REF={"Float","MinHeight","MaxHeight","BlockSize","AspectRatio","Transform","WritingMode"}
def last(b,t):
    r=[p for p in b['properties'] if p.get('type')==t]; return r[-1] if r else None
def kw(b,t):
    p=last(b,t); return p['data'].upper() if p and isinstance(p['data'],str) else None
def dec(b,t): return last(b,t) is not None
def px(b,t):
    p=last(b,t)
    if p and isinstance(p['data'],dict) and isinstance(p['data'].get('px'),(int,float)): return float(p['data']['px'])
    return None
def pz(b,t): return px(b,t) if dec(b,t) else 0.0
def m0(b): return pz(b,'MarginTop')==0 and pz(b,'MarginBottom')==0
def bw(b,s):
    st=kw(b,'Border%sStyle'%s)
    if st in (None,'NONE','HIDDEN'): return 0.0
    return px(b,'Border%sWidth'%s) or 0.0
def bands(b):
    t=pz(b,'PaddingTop'); bo=pz(b,'PaddingBottom')
    if t is None or bo is None: return None
    return (bw(b,'Top')+t, bw(b,'Bottom')+bo, bw(b,'Top'))
def plain(b,strict=True):
    d=kw(b,'Display')
    if not(d is None or d=='BLOCK') or b.get('pseudos') is not None: return False
    return not any(p.get('type') in REF for p in b['properties'])
def oof(b): return kw(b,'Position') in ('ABSOLUTE','FIXED')
def positioned(b): return kw(b,'Position') not in (None,'STATIC')
def mc(b): return any(p.get('type') in('ColumnCount','ColumnWidth') and not(isinstance(p.get('data'),str) and p['data'].upper()=='AUTO') for p in b['properties'])
def flow(b):
    if not(plain(b) and m0(b)): return None
    bd=bands(b)
    if bd is None: return None
    if dec(b,'Height'):
        h=px(b,'Height')
        if h is None: return None
        return h if kw(b,'BoxSizing')=='BORDER_BOX' else h+bd[0]+bd[1]
    if b.get('text'): return None
    s=bd[0]+bd[1]
    for c in b['kids']:
        if oof(c): continue
        f=flow(c)
        if f is None: return None
        s+=f
    return s
def walk(b,top,H,found,old):
    bd=bands(b)
    if bd is None: return
    if not old and not(plain(b) and not b.get('text')): return
    if kw(b,'Position')=='RELATIVE' and dec(b,'Top') and px(b,'Top')!=0: return
    st=top+bd[0]
    for c in b['kids']:
        ct=st
        if oof(c):
            if kw(c,'Position')!='ABSOLUTE': continue
            t=px(c,'Top')
            if t is not None and positioned(b): ct=top+bd[2]+t
            elif dec(c,'Top') or dec(c,'Bottom'): continue
        if mc(c):
            bi=bands(c); h=px(c,'Height')
            if bi and h is not None and m0(c) and kw(c,'BoxSizing')!='BORDER_BOX' and (old or plain(c)):
                first=H-((ct+bi[0])%H)
                if first<h: found[c['id']]=(first,H)
        elif old or m0(c): walk(c,ct,H,found,old)
        if not oof(c):
            f=flow(c)
            if f is None: return
            st+=f
def doc(path,old):
    d=json.load(open(path)); cs=d.get('components')
    if not isinstance(cs,list): return {}
    by={c['id']:c for c in cs}
    for c in cs: c['kids']=[]; c.setdefault('properties',[])
    for c in cs:
        p=(c.get('slot') or {}).get('parent')
        if p in by: by[p]['kids'].append(c)
    out={}
    for c in cs:
        # the outer side: a multicol container with one child and a px height (the uniform plan's column height)
        if mc(c) and len(c['kids'])==1 and px(c,'Height'):
            k=c['kids'][0]
            if m0(k):
                f={}; walk(k,0,px(c,'Height'),f,old); out.update(f)
    return out
for p in sorted(sum([glob.glob(a) for a in sys.argv[1:]],[])):
    o=doc(p,True); n=doc(p,False)
    if o or n: print(os.path.basename(p)[:-5],'old',o,'new',n)
