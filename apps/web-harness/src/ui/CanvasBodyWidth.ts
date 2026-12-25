// CanvasBodyWidth.ts — wave-56 lane L6 (U1): a declared `width` on the BODY
// sizes the box the document's top-level blocks are laid out in.
//
// WHY: the extractor emits html+body as ONE synthetic `body-root` component
// whose element children are SIBLING roots (spec 03 flat placement), so a
// `html, body { width: 300px }` sized only that empty box and every real
// top-level block still filled the 358-px viewport. MEASURED on wave56-open:
// css-break/block-max-height-001's `columns: 3` container is 358 px wide here
// against 300 px in the reference (three 84-px columns instead of 103), which
// is the only difference in all eight block-{max,min}-height web cells
// (0.67-0.70). The margin half of the same gap is ComposedCaptureGallery's
// resolveCanvasMargin (wave 52); both are spent on the same wrapper.

import type { IRComponent, IRDocument } from '@style-converter/web/core/ir/IRModels';

/** One property leaf as this file reads it. */
type Leaf = { type: string; data?: unknown };

/** A component's LAST declared leaf of one type (the cascade's winner). */
function leaf(c: IRComponent, type: string): unknown {
  return [...(c.properties as Leaf[])].reverse().find((p) => p.type === type)?.data;
}

/**
 * The absolute px of one length leaf — `{px:N}`, `{type:'length',px:N}` or
 * the wrapped `{original:{px:N}}` — or null for everything the canvas cannot
 * resolve on its own (`auto`, `%`, `em`, calc-size, min-content …).
 */
function px(d: unknown): number | null {
  const o = d as { px?: unknown; original?: { px?: unknown } } | null | undefined;
  if (typeof o?.px === 'number') return o.px;
  return typeof o?.original?.px === 'number' ? o.original.px : null;
}

/** Every `display` value whose box is a table or a table part — CSS 2.1 §17.5.2 sizes those itself. */
const isTableBox = (d: unknown): boolean => typeof d === 'string' && /TABLE/i.test(d);

/**
 * The CONTENT width, in px, that the body's declared `width` gives its
 * children, or null when the wrapper must stay `auto`:
 *   - no body-root, or no concrete px `Width` on it (`max-width` is NOT read:
 *     it never makes a box narrower than its container by itself, and
 *     css-ui/box-sizing-007..009 pass without it);
 *   - the body-root has slotted children: they already live inside its own
 *     sized box (extract-fixture.mjs shouldSlotBodyChildren), so a second
 *     sized box around it would be wrong;
 *   - the body is a table box (CanvasTableBody.ts owns that wrapper).
 *
 * The author's body PADDING is spent outside the wrapper (on the ICB div), so
 * under the reference's `:where(body) { box-sizing: border-box }` it is taken
 * out of the declared width; an author `box-sizing: content-box` beats that
 * zero-specificity rule and keeps the full value.
 */
export function resolveCanvasBodyWidth(doc: IRDocument): number | null {
  // Same lookup rule as every canvas resolver — a document has one body.
  const body = doc.components.find((c) => c.meta?.role === 'body-root');
  if (!body) return null;
  const width = px(leaf(body, 'Width'));
  if (width === null) return null;                                   // nothing concrete declared
  if (isTableBox(leaf(body, 'Display'))) return null;                // table sizing is not block sizing
  if (doc.components.some((c) => c.slot?.parent === body.id)) return null; // children already inside it
  const sizing = leaf(body, 'BoxSizing');                            // enum leaf, e.g. "CONTENT_BOX"
  if (typeof sizing === 'string' && /content/i.test(sizing)) return width;
  const pad = (type: string) => Math.max(0, px(leaf(body, type)) ?? 0); // §8.4: never negative
  return Math.max(0, width - pad('PaddingLeft') - pad('PaddingRight'));
}
