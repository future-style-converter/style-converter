// tools/titan/vt-auto-names.test.mjs — pages whose view-transition groups are named by the browser are baked (wave 57 L13 U4).
import test from 'node:test';
import assert from 'node:assert/strict';
import { existsSync, readFileSync } from 'node:fs';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
import { AUTO_NAME_LAUNCH_ARG, declaresAutoName, groupNamesOf, inPaintOrder, withGroupNames } from './vt-auto-names.mjs';
import { BROWSER_LAUNCH_ARGS } from './capture-browser-ref.mjs';
import { extractFixture } from './extract-fixture.mjs';
import { closePostLoadBrowser, postLoadAugmentFixture } from './post-load-extract.mjs';
import { closeViewTransitionBakeBrowser, viewTransitionBakeFixture } from './view-transition-bake.mjs';

// Corpus pins skip on a checkout without the WPT corpus and its bucket index; the browser pin also needs POST_LOAD_E2E=1.
const HERE = dirname(fileURLToPath(import.meta.url));
const WPT_DIR = process.env.WPT_DIR ?? join(HERE, '..', 'wpt');
const DIR = 'css/css-view-transitions';
const haveCorpus = existsSync(join(WPT_DIR, DIR));
const ready = haveCorpus && existsSync(join(HERE, 'wpt-buckets.json')) && process.env.POST_LOAD_E2E === '1';

test('the switch stays out of the reference browser', () => {
  assert.equal(BROWSER_LAUNCH_ARGS.some((a) => a.includes('blink-features')), false);
  assert.doesNotMatch(readFileSync(join(HERE, 'capture-browser-ref.mjs'), 'utf8'), /AutoName|vt-auto-names/);
  // The shared list is copied when the bake adds the switch, never pushed to; and only for a page that needs it.
  const bake = readFileSync(join(HERE, 'view-transition-bake.mjs'), 'utf8');
  assert.match(bake, /args: \[\.\.\.BROWSER_LAUNCH_ARGS, \.\.\.\(extraArg \? \[extraArg\] : \[\]\)\]/);
  assert.match(bake, /getBrowser\(autoNames \? AUTO_NAME_LAUNCH_ARG : undefined\)/);
  assert.doesNotMatch(bake, /BROWSER_LAUNCH_ARGS\.(push|splice|unshift)/);
  assert.match(AUTO_NAME_LAUNCH_ARG, /^--enable-blink-features=/);
});

test('declaresAutoName: the keyword as a value, not in a comment or a longer name', () => {
  assert.equal(declaresAutoName('.a { view-transition-name: auto; }'), true);
  assert.equal(declaresAutoName('<div style="view-transition-name:AUTO">'), true);
  for (const no of ['view-transition-name: autobus', 'view-transition-name: auto-1', 'view-transition-name: match-element',
    '/* view-transition-name: auto */', '<!-- view-transition-name: auto -->', '::view-transition-new(a) { width: auto }']) {
    assert.equal(declaresAutoName(no), false, no);
  }
});

test('declaresAutoName: several comments, and one that is never closed', () => {
  const rule = 'view-transition-name: auto';
  assert.equal(declaresAutoName(`<!-- a --><style>.a { ${rule} }</style><!-- b -->`), true);
  assert.equal(declaresAutoName(`<!-- a <!-- ${rule} --> <p>`), false);
  assert.equal(declaresAutoName(`<p> <!-- once: ${rule}`), false);
});

test('declaresAutoName: exactly three pages at the top of the section', { skip: !haveCorpus }, () => {
  const on = ['auto-name', 'auto-name-from-id', 'auto-name-from-id-shadow'];
  const off = ['match-element-name', 'escaped-name', 'content-with-transform-new-image'];
  const read = (n) => declaresAutoName(readFileSync(join(WPT_DIR, DIR, `${n}.html`), 'utf8'));
  assert.deepEqual([...on, ...off].filter(read), on);
});

