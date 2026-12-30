# wave61 / lane wire: sizes in em, rem and calc() on the wire and on web

Branch `wave61/wire`, four commits on campaign/wave61. Result of the em drawing (web, samples whose twin is the same picture in Chrome):

| written as | before | after |
|---|---|---|
| em | 150 of 153 | 153 of 153 |
| rem | 151 of 160 | 154 of 160 |
| calc() | 59 of 159 | 159 of 159 |

The phones were not measured on the em pages here; that is the phones lane's work.

## U1 e5f494b83: math functions on the wire (golden: 14abf3ffa)
Wrong: of 140 swept properties, 71 wrote calc() as an unmapped Generic (max-width: calc(100% - 40px)), 13 lost it (border widths, border, block-step, mask-image, text-shadow).
Changed: `MathFunctionType` (type check, css-values-4 10.2), `LengthParser.parse(value, percentInMath)`, `IRLength.expression`, `BorderWidthOriginal.Expression`, `CssSplit.kt` (splitting outside parentheses, lower-casing around a function), about 105 longhand parsers, 18 shorthand files, `RadialRadius` (a radius in em or calc() moves into the stops).
Shapes: `{"expr": text}` where px has `{"px":N}`. letter-/word-spacing keep an outer `px: 0.0` stand-in. Properties with an expression shape of their own keep it (list in schema/spec/02-values.md). A type error (`calc(2)`, `%` in a border width, `calc(1em+2px)`) keeps the old form.
Side effect: `text-shadow: 1px 1px 2px rgba(0,0,0,.5)` in px is no longer split at the commas of the colour. No scored document has it.
Proof: `MathFunctionSweepTest` offers 29 value templates to every registered property and shorthand (over 200 take a px length) with calc(), min(), clamp(); `MathFunctionTypeTest`. Without the parser change 849 values are lost and 7 tests fail.
Pinned test changed: `ColumnRowsWireTest` "a slash inside a function ...": the old pin said calc() is no width that `columns` reads, which was the defect.

## U2 66fea1f00: web
Wrong: background-size, background-position, gaps, filter, clip-path circle, mask-size, mask-border-*, offset-*, transform-origin, letter-/word-spacing, border-end-end-radius and gradient stops read only px; a border width in lh, vw, ch was drawn as 0.
Changed: `engine/core/types/RawMath.ts` (new), `LengthValue.extractLength`, `ValueExtractors.extractLength` and the extractors named above.
Proof: `tests/core/MathLengths.test.ts`, 27 of 32 fail without the change; the calc() twins of 110 samples looked at beside Chrome.

## U3 1dcee6b55: other units
mask-image linear and conic gradients lost every stop length, in px too; `translate: calc(100% - 1em)` was Generic. Sweep of 1067 property/value pairs in em, rem, ex, ch, lh, vw, ic, cap, cqw, calc, min, max, clamp: nothing else that px keeps is lost on the way to the web style. Both tests seen to fail without the fix.

## Census of the 1435 scored documents
All 30 sections converted with the old and the new converter; the old output equals wave60-final byte for byte. 5 documents (11 components) differ: overlay-transition-dialog, backdrop-animate-002, dialog-in-top-layer-during-transition-new (max-width/max-height: calc(100% - 38px)), calc-height-table-1 (min-/max-height: calc()), calc-invalid-range-clamping (border radii calc(-10px)); all were Generic and are typed now.
Web styles of every component, old against new runtime: only the key order of these documents differs.
Drawn: web, iPhone (Mac replay) and Android with this branch: all 15 pictures unchanged against wave60-final.

## Stays wrong
- SVG cx, cy, rx, ry in rem inside an inline <svg> (6 samples): the test extractor bakes the svg into an image of its own whose root has the text size of the place, so rem counts from 13px. Extractor (tools/titan), not converter or web runtime.
- mask-border-width/-outset with several values are plain strings on the wire (`"1em"`): web draws them, a phone walk over typed lengths does not see them. text-overflow: fade(1em) likewise; no browser draws it.
- mask-size with one value: px and em write it on both axes, CSS says the second is auto. calc() is right (verbatim). Older fault, shape shared with the phones.
- mask-position-x/-y: Chrome does not know the unprefixed property and leaves the mask in place, web moves it. Same for px.
- `background-position: var(--p)` alone is not drawn on web (it may hold both axes); logged.
- A radius of two different values in radial-gradient has no form on the wire (as before).

## For the phones
Border widths in ex, ch, lh, vw stay `{"px":0.0,"original":{"original":{v,u}}}`: the px is a stand-in, the original is the value. Mask radii in calc() give nested calc in `positionLength`.

STATUS: COMPLETE
