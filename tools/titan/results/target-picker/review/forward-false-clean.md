# Review of the three `forward` commands: can they look fine while being wrong?

Reviewer note, 2026-12-22. Only this file was written in the tree. All trials ran in `mktemp -d` scratch folders;
saved device runs of the other session were read or copied there, never written.

Words: a wave is one round of fixes, a lane is one fix stream inside it, a cell is one test on one platform.
`T` = `tools/titan`, `B` = the other session's checkout (read only).

## Findings

### 1. BLOCKS: `forward close` accepts a run that is not the wave's closing run

Three kinds of wrong run are accepted with exit 0, and the won file is written.

| run given as "closing run" | what happens |
|---|---|
| a run of only some sections, with its own driver log (what a probe run looks like) | "complete"; cells outside it count as not won |
| a run older than the ranking | one `CHECK THE RUN` line on screen; nothing about it in the won file or in `verdict` |
| the wave's own opening run, when the ranking was made from the previous closing run | no warning at all |

Reproduction on real data (wave-55 plan with its 3 unreadable rows set to "f ..."):

    rank wave55-open ... --json rank.json
    forward class rank.json plan55.json --json class.json
    forward close class.json wave55-final --json won.json          # L2 won 1, L3 won 1
    # copy 5 of the 30 section folders of wave55-final into runs/wave55-probe, write
    # gate-driver/driver.log "... sections=5", give its manifest a later date
    forward close class.json <scratch>/runs/wave55-probe --json won-sub.json
    # exit 0, L2 won 0, L3 won 0, "Target cells without a score in the closing run, so not won: 8"
    forward close class.json wave54-final            # older: exit 0, only the CHECK line
    forward class rank54.json plan55.json --json class54.json      # rank54 = ranking of wave54-final
    forward close class54.json wave55-open --json won-open.json    # exit 0, no CHECK line, in won file: nothing

Effect: the won counts, and so the verdict, can be wrong with nothing in the files `verdict` reads that says so.
Suggestion: `class` records the sections of the ranking's failing and target tests (or the ranking's section count);
`close` refuses (exit 2) a run that lacks any of them, and refuses a run older than the ranking instead of warning.
Also print the closing run's name and date in the `verdict` table, and refuse or flag a name other than
`wave<N>-final` for the class file's wave.

### 2. SHOULD-FIX: one wave is enough for "Verdict: keep the order." with exit 0

A won file for one wave with 6 picker lanes and 3 other lanes gives `ONE WAVE ONLY: ...`, then
`Verdict: keep the order.`, exit 0. The check was fixed for two waves, and the wave instructions say to quote the
`Verdict:` line word for word, so the one-wave caveat is dropped from the report.
Suggestion: with one wave the verdict is "not tested" (exit 2), or the caveat is part of the `Verdict:` line.

### 3. SHOULD-FIX: `--replace` overwrites any file, including the committed ranking

    forward close class.json wave97-final --runs-root runs --json rank.json --replace   # exit 0; rank.json is now a won file
    forward class rank.json plan.json --json PLAN.md --replace                         # exit 0; PLAN.md is now a class file

Without `--replace` both are refused, but that refusal ends "add --replace", which invites it.
Suggestion: `--replace` replaces only a file whose `schema` is the one being written (and, for class and won files,
whose wave is the same). Anything else is refused.

### 4. SHOULD-FIX: `class` writes a normal table when no lane has a single target cell

A ranking of an unrelated run (made-up `wave50-final`) with a wave-97 plan: exit 0, every lane `none`, class file
written; the rows are listed under "in no group". A plan whose `predictions` lists are all empty does the same.
Suggestion: refuse when no lane has a target cell (nothing was classed). The class file is "written once per wave",
so a wrong one should not come into being.

### 5. MINOR: `verdict` cannot tell a copied or edited won file

Only internal consistency is checked. Accepted: a won file copied with `wave` changed from 97 to 98 and given with
the original (18 picker lanes counted); a won file with every `now` set to `pass` and `won` raised to match; a lane
removed; two waves that are not the next two planned ones (57 and 61).
Suggestion: refuse two won files with the same `classFile.sha256` or the same closing `generatedAt`; print each won
file's class digest and closing run, so a reader can compare them with the committed files.

### 6. MINOR: a lane name written twice in a plan silently loses the first lane

`{"lanes":{"L1":{"predictions":[one row]},"L1":{"predictions":[]}}}` gives one lane `L1`, class none, exit 0
(`JSON.parse` keeps the last). Unlikely from a generated plan.

## What held

- Truncated ranking, plan, class and won files, and a truncated section manifest: exit 2, one `REFUSED` line.
- Unknown flags on all three steps, and `close --partial`: refused.
- The ranking's own run as closing run: refused.
- `--json` equal to an input, also spelled with other letter case or as a hard link: refused. A path ending in "/":
  refused.
- A file with other content is kept unless `--replace` is given.
- An unplanned error ends with exit 2 (`runMain`), so a crash cannot be read as "drop the order" (exit 1).

## Read but not tried

- A write that fails half way: `writeAll` writes a temporary file and renames it; a full disk was not simulated.
- Symbolic links as `--json` (refused by `checkJsonTarget` in the code).

The test suites were not run; that was not this review's question.
