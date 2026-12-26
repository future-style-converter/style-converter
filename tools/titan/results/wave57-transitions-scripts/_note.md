TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L13-transitions-scripts

# Wave 57, lane L13: transitions and scripts

Four units planned, four built, none dropped. Branch `wave57/L13-transitions-scripts`, base 6f2fd9e8.

| unit | commit | documents changed |
|---|---|---|
| U3-closed-shadow | 89e789e9 | 1 |
| U1-script-gradients | 8e766db5 | 1, plus the native drawing of 2 tests |
| U2-hidden-snapshots | c1c3502f | 4 |
| U4-auto-names | ff1cb666 | 3 |

Reach was measured, not estimated: all 1435 tests of wave57-open were extracted again with the lane's code and compared
byte for byte with the base code. Exactly these 9 documents differ (1434 extracted before and after; the one test that is
not, css-pseudo/first-letter-of-html-root-refcrash, is not extracted at the base either).

Web probe `l13-b`: the whole css-view-transitions list (48 tests) plus the 3 others. All 9 changed tests score 1. No other
css-view-transitions web score moved. display-p3-linear-gradient is 1 as before.

NOT MEASURED: no iOS or Android picture was taken (lane rule). Every native claim below is from unit tests on the
reference colours, or from how similar pages score today.

## U1-script-gradients
- Wrong: a script that sets `background` to a gradient lost it. The overlay of the finished page deleted the shorthand and
  wrote back only the colour. Separately, both native runtimes blended five colour spaces as if they were sRGB.
- Changed: `tools/titan/gradient-shorthand-keep.mjs:gradientToKeep` (new), called from
  `post-load-extract.mjs:overlayComputedOnComponent`; both walkers also read `background-image`. New twins
  `PredefinedRgbSpace.kt` / `.swift` (display-p3, display-p3-linear, a98-rgb, prophoto-rgb, rec2020), wired in
  `GradientInterpolation` and `GradientColorMath`.
- `color-mix()` on both natives reads the same table, so a mix `in` one of the five spaces is resolved now; it was refused before.
  Follow-up: a test on each platform pins `color-mix(in <space>, purple, plum)` in all five against the pixels of Chrome 155, seen
  failing without the space. Every color-mix in the corpus is `in lch`, so no picture changes.
- The converter step in the brief was not needed: the computed value already converts to a typed gradient. No converter file changed.
- Proof: Compose 57 tests in 4 classes pass, SwiftUI (Catalyst) 55 in 4 classes pass; node 4 pass. Seen failing with the
  fix removed: node 2 of 4 (one drives the real page), Compose 3 of 35, SwiftUI PredefinedRgbSpaceTests fails.
- Pins changed, because the old pin recorded the gap: GradientStopResolverTest(.kt/.swift), where `in jzazbz` is now the
  example of an unknown space; StaticColorMixTest(s), where the unsupported space moved from display-p3 to jzazbz.
- Predicted: gradient-eval-predefined-color-spaces f to P on web (measured), iOS and Android (high: each swatch is within 1
  of the reference in the unit tests). display-p3-linear-gradient passes on iOS and Android today with wrong bars; now
  within 3 of the reference bar.
- Risk: rec2020 uses the two-part BT.2020 curve because Chrome's picture does. A later Chrome may change that.

## U2-hidden-snapshots
- Wrong: when the view-transition bake gives up, the ordinary page ships. It painted the small decoy square that keeps the
  transition alive, and it missed the colour the script sets once the transition is ready.
- Changed: `tools/titan/vt-hidden-captures.mjs:deliverWithoutHiddenCaptures` (new), one call in
  `view-transition-bake.mjs:driveViewTransitionBake`. `settled-page-extract.mjs` was split so a page can be judged first
  (`readSettledPage`).
- It refuses when a painted OLD snapshot shows a page that has since changed. element-with-overflow and far-away-capture
  stay as they were for that reason (the plan expected them to change; they fail before and after).
  break-inside-avoid-child, the four fractional-box-with-* and the hit-test pages are byte-identical.
