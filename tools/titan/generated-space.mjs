// tools/titan/generated-space.mjs — wave 57 probe repair: the space between
// generated text and the element's own text.
//
// THE DEFECT, seen in css-pseudo/before-preceding-whitespace-dynamic:
// `<div> <span>words</span></div>` with `::before { content: "two" }` was drawn
// "twowords" on all three platforms. The extractor trims an element's text as
// if it were the whole line, but the ::before box stands on that line first
// (css-pseudo-4 §4.1), so the space is in the MIDDLE of the line and only
// collapses to one (css-text-3 §4.1.1).
//
// THE RULE: the text gets its one space back on the side where plain generated
// text stands. Not when that text already has a space there (two would
// collapse into one, and the native runtimes do not collapse), and not for a
// ::before or ::after with any declaration besides `content`: a native runtime
// may leave such a box out, and the space would then open the line.
//
// ONE MORE (wave 58), beside a text of one word: an `inline-block` with a px
// size and a colour. That is a member of the line as well, and the natives draw
// exactly this shape on it (PseudoInlineBox), scope-pseudo-element's "B Foo".
//
// NOT in a flex or grid container: there the generated box and the text are two
// items (css-flexbox-1 §4, css-grid-2 §6), so the text opens a line of its own.

import { textEdges } from './text-edges.mjs';

/** Text of a generated box that is nothing but text, else ''. */
const plainText = (pseudo) => (Object.keys(pseudo?.properties ?? {}).every((k) => k === 'content') ? pseudo?._text ?? '' : '');

/** The declarations of a sized box in the line; the natives' PseudoInlineBox reads the same. */
const BOX_VALUES = { content: /[^"'\s]/, display: /^inline-block$/i, width: /^[\d.]+px$/i, height: /^[\d.]+px$/i,
  'background-color': /./, background: /^[\w#]+$/ };
function isSizedBox(pseudo) {
  const own = pseudo?.properties ?? {};
  return ['display', 'width', 'height'].every((k) => k in own)
    && Object.entries(own).every(([k, v]) => BOX_VALUES[k]?.test(String(v).trim()));
}

/** What the text touches there: glyphs, or a box ('|', which is never white space). */
const neighbour = (pseudo, text) => (isSizedBox(pseudo) && /^\S+$/.test(text) ? '|' : plainText(pseudo));

/** A `display` whose generated boxes and text are separate items: `flex`,
 *  `inline-grid`, `block flex`, … Not `-webkit-box`: with a line clamp Chromium
 *  lays that one out as plain lines. */
const SEPARATE_ITEMS = /\b(?:flex|grid)\b/i;

/** Restore the spaces of every component below `components`, in place.
 *  Returns the number of texts changed, for the extraction log. */
export function keepGeneratedSpaces(components) {
  let changed = 0;
  for (const c of Object.values(components ?? {})) {
    changed += keepGeneratedSpaces(c.children);
    const edges = textEdges(c);
    // With children the text is not next to both generated boxes; `_runs` own that order.
    if (!edges || !c._text || !c._pseudo || Object.keys(c.children ?? {}).length) continue;
    // Two items, two lines: the space would open the text's line.
    if (SEPARATE_ITEMS.test(c.properties?.display ?? '')) continue;
    const before = neighbour(c._pseudo.before, c._text);
    const after = neighbour(c._pseudo.after, c._text);
    // A text that kept its white space (the pre family) already has its own.
    const lead = edges.before && /[^ \t\n\r\f]$/.test(before) && /^[^ \t\n\r\f]/.test(c._text) ? ' ' : '';
    const tail = edges.after && /^[^ \t\n\r\f]/.test(after) && /[^ \t\n\r\f]$/.test(c._text) ? ' ' : '';
    if (!lead && !tail) continue;
    c._text = lead + c._text + tail;
    changed += 1;
  }
  return changed;
}
