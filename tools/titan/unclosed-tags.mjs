// tools/titan/unclosed-tags.mjs — three HTML error-recovery rules the string-based walker needs (HTML §13.2.6.4.7).
//
// WHY. css-values/attr-style-sharing-2 writes `<div><span data-foo="green">green</div></div><div><span>not green</div></div>`.
// The walker stopped at the first end tag it could not pair, so the second line was dropped, and it gave the unclosed span
// an EMPTY body, so the coloured element lost its text. CSS2/borders/border-conflict-style-107 writes `<col></col>`: `col`
// has no content, its end tag is stray, and every table cell after it was dropped.

/** Phrase elements whose missing end tag is implied by the end of their parent. The same six names as the extractor's
 *  INLINE_MERGE_TAGS (listed here to keep this module free of a circular import; the test pins that they agree). */
export const UNCLOSED_TEXT_TAGS = new Set(['strong', 'em', 'b', 'i', 'span', 'code']);

/** Every tag that owns its text when its end tag is missing: the phrase elements above, and `label`, which always stays a
 *  box of its own (it is never merged into its parent, hence the separate list). css-position/position-absolute-semi-
 *  replaced-stretch-other writes `<label class="abs">label</output></div>`; the word went to the containing block. */
const UNCLOSED_OWNER_TAGS = new Set([...UNCLOSED_TEXT_TAGS, 'label']);

/**
 * `at` points at the `</` of an end tag that closes nothing at this level. Returns the index just past it, or -1 when
 * the walk must end there ("any other end tag" with no matching open element is a parse error the parser IGNORES).
 */
export function skipStrayEndTag(html, at) {
  const close = html.indexOf('>', at);
  return close < 0 ? -1 : close + 1;   // unterminated tail: nothing left to read
}

/**
 * The element the parser makes of such an end tag, or null. Two names are not ignored: `</p>` is an empty paragraph and
 * `</br>` a line break. The first is common, for a paragraph never holds a block: in `<p>Intro: <ul>…</ul></p>` the list
 * ends the paragraph, and the writer's own `</p>` stands alone. (Up to wave 60 it ended the walk, and the rest of the
 * page was lost.)
 */
export const elementOfEndTag = (html, at) => /^<\/(p|br)(?=[\s/>])/i.exec(html.slice(at, at + 5))?.[1].toLowerCase() ?? null;

/** An attribute-less phrase element: the extractor folds its text into the parent, so it is text here too. */
const PLAIN_PHRASE_TAG = new RegExp(`<(?:${[...UNCLOSED_TEXT_TAGS].join('|')})\\s*>`, 'gi');

/**
 * Does an unclosed `tagName` whose body would start at `from` own the rest of the fragment? Yes when only non-blank TEXT
 * follows (stray end tags aside: they close nothing, see above, and the parent's own end tag is already cut off): for a
 * phrase element or a `label` text alone, for a `div` also text with plain phrase elements in it (wave 59: css-text/
 * boundary-shaping-010 ends in `<div dir=rtl>` and a word cut by a `<span>`, and lost the centring of the div). With any
 * other element inside, the older adoptsUnclosedBody gate decides: adopting elements costs nesting depth there, text
 * costs none.
 */
export function adoptsUnclosedText(tagName, html, from) {
  const block = tagName === 'div';
  if (!block && !UNCLOSED_OWNER_TAGS.has(tagName)) return false;
  let rest = html.slice(from).replace(/<\/[a-z][^>]*>/gi, '');
  if (block) rest = rest.replace(PLAIN_PHRASE_TAG, '');
  return !rest.includes('<') && /[^ \t\n\r\f]/.test(rest);
}

/**
 * An element whose end tags ran out before its start tags: `depth` elements of its name are still open after the last end
 * tag in the fragment, which starts at `lastCloseStart` (-1 when there was none).
 *
 * An end tag closes the INNERMOST open element of its name (HTML §13.2.6.4.7), so that last tag ended a child, and the
 * element itself stays open to the end of the fragment (§13.2.6.5). The walker used to stop it there: in css-text-decor/
 * text-decoration-propagation-04 the outer `<div>` lost its last word, and the third `<div>` its content.
 */
export const endTagIsTheChilds = (depth, lastCloseStart) => depth > 0 && lastCloseStart >= 0;
