# Lane note — review-sheets

Built 2026-12-18 on `tooling/shared-gate-toolkit` (HEAD 919db670); skeptic round
(S1–S8 of `skeptic.md`) and the verify round (N1–N6 + nits of `verify.md`)
folded in the same day, see SKEPTIC ROUND and VERIFY ROUND; round 3 (X1 +
minors of `verify2.md`) in ROUND 3. Source:
`tools/titan/results/wave52-gate/review-sheets.mjs` (git blob
7f34e4a7a5dfb8a26cf4b5b64f905b19018d9cb5). That is the only version: waves
53–55 called it in place. The rendering moved over statement for statement.
The pure rules (stem split, pagination, geometry, index and summary text) now
live in a library that imports nothing. The CLI takes run roots, the tree root
and the refs as parameters, so nothing is derived from the script's own
location.

## FILES

sha256 of each file this lane owns (all untracked, nothing staged):

```
9258f15960f0c78fcaebe3c9c8195e060e92e4a839fd5e6e285174f9fc7ff86a  tools/titan/review-sheets.mjs            (300 lines, CLI + render)
b17b2ab8abff86fb6c176a83e6e3c6276911bd2752d6b5cac92f3bd04fe417b0  tools/titan/review-sheets-lib.mjs        (175 lines, pure lib)
7756999232198d10b237d107c639f1d0c9a041983b9a5f79fc74bbb9d0dfdfea  tools/titan/review-sheets.test.mjs       (608 lines, 18 tests)
c5167d8fb60efce6ffc2c1a0eb5fdb710649fed85567aa632851e935d5be621c  tools/titan/fixtures/review-sheets/README.md
1a22a1590c8472e725e803f76e39741ba0bdd30ac4aec99e506f9363ace6dfb3  tools/titan/fixtures/review-sheets/goldens.json
```

Files beside this note:
- `goldens-proof.txt`: the golden commands, their exits, the cmp results and PNG dimensions, plus the local differential; a second block re-runs all of it after the skeptic round, a third after the verify round.
- `mutations.txt`: the mutation transcript, followed by the script that produced it; a second transcript (M1–M19 re-anchored + N1–N19) after the skeptic round; a third (V0–V10, mirror copies) after the verify round, with its script.
- `skeptic.md`: the skeptic's findings. `skeptic-repros-after.txt`: the skeptic's repro commands re-run under bash after the fixes (exit codes, out-dir existence), then the verify round's N1/N2/N5 repro (before/after) with its script.
- `verify.md`: the second reviewer's close-out and new items N1–N6.
- `verify2.md`: the third reviewer's close-out: X1 (serious) and six minors, closed in ROUND 3. `goldens-proof.txt` and `mutations.txt` each gained round-3 blocks (R0–R7, R9a–c) with their scripts.

Ignored-files check, `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`
(re-run after round 3): no `!!` lines, mine or anyone else's. `git status --short -- tools/titan/results`
shows only `??` lines, so no per-wave file was touched. The frozen copy only
ever ran as a copy inside a mktemp mirror.

Forward-use grep, `grep -nE 'wave[0-9]{2}' tools/titan/review-sheets.mjs tools/titan/review-sheets-lib.mjs`:
2 hits, both on comment lines (the provenance line: review-sheets.mjs:18,
review-sheets-lib.mjs:17). Test 17 enforces this (re-checked after the verify round).
Runs-literal guard (`runs/wave<N>-` or `'runs', 'wave<N>-'` on a code line of the
test): 0 hits.

## CLI

```
node tools/titan/review-sheets.mjs <score.json> <list> <prevRun> <curRun> <outDir> [rowsPerSheet]
     [--runs-root <dir>] [--tree-root <dir>] [--refs <dir>]
```

- `<list>`: a key of the score-gate JSON that holds an array (gained | lost | movers | newlyMeasured).
- Runs: an id or a path, resolved with `resolveRun`: the path itself, then `--runs-root`, then `tools/titan/runs/`, then `$TITAN_RUNS_ROOT`. A run that resolves nowhere is refused with exit 2.
- Refs: `--refs <dir>` reads `<dir>/<sec>/<stem>.png`. Without it, each cell's ref is the `browserRef.path` in curRun's manifest, falling back to prevRun's only when curRun's has none (curRun's path wins even when its file is missing: that is the ref cur was scored against). A relative `--refs` or manifest path resolves against the tree root (`--tree-root`, relative to the cwd; else `resolveTreeRoot`: this tree if it has `tools/wpt/refs`, else `$TITAN_TREE_ROOT`), never against the cwd.
- Refused up front (exit 2): a tree root that is not a directory (unless `--refs` is absolute: then the tree root is never read); a `--refs` that is not a directory; a relative `--refs` that also names a DIFFERENT directory under the cwd (ambiguous: the message names both and asks for an absolute path; the same dir reached both ways is fine); without `--refs`, a tree root with no `tools/wpt/refs`.
- `<list>` must also be one plain file name (`[A-Za-z0-9_-]+`): it names the files written, so `../x` or `a/b` is refused (exit 2) rather than written beside or under the out dir.
- `rowsPerSheet` must be a positive whole number. The default is 6.
- Output:
  - writes `<outDir>/<list>-NN.png` and `<outDir>/<list>-index.txt`;
  - prints `N cells → K sheet(s) in <outDir>`, with `<outDir>` as typed;
  - in the index's MISSING suffixes, a capture prints as `<runs root as typed>/<id>/sections/…` when the run was named by id (`tools/titan/runs` for this tree's own root, the `--runs-root` or `$TITAN_RUNS_ROOT` value otherwise), or as the typed path plus `/sections/…` otherwise;
  - a ref prints as the manifest's path, or as the typed `--refs` path plus `/<sec>/<stem>.png`.
