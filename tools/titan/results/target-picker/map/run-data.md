# What a saved device run records about each failing cell

Raw tables: `run-data.json` in this folder (`runs[<run>].q1`..`q6`, and `runs[<run>].tests`, one row per failing test with ssim, vetoes, pairs, reasons, family).

Terms. **Cell**: one test on one platform. **Scored**: numeric `ssim` and no `scoreExcluded` (score-gate.mjs:50). **Fails**: scored and `wptPass !== true` (score-gate.mjs:51). **ssim**: picture similarity to the browser reference, pass bar 0.95. **Veto**: a rule that fails a cell whatever its ssim. **Section**: one folder of the browser test suite.

Method. RAN: a throwaway node script that calls `loadRun` for the scored/failing decision and reads the section manifests for detail; it rebuilt every verdict from the recorded fields as a cross-check (0 mismatches in 4096 cells). READ only: the writer code cited below. Nothing was run on a device. In paths below, `inject` = tools/titan/inject-wpt-block.mjs, `metrics` = tools/visual/compare-screenshots-metrics.mjs, `compare` = tools/visual/compare-screenshots.mjs, `extract` = tools/titan/extract-fixture.mjs, `combine` = tools/titan/build-combined-fixture.mjs.

## 0. wave56-open is not a full run

It holds **one finished section, CSS2** (141 scored cells, 15 failing). css-anchor-position was cut off (6 of 48 web captures, no phone captures, no manifest; its log ends "Terminated"), and 28 of 30 sections have no folder. `loadRun` does not complain: it reports the missing section with `hasManifest:false` and never mentions the 28 absent ones. (`diffRuns` against a full run does list all 29 as missing.) All corpus-wide numbers below are therefore wave55-final only; the CSS2 numbers for wave56-open are in section 7.

CSS2 has the same verdicts in both runs, and all 144 captures (48 x 3) are byte-identical, but the detail metrics still differ in every one of the 144 comparisons (largest ssim change 0.0001). The reference pictures were re-rendered by a newer browser (browser-ref.log: wave55-final chrome-151.0.7922.47 from cache, wave56-open chrome-155.0.8059.39 rendered). So a reference can change between runs without any code change.

wave55-final: 30 sections, 1435 test records, 1373 with at least one scored cell (1361 on all three platforms, 11 web only, 1 phones only), 62 with none.

| platform | scored | passing | failing |
|---|---:|---:|---:|
| web | 1372 | 1243 | 129 |
| ios | 1362 | 1131 | 231 |
| android | 1362 | 1130 | 232 |
| total | 4096 | 3504 | 592 |

Unscored cells, all by an exclusion stamp (none missing, none errored):

| reason | cells |
|---|---:|
| web: scoreExcluded=true | 56 |
| ios: scoreExcluded=true | 56 |
| android: scoreExcluded=true | 56 |
| web: scoreExcluded=absence-only | 7 |
| ios: scoreExcluded=absence-only | 6 |
| android: scoreExcluded=absence-only | 6 |
| ios: scoreExcluded=native-font-parity | 11 |
| android: scoreExcluded=native-font-parity | 11 |

## 1. Which platforms fail

269 tests fail somewhere.

| failing on | tests | cells | of those cells, vetoed |
|---|---:|---:|---:|
| all three | 119 | 357 | 194 |
| two phones only | 82 | 164 | 60 |
| web only | 7 | 7 | 3 |
| ios only | 29 | 29 | 6 |
| android only | 29 | 29 | 15 |
| web+ios | 1 | 2 | 0 |
| web+android | 2 | 4 | 0 |
| **total** | 269 | 592 | 278 |

Exactly one phone: 58 tests, 58 cells. **The earlier estimate holds: 357 cells = 119 tests failing on all three.** That is 60% of failing cells. One of the 82 "two phones only" tests has web unscored (excluded), so its web result is unknown, not a pass.

By section:

| section | failing tests | failing cells | tests failing on all three | tests failing on both phones only |
|---|---:|---:|---:|---:|
| css-writing-modes | 21 | 51 | 12 | 6 |
| css-view-transitions | 20 | 49 | 13 | 3 |
| css-break | 23 | 46 | 11 | 1 |
| css-text-decor | 19 | 42 | 6 | 11 |
| css-pseudo | 12 | 30 | 9 | 0 |
| css-images | 12 | 28 | 4 | 8 |
| css-text | 13 | 28 | 6 | 1 |
| css-counter-styles | 9 | 26 | 8 | 1 |
| css-tables | 14 | 24 | 2 | 6 |
| filter-effects | 10 | 23 | 5 | 3 |
| css-lists | 9 | 20 | 4 | 3 |
| css-position | 8 | 20 | 4 | 4 |
| css-values | 8 | 20 | 4 | 4 |
| selectors | 11 | 18 | 2 | 3 |
| css-masking | 6 | 16 | 5 | 0 |
| css-ui | 7 | 16 | 3 | 3 |
| CSS2 | 6 | 15 | 3 | 3 |
| css-anchor-position | 8 | 15 | 2 | 3 |
| css-cascade | 6 | 15 | 4 | 1 |
| css-color | 6 | 14 | 4 | 0 |
| css-contain | 7 | 14 | 0 | 7 |
| css-display | 6 | 14 | 2 | 4 |
| css-multicol | 8 | 14 | 1 | 3 |
| css-backgrounds | 3 | 9 | 3 | 0 |
| css-sizing | 6 | 8 | 0 | 2 |
| css-transforms | 4 | 6 | 1 | 0 |
| css-flexbox | 3 | 5 | 1 | 0 |
| css-gaps | 1 | 2 | 0 | 1 |
| css-grid | 1 | 2 | 0 | 1 |
| css-overflow | 2 | 2 | 0 | 0 |

