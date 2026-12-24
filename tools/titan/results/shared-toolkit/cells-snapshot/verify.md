# Verify — lane cells-snapshot (closing review, 2026-12-18)

Independent re-run of the skeptic findings S1–S7 against the lane's files as
they stand (digests equal the note's FILES table: cells.mjs ca216001…,
cell-rows.mjs 34cbbcc1…, cells.test.mjs e2771cc5…, corpus-snapshot.mjs
6271e642…, corpus-snapshot.test.mjs 8f44b781…, all 11 fixture files equal).
Host: macOS Darwin 27, node v22.21.0. Nothing but this file was written in W;
scratch under `mktemp -d`; frozen copies ran only as copies in scratch mirrors;
git read-only with `GIT_OPTIONAL_LOCKS=0`.

Local inputs: `TITAN_RUNS_ROOT=<CAMP>/tools/titan/runs TITAN_TREE_ROOT=<CAMP>`.

## 1. Verdicts

| id | verdict | what I ran, what came out |
|---|---|---|
| S1 | fixed | `node tools/titan/cells.mjs lookup css wave54-final wave55-final \| (sleep 1; wc -lc)` three times: 4096 lines / 422674 bytes each, node rc 0 (was 636 / 65512). `\| (sleep 3; cat) \| cmp - full.txt` equal. The frozen wave52 copy in a scratch mirror through the same slow pipe: byte-equal to the shared table. Both CLIs end with `process.exitCode = runMain(…)`. Not hidden: putting `process.exit(runMain(…))` back in a copy fails test 19 (`slow pipe reader`) in the CI-like env. An early-closing reader (`\| head -1`) behaves like the frozen copy (rc 0, no stderr). |
| S2 | fixed | Repro: `lookup '--webkit' a b --runs-root $T/runs` → exit 2, `REFUSED — unknown flag "--webkit" … a lookup term cannot start with "--"`, no table line. A term string with a leading space (`' --both'`) still matches a name holding `--`, so nothing is unreachable. |
| S3 | fixed | Repro 1 (`dump a --json … --tsv=…`): exit 2 naming `--tsv=…`, neither a.json nor a.tsv exists. Repro 2 (`corpus-snapshot … --dry-run`): exit 2 naming `--dry-run`, o1.json not written. Pinned by cells test 18 and corpus-snapshot test 15 (removing either `rejectUnknownFlags` call in a copy fails them). Residual of the same class: N2 below. |
| S4 | fixed | Every repro command now exits 2 with one `REFUSED` line and no stack trace: missing note (`cannot read …: ENOENT`, o.json absent); unwritable `--tsv` dir (exit 2, ok.json NOT written); `a\|b.html` dumps to JSON / TSV / summary and looks up (rc 0); a tab in a name → exit 2 for `--tsv`, still allowed for `--json`; reverted entry without `withdrawnPredictions` → exit 2; plan that is JSON null → `not a JSON object`. Wrong ORDER + missing note → the ORDER line first. Wrong ORDER + a malformed cell-review.json → ORDER first from both the shared tool and the frozen copy (same line, both exit 2), so the lazy read order is real. Goldens unchanged. Leftovers: N1, N3, N4, N5 below. |
| S5 | fixed | The two-tree repro verbatim: shared `probeReverts 0`, frozen `probeReverts 0`, `cmp s.json f.json` equal. With `--args-root $W` from the other tree: `probeReverts 5` (the explicit root is honoured). From an unrelated cwd with absolute positionals and no `--args-root`: exit 2 `cannot read tools/titan/results/corpus-v6-20.json`, nothing written — it no longer reads the tool's tree. Pinned by corpus-snapshot test 17 (restoring the tool-tree default in a copy fails tests 16 and 17). |
| S6 | fixed | GOLDENS row 3 now reads PROJECTION(record prefix) for D3a and D3b. Measured: the record holds the first 168 of 270 code units of the D3a line and 166 of 187 of the D3b line (ends "… Refusi"). `bash goldens.sh.txt > $T/rerun.txt; diff $T/rerun.txt goldens.txt` differs only in the timestamp on line 1, so the transcript is verbatim; the row-6 block now shows the path as typed (`<tmp>/cells-wave54-final.json` on both lines). Cosmetic leftovers in N6. |
| S7 | fixed | Own runner on a scratch copy, whole test file, CI-like env (`env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`). Baseline in the copy: 19 (16 pass, 3 skipped) and 17 (17 pass). All 8 of the reviewer's mutations are KILLED: `const k = key` → test 15; `replaceAll('css/')` → 16; `test.replace('css/','')` → 16; `=== 'DEGENERATE'` → 13; ORDER without its base half → 14 (and 16); empty required value → 15; `pos.length < 3` → 15; `<= 0.005` → 13. |

