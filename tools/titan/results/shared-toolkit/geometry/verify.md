# Lane geometry — verification of the skeptic round (2026-12-18)

Second independent review, by execution. No lane file was edited; scratch lived under `mktemp -d` and is removed.
All 21 digests in `_note.md` FILES match the files on disk before and after this review (`shasum -a 256 -c`).
Setup for every command: the block at the top of `skeptic.md` (mirror from `git archive HEAD`, runs and refs linked in),
run under **bash** (the argument sets rely on word splitting; under zsh `$STD` is one word and the gate prints its usage).

## Verdicts

| id | verdict | what I ran and saw |
|---|---|---|
| S1 | fixed | `gate.py nosuchrun --base wave55-open --lanes L1,L4 …` and the whole-plan form: `REFUSED — run nosuchrun has no sections/ directory (looked under: <--runs-root>, <own runs>)`, exit 2, no `--json`, no probe spawned (was exit 0 / exit 1 after 26 probes). `residual_cli.py nosuchrun …` and an absent `--base`: exit 2, stderr names the roots, 0 cell lines (was 35 MISSING, exit 1). |
| S2 | fixed | `--lanes L1,L4`: run by id, by path, by path with `/`, and base by path all give `83 keys — PASS 49 · FAIL 34 · UNMEASURED 0`, exit 0; JSON `rows` equal to the by-id rows in all four. Whole plan, run by path: 230 rows equal to the by-id G2 rows, stdout equal but for the summary's run label, exit 1. Whole plan, base by path: 0 verdict differences; 31 rows differ only in the residual `line`, which echoes the base as typed. Synthetic: a link elsewhere to the tree's run reads; a same-named run under another `--runs-root`, or a run dir outside the tree's runs, is refused (exit 2, nothing probed). |
| S3 | fixed | The four repro commands: exit 2, one line, no traceback (`residual specs … cannot be read (FileNotFoundError)` with `--tree-root`; without it the earlier refusal `run wave55-final is not a run the probes can read` fires first, also exit 2; `--wave 54` / `--wave 53` → `is not a geometry plan this gate can read: no "interpreter" string …`). The 17 synthetic cases are static tests and pass (exit 2, no `Traceback`, no probe mark). 22 further plan shapes of mine: all exit 2. What still ends in a traceback is listed under N2 / N3. |
| S4 | fixed | The five mutations, on a copy tree (58→87 tests): each now fails exactly one test — #1 `test_specs_module_classes_are_registered`, #2 `test_extend_refuses_a_redefined_class`, #3 `test_decided_picture_source_wired_through_windows_also`, #4 and #5 `plan coverage`. Files restored, `cmp`-equal to W. |
| S5 | fixed | `--base ""` and `--base "  "`: `REFUSED — --base given an empty value`, exit 2; same for `--lanes ""` and for `residual_cli.py --runs-root ""`. |
| S6 | fixed | `--base wave55-open/`, the absolute path, `…/runs/../runs/wave55-open`, a relative path through the mirror, and an alias link inside the runs root: all `REFUSED — … is the run itself (… resolves to the same run dir)`, exit 2. A letter-case spelling still passes: N1. |
| S7 | fixed | `gate.py wave55-final --wave 54` prints `the plan tools/titan/results/wave54-plan/expectations.json …`; `--wave 99` → `plan not found: tools/titan/results/wave99-plan/expectations.json`; `--exp ../nope/expectations.json` is echoed as typed. No resolved plan path is left in gate.py's output. |
| S8 | fixed | `$TMPDIR/geometry-*`: 594 before and after three full runs of the test file; one `process.on('exit')` cleanup. `proofs.sh.txt` builds its mirror with `mktemp -d` + `git archive HEAD` and reads no scratchpad file (line 5 mentions the word in a comment). `mutate.mjs.txt:11` and `mutations.list.py.txt:63` still write their backups and list under the session scratchpad (outputs, not inputs). |

## Tests

```
TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/geometry.test.mjs
# tests 87  # pass 87  # fail 0  # skipped 0
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/geometry.test.mjs
# tests 87  # pass 2  # fail 0  # skipped 85
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT PYTHONNOUSERSITE=1 TITAN_PYTHON=/usr/bin/python3 node --test tools/titan/geometry.test.mjs   (3.9.6, no PIL / numpy)
# tests 87  # pass 69  # fail 0  # skipped 18
```
`# tests` is 87 in all three.

