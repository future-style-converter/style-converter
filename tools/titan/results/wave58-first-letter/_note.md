TREE: $LAB/trees/L11-first-letter

# Lane L11 — first letter, first line, clamped text (backlog 58.24)

Branch `wave58/L11-first-letter`, one commit per unit. Numbers "a -> b" are pixels unlike the reference in the
picture labs (`droid.sh`, `mac.sh`), before -> after. Every picture named "seen" was opened beside its reference.

## U1 web-clamp-box
- Wrong: block-ellipsis-007/008/009 on web show the line behind the clamped one and no "…". The extractor writes
  `display: block` and `overflow: visible` on pages it measures; both overwrote the `-webkit-box` the clamp needs.
- Changed: `runtimes/web/src/engine/typography/LineClampApplier.ts` `keepClampBox`, called last in `StyleBuilder.ts`.
- Proof: `LineClampBlockBox.test.ts` seen failing with the call removed; whole web suite 110 files, 1455 tests pass,
  tsc clean; web probe: 007, 008, 009 ssim 1 (with U2), pictures seen.

## U2 clamped-height
- Wrong: the measured height of those pages counted the lines the clamp hides (50 px for one line).
- Changed: `tools/titan/clamped-height.mjs` `dropClampedHeights`, one call in `first-fragment-bake.mjs`.
- Proof: `clamped-height.test.mjs` (3) and the bake tests: 33 pass. Wire changes for 007, 008, 009 only.

## U3 current-color-layers (natives)
- Wrong: currentcolor-003: `currentcolor` inside box-shadow, text-shadow, drop-shadow() and gradients stayed
  unresolved and drew grey (iOS) or black.
- Changed: `color/CurrentColorLayers.kt` / `.swift`; one call each in the ComponentRenderers. Acts outside WPT too.
- Proof: android 18690 -> 3628, ios 27442 -> 8352 (before U11), both seen.

## U4 clamp-cut (natives)
- Wrong: a `line-clamp` was a height cap only; no "…" where the lines come from newlines, breaks, blocks, first-letter
  elements, and the line behind was still drawn (002 and 009 on iOS).
- Changed: `typography/inline/ClampCut`, `ClampLines`, `ClampReads` (+ `ClampRebuild.swift`), both twins: where the
  document proves its lines the content ends behind line N with "…" and the clamp is gone; else the cap stays, logged.
- Proof: android pictures 001-029 and line-clamp-001 to -007 seen, every one right or better (013 2010 -> 1026,
  012 1528 -> 826, 003 803 -> 367, 009 1062 -> 249 with U8, 016 1121 -> 674, 031 2085 -> 2025, 032 6883 -> 5938). ios seen: 007/008 642 -> 302, 009 1056 -> 498, 012 1325 -> 600,
  013/014/015/017 2002 -> 778, 025 2370 -> 1917, 031 1735 -> 1566, 002 501 -> 230,
  003 993 -> 789; 022, 027 and line-clamp-005 to -007 now have their "…".
- 016: the first version put "…" on line 2; fixed (`End.alone`).

## U5 lone-inline-box (natives)
- Wrong: an inline element alone on its line was painted as high as the line-height and its borders added to the line.
- Changed: `typography/inline/LoneInlineBox.kt` / `.swift`.
- Proof: android first-line-line-height-001 26601 -> 7477 (with U6), currentcolor-003 above; both seen. ios
  first-line-line-height-001 23360 -> 8237 (with U6) and currentcolor-003 seen.

## U6 exact-fit (natives)
- Wrong: 45 characters did not fit a 45ch box (433.4766 px in 433.469), so one line too many.
- Changed: `RoundedWidthLine.kt` `monospaceLines`; `layoutUnit` (1/64 px) in the iOS greedy break.
- Proof: android as in U5: same words per line as the reference, seen.

## U7 one-pixel-picture (natives)
- Wrong: first-letter-background-image(-dynamic): the lime box behind the letter was missing.
- Changed: `OnePixelPicture.kt` / `.swift`, read by `InlineSpanRing`. A repeated 1x1 picture is one colour.
  The two `FirstFragmentFold` tests pinned the loss (`["background-image"]`); updated and renamed.
- Proof: android 274 -> 99, ios 270 -> 87, seen.

## U8 bigger-word (natives)
- Wrong: a 24 px word in a 16 px line of line-height 1.25 kept the line 20 px high; the lines stood 4-5 px too high.
- Changed: `ShiftedSpanLineGrowth.kt` / `.swift` now also counts members of another font size (CSS 2.1 §10.8.1).
  `nothing grows without…` pinned "unshifted = never" with a member of another size; it now also drops the size.
- Proof: android 007/008 683 -> 140, 009 1062 -> 249, seen; 004 to 006 see U13. ios 004 1721 -> 1333, 005/006 1780 -> 1386, 007/008 642 -> 302, seen.
- Reach: script over all sections, only block-ellipsis-004 to -009 have such a member in an Inter line.

## U9 break-inside-element (natives)
- block-ellipsis-004: `<span>Line 3<br>Line 4</span>` as line 3 is cut inside the element. ios and android seen.

## U10 continue-collapse (web, ios, android)
- Wrong: continue-001 shows lines 4 and 5 (web, ios) or lines 2 to 4 (android).
- Changed: `collapsedLines` in `ClampReads` (natives), `collapseAtMaxHeight` in `LineClampApplier.ts`. Only a
  `max-height` of whole lines on a leaf.
