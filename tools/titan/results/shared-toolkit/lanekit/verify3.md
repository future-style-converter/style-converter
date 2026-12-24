# Lane lanekit — verification of round 3 (final)

Independent re-run, 2026-12-18 (node v22.21.0; /opt/homebrew/bin/python3.12 3.12.12 and /usr/bin/python3 3.9.6;
macOS). Nothing in the lane was edited: the 18 owned files have the sha256 of the note's FILES table before and
after. Every mutation ran on a `mktemp -d` mirror. `W` = this worktree, `CAMP` = the campaign tree (read only).

Result: the five items are fixed. One new SERIOUS finding by the rubric (three branches of the `--json` safety
refusal added this round are not pinned by any test — the shipped code is right, a regression there would pass
62 of 62). Eight MINOR ones.

## 1. Items

| item | verdict | what I ran, and what it shows now |
|---|---|---|
| 1 stdout failures (MAJOR) | fixed | verify.md's N1 repro, both interpreters: `>&-` → rc 0, 0 stderr lines; `1</dev/null` → rc 2, 1 line (`writing stdout failed: OSError: [Errno 9]`). Siblings of my own, all rc 2 + one line + no traceback unless stated: a regular-file stdout that cannot grow (`ulimit -f 0`, EFBIG — the nearest macOS has to a full disk) on the csr port and on a 1 MB read-out; main closes `sys.stdout` itself; an unplanned `KeyError` with stdout closed / EBADF / `\| true`; `sys.exit(1)` after a read-out with EBADF; `PYTHONUNBUFFERED=1` with EBADF and `\| true`; a refusal with stdout closed / EBADF. Kept quietly, as the rule says: a verdict 1 with `>&-` or `\| true` stays rc 1 with an empty stderr; both fds closed → rc 0. JS: `lanekit.mjs docs` / `cells` and the pps port with `>&-` → rc 0 quiet, with `1</dev/null` → rc 2 + one line, with `ulimit -f 0` → rc 2 + one line (`EFBIG`). X03 is pinned: my mutant V22 (every stream error ends with the tool code) and the builder's X03 are both KILLED by the guardStdout test. Not hidden: mutants V01 V02 V03 V04 V05 V07 V11 of `main.run` are all KILLED (§5). |
| 2 `--json` into another run | fixed | verify.md's N3 repro: rc 2, `is inside a run dir (…/other-open)`, the manifest byte-equal, nothing created (also the pps port). 17 sibling targets of my own, each refused and the whole synthetic tree listing + both manifests' sha unchanged afterwards: a new file in another run, a dir two levels below it, a non-run subfolder of the runs root, a run that is a symlink to a run elsewhere, a run elsewhere with the read run given as a path, a symlinked directory into another run, a hard link and a symlink to its manifest, another letter case, a relative path with cwd inside another run (lanekit and pps), `$TITAN_RUNS_ROOT` as the only root, `..` spelling, a trailing slash. In the camp-sim mirror (a tree with its OWN `tools/titan/runs`): `--json <mirror>/tools/titan/runs/x.json` → `inside a runs root`, `--json <mirror>/tools/titan/runs/wave55-final/x.json` → `inside a run dir`. A target outside every run still writes (rc 0). Residual: m1 below; test gap: S1 below. |
| 3 `TITAN_LANEKIT` that is not the kit | fixed | verify.md's N2 repro on both JS ports with `gate-common.mjs`, `score-gate.mjs` and `cells.mjs`: rc 2, one line `… is not the lane kit (it lacks …)`, 0 stack lines, empty stdout. Siblings: a module that throws at import (two-line message → one line), `throw null`, a syntax error, a `.txt`, a directory, an absent file, a relative path — all rc 2, one line, no stack. Both ports destructure only names their own check covers. |
| 4 temp root never removed | fixed | Suite run with a private empty `TMPDIR` (local inputs, `TITAN_PYTHON=/usr/bin/python3`): 62 pass, and the directory holds 0 entries afterwards. `ls $TMPDIR \| grep -c '^lanekit-'` was 0 before my session and 0 after the three environment runs. Residuals m3, m4 below. |
| 5 host-dependent proof line | fixed | `proofs.sh.txt` re-run by me: its output equals `proofs.txt` line for line except the date header; the csr `\| true` rows are `RULE-HOLDS` (rc 0 + empty stderr, or rc 2 + one line), with and without `PYTHONUNBUFFERED=1`. 15 repeats each: pps port `\| true` and `lanekit cells \| head -1` on wave54-final always rc 0 with an empty stderr (the JS rows that stay "rc=0" are stable); csr `\| true` 15 × rc 0 quiet on this host. |

## 2. Tests, three environments

