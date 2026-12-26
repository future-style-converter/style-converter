// tools/titan/walk-depth.mjs — how deep the body walk goes, said once for every walker.
//
// WHY A MODULE OF ITS OWN. Four files walk the same body: the static walk (extract-fixture.mjs), the text comparison of
// the post-load pass (post-load-own-text.mjs), and the two walkers that run inside the browser (post-load-extract.mjs
// and bidi-bake.mjs). The browser's facts are written onto the static tree path for path, so all of them must stop at the
// same level or `mappingMismatch` refuses the page. Each file used to write its own `5`; a change in one of them would
// have switched the browser passes off without a word.
//
// WHY 12. With 5, elements on the sixth level and below were never extracted: css-color/clip-opacity-out-of-flow lost
// both of its out-of-flow boxes and css-break/block-end-aligned-abspos-with-overflow both of its squares. The deepest
// document among the scored tests (selectors/dir-style-01a, eight nested <span>s) has ten levels; 12 leaves two spare.
// The limit itself stays: it keeps a pathological page from producing an unbounded document.
export const BODY_WALK_MAX_DEPTH = 12;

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
