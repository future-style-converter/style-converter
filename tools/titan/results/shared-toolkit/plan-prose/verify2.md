# Lane plan-prose — second independent verification (2026-12-18)

Reviewer closing out the second fix round ("VERIFY ROUND" in `_note.md`). Nothing in the lane was edited. Every mutation
ran on a mirror under `mktemp -d` (gate-common.mjs, gate-testkit.mjs, gate_common.py, plan-prose.test.mjs, `plan/`,
`fixtures/plan-prose/`, `results/wave55-plan/`); the unmutated mirror gives pass 17 · fail 0 · skipped 3.
Interpreter `/opt/homebrew/bin/python3.12` (3.12.12); the suite and the sweeps were also run under `/usr/bin/python3` (3.9.6).
Node 22.21.0.

Owned-file digests equal the note's FILES section before and after this pass (plan-prose.py 6715a2fb…,
json-intended-diff.py 3e32e50f…, plan-prose.test.mjs 38923345…, all ten fixtures).

## Verdicts on verify.md

| id | verdict | what I ran and saw |
|---|---|---|
| N1 | fixed | Reviewer's repro: `--fill --out $T/EXPECTATIONS.json` (case variant, this volume is case-insensitive) and a hard link `$T/hard.md` → both exit 2 `the fill target … is one of this run's inputs`, plan byte-equal to the fixture (`cmp`). Extra spellings: a symlink to the plan, the manifest through a symlinked directory, `./sub/../cells-wave96-final.json` (with and without `sub/` existing) → all exit 2, all four inputs unchanged. `--out $T/PLAN.md` and `--out $T/plan.MD` still fill in place. Mirror mutants: `samefile` → `realpath ==` and → `abspath ==` each turn "usage refusals" red; dropping `os.path.exists(target) and` turns three tests red. |
| N2 | fixed | Reviewer's repro: `--fill --exp $T/expectations.json $T/expectations.json` → exit 2 `the fill target …/expectations.json is one of this run's inputs` (was `KeyError '--out'`), plan unchanged; the manifest as the positional → the same refusal. Mutant `target_shown` → `opts['--out']`: "usage refusals" red. |
| N3 | fixed | Reviewer's repro: `probeNoteKeys: "teeth"` → fill exit 2, check exit 2, `prose data probeNoteKeys must be a JSON list of strings: "teeth"`. Also exit 2 in both modes: `openRunLabel: null`, `armAgainst: 7`, list `readerChangesLabel`, numeric `cellsFile` / `about` / `runOfRecord`, `landingRules` null / string / `[null]`, `probeNoteKeys: null`, `planProse` null / list. Mutants: type loop off → two tests red; `_STR` accepts anything → two red; list elements unchecked → one red; derived `runOfRecord` typed after the loop → one red. Residual hole on falsy values: M4 below. |
| N4 | fixed | All six survivors the reviewer named now die, each on a fresh mirror: cells and report dropped from `inputs` (together, and one at a time) → "usage refusals"; `--prose` file not appended → "usage refusals"; `SHORT[m.group(2)]` → "lane ids"; contingency allowance off → "landingRules"; exact key set → subset → "landingRules"; realpath / abspath compare → "usage refusals". Every one: pass 16 · fail 1. |
| exit-code rule (class) | fixed | Both tools end in one `except Exception` after the UsageError handler. Sweep on the synthetic plan — every top-level key deleted / null / string / list / number, every key of every lane deleted / null / string, six manifest and four cells shapes, `--check` and `--fill` (458 runs): 334 exit 2, 73 exit 1, 51 exit 0, zero tracebacks, every exit 2 is `usage…` + one `REFUSED —` line. json-intended-diff, 14 shapes × 4 argument positions (58 runs): zero tracebacks. Same counts of violations (0) under 3.9.6. Mutants: catch-all → the old type tuple, each tool → its refusals test red (the deep.json case). What still runs outside the catch-all: M6. |
| S1–S8 (closed in round 1) | still fixed | Re-run after this round's edits. S1: `L2` / `L2:U9` → exit 2 in fill and check, `L2:*` before `L1:*` → two RED 4, `landingRule` → exit 2. S2: the L2 → L10 rename HOLDS, and with the manifest reordered `RED 4. L1 U1 must land before L10 …` fires twice. S4: the sweep above. S5: suite 20/20 under `LC_ALL=en_US.ISO8859-1` and under `LC_ALL=C`. S6: a copy run without `-B`: HOLDS, 0 `.pyc` / `__pycache__` (both tools). S7: 0 `plan-prose-*` dirs in `$TMPDIR` before and after the seven suite runs in W (the mirror runs clean up after themselves too). S8: N1 above. S3: the mutants above plus the ones below. |

