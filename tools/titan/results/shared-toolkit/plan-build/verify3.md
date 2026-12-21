# Lane plan-build — verification of round 3 (2026-12-18)

Reviewed at: `plan_engine.py` afbd3aca…, `plan-build.py` 0b9ef239…, `plan.test.mjs` 5279cbbf… — the three digests in
`_note.md` FILES; the 19 fixture digests match too. The same three digests after the review. Nothing in W was edited;
every mutant ran on a fresh mirror under `mktemp -d`; nothing under the campaign run of record is newer than the
review's start. Interpreters: `/opt/homebrew/bin/python3.12` (3.12.12), `/usr/bin/python3` (3.9.6); node v22.21.0.

BOOT = the bootstrap line of `skeptic.md` (defines `syn`, `pb`, `R`, `A`, `T`); every repro ran under bash.

**Result: all items fixed, no new serious finding, 8 minor.**

## 1. Verdicts (each repro re-run, plus siblings of my own)

| id | verdict | what the repro shows now |
|---|---|---|
| N1 (item 1, MAJOR) | fixed | `pb --nope >&-`: rc=2, usage + its own `REFUSED — unknown argument`. `pb --help >&-`: rc=2, `REFUSED — stdout is closed…`. `pb "${A[@]}" >&-`: rc=2, same refusal, no `out/`. No traceback in any of them; same on 3.9.6. Siblings: `2>&-` refusal rc=2 with nothing on stdout; `2>&-` build rc=0, both files; `>&- 2>&-` rc=2, nothing written; stdout a closed pipe ×3 rc=2 with the one `BrokenPipeError` line (never 120); stderr a closed pipe ×3 rc=2; stdout opened read-only (`1<file`, a flush that fails) rc=2 one line, on build and on `--help`; stderr read-only rc=2 / rc=0; a failing plan check with stderr a closed pipe keeps rc=1; with `>&-` it is rc=2 (refused before judging). |
| N5 (item 2) | fixed | The repro: rc=2 `--out staging name is taken … (remove it; this run only removes what it created)`, the input still there with the same sha256. Siblings: the data file at the other staging name (rc=2, kept); a staging name that is a symlink to an input or a dangling symlink (rc=2, link and target untouched); an output name that is a symlink to a bystander file (rc=0, the link is replaced, the bystander keeps `precious`); an output name symlinked to a decision file (rc=2, kept); the cells snapshot hard-linked at an output name (rc=0, snapshot bytes unchanged); `--out` = the data dir (rc=0, every input digest unchanged); a refused plan over existing outputs (rc=1, both old files keep their digests, no staging file left). |
| N4 (item 3) | fixed | The repro: rc=2 `tool adjudicate names an unknown placeholder {d} (this tool fills ['base', 'gateDir', 'plan', 'planDir', 'py'])`. `'node x ${HOME} {plan}'`: rc=0, `${HOME}` literal, `{plan}` filled — the documented rule. `awk "{print \$1}"`: rc=2 unclosed `'{print'`, now documented; `awk "{ print \$1 }"`: rc=0, literal. Siblings: `{sections}` in `cellsDump`, `{label}` in `watchlistCheck` and `score`, `{run}` in `hashReadNote` and `hashRead`: rc=2 at load. A data module calling `TOOL('abDiff')` or `TOOL('cellsDump')` without its values: rc=2 at render, nothing written. `echo $HOME ${HOME} $x{gateDir} {plan} ${n:-0} {gateDir}` renders every placeholder and keeps the three shell forms. A scan of the written plan for `{identifier}` not preceded by `$` finds none in any rc=0 case. |
| N3 (item 4) | fixed | `PATH=$B:/bin:/usr/bin` (bash only) + the forward-use test: `# pass 1 / fail 0`. The whole file under that PATH: 10 tests, 9 pass, 1 skipped (the local run; no runs env there). Sibling: a decoy `node` that exits 99 placed first on PATH: still green. |
| N2 (seven conditions) | fixed | Each of the seven mutants now fails a test (section 5). |
| N6 (not in my list; re-run anyway) | fixed | `base: --no-plan`, `base: ..`, `planDir: …/wave97-plan/`, and `runOfRecord: -x`, `gateDir: tools//x`, `gateDir: ./x`, a `..` segment in `planDir`: rc=2 each. |

