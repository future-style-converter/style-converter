// tools/titan/first-fragment-line.mjs — `::first-line` for first-fragment-bake.mjs. Runs INSIDE the test page, on the
// `window.__ff` that installFirstFragment made; no function may use a name from outside itself.
//
// Which characters stand on the first line is layout, so it is measured while the rules still apply (a larger font there
// moves the break). The runtimes break lines themselves; writing the measured break as a `<br>` keeps the styled piece and
// the first line the same thing.

/** For every element a `::first-line` rule selects: the block whose lines it styles, the piece of it that is line one, and
 *  the declared values. `markers` is `{ elementNumber: text }`. Fills `ff.lines`, sets `ff.mask`; returns null or a refusal. */
export function measureFirstLines({ markers }) {
  const ff = window.__ff;
  // css-pseudo-4 §2.1: only a block container has a first formatted line; it may be that of a block inside it.
  const BLOCK = /^(block|flow-root|list-item|inline-block|table-cell|table-caption)$/;
  const lineRoot = (el) => {
    for (const child of el.childNodes) {
      if (child.nodeType === 3 && child.data.trim()) return el;
      if (child.nodeType !== 1) continue;
      const cs = getComputedStyle(child);
      if (ff.outOfFlow(cs)) continue;
      if (cs.display === 'contents' || cs.display.startsWith('inline')) {
        if (child.textContent.trim() || cs.display !== 'inline') return el;
        continue;                                  // an empty inline makes no line of its own
      }
      if (!BLOCK.test(cs.display)) return null;     // a table, flex or grid box: no first line reaches into it
      const inner = lineRoot(child);
      if (inner) return inner;
    }
    return null;
  };
  /** The end of line one as { node, offset, atBreak }, or null when there is no second line. */
  const lineEnd = (root) => {
    const walker = document.createTreeWalker(root, NodeFilter.SHOW_TEXT | NodeFilter.SHOW_ELEMENT, {
      // Text of a float, a positioned box or an inline-block is not text of this line.
      acceptNode: (n) => (n.nodeType === 1 && (ff.outOfFlow(getComputedStyle(n)) || /^inline-/.test(getComputedStyle(n).display))
        ? NodeFilter.FILTER_REJECT : NodeFilter.FILTER_ACCEPT),
    });
    const range = document.createRange();
    let last = null, left = -Infinity;
    for (let n = walker.nextNode(); n; n = walker.nextNode()) {
      if (n.nodeType === 1) {
        if (n.localName === 'br') return last && { ...last, atBreak: n };
        continue;
      }
      for (let i = 0; i < n.length; i++) {
        range.setStart(n, i); range.setEnd(n, i + 1);
        const box = range.getClientRects()[0];
        if (!box || !box.width || !n.data[i].trim()) continue; // collapsed or hanging space: on no line for certain
        if (box.left < left) return last;           // left to right: a step back is the next line
        left = box.left;
        last = { node: n, offset: i + 1 };
      }
    }
    return null;
  };
  ff.lines = [];
  for (const rule of ff.rules.filter((r) => r.kind === 'first-line')) {
    for (const el of document.querySelectorAll(rule.host)) {
      if (ff.lines.some((l) => l.host === el) || !BLOCK.test(getComputedStyle(el).display)) continue;
      // css-pseudo-4 §2.1.2 names the properties that apply to a line; `display: flex` and the like do nothing.
      const values = Object.fromEntries(Object.entries(ff.values(el, 'first-line'))
        .filter(([p]) => /^(font|color$|background|word-spacing$|letter-spacing$|text-(decoration|transform|shadow)|line-height$|vertical-align$|visibility$)/.test(p)));
      const root = Object.keys(values).length ? lineRoot(el) : null;
      if (!root) continue;
      const cs = getComputedStyle(root);
      if (cs.direction !== 'ltr' || cs.writingMode !== 'horizontal-tb') return 'first-line-direction';
      if (ff.lines.some((l) => l.root === root)) return 'two-first-line-hosts';
      const end = lineEnd(root), piece = document.createRange();
      // A live range: it follows its text when a first letter is split off in front of it.
      piece.setStart(root, 0);
      if (end) piece.setEnd(end.node, end.offset); else piece.setEnd(root, root.childNodes.length);
      // An inside marker is the first thing on the line and takes the line's style (css-lists-3 §3.5).
      const inside = cs.display === 'list-item' && cs.listStylePosition === 'inside' ? markers[ff.els.indexOf(root)] : undefined;
      ff.lines.push({ host: el, root, piece, end, inside, values });
    }
  }
  // Chromium takes neither an outline nor a filter from the first line (WPT currentcolor-003: it draws the line's outline
  // around line two as well, and the drop shadow in the colour of the other lines). Where one is on the line, both are
  // taken out of all pictures of the check, and the rewrite is what makes them right.
  const odd = (el) => { const cs = getComputedStyle(el); return cs.outlineStyle !== 'none' || cs.filter !== 'none'; };
  if (ff.lines.some((l) => [...l.root.children].some((el) => odd(el) || [...el.querySelectorAll('*')].some(odd)))) {
    ff.mask = document.createElement('style');
    ff.mask.textContent = '* { outline: none !important; filter: none !important; }';
    document.head.append(ff.mask);
  }
  return null;
}

