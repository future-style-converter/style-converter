// tools/titan/root-rem.mjs — `rem` counts from the font size of the root element (wave 60).
//
// WHY. `html { font-size: 62.5% }` makes 1rem ten pixels (css-values-4 §6.1.1), and half the style guides of the web say
// so. The runtimes take 16px for it and the document does not say what the page set, so such a page was drawn 1.6 times
// too large. A `rem` is the same length everywhere in a page, and only the reader knows the cascaded size of the root:
// it writes the lengths out in px. The conditions of @media stay: there `rem` is the initial 16px, whatever the page says.
// A page whose root keeps 16px is not touched.

const INITIAL = 16;
const PX = { px: 1, pt: 4 / 3, pc: 16, in: 96, cm: 96 / 2.54, mm: 96 / 25.4, q: 96 / 101.6, rem: INITIAL };
/** css-fonts-4 §2.5, with a default size of 16px. */
const WORDS = { 'xx-small': 9, 'x-small': 10, small: 13, medium: 16, large: 18, 'x-large': 24, 'xx-large': 32, 'xxx-large': 48, initial: 16 };
const FROM_ABOVE = { larger: 1.2, smaller: 1 / 1.2, inherit: 1, unset: 1, revert: 1, 'revert-layer': 1 };

const SIZE = /(?:^|\s)((?:\d+\.?\d*|\.\d+)(?:[a-z]+|%)|(?:xx?-)?small|medium|(?:xx?x?-)?large|larger|smaller)(?=[\s/]|$)/i;

/** The root's font size in px from its cascaded declarations; null when only the browser can tell (`calc()`, `2vw`).
 *  For another element `above` is the size around it. */
export function rootFontPx(props, above = INITIAL) {
  const names = Object.keys(props);
  const own = props['font-size'];
  // Of the longhand and the shorthand the later one counts (cascade-order.mjs wrote them in that order).
  const said = own !== undefined && names.indexOf('font-size') > names.indexOf('font') ? own
    : props.font === undefined ? undefined : /\(/.test(props.font) ? props.font : SIZE.exec(props.font)?.[1] ?? (/^(?:inherit|unset|revert|revert-layer)$/i.test(props.font.trim()) ? 'inherit' : 'medium');
  if (said === undefined) return above;
  const word = String(said).trim().toLowerCase();
  if (word in WORDS) return WORDS[word];
  if (word in FROM_ABOVE) return FROM_ABOVE[word] * above;
  const m = /^(\d+\.?\d*|\.\d+)([a-z]+|%)$/.exec(word);
  if (!m) return null;
  const unit = m[2] === '%' ? above / 100 : m[2] === 'em' ? above : PX[m[2]];
  return unit === undefined ? null : Number(m[1]) * unit;
}

const REM = /(?<![-\w.#\\])([+-]?(?:\d+\.?\d*|\.\d+)(?:e[+-]?\d+)?)rem\b/gi;
/** What holds no length: a string, an address. */
const CLOSED = /"(?:[^"\\]|\\[\s\S])*"|'(?:[^'\\]|\\[\s\S])*'|(?<![-\w])url\([^)"']*\)/gi;

/** Declarations (`a: 1rem; b: calc(1rem + 2px)`) with every `rem` in px. */
export function remInDeclarations(text, px) {
  if (!/rem\b/i.test(text)) return text;
  let out = '';
  let at = 0;
  const plain = (part) => part.replace(REM, (_, n) => `${+(Number(n) * px).toFixed(4)}px`);
  for (const m of text.matchAll(CLOSED)) { out += plain(text.slice(at, m.index)) + m[0]; at = m.index + m[0].length; }
  return out + plain(text.slice(at));
}

/** A style sheet with every `rem` of its declarations in px. What stands before a `{` is no declaration: a selector
 *  (`.w-\[10rem\]`) or a condition. */
export function remInSheet(css, px) {
  if (!/rem\b/i.test(css)) return css;
  let out = '';
  let from = 0;
  const cut = /"(?:[^"\\]|\\[\s\S])*"|'(?:[^'\\]|\\[\s\S])*'|\\[\s\S]|\([^()]*\)|[{};]/g;
  for (const m of css.matchAll(cut)) {
    if (!/^[{};]$/.test(m[0])) continue;
    const part = css.slice(from, m.index);
    out += (m[0] === '{' || /^\s*@/.test(part) ? part : remInDeclarations(part, px)) + m[0];
    from = m.index + 1;
  }
  return out + css.slice(from);
}

/** The style attributes of a page, likewise. */
export const remInAttributes = (html, px) => html.replace(/<[a-z][^>]*\sstyle\s*=[^>]*>/gi, (tag) => tag.replace(
  /(\sstyle\s*=\s*)("[^"]*"|'[^']*'|[^\s>"']+)/i, (_, name, value) => name + (/^["']/.test(value)
    ? value[0] + remInDeclarations(value.slice(1, -1), px) + value[0] : remInDeclarations(value, px))));

/** The body's font size where the page set one on the root: `body { font-size: 1.4em }` counts from there, and the reader
 *  keeps one bag for both elements. `bag` is that bag, `own` what is declared for the body itself; the bag is changed. */
export function settleBodyFont(bag, own, rootPx) {
  const has = own['font-size'] !== undefined || own.font !== undefined;
  const px = has ? rootFontPx(own, rootPx) : rootPx;
  if (px === null) return;
  const size = `${+px.toFixed(4)}px`;
  const names = Object.keys(bag);
  if (names.indexOf('font-size') > names.indexOf('font')) bag['font-size'] = size;
  else if (bag.font !== undefined && SIZE.test(bag.font)) bag.font = bag.font.replace(SIZE, (m, old) => m.replace(old, size));
}

/** An element that stands directly in the body, where the document lists it beside the body and not in it: its size of
 *  `1.2em` finds no size to count from there, and the runtimes took 16px for a body of 14px. The bag is changed. */
export function settleTopFont(bag, bodyProps) {
  const names = Object.keys(bag);
  const longhand = names.indexOf('font-size') > names.indexOf('font');
  const said = longhand ? bag['font-size'] : bag.font === undefined || /\(/.test(bag.font) ? undefined : SIZE.exec(bag.font)?.[1];
  if (said === undefined || !/(?:^|[^r])em$|%$|^larger$|^smaller$/i.test(said)) return;
  const above = rootFontPx(bodyProps);
  if (above === null || above === INITIAL) return;
  const px = rootFontPx({ 'font-size': said }, above);
  if (px === null) return;
  const size = `${+px.toFixed(4)}px`;
  if (longhand) bag['font-size'] = size;
  else bag.font = bag.font.replace(SIZE, (m, old) => m.replace(old, size));
}
