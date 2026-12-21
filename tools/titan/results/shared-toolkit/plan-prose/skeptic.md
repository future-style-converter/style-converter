# Lane plan-prose — skeptic findings (2026-12-18)

Reviewer run, independent of `_note.md`. Everything below was executed; nothing is taken from the note.
Interpreter `/opt/homebrew/bin/python3.12` (3.12.12) unless stated. All commands run from the worktree root `W`.
No lane file and no tracked file was edited; mutations were applied to copies under `mktemp -d` only. Owned-file
digests after the review equal the note's (`plan-prose.py e57f717c…`, `json-intended-diff.py 878f47fc…`).

## Verdict

The port is faithful. The shared tools and the frozen wave-55 copies printed the same bytes on every input I could
feed both (11 historical plan states, 27 broken variants, 15 other diff pairs, 1038 random diff pairs). No blocking
finding. Three majors (two forward-use defects in code paths the lane added or carried, one test-coverage hole) and
five minors.

## What held (re-run, not trusted)

| check | command (abridged) | result |
|---|---|---|
| tests, local inputs | `TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/plan-prose.test.mjs` | `# tests 18 · pass 18 · fail 0 · skipped 0` |
| tests, bare | `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/plan-prose.test.mjs` | `# tests 18 · pass 1 · fail 0 · skipped 17` |
| tests, py 3.9 / `LC_ALL=C` / other cwd | `TITAN_PYTHON=/usr/bin/python3 …`, `LC_ALL=C LANG=C …`, `cd /private/tmp && node --test $W/…` | 18 / 18 each |
| tests, no git history (scratch copy of the tree) | copy of `tools/titan/{gate-common.mjs,gate-testkit.mjs,gate_common.py,plan,plan-prose.test.mjs,fixtures/plan-prose,results/wave55-plan}` | `pass 15 · skipped 3` (the CI shape) |
| G1 | `plan-prose.py --fill --out $S/PLAN.md --exp …/wave55-plan/expectations.json --prose …/wave55.prose.json; cmp` | IDENTICAL, sha256 `97a81175…`, exit 0 |
| G2 | `plan-prose.py --check --wave 55 --prose …/wave55.prose.json \| cmp - fixtures/plan-prose/wave55.check.expected.txt` | IDENTICAL, exit 0 |
| G7 | `git show 611c9f93:…/expectations.json`, `4e789976:…`, generator `4e789976:…/plan-build.py`; flags from goldens.json; `cmp` with `fix-r4.expectations-diff.txt` | IDENTICAL, exit 0 |
| G8 | `55dd4cd9` → `821eb727`, `--appends-only`; `cmp` with `stage1-regen.expectations-diff.txt` | IDENTICAL, exit 1 |
| G9 | `821eb727` → tracked HEAD file; `cmp` with `stage2-regen.expectations-diff.txt` | IDENTICAL, exit 1 |
| G10 / G11 | sha256 of `expectations.json` at each of the 7 commits `git log --all` lists for it | 6 distinct digests, none is `8fbfc83a…`: NOT REPRODUCIBLE stands |
| frozen blob shas | `git rev-parse HEAD:<path>` and `git hash-object <path>` for the four frozen sources | equal to `goldens.json` `frozenSources` |
| allowlist fixture | frozen `INTENDED` dict evaluated from a copy of `regen.expectations-diff.py` vs `wave55.regen.intended.json` `paths` | 26 = 26, equal, same order |
| forward-use grep | `grep -nE 'wave[0-9]{2}' tools/titan/plan/*.py` | 3 hits, all `#` comment lines |
| run-literal guard | wave 56's `literalRunReferences` regex (from `c3d20ff9:tools/titan/corpus-run.mjs`) over `plan-prose.test.mjs` | 0 hits |
| ignored files | `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan \| grep '^!!'` (before and after the review) | empty |
| per-wave history | `GIT_OPTIONAL_LOCKS=0 git status --short -- 'tools/titan/results/wave5*'` | empty |
| symlinks, bytecode | `find tools/titan/fixtures/plan-prose tools/titan/plan -type l -o -name '*.pyc' -o -name __pycache__` | none |
| write discipline | tools run from a copy of the tree, file list + sha256 before / after: `--check`, `--render`, `--fill --out`, the diff tool | only the two `--out` files appeared (with `-B`) |
| CLI through a symlink, no args | `ln -s` of each tool into `mktemp -d`, run with 3.12 and 3.9 | exit 2 + usage line, both tools |
| refusals | 22 invocations: flag without value (`--exp --wave --prose --render --cells --out --intended --record`), `--exp` + `--wave`, `--wave 99`, `--wave 5`, `--wave wave55`, missing plan / prose / PLAN.md / cells / manifest / report, no mode, two modes, two positionals, `--help`, `--wave=55` | exit 2 each, message names the path searched |