## 2. Why failing cells fail

| | cells |
|---|---:|
| ssim >= 0.95 but vetoed | 108 (web 25, ios 38, android 45) |
| ssim < 0.95 and also vetoed | 170 |
| ssim < 0.95 only, no veto | 314 (web 73, ios 124, android 117) |
| total failing | 592 |

So 278 of 592 (47%) carry a veto, and for 170 of them raising ssim alone is not enough. 47 tests fail only through vetoes (every failing cell has ssim >= 0.95).

Flags on failing cells (a cell can carry several; the last three never decide a verdict):

| flag | decides the verdict? | on the 108 with ssim >= 0.95 | on the 484 with ssim < 0.95 | on the 3504 passing |
|---|---:|---:|---:|---:|
| presenceFailed | yes | 21 | 30 | 0 |
| colorFailed | yes | 27 | 127 | 0 |
| coverageRatioFailed | yes | 84 | 106 | 0 |
| novelInkFailed | no (switched off) | 24 | 24 | 166 |
| degenerateFailed | no (switched off) | 106 | 435 | 630 |
| blankCaptureVsInkedRef | no (label only) | 23 | 14 | 0 |

Exact veto combination:

| veto | ssim >= 0.95 | ssim < 0.95 |
|---|---:|---:|
| colorFailed | 24 | 64 |
| presenceFailed+coverageRatioFailed | 18 | 9 |
| coverageRatioFailed | 63 | 34 |
| presenceFailed+colorFailed+coverageRatioFailed | 3 | 21 |
| none | 0 | 314 |
| colorFailed+coverageRatioFailed | 0 | 42 |

No other field vetoes: recomputing the verdict from ssim, fuzzy and the first three flags reproduces all 4096 verdicts. `novelInkFailed` and `degenerateFailed` were not armed (they sit on 166 and 630 passing cells; switches at inject:716 and degenerate-veto-probe.mjs:199). `degenerateFailed` is therefore useless as a cause marker: it is on 541 of 592 failing cells, but also on 630 passing ones. The fuzzy allowance some tests declare rescued nobody (0 passing cells below 0.95; 69 failing cells declare one).

How far below 0.95 (exclusive bands):

| distance below 0.95 | ssim-only cells | cumulative | web | ios | android | all 484 below 0.95 |
|---|---:|---:|---:|---:|---:|---:|
| <=0.005 | 23 | 23 | 4 | 13 | 6 | 34 |
| <=0.01 | 22 | 45 | 4 | 9 | 9 | 25 |
| <=0.02 | 28 | 73 | 5 | 14 | 9 | 31 |
| <=0.05 | 63 | 136 | 18 | 22 | 23 | 102 |
| <=0.1 | 70 | 206 | 11 | 28 | 31 | 89 |
| >0.1 | 108 | 314 | 31 | 38 | 39 | 203 |

Tests where every failing cell is veto-free and near the bar: within 0.01, 25 tests / 34 cells; within 0.02, 39 / 53; within 0.05, 63 / 103.

Picture size: 39 failing and 0 passing cells have ink outside the reference frame (`frame.overflowInkPx` > 0). None fails only because of that penalty (0 cells have `ssimRefFrame` >= 0.95 with ssim below). Capture size differs from the reference on 82 failing and 64 passing cells. `lowContentDensity` (both pictures over 85% blank) is on 361 failing and 3046 passing cells: most of the corpus is mostly white, so a high ssim is weak evidence.

## 3. Does carrying a label make failure more likely?

Base rate: 14.5% of scored cells fail. **Lift** = fail % with the label / fail % without. **Lift within section** = failing cells / the number expected if each cell failed at its own section's and platform's rate; it removes "this label is just common in a hard section". Labels are per test, so three cells are not three independent observations; treat anything under about 10 tests as anecdote.

### lossyReasons (what the converter gave up on or pre-computed)

