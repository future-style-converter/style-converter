// tools/titan/top-layer-bake.mjs — wave 58: pages that open a dialog or a popover.
//
// THE HOLE. An open modal dialog or popover, and its `::backdrop`, are painted above the page in the browser's top layer.
// No computed property of an element says so, so such pages were declined before a browser was started and shipped in
// their CLOSED state: no backdrop, no centred box, and a closed popover drawn as an ordinary line of text.
//
// THE FIX. The top layer is an order of painting, and plain CSS can say this one: the backdrop as a box over the page and
// the element as an absolutely positioned box over that. The live page is rewritten so (top-layer-page.mjs) and the
// ordinary structure extraction reads the result; closed boxes come out with their computed `display: none`.
//
// THE CHECK. The page is photographed before and after; unless the two pictures are the same, the old refusal stands.
import { inPageHoldTopLayer, inPageLowerTopLayer } from './top-layer-page.mjs';

/** Pixels at the four corners of a focus ring that Chromium rounds and a plain outline does not. */
const RING_CORNERS = 12;

const picture = async (page) => Buffer.from(await page.screenshot({ type: 'png', fullPage: true }));

/** Install what these tests wait for, before navigation: the helpers of /common/, which the corpus mirror lacks. */
export async function prepareTopLayerPage(page) {
  // Imported here, not above: that module reads the post-load module, which reads this one.
  const { REFTEST_WAIT_SHIM } = await import('./view-transition-bake.mjs');
  await page.evaluateOnNewDocument(REFTEST_WAIT_SHIM);
}

/** Wait for the test to say it is done, then hold it there. False when it never does. */
export async function settleTopLayerPage(page) {
  const done = await page.waitForFunction(() => !document.documentElement.classList.contains('reftest-wait'), { timeout: 3000 })
    .then(() => true, () => false);
  // A view transition still on is baked by its own pass; what is read here is the page it leads to.
  await page.evaluate(() => { document.activeViewTransition?.skipTransition(); });
  await page.evaluate(inPageHoldTopLayer);
  return done;
}

/** Rewrite `page` so that it looks the same with nothing in the top layer: `{ reason }` when that cannot be done, else
 *  `{ frame }`, the colour a full backdrop gives the frame around the page (null for none). */
export async function lowerTopLayer(page) {
  const before = await picture(page);
  const wrote = await page.evaluate(inPageLowerTopLayer);
  if (wrote.reason) return { reason: wrote.reason };
  const { differingPixels } = await import('./first-fragment-bake.mjs');
  const off = differingPixels(before, await picture(page));
  if (off > (wrote.ring ? RING_CORNERS : 0)) return { reason: `picture differs by ${off} px` };
  const { frameRingColor } = await import('./view-transition-bake.mjs');
  return { frame: wrote.whole ? frameRingColor(before) : null };
}

/** Write the frame colour where the runtimes read it, the same way as for a view transition's backdrop. */
export async function stampFrame(fixture, stem, frame) {
  const { applyFrameRingStamp } = await import('./view-transition-bake.mjs');
  applyFrameRingStamp(fixture, stem, frame);
}
