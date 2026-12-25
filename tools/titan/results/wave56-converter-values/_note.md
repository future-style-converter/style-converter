TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L8-converter-values

# Lane L8 — converter values (wave 56)

Branch `wave56/L8-converter-values`, base `campaign/wave56`. Seven units, seven commits, none dropped.
Order matters only here: U7 needs U5 for background-334 on the natives (U5 puts the image on the wire,
U7 puts it in the right box). U6 and U7 touch the same two Compose files (ColorConfig.kt, ColorExtractor.kt)
in separate hunks. The other units share no file. Only the full stack was built and tested: the commits were
not compiled one by one, so rebuild after reverting any single unit.

No simulator, emulator or device was used. Every native pass below is a forecast from unit tests on the
real per-test IR plus arithmetic against the reference picture, not a capture.

## Shared evidence

- Converter census: all 30 `fixtures/wpt/_section-*.json` and all committed fixtures (476 files) converted
  with the base classes and with the final classes, then diffed. The base output equals wave56-open's own
  output for CSS2, so it is a true baseline. Only these tests change on the wire: css-e-notation-test-2 (U1),
  hyphenate-limit-chars-001 (U2), inherit-computed-002 and text-decoration-inset-025 (U3), background-334 and
  background-attachment-350 (U5). Two committed fixtures change: background-position.json `pos_bottom_right`
  (U5, was unmapped) and border-widths.json `width_em_0_5` (U3, 0px to 8px). Neither has a baseline picture.
- Suites with all units in: `:converter:test` green; Compose `:runtime:testDebugUnitTest` 3564 tests green
  (4 skipped); web `npx vitest run` 1391 green; SwiftUI (Mac Catalyst) 2255 tests, 3 failures, all in
  `IRDecodeSeamTests`. Those three open files of run `wave48-final`, which is no longer on disk in this tree or
  in the shared one. They are not caused by this lane, but I did not run them on the base commit.
- After the last suite run, only comments changed (one test comment on each native, one Swift header).
- Removal check: every fix was taken out at once in one build and the new tests failed for each unit
  (converter 12 failures, Compose 7, SwiftUI 37 assertions beyond the 3 above; web U4 checked on its own,
  1 failure). Then restored with git.
- Web probe `l8-probe1` (all units, 14 tests) and `l8-probe2` (background-334 and -350 after the
  size fix). Controls that passed before still pass: inherit-computed-001 .9953, background-clip-005 .999,
  currentcolor-002 1, color-mix-currentcolor-001 1, gradient-content-box 1, gradient-border-box 1.

## U1-e-notation — built (9e1cd3a4)

- Wrong: `width: 3e2px` did not match the length regex, so the declaration stayed unmapped.
- Changed: `LengthParser.kt`, optional exponent in the number. Non-finite results stay unparsed.
- Proof: `LengthParserExponentTest` (nine verbatim widths). Web .9035 -> 1.0 PASS.
- Predicted: css-e-notation-test-2 web (seen), ios and android (HIGH: plain 300px widths on the wire).

## U2-limit-chars — built (9ef63b88)

- Wrong: `auto 4 2` was kept as raw text; the web runtime writes nothing for raw.
- Changed: `HyphenateLimitCharsPropertyParser.kt`, `HyphenateLimitCharsProperty.kt` (`wordMin` may be absent).
- Proof: `HyphenateLimitCharsPropertyParserTest`. Web .9068 -> 1.0 PASS.
- Predicted: web only. The natives list this property as parse-only, so their pictures should not move; they
  are in carriers.json because their wire does.
- Known gap: a written third `auto` after an integer second (`6 2 auto`) reads as `6 2`.

## U3-border-width — built (0c4466fc)

- Wrong: a border width in `em` was written as 0px, and `inherit` as 3px.
- Changed: new `BorderWidthContext.kt`, passed down the tree in `CssParsing.convertToIR`. It resolves `em` for
  the eight width longhands, and `inherit` for the four physical sides when the parent's side has a visible
  style. Where the font size is not known the parser's value is left alone.
