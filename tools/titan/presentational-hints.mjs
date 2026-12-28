// tools/titan/presentational-hints.mjs — the layout attributes of old HTML as declarations (HTML §15.3 and §15.4), wave 60.
//
// WHY. `<img width=60>`, `<td align=center bgcolor=#1f3d26>`, `<center>` and `<font>` say in attributes what CSS says in
// rules. Mail and older pages are built from them, and the reader dropped them all: pictures came out at their natural
// size, coloured boxes were gone. border=, cellpadding= and cellspacing= have their own table (htmlTablePresentationProps).
//
// They rank below every author rule (specificity 0, in front of the author's sheets), so propsForElement merges them
// first. An attribute without a rule here, or a value HTML ignores, gives nothing.

import { hiddenByBrowser, hiddenUntilFound } from './unshown-content.mjs';

const lower = (v) => String(v ?? '').trim().toLowerCase();

/** §2.4.4.4 a dimension: `60`, `60px` → `60px`, `50%` → `50%`; null when no number leads. */
export function dimension(raw, { zero = true } = {}) {
  const m = /^\s*(\d+(?:\.\d+)?)\s*(%?)/.exec(String(raw ?? ''));
  if (!m || (!zero && Number(m[1]) === 0)) return null;
  return `${Number(m[1])}${m[2] || 'px'}`;
}