### Proofs the builder did not run

1. **Eleven historical plan states** (`git archive <sha> tools/titan/results/wave55-plan` for 611c9f93, 4e789976,
   55dd4cd9, b4f64963, 00201165, 821eb727, 5a4ab5d4, 26cd6610, 334e2fde, 56595fa7, a589df68), frozen oracle = the
   HEAD blob 999b19fe copied into each mirror. Per state: `--check PLAN.md`, `--render` of all 36 blocks, `--fill` on
   separate copies. Result: stdout, exit code and filled file byte-equal in all 11 (two states are RED in both:
   00201165 with 11 RED lines, 5a4ab5d4 with 1).
2. **27 broken variants of the wave-55 inputs**, applied identically to a frozen and a shared mirror, `--fill` then
   `--check`: the three specific-unit landing rules (C7 twice, NB-ios < U3-ios), C10, no landing-order block, an
   unknown lane in it, a unit not in the plan, duplicated / unknown / missing gen block, a missing lane heading, a
   contingency with kind `unit`, a manifest unit of an unknown lane, a §9 row removed, a decision id `Z.9+` with `|`
   and a newline, arms with and without `against`, probe note keys, 400 cells removed, every verdict flipped, seven
   stray counts, citation look-alikes, reversed revertOrder / landingOrder, empty carriers, non-ASCII and pipes in
   fields, a CRLF report. Result: 0 differing steps of 40 (including the shared `KeyError: 'L9'` traceback).
3. **json-intended-diff on 15 other pairs** (seven adjacent history pairs, three reversed, wave 54 ↔ wave 55,
   wave 53 → wave 54, the synthetic plan → wave 55, a file against itself) × the three frozen scripts: 45 / 45
   byte-equal with equal exit codes.
4. **Random differential**: 500 random JSON pairs × 3 formats (id-keyed lists, nulls, non-ASCII, non-dict roots).
   1038 runs where the frozen script did not crash: 0 mismatches. In the other 462 both crash with the same
   exception (the frozen copy prints as it goes, the shared one buffers, so partial stdout differs; exit 1 in both).

### Mutation spot-check (on a scratch copy of the tree)

Seven of the note's mutations re-applied: #1, #2, #5, #8, #10, #13, #15. Each turned its test red.

## Findings

### S1 — major — a mistyped landing rule is silently never enforced; `--check` prints HOLDS

The wave-55 ordering rules were code (`SHORT['L4']` raised on a typo). They are now data, and three kinds of
mistake in that data switch a rule off without a word. Only an absent lane is refused.

```
PY=/opt/homebrew/bin/python3.12; P=$PWD/tools/titan/plan/plan-prose.py; SYN=$PWD/tools/titan/fixtures/plan-prose/synthetic
T=$(mktemp -d); cp $SYN/* $T/
$PY -B -c "import json,sys;p=sys.argv[1];e=json.load(open(p));e['planProse']={'landingRules':[{'before':'L2','after':'L1','why':'no colon'}]};json.dump(e,open(p,'w'))" $T/expectations.json
$PY -B $P --fill --exp $T/expectations.json >/dev/null; $PY -B $P --check --exp $T/expectations.json > $T/o; echo "exit $?"; tail -1 $T/o
```

- actual: `exit 0`, `plan-prose --check: HOLDS`.
- control, the same rule spelled `L2:*` / `L1:*`: `exit 1`, two `RED  4. L2 U… must land before L1 U1` lines.
- same silent HOLDS with the key misspelled `landingRule` (unknown `planProse` keys are ignored) and with a unit
  that never existed (`L2:U9`).
- expected: exit 2 for a side that is not `L<n>:<unit>` or `L<n>:*` and for an unknown prose key. A unit that is
  absent must stay vacuous (wave 55 relies on it after a revert), but a unit that is in neither `revertUnits` nor
  `contingencyUnits` of its lane can be refused.

### S2 — major — a plan with a lane `L10` (or any id that is not `L<one digit>-…`) can never HOLD

`check()` reads the landing-order block with `(L\d) ` (one digit). `--fill` writes `L10 U1`, `--check` then cannot
read it back. Inherited from wave 55 (seven lanes), not listed under FOLLOW-UPS, and fixing it (`L\d+`) does not
touch a wave-55 byte.