## 2. Tests

```
cells.test.mjs            local:    # tests 19  pass 19  fail 0  skipped 0
cells.test.mjs            CI-like:  # tests 19  pass 16  fail 0  skipped 3   (the three local-run goldens, "no gate runs on this machine")
corpus-snapshot.test.mjs  local:    # tests 17  pass 17  fail 0  skipped 0
corpus-snapshot.test.mjs  CI-like:  # tests 17  pass 17  fail 0  skipped 0
```

`# tests` is equal in both environments for both files (19 and 17), exit 0 in
all four runs. They match `tests.txt` and the note.

## 3. Goldens (re-run, bytes compared with `cmp`)

| row | result |
|---|---|
| 1 corpus-v6-21.json | IDENTICAL |
| 2 corpus-v6-20.json | IDENTICAL |
| 3 D3a / D3b refusals | exit 2 both, nothing written; each record line is a prefix of the tool's line (168 / 270 and 166 / 187), as the note now says |
| 4 make-snapshot55 differential | equal in test 11 (synthetic wave 97); also equal on the real wave-55 inputs in the S5 two-tree repro |
| 5 prediction-cells.txt | IDENTICAL, 222 lines |
| 6 cells-wave54-final.json | IDENTICAL |
| 7 wave-56 TSV + summary | TSV IDENTICAL to the CAMP original (sha256 6d364e19…73af, 333943 bytes); summary IDENTICAL to the CAMP original and to the vendored copy |
| 8 wave52 cells.mjs differential | equal in test 7; also equal on the real pair (`css`, 4096 lines) |
| 9 snapshot-cells.mjs differential | equal in test 8; also equal on the real run wave55-final (JSON bytes and the stdout line) |
| 10 vendored wave-56 cells.mjs differential | equal in test 9; also equal on the real run wave54-final (TSV, summary, stdout) |

The vendored `fixtures/cells/wave56/cells.mjs.txt` and summary are byte-equal
to the CAMP originals today.