## 2. Tests — three environments

| environment | `# tests` | pass | fail | skipped |
|---|---|---|---|---|
| 1. local inputs (`TITAN_RUNS_ROOT`, `TITAN_TREE_ROOT`), python 3.12 | 10 | 10 | 0 | 0 |
| 1b. same, `TITAN_PYTHON=/usr/bin/python3` (3.9.6) | 10 | 10 | 0 | 0 |
| 2. CI-like (`env -u … TITAN_PYTHON=/nonexistent`) | 10 | 1 | 0 | 9 |
| 2b. no inputs, real python | 10 | 9 | 0 | 1 |
| 3. campaign-like (`camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/plan.test.mjs`) | 10 | 10 | 0 | 0 |

`# tests` is equal everywhere (10). No Linux host was available (no container daemon), so "green on CI" rests on
reading: the test spawns only `bash`, the interpreter and `process.execPath`; it uses no git, no BSD-only flag, no
case-insensitive name, and the closed-stream cases go through `bash -c 'exec "$@" >&-'` and `os.pipe()`.

## 3. GOLDENS, re-run by hand with my own comparison script

| row | result |
|---|---|
| 1 | watchlist `cmp` IDENTICAL to the record, 44148 bytes (run `wave54-final`, campaign runs root) |
| 2 | equal after the generatedWith projection; both files round-trip `json.dumps(indent=1, ensure_ascii=False)`; key order equal; 20 kept inputs on each side; 5 dropped on the shared side, 0 on the record; the raw files differ, so the projection is not vacuous |
| 3 | frozen copy (scratch mirror, `--out`) reproduces both records; frozen vs shared watchlist IDENTICAL; stdout differs in line 1 only (20 vs 25 input files) |
| 4, 5 | as 1, 2 on the vendored listing rebuilt as empty files |
| 6 | as 3 on the vendored listing |
| 6b | one mirror, both copies, the S7 decision set, on the listing and on the local run: both exit 0, watchlist IDENTICAL, expectations equal outside generatedWith, argv equal, stdout differs in line 1 only; reached the narrowed arm (`['U2-android']`), a withdrawn arm, the may-move withdrawal (241 stems), 3 demotions, both contingencies; differs from the recorded plan |
| 7 | test 3, green in the three environments |

Also: `--wave 55` with the env fallback for the runs root gives the same watchlist (`cmp`), and `… | head -1` three
times is rc=0 (the report is 7297 bytes).

## 4. Tree hygiene

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: no line.
- `git status --short -- 'tools/titan/results/wave5*'`: empty. No tracked file is modified anywhere.
- `git status --short | grep -v '^?? tools/titan'`: empty. No `runs`, `tools/titan/runs`, `tools/wpt` or `wave56-*` in W.
- No symlink, `__pycache__` or `.pyc` under `plan/` or `fixtures/plan/`. `fixtures/plan` 312 KB, `wave55/` 184 KB.
- `grep -nE 'wave[0-9]{2}'` on the engine and the CLI: comment lines only. The test spells no `runs/wave…` path.

## 5. Mutants (fresh mirror each, whole test file, local inputs, python 3.12; baseline 10 / 10)

The reviewer's seven N2 conditions: all killed — unclosed at the end, threshold 0, an empty row key, lane-id halves,
a data module left out of the input check, a trailing `/` on `planDir` by test 2; the `--residual-specs` exemption
by test 3.

Twenty-two of my own on the round-3 code: 19 killed, 3 survive.

