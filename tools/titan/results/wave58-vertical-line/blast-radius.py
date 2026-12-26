# blast.py <run dir> — stems whose document holds a paragraph VerticalBoxLine.rewrite takes (a port of its gate).
import json,glob,sys,os
INH={'WritingMode','Direction','TextOrientation','WhiteSpace','WhiteSpaceCollapse','TextWrap','TextWrapMode','LetterSpacing','WordSpacing','TextIndent','TextAlign','TextCombineUpright'}
REF={'WhiteSpace','WhiteSpaceCollapse','TextWrap','TextWrapMode','LetterSpacing','WordSpacing','TextIndent','TextCombineUpright','ColumnCount','ColumnWidth'}
def kw(v):
    if isinstance(v,str): return v.upper().replace('-','_')
    if isinstance(v,dict):
        for k in ('type','keyword','value'):
            if isinstance(v.get(k),str): return v[k].upper().replace('-','_')
    return ''
def last(props,t):
    r=''
    for p in props:
        if p['type']==t: r=kw(p['data'])
    return r
def upright(ch):
    o=ord(ch); return o>=0x2E80 and not ch.isspace()   # rough: CJK and wide forms stand upright
hits={}
for f in sorted(glob.glob(sys.argv[1]+'/sections/*/per-test-ir/*.json')):
    d=json.load(open(f)); cs=d['components']; by={c['id']:c for c in cs}
    kids={}
    for c in cs:
        p=(c.get('slot') or {}).get('parent')
        if p: kids.setdefault(p,[]).append(c)
    def eff(c):
        chain=[]; x=c
        while x: chain.append(x); x=by.get((x.get('slot') or {}).get('parent'))
        out=[]
        for a in reversed(chain[1:]): out+=[p for p in a['properties'] if p['type'] in INH]
        return out+c['properties']
    for c in cs:
        m=c.get('meta') or {}; runs=m.get('runs') or []; ch=kids.get(c['id'],[])
        if not runs or not c.get('text') or not ch or c.get('pseudos') or m.get('decorations'): continue
        if (m.get('sourceTag') or '').lower()=='li': continue
        e=eff(c)
        if last(e,'WritingMode') not in ('VERTICAL_RL','VERTICAL_LR'): continue
        if last(e,'Direction')=='RTL' or any(p['type'] in REF for p in e): continue
        if last(c['properties'],'Display') not in ('','BLOCK','FLOW_ROOT','INLINE_BLOCK'): continue
        if last(e,'TextAlign') not in ('','START','LEFT'): continue
        boxes=[r['child'] for r in runs if 'child' in r]; text=''.join(r.get('text','') for r in runs)
        if len(boxes)!=len(ch) or len(set(boxes))!=len(boxes) or not text.strip(): continue
        ok=True; prev='start'
        for r in runs:
            if 'child' not in r:
                if r.get('text','').strip(): prev='text'
                continue
            k=r['child']
            x=next((y for y in ch if y['name']==k or y['id']==k),None)
            if x and (x.get('meta') or {}).get('role')=='line-break' and not kids.get(x['id']) and not x.get('text'):
                if prev in('start','break'): ok=False     # an empty line is refused
                prev='break'; continue
            prev='box'
            if not x or kids.get(x['id']) or last(x['properties'],'Display')!='INLINE_BLOCK' or any(p['type'] in('Position','Float','WritingMode','VerticalAlign') for p in x['properties']): ok=False
        ori=last(e,'TextOrientation')
        if ori=='UPRIGHT' or (ori!='SIDEWAYS' and any(upright(ch_) for ch_ in text)): ok=False
        if ok: hits.setdefault(os.path.basename(f)[:-5],[]).append(c['name'])
print(json.dumps(hits,indent=1))
