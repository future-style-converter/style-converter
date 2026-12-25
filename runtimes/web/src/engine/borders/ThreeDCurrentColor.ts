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
// own declared `Color` is substituted.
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

/**
 * Rewrite, in place, every 3D-styled side whose colour is the bare keyword to
 * the element's declared colour. An element that only INHERITS its colour
 * cannot be resolved here; it keeps the keyword and is reported.
 */
export function paintThreeDCurrentColor(
  out: Partial<CSSProperties>,
  properties: ReadonlyArray<{ type: string; data: unknown }>,
): Partial<CSSProperties> {
  // Indexed access: the keys are built from SIDES.
  const styles = out as Record<string, unknown>;
  // The sides that need a concrete colour.
  const affected = SIDES.filter((side) => {
    const style = styles[`border${side}Style`];
    const color = styles[`border${side}Color`];
    // Flat styles already honour the keyword; other colours are left as is.
    return typeof style === 'string' && THREE_D.has(style)
      && typeof color === 'string' && color.toLowerCase() === 'currentcolor';
  });
  if (affected.length === 0) return out;
  // Last declaration wins, as in the cascade.
  const declared = [...properties].reverse().find((p) => p.type === 'Color');
  const own = declared ? extractColor(declared.data) : undefined;
  if (own?.kind !== 'srgb') {
    console.warn('[borders] currentColor on a 3D border without an own static color: Chromium paints it grey');
    return out;
  }
  for (const side of affected) styles[`border${side}Color`] = colorToCss(own);
  return out;
}