```
1  TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/lanekit.test.mjs
   # tests 62   # pass 62   # fail 0   # skipped 0
2  env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/lanekit.test.mjs
   # tests 62   # pass 18   # fail 0   # skipped 44   (41 "python interpreter not runnable", 3 "no gate runs on this machine")
3  bash tools/titan/results/shared-toolkit/camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/lanekit.test.mjs
   # tests 62   # pass 61   # fail 0   # skipped 1    (cbb local golden: "<mirror> has no fixtures/ …")
```
`# tests` is 62 in all three. Also: no runs with python3 present → 62 / pass 59 / skipped 3; local inputs with
python 3.9.6 → 62 / pass 62. The builder's environment-3 claim holds: with the "no fixtures/" skip removed in
the mirror's copy of the test, camp-sim is `not ok 60`, 61 pass / 1 fail.

## 3. Goldens (bytes, `cmp`; ports copied to a temp dir, `--runs-root` = CAMP's runs passed explicitly)

| row | result |
|---|---|
| 1 cbb port, wave54-final | IDENTICAL, 3561 B, rc 0, empty stderr — with `--tree-root` = W and = CAMP |
| 2 pps port stdout | IDENTICAL, 40412 B |
| 3 pps port `--json` | IDENTICAL, 125498 B |
| 4 csr port | IDENTICAL, 15703 B, under 3.12.12 and 3.9.6 |
| 5-8 differentials | the suite tests of that name pass (rows 5-6 in all three environments; 7-8 wherever python3 runs); the frozen blobs' ids equal the three cited (`git rev-parse HEAD:<path>` = `git hash-object <path>`) |
| 9 frozen csr (scratch mirror) vs port | byte-equal on wave54-final (15703 B), wave55-open (15702 B), wave55-final (15704 B) |

Extra: frozen pps census (scratch mirror) vs port on the same three runs — stdout and `--json` byte-equal, 3 of 3.

## 4. Tree state

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: empty. `git check-ignore` on
  every lane file: none ignored. No `__pycache__` under `tools/titan`, no symlink under the lane paths or at the
  top of W, no `tools/titan/runs`, no `tools/wpt`, no `wave56-*` folder.
- `git status --short -- 'tools/titan/results/wave5*'` and `git diff --stat HEAD` on the same: empty.
- `git status --short | grep -v '^??'`: empty (no tracked file modified by anyone).
  `git status --short | grep -v '^?? tools/titan'`: empty (nothing outside `tools/titan`).
- Wave-literal grep on the kit and the ports, and the test-file literal-run guard: empty.

## 5. Mutations of the round-3 code (my own 16, on a mirror; baseline 62 pass / 0 skipped, local inputs)

| id | file | mutation | result |
|---|---|---|---|
| V01 | main.py | `_flush`: `sys.stdout is None` not special-cased | KILLED (2) |
| V02 | main.py | `_flush`: a pipe closed after the read-out returns the error (lost read-out) | KILLED (3) |
| V03 | main.py | a lost read-out after main returned is exit 1 | KILLED (2) |
| V04 | main.py | planned exit with a lost read-out: exit 2 without the line | KILLED (1) |
| V05 | main.py | outer `except` no longer discards fd 1 | KILLED (1) |
| V07 | main.py | mid read-out `except BrokenPipeError` widened to `OSError` | KILLED (2) |
| V11 | main.py | `_flush` absorbs every stdout error (silent pass) | KILLED (3) |
| V22 | lanekit.mjs | guardStdout: any stream error ends quietly with the tool code | KILLED (1) |
| V23 | lanekit.mjs | another run refused only when the target sits directly in the run dir | KILLED (2) |
| V12 | lanekit.mjs | `insideAnyRun`: `fs.realpathSync(dir)` → `path.resolve(dir)` | **SURVIVED** — S1 |
| V13 | lanekit.mjs | `checkJsonTarget`: `runsRoots({ runsRoot, env: {} })` (ignores `$TITAN_RUNS_ROOT`) | **SURVIVED** — S1 |
| V14 | lanekit.mjs | runs-root check compares only the target's own directory, not its parents | **SURVIVED** — S1 |
| V10 | main.py | `_lost` prints the whole message, not its first line | SURVIVED — m5 |
| V19 | cbb port | kit check without `typeof lk.REPO_ROOT` | SURVIVED — m6 |
| V20 | pps port | `checkJsonTarget` dropped from `KIT_FUNCTIONS` | SURVIVED — m6 |
| V21 | lanekit.test.mjs | temp root removed with `fs.rmdirSync` (only when empty) | SURVIVED — m4 |

## 6. New findings

**S1 — SERIOUS by the rubric (a surviving mutant of a safety refusal).** The round's "never into ANY run / runs
root" refusal has three branches no test reaches. The shipped code refuses all three cases (I ran them, §1 item 2);
what is missing is the test that would notice a regression:
- V12: a `--json` whose directory is a SYMLINK into another run that sits under no known runs root. With the
  mutant, `lanekit.mjs docs <a>/run-a --json <side>/dirlink/y.json` (dirlink → `<b>/run-b/sections/s`) exits 0 and
  `y.json` appears inside run-b; the suite stays 62 of 62 green. (The symlinked-directory case is pinned only
  for the run being READ.)
