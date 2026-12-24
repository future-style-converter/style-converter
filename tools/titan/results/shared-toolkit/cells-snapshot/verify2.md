# Verify 2 — lane cells-snapshot (last review round, 2026-12-18)

Independent re-run of N1–N6 from `verify.md` against the lane's files after the
second fix round. The digests of the five code files and the eleven fixture
files equal the note's FILES table (cells.mjs a04a357a…, cell-rows.mjs
34cbbcc1…, cells.test.mjs a1a30684…, corpus-snapshot.mjs f2d4b395…,
corpus-snapshot.test.mjs b4f3a8db…). Host: macOS Darwin 27, node v22.21.0.
Only this file was written in W. Scratch went to `mktemp -d` dirs and the
session scratchpad. Frozen copies ran only as copies in a scratch mirror.
Mutations were applied to a mirror copy, never in place. Git was read-only
with `GIT_OPTIONAL_LOCKS=0`.

Local inputs: `TITAN_RUNS_ROOT=<CAMP>/tools/titan/runs TITAN_TREE_ROOT=<CAMP>`.

## 1. Verdicts

| id | verdict | what I ran, what came out |
|---|---|---|
| N1 | fixed | The repro verbatim: `dump a --json $T/part.json --tsv $T/adir` → exit 2, `--tsv …/adir: exists and is not a regular file`, part.json absent. `--summary` on a `chmod 444` file → exit 2 `exists and is not writable`, neither the JSON nor the TSV written. A missing directory → exit 2, nothing written. A good dump and an overwrite of an existing regular file still exit 0. Not hidden: in a mirror, each of these makes cells test 18 fail — the `isFile` check off, the `W_OK` check off, the directory check off, the whole check removed, the check limited to `--json`, to all but `--summary`, to all but `--tsv`, and a JSON write moved ahead of the checks. |
| N2 | fixed | The three repros verbatim: `lookup both a --json $T/lk.json` → exit 2 `unknown flag "--json" (flags: --runs-root; …)`; `dump a --json j1 --json j2` → exit 2 `--json given twice`, neither file written; corpus-snapshot with two `--args` → exit 2 `--args given twice`, o5.json absent. Mirror mutations: repeat check off (both tools), per-subcommand flag list replaced by the union, unknown-flag check off — each fails cells test 18 or corpus-snapshot test 15. |
| N3 | fixed | The guards the first review found unpinned are now either gone (`grep` finds no `isObj(prev)`, `isObj(sc)`, `isObj(exp)`, list checks or `write()` wrapper) or pinned. My own 40 mirror mutations in the CI-like env: 39 killed, among them every N3 survivor that still exists — review read eagerly, hashes read eagerly, hashes without the `existsSync` branch, note read eagerly, `!isObj(review)` off, the label check off, `\t` / `\n` / `\r` each dropped from `tsvUnsafeKey`. The one survivor is not a guard (minor 2 below). The deletion leaves a small residue the note words too strongly (minor 1). |
| N4 | fixed | The repro verbatim (`movers = [null]`): one line `REFUSED — could not finish: TypeError: Cannot read properties of null (reading 'delta') …`, exit 2, o3.json absent. Pinned: replacing `runMain(main, …)` with a bare `main(…)` in a mirror fails corpus-snapshot tests 1, 9, 15, 16 and 17. A fuzz of 400 random argument mixes per tool gave exit 2 every time, never exit 1, never a stack line, exactly one message line each. |
| N5 | deferred-acceptably | No code change, as the finding asked. FOLLOW-UPS now lists it with the input that shows it (`{"gained":{"k1":{"what":"w"}}}` → frozen copy writes `"k1: undefined — w"` with exit 0, shared tool refuses `NO CELL REVIEW … gained["k1"] has no label`, exit 2). Repro re-run: exit 2, o6.json absent. The reason holds: publishing the word "undefined" as a review label is worse than refusing, and no record is affected (both snapshot goldens are IDENTICAL; the differential uses labelled entries). The refusal is pinned by a case in test 16. |
| N6 | fixed | TESTS headers read `(19)` and `(17)`. Test 5 is titled "the full line (toolkit-proofs.txt D3b holds its prefix)". The tool header and the `SnapshotRefusal` comment say the record holds a prefix. The unknown-flag message lists only the subcommand's own flags (no `--exp`, `--wave`). Small wording leftovers are in minor 8. |

