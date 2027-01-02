// tools/titan/body-runs.mjs — wave 57 lane L2 unit U3: loose text and inline
// elements that stand side by side in the body are one line, so they become
// one component.
//
// THE DEFECT, seen in css-text/boundary-shaping/boundary-shaping-001 to -008
// and -010: `of<span>f</span>ice` directly in the body was written as three
// top-level components, and every runtime starts a new line for each. The
// browser wraps such a run in ONE anonymous block (CSS 2.1 §9.2.1.1) and
// draws "office", ligature included.
//
// THE RULE. A run of neighbours that are all texts, inline elements or
// box-less elements becomes one unnamed block with `_runs`, the shape the
// extractor already gives `<div>of<span>f</span>ice</div>`. The text state all
// members share (the body's, baked onto each of them) moves to the block: the
// native runtimes join only members that say nothing different.
//
// An inline-block, inline-flex or inline-grid box beside a text is a member too
// (wave 59, css-display/display-contents-before-after-003: `P<div>…</div>S`).
// It is one piece whatever it holds (CSS 2.1 §9.2.2), so it moves in unread.
//
// A run that touches an inline-level neighbour this module does not model (a
// positioned box) stays as it was: the new block would end the line the
// neighbour still stands on. A line break between loose words is a member
// (wave 60): `Welcome to <a>my page</a>.<br>It has <b>two</b> lines.`

import { INHERITED, INLINE_TAGS, displayOf, fillHost, piecesOf, tidy } from './inline-pieces.mjs';
import { ROOT_TEXT_FLOW_PROPS } from './root-text-flow.mjs';
import { textEdges } from './text-edges.mjs';

/** Keys of the extractor's loose body texts (`__text`, `__text1`, …). */
const TEXT_KEY = /__text\d*$/;
const TEXT_ONLY = new Set(['id', 'properties', '_text', '_textStyles', '_lossy', '_lossyReasons', '_lang']);
/** What a loose text may state: its letters, and how the body builds its lines (wave 59, root-text-flow.mjs). */
const STATED = new Set([...INHERITED, ...ROOT_TEXT_FLOW_PROPS.filter((p) => p !== 'white-space')]);
/** Resetting only these changes no glyph, only its spacing against the next. */
const KERNING = new Set(['font-kerning', 'font-feature-settings']);

/** A form widget: an inline-block by the browser's own sheet, and a piece of the line like one (wave 60: the text
 *  after a <select> began a new line). A picture in the words is one too. */
const WIDGETS = new Set(['select', 'input', 'button', 'textarea', 'img']);
const isWidget = (c) => WIDGETS.has(c?._tag) && /^inline(-|$)/.test(displayOf(c) ?? 'inline');
const isBreak = (c) => c?._role === 'line-break' && c._tag === 'br';
/** Says nothing about the letters of the line. */
const isMute = (c) => isWidget(c) || isBreak(c);
/** A box that stands on the line as one piece. */
const isAtomic = (c) => (isWidget(c) || /^inline-(block|flex|grid)$/.test(displayOf(c) ?? '')) && !c._role?.startsWith('body')
  && !/absolute|fixed/.test(c.properties.position ?? '') && (c.properties.float ?? 'none') === 'none';

/** The box with its own text spelled out, when all it holds is generated text
 *  without a box (`display: contents`): that text is one anonymous item
 *  (css-flexbox-1 §4), and the native runtimes read it only as a text. */
function spelledOut(c) {
  const parts = ['before', 'after'].map((k) => c._pseudo?.[k]).filter(Boolean);
  const bare = (p) => p._text && Object.keys(p.properties ?? {}).every((k) => k === 'content' || k === 'display') && p.properties.display === 'contents';
  if (c._text || c.children || !parts.length || parts.length !== Object.keys(c._pseudo).length || !parts.every(bare)) return c;
  const { _pseudo, ...rest } = c;
  return { ...rest, _text: parts.map((p) => p._text).join('') };
}

