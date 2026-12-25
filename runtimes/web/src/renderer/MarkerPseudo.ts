/**
 * MarkerPseudo — what a `::marker` bucket on the wire asks the web runtime to
 * do (wave 56, lane L4 U3). Pure, so the decision is testable without a DOM.
 *
 * The browser paints a list item's marker by itself: the item keeps its real
 * `display: list-item` and `list-style-*`. A `::marker` bucket therefore only
 * needs work where a rule REPLACES or REMOVES that marker, and never needs an
 * empty stand-in box: the old code drew one (inline-block, 0.5em end margin)
 * for every bucket, which cost a list item with block content a whole line
 * and pushed inline content 8px to the right
 * (css-lists/counter-reset-reversed-list-item: two extra 20px lines).
 */

import type { CSSProperties } from 'react';
import type { IRPseudoNode } from '../core/ir/IRModels';
import { buildStyles } from '../core/renderer/StyleBuilder';

/** The bucket's `content` declaration, lowercased, from either payload shape
 *  (the extractor's raw declarations map, or a typed property list). */
function markerContent(bucket: IRPseudoNode): string | undefined {
  const styles: Record<string, unknown> = Array.isArray(bucket.properties)
    ? (buildStyles(bucket.properties) as Record<string, unknown>)
    : ((bucket.properties ?? {}) as Record<string, unknown>);
  const content = styles.content;
  return typeof content === 'string' ? content.trim().toLowerCase() : undefined;
}

/** css-lists-3 §2: only a box whose `display` includes `list-item` has a
 *  marker. No emitted `display` leaves the HTML default, which is `list-item`
 *  for `<li>` alone. */
function isListItem(display: unknown, sourceTag: string | null | undefined): boolean {
  return typeof display === 'string' && display.trim() !== ''
    ? display.toLowerCase().split(/\s+/).includes('list-item')
    : sourceTag?.toLowerCase() === 'li';
}

/**
 * The style override that removes the browser's own marker, or null to leave
 * it alone.
 *
 * `::marker { content: none }` generates no marker box (css-pseudo-4 §4.2). An
 * inline style cannot address `::marker`, but `list-style-type: none` together
 * with `list-style-image: none` on the item has the same effect. Both inherit,
 * so the override is limited to real list items: a universal `::marker` rule
 * also leaves a bucket on plain containers (that test's `<p>` and `<div>`),
 * where the declaration would only silence descendants that have a marker.
 */
export function markerSuppression(
  bucket: IRPseudoNode | null | undefined,
  display: unknown,
  sourceTag: string | null | undefined,
): CSSProperties | null {
  if (!bucket || !isListItem(display, sourceTag)) return null;
  return markerContent(bucket) === 'none'
    ? { listStyleType: 'none', listStyleImage: 'none' }
    : null;
}