## Tests

- With local inputs (`TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/plan-prose.test.mjs`):
  `# tests 20 · # pass 20 · # fail 0 · # skipped 0`
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/plan-prose.test.mjs`:
  `# tests 20 · # pass 1 · # fail 0 · # skipped 19`
- `# tests` equal: yes (20 = 20).
- Also 20/20 under `TITAN_PYTHON=/usr/bin/python3` (3.9.6), `LC_ALL=en_US.ISO8859-1`, `LC_ALL=C`, and with an empty `HOME` and
  `GIT_CONFIG_GLOBAL=/dev/null`.
- CI stand-in: the mirror committed into a throwaway repo under `mktemp -d`, cloned with `git clone --depth 1`, no git
  identity, no TITAN variables: `# tests 20 · pass 17 · fail 0 · skipped 3` under both 3.9.6 and 3.12.12 (the three
  local-history rows skip with the commit sha). The clone's status stays clean.
- The wave-56 guard's own scanner (`literalRunReferences` from `c3d20ff9:tools/titan/corpus-run.mjs`, read with `git show`)
  over plan-prose.test.mjs: 0 hits (and 1 hit on a control line, so the scanner was live).

## Goldens (re-run by hand, bytes compared with `cmp`)

| row | result |
|---|---|
| G1 | exit 0, `cmp` IDENTICAL to the tracked `wave55-plan/PLAN.md`, sha256 97a81175cdfe95cb… |
| G2 | exit 0, `cmp` IDENTICAL to `wave55.check.expected.txt` (36 · 43 · 46 · 28) |
| G3 | frozen (HEAD blob 999b19fe = worktree hash) vs shared from a mirror: 36 blocks compared, 0 differing; `--check` byte-equal, both exit 0 |
| G4 | the six variants rebuilt by hand: both exit 1, stdout byte-equal, classes 1 / 3 / 4 / 7 / 2+5 / 6. Ten more of mine, all byte-equal: duplicated block, no landing-order block, no §9, a unit removed from the landing order, an unknown block, everything at once, the landing order reversed (9 revertOrder lines, 8 landingOrder, 22 C10, 2 C7), the landing order doubled, a whole block deleted. A hand-typed `L9 U1` line is the documented difference (frozen: KeyError traceback; shared: RED 4) |
| G5 | both exit 0, stdout byte-equal, the two filled files equal and equal to the tracked PLAN.md. On a PLAN.md with a block deleted both exit 1 with the same stderr line and the shared tool leaves the file untouched |
| G6 | regen / fix-r4 / fix-r6 vs shared on a mutated plan (10 differences): exits 1/1, 0/0, 1/1, byte-equal; also on an appends-only variant (1/1, 0/0, 0/0) and on identical inputs |
| G7 | exit 0, `cmp` IDENTICAL to `fix-r4.expectations-diff.txt` |
| G8 | exit 1, `cmp` IDENTICAL to `stage1-regen.expectations-diff.txt` |
| G9 | exit 1, `cmp` IDENTICAL to `stage2-regen.expectations-diff.txt` |
| G10–G12 | not reproducible, as the note says. I hashed the seven `expectations.json` versions `git log --all` reaches (77a06f67 ×2, e65366b6, 2d2df890, b773904f, 980542d0, 490dc5b9): none is 8fbfc83a…, which both records' headers name |

## Tree state

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: no line.
- `git status --short -- 'tools/titan/results/wave5*'`: empty; no wave-5x file is newer than the lane's tools (mtimes 11:47,
  before the lane started). No `wave56-*` path in W. No tracked file modified anywhere.
- No `__pycache__`, `.pyc` or symlink under `plan/` or `fixtures/plan-prose/` (48 KB), none beside `gate_common.py`.

