# Target picker: the design to build

Written 2026-12-22, before any tool code exists. Paths are relative to `tools/titan/` unless they start with `docs/` or `.github/`.
Builders need only this file, `results/target-picker/map/toolkit-rules.md` (binding) and the code it names.

## 0. Words, purpose, and what is known

| word | meaning |
|---|---|
| cell | one test on one platform (web, iOS, Android) |
| scored / failing | as `score-gate.mjs` `loadRun` says: a numeric `ssim` and not `scoreExcluded` / scored and `wptPass !== true` |
| score | `ssim`, picture similarity to the browser reference, stored to 4 decimals; the bar is 0.95 |
| veto | a rule that fails a cell whatever its score: `presenceFailed`, `colorFailed`, `coverageRatioFailed` |
| blank | `blankCaptureVsInkedRef === true`: the renderer drew one flat colour, the reference has content |
| wave / lane / gate | one round of work / one group of tests given to one builder / the device run that closes a wave |
| document | the converted JSON of one test, `<run>/sections/<sec>/per-test-ir/*.json` |
| tried | a cell that was failing when an earlier wave aimed at it, and that the wave missed, held back or reverted |

**Purpose.** Read one saved, complete run; put every failing test in exactly one group; order the groups; show with each group the
pictures, history and risk that a lane planner otherwise looks up by hand.

**What it may claim.** "These failing tests look related, for this printed reason, and this many cells fail." It may not claim that a
fix will land, that a group has one cause, or how many cells will be won. None of the three draft designs would have pointed at both
of wave 55's winners. The honest benefit is showing candidates the queue never named, and doing the look-up work.

**Choice made.** The judges preferred `process.md` 2 to 1 (honesty, usefulness); buildability preferred `simplest.md`. This design
keeps from *process* the cross-name grouping, the look-ups, the planned-section check and the required history; from *simplest* the unweighted sorting number, the
small surface and a backtest on CI; from *evidence* the grouping formula and the wording limits. Dropped: decimal points and weights, score
twins, win ranges, the prose search, the `records`, `brief` and `check` commands.

**Ran for this document** (throwaway prototype, deleted with its scratch folder): grouping and ranking on `wave55-final`; group counts on
`wave54-final` and `wave55-open`; the fixture size; the tried list; win counts per wave.
**Deliberately not run: the backtest of this rule.** Section 9 was fixed without knowing its result.

## 1. Command line

```
node tools/titan/target-picker.mjs rank <run> (--tried <tried.tsv> | --no-history)
     [--sections <file>] [--partial] [--top <n>] [--json <out.json>] [--html <out.html>]
     [--runs-root <dir>] [--tree-root <dir>]
node tools/titan/target-picker.mjs backtest <history.json> [--json <out.json>]
```

| argument | meaning |
|---|---|
| `<run>` | id or path of a run folder, found with `requireRun` (which knows `$TITAN_RUNS_ROOT`); the full path goes to `loadRun` |
| `--tried` | the history file (section 5). One file. Exactly one of `--tried` / `--no-history` is required |
| `--no-history` | rank without history; the second line of every output then says `HISTORY NOT READ` |
| `--sections` | text file, one expected section name per line. Needed only when the run has no `gate-driver/driver.log` |
| `--partial` | rank an incomplete run anyway; every output starts with `PARTIAL` |
| `--top` | groups printed and drawn in the HTML, whole number from 1 up, default 20. The JSON always holds every group |
| `--json`, `--html` | the only files written. No default path |
| `--tree-root` | tree holding `tools/wpt/refs` (reference pictures, HTML only); `resolveTreeRoot` |
| `<history.json>` | the reduced past-waves file (section 8) |

- The table always goes to stdout. There is no default run, history or output.
- `--exp` and `--wave` are refused: this tool reads no plan. `--tried` is a deliberate new input, because several waves are needed at once.
- `rank` exits **0** (computed) or **2** (refused). `backtest` exits **0** when the section 9 rule holds, **1** when it does not,
  **2** when it could not judge.

## 2. Grouping rule

Only failing tests are grouped. Tests are sorted by key (`css/<sec>/<path>.html`) in plain code-unit order (`<`, never `localeCompare`).

**Step 1, name family.** From the key: drop a leading `css/`; drop a final extension made of lowercase letters; drop a final `.tentative`.
In the file name (after the last `/`) remove one trailing block: an optional `-` or `_`, digits, and at most one lowercase letter
(`-001`, `-02a`, `1`). The rest must be non-empty and must not end in `-`, `_` or a digit; otherwise remove nothing. If nothing was removed,
remove a trailing `-x` where x is one lowercase letter. Family = folder + what is left. Write it as a character walk, not a pattern
(code-scan rule). `borders-003-nested` and `x-vertical.optional` stay whole. Tests of one family start in one group.

**Step 2, traits of a document.** For every component:
- `tag <meta.sourceTag>` and `role <meta.role>` when present;
- `has <Type>` for every property type;
- `<Type>=<VALUE>` for every string found anywhere inside the property's `data` that is at most 32 characters, starts with a letter and holds
  only letters, digits, space, `_` and `-`; upper-cased. Object keys, numbers and booleans are not used.

Never use `id`, `name` or `text`. A document's traits are a set.

**Step 3, weights and similarity.** N = documents in the run, passing tests included. n(t) = documents carrying trait t.
Weight `w(t) = ln(N / n(t))`; `w = 0` when n(t) = 1, since it can link nothing.

