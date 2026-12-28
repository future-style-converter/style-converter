# look-2: api-reference, docs-getting-started, library-hebrew, press-release-floated-logo, restaurant-menu

28 causes, heaviest first. "Proven" means the value was followed through fixture, IR and code by reading; nothing was built or run. The missing photos of the first sheets are not listed (fault of the drawing setup).

Crops (in this folder): look-2-android-four-pages.png, look-2-docs-phones.png, look-2-api-table.png, look-2-restaurant-phones.png, look-2-restaurant-iphone.png (Chrome left, iPhone right), look-2-hebrew-middle.png, look-2-hebrew-press-docs-iphone.png, look-2-image-corners.png (Chrome, web, iPhone, Android).

| weight | id | platforms | stage | size | proven |
|---:|---|---|---|---|---|
| 10 | box-sizing-refuses-inline-fold | both phones | both phone runtimes | small | yes |
| 10 | box-sizing-inherit-not-computed | both phones | page reader | small | yes |
| 9 | custom-properties-dropped | all | page reader | medium | yes |
| 9 | pre-without-white-space-pre | all | page reader | small | yes |
| 9 | rtl-table-tracks-refused | Android | Android runtime | medium | no |
| 7 | named-character-references-missing | all | page reader | small | yes |
| 7 | android-flex-grow-needs-declared-width | Android | Android runtime | medium | yes |
| 7 | android-one-line-text-align-lost | Android | Android runtime | small | yes |
| 7 | android-wrap-row-items-fill-line | Android | Android runtime | small | yes |
| 7 | em-margins-turn-margin-collapse-off | both phones | both phone runtimes | small | yes |
| 7 | iphone-text-broken-twice | iPhone | iPhone runtime | medium | no |
| 6 | pseudo-without-content-makes-a-box | web | web runtime | small | yes |
| 6 | iphone-rtl-text-align-right-mirrored | iPhone | iPhone runtime | small | yes |
| 5 | body-padding-applied-twice | all | web test app | small | yes |
| 5 | iphone-right-float-below-left-float | iPhone | iPhone runtime | medium | no |
| 5 | iphone-grown-empty-item-paints-min-width | iPhone | iPhone runtime | medium | no |
| 4 | iphone-pseudo-box-sizing-refused | iPhone | iPhone runtime | small | yes |
| 4 | bold-lost-beside-kept-child | all | page reader | medium | yes |
| 4 | flex-basis-em-ignored | both phones | both phone runtimes | small | yes |
| 4 | image-border-radius-not-cut | both phones | both phone runtimes | small | yes |
| 4 | nested-hoist-refuses-page-plan | both phones | both phone runtimes | medium | no |
| 3 | iphone-rtl-number-ranges | iPhone | iPhone runtime | small | no |
| 3 | font-shorthand-does-not-reset | all | converter | small | yes |
| 2 | android-pseudo-margin-lost | Android | Android runtime | small | no |
| 2 | iphone-small-caps-first-letters | iPhone | iPhone runtime | small | yes |
| 2 | iphone-one-sided-border-corner-ticks | iPhone | iPhone runtime | small | no |
| 1 | iphone-hebrew-italic-upright | iPhone | iPhone runtime | small | no |
| 1 | android-stacked-run-keeps-space | Android | Android runtime | small | no |

## box-sizing-refuses-inline-fold

Pages: api-reference, docs-getting-started, library-hebrew, restaurant-menu. both phones; both phone runtimes; weight 10; small; proven.

