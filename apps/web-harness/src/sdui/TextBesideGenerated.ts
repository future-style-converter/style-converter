// TextBesideGenerated.ts — wave 57, lane L9 (U9).
//
// An element's own text and its `::before` / `::after` share a line
// (css-pseudo-4 §4.1: the generated box is the element's first or last inline
// child). The capture skin wraps a childless element's text in a
// `display: block` span, which starts a new line after the generated text:
// css-counter-styles/counter-style-at-rule/disclosure-styles painted
// "▸" and "closed ltr" one above the other. For such an element the text must
// be a bare text node, as in the page's own markup.
import type { IRComponent } from '@style-converter/web/core/ir/IRModels';

/** A generated box that takes a place on the line: it has baked text and is
 *  neither positioned out of the flow nor floated beside it. */
function standsOnTheLine(bag: unknown): boolean {
  if (!bag || typeof bag !== 'object') return false;
  const { _text, properties } = bag as { _text?: unknown; properties?: Record<string, unknown> };
  if (typeof _text !== 'string' || _text.length === 0) return false;
  // Pseudo properties are raw CSS declarations on the wire.
  const value = (key: string) => String(properties?.[key] ?? '').trim().toLowerCase();
  return !/^(?:absolute|fixed)$/.test(value('position')) && !/^(?:left|right|inline-start|inline-end)$/.test(value('float'));
}

/** True when the element's own text has generated text beside it. */
export function textBesideGenerated(component: IRComponent): boolean {
  const pseudos = component.pseudos as { before?: unknown; after?: unknown } | null | undefined;
  return standsOnTheLine(pseudos?.before) || standsOnTheLine(pseudos?.after);
}
