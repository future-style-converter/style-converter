TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w57/trees/L5-vertical-boxes

# Lane L5 · vertical-boxes

Branch `wave57/L5-vertical-boxes`, one commit per unit. No device ran in this lane: every native picture below is a prediction,
backed on iOS by drawings of the recorded documents in Catalyst tests, on Android by pure rules and source-wiring pins.

Final test runs: SwiftUI 1740 tests in 189 classes, 0 failures (3 skipped). Compose 2283 tests (core, layout, spacing, borders,
typography, lists), 0 failures. Web harness 357, 0 failures. `tools/titan` node tests: 2529 passed, 0 failed,
56 skipped (they need local gate runs, which a lane tree does not have).
Fix-removed check: every fix was taken out once, all together, and rebuilt. Each new native test class failed (Compose 7 of 14 tests,
SwiftUI 70 assertions), so did 2 web ink tests and 2 of 4 extractor tests. The tree was then restored from git.
Exception: `VerticalRootModeTests` (U1, iOS) was not part of that run. It draws the new wire; its own old-wire case still measures 358.

## U5-start-corner — commit 8267707b

- **Wrong:** in abs-pos-border-offset-001 (36 boxes) and -002 (64) the orange boxes and pink marks stood at the top left instead of
  the start corner of the writing mode.
- **Changed:** `VerticalFlowStart.staticCorner / hostCorner / flowMount` and `VerticalBlockStartChild` (both natives): an absolute
  child without insets in a definite, non-positioned block uses that block's corner; a sized child with its own mode is accepted;
  logical sizes count as declared. Compose `ComponentRenderer.turnsBackToLtr`: an ltr box inside an rtl one lays its children out
  left to right again (WPT capture only). iOS did that already.
- **Proof:** a 60-row table (all of -001, the first 24 of -002) measured from the reference pictures. iOS draws all 60 boxes at the
  measured places (`VerticalStartCornerTableTests`); before it matched 6 of 36 and 0. Compose computes the same 60 places
  (`VerticalStartCornerTableTest`), but the real renderer is not drawn there.
- **Predicted:** 001 and 002 pass on iOS (high) and Android (high to medium: the call sites are only pinned in source).
- **Needs U2** on iOS: with U2 taken out, `VerticalStartCornerTableTests` fails at 45 points (the left border of the boxes in rtl
  hosts mirrors to the right) and 001 / 002 are out of reach. Whoever reverts U2 must revert U5 too, U5 first.
- **Reach:** 001, 002; `turnsBackToLtr` also touches 003. text-decoration-inset-012/-013 already used the corner and keep it.

## U2-physical-borders — commit 5d246803

- **Wrong:** the painter drew physical sides, the reserved room was `start/end` and mirrored under rtl.
- **Changed:** Compose `StyleApplier.borderContentInset`, `PaddingApplier` → `absolutePadding`; SwiftUI `PhysicalInsets.swift`, used by
  the border inset, the overlay band, padding and the two background clips. `LogicalSides.forPadding` puts logical padding on its side.
- **Why padding too:** with borders alone, descendant-static-position-002 would move 1 px the wrong way.
- **Proof:** `PhysicalInsetsTest(s)`. iOS draws abspos-autopos-htb-rtl without the 10 px red strip, green at x 20.
- **Old pin changed:** `VerticalBlockStartChildTests` case 4, (55,45) → (65,45). It held the mirrored place; the reference has (65,45).
- **Right now, passing today with a wrong picture:** abspos-autopos-{htb,vlr,vrl}-rtl (green box covers all red), abs-pos-border-
  offset-003 (blue at (65,45) in case 4, on Android also (65,10) in case 5). descendant-static-position-002/-004 get closer.
- **Left:** a logical `border-inline-*` under rtl still sits on its ltr side in painter and band (only direction-upright-002, equal
  sides). iOS border-image outsets are still leading/trailing.

## U4-inherited-colour — commit 69cca489

- **Wrong:** in WPT capture a text leaf without its own colour was painted black on all three runtimes.
- **Changed:** `InheritedInk.withheld` (both natives), `PlaceholderContent` on web (`inherit`; the chain ends in the black of the WPT
  stage). The fixture stage is unchanged. Natives keep the default ink for `a`, `mark`, buttons and other controls: the browser
  colours those itself.
- **Old pins changed:** `ComponentRenderer.wptInk.test.tsx` (first test) and `wpt-white-canvas.test.mjs` (web ink) held the
  hard-coded `#000000`; they now hold `inherit` plus the black at the end of the chain.