| value | tests | cells | failing | passing | fail % with | fail % without | lift | lift within section |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| em/rem | 141 | 401 | 110 | 291 | 27.4 | 13 | 2.1 | 1.59 |
| inline-run-merged | 353 | 1059 | 91 | 968 | 8.6 | 16.5 | 0.52 | 0.6 |
| body-inherited-baked | 51 | 153 | 67 | 86 | 43.8 | 13.3 | 3.29 | 1.76 |
| percentage | 168 | 504 | 53 | 451 | 10.5 | 15 | 0.7 | 0.71 |
| counter-style-unsupported | 34 | 94 | 37 | 57 | 39.4 | 13.9 | 2.84 | 2.04 |
| generated-content-baked | 45 | 135 | 21 | 114 | 15.6 | 14.4 | 1.08 | 1.08 |
| counter-tree-baked | 31 | 93 | 18 | 75 | 19.4 | 14.3 | 1.35 | 1.36 |
| html-table-presentation-baked | 24 | 72 | 13 | 59 | 18.1 | 14.4 | 1.25 | 1.1 |
| ua-heading-defaults | 12 | 36 | 10 | 26 | 27.8 | 14.3 | 1.94 | 0.95 |
| inline-chain-collapsed | 12 | 36 | 10 | 26 | 27.8 | 14.3 | 1.94 | 0.95 |
| requires-script-mutation | 7 | 21 | 8 | 13 | 38.1 | 14.3 | 2.66 | 1.75 |
| baked-bidi-visual-order | 14 | 40 | 7 | 33 | 17.5 | 14.4 | 1.21 | 0.92 |
| baked-attr | 12 | 36 | 7 | 29 | 19.4 | 14.4 | 1.35 | 1.4 |
| ua-hr-separator-baked | 3 | 9 | 6 | 3 | 66.7 | 14.3 | 4.65 | 2.21 |
| baked-view-transition-tree | 16 | 48 | 6 | 42 | 12.5 | 14.5 | 0.86 | 0.35 |
| attr-invalid-at-computed-value-time | 2 | 6 | 4 | 2 | 66.7 | 14.4 | 4.64 | 4.8 |
| dir-auto-resolved | 3 | 9 | 3 | 6 | 33.3 | 14.4 | 2.31 | 2.25 |
| inline-chain-decoration-dropped | 2 | 6 | 3 | 3 | 50 | 14.4 | 3.47 | 1.71 |
| sampled-animation | 4 | 12 | 1 | 11 | 8.3 | 14.5 | 0.58 | 0.96 |
| ua-link-styling-baked | 9 | 27 | 0 | 27 | 0 | 14.5 | 0 | 0 |
| baked-sibling-index | 1 | 3 | 0 | 3 | 0 | 14.5 | 0 | 0 |
| ua-hr-separator-declined | 1 | 3 | 0 | 3 | 0 | 14.5 | 0 | 0 |
| attr-unresolved | 2 | 6 | 0 | 6 | 0 | 14.5 | 0 | 0 |

Any reason at all (`lossy: true`): 14.6% vs 14.3%, lift 1.02, within section 0.93: **being "lossy" by itself predicts nothing.** The two commonest reasons point the other way: inline-run-merged 0.52, percentage 0.70. Those with enough tests and a lift that survives the section correction: counter-style-unsupported (34 tests, 2.04), body-inherited-baked (51, 1.76), em/rem (141, 1.59). 282 of the 592 failing cells (48%) carry no reason at all. `em/rem` and `percentage` are plain text matches on the authored value (extract:7243-7254), not a statement that anything was lost.

### Boolean test fields

| value | tests | cells | failing | passing | fail % with | fail % without | lift | lift within section |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| postLoadExtracted | 274 | 822 | 164 | 658 | 20 | 13.1 | 1.53 | 1.03 |
| bidiBaked | 14 | 40 | 7 | 33 | 17.5 | 14.4 | 1.21 | 0.92 |
| counterStyleBaked | 34 | 88 | 0 | 88 | 0 | 14.8 | 0 | 0 |
| viewTransitionBaked | 16 | 48 | 6 | 42 | 12.5 | 14.5 | 0.86 | 0.35 |
| structureExtracted | 31 | 93 | 33 | 60 | 35.5 | 14 | 2.54 | 2.26 |
| fontFacesDelivered | 8 | 24 | 0 | 24 | 0 | 14.5 | 0 | 0 |

Only structureExtracted has a clear lift. postLoadExtracted's 1.53 disappears within section (1.03). counterStyleBaked and fontFacesDelivered have zero failing cells.

### divergence (test level) and browserRefDivergence (per cell)

Both are computed from the same picture comparison as the verdict, and the test-level one is the worst label over up to six comparisons (inject:2202-2206). Their lift restates the failure; it is not a cause.

Test level:

| value | tests | cells | failing | passing | fail % with | fail % without | lift | lift within section |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| structural-divergence | 197 | 578 | 305 | 273 | 52.8 | 8.2 | 6.47 | 2.84 |
| mixed | 997 | 2985 | 187 | 2798 | 6.3 | 36.5 | 0.17 | 0.46 |
| color-drift | 54 | 158 | 82 | 76 | 51.9 | 13 | 4.01 | 2.65 |
| glyph-metric-noise | 13 | 39 | 18 | 21 | 46.2 | 14.1 | 3.26 | 2.23 |
| identical | 92 | 276 | 0 | 276 | 0 | 15.5 | 0 | 0 |
| sub-pixel-noise | 20 | 60 | 0 | 60 | 0 | 14.7 | 0 | 0 |

Per cell, the label for that cell's own platform:

