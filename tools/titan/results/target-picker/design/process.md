# Target picker, design from the hand-off side (PROCESS-FIRST)

Written 2026-12-22. Design only; no tool code was written. Paths are relative to `tools/titan/` unless they start with `docs/`.

**Words.** *Cell*: one test on one platform. *Section*: one folder of the browser test suite. *Lane*: a group of tests given to one
builder. *Lane brief*: the page that builder starts from. *Veto*: a rule that fails a cell whatever its picture score.
*Near miss*: a cell that fails on score alone, at 0.93 or more (the bar is 0.95). *Converted document*: the JSON the renderers were
given for one test (`<run>/sections/<sec>/per-test-ir/*.json`). *Record*: a written note that a cell was tried, is a wall, or passes
with a wrong picture. *Phones*: iOS and Android.

**What I ran and what I read.** I read all seven notes under `../map/`. I ran a throwaway prototype of the grouping and formula below
on `wave55-final`, `wave55-open`, `wave54-final` and the committed cell tables of waves 52-54. Every rank, point total and backtest
number here comes from it unless a source is cited. The prototype is not saved.

## 0. The idea in one page

Past planning started from the queue of leftovers, not from the failing cells (`../map/past-mining.md` section 0). The picker reverses that:

1. Take **every** failing scored cell of one complete run.
2. Group tests whose converted documents look alike. The name of a test helps but does not decide.
3. Order groups by failing cells, with three small, stated adjustments. The result is **points for sorting, not predicted wins**.
4. Join the project's own records. A tried cell counts less, a wall counts zero, and the reason is printed on the row.
5. Write a **brief stub** per group: tests, scores, failure kinds, picture paths, passing look-alikes that a fix could break, past
   attempts with source, and an explicit list of what a person still has to find out.

What the prototype put first on `wave55-final`: 7 tests in 4 sections, 21 cells, all failing with a **blank capture** on all three
platforms (`scope-visited`, `access-from-shadow-dom`, `fallbacks-in-shadow-dom`, `shadow-dom-part`, `gradient-eval-predefined-color-spaces`,
`nth-child-in-shadow-root`, `nth-child-of-in-shadow-root`). Their converted documents hold empty boxes. The project had half-noted this:
`docs/BACKLOG.md:3829-3830` says the extractor has no `shadowRoot` support, for three tests of one section. No note listed the cross-section
group. Six of the seven carry the `requires-shadow-dom` tag; the seventh is blank for a different recorded reason (built by a script,
`results/wave52-plan/web-tail.md:18`). So the group is a good lead with one likely stranger in it, and that is the normal quality to expect.

## 1. Command line

```
target-picker.mjs rank <run> (--records <records.json> | --no-records) --json <out.json> --table <out.md>
                  [--runs-root <dir>] [--history-runs <runs.txt>] [--allow-partial]
target-picker.mjs brief <ranked.json> <group-id> --out <brief.md>
target-picker.mjs records --sources <sources.json> --json <records.json>
target-picker.mjs check <ranked.json> <later-run> --json <out.json> [--staffed <ids.txt>] [--runs-root <dir>]
```

| command | reads | writes | purpose |
|---|---|---|---|
| `rank` | one run, records, optional earlier runs | the JSON and the table, both named by the caller | the ranked list |
| `brief` | only the ranked JSON | one Markdown stub | what a lane owner starts from |
| `records` | the wave files listed in `sources.json` | one normalised records file | turns scattered notes into one list |
| `check` | a ranked JSON saved **before** a wave, and the run after it | per-group result | the forward test (section 8) |

Rules.
- `--records` or `--no-records` must be given. Forgetting history must not look like "no history": without it the picker would promote a
  group that failed twice. `--no-records` prints `HISTORY NOT READ` above the table.
- `<run>` is an id or path, resolved by `requireRun` (`gate-common.mjs:76`) and only then passed to `loadRun`, because `score-gate.mjs`
  does not know `TITAN_RUNS_ROOT`.
- `--history-runs` is a text file, one run per line, because repeated flags are refused.
- Unknown, repeated or empty flags are refused (`rejectUnknownFlags`, `cells.mjs:67`). `--exp` and `--wave` are usage errors.
- Every output path is checked before anything is written, and refused inside a run (`checkJsonTarget`, `lanekit.mjs:233`) or on top of an input.
- No default run, no default records, nothing written beside the script.

`sources.json` is per-wave data, passed as a file. Paths are relative to that file:

