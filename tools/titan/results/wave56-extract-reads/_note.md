TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L1

# Wave 56, lane L1: what the extractor reads

Branch `wave56/L1`, one commit per unit, all in `tools/titan/`. No runtime, converter, scoring or reference change.

## Proof shared by all units

- **Whole corpus, every bake on** (post-load, bidi, view transition), against the fixtures of wave56-open: 1435 tests,
  both documents each. 31 documents differ, 2839 are the same. All 31 are listed per unit below. Two of them have no base
  (`first-letter-of-html-root-refcrash`, test and ref): the test throws `Cannot read properties of null (reading
  'appendChild')` in the opening run and still does.
- **Web probe** (run `l1a`, 27 tests: all targets, all movers, some neighbours): 26 pass. The one that fails,
  `html-becomes-fixed` 0.9969, has the same fixture and the same score as in the opening run.
- The probe ran with an earlier U2 that also compared body text. The final U2 is narrower. The whole-corpus comparison shows
  the one document this affects (`display-contents-dynamic-pseudo-insertion-001`) back to its base form.
- **Pictures opened**: reference, web new, web old, iOS old, Android old for 24 of the 27 probed tests (not opened: `attr-style-sharing-3`,
  `hanging-punctuation-inline-001`, `html-becomes-fixed`, whose fixtures did not change).
- **No native capture was made.** Every native statement below is a prediction from the wire and the old pictures.
- **Test sweep** `node --test tools/titan/*.test.mjs`: 2409 pass, 0 fail, 38 skipped, with `tools/titan/runs/` moved aside.
  With my probe's run folder in place, 30 "local run" goldens fail, because they then expect the wave 54/55 runs, which this
  tree does not hold. They have to be run in the campaign checkout.
- Browser pins (U2, U3, U8) need `POST_LOAD_E2E=1`; they skip in a plain run. With it: 11 pass, 0 fail.

## U1-bom (74fac00f)

- Wrong: the UTF-8 byte order mark at the start of a file became a text component, one empty line above the page.
- Changed: new `read-source.mjs` (`stripByteOrderMark`, `readSource`), used by every HTML/CSS read in `extract-fixture.mjs`,
  `post-load-extract.mjs`, `bidi-bake.mjs`, `view-transition-bake.mjs`.
- Proof: `read-source.test.mjs` 4 pass; strip removed, 4 fail. Pin changed: "wave20: extractFixture htmlOverride swaps only
  the input source" (it matched the source text of the old read call).
- Movers: `css-lists/counter-001..004`, `css-text/hyphens/hyphens-vertical-001`; refs `counter-004`, `hyphens-vertical-001`.
- Web measured: counter 0.9999, 0.9999, 1, 1; hyphens 1. Certain.
- Native: hyphens iOS 0.9702 and Android 0.9616 predicted, both **with a wrong picture** (iOS draws the text horizontally,
  Android breaks the word in the wrong place). The counter tests stay failing (numbers stacked, one per line).

## U2-inserted-text

- Wrong: the post-load pass compared elements only. A script that adds or edits text left the source's text in place.
- Changed: new `post-load-own-text.mjs` (`documentTexts`, `textMismatch`); `post-load-extract.mjs` `liveDocumentTexts`,
  `serializeLivePage` (one copy of code that existed twice), and the check in `postLoadAugmentOnce`. Only for tests tagged
  `requires-script-mutation`.
- Proof: `post-load-own-text.test.mjs` 4 pass; trigger disabled, the browser pin on
  `first-letter-insert-text-node-dynamic` fails.
- Narrowed: text directly under the body is not compared. With it, `display-contents-dynamic-pseudo-insertion-001`, today
  refused by the post-load pass, was delivered as "P / A / SS" on three lines where the reference shows "PASS", and web
  scored it 0.99. That would be a new pass with a wrong picture.
- Movers and web score, old to new: `first-letter-insert-text-node-dynamic` to 0.9998, `first-line-insert-text-node-dynamic`
  to 0.9981 (targets); already passing: `add-inline-child-after-marker-001` 0.9925 to 1, `first-letter-punctuation-dynamic`
  0.9957 to 0.9999, `first-letter-text-and-display-change` 0.9882 to 0.9934, `first-letter-list-item-dynamic-001` 0.9999
  same, `display-contents-suppression-dynamic-001` 1 same, `dir-selector-auto-direction-change-001` 0.999 same,
  `dir-selector-change-004` 1 same (key order only).
- Predicted: both targets on all three platforms, high. **Still wrong in the picture**: the red underlined first letter and
  first line are drawn black. I did not compute whether a colour check refuses that.
- Risk: `first-letter-list-item-dynamic-001` now has its "X" in a box of height 0 (the browser's own value: the letter
  floats). A native that centres text in its box would lift the X by half a line. Passing at 0.9987 and 0.9995; look at it.

## U3-html-text

- Wrong: text inserted as a child of `<html>`, next to the body, was never read. The page came out blank.
- Changed: new `post-load-html-text.mjs` (`inPageHtmlText`, `insertHtmlText`), called at the end of both post-load routes.
  The text becomes a root component `<stem>__htmltext<N>` with the values of `<html>` that differ from the body's.
