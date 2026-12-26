// tools/titan/phrase-boxes.mjs — bold and slanted words in a sentence that also holds a box of its own (wave 59).
//
// `<p>The <b>brown fox</b> sat <span class="red">on it</span>.</p>`: the span stays a component, so the sentence is
// no single text, and the ranges of phrase-styles.mjs have nothing to count in. The words came out regular on every
// runtime. The phrase elements of such a sentence become components too: the runtimes draw a <b> or an <em> that is a
// box of its own as the browser's sheet says, and `meta.runs` keeps the order of the line.

import { bidiBakeTrigger, isPureInlineMergeable, walkChildren } from './extract-fixture.mjs';
import { isPhrase } from './phrase-styles.mjs';

/**
 * Does folding `html` drop the face of a phrase, for the rules of `mergeCtx`? Not on a `page` that bidi-bake.mjs
 * measures: every piece of text gets its own face there, and the walk in the browser folds the phrases, so one
 * component more on this side stopped the whole bake (css-text/hyphens/hyphenate-character-005).
 */
export function losesPhrases(html, mergeCtx, page) {
  return Boolean(mergeCtx) && !bidiBakeTrigger(page) && walkChildren(html).some((c) => isPhrase(c.tag) && c.innerHtml?.trim()
    && isPureInlineMergeable(c.tag, c.attrs, c.innerHtml, mergeCtx.styledTags ?? null));
}

/** `mergeCtx` with the phrase elements kept: they count as styled by a rule. */
export function keepingPhrases(mergeCtx) {
  return { ...mergeCtx, styledTags: { has: (tag) => isPhrase(tag) || (mergeCtx.styledTags?.has(tag) ?? false) } };
}
