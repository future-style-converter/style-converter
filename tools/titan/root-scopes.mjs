// tools/titan/root-scopes.mjs — <html> and <body> say the same thing by different names (wave 63).
//
// WHY. The reader keeps ONE bag for the two elements, and hands the inherited part of it to the boxes of the page. A name
// both declare was decided (propsForBodyRoot), two names for one longhand were not: of `html { font-size: 16px }
// body { font: .875rem/1.25rem Arial }` the longhand of <html> was handed on, because the bag no longer tells whose it is,
// and the whole page was written in 16px. The same bag decided by order of appearance alone, where the cascade asks for
// importance and specificity first. Here each element answers for itself, then <body> counts from <html>:
//  - inherited: what <body> declares, else what <html> declares (css-cascade-5 §7.2). `font` sets every longhand it leaves
//    out to its initial value (css-fonts-4 §2.7), so what stood before it is gone;
//  - the background of the canvas is the root's if it has one, else the body's (css-backgrounds-3 §2.11.2);
//  - margin and padding of <html> stand around those of <body>, they are two boxes (CSS 2.1 §8.1);
//  - everything else is the body's.
// A bag in which nothing stands wrongly keeps its keys, its order and its values.

import { inheritedFromRoot } from './root-text-flow.mjs';
import { byStrength, longhands, overlap } from './cascade-order.mjs';
import { paints } from './body-box.mjs';

const CANVAS = /^background(?:-|$)/;
/** On <body> these ask <html>; `revert` finds no font in the browser's sheet for <body> and does the same. */
const FROM_ABOVE = /^(?:inherit|unset|revert|revert-layer)$/i;
const FONT = new Set(['font', 'font-variant', ...longhands('font'), ...longhands('font-variant')]);
const FONT_COVERS = { font: FONT, 'font-variant': new Set(['font-variant', ...longhands('font-variant')]) };
const SIDES = ['top', 'right', 'bottom', 'left'];

/** One element's bag with the winners of its own cascade, the stronger of two names last. A name the cascade does not
 *  know (an attribute of <body> read as a declaration) is the weakest. */
function trueBag(bag, own) {
  const place = Object.keys(own);
  const out = {};
  for (const k of byStrength(Object.keys(bag), (a, b) => place.indexOf(a) > place.indexOf(b))) out[k] = own[k] ?? bag[k];
  return out;
}

/** `word-wrap` is the older name of `overflow-wrap` (css-text-3 §5.5): one name, so that the later one counts. */
function oneWrapName(bag) {
  if (bag['word-wrap'] === undefined) return bag;
  const wins = Object.keys(bag).filter((k) => /^(?:word|overflow)-wrap$/.test(k)).pop();
  return Object.fromEntries(Object.entries(bag).filter(([k]) => !/^(?:word|overflow)-wrap$/.test(k) || k === wins)
    .map(([k, v]) => (k === wins ? ['overflow-wrap', v] : [k, v])));
}

/** The font declarations in force: those of <html>, then those of <body>, each taking back what it covers. */
function fontInForce({ html, body }, isFont) {
  let list = [];
  for (const [scope, bag] of [['html', html], ['body', body]]) {
    for (const [name, value] of Object.entries(bag).filter(([k]) => FONT.has(k))) {
      const covers = FONT_COVERS[name] ?? new Set([name]);
      const asks = FROM_ABOVE.test(value);
      if (asks && scope === 'body') { list = list.filter((e) => e.scope === 'html' || !covers.has(e.name)); continue; }
      // A `font` nobody can read (an invalid one, a var() without a value) resets nothing.
      const whole = asks || /^initial$/i.test(value);
      if (name !== 'font' || whole || isFont(value)) list = list.filter((e) => !covers.has(e.name));
      if (name !== 'font' || !whole) list.push({ scope, name, value });
    }
  }
  return list;
}

/** `props` with the font declarations of `list`; those that stay keep their place, unless the order is another one. */
function withFonts(props, list) {
  const wanted = list.map((e) => e.name);
  const kept = Object.keys(props).filter((k) => wanted.includes(k));
  const straight = kept.length === wanted.length && kept.every((k, i) => k === wanted[i]);
  const value = Object.fromEntries(list.map((e) => [e.name, e.value]));
  const last = Object.keys(props).filter((k) => FONT.has(k)).pop();
  return Object.fromEntries(Object.entries(props).flatMap(([k, v]) => {
    if (!FONT.has(k)) return [[k, v]];
    if (straight) return wanted.includes(k) ? [[k, value[k]]] : [];
    return k === last ? list.map((e) => [e.name, e.value]) : [];
  }));
}

const px = (token) => { const m = /^(-?(?:\d+\.?\d*|\.\d+))(px|rem)?$/i.exec(token); return m && (m[2] || Number(m[1]) === 0) ? Number(m[1]) * (/rem/i.test(m[2]) ? 16 : 1) : NaN; };

