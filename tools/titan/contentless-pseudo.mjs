// tools/titan/contentless-pseudo.mjs — ::before and ::after without content make no box (wave 60).
//
// css-content-3 §2: `content` starts as `normal`, which computes to `none` on ::before and ::after, and then the
// pseudo-element is not generated. `*::before { box-sizing: border-box }` stands on most pages of the web; it gave
// every element two empty boxes, which took cells and gaps in flex and grid containers.
// An empty string does make a box. ::marker, ::first-letter and ::first-line do not depend on `content`.

const NO_BOX = new Set(['none', 'normal', 'initial', 'unset', 'revert', 'revert-layer']);

/** Take the bags out of `pseudo` that generate nothing; returns the same object. */
export function dropContentless(pseudo) {
  for (const name of ['before', 'after']) {
    if (!pseudo[name]) continue;
    const content = pseudo[name].content;
    if (content === undefined || NO_BOX.has(String(content).trim().toLowerCase())) delete pseudo[name];
  }
  return pseudo;
}