- Proof: web test seen failing with the rule removed; web probe ssim 1, seen; ios 1501 -> 1116 and
  android 1433 -> 1323, seen.

## U11 outline-no-shadow (ios)
- Wrong: currentcolor-003: SwiftUI's shadow also saw the outline, so the box-shadow was 10 px too high and wide.
- Changed: `StyleBuilder.swift`: with an outline the drawn silhouette is used.

- Proof: ios currentcolor-003 8352 -> 1297, seen: same boxes as the reference.

## U12 ogham-space (natives)
- block-ellipsis-030 on Android drew U+1680 between "123" and "…". One condition in `ClampCut.kt` / `.swift`.
- Proof: ios picture unchanged and right. The Kotlin line was NOT COMPILED: it came after the last Android build.

## U13 android-clamp-details (android) — NOT COMPILED, NOT SEEN
The last Android pictures (U1 to U11) showed two defects of this lane; fixed after the last build:
- 004/005/006: the uppermost row of the bigger "Line 3" was drawn 5 px above the rest, in the band of line 2.
  `ShiftedSpanLineGrowth.layout` now leaves a paragraph of several lines alone when no member is raised or lowered: the
  picture goes back to the one before U8 (whole word, 4-5 px too high, with "…"). A better way for later: `cut` should
  know whether the line above has descenders.
- 032, second box: the clamped line stood at the left instead of the right. A `ch` width did not count as definite, so
  the text did not fill its box. One condition at `textModifier` in `ComponentRenderer.kt`; this page is its only carrier.
Draw these four stems first on the joined tree.

## iOS, all documents
`mac.sh ... ALL` with U1 to U12: 62 pictures differ from the unchanged code. 25 are the carriers of this lane, all right
or better, seen. 35 (box-sizing-007 to -025, grid-abspos-staticpos-*-img, abspos-016, boundary-shaping,
img-intrinsic-size-contribution) lack their images or fonts, because the snapshot used for the run has no `tools/wpt`
("ASSET MISSING" in the log); they say nothing about this lane. The last two, clip-path-borderBox-1e and
-contentBox-1e, moved by a hair (32 and 89 pixels unlike the reference before and after); no unit touches them.
So U6 (1/64 px in the greedy break) moves no other iOS picture except those 35, which were not judged.

## Dropped
- `&quot;` inside `url()`: the only page with it is filter-effects/blur-text, which is not in the measured set.
- `inline list-item` on ordinary pages: no measured page needs it.
- first-letter-004: the reference shows a "no glyph" box that the native fonts do not have.
- Blue border around line 3 of block-ellipsis-004/005/006 on the natives: a member's border is lane L10's subject.
- block-ellipsis-032, third box: the natives cannot justify the last line of a text.

## Cells that should pass now
css-color/currentcolor-003 ios + android; css-pseudo/first-line-line-height-001 ios + android. Perhaps
css-overflow/line-clamp/block-ellipsis-032.tentative android (0.9453 before; the red is gone).
Not scored: no device run in this lane, only pixel counts and pictures.

## Unrun tests
Written against real corpus documents (`FirstLetterLaneDocs`), not run after the last edits; `heavy.sh` refused them.
An earlier Kotlin run of the lane (before the edits of U4's last cases, U8, U9, U10) was green: 250 tests, 0 failures.

| class | one-line change that must make it fail |
|---|---|
| Kotlin `ClampCutTest`, Swift `ClampCutTests` | `ClampCut.resolve` returns `component` (`nil`) at once |
| … case `continue collapse …` | `ClampReads.collapsedLines` returns null / nil |
| … case `line N may end at a break inside …` | refuse a kid with children again in `inlineChild` |
| Kotlin `LoneInlineBoxTest`, Swift `LoneInlineBoxTests` | `LoneInlineBox.resolve` returns `parent` (`nil`) at once |
| Kotlin `CurrentColorLayersTest`, Swift `CurrentColorLayersTests` | `resolve` / `resolved` returns its input |
| Kotlin `FirstFragmentFoldTest`, Swift `FirstFragmentFoldTests` | `OnePixelPicture.ink` returns null / nil |
| Kotlin `RoundedWidthMonoLinesTest` | `RoundedWidthLine.monospaceLines` returns null |
| Kotlin `ShiftedSpanLineGrowthTest`, Swift `ShiftedSpanLineGrowthTests` | skip members without a shift again |
| Swift `BoxShadowTransparentBoxTests` `testAnOutlineCastsNoBoxShadow` | drop the `inChainOutline` condition in `StyleBuilder` |

## Fixture baselines that may move
U3 (currentcolor in a shadow or gradient), U7 (a 1x1 picture behind a word), U11 (`FormInput`, `PW_Borders_Images_02`:
box-shadow with outline, iOS). U8 where a folded line holds a word of another size. All other units act in WPT capture.

## Next wave
- L31 (clamp-ellipsis) works on the same subject one step later (`ClampedRunLines`, `ClampHandoff`, `UnbrokenMembers`).
  ClampCut runs first and removes `LineClamp` where it can prove the lines; the rest reaches L31's code untouched. Where
  both could act the result is the same line, but look at 012, 013, 026, 027, 031 on the joined tree.
- Not done: android kerning at a coloured letter; a max-height that is not a whole number of lines under
  `continue: collapse`.
STATUS: PARTIAL — U13 and the Kotlin half of U12 are neither compiled nor seen; native unit tests unrun
