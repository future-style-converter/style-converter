// tools/titan/anchor-strip-places.test.mjs — wave 59: an anchored box in a cut containing block, or with a
// position-area, is written with its place in the UNCUT block. The rectangles are Chromium's for two pages of
// css-anchor-position; the page around them is a stand-in with the few members the reader asks for.
import test from 'node:test';
import assert from 'node:assert/strict';
import { mergePostLoadIntoFixture } from './post-load-extract.mjs';
import { applyStripPlaces, inPageStripPlaces } from './anchor-strip-places.mjs';

const rect = ([x, y, width, height]) => ({ left: x, top: y, right: x + width, bottom: y + height, width, height });
const element = (style, rects, over = {}) => ({ style, getClientRects: () => rects.map(rect), getAttribute: () => null,
  matches: (s) => s === over.selector, ...over });
const HORIZONTAL = { display: 'block', position: 'static', transform: 'none', writingMode: 'horizontal-tb',
  columnCount: 'auto', columnWidth: 'auto', positionArea: 'none' };

/** Run the in-page half on a stand-in page: `columns` has columns, `target` is the out-of-flow box. */
function measure(columns, target, rules) {
  const page = { document: { querySelectorAll: () => [columns, target], styleSheets: [{ cssRules: rules }] },
    window: { __outOfFlow: { 0: target } }, getComputedStyle: (el) => ({ ...HORIZONTAL, ...el.style }) };
  Object.assign(globalThis, page);
  try { return inPageStripPlaces(); } finally { for (const name of Object.keys(page)) delete globalThis[name]; }
}
const anchorRule = { selectorText: '.target', style: { cssText: 'top: anchor(--a1 top)' } };

/** anchor-position-multicol-nested-001: the inner containing block, 3px of border and 3px of padding on top. */
const nested = (selector = '.target') => {
  const cb = element({ position: 'relative', borderTopWidth: '3px', borderBottomWidth: '4px', borderLeftWidth: '1px' },
    [[170, 76, 60, 84], [240, 76, 60, 84], [330, 60, 60, 100], [400, 60, 60, 36]]);
  return element({ position: 'absolute', top: '66px', left: '11px' },
    [[182, 142, 20, 18], [252, 76, 20, 84], [342, 60, 20, 48]], { offsetParent: cb, selector });
};
const columns = element({ columnCount: '4' }, []);

test('nested-001: the block-end inset is written, the start inset from the border edge is not', () => {
  // 63px below the padding edge, as its anchor is; Chromium reports 66px. 297px of room - 63 - 150 = 84.
  assert.deepEqual(measure(columns, nested(), [anchorRule]), { 0: { top: 'auto', right: 'auto', bottom: '84px', left: '11px' } });
});

test('authored insets, a page without columns, an inset that is right: nothing is measured', () => {
  assert.deepEqual(measure(columns, nested('.other'), [anchorRule]), {});
  assert.deepEqual(measure(element({}, []), nested(), [anchorRule]), {});
  const right = nested();
  right.style.top = '63px';
  assert.deepEqual(measure(columns, right, [anchorRule]), {});
});

test('013: a position-area in a vertical block becomes insets of the containing block', () => {
  const cb = element({ position: 'relative', writingMode: 'vertical-rl' },
    [[8, 70, 90, 20], [8, 90, 100, 20], [8, 110, 100, 20], [8, 130, 100, 20]]);
  const target = element({ position: 'absolute', top: '0px', left: '0px', positionArea: 'end' },
    [[8, 100, 80, 10], [78, 120, 30, 10]], { offsetParent: cb });
  // 390px long: 110px before the box, 110px of box, 170px after it.
  const places = measure(columns, target, []);
  assert.deepEqual(places, { 0: { top: '10px', right: 'auto', bottom: 'auto', left: '170px' } });

  const records = [{ path: [0], tag: 'div', styles: { position: 'absolute', top: '0px', left: '0px', width: '110px', height: '10px' } }];
  assert.equal(applyStripPlaces(records, places), 1);
  const fixture = { _wpt: {}, components: { t__0: { properties: { position: 'absolute', 'position-area': 'end',
    'position-anchor': '--a', 'inline-size': '100%', 'block-size': '100%' } } } };
  mergePostLoadIntoFixture(fixture, 't', records);
  // `100%` was of the area; the area is gone, the px stays.
  assert.deepEqual(fixture.components.t__0.properties,
    { position: 'absolute', top: '10px', left: '170px', width: '110px', height: '10px' });
});
