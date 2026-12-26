// ReversedListStart.ts — the first number of an `<ol reversed>` without `start`.
//
// Chrome starts such a list at its number of items. css-lists-3 §4.4.2
// ("Instantiating Counters") walks the items instead, and the first one that
// SETS the counter (`<li value>`) decides: two plain items before `value=30`
// start at 32, so that the run flows into the 30
// (css-lists/counter-list-item, third reversed list: 6. 5. for 32. 31.).
// Without any `value` both rules give the item count and nothing is written.
// Twins: ListOrdinal.kt / ListOrdinal.swift `ordinals()`.

import type { ComposedNode } from './Composer';

/** HTML §2.3.4.1 "rules for parsing integers": trailing text is ignored. */
function htmlInteger(raw: unknown): number | undefined {
  const m = typeof raw === 'string' ? /^[ \t\n\f\r]*([+-]?\d+)/.exec(raw) : null;
  return m ? parseInt(m[1], 10) : undefined;
}

/** True for a list item that takes a number: css-lists-3 §4.5, no box, no counter. */
function counts(node: ComposedNode): boolean {
  if (node.component.meta?.sourceTag?.toLowerCase() !== 'li') return false;
  // Last declaration wins, as in the cascade the wire has already sorted.
  const display = node.component.properties.filter((p) => p.type === 'Display').pop()?.data;
  return typeof display !== 'string' || display.toUpperCase() !== 'NONE';
}

/** `{ start }` for the element, or `{}` when the browser's own number is right. */
export function reversedListStart(elementName: string, node: ComposedNode): { start?: number } {
  const attrs = node.component.meta?.attrs;
  // An author `start` wins (HTML §4.4.5), also over a later `<li value>`.
  if (elementName !== 'ol' || attrs?.reversed !== true || htmlInteger(attrs.start) !== undefined) return {};
  const items = node.children.filter(counts);
  const setter = items.findIndex((item) => htmlInteger(item.component.meta?.attrs?.value) !== undefined);
  if (setter < 0) return {};
  // One step per item before the setter; the last number printed there is its value.
  return { start: htmlInteger(items[setter].component.meta?.attrs?.value)! + setter };
}
