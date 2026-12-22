# Judge verdict, lens: honesty of the estimate

Designs: `simplest.md`, `evidence.md`, `process.md` (this folder). Terms: a *cell* is one test on one platform; a *gate* is the
closing device run; a *blank capture* is a renderer picture with nothing drawn.

**Winner: process (7/10).** Simplest 6/10, evidence 5/10. None is buildable as written: all three can rank a partial run as
complete or say "nothing to pick" about one.

## What I ran and what I only read

Ran (throwaway scripts in a `mktemp -d` scratch folder, saved runs read only):
- `loadRun` on all five saved runs: wave54-final, wave55-open, wave55-final have 30 sections, 4096 scored cells, 594 / 594 / 592 failing.
  wave56-open: 2 section folders, 1 without manifest, 141 cells, 15 failing. wave35-webmap: 66 folders, 1 without manifest.
- `driver.log` "sections=" lines of the gate runs; per-cell scores, veto flags and pair scores for the named examples.
- A re-implementation of simplest's grouping and ranking. It reproduces 201 groups, 33 multi-test, 19 with 4 or more shared cells,
  43 with 3, `borders` rank 1 (12), `text-decoration-inset` rank 11 (5 of 21).
- A test of simplest's "ceiling" label on the committed cell tables of waves 53-55.

Read: the three designs, the map notes (`run-data.json`, `signal-test.json` and the other JSON files not opened), `gate-driver.sh:252-285`.

**Not verified:** the backtest tables of all three (64.2 of 132; 39.4 / 4.3 / 12.0; 49.5), evidence's range coverage (34 of 41) and ranks,
process's ranks and points. Their prototypes were not saved.

## Numbers checked against the map notes and runs

Hold: 7.0% against 2.2% (phones agreeing; by wave 17.9/4.8, 3.7/0, 3.4/3.5, 0.4/0), 10.2% against 3.0% (near miss), 52 of 134 wins
below 0.93, 7 of 16 multi-test fixes cross sections, 185 of 269 failing tests with no record, wave 55 = +2 cells (not +26),
`ch-units-vrl` scores and pair scores, `block-max-height` pairs 0.41-0.46 (test 004 is 0.97), process's seven blank tests
(all `blankCaptureVsInkedRef` on three platforms), `BACKLOG.md:3829-3830` and `web-tail.md:18`.

Do not hold, or are weaker than stated:
1. Simplest's "shared is a CEILING" is **false**. In wave 54, 5 of 21 won tests won more cells than their test's `shared`, and 3 of 15
   winning groups won more than the group's (`clip-path-filter-order` 2 -> 3, `backdrop-filter-containing-block` 1 -> 2,
   `bidi-lines-001` 0 -> 1).
2. Simplest supports its "alike scores" rule (web included, spread 0.0050) with the 7.0% figure, which was measured on iOS against
   Android only (`signal-test.md` section 4).
3. Evidence's share table has 29 + 11 = 40 groups; the text says "34 of 41 winning groups".
4. Simplest says a top-level run manifest plus the per-section check guards against an aborted gate. It does not: after an abort the
   driver breaks the section loop and then aggregates (`gate-driver.sh:268-275`), and sections never started have no folder.

## Scores and flaws

### process: 7/10

Strengths: no cell forecast ("points" and "ceiling" only); completeness from `driver.log` `sections=30`, the only design that can see
sections that were never created; `OPEN` defined as "no record found"; history required or `HISTORY NOT READ`; unknowns counted;
records with unparsed entries counted.

Flaws:
- s3.1, s0: the `agree` bonus fires on two blank pictures (pair ssim 1.0). The advertised rank 1 (31.5 points) is exactly that:
  21 cells x 1.5 on seven empty captures with several likely causes. The design warns about this in s3.1 and then ranks by it.
- s6: with no `driver.log` it prints "completeness unknown" and still ranks, exit 0, without `--allow-partial`.
- s6: the driver log holds several `sections=` lines (wave55-final has four). Which one counts is not said; a `--resume --sections`
  rerun would log a smaller number.
- s6: "nothing to pick" is allowed when scored > 0 and failing = 0, including under `--allow-partial`.
- s1, s8.3: `check` states no completeness test for the later run. A partial closing run reads as "picker groups won nothing"
  and could trip the stop rule.
- s3.1: judgement weights give decimal "points" that look measured. `near` uses score-band win rates that s2.4 rejects as not
  carrying over, and veto-only cells (40 of 134 wins, 39 of them wave 52) get nothing.
