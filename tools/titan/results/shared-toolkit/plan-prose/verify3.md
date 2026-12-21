# Lane plan-prose — third independent verification (2026-12-18)

Reviewer closing out the third fix round ("ROUND 3" in `_note.md`). Nothing in the lane was edited; no tracked file was
touched. Every mutation ran on a fresh mirror under `mktemp -d` (gate-common.mjs, gate-testkit.mjs, gate_common.py,
plan-prose.test.mjs, `plan/`, `fixtures/plan-prose/`, `results/wave55-plan/`), one perl edit per mirror, the runner
refusing a no-op edit; the unmutated mirror gives pass 17 · fail 0 · skipped 3. Interpreter
`/opt/homebrew/bin/python3.12` (3.12.12); node 22.21.0. Owned-file digests equal the note's FILES section before and
after this pass (plan-prose.py 25520186…, json-intended-diff.py 1f9f402b…, plan-prose.test.mjs d6e44001…, ten fixtures).

## Short version

- The two tools are RIGHT on every input I fed them, and byte-equal with the frozen wave-55 copies wherever a frozen
  copy exists. All goldens reproduce. The three environments are green with the same count. The tree is clean.
- Every mutant the second reviewer listed under X1 and X2 is now red, and so are the builder's own neighbours.
- But the CLASS behind X1 and X2 (a core verdict branch that can stop working with the whole suite green) still has
  members. Out of 112 mutants run in this pass, 19 survive; 13 of them sit in the verdict code of the two tools. They
  form two groups that are serious by this review's rule (S1, S2 below). Each closes with a few test rows; no tool
  change is needed.

## Verdicts on verify2.md

| id | verdict | what I ran and saw |
|---|---|---|
| X1 | still-open (the listed repro is closed; the class is not) | Reviewer's repro on a mirror: the pair, `rc` alone, the YES/NO text alone → each `pass 16 · fail 1` ("json-intended-diff verdicts on tiny inputs"); was 17 · 0. Eleven more mutants of the intended / appends-only verdict lines are red too (stray forced empty, missing forced empty, missing dropped from `rc`, `or` → `and` in either line, `-` dropped, `~` dropped, `startswith` reversed, rc forced 0, text forced YES, `+` counted as a non-append). Siblings that SURVIVE (17 · 0 · 3, in all three environments, and against the three local-history goldens run by hand): the walk's "id-keyed entry removed" branch (not reported at all, or reported as `+`), and the type guard of the append rule. See S1. |
| X2 | still-open (the three named rules are closed; the class is not) | Reviewer's triple and each edit alone → `pass 16 · fail 1` (the G4 differential); the "unknown block" and "no landing-order block" lines likewise. Eight more mutants on the same three rules are red (`!= 1` → `> 1` / `< 1` for blocks and for units, the revertOrder slice shortened, `before()` off or weakened, landingOrder loop off, block loop cut to 20). Siblings that SURVIVE, in checks 2 and 5 of the same function: the §9 scope of check 2 (four mutants) and the name / anchor half of check 5 (four mutants). See S2. |

For both items the fix did not hide anything: the new rows drive the real CLI, are compared with the frozen copy byte
for byte, and each asserts the RED line it is there for (a variant that did not reach its line fails the test).

## Tests

| environment | command | `# tests` · pass · fail · skipped |
|---|---|---|
| 1 local inputs | `TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/plan-prose.test.mjs` | 20 · 20 · 0 · 0 |
| 2 CI-like | `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/plan-prose.test.mjs` | 20 · 1 · 0 · 19 |
| 3 campaign-like | `bash …/camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/plan-prose.test.mjs` | 20 · 17 · 0 · 3 |

