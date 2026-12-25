// tools/titan/shadow-counter-scope.mjs — the first of the three functions
// shadow-flatten.mjs runs INSIDE a browser page (see shadow-flatten-page.mjs
// for the other two). page.evaluate ships only its source text, so it is
// self-contained: every helper is nested.

/**
 * css-counter-styles-3 names are TREE-SCOPED (css-shadow-1 §3.5): `foo` used
 * in a shadow tree means the nearest enclosing tree that defines `foo`. One
 * flat document has one name space, so every shadow-defined name becomes
 * `<name>-shadow-<k>` and every reference is rewritten to the name it resolves
 * to. Rewriting the live rules (rather than guessing which rule won) lets the
 * browser's own cascade and inheritance carry the right name to each element:
 * a `::part()` rule of the outer document keeps the outer name by itself.
 * Returns null, or the reason this page cannot be flattened.
 */
export function scopeCounterStyles() {
  // Every tree of the page: the document, then each readable shadow root.
  const roots = [];
  const addRoot = (root) => {
    roots.push(root);
    for (const el of root.querySelectorAll('*')) if (el.shadowRoot) addRoot(el.shadowRoot);
  };
  addRoot(document);
  // All rules of one tree, grouping rules (@layer, @media, nesting) included.
  const rulesOf = (root) => {
    const out = [];
    const walk = (list) => { for (const r of list) { out.push(r); if (r.cssRules) walk(r.cssRules); } };
    // A sheet that may not be read (file:// link) throws; the caller reports it.
    for (const s of [...root.styleSheets, ...root.adoptedStyleSheets]) walk(s.cssRules);
    return out;
  };
  let perRoot;
  try { perRoot = new Map(roots.map((r) => [r, rulesOf(r)])); } catch { return 'unreadable-stylesheet'; }
  // A shared constructed sheet can sit in several trees; one rename cannot
  // serve them all, so such a page is refused instead of half-renamed.
  if (roots.some((r) => r !== document && r.adoptedStyleSheets.length)) return 'adopted-stylesheet';
  // Pass 1: what each tree defines, old name → document-unique name.
  const defs = new Map();
  let k = 0;
  for (const root of roots) {
    const names = new Map();
    if (root !== document) k += 1;                  // stable: page tree order
    for (const r of perRoot.get(root)) {
      if (r instanceof CSSCounterStyleRule) names.set(r.name, root === document ? r.name : `${r.name}-shadow-${k}`);
    }
    defs.set(root, names);
  }
  // No shadow tree defines one: every name already means the same everywhere.
  if (![...defs].some(([root, names]) => root !== document && names.size)) return null;
  // The nearest enclosing tree that defines the name wins; a name nobody
  // defines is a predefined style and stays as written.
  const resolve = (root, name) => {
    for (let r = root; r; r = r.host ? r.host.getRootNode() : null) {
      if (defs.get(r)?.has(name)) return defs.get(r).get(name);
    }
    return name;
  };
  // One declaration block: keep the priority, touch only a changed name.
  const rewrite = (style, root) => {
    const v = style?.getPropertyValue('list-style-type');
    const next = v ? resolve(root, v) : v;
    if (next !== v) style.setProperty('list-style-type', next, style.getPropertyPriority('list-style-type'));
  };
  // Pass 2: references first (they are looked up by the OLD names)…
  for (const root of roots) {
    for (const r of perRoot.get(root)) {
      if (r instanceof CSSStyleRule) {
        // counter(x, name) carries a name too; nothing in the corpus pairs it
        // with a shadow-defined style, so it is refused, not mistranslated.
        if (/\bcounters?\(/.test(r.style.content)) return 'shadow-counter-style-in-content';
        rewrite(r.style, root);
      }
      if (r instanceof CSSCounterStyleRule) {
        if (r.fallback) r.fallback = resolve(root, r.fallback);
        const ext = /^extends\s+(\S+)$/.exec(r.system); // `system: extends foo`
        if (ext) r.system = `extends ${resolve(root, ext[1])}`;
      }
    }
    for (const el of root.querySelectorAll('[style]')) rewrite(el.style, root);
  }
  // …then the definitions themselves.
  for (const root of roots) {
    for (const r of perRoot.get(root)) if (r instanceof CSSCounterStyleRule) r.name = defs.get(root).get(r.name);
  }
  return null;
}
