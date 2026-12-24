# pixelmatch 7.2.0 → 8.0.0: what moved, and how the thresholds were re-set

Measured 2026-12-24 on the 408 committed baseline pairs (136 components × 3
platform pairs). No device was used.

## In short

- `pixelmatch` counts how many pixels differ between two screenshots. Version 8
  changed the formula that decides when two colours are "different".
- Two thresholds were lowered (made stricter) so that no grey became harder to
  see: **0.25 → 0.23** and **0.02 → 0.019**.
- On the committed baselines this changes **0 pass/fail verdicts and 0 triage
  labels**, both before and after lowering the thresholds.
- Exactly equal sensitivity is **not reachable**. For some bright, saturated
  colours version 8 is weaker at any usable threshold (see "What got weaker").
- **Pixel percentages recorded before this change are not comparable with new
  ones.** That includes every `pixelMismatchedPct`, `pixelPct`, `dpxCur` and
  `dpxStrict` in past wave records, and the `observed.pixelPct` values in
  `cross-platform-expectations.json`.

## The two settings

| name here | where it is used | what it decides | before | now |
|---|---|---|---|---|
| strict (antialiasing detector on) | `compare-screenshots.mjs`, read by `pairRegressed`; the study's `dpxStrict` | fails a pair when more than 2% of pixels are counted | 0.02 | **0.019** |
| loose (antialiasing detector off) | `tools/titan/inject-wpt-block.mjs`; the study's `dpxCur` ("shipping") | WPT triage labels only — `wptPass` does not read it | 0.25 | **0.23** |

Not changed: the 2% pixel limit, SSIM 0.95, ΔE95 5.0, the 3% limit in
`classify-divergence.mjs`, the expectation ledger, every baseline image.

## How far each boundary moved

The boundary is the smallest colour change that gets counted, on a 0–255 scale.
Smaller is stricter. Version 7 gave one number for every starting colour.
Version 8 works in a colour space closer to human vision, so the answer depends
on the starting colour and has to be given as a range. "From black" is what the
old tests pinned.

**Grey shifts, from all 256 starting greys, lighter and darker**

| setting | from black | lowest | highest | greys that got looser |
|---|---:|---:|---:|---:|
| loose, v7 at 0.25 | 66 | 66 | 66 | — |
| loose, v8 at 0.25 (not re-set) | 58 | 58 | **71** | **138** |
| loose, v8 at **0.23** | 54 | 54 | 65 | **0** |
| strict, v7 at 0.02 | 6 | 6 | 6 | — |
| strict, v8 at 0.02 (not re-set) | 2 | 2 | 6 | 0 |
| strict, v8 at **0.019** | 2 | 2 | 6 | **0** |

**One channel at a time, from a 16×16×16 grid of starting colours** (each cell:
range, then how many starting colours got looser / stricter)

| setting | red | green | blue |
|---|---|---|---|
| loose, v7 at 0.25 | 118 | 94 | 198 |
| loose, v8 at 0.25 | 68–248 · 2420 / 2412 | 47–142 · 624 / 5078 | 88–254 · 418 / 2853 |
| loose, v8 at **0.23** | 63–237 · 2140 / 2788 | 43–136 · 470 / 5265 | 81–244 · 258 / 3306 |
| strict, v7 at 0.02 | 10 | 8 | 16 |
| strict, v8 at 0.02 | 1–71 · 3641 / 3470 | 1–37 · 1490 / 5904 | 1–68 · 2194 / 5281 |
| strict, v8 at **0.019** | 1–69 · 3368 / 3756 | 1–36 · 1401 / 6020 | 1–66 · 2048 / 5452 |

## Why 0.23 and 0.019

The rule, applied the same way to both settings — take the largest round
threshold where:

1. no grey needs a bigger shift than it did under version 7, and
2. for red, green and blue separately, at least as many starting colours got
   stricter as got looser.

Loose at 0.25 fails rule 1 (light greys need up to 71 instead of 66) and by a
hair rule 2 for red; 0.235 still fails rule 1; 0.23 passes. It also matters on a
real bug: at 0.25 version 8 counts **0%** of the old iOS brightness bug, where
version 7 counted 0.698%. At 0.23 the 0.698% is back.

Strict at 0.02 passes rule 1 but fails rule 2 for red (3641 looser, 3470
stricter). 0.019 passes both.

Going lower was measured and not taken. The strict setting could drop to 0.015
with no verdict change, but it closes little of the gap below (cyan still needs
61 instead of 10). At 0.012 the *fixed* `Filter_Blur` pair starts failing at
3.885%.

## What got weaker, and is not fixed

Changing one channel of an already bright, saturated colour. Worst cases at the
new strict threshold: adding red to cyan needs 69 (was 10), adding blue to
yellow about 66 (was 16), adding green to magenta about 36 (was 8).

- No usable threshold removes this; it comes from the new formula itself.
- **No other gate catches these shifts.** ΔE2000, the other colour measure here,
  rates them 1–2, against a limit of 5.0. Both formulas are saying a person
  would barely see the change.
