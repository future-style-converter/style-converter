TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L3-transition-bake
Branch `wave56/L3-transition-bake`, three commits on `campaign/wave56` (9e7de932). All three units built, none dropped. Tooling only (`tools/titan`): no converter, web, Android or iOS runtime code changed.

## U1-ring-stamp — 7fbe62e7
- Wrong: when the view-transition bake gives up ("bails"), it still writes the settled page's border colour as the canvas colour, but only for bails about the snapshots. Two other bails also leave a settled page whose colour static extraction cannot know: `root-not-captured` (author backdrop on screen) and `no-active-transition` (script left `<html class=f>`, grey canvas).
- Changed: new `vt-in-place-ring.mjs:isInPlaceBail`; `view-transition-bake.mjs`: `applyBailFrameRingStamp`, the `ringSampled` gate, and the early `!walk.active` return is gone (an inactive page now reaches the one common bail path, which already names it `no-active-transition`).
- Proof: `vt-in-place-ring.test.mjs` 9/9, six of them real browser drives of the corpus pages. With the in-place half of the gate removed: 6 of 9 fail. Web probe: inline-child-with-overflow-shadow 0.5653 -> 1.0000 pass, html-becomes-fixed 0.9969 fail -> 1.0000 pass.
- Old pins changed: `view-transition-bake.test.mjs` "a NON-solve bail writes nothing ..." (listed `root-not-captured`, which is the defect; renamed) and "VT bail-stamp wiring ..." (source text of the gate).
- The four other tests in the two classes (empty-render-target-capture, escaped-name, element-stops-grouping-after-animation, fragmented-during-transition-skips) measure white; documents byte-identical.

## U2-ink-overflow — bf471d6a
- Wrong: the bake moves a group to the origin and measures a window of its own box, so ink outside the box, or a 500 px wide group, bails and the whole pseudo tree with the pink ground is lost.
- Changed: new `vt-ink-snapshots.mjs` (`solveInk`, `flatRects`, `placedOrigin`, `inkSolve`). Second pass, only when today's bail is a snapshot bail on a clean drive AND there is no border colour to stamp: leave the group where it is, photograph the whole viewport over black and white, rebuild it as at most 12 EXACT flat rectangles. Hooks in `view-transition-bake.mjs`: `snapshotBoxes` (`flat`), `isolationCss` (null offset), the drive's bail branch; one log word in `extract-fixture.mjs` ("N by ink pass"; N counts measured leaves, so a cross-fade pair says 2).
- Different from the brief: no 64 px shift and no edge test. In place, everything a viewer sees is in the picture and ink beyond the viewport is invisible in the real page as well.
- Refused: text, blur, gradients, antialiased edges, scaled / turned / 3-D groups, two leaves that are not one cross-fade, a group without a document position beside others, a picture that was not isolated.
- Proof: `vt-ink-snapshots.test.mjs` 17/17 after the corrections (7 real drives; the four baked ones pin every box against the reference page). With the pass disabled: 6 fail. Web probe: class-specificity 0.8773 -> 1, clip-path-larger 0.9067 -> 1, column-span 0.9453 -> 1, capture-with-visibility-mixed-descendants 0.9215 -> 0.9647, and content-with-child-with-transparent-background (already passing) 0.9977 -> 1. Pictures opened beside the references: same, green border included; only mixed-descendants differs, in page height (600 vs 732).
- `content-with-child-with-transparent-background` is on the plan's mustNotMove list. It DOES move, upward, on all three platforms: a measured carrier, expected 1.0000.

