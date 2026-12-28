// tools/titan/box-sizing-inherit.mjs — `box-sizing: inherit` as the value it stands for (wave 60).
//
// WHY. `html { box-sizing: border-box } *, *::before { box-sizing: inherit }` is one of the two usual resets. The
// property does not inherit by itself, the converter has no `inherit` for it, and the runtimes got an unknown
// declaration on every element: table columns and lines of text were given up because of it.

const DEFERS = /^inherit$/i;

/**
 * @param {string|undefined} own    the element's cascaded value
 * @param {Array<() => string|undefined>} above the cascaded values of its ancestors, nearest first, <html> last
 */
export function usedBoxSizing(own, above) {
  if (own === undefined || !DEFERS.test(own)) return own;
  for (const value of above) {
    const v = value();
    if (v === undefined) break;                                // the parent has the initial value
    if (!DEFERS.test(v)) return v;
  }
  return 'content-box';
}

/** The same for one element with its generated boxes, whose parent is the element. */
export function settleBoxSizing(props, pseudo, above) {
  const used = usedBoxSizing(props['box-sizing'], above);
  if (used !== undefined) props['box-sizing'] = used;
  for (const bag of Object.values(pseudo ?? {})) {
    if (DEFERS.test(bag['box-sizing'] ?? '')) bag['box-sizing'] = used ?? 'content-box';
  }
}
