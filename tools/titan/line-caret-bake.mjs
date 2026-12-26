// tools/titan/line-caret-bake.mjs — wave 58: the caret of a focused editable element, as the thin box it looks like.
//
// WHY. No runtime owns an insertion point, so the orange line before the word of selectors/caret-color-visited-inheritance
// was missing on all three. block-caret-bake.mjs draws the caret that is a filled box BEHIND a character; a bar or an
// underscore covers no character and needs no split of the text, only a box over the page.
//
// HOW. The caret is what disappears when its colour is made transparent. The page is photographed both ways; when the
// difference is one full rectangle of one colour, a box of that place and colour is laid over the page, and the picture
// must then be the first one again. A caret that blinks is looked for during one period: it is a caret either way.
import { PNG } from 'pngjs';
import { caretColors } from './block-caret-bake.mjs';

/** Chromium's caret is on for 500 ms and off for 500 ms. */
const LOOKS = 5, LOOK_MS = 130;

const picture = async (page) => Buffer.from(await page.screenshot({ type: 'png', fullPage: true }));

/** Where two pictures differ, when that is one completely filled rectangle of one colour in `a`: `{ x, y, w, h, color }`;
 *  null for equal pictures; `false` for any other difference. */
export function solidDifference(a, b) {
  const [p, q] = [PNG.sync.read(a), PNG.sync.read(b)];
  if (p.width !== q.width || p.height !== q.height) return false;
  const at = (img, i) => (img.data[i] << 16) | (img.data[i + 1] << 8) | img.data[i + 2];
  let [x0, y0, x1, y1, n, ink] = [Infinity, Infinity, -1, -1, 0, null];
  for (let y = 0; y < p.height; y++) {
    for (let x = 0; x < p.width; x++) {
      const i = (y * p.width + x) * 4;
      if (at(p, i) === at(q, i)) continue;
      if (ink !== null && ink !== at(p, i)) return false;               // two colours: no plain line
      ink = at(p, i); n++;
      x0 = Math.min(x0, x); y0 = Math.min(y0, y); x1 = Math.max(x1, x); y1 = Math.max(y1, y);
    }
  }
  if (!n) return null;
  const [w, h] = [x1 - x0 + 1, y1 - y0 + 1];
  if (w * h !== n) return false;                                       // holes: something else moved as well
  return { x: x0, y: y0, w, h, color: `rgb(${ink >> 16}, ${(ink >> 8) & 255}, ${ink & 255})` };
}

/** Does the page name two caret colours anywhere? Chromium 155 drops that form (css-ui-4 §5.2.1) and paints its own black
 *  bar, which is not what the author wrote. */
function namesTwoColours(components) {
  return Object.values(components ?? {}).some((c) =>
    caretColors(String(c.properties?.['caret-color'] ?? '')).length > 1 || namesTwoColours(c.children));
}

/** Lay the caret over the live page. True when the page was rewritten and must be read again; false leaves it as it was. */
export async function layCaret(page, fixture) {
  if (namesTwoColours(fixture.components)) return false;
  const has = await page.evaluate(() => {
    const el = document.activeElement;
    return !!el?.isContentEditable && getSelection().isCollapsed && getComputedStyle(el).caretShape !== 'block';
  });
  if (!has) return false;
  let shown = null, line = null;
  for (let look = 0; look < LOOKS && !line; look++) {
    if (look) await new Promise((r) => setTimeout(r, LOOK_MS));
    shown = await picture(page);
    const before = await page.evaluate(() => {
      const el = document.activeElement, style = el.getAttribute('style');
      el.style.setProperty('caret-color', 'transparent', 'important');
      return style;
    });
    const found = solidDifference(shown, await picture(page));
    await page.evaluate((v) => {
      const el = document.activeElement;
      if (v === null) el.removeAttribute('style'); else el.setAttribute('style', v);
    }, before);
    if (found === false) return false;
    line = found;
  }
  if (!line) return false;
  await page.evaluate((l) => {
    document.activeElement.blur();
    const div = document.createElement('titan-box');            // a name no `div { … }` rule of the test reaches
    const css = { visibility: 'visible', display: 'block', position: 'absolute', left: `${l.x}px`, top: `${l.y}px`,
      width: `${l.w}px`, height: `${l.h}px`, 'background-color': l.color };
    for (const [name, value] of Object.entries(css)) div.style.setProperty(name, value, 'important');
    document.body.append(div);
  }, line);
  if (solidDifference(shown, await picture(page)) === null) return true;
  await page.evaluate(() => document.body.lastElementChild.remove());  // not the same picture: leave no trace
  return false;
}
