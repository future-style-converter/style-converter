# Verify 2 — lane `wave-workflow` (close-out of the second fix round)

Run 2026-12-18 15:12–15:25 CET on `tooling/shared-gate-toolkit` (HEAD 919db670), node v22.21.0,
python3.12 at /opt/homebrew/bin, /usr/bin/python3 3.9.6. Everything below was executed.
No lane file was edited: the ten owned files carry the digests of the note's FILES section before
and after my runs. Mutations ran in a mirror under `mktemp -d` (`git archive HEAD tools/titan` plus
a copy of every untracked, non-ignored file under `tools/titan`), never in `W`.

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
R=$W/tools/titan/wave-workflow/render.mjs
L55=$W/tools/titan/fixtures/wave-workflow/wave55.lanes.json
PIN=$W/tools/titan/fixtures/wave-workflow/wave55.build-workflow.gen.js.txt
```

## Result in one paragraph

N1–N4 are closed and S1–S7 stay closed. The test file is green in every environment I could
build here (19 / 19 with local inputs, 18 + 1 skip without an interpreter, 19 / 19 in a clean
mirror with a python3.12 that has no site-packages). G1–G4 reproduce byte for byte. Nothing is
gitignored, no per-wave file changed, no tracked file is modified. I found nothing serious. Eleven
minor items are listed in §6; the one closest to the exit-code rule is M1 (a reader that has
already gone makes node exit 1 with a stack).

## 1. Items of verify.md

| id | verdict | what I ran | what it shows now |
|---|---|---|---|
| N1 | fixed | `TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/wave-workflow.test.mjs`; the same with `TITAN_PYTHON=/usr/bin/python3`, with no env at all, and in the clean mirror with a wrapper `exec python3.12 -S "$@"` (no PIL, no numpy) | `ok 18` everywhere an interpreter runs; `# tests 19 # pass 19 # fail 0`. The assertion got stricter, not weaker (stderr empty; stdout starts with `REFUSED — --base wave97-open has no sections/ directory`). Mirror mutation V16 (the plan without `interpreter`, i.e. the N1 state) → 18 red; B6 (`--exp` rendered as `--plan`) → 13, 18 red, so the gate's parser is really reached |
| N2 | fixed | Scratch mirror `M2` (archive + untracked files, `tools/titan/runs` and `tools/wpt/refs` linked to CAMP). Rendered the wave-55 lanes file with the shared gate and cells, `evidenceRun wave55-final`, `baseRun wave55-open`, `args.tree = M2`, cut the commands out of the prompts and ran them verbatim, no env | without `paths.residualSpecs`: `REFUSED — gating / tally keys without a residual declaration`, exit 2 (as before, by design). With `paths.residualSpecs = tools/titan/fixtures/geometry/wave55_residual_specs.py` the prompt carries `… --exp <M2>/…/expectations.json --residual-specs <M2>/…/wave55_residual_specs.py --base wave55-open --lanes L1 --self-test` → exit 0, `self-test: HOLDS — 0 violation(s), 0 self-check failure(s)`. All four roles carry the command. README and schema say a forward wave needs the key or the plan's `geometryGate.residualSpecs`. V1 (flag never rendered) → 13, 18 red; V5 (allowed next to a frozen gate) → 6 red. Nothing under CAMP changed (`find … -mmin -40` empty) |
| N3 | fixed | the reviewer's `p.mjs` plus four cases of mine | `./ prefix` → REFUSED; `results/..` → REFUSED; doubled slash → REFUSED (`must be a normal path relative to the tree root`). A shared-tool copy under `results/` → `{planFlag:false, verb:""}`: frozen by definition, stated in README and schema; the command then fails loudly (exit 2, `unknown subcommand`), never silently. The "also": shared gate + frozen cells → `{true, ""}`, frozen gate + shared cells → `{false, "lookup "}`; V4 (the reviewer's swap) → 13 red. A11 (only `.` / `..` refused) → 6, 7 red. Schema and validator agree on 60 000 random lanes files (own evaluator) and on 40 000 under ajv 2020 strict (the schema compiles in strict mode); the only differences are the two validator-only rules the test names |
| N4 | fixed (one sub-item deferred-acceptably) | each nit | Surviving mutants now die: V10 → 11, V11 → 6, V12 → 6, 7, V13 → 6, 7, A27 (blank accepted) → 6, 7, V18 → 11. `python: "   "` → exit 2 `"python" is empty or blank`. Temp dirs: 136 `wave-workflow-*` before and after four runs. Note TESTS line corrected (matches my figures). Deferred: `--lanes renamed.json --check $PIN` → `DRIFT`, exit 1. It is in FOLLOW-UPS and the README with a reason that holds (the header is part of the pin; the error is in the safe direction — a false drift, never a false match) |
| S1 | fixed | N2's run above; `node <M2>/tools/titan/cells.mjs lookup 'hyphens' wave55-final` | exit 0, 87 lines. Wave 55 still renders the frozen shape (`"geometryPlanFlag":false,"cellsVerb":""` in the pin; G1–G3 equal). A18 / A22 (frozen readers given the shared shape) → 1, 2, 3, 13, 19 red |
| S2 | fixed | `--check ""`, `--wave ""`, `--exp ""`, `--out ""` | exit 2 each, 0 bytes on stdout, `<flag> given an empty value`. A24 → 11 red |
| S3 | fixed | `--check <dir>`, `--out <dir>/nodir/x.js`, `--lanes` twice, `--check /nonexistent/pin.js`, `--out` into a `chmod 555` dir, a `chmod 000` lanes file, `--lanes <dir>` | exit 2 each, usage line + one `REFUSED —` line, no stack, nothing created |
| S4 | fixed | mirror mutations | A14 (cross-check skipped) → 11; A23 (wave mismatch ignored) → 11; A19 (schema: extra lane keys) → 7; A20 (no reverify after a dead fixer) → 3; A21 (nits sent to the fix lane) → 1, 2, 3, 19 |
| S5 | fixed | 13 odd lanes files through the CLI | wave −1 / 0 / 5 / 1e21 / 55.5, a run as a path, `..` as a run, empty and blank `python`, empty `seamFiles`, `dependsOn`, a null lane: exit 2 each, 0 bytes, each message names the value. One lane renders `— one lane,` (exit 0) |
| S6 | fixed | 11 file names | LF, CR, U+2028, U+2029, NEL, DEL, TAB, `é`, `∕`: exit 2, 0 bytes, `must be printable ASCII`. `ok name (1).json` and a name with a backtick render and run under the stub. Library call with U+2028 → UsageError. A26 → 11 red |
| S7 | fixed | the reviewer's `rep.mjs` with the phrase in `tree`, in `head`, in `sp`, and with a real path | phrase present: build EQUAL, skeptic / fix / reverify DIFFER (documented, pinned by test 19); real path: all four EQUAL |