```
|a| = sqrt( sum of w(t)^2 over a's traits )
similarity(a, b) = ( sum of w(t)^2 over shared traits ) / ( |a| x |b| + 40 )
```
The `+ 40` keeps nearly empty documents apart. A test without a document has similarity 0 to everything.

**Step 4, joining.** Repeat: find the two groups with the highest *average* similarity over all cross pairs; if it is at least 0.60, join
them. Ties (within 1e-12) go to the pair whose first tests sort lowest. Stop when no pair reaches 0.60.

**Step 5, labels.** `linked by` is `single` (one test), `name` (one family) or `mixed` (several families, so joined by document). The group's name is the
family of its first test, plus `+n` for n further families. Families never split, so names are unique. *What they share* = up to three
traits carried by every member and by 2 to N/10 documents, heaviest first, each with its document count; if none, `nothing rare`.

**Result on `wave55-final`** (ran): 1,435 documents, 269 failing tests, **177 groups**: 45 with two or more tests (137 tests, 21 groups
mixed) and 132 single tests. The largest has 9 tests.

**Evidence and limits.** `evidence.md` measured this rule on past waves: fix-mates placed together rose from 9 to 21 of 35 pairs in wave 52, and did not
change in waves 53 and 54 (1 of 4; 10 of 25). My trait list follows its description; its prototype was not saved, but both give 177
groups. The constants 40 and 0.60 were chosen on those waves, with documents saved after the fixes. **Do not tune them.**

**Never join on score closeness.** A draft did, and joined `cssom-prefix-suffix-setter` (wrong text) with `access-from-shadow-dom`
(blank). Under this rule they are in different groups (ran); a test pins it.

**Not used for grouping or order** (evidence in `map/signal-test.md`, `map/run-data.md`): section, platform pattern, veto kind, divergence label,
`lossyReasons`, source tags, distance to the bar, manifest pair scores, "failed in every run". Some appear as columns or hints.

## 3. Order

```
counted(test)  = 0 if every failing cell of the test is tried
                 otherwise the larger of
                   1, and
                   the size of the largest set of the test's failing cells that are
                   not tried and not blank and whose highest and lowest score differ by at most 0.0050
counted(group) = sum over its tests
order          = counted, high to low; then failing cells, high to low; then name of the first test
```

- Compare scores as integers of 0.0001 (`Math.round(ssim * 10000)`, difference <= 50).
- Groups equal on both numbers are tied and share a rank, shown `8=`. The order inside a tie is only alphabetical.
- Every number the order uses is a column in the table.
- **Why "same score" counts more.** A test wrong by the same amount on several platforms may have one upstream cause. Support is weak:
  phones scoring within 0.005 won 7.0% of cells against 2.2%, mostly in wave 52 and not in wave 54. That figure is for the two phones only;
  counting web too is a judgement.
- **Why a tried cell counts 0.** Past redo lanes won 1, 0 and 1 cell. It means "not first", not "impossible"; it stays in `failing` and `tried`.
- **Why blank cells get no same-score credit.** Two empty pictures always score alike, whatever went wrong.
- `counted` is a sorting number. It is **not** a maximum and **not** a forecast. Past fixes sometimes won more. The only true maximum is `failing`.

### Worked example A: `css-writing-modes/ch-units-vrl` (wave55-final, rank 10; recomputed from the run)

| test | web | iOS | Android | tried | largest same-score set | counted |
|---|---:|---:|---:|---|---|---:|
| 001 | 0.9254 | 0.8771 | 0.8744 | - | iOS, Android (0.0027) | 2 |
| 002 | 0.9254 | 0.8771 | 0.8744 | - | iOS, Android (0.0027) | 2 |
| 005 | pass | 0.9420 | 0.9347 | both (missed, wave 52) | - | 0 |
| 006 | pass | 0.9420 | 0.9347 | both (missed, wave 52) | - | 0 |
| 007 | 0.9170 | 0.9110 | 0.9034 | - | none: gaps 0.0060 and 0.0076 | 1 |
| 008 | 0.9170 | 0.9110 | 0.9034 | - | none | 1 |

counted = 2+2+0+0+1+1 = **6**; failing = 3+3+2+2+3+3 = **16**; tried = **4**; blank 0.

### Worked example B: `css-text-decor/text-decoration-inset` (wave55-final, rank 13; recomputed from the run)

| test | web | iOS | Android | tried | counted |
|---|---:|---:|---:|---|---:|
| 005 | pass | 0.8995 | 0.9000 | both | 0 |
| 006 | pass | 0.8987 | 0.8993 | both | 0 |
| 007 | pass | 0.8732 | 0.8579 | - | 1 (gap 0.0153) |
| 008 | pass | 0.8762 | 0.8637 | - | 1 (gap 0.0125) |
| 011 | pass | 0.6999 | 0.6852 | both | 0 |
| 012 | 0.9405 | 0.8932 | 0.8810 | - | 1 |
| 013 | 0.9417 | 0.8968 | 0.9162 | - | 1 |
| 014 | pass | 0.9238 | 0.9230 | both | 0 |
| 025 | 0.4413 | 0.4315 | 0.0000 blank | - | 1 (gap 0.0098) |

counted = **5**; failing = **21**; tried = **8**; blank = **1**. By failing cells it would be second of 177. It has won 0 cells in four waves. With
`--no-history` counted would be 12, because 005, 006 and 014 add 2 each and 011 adds 1.

