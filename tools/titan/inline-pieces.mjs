// tools/titan/inline-pieces.mjs — wave 57 lane L2: the content of a line as a
// list of pieces, and back again.
//
// Shared by contents-texts.mjs (unit U4) and body-runs.mjs (unit U3). Both
// find neighbours that stand on one line but are separate components; this
// module takes them apart into pieces — `{ text, bag }`, a text with the text
// state it carries, or `{ id, child }`, an inline element that stays — and
// writes the pieces into one component. A member it does not fully understand
// is refused (null), never approximated.

import { textEdges } from './text-edges.mjs';

/** Text properties a piece may carry from the element it came from. */
export const INHERITED = new Set([
  'color', 'font-family', 'font-size', 'font-weight', 'font-style', 'font-stretch',
  'font-kerning', 'font-feature-settings', 'line-height', 'letter-spacing', 'word-spacing',
]);
/** Box properties: no box, no effect (css-display-3 §2.5). */
const BOX = /^(display|position|box-sizing|vertical-align|(min-|max-)?(width|height)|(margin|padding|border|background|outline|overflow)(-.*)?)$/;
/** Elements that are inline text by default and paint nothing of their own. */
export const INLINE_TAGS = new Set(['a', 'abbr', 'b', 'bdi', 'bdo', 'cite', 'code', 'data', 'dfn', 'em', 'i',
  'kbd', 'label', 'mark', 'q', 's', 'samp', 'small', 'span', 'strong', 'sub', 'sup', 'time', 'u', 'var',
  'del', 'ins', 'font', 'big', 'tt', 'strike', 'acronym']); // wave 60: the last seven
/** Boxes whose children are items or parts, not lines of text. */
export const NO_LINE_TAGS = new Set(['table', 'thead', 'tbody', 'tfoot', 'tr', 'colgroup', 'select', 'fieldset',
  'details', 'svg', 'math', 'ruby']);
/** Elements whose content is not plain text even without their box. */
const OPAQUE_TAGS = new Set(['select', 'svg', 'math', 'ruby', 'img', 'input', 'textarea', 'button', 'br',
  'video', 'canvas', 'iframe', 'object', 'embed', 'meter', 'progress']);
/** What an element that is only a wrapper may consist of. */
const PLAIN_KEYS = new Set(['id', 'properties', '_text', '_runs', 'children', '_pseudo', '_tag', '_role',
  '_lossy', '_lossyReasons']);

export const displayOf = (c) => c.properties?.display;
export const isContents = (c) => displayOf(c) === 'contents' && c._role !== 'body-root' && c._role !== 'line-break';
const SPACE = { text: ' ', bag: {} };
/** A box-less element whose whole content is white space: that space stands on
 *  the line around it (css-display-3 §2.5), though the component is empty. */
export const isOnlySpace = (c) => isContents(c) && !c._text && !c.children && !!textEdges(c)?.before && !!textEdges(c).after;

/** The inherited part of `properties`, or null when something in it is
 *  neither inherited text state nor a property of the missing box. */
function textBag(properties, allowReset) {
  const bag = {};
  for (const [name, value] of Object.entries(properties ?? {})) {
    if (INHERITED.has(name)) bag[name] = value;
    // `all: initial` resets the text state too; the caller knows whether
    // there is any to reset.
    else if (!BOX.test(name) && !(name === 'all' && value === 'initial' && allowReset)) return null;
  }
  return bag;
}

/** `outer` seen through an element with `inner`; null when the two sizes would
 *  have to be multiplied (an em size inside another size). */
function through(outer, inner) {
  if (outer['font-size'] && /em|%|er$/.test(inner['font-size'] ?? '')) return null;
  return { ...outer, ...inner };
}

/** The pieces of one generated box: none, one text, or null (refused). */
function pseudoPieces(pseudo, bag, allowReset) {
  if (!pseudo?._text) return [];                                  // nothing generated
  const { content, ...rest } = pseudo.properties ?? {};
  // A pseudo-element WITH a box may only carry text state.
  if (rest.display !== 'contents' && Object.keys(rest).some((k) => !INHERITED.has(k))) return null;
  const own = textBag(rest, allowReset);
  const used = own && through(bag, own);
  return used && [{ text: pseudo._text, bag: used }];
}

/** The computed values an inline element starts from; the live-page pass
 *  writes them down for every element. */
const START = { position: 'static', display: 'inline', 'box-sizing': 'content-box', width: 'auto', height: 'auto',
  'background-color': 'rgba(0, 0, 0, 0)', 'overflow-x': 'visible', 'overflow-y': 'visible', 'vertical-align': 'baseline' };
const START_SIDE = [[/^(margin|padding)-/, '0px'], [/^border-.*-width$/, '0px'], [/^border-.*-style$/, 'none']];

/** `properties` of an inline element without the box declarations that only
 *  restate where it starts (`padding: initial`, `margin-top: 0px`). A family
 *  with any other declaration is kept whole. */
function withoutStartValues(properties) {
  const props = properties ?? {};
  const names = Object.keys(props);
  const family = (k) => (/^(margin|padding|border|background)/.exec(k) ?? [k])[0];
  const restates = (k) => ['initial', 'unset', START[k]].includes(props[k])
    || START_SIDE.some(([re, v]) => re.test(k) && props[k] === v)
    // Without a line there is nothing to colour; the line itself is judged above.
    || (/^border-.*-color$/.test(k) && props[k.replace('color', 'style')] === 'none');
  const kept = new Set(names.filter((k) => !restates(k)).map(family));
  return Object.fromEntries(names.filter((k) => !BOX.test(k) || kept.has(family(k))).map((k) => [k, props[k]]));
}

