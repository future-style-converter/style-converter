#!/bin/bash
# galsheets.sh <tree> <run> <out dir> — every sample as a row (Chrome without | with | web | iPhone | Android), 12 rows a sheet, 4 sheets at a time.
S=$(cd "$(dirname "$0")" && pwd -P); mkdir -p $3; rm -f $3/sheet-*.png; /opt/homebrew/bin/python3.12 -B - $S $1 $2 $3 <<'PY'
import sys,subprocess,concurrent.futures as cf; S,tree,run,out=sys.argv[1:]; sys.path.insert(0,S); import gallery as g
v=[c['id'] for c in g.cells() if c.get('visible')]; parts=[v[i:i+12] for i in range(0,len(v),12)]
def go(a): subprocess.run([sys.executable,'-B',S+'/galcut.py',f'{out}/sheet-{a[0]:02d}.png',tree,run,f'{S}/{run}-ios/cap',f'{S}/{run}-droid/cap',*a[1]],check=True,stdout=subprocess.DEVNULL)
with cf.ThreadPoolExecutor(4) as ex: list(ex.map(go,enumerate(parts)))
print(len(parts),'sheets')
PY
