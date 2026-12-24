# Final check of the target picker

Written 2026-12-22 by the final checker (built nothing; edited only this file). macOS, node 22.21.0.

## Result

No blocker. Two should-fix items and three minor ones.

| severity | item |
|---|---|
| should-fix | `CLAUDE.md:296` still says 2875 tooling tests; live is 2952. `bash tools/visual/doc-staleness-check.sh` exits 1 on this alone. Needs the user's yes. |
| should-fix | `target-picker-note.txt` line 2, "Groups were checked by eye: 12 of 15 held.", is printed by `rank` and `backtest`. It reads as a person's check; the readers were three agents. README, GATE-TOOLKIT and picture-check.json say so; the printed line does not. The wording is fixed by amendment C, so changing it is the orchestrator's call. |
| minor | The 15 judged groups are from the frozen-history ranking. In the live table `css-ui/caret-color-block-shape-text-color` is among the first 15 and unjudged (README and JSON say so; the table does not). |
| minor | A driver log with a section number but no names, and as many folders as planned, cannot tell a stray folder from a planned one (read in the code; the closer reports it). |
| minor | `results/target-picker/build/example-counter-001.png` is a git-ignored leftover; it will not be committed. The toolkit checklist asks for no `!!` line. |

## Ran

- Closer's items: 1 and 3 reverted on a copy, C23 and C24 go red, green again when restored. 2: wave54-final, wave55-open,
  wave55-final read with and without `--partial`; wave56-open refused, read under `--partial`; wave35-webmap refused both
  ways; wave55-final gives 30 of 30, 4,096 scored, 592 failing in 269 tests, 1,435 documents, 177 groups. No copy of the
  reader from before the split was compared. 5: the 169 test-and-platform pairs equal the failing cells of the 15 groups;
  12 `holds`; the `why` lines and verdicts agree with the three reader notes. 7: a fresh live table and backtest are
  identical to the saved files. 10: digest and code greps clean.
- `target-picker-lib.mjs` sha256 923f7d684d5d9f4900973dc07e7e41ed26e8c1f3eab7a1ddae6094b7273dab09.
- Frozen-history table: rows 1 to 15 equal DESIGN.md section 4. Backtest: exit 0, 50/45, 14/10.29, 50/35.25.
- README claims spot-checked and matched: ranks 22 and 142, rank 82 among 27, wave 55 ranks 28 and 177 and rank 10, 324
  pictures, 154 groups below rank 22, 12 added `wall` cells. Not re-run: the no-credit 30.25, names-only 37 and
  three-group figures (read in `review/integrity.md`).
- Broken inputs on scratch copies of wave55-final: every failing comparison `{error}` (refused; `--partial` prints PARTIAL,
  "0 failing", "this says nothing about the rest", never "Nothing to pick"); a section renamed to a stray folder (refused /
  PARTIAL, 29 of 30); a section removed plus an empty stray folder (same); plus a copied stray folder (refused both ways);
  29 manifests from wave54-final (refused / PARTIAL); empty folder (refused both ways).
- Hygiene: `git status` shows only allowed files; `CLAUDE.md` unchanged; README.md and docs/STATUS.md differ by the count
  line only; no new symlink; the other session's tree shows only its wave56 folders.

## Tests

| run | tests | pass | fail | skipped |
|---|---:|---:|---:|---:|
| picker, env 1 | 77 | 77 | 0 | 0 |
| picker, env 2 | 77 | 76 | 0 | 1 |
| picker, env 2b | 77 | 76 | 0 | 1 |
| picker, env 3 | 77 | 77 | 0 | 0 |
| whole tooling, env 1 | 2952 | 2909 | 0 | 43 |
| whole tooling, env 2 | 2952 | 2696 | 0 | 256 |
| whole tooling, env 2b | 2952 | 2864 | 0 | 88 |

## Not run

`smoke.sh --quick`: it builds web-harness fixtures into the tree with the Gradle converter and starts a server; no web or
converter file changed. Linux, CI, the HTML page in a browser, devices.

STATUS: COMPLETE
