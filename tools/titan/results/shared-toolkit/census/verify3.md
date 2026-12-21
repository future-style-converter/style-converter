# Lane census — closing verification, round 3

Run 2026-12-18, node v22.21.0, macOS (case-insensitive APFS). Everything
below was executed by the reviewer; nothing is taken from the lane note. No
lane file and no tracked file was edited: the owned-file digests equal the
note's `FILES` table before and after (`a706b452…`, `688a1f86…`,
`560cb4a0…`, `8da8924a…`, and the four fixture files). Scratch lived under
one `mktemp -d` dir; mutants were applied to mirror copies only (mirror files
`cmp`-equal to `W` afterwards).

```
W=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/shared-gate-toolkit
CAMP=/Users/dranak/Documents/Projects/Style-Converter/.claude/worktrees/trusting-bohr-bd6fbf
```

## 1. The five items

| id | verdict | what was run, and what it showed |
|---|---|---|
| (1) N1 | fixed | The repro (30 wave55-final manifests, no pictures, `--tree-root $CAMP`): exit 2, stdout 0 bytes, `none of 4096 scored cell(s) has a readable capture … nothing was judged`. Siblings: with `--json`, exit 2 and no file written; `--section CSS2` of a run where only another section has pictures: exit 2 (`none of 141`); one section's web pictures put back: exit 0, the record on stdout plus ONE stderr line (`4064 scored cell(s) had no readable capture`). Byte identity kept: G1 / G2 `cmp` identical, differential 14 green. Four mutants of the new branch (only without `--section`; only above 6 cells; also when one capture is left; only web captures counted) all fail test 20 (two also 12). |
| (2) N2 | fixed | The repro prints `OK   b:1 r css-a/u web …`, `cells 1 · OK 1 · FAIL 0`, exit 0. Real run: `checkRun` accepts wave35-webmap (10,199 loadRun cells); a 10,200-row table built from loadRun's own cells plus the `diffs: null` test as `unscored` gives `OK 10200 · FAIL 0`. Own parity probe, 34 result shapes, each in a run with a `.DS_Store`: every shape loadRun reads as "no cell" by null / absent (browserRef, diffs, platform diff, at each level) gives the same cell set in loadRun, red-square `--json`, frame-ink `compared` and doc-audit. What is still refused beyond loadRun is what the note names: a value of the wrong TYPE (array / number / string / `false` / `0`; inject-wpt-block.mjs:2313-2328 writes an object or `null`, never those), a result `null` (loadRun throws too), and for red-square a scored result without `browserRef.path`. Three mutants (non-platform key type-checked; null refused but other falsy accepted; a diffs array accepted) fail 21 / 25 / doc-audit 12. |
| (3) N3 | fixed | The repro (`red-square wave35-webmap`) gets past `.DS_Store` and stops for another reason, which was checked independently: 34 of that run's 10,199 scored cells name a ref file that is not in the tree (own count: `{ scored: 10199, noref: 34, nopath: 0 }`). frame-ink reads the same run (1316 compared). Siblings on a synthetic run: `Thumbs.db`, a plain file named like a section, a dangling link — skipped, same record; `--section` naming the stray file — exit 2 `no such section`; a section that is a symlink to a real dir — read; `sections/` holding only stray files — exit 2 `no section to read`. A section DIRECTORY without a manifest stays refused (wave56-open, the stalled partial); score-gate.mjs:108 itself lists such a section under `missingSections`, so this is not a run the scorer scores cleanly. Mutants "only dotfiles skipped" and "empty-after-filter accepted" fail 25 / 20 / doc-audit 12. |
| (4) N4 | fixed | camp-sim green (below). Every CLI call in both test files was read: each passes `--runs-root` / `--tree-root`, or runs a copy (`cliCopy`, `toolCopy`), or calls `prepare` / `main` with `ownRoot`. Harder trees: (a) the camp-sim mirror with 24 hostile runs planted in its own `tools/titan/runs` under every id the tests use (`nope`, `two`, `cur`, `shapes`, `synth-final`, `wave54-open`, …) AND `TITAN_RUNS_ROOT` / `TITAN_TREE_ROOT` pointing at a second hostile tree: 39 / 39 pass; (b) a CI-like mirror with its own `tools/wpt/refs` and planted runs: reverting each isolation turns its test red (`ownRuns` → 8; tree-root `ownRoot` → 18; test-side `ownRoot` of 18 → 18; doc-audit `ownRoot`, code or test side → doc-audit 8 once all three "absent" runs are planted). |
| (5) N5 | fixed | The repro shape (`browserRef.path` = `elsewhere/t1.png`, `--json <tree>/elsewhere/t1.png`): exit 2 `a ref this run reads`, every input's sha256 unchanged. Siblings, all exit 2 with inputs unchanged: dotted spelling; an ABSOLUTE manifest ref path; a ref above the tree root (`../outside-tree/t3.png`); a ref reached through a symlinked dir, by the link spelling and by the real spelling; a ref that is a file symlink (the link itself); a ref only an unscored result names (censusRun does decode it). A sibling path in the same dir is allowed. One sibling is NOT covered — see M1 below (minor: no real input has it). |

