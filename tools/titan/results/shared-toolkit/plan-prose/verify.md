# Lane plan-prose — independent verification (2026-12-18)

Reviewer closing out the skeptic round. Nothing in the lane was edited; every mutation ran on a mirror under `mktemp -d`.
Interpreter `/opt/homebrew/bin/python3.12` (3.12.12); also run under `/usr/bin/python3` (3.9.6).

Owned-file digests match the note's FILES section (plan-prose.py c87048d1…, json-intended-diff.py e9e73e1a…,
plan-prose.test.mjs feba568a…, all ten fixtures), before and after this pass.

## Verdicts

| id | verdict | what I ran and saw |
|---|---|---|
| S1 | fixed | Reviewer's repro: `--fill` and `--check` both exit 2, `landingRules before 'L2' is not L<n>:<unit> or L<n>:*`. Control (`L2:*` / `L1:*`): two `RED  4. L2 U… must land before L1 U1`, exit 1. `landingRule` → exit 2 unknown key; `L2:U9` → exit 2 names unit U9. Extra: `"L2:*\n"`, `l2:*`, `L02:*`, `landingRules: null`, `planProse: null`, a unit of another lane (`L1:U2`), and the same typo through `--prose` on wave 55 (`L1:NB-iso`) are all exit 2. |
| S2 | fixed | Reviewer's repro (L2 → L10 rename): fill 21 blocks, `--check` `3 landing-order units (want 3)`, HOLDS, exit 0. With the L10 plan's manifest reordered, the rule fires (`RED  4. L1 U1 must land before L10 U1`), so the read-back is real. `L2beta`, `L1(a-alpha-lane`, `L2-`, `M2-beta-lane`, a shared `L1` → exit 2. A hand-typed unknown short id in the block (`L9 U1`) is a RED 4 line, exit 1, not a traceback. Lane ids of the tracked wave 53/54/55 plans all match `L<n>-<name>`. |
| S3 | fixed | All nine reviewer mutations, each on a fresh mirror (unmutated: pass 17 · fail 0 · skipped 3): check 5 → `pass`; unit side `else []`; check-6 contingency branch off; `re.escape(pr.RUN)` → `pr.RUN`; landingRules validation loop off; no-run-of-record refusal off; `--out` printed resolved; em-dash default; json `rc = 1 if stray` — every one gives pass 16 · fail 1 with the test the note names. |
| S4 | fixed | Reviewer's repro: exit 2 ×3 with a REFUSED line, stdout empty. Sweep on the synthetic plan: each of its 36 top-level keys removed one at a time, `--check` and `--fill` (72 runs): 68 exit 2, 4 exit 0/1 (two optional keys), zero tracebacks. Wrong root types, a non-UTF-8 manifest, an empty cells object, a report that is a directory, and in the diff tool `[]`, `null`, `3`, `planDecisions: null / {}`, an unhashable id, a directory as input: all exit 2, no traceback. |
| S5 | fixed | `LC_ALL=en_US.ISO8859-1 LANG=en_US.ISO8859-1 node --test …`: tests 20 · pass 20 · fail 0. Tool refusal line prints `REFUSED — give exactly one of …`. `PYTHONUTF8=0 PYTHONCOERCECLOCALE=0 LC_ALL=C`: 20/20, and G1 is still IDENTICAL when the tool itself runs that way. |
| S6 | fixed | Reviewer's repro in a copy without `-B`: HOLDS and `find . -name '*.pyc' -o -name __pycache__` prints nothing (also after a plain run of json-intended-diff.py). |
| S7 | fixed | `plan-prose-*` dirs in `$TMPDIR`: 0 before, 0 after every run of the suite in this pass (five). |
| S8 | fixed | Reviewer's repro: exit 2 `is one of this run's inputs`, plan byte-equal to the fixture. Same for the cells file, the manifest, the report, the `--prose` file and a symlink to the plan; `--out PLAN.md` still fills in place. Residual hole on a different trigger: N1 below. |

## Tests

- With local inputs (`TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP`):
  `# tests 20 · # pass 20 · # fail 0 · # skipped 0`
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`:
  `# tests 20 · # pass 1 · # fail 0 · # skipped 19`
- `# tests` equal: yes (20 = 20). Also 20/20 under `TITAN_PYTHON=/usr/bin/python3` (3.9.6).

## Goldens (re-run by hand, bytes compared with `cmp`)

