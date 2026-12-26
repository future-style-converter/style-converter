TREE: $LAB/trees/L46-guards-layout

# Lane L46-guards-layout — six confirmed review findings (review-F1.json), five causes

Branch wave58/L46-guards-layout, five commits on top of wave58/join (07c47254c). Nothing pushed.

Scan of all 1435 page documents of the w58-trial run (`scan.py` in this folder; run with python3):
rehome shape 9 pages, of which guarded now 0; multicol rows of no height 0; block margin <= -100000 px 0;
flex rows without a height and two or more children 36, none inside another such row; root with z-index
at or after a root with a negative block margin 0.

## U1-rehome-guards (findings 1 and 5, one cause, both twins) — bc8eedeac
Wrong: AbsposStaticRehome.applied runs on every document before media/selector buckets are folded in and
bakes px positions from base properties; it never looked at selectors, media, pseudos, marker, runs, or the
host's min/max and logical sizes.
Changed: AbsposStaticRehome.kt and .swift: new `fixed(c)`; `flexSpans` refuses when the host or ANY child
of the host is not fixed, when the host has runs, and when the host declares one of `SIZE_LIMITS` /
`sizeLimits` (Min/Max Width/Height, Min/Max Inline/BlockSize, InlineSize, BlockSize); `rehomed` refuses a
box that is not fixed; `shrinkToFit` refuses an atom that is not fixed. The size check sits in flexSpans (not
in unreadContainer) so the block-host path is covered too, as the second verdict asked.
Proof: AbsposStaticRehomeTest `a conditional or generated box, or a size limit, keeps the tree as it is`
(11 refused trees + 2 controls, the reviewer's media flex-direction page and the verdict's display:none
page) and AbsposStaticRehomeTests.testAConditionalOrGeneratedBoxOrASizeLimitKeepsTheTreeAsItIs. Both SEEN
FAILING with the guard removed (Kotlin: AssertionError at line 98; Swift: 6 failures), both pass with it.
The four position-absolute-center carriers still pass their old tests.
Pictures: none needed, pure guard: of the 9 pages with the shape, 0 have any guarded field.
Risk: a host whose sibling child has a :hover bucket is no longer rehomed (conservative on purpose).

## U2-multicol-zero-rows (finding 2, both twins) — a4750e89b
Wrong: MulticolBoxFlow.plan loops `while (y - rowTop >= rowPx - EPS)` never end when the used row height
is 0 (column-height:0 with any gap; height:0 with wrap or balance) or the period is 0.
Changed: MulticolBoxFlow.kt / .swift `plan`: `if rowPx <= EPS || periodPx <= EPS` -> Refused("rows of no
height"), right after periodPx; MulticolBoxTree.of turns that into the old path.
Other loops of the columns folders, read in both twins: rowHeights (MAX_ROWS), MulticolBoxNested.row (adds
one row per turn up to the index), MulticolNestedRows.rows (`row > 0`, LIMIT), MulticolBoxPass.advance
(column cap via lacks), the segment/spanner walkers (index walks). None steps by a period or gap that can
be 0; no change there.
Proof: MulticolBoxFlowTest B4 (timeout 10 s, five shapes) SEEN FAILING without the refusal
(TestTimedOutException), passes with it. Swift testB4RowsOfNoHeightAreRefusedNotWalkedForEver passes; it was
NOT run without the fix (it would not return) — the Kotlin twin stands for it.
Pictures: none needed, 0 pages have such a container.

## U3-margin-bound (finding 3, Compose only; SwiftUI uses negative padding, no such limit) — fa1a327a1
Wrong: NegativeBlockMargin.offered added the pull to the incoming height unbounded; above 262142 px beside
a finite width Constraints throws inside measure.
Changed: NegativeBlockMargin.kt `offered` (Long sum, bound 262142, Constraints.fitPrioritizingWidth) and
`reportedHeight` (Long sum, bounded).
Other places of this wave that do arithmetic on Constraints (grep of the wave diff): shortenedByPulls
(subtracts, coerced), FlexAutoLineStretch.lineConstraints and the slot modifier (coerceIn), the multicol
box Layout (plan pixels coerced into the incoming constraints). None adds unbounded pixels; no change.
Proof: NegativeBlockMarginTest `a huge negative margin is bounded to what Constraints can hold` (the
reviewer's 1080x2400, bottomPx -299997, also through the real modifier) SEEN FAILING without the bound
(IllegalArgumentException), passes with it; the old sums (20..700 with -15 -> 35..715) are pinned unchanged.
Pictures: 0 pages have a margin that large; all 37 pages with a negative top or bottom margin redrawn on
Android, identical.

## U4-line-intrinsics (finding 4, Compose only) — e7a78f23b
Wrong: FlexAutoLineStretch.lineHeight was a bare Modifier.layout; its default intrinsics re-ran the
measure block (probe + measure), two Row queries per query, exponential in nesting.
Changed: FlexAutoLineStretch.kt: private inner class LineHeight : LayoutModifier, same measure body, four
intrinsic methods passed straight on; `lineHeightStep()` (internal) for the test. ComponentRenderer not
touched. BackgroundScrollArea.probe (factor 2 per nested scroll container, height queries only) is NOT
changed: the verdict calls it a minor follow-up and the file is another lane's.
Proof: FlexAutoLineStretchTest `an intrinsic query costs one query per nested row` at depth 1, 6, 12: the
innermost box is asked once and there is one step per row. SEEN FAILING without the four overrides.
Pictures: the 36 pages with such rows redrawn on Android (droid.sh, android-stems.txt): all pixel-identical
to join1/droid3/cap.

## U5-pulled-root-z (finding 6, minor, Android harness only) — f5d629a3d
Wrong: PulledRoot's wrapper Box hid the root's own z-index from the other roots.
Changed: NegativeRootGaps.kt `pulledRootZ`, `pulledRootModifier`, PulledRoot(shiftPx, z, content);
ScreenshotCaptureScreen.kt one call site. No positioned condition, as the verdict corrected. z-index auto
adds no modifier.
Proof: NegativeRootGapsTest (z 1 and -1, static root, auto) SEEN FAILING with the z ignored. The test
pins the wrapper's modifier chain, not a drawn stack: the paint order itself was not run on a device.
Pictures: 0 pages have the shape; the 82 redrawn pages (all through this wrapper code) are identical.

## Android pictures
One droid.sh run after all five fixes: 82 pages (36 flex rows, 9 rehome shapes, 37 with negative block
margins — every one of them, not a sample), every picture pixel-identical to join1/droid3/cap (PIL
difference, bbox None for all 82).
## iOS pictures
Not drawn: the two Swift changes are refusals that no page reaches (scan above).

## Tests run
Kotlin: AbsposStaticRehomeTest 4, MulticolBoxFlowTest 4, NegativeBlockMarginTest 6, FlexAutoLineStretchTest 3,
NegativeRootGapsTest 1, UaBlockMarginsTest 51: green. Swift (Catalyst): AbsposStaticRehomeTests 4,
MulticolBoxFlowTests 4: green. tools/visual/spec-cite-validate.test.mjs 15 pass.

## Next wave
BackgroundScrollArea.probe pass-through intrinsics; a device check of the paint order for U5.

STATUS: COMPLETE
