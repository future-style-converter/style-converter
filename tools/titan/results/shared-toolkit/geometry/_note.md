STATUS: COMPLETE
# Lane geometry — note

Built 2026-12-18 in one run (no prior note). Shared geometry gate + residual engine + pixel library, wave-55
semantics, started from `wave55-plan/geometry-gate.py` (blob 4fe13399c1dba144fd08bf4bf8abcfbecc6ab195),
`wave55-plan/residual-read.py` (blob 5f37efd912b3ac8cc854c83ca22d4306b61509bd) and `wave53-plan/geometry_common.py`
(blob 3b0f84da8d199d209df336e2d4205405f3d24c4c).

## FILES

Owned files (sha256, refreshed after round 4 2026-12-20; 23 files — no new file in round 4; `geomlib/cli.py` and `tests/test_plancheck.py` came in the verify round):

```
16e256f773fa615f2ad2d9f8a309023d38cb8840ec7b8f20d8a1bd5ce8207d9b  tools/titan/geometry/gate.py
37162929f96a0bff5b4975b2afd2e94b2d0ce4158cde4d0135eb6f23cd1463ec  tools/titan/geometry/residual_cli.py
e90abdd745ace00c91d52480340fef8f6283fcd1d98dc748ae531f58e8279025  tools/titan/geometry/geomlib/__init__.py
7e03378c30e8ed4fb5c1c327bbc783620cb927ae5cc84957b032c0280ac26236  tools/titan/geometry/geomlib/captures.py
fe302c3e83b7415362041a90c1d40cca4d48c7424d981a1dbc2a8bac24f858a5  tools/titan/geometry/geomlib/classes.py
e808f0c990ebc5e24cfd9c89ec72126bf4844e827f76a7cc73a19418d46dff69  tools/titan/geometry/geomlib/cli.py
db7d26c3db86d1dd7ca15c89cef2a792a7210332dad4cec4f096b5a5132f4ca9  tools/titan/geometry/geomlib/pixels.py
9facd5a725aeeb625b8c3cf9f56e5ab4d632f306db5a0726253f260a1b7b9298  tools/titan/geometry/geomlib/plancheck.py
f6c074911de555db4b36ee8f4c03b89aa0dd3913ea7df1087423232325980916  tools/titan/geometry/geomlib/protocol.py
616afe5e24a0ab6ca3fcd032c696278eb9c68868bb2e6704353d99c864046650  tools/titan/geometry/geomlib/residual.py
a41965251d8f090417d54f01dd6e29c0f22e00f30b4b93335804ead2cabf6edb  tools/titan/geometry/geomlib/residual_engine.py
eef591254cb3f40fd4eb0a021cd3a23a91697df4ca59f5fcf3b8409f13c527e1  tools/titan/geometry/tests/__init__.py
1296259cf8d9a27a314a0883d0975415457a39950cf0099bd7133dc763a33a50  tools/titan/geometry/tests/list_cases.py
4ea3d01bdf5f00ea945de01a4970fec75ffc0f618491eb015c6a858c753e496b  tools/titan/geometry/tests/test_captures.py
9cbffdfc220625067e4f78f43cab05c3140fbdfb2b76d608eb901053fa593c48  tools/titan/geometry/tests/test_engine.py
f7a98435d4ad402a7a2f2c58d2988dbc3711c80ac3c3d835791a5edb6bc5be9e  tools/titan/geometry/tests/test_frozen_parity.py
6cf9249cd6f8d23aae371fe96ab6aa106126b5015c2cdb30ff9cccb932779882  tools/titan/geometry/tests/test_plancheck.py
ce2649e5a85a8397e8af3c81e8adbebf4c5097d8bf21584dfb44eefd481471ec  tools/titan/geometry/tests/test_protocol.py
246d842a1eb2a423f855e8b58a745284e43fd51fba93b6025dda0647e2108f6a  tools/titan/geometry/tests/test_residual_stdlib.py
ecaaee176d16b9987886b93ddedba2e52b067e79f2fc212ceae869dd7c27720a  tools/titan/fixtures/geometry/README.md
223500c2a284880fb2c93ecafcf7a596c35a0732fa37ec3731447f5b37c138ba  tools/titan/fixtures/geometry/goldens.json
62e050c12ac115d39181aba5de266bd45c999298dca839b3d4e483c3d589201a  tools/titan/fixtures/geometry/wave55_residual_specs.py
ee92c3eb49b851ca41b3f566dfae2b3fd6e8e431dfad9d3a042999fe9870e5c7  tools/titan/geometry.test.mjs
```

