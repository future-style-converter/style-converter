// tools/titan/picture-place.mjs — a <picture> lends its place to its <img> (wave 60).
//
// WHY. `before <picture><source …><img …></picture> after` was drawn on three lines: no runtime knows <picture>, so it was
// a block. It is an inline element that only chooses the source of its <img> and has no picture of its own (HTML §4.8.1);
// the browser's sheet says nothing about it. So the <img> takes its place in the line, with the space that followed it.
// Runs after the passes that find a component by its path in the page.
//
// Kept as an element: one that a rule gave a box (it is `display: inline` then, unless the rule says otherwise), and one in
// a flex or grid container, where it is the item and the image is not (css-flexbox-1 §4).

import { INHERITED, displayOf } from './inline-pieces.mjs';

const ITEMS = /^(inline-)?(flex|grid)$/;

/** The one <img> that a plain <picture> holds, or null. */
function soleImage(c) {
  const shown = Object.values(c.children ?? {}).filter((k) => displayOf(k) !== 'none');
  const plain = !c._text && !c._pseudo && Object.entries(c.properties ?? {})
    .every(([name, value]) => INHERITED.has(name) || (name === 'display' && value === 'inline'));
  return plain && shown.length === 1 && shown[0]._tag === 'img' ? shown[0] : null;
}

/** Put the images in place below `components`; `host` is the component around them. Returns how many <picture>s changed. */
export function placePictures(components, host = null) {
  let placed = 0;
  for (const [id, c] of Object.entries(components ?? {})) {
    placed += placePictures(c.children, c);
    if (c._tag !== 'picture' || ITEMS.test(displayOf(host ?? {}) ?? '')) continue;
    const img = soleImage(c);
    if (img) {
      const { _role, ...rest } = img;
      components[id] = { ...rest, ...(c.id ? { id } : {}), ...(c._role ? { _role: c._role } : {}) };
    } else if (!displayOf(c)) c.properties = { ...c.properties, display: 'inline' };
    else continue;
    placed += 1;
  }
  return placed;
}
