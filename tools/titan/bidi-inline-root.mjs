// tools/titan/bidi-inline-root.mjs — wave 56 lane L5 unit U2: a bake root for
// an isolated inline element directly under <body>.
//
// THE DEFECT, measured (css-text/bidi/empty-span-001, 0.90 / 0.79 / 0.79):
// twelve `<span dir="auto">1;234;56א;</span><br>` rows. The span resolves to
// `direction: rtl` and has no block-level ancestor but <body>, which the bake
// may not reposition — so the bake declined. What reached the runtimes was a
// lone `direction: rtl`: web painted the pieces in left-to-right order
// (`direction` alone does nothing on an inline box, css-writing-modes-4 §2.1),
// and both natives aligned the box to the right edge of the page (the start
// edge of the span's OWN direction instead of its container's).
//
// WHY THIS ONE INLINE IS SAFE TO ANCHOR ON. HTML §15.3.4's UA sheet gives
// every `[dir]` element `unicode-bidi: isolate`, and an isolate is ordered as
// a paragraph of its own whose neighbours see it as ONE neutral object (UAX#9
// §2.4, css-writing-modes-4 §2.2). So its content can be laid out alone and
// the result put back as one atom — which is what an inline-block is (CSS 2.1
// §9.2.2). Any other `unicode-bidi` lets the content reorder with the text
// around it, and still declines (all-prop-001: `bidi-override`).
//
// WHAT CHANGES ON THE COMPONENT. The bake's root needs a used width and
// height; neither applies to an inline box (CSS 2.1 §10.2, §10.5), so the root
// becomes `display: inline-block`. `vertical-align: top` keeps the line box
// where it was: with no in-flow text left, the inline-block's baseline is its
// bottom margin edge (§10.8.1), and baseline alignment would add the strut's
// descent under every row.
//
// Pure; the walker records the facts it reads. "One line" is unit U4's test:
// bidi reordering alone gives these one-line spans 6-7 client rects.
import { isOneLineInline } from './bidi-one-line-inline.mjs';

/**
 * May this walk record serve as a bake root although it is inline? The walker
 * fills `inlineRoot: { unicodeBidi, edges }` for depth-0 `display: inline`
 * elements only; without it (nested, block-level, an older walk) → false.
 *  - isolate: see the banner;
 *  - one client rect, or several tiling one line (`eps`: the caller's
 *    RUN_ADJACENCY_EPS): a wrapped inline has no single box to size;
 *  - every margin, border and padding edge zero: block-axis edges do not move
 *    an inline's line but do move an inline-block's, so an edged inline is not
 *    the same box after the conversion.
 */
export function isInlineBakeRoot(el, eps) {
  return el?.inlineRoot?.unicodeBidi === 'isolate'
    && (el.rectCount === 1 || isOneLineInline(el.lineRects, eps))
    && el.inlineRoot.edges.every((v) => v === 0);
}

/** The extra declarations such a root carries on top of rootProperties. */
export function inlineRootProperties(el, eps) {
  return isInlineBakeRoot(el, eps) ? { display: 'inline-block', 'vertical-align': 'top' } : {};
}