- Proof: 3 tests pass; 2 fail with the call removed. All bake, vt-* and settled-page suites pass.
- Predicted: no pass or fail changes. Pictures become right for animating-new-content{,-subset} on web and iOS and
  content-with-transform-{new,old}-image on all three. On Android the two animating tests get the right colours and lose the
  decoy, but keep their wrongly placed text, so they are not claimed.
- Risk: the root group may still be in its default 250 ms fade when the page is read. It is treated as the live picture
  only when both of its snapshots measured as the same flat colour, so machine speed does not decide the result.

## U3-closed-shadow
- Wrong: shadow roots a script attaches with `mode: 'closed'` could not be read, so their content was missing.
- Changed: `shadow-flatten-live.mjs:rememberClosedRoots` / `revealClosedRoots`, installed by `shadow-flatten.mjs:withPage`
  in the extraction browser only. A closed root written in the HTML is still refused.
- Proof: 25 of 25 shadow tests pass. With the installing line removed 22 of the 25 failed (this note said 3): the replaced
  `shadowRoot` getter threw on every element without an open root, so open shadow trees were lost too.
- Follow-up: the getter no longer needs the installed list. Without it a page reads as before this unit and its closed roots
  are refused. Now 26 tests, 26 pass; with the installing line removed exactly the 2 about scripted closed roots fail. In the
  pipeline the line is always there, so no document changes.
- Pins changed: the trigger pin in shadow-flatten.test.mjs, and "a closed root is refused however its mode is written" in
  shadow-flatten-synthetic.test.mjs, now two tests.
- Predicted: lang-pseudo-class-across-shadow-boundaries passes today on all three with a wrong picture; web is now 1
  (was .9818), natives expected right. Three more tests with closed roots are now readable, but are not in this corpus:
  shadow-slotted-nested, exportparts-different-scope, shadow-host-with-before-after.

## U4-auto-names
- Trial first: with `--enable-blink-features=CSSViewTransitionAutoName` Chrome 155 runs the transition. The page script
  sees only the keyword, but the debugging protocol lists the groups with their invented names in paint order, and
  `getComputedStyle` then answers for those names. The picture matched the reference. So the unit was built.
- Changed: `tools/titan/vt-auto-names.mjs` (new), used by `view-transition-bake.mjs` (`getBrowser`, the walk, and one
  condition in `planViewTransitionBake`: an opaque backdrop may stand in for a root the page chose not to capture).
- The flag: a second browser gets it, and only opens pages that declare `view-transition-name: auto` (three in this
  corpus). `BROWSER_LAUNCH_ARGS`, shared with the reference browser, is untouched, and a test pins that.
- The invented names are random per run. None reaches a document: two runs gave identical files, and a test pins it.
- Proof: 6 tests pass; 2 fail without the flag (one drives the three real pages).
- Pin changed: the "recycles a WEDGED browser" source pin in view-transition-bake.test.mjs now names two browsers.
- Predicted: auto-name, auto-name-from-id, auto-name-from-id-shadow f to P. Web measured at 1. iOS and Android are expected
  to pass (medium-high): flat squares moved by whole pixels, and today's bakes of that shape (css-tags-shared-element,
  fractional-box-*) score 1 there. The plan made no pass forecast for this unit.
- Risk: a Chrome update may rename or drop the feature. The pages then fall back to the state before this unit's bake,
  and the reason in extract.log says so.

## Suites run
Node, with the real-browser tests on: post-load, shadow, extract-fixture, gradient, view-transition-bake, vt-*,
settled-page, capture-browser-ref: 885 pass, 0 fail, 12 skipped.

## For a later wave
- `match-element` pages could be read the same way, but they nest groups, which the bake cannot isolate yet.
- element-with-overflow needs both snapshots of one element, each from a different moment of the page.
- Android places the text of animating-new-content wrongly; that is a text matter, not a transition one.

STATUS: COMPLETE