**Blank rule, small example.** `access-from-shadow-dom` scores 0.9925 on all three platforms, all blank: counted **1**, not 3.

## 4. The table on stdout

Real numbers from the prototype on `wave55-final`; the header wording is binding.

```
TARGET PICKER  run wave55-final  30 of 30 planned sections, manifest of 2026-10-12, 4096 cells scored, 592 failing in 269 tests, 177 groups
History: 33 tried rows read, newest 2026-10-21; 21 failing cells marked tried.
Groups are a guess from test names and similar converted documents. Open the pictures before staffing.
"counted" only sorts this list. It is not a prediction. "failing" is the most a fix could win in the group.
<BACKTEST_NOTE>

rank counted failing tried blank tests  web/iOS/And  score/veto/both  at risk  linked  group
   1      12      12     0     0     6        3/4/5           12/0/0       15  name    css-break/borders
        share: BorderBottomColor=HOTPINK (8), BorderLeftColor=HOTPINK (8), BorderRightColor=HOTPINK (8)
   2       9      25     0     0     9        8/8/9           8/1/16        2  mixed   css-break/block-max-height +1
        share: nothing rare
   3       9       9     0     0     3        3/3/3            0/0/9        0  mixed   css-view-transitions/auto-name-from-id-shadow +2
        share: ViewTransitionName=AUTO (3), ViewTransitionName=NONE (9), tag main (9)
   4       8      12     0     0     4        4/4/4           12/0/0        0  mixed   css-position/position-absolute-root-element-flex +3
   5       8       8     0     0     3        2/3/3            0/8/0       31  mixed   css-counter-styles/cssom/cssom-negative-setter +2
   6       7      12     0     0     4        4/4/4           12/0/0        0  name    css-lists/counter
   7       7       9     0     0     3        3/3/3            2/6/1        6  mixed   css-pseudo/first-letter-exclude-block-child-marker +2
  8=       7       7     0     0     4        0/3/4            7/0/0       62  name    css-ui/box-sizing
  8=       7       7     0     0     3        1/3/3            0/5/2        5  name    css-values/attr-style-sharing
  10       6      16     4     0     6        4/6/6           14/0/2        8  name    css-writing-modes/ch-units-vrl
        tried: 4 cells, missed in wave 52 lane L8 (results/target-picker/map/lane-history.md)
  11       6       7     0     0     5        1/3/3            0/3/4       56  name    css-sizing/aspect-ratio/abspos
  12       6       6     0     0     2        2/2/2            3/0/3        0  mixed   css-view-transitions/clip-path-larger-than-border-box-on-child-of-named-element +1
  13       5      21     8     1     9        3/9/9           19/0/2       30  name    css-text-decor/text-decoration-inset
  14       5      12     0     0     4        4/4/4           12/0/0        0  mixed   css-writing-modes/forms/checkbox-appearance-native-vertical-lr-baseline.optional +3
 15=       5       6     0     0     3        0/3/3            4/0/2        9  name    css-contain/contain-content
```

(`share:` is printed under every row; it is cut here for rows 4 to 15 only. `tried:` appears under rows with tried cells, one line per attempt.)

**Legend, printed under every table, in these words:**

| column | legend text |
|---|---|
| rank | position. `8=` means several groups tie for 8th |
| counted | the sorting number: per test, the untried cells with nearly the same score (within 0.005), at least 1. Not a prediction |
| failing | all failing cells in the group: the most a fix could win here |
| tried | failing cells that an earlier wave aimed at and missed, held back or reverted. They add 0 to counted |
| blank | failing cells where nothing was drawn. They get no same-score credit |
| tests | failing tests in the group |
| web/iOS/And | failing cells per platform |
| score/veto/both | why cells fail: score too low / score fine but a rule fails it / both, so two things must be fixed |
| at risk | passing cells in the group's own tests, in tests of the same name family, or in tests with similar documents (average 0.60 or more). A fix might break them. Not the full risk |
| linked | name = same test name; mixed = similar documents joined different names, check these first; single = one test |
| share | rare features that all tests of the group have, with the number of documents that have them |

**After the legend, in this order:**
1. `Order below rank N means little: M groups count 3 or fewer.` N = the rank number shown on the last group that counts 4 or more; if none counts 4, say `The order means little: no group counts more than 3.`
   On wave55-final: `22`, and 154 groups.
2. `Largest groups not shown above`: up to five groups below the printed rows, by failing cells, one line each.
3. `Nothing drawn`: every test with a blank failing cell, its platforms and its not-applicable tags (15 tests on wave55-final, 5 of them tagged
   `requires-shadow-dom`). One line first: "These are not claimed to share a cause."
4. `Failed only by a rule`: tests whose failing cells all score 0.95 or more, by veto combination (47 tests), headed "Check first whether the rule or the picture is wrong."
5. Unknown and unmatched counts (section 7), each only when not zero.
6. `Not known to this tool: the cause, the files to change, the effort. OPEN means only that no record was found.`

**`<BACKTEST_NOTE>`** is the one line of `target-picker-note.txt`, read by the CLI and passed to the printer. It is a data file because code lines may not name a wave.
It holds one of exactly two strings, chosen after section 9.1 is run:
- `Backtest on waves 52-54: the order did better than chance (a fit to known data, not proof).`
- `Backtest on waves 52-54: the order was NOT shown to beat chance. Use the groups, not the ranks.`

