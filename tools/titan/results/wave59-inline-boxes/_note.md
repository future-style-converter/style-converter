TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w59/trees/L3-inline-boxes (branch wave59/L3-inline-boxes)

# Lane L3 of wave 59: boxes of inline elements

Items 59.13 and 59.26 (without its paragraph on nested backdrop roots).
All numbers "a -> b" are pixels unlike the reference unless they say SSIM.
SSIM is `diffWebVsRef` of inject-wpt-block.mjs (the function of the gate) on
the lab's pictures. iOS: Mac lab. Android: the lab's emulator.

## U1-member-boxes (06e82012f)

Wrong: a bordered or padded inline element (`<code>`, `<mark>`, a span) in a
sentence was either refused by the line fold, so the sentence stood on several
lines, or painted as two side strips without a top and a bottom border.
`<code>`, `<kbd>`, `<strong>`, `<mark>`, `<small>`, `<del>`, `<ins>` refused always.

Changed, the same on both natives:
- `MemberBox` (new): what one member paints around its glyphs. One piece per
  line; border, padding, radius and background; open at a line's end. The
  vertical padding and border paint outside the line and take no height.
  `MemberBoxPaint.kt` / `MemberBoxLayer.swift` (new) draw it behind the text.
- `MemberSideSpace`: side margin, border and padding are now one transparent
  strip in front and one behind. `em` lengths are read. The old limits (padding
  with a background, strips beside member lines) are gone.
- iOS strip: a U+2011 at 0.01 pt instead of a no-break space. TextKit leaves
  white space out when it centres a line, so a centred line stood 2 px right.
- `DecorationRangeOverlay.swift`, `ClampSlice` (both): lines and the clamp's cut
  count the strips; the cut also opens the right end's two corners.
- `PhraseMember` (new, both): the browser's own declarations of the phrase
  tags, for declarations the author did not write. `<code>` gets 13/16 of the
  size as Blink does (FontBuilder::CheckForGenericFamilyChange).
- `FaceMarks` (both): the pre-break measures spaces and signs of a monospaced
  box in its face. Seen on the fixture on iOS: two spaces measured in Inter
  made a line fit that TextKit then broke, and the box was lost.
- `ShiftedSpanLineGrowth.kt` (Android only; iOS already did it): a bigger word
  under another line grows its line. It did so only when the word was shifted.
  This is the third trap of tools/titan/results/wave58-inline-borders/_note.md.
- `MonospaceFace.kt` (new, Android): ascent and descent of the monospaced face.
- Fixture `fixtures/properties/typography/inline-code-and-mark.json`, 6 components.
  It has NO baselines yet: `UPDATE_BASELINE` belongs to the gate.

Proof:
- block-ellipsis-004 / -005 / -006 Android 1260 -> 253, 1305 -> 302, 1305 -> 302;
  SSIM 0.9819 -> 0.9995, 0.9818 -> 0.999, 0.9818 -> 0.999. Rows of ink are now
  those of the reference (the third line stood 1 px high and had no box).
  iOS SSIM 0.9886 -> 0.991, 0.9884 -> 0.9907, 0.9884 -> 0.9907.
  Looked at on both: blue box on four sides, open on the right in -004.
- Two pages of ordinary sentences (code, mark, kbd, strong, small, a red border
  over three lines, a centred line, 24 px text) drawn by Chrome and by both
  natives and compared by eye: same lines, same boxes, same radii.
- The fixture, through the converter and drawn on both natives: looked at. NOT
  compared with a Chrome picture of the fixture itself; the page of phrase tags
  (same sentences) was. The first sentence breaks one word earlier on iOS than
  on Android: with no `monospace` face registered in the document iOS uses SF
  Mono (about 2 % wider), as it always did for a whole monospaced paragraph.

Pins changed because they held the defect: Compose MemberBoxFoldTest,
InlineRunFoldTest (block-ellipsis-004 case; `<mark>` out of flow now refuses for
its position), MemberChainTest; Swift MemberBoxFoldTests, MemberChainTests,
InertInitialValueTests, InlineRunFlowTests (`<strong>` folds; `<q>` still refuses).

## U2-lone-box-over-lines (97fdc8976)

Wrong: an inline element that is the only content of its block and needs more
than one line was one rectangle around all lines. On Android the strips of such
a box also turned `hanging-punctuation` off, and Japanese text in a monospaced
paragraph stood 5 px low.

