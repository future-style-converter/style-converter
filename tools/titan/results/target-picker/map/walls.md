# Where the project records tests that are not winnable, or were already tried

Run measured: `wave55-final` (read-only, other session tree). Cells via `score-gate.mjs` `loadRun`. A "cell" is one test on one platform.

Failing: **269 tests** (fail on at least one platform), 592 failing cells of 4096 scored.

## Headline

There is **no single list of unwinnable tests**. No file says "do not retry" for more than a handful of currently failing tests.

| what counts as "named" | failing tests named | not named |
|---|---:|---:|
| deliberate do-not-target or attempted-and-reverted | 13 | 256 |
| + picture reviews, degenerate lists, refused-exclusion rows (all JSON) | 46 | 223 |
| + BACKLOG wall/revert paragraphs and plan 'Not staffed' (the headline figure) | 84 | 185 |
| + any mention in docs, notes, watchlists | 195 | 74 |
| heuristic not-applicable tags and lossyReasons only | 259 | 10 |
| anything at all | 268 | 1 |

**Uncovered (headline): 185 of 269 failing tests** have no wall / tried record. Without watchlists, all hand-written records together name 149.

## Records

| kind | where | program-readable | tests named | of which failing now | freshness |
|---|---|---|---:|---:|---|
| scorer exclusions applied in the run (scoreExcluded stamps) | tools/titan/inject-wpt-block.mjs (gates :1520-1900); <run>/sections/*/manifest.json browserRef.diffs.*.scoreExcluded | yes | 74 | 1 | wave55-final |
| native-font refusal list | tools/titan/inject-wpt-block.mjs NATIVE_FONT_PARITY_REFUSED_TESTS | yes | 11 | 0 | file last committed 2026-10-07; list from wave 48 |
| refused exclusion tags (stay scored by decision) | tools/titan/inject-wpt-block.mjs REFUSED_EXCLUSION_TAGS; tools/titan/results/wave37-W5-decisions.json rows | yes | 231 | 16 | 2026-08-08; predates the view-transition bake (wave 38), so its pass/fail rows are stale |
| not-applicable tags (keyword rules over test source) | tools/titan/wpt-not-applicable.mjs -> tools/titan/wpt-buckets.json notApplicable (gitignored; read from the other session's tree); also manifest notApplicableTags | yes | 23834 | 243 | bucket file generated 2026-09-07 |
| extractor lossyReasons | <run>/sections/*/manifest.json wpt.results[test].lossyReasons | yes | 740 | 144 | wave55-final |
| recorded wall | tools/titan/results/wave5{3,4,5}-plan/expectations.json recordedWall | yes | 1 | 1 | 2026-10-21 (wave 55) |
| ring-fence (never target) | tools/titan/results/wave55-plan/expectations.json ringFenced; docs/BACKLOG.md:84 | yes | 1 | - | wave 55 |
| degenerate-by-construction / stay-degenerate lists | tools/titan/results/wave5{3,4,5}-plan/expectations.json | yes | 18 | 6 | 2026-10-21 |
| reverted units (attempted and withdrawn) | tools/titan/results/wave5{3,4,5}-plan/expectations.json probeDecisions.reverted[].withdrawnPredictions; wave55-plan/probe-decisions/reverted.json | yes | 36 | 12 | 2026-10-21 |
| per-cell picture reviews (HONEST_FAIL / DEGENERATE) | tools/titan/results/wave52-gate/cell-review.json; wave5{3,4,5}-gate/final/cell-review*.json | yes | 63 | 24 | 2026-10-21 |
| hand verdicts on a 100-cell sample of passing cells | tools/titan/results/wave50-B12/handverdicts.json | yes | 34 | 0 | wave49-final run |
| gate watchlists (targets and must-not-move mixed) | tools/titan/results/wave5*/watchlist*.txt | yes | - | 164 | 2026-10-21 |
| BACKLOG Parked and Known-broken sections | docs/BACKLOG.md:4153-4242 | no (prose) | 0 | 0 | 2026-10-21 |
| BACKLOG wall / revert / parked / declined / NO-GO paragraphs | docs/BACKLOG.md (obligations :242, ranked queue :1274-3846, instrument decisions :3847) | no (prose) | - | 47 | 2026-10-21 |
| BACKLOG any mention | docs/BACKLOG.md | no (prose) | - | 90 | 2026-10-21 |
| wave plans 'Not staffed' sections | tools/titan/results/wave5{2..5}-plan/PLAN.md | no (prose) | - | 25 | 2026-10-21 |
| lane, skeptic and gate notes | tools/titan/results/**/(_note|skeptic|README).md | no (prose) | - | 110 | wave 50-55 |
| STATUS mentions | docs/STATUS.md | no (prose) | - | 34 | 2026-12-21 |
| open walls W1-W5 (skill library) | /Users/dranak/Documents/Projects/Style-Converter/.claude/skills/style-converter-failure-archaeology/SKILL.md:287-295 (main checkout; absent from this worktree) | no (prose) | 0 | - | state as of 2026-07-11 |