| mutant | result |
|---|---|
| the stdout-closed check before the engine removed | killed, test 2 |
| `--help` through `print` instead of `emit` | killed, test 2 |
| `reconfigure` no longer tolerates a None stream | killed, test 2 |
| `settle()` handles stderr only / stdout only | killed, test 2 (both) |
| staging check `isfile` for `lexists` / for one name only | killed, test 2 (both) |
| no cleanup of the staging files / cleanup of every staging name | killed, test 2 (both) |
| `adjudicate` given the read-out placeholder set | killed, test 2 |
| `cellsDump` without `{run}` in its set | killed, 9 tests |
| `render()` lets an unfilled `{run}` through | killed, test 2 |
| an unfilled placeholder raised as a plan check (exit 1) | killed, test 2 |
| run id may start with `.` | killed, test 2 |
| dir rule `any` segment / `planDir` only | killed, test 2 (both) |
| `emit` without flush | killed, test 2 |
| a failed plan check returns 2 | killed, test 4 |
| the test's PATH without the running node's directory | killed, test 3 |
| `complain()` catches only one exception class | SURVIVES (M2) |
| `scan()` treats a `$` anywhere earlier as the `${` case | SURVIVES (M1) |
| `hashReadNote` also accepts `{label}` | SURVIVES (M3) |

No survivor touches a plan verdict or lets a refusal through: M1 needs a template no wave has, M2 still exits 2,
M3 is still refused at render. The lane's own 15 round-3 mutants, re-run from a copy of its runner: 14 killed and
`N4-render-literal-b` survives, as the note says.

## 6. Minor findings (8)

- **M1** — "a placeholder after a `${var}` is still filled" is true but pinned by no test: the only `$` in a test
  template comes after every placeholder. Mutant: `(j == 0 or tpl[j - 1] != '$')` → `('$' not in tpl[:j])`, 10 / 10
  green. No tools table in the tree holds a `$`.
- **M2** — "a lost stderr never changes the exit code" is pinned for exit 2 and 0, not for exit 1. With
  `complain()`'s `except BaseException` narrowed, the `__main__` guard turns a failed plan check into exit 2 when
  stderr is a closed pipe; no test runs that pair. The real code gives rc=1 (run by hand).
- **M3** — the per-tool sets are pinned for `adjudicate` (load) and `cellsDump` (render) only; widening another
  tool's set passes the tests. Harmless: the render check refuses it.
- **M4** — a placeholder typo that is not an identifier (`{gate-dir}`, `{ plan }`) stays literal at exit 0. It is
  the documented grammar (a bash group must stay literal), but it is the same family as N4.
- **M5** — `plan-build.py:19` says "Keys: see tools/titan/fixtures/plan/README.md"; that README lists no
  `plan.json` key and points to the lane note.
- **M6** — note drift: TESTS still says "64 cases in all" for test 2; the table now has 74 rows, plus the stream and
  staging cases. ROUND 3 lists what was added.
- **M7** — a section directory of the run that cannot be read (`chmod 000`) is exit 1 `no ios capture of …`, a plan
  verdict for something the engine could not read. Engine code, unchanged this round; no real run has such a dir.
  `BOOT; syn r18; chmod 000 $R/runs/synth-final/sections/sec-a; pb "${A[@]}"`.
- **M8** — an installed plan that is `{}` is taken as an append-only reference with nothing to hold: exit 0.
  (`[]`, truncated, binary or a directory: exit 2, one line.) Unchanged this round.

## Not findings

- `TOOL('cellsDump', run='{base}')` writes `{base}` into the plan: a value is never re-scanned, by design.
- A build with stdout closed is refused although the files could be written: the documented choice.
- Checked exit 2 with one line and nothing written: a data module with a syntax error, binary bytes or `sys.exit(1)`;
  a truncated or wrong-shaped cells snapshot; a `plan.json` with a BOM; `--runs-root` a file; `--code-paths` a
  directory; `--exp` naming the plan dir itself; an unreadable decision file or data module.
