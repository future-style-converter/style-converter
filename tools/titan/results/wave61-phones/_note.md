# wave61 / lane phones: sizes in em, rem and calc() on iPhone and Android

Branch `wave61/phones`, head 71fbcb56e, with `wave61/wire` (14abf3ffa) merged. Samples whose twin is the same picture in Chrome, drawn like their px picture:

| written as | iPhone before | iPhone after | Android before | Android after |
|---|---|---|---|---|
| em (153) | 91 | 150 | 129 | 153 |
| rem (160) | 91 | 154 | 153 | 154 |
| calc() (159) | 24 | 159 | 21 | 159 |

(web on this branch: 153, 154, 159.) The 3 em samples left on the iPhone differ only in anti-aliasing: the sample's em has 8 digits and makes the text 12.00000009px. The 6 rem samples left are the test extractor's SVG pictures, see the wire note.

## U1 pixels-everywhere 19fb58f40, far-edge-and-tables 684816c15
Wrong: `ComputedLengths` turned em and rem into px for about 45 names, not the same ones on both phones.
Changed: `ComputedLengths` (both) walks every property; `LengthWire` typed lengths, `LengthText`/`LengthScan` em inside texts, `WrittenValue`/`WrittenTransform`/`WrittenImages` the text of a whole value, `ComputedFont` the size em counts from, `ComputedLengthsOfStates` pseudo elements, states, media blocks. `calc(100% - 10px)` as a background place is `right 10px`. `CalcHeightCells` knows its tables by the height, not by the missing px.
Exceptions: font-size (counts from the parent), texts that are shown or name something (`spoken`), custom properties (em counts from the user of the property). A state that changes the font size keeps its em and logs `em-under-changing-font-size`.
Proof: `RelativeLengthsTests` / `RelativeLengthsTest` on fixtures/relative-lengths/units.json (converter output, every swept property as px, em, rem, calc). Font sizes of button, code, small, big, h1, h3, pre, kbd, samp, sub, label: em borders and paddings equal Chrome's.

## U2 math: in 19fb58f40, translate-math 71fbcb56e
`TypedCalc.kt`, `CalcEvaluator.swift`/`CalcFunctions.swift`: math without %, page units or var() becomes px. `translate: calc(50% + 1em)` and the same in `transform` moved nothing on both phones: `TranslatePercent.share` keeps share and pixels.
Proof: census test, `TranslateMathTests`, `TranslateLonghandWireTest`, `aTransformWithAShare`.

## U3 small capitals 09b00bdec, in lines 6c43334eb, low lines 5ee11dcec
Wrong: the four values were read as one or dropped; inherited, wrapped, bold and linked text lost them. all-* are whole-text small letters, petite as small (css-fonts-4 6.6), size factor 0.7 as Chrome.
Changed: `DrawnSmallCaps` (both), `MemberSmallCaps.kt`, `MemberTextStyle`, `InheritedText.inheritedTypes`, `LineRows.hasLowLine`, the fold gate `styled-host-font-variant` (now only members with another font size).
Pins changed because they held the fault: `TypographyWave2Test` 0.8 to 0.7; `InlineRunFlowTests`/`InlineRunFoldTest` small-caps host; `PageFloatsTests`/`PageFloatsTest` drop cap gets FontVariantCaps.

## U4 content-box-limits 68f2d49b0, calc-insets b7e455c5e, table-part-limits 1cc32892a
min/max sizes were taken as the border box: `SizeApplier`, `SizingApplier.limitBand`, `PercentContentBoxBand`. Block-side insets with calc() and % counted from the width: `PercentInsetResolve.split`, `AbsposUsedBox`. min/max height on cells and rows has no effect in Chrome (CSS 2.1 10.7); once calc(700px) was readable the iPhone followed it: `TablePartLimits`.
Pins changed: the breadcrumb pin of `PercentContentBoxBandTest` is a band pin now, source pins of the clamps follow.

## Tests and drawings
Every unit's tests were seen to fail with its change undone (22 Kotlin, 39 Swift, plus those of the last three commits, except LineRows.hasLowLine: its test was written with the change, the fault was seen in the drawing of r5p-blog). Both full suites pass at the head.
Census of the 1435 documents: iPhone 2 pictures differ from the stored base (css-pseudo/first-letter-003, line-clamp/block-ellipsis-015.tentative); the unchanged base code draws the same 2 differences today, so this lane changes none. Android 0; the last commit touches only transforms, so after it only the 99 documents with one were redrawn on Android, 0 changed. The 5 documents that the new converter writes differently: unchanged on both.
54 ordinary pages, before and after: Android 0 changed; iPhone 1, magazine-feature, better (first paragraph breaks where Chrome does).

## Stays wrong (px has each of them too)
- Android: `tab-size` as a length is ignored; percentage min-width counts from a wrong basis (fresh-130); lines of small capitals alone stand about 2px high; small/big as inline-block keep the parent's text size.
- iPhone: a table cell with max-width wraps but its row keeps one line's height; a CSS table's own min-height does not reach its cell; grid text with named lines falls to one track.
- Both: a member with a font size of its own inside a small-caps line keeps full letters; code/kbd/samp as inline-block are not monospace; `left: calc(100% - 40px)` without room (iPhone does not wrap, Android clips).
- Both, not drawn: transform or shadow text with var(), min()/max() mixing % and px in translate, `scale(calc())`, em inside keyframes, a gradient's hsl or css-color-4 interpolation when it is written as text.

## Next wave
The extractor's SVG roots (6 rem samples); var() inside transform and shadow texts.

STATUS: COMPLETE
