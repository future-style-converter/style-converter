# Check of lane L4-backdrop-3d (wave 59) — checker report

Tree: (lost with the restart) trees/L4-backdrop-3d at 9d250cb71, left clean (git status empty, no commit).
Judge: hidden Chrome 155 (puppeteer) on 33 documents of my own (gen.py -> scenes/*.html + *.json), drawn by
- Android: the lab emulator through droid.sh, lane build and a build of campaign/wave59 (android/, android-base/);
- iOS: the SwiftUI runtime on Catalyst through a scratch XCTest (swift/, and swift-base/ for campaign/wave59).
"px" = pixels more than 24 levels unlike Chrome's picture, of 300x300.

## Verdicts
- U1-backdrop-place: DEFECT (3 must-fix below). Everything else in it holds: 14 backdrop scenes, Android lane <= base on all, 9 of 14 at 0 px.
- U2-empty-inline-box: DEFECT (2 must-fix below). The carrier case and a second document (30 px padding, 20 px line) are right on Android.
- U3-shared-3d-space: DEFECT on iOS only (1 must-fix). Android: 13 of 16 scenes at <=125 px; the 3 others are the limits the file header names.
- Fixture transform-margin-pivot on web: HOLDS. 40x40, 54x54, 80x40, 19x42, 40x40, all inside the fixture's tolerances, the same numbers as the note gives for the natives.
- Swift tests with the fix removed: HOLDS. BackdropPlaceTests 5 of 6 fail, EmptyInlineBoxTests 1 of 2, Space3DTests 5 of 5 (the two that stay green are a pure-math test and a negative test).
- Blast radius: HOLDS. Own census over 1435 documents agrees with carriers.json; own Android run of 76 documents, lane against a base build: 10 pictures change, none is worse, numbers equal to the note's.

## Must-fix
1. U1, iOS, WORSE than before: a backdrop root that is scaled. scenes/b4_scaled_root (opacity .9 + scale(2) parent, invert child):
   base 6000 px -> lane 9030 px. The patch is drawn half size, below the root, inverted yellow over the red stripe. cmp-ios-sel.png column 2.
   Same cause, turned root (b3_turned_root): the whole child box is blue, Chrome inverts only where the root has paint (4024 -> 2260 px, still wrong).
   Where: BackdropRoot.swift BackdropRootCollector.capture — the root is redrawn in its transformed bounding frame (geo.frame in the canvas space), not in its own box.
2. U1, Android: a backdrop root by `opacity` has its opacity in its own picture, so the patch gets it twice. scenes/b2_opacity_root (opacity .8):
   Chrome and iOS (51,51,255), Android (92,92,214) = blue at .8 over yellow, then the group at .8 again; 2500 px. With .9 (b9) 22 levels off.
   Where: EffectsFacade.apply puts BackdropRoot.mark "innermost", but opacity is ColorApplier at StyleApplier step 6, inside it.
   The comment "without its own effects" (BackdropRoot.kt header and mark) is false for opacity. Twins differ.
3. U3, iOS: a box of a nested preserve-3d level does not hide a later box of the level above. scenes/s2_nested: Chrome and Android green at (160,160), iOS orange; 4800 px
   (s16_deep 4387 px; Android 0 and 60). Not worse than base (6400, 10457). Traced with a temporary log: Space3D.enter is called in the order
   outer, blue, ORANGE, green (swift-log-s2_nested.json.txt), so before(orange) lacks green. The comment at enter ("parents before children, siblings in document order")
   and at before ("the boxes painted before") claim the painting order; it is not, and the header does not name this limit.
4. U2, iOS: the absolute child of the rewritten inline box disappears when the inline box is not positioned. scenes/e1_border_only: the 20x20 blue box at (0,0)
   is drawn by Chrome, Android and iOS base (400 px blue), and not at all by iOS lane. The carrier has position: relative and is not affected.
5. U2, both: vertical edges alone make no line box in Chrome. scenes/e2_vertical_only (padding-top/bottom 30px, nothing else): Chrome draws nothing (parent 0 high),
   Android lane draws a 300x20 yellow line (6000 px; base 18000 px). EmptyInlineBox.kt/.swift test `top + bottom + left + right > 0`; Blink asks for inline-direction edges.
   Better than before, wrong by the judge; the comment cites §9.4.2 for the wider reading.

## Should know
- Compose tests pin functions, not the route to the picture: with five call sites taken out (turned-box mapping in BackdropModifier, isBackdropRoot in StyleApplier,
  the cut in ParentPerspective, EmptyInlineBox in ComponentRenderer, percentWidthOverflow in SizingApplier) all 20 tests of the four classes pass (gt-mut.log).
  The Swift twins have drawn tests that catch it.
- Named limits confirmed as stated, same wrong picture as base: translucent front box (s3, 2500 px), round front box (s4), a later box that is itself preserve-3d (s8),
  z-index order on iOS (s14), parent perspective not in the Android backdrop mapping (b10; iOS has it wrong as well, 1000 px, not named in Swift).
- Older than the lane: Android draws nothing of an element with opacity < 1 and scale(2) (b4, 20000 px in base and lane) and cuts a turned opacity box (b3).
- PercentWidthOverflow changes every `width` above 100% on Android, not only backdrop boxes; the corpus has one such document. b7_wide is right (0 px).
- iOS blast radius was not redrawn by me: the builder's replay ALL (17 of 1435 changed) was read, not repeated.
- backdrop-filter-basic-blur: unchanged on Android in my run (16425 -> 16425, picture identical).

Files: gen.py, chrome.mjs, sheet.py, census.py, cmp-*.png, dcar*.log, sw-mut.log, sw-dbg.log, sw-base.log, gt-mut.log, fx-web/.