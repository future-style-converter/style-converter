# Note: fixes to the forward check after its review

Written 2026-12-22. A wave is one round of fixes, a lane is one fix stream inside it, a cell is one test on one platform. The reviews are
`../review/forward-*.md`. Where this note and `forward-build.md` differ, this one is newer. The rule (a to d) was not changed.

## Files

`target-picker-forward.mjs` was split in three: `-forward-rule.mjs` (the rule, pure), `-forward-files.mjs` (reading and checking the files),
`-forward.mjs` (the commands). New tests: `target-picker-forward-guard.test.mjs` (8). Two lines were added to `code-paths.txt`.
The fixture `class.json` and `forward-example/` were made again.

## Fixed in the tool

| finding | now | test |
|---|---|---|
| a class or won file could be edited unseen | both carry a seal over their content; a class file names the ranking beside it by sha256, a won file its class file; `close` and `verdict` check all of it and print the class file's sha256 | G1, G2, G3, G8, F10 |
| `close` took a probe run, an older run, an opening run | only `wave<N>-final` (the real folder name, not a link's), newer than the ranking's run, with scored tests in every section where the ranking had failing cells | F9, G4 |
| one wave could give a verdict | one wave is "not tested", exit 2 | F13 |
| `--replace` wrote over any file | only over the same kind of file for the same wave; it prints which lanes changed | F6 |
| `class` wrote a file with no target cell in any lane | refused, nothing written | G5 |
| the same results under two wave numbers; wave 55 | refused | G7 |
| waves left out between the given ones | named in the output, not refused (a wave may be missing for a good reason) | G7 |
| a lane name written twice in a plan | refused | G6 |
| "f 0.93 -> P 0.97", "f 0.93, P expected", "P unlikely", "P 0.5 or f" were read | not read, so the plan is refused | F4 |
| `--no-history`, or a plan already probed, was said only by `class` | said by `close` and `verdict` too | F16 |

New condition that follows: the ranking, class and won files of a wave stand in one folder (rules a and b say the plan folder).
A ranking whose run has no date is refused too (G6): nobody could show later that the closing run is newer.

Each fix has a test that fails without it. Shown one at a time on a copy: 26 changes that undo a fix and 4 that bend the rule (rank 21, half,
exactly 3.5, equal averages) each turned at least one test red; the unchanged copy was green. On the real runs, with wave 55's three unreadable rows changed on
a scratch copy only, the steps of the reviews now end so: `wave55-open`, `wave54-final`, `wave56-open` as closing run refused; 5 of the 30
sections under the name `wave55-final` refused (25 sections missing); `rank.json` and `PLAN.md` not written over. The classes and wins were
those the rule reviewer had counted independently (L2 and L3 won 1 each, L4 0 of 6). The plans of waves 53, 54 and 55 have 8, 66 and
3 unreadable rows, the same as before the stricter reading.

## Fixed in the instructions

`SKILL.md`: which wave of the test this is, the order of the steps, "before any builder lane or probe run", correct the data file and not
`expectations.json`, delete the page when the lanes are chosen, where the plan files come from, do not class again after a probe decision, the
third-wave case, BACKLOG record, commit hashes in the pull request, removing the block at the end, and step 5 of Phase 6 (the branch exists).
`README.md`: the same, step numbers equal to the tool's, what the check cannot show, what proves the timing. `GATE-TOOLKIT.md`: the picker
part. `MIGRATION.md`: seed simulator, installed-build record, the unmerged branch.

## Not changed, and why

- **Size, dropped lanes, double-counted cells, the 3.5 bar, a late third wave**: they belong to the fixed rule. They are disclosed in the README.
- **An edit with a new seal** is not stopped. No file can prove its own age; only the commits can. The README says so.
- **`--no-history` rankings** are still classed: rule a asks only for `rank`. It is said at every step.
- **`plan/plan_engine.py`** still builds plans with unreadable rows. It is not the picker's file.
- **"The next two planned waves"** cannot be checked by the tool beyond gaps and waves up to 55.
- **BACKLOG.md** does not mention the picker yet. The wave instructions tell the first wave to record it.

## Runs (final code, macOS)

| environment | picker files: tests, pass / fail / skipped | whole tooling suite: tests, pass / fail / skipped |
|---|---|---|
| 1, saved runs | 101, 101 / 0 / 0 | 2976, 2933 / 0 / 43 |
| 2, no runs, no Python | 101, 100 / 0 / 1 | 2976, 2720 / 0 / 256 |
| 2b, plain Python | 101, 100 / 0 / 1 | 2976, 2888 / 0 / 88 |
| 3, copy of the campaign tree | 101, 101 / 0 / 0 | not asked for |

`backtest`: exit 0, 50/45, 14/10.29, 50/35.25; its output equals `backtest-output.txt`. Unchanged digests: `target-picker-lib.mjs`
(923f7d684d5d9f4900973dc07e7e41ed26e8c1f3eab7a1ddae6094b7273dab09), `target-picker-backtest.mjs`, `history.json`, `goldens.json`, `tried-v1.tsv`.
`doc-staleness-check.sh` fails until the tooling test count 2976 is written in `README.md`, `docs/STATUS.md` and `CLAUDE.md` (they say 2952).

Not run: Linux, CI, a device, a real wave. The changed instructions were not followed by a second reader. Line numbers of `SKILL.md`
quoted in `MIGRATION.md` section 2 have moved; the quoted texts still match, except Phase 6 step 5, which that section does not quote.

STATUS: COMPLETE

## Closing pass (2026-12-22)

Five small items left by `review/forward-verify.md`.

1. **Name of the closing run.** `checkClosingName` now compares the whole folder name with `wave<N>-final`. New test G9 in
   `target-picker-forward-guard.test.mjs`: complete copies of a good run named `wave97-final-probe`, `wave97-finalize`,
   `wave97-final-abl` and `wave097-final`, and a link called `wave97-final` to the first of them, are refused with exit 2; the
   exact name is accepted. Proof that it can fail, on a scratch copy: the old pattern back, only leading zeros allowed again, or
   only the end left open again: G9 went red each time. With the fix, the copy was green.
2. **`README.md`**: `mkdir -p <plan>` before the first command of the forward check.
3. **`README.md`, "What is still open"**: the item on the test count says who changes it and when. `notes/close.md` has a dated
   correction under its STATUS line. That the user was told is the orchestrator's statement; I could not check it.
4. **`MIGRATION.md` section 2**: a dated note that its line numbers are those of `SKILL.md` at `919db670`. All 7 quoted texts are
   still in the current `SKILL.md` (searched with line breaks ignored).
5. **`SKILL.md`, Phase 0 step 1**: one sentence. Phase 0 runs at every invocation, and its checkout goes to `dev`, so a resumed wave
   would have left the ranking commit behind on `campaign/wave<N>`. Nothing in the text prevented that.

Picker files, tests / pass / fail / skipped: environment 1: 102 / 102 / 0 / 0; 2: 102 / 101 / 0 / 1; 2b: 102 / 101 / 0 / 1;
3: 102 / 102 / 0 / 0. No picker code file is over 300 lines; `target-picker-lib.mjs` has the same sha256 as above.

There is one more test than before, so the documented test count must be stamped again (2977 by addition; the whole suite was not
run in this pass). Until then `doc-staleness-check.sh` fails.


## Second closing pass (2026-12-22)

The findings of `review/forward-verify-2.md`. This section wins over item 1 of the closing pass above: a fixed name for the closing
run was the mistake.

**What changed**

1. **The closing run is the wave's run of record.** `forward close` now needs `--record <corpus snapshot json>`. It takes the run name
   from the snapshot's `artifact` text and refuses a run whose real folder name is another one. The folder name must also start with
   `wave<N>-` and not be `wave<N>-open`. All older checks stayed. The won file keeps the run's folder name and the snapshot's path, sha256 and
   `artifact` text, under its seal; `verdict` refuses a won file without them, or whose run is not of its own wave. The won file's
   schema name stayed `/1`, because no wave had written one yet. The reader takes the right run from all 22 `corpus-v6-*.json` files that exist.
2. **`--replace`** compares each lane's class, each target cell with its rank, and in a won file each cell's result. It works out the
   list before it writes, so an old file it cannot read is not lost.
3. **`SKILL.md`**, picker parts: "Picker close" runs after the corpus snapshot is written, with `--record`; the verdict, its BACKLOG
   record and the removal of the picker blocks come before the commit; the branch is created if it is missing; a resumed wave goes to its branch
   instead of the reset, and does not rank again. Also changed: without a complete opening run, Phase 1 ranks the run that the last
   snapshot names, not a fixed `wave<N-1>-final`.
4. **`README.md`, `GATE-TOOLKIT.md`**: the same command and reason; what a refusal prints; only `verdict` refuses waves up to 55; a
   second class file. `forward-example/made-up-tables.txt` was made again, with a closing run called `wave97-ship`. The fixture folder did not
   need a change: `class` still writes the same `class.json`, byte for byte.

**Tests, and how each was shown able to fail.** G9 was rewritten, G10 to G12 are new, F6, F7, F9, F16 and G7 were adapted. Each line is one
change made to a scratch copy, and the tests that went red; the unchanged copy was green.

| change | red |
|---|---|
| only `wave<N>-final` accepted again | G9 |
| the snapshot's run not compared | G9 |
| a link's own name used instead of the real folder's | G9 |
| the opening run allowed | F9, G9 |
| any wave's name allowed | F9, G9, G11 |
| leading zeros allowed (`wave097-ship`) | G9 |
| missing `--record` not refused by its own check | G10 |
| a snapshot without a run name accepted | G10 |
| `--json` may write over the snapshot | F6 |
| `verdict` does not check the recorded run | G11 |
| the snapshot not kept in the won file | F7, F8, F16, G1, G4, G8, G9, G10, G12 |
| `close` does not print the run of record | G9 |
| `verdict` does not print the snapshot | G7, G9 |
| `--replace` ignores which cells are targets | G12 |
| `--replace` ignores a cell's result | G12 |

**On real runs** (a made-up plan, a ranking of `wave55-open`). With the real names it cannot be shown: under wave number 56,
`wave55-final` with `corpus-v6-21.json` is refused, because its name does not start with `wave56-`. So the two runs were copied to a scratch folder as
`wave97-open` and `wave97-ship`, with a small snapshot naming `wave97-ship`: accepted, exit 0, 594 target cells, 2 won. `wave97-open`
was refused, and so was `wave97-ship` with `corpus-v6-21.json`, which names `wave55-final`.

**Picker files**, tests / pass / fail / skipped: environment 1: 105 / 105 / 0 / 0; 2: 105 / 104 / 0 / 1; 2b: 105 / 104 / 0 / 1;
3: 105 / 105 / 0 / 0. No code or test file is over 300 lines; `target-picker-lib.mjs` has the same sha256 as above. No new code file.

There are three more tests than before, so the documented test count must be stamped again (2980 by addition from the 2976 measured
above; the whole suite was not run). Not run: Linux, a device, a real wave. Nobody else has followed the changed instructions yet.