| value | tests | cells | failing | passing | fail % with | fail % without | lift | lift within section |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| mixed | 1107 | 2532 | 271 | 2261 | 10.7 | 20.5 | 0.52 | 0.72 |
| structural-divergence | 162 | 317 | 227 | 90 | 71.6 | 9.7 | 7.41 | 3.53 |
| color-drift | 55 | 84 | 56 | 28 | 66.7 | 13.4 | 4.99 | 3.08 |
| glyph-metric-noise | 143 | 264 | 36 | 228 | 13.6 | 14.5 | 0.94 | 0.76 |
| sub-pixel-noise | 489 | 505 | 1 | 504 | 0.2 | 16.5 | 0.01 | 0.02 |
| unknown | 1 | 1 | 1 | 0 | 100 | 14.4 | 6.93 | 2.53 |
| identical | 177 | 393 | 0 | 393 | 0 | 16 | 0 | 0 |

`mixed` covers 271 of 592 failing cells and 2261 passing ones, so it does not sort anything.

### notApplicableTags

These come from scanning the test source, before any rendering. On scored cells they did not exclude the test.

| value | tests | cells | failing | passing | fail % with | fail % without | lift | lift within section |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| requires-form-control-rendering | 130 | 368 | 91 | 277 | 24.7 | 13.4 | 1.84 | 1.38 |
| requires-script-mutation | 158 | 474 | 87 | 387 | 18.4 | 13.9 | 1.32 | 0.96 |
| requires-fragmentation | 143 | 429 | 84 | 345 | 19.6 | 13.9 | 1.41 | 1.05 |
| requires-orthogonal-flow | 105 | 315 | 83 | 232 | 26.3 | 13.5 | 1.96 | 1.23 |
| requires-inline-FC | 119 | 357 | 82 | 275 | 23 | 13.6 | 1.68 | 1.71 |
| requires-pseudo-element-rendering | 117 | 351 | 65 | 286 | 18.5 | 14.1 | 1.32 | 1.13 |
| requires-table-layout | 85 | 255 | 55 | 200 | 21.6 | 14 | 1.54 | 1.22 |
| requires-animation-runtime | 60 | 179 | 54 | 125 | 30.2 | 13.7 | 2.2 | 1.11 |
| requires-document-tree | 75 | 225 | 49 | 176 | 21.8 | 14 | 1.55 | 0.9 |
| requires-containing-block-layout | 115 | 345 | 48 | 297 | 13.9 | 14.5 | 0.96 | 1.36 |
| requires-view-transitions | 45 | 135 | 47 | 88 | 34.8 | 13.8 | 2.53 | 0.97 |
| requires-bundled-font | 45 | 117 | 46 | 71 | 39.3 | 13.7 | 2.87 | 1.73 |
| requires-viewport-canvas | 114 | 342 | 38 | 304 | 11.1 | 14.8 | 0.75 | 0.66 |
| requires-float-layout | 94 | 282 | 37 | 245 | 13.1 | 14.6 | 0.9 | 1.29 |
| requires-shadow-dom | 26 | 78 | 35 | 43 | 44.9 | 13.9 | 3.24 | 2.94 |
| requires-containment | 68 | 204 | 30 | 174 | 14.7 | 14.4 | 1.02 | 0.91 |
| requires-bundled-asset | 38 | 114 | 27 | 87 | 23.7 | 14.2 | 1.67 | 1.76 |
| requires-shared-inline-FC | 51 | 153 | 26 | 127 | 17 | 14.4 | 1.18 | 1.01 |
| requires-anchor-positioning-runtime | 32 | 96 | 15 | 81 | 15.6 | 14.4 | 1.08 | 1 |
| requires-multicol-fragmentation | 42 | 126 | 14 | 112 | 11.1 | 14.6 | 0.76 | 1.14 |
| requires-print-medium | 7 | 21 | 10 | 11 | 47.6 | 14.3 | 3.33 | 3.22 |
| requires-contenteditable | 9 | 27 | 9 | 18 | 33.3 | 14.3 | 2.33 | 2.66 |
| requires-caret-rendering | 7 | 21 | 9 | 12 | 42.9 | 14.3 | 3 | 3.79 |
| requires-hyphenation-dictionary | 9 | 27 | 7 | 20 | 25.9 | 14.4 | 1.8 | 1.33 |
| requires-attr-function | 15 | 45 | 7 | 38 | 15.6 | 14.4 | 1.08 | 1.12 |
| requires-nested-overflow-clip | 23 | 69 | 6 | 63 | 8.7 | 14.6 | 0.6 | 0.81 |
| requires-non-latin-font-parity | 28 | 62 | 6 | 56 | 9.7 | 14.5 | 0.67 | 0.49 |
| wpt-canvas-shape-sensitive | 43 | 129 | 4 | 125 | 3.1 | 14.8 | 0.21 | 0.37 |
| requires-background-attachment-local-runtime | 2 | 6 | 3 | 3 | 50 | 14.4 | 3.47 | 4.83 |
| requires-visited-pseudo | 8 | 24 | 3 | 21 | 12.5 | 14.5 | 0.86 | 1.09 |
| requires-cross-origin | 1 | 3 | 3 | 0 | 100 | 14.4 | 6.95 | 5.04 |
| requires-sub-template | 1 | 3 | 3 | 0 | 100 | 14.4 | 6.95 | 5.04 |
| requires-wpt-server | 1 | 3 | 3 | 0 | 100 | 14.4 | 6.95 | 5.04 |
| requires-calc-size | 22 | 66 | 3 | 63 | 4.5 | 14.6 | 0.31 | 0.33 |
| requires-tree-nesting | 3 | 9 | 2 | 7 | 22.2 | 14.4 | 1.54 | 1.16 |
| requires-gap-decorations | 46 | 138 | 2 | 136 | 1.4 | 14.9 | 0.1 | 1.04 |
| requires-viewport-sized-text-ref | 36 | 108 | 1 | 107 | 0.9 | 14.8 | 0.06 | 0.65 |
| requires-anonymous-box-generation | 6 | 18 | 0 | 18 | 0 | 14.5 | 0 | 0 |
| requires-script-driven-scroll | 2 | 6 | 0 | 6 | 0 | 14.5 | 0 | 0 |
| requires-runtime-selection | 3 | 9 | 0 | 9 | 0 | 14.5 | 0 | 0 |
| requires-font-face | 8 | 24 | 0 | 24 | 0 | 14.5 | 0 | 0 |
| requires-3d-rendering-context-tree | 1 | 3 | 0 | 3 | 0 | 14.5 | 0 | 0 |

