# Wave 56 mining: css-text-decor

Run of record: `wave55-final`. Section: web 42 pass / 6 fail, iOS 31 / 17, Android 29 / 19 (42 failing cells, 19 tests).

How the numbers were obtained. All 19 tests were looked at (reference, web, iOS, Android). Numbers marked **sim** come
from shifting or copying pixels in the captured PNGs and re-scoring with the campaign scorer (`diffWebVsRef`); the harness
reproduced known cells first (line-through-vertical android .9447, propagation-04 android .9439). A sim is not a device
result: expect .01-.02 of raster loss. Nothing was built, run or edited.

Paths: `EX` = `tools/titan/extract-fixture.mjs`; `C/` = `runtimes/compose/src/main/java/com/styleconverter/runtime/`;
`S/` = `runtimes/swiftui/Sources/StyleConverterRuntime/`. Test names drop `css/css-text-decor/text-decoration-` when obvious.

Honest total if every candidate 1-6 is built: about +11 cells (range +6 to +16).

| # | cause | cells it can move | likely | effort | confidence |
|---|---|---|---|---|---|
| 1 | h1 UA margin baked on the wrong axis in vertical modes | inset-012, -013 | 2 (web) | small | high |
| 2 | UA heading units re-landed, plus sup/sub line growth | inset-005, -006, -014 | 4 | medium | medium |
| 3 | Android 4dp leftover on rotated text | line-through-vertical | 1 | small | medium |
| 4 | Android space at line start; empty block margins | skip-spaces-001, propagation-04 | 2 | small | medium |
| 5 | iOS ignores installed Arial / Times | inset-007, -008, dotted-001, -002 | 2 | medium | medium |
| 6 | web ruby annotation size | ruby-text-decoration-01 | 1 | small | low |
| 7 | iOS has no rotated vertical text; abspos anchor in vertical blocks | inset-012, -013, line-through-vertical | 3 | medium | low |
| 8 | `writing-mode: initial` dropped by the converter | inset-orthogonal-block-001 | 0 | small | low |
| 9 | text-decoration-color natives | text-decoration-color | 0 | large | low |
| 10 | subelements-002 / -003 | 4 cells | 0 | large | low |

## 1. The h1 UA margin is baked as top/bottom in vertical writing modes

**Visible.** inset-012 / -013: web wraps "fox" into a second column (ink y 109-359); the reference has one column (y 88-394).

**Cause.** `EX` `UA_H1_PROPS` (line 2818) hard-codes `margin-top/-bottom: 21.44px`; applied in `collapseInlineRun` (3170),
`node.uaHeadingProps` (4477) and `Object.assign(props, node.uaHeadingProps)` (11309). The UA rule is `margin-block`, which is
left/right in a vertical mode. The extra 42.88 px leaves 277 px of inline room for a 307 px line. Web still has its own UA
left/right margin, so x is already right.