```
T=$(mktemp -d); cp $SYN/* $T/
sed -i.bak -e 's/L2-beta-lane/L10-beta-lane/g' -e 's/L2:\*/L10:*/' $T/expectations.json
sed -i.bak -e 's/"lane": "L2"/"lane": "L10"/' -e 's/L2:U1/L10:U1/' $T/landing-manifest.json
sed -i.bak -e 's/gen:L2-/gen:L10-/' -e 's/^### L2 /### L10 /' $T/PLAN.md
$PY -B $P --fill --exp $T/expectations.json; $PY -B $P --check --exp $T/expectations.json; echo "exit $?"
```

- actual: fill exit 0 (21 blocks), then `… 1 landing-order units (want 3)`, `RED  4. landing-order lists
  L10-beta-lane U1 0 times (want exactly 1)`, the same for U2, `FAILS — 2 violation(s)`, exit 1. The block itself
  reads ` 2  L10 U1 …` / ` 3  L10 U2`.
- expected: HOLDS, as for the untouched synthetic plan.
- related shape assumptions, same area: a lane id without a dash is `ValueError: not enough values to unpack`
  (exit 1, traceback); a lane short id with a regex metacharacter (`L1(a-alpha-lane`) is `re.error: missing )`
  because `{s}` is interpolated unescaped into the check-5 pattern (plan-prose.py:534; the name beside it is
  escaped); a lane name ending in a non-word character can never satisfy check 5 (`\b` after the escaped name).

### S3 — major — check 5 and the new specific-unit rule path have no test that can fail

Nine mutations of the shared tools leave the suite fully green (15 pass, 3 skipped in a tree without history; the
three skipped rows run the diff tool without `--intended`, so they do not reach any of these either). The test
variant named `'§9 row and heading'` (plan-prose.test.mjs:110) applies `.replace('### L2 · ', '### L2 - ')` to
`plan.slice(sec9)` only; the wave-55 PLAN.md has that heading once before §9 and zero times after it, so the
heading half is a no-op.

```
M=$(mktemp -d); mkdir -p $M/tools/titan/fixtures $M/tools/titan/results
cp tools/titan/gate-common.mjs tools/titan/gate-testkit.mjs tools/titan/gate_common.py tools/titan/plan-prose.test.mjs $M/tools/titan/
cp -R tools/titan/plan $M/tools/titan/; cp -R tools/titan/fixtures/plan-prose $M/tools/titan/fixtures/; cp -R tools/titan/results/wave55-plan $M/tools/titan/results/
python3 -c "import sys;p,a,b=sys.argv[1:4];s=open(p,encoding='utf-8').read();assert s.count(a)==1;open(p,'w',encoding='utf-8').write(s.replace(a,b))" $M/tools/titan/plan/plan-prose.py "bad.append(f'5. no \"### {s} · {name}\" heading')" "pass"
(cd $M && node --test tools/titan/plan-prose.test.mjs 2>&1 | grep -E '^# (pass|fail|skipped)')
```

