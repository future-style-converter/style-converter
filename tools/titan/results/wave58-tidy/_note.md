TREE: $LAB/trees/L23-tidy

# wave58 L23-tidy: backlog 58.12 (the small tidy-ups) and 58.42 (web capture log)

Branch wave58/L23-tidy, four commits on campaign/wave58. Nothing changes a picture.

## Unit results

### U1-tidy-names (commit c85c4b77)
- Was wrong: two Compose tests (`UAElementFontRuleTest.kt`, `UAElementFontRuleSeamWiringTest.kt`) still named
  `UAElementFontRule.headingStandsDown` in comments; wave 57 deleted it. No test function name carried the word.
- Changed: comment text only. Now names `UAHeadingFoldGate.standsDown`.
- Proof: `UAElementFontRuleTest` 10/10 and `UAElementFontRuleSeamWiringTest` 2/2 green (Gradle, 02:57 run).
- Pictures: none can move (comments only). Carriers: empty.
- Test seen failing without the fix: not applicable (no behaviour change).

### U2-tidy-rule-text (commit fda01194)
- Was wrong: `tools/titan/wpt-not-applicable.mjs`, rule `requires-tree-nesting`, comment and description said the
  extractor keeps about five levels. `BODY_WALK_MAX_DEPTH` is 12 (`tools/titan/walk-depth.mjs`).
- Changed: the RX comment and the rule description text. The six-open regex and the tag logic are unchanged.
- Proof: `node --test tools/titan/wpt-not-applicable.test.mjs`: 265 pass, 0 fail.
- Pictures: none (no tag moves). Carriers: empty.
- Note: the rule is still a six-open proxy, so it is stricter than the extractor. That is kept on purpose: changing the
  threshold would change which tests are excluded (a scoring change) and is not a tidy-up.

### U3-web-log-warnings (commit a869ea93)
- Was wrong: `apps/web-harness/capture-screenshots.mjs` page console handler returned for every non-error message, so
  the runtime's `console.warn` lines (InlineRuns, NodeRenderer, Composer) were lost from the capture log.
- Changed: warnings are printed as `[console warning]`, with the same ignore pattern as errors.
- Proof: the handler cut from the file, run on a headless page calling `console.warn`, `console.error`, `console.log`:
  prints `[console warning]` and `[console error]`; `node --check` passes. See Corrections.
- Pictures: none. Carriers: empty.

### U4-compose-run-range-guard (commit f3c3ef66)
- Was wrong: iOS `DecorationWire.runLines` (RunDecorations.swift) refuses a `meta.decorations` wire with a start or end
  on text painted in runs (offsets count in the whole text, not in the run). Compose passed it on at the run site
  (`ComponentRenderer.kt`, `InlineRunPlan.Entry.Text`).
