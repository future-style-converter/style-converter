// tools/titan/legacy-centre.test.mjs — `<center>` moves a sized box, not only the text in it.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { buildComponents, parseCss } from './extract-fixture.mjs';

const inner = (html, css = '') => {
  const c = buildComponents(`<body>${html}</body>`, parseCss(css), 't').components.t__0;
  return Object.values(c.children)[0].properties;
};

test('the wrapper of an old mail stands in the middle', () => {
  for (const html of ['<center><div style="width:200px">w</div></center>', '<div align="center"><div style="width:200px">w</div></div>']) {
    const p = inner(html);
    assert.deepEqual([p['margin-left'], p['margin-right']], ['auto', 'auto'], html);
  }
});

test('a box without a width and a floating one are left alone', () => {
  assert.equal(inner('<center><div style="color:red">w</div></center>')['margin-left'], undefined);
  assert.equal(inner('<center><div style="width:9px;float:left">w</div></center>')['margin-left'], undefined);
  assert.equal(inner('<div style="text-align:center"><div style="width:9px">w</div></div>')['margin-left'], undefined);
});

test('a flex or grid container that is itself the centre places its items by its own rules', () => {
  for (const display of ['flex', 'grid']) {
    assert.equal(inner(`<center style="display:${display}"><div style="width:100px">w</div></center>`)['margin-left'], undefined);
  }
});

test('a table is centred although a reset took its margins, with or without a width', () => {
  const p = inner('<center><table border="1"><tr><td>cell</td></tr></table></center>', 'table { margin: 0 }');
  assert.deepEqual(Object.keys(p).filter((k) => k.startsWith('margin')), ['margin', 'margin-right', 'margin-left']);
  assert.deepEqual([p['margin-left'], p['margin-right']], ['auto', 'auto']);
});

test('a box is centred with the margin it keeps', () => {
  const p = inner('<center><div style="width:100px;margin-left:20px">box</div></center>');
  assert.deepEqual([p['margin-left'], p['margin-right'], p.position, p.left], ['auto', 'auto', 'relative', '10px']);
  assert.equal(inner('<center><div style="width:9px;margin:0 7px">w</div></center>').left, undefined);
  assert.equal(inner('<center><div style="width:9px;margin-left:10%">w</div></center>').left, undefined);   // of what, is not known here
});
