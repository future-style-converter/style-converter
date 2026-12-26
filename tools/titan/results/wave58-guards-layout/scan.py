import json,glob,os,sys
R='$LAB/trees/trial/tools/titan/runs/w58-trial'
def kw(c,t):
    v=None
    for p in c.get('properties',[]):
        if p['type']==t: v=p['data']
    return v if isinstance(v,str) else (None if v is None else '?')
def px(c,t):
    v=None
    for p in c.get('properties',[]):
        if p['type']==t: v=p['data']
    if isinstance(v,dict) and isinstance(v.get('px'),(int,float)): return v['px']
    return None
def has(c,t): return any(p['type']==t for p in c.get('properties',[]))
def cond(c):
    m=c.get('meta') or {}
    return bool(c.get('selectors')) or bool(c.get('media')) or c.get('pseudos') is not None or m.get('markerText') is not None or c.get('markerText') is not None
LIM={"MinWidth","MaxWidth","MinHeight","MaxHeight","MinInlineSize","MaxInlineSize","MinBlockSize","MaxBlockSize","InlineSize","BlockSize"}
out={k:[] for k in ['rehome_shape','rehome_guarded','multicol_zero','margin_huge','nested_rows','engaging_rows','root_z_after_pull']}
files=sorted(glob.glob(R+'/sections/*/per-test-ir/*.json'))
for f in files:
    stem=os.path.basename(f)[:-5]
    comps=json.load(open(f))['components']
    by={c['id']:c for c in comps}; kids={}
    for c in comps:
        par=(c.get('slot') or {}).get('parent')
        if par: kids.setdefault(par,[]).append(c)
    def parent(c): return by.get((c.get('slot') or {}).get('parent'))
    # rehome
    shape=False; guarded=False
    for h in comps:
        if kw(h,'Position') not in ('RELATIVE','ABSOLUTE','FIXED'): continue
        for fl in kids.get(h['id'],[]):
            if kw(fl,'Display')!='FLEX': continue
            ab=[b for b in kids.get(fl['id'],[]) if kw(b,'Position')=='ABSOLUTE']
            if not ab: continue
            shape=True
            m=h.get('meta') or {}
            g=cond(h) or m.get('runs') is not None or h.get('runs') is not None or any(cond(x) for x in kids.get(h['id'],[])) or any(has(h,t) for t in LIM)
            g=g or any(cond(b) or any(cond(a) for a in kids.get(b['id'],[])) for b in ab)
            guarded=guarded or g
    if shape: out['rehome_shape'].append(stem)
    if guarded: out['rehome_guarded'].append(stem)
    # multicol zero rows
    for c in comps:
        if has(c,'ColumnHeight') or has(c,'ColumnWrap') or has(c,'ColumnCount'):
            ch=px(c,'ColumnHeight'); h=px(c,'Height')
            if (ch is not None and ch<=0) or (h is not None and h<=0 and (has(c,'ColumnHeight') or has(c,'ColumnWrap'))):
                out['multicol_zero'].append(stem); break
    # margin
    for c in comps:
        if any((px(c,t) or 0) <= -100000 for t in ('MarginTop','MarginBottom','MarginBlockStart','MarginBlockEnd')):
            out['margin_huge'].append(stem); break
    # flex rows auto height >=2 kids
    def row(c):
        if kw(c,'Display') not in ('FLEX','INLINE_FLEX'): return False
        if kw(c,'FlexDirection') not in (None,'ROW','ROW_REVERSE'): return False
        if has(c,'Height') and px(c,'Height') is not None: return False
        return len(kids.get(c['id'],[]))>=2
    rows=[c for c in comps if row(c)]
    if rows: out['engaging_rows'].append(stem)
    for c in rows:
        a=parent(c); n=False
        while a:
            if row(a): n=True; break
            a=parent(a)
        if n: out['nested_rows'].append(stem); break
    # roots
    roots=[c for c in comps if not (c.get('slot') or {}).get('parent')]
    pulled=False
    for r in roots:
        if any((px(r,t) or 0)<0 for t in ('MarginTop','MarginBottom','MarginBlockStart','MarginBlockEnd')): pulled=True
        if pulled and has(r,'ZIndex'): out['root_z_after_pull'].append(stem); break
print(len(files),'documents')
for k,v in out.items(): print(k,len(v),v[:12])
json.dump(out,open(os.path.dirname(os.path.abspath(__file__))+'/scan.json','w'),indent=1)
