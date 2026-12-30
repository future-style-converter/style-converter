// GenericStaticPassThrough.ts — the short list of STATIC values the converter
// cannot type but the browser draws correctly when it is simply given them.
//
// `StyleBuilder.applyGeneric` drops every static untyped value on purpose: a
// blanket pass-through would hide parser gaps, and for some declarations it
// would draw the wrong thing (`display: inline list-item` would add a browser
// marker beside the one this runtime already draws; `display: absolute` is a
// test OF the drop). The entries below are exceptions with one shared
// argument: the value is valid CSS, its meaning belongs to layout or paint
// steps only the browser has, and no other part of this runtime draws it.
// The `-webkit-text-*` glyph paint (compat spec §3) joins them: the converter
// has no type for it, and only the browser can stroke an outline here.
// The Compose and SwiftUI runtimes read the alignment values themselves
// (AbsposStaticPosition) and log the two decoration lines.

/** Property → test for "this exact value may be handed to the browser". */
const STATIC_PASS_THROUGH: Readonly<Record<string, RegExp>> = {
  // css-align-3 §4.4 `<overflow-position>`: `safe` / `unsafe` in front of a
  // self-alignment keyword. Dropping it left the box at the start edge
  // (css-flexbox/abspos/flex-abspos-staticpos-align-self-safe-003: all four
  // boxes sat in the wrong corner).
  'align-self': /^(safe|unsafe)\s+(center|start|end|self-start|self-end|flex-start|flex-end|anchor-center)$/i,
  // css-text-decor-4 §2.1: the browser's own spelling and grammar markers.
  // Their shape and colour are defined by the user agent alone.
  'text-decoration-line': /^(spelling-error|grammar-error)$/i,
  // WPT css-text-decor/text-decoration-color: hollow and stroked glyphs.
  '-webkit-text-fill-color': /^[^;{}]+$/,
  '-webkit-text-stroke': /^[^;{}]+$/,
  '-webkit-text-stroke-width': /^[^;{}]+$/,
  '-webkit-text-stroke-color': /^[^;{}]+$/,
  // css-cascade-4 §7.3: `inherit` and its kind. The browser's sheet centres a <th> and gives a <button> `text-transform:
  // none`; dropping the word let the sheet win over the author.
  'text-align': /^(inherit|unset|initial)$/i,
  'text-transform': /^(inherit|unset|initial)$/i,
  'font-style': /^(inherit|unset|initial)$/i,
  'font-weight': /^(inherit|unset|initial)$/i,
};

/** A CSS-wide keyword has no length for the converter to type; which size it means only the browser's cascade knows. */
const CSS_WIDE = /^(inherit|initial|unset|revert|revert-layer)$/i;

/** The properties of box and paint sizes it is handed on for, and `box-sizing`, which says what those sizes measure. */
const TAKES_LENGTH = new RegExp('^(?:' + [
  'box-sizing', '(?:min-|max-)?(?:width|height|inline-size|block-size)', '(?:row|column)-gap', 'column-width',
  'border-(?:top|bottom|start|end)-(?:left|right|start|end)-radius', 'outline-(?:width|offset)',
  'background-position-[xy]', 'text-decoration-thickness', 'vertical-align',
].join('|') + ')$');

/** True when `name: raw` is on the list and may be emitted verbatim. */
export function passesStaticGeneric(name: string, raw: string): boolean {
  if (TAKES_LENGTH.test(name) && CSS_WIDE.test(raw.trim())) return true;
  // `hasOwn` rather than a bare lookup: `name` comes from the wire, and
  // `constructor` & co. must not resolve to something on Object.prototype.
  if (!Object.prototype.hasOwnProperty.call(STATIC_PASS_THROUGH, name)) return false;
  return STATIC_PASS_THROUGH[name].test(raw.trim());
}