## Goldens (re-run from my own mirror)

| row | result |
|---|---|
| G1 | frozen vs shared: stdout 59647 B, JSON 141998 B, stderr — `cmp` equal; both exit 0; `self-test: HOLDS`. sha256 prefixes 84f9484157c60477 / c9ebde417c33b01d, as the note. |
| G2 | stdout 53231 B, JSON 138487 B, stderr — `cmp` equal; both exit 1. 604c41813a61e4fe / 7fe74b50e8c1c52c, as the note. |
| G3 | my own diff against `wave55-gate/geometry-final.{json,out.txt}`: 230 rows both sides, same key order, exactly the 5 named rows differ (`line`+`verdict` ×3, `residual`+`verdict` ×2), top level `gatingFail` only, 24 stdout diff lines. The projection test is green. |
| G4 | 35 lines `cmp` equal, both exit 1. |
| G5, G6 | the 9 differential tests and the two data pins pass (also under 3.9.6 without PIL / numpy). |
| G7, G8 | NOT REPRODUCIBLE, as the note says (runs pruned / wave-54 semantics); not re-run. |

The three `*.shared.out.txt` records beside the note are `cmp`-equal to my G1 / G2 / G4 stdout.

## Files

`GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: empty. `git status --short -- 'tools/titan/results/wave5*'`:
empty; no `wave56-*` folder in W; no `__pycache__` under `tools/titan`; no symlink under the lane's paths. Forward-use grep and the
`runs/wave<digits>-` guard on test code lines: no hit.

## New findings (none blocks; all minor)

The script at the end reproduces N1, N2, N3, N5 and N6 on one synthetic tree.

- **N1 — the identity refusal misses a letter-case spelling on this (case-insensitive) volume.** S6's fix compares
  `os.path.realpath`, which does not fold case. `gate.py wave55-open --base WAVE55-OPEN --wave 55 --tree-root $M --runs-root $RR
  --residual-specs $SPECS` → not refused: `230 keys — PASS 160 · FAIL 70 (gating 28)`, `control 160 (PASS 160 FAIL 0)`, exit 1 —
  the read S6 described. `os.path.samefile(RUN_DIR, BASE_DIR)` would catch it.
- **N2 — the specs check added for S3 crashes on a type-malformed declaration: traceback, exit 1.** `check_specs` runs outside
  `load_specs`' `try`: `'ink': [['green']]` or a list inside a mask's class list (`TypeError: unhashable type`), `'vacate': 5`,
  `WINDOWS_ALSO = 5`, a non-string spec key beside an unknown one (`'<' not supported`). Before any probe, but with the gating-FAIL
  exit code S3 was about. Also: a module that calls `sys.exit(0)` ends the gate with exit 0 and no output (`except Exception` does
  not see `SystemExit`). Same crash through `residual_cli.py`.
- **N3 — two inputs still fail AFTER the read-out, with a traceback and exit 1.** `--json` into a read-only directory or onto a
  read-only file passes the new pre-check (it tests only that the directory exists) and dies in `open()` after every probe ran:
  the computed exit code (3 in the script) is lost. With numpy absent and both captures of a gating cell present, the lazy engine
  import raises `ImportError` mid-read-out, no `--json` (inherited from the lazy-import design, not from a fix).
- **N4 — much of the code the fixes added has no test that can fail.** On the copy tree of S4's recipe, each single edit below
  leaves the suite at 83 pass / 0 fail (local goldens skipped; they pass ids and well-formed inputs, so they cannot see these):
  plancheck.py `out.append('%s.expect is not an object of strings' % at)` → `pass`; the same for the `.cmd`,
  `pictureCorrectTally is not an object` and `geometryGate.residualSpecs` lines; `for k, c in cells.items() if '/' not in c or not
  c.split('/')[0]]` → `… if False]`; residual.py `if aa not in _AA:` → `if False:`; the `windows` shape test → `if False:`; the
  `PRED %r is not callable` line → `pass`; gate.py `dict.fromkeys((os.path.basename(run_dir), os.path.basename(os.path.realpath(run_dir))))`
  → `(os.path.basename(run_dir),)` (the link case of S2); `.replace('<base>', BASE_ID)   # the ids` → `.replace('<base>', base)`
  (the BASE half of S2: the synthetic probe ignores its base argument); `if not args[i + 1].strip():` → `if not args[i + 1]:`;
  `if json_out and (os.path.isdir(json_out) or not` → `if json_out and (False or not`. By hand each behaves as written.