/** Is this element only text with a text state — nothing but its letters? */
const isBareText = (c, props) => c._tag === 'span' && !!c._text && !c.children && !c._runs
  && Object.keys(c).every((k) => PLAIN_KEYS.has(k) && k !== '_pseudo') && Object.keys(props).every((k) => INHERITED.has(k));

/** The entries of a component in reading order, or null when text and
 *  children are both there without an order between them. */
export function entriesOf(c) {
  const kids = Object.entries(c.children ?? {});
  if (c._runs) return c._runs.map((r) => (r.child ? [r.child, c.children?.[r.child]] : r.text));
  if (c._text && kids.length) return null;
  return [...(c._text ? [c._text] : []), ...kids];
}

/**
 * The pieces of one member of a line: `{ text, bag }` or `{ id, child }`.
 * Null = this member cannot be part of a joined line.
 */
export function piecesOf(id, c, bag = {}, allowReset = false) {
  if (!c) return null;
  const space = c._role === 'ws-after' ? [SPACE] : [];            // white space followed it
  if (!isContents(c)) {
    // An inline element stays itself, with the text state of the wrappers
    // it leaves (its own declarations win).
    const display = displayOf(c);
    if (!INLINE_TAGS.has(c._tag) || (display && display !== 'inline')) return null;
    if (/absolute|fixed/.test(c.properties?.position ?? '') || (c.properties?.float ?? 'none') !== 'none') return null;
    const props = withoutStartValues(c.properties);
    if (Object.keys(bag).length && (props.font || props.all)) return null;
    const own = Object.fromEntries(Object.entries(props).filter(([k]) => INHERITED.has(k)));
    const used = through(bag, own);
    if (!used) return null;
    if (isBareText(c, props)) return [{ text: c._text, bag: used }, ...space];
    // Its own content must be inline as well: a block inside breaks the line.
    const inside = entriesOf(c)?.every((e) => typeof e === 'string' || piecesOf(e[0], e[1]));
    return inside ? [{ id, child: { ...c, properties: { ...bag, ...props } } }, ...space] : null;
  }
  if (Object.keys(c).some((k) => !PLAIN_KEYS.has(k)) || OPAQUE_TAGS.has(c._tag)) return null;
  if (Object.keys(c._pseudo ?? {}).some((k) => k !== 'before' && k !== 'after')) return null;
  const own = textBag(c.properties, allowReset);
  const used = own && through(bag, own);
  const entries = entriesOf(c);
  if (!used || !entries) return null;
  const parts = [
    pseudoPieces(c._pseudo?.before, used, allowReset),
    ...(isOnlySpace(c) ? [[SPACE]] : []),
    ...entries.map((e) => (typeof e === 'string' ? [{ text: e, bag: used }] : piecesOf(e[0], e[1], used, allowReset))),
    pseudoPieces(c._pseudo?.after, used, allowReset),
    space,
  ];
  return parts.includes(null) ? null : parts.flat();
}

/** Neighbouring texts in the same state are one text; white space collapses
 *  over the joints (css-text-3 §4.1.1) and falls at both ends. */
export function tidy(pieces) {
  const out = [];
  for (const p of pieces) {
    const last = out.at(-1);
    let text = p.text;
    if (text !== undefined && (!last || last.text?.endsWith(' '))) text = text.replace(/^ +/, '');
    if (text === '') continue;
    // A bare space takes the state of the text before it.
    const joins = last?.text !== undefined && text !== undefined
      && (text === ' ' || JSON.stringify(last.bag) === JSON.stringify(p.bag));
    if (joins) last.text += text;
    else out.push(text === undefined ? p : { text, bag: p.bag });
  }
  const last = out.at(-1);
  if (last?.text !== undefined) last.text = last.text.replace(/ +$/, '');
  return out.filter((p) => p.text !== '');
}

/** Write `pieces` as the content of `host`. */
export function fillHost(hostId, host, pieces) {
  // Without a text of its own the box could carry no `_runs`, and the native
  // runtimes join a line only from those. So the first text state becomes the
  // box's own, where the box paints nothing else with it and every other piece
  // says itself what it would now inherit.
  const first = pieces.find((p) => p.text !== undefined);
  const states = (p) => p.bag ?? p.child.properties;
  if (first && pieces.every((p) => p === first || Object.keys(first.bag).every((k) => k in states(p)))
      && pieces.every((p) => p.text === undefined || Object.keys(p.bag).length) && !host._pseudo
      && Object.keys(host.properties ?? {}).every((k) => INHERITED.has(k) || k === 'display')) {
    const props = through(host.properties ?? {}, first.bag);
    if (props) { host.properties = props; first.bag = {}; }
  }
  const runs = [];
  const children = {};
  pieces.forEach((p, n) => {
    if (p.text !== undefined && !Object.keys(p.bag).length) { runs.push({ text: p.text }); return; }
    // `__join` cannot collide: the walk's own ids end in digits.
    const id = p.id ?? `${hostId}__join${n}`;
    children[id] = p.child ?? { id, properties: { ...p.bag }, _text: p.text, _tag: 'span' };
    children[id].id = id;
    runs.push({ child: id });
  });
  delete host._runs; delete host._text; delete host.children;
  const own = runs.filter((r) => r.text !== undefined).map((r) => r.text).join('');
  if (own) host._text = own;
  if (Object.keys(children).length) host.children = children;
  // Runs exist only beside a text (dropStaleRuns states the invariant).
  if (own && host.children) host._runs = runs;
}