/** A loose text cut at its bold and slanted words (phrase-styles.mjs), which are spans of the joined line. */
function styledPieces(c) {
  const ranges = c._textStyles?.of === c._text ? c._textStyles.ranges : [];
  const out = [];
  let at = 0;
  const plain = (end) => { if (end > at) out.push({ text: c._text.slice(at, end), bag: { ...c.properties } }); };
  for (const r of ranges) {
    plain(r.start);
    const style = { ...(r.fontWeight ? { 'font-weight': r.fontWeight } : {}), ...(r.fontStyle ? { 'font-style': r.fontStyle } : {}) };
    out.push({ text: c._text.slice(r.start, r.end), bag: { ...c.properties, ...style } });
    at = r.end;
  }
  plain(c._text.length);
  return out;
}

/** `<label>Size <select>…</select></label>`: inline, and its widget is on the line too. */
function labelPieces(id, c) {
  const kids = Object.entries(c.children ?? {});
  if (c._tag !== 'label' || !kids.some(([, k]) => isWidget(k)) || !kids.every(([key, k]) => (isWidget(k) && isAtomic(k)) || piecesOf(key, k))) return null;
  if (Object.keys(c.properties ?? {}).some((k) => !STATED.has(k))) return null;
  return [{ id, child: c }, ...(c._role === 'ws-after' ? [{ text: ' ', bag: {} }] : [])];
}

/** The pieces of one body child, or null when it is not part of a line. */
function memberPieces(id, c, allowReset) {
  if (isBreak(c)) return [{ id, child: c }];
  if (isAtomic(c)) return [{ id, child: spelledOut(c) }, ...(c._role === 'ws-after' ? [{ text: ' ', bag: {} }] : [])];
  if (!TEXT_KEY.test(id)) return piecesOf(id, c, {}, allowReset) ?? labelPieces(id, c);
  const edges = textEdges(c);
  if (!edges || !c._text?.trim() || Object.keys(c).some((k) => !TEXT_ONLY.has(k))) return null;
  if (Object.keys(c.properties).some((k) => !STATED.has(k))) return null;
  const space = (on) => (on ? [{ text: ' ', bag: {} }] : []);
  return [...space(edges.before), ...styledPieces(c), ...space(edges.after)];
}

/** Does this body child stand on a line without being a member of the run? */
function sharesLine(c) {
  if (!c) return false;                                           // the body's own edge
  if (c._role === 'line-break') return true;
  if (/absolute|fixed/.test(c.properties?.position ?? '') || (c.properties?.float ?? 'none') !== 'none') return true;
  if (/^(inline|contents)/.test(displayOf(c) ?? '')) return true;
  return !displayOf(c) && (INLINE_TAGS.has(c._tag)
    || ['img', 'input', 'button', 'select', 'textarea', 'video', 'canvas', 'svg', 'br', 'meter', 'progress', 'embed', 'object', 'iframe'].includes(c._tag));
}

/** Does this element, or anything in it, hold a visible character? */
const inked = (c) => !!c && (!!c._text?.trim() || !!c._pseudo || Object.values(c.children ?? {}).some(inked));

/** Move the text state every piece shares onto the block. A widget says nothing about it and takes nothing from it: its
 *  font and colour come from the browser's sheet or from itself. */
function liftShared(pieces) {
  const stated = pieces.filter((p) => p.text !== ' ' && !isMute(p.child)).map((p) => p.bag ?? p.child.properties ?? {});
  const shared = Object.fromEntries(Object.entries(stated[0])
    .filter(([k, v]) => STATED.has(k) && stated.every((s) => s[k] === v)));
  const rest = (props) => Object.fromEntries(Object.entries(props ?? {}).filter(([k]) => !(k in shared)));
  return { shared, pieces: pieces.map((p) => (isMute(p.child) ? p : p.child
    ? { ...p, child: { ...p.child, properties: rest(p.child.properties) } }
    : { ...p, bag: rest(p.bag) })) };
}

/** The language of a member. A loose text states none: it is the body's (wave 60: on a page with `<html lang>` no loose
 *  text was ever joined with the element beside it). */
const langOf = (id, c, body) => c._lang ?? (TEXT_KEY.test(id) ? body?._lang : undefined);

/** Lossy marks and the language of the members, for the block. */
function carried(members, body) {
  const reasons = [...new Set(members.flatMap(([id, c]) => (TEXT_KEY.test(id) || displayOf(c) === 'contents' ? c._lossyReasons ?? [] : [])))];
  return {
    ...(reasons.length ? { _lossy: true, _lossyReasons: reasons } : {}),
    ...(langOf(...members[0], body) ? { _lang: langOf(...members[0], body) } : {}),
  };
}

