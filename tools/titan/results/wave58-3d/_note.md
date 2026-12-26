TREE: $LAB/trees/L32-3d

# Lane L32-3d (wave 58) — 3D space, perspective of the parent, backdrop of a rotated box

Two rounds. Round 1 (04:17 to 04:45) built U1. Round 2 (05:12 to 06:10) compiled and
drew the Android half of U1, ran the tests of U1, and built U2.
Branch wave58/L32-3d, two commits on campaign/wave58 (rebased onto its tip 71cfce049, which added tooling files only;
the pictures below were drawn on the tip before it, the Kotlin tests were run again after the rebase).

## U1-inline-not-transformable (commit fbdd95552) — audit A13.17

Wrong: css-transforms/css-transforms-3d-on-anonymous-block-001 has
`<span style="transform: rotateX(90deg)">Test</span>`. A non-replaced inline box
is not transformable (css-transforms-1 §2), so Chrome draws the word. Both
natives turned the span edge-on and its line vanished.

Changed:
- runtimes/compose/.../transforms/InlineNotTransformable.kt: `strip`, `isNonReplacedInline`
- runtimes/swiftui/.../StyleEngine/transforms/InlineNotTransformable.swift: the twin
- call sites: ComponentRenderer.kt at `StyleApplier.applyProperties(...)`, ComponentRenderer.swift `styledContent`

Proof:
- iOS picture (round 1, mac.sh, sheet read): the first "Test" line is back.
- Android picture (round 2, droid.sh, sheet read): the first "Test" line is back, two "Test" lines as the
  reference has. Pixels unlike the reference 1404 -> 1549, because both lines stand about 116 px too low
  (see "next wave"); that gap was there before. inline-child-with-composited-filter: 118 -> 118, unchanged.
- Kotlin `InlineNotTransformableTest`: 2 tests pass; with `strip` returning the list unchanged, 2 fail (seen).
- Swift `InlineNotTransformableTests`: 2 tests pass; with the same change, 2 tests with 4 failures (seen).
- Blast radius: 2 documents, in carriers.json.

Cells that should now pass: none promised. Wrong pictures more right: anonymous-block-001 on both natives.
Risk: a span blockified by its PARENT (flex or grid item) is not seen by the helper; no corpus carrier.

## U2-parent-perspective (commit 6ebc4865d) — audit A16.8, part of A13.15

Wrong: css-transforms-2 §8 says the `perspective` property of an element is the camera of its 3D
transformed children, about the `perspective-origin` point of its own border box. Both natives drew every
element alone. filter-effects/backdrop-filter-nested-3d-transform-perspective and
backdrop-filter-3d-transform-perspective drew the rotateY(45deg) card as an upright rectangle (70 px wide on
Android, 50 px on iOS) where Chrome draws a trapezoid.

Changed:
- runtimes/compose/.../transforms/ParentPerspective.kt (new): `link`, `declared`, `hasDepth`, `project`,
  `Link.applyChild`, `Link.markOwnBox`. The declaring element notes its placed border box; a child whose own
  transform has depth is drawn by translate(origin) · perspective(d) · translate(-origin) · its own 4x4.
- StyleApplier.kt: one parameter on `applyProperties` and `applyConfig`, step 2 asks `applyChild` first,
  `markOwnBox` after the layout step. ComponentRenderer.kt: reads and provides `ParentPerspective.Local`.
- runtimes/swiftui/.../StyleEngine/transforms/ParentPerspective.swift (new): `ParentPerspectiveMath`,
  `ParentPerspectiveScope` (every component, from ComponentRenderer.swift `body`), `ParentProjectionEffect`.
  TransformsApplier.swift `body`: marks the declaring box, draws a child with depth by the one effect.
- TransformsExtractor.swift `applyTransform`: the z translation of a matrix3d() is kept as a translate
  (`ParentPerspectiveMath.depthOfMatrix3d`); other z terms are logged and drawn flat, as before.
- An untransformed preserve-3d box hands the perspective on (§4.1.2). A transformed one does not.

Proof (pictures looked at: both sheets, reference | before | after):
- Android (droid.sh, 15 documents: all 13 with a `perspective` property and two controls). Pixels unlike the reference:
  backdrop-filter-nested-3d-transform-perspective 1392 -> 202 (trapezoid, the rest is edge aliasing),
  backdrop-filter-3d-transform-perspective 763 -> 185,
  3dtransform-and-position-sticky-001 and -002 4904 -> 4006 (the olive block is now the slanted shape; its
  upper half still covers the aqua block, which Chrome hides behind the aqua plane),
  css-view-transitions/element-stops-grouping-after-animation 14376 -> 1835 (blue and small green square
  instead of one green square; the same document drawn with the code before U2 stays at 14376).
  The other ten are byte-identical, among them the passing composited-under-rotateY-180deg-clip-perspective
  (perspective 1px), backface-visibility-hidden-001, css3-transform-perspective, 3d-transform-incoming.