- **Proof, web probe** of all 29 documents where a leaf inherits a non-black colour and of 30 more with links, dialogs or controls:
  none worse. absolute-tables-008 to -011 .9918 → 1; color-mix-nested .9873 → .9999; color-mix-003 .9912 → .9988;
  anchor-center-safe .9999 → 1; display-contents-fieldset-nested-legend .9997 → 1; available-size-002/-004/-005/-014 .9879 → .9881,
  -003/-013 .9831 → .9833. The 30 others are identical in score and wire.
- **Right pictures expected:** absolute-tables (no X marks), anchor-center-safe (dark blue text), available-size-002/-004 (plain green
  box, no digit). color-mix-003 on web is still wrong: grey, must be pale green, because `currentColor` of the body-root does not
  reach a sibling that declares its own colour.
- **Moves in the must-not-move list:** anchor-center-safe, available-size-001/-002: better. has-visited: unchanged (web measured,
  natives by the tag rule).

## U3-short-words — commit d79dbe7c

- **Changed:** `VerticalRunEdge` (both natives): a turned run in a box with a declared width stands at the right in `vertical-rl` and
  `sideways-rl`. WPT capture only. Intrinsic sizes unchanged. Upright runs (ch-units-vrl) are not touched.
- **Proof:** iOS draws the item of flex-gap-decorations-031 with its ink right of x 50 (was 4), also under rtl; `vertical-lr` stays.
- **Right pictures expected:** flex-gap-decorations-031 and -032, both natives.
- **Moves in the must-not-move list:** flex-gap-decorations-031: better. hyphens-vertical-001: the first box moves to the right as in
  the reference, but still breaks the word at another place (soft hyphens, lane L6 U6). It passes at .9685 / .9588, so watch it.

## U1-html-writing-mode — commit 3a48d487

- **Changed:** `root-inline-style.mjs` (new), called where `extract-fixture.mjs` builds the body-root; `writing-mode` joins
  `ROOT_INHERITED_TRIGGER_PROPS`. The pinned list in `extract-fixture.test.mjs` grew by that one entry.
- **Wire:** exactly 6 documents change, compared component by component on all 18 documents whose root sets a writing mode:
  img-intrinsic-size-contribution-001/-002 (root and grid) and dynamic-offset-vrl-001/-002, -rtl-001/-rtl-002 (container only).
- **Proof:** web .9623 → 1 on both image tests; the 4 dynamic-offset tests and the 8 contain-*-w-m tests are unchanged on web. iOS draws
  the grid 204 × 152 as the reference does (was 358 wide) and keeps the inset box in place.
- **Natives:** blue frame right, the orange frame stays 100 px high instead of 148 (simulated by the study at .9973).
  Android's hug comes from `blockFlowWidth`, read but not run.
- dynamic-offset-vrl-rtl-002 has a wrong mark position in all three pictures (y 80, reference 10); known before, not touched.

## U6-wrap-limit — commit afc2c3d7, a part of the unit

- **Built, iOS only:** `VerticalWrapLimit`: direct children of a box with a `max-height` (floor: `min-height`) wrap there. The word of
  available-size-011 reads PASS across instead of one tall column. Compose already wraps there. No pass predicted: the paragraph above
  wraps one word later than in the reference (font width).
- **Follow-up:** the limit wins over the height of the containing block, but a column of a vertical multicol box, a cell of a table
  with spans and a box lifted to the page set only the height. All three clear the limit now. A test counts that both are written in
  the same places, seen failing. No picture changes: no recorded document has vertical text in such a place, and two trial drawings
  of vertical text in a column were the same with and without it.
- **Dropped:** the red boxes of available-size-001, 003, 005, 012, 013, 014, 017, 018 stay on both natives. The text there carries an
  inline block, so the green box is placed by the block packer and never by the wrap limit. It needs a vertical line layout for text
  with inline children. The scroller clause of css-writing-modes-4 §7.3.1 waits for that too.
- On web 003, 005, 013 and 014 show red as well. The page is laid out by Chrome itself, so the wire or Chrome is the cause; not traced.

## Risks

- U2 and U5 on Android were not drawn. If 001/002 miss, look first at `turnsBackToLtr` and the `slotFor` call in the block-child loop.
- U4 changes ink in every recorded document with an inherited non-black colour; the list in `carriers.json` is complete by script.
- Neighbours in the same lines: L6 (vertical runs, tables, flex) in `VerticalRotatedRunLayout.swift` and `VerticalFlowStart`.

## For the next wave

- Vertical lines with inline children (available-size, 8 cells per native, all false passes today).
- `currentColor` of the body-root for siblings with their own colour (color-mix-currentcolor-003).
- Logical `border-inline-*` under rtl; link colours on the natives (has-visited).
- The orange frame of img-intrinsic-size-contribution: grid items should stretch to the row height in a vertical grid.

STATUS: COMPLETE
