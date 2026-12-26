TREE: $LAB/trees/L10-inline-members

# Wave 58, lane L10-inline-members

Branch `wave58/L10-inline-members`, base fcdb0e87 (campaign/wave58).

| unit | commit | cells expected to flip | pictures made right |
|---|---|---|---|
| U1-member-boxes | 4ab34605 | none (all are false passes today) | boundary-shaping-003, -004, -005 ios+android; -008 ios+android (after the corrections); -002 android only (ios keeps its old three-line picture, see Corrections); text-decoration-decorating-box-001 ios+android |
| U2-wrapper-chains | ec17dbc6 | none | boundary-shaping-006, -007 ios+android |
| U3-ios-length-growth | dropped (unseen) | - | - |

Natives only. No wire, extractor, converter or web change; no schema change.

## What was seen (real pictures, rule 7)

- Android, `droid.sh` on the lab emulator, 16 stems, sheet `android-sheet.png` in this folder (reference | before | after), opened and read. Pixels unlike the reference, before -> after:
  boundary-shaping-002 1336 -> 735, -003 1012 -> 359, -004 999 -> 359, -005 695 -> 359, -006 1323 -> 432, -007 1025 -> 366, -008 1025 -> 629, text-decoration-decorating-box-001 409 -> 122, block-ellipsis-005 and -006 1391 -> 1280.
  Unchanged, byte for byte: block-ellipsis-004, line-clamp-007, nth-child-of-has, backdrop-filter-inline-positioning, display-contents-flex-001, all-prop-001.
- iOS, `mac.sh ALL` (1435 documents drawn with U1+U2): 13 pictures differ from the base replay, 10 clearly, and those 10 are exactly the Android list above (`mac-replay-changed.txt`). The other three (backdrop-filter-border-radius-change 55 px, backdrop-filter-clip-radius-zoom 2 px, nth-child-of-attr-largedom 14 px, "0 clearly") have no line member this lane touches (not in `blast-scan.txt`): replay noise.
  Sheet `ios-sheet-u1u2.png`, opened and read. Pixels unlike the reference: -002 1349 -> 1279, -003 974 -> 295, -004 976 -> 276, -005 664 -> 276, -006 1333 -> 975, -007 987 -> 299, -008 987 -> 665, decorating-box-001 387 -> 96, block-ellipsis-005/-006 1780 -> 1587, block-ellipsis-004 unchanged.
- In every target the word is on one line now, with the gap, the raised letter or the ligature where the reference has it. block-ellipsis-005/-006 (passing) gain the left bar of the member's 2px border and its width on both natives, and the right bar on iOS only (on Android the clamp cuts the text before the trailing strip); the top and bottom of that ring are still not painted (stated loss, as before).

## U1-member-boxes (58.20, and 58.25 text-decoration-decorating-box-001)

- Wrong: `InlineRunFold.fold` / `InlineRunFlow.fold` refused a member with `MarginRight`, `PaddingLeft`, `VerticalAlign` or `UnicodeBidi` (`member-prop:<type>` from `InlineSpanRing.admit`), so the host stacked "of", "f", "ice". A transparent 10px border (-005) folded but lost its width. decorating-box-001: the `<u>` holds a span with `vertical-align: -10px`, refused the same way, so "def" stood on a row of its own.
- Changed (twins, same decisions):
  - `MemberSideSpace.kt/.swift` (new): left/right margin, border, padding -> strips before/after the member (`of`). Top/bottom margin inert (CSS 2.1 §8.3); top/bottom padding admitted only on a box that paints nothing; negative, %, em refuse by name; a right-to-left host refuses (`member-spacing-rtl`). Compose draws a strip as an inline atom (`atom`), SwiftUI as a kerned no-break space in the `Text` concatenation (`text`).
  - `MemberVerticalAlign.kt/.swift` (new): baseline / super / sub / px and em lengths; `InlineSpanRing.VerticalShift` gains `lengthPx`, `lengthEm`; `shiftPx` and `composeNested` read them. top, bottom, middle, text-top, text-bottom and % still refuse.
  - `MemberBidi.kt/.swift` (new): `normal`, `embed`, `isolate` fold when the merged line has no right-to-left character or bidi control and the host is not rtl; overrides and plaintext refuse.
  - `InlineSpanRing.admit(..., foldOwned)`: the new arms; `InlineRunFold.fold` -> `foldPass` (two passes), `InlineRunFlow.fold` -> `foldPass`; three lines in `ComponentRenderer.swift` (`styledSpanText` writes the strips). `ComponentRenderer.kt` is untouched (atoms already ride its seam).
