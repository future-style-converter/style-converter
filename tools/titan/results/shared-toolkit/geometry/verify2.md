# Lane geometry — closing review after the second fix round (2026-12-18)

Third independent review, by execution. No lane file and no tracked file was edited; every mutant ran on a mirror copy
under a `mktemp -d` scratch dir (removed). The 23 digests in `_note.md` FILES match the files on disk before and after
this review (`shasum -a 256 -c`: 0 mismatches).

Result: every item of `verify.md` is closed. No new blocking or major problem. 12 minor items, listed at the end.

## Verdicts on verify.md

| id | verdict | what I ran and saw |
|---|---|---|
| N1 | fixed | verify.md's script: `synth-open --base SYNTH-OPEN` → `REFUSED — --base SYNTH-OPEN is the run itself (synth-open resolves to the same run dir)`, exit 2 (was exit 3, read against itself). Real runs: `gate.py wave55-open --base WAVE55-OPEN --wave 55 …` → the same refusal, exit 2 (was `230 keys — PASS 160 · FAIL 70`, exit 1). Also refused: the letter case on the RUN side, an alias link inside the runs root. `--self-test` still reads the identity pair. Mutant `samefile` → realpath compare: killed on this host (V01). |
| N2 | fixed | The five shapes of verify.md (`ink` holds a list, `vacate` an int, a non-string spec key, `WINDOWS_ALSO = 5`, a module calling `sys.exit(0)`): each exit 2, one `REFUSED — residual specs <file> cannot be checked (TypeError: …)` / `failed to load (SystemExit: 0)` line, no traceback, no probe run (was traceback + exit 1 ×4, exit 0 with no output ×1). Same two shapes through `residual_cli.py`: exit 2 under the usage line. Not hidden: the module is still refused before any probe, by name. |
| N3 | fixed | `--json` into a read-only directory and onto a read-only file: `REFUSED — --json <path> cannot be written (PermissionError)`, exit 2, before any probe; the read-only file still reads `kept`; a fresh `--json` path is not left behind on a refusal; an existing writable record keeps its content and mtime. numpy absent with both captures of a gating cell present: exit 2, ONE stderr line `REFUSED — could not finish: ImportError: no numpy here (exit 2; TITAN_DEBUG=1 prints the stack)`, no `--json` written, the 400 rows printed so far stay on stdout (was traceback + exit 1 in both cases). A zero-byte capture with real PIL takes the same path (`UnidentifiedImageError`, exit 2) in both CLIs. |
| N4 | fixed | All 12 survivors of verify.md re-applied on my own mirror, full test file each, no local runs: each now fails at least one test (N4-01…05 `test_plancheck…test_every_problem_is_named`; N4-06…08 `test_check_names_every_shape_it_refuses`; N4-09, N4-10 `run spellings`; N4-11 `a blank --base value`; N4-12, the `--json` write test removed, 28 tests). Unmutated mirror: 99 pass / 0 fail / 4 skipped. |
| N5 | fixed | verify.md's script: `N5 second Residual ok`, `N5 second load_specs ok` (was `ValueError` / `SpecsError`). `classes.extended` takes the names out again also when the body raises (stdlib case `test_extended_classes_do_not_outlive_the_read`); the pixel case reads twice and reloads. The thread caveat is under FOLLOW-UPS with a reason that holds (single-threaded CLIs; the engine reads the tables by import). |
| N6 | fixed | verify.md's script: `empty-run`, controls only → `REFUSED — none of the 2 keys in scope was measured (all UNMEASURED)`, exit 2, no `--json` (was exit 0). The frozen codes around it are kept by hand: an empty run with a gating key in scope exits 3; with `--self-test` it prints `self-test: FAILS`, exit 1. What N6 does NOT cover is minor item 3 below. |
| S8 (observation) | fixed | `mutate-verify.mjs.txt` builds its mirror with `fs.mkdtempSync(os.tmpdir())` and names no scratchpad path. `mutate.mjs.txt:11` and `mutations.list.py.txt:63` still spell the session scratchpad; the note keeps them as the verbatim record of rounds 1-2 and says so in FILES. They are outputs of a harness nobody needs to re-run, not inputs. |
| S1–S7 (regression) | fixed | The skeptic.md commands again, on the real runs: S1 `nosuchrun` → exit 2 naming the roots (gate, whole plan and `--lanes`; residual_cli run and base), no `--json`. S2 `--lanes L1,L4` by id, run by path, by path with `/`, base by path: `83 keys — PASS 49 · FAIL 34 · UNMEASURED 0`, exit 0, JSON rows equal to the by-id rows in all three; a run dir outside the tree's runs is refused. S3 the four commands: exit 2, one line, 0 tracebacks. S5 `--base ""`, `"  "`, `--lanes ""`, residual_cli `--runs-root ""`: exit 2. S6 `wave55-open/`, the absolute path, `…/runs/../runs/…`, a relative path through the mirror: `is the run itself`, exit 2. S7 `--wave 54` / `--wave 99` / `--exp ../nope/expectations.json`: printed as typed, no resolved plan path. |