/** The four sides of `margin` or `padding` in px, 0 where none is declared; NaN for what only the browser can tell. */
function sides(bag, box) {
  const out = [0, 0, 0, 0];
  for (const [name, value] of Object.entries(bag).filter(([k]) => overlap(k, box))) {
    const v = String(value).trim().split(/\s+/).map(px);
    if (name === box) SIDES.forEach((_, i) => { out[i] = v[i] ?? v[i - 2] ?? v[0]; });
    else if (SIDES.includes(name.slice(box.length + 1))) out[SIDES.indexOf(name.slice(box.length + 1))] = v[0];
    else return [NaN, NaN, NaN, NaN];                                   // a flow-relative name
  }
  return out;
}

/** <html>'s margin and padding, where <body> declares one of the two as well, on the one box that is left. They become
 *  padding, which no margin of a paragraph collapses with (CSS 2.1 §8.3.1: the root's never do); on a body that is a box
 *  of its own (`boxed`: it has a height or a border) margin, which lies outside of it. What `*` says is left as it was. */
function withBothBoxes(props, { html, body, star }, boxed) {
  const frame = (bag) => Object.keys(bag).some((k) => overlap(k, 'margin') || overlap(k, 'padding'));
  const outer = Object.fromEntries(Object.entries(html).filter(([k, v]) => star[k] !== v));
  if (!frame(outer) || !frame(body)) return props;
  const [m, p] = [sides(outer, 'margin'), sides(outer, 'padding')];
  const around = SIDES.map((_, i) => m[i] + p[i]);
  const own = { margin: sides({ ...star, ...body }, 'margin'), padding: sides({ ...star, ...body }, 'padding') };
  if (around.every((v) => v === 0) || [...around, ...own.margin, ...own.padding].some(Number.isNaN)) return props;
  own[boxed ? 'margin' : 'padding'] = SIDES.map((_, i) => around[i] + own[boxed ? 'margin' : 'padding'][i]);
  // A negative margin of <html> larger than the padding: no padding can say that (CSS 2.1 §8.4 allows none below 0).
  if (own.padding.some((v) => v < 0)) return props;
  const rest = Object.entries(props).filter(([k]) => !overlap(k, 'margin') && !overlap(k, 'padding'));
  return Object.fromEntries([...rest, ...Object.entries(own).map(([box, v]) => [box, v.map((n) => `${+n.toFixed(4)}px`).join(' ')])]);
}

/**
 * Settles propsForBodyRoot's answer: `root.props`, `root.scopes` and `root.bodyDisplay` are written anew.
 *
 * @param {{props: Object, scopes: {html: Object, body: Object, star: Object}, bodyDisplay?: string}} root
 * @param {{html: Object, body: Object}} own the cascade of each element, from propsForElement
 * @param {(font: string) => boolean} isFont is this a `font` value with a size and a family, or the name of a system font?
 * @param {(props: Object) => boolean} isBoxed does a body with these declarations hold its content as a box?
 */
export function settleRootScopes(root, own, isFont, isBoxed) {
  const scopes = { ...root.scopes, html: oneWrapName(trueBag(root.scopes.html, own.html)), body: oneWrapName(trueBag(root.scopes.body, own.body)) };
  const { html, body } = scopes;
  // Wave 64: `html { line-height: 150% }` is counted from the font size of <html>, whatever that of <body> is.
  // What `*` says is <body>'s own as well, and counted from its size.
  for (const k of ['line-height', 'letter-spacing', 'word-spacing']) if (html[k] !== undefined && scopes.star?.[k] === undefined) html[k] = inheritedFromRoot(k, html[k], html);
  const canvasIsRoots = paints(html);
  /** Whose declaration of `k` counts, and what beats what: the one that stands last where the two overlap. */
  const owner = (k) => {
    if (html[k] === undefined || body[k] === undefined) return html[k] === undefined ? 'body' : 'html';
    return (CANVAS.test(k) ? canvasIsRoots : /^inherit$/i.test(body[k])) ? 'html' : 'body';
  };
  const rank = (k) => [Number((owner(k) === 'body') !== (CANVAS.test(k) && canvasIsRoots)), Object.keys(scopes[owner(k)]).indexOf(k)];
  const stronger = (a, b) => { const [p, q] = [rank(a), rank(b)]; return p[0] > q[0] || (p[0] === q[0] && p[1] > q[1]); };
  const merged = oneWrapName(root.props);
  const props = {};
  for (const k of byStrength(Object.keys(merged), stronger)) props[k] = scopes[owner(k)][k] ?? merged[k];
  root.props = withBothBoxes(withFonts(props, fontInForce(scopes, isFont)), scopes, isBoxed(props));
  root.scopes = scopes;
  root.bodyDisplay = body.display;
}