Any other content, or a missing file, is refused (exit 2). Test C11 compares the file with the verdict of the committed fixture.

**Forbidden in any output:** "expected", "probability", "likely", "ceiling", "%" (visible text only; test names and traits excepted). A test checks this.

### The HTML page (`--html`)

One static file, no scripts, no network. For each printed group: its table row in words, `share`, history lines, then one row per test with four pictures side by side
(reference, web, iOS, Android), each captioned `pass 0.9912`, `FAIL 0.8771`, `FAIL 0.9918 (colour)`, `blank` or `not scored`, plus `tried`. Below: at-risk tests with their
scores; `lossyReasons` and not-applicable tags, labelled "hints, not causes"; then four fixed lines that make the page the start of a lane brief:

```
TO DO: open the pictures and say what is wrong.
TO DO: is this one cause? Strike the tests that do not belong.
TO DO: mechanism with file:line, files owned, and a picture check that can fail.
TO DO: which cells should flip, and how sure. "failing" is not a prediction.
```

- Pictures are linked by path relative to the HTML file, never copied: `<run>/sections/<sec>/<CAPTURE_DIRS[platform]>/<stem>.png` (`stemOfKey`, `lanekit.mjs`) and
  `<tree>/` + `browserRef.path`. A missing file shows the words `picture not found` and is counted on stdout.
- Escape every name and trait. The page is for local viewing; it breaks if the run is deleted, and says so in its footer.

## 5. The tried file

`results/target-picker/tried.tsv`, tracked, tab-separated, first line exactly
`test	platform	date	kind	attempt	source	reason`.

| field | rule |
|---|---|
| test | `css/<sec>/<path>.html` |
| platform | `web`, `ios` or `android` |
| date | `YYYY-MM-DD`, the day the wave's results were committed |
| kind | `missed` (predicted to pass, did not), `reverted`, `held` (written, withdrawn before the run), `wall` (recorded as not winnable) |
| attempt, source, reason | short text; none may be empty |

All kinds mean the same for the order. Repeated test + platform + attempt is refused; the same cell under two attempts is fine and counts once.

**First version: 33 rows, 26 distinct cells, 21 of them failing on wave55-final** (ran). Rule: a cell is listed for a wave when it was failing in that wave's opening table and is in
(a) `predictedAndMissed` of `map/lane-history.json`, (b) `probeDecisions.reverted[].withdrawnPredictions` of that wave's
`results/wave<NN>-plan/expectations.json`, or (c) the six cells held in wave 54 (`results/wave54-plan/PLAN.md:1632-1636`). One row per cell and wave; if several apply, the
kind is the first of `reverted`, `held`, `missed`. Dates: wave 52 2026-10-07, 53 2026-10-08, 54 2026-10-10, 55 2026-10-21. Rows by wave: 8, 1, 13, 11.

| wave | cells |
|---|---|
| 52 | `flex-gap-decorations-034` x3; `ch-units-vrl-005`, `-006` iOS and Android; `block-ellipsis-032.tentative` Android |
| 53 | `bidi-lines-001` Android |
| 54 | `hyphenate-character-004` iOS, `-002` web; `backdrop-filter-nested-border-radius-clip-3` Android; `flex-gap-decorations-006` Android; `position-absolute-semi-replaced-stretch-{button,input,other}` Android; `text-decoration-inset-005`, `-006`, `-014` iOS and Android (held) |
| 55 | `hyphenate-character-004` iOS; `text-decoration-inset-005`, `-006`, `-011`, `-014` iOS and Android; `text-decoration-dotted-001`, `-002` iOS |

Some of these (for example `text-decoration-dotted`) were only touched by a reverted unit, not promised. They are included because the rule is simple; the page shows the
reason. **Each wave's closing step must add its rows.** Without that the list repeats failed lanes.

## 6. JSON (`--json`), schema `target-picker/1`

```
{ "schema": "target-picker/1",
  "run": "<as typed>", "partial": false, "generatedAt": "<run manifest>"|null,
  "note": "counted is a sorting number, not a prediction",
  "rule": { "alike": 0.005, "damping": 40, "joinAt": 0.6, "rareShare": 0.1 },
  "read": { "sectionsPlanned": 30, "sectionsRead": 30, "plannedFrom": "driver.log"|"--sections"|null,
            "problems": [ { "section", "why" } ], "scored": {"web","ios","android"}, "failing": 592, "failingTests": 269,
            "documents": 1435, "withoutDocument": [test], "blankUnknown": 0, "vetoUnknown": 0 },
  "history": null | { "file": "<as typed>", "rows": 33, "newest": "2026-10-21", "failingTried": 21,
                      "passingNow": n, "notScored": [ {test, platform} ] },
  "groups": [ { "rank": 10, "tied": false, "name", "linkedBy": "single"|"name"|"mixed", "families": [],
                "counted": 6, "failing": 16, "tried": 4, "blank": 0,
                "platforms": {"web","ios","android"}, "why": {"score","veto","both","unknown"},
                "share": [ { "trait", "documents" } ],
                "atRisk": { "cells": 8, "tests": [ { "test", "similarity"|null, "cells": {platform: ssim} } ] },
                "tests": [ { "test", "counted", "similarityToGroup": 0.71|null, "tags": [], "lossyReasons": [],
                             "cells": { "<platform>": { "ssim", "pass", "vetoes": []|null, "blank": bool|null,
                                                        "tried": [ {date, kind, attempt, source, reason} ] } } } ] } ],
  "nothingDrawn": [ { "test", "platforms", "tags" } ],
  "failedOnlyByRule": [ { "test", "vetoes" } ] }
```

