// tools/titan/live-pass-scope.mjs — what the browser pass has to tell about a page without scripts (wave 60).
//
// WHY. One rule the page reader cannot match (`:visited`, `:has()`) sent the page through the browser, and the pass
// then wrote Chrome's used value of every property on every box: `width: 322px; height: 184.4px` on a paragraph that
// declares neither. With another font the text needs one line more and is painted over the next box. In a page that no
// script changes, everything but those rules is already known, so only what THEY declare is worth asking for.

import { longhands } from './cascade-order.mjs';
import { isLoneGradient } from './gradient-shorthand-keep.mjs';

/** A <script> that holds data (a shop's product as JSON) or a template runs nothing. */
const DATA = /\btype\s*=\s*["']?(?:application\/(?:[\w.]+\+)?json|text\/(?:template|html|x-[\w-]+))\b[^>]*>$/i;

/** Does anything run in this page that can change it after it was read? */
export function isScripted(html) {
  return (String(html).match(/<script\b[^>]*>?/gi) ?? []).some((tag) => !DATA.test(tag)) || /<[a-z][^>]*\son[a-z]+\s*=/i.test(html);
}

const FLOW = { 'block-size': 'height', 'inline-size': 'width', 'min-block-size': 'min-height', 'max-block-size': 'max-height', 'min-inline-size': 'min-width', 'max-inline-size': 'max-width' };

/**
 * @param {{props: Object, onElement: boolean}[]} missed the rules the reader left out; `onElement` false for
 *        ::first-letter and the like, whose declarations no element's computed style shows
 * @returns {Set<string>|null} the longhands to read from the live page; null for all of them
 */
export function livePassNames(missed) {
  const names = new Set();
  for (const rule of missed) {
    if (!rule.onElement) continue;
    for (const name of Object.keys(rule.props)) {
      // `all` and a custom property reach everything; a font size moves every length in em.
      if (name === 'all' || name.startsWith('--') || /^(?:font|font-size)$/.test(name)) return null;
      for (const long of longhands(name)) names.add(FLOW[long] ?? long);
    }
  }
  return names;
}

/** Is this longhand asked for? A new text colour also changes what was written in terms of `currentcolor`. */
export function asked(only, name, authored) {
  return only.has(name) || (only.has('color') && /currentcolor/i.test(String(authored ?? '')));
}

/**
 * May the shorthand `sh` of an element stay when the pass writes only some of its longhands? One unmatched rule with
 * `margin-top` took the `margin: 10px` of every box of the page away, and only the top came back. The longhands asked
 * for are written behind it, so it cannot win over them. A background goes when the live page no longer agrees on
 * whether there is a picture; a lone gradient is kept in its own way (gradient-shorthand-keep.mjs).
 */
export function outlivesNarrowPass(sh, value, styles) {
  if (sh !== 'background') return true;
  if (isLoneGradient(value)) return false;
  const shown = styles['background-image'];
  return /(?:url|gradient|image-set|cross-fade|element)\(/i.test(value) === (shown !== undefined && shown !== 'none');
}

/**
 * Has this part of the page (a child of <body>) any text? Where there is none, no font can make a size of Chrome's
 * wrong, and Chrome knows what a range input or a row of empty boxes measures: such a part takes everything.
 */
export function partHasText(component) {
  return Boolean(component._text?.trim() || component._pseudo || component._tag === 'img'
    || Object.values(component.children ?? {}).some(partHasText));
}

/** Has the page a part without text? Then the pass is worth a run even when no rule asks for a longhand. */
export function hasTextlessPart(components) {
  return Object.entries(components ?? {}).some(([id, c]) => (
    /__(?:body|body_cell|html_box)$/.test(id) ? hasTextlessPart(c.children) : !partHasText(c)));
}
