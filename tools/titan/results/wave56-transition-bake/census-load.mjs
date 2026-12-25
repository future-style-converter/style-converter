// hash the baked document of every triggered test; argv: tree, out file, [names...]
import { fileURLToPath } from 'node:url';
import { readFileSync, readdirSync, existsSync, writeFileSync } from 'node:fs';
import { createHash } from 'node:crypto';
// repo root: four folders above this script (tools/titan/results/<lane folder>), so any checkout works
const T=fileURLToPath(new URL('../../../..', import.meta.url)).replace(/\/$/,'');
const L=process.argv[2];
process.env.WPT_DIR=T+'/tools/wpt';
const x=await import(L+'/tools/titan/extract-fixture.mjs'), m=await import(L+'/tools/titan/view-transition-bake.mjs');
const R=T+'/tools/titan/runs/wave56-open/sections'; let hit=[];
for(const s of readdirSync(R)){const f=`${R}/${s}/tests.list`; if(!existsSync(f))continue;
 for(const t of readFileSync(f,'utf8').split('\n').filter(Boolean)) if(x.viewTransitionBakeTrigger(readFileSync(T+'/tools/wpt/'+t,'utf8')))hit.push(t);}
const only=process.argv.slice(4); if(only.length)hit=hit.filter(t=>only.some(o=>t.endsWith('/'+o+'.html')));
const out={};
for(const t of hit){let r; try{const {fixture}=await x.extractFixture(t);const o=await m.viewTransitionBakeFixture(fixture,t);
 r=[createHash('sha1').update(JSON.stringify(fixture)).digest('hex').slice(0,10),o.status,o.reason??(o.inkLeaves?'ink '+o.inkLeaves:'')];}catch(e){r=['ERR','error',e.message]}
 out[t.split('/').pop()]=r;}
await m.closeViewTransitionBakeBrowser(); writeFileSync(process.argv[3],JSON.stringify(out));
