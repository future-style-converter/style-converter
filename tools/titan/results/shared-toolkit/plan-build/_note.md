# Lane plan-build — note

Owned (CONTRACT.md §3): `tools/titan/plan/plan_engine.py`, `tools/titan/plan/plan-build.py`, `tools/titan/plan.test.mjs`,
`tools/titan/fixtures/plan/`. Starts from `tools/titan/results/wave55-plan/plan-build.py` (blob
50772ae00b0fe24b892457156e8d3182f046323e, 1930 lines). Depends on `cells.mjs dump` (the synthetic snapshot),
`gate_common.py` (plan / run / code-paths resolution), `code-paths.txt` (the default `--code-paths`),
`watchlist-check.mjs` (the forward-use test reads the generated watchlist with it), and, in the forward-use test only,
`ab-diff.mjs`, `score-gate.mjs`, `probe-readout.mjs`, `control-check.mjs` (the rendered reader commands run as written).

Design: v1 is the mechanical split §3 decides. The engine is the frozen script's generic lines run as straight-line
code: `runpy.run_path` gives one namespace, as in the original. The wave-55 lane data, arms, prose and census glue
moved VERBATIM to `fixtures/plan/wave55/{lanes,expectations,decisions}.txt` (176812 bytes, within the 250 KB budget;
one hook line adapted in the skeptic round: `on_revert` returns `{'android': stems}`).
The engine execs them into its namespace at three points (after setup, after the probe-decision helpers, after the
probe decisions are applied). The scalars are in `fixtures/plan/wave55/plan.json`. Six spots where the frozen
engine named L4 / L6 / the ring-fenced test became hooks, and the data module defines them:
`check_look`, `after_disjoint`, `apply_looks`, `after_order`, `check_reverted_row`, `on_revert`, `report_union_tail`,
`report_before_exclusions`, and `RING`. Reader commands are rendered from a `tools` table: the default table names
only shared tools, and wave 55's `plan.json` overrides it with its per-wave paths. The engine never writes; the CLI
writes `--out` only after every check passed. The split recipe is `split-wave55.py.txt` beside this note. Since the
skeptic round the CLI also owns every SHAPE check (decision files, `plan.json` values, the tools table, inputs vs
outputs, `python -O`): a wrong shape is exit 2 before the engine runs, and the engine's asserts judge content only.

## FILES

sha256 (refreshed at the end of round 3, 2026-12-18; only the CLI and the test changed in round 3):

```
afbd3aca31f12bf3cb3b6e98859fc1591c76256818e95036f1b45e1fea696a4c  tools/titan/plan/plan_engine.py   (649 lines)
0b9ef23972ddd65a2dd699380f658312abbb8907a6a80549b34de4fb403aeef7  tools/titan/plan/plan-build.py    (457 lines, mode 755)
5279cbbf478e1326119eb18cd91758f1d664bd58a1057b412f28544d41b95b29  tools/titan/plan.test.mjs         (909 lines)
09c2e2ca9a7a69a209f1ddfe0d22215a8aa5b2ea67d00b2306bf3b1921457e16  tools/titan/fixtures/plan/README.md
745b0bbcc73c21713cea365ec6df35ac30b1e12aa99ea0bdfa6e9bab44468048  tools/titan/fixtures/plan/goldens.json
3ef566333e78d63d9f0fcdc6aa21960f07f40b8d11866ab71fdbff05c8204128  tools/titan/fixtures/plan/synthetic/decisions.txt
66d7e1e13869d76f795b33b5755c440db7f4971859bb15a87b2c84768441857a  tools/titan/fixtures/plan/synthetic/expectations.txt
925a1af1918d94924979ba1942b29128423d62d65dbb207341114d0f5f47e623  tools/titan/fixtures/plan/synthetic/lanes.txt
ba4fc77741bcf278a08d03f10fdaac04a1ff9f1106c507976c1cd3d53d73387b  tools/titan/fixtures/plan/synthetic/plan.json
37517e5f3dc66819f61f5a7bb8ace1921282415f10551d2defa5c3eb0985b570  tools/titan/fixtures/plan/synthetic/probe-decisions/contingency.json
ca3d163bab055381827226140568f3bef7eaac187cebd76878e0b63e9e442356  tools/titan/fixtures/plan/synthetic/probe-decisions/holds.json
37517e5f3dc66819f61f5a7bb8ace1921282415f10551d2defa5c3eb0985b570  tools/titan/fixtures/plan/synthetic/probe-decisions/looks.json
ca3d163bab055381827226140568f3bef7eaac187cebd76878e0b63e9e442356  tools/titan/fixtures/plan/synthetic/probe-decisions/restate.json
37517e5f3dc66819f61f5a7bb8ace1921282415f10551d2defa5c3eb0985b570  tools/titan/fixtures/plan/synthetic/probe-decisions/reverted.json
2fbcce93564a64a4bdfc92d51b2d4c74f958702dc91fd8613e247260a68378d1  tools/titan/fixtures/plan/synthetic/run.json
62e8ca76bee4eb970932e3e0f9cf2a6b29670c7b22381fc9e5f22efa46795d28  tools/titan/fixtures/plan/wave55.code-paths.txt
1d2ae962b77820049c12c77a5947289f8d0c8d13016a249dc939fa21827b58fb  tools/titan/fixtures/plan/wave55.run-ir/wpt__css-display__display-contents-dynamic-pseudo-insertion-001.json
7a3d741c52b842feefc1f9aba4e4fd6f1807fda21c11a15a0e474106617496f8  tools/titan/fixtures/plan/wave55.run-listing.txt
de3aa97ec5bae520f957192ddc156fe36ca710fe8280a2b9a6d021eec57c7fb4  tools/titan/fixtures/plan/wave55/decisions.txt
4569d23f109f84665f23214436bde6874591a080b07d474863229948f22af3bc  tools/titan/fixtures/plan/wave55/expectations.txt
6225fd15bdb01791df38f955acd9a9041a87ecfb25354a7cd8b74407c6840a15  tools/titan/fixtures/plan/wave55/lanes.txt
7d86de76ce8bfb35791fc5ff5cfbeabc47210661f8c76941454d9709f3b8fab5  tools/titan/fixtures/plan/wave55/plan.json
```

Kept beside this note:
- `goldens.txt`: every golden command, run by hand, with its cmp / diff output.
- `split-wave55.py.txt`: the split recipe.
- `mutate.py.txt`: the mutation harness.
- `mutants.json.txt`: every mutant of the first round and the tests it failed.
- `mutants-skeptic.json.txt`: the skeptic-round run (209 mutants on the final files; harness = `mutate.py.txt`).
- `skeptic.md`: the reviewer's findings (S1–S10); dispositions in SKEPTIC ROUND below.
- `verify.md`: the verification of the skeptic round (N1–N6); dispositions in ROUND 3 below.
- `mutate-round3.py.txt`: the round-3 mutation runner (one fresh mirror per mutant under `mktemp -d`).

The ignored-files check `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'` printed
nothing (exit 1; re-run after the skeptic round). There are no symlinks and no `__pycache__` under the owned paths. `git status --short` on
`results/wave55-plan`, `results/wave55-hyphen-ios-linebox` and `results/wave55-android-paint-order` printed
nothing: the frozen copy ran only from scratch mirrors. Nothing was written to CAMP.

Forward-use grep:
- `grep -nE 'wave[0-9]{2}'` on the engine and the CLI hits comment lines only. Both headers are `#` comments; test 7
  checks this.
- The test file spells no `runs/wave…` path. The run of record's id is read from `goldens.json` / `plan.json`.
- `goldens.json` names neither `wave56-open` nor `wave35-webmap`.

## CLI

```
python3 -B tools/titan/plan/plan-build.py (--exp <expectations.json> | --wave <NN>) --out <dir>
    [--data <plan.json>] [--runs-root <dir>] [--code-paths <file>]
    [--reverted F] [--restate F] [--contingency F] [--looks F] [--holds F]
```