- Every group's numbers can be recomputed from its cells; a test does so. Sum of `failing` over groups = `read.failing`.
- Unknown is `null` and counted, never 0 or false. Two runs on the same input give identical bytes; the JSON has no time of writing.
- Commit this file before a wave is planned: it holds all that the forward check (section 9.3) needs.

`backtest --json` writes `target-picker-backtest/1`: the numbers of section 9 plus, per wave, every winning group with its rank.

## 7. Refusals and warnings

All refusals: exit 2, one line `REFUSED — <message>` on stderr (after the usage line, for a usage error), nothing written. Everything is read and checked before the first write.
`<...>` is filled in.

| situation | message | `--partial` |
|---|---|---|
| `target-picker-note.txt` missing or not one of the two strings | `target-picker-note.txt: not one of the two allowed notes` | still refused |
| no subcommand / unknown one | `no subcommand (rank \| backtest)` / `unknown subcommand "<x>" (rank \| backtest)` | - |
| wrong number of positionals | `rank takes exactly one <run>, got <n>` | - |
| unknown, repeated or valueless flag | the existing wording of `rejectUnknownFlags` / `takeFlag` | - |
| `--exp` / `--wave` | `target-picker reads no plan: --exp / --wave are not accepted` | - |
| neither or both history flags | `say --tried <file> or --no-history (exactly one): without history, lanes that already failed return to the top` | - |
| bad `--top` | `--top must be a whole number from 1 up, got "<x>"` | - |
| `<run>` is a file | `<run> is a file: rank reads a run folder; a cell table cannot show that its run was complete` | - |
| run not found | `requireRun`'s message | - |
| no sections, or 0 scored cells | `<run>: 0 scored cells in <n> sections: nothing was read, so nothing can be ranked` | still refused |
| planned sections unknown | `<run>: no gate-driver/driver.log, so the planned sections are unknown: pass --sections <file> or --partial` | allowed |
| fewer sections than planned | `<run>: <n> of <m> planned sections are present: --partial ranks what is there` | allowed |
| section without manifest, without `wpt.results`, or with listed tests and no cells | `<run>: incomplete sections: <name> (no manifest), ...` | allowed |
| fewer captures than listed tests | `<run>: short captures: <section> <platform> <have>/<want>, ...` | allowed |
| a platform has no scored cells | `<run>: no scored cells on <platform>` | allowed |
| in one section a platform has under half the scored cells of the fullest platform | `<run>: uneven sections: <section> web <a> / ios <b> / android <c>, ...` | allowed |
| results without `browserRef.diffs`, or no failing test has a document | `<run>: another layout: <what is missing>` | still refused |
| tried file missing, wrong header, bad row | `--tried <file>: cannot read` / `: first line is not the expected header` / `: line <n>: <what>` | still refused |
| `--sections` file missing or empty | `--sections <file>: no section names` | still refused |
| output unwritable, a link, inside a run, or over an input | `<flag> <path>: <why>` | still refused |
| history file of another shape | `<file>: not a target-picker-history/1 file: <what>` | - |

**How completeness is judged.** Planned = the *largest* N among all `sections=N` in `gate-driver/driver.log` (the log has several such lines; a re-run may log a smaller one), or the names
in `--sections`, which then must all be present. If both exist, both must hold. Checked on the saved runs: wave54-final, wave55-open, wave55-final give 30 of 30; wave56-open has 2 folders
and 1 manifest of 30; wave35-webmap has no log. The lowest platform share in a complete run is 37 of 48 (`css-counter-styles`), so the one-half limit does not trip.
A gate deliberately started on two sections reads as "2 of 2 planned sections": that is why the count is always printed.

**Printed, not refused** (stdout, and in the JSON):
- `PARTIAL: <every reason above>` as the first line, when `--partial` was needed. If the run is complete, `--partial` changes nothing and no such word appears.
- `History: ... newest <date> is older than this run (<date>): were the last wave's rows added?`
- tried rows whose cell passes now (a count) or is not scored (listed: perhaps a renamed test).
- failing tests without a document (grouped by name only), veto or blank fields missing (unknown).
- `<n> of <m> pictures not found` for `--html`.

**Nothing to pick.** `Nothing to pick: all <n> scored cells pass, in <m> of <m> planned sections on three platforms.` is printed only when the run passed every check above. With
`--partial` and no failures: `No failing cell among the <n> that were read, but the run is PARTIAL: this says nothing about the rest.` Both exit 0.

**Noise.** None is filtered: on one toolchain 0 of 4,096 cells moved (`map/noise.md`). The next full run uses a newer browser for its references, so a cell within 0.001 of the bar may move by itself. The page
marks such cells `within 0.001 of the bar`.

**stdout.** Use `guardStdout` (`lanekit.mjs`): a write error gives exit 2. Known limit: with stdout closed before the start (`>&-`), node reports no error and the exit is 0
(toolkit follow-up W2). Do not promise more.

## 8. Files, owners, interfaces

All code is flat in `tools/titan/`, Node only, at most 300 lines a file, commented as `toolkit-rules.md` asks. **No two builders edit the same file.**

