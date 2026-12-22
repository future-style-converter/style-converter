# Review: can the picker say "fine" without having checked?

Yes, in three ways that matter. 2026-12-22. Reviewer edited nothing in the tree except this note. A "cell" is one test on one platform.
Inputs: broken copies of `wave55-final` (real copies in a temp folder, no links), one fault each, run with the committed tried file
unless said otherwise. `target-picker-read.mjs` was at sha256 `b02fa221…`. All rows below **ran**; what was only read is marked.

## Findings

1. **blocks: cells without a score vanish without a word.** A cell whose comparison is missing, has `ssim: null`, or is `{error: ...}` is
   dropped. The writer records `{error}` when a comparison throws (`inject-wpt-block.mjs`, the two `catch` blocks after `computeWptPass`; read,
   not provoked). With all 592 failing cells in that state: exit 0, `Nothing to pick: all 3504 scored cells pass, in 30 of 30 planned sections on three platforms.`
   With only the 19 failing iOS cells of css-break gone, the real first group `css-break/borders` loses rank 1; no word.
   The only guard is "under half of the fullest platform in one section". The one trace is a smaller `cells scored`, with nothing to compare it to.
   The complete runs wave54-final, wave55-open and wave55-final each have 4096 scored, 209 stamped `scoreExcluded`, and **0** with neither,
   so refusing "neither" costs nothing there. The 209 are not printed anywhere either.
2. **blocks: one missing plus one stray section reads as `30 of 30 planned sections`** when only the driver log is there. css-break gone (no css-break
   group left, 548 failing instead of 592), no PARTIAL, `problems: []`. DESIGN section 7 and `integrate.md` treat the log as giving a number only. It also gives names:
   `<section>: attempt 1 starting`, or `OK already (resume)`. In all three complete runs those names equal the folders. README and GATE-TOOLKIT do not state the limit.
3. **should-fix: sections of another run read as complete.** 29 of 30 section manifests replaced by those of wave54-final: exit 0, `30 of 30 planned sections, manifest of
   2026-10-12`, 594 failing. Every section manifest has `wpt.runId`; it is uniform in all five saved runs. The picker never reads it.
4. **should-fix: missing documents of passing tests are not said.** 1156 of 1435 documents deleted: exit 0, no message; groups 177 -> 181, sum of `at risk` 1289 -> 1039,
   other `share` counts. Only the JSON's `documents: 279` shows it. "At risk" is then a low number because it was not read.
5. **should-fix: "Nothing drawn: no test." is printed when the blank flag was never read.** Flag absent everywhere: the `blank` column is 0 in every row and the list says
   `no test`. A later line says `unknown ... 592`. DESIGN section 6: unknown is "never 0 or false". Rule fields absent: `score/veto/both` is 0/0/0 in every row, same later line.
6. **minor: a missing verdict counts as a failure.** `wptPass` absent everywhere: 4096 failing, 569 groups, a normal table; only a line near the end says
   `reason is unknown ... 3504`.
7. **minor: the driver's own verdict per section is ignored.** `gate-driver/css-gaps.status` saying it failed changes nothing.
8. **minor: `cannot read: Cannot read properties of null (reading 'browserRef')`** for a null result entry names neither section nor test. Safe (exit 2). Known to the integrator.

## `rank`: every input tried

"Mistakable" = could a reader take the output for a complete answer.