Any tag at all: 16.8% vs 6.1%, lift 2.75, but 1.12 within section. With 10+ tests, the ones that survive the correction best: requires-shadow-dom (26 tests, 2.94), requires-bundled-asset (38, 1.76), requires-bundled-font (45, 1.73), requires-inline-FC (119, 1.71).

### nativeParity

Present only on tests with a notApplicable tag (1078 of 1373); `null` means "no tag", not "no agreement". Use `pairs` instead, which every scored test has. Bucketed by lowest/highest pair ssim:

| value | tests | cells | failing | passing | fail % with | fail % without | lift | lift within section |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| min>=0.95 | 905 | 2714 | 213 | 2501 | 7.8 | 27.4 | 0.29 | 0.56 |
| min<0.95, max>=0.95 | 109 | 315 | 177 | 138 | 56.2 | 11 | 5.12 | 3.07 |
| max<0.95 | 64 | 182 | 148 | 34 | 81.3 | 11.3 | 7.17 | 3.55 |
| null (no tag) | 295 | 885 | 54 | 831 | 6.1 | 16.8 | 0.36 | 0.49 |

## 4. Do the platforms agree with each other when they are wrong?

**Agree** = the pair's ssim >= 0.95 and the pair does not trip the scorer's colour rule (any `histogramKL` channel > 0.1 and `labDeltaE.mean` >= 2.3), i.e. the same bars that decide a verdict (inject:671, 848-854, 995-1006). Stricter cut: 0.99. **Relative cut**: (1 - pair ssim) is at most half of the smallest (1 - ssim against the reference) in the group, i.e. clearly closer to each other than to the right answer. The relative cut is needed because on a mostly blank picture 0.95 is easy: passing tests agree 99% of the time by construction.

iOS against Android:

| tests | n | >=0.90 | >=0.95 | >=0.98 | >=0.99 | agree | agree at 0.99 | relative cut |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| both phones fail | 201 | 146 | 130 | 105 | 93 | 127 (63%) | 92 | 130 (65%) |
| .. web passes | 81 | 61 | 50 | 38 | 31 | 48 (59%) | 31 | 47 (58%) |
| .. web fails too (all three) | 119 | 84 | 79 | 66 | 61 | 78 (66%) | 60 | 82 (69%) |
| control: both phones pass | 1100 | 1100 | 1095 | 988 | 903 | 1091 (99%) | 901 | 343 (31%) |

All three pictures, lowest of the three pairs:

| tests | n | >=0.90 | >=0.95 | >=0.98 | >=0.99 | all agree | all agree at 0.99 | relative cut |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| all three fail | 119 | 73 | 64 | 54 | 50 | 62 (52%) | 49 | 64 (54%) |
| control: all three pass | 1093 | 1093 | 1085 | 902 | 779 | 1082 (99%) | 778 | 197 (18%) |

The 119 tests failing on all three split into: 62 where all three agree (186 cells), 16 where only the phones agree and web is wrong differently, 9 where some other pair agrees, 32 where no pair agrees. So **about half (52%) of the all-three group looks like one shared upstream cause; 57 tests (171 cells) do not**. In the phones-only group, 48 of 81 agree (59%).

Of the 62 agreeing tests, 17 fail on ssim alone, 43 fail with one identical veto combination on all three platforms, 2 are mixed. Largest sections: css-view-transitions 13, css-counter-styles 7, css-pseudo 6.

Limits. Agreement is a hint, not proof: two platforms can both show nothing for different reasons, and a shared cause can still look different per platform (different fonts). Pair and reference comparisons are not computed identically: pairs pad the smaller picture so that size differences count (compare:743-779), the reference score is taken on the reference's own frame (inject:467-492). Each pair is one composed picture per test (`components` = 1 everywhere).

## 5. Name families

Rule: folder + file name with a trailing `[-_]?<digits><optional letter>` removed, else a trailing `-<letter>`. Names such as `-003-nested` are not stripped and count as their own family.

