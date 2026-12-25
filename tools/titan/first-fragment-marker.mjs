// tools/titan/first-fragment-marker.mjs — inline list items, for first-fragment-bake.mjs. Runs INSIDE the test page, on the
// `window.__ff` that installFirstFragment made; it may use no name from outside itself.
//
// `display: inline list-item` and `inline flow-root list-item` are not on the wire: the runtimes lost the marker, painted
// the element as a block over its neighbours and counted "1. 2." where such an element also counts ("1. 3."). On a page
// that is rewritten anyway the element can say all of it as text (WPT css-pseudo/first-letter-exclude-inline-marker).

/** Write every inline list item as plain inline content with its marker as text, and every number the list draws.
 *  `markers` is `{ elementNumber: text }`. Returns how many elements were written. */
export function writeInlineItems({ markers }) {
  const ff = window.__ff;
  let written = 0;
  for (const [n, text] of Object.entries(markers)) {
    const el = ff.els[n];
    const cs = getComputedStyle(el), inside = cs.listStylePosition === 'inside';
    if (el.localName === 'li' || !/\blist-item\b/.test(cs.display)) continue;
    if (!cs.display.startsWith('inline')) {
      // A block item that is no `<li>` is on the wire, but a native runtime gives its marker a line of its own as soon as
      // the item holds an element, and a first letter is one.
      if (!inside || !ff.letters?.some((l) => el.contains(l))) continue;
      el.style.display = 'block';
      el.prepend(text);
      el.normalize();
      written++;
      continue;
    }
    written++;
    if (inside) {
      // css-lists-3 §3.5: an inside marker is the first inline box of the item.
      ff.plain(el, text);
      continue;
    }
    // An outside marker hangs in front of the item and moves nothing: the same text, taken out of the line and pulled
    // back by its own width.
    const block = el.parentElement;
    const hang = document.createElement(ff.tag);
    hang.textContent = text;
    hang.style.cssText = 'position: absolute; white-space: pre';
    el.before(hang);
    const width = hang.getBoundingClientRect().width;
    hang.textContent = text.trimEnd();             // the trailing space is in the width already
    hang.style.cssText = `position: absolute; white-space: nowrap; margin-left: ${-width}px`;
    ff.plain(el, '');
    // The fixture says where such a box is, counted from its containing block, and that must be a box that starts where the
    // item starts on every runtime. Behind the list's own OUTSIDE marker it is the list item. An INSIDE marker is a part of
    // the item in a browser but stands beside its box on a native runtime, so there an inline block around the rest of the
    // line is the containing block. What is left in the line is one block in it: the native runtimes place the hanging
    // text and an element from the same corner, but not the hanging text and a bare text.
    let origin = block;
    if (getComputedStyle(block).listStylePosition === 'inside') {
      origin = document.createElement(ff.blockTag);
      origin.style.display = 'inline-block';
      hang.before(origin);
      while (origin.nextSibling) origin.append(origin.nextSibling);
    }
    origin.style.position = 'relative';
    const line = document.createElement(ff.blockTag);
    while (hang.nextSibling) line.append(hang.nextSibling);
    origin.append(line);
  }
  // HTML §4.4.8: `value` sets a list item's number. A list whose items hold list items skips numbers, and the runtimes
  // count `li` only, so a number that does not follow from the one before it is written down.
  for (const list of document.querySelectorAll('ol')) {
    let next = list.hasAttribute('start') ? list.start : 1;
    for (const li of list.children) {
      const drawn = markers[ff.els.indexOf(li)]?.match(/^(-?\d+)\. $/)?.[1];
      if (drawn === undefined) continue;            // no number to compare: not decimal, or no marker at all
      if (+drawn !== next && !list.reversed) li.value = +drawn;
      next = +drawn + 1;
    }
  }
  return written;
}