- iOS (mac.sh ALL, 1435 documents): the same five move and nothing else clearly
  (3d-transform-incoming 7 px and backdrop-filter-transform 3 px, "0 clearly"; anonymous-block-001 is U1).
  backdrop-filter-nested-3d-transform-perspective 2532 -> 0, backdrop-filter-3d-transform-perspective
  2502 -> 0, sticky-001/-002 4902 -> 3905, element-stops-grouping-after-animation 14376 -> 1912.
- Kotlin `ParentPerspectiveTest` (3 tests, the documents of the nested card and of sticky-001, numbers
  worked by hand): pass; with `project` returning the own matrix and `link` giving nothing, all 3 fail (seen).
  `TransformMatrixComposerTest` and `InlineNotTransformableTest` still pass (17 tests in the run).
- Swift `ParentPerspectiveTests`: 3 tests pass; with the camera row zeroed, `handsOn` false and
  `declared` nil, 8 failures (seen). The fourth test (the matrix3d of element-stops-grouping-after-animation)
  passes; with `depthOfMatrix3d` returning nil it fails, 3 failures (seen). `TransformsTests` still passes.
- Blast radius: blast-u2.py in this folder, over all sections of wave57-final: 12 documents can change on
  Android, 10 on iOS (carriers.json); 5 do.
- Fixture baselines: none moves. No fixture nests a child with depth under a `perspective` property
  (fixtures/properties/transforms/perspective.json puts both on one element, which is not this rule).

Cells that should now pass: none promised; all five cells passed before with a wrong picture.
Wrong pictures right now: backdrop-filter-nested-3d-transform-perspective and
backdrop-filter-3d-transform-perspective, android and ios.
Wrong pictures more right, not right: sticky-001, sticky-002, element-stops-grouping-after-animation, both natives.

Risks:
- iOS measures the two boxes with GeometryReader closures that write into a class, read by the effect in
  the same pass (ImageRenderer draws once). If SwiftUI ever evaluates the effect first, the child is drawn
  without the perspective and `Perspective[parent-box-unknown]` is logged. Not seen in 1435 replays.
- Mac replay only for iOS; the simulator was not used (rule 8).
- ParentPerspective.swift is 261 lines (math, environment, scope and effect in one file).
- Swift tests were run before the rebase onto 71cfce049 (tooling files only), not after.
- A child that is drawn somewhere else in the view tree than under its parent (a hoisted absolute box) does
  not see the perspective.
- element-stops-grouping-after-animation: the green square stands about 10 px left and 12 px above the
  reference on both natives; the perspective origin is the centre of the body-root box, which is not the
  size of Chrome's body. Depth order is also missing there (green is drawn over blue).

## Dropped or left, with the reason

- A13.15 shared 3D space (css-transform-3d-transform-style; the upper half of sticky-001/002): not built.
  It needs the parent's 4x4 multiplied into the child's and planes cut where they cross. For
  transform-style the product alone would paint the whole block green; only the cut gives green left, blue
  right. Not possible in the hour with pictures on both natives.
- A16.7 backdrop of a rotated box (backdrop-filter-transform): not built. Chrome inverts what is behind the
  rotated rounded box (white to black, green to pink) without turning it. iOS turns the crop with the box,
  Android paints black only. Needs the inverse element transform inside BackdropApplier.swift `backplate`
  and BackdropModifier.kt `backdropFilterTwoPass`.
- 58.40 "iOS skips perspective() before matrix()": no change needed for the corpus. For a 2D matrix() the
  flat picture is right (all points have z = 0). A census of all wave57-final documents finds no
  perspective() followed by matrix() or matrix3d() in one list. With U2 the z translation of a matrix3d()
  is kept on iOS, so `perspective(d) matrix3d(.. tz ..)` now scales; a matrix3d() with other z terms is
  still drawn flat and now logged (`Transform[matrix3d-z-terms]`).

## What the next wave needs

- Depth: cut and order planes inside one 3D rendering context (sticky-001/002, transform-style,
  element-stops-grouping-after-animation). ParentPerspective is the channel to extend with the parent's matrix.
- anonymous-block-001: the empty second `<p>` gets `width: 100px; height: 100px` from the "empty node"
  placeholder of tools/titan/extract-fixture.mjs (buildNode); in Chrome an empty `<p>` has no height. It is
  the only sized empty `<p>` of the corpus; the placeholder rule itself reaches many more documents.
- A16.7 as above.

## Corrections (06:06 to 06:37, after the independent check)

All three corrections are inside the U2 commit, now 0427fb5de (fixup + autosquash; U1 fbdd95552 untouched).
The U2 section above is superseded where it says: "about the perspective-origin point" (true only since
this correction), "A transformed one does not [hand on]" (true on iOS only since this correction), commit 6ebc4865d.

