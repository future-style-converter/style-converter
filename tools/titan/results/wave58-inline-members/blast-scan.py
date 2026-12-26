# Superset scan: every runs host of wave57-final with a member the lane's new rules can touch.
import json,glob,os,sys,collections
R=sys.argv[1]
ZERO={'MarginTop','MarginRight','MarginBottom','MarginLeft','PaddingTop','PaddingRight','PaddingBottom','PaddingLeft'}
def nonzero(p):
    d=p['data']; return not (isinstance(d,dict) and d.get('px')==0)
def why(member, kids_of, depth=0):
    out=set()
    for p in member.get('properties',[]):
        t=p['type']
        if t in ZERO and nonzero(p): out.add('space:'+t)
        if t=='VerticalAlign': out.add('valign')
        if t=='UnicodeBidi': out.add('bidi:'+str(p['data']))
        if t in('BorderLeftStyle','BorderRightStyle') and p['data'] not in('NONE','HIDDEN') and member.get('text'): out.add('side-border')
    kids=kids_of.get(member['id'],[])
    meta=member.get('meta') or {}
    if not member.get('text') and not meta.get('runs') and len(kids)==1 and (meta.get('sourceTag') or '').lower() in('span','time','data'): out.add('chain')
    for k in kids: out|=why(k,kids_of,depth+1)
    return out
res=collections.OrderedDict()
for f in sorted(glob.glob(R+'/*/per-test-ir/*.json')):
    try: d=json.load(open(f))
    except Exception: continue
    comps=d.get('components',[])
    kids_of=collections.defaultdict(list)
    for c in comps:
        par=(c.get('slot') or {}).get('parent')
        if par: kids_of[par].append(c)
    for c in comps:
        if (c.get('meta') or {}).get('runs') and kids_of.get(c['id']):
            w=set()
            for k in kids_of[c['id']]: w|=why(k,kids_of)
            if w: res.setdefault(os.path.basename(f)[:-5],set()).update(w)
for k,v in res.items(): print(k,'\t',','.join(sorted(v)))
print(len(res),file=sys.stderr)