## New findings

### Serious — proof gaps in the core verdicts (the tools are right today; no test would notice if they stopped being right)

Both were found by mutating a mirror. In each case the WHOLE suite stays green (pass 17 · fail 0 · skipped 3) on a tool
that gives a wrong verdict. I checked the real tools by hand on the same inputs: they answer correctly, and where a
frozen copy exists they are byte-equal with it. So nothing is wrong with the tools; what is missing is the test that
contract §0.3 calls "what still guards the tool after that".

Mirror setup used by both commands:

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
mk() { M=$(mktemp -d); mkdir -p $M/tools/titan/results $M/tools/titan/fixtures; cp $W/tools/titan/{gate-common.mjs,gate-testkit.mjs,gate_common.py,plan-prose.test.mjs} $M/tools/titan/; cp -R $W/tools/titan/plan $M/tools/titan/; cp -R $W/tools/titan/fixtures/plan-prose $M/tools/titan/fixtures/; cp -R $W/tools/titan/results/wave55-plan $M/tools/titan/results/; echo $M; }
```

- **X1 — json-intended-diff `--intended`: a NOT INTENDED path can stop failing the verdict and no test goes red.**
  This is the direction the mode exists for ("the regeneration changed only what it meant to"). Every test that has a
  stray path also has an intended-but-unchanged one, so both the `NO` line and exit 1 are carried by `missing` alone.
  ```
  M=$(mk); perl -0pi -e 's/"YES" if not stray and not missing else "NO"/"YES" if not missing else "NO"/; s/rc = 1 if stray or missing else 0/rc = 1 if missing else 0/' $M/tools/titan/plan/json-intended-diff.py
  (cd $M && env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test tools/titan/plan-prose.test.mjs 2>&1 | grep -E '^# (pass|fail|skipped)')
  echo '{"s":"one","k":1}' > $M/a.json; echo '{"s":"one two","k":2}' > $M/b.json; echo '{"paths":{"/s":"why"}}' > $M/i.json
  /opt/homebrew/bin/python3.12 -B $M/tools/titan/plan/json-intended-diff.py $M/a.json $M/b.json L $M/a.json --intended $M/i.json | tail -2; echo "exit $?"
  ```
  → `# pass 17 # fail 0 # skipped 3`; the mutant prints `NOT intended 1 ['/k'] … exactly the intended set: YES`, exit 0.
  The real tool on the same three files: `… NO`, exit 1. Either half alone survives too (`rc` only; the YES/NO text only).
  Closing it is one case in "verdicts on tiny inputs": a stray path with every intended path changed → `NO`, exit 1.

- **X2 — plan-prose `--check`: "every block present exactly once", "every revert unit in the landing order" and the
  revertOrder rule can all be switched off and no test goes red.** The G4 variants never remove or duplicate a block,
  never drop a unit from the landing order, and their one order swap trips the lane `landingOrder` rule only.
  ```
  M=$(mk); perl -0pi -e 's/if names\.count\(n\) != 1:/if False:/; s/if order\.count\(x\) != 1:/if order.count(x) > 1:/; s/for dep in ro\[:ro\.index\(u\)\] if u in ro else \[\]:/for dep in []:/' $M/tools/titan/plan/plan-prose.py
  (cd $M && env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test tools/titan/plan-prose.test.mjs 2>&1 | grep -E '^# (pass|fail|skipped)')
  ```
  → `# pass 17 # fail 0 # skipped 3`. With the whole `gen:L3-predictions` block deleted from a copy of wave 55's PLAN.md
  that mutant prints `plan-prose --check: HOLDS`, exit 0; the real tool prints
  `RED  1. block gen:L3-predictions present 0 times (want exactly 1)`, exit 1. Each of the three edits survives alone,
  and so do: the `1. unknown block` line, the `4. no landing-order block` line.
  Closing it is four rows in the G4 variants table (a block deleted, a block duplicated, a unit line removed, the
  landing order reversed); all four are byte-equal between the frozen and the shared tool today (G4 row above).

### Minor (11)

- **M1 — `--fill`'s own refusals are unpinned.** Mutants "missing / duplicated blocks → no exit" and "unknown block →
  left as is" both leave pass 17. The real tool exits 1 with the frozen copy's stderr line and writes nothing (checked by
  hand against the frozen copy).