Changed:
- `LoneInlineBox.paragraph` (both): such an element becomes the member of a
  paragraph, and U1 draws it.
- `StripMarks.kt` (new, Android): the pre-break of hanging marks counts strips.
- `SystemFaceLine.kt` (Android): the step for a system face now also with a
  monospaced first font (`MonospaceFace`).
- `IdeographBreaks` (both): no break behind U+FEFF (UAX 14 LB11).

Proof, css-text/hanging-punctuation:
- hanging-punctuation-inline-bound-001 iOS 53399 -> 2663, SSIM 0.6273 -> 0.9944;
  Android 55282 -> 5090, SSIM 0.6176 -> 0.9617. Looked at on both: three
  boxes, the full stop hangs in the second, rows 23-99, 113-189, 203-279 as in
  the reference. (Web fails: Chrome does not hang marks.)
- hanging-punctuation-block-bound-001 Android 11820 -> 5069, SSIM 0.8454 ->
  0.9594. Looked at. These two are the only documents of the corpus with
  system-face letters in a monospaced paragraph (script over all sections).

## U3-inline-backdrop-filter (2ffe45219)

Wrong: `backdrop-filter` on an inline element was dropped or refused the fold.

Changed: `InlineBackdrop` (new, both). Chrome filters the ONE rectangle around
all pieces, with the corners of that rectangle; so do we (visible in
border-radius-change beside the shorter first line). `MemberBox.backdrop` and
`InlineBoxFragments.backdrop` carry it, `InlineSpanRing` admits it in the fold.
Corners with a `corner-shape` cut the patch too.

Proof, filter-effects:
- backdrop-filter-border-radius-change iOS 5283 -> 4893, Android 5562 -> 5175:
  the blurred patch beside "Hello" is there on both, as in the reference.
- backdrop-filter-inline-positioning iOS 75522 -> 41861, Android 75880 -> 42317:
  boxes 1, 2 and "AB" + 3 stand at the right place on their own lines. Box 4 is
  still about 50 px low, so the test keeps failing on both (web fails too).
- backdrop-filter-corner-shape-change unchanged on both (a first version without
  the shaped corners made Android worse there; fixed and drawn again).

Limit, said in the code: the first pass leaves out the whole paragraph, not only
the box. A box that lies over letters of its own paragraph does not filter them.
Chains other than blur and invert are logged and not drawn (as for blocks).

## Tests seen to fail with the fixes taken out

Android (13 of 748): InlineBackdropTest 1, InlineRunFoldTest 2, LoneInlineBoxTest 1,
MemberBoxFoldTest 1, MemberBoxTest 6, ShiftedSpanLineGrowthTest 1,
HangingPunctuationTest 1, and SystemFaceLineTest 1 (run on its own).
iOS: InlineBackdropTests 1, InlineRunFlowTests 3, LoneInlineBoxTests 1,
MemberBoxFoldTests 1, MemberBoxTests 5.
Most use converter output of the tests above, written into the test file.

## Checks on the finished tree

- Compose runtime and harness, all tests: 4683, 0 failed. Runtime again with
  wave58-final's documents copied in: 0 failed, 0 skipped.
