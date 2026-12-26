// tools/titan/selection-ink-bake.mjs — wave 58: text a script selected is drawn in its `::selection` colour.
//
// css-text-decor/text-decoration-color-selection-pseudo-01 selects its whole page and colours it with
// `p::selection { color: green }`. A selection has no slot in a document, so the text shipped black and counted as
// delivered. Where ALL the text of an element is selected the highlight is simply the element's own ink (css-pseudo-4
// §3.5: the highlight's `color` is what its text and `currentcolor` decorations are drawn in), so it is written as such.
//
// NOT WRITTEN, and reported: text that is selected in part, and a highlight with a background of its own (it would need
// a box per line). The caller compares the pictures, so a colour that is not the whole difference is refused there.

/** PAGE FUNCTION (serialised). `{ inked }`, or `{ reason }` for a painted selection this cannot express. Selecting
 *  nothing, or text without an authored `::selection` colour, is `{ inked: 0 }`. The selection is removed after. */
export function writeSelectionInk() {
  const selection = window.getSelection();
  if (!selection || selection.isCollapsed) return { inked: 0 };
  const owners = new Map();                                // element → is its own text selected: all of it?
  const walk = document.createTreeWalker(document.body, NodeFilter.SHOW_TEXT);
  for (let node = walk.nextNode(); node; node = walk.nextNode()) {
    if (!node.data.trim() || /^(script|style)$/i.test(node.parentElement.tagName)) continue;
    const touched = selection.containsNode(node, true);
    if (!touched) continue;
    const el = node.parentElement;
    owners.set(el, (owners.get(el) ?? true) && selection.containsNode(node, false));
  }
  const inks = [];
  for (const [el, whole] of owners) {
    const lit = getComputedStyle(el, '::selection');
    const own = getComputedStyle(el);
    if (lit.color === own.color) continue;                 // no authored colour, or the same ink
    if (!/^(transparent|rgba\(0, 0, 0, 0\))$/.test(lit.backgroundColor)) return { reason: 'selection-background' };
    if (!whole) return { reason: 'selection-in-part' };
    inks.push([el, lit.color]);
  }
  for (const [el, color] of inks) el.style.color = color;
  if (inks.length) selection.removeAllRanges();
  return { inked: inks.length };
}
