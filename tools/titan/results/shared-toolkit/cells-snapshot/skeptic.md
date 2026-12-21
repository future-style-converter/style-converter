# Skeptic review — lane cells-snapshot

Reviewed 2026-12-18 on the campaign host (Darwin 27.0.0, node v22.21.0), W at
919db670 plus the lane's untracked files. Lane digests at review time match the
note (`shasum -a 256 -c` over the note's FILES block: all OK). Nothing of the
lane's was edited; every mutation ran on a copy under `mktemp -d`.

Local inputs used: `TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP`
(CAMP = `.claude/worktrees/trusting-bohr-bd6fbf`, read only).

Verdict in one line: the proofs hold and the formats are byte-equal to the
frozen copies on every input I tried, but `cells.mjs lookup` silently truncates
its table at 64 KB when stdout is a pipe with a slow reader (exit 0) — the
frozen wave-52 copy does not. That one is blocking. The rest is minor.

## Findings

### S1 — BLOCKING — `cells.mjs lookup` truncates stdout at the pipe buffer, exit 0

`cells.mjs:103` ends with `process.exit(runMain(...))`. On macOS a pipe is
written asynchronously; `process.exit()` drops what is still queued. A lookup
table over 64 KB read by anything slower than the writer loses its tail with
exit code 0. The frozen `wave52-gate/cells.mjs` never calls `process.exit`
and prints the whole table through the same pipe. Sibling lanes avoided this
on purpose (`control-check.mjs:29-30`: "the exit code is set with
process.exitCode instead of process.exit(), so a large report piped to a
reader is never truncated"; `ab-diff.mjs:119`, `adjudicate.mjs:76` likewise).
The lane's tests cannot see it: they capture with `spawnSync`, whose parent
drains concurrently, and the golden redirects to a file.

```
cd /Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
export TITAN_RUNS_ROOT=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf/tools/titan/runs
T=$(mktemp -d)
node tools/titan/cells.mjs lookup css wave54-final wave55-final > "$T/full.txt"; wc -lc < "$T/full.txt"
#   4096  422674
bash -c 'node tools/titan/cells.mjs lookup css wave54-final wave55-final | (sleep 1; wc -lc); echo "node rc=${PIPESTATUS[0]}"'
#   636   65512      node rc=0        (3 of 3 tries)
mkdir -p "$T/m/tools/titan/results/wave52-gate"; cp tools/titan/score-gate.mjs "$T/m/tools/titan/"
cp tools/titan/results/wave52-gate/cells.mjs "$T/m/tools/titan/results/wave52-gate/"; ln -s "$TITAN_RUNS_ROOT" "$T/m/tools/titan/runs"
(cd "$T/m" && node tools/titan/results/wave52-gate/cells.mjs css wave54-final wave55-final | (sleep 1; wc -lc))
#   4096  422674     (frozen copy, same pipe)
```

Also seen: `lookup css` over three runs → 560 of 4096 lines; over
wave35-webmap → 732 of 10199. A table under 64 KB (96 lines) comes through
whole. With a fast reader (`| cat`, `$(...)`, `| grep -c`) I got the full
table every time, so it is a race the host's load decides — and these tools
run while a gate loads the host. `| less` loses the tail always.
`corpus-snapshot.mjs:196` has the same line but prints one short line, and
`dump` prints at most three; only `lookup` is exposed. Not checked on Linux.

### S2 — minor — lookup terms that start with `--` are dropped; the first run becomes the terms

`positionals()` skips any `--…` token, so `lookup '--x' runA runB` looks up
the text "runa" in runB only and exits 0. The frozen copy searches for `--x`.
No test name in the current corpus contains `--` (0 of the wave55-final TSV
names), so nothing real hits this today.

```
node tools/titan/cells.mjs lookup '--webkit' a b --runs-root "$T/runs"     # runs a, b: see repro script below
# css-x/both.html|android    P 0.99      rc=0        frozen copy: prints nothing
```

### S3 — minor — an unknown flag is ignored without a word

`dump a --json out.json --tsv=out.tsv` exits 0, writes the JSON, and no TSV
exists. Likewise `--force` on cells and `--dry-run` on corpus-snapshot (which
then WRITES the snapshot). A value flag with a missing value is refused
correctly (exit 2); a misspelled value flag is caught only by accident, through
the positional count (`--sumary x` → "exactly one <run>, got 2").

### S4 — minor — missing or malformed inputs end in a stack trace (exit 1), not exit 2

Contract §2: exit 2 is "usage error, missing input or refusal".

- corpus-snapshot, note file missing → `ENOENT` stack trace, exit 1
  (`corpus-snapshot.mjs:185`). With a wrong ORDER as well, the frozen copy
  refuses with the ORDER line (exit 2); the shared tool crashes first.
- corpus-snapshot, output dir missing → stack trace, exit 1. cells
  `dump --json ok.json --tsv nodir/a.tsv` → JSON written and its line
  printed, then a stack trace, exit 1 (partial output).
- corpus-snapshot, plan whose `reverted` entry has no `withdrawnPredictions`
  → `TypeError … reading 'length'`; plan that is JSON `null`, score record
  without `movers`, review with a `null` entry → TypeError. Same as the frozen
  copy, but `mustNotMoveAfter` is guarded and its sibling is not.
- cells `dump` on a test name containing `|` → `TypeError … reading '1'`
  (`cell-rows.mjs:38`, from `key.split('|')`); a tab in a test name gives
  exit 0 and a summary that says "failing cells: 2 over 0 tests". Same as the
  frozen copies; no WPT name has either character.
- A cell-review.json that is JSON `null` is reported as "does not exist".
- `corpus-snapshot.mjs:175-176` says "the review and hashes are read only when
  needed". They are read before `buildSnapshot` runs, so a malformed review
  wins over the ORDER refusal (frozen: ORDER; shared: "cannot read …
  cell-review.json", both exit 2).

### S5 — minor — args-file paths default to the TOOL's tree while the positionals are cwd-relative

Documented in the note's CLI section, so not a surprise — but it is a path
derived from the script's location used as a silent default, and the frozen
copy read everything from the cwd. Same argv, cwd = another tree whose wave-55
plan has no `probeDecisions`:

```
shared  (no --args-root)   → wrote …  probeReverts 5      (plan, prev, gate read from W)
frozen  (cwd-relative)     → wrote …  probeReverts 0
shared  --args-root .      → byte-equal to the frozen output
```

The snapshot mixes two trees (score + note from the cwd, plan + prev + gate
from the tool's tree) and exits 0. In a single-tree checkout it cannot happen.

### S6 — minor — two proof artifacts are not what they say

- GOLDENS row 3 reports the ORDER line "IDENTICAL … (full line incl.
  '. Refusing (nothing written).\n')" against `toolkit-proofs.txt` D3b. The
  record is cut at 166 characters ("…wave55-final. Refusi"); the tool's line
  is 187. It is a prefix match, exactly like D3a, which the row labels
  correctly. The full line IS equal to the frozen copy's (my differential,
  case 11 below), so the behaviour is right; the label should be a
  projection.
- `goldens.txt:16-17`: the command is typed with
  `--json <tmp>/cells-wave54-final.json` and the output line under it reads
  `→ <tmp>/c54.json`. The tool echoes the path as typed, so that block is not
  a verbatim transcript. The claim itself holds (row 6 re-run: IDENTICAL).

### S7 — minor — behaviours the header documents that no test pins (surviving mutants)

Every mutation the note claims was killed (11 of 11 re-run). Of 30 more of my
own, 9 survived with local runs and 10 on CI:

| mutation (exact find → replace) | survives |
|---|---|
| `const k = key.toLowerCase();` → `const k = key;` (key side of "case-insensitive") | CI only — the local lookup golden kills it, and that run is next to be pruned |
| `k.replace('css/', '')` → `replaceAll` ; `test.startsWith('css/') ? test.slice(4) : test` → `test.replace('css/', '')` (both sites) | always |
| `v.label !== 'FAITHFUL'` → `v.label === 'DEGENERATE'` | always |
| `if (sc.prev !== a.base \|\| sc.cur !== a.run)` → `if (sc.cur !== a.run)` (base half of ORDER) | always |
| `typeof a[k] !== 'string' \|\| !a[k]` → `typeof a[k] !== 'string'` (empty value accepted) | always |
| `if (pos.length !== 3)` → `if (pos.length < 3)` (extra positional accepted) | always |
| `Math.abs(c.delta) < 0.005` → `<= 0.005` (boundary) | always |
| `(r.mustNotMoveAfter ?? [])` → `?? [0]` | always |

(`c.delta >= 0` → `> 0` also survives but is equivalent: Δ 0 is refused.)
No test is unable to fail; these are gaps, not dead tests.

## Checks run, with results

1. **Tests, both ways.** `node --test tools/titan/cells.test.mjs` → tests 14,
   pass 14, skipped 0; `corpus-snapshot.test.mjs` → tests 12, pass 12. With
   `env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent`:
   14 / pass 11 / skipped 3 and 12 / pass 12. Counts equal; no failure. Same
   numbers in a 36-file mirror holding only tracked inputs + lane files +
   gate-common / gate-testkit / score-gate (what CI would see).
2. **Every GOLDENS row** re-run and `cmp`'d: rows 1, 2 IDENTICAL; row 3 exit 2,
   nothing written (label: see S6); row 5 IDENTICAL (222 lines); row 6
   IDENTICAL; row 7 TSV and summary IDENTICAL to the CAMP originals, summary
   IDENTICAL to the vendored copy, sha256 6d364e19…73af, 333943 bytes; rows 4,
   8, 9, 10 pass as tests. Blob shas in the headers equal
   `git rev-parse HEAD:<path>`; the vendored wave-56 `cells.mjs.txt` is
   byte-equal to the CAMP file (hash-object 1addf147…).
   `wave55.prediction-terms.txt` equals the quoted argument of
   `final55-analysis.sh:57`; both note fixtures equal the records' `_note`.
3. **Differentials the builder did not run** (frozen copies from scratch
   mirrors, runs symlinked):
   - lookup, 11 term sets × run sets of 1–3 over wave54-final / wave55-open /
     wave55-final (reordered, repeated, regex metacharacters, leading spaces,
     empty alternative): all byte-equal (up to 4096 lines).
   - `dump --json` vs `wave55-plan/snapshot-cells.mjs` and `dump --tsv
     --summary` vs the wave-56 copy on five runs (wave54-final, wave55-open,
     wave55-final, wave35-webmap, wave56-open): file bytes and stdout equal in
     all 10.
   - corpus-snapshot vs `make-snapshot55.mjs` on 14 real-input mixes (wave 54,
     wave 55, the wave-53 and wave-55 plans under wave-54 inputs, prev v6-19,
     trailing slashes, `./…//…/..` plan spelling, the four refusals, non-ASCII
     prose): rc, file, stdout and stderr equal in all 14.
   - corpus-snapshot synthetic, 34 cases unlike wave 55 (no `probeDecisions`,
     `reverted: []`, CRLF / preamble / empty hashes, run id with regex
     characters, Δ exactly ±0.005, empty movers, empty note …): 20 equal; the
     14 that differ are all "frozen crashed, shared refuses or crashes" (S4).
   - cells synthetic, 45 comparisons on odd runs (section without manifest,
     empty results, empty run, a file under sections/, cell on one side only,
     non-ASCII and regex-special names, nested `css/`, no `css/` prefix,
     24+ / 78+ character names, negative / NaN / >1 ssim, run named with a
     space, run given as a path): 45 equal (crashes included — S4).
4. **Forward use.** `grep -nE 'wave[0-9]{2}'` on the three tool files: 14 hits,
   all comment lines. No run id, lane id or plan path in code; no `Date()`,
   no env read. `REPO_ROOT` as the args-root default is S5. The wave-55 shaped
   `reproduce` / `scorer` strings are disclosed under FOLLOW-UPS.
5. **CLI refusals** through symlinks in `$TMPDIR`: no arguments → exit 2 with
   the usage line (both tools, absolute and relative link); every value flag
   without a value → exit 2; unknown run → exit 2 naming each root searched;
   `--exp`, `--wave`, both → exit 2; missing args file / score → exit 2. The
   exceptions are S3 and S4.
6. **Write discipline.** Tools copied to a scratch tree and run with cwd = an
   empty dir: only the `--json` / `--tsv` / `--summary` / `<out.json>` paths
   appeared; copy tree and cwd unchanged (sha256 listing before / after); a
   refusal wrote nothing. `git status --short -- 'tools/titan/results/wave5*'`
   empty after everything; no file under the lane's paths, the per-wave
   folders or CAMP's wave56 folders is newer than my start marker.
7. **Would it reach CI.** `git status --short --ignored -- tools/titan | grep '^!!'`
   empty; `git check-ignore --no-index` on every lane file: none ignored; no
   symlink under either fixtures folder; no `runs/wave<digits>-` on a code
   line; the wave-56 guard's own regex (`literalRunReferences`, read from
   `campaign/wave56-corpus-run`) returns `[]` for both test files; the 18
   tracked inputs the CI tests read are tracked and clean; fixtures 48 KB each;
   `gate-testkit.test.mjs` passes with the lane's `goldens.json` (neither
   names wave56-open or wave35-webmap).