- Visible: Links, <code>, tags and <em> inside a sentence each stand on a line of their own; the rest of the sentence starts a new line, a final "." stands alone; the link in a centred footer is left aligned.
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/typography/inline/InertInitialValue.kt:41 and runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/typography/inline/InertInitialValue.swift:35 call only BoxSizing CONTENT_BOX inert. `* { box-sizing: border-box }` puts BoxSizing=BORDER_BOX on every inline child, so InlineSpanRing.admit answers Refused("member-prop:...") and InlineRunFold gives up the whole line. Control: press-release has no `*` rule and its link flows correctly. api-reference carries Generic{box-sizing, inherit}, refused too.
- Repair: box-sizing in any value is inert on a non-replaced inline box (css-sizing-3 §3: width and height do not apply to it). Accept every value, also the Generic form. Next refusals to look at behind it: Direction on `<span dir=ltr>` (library-hebrew phone and mail), and inline-block members with border/margin/vertical-align (.tag, restaurant).

```html
<style>*{box-sizing:border-box}</style><p>See the <a href="#">guide</a> for more.</p>
```

## box-sizing-inherit-not-computed

Pages: api-reference. both phones; page reader; weight 10; small; proven.

- Visible: Parameter and error tables: the first column takes the full width, the other columns are off the screen, rows are far too high on Android.
- Cause: `html{box-sizing:border-box} *{box-sizing:inherit}` goes out as the word `inherit`; the converter ships Generic{propertyName:box-sizing, rawValue:inherit, _unmapped} on every table, tbody and tr. runtimes/compose/src/main/java/com/styleconverter/runtime/table/CollapsedBorderConflict.kt (isBorderBand), runtimes/compose/src/main/java/com/styleconverter/runtime/table/TableSpanGrid.kt (isPlainTrack) and runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/table/CollapsedBorderConflict.swift:94ff refuse a row or group with any property they do not know, so the table falls to the old row path. Also the body-root bag gets `inherit` over the border-box of html (the `*` rule is merged into the same bag). Followed by reading, not by a run.
- Repair: Page reader: replace `inherit` on a property that does not inherit by the parent element's computed value, starting at html. Second guard: the table gates ignore box-sizing on rows and row groups, where width does not use it.

```html
<style>html{box-sizing:border-box}*{box-sizing:inherit}table{border-collapse:collapse;width:100%}td{border-bottom:1px solid #ccc}</style><table><tr><td>Name</td><td>Text</td></tr></table>
```

## custom-properties-dropped

Pages: docs-getting-started. all; page reader; weight 9; medium; proven.

- Visible: Text, links, code borders, hairlines and the bar of the note are black; code has no grey ground and no monospace face (web and iPhone).
- Cause: tools/titan/extract-fixture.mjs:1436-1437 (also :6983, :7816) skips every `--name` declaration and var() is only marked lossy (:7478). IR: Color={"original":"var(--color-text)"} with no definition anywhere; `border-bottom:1px solid var(--color-border)` becomes BorderBottomWidth and Style without a Color. iPhone log: "guaranteed-invalid var() ... unset".
- Repair: Carry custom properties through the cascade and inheritance (including @media) and put the values in place of var(), with its fallback, before the fixture is written and before shorthands are expanded (css-variables-1 §3).

```html
<style>:root{--c:#1b5fd1}a{color:var(--c)}p{border-bottom:1px solid var(--c)}</style><p><a href="#">Link</a></p>
```

## pre-without-white-space-pre

Pages: api-reference, docs-getting-started. all; page reader; weight 9; small; proven.

- Visible: Code blocks are run together into one flowing paragraph; line breaks and indents are gone.
- Cause: tools/titan/extract-fixture.mjs resolveWhiteSpace :11267-11291 falls to `normal` when no author rule matches; it has no browser default for <pre>. The text is then collapsed in scanOwnText :3936 and buildRunProto :3977, so the newlines are already missing in the fixture `_text` and `_runs`.
- Repair: Give pre, listing and plaintext the default `white-space: pre` and textarea `pre-wrap` (HTML rendering §15.3), inherited by the spans inside, also on the wire; drop the one newline right after <pre>. A long line then has to be cut by overflow:auto.

```html
<pre>a {
  b: 1;
}</pre>
```

## rtl-table-tracks-refused

Pages: library-hebrew. Android; Android runtime; weight 9; medium; not proven.