- Changed: `typography/DecorationWire.kt` new `runLines(wire, ownerId)` (the twin of the iOS guard; logs with
  `PropertyTracker.markUnhandled`, returns null so the label paints the component's own flags, as iOS does).
  `core/renderer/ComponentRenderer.kt`: the one run site now calls `runLines`. Other Compose sites are unchanged.
- Blast radius (rule 10): scanned every `per-test-ir/*.json` of `tools/titan/runs/wave57-final/sections/*` (30
  sections) for `meta.decorations` entries with start or end: 13 entries in 12 documents, all in css-text-decor
  (`text-decoration-inset-001,002,003,004,007,008,009,012,013,015,016,024`). All 12 are single-text leaves; none has
  `meta.runs`, so none reaches the run branch. Carriers: empty on all four lists.
- Proof of picture: `droid.sh` on these 12 stems (see "Pictures" below).
- Test: `DecorationWireTest` new case `a run keeps its plain lines and refuses a wire that carries a range`.
  Gradle, 02:57: `DecorationWireTest` 8/8 green (new case included), `UAElementFontRuleTest` 10/10,
  `UAElementFontRuleSeamWiringTest` 2/2.
  DEVIATION FROM RULE 9: the test is on synthetic input, because no corpus document reaches the branch. The
  mutation check (guard removed, expect this case to fail) was NOT run: the queue refused the job (rule 20). The
  one-line change is in "Unrun tests" below.

## Dropped

### U5 Swift test that leaves Inter registered (58.12 item)
- Not changed. Checked all 12 Swift test files that call `CTFontManagerRegisterFontsForURL`: each unregisters the
  same URL in `tearDown` or a `defer` (ShiftedSpanLineGrowthTests uses `defer`). None leaves Inter registered by
  its code. The backlog's mechanism is a CoreText/UIFont cache: `UIFont(name: "Inter", size: 16)` created while the
  face is registered stays cached after unregistration, and `LineBoxPinTests` (which assumes the constant
  fallback, `LineBoxMetrics.contentHeight`) then reads the probed face. No test-side unregister fixes a cache, and
  the fix would change what `LineBoxPinTests` pins (the 20.640625 arithmetic). Not verifiable on the queue in this
  lane. Needs a Catalyst run to confirm which test first creates the 16 px font.

## Not done, not in scope
- 58.12 column rule gray on Android (`MultiColumnApplier.kt`, `config.ruleColor ?: Color.Gray`): changes a picture,
  not in this lane's list. Not touched.
- 58.12 limits (`RoundedWidthLine.kt`, vertical flow reads, weak tests, six fixtures with no baseline), carried
  items, size-rule splits: not in this lane's list. Not touched.
- 58.42 other items: not in this lane's list.

## Pictures
(pending: the droid.sh run over the 12 stems queued behind the gradle queue at 03:40; written up below if it finishes)

## Unrun tests
None. Both mutations of U4 were run in the correction pass (below).

## Unit test coverage summary
- U1: `UAElementFontRuleTest` 10/10, `UAElementFontRuleSeamWiringTest` 2/2 green (run at 02:57).
- U2: `wpt-not-applicable.test.mjs` 265/265 green (node, run here).
- U3: no committed test; headless probe of the real handler (see Corrections) and `node --check`.
- U4: `DecorationWireTest` 9/9 green (04:02); both new cases seen failing with their change (04:07).
- Swift: nothing changed; no Swift test run.
- Android picture check for U4 (`droid.sh` over the 12 stems, `$LAB/l23/droid/`):
  the app assembleDebug step passed (it compiles the Compose change), but the install on the lab emulator
  failed with `PackageManagerInternal.freeStorage` NullPointerException (the emulator storage is full; the memory
  note on read-only instances applies). No after-picture, no sheet.png. Not retried: a retry is another queue
  wait, and freeing storage on the lab device is outside this lane (rule 8). The change cannot move these 12 pictures
  by its code path (single-text leaves, no meta.runs), but this is not a looked-at picture.
  Next wave: rerun `droid.sh` for these 12 stems after the emulator storage is freed.
- No iOS pictures: iOS already has the guard (RunDecorations.swift); no change there.

## Pictures
- U1, U2, U3: no picture can move (comments, rule text, logging).
- U4: see the failed install above. Not proven by a picture.

## What the next wave needs
- The 12 stems through droid.sh once the lab emulator has free storage.
- U5 (Swift Inter leftover): a Catalyst run to find which test first creates UIFont "Inter" at 16 px.
- The column-rule gray on Android (58.12 first item) changes pictures; it needs its own lane with the pictures.


## Corrections
- U3 (must-fix, confirmed): the handler tested for `'warning'`; puppeteer 25 reports `console.warn` as `'warn'`, so the
  unit did nothing. Now `kind !== 'warn'`. Headless probe of the handler cut from the file: with the old commit only
  `[console error] probe error` is printed; fixed, `[console warning] [InlineRuns] probe warn` is printed too.
  Commit message rewritten.
- U1 (minor, confirmed): the mutation comment in `UAElementFontRuleTest.kt` named the live seam gate. It now says
  the replay on the wave-54 gate (deleted in wave 57) instead of `UAHeadingFoldGate.standsDown`, i.e. seam-3 absent.
- U4 (minor, confirmed): the call site was unpinned. New case `the renderer's run site reads runLines` in
  `DecorationWireTest.kt` (source pin). Gradle: `DecorationWireTest` 9/9 and `UAElementFontRuleTest` 10/10 green.
  Mutations in one build: run site back to `toDecorationLines(component.decorations)` fails the new case
  (line 192); guard in `runLines` disabled fails the range case (line 173); 9 run, 2 failed. Sources restored.
- Carriers unchanged (all empty). No picture-lab rerun: no correction touches a runtime source or pixel path. The
  earlier U4 device install failure stands, so U4 has no looked-at picture.

STATUS: COMPLETE