- Swift (Catalyst), the touched classes: 146 tests, 0 failed. The FULL Swift
  suite was not run; web, converter and the tooling suite were not touched
  (only tooling's gen-fidelity test was run, for the fixture: green).
- Every commit alone: U1 and U1+U2 pass Compose typography.* and borders.*, and
  78 Swift tests of seven touched classes; the last commit is the finished tree.
- iOS pictures, all 1435 documents, before the last edit (FaceMarks and the
  member's face); after it 197 documents: every one with inline children, a
  backdrop filter or system-face text in a monospaced paragraph. 6 changed for
  real. 15 differ by 1/255 at most (gradients, buttons, clips, backdrop
  filters); two of them differ between two runs of this lane too, so it is noise.
- Android pictures: those 197, not all 1435. 7 changed, 187 are pixel-identical
  to wave58-final, 3 are the lane's own pages.
- Everything was drawn on the Mac lab and the lab's emulator, never on the
  iOS simulator of the gate.

## Cells

No verdict was forecast to pass beyond these three:
- css-text/hanging-punctuation/hanging-punctuation-inline-bound-001 iOS 0.6273 -> 0.9944
- the same, Android 0.6176 -> 0.9617
- css-text/hanging-punctuation/hanging-punctuation-block-bound-001 Android 0.8454 -> 0.9594

The two Android values are only 0.01 above the bar of 0.95.

Pictures that passed while wrong and are right now: block-ellipsis-004, -005,
-006 and backdrop-filter-border-radius-change, each on iOS and Android.

carriers.json lists backdrop-filter-inline-positioning under U1 as a precaution;
the picture was only drawn with all three units in.

## Dropped, with the reason

- Box 4 of backdrop-filter-inline-positioning: an inline element straight in
  the body. The harness places it (ComposedRootInlineFlow), not the runtime,
  and the web cell fails as well. The reference also has a white margin around
  the orange that no platform draws. Belongs to 59.50.
- Android: a centred paragraph WITHOUT a width stands at the left
  (`placeholderFillsParentWidth`). Older than this lane, seen on the page of
  sentences; two corpus documents have the shape: discard-multicol-003 and
  direction-upright-001. The fixture gives its paragraph a width.
- The backdrop-filter paragraph on nested roots: lane L4.

## For the next wave

- `box-decoration-break: clone` over several lines is logged and drawn as slice.
- Compose: the pre-break outside the hanging path still measures a strip as a
  raw glyph.
- iOS counts strips in the pre-break only for letters below U+0590.
- A box's backdrop filter does not see the letters of its own paragraph.
- Baselines for inline-code-and-mark: 6 components, three platforms.

## After the check

Branch wave59/fix-inline (from wave59/join), one commit per defect. Drawn before
and after on both natives: four own pages (letter-spacing; lines with a bigger
member; face and size of `<code>`; ordinary boxes) beside Chrome's pictures, and
33 corpus documents: the lane's 7 carriers, all 28 with a relative font size
(three are carriers) and hyphens-auto-control. The 33 are pixel-identical to
before on both natives, so no cell moves.

1. iOS, letter-spacing beside a boxed member (c394f2988). `letter-spacing` is a
   tracking of the whole label and SwiftUI lets it replace the kern a strip was
   made of. The strip is a tracking of its own now (MemberSideSpace.text).
   Letter behind the box of "Wide box gap.": x 125 -> 131, Chrome 131.
2. iOS, a box beside a bigger member (dc877a363). The box followed what CSS adds
   to the paragraph's height, but SwiftUI makes a line as high as its largest
   letters. MemberLineRows (new) counts the rows as SwiftUI lays them out; its
   test reads SwiftUI's own baselines. "large edge": box from 210 to 216, its
   letters start 8 px under the box's top as in Chrome. The whole line stands
   2 px lower than in Chrome, as before. Lines after a grown one are right too.
3. Android, bold `<code>` (5d970a276). The weight was not lost: the member was
   drawn in Droid Sans Mono, which has no bold, with a synthetic bold that hardly
   shows at 13 px. The feeders pin DejaVu Sans Mono (regular and bold) only for
   a document that NAMES monospace; since U1 the runtimes choose that face for
   the tag alone. mono-pin.mjs now looks at the tags too. An app without that
   pin still draws the weak synthetic bold of the system face. iOS took the bold
   one of the pinned faces for weight 500; it takes the regular one now
   (css-fonts-4 5.2). One corpus document has such a tag
   (hyphens-auto-control); it names monospace and does not change.
4. Size of `<code>` under 1.5em (8847ca9b4). Compose read type "length" on the wire
   as an absolute size; `1.5em` has it too. Swift drew that case right by luck:
   its resolver drops the declaration and keeps the pixels, so 1.5rem, and 1.5em
   under a 16px parent, came out too small there. FontSizeOrigin (new, twins)
   keeps Blink's IsAbsoluteSize bit by the unit and the parent. Every
   line of the page looks as in Chrome on both natives. Not covered: `calc()` and keywords
   (`large`) count as relative; Chrome says 24px for calc(1em + 8px).

False comments corrected: PhraseMember.sizeFactor (both), MemberSideSpace.kt.

Tests: Swift 141 (13 classes), Compose 279, mono-pin and feeders 111, all green.
Each repair taken out makes its tests fail: Swift 15 assertions in MemberBoxTests,
MemberLineRowsTests and FontSizeOriginTests; Compose 4 of 6 in FontSizeOriginTest;
mono-pin 1.

Found, not repaired: in a justified line a box does not follow its letters where
a stretched space stands before it or in it, on BOTH natives (own page: the box
stands about 6 to 8 px left of "in a box"). Same before these repairs. iOS: runMeasurer
does not know `justifiedGaps`. Android: not traced.

STATUS: COMPLETE
