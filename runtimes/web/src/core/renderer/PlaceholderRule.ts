/**
 * PlaceholderRule — the `::placeholder` colours of one text field as a real
 * CSS rule (wave 57, lane L2 U5).
 *
 * `meta.attrs.placeholder` is an HTML attribute and goes on the element
 * (WidgetAttrs). Its colours are different: `::placeholder` is a pseudo-element
 * inside the browser's own text field, so no inline style can reach it — only
 * a stylesheet rule can (css-pseudo-4 §4.2). The wire carries them as CSS
 * colour tokens in `placeholderColor` / `placeholderBackground`, and only when
 * they differ from the browser's own (schema/spec/04-metadata-fields.md).
 */

import type { IRComponent } from '../ir/IRModels';
// No-silent-fallthrough logging (CLAUDE.md): a refused token is recorded.
import { logUnhandled } from '../../engine/PropertyTracker';

/** The characters a CSS colour can be written with. The token is pasted into
 *  rule TEXT, so anything that could end the declaration (`;`, `}`) is refused. */
const COLOR_TOKEN = /^[#\w\s(),.%/+-]+$/;

/** Wire key → the CSS property it stands for, in emission order. */
const KEYS = [['placeholderColor', 'color'], ['placeholderBackground', 'background-color']] as const;

/**
 * The rule for `component`, targeted at its class, or null when the wire
 * carries no placeholder colour — every component but a few text fields.
 */
export function buildPlaceholderRule(component: IRComponent, className: string): string | null {
  const attrs = component.meta?.attrs;
  if (!attrs) return null;                                           // the common case
  const decls: string[] = [];
  for (const [key, property] of KEYS) {
    const token = attrs[key];
    if (token === undefined) continue;                               // the browser's own colour stands
    if (typeof token !== 'string' || !COLOR_TOKEN.test(token)) {
      logUnhandled('WidgetAttr', `${key}=${String(token)}`);         // malformed wire, never pasted
      continue;
    }
    decls.push(`${property}: ${token}`);
  }
  // No !important: nothing else on the page addresses this pseudo-element.
  return decls.length ? `.${className}::placeholder { ${decls.join('; ')} }` : null;
}
