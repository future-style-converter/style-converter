# Lane geometry — final verification (round 4), 2026-12-20

Reviewer scratch: one `mktemp -d` (`$S`), removed nothing in W, wrote nothing under CAMP. Owned files: all 23 digests in
`_note.md` FILES match (`shasum -a 256 -c` on the FILES block: every line OK).

## Item

### cross/verdict-integrity.md S4 — FIXED

What the item asked: the JSON record's `run` / `base`, and every line a downstream tool compares, carry the canonical id
(basename of the resolved run dir), not the run as typed. Same check for residual_cli.py.

Repro (`$S/repro.mjs`, my own synthetic tree: own probe that echoes BOTH argv[1] (run) and argv[2] (base), runs root
`runs/`, tree `mirror/` with `tools/titan/runs -> runs`, gating key, `--json`):

```
id exit 1 "synth-final" "synth-open"
abs          exit 1 jsonSame true stdoutSame true
rel          exit 1 jsonSame true stdoutSame true
slash        exit 1 jsonSame true stdoutSame true
dot          exit 1 jsonSame true stdoutSame true     # ./runs/synth-final/.  and ./runs/./synth-open   (my sibling)
dblslash     exit 1 jsonSame true stdoutSame true     # runs//synth-final//                              (my sibling)
dotdot       exit 1 jsonSame true stdoutSame true     # runs/../runs/synth-final, mirror/../runs/...     (my sibling)
linkparent   exit 1 jsonSame true stdoutSame true     # linkdir/synth-final where linkdir -> runs        (my sibling)
chain-alias  exit 1 jsonSame true stdoutSame true     # al/chain -> al/xf -> runs/synth-final            (my sibling)
case         exit 1 jsonSame true stdoutSame true     # SYNTH-FINAL --base Synth-Open (APFS folds case)  (my sibling)
rcli runs/synth-open/ | linkdir/synth-open | ./runs/./synth-open | Synth-Open : stdout equal to the id's
```

Every spelling writes the id's JSON record byte for byte (`"run": "synth-final"`, `"base": "synth-open"`) and the id's
stdout (summary line and residual label included). adjudicate's GEOMETRY PAIR guard (`adjudicate-lib.mjs:128`) now
receives the same string score-gate records for id / path / slash spellings. Not hidden: refusals still print the
spelling, and the probe-read refusal still fires for a run outside the tree's runs (below).

## Tests (geometry.test.mjs)

```
env 1 (local inputs) run A:   # tests 106  # pass 106  # fail 0  # skipped 0
env 1 (local inputs) run B:   # tests 106  # pass 106  # fail 0  # skipped 0
env 2 (TITAN_PYTHON=/nonexistent): # tests 106  # pass 2  # fail 0  # skipped 104
env 2 + /usr/bin/python3 3.9.6, no PIL/numpy (closest to CI's python3 w/o PIL): # tests 106  # pass 87  # fail 0  # skipped 19
env 3 (camp-sim.sh):          # tests 106  # pass 106  # fail 0  # skipped 0
```
`# tests` equal everywhere; the two env-1 runs agree.

## Goldens

`proofs.sh.txt` re-run from my scratch (same commands; its final `cp` into the lane folder replaced by `cmp`):
G1 stdout 59647 B / JSON 141998 B byte-equal frozen vs shared (sha 84f9484157c60477 / c9ebde417c33b01d); G2 53231 B /
138487 B byte-equal (604c41813a61e4fe / 7fe74b50e8c1c52c); G3 diff against the committed wave55-gate record = exactly the
5 named wave55-pre rows + 4 summary lines; G4 35 lines byte-equal; `geometry-final.shared.out.txt`,
`selftest-wave54-final.shared.out.txt`, `residual-wave55-final.shared.out.txt` all `cmp`-equal. G5 / G6 run inside the
test file (green in all three environments).

## Hygiene

`git status --short --ignored -- tools/titan`: no `!!` lines at all; nothing under `results/wave5*`; `git status --short |
grep -v '^?? tools/titan'` empty; `git diff --stat HEAD` empty; `find CAMP/tools/titan/runs CAMP/tools/wpt/refs -newermt
<1 h ago>` empty; no `__pycache__`; forward-use grep empty.

