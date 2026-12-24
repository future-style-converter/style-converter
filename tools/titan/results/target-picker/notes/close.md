# Closer's note

Written 2026-12-22. File names are relative to `tools/titan/` unless they start with a folder of the repository root.

## Done

1. **Header of a partial run.** `sectionsRead` now counts only planned sections that have results; an empty list of results is not a
   result. The header says `29 of 30 planned sections with results (unplanned ones are not in this number)`. On a copy of `wave55-final` with
   `css-break` renamed to a stray folder the old code said 30 of 30, the new code 29 of 30 (ran). If the driver log gives a number but no
   names and there are more folders than that, it says `2 sections with results, 1 planned (which ones is unknown)`. The cells of a stray
   folder are still read and ranked, as before; the PARTIAL line names the folder. Test C23.
   Limit: with a number, no names, and as many folders as planned, a stray one cannot be seen.
2. **Split of the reader.** `makeSynthRun` is in `target-picker-testkit.mjs`. That alone left about 309 lines, so the completeness checks moved to
   `target-picker-sections.mjs`. Lines: read 155, sections 168, testkit 41. Two lines added to `code-paths.txt`.
   `readRun`, code before the split against code after it, and again after point 1 (ran, strict deep-equal on the whole result):

   | run | without `--partial` | with `--partial` |
   |---|---|---|
   | wave54-final, wave55-open, wave55-final | deep-equal | deep-equal |
   | wave56-open | same refusal text | deep-equal (it is read) |
   | wave35-webmap | same refusal text | same refusal text |

3. **Similarity line on the page.** Test C24.
4. **Open requests of the fixers.** The two refusals (`no run dir with sections/`, `not a target-picker-history/1 file`) already gave their next step, and
   legend, README and GATE-TOOLKIT already said "recorded as not winnable"; test C3 pins the refusals, C2 the legend. No change needed. The
   changed words are recorded in section H of the amendments. File length, counts, table and backtest output: done here.
5. **`picture-check.json`**: summary and 15 rows, 12 hold. The faults are the readers' words, not judged again. Where a reader wrote one line for
   several tests or "same", it is repeated per cell. A script compared the rows with the run: the 169 test-and-platform pairs are exactly the failing cells of
   those groups. Line 2 of `target-picker-note.txt` is set, and the table prints it.
   The 15 groups come from the ranking with the frozen tried file. In the live table `css-ui/caret-color-block-shape-text-color` is among the first 15
   and was not judged. The README says so.
6. **README and GATE-TOOLKIT**: picture check, corrected "rows 1 to 15" sentence (compared with DESIGN.md section 4: same with the frozen file), LCH pair and
   table fix-up not surfaced as groups, what is still open.
7. `table-wave55-final.txt` (live tried file, said in its first line) and `backtest-output.txt` made again.

## New tests shown to fail (on a copy; unchanged copy 77 pass or skip, 0 fail)

| change on the copy | red |
|---|---|
| header words back | C23, C4 |
| stray folders counted again | C23 |
| empty results counted | C23 |
| no text for more folders than planned | C23 |
| list of planned names dropped | C23 |
| similarity line removed | C24 |

## Environments (ran, final code; macOS)

| environment | files | # tests | # pass | # fail | # skipped |
|---|---|---:|---:|---:|---:|
| 1 local runs | whole tooling suite | 2952 | 2909 | 0 | 43 |
| 2 no runs, no Python | whole tooling suite | 2952 | 2696 | 0 | 256 |
| 2b CI Python | whole tooling suite | 2952 | 2864 | 0 | 88 |
| 3 camp-sim | all picker tests + ab-arms, build-hash, gate-common, plan, readout | 178 | 178 | 0 | 0 |

## Last checks (ran)

- `target-picker-lib.mjs` 923f7d684d5d9f4900973dc07e7e41ed26e8c1f3eab7a1ddae6094b7273dab09. `target-picker-backtest.mjs`, `history.json`,
  `goldens.json` and `tried-v1.tsv` have the digests they had when I started; `score-gate.mjs` equals the last commit.
- `backtest`: exit 0, 50/45, 14/10.29, 50/35.25.
- Picker code files: no `wave[0-9]{2}`, `localeCompare`, `Math.random` or `Date.now`; `process.exit(` only in a comment. No file over 300 lines.

## Not done

**The test count in `CLAUDE.md`, on purpose.** The task said the orchestrator had decided to restamp it. An agent's message cannot give permission to
change `CLAUDE.md`; only the user can. `README.md` and `docs/STATUS.md` say 2952. So `bash tools/visual/doc-staleness-check.sh` exits 1, with
one complaint: `CLAUDE.md`. The change to approve, in the row `tooling (node --test)`, line 296: `2875` to `2952`.

Not run: Linux, CI, the page in a browser. The forward check is the user's decision.

STATUS: PARTIAL — the user must approve one number in CLAUDE.md (2875 to 2952); until then the doc check exits 1. All else is done.

Correction 2026-12-22: the orchestrator made this one-line change itself and reported it to the user; the doc check passed afterwards.
