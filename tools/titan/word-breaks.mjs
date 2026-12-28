// tools/titan/word-breaks.mjs — `<wbr>` is a place where a line may break, not a box (wave 60).
//
// WHY. `super<wbr>cali` reached the reader as an element without content: the paragraph was cut there and went out as
// boxes one below the other. HTML §4.5.28 gives it a line break opportunity and nothing else, which is what U+200B
// ZERO WIDTH SPACE is in a text (css-text-3 §5.1), and every runtime breaks a line there. So the element is written as
// that character, in the source the reader walks and in the page the browser passes walk; both must see the same.
//
// A page whose sheet names wbr keeps the element: the rule may give it a box.

import { tagsOf } from './unshown-content.mjs';

/** Does a selector of `css` name the element? */
export const stylesWbr = (css) => /(?:^|[^-\w.#])wbr(?![-\w])/i.test(css);

/** `html` with every <wbr> as the character. */
export function foldWordBreaks(html, css) {
  if (!/<wbr\b/i.test(html) || stylesWbr(css)) return html;
  let out = '';
  let at = 0;
  for (const tag of tagsOf(html)) {
    if (tag.name !== 'wbr') continue;
    out += html.slice(at, tag.at) + (tag.end ? '' : '\u200B');
    at = tag.after;
  }
  return out + html.slice(at);
}

/** The same in the page itself, `styled` as stylesWbr says. */
export function inPageFoldWordBreaks({ styled } = {}) {
  if (styled) return;
  for (const wbr of document.querySelectorAll('wbr')) {
    const around = wbr.parentNode;
    wbr.replaceWith('\u200B');
    around.normalize();
  }
}