The plan and its inputs:
- `--exp` / `--wave` (exactly one, through `gate_common.plan_path`) names the plan. Its directory holds
  `probe-decisions/*.json`, the cells snapshot `cells-<runOfRecord>.json` and the census files.
- The plan file itself may be absent (a first generation), but its directory must exist. When the file exists, it is
  the reference for the append-only check.
- `--out` is required. It is checked writable before any work starts. Both files are staged and renamed only after
  every check passed. `--out` = the plan dir is the in-place regeneration.
- `--data` defaults to `<plan dir>/plan.json`.
- `--code-paths` defaults to `tools/titan/code-paths.txt`. It is the pathspec `beforeEveryDeviceRun` embeds.
- The five decision flags override one decision file each (dry runs) and are recorded in `generatedWith.argv`. No
  other flag is recorded: location flags never change the content, and the data and code-paths files are recorded by
  sha256 in `generatedWith.inputs`.
- `-h` / `--help` prints the usage and exits 0.

Strict parsing:
- A flag given twice, an unknown flag, a positional, an empty value, or a value that starts with `--`: exit 2.

Exit codes:
- 0: both files written, then the report is printed on stdout (one write + flush).
- 1: `PLAN REFUSED — a plan check failed: <first line> (exit 1; nothing written)`.
- 2: `usage…` followed by `  REFUSED — <why>`, or for anything else that stops the tool, the one line
  `REFUSED — could not finish: <Class>: <first line> (exit 2; TITAN_DEBUG=1 prints the stack)`. There is ONE
  top-level catch-all, on `BaseException`: an error nobody planned for, a `SystemExit` (any code) or
  `KeyboardInterrupt` raised inside a data module, a reader that closed stdout (`BrokenPipeError`; stdout is then
  pointed at /dev/null so the interpreter adds nothing at shutdown). A run under `python -O` / `PYTHONOPTIMIZE` is
  refused (exit 2) before anything else: every plan check is an assert.
- Closed standard streams (round 3): stdout closed (`>&-`, `sys.stdout` is None) is refused (exit 2, usage + `REFUSED —
  stdout is closed: …`) after the argument checks and BEFORE the engine runs, so nothing is written; `--help` with stdout
  closed is the same refusal; a refusal keeps its own line. stderr closed: the verdict line is lost, never written to
  stdout, and the exit code holds. A stream whose flush fails after the verdict has its fd pointed at /dev/null (never
  exit 120). The verdict is printed by `complain()`, which never raises; `cli()` is the one catch-all.

Shape checks (exit 2, before the engine runs):
- Decision files: `reverted` / `contingency` / `looks` are JSON lists of objects carrying non-empty string keys
  (`lane unit run rule` / `lane unit run why` / `lane cell run open probe picture why`; more keys allowed).
  `restate` is an object cell → object whose keys are among `to floor floorNA confidence gating kind direction
  directionWhy why`, typed (`gating` bool, `floor` number or null, the rest strings; `direction` one of `up-or-stay
  undirected down-preregistered`). `holds` is an object of objects. Unreadable or not JSON: refused.
- An input (`--data`, `--code-paths`, a data module, a decision file) that is the same file as `<out>/expectations.json`
  or `<out>/watchlist.txt` (same name, another letter case, a hard link or a symlink: `os.path.samefile`) is refused.
  The installed plan is not an input of this check: `--out` = the plan dir is the in-place regeneration.
- The run never deletes, renames or truncates a file it did not create (round 3): a staging name
  (`<out>/.expectations.json.plan-build-tmp`, `<out>/.watchlist.txt.plan-build-tmp`) that exists when the run starts is
  refused (exit 2); the staging files are created exclusively (`open(…, 'x')`), and on a failed write only the
  staging files this run created are removed.
- Content checks the engine adds (exit 1): every RESTATE cell names a prediction row; one `reverted.json` row per
  unit; a plan whose default `geometry` command is the shared `tools/titan/geometry/gate.py` (no `--residual-specs`)
  and that has gating / tally keys must declare `expectations['geometryGate']['residualSpecs']`. Exit 2 from the
  engine: lane ids that do not split as `<short>-<name>`.

`plan.json` keys:
- Required: `runOfRecord` and `base` (run IDS, `[A-Za-z0-9._-]` starting with a letter or digit — never `--x` or
  `..`: they are echoed into records, the snapshot file name and shell commands; `--runs-root` says where runs live),
  `sharedRoot` (absolute, `[A-Za-z0-9._/-]` only), `interpreter`, `planDir` and `gateDir` (relative paths whose every
  `/`-segment is such an id: no leading / trailing `/`, no `//`, no `.` / `..` segment; `planDir`'s last segment must equal the
  directory `--exp` / `--wave` names, so a `plan.json` copied from another wave is refused), `laneTreePrefix`
  (`[A-Za-z0-9._-]` only), and `modules` with exactly `lanes`, `expectations` and `decisions`, as paths relative to
  plan.json.
- Optional:
  - `about`
  - `passThreshold` (0.95; a number in (0, 1], NaN refused)
  - `sectionOrder` (default: `DEFAULT_SECTIONS` of `tools/titan/gate-driver.sh`, read, never run)
  - `tools`, which overrides entries of the default table. Its keys are `hashRead hashReadNote abDiff score floors
    controls geometry adjudicate watchlistCheck cellsDump`. Placeholders are filled once and never re-scanned, and each
    tool has ITS OWN set (`TOOL_PLACEHOLDERS`, round 3): every tool `{planDir} {gateDir} {py} {base} {plan}` (where
    `{plan}` = `--exp <planDir>/expectations.json`); plus `{label}` for `hashRead`; `{run} {d} {sections} {stage1}`
    for `abDiff score floors controls geometry`; `{run}` for `watchlistCheck cellsDump`. A placeholder outside its
    tool's set is exit 2 at load; a placeholder the actual `TOOL()` call does not fill (a data module calling
    `TOOL('cellsDump')` without `run=`) is exit 2 at render — no placeholder ever reaches the plan as literal text.
    ONE scanner (`scan()` in the CLI, handed to the engine as `cfg['render']`) both validates and renders: a `{`
    opens a placeholder only when it does not follow a `$` and identifier characters and a `}` follow it, so a bash
    group `{ …; }`, `${var}` and `${n:-0}` stay literal and a placeholder after them is still filled. A `{` followed by
    identifier characters and then a blank or the end (`{plan `, `{plan`, an awk body `{print $1}`, a malformed
    `${x `) is refused as an unclosed placeholder: write an awk body with a blank after its brace (`{ print $1 }`).
- An unknown key, a wrong type, an unknown tool, an unknown placeholder or an unclosed one: exit 2.

The data modules run in this order: `lanes` (must define `lanes`), `expectations` (must define `expectations`), then
`decisions`. Helpers the engine provides: `pred note probe caps cells_of cell T stem test_of section_of resolve
scored TOOL HASH_READ PROBE_READOUT BEFORE_EVERY_DEVICE_RUN drops`. It also provides the names `RUN BASE PY PLAN_DIR
GATE_DIR PASS HOLDS LOOKS CELLS TESTS CAPS union owner wire_owner complement STAGE1 PROBE NOT_PROBED stage1_cover
N_GATING_FLIPS`. Optional names a data module may define: `TALLY`, `WATCH_HEADER`, `WATCH_RING_TITLE`, `WATCH_EXTRA`,
plus the hooks listed above.

Golden invocation (wave 55):

```
python3 -B tools/titan/plan/plan-build.py --exp tools/titan/results/wave55-plan/expectations.json \
  --data tools/titan/fixtures/plan/wave55/plan.json --code-paths tools/titan/fixtures/plan/wave55.code-paths.txt \
  --runs-root <dir holding wave54-final> --out <dir>
```

## GOLDENS

