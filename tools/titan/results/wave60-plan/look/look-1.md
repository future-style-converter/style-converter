# look-1: admin-dashboard, curriculum-vitae, interview-bold-questions, portfolio-masonry, recipe-floated-photo

C = runtimes/compose/src/main/java/com/styleconverter/runtime, S = runtimes/swiftui/Sources/StyleConverterRuntime.
Phone pictures judged: the redrawn ones (pg0-ios/cap, pg0-droid/cap). By reading only; nothing was run.
Crops in this folder: look1-<page>-new.png (Chrome, iPhone, Android), look1-int-a.png, look1-int-b.png, look1-admin-avatar.png, look1-avatars.png.

## Proven
1. custom-properties-dropped (all; admin, CV). tools/titan/extract-fixture.mjs:1437, :6983, :7816 skip every `--x`; IR keeps `var(--gray-100)` with nothing to resolve it. Grey page, card corners, green/red, table lines, CV accents, side panel, 1rem paddings gone. Fix: cascade and inherit custom properties, substitute var().
2. named-entities-missing (all; interview, portfolio). extract-fixture.mjs ~:3415: table lacks ldquo, rdquo, rsquo. Fix: full HTML list.
3. pseudo-without-content-is-a-box (web; CV, recipe). `*::before{box-sizing}` gives a bucket without `content` (extract-fixture.mjs ~:11921, ~:11357); runtimes/web/src/renderer/PseudoNodeRenderer.ts ~:55 emits an empty span, which becomes a grid/flex item. Fix: no `content` = no box.
4. border-box-refuses-inline-member (both phones; interview, recipe, portfolio). InertInitialValue.swift:35 / .kt:41 accepts only CONTENT_BOX. "strike", "8 minutes", "Tip:" carry nothing but `BoxSizing: BORDER_BOX` and are refused by InlineSpanRing admit() (default branch), so they stack as blocks. `*{box-sizing:border-box}` is on nearly every page. Fix: box-sizing is inert on an inline box, any value. Look at this first: small and large effect.
5. inline-color-inherit-refused (both phones; portfolio links, interview "record"). InlineSpanRing.swift:615 / .kt:645 read only `srgb`; `{"original":"inherit"}` -> member-prop:Color-unresolved.
6. inline-letter-spacing-small-caps-refused (both phones; interview "Noor:"). No case for LetterSpacing / FontVariantCaps in admit() (InlineSpanRing.kt:420 and twin).
7. ios-grid-percent-track-dropped (iPhone; CV). GridExtractor.swift ~:139 wants an object; the wire has the bare number 36.
8. android-grid-auto-width-hugs (Android; admin, CV). GridRenderer.kt:117 definite only with declared width; :881 fr/% become Auto.
9. grid-items-not-stretched (iPhone; admin, CV). CSSGridLayout.swift ~:118, ~:265 measure and place at intrinsic size; GridStretchWidth.swift:22 only for empty items.
10. android-item-flag-leaks (Android; admin, CV, recipe). LocalSelfAlignmentHandled set at GridRenderer.kt:293 and ComponentRenderer.kt:6177/6264/6617 is never reset, so every descendant loses the block fill (ComponentRenderer.kt:1818).
11. android-flex-grow-needs-declared-width (Android; recipe tiles). ComponentRenderer.kt:6233/6463 and :6936.
12. android-wrap-flex-items-fill (Android; portfolio filters). FlowRow at ComponentRenderer.kt:2829 does not mark its children as items, so each takes the full width.
13. android-relative-box-fills (Android; admin header). ComponentRenderer.kt:4122 `Box(fillMaxSize())`: avatar beside the title, badge far right (white on white).
14. text-align-no-effect-on-auto-width (Android; portfolio, recipe). ComponentRenderer.kt:8703: the text fills its box only with a declared width.
15. radius-does-not-clip-image (both phones; all 5). ReplacedImageContent.kt Paint / ReplacedImageContent.swift ReplacedImageView have no clip.
16. ios-image-rem-size-ignored (iPhone; admin avatar 96 px for 36). ReplacedBoxSizing.swift:119: rem counts as not definite.
17. positioned-pseudo-refused (both phones; recipe circles). PseudoBoxBridge.swift claim(), PseudoGeneratedBox.kt claim().
18. float-text-not-beside (both phones; recipe). FloatAvoidPlan.kt shape() and :206/:210, FloatAvoidPlan.swift:217/:219.
19. multicol-greedy-order (both phones; portfolio). Log: "multicol: no box plan, portfolio-masonry__0__2: box-sizing"; MulticolBoxTree.swift:184, .kt:154; then MulticolGreedyLayout / MultiColumnApplier fill the shortest column.
20. em-rem-margins-stop-collapse (both phones; CV, interview, admin). BlockMarginCollapse.kt plainPxOrNull; MarginCollapsePlanner.swift. Log names curriculum-vitae__0__1 and interview __2. UA margins go with it (CV Profile paragraph).
21. margins-floats-and-lists-stop-collapse (both phones; recipe). ComponentRenderer.kt:520ff "floated child", list containers without a plan.
22. lone-inline-image-has-no-line (both phones; portfolio). InlineAtomFlow.kt segment(): runs of two or more only.
23. android-relative-host-ignores-runs (Android; recipe step 1). ComponentRenderer.kt:3913.
24. ios-italic-measured-upright (iPhone; interview). ComponentRenderer.swift measurementFont shears the upright face, labelFont draws `.italic()`.
25. ios-small-caps-shrinks-capitals (iPhone; interview). ComponentRenderer.swift:6802 `smallCaps()` changes capitals too.
26. ios-column-start-margin (iPhone; portfolio, 10 px). ComponentRenderer.swift:5021 puts the previous margin on the next child's top, also over a column break.

## Guesses
27. ios-line-pitch-one-px-more (iPhone; interview, recipe): natural line height rounded up to whole px before lineSpacing is added.
28. ios-table-pill-row-short (iPhone; admin): rows 41.3 for 43 px; lone inline-block without strut.
29. ios-table-column-widths (iPhone; admin): STATUS 14 px too far left; auto column spread, cause not found.

Not reported: missing photos in the first sheets (setup), letter shapes, subtitle wrap on iPhone (other font, portfolio).
