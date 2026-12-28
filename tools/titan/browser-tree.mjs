// tools/titan/browser-tree.mjs — a broken page is read from the tree the browser made of it (wave 60).
//
// WHY. The reader walks the source text. On sound HTML that gives the elements the browser has; on broken HTML it does
// not: `<b>bold <i>both</b> italic</i>`, a comment ended by `--!>`, text directly in a <table>. HTML §13.2 says exactly
// what a browser makes of each, and rebuilding all of it here would be a second parser. So the browser's own parser reads
// the source (scripts off, nothing is loaded) and its tree is compared with the reader's. Where they agree the source
// stays the source, to the letter. Where they do not, the page is written out again from the browser's tree, sound now,
// and every pass reads that text in place of the file (read-source.mjs).

import { HEAD_ONLY_TAGS, locateBodyContent, stripComments, walkChildren } from './extract-fixture.mjs';
import { escapeQuotedAngles } from './meta-quoted-gt.mjs';
import { emptyUnshown } from './unshown-content.mjs';
import { decodeReferences } from './decode-references.mjs';
import { readSource, replaceSource } from './read-source.mjs';
import { getBrowser, runWithBrowserRecovery } from './post-load-extract.mjs';
import { doctypeOf } from './quirks-mode.mjs';

/** Elements whose content is not walked: text only (HTML §13.2.5.1), or a picture that is read as one. */
const CLOSED = new Set(['textarea', 'xmp', 'iframe', 'noembed', 'noframes', 'svg', 'math', 'select']);
/** Elements without a box, which the browser may have put in the <head>. */
const LEFT_OUT = new Set([...HEAD_ONLY_TAGS, 'template', 'noscript']);

/** The body as the reader sees it: an array of texts and `[tag, attributes, children]`. */
export function readerTree(html) {
  const { inner } = locateBodyContent(emptyUnshown(escapeQuotedAngles(stripComments(html))));
  const walk = (fragment) => walkChildren(fragment, { collectText: true })
    .filter((k) => k.text !== undefined || !LEFT_OUT.has(k.tag))
    .map((k) => (k.text !== undefined ? decodeReferences(k.text) : [k.tag, Object.entries(k.attrs), CLOSED.has(k.tag) ? null : walk(k.innerHtml)]));
  return walk(inner);
}

/** In the page: the first place where the browser's tree of `source` is not `tree`, and the page written from it. */
export function inPageCompareTrees({ source, tree, leftOut }) {
  const doc = new DOMParser().parseFromString(source, 'text/html');
  if (doc.body?.localName !== 'body') return { at: null };                                  // a frameset
  const plain = (text) => text.replace(/[ \t\n\r\f]+/g, '');
  const IMPLIED = /^(?:tbody|tr|colgroup)$/;                                                // HTML §13.2.6.4.9
  // One list per element: texts without white space, neighbours joined, and the elements between them.
  const listed = (nodes, textOf, tagOf) => {
    const out = [];
    let text = '';
    const flush = () => { if (text) out.push(text); text = ''; };
    for (const n of nodes) {
      const t = textOf(n);
      if (t !== null) text += plain(t); else if (tagOf(n)) { flush(); out.push(n); }
    }
    flush();
    return out;
  };
  const kidsOf = (el) => listed(el.childNodes, (n) => (n.nodeType === 3 ? n.data : null), (n) => n.nodeType === 1 && !leftOut.includes(n.localName));
  const cut = (x) => (x === undefined ? 'nothing' : typeof x === 'string' ? JSON.stringify(x.slice(0, 30)) : `<${x.localName ?? x[0]}>`);
  const differ = (mine, el, path) => {
    const a = listed(mine, (n) => (typeof n === 'string' ? n : null), () => true);
    const b = kidsOf(el);
    for (let i = 0; i < Math.max(a.length, b.length); i++) {
      // A part of a table that the parser put in is seen through, as everywhere in the reader (kept-phrases.mjs).
      while (typeof b[i] === 'object' && IMPLIED.test(b[i].localName) && !b[i].attributes.length && a[i]?.[0] !== b[i].localName) b.splice(i, 1, ...kidsOf(b[i]));
      const said = `${path}: reader ${cut(a[i])}, browser ${cut(b[i])}`;
      if (typeof a[i] !== typeof b[i]) return said;
      if (typeof a[i] === 'string') { if (a[i] !== b[i]) return said; continue; }
      if (!a[i]) return said;
      const [tag, attrs, kids] = a[i];
      if (tag !== b[i].localName.toLowerCase()) return said;
      if (kids === null) continue;
      if (attrs.length !== b[i].attributes.length || attrs.some(([n, v]) => plain(v) !== plain(b[i].getAttribute(n) ?? '\0'))) return `${path}: attributes of <${tag}>`;
      const below = differ(kids, b[i], `${path} ${tag}`);
      if (below) return below;
    }
    return null;
  };
  const at = differ(tree, doc.body, 'body');
  if (!at) return { at };
  const comments = doc.createTreeWalker(doc, NodeFilter.SHOW_COMMENT);
  const gone = [];
  while (comments.nextNode()) gone.push(comments.currentNode);
  for (const c of gone) c.remove();
  doc.body.normalize();
  // The parser drops one newline behind these start tags; written out again, a second one would be dropped too.
  for (const el of doc.querySelectorAll('pre, listing, textarea')) if (/^\n/.test(el.textContent)) el.prepend('\n');
  return { at, html: doc.documentElement.outerHTML };
}

/** Everything up to the end of the doctype: it decides the mode of the page (quirks-mode.mjs) and is not in the tree. */
const headOf = (html) => html.slice(0, doctypeOf(html)?.end ?? 0);

/** The browser knows <noscript> only as text while scripts run; this parse has none, so it is emptied before. */
const emptyNoscript = (html) => html.replace(/<!--[\s\S]*?--!?>|<!--?>|(<noscript\b[^>]*>)[\s\S]*?(<\/noscript\s*>)/gi, (m, open, close) => (open ? open + close : m));

/** Compare one page. `{ at }` null when both trees agree, else `{ at, html }` with the page written out again. */
export async function compareWithBrowser(html) {
  const page = await (await getBrowser()).newPage();
  try {
    const ask = (source) => page.evaluate(inPageCompareTrees, { source: emptyNoscript(source), tree: readerTree(source), leftOut: [...LEFT_OUT] });
    const first = await ask(html);
    if (!first.at || !first.html) return { at: null };
    const written = `${headOf(html)}\n${first.html}\n`;
    return { at: first.at, html: written, still: (await ask(written)).at };
  } finally {
    await page.close().catch(() => {});
  }
}

/** Read `file` once more from the browser's tree when that differs; says where, or null when the source stands. */
export async function settleSource(file) {
  if (!/\.html?$/i.test(file)) return null;                          // XML has no error recovery
  const html = await readSource(file);
  if (/<frameset\b|\sshadowrootmode\s*=/i.test(html)) return null;   // no body; a shadow root would be lost in writing
  let found = { at: null };
  try {
    await runWithBrowserRecovery(async () => { found = await compareWithBrowser(html); });
  } catch (err) {
    console.warn(`browser-tree: ${file.split('/').pop()} not compared (${err.message ?? err}); the source is kept`);
  }
  if (!found.at) return null;
  if (found.still) {
    console.warn(`browser-tree: ${file.split('/').pop()} still differs when written out (${found.still}); the source is kept`);
    return null;
  }
  replaceSource(file, found.html);
  return found.at;
}
