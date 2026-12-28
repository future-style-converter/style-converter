// OpenDetails.ts — wave 60: a <details> whose content is on the wire is open.
//
// The browser hides everything but the summary of a <details> without `open` (HTML 4.11.1). The page reader does the
// same: of a closed one only the summary reaches the wire (tools/titan/closed-details.mjs). So a box or text beside the
// summary can only come from an open one, and no attribute is needed to say it (`meta.attrs` is a closed list).
import type { ComposedNode } from './Composer';

/** `{ open: true }` for such an element; nothing for every other one. */
export function openDetails(elementName: string, node: ComposedNode): { open?: true } {
  if (elementName !== 'details') return {};
  const shown = Boolean(node.component.text?.trim())
    || node.children.some((child) => child.component.meta?.sourceTag !== 'summary');
  return shown ? { open: true } : {};
}