**26 families have 2+ failing tests: 86 tests, 179 cells. The other 183 failing tests have no failing sibling, so names alone cannot group two thirds of them.** Failing platforms match in 14 families; ssim matches (spread <= 0.02 on every platform) in 6; both in the same 6, worth only 21 cells. In 9 families every scored member fails. Largest-first:

| family | section | failing/scored | cells | same platforms? | ssim match? | ssim range web / ios / android | what fails it |
|---|---:|---:|---:|---:|---:|---:|---:|
| css-text-decor/text-decoration-inset | css-text-decor | 9/17 | 21 | no: ios+android, web+ios+android | no | 0.4413-0.9417 / 0.4315-0.9238 / 0-0.923 | ssim, colorFailed, coverageRatioFailed |
| css-break/block-max-height | css-break | 7/7 | 19 | no: web+ios+android, android | no | 0.6732-0.6858 / 0.4489-0.4672 / 0.41-0.9655 | ssim, colorFailed, coverageRatioFailed |
| css-writing-modes/ch-units-vrl | css-writing-modes | 6/8 | 16 | no: web+ios+android, ios+android | no | 0.917-0.9254 / 0.8771-0.942 / 0.8744-0.9347 | ssim, colorFailed |
| css-break/borders | css-break | 6/9 | 12 | no: ios, web+ios+android, android | no | 0.9042-0.9096 / 0.9002-0.9066 / 0.8668-0.9047 | ssim |
| css-lists/counter | css-lists | 4/4 | 12 | yes: web+ios+android | no | 0.7779-0.8689 / 0.7235-0.7901 / 0.7291-0.7934 | ssim |
| css-sizing/aspect-ratio/abspos | css-sizing | 5/21 | 7 | no: ios+android, android, ios, web | no | 0.9043 / 0.9027-0.9532 / 0.6409-0.9525 | coverageRatioFailed, colorFailed+coverageRatioFailed |
| css-ui/box-sizing | css-ui | 4/23 | 7 | no: android, ios+android | no | pass / 0.8788-0.945 / 0.8773-0.9489 | ssim |
| css-values/attr-style-sharing | css-values | 3/4 | 7 | no: ios+android, web+ios+android | no | 0.9859 / 0.9445-0.9857 / 0.9447-0.9857 | coverageRatioFailed |
| css-break/block-min-height | css-break | 2/2 | 6 | yes: web+ios+android | no | 0.6899-0.6979 / 0.3982-0.4263 / 0.3584-0.3877 | ssim, colorFailed |
| css-contain/contain-content | css-contain | 3/5 | 6 | yes: ios+android | no | pass / 0.8094-0.8908 / 0.8332-0.8898 | ssim, colorFailed+coverageRatioFailed |
| css-ui/caret-color-block-shape-text-color | css-ui | 2/3 | 6 | yes: web+ios+android | no | 0.8608-0.9674 / 0.8615-0.962 / 0.8631-0.9666 | ssim, coverageRatioFailed |
| css-values/calc-in-media-queries | css-values | 2/2 | 6 | yes: web+ios+android | yes | 0.9997 / 0.9997 / 0.9997 | colorFailed |
| css-writing-modes/abs-pos-border-offset | css-writing-modes | 3/3 | 6 | yes: ios+android | no | pass / 0.3384-0.9361 / 0.3383-0.9276 | ssim |
| css-writing-modes/direction-upright | css-writing-modes | 2/2 | 6 | yes: web+ios+android | no | 0.7002-0.9269 / 0.5491-0.6092 / 0.4896-0.5935 | ssim |
| css-multicol/column-height | css-multicol | 2/13 | 5 | no: web+ios, web+ios+android | no | 0.9092-0.9476 / 0.8804-0.9459 / 0.848 | ssim, colorFailed |
| css-text-decor/text-decoration-dotted | css-text-decor | 2/2 | 5 | no: web+ios+android, ios+android | no | 0.9027 / 0.5318-0.5426 / 0.5459-0.5924 | ssim |
| css-text/hyphens/hyphenate-character | css-text | 3/5 | 5 | no: web+android, ios, ios+android | no | 0.9344 / 0.9428-0.9477 / 0.9249-0.9475 | ssim |
| css-break/block-in-inline | css-break | 4/10 | 4 | yes: ios | yes | pass / 0.9339-0.9459 / pass | ssim |
| css-tables/fixup-dynamic-anonymous-inline-table | css-tables | 2/3 | 4 | yes: ios+android | yes | pass / 0.9456 / 0.9434-0.944 | ssim |
| css-text-decor/text-decoration-subelements | css-text-decor | 2/2 | 4 | yes: ios+android | no | pass / 0.7975-0.9043 / 0.9047-0.916 | ssim |
| css-anchor-position/anchor-position-multicol | css-anchor-position | 2/11 | 3 | no: ios+android, ios | no | pass / 0.9175-0.9398 / 0.9381 | colorFailed, ssim |
| selectors/dir-style | selectors | 2/3 | 3 | no: ios+android, ios | no | pass / 0.8479-0.9455 / 0.8172 | ssim |
| selectors/featureless | selectors | 3/5 | 3 | yes: android | yes | pass / pass / 0.9597-0.9631 | coverageRatioFailed |
| css-break/background-image | css-break | 2/8 | 2 | yes: ios | no | pass / 0.3094-0.5458 / pass | ssim |
| css-transforms/backface-visibility-hidden | css-transforms | 2/5 | 2 | yes: android | yes | pass / pass / 0.9845-0.998 | colorFailed |
| css-writing-modes/img-intrinsic-size-contribution | css-writing-modes | 2/2 | 2 | yes: android | yes | pass / pass / 0.8826 | ssim |

