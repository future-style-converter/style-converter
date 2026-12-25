TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L15-inline-runs

# L15 inline-runs: builder note

Branch `wave56/L15-inline-runs`, base `campaign/wave56` 9e7de932. Six commits, in this order:

| commit | unit |
|---|---|
| b6dfabc1 | U2-inert-defaults |
| f373a7fc | U5-flex-text |
| cbc933e3 | U1-coloured-span |
| c3964190 | U3-row-br |
| 722a485a | U4-strut |
| 43396fc9 | U6-column-wrap (iOS) |

Dependencies: U3 needs U2 (the `<br>` carries pinned defaults). first-line-inherited-with-transition android needs U1 + U2 + U3 together.
U1, U4, U5 and U6 act only in WPT capture. U2 and U3 act on any host with `meta.runs`; no file under `fixtures/` has one.

## Proof common to all units

No device was run. Nothing below is a device score.

- Compose, `:runtime:testDebugUnitTest`, classes `runtime.core.renderer.*`, `runtime.layout.*`, `runtime.typography.*`: 1504 tests, 0 failures.
- SwiftUI on Mac Catalyst, every class that mentions the renderer, the inline fold, the atom flow or flex: 949 tests, 0 failures (one of them was the uncommitted census).
- Mutation runs: each unit's tests were seen failing with the fix removed, then the files were restored (details per unit).
- Census: the production predicates were run over all 1435 per-test IR files of wave56-open by a temporary test in each runtime (not committed). It carried inherited text properties by a small hand-written walk, not by the renderer's own merge.
- No pinned test was changed.

Limit of the Compose proof: a composable cannot run in the plain JVM tests, so on Android U1, U4 and U5 are proven by the pure function on real IR plus a source check that the renderer calls it. On iOS U1, U3, U4, U5 and U6 are proven by drawing the real IR through ComponentRenderer and reading pixels.

## U2-inert-defaults (built)

- Wrong: the post-load extractor pins computed defaults on every element. The fold's member gates listed property types only, so `Position: STATIC` or a 0px margin refused the paragraph and `Not <span>ignored</span>` became two boxes.
- Changed: new `InertInitialValue.kt` / `.swift` (`holds`), used in `InlineSpanRing.admit` and in the `<br>` and empty-member gates of `InlineRunFold.fold` / `InlineRunFlow.fold`. The check is on the value: RELATIVE, 1px, an opaque background, BLOCK still refuse.
- Tests: `InertInitialValueTest`, `InertInitialValueTests` (3 + 3). With `holds` forced to false: 2 fail on each runtime.
- Predicted: nth-child-of-in-ancestor android + ios, nth-child-of-has ios. Certainty high.
- Also moves: display-contents-first-letter-001 and display-inline-dynamic-001 (both pass; today iOS splits PASS over 2 or 3 lines and Android shows only "P"; after the fold it is one line, as in the reference). css-pseudo/first-letter-001 (passes on both, but with red showing: a pass in name only); the white no-break-space span joins the line. dir-style-01a android (fails today): "Every word in" becomes one text in its row.
- The brief counted 4 carriers. The census finds 6: first-letter-001 and dir-style-01a are the extra ones.
- Stays wrong: the fourth line of nth-child-of-has (empty spans nested three deep) still refuses, as `member-has-children`.

## U5-flex-text (built)

- Wrong: a flex box with text and no elements took the empty-container path, so `align-items: center` did nothing.
- Changed: new `ChildlessFlexText.kt` / `.swift` (`crossPlace`), called in the childless branch of each ComponentRenderer. Row direction, no wrap, definite height, capture only. On the dark stage the web harness keeps such text at the top (visual-test-controls Flex_AlignCenter), so that stays.
- Tests: `ChildlessFlexTextTest`, `ChildlessFlexTextTests` (3 + 3). With the renderer at base: first ink row is 2 instead of at least 15 on iOS; the Compose source check fails.
- `self-end` is the bottom edge like `end` (checker remark, both platforms). One assertion in each test: seen failing without the arm (1 failure per runtime), then 3 tests, 0 failures on Catalyst and green on Compose. The run's only 2 SELF_END documents are grids (grid-abspos-staticpos-align-items-self-end, and its -large-border-padding variant), so no carrier changes.
- Predicted: gradient-analogous-missing-components-004 android + ios. Certainty high. It is the only carrier.

## U1-coloured-span (built)