| # | command | record | result | CI? | local inputs / last green |
|---|---|---|---|---|---|
| 1 | golden invocation, `--runs-root` = the campaign tree's `tools/titan/runs` | `results/wave55-plan/watchlist.txt` | IDENTICAL (cmp, 44148 bytes) | no (local; test 10) | run `wave54-final` (`TITAN_RUNS_ROOT=$CAMP/tools/titan/runs`), green 2026-12-18 |
| 2 | same | `results/wave55-plan/expectations.json` | PROJECTION(generatedWith): drops `generatedWith.script` (the record holds `tools/titan/results/wave55-plan/plan-build.py`; the shared run holds `tools/titan/plan/plan-build.py`) and the 5 `generatedWith.inputs` rows of the new data files (`tools/titan/fixtures/plan/wave55.code-paths.txt`, `…/wave55/{decisions,expectations,lanes}.txt`, `…/wave55/plan.json`). All 20 recorded input rows are present with equal sha256. The record and the new file both round-trip `json.dumps(indent=1, ensure_ascii=False)` byte for byte (asserted), so equality of the re-serialised projections is a byte comparison of everything kept | no (local; test 10) | same |
| 3 | frozen copy (scratch mirror, `--out`) vs shared tool, same run | stdout + watchlist + the frozen copy's own outputs | DIFFERENTIAL(50772ae0, wave54-final): the frozen copy reproduces both records (cmp). Its watchlist equals the shared one (cmp). The 42-line stdouts differ only in line 1's input count, `20 input files` vs `25 input files`, which is the same 5 data files (asserted as a projection) | no (local; test 10) | same |
| 4 | golden invocation, `--runs-root` = `fixtures/plan/wave55.run-listing.txt` rebuilt as empty files + the vendored IR document | `results/wave55-plan/watchlist.txt` | IDENTICAL (cmp) | YES (test 8) | — |
| 5 | same | `results/wave55-plan/expectations.json` | PROJECTION(generatedWith), as row 2 | YES (test 8) | — |
| 6 | frozen copy (scratch mirror built from the tracked `wave55-plan`, `wave55-hyphen-ios-linebox` and `wave55-android-paint-order` dirs; `tools/titan/runs` → the rebuilt run) vs shared tool | stdout + watchlist | DIFFERENTIAL(50772ae0, vendored listing): the frozen copy reproduces both records on the rebuilt run, so the listing is faithful. Shared vs frozen: watchlist cmp IDENTICAL; stdout equal except the line-1 input count (+5) | YES (test 9) | — |
| 6b | ONE scratch mirror holding the frozen copy and the shared tool (installed plan removed), same `--reverted` / `--contingency` overrides: the skeptic's S7 set (contingency L1 NB-ios-b + L5 U1-ios-LRM; reverted L4 U2-ios, L6 U2, L1 NB-ios-b, L5 U2o-ios) | stdout + watchlist + expectations | DIFFERENTIAL(50772ae0, vendored listing + that decision set): both exit 0, watchlist cmp IDENTICAL, expectations.json equal outside generatedWith (argv equal), stdout equal but line 1 (+5 inputs); the test also asserts the set reached a narrowed arm, a withdrawn arm, a may-move withdrawal, a demotion and both contingencies. Also re-run by hand on the local run: identical | YES (test 9) | — |
| 7 | synthetic wave-97 plan via `--exp` (forward use) | — | end to end: `cells.mjs dump` → plan-build → `watchlist-check.mjs` (unmatched 0) → the rendered node reader commands run as written in a mirror tree (`ab-diff`, `score-gate --watch`, `probe-readout --exp` fires the plan's gating row, `control-check --exp`, `cells.mjs dump`, `watchlist-check`) → deterministic in-place regeneration; `--wave 97` + the default `plan.json` + gate-driver.sh order in a mirror. Where forward use stops: the `geometry` and `adjudicate` commands are not executed (they need the wave's probe scripts, its residual-specs module and numpy, and a closing-gate score); plan-build now refuses a plan the shared geometry gate would refuse for a missing residual declaration | YES (test 3) | — |

All commands and their outputs are in `goldens.txt`, generated 2026-12-18 with Python 3.12.12 and re-run after the
skeptic round (same results; section "skeptic round re-run"). Tests 8–10 also pass
under `/usr/bin/python3` 3.9.6.

## TESTS

`tools/titan/plan.test.mjs` has 10 static top-level tests:

1. Symlink launch with no arguments → exit 2 + the usage line. A plan builds through the link (`<python> -B <link>`;
   no exec-bit / PATH launch since the skeptic round, CONTRACT §2). `--help` → exit 0.
2. Refusals (exit 2, usage + one REFUSED line, nothing written). There are 36 CLI cases:
   - flags: twice / unknown / empty / `--`-shaped / missing / positional;
   - the plan: no plan, both, a bad `--wave`, the plan dir missing;
   - `--out`: missing / a file / a directory target / not writable;
   - `plan.json`: missing / not JSON / not an object / an unknown key / a missing key / a wrong type / an empty
     string / a bool threshold / an unsafe or relative `sharedRoot` / an unsafe prefix / `modules` incomplete or a
     file missing / an empty `sectionOrder` / an unknown tool / a non-string tool / an unknown placeholder;
   - the run is missing;
   - code paths: empty / holding a quote / missing;
   - a decision file is missing;
   - (skeptic round, 28 more: 64 cases in all) a NaN / negative / >1 threshold; run of record or base given as a path; `planDir`
     unsafe / absolute / of another wave; `gateDir` unsafe; an unclosed placeholder; `reverted.json` a map / a list
     of strings / of lists / a row missing keys / `run` a number; contingency and looks rows missing keys; `restate`
     a list / an unknown key / `gating` not a bool / `floor` a bool / an unknown `direction`; `holds` not an object of
     objects; a decision file not JSON; an input at an output name (code paths, a decision file, the data) and an
     input hard-linked to one — the inputs keep their bytes.

   Then:
   - `-O` and `PYTHONOPTIMIZE=1` → exit 2 with the assert line, nothing written;
   - a lane id without a dash → exit 2 naming the rule;
   - `SystemExit("…")`, `SystemExit(0)`, `KeyboardInterrupt()` raised in a data module → exit 2, one exact line;
   - stdout a pipe whose reader is gone → exit 2, one exact line, no interpreter noise;
   - a staged temporary name taken by a directory → exit 2, no new file and no staged temporary left;
   - the engine's refusals: the snapshot is missing; no `lanes` / `expectations` dict;
   - the catch-all: a NameError in the data gives one exact line, and `TITAN_DEBUG=1` adds the stack; bad JSON in a
     decision file gives exit 2;
   - a plain `import plan_engine` raises ImportError;
   - a mirror whose `gate-driver.sh` has no `DEFAULT_SECTIONS` refuses.
