# Target picker, design "simplest thing that ranks"

Terms. **Cell**: one test on one platform. **Failing cell**: scored and not passing, as `score-gate.mjs` `loadRun` says. **Score**: picture similarity to the browser reference; the bar is 0.95. **Veto**: a rule that fails a cell whatever its score. **Lane**: a group of tests given to one builder. **Record**: a plan file (`expectations.json`) listing the units a wave tried and reverted.

## 0. The design in short

1. Take every failing cell of one run.
2. Put two failing tests in one group if they have the same **name stem** or are **score twins** (rule in section 2).
3. Sort groups by **shared cells**: failing cells, not already tried and reverted, that score alike across platforms within a test.
4. Print the table, how much was read, and that the numbers are ceilings.

There are no learned weights, images, converted documents or win probabilities. The ranking uses only `{score, pass}` per cell, so it also runs on the cell tables already committed for past waves. That is why it can be backtested on waves 52-54 and not just on wave 55, which has two wins.

**What was measured.** I ran the ranking as a throwaway script; the tool itself does not exist. On saved data the top 20 groups held more wins than chance in waves 52, 53 and 54 (64.2 of 132 wins against 36.7), and none of wave 55's 2. I chose the rule after seeing this data, so this is a fit, not a proof (section 8).

## 1. Command line

```
node tools/titan/target-picker.mjs rank <run|cells.json> (--tried <a.json,b.json> | --no-history)
     [--earlier <run|cells.json>] [--top <n>] [--json <out>] [--partial] [--runs-root <dir>]
node tools/titan/target-picker.mjs backtest <before> <after> (--tried <...> | --no-history)
     [--ignore <cells.txt>] [--top <n>] [--json <out>] [--runs-root <dir>]
```

| argument | meaning |
|---|---|
| `<run>` | run id or path, resolved by `gate-common.mjs` `requireRun` (searches `--runs-root`, this tree, `$TITAN_RUNS_ROOT`), then read by `loadRun` |
| `<cells.json>` | a table written by `cells.mjs dump --json`. Chosen when the argument is an existing regular file |
| `--tried` | comma-separated records. Reads only `probeDecisions.reverted[].withdrawnPredictions` |
| `--no-history` | says on purpose that no record is read. One of the two is required, because history moves a group from rank 1 to rank 11 (section 3) |
| `--earlier` | an older run. Adds verdict changes to the output; never changes a rank |
| `--ignore` | cells whose flips are not renderer wins (reference corrections), one `<sec>/<test>.html <platform>` per line |
| `--top` | groups printed on stdout, default 20. The JSON always holds all groups |
| `--partial` | rank an incomplete run anyway, with PARTIAL on the title line |
| `--json` | the only file the tool can write. No default path. Refused inside a run folder or over an input |

Lists use one comma-separated value because the toolkit refuses repeated flags. Exit codes are 0 and 2 only: a ranking has no verdict of its own.

## 2. How groups are formed

Two failing tests are linked if **either** rule holds. A group is everything connected by links.

| rule | exact definition | evidence |
|---|---|---|
| **Name stem** | same folder, and same file name after removing a trailing number with optional letter, or else a trailing `-a` | When two won tests shared a stem they had the same fix every time in waves 52-54 (`map/signal-test.md` section 2) |
| **Score twin** | same section, same set of failing platforms, at least two of them, and scores within 0.001 on every one | Ran: in waves 52-54 it linked 3 pairs of won tests with different stems (all in wave 52), all 3 with the same fix. On wave55-final it links 9 pairs across stems, e.g. `position-fixed-root-element-flex` / `-grid` and `gradient-decreasing-hue-lch` / `-increasing-hue-lch` |

Why the twin rule is limited:
- **Same section only.** On wave55-final the same test across sections gives 24 more pairs, and those I read look unrelated by name, e.g. a fieldset legend with a grid alignment test. Two mostly white pages can score alike by accident.
- **0.001, not wider.** At 0.005 (without the two-platform condition), 4 of 14 linked won pairs had different fixes in wave 52.
- **Two platforms or more.** One matching number is weaker evidence than two. In the backtest it made no difference to the top 20.

wave55-final gives **201 groups** from 269 failing tests; 33 hold more than one test. Each group prints which rule built it. A twin group is a lead to check by opening the pictures, not a finding.

**Known hole.** 7 of the 16 past fixes that repaired several tests spanned sections (`map/signal-test.md` section 2). These rules cannot find them. The 16-pixel frame clip and the blank line drawn for a `<br>` would still appear as scattered small groups.

