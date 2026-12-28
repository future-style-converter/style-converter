// tools/titan/browser-sheet-fonts.mjs — what the browser's own sheet makes of the page's font (wave 60).
//
// WHY. The elements of a page are neighbours of its <body> on the wire, so what the body hands down is copied onto each of
// them (rootInheritedBakeProps). A heading does not take the size of the text around it but a multiple of it, a <pre> or
// <code> another family, a button nothing at all: under `body { font: 14px Georgia }` the copy drew every plain <h1> at
// 14px, every <textarea> in Georgia. The values below are those of the browser's sheet (HTML §15.3.6, §15.3.4, §15.5).

const HEADING = { h1: 2, h2: 1.5, h3: 1.17, h4: 1, h5: 0.83, h6: 0.67 };
const BOLDER = new Set(['b', 'strong']);
const SLANTED = new Set(['em', 'i', 'cite', 'var', 'dfn', 'address']);
const FIXED = new Set(['pre', 'code', 'kbd', 'samp', 'tt', 'listing', 'xmp', 'plaintext']);
const CONTROLS = new Set(['input', 'button', 'select', 'textarea']);
/** A form control starts anew with every one of these. */
const OWN_OF_CONTROLS = new Set(['font-size', 'font-family', 'font-weight', 'font-style', 'line-height', 'color',
  'letter-spacing', 'word-spacing', 'text-align']);
/** css-fonts-4 §2.5, the sizes behind the keywords for a medium of 16px. */
const KEYWORD_PX = { 'xx-small': 9, 'x-small': 10, small: 13, medium: 16, large: 18, 'x-large': 24, 'xx-large': 32, 'xxx-large': 48 };

const isMonospace = (family) => /^\s*monospace\s*$/i.test(String(family ?? ''));

/** `size` times `factor`, in the unit it was said in. */
function scaled(size, factor) {
  if (factor === 1) return size;
  const said = String(size).trim().toLowerCase();
  if (KEYWORD_PX[said]) return `${+(KEYWORD_PX[said] * factor).toFixed(3)}px`;
  const m = /^(\d*\.?\d+)([a-z%]+)$/.exec(said);
  return m ? `${+(Number(m[1]) * factor).toFixed(3)}${m[2]}` : `calc((${size}) * ${factor})`;
}

/** css-fonts-4 §2.2.1, `bolder`. */
function bolder(weight) {
  const n = /^bold$/i.test(weight) ? 700 : Number(weight) || 400;
  return n < 350 ? '400' : n < 550 ? '700' : '900';
}

/**
 * The value `prop` has on an element whose parent says `value` and whose own rules say nothing about it.
 *
 * @param own   the element's own declarations (a family of its own decides about the size of a <pre>)
 * @param page  the parent's declarations
 * @returns the value to write, or null when nothing of the parent's arrives
 */
export function browserSheetSays(tag, prop, value, own = {}, page = {}) {
  if (CONTROLS.has(tag)) return OWN_OF_CONTROLS.has(prop) ? null : value;
  if (prop === 'font-size') {
    // A size said as a keyword means 13px instead of 16px under the generic `monospace` alone; a length stays (Chrome).
    const fixed = KEYWORD_PX[String(value).trim().toLowerCase()] && isMonospace(own['font-family'] ?? (FIXED.has(tag) ? 'monospace' : '')) && !isMonospace(page['font-family']);
    return scaled(value, (HEADING[tag] ?? (tag === 'small' ? 1 / 1.2 : 1)) * (fixed ? 13 / 16 : 1));
  }
  if (prop === 'font-weight') return HEADING[tag] || tag === 'th' ? 'bold' : BOLDER.has(tag) ? bolder(value) : value;
  if (prop === 'font-style') return SLANTED.has(tag) ? 'italic' : value;
  if (prop === 'font-family') return FIXED.has(tag) ? 'monospace' : value;
  return prop === 'color' && tag === 'mark' ? 'black' : value;
}
