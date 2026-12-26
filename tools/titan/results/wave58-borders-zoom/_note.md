TREE: $LAB/trees/L13-borders-zoom

Lane L13-borders-zoom (BACKLOG 58.7, 58.8). Three commits on wave58/L13-borders-zoom. NO UNIT WAS LOOKED AT AS A PICTURE:
droid.sh and mac.sh were queued from 02:58 and had not got their lock by 03:38 (other lanes' jobs held droid and xcode).
Run them before merging: stems are the 14 in carriers.json terms (dashed borders + the radius-zoom test).
  bash W58/droid.sh $LAB/trees/L13-borders-zoom <out> <stems>   ;   bash W58/mac.sh $LAB/trees/L13-borders-zoom <out> <stems>

Chrome 155 (the capture browser), headless, 1x, widths 1,2,3,4,5,6,8,10 and lengths 40..300, border and outline:
under 3px dash 3w gap 2w; from 3px dash 2w gap w; the dash keeps its length, only the gap stretches
(Blink SelectBestDashGap); a side of two dashes or less is solid. The BACKLOG's 12-on-8-off at 2px was wrong: 6 on 4 off.

U1 dash-rhythm (both natives). Wrong: 6w/4w under 3px, and the fit scaled the dash too.
  Changed: BlinkDashRhythm.kt/.swift; BorderSideApplier dashedIntervals/fittedDashIntervals. Compose also divides by
  density for the 3px threshold. iOS gap-decoration dashed rules use the same fit and move with it (no corpus carrier).
  Proof: Compose borders tests pass; with the old BorderSideApplier.kt 5 of 54 Wave* tests failed (seen). Swift
  BordersTests + ZoomedBoxTests 22 passed; the Swift pins were not separately run against the old code.
  Old pins changed (they encoded the defect): Wave2 "6w-4w at w=2"; Wave3 "shrinks both intervals", "6w-4w nominal
  ratio"; Swift testDashedIntervals, testFittedDashIntervals, ZoomedBoxTests.testDashRhythmThreshold.
  Expect: css-writing-modes/inline-box-orthogonal-child-with-margins frame matches (web-like runs).
U2 dashed-outline (both natives). Wrong: one unfitted loop at 3w/2w. Now four fitted sides over the outer outline
  rectangle; iOS closes the line when the outline is rounded (Compose outlines still ignore radius, unchanged).
  New: OutlineDashedSides.kt, OutlineDashedView.swift. No corpus document has a dashed outline; fixture only.
  Tests are geometry pins on new code; not seen failing against the old code.
U3 android-zoom. (1) ZoomApplier no longer cuts a declared size to room/zoom (ZoomDeclaredBox); (2) the zoom reaches
  the dash rule through a modifier local (UsedZoom.kt); (3) uniform dashed + radius is one closed fitted line
  (RoundedDashedBorder.kt), as iOS. Compose borders + rendering tests pass (ZoomDeclaredRoomTest, BorderDashZoomTest);
  not seen failing with the fix removed; NOT RUN ON A DEVICE (modifier local and the overflow placement are the
  parts a unit test cannot prove).
  Expect: filter-effects/backdrop-filter-clip-radius-zoom android: left ends only, short dashes, dashed corners.

Blast radius: all 1435 documents of wave57-final scanned: 15 with a dashed border, 0 dashed outlines, 5 with zoom
(only the radius-zoom one has declared width x zoom over the page), 1 dashed + radius.
Fixtures whose native baselines will move: 017_Border_Dashed (only if the fit differs), 082_Outline_Dashed.
Next wave: picture check above; Android outline radius; Compose gap-decoration and column-rule dashes still use
their own rhythms (dash=gap, 10/10), not Chrome's.

STATUS: PARTIAL — built, tested and committed; no picture of any unit seen; U3 not device-proven.
