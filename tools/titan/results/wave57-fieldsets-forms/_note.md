TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L12-fieldsets-forms
# Wave 57 — L12-fieldsets-forms

Branch `wave57/L12-fieldsets-forms`, one commit per unit on 2d5110d9. All three units built, none dropped.
No device or simulator was used; every native claim below comes from unit tests, from pictures drawn with
SwiftUI's ImageRenderer on Mac Catalyst (iOS), or from reading the layout rules (Android).

## U1-fieldset-web-colour (0da04bba)
- Wrong: a fieldset whose author wrote `border: 20px solid` got pale grey bands on web. The React element keeps
  Chrome's own `border-color` for fieldsets, which the shorthand would have reset to the text colour.
- Changed: `runtimes/web/src/engine/borders/FieldsetBorderColor.ts` (new), call in `NodeRenderer.ts`.
- Proof: `FieldsetBorderColor.test.tsx` 5/5; 1 of 5 fails with the call removed. Whole web workspaces 1429 + 355 pass,
  typecheck clean. Web probe `l12-u1`: contain-inline-size-fieldset 0.9609 -> 1; the other fieldset pages unchanged.
- Predicted: contain-inline-size-fieldset web keeps passing with the right picture (certain, probed).
- Known limit: a fieldset styled with the two longhands `border-width` + `border-style` and no shorthand keeps Chrome's grey
  in the browser, and gets the text colour here. The converter writes the same 8 properties for both forms (checked), so the
  wire cannot tell them apart. No scored test has that pair (all fieldsets of the corpus read). The way out is a converter
  that writes `currentcolor` for a colour a border shorthand leaves out; that changes many documents, so not in this wave.

## U3-stretched-controls (bba2f5ee)
- Wrong: a form control with `position:absolute` and all insets must fill its box. Only buttons did; text, password, date,
  colour, file, range, select, textarea, progress and meter were drawn at natural size. The `.cb` boxes
  (inline-block, margin 5px, vertical-align top) were stacked instead of set in rows. Submit and reset inputs without a value
  had no label. `<label>` without an end tag swallowed the rest of the page in the extractor.
- Changed: `widgets/UAControlStretch.{kt,swift}` (new), `UAButtonStretch.usedBox` gate, `UAWidgetsResolve` (labels,
  `Spec.field`), `UAWidgetsGeometry`, `InlineBlockAtom` (`RootBox.alignTop`, `rootRowPlan(alignTop)`), both harness
  `ComposedRootInlineFlow` files (one argument each), `tools/titan/unclosed-tags.mjs` (`UNCLOSED_OWNER_TAGS`).
- Proof: `UAControlStretchTest.kt` 6/6, `UAControlStretchTests.swift`, `unclosed-tags.test.mjs` 7/7. Seen failing:
  `handles` reduced to buttons -> "every control fills its box" fails (both natives); default label removed -> label test
  fails (both natives; on iOS all changes were removed in one build); `field` removed -> the password row
  fails (Android); without the `label` entry 2 of 7 extractor tests fail.
- Old pins that encoded the defect, updated: `InlineBlockAtomTest.kt` / `InlineBlockAtomTests.swift` (B8: a margined
  vertical-align-top box was refused, now admitted with `alignTop`), `UAButtonStretchTest.kt` / `UAButtonStretchTests.swift`
  ("other controls keep their natural size" now uses a checkbox).
- Predicted: position-absolute-semi-replaced-stretch-input and -stretch-other, iOS and Android (0.47 now): high for
  -input, medium for -other. -other web 0.9965 -> 1 (probed).
- Not compiled here: the one-line iOS harness edit (`swiftc -parse` only).
- Follow-ups, none reaches a corpus document: the default label is for `<input>` only (an empty `<button type=submit>` is drawn
  empty); a row of inline blocks now ends where the alignment changes, instead of one odd box undoing the whole row. Pinned in
  both UAControlStretch test classes, seen failing.
- Left: in -stretch-other iOS draws the words "output" and "label" about 4 px too high in their boxes.

## U2-legend-frame (f9d69890)
- Wrong: both natives drew a fieldset as a plain block, without Chrome's own border, padding and margins, and with the legend
  below the border instead of on it.
- Changed: `borders/FieldsetValues`, `FieldsetBox`, `FieldsetFrame` (new, .kt and .swift twins), one call at the top of
  each `ComponentRenderer`. WPT capture only. `FieldsetBox.resolve` adds the missing browser defaults; with a legend it
  rewrites the fieldset into box > frame > [legend, content], and the frame measures the legend, centres the border on it and
  leaves the gap. `display: contents` fieldsets and legends are skipped. Declined and logged: flex/grid, out-of-flow or rtl
  fieldsets with a legend, radius, shadow, background image, min/max sizes, content-sized widths holding text.
- Proof: `FieldsetBoxTest.kt` 8/8, `FieldsetBoxTests.swift` 11/11 (three of them read pixels), on the pages' own IR.
  With the rewrite switched off 6 of 8 (Android) and 9 of 11 (iOS) fail.
  Whole suites with all three units: Compose 3812 and harness app 171, 0 failures; SwiftUI 2477, 3 skipped, 0 failures.
  Catalyst pictures of all nine legend/fieldset pages were compared by eye with the references: frames, gaps, squares and
  lines agree (text there uses another font and line height, so no score was computed).
- Follow-up: a component is drawn as a frame only if it has exactly two children, else it is logged and drawn as an ordinary box
  (a document carrying the role with fewer would have crashed the capture). One new test per platform, seen failing.
- Predicted: contain-inline-size-fieldset, contain-inline-size-legend, display-contents-fieldset-nested-legend on iOS (high)
  and Android (medium); display-contents-dynamic-fieldset-legend-001 iOS (medium), Android (low, below).
- Pictures corrected although passing: anchor-fieldset-001 iOS and Android (legend now on the border). The purple square of
  that page is still missing on both.
- display-contents-fieldset-002 gets its cut borders but keeps failing (pseudo-element text, separate defect).

## Risks
- Android frame layout has NOT been drawn anywhere: the module has no picture test on the JVM. First thing to look at on device.
- Android rounds every measured height to whole px, so the 14 stacked fieldsets of dynamic-fieldset-legend-001 already end
  3 px too low today; the frame does not fix that.
- anchor-fieldset-001 passes with a thin margin (0.963); it moves towards the reference, but look at it.
- The padding default is in em of the fieldset's OWN font size, else 16 px; an inherited size is not seen.
- iOS gives an auto-width block the parent's full width even when it has side margins. The frame works around it; a fieldset
  WITHOUT a legend and with auto width would stick out 4 px (no such page in the corpus).

## For the next wave
- The iOS auto-width rule above (ComponentRenderer, the `wptBlockFlowFillWidth` fold) ignores margins for every block.
- Android: accumulate fractional heights before rounding in block flow.

STATUS: COMPLETE
