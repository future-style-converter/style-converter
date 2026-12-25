#!/bin/bash
# census-load.sh <tree> <empty out dir> [copies=16] — bake all 47 view-transition tests in N copies at once and
# print every test whose document is not the same in all copies. Expected on this lane: unstable 0, redrives 0.
D=$(cd "$(dirname "$0")" && pwd); tree=$1; out=$2; n=${3:-16}; mkdir -p "$out"
for i in $(seq 1 "$n"); do node "$D/census-load.mjs" "$tree" "$out/$i.json" 2>"$out/$i.err" & done; wait
node -e 'const fs=require("fs"),d=process.argv[1],by={};const js=fs.readdirSync(d).filter(f=>f.endsWith(".json"));
for(const f of js){const o=JSON.parse(fs.readFileSync(d+"/"+f));for(const t in o)((by[t]??={})[o[t].join(" | ")]??=0,by[t][o[t].join(" | ")]++);}
let bad=0;for(const t in by)if(new Set(Object.keys(by[t]).map(k=>k.split(" | ")[0])).size>1){bad++;console.log(t,by[t]);}
const re=fs.readdirSync(d).filter(f=>f.endsWith(".err")).map(f=>fs.readFileSync(d+"/"+f,"utf8")).join("").split("\n").filter(l=>l.includes("re-drive")&&!l.includes("break-inside-avoid-child")).length;
console.log({copies:js.length,tests:Object.keys(by).length,unstable:bad,redrives:re});' "$out"
