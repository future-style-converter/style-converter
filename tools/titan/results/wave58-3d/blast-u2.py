# Blast radius of U2: documents where a child with depth sits under a used `perspective`
# (directly, or through untransformed preserve-3d boxes). Reads every wave57-final document.
import json,glob,sys
R='tools/titan/runs/wave57-final/sections/*/per-test-ir/*.json'
TT=('Transform','Rotate','Scale','Translate')
def props(c): return {p['type']:p.get('data') for p in c.get('properties',[])}
def depth(P,ios):
    t=P.get('Transform'); out=False
    if isinstance(t,dict):
        for f in t.get('list',[]):
            fn=f.get('fn','')
            if fn in('rotateX','rotateY') and (f.get('a') or {}).get('deg',0)!=0: out=True
            if fn=='rotate3d': out=True
            if fn=='matrix3d' and (not ios or f.get('c4',0)!=0): out=True
            if fn in('translateZ','translate3d','translate') and (f.get('z') or {}).get('px',0)!=0: out=True
    r=P.get('Rotate')
    if isinstance(r,dict) and any(k in json.dumps(r) for k in ('"x"','"y"','axis')): out=out or ('"z"' not in json.dumps(r) or '"x"' in json.dumps(r))
    tr=P.get('Translate')
    if isinstance(tr,dict) and (tr.get('z') or {}).get('px',0)!=0: out=True
    return out
res={'android':set(),'ios':set()}
for f in glob.glob(R):
    try: d=json.load(open(f))
    except Exception: continue
    comps=d.get('components',[]); kids={}
    for c in comps: kids.setdefault((c.get('slot') or {}).get('parent'),[]).append(c)
    st=f.split('/')[-1][:-5]
    def walk(c,above):
        P=props(c)
        if above:
            for plat in res:
                if depth(P,plat=='ios'): res[plat].add(st)
        per=P.get('Perspective'); own=isinstance(per,dict) and per.get('type')=='length' and per.get('px') is not None
        hands=above and P.get('TransformStyle')=='PRESERVE_3D' and not any(k in P for k in TT)
        for k in kids.get(c['id'],[]): walk(k, own or hands)
    for c in kids.get(None,[]): walk(c,False)
for k in res: print(k,len(res[k])); [print('  ',s) for s in sorted(res[k])]
json.dump({k:sorted(v) for k,v in res.items()},open(sys.argv[1],'w'))