## Mutations (my own, mirror copies under $S, full test file in env 1 per mutant)

| id | mutant | result |
|---|---|---|
| X1 | gate.py probe_id: `run_id(run_dir, [<tree>/tools/titan/runs])` -> `run_id(run_dir, gate_common.runs_roots(runs_root))` | **SURVIVED** — SERIOUS, below |
| X2 | captures.run_id: drop `name in os.listdir(root) and` (letter-case spelling returned as typed) | KILLED (RunId stdlib case) |
| X3 | captures.run_id: `samefile` -> `os.path.exists` | KILLED (3 tests) |
| X4 | gate.py record `base` = naive `basename(base.rstrip('/'))` | KILLED (both canonical-id tests) |
| X5 | residual_cli: `run_id(base_dir, [])` | KILLED (residual canonical-id test) |
| X6 | gate.py `contains` expectation uses the typed base | KILLED (3 tests) |
| X7 | gate.py probe cmd `<run>` -> `basename(RUN_DIR)` instead of RUN_ID | SURVIVED — minor, below |
| X8 | residual_cli fallback `basename(base_dir)` without abspath | survived; EQUIVALENT (resolve_run already returns abspath) |

### SERIOUS — X1: the probe-read refusal for a `--runs-root` that differs from the tree's runs is unpinned

Round 4 rewrote `probe_id` (gate.py:151) onto `run_id`. Its job: refuse unless `<tree>/tools/titan/runs/<name>` IS the
dir the gate resolved, so the probes and the gate's residual read one run. The only test of that refusal ("a run given as
a path the probes cannot read", geometry.test.mjs:301) uses a dir outside every root, which X1 still refuses. The case
the note's FOLLOW-UPS claims is refused — `--runs-root` holding a run of the same name as a DIFFERENT dir under the tree's
runs — has no test, and X1 turns it into a silent half-read:

```
# $S/x1.sh: build the synthetic tree, copy runs/synth-{final,open} to runs2/, then
cd $R; python3.12 -B <T>/tools/titan/geometry/gate.py synth-final --base synth-open --exp plan.json \
   --tree-root mirror --runs-root runs2 --residual-specs specs.py
real code: REFUSED — run synth-final is not a run the probes can read: … where synth-final is absent or another dir …  exit 2
X1 mutant: full read-out, exit 1 (probes read mirror/tools/titan/runs/synth-final, residual reads runs2/synth-final)
```
The real code is correct today; the gap is that no test can fail if this safety refusal regresses (full test file 106/106
green under X1).

### Minor (3)

1. X7: the synthetic probe prints the `'*'` row for any run name it does not know, so which run name the probes are
   handed is unpinned (only the base is echoed via `{base}`). With X7 an alias outside the root (`al/chain`) hands the
   probe `chain`, which my echoing probe shows (`A2 web run chain …`) and the suite does not. A real probe given an absent
   name reads MISSING (fails closed), hence minor.
2. Alias INSIDE the runs root or a letter-case spelling: the gate now records the link-target / listed name
   (`synth-final`) while score-gate records `basename(<candidate as found>)` (`alias-final` / `SYNTH-FINAL`), so adjudicate
   refuses GEOMETRY PAIR (exit 2, fails closed). Before round 4 the alias-inside-root case matched. Documented in the
   note (round-4 FOLLOW-UP + orchestrator request for score-gate); no real wave names runs that way.
3. Note drift: the TESTS block's command transcript still shows the verify-round `# tests 103` lines (ROUND 4 has the 106
   figures).

## Callers (env 2, and env 2 + python 3.9)

adjudicate 18/18, lanekit 62 (18 pass / 44 skip; 59 / 3 with python), plan 12 (1 / 11; 11 / 1), readout 46 (42 / 4;
43 / 3), wave-workflow 19 (18 / 1; 19 / 0): 0 failures. Nothing broken by this round.
