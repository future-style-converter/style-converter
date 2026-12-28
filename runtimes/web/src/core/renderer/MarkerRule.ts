/**
 * MarkerRule — the colour and font of a list marker as a real CSS rule
 * (wave 60).
 *
 * The browser paints the marker of a list item itself, and no inline style
 * reaches it: `li::marker { color: blue }` needs a stylesheet rule
 * (css-pseudo-4 §4.2). The page reader hands the declarations over as CSS text
 * in `pseudos.marker`; until now only `content: none` was read there
 * (renderer/MarkerPseudo.ts) and numbers in the brand colour came out black.
 */

import type { IRComponent } from '../ir/IRModels';
import { logUnhandled } from '../../engine/PropertyTracker';

/** css-pseudo-4 §4.2: of what a page writes for a marker these change its look. */
const PROPERTIES = ['color', 'font-family', 'font-size', 'font-style', 'font-weight'] as const;

/** The value is pasted into rule TEXT: what could end the declaration or open an address is refused. */
const SAFE = /^(?!.*\burl\()[#\w\s(),.%/+"'-]+$/i;

/** The rule for `component`, targeted at its class, or null when nothing styles its marker. */
export function buildMarkerRule(component: IRComponent, className: string): string | null {
  const bag = component.pseudos?.marker?.properties;
  if (!bag || Array.isArray(bag)) return null;
  const decls: string[] = [];
  for (const property of PROPERTIES) {
    const value = (bag as Record<string, unknown>)[property];
    if (value === undefined || value === 'inherit') continue;          // the marker inherits anyway
    if (typeof value !== 'string' || !SAFE.test(value)) {
      logUnhandled('MarkerPseudo', `${property}=${String(value)}`);
      continue;
    }
    decls.push(`${property}: ${value.trim()}`);
  }
  return decls.length ? `.${className}::marker { ${decls.join('; ')} }` : null;
}