- Exit codes: 0 = sheets written. Never 1 (the tool has no verdict). 2 = nothing written, for any of: a usage error, an unknown flag, a flag with no value, a plan flag (`--exp` / `--wave` / `--no-plan`), unreadable or non-JSON score, a score that is not a JSON object, `no list "<list>" in <score>` (wording kept from the frozen copy), a list entry that is not a `{test, platform}` cell (`<list>[i] in <score> is not a {test, platform} cell: <why>`; test must be `<dir>/<section>/<name>`, platform web/ios/android), an empty or unresolved run, a missing tree root or refs dir, an outDir that exists as a file; and, found while reading but still before the out dir is created, an unreadable manifest (`cannot read manifest <file>`, e.g. EACCES or a directory in its place), an unparseable one (`cannot parse manifest <file>`) or an undecodable picture (`cannot decode picture <file>`). Every input is read and decoded before anything is written. Any other failure (one no check foresaw, e.g. an out-dir parent that is a file, an unwritable dir, a full disk) is caught by the single catch-all in `cli()`: exit 2, ONE line (`REFUSED — could not finish: <class>: <message> …`, via gate-common `runMain`; `TITAN_DEBUG=1` adds the stack); a failure while writing may leave a partial out dir.
- Library (`review-sheets-lib.mjs`): `USAGE, GEOMETRY, DEFAULT_ROWS, REF_COLUMN_LABEL, splitTest, captureFileName, refFileName, sheetNumber, sheetPlan, tilePosition, sheetSize, cropBox, indexLine, indexText, summaryLine, parseRows, cellProblem, runDisplayBase, captureDisplayPath(runBase, platformDir, sec, stem), refDisplayPath, unknownRefText`.
- The CLI module also exports `prepare(argv, {env, cwd, ownRoot, ownRunsRoot})` (`ownRoot` = resolveTreeRoot's "this tree", `ownRunsRoot` = resolveRun's own `tools/titan/runs`, default `<tools/titan>/runs`; both for tests), which is synchronous and throws UsageError; `render(job, {sharp})`, which returns the summary line and may throw UsageError (broken manifest / picture) before writing; and `cli(argv)`. These are for the readout lane.

## GOLDENS

| # | command (cwd = a mktemp dir that mirrors the relative outDir; never W) | expected record | result | CI | last green |
|---|---|---|---|---|---|
| G1–G3 | `node tools/titan/review-sheets.mjs tools/titan/results/wave55-gate/score-final.movers0005.json <gained\|lost\|movers> wave55-open wave55-final tools/titan/results/wave55-gate/final/sheets-<list>`, with `TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP` | `wave55-gate/final/sheets-{gained,lost,movers}/*-index.txt` (sha256 6b8f03af…, 6a822b67…, cd5838f8…) and stdout = `wave55-gate/final/final55-analysis.out.txt:37-39` | IDENTICAL (cmp) for all 3 index files and for stdout. PNGs: 4 of 4 by count and dimensions, as the contract asks. For information, 3 of 4 are also byte-equal. `movers-01.png` differs only in its row-1 ref tile, because that ref was rewritten on 2026-12-12, after the record (see the map). The frozen copy gives the same bytes as the shared one (G4). | no (local: runs wave55-open, wave55-final + frozen refs) | 2026-12-18, after the verify round (test 14 + CLI re-run, third block of goldens-proof.txt) |
| G4 | the frozen copy, blob 7f34e4a7, copied into a scratch mirror with `tools/titan/runs` and `tools/wpt/refs` symlinked to CAMP; same argv as G1–G3 | the shared CLI's output | DIFFERENTIAL(7f34e4a7a5dfb8a26cf4b5b64f905b19018d9cb5, wave55-open/wave55-final real runs): stdout and every output file byte-equal, including all 4 PNGs | no (local, same runs) | 2026-12-18, after the verify round (test 15 + CLI re-run) |
| G5 | the same three wave-55 final commands, replayed in-process from the tracked score JSON with a synthetic PNG at every input path | the 3 index files + final55-analysis.out.txt:37-39 (sha256 eded961d…) + committed PNG count/dimensions | IDENTICAL (index + stdout lines). PNG count and dimensions equal. | yes | 2026-12-18 (test 11) |
| G6 | the other 15 committed index records: wave-53 final, wave-54 final, wave-54 stage2, wave-55 stage1 (wave55-pre), wave-55 stage2 (wave55-probe) × gained/lost/movers. Each is produced from its tracked score JSON, and the run ids come from its header (table in goldens.json) | each `*-index.txt` (sha256 + bytes pinned in goldens.json) + committed PNG count/dimensions | IDENTICAL, all 15. PNG count and dimensions equal. | yes | 2026-12-18 (test 12) |
| G7 | frozen copy (mirror, blob verified in the test) vs shared CLI, on one synthetic tree: 7 movers over 2 sections, rows 4, a missing ref, a missing prev capture, a missing cur capture, a null and a 0 score; plus a gained list and an empty lost list | the frozen copy's output | DIFFERENTIAL(7f34e4a7a5dfb8a26cf4b5b64f905b19018d9cb5, synthetic): stdout, index and PNG bytes identical. Since the skeptic round the shared CLI runs from the mirror root with `--runs-root tools/titan/runs` (typed), so its MISSING capture lines print under the root it looked in, which is the frozen copy's text; the test asserts the index really carries such a line | yes | 2026-12-18 (test 13) |