- Proof: `BorderWidthContextTest`. Web .6068 -> 1.0 PASS.
- Predicted: inherit-computed-002 web (seen). ios and android should improve, no pass forecast: a nested `<p>`
  with its own font size still gets the wrong default margin on the natives.
- Extra carrier the plan did not list: css-text-decor/text-decoration-inset-025. It fails everywhere before and
  after (web .4413 -> .4421); its natives get real 10px and 20px borders and were not measured.
- Left out: `rem` border widths are still 0 (border-widths.json and pairs-02.json have `0.25rem`).

## U4-clip-inherit — built (a98d8c6b)

- Wrong: `background-clip: inherit` painted the whole border box on all three runtimes.
- Changed: web `BackgroundClipExtractor.ts` passes the word on; both natives' `BackgroundColorInheritance` pass
  now covers `BackgroundClip` too.
- Proof: `BackgroundLonghands.test.ts`, `BackgroundClipInheritanceTest(s)` (verbatim IR: 30px inset each side).
  Web .9076 -> .999 PASS, picture opened: green square, no red.
- Predicted: background-clip-006 web (seen), ios and android HIGH. It is the only corpus test with this value.

## U5-background-hex — built (5cb3e006)

- Wrong, four faults in one declaration, `#CCC url(...) top left / 100% auto no-repeat`: the shorthand took it
  for a single colour; `top left` put `top` on the x axis, in two places (`BackgroundPositionExpander`, and
  `BackgroundPositionPropertyParser`, which the `background` shorthand uses); and `100% auto` was written in a
  shape no runtime reads. The last two were not in the brief: the census and the first probe (.9521, image
  drawn at its natural 60px) showed them.
- Changed: `BackgroundExpander`, `BackgroundPositionExpander.isVerticalFirst`,
  `BackgroundPositionPropertyParser`, `BackgroundSizePropertyParser` (`X% auto` = `X%`).
- Proof: `BackgroundShorthandColorFirstTest`. Web background-334 .9794 -> .9992 PASS;
  background-attachment-350 .955 -> .9987 PASS. Pictures of both opened, no red.
- Predicted: 334 web (seen), 334 ios and android HIGH/MED with U7; 350 web (seen).
  350 ios and android stay failing: the red image is placed by `background-attachment: local`, which the
  natives do not implement.
- Left out: three-value positions, and `auto X%` or a mix of px and %, still are not read.

## U6-lch-stops — built (812cb4e1)

- Wrong: the native ramps started from each stop's clipped sRGB copy. `lch(50 150 0)` is far outside sRGB, so
  the clip had already changed its hue and strength, and the whole band looked washed out.
- Changed: new `TypedStopColor` on both natives carries the authored numbers into the ramp;
  `GradientColorMath.toSrgb(clipped:)`, `GradientRamp`, `GradientStopResolver.fixup`. Only ramps with an
  interpolation clause and a lab/lch/oklab/oklch stop change. hsl and hwb ramps keep the old path. Such ramps
  are baked every 3 degrees of hue instead of 10.
- Proof: `TypedStopColorTest(s)`: the eight verbatim bands against five reference pixels each. The largest
  accepted difference is 7 of 255 per channel (6 seen, where a channel leaves the clip); without the fix it is
  up to 134.
