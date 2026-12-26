// tools/titan/scroll-bake.mjs — wave 58 (backlog 58.19): a page whose script scrolled a box.
//
// THE HOLE. A document has no scroll position. A page that ends scrolled was refused (`scroll-offset-undeliverable`), so
// it shipped as it looks before the scroll and was left out of the score.
//
// THE FIX. Scrolled content is content moved by a negative offset inside a clip, and that the wire can say. The live page
// is rewritten so that every scroller stands at 0 and its content is offset instead (scroll-bake-page.mjs), and the
// ordinary structure extraction reads the result.
//
// THE CHECK. The page is photographed before and after; unless the two pictures are the same the old refusal stands.
//
// NOT DONE: a scrolled DOCUMENT. The reference is photographed as a whole page, so what its offset means depends on that
// photograph.
import { inPageClipLocal, inPageUnscroll } from './scroll-bake-page.mjs';

const picture = async (page) => Buffer.from(await page.screenshot({ type: 'png', fullPage: true }));

/** Corners are photographed square. Chromium cuts a scrolled `local` content-area background with the box's own round
 *  corners although that area has moved (css-backgrounds/background-attachment-local/attachment-local-clipping-color-6,
 *  whose reference shows the straight edge css-backgrounds-3 §2.5 asks for), and it smooths the edge of a round clip
 *  differently than that of a round background. Neither says anything about where the content went. */
const SQUARE_ID = '__titanSquare';
const squareCorners = (page, on) => page.evaluate(({ id, show }) => {
  document.getElementById(id)?.remove();
  if (!show) return;
  const s = document.createElement('style');
  s.id = id;
  s.textContent = '* { border-radius: 0 !important; }';
  document.head.append(s);
}, { id: SQUARE_ID, show: on });

/** Returns null when `page` now looks the same without any scroll offset, else the reason it cannot. */
export async function unscrollPage(page) {
  // Imported here, not above: that module reads this one's caller, and an import cycle would run half of it.
  const { differingPixels } = await import('./first-fragment-bake.mjs');
  await page.evaluate(inPageClipLocal);
  await squareCorners(page, true);
  const before = await picture(page);
  await squareCorners(page, false);
  const wrote = await page.evaluate(inPageUnscroll);
  if (wrote.reason) return wrote.reason;
  await squareCorners(page, true);
  const off = differingPixels(before, await picture(page), true);
  await squareCorners(page, false);
  return off ? `picture differs by ${off} px` : null;
}