Why G5/G6 are honest IDENTICAL rows on CI: the index text depends only on the
score JSON's list, on the run ids, and on which input files exist. No committed
index has a MISSING suffix, so every input existed when it was made. The test
writes a synthetic PNG at every input path, and the index bytes then have to
match the record exactly. What these rows do NOT prove is the pixel content.
G7 (CI) and G4 (local) prove that against the frozen oracle.

Which score JSON made each record was found by rendering every tracked score
JSON against every record. Fixing the header's run ids makes the match unique.
The table is `records` in goldens.json.

`goldens.json`: `runs: ["wave55-open", "wave55-final"]` (needed only by tests 14
and 15), `commits: []`. Unchanged by the skeptic round.

## TESTS

18 tests in a static top-level `test()` list:

1. unit, lib: stem split (.html / .htm / nested / other suffix) and capture name
2. unit, lib: pagination (13 → 6/6/1, empty, rows 1 / 13) and `parseRows`
3. unit, lib: index line (`—` for null/undefined, 0 kept), index text (an empty list is header + blank line), summary, `runDisplayBase` (incl. an id with a trailing slash) / display paths, `cellProblem` (9 bad entries)
4. unit, lib: geometry (300×460 tile, gutter 6, crop 390×600, sheet sizes, tile positions, crop box)
5. unit, CLI end to end:
   - manifest refs (under `tools/wpt/refs`), including a ref found only in prevRun's manifest;
   - MISSING suffixes for a ref, a prev capture, a cur capture (printed under the typed `--runs-root runs/`) and an unknown ref;
   - stdout, PNG names and sizes;
   - pixels: magenta gutter, grey missing tiles, the ref colour.
