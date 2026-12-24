# Verify 2 — lane review-sheets (close-out of the second fix round)

Run 2026-12-18, W HEAD 919db670, node v22.21.0. Lane files as verified
(sha256, all five equal to the note's FILES block):

```
0a79aeafab040210…  tools/titan/review-sheets.mjs        (295 lines)
b17b2ab8abff86fb…  tools/titan/review-sheets-lib.mjs    (175 lines)
62206d5adbb21e9a…  tools/titan/review-sheets.test.mjs   (573 lines)
c5167d8fb60efce6…  tools/titan/fixtures/review-sheets/README.md
1a22a1590c8472e7…  tools/titan/fixtures/review-sheets/goldens.json
```

Nothing of the lane's was edited. Scratch only under `mktemp -d`. Mutants ran
in a mirror (`git archive HEAD tools/titan` + the lane's files + gate-common /
gate-testkit, `node_modules` linked), never in W; the mirror's files were
restored from a pristine copy after each mutant and their digests re-checked.

## 1. Items of verify.md — verdicts

| id | verdict | what I ran and saw |
|---|---|---|
| N1 | fixed | `… s.json gained p c afile/sub --runs-root r --refs $T/refs` (afile is a file): exit 2, ONE stderr line `REFUSED — could not finish: Error: ENOTDIR: …`, no stack; `TITAN_DEBUG=1` adds the stack, still exit 2. Unwritable parent (`ro/sub`, mode 555): exit 2, one line (EACCES). Key `a/b`: exit 2 `list name "a/b" is not a plain file name`, no `oslash/`. Key `../esc`: exit 2, no `esc-01.png` / `esc-index.txt` beside `out2/`, no `out2/`. Control (`gained`): exit 0, sheet + index. Also exit 2 with one line: sharp not installed, an existing read-only out dir, a directory where the index file goes. Mutants "catch-all rethrows" and "list-name check removed" fail test 7; "catch-all returns 0 for an unplanned error" fails test 7. |
| N2 | fixed | The reviewer's command (`myrefs` under the cwd and under `$TITAN_TREE_ROOT`): exit 2, message names both dirs, no `o/`. Same with `--refs ./myrefs`. Not over-refusing: cwd = tree root (`--tree-root .`) exit 0; a symlinked tree root that is the cwd exit 0; absolute `--refs` exit 0; a FILE of that name under the cwd exit 0. Mutants "both roots accepted" and "same-dir exemption dropped" fail test 7. The overclaiming sentence in the note's S2 line is corrected. |
| N3 | deferred-acceptably | Unchanged, as the note says: `--tree-root other` (has `tools/wpt/refs`, lacks the revision) on the real wave-55 runs → exit 0, 14 of 14 rows `MISSING tools/wpt/refs/9b5435e5…`. Recorded under FOLLOW-UPS with the `--strict` item. The reason holds: the tool has no verdict, exit 0 means "sheets written", the frozen copy does the same, and the index names every missing file. See minor item 6 for what the readout lane should know. |
| N4 | fixed | All three branches are now pinned. In the mirror: "absolute-`--refs` exemption dropped" fails 7; "absent manifest read anyway" fails 9; label always `this tree` fails 7; label always `$TITAN_TREE_ROOT` fails 7; `ownRoot` not forwarded fails 7. |
| N5 | fixed | `p/ c/ --runs-root r2` → `MISSING r2/p/sections/…`, no `//`; `p//` too. Against the frozen blob 7f34e4a7 in a scratch mirror with the same ids: both print `tools/titan/runs/p/sections/…`. Mutant "trailing slash kept" fails test 3. |
| N6 | deferred-acceptably | Re-measured on the 4094-cell `movers` list of `wave55-gate/score-final.json`: exit 0, 683 sheets + index, 0 MISSING, 321 MB peak RSS, 60 s. Works; the growth is the stated cost of "nothing written on a refusal". Recorded under FOLLOW-UPS with the two-pass fix. Review lists are 14–17 cells. |
| nit: "29 usage refusals" | fixed | The `cases` array of test 7 holds 33 entries; TESTS item 7 says 33. |
| nit: wrong-shaped manifest | deferred-acceptably | Still exit 0 with `MISSING ref (no browserRef.path …)` for `[]`, `{"wpt":5}`, `null`, `{}`, `"str"`, a non-string path. Recorded under FOLLOW-UPS. No real run produces one: all 90 section manifests of wave54-final, wave55-open and wave55-final carry `wpt.results` (see minor item 5 on the stated reason). |

## 2. Tests

```
TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP node --test tools/titan/review-sheets.test.mjs
# tests 18   # pass 18   # fail 0   # skipped 0

env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent node --test tools/titan/review-sheets.test.mjs
# tests 18   # pass 16   # fail 0   # skipped 2   (14 and 15: "no gate runs on this machine")
```

`# tests` is equal (18). 18 top-level `test(` calls, no `describe`, no
subtests, no `node --test` spawn. `review-sheets-*` dirs in `os.tmpdir()`:
0 before, 0 after both runs. Wave 56's `literalRunReferences` (read from
`campaign/wave56-corpus-run`): 0 hits on the test file. `grep -nE 'wave[0-9]{2}'`
on the two tool files: 2 hits, both comment lines (:18, :17).

## 3. Goldens (re-run by CLI, cwd = a mktemp dir; frozen copy from a mktemp mirror)

