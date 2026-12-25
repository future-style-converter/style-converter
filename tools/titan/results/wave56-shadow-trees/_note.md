TREE: /private/tmp/claude-501/s/101664060237/scratchpad/w56/trees/L2-shadow-trees

# Lane L2 shadow-trees — branch wave56/L2-shadow-trees, one commit (40237f93)

## U1-shadow-flatten — BUILT
**What was wrong.** The wire holds one ordinary tree per page. A shadow tree attached by script
never reached it (the host stayed blank), and a declarative one (`<template shadowrootmode>`) was
read as ordinary children whose `<style>` applied to the whole document.

**What changed** (conversion tooling only; no runtime code, no scoring change).
- `tools/titan/shadow-flatten.mjs` (new) `shadowFlattenFixture`: a page with a shadow tree is loaded
  in the headless browser the extraction already uses, its flat tree is read with every element's
  computed style, and it is written back as a plain page with inline styles. That page goes through
  the unchanged `extractFixture`.
- `tools/titan/shadow-flatten-page.mjs` (new) `snapshotFlatTree`, `pinFlatTree`: the read and the
  write. Only declarations that differ from the bare copy are written. Computed values are kept
  (`auto`, `50%`), not this browser's pixels, except on pseudo-elements, where the browser only
  offers resolved values.
- `tools/titan/shadow-counter-scope.mjs` (new) `scopeCounterStyles`: `@counter-style` names are per
  tree, so shadow ones become `<name>-shadow-<k>`.
- `tools/titan/shadow-flatten-live.mjs` (new): `frameAndSettle` (canvas frame, waits until the root
  drops `reftest-wait`, at most 4 s), `hasClosedRoot`, `undeliverablePseudo`, and `readVisitedColours`
  (script cannot see `:visited` colours; the browser's debugging protocol can, and the reference
  shows them).
- `extract-fixture.mjs` `main()`: call site; a flattened page skips the post-load overlay and the
  bidi bake, and gives its flat source to the counter bake. `post-load-extract.mjs`: `getBrowser`
  is exported.