6. unit, CLI: `--refs` beats the manifest and resolves against `--tree-root`; a run typed as a relative path is echoed
7. unit, CLI: 3 accepted controls (incl. an absolute `--refs` with a missing tree root) + 33 usage refusals in-process (incl. non-object score, 5 non-cell entries, empty run from a run-dir cwd, missing tree root / refs tree / refs dir with the cwd hint, a relative `--refs` under both roots, the `$TITAN_TREE_ROOT` / `this tree` labels, list names `a/b` and `../esc`, outDir a file), plus two real launches: a refusal (exit 2, `usage + REFUSED`, no out dir) and an unforeseen write failure (out-dir parent is a file: exit 2, exactly one stderr line). (Before the verify round this line said "29 usage refusals"; the array held 28.)
8. unit, CLI: refusals found while reading — a zero-byte capture, an unparseable manifest and (round 3) an unreadable one (a directory in its place: `cannot read manifest`) give exit 2 naming the file, and no out dir
9. unit, CLI: curRun's manifest ref wins over prevRun's (pixel colour of the ref tile; and cur's path reported MISSING when its file is gone); with cur's manifest FILE absent, prev's ref is used (no MISSING, prev's colour); in-process `prepare` with a cwd other than the process cwd resolves a relative `--tree-root` and a relative run path against it; display bases for an id under `--runs-root`, under `$TITAN_RUNS_ROOT` and (round 3) under the own runs root (`tools/titan/runs/<id>`), and for an id only the PROCESS cwd explains (the absolute dir; a synchronous `process.chdir` restored in `finally`)
10. unit, CLI: a symlinked launch with no arguments gives exit 2 and the usage line
11. committed-record golden (G5)
12. committed-record golden (G6)
13. differential (G7)
14. local-run golden (G1–G3)
15. local differential (G4)
16. forward use: a wave that does not exist (97). Synthetic score + runs `wave97-open`/`wave97-final` passed by `--runs-root`, refs through manifest + `--tree-root` (explicit since round 3, env vars blanked: an env var loses to a checkout's own refs/runs, verify2 X1), outDir `wave97-gate/…`, end to end. `--wave 97` is refused.
17. no wave literal on a code line of either tool file
18. pure library: no import, no `process.`, no `console.`, no `require(`

(The numbers are node:test's output order; the GOLDENS table and MUTATIONS use the same numbers. Before the skeptic round there were 16; tests 8 and 9 are new and the old 8–16 are now 10–18.)

The test file removes its `mkdtemp` root in an `after()` hook (S8): two full runs left 0 `review-sheets-*` dirs in `$TMPDIR`.

Both `# tests` lines (after the verify round):
- local inputs set (`TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP`): `# tests 18`, pass 18, fail 0, skipped 0
- `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/review-sheets.test.mjs`: `# tests 18`, pass 16, fail 0, skipped 2 (tests 14 and 15: "no gate runs on this machine")

This lane has no Python: 0 Python tests, and PIL / numpy are not used. The CI
tests need `sharp`, which root `npm ci` installs in the tooling job.

## MUTATIONS

Protocol for each mutation, run with the local inputs set:
1. copy the file to mktemp and take its sha256;
2. make an exact-string edit in place;
3. run `node --test tools/titan/review-sheets.test.mjs`;
4. copy the backup back and verify the sha256.

The pre-round pass (16 tests, files fe7e6b10… / d8722390…, test 3a2e3f78…) is
the first transcript in `mutations.txt`. After the skeptic round the whole set
was re-run against the final files (review-sheets.mjs 665078bf…,
review-sheets-lib.mjs 6ff4db8b…, test 05b20e39…): the 19 old mutants (M8 and
M9 re-anchored because their lines changed) and 19 new ones. Every restore
matched, and `shasum -c` against the pre-run digests passed afterwards. Test
numbers below are node's (18 tests):

- M1 lib: drop the `.htm` branch of splitTest. Failed 1, 5, 13.
- M2 lib: sheet numbers padded to 3 digits. Failed 2, 3, 5, 6, 9, 11, 12, 13, 14, 15, 16.
- M3 lib: `??` → `||` for prev, so a 0 score prints as `—`. Failed 3, 5, 13.
- M4 lib: no trailing newline in the index. Failed 3, 5, 6, 9, 11–16.
- M5 lib: gutter 6 → 5. Failed 4, 5, 11–16.
- M6 lib: crop box wrong for pictures smaller than the crop. Failed 4, 13.
- M7 lib: rowsPerSheet 0 accepted. Failed 2, 7.
- M8 lib: a run typed as a path is displayed as an id. Failed 3, 6, 9.
- M9 CLI: `--refs` ignored (refs = null). Failed 6, 7, 11, 12.
- M10 CLI: unknown flags accepted. Failed 7.
- M11 CLI: plan flags accepted. Failed 7.
- M12 CLI: bare `argv[1] ===` main guard. Failed 10.
- M13 CLI: grey of a missing tile #888888 → #808080. Failed 5, 13.
- M14 CLI: summary prints the resolved outDir. Failed 5, 9, 11, 13, 14, 15, 16.
- M15 CLI: resize position `left top` → `centre`. Failed 9, 13.
- M16 CLI: a wave literal on a code line. Failed 17.
- M17 lib: the library imports `node:fs`. Failed 18.
- M18 CLI: `--runs-root` ignored. Failed 5, 6, 7, 8, 9, 11, 12, 13, 14.
- M19 CLI: no fallback to prevRun's manifest. Failed 5.
- N1 lib: cellProblem's platform check removed (S3). Failed 3, 7.
- N2 lib: an empty section accepted (`css//t.html`). Failed 3.
- N3 lib: runDisplayBase ignores the root it was found under (S7). Failed 3, 5, 9.
- N4 CLI: a non-object score accepted (S4). Failed 7.
- N5 CLI: the per-entry cell check skipped (S3). Failed 7.
- N6 CLI: an empty run argument accepted (S6). Failed 7.
- N7 CLI: a tree root that is not a directory accepted (S1). Failed 7.
- N8 CLI: a `--refs` that is not a directory accepted (S1/S2). Failed 7.
- N9 CLI: the "exists in the cwd" hint dropped (S2). Failed 7.
- N10 CLI: manifest mode without `tools/wpt/refs` accepted (S1). Failed 7.
- N11 CLI: an outDir that is a file accepted (S4). Failed 7.
- N12 CLI: an unparseable manifest read as "no ref" (S7). Failed 8.
- N13 CLI: a decode error not wrapped (raw stack, exit 1) (S4). Failed 8.
- N14 CLI: out dir created before the inputs are read (S4). Failed 8.
- N15 CLI: prevRun's manifest consulted first (S5). Failed 8, 9.
- N16 CLI: `--tree-root` taken as given, not resolved against the cwd (S5). Failed 7, 9.
- N17 CLI: the run-as-path check made against the process cwd (S5). Failed 9.
- N18 CLI: a run named by id always prints as `tools/titan/runs/<id>` (S7). Failed 5, 9.
- N19 CLI: a UsageError from render not turned into exit 2. Failed 8.

Verify round (`mutations.txt`, third transcript): each mutant was applied to a FRESH MIRROR (`git archive HEAD tools/titan` + the lane's files + gate-common / gate-testkit, `node_modules` linked) under `mktemp -d`, never in W, with the local inputs set; V0 (no mutation) passes 18/18 in the mirror.

- V1 CLI: the catch-all rethrows non-UsageErrors (the old behaviour). Failed 7.
- V2 CLI: the list-name check removed. Failed 7.
- V3 CLI: a relative `--refs` under both roots accepted when the tree's dir exists. Failed 7.
- V4 CLI: the same-dir (realpath) exemption dropped, so cwd = tree root is refused. Failed 7.
- V5 CLI: the absolute-`--refs` exemption from the tree-root check dropped. Failed 7.
- V6 CLI: an absent manifest read anyway (`if (true)`). Failed 9.
- V7 CLI: the tree-root label always "this tree". Failed 7.
- V8 CLI: the tree-root label always `$TITAN_TREE_ROOT`. Failed 7.
- V9 CLI: `ownRoot` not forwarded to resolveTreeRoot. Failed 7.
- V10 lib: an id's trailing slash kept. Failed 3.

Every one of the 18 tests failed under at least one mutation. S5's third
mutant (the `dir ? … : null` guard for an unknown platform) no longer exists:
the platform is checked in prepare (N1, N5), so the guard was removed.

## DEVIATIONS FROM CONTRACT

- **Forward-use test with no plan.** review-sheets reads no plan, so there is no `--exp` to pass. Following §2 Parameters for plan-less tools, the shared CLI refuses `--exp` / `--wave` / `--no-plan` with exit 2. The forward-use test (16) instead drives a synthetic score record for a nonexistent wave 97 end to end, and asserts that `--wave 97` is refused.
- **Refs come from the manifest.** The frozen copy hard-coded one refs revision (`tools/wpt/refs/9b5435e5…/white-black-ink-font-lh-imgpad-htmlpins-rootbg-uamargin`). The shared default is each cell's manifest `browserRef.path`, which is the ref the cell was scored against, with `--refs <dir>` as an explicit override. On the wave-55 final record the two are the same file for all 16 cells in both runs (checked). G1–G4 show identical output.
- **New refusals and new text, pinned by no record:**
  - a run id that resolves nowhere is refused with exit 2 (the frozen copy drew grey tiles and wrote MISSING lines with exit 0);
  - `rowsPerSheet` must be a positive whole number (the frozen copy looped or misbehaved on 0 or non-numeric values);
  - when no ref path is known, the MISSING text reads `ref (no browserRef.path for this test in the <cur> or <prev> manifest)`;
  - (skeptic round) a non-object score, a non-cell list entry, an empty run argument, a missing tree root / refs tree / refs dir, an outDir that is a file, an unparseable manifest and an undecodable picture are all exit 2 with nothing written (the frozen copy crashed with exit 1, or drew grey tiles with exit 0);
  - (skeptic round) a capture under a run named by id prints under the runs root it was found in, as typed, not always `tools/titan/runs/<id>`. No committed record has a MISSING suffix, so no record changes; the frozen differential (G7) still matches byte for byte because it types that root as `tools/titan/runs`.
  - (verify round) a list name that is not one plain file name (`[A-Za-z0-9_-]+`) is refused with exit 2. Input that shows it: a score with key `../esc` and `review-sheets.mjs s.json ../esc p c out …` — the frozen copy writes `esc-01.png` and `esc-index.txt` beside `out/` with exit 0, and for key `a/b` crashes (exit 1) leaving an empty out dir. Real score-gate keys are plain names, so no record and no differential input is affected.
  - (verify round) a relative `--refs` that names different dirs under the tree root and under the cwd is refused (exit 2). The frozen copy has no `--refs`; no record uses it.
  - (verify round) an unforeseen failure after the checks (e.g. out-dir parent is a file: `… afile/sub`) is exit 2 with one line; the frozen copy gives a stack and exit 1.
  - (verify round) a run id typed with a trailing slash (`p/`) prints its captures as `<root>/p/sections/…` — now the same as the frozen copy (it printed `path.relative`), where the skeptic-round shared copy printed `<root>/p//sections/…`. No differential test types a trailing slash, so none depended on the old text.
  - (round 3) an unreadable manifest (EACCES, or a directory named `manifest.json`) is refused as `cannot read manifest <file>: …` instead of `cannot parse manifest <file>: …` (exit 2 either way, nothing written). The frozen copy reads no manifest at all (hard-coded refs), so no differential input and no record is affected.
- **Test file length.** `review-sheets.test.mjs` is 608 lines (573 before round 3), against §2's target of ≤300 per file (433 before the skeptic round, 548 before the verify round; the new tests and refusal cases added the rest). About 120 of those lines are the inline expected index texts and the synthetic tree builder. Splitting a helper out would create a non-test module in `tools/titan/`, a file no lane owns.

## ORCHESTRATOR REQUESTS

1. `tools/titan/code-paths.txt`: append these lines in the reader block (review-sheets reads a finished run; it is not built into a device run):
   ```
   :(exclude)tools/titan/review-sheets.mjs
   :(exclude)tools/titan/review-sheets-lib.mjs
   ```
2. `tools/titan/README.md`, one row in the shared-tools table:
   `| review-sheets.mjs (+ review-sheets-lib.mjs) | contact sheets (ref \| prev \| cur) + an index for one list (gained/lost/movers/newlyMeasured) of a score-gate JSON; exit 0 written / 2 refused | node tools/titan/review-sheets.mjs <score.json> <list> <prevRun> <curRun> <outDir> [rows] [--runs-root d] [--tree-root d] [--refs d] | replaces wave52-gate/review-sheets.mjs (frozen; called in place by final54/55-analysis.sh) |`
3. `tools/titan/fixtures/README.md`, one row:
   `| review-sheets/ | goldens.json (runs wave55-open/wave55-final for the local tier, commits [], the frozen oracle's blob, and the table of the 18 committed *-index.txt records with the score JSON + run ids that made each); nothing vendored, all synthetic PNGs are built in os.tmpdir() |`
4. The `# tests` count for `review-sheets.test.mjs` went from 16 to 18 in the skeptic round; update the three docs that stamp the suite count.
5. readout lane and plan-build `tools` table: the review-sheets step becomes
   `node tools/titan/review-sheets.mjs <G>/score-final.movers0005.json <list> <PRE> <CUR> <OUT>/sheets-<list>`.
   It takes no `--wave`: the refs come from the run's manifest, and the runs from `tools/titan/runs/` or `$TITAN_RUNS_ROOT`.
   Library alternative: call `prepare(argv)` and then `render(job)`.
   Pass `--runs-root` / `--tree-root` explicitly when the step must read a particular tree: `$TITAN_*` lose to a checkout's own `tools/titan/runs` / `tools/wpt/refs`.
   (verify2 minor 6) Exit 0 means "sheets written", not "every input found": the wave-55 caller pipes the tool through `2>&1 | tail -1 | cut -c1-140` (`final55-analysis.sh:53`), which hides MISSING rows. Until `--strict` exists, the readout step should grep `<OUT>/sheets-<list>/<list>-index.txt` for ` MISSING ` and report the count.

## FOLLOW-UPS

Each of these was left unfixed because fixing it would break byte identity with a record, or because it is out of v1:

- **Capture stem.** The stem is still the frozen copy's hand-rolled `split('/').slice(2).join('__')`, not `safe(fixtureStem())` from safe-name.mjs as red-square-census uses. Unifying could rename a capture for a test name that `safe()` rewrites. No such cell appears in any record.
- **Column label.** "re-frozen ref" is wave-52 wording (CANVAS_REV re-frozen by its L12). It is kept verbatim because all 18 records carry it.
- **MISSING exit code.** A MISSING tile still exits 0, as the frozen copy did, so an absent capture is reported only inside the index. A `--strict` (exit 1 on any MISSING) would help the readout lane decide. (The skeptic round closed the systemic cases, a missing tree root, refs dir or refs tree, which now exit 2. A single absent capture or ref is still exit 0.)
- **Sheet geometry flags.** `--tile` / `--crop` flags were proposed in the map. They are not added; nothing needs them yet, and the defaults are pinned (test 4).
- **The rewritten ref.** `wave55-gate/final/sheets-movers/movers-01.png` no longer reproduces byte for byte from any tool, because its ref PNG (css-anchor-position/anchor-position-multicol-nested-001) was rewritten on 2026-12-12. That is a refs-tree fact, not a tool fact. PNGs are compared by count and dimensions, as the contract says.
- **A tree root that lacks the refs revision (verify.md N3).** `--tree-root other` where `other/tools/wpt/refs` exists but not the revision the manifests name: every ref tile is grey and every row says `MISSING tools/wpt/refs/<rev>/…`, exit 0. This is the per-file MISSING case, closed only by the `--strict` follow-up above (or a readout that refuses any MISSING ref); a heuristic "all refs missing → refuse" was not added, because a list whose refs really are all absent is a legitimate thing to show. The index names every missing file, so the reader sees it.
- **Peak memory (verify.md N6).** Every tile is held in memory until all inputs are decoded (the "nothing written on a refusal" design of the skeptic round): 4094 cells → 358 MB RSS against the frozen copy's 150 MB (reviewer's numbers); no effect at review sizes (14–17 cells). Streaming sheet by sheet would bring it back to the frozen profile but re-open "a broken input leaves a partial out dir"; a two-pass (decode-check all, then render page by page) is the fix if a large list is ever reviewed.
- **Wrong-shaped manifest (verify.md nit).** A manifest that parses but is not `{wpt: {results: {…}}}` (`[]`, `{"wpt":5}`, `null`) reads as "no browserRef.path": the row says `MISSING ref (no browserRef.path for this test in the <cur> or <prev> manifest)`, exit 0. Left (round 3, reason corrected per verify2 minor 5): all 90 local section manifests (wave54-final, wave55-open, wave55-final) carry `wpt.results`, so "refusing could reject a real run" is NOT evidenced — the honest reason is scope: it is a new refusal rule on a shape no run has produced, the row text already names the gap, and this round takes no new work. A top-level non-object manifest is the case to refuse first if it is ever taken up.
- **The no-root display fallback.** An id that only the PROCESS cwd explains (library callers with another `cwd`) prints as the absolute dir; pinned since round 3 (test 9), behaviour unchanged. A spawned-CLI refusal in test 7 (`missing-run`) still relies on no checkout holding a run dir literally named `missing-run` (the CLI cannot take `ownRunsRoot`); every in-process case uses a scratch own runs root.
- **Wave-53/54 PNGs.** The only check is count and dimensions, from synthetic inputs (G6). Their runs (wave53-*, wave54-open, wave54-probe) are not on this machine.

## SKEPTIC ROUND

Findings in `skeptic.md`. Each one was reproduced first with the skeptic's own
command, and every one reproduced. The fixes were re-checked with the same
commands, recorded in `skeptic-repros-after.txt` (bash, with exit codes). After
the fixes: 18/18 tests locally and 16 pass + 2 skip without inputs (`# tests 18`
both ways); G1–G4 re-run by CLI, all IDENTICAL (`goldens-proof.txt`, second
block); 38/38 mutants killed; ignored-files check empty.

- S1 fixed. `prepare` refuses (exit 2, nothing written) a tree root that is not a directory, naming it and where it came from (`--tree-root …` / `$TITAN_TREE_ROOT` / `this tree`). It also refuses a `--refs` that is not a directory, and, in manifest mode, a tree root with no `tools/wpt/refs`. All four skeptic variants now exit 2; the real tree root still gives the IDENTICAL record. Tests 7 (4 cases); mutants N7, N8, N10.
- S2 fixed, keeping the documented rule. A relative `--refs` still resolves against the tree root (a gate runs from a mirror cwd, and the refs live in the tree). A `--refs` that is not a directory there is now refused before anything is drawn, and when the same relative path exists under the cwd the message says so and asks for an absolute path. (Corrected in the verify round: this line used to say "the output can no longer print MISSING for a file that exists", which was too strong — a relative `--refs` present under BOTH roots still did, verify.md N2; that case is now refused too. A per-file MISSING in manifest mode remains possible by design, see FOLLOW-UPS.) Test 7 (hint case); mutants N8, N9.
- S3 fixed. Each list entry must be a `{test, platform}` cell (lib `cellProblem`): an object, a string test of the form `<dir>/<section>/<name>`, and a platform in `PLATFORMS`. The first bad entry is named, with exit 2. `missingSections` and the `desktop` platform both exit 2. Tests 3 and 7; mutants N1, N2, N5.
- S4 fixed. A non-object score, `null` / test-less / one-segment entries and an outDir that is a file are UsageErrors from `prepare` (exit 2, no out dir). An undecodable picture or an unparseable manifest is a UsageError from `render`, naming the file. `render` now reads and decodes every input before it creates the out dir, so nothing is left behind, and `cli` turns that into exit 2. Tests 7 and 8; mutants N4, N11, N12, N13, N14, N19.
- S5 fixed. Test 9 pins curRun's manifest first: two runs scored against different refs revisions, checked by the ref tile's pixel colour, and cur's path is still shown (MISSING) when its file is gone. It also pins a relative `--tree-root` and a relative run path resolving against the given cwd, in-process with a cwd other than the process cwd. The skeptic's mutants now fail: `[job.prev, job.cur]` (N15: tests 8, 9), `--tree-root` as given (N16: 7, 9), and the run-as-path check against the process cwd (N17: 9). The `dir ? … : null` guard was removed as dead code, because prepare now rejects unknown platforms (N1/N5).
- S6 fixed. An empty run argument is refused before the cwd-relative path check (`empty run argument (an unset shell variable?)`), from any cwd. Test 7 runs that case from a cwd that is a run dir; mutant N6.
- S7 fixed, both parts. (a) A manifest that exists but does not parse is now `cannot parse manifest <file>`, exit 2; only an absent manifest falls back. (b) A run named by id prints its captures under the runs root it was found in, as typed: `tools/titan/runs` for this tree's own root, otherwise the `--runs-root` / `$TITAN_RUNS_ROOT` value. No committed record has a MISSING suffix, so no record changes. The frozen differential G7 now types `--runs-root tools/titan/runs` from the mirror root and still matches byte for byte; the test asserts it covers a MISSING capture. Tests 5, 8, 9, 13; mutants N3, N12, N18.
- S8 fixed. An `after()` hook removes the test file's `mkdtemp` root. Two full runs left 0 `review-sheets-*` dirs in `$TMPDIR`. The 67 leftover dirs from earlier runs (497 MB, all `review-sheets-XXXXXX` mkdtemp roots of this test file) were removed.

## VERIFY ROUND

Items of `verify.md` (section 5 plus its note nits). Each was reproduced first
with the reviewer's command (`skeptic-repros-after.txt`, verify-round block:
before/after). The shared `runMain()` change did NOT close N1: the failing
writes happen in the async `render`, after `runMain` has returned. Fix shape:
ONE catch-all in `cli()` around prepare + render (the old per-shape
"UsageError or rethrow" branch is gone), plus one input rule (list name) for
the one case that was a wrong exit 0, not a crash.

- N1 fixed. `cli()` now has a single catch-all handing every error to gate-common `runMain` → exit 2, usage + REFUSED for planned refusals, ONE `REFUSED — could not finish: …` line otherwise. `… afile/sub`: was exit 1 + 16-line stack, now exit 2 + 1 line. A list name must be `[A-Za-z0-9_-]+`: `a/b` (was exit 1 + stack + empty `oslash/`) and `../esc` (was exit 0, files written beside `out/`) are now refused in prepare, nothing written. Test 7 (2 refusal cases + a real launch asserting exactly one stderr line); mutants V1, V2. Documented as a difference from the frozen copy (DEVIATIONS).
- N2 fixed. A relative `--refs` that names a different dir under the cwd than under the tree root is refused as ambiguous (one condition replaces the old "hint only when the tree dir is missing" branch). Reviewer's command: was exit 0 + `MISSING myrefs/css-a/t.png`, now exit 2 naming both dirs. The S2 sentence that overclaimed is corrected. Test 7 (both-roots case; the cwd = tree-root control pins the same-dir exemption); mutants V3, V4.
- N3 deferred. Per-file MISSING with exit 0, the existing `--strict` follow-up; reasoning under FOLLOW-UPS. No behaviour change.
- N4 fixed (tests added, no code removed: all three branches are right and now pinned). Absolute `--refs` with a missing tree root accepted (test 7 control; V5). Cur's manifest file absent → prev's ref, no MISSING (test 9; V6). The `$TITAN_TREE_ROOT` / `this tree` labels asserted in refusal messages (test 7; V7, V8); to make that deterministic whether or not the checkout holds `tools/wpt/refs`, `prepare` takes an `ownRoot` option forwarded to resolveTreeRoot (V9).
- N5 fixed. `runDisplayBase` strips an id's trailing slash: `p/` now prints `r/p/sections/…` (was `r/p//sections/…`), the frozen copy's text. Test 3; mutant V10.
- N6 deferred. Memory growth is the cost of "nothing written on a refusal"; numbers and the two-pass fix under FOLLOW-UPS.
- Nit (TESTS item 7 count) fixed: it said 29 refusals, the array held 28; it now holds 33 and item 7 says so.
- Nit (wrong-shaped manifest) deferred, under FOLLOW-UPS (refusing could reject a real run; no tracked manifest schema).

After the fixes: `# tests 18` both ways — local inputs set: pass 18, fail 0, skip 0; `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`: pass 16, fail 0, skip 2 (14, 15: no gate runs). G1–G4 re-run by CLI from mktemp mirrors (third block of `goldens-proof.txt`): 3 index files and stdout IDENTICAL to the records, frozen vs shared stdout + every output file byte-equal. G5–G7 are tests 11–13, green both ways. Ignored-files check: no `!!` line; `git status --short -- 'tools/titan/results/wave5*'`: empty; forward-use grep: 2 comment hits (review-sheets.mjs:18, review-sheets-lib.mjs:17); runs-literal grep on the test: 0. 10/10 verify-round mutants killed (V0 control green). `goldens.json` and the fixtures README are unchanged.

## ROUND 3

Items of `verify2.md` (X1 serious + minors 1–6). Each reproduced first: X1 with
`camp-sim.sh` on the test file before any edit — `not ok 16`, `# tests 18 # pass 17
# fail 1`, index line `… MISSING tools/wpt/refs/r97/css-z/a.png`; the minors by
reading the code / the reviewer's mutants (R3, R5, R6 below pass 18/18 on the
pre-round files per verify2). Class closed: every test that needs a particular
tree or runs root now names it (flag for spawned CLIs, `ownRoot` /
`ownRunsRoot` for in-process `prepare`); audit of every runCli / prepare / spawn call site
in the test file: the rest already pass `--runs-root` + `--tree-root` or an
absolute `--refs`, or are refused before any root is read.

