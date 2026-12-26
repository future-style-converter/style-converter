TREE: $LAB/trees/L14-margins

Lane L14, margins. Branch wave58/L14-margins, six commits on campaign/wave58. Pictures: "a -> b" is the number
of pixels unlike the reference before and after. SSIM is diffWebVsRef, the score of the campaign.

## U1-root-gaps (ad7783a1) — BACKLOG 58.27
- Wrong: a negative margin on a top level box moved only that box; every box after it stayed where it was.
- Changed: the gaps between top level boxes are now "largest positive margin less largest negative one" (CSS 2.1
  8.3.1). Android harness: UaBlockMargins.kt `collapsedRootStackGapsPx`, NegativeRootGaps.kt, StaticEmMargins.kt,
  ComposedRootInlineFlow.kt `RootWalk`. iOS: ComposedRootStack.swift `splitPulls`, StaticEmMargins.swift, CaptureCanvas.swift.
- Proof: UaBlockMarginsTest n1, n2 seen failing with the fix out. Swift testN1/testN2 passed.
- Old tests changed because they held the defect: StaticEmMarginsTest e1 / StaticEmMarginsTests testE1 (a negative
  margin was "not resolvable"), ComposedCanvasRc1ZOrderSourceTest (source text `inFlow()` is now `pulled()`).

- Pictures: align-self-003 and -009 iOS 5673 -> 673 (SSIM 0.9974), Android 5836 -> 836 (0.9967): the red strip is gone.
- Still wrong but closer: adjoining-float-nested-forced-clearance-002 (iOS 7382 -> 2382, Android 7553 -> 2553) and -003
  (iOS 13673 -> 12673, Android 6586 -> 5586). What is left there is about floats (lane L8).

## U2-box-height (98051cd7) — BACKLOG 58.27
- Wrong: inside a container a negative top or bottom margin only shifted the paint; the box kept its full height for its parent.
- Changed: the margin box is what the parent stacks (CSS 2.1 8.1). NegativeBlockMargin.kt + MarginApplier.kt;
  MarginApplier.swift `BlockPullIf`. The special case NegativeTopInCell is deleted on both runtimes, the rule covers it
  (its test cases moved to NegativeBlockMarginTest). VerticalInlineLine lost its own correction, which would now count twice.
- Proof: NegativeBlockMarginTest, 3 tests seen failing with the fix out. NegativeBlockMarginRasterTests passed.
- Old tests changed: VerticalInlineLineTest(s) (the label reports its margin box), one comment in TableCaptionWrapperRasterTests.

- Pictures: unset-val-001 iOS 20673 -> 673 (0.9974), Android 20836 -> 836 (0.9967): the red square is gone. The four
  vertical checkbox and radio baseline tests, box-sizing-007/-008/-009, position-absolute-* and abspos-after-spanner are unchanged.
- s-11-1-1b-002 needs nothing (its reference is wrong), -005 is an extractor fault (html and body merged).

## U3-empty-boxes (51402f00) — BACKLOG 58.39, third bullet
- Wrong: a box holding only empty boxes did not count as empty, empty boxes after each other each kept a margin, and one
  empty box beside other boxes switched margin collapse off for the whole container.
- Changed: EmptyBlockMargins.kt/.swift: `collapsed` looks into the box, `override` gives a run of empty boxes one margin,
  `among`, `merged` and `around` take empty boxes out of the collapse plan and give their margins to the neighbours.
  Callers: ComponentRenderer.kt `blockCollapsePlanFor`, MarginCollapsePlanner.swift.
- Proof: Kotlin "empty boxes in and after each other keep one margin" (anonymous-table-cell-margin-collapsing verbatim) seen
  failing. "an empty box joins the margins of the box after it" (change-list-style-type-002 verbatim) is new and not run.
- Pictures: change-list-style-type-002 iOS 573 -> 194, all five items now stand where Chrome puts them.
  contain-content-002, text-decoration-propagation-04 and scope-implicit-006-print unchanged. Android: no picture of the last part
  (`among`); the lab emulator refused the first run at 03:49 and the queue was too long for a second.
- Android still draws items 2 to 5 of change-list-style-type-002 with the text 16 px under its number: a marker fault, not a margin one.
- NOT fixed: css-tables/anonymous-table-cell-margin-collapsing on iOS (150 px tall for 100). I tried letting a table row count
  as the anonymous cell of its loose children: the first row became right (50 px), but the second row, whose only
  cell is empty, is drawn 0 px wide on iOS and 50 px of red showed. Taken out again. Rows must first be as wide as their table.

## U4-local-attachment (85a614ca) — BACKLOG 58.5
- Wrong: an image with `background-attachment: local` was placed in the visible box, not in the scrolled content.
- Changed: BackgroundScrollArea.kt/.swift measures the content, BackgroundOriginBox.kt/.swift uses it as the positioning area.
- Proof: BackgroundScrollAreaTest, 3 tests seen failing with the fix out.
- Pictures: background-attachment-350 iOS 10370 -> 370 (0.9543 -> 0.9980), Android 10508 -> 508 (0.9535 -> 0.9972): no red.
  background-attachment-local-hidden, -fixed-inside-transform-1, -margin-root-* and all attachment-local-clipping-* are unchanged.