- Visible: Opening hours: only the day column shows, rows about 170 to 290 px high instead of 41; the hours are not visible.
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/table/TableSpanGrid.kt `slots` returns null for Direction RTL, so the table uses the old row path where the first cell takes the whole width. The direction comes from `<html dir=rtl>` through the inherited set (core/renderer/ComponentRenderer.kt:176). That the merged list holds Direction at this point was not checked.
- Repair: Lay the same tracks out from the right (column i at total width minus its end) instead of refusing right-to-left tables. The iPhone twin TableSpanGrid.swift:112 has the same refusal.

```html
<html dir="rtl"><table style="width:100%;border-collapse:collapse"><tr><th>א</th><td>10:00</td></tr></table>
```

## named-character-references-missing

Pages: press-release-floated-logo. all; page reader; weight 7; small; proven.

- Visible: The quotation reads "&ldquo;Most of what comes ... &rdquo;" with the codes spelled out.
- Cause: tools/titan/extract-fixture.mjs NAMED_CHARACTER_REFS :3415-3445 and tools/titan/html-latin1-entities.mjs (only U+00A0 to U+00FF) do not know ldquo/rdquo; decodeCharacterReferences :3465-3492 leaves unknown names as they stand. The fixture `_text` already has them.
- Repair: Use the full HTML table of named character references (html §13.5), including the names that work without a semicolon.

```html
<p>&ldquo;Hello&rdquo; &euro;5 &trade;</p>
```

## android-flex-grow-needs-declared-width

Pages: docs-getting-started, restaurant-menu. Android; Android runtime; weight 7; medium; proven.

- Visible: Dotted line between dish and price is a 24 px stub and the prices stand right behind it, not at the right edge; the previous/next boxes do not share the row.
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:6233 `mainSizeDefinite = placeholderFillsParentWidth(...)` (:7340, true only for a declared Width), and flexLineSpec returns null without a px Width. So `flex: 1` in a flex row of automatic width neither gets weight nor the §9.7 pass. IR is right (FlexGrow=1).
- Repair: A block-level flex row with width:auto is as wide as its containing block, so its main size is definite (css-flexbox-1 §9.2). In composed pages resolve the line against the layout constraint when the width is automatic and the box is not shrink-to-fit.

```html
<div style="display:flex"><b>Soup</b><span style="flex:1;border-bottom:2px dotted"></span><span>6.50</span></div>
```

## android-one-line-text-align-lost

Pages: press-release-floated-logo, library-hebrew, restaurant-menu, docs-getting-started. Android; Android runtime; weight 7; small; proven.

- Visible: Centred one-line texts stand at the left: the menu headings, "### ENDS ###", footers; right-aligned "Next" too.
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:7340 placeholderFillsParentWidth is true only for a declared definite width; used at :8703, so a text in a block of automatic width keeps its own width and text-align has nothing to align in. Texts of several lines are wide enough and look right.
- Repair: A block-level text box of automatic width is as wide as its containing block (CSS 2.1 §10.3.3): in composed pages let the text fill the line when text-align is not the start side and the box is not shrink-to-fit or a flex item.

```html
<h2 style="text-align:center">Mains</h2>
```

## android-wrap-row-items-fill-line

Pages: docs-getting-started, library-hebrew. Android; Android runtime; weight 7; small; proven.

- Visible: Breadcrumbs and the Hebrew menu are stacked, one item per line, instead of side by side.
- Cause: runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:2829-2838: the FlowRow branch calls plain RenderContent and never sets LocalSelfAlignmentHandled, so each <li> of automatic width passes the block fill at :1814-1838 (`!LocalSelfAlignmentHandled.current` ... fillMaxWidth()) and takes a whole line. The nowrap loop sets the flag (:6264). The FlexWrapRow branch just above (:2806-2822) composes its children without it as well. IR is right: Display=FLEX, FlexWrap=WRAP.
- Repair: Flex items are not block-level boxes: provide LocalSelfAlignmentHandled = true around the items in both wrap branches, row and column.