- X1 — fixed. Test 16 passes `--runs-root <r> --tree-root <t>` and blanks `$TITAN_*`. Siblings: test 7's in-process cases and test 9's `$TITAN_RUNS_ROOT` case now pass a scratch `ownRunsRoot` (new `prepare` option, forwarded to `resolveRun` as `ownRoot` and used for the `tools/titan/runs` display label), so no case depends on which runs the checkout holds. Evidence: X1-before (old test, tree with `tools/wpt/refs`) fails 16; R1 (test 16 `--tree-root` dropped, refs in tree) fails 16; R2 (CLI ignores `--tree-root`) fails 5 6 7 8 9 13 16; R9a (mirror whose own runs hold `nope` and `c`): 7 and 9 pass; R9b / R9c (those guards dropped): 7 / 9 fail. camp-sim: 18/18.
- Minor 1 (note drift "test (14)") — fixed: DEVIATIONS says test 16.
- Minor 2 (own-root label unpinned) — fixed: test 9 `viaOwn` asserts `tools/titan/runs/c`; R3 (label `XX`) fails 9; R4 (`ownRunsRoot` not forwarded) fails 9.
- Minor 3 (realpath half of the same-dir exemption) — fixed: test 7 control, `--tree-root self` (a symlink to the cwd) `--refs refs` accepted; R5 (`here !== dir`) fails 7.
- Minor 4 (no-root fallback) — fixed: test 9 `stray` (process cwd chdir'd to the runs dir, restored in `finally`) asserts the absolute dir; R6 (`: arg`) fails 9.
- Minor 5 (wording) — fixed: read and parse split, `cannot read manifest <file>` for EACCES / EISDIR; test 8 (directory in place of manifest.json); R7 (read failure says "parse") fails 8. Documented difference in DEVIATIONS (no record, no differential affected). The wrong-shaped-manifest FOLLOW-UP reason is corrected (deferral kept, now for scope, not an unevidenced risk).
- Minor 6 (readout and MISSING) — deferred to the readout lane, as written: ORCHESTRATOR REQUESTS item 5 now says to grep the index for ` MISSING `; `--strict` stays under FOLLOW-UPS.

R0 controls (mirror, no runs, with and without `tools/wpt/refs`): 16 pass + 2 skip, 0 fail. R8 was a malformed mutant (never exercised the guard) and is withdrawn in `mutations.txt`; R9a–c replace it. Recorded output unchanged: no recorded byte depends on `ownRunsRoot` (default = the old `<tools/titan>/runs`) or on the manifest read message.

Tests (final files, sha256 above):
- local inputs (`TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/review-sheets.test.mjs`): `# tests 18` pass 18 fail 0 skipped 0
- CI-like (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test …`): `# tests 18` pass 16 fail 0 skipped 2 (14, 15: no gate runs on this machine)
- campaign-like (`camp-sim.sh $CAMP "$(mktemp -u)" tools/titan/review-sheets.test.mjs`): `# tests 18` pass 18 fail 0 skipped 0
No Python in this lane (TITAN_PYTHON is irrelevant). 0 `review-sheets-*` dirs left in `$TMPDIR`.

Goldens re-run by CLI on the final file (`goldens-proof.txt`, round-3 blocks): G1–G3 index files `cmp`-IDENTICAL to the records both with the env vars and with explicit `--runs-root` / `--tree-root`; stdout IDENTICAL to `final55-analysis.out.txt:37-39`; PNG dimensions equal (924x938; none; 924x2802 ×2, 924x938). G4: frozen blob 7f34e4a7 (verified) from a mirror — stdout and every output file byte-equal. G5–G7 = tests 11–13, green in all three environments. `goldens.json` and the fixtures README unchanged (digests above).

Checks: `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: 0 `!!` lines. `git status --short -- 'tools/titan/results/wave5*'`: empty. Forward-use grep: 2 hits, both comment lines (review-sheets.mjs:18, review-sheets-lib.mjs:17). Runs-literal grep on the test's code lines: 0. No `runs` / `tools/wpt` link or file at the top of W or under `tools/`.

STATUS: COMPLETE
