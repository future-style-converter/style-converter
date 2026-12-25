// tools/titan/first-fragment-letter.mjs — the first letters, for first-fragment-bake.mjs: found, written as an inline
// element with the declared style, and completed where Chromium finds too little. Runs INSIDE the test page, on the
// `window.__ff` that installFirstFragment made; no function may use a name from outside itself.

/**
 * `text-transform: capitalize` on a host is written as the characters it makes. Chromium counts the letter behind a first
 * letter as the start of a word (`𝐀bc` is drawn "ABc", WPT first-letter-capitalize-supplementary-char), and the native
 * runtimes cannot fold a line that still carries a transform. Runs before the picture is taken.
 */
export function writeCapitals() {
  const ff = window.__ff;
  for (const rule of ff.rules.filter((r) => r.kind === 'first-letter')) {
    for (const el of document.querySelectorAll(rule.host)) {
      // Only a host that is nothing but text: a word that runs on into an element would need the whole line.
      if (getComputedStyle(el).textTransform !== 'capitalize' || el.children.length) continue;
      // css-text-3 §2.1: the first letter of each word; a word starts behind anything that is no letter, mark or digit.
      el.textContent = el.textContent.replace(/(?<![\p{L}\p{M}\p{N}'’])\p{L}/gu, (c) => c.toUpperCase());
      el.style.textTransform = 'none';
    }
  }
}

/**
 * Write the first letter of every host as an inline element with the declared style. `letters` is `[{ host, text }]`
 * with the letter Chromium found; `realFloat` keeps a floated letter a float. Returns `{ reason?, floats }`.
 */
export function writeFirstLetters({ letters, realFloat }) {
  const ff = window.__ff;
  // css-text-3 §4.1: white space a line does not start with. A no-break space is not collapsible.
  const isSpace = (c) => /[ \t\n\r\f]/.test(c);
  /** The first text of the first line of `el`: a text node, 'end' (an atomic box comes first), or null. */
  const firstText = (el) => {
    for (const child of el.childNodes) {
      if (child.nodeType === 3 && [...child.data].some((c) => !isSpace(c))) return child;
      if (child.nodeType !== 1) continue;
      const cs = getComputedStyle(child);
      if (ff.outOfFlow(cs)) continue;
      if (child.matches('br, img, input, textarea, select, button, video, canvas, svg, iframe, object')
        || /^inline-|flex|grid|table/.test(cs.display)) return 'end';
      const found = firstText(child);
      if (found) return found;
    }
    return null;
  };
  /** `P<span>ASS</span>` with a letter that looks like the span behind it: one word in one element, not two. */
  const joined = (span) => {
    const next = span.nextSibling;
    const looks = (e) => ff.drawn.map((p) => getComputedStyle(e).getPropertyValue(p)).join();
    if (next?.nodeType !== 1 || next.firstChild?.nodeType !== 3 || looks(next) !== looks(span)) return span;
    next.firstChild.insertData(0, span.textContent);
    span.remove();
    return next;
  };
  let floats = 0;
  // Read before anything moves: a later host may lie inside an earlier one.
  const plan = letters.map((l) => ({ ...l, el: ff.els[l.host], values: ff.hostValues.get(ff.els[l.host]) }));
  ff.letters = [];
  for (const { el, text, values } of plan) {
    const node = firstText(el);
    if (!node || node === 'end') return { reason: 'first-letter-not-found' };
    const start = [...node.data].findIndex((c) => !isSpace(c));  // white space is in the BMP: code points = units here
    const raw = node.data.substr(start, text.length);
    // A transformed letter keeps its length in every case but a few (`ß` → `SS`), and those are refused.
    if (raw.toLowerCase() !== text.toLowerCase()) return { reason: `first-letter-mismatch (${raw} / ${text})` };
    const letter = node.splitText(start);
    const rest = letter.splitText(text.length);
    // An inline element that holds the letter and nothing else is styled itself: the native runtimes fold one level.
    const around = letter.parentElement;
    const alone = around !== el && !rest.data && !node.data.trim() && [...around.childNodes].every((n) => [node, letter, rest].includes(n))
      && getComputedStyle(around).display === 'inline';
    const span = alone ? around : document.createElement(ff.tag);
    if (!alone) letter.replaceWith(span);
    // `text-transform` is delivered as the transformed character: a runtime then needs no per-range case mapping.
    const { 'text-transform': transform, opacity, float, ...style } = values;
    const parent = getComputedStyle(span.parentElement);
    span.textContent = transform !== undefined && parent.textTransform === 'none' ? text : raw;
    ff.pin(span, style);
    // `opacity` of a letter that paints nothing but ink is that ink's alpha (css-color-4 §3.2). A shadow or a
    // background would need the same factor, and the picture check refuses the page if one is there.
    if (opacity !== undefined && +opacity < 1) {
      const [r, g, b, a = 1] = getComputedStyle(span).color.match(/[\d.]+/g).map(Number);
      span.style.color = `rgba(${r}, ${g}, ${b}, ${+(a * opacity).toFixed(4)})`;
    }
    if (float && float !== 'none') {
      floats++;
      // A floated letter with nothing but its own width moves the line exactly as a letter in the line does, except that
      // the line now STARTS behind it, so the space there is gone (CSS 2.1 §16.6.1). On the right it stands behind the
      // line instead, which is the same place when the box is as wide as its text. The picture check knows.
      if (realFloat) span.style.float = float;
      else {
        // Comments split the text, so the space may be spread over several nodes.
        const texts = document.createTreeWalker(el, NodeFilter.SHOW_TEXT);
        texts.currentNode = rest;
        for (let n = rest; n; n = texts.nextNode()) {
          while (n.data.length && isSpace(n.data[0])) n.deleteData(0, 1);
          if (n.data) break;
        }
        const last = el.lastChild;
        if (float === 'right' && last.nodeType === 3) { last.data = last.data.trimEnd(); el.append(span); }
      }
    }
    if (!rest.data) rest.remove();
    if (span.previousSibling?.data === '') span.previousSibling.remove();
    ff.letters.push(joined(span));
    // The line in front of a block child is an anonymous block (CSS 2.1 §9.2.1.1), and a native runtime takes text next to
    // a block for lines of its own. Written as a block it is one paragraph.
    const block = [...el.childNodes].findIndex(ff.isBlock);
    if (block > 0 && [...el.childNodes].slice(0, block).some((n) => n.contains(ff.letters.at(-1)))) {
      const line = document.createElement(ff.blockTag);
      line.append(...[...el.childNodes].slice(0, block));
      el.prepend(line);
    }
  }
  return { floats };
}

/**
 * What css-pseudo-4 §2.2 puts into the first letter and Chromium leaves out. Runs AFTER the picture check, because the
 * result differs from Chromium's drawing on purpose; the references of these tests show it. Returns how many letters grew.
 */
export function completeFirstLetters() {
  const ff = window.__ff;
  // Punctuation in front of the letter "and any intervening typographic space characters" belong to it. Chromium stops at
  // the space, or (`« Test`) finds no letter at all; such a host has no span yet and gets one around its punctuation.
  const LEAD = /^[ \t\n\r\f]*(\p{P}+)(?=\p{Zs}+\p{L})/u;
  const done = ff.letters.map((span) => span.parentElement);
  for (const rule of ff.rules.filter((r) => r.kind === 'first-letter')) {
    for (const el of document.querySelectorAll(rule.host)) {
      const text = el.firstChild, lead = text?.nodeType === 3 ? text.data.match(LEAD) : null;
      if (!lead || done.includes(el) || !/^(block|list-item|flow-root|inline-block|table-cell)$/.test(getComputedStyle(el).display)) continue;
      const span = document.createElement(ff.tag);
      const letter = text.splitText(lead[0].length - lead[1].length);
      letter.splitText(lead[1].length);
      letter.replaceWith(span);
      span.append(letter);
      if (!text.data) text.remove();
      ff.pin(span, ff.hostValues.get(el));
      ff.letters.push(span);
      done.push(el);
    }
  }
  let grown = 0;
  for (const span of ff.letters) {
    const rest = span.nextSibling;
    if (rest?.nodeType !== 3) continue;             // the letter does not reach into another element
    let take = '';
    if (/^\p{P}+$/u.test(span.textContent)) take = rest.data.match(/^\p{Zs}+\P{M}\p{M}*\p{P}*/u)?.[0] ?? '';
    // "if the content language is Dutch, `ij`" is one letter; `Ij` is not (WPT first-letter-digraph).
    const dutch = /^nl(-|$)/i.test(span.closest('[lang]')?.lang ?? '');
    if (dutch && /I$/.test(span.textContent) && rest.data[0] === 'J') take = 'J';
    if (dutch && /i$/.test(span.textContent) && rest.data[0] === 'j') take = 'j';
    if (!take) continue;
    span.textContent += take;
    rest.deleteData(0, take.length);
    grown++;
  }
  // The browser writes `url("…")`, which is saved as `url(&quot;…&quot;)`, and the extraction reads a style attribute as it
  // stands. With single quotes the value arrives whole. Last of all: any later change of a style writes the quotes again.
  for (const el of document.querySelectorAll('[style]')) {
    const css = el.getAttribute('style');
    if (css.includes('"') && !css.includes("'")) el.setAttribute('style', css.replaceAll('"', "'"));
  }
  return grown;
}
