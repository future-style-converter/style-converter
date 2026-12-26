// tools/titan/root-text-flow.mjs — wave 59: the declarations on the page's root that decide how its lines are built.
//
// THE DEFECT, on a page of loose text under `body { white-space: pre-line }`: the texts and blocks of the body are
// siblings of the body-root on the wire, so nothing inherits from it. extract-fixture.mjs copies a closed list of
// inherited properties instead (rootInheritedBakeProps), and the ones below were not on it: every line break was lost,
// `text-transform` and `overflow-wrap` on the body reached no paragraph.
//
// `list-style` stays off the list: the browser's own sheet gives every <ul> a value, which a copy would overrule.
// So does `text-indent`: it indents the FIRST line of the body, and loose text behind a block is not that line
// (CSS 2.1 §16.1), while a copy would indent every text. The SwiftUI runtime also moves all lines of a text by it.

import { collapseSpaces, trimEnd, trimStart } from './white-space-modes.mjs';

/** Inherited (css-text-3 §2.1, §3, §5); no page of the corpus declares one of them on its root. */
export const ROOT_TEXT_FLOW_PROPS = ['white-space', 'text-transform', 'overflow-wrap', 'word-break', 'hyphens'];

// HTML §15.3.3 and §15.5: elements the browser's own sheet gives a value, so that nothing is inherited there.
const PREFORMATTED = new Set(['pre', 'listing', 'xmp', 'plaintext', 'textarea']);
const CONTROLS = new Set(['input', 'button', 'select', 'textarea']);

/** Does the browser's sheet, and not the parent, decide `prop` on this element? */
export function browserSheetDecides(tag, prop) {
  if (prop === 'white-space') return PREFORMATTED.has(tag);
  return prop === 'text-transform' && CONTROLS.has(tag);
}

/**
 * Loose text of the body whose white space is kept (`mode` as in white-space-modes.mjs). A `pre-line` break at the
 * start opens an empty first line, as in the browser; the one at the end goes later (dropFinalBreaks).
 */
export function bodyText(text, mode) {
  return trimEnd(trimStart(collapseSpaces(text, mode), mode), mode);
}
