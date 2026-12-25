// compare static extraction (base tree vs lane tree) over every test of wave56-open that mentions an animation
import { fileURLToPath } from 'node:url';
import { readFileSync, readdirSync, existsSync } from 'node:fs';
// repo root: four folders above this script (tools/titan/results/<lane folder>), so any checkout works
const T=fileURLToPath(new URL('../../../..', import.meta.url)).replace(/\/$/,'');
const L=process.argv[2];
process.env.WPT_DIR=T+'/tools/wpt';
const a=await import(T+'/tools/titan/extract-fixture.mjs'), b=await import(L+'/tools/titan/extract-fixture.mjs');
const R=T+'/tools/titan/runs/wave56-open/sections'; let n=0,tot=0,err=0; const diff=[];
for(const s of readdirSync(R)){const f=`${R}/${s}/tests.list`; if(!existsSync(f))continue;
 for(const t of readFileSync(f,'utf8').split('\n').filter(Boolean)){tot++; 
  let x,y; const get=async(m)=>{try{const r=await m.extractFixture(t);return JSON.stringify([r.fixture,r.refFixture??r.ref])}catch(e){return 'ERR '+e.message}};
  if(process.argv[3]!=='all'){let src='';try{src=readFileSync(T+'/tools/wpt/'+t,'utf8')}catch{} if(!/animation|stylesheet/i.test(src))continue;}
  n++; x=await get(a);y=await get(b); if(x.startsWith('ERR'))err++; if(x!==y)diff.push(t);
 }}
console.log({tot,n,err,diff});