## 2. Tests

| run | `# tests` | pass | fail | skipped |
|---|---|---|---|---|
| `TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/wave-workflow.test.mjs` | 19 | 19 | 0 | 0 |
| `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/wave-workflow.test.mjs` | 19 | 18 | 0 | 1 (test 18: `python interpreter not runnable: /nonexistent (ENOENT)`) |
| bare line, `TITAN_PYTHON=/usr/bin/python3` (3.9.6) | 19 | 19 | 0 | 0 |
| bare line, no `TITAN_PYTHON` | 19 | 19 | 0 | 0 |
| clean mirror (no `.git`, no runs, no refs, no node_modules), `TITAN_PYTHON` = a wrapper for `python3.12 -S` | 19 | 19 | 0 | 0 |
| clean mirror, `TITAN_PYTHON=/nonexistent` | 19 | 18 | 0 | 1 |
| from cwd `/`, absolute test path | 19 | 19 | 0 | 0 |

`# tests` is equal (19 / 19). 19 top-level `test(` literals; no `describe`, no subtest, no
`node --test` child. Re-run at 15:24 after all my probes: same two lines.

## 3. Goldens

| # | how compared | result |
|---|---|---|
| G1 | both scripts under the lane's stub, `JSON.stringify({meta,calls,result})` of each side written to two files, `cmp` | identical, 299258 B, sha256 380fec56252a711acc8495f541f941675112d3a47d9ea84b52f45b333e312d4a, 30 calls / 28 agent |
| G2 | same | identical, 86144 B, sha256 52dd03020cefb508b41b11df7eada78e7da6cc67777267cc292fff20c2da6250, 10 calls / 8 agent |
| G3 | same | identical, 184482 B, sha256 28f2abaf7c6ef15f66bf2a17a2514e1679185682a73b4f88879ede5475324dfd, 19 calls / 17 agent |
| G4 | `node $R --lanes $L55 --wave 55 --check $PIN` from `$W`; and `node $R --lanes $L55 > g4.out; cmp g4.out $PIN` | exit 0; `cmp` identical, 19221 B, sha256 cf6c59a2060f708ffed2725b5921887e8b1a118af6931b4fd4d1788ef70e6865 |