## 2. Tests — three environments

Both files in one runner (`cell-census.test.mjs` = tests 1-25,
`doc-audit.test.mjs` = 26-39):

```
1 local inputs   TITAN_RUNS_ROOT=$CAMP/tools/titan/runs TITAN_TREE_ROOT=$CAMP   # tests 39  # pass 39  # fail 0  # skipped 0
2 CI-like        env -u TITAN_RUNS_ROOT -u TITAN_TREE_ROOT TITAN_PYTHON=/nonexistent   # tests 39  # pass 36  # fail 0  # skipped 3   (16, 17, doc-audit 10: no gate runs)
3 campaign-like  camp-sim.sh $CAMP <tmp> tools/titan/cell-census.test.mjs tools/titan/doc-audit.test.mjs   # tests 39  # pass 39  # fail 0  # skipped 0
```

`# tests` equal in all three (39 = 25 + 14; 25 and 14 top-level `test(`
registrations, no `describe`, no dynamic registration). Four more CI-like
runs: same figures. In environment 3 the two tests that were red before
(cell-census 18, doc-audit 8) are `ok`.

## 3. Goldens

| row | result |
|---|---|
| G1 | `cmp` identical to `wave54-gate/final/red-square-census.txt`, exit 0, stderr 0 bytes (`138ba082ed45be1e…`) |
| G2 | `cmp` identical to `wave55-gate/final/red-square-census.txt`, exit 0, stderr 0 bytes (`1bc2bf1943255a58…`) |
| G3, G4 | tests 14 and 15 `ok` in all three environments |
| G5 | frozen wave-52 copy (`git show HEAD:…` into a mirror, blob `3385ad1a…`) vs shared on wave55-final: stdout and `--json` `cmp` identical, both exit 1, shared stderr 0 bytes; stdout `6c35c66b0a7a3a7c…`, json `62b7674e9f074e13…`; equals `frame-ink.wave55-final.stdout.txt` |
| G7 | exit 2 (three runs absent); stdout `cmp` = `doc-audit.cells.local.stdout.txt`; the 141 `wave54-final` rows `cmp` = the record's (record sha256 `5f0916814d7d…`) |
| G8, G9 | doc-audit 8 and 9 `ok` in all three environments |
| G6, G10 | NOT REPRODUCIBLE as stated (nothing to run) |

Frozen blob shas match the note (`3385ad1a…`, `026f2954…`, `1aa6646e…`).

## 4. Tree state

- `GIT_OPTIONAL_LOCKS=0 git status --short --ignored -- tools/titan`: no `!!` line.
- `git status --short -- 'tools/titan/results/wave5*'`: empty. No `wave56-*` path in `W`.
- No tracked file modified anywhere (`git status --short | grep -v '^??'` empty).
- `git status --short | grep -v '^?? tools/titan'`: empty. No symlink at the
  top of `W`, under `tools/`, or under `fixtures/census`; no `tools/wpt`, no
  `tools/titan/runs` in `W`.
- No wave literal on a code line of either tool; no gate-run literal on a test
  code line; 294 and 254 lines.

## 5. Mutants of the round-3 code (mirror copies)

23 mutants of my own choosing, whole two-file suite each time, `# tests 39`
for every one, file restored and sha256-verified after each.

Killed (19): the four N1 mutants above (20; 12); N2 ×3 (21, 25, doc-audit 12);
N3 "only dotfiles skipped" (25, doc-audit 12) and "stray-only `sections/`
accepted" (20, doc-audit 12); N5 "entry compared by basename too" (22), "ref
guard off for red-square" (22), "symlinked section dir not guarded" (22);
"doc-audit skips checkRun" (doc-audit 12), "frame-ink skips checkRun" (20,
21); camp tier: `ownRuns` ignored (8), tree-root `ownRoot` ignored (18),
test 18 without `ownRoot` (18), doc-audit `ownRoot` ignored in code or in
the test (doc-audit 8, with all three runs planted).

