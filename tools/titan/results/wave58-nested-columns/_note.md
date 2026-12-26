TREE: $LAB/trees/L3-nested-columns

# Wave 58 lane L3-nested-columns (item 58.13)

READ FIRST: the section "Second round (05:12 to 05:45)" at the end is the
current state. Three units are committed: U1 (SwiftUI, with the must-fix of
the recheck), U2 (Compose, positioned flow stack) and U3 (Compose twin of U1).
Where the first-round text below says "not committed", "no Compose twin" or
names `u2-positioned-flow-stack.patch` / `MulticolNestedNote`, the second
round replaced it.

Builder: Claude Fable 5.2. Started 02:01, deadline 03:40.

## Design (written before the code)

Hand drawing of css-anchor-position/anchor-position-multicol-nested-001, checked
against the reference picture (page x of the outer container 16, its top 96):

- Outer container: 630px wide, 4 columns, gap 10 -> columns of 150px, height
  100px. Its only child is 324px high (310 + 3/4 border + 3/4 padding), so it
  is one strip cut at 100, 200, 300.
- In that strip: 6px of border and padding, a 110px spacer, then the inner
  container (130 x 200, 2 columns of 60px, gap 10) from 116 to 316.
- The inner container is cut by the outer edges at 200 and 300. Its columns
  are fragmentainers inside the outer ones (css-break-3 section 3), so they
  cannot be taller than the piece of the inner box they stand in:
  row 0 is 84px high (116..200), row 1 is 100px, row 2 is 16px.
  Each row holds 2 columns. The inner content (304px) is therefore shown as
  0..84 | 84..168 in outer column 2 and 168..268 | 268..304 in outer column 3.
- Reference: the tall green piece (20 x 84) at x 260..280, y 112..196 is the
  second inner column of row 0; the piece at x 350..370, y 96..147 is the first
  inner column of row 1. Both match the numbers above.

Plan: "an inner container in a strip makes rows of columns; the row heights come
from the outer edges".
1. The outer side proves, from px values in the document, where each inner
   container starts in its strip (`cuts`): first row = what is left of the outer
   column, later rows = the outer column height. Not proven -> no entry -> old
   picture.
2. The inner side turns its cuts into windows (`rows`): row r, column c shows
   the band of the inner strip that starts where the windows before it ended.
3. Absolute boxes inside the strips need nothing new: they are part of the clone
   that each window shows.

What this plan does not do (see "next wave"): pieces of an anchored box (cause 2
of the item), `bottom`-placed absolute boxes and boxes that must not be cut.
Also not done (named after the check, see "Corrections"): a cut container whose
content fits in its own height, a container that is itself the outer one's only
child, and containers under a wrapper with a margin, a flex row or a grid.

## U1-nested-rows (SwiftUI) — built, commit 03e5861c on wave58/L3-nested-columns (57ac05bc before the corrections)

What was wrong: an inner multicol container that an outer column edge cuts made
columns of its own full height (`ColumnsApplier.fragmentPlan`, uniform bands),
and the outer slices then cut each inner column in two. In
anchor-position-multicol-nested-001 the content of the inner second column
showed below the first one and red showed beside it.

What changed:
- new `runtimes/swiftui/.../StyleEngine/columns/MulticolNestedRows.swift`:
  `cuts(in:columnHeightPx:)` walks the outer container's only child and records,
  per inner container id, where the outer edges fall (only from px heights, zero
  vertical margins, block boxes; an absolute container at its static place or at
  a px `top` in a positioned parent); `rows(cuts:innerHeightPx:contentPx:columnCount:)`
  plans the windows; `flowHeightPx` is the border-box height it can prove.
- new `MulticolRowWindows.swift`: the view (rows of clipped clones) and the
  environment value `multicolNestedCuts`.
- `Renderer/ComponentRenderer.swift`: three call sites (the environment read, the
  rows branch before `multicolFragmentRow`, and the publish inside
  `multicolFragmentRow`). 16 lines.
- A container that is not cut, or whose place is not proven, has no entry and
  renders exactly as before.

Proof:
- Tests: `MulticolNestedRowsTests`, 7 tests, 0 failures (Catalyst, in the tree).
  N1 and N2 run on corpus documents (nested-001 without its initial-value
  declarations, abspos-multicol-in-second-outer-clipped verbatim). SEEN FAILING
  with the fix removed (`record` not storing its result): N1 and N2 fail,
  "[:] is not equal to [...Cuts(firstRowPx: 84.0, rowPx: 100.0)]"; with the fix
  7 of 7 pass. Both runs in one queue turn.
