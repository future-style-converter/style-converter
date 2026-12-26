// UprightDirection.ts — wave 58 L20: what `text-orientation: upright` does to
// the text direction (css-writing-modes-3 §5.1): "This value causes the used
// value of direction to be ltr, and for the purposes of bidi reordering, causes
// all characters to be treated as strong LTR." Chrome 155 does neither
// (css-writing-modes/direction-upright-001: two upright Hebrew spans of a
// right-to-left box stood in the wrong order).
//
// It acts only in a vertical typographic mode, and all three properties are
// inherited, so the renderer hands each element the values of its parent.

import type { CSSProperties } from 'react';

/** The inherited state, and the direction the DOM parent really has. */
export interface InlineFlow {
  writingMode: string;
  textOrientation: string;
  /** Computed value: what a child inherits by CSS. */
  direction: string;
  /** Used value: what stands in the page, and what a child element gets from it. */
  used: string;
}

const INITIAL: InlineFlow = { writingMode: 'horizontal-tb', textOrientation: 'mixed', direction: 'ltr', used: 'ltr' };

/** The declared keyword, or the parent's: `inherit` and `unset` mean the same on an inherited property. */
function own(value: unknown, parent: string, initial: string): string {
  if (typeof value !== 'string' || value === 'inherit' || value === 'unset') return parent;
  return value === 'initial' ? initial : value;
}

/** This element's flow, and the declarations its upright text needs (none for nearly every element). */
export function uprightDirection(
  style: Record<string, unknown>, parent: InlineFlow = INITIAL,
): { flow: InlineFlow; style: CSSProperties | null } {
  const writingMode = own(style.writingMode, parent.writingMode, INITIAL.writingMode);
  const textOrientation = own(style.textOrientation, parent.textOrientation, INITIAL.textOrientation);
  const direction = own(style.direction, parent.direction, INITIAL.direction);
  const upright = textOrientation === 'upright' && writingMode.startsWith('vertical');
  const used = upright ? 'ltr' : direction;
  const flow = { writingMode, textOrientation, direction, used };
  const out: Record<string, string> = {};
  // Written where the page would have another one: declared here, or passed on by the parent element.
  const standing = typeof style.direction === 'string' ? direction : parent.used;
  if (used !== standing) out.direction = used;
  if (upright) {
    // An override makes every character of the element strong, in `direction`
    // (css-writing-modes-3 §2.2); an author's isolation stays one.
    out.unicodeBidi = /isolate|plaintext/.test(String(style.unicodeBidi ?? '')) ? 'isolate-override' : 'bidi-override';
  }
  return { flow, style: Object.keys(out).length ? out : null };
}
