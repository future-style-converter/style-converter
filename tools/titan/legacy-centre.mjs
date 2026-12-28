// tools/titan/legacy-centre.mjs — `<center>` and `align=center` move whole boxes, not only text (wave 60).
//
// WHY. HTML §15.3.3 calls it "align descendants"; Chrome's sheet writes `text-align: -webkit-center`, and a block with a
// width stands in the middle of such a parent (Blink: a line offset for blocks whose margins are not `auto`). Old pages
// and mail put their whole wrapper there, and it stood at the left. The wire has no such value, so the box gets the
// margins that put it in the same place. Tables and pictures are handled with the other attributes
// (presentational-hints.mjs); this one has to see the finished declarations, because `margin: 0 0 12px` does not stop it.

import { legacySide } from './presentational-hints.mjs';

const BLOCKS = new Set(['div', 'p', 'h1', 'h2', 'h3', 'h4', 'h5', 'h6', 'section', 'article', 'header', 'footer', 'main', 'nav', 'aside',
  'form', 'fieldset', 'ul', 'ol', 'dl', 'blockquote', 'pre', 'hr', 'figure', 'address', 'center', 'details', 'table']);
const ZERO = /^[+-]?0(?:\.0+)?[a-z]*$/i;

/** The left and right margin a bag ends with, and whether one was declared after all. */
function sideMargin(props, side) {
  const [first, last] = side === 'left' ? ['margin-left', 'margin-inline-start'] : ['margin-right', 'margin-inline-end'];
  let value;
  for (const [name, v] of Object.entries(props)) {
    const parts = String(v).trim().split(/\s+/);
    if (name === 'margin') value = side === 'left' ? parts[3] ?? parts[1] ?? parts[0] : parts[1] ?? parts[0];
    else if (name === 'margin-inline') value = side === 'left' ? parts[0] : parts[1] ?? parts[0];
    else if (name === first || name === last) value = String(v).trim();
  }
  return value;
}

const px = (value) => (value === undefined || ZERO.test(value) ? 0 : /^[+-]?[\d.]+px$/i.test(value) ? parseFloat(value) : null);

/** @param {Array<() => {tag: string, props: Object, attrs: Object}>} above the ancestors, nearest first */
export function centreBlock(props, tag, above) {
  const block = /^(?:block|flow-root|flex|grid|table|list-item)$/i.test((props.display ?? '').trim()) || (props.display === undefined && BLOCKS.has(tag));
  // A table is as wide as its content, any other box without a width fills the line.
  const narrow = /^table$/i.test((props.display ?? tag).trim()) || ['width', 'max-width', 'inline-size', 'max-inline-size'].some((n) => props[n] !== undefined);
  if (!block || !narrow) return;
  if (/^(?:left|right|inline-start|inline-end)$/i.test(props.float ?? '') || /^(?:absolute|fixed)$/i.test(props.position ?? '')) return;
  const side = legacySide(above);
  if (side !== 'center' && side !== 'right') return;
  // §15.3.3: a margin that is `auto` already places the box; any other one is kept, and the box stands in the middle or
  // at the end WITH its margins. Two auto margins centre it without them: the rest is half of what the two differ by.
  const [left, right] = [px(sideMargin(props, 'left')), px(sideMargin(props, 'right'))];
  if (left === null || (right === null && side === 'center')) return;
  const shift = side === 'center' ? (left - right) / 2 : 0;
  if (shift && !(props.position === undefined || props.position === 'static')) return;
  // At the end of the bag: `margin: 0` of the author stands behind the attribute's own margins.
  const put = (name, value) => { delete props[name]; props[name] = value; };
  if (side === 'center') put('margin-right', 'auto');
  put('margin-left', 'auto');
  if (shift) Object.assign(props, { position: 'relative', left: `${shift}px` });
}
