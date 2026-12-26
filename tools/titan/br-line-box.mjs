// tools/titan/br-line-box.mjs — three facts about a `<br>` that the static
// reader did not know (extract-fixture.mjs, the `br` branch of buildNode).
// Wave 58 L17.
//
// 1. `<br clear="all">` clears floats without a style rule (HTML Rendering
//    §15.3.7). CSS2/floats-clear/floats-clear-multicol-000 drew its orange line
//    beside the floats instead of below them.
// 2. Every break ends a line, so of two breaks with nothing between them the
//    second is an empty line, also when both clear.
//    css-flexbox/abspos/flex-abspos-staticpos-fallback-justify-content-001
//    drew its second row 20 px too high.
// 3. An empty line is as high as the line-height its block INHERITS (CSS 2.1
//    §10.8.1). css-multicol/baseline-007 has `line-height: 40px` two boxes up.

/** Tags whose font size the browser's own sheet changes: a relative line
 *  height below one of them cannot be told from the declarations alone. */
const OWN_FONT_SIZE = new Set(['h1', 'h2', 'h3', 'h4', 'h5', 'h6', 'small', 'big', 'sub', 'sup',
  'code', 'pre', 'kbd', 'samp', 'tt', 'button', 'input', 'select', 'textarea']);

/** The `clear` value of the attribute, or null. An author `clear` wins. */
export function brClearHint(attrs, props) {
  if (props.clear !== undefined) return null;
  const value = String(attrs?.clear ?? '').trim().toLowerCase();
  if (value === 'left' || value === 'right') return value;
  return value === 'all' || value === 'both' ? 'both' : null;
}

const px = (v) => { const m = /^(\d+(?:\.\d+)?)px$/.exec(String(v ?? '').trim()); return m ? Number(m[1]) : null; };

/** The font size in px of the box at `chain[from]`, or null when unknown. */
function fontSizePx(chain, from) {
  for (let i = from; i < chain.length; i++) {
    const { tag, bag } = chain[i];
    if (bag['font-size'] !== undefined) return px(bag['font-size']);
    if (OWN_FONT_SIZE.has(tag)) return null;
  }
  return 16;
}

/**
 * The height (`'<n>px'`) of an empty line whose block inherits its line-height,
 * or null when nothing says so or it cannot be told here.
 *
 * `chain` is `[{ tag, bag }]`, the block first and the page's root last, with
 * the `font` shorthand already spelled out. A bare number is inherited as a
 * number, every other value as the length it has where it is declared.
 */
export function inheritedLineBoxPx(chain) {
  const at = chain.findIndex(({ bag }) => bag['line-height'] !== undefined);
  if (at < 0) return null;
  const value = String(chain[at].bag['line-height']).trim().toLowerCase();
  const m = /^(\d+(?:\.\d+)?)(px|em|%|)$/.exec(value);
  if (!m) return null;                                     // `normal` keeps the pinned line box; var(), rem, … unknown
  const n = Number(m[1]);
  if (m[2] === 'px') return `${n}px`;
  const size = fontSizePx(chain, m[2] === '' ? 0 : at);
  if (size === null) return null;
  return `${Number(((m[2] === '%' ? n / 100 : n) * size).toFixed(4))}px`;
}

/** Does the block stand in columns? An empty line there must not be cut
 *  (css-break-3 §4: a line box is monolithic), and the box that stands for it
 *  could be. */
export function standsInColumns(chain) {
  return chain.some(({ bag }) => ['columns', 'column-count', 'column-width']
    .some((k) => bag[k] !== undefined && !/^(auto\s*)+$/.test(bag[k])));
}