### Signals deliberately not used

| signal | why not |
|---|---|
| section or folder as the group | about four in five tests in such a group are unrelated |
| set of failing platforms, veto kind, divergence class as the group | median purity about 0.02-0.03 for the first two; divergence restates the failure |
| `lossyReasons`, source tags | lossy at all: lift 0.93 within a section. Tags cover 243 of 269 failing tests |
| distance to 0.95 | 52 of 134 renderer wins started below 0.93. Rates learned on wave 52 failed on 53 and 54 |
| "failed in every earlier run" | true of all 592 failing cells |
| manifest pair scores (phone against phone) | better evidence of agreement, but absent from the committed tables. The score-closeness stand-in was right for 103 of the 108 tests it flagged, and found 103 of 129. Using one rule everywhere keeps the backtest honest |
| similarity of converted documents | the most promising idea for the hole above, but measured only on documents saved after the fixes. Version 2 |
| picture-review verdicts, BACKLOG prose | judgements about a picture, or keyword matches; an upper bound, not a record of an attempt |
| image processing | nothing in the history shows it improves the ranking |

## 3. Ranking

```
shared(test)  = size of the largest set of the test's OPEN failing cells
                whose highest and lowest scores differ by at most 0.0050
shared(group) = sum of shared(test)
order         = shared, largest first; then failing cells, largest first; then name
```

- **Open**: failing and not named in a reverted unit of a `--tried` record.
- **Why "alike" matters**: if web, iOS and Android score the same, one fix upstream may win three cells. If they differ, count one. Phones scoring within 0.005 won 7.0% of cells over four waves, against 2.2% otherwise. That difference did not hold in wave 54, so it is weak support.
- **Why tried cells count zero**: retries have paid little, at most one cell per redone lane. They stay visible in the `tried` column. Two were later won by a redo (`bidi-lines-001`, `backdrop-filter-nested-border-radius-clip-3`), so zero means "not first", not "impossible".
- Scores are compared as integers of 0.0001, the precision they are stored at, so rounding cannot flip a comparison.
- Groups equal on both numbers are really tied: the table marks them `=`. On wave55-final 19 groups have 4 or more shared cells and 43 have exactly 3, so order below rank 19 means little.

### Worked by hand, wave55-final

**`css-break/borders`, rank 1**

| test | web | iOS | Android | largest alike set | shared |
|---|---:|---:|---:|---|---:|
| 002 | pass | 0.9002 | pass | iOS | 1 |
| 003 | 0.9042 | 0.9012 | 0.8993 | all, spread 0.0049 | 3 |
| 004 | 0.9061 | 0.9030 | 0.9011 | all, spread 0.0050 | 3 |
| 005 | 0.9096 | 0.9066 | 0.9047 | all, spread 0.0049 | 3 |
| 006 | pass | pass | 0.8668 | Android | 1 |
| 007 | pass | pass | 0.8668 | Android | 1 |

shared = 1+3+3+3+1+1 = **12**, of 12 failing cells. All 12 fail on score alone. The table also hints that 006 and 007 may be a second bug: they fail only on Android, at another score.

**`css-text-decor/text-decoration-inset`, rank 11**

| test | web | iOS | Android | tried and reverted | shared |
|---|---:|---:|---:|---|---:|
| 005 | pass | 0.8995 | 0.9000 | both | 0 |
| 006 | pass | 0.8987 | 0.8993 | both | 0 |
| 007 | pass | 0.8732 | 0.8579 | no | 1 |
| 008 | pass | 0.8762 | 0.8637 | no | 1 |
| 011 | pass | 0.6999 | 0.6852 | both | 0 |
| 012 | 0.9405 | 0.8932 | 0.8810 | no | 1 |
| 013 | 0.9417 | 0.8968 | 0.9162 | no | 1 |
| 014 | pass | 0.9238 | 0.9230 | both | 0 |
| 025 | 0.4413 | 0.4315 | 0.0000 | no | 1 |

shared = **5**, of 21 failing cells, 8 tried. By failing cells it would be rank 1. Without history shared is 12 (005, 006 and 014 give 2 each, the rest 1 each) and it would be rank 1. It has won 0 cells in four waves.

## 4. Output

### Table (real numbers, wave55-final, rows chosen from the 201)

