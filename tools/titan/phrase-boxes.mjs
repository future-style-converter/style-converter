// tools/titan/phrase-boxes.mjs — bold and slanted words in a sentence that also holds a box of its own (wave 59).
//
// `<p>The <b>brown fox</b> sat <span class="red">on it</span>.</p>`: the span stays a component, so the sentence is
// no single text, and the ranges of phrase-styles.mjs have nothing to count in. The words came out regular on every
// runtime. The phrase elements of such a sentence become components too: the runtimes draw a <b> or an <em> that is a
// box of its own as the browser's sheet says, and `meta.runs` keeps the order of the line.

import { HEAD_ONLY_TAGS, bidiBakeTrigger, isPureInlineMergeable, walkChildren } from './extract-fixture.mjs';
import { isPhrase } from './phrase-styles.mjs';

/**
 * A phrase element whose face the ranges cannot say: they know bold and slanted. `<code>` is set in another family
 * (HTML §15.3.4), and folded into its sentence it was text like the rest on every runtime (wave 60). In a <pre> it
 * changes nothing.
 */
const KEPT = (tag) => isPhrase(tag) || tag === 'code';
export const hasCode = (html, tag, ancestors) => /<code\s*>[^<]*[^<\s]/i.test(html) && tag !== 'pre' && !(ancestors ?? []).some((a) => a.tag === 'pre');

/** A sheet that turns text round may reach any box. */
const TURNS_TEXT = /(?<![-\w])(?:direction\s*:\s*rtl|unicode-bidi\s*:\s*(?!normal))/i;

/**
 * Does folding `html` drop the face of a phrase, for the rules of `mergeCtx`? Not where bidi-bake.mjs measures the
 * text: every piece gets its own face there (css-text/hyphens/hyphenate-character-005). Wave 60: that is a question
 * about this box and what stands around it, not about the page: one Arabic word in the footer switched the phrases of
 * every sentence off. The walkers in the browser are told which phrases stay (kept-phrases.mjs).
 */
export function losesPhrases(html, mergeCtx, attrs, ancestors, page) {
  if (!mergeCtx || !walkChildren(html).some((c) => KEPT(c.tag) && c.innerHtml?.trim()
    && isPureInlineMergeable(c.tag, c.attrs, c.innerHtml, mergeCtx.styledTags ?? null))) return false;
  if (!bidiBakeTrigger(page)) return true;
  const turned = (a) => /^\s*(?:rtl|auto)\s*$/i.test(a?.dir ?? '');
  return !TURNS_TEXT.test(page) && !bidiBakeTrigger(html) && !turned(attrs) && !(ancestors ?? []).some((a) => turned(a.attrs));
}

/** Does the markup keep a child of its own, a line break aside? Then no range can say which words are bold. */
export const keepsOtherThanBreaks = (html, mergeCtx) => walkChildren(html).some((c) => c.tag !== 'br' && !HEAD_ONLY_TAGS.has(c.tag)
  && !isPureInlineMergeable(c.tag, c.attrs, c.innerHtml, mergeCtx?.styledTags ?? null));

/** May the element be kept as a box? */
export const mayBeKept = KEPT;

/** `mergeCtx` with the phrase elements kept: they count as styled by a rule. */
export function keepingPhrases(mergeCtx) {
  return { ...mergeCtx, styledTags: { has: (tag) => KEPT(tag) || (mergeCtx.styledTags?.has(tag) ?? false) } };
}
