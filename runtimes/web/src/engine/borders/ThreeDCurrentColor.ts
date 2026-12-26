// ThreeDCurrentColor.ts — wave-56 L7-U5: an authored `border-color:
// currentColor` on a 3D border style.
//
// css-color-3 §4.4: currentColor is the element's own `color`. Chromium still
// paints inset / outset / ridge / groove GREY when the border colour derives
// from currentColor (its legacy default for `border: 2px inset`), so a
// declared currentColor on those styles rendered grey instead of the text
// colour (css-color/border-color-currentcolor). Measured in headless
// Chromium: color-mix(), rgb(from currentColor …), light-dark() and a var()
// fallback all stay grey — only a concrete colour escapes, so the element's
// own declared `Color` is substituted. A colour that is only inherited, or not
// a static one, is read from the page once it stands (threeDColorRef, wave 58).
//
// Only sides the wire DECLARES reach here: a side with no BorderXColor emits
// no colour key at all, so the browser's grey default is untouched.

import type { CSSProperties } from 'react';
import { extractColor } from '../core/types/ColorValue';
import { colorToCss } from '../color/DynamicColorCss';

// The four styles Chromium shades into light/dark halves (css-backgrounds-3 §3.2).
const THREE_D = new Set(['inset', 'outset', 'ridge', 'groove']);

// The eight border sides the dispatch can emit, physical then logical.
const SIDES = [
  'Top', 'Right', 'Bottom', 'Left',
  'BlockStart', 'BlockEnd', 'InlineStart', 'InlineEnd',
];

/** The 3D-styled sides that still carry the keyword. */
function keywordSides(styles: Record<string, unknown>): string[] {
  return SIDES.filter((side) => {
    const style = styles[`border${side}Style`];
    const color = styles[`border${side}Color`];
    // Flat styles already honour the keyword; other colours are left as is.
    return typeof style === 'string' && THREE_D.has(style)
      && typeof color === 'string' && color.toLowerCase() === 'currentcolor';
  });
}

/** Rewrite, in place, every such side to the element's own static colour, if it declares one. */
export function paintThreeDCurrentColor(
  out: Partial<CSSProperties>,
  properties: ReadonlyArray<{ type: string; data: unknown }>,
): Partial<CSSProperties> {
  // Indexed access: the keys are built from SIDES.
  const styles = out as Record<string, unknown>;
  const affected = keywordSides(styles);
  if (affected.length === 0) return out;
  // Last declaration wins, as in the cascade.
  const declared = [...properties].reverse().find((p) => p.type === 'Color');
  const own = declared ? extractColor(declared.data) : undefined;
  if (own?.kind !== 'srgb') return out;                              // threeDColorRef's case
  for (const side of affected) styles[`border${side}Color`] = colorToCss(own);
  return out;
}

/**
 * React ref for a box that still has such a side: writes the computed `color`,
 * which is always concrete. Null when there is none. Limit: a colour that
 * changes later without a render (a hover rule on a parent) is not followed.
 */
export function threeDColorRef(styles: Record<string, unknown>): ((box: HTMLElement | null) => void) | null {
  const affected = keywordSides(styles);
  if (affected.length === 0) return null;
  return (box) => {
    if (!box) return;
    const { color } = box.ownerDocument.defaultView!.getComputedStyle(box);
    const target = box.style as unknown as Record<string, string>;
    for (const side of affected) target[`border${side}Color`] = color;
  };
}
