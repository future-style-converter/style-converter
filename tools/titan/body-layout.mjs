// tools/titan/body-layout.mjs — a <body> (or <html>) that lays its content out itself is a box of its own (wave 64).
//
// WHY. The reader folds <html> and <body> into one EMPTY `body-root` and writes the content of the page beside it. Colour,
// padding, px margins and a px width of the body reach the content through the canvases; its layout cannot: the blocks of
// `body { display: flex }` are no children of a flex box, so they stood below each other on all three platforms, and
// `body { max-width: 60ch; margin: 0 auto }`, the usual way to centre a page, stood at the left. Such a page gets the
// shape body-box.mjs has: the body-root is the canvas, and the body is a box behind it that HOLDS the content. Every
// runtime lays that box out like any other, so nothing new is asked of them.
//
// A height in per cent counts from the element around it. On <html> that is the screen (CSS 2.1 §10.5: the initial
// containing block), which no component of the document stands for, so the chain is written out in `vh` here.
//
// A line that the page itself holds (two buttons side by side, a label before its field) is a line of that box too:
// beside the body-root every block of the page is a component of its own, and the phones put each on a line of its own.
//
// WHAT STAYS IN ONE PIECE: every page whose body only says what the canvases already do. Wave 30 measured what nesting
// all pages costs; the trigger names the declarations that need a box.

