TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/R1-lists

# Repair R1 — two Android list pictures

Branch `wave56/R1-lists`, two commits on `campaign/wave56` (46180096). Both pictures repaired in code (the second becomes readable but its cell keeps failing, see U2); the wave fixes
that exposed them (L1 U2-inserted-text, L4 U4-string-markers) are right and stay. No device was used, so every native
result below is a prediction; the iOS lines were also drawn in a unit test. No extractor, converter or web change.

## U1-zero-height-text — 637befdf — css-pseudo/first-letter-list-item-dynamic-001, Android

**Cause.** The test's script moves the "X" into an inner div. Since L1 U2-inserted-text the document says so (before, the X was
still the list item's own text). The letter floats, so the browser's height for that div is 0. On Android a 0px box
forces its text to 0px too, and Compose's `TextLayout.paint` draws nothing when the canvas clip is empty (read in the
ui-text 1.13.1 bytecode: `getClipBounds` false -> return). Any height above 0 paints all lines, so only 0px is
special. iOS and web paint it. Not L4 U5-marker-geometry (this item's marker is `outside`, which paints nothing for a
box that is not an `<li>`) and not L3 U2.
**Change.** `ZeroHeightOverflow.applies` (L11 U5's rule for 0px boxes, css-overflow-3 section 3) also answers yes for a box
that holds only text. The box still reports 0px. Not for a clipping box, a vertical run, or inside multicol.
**Proof.** `ZeroHeightOverflowTest`, new test on the wave56-probe IR; fails without the text rule. The same mechanism is
device-proven for a child box: empty-render-target-capture Android .9565 -> 1 in wave56-probe.
**Predicted.** The X is back in its old place: .9964 -> about .9987, the wave56-open score. It is still black: no
runtime applies `::first-letter`.

## U2-marker-line — f799d90b — css-pseudo/first-letter-exclude-block-child-marker, Android and iOS

**Cause.** Two older faults in where an `inside` marker is put; the right, longer marker text of L4 U4 made them visible.
1. A `display: list-item` box that is not an `<li>` painted its marker as a box of its own. On Android that box and the text
   share one place ("marker" on "item"); on iOS the text went one line down, onto "after".
2. An `<li>` that starts with a block box got its marker beside that block instead of on a line above it.
**Change.** New twin files `ListMarkerLinePlacement` (Kotlin, Swift) with two rules from css-lists-3 section 3.5 (an inside
marker is the item's first inline box):
- `sameLinePrefix`: an item that holds only text paints the marker in front of the text, as one line.
- `ownsFirstLine`: an `<li>` whose first in-flow content is a block box paints its marker on a line of its own at the
  top of the item (CSS 2.1 section 9.2.1.1). The list hands the marker to that one item, matched by id.
**Proof.** Swift draws the first list from the wave56-probe IR: lines `1.` / `marker item` / `after`, 15px apart, twice; ink
0-65 and 0-25 as in the reference. Before: `1. marker` / `item` over `after`. The same test draws `1. text` in one line for
change-list-style-position-003. Kotlin tests the two rules on the same IR and checks the renderer calls in its source.
Seen failing: Swift 3 of 5 with either rule off; Kotlin 3 of 4 with both rules off, the 4th with the renderer restored.
**Predicted (corrected after the check).** The text becomes readable and follows the reference's flow, but the cell STAYS
FAILING on Android and iOS, at about .84. Today's .8436 / .8408 may even drop to about .837: that is not a regression.
Reason: the whole picture stands 60px too far left (ink starts at x=56, reference x=116) and this repair does not move it.
Scored with `diffWebVsRef`: the reference itself moved 60px left .837; the same with black letters and `2.`, the best this
repair can give, .8369; the web picture, which already has this flow in its first two lists, .838. The first version of
this note said "pass": its mock-up (.998) was drawn at the reference's x and so hid the offset.
**Why 60px left (separate cause, not in this lane).** `body { margin-left: 5em }` reaches the runtimes as
`{original:{v:5,u:EM}}` without px. The canvas honours body margins only in px, by a written rule (`resolveCanvasMargin`
in the web harness, `resolveComposedCanvasMargin` on Android, `UABlockMargin.canvasBodyMargin` on iOS); a px margin works
(first-letter-skip-marker, 100px, lands at the reference's x). The same fault holds first-letter-exclude-inline-child-marker
and first-letter-exclude-inline-marker to the left on all three platforms. The body's own 12px font size is in the document,
so 5em = 60px could be computed; that is work for a later wave.
**Still wrong, not touched.** The `i` is not green; the second number reads `2.` where the reference has `3.` (the inner
list items count too); `1.` is 3px narrower (tabular digits, known from L4 U5).

## Every document the changed paths reach
`R1-lists.census.py <run folder>` over all 1435 documents of wave56-probe:
| document | unit | now (Android / iOS) | why it is safe |
|---|---|---|---|
| first-letter-list-item-dynamic-001 | U1 | P .9964 / not reached | text appears where the reference has it |
| first-letter-exclude-block-child-marker | U2 | f .8436 / f .8408 | the target; readable afterwards, still failing at about .84 (body `em` margin, see U2) |
| change-list-style-position-002 | U2 | P .995 / P .9949 | reference: `i. text` on one line. Today Android paints `i.` over `text`; iOS and web put `text` under the border. The inner text moves to the reference; the two outer `outside` markers (bullet, `1.`) stay missing on both natives, as today |
| change-list-style-position-003 | U2 | P .9959 / P .9933 | the same with `1. text`; drawn in the Swift test |

Nothing else matches: no other box is 0px high with only text, no other non-`<li>` list item is `inside` with text, and
no other `inside` `<li>` starts with a block box (the counter-styles items hold absolute boxes, armenian starts with
text, change-list-style-position-001 with text, exclude-inline-child-marker with inline children). Web and wire: none.

## Tests run
Compose `lists`, `sizing`, `core`, `typography`, `layout`, `spacing` packages: pass. SwiftUI: every class that renders a component
plus all `List*` and `Inline*` classes, 416 tests: pass. The full suites were not run.

## Risks
- Do not count first-letter-exclude-block-child-marker as a gained cell, and do not read a move from .8436 / .8408 to about .837 as a loss: judge it by eye.
- Look at the four documents on a device; position-002 / -003 are passing pictures that change on purpose.
- `disc` / `circle` / `square` in front of the text of a non-`<li>` item is the font's glyph, not the painted symbol. No scored test has it.
- On web, `<o>` items still print `item` over `after` in the last two lists. Older fault, outside this task.

## Check findings
1. "The prediction for first-letter-exclude-block-child-marker is wrong; it will not pass": REAL. Reproduced (numbers under U2),
   prediction corrected in this note. No code change; both commits are unchanged. Found on the way: the position-002 row
   claimed too much and is corrected too. Touched tests run again: Kotlin 4 + 5, Swift 5, all pass.
STATUS: COMPLETE
