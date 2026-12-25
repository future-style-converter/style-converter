// tools/titan/shadow-flatten-page.mjs — functions shadow-flatten.mjs runs
// INSIDE a browser page. They are handed to puppeteer's page.evaluate, which
// ships only their source text, so each one is self-contained: every helper is
// nested and every constant arrives through `params`. They run after
// shadow-counter-scope.mjs has made the @counter-style names unique.
//
//   snapshotFlatTree    live test page: read the flat tree and the COMPUTED
//                       value of every property of every element
//   pinFlatTree         empty page:     rebuild that tree in one light tree and
//                       write, per element, only the declarations it needs

/**
 * Read the flat tree (css-shadow-1 §3.6): a host shows its shadow tree, a slot
 * shows its assigned nodes, or its own children when nothing is assigned.
 * Values come from computedStyleMap(), NOT getComputedStyle(): the map holds
 * COMPUTED values (`width: auto`, `50%`), so the runtimes still do the layout,
 * where getComputedStyle would freeze this browser's used pixels.
 * Returns plain data: `{ error }` or `{ html, body, head, atRules }`.
 */
export function snapshotFlatTree(params) {
  const { skipTags, textProps } = params;
  // Links and their content, for the :visited read of the caller: script may
  // not see visited colours, so the snapshot only says WHICH elements to ask.
  window.__flatLinks = [];
  // Flow-relative twins repeat their physical longhand; custom properties are
  // already substituted into the values that use them. `text-decoration` is a
  // shorthand the map lists beside its four longhands; pinning both would let
  // one overwrite the other.
  const skipProp = (p) => p.startsWith('--') || p === 'text-decoration' || /(^|-)(block|inline)(-|$)/.test(p);
  const PSEUDOS = ['::before', '::after', '::marker'];
  let error = null;
  const styleOf = (el) => {
    const out = {};
    for (const [p, v] of el.computedStyleMap()) if (!skipProp(p)) out[p] = v.map(String).join(', ');
    // The sampled frame would be pinned AND animated again by a runtime.
    if (out['animation-name'] && out['animation-name'] !== 'none') error = 'animation-in-flat-tree';
    // The IR has no scroll position (same refusal as the post-load overlay).
    if (el.scrollTop !== 0 || el.scrollLeft !== 0) error = 'scroll-offset-undeliverable';
    return out;
  };
  // Typed OM has no pseudo-element access, so these are resolved values. They
  // are only ever compared with resolved values of an equal pseudo-element.
  // The transform origins resolve to half the used box, and a ::marker's box
  // is the browser's own: neither is something an author declaration can set.
  const usedOnly = (name, p) => /^(transform|perspective)-origin$/.test(p) || (name === '::marker' && /^(width|height)$/.test(p));
  const pseudosOf = (el, style) => {
    const out = {};
    for (const name of PSEUDOS) {
      const cs = getComputedStyle(el, name);
      // before/after exist only with content; a marker only on a list item.
      if (name === '::marker' ? !style.display.includes('list-item') : /^(none|normal)$/.test(cs.content)) continue;
      out[name] = {};
      for (const p of cs) if (!skipProp(p) && !usedOnly(name, p)) out[name][p] = cs.getPropertyValue(p);
    }
    return out;
  };
  const isSlot = (n) => n.localName === 'slot' && n.getRootNode() instanceof ShadowRoot;
  const flatChildren = (n) => {
    if (n.shadowRoot) return [...n.shadowRoot.childNodes];
    if (isSlot(n)) { const a = n.assignedNodes(); if (a.length) return a; }
    return [...n.childNodes];
  };
  const visit = (n, parentStyle, inLink) => {
    if (n.nodeType === Node.TEXT_NODE) return [n.data];
    if (n.nodeType !== Node.ELEMENT_NODE || skipTags.includes(n.localName)) return [];
    const style = styleOf(n);
    const pseudos = pseudosOf(n, style);
    // Carried down the FLAT tree: a shadow tree inside a link is painted with
    // the link's colours, and closest() would stop at its root.
    const isLink = n.matches(':any-link');
    const link = inLink || isLink ? window.__flatLinks.push(n) - 1 : null;
    // The caller corrects the colours of elements only, not of these.
    if (link !== null && Object.keys(pseudos).length) error = 'generated-content-in-link';
    const children = flatChildren(n).flatMap((c) => visit(c, style, link !== null));
    // `display: contents` (every default slot) has no box: its content joins
    // the parent's (css-display-3 §2.5), so splice it. Only bare text that
    // inherits a text style from this very element still needs an element to
    // carry it; what child ELEMENTS inherited is caught by the pin pass. (A link
    // stays: its painted text colour is not known yet.)
    const textNeedsIt = children.some((c) => typeof c === 'string' && c.trim())
      && textProps.some((p) => style[p] !== parentStyle?.[p]);
    if (style.display === 'contents' && !isLink && !Object.keys(pseudos).length && !textNeedsIt) return children;
    return [{
      // A slot that does own a box is a plain inline element once flattened.
      tag: isSlot(n) ? 'span' : n.localName, ns: n.namespaceURI,
      // Styles are pinned from the snapshot, shadow plumbing has done its
      // work, and event handlers must not run again in the copy.
      attrs: [...n.attributes].filter((a) => !/^(style|slot|part|exportparts|on.*)$/.test(a.name)).map((a) => [a.name, a.value]),
      style, pseudos, children, link,
    }];
  };
  // The root element is read alone: its children are the head and the body.
  const root = document.documentElement;
  const html = {
    attrs: [...root.attributes].filter((a) => !/^(style|class|on.*)$/.test(a.name)).map((a) => [a.name, a.value]),
    style: styleOf(root), pseudos: {},
  };
  // The runtimes have no box beside the body to put this content in.
  if (Object.keys(pseudosOf(root, html.style)).length) error = 'root-pseudo-element';
  const [body] = visit(document.body, html.style, false);
  // Document-wide at-rules still have work to do in the flat document.
  const atRules = [];
  const collect = (list) => {
    for (const r of list) {
      if (r instanceof CSSCounterStyleRule || r instanceof CSSFontFaceRule) atRules.push(r.cssText);
      else if (r.cssRules && !(r instanceof CSSStyleRule) && (!r.media || matchMedia(r.media.mediaText).matches)) collect(r.cssRules);
    }
  };
  const trees = (t) => [t, ...[...t.querySelectorAll('*')].filter((e) => e.shadowRoot).flatMap((e) => trees(e.shadowRoot))];
  for (const tree of trees(document)) {
    for (const s of tree.styleSheets) if (!s.ownerNode || s.ownerNode.id !== params.canvasStyleId) collect(s.cssRules);
  }
  // What extractFixture reads from the head besides sheets: the match link and
  // the fuzzy meta.
  const head = [...document.querySelectorAll('link[rel~="match"], link[rel~="mismatch"], meta')].map((e) => e.outerHTML).join('\n');
  return error ? { error } : { html, body, head, atRules };
}

