// cell-span-attrs.mjs — wave-56 lane L14 (U1): the TABLE-CELL SPAN lane of the
// `_attrs` → `meta.attrs` wire (css-tables, HTML §4.9.11).
//
// WHY: `colspan` / `rowspan` are HTML attributes with no CSS longhand, so
// nothing on the wire said a cell covers more than one column. The web runtime
// draws a real <td> and the browser would lay the span out itself — it was
// simply never told. MEASURED on wave56-open: css-tables/
// border-conflict-resolution web 0.9404 ("hello" sits over one column instead
// of four) and css-tables/colspan-004 web (100 px of red uncovered).
//
// A FOURTH tag set, disjoint from the widget (WIDGET_ATTR_TAGS), list
// (LIST_ATTR_TAGS) and replaced-source (REPLACED_SRC_TAGS) lanes of
// extract-fixture.mjs, for the reason those are kept apart from each other:
// the harness keys more than an allow-list off the widget set.

/** The two elements that take a span (HTML §4.9.11: td and th). */
export const CELL_SPAN_TAGS = new Set(['td', 'th']);

/** The forwarded keys, in wire order. */
export const CELL_SPAN_KEYS = ['colspan', 'rowspan'];

/**
 * The `{ colspan?, rowspan? }` payload of one element, or null when it is not
 * a table cell or declares no span — so every other fixture keeps its bytes.
 *
 * Values are the VERBATIM source strings, like `start` on <ol>: HTML's own
 * parsing rules (clamp to 1..1000, `rowspan="0"` = to the end of the group)
 * belong to the consumer that builds the real cell.
 */
export function cellSpanAttrsFor(tag, attrs) {
  if (!tag || !CELL_SPAN_TAGS.has(tag) || !attrs) return null;
  const out = {};
  // Present-only: an absent source attribute is an absent wire key.
  for (const key of CELL_SPAN_KEYS) if (key in attrs) out[key] = String(attrs[key]);
  return Object.keys(out).length > 0 ? out : null;
}
