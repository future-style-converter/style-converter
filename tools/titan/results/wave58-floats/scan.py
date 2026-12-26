import json,glob,os,sys,collections
S='../../../../tools/titan/runs/wave57-final/sections'
def kw(c,t):
    v=None
    for p in c.get('properties',[]):
        if p['type']==t: v=p.get('data')
    return v.upper().replace('-','_') if isinstance(v,str) else None
def has(c,t): return any(p['type']==t for p in c.get('properties',[]))
def px(c,t):
    v=None
    for p in c.get('properties',[]):
        if p['type']==t: v=p.get('data')
    if isinstance(v,dict) and v.get('type')!='percentage' and isinstance(v.get('px'),(int,float)): return v['px']
    return None
def load(f):
    d=json.load(open(f)); comps=d['components']; byid={c['id']:c for c in comps}
    kids=collections.defaultdict(list); roots=[]
    for c in comps:
        p=(c.get('slot') or {}).get('parent')
        if p: kids[p].append(c)
        else: roots.append(c)
    return comps,roots,kids
def isfloat(c): return kw(c,'Float') in('LEFT','RIGHT','INLINE_START','INLINE_END') and kw(c,'Position') not in('ABSOLUTE','FIXED')
if __name__=='__main__':
    n=0
    for f in sorted(glob.glob(S+'/*/per-test-ir/*.json')):
        comps,roots,kids=load(f); stem=os.path.basename(f)[:-5]; sec=f.split('/')[-3]
        for c in comps:
            ks=kids.get(c['id'],[])
            fl=[k for k in ks if isfloat(k)]
            if not fl: continue
            desc=[]
            for k in ks:
                d='F' if isfloat(k) else ('i' if kw(k,'Display')=='INLINE' else ('A' if kw(k,'Position') in('ABSOLUTE','FIXED') else 'b'))
                if k.get('text'): d+='t'
                desc.append(d)
            own=('T' if c.get('text') else '')+('R' if (c.get('meta') or {}).get('runs') else '')
            if 'i' in ''.join(desc) or own:
                n+=1; print(sec, stem.split('__',2)[2], own, ' '.join(desc))
    print(n)