/** A style change that is still on its way is drawn half way. New elements would start at its end, so what is drawn now is
 *  written down and transitions stop for good; the page looks the same. (`ff.still` goes before the page is saved.) */
export function holdTransitions() {
  const ff = window.__ff;
  const running = document.getAnimations().filter((a) => a instanceof CSSTransition && !a.effect.pseudoElement);
  const now = running.map((a) => [a.effect.target, a.transitionProperty, getComputedStyle(a.effect.target).getPropertyValue(a.transitionProperty)]);
  ff.still = document.createElement('style');
  ff.still.textContent = '* { transition: none !important; }';
  document.head.append(ff.still);
  for (const [el, p, v] of now) el.style.setProperty(p, v);
}

/**
 * Write every measured first line. `place`: 'host' gives a one-line block the values itself, 'flat' gives them to the
 * elements of the line, 'wrap' puts one element around the line. Each falls through to the next where it cannot say the
 * same thing. Returns how many lines there are.
 */
export function writeFirstLines({ place }) {
  const ff = window.__ff;
  // What a child takes over from its parent (css-pseudo-4 §2.1.1: the line is the parent of what stands on it).
  const inherited = (p) => /^(color|font|line-height$|letter-spacing|word-spacing|text-transform|text-shadow|visibility)/.test(p);
  const text = (n) => n.nodeType === 3 && n.data.trim();
  for (const { root, piece, end, inside, values } of ff.lines) {
    if (inside !== undefined) {
      root.style.listStyleType = 'none';           // the marker's own text goes into the line
      ff.hide(root, 'marker');                     // a ::marker rule with its own `content` ignores the list style
      // The browser sets a marker's digits in equal widths (css-lists-3 Appendix A). The reference writes plain text, and
      // the native runtimes have no such digits, so this is for the picture check only (ff.markers).
      const marker = document.createElement(ff.tag);
      marker.style.fontVariantNumeric = 'tabular-nums';
      marker.textContent = inside;
      root.prepend(marker);
      (ff.markers ??= []).push(marker);
    }
    const names = Object.keys(values);
    // One line, nothing painted behind it: the block and its first line are the same text.
    if (place === 'host' && !end && inside === undefined && names.every((p) => inherited(p) || p.startsWith('text-decoration'))) {
      // On the element the text stands in: a native runtime draws a leaf whose colour is only inherited in the default ink.
      // (One that has a value of its own would lose it: the picture check then sends the page to the next way.)
      let holder = root;
      while (holder.children.length === 1 && ![...holder.childNodes].some(text)) [holder] = holder.children;
      ff.pin(holder, values);
      continue;
    }
    const wrap = document.createElement(ff.tag);
    // extractContents splits the elements the break stands in, each half with the attributes of the whole.
    wrap.append(piece.extractContents());
    root.prepend(wrap);
    ff.pin(wrap, values);
    if (end) {
      // The break itself. A `<br>` of the page moves up beside the line; a soft break becomes one, and eats its space.
      const br = end.atBreak ?? document.createElement('br');
      wrap.after(br);
      if (!end.atBreak) {
        const rest = document.createTreeWalker(root, NodeFilter.SHOW_TEXT);
        rest.currentNode = br;
        const next = rest.nextNode();
        if (next) next.data = next.data.replace(/^[ \t\n\r\f]+/, '');
      }
    }
    // Elements only, inherited values only: each element says them itself, and one level of nesting is gone.
    const parts = [...wrap.childNodes];
    if (place !== 'wrap' && names.every(inherited) && !parts.some(text) && wrap.children.length) {
      for (const el of wrap.children) {
        const now = getComputedStyle(el), own = Object.fromEntries(names.map((p) => [p, now.getPropertyValue(p)]));
        el.dataset.ffKeep = JSON.stringify(own);
      }
      wrap.replaceWith(...parts);
      for (const el of parts) if (el.nodeType === 1) { ff.pin(el, JSON.parse(el.dataset.ffKeep)); delete el.dataset.ffKeep; }
    }
  }
  return ff.lines.length;
}
