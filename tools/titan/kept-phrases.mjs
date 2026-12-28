// tools/titan/kept-phrases.mjs — tells the walkers in the browser which phrase elements the reader kept (wave 60).
//
// WHY. phrase-boxes.mjs keeps the <b> and <i> of a sentence that also holds a box of its own. The two walkers that run
// in the browser (post-load-extract.mjs, bidi-bake.mjs) know nothing of that and folded them, so the two lists of
// elements did not match and the whole pass was given up. For a page with one Hebrew or Arabic character the reader
// therefore kept no phrase at all, and `<b>Q:</b> … <i>word</i>` lost its faces everywhere.
// Now the reader's list goes to the page first, and the walkers ask it. The same list tells the parts of a table that
// the parser put in from those the page wrote (inPageKeptPhrases).

import { INLINE_MERGE_TAGS } from './extract-fixture.mjs';
import { inPageFoldWordBreaks } from './word-breaks.mjs';

/** Is this node of the body tree a phrase element that would be folded, were it not kept? Every such element in a flex
 *  or grid container is, for each child of one is an item of its own (css-flexbox-1 §4). */
export const isKeptPhrase = (node, styledTags) => INLINE_MERGE_TAGS.has(node.tag) && !styledTags.has(node.tag)
  && Object.keys(node.attrs ?? {}).length === 0 && !node.children?.length;

/** In the page: walk as the walkers do, note the elements that stand where the reader has a kept phrase, and the table
 *  parts the parser put in. HTML §13.2.6.4.9: a <tr> directly in a <table> gets a <tbody> around it, a lone <td> a <tr>
 *  as well, a <col> a <colgroup>. The reader's list follows the source, which has none, so the lists differed and every
 *  page with such a table (half the tables of the web) lost its Hebrew words and its anchored boxes. The walkers see
 *  through such a part: `window.__kidsOf` gives them the children that the source has. */
export function inPageKeptPhrases({ phrases, tags, headOnly, inlineMerge, styledTags, maxDepth }) {
  const wanted = new Set(phrases);
  const tagAt = new Map(tags);
  const implied = new Set();
  window.__keptPhrases = new WeakSet();
  const seenThrough = (el) => (implied.has(el) ? [...el.children].flatMap(seenThrough) : [el]);
  window.__kidsOf = (parent) => (implied.size ? [...parent.children].flatMap(seenThrough) : parent.children);
  const walk = (parent, prefix, depth) => {
    let kept = 0, seenBlock = false;
    const queue = [...parent.children];
    while (queue.length) {
      const el = queue.shift();
      const tag = el.tagName.toLowerCase();
      if (headOnly.includes(tag)) continue;
      const path = [...prefix, kept];
      const said = tagAt.get(path.join('.'));
      if (/^(?:tbody|tr|colgroup)$/.test(tag) && !el.attributes.length && said && said !== tag) {
        implied.add(el);
        queue.unshift(...el.children);
        continue;
      }
      const mergeable = inlineMerge.includes(tag) && !el.attributes.length && !el.childElementCount && !styledTags.includes(tag);
      const here = mergeable && wanted.has(`${path.join('.')} ${tag}`);
      if (here) window.__keptPhrases.add(el);
      if (mergeable && !here && (depth !== 0 || !seenBlock)) continue;
      if (!mergeable) seenBlock = true;
      kept += 1;
      if (depth + 1 < maxDepth) walk(el, path, depth + 1);
    }
  };
  if (wanted.size || document.querySelector('table')) walk(document.body, [], 0);
}

/** @param {{path: number[], tag: string, phrase?: boolean}[]} paths staticPathsForHtml's list */
export async function noteKeptPhrases(page, paths, walker) {
  await page.evaluate(inPageFoldWordBreaks, { styled: paths.some((p) => p.tag === 'wbr') }); // the reader's list has none otherwise
  await page.evaluate(inPageKeptPhrases, { ...walker, tags: paths.map((p) => [p.path.join('.'), p.tag]),
    phrases: paths.filter((p) => p.phrase).map((p) => `${p.path.join('.')} ${p.tag}`) });
}