`# tests` equal: yes (20 = 20 = 20). The three skips in environment 3 are the local-history goldens (the mirror has no
`.git`), with the reason printed. Also 20 · 20 · 0 · 0 under `TITAN_PYTHON=/usr/bin/python3` (3.9.6) and under
`LC_ALL=C`. No test reads a run dir or the frozen refs, so nothing depends on which tree's refs or runs win. The
wave-55 inputs the goldens read are byte-equal in W and in the campaign tree (13 files, `cmp`). 0 `plan-prose-*` dirs
left in `$TMPDIR` after the runs.

## Goldens (re-run by hand, bytes compared with `cmp`)

| row | result |
|---|---|
| G1 | exit 0, IDENTICAL to the tracked `wave55-plan/PLAN.md`, sha256 97a81175cdfe95cb… |
| G2 | exit 0, IDENTICAL to `wave55.check.expected.txt` (36 · 43 · 46 · 28) |
| G3 | frozen copy (hash-object 999b19fe = HEAD blob) from a mirror vs shared: 36 blocks compared, 0 differing; `--check` byte-equal, exits 0 / 0 |
| G4 | twelve of the suite's variants rebuilt by hand (block deleted, duplicated, unknown; unit missing, listed twice; no landing-order block; reversed; stale block; citation; §9 row + heading; manifest drift; stray): every one exit 1 / 1, stdout byte-equal. Five of my own, the inputs of S2 (C1 row moved after §10, `## 9.` renamed, C1 row not at the line start, L2 heading with another name, L2 heading indented): exit 1 / 1, byte-equal, the expected RED 2 / RED 5 line present |
| G5 | stale fill: exits 0 / 0, stdout byte-equal, both files equal and equal to the tracked PLAN.md. Refusals (deleted / doubled / unknown): frozen exit 1, shared exit 2, same message, stdout empty, PLAN.md untouched |
| G6 | regen / fix-r4 / fix-r6 vs shared on the mutated plan (10 differences): exits 1/1, 0/0, 1/1, byte-equal. My own input for S1 (planDecisions C4 removed): regen 1/1 and fix-r6 1/1, byte-equal, `appends only: NO — /planDecisions[id=C4]` |
| G7 | exit 0, IDENTICAL to `fix-r4.expectations-diff.txt` |
| G8 | exit 1, IDENTICAL to `stage1-regen.expectations-diff.txt` |
| G9 | exit 1, IDENTICAL to `stage2-regen.expectations-diff.txt` |
| G10–G12 | not reproducible, as the note says (both record headers name 8fbfc83a…, which no reachable commit holds); not re-run |

`goldensReproduced`: yes.

## Tree state

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: no line.
- `git status --short -- 'tools/titan/results/wave5*'`: empty. No `wave56-*` path in W.
- `git status --short | grep -v '^??'`: empty (no tracked file modified). `… | grep -v '^?? tools/titan'`: empty (nothing
  outside tools/titan). No `runs` link at the top of W, no `tools/titan/runs`, no `tools/wpt`.
- No `__pycache__`, `.pyc` or symlink under `plan/` or `fixtures/plan-prose/` (48 KB), none beside `gate_common.py`.
- Forward-use grep: 3 hits, all `#` comment lines. No `runs/wave<NN>-` spelling on a code line of the test.

## Mutations (112 mutants, 93 red, 19 survivors)

Red, by area (each: at least one named test red on its own mirror):
- the reviewer's nine (X1 ×3, X2 ×6);
- plan-prose `check()` — 38: block count (`> 1`, `< 1`, first 20 only), stale block off, check 2 off, both check-3
  lines off, the citation regex without each platform / each verdict letter / `re.escape` / `.html`, unit count `< 1`,
  "not a revert unit" off, `before()` off and weakened, landingOrder loop off, landingRules loop off, the `*` side,
  check 5 off, check 7 without `re.M` and on half the text and without its first / third / last pattern, the three
  check-6 branches and `cu` ignored, exit always 0, HOLDS text always, `hand = text`, `--` lines read as units,
  `want` cut to one unit per lane;
- json-intended-diff verdict and walk — 20: listed under X1 above, plus list-length guard off, added ids dropped, a
  number change ignored, removed key dropped, added key dropped, id-keyed recursion off, list recursion off, `changed`
  without `-` / without `+`;
