TREE: w60/trees/reader (branch wave60/reader, seven commits on campaign/wave60)

## depth — content below twelve levels is read (5468abc24)
- Wrong: walk-depth.mjs stopped at 12 levels ("content below level 12 is not extracted"). The limit was a guard for the time: the boxes of a phrase were decided again on every level, so the work doubled with each.
- Changed: a phrase is decided once; the limit is 512, where Chrome's own parser stops nesting. A page cut there also carries the reason `content-below-depth-limit`.
- Proof: r4-deep30, -60, -120 (blocks) equal to Chrome on web (0.0%), whole on the Mac and on Android (120 levels in 3.0 s). Rows inside rows: whole on web and Mac at 30; Android draws 6 and hangs from 7 (see "next wave").
- Pin changed: walk-depth.test ("12").
- Risk: a page with 7 or more flex rows inside each other now reaches Android whole and hangs there, where before its content was missing without a word. None of the 1435 scored documents changed by this unit.

## strings (8a91608c8)
- Wrong: escapes were decoded in `content` only. Now in quotes, list-style-type, text-overflow, text-emphasis(-style), font-family, -feature, -variation, -language-override, -named-instance, grid areas, block-ellipsis, line-clamp, leader (CssStringParser.valueOf). `text-emphasis: filled dot` lost "filled" and took "dot" for a colour.
- Proof: r4-escapes 0.0% on web. Three gallery documents changed (24-with, 25-with, 25-bare: text-emphasis), web 0.0%.
- Not done: escapes in NAMES (`grid-area: \61`).

## system fonts (5d2e64d49)
- `font: caption` and the five others set size, weight, style, line height and face as Chrome does. Pin changed: FontExpanderTest (it expected the keyword as a family).

## tags (2214825a1)
- One reader of attributes for all places (tag-attributes.mjs): unquoted values, spaces round "=", upper case, ">" inside quotes; comments as the browser ends them (page-comments.mjs). Pin changed: block-caret-bake.test.

## sheets (a8df6b1e1)
- <link> and <style> in the order of the page; print, alternate and disabled sheets do not count; a page whose script switches a sheet is asked live (document-sheets.mjs). r4-links 0.0% on web, all green on both phones.
- css-cascade/layer-media-toggle changed (see below).

## small (33f3dd48d)
- <wbr> breaks a text that does not wrap; a closed dialog shown by the author is as wide as its content. white-space-collapse: preserve-breaks was right already (drawn on all three).

## page defaults (6e1040531) — faults that the six pages showed
- Headings, pre, code, controls, mark, small keep their own font under a body with a font; rules reaching <html>/<body> by class, id or attribute; :link and :any-link, no blue by mistake; quirks mode for a page without doctype; bordercolor, <body link>, background: none on a control, ::placeholder; bullets of inner lists and <address> (only web knew them); <th> centred.
- Pin changed: extract-fixture.test (bordercolor).

## Proof for all
- 1435 scored documents converted again on the last commit: 4 changed. Each drawn on web: Chrome's picture exactly (web-ref PASS 1). iPhone and Android: no clearly different pixel against wave59-final.
  layer-media-toggle (sheets), dialog-in-top-layer-during-transition-old (small), html-becomes-fixed and any-link-attribute-removal (page defaults). Reasons in docs5/corpus/changed-reasons.txt.
- The 30 pages: 2 changed, only the ORDER of the same properties (comment-thread: inner <ul>; contact-corporate: <address>). Web 0.0 to 3.2% as before.
- 62 gallery documents: 3 changed (text-emphasis).
- Seen failing without the fix: the new tests against the reader of campaign/wave60 (walk-depth 1, document-sheets 2, tag-attributes 2, nowrap-breaks 2, quirks-mode 3, page-defaults 6), StringEscapesTest 3 and FontExpanderTest 1 against its converter.
- These tests use small pages written for them. On real corpus data the reader's corpus comparison is the proof; no scored test was wrong because of any of these faults, so none starts to pass.
- Tests: tools/titan 3014 (2953 pass, 0 fail, 61 skipped), tools/visual 572 (569 pass, 0 fail, 3 skipped, spec citations among them), converter 674 pass. No runtime file touched, so no runtime test run.

## Pages for the next round
w60/reader4-pages/: seven ordinary pages (r4p-*; six asked, r4p-plain added) and twelve that test one thing; LIST.txt names what each phone draws wrong.

## Next wave needs
- Both phones: <pre><code> with coloured spans puts every token on its own line (r4p-docs, 39% of the picture). The worst of the round.
- Android: every flex row inside a flex row costs about eleven times more; 7 hang the app. Percent heights of flex items in a row (r4p-cards) vanish.
- iPhone: a nested table without width is as wide as its longest line (r4p-tables); inline-block items next to each other in a flex item stand under each other (r4p-cards).
- Both: <input size>, text-emphasis marks are not drawn.
- Reader: <abbr title> has no dotted line (its word is folded into the sentence, by design of INLINE_CHAIN_TAGS); escapes in names; r4p-form stands one pixel lower in blocks (2.4%).
- `bgcolor` pages: the reference tool paints a white margin where the page colour should be (r4p-tables, 0.6%); a matter of the tool, not touched.
STATUS: COMPLETE
