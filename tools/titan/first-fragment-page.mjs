// tools/titan/first-fragment-page.mjs — the part of first-fragment-bake.mjs that runs INSIDE the test page: which rules
// style a first letter or a first line, and how generated text around such a fragment becomes real text.
//
// Every function is handed to page.evaluate, so none may use a name from outside itself. What they share lives on
// `window.__ff`, put there by installFirstFragment. (first-fragment-letter.mjs, first-fragment-line.mjs and
// first-fragment-marker.mjs run on the same object.)

/** Runs first. Defines `window.__ff`: the elements by number, the rules, and the small shared tools. */
export function installFirstFragment() {
  const ff = window.__ff = { els: [document.documentElement, ...document.querySelectorAll('body, body *')], rules: [] };
  // The snapshot of the DevTools protocol names an element by its attributes; the marks are gone before anything is saved.
  ff.els.forEach((e, i) => e.setAttribute('data-ff', i));
  ff.unmark = () => { for (const e of document.querySelectorAll('[data-ff]')) e.removeAttribute('data-ff'); };

  // 1. The rules. A selector list is split at its top-level commas only (`:is(a, b)::first-line` is one selector).
  const split = (text) => {
    const parts = []; let depth = 0, from = 0;
    for (let i = 0; i < text.length; i++) {
      if ('(['.includes(text[i])) depth++; else if (')]'.includes(text[i])) depth--;
      else if (text[i] === ',' && !depth) { parts.push(text.slice(from, i).trim()); from = i + 1; }
    }
    return [...parts, text.slice(from).trim()];
  };
  const read = (list, owner) => {
    for (const rule of [...list]) {
      if (rule.media && !matchMedia(rule.media.mediaText).matches) continue; // styles nothing here
      if (rule instanceof CSSStyleRule) {
        const kept = [], hosts = [];
        for (const sel of split(rule.selectorText)) {
          const m = sel.match(/^(.*?)::?(first-letter|first-line)$/s);
          // `::before::first-letter` and friends match nothing in a browser; they stay with the rule, untouched.
          if (!m || /::/.test(m[1])) { kept.push(sel); continue; }
          // `div ::first-letter` is any element inside a <div>
          const host = { host: /[\s>+~]$|^$/.test(m[1]) ? `${m[1]}*` : m[1].trim(), kind: m[2], props: [...rule.style] };
          ff.rules.push(host);
          hosts.push(host);
          ff.nested ||= sel.includes('&');         // a nested rule: `matches('&')` would not mean its parent
        }
        ff.undo.push([rule, kept, owner, hosts]);
      }
      const inner = rule instanceof CSSImportRule ? rule.styleSheet?.cssRules : rule.cssRules;
      if (inner?.length) read(inner, rule);
    }
  };
  ff.undo = [];
  for (const sheet of document.styleSheets) {
    // Over file:// a linked sheet may not be read; the caller refuses the page by name.
    try { read(sheet.cssRules, sheet); } catch { ff.unreadable = true; }
  }
  /** The longhands the page's own rules declare for this fragment of this element. */
  ff.declared = (el, kind) => new Set(ff.rules.filter((r) => r.kind === kind && el.matches(r.host)).flatMap((r) => r.props));
  /** No rule reaches these elements any more: `turned` is `[[element, kind]]`. The specificity of the rules stays. */
  ff.leaveOut = (turned) => {
    for (const [el, kind] of turned) el.setAttribute('data-ff-turned', `${el.getAttribute('data-ff-turned') ?? ''} ${kind}`.trim());
    for (const [rule, kept, , hosts] of ff.undo) {
      for (const h of hosts) h.host += `:where(:not([data-ff-turned~="${h.kind}"]))`;
      if (hosts.length) rule.selectorText = [...kept, ...hosts.map((h) => `${h.host}::${h.kind}`)].join(', ');
    }
  };
  /** Take the rules away: from here on the fragments are what the rewrite writes. */
  ff.dropRules = () => {
    for (const [rule, kept, owner] of ff.undo) {
      if (!kept.length) owner.deleteRule([...owner.cssRules].indexOf(rule));
      else if (kept.join(', ') !== rule.selectorText) rule.selectorText = kept.join(', ');
    }
  };

  // 2. New elements. `span` unless the page's own rules select spans, then an element without any styling of its own.
  const selectors = (list) => [...list].map((r) => `${r.selectorText ?? ''} ${r.cssRules?.length ? selectors(r.cssRules) : ''}`).join(' ');
  let all = '';
  for (const s of document.styleSheets) try { all += selectors(s.cssRules); } catch { /* refused above */ }
  const unselected = (tags) => tags.find((t) => !new RegExp(`(^|[^-\\w.#])${t}(?![-\\w])`, 'i').test(all)) ?? tags[0];
  ff.tag = unselected(['span', 'data', 'time']);
  ff.blockTag = unselected(['div', 'section', 'article']);
  /** Write `values` on `el`, only where it does not already compute to them. The colour goes first: a decoration in the
   *  text's own colour is then no value to write, and the native runtimes draw only such a decoration inside a line. */
  ff.pin = (el, values) => {
    for (const p of Object.keys(values).sort((a, b) => (b === 'color') - (a === 'color'))) {
      if (getComputedStyle(el).getPropertyValue(p) !== values[p]) el.style.setProperty(p, values[p]);
    }
  };
  /** One of the lines of the block it stands in would end at this node. */
  ff.isBlock = (node) => node.nodeType === 1 && !ff.outOfFlow(getComputedStyle(node))
    && /^(block|flex|grid|table|list-item|flow-root)/.test(getComputedStyle(node).display);
  /** Take a generated box of `el` away: it is a real element or text by now. The mark stays in the saved page, where the
   *  extraction reads it (extract-fixture.mjs); the rule does the same for the open page. */
  ff.hide = (el, name) => {
    if (!ff.hider) {
      ff.hider = document.createElement('style');
      ff.hider.textContent = ['before', 'after', 'marker']
        .map((s) => `[data-first-fragment-${s}]::${s} { content: none !important; }`).join('\n');
      document.head.append(ff.hider);
    }
    el.setAttribute(`data-first-fragment-${name}`, '');
  };
  /** Not part of the lines of the block it stands in. */
  ff.outOfFlow = (cs) => cs.display === 'none' || cs.float !== 'none' || /absolute|fixed/.test(cs.position);
  /** The computed values of the declared properties of one fragment. */
  ff.values = (el, kind) => {
    const cs = getComputedStyle(el, `::${kind}`);
    return Object.fromEntries([...ff.declared(el, kind)].map((p) => [p, cs.getPropertyValue(p)]));
  };
  // What a line shows of an inline element, besides its text.
  ff.drawn = ['display', 'position', 'color', 'background-color', 'font-family', 'font-size', 'font-style', 'font-weight',
    'letter-spacing', 'text-decoration-line', 'text-decoration-color', 'white-space-collapse', 'margin-left', 'margin-right',
    'padding-left', 'padding-right'];
  /** Replace `el` by a plain inline element with the same content behind `lead`, or by the content alone when nothing
   *  tells the two apart. Returns the new element, or the element the content now stands in. */
  ff.plain = (el, lead) => {
    const cs = getComputedStyle(el);
    const values = Object.fromEntries(ff.drawn.filter((p) => p !== 'display').map((p) => [p, cs.getPropertyValue(p)]));
    const plain = document.createElement(ff.tag);
    for (const { name, value } of el.attributes) plain.setAttribute(name, value);
    plain.append(...(lead ? [lead] : []), ...el.childNodes);
    el.replaceWith(plain);
    ff.pin(plain, values);
    if (plain.attributes.length) return plain;
    const around = plain.parentElement;
    plain.replaceWith(...plain.childNodes);
    around.normalize();
    return around;
  };
  /** Read every first letter's values (they are gone with the rules), then take the rules away. */
  ff.readAndDrop = () => {
    ff.hostValues = new Map(ff.rules.filter((r) => r.kind === 'first-letter')
      .flatMap((r) => [...document.querySelectorAll(r.host)]).map((el) => [el, ff.values(el, 'first-letter')]));
    ff.dropRules();
  };
  return { rules: ff.rules.length, nested: !!ff.nested, unreadable: !!ff.unreadable };
}

