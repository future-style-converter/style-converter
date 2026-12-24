# Review: can the next wave follow the picker's instructions?

Read as the orchestrator of the next wave: `.claude/skills/wave/SKILL.md` (the diff and the whole file), `../README.md`,
`tools/titan/GATE-TOOLKIT.md` (b) and (c), `MIGRATION.md` section 1, and the wave-56 gate note of the campaign worktree.
Everything was run in a scratch copy, on the saved runs `wave55-open`, `wave55-final` and `wave56-open`, with made-up plans.

Nothing blocks. Every command works as written and returns the exit code the skill gives.

## Should be fixed

1. **"Rewrite the row" does not say where.** `expectations.json` is generated. A row corrected in the JSON is accepted by
   `forward class`, but the next `plan-build.py` (every probe decision runs it) brings the old text back. Shown on the synthetic
   wave 97: "up to pass" refused; JSON edited, class exit 0; plan-build again, "up to pass" is back.
   Say: correct the wave's plan data (`lanes.txt`), run plan-build again, then `forward class`.
2. **"Before any builder or device run" contradicts step 1**, which prefers `wave<N>-open`, a device run of this same wave.
   README step 2 ("before any device run") has the same fault. Say: before any builder lane or probe run.
3. **The proof of the order of commits disappears at the squash merge.** README: "The dates of the commits show it." In a scratch
   repository, dev shows one commit holding both files. The builder's note knows this; the README and the skill do not say it.
   Say: put the hashes of the ranking commit and the class commit in the pull request text and in the corpus note.
4. **Nothing tells a wave whether it is the first, second or third of the test**, where the first plan folder is, or to stop
   afterwards. BACKLOG, which the skill calls the single source of truth, does not mention the picker. The three-wave verdict
   command is not written out. Say: list `tools/titan/results/wave*-plan/target-picker-won.json`; record the count in BACKLOG at
   step 4; remove the block after the verdict.

## Minor

5. Phase 6 step 5 still says "Branch `campaign/wave<N>`"; Phase 1 has created it. `git checkout -b` then fails (exit 128).
6. The HTML page must be deleted before Phase 6, but only Phase 1 says so, and earlier commits can pick it up.
7. `expectations.json` and `PLAN.md` are named without saying who makes them. The answer is GATE-TOOLKIT.md (c), steps 2 and 5.
8. Step numbers differ: README step 2 is "step 1" in the tool's output, and README says the wave-55 example "stops at step 1",
   which in its own table is `rank`; the refusal came from `forward class`.
9. README points to "`DESIGN-AMENDMENTS.md` F9". No heading has that name; it is item 9 of section F. The code also cites a
   section I, which does not exist yet.
10. MIGRATION.md: neither option mentions the unmerged local branch `campaign/wave56-corpus-run`; the wave-56 note says that three
    Swift tests fail on this machine until it lands. Option 1 also leaves out that the seed simulator must be booted first and
    that the installed-build record holds only if nothing was rebuilt.

## What is right

- No sentence presents the order as a forecast. The picture check is said to be done by agents, not a person, in both documents.
- The facts of the MIGRATION.md correction match the note: stopped on 2026-12-12, 1 of 30 sections, never scored, no brief,
  scratch unreviewed, untracked, and the resume command.
- Nothing conflicts with "edit nothing under a running gate": all picker files are written before or after device runs.
- Rows added to the live tried file do not break a picker test (93 of 93 with one added row).

## Not done

No real wave was followed. The generated-plan check used the synthetic wave 97. No Linux, no device, no whole tooling suite.

STATUS: COMPLETE