3. Forward use: the synthetic wave-97 plan, end to end, through `--exp`. Checked:
   - generatedWith, carriers, complement, ring-fence, exclusions, the arm, planDecisions and the report line;
   - `beforeEveryDeviceRun` from the default `code-paths.txt`, `sharedRoot` and `laneTreePrefix`;
   - no `wave5x` literal anywhere in the output;
   - every rendered reader command names an existing `tools/titan/` tool outside `results/`, with `--exp` exactly
     where the tool reads a plan;
   - `watchlist-check.mjs` reports unmatched 0;
   - the in-place regeneration is byte-identical;
   - the report prints under a C locale with UTF-8 mode off;
   - no `.pyc` when run without `-B`;
   - a stray `.DS_Store` in the run's `sections/` → the same plan, exit 0;
   - a template with a bash group before a placeholder (and a `${n:-0}`) renders the placeholder and keeps the rest;
   - the rendered reader commands run as written in a mirror tree, each exits as expected (0, probe-readout 1 = its
     rule fired on the plan's gating row) and wrote what it reads from the plan;
   - `--wave 97` with the default `plan.json`, the order from the mirror's gate-driver.sh (reversed) recorded as an
     input and followed by the probe order.
4. Plan checks: 75 broken variants of the synthetic plan, each exit 1 with one line and nothing written (the three
   row-key cases moved to test 2 as exit 2; added: a reverted / looks row at another run (append-only), one reverted
   row per unit, a RESTATE naming no prediction row, gating keys and tally keys without a residual declaration, a
   platform-less watch line that is no test path):
   - disjointness (captures, wire);
   - unit coverage (captures, wire); a wire IR missing;
   - `from` vs the snapshot;
   - unscored prediction / must-not-move; a missing capture;
   - section-order drift (`plan.json`, and the gate-driver.sh default); an unprobed carrier; stage-1 cover;
   - a prediction off its own carrier; an unpredicted carrier; an unknown unit; a unit that does not carry its row;
     an unknown `revertOrder` entry;
   - the C14 interpreter (in `probe()` and after a hook); the gating floor; HIGH→P must gate; f→f floorNA;
     `requires` ⊆ units; undirected needs its why; a gating row has a direction; down-preregistered needs
     predictedDelta;
   - probe key cells; a key needs a capture; a component PNG is not a capture;
   - the ring is not a carrier;
   - gating key ownership and its unit; report / gating / contains / dropped / requires key rules;
   - tally key / platform / P→P; unique arm names; the stayDegenerate pairing;
   - a watch line matches one test / is a scored cell;
   - contingency / reverted / looks row checks; looks without a hook; the looks picture hook;
   - the partition; a must-not-move carrier after a hook;
   - four append-only cases;
   - RESTATE re-gating (why, floor) and the final gating-floor check;
   - `bash -n`; the prose check;
   - `stem` / `resolve` checks;
   - a multi-line message printing its first line only.
5. Probe decisions: a revert withdraws rows, keys, arms and carriers; a contingency lands and is prepended to
   `revertOrder`; `--holds` is reported; override flags go into `generatedWith.argv`; a partial revert demotes; a
   RESTATE re-gates and its `why` lands in `restated` only; a gating P→P row is not counted as an f→P flip.
6. The default tools table: shared tools only, each one exists, `{plan}` (= `--exp`) exactly where the tool reads a
   plan, known placeholders only.
7. No wave literal on a code line of the engine or the CLI (no Python needed).
8. The wave-55 golden on the vendored listing: rows 4–5 (CI).
9. The differential against the frozen copy on the vendored listing: rows 6 and 6b (CI).
10. The wave-55 golden and differential on the local run of record: rows 1–3 (local run; skips without
    `wave54-final`).

`# tests` lines (node v22.21.0; re-run after the skeptic round, same counts):
- Local inputs set, `TITAN_PYTHON=/opt/homebrew/bin/python3.12`: `# tests 10 / pass 10 / fail 0 / skipped 0`.
- Local inputs set, `TITAN_PYTHON=/usr/bin/python3` (3.9.6, no PIL / numpy): `# tests 10 / pass 10 / fail 0 / skipped 0`.
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/plan.test.mjs`:
  `# tests 10 / pass 1 / fail 0 / skipped 9`.
- Without local inputs but with a real python (what CI's python3 3.12 gets): `# tests 10 / pass 9 / fail 0 / skipped 1`
  (test 10, the local run).

Python: the suite is stdlib-only (`pythonOrSkip(t, {modules: []})`); PIL and numpy are not used. Nine tests run
Python (all but test 7). Interpreters used: `/opt/homebrew/bin/python3.12` (3.12.12) and `/usr/bin/python3` (3.9.6).

## MUTATIONS

How it was done:
- All mutants ran in 4 scratch mirrors under `mktemp -d` (copies of `tools/titan`, with only the `wave55-*` results
  dirs). The whole `plan.test.mjs` ran per mutant, with local inputs set and `TITAN_PYTHON=/opt/homebrew/bin/python3.12`.
- The harness is `mutate.py.txt`; the per-mutant record is `mutants.json.txt`.
- The baseline (an unmutated mirror) had 0 failures.
- No file in W was mutated in place. The owned files' sha256 before and after are equal (`shasum -c`: engine
  7da2610e…, CLI 70de28ca…, test 3a8425a5… all OK).

Mutants:
- 70 asserts in the engine: each neutered with `assert True or …`.
- 29 `raise UsageError` (26 in the CLI, 3 in the engine): each turned into a bare expression.
- 46 hand mutants: exit codes, the catch-all, first-line, the debug stack, argv recording, the default tool paths /
  `{plan}`, usage text, help, bytecode, reconfigure, realpath, flag checks, plan-dir acceptance, scriptShown, the
  threshold default, staged write, the default order, the placeholder scan, the print shadow, input tracking,
  HASH_READ text, the readout dir, single-pass TOOL, shell quoting, the lane-tree prefix, append-only, contingency
  order, arms withdrawn, withdraw gating, restate, ring / exclusion lists, component PNGs, holds report, the union
  tail, before-exclusions, WATCH_EXTRA, the ring block, ensure_ascii, `bash -n`, the check_look call, the import
  guard, and a wave literal.

Result: 145 mutants, 142 killed. One line per test, with the number of mutants it kills and examples:
- test 1: 5 (C-usage-text, C-help, C-realpath, C-plan-dir-accept, C-staged-write) — FAILED as expected
- test 2: 39 (every CLI `raise UsageError`, the 3 engine refusals, C-other-exit, C-debug-stack, C-out-twice, C-value-check, C-flag-unknown, C-placeholder-scan, E-import-guard, …) — FAILED
- test 3: 14 (C-default-tool, C-default-plan, C-bytecode, C-reconfigure, C-script-shown, E-shell-word, E-prefix, E-ring-mnm, E-mnm-exclude, E-watch-extra, …) — FAILED
- test 4: 77 (67 engine asserts, C-assert-exit, C-first-line, E-component-png, E-bash-n, E-check-look, E-append-only, …) — FAILED
- test 5: 10 (C-argv-record, C-threshold, E-contingency-order, E-arms-withdrawn, E-withdraw-gating, E-restate, E-holds-report, …) — FAILED
- test 6: 2 (C-default-tool, C-default-plan) — FAILED
- test 7: 1 (E-wave-literal: `_UNUSED = 'wave55-plan'` added on a code line) — FAILED
- test 8: 15 (C-script-shown, E-track-data, E-track-codepaths, E-hashread, E-readout-d, E-tool-single-pass, E-json-ascii, E-union-tail, …) — FAILED
- test 9: 12 (E-track-data, E-arms-withdrawn, E-withdraw-gating, E-print-shadow, …) — FAILED
- test 10: 19 (as test 8 plus E-ring-block, E-before-excl-call, …) — FAILED

Three survivors. Each is an assert that no input can reach (unobservable by construction); all three are kept
verbatim from the frozen copy:
- `plan_engine.py:149`: `assert row['direction'] in (…)`. `pred()` first indexes the directionWhy dict with the
  direction, so an unknown direction raises KeyError (exit 2) before this assert.
- `plan_engine.py:337`: `assert carrier_of(line) is None` over `complement`. The complement is built from cells whose
  `carrier_of` is None.
- `plan_engine.py:580`: `assert any(scored(test, p) …)` for a watch line without a platform. `TESTS` is derived from
  `CELLS`, so any test a line matches has a scored cell.

### Skeptic round (2026-12-18)

Same method (`mutate.py.txt`, 6 scratch mirrors with the workspace `node_modules` linked, whole file per mutant, local
inputs set, Python 3.12). Run on the FINAL files: 209 mutants, 207 killed, baseline 0 failures, the three owned files'
sha256 equal before and after (`shasum -c`). Record: `mutants-skeptic.json.txt`.
- The 70 auto assert mutants and the UsageError mutants were regenerated on the new line numbers; the first round's
  hand mutants were re-applied where their line still exists (`E-tool-single-pass` is gone: TOOL now renders through
  the CLI scanner, pinned by `R-tool-render` / `R-render`).
- The skeptic's 19 S7 survivors, each now killed: the 8 output-changing ones (`S7-contingency-every-unit`,
  `-demote-units`, `-regate-units`, `-drops-no-child`, `-arm-keeps-unit`, `-carriers-ignore-kept`,
  `-key-units-no-requires`, `-maymove-not-emitted`, plus `-maymove-old-shape`) by test 9 (row 6b);
  `-append-reverted-run`, `-append-looks-run`, `-matches-exact` by test 4; `-default-data-name`, `-wave-root`,
  `-order-file-untracked`, `-probe-order-sorted` by test 3; `-restate-no-filter`, `-gating-flips-all` by test 5;
  `-tmp-cleanup` by test 2.