- Kept as it was, on purpose: a member with pieces of its own (nested runs) keeps its border a stated loss and refuses margin/padding (`member-spacing-nested`) — block-ellipsis-004 is that shape and is unchanged. A line with strips AND member decoration lines refuses (`member-spacing-with-lines`); if the strips were only borders the second pass folds it without them, as before the wave.
- Proof: Compose `MemberBoxFoldTest` 7/7, `InlineRunFoldTest` 45/45, `InlineSpanContentTest` 7/7, `InertMemberSubtreeTest` 3/3, `ShiftedSpanLineGrowthTest` 8/8 (one gradle run, 02:43, on the code as committed plus three throwaway lines since removed). Pictures above.
- Risks: (1) SwiftUI measures wrap width and decoration x-ranges without the strips; a folded line with strips that also has a HOST underline, or that wraps exactly at its width, is off by the strips' width. No corpus picture has that. (2) The SwiftUI strip is a U+00A0 at 0.01pt with a kern; seen right at 10px in four pictures, not at other sizes. (3) `unicode-bidi: normal` on a member no longer refuses: 97 members in the corpus carry it, no other picture moved in the mac ALL replay (iOS; Android not swept without the lane's code).

## U2-wrapper-chains (58.20)

- Wrong: `<span><span><span style="vertical-align:super"><span>f</span></span></span></span>` is four boxes deep; the fold knew one level (`member-has-children`).
- Changed: `MemberChain.kt/.swift` (new, `unwrap`), one call site in each fold. A text-less, runs-less, single-child span/time/data wrapper chain becomes its innermost box with all declarations; side margin/padding add up; any other type at two levels refuses (`member-chain-repeat:<type>`); painted box + space at two levels refuses. An all-empty chain is left to `InertMemberSubtree` (nth-child-of-has unchanged, seen).
- Proof: pictures above (-006, -007 on both natives). Its unit tests compiled on both platforms and are unrun (below).

## U3-ios-length-growth

DROPPED, never seen. On iOS boundary-shaping-002 is one line now ("of ice" with the gap), but the letter raised by 1em is cut off at the top: the label only grows a line for shifted members when the face is the bundled Inter (`ComponentRenderer.swift`, `lineGrowth`, wave 56 L18), and this page uses a document font. Android grows the line (seen). The candidate fix (grow for a declared length in any face; 13 lines, `u3-ios-length-growth.patch` in this folder) waited 35 minutes in the xcode queue and was not drawn before the deadline, so it is not committed. The iOS picture of -002 is still better than before (1349 -> 1279 pixels unlike the reference, one line instead of three) and still wrong.

## Unrun tests (rule 20)

| class | platform | state | one-line change that must make it fail |
|---|---|---|---|
| `MemberBoxFoldTest` | Compose | RUN, 8/8 pass; seen failing (Corrections) | in `InlineRunFold.foldPass` pass `foldOwned = false` to `InlineSpanRing.admit` (5 of 7 must fail); or make the `"VerticalAlign"` arm return `Refused` (the raised-letter test) |
| `MemberChainTest` | Compose | RUN, 5/5 pass; seen failing (Corrections) | `MemberChain.unwrap`: `return Result.Same` first (3 of 4 must fail) |
| `MemberBoxFoldTests` | SwiftUI | RUN, 6/6 pass; not seen failing | `InlineRunFlow.classify`: `foldOwned: false` (4 of 6 must fail: the two strip tests, the isolate test and the refusal test; the length test and the rtl-border test do not read `foldOwned`). For the length test: make the `"VerticalAlign"` case of `InlineSpanRing.admit` return `.refused`. For the rtl-border test: `let strips = borders` in `MemberSideSpace.of` |
| `MemberChainTests` | SwiftUI | RUN, 5/5 pass; not seen failing | `MemberChain.unwrap`: `return .same` first (all 5 must fail); `crossLevel` returning nil makes the cross-level test fail |

