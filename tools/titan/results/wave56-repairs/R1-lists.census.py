"""Every scored document whose native picture repair R1 can change (wave56-probe IR)."""
import json,glob,os,sys
base=sys.argv[1]
BL={"BLOCK","FLOW_ROOT","LIST_ITEM","FLOW_ROOT_LIST_ITEM","FLEX","GRID","TABLE"}
def kw(c,t):
    v=[p['data'] for p in c['properties'] if p['type']==t]
    v=v[-1] if v else None
    if isinstance(v,dict): v=v.get('keyword') or v.get('value') or v.get('type')
    return v.upper().replace('-','_') if isinstance(v,str) else None
n=0;out={'own-line-text':{}, 'block-first':{}, 'zero-height-text':{}}
for f in sorted(glob.glob(base+'/sections/*/per-test-ir/*.json')):
    n+=1; d=json.load(open(f)); cs=d['components']; by={c['id']:c for c in cs}; kids={}
    for c in cs: kids.setdefault((c.get('slot')or{}).get('parent'),[]).append(c)
    def inh(c,t):
        while c is not None:
            k=kw(c,t)
            if k and k!='INHERIT': return k
            c=by.get((c.get('slot')or{}).get('parent'))
    stem=os.path.basename(f)[:-5]
    for c in cs:
        m=c.get('meta')or{}; tag=(m.get('sourceTag')or'').lower(); ks=kids.get(c['id'],[]); text=(c.get('text')or'').strip()
        pos=inh(c,'ListStylePosition') or ('INSIDE' if any('INSIDE' in json.dumps(p).upper() for p in c['properties'] if p['type']=='ListStyle') else None)
        if tag!='li' and 'LIST_ITEM'==kw(c,'Display') and pos=='INSIDE' and text and not ks: out['own-line-text'].setdefault(stem,[]).append(c['id'][-12:])
        if (tag=='li' or m.get('markerText')) and pos=='INSIDE' and ks and not c.get('pseudos'):
            seq=[]
            if m.get('runs'):
                for r in m['runs']:
                    if r.get('text') is not None:
                        if r['text'].strip(): seq.append('T')
                    else: seq+= [k for k in ks if r['child'] in(k['name'],k['id'])][:1]
            elif text: seq=['T']
            else: seq=ks
            seq=[s for s in seq if s=='T' or kw(s,'Position') not in('ABSOLUTE','FIXED')]
            if seq and seq[0]!='T' and kw(seq[0],'Float') in(None,'NONE') and kw(seq[0],'Display') in BL: out['block-first'].setdefault(stem,[]).append(c['id'][-12:])
        h=[p['data'] for p in c['properties'] if p['type'] in('Height','BlockSize')]
        if h and isinstance(h[-1],dict) and h[-1].get('px')==0 and text and not ks: out['zero-height-text'].setdefault(stem,[]).append(c['id'][-12:])
print(n,'documents');print(json.dumps(out,indent=1))