```html
<ul style="display:flex;flex-wrap:wrap;gap:8px"><li><a href="#">A</a></li><li><a href="#">B</a></li></ul>
```

## em-margins-turn-margin-collapse-off

Pages: docs-getting-started, library-hebrew, restaurant-menu. both phones; both phone runtimes; weight 7; small; proven.

- Visible: Gaps before headings are too large (16 + 28 px instead of 28), while other gaps are missing: the first paragraph on library-hebrew touches the picture.
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/spacing/MarginCollapsePlanner.swift:174 drops the whole plan with "negative/auto/relative child margin": UABlockEdgeContext.swift `edges` reads margins with MarginCollapse.staticVerticalEdges, px only. Compose twin: runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt, `within.edges(...) ?: return CollapsePlanResult(null, "auto/negative/relative child margin")` (about :622). Without the plan margins are added up and the browser's own <p>/<h2>/<ul> margins are not put in at all. The iPhone log names these containers.
- Repair: Resolve em with the child's own font size and rem with the root size before the plan is made. And when a plan is still refused, keep the browser's default margins.

```html
<div><p>One</p><h2 style="margin:1.75rem 0 .5rem">Two</h2><p>Three</p></div>
```

## iphone-text-broken-twice

Pages: restaurant-menu, api-reference. iPhone; iPhone runtime; weight 7; medium; not proven.

- Visible: Dish descriptions break as "Pickled cucumber, horseradish / cream, rye / crisp" and lie over the dish name; the third status row on api-reference runs over its line.
- Cause: Two widths are used for one text: the lines are first broken by GreedyLineBreaker (Renderer/ComponentRenderer.swift:6082-6135, width from textWrapWidth :3367) and joined with hard newlines, then drawn narrower and broken again. The height was taken before the second break. In doubt: the 3em padding is missing in the first width, or the measuring face is narrower than the drawn italic face.
- Repair: Break the text once, at the width the box really gets, and take the height from the same lines.

```html
<div style="padding:18px"><p style="font:italic 14px Georgia;padding-right:3em">Pickled cucumber, horseradish cream, rye crisp</p></div>
```

## pseudo-without-content-makes-a-box

Pages: api-reference, docs-getting-started. web; web runtime; weight 6; small; proven.

- Visible: Header, pager, status rows and breadcrumbs are pushed in: with space-between the logo stands about 45 px too far right, and each flex row begins with an extra gap.
- Cause: `*::before, *::after { box-sizing: border-box }` gives every component a before/after bucket without `content` (tools/titan/extract-fixture.mjs:11914-11962), and runtimes/web/src/renderer/PseudoNodeRenderer.ts:53-110 always makes a <span> for it. An empty span is a flex item.
- Repair: No box for ::before/::after when `content` is missing, `normal` or `none` (css-content-3 §2); an empty string still makes one. Also leave such buckets out of the fixture.

```html
<style>*::before,*::after{box-sizing:border-box}</style><div style="display:flex;justify-content:space-between"><b>A</b><b>B</b></div>
```

## iphone-rtl-text-align-right-mirrored

Pages: library-hebrew. iPhone; iPhone runtime; weight 6; small; proven.

- Visible: Cells with text-align:right are drawn at the left of their column: days and hours are both left aligned.
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/typography/wrapping/TextAlignExtractor.swift:17-18 turns RIGHT into `.trailing` and LEFT into `.leading`; ComponentRenderer.swift:6550 (multilineTextAlignment), :6683 and :7603 use it under the page's right-to-left environment, where trailing is the left side. Texts without text-align are right. IR has TextAlign=RIGHT.
- Repair: left and right are physical (css-text-3 §7.1): in right-to-left text map RIGHT to .leading and LEFT to .trailing; only start and end follow the direction.

```html
<div dir="rtl" style="text-align:right">שלום</div>
```

## body-padding-applied-twice

Pages: restaurant-menu. all; web test app; weight 5; small; proven.

