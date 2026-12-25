# Wave 56 miner — requeued work (BACKLOG 0(f)-(m))

Read-only pass, 2026-12-25. Scores: `cells-wave55-final.tsv`. Pictures: `runs/wave55-final`, ref | web | iOS | Android.
Patch checks: `git apply --check` on today's tree (tree left clean).

## Dropped (no flips, done, or parked)
- 0(h) delete `headingStandsDown`: still live (`ComponentRenderer.kt:1161`); only after seam 3 re-lands. No cells.
- 0(i) pin gaps, 0(n) stale text, 0(m) fixture seeding: no cells.
- 0(j) counter-suffix row 1, autopos `*-rtl` residue, paint-order DEGENERATE rows: all pass already.
- `block-ellipsis-032` android: missed by w50 B9 and w52 L9; no new idea.
- `currentcolor-003` (needs `::first-line`), `s-11-1-1b-005` natives (missing black square even with the margin), hyphenate 005 (kashida) and 002 web/android (missed w54): no cheap idea.
- `text-decoration-inset-011`: ios 0.70; the heading face alone will not cross (RTL, coloured underlines missing).

## Candidates, best first

### 1. `&pound;` not decoded, `::first-letter` dropped — `first-letter-005` x3
Picture: all three print literal `(&pound;)`; no green first letters.
Cause: `tools/titan/extract-fixture.mjs` `NAMED_CHARACTER_REFS` (line 3268) lacks `pound`; `SUPPORTED_PSEUDO_ELEMENTS` lacks `first-letter`.
New idea (vs the "L-size extractor seam" decline): for a colour-only `::first-letter` rule on a plain-text block, emit a coloured inline run child (`meta.runs`), punctuation included ("(£)").
The one-line `pound` fix is independent; it is the only `&name;` leftover in the corpus.
Risk: passing `::first-letter` tests would change wire if the gate is loose; require colour-only + plain text.

### 2. View-transition bake bails on a window wider than the viewport — `column-span-during-transition-doesnt-skip` x3 (0.9453)
Picture: ref has a pink area under the green block, inside white 16px margins; all three captures show white.
Cause: `tools/titan/view-transition-bake.mjs:2314` "isolation window 500x200 exceeds the 358x568 viewport" (extract.log); only test in the run with that bail.
Fix idea: clip the window to the viewport so the full bake runs, and emit the `::view-transition` backdrop as a viewport-sized box. NOT a body-root stamp: that would paint the pad pink, and the ref pad is white (ring non-uniform, wave-52 L1).
History: w52 lost these three when refs were re-frozen; never briefed since (0(ad)).

### 3. Re-land UA margin + face on out-of-flow headings — `inset-005/006/014` natives (0(g))
Picture: natives draw the absolute `<h1>` at 16px regular; ref 32px bold.
Cause: nested out-of-flow box gets no UA margin, folded heading face held.
Patches: U1-android OK, U1-ios OK, U2-ios OK, seam-1/2 OK; U2-android, seam-3, seam-4 need a re-cut.
014 flipped on both at wave55-pre (0.9936 / 0.9867). 005/006 sat at 0.93 with the heading 5px high. 5px = 21.44 - 16, consistent with one 16px margin being lost or collapsed; NOT proven, needs a one-section device probe. 005/006 android also need Compose abspos shrink-to-fit (0(k) L4).
Prior: held w54, reverted w55. Re-pin face reads before claiming 014.

### 4. SwiftUI out-of-flow overlay is leading-aligned under RTL — `dir-style-02a` ios (0(k) L3 R7)
Picture: iOS rows 6 and 9 right-aligned at x236; ref left.
Cause: `ComponentRenderer.swift` ~1295 and ~1325, `ZStack(alignment: .topLeading)` under inherited RTL layoutDirection. Twin of Compose `PositionedParentRtlOrigin`.
Also makes `bidi-tab-001` and `dynamic-offset-rtl-001` ios faithful (pass today). Seam file.

### 5. NB-ios line box with a hyphen-less guard — `hyphenate-character-004` ios (0(f))
`unit-NB-ios.patch`, `seam-1.patch`, `seam-1b.patch` apply; `-b` contingency does not (ignore).
New idea required: skip the rounded box when a break carries no hyphen glyph, so `-002` ios (0.9534) stays; `-002` gating in a device probe.
Only 004 flips (001/003 already pass). Reverted w55; `text-decoration-dotted-001/002` ios also rode it but stay far below.

### 6. Form control ignores the stretched abspos box — `semi-replaced-stretch-button` ios/android
Picture: button stays intrinsic at top-left; ref fills the box, label centred. Android's outline already stretches.
Cause: `UAWidgetView(spec:)` (`ComponentRenderer.swift` ~3274; `UAWidgetsResolve`) paints intrinsic geometry though `AbsposInsetStretch` sized the box; Compose `widgets/UAWidgets*.kt` likewise.
`-input` / `-other` (0.45) also need root inline-block rows plus many widget kinds: not counted.

### 7. `abs-pos-border-offset-003` natives (0.93)
Picture: blue boxes at wrong static positions in vertical-rl containers (ref offsets vary; Android nearly centres all).
Cause: natives have no vertical block flow for the static position. Medium.

### 8. `abs-pos-border-offset-001/002` natives (0.34-0.45)
Picture: float boxes stack one per row (ref 6-7 per row) and inner static positions wrong.
w54 replay: rows alone reaches 0.84-0.91. Needs root float packing AND writing-mode static position. Large; expect 0.