| broken input | exit | what it said | mistakable |
|---|---:|---|---|
| untouched copy | 0 | 30 of 30, 592 failing, 177 groups | - |
| a section folder deleted | 2 | 29 of 30 planned sections are present | no |
| same, `--partial` | 0 | first line `PARTIAL: 29 of 30 ...`; the page's title says PARTIAL too | no |
| a planned section folder is there but empty | 2 | incomplete sections: css-gaps (no manifest) | no |
| a section manifest deleted | 2 | incomplete sections: css-gaps (no manifest) | no |
| `wpt.results` emptied in one section | 2 | incomplete sections: css-gaps (no scored cells) | no |
| iOS comparisons gone everywhere / in one section | 2 / 2 | no scored cells on ios / uneven sections | no |
| iOS comparisons gone for 20 tests of every section | 0 | 3543 scored, 510 failing, normal table | **yes (1)** |
| only the failing iOS comparisons of css-break gone | 0 | 573 failing, normal table | **yes (1)** |
| 20 tests with `diffs: {}`, or a text score | 0 | 585 failing, normal table | **yes (1)** |
| all failing cells absent / `ssim: null` / `{error}` | 0 | Nothing to pick: all 3504 scored cells pass | **yes (1)** |
| all failing cells stamped `scoreExcluded` | 0 | Nothing to pick: all 3504 ... | yes; the stamp is legitimate, but its count is not printed (1) |
| `tests.list` truncated | 2 | 38 of 48 results are not listed | no |
| `tests.list` and results both cut to 10 | 0 | 3982 scored, normal table | yes, but the run then agrees with itself; the captures still count 48 |
| driver log removed / zero bytes | 2 / 2 | planned sections are unknown | no |
| driver log says 2 sections, 30 exist | 2 | unplanned sections: 30 folders for 2 planned | no |
| driver log cut after the first section's start | 0 | complete table (it is complete) | - |
| one section gone and the log says 29 | 0 | 29 of 29 | accepted by the design |
| one missing + one stray, log only | 0 | **30 of 30 planned sections** | **yes (2)** |
| same with `--sections` naming the 30 | 2 | 29 of 30 ...; unplanned sections: css-stray | no |
| one missing + a real web-only section of wave35 | 2 | short captures, uneven | no |
| 29 section manifests from wave54-final | 0 | 30 of 30, manifest of 2026-10-12, 594 failing | **yes (3)** |
| folder of another tool, also with `--partial` | 2 | 0 scored cells in 1 sections | no |
| `sections/` empty, also with `--partial` | 2 | 0 scored cells in 0 sections | no |
| a manifest that is `[]` / `null` / has results as a list | 2 | no wpt.results / cannot read | no |
| a null result entry, also with `--partial` | 2 | cannot read ... (8) | no |
| zero-byte manifest / zero-byte document | 2 | cannot read, names the file | no |
| documents of css-break deleted | 0 | lists the 23 failing tests without a document | no |
| documents of css-break without components | 0 | nothing; `share: nothing rare` | slightly |
| documents of all passing tests deleted | 0 | nothing | **yes (4)** |
| iOS captures of one section deleted | 2 | short captures: css-gaps ios 0/48 | no |
| web and iOS pictures zero bytes | 0 | nothing; the scores were made earlier | bounded: the page shows broken pictures |
| blank flag / rule fields absent everywhere | 0 | unknown lines at the end | partly (5) |
| `wptPass` absent everywhere | 0 | 4096 failing | partly (6) |
| tags and conversion notes absent | 0 | tags left out | slightly: the page says "none recorded" |
| a section's `.status` says failed | 0 | nothing | yes (7) |
| top manifest gone | 0 | manifest date unknown | no |
| tried: header only | 0 | `History: 0 tried rows read; ... Every closed wave must have added its rows.` | no, said well enough |
| tried: a test that does not exist | 0 | 0 failing cells marked tried; the test is listed as not scored | no |
| tried: zero bytes | 2 | first line is not the header | no |
| `--no-history` | 0 | HISTORY NOT READ | no |
| `--sections`: one absent / one of 30 only / file missing | 2 / 2 / 2 | 30 of 31 / unplanned sections / no section names | no |
| `--partial` on a complete run | 0 | same table, no PARTIAL: right | no |
| `--top 9999` | 0 | every group is shown | no |

## `backtest`: every input tried

| input | exit | result |
|---|---:|---|
| truncated, zero bytes, `null`, `{}`, a `rank` JSON, `goldens.json` | 2 | refused, "not a target-picker-history/1 file" |
| no waves; one judged wave; a wave with no failing cells; `won` or `tried` key missing | 2 | refused |
| no wins in any wave | 1 | all rules FAIL, "was not shown". Safe side, but nothing says that there was nothing to find |
| no wins in wave 53 only | 0 | rule holds; the `won` column shows 0 |
| every wave smaller than the 150 cells (every order wins everything) | 1 | all rules FAIL. Safe |
| no traits (documents not read) | 1 | rule 1 FAILS. Safe |
| every second win dropped | 0 | holds, `won` 44/6/15; cannot be seen from the file alone. Test B6 pins the committed file |

