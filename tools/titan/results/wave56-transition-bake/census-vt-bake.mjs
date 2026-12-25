import { fileURLToPath } from 'node:url';
import { readFileSync, readdirSync, existsSync } from 'node:fs';
// repo root: four folders above this script (tools/titan/results/<lane folder>), so any checkout works
const T=fileURLToPath(new URL('../../../..', import.meta.url)).replace(/\/$/,'');
const L=process.argv[2];
process.env.WPT_DIR=T+'/tools/wpt';
const xa=await import(T+'/tools/titan/extract-fixture.mjs'), xb=await import(L+'/tools/titan/extract-fixture.mjs');
const a=await import(T+'/tools/titan/view-transition-bake.mjs'), b=await import(L+'/tools/titan/view-transition-bake.mjs');
const R=T+'/tools/titan/runs/wave56-open/sections'; const hit=[];
for(const s of readdirSync(R)){const f=`${R}/${s}/tests.list`; if(!existsSync(f))continue;
 for(const t of readFileSync(f,'utf8').split('\n').filter(Boolean)){ if(xb.viewTransitionBakeTrigger(readFileSync(T+'/tools/wpt/'+t,'utf8')))hit.push(t);}}
console.log('triggered',hit.length,'outside section:',hit.filter(t=>!t.includes('/css-view-transitions/')));
for(const t of hit){const go=async(x,m)=>{const {fixture}=await x.extractFixture(t);const o=await m.viewTransitionBakeFixture(fixture,t);return [JSON.stringify(fixture),o]};
 const [p,o]=await go(xa,a),[q,r]=await go(xb,b); console.log(p===q?'same   ':'CHANGED',t.split('/').pop(),p===q?'':`${o.status} -> ${r.status} ${r.reason??''}`);}
await a.closeViewTransitionBakeBrowser();await b.closeViewTransitionBakeBrowser();