- round 3's own code — 26: fill refusals (missing only, dup only, unknown left as is, dup `> 2`), cells-run check off
  and its message without the path, runOfRecord fallback (always, on falsy, type check skipped), `""` accepted,
  planProse-object and lanes-object refusals off, fill-target guard off, encode after open, both stream guards
  → `if True`, both catch-alls → exit 1, both usage handlers → exit 1, both `TITAN_DEBUG` branches always on, the
  import refusal → exit 1, the duplicate-id check (before side only, `or` → `and`), landing-rule unit check off.

Survivors:

| # | file | mutant | where it belongs |
|---|---|---|---|
| 1 | json-intended-diff.py | id-keyed walk: `if k not in yi:` → `pass` (a removed entry is not reported) | S1 |
| 2 | json-intended-diff.py | same line: the removed entry appended as `('+', p, None, xi[k])` | S1 |
| 3 | json-intended-diff.py | append rule: `not (isinstance(x, str) and isinstance(y, str) and y.startswith(x))` → `not cut(y).startswith(cut(x))` | S1 |
| 4 | json-intended-diff.py | same: `not (str(y).startswith(str(x)))` | S1 |
| 5 | json-intended-diff.py | same: only `y` must be a string (`x if isinstance(x, str) else ''`) | S1 |
| 6 | plan-prose.py | check 2: `.split('\n## 10.', 1)[0]` dropped (§9 runs to the end of the file) | S2 |
| 7 | plan-prose.py | check 2: `sec9 = hand` (a row anywhere counts) | S2 |
| 8 | plan-prose.py | check 2: the row regex without its `^` anchor | S2 |
| 9 | plan-prose.py | check 2: skipped when the plan has no `## 9.` heading | S2 |
| 10 | plan-prose.py | check 5: the heading regex without `{re.escape(name)}\b` (any name after `### L<n> · `) | S2 |
| 11 | plan-prose.py | check 5: the heading regex without its `^` anchor | S2 |
| 12 | plan-prose.py | check 5: the heading searched in `text` instead of `hand` | S2 |
| 13 | plan-prose.py | check 5: the heading regex without the closing `\b` | S2 |
| 14 | json-intended-diff.py | duplicate-id refusal: after side only (`if len(yi) != len(y)`) | M1 |
| 15 | json-intended-diff.py | stream guard off for stdout only | M2 |
| 16 | plan-prose.py | `TITAN_DEBUG` branch → never | M3 |
| 17 | json-intended-diff.py | `TITAN_DEBUG` branch → never | M3 |
| 18 | plan-prose.py | catch-all message: `str(e).splitlines()[0]` → the whole message | M3 |
| 19 | plan-prose.py | check 6 run on the first and the last three manifest units only | not counted: the mutant is a sampling of the input, not a plausible regression |

By group: S1 five, S2 eight, M1 one, M2 one, M3 three, not counted one. Round 3's own code (the fill refusals, the
cells-run check, the runOfRecord typing, the stream guards, the import refusal, the encode-before-open, the duplicate-id
refusal, the one-line catch-all): 26 red, 5 survivors (rows 14–18), all outside the verdict and outside a refusal that
protects a file.

## New findings

### Serious — the class of X1 / X2 still has members (the tools are right today; no test would notice if they stopped)