- Refused by name, fixture left as before: closed shadow roots (a literal mode from the source, any
  other from the browser's protocol), pages that never drop `reftest-wait`, rules for pseudo-elements
  other than before/after/marker, generated content on `<html>` or inside a link, view transitions,
  top layer, running animations, scrolled elements, adopted or unreadable sheets (`@import` over
  file:// included), pages that change between two reads, values that cannot be reproduced.
- A fault in the page gives `[shadow: errored — ...]`; the static fixture is still written and the
  other passes still run.

**Proof.**
- `node --test tools/titan/shadow-flatten.test.mjs`: 11 pass, 8 of them on real corpus pages in the
  browser (skipped where the corpus or the bucket index is absent).
  `node --test tools/titan/shadow-flatten-synthetic.test.mjs`: 12 pass, on small pages written to a
  temporary folder; 2 of them run the real extraction command. They skip where no browser is
  installed (CI), so CI does not exercise this pass beyond the two pure tests.
- Seen failing with the fix removed: 9 mutations of the first version, 22 more after the check (list
  below), each restored.
- Existing tests, first version (extract-fixture*, post-load, bidi, counter-*, view-transition,
  section-runner, aggregate, browser-ref) plus the new file: 997 run, 978 pass, 0 fail, 19 skipped. The skipped ones
  are the older live tests, so those paths were NOT exercised here. No pinned test was changed.
- Web probe of the final code (run id l2e, 34 shadow tests; scores and converted documents identical
  to l2d, the version that was checked), web against Chrome's picture:
  - fail -> pass: scope-part .7946 -> 1, scope-visited .876 -> 1, scope-implicit-006-print -> 1,
    access-from-shadow-dom .9925 -> 1, fallbacks-in-shadow-dom .8821 -> 1, override-in-shadow-dom
    .9816 -> 1, shadow-dom-part .9925 -> 1, nth-child-in-shadow-root .9749 -> 1,
    nth-child-of-in-shadow-root .97 -> 1.
  - already passing, none lower: layer-slotted-rule and revert-layer-004/013/014 stay .999;
    counter-list-item-slot-order .9514 -> 1, attr-in-slotted .9732 -> 1,
    display-contents-shadow-host-whitespace .9926 -> 1; the rest stay at 1.
- No native build was made (no native code changed) and no native picture was seen. Every native
  prediction below is a reading of the new document against the runtime code.

**Blast radius** (script, all 1435 tests of wave56-open): 27 pages build a shadow tree, 25 documents
change; those are carriers.json, the same list for wire and all three platforms. Unchanged because
refused: auto-name-from-id-shadow (view transition), lang-pseudo-class-across-shadow-boundaries
(closed root). Pages without a shadow tree leave at the first check.

**Predicted cells.**
| cells | sure |
|---|---|
| web: the 9 above | proven by the probe |
| ios + android: the 4 counter-style tests | high (same shape as the cssom `-invalid` pages that pass) |
| ios + android: nth-child-in-, nth-child-of-in-shadow-root | high (two or three coloured lines) |
| ios + android: scope-implicit-006-print, scope-part | medium |
| android: featureless-002, -003, -004 | medium (the hidden red box and the 100x100 stand-ins are gone) |
| ios + android: scope-visited | not predicted (coloured inline spans inside links) |

**Risks.**
- Documents of cells that pass today change on the natives too, among them rows the plan wanted
  unmoved. Look first at counter-list-item-slot-order (nested `<ol>`, passes today at .952 with the
  wrong content) and text-decoration-propagation-shadow (its empty `<p>`s no longer say
  `Height: 0`; the native collapse-through rule accepts a missing height, but this is by reading).
- scope-shadow-sharing was not scored and now is, so three cells join the denominator. Web is 1;
  the natives were not judged.
- Six further shadow tests are in bucket A but not in the wave56-open list, so not carriers. If a
  later corpus includes them: counter-slot-order .9718, remove-slotted-with-whitespace-sibling,
  nth-last-child(-of)-in-shadow-root and part-pseudo 1 on web, but counter-slot-order-scoping FAILS
  on web (.9009): the web runtime puts a `::before` on its own line in a plain div.
- Extraction opens two extra browser pages per shadow test.

### After the check: the six minor remarks, all fixed
1. Host inside a visited link: "inside a link" is now carried down the flat tree. Generated content
   inside a link is refused, because its painted colour is not read.
2. Other pseudo-elements: refused by name; `html::before` and the like too.
3. Closed root with a computed mode: found through the browser's protocol; page faults are caught in
   `shadowFlattenFixture`, not in `main()`, so the call site stays one line.
4. `reftest-wait`: honoured, with a refusal after 4 s. (The remark says the reference capture waits
   for it; it does not. The view-transition bake does, and its limit is used here.)
5. `display` on empty elements: no longer written on void, form, replaced, `<col>` and SVG/MathML
   elements. An empty one is read as on any other page.
6. Missing tests: added. Mutations that now fail a test: shorthand skip, textNeedsIt, slot fallback,
   take-back, link flag, link and root pseudo refusals, empty-by-tag, animation, scroll, stability,
   adopted sheet, counters(), pseudo-element gate and its media check, run-time closed root, both
   halves of reftest-wait, fontFaces, fault catch, post-load gate, bidi gate.
Effect on bucket A (all 159 shadow tests, flat documents compared before and after): only 4 change,
all from flattened to refused, none in wave56-open: slotted-placeholder, slotted-file-selector-button,
slotted-details-content (they lost their styling before), and shadow-at-import. That last one was
flattened CORRECTLY before; its imported sheet cannot be read over file://, so nothing can show that
it styles no other pseudo-element. carriers.json re-measured against wave56-open: the same 25.

## Dropped units
None.

## For the next wave
- scope-implicit-005-print natives stay failing: the margin collapse planner gives up when a sibling
  has children. Needs L12 U2-sibling-p.
- Web: `::before` text on its own line in a plain div (counter-slot-order-scoping).
- pseudo-element-with-slotted-anchor (.9376 web) is refused: the anchored `::after` size and
  position cannot be reproduced.
- The lane tree script does not copy the ignored `tools/titan/wpt-buckets.json`; the web probe needs
  it, so it had to be copied by hand.

STATUS: COMPLETE