- actual: `# pass 15`, `# fail 0`, `# skipped 3`.
- survivors, each applied alone to a fresh copy, same result:
  1. check 5 (lane heading) removed;
  2. `if unit == '*' else [(lid, unit)]` → `else []` (three of wave 55's five landing rules never enforced);
  3. the check-6 branch `ru is None and u['kind'] != 'contingency'` removed;
  4. `re.escape(pr.RUN)` → `pr.RUN` (the regex built from data loses its escape);
  5. the `landingRules` shape validation removed;
  6. the "no run of record" refusal removed;
  7. `--out` printed resolved instead of as typed;
  8. the em-dash default of an arm without `against` changed;
  9. json-intended-diff `rc = 1 if stray or missing` → `if stray` (an intended-but-unchanged path no longer fails).
- the tool is right on 1–3 today (proof 2 above compares it with the frozen copy on exactly those inputs); nothing
  in the suite would notice if it stopped being right.

### S4 — minor — malformed input is a traceback with exit 1, the same code as "violations" / "verdict NO"

```
T=$(mktemp -d); printf '{' > $T/bad.json; cp $SYN/* $T/
$PY -B $P --check --exp $T/bad.json > $T/o 2> $T/e; echo "exit $?"; tail -1 $T/e
$PY -B $P --fill --out $T/nodir/x.md --exp $T/expectations.json > $T/o 2> $T/e; echo "exit $?"; tail -1 $T/e
$PY -B $PWD/tools/titan/plan/json-intended-diff.py $T/bad.json $T/bad.json L $T/bad.json --appends-only > $T/o 2> $T/e; echo "exit $?"; tail -1 $T/e
```

- actual: `exit 1` + `json.decoder.JSONDecodeError`; `exit 1` + `FileNotFoundError`; `exit 1` + `JSONDecodeError`
  (empty stdout in all three). Also exit 1 + traceback: a plan missing any of 17 top-level keys I removed one at a
  time (the note's FOLLOW-UPS names this class), a `planProse.landingRules` that is an object, a JSON-list plan, a
  PLAN.md that is a directory, a non-object root or `planDecisions: null` in the diff tool (the frozen copies crash
  the same way).
- expected: exit 2 with the usage line (CONTRACT §2: 2 = usage error or missing input); a caller that reads only
  the exit code cannot tell a crash from a RED.

### S5 — minor — the tools' stderr is not UTF-8, and six tests need a UTF-8 locale

```
LC_ALL=en_US.ISO8859-1 LANG=en_US.ISO8859-1 node --test tools/titan/plan-prose.test.mjs 2>&1 | grep -E '^(not ok|# (pass|fail))'
LC_ALL=en_US.ISO8859-1 /opt/homebrew/bin/python3.12 -B tools/titan/plan/plan-prose.py 2>&1 | tail -1
```

- actual: `# pass 12`, `# fail 6` (tests 1, 4, 5, 6, 12, 13); the tool prints `REFUSED \u2014 give exactly one of …`.
  Tests 1 and 12 fail on that line (only stdout is reconfigured); 4, 5, 6 and 13 fail because the frozen oracle
  reads and prints in the locale encoding and the driver does not set `PYTHONUTF8=1` for it.
- expected: 18 / 18. `LC_ALL=C` passes here and on CI only because Python coerces the C locale to UTF-8; with
  `PYTHONUTF8=0 PYTHONCOERCECLOCALE=0` the same six fail.

### S6 — minor — run without `-B`, plan-prose.py writes `tools/titan/__pycache__/` into the tree

```
C=$(mktemp -d); mkdir -p $C/tools/titan; cp tools/titan/gate_common.py $C/tools/titan/; cp -R tools/titan/plan $C/tools/titan/
env -u PYTHONDONTWRITEBYTECODE /opt/homebrew/bin/python3.12 $C/tools/titan/plan/plan-prose.py --check --exp tools/titan/results/wave55-plan/expectations.json --prose tools/titan/fixtures/plan-prose/wave55.prose.json | tail -1; (cd $C && find . -name '*.pyc')
```

- actual: `plan-prose --check: HOLDS`, then `./tools/titan/__pycache__/gate_common.cpython-312.pyc`.
- expected: nothing written by `--check` (the header says so). The usage line and the shebang carry no `-B`; the
  frozen copy imported nothing and never wrote bytecode. In `W` this would be a `!!` line under `tools/titan`.
  `sys.dont_write_bytecode = True` before `import gate_common` closes it.

### S7 — minor — every test run leaves about 14 MB in `os.tmpdir()`

```
before=$(ls -d ${TMPDIR:-/tmp}/plan-prose-* 2>/dev/null | wc -l); node --test tools/titan/plan-prose.test.mjs >/dev/null
ls -d ${TMPDIR:-/tmp}/plan-prose-* | wc -l; du -sk $(ls -dt ${TMPDIR:-/tmp}/plan-prose-* | head -1)
```

- actual: one more `plan-prose-XXXXXX` directory per run, 14300 KB (each mirror copies the 560 KB plan and the
  224 KB generator). 69 of them were present during this review (26 from the builder's runs, 43 from mine; I
  removed mine).
- expected: removed at exit, as `gate-common.test.mjs:34` does (`process.on('exit', () => fs.rmSync(TMP, …))`).

### S8 — minor — `--fill --out` naming an input overwrites it

```
T=$(mktemp -d); cp $SYN/* $T/
$PY -B $P --fill --out $T/expectations.json --exp $T/expectations.json; echo "exit $?"; head -c 40 $T/expectations.json
```

- actual: exit 0, `… into …/expectations.json`; the plan file now starts `# Wave 97 plan (SYNTHETIC — forward-us`.
- expected: exit 2 when `--out` resolves to the plan, the cells file, the manifest, the report or the prose file.

## Not findings

- `--fill` without `--out` rewrites the PLAN.md beside the plan. That is the tool's purpose and the frozen
  behaviour; the note's CLI section says so.
- `--fill` on a missing / duplicated / unknown block exits 1 with the frozen message; the shared copy prints the
  path as typed where the frozen one printed it absolute (stderr only).
- The citation pattern cannot spell a test name outside `[\w.()-]`; all 4096 keys of `cells-wave54-final.json` fit.
- The note says 7 plan versions were hashed; there are 7 commits and 6 distinct digests. The conclusion is the same.