Beside this note (records, not code): `proofs.txt` (golden transcript), `proofs.sh.txt` (the bash that wrote it),
`tests.txt` (both `# tests` runs + a CI-like run), `mutations.txt` (harness output), `mutate.mjs.txt` +
`mutations.list.py.txt` (the harness and its mutation list), `geometry-final.shared.out.txt`,
`selftest-wave54-final.shared.out.txt`, `residual-wave55-final.shared.out.txt` (shared-tool stdout on the local runs);
skeptic round: `skeptic.md` (the reviewer's findings), `skeptic-mutations.list.py.txt` + `skeptic-mutations.txt` (R01-R24);
verify round: `verify.md` (the second reviewer's findings), `mutate-verify.mjs.txt` (harness: mutants applied to a
`mktemp -d` mirror of tools/titan, never in place) + `mutations-verify.list.py.txt` + `mutations-verify.txt` (V01-V36).
`mutate.mjs.txt` / `mutations.list.py.txt` are kept verbatim as the record of rounds 1-2 (they wrote their backups and
list under the session scratchpad; superseded by the verify-round harness, which has no scratchpad path).

Library layout: `geomlib/captures.py` (stdlib: capture / ref paths), `pixels.py` (geometry_common primitives, PIL
lazily), `protocol.py` (stdlib: norm / script_of / find_line / verdict), `classes.py` (PRED / PALETTE / tolerances,
extensible from a specs module; imports without numpy so class NAMES can be checked on CI), `plancheck.py` (stdlib: the
plan shape the gate reads, checked before any probe runs), `residual_engine.py` (numpy: zone, grow, row_bands, box/segment AA,
components, read_arrays), `residual.py` (stdlib: specs loading + `check_specs`, NO SPEC / MISSING on paths alone, the engine only when
both captures exist — so a plan whose residual captures are absent runs without numpy; a specs module's extra classes are
registered only for the length of each read, `classes.extended`), `cli.py` (stdlib: the CLIs' one catch-all — an error
nobody planned for is exit 2 with one line on stderr, `TITAN_DEBUG=1` adds the stack; twin of gate-common unfinishedLine).

Ignored-files check `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: empty output.
Forward-use grep `grep -rnE 'wave[0-9]{2}' tools/titan/geometry | grep -vE ':[0-9]+:\s*#'`: empty output (re-run verify round) (every hit
is a `#` comment line; module docstrings carry no wave literal). No `__pycache__` anywhere under `tools/titan`.
`git status` of `tools/titan/results/wave5*`: clean (no frozen file touched). Fixtures: 16 KB.

## CLI

```
python3 -B tools/titan/geometry/gate.py <run> (--exp <expectations.json> | --wave <NN>) [--base <run>]
    [--lanes L1,L4] [--sections a,b] [--json out.json] [--tree-root <dir>] [--runs-root <dir>]
    [--residual-specs <file.py>] [--self-test]
```
- plan: `--exp` or `--wave` (gate_common.plan_path; no default), printed as typed (with `--wave`, as
  `tools/titan/results/wave<NN>-plan/expectations.json`). `--base`: the flag, else the plan's `base`, else refused (exit 2).
  A flag with an empty value (`--base ""`) is refused like a flag without one.
- the JSON record's `run` / `base`, the summary line and the residual label (`vs <base>`) carry the CANONICAL run id
  (geomlib.captures.run_id: the name under which the tree's `tools/titan/runs` holds the resolved dir) however the run was
  typed — id, absolute / relative path, trailing slash, symlink alias; refusals print the run as typed (round 4).
- runs (run and base: id OR path): gate_common.resolve_run — the path, `--runs-root`, this tree's `tools/titan/runs`,
  `$TITAN_RUNS_ROOT`. An absent run or base is refused (exit 2, roots named); run == base is refused by the dir itself
  (`os.path.samefile`: `x`, `x/`, a path, a link, a letter-case spelling on a case-insensitive volume), except under `--self-test`.
- probes: each plan cmd runs as `nice -n 19 <cmd with <run>/<base>>` with cwd = tree root, `<run>` / `<base>` replaced by
  the resolved run dir's NAME; the gate refuses (exit 2) unless `<tree root>/tools/titan/runs/<name>` is that same dir,
  so the probes and the gate's residual read always read one run (an id passes through unchanged: byte identity)
  (gate_common.resolve_tree_root: `--tree-root`, this tree if it has refs, `$TITAN_TREE_ROOT`). Frozen probes find runs
  and refs from their own location, so the tree root must hold the probes, `tools/titan/runs` and `tools/wpt/refs`
  (in this branch: always a scratch mirror).
- residual declarations: `--residual-specs`, else the plan's optional `geometryGate.residualSpecs` (relative to the tree
  root), else none (every gating / tally key is then refused). Wave 55: `--residual-specs tools/titan/fixtures/geometry/wave55_residual_specs.py`.
- before any probe runs, exit 2 (one line, no traceback) for: a plan that is not JSON / a directory / lacks `interpreter`
  or `lanes` / has a tally entry without `keys` or a reverted decision without `lane` / `unit` (geomlib.plancheck); a
  `--tree-root` that does not exist; `--json` not in an existing directory; a specs module that is absent, not Python,
  or declares what the engine would crash on (unknown spec key, missing `zone` / `ink`, undeclared class or palette
  colour, a cell without `<section>/<test> <web|ios|android>`, a PRED / PALETTE that redefines a class, a declaration
  of a type the check never foresaw — `cannot be checked (<Error>)` — or a module that calls `sys.exit()`), a `--json`
  path that cannot be written (tested by opening it for append — no byte written, removed again if it was new).
- after the read-out, exit 2 when it would exit 0 having measured nothing (every key UNMEASURED, no gating key in scope,
  no self-check failure, not `--self-test`): `REFUSED — none of the N keys in scope was measured (all UNMEASURED)`.
- any error nobody planned for (e.g. numpy absent when both captures of a gating cell exist): exit 2, ONE stderr line
  `REFUSED — could not finish: <Class>: <message> (exit 2; TITAN_DEBUG=1 prints the stack)`; same for residual_cli.py.
- exit 0 / 1 (gating FAIL or probe self-check) / 2 (usage, refusal, STALE, unusable input, unplanned error) / 3 (gating UNMEASURED); `--self-test` 0 iff
  gating all FAIL, controls all PASS, report all FAIL. stdout read-out and `--json` record are the wave-55 runner's.

```
python3 -B tools/titan/geometry/residual_cli.py <run> --base <base> --residual-specs <file.py> [--runs-root <dir>] [cell ...]
```
- every declared cell (sorted) by default; one line per cell `{cell:78} {state:8} {line}`; exit 0 all OK, 1 any not OK,
  2 usage / an absent run or base (gate_common.require_run, roots named) / an unusable specs module / an empty value.
- the base in each line (`vs <base>`) is its canonical id (run_id over the runs roots; outside every root: its dir name).

Specs data module contract: defines `SPECS = {cell: spec}`; optional `WINDOWS_ALSO = ['<run>:<cell>']`, optional
`PRED` / `PALETTE` (new class names only; redefining a class is refused at load, exit 2). Declarations are checked
at load by `geomlib.residual.check_specs` (spec keys `zone ink vacate aa palette windows`).

## GOLDENS

| # | command (shared) | expected record / oracle | result | CI | runs / last green |
|---|---|---|---|---|---|
| G1 | `gate.py wave54-final --base wave54-final --self-test --wave 55 --tree-root <mirror> --residual-specs <specs> --json X` | frozen `wave55-plan/geometry-gate.py` (blob 4fe13399…) run from a scratch mirror on the same args | DIFFERENTIAL(4fe13399c1dba144fd08bf4bf8abcfbecc6ab195, wave54-final identity pair + wave-55 plan): stdout 59647 B and JSON 141998 B byte-equal, both exit 0, `self-test: HOLDS` | no | wave54-final; 2026-12-18 |
| G2 | `gate.py wave55-final --base wave55-open --wave 55 --tree-root <mirror> --residual-specs <specs> --json X` (the plan's closingCmd) | frozen gate from the mirror, same inputs | DIFFERENTIAL(4fe13399c1dba144fd08bf4bf8abcfbecc6ab195, wave55-final/wave55-open): stdout 53231 B and JSON 138487 B byte-equal, both exit 1 | no | wave55-final, wave55-open, wave54-final (read by probes); 2026-12-18 |
| G3 | same as G2 | committed `wave55-gate/geometry-final.json` + `geometry-final.out.txt` | PROJECTION(drop-wave55-pre-reads): equal after dropping, on both sides, the 5 rows (JSON row objects; stdout row line + its `line:` / `residual:` lines) of `L3 [S] bidi-tab-001 android rtl-rows`, `L5 [H] counter-suffix ios`, `L5 [T] counter-suffix ios`, `L6 [X] …-safe-001 android`, `L6 [X] …-safe-002 android`, the JSON key `gatingFail`, and the 4 summary-count lines (`geometry-gate `, `  by class: `, `  residual (round 6): `, `revert rule 4 names: `). Why: those 5 keys read the decided device pictures of run `wave55-pre` (positioned-parent-slot INK_RUN, counter-suffix-rows TWIN_RUN, residual WINDOWS_ALSO), pruned 2026-11-17; the frozen gate gives the same 5 differences on today's tree (G2), so they are input loss, not tool drift. 225/230 rows byte-equal as JSON; not IDENTICAL. | no | as G2; 2026-12-18 |
| G4 | `residual_cli.py wave55-final --base wave55-open --residual-specs <specs>` | frozen `residual-read.py` (blob 5f37efd9…) from the mirror | DIFFERENTIAL(5f37efd912b3ac8cc854c83ca22d4306b61509bd, wave55-final/wave55-open): 35 lines byte-equal, both exit 1 (safe-001/-002 FAIL 32/30 px for the same wave55-pre reason) | no | wave55-final, wave55-open; 2026-12-18 |
| G5 | 9 argument sets on one synthetic tree (stdlib probes, synthetic runs; the frozen gate + residual-read COPIED into a mirror; stub `numpy` / `PIL` packages on PYTHONPATH because the frozen engine imports them at load — no pixel is decoded on either side since every residual capture is absent) | frozen gate, same inputs | DIFFERENTIAL(4fe13399c1dba144fd08bf4bf8abcfbecc6ab195, synthetic tree built in the test): stdout + stderr + JSON + exit byte-equal for: mixed verdicts (exit 1), `--sections`, `--self-test` HOLDS / FAILS, probe self-check failure, exit 3, unknown scope, STALE, 0 keys | YES | none (synthetic) |
| G6 | `wave55_residual_specs.py` vs frozen `residual-read.py` lines 82-151 | the frozen file's text, and its executed SPECS / WINDOWS_ALSO | verbatim line pin (JS) + data equality (Python, frozen source executed from a copy with stubs when numpy is absent) | YES | none |
| G7 | `wave54-gate/geometry-final.{json,out.txt}` | — | NOT REPRODUCIBLE(wave-54 runner semantics: no interpreter pin / keyCells / residual — a wave-54 compat mode is out of scope; and run wave54-open is pruned). The frozen per-wave copy is the record. | — | — |
| G8 | `wave55-gate/geometry-stage1*.json`, `geometry-stage2.json`, wave-53 / wave54-plan gate records | — | NOT REPRODUCIBLE(runs wave55-pre / wave55-probe / wave53-* pruned) | — | — |

Commands are in `proofs.sh.txt`; the transcript of the last run is `proofs.txt` (2026-12-18T12:42Z, skeptic round; first run 11:59Z). The same G1-G4
comparisons run as the four `local golden:` tests (run ids in `fixtures/geometry/goldens.json` `runs`).

## TESTS

`tools/titan/geometry.test.mjs`: 106 top-level tests, static (literal arrays only) — round 4 +3 (ROUND 4 below). (58 before the skeptic round, 87 after
it; verify round +16: unusable inputs +7, stdlib Python cases +5, identity by letter case 1, nothing measured 1, unplanned
error 2. The counts in the list below are the skeptic-round ones; the verify-round additions are listed in VERIFY ROUND.)
- unit, JS-only, CI: forward-use no-wave-literal (1), specs verbatim pin (1).
- unit, stdlib Python, CI: usage through a tmp symlink for gate.py and residual_cli.py (2), forward-use end-to-end on a
  synthetic plan for wave 97 via `--exp` with base and residual specs taken from the plan and a numpy that refuses to
  import (1), refusals (11), unusable inputs of gate.py — exit 2, no traceback, no probe spawned (a probe leaves a mark
  file) (19), unusable inputs of residual_cli.py (4), run spellings — run and base by path read what their ids read (1),
  plan coverage — part / paintOrderOnly tally keys and `requires` / `a|b` in the STALE guard (1), stdlib Python
  cases (19).
- differential, CI: G5 (9).
- pixel Python cases, PIL + numpy, skip on CI: engine reads (11, incl. specs-module classes registered and WINDOWS_ALSO
  wired through the stdlib wrapper), frozen parity (2) — 13; plus the literal-list-vs-discovery check (1).
- local-run goldens: G1, G2, G3, G4 (4).
- every temp tree the file makes is removed on process exit (`process.on('exit')`): `$TMPDIR/geometry-*` count was 594
  before and after the three full runs below.

```
node --test tools/titan/geometry.test.mjs                       (TITAN_RUNS_ROOT/TITAN_TREE_ROOT = CAMP)
# tests 103  # pass 103  # fail 0  # skipped 0
env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/geometry.test.mjs
# tests 103  # pass 2  # fail 0  # skipped 101
CI-like: env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT PYTHONNOUSERSITE=1 TITAN_PYTHON=/usr/bin/python3 (3.9.6, no PIL/numpy)
# tests 103  # pass 85  # fail 0  # skipped 18
```
Python: interpreter `/opt/homebrew/bin/python3.12` (3.12.12, PIL 12.2.0, numpy 2.4.4): all 37 Python cases RAN
(24 stdlib + 13 pixel), 0 skipped; the driver fails a case whose unittest output says `skipped`. The stdlib cases, the
refusals and the differentials also pass under `/usr/bin/python3` 3.9.6 without PIL / numpy (the CI-like run). Records:
`tests.txt` (verify round, 2026-12-18T13:48Z). `$TMPDIR/geometry-*` count 594 before and after.

## MUTATIONS

Protocol: `mutate.mjs.txt` copies the file, records its sha256, applies one exact-text edit, runs only the target tests
(`--test-name-pattern`, local inputs set), copies the file back and re-verifies the sha256 (all "restored … OK" in
`mutations.txt`; final digest list diffed equal to the pre-mutation list). 58 mutations; every test was KILLED by at
least one. One line per test (mutation id → `mutations.list.py.txt`):

- usage gate.py — M01 gate.py realpath→abspath: KILLED
- usage residual_cli.py — M02 residual_cli.py realpath→abspath: KILLED
- forward use: no wave literal — M03 `_TAG = 'wave55'` code line in captures.py: KILLED
- data: specs verbatim — M04 one WINDOWS coordinate changed in the specs module: KILLED
- forward use: synthetic plan e2e — M05 plan `base` ignored; M06 plan `geometryGate.residualSpecs` ignored; M07 engine imported before path checks: KILLED (each)
- differential mixed verdicts — M08 control FAIL mark `!c`→`!C`: KILLED
- differential --sections — M09 NOT PROBED text: KILLED
- differential self-test holds — M10 HOLDS text: KILLED
- differential self-test violations — M11 FAILS text: KILLED
- differential self-check — M12 SELF-CHECK text: KILLED
- differential exit 3 — M13 exit 3→4: KILLED
- differential unknown --sections — M14 unknown-scope text: KILLED
- differential STALE — M15 STALE text: KILLED
- differential 0 keys — M16 0-keys text: KILLED
- refusal no plan / --exp+--wave / flag without value — M17 usage refusals exit 2→1: KILLED (3)
- refusal no base — M18 missing base not refused: KILLED
- refusal base == run — M19 identity not refused (also M05): KILLED
- refusal base without sections — M20: KILLED
- refusal undeclared residual — M21: KILLED
- refusal empty --lanes entry — M22 empty entry accepted: KILLED (M14 survived here by design: the test checks the `REFUSED — unknown scope` prefix only)
- refusal keys without keyCells — M23: KILLED
- refusal off-interpreter cmd — M24: KILLED
- refusal second positional — M25 `len(args) != 1`→`< 1`: KILLED
- test_capture_path — M26 file prefix `wpt__`→`wpt_`: KILLED
- test_cell_strips_html_only_when_present — M27 always strip 5 chars: KILLED
- test_refs_dir — M28 `refs`→`ref`: KILLED
- test_paths_order — M29 label order (and M26): KILLED
- test_offsets — M30 4 token offsets: KILLED
- test_contiguous_tokens_only — M31 set-inclusion match: KILLED
- test_short_line — M32 SURVIVED (a no-op on a 1-token line); M32b prefix match over the whole line: KILLED
- test_norm_and_script_of — M33 last `.py` token: KILLED
- test_last_hit_wins — M34 first hit: KILLED
- test_missing_is_unmeasured — M35 MISSING checked on the last hit only: KILLED
- test_contains_and_padding — M36 expected string not normalised: KILLED
- test_also_sources — M37 sources of other cells used: KILLED
- test_missing_run_then_base — M38 run/base swapped (and M07): KILLED
- test_no_spec — M39 NO SPEC text: KILLED
- test_load_requires_specs — M40 missing SPECS accepted: KILLED
- test_specs_module_equals_frozen_declarations — M04: KILLED
- test_specs_module_loads — M41 one declaration popped: KILLED
- test_identity_reads_zero — M42 every pixel differs: KILLED
- test_paint_outside_the_zone — M43 outside read disabled: KILLED
- test_moved_shape_vacates_to_background_only — M44 vacated colour check removed: KILLED
- test_hole_in_a_shape_that_did_not_move — M45 hole check removed: KILLED
- test_non_class_colour_inside_a_rect_zone — M46 neutral AA not accepted: KILLED
- test_second_component_in_a_window — M47 `n > 1`→`n > 99`: KILLED
- test_size_mismatch_counts_every_pixel — M48 counts rows only: KILLED
- test_decided_picture_accepted_inside_a_window — M49 decided picture ignored: KILLED
- test_png_pair_ok_and_fail_lines — M50 OK line text: KILLED
- test_read_arrays_equals_frozen_on_every_declared_cell — M51 band zone one row short: KILLED
- test_bands_and_paths_equal_geometry_common — M52 band gap `>`→`>=` in pixels.bands: KILLED
- python literal list vs discovery — M53 an unlisted case added to test_protocol.py: KILLED
- local golden selftest DIFFERENTIAL — M54 summary label: KILLED
- local golden final DIFFERENTIAL — M55 `line:` tail 220→219: KILLED
- local golden final PROJECTION — M56 JSON `contains` '' instead of null: KILLED
- local golden residual DIFFERENTIAL — M57 cell column 78→77: KILLED

Skeptic round (2026-12-18, `skeptic-mutations.txt`, same harness, every file restored and its digest re-verified; the
20 package / fixture digests diffed equal to the pre-mutation list): 24 mutations, 34 (test, mutation) pairs, all KILLED.
- R01 absent run not refused → unusable: an absent run: KILLED
- R02 probes handed the raw spelling → run spellings: KILLED
- R03 run the probes cannot read not refused → unusable: a run given as a path the probes cannot read: KILLED
- R04 identity by resolved dir not checked → unusable: the identity pair spelled another way: KILLED
- R05 empty flag value accepted → unusable: an empty --base value: KILLED
- R06 plan printed resolved → unusable: --wave of an absent plan: KILLED
- R07 unreadable plan not refused → unusable: not JSON; a directory: KILLED (2)
- R08 plan shape not checked → unusable: no interpreter; no lanes; tally entry without keys; reverted without lane: KILLED (4)
- R09 absent tree root not refused → unusable: a --tree-root that does not exist: KILLED
- R10 --json dir not checked before the probes → unusable: --json into a missing directory: KILLED
- R11 unreadable specs file not a SpecsError → unusable: a --residual-specs file that does not exist: KILLED
- R12 specs load error not a SpecsError → unusable: a specs module with a syntax error (gate.py and residual_cli.py): KILLED (2)
- R13 specs not checked at load → unusable: cell without platform; undeclared class; no ink; redefined class: KILLED (4)
- R14 undeclared class not reported → test_check_refuses_what_the_engine_would_crash_on; unusable: undeclared class: KILLED (2)
- R15 classes.extend `if clash:` → `if False:` (skeptic S4 #2) → test_extend_refuses_a_redefined_class: KILLED
- R16 extra classes never registered (skeptic S4 #1) → test_specs_module_classes_are_registered: KILLED
- R17 `also = []` (skeptic S4 #3) → test_decided_picture_source_wired_through_windows_also: KILLED
- R18 tally parts `('full',)` (skeptic S4 #4) → plan coverage: KILLED
- R19 `set([spec])` in the STALE guard (skeptic S4 #5) → plan coverage: KILLED
- R20 residual_cli reads absent runs as MISSING → residual_cli unusable: an absent run; an absent base: KILLED (2)
- R21 residual_cli SpecsError not caught → residual_cli unusable: syntax error: KILLED
- R22 residual_cli accepts an empty value → residual_cli unusable: an empty --base value: KILLED
- R23 an unlisted Python case (the case list changed) → python: the literal case list equals unittest discovery: KILLED
- R24 = M04 again (test_specs_module_equals_frozen_declarations' module-restore logic changed) → KILLED

Verify round (2026-12-18, `mutations-verify.txt`, harness `mutate-verify.mjs.txt`: each mutant applied to a `mktemp -d`
mirror of tools/titan, the mirror's test file run, the mirror file restored from W; W's 23 owned digests unchanged):
36 mutations V01-V36, 46 (test, mutation) pairs, all KILLED — one line per mutation with its tests in VERIFY ROUND and
in `mutations-verify.list.py.txt`.

## DEVIATIONS FROM CONTRACT

1. `--base` precedence: the explicit flag wins over the plan's `base` (§2 says "read, in order, from an OPTIONAL
   expectations key when present, then from a CLI flag"). Taken literally the identity self-test (`--base wave54-final`
   with a plan whose base is wave55-open) could not be run; §2's own `--base` sentence ("exp.base when the plan has it,
   else required") reads as a default. Same for `--residual-specs` vs `geometryGate.residualSpecs`.
2. Refusal texts that named a wave or a fixed root changed (no record in this lane's goldens pins them):
   base == run now says "(the plan's base)" instead of "(wave55-open)"; the absent-base refusal lists the roots searched
   instead of "under tools/titan/runs"; the undeclared-residual refusal names the specs file (or "no --residual-specs")
   instead of "residual-read.py SPECS"; usage errors (flag without value, no plan, no base) go to stderr with the usage
   line (gate-common wording) where the frozen runner printed bare text or crashed. All other output is byte-identical.
   Skeptic round, behaviour the frozen runner did not have (no record pins any of it; G1-G5 are unchanged): an absent run
   is refused (exit 2) instead of read as MISSING; run == base is also refused when the spellings differ but resolve to
   one dir (new wording "… is the run itself (<run> resolves to the same run dir) …"; the string-equal case keeps the old
   text); a run / base the probes cannot see under `<tree root>/tools/titan/runs` is refused; empty flag values, an
   unreadable or mis-shaped plan, an unusable specs module, an absent `--tree-root` and a `--json` outside an existing
   directory are refused (exit 2) before any probe runs. residual_cli.py refuses an absent run / base (exit 2) where the
   frozen read printed MISSING per cell.
3. The wave-55 closing record is PROJECTION, not IDENTICAL (G3): run wave55-pre is pruned; G2 shows the frozen gate gives
   the same output on today's inputs.
4. The CI differential (G5) puts empty stub `numpy` / `PIL` packages on PYTHONPATH for BOTH tools, because the frozen
   runner imports its residual engine at load and CI has no numpy. Nothing calls into them (every residual capture is
   absent), so the comparison covers the gate's logic, not pixel reads; pixel parity is G1/G2/G4 + the pixel cases (local).
5. Verify round, behaviour the frozen runner did not have (no record pins any of it; G1-G5 unchanged, the G5
   differential's inputs never reach these paths — its probe's new `{base}` echo receives the id on both sides):
   - letter-case identity: `synth-open --base SYNTH-OPEN` on a case-insensitive volume → `REFUSED — … is the run itself`
     exit 2 (frozen: string compare, read the pair, exit 1 / 3);
   - nothing measured: an existing run with an empty `sections/`, no gating key in scope → `REFUSED — none of the 2 keys
     in scope was measured (all UNMEASURED)` exit 2 (frozen: summary line, exit 0);
   - an unplanned error (numpy absent, both captures of a gating cell present) → one stderr line, exit 2 (frozen:
     traceback, exit 1); a specs module that crashes the check or calls `sys.exit(0)` → `REFUSED — residual specs …`, exit 2;
   - `--json` a read-only dir / file → refused before any probe, exit 2 (frozen: traceback after the read-out, exit 1);
   - refusal wording changed (no record pins it): `--json X cannot be written (<Error>)` (was `not a file in an
     existing directory`), and the probe-read refusal ends `where <name> is absent or another dir: …` (was one of two
     texts by a branch no test pinned).
6. `gate.py` is 303 lines (target ≤300; the main() wrapper for the catch-all added the lines) and `geometry.test.mjs`
   566 (already 488 before this round); neither is split here — splitting the driver would scatter one static list.
7. The specs data module is executed with `exec(compile(...))` from the path the caller names (the frozen runner used
   `spec_from_file_location` on its sibling). CodeQL may flag it as dynamic code; it is a tracked per-wave data file.

## ORCHESTRATOR REQUESTS

- `tools/titan/code-paths.txt`, append: `:(exclude)tools/titan/geometry` (the gate and its library read a finished run;
  nothing in a device build imports them).
- `tools/titan/README.md`, add a row: "`geometry/gate.py` — the geometry gate (R6 / revert rule 4): runs a plan's
  geometry probes for a run/base pair, verdict per key, residual read on gating / tally keys, JSON record for
  adjudicate. `geometry/residual_cli.py` — the residual read alone. `geometry/geomlib/` — shared pixel library
  (captures, primitives, colour classes, residual engine). Per-wave data: `--residual-specs <wave>_residual_specs.py`.
  Tests: `geometry.test.mjs` (PIL / numpy cases skip on CI)."
- `tools/titan/fixtures/README.md`, add a row: "`geometry/` — goldens.json (runs wave54-final, wave55-final,
  wave55-open; frozen paths + blob shas; the named projection), `wave55_residual_specs.py` (verbatim
  residual-read.py:82-151 under a header)."
- Doc test count: this file adds 106 to `# tests` (58 before the skeptic round, 87 after it, 103 after the verify round).
- `tools/titan/gate_common.py`: add the Python twin of gate-common.mjs `unfinishedLine()` —
  `def unfinished_line(e): return 'REFUSED — could not finish: %s: %s (exit 2; TITAN_DEBUG=1 prints the stack)' % (e.__class__.__name__, str(e).split('\n')[0])`
  — so every Python tool prints the same line. Meanwhile `geometry/geomlib/cli.py` holds a local copy (`unfinished_line`,
  `run(main, *args)`); when the twin lands, cli.py imports it instead (no output change).
- For the wave-workflow lane: the two refusal texts its test expects (`has no sections/ directory`, from gate.py's absent
  run / base checks) and the order "plan check, then base, then run" are UNCHANGED by the verify round. New before them:
  only the `--json` write test (when `--json` is given), with its own wording.

## FOLLOW-UPS

- A named secondary run that is absent (WINDOWS_ALSO in the residual; INK_RUN / TWIN_RUN inside frozen probes) is
  skipped silently, turning recorded-OK cells into FAIL with no message (the 5 G3 rows). Should read MISSING (or exit 2).
  Not fixed: it changes bytes against the frozen runner.
- (Fixed in the skeptic round: an absent run is now refused; a run / base the probes cannot see under the tree root —
  a path elsewhere, or a `--runs-root` that differs from the tree's runs — is refused instead of read by half.) The
  requirement that the tree root hold the runs goes away once probes take roots (port onto geomlib).
- `$TMPDIR/geometry-*`: 594 directories left by earlier runs of this file (before it cleaned up) were not deleted here;
  they are scratch of this lane's test only and may be removed by hand.
- Wave-55 label text kept verbatim in the default output: the "geometry-gate" summary label, "residual (round 6)",
  "revert rule 4 names", the "(L1 glyphs, L6 [X], L3 / L5 [C] / [K], L4 crop)" lane names in the identity refusal.
- Out of scope per scope note / contract: porting probes onto geomlib (and the probe harness / colour-class unification
  that would come with it); a wave-54 compat mode; JSON residual specs and teaching fix-r6.zones.py to write the data
  module instead of rewriting engine source; scipy.
- `classes.extended` mutates the module-level tables for the length of a read (the numpy engine reads them by import):
  two reads with DIFFERENT specs modules interleaved in threads would see each other's classes. The CLIs are single
  threaded; a threaded library caller should pass the classes through the engine instead (an engine signature change,
  out of scope here: pixel parity is pinned on the current engine).
- Probe cmds are split on whitespace (`cmd.split()`): a tree root or run path with spaces breaks them (frozen behaviour).
- `geometryGate.residualSpecs` is a NEW optional plan key this tool reads (wave 55 lacks it; nothing requires it).

## SKEPTIC ROUND

Findings in `skeptic.md` (2026-12-18). Each was reproduced first (commands of skeptic.md, bash, mirror rebuilt from
`git archive`), then fixed; outputs after the fix quoted from the same commands.
- S1 fixed — absent run refused: `gate.py nosuchrun --base wave55-open --lanes L1,L4 …` → `REFUSED — run nosuchrun has no
  sections/ directory (looked under: <runs roots>)`, exit 2, no --json (was exit 0, `PASS 0 · FAIL 20 · UNMEASURED 63`);
  whole plan: same refusal (was exit 1 after 26 probes); residual_cli.py nosuchrun → exit 2 naming the roots (was 35
  MISSING, exit 1). Tests: unusable "an absent run", residual_cli "an absent run" / "an absent base"; R01, R20.
- S2 fixed — probes get the resolved dir's name, and the gate refuses unless `<tree>/tools/titan/runs/<name>` is that
  dir: `$RR/wave55-final --base wave55-open --lanes L1,L4` → `83 keys — PASS 49 · FAIL 34 · UNMEASURED 0`, exit 0, equal to
  the id; `--base $RR/wave55-open` → control 49 (PASS 49); a link `other/xx -> wave55-final` → same read; a run dir outside
  the tree's runs → `REFUSED — run … is not a run the probes can read`, exit 2. Tests: "run spellings", unusable "a run
  given as a path the probes cannot read"; R02, R03.
- S3 fixed — all four repro commands now exit 2 with one line: `/nonexistent/specs.py cannot be read
  (FileNotFoundError)`; `--wave 54` / `--wave 53` → `the plan tools/titan/results/wave5x-plan/expectations.json is not a
  geometry plan this gate can read: no "interpreter" string …`; residual_cli `/nonexistent.py` → stderr refusal. The
  synthetic list (no interpreter, no lanes, non-JSON, a directory, tally entry without keys, reverted without lane, cell
  without platform, absent tree root, --json into a missing dir, undeclared class, no ink, redefined class, syntax error)
  is 17 static tests, each asserting exit 2, no `Traceback`, and that no probe ran. R07-R14, R21.
- S4 fixed — tests added for all five surviving mutations; each now KILLED (R15-R19). Required making
  `geomlib.classes` import without numpy (np looked up at call time) so `extend` and the specs check run on CI.
- S5 fixed — `--base ""` → `REFUSED — --base given an empty value`, exit 2 (any value flag; residual_cli too). R05, R22.
- S6 fixed — identity compared by resolved dir: `wave55-open --base wave55-open/` → `REFUSED — --base wave55-open/ is the run
  itself (wave55-open resolves to the same run dir) …`, exit 2. R04.
- S7 fixed — refusals print the plan as typed: `--wave 99` → `plan not found: tools/titan/results/wave99-plan/expectations.json`;
  `--wave 54` → the repo-relative path (above). R06.
- S8 fixed — geometry.test.mjs removes every temp tree on exit (594 → 594 across three full runs); proofs.sh.txt rebuilds
  its mirror from `git archive HEAD` + links to $TITAN_RUNS_ROOT / $TITAN_TREE_ROOT refs (no scratchpad pointer) and removes
  it on exit. Re-run 2026-12-18: G1 / G2 / G4 byte-equal again (stdout 59647 / 53231 B, JSON 141998 / 138487 B, sha256
  prefixes 84f9484157c60477 / 604c41813a61e4fe / c9ebde417c33b01d / 7fe74b50e8c1c52c, as before), and the three
  `*.shared.out.txt` records `cmp`-equal to their pre-round copies.
Also: test_specs_module_equals_frozen_declarations popped a REAL numpy from sys.modules after importing it (harmless until
load_specs started importing geomlib.classes, then a RecursionError); it now restores only the stubs it planted.

## VERIFY ROUND

Findings in `verify.md` (2026-12-18, second reviewer). Each reproduced first with its own script (verify.md's python block,
run from the scratchpad against W) — output then: N1 exit 3, N2 tracebacks exit 1 (×4) and exit 0 (sys.exit), N3
tracebacks exit 1 (×2), N5 ValueError / SpecsError, N6 exit 0 — matching verify.md. The runMain change in gate-common.mjs
does not reach these Python CLIs, so none was already closed. The same script after the fixes: N1-N3 and N6 exit 2 with
one line and no traceback, N5 `ok` twice. Mutants: V01-V36, all applied to a `mktemp -d` mirror of tools/titan (never in
place), 46 (test, mutant) pairs, all KILLED; W's 23 owned digests unchanged during the run (`mutations-verify.txt`).

- N1 fixed — identity compared with `os.path.samefile` (device + inode), so a letter-case spelling on a case-insensitive
  volume is refused: `REFUSED — --base SYNTH-OPEN is the run itself (synth-open resolves to the same run dir)`, exit 2.
  Test "identity: the base spelled in another letter case…" (on a case-sensitive volume the same input is an absent base,
  also exit 2; the test asserts whichever the volume gives). V01 KILLED (this host folds case).
- N2 fixed (class) — load_specs turns ANY exception of check_specs into `SpecsError … cannot be checked (<Error>: …)` and
  catches `SystemExit` raised by the module (`failed to load (SystemExit: 0)`), so library callers get SpecsError too;
  behind it, the CLI catch-all (N3). Tests: stdlib `test_load_turns_every_failure_into_a_specs_error` (6 shapes incl. the
  four of verify.md), unusable inputs "ink holds a list", "WINDOWS_ALSO is an int", "calls sys.exit(0)". V02, V03 KILLED.
- N3 fixed (class) — (a) `--json` is tested by opening it for append before any probe (one test for every reason: no dir,
  read-only dir, read-only file, a dir; no byte written; a file it created is removed): tests "--json into a missing
  directory / onto a directory / into a read-only directory / onto a read-only file", plus every unusable-input case now
  asserts no `--json` file is left behind. (b) ONE top-level catch-all, `geomlib/cli.py run()`, wraps gate.py (body moved
  into `main()`) and residual_cli.py: an unplanned error is exit 2 with one stderr line, `TITAN_DEBUG=1` adds the stack.
  Tests "unplanned error: gate.py / residual_cli.py" (numpy blocked, both captures of a gating cell present). V04, V05,
  V07, V08, V09 KILLED.
- N4 fixed — every listed survivor now has a failing test: plancheck by `tests/test_plancheck.py` (one row per refusal
  branch + accepted plans that fail a stricter check; V15-V24), check_specs by `test_check_names_every_shape_it_refuses`
  (one row per branch and per zone / window condition + accepted shapes; V25-V36), probe_id's link-target name by a link
  outside the tree under another name in "run spellings" (V12), `.replace('<base>', BASE_ID)` by the synthetic probe now
  echoing the base it was handed (`{base}` in its lines; V13), `.strip()` by "a blank --base value" (V14), the `--json`
  isdir arm by the new write test (V04). Removed instead of pinned: the probe-read refusal's "is another dir / is absent"
  branch (one text now). No guard was deleted as redundant: plancheck and check_specs refuse BEFORE any probe with a named
  reason, which the catch-all (after the fact, generic) does not replace; they are now fully pinned.
- N5 fixed — a specs module's classes are registered only for the length of a read (`classes.extended`, a context manager
  that takes the names out again, also when the read raises); Residual.engine() no longer extends for good. A second
  Residual and a second load_specs of the same module in one process both work. Tests: stdlib
  `test_extended_classes_do_not_outlive_the_read`, pixel `test_specs_module_classes_are_registered` (now reads twice and
  reloads). V10, V11 KILLED. Thread-safety caveat under FOLLOW-UPS.
- N6 fixed (inherited; small, no recorded byte changes) — a read that would exit 0 having measured nothing is refused,
  exit 2 (`none of the N keys in scope was measured`), no `--json`. Scoped to "would exit 0" (no gating key, no self-check
  failure, not --self-test) so the exit-1 / exit-3 / self-test paths keep the frozen codes — the first draft refused every
  all-UNMEASURED read and the G5 differential "SELF-CHECK failure (exit 1)" caught it. Documented difference (DEVIATIONS 5).
  Test "nothing measured…"; V06 KILLED.
- S8 observation (verify.md S8 row: mutate.mjs.txt:11 / mutations.list.py.txt:63 write under the session scratchpad) —
  fixed going forward: the verify-round harness `mutate-verify.mjs.txt` uses a `mktemp -d` mirror and no scratchpad path;
  the two old files stay verbatim as the record of what ran in rounds 1-2 (FILES paragraph).
- Note drift corrected: FILES digests (23 files), test counts (103), Python cases RAN (37), CLI refusals and exit codes.

Goldens re-run (`proofs.txt`, 2026-12-18T13:48Z, `proofs.sh.txt` unchanged): G1 stdout 59647 B / JSON 141998 B and G2
53231 B / 138487 B byte-equal frozen vs shared, sha256 prefixes 84f9484157c60477 / c9ebde417c33b01d / 604c41813a61e4fe /
7fe74b50e8c1c52c as before; G3 the same 5 named rows + summary lines differ; G4 35 lines byte-equal; the three
`*.shared.out.txt` records `cmp`-equal to their pre-round copies; G5 / G6 green in all three environments. Ignored-files
check: empty; forward-use grep: empty; `runs/wave<digits>` guard on test code lines: empty; no `__pycache__`;
`git status` of `tools/titan/results/wave5*`: clean; no `wave56-*` path in W.


## ROUND 4

Final fix round (2026-12-20); one item. Resumed state checked first: the 23 owned digests matched the note (no
unrestored mutation), and the note said COMPLETE (no PARTIAL round 4 to resume).

- cross/verdict-integrity.md S4 — FIXED. gate.py wrote `{"run": <as typed>, "base": <as typed>}`, so a run named by
  path never matched score-gate's id-shaped record in adjudicate's GEOMETRY PAIR guard. Reproduced as the reviewer's own
  mutant W01 (record `run` / `base` as typed): the new test fails on it. Now `run` / `base` in the JSON record, the summary
  line `geometry-gate <run> (base <base>…)` and the residual label `vs <base>` (gate rows and residual_cli.py lines — the
  sibling in residual_cli.py the item asked to check, plus the same label inside gate rows) carry the canonical id:
  `geomlib.captures.run_id(run_dir, roots)` — the dir's link-target name first, then the name as given (a runs-root entry
  linked outside every root keeps its id), then any root entry that is the same dir (`samefile`: letter case), real
  entries before links. gate.py's probe_id now IS that function over `<tree>/tools/titan/runs` (one id for the probes and
  the record); residual_cli.py uses it over gate_common.runs_roots and falls back to the base dir's own name. Refusals
  still print the run as typed. Evidence: tests "canonical run id: a run and a base typed as a path, relative, with a
  trailing slash or through an alias write the id's record" (CI, stdlib: absolute path, relative path, trailing slash,
  alias outside the runs root, alias inside it — each JSON record and stdout byte-equal to the id's; plus a root entry
  linked outside every root with a second entry for the same dir → records `synth-link`), "canonical run id: the residual
  read labels a base typed as a path or alias by its id (gate.py and residual_cli.py)" (PIL + numpy: real identical PNGs,
  `residual 0 / 0 / 0 vs synth-open` for every spelling; a base outside every root → `vs open-copy`), and the stdlib case
  `tests.test_captures.RunId.test_run_id_names_the_dir_by_its_own_name` (every branch of run_id).
- Mutations (`mutations-round4.list.py.txt`, output `mutations-round4.txt`; harness `mutate-verify.mjs.txt`, every mutant
  applied to a `mktemp -d` mirror of tools/titan, never in place; W's 23 owned digests unchanged during the run): W01
  reviewer's mutant (record as typed), W02 summary as typed, W03 link-target name never tried, W04 as-named before link
  target, W05 as-named fallback removed (SURVIVED on the first run — the scan fallback covered it; the tests gained a second
  root entry for the same dir, then KILLED), W06 scan removed, W07 scan prefers a link, W08 gate residual label as typed,
  W09 residual_cli label as typed, W10 identity by string, W11 missing roots not skipped, W12 outside-root base labelled as
  typed: 12 mutants, 17 (test, mutant) pairs, all KILLED.
- Goldens re-run (`proofs.txt`, 2026-12-20T19:54Z): G1 stdout 59647 B / JSON 141998 B and G2 53231 B / 138487 B
  byte-equal frozen vs shared, sha256 prefixes 84f9484157c60477 / c9ebde417c33b01d / 604c41813a61e4fe / 7fe74b50e8c1c52c
  (unchanged since round 1); G3 the same diff lines as the previous transcript (5 named rows + summary counts); G4 35 lines
  byte-equal; the three `*.shared.out.txt` records `cmp`-equal to their pre-round copies; G5 (9 differentials, ids only)
  green in all three environments. `proofs.sh.txt` changed: its scratch mirror now holds COPIES of the three runs (rsync
  without the runs' 90 `node_modules` links, which point into CAMP) and a `cp -c` clone of the refs instead of two
  `ln -s` into CAMP, and passes `--runs-root <mirror>/tools/titan/runs` to the shared gate / residual_cli.
- Tests (`tests-round4.txt`): 106 = 103 + 3.
  ```
  1 local:          # tests 106  # pass 106  # fail 0  # skipped 0
  2 CI-like:        # tests 106  # pass 2    # fail 0  # skipped 104
  3 campaign-like:  # tests 106  # pass 106  # fail 0  # skipped 0
  CI-like + /usr/bin/python3 3.9.6 (no PIL / numpy): # tests 106  # pass 87  # fail 0  # skipped 19
  ```
  Python: /opt/homebrew/bin/python3.12 (3.12.12, PIL 12.2.0, numpy 2.4.4): 38 Python cases RAN (25 stdlib + 13 pixel), 0
  skipped. Callers (adjudicate, plan, readout, wave-workflow tests) green in env 2, env 2 with python 3.9 and env 1.
- New documented difference (DEVIATIONS 8): the frozen runner recorded `run` / `base` (and the summary line) exactly as
  typed; the shared gate records the canonical id. Input that shows it: `gate.py <runs>/synth-final --base
  <runs>/synth-open/ …` (or an alias) → frozen `"run": "<runs>/synth-final"`, shared `"run": "synth-final"`; same for the
  residual label `vs <base>`. Also changed: a run named through an alias INSIDE the tree's runs (`runs/alias-final ->
  synth-final`) is now handed to the probes as `synth-final` (was `alias-final`; the same dir either way). No differential
  depends on the old behaviour: G1-G5 name runs by id, and every one is byte-equal as before.
- Checks: ignored-files check empty; forward-use grep empty; `runs/wave<digits>` guard on test code lines empty; no
  `__pycache__`; `git status --short | grep -v '^?? tools/titan'` empty.
- FOLLOW-UP (orchestrator, not a lane file): score-gate.mjs records `path.basename(<candidate as found>)`, so a run handed
  to score-gate through an alias of ANOTHER name (`scratch/alias -> runs/x`) is recorded as `alias`, while the gate now
  records `x`; adjudicate then refuses (GEOMETRY PAIR, exit 2 — fails closed). Ids, paths and trailing slashes agree.
  Request below.

ORCHESTRATOR REQUEST (round 4): in `score-gate.mjs` main, record the canonical id the geometry gate records —
`path.basename(fs.realpathSync(dir))` when `tools/titan/runs/<that name>` is the same dir, else `path.basename(dir)` — so
an aliased run names the same id in both records; wave-55 records (runs by id, real dirs) are unchanged by it.

DEVIATIONS 8 (round 4): canonical run id in the record, the summary line and the residual label (see ROUND 4).

## CLOSING STEP

2026-12-20; one item, test-only (no code changed: `gate.py` is correct, the gap was a missing test). Resumed state checked
first: the 22 other owned digests in FILES match (`shasum -a 256 -c`); only `geometry.test.mjs` changed (its FILES digest
above is the new one, ee92c3eb…).

- verify4.md X1 — CLOSED. The round-4 refusal at `geometry/gate.py:151` (`probe_id`: a run is refused unless
  `<tree>/tools/titan/runs/<name>` IS the dir the gate resolved) was tested only with a dir outside every root, which the
  X1 mutant still refuses. Added one row to the UNUSABLE table: "unusable input (exit 2, no traceback, nothing probed): a
  --runs-root whose run is a same-named but different dir from the tree's" — `--runs-root <root>/runs2` holding its own
  `synth-final` / `synth-open` (different dirs from `<tree>/tools/titan/runs/synth-*`), run `synth-final`. Asserts exit 2,
  stdout contains `REFUSED — run synth-final is not a run the probes can read`, no traceback, no probe ran (mark file),
  no `--json` left behind.
- Mutant (`mutations-closing.list.py.txt`, harness `mutate-verify.mjs.txt` — applied to a `mktemp -d` mirror of
  tools/titan, never in place; W's 23 owned digests unchanged during the run; output in `tests-closing.txt`):
  C01 = verify4 X1, `name = run_id(run_dir, [os.path.join(TREE, 'tools', 'titan', 'runs')])` ->
  `name = run_id(run_dir, gate_common.runs_roots(runs_root))`: the new test KILLED (mutant: full read-out, exit 1,
  probes ran — the half-read verify4 describes: probes read `<tree>/tools/titan/runs/synth-final`, the residual reads
  `runs2/synth-final`); the old "a run given as a path the probes cannot read" SURVIVED, as verify4 found. Real code: the
  new test passes in all four environments.
- Goldens: no tool code changed, so every recorded output is unaffected; the G1-G4 `local golden:` tests ran green in env 1
  and env 3 (byte-equal frozen vs shared, G3 projection), G5 (9 differentials) and G6 green in env 1, 2b and 3.
- Tests (`tests-closing.txt`): 107 = 106 + 1.
  ```
  1  local inputs:   # tests 107  # pass 107  # fail 0  # skipped 0
  2  CI-like:        # tests 107  # pass 2    # fail 0  # skipped 105
  2b CI-python:      # tests 107  # pass 88   # fail 0  # skipped 19   (bare 3.12 venv, no PIL / numpy)
  3  campaign-like:  # tests 107  # pass 107  # fail 0  # skipped 0
  ```
  The 19 skipped in 2b all skip because the interpreter cannot import PIL / numpy: the 13 pixel cases, the canonical-id
  residual-label case, the literal-list-vs-discovery check, and the 4 local goldens (unchanged from round 4).
- Checks: `git status --short | grep -v '^?? tools/titan'` empty; ignored-files check (`!!` under tools/titan) empty; no
  `__pycache__`; nothing written under CAMP; scratch only under `mktemp -d`.
- Not fixed, recorded: verify4 minor 1 (X7, which run NAME the probes are handed is unpinned — the synthetic probe prints
  the `*` row for any name; fails closed with a real probe) and minor 3 (TESTS block transcript still shows the
  verify-round 103 lines; the ROUND 4 and CLOSING STEP blocks carry the current counts) — outside this step's item.

ORCHESTRATOR REQUESTS (closing step):
- Doc test count: `geometry.test.mjs` now adds **107** to `# tests` (was 106). No code-paths line and no README / fixture
  README row changes.

## CLOSING STEP — no-geometry wave

Cross-lane closing step (2026-12-21): a wave whose plan declares no geometry key can now finish (`cross/forward-use-chain-2.md` N1 / N2). Full record — the design, files changed with sha256, 58 mutants (all killed), the four environment lines — in `cross/no-geometry-wave.md` (runner `cross/no-geometry-wave.mutate.py.txt`, transcripts `cross/no-geometry-wave.mutants.txt`). This lane's part:
- `geometry/gate.py`: the "0 keys in scope" refusal (exit 2, no record) gains `; this plan declares no geometry key: the read-outs skip the gate (R6 not applicable)` only when the plan carries a non-empty `geometryGate.notApplicable`. `geometry.test.mjs`: 108 tests (was 107), one new refusal test (flag / no flag / empty / non-string).

STATUS: COMPLETE
