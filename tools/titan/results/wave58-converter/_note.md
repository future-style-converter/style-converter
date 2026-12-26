TREE: $LAB/trees/L19-converter

# L19 converter (branch wave58/L19-converter, 9 commits)

Proof: `:converter:test` green on the final tree (637 tests; PropertyScopeTest's frozen container list gained the 8
new names). Web vitest (conformance + 4 Wave58 files) 78/78; conformance `node --test` 35/35. The 4 web asserts were
seen failing with the web source reverted. Converter tests were NOT seen failing as tests; the all-section
reconversion against wave57-final shows the old wire (18 tests differ, all listed in carriers.json under their units).
Pictures: web-probe w58l19 (22 tests) and mac.sh on real converter output, both sheets looked at. ANDROID: NO
PICTURES (droid queue). The app with this branch's runtime did compile (`:app:assembleDebug`, APK 04:04, final
sources); the two compose unit test files were never compiled.

## Units
- U1 text stroke (web only): text-decoration-color 3880 -> 767 unlike px; natives unchanged and still wrong.
- U2 background box keyword (BackgroundExpander): 11 attachment-local tests gain BackgroundClip. web color-3
  27714 -> 3314, image-3 55834 -> 29666, image-6 40639 -> 34566; iOS color-3 31906 -> 11906, image-3 -> 33948,
  color-2 4506 -> 906. color-6 stays wrong (web 14016 -> 17107, iOS 29136 -> 29909: now a small round clip where it
  was a full circle; the ref is a scrolled local background no runtime draws). No cell expected to flip.
- U3 grid-area one name (GridExpander): anchor-center-002 exact on web and iOS (0 px).
- U4 border unset/initial (BorderExpander): wire only, 2 dialog tests, iOS and web pictures unchanged.
- U5 fit-content Max* shape: position-absolute-fit-content web ~236 px, iOS 673 px left (was 10k).
- U6 repeat(auto-fill, 90px): web calc-size-grid-repeat exact. Web only: both native runtimes are untouched.
- U7 continue: collapse (ContinueCollapseClip, lh max-height only): continue-001 3 lines on web and iOS.
  Android unchanged and WRONG: shows lines 2-4.
- U8 rule inset ends + percentage: 029/030 exact on web and iOS; 014 iOS 393 -> 297.
- U9 initial keywords (58.40): no picture moves.

## Dropped
- A1.4 border: inherit: Chrome 155 computes a RED 3px em border on the original test (checked headless); the
  reference draws black (CSS2 rule). Typing inherit would add a red bar. Not done.
- A14.6 calc-size(auto, min(size,100px)): a plain cap would wrap the flex column into two lines in the natives;
  needs indefinite-at-line-breaking in both flex layouts plus a wire key.
- A12.7 natives (stroke drawing): not attempted.
- 58.40 rest: display unset/revert and caret-color two values are pictures already right; three-value
  background-position has no raw case in the corpus; hyphenate-limit-chars third value not done.

## Unrun tests
- compose columns/Wave58RuleInsetEndsTest: fails if GapDecorationSegments uses GapIntervals.inset(piece, spec.insetPx) again.
- compose layout/position/Wave58FitContentStretchTest: fails without `|| contentCapped(...)` in AbsposInsetStretch.
- swift Wave58RuleInsetEndsTests: fails if insetPiece uses insetPx for both ends.
- swift Wave58FitContentShapeTests: fails without the "fit-content" case in lengthFromObject.

## Cells that should now pass / wrong pictures right
anchor-center-002, flex-gap-decorations-029/030, continue-001 (web and iOS only), position-absolute-fit-content (web, iOS; Android
predicted); calc-size-grid-repeat web. These passed before with wrong pictures.

## Risks / next wave
- Fixture baselines that may move (not touched): fixtures/properties/layout/grid-area.json,
  grid-template-areas.json, audit-phase12.json, fidelity/layout.combos.json, pairwise/pairs-04/05,
  fidelity/placement/grid-areas.json, mixed-claims.json (single-name grid lines).
- Next: native stroke, native intrinsic width of an auto-fill grid, A14.6, background-clip with local attachment on Android.


## Corrections (after the independent check)
- U8 (fixed): the eight Compose names are literals in PropertyRegistry.migrated; coverage pins 560 -> 568 in
  coverage-audit.test.mjs, COVERAGE.md regenerated, README.md and docs/STATUS.md rows updated. Audit: 568/568 on all three.
- U2 (fixed): the citation is now css-backgrounds-3 §2.10.
- U7 (claim corrected, not fixed): Android continue-001 is STILL WRONG (lines 2-4; 1433 -> 1433 px). The converter comment
  says so; Android is out of the predicted passes and the android carriers. A fix needs a droid picture and 8 droid jobs
  were queued. Next wave: top-align overfull text under a max-height box in Compose.
- U6 (fixed by removal): both native edits dropped; web only. Next wave: expand auto-fill repeats in GridRenderer and
  CSSGridLayout, and log multi-track auto repeats (iOS reads only the first track).
- U5 (limit stated, not fixed): both AbsposInsetStretch twins say it: content larger than the inset area grows past it,
  where CSS gives min(stretch, content). No corpus test shows it.
- Counts: 11 tests gain BackgroundClip, 18 differ on the wire.
- Re-run: tools/visual tests 565/565; tools/titan 2658 pass, 2 fail ("local-history golden" wave-55 replays of git
  history; not compared with the base tree); web Wave58 4/4; :converter:test green; the two Compose Wave58 classes compile
  and pass (3 tests; the Swift classes are still unrun, and the Compose ones were not seen failing).
- For the join: doc-staleness-check.sh fails here. CLAUDE.md does not say 568/568 per platform (not edited by this lane),
  and the test counts in the docs lag the added tests (all lanes add tests; refresh once on the joined tree).
- No new picture run: removing U6's native edits is the only native drawing change, and it has no corpus carrier.

STATUS: COMPLETE
