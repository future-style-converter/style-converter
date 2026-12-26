// InertAppearance.ts — `appearance: auto` on an element that is no control.
//
// css-ui-4 §7.2: `auto` gives an element its native look if it has one, and
// "otherwise behaves as `none`". Chrome 155 honours that for the box, but an
// `<li>` with the declaration loses its marker (css-ui/
// appearance-auto-details-list-item: no bullet; the original page draws none
// in that browser either). Leaving the word out is the same style by the spec
// and keeps the marker.

import { WIDGET_TAGS } from '../../renderer/WidgetAttrs';

/** Style override for the element: `{ appearance: undefined }`, or null to leave it alone. */
export function inertAppearance(elementName: string, appearance: unknown): { appearance: undefined } | null {
  return appearance === 'auto' && !WIDGET_TAGS.has(elementName) ? { appearance: undefined } : null;
}