**Cells.** 012 web .9405, 013 web .9417. Also 012 android .8810 / ios .8932, 013 android .9162 / ios .8968 (need #3 and #7 too).

**Fix.** When the inherited writing mode is vertical or sideways, bake the margin on the block axis (left/right).

**Why it crosses.** The remaining web difference is the underline covering the whole run instead of "brown" only, the same
residue as inset-001 to -004, which pass on web at about .985-.99.

**Android follow-on (sim).** 013 at the exact position .9848, 1 px off .9719, without the bottom anchor .9488.
012 with the right anchor .9706, without it .8811. So Android needs this + #3 + the static-position anchor in #7.

**Risk.** IR census over the whole run: exactly these 2 documents have a UA heading inside a vertical mode. No passing cell touched.

**Prior.** None found for the vertical axis.

## 2. UA heading margin + face were reverted for a reason that only affects headings with sup/sub

**Visible.** inset-005, -006, -014 natives: heading text at 16 px size and in the wrong place; reference is a 32 px heading.

**Cause.** Wave 55 L4 built the 2em face (U2) and the UA margin (U1) and reverted all four units at stage 1 because the heading
sat "5 px too high". The probe file `tools/titan/results/wave55-gate/stage1/wave55-pre/probe-ua-heading-margin.txt` says more:
- **-014 has no sup/sub and landed exactly** (ink bands 129-154 and 163-185, same as the reference, on both natives).
  Device scores were ios **.9936** and android **.9867**.
- Only -005/-006, which contain `<sup>` and `<sub>`, were high: first ink at 129 (iOS) and 127 (Android) against 134.

The missing piece is CSS 2.1 §10.8.1: raised and lowered inline boxes grow the line box. At 32 px the strut top is 31.64 px
above the baseline; the sup box (26.67 px font, raised 11.67) reaches 38.0, so the line grows **6.4 px** on top; the sub adds
6.0 px below. The resulting baseline pitch of 46 px matches the reference. The margin was correct all along.

**Cells.** 014 ios .9238, android .9230. 005 ios .8995, android .9000. 006 ios .8987, android .8993.

**Fix.**
1. Re-land `tools/titan/results/wave55-ua-heading-margin/unit-U{1,2}-{ios,android}.patch` and `seam-1..4.patch`.
2. Add line growth for raised/lowered spans in the folded label: Compose `C/typography/inline/InlineSpanContent.kt`
   (`InlineSpanRing.shiftPx`), iOS `InlineSpanRing.swift` and the placeholder label.

If step 2 slips, 014 can ship alone only with a rule that keeps 005/006 out (a heading containing a shifted span); otherwise
those two failing pictures get a wrong heading position again.

**Expected.** 014 x2 (device-proven), 005/006 iOS x2 (wave 55 replay ceiling .9976/.9977). Android 005/006 are not counted:
the abspos child is not shrunk to fit, so "fox" does not wrap (replay .9791 with "fox" clipped, .9959 with it fixed). A pass
there without the wrap would be degenerate.

**Risk.** Same carrier set as wave 55 L4: every native UA heading. Pre-register expected ink bands per carrier. The `-014`
"[M] face ink" instrument reading was wrong (1757 against 1907 px) and must be re-pinned. Reverting: U2 before U1.
Line growth touches every folded host with sup/sub.

**Prior.** Wave 54 L5 held; wave 55 L4 reverted: BACKLOG 512-560 item (g) and 2730. The line-growth diagnosis is new.

## 3. Android: a leftover 4dp padding on rotated vertical text

**Visible.** line-through-vertical: Android text sits 4 px right and 4 px down. On css-writing-modes available-size-001 the
Android box is 33x21 against 25x12 in the reference.

**Cause.** `C/core/renderer/ComponentRenderer.kt:7931`, in `verticalGlyphRun`:
`Modifier.padding(4.dp).then(emphasisModifier).then(decorationModifier)`. It is the last `padding(4.dp)`; the horizontal branch
has none in capture mode.

**Cells.** line-through-vertical android .9447. Also a precondition for 012/013 android.

**Fix.** Drop the padding under `LocalWptCaptureMode` (or everywhere, after checking the dark-stage baselines).

**Why it crosses.** Sim: both axes corrected .9571; x only .9631. Still wrong after it: Inter instead of Times, and a 2 px
strike instead of 5 px. **Margin is thin** (.007).

**Risk, passing Android cells on this path.** css-writing-modes available-size-001 to -005, -012, -013, -014, -017, -018 (about
.979); ch-units-vrl-003/-004 (**.9507, no margin**); baseline-with-orthogonal-flow-001 .9817; select-appearance-none-vertical x2
.9549; float-vlr-014 .9967; css-gaps flex-gap-decorations-031/-032 .9585; css-multicol column-fill-balance-orthog-block-001 .9531.
Most should improve since the shift is wrong for all of them, but ch-units must be probed first. Failing ones that may rise:
flex-gap-decorations-006 .8223, hyphens-vertical-001 .8819, inline-box-border-vlr-001 .8474.

**Prior.** None found.

## 4. Android: a collapsible space is painted at the start of a line; empty blocks keep both margins

**Visible.** skip-spaces-001: second line starts at x 22, reference 17. propagation-04: "dolor", "amet", "consectetur" start 4 px
to the right, and there is an extra 16 px gap.

**Cause.**
- (a) A host made only of text and `<br>` (skip-spaces-001) is deliberately refused by `C/typography/inline/InlineRunFold.kt`
  ("br-stacked-equivalent"); a host with a block child (propagation-04) also stays stacked. The stacked path in
  `ComponentRenderer.kt` (about line 3987, `InlineRunPlan.Entry.Text -> PlaceholderContent(rawText = entry.text)`) passes
  " dolor " as is. css-text-3 §4.1.2 removes collapsible spaces at the start of a line. iOS does not show the defect.
- (b) propagation-04 has an empty in-flow `<div>` with `margin: 1em 0`. CSS 2.1 §8.3.1 lets its own margins collapse through.
  `C/spacing/BlockMarginCollapse.kt` does not do it, so 16 px are added (on iOS too).
- (c) That div is empty only because of an extractor error. The source has one unclosed outer `<div>`. `EX` `walkChildren` pairs
  the last `</div>` with the outer div and gives the innermost div a zero-length body, so "amet" lands in the wrong parent
  (reproduced by calling `extractBodyTreeNested` on the markup). `adoptsUnclosedBody` refuses it: no inline `style=`.

**Cells.** skip-spaces-001 android .9389, propagation-04 android .9439. propagation-04 ios passes at .9504 and would gain margin.

**Fix.** (a) Trim leading collapsible space of a text entry in the stacked path, unless white space is preserved. (b) Collapse an
empty zero-height block through itself, or fix (c). Prefer (b): `EX` comments say widening (c) drifted 115 fixtures and lost
content in 15.

**Why it crosses.** Sim: skip-spaces-001 .9613 with (a) alone. propagation-04: (a)+(b) .9849, (b) alone .9733, (a) with all
missing underlines but not (b) .9471, so **(b) is required**.

**Do not lift the fold refusal.** Wave 48 W4 measured that: 29 host decisions flip, about 16 of them passing tests. Trimming
the string is narrower and keeps the stacked layout.

**Risk.** Passing Android hosts with text after `<br>`: revert-val-001/-002, revert-layer-006, block-ellipsis-002/-003,
backdrop-filter-edge-clipping .9533, -paint-order .9533, -clip-rect .9574, clip-path-filter-order .9548, display-contents-details-001,
appearance-auto-details-list-item. They should rise, not fall. Failing carriers with the same stray space: backdrop-filter-fixed-clip
.9481 (**possible extra flip, outside my share, not simulated**), balance-grid-container .8724. (b) touches the shared
margin-collapse contract, pinned on both natives.

**Prior.** The fold refusal (waves 47, 48) as above; no attempt at trimming found.

## 5. iOS ignores installed named fonts (Arial, Times New Roman) and `text-underline-offset`

**Visible.** inset-007/-008, dotted-001/-002 on iOS: wrong typeface and widths. inset-007: underline at y 163 against 170.

**Cause.** `S/Renderer/StyleBuilder.swift:575` resolves family names only through `DocumentFontRegistry` (document `@font-face`).
Everything else falls to bundled Inter or New York. The simulator runtimes contain Arial and Times New Roman with the same
version and metrics as the macOS files the reference used. Separately, `TextUnderlineOffsetApplier.swift:11` stores the value
with the comment "captured, no SwiftUI path"; `DecorationOps` never reads it.

**Cells.** 007 ios .8732, 008 ios .8762, dotted-001 ios .5318, dotted-002 ios .5426.

**Fix.** After the document registry, walk the family list in order; resolve Arial, Times and Times New Roman through UIFont, using
`FontFaceMatcher.faceName(family:desiredWeight:)` for bold; gate it on WPT capture; leave Courier New out. Then feed the
underline offset to the decoration painter. `fontFaceName` already drives paint, measurement and line metrics.

**Why it crosses (sim).** 008: 1 px off .9852, 2 px off .9717. 007: even with the underline unfixed .9757. Count 2.
dotted-001/-002 also need Chrome's rounded natural line height (105 px; iOS advances about 112): a row drift of 1,1,1 px gives .9665,
1,2,3 gives .8963. A coin flip each; not counted.

**Risk.** Census of affected families is small. The only passing iOS cell at risk is css-writing-modes bidi-plaintext-br-001.
Hebrew and Arabic glyphs that Arial covers must not be sent to the script fallback (`ScriptRunSegmenter`).

**Android.** The device image has neither font; 007, 008, dotted-001, dotted-002 are a font wall there without bundling Arimo/Tinos
(a download the user would have to approve).

**Prior.** Wave 55 L1 NB-ios (rounded normal line box) was reverted because hyphenate-character-002 ios was lost. Restrict any new
try to single-line text with a declared `normal`. Named fonts: no prior attempt found.

## 6. Web: ruby annotation is painted at full size

**Visible.** ruby-text-decoration-01 web .9491, 0.0009 short. The `<rt>` text is as large as the base (reference: half) and the
`<p>` underline is missing.

**Cause.** The IR carries Display RUBY / RUBY_BASE / RUBY_TEXT but nothing supplies the UA rule `rt { font-size: 50% }`. The element is
probably rendered without its UA style. **The web render path was not traced to a line.** Start at
`apps/web-harness/src/sdui/UaBoxlessDisplay.ts` (lines 91-109 handle `rt`/`ruby-text`) and
`runtimes/web/src/renderer/NodeRenderer.ts`.

**Fix.** Bake `font-size: 50%` for `rt` in the extractor's UA defaults, or in the web UA display map.

**Why it might cross.** Only 0.0009 is missing and annotation size is the largest visible difference. Not simulated.

**Risk.** Ruby tags appear in one other document in the run, direction-upright-002, which fails on all platforms. No passing cell.

**Prior.** `UaBoxlessDisplay.ts:52` records its own change moved this test by 0 px. Natives (ios .9289, android .9375) have no ruby
layout at all; each rb/rt is stacked. Wall for now.

## 7. iOS has no rotated vertical text; natives misplace an abspos child in a vertical block

**Visible.** line-through-vertical, inset-012, -013 on iOS: Latin text is drawn horizontally instead of turned 90 degrees.

**Cause.** `S/StyleEngine/typography/writing/VerticalTextFlow.swift` states it: rotated ASCII runs keep the horizontal branch;
`S/Renderer/VerticalTextFlowLayout.swift` handles upright glyphs only. Compose has the model to copy:
`C/core/renderer/VerticalRunIntrinsics.kt` (`rotatedRunMeasurePolicy`).
Second cause, both natives: `RenderAbsoluteChild` (`ComponentRenderer.kt:4723`) places an abspos child without insets at
top-left. In vertical-rl it belongs at the right edge, in sideways-lr at the bottom. `AbsposStaticPosition.kt` covers flex only.

**Cells.** line-through-vertical ios .9100; 012 ios .8932, android .8810; 013 ios .8968, android .9162.

**Expected.** Anchor + #1 + #3 give Android 012/013 (sims .9706 and .9719-.9848): 2. Rotation gives line-through-vertical ios
(by analogy with the Android sim, .9571): 1. 012/013 ios need all pieces and are possible extras.

**Risk.** Passing iOS cells: available-size-* (about .977), ch-units-vrl-003/-004 (**.9535**), flex-gap-decorations-031/-032 .9592,
select-appearance-none-vertical x2 .9615. Outside my share, column-fill-balance-orthog-block-001 ios (.9440) could flip.

**Prior.** Recorded as not done in the file header; no failed attempt found.

## 8. `writing-mode: initial` is dropped by the converter

**Visible.** inset-orthogonal-block-001: "horizontal" is drawn vertically everywhere.

**Cause.** `converter/src/main/kotlin/app/parsing/css/properties/longhands/typography/WritingModePropertyParser.kt` accepts the five
keywords and returns null for `initial`, so the IR gets a `Generic` unmapped entry and the child inherits sideways-lr.

**Cells.** web .7469, ios .7409, android .7721.

**Fix.** Map `initial` to HORIZONTAL_TB. A correct one-line fix, but **count 0**: on web the "vertical" column also sits about 78 px
too low (y 94-315 against 16-237), and natives also lack the underline on this host.

**Risk.** One document in the run carries it. A converter golden may need a new row. **Prior.** None found.

## 9. text-decoration-color on natives

**Visible.** android .6720, ios .6740. The first line is 3 px high and later rows 5 px high; the sub/sup pair takes two lines instead of
one; Android draws the overline and line-through in the text colour; the gold line is not gold on either platform.

**Cause.** (a) UA `<h3>` margin: 16 px used instead of 18.72 px (1em of its own size). (b) `<span><sub><sup></span>` with decorations is
refused by the inline fold. (c) Per-line decoration colours (`DecorationColorOps`). (d) `-webkit-text-stroke/fill` is unsupported (on web
too, where the test passes).

**Verdict.** (a) comes with #2 if its margin unit covers h3 and would align most rows; not simulated. Count 0; re-read after #2.

## 10. subelements-002 and -003

- **002 ios .7975.** `top` in em on the abspos divs is not resolved because the 2em font size is inherited from the wrapper; both lines
  print over each other at y 117. BACKLOG 2732 already routes it to layout. Fixing it should bring iOS near Android's picture, still failing.
- **002 android .9047.** Text 2 px high (no sup line growth, see #2) and a 2 px underline instead of 3 px. Re-read after #2.
- **003 android .9160, ios .9043.** The fold refuses the host because `<sup>` declares `text-decoration-color: green`, so "be",
  "underlined" and "." stack; Compose has no block-level decoration propagation (blue line missing), iOS paints it on wrong rows. Needs a
  coloured decoration channel per text range. BACKLOG 2704-2730.

Count 0 for all four.

## Cells I cannot explain, or that are walls

- **inset-025** web .4413, ios .4315, android .0000. The reference wraps each cell to four lines, web to two. Fixture values look right;
  I did not find why the widths differ. The Android capture is fully transparent, 390x9470 (BACKLOG 2163, 3885).
- **dotted-001 web** .9027. Chrome restarts the dots at the bidi boundary and the reference is built differently. Looks like a wall.
- **dotted-001** .5459, **dotted-002** .5924, **inset-007** .8579, **inset-008** .8637 on Android: missing fonts (see #5).
- **inset-011** android .6852, ios .6999. Needs the 2em face on an unfolded heading, double line height, a 20 px coloured underline offset
  and an Arabic face. Margin alone was replayed at .6913 / .7123.
- **ruby-text-decoration-01** ios .9289, android .9375. No ruby layout on natives.