- Pictures (`mac.sh`, Mac replay, looked at `u1-ios-sheet.png` in this folder:
  reference | before | after for all 7 documents with nested columns):
  anchor-position-multicol-nested-001: pixels unlike the reference 3097 -> 817.
  The tall green piece now stands in the second inner column and the piece of
  row 1 in the third outer column, as in the reference.
  abspos-multicol-in-second-outer-clipped, broken-column-rule-1,
  column-height-007, column-height-008, change-transform-in-nested: unchanged.
  column-balancing-paged-001-print: reported "changed" with 159 -> 159 pixels;
  looked at it, no visible difference (see the ALL run below for the exact list).
- What is still wrong in nested-001 on iOS: the absolute boxes stand 3px lower
  than in the reference (thin red lines of 3px above the green pieces, the small
  squares 3px low). 3px is the top border of the `.cb` boxes: the baked `top`
  of an anchored box in a cut containing block counts from the border edge, the
  runtimes count from the padding edge. That is cause 2 of the item (the bake),
  not this plan.

- Blast radius, exact (`mac.sh <tree> <out> ALL`: all 1435 documents of
  wave57-final drawn with this tree and compared with the Mac base pictures):
  7 pictures differ, 1 of them clearly: anchor-position-multicol-nested-001
  (2340 pixels). The 6 others differ by 3 to 3642 pixels with none above the
  visibility threshold (three gradients, two attachment-local, one large DOM):
  drawing noise of the Mac replay, no columns in them.
  column-balancing-paged-001-print is not in the list: it did not move.

Cells: `css-anchor-position/anchor-position-multicol-nested-001.html ios` is a
false pass today (P 0.9769, red and misplaced pieces); the picture is much
closer now but not yet clean (the 3px lines). No failing cell is expected to
flip from this unit alone.

Risks: small. Only documents with a multicol container in a multicol container
can change (7 in wave57-final), and of those only the ones where an outer edge
cuts the inner container at a proven place. No Compose twin: see U2 and "next
wave".

## U2-positioned-flow-stack (Compose) — NOT committed: its device pictures did not arrive before the deadline

Cause 5 of the item is traced, and it is much wider than one test: on Compose
the in-flow children of ANY `position: relative` block are drawn on top of each
other. `ComponentRenderer.kt`, the positioned-container branch of
`RenderContent` (`if (isPositionedContainer)`), puts all children, in-flow and
absolute, into one `Box(fillMaxSize())`; a Box places everything at one origin.

Evidence, real pictures from the lab emulator (in this folder):
- `probe-relative-bisect-android.png`: abspos-multicol-in-second-outer-clipped
  without its absolute container, six variants. Without `position: relative`
  on the column child the picture is right (variants 1 and 6); with it the green
  box that follows a 100px spacer is drawn at the top of the first column.
- A hand-made document, a relative box with a blue and a green child of 50px:
  one green square of 50px. Without `position: relative`: blue above green.
- anchor-name-multicol-003 on Android: the three bars stand at x 16..96 where
  iOS has them at 60..140: the 100px of boxes before the filler take no room.

Reach in wave57-final: 26 documents have a relative box with two or more
in-flow children; 15 of them in horizontal block flow (listed under U2 in
carriers.json, a prediction from the documents, upper bound). 7 of the 11
documents of this item are among the 26.

The fix is written and compiles: `u2-positioned-flow-stack.patch` in this
folder (apply on wave58/L3-nested-columns or on campaign/wave58: it touches
no file of U1). New `layout/position/PositionedFlowStack.kt` (the gate: WPT
capture, block flow, horizontal writing mode, two or more in-flow children that
are block-level and not floated) and 20 lines in `ComponentRenderer.kt`: the
in-flow children go into a `Column` inside the Box, the absolute ones stay
direct content of the Box.
- Test `PositionedFlowStackTest` (3 tests, the corpus box of
  abspos-multicol-in-second-outer-clipped verbatim): 3 of 3 pass; SEEN FAILING
  with the fix removed (2 of 3 fail). `:app:assembleDebug` builds.