## U3-ua-keyframes — 2c01db60
- Wrong: the static keyframe sampler knew only author `@keyframes`, and refused a 1 ms fade because its value at t = 0 differs from later.
- Changed: new `settled-animation.mjs` (`framesFor`, `settledAnimationBake`), two call sites in `extract-fixture.mjs:sampleKeyframesAnimation`. A forwards-filling animation over within 50 ms gives its 100 % keyframe. The UA fade-IN is left out on purpose: it has no 100 % value.
- Proof: `settled-animation.test.mjs` 7/7 after the corrections; rule removed -> 5 fail, UA lookup removed -> 3 fail. New wire: red box now has `Opacity` alpha 0, no animation properties.
- THE PREDICTION CANNOT COME TRUE AS WRITTEN. The reference is blank. A correct blank capture of a blank reference is stamped `absence-only` by `inject-wpt-block.mjs:applyAbsenceOnlyGate` and is not scored (the web cell already is). So ios and android go from FAIL to NOT SCORED (ssim 1.0): two failures fewer and two fewer cells counted, no new pass. The adjudication must not read that as a lost cell or as a missed flip.

## Predicted cells and confidence now
| test | web (measured) | ios | android |
|---|---|---|---|
| inline-child-with-overflow-shadow | 1.0000 | pass, high (brief replay 0.9901) | pass, high (0.9849) |
| html-becomes-fixed | 1.0000 | pass, high | pass, high |
| class-specificity | 1.0000 | pass, high | pass, high |
| clip-path-larger-... | 1.0000 | pass, high | pass, high |
| column-span-during-... | 1.0000 | pass, high | pass, high |
| capture-with-visibility-mixed-descendants | 0.9647 | pass near 0.9647, medium | same |
| animation-name-ua-prefix | not scored | not scored | not scored |

Native reasoning (no device run was made): the wire is absolute flat boxes only. Boxes lying outside their parent already draw right on both phones (opening run: anchor-position-dynamic-005 0.9992 / 0.9984, backdrop-filter-edge-clipping 0.9975 / 0.9533). Android measures out-of-flow children unbounded (`absposOverflowMeasure`), and no emitted box is taller than its group. The plan forecast no native pass for mixed-descendants; nothing found explains why they would differ from web.

## Blast radius
- Static documents: all 1435 tests of wave56-open extracted with the base and the lane code: 1 differs, animation-name-ua-prefix (`census-static.mjs <tree> all`).
- Bake: its trigger fires on 47 tests, all css-view-transitions. Base and lane documents compared byte for byte: 7 differ, 2 for U1 and 5 for U2 (`census-vt-bake.mjs <tree>`).
- Web probe of all 48 section tests (run `l3-u12` in the tree, made with all three units): only those 7 web scores moved, all up.
- Whole tooling suite (before the import move named under Risks): 2391 pass, 0 fail, 53 skipped. With the tree's probe run present 30 "local golden" tests fail because they look for wave-54/55 runs there; without it none do.

## Risks and merging
- L1 `U8-final-dom` changes what happens on `no-active-transition`, the line U1 removed. Expect a conflict. If U8 re-extracts the settled page, keep U1's border sample after it: the sample overrides only the body-root background.
- Each unit was reverted alone on top of the others: clean, focused tests green.
- A rebased U2 only moved one import line after the web probe; focused tests were run again (170 pass), the probe was not.
- The lane's browser tests skip without `tools/wpt` and `tools/titan/wpt-buckets.json` (both gitignored). `mktree.sh` does not copy the second; it was copied by hand, and `webprobe.sh` needs it.

## Next wave
- fractional-box-with-* still bail (stamped, passing) and never reach the ink pass. If they are ever baked, natives first need the `display:none` root margin fix (brief section 1).
- break-inside-avoid-child reads as a dirty drive twice and so never reaches the ink pass; it passes in place.
- element-with-overflow paints both leaves, so it stays a bail; the brief shows a correct bake would still miss by the 8 px body margin.