## Tests

```
TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/geometry.test.mjs
# tests 103  # pass 103  # fail 0  # skipped 0
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/geometry.test.mjs
# tests 103  # pass 2  # fail 0  # skipped 101
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT PYTHONNOUSERSITE=1 TITAN_PYTHON=<venv of python3.12 --without-pip: 3.12.12, no PIL, no numpy> node --test …
# tests 103  # pass 85  # fail 0  # skipped 18
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT PYTHONNOUSERSITE=1 TITAN_PYTHON=/usr/bin/python3 node --test …      (3.9.6, no PIL / numpy)
# tests 103  # pass 85  # fail 0  # skipped 18
```
`# tests` is 103 in all four. The 18 skips of the CI-like runs are the 13 pixel cases, the list-vs-discovery check and
the 4 local goldens. `$TMPDIR/geometry-*`: 594 before and after.

## Goldens (re-run from my own mirror: `git archive HEAD` of wave53/54/55-plan, runs and refs linked in)

| row | result |
|---|---|
| G1 | frozen vs shared: stdout 59647 B (sha256 84f9484157c60477…), JSON 141998 B (c9ebde417c33b01d…), stderr 0 B — `cmp` equal; both exit 0; `self-test: HOLDS`. |
| G2 | stdout 53231 B (604c41813a61e4fe…), JSON 138487 B (7fe74b50e8c1c52c…), stderr 0 B — `cmp` equal; both exit 1. |
| G3 | my own diff against `wave55-gate/geometry-final.{json,out.txt}`: 230 rows both sides, same key order, exactly the 5 named rows differ (`line`+`verdict` ×3, `residual`+`verdict` ×2), top level `gatingFail` only, 24 stdout diff lines. The projection test is green. |
| G4 | 35 lines `cmp` equal, both exit 1. |
| G5 | the 9 differential tests pass under 3.12.12 with PIL / numpy, 3.12.12 without, and 3.9.6 without. |
| G6 | lines 82-151 of the frozen `residual-read.py` `cmp`-equal to the specs module below its marker (70 lines); the three blob shas in the note equal `git rev-parse HEAD:<path>`. |
| G7, G8 | NOT REPRODUCIBLE, as the note says; not re-run. |

The three `*.shared.out.txt` records beside the note are `cmp`-equal to my G1 / G2 / G4 stdout.

## Files

`GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: empty. `git check-ignore --no-index` on
every file of the lane: no hit. `git status --short -- 'tools/titan/results/wave5*'`: empty. `git status --short | grep -v '^??'`:
empty (no tracked file modified). No `wave56-*` path in W, no `__pycache__` / `.pyc` under `tools/titan`, no symlink under
the lane's paths. Forward-use grep and the `runs/wave<digits>-` guard on test code lines: no hit.

## Fresh-eyes mutants (mirror copy, full test file, no local runs unless said)

Killed: a probe self-check failure no longer exits 1; every FAIL counted as gating; the exit-3 path removed; the
residual read never downgrades a PASS. Survived: the five listed under minor items 4 and 5. By hand the code behaves
as written in every surviving case.

## New findings

**Blocking / major: none.** No wrong verdict or number on the real runs or the synthetic trees, no exit 0 without a
judgement, no write outside `--json`, no false proof row, a static test count, green in all four environments.

**Minor (12).** Commands use the synthetic tree of verify.md's script (`$T` = its tree, `$P` its plan, `$G` its specs).

1. **A reader that closes the pipe early gets two stacks and exit 120, not one line and exit 2.** `geomlib/cli.py run()`
   calls `sys.stdout.flush()` inside its `except`; on a closed stdout that raises again, outside any handler.
   `gate.py synth-final --exp $P --residual-specs $G --tree-root $T --runs-root $T/tools/titan/runs | head -1` with a
   plan of 400 keys → `PIPESTATUS[0]` 120, `BrokenPipeError` twice on stderr. Never 0 or 1, so it is not taken for a
   verdict; it is the catch-all missing its own rule.
2. **A probe that cannot START reads as a self-check failure, exit 1** (frozen behaviour, byte for byte). A plan whose
   pinned interpreter is absent (`"interpreter": "/nonexistent/python3.99 -B"`) or whose probe file the tree root does
   not hold → `!! … exit 127 / exit 2 — SELF-CHECK FAILED (the rule, not the lane): … No such file or directory`, every
   key UNMEASURED, exit 1. Loud, and it names no unit for revert, but it is a missing input, and both can be tested
   before the first probe (`os.path.exists` on the interpreter and on `<tree root>/<script>`) without touching a
   recorded byte. No real wave's tree lacks its own probes.
3. **A scope without a gating key still exits 0 when almost nothing was measured.** 1 of 50 controls measured →
   `PASS 1 · FAIL 0 · UNMEASURED 50 (gating 0)`, exit 0. N6's refusal covers "none measured" only; the rest is the
   frozen rule that an UNMEASURED control does not gate. Recorded so nobody reads N6 as closing it.
4. **Four pieces of this round's code have no test that can fail** (each edit leaves 99 pass / 0 fail): in the
   nothing-measured guard, `selfcheck_fail or` dropped (an all-UNMEASURED read with a failed self-check would exit 2
   instead of 1), `self_test or` dropped, and `r['class'] == 'gating' or` dropped (an all-UNMEASURED read WITH a gating
   key would exit 2 instead of 3 — the G5 self-check row the note cites has BOTH a gating key and a failed self-check,
   so it pins the pair, not either clause);
   in the `--json` write test, `existed = os.path.exists(json_out)` → `existed = False` (a refused read would delete a
   record that was already there — by hand today it keeps content and mtime).
5. **gate.py's "a residual FAIL turns a PASS into FAIL" is pinned only by the local goldens.** With PIL and numpy
   present and no run dir, `verdict = 'UNMEASURED' if res['state'] == 'MISSING' else 'FAIL'` → `verdict = 'UNMEASURED'`
   leaves 99 pass / 0 fail; with the local runs two goldens fail. When those runs are pruned the line has no test. By
   hand it is right: two 8×8 PNGs, white vs red, probe says OK → `!! … FAIL [GATING -> revert U1]`, `residual: 64 px
   differ …`, exit 1; identical PNGs → PASS, exit 0. That pair, driven through gate.py, would be a pixel case that
   needs no run dir.
6. **`--json` naming a dangling symlink:** the write test creates the link's target (empty) and removes the link.
7. **`TITAN_DEBUG=1` exported in the environment turns two tests red** (`unplanned error: gate.py / residual_cli.py`):
   they inherit `process.env` and assert the one exact line. Not set on CI or by default here.
8. **A specs module that raises a `BaseException` other than `SystemExit`** (`raise GeneratorExit('x')`): traceback,
   exit 1. Nothing real does this.
9. **A `gating` key that `expect` does not list is never judged and never named** (the loops walk `expect`): a plan
   with `gating: {'G1 android': 'U1', 'Z9 web': 'U7'}` reports `gating 1`. Inherited; `plancheck` could refuse it.
10. **The specs path taken from the plan key is printed with the RESOLVED tree root** even when `--tree-root` was typed
    relative (`REFUSED — residual specs /abs/…/tree/specs/nope.py cannot be read`); CONTRACT §2 wants paths as typed.
11. **The list-vs-discovery test needs PIL + numpy, so it never runs on CI:** a stdlib case added to a `tests/test_*.py`
    without its literal in `geometry.test.mjs` goes unnoticed there (it fails on the campaign machine).
12. **Note drift:** the TESTS bullet list still carries the skeptic-round counts (the note says so; the totals are
    right: 103 = 2 + 1 + 1 + 1 + 9 + 11 + 26 + 4 + 1 + 1 + 1 + 2 + 1 + 24 + 13 + 1 + 4); FOLLOW-UPS does not record items
    2 and 3; the header still says "Built … in one run (no prior note)"; one `$TMPDIR/verify-geom-*` tree is left from
    the builder's run of verify.md's script (the script does not remove its tree).
