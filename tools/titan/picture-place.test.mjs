// picture-place.test.mjs — <picture> in a line (wave 60).
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { placePictures } from './picture-place.mjs';
import { buildComponents, parseCss } from './extract-fixture.mjs';

const build = (body, css = '') => buildComponents(`<body>${body}</body>`, parseCss(css), 't').components;
const PICTURE = '<picture><source srcset="b.webp" type="image/webp"><img src="a.png" width="12" alt=""></picture>';

test('the image stands where the <picture> stood', () => {
  const c = build(`<p>before ${PICTURE} after</p>`);
  assert.equal(placePictures(c), 1);
  const { children, _runs } = c.t__0;
  assert.deepEqual(_runs, [{ text: 'before ' }, { child: 't__0__0' }, { text: ' after' }]);
  assert.equal(children.t__0__0._tag, 'img');
  assert.equal(children.t__0__0.id, 't__0__0');
  assert.equal(children.t__0__0.children, undefined);
});

test('the space behind it stays, also without a text', () => {
  const c = build(`<p>${PICTURE} ${PICTURE}</p>`);
  placePictures(c);
  assert.deepEqual(Object.values(c.t__0.children).map((k) => [k._tag, k._role]), [['img', 'ws-after'], ['img', undefined]]);
});

test('one with a box of its own stays, as an inline element', () => {
  const c = build(`<p>a ${PICTURE}</p>`, 'picture{border:1px solid red}');
  placePictures(c);
  assert.deepEqual([c.t__0.children.t__0__0._tag, c.t__0.children.t__0__0.properties.display], ['picture', 'inline']);
  const block = build(`<p>a ${PICTURE}</p>`, 'picture{display:block}');
  assert.equal(placePictures(block), 0);
});

test('in a flex container the <picture> is the item', () => {
  const c = build(`<p>${PICTURE}</p>`, 'p{display:flex}');
  assert.equal(placePictures(c), 0);
});