## 4. Tree hygiene

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan | grep '^!!'`: empty.
- `git status --short -- 'tools/titan/results/wave5*'`: empty; `git diff --stat HEAD -- tools/titan/results`: empty; no `wave56-*` folder in W; no `tools/titan/runs` or `tools/wpt` in W.
- No wave literal on a code line of the three tools; no `runs/wave<N>-` spelling on a test code line; goldens.json files name only wave54-final, wave55-open, wave55-final.

## 5. New findings (all minor; none blocks the lane)

Setup used below:

```
T=$(mktemp -d); mkdir -p $T/runs/a/sections/css-x; printf 't0\n' > $T/runs/a/sections/css-x/tests.list
printf '{"wpt":{"results":{"css/css-x/both.html":{"browserRef":{"diffs":{"web-ref":{"ssim":0.5,"wptPass":false}}}}}}}' > $T/runs/a/sections/css-x/manifest.json
R=tools/titan/results; FX=tools/titan/fixtures/corpus-snapshot; SC=$R/wave55-gate/score-final.movers0005.json
```

- **N1 — `cells.mjs dump` can still leave a partial output on a refusal.** The
  pre-check tests only the output's directory. When a later output is an
  existing directory or a read-only file, the earlier ones are already written.
  `mkdir $T/adir; node tools/titan/cells.mjs dump a --json $T/part.json --tsv $T/adir --runs-root $T/runs`
  → exit 2 `cannot write (EISDIR)`, and part.json exists (103 bytes), with no
  stdout line for it. Same with `--summary` pointing at a `chmod 444` file:
  the JSON and the TSV are left. The note's CLI text ("every output dir is
  checked before the first write") is literally true, but S4's "nothing
  written" holds only for a missing directory.
- **N2 — a flag that is known but not used is still eaten with exit 0** (the
  S3 class, narrower).
  `node tools/titan/cells.mjs lookup both a --json $T/lk.json --runs-root $T/runs` → table, rc 0, lk.json never written.
  `node tools/titan/cells.mjs dump a --json $T/j1.json --json $T/j2.json --runs-root $T/runs` → rc 0, only j1.json.
  `node tools/titan/corpus-snapshot.mjs $SC $FX/wave55.note.txt $T/o5.json --args $FX/wave55.args.json --args $FX/wave54.args.json` → rc 0, the second `--args` ignored.
- **N3 — the S4 fix added guards that no test pins.** On a scratch copy, CI-like
  env, each of these single replacements leaves every test green (10 of 11
  tried; only the empty-terms guard was killed):
  corpus-snapshot.mjs — `review: () => (…)` → `review: (…)` (eager; the
  "review is read lazily" claim is true in behaviour but unpinned);
  `hashesText: () => (fs.existsSync(hashesFile) ? readText(…) : '')` →
  `hashesText: () => readText(…)` (the documented "missing build-hashes.txt
  refuses as NO INSTALLED BUILD") and → eager; `if (!isObj(prev)) throw`,
  `if (!isObj(sc)) throw`, `if (!isObj(sc.totals) || !isObj(sc.sections)) throw`,
  `if (!Array.isArray(reverted)) throw`,
  `if (r.mustNotMoveAfter != null && !Array.isArray(r.mustNotMoveAfter)) throw`
  each → `if (false) throw`;
  cells.mjs — the `write()` try/catch → bare `fs.writeFileSync(file, text);`;
  cell-rows.mjs — `test.includes('\t') || test.includes('\n') || test.includes('\r')` → `test.includes('\t')`.
- **N4 — one malformed-input path still ends in a stack trace, exit 1** (as in
  the frozen copy): a null element inside a score list.
  `node -e 'const fs=require("fs");const s=JSON.parse(fs.readFileSync(process.argv[1],"utf8"));s.movers=[null];fs.writeFileSync(process.argv[2],JSON.stringify(s))' $SC $T/nullmov.json; node tools/titan/corpus-snapshot.mjs $T/nullmov.json $FX/wave55.note.txt $T/o3.json --args $FX/wave55.args.json`
  → `TypeError: Cannot read properties of null (reading 'delta')` at corpus-snapshot.mjs:153, rc 1.
- **N5 — one S4 guard changes a result the frozen copy produced, and the note
  does not list it.** A `gained` entry without a string `label`: the frozen
  copy writes the snapshot with `"k1: undefined — w"` (exit 0); the shared tool
  refuses `NO CELL REVIEW … gained["k1"] has no label` (exit 2).
  `mkdir -p $T/g2/final; printf '{"gained":{"k1":{"what":"w"},"k2":{"label":"FAITHFUL","what":"ok"}}}' > $T/g2/final/cell-review.json; cp $R/wave55-gate/build-hashes.txt $T/g2/`
  then the wave-55 args with `gate` = `$T/g2`. FOLLOW-UPS says only inputs the
  frozen copy met with a TypeError / ENOENT now refuse; this one it accepted.
  No record is affected (both goldens are IDENTICAL), and the refusal is the
  safer behaviour — it needs a line under FOLLOW-UPS, not a code change.
- **N6 — wording only.** The note's TESTS headers still say
  `cells.test.mjs (14)` and `corpus-snapshot.test.mjs (12)` while listing 19
  and 17. corpus-snapshot.test.mjs test 5 is still titled "the recorded line,
  byte for byte" and the tool header says toolkit-proofs.txt section D "pins"
  the four refusal lines, though the record holds a prefix of each. The
  unknown-flag message of cells.mjs lists `--exp, --wave` among its flags.

## 6. Bottom line

S1–S7: seven fixed, none still open. Tests 19 / 19 and 17 / 17 in both
environments. Every GOLDENS row reproduces. No ignored file, per-wave folders
untouched. Six minor new items (N1–N6), none of which changes a golden.
