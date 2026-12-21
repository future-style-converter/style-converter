# Skeptic review — lane control-check

Reviewed 2026-12-18 against W HEAD 919db670, node v22.21.0, sharp 0.35.6.
Owned-file digests at review time equal the note's FILES table (all seven).
Nothing in W was edited; every mutation and every frozen-copy run happened
under `mktemp -d`. `git status --short -- 'tools/titan/results/wave5*'` was
empty before and after.

Common setup for the commands below:

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
export TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP
CC=$W/tools/titan/control-check.mjs
```

## Verdict

No blocking finding. The tool agrees with the frozen copies byte for byte on
every input I could feed both, and every GOLDENS row reproduces. One major
finding (the wire rule is not pinned by any test although the note says it
is), seven minor ones (six inherited behaviours the note does not list, one
buffering difference from the frozen copies).

## What held

1. Tests: `node --test tools/titan/control-check.test.mjs` → `# tests 17 # pass 17 # fail 0 # skipped 0`;
   `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test …` → `# tests 17 # pass 14 # fail 0 # skipped 3`.
2. GOLDENS rows, re-run and compared with `cmp`:
   - G1 `node $CC wave55-open wave55-final --wave 55 --json g1.json > g1.txt 2>&1` → exit 0; txt 14067 B and json 32657 B identical to `wave55-gate/final/control-final-union.{txt,json}`.
   - C1 / C2 `--no-plan` on the two calibration pairs → exit 0 / 1; the projected lines equal calibration §1 (5 lines) and §2 (6 lines, 86 / 0).
   - C3b `--no-plan --lane L1` → exit 2, stderr equals the §3 line-2 text.
   - O `wave54-final wave55-open --wave 54` → exit 0; equal to `wave55-gate/control-open.{txt,json}` after the v1-keys projection. The frozen wave-54 copy, run from a mirror on the same pair, reproduces that record raw.
   - D56r both pairs: stdout, stderr, exit and json identical to the vendored wave-56 copy (9306 / 12088 B and 18112 / 37717 B).
   - The vendored `control-check.mjs.txt` and `control-check.calibration.txt` are byte-identical to the campaign tree's files today; `git hash-object` gives e9b45122….