8. **Mutations** on a copy (mirror restored and `cmp`'d after each): 41
   applied, see S7.
9. **Inputs unlike wave 55**: covered under 3; findings S2, S4.
10. **Portability by reading.** JS only; no shell, no git, no `node --test`
    child, no RegExp from input, no locale-dependent sort; `isMain` realpaths
    both sides. Node 24 and Linux were not available here — not run there.

## Repro script (bash; creates its own scratch dir)

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
export TITAN_RUNS_ROOT=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf/tools/titan/runs
cd "$W" || exit 9
T=$(mktemp -d)
mk() { mkdir -p "$T/runs/$1/sections/css-x"; printf 't0\n' > "$T/runs/$1/sections/css-x/tests.list"; printf '%s' "$2" > "$T/runs/$1/sections/css-x/manifest.json"; }
mk a '{"wpt":{"results":{"css/css-x/both.html":{"browserRef":{"diffs":{"web-ref":{"ssim":0.5,"wptPass":false}}}}}}}'
mk b '{"wpt":{"results":{"css/css-x/both.html":{"browserRef":{"diffs":{"android-ref":{"ssim":0.99,"wptPass":true}}}}}}}'
mk p '{"wpt":{"results":{"css/css-x/a|b.html":{"browserRef":{"diffs":{"web-ref":{"ssim":0.99,"wptPass":true}}}}}}}'
# S2
node tools/titan/cells.mjs lookup '--webkit' a b --runs-root "$T/runs"; echo "rc=$?"
# S3
node tools/titan/cells.mjs dump a --json "$T/a.json" --tsv="$T/a.tsv" --runs-root "$T/runs"; echo "rc=$?"; ls "$T/a.tsv"
# S4
node tools/titan/corpus-snapshot.mjs tools/titan/results/wave55-gate/score-final.movers0005.json "$T/no-such-note.txt" "$T/o.json" --args tools/titan/fixtures/corpus-snapshot/wave55.args.json; echo "rc=$?"
node tools/titan/cells.mjs dump a --json "$T/ok.json" --tsv "$T/nodir/a.tsv" --runs-root "$T/runs"; echo "rc=$?"; ls "$T/ok.json"
node tools/titan/cells.mjs dump p --json "$T/p.json" --runs-root "$T/runs"; echo "rc=$?"
printf '{"probeDecisions":{"reverted":[{"lane":"L1","unit":"U"}]}}' > "$T/plan.json"
node -e 'const fs=require("fs");const a=JSON.parse(fs.readFileSync("tools/titan/fixtures/corpus-snapshot/wave55.args.json","utf8"));a.exp=process.argv[1];fs.writeFileSync(process.argv[2],JSON.stringify(a))' "$T/plan.json" "$T/args.json"
node tools/titan/corpus-snapshot.mjs tools/titan/results/wave55-gate/score-final.movers0005.json tools/titan/fixtures/corpus-snapshot/wave55.note.txt "$T/o2.json" --args "$T/args.json"; echo "rc=$?"
# S5: cwd = a second tree whose wave-55 plan has no probeDecisions
R=tools/titan/results; O="$T/other"; mkdir -p "$O/$R/wave55-plan" "$O/$R/wave55-gate/final" "$O/tools/titan/fixtures/corpus-snapshot"
cp $R/corpus-v6-20.json "$O/$R/"; cp $R/wave55-gate/score-final.movers0005.json $R/wave55-gate/build-hashes.txt "$O/$R/wave55-gate/"
cp $R/wave55-gate/final/cell-review.json "$O/$R/wave55-gate/final/"; cp tools/titan/fixtures/corpus-snapshot/wave55.* "$O/tools/titan/fixtures/corpus-snapshot/"
node -e 'const fs=require("fs");const e=JSON.parse(fs.readFileSync(process.argv[1],"utf8"));delete e.probeDecisions;fs.writeFileSync(process.argv[2],JSON.stringify(e))' $R/wave55-plan/expectations.json "$O/$R/wave55-plan/expectations.json"
cp $R/wave55-gate/make-snapshot55.mjs "$T/make-snapshot55.mjs"
cd "$O"
node "$W/tools/titan/corpus-snapshot.mjs" $R/wave55-gate/score-final.movers0005.json tools/titan/fixtures/corpus-snapshot/wave55.note.txt "$T/s.json" --args tools/titan/fixtures/corpus-snapshot/wave55.args.json | grep -o 'probeReverts [0-9]*'
DEV_SHA='0d0d3a3d+wave55 (gate tree 26cd6610)' node "$T/make-snapshot55.mjs" $R/wave55-gate/score-final.movers0005.json tools/titan/fixtures/corpus-snapshot/wave55.note.txt "$T/f.json" --date 2026-10-13 | grep -o 'probeReverts [0-9]*'
cmp "$T/s.json" "$T/f.json"
```