1. MUST-FIX, iOS leak past the direct children — defect right, fixed.
   Cause as reported: ParentPerspectiveScope left `cssPerspectiveFromParent` as an ancestor's scope wrote it
   when `above == nil && !declares`. Now the scope also reads that value (`stale`) and leaves early only when
   it is nil too, so a grandchild's scope writes nil (ParentPerspective.swift: ParentPerspectiveScope).
   Pictures (mac.sh, probe documents of the checker; corrections/ios-sheet.png, rows 1 and 2): the card under
   a plain 140x140 box and under a rotate(10deg) box is an upright 70 px rectangle, as Chrome and Android draw it
   (before: trapezoid, the checker's cmp.png rows 1 and 5).
   Tests: Swift `testAFlatBoxBetweenEndsThePerspective` renders scene > middle > card through the real scope
   (ImageRenderer) for four middles (plain, rotated, rotated + preserve-3d, untransformed preserve-3d) plus a
   direct-child control. Kotlin `a flat box between ends the perspective`.

2. MUST-FIX, perspective-origin not read from the converter's output — defect right, fixed on both natives.
   New twins PerspectiveOriginReader.kt (92 lines) / PerspectiveOriginReader.swift (108 lines): read
   {"type":"left|right|top|bottom|center"}, {"type":"percentage","value":N} (also the key "percentage"),
   {"type":"length","px":N}; bind a reordered keyword pair to its axes (`top left`), a lone vertical keyword
   is `center <keyword>`, a keyword in the other order beside a number is dropped to the initial value (the
   transform-origin rule); an unknown component is logged `PerspectiveOrigin[unread-value]` and drawn about
   the centre on that axis. Android: ParentPerspective.declared uses the reader. iOS:
   TransformsExtractor.applyPerspectiveOrigin uses it, PerspectiveValue and ParentPerspective carry
   originXPx/originYPx, ParentProjectionEffect places the camera with ParentPerspectiveMath.originPoint
   (a length wins per axis).
   Pictures (rows 4 to 6 of both sheets: `left top`, `0px 20px`, `0% 0%`, each converter output verbatim):
   iOS and Android now draw the same shapes as the Chrome column of the checker's cmp2.png rows 1 to 3;
   pixels unlike the (unrelated) reference are equal on both natives, 40000 / 42367, and 10243 iOS vs 10239
   Android for the length form. Before: iOS the centred trapezoid in all three, Android wrong for the keywords.
   Tests: `testPerspectiveOriginIsReadFromTheConvertersOutput` (Swift), `perspective-origin is read from the
   converter's output` and `an unread perspective-origin component is logged and drawn about the centre` (Kotlin).
   The payloads for `left top`, `0px 20px`, `0% 0%`, `top left` are real converter output (the checker's
   conversion); `25% 75%`, `top right` and the lone `bottom` (x:bottom, y:center) are written in the same
   shapes by hand — the converter was NOT run for these three, the one-value form in particular is assumed.

3. MINOR, Android: a projected child with a margin turns about its margin box — defect right, NOT fixed.
   Still there after the correction (row 3 of the sheets: iOS 48420, Android 48122 pixels, the card stands
   about 6 px further left on Android). The pivot comes from the node size as in TransformMatrixPathApplier;
   fixing one route alone would make the Android routes disagree. Named as a limit in the header of
   ParentPerspective.kt; for the unit that fixes the pivot of all transform routes. No corpus carrier.

Test runs after the corrections:
- Kotlin: ParentPerspectiveTest 6 tests, InlineNotTransformableTest, TransformMatrixComposerTest: all pass.
  With `preserves3d(properties)` removed from link() and the keyword types unread in the reader: 3 of 6 fail (seen).
- Swift (Catalyst): ParentPerspectiveTests 6 tests + TransformsTests: 0 failures. With `stale == nil` removed,
  the keyword types unread and the px ignored in originPoint: 6 tests, 7 failures in the two new tests (seen).
- Picture lab: mac.sh and droid.sh on six probe documents (corrections/probe-ir, staged under corpus stems; the
  "reference" and "before" columns of those sheets are the corpus pictures of those stems, not comparable).

Not re-run: the ALL replay on iOS and the 15-document Android set of the first proof. The corrections reach
only (a) elements two or more levels below a `perspective` property on iOS and (b) documents with a
PerspectiveOrigin property — 0 documents in wave57-final. For (a) the five moved corpus pictures all have
the projected child directly under the declaring box or under an untransformed preserve-3d box, which the
new Swift test pins; but it was not drawn again. carriers.json is unchanged: its lists (every document with a
`perspective` property) already contain everything the corrections can touch.

Risks added: ParentPerspective.swift is now 280 lines. `TransformsExtractor.parseOriginAxis` and
`parsePerspectiveAxis` (Swift) lost their only caller; parsePerspectiveAxis was removed, parseOriginAxis is
left in place unused.

STATUS: COMPLETE
