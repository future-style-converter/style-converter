#!/usr/bin/env node
//
// tools/titan/post-load-extract.mjs — wave-16 POST-LOAD extraction mode.
//
// THE EXTRACTION WALL, CROSSED: the static extractor (extract-fixture.mjs)
// parses test HTML without executing scripts, so every test whose visual
// output depends on post-load script execution (style mutation, top-layer
// promotion, script-driven scroll) renders its PRE-mutation state. wave-15
// made that honest by score-excluding EXTRACTION_WALL_TAGS tests
// (inject-wpt-block.mjs); this module makes a subset of them SCORABLE again
// by actually delivering the post-script state:
//
//   1. load the TEST page (not the ref) in headless Chromium — the same
//      browser, launch flags, canvas frame, font pins, and settle sequence
//      the browser-ref capture uses (capture-browser-ref.mjs), so computed
//      geometry is snapshotted under the identical rendering contract;
//   2. after load + fonts.ready + double-rAF settle, snapshot per-element
//      COMPUTED state (getComputedStyle over a deliberately enumerated
//      box-relevant property set, POST_LOAD_COMPUTED_PROPERTIES below) plus
//      getBoundingClientRect as a cross-check, walking the DOM with the
//      SAME traversal identity the static extractor uses;
//   3. computed values OVERRIDE the statically-parsed properties per
//      element (computed px are absolute, so they land as plain px
//      declarations the converter already handles); static-only content
//      (`_text`, the synthetic `__body`/`__text` components) keeps the
//      static path. wave-29 S-RC5: `_pseudo` left that list — a pseudo bag
//      is a SELECTOR-MATCH RESULT over the element's attributes, and a
//      class-only mutation (the commonest WPT dynamic-reftest shape) changes
//      it without changing structure, so the bags are re-derived from the
//      settled DOM through the same serialize → re-extract round-trip the
//      structure path uses (see the S-RC5 banner);
//   4. the fixture is stamped `_wpt.postLoadExtracted: true`; the
//      wpt-buckets.json `requires-script-mutation` tag stays untouched for
//      provenance, and inject-wpt-block's applyNaScoreGate re-scores the
//      test on the stamp (the wall was the inability to deliver the
//      post-script state; now delivered).
//
// SCOPE BOUNDARY (documented, enforced, not silent):
//   - TIME-STABLE ONLY. WPT dynamic reftests settle synchronously on load
//     (mutate in <script> or onload, then paint once). Tests with timers /
//     rAF loops / running transitions of box properties are NOT time-stable
//     — detected by the settle-stability check (two snapshots 100 ms apart
//     must be IDENTICAL), which bails to the static path and keeps the
//     wave-15 exclusion.
//   - NO TOP LAYER. showPopover()/showModal()/requestFullscreen() promote
//     elements into the browser's top layer, where the rendered output
//     (::backdrop boxes, top-layer paint order, overlay-transition
//     retention) lives OUTSIDE per-element computed style — a snapshot of
//     the element's own properties cannot represent it (measured: the
//     overlay-transition-backdrop pair's whole signal is a green ::backdrop
//     on an otherwise visibility:hidden element). Declined by static source
//     scan (TOP_LAYER_API_RX) BEFORE launching a browser; conservative on
//     purpose — a runtime :popover-open probe would MISS the post-hide
//     overlay-transition state that keeps an element in the top layer.
//   - STRUCTURAL MUTATION → STRUCTURE RE-EXTRACTION (wave 20). appendChild /
//     createElement / removeChild mutations change the component TREE, not
//     just property values, so the computed overlay has no static counterpart
//     to land on. The element-mapping cross-check still detects the drift —
//     but for tests wall-tagged `requires-script-mutation` the former bail
//     branch is now the TRIGGER: the live post-script DOM is serialized
//     (body outerHTML + original head, scripts stripped) and fed through the
//     SAME extract-fixture.mjs pipeline via its `htmlOverride` input, so
//     created nodes become first-class components and removed nodes vanish.
//     The 34-property state bake then re-runs against the same live page,
//     mapped by a SECOND traversal walk whose static side is the serialized
//     DOM — which matches the live DOM by construction (it was generated
//     from it). Fixtures produced this way carry BOTH honesty stamps:
//     `_wpt.postLoadExtracted` and `_wpt.structureExtracted`. Mismatches on
//     tests NOT tagged `requires-script-mutation` (e.g. scroll-only walls,
//     --force runs) keep the wave-16 bail — the trigger is scoped to the
//     population whose wall IS structural mutation.
//   - NO SCROLL OFFSETS. The IR has no scroll-position model; if any
//     element (or the document) sits at a non-zero scroll offset after
//     settle, the visual state depends on it and we bail.
//   - NO PRE-ALIGNMENT ANCHOR INSETS (wave 29). The bake's premise is that
//     an out-of-flow box's CSSOM resolved inset IS its used inset. For
//     ANCHOR-ALIGNED boxes that premise fails: Chromium applies the
//     anchor-center alignment shift during layout and never folds it back
//     into the serialized value, so `left` can resolve "6px" on a box that
//     paints 24px in. anchorInsetMismatch measures resolved-vs-painted per
//     anchored box and bails (`anchor-inset-undeliverable`) rather than
//     stamping a fixture "delivered" with the box in the wrong place.
//     Wave 58 writes the PAINTED place instead (anchor-painted-places.mjs)
//     and bails only for a box without one in px.
//     Scoped to anchor-flavoured alignment so no pre-wave-29 population
//     changes behaviour.
//
// ACTIVATION (opt-in): extract-fixture.mjs's CLI invokes this module only
// when POST_LOAD_EXTRACT=1 (or --post-load) is set AND the test carries an
// EXTRACTION_WALL_TAGS tag in wpt-buckets.json's notApplicable map — the
// exact population whose scores the wall gate excludes. This module's own
// CLI does the same end-to-end for an explicit test list (the proving set).
//
// Usage:
//   node tools/titan/post-load-extract.mjs <relative-test-path>...
//   POST_LOAD_EXTRACT=1 node tools/titan/extract-fixture.mjs <paths>...
//
// Exit codes: 0 — every input handled (extracted OR an expected
// decline/bail); 1 — at least one hard error (browser/IO failure).