Mirror helper used by both commands (the second reviewer's):

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
mk() { M=$(mktemp -d); mkdir -p $M/tools/titan/results $M/tools/titan/fixtures; cp $W/tools/titan/{gate-common.mjs,gate-testkit.mjs,gate_common.py,plan-prose.test.mjs} $M/tools/titan/; cp -R $W/tools/titan/plan $M/tools/titan/; cp -R $W/tools/titan/fixtures/plan-prose $M/tools/titan/fixtures/; cp -R $W/tools/titan/results/wave55-plan $M/tools/titan/results/; echo $M; }
```

- **S1 — json-intended-diff: a REMOVED plan decision can go unreported, and a number that grows by a digit can be
  called an append, with the suite green.** No test anywhere removes an entry from an id-keyed list (the G6 mutation
  adds `Z1` and edits entry 0; the tiny inputs add `C2`; the three history records hold no `- …[id=…]` line), so the
  three lines of that branch never run. The append rule's "both are strings" guard is reached only with a value that
  is not a prefix anyway (`1 → 2`, `null → 0.95`).
```
M=$(mk); perl -0pi -e 's/if k not in yi:\n                out\.append\(\(.-., p, xi\[k\], None\)\)/if k not in yi:\n                pass/; s/not \(isinstance\(x, str\) and isinstance\(y, str\) and y\.startswith\(x\)\)/not cut(y).startswith(cut(x))/' $M/tools/titan/plan/json-intended-diff.py
(cd $M && env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test tools/titan/plan-prose.test.mjs 2>&1 | grep -E '^# (pass|fail|skipped)')
echo '{"floor":0.9,"planDecisions":[{"id":"C1"},{"id":"C2"}]}' > $M/a.json; echo '{"floor":0.95,"planDecisions":[{"id":"C1"}]}' > $M/b.json
for t in $M $W; do /opt/homebrew/bin/python3.12 -B $t/tools/titan/plan/json-intended-diff.py $M/a.json $M/b.json L $M/a.json --appends-only > $M/o.txt; echo "exit $? $(tail -1 $M/o.txt)"; done
```
  → `# pass 17 # fail 0 # skipped 3`; the mutant: `exit 0 # appends only: YES`; the real tool:
  `exit 1 # appends only: NO — /floor, /planDecisions[id=C2]`. Each edit survives alone. With `--intended
  {"paths": {}}` and wave 55's plan minus `C4`, the first mutant prints `exactly the intended set: YES`, exit 0 (real:
  NO, exit 1) — the sentence of X1, for a `-` path instead of a `~` path.
  Closing it: three cases in "verdicts on tiny inputs" — an id removed (`- /planDecisions[id=C1]`, appends-only NO,
  and stray under `--intended`), `{"k": 1}` → `{"k": 12}` (NO — /k), `{"s": 7}` → `{"s": "7 and more"}` (NO — /s).
  The frozen copies agree with the shared tool on the first today (G6 row above).

- **S2 — plan-prose `--check`: check 2 can stop looking only at §9, or stop firing when §9 is missing, and check 5
  can accept any name after `### L<n> · `, with the suite green.** The one check-2 variant renames a row inside §9; the
  one check-5 variant replaces the `·`. Wave 55's own §9 says a later decision "records it in §10", so a row that sits
  only in §10 is an input a wave can produce.
```
M=$(mk); perl -0pi -e 's/sec9 = hand\.split\(.\\n## 9\.., 1\)\[1\]\.split\(.\\n## 10\.., 1\)\[0\] if .\\n## 9\.. in hand else ../sec9 = hand/; s/· \{re\.escape\(name\)\}\\b., hand, re\.M\)/· \x27, hand, re.M)/' $M/tools/titan/plan/plan-prose.py
(cd $M && env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test tools/titan/plan-prose.test.mjs 2>&1 | grep -E '^# (pass|fail|skipped)')
D=$M/tools/titan/results/wave55-plan
/opt/homebrew/bin/python3.12 -B - $D/PLAN.md <<'EOF'
import re, sys
f = sys.argv[1]; t = open(f, encoding='utf-8').read()
i9, i10 = t.index('\n## 9.'), t.index('\n## 10.')
row = re.search(r'\n\| C1 \|[^\n]*', t[i9:i10]).group(0)                    # the C1 row leaves §9 and is typed after §10
t = t[:i9] + t[i9:i10].replace(row, '', 1) + t[i10:] + row + '\n'
t = re.sub(r'\n### L2 · [^\n]*', '\n### L2 · some-other-name', t, count=1)   # the L2 heading carries another name
open(f, 'w', encoding='utf-8').write(t)
EOF
for t in $M $W; do (cd $D && /opt/homebrew/bin/python3.12 -B $t/tools/titan/plan/plan-prose.py --check --exp expectations.json --prose $W/tools/titan/fixtures/plan-prose/wave55.prose.json PLAN.md > $M/o.txt; echo "exit $? $(grep -c '  RED  ' $M/o.txt) RED · $(tail -1 $M/o.txt)"); done
```
  → `# pass 17 # fail 0 # skipped 3`; the mutant: `exit 0 0 RED · plan-prose --check: HOLDS`; the real tool:
  `exit 1 2 RED` (`2. §9 has no hand-written row for planDecisions C1`, `5. no "### L2 · cbb-android" heading`).
  Separately: with `## 9.` renamed, the real tool prints 43 RED 2 lines and the "skip when §9 is absent" mutant HOLDS.
  Closing it: five rows in the G4 variants table (the C1 row moved after §10; `## 9.` renamed; `| C1 |` not at the
  line start; `### L2 · <another name>`; the L2 heading indented). All five are byte-equal between the frozen and the
  shared tool today (G4 row above).

