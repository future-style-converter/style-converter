TREE: $LAB/trees/L45-inline-borders

# Wave 58 — lane L45-inline-borders (top and bottom border of a folded inline member)

Branch `wave58/L45-inline-borders` on `wave58/join` (07c47254c). NO commit: the lane started at 07:21 with a hard stop
at 08:00, which is less than one picture round on iOS (mac.sh: about 20 minutes) plus the two unit test builds and the
one Android drawing. Nothing was built and nothing was changed; the tree is clean. What follows is the traced cause,
the reach and a plan. No unit test was written, no picture was drawn, no probe page was made.

## Item 1 — top and bottom border of a bordered folded member: NOT FIXED, cause traced (read in the code, not run)

Seen: `join1/ios3/cap/wpt__css-overflow__line-clamp__block-ellipsis-005.png` (joined code, iOS replay), opened: "Line 3"
has a blue bar on its left and on its right and nothing above or below. The Android picture was not opened.

Cause, by reading:
- `InlineSpanRing.admit` (Compose `typography/inline/InlineSpanRing.kt` about line 419, Swift twin
  `StyleEngine/typography/inline/InlineSpanRing.swift`): a member with a border style is admitted and its border is
  reported as `border-box-ink(...)` in `statedLossTypes`. Nothing downstream reads those types to paint.
- `MemberSideSpace.of` / `border(_:_:)` (L10) turns only BorderLeft/BorderRight into strips: on Compose inline atoms
  appended to the merged text in `InlineRunFold.foldPass` (`space.lead` before the member, `space.trail` after
  `lines += MemberDecorationLines.of(child, admitted.style, start, sb.length)`), on SwiftUI kerned no-break spaces
  written by `styledSpanText`. The top and bottom sides have no painter at all.
- The member's glyph range is known at exactly that place (`start` .. `sb.length` / `out.count`, WITHOUT the strips),
  and it is what `MemberDecorationLines.of` hands to the paragraph painter (`DecorationRanges.bands`, fed by
  `DecorationRangePaint` on Compose and `DecorationRangeOverlay` + `DecorationRunMeasurer` on SwiftUI).

Why this is not a few lines (three things stand in the way, all read in the code):
1. `InlineRunFold.foldPass` line 638 (and its Swift twin): `spacedMembers > 0 && lines.isNotEmpty()` bails with
   `member-spacing-with-lines`, and the second pass then folds WITHOUT the border strips. So handing the two border
   lines over as decoration requests would remove the side bars that are right today. The border lines need a list of
   their own, not `lines`.
2. SwiftUI: `DecorationRunMeasurer` measures x from the drawn string without the strips (L10's risk 1), so a range that
   starts behind a left strip is placed too far left by the strip's width, and the box edge must also COVER the strips
   (left edge = start of the leading strip). The strips have to enter the measurer first.
3. Vertical place: the lines painter counts from the baseline with underline rules (`DecorationColorOps.bandTop`). A
   border needs the content-area edges instead: top = baseline - round(ascent of the member's own font) - padding-top
   - border-top, bottom = baseline + round(descent) + padding-bottom. That geometry exists for the bundled face only:
   `InlineBoxFragments.pieces` / `contentHeight` (`HalfLeadingBaseline.ASCENT_EM/DESCENT_EM` times the member's px
   size; used by `SpanFills.behind`). In 005/006 the member is 24px bold italic in a 16px line, so the member's own
   size must be used (`admitted.style.fontSizePx` / `fontSizeEm`), and a raised member (`style.shift`) moves with
   `InlineSpanRing.paintedShiftPx`.

Reach (script over all 1435 documents of w58-trial: a component named by a `child` run of its parent, with a top or
bottom border style other than none/hidden; list in `reach.txt`): 11 documents.
- block-ellipsis-005, -006: a `<span>` with text, 2px solid blue on four sides: the targets.
- block-ellipsis-004: the same span with runs of its own (nested pieces; L10 keeps its whole border a stated loss and
  L43 removed its end edge): needs the painter over the range of all its pieces, and no end cap when ClampSlice opened it.
- filter-effects/backdrop-filter-inline-positioning: a span with `backdrop-filter`, refused by the fold
  (`member-prop:BackdropFilter`); not reached unless that gate changes.
- css-break/block-max-height-001b, -002b, -003b, block-min-height-001b and css-display/display-contents-dynamic-flex-001-inline,
  -none, display-contents-flex-001: tag-less block or `display: contents` members, not inline boxes; refused for older
  reasons and must stay untouched (the painter must be gated on an admitted inline member).

Plan for the next wave (both runtimes, twins):
- New `MemberBorderLines.kt/.swift` (about 120 lines): from the member's properties and folded style make
  `Edge(start, end, top|bottom, widthPx, colour, style, fontPx, shift, padPx, openStart, openEnd)`; only SOLID first,
  every other style logged through PropertyTracker and left a stated loss; `BorderTopColor` absent = the member's ink
  (currentColor). Collected in `foldPass` beside `lines` in a separate list `edges`, so rule 1 above is not touched.
- Paint per visual line with `DecorationRanges.fragments(start, end, lines)` (already gives isFirst/isLast = the
  css-break-3 5.4 slice: only the first fragment reaches over the leading strip, only the last over the trailing one;
  `BoxDecorationBreak: clone` every fragment). Compose: a `drawBehind` next to `SpanFills.behind` in
  ComponentRenderer.kt about line 9088, x from `getBoundingBox` of the range widened by the neighbouring atom boxes, y
  from `InlineBoxFragments.pieces`. SwiftUI: an overlay beside `rangedDecorationOverlay` (ComponentRenderer.swift about
  line 7276), after the strips' widths are added to `DecorationRunMeasurer` (this also removes L10's risk 1).
- The side strips are as high as the line today; with the ring they must be as high as the border box (content area
  + padding + the two border widths), otherwise the corners do not meet. Check in the picture.
- No line height change: the painter only draws (CSS 2.1 10.8.1); the gate `PAINT_ONLY_TYPES` of MemberSideSpace for
  top/bottom padding ("only on a box that paints nothing") has to admit a bordered box once the ring is painted.
- Remove `border-box-ink` from the stated losses only for the sides actually painted.
- Tests on the block-ellipsis-005 document (already in FirstLetterLaneDocs): the fold yields two edges over "Line 3"
  with 2px blue, and none for a `display: contents` member; fails with the collection removed.
- Pictures: the three block-ellipsis pages on both natives, the 11 reach documents, and `mac.sh ALL`; two probe pages
  against headless Chrome (a wrapping bordered span with text around it; nested bordered spans).

## Item 2 — hanging-punctuation-inline-bound-001 (iOS): NOT STARTED

Only allowed after item 1. L43's trace stands (wave58-clamp-lines/_note.md, "Item 4"): no fold (the host has no text
of its own), `LoneInlineBox` declines a text that wraps, `InlineBoxFragments.of` returns nil for a box with a border
or without a radius. Not verified again by this lane.

## Unrun tests

None written.

## What the next wave needs

The plan above, started early in the wave: it is one unit of about two new files per runtime plus two call sites, and
it needs at least two iOS picture rounds.

STATUS: PARTIAL — nothing committed; item 1 traced with reach and plan, item 2 not started (39 minutes between start and hard stop)
