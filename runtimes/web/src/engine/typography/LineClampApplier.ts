// LineClampApplier.ts — emits CSS declarations from a LineClampConfig.
// Web is the privileged platform for typography: native CSS `lineClamp`
// handles every variant we parse.  This file only formats and returns.

import type { CSSProperties } from 'react';
import type { LineClampConfig } from './LineClampConfig';

// Output type widened to CSSProperties because the legacy `-webkit-*` keys
// we emit for the line-clamp shim are not always present in csstype; see MDN:
//   https://developer.mozilla.org/docs/Web/CSS/line-clamp
export type LineClampStyles = CSSProperties;

export function applyLineClamp(config: LineClampConfig): LineClampStyles {
  const out: Record<string, string | number> = {};                 // loose accumulator
  if (config.value === undefined) return out as LineClampStyles;       // nothing to emit
  // wave-37 lane W2 — `line-clamp: auto` resolves to a COUNT before it can be
  // emitted: no shipping browser implements the `line-clamp` longhand (checked
  // on the corpus's own capture browser, Chrome 151: CSS.supports('line-clamp',
  // '3') === false), so the only lever is legacy `-webkit-line-clamp`, whose
  // grammar is `none | <integer [1,∞]>`.  The extractor did the resolution;
  // here we pick which of the three shapes that leaves us in.
  if (config.auto) {
    const n = config.autoLines;
    if (n === undefined) {
      // Unresolved constraint (percentage / calc() max-height, `line-height:
      // normal` against a px bound) — or no block-size constraint at all, in
      // which case `auto` is spec-correctly a no-op.  Emit nothing rather than
      // guess a line count; overflow stays visible, matching an unclamped box.
      return out as LineClampStyles;
    }
    if (n < 1) {
      // `max-height:0` (or a sub-line bound): zero line boxes fit.  0 is
      // outside -webkit-line-clamp's grammar, so clip with overflow instead —
      // the max-height declaration the sizing engine already emitted supplies
      // the bound, and hidden overflow makes it actually cut.
      out.overflow = 'hidden';
      return out as LineClampStyles;
    }
    // The clamp itself: cap the block size at exactly N line boxes and hide
    // what falls past it.  `${n}lh` is emitted rather than a pixel count so
    // the browser resolves the line box with the element's OWN used
    // line-height — the same number the extractor floored, without the
    // runtime having to re-derive `normal`.  This overwrites the max-height
    // the sizing engine already emitted, which is correct and never grows the
    // box: N is the floor of that very constraint expressed in lines.
    //
    // Deliberately NOT the `-webkit-box` + `-webkit-line-clamp` trio the
    // integer path uses below.  That trio does add the block ellipsis, but
    // `display:-webkit-box` re-parents block CHILDREN as box items, and 30 of
    // the corpus's 45 `line-clamp: auto` tests clamp a container with element
    // children.  MEASURED (probe fix1 vs fix2, 45 bucket-A tests): the trio
    // scored 35/45 and collapsed line-clamp-auto-046 (`contain: size` child)
    // to a BLANK capture — Chrome resolves that box to one line box, 32px,
    // and the yellow subject disappears entirely.  Geometry-only scored 36/45
    // with no such cliff.  The missing "…" costs a few px of ink on one line;
    // the wrong box costs the whole test.
    out.lineClamp = n;                                              // standards key, for engines that ship it
    out.maxHeight = `${n}lh`;                                       // clamp point: N whole line boxes
    // wave 58 L20 — cut below the clamp point only: a clamp hides lines, not
    // the end of a word wider than the box (line-clamp/block-ellipsis-023).
    // `visible` keeps its value beside `clip` (css-overflow-3 §3.1), but the
    // pair makes no formatting context, which a clamped box is (css-overflow-4
    // §5.1). Written for a plain block; `clampedBoxStyle` below, which knows
    // the element and the author's `display`, corrects it for every other box.
    out.overflowX = 'visible';
    out.overflowY = 'clip';
    out.display = 'flow-root';
    return out as LineClampStyles;
  }
  const v = config.value;                                             // ready string/number
  out.lineClamp = v;                                                   // native CSS property
  // Line-clamp shim: Chromium/Safari require the -webkit-box trio for the
  // clamp behaviour to activate.  We emit all four keys; modern browsers
  // prefer the standard `line-clamp` anyway so this is safe to double-stamp.
  if (v !== 'none') {                                                  // keep UA default when 'none'
    out.display = '-webkit-box';                                      // required flex-like container
    (out as Record<string, string | number>)['WebkitBoxOrient'] = 'vertical'; // required axis
    (out as Record<string, string | number>)['WebkitLineClamp'] = v as string | number; // legacy key
    out.overflow = 'hidden';                                          // required for clamp to take effect
    // The end of the last line is corrected after layout: LineClampPlacement.ts.
  }
  return out as LineClampStyles;
}