| owner | file | content | lines (estimate) |
|---|---|---|---:|
| A | `target-picker-read.mjs` | run + manifests + documents to one plain object; completeness; tried file | 240 |
| A | `target-picker-read.test.mjs` | tests R1-R9 | 260 |
| A | `results/target-picker/tried.tsv` | section 5 | 34 |
| B | `target-picker-lib.mjs` | pure: family, traits, similarity, joining, counted, order, share, at risk | 230 |
| B | `target-picker-backtest.mjs` | pure: section 9 arithmetic, history file check | 150 |
| B | `target-picker-lib.test.mjs` | tests L1-L13 | 280 |
| B | `target-picker-backtest.test.mjs` | tests B1-B7 | 200 |
| B | `fixtures/target-picker/{history.json, make-history.mjs, goldens.json, README.md}` | below | 101 KB; script 120 |
| C | `target-picker.mjs` | arguments, refusals, writing | 200 |
| C | `target-picker-print.mjs` | pure: table, legend, JSON, note | 240 |
| C | `target-picker-html.mjs` | pure: the page | 150 |
| C | `target-picker-note.txt` | the one-line backtest note | 1 |
| C | `target-picker.test.mjs` | tests C1-C12 | 290 |
| orchestrator | `code-paths.txt` (one exclude line per non-test file above outside `fixtures/` and `results/`), `GATE-TOOLKIT.md` row, test counts in `README.md`, `docs/STATUS.md`, `CLAUDE.md` | last, after A, B, C | - |

B builds first or against the shapes below; A and C can start at once with hand-made objects.

```
// A: throws UsageError (gate-common) for every refusal it owns; never prints.
readRun(runDir, { shownAs, sectionsFile, partial }) -> {
  run, generatedAt, partial, problems: [{section, why}], planned: {n, from}, sectionsRead,
  tests: Map<key, { section, cells: { [platform]: { ssim, pass, vetoes: string[]|null, blank: bool|null } },
                    tags, lossyReasons, refPath }>,            // scored cells only; pass comes from loadRun
  components: Map<key, component[]> }                          // every document, from iterDocs
readTried(file) -> { rows: [{test, platform, date, kind, attempt, source, reason}], newest }
// B: pure, no fs, no process.
familyOf(key)   traitsOf(components) -> Set<string>   traitStats(Map<key,Set>) -> { N, n: Map }
groupTests(keys, traits: Map, stats) -> key[][]
countedOf(cells, isTried) -> number
rankGroups({ tests, traits, stats, triedRows }) -> { groups, nothingDrawn, failedOnlyByRule }, all in the section 6 shape; groups ordered
checkHistory(json) -> throws Error(<what>)            backtest(history, { shuffles, seed }) -> result
```

`loadRun` stays the only judge of scored and pass. The manifests are read a second time only for vetoes, blank, tags, reasons and reference path. Reuse: `requireRun`, `runMain`, `isMain`,
`takeFlag`, `positionals`, `UsageError`, `CAPTURE_DIRS`, `PLATFORMS`, `resolveTreeRoot` (gate-common); `rejectUnknownFlags` (cells); `splitKey` (cell-rows); `iterDocs`, `stemOfKey`, `checkJsonTarget`,
`guardStdout` (lanekit). `checkJsonTarget` names `--json` in its messages: C wraps it so that the right flag is shown, and adds the "over an input" check. Never edit the scorer.

### The committed fixture

`history.json`, schema `target-picker-history/1`, **about 101 KB** (101,208 bytes measured without the won flags and tried lists; hard limit 130 KB):

```
{ "schema": "target-picker-history/1", "sources": [ {file, sha256} ], "documentsFrom": "<run id>", "documents": 1435,
  "traits": [ ["has AspectRatio", 49], ... ],          // name, number of documents in the WHOLE run; only traits used below
  "tests":  [ ["css-break/borders-003.html", [trait index, ...]], ... ],                    // 334 tests
  "waves":  [ { "wave": 52, "cells": [ [test index, web, ios, android], ... ],              // ssim x 10000, null = not failing
                "won": [ [test index, "ios"], ... ], "tried": [ [test index, "ios"], ... ] } ] }
```

| wave | before | won = failing before and passing after | failing cells / tests | won |
|---|---|---|---:|---:|
| 52 | `results/wave52-plan/gate-cells-wave51-fix.json` | the `gained` list of `results/wave52-gate/score-ship-vs-calib.json` | 733 / 332 | 89 |
| 53 | `results/wave54-plan/cells-wave53-open.json` | `results/wave54-plan/cells-wave53-final.json` | 637 / 291 | 13 |
| 54 | `results/wave54-plan/cells-wave54-open.json` | `results/wave55-plan/cells-wave54-final.json` | 624 / 285 | 30 |
| 55 | `results/wave55-plan/cells-wave54-final.json` | run `wave55-final` | 594 / 270 | 2 |

(All counts ran.) Wave 52's 13 gains from corrected reference pictures are left failing and not won. `tried` for a wave holds only rows of `tried.tsv` dated before that wave's own date. Documents come from
run `wave54-final`, so they are **later than the fixes of waves 52-54** and may flatter the grouping. The tables have no blank flag, so the blank rule is **not** exercised by the backtest.
`make-history.mjs` rebuilds the file from those sources and is run by hand, not by CI. `goldens.json` has `"runs": ["wave55-final"]` (the only run a test opens), `"commits": []` and the recorded backtest numbers.

