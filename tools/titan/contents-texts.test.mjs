// tools/titan/contents-texts.test.mjs — wave 57 lane L2 unit U4.
//
// The trees are the fixtures the extractor wrote for css-display/
// display-contents-inline-001, -inline-002, -before-after-001 and
// -whitespace-inside-inline (the `<p>` above each left out).

import test from 'node:test';
import assert from 'node:assert/strict';
import { joinContentsTexts } from './contents-texts.mjs';
import { piecesOf } from './inline-pieces.mjs';

/** Join one tree and hand it back. */
const joined = (components) => { joinContentsTexts({ components }); return components; };
const contents = (extra = {}, props = {}) => ({ properties: { display: 'contents', ...props }, ...extra });

test('U4 inline-001: P, A S and S become PASS, and the red border goes with the box', () => {
  const { x } = joined({ x: { properties: {}, _text: 'PS', _tag: 'span',
    _runs: [{ text: 'P' }, { child: 'x__0' }, { text: 'S' }],
    children: { x__0: { id: 'x__0', ...contents({ _text: 'AS' }, { border: '10px solid red' }) } } } });
  assert.deepEqual(x, { properties: {}, _tag: 'span', _text: 'PASS' });
});

test('U4 inline-002: the colour of the box-less element stays on its letters', () => {
  const { x } = joined({ x: { properties: {}, _text: 'PS', _tag: 'span',
    _runs: [{ text: 'P' }, { child: 'x__0' }, { text: 'S' }],
    children: { x__0: { id: 'x__0', properties: { color: 'red' }, _tag: 'span',
      children: { x__0__0: { id: 'x__0__0', ...contents({ _text: 'AS' }, { color: 'black' }) } } } } } });
  // The red span held nothing else, so it takes the used colour itself.
  assert.deepEqual(x.children.x__0, { id: 'x__0', properties: { color: 'black' }, _tag: 'span', _text: 'AS' });
  assert.deepEqual(x._runs, [{ text: 'P' }, { child: 'x__0' }, { text: 'S' }]);
});

test('U4: before and after text join in reading order, at any depth', () => {
  const pseudo = (which, text) => ({ _pseudo: { [which]: { properties: { content: `"${text}"` }, _text: text,
    _lossy: true, _lossyReasons: ['generated-content-baked'] } } });
  const { x } = joined({ x: { properties: {}, children: {
    a: contents({ children: { a0: contents(pseudo('before', 'P')) } }),
    b: contents(),
    c: contents(pseudo('before', 'A')),
    d: contents({ _text: 'S', _runs: [{ text: 'S' }, { child: 'd0' }], children: { d0: contents(pseudo('after', 'S')) } }),
  } } });
  assert.deepEqual(x, { properties: {}, _text: 'PASS' });
});

test('U4 first-line-002: a plain span in the same state is the same text', () => {
  const { x } = joined({ x: { properties: { width: '358px' }, children: {
    a: { ...contents({ _text: 'P' }, { color: 'green' }), _tag: 'span' },
    // The live-page pass wrote the start values of its box down as well.
    b: { properties: { color: 'green', position: 'static', 'margin-top': '0px', 'border-top-style': 'none',
      'border-top-width': '0px', 'border-top-color': 'rgb(0, 128, 0)' }, _text: 'ASS', _tag: 'span' } } } });
  // The block has a box to paint, so the colour stays on the letters.
  assert.deepEqual(x, { properties: { width: '358px' },
    children: { x__join0: { id: 'x__join0', properties: { color: 'green' }, _text: 'PASS', _tag: 'span' } } });
});

test('U4 dynamic-before-after-001: two spellings of one colour still make one line', () => {
  const { x } = joined({ x: { properties: {}, children: {
    a: contents({ _text: 'PA' }, { color: 'green' }), b: contents({ _text: 'SS' }, { color: 'rgb(0, 128, 0)' }) } } });
  assert.deepEqual([x.properties, x._text, x._runs], [{ color: 'green' }, 'PA', [{ text: 'PA' }, { child: 'x__join1' }]]);
  assert.equal(x.children.x__join1._text, 'SS');
});

test('U4: white space between the pieces survives once', () => {
  const { x } = joined({ x: { properties: {}, children: {
    a: contents({ _text: 'one', _role: 'ws-after' }), b: contents({ _text: 'two' }, { color: 'green' }) } } });
  assert.deepEqual(x._runs, [{ text: 'one ' }, { child: 'x__join1' }]);
  assert.deepEqual(x.children.x__join1, { id: 'x__join1', properties: { color: 'green' }, _text: 'two', _tag: 'span' });
});

test('U4: what is not one line of text stays as it was', () => {
  const kid = contents({ _text: 'A' });
  const untouched = (x) => { const before = JSON.stringify(x); joined({ x }); assert.equal(JSON.stringify(x), before); };
  // Each piece would be an item or a cell of its own.
  for (const display of ['flex', 'inline-grid', 'table', 'table-row']) {
    untouched({ properties: { display }, _text: 'P', _runs: [{ text: 'P' }, { child: 'k' }], children: { k: kid } });
  }
  // A block beside it, a property this module does not know, a boxed ::before.
  untouched({ properties: {}, children: { k: kid, b: { properties: {}, _text: 'block' } } });
  untouched({ properties: {}, children: { k: contents({ _text: 'A' }, { 'counter-increment': 'c' }), l: kid } });
  untouched({ properties: {}, children: { l: kid, k: contents({ _text: 'A',
    _pseudo: { before: { properties: { content: '"x"', padding: '1px' }, _text: 'x' } } }) } });
  // An empty wrapper between two texts: nobody noted a white space in it (generated-space.test.mjs has the
  // one that held a space), so nothing may be glued over it.
  untouched({ properties: {}, _text: 'Foobar', _tag: 'span', _runs: [{ text: 'Foo' }, { child: 'k' }, { text: 'bar' }],
    children: { k: contents() } });
  // `all: initial` resets text state nobody here can see.
  assert.equal(piecesOf('k', contents({ _text: 'A' }, { all: 'initial' })), null);
});
