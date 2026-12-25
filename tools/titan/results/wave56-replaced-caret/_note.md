TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L19

# Wave 56, lane L19 replaced-caret (branch `wave56/L19`, base `campaign/wave56` 9e7de932)

Three units, three commits, none dropped. No unit needs another one to build or to work.
No device or simulator was used. Every native number below comes from unit tests; the SwiftUI pictures are Catalyst rasters.

## U1-svg-ratio — commit 5a7384d9

- **Wrong:** natives draw an SVG through a PNG the host makes first. `w100.svg` (width only) and `h100.svg` (height only) have no
  intrinsic ratio, but their PNGs (100x150, 300x100) do, so a free axis was scaled by a ratio that does not exist
  (css-images-3 §4.1, CSS 2.1 §10.3.2/§10.6.2).
- **Changed:**
  - NEW `tools/titan/svg-intrinsic-ratio.mjs:svgHasIntrinsicRatio`; `svg-preraster.mjs:prerasterSrcFor` names the PNG of such a vector
    `x.svg.noratio.png`.
  - `DocumentImageRegistry.{kt,swift}`: `hasIntrinsicRatio` read from that name, `intrinsicRatio()` answers none.
  - `ReplacedBoxSizing.{kt,swift}`: modes `WIDTH_FILLS_INTRINSIC_HEIGHT` and `HEIGHT_FILLS_INTRINSIC_WIDTH`, used in `ReplacedImageContent.{kt,swift}`.
- **Proof:** boxes from the real wire equal the refs (012 100x70, 013 70x100, 022 130x150, 023 300x130); a one-off Chromium check of the 7
  corpus SVGs agrees with the function on all 7.
- **Seen failing without the fix** (the flag ignored in `intrinsicRatio`): Kotlin "the ratio-less vectors paint the reference boxes from their
  real wire"; Swift `testRatiolessVectorsPaintTheReferenceBoxes` (195 instead of 150, 390 instead of 300) and the noratio decode test.
- **Old pins changed because they encoded the defect:** `ReplacedImageChannelTest` "an unusable ratio DOWNGRADES a single-axis box to
  intrinsic, never to fill" and Swift `testAnUnusableRatioDowngradesToIntrinsicNeverToFill`. Both now say: keeps the declared axis, never fills the free one.
- **Predicted:** 012 android; 013, 022, 023 ios+android to about .981. HIGH.
- **Watch:** 012 ios is listed as mustNotMove but passes today (.9503) with a wrong picture, and it will change (for the better).
  008/009 use the same vectors; their boxes stay the same by arithmetic, so they are carriers but should not move.
- **Depends on** the feeders running from this tree: the rename happens in their in-memory copy, not in the IR.

## U3-size-contain — commit 6cdf75e0

- **Wrong:** natives ignored `contain: size|strict` (css-contain-2 §3.1), so the 100px text sized contain-animation-001's box: 129x225 with a red core, not 100x100.
- **Changed:** NEW `performance/SizeContainment.{kt,swift}`; one call in each ComponentRenderer, inside padding and borders. The content is laid
  out and painted as before and reported as 0 on the contained axes.
- **Limits, on purpose:** width only for shrink-to-fit boxes; not with `contain-intrinsic-*` or `aspect-ratio`; not `contain: inline-size`
  (two passing css-contain tests would change and need their own measurement); a box with no content is left alone.
- **Proof:** Kotlin `SizeContainmentTest` 4 tests, Swift `SizeContainmentTests` 5 tests including a raster: exactly 10000 green pixels, 0 red.
- **Seen failing without the fix** (`axes` answers nothing): 2 Kotlin and 3 Swift tests; the raster then has 3500 red and 25300 green pixels.
- **Predicted:** contain-animation-001 ios+android. MEDIUM. It is the only document in the run the rule matches (census over all sections).

## U2-caret — commit 527bc5b2

- **Wrong, 1:** no runtime has a text caret, so the box of `caret-shape: block` was missing on all three platforms.
- **Wrong, 2:** a `>` inside a quoted `<meta>` value ended the tag for the extractor's scans, and 001 showed the end of its own assert sentence as text.
- **Wrong, 3 (found while building):** both natives refused `background-color` on an inline member that holds glyphs and stacked the line's pieces.
  Without this part the bake would have made the natives worse, including the passing -004.
- **Changed:**
  - NEW `tools/titan/block-caret-bake.mjs`: asks the settled page for the caret and wraps the covered character in a `<span>` with the caret
    colours, the markup the WPT refs use. One call in `post-load-extract.mjs:postLoadAugmentOnce`; the extract log says "block caret baked" or why not.
  - NEW `tools/titan/meta-quoted-gt.mjs:escapeQuotedGtInMeta`, called in `extractFixture` (test and ref) and `staticPathsForHtml`.
  - `InlineSpanRing.admit(flat:)` in Kotlin and Swift: a member without nested members keeps its background; `InlineRunFold.kt` /
    `InlineRunFlow.swift` pass it; `ComponentRenderer.swift:styledSpanText` keeps the script-fallback faces of such a piece.