I found no way to a false pass from an unread file. A wave can not be read as zero wins by omission: a missing list is refused.

## Can a count print as 0 when it was not read?

Yes: `blank` and `score/veto/both` (5), `at risk` (4), and `0 failing` itself (1). Not: `tried` (HISTORY NOT READ, or the row count is printed), platforms, sections.

## Reproduction (findings 1 to 3)

Save as `repro.mjs` in a temp folder `$S`, then from the work tree root: `node $S/repro.mjs $S`.

```js
// run from the work tree root: node repro.mjs <scratch dir>
import fs from 'node:fs'; import {spawnSync} from 'node:child_process';
const W=process.cwd(), S=process.argv[2];
const {makeSynthRun}=await import(`${W}/tools/titan/target-picker-read.mjs`);
const go=(name,spec,after=()=>{})=>{const d=`${S}/${name}`;makeSynthRun(d,spec);after(d);const r=spawnSync('node',['tools/titan/target-picker.mjs','rank',d,'--no-history'],{encoding:'utf8'});
 console.log(`== ${name}: exit ${r.status}`);console.log((r.stdout+r.stderr).split('\n').filter(l=>/^(PARTIAL|TARGET|Nothing|Failing)|REFUSED/.test(l)).map(l=>l.replaceAll(S,'<s>')).join('\n'));};
const doc=[{type:'div',properties:[]}], ok={web:.99,ios:.99,android:.99,doc}, bad={web:.5,ios:.5,android:.5,doc};
const key=(s,n)=>`css/${s}/${n}.html`, tests=(s,l)=>({tests:Object.fromEntries(l.map((v,i)=>[key(s,'t'+i),v]))});
const error=p=>d=>{const f=`${d}/sections/css-a/manifest.json`,m=JSON.parse(fs.readFileSync(f));for(const x of Object.values(m.wpt.results))for(const q of p)if(x.browserRef.diffs[q].ssim<.95)x.browserRef.diffs[q]={error:'unreadable picture'};fs.writeFileSync(f,JSON.stringify(m));};
go('A-errors',{sections:{'css-a':tests('css-a',[ok,ok,bad])}},error(['web-ref','ios-ref','android-ref']));
const log='[gate-driver] run-id=synth sections=2\n[gate-driver] css-a: attempt 1 starting\n[gate-driver] css-b: attempt 1 starting\n';
go('B-missing-plus-stray',{log,sections:{'css-a':tests('css-a',[ok]),'css-stray':tests('css-stray',[ok])}});
go('C-stale-section',{sections:{'css-a':{...tests('css-a',[ok])},'css-b':{...tests('css-b',[ok])}}},d=>['css-a','css-b'].forEach((s,i)=>{const f=`${d}/sections/${s}/manifest.json`,m=JSON.parse(fs.readFileSync(f));m.wpt.runId=['this-run','older-run'][i];fs.writeFileSync(f,JSON.stringify(m));}));
```

Output, trimmed: all three `exit 0`, no PARTIAL, and

    A  Nothing to pick: all 6 scored cells pass, in 1 of 1 planned sections on three platforms.   (3 of 9 cells were unreadable)
    B  Nothing to pick: all 6 scored cells pass, in 2 of 2 planned sections on three platforms.   (css-b is missing)
    C  Nothing to pick: all 6 scored cells pass, in 2 of 2 planned sections on three platforms.   (css-b is of another run)

Findings 4 to 6: copy `wave55-final` (`manifest.json`, `gate-driver`, and per section the manifest, `tests.list`, `per-test-ir` and the three capture folders), then
delete the documents of tests without a failing cell / delete `blankCaptureVsInkedRef` / delete `wptPass` from every comparison, and run `rank`.

## Not checked

The four test environments and the test suite (nothing was changed); a driver log from a resumed run (the `OK already (resume)` line was only read);
an actual writer run on a corrupt picture (only its code was read); Linux.

STATUS: COMPLETE
