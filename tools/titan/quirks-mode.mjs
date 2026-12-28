// tools/titan/quirks-mode.mjs — a page without a doctype is laid out by the rules of the nineties (wave 60).
//
// WHY. Pages built from tables carry no doctype, and Chrome draws them in quirks mode (HTML §13.2.6.4.1). Two of its rules
// decide how such a page looks. A table takes no font from the text around it (§15.3.8), so `body { font: 11px Verdana }`
// reaches its cells only through a rule for `td`. And the browser's own margin of a heading or a paragraph is not drawn at
// the top of a cell or of the page, nor that of a paragraph at the end of a cell (§15.3.10). The runtimes know one way of layout; the
// difference is written out as declarations of the browser's own sheet, which any author rule beats.

/** What may stand before the doctype, one piece at a time: a single pattern for all of it takes very long on many `--><!--`. */
const BEFORE = /\s+|<!--(?:-?>|[\s\S]*?--!?>)|<\?[^>]*>/y;

/** The doctype of a page: `said` between its name and the `>`, `end` the place behind it; null when there is none. */
export function doctypeOf(html) {
  let at = 0;
  for (BEFORE.lastIndex = 0; BEFORE.test(html); at = BEFORE.lastIndex);
  const found = /^<!doctype([^>]*)>/i.exec(html.slice(at));
  return found && { said: found[1], end: at + found[0].length };
}

/** HTML §13.2.6.4.1, without the public identifiers of the drafts before HTML 4, which no page in use has. */
export function isQuirks(html) {
  const doctype = doctypeOf(String(html ?? ''));
  if (!doctype) return true;
  const { said } = doctype;
  if (!/^\s*html\b/i.test(said)) return true;
  if (/-\/\/w3c\/\/dtd html (?:3|4\.0 (?:frameset|transitional))|-\/\/ietf\/\/dtd html/i.test(said)) return true;
  // HTML 4.01 Transitional counts as old only without the address of its DTD.
  return /-\/\/w3c\/\/dtd html 4\.01 (?:frameset|transitional)/i.test(said) && !/http:/i.test(said);
}

/** §15.3.8: `table` starts anew with every one of these. */
const TABLE = { 'font-weight': 'normal', 'font-style': 'normal', 'font-variant': 'normal', 'font-size': 'medium',
  'line-height': 'normal', 'white-space': 'normal', 'text-align': 'start' };

/** Elements with a margin of the browser's own above; a <form> has only the one below, and only here. */
const SPACED = new Set(['address', 'blockquote', 'center', 'dir', 'dl', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6',
  'listing', 'menu', 'ol', 'p', 'plaintext', 'pre', 'ul', 'xmp']);
/** The end of a cell swallows the margin of these alone (asked of Chrome: a list or a heading keeps its own). */
const CLOSING = new Set(['p', 'pre', 'listing', 'plaintext', 'xmp']);
const CELL = /^(?:td|th)$/;

/** What quirks mode says about one element, as declarations of the browser's sheet.
 *  @param pos `leads` / `ends`: no text stands before / behind the element in its parent (the walker's fact) */
export function quirkHints(tag, ancestors, pos) {
  if (tag === 'table') return { ...TABLE };
  if (tag === 'form') return { 'margin-bottom': '1em' };
  // A picture that is alone on its line has no room for letters below it (the line height quirk).
  if (tag === 'img') return pos?.leads && pos.ends ? { 'vertical-align': 'top' } : null;
  if (!SPACED.has(tag) || !pos) return null;
  const parent = ancestors?.at(-1)?.tag ?? 'body';
  const out = {};
  if (pos.leads && (parent === 'body' || CELL.test(parent))) out['margin-top'] = '0px';
  if (pos.ends && CELL.test(parent) && CLOSING.has(tag)) out['margin-bottom'] = '0px';
  return Object.keys(out).length ? out : null;
}