- Of the colours the baselines really draw (fills of 50 pixels or more), a red
  shift is looser for 105 of 424 cases, green 9 of 424, blue 24 of 427; the rest
  are the same or stricter.
- On the baseline pairs themselves, no pixel that version 7 counted at the
  strict setting is missed now. At the loose setting one pixel is missed, in
  `005_ATC_DirectionSurvives` Android-web (25 pixels if left at 0.25).

## Baseline pairs, before and after

| | v7 | v8, thresholds not re-set | v8, thresholds re-set |
|---|---:|---:|---:|
| **strict** threshold | 0.02 | 0.02 | **0.019** |
| pairs failing `pairRegressed` | 6 | 6 | 6 |
| … verdicts changed | — | 0 | **0** |
| … triage labels changed | — | 0 | **0** |
| pairs over the 2% limit | 6 | 6 | 6 |
| highest pair not in the ledger | 1.043% | 1.043% | 1.043% |
| pairs whose percentage rose / fell | — | 18 / 0 | 20 / 0 |
| pixels counted over all pairs | 20,735 | 21,463 | 21,574 |
| **loose** threshold | 0.25 | 0.25 | **0.23** |
| … verdicts changed, if it gated | — | 0 | **0** |
| … triage labels changed | — | 0 | **0** |
| pairs whose percentage rose / fell | — | 10 / 2 | 17 / 0 |
| pixels counted over all pairs | 2,486 | 2,673 | 2,743 |

The six failing pairs are the same six in every column, and all six are already
in the ledger: `Sepia_Translucent` ×2, `Neumorphic_Light` ×2,
`Edge_InsetRoundShadow` ×2. The largest rises are among them (for example
`Edge_InsetRoundShadow` Android-web, 2.858% → 3.496%). None now passes, so no
ledger line went stale.

## The threshold study's known bugs

Percent of pixels counted for each recorded bug, on the images from before its
fix. SSIM and ΔE95 do not use pixelmatch and did not change.

| bug | pair | strict v7 → 0.019 | loose v7 → v8 at 0.25 → 0.23 |
|---|---|---|---|
| sepia | iOS-web | 7.507 → 7.507 | 0.164 → 0.164 → 7.123 |
| sepia | iOS-Android | 7.507 → 7.507 | 0.570 → 0.570 → 7.528 |
| blur | iOS-web | 8.059 → 9.184 | 0 → 0 → 0 |
| blur | Android-web | 7.005 → 8.689 | 0 → 0 → 0 |
| blur | iOS-Android | 5.253 → 6.335 | 0.032 → 0.167 → 0.253 |
| brightness | iOS-web | 7.635 → 7.635 | 0.698 → **0** → 0.698 |
| transform order | iOS-web | 1.923 → 1.927 | 2.233 → 2.779 → 2.957 |
| transform order, multi | iOS-web | 1.371 → 1.375 | 1.378 → 1.627 → 1.702 |
| perspective | Android-web | 0.862 → 0.905 | 0.160 → 0.182 → 0.196 |
| neumorphic | iOS-Android | 11.079 → 11.592 | 0 → 0 → 0 |
| neumorphic | iOS-web | 11.232 → 11.757 | 0 → 0 → 0 |

Every candidate threshold set in the study catches the same bugs and newly fails
the same healthy pairs as under version 7. The study's sepia entry records its
loose percentages as a control, so those two numbers were re-recorded.

**The study does not run to the end, before or after this change.** It stops at
its `neumorphic-penumbra` entry: ΔE95 is recorded as 5.34 and today's baselines
give 5.73, outside its 0.3 tolerance. That entry scores the *current* baselines,
which were refreshed on 2026-09-22 (PR 147); pixelmatch is not involved. The
study results here come from a scratch copy that reports the mismatch and
carries on. The stale entry is left for its own change.

## Not measured

- **WPT triage labels on the real corpus.** Captures and browser references are
  not committed. What could be checked: 36 committed WPT web-against-native
  capture pairs, where no pixel count changed. The label reads the percentage
  only as "under 3%"; among the 206 near-miss cells recorded in
  `tools/titan/results/wave52-plan/native-near-misses.census.json`, 50 could depend on that limit and the closest
  sits at 2.476%. A few labels near the limit may change on the next run.
- **Live device runs**, and fixtures with no committed baselines — including the
  four ledger lines for `composition-test.json`.
- Older replay scripts under `tools/titan/results/` (`wave50-S7/replay-misc.mjs`,
  `replay-B11-pairs.mjs`) still say 0.02. They are records of past work and were
  left alone; rerunning them now gives version 8 numbers.

## Run it again

```bash
mkdir old && (cd old && npm pack pixelmatch@7.2.0 && tar xzf pixelmatch-7.2.0.tgz)
node tools/visual/pixelmatch-recalibration.mjs --old old/package/index.js \
  --strict 0.02,0.019,0.015,0.012 --loose 0.25,0.23
```

About 30 seconds.