- **When it bakes:** focused editable with one text node, collapsed selection before a visible character, `caret-shape: block`,
  `caret-animation: manual`, and a caret colour named by the author. `caret-color: auto` alone is not baked (the UA picks a translucent colour).
- **Colours come from the test's own declaration**, because Chromium 155 drops the two-value `caret-color`.
- **Web probe `l19-caret`** (`webprobe.sh`, 9 tests, IR under this tree's `tools/titan/runs/l19-caret`):

  | test | opening web | now |
  |---|---|---|
  | caret-color-block-shape-text-color-001 | .8608 f | 1 P |
  | caret-color-block-shape-text-color-002 | .9674 f | 1 P |
  | caret-color-block-shape-text-color-004 | .9635 P | 1 P |
  | caret-shape-block-color-001 | .9842 f | 1 P |
  | bar and underscore caret tests | 1 P | 1 P |
  | background-color-hsl-003, revert-val-001, block-ellipsis-032 | 1 / .999 / .9834 P | same |

  The IR of the last five tests is identical to the opening run; only the four block-caret documents differ. I looked at the 001 picture: it matches the ref.
- **Native proof:** Kotlin `BlockCaretBandTest` 2 tests, Swift `BlockCaretBandTests` 3 tests including a raster of caret-shape-block-color-001:
  the band is 45x97 (tolerance 2 and 3 px) at the left edge with "bc" beside it. The ref's box is 45x97.
- **Seen failing without the fix:** escape removed → 2 tooling tests (the leaked `t__text` component comes back); second colour ignored → 1;
  shape check removed → 1; native `flat` removed → 1 Kotlin and 2 Swift tests (the raster then shows a 358x100 lime row, "bc" below it).
- **Call sites (added after the check):** `block-caret-wiring.test.mjs` goes through `extractFixture`, `staticPathsForHtml` and
  `postLoadAugmentFixture` (headless Chromium). Each of the four calls was removed alone and a test failed every time: test-half escape
  (2 tests), ref-half escape (1), static-paths escape (1), bake (1). Before this file, removing all four left the suite green, so the
  "escape removed -> 2 tooling tests" above is about emptying the helper itself. The ref-half case uses a stand-in ref (the test's own
  document): no corpus ref changes its build. The two tests that extract skip where `wpt-buckets.json` is not built (CI).
- **Blast radius:**
  - `<meta>`: 574 corpus files have a quoted `>`; 43 are extractable; 3 are in the run; only 001's fixture changes in the run. 25 tests outside
    the run also lose leaked prose.
  - Native background: 1435 documents scanned; no existing member newly qualifies (block-ellipsis-032's white-space member already did).
- **Predicted:** web 001, 002, shape-color-001 measured. Natives the same three: ios fairly sure (raster), android MEDIUM.
- **Risk:** Compose draws the band over the line box, not the font's content area. If the line is 100px tall the band is up to 3px taller than
  the ref's 97. This was not measured. -004 passes on natives today and should rise.
- **Pin comments reworded, assertions unchanged:** `InlineRunFoldTest` "a glyph-bearing member still refuses white-space and background" and its Swift twin.

## Test totals

- Compose, focused: 11 classes, 180 tests, 0 failures. With the three fixes removed: 4 of 133 fail (fewer classes were run).
- SwiftUI Catalyst, focused: 7 classes, 156 tests, 0 failures. With the three fixes removed: 13 assertion failures.
- `node --test tools/titan/*.test.mjs`: 2422 tests, 2369 pass, 0 fail, 53 skipped. This was run with the tree's `tools/titan/runs` moved away.
  With a partial `runs` folder present, 30 "local run" goldens stop skipping and fail because the gate runs they read are not in this tree.
- Not run: full native suites, any app build, any device capture.

## For the next step

- Plan bookkeeping: `expectations.json` lists fewer L19 carriers than were measured. When rebuilding it, take this folder's
  `carriers.json` (the four wire carriers and caret `-004` on all platforms included) and lift mustNotMove on box-sizing-012 ios.
- The new wiring tests add 3 to the tooling total below; only the two caret test files were re-run (10 pass, 0 fail).
- Merge: `extract-fixture.mjs` conflicts with L14-tables on two adjacent import lines; keep both. An earlier check also reported a conflict in that file with L1.
- `caret-color`'s two-value form still reaches the IR as an unmapped Generic; nothing reads it.
- Bar and underscore carets with a visible colour stay unpainted; no test in the run shows one.

STATUS: COMPLETE
