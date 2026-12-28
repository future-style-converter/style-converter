// tools/titan/unshown-content.mjs — content a page holds but a browser with scripts never shows (wave 60).
//
// WHY. `<noscript>Please enable JavaScript</noscript>`, a <template>, a `hidden` element, a closed <dialog>, the options
// of a <datalist>: HTML §15.3.1 gives them `display: none`. The reader has no browser sheet, so their text was drawn.
//
// The content of a <template> is no part of the page (HTML §4.12.3), and with scripts on neither is that of a <noscript>
// (§4.12.2: it is one text). The two are emptied; the elements stay, because `:nth-child` counts them.

/** One tag with its attributes, a `>` in quotes included. */
const TAG = /<(\/?)([a-z][^\s\/>]*)(?:"[^"]*"|'[^']*'|[^'">])*>/gi;

/** The end tag of every element whose content is text, not markup (HTML §13.2.5.1): a script may write `"<template>"`. */
const CLOSE = Object.fromEntries(['script', 'style', 'textarea', 'title', 'xmp', 'iframe', 'noembed', 'noframes', 'noscript']
  .map((name) => [name, new RegExp(`</${name}(?=[\\s/>])`, 'gi')]));

/** Every tag of `html` that a browser reads as one, from `from` on; `<noscript>` holds text with scripts on. */
export function* tagsOf(html, from = 0) {
  const tag = new RegExp(TAG.source, 'gi');
  tag.lastIndex = from;
  for (let m; (m = tag.exec(html));) {
    const name = m[2].toLowerCase();
    yield { name, end: Boolean(m[1]), at: m.index, after: tag.lastIndex, source: m[0] };
    if (m[1] || !Object.hasOwn(CLOSE, name)) continue;
    const close = CLOSE[name];
    close.lastIndex = tag.lastIndex;
    const found = close.exec(html);
    if (found) tag.lastIndex = found.index;                          // never closed: read on, as before
  }
}

/** `html` with every <template> and <noscript> empty; a declarative shadow root is content and stays. */
export function emptyUnshown(html) {
  if (!/<(?:noscript|template)\b/i.test(html)) return html;
  let out = '';
  let at = 0;
  let open = null;
  let depth = 0;
  for (const tag of tagsOf(html)) {
    if (open) {
      // To its own end tag: a template can hold another one.
      if (tag.name === open.name) depth += tag.end ? -1 : 1;
      if (depth > 0) continue;
      out += html.slice(at, open.after);
      at = tag.at;
      open = null;
    } else if (/^(?:noscript|template)$/.test(tag.name) && !tag.end && !/\sshadowroot(?:mode)?\b/i.test(tag.source)) {
      open = tag;
      depth = 1;
    }
  }
  return out + html.slice(at);                                       // one that is never closed stays: nothing to go by
}

/** Elements without a box (HTML §15.3.1), apart from those that never become a component. */
const NEVER = new Set(['noscript', 'template', 'datalist', 'area', 'param', 'noembed', 'noframes', 'rp', 'source', 'track']);

/** `hidden=until-found` (§15.3.1: `content-visibility: hidden`): the box stays, as if it were empty, and nothing in it is
 *  drawn. A height of nothing says that to a runtime without `content-visibility`. */
export const hiddenUntilFound = (attrs) => (/^until-found$/i.test(String(attrs?.hidden ?? '').trim())
  ? { 'content-visibility': 'hidden', height: '0px', overflow: 'hidden' } : null);

/** Does the browser's own sheet say `display: none` here? `until-found` hides in another way (hiddenUntilFound). */
export function hiddenByBrowser(tag, attrs) {
  if (NEVER.has(tag)) return true;
  if (tag === 'dialog' && attrs?.open === undefined) return true;
  if (tag === 'svg' || attrs?.hidden === undefined || /^until-found$/i.test(String(attrs.hidden).trim())) return false;
  return !(tag === 'input' && /^hidden$/i.test(attrs.type ?? '')) && tag !== 'embed';
}
