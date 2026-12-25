# Wave 56 miner: queue-b (docs/BACKLOG.md lines 2588-3847, ranked queue 3 to 12)

Read-only. Scores: `cells-wave55-final.tsv`. Pictures: wave55-final against the frozen refs. Nothing was run or simulated,
so "likely" is judgement. C = `runtimes/compose/src/main/java/com/styleconverter/runtime`,
S = `runtimes/swiftui/Sources/StyleConverterRuntime`, EX = `tools/titan/extract-fixture.mjs`.

## Dropped (done, parked, no flips, or walls)
- 3a `<br clear>`: `wave50-B6/br-clear-fold.patch` passes `git apply --check`, but BACKLOG says never apply it alone, and it gains 0 cells.
- 3b paint half fixed. 4c `block-ellipsis-032` android .9452: missed by w50 and w52, no new idea. 4d, 5a, 5h, 7 (except 006), 9(b)(f)(g): no failing cell left or done.
- 5g: `wave50-B7/table-duplicate-text.patch` no longer applies (its test file already exists) and adds 0 cells. `contain-content-004` natives still fail (abspos containing block, large).
- 5d `fallbacks005`, `at-color-profile-001`: recorded walls. 7(e2) `flex-gap-decorations-006`: declined (27 passing cells exposed).
- 6, 8, 9 rest, 10: device reads, decisions or corpus-less work.
- 4a, 4b, 11(a) counter-004 / counter-list-item / underline inset: see `mine-pseudo-lists-counters.md`, `mine-text-decor.md`, `mine-requeued.md`.
- 11(h)C shadow DOM: confirmed by picture (whole content missing), owned by `mine-pseudo-lists-counters.md` #5.
  `selectors/invalidation/nth-child(-of)-in-shadow-root` (6 cells, .970-.975) and `css-cascade/scope-part` (3 cells) show the same blank.

## Candidates found only here

### A. Collapse plan bails on any nested container, so a nested `<p>` loses its UA margin
- Picture: `scope-implicit-005-print` natives: square right, text 20px high and no gap. 006 natives same, plus red.
- Cause: `C/core/renderer/ComponentRenderer.kt` `blockCollapsePlanFor` B10/B11 (`isNestedHoistChainChild`) returns null for the whole
  container when a sibling `div` has children, even if that chain carries no margin. Twin `S` `MarginCollapsePlanner.swift`.
  (Read from the code and the IR shape `[p, div>template>div]`; not executed.)
- Fix: bail only when the nested edge chain actually carries a non-zero margin.
- Cells: scope-implicit-005-print ios .9065 android .9076 (likely 2). 006 natives need this and B.
- Risk: every container that bails today changes; census with the pin tables (S1-S12) before shipping. Prior: none.

### B. Shadow-root `<style>` collected as a document sheet
- `EX` `extractInlineStyle` matches every `<style>`, including those inside `<template shadowrootmode>`. `scope-implicit-006-print`
  paints red on all three.
- Cells: 006 web 1.0000 (veto) likely 1; ios/android only with A (likely 2 more). 005 needs its template sheet, so scope it to the template
  subtree rather than dropping it.
- Risk: BACKLOG 5(j): 13 carriers, 7 passing web cells. Prior: 5(j), never built (w52 L1 nit).

### C. `attr-style-sharing`: inline spans boxed as blocks, and a stray `</div>` ends the document
- -1/-3 natives: green background spans 358px; reference and web hug the word. The span roots carry only `BackgroundColor`
  (-1/-3 IR). Fix: shrink-to-fit a text-bearing inline-tag root (`C/layout/position/AtomicInlineShrinkToFit.kt`, harness
  `ComposedRootInlineFlow.kt`, iOS twins). -1 also wants both spans on one line.
- -2 all three: second line and green background missing. Source `<span>green</div></div>`: `EX` `walkChildren` line 1792
  `if (html.startsWith('</', i)) break;` ends the walk on the stray `</div>`, and the span's text went to the parent.
- Cells: -1 ios .9445 android .9447, -3 ios .9515 android .9513 (likely 3); -2 web .9859 (likely 1), natives .9857 (need both).
- Do not skip every stray end tag: `mine-text-css2.md` #5 warns `discard-multicol-003` depends on a stray `</p>`.
- Risk: BACKLOG T8 counts 9 passing carriers. Prior: named T8 (wave 52), never staffed.

### D. Natives stretch an abspos `display: table` with `top:0; bottom:0; margin:auto`
- `position-absolute-center-007`: reference 100x100, natives 100x200 over the text.
- Cause: `AbsposInsetStretch` (`C/layout/position/`, `S/StyleEngine/layout/position/`) S5 only caps a table at the containing block;
  it still stretches. Fix: no block-axis stretch for a table box with both block margins auto.
- Cells: ios .9451 android .9445 (likely 2). Risk: absolute-tables-008..016 pass and use S5. Prior: named T11, never staffed.

## Candidates also in other briefs (count once)

| item | cells | likely | also in | what I checked |
|---|---|---|---|---|
| E powerless-hue: labels misplaced, gradients already right | 8 | 4 | images #4, #7 | natives drop PERCENT in `translateX()` (`TransformExtractor.kt` `extractTranslateXFunction`, `TransformsExtractor.swift` `lenPx`); only 4 failing docs carry it. BACKLOG 5(e) "polar interpolation" is wrong for these |
| F anonymous table fixup | 5 | 4 | tables #9 | pictures: two boxes side by side or stacked; over 20 passing docs have loose table parts, so gate narrowly |
| G web `::marker {content:none}` paints an empty box | 2 | 2 | queue-a #1, pseudo #7 | `PseudoNodeRenderer.ts`; only these 2 docs carry `none` |
| H web `aspect-ratio: auto 10/1` loses `auto` | 1 | 1 | queue-a #4, tables #5 | `AspectRatioValue.ts` + `SizeApplier.ts`; the only img carrier |
| I web grey 3D borders for `currentColor` | 1 | 1 | filter #9a | Chromium paints the keyword grey on inset/outset/ridge/groove; emit `color-mix(in srgb, currentColor 100%, transparent)` or the element's colour (untried) |
| J web `colspan` not on the wire | 1 | 1 | tables #2 | IR `td` has no attrs; schema `attrs` enum must grow. Natives pass at a wrong 110px width |
| K web `continue: discard` | 1 | 1 | text-css2 #14 | web paints "Spanner 1"; natives already discard |