("ssim" in the last column means below 0.95 with no veto. A single number means one failing member on that platform. No family spans two sections.) The per-test ssim values are in the JSON (`q5.table[].tests`).

## 6. Field dictionary

Presence is measured on wave55-final over the 1373 tests with a scored cell and the 4096 scored cells. "All" = present and non-null on every one.

### wpt.results[test]

| field | meaning | written at (inject: unless named) | presence |
|---|---:|---:|---:|
| scoreEligible | false when the whole test is excluded from scoring | 2278 | all |
| bucket | A/B/C convertibility class; A on every scored test. `missing` on one record (css-pseudo/first-letter-of-html-root-refcrash, unscored); `missing-extraction` is a separate stub with no `scoreEligible` (inject:2079), not seen in this run | 2279 | all |
| lossy, lossyReasons | the converter approximated or pre-computed something; reason strings, rolled up over the test | 2280-2281, combine:275-276 | all (array may be empty) |
| postLoadExtracted | the page state after its scripts ran was captured and used | 2285, combine:278-284 | all |
| bidiBaked | right-to-left text order was pre-computed | 2287, combine:291-294 | all |
| counterStyleBaked | list marker text was resolved upstream | 2291, combine:295-300 | all |
| viewTransitionBaked | the boxes are the settled view-transition overlay, not the page | 2300, combine:301-307 | all |
| structureExtracted | the element tree was re-read after scripts ran | 2304, combine:285-290 | all |
| fontFacesDelivered | every font file the test declares was delivered | 2308, combine:308-314 | all |
| specSection | section name | 2309 | all |
| components | ids of the converted top-level components | 2310 | all |
| fuzzy | the tolerance the test itself declares: {maxDifference, totalPixels} each {min,max} | 2311, 594-603 | null on 1248, set on 125 |
| pairs | iOS-Android / iOS-web / Android-web, each {components, ssim (worst), pixelMismatchedPctMean, divergence, sample} | 2146-2165 | all, all three pairs |
| pairs.*.sample | full metric block of that pair: pixelMismatchedCount/Pct, ssim, diffImage, dssim, perChannelSsim, edgeSsim, histogramKL, pHash, labDeltaE, semanticPresence, divergence | compare:1032-1050 | all, except labDeltaE null on 1 test (both Android pairs) |
| browserRef.available, .path | the reference picture existed; its repo-relative path (names the suite commit and canvas revision, not the browser version) | 2313-2315 | all |
| browserRef.diffs | per-platform comparison, below | 2321-2327 | all |
| divergence | worst divergence label over pairs and references; `test-not-applicable` when excluded | 2202-2255 | all |
| browserRefDivergence | {web, ios, android}: each reference comparison's own label | 2330-2336 | all |
| notApplicableTags | source-scan tags for features the harness may not support | 2343, rules in tools/titan/wpt-not-applicable.mjs | all (may be empty) |
| nativeFontParityExcluded | phone platforms excluded because the font is not available there | 2350, 1547-1565 | all (may be empty) |
| absenceOnlyExcluded | platforms whose pass was "both blank" and so was excluded | 2355, 1645-1658 | all (may be empty) |
| nativeParity | {pairs, min, max} of the pair ssims, only for tagged tests | 2363, 1927-1946 | null on 295 |

### browserRef.diffs[web-ref / ios-ref / android-ref]