- Visible: The whole page stands 24 px too low; the first box starts at 52 instead of 28 px below the frame.
- Cause: The body padding is put on the canvas (apps/web-harness/src/ui/ComposedCaptureGallery.tsx resolveCanvasPadding :510ff) and the empty body-root component still renders as first box with its own PaddingTop and PaddingBottom of 12 px. withCanvasOwnedBodyMargin (:679-700) removes only the margins from it. Measured on all three drawings: +24 px = 12 + 12. The phone apps do the same (apps/ios-harness/StyleConverterTest/Screenshot/CaptureCanvas.swift:556 resolvedPadding; apps/android-harness/.../ScreenshotCaptureScreen.kt:1408 resolveComposedCanvasPadding).
- Repair: One owner for the body padding: take the sides the canvas has used off the body-root component as well, in all three test apps, as is done for the margin.

```html
<body style="margin:0;padding:12px"><div style="border:1px solid">x</div></body>
```

## iphone-right-float-below-left-float

Pages: press-release-floated-logo. iPhone; iPhone runtime; weight 5; medium; not proven.

- Visible: "Media desk / Contact us" stands about 37 px lower than in Chrome, under the logo instead of beside it; everything below moves down.
- Cause: IR is right (Float LEFT on the img, Float RIGHT on the box). runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/layout/FloatMixedRow.swift joins the two, but `layout` starts a new band when widths[i] > end - left. runtimes/swiftui/Sources/StyleConverterRuntime/Renderer/FloatBlockLayout.swift:113 measures the float with .unspecified; its right-aligned text or its <br> pieces may answer the full line width there. The measured width was not seen.
- Repair: A float of automatic width takes its shrink-to-fit width (CSS 2.1 §10.3.5): give the run the widest line of the float's content, not a filled line.

```html
<img style="float:left" width="140" height="40"><div style="float:right;text-align:right">Media desk<br><a>Contact us</a></div>
```

## iphone-grown-empty-item-paints-min-width

Pages: restaurant-menu. iPhone; iPhone runtime; weight 5; medium; not proven.

- Visible: The dotted line between dish and price is a 24 px stub; the price itself stands at the right edge.
- Cause: IR is right (FlexGrow=1, MinWidth 1.5em, BorderBottom dotted). The slot is grown (the price is in place) but the empty box keeps its minimum width in it. Probably the grown width is offered as a proposal and an empty box with min-width does not take it up.
- Repair: The size from css-flexbox-1 §9.7 is the used width of the item: set it as the frame of the box that carries border and background.

```html
<div style="display:flex"><b>Soup</b><span style="flex:1;min-width:24px;border-bottom:2px dotted"></span><span>6.50</span></div>
```

## iphone-pseudo-box-sizing-refused

Pages: docs-getting-started. iPhone; iPhone runtime; weight 4; small; proven.

- Visible: The "/" between the breadcrumbs is missing.
- Cause: The bucket has box-sizing beside content, margin-right and color; runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/content/PseudoTextFold.swift refuses it. Log: "[PseudoText] ::before declaration 'box-sizing' is beyond the inline-text fold — bucket not folded".
- Repair: Treat box-sizing as inert in the pseudo fold of inline generated text (same rule as for inline children).

```html
<style>*::before{box-sizing:border-box} li+li::before{content:"/"}</style><ul><li>A</li><li>B</li></ul>
```

## bold-lost-beside-kept-child

Pages: library-hebrew. all; page reader; weight 4; medium; proven.

- Visible: "טלפון:" and "דוא״ל:" are not bold.
- Cause: tools/titan/phrase-styles.mjs:62-66 drops the bold range when the text goes out in pieces (`_runs`), because tools/titan/phrase-runs.mjs splitStyledRuns returns false for any range with fontWeight (its header: phones do not join a <strong> child into a line). The first line, without a kept child, keeps its bold. Fixture: `_runs` has the words and no `_textStyles`.
- Repair: Let splitStyledRuns make a <strong> child for a bold range as it makes an <em> child, once the phones fold a <strong> member into the line (InlineRunFold / InlineRunFlow).

