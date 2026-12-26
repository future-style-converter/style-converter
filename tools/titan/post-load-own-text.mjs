// tools/titan/post-load-own-text.mjs — did a script change TEXT while the element tree stayed the same?
//
// WHY. The post-load pass compares the elements of the source page with those of the finished page (paths and tags). A
// script that only adds or edits a text node leaves every element where it was, so the pass took its cheap route: fresh
// computed styles on top of the text of the SOURCE. css-pseudo/first-letter-insert-text-node-dynamic therefore shipped
// without the sentence its script inserts, and all three platforms drew the page without it. A text difference is a
// structure difference, so it now takes the same route as an inserted element: extract the finished page again.
//
// HOW. Both documents go through the extractor's own text readers and the two lists are compared. Comparing the live
// DOM's strings with the extracted ones instead would trip over every difference between a browser and our text rules
// (merged inline runs, collapsed white space); here those differences are on both sides and cancel out.
//
// NOT COMPARED: text that is a direct child of the BODY. It ships as components of its own, so a change there adds or
// removes a component, and the one corpus test that does it (css-display/display-contents-dynamic-pseudo-insertion-001,
// "P" before a display:contents box) then draws its one word as three stacked lines. The post-load pass refuses that test
// (pseudo-remap-mismatch) and it stays out of the score; delivering it here would score a wrong picture.
import { collectStyledTags, extractBodyTreeNested, stripComments } from './extract-fixture.mjs';
import { escapeQuotedGtInMeta } from './meta-quoted-gt.mjs';
import { BODY_WALK_MAX_DEPTH } from './walk-depth.mjs';   // compare text as deep as the document ships it

/** The own text of every element a document would ship, as `[element path, text]` in document order. `rules` is the
 *  document's own parsed sheet: it decides which plain inline elements merge into their parent, so it must match. */
export function documentTexts(html, rules) {
  const cleaned = escapeQuotedGtInMeta(stripComments(html));             // the same first steps extractFixture takes
  const ctx = { styledTags: collectStyledTags(rules) };                  // the same merge guard buildComponents uses
  const out = [];
  const visit = (nodes, prefix) => nodes.forEach((node, i) => {          // pre-order, like the component ids
    const path = [...prefix, i];
    if (node.ownText) out.push([path.join('.'), node.ownText]);
    visit(node.children ?? [], path);
  });
  visit(extractBodyTreeNested(cleaned, BODY_WALK_MAX_DEPTH, ctx), []);
  return out;
}

/** The first difference between two text lists as a log-ready sentence, or null when they are equal. */
export function textMismatch(before, after) {
  for (let i = 0; i < Math.max(before.length, after.length); i++) {
    const a = before[i], b = after[i];
    if (a?.[0] === b?.[0] && a?.[1] === b?.[1]) continue;
    const say = (t) => (t ? `${JSON.stringify(t[1].slice(0, 40))} at ${t[0]}` : 'nothing');
    return `text: static ${say(a)} vs browser ${say(b)}`;
  }
  return null;
}
