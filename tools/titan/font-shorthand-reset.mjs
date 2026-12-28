// tools/titan/font-shorthand-reset.mjs — `font: 12px serif` inside slanted text is upright (wave 60).
//
// WHY. css-fonts-4 §2.7: the shorthand sets every longhand it leaves out to `normal`. The converter writes only
// `line-height` that way, so slant and weight of the text around, or of the tag, came through. The reset is written
// out here where it changes something, so that a document in which it does not stays as it is.

import { longhands } from './cascade-order.mjs';

const ITALIC_TAGS = new Set(['em', 'i', 'cite', 'var', 'dfn', 'address']);
const BOLD_TAGS = new Set(['b', 'strong', 'th', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6']);
const SIZE = /(?:^|\s)(?:[\d.]+(?:[a-z]+|%)|calc\(|(?:xx?-)?(?:small|large)|medium|smaller|larger|xxx-large)(?=[\s/]|$)/i;

const slant = (v) => /(?:^|\s)(?:italic|oblique)\b/i.test(v);
const weight = (v) => /(?:^|\s)(?:bold|bolder|lighter|[1-9]00)(?=\s|$)/i.test(v);
/** What stands before the size: style, variant, weight, stretch. */
const head = (font) => font.slice(0, font.search(SIZE) + 1);

/** The declaration of `name` that a bag ends with: its own, or the shorthand's. */
function stated(bag, name, says) {
  if (bag[name] !== undefined && !/^(?:inherit|unset)$/i.test(bag[name])) return bag[name];
  const font = bag.font;
  if (font === undefined || !SIZE.test(font)) return undefined;
  return says(head(font)) ? 'set' : 'normal';
}

/** The font size in px when plain declarations tell it, else the browser's 16. */
export function fontPxAt(props, above) {
  let factor = 1;
  for (const bag of [props, ...above.map((one) => one().props)]) {
    const said = /(?:^|\s)([\d.]+)(px|r?em|%)(?=[\s/]|$)/i.exec(bag['font-size'] ?? bag.font ?? '');
    if (!said) continue;
    const n = Number(said[1]);
    if (/px/i.test(said[2])) return n * factor;
    if (/rem/i.test(said[2])) return n * 16 * factor;
    factor *= said[2] === '%' ? n / 100 : n;
  }
  return 16 * factor;
}

/** Elements to which the browser's sheet gives a face of their own, so that `inherit` says something. */
const FACED = new Set([...ITALIC_TAGS, ...BOLD_TAGS, 'button', 'input', 'select', 'textarea']);

/** css-cascade-4 §7.1: the value `initial` stands for, where the converter has no word for `initial`. */
const INITIAL = { 'font-style': 'normal', 'font-weight': 'normal', 'font-size': 'medium', 'text-align': 'start', 'text-transform': 'none' };

/** `font: inherit` and the like on such an element, written out: the wire has no `inherit` for weight and slant.
 *  `unset` is the same on an inherited property (§7.3), and `initial` is its value. */
function inheritFace(written, tag, above) {
  const initial = Object.keys(INITIAL).filter((name) => /^initial$/i.test(written[name] ?? ''));
  const props = initial.length ? { ...written } : written;
  for (const name of initial) props[name] = INITIAL[name];
  if (!FACED.has(tag)) return props;
  const out = { ...props };
  for (const [name, says, tags] of [['font-style', slant, ITALIC_TAGS], ['font-weight', weight, BOLD_TAGS]]) {
    if (!/^(?:inherit|unset)$/i.test(props[name] ?? (/^(?:inherit|unset)$/i.test(props.font ?? '') ? 'inherit' : ''))) continue;
    let value = 'normal';
    for (const one of above) {
      const a = one();
      const v = stated(a.props, name, says);
      if (v !== undefined) { value = v === 'set' ? face(a.props.font, name) : v; break; }
      if (tags.has(a.tag)) { value = name === 'font-style' ? 'italic' : 'bold'; break; }
    }
    delete out[name];
    out[name] = value;
  }
  return out;
}
const face = (font, name) => (name === 'font-style' ? /italic|oblique/i : /bold(?:er)?|lighter|[1-9]00/i).exec(head(font))[0].toLowerCase();

/** @param {Array<() => {tag: string, props: Object}>} above the ancestors, nearest first */
export function resetByFontShorthand(props, tag, above) {
  const font = props.font;
  if (font === undefined || !SIZE.test(font)) return inheritFace(props, tag, above);
  // A longhand in FRONT of the shorthand lost to it (cascade-order.mjs put it there), so it is undone too.
  const names = Object.keys(props);
  const beaten = new Set(longhands('font').filter((n) => names.includes(n) && names.indexOf(n) < names.indexOf('font')));
  // `font-variant` is a shorthand itself, and `font` resets all of it (css-fonts-4 §2.7).
  if (names.includes('font-variant') && names.indexOf('font-variant') < names.indexOf('font')) beaten.add('font-variant');
  const missing = [['font-style', slant, ITALIC_TAGS], ['font-weight', weight, BOLD_TAGS]].filter(([name, says, tags]) => {
    if (says(head(font))) return false;
    if (beaten.has(name)) return true;
    if (props[name] !== undefined) return false;
    if (tags.has(tag)) return true;
    for (const one of above) {
      const a = one();
      const v = stated(a.props, name, says);
      if (v !== undefined) return !/^(?:normal|400|initial)$/i.test(v);
      if (tags.has(a.tag)) return true;
    }
    return false;
  });
  // Small capitals come from around the element like the other two; the converter writes `small-caps` when it is said.
  if (beaten.has('font-variant-caps') || beaten.has('font-variant') || (props['font-variant-caps'] === undefined && props['font-variant'] === undefined && !/small-caps/i.test(head(font))
    && above.some((one) => /small-caps/i.test([one().props['font-variant'], one().props['font-variant-caps'], one().props.font].join(' '))))) {
    missing.push(['font-variant-caps']);
  }
  if (missing.length === 0 && beaten.size === 0) return props;
  // Right behind the shorthand, so that whatever stands after it still wins.
  return Object.fromEntries(Object.entries(props).filter(([k]) => !beaten.has(k)).flatMap(([k, v]) => (k === 'font'
    ? [[k, v], ...missing.map(([name]) => [name, 'normal'])] : [[k, v]])));
}

/** The phrases that would be folded with a slant or a weight of their own (phrase-styles.mjs). */
export const FACED_PHRASES = ['b', 'strong', 'i', 'em'];

/** Does a rule for `*` take slant or weight back? `* { font: inherit }` of a reset reaches every <b> and <i>, which then
 *  need a component to carry it (wave 60). */
export const undoesFace = (props) => ['font', 'font-weight', 'font-style']
  .some((name) => /^(?:inherit|unset|initial|normal)$/i.test(String(props?.[name] ?? '').trim()));
