TREE: $LAB/trees/L43-clamp-lines

# Wave 58 — lane L43-clamp-lines (leftovers of css-overflow/line-clamp on the two natives)

Branch `wave58/L43-clamp-lines`, one commit on `wave58/join` (3f53a0c8c). Working files of the lane: `$LAB/l43`.

| unit | commit | runtimes |
|---|---|---|
| U1-clamp-slice | e5b92b465 | Compose, SwiftUI |

## U1-clamp-slice (part of task item 2)

Wrong: css-break-3 §5.4 (`box-decoration-break: slice`, the initial value): an inline box that goes on to another line
has no margin, border or padding at the edge where it is broken. ClampCut cuts an inline element in its middle
(`<span>Line 3<br>Line 4</span>` under `line-clamp: 3`) and kept all its declarations, so the element's RIGHT border
was drawn between "Line 3" and the marker. The reference has the left, top and bottom sides and no right side.

Changed: new `ClampSlice.open` (runtimes/compose/.../typography/inline/ClampSlice.kt and
runtimes/swiftui/.../typography/inline/ClampSlice.swift), called from the two `head` functions
(ClampCut.kt `head`, ClampRebuild.swift `head`). When what the clamp took away from the element holds a character that
is no space, or a break, the kept part loses MarginRight / PaddingRight / BorderRight{Width,Style,Color} and the
inline-end longhands. Kept as before: an element that ends on the clamped line, `box-decoration-break: clone`, and an
element in a right-to-left line, declared or inherited (logged; the broken edge is the left one there).

After the check (Opus, compared with headless Chrome 155), corrected in the lane's second commit: a break that is the LAST thing
in the box closes it in front of the cut, so it keeps its end edge; the direction of an ancestor counts like a declared one.
Two more tests per platform, seen failing without the corrections (Kotlin: "breaks" always true and the inherited direction
ignored: both red). Preserved spaces behind a newline (`white-space: pre`) are a second fragment in Chrome; not handled.

Proof:
- Reach, by script over the 1435 documents of w58-trial: 10 documents have an element with text and an end-edge
  declaration under a clamp (block-ellipsis-004, -005, -006, -007, -008, -009, -011, -012, discard-multicol-003,
  line-clamp-007). All 10 plus the other pages of the task (14 stems, l43/stems2.txt) were drawn.
- iOS (mac.sh), the same tree with and without the rule (l43/mac3 = `open` answering its argument, l43/mac2 = with the
  rule): 13 of 14 pictures byte-identical, block-ellipsis-004 changed. Pixels unlike the reference 1065 -> 1010.
  Picture opened (reference | without | with): the blue bar between "Line 3" and the marker is gone, the marker stands
  right behind the "3" as in the reference. 005 and 006 (the span ends on the line) keep both bars, as they must: the
  reference shows all four sides there.
- Android (droid.sh, once, l43/droid1) against the joined run's device pictures of 06:07 (join1/dp2): of the 14 stems
  block-ellipsis-004 and block-ellipsis-012 differ. 004: right bar gone, picture opened; unlike the reference
  (against wave57-final) 1330 -> 1260. 012 is not this unit (see item 3). No second Android run without the rule was
  made (one run allowed); that only 004 is reached on Android rests on the document scan, the unit test and the iOS A/B.
- Tests, both run green and SEEN FAILING without the rule:
  - Swift `ClampSliceTests` (3 tests) + `ClampCutTests` (7): 10 tests, 0 failures, TEST SUCCEEDED (l43/sw1.log). With
    `ClampSlice.open` answering its argument: testABoxCutByTheClampHasNoEndEdge and
    testABoxThatEndsOnTheLineKeepsItsEndEdge fail, testCloneAndRightToLeftKeepTheEdge passes (it pins what stays;
    l43/sw2.log).
  - Kotlin `ClampSliceTest` (3) + `ClampCutTest`: BUILD SUCCESSFUL (l43/kt1.log). With the same change: "a box cut by
    the clamp has no end edge" and "a box that ends on the line keeps its end edge" fail, 3 completed, 2 failed
    (l43/kt2.log).
  The tests read the block-ellipsis-004 document already in FirstLetterLaneDocs (real corpus data).

