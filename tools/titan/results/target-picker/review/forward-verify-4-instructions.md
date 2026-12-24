# Check of the hand edits to the wave instructions (fourth pass, 2026-12-22)

Method: reading only (the SKILL.md diff, Phase 0, 1 and 6, the third pass's findings, the four documents, the forward
tool's source, `git branch --list`, `git check-ignore`). No command of the forward check was run, no tests, no wave.

`git diff --numstat .claude/skills/wave/SKILL.md`: 84 added, 2 removed.

Result: nothing blocks.

## The nine earlier findings (line numbers are SKILL.md unless said)

| # | state | text |
|---|---|---|
| 1 | fixed | 97-98 "If `<plan>/target-picker-class.json` is already committed (a resumed wave), skip steps 2 and 3: the lanes are the ones in that file." |
| 2 | fixed, placement weak (new finding C) | 439-441 "step 2 writes the hash and date of both commits into the corpus note BEFORE `forward close` runs" |
| 3 | handled another way: blocks stay, the owner decides | 452-453 "(do not remove them yourself)"; 82-83 "step 1 and the tried rows of \"Picker close\" stay" |
| 4 | fixed where reported (README.md:204); README.md:120 still disagrees | "A third wave follows automatically ... nobody chooses it after seeing the wins." |
| 5 | fixed | 27-28 "step 5 may be red only for that work's own new tests and counts" |
| 6 | partly (finding B) | 25 "`git branch --list 'campaign/wave*'` shows it" (still no way to learn N) |
| 7 | fixed | 80 "(leave this wave's own out)" |
| 8 | handled by keeping the blocks | 451 "Step 8's report quotes the `Verdict:` line word for word" |
| 9 | fixed | 116-117 "Commit the file with the plan" |

The only "remove" about the picker blocks in the four documents is SKILL.md:453. README.md, GATE-TOOLKIT.md and
DESIGN-AMENDMENTS.md say nothing about what happens to the blocks. No text asks an agent to remove them.

## Findings

A. should-fix, SKILL.md:81. A second (or third) wave resumed after step 4 wrote the verdict, before the commit, reads its
   own verdict as "the test is over" and is told to skip the `forward` commands, so step 8's lines cannot be re-printed.
   Replace "If BACKLOG records a final verdict" with "If BACKLOG records a final verdict from an earlier wave (a resumed
   wave that recorded it itself may re-run `forward verdict`, which writes nothing, to get the lines for step 8)".

B. should-fix, SKILL.md:24-26. N is not defined before step 8 of Phase 0 reads BACKLOG. Taking the last shipped number
   finds its old local branch, "resumes" it and skips the reset. Add after "`git fetch neworigin dev`.": "N is the wave
   named in the heading \"Next-wave obligations (wave N opens with these)\" of `git show neworigin/dev:docs/BACKLOG.md`."

C. should-fix, SKILL.md:456-458. The hash instruction is only in the block above, after the close command; step 2 itself
   does not mention it. Add to step 2: "While the picker test runs, `_note` also carries the hash and date of the ranking
   commit and of the class commit (\"Picker close\" runs after this step)."

D. minor, SKILL.md:66-67 with 24-28. A wave resumed after Phase 6 step 2 has a latest snapshot naming its own run; step 7
   says to "fix" that. Add: "(a resumed wave: leave out a snapshot this wave wrote)".

E. minor, SKILL.md:28 "step 5" could be read as Phase 6 step 5. Say "the health check (step 5 below)".

F. minor, SKILL.md:89-90 and 101. A resume after the ranking commit in a tree without the untracked html has no way to
   "Open the pictures". Add: "(page gone: run `rank` again with `--html` only, no `--json`)".

## Disagreements between the documents

- README.md:120 "a third may be added only if the first two have too few lanes" against SKILL.md:448-449,
  README.md:204 and DESIGN-AMENDMENTS.md:163 (automatic). Replace with "a third follows only if the first two have too
  few lanes (nobody chooses)".
- DESIGN-AMENDMENTS.md:77 "one more wave may be added": same, older wording (section I, line 163, settles it).
- target-picker-forward-print.mjs prints "One more wave may be added, up to three in all." (not one of the four
  documents).
- README.md:143 puts the printed verdict "in the second wave's notes"; SKILL.md:450-451 puts it in BACKLOG and quotes it
  in the report. Say "BACKLOG and the wave report".
- SKILL.md never says in words that one wave alone is "not tested" (README.md:177, GATE-TOOLKIT.md:116,
  DESIGN-AMENDMENTS.md:148 do). Its steps run `verdict` only from the second wave, so nothing goes wrong.
- `forward close` command line (with `--record`) and which run is the closing run: all agree (SKILL.md:425-429,
  README.md:127-128 and 142, GATE-TOOLKIT.md:108 and 114-116, DESIGN-AMENDMENTS.md:151).

## Orders that work as written

Rank and commit, choose, build, class and commit, builders. Snapshot with hashes, `forward close`, tried rows, `rank` on
the run of record, step 4 (waves done, verdict), step 5 commit. All are possible in that order.