- Missing: the pictures. The gradle queue gave this lane its turn at 03:19 and
  the device queue none before the deadline, so rule 7 is not met and the unit
  is left out. Next wave: apply the patch, run
  `droid.sh <tree> <out> <the 15 stems>` and look at every picture. Known open
  points: sibling margins inside such a box are summed, not collapsed (the
  collapse plan refuses relative parents); an absolute child without insets
  still stands at the box origin, not at its static place.

## Not built (and why)

- Compose twin of U1. The documents that need nested rows hold their content in
  relative boxes, so on Compose they are wrong before any column is cut (U2).
  Wiring, once U2 is in: `MultiColumnApplier.MultiColumnDistributionLayout`,
  sole-child branch, where `fragments` is made (`MulticolLineSnap.snappedFragments
  ?: FragmentGeometry.fragmentGeometry`): `FragmentGeometry.Fragment` already
  takes any clip rectangle and shift, so the rows are a list of fragments with
  `clipTop` = row top and `translateY` = row top minus what was shown before.
  The cuts travel in a CompositionLocal set around `RenderContent` of the outer
  container (ComponentRenderer, MULTI_COLUMN branch), in CSS px; scale by the
  density in the layout. The N rows of `MulticolNestedRowsTests` are the table.
- The pieces of an anchored box (cause 2). Found on the way: in a cut containing
  block the baked `top` counts from the BORDER edge (nested-001: `top: 66` for
  an anchor 63px below the padding edge; 3px is the top border). That is why 3px
  of red stay on iOS. It needs the bake (`tools/titan/post-load-extract.mjs`),
  not the runtimes.
- block-end-aligned-abspos-with-overflow: a `bottom`-placed absolute box of
  auto height in a `height: 100%` box, with a box that must not be cut. The
  extent proof (`MulticolInkExtent` / `MulticolPositioned`) refuses `bottom`,
  percentages and break avoidance; lane L4 owns break avoidance.
- anchor-position-multicol-002 / 004 / 007 / 008 / 017, anchor-name-multicol-003:
  each needs several things at once: generated boxes with percentage sizes
  (item of lane L9), a transform as containing block inside a strip, vertical
  columns (007, 008, 017), and on Compose U2. anchor-name-multicol-003 looks
  reachable on iOS once the generated boxes paint: its strips are already cut.
- anchor-position-grid-001: the run plan needs the height and paint reach of a
  grid container proven from the document; a grid with px tracks and px items
  could be proven, which is a narrow rule for one document. Not started.
- block-in-inline-011: boxes that must not be cut and overflow their column
  (cause 4): lane L4's ground, not started.

## What the next wave needs

1. Apply `u2-positioned-flow-stack.patch`, take the Android pictures of the 15
   documents, look at each. This is the largest thing found in this lane: it is
   not a columns defect, every relative block with two in-flow children is wrong
   on Compose.
2. Then the Compose twin of U1 (wiring above).
3. The bake: one rectangle per piece for anchored boxes, and `top` from the
   padding edge.
4. Lane mechanics: the build queues had 25 to 30 waiters per kind and the lock
   is not first-come; one Android turn took 35 minutes to arrive. Two-phase
   scripts under one lock (test without the fix, test with it, then the app)
   saved a turn each: `x2in.sh` / `g1in.sh` pattern.

## Corrections (after the independent check, 03:40 to 04:05)

The unit's commit is now 03e5861c (the corrections are folded in, rule 5).

1. MUST-FIX, reproduced and fixed: the walk recorded cuts at places that were
   not proven.
   - Reproduced twice. (a) A Python port of the cut proof
     (`corr-cuts-port.py` in this folder, old walk and new walk side by side)
     on the checker's six hand-made documents: the old walk gives the wrapper
     with margin-top 30 a first row of 90 (Chrome 60), the flex row 30
     (Chrome 90), the grid 30, the flex row after a spacer 10. (b) The
     checker's sheet (Chrome | cuts off | old unit), which I opened: the old
     unit's pictures of margin, flex, flexmargin and grid are wrong.
   - Fix, `MulticolNestedRows.swift`: new `isPlainBlock` (display absent or
     block, no generated box, none of the refused properties); `walk` returns
     at its top unless the box is a plain block without text of its own;
     before going down into a child that is not a container it requires
     `marginsAreZero(child)`; `record` requires a plain block too.
     `flowHeightPx` uses the same `isPlainBlock`.
   - Pictures after the fix (`mac.sh` with the checker's documents, compared
     pixel by pixel with his two runs): margin, flex, flexmargin, grid are
     now identical to the "cuts off" pictures (0 pixels differ; 6800, 6000,
     4800, 6000 pixels away from the wrong ones); control is identical to the
     old unit's right picture (0 pixels). So these shapes are back on the old
     render: still not Chrome's picture, but no longer a new wrong one.
   - Corpus, same build: the seven documents with nested columns redrawn;
     nested-001 is still 3097 -> 817 and byte-identical to the unit before
     the corrections, five others identical too.
     column-balancing-paged-001-print differs from the earlier replay but
     scores 159 -> 159 as before: it was already reported "changed" with no
     visible difference before the corrections (see the U1 proof above), and
     it holds no proven cut. I did not look at it again.
   - Port over all 1435 documents of wave57-final, old and new walk: the
     same two entries either way (nested-001 at 84/100, clipped at 100/100).
     The correction takes no corpus picture away.
   - Tests: P1 to P4 in `MulticolNestedRowsTests` (P1 is the control: a
     plain wrapper is walked through; P2 margin-top; P3 flex and grid; P4 a
     float). Hand-made documents, because no corpus document has these
     shapes; N1 and N2 stay the corpus rows.