```html
<p><strong>Phone:</strong> <span dir="ltr">555</span></p>
```

## flex-basis-em-ignored

Pages: api-reference. both phones; both phone runtimes; weight 4; small; proven.

- Visible: Status codes: the first column shrinks to the number (about 25 px instead of 42), so the texts do not start under one another as in Chrome.
- Cause: IR is right: FlexBasis={original:{v:3,u:EM}}. runtimes/compose/src/main/java/com/styleconverter/runtime/core/placement/ItemPlacementExtractor.kt:154-160 flexBasisPx and runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/layout/flexbox/FlexboxExtractor.swift:229-272 extractFlexBasis read px only and give null, which means auto.
- Repair: Resolve em with the item's font size, rem with the root size and vw/vh with the page, through the length resolver used for Width.

```html
<div style="display:flex"><b style="flex:0 0 3em">200</b><span>OK</span></div>
```

## image-border-radius-not-cut

Pages: library-hebrew. both phones; both phone runtimes; weight 4; small; proven.

- Visible: The hero picture has square corners; Chrome rounds them by 10 px.
- Cause: BorderTopLeftRadius etc. are in the IR. iPhone: runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/borders/radius/BorderRadiusApplier.swift:106-120 clipsDescendants is false without an overflow clip, and the replaced picture mounted at Renderer/ComponentRenderer.swift:4093-4118 has no clip of its own. Android: runtimes/compose/src/main/java/com/styleconverter/runtime/images/ReplacedImageContent.kt:136 draws the Image without any clip.
- Repair: The content of a replaced element is always cut at its curved content edge (css-backgrounds-3 §5.3). Clip the picture itself, radius minus border and padding; ordinary children stay uncut.

```html
<img src="a.png" width="200" height="100" style="border-radius:10px">
```

## nested-hoist-refuses-page-plan

Pages: press-release-floated-logo. both phones; both phone runtimes; weight 4; medium; not proven.

- Visible: Space above "At a glance" and "### ENDS ###" is about 12 px too large.
- Cause: iPhone log: margin-collapse emulation off for the page wrapper: "nested-hoist chain". runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/spacing/MarginCollapsePlanner.swift:187-217, runtimes/compose/src/main/java/com/styleconverter/runtime/core/renderer/ComponentRenderer.kt:590-616 (chainNeedsBail). The first child #header holds only floats and has a bottom border and padding, the last is a similar box. Which edge refuses was not followed.
- Repair: A child whose edge margin cannot leave it (border or padding on that edge, a new formatting context, or no in-flow child with a margin) needs no refusal; collapse the chain through the others into one maximum (CSS 2.1 §8.3.1).

```html
<div><div style="border-bottom:3px solid;margin-bottom:14px"><img style="float:left"></div><p>a</p><h2 style="margin:20px 0 8px">b</h2><p>c</p></div>
```

## iphone-rtl-number-ranges

Pages: library-hebrew. iPhone; iPhone runtime; weight 3; small; not proven.

- Visible: Hours read "10:00–13:00", Chrome shows "13:00–10:00" from the right-to-left paragraph.
- Cause: A text of digits only has no strong letter; the iPhone text apparently takes its direction from the content, not from the inherited `direction: rtl`. File not found.
- Repair: Give each paragraph the used `direction` as its base direction (css-writing-modes-4 §2.4), for instance with a right-to-left isolate around the run.

```html
<p dir="rtl">10:00–13:00</p>
```

## font-shorthand-does-not-reset

Pages: restaurant-menu. all; converter; weight 3; small; proven.

