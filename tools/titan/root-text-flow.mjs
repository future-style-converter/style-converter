// tools/titan/root-text-flow.mjs — wave 59: the declarations on the page's root that decide how its lines are built.
//
// THE DEFECT, on a page of loose text under `body { white-space: pre-line }`: the texts and blocks of the body are
// siblings of the body-root on the wire, so nothing inherits from it. extract-fixture.mjs copies a closed list of
// inherited properties instead (rootInheritedBakeProps), and the ones below were not on it: every line break was lost,
// `text-transform` and `overflow-wrap` on the body reached no paragraph.
//
// `list-style` stays off the list: the browser's own sheet gives every <ul> a value, which a copy would overrule.
// So does `text-indent`, although it is inherited too (css-text-3 §7.1): of `text <div> text <p>` in an indented body
// Chrome indents the first text, the div and the paragraph, and only the loose text behind a block is not. Here none
// is indented. The SwiftUI runtime moves ALL lines of a text by the value (TextIndentApplier.swift), so a copy would
// push every paragraph of more than one line off its place.

import { rootFontPx } from './root-rem.mjs';
import { collapseSpaces, trimEnd, trimStart } from './white-space-modes.mjs';

/** Inherited (css-text-3 §2.1, §3, §5); no page of the corpus declares one of them on its root. */
export const ROOT_TEXT_FLOW_PROPS = ['white-space', 'text-transform', 'overflow-wrap', 'word-break', 'hyphens'];

/** Inherited (css-fonts-4 §6): `body { font-variant: small-caps }`. The shorthand comes first, its parts after it. */
export const ROOT_FONT_VARIANT_PROPS = ['font-variant', 'font-variant-caps', 'font-variant-numeric', 'font-variant-ligatures',
  'font-variant-east-asian', 'font-variant-alternates', 'font-variant-position'];

/** What a box may declare itself so that the root's value of `prop` does not count there. */
export const FONT_VARIANT_COVERS = Object.fromEntries(ROOT_FONT_VARIANT_PROPS.map((prop) => [prop,
  prop === 'font-variant' ? ['font', ...ROOT_FONT_VARIANT_PROPS.filter((p) => p.startsWith('font-variant-'))]
    : ['font', 'font-variant']]));

// The values of the shorthand, by the part they set (css-fonts-4 §6.11).
const VARIANT_PART = {
  caps: 'small-caps all-small-caps petite-caps all-petite-caps unicase titling-caps', position: 'sub super',
  numeric: 'lining-nums oldstyle-nums proportional-nums tabular-nums diagonal-fractions stacked-fractions ordinal slashed-zero',
  ligatures: 'none common-ligatures no-common-ligatures discretionary-ligatures no-discretionary-ligatures historical-ligatures no-historical-ligatures contextual no-contextual',
  'east-asian': 'jis78 jis83 jis90 jis04 simplified traditional full-width proportional-width ruby',
};

/** `bag` with its `font-variant` written out, so that a box with one part of its own inherits the others. What holds
 *  another value (a function, `inherit`) stays as it is. */
export function withVariantParts(bag) {
  if (typeof bag['font-variant'] !== 'string') return bag;
  const parts = {};
  for (const word of bag['font-variant'].trim().toLowerCase().split(/\s+/)) {
    const part = Object.keys(VARIANT_PART).find((p) => VARIANT_PART[p].split(' ').includes(word));
    if (word !== 'normal' && !part) return bag;
    if (part) parts[`font-variant-${part}`] = parts[`font-variant-${part}`] ? `${parts[`font-variant-${part}`]} ${word}` : word;
  }
  return Object.fromEntries(Object.entries(bag).flatMap(([k, v]) => (k === 'font-variant' ? Object.entries(parts) : [[k, v]])));
}

const COUNTS_FROM_FONT = new Set(['line-height', 'letter-spacing', 'word-spacing']);

/**
 * What a child of the root inherits is the computed value (css-cascade-5 §7.2), and a share or an `em` was counted from
 * the ROOT's font size: under `font: 16px/150%` a heading of 32px keeps lines of 24px. A bare number is handed on as it is.
 */
export function inheritedFromRoot(prop, value, rootProps) {
  const said = COUNTS_FROM_FONT.has(prop) ? /^\s*([+-]?(?:\d+\.?\d*|\.\d+))(em|%)\s*$/i.exec(String(value)) : null;
  if (!said || (said[2] === '%' && prop !== 'line-height')) return value;
  const size = rootFontPx(rootProps);
  return size === null ? value : `${+(Number(said[1]) * size / (said[2] === '%' ? 100 : 1)).toFixed(4)}px`;
}

/** The same on the bag of a box that stands for the body, whose content inherits from it there. `said` is that bag with
 *  the parts of its `font` written out; the bag is changed. */
export function settleInherited(bag, said, rootProps) {
  for (const prop of COUNTS_FROM_FONT) {
    if (said[prop] === undefined) continue;
    const px = inheritedFromRoot(prop, said[prop], rootProps);
    if (px === said[prop]) continue;
    delete bag[prop]; // it goes to the end, behind a `font`
    bag[prop] = px;
  }
}

// HTML §15.3.3 and §15.5: elements the browser's own sheet gives a value, so that nothing is inherited there.
const PREFORMATTED = new Set(['pre', 'listing', 'xmp', 'plaintext', 'textarea']);
const CONTROLS = new Set(['input', 'button', 'select', 'textarea']);

/** Does the browser's sheet, and not the parent, decide `prop` on this element? */
export function browserSheetDecides(tag, prop) {
  if (prop === 'white-space') return PREFORMATTED.has(tag);
  return (prop === 'text-transform' || ROOT_FONT_VARIANT_PROPS.includes(prop)) && CONTROLS.has(tag);
}

/**
 * Loose text of the body whose white space is kept (`mode` as in white-space-modes.mjs). A `pre-line` break at the
 * start opens an empty first line, as in the browser; the one at the end goes later (dropFinalBreaks).
 */
export function bodyText(text, mode) {
  return trimEnd(trimStart(collapseSpaces(text, mode), mode), mode);
}