The Compose on/off run was queued and refused by the queue (rule 20 came in between); no test of this lane was seen failing.

## Blast radius (rule 10)

- `blast-scan.py` over all 1435 wave57-final documents: 25 documents have a runs host with a member the new rules could touch (`blast-scan.txt`). 
- Of those, 10 pictures change: the mac ALL replay (all 1435 documents) lists exactly these 10 as clearly changed, and the 16 Android pictures drawn agree (10 changed, 6 at-risk ones byte-identical). `compose-fold-outcomes.txt` is the Compose fold of every runs host WITH the lane's code; the same list without it was not produced (the queue refused the run), so for Android the 9 superset documents that were not drawn rest on the twin rule and on the mac replay. They are refused for older reasons (tag-less block members, `bdo`, `BackdropFilter`, nested members, out-of-flow members).
- `carriers.json` lists them per unit. No web, no wire.
- Fixture baselines under tools/visual/baseline: none expected to move (no fixture was replayed; the rules only fire on members with margin, padding, side borders, vertical-align or unicode-bidi inside a runs host).

## Dropped / not built

- filter-effects/backdrop-filter-inline-positioning (58.35): traced, not built. The boxes are single inline spans with `padding: 50px`, a 1px border and `backdrop-filter`, alone in their block (no runs host, so no fold is involved) or beside "AB". Right needs an inline box whose vertical padding and border paint outside the line without taking height, plus the backdrop filter on that box: renderer work in both ComponentRenderers, not a fold rule. The fold still refuses it (`BackdropFilter`), picture unchanged on both natives.
- filter-effects/backdrop-filter-backdrop-root-clip-path-2 (58.35): traced, not built. A text-less `display: inline` box with `padding: 100px`, `position: relative` and `clip-path` holding an absolute child; no text and no runs. Same missing piece: an empty padded inline box (200 wide, painted 200 + line high, one line of layout height).
- boundary-shaping-005 "also open" of 58.20: fixed by U1 (the border strip). boundary-shaping-010, display-contents-before-after-003, display-contents-td-001, dynamic-pseudo-insertion-001: extractor items, not touched.

## What the next wave needs

- The padded inline box as a renderer primitive (the two backdrop-filter tests above; also the top/bottom ring of bordered members, block-ellipsis-004/-005/-006).
- SwiftUI: strips inside the wrap measure and the decoration overlay's x-ranges.
- `vertical-align: top/bottom/middle` (67 + 10 + 1 members in the corpus still refuse), strips in right-to-left lines, strips on members with nested pieces.
- boundary-shaping-002 on iOS: apply and LOOK at `u3-ios-length-growth.patch` (mac.sh on -002, decorating-box-001 and the sup/sub passers).
- boundary-shaping-008 is one word now but keeps the most unlike pixels of the set (629 / 665); not traced, probably the ligature across the isolated letter.

## Corrections (after the independent check, 04:22 - 04:55)

Both commits were amended by fixup + autosquash (rule 5): U1 is now 4ab34605, U2 ec17dbc6. The statements above that these corrections replace are marked here; the table at the top is already updated.