- Visible: The V / VG tags are slanted; Chrome draws them upright.
- Cause: converter/src/main/kotlin/app/parsing/css/properties/shorthands/FontExpander.kt:93-124 writes font-style, font-weight, font-variant-caps and font-stretch only when the shorthand names them (line-height alone is reset, :177). `font: .7rem/1.4 Verdana` inside an italic paragraph gives an IR without FontStyle, so italic is inherited.
- Repair: Write the initial value `normal` for each longhand the shorthand leaves out (css-fonts-4 §2.7), as is done for line-height.

```html
<p style="font-style:italic">a <span style="font:12px sans-serif">V</span></p>
```

## android-pseudo-margin-lost

Pages: docs-getting-started. Android; Android runtime; weight 2; small; not proven.

- Visible: The "/" of the breadcrumbs touches the word behind it; Chrome keeps 0.4rem.
- Cause: The bucket carries margin-right: 0.4rem (raw, with em/rem marked lossy). The text fold runtimes/compose/src/main/java/com/styleconverter/runtime/content/PseudoTextFold.kt has no place for a margin. Where it is let go was not followed.
- Repair: Resolve em/rem in pseudo buckets and give an inline generated text its side margins as spacing.

```html
<style>b::before{content:"/";margin-right:.4rem}</style><b>Guides</b>
```

## iphone-small-caps-first-letters

Pages: restaurant-menu. iPhone; iPhone runtime; weight 2; small; proven.

- Visible: The heading "The Copper Ladle" has all letters at one height, without larger capitals T, C, L.
- Cause: IR has FontVariantCaps small-caps. runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/typography/font-variant/FontVariantCapsApplier.swift:14-17 puts small-caps and all-small-caps into one flag, and Renderer/ComponentRenderer.swift:6802 calls Font.smallCaps(), which covers capitals as well.
- Repair: Keep the two values apart: small-caps uses lowercaseSmallCaps(), only all-small-caps uses smallCaps() (css-fonts-4 §6.5).

```html
<h1 style="font-variant:small-caps">The Copper Ladle</h1>
```

## iphone-one-sided-border-corner-ticks

Pages: docs-getting-started. iPhone; iPhone runtime; weight 2; small; not proven.

- Visible: Small dark ticks at the rounded right corners of the note boxes.
- Cause: Only border-left is set, radius 0 6px 6px 0. runtimes/swiftui/Sources/StyleConverterRuntime/StyleEngine/borders/sides/BorderRingPlan.swift:53 sends every rounded border to the ring; one colour gives a single ring around the whole box (:68-72) with width 0 on three sides. At the right corners outer and inner curve should fall together but are not the same path, so the even-odd fill (:236) leaves a sliver.
- Repair: Cut the ring to the area of the sides that have a width, or leave out corners where both sides are 0.

```html
<div style="border-left:4px solid #000;border-radius:0 6px 6px 0;background:#eef;padding:10px">Note</div>
```

## iphone-hebrew-italic-upright

Pages: library-hebrew. iPhone; iPhone runtime; weight 1; small; not proven.

- Visible: The word "חינם" (<em>) stands upright; Chrome and Android slant it.
- Cause: runtimes/swiftui/Sources/StyleConverterRuntime/Renderer/ComponentRenderer.swift:6773-6796 makes a slant itself only when the face is Inter; otherwise it calls .italic(), which does nothing where the Hebrew fallback face has no italic.
- Repair: Slant the glyphs when the used face has no italic (css-fonts-4 font-synthesis-style), per script run.

```html
<p lang="he">ההרשמה <em>חינם</em></p>
```

## android-stacked-run-keeps-space

Pages: docs-getting-started. Android; Android runtime; weight 1; small; not proven.

- Visible: Text after an inline element starts with a visible space (" or newer of the runtime", " npm install").
- Cause: When the line fold is refused, each run is drawn as its own block with its leading blank. Comes from box-sizing-refuses-inline-fold and goes with it; for the code block with pre-without-white-space-pre.
- Repair: When runs must be stacked, strip the blanks at the start and end of each line (css-text-3 §4.1.2).

```html
<style>*{box-sizing:border-box}</style><p>You need <code>18</code> or newer.</p>
```
