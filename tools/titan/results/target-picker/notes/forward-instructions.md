# Note: the picker steps in the wave instructions

A wave is one round of fixes, a lane is one fix stream inside it, a cell is one test on one platform.

## What was written

- `.claude/skills/wave/SKILL.md`, start of Phase 1: rank before any lane is chosen; how many lanes come from where; class the
  lanes when the plan exists. Start of Phase 6: close, add the tried rows, rank once more, and after the second wave the verdict.
  The closing steps stand in front of the numbered list, so its numbers (which other files quote) did not change.
- `results/shared-toolkit/MIGRATION.md` section 1: a dated correction (wave 56 was stopped, not mid-flight). The old text stands.
- `../README.md`: "Proposal: ..." became "Applied: ...", with a table of the seven columns, because the wave instructions point there.

The instructions take effect only when this branch is merged. The running copy in the campaign worktree was not touched.

## Choices

- "Newest complete run" is named: `wave<N>-open` if it ran in full, else `wave<N-1>-final`.
- `rank` does not make folders, so the text says `mkdir -p`.
- The ranking is committed on `campaign/wave<N>`, created in Phase 1. Waves are squash-merged: after the merge, the dates that prove
  the order of the commits can be seen only in the pull request.
- The HTML page is not committed; git does not ignore it, and Phase 6 runs `git add -A`, so the text says to delete it.
- Three picker lanes and two others per wave give 6 and 4 over two waves. Six is exactly the number needed: one intended picker lane
  that is classed otherwise, or has no target cell, and the verdict is "not tested" unless a third wave is added.

## What was run

- `rank` on the saved runs `wave55-final` and `wave55-open` (exit 0; 0 of 380 pictures missing with `--top 25`), then `class`, `close` on
  `wave55-final` and `verdict`, with the flags and file names of the instructions, in a temporary `results/wave98-plan` that was removed
  afterwards. The plans were made up; the result is a check of the commands, not evidence.
- `class` also on the builder's `fixtures/target-picker/forward/` files; `rank` into a folder that does not exist (refused, exit 2).
- `bash tools/visual/doc-staleness-check.sh`: exit 1, only for the tooling test count: 2968 is missing in `README.md`, `CLAUDE.md` and
  `docs/STATUS.md`.

No test was run: no code changed. Nothing was run on a device. No real wave has followed these instructions.

## Requests for files I do not own

- `README.md`, `docs/STATUS.md`, `CLAUDE.md`: tooling test count 2968. `CLAUDE.md` needs the user's own yes.
- `MIGRATION.md` section 2 names line numbers of `SKILL.md`. They moved: old lines 72 to 373 by +27, from 374 on by +41. The quoted texts still match.
- `DESIGN-AMENDMENTS.md` A5 says that the tried rows are "proposed ... not applied"; section I should say that they now are.

STATUS: COMPLETE
