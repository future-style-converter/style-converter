# Integration note

Written 2026-12-22. Paths are relative to `tools/titan/` unless they start with a root file or `docs/`.
No picker code, test or fixture was edited: there was no defect to fix. The digests at the end equal the builders'.

## One thing left for the user: the count in CLAUDE.md

The integration prompt asked for the new test count in `README.md`, `docs/STATUS.md` and `CLAUDE.md`. The first two are done. **`CLAUDE.md` was
not edited**: that file needs the user's own yes (DESIGN.md decision 1; `map/toolkit-rules.md` section 5), and an agent's prompt is not that,
even though amendment A1 says the integrator restamps all three. The one change, line 296, `2875` becomes `2936`:

    | tooling (node --test) | `node --test tools/visual/*.test.mjs tools/titan/*.test.mjs` | 2936 |

Until then `bash tools/visual/doc-staleness-check.sh` exits **1** (ran), with this as its only stale claim. The check's own function accepts a
scratch copy of `CLAUDE.md` with 2936 (ran). The same check is a job on CI, so it will be red there until the line is changed.

## Requests and "not done" entries of the notes

| from | request | settled |
|---|---|---|
| B-back, C, second backtest | real first line of the note file | done; C11 is green, see below |
| B-back, C | exclude lines in `code-paths.txt` | done: 8 lines (6 code files, the note file, the live tried file) |
| A, B-lib, B-back, C | count 18, 19, 8 and 16 tests | done: 61 new tests, 2875 + 61 = 2936, the live count |
| C | re-create `table-wave55-final.txt` | done |
| B-back, C | full tooling suite not run | run, below |
| A 1 | notes folder ignored by git | already solved: the folder is `notes/`, and git shows it |
| A 2 | extra refusal in the design | already in amendment G |
| A 3 | a driver log gives a count, not names, so one missing plus one stray section reads as complete | not changed: a limit of the design. `--sections` with names closes it |
| A 4, B-lib | PARTIAL reasons; tried lines for failing cells only | already in C's code (read), tested by C4 and C1 |
| check-core | a `null` result entry is refused in poor words | not changed: it is refused with exit 2; only the wording is weak |
| check-core | fewer than half of one platform's results missing in a section reads as complete | not changed: the design's one-half limit |
| B-back, C | Linux, node 24, CI | still not run: no such machine here |

## The backtest verdict

Builder and second implementation agree. I ran the subcommand again: its JSON is deep-equal to `goldens.json`, exit code 0, and I compared the
printed values with the table in `backtest-second.md`. Output: `backtest-output.txt`.

- Rule 1: Picker 50, must be more than 45 (index 9499 of 10,000 sums): holds.
- Rule 2: Picker 14, must be more than 10.2859 (waves 53 and 54, random mean): holds.
- Rule 3: Picker 50, must be more than 35.25 (size): holds.
- Verdict: "the order ranks usefully on past data". A fit to known data, not proof. 36 of the 50 come from wave 52; wave 53 gave 0 of 13
  (random mean 3.03); waves 53 and 54 together stay below their index 9499 value (14 against 20).

Note file, line 1: `Backtest on waves 52-54: the order did better than chance (a fit to known data, not proof).` On a copy, C11 is green with it and
red with the old ending and with `52-55` (ran, 16 tests each time).

## The table and the page on wave55-final (ran, frozen tried file)

- The `TARGET PICKER` line, the column header, rows 1 to 15 (whole lines) and `share` of rows 1 to 3 equal DESIGN.md section 4.
- Differences, all from amendments or builder C's recorded choices: the history sentence is F6's, on two lines; the `tried:` line names a path
  from the repo root; the legend of `counted` has the words added by amendment F. The other ten legend texts are identical.
- After the legend: rank 22 and 154 groups; five largest groups; 15 tests with nothing drawn, 6 of them tagged `requires-shadow-dom`; 47 failed
  only by a rule (28 + 11 + 7 + 1); 5 tried cells pass now; the last line.
- Page: 324 picture links, 0 missing on disk (each resolved from the page's folder), 0 "picture not found", no script, no network address.

## code-paths.txt and GATE-TOOLKIT.md

- With the 8 lines, `git status` over the list shows no picker file; without them it shows all 8 (ran).
- The five test files that read the list (`ab-arms`, `build-hash`, `gate-common`, `plan`, `readout`): environment 1: 101 tests, 101 pass, 0 fail,
  0 skipped; environment 2b: 101 tests, 97 pass, 0 fail, 4 skipped.
- `GATE-TOOLKIT.md`: row 16 in section (b), and a part "Choosing what to work on next" before section (c).
- Seen, not changed: its section (g) still says the toolkit has never run on Linux; `results/shared-toolkit/cross/linux-first-ci.md` is later.

## The four environments (ran, final code; node v22.21.0 on macOS)

| environment | files | # tests | # pass | # fail | # skipped |
|---|---|---:|---:|---:|---:|
| 1 local inputs | whole tooling suite | 2936 | 2893 | 0 | 43 |
| 2 CI-like | whole tooling suite | 2936 | 2680 | 0 | 256 |
| 2b CI python | whole tooling suite | 2936 | 2848 | 0 | 88 |
| 3 camp-sim | 7 target-picker test files + the five above | 162 | 162 | 0 | 0 |

The suite ran before `README.md` and `docs/STATUS.md` were restamped. The staleness check counted again afterwards: 2936.

## Checks over the picker's code

- `wave[0-9]{2}`: no hit at all. `process.exit`: two hits, both comments. `localeCompare`, `Math.random`, `Date.now`: none.
- Lines: read 300, lib 300, print 259, backtest 193, main 159, html 96, make-history 124; tests 300, 288, 283, 263, 189, 141, 72.
- `git status --short`: only the files the prompt allows, and nothing in `CLAUDE.md`.

    923f7d684d5d9f4900973dc07e7e41ed26e8c1f3eab7a1ddae6094b7273dab09  target-picker-lib.mjs       (unchanged)
    b02fa221e929e482bca153c382f0786f4f8e8c4f23644bcc5a758fab9a9b45d1  target-picker-read.mjs      (unchanged)
    9068d922b4d96242d8657fcbfb7d1ec5f55cc27c258b33be71f89bc49153c43e  target-picker-backtest.mjs  (unchanged)
    ec45ec80fd55d74da024e1f22493014a1f2b608f664fa67ce7a52225993b5c4c  target-picker-note.txt      (new first line)

## Not done

The `CLAUDE.md` line; the picture check (DESIGN.md 9.2); the forward check (9.3); any run on Linux, node 24 or CI.

STATUS: PARTIAL — the user must approve the one-line count change in CLAUDE.md (2875 to 2936); everything else asked of the integrator is done