| row | result |
|---|---|
| G1–G3 | `gained` / `lost` / `movers` index files `cmp`-identical to the records (6b8f03af, 6a822b67, cd5838f8); stdout `cmp`-identical to `final55-analysis.out.txt:37-39`. PNGs: same names and dimensions as the record (924x938; none; 924x2802, 924x2802, 924x938). 3 of 4 byte-equal; `movers-01.png` differs (the rewritten ref, as the note says). |
| G4 | frozen blob 7f34e4a7 (hash-object checked) from a mirror, same argv: stdout and all 7 output files byte-equal to the shared CLI's. |
| G5, G6, G7 | tests 11, 12, 13 pass in both modes. `goldens.json`: 18 records, sha256 + byte length all match, none has MISSING, set-equal to the 18 tracked `*-index.txt`; `runs` = wave55-open, wave55-final; `commits` = []. |

## 4. Ignored files, per-wave folders, tracked files

`GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: no `!!`
line. `git status --short -- 'tools/titan/results/wave5*'`: empty. No tracked
file is modified anywhere (every status line is `??` under `tools/titan/`).
No `wave56-*` folder, no `tools/titan/runs`, no `tools/wpt` in W.

## 5. New findings

### SERIOUS (1)

- **X1 — test 16 (forward use) is red in any checkout that holds
  `tools/wpt/refs`, i.e. in the campaign tree.** The test gives the tree root
  only through `$TITAN_TREE_ROOT` and passes no `--tree-root`. By contract the
  env var is a fallback: `resolveTreeRoot` prefers "this tree when it has the
  refs". W and CI have no `tools/wpt/refs`, so the env var is used and the test
  is green; in a tree with refs the tool reads that tree, the synthetic ref
  `tools/wpt/refs/r97/css-z/a.png` is not there, and the index gains a MISSING
  suffix the test does not expect. The tool is right; the test is
  tree-dependent. `# tests` stays 18. Not introduced by this round (the test
  predates it), but nobody had run the file in a tree with refs.

  ```
  cd $W && m=$(mktemp -d) && GIT_OPTIONAL_LOCKS=0 git archive HEAD tools/titan | tar -x -C "$m" \
   && cp tools/titan/gate-common.mjs tools/titan/gate-testkit.mjs tools/titan/review-sheets.mjs \
         tools/titan/review-sheets-lib.mjs tools/titan/review-sheets.test.mjs "$m/tools/titan/" \
   && mkdir -p "$m/tools/titan/fixtures/review-sheets" "$m/tools/wpt/refs" \
   && cp tools/titan/fixtures/review-sheets/* "$m/tools/titan/fixtures/review-sheets/" \
   && cp package.json "$m/" && ln -s "$PWD/node_modules" "$m/node_modules" \
   && (cd "$m" && env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT node --test tools/titan/review-sheets.test.mjs 2>&1 \
        | grep -E '^(not ok|# (tests|pass|fail))'); rm -rf "$m"
  → not ok 16 - forward use: a wave that does not exist (97) …   # tests 18  # pass 15  # fail 1
     + 'gained-01 row 1: css/css-z/a.html [android] 0.94 → 0.99 MISSING tools/wpt/refs/r97/css-z/a.png\n'
  ```

  With the mirror's `tools/titan/runs` and `tools/wpt/refs` linked to the
  campaign tree's (the full campaign layout): 17 pass, 1 fail (16), 0 skipped.
  Confirmed cause: in a scratch copy of the test, adding
  `'--tree-root', path.join(root, 't')` to that one `runCli` call gives 18/18
  in the same layout. That one-argument change (or building the synthetic refs
  where no real tree can shadow them) is the fix; the other 17 tests already
  pass explicit roots or `ownRoot`.

### MINOR (6)

1. **Note drift.** DEVIATIONS, "Forward-use test with no plan": "The
   forward-use test (14)" — it is test 16 since the skeptic round.
2. **Unpinned: the own-root label.** `[path.join(TITAN_DIR, 'runs'), 'tools/titan/runs']`
   → label `'XX'`: 18/18 still pass. No test finds a run under the tree's own
   `tools/titan/runs` (W has none; test 13 types `--runs-root tools/titan/runs`).
   Only affects a MISSING suffix.
3. **Unpinned: the realpath half of N2's same-dir exemption.**
   `realOrNull(here) !== realOrNull(dir)` → `here !== dir`: 18/18 pass (the
   control uses `--tree-root .`, where the plain paths are already equal). By
   hand a symlinked tree root equal to the cwd is accepted today.
4. **Unpinned: the "no root explains the match" fallback** (`… : dir` →
   `… : arg`): 18/18 pass. Reachable only by a library caller whose `cwd`
   differs from the process cwd.
5. **Wording.** An unreadable manifest (mode 000) or a directory in its place
   is reported as `cannot parse manifest <file>: EACCES …` — right exit (2),
   nothing written, but it is a read failure, not a parse failure. And the
   FOLLOW-UPS reason for the wrong-shaped manifest ("refusing could reject a
   real run") is unevidenced for a top-level `[]` / `null` / string: none of
   the 90 local section manifests has that shape. Deferral still fine.
6. **For the readout lane (N3).** The wave-55 caller pipes this tool through
   `2>&1 | tail -1 | cut -c1-140` (`final55-analysis.sh:53`), so a run that
   greys a whole column still reads `14 cells → 3 sheet(s) in …` in the
   readout; the MISSING rows are only in the index. Until `--strict` exists,
   a readout step should grep the index for ` MISSING `.

Checked and clean (not items): refusals keep `usage + REFUSED` as the last
stderr line; a zero-byte / unreadable / directory capture is exit 2 with
nothing written; `--refs=dir` is an unknown flag; a symlinked launch with
arguments runs; older core mutants (0 score printed as `—`, grey value,
resize position, prev manifest first, no prev fallback, mkdir before reading,
prev/cur columns swapped, MISSING computed from the ref only) all still fail
CI tests (5, 8, 9, 13).