- s4: the hand records it relies on do not exist. Until they do, the withdrawn heading lane ranks higher than shown (s3.3 totals
  assume them). `touched-by-reverted-unit` not changing points also leaves `inset-011` looking never attempted.
- s8: the backtest beats chance only through wave 52 (stated honestly).

### simplest: 6/10

Strengths: smallest surface, no weights, no forecast; history flag mandatory (`--tried` or `--no-history`); refuses a missing or
wrong-shaped record file; states that it chose the rule after seeing the data; reproducible from its text (I did).

Flaws:
- s3, s4, s5: the "CEILING, not a forecast" label is false (above), and it is printed on every table and in the JSON.
- s1, s5: `rank <cells.json>` has no completeness check at all. A table dumped from a partial run ranks as a complete, clean list.
- s5: the top-manifest argument is wrong (above). The section count on the title line has nothing to compare against.
- s5: "Nothing to pick" still prints under `--partial`.
- s2, s4: score twins link blank captures. Rank 2 on wave55-final is three shadow-root tests with nothing drawn.
- s5: a run with a whole platform missing is only "reported" (columns short), then ranked.
- s8: prints `p` and `chance` from `backtest` although s8 itself says p is too small and the rule was picked among about 20.
- s5 "Noise": "no noise filter" ignores the toolchain case (`noise.md` section 4: 0.001, and the next gate uses a newer browser).

### evidence: 5/10

Strengths: best discipline about probability (never printed, unit test forbids the words); "0 if it does not land"; pair-missing is
`unknown`, never agreement; `too few past groups`; backtest against rival and random orders; honest forward test.

Flaws:
- s3, s4: the range "if a fix lands, 3 to 11" is the confident number the history does not support. It comes from 40 groups that
  *won something*, grouped by this prototype on documents saved after the fixes, chosen by people. It assumes the picker's group
  is one cause, which nothing has shown.
- s3 example B: `text-decoration-inset` has FRESH 0 and has won 0 cells in four waves, yet prints "4 to 14". History is ignored by
  the range, which is computed from all failing cells including tried ones. Same for `ch-units-vrl`'s 4 missed cells.
- s1: history is optional (`--tried`, `--plans`); the warning is one header line. The design says itself that without it withdrawn
  groups return to the top ten.
- s5: completeness rests on `--earlier` and `wpt.totalTests`. An aggregated, aborted gate agrees with itself and ranks as complete.
- s3: the primary sort key is the phones-agree signal, "clear in one wave, absent in wave 54". It sends 19-cell
  `block-max-height` to rank 96 on that alone.
- s5: "nothing to pick" can print under `--partial`; agreement counts two blank captures.
- s1: `backtest` states no completeness check on `<after>`; unmeasured cells would count as not won.

## Worth taking from the losers

From simplest: mandatory `--tried`/`--no-history` with refusal of a malformed record; ties marked `=` and "order below rank N means
little"; "Not known to this tool" closing line; the tried column that keeps zero-counted cells visible; cells compared as integers.
From evidence: `unknown` phone class; unmatched history rows listed; web-only and missing-document warnings; `too few` instead of a
number; backtest beside size-only and random orderings; a test that forbids "expected", "probability", "likely"; `--attempted`
in the forward test so unworked groups do not count as failures.

## Must fix before anyone builds

1. Completeness: compare the section set to an explicit expected list (the driver's largest `sections=` value, or a `--sections`
   file). If none is available, refuse unless `--partial`. Apply this to every run or table read: rank, earlier, before, after, later.
2. Cell tables: refuse as `rank` input, or require a section list and check it.
3. "Nothing to pick" only on a run proven complete, with all three platforms scored; never under a partial flag.
4. Refuse, or head the output PARTIAL, when a platform has no or far fewer scored cells than the others in any section.
5. Drop the word "ceiling" for any number smaller than the group's failing cells. The only true ceiling is failing cells.
6. No agreement or twin credit for blank captures (`blankCaptureVsInkedRef`); list them as their own "nothing drawn" class.
7. Print no win range in version 1. If one is kept, move it to `backtest` and label it "share of past groups that won something",
   never beside a group, and never for a group with tried cells.
8. History: require it or say on every table that none was read; warn when the newest record is older than the run being ranked.
9. Print the resolved run folder's section count and the manifest's `generatedAt`, so a wrong or old folder is visible.
10. Call any backtest a fit: all three chose their rule on the waves they score. The only evidence is a list committed before a wave.

STATUS: COMPLETE