1. **rtl host with a bordered member (must-fix, U1) - reproduced, fixed.** `MemberSideSpace.of` (both twins) now leaves the border strips out in a `direction: rtl` host, so only margin or padding refuses (`member-spacing-rtl`) and the bordered member folds as it did before the wave. Tests: Compose `a bordered member in a right-to-left line folds without strips`, Swift `testBorderedMemberInARightToLeftLineFoldsWithoutStrips`. Seen: the checker's synthetic document (row 6 of `ios-sheet-corrections-synthetic.png`, third column): "office" on one line, right-aligned.
2. **wrapper chains are not one box (must-fix, U2) - reproduced, fixed by refusing.** `MemberChain.crossLevel` (both twins) refuses by name: paint at one level with side space at another (`member-chain-painted-spacing`), FontSize and VerticalAlign at different levels (`member-chain-shift-size`), a decoration line with Color/FontSize further in or any other TextDecoration type at another level (`member-chain-line-levels`), a border style with a Color further in (`member-chain-border-colour`, same cause, added by me). The class note is rewritten. Seen on iOS: all five synthetic chains of the checker stand stacked again, as before U2 (rows 1-5 of the synthetic sheet); boundary-shaping-006 and -007 still fold (975 and 299 pixels unlike the reference, as before the corrections). Tests added in both chain test files (six refusals and two same-level folds).
3. **boundary-shaping-008 kept the ffi ligature (must-fix, U1) - reproduced, fixed.** The fold writes U+200C (zero width non-joiner, `MemberBidi.BREAK`) on both edges of a member with `unicode-bidi: isolate` (css-text-3 §7.3: no shaping across a bidi isolation boundary). The MemberBidi note no longer says isolate changes nothing. iOS, seen (`ios-sheet-corrections-probe.png`, row of -008): separate f, f, i, as the reference; pixels unlike the reference 665 -> 299. Android, seen (`android-sheet-corrections.png`): separate f, f, i; 629 -> 366. Only -008 carries `isolate` on a folded member in the corpus (`blast-scan.txt`).
4. **boundary-shaping-002 on iOS cut the raised letter (must-fix, U1) - reproduced; the patch does not work; refused instead.** I applied `u3-ios-length-growth.patch` and drew it: the picture did not change (1279 pixels, letter still cut), and no other picture moved either (mac ALL: the same 10 pictures as before). The growth needs more than the gate (`perLine` wants a line height in px and a pinned box, neither set for this face); not traced further. So the patch is NOT committed, and `InlineRunFlow.foldPass` refuses a line with a member raised by a declared length when the host declares a font family (`member-raise-unbundled-face`, SwiftUI only). mac ALL after that: 9 pictures change clearly, -002 is byte-identical to the base replay (three lines, letter whole). The twins differ here on purpose, and the code says so: Compose grows the line and folds -002. Limit: the fold sees only the host's own FontFamily declaration, not an inherited one (the corpus hosts carry their family).
5. **minor, note:** block-ellipsis-005/-006 right bar is iOS only - corrected above.
6. **minor, note:** the Swift on/off row said 5 of 5 - corrected above (4 of 6, with the second and third change named).
7. **minor, comments:** `MemberSideSpace.kt` names `MemberBoxFoldTest`, `MemberChain.swift` names `MemberChainTests`.

Proof run for the corrections:
- Compose, RUN: `MemberBoxFoldTest` 8/8, `MemberChainTest` 5/5, `InlineRunFoldTest` 45/45. SEEN FAILING with the three fixes removed (`strips = borders`, no `crossLevel` call, no `BREAK`): exactly the three new or changed tests fail (rtl-border, isolate, cross-level). Also run now, as the Unrun table asked: `foldOwned = false` fails 5 of 8 in `MemberBoxFoldTest`; `return Result.Same` first fails 5 of 5 in `MemberChainTest`.
- iOS pictures: `mac.sh ALL` twice (with the patch, then with the refusal), `mac.sh` on the 25 blast stems and on the checker's 6 synthetic documents. Final ALL: 15 pictures differ from the base replay, 9 clearly = the old list minus -002; the 6 others (gradient-border-box, gradient-move-stops, two clip-path, containing-block-change-button, overlay-button-appearance, all "0 clearly") have no line member of this lane: replay noise.
- Swift, RUN once (Catalyst): `MemberBoxFoldTests` 6/6, `MemberChainTests` 5/5. Not seen failing on Swift (one xcode job only); their Kotlin twins were. The on/off changes in the Unrun table still stand for the joined tree.
- Android pictures, `droid.sh` on the 25 blast stems with the corrected code (`android-sheet-corrections.png`, read): -008 now shows separate f, f, i (629 -> 366 pixels unlike the reference, the level of -007); -002 735, -003/-004/-005 359, -006 432, -007 366, decorating-box-001 122, block-ellipsis-005/-006 1280: all as before the corrections. The 15 other stems are unchanged.
STATUS: COMPLETE