/** Every display that arranges children, or that makes the box as wide as its content. */
const ARRANGES = /^(?:inline-|inline |block )?(?:flex|grid|block|table)$|^(?:flex|grid) (?:block|inline)$|^flow-root$/i;
/** What cannot be a box around the content: no box at all, or a part of a table (table-root-cell.mjs). */
const NO_BOX = /^(?:none|contents|table-.*)$/i;
const PLAIN = /^(?:block|flow-root)$/i;
const NO_LIMIT = /^(?:none|auto|0(?:px)?|initial|unset|revert|revert-layer)$/i;
const WHOLE = /^100%$/;
/** A height that the screen decides. */
const OF_SCREEN = /\d(?:[sld]?v(?:h|w|min|max|b|i))\b/i;
/** What a canvas can read: a length that is px (or rem, which the page's root has settled). */
const PX = /^-?(?:\d+\.?\d*|\.\d+)(?:px|rem|pt|pc|in|cm|mm|q)$|^-?0$/i;
const SIDES = ['top', 'right', 'bottom', 'left'];
const BACKGROUND = /^background(?:-|$)/;
const PICTURE = /(?:url|gradient|image(?:-set)?|element)\(/i;
/** These act on a box together with what is in it. */
const WITH_CONTENT = {
  position: /^(?:relative|absolute|fixed|sticky)$/i, float: /^(?:left|right|inline-start|inline-end)$/i,
  transform: /\(/, rotate: /\d/, scale: /\d/, translate: /\d/, filter: /\(/, opacity: /^(?:0?\.\d+|0|\d?\d(?:\.\d+)?%)$/,
  columns: /\d/, 'column-count': /\d/, 'column-width': /\d/,
};
const HEIGHTS = ['height', 'block-size', 'min-height', 'min-block-size', 'max-height', 'max-block-size'];

const pictured = (bag) => Object.entries(bag).some(([k, v]) => BACKGROUND.test(k) && PICTURE.test(String(v)));

const said = (bag, name) => String(bag?.[name] ?? '').trim();

/** The four sides of `margin` or `padding` as written, '0' where nothing is said. */
function sides(bag, box) {
  const out = ['0', '0', '0', '0'];
  for (const [name, value] of Object.entries(bag)) {
    // `calc(1px + 2px)` is one value: its spaces stand inside brackets.
    const v = String(value).trim().split(/\s+(?![^(]*\))/);
    if (name === box) SIDES.forEach((_, i) => { out[i] = v[i] ?? v[i - 2] ?? v[0]; });
    else if (name === `${box}-inline`) { out[3] = v[0]; out[1] = v[1] ?? v[0]; }
    else if (name === `${box}-block`) { out[0] = v[0]; out[2] = v[1] ?? v[0]; }
    else if (name === `${box}-inline-start`) [out[3]] = v;
    else if (name === `${box}-inline-end`) [out[1]] = v;
    else if (name === `${box}-block-start`) [out[0]] = v;
    else if (name === `${box}-block-end`) [out[2]] = v;
    else if (SIDES.includes(name.slice(box.length + 1)) && name.startsWith(`${box}-`)) [out[SIDES.indexOf(name.slice(box.length + 1))]] = v;
  }
  return out;
}

/** Does a box with these declarations arrange or size its content in a way the canvases do not know? `rtl`: the
 *  direction around it, which says on which side an automatic margin moves a box (CSS 2.1 §10.3.3). `holds`: it holds
 *  its content already (body-border-slot.mjs), and then its own lengths are read by the box itself. */
export function needsItsOwnBox(bag, rtl = false, holds = false) {
  const display = said(bag, 'display');
  if (display && ARRANGES.test(display) && !PLAIN.test(display)) return true;
  for (const [name, asks] of Object.entries(WITH_CONTENT)) if (asks.test(said(bag, name))) return true;
  for (const name of ['max-width', 'max-inline-size', 'min-inline-size', 'min-width']) if (said(bag, name) && !NO_LIMIT.test(said(bag, name)) && !WHOLE.test(said(bag, name))) return true;
  const margin = sides(bag, 'margin');
  const padding = sides(bag, 'padding');
  const given = said(bag, 'width') || said(bag, 'inline-size');
  // All of the width, with nothing beside it, is what every block has.
  const width = NO_LIMIT.test(given) || (WHOLE.test(given) && [margin[1], margin[3], padding[1], padding[3]].every((v) => NO_LIMIT.test(v))) ? '' : given;
  if (width && !PX.test(width)) return true;
  // An automatic margin moves a box with a width; on the far side alone it moves nothing.
  if (width && /^auto$/i.test(margin[rtl ? 1 : 3])) return true;
  return !holds && [...margin, ...padding].some((v) => !PX.test(v) && !NO_LIMIT.test(v));
}

/** Does this `text-align` put a line anywhere but at its start? */
const movesLines = (align, rtl) => (rtl ? /^(?:center|left|end)$/i : /^(?:center|right|end)$/i).test(String(align ?? '').trim());

/** The generated boxes of an element that really stand on the page (css-content-3 §2: none without `content`). */
export const generates = (pseudo) => Object.fromEntries(Object.entries(pseudo ?? {})
  .filter(([name, bag]) => /^(?:before|after)$/.test(name) && !/^(?:|none|normal|initial|unset|revert|revert-layer)$/i.test(said(bag, 'content'))));
const some = (o) => Object.keys(o).length > 0;

const CONTROLS = new Set(['button', 'input', 'select', 'textarea', 'meter', 'progress']);
/** The reader's ids of texts that stand directly in the page. */
const LOOSE_TEXT = /__text\d*$/;
const INLINE = new Set(['a', 'abbr', 'b', 'cite', 'code', 'em', 'i', 'img', 'kbd', 'label', 'mark', 'q', 's', 'small', 'span', 'strong', 'sub', 'sup', 'u']);

/** Do two of these blocks of the page need a line, and is one of them a box (CSS 2.1 §9.2.2, `inline-block` and
 *  controls)? Two texts side by side are one text already. Floats on both sides share one as well (§9.5), and under
 *  `rtl` a block with a width stands at the far side of the box around it (§10.3.3), which has to be there.
 *  `top`: the components beside the body-root, in page order. `align`: the `text-align` of the page; it moves every
 *  piece of a line that does not stand at the start of it, also a box or a link alone on its line (css-text-3 §7.1).
 *  An `<input type="hidden">` is no box (HTML §15.3.1). */
export function sharesALine(top, rtl = false, align = '') {
  const shown = top.filter(([, c]) => !/^hidden$/i.test(String(c._attrs?.type ?? '')) && !/^(?:absolute|fixed)$/i.test(said(c.properties, 'position')) && !/^none$/i.test(said(c.properties, 'display')));
  const floats = (c) => /^(?:left|right|inline-start|inline-end)$/i.test(said(c.properties, 'float'));
  const box = ([, c]) => !floats(c) && (/^inline[- ](?:block|flex|grid)$/i.test(said(c.properties, 'display')) || (CONTROLS.has(c._tag) && !said(c.properties, 'display')));
  // Loose text is known by its id: a <div> has no tag name here either.
  const inline = ([id, c]) => !floats(c) && (box([id, c]) || /^inline$/i.test(said(c.properties, 'display')) || ((LOOSE_TEXT.test(id) || INLINE.has(c._tag)) && !said(c.properties, 'display')));
  const at = (side) => shown.some(([, c]) => side.test(said(c.properties, 'float')));
  if (movesLines(align, rtl) && shown.some(([id, c]) => inline([id, c]) && !LOOSE_TEXT.test(id))) return true;
  if (at(/^(?:left|inline-start)$/i) && at(/^(?:right|inline-end)$/i)) return true;
  if (rtl && shown.some((e) => !floats(e[1]) && !inline(e) && PX.test(said(e[1].properties, 'width')))) return true;
  // A box alone on its line: its margin belongs to the line and does not merge with the next block's (§8.3.1).
  const apart = ([, c]) => ['margin', 'margin-top', 'margin-bottom', 'margin-block', 'margin-block-start', 'margin-block-end']
    .some((side) => /[1-9]/.test(said(c.properties, side).split(/\s+/)[0] ?? ''));
  if (shown.length > 1 && shown.some((e) => box(e) && apart(e))) return true;
  return shown.some((e, i) => box(e) && ((shown[i - 1] && inline(shown[i - 1])) || (shown[i + 1] && inline(shown[i + 1]))));
}

/** One height of <html> or <body> with its per cent written out, or undefined when it counts from a box whose own height
 *  is its content's: then it is `auto` (CSS 2.1 §10.5), and a limit in per cent is none. `above`: the height around it.
 *  A height in another word (`fit-content`) is the content's too. */
function settled(value, above) {
  if (/^[a-z-]+$/i.test(above ?? '')) above = undefined;
  const m = /^(\d+\.?\d*|\.\d+)%$/.exec(value);
  if (!m) return /^(?:auto|none|initial|unset|revert|revert-layer|0|0px)$/i.test(value) ? undefined : value;
  const of = above === undefined ? null : /^(\d+\.?\d*|\.\d+)([a-z]+)$/i.exec(above);
  if (of) return `${+(Number(m[1]) / 100 * Number(of[1])).toFixed(4)}${of[2]}`;
  return above === undefined ? undefined : `calc(${above} * ${Number(m[1]) / 100})`;
}

/** The bag with its heights settled; `height` is what its children count from. */
function withHeights(bag, above) {
  const out = { ...bag };
  for (const name of HEIGHTS) {
    if (out[name] === undefined) continue;
    const v = settled(said(out, name), above);
    if (v === undefined) delete out[name]; else out[name] = v;
  }
  return { bag: out, height: out.height ?? out['block-size'] };
}

/**
 * @param {{scopes?: {html: Object, body: Object, star: Object}}} root propsForBodyRoot's answer after settleRootScopes
 * @param {(bag: Object) => boolean} paints does this bag paint a background?
 * @param {boolean} holds a visible border makes the body-root hold the content already
 * @param {boolean} lines the page holds a line of boxes itself (sharesALine)
 * @param {{html?: Object, body?: Object}} pseudo the generated boxes of each of the two: the first and the last thing
 *   IN their element (css-pseudo-4 §4.1), which the canvases have no place for beside the page's blocks
 * @returns {{canvas: Object, html: Object | null, body: Object} | null} the canvas, a box for <html> when that one
 *   arranges the page too, and the box for <body>; null for every page the one body-root says enough about
 */
export function layoutBody(root, paints, holds = false, lines = false, pseudo = {}) {
  const { html, body, star } = root.scopes ?? {};
  if (!html || !body) return null;
  if (NO_BOX.test(said(body, 'display')) || NO_BOX.test(said(html, 'display')) || /table/i.test(said(html, 'display'))) return null;
  const rtl = /^rtl$/i.test(said(html, 'direction'));
  const outer = withHeights(html, '100vh');
  const inner = withHeights({ ...star, ...body }, outer.height);
  // A height the screen decides: the content counts from it, and a flex or grid item in the page may fill it.
  const tall = !holds && [inner.bag.height, inner.bag['block-size']].some((h) => h !== undefined && OF_SCREEN.test(h))
    // `min-height: 100%`: no canvas knows what it counts from.
    || ['min-height', 'min-block-size'].some((name) => /%$/.test(said(body, name)) && OF_SCREEN.test(said(inner.bag, name)));
  const htmlToo = needsItsOwnBox(html, rtl) || some(generates(pseudo.html))
    // And it is as high as <html>, so a height of <html> has to be there: `html { height: 100% }` under a gradient.
    || (pictured(paints(html) ? html : body) && HEIGHTS.slice(0, 4).some((name) => OF_SCREEN.test(said(outer.bag, name))))
    // A body that stands in a line goes where the line goes.
    || (/^inline/i.test(said(body, 'display')) && movesLines(said(html, 'text-align'), rtl));
  // The background of the page counts from <html>, whichever of the two it is written on (css-backgrounds-3 §2.11.2),
  // and that box holds the margins of <body>: they must not move the picture, and on the canvas they would.
  const pushed = !holds && pictured(paints(html) ? html : body)
    && sides(inner.bag, 'margin').some((v) => !NO_LIMIT.test(v));
  if (!htmlToo && !tall && !pushed && !some(generates(pseudo.body)) && !(lines && !holds) && !needsItsOwnBox(inner.bag, rtl, holds)) return null;

  const canvas = { ...html };
  const box = inner.bag;
  // The canvas takes the background of <body> when <html> has none (css-backgrounds-3 §2.11.2), and of the two the
  // `overflow` of the page (css-overflow-3 §3.3): the box it came from has neither.
  if (!paints(html) && !/\S/.test(said(body, 'contain').replace(/^none$/i, ''))) {
    for (const k of Object.keys(box).filter((name) => BACKGROUND.test(name))) { canvas[k] = box[k]; delete box[k]; }
  }
  if (!Object.keys(html).some((k) => /^overflow/.test(k) && !/^visible$/i.test(said(html, k)))) {
    for (const k of Object.keys(box).filter((name) => /^overflow(?:-[xy])?$/.test(name))) { canvas[k] = box[k]; delete box[k]; }
  }
  // What <html> says about its own size and place is the business of its box; the canvas is the screen.
  // A plain width of <html> needs the box as well, now that <body> is one: it counts from that width. `auto` and `100%` are the screen.
  const narrow = ['width', 'inline-size'].some((name) => said(html, name) && !NO_LIMIT.test(said(html, name)) && !WHOLE.test(said(html, name)));
  const around = htmlToo || narrow ? outer.bag : null;
  for (const k of Object.keys(canvas)) {
    if (HEIGHTS.includes(k) || /^(?:display|float|position|(?:min-|max-)?(?:width|inline-size))$/.test(k)
      || (around && !BACKGROUND.test(k) && !/^overflow/.test(k) && around[k] !== undefined && /^(?:margin|padding|border|columns?|transform|rotate|scale|translate|filter|opacity|gap|row-gap|flex|grid|align|justify|place)/.test(k))) delete canvas[k];
  }
  if (around) for (const k of Object.keys(around)) if (BACKGROUND.test(k) || /^overflow/.test(k)) delete around[k];
  return { canvas, html: around, body: box };
}
