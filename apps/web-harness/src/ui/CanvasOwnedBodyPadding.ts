// CanvasOwnedBodyPadding.ts — one owner for the body's padding and minimum height (wave 60).
//
// The wire carries the body as an EMPTY component and the page's blocks as its siblings. The canvas puts the body's
// padding around the whole page (resolveCanvasPadding), and the empty component was still drawn as the first block with
// its own padding: `body { padding: 12px }` moved every page 24 px down, `min-height: 100vh` a whole screen.
// The margin has the same rule (withCanvasOwnedBodyMargin). Both phones' pages follow it too (DESIGN-page §6).

import type { IRComponent } from '@style-converter/web/core/ir/IRModels';

const PADDINGS = new Set(['PaddingTop', 'PaddingRight', 'PaddingBottom', 'PaddingLeft']);
const MINIMA = new Set(['MinHeight', 'MinBlockSize']);
const HEIGHTS = new Set(['Height', 'BlockSize']);

/** One side's padding in px, or null when only the box can work it out (`em`, `%`, `calc()`): then it stays there.
 *  A rem is 16 px in a page that says nothing else; what `html { font-size }` says is not on the wire. */
export function bodyPaddingPx(data: unknown): number | null {
  const d = data as { px?: unknown; original?: { px?: unknown; v?: unknown; u?: unknown } } | undefined;
  if (typeof d?.px === 'number') return d.px;
  if (typeof d?.original?.px === 'number') return d.original.px;
  if (d?.original?.u === 'REM' && typeof d.original.v === 'number') return d.original.v * 16;
  return null;
}

/** Is the body a real box round its content, which then pads it? */
export function bodyPadsItsContent(doc: { components: IRComponent[] }, body: IRComponent): boolean {
  return Boolean(body.text) || doc.components.some((c) => c.slot?.parent === body.id);
}

/** Take what the canvas has used off an empty body box. The same array when there is no such box. */
export function withCanvasOwnedBodyPadding<N extends { component: IRComponent; children?: unknown[] }>(roots: N[]): N[] {
  const at = roots.findIndex((n) => n.component.meta?.role === 'body-root');
  if (at < 0) return roots;
  const { component, children } = roots[at];
  // A body with content of its own holds that content by its own padding.
  if (children?.length || component.text || component.pseudos) return roots;
  if (component.properties.some((p) => HEIGHTS.has(p.type))) return roots;
  const properties = component.properties.filter((p) => !(MINIMA.has(p.type)
    || (PADDINGS.has(p.type) && bodyPaddingPx((p as { data?: unknown }).data) !== null)));
  if (properties.length === component.properties.length) return roots;
  return roots.map((n, i) => (i === at ? { ...n, component: { ...component, properties } } : n));
}