### Unit tests

Test runs are built in a temporary folder and named `prev`, `cur`, `synth-open`; the end-to-end wave is number 97, which does not exist. Tests are top-level `test()` calls, no Python, same count in all four environments.
**Each test must be shown to fail** under the listed change, made on a copy or with digests before and after, noted in one line in the build note.

| id | test name | change that must turn it red |
|---|---|---|
| R1 | `planned sections: the largest sections= line wins` | take the last line |
| R2 | `a planned section that was never created is refused` | count folders only |
| R3 | `no driver log: refused without --sections or --partial` | assume complete |
| R4 | `no manifest, no results, listed tests without cells, short captures: each named` | drop each check in turn |
| R5 | `a missing or uneven platform is refused` | drop the one-half check |
| R6 | `zero scored cells is refused even with --partial` | let partial skip it |
| R7 | `absent veto and blank fields are null and counted` | default to false |
| R8 | `tried file: header, bad row, repeated row, unknown kind are refused` | skip bad rows |
| R9 | `the committed tried file parses: 33 rows, 26 cells` | delete a row |
| L1 | `family: -001, -02a, 1, -a, .tentative; -003-nested and .optional kept` | drop the letter case |
| L2 | `traits: nested keywords, no ids, names, text or numbers` | include `name` |
| L3 | `a rare shared trait joins two families across sections; a common one does not` | all weights 1 |
| L4 | `near-empty documents stay apart` | damping 0 |
| L5 | `average linkage, not best pair` | use the best pair |
| L6 | `every failing test is in exactly one group; input order does not matter` | drop the sort |
| L7 | `counted: 0.0050 counts, 0.0051 does not; a middle score does not bridge` | `<` for `<=`; compare neighbours only |
| L8 | `tried cells add 0 and stay in failing` | ignore the history |
| L9 | `blank cells get no same-score credit, but an untried test counts 1` | ignore blank |
| L10 | `worked examples A and B give 6/16/4 and 5/21/8 from their literal scores` | limit 0.0100 |
| L11 | `order and ties: counted, failing, name` | sort by failing first |
| L12 | `a wrong-text test and a blank test with near-equal scores are not joined` | add a score-closeness join |
| L13 | `at risk: own tests, family, similar documents; passing cells only` | count failing cells |
| B1 | `a perfect order and a reversed order give known results` | reverse the sort |
| B2 | `a tied or cut block gives its proportional share` | take blocks whole |
| B3 | `shuffles are seeded and repeatable` | use `Math.random` |
| B4 | `history counts equal the tracked cell tables of waves 53 and 54` | swap before and after |
| B5 | `the three rules decide the exit code: each alone can fail it` | drop each rule |
| B6 | `committed history reproduces the recorded numbers and verdict` | change 0.60 to 0.50 |
| B7 | `a file of another shape is refused` | skip the check |
| C1 | `made-up wave end to end: table, JSON, page` | drop a column |
| C2 | `every column has a legend row` | delete one |
| C3 | `every refusal: exit 2, one line, no file written` (table-driven over section 7) | return an empty list |
| C4 | `nothing to pick only on a complete run; PARTIAL wording otherwise` | merge the messages |
| C5 | `group numbers recompute from the JSON cells; failing sums to the total` | drop a cell |
| C6 | `forbidden words are absent from table, JSON and page` | add "expected" to the legend |
| C7 | `history is required; --no-history says so in every output` | default to none |
| C8 | `started through a symlink without arguments: exit 2 and usage` | naive main check |
| C9 | `more than 64 KB to a slow reader arrives whole` | `process.exit` |
| C10 | `the page: four pictures per test, missing ones named, names escaped, TO DO lines kept` | skip escaping |
| C11 | `the note file matches the verdict of the committed history` | swap the note |
| C12 | `wave55-final: 177 groups, 592 failing, ranks 10 and 13 as in section 3` (`localRunOrSkip`) | change 0.60 to 0.50 |

Linux: no shell tricks, no locale, plain string comparison, paths passed as arguments or environment values. Run all four environments of `toolkit-rules.md` section 4 and record the `# tests` lines.

## 9. Pre-registered pass rules

Fixed on 2026-12-22 before any code. **I have not run this backtest.** I had read the drafts' backtests of related rules on the same waves (pooled results above chance, carried mainly by wave 52), and the
constants were chosen on these waves. So a pass means "fits the past", never "proven". No constant, wave, budget or limit below may change after a result is seen. A changed rule needs a new
document and only waves not yet seen count for it.

### 9.1 The backtest: does the order rank usefully?

For each wave: group and order its failing cells with the exact rule of sections 2 and 3, using the `history.json` documents and only the tried rows dated before that wave.

- **Budget:** the first **150 failing cells** in rank order, per wave. Tied groups form one block. The block that crosses the budget adds its wins x (cells still free / cells in block).
- **Picker** = wins inside the budget, summed over waves 52, 53 and 54 (132 wins, 1,994 failing cells, 450 cells of budget).
- **Random** = the same groups in random order, same budget, each wave shuffled independently, 10,000 rounds, seeded generator (mulberry32, seed 1).
- **Size** = the same groups ordered by failing cells only (ties as blocks).

| rule | must hold |
|---|---|
| 1. beats chance | Picker > the 95th percentile of Random (value at position 9,500 of the sorted 10,000 sums) |
| 2. not one wave only | Picker over waves 53 and 54 alone > the mean of Random over those two waves |
| 3. earns its extra rule | Picker > Size |