### Notes per record

- **scorer exclusions applied in the run (scoreExcluded stamps)**: 209 cells / 74 tests: true 168, native-font-parity 22, absence-only 19. Excluded cells are not scored, so they are never 'failing'; only 1 test fails on another platform.
- **native-font refusal list**: Importable JS set. Refuses iOS and Android only.
- **refused exclusion tags (stay scored by decision)**: requires-view-transitions and requires-print-medium: proposed for exclusion and refused. The view-transition verdict text calls the wall 'REAL'. testsNamed is the row count of pass and fail rows together.
- **not-applicable tags (keyword rules over test source)**: Heuristic capability tags, NOT a verdict that the test is unwinnable. A failing test that carries one is still scored (the tag does not exclude, or the input was delivered).
- **extractor lossyReasons**: Provenance flags; many mean 'baked upstream', not 'cannot win'. Not a do-not-retry record.
- **recorded wall**: Only anchor-position-multicol-007 (android). That cell PASSES (0.9519, degenerate) in wave55-final; the test fails only on other platforms.
- **ring-fence (never target)**: filter-effects/backdrop-filter-basic-blur. Not among the failing tests of wave55-final.
- **degenerate-by-construction / stay-degenerate lists**: Entries carry free text after the test name; parse the leading '<path> <platform>'. Means a pass there would not be faithful.
- **reverted units (attempted and withdrawn)**: Best 'already tried' source: unit, commit, revert commit, rule, cells. Waves 53-55 only. Retryable: several are explicitly RE-QUEUED in BACKLOG obligations (f),(g).
- **per-cell picture reviews (HONEST_FAIL / DEGENERATE)**: Only cells that moved or gained. A judgement of the picture, not of winnability. Two schemas (wave52 list; wave53+ dicts).
- **hand verdicts on a 100-cell sample of passing cells**: None of its non-correct tests fails in wave55-final.
- **gate watchlists (targets and must-not-move mixed)**: Not a do-not-retry record; a line does not say whether the cell was a target or a control. testsNamed not counted.
- **BACKLOG Parked and Known-broken sections**: Mechanism-level (br-clear fold, text-shadow sigma, FlexAutoMinSize, Noto bundling). Names no currently failing WPT test.
- **BACKLOG wall / revert / parked / declined / NO-GO paragraphs**: Matched by keyword plus test-stem. UPPER bound: a paragraph saying 'reverted' can also name tests that are fine.
- **BACKLOG any mention**: Mostly open queue items, i.e. candidates rather than walls.
- **wave plans 'Not staffed' sections**: Deferred with a reason; a few are NO-GO or 'recorded wall'.
- **lane, skeptic and gate notes**: Attempt history in prose.
- **STATUS mentions**: Status narrative.
- **open walls W1-W5 (skill library)**: Pre-WPT fixture walls (Android glyph raster, multicol, scroll timelines, scale clipping). Names no WPT test. The wave SKILL.md names no walls by test.

## Walls that name a cause but no test list (a picker cannot join these)

Read, not exhaustively enumerated: inline-run wall (BACKLOG ranked queue 4, :2673), underline-inset wall (:2729), extraction wall (:4068), scripted or absent-from-wire decorations (7(e2) flex-gap-decorations-006 priced and declined, in wave54-plan/PLAN.md section 5), Android dictionary hyphenation (same section), Android glyph rasterization (skill wall W1). Turning these into a test list needs a human or a per-test cause field.

## Implications for the picker

- Join the JSON records, and show each as a labelled flag with its source and date. Do not silently drop rows: most are judgements about a picture or one attempt, not proof of unwinnability.
- Treat scorer exclusions as already handled (they are outside the denominator).
- Treat not-applicable tags as a hint only: they cover 243 of 269 failing tests, so filtering on them would empty the list.
- A missing bucket file (it is gitignored and absent from this worktree) must be reported as unreadable input, not as "no tags".
- Start a small tracked walls file (test, platform, verdict, reason, wave, source); nothing like it exists today.

## Method and limits

- Ran: a throwaway script in a mktemp scratch folder (loadRun, manifests, JSON records, regex matching of test file stems in prose with `-001 / -003` shorthand expanded).
- Prose counts are estimates. Stem matching misses family nicknames ("the hyphens family") and can over-match inside a paragraph about another test.
- Read only in part: docs/BACKLOG.md was searched, not read whole; STATUS.md and lane notes were matched by script, not read.
- The `testsNamed` figures for the JSON records are counts of distinct tests the script extracted.

Full test lists (named per tier, uncovered) are in `walls.json`.

STATUS: COMPLETE