Oracle: `git rev-parse HEAD:tools/titan/results/wave55-plan/build-workflow.js` = 93dc00e585ed8fcdb733c790e7d8a04510ac0d54,
sha256 06adae91…4e5e, as pinned. The three shas equal `differential-proof.txt` and the note.

## 4. Ignored files, per-wave folders, tracked files

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep -c '^!!'` → 0.
- `git check-ignore -v --no-index` on each lane file and each note file → nothing. No symlink under the lane's folders.
- `GIT_OPTIONAL_LOCKS=0 git status --short -- 'tools/titan/results/wave5*'` → empty. `git status --short | grep -v '^??'` → empty (no tracked file modified).
- No `wave56-*` folder, no `tools/titan/runs`, no `tools/wpt` in `W`. No `__pycache__` under `tools/titan` after the runs (test 18 runs `gate.py` with `-B`).
- Every file test 4 requires is tracked (`git ls-files --error-unmatch`: the plan, expectations, manifest, both frozen readers, the oracle, the seven briefs).
- Forward-use grep: 2 hits, both comment lines (prompts.mjs:14, render.mjs:14).
- The wave-56 `literalRunReferences` guard (`git show c3d20ff9:tools/titan/corpus-run.mjs`) over the test, the stub and both tool files: 0 hits (its self-check line hits).
- No scratch path in the note, the proof files or any lane file.

## 5. What I ran with fresh eyes on this round's changes

- **CLI argv fuzz** (the one verify.md did not run): 40 000 structured argv built from five value pools, every path a relative name inside a scratch cwd. 39 656 usage refusals, 309 exit 0, 35 exit 1. Zero violations of: exit 1 only with `--check` and a DRIFT line; exit 0 with `--check` only when the file equals the render; exit 0 with `--out` only when the file exists; never an exception that is not a UsageError; a wave-56 lanes file never passes the wave-55 plan. The scratch dir held no new file afterwards and the three inputs kept their digests.
- **Validator fuzz**: 60 000 random edits of the wave-55 lanes file (59 nasty strings, wrong types, unknown and prototype-named keys, deletions). No exception other than UsageError; every one of the 11 684 accepted files renders, evaluates under the stub and has no `undefined` / `[object Object]` / `NaN` in a prompt.
- **36 mirror mutations** (9 replayed from the note's verify round, 27 of mine). 32 fail at least one test; the 4 survivors are the two comparators of M2, M3, and removing the `after` hook (cleanup only).
- Test 18 on an interpreter without PIL / numpy, and tests 17 / 18 in a tree with no `.git`: green.

## 6. New findings — all MINOR (11)

**M1 — a reader that is already gone gives exit 1 and a bare stack; with `--check` that is the drift code for a pin that matches.**
```
cd "$(mktemp -d)" && bash -c "set -o pipefail; node $R --lanes $L55 --check $PIN | true; echo \${PIPESTATUS[*]}"
```
→ `1 0`, stderr `Error: write EPIPE` + stack (3 of 3 runs). Same for the plain render into `| true`.
`| head -c 100` and `| grep -q` give `0 0` (the 19 KB go out in one write). The stream error is
raised after `runMain` returned, so its catch-all cannot see it. Minor because it needs a pipe whose
reader exited before node wrote; nothing in the toolkit pipes this tool that way. It is the same for
any tool that prints through `process.stdout`; one `process.stdout.on('error', …)` in gate-common
would close it for all of them (orchestrator-owned).

**M2 — the `--check` comparator is only loosely pinned.** Mirror mutants `pinned.length === text.length`
and `pinned.trimEnd() === text.trimEnd()` pass 19 / 19: test 5's only hand edit changes the length.
(`text === text`, a 2000-char prefix compare and "never report drift" all fail test 5, so the verdict
can fail.) A same-length edit in test 5 would pin it.

**M3 — the run-id check of `openRun` is unpinned.** `RUN_KEYS` without `openRun` passes 19 / 19
(tests cover `evidenceRun` and `baseRun`).

**M4 — tests 17 and 18 split the rendered command on spaces.**
```
cd $W && SP="$(mktemp -d)/sp ace" && mkdir -p "$SP" && env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TMPDIR="$SP" node --test tools/titan/wave-workflow.test.mjs | grep -E '^not ok|^# (pass|fail)'
```
→ `not ok 17`, `not ok 18`, `# pass 17 # fail 2`. Neither this host nor CI has a space in the temp
dir. The cause is real text: the prompts print `<tree>/<path>` unquoted, as the wave-55 script did,
so a tree path with a space renders a command a shell splits.

