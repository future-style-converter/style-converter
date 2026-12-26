// tools/titan/ink-colours.test.mjs — the two text colours a static read cannot know (wave 58, ink-colours.mjs).
// Real corpus data: the pages' own markup and the colours the browser reported for them on 2026-12-26.
import test from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';
import { shouldPostLoadExtract, overlayComputedOnComponent } from './post-load-extract.mjs';
import { inkNeedsBrowser, readLinkInk, visitedStyles } from './ink-colours.mjs';

const build = (css, body) => buildComponents(body, parseCss(css), 'page').components;

test('color: color-mix(currentcolor) opens the live pass (css-color/color-mix-currentcolor-nested-for-color-property)', () => {
  const page = build(`div { color: color-mix(in srgb, color-mix(in srgb, currentColor 50%, color(srgb 0 1 0)), white); }
    div > div { color: inherit; }`, '<div><div>This text should be a light blue-green</div></div>');
  assert.equal(inkNeedsBrowser(page), true);
  // The count that reaches the gate: one more gap of the static pass is enough (route 2).
  assert.equal(shouldPostLoadExtract([], 0), false);
  assert.equal(shouldPostLoadExtract([], 1), true);
});

test('currentcolor alone, or in another property, needs no browser', () => {
  // css-color/color-mix-currentcolor-001: the background is worked out by the runtimes (StaticColorMix).
  assert.equal(inkNeedsBrowser(build('div { color: green; background: color-mix(in srgb, currentcolor 50%, white) }',
    '<div>x</div>')), false);
  assert.equal(inkNeedsBrowser(build('div { color: currentcolor }', '<div>x</div>')), false);
});

// css-color/color-mix-currentcolor-visited: `a { color: red; background: color-mix(in srgb, currentcolor, white 75%) }
// a:visited { color: green }` around `<a href="">`.
const VISITED = {
  read: { color: 'rgb(255, 0, 0)', 'background-color': 'color(srgb 1 0.75 0.75)', 'text-decoration-color': 'rgb(255, 0, 0)' },
  drawn: { color: 'rgb(0, 128, 0)', 'background-color': 'color(srgb 1 0.75 0.75)', 'text-decoration-color': 'rgb(255, 0, 0)' },
  mixed: { color: 'rgb(0, 128, 0)', 'background-color': 'color(srgb 0.75 0.875 0.75)', 'text-decoration-color': 'rgb(0, 128, 0)' },
};

test('a visited link: the drawn colour, and what follows from it, replace what script read', () => {
  assert.deepEqual(visitedStyles(VISITED.read, VISITED.drawn, VISITED.mixed), {
    color: 'rgb(0, 128, 0)', 'background-color': 'color(srgb 0.75 0.875 0.75)', 'text-decoration-color': 'rgb(0, 128, 0)',
  });
});

test('readLinkInk asks the protocol for links to the page itself only', async () => {
  let sessions = 0;
  const page = {
    createCDPSession: async () => ({
      send: async (method) => {
        if (method === 'Runtime.evaluate') return { result: { objectId: 'o' } };
        if (method === 'DOM.requestNode') return { nodeId: 1 };
        if (method !== 'CSS.getComputedStyleForNode') return {};
        return { computedStyle: Object.entries(VISITED.drawn).map(([name, value]) => ({ name, value })) };
      },
      detach: async () => {},
      opened: ++sessions,
    }),
    evaluate: async () => ({ '0': VISITED.mixed }),
  };
  const other = { path: [1], link: 'other', styles: { color: 'rgb(0, 0, 238)' } };
  await readLinkInk(page, [other]);
  assert.equal(sessions, 0, 'whether another address was opened before must not change a fixture');
  const self = { path: [0], link: 'self', styles: { ...VISITED.read } };
  await readLinkInk(page, [self, other]);
  assert.equal(self.styles.color, 'rgb(0, 128, 0)');
  assert.equal(other.styles.color, 'rgb(0, 0, 238)');
});

test('selectors/has-visited: a link in a coloured parent keeps the colour the page paints', () => {
  // `<div><a href="">visited link</a></div>` with `div:has(a) { color: green }`: the <a> has no colour of its own in
  // the static bake, so its words came out in the parent's green.
  const link = { _tag: 'a', properties: {} };
  overlayComputedOnComponent(link, { color: 'rgb(85, 26, 139)' }, { parentStyles: { color: 'rgb(0, 128, 0)' }, link: 'self' });
  assert.equal(link.properties.color, 'rgb(85, 26, 139)');
  // Every other tag the browser colours keeps the old rule: the difference is not an author's.
  const button = { _tag: 'button', properties: {} };
  overlayComputedOnComponent(button, { color: 'rgb(0, 0, 0)' }, { parentStyles: { color: 'rgb(0, 128, 0)' }, link: 'self' });
  assert.equal('color' in button.properties, false);
});
