# Check of lane L5-vertical (wave 59)

Tree: (lost with the restart) trees/L5-vertical (left clean, on wave59/L5-vertical at 20b5c4300, no commit made).
All scratch: (lost with the restart) check-L5-vertical/

## Must-fix

1. U1, both runtimes: `-apple-system` is treated as the system font. Chrome does not know that name.
   - Code: SystemUiLine.kt `NAMES`, SystemUiLine.swift `names` ("The names that mean the system font on the reference machine"),
     used by InstalledNamedFonts.swift (face) and by `isFirstFamily` (line height, marker face, triangle advance).
   - Repro (run): hidden Chrome 155, `font:16px <family>`, width of "closed ltr Hamburgefons": system-ui 178.7,
     BlinkMacSystemFont 178.7, -apple-system 157.9, serif 157.9, nosuchfont 157.9. Line heights 8..64 px: system-ui and
     BlinkMacSystemFont equal the lane's formula at all 20 sizes; -apple-system differs at 11 of 20 (it is the fallback serif).
   - Picture (run): own page own3/s1.html, four 40 px lines; row 1 is `font-family: -apple-system, serif`.
     Chrome: serif. Android (lane build): serif. iOS (Mac replay of the lane build): sans (SF). Sheet s1-3way.png.
     Before the lane the walk passed the unknown name and reached `serif` (read from InstalledNamedFonts, not drawn at base).
   - No corpus document has the name first (15 documents carry it, 14 of them behind "Inter").

2. U2, both runtimes: a `<bdo>` around a vertical ltr line is dropped without its override, and nothing says so.
   - Code: UprightSpans.kt / .swift `resolve`, vertical branch (`return if (bdo != null && rtl) component else line`).
     The file header says the bdo "overrides the direction of every letter ... which the text says with the control
     characters made for it": true for the horizontal and sideways branch only. Rule 12: no silent fallthrough.
   - Repro (run): own page b1, first box: `<div style="writing-mode:vertical-rl"><bdo dir=ltr> זחט <span>גד</span> <span>הו</span> בא<br>...`.
     Chrome letter tops: ז@39 ח@46 ט@60 ... ב@182 א@193 (letters in source order, top to bottom). Android and the Mac replay
     both draw the two multi-letter words the other way round (ט ח ז at the top, א above ב at the bottom): b1-zoom.png, b1-3way.png.
   - The base code drew the same words reversed too (b1-base.png, one tower): the picture is not worse, the claim is new.
     The corpus page only has one-letter words, where it cannot show.

## Verdicts

- U1-disclosure-styles: corpus picture HOLDS, unit has must-fix 1.
- U2-direction-upright: corpus picture HOLDS, unit has must-fix 2.
- disclosure-styles on Android, 0.9508: the picture is right, not lucky. Every ink row (horizontal box) and every ink
  column and run along the line (both vertical boxes) is within 1 px of the reference; the 5343 unlike pixels are glyph
  shapes (Roboto against SF). It will stay close to the bar for that reason.
- system-ui census: 15 documents name a system family, one has it first (disclosure-styles). The builder's Android draws of
  95 documents are byte-identical to wave58-final except the two targets (recomputed). The full Mac replay (1435) differs from
  the base replay in 16 pictures: the two targets and 14 with at most 2 of 255 levels (recomputed).
- FloatDrop: six own pages (unequal heights, margins, 30.5 px height, clearance with margin, tall float in the middle, wrap
  under a tall float) drawn on Android and on the Mac replay: every box within 1 px of Chrome (body inset 16 px as in the
  capture). The same pages with the base code are wrong on all six.
- Swift tests without the fix (the note says not run): run with all fixes disabled, 24 failures in FloatDropTests (2 of 3),
  RootFloatForestTests, UprightSpansTests (3 of 4), VerticalFlowContentTests (5 of 6).

## Should know

- My hidden Chrome (155) fails direction-upright-001 itself: upright spans keep the rtl order (ז ו ה ד ג ב א), the frozen
  reference picture has ז ג ד ה ו ב א. The lane follows the specification and the frozen picture. Chrome 155 also draws the
  disclosure markers of a vertical list with other glyphs and advance than the frozen picture. A fresh Chrome is no judge here.
- The note says "All of it only in WPT capture". Not so for the new Geometric Shapes range in
  VerticalTextFlow.isUprightOrientation: verticalUprightStack / VerticalUprightGate.stack are not gated. No fixture has a
  shape in vertical text (scanned), so no baseline should move.
- FloatDropTests.testItGoesOnDownUntilItFits (and its Kotlin twin, by the same numbers) passes without the fix: old and new
  packing agree on that input.
- Triangle advance for a line that is not system-ui: the code takes the em box of the line's font. Chrome gives 15/18/23/28/38
  at 12/16/20/24/32 px for system-ui, sans-serif and serif alike (the glyph's own fallback font). Not in the corpus.
- `font-family: system-ui` without a declared line-height on the wire keeps the 1.25 line on Android (50 px at 40 px, Chrome
  47), before and after the lane.
- Twins differ in small things: Kotlin trims all Unicode white space (also NBSP) at line ends in UprightSpans, Swift only
  space, tab, CR; Kotlin `Character.isLetter` against Swift `isAlphabetic` in VerticalLineBidi.
- `::before` in a vertical box is folded only for tags with UA block margins (p, h1..); a `div::before` keeps the old path.
- The first Mac replay try was refused by the build queue ("only 11 GB free"); the retry ran.
- Not checked: the Compose tests with the fix removed (the builder says seen), anything on the iOS simulator, the full suites.