/** §2.4.6 a legacy colour: a name, `#abc`, `#aabbcc` — or any other text, read as three groups of hexadecimal digits. */
export function legacyColour(raw) {
  const v = lower(raw);
  if (v === '' || v === 'transparent') return null;
  if (/^[a-z]+$/.test(v) && !/^[0-9a-f]{6}$/.test(v)) return v;
  if (/^#[0-9a-f]{3}$/.test(v)) return v;
  let d = v.slice(0, 128).replace(/^#/, '').replace(/[^0-9a-f]/g, '0');
  while (d.length === 0 || d.length % 3) d += '0';
  const n = d.length / 3;
  let parts = [0, 1, 2].map((i) => d.slice(i * n, (i + 1) * n).slice(-8));
  while (parts[0].length > 2 && parts.every((p) => p[0] === '0')) parts = parts.map((p) => p.slice(1));
  return `#${parts.map((p) => p.slice(0, 2).padStart(2, '0')).join('')}`;
}

const PRE = new Set(['pre', 'listing', 'plaintext', 'xmp']);
const TEXT_ALIGN = { left: 'left', right: 'right', center: 'center', middle: 'center', justify: 'justify' };
const ALIGN_TEXT = new Set(['div', 'p', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6', 'thead', 'tbody', 'tfoot', 'tr', 'td', 'th', 'caption']);
const ROWS = new Set(['thead', 'tbody', 'tfoot', 'tr']);
const CELLS = new Set(['td', 'th']);
const SIZED = new Set(['img', 'embed', 'iframe', 'object', 'video', 'canvas']);
const FONT_SIZE = [null, 'x-small', 'small', 'medium', 'large', 'x-large', 'xx-large', '3rem'];
const LIST_TYPE = { 1: 'decimal', a: 'lower-alpha', A: 'upper-alpha', i: 'lower-roman', I: 'upper-roman' };
const LISTS = new Set(['ul', 'ol', 'dir', 'menu']);
const BULLETS = new Set(['disc', 'circle', 'square', 'none']);

/** `align` on an ancestor moves whole boxes too, not only text (§15.3.3 "align descendants"), as far as the next table:
 *  a table takes nothing of it over (Blink's StyleAdjuster), or the letters of a centred page would all be centred. */
function sideFromAncestors(ancestors) {
  for (let i = (ancestors?.length ?? 0) - 1; i >= 0; i--) {
    const { tag, attrs = {} } = ancestors[i];
    if (/(?:^|;)\s*text-align\s*:/i.test(attrs.style ?? '')) return null;   // the author said otherwise in between
    if (tag === 'table') return null;
    if (tag === 'center') return 'center';
    if (ALIGN_TEXT.has(tag) && attrs.align !== undefined) return TEXT_ALIGN[lower(attrs.align)] ?? null;
  }
  return null;
}

/** The same for any block (legacy-centre.mjs), where the author's rules are known: `above` is nearest first. */
export function legacySide(above) {
  for (const one of above) {
    const { tag, props, attrs = {} } = one();
    const hint = tag === 'center' ? 'center' : ALIGN_TEXT.has(tag) && attrs.align !== undefined ? TEXT_ALIGN[lower(attrs.align)] : undefined;
    if (tag === 'table' || /(?:flex|grid)/i.test(props.display ?? '')) return null;   // its items are placed otherwise, a <center>'s too
    if (props['text-align'] !== undefined && props['text-align'] !== hint) return null;
    if (hint) return hint;
  }
  return null;
}

/** The nearest value of `name` on the rows above a cell; vertical-align does not inherit by itself. */
const fromRows = (ancestors, name) => {
  for (let i = (ancestors?.length ?? 0) - 1; i >= 0 && ROWS.has(ancestors[i].tag); i--) {
    if (ancestors[i].attrs?.[name] !== undefined) return ancestors[i].attrs[name];
  }
  return undefined;
};

/** Margins that put a box at one side of its container. */
const placed = (side) => ({
  'margin-left': side === 'left' ? '0' : 'auto', 'margin-right': side === 'right' ? '0' : 'auto',
});

function replacedHints(attrs, out) {
  const align = lower(attrs.align);
  if (align === 'left' || align === 'right') out.float = align;
  else if (['top', 'middle', 'bottom'].includes(align)) out['vertical-align'] = align === 'bottom' ? 'baseline' : align;
  const [h, v, b] = [dimension(attrs.hspace), dimension(attrs.vspace), dimension(attrs.border, { zero: false })];
  if (h) Object.assign(out, { 'margin-left': h, 'margin-right': h });
  if (v) Object.assign(out, { 'margin-top': v, 'margin-bottom': v });
  if (b) out.border = `${b} solid`;
}

function tableHints(tag, attrs, ancestors, out) {
  if (tag === 'table') {
    const align = lower(attrs.align);
    if (sideFromAncestors(ancestors)) out['text-align'] = 'start';
    if (align === 'left' || align === 'right') out.float = align;
    else if (align === 'center') Object.assign(out, placed('center'));
    else {
      const side = sideFromAncestors(ancestors);
      if (side === 'center' || side === 'right') Object.assign(out, placed(side));
    }
  }
  if (CELLS.has(tag)) {
    const v = lower(attrs.valign ?? fromRows(ancestors, 'valign'));
    if (['top', 'middle', 'bottom', 'baseline'].includes(v)) out['vertical-align'] = v;
    if (attrs.nowrap !== undefined) out['white-space'] = 'nowrap';
  }
}

function fontHints(attrs, out) {
  if (legacyColour(attrs.color)) out.color = legacyColour(attrs.color);
  if (attrs.face?.trim()) out['font-family'] = attrs.face.trim();
  const m = /^\s*([+-]?)(\d+)/.exec(attrs.size ?? '');
  if (m) out['font-size'] = FONT_SIZE[Math.min(7, Math.max(1, m[1] ? 3 + Number(m[1] + m[2]) : Number(m[2])))];
}

/** Elements the browser's sheet gives a background colour (§15.5). */
const FILLED = new Set(['button', 'input', 'select', 'textarea', 'mark']);

/** `background: none` on one of them takes the browser's colour away too (css-backgrounds-3 §2.10: what the shorthand
 *  leaves out is set to its initial value). The wire names the picture only, and every runtime kept its grey. */
export const clearedBackground = (tag, props) => (FILLED.has(tag) && props['background-color'] === undefined
  && /^\s*(?:none|0(?:px)?(?:\s+0(?:px)?)?|unset|initial)\s*$/i.test(props.background ?? '') ? { 'background-color': 'transparent' } : null);

/** An open <dialog> without a script (§15.3.1 and Chrome's sheet): as wide as its content, in the middle, with a border. */
const OPEN_DIALOG = { position: 'absolute', left: '0px', right: '0px', width: 'fit-content', height: 'fit-content',
  margin: 'auto', border: '3px solid', padding: '1em', 'background-color': 'white', color: 'black' };   // Canvas and CanvasText of a light page

/** The declarations the attributes of one element stand for, or null. */
export function presentationalHints(tag, attrs, ancestors = null) {
  const out = {};
  const a = attrs ?? {};
  if (tag === 'dialog') Object.assign(out, OPEN_DIALOG);   // the rest holds for a closed one too, should the author show it
  if (hiddenByBrowser(tag, a)) return { ...out, display: 'none' };
  Object.assign(out, hiddenUntilFound(a));
  const isTable = tag === 'table' || CELLS.has(tag) || ROWS.has(tag);
  if (SIZED.has(tag) || tag === 'table' || CELLS.has(tag) || tag === 'col' || (tag === 'input' && lower(a.type) === 'image')) {
    // A table or a cell of width 0 has no width at all; a picture of width 0 is invisible.
    const width = dimension(a.width, { zero: !isTable });
    const height = dimension(a.height, { zero: !isTable });
    if (width) out.width = width;
    if (height && tag !== 'col') out.height = height;
  }
  if (tag === 'tr' && dimension(a.height, { zero: false })) out.height = dimension(a.height);
  if (SIZED.has(tag) && tag !== 'canvas' && tag !== 'video') {
    // A picture made a block stands where the text would; on a line these margins are nothing.
    const side = a.align === undefined ? sideFromAncestors(ancestors) : null;
    if (side === 'center' || side === 'right') Object.assign(out, placed(side));
    replacedHints(a, out);
  }
  if (isTable || tag === 'body') {
    if (legacyColour(a.bgcolor)) out['background-color'] = legacyColour(a.bgcolor);
    if (a.background?.trim()) out['background-image'] = `url("${a.background.trim()}")`;
  }
  if (isTable) tableHints(tag, a, ancestors, out);
  if (ALIGN_TEXT.has(tag) && tag !== 'caption' && TEXT_ALIGN[lower(a.align)]) out['text-align'] = TEXT_ALIGN[lower(a.align)];
  // Two rules of the browser's sheet that only the web runtime knows: the bullets of an inner list (§15.3.7) and the
  // slanted words of an address (§15.3.4).
  if (tag === 'address') out['font-style'] = 'italic';
  if (tag === 'ul') {
    const lists = (ancestors ?? []).filter((x) => LISTS.has(x.tag)).length;
    if (lists > 0) out['list-style-type'] = lists === 1 ? 'circle' : 'square';
  }
  // The browser's own rule for preformatted text (§15.3.4), needed here because the reader folds white space.
  if (PRE.has(tag)) Object.assign(out, { 'white-space': a.wrap !== undefined ? 'pre-wrap' : 'pre', 'font-family': 'monospace' });
  if (tag === 'caption' && /^(?:top|bottom)$/.test(lower(a.align))) out['caption-side'] = lower(a.align);
  if (tag === 'center') Object.assign(out, { display: 'block', 'text-align': 'center' });
  if (tag === 'font') fontHints(a, out);
  if (tag === 'body' && legacyColour(a.text)) out.color = legacyColour(a.text);
  if (tag === 'ol' || tag === 'ul' || tag === 'li') {
    const type = LIST_TYPE[String(a.type ?? '').trim()] ?? (BULLETS.has(lower(a.type)) ? lower(a.type) : null);
    if (type) out['list-style-type'] = type;
  }
  return Object.keys(out).length > 0 ? out : null;
}

/** What the attributes of an <hr> change in the browser's own separator box (§15.3.12). */
export function ruleHints(attrs) {
  const a = attrs ?? {};
  const out = {};
  const colour = legacyColour(a.color);
  const solid = colour !== null || a.noshade !== undefined;
  if (solid) for (const side of ['top', 'right', 'bottom', 'left']) out[`border-${side}-style`] = 'solid';
  // The line's own colour is grey (§15.3.12); the pale one of the sheet is what an inset line makes of it.
  if (solid) for (const side of ['top', 'right', 'bottom', 'left']) out[`border-${side}-color`] = colour ?? 'gray';
  const size = /^\s*\+?(\d+)/.exec(a.size ?? '');
  const n = size ? Number(size[1]) : null;
  if (n === 1) out['border-bottom-width'] = '0px';
  else if (n > 1) out.height = `${n - 2}px`;
  // A solid line is not two borders of half the size, as §15.3.12 suggests: Chrome fills the box between borders of 1 px.
  if (solid && n > 2) out['background-color'] = colour ?? 'gray';
  const width = dimension(a.width);
  if (width) Object.assign(out, { width }, placed(lower(a.align) || 'center'));
  return out;
}