3. A proof the builder did not run — frozen copy (scratch mirror built with `git archive HEAD … | tar -x`, `tools/titan/runs` linked inside the mirror) against the shared tool, stdout + stderr + exit + `--json` compared:
   - frozen wave-55 copy vs `--wave 55`: union and each of the seven lanes on wave55-open → wave55-final; union on wave54-final → wave55-open, wave54-final → wave55-final, and both pairs reversed; `--sections css-lists,CSS2`; `--sections css-text --lane L6-android-paint-order`; a mistyped section; an unknown lane. 16 cases, 0 differences.
   - vendored wave-56 copy vs `--no-plan`: wave54-final → wave55-final, the reversed closing pair, a two-section subset, and the partial run wave56-open as post (scope refusal, and `--sections CSS2`), wave35-webmap as pre (scope refusal). 8 cases with the two D56r rows, 0 differences.
   - frozen wave-53 and wave-54 copies vs `--wave 53` / `--wave 54` under the v1-keys projection: 8 cases; 6 equal, 2 differ only in section order for `--sections css-text,css-lists` (the v1 copies walk sections sorted, wave 55 onward walks them as typed — the shared tool equals the wave-55 copy there).
   - synthetic runs, frozen 55 / 56 vs shared: test names with `( ) + [ ] ? * $ ^ | \`, a space, NFD and CJK characters and an emoji, a section and a lane id with regex-special characters, a plan without probeDecisions / ringFenced / may-move, empty carrier lists, a revert without carriersWithdrawn, no tests.list, `.DS_Store` in sections/, both runs with an empty sections/, a platform folder absent or empty on both sides, a carrier whose size changed, wire documents and a per-test-ir folder on one side only, IR documents that are `[]`, re-indented, or carry numeric / null ids. 24 cases, 0 differences. Three more inputs (a corrupt PNG, an unparsable IR document, an IR document holding `null`) crash both tools with exit 1; they differ only in what reached stdout first (S7).
4. Forward use: `grep -nE 'wave[0-9]{2}'` on both tool files hits comment lines only. No default plan, lane or run id. The only wave-55 text on a code line is the `(L6 band: …)` label, which the note lists.
5. CLI through a symlink in `$TMPDIR`: no arguments, each of the six value flags without its value, an unknown run (both roots named), `--wave 77` and a missing `--exp` (full path named), `--exp` with `--wave`, `--wave` with `--no-plan`, one or three positionals, `--help`, `--noplan` — all exit 2 with the usage line.
6. Write discipline: run from a copy in a temp tree with cwd in an empty temp folder, the tool created only the `--json` file (absolute and relative); nothing new under the copy, the run folders, or `tools/titan/results/wave5*`.
7. `git status --short --ignored -- tools/titan` has no `!!` line; no symlink under `fixtures/control-check`; the wave-56 `literalRunReferences` guard (read with `git show campaign/wave56-corpus-run:tools/titan/corpus-run.mjs`) returns no hit on the three lane files; `gate-testkit.test.mjs` passes with this lane's goldens.json (8 / 8).
8. Six of the note's mutations re-applied to copies (#1, #6, #13, #14, #16, #17): each fails the test the note names.
9. Reading for portability: no shell, no git call, no child `node --test`, no pattern built from input.

## Findings

### S1 (major) — the wire rule is not pinned: six mutations of it pass all 17 tests

The note (TESTS, item 6) and the test file header say test 6 covers "wire
renumber / unexplained shift / (LEAK) tag / vanished doc". No fixture has a
shift the earlier content changes do not explain, a content change under an
explained shift, a new wire document, or a tests.list order that differs from
alphabetical order. The real pairs have 0 content-changed wire documents, so
the local goldens do not reach the rule either. Each mutation below survives
with and without the local runs; three of them turn a wire leak into
"renumbered" or leave it unread.

```
m=$(mktemp -d); mkdir -p $m/tools/titan/results/wave55-gate $m/tools/titan/fixtures
cp $W/tools/titan/{gate-common,gate-testkit,score-gate,control-check,control-check-lib,control-check.test}.mjs $m/tools/titan/
cp -R $W/tools/titan/fixtures/control-check $m/tools/titan/fixtures/
cp $W/tools/titan/results/wave55-gate/control-check.mjs $m/tools/titan/results/wave55-gate/
ln -s $W/node_modules $m/node_modules
mutate() { node -e 'const fs=require("fs");const [f,a,b]=process.argv.slice(1);const s=fs.readFileSync(f,"utf8");if(s.split(a).length!==2)throw new Error("from-string not unique");fs.writeFileSync(f,s.replace(a,()=>b))' "$m/tools/titan/control-check-lib.mjs" "$1" "$2"; env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test $m/tools/titan/control-check.test.mjs | grep -E '^# (pass|fail|skipped)' | tr '\n' ' '; echo; cp $W/tools/titan/control-check-lib.mjs $m/tools/titan/control-check-lib.mjs; }
mutate 'Number.isFinite(shift) && shift === runShift && shift !== 0' 'Number.isFinite(shift) && shift !== 0'
mutate 'Number.isFinite(shift) && shift === runShift && shift !== 0' 'Number.isFinite(shift) && shift === runShift'
mutate 'if (a && norm(a) === norm(b) && Number.isFinite(shift)' 'if (a && Number.isFinite(shift)'
mutate 'if (io.exists(fa) && io.sha1(fa) === io.sha1(fb)) continue;' 'if (!io.exists(fa) || io.sha1(fa) === io.sha1(fb)) continue;'
mutate 'files.sort((x, y) => rank(x) - rank(y) || x.localeCompare(y));' 'files.sort((x, y) => x.localeCompare(y));'
mutate '?? 1e9;' '?? -1;'
```

Each line prints `# pass 14 # fail 0 # skipped 3`. With the campaign runs set
(same mutations through a copy of the builder's file list) each gave 17 pass,
0 fail. As a control, the note's mutation #6 through the same `mutate`
function prints `# pass 11 # fail 3 # skipped 3`. Meaning of the six, in order: an unexplained shift is accepted as
renumbered; a byte-different document with shift 0 is called renumbered;
content need not be equal once ids are stripped; a wire document absent
before is skipped instead of read as a change; tests.list order is ignored;
documents tests.list does not name sort first.

### S2 (minor) — two scope clauses are not pinned either

Same harness as S1:

```
mutate 'comparedPerSec[sec] === 0 && !(out.leaks.some((l) => l.sec === sec))' 'comparedPerSec[sec] === 0'
mutate 'const scope = only ? [...only] :' 'const scope = only ? [...only].sort() :'
```

Both print `# pass 14 # fail 0 # skipped 3`. The first makes a section whose
captures are all one-sided leaks refuse (exit 2) instead of fail (exit 1);
the second changes the row order of a multi-section `--sections` run, which
is the one place the wave-53/54 copies and the wave-55 copy differ.

### S3 (minor, inherited) — the verdict depends on the process locale

Wire documents that tests.list does not name are ordered with
`localeCompare`, and the renumbering rule depends on that order.

```
T=$(mktemp -d); for r in a b; do mkdir -p $T/$r/sections/s/screenshots $T/$r/sections/s/per-test-ir; echo x > $T/$r/sections/s/screenshots/c.png; done
echo '{"components":[{"id":"d-1"}]}' > $T/a/sections/s/per-test-ir/ä.json; echo '{"components":[{"id":"d-2"}]}' > $T/a/sections/s/per-test-ir/z.json
echo '{"components":[{"id":"d-2"}]}' > $T/b/sections/s/per-test-ir/ä.json; echo '{"components":[{"id":"d-2"},{"id":"d-3"}]}' > $T/b/sections/s/per-test-ir/z.json
echo '{"unionWireCarriers":["z"]}' > $T/plan.json
LC_ALL=en_US.UTF-8 node $CC $T/a $T/b --exp $T/plan.json | tail -1; LC_ALL=sv_SE.UTF-8 node $CC $T/a $T/b --exp $T/plan.json | tail -1
```

en_US: `CONTROL FAILED: 0 capture(s) and 1 wire document(s) …` (exit 1).
sv_SE: `CONTROL HOLDS …` (exit 0). The frozen copies do the same. It is
dormant on the three local runs: all 1435 IR documents of wave54-final,
wave55-open and wave55-final are named in tests.list and are ASCII.

### S4 (minor, inherited, not in FOLLOW-UPS) — two runs with an empty sections/ hold

```
T=$(mktemp -d); mkdir -p $T/a/sections $T/b/sections; node $CC $T/a $T/b --no-plan; echo "exit $?"
```

Prints three `total …: 0 compared` lines, `wire: 0 documents compared`, then
`CONTROL HOLDS`, exit 0. The "a section that compared 0 captures is a
refusal" rule never fires when the scope has no section at all. Same in the
frozen wave-55 and wave-56 copies.

### S5 (minor) — a repeated value flag is silently dropped

```
node $CC $T/a $T/a --no-plan --sections s --sections typo > /dev/null; echo $?      # 0; "typo" is never looked at
echo '{"unionWireCarriers":[]}' > $T/plan2.json
LC_ALL=sv_SE.UTF-8 node $CC $T/a $T/b --exp $T/plan.json --exp $T/plan2.json > /dev/null; echo $?   # 0
LC_ALL=sv_SE.UTF-8 node $CC $T/a $T/b --exp $T/plan2.json --exp $T/plan.json > /dev/null; echo $?   # 1
```

(`$T` from S3.) "Exactly one of --exp / --wave / --no-plan" is enforced
across the three flags but not for the same flag given twice; the first
wins and the verdict follows the order.

### S6 (minor) — inputs accepted that should refuse

```
node $CC $T/a $T/a --exp $T/plan.json --lane constructor > /dev/null; echo $?   # 0 (with `--lane nope`: exit 2, "no lane nope …")
echo null > $T/null.json; node $CC $T/a $T/a --exp $T/null.json | tail -1          # CONTROL HOLDS: a plan file holding null, [], "x" or 0 reads as an empty plan, no banner
(cd $T && node $CC $T/a $T/a --no-plan --json "" > /dev/null; echo $?; ls)         # 0, and no JSON file anywhere
```

`--lane constructor` / `toString` / `__proto__` find an inherited property
and run as a lane with no carriers (the frozen copies crash there). An empty
`--json`, `--lane` or `--sections` value is read as "flag absent" (inherited).
All three err toward more leaks, never fewer.

### S7 (minor) — unhandled errors exit 1 (the leak code) with a raw stack; a crash mid-run prints no rows

```
T2=$(mktemp -d); for r in a b; do mkdir -p $T2/$r/sections/s1/screenshots $T2/$r/sections/s2/screenshots; echo x > $T2/$r/sections/s1/screenshots/c.png; done
echo x > $T2/a/sections/s2/screenshots/c.png; echo y > $T2/b/sections/s2/screenshots/c.png
node $CC $T2/a $T2/b --no-plan > $T2/out.txt 2> $T2/err.txt; echo "exit $? stdout $(wc -c < $T2/out.txt) B"   # exit 1, stdout 0 B, sharp stack on stderr
node $CC $T/a $T/a --no-plan --json $T/no/such/out.json; echo $?                                             # totals, then an ENOENT stack, exit 1, no verdict line
echo '{"unionCaptureCarriers":["x"]}' > $T/bad.json; node $CC $T/a $T/a --exp $T/bad.json; echo $?           # TypeError stack, exit 1
```

The frozen copies crash the same way with the same exit code, but they
print as they go: on the corrupt-PNG input the wave-56 copy shows the banner
and the rows read so far, the shared tool (which buffers every line until
the engine returns) shows nothing on stdout. Not in the note.

### S8 (minor, inherited) — a carrier whose size changed is printed as MISSING and the control holds

```
T3=$(mktemp -d); node -e '
const sharp=require(process.argv[1]+"/node_modules/sharp"),fs=require("fs"),p=require("path");
(async()=>{for(const [r,w] of [["a",4],["b",5]]){const d=p.join(process.argv[2],r,"sections/s/android-screenshots");fs.mkdirSync(d,{recursive:true});await sharp({create:{width:w,height:4,channels:4,background:"red"}}).png().toFile(p.join(d,"t.png"));}})()' $W $T3
echo '{"unionCaptureCarriers":{"android":["t"]}}' > $T3/plan.json
node $CC $T3/a $T3/b --exp $T3/plan.json; echo "exit $?"
```

Prints `MISSING  t  size 4x4 vs 5x4 (a carrier: it may change, never vanish)`
and then `CONTROL HOLDS`, exit 0. The note's FOLLOW-UP describes this printer
quirk for may-move and ring-fenced captures only ("printed as LEAK"); for a
carrier the line says MISSING, which elsewhere means exit 2.

## Observations that are not findings

- `--sections` order: as typed (wave 55 onward), not sorted (waves 53/54). The O projection does not exercise it; the shared tool matches the wave-55 copy.
- Closing the reader early (`… | head -1`) makes node exit 1 with EPIPE; the frozen wave-55 copy does the same.
- With a runs root that holds wave55-open and wave55-final but not wave54-final, tests 16 and 17 fail by the three-state rule (15 pass, 2 fail). The note discloses this under DEVIATIONS.
- The test never removes its `control-check-*` folder under `os.tmpdir()` (about 1.4 MB per run); `score-gate.test.mjs`, the model, does not either.