```json
{ "schema": "titan-picker-sources/1",
  "plans":   [{"label": "<wave label>", "file": "<…>/expectations.json"}],
  "reviews": [{"label": "<wave label>", "file": "<…>/cell-review.json"}],
  "lanes":   ["<…>/lane-history.json"],
  "hand":    ["<…>/records.hand.json"],
  "prose":   ["docs/BACKLOG.md", "<…>/PLAN.md"] }
```

## 2. How groups are formed

### 2.1 The rule

1. **Fingerprint.** For each converted document collect: element tags, component roles, property names outside the common box/text set,
   and keyword values that are not defaults, including keywords nested in a value (for example a gradient's colour space). Lengths and
   numbers are ignored.
2. **Rarity.** A trait weighs `ln(all documents / documents that carry it)`. A paragraph tag weighs almost nothing; `Display=table_cell`
   weighs a lot. All documents count, passing ones too.
3. **Similarity** of two tests: cosine of the weighted traits (0 = nothing shared, 1 = same), plus 0.2 if they share a name family
   (`run-data.md` section 5), capped at 1.
4. **Join.** Start with each failing test alone. Repeatedly join the two groups with the highest *average* similarity while it is at
   least 0.5. Tests are sorted first and ties go to the earliest pair, so output is repeatable. Each test is in exactly one group, so
   no cell is counted twice.
5. **Look-alikes.** Passing tests whose average similarity to the group is at least 0.5. These are the cells a fix may break, and useful
   contrast: why do they pass?

Each member shows its own average similarity to the rest ("fit"), so a stranger can be spotted and dropped.

### 2.2 Evidence for this rule

Measured against the 17 fixes in waves 52-54 that repaired more than one test (`signal-test.json` definitions; that note counts 16, my
join includes one more, so compare within this table only):

| grouping | whole fix in one group | same-fix pairs together | median share of the group that belongs to the fix | largest group |
|---|---:|---:|---:|---:|
| section | 9/17 | 44/85 | 0.21 | 25 |
| name family | 4/17 | 23/85 | 0.80 | 9 |
| **chosen rule** | 7/17 | 39/85 | 0.67 | 8 |

It holds nearly as many fixes as section grouping, in groups a third of the size, and crosses sections. On `wave55-final` it gives 147
groups: 55 with two or more tests (177 tests) and 92 single tests.

Limits, to be printed in the tool's own header:
- The documents used for waves 52-54 were saved **after** those fixes, which may flatter the result (`signal-test.md` section 1).
- I tried four thresholds and two trait sets on the same data. This is a fit, not a blind test.
- 10 of the 17 fixes are still split. Faults of the page frame (one fix touched 5 tests in 5 sections) leave no trace in the document
  and will not be grouped.
- Near-empty documents resemble each other for lack of content. The row says "n of m documents hold no text" so this is visible.

### 2.3 Signals used, and where

| signal | used as | evidence |
|---|---|---|
| document similarity | forms the group | table above; a fix-mate among the 5 nearest for 25 of 33 won tests in wave 52 (`signal-test.md` section 7) |
| name family | +0.2 similarity | two *won* tests of one family always had the same fix (section 2 there) |
| phones agree | weight 1.5 | 7.0% of such cells won against 2.2% (section 4) |
| near miss | weight 1.5 | 10.2% won at 0.93-0.95 against 3.0% below 0.93 (section 5) |
| past attempts | weight 0.5 / 0.25 / 0 | the `text-decoration-inset` family won 0 cells in four waves |
| veto kind, blank capture, platforms, section | columns only | they describe the failure, not its cause |

### 2.4 Signals deliberately not used to group or rank

| signal | why not |
|---|---|
| section, folder | four in five tests in the group are unrelated; 7 of 16 fixes cross sections |
| platform pattern | 7 huge groups; only 62 of 119 all-three failures show the same wrong picture |
| veto kind, divergence label | restate the failure; no better than chance as groups |
| `lossy`, `lossyReasons`, not-applicable tags | weak or no lift inside a section; tags cover 243 of 269 failing tests. Shown in the brief as hints |
| `degenerateFailed`, `novelInkFailed` | on 630 and 166 passing cells |
| "failed in every saved run" | true of all 592 failing cells |
| closeness to the bar as a **filter** | 52 of 134 wins started below 0.93 |
| win rates by score band | wave 52's rates failed on waves 53 and 54 |
| share of look-alikes that fail | I tested it as a weight: it lowered wave 52's yield and helped nowhere |
| group size as a forecast | a ceiling only |
| pictures | section 9 |

## 3. Ranking

### 3.1 Formula

```
points(group) = sum over its failing cells of   near × agree × tried
```

| term | value | plain meaning |
|---|---|---|
| each cell | 1 | one failing cell is one possible win |
| `near` | 1.5 if no veto and score ≥ 0.93, else 1 | only the score has to move, and not far. A vetoed cell never gets this |
| `agree` | 1.5 if both phones fail this test **and** draw the same wrong picture, else 1 | one mistake seen twice. Applies to all failing cells of the test. Same picture = the pair's score ≥ 0.95 and not colour-divergent (`run-data.md` section 4). Pair data missing: 1, counted as unknown |
| `tried` | 1 never; 0.5 after one failed attempt; 0.25 after two or more; 0 for a recorded wall or do-not-target | an attempt is one lane in one wave, however many of its units touched the cell |

Order: points, then cells, then group id. The weights are round numbers chosen by judgement in the direction the evidence points. They are constants in one
exported object, echoed in the JSON. They are **not** probabilities, and the tool never prints "expected wins".

`agree` needs care: 0.95 is easy on a mostly blank page, so it is a mild hint only.

### 3.2 Worked example 1: `css-tables/fixup-dynamic-anonymous-*` (rank 18 of 147, 10.5 points)

Named in wave 52, never staffed. Web passes all three. No vetoes, no failed attempts.

| test | iOS | Android | phones agree? | points |
|---|---|---|---|---:|
| inline-table-001 | 0.9456 near | 0.9440 near | yes (pair 0.9907) | (1.5 + 1.5) × 1.5 = 4.5 |
| inline-table-002 | 0.9456 near | 0.9434 near | yes (pair 0.9898) | (1.5 + 1.5) × 1.5 = 4.5 |
| table-001 | 0.9451 near | passes | no, only one phone fails | 1.5 |

Total **10.5** for 5 cells. Shared rare trait: `Display=table_cell` (20 documents, 7 of them failing). Two passing look-alikes to watch: `static-inside-table-cell` and `fixup-dynamic-anonymous-inline-table-003`.

### 3.3 Worked example 2: `css-text-decor/text-decoration-inset-*` (rank 8 of 147, 15.25 points)

By size alone this family is first. Eight of its tests form this group, 18 cells.

| tests | failing cells | working | points |
|---|---|---|---:|
| 005, 006, 014 | 2 phones each | phones agree; held back in wave 54, reverted in wave 55: 2 × 1 × 1.5 × 0.25 = 0.75 each | 2.25 |
| 007, 008, 011 | 2 phones each | phones differ (pairs 0.8948, 0.8826, 0.8658): 2 each | 6.0 |
| 012, 013 | web and 2 phones each | web is a near miss (0.9405, 0.9417): 1.5 + 1 + 1 = 3.5 each | 7.0 |

Total **15.25**. Without history it would be 22.0 (the first row would be 3.0 each). It stays fairly high because the other 12 cells were never attempted, and that is right, but the row must
say so: `TRIED: 6 of 18 cells, 2 attempts, 0 won`. The six tried cells sit in their own sub-table in the brief.

### 3.4 Status shown on each row

| status | rule |
|---|---|
| `OPEN` | no failed attempt on any cell |
| `TRIED` | some cell has a failed attempt; ranked with the discount |
| `WALLED` | every cell is a wall or do-not-target; 0 points, listed below the ranking with reason and source |

Nothing is dropped. The totals line proves it: cells ranked + cells walled = failing cells.

## 4. Records

`records` turns the sources into rows:

```json
{ "schema": "titan-picker-records/1",
  "sources": [{"file": "…", "kind": "plan", "sha256": "…", "rows": 14}],
  "rows": [{"test": "css/css-text-decor/text-decoration-inset-005.html", "platform": "ios", "kind": "missed",
            "attempt": "<wave label>/<lane>", "reason": "heading 5 px high", "source": "<file>#<key or line>"}],
  "mentions": [{"test": "…", "source": "docs/BACKLOG.md:3829"}],
  "unparsed": [{"file": "…", "entry": "…"}] }
```

| kind | from | changes points? |
|---|---|---|
| `missed` (promised, did not land) | lane history `predictedAndMissed` | yes |
| `held` (fix written, withdrawn before the run) | hand rows; today only in prose (`results/wave54-plan/PLAN.md:1633`) | yes |
| `wall`, `do-not-target` | plan `recordedWall`, `ringFenced`; hand rows | yes, to 0 |
| `touched-by-reverted-unit` | plan `probeDecisions.reverted[].withdrawnPredictions` | **no**: those lists also hold cells never expected to flip |
| `wrong-picture` | picture reviews (`DEGENERATE`), plan degenerate lists | no; feeds the separate list below |
| `named-not-staffed` | hand rows | no; shown as "known since …" |
| mention | full test-name match in the prose files, with file:line | no; a lead to read |

- Names are matched exactly after normalising (`css/` prefix, leading `<path> <platform>` before free text). An entry that cannot be parsed goes to
  `unparsed` and is counted on screen, never skipped silently.
- Two review schemas exist (a list in wave 52, a dictionary later); an unknown shape is refused.
- A listed source that is missing is exit 2. "No walls" may only mean "read, and there were none".
- Mentions under-report, because the prose shortens names ("-002"). The brief says so. 185 of 269 failing tests have no wall or attempt record today, so
  `OPEN` means "no record found", not "never tried", and the legend says exactly that.

**First data file to commit:** a small `records.hand.json`, with the six held cells of wave 54 and the unstaffed groups of wave 52. After that the closing
step of each wave adds its rows. That habit is worth more than any formula change.

**Passing but wrong.** Cells that pass with a wrong picture are printed in their own list after the ranking, with no points: fixing them wins no cell.

## 5. Outputs

### 5.1 The table (`--table`)

```
Target picker: run wave55-final. 30 of 30 sections read, 4096 cells scored, 592 failing in 269 tests.
Records: 5 files read, 0 entries unparsed. Reference browser: chrome-151.0.7922.47.
"Points" only sort this list. They are NOT predicted wins. "Cells" is the most a perfect fix could win.
Groups are a guess from similar converted documents. Open the pictures before staffing.

 #  id      points cells tests  platforms    how they fail             phones  status  watch  what
 1  g3f9a1   31.5    21     7   all three    21 blank                  7 of 7  OPEN      5   access-from-shadow-dom + 6 (4 sections)
 8  g77c20   15.25   18     8   mostly phones 2 near, 16 far           3 of 8  TRIED     8   text-decoration-inset-005 + 7
18  gb05e4   10.5     5     3   phones       5 near                    2 of 2  OPEN      2   fixup-dynamic-anonymous-inline-table-001 + 2
```

(Ids are illustrative; the numbers are from the prototype.)

| column | legend printed under the table |
|---|---|
| id | short fingerprint of the member tests; it changes if the members change |
| points | sorting value, see formula; not a forecast |
| cells | failing cells in the group: the ceiling |
| tests | number of tests |
| platforms | where they fail |
| how they fail | near = score 0.93-0.95, no veto; far = lower score, no veto; vetoed = a rule fails it whatever the score; blank = nothing drawn |
| phones | tests whose iOS and Android pictures match, out of tests where both fail |
| status | OPEN = no failed attempt on record; TRIED = attempted without success; WALLED = recorded as not winnable |
| watch | passing tests with similar documents, which a fix might break |
| what | most typical test, and how many more |

Under each TRIED or WALLED row, one line: attempt, reason, source. Then: walled groups; passing-but-wrong list; single tests in a compact list, so
92 one-test groups do not bury the rest; what was not read.

### 5.2 The JSON (`--json`), schema `titan-target-picker/1`

```
{ schema, run, complete: true|false, sectionsRead: [], sectionsMissing: [{section, why}],
  totals: {scored, failing, failingTests, rankedCells, walledCells},
  inputs: {records: {file, sha256}|null, historyRuns: [], referenceBrowser},
  settings: {near, agree, tried, joinAt, familyBonus},
  unknowns: {pairMissing, documentMissing, vetoFieldMissing},
  groups: [{ id, rank, points, status, cellsCeiling, sections: [], platforms: {web,ios,android},
    failKinds: {near, far, vetoed, blank}, phonesAgree: {yes, no, unknown}, noTextDocuments,
    sharedTraits: [{trait, carriers, failingCarriers}],
    tests: [{test, fit, tags: [], lossyReasons: [], cells: [{platform, ssim, vetoes: [], blank, near, agree, tried, points,
             capture, reference, seenBefore}]}],
    lookAlikes: [{test, fit, cells}], records: [], mentions: [] }],
  passingButWrong: [], notes: [] }
```

Every point is recomputable from its cell row; a test does so.

### 5.3 The brief stub (`brief`)

Sections follow what past briefs needed (`past-mining.md` section 3). **Filled by the tool:** targets with score and failure kind; reference and capture path
per cell; shared traits; look-alikes at risk with current scores; past attempts with reason and source; mentions to read; ceiling.
**Left as marked blanks, never guessed:**

```
TO DO (person or agent): open the pictures and say what is wrong
TO DO: is this one cause? strike the tests that do not belong (lowest fit first: scope-visited 0.73)
TO DO: mechanism with file:line · files owned · units · picture check that can fail
TO DO: predicted cells with confidence. The ceiling (21) is not a prediction.
```

A stub with an unfilled TO DO is not staffable. That sentence is printed at the top.

## 6. Honesty guards

| situation | behaviour |
|---|---|
| run not found, no `sections/`, 0 sections, 0 scored cells | exit 2, one line |
| a section folder without a manifest, or without `wpt.results`, or with listed tests and no cells | exit 2, naming them; with `--allow-partial` it runs, and `PARTIAL: n of m sections` heads every output |
| fewer sections than the run was started with (`sections=30` in `gate-driver/driver.log`) | same. This catches `wave56-open`: 2 folders, 1 manifest, 30 planned |
| no driver log | "completeness unknown" is printed; not assumed complete |
| a run of another layout | results exist but no pair data, or no per-test documents: exit 2 naming the missing part |
| a few documents or fields missing | the test becomes its own group, the field is "unknown", and both are counted on screen; never 0 or false |
| scored > 0 and failing = 0 | the only case that may print "nothing to pick" |
| records missing or malformed | exit 2; `--no-records` is the only way to run without |
| estimate wording | "ceiling" and "points", each with its disclaimer; no "expected", no percentage |
| earlier runs given | a cell whose verdict differs between runs is marked `CHANGED`, not "flaky": two runs may be different code. Noise is 0 on one toolchain |
| browser versions differ between runs | warning, and failing cells within 0.001 of the bar are marked "may move with the browser" |
| stdout closed or full | exit 2 (`guardStdout`, `lanekit.mjs`), files already complete |

Exit codes are 0 and 2 only. The picker has no verdict, so 1 is unused. `check` also returns 0 whatever the outcome; its numbers are the output.

## 7. Files and tests

| file (flat in `tools/titan/`) | content | lines (estimate) |
|---|---|---:|
| `target-picker.mjs` | arguments, reading, writing | 260 |
| `target-picker-groups.mjs` | traits, similarity, joining, look-alikes (pure) | 200 |
| `target-picker-rank.mjs` | points, status, order, `check` arithmetic (pure) | 190 |
| `target-picker-records.mjs` | record adapters and joining (pure) | 230 |
| `target-picker-print.mjs` | table, legend, brief stub (pure) | 240 |
| `target-picker.test.mjs` | command line and refusals | 290 |
| `target-picker-lib.test.mjs` | pure parts | 290 |
| `fixtures/target-picker/` | small synthetic records, `README.md`, `goldens.json` with `runs` and `commits` | under 60 KB |

Reused, not rewritten: `loadRun`, `diffRuns` (scorer of record, not edited), `iterDocs`, `checkJsonTarget`, `guardStdout` (`lanekit.mjs`),
`splitKey`, `watchKey`, and `gate-common.mjs`. Node only, no Python, no image library, so all four test environments run the same tests.
Also needed: exclude lines in `code-paths.txt`, a row in `GATE-TOOLKIT.md`, and the test count in three docs (the `CLAUDE.md` one needs the user's yes).
Speed: the prototype read and grouped a full run in well under a second.

**Unit tests.** A helper builds a run called `synth-open` in a temporary folder, for a wave that does not exist, with 3 sections:
- three tests with the same rare trait in different sections: one group, crossing sections;
- one unrelated test: stays alone;
- hand-computed points: near miss, vetoed cell above 0.95 (no near bonus), phones agreeing, one and two attempts, wall;
- a passing look-alike: listed as watch, adds no points;
- totals: ranked + walled = failing; every failing cell appears once;
- two runs of the tool with files listed in another order give identical bytes;
- each row of the guard table, including the three zero-cell layouts from `toolkit-rules.md` section 7;
- records: both review schemas, free text after a name, unparsed entry counted, two units of one lane count as one attempt;
- the brief keeps its TO DO lines and never contains "expected";
- start through a symlink with no arguments: exit 2 and usage; output over 64 KB to a slow reader is whole.

One extra test uses the real `wave55-final` through `localRunOrSkip`: 592 failing cells ranked, and the two worked examples give 10.5 and 15.25.

**Mutation proof.** For each test, change a copy of the source and show the test fails: drop the `near` veto check; swap average for best-pair joining; let a wall keep points; count units instead of lanes;
treat a missing pair as agreeing; accept a section without a manifest; remove the tie-break. One line per mutation in the build note, with file digests before and after.

## 8. Does the ranking work? The backtest

### 8.1 What saved data shows (prototype, chosen rule and formula)

Take groups in rank order until 150 failing cells are covered, about one large wave's worth. Count cells the wave really won there.

| order | wave 52 | wave 53 | wave 54 | wave 55 | waves 52-54 | random order does as well |
|---|---:|---:|---:|---:|---:|---:|
| **picker** | 37.0 | 0.0 | 12.5 | 1.0 | **49.5** | 2% of the time |
| same groups, size only | 29.0 | 0.0 | 8.8 | 0.0 | 37.9 | 18% |
| name family, size only | 16.0 | 4.1 | 14.0 | 0.0 | 34.1 | 26% |
| section, size only | 20.0 | 0.0 | 1.0 | 0.0 | 21.0 | 78% |
| random order | 18.1 | 3.1 | 7.2 | 0.5 | 28.3 | - |

Read it soberly:
- The pooled result beats chance, but **wave 52 carries it**. Waves 53 and 54 alone: 12.5 against 10.2 by chance, no evidence, and name families did better there (18.1).
- With 100 cells instead of 150 the pooled figure is 31.0 against 19.0; random order does as well 10% of the time.
- Wave 53 is a miss: its best group (6 of 6 cells won) ranked 24th.
- I chose the rule after seeing these waves, the documents are post-fix, and vetoes are not on record for waves 53-54, so `near` there is score only.
- A group nobody worked on always shows 0 wins. The backtest can only punish the picker for that, never reward it.

Wave 55 on `wave55-open`: the one-cell winner `dir-style-02a` is in the group ranked 14 of 147, the other winner in group 86. The failed hyphen lane's group ranks 109.
The withdrawn heading lane's group ranks 5 when only the wave 54 hold is known, a **known failure**: one hold on 6 of 18 cells does not sink a big group.
On `wave55-final`, groups known since wave 52 and never staffed rank 18 (table fix-up), 42 (LCH gradients), 44 (`attr-style-sharing`) and 76 (`position-absolute-center-007`).

### 8.2 Checks before shipping version 1

The real tool must reproduce the table above within rounding; both worked examples; the table fix-up group in the top 20; the blank-capture group in the top 5.
These are regression checks on known data, not proof of value.

### 8.3 The real test, and what would make us say it does NOT work

Save the ranked JSON **before** the next wave's lanes are chosen, commit it, then run `check` on the closing run. Lanes should include at least three picker groups the queue did not name,
otherwise nothing is tested. Stop using the ranking (keep the records and briefs) if any of these holds:

1. After two waves, staffed picker groups win no more cells per lane than lanes taken from the queue.
2. In more than half of the staffed picker groups, the person opening the pictures finds that fewer than half the tests share a cause.
3. Pooled over the next two waves, the cells won inside the first 150 ranked cells do not exceed the 95th percentile of random group order.
4. Any wave wins most of its cells from groups below rank 60 that had no attempt on record.

`check` prints 1, 3 and 4. Item 2 is recorded by hand in the brief. Two waves is a small sample, so a pass is "keep going", not "proven".

## 9. Out of scope for version 1

- **Picture processing.** It could find page-frame faults (ink outside the frame, constant offset), which documents cannot show. But location signals are untested, and the manifest already gives blank captures and frame overflow. Add it only if a forward test misses such a fix.
- Predicted wins, confidence tiers, replay of a fix on saved pictures.
- Naming the cause, file or owner; choosing how many lanes to run; lane effort (history has only S/M/L).
- Reading walls out of prose automatically. Mentions give file:line for a person to judge.
- Learning weights from results. Two productive waves of forward data are needed first.
- Editing the scorer, or treating a measuring question (coverage-ratio-only vetoes) as a renderer fault.

## 10. Risks

1. The grouping evidence rests on one strong wave and post-fix documents.
2. Records are thin (185 of 269 failing tests have none), so `OPEN` will sometimes be wrong until waves write their rows.
3. A tidy brief may be trusted too early. The TO DO lines and the "not staffable" sentence are the defence.
4. A large family with a few failed attempts still ranks high (section 3.3). The row says so; a person must weigh it.
5. Adding a test can reshape groups between runs, so ids are not stable across runs; `check` matches by cells, not ids.

STATUS: COMPLETE
