// tools/titan/vt-over-page.mjs — wave 58: a view transition that leaves the PAGE itself in place.
//
// WHY. With `:root { view-transition-name: none }` the page keeps painting; only the named elements are taken out of it
// and shown through their snapshots, above everything (css-view-transitions-1 §3). The bake replaces the whole document
// by the pseudo tree, so it declined such a page and the document from before the transition shipped: a yellow square in
// css-view-transitions/hit-test-unpainted-element, a red one in its twin hit-test-unrelated-element.
//
// HOW. Every painted snapshot is measured where it stands (flatRects, the exact instrument of vt-ink-snapshots.mjs). In
// the live page the captured elements are then hidden, keeping their place, and each measured rectangle is put on top as
// an ordinary box. The ordinary structure extraction reads that page, so all of it is plain CSS on the wire.
//
// REFUSED, with the reason in the log: a snapshot that is no handful of flat rectangles, a group that shows its old and
// its new picture at once, and several groups of which one has lost its element (their order is unknown).
import { flatRects } from './vt-ink-snapshots.mjs';
import { deliverSettledPage } from './settled-page-extract.mjs';

/** The boxes to lay over the page, bottom first: `{ boxes }` or `{ refusal }`. `rules` are the bake's own answers. */
export async function boxesOverPage({ walk, shoot, tolerances, rules: { groupExists, leafPainted, leafOpacity } }) {
  const groups = walk.groups.filter((g) => groupExists(g));
  if (!groups.length) return { refusal: 'no groups' };
  if (groups.length > 1 && groups.some((g) => g.documentIndex < 0)) return { refusal: 'a group without a document position' };
  const boxes = [];
  if (walk.viewTransitionBackground) {
    boxes.push({ x: 0, y: 0, w: walk.scb.width, h: walk.scb.height, color: walk.viewTransitionBackground });
  }
  for (const g of [...groups].sort((a, b) => a.documentIndex - b.documentIndex)) {
    const painted = ['old', 'new'].filter((which) => leafPainted(g, g[which]));
    if (painted.length > 1) return { refusal: `'${g.name}' paints both leaves` };
    for (const which of painted) {
      const measured = flatRects(...await shoot(g.name, which), tolerances);
      if (measured.error) return { refusal: `${g.name}/${which}: ${measured.error}` };
      if (measured.coversAll) return { refusal: `${g.name}/${which}: picture was not isolated` };
      const opacity = leafOpacity(g, g[which]);
      for (const { rect, rgba } of measured.rects) {
        boxes.push({ ...rect, color: `rgba(${rgba.r}, ${rgba.g}, ${rgba.b}, ${Math.round(rgba.a * opacity * 1000) / 1000})` });
      }
    }
  }
  return { boxes };
}

/** PAGE FUNCTION (serialised). Hide the elements that hold one of `names`, subtree included, and append `boxes`. */
export function inPageLayOver({ names, boxes }) {
  const captured = [...document.querySelectorAll('body *')].filter((el) => names.includes(getComputedStyle(el).viewTransitionName));
  for (const root of captured) {
    for (const el of [root, ...root.querySelectorAll('*')]) el.style.setProperty('visibility', 'hidden', 'important');
  }
  for (const b of boxes) {
    const div = document.createElement('titan-box');            // a name no `div { … }` rule of the test reaches
    const css = { visibility: 'visible', display: 'block', position: 'absolute', 'z-index': '2147483647',
      left: `${b.x}px`, top: `${b.y}px`, width: `${b.w}px`, height: `${b.h}px`, 'background-color': b.color };
    for (const [name, value] of Object.entries(css)) div.style.setProperty(name, value, 'important');
    document.body.appendChild(div);
  }
}

/** Deliver the page with its snapshots laid over it. Returns the note for the log line; the fixture changes only when
 *  the note says `delivered`. */
export async function deliverOverPage({ page, walk, shoot, clear, tolerances, rules, fixture, testRel, testAbs }) {
  const found = await boxesOverPage({ walk, shoot, tolerances, rules });
  await clear();
  if (found.refusal) return `snapshots not laid over the page: ${found.refusal}`;
  const names = walk.groups.filter((g) => rules.groupExists(g)).map((g) => g.name);
  await page.evaluate(inPageLayOver, { names, boxes: found.boxes });
  return `${found.boxes.length} boxes over the page, ${await deliverSettledPage(page, fixture, testRel, testAbs)}`;
}