| row | result |
|---|---|
| G1 | IDENTICAL, sha256 97a81175cdfe95cb…; tracked `wave55-plan/PLAN.md` equals HEAD |
| G2 | exit 0, IDENTICAL to `wave55.check.expected.txt` (36 · 43 · 46 · 28) |
| G3 | frozen (blob 999b19fe, worktree hash equal) vs shared from a mirror: 36 blocks compared, 0 differing; `--check` byte-equal, both exit 0 |
| G4 | six variants rebuilt by hand: both exit 1, stdout byte-equal, classes 1 / 3 / 4 / 7 / 2+5 / 6. Three more of mine (duplicated block, no landing-order block, no §9) also byte-equal |
| G5 | both exit 0, stdout byte-equal, filled files equal and equal to the tracked PLAN.md |
| G6 | regen / fix-r4 / fix-r6 vs shared on a mutated plan (11 differences): exits 1 / 0 / 1, byte-equal; also byte-equal on identical inputs (0 differences) |
| G7 | exit 0, IDENTICAL to `fix-r4.expectations-diff.txt` |
| G8 | exit 1, IDENTICAL to `stage1-regen.expectations-diff.txt` |
| G9 | exit 1, IDENTICAL to `stage2-regen.expectations-diff.txt` |
| G10–G12 | not reproducible, as the note says; the two records' headers do carry the uncommitted 8fbfc83a… digest. I did not re-hash the seven history versions |

## Tree state

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: no line.
- `git status --short -- 'tools/titan/results/wave5*'`: empty. No `wave56-*` path in W. No tracked file modified anywhere.
- No `__pycache__`, `.pyc`, symlink or ignored path segment under `plan/` or `fixtures/plan-prose/` (48 KB).

## New findings (all minor; none changes a wave-55 byte)

- **N1 — the `--out` refusal compares path strings, so the same file under another spelling is still overwritten.**
  On this host's case-insensitive volume, and through a hard link:
  `T=$(mktemp -d); cp tools/titan/fixtures/plan-prose/synthetic/* $T/; /opt/homebrew/bin/python3.12 -B tools/titan/plan/plan-prose.py --fill --out $T/EXPECTATIONS.json --exp $T/expectations.json; echo "exit $?"; head -c 40 $T/expectations.json`
  → exit 0, the plan now starts `# Wave 97 plan (SYNTHETIC — forward-us`. Same with `ln $T/expectations.json $T/hard.md` and
  `--out $T/hard.md`. `os.path.samefile` on an existing target closes both.
- **N2 — `--fill` with the positional PLAN.md naming an input is refused by accident.**
  `… plan-prose.py --fill --exp $T/expectations.json $T/expectations.json` → exit 2, plan unchanged, but the message is
  `REFUSED — malformed input: KeyError '--out'`: the refusal text reads `opts['--out']`, which is absent here.
- **N3 — prose values other than `landingRules` are not type-checked; a wrong type changes the render and `--check` HOLDS.**
  `T=$(mktemp -d); cp tools/titan/fixtures/plan-prose/synthetic/* $T/; /opt/homebrew/bin/python3.12 -B -c "import json,sys;p=sys.argv[1];e=json.load(open(p));e['planProse']['probeNoteKeys']='teeth';json.dump(e,open(p,'w'))" $T/expectations.json; /opt/homebrew/bin/python3.12 -B tools/titan/plan/plan-prose.py --fill --exp $T/expectations.json; /opt/homebrew/bin/python3.12 -B tools/titan/plan/plan-prose.py --check --exp $T/expectations.json | tail -1; grep -c onWave96Final $T/PLAN.md`
  → fill exit 0, HOLDS, count 0 (the string is iterated by character, so both note lines of each lane are dropped; the
  default render has 2). `"openRunLabel": null`
  renders `| platform | None |`; `"armAgainst": 7` and a list-valued `readerChangesLabel` also HOLD.
- **N4 — several branches the round added have no test that can fail** (mirror protocol as in S3; each leaves
  pass 17 · fail 0 · skipped 3): the `--out` refusal for the cells file and the report (`inputs = [exp_path, beside('--landing', …)]`),
  and for the `--prose` file; `SHORT.get(m.group(2), m.group(2))` → `SHORT[m.group(2)]` (the unknown-short-id RED line);
  the contingency-unit allowance in `check_landing_rules`; the exact rule key set (`sorted(r) != sorted(RULE_KEYS)` → subset);
  `realpath` → `abspath` (the symlink case). The tool is correct on all of them today (run by hand above).
  Four more survivors are equivalent in exit code (the generic catch still gives exit 2) and are not counted.