- This round's code, 38 mutants (`R-*`), each killed: `-optimize-guard`, `-catch-base`, `-devnull`,
  `-flush-in-main`, `-threshold-range`, `-threshold-upper`, `-run-id-chars`, `-dir-absolute`, `-dir-chars`,
  `-dir-keys`, `-plandir-basename`, `-decision-call`, `-rows-list`, `-row-object`, `-row-types`, `-map-of-objects`,
  `-restate-bool`, `-restate-unknown`, `-restate-direction`, `-restate-loop`, `-unclosed-call`, `-unclosed-blank`,
  `-io-call`, `-io-samefile` (realpath instead: the hard-link case), `-io-data`, `-lane-ids` by test 2;
  `-scan-restart`, `-sections-isdir`, `-tool-render`, `-render`, `-scan-ident` by test 3 (and 8–10);
  `-residual-cond`, `-residual-tally` by test 4; the new engine asserts (one row per unit, RESTATE placed, residual
  declaration) by test 4 through the auto mutants. `R-report-write` (`print(*REPORT, sep='\n')`) is EQUIVALENT (same
  bytes, main's flush still raises) and was dropped.
- Kills per test: 1: 5 · 2: 81 · 3: 27 · 4: 83 · 5: 12 · 6: 2 · 7: 1 · 8: 18 · 9: 33 · 10: 22 — each FAILED as expected.
- Two survivors, both asserts no input can reach (kept verbatim from the frozen copy): `plan_engine.py:150`
  (`row['direction'] in (…)`, preceded by the directionWhy KeyError) and `plan_engine.py:333` (`carrier_of(line) is
  None` over the complement, which is built from such cells). The first round's third "unreachable" survivor (the
  platform-less watch line) WAS reachable — a line such as `a3.html` reaches it — and is now killed by test 4. The
  three row-key asserts the CLI shape check made unreachable were removed from the engine (comment left in place).

## DEVIATIONS FROM CONTRACT

- **File size.** `plan_engine.py` is 649 lines and `plan-build.py` 457 (round 3), over the "target ≤300 lines per file". The
  engine is the frozen engine's generic lines (frozen 61–236, 1111–1386, 1648–1733, 1812–1930) kept in one
  straight-line namespace, which is what the verbatim split needs; the CLI grew by the skeptic round's shape checks.
  Splitting either needs another owned path; see the orchestrator request. `plan.test.mjs` is 909 lines (round 3), most of it
  the tables of 64 refusal cases and 75 plan-check cases.
- **Run ids in `plan.json` are ids, not paths** (CONTRACT §2 lets a run be "an id OR a path"). `runOfRecord` and
  `base` are echoed into records, into the snapshot's file name and into shell commands, so a path cannot work there
  (skeptic S10); the run's location is `--runs-root`. The CLI refuses a path with that reason.
- **Interface change vs the frozen copy (no record uses it; the golden argv is `[]`):**
  - `--go-small` is gone. `--holds FILE` overrides `holds.json` instead (a file with `goSmall.held: true` is
    equivalent), so the engine names no wave-55 hold.
  - `--out` is required: the frozen copy wrote beside itself by default.
  - `generatedWith.argv` records only the five decision-override flags. The frozen copy recorded every argument but
    `--out`. New location flags (`--data`, `--runs-root`, `--code-paths`, `--exp`) never change the content, and the
    files they name are recorded by sha256 in `generatedWith.inputs`.
- **Optional `readers` map not implemented.** §3 says "may emit … when the per-wave data asks". No data asks: it is
  absent for wave 55 and nothing reads it. Listed under FOLLOW-UPS.
- **Round 3 differences vs the frozen copy (inputs no record or differential uses; tests 8–10 unchanged and green):**
  - stdout closed (`>&-`): the frozen copy writes its files and dies on `print` (exit 1, traceback); the shared tool
    refuses before the engine (exit 2, nothing written). Input: any run with `>&-`.
  - a file at `<out>/.watchlist.txt.plan-build-tmp`: the frozen copy has no staging names (it writes the outputs
    directly); the shared tool refuses (exit 2) and leaves the file. Input: verify.md N5.
  - a `tools` placeholder outside its tool's set, or one a call does not fill: the frozen copy has no tools table
    (literal commands). Input: verify.md N4.
  - `base` / `runOfRecord` starting with `-` or `.`, a `planDir` / `gateDir` with an empty, `.` or `..` segment: the
    frozen copy hard-codes these values. Input: verify.md N6.
- **Every check now runs before anything is written.** The frozen copy wrote expectations.json before the watchlist
  checks. The output is byte-identical; only the order of writes differs.

## ORCHESTRATOR REQUESTS

1. `tools/titan/code-paths.txt`: add
   `:(exclude)tools/titan/plan/plan_engine.py` and `:(exclude)tools/titan/plan/plan-build.py`.
   - Why: the frozen generator sat under `tools/titan/results/` and was excluded. Without these lines, editing the
     shared generator during a wave makes `beforeEveryDeviceRun` refuse device runs, though no device build reads it.
   - The plan-prose lane may have asked for the same folder. If so, one `:(exclude)tools/titan/plan` line covers
     both.
2. `tools/titan/README.md` row: "`plan/plan-build.py` (+ `plan/plan_engine.py`) — writes a wave's
   `expectations.json` + `watchlist.txt` from `--exp`/`--wave` and the per-wave data `plan.json` + three data modules;
   refuses (exit 1) a plan that fails a check; tests `plan.test.mjs`; wave-55 data in `fixtures/plan/wave55/`."
3. Fixtures README row (`tools/titan/fixtures/README.md`, if one is kept): "`plan/` — wave-55 plan data (verbatim split
   of `wave55-plan/plan-build.py`, blob 50772ae0), the `wave54-final` capture listing + one IR document (CI golden),
   a synthetic wave-97 plan; see `fixtures/plan/README.md`."
4. Test-count restamp: `plan.test.mjs` adds 10 tests (`# tests 10` in both modes).
5. Optional: allow a second engine path (for example `tools/titan/plan/plan_report.py`, the watchlist + report half,
   frozen 1824–1930) and a CLI helper path (for example `tools/titan/plan/plan_shapes.py`: `check_decision`,
   `scan` / `render` / `unclosed`, `load_data`) if the ≤300-line target should be met. Both splits are mechanical.
6. `tools/titan/score-gate.mjs` (orchestrator-owned) launched through a symlink does NOTHING and exits 0: its main
   guard is the bare `path.resolve(process.argv[1]) === fileURLToPath(import.meta.url)` test CONTRACT §2 forbids.
   Command and output (2026-12-18): `T=$(mktemp -d); ln -s $PWD/tools/titan/score-gate.mjs $T/sg.mjs; node $T/sg.mjs;
   echo rc=$?` → no output, `rc=0` (the direct `node tools/titan/score-gate.mjs` prints its usage, rc=2). Request:
   use `isMain(import.meta.url)` from gate-common.mjs. plan.test.mjs works around it by COPYING the tools into its
   mirror tree. Also: score-gate ignores `TITAN_RUNS_ROOT` by design, so the mirror carries its own `tools/titan/runs`.