- Proof: `post-load-html-text.test.mjs` 4 pass; both calls removed, the browser pin fails.
- Mover: `css-writing-modes/direction-propagation-body-contain-root` only. Web measured 1.
- Native: likely, not certain. The wire has an empty `display: inline` body entry, then the text with `direction: ltr`. I found
  no native code that spreads the body's `rtl` to its siblings.

## U4-end-tags (637c7ab5)

- Wrong: a stray end tag stopped the element walk; an unclosed phrase element lost its text.
- Changed: new `unclosed-tags.mjs` (`skipStrayEndTag`, `adoptsUnclosedText`), called from `walkChildren`, `scanOwnText`,
  `extractLeadingBodyTextInfo`.
- Proof: `unclosed-tags.test.mjs` 6 pass; skip off, 4 fail; adoption off, 3 fail; nested-close bookkeeping off, 1 fails.
- Movers: `css-values/attr-style-sharing-2`, `CSS2/borders/border-conflict-style-107`; refs only
  `anchor-center-overflow-005`, `background-clip-color`, `all-prop-initial-visited`.
- Web measured: 1 and 0.999. Certain.
- Native: `attr-style-sharing-2` also needs lane L15 U1 (width of a coloured inline box). `border-conflict-style-107` stays
  failing (collapsed table borders).

## U5-meta-head (0e26a54b)

- Wrong: an `<html>` start tag written after head tags became a 100x100 box, and the post-load pass then refused the test
  because the element counts differed.
- Changed: `locateBodyContent` in `extract-fixture.mjs`, step 1.6.
- Proof: `extract-fixture-late-html.test.mjs` 3 pass; disabled, 2 fail.
- Mover: `css-view-transitions/content-with-transform-old-image`. Web measured 0.9885, a pass **with visible errors**: the
  green block starts at the top edge of the picture instead of 16 px down, and a small grey square shows that the reference
  does not have. The view-transition bake still refuses the test (`non-uniform-snapshot`).
- Native: Android 0.9882 predicted, medium. iOS also needs lane L10's matrix origin fix.

## U6-entities (f2bb4b60)

- Wrong: `&pound;` and most Latin-1 named references were printed as source text.
- Changed: new `html-latin1-entities.mjs` (96 names), spread into `NAMED_CHARACTER_REFS`.
- Proof: 3 pass; spread removed, 2 fail. Mover: `css-pseudo/first-letter-005` (test and ref). Web measured 0.9982.
- Predicted on all three, high. **Still wrong in the picture**: the symbols are black, not green.

## U7-media (a298cbe6)

- Wrong: every `@media` block was skipped, and `calc()` in a media query was not evaluated.
- Changed: new `mq-calc.mjs` (`calcLengthPx`); `mqLengthPx` and `parseCss` in `extract-fixture.mjs`. A block applies only
  when its query is proven true at the reference viewport; an unknown query is still skipped.
- Proof: `mq-calc.test.mjs` 6 pass; branch disabled, 3 fail. Pins changed in `extract-fixture.test.mjs`: "parseCss skips
  @media block wholesale" (its query was true), its `@supports` neighbour (name only), and `mqLengthPx('calc(1px + 1px)')`
  null to 2.
- Movers: `css-values/calc-in-media-queries-001`, `-002`, red to green. Web measured 1 and 1. High on all three.

## U8-final-dom

- Wrong: the post-load pass has no `reftest-wait.js` helpers, so these scripts die there and the page before the script is
  delivered. The view-transition bake reaches the end, finds no transition and threw that page away.
- Changed: new `settled-page-extract.mjs` (`deliverSettledPage`, `settledRefusal`, `sameComponents`), called in
  `view-transition-bake.mjs` at `no-active-transition`. It only replaces a fixture the post-load pass had delivered, and
  never one another bake has written to. The log line says which outcome happened.
- Proof: `settled-page-extract.test.mjs` 3 pass; without adopting the page, the browser pin fails.
- Three tests reach this code. `fragmented-during-transition-skips` gains `columns: 2`, web measured 1.
  `element-stops-grouping-after-animation` loses `view-transition-name`, web 0.9639 to 0.987, now with the blue and the small
  green square (green about 11 px too high). `html-becomes-fixed` is unchanged and still fails.
- Native: `fragmented` Android medium (0.95 predicted, near the limit), iOS not expected.
  `element-stops-grouping` should not move. Both native paint-order lists do count the presence of `view-transition-name`
  as a layer (`ComposedRootStack.swift` `paintLayerTypes`, `UaBlockMargins.kt` `PAINT_LAYER_TYPES`), but the box that lost
  it keeps `position: absolute` and `transform-style`, and each makes `paintsAsLayer` true on its own.

## For the next wave

- `::first-letter` / `::first-line` styling is the visible error left in four tests that now pass or are predicted to.
- Giving the post-load page the `reftest-wait.js` helpers would fix U8's cause for all `/common/` tests, but it reaches far
  more tests than this lane could check.
- `display-contents-dynamic-pseudo-insertion-001` needs inline siblings under the body on one line before it can be scored.

STATUS: COMPLETE