```
TARGET PICKER   run wave55-final   30 sections, 4096 scored cells, 592 failing in 269 tests
history: 3 records read, 15 failing cells already tried and reverted
"shared" is a CEILING, not a forecast: past fixes often won fewer cells than their group held.

rank shared failing tried tests  score/veto/both  passing  linked by   group
   1     12      12     0     6      12/0/0            15  name        css-break/borders
   2      9       9     0     3       0/9/0             0  score twin  css-counter-styles/counter-style-at-rule/access-from-shadow-dom +2
   3      8      16     0     6      14/0/2             8  name        css-writing-modes/ch-units-vrl
   4      7      19     0     7       6/1/12            2  name        css-break/block-max-height
  11      5      21     8     9      19/0/2            30  name        css-text-decor/text-decoration-inset
17=       4       4     0     2       0/4/0             2  score twin  css-images/gradient/gradient-decreasing-hue-lch +1
17=       4       4     0     2       4/0/0             5  name        css-tables/fixup-dynamic-anonymous-inline-table
```

Legend, printed under every table:

| column | plain meaning |
|---|---|
| rank | position; `17=` means several groups tie for 17th; the order between them is only alphabetical |
| shared | the ranking number: the most cells one fix could plausibly win if the group really has one cause |
| failing | all failing cells in the group |
| tried | failing cells a past wave tried to fix and reverted |
| tests | failing tests in the group |
| score/veto/both | why cells fail: score too low / score fine but a veto / both. A "both" cell needs two things fixed. `unknown` for a cells table |
| passing | passing cells whose tests share a name stem with the group: some of what a fix could break. Not the full risk |
| linked by | name = same test name stem; score twin = same section, near-equal scores; both; single = one test |
| group | first stem, `+n` more stems |

Below the legend come the tests of each printed group with their three scores, then one closing line: "Not known to this tool: the cause, the files to change, the effort. Open the pictures before staffing."

### JSON (`"schema": "target-picker/1"`)

```
{ schema, kind: "rank", run, partial: bool, estimate: "ceiling, not a forecast",
  rule: { alike: 0.005, twin: 0.001, twinMinPlatforms: 2 },
  read: { sections, scored, failing, failingTests, skippedSections: [{section, why}], vetoUnknown },
  history: { read: bool, files: [], triedFailingCells, unmatched: [] },
  earlier: null | { run, newlyFailing: [cell], newlyPassing: [cell], notComparable: n },
  groups: [ { rank, tied, shared, failing, open, tried, passing, linkedBy: "name|twin|both|single",
              why: {score, veto, both, unknown}, stems: [],
              tests: [ { test, shared, cells: { web|ios|android: {ssim, pass, tried, vetoes: []|null} } } ] } ] }
```

`backtest` writes `kind: "backtest"` with `{before, after, top, won, wonInTop, chance, cellsInTop, p, seed, groups: [{rank, shared, failing, won}]}`.
Absent data is `null` and counted, never 0 or false.

## 5. Honesty guards

**Refused: exit 2, one line on stderr, nothing written**

| situation | why |
|---|---|
| no sections, or 0 scored cells | `loadRun` returns zero cells without an error |
| a section folder with no manifest, no `wpt.results`, or tests listed and no cells | wave56-open is a real case. `--partial` overrides |
| no `manifest.json` at the top of the run | the gate driver aggregates after its section loop (`gate-driver.sh:274-275`), so a missing file means the run was cut off or aggregation failed. wave56-open and wave35-webmap lack it. `--partial` overrides. The file being there does not prove completeness: the driver also aggregates after an abort, which is why the per-section check comes first |
| results present, but no test has the expected `browserRef.diffs` keys | another layout |
| a cells table with a row that is not `P 0.1234` / `f 0.1234`, or an unknown platform | another format |
| a `--tried` file that is missing, not JSON, or has no `probeDecisions.reverted` list | must not read as "nothing tried" |
| neither `--tried` nor `--no-history` | see section 3 |
| unknown, repeated or valueless flag; unwritable output; output inside a run or over an input; closed stdout | toolkit rules |

**Reported, not refused**
- Sections with fewer captures than listed tests (`loadRun` `columns` against `testsListed`) are named above the table.
- "Nothing to pick: all N scored cells pass" appears only when scored > 0 and failing = 0.
- The section count is always on the title line. A gate run on purpose with `--sections a,b` finishes normally, so only that count shows it is a subset.
- Tried cells that match no scored cell are counted and listed in the JSON: a renamed test must not silently lose its history.
- Every table repeats that `shared` is a ceiling.

