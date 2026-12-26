/**
 * ReversedListStart.ts — wave 58, lane L15 (U4). The first number of a list that
 * counts down to a numbered item.
 *
 * css-lists-3 §4.4.2: a reversed counter starts at the value that makes the
 * numbers flow INTO the first item that sets one. `<ol reversed><li>a<li>b
 * <li value=30>c` reads 32, 31, 30. The browser still starts at the item count
 * (6, 5, 30 in css-lists/counter-list-item, beside generated text that says 32
 * and 31), so the runtime writes the `start` it would need. Same rule as the
 * natives' ListOrdinal.
 */
import type { ComposedNode } from './Composer';

/** HTML §2.3.4.1: leading digits count, trailing text does not. */
const integer = (raw: unknown): number | null => {
  const m = /^[ \t\n\f\r]*([+-]?\d+)/.exec(String(raw ?? ''));
  return m ? Number(m[1]) : null;
};

/** `{ start }` for such a list, else `{}` (no prop appears on any other element). */
export function reversedListStart(elementName: string, node: ComposedNode): { start?: number } {
  const attrs = node.component.meta?.attrs;
  // An author's own `start` is the answer already.
  if (elementName !== 'ol' || attrs?.reversed !== true || integer(attrs.start) !== null) return {};
  let before = 0;
  for (const { component } of node.children) {
    if (component.meta?.sourceTag?.toLowerCase() !== 'li') continue;
    const value = integer(component.meta.attrs?.value);
    // Each item before the numbered one is one higher.
    if (value !== null) return before > 0 ? { start: value + before } : {};
    before += 1;
  }
  // No numbered item: the browser's item count is right.
  return {};
}