/** Runs last. dropRules took the rules out of the open page, but a page is saved with the TEXT of its sheets, and a later
 *  pass that opens it would style the letter behind the written one. They keep only the texts left out (leaveOut), which
 *  bidi-bake.mjs reads from the page. */
export function silenceRules() {
  for (const style of document.querySelectorAll('style')) {
    const css = style.textContent.replace(/::?first-(letter|line)\b/gi, (_, kind) => `:where([data-ff-turned~="first-${kind.toLowerCase()}"])::first-${kind.toLowerCase()}`);
    if (css !== style.textContent) style.textContent = css;
  }
}

/**
 * A first letter that stands in generated text: that text becomes a real element, because the letter in it needs one.
 * `letters` is `[{ host, text }]`; `pseudos` is `{ elementNumber: { before?, after? } }` with the text Chromium still draws
 * there (the letter is already taken out of it). Other generated boxes stay what they are. Returns null or a refusal.
 */
export function materialisePseudos({ letters, pseudos }) {
  const ff = window.__ff;
  /** The element whose ::before holds the first text of `el`; null when a real text node comes first. */
  const holder = (el) => {
    if (pseudos[ff.els.indexOf(el)]?.before !== undefined && !ff.outOfFlow(getComputedStyle(el, '::before'))) return el;
    for (const child of el.childNodes) {
      if (child.nodeType === 3 && child.data.trim()) return null;
      if (child.nodeType !== 1 || ff.outOfFlow(getComputedStyle(child))) continue;
      const found = holder(child);
      if (found || child.textContent.trim()) return found;
    }
    return null;
  };
  /** Write one generated box of `el` as an element with the values it is drawn with. */
  const write = (el, side, text) => {
    const cs = getComputedStyle(el, `::${side}`);
    const values = Object.fromEntries(ff.drawn.map((p) => [p, cs.getPropertyValue(p)]));
    const span = document.createElement(ff.tag);
    span.textContent = text;
    el[side === 'before' ? 'prepend' : 'append'](span);
    ff.pin(span, values);
    // Plain text that looks like its element needs no element of its own, and the letter wants a flat place. Behind the
    // text the plain element stays (the extraction merges it): Chromium does not kern text with generated text.
    if (side === 'before' && !span.getAttribute('style')) span.replaceWith(...span.childNodes);
    ff.hide(el, side);
    el.normalize();                                // one text node again, so letter and rest are neighbours
  };
  for (const { host, text } of letters) {
    const el = holder(ff.els[host]);
    if (!el) continue;
    const n = ff.els.indexOf(el), content = getComputedStyle(el, '::before').content;
    if (content.includes('url(')) return 'generated-image';
    // One quoted string: `content` says the whole text. Otherwise (open-quote) the letter plus what is left of the box.
    const whole = content.match(/^"((?:[^"\\]|\\.)*)"$/)?.[1].replace(/\\(.)/g, '$1') ?? text + pseudos[n].before;
    write(el, 'before', whole);
    // <q> makes its own quotes wherever it is drawn, so both are written out and the element becomes a plain one.
    if (el.localName === 'q') {
      write(el, 'after', pseudos[n].after ?? '');
      ff.els[n] = ff.plain(el, '');
    }
  }
  return null;
}