**Noise.** On the same machine and toolchain nothing moved: 0 flips and 0 score changes over 4,096 cells. So there is no noise filter. With `--earlier`, cells whose verdict differs are listed as "changed verdict since `<run>`: a code, reference or toolchain change; this tool cannot tell which". They keep their rank.

## 6. Files

All flat in `tools/titan/`, Node only.

| file | content | lines (estimate) |
|---|---|---:|
| `target-picker.mjs` | arguments, loading, refusals, writing | 190 |
| `target-picker-lib.mjs` | stem, twins, groups, shared cells, backtest arithmetic. No file access | 190 |
| `target-picker-text.mjs` | table, legend, JSON shape. No file access | 130 |
| `target-picker.test.mjs` | unit and end-to-end tests | 290 |
| `fixtures/target-picker/` | `README.md`, `goldens.json` (`runs`, `commits`, backtest file names and expected numbers), `ignore-*.txt` | small |

- Reused: `requireRun`, `runMain`, `isMain`, `takeFlag`, `positionals`, `UsageError` (gate-common); `loadRun` (score-gate); `splitKey`, `watchKey` (cell-rows); `rejectUnknownFlags` (cells).
- Section manifests are read a second time, only for the three veto flags. Pass or fail always comes from `loadRun`.
- Per-wave data arrives as files. No wave number appears on a code line.
- Also needed: three exclude lines in `code-paths.txt`, one row in `GATE-TOOLKIT.md`, and the test count in three docs. The `CLAUDE.md` edit needs the user's agreement.

## 7. Unit tests

Synthetic runs `prev` and `synth-open`, for a wave numbered 97 that does not exist, are built in a temporary folder by the test.

| # | test | mutation that must turn it red |
|---|---|---|
| 1 | stem: `-001`, `-001b`, `-a`, `.tentative`, `-003-nested` kept whole | drop the optional letter |
| 2 | alike: spread 0.0050 counts, 0.0051 does not; a middle score cannot bridge two far ones | `<=` to `<`; compare with the middle value |
| 3 | twin: same section only, same platforms, two or more, 0.0010 yes, 0.0011 no | remove each condition in turn |
| 4 | tried cells give 0 shared and stay in `failing` | ignore the record |
| 5 | order and tie marks | sort by failing first |
| 6 | the two worked examples give 12 and 5 from their literal scores | change 0.005 to 0.004 |
| 7 | end to end on the made-up wave: table, JSON schema, legend names every column | drop a legend row |
| 8 | each refusal in section 5: exit 2, one line, no file written | remove each guard |
| 9 | all passing gives "nothing to pick", exit 0; zero cells gives exit 2 | merge the two messages |
| 10 | absent veto flags become `unknown` | default to false |
| 11 | started through a symlink with no arguments: exit 2 and usage | naive main guard |
| 12 | piped to a slow reader with more than 64 KB of output: complete | use `process.exit` |
| 13 | backtest of waves 52-54 from the tracked cell tables reproduces the stored numbers | swap before and after |
| 14 | wave55-final gives 201 groups and the ranks above; `localRunOrSkip`, so skipped on CI | change the twin limit to 0.005 |

- Mutations are made on a copy, or with the save, digest, edit, restore, verify steps of the toolkit note.
- Test 13 needs only tracked files (`results/wave52-plan/gate-cells-wave51-fix.json`, `results/wave54-plan/cells-wave53-open.json`, `cells-wave53-final.json`, `cells-wave54-open.json`, `results/wave55-plan/cells-wave54-final.json`), so it runs on CI. The first is in an older shape; the test converts it.
- Nothing uses Python, so the no-Python and bare-Python environments exercise the same code. All four environments are run and their test counts recorded.

## 8. Backtest

**Question.** Of the cells a wave really won, how many sat in the top 20 groups ranked from the run *before* it, using only records older than that wave? **Chance** = failing cells in the top 20 x (cells won / cells failing). **p** = how often shuffling the wins among tests with the same number of failing platforms does as well (5,000 shuffles).

Measured with a throwaway script. The 13 wave-52 gains that came from corrected references are left out. wave53-open stands in for wave52-ship (0 flips between them, per the wave-53 gate note).