7. Test-count stamp unchanged: `plan.test.mjs` still has 10 tests in both modes.
8. No stage-1 tool fell short otherwise. `cells.mjs dump`, `watchlist-check.mjs`, `ab-diff.mjs`, `probe-readout.mjs`
   and `control-check.mjs` were called as their notes describe and accepted the commands the plan renders.

## FOLLOW-UPS

- The optional `readers` map (tool path → sha256) is not emitted. Add it when a wave's data asks; it would be a
  `plan.json` key such as `readers: [<tool names>]`.
- The wave-55 `tools` table keeps the frozen per-wave reader paths (`results/wave52-gate/ab-diff.mjs`,
  `results/wave55-plan/probe-readout.mjs`, …), because the record holds them byte for byte. A new wave uses the
  default table, which names the shared tools.
- Verbatim frozen quirks kept for byte identity:
  - an unknown `direction` in `pred()` is a KeyError (exit 2 through the catch-all), not a named check;
  - `HASH_READ` hard-codes `tools/titan/runs/<run>/gate-driver/driver.log` as a path relative to the tree root.
- Forward use stops before the `geometry` and `adjudicate` commands: executing them needs the wave's probe scripts,
  its residual-specs module (the synthetic plan names `tools/titan/results/wave97-plan/residual_specs.py`, which
  `gate.py` then asks for) and numpy, and a closing-gate score. plan-build refuses the missing declaration itself.
- `matches()` is substring-based (as `score-gate --watch`); a watch line that is a substring of two test paths is
  refused, which the synthetic run (no nested test paths) cannot show. Pinned only by the platform-less case.
- (round 3) A data module that renders `adjudicate` (or another tool) through `TOOL()` with extra values cannot use
  them in a template: the per-tool placeholder sets are static. No wave needs it; widen `TOOL_PLACEHOLDERS` if one does.
- (round 3) `render()`'s fallback for an unfilled placeholder is unreachable (the missing check raises first): mutant
  `N4-render-literal-b` is equivalent by construction.
- The wave-55 data modules keep two literal names, `P54` / `P53` (`results/wave54-plan`, `results/wave53-plan`), that
  the frozen setup held. They are data, not engine.

## SKEPTIC ROUND

Findings in `skeptic.md` (2026-12-18). Each was reproduced first with the skeptic's commands, then fixed in the owned
files; every repro was re-run after the fix with the outcome below. Goldens re-run: rows 1–6 unchanged (IDENTICAL /
PROJECTION / DIFFERENTIAL as before), row 6b added. The frozen wave-55 records are untouched (`git status --short --
'tools/titan/results/wave5*'` empty).

- S1 fixed — `if not __debug__: raise UsageError(…)` first in `main` (after `--help`): `PYTHONOPTIMIZE=1` and
  `/usr/bin/python3 -O` now exit 2 with one REFUSED line and write nothing (repro: rc=2, no `out/`). Test 2 runs both.
- S2 fixed — decision-file shapes are checked by the CLI before the engine (`check_decision`, exit 2 naming the file
  and the rule); the threshold must be in (0, 1] (NaN refused); `sections/` lists sub-directories only (a `.DS_Store`
  is no section: exit 0, same plan); the catch-all is `BaseException` (`SystemExit("stop here")` → exit 2 one line).
  Repros: the three reverted.json bodies, NaN → rc=2 each; `.DS_Store` → rc=0; SystemExit → rc=2. Tests 2 and 3.
- S3 fixed — a list-shaped `restate.json` is exit 2; a RESTATE cell that names no prediction row is exit 1 (`RESTATE
  names a cell with no prediction row`); RESTATE keys / types / `direction` are checked (exit 2); a reverted row with
  `run: 3` is exit 2; the same unit twice is exit 1. Repros: s3a rc=2, s3b rc=1, s3c rc=0 with `restated` 1. Tests 2, 4.
- S4 fixed — the one catch-all takes `BaseException` (SystemExit(0), KeyboardInterrupt → exit 2 one line); the report
  is written and flushed inside `main`, and after the verdict a failing stdout is pointed at /dev/null: a closed pipe
  gives exit 2 with one line and no interpreter output (never 120). With `| true` the exit is 0 or 2 depending on
  whether `true` exited before the write (both allowed by the finding); the test closes the read end first, so it is
  deterministic. Test 2.
- S5 fixed — ONE scanner (`scan()` in the CLI) validates the table and renders it (passed to the engine as
  `cfg['render']`, `TOOL` uses it); an unclosed `{name` is refused. Repro: both `{gateDir}` filled, rc=0. Tests 2, 3.
- S6 fixed — `check_inputs_not_outputs`: an input that `os.path.samefile`s an output name is refused (exit 2) before
  anything is written; this also covers another letter case on APFS and hard links / symlinks (stricter than the
  finding asked). Repros: o1, o2 (`WATCHLIST.TXT`), o4 → rc=2, inputs unchanged. Test 2 (exact name ×3, hard link).
- S7 fixed — test 9 gained row 6b, the CI differential on the vendored listing with the skeptic's decision set, run in
  ONE mirror holding both copies; test 3/4/5/2 gained the cases listed under MUTATIONS. All 19 S7 survivors are killed
  (see MUTATIONS, skeptic round).
- S8 fixed — the PATH / exec-bit launch is removed from test 1; the CLI is spawned only as `<python> -B <path>`.
  Repro (mode 644 mirror, `TITAN_PYTHON=/opt/homebrew/bin/python3.12`): green.
- S9 fixed (partly by refusal) — the engine refuses (exit 1) a plan whose default geometry command is the shared gate
  and that has gating / tally keys without `geometryGate.residualSpecs`; the synthetic plan declares one; test 3 now
  RUNS the rendered node reader commands (ab-diff, score-gate, probe-readout, control-check, cells dump,
  watchlist-check) in a mirror tree and checks what each read from the plan, so a renamed flag fails it. The skeptic's
  verbatim geometry command now gets past the declaration and asks for the declared specs file. Where forward use
  still stops (geometry / adjudicate not executed) is under FOLLOW-UPS. Found on the way: score-gate's symlink guard
  (ORCHESTRATOR REQUESTS 6).
- S10 fixed — (a) lane ids that do not split as `<short>-<name>` are exit 2 naming the rule, right after the lanes
  module; (b) `runOfRecord` / `base` must be run ids (exit 2 "not a path"; DEVIATIONS); (c) threshold in (0, 1];
  (d) `planDir` / `gateDir` are character-checked and relative, and `planDir`'s last segment must equal the directory
  `--exp` names. `on_revert` now returns `{platform: stems}` and the engine files it as is (the wave-55 hook returns
  `{'android': …}`; outputs byte-identical, goldens re-run). Repros: (a)–(d) rc=2 each. Test 2.

## ROUND 3

Findings in `verify.md` (N1–N6, 2026-12-18). Each repro was run first exactly as written (all reproduced: N1 rc=1 +
traceback ×3; N5 rc=0 with the input gone; N4 rc=0 with `{d}` / `{run}` literal, `${HOME}` exit 2; N6 rc=0 ×3; N3
`node: command not found`), then fixed in `plan-build.py` / `plan.test.mjs` (the engine and the fixtures are unchanged),
then re-run. Mutants: `mutate-round3.py.txt`, one fresh mirror per mutant, the whole test file each, local inputs set,
python 3.12; baseline 0 failures; the owned files' sha256 equal before and after (`shasum -c`).