- V13: a target inside `$TITAN_RUNS_ROOT` (no test sets the variable for a `--json` refusal).
- V14: a target in a SUBFOLDER of a runs root that is not a run (`<root>/_notes/x.json`); only `<root>/x.json`
  is tested.
Repro (BSD sed; needs nothing but W; prints `# pass 59 # fail 0 # skipped 3` — the mutant survives):
```
W=<this worktree>; T=tools/titan; m=$(mktemp -d)
(cd $W && tar cf - tools/package.json $T/lanekit.mjs $T/lanekit.test.mjs $T/lanekit $T/score-gate.mjs $T/gate-common.mjs \
  $T/gate-testkit.mjs $T/gate_common.py $T/geometry/geomlib $T/fixtures/lanekit $T/results/wave54-plan/expectations.json \
  $T/results/wave55-plan/{cbb-android,positioned-parent-slot,counter-suffix-rows}.census.*) | tar xf - -C $m
sed -i '' '/^function insideAnyRun/,/^}/s/fs\.realpathSync(dir)/path.resolve(dir)/' $m/$T/lanekit.mjs      # V12
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test $m/$T/lanekit.test.mjs | grep -E '^# (pass|fail|skipped)'; rm -rf $m
```
V13: replace the sed with `s/insideWhich(dir, runsRoots({ runsRoot, env }))/insideWhich(dir, runsRoots({ runsRoot, env: {} }))/`.
Three rows in the CLI refusal table would close it (a dir symlink into `other-open` with the run given as a path;
`env: { TITAN_RUNS_ROOT: root }` with the run given as a path; `<root>/_notes/x.json`).

**m1 — MINOR.** A run given as a PATH with `--json` in that run's parent directory is written:
`node tools/titan/lanekit.mjs docs $R/synth-open --json $R/x.json` → rc 0, `$R/x.json` created beside the runs
(same for the pps port). `$R` holds runs but nobody named it a runs root (no `--runs-root`, not the tree's own,
not the env one), and it is not itself a run, so no rule fires. Not "inside a run dir"; a file beside the runs.

**m2 — MINOR.** Python, stderr closed (`2>&-`): the one REFUSED line is printed on STDOUT, i.e. into the read-out
(`print(line, file=sys.stderr)` with `sys.stderr` None means `file=None`, which is stdout). `python3 -B <csr port>
absent --runs-root $R 2>&- > out` → rc 2 and `out` holds `REFUSED — could not finish: UsageError: …`. Same
pattern in `lanekit.main._say` and in `geomlib.cli.run` (not this lane's file). Exit code is right.

**m3 — MINOR.** The temp root is removed on a normal exit only. A test process that is killed leaves it:
SIGTERM to `node --test tools/titan/lanekit.test.mjs` after 1.2 s, or SIGINT to the file run directly → one
`lanekit-test-*` (about 1-2 MB) stays in `$TMPDIR` (a mutation harness that times a suite out does exactly that).

**m4 — MINOR.** The temp-root test proves only that an EMPTY root is removed: its `--test-only` child creates the
root and nothing in it, so V21 (`rmdirSync`) passes while a real run then leaves its ~60 directories (I found and
removed the one my V21 run left).

**m5 — MINOR.** `_lost` cutting the message at its first line is not pinned (V10).

**m6 — MINOR.** Two members of the ports' kit check are not pinned: `REPO_ROOT` (cbb, V19) and `checkJsonTarget`
(pps, V20) — every non-kit module the tests use lacks other functions too.

**m7 — MINOR, note drift.** DEVIATIONS says `lanekit.test.mjs` is "~500 lines"; it is 761. `mutations.txt` is
three passes appended; its last summary line reads `# 62 tests, 52 unproven` (that of the R19/R20 re-run alone) —
"0 unproven" is the union the note computes, not a line of the file.

**m8 — MINOR, inputs no real wave produces.** The two languages disagree on a component whose `properties` is
not an array: the JS readers see no declarations (pps / `docs` exit 0), the csr port ends exit 2
(`AttributeError`, one line). A `sections/<sec>` that is a file reads as "0 documents", exit 0, in both.

## 7. Not verifiable on this host

- CI is Linux with node 24; here node is 22.21.0 and there is no Docker daemon. Two paths ran nowhere: the
  `/dev/full` branch of the failing-stdout test (the EFBIG run above takes the same `OSError` path and is rc 2 +
  one line under both interpreters), and the `--test-only` child of the temp-root test under node 24. By reading,
  both are green there. Python 3.12 on Linux buffers a pipe at 4096 B: the closed-stdout port test prints 1,644 B
  through the csr port (measured), so its "rc 0, quiet" assertion holds there too.
- The cbb local golden reads the tree's tracked top-level `fixtures/`; it is IDENTICAL today against W and
  against CAMP, and will need a new record if a later wave adds a fixture that section C matches (shelf life).