| wave | won | in top 20 | chance | p |
|---|---:|---:|---:|---:|
| 52 | 89 | 42.7 | 24.2 | < 0.001 |
| 53 | 13 | 6.0 | 3.8 | 0.27 |
| 54 | 30 | 15.5 | 8.8 | 0.02 |
| 55 | 2 | 0.0 | 0.6 | 1.0 |
| 52-54 together | 132 | **64.2** | 36.7 | < 0.001 |

(Fractions come from averaging over ties at the cut.) What each part buys, 52-54 together, in the top 20:

| ranking | won in top 20 | chance | p |
|---|---:|---:|---:|
| name stems, by failing cells | 49.2 | 36.4 | 0.03 |
| name stems, by shared cells | 51.3 | 35.5 | 0.01 |
| stems + twins, by failing cells | 51.1 | 37.1 | 0.01 |
| **stems + twins, by shared cells** | **64.2** | 36.7 | < 0.001 |

Each part helps only a little alone; most of the combined gain is in wave 52.

**Where past lanes ranked**
- Near the top: hyphenate-character 9 cells at rank 3 (wave 54); box-sizing 3 at rank 4 (54); the P3 colour tests 9 at rank 6 (52); `ch-units-vrl` 4 at rank 1 (52); background-attachment 6 at rank 12, tied (53).
- Missed: the single-test wins, mostly ranks 80-210, and wave 54's cross-section `<br>` fix, whose 5 tests are scattered from rank 71 down to the 46-way tie at 164.
- Wave 55's two wins: ranks 22 and 202 (last, because it had been reverted before).
- **A clear failure:** wave 55's withdrawn heading-margin lane, `text-decoration-inset`, ranks **1st** before waves 53, 54 and 55 (level with `borders` on shared cells, ahead on failing cells). No record named it until wave 55 reverted it. The history guard works only after one failure is written down.
- The two groups named in wave 52 and never staffed surface on wave55-final tied at rank 17: the LCH gradients (all 4 cells) and the table fix-up (4 of its 5; the fifth has another stem and one platform, and ranks 161).

**Why this is not proof**
- I compared about 20 variants of the rule on this same data and kept a good one. The p values do not account for that.
- Sibling tests are won together, so p is too small.
- A group nobody worked on shows 0 wins. The test measures agreement with past choices as much as quality.

**What would make us say the picker does not work**
1. *Now, as a regression check:* the built tool does not reproduce the table above, or the pooled count is not above chance.
2. *Forward, the real test.* Commit the ranked JSON before the next wave is planned. Once lanes are chosen with it, "wins in the top 20" proves nothing, because work goes where it points. Compare instead **cells won per lane** for lanes taken from the top 20 against lanes from the backlog queue. The bar is 3.5: waves 53-55 won 45 cells with 13 lanes that predicted a flip.
   - Picker lanes at or below 3.5 cells each over two waves, or below the queue lanes: it does not work; drop it.
   - More than half of the staffed multi-test groups turn out to have several causes: the grouping is wrong, whatever the count.
3. Fewer than 6 picker lanes in two waves: "not enough evidence", not a pass.

## 9. Not in version 1

- Finding causes, files to change, effort, or passing tests with wrong pictures.
- Groups that cross sections. Version 2 candidate: similarity of converted documents, tested first on documents saved *before* a wave.
- Win probabilities or any forecast of cells.
- Reading BACKLOG prose or picture reviews. A small tracked file of known walls would be the right source; it does not exist.
- Replays, image comparison, or writing lane briefs.

## 10. Risks

- Most past fixes for a single test, or across sections, stay low in the list. The picker adds to, and does not replace, looking for shared causes by hand.
- A stem can hold two bugs (`borders` probably does), so `shared` can overstate.
- Score twins can be coincidence.
- `withdrawnPredictions` also names cells a reverted unit merely touched, so a few cells may be marked tried too readily, e.g. `text-decoration-dotted` on iOS.
- The picker favours tests failing on all platforms, so phone-only text bugs rank lower.

## 11. Ran and only read

- **Ran** (scratch scripts, not kept): grouping, ranking and backtest on the tracked tables plus wave54-final, wave55-open and wave55-final; the variant comparison; the ranks and both worked examples; the check of which runs have a top manifest.
- **Only read**: the seven map notes, `score-gate.mjs`, `cells.mjs`, `gate-driver.sh`, the records. Percentages credited to a map note are that note's.
- **Not run**: the tool (not written), any unit test, any test environment.
- Wave 55's gain is taken as +2, not the +26 in the task text: the saved runs show 2.

STATUS: COMPLETE
