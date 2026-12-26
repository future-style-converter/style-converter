# Check of lane L6-page-reader (wave 59)

Scratch: (lost with the restart) check-L6-page-reader/ (pages/ = my own HTML pages, s-*.png = sheets).
Tree left clean (git status empty, HEAD ecdce81f8, no commit, no run folder).

## Blast radius, re-derived
- All 1435 listed pages extracted with base (campaign/wave59) and lane code in two mirrors of my own (xB, xL; xdiff.py).
  14 test fixtures differ = exactly the "wire" list of carriers.json. The converter is unchanged, base documents equal wave58-final.
  A 15th (css-transforms/backface-visibility-hidden-animated-001) differed only because the BASE run bailed under load; two reruns per arm are identical. Flaky, not the lane.
  5 reference fixtures differ (one of a page that is not a carrier, css-pseudo/before-as-flex-container__ref); reference fixtures do not enter the documents.
- U7 (web code): 26 documents have a nested run of left floats; drawn with base and lane harness: only align-self-016 and floats-bfc-003 change, both to 0 px unlike the reference.
- Natives: census by script; WordBox also reaches css-overflow/line-clamp/block-ellipsis-022 (not on carriers.json): Android picture unchanged. 12 more risk pages (column wrap, disclosure-styles, inset) unchanged on Android.
- The note's numbers reproduce: Android and iOS pixel counts for all 16 native carriers are the note's.

## Must fix
1. U5, iOS: text after or between element children of a flex/grid box is drawn out of order. pages/zz-flex.html, `<div style="display:flex">A <span>B</span> C <b>D</b></div>`: Chrome and Android "A B C D", iOS with the base document "A B C D", iOS with the lane document "A C  B  D" (s-ios-flex.png). Compose has FlexOwnTextItems (wave 58), SwiftUI has no twin and paints the own text as one piece first.
2. U2: joinTouchingRuns takes the text out of an inline box with its own component and keeps only its colour. pages/zz-rtl4.html `اب<span style="color:red;visibility:hidden">جد</span>`: Chrome and base hide the span's letters, lane paints them red (s-rtl4.png). pages/zz-rtl3.html: `opacity:.3` is lost (s-rtl3.png).
3. U10: Swift walks the declarations in sorted key order. Temporary tests on both natives: `inset:0; bottom:10px` gives Kotlin bottom 10, Swift bottom 0; `top:7px; inset:0` gives Kotlin top 0, Swift top 7. The note's "a longhand always beats inset" is false for `bottom`.
4. U3: a closed <details> below the top level is not closed, without a log. pages/zz-details2.html (in a div, an li, a section, an open details): "hidden A..D" stay on the wire, no "[closed details]" in the log; Android and iOS draw "hidden three" (s-ios.png). Cause: child components are spread copies (extract-fixture.mjs, `childMap[childId] = passTextEdges(childCmp, { id: childId, ...childCmp })`), the WeakSet holds the original. The doc comment says "every closed <details>".
5. U3, Android: a right-to-left (bidi-baked) closed summary gets a small glyph on a row of its own at the left and its text one row lower (s-a-details-low.png); iOS keeps the text on its row. Chrome: triangle at the right, pointing left.
6. U11 (low): the item gets Width = fit-content of the line also when it stretches. pages/zz-colwrap.html row 1 (no align-self, floats 60+60, other item 200): Chrome 200x40, both natives 120x40 (s-colwrap3.png). Not worse than before (120x20); `AlignSelf` stands in the list "change no size here", which is false.

## Asked questions
- boundary-shaping-009 on Android (.7685 -> .7475, 15890 -> 16734 px): yes, nearer. Rows 5-8 now join and no longer overlap (before: the end form of one word lay over the next); the wider Android font makes the joined word about 17 px longer to the right, which costs the pixels. Rows 1-4 are unchanged (s-and-009.png).
- direction-upright-002 on the natives (ios 39122 -> 39556 px): the flex box now has own text "A" plus a child, and VerticalFlexAxes.turned returns early for a container with own text, so the row stays horizontal. A repair needs: the own-text pieces made items BEFORE the axes are turned (Compose: FlexOwnTextItems first; SwiftUI: a twin of it, see must-fix 1), VerticalFlexAxes on both natives accepting such a box, the writing mode read as inherited (it is declared on the parent), and `text-orientation: upright` forcing the used direction to ltr.

## Per unit
See the structured answer. Tests: every unit's node test fails with that unit's tooling change reversed (mut.sh).

## Should know
- Counters: with a nested reset inside a container the bake gives "1 / 13.1" where Chrome gives "102 / 13.102" (zz-counters.html, row k). Base is wrong too (53): the older "nested pop" of the scope model, not U1. All 13 other rows match Chrome.
- A lam-alef ligature over a component boundary still loses its alef (zz-rtl2/3: "السلم"), base too.
- U6: body-runs now wraps every inline-block/flex/grid box into the line, the natives fold only a one-word box without style; the others stack as before, on Android with a leading space (4 px) before the text pieces.
- U7: a top-level box with a declared width still gets the max-content wrapper (zz-floats.html row 4: Chrome wraps, harness does not), as before.
- U3: an open <details> shows closed on web, and no triangle on the natives (stated limit).
- U12: one bold word in a paragraph with a <br> drops the slanted ones too (logged).
- U4 and U13 were checked on the corpus only (documents, pictures, tests), no page of my own.