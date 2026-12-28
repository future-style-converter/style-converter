// tools/titan/nowrap-breaks.mjs — `<wbr>` in a text that does not wrap (wave 60).
//
// WHY. A <wbr> is a place to break even where `white-space: nowrap` forbids the others (HTML §15.3.6, and the reason
// authors write it into long names). In the text it is a zero-width space (word-breaks.mjs), and that one obeys `nowrap`
// (css-text-3 §3), so the name ran out of its box. Said the other way round it is the same line: the text may wrap, and
// its spaces are the ones that do not. Only for a text in which nothing else is a place to break: letters of the scripts
// written with spaces, digits, and signs that hold on to their word.

const BREAK = '\u200B';
/** No hyphen, no slash, no ideograph: at those a line may end without a space (UAX 14). */
const HOLDS = /^[\p{Script=Latin}\p{Script=Greek}\p{Script=Cyrillic}\p{N}\p{M}\s\u200B\u00A0.,:;_'"()&@#+*=]*$/u;

/** Rewrites the components of a page in place. `inherited` is the page's own `white-space`. */
export function breakInNowrap(components, inherited = 'normal') {
  for (const cmp of Object.values(components ?? {})) {
    const own = cmp.properties?.['white-space'];
    const mode = own === undefined || /^(?:inherit|unset)$/i.test(own) ? inherited : String(own).trim().toLowerCase();
    if (mode === 'nowrap' && cmp._text?.includes(BREAK) && !cmp._runs && !cmp.children && HOLDS.test(cmp._text)) {
      cmp._text = cmp._text.replace(/[ \t\n\r\f]+/g, '\u00A0');
      cmp.properties = { ...cmp.properties, 'white-space': 'normal' };
    }
    breakInNowrap(cmp.children, mode);
  }
}
