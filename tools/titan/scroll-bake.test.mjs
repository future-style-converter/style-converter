// tools/titan/scroll-bake.test.mjs — wave 58: scrolled boxes and boxes that hang on an anchor, as plain insets.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { PNG } from 'pngjs';
import { delivered, skipLive } from './live-corpus.testlib.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { unscrollPage } from './scroll-bake.mjs';

after(() => closePostLoadBrowser());
const px = (c, ...names) => names.map((n) => c.properties[n]);
const by = (all, color) => all.find((c) => c.properties['background-color'] === color);

const FLOATS = 'css/CSS2/floats-clear/clear-on-parent-and-child.html';
test('corpus: scrolled content is offset inside its clip', skipLive(FLOATS), async () => {
  const { outcome, fixture, all } = await delivered(FLOATS);
  assert.equal(outcome.status, 'extracted');
  assert.equal(outcome.rewritten, true, 'later passes must not open the authored page');
  assert.equal(fixture._wpt.postLoadExtracted, true);
  const box = all.find((c) => c.properties['overflow-y'] === 'hidden');
  for (const child of Object.values(box.children)) assert.equal(child.properties.position, 'absolute', 'floats and a box that clears them');
});

const CHAIN = 'css/css-anchor-position/anchor-scroll-chained-001.html';
test('corpus: boxes on a scrolled anchor stand where they were painted', skipLive(CHAIN), async () => {
  const { all } = await delivered(CHAIN);
  // The anchor is 230 px down a scroller at 200, and 20 px high.
  assert.deepEqual(px(by(all, 'rgb(0, 128, 0)'), 'top', 'left'), ['50px', '0px']);
  assert.deepEqual(px(by(all, 'rgb(0, 255, 0)'), 'top', 'left'), ['150px', '0px']);
});

const LOCAL = 'css/css-backgrounds/background-attachment-local/attachment-local';
test('corpus: a local background is a box behind the content', skipLive(`${LOCAL}-clipping-color-6.html`), async () => {
  const { outcome, all } = await delivered(`${LOCAL}-clipping-color-6.html`);
  assert.equal(outcome.status, 'extracted');
  const ground = by(all, 'rgb(0, 128, 0)');
  // The content area starts 40 px in and has moved up by 15; the box ends where the scroller cuts it.
  assert.deepEqual(px(ground, 'top', 'left', 'width', 'height'), ['25px', '40px', '200px', '255px']);
  assert.ok(all.indexOf(ground) < all.findIndex((c) => c._text === 'Test'), 'drawn before the text');
});

test('corpus: a local picture of a scrolled box is an ordinary one, moved', skipLive(`${LOCAL}-positioning-4.html`), async () => {
  const { all } = await delivered(`${LOCAL}-positioning-4.html`);
  // An rtl scroller starts at its right end; `-10px` and not `-9px`: scroll anchoring must not correct the offset.
  assert.deepEqual(px(all[0], 'background-attachment', 'background-position'), ['scroll', '-10px -10px']);
  const corner = await delivered(`${LOCAL}-positioning-2.html`);
  assert.deepEqual(px(corner.all[0], 'background-position'), ['178px 278px'], '100% 100% of the scrollable area');
});

const PLAIN = 'css/css-backgrounds/background-attachment-local/attachment-local-clipping-color-5.html';
test('corpus: scrolled content without floats is offset inside its clip', skipLive(PLAIN), async () => {
  const { all } = await delivered(PLAIN);
  assert.deepEqual(px(Object.values(all[0].children)[0], 'position', 'top'), ['relative', '-15px']);
  assert.equal(all[0].properties['background-clip'], 'padding-box', 'also when a `background` shorthand said so');
});

const COLUMNS = 'css/css-overflow/column-style-change-triggers-relayout.html';
test('corpus: a scrolled column stands where it was painted', skipLive(COLUMNS), async () => {
  const { all } = await delivered(COLUMNS);
  assert.deepEqual(px(by(all, 'rgb(0, 128, 0)'), 'position', 'left', 'top'), ['absolute', '0px', '0px']);
});

test('corpus: a picture in a local background arrives as a picture', skipLive(`${LOCAL}-clipping-image-3.html`), async () => {
  const { all } = await delivered(`${LOCAL}-clipping-image-3.html`);
  assert.ok(all.some((c) => /^url\(data:image/.test(c.properties['background-image'] ?? '')));
  assert.ok(!JSON.stringify(all).includes('file:'));
});

test('corpus: the fixed picture of a scrolled box stays', skipLive('css/css-backgrounds/background-attachment-local/attachment-scroll-positioning-1.html'), async () => {
  const { all } = await delivered('css/css-backgrounds/background-attachment-local/attachment-scroll-positioning-1.html');
  assert.match(all[0].properties.background, /^url\(data:image.*no-repeat 100px 100px$/);
});

const ROWS = 'css/css-anchor-position/anchor-center-overflow-001.html';
test('corpus: floats in rows of three stay in rows', skipLive(ROWS), async () => {
  const { outcome, fixture } = await delivered(ROWS);
  assert.equal(outcome.status, 'extracted');
  const places = Object.values(Object.values(fixture.components)[0].children).map((c) => px(c, 'left', 'top').join(' '));
  assert.deepEqual(places, ['0px 0px', '98px 0px', '196px 0px', '0px 98px', '98px 98px', '196px 98px']);
});

const DOC = 'css/css-masking/clip-path/clip-path-on-fixed-position-scroll.html';
test('corpus: a scrolled document is still refused, by name', skipLive(DOC), async () => {
  const { outcome, fixture } = await delivered(DOC);
  assert.match(outcome.reason, /^scroll-offset-undeliverable \(the document\)$/);
  assert.notEqual(fixture._wpt.postLoadExtracted, true);
});

test('a rewritten page that looks different is refused', async () => {
  // A page whose photographs are given: only the comparison is under test.
  const shot = (ink) => {
    const png = new PNG({ width: 3, height: 2 });
    png.data.fill(255);
    for (let i = 0; i < ink; i++) png.data[i * 4] = 0;
    return PNG.sync.write(png);
  };
  const stub = (...shots) => ({ screenshot: async () => shots.shift(), evaluate: async () => ({ boxes: 1 }) });
  assert.equal(await unscrollPage(stub(shot(0), shot(2))), 'picture differs by 2 px');
  assert.equal(await unscrollPage(stub(shot(2), shot(2))), null);
});
