// tools/titan/html-latin1-entities.mjs — the 96 named character references for U+00A0 to U+00FF.
//
// WHY. The extractor decoded only the names earlier tests happened to need, so css-pseudo/first-letter-005 shipped the
// literal seven characters "&pound;" where the page shows a pound sign, and the rest of the line moved right. HTML's named
// reference table (html.spec.whatwg.org, section 13.5) gives every character of this block exactly one HTML 4 name, in
// code point order, so the whole block is one list instead of one more entry per failing test. Names are case-sensitive.
const NAMES = `
nbsp iexcl cent pound curren yen brvbar sect uml copy ordf laquo not shy reg macr deg plusmn sup2 sup3 acute
micro para middot cedil sup1 ordm raquo frac14 frac12 frac34 iquest Agrave Aacute Acirc Atilde Auml Aring
AElig Ccedil Egrave Eacute Ecirc Euml Igrave Iacute Icirc Iuml ETH Ntilde Ograve Oacute Ocirc Otilde Ouml
times Oslash Ugrave Uacute Ucirc Uuml Yacute THORN szlig agrave aacute acirc atilde auml aring aelig ccedil
egrave eacute ecirc euml igrave iacute icirc iuml eth ntilde ograve oacute ocirc otilde ouml divide oslash
ugrave uacute ucirc uuml yacute thorn yuml`.trim().split(/\s+/);

/** name → character, e.g. `pound` → '£'. The position in the list IS the code point (U+00A0 + index), so a missing or
 *  extra name would shift every later one; the test pins the count and points spread over the block. */
export const LATIN1_CHARACTER_REFS = Object.fromEntries(
  NAMES.map((name, i) => [name, String.fromCodePoint(0xA0 + i)]));
