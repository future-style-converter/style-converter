# every wave56-open document where a native may paint a disc/circle/square ::marker.
# A keyword the natives do not model is SKIPPED (typeFromKeyword -> null keeps the inherited / UA type).
# Usage: python3 u5-census.py   (reads this checkout; --write adds the missing stems to carriers.json)
import json,glob,os,re,sys
R=os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../../..'))+'/'
S=R+'tools/titan/'
K=open(R+'runtimes/compose/src/main/java/com/styleconverter/runtime/lists/ListStyleExtractor.kt').read()
K=K[K.index('internal fun typeFromKeyword'):K.index('else -> null',K.index('internal fun typeFromKeyword'))]
KNOWN={k for l in K.split('\n') if '->' in l and not l.strip().startswith('//') for k in re.findall(r'"([a-z_]+)"',l.split('->')[0])}
SYM={'disc','circle','square'}; GLYPH={'disc':'\u2022','circle':'\u25CB','square':'\u25A0'}
assert SYM<=KNOWN and 'decimal' in KNOWN
def own(c):
  p={q['type']:q.get('data') for q in c['properties']}; out=[]
  for k in('ListStyleType','ListStyle'):
    if k in p:
      for w in re.findall(r'[a-z_]+(?:-[a-z_]+)*\d*',json.dumps(p[k]).lower()):
        if w.replace('-','_') in KNOWN: out.append(w.replace('-','_'))
  return out
hits={};n=0
for f in sorted(glob.glob(S+'runs/wave56-open/sections/*/per-test-ir/*.json')):
  n+=1
  comps={c['id']:c for c in json.load(open(f))['components']}
  for c in comps.values():
    m=c.get('meta') or {}; pr={p['type']:p.get('data') for p in c['properties']}
    li=m.get('sourceTag')=='li'; disp='LIST_ITEM' in json.dumps(pr.get('Display','')).upper().replace('-','_')
    if not(li or disp): continue
    x=c; t=None
    while x and t is None:
      o=own(x); tag=(x.get('meta') or {}).get('sourceTag')
      if o: t=o
      elif tag=='ol': t=['decimal']
      elif tag in('ul','menu','dir'): t=['disc']
      x=comps.get((x.get('slot') or {}).get('parent'))
    t=t or ['disc']
    mt=m.get('markerText')
    if any(k in SYM and (mt is None or mt==GLYPH[k]) for k in t): hits.setdefault(os.path.basename(f)[:-5],set()).add('li' if li else 'own')
C=S+'results/wave56-list-markers/carriers.json'; j=json.load(open(C)); u=j['U5-marker-geometry']
print('docs',n,'known',len(KNOWN),'hits',len(hits))
print('not in carriers:',[(h,sorted(k)) for h,k in hits.items() if h not in u['ios']])
print('in carriers, no hit:',[h for h in u['ios'] if h not in hits])
if '--write' in sys.argv:
  for p in('ios','android'): u[p]=sorted(set(u[p])|set(hits))
  open(C,'w').write(json.dumps(j,indent=1))