- **M2 — 12 of the 14 STRAY patterns (check 7) have no test.** Only `\d+ revert units` and `the \d+ controls` are
  reached; e.g. dropping `\b\d+ in full\b` leaves pass 17.
- **M3 — three more survivors, equivalent in exit code** (the catch-all still gives exit 2, only the message changes):
  `cellsFile` untyped, the `planProse must be a JSON object` refusal off, the `no lanes object` refusal off.
- **M4 — a falsy `runOfRecord` of the wrong type is not refused.** `"runOfRecord": []`, `0`, `""` or `null` falls back to
  `readAgainst` (`d.get('runOfRecord') or …`) and the plan fills and HOLDS; `3` is refused. No real wave writes this.
- **M5 — `runOfRecord` is not compared with the cells snapshot's own `run`.** With `planProse.runOfRecord:
  "wave95-final"` and `cellsFile: "cells-wave96-final.json"` (or `--cells` naming another run's snapshot) a wrong
  hand-typed citation of wave96-final is not read: `0 wave95-final cell citations`, HOLDS, exit 0, while the header block
  says `Run of record wave96-final`. With consistent data the same citation is `RED 3`. It needs two prose keys that
  contradict each other; the defaults cannot produce it. One refusal (`cells.run != runOfRecord` → exit 2) would close
  it and changes no wave-55 byte (both are `wave54-final`).
- **M6 — three statements run outside the catch-all**, so they end in a traceback and exit 1: `import gate_common`
  (plan-prose.py copied alone beside a plan, the old fork habit → `ModuleNotFoundError`), and the two
  `sys.std*.reconfigure` calls in both tools (stdout closed with `>&-` → `AttributeError: 'NoneType' …`, exit 1; with
  `2>&-` exit 1 and no message at all). `>/dev/null` is fine; a reader that closes the pipe early gets Python's own
  exit 120, whatever the verdict was.
- **M7 — an in-place `--fill` can leave PLAN.md empty.** The target is opened for writing before the text is encoded:
  a plan string with a lone surrogate (`"\ud800"`) → exit 2 `UnicodeEncodeError`, PLAN.md 0 bytes (was 11231). The
  frozen copy does the same. No generator writes such a string; encoding before `open` would close it.
- **M8 — `--fill` exits 1, not 2, on a missing / duplicated / unknown block.** It is the frozen copy's behaviour, the
  stderr line is byte-equal, and the note's CLI section says so; under the exit-code rule it reads as a refusal
  (nothing was judged, nothing written). No test pins either code (M1), so it is free to change.
- **M9 — json-intended-diff: duplicate ids hide a change.** An id-keyed list with two entries of the same id is read
  through a dict, so a change to the first one is not reported: `# appends only: YES`, exit 0. The walk is the frozen
  copies', byte for byte; plans have unique ids. Not listed under FOLLOW-UPS.
- **M10 — refusal wording differs from `runMain`.** The Python catch-all prints the usage line plus
  `REFUSED — malformed input: <type> <msg>` (two lines, also for an error that is the tool's own bug, no
  `TITAN_DEBUG` stack); `runMain` prints one `REFUSED — could not finish: …` line. Refusals for defaulted inputs print
  the resolved absolute path (`landing manifest not found: /…/landing-manifest.json`).
- **M11 — note drift.** FOLLOW-UPS, last bullet: "the 18 mutation-proven tests" (there are 20). MUTATIONS, first
  paragraph: the restore digests `e57f717c…` / `878f47fc…` are of the pre-skeptic files. GOLDENS G6 says "ten-odd
  changes"; my hand rebuild gives 10 and verify.md counted 11 (the test accepts 10–19).

## What I did not do

- No run on Linux: the CI claims rest on the depth-1 throwaway clone above, the git-less mirror, and Python 3.9.6 /
  3.12.12 on this Mac. Only those two interpreters are installed here.
- G10–G12 were not re-run (no inputs exist); I checked only the reason given for them.
- No wave-56 plan exists yet in the campaign tree (`wave56-plan/` holds census files only), so forward use was exercised
  on the synthetic wave-97 plan and its variants, not on a real second wave.