// Elements the browser lays out as a plain block (HTML §15.3).
const PLAIN_BLOCK = /^(div|p|h[1-6]|ul|ol|dl|dt|dd|menu|blockquote|pre|address|center|figure|figcaption|section|article|nav|header|footer|main|aside|hgroup|search|form|details|body)$/;

/**
 * Correction for the clamp without a marker once the element is known, or null.
 * `flow-root` may replace `block` only: on a list item it would take the marker
 * away, on a cell or a caption the place in the table, and an inline box would
 * become a block. Those boxes keep their type and the `overflow: hidden` they
 * had before wave 58, which cuts a wide word at the side too.
 */
export function clampedBoxStyle(
  elementName: string, style: Record<string, unknown>, properties: Array<{ type: string }>,
): CSSProperties | null {
  const geometry = style.overflowX === 'visible' && style.overflowY === 'clip' && /lh$/.test(String(style.maxHeight));
  if (!geometry || !properties.some((p) => p.type === 'LineClamp')) return null;
  const authored = properties.some((p) => p.type === 'Display') ? style.display : undefined;
  const display = authored ?? (elementName === 'li' ? 'list-item' : PLAIN_BLOCK.test(elementName) ? 'block' : undefined);
  if (display === 'block' || display === 'flow-root') return { display: 'flow-root' };
  if (display === 'list-item') return { display: 'flow-root list-item' };
  return { display: authored as CSSProperties['display'], overflowX: 'hidden', overflowY: 'hidden' };
}

/**
 * wave 58 — `continue: collapse` (css-overflow-4 §5.2) hides the lines that do
 * not fit into the box, and no browser has it. With a `max-height` of whole
 * line boxes every line either fits or starts below that edge, so a clip at the
 * edge draws the same (css-overflow/line-clamp/continue-001: lines 4 and 5 were
 * painted under the box). Another `max-height` would cut a line in half: the
 * declaration stays without effect, and applyGeneric has logged it.
 */
export function collapseAtMaxHeight(styles: Record<string, unknown>, collapses: boolean): void {
  if (!collapses || !/^\d+lh$/.test(String(styles.maxHeight))) return;
  if (styles.overflowY === undefined || styles.overflowY === 'visible') styles.overflowY = 'clip';
}

/**
 * wave 58 — line clamping applies to every block container (css-overflow-4
 * §5.1), so `display: block` beside a clamp does not switch it off. The legacy
 * property only acts in a `-webkit-box` whose overflow is hidden, and an
 * explicit `Display: BLOCK` / `Overflow: VISIBLE` on the wire (the extractor
 * writes both on pages it measures in a browser) used to overwrite that box:
 * css-overflow/line-clamp/block-ellipsis-007 showed its second line and no "…".
 * Any other display (flex, grid, inline…) is no block container and stays.
 */
export function keepClampBox(styles: Record<string, unknown>): void {
  if (typeof styles.WebkitLineClamp !== 'number') return;             // no fixed-count clamp here
  if (styles.display === 'block' || styles.display === 'flow-root') styles.display = '-webkit-box';
  if (styles.display !== '-webkit-box') return;                       // the clamp does not apply
  for (const axis of ['overflow', 'overflowX', 'overflowY']) {        // `visible` would paint the cut lines
    if (styles[axis] === 'visible') styles[axis] = 'hidden';
  }
}