/**
 * Rebuild the snapshot as ONE light tree in an empty page (same canvas frame,
 * no author sheet) and make each element's computed style equal the recorded
 * one with the fewest inline declarations: a property is written only where
 * the bare copy (user-agent sheet + inheritance) disagrees.
 * Returns the serialized parts plus the values that could not be pinned.
 */
export function pinFlatTree(params) {
  const { snap, firstProps, foreignNsMarker, emptyByTag } = params;
  const XHTML = 'http://www.w3.org/1999/xhtml';
  const unpinned = [];
  const sheet = document.head.appendChild(document.createElement('style')).sheet;
  // Make `read(p)` equal `want[p]` for all p by declaring on `style`.
  const pin = (style, want, read, label) => {
    // Properties others are computed FROM go first, so `color` is declared
    // once and not once more per border side.
    const names = [...firstProps.filter((p) => p in want), ...Object.keys(want).filter((p) => !firstProps.includes(p))];
    const set = [];
    for (const p of names) if (read(p) !== want[p]) { style.setProperty(p, want[p]); set.push(p); }
    // A later declaration can make an earlier one redundant: take it back when
    // nothing changes without it (latest first, so the first props stay).
    const bad = () => names.filter((p) => read(p) !== want[p]).join();
    const left = bad();
    for (const p of set.reverse()) {
      const v = style.getPropertyValue(p);
      style.removeProperty(p);
      if (bad() !== left) style.setProperty(p, v);
    }
    if (left) unpinned.push(`${label}{${left}}`);
  };
  const mapReader = (el) => (p) => el.computedStyleMap().getAll(p).map(String).join(', ');
  let nextId = 0;
  const fill = (el, node) => {
    for (const [a, v] of node.attrs ?? []) el.setAttribute(a, v);
    if (el.namespaceURI !== XHTML) el.setAttribute(foreignNsMarker, ''); // see extract-fixture
    // <html>/<body> take a rule: the extractor reads the page box from rules.
    const page = el === document.documentElement || el === document.body;
    const own = page ? sheet.cssRules[sheet.insertRule(`${el.localName} {}`, sheet.cssRules.length)].style : el.style;
    // An anonymous block (see anonymousBlocks) has nothing of its own to pin.
    if (node.style) pin(own, node.style, mapReader(el), el.localName);
    // One marker class per element that needs pseudo-element rules (a class,
    // because the extractor drops rules whose subject is only an attribute).
    const cls = `shadow-flat-${nextId}`;
    const hadClass = el.getAttribute('class');
    if (Object.keys(node.pseudos).length) el.classList.add(cls);
    let kept = 0;
    for (const [name, want] of Object.entries(node.pseudos)) {
      const at = sheet.insertRule(`.${cls}${name} {}`, sheet.cssRules.length);
      const cs = getComputedStyle(el, name);
      pin(sheet.cssRules[at].style, want, (p) => cs.getPropertyValue(p), `${el.localName}${name}`);
      // Nothing to say about this pseudo-element (the usual ::marker): no rule.
      if (sheet.cssRules[at].style.length) kept += 1; else sheet.deleteRule(at);
    }
    if (kept) nextId += 1;
    else if (hadClass === null) el.removeAttribute('class'); else el.setAttribute('class', hadClass);
    // The extractor sizes a rule-less empty element as a 100x100 stand-in for
    // unknown content. Here the emptiness was MEASURED, so say what box it is.
    // List items are exempt there already, and a written `display: list-item`
    // would read as an author-made list item to the marker bake. Void, form,
    // replaced and drawing elements are not containers: the extractor knows
    // them by tag, and a `display` would switch that off (the <hr> rule line).
    const byTag = emptyByTag.includes(node.tag) || /(svg|MathML)$/.test(node.ns);
    if (!page && !byTag && !node.children.some((c) => typeof c !== 'string' || c.trim()) && !own.length && !node.style.display.includes('list-item')) own.setProperty('display', node.style.display);
    if (!el.getAttribute('style')) el.removeAttribute('style'); // an emptied block
    for (const c of node.children ?? []) {
      if (typeof c === 'string') { el.append(c); continue; }
      fill(el.appendChild(document.createElementNS(c.ns, c.tag)), c);
    }
  };
  fill(document.documentElement, snap.html);
  fill(document.body, snap.body);
  const css = [...sheet.cssRules].filter((r) => r.style.length).map((r) => r.cssText);
  // The sheet is written through CSSOM, so it never shows in the markup.
  const htmlAttrs = document.documentElement.cloneNode(false).outerHTML.match(/^<html([^>]*)>/i)[1];
  return { css, htmlAttrs, bodyOuter: document.body.outerHTML, unpinned };
}
