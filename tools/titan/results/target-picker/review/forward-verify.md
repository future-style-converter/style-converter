# Verification of the fixes to the forward check

A wave is one round of fixes, a lane is one fix stream inside it, a cell is one test on one platform. I wrote none of the
code. Everything below was run on 2026-12-22 (the session's date), not taken from the fixer's note.

## Answer

The blocks finding and the listed should-fix faults are gone, with one gap (item 1). Rules a to d behave as fixed. No test
fails. Five things are still open.

## Still open

1. **should-fix: `forward close` takes any run whose name only starts with `wave<N>-final`.** The pattern in
   `target-picker-forward.mjs` (`checkClosingName`) has no end anchor. On a scratch tree, copies named `wave57-final-probe`,
   `wave57-finalize`, `wave57-final-abl` and `wave057-final` were each accepted, exit 0. The README and the message say
   `wave<NN>-final`. A probe named this way with a few tests in every section would be counted: the section check looks at
   sections only. Fix: end the pattern with `$`, or say which suffixes are meant and test them.
2. **should-fix: `DESIGN-AMENDMENTS.md` has no section I** (its headings are A to H). The README and the comments of the two
   forward code files and the test point to "F9 and I" for the fixed rule. Item F9 alone does not define target cells, "won",
   or the run used. The ruling is therefore not written in the binding design.
3. **should-fix: the test count and `CLAUDE.md`.** Live count 2976; `README.md`, `docs/STATUS.md` and `CLAUDE.md` say 2952,
   and `doc-staleness-check.sh` fails on all three. `CLAUDE.md` is also already changed against HEAD (2875 to 2952), while the
   README ("What is still open", item 3) and `notes/close.md` say it was left for the user's yes. I cannot tell who changed
   it. The user has to confirm that change.
4. **minor: the `SKILL.md` diff adds 64 lines** (60 not blank), against "under about 45". All of it is about the picker.
5. **minor: README step 0 does not run as written in a new plan folder**: `REFUSED — --json ...: no such directory`, exit 2.
   `SKILL.md` has `mkdir -p`; the README does not.

## What was checked

**Original faults, and whether a test goes red without the fix.** 28 one-line changes on a scratch copy (seal, digest of the
file beside, ranks against the ranking, failing cells, won file against class file, one-wave, run name, ranking's own run,
newer, sections, replace over another file or another wave, no target cell, name written twice, same closing run, waves up to
55, the two text rules, undated ranking, the gap note, the list of replaced lanes, and six bends of the rule). Every one
turned at least one of the 24 forward tests red; the unchanged copy was green. `--replace` over `PLAN.md`, the ranking and
`expectations.json` is refused. The instruction faults are fixed in the text: correct `lanes.txt` and build again; "before any
builder lane or probe run"; hashes and dates in the pull request and corpus note; which wave of the test it is.

**Rules a to d**, my own cases through the real commands (class, close, verdict):

| case | result |
|---|---|
| 2 of 4 targets in the first 20; 3 of 5 | other; picker |
| a target in tied group "20=" (stored 20); in group 21 | picker; other |
| 5 picker lanes; 6 | not tested (2); keep (0) |
| 2 other lanes; 3 | not tested (2); keep (0) |
| 21 wins / 6 picker lanes = 3.5 exactly | drop (1) |
| 22 / 6 | keep (0) |
| both averages 4.00 | drop (1) |
| picker 4.00, other 4.33 | drop (1) |

**Command lines.** In a scratch tree with its own git, copies of the saved runs (`wave55-open` as `wave57-open`,
`wave55-final` as `wave57-final`) and the wave-55 plan with its `stays f` rows rewritten and the wave set to 57: the
`git ls-files`, `rank`, `forward class`, `forward close`, final `rank`, `git show ... | shasum` and `forward verdict` commands
ran as written. The printed sha256 equals the committed file's. L2 and L3 won 1 each, L4 0 of 6. Two and three waves ran
(made by copying the same runs): "not tested", exit 2. Not run: the `lanes.txt` rebuild with `plan-build.py`.

**Tests** (`# tests / pass / fail / skipped`):

| environment | picker files | whole tooling suite |
|---|---|---|
| 1, saved runs | 101 / 101 / 0 / 0 | 2976 / 2933 / 0 / 43 |
| 2, no runs, no Python | 101 / 100 / 0 / 1 | 2976 / 2720 / 0 / 256 |
| 2b, plain Python | 101 / 100 / 0 / 1 | 2976 / 2888 / 0 / 88 |
| 3, copy of the campaign tree | 101 / 101 / 0 / 0 | not asked for |

**Protected files.** `target-picker-lib.mjs` is sha256 923f7d684d5d9f4900973dc07e7e41ed26e8c1f3eab7a1ddae6094b7273dab09.
`backtest` exits 0 and its output equals the saved one. `git status --short` lists only the allowed paths and was the same
after my runs. No code file is over 300 lines. No link in `tools`, `.claude` or `docs` is newer than the design. The campaign
tree shows only its two wave56 folders, and nothing in its runs or reference pictures changed during my runs.

Not run: Linux, CI, a device, a real wave.

STATUS: COMPLETE