- Predicted: gradient-decreasing-hue-lch and gradient-increasing-hue-lch, ios and android, HIGH.
- Other native carriers: gradient-none-interpolation (fails on all three; the natives now start from the same
  numbers web does, .8125 against web's .8199, no pass forecast), gradient-powerless-hue-lch and -oklch
  (stops are inside sRGB, so at most rounding).

## U7-origin — built (4dc335a9)

- Wrong: both natives sized and placed every background image against the whole border box.
- Changed: new `BackgroundOriginBox` on both natives. An authored `background-origin` is honoured on any layer;
  `url()` layers use the padding box when none is authored; tiles still repeat over the whole painted box.
  A `fixed` layer ignores the origin, that layer only. The clip and origin boxes share one inset calculation. With no origin inset the
  tile plan is the old one.
- Proof: `BackgroundOriginBoxTest(s)`. gradient-content-box: 200px tiles at -160, 40, 240 on both axes. A
  simulation with exactly those tiles matches all 78400 reference pixels to within 1 of 255. background-334:
  150px image at (5, 5), the green area of the reference.
- Predicted: gradient-content-box ios and android (from .7276 / .7291), HIGH on geometry; 334 as in U5.
- Risk: the painting itself (Canvas, drawBehind) has not been captured on a device. The at-risk passing tests
  the brief names have either an authored `border-box` (zero inset) or a gradient with no authored origin, and
  both keep the old path. No passing corpus cell has a url() layer on a bordered box.
- Carriers that are captured but not scored: attachment-local-clipping-image-1 to -6 and
  attachment-local-positioning-2 to -5, on both natives (see Corrections).
- Left out on purpose: a gradient on a bordered box with no authored origin should use the padding box too.
  Also, layers with a non-normal `background-blend-mode` differ between the natives: iOS honours the origin
  on them, Compose still fills the whole box. No corpus test combines a blend mode with an origin inset.
  Compose image layers still ignore `background-clip`.

## Dropped units

None.

## For the next wave

- `rem` border widths; gradients in the default padding box; `background-attachment: local` on the natives;
  the native default margin of a nested `<p>` with its own font size; `IRDecodeSeamTests` needs a run that exists.

## Corrections

After the independent check. All three points were right. Only the U7 commit changed (now 4dc335a9).

1. Missing carriers (must-fix). Reproduced with a scan of every per-test document of wave56-open in all
   sections, listing each element with a data-url layer or an authored origin on a box with a border or
   padding. It finds the ten reported tests, gradient-content-box, and gradient-border-box (authored
   `border-box`, zero inset, so unchanged). background-334 is not in the scan because its image only reaches
   the wire with U5. The ten are now in carriers.json for ios and android. They are captured but not scored,
   so no pass/fail cell moves; the pictures and the native parity pairs do. I opened the reference and both
   native captures for five of them and measured the image extent in all ten. Forecast, not captured:
   - clipping-image-1 to -6 and positioning-5 (7 tests): toward the reference. The natives start the tiles at
     the border edge, the page at the padding or content edge (positioning-5: natives at 16,16, page's image
     at x=46, which is where the new content box puts it).
   - positioning-2, -3 and -4 (3 tests): 3px AWAY from the reference. The page is scrolled, so it cuts the
     32px image to 22px (positioning-2: 197 to 218). The natives do not scroll; they show 29px today
     (190 to 218) because 3px sit under the border, and will show all 32px (187 to 218). The new place is
     right for an unscrolled box; the rest needs `background-attachment: local` on the natives.
   A judge looking at the native pictures should expect both directions. None of the ten is a scored cell.
2. `fixed` differed between the natives (minor, fixed). Both now decide per layer: only the layer whose own
   `background-attachment` entry is `fixed` ignores the origin, and a short list repeats. New or extended test
   on each side with the wire of background-attachment-margin-root-001 (`scroll`, `fixed`) and its reverse.
   Seen failing with each side's old rule put back (Compose 1 failure, SwiftUI 2 assertions). No corpus
   picture changes.
3. Blended layers (minor, wording only). The U7 section now says iOS honours the origin there and Compose does
   not. Compose is left for the unit that takes the blend path: its blend branch has no size, position or
   repeat handling at all, so origin alone would not make it right.

Tests re-run after the fix: Compose `runtime.color.*` and `runtime.background.*`, 226 green; SwiftUI, every
test class in a file that mentions backgrounds, 1178 run, 2 skipped, 0 failures. The full suites and the web probe were not re-run:
the fix touches only the two native origin files, their tests, one line in ColorExtractor.kt and one comment.

For the next wave: Compose blend path (origin, size, position, repeat).

STATUS: COMPLETE