- N1 (MAJOR) fixed — one top-level rule: `cli()` is the single catch-all, the verdict goes through `complain()` (never
  raises; explicit None test, so it never falls through to stdout), stdout only through `emit()`, and `settle()` after
  the verdict survives a None stream, a closed pipe and a failing flush. stdout closed is refused before the engine.
  Repro now: `--nope >&-` rc=2 usage + its own REFUSED; `--help >&-` rc=2; a building plan `>&-` rc=2, no `out/`.
  Test 2 (6 stream cases). Mutants killed by test 2: `N1-old-settle` (the pre-fix code = the reviewer's class),
  `-no-upfront-stdout`, `-emit-no-none-check`, `-complain-print`, `-settle-no-dup2` (stderr a closed pipe → 120),
  `-catchall-exception`.
- N5 fixed — staging names taken at start are refused (exit 2); staging files open with `'x'`; cleanup removes only
  what this run created. Repro now: rc=2, the input keeps its place and bytes. Test 2 (a dir and an input at a staging
  name up front; a dir and a file planted DURING the engine run: exit 2 one line, the planted file keeps its bytes).
  Mutants killed by test 2: `N5-no-staging-check`, `-open-w`, `-track-before-open`.
- N4 fixed — per-tool placeholder sets at load, render refuses an unfilled placeholder, `${var}` literal as documented,
  the `{print $1}` refusal now documented (CLI section and the `unclosed()` docstring). Repro now: rc=2 naming `{d}`
  and the tool's set; `${HOME}` rc=0 and kept literal; awk `{print` rc=2 (documented). Tests 2, 3, 6. Mutants killed:
  `N4-global-set`, `-render-literal` (test 2), `-scan-no-dollar` (test 3); `-render-literal-b` EQUIVALENT (FOLLOW-UPS).
- N3 fixed — test 3 runs the rendered commands with `dirname(process.execPath)` first on PATH. Repro (PATH = bash
  only + /bin:/usr/bin): `# pass 1 / fail 0`.
- N2 fixed, each condition pinned by a new case that the reviewer's mutant fails: `unclosed` at the end of the string
  (`N2-unclosed-end`, test 2), threshold 0 (`-threshold-0`, test 2), an empty decision-row key (`-row-empty-key`,
  test 2), lane ids `-alpha` / `L1-` (`-lane-halves`, test 2), the `--residual-specs` exemption (`-residual-exemption`,
  test 3: a plan with that flag and no declaration builds), a data module at an output name (`-modules-not-inputs`,
  test 2), and `planDir` + `/`: the `rstrip('/')` is gone because a trailing `/` is now refused by the segment rule
  (`-plandir-strip`, test 2).
- N6 fixed (minor, a few lines, no recorded byte changes) — run ids start with a letter or digit; `planDir` /
  `gateDir` segments are plain ids. Repro now: `base: --no-plan`, `base: ..`, `planDir: …/wave97-plan/` rc=2 each.
  Mutants killed by test 2: `N6-id-first-char`, `-dir-segments`.
- Result: 22 mutants, 21 killed, 1 equivalent.

Tests (`tools/titan/plan.test.mjs`, node v22.21.0):
- local inputs, python 3.12.12: `# tests 10 / pass 10 / fail 0 / skipped 0`; with `TITAN_PYTHON=/usr/bin/python3`
  (3.9.6, no PIL / numpy): `# tests 10 / pass 10 / fail 0 / skipped 0`.
- CI-like (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`): `# tests 10 / pass 1 / fail 0 / skipped 9`;
  no inputs, real python: `# tests 10 / pass 9 / fail 0 / skipped 1` (test 10, the local run).
- campaign-like (`camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/plan.test.mjs`): `# tests 10 / pass 10 / fail 0 / skipped 0`
  (green before the round too: the tests pass `--runs-root` explicitly and read no refs).
- Nine tests run Python; the suite is stdlib-only.

Goldens re-run: the golden invocation on `wave54-final` (CAMP runs root) — watchlist `cmp` IDENTICAL (44148 bytes);
expectations equal outside generatedWith, the 20 recorded inputs equal, 5 dropped rows as before, argv equal; stdout
line 1 `25 input files` as before. Tests 8–10 (rows 1–6b) green in every mode above.

Hygiene: `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'` printed nothing;
`git status --short -- 'tools/titan/results/wave5*'` empty; no `wave56-*` folder, no `runs` / `tools/titan/runs` /
`tools/wpt` in W; no symlink, `__pycache__` or `.pyc` under the owned paths; `grep -nE 'wave[0-9]{2}'` on the engine and
the CLI hits comment lines only. Digests: FILES above (engine and fixtures unchanged).

## ROUND 4

Finding: `cross/forward-use-chain.md` F1, the BUILD side (keys other tools consume; plan-prose's prose side was closed
by its own round 4, whose `fixtures/plan-prose/plan-keys.json` is the contract read here). Start: owned-file digests
equal to FILES above (engine afbd3aca…, CLI 0b9ef239…, test 5279cbbf…), suite 10/10 — no unrestored mutation.
Reproduced first: the synthetic plan failed the new check with exactly the reviewer's list (`lanes.L1-alpha.dir`,
`lanes.L2-beta.dir`, `geometryGate.closingCmd`, `scoreOfRecord`, `scoreReadout`, `expected`), i.e. the plan plan-build
wrote from its own forward-use data lacked every key the reviewer added by hand for land-units / readout / adjudicate.

| id | disposition | evidence |
|---|---|---|
| F1 (build side) | fixed | `plan-build.py` checks the plan it is about to write (parsed back from the bytes) against `HANDOFF_KEYS` and refuses (exit 2, nothing written) with ONE line naming every missing / mistyped key and its readers, e.g. `REFUSED — the plan lacks what the downstream tools read (nothing written): 2 key(s) missing: lanes.L1-alpha.dir [land-units --check/plan-prose], scoreOfRecord [readout/adjudicate/plan-prose] — the per-wave data modules must supply them (…README.md, "hand-off keys")`. Table = every REQUIRED row of plan-keys.json (84) + `lanes` + `lanes.*.dir` (type `dir`: relative plain segments) + `scoreOfRecord`, `scoreReadout`, `geometryGate.closingCmd` (type `cmd`: non-empty) + `expected.{lost,unmeasuredNow,newlyMeasured}` (adjudicate R1 / R2 index them with no default — a class sibling the report did not list: adjudicate crashed on a plan without `expected`). Emitted side: three new default tools (`scoreOfRecord`, `scoreReadout`, `geometryClosing`, placeholders `_COMMON ∪ {run}`) render the closing commands onto the files the default `adjudicate` entry reads; the synthetic data now supplies `dir`, the three commands (`TOOL(…, run=CLOSE)`) and `expected`. The engine is unchanged. |
| F1 hand-off test | added | test 12: cells dump → plan-build → (a) `land-units.sh --emit-manifest` from the new `fixtures/plan/synthetic/landing.tables`, then `--check --exp <the plan plan-build wrote> --root <git init under mktemp, local identity>` with each lane dir AS THE PLAN NAMES IT delivering its patches + a COMPLETE note: exit 0, `2 plan revert units (+ 1 contingency) agree with the table: lane dirs, unit names, revertOrders`, `0 error(s) … landable`, no ERROR; (b) plan-prose `--render ?` → a skeleton of all 21 blocks → `--fill` (21 rendered) → `--check` HOLDS, with the lane dirs and the three closing commands rendered as written (never `not recorded`). Test 11: HANDOFF_KEYS vs plan-prose's table BOTH ways (as published in plan-keys.json AND as `plan_keys_doc()` builds it now), plus 7 refusal variants (an object walk, a list-element walk, null = absent, an empty cmd, an unsafe / absolute dir, a union type, a wrong parent hiding its children, a bool) and `any` accepting null. Test 3 also runs the rendered `scoreOfRecord`, `scoreReadout` and `adjudicate` as written in its mirror on a closing run: adjudicate reads the plan's `expected` and gating row (R1 ok "pre-registered 0", R4 FAIL "gating predictions 1, missed 1", R5 15 cells; exit 1 = its verdict). |
| plan-prose needs | none outstanding | plan-prose accepts plan-build's output unchanged (tests 12 here and its own "forward use (round 4)"). |

Mutations (`mutate-round4.py.txt` beside this note: one fresh mirror per mutant under `mktemp -d` — copies of
`tools/titan` without `runs`, only the `wave55-*` results dirs, W's `node_modules` linked; whole test file per mutant,
local inputs set, python 3.12; owned files' sha256 equal before and after, `shasum -c` OK both runs). Baseline 0 failures.
27 mutants, 27 killed (two survived the first sweep and were killed after test 11 gained assertions: re-run alone, see last two):
- the check: `H-no-check-call` (the reviewer's class: no check), `-null-present`, `-any-null-missing`, `-walk-star`,
  `-walk-list`, `-walk-named`, `-walk-parent-type`, `-type-check`, `-cmd-empty`, `-dir-rule`, `-missing-only-first`,
  `-wrong-not-reported` → test 11; `-union-narrow` → tests 1,2,3,5,11,12;
- the table: `-row-dir-dropped`, `-row-dir-str`, `-row-prose-dropped`, `-row-expected-dropped` → 11; `H-row-score-str`
  (survived sweep 1) → 11 after the `cmd`-type assertion;
- the tools: `-tool-closing-gone` → 1–6,11,12; `-tool-score-wrong-out` (scoreOfRecord no longer writes what adjudicate
  reads) → 3; `-tool-closing-noplan` → 3,6;
- the data side (the reviewer's case): `D-syn-no-dir` → 1,2,3,5,11,12; `D-syn-wrong-dir` (`wave97-gamma`) → 11,12;
- DRIFT of the other side, mirror copies only: `X-prose-new-required` (plan-prose requires a new key) → 11,12;
  `X-prose-keys-json` (published type changed) → 11; `X-landunits-dir-key` (land-units reads another key) → 12;
  `X-prose-dir-renamed` (survived sweep 1: plan-keys.json not regenerated) → 11 after test 11 also reads the live table.

Documented differences vs the frozen wave-55 copy (no differential depends on the old behaviour: wave 55's data carries
every hand-off key, tests 8–10 green and the golden re-run below):
- a plan lacking a hand-off key (or mistyping one) — frozen: written, exit 0 (the next tool crashes); shared: exit 2,
  nothing written. Input: `fixtures/plan/synthetic` with L1's `'dir'` line removed (mutant `D-syn-no-dir`).
- the default tools table gains `scoreOfRecord`, `scoreReadout`, `geometryClosing` (the frozen copy has no table).

Tests (`tools/titan/plan.test.mjs`, now 12 top-level tests: 11 hand-off keys, 12 hand-off; node v22.21.0):
- local inputs, python 3.12.12: `# tests 12 / pass 12 / fail 0 / skipped 0`; `TITAN_PYTHON=/usr/bin/python3` (3.9.6, no PIL / numpy): `# tests 12 / pass 12 / fail 0 / skipped 0`.
- CI-like (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`): `# tests 12 / pass 1 / fail 0 / skipped 11`; no inputs, real python: `# tests 12 / pass 11 / fail 0 / skipped 1` (test 10, the local run).
- campaign-like (`camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/plan.test.mjs`): `# tests 12 / pass 12 / fail 0 / skipped 0`.
- Eleven tests run Python (all but test 7); stdlib only.
- Callers (`grep -l 'plan-build\|plan_engine' tools/titan/*.test.mjs` → plan-prose.test.mjs, readout.test.mjs), environment 2:
  `# tests 68 / pass 43 / fail 0 / skipped 25`; with a real python and no local inputs: `# tests 68 / pass 65 / fail 0 / skipped 3`. Nothing broken.

Goldens re-run by hand (2026-12-20, `--runs-root $CAMP/tools/titan/runs`, out = `mktemp -d`): watchlist `cmp` IDENTICAL
(44148 bytes, sha256 77f5873f…); expectations equal outside generatedWith, the 20 recorded inputs equal, 5 extra rows
as before, argv equal; stdout line 1 `25 input files` as before. Tests 8–10 (rows 1–6b) green in every mode.

Hygiene: `git status --short --ignored -- tools/titan | grep '^!!'` empty; `git status --short | grep -v '^?? tools/titan'`
empty; `tools/titan/results/wave5*` untouched; no symlink, `__pycache__` or `.pyc` under the owned paths; no `runs` in
W; forward-use grep on the engine and the CLI: comment lines only; the test spells no `runs/wave…`. Nothing written,
linked or renamed under CAMP; all scratch under my own `mktemp -d` (removed).

FOLLOW-UPS (round 4):
- m5 (plan-build side): a data-module mistake inside the engine (e.g. a `pictureCorrectTally` without
  `paintOrderOnlyRule`) is still the one-line `REFUSED — could not finish: KeyError: '…'` (exit 2) with no file named;
  not a few-line change.
- m3: nothing checks that `scoreOfRecord` / `geometryGate.closingCmd` agree with what `readout.mjs` builds from its own
  table; the defaults here write the same files (`{gateDir}/score-final.json`, `geometry-final.json`) but a per-wave
  `tools` override can diverge.

ORCHESTRATOR REQUESTS (round 4): test-count restamp — `plan.test.mjs` now has 12 tests (was 10) in every mode. Request 1
(code-paths exclude lines) stands. Fixtures README row: append "and `synthetic/landing.tables` (the hand-off test)".

Digests after round 4 (supersede FILES; unchanged rows omitted: goldens.json, synthetic/plan.json, synthetic/decisions.txt,
probe-decisions/*, run.json, wave55*):
```
afbd3aca31f12bf3cb3b6e98859fc1591c76256818e95036f1b45e1fea696a4c  tools/titan/plan/plan_engine.py   (649 lines, unchanged)
dadf3350247cf7f7882fb7a021a55b3134b52cb4e5726beb83f37eec043372fe  tools/titan/plan/plan-build.py    (562 lines)
6785c9510a8322c977f108e481b0790a816601a221fa4fd21ff8088cd28cb5bf  tools/titan/plan.test.mjs         (1073 lines)
10057853fec9e92c4957679b7fe7dde29d2c8d61aa38e5f5f0dffbbf6d9bde1d  tools/titan/fixtures/plan/README.md
6f3b776480c726cf289d6ab401cf25a4ce07d3c4a3067811c1f65af3de59508e  tools/titan/fixtures/plan/synthetic/expectations.txt
3d2408a92bb2378060249e4fe76fab4a8666347160b8b1568404f06a8b532ece  tools/titan/fixtures/plan/synthetic/lanes.txt
f0aa59ab78410c4997204d78cd7283f0ec01035472dfa381fe8dc6c67f519f38  tools/titan/fixtures/plan/synthetic/landing.tables  (new)
```
The DEVIATIONS file-length entry still applies (CLI 562 lines: the hand-off table is ~45 of them).

## CLOSING STEP — no-geometry wave

Cross-lane closing step (2026-12-21): a wave whose plan declares no geometry key can now finish (`cross/forward-use-chain-2.md` N1 / N2). Full record — the design, files changed with sha256, 58 mutants (all killed), the four environment lines — in `cross/no-geometry-wave.md` (runner `cross/no-geometry-wave.mutate.py.txt`, transcripts `cross/no-geometry-wave.mutants.txt`). This lane's part:
- `plan/plan_engine.py`: a plan with zero geometry keys (no probe, no residual specs) gets `geometryGate.notApplicable`, no `closingCmd`, `adjudicate` without `--geometry` (new default tool `adjudicateNoGeometry` in `plan/plan-build.py`), no stage `readOut.geometry`, and one report line `geometry gate: NOT APPLICABLE — …`; a hand-set flag on a keyed plan or a hand-written `--geometry` is refused (exit 2). `plan-build.py` waives `closingCmd` in the hand-off check only for a non-empty flag (`HANDOFF_UNLESS`, = plan-prose's `unless`). Wave-55 goldens unchanged.
- `plan.test.mjs`: 13 tests (was 12) — new test 13; test 11 gains the `unless` cross-check and direct `waived()` cases; test 12's land-units check moved into the helper `landingCheck()` (same behaviour).

STATUS: COMPLETE
