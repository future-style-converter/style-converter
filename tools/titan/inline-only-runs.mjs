// tools/titan/inline-only-runs.mjs — wave 58, lane L12: a parent whose whole
// content is inline elements says that they share its line.
//
// THE DEFECT, seen in css-text-decor/text-decoration-color: a <span> that holds
// only a <sub> and a <sup> was drawn on two lines by both native runtimes. They
// read "these children are one line of text" from `_runs`, and `_runs` was only
// written when the parent has text of its OWN between its children.
//
// THE RULE: children that are inline text (CSS2 §9.4.2) flow in one line, with
// one space where white space stood between them (css-text-3 §4.1.1; the
// extractor notes it as the role `ws-after`). Not when a child is made something
// else by `display`, `float` or `position`, not in a flex or grid parent
// (css-flexbox-1 §4: every child is an item), and not in preformatted text,
// whose white space is more than one space.
//
// It runs after the passes that take a component's text away (they drop its
// `_runs`) and after the counter fold, which refuses a parent with `_runs`.

/** Phrasing elements that are inline boxes of text in the browser's own sheet. */
const INLINE_TEXT_TAGS = new Set(['a', 'abbr', 'b', 'bdi', 'cite', 'code', 'data', 'del', 'dfn', 'em', 'i', 'ins',
  'kbd', 'mark', 's', 'samp', 'small', 'span', 'strong', 'sub', 'sup', 'time', 'u', 'var']);

/** Parents whose children are laid out some other way. */
const OTHER_LAYOUT = /\b(?:flex|grid|ruby|table)/;

/** White space that is kept: `pre`, `pre-wrap`, `break-spaces`, `pre-line`. */
const KEEPS_SPACES = /^(?:pre|break-spaces)/;

/** One text box in the line: nothing below it, nothing that takes it out. */
function inLine({ _tag, _text, _runs, _pseudo, _role, children, properties: p = {} }) {
  if (!INLINE_TEXT_TAGS.has(_tag) || !_text || _runs || _pseudo || Object.keys(children ?? {}).length) return false;
  if (_role && _role !== 'ws-after') return false;
  return (p.display ?? 'inline').trim() === 'inline' && (p.float ?? 'none').trim() === 'none'
    && /^(?:static|relative)$/.test((p.position ?? 'static').trim());
}

/** Write `_runs` on every such parent below `components`, in place; returns how
 *  many, for the extraction log. `spaces` is the inherited `white-space`. */
export function markInlineOnlyParents(components, spaces = 'normal') {
  let marked = 0;
  for (const c of Object.values(components ?? {})) {
    const own = c.properties?.['white-space'] ?? c.properties?.['white-space-collapse'] ?? spaces;
    marked += markInlineOnlyParents(c.children, own);
    const kids = Object.entries(c.children ?? {});
    if (kids.length < 2 || c._text || c._runs || c._pseudo || KEEPS_SPACES.test(own.trim())) continue;
    if (OTHER_LAYOUT.test(c.properties?.display ?? '') || !kids.every(([, kid]) => inLine(kid))) continue;
    c._runs = kids.flatMap(([child, kid], i) => (
      kid._role && i < kids.length - 1 ? [{ child }, { text: ' ' }] : [{ child }]));
    marked += 1;
  }
  return marked;
}