**M5 — tests 13, 17, 18 name synthetic runs with the wave shape** (`wave96-final`, `wave97-open`;
CONTRACT §2 asks for `prev` / `synth-open`). The wave-56 guard does not hit (they come from a
template). Tests 17 / 18 rely on those ids being absent from the tree's own `tools/titan/runs`; on a
campaign machine that holds wave 97's runs they would find them and go red.

**M6 — test 18 still pins another lane's refusal ORDER and stream.** It wants stdout to start with
the base-lookup refusal and stderr to be empty. Green now (`gate.py` mtime 14:45:45, unchanged during
my run), but a geometry-lane edit that moves a check ahead of the base lookup, or an interpreter
warning on stderr, turns it red again — the N1 class by construction. verify.md's looser direction
("exit 2 and not `no plan named`") would not have this.

**M7 — the shared gate command passes `--lanes <id>`, which `gate.py:210` matches by prefix**
(`lane_id.startswith(x)`; the frozen gate does the same at line 155). In a wave with ten or more
lanes, L1's self-test also runs L10–L19's probes. For the shared shape the render could pass the
full `<id>-<name>` key. No effect on wave 55 (seven lanes).

**M8 — a case-variant path is classified shared.** `paths.geometryGate =
tools/titan/Results/wave55-plan/geometry-gate.py` passes validation and gives `geometryPlanFlag: true`;
on macOS (case-insensitive) that path is the frozen gate. No real wave writes this.

**M9 — `--check` compares decoded text, not bytes.** With a U+FFFD in the lanes file, a pin whose
three bytes EF BF BD were replaced by one 0xFF (19081 B against 19083 B) → `matches`, exit 0. Needs
invalid UTF-8 in the pin and a replacement character in the lanes file.

**M10 — `only: ['L8']` (an id the wave lacks) runs nothing and returns `{ lanes: [] }`** with the log
line `lanes this run:  (done: none)`. Identical in the frozen script (same calls, same result), so it
is wave-55 behaviour kept by the verbatim core; worth one line under FOLLOW-UPS.

**M11 — nits.** The refusal for a file name with U+2028 / U+2029 prints that character raw on
stderr (`JSON.stringify` does not escape it). The titles of tests 6, 7 and 11 list fewer cases than
they hold. `render.mjs` is 308 lines and the test 537 (both in DEVIATIONS).

Note check: no drift found. The digests, 19 tests, 40 / 44 / 24 case counts, 308 / 180 / 173 / 537
lines, 19221 B, the three transcript shas and "136 dirs" all match what I measured.

## Not checked

- The generated script under the real Workflow runner (stubs only).
- node 24 and Linux: not installed here; read, not run. Nothing the lane uses differs by version as
  far as I can tell (`Function.prototype.toString` is source-exact, so the pin's bytes do not depend
  on the node version), but that is reading, not a run.
- The full tooling sweep (the orchestrator's): I ran this lane's file only.