**All three hold: "the order ranks usefully on past data". Exit 0.**
**Any one fails: "it does not". Exit 1.** There is no middle verdict.

If it does not: ship the tool with the second note of section 4, keep the order unchanged as a plain sort, use the groups, pages and history, and do not call the list a ranking of value in any document. Do not search for a
rule that passes.

Printed but **never part of the verdict**: wave 55 (2 wins, too few to judge); each wave alone; the first 20 groups; name families by failing cells. The history is too thin to decide whether documents group better than
names, so this comparison is information only.

Known limit: a group nobody worked on shows 0 wins. The test partly measures agreement with what past planners chose.

### 9.2 The picture check: are groups one cause?

Before the tool is announced as useful for choosing lanes, one reader who did not build it opens the page for `wave55-final` and judges the **first 15 groups with two or more tests**. A group *holds* if at least half its tests, on at
least one platform where they fail, show the same fault. **9 or more of 15 hold: the grouping is usable. 8 or fewer: it is not**, and every table must say `Groups were checked by eye: <n> of 15 held.` That line is printed in either case once the
check is done. This costs no device time. Known doubts to look at: `css-break/borders` (002-005 against 006-007) and `css-break/block-max-height +1`, whose tests share nothing rare. Rank 18 joins a clip path test with a view transition test; it is outside the first 15 but worth a look.

### 9.3 The forward check: the only real evidence

Commit the ranked JSON before a wave is planned; afterwards compare **cells won per lane**, for lanes taken from the first 20 groups against all other lanes that predicted a gain.
Over the next two planned waves:

| result | verdict |
|---|---|
| fewer than 6 picker lanes, or fewer than 3 others | not tested |
| picker lanes win more than 3.5 cells each **and** more than the others | keep it |
| anything else | drop the order; keep groups, pages and history |

3.5 is the past figure: 45 cells from 13 lanes that predicted a gain in waves 53 to 55 (`map/lane-history.md`). Wins inside the first 20 prove nothing once lanes are drawn from there. Done by hand from the
committed JSON in version 1.

## 10. The judges' "must fix" items

| item | answer |
|---|---|
| completeness against an explicit list; refuse without one | section 7 |
| apply it to every run or table read | `rank` reads one run. `backtest` reads only the committed file, whose counts test B4 checks against tracked tables; `make-history.mjs` calls `readRun` without `--partial` for its two runs |
| cell tables as rank input | refused |
| "nothing to pick" only on a proven complete run | section 7 |
| missing or short platform | refused, or PARTIAL |
| never call a smaller number a "ceiling" | the word is forbidden; `failing` is the maximum |
| no agreement or twin credit for blank captures | section 3; own list in section 4 |
| no win range | none anywhere |
| history required, stale history flagged | sections 1 and 7 |
| print section count and manifest date | first line of the table |
| call every backtest a fit | note text, section 9 |
| sort readable from the row | three printed columns, no weights |
| describe groups, no hash ids | name, `share`, `linked` |
| pictures side by side in version 1 | `--html` |
| no join on score closeness; test the setter and shadow pair | section 2, test L12 |
| ship a small tried file; no prose search | section 5 |
| publish the top 15; have a person open the pictures | top 15 in section 4; check in 9.2, **not done yet** |
| list veto-only cells separately | section 4, list 4 |
| closed stdout promise | dropped, limit stated |
| wave 52's old table shape | read only by `make-history.mjs` |
| split the test file; files under 300 lines | section 8 |
| Linux and repeatable order rules | sections 2 and 8 |
| permission for the `CLAUDE.md` count | decision 1 |
| which branch this stacks on | decision 2 |

## 11. Not in version 1

Finding causes, files or effort; picture processing (it might find faults of the page frame, which documents cannot show); win forecasts; reading `docs/BACKLOG.md`; learning weights; a list of passing cells with wrong
pictures; a command for the forward check; editing the scorer.

**Known weak points.** Faults that leave no trace in names or documents stay scattered. 87 of 177 groups count 2 or 3, 66 count 1 and one counts 0, so most of the list is hardly ordered. The tool leans towards tests failing on all
platforms, so phone-only text faults rank lower. A large group with a real common cause but different pictures per phone can count little; the `failing` column and the "largest groups not shown" list are the guard. The task
text gives wave 55 as +26 cells; the score record and the saved runs say 2, and this document uses 2.

## Decisions for the orchestrator

1. **`CLAUDE.md` test count.** New tests change the stamped count in three files, and the staleness check goes red until all are updated. The `CLAUDE.md` edit needs the user's own yes.
2. **Base branch.** The picker needs the shared toolkit (commits 08011659, ab4f9ad7 on this branch). Confirm that it is merged first, or stack the pull request on it.
3. **What happens if 9.1 fails.** Confirm now that the tool still ships, with the "NOT shown to beat chance" note.
4. **Who does the picture check (9.2)**, and that it happens before the tool is recommended for a wave.
5. **Who adds rows to `tried.tsv`** at the end of each wave. The wave instructions need one line for it.
6. **The tried rule.** Cells only touched by a reverted unit are marked tried too (section 5). The alternative is a hand judgement per cell.
7. **Forward check.** Confirm that the next two waves may draw lanes from the list, that at least 3 lanes come from elsewhere, and that the ranked JSON is committed first.

STATUS: COMPLETE
