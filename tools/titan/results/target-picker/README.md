# The target picker: hand-over note

## What it is

A test run draws a few thousand small web pages with our web, iOS and Android renderers and compares each picture with a
browser's. In the last complete run (`wave55-final`), 592 of 4,096 comparisons failed, in 269 tests. A **wave** is one
round of work on such failures; in a wave, each builder gets one group of tests, called a **lane**.

The target picker helps to choose those groups. It reads one finished run and puts every failing test in exactly one
group: tests with the same kind of name, or tests whose converted documents are alike. It orders the groups and shows
with each one what earlier waves already tried, which passing tests a fix might break, and the pictures side by side.

It may say: "these failing tests look related, for this printed reason, and this many cells fail" (a **cell** is one test
on one platform). It does **not** say that a fix will land, that a group has one cause, or how many cells will be won.

## How to run it

From the root of the repository:

```bash
node tools/titan/target-picker.mjs rank <run> --tried tools/titan/target-picker-tried.tsv --json <out.json> --html <out.html>
node tools/titan/target-picker.mjs backtest tools/titan/fixtures/target-picker/history.json
```

A third command, `forward`, is for the check on future waves; it has its own section below.

- `rank` prints the table and writes the two files you name. `<run>` is a run's id or folder. If the saved runs are in
  another checkout, set `TITAN_RUNS_ROOT` to its `tools/titan/runs` folder and `TITAN_TREE_ROOT` to its root (the
  browser's pictures are found there).
- `backtest` asks whether the order would have been useful in past waves. Exit code 0: the rule holds; 1: it does not.
- An incomplete run is refused, with exit code 2 and one line saying what is missing.

## How to read the table

A **score** says how close our picture is to the browser's (the reference); 1 means identical. A cell passes with a score of
0.95 or more and no rule against it. Three rules can fail a cell with a good score, for example when the colours differ too
much.

The meaning of every column is printed under each table ("What the columns mean"); start there. A saved example is
`notes/table-wave55-final.txt`, made with the live tried file. Four things to know first:

- `counted` only sorts the list. `failing` is the most a fix could win in a group.
- `mixed` groups join tests with different names: check those pictures first.
- The table says where its order stops meaning much. In the example that is below rank 22: 154 of the 177 groups count 3
  or fewer. The lists after the legend show large groups that rank low.
- One cause can be split over several groups that rank low. While planning this tool we named a test for it: it should
  bring up two groups that have been known since wave 52 and that nobody has worked on. **It does not bring up either one as a group:**
  - the LCH gradients: `gradient-decreasing-hue-lch` and `gradient-increasing-hue-lch`, recorded as one cause, form two
    groups at rank 82, among 27 groups of equal rank;
  - the table fix-up: three `css-tables/fixup-dynamic-anonymous-*` tests, recorded as one cause, form two groups, at ranks
    22 and 142, both outside the 20 groups printed by default.

  So known open work does not always show near the top. When you plan, print more than the default 20 groups (`--top 25`
  or more) and search the JSON file for the tests you already know.

## What was measured

**The backtest.** The rules were written down before the code existed, but not before anything was known. Before the rule
was fixed, drafts of nearly the same rule had been scored on these waves with the same 150-cell budget (49.5 wins, against
28.3 for the average random order), so a pass was likely. Both the grouping and the order, including the extra credit for
platforms that fail with the same score, were chosen from these waves.

For each of the waves 52, 53 and 54, the picker ordered the groups using the scores from before the wave; we then counted how many of the cells that the wave won were among the
first 150 failing cells of that order. All three rules hold:

| rule | picker | had to be more than | holds |
|---|---:|---:|---|
| 1. waves 52-54: more than chance (95 of 100 random orders win no more than this) | 50 | 45 | yes |
| 2. waves 53 and 54 alone: more than the average random order | 14 | 10.29 | yes |
| 3. waves 52-54: more than simply putting the groups with most failing cells first | 50 | 35.25 | yes |

Verdict, in the words fixed beforehand: **"the order ranks usefully on past data".** It is a fit to known data, not proof.
A second program, written by another agent without seeing the first one, gave the same numbers.

Read these next to the verdict:

| wave | cells won | picker | average random order | 95 of 100 random orders | by failing cells | by test name only |
|---|---:|---:|---:|---:|---:|---:|
| 52 | 89 | 36 | 18.24 | 32 | 23.25 | 16 |
| 53 | 13 | 0 | 3.03 | 9 | 0 | 4 |
| 54 | 30 | 14 | 7.26 | 16 | 12 | 14 |
| 55 (not judged: too few wins) | 2 | 0 | 0.51 | 2 | 0 | 0 |

- Most of the result comes from one wave: 36 of the 50 won cells are wave 52's. In wave 53 the picker found nothing, less than the average random order.
- Waves 53 and 54 alone beat the average random order, but stay below the 95-in-100 bar (14 against 20).
- In wave 54, grouping by name alone did as well.
- The grouping and the order were chosen on these same waves. Without the same-score credit rule 1 fails (30.25 against 45).
- The documents were saved after the fixes of these waves. With test names only, without documents, rule 1 fails (37 against
  43), so the verdict rests on them. This does not show that the late documents helped; no earlier ones are saved.
- The pass is narrow: without the wins of any one of three wave-52 groups, rule 1 fails.
- The two cells that wave 55 won were not in the first 20 groups when the run before that wave was ranked with only the
  history known then: `selectors/dir-style-02a` stood at rank 28, and `backdrop-filter-nested-border-radius-clip-3` at 177,
  because it had been tried once. The one lane of that wave whose main target was in the first 20 (rank 10,
  `text-decoration-inset`) was reverted. Two cells prove nothing, but do not read "better than chance" as a promise.
- A group nobody worked on shows no wins, so the test partly measures agreement with what earlier planners chose.

**The table.** With the frozen history file (`tools/titan/fixtures/target-picker/tried-v1.tsv`), rows 1 to 15 on
`wave55-final` are the ones the design gave before the tool was built. With the live file they are the same down to row 9
only: 12 cells recorded as not winnable were added to it later, which moves `css-writing-modes/ch-units-vrl` from rank 10 to 18 and the
groups after it up by one. All 324 pictures that the page for the first 20 groups links to were found.

**The picture check: 12 of 15 groups held** (9 were needed, so the groups are usable). Three readers looked at the pictures
of the first 15 groups with two or more tests, five groups each. A group holds when more than half of its tests, and at
least two, show one same fault on one same platform. The record, with the fault seen in every failing cell, is
`picture-check.json`.

- **The readers were agents, not a person.** None of them had built the tool. Each group was judged by one reader.
- Three groups did not hold: `css-break/borders` (one fault in exactly 3 of 6 tests: half, not more than half; it is rank
  1), `css-sizing/aspect-ratio/abspos` and `css-contain/contain-content`.
- One judgement call: `css-text-decor/text-decoration-inset` holds because the ends of the underlines do not move, but other
  faults in the same pictures are easier to see.
- The 15 groups were taken from the table made with the frozen history file. In the live table
  `css-ui/caret-color-block-shape-text-color` is among the first 15; nobody has judged it.
- A group that holds shows one fault. That does not prove one cause, so open the pictures before giving it to a lane.

## The forward check, step by step

The backtest looks back at waves that were known when the order was chosen. The forward check looks at waves planned
afterwards. Its rule was fixed before any such wave existed (`DESIGN-AMENDMENTS.md`, item 9 of section F, and section I); do not
change it once a wave has started. It runs over the next two planned waves; a third follows only if the first two have too
few lanes (nobody chooses). The rule in code is one short file, `tools/titan/target-picker-forward-rule.mjs`.

The idea: some lanes will aim at the first 20 groups of the picker's table (**picker lanes**), some elsewhere (**other lanes**).
If the order is worth keeping, a picker lane wins more cells than an other lane, and more than lanes used to win.

`<plan>` is the wave's plan folder, `tools/titan/results/wave<NN>-plan`. `<newest run>` is the newest complete run; the wave's own
opening run is a good one. The closing run is the wave's **run of record**: the run it shipped from. Its name is in the
`artifact` field of the wave's **corpus snapshot**, the file `tools/titan/results/corpus-v6-<n>.json` that each wave writes when it
ships. Often that is `wave<NN>-final`, but not always: wave 51 shipped from `wave51-fix`, and wave 52 from `wave52-ship`, after
`wave52-final` had stopped the ship and was thrown away.

Before the first command, make the plan folder: `rank --json` refuses a folder that does not exist.

```bash
mkdir -p <plan>
```

| step | when | command | commit |
|---:|---|---|---|
| 0 | before anybody chooses a lane | `node tools/titan/target-picker.mjs rank <newest run> --tried tools/titan/target-picker-tried.tsv --json <plan>/target-picker-rank.json` | `target-picker-rank.json`, **before** the lanes are chosen |
| 1 | when the plan is built, before any builder lane or probe run | `node tools/titan/target-picker.mjs forward class <plan>/target-picker-rank.json <plan>/expectations.json --json <plan>/target-picker-class.json` | `target-picker-class.json`, with the plan |
| 2 | when the wave's corpus snapshot is written | `node tools/titan/target-picker.mjs forward close <plan>/target-picker-class.json <closing run> --record tools/titan/results/corpus-v6-<n>.json --json <plan>/target-picker-won.json` | `target-picker-won.json` |
| 3 | after the second wave | `node tools/titan/target-picker.mjs forward verdict <first plan>/target-picker-won.json <second plan>/target-picker-won.json` | the printed text, in BACKLOG and the wave report |

The three files of a wave stay together in its plan folder and are never edited: each step checks the files before it.

**Step 1, the classes.** A lane's *target cells* are the cells that fail in the ranking's run and that the plan predicts to
pass. More than half of them in groups ranked 20 or less: picker lane. Half or fewer: other lane. No target cell: class
`none`, left out. If no lane has a target cell, nothing is written. The file is written once. If the plan changes later, the
classes stay. `--replace` is only for a mistake found before the commit: it writes over an older file of the same kind and
wave, never over anything else, and prints which lanes changed: their class, their target cells and, for a won file, each cell's
result. The tool cannot see a second class file: `class` given another `--json` name writes one without `--replace`, and only the
commits show which came first.

**How a prediction row must be written.** `cell` is `<section>/<path>.html <platform>`; `from` and `to` start with `P`
(passes) or `f` (fails), followed by a space, a comma, a semicolon or nothing: `f 0.93`, `P ≈0.97 (replay)`, `f, direction unknown`.
A text that says both, or takes the letter back, is not read: `f 0.93 -> P 0.97`, `P 0.95 or f`, `P unlikely`. A row about
something else than a scored cell has kind `non-corpus` and `-` in both fields. Any other row ("up", "moves", "+0.0002, stays f")
makes the command refuse the whole plan and name the row. `expectations.json` is built from the wave's data files, so correct the
row in `lanes.txt`, build the plan again, then run `class` again. A change made in `expectations.json` itself is lost at the next
build. The plan tool does not check this, and older plans have such rows: 8 in wave 53, 66 in wave 54, 3 in wave 55.

**Step 2, the wins.** A lane wins the target cells that pass in the closing run. A lane that was reverted or held back stays in
the count and wins what passes. Other cells that began to pass, and cells that stopped passing, are printed for
information and change nothing. `--record` is required, because a wave can have several finished runs and the tool cannot know which
one it shipped from. The command takes only the run that the snapshot names. That run's folder name must also start with `wave<NN>-`
and not be `wave<NN>-open`, and the run must be complete, newer than the ranking's run, and have scored tests in every section where
the ranking had failing cells. So an opening run, a probe run or a closing run that was thrown away is refused. The won file keeps
the snapshot's path, sha256 and `artifact` text; `verdict` prints the run and the path, but does not read the snapshot again.

**Step 3, the verdict.**

| exit code | printed verdict | when |
|---:|---|---|
| 0 | keep the order | picker lanes win more than 3.5 cells each on average, **and** more per lane than other lanes |
| 1 | drop the order; keep groups, pages and history | there are enough lanes, but one of the two does not hold |
| 2 | not tested | only one wave was given, or fewer than 6 picker lanes or 3 other lanes. After a third wave this is final |
| 2 | none; the usage line, then a line `REFUSED — ...` that says why | the files could not be used. Nothing was judged |

For `class` and `close`, exit code 0 means "written" (or, for `close` without `--json`, "counted") and says nothing about the
order; 2 means refused. `verdict` refuses waves up to 55, because they were over when the rule was written; `class` and `close` do not.

3.5 is the past figure: 45 cells from 13 lanes that predicted a gain, waves 53 to 55. It counted every net gain of a
wave. Counting only target cells makes the bar harder to pass, not easier. (One exception is in the list below: a cell that
several lanes name counts in each.)

### What the check cannot show

The rule stays as it is; these are the things to know when you read its verdict. The figures come from the review,
`review/forward-fairness.md`.

What can make the picker look better than it is:

- **Size.** The first 20 groups are the large ones: about 10 failing cells each on `wave55-final`, against 2.5 in the other
  groups. A lane there has more cells to win. The check cannot tell the picker's order from "take the biggest groups first".
- **Lanes that vanish.** A lane from a top group in which nobody finds anything to fix predicts nothing, becomes class `none` and
  leaves the count. So the picker's worst suggestions can go unseen. Write such lanes down in PLAN.md.
- **Aim, not choice.** The class says where a lane aims, not who chose it. A lane from the backlog that lands in a first-20
  group counts as a picker lane.
- **People choose the lanes**, and they have seen the ranking. Weak "other" lanes would flatter the picker.
- **Naming more cells is free.** Missed target cells are printed, not judged. Lost cells do not count either.
- **A cell named by several lanes counts in each of them.** It is printed.
- **Waves can be picked.** The command names a wave missing between the ones given, but cannot know of one left out before or
  after them. A third wave follows automatically, and only when the verdict after two waves is "not tested"; nobody chooses it after seeing the wins.
- **The history is written by people.** Rows added to the tried list after the first wave change the second wave's order.
- **A pass is a score, not a look.** A cell can pass with a wrong picture; 4 of the 45 past cells did.

What can make it look worse than it is:

- A lane that wins everything it aimed at can still pull the average down: 3 of 3 is below 3.5.
- The past figure holds cells nobody had predicted. Counted as this check counts, past lanes won 2.7 to 3.0 cells each.
- A reverted lane counts with what passes, often nothing, also when the revert had nothing to do with the choice of group.

And it is coarse. Most past lanes won little and two of the 13 won 25 of the 45 cells. In a computer trial with 6 picker and 4 other
lanes drawn at random from those 13, so with no real difference, "keep the order" still came out about 3 times in 10; with picker
lanes twice as good, about 7 in 10. "Many wins inside the first 20" proves nothing; only the comparison per lane says something.

### What proves that the files were written in time

Only the commits. The files check each other and carry a seal, so a slip or a quiet edit is refused, but somebody who
rewrites a file together with its seal is not stopped. Waves are squash-merged: afterwards `dev` holds one commit with the
ranking, the classes and the wins together, and the separate dates can be seen only in the pull request. So write the hash and
date of the ranking commit and of the class commit into the pull request text and the wave's corpus note. `class`, `close` and
`verdict` print the class file's sha256; compare it with `git show <class commit>:<plan>/target-picker-class.json | shasum -a 256`.

### Examples

**An example on real data was tried and stops at step 1** (illustration, not evidence: the rule was written after wave 55).
Wave 55's plan has 3 rows that the rule cannot read, all in lane L6: the gradient tests
`gradient-powerless-hue-hsl`, `-hwb` and `-lch` on Android, with `to` = "+0.0002-0.0003 (replay), stays f". The tool refuses, and the
rule was not bent, so there are no wave-55 classes, wins or verdict. The refusal is in `notes/forward-example/wave55-step1-refused.txt`;
what the three tables look like, on made-up data, is in `notes/forward-example/made-up-tables.txt`.

## What is still open

1. **The forward check**: the only real evidence. The commands exist (see the section above); no wave has gone through them yet.
2. **It has not run on Linux.** That stays open until the online checker runs.
3. **The test count is stamped by hand after each round.** The orchestrator (the main session that hands out the work) changed that
   one line in `CLAUDE.md` itself on 2026-12-22 and told the user so in its report. It writes the current count into `CLAUDE.md`,
   `README.md` and `docs/STATUS.md` after each round; between new tests and that step, `tools/visual/doc-staleness-check.sh` fails.
4. **Three small gaps in the forward commands**, found by the last re-check (`review/forward-verify-3-tool.md`) and left as they are:
   - a calibration run (`wave<N>-cal`) given together with its own `-cal` snapshot is not refused by name; the date check stops it
     when the steps are followed in order;
   - a prediction text with a doubt after the number ("P 0.97 unlikely") is read as a predicted pass: write such a row as `f`;
   - `forward close --replace` lists the lanes that changed, but does not say when only the closing run or its snapshot changed.
5. **The wave instructions have not been followed by a real wave.** Reviewer agents walked them on made-up data and copied runs.

## Applied: each wave's closing step adds its rows

`tools/titan/target-picker-tried.tsv` lists the cells that a wave aimed at and missed, held back or reverted, and
cells recorded as not winnable (`wall`). A cell on
that list no longer pushes its group up. If a wave closes without adding its rows, lanes that failed come back to the top.

Since 2026-12-22 the wave instructions (`.claude/skills/wave/SKILL.md`, Phase 6, "Picker close") say so. They take effect
when this branch is merged. The rule:

> At the close of a wave, add one row to `tools/titan/target-picker-tried.tsv` for every cell that was failing at the opening
> gate and that this wave predicted to pass but missed, held back, or reverted, and for every
> failing cell that it recorded as not winnable. Then run `rank` once on the closing run (the run of record).

One row has seven fields, separated by tabs; none may be empty:

| field | what to write |
|---|---|
| `test` | `css/<section>/<path>.html` |
| `platform` | `web`, `ios` or `android`: one row for each |
| `date` | `YYYY-MM-DD`, the day the wave's results were committed |
| `kind` | `missed`, `reverted`, `held` or `wall`; if several of the first three apply, the first of `reverted`, `held`, `missed` |
| `attempt` | `wave <n> lane <id>` |
| `source` | the file in the repository that says so, if useful with `:line` |
| `reason` | one short clause |

The design behind the columns is `DESIGN.md` section 5 and `DESIGN-AMENDMENTS.md` F7. Never edit the frozen copy
`tools/titan/fixtures/target-picker/tried-v1.tsv`; the tests use it.

## Where things are

| what | where |
|---|---|
| the tool | `tools/titan/target-picker.mjs` and the `target-picker-*.mjs` files beside it |
| the design, and the changes that win over it | `DESIGN.md`, `DESIGN-AMENDMENTS.md` |
| what each builder and checker did | `notes/` (`close.md` is the last one), `review/` |
| the picture check | `picture-check.json`, and the readers' own words in `review/picture-check-1.md` to `-3.md` |
| the backtest's output and its inputs | `notes/backtest-output.txt`, `tools/titan/fixtures/target-picker/` |
| the research behind the design | `map/`, `design/` |
