TREE: $LAB/trees/L21-corner-shape

Lane L21, backlog 58.35 (last bullet): the CSS property corner-shape.

The backlog said the property exists nowhere. That was half true: a whole-box keyword (`CornerShape`,
round/angle/notch/bevel/scoop/squircle) was parsed and web wrote it; the natives only claimed it. Missing were
the eight longhands, the 2-to-4 value form, the side shorthands, `superellipse()`, `square`, every native
picture, and the post-load reader, which is why the test stayed round.

## U1 wire (8c8ff52c): converter, post-load reader, golden, fixture, web
- Changed: `CornerShapeValue.kt` (keyword, or the bare superellipse parameter), 8 `Corner*ShapeProperty.kt`,
  `CornerShapeLonghandParser`, `CornerShapeExpander` + `CornerSideShapeExpander`, rows in PropertyParserRegistry,
  ShorthandRegistry, CssPropertyValidator, LogicalAliasResolution (flow-relative and physical corner are one property).
  `post-load-extract.mjs`: POST_LOAD_COMPUTED_PROPERTIES, WRITE_RULES, SHORTHAND_CONFLICTS.
  Chrome 155 computes `round` as `superellipse(1)`: that is what WRITE_RULES deletes, so no other document moves.
  Web: `borders/radius/CornerShapes{Config,Extractor,Applier}.ts`.
- Removed: the IR type `CornerShape` and its web triplet. No document of wave57-final carries it (searched), and
  the coverage audit refuses a claim without an IR model.
- Golden `schema/conformance/fixtures/v2/corner-shapes.json`, written by the converter. Its `Scoop` box has the
  declarations of the WPT test's 300 px box. New fixture `fixtures/properties/borders/corner-shapes.json`.
- `gen-fidelity.mjs` buildCategoryMap keeps `corner-shape` drawable, so the generated corpus is byte-identical.
- Old pins changed: LogicalAliasResolutionTest (54 → 58 names), post-load-extract.test.mjs (the three lists),
  coverage-audit.test.mjs (560 → 567 properties, in U3), BorderMisc.test.ts and BordersTests.swift (old CornerShape checks out).

## U2 Compose (333059d0)
- `borders/radius/CornerShapes.kt` (shapes on BorderRadiusConfig), `CornerShapeGeometry.kt` (one corner:
  css-borders-4 "border-aligned corner clip-out path"), `CornerShapeOverlap.kt` (opposite and neighbouring concave
  cuts), `CornerShapeOutline.kt` (Shape, path, border band).
- Call sites: BorderRadiusApplier.shapeFor (fill + clip), BehindContentBorderNode.buildBand (uniform solid border),
  OutsetShadowPainter.paint (shadow and hole), BackdropModifier/BackdropPainter.paint (patch).

## U3 SwiftUI (bdf8b7ea) and the census numbers (README, STATUS, COVERAGE.md)
- The same four files as twins, plus `CornerShapeBand`. Call sites: BorderRadiusShape.path (every fill, clip, shadow,
  backdrop), BorderSideApplier (uniform solid border), OutlineApplier (solid outline).

## Proof
- Converter: whole suite green (637 tests). With the old CssPropertyValidator CornerShapeWireTest fails 4 of 7,
  among them `the computed longhands of backdrop-filter-corner-shape-change arrive`.
- Post-load reader: 90 pass, 0 fail, 13 skipped; with the old post-load-extract.mjs 4 fail. Other extractor tests: 645 pass.
- Web: whole suite 1448 pass, tsc clean; without the dispatch line `the golden keeps each corner its own shape` fails.
- Conformance green. coverage-audit and gen-fidelity tests green (of tools/visual the other tests also pass).
- SwiftUI (Catalyst): CornerShapesTests 7, BordersTests, ConformanceTests: 59 tests, 0 failures.
- Compose: 422 tests of the border, shadow, backdrop and registry classes ran, 421 passed. CornerShapesTest
  `an unknown shape leaves its corner round` hit the JVM stub of Log.w; the log call is wrapped since, that one test was not rerun.
- Geometry: the four Swift geometry files, compiled alone, against Chrome 155 on 25 boxes (shapes -7 to 5, square, notch,
  borders to 30 px, spread to 20 px): at most 32 px per box differ by more than 64, none by more than 128, but for the box under Risks.
- Pictures looked at (folder `pictures/`):
  - web probe: the test passes (web-ref 1); star and scooped line ends as in the reference.
  - iOS (mac.sh): the circle is the reference's star; pixels unlike the reference 123284 → 74299.
  - Android (droid.sh, emulator): the same; 127278 → 73535.
  - Lower half of both sheets: NOT a WPT result. A gallery of nine boxes drawn under a borrowed stem, to be read against
    `gallery-chrome155.png`: borders, spread, blur, outline, four different corners. Seven boxes have no pixel off by
    more than 128 on either platform; the outline and the dashed box are under Risks.

## Cells that should pass now
- filter-effects/backdrop-filter-corner-shape-change.html web. No native cell: see below.
- No picture that passed while wrong is right now.

## Blast radius
Over all 1435 documents of wave57-final only this test's page names a corner shape, and only its two scooped boxes gain
wire keys (compared document by document for this test and backdrop-filter-border-radius-change).
Harness fixtures whose native pictures move: borders/corner-shape.json, fidelity/borders.combos.json (C14),
fidelity/pairwise/pairs-02.json. New without baseline: borders/corner-shapes.json. No baseline touched.

## Unrun tests
- Compose `CornerShapesTest` (borders/): ran once, see above. Must fail when the line `shapes = CornerShapesExtractor.extract(properties)`
  leaves BorderRadiusExtractor.kt.
- SwiftUI `CornerShapesTests`: ran green, not seen failing. Must fail when `cfg.shapes = ...` leaves BorderRadiusExtractor.swift.

## Risks and limits
- Two opposite concave corners at 50% (say scoop and notch) WITH a border: the inner cuts overlap and the polygon fills
  a patch in the middle that Chrome leaves to the border (400 px on a 200x100 box).
- Compose draws every outline square, round boxes included; dashed borders there stay on the straight edges and are cut by
  the clip (seen in the gallery). Both older than this lane. iOS follows the shape with both.
- Not shaped: inset shadows on Compose (no radius reaches them), clip-path reference boxes on both natives, per-side unequal
  borders (clipped by the outer shape only), the `corner` shorthand (radius and shape in one).
- Merge: L26 edits BorderRadiusShape.path and BorderSideApplier (rounded ring) and L7 the inset shadow. The corner-shape
  branch must stay the first statement of BorderRadiusShape.path, on the un-inset rect; if L26 lands, keep both branches
  in BorderSideApplier, isShaped first (its outline attaches with .overlay: use L26's `attach` there).

## What the test still needs on iOS and Android
1. Negative block margins between page-level boxes (-100 px above and below the h1): the page is 1216 px tall, not 1016.
2. An inline span with a background over two lines painted per line, start corners on the first line and end corners on
   the last; both natives paint one block box.

STATUS: COMPLETE