Cells expected to pass: none promised. Picture corrected in part: block-ellipsis-004 on both natives (the right side;
top and bottom are still missing, below).
Risk: small. The rule runs only inside ClampCut's rebuild (capture mode), only for the one inline element line N ends
in. Fixture baselines: none move.

## Not fixed, cause traced

### Item 2, the rest: top and bottom border of the inline box (block-ellipsis-004, -005, -006, both natives)
Cause: not the clamp. A bordered inline member of a folded paragraph has its border as a "stated loss" in
InlineSpanRing (`borderLossTypes`; draw.log: "styled-span fold STATED LOSS: border-box-ink(...)"). Since lane L10 of
this wave MemberSideSpace turns the LEFT and RIGHT border into painted strips of the line (`border(_:_:)`, strips of
kerned no-break space); nothing paints the top and bottom sides. Every folded inline member with a border has this,
not only clamped ones. What it needs: a painter for the member's box over its glyph range (the place
MemberDecorationLines / DecorationRanges already paint a member's own underline), two lines at the top and bottom of
the content area that also cover the side strips, on both runtimes. Too large for the time of this lane; not started.

### Item 1: line-clamp-005, -006, -007 iOS, lines 1 px off
The ellipsis face is not the cause. Measured ink rows (reference / wave57-final iOS / now):
006: line 2 58-68 / 58-68 / 59-69; "Line 3" 96-111 / 96-112 / 95-111; "Line 5…" 186-196 / 186-196 / 187-197.
005: line 2 58-68 / 58-68 / 59-69, and that line holds no marker. Experiment: line-clamp-005 with its LineClamp
declaration taken out of the document (l43/exp, l43/macx) draws line 2 at 59-69 and "Line 3" at 95-111 as well. So
the 1 px is how the SwiftUI runtime places the lines of an ordinary `white-space: pre` text run with
`line-height: 32px` (16 px serif) next to a block child; before this wave the clamped element kept its LineClamp and was drawn
with the height cap; ClampCut (L11) now removes the clamp, so the element is drawn as the unclamped one is. Which code
placed the lines under the clamp was not read (LineClampHeightCapLayout is the likely place). Not traced further (which rounding of the half-leading differs between the two paths). Android: these
three pages have the same rows as in wave57-final.

### Item 1, second part: block-ellipsis-030 Android
Rows of the last box: reference 119-137, wave57-final Android 119-136, now 119-136: unchanged by the wave, the box is
1 px shorter, not lower. Older than the wave; not traced.

### Item 3: block-ellipsis-012 Android, two markers
Not reproduced on wave58/join: the device picture of this lane's run (l43/droid1) shows ONE marker
("This line should have an ellipsis…", unlike the reference 1528 -> 826), and so does the Mac replay. The picture with
two markers is the joined run's older one (join1/dp2, 06:07). This lane's rule cannot reach the page (line N ends in a
block's own text, `head` is not called). ClampCutTest already pins "no clamp left on the handed block".

### Item 4: css-text/hanging-punctuation/hanging-punctuation-inline-bound-001 iOS, one green block
Cause: the host has no text of its own and one `<span>` with a background and a border whose text wraps to three
lines. There is no paragraph fold (no runs), LoneInlineBox declines (it takes text that surely fits one line), so the
span is drawn as one block box around all its lines. Per-line pieces exist (InlineBoxFragments, css-break-3 §5.4) but
that file takes only a box with a border radius, without a border and without a FontFamily of its own ("a square one
looks the same ... but for the strips between its lines, which other tests judge"). Opening that gate to square
bordered boxes changes every wrapping inline box with a background in the corpus: no small way; not built.

## What the next wave needs
- A top/bottom border painter for folded inline members (both runtimes); then 004-006 are complete.
- The 1 px line placement of a multi-line `pre` run with a declared line-height beside a block child on SwiftUI
  (compare the pinned-line-box path with the ordinary one on line-clamp-005 without its clamp).
- InlineBoxFragments for square and bordered boxes.
- ClampSlice for an inherited `direction: rtl`.

STATUS: PARTIAL — item 2 half done (end edge fixed, top and bottom border not), items 1 and 4 traced and not fixed, item 3 not a fault on the joined tree
