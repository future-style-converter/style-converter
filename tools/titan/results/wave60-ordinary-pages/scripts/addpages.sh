#!/bin/bash
# addpages.sh <lane tree> [pages dir] — registers the ordinary pages as test section "css/ordinary-pages" in that tree only.
# Each page is its own reference (Chrome draws the page itself). Writes pages-tests.txt / pages-stems.txt beside this script.
S=$(cd "$(dirname "$0")" && pwd -P); T=$1; P=${2:-$S/pages}; D=$T/tools/wpt/css/ordinary-pages
[ -f "$(cd $T && cd "$(git rev-parse --git-dir)" && pwd -P)/titan-lane" ] || { echo "not a lane tree: $T"; exit 2; }
rm -rf "$D"; mkdir -p "$D"; cp -R "$P/support" "$D/"
node -e '
const fs=require("fs"),path=require("path");const [p,d,b,s]=process.argv.slice(1);
const names=fs.readdirSync(p).filter(f=>f.endsWith(".html")).sort();const tests=[];
for(const f of names){let h=fs.readFileSync(path.join(p,f),"utf8");const l=`<link rel="match" href="${f}">`;
  h=/<head[^>]*>/i.test(h)?h.replace(/<head[^>]*>/i,m=>m+l):/<meta/i.test(h)?h.replace(/<meta/i,l+"<meta"):h.replace(/<!doctype html>/i,m=>m+l);
  if(!h.includes(l))throw new Error("no place for the link in "+f);fs.writeFileSync(path.join(d,f),h);tests.push("css/ordinary-pages/"+f);}
for(const q of [b,b+".full"]){if(!fs.existsSync(q))continue;const m=JSON.parse(fs.readFileSync(q));m.buckets.A=m.buckets.A.filter(t=>!t.startsWith("css/ordinary-pages/")).concat(tests);fs.writeFileSync(q,JSON.stringify(m));}
const L=process.env.LIST||"pages";fs.writeFileSync(s+"/"+L+"-tests.txt",tests.join("\n")+"\n");fs.writeFileSync(s+"/"+L+"-stems.txt",tests.map(t=>"wpt__"+t.slice(4,-5).replace(/\//g,"__")).join("\n")+"\n");
console.log(tests.length,"pages registered in",d)' "$P" "$D" "$T/tools/titan/wpt-buckets.json" "$S"