/** The <body> that is a box of its own and holds the page (body-layout.mjs, wave 64), or undefined. */
const heldBody = (components) => {
  const inside = (map) => Object.entries(map ?? {}).find(([id]) => id.endsWith('__body_cell'))?.[1];
  return inside(components) ?? inside(Object.entries(components ?? {}).find(([id]) => id.endsWith('__html_box'))?.[1].children);
};

/** Wrap every joinable run of the fixture's body, in place. Returns the number
 *  of blocks made, for the extraction log. */
export function wrapBodyRuns(fixture) {
  const held = heldBody(fixture.components);
  const all = Object.entries((held ? held.children : fixture.components) ?? {});
  const body = held ?? all.find(([, c]) => c._role === 'body-root')?.[1];
  // Only a body that lays out plain horizontal lines.
  const props = body?.properties ?? {};
  // One that is a box of its own may be any box with lines in it (wave 64: `body { display: inline-block }`).
  const LINED = ['block', 'flow-root', ...(held ? ['inline-block', 'list-item', 'table', 'inline-table'] : [])];
  if (!LINED.includes(props.display ?? 'block')) return 0;
  if (Object.keys(props).some((k) => /^(writing-mode|white-space|column)/.test(k))) return 0;
  // `all: initial` on a member resets the body's text state; harmless while
  // the body has none that changes a glyph.
  const allowReset = Object.keys(props).every((k) => KERNING.has(k) || !/^(font|line-height|color|letter|word|text)/.test(k));
  const parts = all.map(([id, c]) => (c === body ? null : memberPieces(id, c, allowReset)));
  // Whole lines between the breaks are drawn right as they are: a text or a row of elements each. A line that holds both
  // brings the breaks in.
  for (let i = 0; i < all.length; i += 1) {
    let end = i;
    while (end < all.length && parts[end]) end += 1;
    const mixed = all.slice(i, end).some(([id, c], n, run) => TEXT_KEY.test(id)
      && [run[n - 1], run[n + 1]].some((beside) => beside && !isBreak(beside[1]) && !TEXT_KEY.test(beside[0])));
    if (!mixed) for (let n = i; n < end; n += 1) if (isBreak(all[n][1])) parts[n] = null;
    i = end;
  }
  const out = {};
  let wrapped = 0;
  for (let i = 0; i < all.length;) {
    let end = i;
    while (end < all.length && parts[end]) end += 1;              // the run is [i, end)
    if (end === i) { out[all[i][0]] = all[i][1]; i += 1; continue; }
    const members = all.slice(i, end);
    const raw = parts.slice(i, end).flat();
    // Two texts make a line; one alone, or beside an empty element, is drawn
    // right already.
    const visible = (list) => list.filter((p) => p.text?.trim() || inked(p.child)).length;
    // A text with bold words is one text all the same: it keeps them as ranges.
    const lone = members.filter((_, n) => visible(parts[i + n])).length === 1 && members.some(([id]) => TEXT_KEY.test(id));
    const joinable = visible(raw) > 1 && !lone;
    const sameLang = new Set(members.map(([id, c]) => langOf(id, c, body))).size < 2;
    // Boxes alone already share a row on every runtime.
    const hasText = !members.some(([, c]) => isAtomic(c)) || raw.some((p) => p.text?.trim());
    if (joinable && hasText && sameLang && !sharesLine(all[i - 1]?.[1])
      // Behind a line break the next one stands on a line of its own (wave 64).
      && (isBreak(all[end - 1][1]) || !sharesLine(all[end]?.[1]))) {
      // `__line` cannot collide: the walk's own ids end in digits or `text`.
      const id = `${members[0][0]}__line`;
      const { shared, pieces } = liftShared(tidy(raw));
      // A component inside of another says its own id.
      out[id] = { ...(held ? { id } : {}), properties: shared, ...carried(members, body) };
      fillHost(id, out[id], tidy(pieces)); // the space and the text behind it say the same by now
      wrapped += 1;
    } else for (const [id, c] of members) out[id] = c;
    i = end;
  }
  if (wrapped && held) held.children = out; else if (wrapped) fixture.components = out;
  return wrapped;
}
