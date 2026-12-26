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
// around it, and declines — unless there is no text around it.
//
// WAVE 58 (L34 U1), AN INLINE ALONE IN ITS PARAGRAPH. css-cascade/all-prop-001:
// `<p>…</p> <div>…</div>` with the div `display: inline; direction: rtl;
// unicode-bidi: bidi-override`. The div is the whole paragraph, so nothing can
// reorder with it and it is an atom whatever its `unicode-bidi`. Neither native
// runtime applies an override: iOS drew the digits backwards, and Android drew
// them backwards and lost the last three. `isAloneInParagraph` is the fact the
// in-page walker records.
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
 *  - isolate, or alone in its paragraph: see the banner;
 *  - one client rect, or several tiling one line (`eps`: the caller's
 *    RUN_ADJACENCY_EPS): a wrapped inline has no single box to size;
 *  - every margin, border and padding edge zero: block-axis edges do not move
 *    an inline's line but do move an inline-block's, so an edged inline is not
 *    the same box after the conversion.
 */
export function isInlineBakeRoot(el, eps) {
  return (el?.inlineRoot?.unicodeBidi === 'isolate' || el?.inlineRoot?.alone === true)
    && (el.rectCount === 1 || isOneLineInline(el.lineRects, eps))
    && el.inlineRoot.edges.every((v) => v === 0);
}

/** The extra declarations such a root carries on top of rootProperties. */
export function inlineRootProperties(el, eps) {
  if (!isInlineBakeRoot(el, eps)) return {};
  // `top` alignment puts the box at the top of its line. An inline in another
  // face than the line's own stands lower (all-prop-001: 18 px of Times in a
  // 20 px line, 2 px down); the root is relative, so `top` says that.
  const down = el.inlineRoot.offsetInLine ?? 0;
  return { display: 'inline-block', 'vertical-align': 'top', ...(down && el.position === 'static' ? { top: `${down}px` } : {}) };
}

/**
 * Is this inline element the only inline content between two block boxes (CSS
 * 2.1 §9.2.1.1: an anonymous block box of its own)? Runs INSIDE the page (the
 * bake passes its source text), so it uses the DOM only. White space, comments
 * and `display: none` are skipped; anything else that is not a block-level box
 * in flow — text, a `<br>`, a float — counts as company.
 */
export function isAloneInParagraph(el) {
  const blocks = ['block', 'flow-root', 'flex', 'grid', 'table', 'list-item'];
  return ['previousSibling', 'nextSibling'].every((side) => {
    for (let n = el[side]; n; n = n[side]) {
      if (n.nodeType === 3 && n.nodeValue.trim()) return false;
      if (n.nodeType !== 1) continue;
      const cs = getComputedStyle(n);
      if (cs.display === 'none') continue;
      return blocks.includes(cs.display) && cs.float === 'none' && ['static', 'relative'].includes(cs.position);
    }
    return true;                                  // the edge of the parent
  });
}

/** How far this inline's box starts below the top of its line box, in px. Runs
 *  inside the page: an empty `vertical-align: top` box marks the line's top. */
export function offsetInLine(el) {
  const mark = document.createElement('span');
  mark.style.cssText = 'all: initial; display: inline-block; width: 0; height: 0; vertical-align: top';
  el.before(mark);
  const down = el.getBoundingClientRect().top - mark.getBoundingClientRect().top;
  mark.remove();
  return Math.round(down * 100) / 100;
}

/**
 * A bake writes its values over the authored ones, and a key that already
 * exists keeps its place. One that stands before an `all` would then be reset by
 * it (css-cascade-4 §3.1; all-prop-001: `width: 0.5em … all: initial`), so every
 * declaration before `all` leaves first, except the two `all` never touches.
 */
export function dropWhatAllResets(properties) {
  if (!properties || !('all' in properties)) return;
  for (const k of Object.keys(properties)) {
    if (k === 'all') return;
    if (k !== 'direction' && k !== 'unicode-bidi') delete properties[k];
  }
}