- Wrong: the block fill stretched a coloured `<span>` over the whole canvas. Android also stretched boxes that declare `display: inline`; iOS already skipped those.
- Changed: new `InlineTagShrinkToFit.kt` / `.swift` (`hugs`), one condition in the block fill of each ComponentRenderer. Claimed only with visible ink of its own, own text, no children but `<br>`, horizontal flow, text starting at the left.
- Tests: `InlineTagShrinkToFitTest` (4), `InlineTagShrinkToFitTests` (3). With the renderer at base: green still at x=100 on iOS; the Compose source check fails.
- Predicted: attr-style-sharing-1 and -3, android + ios. Certainty medium. An offline replay of -1 scored .9835. -3 carries a colour veto today, so its pass depends on the colour check too.
- With U2 + U3: first-line-inherited-with-transition android. Replay: full-width bar .9340, word-wide bar .9819.
- Passing Android cells that move, all towards the width iOS and Chrome paint: color-mix-currentcolor-visited (.9929), dir-selector-change-001 (.9885), inline-child-with-filter and -with-composited-filter (.9941; the iOS picture, which already hugs, scores .9931, so expect about .001 less).
- Kept out on purpose: transparent borders (boundary-shaping-005), a box around a box (static-inside-inline-002/003), vertical flows (the checkbox/radio labels), and a `display` value the converter could not map (display-flow-root-list-item-001).

## U3-row-br (built)

- Wrong: the fold refuses a host of only text and `<br>` because the stacked fallback already shows the lines. An inline host is drawn in a Row / HStack, so both lines came out side by side. iOS has the same defect; the brief named Android only.
- Changed: a defaulted `hostIsRow` parameter on both folds. Compose passes it from the display type; iOS asks the new `RowHostBreaks.folds` and uses a VStack for those hosts only.
- Tests: `RowHostBreaksTest` (3), `RowHostBreaksTests` (3). With the fix removed: 2 fail on Compose; on iOS the green is 20 rows tall instead of 40.
- Predicted: first-line-inherited-no-transition android (.9755 today) and -with-transition android. Certainty medium. The iOS cells already pass (.9593, .9504) and should rise.
- Also moves: css-multicol/balance-grid-container on both natives (fails today, about .87); the address takes 4 lines as in the reference. No pass is predicted: the second column is still missing.

## U4-strut (built)

- Wrong: a green 1em-padded block around one empty 1em inline-block was 48px tall; Chrome paints 52, because the line keeps 4px below the baseline.
- Changed: new `SoleInlineBlockStrut.kt` / `.swift`, a one-member run for the existing inline-atom layout, called where the block loop asks for atom runs.
- Tests: `SoleInlineBlockStrutTest`, `SoleInlineBlockStrutTests` (3 + 2). With the renderer at base: 48 rows instead of 52 on iOS; the Compose source check fails.
- Predicted: has-style-sharing-001 android + ios. Certainty medium. has-style-sharing-002 (passes on both) has the same shape and should rise. These two are the only carriers.
- Narrow by choice: only a parent that paints its own background, default 16px font, no line-height. Around an unpainted parent the 4px are still missing.

## U6-column-wrap (built, iOS only)

- Wrong: `FlowLayout` measured the second item on one line (334px in a 100px container), and a stretched item stayed 20px wide because a proposal cannot widen an IR child's paint.
- Changed: new `ColumnWrapFillWidth.swift` (`plan`), used for the width channel of `column wrap` containers with no height. It answers only when the wire proves that the line is exactly as wide as the container. `FlowLayout` itself is unchanged, unlike the brief's proposal.
- Tests: `ColumnWrapFillWidthTests` (2). With the renderer at base: 3 assertions fail. With the fix the drawing is a full 100x100 green square at the three columns read.
- Predicted: align-content-wrap-004 ios. Certainty high for the geometry.
- It is the only carrier: of the 10 containers in the run with `flex-direction: column` and `wrap` / `wrap-reverse` (11 counting column-reverse, flex-gap-decorations-016), the other 9 answer nil. align-self-016 (ios .9209) stays wrong: its item must be fitted to a line wider than the container.

## Risks for the gate

- Android U1, U4 and U5 have never been drawn. Look first at attr-style-sharing-1, has-style-sharing-001 and gradient-004 on Android.
- U1 moves 4 passing Android cells (listed above).
- css-pseudo/first-letter-001 is a pass in name only; a change of verdict there says nothing about U1 or U2.

## Next wave

- Empty spans nested more than one deep in a run (nth-child-of-has line 4).
- iOS inline hosts whose members are spans still use the HStack with a 4px gap (dir-style-01a); only break-only hosts were moved.
- Column-wrap items holding text need a measured width, not a proof from the wire.

STATUS: COMPLETE