test('groupNamesOf: the root groups in order, nothing from elsewhere, null when unusable', () => {
  const group = (name) => ({ pseudoType: 'view-transition-group', pseudoIdentifier: name, pseudoElements: [{ pseudoType: 'view-transition-image-pair', pseudoIdentifier: name }] });
  const doc = (names, extra = []) => ({ children: [{ nodeName: 'HTML', children: extra, pseudoElements: [{ pseudoType: 'view-transition', pseudoElements: names.map(group) }] }] });
  assert.deepEqual(groupNamesOf(doc(['-ua-auto-4F-3', '-ua-auto-4F-2'])), ['-ua-auto-4F-3', '-ua-auto-4F-2']);
  assert.equal(groupNamesOf(doc([], [{ nodeName: 'BODY', pseudoElements: [group('scoped')] }])), null);
  assert.equal(groupNamesOf(doc(['a', 'b!'])), null);     // would need escaping in the bake's selectors
  assert.equal(groupNamesOf({ children: [] }), null);
});

test('withGroupNames: the keyword goes, the list order is the paint order, null changes nothing', () => {
  const walk = { active: true, groups: [{ name: 'auto', documentIndex: 5 }, { name: 'x', documentIndex: -1 }, { name: 'y', documentIndex: -1 }] };
  assert.equal(withGroupNames(walk, null, true), walk);
  assert.deepEqual(withGroupNames(walk, ['y', 'x'], true),
    { active: true, opaqueBackdrop: true, groups: [{ name: 'x', documentIndex: 1 }, { name: 'y', documentIndex: 0 }] });
});

test('browser: the three pages bake to two squares beside each other on purple', { skip: !ready }, async () => {
  try {
    for (const name of ['auto-name', 'auto-name-from-id', 'auto-name-from-id-shadow']) {
      const rel = `${DIR}/${name}.html`;
      const { fixture } = await extractFixture(rel);
      await postLoadAugmentFixture(fixture, rel);
      const outcome = await viewTransitionBakeFixture(fixture, rel);
      assert.equal(outcome.status, 'baked', `${name}: ${outcome.reason}`);
      assert.equal(outcome.frameRing, 'rgb(102, 51, 153)');
      const [backdrop, ...groups] = Object.values(fixture.components[`${name}__vt`].children);
      assert.equal(backdrop.properties['background-color'], 'rgb(102, 51, 153)');
      const seen = groups.map((g) => [g.properties.transform, Object.values(g.children)[0].properties['background-color']]);
      assert.deepEqual(seen.sort(), [['matrix(1, 0, 0, 1, 0, 50)', 'rgb(0, 128, 0)'], ['matrix(1, 0, 0, 1, 100, 50)', 'rgb(255, 255, 0)']]);
      // The invented names are random: one in the document would change it on every run.
      assert.doesNotMatch(JSON.stringify(fixture), /-ua-/);
    }
  } finally { await closePostLoadBrowser(); await closeViewTransitionBakeBrowser(); }
});

test('wave 59: groups follow the paint order the browser reports, not the document (css-tags-paint-order)', () => {
  // The names as the debugging protocol lists them: #one has `z-index: 1`.
  const names = ['root', 'two', 'three', 'hidden', 'one'];
  const walk = { active: true, groups: ['root', 'one', 'two', 'three', 'hidden'].map((name, i) => ({ name, documentIndex: i * 3 })) };
  const order = (w) => [...w.groups].sort((a, b) => a.documentIndex - b.documentIndex).map((g) => g.name);
  assert.deepEqual(order(inPaintOrder(walk, names)), names);
  assert.equal(inPaintOrder(walk, null), walk);
  // A group whose element is gone has its place in the list; one the list does not know goes behind.
  const gone = inPaintOrder({ active: true, groups: [{ name: 'one', documentIndex: -1 }, { name: 'x', documentIndex: 2 }] }, names);
  assert.deepEqual(gone.groups.map((g) => g.documentIndex), [4, 7]);
});

test('wave 59: css-tags-paint-order is baked with the first box on top', { skip: !ready }, async () => {
  const rel = `${DIR}/css-tags-paint-order.html`;
  const { fixture } = await extractFixture(rel);
  try {
    await postLoadAugmentFixture(fixture, rel);
    assert.equal((await viewTransitionBakeFixture(fixture, rel)).status, 'baked');
    const paints = JSON.stringify(fixture.components).match(/background-color":"rgb\((?:0, 128, 0|255, 255, 0|0, 0, 255)\)/g);
    assert.match(paints.at(-1), /0, 128, 0/);
  } finally { await closePostLoadBrowser(); await closeViewTransitionBakeBrowser(); }
});
