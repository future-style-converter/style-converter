// tools/titan/contents-texts.mjs — wave 57 lane L2 unit U4: the text of a
// `display: contents` element belongs to the line of the box around it.
//
// THE DEFECT, seen in css-display/display-contents-inline-001 and -002: an
// element without a box (css-display-3 §2.5) stayed a component of its own, and
// every runtime starts a new line for a component. "P", "AS" and "S" stood on
// three lines where the browser writes PASS. A `::before` or `::after` of such
// an element had the same problem.
//
// THE RULE. The element is replaced by its pieces — before text, own text and
// inline children, after text — in the `_runs` of its box. The box properties
// it carries paint nothing without a box and go; the text properties it
// carries go with the pieces. Everything this module does not fully
// understand is a refusal, and a refusal leaves the fixture as it was.
//
// It runs after the live-page passes, which find components by their path.

import { INLINE_TAGS, NO_LINE_TAGS, displayOf, entriesOf, fillHost, isContents, isOnlySpace, piecesOf, tidy } from './inline-pieces.mjs';

/** Does this component lay its children out as lines? */
function isLineBox(c) {
  const display = displayOf(c) ?? 'block';
  return ['block', 'inline', 'inline-block', 'flow-root', 'list-item'].includes(display)
    && !NO_LINE_TAGS.has(c._tag) && !c.properties?.['white-space'] && c._role !== 'body-root';
}

/** Join the texts of box-less elements into their boxes, in place. Returns the
 *  number of boxes changed, for the extraction log. */
export function joinContentsTexts(fixture) {
  let joined = 0;
  const visit = (id, c) => {
    for (const [k, child] of Object.entries(c.children ?? {})) visit(k, child);
    if (!isLineBox(c)) return;
    const entries = entriesOf(c);
    if (!entries) return;
    const parts = entries.map((e) => (typeof e === 'string' ? [{ text: e, bag: {} }] : piecesOf(e[0], e[1])));
    if (parts.includes(null)) return;                             // not one line of text
    // Only for a text that has no box of its own: an empty wrapper, or one
    // around ordinary elements, is drawn right already.
    // One that holds only white space matters between two neighbours: it is
    // their word space, and the empty component does not draw it.
    const between = (n) => n > 0 && n < parts.length - 1;
    if (!parts.some((ps, n) => isContents(entries[n][1] ?? {})
      && (ps.some((p) => p.text?.trim()) || (between(n) && isOnlySpace(entries[n][1]))))) return;
    const pieces = tidy(parts.flat());
    // A lone text in a block already stands on its own line; in an inline
    // element it still has to join the line outside.
    if (pieces.length < 2 && parts.length < 2 && !INLINE_TAGS.has(c._tag)) return;
    fillHost(id, c, pieces);
    joined += 1;
  };
  for (const [id, c] of Object.entries(fixture.components ?? {})) visit(id, c);
  return joined;
}
