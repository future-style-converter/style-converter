# Wave 56 miner — BACKLOG first PRs and ranked queue 0 to 2 (lines 1154-2587)

Read-only pass, 2026-12-25. Scores: `cells-wave55-final.tsv`. Pictures: `runs/wave55-final`, ref | web | iOS | Android.
No item kept here has a saved patch, so there was nothing to `git apply --check`.

## Dropped (done, parked, no flips, or another miner's)
- First PR (A) done. (B) web `width: fit-content` still there (`ComponentRenderer.tsx:599`): moves baselines, no failing corpus cell named. (C) ledger: gate action only.
- 0(a), 0(b), 0(d), 0(e), 0(l), 0(n), 0(z), 0(ac), 1(d) `input-range-zero`, 2(d), 2(f): done. 0(aa), 0(ab), 0(c'), 0(f), 0(h), 0(i), 2(g): no cells.
- 0(c) preserve-3d: passing, fragile. 0(b') block-container republish: correctness only.
  `block-in-inline-001..003` ios is NOT that: the 25px column width is right; the natives lack multicol fragmentation (Android "passes" half red).
- 1(a) passing (degenerate). 1(b) `direction-upright-002`, 1(c) `inset-025`: large, expect 0. 1(d) `ch-units-vrl-*`: writing-modes miner.
- 0(g), 0(j), 0(k), 0(ad): in `mine-requeued.md`. 2(b) counter-004, 2(c5) name-case, 2(e) cssom: in `mine-pseudo-lists-counters.md`.

## Candidates, best first

### 1. Web paints `::marker { content: none }` as an empty box — `counter-reset-reversed-list-item(-start)` web (0.9380)
Picture: ref and natives put the prose at y42 and "7" at (16,78); web has them at y62 and (24,118). Two extra 20px lines plus 8px (the marker span's 0.5em margin).
Cause: `runtimes/web/src/renderer/NodeRenderer.ts` `markerNode` renders `renderPseudoNode` for any bag; `PseudoNodeRenderer.ts` makes it `inline-block`.
Fix: no node when content is `none`. Likely 2/2, high, small.
Risk: only these two tests carry a `content: none` marker bag. Same as `mine-pseudo-lists-counters.md` #7; count once.

### 2. String markers ignored — `first-letter-skip-marker` x3 (0.964-0.966)
Veto is `coverageRatioFailed` (ink 0.39-0.44% vs ref 0.99%): the "::marker " strings are missing; all draw "1." and bullets.
Cause: wire `ListStyleType` data is the bare string `::marker ` (web `ListStyleTypeExtractor` emits it unquoted, invalid CSS); `::marker { content: '...' }` gets no text; `tools/titan/counter-style-bake.mjs` stamps no `_markerText` for either.
Fix: quote in web; stamp string markers in the bake. Likely 3/3, medium (green first letters stay wrong). Same as pseudo #8; count once.

### 3. Natives do not size an out-of-flow aspect-ratio box — `css-sizing/aspect-ratio/abspos-007, 008, 009, 014` (0(l') residue; in no other brief)
Pictures: 007 natives blank; 008 android 358x390 (iOS 45x100, passes degenerate); 009 ios 358x100; 014 ios blank, android 358x390. Ref 100x100.
Cause: both hand the ratio to the toolkit modifier (Compose `SizingApplier.kt` `aspectRatio(...)`, iOS `SizeApplier.swift` `.aspectRatio(.fit)`), which ignores shrink-to-fit content width (007) and `max-height` transfer (008, 014). iOS `RatioInlineSize.determinesInlineSize` excludes percent heights on purpose (009). How `max-height: 100%` resolves was not traced.
Fix: one ratio rule for abspos boxes with auto width: width = used (clamped) height x ratio, else content width.
Cells: 007 ios/android (0.953), 008 android, 009 ios, 014 ios/android. Likely 4 of 6, medium.
Risk: `abspos-001..021` pass today on the same path (012/013/021 only at 0.95-0.97).

### 4. Web drops the `auto` of `aspect-ratio: auto 10/1` — `abspos-016` web (0.9043)
Picture: 358x100 bar; ref and natives 100x100 (green `<img>`, natural ratio 1:1).
Cause: `runtimes/web/src/engine/sizing/AspectRatioValue.ts` turns `{auto:true,w,h}` into the plain ratio (its own comment says so).
Fix: emit `auto 10 / 1`. Likely 1/1, high, small. Queued at wave 54, never tried.

### 5. Native disc/square marker geometry — `change-list-style-type-001` ios 0.851 / android 0.930
Picture: inside-marker text starts at x75, ref 78; outside marker about 3px left. iOS also drifts 1px on each outside bulleted row.
Likely 1 of 2, low-medium; every passing native bullet list is at risk. Same as pseudo #9.

## Note
`counter-list-item` natives (0.785): the UA list margins are missing and whitespace runs between `<ol>`s paint a blank line; text is also 1-2px high, so a flip is doubtful. Already pseudo #13.
