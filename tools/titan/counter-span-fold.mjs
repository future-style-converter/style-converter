// tools/titan/counter-span-fold.mjs — wave 56, lane L4 U2.
//
// A line of counters is usually written as empty inline spans, each showing
// its number through `::before { content: counter(c) }`. The two bakes that run
// before this one (counter-bake.mjs, generated-content-bake.mjs) already turn
// every number into literal text, but it sits on the pseudo-element of an empty
// span. The extractor's own inline fold reads markup, sees spans without text
// and keeps them as separate components, and both native runtimes stack
// separate components: css-lists/counter-001 printed one number per line where
// the browser prints "01 02 03 …" on one.
//
// Once the numbers are literal, `<span>::before "01"</span> <span>…` and the
// plain text `01 02 …` are the same inline content (css-content-3 §2.1: the
// pseudo-element's text is ordinary inline text of its element). So this pass
// writes that text on the parent and drops the spans. It is deliberately
// narrow: a span that carries any style, attribute or child of its own is left
// alone, and one such span leaves the whole parent alone.
//
// The same page usually repeats the line as plain `<span>I</span> <span>II…`.
// Those spans survive the extractor's own fold only because their TAG appears
// in a rule (`#test span { … }`) that never matches them; without any style
// they are plain text too, and css-lists/counter-003 and -004 stack them the
// same way, so they fold here as well. Over the wave56-open run the two shapes
// occur in css-lists/counter-001 … -004 and in no other document.

/** The declarations that only move counters. Their effect is already in the
 *  baked numbers, so a span with nothing else has no style to lose. */
const COUNTER_ONLY = new Set(['counter-increment', 'counter-reset', 'counter-set']);

/** Keys a foldable span may carry besides its pseudo-element: identity, the
 *  tag, and the whitespace marker that is read below. */
const SPAN_KEYS = new Set(['id', '_tag', '_role', '_pseudo', '_text', 'properties']);

/** Text with its own edge or double spaces would need whitespace collapsing
 *  against the neighbours, so only text without any is folded. */
const tidy = (text) => (/^\S+(?: \S+)*$/.test(text) ? text : null);

/** The text a style-less span paints, or null when it is anything else. */
function plainSpanText(node) {
  if (node?._tag !== 'span') return null;
  if (!Object.keys(node).every((k) => SPAN_KEYS.has(k))) return null;
  if (node._role !== undefined && node._role !== 'ws-after') return null;
  if (!Object.keys(node.properties ?? {}).every((p) => COUNTER_ONLY.has(p))) return null;
  const pseudos = Object.keys(node._pseudo ?? {});
  // Ordinary text and nothing generated around it.
  if (typeof node._text === 'string' && node._text !== '') return pseudos.length === 0 ? tidy(node._text) : null;
  // Otherwise exactly one pseudo-element, `::before`, that declares only `content`.
  if (pseudos.length !== 1 || pseudos[0] !== 'before') return null;
  const before = node._pseudo.before;
  if (!Object.keys(before.properties ?? {}).every((p) => p === 'content')) return null;
  // Absent `_text` means the bake refused this value: nothing literal to fold.
  if (typeof before._text !== 'string') return null;
  return tidy(before._text);
}

/** Can this element's children be replaced by one text? It must have no
 *  content of its own beside them, and be an ordinary block container —
 *  under flex or grid every span is an item with its own place. */
function isPlainHost(node) {
  return !node._text && !node._runs && !node._pseudo?.before && !node._pseudo?.after
    && node.properties?.display === undefined;
}

/** True when the node declares a `white-space` under which the source line
 *  breaks between the spans would show. The value inherits, so the walk
 *  carries the answer down. */
function keepsSourceSpaces(node, inherited) {
  const own = node.properties?.['white-space'] ?? node.properties?.['white-space-collapse'];
  return own === undefined ? inherited : !/^(?:normal|nowrap|collapse)$/.test(String(own).trim());
}

/**
 * Fold every row of style-less spans of a component tree, in place.
 *
 * @param components the extractor's component map (`{ key: node }`).
 * @returns the number of parents folded (0 leaves the tree untouched).
 */
export function foldCounterSpans(components) {
  let folded = 0;
  const visit = (node, spacesKept) => {
    if (!node || typeof node !== 'object') return;
    const here = keepsSourceSpaces(node, spacesKept);
    const children = Object.values(node.children ?? {});
    // Two or more: a single span has no neighbour to share a line with, and
    // its text already paints in the right place.
    if (children.length > 1 && !here && isPlainHost(node)) {
      const texts = children.map(plainSpanText);
      if (texts.every((t) => t !== null)) {
        // `ws-after` is the source whitespace that followed the span; it is a
        // space between two spans and collapses away at the end of the line.
        node._text = texts
          .map((t, i) => t + (children[i]._role === 'ws-after' && i < children.length - 1 ? ' ' : ''))
          .join('');
        delete node.children;
        folded++;
        return;
      }
    }
    for (const child of children) visit(child, here);
  };
  for (const root of Object.values(components ?? {})) visit(root, false);
  return folded;
}