import puppeteer from 'puppeteer';
import { promises as fs } from 'node:fs';
import { resolve, dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

// The static extractor's own building blocks — reusing them (not copies) is
// what guarantees the browser walk and the static walk can't drift apart.
import {
  stripComments, documentCss, extractLinkedStylesheets, parseCss,
  bodyHoldsItems, collectStyledTags, extractBodyTreeNested, documentBodyAttrs, documentTagAttrs, propsForElement,
  HEAD_ONLY_TAGS, INLINE_MERGE_TAGS,
  // fix 5: the non-XHTML-namespace marker the serializer stamps and
  // buildNode() gates `_tag`/`_attrs` on — ONE constant, two consumers.
  FOREIGN_NS_MARKER_ATTR,
  extractFixture, writeFixturePair,
} from './extract-fixture.mjs';
// The ONE canonical fixture-stem derivation (wave-21 collision fix): the
// overlay/structure paths reconstruct component ids as `<stem>__N…` and must
// use the SAME subdir-encoded stem extractFixture seeded buildComponents
// with — see the two derivation sites in postLoadAugmentFixture.
import { fixtureStem } from './safe-name.mjs';
// Source reads without the byte order mark — the SAME reader the static pass uses, or the two walks would differ by one text run.
import { readSource } from './read-source.mjs';
// wave 56: a script that changes only TEXT is found by comparing the two documents' text lists.
import { documentTexts, textMismatch } from './post-load-own-text.mjs';
// wave 56: text a script put under <html>, beside the body.
import { HTML_TEXT_PROPERTIES, inPageHtmlText, insertHtmlText } from './post-load-html-text.mjs';
// wave 58: the text decoration a script changed, and one way of changing a class the bucketer does not know.
import { switchesSheets } from './document-sheets.mjs';
import { DECORATION_PROPERTIES, assignsClassList, overlayDecoration } from './post-load-decoration.mjs';
// The browser-ref capture's rendering contract: same launch flags, same
// 358-wide unpadded white canvas, same Inter face embed + line-height pin —
// computed geometry must be measured under the environment the ref PNGs
// (and the harness captures) are produced in, or every overridden inset
// would carry a systematic offset (corpus-v4.1 font-pin lesson).
// wave-25 round 3: the frame sheet + the viewport numbers are IMPORTED, not
// re-typed. The old hand-copied literal here still injected the pre-CAL-RC1
// `:where(body){padding:16px}` at viewport 390 while the ref had already
// moved to a zero-pad 358-wide render — a silent 32px surplus in every
// viewport-relative computed value this module bakes.
import {
  BROWSER_LAUNCH_ARGS, canvasFrameCss,
  REF_RENDER_WIDTH, REF_RENDER_MIN_HEIGHT,
} from './capture-browser-ref.mjs';
// The scoring authority's wall-tag set — activation must use the EXACT tags
// the gate excludes on, or the two would disagree about which tests need
// post-load delivery.
import { EXTRACTION_WALL_TAGS } from './inject-wpt-block.mjs';
// wave-56: the two halves of the caret family — the quoted-`>` escape (the
// static walk below must read the same document extractFixture did) and the
// steady block caret's bake.
import { escapeQuotedAngles } from './meta-quoted-gt.mjs';
// The one depth limit the static walk and both in-page walks must agree on.
import { BODY_WALK_MAX_DEPTH } from './walk-depth.mjs';
// wave-57: the used place of a generated box that hangs on an anchor.
import { bakePseudoPlaces } from './post-load-pseudo-insets.mjs';
import { inPageAnchoredBoxes, placesByAnchor } from './anchored-boxes.mjs';
import { readAreaPlaces } from './post-load-area-places.mjs'; // wave 58
import { inPageBlockCaret, bakeBlockCaret } from './block-caret-bake.mjs';
// wave-57 L2 U5: an unstyled text input keeps its native look and its placeholder.
import { applyPlaceholderInk, bareFieldSuppression, readBareField } from './text-field-bake.mjs';
// wave 58: declarations a script changed outside the computed list below (text-decoration, gap rules, …).
import { adoptLiveBags } from './post-load-live-bags.mjs';
// wave 58: the same rule for a plain button; and which inset an over-constrained box obeys.
import { bareButtonSuppression, readBareButton } from './bare-button-bake.mjs';
import { obeyedInsets } from './used-inset-side.mjs';
import { unscrollPage } from './scroll-bake.mjs';           // wave 58: scrolled boxes
import { inPageFloatsWrap } from './scroll-bake-page.mjs';
import { lowerTopLayer, prepareTopLayerPage, settleTopLayerPage, stampFrame } from './top-layer-bake.mjs'; // wave 58: dialogs, popovers
import { flattenDepth } from './depth-flatten.mjs';
import { authorStyleUrls } from './live-style-urls.mjs';
import { layCaret } from './line-caret-bake.mjs';            // wave 58: a bar or underscore caret
import { readLinkInk } from './ink-colours.mjs'; // wave 58: the colours a visited link is painted in
import { dropAnchorAlignment, placeAnchoredBoxes } from './anchor-painted-places.mjs'; // wave 58 (L17)
import { isKeptPhrase, noteKeptPhrases } from './kept-phrases.mjs';
import { placeCutAnchoredBoxes } from './anchor-strip-places.mjs'; // wave 59: anchored boxes in columns
import { longhands } from './cascade-order.mjs';
import { asked, outlivesNarrowPass, partHasText } from './live-pass-scope.mjs';
import { emptyUnshown } from './unshown-content.mjs';
import { foldWordBreaks } from './word-breaks.mjs';
import { gradientToKeep, keepsPicture } from './gradient-shorthand-keep.mjs'; // wave 57: a lone gradient outlives its shorthand

const __filename = fileURLToPath(import.meta.url);
const __dirname  = dirname(__filename);
const REPO_ROOT  = resolve(__dirname, '..', '..');
// Same corpus root override the other titan tools honour (unit tests point
// WPT_DIR at scratch corpora).
const WPT_DIR    = process.env.WPT_DIR ?? join(REPO_ROOT, 'tools', 'wpt');

// ── The enumerated computed-property set ─────────────────────────────────────
//
// DELIBERATE enumeration (not "all of getComputedStyle") — every entry has a
// reason to exist, and everything NOT here deliberately keeps its static
// value so the overlay stays reviewable. All values come back from Chromium
// as resolved/used values (px lengths, rgb() colors) that the converter's
// existing primitive parsers already handle.
export const POST_LOAD_COMPUTED_PROPERTIES = [
  // The css-position lane's subject: what the mutation scripts change.
  'position',
  // Insets — resolved to USED px for out-of-flow boxes (CSSOM resolved-value
  // rules), which is exactly the "hypothetical static position" answer the
  // dynamic-change family exists to test. 'auto' (statically-positioned
  // elements) is delete-not-write, see WRITE_RULES.
  'top', 'right', 'bottom', 'left',
  // Used size in px — expressed in the element's OWN box-sizing basis
  // (MEASURED in headless Chromium: `box-sizing:border-box; height:100px;
  // border-top:50px` reports height "100px" — the border-box size — while
  // the content-box twin with the same markup reports its content 100px).
  // `box-sizing` below rides along so the basis is always explicit and the
  // runtime re-interprets the number exactly as the browser meant it.
  'width', 'height', 'box-sizing',
  // Box construction — margins/padding always resolve to px; needed because
  // scripts mutate them (block-axis-constraint mutates borders) and because
  // width/height above are content-box measures.
  'margin-top', 'margin-right', 'margin-bottom', 'margin-left',
  'padding-top', 'padding-right', 'padding-bottom', 'padding-left',
  // Border WIDTH per the task's box-relevant set — plus STYLE and COLOR per
  // side, because the merge strips conflicting `border`/`border-*`
  // shorthands from the static bag (SHORTHAND_CONFLICTS): stripping a
  // shorthand while only re-writing widths would silently drop the ink.
  'border-top-width', 'border-right-width', 'border-bottom-width', 'border-left-width',
  'border-top-style', 'border-right-style', 'border-bottom-style', 'border-left-style',
  'border-top-color', 'border-right-color', 'border-bottom-color', 'border-left-color',
  // The pass/fail ink of virtually every reftest (green vs red).
  'background-color',
  // Scripts toggle transforms in the wider wall corpus; computed matrix()
  // is absolute. 'none' is delete-not-write.
  'transform',
  // RC-A5a (wave 19): self-alignment — the css-flexbox dynamic-change
  // family mutates it (abspos/dynamic-align-self-001: `child.style.alignSelf
  // = 'start'` after load). The baked USED insets already encode the
  // post-mutation position, but the STALE static declaration lingered
  // underneath ('align-self: end' survived the overlay) and a runtime that
  // gives self-alignment priority over the baked insets faithfully rendered
  // the PRE-mutation state (wave18-final: web-ref 0.999 / ios-ref 0.997 /
  // android-ref 0.9416 on the same fixture). Snapshotting the computed
  // keyword delivers the post-script value to every runtime and displaces
  // the stale key. 'auto' (the css-align-3 §6.1 initial) is delete-not-write.
  'align-self',
  // display gates box generation (script-driven display flips are a whole
  // wall family); overflow-x/y as LONGHANDS (the single `overflow` static
  // shorthand is stripped); z-index orders the overlapping boxes these
  // tests paint ('auto' is delete-not-write).
  'display', 'overflow-x', 'overflow-y', 'z-index',
  // wave-24 B-RC4: the css-lists dynamic family's subjects. Both are
  // INHERITED (CSS Lists 3 §3), and the mutation is typically made on an
  // ANCESTOR — css-lists/change-list-style-position-003 runs
  // `document.body.style.listStylePosition = "inside"` after load, so no
  // element the static extractor can see ever declares it, and the marker
  // stays `outside` in the fixture while the ref paints it `inside`.
  // Snapshotting the COMPUTED value delivers the inherited post-script
  // state to every element that actually renders a marker. Both are
  // delete-not-write at their CSS-initial values (MEASURED in the pinned
  // headless Chromium against both css-lists change-* tests: a plain
  // `<div>`/`<body>` reports `list-style-type: disc` /
  // `list-style-position: outside`), so the ~all non-list elements of the
  // corpus gain no key and the overlay stays reviewable — while a `<ol>`
  // (computed `decimal`) or an `inside` marker writes explicitly.
  'list-style-type', 'list-style-position',
  // wave-25 BD-RC4: the corner radii. filter-effects/
  // backdrop-filter-border-radius-change is the motivating test — it declares
  // `border-radius: 75px` (and 5px on the inline twin), then on a
  // double-rAF after load rewrites BOTH to 150px. The static extractor only
  // ever sees the pre-mutation 75px/5px, so the capture painted the wrong
  // corners against a ref drawn at 150px. Computed corner radii resolve to
  // absolute px per corner, so snapshotting them delivers the post-script
  // state to all three runtimes.
  // MEASURED in the pinned headless Chromium (probe over a plain div, a
  // `border-radius:75px` div, a `50%` div, an elliptical
  // `border-top-left-radius:10px 20px` div and a `border-radius:5px` span):
  // the plain div reports '0px' on all four corners; `75px` reports '75px';
  // a percentage stays '50%' (runtime-resolved, exactly like every other
  // percentage in the IR); an elliptical corner reports the two-value
  // '10px 20px' form. All of those are shapes the border-radius parser
  // already accepts, and only '0px' is delete-not-write (below).
  'border-top-left-radius', 'border-top-right-radius',
  'border-bottom-right-radius', 'border-bottom-left-radius',
  // wave-58 L21: the SHAPE of those corners (css-borders-4). filter-effects/
  // backdrop-filter-corner-shape-change sets `corner-shape: scoop` from a
  // double-rAF after load, so no static declaration of it exists.
  'corner-top-left-shape', 'corner-top-right-shape',
  'corner-bottom-right-shape', 'corner-bottom-left-shape',
  // wave-40 lane T1: `transform-style` — the ANCESTOR property that decides
  // whether a 3D subtree flattens, and therefore whether a descendant's
  // `backface-visibility: hidden` hides it.
  //
  // `transform` is already in this list, so a script that swaps a 3D
  // transform in gets its matrix baked — but the transform-style that makes
  // that matrix compose with the child's, instead of flattening it away, was
  // NOT captured, and the two are only meaningful together. MEASURED on
  // wave39-final's css-transforms/backface-visibility-hidden-animated-001
  // and -002: post-load delivered `#flip`'s animated
  // `matrix3d(-1,0,0,0, 0,1,0,0, 0,0,-1,0, 0,0,0,1)` (= rotateY(180deg)) but
  // dropped the `.flip` rule's `transform-style: preserve-3d`, so `#back`
  // (its own rotateY(180deg) + `backface-visibility: hidden`) flattened into
  // the parent's plane instead of composing to identity — the capture came
  // out BLANK (ink 0.00 % against the ref's 8.55 %) and tripped the presence
  // + coverage-ratio vetoes on all three platforms.
  //
  // `flat` is the css-transforms-2 §7 initial value and is what the pinned
  // headless Chromium reports for every element that does not opt in, so it
  // is delete-not-write below: only a genuinely 3D-preserving element gains
  // the key, and the overlay stays reviewable.
  'transform-style',
  // wave-44 lane H2 — `color`, the INVERSE of wave-44 U5's display-contents
  // repair, and the property that repair regressed.
  //
  // U5 taught the static matcher the real `<body …>` attribute bag so a
  // script-ADDED body class (display-contents-dynamic-before-after-001) would
  // match through the post-load pseudo re-derivation. The same widening also
  // made the STATIC bake see a body class the script REMOVES:
  // css/selectors/invalidation/sheet-going-away-002 authors
  // `<body class="red">` + `.red p { color: red }`, then clears the class and
  // removes the sheet on load — test and ref both demand green. Post-U5 the
  // static bake matched `.red p` and stamped `color: red`, and nothing
  // downstream repaired it because `color` was not in this list.
  //
  // MEASURED (pinned headless Chromium, this test, pre-fix fixture): the very
  // same snapshot bag already carried the live green — `border-*-color` came
  // back `rgb(0, 128, 0)`, which is `currentColor` resolved against the live
  // `color`. So the browser had rendered green, the bag proved it, and only
  // the ink the reftest actually grades was left on the stale static value.
  // Snapshotting `color` closes that: what Chromium computed wins.
  //
  // REPAIR-ONLY (see WRITE_RULES): unlike every entry above, this one never
  // INTRODUCES a key — it only overwrites a `color` the static bake already
  // asserted. `color` is inherited with a non-empty computed value on every
  // element in the corpus (`rgb(0, 0, 0)` by default), so an unconditional
  // write would stamp a colour onto every component of all 1,188 delivered
  // post-load fixtures, and a `deleteWhen: 'rgb(0, 0, 0)'` rule would be
  // WRONG for an inherited property (an explicit `color: black` under a red
  // ancestor would be deleted and then inherit red). Repair-only is the shape
  // that fixes the stale bake and changes nothing else. Wave 52 (lane L11)
  // adds ONE introduce route on top — only where the computed colour differs
  // from the parent element's (proof of a cascaded declaration); see the
  // `color` entry in WRITE_RULES and introducesOverParent.
  'color',
];

// What the walker reads per element: the overlay's own list, plus the computed
// background image, which overlayComputedOnComponent only consults when it has
// to delete a gradient shorthand (gradient-shorthand-keep.mjs).
const WALKED_PROPERTIES = [...POST_LOAD_COMPUTED_PROPERTIES, 'background-image', ...DECORATION_PROPERTIES];

// Per-property write rules for the merge. Default (not listed) = write the
// computed value unconditionally. The listed exceptions encode "the computed
// default carries no declaration" — writing them would bloat every component
// with noise; but the matching STATIC key is still DELETED so a stale
// pre-mutation value can never linger underneath.
//
// Rule kinds:
//   deleteWhen  — this computed value carries no declaration: delete the
//                 static key, write nothing.
//   requirePx   — only a concrete px used value is bakeable; anything else
//                 deletes the static key.
//   repairOnly  — (wave-44 lane H2) LIVE-WINS REPAIR, never introduction:
//                 write the computed value ONLY when the static bake already
//                 asserted this key, and leave components without one
//                 untouched. For a property that is inherited and always has
//                 a computed value, this is the only shape that can correct a
//                 provably-wrong static bake without stamping a key onto
//                 every component in every post-load fixture.
export const WRITE_RULES = {
  top:        { deleteWhen: 'auto' },   // static-position boxes: no inset declaration
  right:      { deleteWhen: 'auto' },
  bottom:     { deleteWhen: 'auto' },
  left:       { deleteWhen: 'auto' },
  'z-index':  { deleteWhen: 'auto' },   // auto = unstacked, not "0"
  transform:  { deleteWhen: 'none' },   // none = no transform declaration
  // RC-A5a: 'auto' is align-self's initial value (css-align-3 §6.1 — defer
  // to the parent's align-items) and carries no declaration; but the static
  // key is still deleted so a stale pre-mutation keyword cannot linger.
  'align-self': { deleteWhen: 'auto' },
  width:      { requirePx: true },      // 'auto' (e.g. display:none) → delete
  height:     { requirePx: true },
  // wave-24 B-RC4: the CSS-initial values of the two list properties (CSS
  // Lists 3 §3.1/§3.2 — `disc` and `outside`), MEASURED as what Chromium
  // reports for a non-list element in the pinned headless build. They carry
  // no declaration, so writing them would stamp a list-marker property onto
  // every div in the corpus; the matching static key is still DELETED so a
  // stale pre-mutation `list-style-position: outside` cannot linger under a
  // script that switched it (the whole change-list-style-position-003
  // failure mode).
  'list-style-type':     { deleteWhen: 'disc' },
  'list-style-position': { deleteWhen: 'outside' },
  // wave-25 BD-RC4: '0px' is the CSS-initial corner radius (CSS Backgrounds 3
  // §5.1 — initial `0`), and it is what the pinned headless Chromium reports
  // for every un-rounded element (MEASURED, see the property list above). The
  // overwhelming majority of the corpus is square-cornered, so writing it
  // would stamp four radius keys onto essentially every component and drown
  // the overlay diff. Delete-not-write keeps the fixture reviewable while
  // still removing any stale static key — which is exactly what
  // backdrop-filter-border-radius-change needs when a script rounds a corner
  // that started square, and the inverse (a script SQUARING a rounded corner)
  // would otherwise leave the authored 75px standing.
  'border-top-left-radius':     { deleteWhen: '0px' },
  'border-top-right-radius':    { deleteWhen: '0px' },
  'border-bottom-right-radius': { deleteWhen: '0px' },
  'border-bottom-left-radius':  { deleteWhen: '0px' },
  // wave-58 L21: `round`, the initial shape, as Chromium 155 computes it (every
  // keyword comes back as its superellipse).
  'corner-top-left-shape':     { deleteWhen: 'superellipse(1)' },
  'corner-top-right-shape':    { deleteWhen: 'superellipse(1)' },
  'corner-bottom-right-shape': { deleteWhen: 'superellipse(1)' },
  'corner-bottom-left-shape':  { deleteWhen: 'superellipse(1)' },
  // wave-40 lane T1: `flat` is the css-transforms-2 §7 initial value and what
  // the pinned headless Chromium reports for every element that has not opted
  // into a 3D rendering context, so writing it would stamp a key onto
  // essentially every component in every post-load fixture. Delete-not-write
  // keeps the overlay reviewable while still removing a stale static
  // `preserve-3d` that a script has since flattened.
  'transform-style': { deleteWhen: 'flat' },
  // wave-44 lane H2 — see the `color` entry in POST_LOAD_COMPUTED_PROPERTIES
  // for the measurement and why neither of the other two rule kinds fits.
  // The repair is deliberately unconditional ON PRESENCE rather than gated on
  // "the values differ": textual inequality is not semantic inequality for
  // colours (`green` vs the computed `rgb(0, 128, 0)` name the same ink), so a
  // differs? test would make the overlay do colour parsing it has no business
  // doing — while writing the resolved value is a semantic no-op exactly when
  // they already agree, and the repair when they do not.
  //
  // wave-52 lane L11 (brief colour-not-reaching-text F2) — repair-only could
  // not INTRODUCE `color` where the stale static bake never matched the live
  // rule: selectors/invalidation/nth-child-of-class (`p:nth-child(even of .c)
  // { color: green }`, the script toggles `.c` off p[3]) baked black onto the
  // pre-script matches __3/__5 (repaired, correctly) and NOTHING onto the live
  // matches __4/__6, so all three runtimes painted lines 5 and 7 black against
  // a green ref. `introduceWhenParentDiffers` adds exactly one route: write
  // the computed colour onto a component WITHOUT a static key iff it differs
  // from the PARENT element's computed colour. css-color-4 §3.2: `color` is
  // inherited, so a child whose computed value differs from its parent's has
  // one only through a declaration cascaded onto the child — precisely the
  // fact a stale bake misses, whatever the selector (the attribute-selector
  // twins the static parser rejects included). Both strings come from one
  // getComputedStyle serialisation, so textual inequality IS semantic
  // inequality here (the `green` vs `rgb(0, 128, 0)` objection above cannot
  // arise parent-vs-child). Guarded by UA_COLOURED_TAGS and by the fold mode
  // (see introducesOverParent).
  color: { repairOnly: true, introduceWhenParentDiffers: true },
};

// wave-52 lane L11 — tags whose computed colour comes from the UA sheet
// (`a:any-link` link colours — computed as UNVISITED for privacy, so a
// `:visited` ink can never be baked honestly; `button` / `input` / `select` /
// `textarea` buttontext / fieldtext; `mark` marktext; `hr` — html.css
// `hr { color: gray }`). The runtimes model these separately (e.g.
// extract-fixture's uaLink), so a parent-differs colour on them is UA ink,
// not an author declaration — never introduced. 17 post-load tests carry one
// of the first six (census postLoadTestsWithUaColouredTags); `hr` joined after
// the executed 277-test replay (replay-f2-all.json) showed it as the ONE
// UA-ink introduction outside them (css-pseudo/active-selection-057's empty
// <hr>, gray, no paint either way).
export const UA_COLOURED_TAGS = new Set(['a', 'button', 'input', 'select', 'textarea', 'mark', 'hr']);

/**
 * wave-52 lane L11 — may the overlay INTRODUCE `name` (no static key) on this
 * component? Only when the rule opts in, outside the absorbed-wrapper fold
 * (an absorbed <s>/<u>'s colour belongs to ITS run, never to the host), when
 * the parent's snapshot is known (a top-level element's parent is the body —
 * mergePostLoadIntoFixture passes its snapshot; no snapshot ⇒ no proof ⇒ no
 * write), off the UA-coloured tags, and when the two computed strings differ.
 */
export function introducesOverParent(rule, name, cmp, value, opts = {}) {
  // The rule must opt in (only `color` does).
  if (!rule?.introduceWhenParentDiffers) return false;
  // Fold mode: the absorbing host's own record already decided its colour.
  if (opts.onlyMissing) return false;
  // The parent's computed value — absent ⇒ inheritance cannot be ruled out.
  const parent = opts.parentStyles?.[name];
  if (typeof parent !== 'string' || parent === '') return false;
  // UA-coloured elements: their difference is UA ink, not a declaration.
  const tag = String(opts.tag ?? cmp?._tag ?? '').toLowerCase();
  // wave-58: a link of the live walk is the exception: its record holds the colour the page paints.
  if (UA_COLOURED_TAGS.has(tag) && !(tag === 'a' && opts.link)) return false;
  // Inherited + equal ⇒ nothing cascaded onto the child; different ⇒ it did.
  return value !== parent;
}

// Static shorthands the computed longhands displace. When the overlay writes
// any longhand of a family, the family's shorthand keys are deleted from the
// static bag — otherwise the runtime cascade could re-order them and the
// stale pre-mutation shorthand would win over the baked longhand. Documented
// loss: a `background` shorthand's non-color legs (image/position/…) are
// dropped; acceptable for the wall corpus (plain-color pass/fail ink) and
// visible in the fixture diff, not silent. Wave 57: a shorthand that is one
// gradient keeps it as `background-image` (gradient-shorthand-keep.mjs).
export const SHORTHAND_CONFLICTS = [
  'background', 'margin', 'padding', 'inset',
  'border', 'border-width', 'border-style', 'border-color',
  'border-top', 'border-right', 'border-bottom', 'border-left',
  'overflow',
  // wave-24 B-RC4: `list-style` expands to type + position + IMAGE. The
  // overlay now bakes the first two, so a surviving shorthand could
  // re-assert the stale pre-mutation position over them in the runtime
  // cascade — the exact failure the strip exists to prevent. Documented
  // loss, same class as `background`'s non-color legs: the list-style-IMAGE
  // leg is dropped (Chromium resolves it to an absolute file:// URL that
  // would defeat extract-fixture's asset inlining, so snapshotting it is
  // not an option). MEASURED scope of that loss on the pinned corpus: of
  // the 4,593 wall-tagged (post-load-eligible) tests, exactly 2 use the
  // `list-style` shorthand at all (css-contain/contain-style-dynamic-002
  // `inside decimal`, css-view-transitions/…/implicit-stacking-context
  // `none`) and NEITHER carries an image leg — both are strictly better
  // off with the baked longhands.
  'list-style',
  // wave-25 BD-RC4: `border-radius` expands to exactly the four corner
  // longhands the overlay now bakes — nothing is lost by stripping it, and
  // leaving it would let the stale pre-mutation `border-radius: 75px` win
  // over the baked `150px` corners in the runtime cascade (the precise
  // failure mode backdrop-filter-border-radius-change exhibits). NOT covered
  // by the existing 'border' entry: the `border` shorthand does not include
  // radius (CSS Backgrounds 3 §4.5), so the strip has to be named.
  'border-radius',
  // wave-58 L21: every spelling that sets a corner's shape, for the same reason.
  'corner-shape',
  'corner-top-shape', 'corner-right-shape', 'corner-bottom-shape', 'corner-left-shape',
  'corner-block-start-shape', 'corner-block-end-shape',
  'corner-inline-start-shape', 'corner-inline-end-shape',
  'corner-start-start-shape', 'corner-start-end-shape',
  'corner-end-start-shape', 'corner-end-end-shape',
];

// ── Top-layer decline (static source scan) ───────────────────────────────────
//
// The top-layer promotion APIs — the same atoms wpt-not-applicable.mjs's
// Rule 4 wave-15 widening matches. Their rendered output (::backdrop boxes,
// top-layer stacking, overlay-transition retention AFTER hidePopover()) is
// not representable as per-element computed properties, so post-load mode
// declines these before ever launching a browser. Source scan (not a
// runtime :popover-open probe) on purpose: an element mid overlay-hide
// transition is STILL rendered in the top layer while no longer matching
// :popover-open — the probe would extract a fixture that misses the whole
// signal and then dishonestly re-score it.
export const TOP_LAYER_API_RX =
  /\.(?:showPopover|hidePopover|togglePopover|showModal|requestFullscreen)\s*\(/;

/** Reason string when post-load mode must decline this test outright, else
 *  null. Currently the only decline class is top-layer promotion (scope
 *  boundary in the header); new classes must add themselves HERE so the
 *  decline stays a single reviewable list. */
export function postLoadDecline(html) {
  // Top-layer APIs anywhere in source (script bodies) — see TOP_LAYER_API_RX.
  if (TOP_LAYER_API_RX.test(html)) return 'top-layer-undeliverable';
  return null;
}

// ── Wall-tag activation lookup ───────────────────────────────────────────────
//
// wpt-buckets.json's notApplicable map is the tag source of truth (stamped
// by bucket-wpt.mjs from wpt-not-applicable.mjs's rules). Lazy-loaded and
// cached like extract-fixture's bucketIndex; absent file ⇒ empty map so unit
// tests can run without the index.
let _naIdx = null;
async function notApplicableIndex() {
  if (_naIdx) return _naIdx;                        // cached after first read
  const p = join(REPO_ROOT, 'tools', 'titan', 'wpt-buckets.json');
  try {
    _naIdx = JSON.parse(await fs.readFile(p, 'utf8')).notApplicable ?? {};
  } catch {
    _naIdx = {};                                    // optional in unit tests
  }
  return _naIdx;
}

/** Pure predicate: does this tag list cross the extraction wall? Exported so
 *  extract-fixture's CLI and the tests share ONE activation rule. */
export function hasWallTag(naTags) {
  // Non-arrays (missing entries) carry no tags — not wall-tagged.
  return Array.isArray(naTags) && naTags.some((t) => EXTRACTION_WALL_TAGS.has(t));
}

// (A6#13) `isWallTagged` — the wave-16 async convenience wrapper around
// hasWallTag — stood here with ZERO callers: the CLIs activate through
// shouldPostLoadExtractFor (below), whose route 1 IS hasWallTag, so the
// wrapper was a second name for the same rule. Deleted; hasWallTag remains
// the one exported pure predicate.

// ── Traversal identity: static side ──────────────────────────────────────────

/**
 * Flatten extractBodyTreeNested's nested tree into the pre-order list of
 * `{ path, tag }` entries, where `path` is the per-level kept-child index
 * chain. This is EXACTLY the identity buildComponents assigns ids from:
 * component `<stem>__2__0__1` ⇔ path [2, 0, 1] (buildComponents:
 * `tree.forEach((node, idx) => …)` at the top level, `children.forEach(
 * (child, i) => childId = `${id}__${i}`)` below), so a path maps 1:1 onto a
 * component without string parsing. The synthetic `__body`/`__text`
 * components have no tree node and therefore no path — they keep the static
 * path by construction. Exported for the mapping unit pins.
 */
export function flattenStaticPaths(tree, styledTags = null) {
  const out = [];
  // Pre-order walk mirrors buildComponents' emission order exactly.
  const recurse = (nodes, prefix) => {
    nodes.forEach((node, i) => {
      const path = [...prefix, i];                  // this node's id path
      out.push({ path, tag: node.tag, ...(styledTags && isKeptPhrase(node, styledTags) ? { phrase: true } : {}) }); // record identity
      recurse(node.children ?? [], path);           // then its descendants
    });
  };
  recurse(tree, []);
  return out;
}

/**
 * Build the static traversal identity for a test's HTML: same comment strip,
 * same stylesheet assembly, same styledTags merge guard, same maxDepth
 * nested walk that extractFixture → buildComponents uses. `readLinkedCss`
 * mirrors extractFixture's linked-stylesheet loop (http(s) skipped, missing
 * files tolerated) because styledTags — and therefore the inline-merge
 * filter — must see the SAME rule set the fixture was built from.
 */
export async function staticPathsForHtml(html, testAbs) {
  let cleaned = emptyUnshown(escapeQuotedAngles(stripComments(html))); // same pre-pass as extractFixture
  const allCss = await documentCss(cleaned, testAbs);   // the fixture's own sheets
  cleaned = foldWordBreaks(cleaned, allCss);
  const rules = parseCss(allCss);                   // the fixture's rule set
  // The SAME mergeCtx filter buildComponents applies (styledTags guard);
  // resolveWhiteSpace only affects text content, never the kept-child
  // filter, so omitting it cannot change traversal identity.
  const styledTags = collectStyledTags(rules);
  // Wave 60: but for a plain <span> in a flex container, which is a component there (holdsInlineItems). Left out here,
  // every later child got the values of its neighbour: a question was drawn in the blue of the "+" beside it.
  const ctx = { bodyAttrs: documentBodyAttrs(cleaned), htmlAttrs: documentTagAttrs(cleaned, 'html') ?? undefined };
  const resolveItems = (tag, attrs, ancestors, pos) => propsForElement(rules, tag, attrs, ancestors, pos, ctx);
  const tree = extractBodyTreeNested(cleaned, BODY_WALK_MAX_DEPTH, { styledTags, resolveItems, bodyItems: bodyHoldsItems(rules, ctx) });
  return { paths: flattenStaticPaths(tree, styledTags), rules };
}

// ── Traversal identity: browser side ─────────────────────────────────────────
//
// The in-page walker. Runs inside page.evaluate — everything it needs
// arrives via the serialized params object; it must stay dependency-free.
// It replicates the static walk's THREE filters element-for-element:
//   1. HEAD_ONLY_TAGS skipped at every depth (extractBodyTreeNested's Bug-5
//      filter — <script>/<style> nested in body never become components);
//   2. pure-inline mergeable children skipped (isPureInlineMergeable's four
//      conditions, translated to DOM terms: merge-tag list, zero attributes,
//      no ELEMENT children — comments were stripped on the static side, and
//      DOM childElementCount ignores them symmetrically — and tag not
//      directly targeted by a rule), with the wave-12 depth-0 nuance: the
//      LEADING run is absorbed into `__text` (skip), later inline elements
//      keep the component path (keep once a non-mergeable sibling was kept);
//   3. depth capped at BODY_WALK_MAX_DEPTH (the extractBodyTreeNested default buildComponents
//      uses).
// Per kept element it snapshots the enumerated computed properties, the
// bounding rect (cross-check + stability input), and the element scroll
// offsets (scroll guard input).
function inPageWalker(params) {
  // wave 58: the used margin under a box. With `height: auto` the margin of the last child comes out of the box
  // (CSS 2.2 §8.3.1); the height is about to be written as a number, which would hold that margin inside.
  const autoHeight = (box) => {
    try { return String(box.computedStyleMap().get('height')) === 'auto'; } catch { return false; } // the page may have replaced it
  };
  const bottomMargin = (box, cs) => {
    const own = parseFloat(cs.marginBottom) || 0;
    if (cs.display !== 'block' || cs.overflowY !== 'visible' || cs.position === 'absolute' || cs.position === 'fixed' || cs.float !== 'none'
      || parseFloat(cs.paddingBottom) || parseFloat(cs.borderBottomWidth) || parseFloat(cs.minHeight) || cs.writingMode !== 'horizontal-tb'
      || cs.columnCount !== 'auto' || cs.columnWidth !== 'auto' || !box.clientHeight || !autoHeight(box)) return own;
    for (let n = box.lastChild; n; n = n.previousSibling) {
      if (n.nodeType === 3 && n.data.trim()) return own;                    // the last line is text
      if (n.nodeType !== 1) continue;
      const ns = getComputedStyle(n);
      if (ns.display === 'none' || ns.position === 'absolute' || ns.position === 'fixed' || ns.float !== 'none') continue;
      if (/^(inline|contents|ruby|table-)/.test(ns.display)) return own;
      // A flex or grid item, a column box and the like keep the margin in: it came out only when both boxes end together.
      if (Math.abs(box.getBoundingClientRect().bottom - n.getBoundingClientRect().bottom) > 0.1) return own;
      const inner = bottomMargin(n, ns);
      return own >= 0 && inner >= 0 ? Math.max(own, inner) : own;           // negative margins add: not seen in the corpus
    }
    return own;
  };
  const { headOnly, inlineMerge, styledTags, maxDepth, propNames } = params;
  const records = [];
  const walk = (parent, prefix, depth) => {
    let kept = 0;          // index among KEPT children — the id/path basis
    let seenBlock = false; // wave-12 depth-0 leading-run marker
    for (const el of window.__kidsOf?.(parent) ?? parent.children) {   // kept-phrases.mjs
      const tag = el.tagName.toLowerCase();
      // Filter 1: head-only scaffolding never becomes a component.
      if (headOnly.includes(tag)) continue;
      // Filter 2: pure-inline mergeable — the DOM translation of
      // isPureInlineMergeable (see the walker banner for the mapping).
      const mergeable = inlineMerge.includes(tag)
        && el.attributes.length === 0
        && el.childElementCount === 0
        && !styledTags.includes(tag)
        && !window.__keptPhrases?.has(el);                 // wave 60: kept-phrases.mjs
      if (mergeable) {
        // Depth ≥ 1: absorbed into the parent's ownText — never a component.
        // Depth 0: absorbed into __text only while in the LEADING run.
        if (depth !== 0 || !seenBlock) continue;
      } else {
        seenBlock = true; // a kept non-mergeable ends the leading run
      }
      const path = prefix.concat([kept]);
      kept += 1;
      // The enumerated computed snapshot — resolved/used values from the
      // live post-script layout.
      const cs = getComputedStyle(el);
      const styles = {};
      for (const name of propNames) styles[name] = cs.getPropertyValue(name);
      // CSS 2.2 §17.4: `height` is the grid's, but Chrome's computed value counts the caption too. Written back as it is,
      // the rows of a calendar grew by the height of its title (wave 60).
      const captions = cs.display === 'table' ? [...el.children].filter((c) => c.tagName === 'CAPTION') : [];
      if (captions.length && cs.height.endsWith('px')) {
        const taken = captions.reduce((sum, c) => { const m = getComputedStyle(c); return sum + c.offsetHeight + parseFloat(m.marginTop) + parseFloat(m.marginBottom); }, 0);
        styles.height = `${Math.max(0, parseFloat(cs.height) - taken)}px`;
      }
      const under = bottomMargin(el, cs);
      if (under > (parseFloat(cs.marginBottom) || 0)) styles['margin-bottom'] = `${under}px`;
      // Rect cross-check: rounded to 2 dp so the stability comparison isn't
      // defeated by float formatting while still catching any real movement.
      const r = el.getBoundingClientRect();
      // wave-29 ANCHOR delivery probe. The whole bake rests on "for an
      // out-of-flow box, the CSSOM resolved inset IS the used inset". That
      // premise is FALSE for anchor-aligned boxes: MEASURED in the pinned
      // headless Chromium on css-anchor-position/anchor-center-overflow-001,
      // an `.anchored { inset: 6px; place-self: anchor-center }` box reports
      // resolved left "6px" while it PAINTS at 24px from its containing
      // block's padding edge — the anchor-center alignment shift is applied
      // during layout and never folded back into the serialized value. Baking
      // the resolved string would position the box 18px wrong and then stamp
      // the fixture "delivered". So measure the discrepancy here, where
      // offsetParent is reachable, and let the caller bail on it.
      //
      // Scoped to anchor-flavoured alignment ONLY (not every out-of-flow
      // box): `margin:auto` centering and plain `align-self:center` on
      // abspos produce the same kind of delta, and those populations have
      // been delivering since wave-16 — widening this probe to them would
      // retro-bail shipped work on an untested premise.
      let anchorInsetDelta = null;
      const oof = cs.position === 'absolute' || cs.position === 'fixed';
      if (oof) (window.__outOfFlow ??= {})[path.join('.')] = el;   // wave 59: anchor-strip-places.mjs measures some
      const anchorAligned = /anchor/i.test(cs.alignSelf) || /anchor/i.test(cs.justifySelf);
      // wave 58 (L17): a plain `justify-self: end` box is measured too, for a page that has a displaced anchored box
      // (anchor-painted-places.mjs). It never makes the page bail; a grid area is no padding edge, so none there.
      let selfInsetDelta = null;
      const opStyle = oof && el.offsetParent ? getComputedStyle(el.offsetParent) : null;
      const plainAligned = !anchorAligned && /end|center|right/.test(`${cs.alignSelf} ${cs.justifySelf}`)
        && opStyle && opStyle.position !== 'static' && !/grid/.test(opStyle.display);
      if (oof && (anchorAligned || plainAligned) && cs.top !== 'auto' && cs.left !== 'auto') {
        // Containing block padding edge — what top/left are measured from.
        // offsetParent is null for fixed-position boxes (and for boxes in a
        // display:none subtree), whose CB is the initial containing block:
        // its padding edge is the viewport origin, so 0/0 is correct.
        const op = el.offsetParent;
        let cbTop = 0, cbLeft = 0;
        if (op) {
          const orr = op.getBoundingClientRect();
          const ocs = getComputedStyle(op);
          cbTop  = orr.top  + parseFloat(ocs.borderTopWidth);
          cbLeft = orr.left + parseFloat(ocs.borderLeftWidth);
        }
        // The rect is the BORDER box; `top`/`left` position the MARGIN box.
        const paintedTop  = r.top  - cbTop  - parseFloat(cs.marginTop);
        const paintedLeft = r.left - cbLeft - parseFloat(cs.marginLeft);
        const delta = [
          +(parseFloat(cs.top)  - paintedTop).toFixed(2),
          +(parseFloat(cs.left) - paintedLeft).toFixed(2),
        ];
        if (anchorAligned) anchorInsetDelta = delta; else selfInsetDelta = delta;
      }
      // wave-57: where a positioned ::before / ::after ended up. null for an
      // element without one, so the settle comparison is unaffected.
      let pseudoPlaces = null;
      for (const role of ['before', 'after']) {
        const ps = getComputedStyle(el, `::${role}`);
        // `content: none|normal` and `display: none` generate no box.
        if (ps.content === 'none' || ps.content === 'normal' || ps.display === 'none') continue;
        if (ps.position !== 'absolute' && ps.position !== 'fixed') continue;
        pseudoPlaces = pseudoPlaces ?? {};
        pseudoPlaces[role] = { top: ps.top, left: ps.left, width: ps.width, height: ps.height };
        // wave-58: under position-area those insets count from a cell of the
        // anchor's grid; readAreaPlaces asks the browser for the box instead.
        if ((ps.positionArea ?? 'none') !== 'none') {
          pseudoPlaces[role].area = true;
          (window.__areaHosts ??= {})[path.join('.')] = el;
        }
      }
      // wave 58: where layout put a positioned box in its containing block
      // (used-inset-side.mjs). Nothing is claimed for a static offsetParent (a
      // table part or the body) and in a grid, whose AREA contains the box.
      const cb = oof ? el.offsetParent : null;
      const cbs = cb ? getComputedStyle(cb) : null;
      const place = cbs && cbs.position !== 'static' && !/grid/.test(cbs.display) ? {
        left: el.offsetLeft, top: el.offsetTop, width: el.offsetWidth, height: el.offsetHeight,
        cbWidth: cb.clientWidth, cbHeight: cb.clientHeight } : null;
      // wave-58: inside a link, and does the link lead to this very page (ink-colours.mjs)?
      const link = el.closest(':any-link');
      if (link) (window.__linkEls ??= {})[path.join('.')] = el;
      records.push({
        path, tag, styles, pseudoPlaces, place,
        ...(link ? { link: link.href === location.href ? 'self' : 'other' } : {}),
        rect: { x: +r.x.toFixed(2), y: +r.y.toFixed(2),
                width: +r.width.toFixed(2), height: +r.height.toFixed(2) },
        // Scroll guard inputs — the IR has no scroll-offset model.
        scrollTop: el.scrollTop, scrollLeft: el.scrollLeft,
        // null on every non-anchor-aligned element (the whole pre-wave-29
        // corpus), so the settle-stability JSON comparison is unaffected.
        anchorInsetDelta, ...(selfInsetDelta ? { selfInsetDelta } : {}),
        // wave-57 L2 U5: a text input also reports its ::placeholder colours.
        // Wave 60: of the other fields with one, the colours only (`inkOnly`, text-field-bake.mjs).
        ...((tag === 'input' || tag === 'textarea') && (el.type === 'text' || el.placeholder) ? { field: { ...(el.type === 'text' ? {} : { inkOnly: true }),
          color: getComputedStyle(el, '::placeholder').color,
          background: getComputedStyle(el, '::placeholder').backgroundColor,
        } } : {}),
      });
      // Filter 3: bounded recursion, same cap as the static walk.
      if (depth + 1 < maxDepth) walk(el, path, depth + 1);
    }
  };
  walk(document.body, [], 0);
  return {
    records,
    // wave-52 lane L11 — the BODY's computed colour: the parent snapshot of
    // every top-level record (the colour introduce route compares a child
    // with its parent; the body is never a record itself).
    bodyStyles: { color: document.body ? getComputedStyle(document.body).color : '' },
    // Document-level scroll — a scrolled viewport is equally undeliverable.
    docScrollTop:  document.scrollingElement ? document.scrollingElement.scrollTop  : 0,
    docScrollLeft: document.scrollingElement ? document.scrollingElement.scrollLeft : 0,
  };
}

// ── Cross-checks (pure, exported for unit pins) ──────────────────────────────

/** Settle-stability: two snapshots taken 100 ms apart must be IDENTICAL —
 *  any drift means a timer / rAF loop / running transition is still
 *  animating box state, i.e. the test is not time-stable and stays on the
 *  static path (scope boundary in the header). Deep equality via JSON: both
 *  snapshots are plain data produced by the same walker in the same order,
 *  so serialization is deterministic. */
export function snapshotsStable(a, b) {
  return JSON.stringify(a) === JSON.stringify(b);
}

/** wave-29 ANCHOR delivery cross-check (pure — exported for unit pins).
 *
 *  Reads the per-record `anchorInsetDelta` the walker measured (see its
 *  comment for the measurement and why it is scoped to anchor-aligned
 *  out-of-flow boxes) and answers ONE question: would baking the resolved
 *  insets put every anchored box where the browser actually paints it?
 *
 *  This is the honesty valve for the wave-29 wall extension. Admitting
 *  `requires-anchor-positioning-runtime` to EXTRACTION_WALL_TAGS makes the
 *  anchor population post-load ELIGIBLE, and a successful bake stamps
 *  `postLoadExtracted` — which re-admits the test to scoring on the claim
 *  that the input was delivered. Without this guard that claim would be
 *  false for the anchor-center-overflow family (MEASURED on 001 and 004: 36
 *  of the 96 anchored boxes in the raw DOM — 36 of the 48 that survive the
 *  walker's depth cap to become components — off by up to 50px) and the
 *  re-admitted tests would be scored as
 *  renderer failures for geometry the harness got wrong. Bailing keeps the
 *  wall exclusion, which is the honest outcome: not delivered, not scored.
 *
 *  Tolerance is half a device pixel — the same sub-pixel bar the rest of
 *  the pipeline uses; the walker already rounded to 2 dp.
 *
 *  @param {Array<object>} records walker records
 *  @param {number} [tol] max |resolved − painted| px before it is a mismatch
 *  @returns {string|null} null when deliverable, else a diagnostic string */
export function anchorInsetMismatch(records, tol = 0.5) {
  let probed = 0, bad = 0, worst = 0, worstPath = null;
  for (const r of records ?? []) {
    // null ⇒ not an anchor-aligned out-of-flow box; nothing to verify.
    if (!Array.isArray(r.anchorInsetDelta)) continue;
    probed++;
    // Worst axis decides — a box wrong on either axis is wrong.
    const d = Math.max(Math.abs(r.anchorInsetDelta[0]), Math.abs(r.anchorInsetDelta[1]));
    if (d > tol) bad++;
    if (d > worst) { worst = d; worstPath = (r.path ?? []).join('.'); }
  }
  // No anchored boxes probed, or every one lands where it resolves ⇒ the
  // resolved insets ARE the used/anchored offsets and the bake delivers.
  if (bad === 0) return null;
  return `${bad}/${probed} anchor-aligned boxes: resolved inset != painted offset ` +
         `(worst ${worst.toFixed(2)}px at path ${worstPath})`;
}

/** Element-mapping cross-check: the browser walk must agree with the static
 *  walk path-for-path AND tag-for-tag, in order. Any disagreement means the
 *  page's scripts mutated STRUCTURE (or the two walkers diverged on exotic
 *  markup) — either way the computed overlay would land on the wrong
 *  components, so the caller bails to the static path. Returns null when
 *  aligned, else a human-readable mismatch description (surfaced in logs). */
export function mappingMismatch(staticPaths, records) {
  // Count first: a script-inserted or -removed element shifts every later
  // sibling index, so a count mismatch is the common structural signal.
  if (staticPaths.length !== records.length) {
    return `element count: static ${staticPaths.length} vs browser ${records.length}`;
  }
  for (let i = 0; i < staticPaths.length; i++) {
    const s = staticPaths[i], b = records[i];
    const sKey = s.path.join('.'), bKey = b.path.join('.');
    // Same walk order ⇒ same path at the same rank; drift = structure moved.
    if (sKey !== bKey) return `path[${i}]: static ${sKey} vs browser ${bKey}`;
    // Same element kind at the same slot — tags are the identity cross-check.
    if (s.tag !== b.tag) return `tag@${sKey}: static <${s.tag}> vs browser <${b.tag}>`;
  }
  return null; // aligned — safe to overlay
}

// ── wave-20: post-load STRUCTURE extraction (the appendChild family) ────────
//
// The scope-guarded conversion of the element-mapping bail into a delivery
// path. Everything here is deliberately thin glue over extract-fixture.mjs —
// the serialized live DOM is just a different INPUT DOCUMENT for the exact
// static pipeline (extractFixture's htmlOverride), never a re-implementation.

// The one wall tag whose meaning IS structural mutation — the trigger scope.
// Scroll-only walls (requires-script-driven-scroll) and --force runs keep the
// wave-16 bail on mismatch: their drift is not the delivered capability.
export const STRUCTURE_TRIGGER_TAG = 'requires-script-mutation';

/** Pure trigger predicate: convert the mapping-mismatch bail into structure
 *  re-extraction ONLY when (a) the walks actually disagree (mismatch is a
 *  non-null description) AND (b) the test is wall-tagged with the structural
 *  mutation tag. Exported so the tests pin the scope guard exactly. */
export function shouldStructureExtract(naTags, mismatch) {
  // No drift → the cheaper state-bake path already handled the test.
  if (!mismatch) return false;
  // Drift outside the requires-script-mutation population → honest bail.
  return Array.isArray(naTags) && naTags.includes(STRUCTURE_TRIGGER_TAG);
}

/** wave-30 A3 — the SECOND activation route into post-load mode.
 *
 *  Until now the gate was exactly `hasWallTag(naTags)`: a test earned a live
 *  browser only if the bucketer had recognised, from its SOURCE, a capability
 *  the static extractor cannot deliver. That misses the class where the
 *  static pass itself already knows it fell short: extract-fixture's rule
 *  pass DROPPED one or more rules because our selector matcher cannot model
 *  them (countUnsupportedRules over there defines the count exactly).
 *
 *  A dropped rule means the fixture's cascade is missing declarations the
 *  browser applies. The live page has no such gap — Chromium implements
 *  every selector — and post-load mode's whole job is to overlay the
 *  browser's COMPUTED state onto the components. So "the matcher dropped a
 *  rule" is precisely the signal that consulting the browser is worth the
 *  page load, and it costs nothing when the answer agrees.
 *
 *  MEASURED motivating case (wave-30): the selectors section's dir family.
 *  `:dir()` was an unmodelled pseudo, so e.g.
 *  dir-selector-auto-direction-change-001's
 *  `:dir(ltr) + #target { background-color: green }` was dropped and the
 *  fixture shipped the `#target { … red }` base — the exact opposite of the
 *  test's assertion, with no wall tag to explain it.
 *
 *  This route WIDENS eligibility only; every downstream honesty guard is
 *  unchanged (settle stability, scroll offsets, anchor insets, element
 *  mapping, pseudo re-derivation). It also does NOT grant the delivery stamp
 *  by itself — `postLoadExtracted` is still written only by a run that
 *  passed those guards.
 *
 *  Pure and exported so the tests pin both routes and their independence. */
export function shouldPostLoadExtract(naTags, unsupportedRules = 0) {
  // Route 1 (wave-16): the bucketer's extraction-wall tags.
  if (hasWallTag(naTags)) return true;
  // Route 2 (wave-30 A3): our own rule pass reported a gap. Guard the type
  // so a missing/NaN count can never open the gate by accident.
  return Number.isFinite(unsupportedRules) && unsupportedRules >= 1;
}

/** Async convenience for the two CLIs: the wave-30 A3 gate for a
 *  repo-relative test path, looked up in the notApplicable map via the same
 *  hasWallTag predicate, so route 1 and the bucketer can never disagree
 *  about a test's tags. `unsupportedRules` comes from the static pass
 *  (extract-fixture's `result.unsupportedRules`); omitting it degrades this
 *  to exactly the wave-16 wall-tag rule. */
export async function shouldPostLoadExtractFor(testRel, unsupportedRules = 0) {
  if (shouldPostLoadExtract((await notApplicableIndex())[testRel], unsupportedRules)) return true;
  // wave 58: a script the bucketer's rule does not recognise (assignsClassList says which).
  const html = await readSource(join(WPT_DIR, testRel)).catch(() => '');
  return assignsClassList(html) || switchesSheets(html);   // wave 60: or one that switches a sheet on
}

// The id stamped on the injected canvas-frame <style> so the serializer can
// strip it — the canvas contract is the CAPTURE pipeline's own frame (every
// platform injects it at render time); baking it into the fixture would
// double-apply it.
export const CANVAS_FRAME_STYLE_ID = '__postLoadCanvasFrame';

// The HTML void elements (HTML §13.1.2) — tags whose HTML-namespace form
// never carries an end tag. Needed by the serialization normalizer below.
export const HTML_VOID_TAGS = [
  'area', 'base', 'br', 'col', 'embed', 'hr', 'img', 'input',
  'link', 'meta', 'param', 'source', 'track', 'wbr',
];

/** Normalize a serialized live-DOM fragment for the regex-based static
 *  parser. FOREIGN (non-HTML-namespace) elements — the createElementNS
 *  family, e.g. appearance-auto-non-html-namespace-001's
 *  `createElementNS('not-html', 'input')` — serialize WITH explicit end tags
 *  even for void-named tags (`<input></input>`), because the HTML
 *  serializer's void rule applies only to the HTML namespace. An HTML
 *  re-parse simply IGNORES those stray closers (the parser makes the tag
 *  void again), but the regex walker treats the unmatched `</input>` as a
 *  structure break and silently DROPS every following sibling (measured:
 *  static walk 4 vs live walk 8 on that test). Stripping the closers is
 *  semantics-preserving under the HTML re-parse — HTML-namespace void
 *  elements never serialize a closer, so only foreign ones can match. A
 *  foreign void-named element WITH children still cannot round-trip through
 *  an HTML parse (its children become siblings) — that case lands in the
 *  structure-remap-mismatch bail, honestly. Exported for the unit pins. */
export function stripForeignVoidClosers(html) {
  // One alternation over the void set, case-insensitive, global — closers
  // only (`</tag >`); open tags are untouched.
  return html.replace(new RegExp(`</(?:${HTML_VOID_TAGS.join('|')})\\s*>`, 'gi'), '');
}

/** Pure assembly of the synthetic document the static pipeline re-parses:
 *  the ORIGINAL head (rel=match link, fuzzy meta, <style>/<link> sheets —
 *  everything extractFixture reads from the head) around the SERIALIZED
 *  post-script body. Explicit <html>/<head>/<body> tags on purpose: the
 *  live parser already normalized implicit-body markup, so the serialized
 *  form always takes extractBody*'s explicit-body branch — no fallback
 *  heuristics involved. Exported for the serialized-DOM-input pins. */
export function buildSyntheticHtml(headInner, bodyOuter, htmlTag = '<html>', quirks = false) {
  // bodyOuter is `<body …>…</body>` from the live DOM (outerHTML), so it
  // brings its own body tags; we only wrap head + html around it.
  // wave 60: a page without a doctype stays one (quirks-mode.mjs).
  return `${quirks ? '' : '<!DOCTYPE html>\n'}${htmlTag}\n<head>${headInner}</head>\n${bodyOuter}\n</html>`;
}

// wave-20 W1 note — widget attrs ride the serialization round-trip for free:
// outerHTML preserves source ATTRIBUTES (boolean ones serialize as
// `checked=""` — still presence, still `true` on the wire), so the
// re-extraction below emits `_attrs` for script-created widgets exactly as
// the static pipeline would. Documented loss, not silent: scripted PROPERTY
// mutations that HTML does not reflect back to attributes (`el.value = 'x'`,
// `el.checked = true` via IDL) do not serialize and therefore do not reach
// `_attrs` — same boundary the browser's own outerHTML draws.
//
// wave-20 fix 5 — NAMESPACES do NOT ride the round-trip: outerHTML flattens
// a createElementNS('not-html', 'input') element into plain `<input>` text,
// and the HTML re-parse puts it back in the HTML namespace — the risk this
// file's structure-path header always carried. Because the serializer still
// holds the LIVE DOM (where el.namespaceURI is authoritative), it stamps
// every non-XHTML element with extract-fixture's FOREIGN_NS_MARKER_ATTR on
// the CLONE before serializing; buildNode() then suppresses `_tag`/`_attrs`
// for marked elements, so a foreign 'input' never acquires widget identity
// (browsers paint NO chrome for it — appearance-auto-non-html-namespace-001
// renders six empty 1em inline-blocks, not six UA widgets).
//
// In-page serializer — runs inside page.evaluate (dependency-free, params
// serialized). Clones head and body so the LIVE DOM is untouched (the second
// walk still runs against it afterwards), then strips:
//   - the injected canvas-frame style (by CANVAS_FRAME_STYLE_ID — see above);
//   - every <script> element: they already RAN (their effect is the DOM
//     being serialized), and raw script text with `<`/`>` operators would
//     needlessly stress the regex-based static parser.
function inPageSerializer(params) {
  const { canvasStyleId, foreignNsMarker, pictures } = params;
  const XHTML_NS = 'http://www.w3.org/1999/xhtml';
  const head = document.head.cloneNode(true);   // deep clone — live head kept
  const injected = head.querySelector('#' + canvasStyleId);
  if (injected) injected.remove();              // the capture-pipeline frame
  for (const s of head.querySelectorAll('script')) s.remove(); // ran already
  const body = document.body.cloneNode(true);   // deep clone — live body kept
  for (const s of body.querySelectorAll('script')) s.remove(); // ran already
  // fix 5: cloneNode preserves namespaces even though outerHTML won't —
  // mark every foreign element NOW, while the truth is still queryable.
  // getElementsByTagName('*') enumerates all descendants of the detached
  // clone; setAttribute on a foreign element is legal (null-namespace
  // attribute) and serializes as ordinary text the regex walker scans.
  for (const el of body.getElementsByTagName('*')) {
    if (pictures && (el.localName === 'svg' || el.localName === 'math')) continue; // wave 60: read as what they are, and drawn
    if (el.namespaceURI !== XHTML_NS) el.setAttribute(foreignNsMarker, '');
  }
  // wave 60: with its attributes, or the language, the direction and `html.dark` are gone.
  const htmlTag = document.documentElement.cloneNode(false).outerHTML.replace(/<\/html>$/i, '');
  return { headInner: head.innerHTML, bodyOuter: body.outerHTML, htmlTag, quirks: document.compatMode === 'BackCompat' };
}

/** The settled page as the static pipeline would read it: serialized without the canvas frame and scripts, closers of
 *  foreign void elements normalized. One place, so every consumer means the same "post-script document". */
async function serializeLivePage(page, pictures = false) {
  const { headInner, bodyOuter, htmlTag, quirks } = await page.evaluate(inPageSerializer, {
    canvasStyleId: CANVAS_FRAME_STYLE_ID,
    // fix 5: the marker the serializer stamps on non-XHTML elements so widget identity never survives the
    // namespace-losing re-parse.
    foreignNsMarker: FOREIGN_NS_MARKER_ATTR, pictures,
  });
  return buildSyntheticHtml(headInner, stripForeignVoidClosers(bodyOuter), htmlTag, quirks);
}

/** The text list of the settled page (see post-load-own-text.mjs), read with the page's OWN post-script rules. */
async function liveDocumentTexts(page, testAbs) {
  const liveHtml = await serializeLivePage(page);
  const { rules } = await staticPathsForHtml(liveHtml, testAbs);
  return documentTexts(liveHtml, rules);
}

/** Adopt a re-extracted fixture's content into the ORIGINAL fixture object
 *  in place (callers hold the reference: extract-fixture's CLI writes the
 *  object it passed in). The re-extracted `_wpt` block is authoritative —
 *  same head, so test/ref/bucket/fuzzy are identical, while lossy/
 *  lossyReasons honestly reflect the POST-script tree. Both honesty stamps
 *  are applied here: `postLoadExtracted` (the wave-16 delivery record the
 *  score gate re-admits on) and `structureExtracted` (the wave-20 record
 *  that the component TREE itself is post-script). Exported for unit pins. */
export function adoptReExtractedFixture(fixture, reFixture) {
  fixture._wpt = reFixture._wpt;                // post-script provenance block
  fixture.components = reFixture.components;    // post-script component tree
  fixture._wpt.postLoadExtracted = true;        // state delivered (gate key)
  fixture._wpt.structureExtracted = true;       // structure delivered (gate key)
  return fixture;
}

/**
 * The structure-delivery path, called from postLoadAugmentFixture when
 * shouldStructureExtract fires. Order is the constraint the header states:
 * serialize structure → re-extract through the SAME pipeline → SECOND
 * traversal walk (static side = the serialized DOM, so it matches the live
 * DOM by construction) → adopt + state-bake. The passed fixture is only
 * mutated AFTER every cross-check passed — a bail here leaves it
 * byte-identical (same contract as the wave-16 bails). Exported for
 * settled-page-extract.mjs, which runs it on the view-transition bake's page.
 */
export async function structureExtractFromLivePage(page, fixture, testRel, testAbs, stem, unscripted = false, pictures = unscripted) {
  // 1. Serialize the settled post-script DOM (canvas frame + scripts out),
  //    then normalize foreign void closers for the regex parser (see
  //    stripForeignVoidClosers — the createElementNS family's round-trip).
  await flattenDepth(page);                                  // wave 58: boxes moved in depth, as flat ones
  const syntheticHtml = authorStyleUrls(await serializeLivePage(page, pictures), testAbs);
  // 2. Re-run the FULL static extraction on the serialized document —
  //    extractFixture's htmlOverride swaps only the input source; stylesheet
  //    resolution / ref lookup / asset inlining all run against testAbs's
  //    directory exactly as the static pass did.
  const reResult = await extractFixture(testRel, { htmlOverride: syntheticHtml });
  // 3. SECOND traversal identity, computed FROM the serialized document, so
  //    the state bake maps onto the re-extracted components. styledTags come
  //    from the synthetic document's OWN rule set (staticPathsForHtml returns
  //    it) so both sides of this mapping share one merge guard — including
  //    any <style> a script inserted into the body.
  const { paths: newPaths, rules: newRules } = await staticPathsForHtml(syntheticHtml, testAbs);
  const walker3 = {
    headOnly:    [...HEAD_ONLY_TAGS],
    inlineMerge: [...INLINE_MERGE_TAGS],
    styledTags:  [...collectStyledTags(newRules)],
    maxDepth: BODY_WALK_MAX_DEPTH,
    propNames: WALKED_PROPERTIES,
  };
  await noteKeptPhrases(page, newPaths, walker3);
  const snap3 = await page.evaluate(inPageWalker, walker3);
  // 4. Defensive remap check: serialized-DOM walk vs live walk SHOULD agree
  //    by construction — any residual drift (regex-parser blind spot on
  //    exotic serialized markup) must bail with the fixture untouched, never
  //    overlay onto wrong components.
  const remap = mappingMismatch(newPaths, snap3.records);
  if (remap) return { status: 'bailed', reason: `structure-remap-mismatch (${remap})` };
  // 4b. wave-29 anchor guard, applied to the RE-WALKED records too: the
  //     structure path bakes snap3, so it owes the same "the insets we bake
  //     are the anchored offsets" promise the overlay path makes. A test can
  //     reach here carrying both wall tags (script mutation AND anchor
  //     positioning), and stamping it delivered on pre-alignment insets
  //     would be the same dishonesty by a different route.
  const anchorGap3 = anchorInsetMismatch(snap3.records);
  if (anchorGap3 && !placeAnchoredBoxes(snap3.records)) {
    return { status: 'bailed', reason: `anchor-inset-undeliverable (${anchorGap3})` };
  }
  await placeCutAnchoredBoxes(page, snap3.records);
  // 5. Adopt the post-script tree, then bake the post-script state onto it —
  //    both structure AND state are now from the same settled live page.
  await readLinkInk(page, snap3.records);
  adoptReExtractedFixture(fixture, reResult.fixture);
  await readAreaPlaces(page, snap3.records);
  if (pictures && placesByAnchor(syntheticHtml)) {   // wave 60: the insets Chrome computes count from the anchor's area
    for (const [path, { top, left }] of await page.evaluate(inPageAnchoredBoxes)) {
      const rec = snap3.records.find((r) => r.path.join('/') === path);
      if (rec) Object.assign(rec.styles, { top, left, right: 'auto', bottom: 'auto', 'margin-top': '0px', 'margin-right': '0px', 'margin-bottom': '0px', 'margin-left': '0px' });
    }
  }
  const overlaid = mergePostLoadIntoFixture(fixture, stem, snap3.records,
    // wave 60: a page no script changes needs only what the reader's own rules missed (live-pass-scope.mjs).
    { only: (unscripted && reResult.livePass) || undefined,
      bodyStyles: snap3.bodyStyles, bareField: await readBareField(page, snap3.records),
      bareButton: await readBareButton(page, snap3.records) });
  // Text beside the body has no element record, so it joins last, on the tree that is now final.
  insertHtmlText(fixture, stem, await page.evaluate(inPageHtmlText, HTML_TEXT_PROPERTIES));
  // `html`: the source later passes must read when the caller rewrote the page (first-fragment-bake.mjs).
  return { status: 'extracted', structure: true, overlaid, html: syntheticHtml,
           elements: newPaths.length, records: snap3.records };
}

// ── wave-29 S-RC5: the POST-LOAD PSEUDO BAG ─────────────────────────────────
//
// THE HOLE. overlayComputedOnComponent's contract says `_text`, `_pseudo`,
// `_tag`, `_attrs`, `children` "keep the static path" — sound for the first
// four (they are structural identity or authored text, which a style mutation
// does not touch) but WRONG for `_pseudo`. A pseudo bag is not structure: it
// is the SELECTOR-MATCH RESULT of the `::before`/`::after`/`::marker` rules
// against the element's attributes, and the single most common thing a WPT
// dynamic reftest mutates is exactly those attributes.
//
// MEASURED (css-pseudo/before-dynamic-display-none, the VETO that opened
// this): the stylesheet is
//     #id::before      { content:"FAIL"; position:absolute; …; background:red }
//     #id.none::before { display: none }
// and the script is `id.offsetTop; id.className = "none"`. The mutation is
// PURELY a class change, so the element walk is structurally identical, the
// state bake takes the (cheap) overlay path, and no structure re-extraction
// ever runs. The overlay then rewrites `properties` from getComputedStyle
// while `_pseudo.before` keeps its STATIC value — the pre-mutation bag with
// `content: "FAIL"`, a 100x100 red absolute box. The fixture was stamped
// `postLoadExtracted: true` and re-admitted to scoring while still painting
// the exact FAIL box the test exists to prove is gone.
//
// THE FIX, and why it is this one. The class list only decides which rules
// match, so the honest re-derivation is to re-run the SELECTOR MATCH against
// the post-mutation DOM — and the pipeline already owns a component that does
// precisely that: the static extractor. The structure path (wave-20) proved
// the serialize → `extractFixture(htmlOverride)` round-trip, so the cheapest
// correct implementation reuses BOTH halves of it — the same inPageSerializer
// (so a pseudo re-derivation and a structure re-extraction can never disagree
// about what "the post-load DOM" is) and the same static builder (so the bag
// SHAPE — merge order, sibling-index bake, attr() bake, animation sampling,
// per-pseudo lossy markers — cannot drift from a second implementation).
// Re-implementing pseudo matching against a scraped class list would have
// forked all of that.
//
// SCOPE, three guards, in cost order:
//   1. Only post-load-extracted tests reach here at all (this module's own
//      activation gate). The pure static path never calls it.
//   2. `hasPseudoElementRules` — no `::before`/`::after`/`::marker` rule in
//      the source means no bag can exist on either side of the mutation, so
//      the extra page.evaluate + re-extraction are skipped entirely. This is
//      what keeps the cost off the ~99% of wall-tagged tests with no
//      generated content.
//   3. `pseudoRemapMismatch` — the two component ID SPACES must be identical
//      before anything is copied. They are by construction (mappingMismatch
//      already passed, so live structure == static structure == serialized
//      structure), so a mismatch means a regex-parser blind spot on exotic
//      serialized markup; it BAILS the whole post-load rather than copying
//      onto the wrong components. A bail leaves the fixture byte-identical,
//      the wall exclusion stands, and the test is honestly not scored.
//
// The structure path needs none of this: adoptReExtractedFixture already
// replaces the WHOLE component tree with the re-extracted one, so its pseudo
// bags are post-load by construction.

/** Does the source declare any pseudo-element rule the extractor can build a
 *  bag from? Matches the three names buildComponents supports (extract-fixture
 *  selectorMatchesPseudoElement: before / after / marker), in either the CSS3
 *  `::` or the CSS2 legacy `:` spelling. Comments are stripped first so a
 *  commented-out rule cannot cost a browser round-trip. Deliberately scans the
 *  WHOLE source, not just <style> blocks, so an inline `style=` attribute or
 *  an odd `<style>`-less spelling still arms it — this gate must err toward
 *  RUNNING (a false "no rules" silently restores the stale-bag bug).
 *
 *  SCOPE (skeptic-29 correction): the string it is handed is the only thing
 *  it can see. `<link rel=stylesheet>` sheets are NOT resolved here — the
 *  caller must append their text (linkedCssTextFor below) before asking.
 *  The original wave-29 comment claimed the re-extraction resolved them
 *  anyway; it does (extractFixture assembles inline + linked CSS), but this
 *  gate SHORT-CIRCUITS BEFORE that re-extraction ever runs, so a test whose
 *  only ::before rule lives in a linked sheet would have skipped the repair
 *  entirely. Measured corpus reach of that hole: 1 wall-tagged test
 *  (css-tables/tentative/table-height-redistribution, bucket B), so the fix
 *  is cheap insurance rather than a live regression. Exported for pins. */
export function hasPseudoElementRules(html) {
  return /::?(?:before|after|marker)\b/i.test(stripComments(String(html ?? '')));
}

/** Resolve a test's `<link rel=stylesheet>` hrefs to raw CSS text, mirroring
 *  extractFixture's own linked-stylesheet loop exactly (http(s) skipped
 *  because the bucketer already filtered remote deps; a missing file is
 *  tolerated, not fatal — some WPT tests link optional resources). Used ONLY
 *  to feed hasPseudoElementRules, so an unreadable sheet degrades to the
 *  pre-existing inline-only behaviour rather than failing the extraction.
 *  Exported for pins. */
export async function linkedCssTextFor(html, testAbs) {
  let out = '';
  for (const href of extractLinkedStylesheets(stripComments(String(html ?? '')))) {
    if (/^https?:\/\//i.test(href)) continue;         // remote — bucketer filtered
    const cssAbs = href.startsWith('/')
      ? join(WPT_DIR, href.slice(1))                  // corpus-absolute href
      : resolve(dirname(testAbs), href);              // test-relative href
    try { out += '\n' + await readSource(cssAbs); } catch { /* tolerated */ }
  }
  return out;
}

/** Flatten a fixture's component tree to `Map<id, cmp>`, descending the
 *  `children` maps. Used to compare two trees by ID SPACE and to copy the
 *  pseudo bags across. Exported for pins. */
export function flattenComponents(fixture) {
  const out = new Map();
  const visit = (map) => {
    for (const [id, cmp] of Object.entries(map ?? {})) {
      out.set(id, cmp);
      if (cmp && typeof cmp === 'object' && cmp.children) visit(cmp.children);
    }
  };
  visit(fixture?.components);
  return out;
}

/** Cross-check: do the ORIGINAL and RE-EXTRACTED trees address the same
 *  components? Returns a human-readable mismatch description, or null when
 *  the ID spaces are identical. Same defensive role mappingMismatch plays for
 *  the state bake — pseudo bags are keyed by component, so a divergent ID
 *  space means a copy would land generated content on the wrong box. */
export function pseudoRemapMismatch(originalIds, reIds) {
  if (originalIds.length !== reIds.length) {
    return `component count: static ${originalIds.length} vs post-load ${reIds.length}`;
  }
  // Both trees are produced by the same builder walking in document order,
  // so a positional compare is the strictest (and cheapest) identity check.
  for (let i = 0; i < originalIds.length; i++) {
    if (originalIds[i] !== reIds[i]) {
      return `id[${i}]: static ${originalIds[i]} vs post-load ${reIds[i]}`;
    }
  }
  return null;
}

/** Copy every re-derived `_pseudo` bag onto the original components, keyed by
 *  component id. SET and DELETE are both load-bearing: a mutation that ADDS a
 *  matching rule must add the bag, and — the before-dynamic-display-none
 *  shape — a mutation that changes which rules match must replace it. Nothing
 *  else on the component is touched: `properties` belongs to the computed
 *  overlay that runs next, and `_text`/`_tag`/`_attrs`/`children` really are
 *  structural identity the mutation did not change (mappingMismatch proved
 *  it). Returns the number of components whose bag actually changed, for the
 *  CLI log line. Exported for pins. */
export function applyPostLoadPseudoBags(original, reExtracted) {
  let changed = 0;
  for (const [id, cmp] of original) {
    const reCmp = reExtracted.get(id);
    const next = reCmp?._pseudo;
    const prev = cmp._pseudo;
    // Compare serialized form: the bags are plain JSON built by the same
    // builder in the same key order, so this is an exact value compare and
    // an unchanged bag leaves the object graph untouched.
    if (JSON.stringify(prev ?? null) === JSON.stringify(next ?? null)) continue;
    if (next === undefined) delete cmp._pseudo; else cmp._pseudo = next;
    changed++;
  }
  return changed;
}

/** Union the re-extracted fixture's lossy record into the original's.
 *  Direction is deliberate — reasons are ADDED, never subtracted. A reason
 *  that belonged to a pseudo bag the mutation removed cannot be attributed
 *  back (the static record is a flat set with no per-bag provenance), and
 *  over-reporting lossiness is the safe error: applyNaScoreGate consults
 *  lossyReasons only to CONFIRM a `requires-bundled-asset` exclusion, so an
 *  extra reason can never promote a test into the scored set, while a missing
 *  one could hide a real delivery gap. */
export function unionLossyRecord(fixture, reFixture) {
  const merged = new Set([
    ...(fixture._wpt?.lossyReasons ?? []),
    ...(reFixture._wpt?.lossyReasons ?? []),
  ]);
  fixture._wpt.lossyReasons = [...merged];
  fixture._wpt.lossy = fixture._wpt.lossy === true || reFixture._wpt?.lossy === true;
}

/**
 * Re-derive the `_pseudo` bags from the settled post-load DOM, for the
 * OVERLAY (non-structure) path. Returns `{ status: 'ok', changed }` or
 * `{ status: 'bailed', reason }`; on 'ok' the fixture's pseudo bags (and its
 * lossy record) have been updated in place, on 'bailed' it is untouched.
 * See the section banner for the full rationale and scope guards.
 */
async function rePseudoFromLivePage(page, fixture, testRel, html, testAbs) {
  // Guard 2 — nothing to re-derive without a pseudo-element rule anywhere.
  // skeptic-29: the gate must see the SAME sheets the fixture's bags were
  // built from, so linked stylesheets are appended before asking. The read
  // only happens when the inline source alone did not already arm the gate,
  // so the common case still costs zero IO.
  // wave 58: a page with a script is read again too, for the declarations the
  // script changed (post-load-live-bags.mjs).
  const pseudoRules = hasPseudoElementRules(html)
    || hasPseudoElementRules(await linkedCssTextFor(html, testAbs));
  if (!pseudoRules && !/<script\b/i.test(stripComments(html))) {
    return { status: 'ok', changed: 0, skipped: true };
  }
  // Serialize the settled DOM with the SAME serializer the structure path
  // uses (canvas frame + scripts stripped, foreign namespaces marked), then
  // the same void-closer normalization for the regex-based static parser.
  const syntheticHtml = authorStyleUrls(await serializeLivePage(page), testAbs);
  // Re-run the FULL static extraction on the post-load document. Its
  // `_pseudo` bags and declared properties are consumed; the computed overlay
  // then overwrites the properties it reads.
  const reResult = await extractFixture(testRel, { htmlOverride: syntheticHtml });
  // Guard 3 — identical ID spaces, checked BEFORE any mutation.
  const original = flattenComponents(fixture);
  const reMap = flattenComponents(reResult.fixture);
  const remap = pseudoRemapMismatch([...original.keys()], [...reMap.keys()]);
  if (remap) {
    // Without a pseudo rule nothing generated can be stale: keep the overlay
    // this test had before wave 58, and say what was not read.
    if (!pseudoRules) return { status: 'ok', changed: 0, bagsNote: `live declarations not read: ${remap}` };
    return { status: 'bailed', reason: `pseudo-remap-mismatch (${remap})` };
  }
  const changed = applyPostLoadPseudoBags(original, reMap);
  const bags = adoptLiveBags(original, reMap);
  // Only touch the lossy record when a bag actually moved — a no-op
  // re-derivation must leave the fixture byte-identical.
  if (changed + bags > 0) unionLossyRecord(fixture, reResult.fixture);
  const bagsNote = bags ? `live declarations(${bags})` : null;
  return { status: 'ok', changed, bagsNote };
}

// ── Merge: computed overlay onto the static fixture ──────────────────────────

/** Locate the component object for a walk path inside a fixture built by
 *  buildComponents. Top level: `components[`${stem}__${p0}`]`; deeper
 *  levels: the `children` map keyed `${parentId}__${i}` (the flat-children
 *  map-in shape the Kotlin parser expects). Returns null when absent —
 *  callers treat that as a mapping failure (cannot happen when
 *  mappingMismatch passed, since both derive from the same tree). */
export function componentAtPath(fixture, stem, path) {
  // Top-level id is `${stem}__${first index}`.
  let id = `${stem}__${path[0]}`;
  // BODY SLOTTING (wave-17 sized body / wave-30 A4 inherited-prop body):
  // buildComponents' emitTopLevel moves the body's would-be top-level
  // children INTO `${stem}__body`.children while KEEPING their `${stem}__N`
  // ids verbatim. The walk `path` is a TREE path and knows nothing of that
  // move, and mappingMismatch compares tree paths, so it passes and the
  // lookup then fell through to the loud `no component at path 0` throw.
  // Look in the slotted map as a second home for the SAME id — not a
  // fallback heuristic: the two maps are mutually exclusive by construction.
  let cmp = fixture.components?.[id]
    ?? fixture.components?.[`${stem}__body`]?.children?.[id]
    ?? fixture.components?.[`${stem}__body_cell`]?.children?.[id] // wave 60: <body> as a box of its own
    ?? fixture.components?.[`${stem}__html_box`]?.children?.[`${stem}__body_cell`]?.children?.[id]; // wave 64: in one of <html>
  // Each further index descends one children level, extending the id.
  for (let i = 1; cmp && i < path.length; i++) {
    id = `${id}__${path[i]}`;
    cmp = cmp.children?.[id];
  }
  return cmp ?? null;
}

// ── wave-35 lane B9: the BAR-CONTROL author-box suppression ─────────────────
//
// THE MECHANISM (Blink, not a guess). LayoutTheme::IsControlStyled() asks, for
// a small set of appearance parts — the button family and kProgressBarPart —
// `style.HasAuthorBackground() || style.HasAuthorBorder()`. Those two flags
// are set by the PRESENCE of an author declaration in the family, NOT by its
// value: `border-width: 0px` from an author sheet sets HasAuthorBorder just
// as `border: 4px solid` does. When either is set the part is dropped and the
// control devolves to its non-native fallback.
//
// THE ARTIFACT. The computed overlay above bakes `background-color` and all
// twelve `border-*-{width,style,color}` longhands onto EVERY element it keeps.
// On a `<progress>` those computed values are the UA's own — `0px` / `none` /
// transparent — so re-stating them changes no CSS value whatsoever, but it
// moves them from the UA origin into the AUTHOR origin, which is precisely the
// distinction Blink keys the native theme on. The capture then paints Blink's
// appearance:none fallback (html.css `progress::-webkit-progress-value {
// background-color: green }` / `::-webkit-progress-bar { … gray }`) against a
// browser-ref showing real chrome.
//
// MEASURED (probe at _diag35/B9/run-progress2.mjs, scored with the campaign
// diffWebVsRef against the frozen white-black-ink ref for
// css-ui/appearance-progress-bar-002):
//     base only ................ 0.9865   (native chrome — the ref)
//     base + border-width ...... 0.9796   ← flips
//     base + border-style ...... 0.9796   ← flips
//     base + border-color ...... 0.9796   ← flips
//     base + background-color .. 0.9796   ← flips
// All four families flip it INDEPENDENTLY, which is exactly the two-flag
// contract above, and 0.9796 is the frozen wave34-depth score for that test
// (0.9782) reproduced by the probe. The capture's own pixels confirm the
// mechanism: #008000 / #808080, the two html.css fallback colours, not the
// #0075FF / #EFEFEF the ref paints.
//
// THE GATE, deliberately narrow on three axes:
//   1. TAG — `progress` and `meter` only. These are the two controls whose UA
//      default for both families IS the CSS-initial value, so "computed equals
//      the default" is decidable here with no per-tag UA probe. `button` and
//      `input` have NON-initial UA borders/backgrounds and would need that
//      probe to be handled honestly; they are deliberately left alone.
//   2. NO AUTHOR DECLARATION — the static bag must carry no key in either
//      family. If the author styled the control, the ref's Blink flagged it
//      too, and both sides devolve; suppressing would then be the divergence.
//   3. COMPUTED EQUALS THE DEFAULT — every border width `0px`, every style
//      `none`, background fully transparent. This is what keeps a POST-LOAD
//      SCRIPT mutation (`progress.style.border = '2px solid'`) landing exactly
//      as before: its computed value is not the default, so nothing is
//      suppressed and the bake proceeds.
// (border-color is suppressed only alongside a zero-width `none` border, where
// it paints nothing by construction — no ink can be lost.)
//
// GATE NEUTRALITY, measured not asserted: this code only ever runs under
// post-load extraction. All 14 progress/meter components in the 29 frozen
// wave34-final gate slices belong to the `css-ui/appearance-*-001` family,
// every one of which has `postLoadExtracted: false` — so no gate row enters
// this function at all and no gate number can move.

/** The two bar controls whose UA default border/background IS the CSS-initial
 *  value — see the banner for why the button/input family is excluded. */
export const BAR_CONTROL_TAGS = new Set(['progress', 'meter']);

/** Static-bag keys that mean "the author declared this family" — the fixture
 *  spelling of Blink's HasAuthorBorder / HasAuthorBackground. Longhands are
 *  matched by prefix, so `border-top-color` and `background-image` count. */
const AUTHOR_BOX_PREFIXES = ['border', 'background'];

/** The keys the suppression withholds: the four widths, four styles, four
 *  colours, and background-color. */
const BAR_SUPPRESSIBLE = [
  'border-top-width', 'border-right-width', 'border-bottom-width', 'border-left-width',
  'border-top-style', 'border-right-style', 'border-bottom-style', 'border-left-style',
  'border-top-color', 'border-right-color', 'border-bottom-color', 'border-left-color',
  'background-color',
];

/** Fully-transparent computed background, as Chromium serialises it. */
const TRANSPARENT_RX = /^rgba\(0,\s*0,\s*0,\s*0\)$/;

/**
 * Decide which enumerated keys the overlay must NOT write for this component.
 * Returns an empty Set for everything that is not a default-boxed bar control
 * — i.e. for the overwhelming majority of the corpus this is one tag test.
 *
 * @param cmp    the fixture component (carries `_tag` from the static build)
 * @param styles the computed snapshot for this element
 * @param props  the STATIC property bag, read BEFORE the shorthand strip
 */
export function barControlAuthorBoxSuppression(cmp, styles, props) {
  const EMPTY = new Set();
  // Axis 1 — tag.
  if (!BAR_CONTROL_TAGS.has(String(cmp?._tag ?? '').toLowerCase())) return EMPTY;
  // Axis 2 — the author must not have touched either family. Any key whose
  // name starts with `border` or `background` counts, shorthand or longhand.
  for (const key of Object.keys(props ?? {})) {
    if (AUTHOR_BOX_PREFIXES.some((p) => key.startsWith(p))) return EMPTY;
  }
  // Axis 3 — the computed box must still be the UA default. A script that
  // gave the control a real border or background fails this and keeps the
  // bake, so no post-script state is ever lost.
  for (const side of ['top', 'right', 'bottom', 'left']) {
    if (styles[`border-${side}-width`] !== '0px') return EMPTY;
    if (styles[`border-${side}-style`] !== 'none') return EMPTY;
  }
  if (!TRANSPARENT_RX.test(String(styles['background-color'] ?? ''))) return EMPTY;
  return new Set(BAR_SUPPRESSIBLE);
}

/**
 * Overlay one element's computed snapshot onto its component's properties.
 * Contract (unit-pinned):
 *   - conflicting static shorthands are DELETED first (SHORTHAND_CONFLICTS)
 *     so a stale pre-mutation `background`/`border` can never outrank the
 *     baked longhands in the runtime cascade;
 *   - every enumerated property is written with its computed value, EXCEPT
 *     the WRITE_RULES defaults ('auto' insets / z-index, 'none' transform,
 *     non-px width/height) which are delete-not-write: the static key is
 *     removed (a stale value must not linger) but no declaration is added;
 *   - wave-44 lane H2: a `repairOnly` property (`color`) is written only
 *     where the static bake already asserted the key — the live value wins
 *     over a provably-wrong static one, and components that never carried
 *     the key are left exactly as they were — EXCEPT (wave-52 lane L11)
 *     when `opts.parentStyles` proves a cascaded declaration: the computed
 *     colour differs from the parent element's (introducesOverParent);
 *   - the computed `box-sizing` is baked alongside width/height because gCS
 *     expresses those sizes in the element's OWN basis (border-box elements
 *     report border-box px — the block-axis-constraint parents are exactly
 *     this shape); a mismatched basis would re-interpret the baked number;
 *   - `_text`, `_pseudo`, `_tag`, `_attrs`, `children` are untouched HERE —
 *     this function only ever writes into `properties` (wave-20 W1: `_attrs`
 *     joined the list — widget identity is structural, not computed state).
 *     wave-29 S-RC5 note: `_pseudo` is still untouched by THIS function, but
 *     it is no longer "static-only content" — rePseudoFromLivePage re-derives
 *     the bags from the settled DOM before the overlay runs. The division of
 *     labour is deliberate: computed style is a per-PROPERTY overlay, a
 *     pseudo bag is a whole selector-match result that only the static
 *     builder can rebuild.
 */
export function overlayComputedOnComponent(cmp, styles, opts = {}) {
  const props = cmp.properties ?? (cmp.properties = {});
  // wave-35 lane B9 — the BAR-CONTROL author-box suppression. Computed
  // BEFORE the shorthand strip below, because it has to read the STATIC
  // author bag while it is still intact.
  const barSuppress = barControlAuthorBoxSuppression(cmp, styles, props);
  // wave-57 L2 U5 — the same rule for a text input, whose defaults are read
  // from a pristine input in the page (also before the strip).
  const fieldSuppress = opts.bareButton
    ? bareButtonSuppression(opts.tag, styles, props, opts.bareButton) // wave 58
    : bareFieldSuppression(opts.field, styles, props, opts.bareField);
  // Wave 22 — `onlyMissing` is the collapsed-wrapper fold mode (see
  // mergePostLoadIntoFixture): an absorbed element's record must never
  // overwrite state the absorbing component already carries, and it must
  // not strip the ancestor's shorthands either (the ancestor's OWN record
  // handles its own conflicts in normal overlay mode).
  const underShorthand = new Set();   // longhands a shorthand that stays sets as well
  if (!opts.onlyMissing) {
    // Shorthand strip — see the SHORTHAND_CONFLICTS doc for the loss note.
    // Read first: a shorthand that is one gradient lives on as its longhand.
    const gradient = gradientToKeep(props, styles['background-image']);
    const picture = keepsPicture(props, styles['background-image']);
    for (const sh of SHORTHAND_CONFLICTS) {
      if (picture && sh === 'background') continue;
      if (!opts.only) delete props[sh];
      else if (props[sh] !== undefined && longhands(sh).some((l) => opts.only.has(l))) {
        // wave 60: only the longhands asked for are written below; the others live in the shorthand and nowhere else.
        if (outlivesNarrowPass(sh, props[sh], styles)) for (const l of longhands(sh)) underShorthand.add(l);
        else delete props[sh];
      }
    }
    if (gradient) props['background-image'] = gradient;
    // wave 60: a picture of a weaker rule that the shorthand just taken away had reset.
    else if (!opts.only && styles['background-image'] === 'none' && /\(/.test(props['background-image'] ?? '')) delete props['background-image'];
  }
  // Enumerated overlay with delete-not-write defaults.
  for (const name of POST_LOAD_COMPUTED_PROPERTIES) {
    if (opts.only && !asked(opts.only, name, props[name])) continue; // wave 60: live-pass-scope.mjs
    // Fold mode: existing keys win — the absorbing component's authored
    // + own-record state has precedence over an absorbed wrapper's.
    if (opts.onlyMissing && props[name] !== undefined) continue;
    // wave-35 lane B9 — skip the manufactured author box (see
    // barControlAuthorBoxSuppression). Nothing to delete: the suppression
    // only fires when the static bag carries no key in these families.
    if (barSuppress.has(name) || fieldSuppress.has(name)) continue;
    const v = styles[name];
    const rule = WRITE_RULES[name];
    // Missing value (defensive — walker always supplies all names): skip.
    if (v === undefined || v === null || v === '') continue;
    // Behind the shorthand, and a default is written too: left out, the shorthand's value would stand.
    if (underShorthand.has(name)) { delete props[name]; props[name] = v; continue; }
    // wave-44 lane H2 — repairOnly: correct a static assertion, never make
    // one. No static key ⇒ nothing to repair, and nothing is added (see the
    // rule-kind doc on WRITE_RULES). Placed BEFORE deleteWhen/requirePx so a
    // repair-only property can never delete a key either: the contract is
    // "overwrite what the bake got wrong", full stop.
    // wave-52 lane L11: …unless the parent-differs proof holds (see
    // introducesOverParent) — then the live value is introduced.
    if (rule?.repairOnly && props[name] === undefined &&
        !introducesOverParent(rule, name, cmp, v, opts)) continue;
    // deleteWhen: the computed default carries no declaration.
    if (rule?.deleteWhen !== undefined && v === rule.deleteWhen) { delete props[name]; continue; }
    // requirePx: keyword sizes ('auto', 'fit-content(…)') are not concrete
    // used values — delete the stale static key instead of writing them.
    if (rule?.requirePx && !/^-?\d+(?:\.\d+)?px$/.test(v)) { delete props[name]; continue; }
    props[name] = v; // the baked post-script value
  }
  // Over-constraint drop: Chromium's resolved values populate ALL FOUR
  // insets for out-of-flow boxes (left+right+width simultaneously). CSS2
  // §10.3.7 resolves that over-constraint by IGNORING the trailing inset
  // (`right` in LTR; §10.6.4 ignores `bottom` for the block axis) — the
  // browser-side numbers are consistent only under that rule, and a native
  // applier that honours both edges would double-place the box. Keep the
  // leading inset + the concrete size, drop the redundant trailing inset.
  // When the leading inset was NOT written (auto → deleted above), the
  // trailing one is the real anchor and stays.
  // (wave-57 L2 U5: a bare text field's size is concrete too, only not written.)
  // wave 58: rtl and vertical pages ignore the LEADING one; the walker measured which (used-inset-side.mjs).
  const obeyed = obeyedInsets(styles, opts.place);
  if (props.left !== undefined && (props.width !== undefined || fieldSuppress.has('width'))) {
    delete props[obeyed.x === 'right' ? 'left' : 'right'];
  }
  if (props.top !== undefined && (props.height !== undefined || fieldSuppress.has('height'))) {
    delete props[obeyed.y === 'bottom' ? 'top' : 'bottom'];
  }
}

/**
 * Merge a full walk snapshot into the fixture: overlay every mapped
 * component, then stamp `_wpt.postLoadExtracted: true` — the delivery
 * record applyNaScoreGate consults (via build-combined-fixture's keyMap).
 * The notApplicable tag itself is deliberately NOT touched anywhere: it
 * stays in wpt-buckets.json as provenance of WHY post-load ran.
 */
export function mergePostLoadIntoFixture(fixture, stem, records, opts = {}) {
  let overlaid = 0; // how many components actually received computed state
  // wave-52 lane L11 — every record by its walk path, so each element's
  // PARENT snapshot is one lookup away (the walker recurses only into kept
  // elements, so a kept element's DOM parent is a record — or the body,
  // whose snapshot the walker returns beside the records: opts.bodyStyles).
  const byPath = new Map(records.map((r) => [r.path.join('.'), r]));
  const parentStylesOf = (rec) => (rec.path.length > 1
    ? byPath.get(rec.path.slice(0, -1).join('.'))?.styles // nearest kept parent
    : opts.bodyStyles);                                   // top level: <body>
  for (const rec of records) {
    let cmp = componentAtPath(fixture, stem, rec.path);
    // Wave 22 — the inline-chain collapse (extract-fixture collapseInlineRun)
    // absorbs pure decoration wrappers (<s>/<u>/… ) into their parent's
    // text run, so the live DOM's element walk has MORE nodes than the
    // fixture tree at exactly those paths. When the record's own path has
    // no component but the NEAREST MAPPED ANCESTOR carries the collapse
    // marker (`_decorations`), the element was absorbed by design: fold
    // its computed state into that ancestor with ancestor-wins precedence
    // (the ancestor's own record overlays LATER in walk order and would
    // overwrite conflicts anyway — but we guard explicitly by only
    // writing keys the ancestor does not already carry from ITS record).
    // This is honest, not a silent skip: the wrapper's post-script state
    // that MATTERS (decoration color via currentColor, the recalc-002
    // shape) is exactly the state the collapse hoisted onto the parent.
    if (!cmp) {
      for (let cut = rec.path.length - 1; cut >= 1 && !cmp; cut--) {
        const anc = componentAtPath(fixture, stem, rec.path.slice(0, cut));
        if (anc && anc._decorations) cmp = anc;
      }
      if (cmp) {
        overlayComputedOnComponent(cmp, rec.styles, { onlyMissing: true, only: opts.only });
        overlaid++;
        continue;
      }
      // No collapse ancestor either — mappingMismatch() ran before merge,
      // so this is a programming error: fail LOUDLY rather than silently
      // under-overlaying.
      throw new Error(`post-load merge: no component at path ${rec.path.join('.')}`);
    }
    // wave-52 lane L11: the parent snapshot + DOM tag feed the colour
    // introduce route (introducesOverParent); nothing else reads them.
    overlayComputedOnComponent(cmp, rec.styles,
      { only: opts.only && partHasText(componentAtPath(fixture, stem, [rec.path[0]]) ?? cmp) ? opts.only : null, parentStyles: parentStylesOf(rec), tag: rec.tag, link: rec.link, field: rec.field, bareField: opts.bareField,
        place: rec.place, bareButton: rec.tag === 'button' ? opts.bareButton : null });
    if (!opts.only || opts.only.has('text-decoration-line')) overlayDecoration(cmp, rec.styles, rec.tag);
    applyPlaceholderInk(cmp, rec.field, opts.bareField);
    dropAnchorAlignment(cmp, rec);
    // wave-57: insets of a generated box that only an anchor layout resolves.
    bakePseudoPlaces(cmp, rec.pseudoPlaces);
    overlaid++;
  }
  // The delivery stamp (gate contract; see inject-wpt-block.applyNaScoreGate).
  fixture._wpt.postLoadExtracted = true;
  return overlaid;
}

// ── Browser plumbing ─────────────────────────────────────────────────────────

// One shared browser per process (the proving set is 12 page loads — a
// launch per test would dominate wall time). Lazily created; callers MUST
// closePostLoadBrowser() before exit (CLI + extract-fixture's hook do).
let _browser = null;
// Exported since wave 56: shadow-flatten.mjs works in the same batch and must
// share this instance, its wedge recovery and its close().
export async function getBrowser() {
  if (_browser) return _browser;                    // reuse across tests
  _browser = await puppeteer.launch({
    headless: 'new',                                // same mode as browser-ref
    args: BROWSER_LAUNCH_ARGS,                      // the shared flag contract
    protocolTimeout: 300_000,                       // long-run safety margin
  });
  return _browser;
}

/** Close the shared browser (no-op when never launched). */
export async function closePostLoadBrowser() {
  if (_browser) { await _browser.close(); _browser = null; }
}

// ── wave-32 lane R: WEDGED-CHROMIUM RECOVERY ─────────────────────────────────
//
// THE FAILURE (skeptic finding, wave-31). The browser is SHARED across a
// whole batch — 1,850 tests in a corpus re-extraction, a full section in
// section-runner.sh. When the Chromium process dies or its DevTools pipe
// wedges, every remaining test inherits the corpse: each one opens a page
// against a dead target, waits out `protocolTimeout` (300 s) or the goto
// timeout (30 s), and fails. The batch does not stop — it BURNS. At 300 s a
// test, a wedge 200 tests from the end costs ~17 hours of nothing, and the
// run's only signal is a wall of identical timeouts whose real cause scrolled
// off the top.
//
// THE CONTRACT (three parts, all deliberate):
//  1. RECOGNISE, don't guess. `isWedgedBrowserError` matches only the
//     puppeteer/CDP transport failures that mean "this browser instance is
//     unusable" — protocol timeout, target/session/connection closed, a
//     crashed target. A page-level failure (navigation timeout on a slow
//     file://, an evaluate throwing) is NOT a wedge and must keep its
//     existing behaviour, or a genuine per-test bug would be masked by a
//     relaunch loop.
//  2. DISCARD, don't close. A wedged browser cannot answer `close()` either
//     — awaiting it is how a recovery path itself hangs. The handle is
//     dropped and the process killed best-effort, so the NEXT getBrowser()
//     launches a fresh instance.
//  3. RETRY THE FAILED TEST EXACTLY ONCE, then bail to static. The failed
//     test is the one we have least reason to trust, and re-running it on a
//     fresh browser is what "continue FROM the failed test" means (as opposed
//     to skipping it and continuing after it). A second wedge on a fresh
//     instance is not transport noise — it is that test killing Chromium —
//     so it takes the ordinary bail-to-static path with a LOUD reason rather
//     than relaunching forever.
//
// Retrying is safe against the bail-to-static contract: the fixture is only
// mutated at the very end of a successful pass (mergePostLoadIntoFixture /
// structureExtractFromLivePage), so a mid-way wedge leaves it byte-identical
// and the second attempt starts from the same input the first did.

/** The CDP/puppeteer transport failures that mean "this browser is dead". */
const WEDGED_BROWSER_RX =
  /protocoltimeout|runtime\.callfunctionon timed out|target closed|session closed|connection closed|websocket is not open|target crashed|browser has disconnected|protocol error/i;

/**
 * Is this error a wedged-browser transport failure (as opposed to a
 * page-level failure the caller should keep handling itself)?
 *
 * Deliberately message-based: puppeteer does not export stable error classes
 * for the whole set, and the strings above are the ones its transport layer
 * actually produces. Exported so the contract is unit-pinned rather than
 * asserted only by a live wedge nobody can reproduce on demand.
 */
export function isWedgedBrowserError(err) {
  if (!err) return false;
  const text = `${err.name ?? ''} ${err.message ?? err}`;
  // A NAVIGATION timeout is a page fact, not a transport fact — the browser
  // is alive and the next test will run fine. Excluded explicitly so the
  // generic /timed out/ shapes above cannot swallow it.
  if (/navigation timeout|waiting for selector/i.test(text)) return false;
  return WEDGED_BROWSER_RX.test(text);
}

/**
 * Drop the shared browser WITHOUT awaiting a clean close (see contract 2).
 * Best-effort kill so the OS reclaims the process; any error here is itself
 * a symptom of the wedge and must not replace the original failure.
 */
export async function discardPostLoadBrowser() {
  const dead = _browser;
  _browser = null;                    // next getBrowser() launches fresh
  if (!dead) return;
  try {
    const proc = dead.process?.();
    if (proc) proc.kill('SIGKILL');   // do not negotiate with a wedged pipe
  } catch { /* already gone — nothing to reclaim */ }
}

/**
 * Run one browser-backed attempt with wedge recovery (contract 3).
 *
 * Pure control flow over two injected effects, so the retry policy is
 * testable without a real Chromium: `attempt()` performs the work and
 * `discard()` throws the browser away.
 *
 * @returns the attempt's result, or a `bailed` outcome when a fresh browser
 *          wedged on the same test too.
 */
export async function runWithBrowserRecovery(attempt, discard = discardPostLoadBrowser) {
  try {
    return await attempt();
  } catch (err) {
    // Not a transport failure → the caller's own error, unchanged.
    if (!isWedgedBrowserError(err)) throw err;
    await discard();
    try {
      return await attempt();
    } catch (err2) {
      if (!isWedgedBrowserError(err2)) throw err2;
      // A fresh instance wedged on the same input: this test kills Chromium.
      // Leave the browser discarded so the REST of the batch runs clean.
      await discard();
      return {
        status: 'bailed',
        reason: `browser-wedged-twice (${(err2.message ?? err2).toString().slice(0, 120)})`,
      };
    }
  }
}

/**
 * Run post-load extraction for one test and (on success) bake the result
 * into `fixture` in place. Returns `{ status, reason?, records? }` where
 * status ∈ 'extracted' | 'declined' | 'bailed':
 *   - 'declined' — static pre-check says the state is unrepresentable
 *     (top-layer); no browser was launched;
 *   - 'bailed'   — the live page failed a runtime cross-check (unstable /
 *     scrolled / structure drift outside the requires-script-mutation
 *     population); fixture left byte-identical, the wave-15 exclusion stays;
 *   - 'extracted' — computed state delivered, fixture stamped. When the
 *     wave-20 structure path ran, `structure: true` rides along and the
 *     fixture ALSO carries `_wpt.structureExtracted` (tree re-extracted from
 *     the serialized post-script DOM, then state-baked).
 */
export async function postLoadAugmentFixture(fixture, testRel, names = null) {
  // wave 60: a page the bucketer names is read whole, as before.
  const only = hasWallTag((await notApplicableIndex())[testRel]) ? null : names;
  // wave-32 lane R: one wedge-recovery wrapper around the real pass (see the
  // WEDGED-CHROMIUM RECOVERY banner). Every existing status flows through
  // untouched; the only new outcome is 'bailed' with a browser-wedged-twice
  // reason, which is the ordinary bail-to-static path.
  return runWithBrowserRecovery(() => postLoadAugmentOnce(fixture, testRel, only));
}

/** The single post-load pass. Wrapped by postLoadAugmentFixture. */
async function postLoadAugmentOnce(fixture, testRel, only) {
  const testAbs = join(WPT_DIR, testRel);
  const html = await readSource(testAbs);
  // Static decline first — cheap, and avoids a browser launch for the
  // whole top-layer family.
  // wave 58: except where the open box can be written as an ordinary one
  // (top-layer-bake.mjs); whether it can is only known on the live page.
  const decline = postLoadDecline(html);
  // Static traversal identity (paths + tags) for the mapping cross-check.
  const { paths: staticPaths, rules: staticRules } = await staticPathsForHtml(html, testAbs);
  // Live page under the browser-ref rendering contract.
  const browser = await getBrowser();
  const page = await browser.newPage();
  try {
    // Viewport BEFORE goto so the page's own onload layout reads (the
    // dynamic-change family forces layout mid-script) run at the pipeline's
    // canvas, not puppeteer's 800×600 default.
    // wave-25 round 3 (BAKE VIEWPORT ALIGNMENT): the pipeline canvas is the
    // ref's CONTENT space — 358×568, the exact viewport capture-browser-ref
    // renders at — NOT the 390×600 outer canvas. The 16px frame is applied
    // to the ref PNG in image space, so a page laid out at 390 with a 16px
    // body pad has the same content WIDTH but a 32px-larger ICB: `100vw`,
    // `100vh`, `min-height:100vh` and every ICB-relative computed inset came
    // back 32px too big and got baked into the fixture.
    await page.setViewport({
      width: REF_RENDER_WIDTH, height: REF_RENDER_MIN_HEIGHT, deviceScaleFactor: 1,
    });
    if (decline) await prepareTopLayerPage(page);
    // file:// so relative resources resolve — same as capture-browser-ref.
    await page.goto('file://' + encodeURI(testAbs), { waitUntil: 'load', timeout: 30_000 });
    // The identical zero-specificity canvas frame the ref capture injects
    // (white canvas, pad, black ink, Inter faces, line-height pin) — see
    // capture-browser-ref.renderOne for the full per-declaration rationale.
    // wave-20: injected via evaluate (not addStyleTag) so the tag carries
    // CANVAS_FRAME_STYLE_ID — the structure serializer must strip it, since
    // the canvas frame belongs to the CAPTURE pipeline, never the fixture.
    const bodyGone = await page.evaluate(({ id, css }) => {
      // A script may have removed the body or moved the head away (css-pseudo/first-letter-of-html-root-refcrash,
      // wave 58 L17). Empty ones paint nothing, and everything below reads the page through them.
      const root = document.documentElement, bodyGone = !document.body;
      if (!document.head) root.prepend(document.querySelector('head') ?? document.createElement('head'));
      if (bodyGone) root.append(document.createElement('body'));
      const s = document.createElement('style'); // same effect as addStyleTag
      s.id = id;                                 // …but identifiable later
      s.textContent = css;                       // the shared frame contract
      document.head.appendChild(s);              // head, like addStyleTag did
      // wave 58: this sheet moves text after the page's own script has scrolled, and scroll anchoring would then
      // correct the offset the script set. A constructed sheet is no part of the serialised page.
      const still = new CSSStyleSheet();
      still.replaceSync('* { overflow-anchor: none }');
      document.adoptedStyleSheets.push(still);
      return bodyGone;
    }, {
      id: CANVAS_FRAME_STYLE_ID,
      // wave-25 round 3: the SHARED factory, not a copy. Identical bytes to
      // the sheet capture-browser-ref injects — zero body pad, flow-root
      // body, the v4.1 ink/font/line-height pins.
      css: await canvasFrameCss(),
    });
    // fonts.ready + double-rAF: the browser-ref settle lesson — the data-URI
    // Inter faces load async, and geometry snapshotted before the relayout
    // with the loaded face would wrap differently than the ref/harness.
    await page.evaluate(() => document.fonts.ready.then(
      () => new Promise((r) => requestAnimationFrame(() => requestAnimationFrame(r))),
    ));
    if (decline && !await settleTopLayerPage(page)) return { status: 'declined', reason: `${decline} (never settled)` };
    // Walker params — the shared filter constants, serialized for the page.
    const params = {
      headOnly:   [...HEAD_ONLY_TAGS],
      inlineMerge: [...INLINE_MERGE_TAGS],
      // styledTags from the SAME rule set the static tree used — recompute
      // here so both sides of the mapping share one guard.
      styledTags: [...collectStyledTags(parseCss(await documentCss(stripComments(html), testAbs)))],
      maxDepth: BODY_WALK_MAX_DEPTH,
      propNames: WALKED_PROPERTIES,
    };
    // Settle-stability: two snapshots 100 ms apart must be identical.
    await noteKeptPhrases(page, staticPaths, params);
    const snap1 = await page.evaluate(inPageWalker, params);
    await new Promise((r) => setTimeout(r, 100));
    const snap2 = await page.evaluate(inPageWalker, params);
    // wave-20 mutation-settled check FIRST: an element-count drift between
    // the two snapshots means a timer/rAF loop is STILL creating or removing
    // elements — structure re-extraction would serialize a moving target, so
    // it bails with its own reason (more diagnostic than the generic
    // stability bail the same drift would also trip below).
    if (snap1.records.length !== snap2.records.length) {
      return { status: 'bailed', reason: 'mutation-not-settled' };
    }
    if (!snapshotsStable(snap1, snap2)) {
      return { status: 'bailed', reason: 'unstable-after-settle' };
    }
    // Scroll guard: any element-level or document-level offset means the
    // visual state depends on scroll positions the IR cannot carry.
    if (snap2.docScrollTop !== 0 || snap2.docScrollLeft !== 0) {
      return { status: 'bailed', reason: 'scroll-offset-undeliverable (the document)' };
    }
    // wave 58: what the wire has no word for is said in plain boxes instead, and the page is read again as a whole. A
    // pass that refuses leaves the old outcome; the page is thrown away with it.
    const scrolled = snap2.records.some((r) => r.scrollTop !== 0 || r.scrollLeft !== 0)
      || (anchorInsetMismatch(snap2.records) && (decline || await page.evaluate(inPageFloatsWrap)));
    if (decline || scrolled || await layCaret(page, fixture)) {
      const { reason, frame } = decline ? await lowerTopLayer(page) : {};
      if (reason) return { status: 'declined', reason: `${decline} (${reason})` };
      const placed = scrolled ? await unscrollPage(page) : null;
      if (placed) return { status: 'bailed', reason: `scroll-offset-undeliverable (${placed})` };
      const outcome = await structureExtractFromLivePage(page, fixture, testRel, testAbs, fixtureStem(testRel));
      const taken = outcome.status === 'extracted';
      if (taken && frame) await stampFrame(fixture, fixtureStem(testRel), frame);
      // `rewritten`: a later pass that opens the authored page again would find other elements there.
      return { ...outcome, rewritten: taken };
    }
    // wave-29 anchor guard: the resolved insets we are about to bake must
    // BE the anchored offsets. Checked before the mapping cross-check
    // because it is cheaper and its bail is more diagnostic — a fixture that
    // maps perfectly but carries pre-alignment insets is the worse failure
    // (it would be stamped delivered and re-scored). See anchorInsetMismatch.
    const anchorGap = anchorInsetMismatch(snap2.records);
    // Wave 58 (L17): such a box is delivered at the place it was painted; only one without a px place still bails.
    if (anchorGap && !placeAnchoredBoxes(snap2.records)) {
      return { status: 'bailed', reason: `anchor-inset-undeliverable (${anchorGap})` };
    }
    // The static tree is that of a body the page no longer has, so none of it stands.
    if (bodyGone) return await structureExtractFromLivePage(page, fixture, testRel, testAbs, fixtureStem(testRel));
    // Element-mapping cross-check: static walk vs live walk.
    const mismatch = mappingMismatch(staticPaths, snap2.records);
    if (mismatch) {
      // wave-20 bail-to-trigger conversion: for the requires-script-mutation
      // population the drift IS the wall — deliver it by re-extracting the
      // fixture's STRUCTURE from the settled live DOM (see the structure
      // section above). Everything else keeps the wave-16 bail.
      if (shouldStructureExtract((await notApplicableIndex())[testRel], mismatch)) {
        // wave-21 collision fix: the stem MUST be the same subdir-encoded
        // fixtureStem() extractFixture seeded buildComponents' idPrefix
        // with — component ids in the fixture are `<stem>__N…`, so a bare
        // basename here would rebuild the structure under ids the fixture
        // doesn't contain for every nested test.
        const stem = fixtureStem(testRel);
        // `await` is load-bearing: a bare `return promise` inside this
        // try/finally would run the finally (page.close) BEFORE the structure
        // path finished evaluating against that very page.
        return await structureExtractFromLivePage(page, fixture, testRel, testAbs, stem);
      }
      return { status: 'bailed', reason: `element-mapping-mismatch (${mismatch})` };
    }
    // wave 56: same elements, but did the script change their text? The same tag gate as above keeps this to the tests
    // that are known to mutate the page. A bail of the re-extraction left the fixture untouched, so unlike the element
    // case the overlay below can still deliver the computed styles, which is what these tests got before.
    const mutates = (await notApplicableIndex())[testRel]?.includes(STRUCTURE_TRIGGER_TAG);
    const textDrift = mutates
      ? textMismatch(documentTexts(html, staticRules), await liveDocumentTexts(page, testAbs)) : null;
    if (textDrift) {
      const outcome = await structureExtractFromLivePage(page, fixture, testRel, testAbs, fixtureStem(testRel));
      if (outcome.status === 'extracted') return outcome;
      console.warn(`post-load: ${testRel} changed its text (${textDrift}) but ${outcome.reason}; static text kept`);
    }
    // wave-29 S-RC5: re-derive the `_pseudo` bags from the settled DOM
    // BEFORE the overlay + stamp. Order matters twice over: (a) its bail
    // must leave the fixture byte-identical, which is only true while
    // mergePostLoadIntoFixture has not yet written the computed state or the
    // delivery stamp; (b) it is the last cross-check, so a fixture that
    // reaches the stamp has passed every "the thing we are about to call
    // delivered really is post-load" test — including generated content
    // (see the S-RC5 banner: a class-only mutation keeps the cheap overlay
    // path, so this is the ONLY place that repair can happen).
    const pseudo = await rePseudoFromLivePage(page, fixture, testRel, html, testAbs);
    if (pseudo.status === 'bailed') {
      return { status: 'bailed', reason: pseudo.reason };
    }
    await placeCutAnchoredBoxes(page, snap2.records);
    // Delivered — overlay + stamp. wave-21 collision fix: componentAtPath
    // reconstructs ids as `<stem>__N…`, so the stem must be the SAME
    // subdir-encoded fixtureStem() the fixture's ids were built from.
    const stem = fixtureStem(testRel);
    await readAreaPlaces(page, snap2.records);
    await readLinkInk(page, snap2.records);
    const overlaid = mergePostLoadIntoFixture(fixture, stem, snap2.records,
      { only, bodyStyles: snap2.bodyStyles, bareField: await readBareField(page, snap2.records),
        bareButton: await readBareButton(page, snap2.records) });
    // Same as the structure path: text beside the body joins the finished tree.
    insertHtmlText(fixture, stem, await page.evaluate(inPageHtmlText, HTML_TEXT_PROPERTIES));
    // wave-56: a steady block caret is painted by no runtime — bake it as the
    // inline box the WPT refs use (block-caret-bake.mjs). After the merge, so
    // the element's own component already carries its computed state.
    const caret = bakeBlockCaret(fixture, await page.evaluate(inPageBlockCaret));
    return { status: 'extracted', overlaid, caret, records: snap2.records,
             // Surfaced in the CLI/extract-fixture log line so a bag repair
             // is visible in a batch run rather than silent.
             pseudoRederived: pseudo.changed, bagsNote: pseudo.bagsNote };
  } finally {
    // wave-32 lane R: a wedged browser cannot close its page either, and an
    // exception thrown HERE would replace the transport error the recovery
    // wrapper needs to see. Swallow it — the page dies with the process the
    // discard path is about to kill.
    await page.close().catch(() => {}); // one page per test; browser is shared
  }
}

// ── CLI ──────────────────────────────────────────────────────────────────────
//
// End-to-end per test: static extraction (extractFixture) → post-load
// augmentation → writeFixturePair. Declines/bails still WRITE the static
// pair (that IS the bail-to-static contract) and are reported per test.
async function main() {
  const inputs = process.argv.slice(2).filter((a) => a !== '--force');
  // --force runs tests that carry no wall tag too (debug aid); the default
  // activation is EXACTLY the wall-tagged population (header contract).
  const force = process.argv.includes('--force');
  if (inputs.length === 0) {
    console.error('usage: post-load-extract.mjs [--force] <relative-test-path>...');
    process.exit(1);
  }
  let hardFail = 0;
  const tally = { extracted: 0, declined: 0, bailed: 0, skipped: 0 };
  try {
    for (const rel of inputs) {
      try {
        // wave-30 A3: the static pass now runs FIRST, because its
        // `unsupportedRules` count is the second activation route (see
        // shouldPostLoadExtract). Reordering costs a stdlib-only extraction
        // on skipped tests and buys the gate its input; the skip branch
        // still writes NOTHING, so the CLI's on-disk behaviour for
        // non-activated tests is unchanged.
        //
        // wave-30 fix-T2: that reordering ALSO put extract-fixture's own
        // rejections ahead of the gate, so an input the gate would have
        // SKIPPED became a hard ERROR — `post-load-extract.mjs
        // css/CSS2/abspos/abspos-in-block-in-inline-in-relpos-inline.html`
        // (bucket C, which extract-fixture refuses by design with "is not in
        // bucket A or B") skipped cleanly before A3 and threw after it. The
        // catch restores the skip WITHOUT giving up route 2: a failed static
        // pass simply has no `unsupportedRules` to offer, so the gate is
        // re-asked on route 1 (wall tags) alone, which needs no static input.
        // A test the gate ACTIVATES still surfaces the real error.
        let result;
        try {
          result = await extractFixture(rel);              // static pass
        } catch (err) {
          if (!force && !(await shouldPostLoadExtractFor(rel, 0))) {
            console.log(`skip      ${rel} (no extraction-wall tag; static pass declined: ${err.message ?? err})`);
            tally.skipped++;
            continue;
          }
          throw err;                                       // → ERROR row below
        }
        // Activation gate: wall-tagged tests, plus tests whose own rule pass
        // reported dropped rules.
        if (!force && !(await shouldPostLoadExtractFor(rel, result.unsupportedRules))) {
          console.log(`skip      ${rel} (no extraction-wall tag, no dropped rules)`);
          tally.skipped++;
          continue;
        }
        const outcome = await postLoadAugmentFixture(result.fixture, rel);
        await writeFixturePair(result);                    // write either way
        tally[outcome.status]++;
        // wave-20: structure-path successes are visibly distinct in the log
        // (the fixture's component TREE was re-extracted, not just overlaid).
        console.log(`${outcome.status.padEnd(9)} ${rel}` +
          (outcome.reason ? ` (${outcome.reason})`
            : outcome.structure
              ? ` (structure re-extracted: ${outcome.elements} elements, ${outcome.overlaid} components overlaid)`
              // wave-29 S-RC5: a re-derived pseudo bag is a REPAIR (the
              // fixture was about to be stamped delivered with pre-mutation
              // generated content) — never let it land silently.
              : ` (${outcome.overlaid} components overlaid` +
                `${outcome.pseudoRederived ? `, ${outcome.pseudoRederived} pseudo bags re-derived` : ''}` +
                `${outcome.bagsNote ? `, ${outcome.bagsNote}` : ''}` +
                // wave-56: a baked (or declined) block caret is named too.
                `${outcome.caret?.note ? `, ${outcome.caret.note}` : ''})`));
      } catch (err) {
        hardFail++;
        console.error(`ERROR     ${rel}: ${err.message ?? err}`);
      }
    }
  } finally {
    await closePostLoadBrowser(); // never leak the shared browser
  }
  console.log(`post-load-extract: extracted=${tally.extracted} declined=${tally.declined} ` +
              `bailed=${tally.bailed} skipped=${tally.skipped} errors=${hardFail}`);
  process.exit(hardFail > 0 ? 1 : 0);
}

if (import.meta.url === `file://${process.argv[1]}`) {
  main().catch((err) => {
    console.error('post-load-extract: fatal:', err);
    process.exit(1);
  });
}
