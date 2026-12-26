TREE: $LAB/trees/L48-guards-paint

Lane L48, review findings of review-F3.json (10). All 10 are real and fixed, in six commits on wave58/L48-guards-paint (cut from wave58/join).

## Units

U1-item-transforms (findings 1 and 4, must-fix, both natives)
- Wrong: an inline element is not transformable, but the rule saw only the element. A `<span style="transform: rotate()">` in a flex or grid row lost its transform.
- Changed: InlineNotTransformable.blockifiedItem (both twins), called from ComposedTreeRules.walk, which knows the parent (flex, inline-flex, grid, inline-grid, also through a `display: contents` wrapper). An inline item with a transform, by itself or in a state or media bucket, gets Display BLOCK. Floats, absolute boxes and a declared display were handled already. A dropped transform is logged once per element.
- Limit: a parent that becomes flex only in a media or state bucket is not seen.

U2-corner-guards (findings 2, 3 must-fix, 10 minor)
- Wrong: one scooped or notched corner beside square ones: Android crashed (maxOf of nothing), iOS drew a square box. The spread of a shadow around a box of zero height or width was 0 / 0.
- Changed: CornerShapeOverlap.pairScale returns 1 for a corner without a radius; CornerShapeOutline.usedInset takes coverage 0 for a box without area. Both twins.

U3-shadow-once (finding 5, minor, Android)
- Wrong: the element was drawn twice per drop-shadow (16 times for the four-shadow outline trick) and the shadow of an inner shadow landed beside its place.
- Changed: DropShadowLayerNode records once into `ink`, `shade` draws `ink` tinted and blurred, then `ink` is drawn. Fallback to the node box is logged.
- No unit test: GraphicsLayer does not exist in the JVM suite. Proof is the emulator picture.

U4-shadow-order (finding 6, minor, Android): FilterApplier.outermostFirst reverses the list.

U5-rounded-rings (findings 8 and 9, minor, Android)
- OutlineRoundedRing: dashed takes BlinkDashRhythm.closed with the zoom; a solid ring on a shaped box follows CornerShapeOutline. RoundedDashedBorder: the middle line follows the shape.
- The dash rhythm has a unit test; the two shape routes need a real Path and are proven by the picture.
- As on iOS, a dashed or dotted OUTLINE on a shaped box still runs along the round corners.

U6-device-pixels (finding 7, minor, both natives)
- Wrong: border widths snapped to whole CSS px; the rule is one of device pixels.
- Changed: new BorderPixelSnap (both twins), one scale of the process, bound at the start of RenderComponent / ComponentRenderer.body, 1 in WPT capture; read by BorderSideExtractor.snapWidth, so paint, insets, sizing and clip agree.
- On an uneven density (2.625) a 1px border is now 2 device px, as the rule says; it was 2.625.
- Risk: two windows on screens of different density share the value of the last one drawn.

## Proof
- Each unit test ran green in the tree and red in a copy with only the fix lines taken out. Kotlin: 8 new tests, all 8 red there (the scoop with NoSuchElementException). Swift: 6 new tests, all 6 red there, 44 of 44 green in the tree.
- Hand-made documents with the reviewer's inputs, drawn before and after on both natives (Android on the lab emulator). Before: all Android defects visible, iOS chevron upright and scoop missing. After: Android and iOS agree on every box except those under "Left".
- The scoop document was not drawn on Android before the fix (it crashes the app); the unit test shows the exception.
- Scan of the 1435 documents: 2 with a transformed inline element (neither is a flex or grid item), 2 with drop-shadow (one each), 1 with a corner shape, 4 with an outline on a rounded box (none dashed, none shaped), 1 with a fractional border. These 10 redrawn: Android 0 pixels differ from join1/droid3. iOS 0 pixels differ from the same code without this lane; against join1/ios3 up to 28 pixels differ by one colour step, and the code without this lane differs by the same.
- node --test tools/visual/spec-cite-validate.test.mjs: 15 of 15.
- Compose classes under effects, core.renderer, borders and transforms: 981 tests, 0 failed.

## Cells and fixtures
- No cell changes. Fixtures: both harnesses capture at one device pixel per CSS px, so U6 moves none. No fixture has a dashed outline on a rounded box or two drop-shadows on one element. Not redrawn.

## Left for the next wave
- iOS draws no box-shadow at all around a box of zero height, with or without a corner shape (seen in the hand-made divider; same before this lane). Android draws it.
- iOS paints the shadow of a parent's drop-shadow() over the child's own red shadow; Android has the red one on top. Not traced.

STATUS: COMPLETE
