// tools/titan/vt-leading-overflow.mjs — wave 58: ink of a view-transition snapshot ABOVE or LEFT of its box.
//
// THE DEFECT. The bake's first pass moves one group to the canvas origin and looks for ink past the right and bottom
// edge of its window (probeSnapshotOverflow). Ink above or left of the box lies outside the picture there, so nothing
// noticed that css-view-transitions/capture-with-offscreen-child-translated has a green child 100 px above its blue box:
// the document shipped the blue square alone.
//
// THE THIRD SHOT. The same group once more, its window pushed into the bottom right corner: whatever is painted above or
// left of it is in the picture now. A leaf with such ink goes to the pass that measures snapshots in place
// (vt-ink-snapshots.mjs). When that pass declines, the first answer stands, so no test loses the bake it had.
import { PNG } from 'pngjs';

/** The shift that puts the window's far corner on the viewport's, or null when there is no room to look at. */
export function cornerOffset(win, viewport) {
  const dx = viewport.width - win.width, dy = viewport.height - win.height;
  if (!(dx > 0 || dy > 0) || dx < 0 || dy < 0) return null;
  return { x: win.offset.x + dx, y: win.offset.y + dy };
}

/** Painted pixels above or left of the window, in the two composites (black, white) of a corner shot. The alpha solve is
 *  probeSnapshotOverflow's: green channel, two backdrops. */
export function leadingInk(blackPng, whitePng, win, paintEpsilon) {
  const b = PNG.sync.read(blackPng), w = PNG.sync.read(whitePng);
  if (b.width !== w.width || b.height !== w.height) return 0;           // nothing can be claimed
  const x0 = b.width - win.width, y0 = b.height - win.height;
  let ink = 0;
  for (let y = 0; y < b.height; y++) {
    for (let x = 0; x < b.width; x++) {
      if (x >= x0 && y >= y0) continue;                                // the window itself
      const o = (y * b.width + x) * 4;
      if (1 - (w.data[o + 1] - b.data[o + 1]) / 255 > paintEpsilon) ink++;
    }
  }
  return ink;
}
