# Check of the written instructions for the forward check (third pass, 2026-12-22)

Method: a throwaway git repository in a `mktemp -d` folder (copies of `tools/`, the skill and saved runs; wave55-open as
`wave97-open`, wave55-final as `wave97-ship`). The plan (`expectations.json`) and the corpus snapshots were hand-written:
plan-build and corpus-snapshot.mjs were NOT run. No tests, devices, Linux or real wave.

## What works as written

`mkdir -p`, `rank` (exit 0, html not ignored by git, json not ignored), the ranking commit, `forward class`, the class
commit, `forward close --record` (exit 0), `rank` on the run of record (exit 0), `git add -A`. No named file is left
uncreated in the parts exercised. With both picker blocks cut out, every dev instruction is still there and step 5 still
creates the branch; only a stray mention of `target-picker-rank.html` (SKILL.md step 5) remains.

`git diff --numstat .claude/skills/wave/SKILL.md`: 76 added, 2 removed.

## Findings (none blocks)

1. should-fix, SKILL.md:102-113 and 24-29. A wave restarted after `forward class` has no "already classed, keep these lanes"
   rule (step 1 has one for the ranking only). Read from the top, step 2 chooses lanes again and step 3 classes again.
   Repro: with the class file committed, changed target cells: `REFUSED ... add --replace`, exit 2. Nothing is lost, but the
   lanes built could differ from the lanes counted. Add: if `target-picker-class.json` is committed, skip steps 2 and 3.
2. should-fix, SKILL.md:430-434 (after the close command at 421-423). The hashes go into the corpus note AFTER `forward
   close` has stored the snapshot's sha256. Repro: edit `_note` after close; the snapshot's sha256 (cdff2d2d...) no longer
   matches the won file, and a second `close` would be refused without `--replace`. Say: write the hashes in step 2, before close.
3. should-fix, SKILL.md:436-445 and 75-79. After the verdict both blocks are removed, whatever it was. That also removes the
   only instruction to add rows to the tried file and to rank. Section I d says "keep ... history"; GATE-TOOLKIT.md:76-78 and
   README.md "Applied" still say each closing wave adds rows. Keep the tried-rows sentence outside the removed block.
4. should-fix, README.md:204 ("Whether to add a third wave is decided when the wins of the first two are known") against
   DESIGN-AMENDMENTS.md section I, last paragraphs ("nobody chooses whether to add it after seeing the wins") and SKILL.md:439-440.
5. should-fix, SKILL.md:24-29 against 46-49 and 219-221. A resumed wave skips only "the rest of this step"; step 5 still wants
   the tooling suite and doc-staleness green, which a half-built wave with new tests cannot give (counts are stamped in Phase 4).
   Read, not run.
6. minor, SKILL.md:24. Step 1 does not say how to find N before anything is read. A wrong N falls to `checkout -f`, which
   discards uncommitted edits to tracked files (the ranking commit survives on its branch). `git branch --list 'campaign/wave*'`
   would settle it.
7. minor, SKILL.md:77-78. `git ls-files` also lists the CURRENT wave's won file once it is staged or committed. Repro: after
   the step 5 commit of the first wave it lists one file, so a restarted session reads "this is the second". Say "other than wave<N>-plan".
8. minor, SKILL.md:443-445. "Step 8's report quotes the Verdict line" sits inside the block that is removed before step 5.
9. minor, what to commit with the classes: SKILL.md:111 "Commit the file", README.md:141 "with the plan".

No disagreement on the `forward close` command line (only the placeholder `<run of record>` / `<closing run>` differs), on
which run is the closing run, on when classes are written, or on one wave alone.

No sentence found that presents the order as a forecast, or says a person checked the pictures.

## Sentences that could be cut without losing an instruction

SKILL.md:83-84 ("Order: opening run, ... then builders", repeats steps 1-3); "git does not ignore it" at 101 (step 5 covers
the stray file); "The classes never change afterwards" or "do not run `class` again" at 112-113 (one says the other);
"(wave 52 shipped from `wave52-ship`)" at 420.