| field | meaning | written at (inject: unless named) | presence |
|---|---:|---:|---:|
| ssim | similarity to the reference on the reference's frame, with outside ink counted as fully wrong; 4 decimals | 467-492 | all |
| frame | {refW, refH, capW, capH, overflowInkPx, ssimRefFrame = ssim before the outside-ink penalty} | 486-491 | all |
| pixelMismatchedCount / Pct | differing pixels under a loose tolerance (0.25); not the setting the pairs use (0.02), so the two are not comparable | 440-465 | all |
| fuzzyDifferingPixels, fuzzyMaxChannelDelta | exact count of differing pixels and largest channel difference; judged against the test's own tolerance | 494-516 | all |
| dssim | (1 - ssim) / 2 | 518, metrics:51 | all |
| perChannelSsim {r,g,b,a} | ssim per colour channel | 520, metrics:111 | all |
| edgeSsim | ssim of the edge maps | 522, metrics:221 | all |
| histogramKL {r,g,b} | colour distribution distance, blind to position | 519, metrics:66 | all |
| pHash {hex, hammingDistance} | coarse layout fingerprint of the capture, and bits differing from the reference | 521, metrics:158 | all |
| labDeltaE {mean,max,p95} | perceived colour difference, 1 pixel in 4 | 523, metrics:301 | null on 1 cell (transparent capture: css-text-decor/text-decoration-inset-025 android, ssim 0) |
| divergence | one label for the kind of difference | 545, tools/visual/classify-divergence.mjs:167-380 | all |
| colorComposite | ssim minus a colour penalty of at most 0.2; information only | 550, 967-976 | all |
| colorDivergent | a histogramKL channel is over 0.1; input to colorFailed | 551, 995-1007 | all |
| semanticPresence | {aCoveragePct = capture ink %, bCoveragePct = reference ink %, threshold, tolerance}, measured against white. In `pairs.*.sample` it is measured against a dark background instead (metrics:400-415), so it reads about 100% there and is meaningless | 557 | all |
| lowContentDensity | both sides under 15% ink | 564, 804-816 | all |
| novelInk | share of the disagreement painted in colours the reference never uses; `novelClasses` lists up to 3 such colours {rgb, px, deltaE} | 573, tools/titan/novel-ink.mjs:218-234 | all |
| degenerate | what is left of the disagreement after allowing a 4 px shift: `unexplainedInk*` (extra paint), `refDropped*` (missing paint) | 578, tools/titan/degenerate-veto-probe.mjs:167-178 | all |
| captureUniform, refUniform | the single colour [r,g,b,a] if that picture is one flat colour | 581, 584 | set on 43 and 14 cells, else null |
| wptFuzzyMatch | inside the declared tolerance? | 2033, 594-603 | null on 3721 (none declared) |
| presenceFailed | VETO: capture ink under 5% of the reference's | 2036, 923-937 | all |
| colorFailed | VETO: colorDivergent and mean colour difference >= 2.3 | 2043, 848-855 | all |
| coverageRatioFailed | VETO: ink amounts differ by more than 2x either way | 2044, 907-921 | all |
| novelInkFailed | would-be veto, off by default | 2048, 716-723 | all |
| degenerateFailed | would-be veto, off by default | 2050, 729-731 | all |
| blankCaptureVsInkedRef | capture is one flat colour, the reference has ink; label only | 2039, 1717-1732 | all |
| wptPass | the verdict: no veto, and ssim >= 0.95 or fuzzy match | 2053, 645-673 | all scored cells; null on excluded ones |
| composed | the capture was one whole-page picture | 2056 | all, true |
| scoreExcluded | only on unscored cells: true, "native-font-parity" or "absence-only" | 1898, 1561, 1658 | absent by definition |
| error | replaces all metrics if the comparison threw | 2059 | never in this run |
| stitchedComponents | only when the picture was glued from per-component captures | 1996 | never in this run |

Not recorded anywhere in a cell: which component or CSS property is at fault, where in the picture the difference is (no bounding box), and the browser version that rendered the reference (only in browser-ref.log).

## 7. wave56-open, CSS2 only

47 tests scored on all platforms (1 excluded). Failing: web 3, ios 6, android 6 = 15 cells in 6 tests: 3 tests fail on all three (9 cells), 3 on the phones only (6 cells). 2 cells are vetoed at ssim >= 0.95 (one colorFailed; one presenceFailed + coverageRatioFailed), 6 more are vetoed below it, 7 fail on ssim alone (2 within 0.02, 4 within 0.05, 1 within 0.1). Phones agree in 4 of 6 both-phones-fail tests; all three agree in 1 of 3. No family has 2 failing members. Too small to compute a lift from; the tables are in the JSON for completeness only.

| test | web | ios | android |
|---|---:|---:|---:|
| abspos/between-float-and-text.html | pass | 0.9221 (colorFailed) | 0.9527 (colorFailed) |
| borders/border-conflict-style-107.html | 0.9381 | 0.6565 (colorFailed+coverageRatioFailed) | 0.3262 (colorFailed+coverageRatioFailed) |
| cascade/inherit-computed-002.html | 0.6068 (coverageRatioFailed) | 0.5945 (colorFailed+coverageRatioFailed) | 0.5933 (colorFailed+coverageRatioFailed) |
| css-e-notation-test-2.html | 0.9035 | 0.8996 | 0.9002 |
| css21-errata/s-11-1-1b-005.html | pass | 0.9536 (presenceFailed+coverageRatioFailed) | 0.9307 |
| floats-clear/clear-after-top-margin.html | pass | 0.9168 | 0.916 |

## 8. What this means for the picker

1. Refuse or loudly flag a partial run: check every expected section has a manifest. `loadRun` will not do it.
2. Failing on all three platforms is not enough to claim one shared cause. Add the agreement test (section 4) and report the 62-test and 57-test halves separately.
3. Count a cell as winnable only if the fix would also clear its veto; 170 cells need both.
4. Do not rank by `lossy`, `divergence`, `degenerateFailed` or raw lift. Show the test count and the within-section lift next to any label.
5. Name families are a small, precise signal (6 clean families, 21 cells), not the main grouping key.
6. Cause must come from elsewhere (converted output, test source): the manifest has symptoms and provenance labels, not causes.

Open: whether agreeing tests really share a cause (needs a look at the pictures or at past waves' outcomes); how many failing cells a past fix of a labelled group actually won (not measured here).

STATUS: COMPLETE