Survived (4) — none is the census verdict; each is a spelling or shape branch
of the `--json` ref guard or of the stray-entry skip, and the tool's own
behaviour on that branch was checked right by a direct run (section 1):

- `refFiles … path.resolve(treeRoot, p)` → `path.join(treeRoot, p)` (an
  absolute manifest ref path would go unguarded) — no test has an absolute
  `browserRef.path`.
- `refs.push` only for scored results — no test guards the ref of an
  unscored result.
- `sameEntry`: parent dir compared by string instead of identity — test 22
  re-cases the file name only, never reaches the ref through another
  spelling of its DIRECTORY.
- `isDirAt` by `lstat` (a symlinked section dir skipped by `checkRun`) — the
  `odd` run of test 22 still has one real section, so it is still judged.

(Two more survive on the CI tier by construction and die on the camp tier:
the two `ownRoot` rows, as the note says.)

The refusal as a whole is pinned: removed, resolved against the wrong root,
no refs returned, and (on this volume) identity by string all fail test 22.

## 6. New findings

No blocking or major finding.

Minor (8):

- **M1 — `--json` onto the TARGET of an input that is a file symlink replaces
  that input.** A capture, a manifest or a ref (under `--refs` or under
  `tools/wpt/refs`) that is a symlink to a file outside the guarded dirs:
  `--json <that file>` is exit 0 in both modes and the file now holds JSON
  (the guard compares directories and, for manifest refs, the link's own
  entry). The residual sibling of item (5). Not reachable with real data:
  0 symlinks under `$CAMP/tools/wpt/refs`; the only links in the two final
  runs are `web/node_modules` dirs and one self-link (see the note at the
  end). The old CLI wrote anywhere.
- **M2 — three branches of the N5 guard and one of the N3 skip are not
  pinned** (the four survivors above). Adding an absolute ref path, an
  unscored-result ref, a symlinked-parent spelling and an all-symlink run to
  test 22 / 25 would pin them.
- **M3 — on a case-sensitive volume (CI) the "identity, not string" pins of
  test 22 do not run** (`if (fs.existsSync(upper))`), and the dotted
  spelling is normalised by `path.resolve` before the compare. The note's
  round-2 list says so; the round-3 line ("identity by string" killed) does
  not repeat it. A hard-link or symlinked-dir spelling would pin it on both.
- **M4 — red-square refuses `scored but no browserRef.path` for a scored
  NON-platform diff key** (`Object.values(diffs).some(isScored)` rather than
  the three platform keys): `{ path: null, diffs: { "chrome-ref": { ssim: .9 } } }`
  is exit 2 though loadRun has no cell there. No writer produces such a key.
- **M5 — a run with almost no pictures is still exit 0.** 32 of 4096
  captures readable: stdout `scored cells 4096 | PASSING red 1 …`, exit 0,
  the only sign is the stderr line (`4064 scored cell(s) had no readable
  capture`). This is the carve-out the item itself asked for (byte identity
  when SOME are missing) and is in the note's FOLLOW-UPS; a record saved from
  stdout alone would not show it.
- **M6 — in-process tests do not pin `process.cwd()`.** `resolveRun` tries an
  id as a cwd-relative path first, so `node --test` started from inside a
  runs dir that holds `nope`, `shapes`, `synth-final`, `wave54-open` turns
  cell-census 8, 18, 25 and doc-audit 8 red. From inside the camp-sim runs
  dir with its five real runs: 39 / 39. Contrived.
- **M7 — wave35-webmap, the one real run with `.DS_Store` and `diffs: null`,
  still cannot be censused by red-square here** (34 refs absent from the
  tree; the S2 rule refuses ANY unreadable ref, with no way to name the
  known-absent ones). frame-ink and doc-audit read it. Outside this round's
  items.
- **M8 — note drift.** The camp-tier row "main ignores ownRoot (wave54-open
  in the tree runs)" is killed only because the planted run is not a valid
  run (refused by `checkRun`); with a VALID planted `wave54-open` the test's
  assertion (`code === 2`) still holds and the mutant survives until all
  three absent runs are planted. The test is green either way, so nothing is
  tree-dependent; the row's label overstates what one planted run proves.

Not this lane, for the orchestrator: `$CAMP/tools/titan/runs/wave55-final/`
holds a symlink named `wave55-final` pointing at the run dir itself, dated
Dec 18 13:39 (the shape `ln -s <run> <mirror>/tools/titan/runs/<run>` leaves
when `<mirror>/tools/titan/runs` is already a link into `$CAMP`). It was
there before this review started, nothing in this lane's files creates it,
and it was not touched (CAMP is read-only). G2 is byte-identical with it in
place.