2. Minor, fixed by naming and logging: a container that an outer edge cuts
   but whose content fits in its own height has no fragment plan and keeps
   the old picture (one run of columns that the outer slices cut; Chrome
   fills both inner columns of the first row). Not built. Now logged once:
   `MulticolNestedRows.noteCutWithoutPlan` (one call in
   `ComponentRenderer.swift`), and `rows(cuts:plan:child:columnCount:)` logs
   too when a cut container has a plan but no proven rows. The checker's
   "fits" picture is unchanged (0 pixels), as it should be. The log line
   itself was not read in a run (the replay's stderr is not kept).
   This belongs to "What this plan does not do": cut containers whose
   content fits.

3. Minor, carriers.json: abspos-multicol-in-second-outer-clipped added to the
   iOS list (its inner container has a proven cut, so it draws through
   MulticolRowWindows; the picture is byte-identical today). The U2 entry is
   out of the file; its 15 Android stems are listed below.
   broken-column-rule-1 is NOT added, and here the report is wrong: its
   inner container is the ONLY CHILD of the outer one (ids -173 > -174 >
   -175), and `cuts(in:)` records containers UNDER that child, never the
   child itself. The port gives it no entry with either walk, and its picture
   is byte-identical in the replays. It is a real gap though (Chrome would
   make rows of 100, 100, 50 there): next wave, together with the column
   rules, which `MulticolRowWindows` does not draw.

4. Minor, Compose twin: still not built (it depends on U2), but no longer
   silent. New `runtimes/compose/.../columns/MulticolNestedNote.kt` (35
   lines) and one call in `ComponentRenderer.kt` (MULTI_COLUMN branch): a
   multicol container that holds another one marks
   `MulticolNestedRows:no-compose-twin` in the PropertyTracker. It draws
   nothing. `:app:assembleDebug` builds with it. No Android picture was
   taken for this correction.

`MulticolNestedRows.swift` is now 283 lines (was 254): over the 200 target,
under the 300 where a split is due.

U2 stems (the 15 Android documents the patch can move, an upper bound):
CSS2/abspos/static-inside-table-cell,
CSS2/floats-clear/adjoining-float-nested-forced-clearance-003,
CSS2/floats-clear/clear-on-child-with-margins,
CSS2/floats-clear/clear-on-parent-with-margins-no-clearance,
CSS2/floats-clear/clear-with-top-margin-after-cleared-empty-block,
css-anchor-position/anchor-function-chain-pseudo-elements,
css-anchor-position/anchor-name-multicol-003 and -004,
css-anchor-position/anchor-position-multicol-nested-001,
css-anchor-position/anchor-scroll-chained-002, -003 and -004,
css-multicol/abspos-multicol-in-second-outer-clipped,
css-tables/collapsed-border-positioned-tr-td, css-text/bidi/bidi-lines-002.

## Unrun tests

- Kotlin `MulticolNestedNoteTest` RAN: 2 tests, 0 failures (gradle, in the
  tree, after the fold). Not seen failing with the code removed (one queue
  turn only): the first test must fail when `holdsInnerContainer` returns
  false; the second when the `!= "AUTO"` test is dropped from `isMulticol`.
- Swift `MulticolNestedRowsTests` (11 tests: the 7 N rows ran green before
  the corrections; the 4 P rows are new and unrun, the xcode queue refused
  the job under rule 20). The runtime itself compiled in the picture lab.
  P2 must fail when `} else if marginsAreZero(child) {` in `walk` becomes
  `} else {`. P3 and P4 must fail when `isPlainBlock(box), ` is taken out of
  the guard at the top of `walk`. P1 passes either way (the control).

## Second round (05:12 to 05:45, rule 22)

Branch wave58/L3-nested-columns, on campaign/wave58 (71cfce04):
- 2b1ef993 U1-nested-rows (SwiftUI; the must-fix and a file split folded in)
- ea473a9f U2-positioned-flow-stack (Compose)
- a2fecbd8 U3-nested-rows-compose (Compose twin of U1)
The tree is clean. U1's commit still adds the Compose placeholder
`MulticolNestedNote.kt` and its test; U3 removes both.

### Must-fix of the recheck (in U1)

What was wrong: `marginsAreZero` and `bandsPx` read only MarginTop/Bottom and
PaddingTop/Bottom, so a box with `margin-block-start: 30px` counted as
margin-free; and `flowHeightPx` took a declared height at its word although a
first child's top margin leaves through a zero top band and moves the box
(CSS 2.1 section 8.3.1).

What changed, `MulticolNestedRows.swift`:
- `declaresLogical(box, family)`: any MarginBlock*/MarginInline* makes
  `marginsAreZero` false; any PaddingBlock*/PaddingInline* makes `bandsPx` nil.
  The box is REFUSED, not resolved (inline spellings too: which side they land
  on depends on an inherited writing mode this file does not see). The logical
  BORDER sides needed nothing: `BorderSideExtractor` already resolves them
  (pinned in P5: a 5px border-block-start gives a first row of 85).
- `leadingMarginEscapes(box)`: for a declared-height box, true when its top
  band is 0 and its first in-flow child (recursively) has a vertical margin,
  is a float, or has bands that are not px; false for a multicol container
  (its own formatting context). `flowHeightPx` returns nil then.
- The renderer-facing extension moved to the new
  `MulticolNestedRowsPlan.swift` (53 lines); the pure file is 274 lines (was
  316 after the fix, over the 300 limit).

Proof:
- `MulticolNestedRowsTests`: 13 tests, 0 failures (Catalyst). New: P5 (logical
  margin, inline margin, logical padding refused; logical border resolved) and
  P6 (first-child margin under a zero top band refused; with 1px of top
  padding proven again). SEEN FAILING with the fix removed (the source file of
  the commit before, same tests, one queue turn): 5 failures, all in P5 and P6
  ("[v-in: Cuts(firstRowPx: 90...)] is not equal to [:]", "XCTAssertNil
  failed: 60.0"); the 11 older tests pass both ways.
- Corpus scan before writing: the two documents with proven cuts hold no
  logical margin or padding (corpus-wide these names occur in 1 to 4
  documents each). N1 and N2 still give the same cuts.
- Pictures (`mac.sh`, the 7 documents with nested columns, after the fix):
  nested-001 3097 -> 817 and byte-identical (cmp) to the picture of the first
  correction; the six others as before (column-balancing-paged-001-print again
  "changed" with 159 -> 159, the replay noise named above).
  After the file split the same run was repeated: see "Last check" below.
  (The first-round "## Unrun tests" list is settled: the P rows ran here; the
  Kotlin `MulticolNestedNoteTest` no longer exists.)

### U2-positioned-flow-stack (Compose) — built, commit ea473a9f

What was wrong and what changed: as written in the first round (the patch is
now the commit; the patch file is removed from this folder). In short: the
positioned-container branch of `RenderContent` drew every child of a
`position: relative` box (and of a transform box that holds absolute
children) in one Box, so in-flow block children lay on top of each other.
New `layout/position/PositionedFlowStack.kt` (the gate) and 20 lines in
`ComponentRenderer.kt`: the in-flow children go into a Column inside the Box.

Proof:
- Test `PositionedFlowStackTest`, 3 tests on the corpus box of
  abspos-multicol-in-second-outer-clipped: pass (run again in this round with
  U3's tests). Seen failing with the fix removed in the first round (2 of 3).
- Real Android pictures (`droid.sh`, lab emulator), I opened every changed one
  and the sheet of the unchanged ones:
  - abspos-multicol-in-second-outer-clipped: 3336 -> 836 pixels unlike the
    reference; the red strip is gone, one clean green square
    (`u2-android-sheet-clipped.png`). 836 is the text line's own noise (the
    same number as documents that are right).
  - anchor-name-multicol-003: 6830 -> 4130; the three bars moved from x 16 to
    x 60, where iOS and the reference have them. Still red inside (generated
    boxes, lane L9's item).
  - anchor-name-multicol-004: 2536 -> 1836; the red strip is narrower.
  - anchor-position-multicol-nested-001: 6990 -> 3422 with U2 alone (1350
    with U3 on top).
    (`u2-android-sheet-003-004-nested001.png`)
  - 11 more of the first 15 stems: unchanged, pixel for pixel
    (`u2-android-sheet-first-12.png`).
- Blast radius, by script over all 1435 documents and then drawn:
  - relative boxes with two or more in-flow children: 25 documents, 16 pass
    the gate by the document alone (`u2-gate-stems.txt`), 9 are refused. All
    25, plus the first-round list of 15, were drawn: only the four above move.
    (anchor-position-multicol-007/008/013 to 017 pass my document scan but do
    not move. I did not trace why; the first-round scan had left them out,
    probably for an inherited vertical writing mode.)
  - every document with a multicol container (131): 125 unchanged, 6 changed:
    the four above and two the first-round list had missed:
    anchor-position-multicol-002 (17190 -> 17490) and -004 (4465 -> 1765).
    Their boxes are TRANSFORM boxes that hold absolute children; the same
    branch draws them, so the same stacking applies (a scan for such boxes
    finds exactly these two documents in the corpus). I looked at both
    (`u2-android-sheet-002-004-transform-hosts.png`): both were wrong before
    and are wrong after, in another way. 002: the misplaced green and yellow
    boxes are gone, a green sliver and the red box remain. 004: the picture is
    now EMPTY below the text (before: two red pieces and one green one at
    wrong places; the reference has one small green piece). The cause of the
    empty picture, read in the document, not run: the stacked children now
    make the transform box 360px high inside a 5-column container of 100px
    that has two children, and the multi-child path of
    `MultiColumnDistributionLayout` does not cut a child across columns, so
    the pieces fall outside the clip. Neither picture was right; no cell
    changes. I kept the unit as it is: narrowing the gate to `position:
    relative` would keep two wrong pictures for the sake of their old pixels.
    This is the open risk of the unit and the checker should look at these two.
- Fixture corpus: the gate needs WPT capture, so no fixture baseline moves.

Cells (corrected after the second check): no cell flips by U2 alone.
`css-multicol/abspos-multicol-in-second-outer-clipped.html android` passed
before (0.9966, wptPass true in wave57-final) with a wrong picture (red strip):
it was a FALSE PASS; the picture is right now (0.9967), no cell change.
`css-anchor-position/anchor-position-multicol-004.html android` passes before
(0.9591) and after (0.9876) and is a BLANK FALSE PASS now: nothing is drawn
below the text where the reference has a green piece. It goes on the next
wave's list of wrong pictures that pass.

Known open points (unchanged): sibling margins inside such a box are summed,
not collapsed; an absolute child without insets stands at the box origin.

### U3-nested-rows-compose (Compose twin of U1) — built, commit a2fecbd8

What was wrong: the same as U1, on Compose: an inner container cut by an
outer column edge kept columns of its own full height.

What changed:
- new `runtimes/compose/.../columns/MulticolNestedRows.kt` (142 lines): `cuts`,
  `cutsOf(outer)`, `inputFor(inner, cuts)`, `rows`, and `fragments` (rows as
  `FragmentGeometry.Fragment` in device px: clip = the row's column box,
  shift = row top minus what the columns before have shown), plus two
  CompositionLocals (`LocalCuts`, `LocalInput`).
- new `columns/MulticolNestedProof.kt` (166 lines): the walk and the height
  proof, line by line the Swift one, including the must-fix above.
- `ComponentRenderer.kt`, MULTI_COLUMN branch: 9 lines (a provider around
  `MultiColumnLayout`); `MultiColumnApplier.kt`: 5 lines (the sole-child
  fragment branch takes the rows when `LocalInput` is set).
- `MulticolNestedNote.kt` and its test (the placeholder of the first round)
  are removed. A cut container whose strip height is not proven is marked
  `MulticolNestedRows:cut-without-rows` in the PropertyTracker.
- Two named differences from Swift: (1) the outer column height is read from
  the document (a px `height`, content-box, no `column-height`), Swift reads
  its fragment plan; a recorded cut needs a child taller than a column, so
  both give the same entries on the corpus (N1 pins `cutsOf` against `cuts`).
  (2) a box with a logical BORDER spelling is refused on Compose and resolved
  on Swift (P rows say so). Neither shape is in the corpus.

Proof:
- `MulticolNestedRowsTest` (Kotlin): 8 tests, 0 failures; N1, N2, N4 on the two
  corpus documents. SEEN FAILING with the fix removed (`record` not storing
  its entry): 4 of 8 fail (N1, N2, P rows, P6). Same gradle turn.
- Real Android pictures, opened (`u3-android-sheet.png`):
  anchor-position-multicol-nested-001: 6990 (base) -> 3422 (U2) -> 1350
  (U2 + U3). The tall green piece stands in the second inner column, the
  piece of row 1 in the third outer column, as in the reference and as on
  iOS. Still wrong: thin red lines of 3px (the bake counts `top` from the
  border edge: cause 2 of the item, not a runtime matter) and the small
  squares a few px off.
  abspos-multicol-in-second-outer-clipped: stays the clean green square (its
  inner container now draws through the rows: 836 either way).
- Blast radius: the 131 documents with a multicol container drawn with
  U2 + U3: the only pictures that move are the six of U2; of those, U3 moves
  nested-001 alone (3422 -> 1350). The five other documents with nested
  columns do not move.
- Fixture corpus: the unit is not gated by WPT capture (like U1 on SwiftUI).
  It needs a container inside the only child of a container with px heights
  and an edge that cuts it; I did not scan the fixture sources for that shape.

Cells (corrected after the second check): my first claim here ("none
expected to flip") was false. `css-anchor-position/anchor-position-multicol-
nested-001.html android` FLIPS fail -> pass with U2 + U3: 0.9336 (wptPass
false in wave57-final) -> 0.9914 by rescore.mjs. It is a FALSE PASS: 1350
clearly wrong pixels and thin red strips from the bake remain
(`u3-android-sheet.png`). The gate reading must list it as such.

### Last check (after the Swift file split)

It ran. `MulticolNestedRowsTests` built and run on the split files: 13
tests, 0 failures. `mac.sh` on the 7 nested documents: the same numbers as
before the split, nested-001 byte-identical (cmp) to the picture before it.
The Kotlin files did not change after their test and picture runs.

### Dropped / not built in this round

- A cut container that is the outer container's ONLY child
  (broken-column-rule-1), a cut container whose content fits, and containers
  under a wrapper with a margin, flex or grid: still the old picture on both
  runtimes (same gaps on both, named above).
- anchor-position-multicol-002 / 004 on Compose: need a child cut across
  columns when the container has several children; lane L4/L7 ground.
- The bake (`top` from the padding edge, one rectangle per piece): not
  started; it is the reason for the last red in nested-001 on both runtimes.

### What the next wave needs (replaces the list above)

1. The bake fix for anchored boxes in a cut containing block (3px lines).
2. Multi-child fragmentation in Compose's `MultiColumnDistributionLayout`
   (anchor-position-multicol-002 and -004 are empty or wrong without it).
3. Column rules and the only-child case for nested rows, both runtimes.
4. Margin collapse inside the stacked column of a relative box (Compose).

## Corrections (second check, 05:57 to 06:10)

Commits after the corrections (each fix squashed into its unit, rule 5):
U1 2b1ef9935 (unchanged), U2 5ab8698d8, U3 fd61b447b. Tree clean.

All seven reported defects were reproduced or read and are accepted; none was
wrong.

1. MUST-FIX U2, z-index of an in-flow child. True. The Column cut an in-flow
   child off from the z-order of the Box. Fix: `PositionedFlowStack.stacks`
   refuses the box when an in-flow child that makes a box declares a ZIndex
   other than the keyword `auto`; such a box keeps the single Box. The header
   comment about Appendix E is rewritten (it also names the case that stays
   wrong: an in-flow relative child WITHOUT z-index after an absolute sibling,
   the checker's "absfirst", wrong before the unit too).
   Pictures, pixels unlike Chrome, before the unit -> at the check -> now:
   zneg 0 -> 10000 -> 0; zpos 0 -> 10000 -> 0.
2. MUST-FIX U3, false claim about cells. True; both "Cells" paragraphs above
   are rewritten. nested-001 android: fail -> pass, a false pass (red remains).
   clipped android: was a false pass, right now, no cell change. Measured again
   on the corrected code with rescore.mjs: nested-001 0.9336 -> 0.9914 (px
   6990 -> 1350), the only cell "up over 0.95"; none down.
3. MUST-FIX U3, cuts for a child that is not taller than a column. True.
   `cutsOf` now returns no cuts unless `MulticolNestedProof.flowHeightPx(only)`
   is proven and greater than the column height; the false comment is
   replaced. Pictures: short 13120 -> 9920 -> 13120 and shortflow 11600 ->
   17200 -> 11600: both are back at their picture from before the unit (still
   wrong, as on iOS; the two runtimes agree again).
4. Minor U2, squeezed overflow: fixed. The Column is measured with
   `wrapContentHeight(Alignment.Top, unbounded = true)` (one line in
   ComponentRenderer.kt). overflow 10000 -> 4000 -> 0. This MOVES ONE CORPUS
   PICTURE and not for the better in pixels: anchor-position-multicol-002
   android, 17190 (base) -> 17490 (at the check) -> 23960 now, score 0.9354 ->
   0.9238, failing before and after. Its stacked children now overflow the
   transform box instead of being squeezed into it: a tall green, yellow,
   green strip next to the red box (`corr2-android-002.png`: base, base,
   now). Wrong before, wrong now, more pixels off. I kept the fix because it
   is the CSS behaviour and the synthetic shape proves it; if the gate reading
   wants 002's old pixels, removing that one modifier restores them and brings
   the squeeze back. The checker should look at this picture.
5. Minor U2, 004 android blank false pass: stated in the U2 "Cells" paragraph
   and in the list for the next wave below.
6. Minor, no test covers the wiring: accepted and NOT fixed. Only the pictures
   prove the two call sites (ComponentRenderer.kt positioned branch and
   MULTI_COLUMN branch, MultiColumnApplier.kt sole-child branch). With the
   call sites forced off the unit tests stay green (the checker's run); the
   lab pictures are what fails then.
7. Minor U3, silent fallthrough: fixed. New pure `MulticolNestedRows.drawsRows`;
   `inputFor` marks `MulticolNestedRows:cut-without-rows` also when the proven
   strip is not taller than the container's own px height (the layout path
   for fitting content never reads the rows). Read in the code and pinned by
   a test row, not seen in a log.

Tests (one gradle turn each, focused):
- with the corrections: MulticolNestedRowsTest 10 tests, 0 failures;
  PositionedFlowStackTest 4 tests, 0 failures (counts read from the XML).
- SEEN FAILING with the three fixes removed (the z-index line, the height
  comparison in cutsOf, the comparison in drawsRows): 3 of 14 fail, exactly
  the three new ones: "P7 a child that is not taller than a column is not
  fragmented", "P8 a cut container whose strip fits its own height draws no
  rows and says so", "an in-flow child with a z-index keeps the single Box".
  P7 and P8 are synthetic rows (no corpus document has these shapes); the
  z-index row is built on the corpus box of clipped.
- Swift untouched in this round: not rerun.

Picture lab (droid.sh, lab emulator, the corrected code), all opened:
- the checker's nine shapes against Chrome
  (`corr2-synthetic-shapes-android.png`: chrome | before the unit | at the
  check | corrected): stack 0, absfirst 10000 (old gap), zneg 0, zpos 0,
  overflow 0, short 13120, shortflow 11600, control 0, margins 4000 (sibling
  margins summed, the named open point).
- 29 corpus documents (the 24 carriers of U2 and the 7 with nested columns,
  `corr2-android-sheet-carriers.png`): the same numbers as before the
  corrections for 28 of them (nested-001 1350, clipped 836, 003 4130, 004
  1836, anchor-position-multicol-004 1765, 23 unchanged from base); the one
  that moved is anchor-position-multicol-002 (point 4).

carriers.json: lists unchanged. The corrections only narrow the gates (no
corpus document has an in-flow z-index child under U2, or a short only child
over a cut container); the unbounded measure moves 002, already listed.

For the next wave, added to the list above:
5. Wrong pictures that pass on android: anchor-position-multicol-004 (blank
   below the text, 0.9876) and anchor-position-multicol-nested-001 (red strips
   from the bake, 0.9914).
6. An in-flow relative child after an absolute sibling in a relative box
   (paint order, both natives red on the checker's "absfirst").
7. A pin for the Compose call sites of U2 and U3.

STATUS: COMPLETE