Lesser than X1 / X2 as first reported (there a whole rule could be switched off; here it is a branch or one half of a
rule), but they are the same kind and the rule of this review counts a surviving mutant of the verdict code as serious.

### Minor (7)

- **M1 — the duplicate-id refusal is pinned on the after side only.** `if len(yi) != len(y):` alone leaves pass 17:
  both test cases repeat an id in "after". With `before = [{C1,x},{C1,y}]`, `after = [{C1,y}]` that mutant prints
  `appends only: YES`, exit 0; the real tool exits 2. (The note's mutant 96 is the other direction and is red.) No plan
  repeats an id.
- **M2 — json-intended-diff's stdout guard is pinned only by a usage run**, which exits 2 either way. A verdict run
  with `>&-` is not tested (the `2>&-` one is).
- **M3 — the `TITAN_DEBUG` stack is never exercised** in either tool (a "never print" mutant survives), nor is the
  "first line only" of the catch-all message in plan-prose.
- **M4 — with stderr closed, a refusal's text goes to STDOUT.** `print(..., file=sys.stderr)` with `sys.stderr` None
  falls back to `sys.stdout`: `plan-prose.py --check 2>&- > rec.txt` leaves the usage line and `REFUSED — …` in
  rec.txt (exit 2, so the code is right).
- **M5 — a cells snapshot whose `cells` is a list (not an object) is judged, not refused:** `--check` prints RED 1 /
  RED 3 lines and exits 1 instead of 2. `cells.mjs` never writes that.
- **M6 — a `NaN` literal makes two identical files differ** (`NaN != NaN`): `# 1 difference(s)`, `appends only: NO`,
  exit 1 on `a.json a.json`. Python's parser accepts the literal; the frozen copies behave the same; no generator
  writes it.
- **M7 — note drift.** FOLLOW-UPS does not say that check 2 keys on the literal headings `## 9.` / `## 10.` (wave
  55's numbering, kept for byte identity): a wave whose PLAN.md numbers its decisions section differently gets one RED
  2 per decision id. MUTATIONS line 96 reads as if both sides of the duplicate check were proven (M1).

Deferred acceptably (in the note's FOLLOW-UPS, re-checked): a reader that closes the pipe early gets Python's exit 120
(`--check … | true` → 120, with Python's own two-line "Exception ignored" on stderr); refusals about a defaulted input
print the resolved path.

## What I did not do

- No run on Linux. The CI claim rests on environment 2, on the git-less mirror (17 pass · 3 skip) and on 3.9.6 /
  3.12.12 on this Mac.
- G10–G12 were not re-run (no inputs exist); I read the two record headers only.
- My scratch (the mutation runner, the golden dirs, one camp-sim mirror) was under `mktemp -d` and is removed.
