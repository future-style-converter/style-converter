// tools/titan/ua-header-cell.mjs — the browser's own style for `<th>`, wave 58 L17.
//
// THE DEFECT, seen in selectors/invalidation/nth-child-of-attr-largedom: the
// "#" of the header cell was regular and at the left on both phones. The web
// runtime makes a real `<th>` and gets the style from the browser.
//
// HTML Rendering §15.3.8: `th { font-weight: bold }`, and `text-align` is
// centred unless an ancestor sets it, which the cell then inherits.

const has = (bag, ...names) => names.some((n) => bag?.[n] !== undefined);

/** Does the nearest box that says anything about it give the text a side? `start` is what every element begins with
 *  (quirks mode writes it on a table), and not a side somebody chose. */
const aligned = (bags) => {
  const bag = bags.find((b) => has(b, 'text-align', 'all'));
  return !!bag && !/^(?:start|initial)$/i.test(bag['text-align'] ?? '');
};

/** The declarations to add to a `<th>` bag, or null. `ancestorBags` are the
 *  declarations of the boxes around it, nearest first. */
export function uaHeaderCellProps(tag, props, ancestorBags) {
  if (tag !== 'th' || has(props, 'all')) return null;
  const out = {};
  if (!has(props, 'font-weight', 'font')) out['font-weight'] = 'bold';
  if (!has(props, 'text-align') && !aligned(ancestorBags)) out['text-align'] = 'center';
  return Object.keys(out).length ? out : null;
}