- **N5 — a specs module's extra classes can be registered once per process.** `classes.extend` refuses any name already in the
  table, including one the same module registered a moment ago: a second `Residual(...).engine()` raises `ValueError`, and a
  second `load_specs()` of the same file reports `PRED / PALETTE redefine existing colour classes` (the clash test the S3 fix
  added to `check_specs`). The two CLIs build one `Residual`, so they are unaffected; a library caller (stage-2 lanekit imports
  geomlib) is not.
- **N6 (inherited, not introduced) — an EXISTING run with nothing captured still exits 0 in a scope with no gating key.**
  `2 keys — PASS 0 · FAIL 0 · UNMEASURED 2 (gating 0)`, exit 0. S1's refusal covers the absent run only; this is the frozen
  runner's rule that an UNMEASURED control does not gate. Recorded so nobody reads S1 as closing it.

```python
# verify round, lane geometry: one synthetic tree, the new findings N1-N5. Usage: python3.12 -B newfindings.py <W>
import json, os, subprocess, sys, tempfile
W = sys.argv[1]; PY = sys.executable; GATE = W + '/tools/titan/geometry/gate.py'
root = tempfile.mkdtemp(prefix='verify-geom-'); tree = root + '/tree'; runs = tree + '/tools/titan/runs'; CELL = 'css-b/g1.html android'
for r in ('synth-open', 'synth-final', 'empty-run'):
    os.makedirs(f'{runs}/{r}/sections' + ('' if r == 'empty-run' else '/css-b/android-screenshots'))
os.makedirs(tree + '/probes'); os.makedirs(root + '/blocked/numpy'); os.makedirs(root + '/ro'); os.chmod(root + '/ro', 0o555)
open(root + '/blocked/numpy/__init__.py', 'w').write('raise ImportError("no numpy here")\n')
open(tree + '/probes/p.geometry.py', 'w').write(
    "import sys\nm = sys.argv[1] == 'empty-run'\nprint('A1 web MISSING' if m else 'A1 web → GEOMETRY OK')\nprint('G1 android MISSING' if m else 'G1 android → GEOMETRY OK')\n")
def plan(gating=True):
    pr = {'cmd': PY + ' -B probes/p.geometry.py <run> <base>', 'expect': {'A1 web': '→ GEOMETRY OK', 'G1 android': '→ GEOMETRY OK'},
          'keyCells': {'A1 web': 'css-a/a1.html web', 'G1 android': CELL}}
    if gating: pr['gating'] = {'G1 android': 'U1'}
    f = root + ('/plan.json' if gating else '/controls.json')
    json.dump({'base': 'synth-open', 'interpreter': PY + ' -B', 'lanes': {'L1-a': {'geometryProbes': [pr]}}}, open(f, 'w')); return f
def specs(name, src):
    open(f'{root}/{name}.py', 'w').write(src); return f'{root}/{name}.py'
GOOD = specs('good', "SPECS = {%r: {'zone': [], 'ink': []}}\n" % CELL)
def go(label, args, env=None):
    e = dict(os.environ, PYTHONDONTWRITEBYTECODE='1', **(env or {})); e.pop('TITAN_RUNS_ROOT', None); e.pop('TITAN_TREE_ROOT', None)
    r = subprocess.run([PY, '-B', GATE] + args + ['--tree-root', tree, '--runs-root', runs], cwd=root, capture_output=True, text=True, env=e)
    summ = [l for l in r.stdout.splitlines() if l.startswith(('geometry-gate', 'REFUSED'))]
    print(f'{label}: exit {r.returncode} traceback={"Traceback" in r.stderr} | {(r.stderr.strip().splitlines() or summ or [""])[-1][:150]}')
P = plan()
go('N1 identity by letter case', ['synth-open', '--base', 'SYNTH-OPEN', '--exp', P, '--residual-specs', GOOD])
for name, src in [('ink holds a list', "SPECS = {%r: {'zone': [], 'ink': [['green']]}}\n"), ('vacate is an int', "SPECS = {%r: {'zone': [], 'ink': [], 'vacate': 5}}\n"),
                  ('a non-string spec key', "SPECS = {%r: {'zone': [], 'ink': [], 1: 2, 'x': 3}}\n"), ('WINDOWS_ALSO is an int', "WINDOWS_ALSO = 5\nSPECS = {%r: {'zone': [], 'ink': []}}\n"),
                  ('the module calls sys.exit(0)', "import sys\nsys.exit(0)\nSPECS = {%r: {}}\n")]:
    go('N2 specs: ' + name, ['synth-final', '--exp', P, '--residual-specs', specs('bad', src % CELL)])
go('N3 --json in a read-only directory', ['synth-final', '--exp', P, '--residual-specs', GOOD, '--json', root + '/ro/x.json'])
for r in ('synth-open', 'synth-final'): open(f'{runs}/{r}/sections/css-b/android-screenshots/wpt__css-b__g1.png', 'wb').close()
go('N3 numpy absent, both captures present', ['synth-final', '--exp', P, '--residual-specs', GOOD], {'PYTHONPATH': root + '/blocked'})
go('N6 existing run with an empty sections/, no gating key in scope', ['empty-run', '--exp', plan(False), '--residual-specs', GOOD])
os.chmod(root + '/ro', 0o755)
# N5: a specs module that adds a class, used twice in one process
sys.path[:0] = [W + '/tools/titan', W + '/tools/titan/geometry']
from geomlib.residual import Residual, load_specs
f = specs('cls', "PRED = {'cyan9': len}\nSPECS = {'c/t.html web': {'zone': [('mask', ['cyan9'], 0)], 'ink': ['cyan9']}}\n")
ns = load_specs(f); extra = {k: ns.get(k) for k in ('PRED', 'PALETTE')}; Residual(ns['SPECS'], (), None, extra).engine()
for label, call in (('second Residual', lambda: Residual(ns['SPECS'], (), None, extra).engine()), ('second load_specs', lambda: load_specs(f))):
    try: call(); print('N5', label, 'ok')
    except Exception as e: print('N5', label + ':', type(e).__name__, str(e)[-70:])
```