## Corrections
1. **Must-fix, un-isolated ink picture: reproduced, cause found, fixed in U2 (bf471d6a).**
   - Reproduced with 16 copies of the whole bake (47 tests): 3 tests changed their document from copy to copy on the lane, and
     6 on the untouched base tree. So the fault is older than U2, and two of the base cases were silently different BAKES.
   - Cause: not a late paint. `page.screenshot({ clip })` with puppeteer's default `captureBeyondViewport: true` resizes the
     page for each picture. Under load the page sees a real `resize` to 1x1, and a resize ends a view transition. In 70 of 70
     stuck cases the page log shows `resize 1x1`, then `finished` within 1 ms. All later pictures show the live page, so
     neither waiting nor shooting the leaf again could help.
   - Fix: `view-transition-bake.mjs:shootViewport` (`captureBeyondViewport: false`), now the only screenshot call of the
     module, used by both passes and the border sample. Also as asked: `solveInk` returns `dirty: true` on that reading and
     the drive hands it to the re-drive loop through `dirtyProbe`.
   - Proof: 16 copies and 32 copies (load average 86): 0 of 47 documents vary, 0 re-drives (before: 28 on the lane, 59 on the
     base; the constant break-inside-avoid-child one is not counted). 16 copies of `vt-ink-snapshots.test.mjs`: 16 green.
     Documents are byte-identical to the lane's earlier quiet run; base to lane still differs on the same 7 tests.
     Rerun it with `census-load.sh <tree> <out dir> [copies]`.
   - New tests: `shootViewport` never resizes (4 resizes with the option removed: red, also on a quiet machine); `dirty: true`
     (red with the flag removed); a source pin for the wiring. The bail-stamp pin in `view-transition-bake.test.mjs` named the
     old unsafe call and was updated.
   - If U2 is ever reverted, KEEP `shootViewport`: without it view-transition documents are random on a busy machine.
2. **Minor, content-with-child-with-transparent-background: kept, recorded as a carrier.** I found no general rule
   that separates it from the four failing tests, so excluding it would mean naming it. Arithmetic on its converted document: boxes at 25,25 50x50
   grey, 100,75 25x50 blue and 125,75 25x50 green; with the 16 px frame that is exactly the reference (41..91, 116..141,
   141..166). Today's three captures differ from the reference only by the 10x10 grey `hidden` box (100 px), which the bake
   removes. Both phones already draw the two boxes outside their parent in the opening run. No device was run: CHECK BOTH
   NATIVE CELLS FIRST on the probe, and take the test out or revert U2 if either falls.
3. **Minor, animation-timeline: fixed in U3 (2c01db60).** `settledAnimationBake` refuses unless every `animation-timeline`
   entry is `auto`. Test seen red with the check removed. Static census again over all 1435 documents: still 1 differs. The older
   two-point path of the sampler also ignores the property; that is from before this wave and was left alone.
4. **Minor, U3 expected outcome: recorded, but the plan file is not this lane's to edit.** `plan-changes.json` holds the exact rows
   for the plan rebuild of decision D2: both cells into `expected.unmeasuredNow` (else rule R2 breaks) and the three cells of
   point 2 out of `mustNotMove` (else rule R5 breaks). THE REBUILD MUST APPLY IT BEFORE THE PROBE.

`carriers.json` was checked against the new censuses and is unchanged. Web probe of all 48 section tests again (`l3-corr`): the scores
given above hold. Whole tooling suite in the lane tree: 2959 pass, 0 fail, 56 skipped (with the probe runs moved aside).

Other tools: `svg-preraster.mjs` already passes `captureBeyondViewport: false`. `capture-browser-ref.mjs` keeps the default but passes no
clip; four such pictures of a small page on a fairly quiet machine caused no resize, so the references are not suspected.

5. **Hard-coded path in the census scripts: fixed.** `census-load.mjs`, `census-static.mjs` and `census-vt-bake.mjs` named the
   shared worktree by absolute path. Each now derives the repo root from its own location (four folders up). That checkout still
   needs `tools/wpt` and `tools/titan/runs/wave56-open`. Rerun from another directory: static 1 of 1435 differs; bake 47
   triggered, the same 7 differ; load (1 copy) unstable 0, redrives 0. No committed code changed, nothing built.

STATUS: COMPLETE
