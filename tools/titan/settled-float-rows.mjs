// tools/titan/settled-float-rows.mjs — floats that wrap onto a second row are
// placed where they landed. Wave 58 L17.
//
// THE HOLE. All three runtimes lay a run of floats out in ONE row, whatever
// the width (FloatRowPacking: the captured frames are narrower than the page,
// so only a clearing break starts a row there). Once the live pass has read a
// page the width IS known. css-anchor-position/anchor-center-overflow-001…004
// have six 98 px floats in a 358 px block: three in a row, not six.
//
// THE RULE. A block that holds nothing but left floats of one height, all sizes
// in px: the next float goes beside the last one while it fits, else to the
// left edge below them (CSS 2.1 §9.5.1). Where that makes more than one row,
// each float becomes a box at that place in its block. The block keeps the
// height 0 it has without the floats, unless what follows clears them: then it
// takes the height of the rows, which puts the follower at the same place.

const px = (v) => { const m = /^(-?\d+(?:\.\d+)?)px$/.exec(String(v ?? '')); return m ? Number(m[1]) : null; };
const kidsOf = (c) => Object.values(c.children ?? {});
const isZero = (v) => v === undefined || v === 'auto' || px(v) === 0;
const SIDES = { width: ['left', 'right'], height: ['top', 'bottom'] };

/** The margin box of a float on one axis in px, or null when a part is not in px. */
function outer(p, size) {
  let sum = px(p[size]);
  for (const side of SIDES[size]) {
    const parts = [`margin-${side}`, ...(p['box-sizing'] === 'border-box' ? [] : [`padding-${side}`, `border-${side}-width`])];
    for (const name of parts) {
      const v = px(p[name]);
      if (sum === null || v === null) return null;
      sum += v;
    }
  }
  return sum;
}

/** Rows of `[x, y]` for the floats of a block, or null when it is not this shape. */
function placesOf(block) {
  const p = block.properties ?? {}, width = px(p.width), kids = kidsOf(block);
  if (width === null || px(p.height) !== 0 || p.display !== 'block' || p.position !== 'static') return null;
  if (block._text || block._runs || block._pseudo || kids.length < 2) return null;
  if (!['float', 'columns', 'column-count', 'column-width', 'writing-mode'].every((k) => p[k] === undefined)) return null;
  const boxes = [];
  for (const { properties: q = {} } of kids) {
    if (q.float !== 'left' || q.clear !== undefined || !['static', 'relative'].includes(q.position)) return null;
    if (![q.top, q.left, q.right, q.bottom].every(isZero)) return null;
    const w = outer(q, 'width'), h = outer(q, 'height');
    if (w === null || h === null || h <= 0 || h !== (boxes[0]?.h ?? h)) return null;
    boxes.push({ w, h });
  }
  let x = 0, row = 0;
  const places = boxes.map(({ w, h }) => {
    if (x > 0 && x + w > width + 0.01) { x = 0; row++; }
    const at = [x, row * h];
    x += w;
    return at;
  });
  return row > 0 ? { places, height: (row + 1) * boxes[0].h } : null;
}

const add = (a, b) => `${Number((a + (px(b) ?? 0)).toFixed(2))}px`;

/** Places such floats, in place; returns how many blocks were changed. */
export function placeWrappedFloats(components) {
  let done = 0;
  const level = (siblings) => siblings.forEach((block, i) => {
    level(kidsOf(block));
    const found = placesOf(block);
    if (!found) return;
    const next = siblings[i + 1], clears = ['both', 'left'].includes(next?.properties?.clear);
    if (next && !clears) return;                            // what follows would stand beside the floats
    const p = block.properties;
    kidsOf(block).forEach((float, k) => {
      const q = float.properties;
      delete q.float;
      Object.assign(q, { position: 'absolute', left: add(found.places[k][0], p['padding-left']), top: add(found.places[k][1], p['padding-top']) });
    });
    block.properties = { ...p, position: 'relative', ...(clears ? { height: `${found.height}px` } : {}) };
    done++;
  });
  level(Object.values(components ?? {}));
  return done;
}