Run: `PYTHONDONTWRITEBYTECODE=1 /opt/homebrew/bin/python3.12 -B <this script> <W>`. Output of 2026-12-18:

```
N1 identity by letter case: exit 3 traceback=False | geometry-gate synth-open (base SYNTH-OPEN): 2 keys — PASS 1 · FAIL 0 (gating 0) · UNMEASURED 1 (gating 1) · probe self-check failures 0
N2 specs: ink holds a list: exit 1 traceback=True | TypeError: unhashable type: 'list'
N2 specs: vacate is an int: exit 1 traceback=True | TypeError: 'int' object is not iterable
N2 specs: a non-string spec key: exit 1 traceback=True | TypeError: '<' not supported between instances of 'str' and 'int'
N2 specs: WINDOWS_ALSO is an int: exit 1 traceback=True | TypeError: 'int' object is not iterable
N2 specs: the module calls sys.exit(0): exit 0 traceback=False |
N3 --json in a read-only directory: exit 1 traceback=True | PermissionError: [Errno 13] Permission denied: '<tmp>/ro/x.json'
N3 numpy absent, both captures present: exit 1 traceback=True | ImportError: no numpy here
N6 existing run with an empty sections/, no gating key in scope: exit 0 traceback=False | geometry-gate empty-run (base synth-open): 2 keys — PASS 0 · FAIL 0 (gating 0) · UNMEASURED 2 (gating 0) · probe self-check failures 0
N5 second Residual: ValueError residual specs redefine existing colour classes ['cyan9']
N5 second load_specs: SpecsError re unusable: PRED / PALETTE redefine existing colour classes ['cyan9']
```