- attachment-local-positioning-2 and -3 (not scored) no longer show the image (iOS -3 still does). That is right for an unscrolled box:
  the page scrolls it by script and the scroll position is not in the document (58.19).

## U5-inline-fragments (0c8752c4) — BACKLOG 58.35, backdrop-filter-border-radius-change
- Wrong: a rounded inline box over two lines was painted as one round block.
- Changed: InlineBoxFragments.kt/.swift paint one piece per line, round only at the two outer ends (css-break-3 5.4 slice).
  Capture mode only; only an inline text box with radius and an opaque background, no border, padding, image or shadow.
- Proof: "the text takes the box's background over" seen failing with the fix out.
- Pictures (U1 and U5 together): iOS 75194 -> 5283 (0.6637 -> 0.9853), Android 77792 -> 5562 (0.6397 -> 0.9865).
  backdrop-filter-nested-border-radius-clip and -2, -3, -4 unchanged.
- backdrop-filter-corner-shape-change comes closer but stays wrong: it needs corner-shape (lane L21).

## U6-table-overflow (5e166590) — BACKLOG 58.27
- Wrong: `overflow: auto|scroll` on a table cut off the part a negative margin lifts out of it.
- Changed: TableOverflow.kt/.swift drop the two values on tables, rows and row groups (css-overflow-3 3.1).
- Proof: "only scrolling on table parts is dropped" seen failing with the fix out.
- s-11-1-1b-003 and -004 now show the whole black square where Chrome shows it. Their reference stands 25 px lower, it
  is another page's (audit A1.11), so their pixel count rises (Android 1063 -> 1363, SSIM 0.9908 -> 0.9889, still a pass).

## Cells that should now pass
css-backgrounds/background-attachment-350.html ios and android; filter-effects/backdrop-filter-border-radius-change.html ios and android.

## Wrong pictures that passed and are right now
css-flexbox/align-self-003.html and -009.html ios and android; css-cascade/unset-val-001.html ios and android;
css-lists/change-list-style-type-002.html ios; CSS2/css21-errata/s-11-1-1b-003.html and -004.html ios and android (equal
to Chrome's page, not to the wrong reference).

## Unrun tests
Run and green: the whole Kotlin runtime suite before the last part of U3 (`among`); every Kotlin class above seen failing with its fix out. The app
suite had one failure, CanvasBodyWidthTest (a source text pin); the order of two modifiers in ScreenshotCaptureScreen.kt
was put back for it, not run again since. Swift: 113 tests of U1, U2 and U4 green. Not run, with the change that must break each:
- Kotlin EmptyBlockMarginsTest, one new test and one changed line: in EmptyBlockMargins.kt `among` return `children.map { null }`.
- Kotlin CanvasBodyWidthTest (app): no change of ours, must be green.
- Swift EmptyBlockMarginsTests: in EmptyBlockMargins.swift `among` return `children.map { _ in nil }`; for the run
  test let `collapsed` refuse a child with children.
- Swift TableOverflowTests: `guard false, ...` in TableOverflow.swift.
- Swift InlineBoxFragmentsTests: `guard false, enabled` in InlineBoxFragments.swift.
- Swift, green but never seen failing: ComposedRootStackTests (`runningMax - emitted` without runningMin),
  NegativeBlockMarginRasterTests (MarginApplier.swift: always the `offset` branch), BackgroundScrollAreaTests (`false && local[index`).

## Fixtures whose baselines may move (U2: negative block margins)
fixtures/properties/spacing-all.json, spacing/margin-basic.json, spacing/audit-phase12.json, fixtures/fidelity/spacing.combos.json,
fixtures/fidelity/pairwise/pairs-01, -03, -04, -05.json. U4 and U6 touch no fixture; U3 and U5 act in capture mode only.

## Dropped or left (BACKLOG 58.40, "Margins")
- Page level margins under a vertical writing mode on iOS: only text-decoration-inset-012, -013 and disclosure-styles have
  them and none shows a wrong gap. No picture to fix, dropped.
- A page level plan that drops the neighbours' browser margins: no document of the corpus does it.
- Collapse gates outside capture mode: needs a fixture and a baseline first.
- `margin: auto` in an iOS flex row: it has no effect at all. Drawn with a page of my own (row 300x60, item 50x20):
  left, right, both, top, bottom or all four `auto` leave the item in the top left corner. Only 3 unscored corpus documents
  need it, so nothing was built; it is a real fault of the runtime and a good small unit for the next wave.

## Next wave
- iOS: a table row whose cells are all empty is 0 px wide; it must be as wide as the table. After that add TABLE_ROW to
  `blockContainerDisplays` of EmptyBlockMargins (both runtimes) for anonymous-table-cell-margin-collapsing.
- Scroll position by script (58.19) would make attachment-local-positioning-2 to -5 right.
- iOS attachment-local-positioning-3: the content is an absolute box, which the iOS measure does not see.
- The number and the text of a list item on Android stand 16 px apart when the item starts with a margin (change-list-style-type-002).

## Risks
- U2 is the widest change: every box with a negative top or bottom margin, also outside capture mode.
- U3 rests on the allow-list of tags in EmptyBlockMargins; an empty box that paints something must stay out of it.
STATUS: PARTIAL — no Android picture of the last part of U3-empty-boxes and the tests under "Unrun tests" were not run; margin:auto in an iOS flex row and the anonymous table cell on iOS are not built