S1–S7 did not regress: the slow-pipe table is 4096 lines / 422674 bytes both
ways, `lookup '--webkit' a b` exits 2, the D3a / D3b record lines are still
prefixes (168 of 270 and 166 of 187 characters), and from an unrelated cwd
without `--args-root` the tool refuses with `cannot read tools/titan/results/corpus-v6-20.json`.

## 2. Tests

```
cells.test.mjs            local:    # tests 19  pass 19  fail 0  skipped 0
cells.test.mjs            CI-like:  # tests 19  pass 16  fail 0  skipped 3   (the three local-run goldens)
corpus-snapshot.test.mjs  local:    # tests 17  pass 17  fail 0  skipped 0
corpus-snapshot.test.mjs  CI-like:  # tests 17  pass 17  fail 0  skipped 0
```

`# tests` is equal in both environments for both files (19 and 17), exit 0 in
all four runs. CI-like means
`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`.

Three more runs:

- A tracked-only tree (`git archive HEAD tools/titan` into a temp dir, plus the
  lane's files and the two shared helpers), run from cwd `/` in the CI-like
  env: 19 (16 pass, 3 skipped) and 17 (17 pass). So no test depends on an
  untracked or ignored file. Every per-wave file the tests read is tracked.
- The same tree with the local runs given through the env var: 19 of 19 pass.
- A runs root that holds another gate run but none of the lane's: tests 12, 13
  and 14 FAIL (they do not skip), as the three-state rule requires.

## 3. Goldens (re-run, bytes compared with `cmp`)

`bash goldens.sh.txt` differs from `goldens.txt` only in the timestamp on
line 1 (7 IDENTICAL, 0 DIFFERENT). Independently:

| row | result |
|---|---|
| 1 corpus-v6-21.json | IDENTICAL |
| 2 corpus-v6-20.json | IDENTICAL |
| 3 D3a / D3b refusals | exit 2 both, nothing written; each record line is a prefix of the tool's line (168 / 270 and 166 / 187) |
| 4 make-snapshot55 differential | equal in test 11; also equal on the real wave-55 inputs (frozen copy in a mirror with `--date 2026-10-13` and `DEV_SHA`: snapshot bytes equal to the record and to the shared tool, stdout equal) |
| 5 prediction-cells.txt | IDENTICAL, 222 lines |
| 6 cells-wave54-final.json | IDENTICAL |
| 7 wave-56 TSV + summary | TSV IDENTICAL to the CAMP original (sha256 6d364e19…73af, 333943 bytes); summary IDENTICAL to the CAMP original and to the vendored copy |
| 8 wave52 cells.mjs differential | equal in test 7; also equal on the real pair for `css` (4096 lines) and for the wave-55 prediction terms |
| 9 snapshot-cells.mjs differential | equal in test 8; also JSON bytes equal on wave54-final, wave55-open and wave55-final |
| 10 vendored wave-56 cells.mjs differential | equal in test 9; also TSV, summary and stdout equal on wave54-final, wave55-open and wave55-final |

Provenance checks: the three frozen blob shas in the note equal
`git rev-parse HEAD:<path>`; the vendored `cells.mjs.txt` has git hash-object
1addf147… and is byte-equal to the CAMP original today. The back-filled args
and notes equal the fields of the two records they were read from, as the
fixture README says.

## 4. Tree hygiene

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: empty.
- `git status --short -- 'tools/titan/results/wave5*'`: empty. No tracked file
  is modified anywhere (`git status --short | grep -v '^??'` empty). No
  `wave56-*` folder, no `tools/titan/runs`, no `tools/wpt` in W.
- A combined run of both test files left no file in W newer than a marker
  taken just before it, and nothing changed under the CAMP run dirs or
  `wave56-plan/`.
- No wave literal on a code line of the three tools. The wave-56 guard itself
  (`literalRunReferences`, read with `git show` from
  `campaign/wave56-corpus-run`) returns no hit on the two test files or the
  three tools. Both `goldens.json` files name only wave54-final, wave55-open,
  wave55-final. No symlink under the two fixture folders.
- `gate-testkit.test.mjs` (the guard over every `goldens.json`) passes with
  the local runs present: 8 of 8.

## 5. Fresh-eyes read of this round's changes

Nothing serious found. What I ran beyond the repros:

- 40 mirror mutations of my own on the three tools (CI-like env, whole test
  file each): 39 killed.
- An early-closing reader on the 422 KB table (`| head -1`, `| (sleep 1; head -1)`,
  `| true`): node exit 0, empty stderr, each time.
- A fuzz of 800 random argument mixes over both CLIs: exit 2 each, one message
  line, no stack, nothing left in the output dir.
- Wrong-shaped inputs to corpus-snapshot: null previous snapshot, array score,
  score without totals, output that is a directory, note that is a directory,
  missing / non-JSON / array args file, `--args-root` without a value or
  pointing nowhere. Each exits 2 with one message and writes nothing.

Not verified here: node 24 and Linux. This machine has node v22.21.0 only.
Nothing in the two test files asserts on a node-version-specific message, and
the tracked-only run above covers the "depth-1 clone, no runs" part.

### Minor items (none blocks the lane)

Setup for the cells commands: `$T/runs/a` is the one-cell run from
`verify.md` §5. `SC` and `FX` as there.

1. **The deleted guards were not all redundant, and the note says they were.**
   runMain only helps where a TypeError is thrown. Three shapes throw nothing,
   so the snapshot is written with exit 0, exactly as the frozen copy did:
   a previous snapshot that is `[]` (the six carried-over keys `wptRef`,
   `bucket`, `passThreshold`, `criterion`, `sampling`, `canvasBoundary` are
   dropped); a revert whose `withdrawnPredictions` or `mustNotMoveAfter` is a
   string (its character count is published: `"abcdef"` → "6 predictions
   withdrawn"); a score whose `totals` is not an object. The CLI text "it fails
   where the frozen copy failed (a TypeError)" should say "fails or passes as
   the frozen copy did". No real wave produces these files.
2. **`(r.mustNotMoveAfter ?? [])` is unpinned.** Replacing it with
   `r.mustNotMoveAfter.length` leaves all 17 tests green: every revert in the
   wave-54 and wave-55 plans and in the wave-97 fixture carries the key.
3. **`lookup '|' a` prints an empty table with exit 0.** The code comment says
   empty terms are refused; the check is `terms.trim()`, so terms made only of
   separators pass it and match nothing.
4. **Two outputs given the same path: exit 0, the last write wins.**
   `dump a --json $T/same.out --tsv $T/same.out` leaves the TSV in the file
   while stdout says the JSON went there.
5. **Device outputs are treated unevenly.** `--json /dev/null` is refused
   ("exists and is not a regular file"); `--tsv /dev/stdout` is accepted when
   stdout is a file or pipe and would be refused on a terminal.
6. **A dangling symlink as a later output still leaves the earlier ones.**
   `dump a --json $T/pw.json --tsv $T/dangling.tsv` (link to a missing dir) →
   exit 2 through runMain, pw.json left. This is the residue FOLLOW-UPS already
   names for a full disk; the symlink is a second way to reach it.
7. **A JSON parse refusal can span several stderr lines.** `readJson` prints
   `e.message` whole, and V8 quotes short sources in it:
   `printf 'see\nnote\n' > $T/short.txt; corpus-snapshot.mjs $SC $FX/wave55.note.txt $T/o.json --args $T/short.txt`
   → exit 2, the REFUSED message on three lines. runMain's own catch-all takes
   the first line only; this path does not.
8. **Wording.** The `dump` unknown-flag message ends with the lookup hint
   ("a lookup term cannot start with "--""). The note's header paragraph has
   two "Last worked" sentences. corpus-snapshot test 16 is still titled
   "(skeptic)" though it now holds the verify-round cases.
9. **`date` accepts impossible dates.** `"2026-13-45"` passes the shape check
   and is published. Older than this round.
10. **corpus-snapshot does not notice an output path equal to an input path.**
    Giving the score file as `<out.json>` overwrites it, exit 0. Older than
    this round.

## 6. Bottom line

N1, N2, N3, N4, N6 fixed; N5 deferred with a reason that holds; none still
open. Tests 19 / 19 and 17 / 17 in both environments. Every GOLDENS row
reproduces. No ignored file, per-wave folders untouched, no tracked file
modified. No new blocking or major problem; ten minor items above.
