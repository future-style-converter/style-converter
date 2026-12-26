// tools/titan/top-layer-bake.test.mjs — wave 58: open dialogs and popovers as ordinary boxes.
import { test, after } from 'node:test';
import assert from 'node:assert/strict';
import { delivered, skipLive, everyComponent } from './live-corpus.testlib.mjs';
import { closePostLoadBrowser } from './post-load-extract.mjs';
import { viewTransitionBakeFixture, closeViewTransitionBakeBrowser } from './view-transition-bake.mjs';

after(async () => { await closePostLoadBrowser(); await closeViewTransitionBakeBrowser(); });
const OVERLAY = 'css/css-position/overlay/overlay';

const DIALOG = `${OVERLAY}-transition-dialog.html`;
test('corpus: a modal dialog is a centred box over its backdrop', skipLive(DIALOG), async () => {
  const { outcome, fixture, all } = await delivered(DIALOG);
  assert.equal(outcome.status, 'extracted');
  assert.equal(fixture._wpt.postLoadExtracted, true);
  const [paper, veil, box] = all;
  assert.equal(fixture.components['overlay__overlay-transition-dialog__body'].properties['background-color'], 'rgb(229, 229, 229)', 'the frame');
  assert.deepEqual([paper.properties['background-color'], paper.properties['z-index']], ['rgb(255, 255, 255)', '-1']);
  assert.equal(veil.properties['background-color'], 'rgba(0, 0, 0, 0.1)');
  assert.deepEqual([veil.properties.width, veil.properties.height], ['358px', '568px']);
  assert.equal(box._text, 'dialog');
  assert.equal(box.properties.position, 'absolute');
  assert.equal(box.properties['border-top-style'], 'solid');
  // Centred: the box and its two equal sides fill the page.
  const n = (k) => Number.parseFloat(box.properties[k]);
  const outer = n('width') + 2 * n('padding-left') + 2 * n('border-left-width');
  assert.ok(Math.abs(2 * (n('left') + (n('margin-left') || 0)) + outer - 358) <= 1);
});

const CLOSED = `${OVERLAY}-button-appearance.html`;
test('corpus: a popover that was closed again is not drawn', skipLive(CLOSED), async () => {
  const { all } = await delivered(CLOSED);
  assert.equal(all.find((c) => c._text === 'popover').properties.display, 'none');
});

const HELD = `${OVERLAY}-transition-backdrop-entry.html`;
test('corpus: a popover that is displayed, hidden and not yet on top stays hidden', skipLive(HELD), async () => {
  const { outcome, all } = await delivered(HELD);
  assert.equal(outcome.status, 'extracted');
  const box = all.find((c) => c.properties['border-top-style'] === 'solid');
  assert.equal(box.properties.visibility, 'hidden', 'its white box and black border are not painted');
});

const FADED = 'css/css-pseudo/backdrop-animate-002.html';
test('corpus: an animated backdrop ships the value it has', skipLive(FADED), async () => {
  const { all } = await delivered(FADED);
  const veil = all.find((c) => c.properties.opacity === '0.1');
  assert.equal(veil.properties['background-color'], 'rgb(0, 128, 0)');
});

for (const which of ['new', 'old']) {
  const rel = `css/css-view-transitions/dialog-in-top-layer-during-transition-${which}.html`;
  test(`corpus: the ${which} pictures of a dialog and its backdrop are baked`, skipLive(rel), async () => {
    const { fixture } = await delivered(rel);
    const outcome = await viewTransitionBakeFixture(fixture, rel);
    assert.equal(outcome.status, 'baked', outcome.reason);
    const inks = everyComponent(fixture.components).map((c) => c.properties['background-color']);
    assert.ok(inks.includes('rgb(144, 238, 144)') && inks.includes('rgb(128, 128, 128)'), inks.join(' '));
    assert.equal(fixture._wpt.postLoadExtracted, true);
  });
}

const HUNG = 'css/css-anchor-position/anchor-center-visibility-change.html';
test('corpus: popovers opened in turn hang on their anchor', skipLive(HUNG), async () => {
  const { outcome, all } = await delivered(HUNG);
  assert.equal(outcome.status, 'extracted', outcome.reason);
  assert.equal(all.filter((c) => c.properties.position === 'absolute' && c.properties.display === 'block').length >= 3, true);
});
