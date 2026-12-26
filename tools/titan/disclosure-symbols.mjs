// tools/titan/disclosure-symbols.mjs — wave 57, lane L9 (U9).
//
// The triangle of the counter styles `disclosure-open` and `disclosure-closed`
// (css-counter-styles-3 §6.1). It is not a fixed symbol: a closed one points
// along the line, an open one along the block direction, so it follows the
// writing mode and the text direction of the element that shows it.
//
// The table below is Chrome's, read off the reference of css-counter-styles/
// counter-style-at-rule/disclosure-styles, which spells all twelve cases out.

/** Small black triangles, by the side they point to. */
const TRIANGLE = { right: '\u25b8', left: '\u25c2', down: '\u25be', up: '\u25b4' };

/** An `extends`-chain ends in one of these two names. */
export const isDisclosure = (name) => name === 'disclosure-open' || name === 'disclosure-closed';

/**
 * The triangle for one element.
 * @param name `disclosure-open` | `disclosure-closed`.
 * @param flow the element's `{ mode, rtl }`, see flowsOf; default: a
 *   left-to-right horizontal page.
 */
export function disclosureSymbol(name, flow = { mode: 'horizontal-tb', rtl: false }) {
  const vertical = /^(?:vertical|sideways|tb)/.test(flow.mode);
  // Open: towards the next line (down; or sideways, by the -rl / -lr suffix).
  if (name === 'disclosure-open') {
    if (!vertical) return TRIANGLE.down;
    return flow.mode.endsWith('-lr') ? TRIANGLE.right : TRIANGLE.left;
  }
  // Closed: towards the end of the line. `sideways-lr` lines run upwards.
  if (!vertical) return flow.rtl ? TRIANGLE.left : TRIANGLE.right;
  const down = flow.rtl === (flow.mode === 'sideways-lr');
  return down ? TRIANGLE.down : TRIANGLE.up;
}

/**
 * Writing mode and direction of every element, keyed by the fixture node and by
 * each of its pseudo bags (which inherit both). Both properties are inherited,
 * so they are collected walking down.
 */
export function flowsOf(components) {
  const flows = new Map();
  const visit = (map, above) => {
    for (const node of Object.values(map ?? {})) {
      if (!node || typeof node !== 'object') continue;
      const own = (key) => String(node.properties?.[key] ?? '').trim().toLowerCase();
      const flow = {
        mode: own('writing-mode') || above.mode,
        rtl: own('direction') ? own('direction') === 'rtl' : above.rtl,
      };
      flows.set(node, flow);
      for (const bag of Object.values(node._pseudo ?? {})) flows.set(bag, flow);
      visit(node.children, flow);
    }
  };
  visit(components, { mode: 'horizontal-tb', rtl: false });
  return flows;
}
