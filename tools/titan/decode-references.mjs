// tools/titan/decode-references.mjs — character references as the HTML tokenizer reads them (§13.2.5.72 to .80), wave 60.
//
// WHY. The reader knew the Latin-1 names and a few more; `&ldquo;` and `&euro;` went out as seven letters.

import { C1_CHARACTER_REFS, CHARACTER_REFS, LEGACY_CHARACTER_REFS } from './html-entities.mjs';

/** NUL, surrogates and numbers beyond Unicode become U+FFFD (§13.2.5.80). */
function fromNumber(n) {
  if (!Number.isFinite(n) || n === 0 || n > 0x10FFFF || (n >= 0xD800 && n <= 0xDFFF)) return '\uFFFD';
  return String.fromCodePoint(C1_CHARACTER_REFS.get(n) ?? n);
}

/** `text` with its references decoded, in one pass: `&amp;#9;` gives the characters `&#9;`.
 *  In an attribute a name without `;` stays when a letter, a digit or `=` follows (`?a=1&copy=2`). */
export function decodeReferences(text, { attribute = false } = {}) {
  if (!text || !text.includes('&')) return text;
  return text.replace(/&(?:#[xX]([0-9a-fA-F]+);?|#([0-9]+);?|([a-zA-Z][a-zA-Z0-9]*)(;?))/g,
    (whole, hex, dec, name, end, at) => {
      if (hex !== undefined) return fromNumber(parseInt(hex, 16));
      if (dec !== undefined) return fromNumber(parseInt(dec, 10));
      if (end && CHARACTER_REFS.has(name)) return CHARACTER_REFS.get(name);
      const short = LEGACY_CHARACTER_REFS.find((n) => name.startsWith(n));
      if (!short) return whole;
      const rest = name.slice(short.length) + end;
      if (attribute && (/^[a-zA-Z0-9]/.test(rest) || (!rest && text[at + whole.length] === '='))) return whole;
      return CHARACTER_REFS.get(short) + rest;
    });
}
