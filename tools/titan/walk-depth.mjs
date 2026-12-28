// tools/titan/walk-depth.mjs — how deep the body walk goes, said once for every walker.
//
// WHY A MODULE OF ITS OWN. Four files walk the same body: the static walk (extract-fixture.mjs), the text comparison of
// the post-load pass (post-load-own-text.mjs), and the two walkers that run inside the browser (post-load-extract.mjs
// and bidi-bake.mjs). The browser's facts are written onto the static tree path for path, so all of them must stop at the
// same level or `mappingMismatch` refuses the page. Each file used to write its own `5`; a change in one of them would
// have switched the browser passes off without a word.
//
// WHY 512. It was 5, then 12: enough for the scored tests, whose deepest has ten levels, and not for real pages, which
// lay twenty and thirty wrappers around a word (Chrome's page audit complains from 32 on). Everything below was gone from
// the document. The limit was there to keep a pathological page from an unbounded document; the browser has the same
// worry and builds no tree deeper than 512 elements, so this is where the page itself ends. A page of 120 levels has been
// drawn by all three runtimes, and one of 400 is read in a second (phrase boxes are found once, on the way down).
export const BODY_WALK_MAX_DEPTH = 512;

/**
 * The elements a walk left behind at its depth limit, as readable paths ("div>p>span"), in document order.
 *
 * The walk marks them itself (`pos.cut`), because only it knows whether the markup below holds elements of their own or
 * plain inline runs whose text it has already taken over; the second kind is no loss.
 */
export function cutElements(tree) {
  const cut = [];
  const visit = (nodes, prefix) => {
    for (const node of nodes) {
      const path = [...prefix, node.tag];                                     // the element's own readable path
      if (node.pos?.cut) cut.push(path.join('>'));                            // its children were not extracted
      visit(node.children ?? [], path);
    }
  };
  visit(tree, []);
  return cut;
}

/** One log line for a document that is deeper than the limit, or null when nothing was left out. */
export function cutNote(tree, fixture) {
  const cut = cutElements(tree);
  if (cut.length === 0) return null;
  const more = cut.length > 1 ? ` and ${cut.length - 1} more` : '';           // name the first, count the rest
  return `[walk-depth] ${fixture}: content below level ${BODY_WALK_MAX_DEPTH} is not extracted (${cut[0]}${more})`;
}
